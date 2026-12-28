package com.hlhaya.porta;

import java.util.concurrent.Executor;
import java.util.function.*;
import org.json.JSONObject;

/** 在主线程创建及调用。原回答始终可读，直到所选版本或完整新回答提交为止。 */
final class AnswerActions {
    static String issueMessage(AnswerVersions.Issue issue) {
        if(issue==null) return "重新生成失败，请核对用量后再试。";
        return switch(issue) {
            case CANCELLED -> "已停止等待，服务端可能仍会计费。";
            case INCOMPLETE -> "回复流意外中断，请核对用量后再试。";
            case BUSY -> "当前有任务正在进行，请稍候再试。";
            case STALE -> "会话状态已变更，请重新操作。";
            case INVALID -> "当前模型或配置无效，请检查设置。";
            case IMAGE_REQUIRED -> "该消息包含图片，暂不支持直接重生成。";
            case VERSION_LIMIT -> "该条回复版本数量已达上限。";
            case TEMPORARY_BRANCH -> "临时对话暂不支持此操作。";
            default -> "重新生成失败，请核对用量后再试。";
        };
    }
    interface Listener {
        void progress(String text);
        void completed(int index);
        void rejected(AnswerVersions.Issue issue);
    }
    static final class Queue {
        private Relay running;
        private Listener listener;
        private final Executor io, main;
        private final Transport network;
        interface Transport {
            JSONObject ask(Relay call,String base,String key,JSONObject payload,Consumer<String> progress) throws Exception;
        }
        Queue(Executor io,Executor main) { this(io,main,(call,base,key,payload,progress)->call.call(base,key,"chat/completions",payload,progress,null)); }
        Queue(Executor io,Executor main,Transport network) {
            this.io=io; this.main=main; this.network=network;
        }
        boolean busy() { return running!=null; }
        long idleMs() { Relay r=running; return r==null?0L:r.idleMs(); }
        void cancel() {
            Relay old=running;
            if(old==null) return;
            Listener receiver=listener;
            release();
            old.cancelAsync();
            receiver.rejected(AnswerVersions.Issue.CANCELLED);
        }
        private void release() { running=null; listener=null; }
    }

    final AnswerVersions versions;
    private final Queue queue;
    private final Spaces spaces;
    private final JSONObject space;
    private final boolean temporary;
    private final BooleanSupplier current;
    private final IntConsumer apply;
    private final Runnable denied,save;

    AnswerActions(Queue queue,ChatBook book,int position,int line,boolean temporary,Spaces spaces,
                  BooleanSupplier current,IntConsumer apply,Runnable denied) throws AnswerVersions.Rejected {
        this(queue,book,position,line,temporary,spaces,current,apply,denied,null);
    }
    AnswerActions(Queue queue,ChatBook book,int position,int line,boolean temporary,Spaces spaces,
                  BooleanSupplier current,IntConsumer apply,Runnable denied,Runnable save) throws AnswerVersions.Rejected {
        this.save=save;
        this.queue=queue; this.spaces=spaces; this.space=spaces.active;
        this.temporary=temporary; this.current=current; this.apply=apply; this.denied=denied;
        versions=new AnswerVersions(book,position,line,temporary);
    }
    private void valid() throws AnswerVersions.Rejected {
        if(!current.getAsBoolean() || spaces.active!=space) throw new AnswerVersions.Rejected(AnswerVersions.Issue.STALE);
        if(queue.busy()) throw new AnswerVersions.Rejected(AnswerVersions.Issue.BUSY);
    }
    void select(int choice) throws AnswerVersions.Rejected {
        valid();
        if(choice==versions.selected) return;
        try { apply.accept(versions.select(choice)); }
        catch(AnswerVersions.Rejected e) { throw e; }
        catch(Exception e) { throw new AnswerVersions.Rejected(AnswerVersions.Issue.FAILED); }
    }
    void cancel() { if(queue.running!=null && owner==queue.running) queue.cancel(); }
    private Relay owner;

    void regenerate(Listener listener) {
        final JSONObject payload;
        final String key=spaces.key(),base=spaces.base(),model=space.optString("model","");
        try {
            valid();
            if(!Relay.validModel(model)) throw new AnswerVersions.Rejected(AnswerVersions.Issue.INVALID);
            payload=versions.payload(model,space.optBoolean("stream",true));
            String effort=ChatPlan.cleanEffort(space.optString("reasoningEffort",""));
            if(!effort.isEmpty() && spaces.plaza==null) payload.put("reasoning_effort",effort);
            ActivityStats.guard(space,payload.getString("model"),temporary);
            Relay.base(base);
            Relay.checkKey(key);
        } catch(AnswerVersions.Rejected e) { listener.rejected(e.issue); return; }
        catch(Exception e) { listener.rejected(AnswerVersions.Issue.INVALID); return; }
        final Relay call=new Relay(temporary?null:spaces,save).bind(spaces);
        queue.running=owner=call; queue.listener=listener;
        queue.io.execute(()->{
            JSONObject data;
            try {
                data=queue.network.ask(call,base,key,payload,partial->queue.main.execute(()->{
                    if(queue.running==call && current.getAsBoolean() && space==spaces.active) listener.progress(partial);
                }));
            } catch(Exception e) {
                queue.main.execute(()->{
                    if(queue.running!=call) return;
                    queue.release();
                    call.reject(e);
                    if(space==spaces.active && current.getAsBoolean() && e instanceof Relay.Denied && spaces.linked()){ denied.run(); return; }
                    listener.rejected(e instanceof Relay.Incomplete?AnswerVersions.Issue.INCOMPLETE:AnswerVersions.Issue.FAILED);
                });
                return;
            }
            queue.main.execute(()->{
                if(queue.running!=call) return;
                queue.release();
                int result;
                try {
                    valid();
                    if(!model.equals(space.optString("model"))) throw new AnswerVersions.Rejected(AnswerVersions.Issue.STALE);
                    result=versions.complete(Relay.answer(data),Thought.read(Relay.responseMessage(data)),payload.optString("model",model));
                    call.log.observe(data.optJSONObject("usage"));
                    call.log.finish(RequestLog.Outcome.COMPLETED);
                    if(!temporary) spaces.record(data);
                } catch(AnswerVersions.Rejected e) { call.reject(e); listener.rejected(e.issue); return; }
                catch(Relay.Incomplete e) { call.reject(e); listener.rejected(AnswerVersions.Issue.INCOMPLETE); return; }
                catch(Exception e) { call.reject(e); listener.rejected(AnswerVersions.Issue.FAILED); return; }
                apply.accept(result);
                listener.completed(result);
            });
        });
    }
}
