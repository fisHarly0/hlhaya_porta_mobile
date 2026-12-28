package com.hlhaya.porta;

import org.json.*;
import java.util.*;

/** 只替换整行，不原地修改。旧分支可能仍引用同一个消息对象。 */
final class AnswerVersions {
    static final int LIMIT=20, EXTRA_LIMIT=524288;
    private static final String OTHERS="otherAnswers", PICK="answerIndex";

    enum Issue { INVALID, STALE, BUSY, FULL, IMAGE_REQUIRED, TEMPORARY_BRANCH, VERSION_LIMIT, CANCELLED, INCOMPLETE, FAILED }
    static final class Rejected extends Exception {
        final Issue issue;
        Rejected(Issue issue) { super(issue.name()); this.issue=issue; }
    }

    static final class Answer {
        final String text, model;
        final Thought thought;
        Answer(String value,Thought note) { this(value,note,""); }
        Answer(String value,Thought note,String mdl) { text=value; thought=note; model=mdl==null?"":mdl; }
        private static Answer read(JSONObject message) throws Rejected {
            if(message==null || !(message.opt("content") instanceof String)) throw new Rejected(Issue.INVALID);
            String text=message.optString("content");
            if(text.trim().isEmpty()) throw new Rejected(Issue.INVALID);
            return new Answer(text,Thought.read(message),message.optString("model",""));
        }
        private JSONObject json() throws JSONException {
            JSONObject row=Relay.message("assistant",text);
            if(thought!=null) thought.save(row);
            if(!model.isEmpty()) row.put("model",model);
            return row;
        }
        private int size() { return text.length()+(thought==null?0:thought.text.length()); }
    }

    final int line, selected;
    final boolean forks, needsPhoto;
    final String question;
    final List<Answer> answers;
    private final ChatBook book;
    private final int index;
    private final boolean temporary;
    private final JSONArray messages;
    private final JSONObject original;
    private final int length;

    AnswerVersions(ChatBook book,int index,int line,boolean temporary) throws Rejected {
        if(index<0 || index>=book.size() || book.trash(index)) throw new Rejected(Issue.INVALID);
        this.book=book; this.index=index; this.temporary=temporary;
        this.line=line; messages=book.messages(index); length=messages.length();
        if(line<1 || line>=length || line%2!=1 || length%2!=0) throw new Rejected(Issue.INVALID);
        JSONObject user=messages.optJSONObject(line-1);
        original=messages.optJSONObject(line);
        if(user==null || !"user".equals(user.optString("role")) || original==null ||
                !"assistant".equals(original.optString("role"))) throw new Rejected(Issue.INVALID);
        question=user.optString("content","");
        if(question.trim().isEmpty()) throw new Rejected(Issue.INVALID);
        needsPhoto=question.startsWith("[图片] ");
        forks=line!=length-1;
        List<Answer> versions=new ArrayList<>();
        JSONArray others=original.optJSONArray(OTHERS);
        if(others!=null) {
            if(others.length()>=LIMIT) throw new Rejected(Issue.INVALID);
            for(int i=0;i<others.length();i++) versions.add(Answer.read(others.optJSONObject(i)));
        }
        selected=original.optInt(PICK,0);
        if(selected<0 || selected>versions.size()) throw new Rejected(Issue.INVALID);
        versions.add(selected,Answer.read(original));
        answers=Collections.unmodifiableList(versions);
    }

    private void validate() throws Rejected {
        if(index>=book.size() || book.messages(index)!=messages || book.trash(index) ||
                messages.length()!=length || messages.opt(line)!=original) throw new Rejected(Issue.STALE);
        if(forks && temporary) throw new Rejected(Issue.TEMPORARY_BRANCH);
        if(forks && book.size()>=ChatBook.LIMIT) throw new Rejected(Issue.FULL);
    }
    // 只计未选中的候选。限制额外内存，切换既有版本时不能因此锁住回答。
    private int extra() {
        int sum=0;
        for(int i=1;i<line;i+=2) {
            JSONObject m=messages.optJSONObject(i);
            JSONArray rest=m==null?null:m.optJSONArray(OTHERS);
            if(rest==null) continue;
            for(int j=0;j<rest.length();j++) {
                JSONObject item=rest.optJSONObject(j);
                if(item!=null) sum+=item.optString("content","").length()
                        +item.optString(Thought.SUMMARY,"").length()+item.optString(Thought.DETAIL,"").length();
            }
        }
        for(Answer a:answers) sum+=a.size();
        return sum;
    }
    private void canGenerate() throws Rejected {
        validate();
        if(needsPhoto) throw new Rejected(Issue.IMAGE_REQUIRED);
        if(answers.size()>=LIMIT || extra()>EXTRA_LIMIT) throw new Rejected(Issue.VERSION_LIMIT);
    }
    JSONObject payload(String model,boolean stream) throws Exception {
        canGenerate();
        return preview(model).payload(stream,null);
    }
    ChatPlan preview(String model) throws Exception {
        validate();
        return ChatPlan.forChat(book,index,line-1,question,model);
    }
    ChatContext context() throws Rejected {
        validate();
        try { return preview(book.state.optString("model","")).window; }
        catch(Exception invalid) { throw new Rejected(Issue.INVALID); }
    }
    int complete(String reply,Thought note) throws Exception {
        return complete(reply,note,"");
    }
    int complete(String reply,Thought note,String model) throws Exception {
        canGenerate();
        if(reply==null || reply.trim().isEmpty() || reply.length()>64000) throw new Rejected(Issue.INVALID);
        List<Answer> versions=new ArrayList<>(answers);
        versions.add(new Answer(reply,note,model));
        return apply(versions,versions.size()-1);
    }
    int select(int pick) throws Exception {
        validate();
        if(pick<0 || pick>=answers.size()) throw new Rejected(Issue.INVALID);
        return pick==selected?index:apply(answers,pick);
    }
    private int apply(List<Answer> versions,int pick) throws Exception {
        JSONObject row=versions.get(pick).json();
        JSONArray others=new JSONArray();
        for(int i=0;i<versions.size();i++) if(i!=pick) others.put(versions.get(i).json());
        row.put(OTHERS,others).put(PICK,pick);
        long now=System.currentTimeMillis();
        if(!forks) {
            messages.put(line,row);
            book.details.getJSONObject(index).put("updated",now);
            return index;
        }
        JSONArray copy=new JSONArray();
        for(int j=0;j<line;j++) copy.put(messages.getJSONObject(j));
        copy.put(row);
        JSONObject details=new JSONObject().put("updated",now).put("name","分支 · "+book.title(index));
        book.inheritProject(index,details,copy.length()/2);
        book.chats.put(copy); book.details.put(details);
        return book.size()-1;
    }
}
