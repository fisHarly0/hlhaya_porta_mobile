package com.hlhaya.porta;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.*;
import org.json.*;

public final class CoreChecks {
    private static int passed;
    static void check(boolean condition,String message) {
        if(!condition) throw new AssertionError(message);
        passed++;
    }
    interface Attempt { void call() throws Exception; }
    private static void reject(Attempt action,AnswerVersions.Issue reason) throws Exception {
        try { action.call(); throw new AssertionError("not rejected: "+reason); }
        catch(AnswerVersions.Rejected e) { check(e.issue==reason,reason.name()); }
    }
    static void search(ChatBook loaded) throws Exception {
        int last=loaded.messages(0).length()+1;
        loaded.complete(0,"question","**important**");
        ChatBook.Hit hit=loaded.list(false,Pattern.compile("important")).get(0);
        check(hit.line==last && hit.preview.equals("第 "+(last/2+1)+" 轮回复 · important"),"plain anchored hit");
        check(loaded.body(0,last).equals("**important**"),"markdown unchanged");
    }
    private static AnswerVersions at(ChatBook b,int line) throws Exception {
        return new AnswerVersions(b,0,line,false);
    }
    private static void versions() throws Exception {
        JSONObject local=new JSONObject();
        ChatBook b=new ChatBook(local);
        for(int i=0;i<13;i++) b.complete(0,"q"+i,"a"+i);
        b.draft(0,"working"); b.draft(1,"new");
        AnswerVersions plan=at(b,25);
        JSONArray messages=plan.payload("m",true).getJSONArray("messages");
        check(messages.length()==21 && messages.getJSONObject(0).getString("content").equals("q2"),"10 turns");
        check(messages.getJSONObject(20).getString("content").equals("q12"),"retry question");
        check(!messages.toString().contains("a12") && !messages.toString().contains("working"),"no old answer");
        Thought note=Thought.read(new JSONObject().put(Thought.SUMMARY,"secret"));
        check(plan.complete("again",note)==0 && b.messages(0).length()==26,"replace tail");
        reject(()->plan.complete("late",null),AnswerVersions.Issue.STALE);
        check(b.draft(0).equals("working") && b.draft(1).equals("new"),"draft isolation");
        ChatBook reload=new ChatBook(new JSONObject(local.toString()));
        AnswerVersions pick=at(reload,25);
        check(pick.selected==1 && pick.answers.size()==2 && pick.answers.get(0).text.equals("a12"),"legacy + new");
        check(pick.answers.get(1).thought.text.equals("secret"),"thought retained");
        pick.select(0);
        String next=Relay.payload("m",reload.messages(0),"next",true).toString();
        check(!next.contains("secret") && !next.contains("again") && !next.contains("otherAnswers"),"active only");
        check(reload.list(false,Pattern.compile("again")).isEmpty(),"search selected only");
        check(!ChatTransfer.markdown("t",reload.messages(0)).contains("again"),"export selected only");
        String key=ChatArchive.code();
        ChatBook restored=ChatArchive.restore(ChatArchive.export(reload,"scope",key),"scope",key,new ChatBook(new JSONObject()));
        check(restored.body(0,25).equals("a12") && at(restored,25).answers.size()==1,"archive selected only");
        at(reload,25).select(1);
        check(at(reload,25).answers.get(1).thought.text.equals("secret"),"restore note");
        reject(()->at(reload,2),AnswerVersions.Issue.INVALID);
        reject(()->at(reload,25).select(-1),AnswerVersions.Issue.INVALID);
        reject(()->new AnswerVersions(reload,0,1,true).payload("m",true),AnswerVersions.Issue.TEMPORARY_BRANCH);
        AnswerVersions old=at(reload,1);
        check(old.forks && old.payload("m",true).getJSONArray("messages").length()==1,"previous context only");
        int branch=old.complete("alternative",null);
        check(branch==1 && reload.messages(1).length()==2 && reload.body(0,1).equals("a0"),"preserve descendants");
        check(reload.draft(2).equals("new") && reload.draft(0).equals("working"),"branch drafts");
        new AnswerVersions(reload,1,1,false).select(0);
        check(reload.body(1,1).equals("a0") && reload.body(0,25).equals("again"),"independent");
        ChatBook limits=new ChatBook(new JSONObject());
        limits.complete(0,"q","a");
        for(int n=1;n<20;n++) at(limits,1).complete("a"+n,null);
        reject(()->at(limits,1).payload("m",false),AnswerVersions.Issue.VERSION_LIMIT);
        limits.complete(0,"[图片] cat","white");
        reject(()->at(limits,3).payload("m",true),AnswerVersions.Issue.IMAGE_REQUIRED);
        for(int n=1;n<ChatBook.LIMIT;n++) limits.complete(n,"q","a");
        reject(()->at(limits,1).payload("m",true),AnswerVersions.Issue.FULL);
        AnswerVersions stale=at(limits,3);
        limits.trash(0,true);
        reject(()->stale.select(0),AnswerVersions.Issue.STALE);
    }
    private static final class Result implements AnswerActions.Listener {
        int progress,completed,failed;
        AnswerVersions.Issue issue;
        public void progress(String partial) { progress++; }
        public void completed(int index) { completed++; }
        public void rejected(AnswerVersions.Issue why) { failed++; issue=why; }
    }
    private static JSONObject response(JSONObject choice) throws Exception {
        return new JSONObject().put("choices",new JSONArray().put(choice));
    }
    private static String frame(JSONObject choice) throws Exception {
        return "data: "+response(choice)+"\r\n\r\n";
    }
    private static JSONObject stream(String value,List<String> updates) throws Exception {
        return new Relay().events(new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8)),updates::add);
    }
    private static void incomplete(Attempt action,Relay.End expected) throws Exception {
        try { action.call(); throw new AssertionError("accepted "+expected); }
        catch(Relay.Incomplete e) { check(e.reason==expected,"expected "+expected+" but got "+e.reason); }
    }
    private static void delivery() throws Exception {
        List<String> seen=new ArrayList<>();
        String done="data: [DONE]\n\n";
        String start=frame(new JSONObject().put("delta",Relay.message("assistant","前")));
        JSONObject body=Relay.message("assistant","后🌱");
        JSONObject choice=new JSONObject().put("index",0).put("message",body).put("delta",body);
        JSONObject data=response(choice);
        String tail=frame(choice);
        check(Relay.answer(data).equals("后🌱"),"legacy JSON without reason");
        check(Relay.answer(stream(start+tail+done,seen)).equals("前后🌱"),"legacy SSE with DONE");
        seen.clear();
        incomplete(()->stream(start+tail,seen),Relay.End.INVALID);
        check(seen.get(seen.size()-1).equals("前后🌱"),"last buffered text on EOF");
        for(String reason:new String[]{"stop","end_turn","completed","stop_sequence"}) {
            choice.put("finish_reason",reason);
            String events="\ufeff"+start+frame(choice)+"data: {\"choices\":[],\"usage\":{\"total_tokens\":7}}\r\r";
            JSONObject reply=stream(events,seen);
            check(Relay.answer(reply).equals("前后🌱") && reply.getJSONObject("usage").getInt("total_tokens")==7,"usage trailer");
            check(Relay.answer(data).equals("后🌱"),"complete JSON");
        }
        for(String reason:new String[]{"length","max_tokens","max_output_tokens","content_filter","safety","refusal",
                "function_call","tool_calls","tool_use","error","unexpected",""}) {
            Relay.End why=Arrays.asList("length","max_tokens","max_output_tokens").contains(reason)?Relay.End.LIMIT:
                    Arrays.asList("content_filter","safety","refusal").contains(reason)?Relay.End.FILTERED:
                    Arrays.asList("function_call","tool_calls","tool_use").contains(reason)?Relay.End.TOOL:Relay.End.INVALID;
            choice.put("finish_reason",reason);
            seen.clear();
            incomplete(()->Relay.answer(data,seen::add),why);
            check(why==Relay.End.LIMIT?seen.equals(Collections.singletonList("后🌱")):seen.isEmpty(),"JSON partial");
            seen.clear();
            incomplete(()->stream(start+frame(choice)+done,seen),why);
            check(seen.get(seen.size()-1).equals(why==Relay.End.LIMIT?"前后🌱":"前"),"SSE partial");
            incomplete(()->stream(start+frame(choice),seen),why);
        }
        choice.put("finish_reason",JSONObject.NULL);
        body.put("tool_calls",new JSONArray().put(new JSONObject()));
        incomplete(()->stream(start+frame(choice)+done,seen),Relay.End.TOOL);
        incomplete(()->Relay.answer(data),Relay.End.TOOL);
        body.remove("tool_calls");
        choice.put("finish_reason","stop");
        incomplete(()->stream(frame(choice)+start+done,seen),Relay.End.INVALID);
        incomplete(()->Relay.answer(response(choice).put("error",new JSONObject())),Relay.End.INVALID);
        JSONObject other=new JSONObject().put("index",1).put("finish_reason","length").put("message",Relay.message("assistant","skip"));
        JSONObject mixed=response(other);
        mixed.getJSONArray("choices").put(choice);
        check(Relay.answer(mixed).equals("后🌱"),"primary JSON choice");
        check(Relay.answer(stream("data: "+mixed+"\n\n",seen)).equals("后🌱"),"primary SSE choice");
        invalid(()->new Relay().events(new ByteArrayInputStream(new byte[]{(byte)0xc3,10,10}),null));
    }

    private static void queue() throws Exception {
        JSONObject local=new JSONObject().put("base","https://porta.invalid/v1").put("key","fake").put("model","m");
        ChatBook b=new ChatBook(local);
        b.complete(0,"old","reply");
        Spaces spaces=new Spaces(local);
        ArrayDeque<Runnable> main=new ArrayDeque<>();
        int[] calls={0}, commits={0};
        AnswerActions.Queue q=new AnswerActions.Queue(Runnable::run,main::add,(call,base,key,request,progress)->{
            calls[0]++;
            progress.accept("working");
            if(calls[0]==2) throw new IOException();
            JSONObject message=Relay.message("assistant","done");
            return new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("message",message)));
        });
        AnswerActions actions=new AnswerActions(q,b,0,1,false,spaces,()->true,i->commits[0]++,()->{});
        Result cancelled=new Result(),busy=new Result(),failed=new Result(),ok=new Result();
        actions.regenerate(cancelled); actions.regenerate(busy);
        check(q.busy() && busy.issue==AnswerVersions.Issue.BUSY && calls[0]==1,"single flight");
        actions.cancel();
        actions.regenerate(failed);
        while(!main.isEmpty()) main.remove().run();
        check(cancelled.issue==AnswerVersions.Issue.CANCELLED && cancelled.progress==0 && cancelled.failed==1,"late cancelled");
        check(!q.busy() && failed.issue==AnswerVersions.Issue.FAILED && commits[0]==0,"no automatic retry");
        check(b.body(0,1).equals("reply") && !local.has("ledger"),"no mutation on failure");
        b.draft(0,"unsent");
        for(boolean streaming:new boolean[]{false,true}) {
            int[] requests={0};
            String saved=local.getJSONArray("chats").toString()+local.getJSONArray("details");
            AnswerActions.Queue cut=new AnswerActions.Queue(Runnable::run,main::add,(call,base,key,request,progress)->{
                requests[0]++;
                JSONObject body=Relay.message("assistant","short");
                JSONObject choice=new JSONObject().put("finish_reason","length").put("message",body).put("delta",body);
                if(streaming) return call.events(new ByteArrayInputStream(frame(choice).getBytes(StandardCharsets.UTF_8)),progress);
                return response(choice);
            });
            Result missed=new Result();
            new AnswerActions(cut,b,0,1,false,spaces,()->true,i->commits[0]++,()->{}).regenerate(missed);
            while(!main.isEmpty()) main.remove().run();
            check(!cut.busy() && requests[0]==1 && missed.issue==AnswerVersions.Issue.INCOMPLETE &&
                    missed.failed==1 && missed.completed==0 && commits[0]==0,"reject incomplete once");
            check(saved.equals(local.getJSONArray("chats").toString()+local.getJSONArray("details")) &&
                    b.body(0,1).equals("reply") && b.draft(0).equals("unsent") &&
                    !local.has("ledger"),"preserve original, draft, versions and ledger");
        }
        JSONObject stats=RequestLog.days(local).getJSONObject(0);
        check(stats.getInt("interrupted")==2 && stats.getInt("cancelled")==1 && stats.getInt("failed")==1,
                "queue outcome counts");
        actions.regenerate(ok);
        while(!main.isEmpty()) main.remove().run();
        check(ok.completed==1 && ok.progress==1 && calls[0]==3 && commits[0]==1,"single commit");
        check(spaces.days().getJSONObject(0).getInt("requests")==1,"accounting");
        boolean[] current={true};
        AnswerActions stale=new AnswerActions(q,b,0,1,false,spaces,()->current[0],i->commits[0]++,()->{});
        Result skipped=new Result();
        stale.regenerate(skipped); current[0]=false;
        while(!main.isEmpty()) main.remove().run();
        check(skipped.issue==AnswerVersions.Issue.STALE && skipped.progress==0 && commits[0]==1,"late account callback");
        ChatBook temp=new ChatBook(new JSONObject());
        temp.complete(0,"temporary","private");
        AnswerActions ephemeral=new AnswerActions(q,temp,0,1,true,spaces,()->true,i->commits[0]++,()->{});
        String before=local.toString();
        ephemeral.regenerate(new Result());
        while(!main.isEmpty()) main.remove().run();
        check(before.equals(local.toString()) && temp.body(0,1).equals("done"),"temporary isolation");
    }

    private static ByteArrayInputStream zip(String name,String xml) throws IOException {
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        try(ZipOutputStream out=new ZipOutputStream(buffer)) {
            out.putNextEntry(new ZipEntry(name)); out.write(xml.getBytes(StandardCharsets.UTF_8)); out.closeEntry();
        }
        return new ByteArrayInputStream(buffer.toByteArray());
    }
    private static void invalid(Attempt action) throws Exception {
        try { action.call(); throw new AssertionError("accepted invalid input"); }
        catch(IOException expected) { passed++; }
    }
    private static void drafts() throws Exception {
        String text="台北 🌱";
        byte[] le=("\ufeff"+text).getBytes(StandardCharsets.UTF_16LE);
        check(DraftMaterial.read(new ByteArrayInputStream(le)).pages.get(0).equals(text),"UTF16");
        String longText=new String(new char[5999]).replace('\0','a')+"🌱末尾";
        DraftMaterial pages=DraftMaterial.read(new ByteArrayInputStream(longText.getBytes(StandardCharsets.UTF_8)));
        check(pages.pages.size()==2 && pages.pages.get(1).equals("🌱末尾"),"pair boundary");
        String body="<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"+
            "<w:p><w:r><w:t>标题</w:t><w:tab/><w:t>内容</w:t></w:r><w:del><w:t>已删</w:t></w:del></w:p></w:document>";
        check(DraftMaterial.read(zip("word/document.xml",body)).pages.get(0).equals("标题\t内容\n"),"DOCX");
        invalid(()->DraftMaterial.read(zip("word/document.xml","<!DOCTYPE doc>"+body)));
        invalid(()->DraftMaterial.read(zip("word/other.xml",body)));
        invalid(()->DraftMaterial.read(new ByteArrayInputStream(new byte[]{10,0,4})));
        invalid(()->DraftMaterial.read(new ByteArrayInputStream(new byte[]{(byte)0xFF})));
        invalid(()->DraftMaterial.read(new ByteArrayInputStream(new byte[4194305])));
        check(DraftMaterial.append("先写",DraftMaterial.speech("  听写  ").pages.get(0)).equals("先写\n\n听写"),"draft only");
        invalid(()->DraftMaterial.speech(null));
        invalid(()->DraftMaterial.append(longText,longText));
    }
    private static void context() throws Exception {
        JSONObject local=new JSONObject();
        ChatBook book=new ChatBook(local);
        for(int i=0;i<80;i++) book.complete(0,"q"+i,"a"+i);
        int[] saves={0};
        boolean[] valid={true};
        ChatContext.Control control=new ChatContext.Control(book,0,()->valid[0],()->saves[0]++);
        check(control.preview("x").turns()==10,"opt in required");
        control.setExtended(true);
        ChatContext plan=control.preview("x");
        check(plan.turns()==64 && plan.omitted()==16 && saves[0]==1,"bounded extension");
        check(new ChatBook(new JSONObject(local.toString())).extended(0),"per-chat preference saved");
        book.messages(0).getJSONObject(33).put(Thought.DETAIL,"private").put("otherAnswers",
                new JSONArray().put(Relay.message("assistant","hidden")));
        JSONArray sent=Relay.payload("demo",book.messages(0),"x",false,null,plan).getJSONArray("messages");
        check(sent.length()==129 && sent.getJSONObject(0).getString("content").equals("q16"),"context selection");
        check(!sent.toString().contains("hidden") && !sent.toString().contains("private"),"only current content");
        JSONArray retry=at(book,127).payload("demo",true).getJSONArray("messages");
        check(retry.length()==127 && retry.getJSONObject(126).getString("content").equals("q63") &&
                !retry.toString().contains("a63") && !retry.toString().contains("q64"),"no future messages");
        check(!book.extended(book.branch(0,30)),"branch requires new consent");
        valid[0]=false;
        try { control.setExtended(false); throw new AssertionError("stale control"); }
        catch(IllegalStateException expected) { check(book.extended(0),"stale control rejected"); }
        ChatBook sized=new ChatBook(new JSONObject());
        sized.complete(0,"early","old");
        sized.complete(0,"huge",new String(new char[33000]).replace('\0','界'));
        sized.complete(0,"后","🌱");
        ChatContext suffix=ChatContext.plan(sized.messages(0),6,"x",true);
        check(suffix.turns()==1 && suffix.bytes==104,"UTF-8 budget and no skipping gaps");
        check(ChatContext.plan(sized.messages(0),4,"x",true).turns()==0,"oversized pair not split");
        sized.messages(0).getJSONObject(5).put("role","system");
        check(ChatContext.plan(sized.messages(0),6,"x",true).turns()==0,"invalid pair is boundary");
        try { ChatContext.plan(sized.messages(0),3,"x",true); throw new AssertionError("odd history"); }
        catch(IllegalArgumentException expected) { passed++; }
    }

    private static void activity() throws Exception {
        JSONObject state=new JSONObject().put("key","private-test");
        Spaces spaces=new Spaces(state);
        state.put(RequestLog.KEY,new JSONObject().put(Spaces.today().minusDays(90).toString(),new JSONObject()));
        int[] saves={0};
        Relay first=new Relay(spaces,()->saves[0]++);
        first.log.sending();
        String body=frame(new JSONObject().put("delta",Relay.message("assistant","private-test")));
        String usage="data: {\"choices\":[],\"usage\":{\"total_tokens\":8}}\n\n";
        first.events(new ByteArrayInputStream((body+usage+usage+"data: [DONE]\n\n").getBytes(StandardCharsets.UTF_8)),null);
        first.log.finish(RequestLog.Outcome.COMPLETED);
        first.log.finish(RequestLog.Outcome.CANCELLED);
        check(saves[0]==0,"success saved by caller");
        Relay partial=new Relay(spaces,()->saves[0]++);
        partial.log.sending();
        partial.log.observe(new JSONObject().put("total_tokens",2));
        partial.reject(new Relay.Incomplete(Relay.End.LIMIT));
        partial.log.finish(RequestLog.Outcome.FAILED);
        Relay stopped=new Relay(spaces,()->saves[0]++);
        stopped.log.sending();
        stopped.log.finish(RequestLog.Outcome.CANCELLED);
        stopped.log.observe(new JSONObject().put("total_tokens",55));
        stopped.log.finish(RequestLog.Outcome.COMPLETED);
        new Relay(spaces,()->saves[0]++).reject(new IOException());
        JSONObject day=RequestLog.days(state).getJSONObject(0);
        check(saves[0]==3 && day.getInt("completed")==1 && day.getInt("cancelled")==1 &&
                day.getInt("interrupted")==1 && day.getInt("failed")==1,"single terminal result");
        check(day.getInt("knownTokens")==10 && day.getInt("reported")==2 && day.getInt("possiblyBilled")==2,"conditional billing");
        check(!day.toString().contains("private-test") && state.getJSONObject(RequestLog.KEY).length()==1,"redaction and retention");
        day.put("failed",999);
        check(RequestLog.days(state).getJSONObject(0).getInt("failed")==1,"immutable read");
        for(Object bad:new Object[]{-1,2.5,"7",true,2147483648L,JSONObject.NULL})
            check(RequestLog.total(new JSONObject().put("total_tokens",bad))==-1,"invalid total");
        Relay stale=new Relay(spaces,()->saves[0]++);
        spaces.active=new JSONObject();
        stale.reject(new IOException());
        check(RequestLog.days(spaces.active).length()==0 && saves[0]==3,"space changed");
        new Relay(spaces,null).log.finish(RequestLog.Outcome.COMPLETED);
        check(RequestLog.days(spaces.active).length()==1 && RequestLog.days(state).getJSONObject(0).getInt("completed")==1,"scoped report");
    }
    static void run() throws Exception { versions(); delivery(); queue(); drafts(); context(); activity(); PlazaChecks.run(); WorkspaceChecks.run(); ProtocolChecks.run(); }
    public static void main(String[] args) throws Exception {
        ChatBook sample=new ChatBook(new JSONObject());
        for(int i=0;i<14;i++) sample.complete(0,"q","a");
        search(sample); run();
        System.out.println("PASS "+passed+" answer, isolation, search and input checks");
    }
}
