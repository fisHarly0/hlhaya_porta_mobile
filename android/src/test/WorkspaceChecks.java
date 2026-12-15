package com.hlhaya.porta;

import java.nio.charset.StandardCharsets;
import org.json.*;
import static com.hlhaya.porta.CoreChecks.check;
import static com.hlhaya.porta.PlazaChecks.denied;
import static com.hlhaya.porta.Memories.Category.*;

final class WorkspaceChecks {
    static void run() throws Exception {
        JSONObject data=new JSONObject().put("model","default").put("base","https://example.org/v1").put("key","private-key");
        Spaces spaces=new Spaces(data);
        ChatBook b=new ChatBook(data);
        for(int i=0;i<22;i++) b.complete(0,"question-"+i+"!","reply-"+i+"!");
        b.complete(1,"question-20!","outside");
        boolean[] current={true};
        MobileLibrary lib=new MobileLibrary(b,0,(v,n)->current[0],()->{},i->{},spaces);
        Memories global=lib.global();
        String pref=global.add(PREFERENCE,"Language","global only","explicit");
        denied(()->global.add(PERSONAL,"Ｌanguage","different","user"));
        denied(()->global.add(PERSONAL,"extra","GLOBAL ONLY","user"));
        global.revise(pref,1,PREFERENCE,"language","new value",false);
        denied(()->global.delete(pref,1));
        check(lib.preview("q").included.length()==0,"disabled");
        global.revise(pref,2,PREFERENCE,"language","global only",true);
        check(global.search("GLOBAL").getJSONObject(0).getJSONArray("revisions").length()==2,"revision history");
        check(lib.preview("q").included.length()==1,"active global");
        String id=lib.create("design");
        lib.configure(id,"design","be precise","sample","fast");
        lib.move(id);
        Memories project=lib.projectMemory(id);
        project.add(DECISION,"language","project only","confirmed");
        project.add(BACKGROUND,"purpose","for test","confirmed");
        Memories scoped=lib.session();
        String topic=scoped.add(PERSONAL,"LANGUAGE","session only","confirmed");
        ChatPlan p=lib.preview("q");
        String body=p.payload(false,null).toString();
        check(p.model.equals("fast") && p.included.length()==2 && p.skipped==1 && body.contains("session only") &&
                !body.contains("global only") && !body.contains("project only") && body.contains("for test"),"scope precedence");
        check(lib.search(id,"question-20!").size()==1 && lib.search(id,".*").isEmpty(),"scoped literal search");
        scoped.delete(topic,1);
        lib.archive(id,true);
        denied(()->lib.preview("q"));
        denied(()->lib.startChat(id));
        lib.archive(id,false);
        lib.mark(0,TurnSelection.Mode.PIN);
        lib.mark(20,TurnSelection.Mode.EXCLUDE);
        lib.extracts(true);
        p=lib.preview("next");
        body=p.payload(true,null).toString();
        check(p.turns.getInt(0)==0 && p.turns.length()==10 && !body.contains("question-20!") &&
                body.contains("reply-0!") && p.excerpts.length()>0 && p.window.bytes<=ChatContext.TEXT_BYTES,"bounded manual selection");
        int old=p.excerpts.getJSONObject(0).getInt("turn");
        b.messages(0).getJSONObject(2*old+1).put("content","edited");
        check(lib.preview("next").excerpts.toString().contains("edited"),"live excerpts");
        String regen=new AnswerVersions(b,0,29,false).payload("default",false).toString();
        check(regen.contains("question-14!") && !regen.contains("reply-14!") && !regen.contains("question-15!"),"no future leakage");
        int index=b.branch(0,4);
        check(id.equals(MobileLibrary.project(b,index).getString("id")) && !b.details.getJSONObject(index).has("pins"),"branch scope");
        b.trash(index,true);
        b.draft(0,"secret draft");
        String code=ChatArchive.code(),scope=lib.backupScope();
        check(!lib.projectSnapshot(id,false).toString().contains("project only"),"opt in");
        JSONObject snapshot=lib.projectSnapshot(id,true);
        String text=snapshot.toString();
        check(!text.contains("global only") && !text.contains("secret draft") && !text.contains("private-key") &&
                !text.contains("outside") && !text.contains("confirmed"),"selected archive only");
        byte[] file=ProjectArchive.seal(snapshot,code);
        check(new String(file,0,6,StandardCharsets.US_ASCII).equals("PORTA3"),"separate format");
        denied(()->ProjectArchive.read(file,"wrong",code));
        denied(()->ProjectArchive.read(file,scope,ChatArchive.code()));
        denied(()->ChatArchive.restore(file,scope,code,b));
        int count=b.size();
        ProjectArchive.Import item=ProjectArchive.read(file,scope,code);
        denied(()->item.apply(b,"other",0));
        check(b.size()==count && item.count()==1,"atomic import");
        lib.restore(item);
        denied(()->lib.restore(ProjectArchive.read(file,scope,code)));
        JSONObject restored=MobileLibrary.project(b,count);
        check(b.size()==count+1 && restored.getBoolean("archived") && !id.equals(restored.getString("id")) &&
                Memories.rows(restored).length()==2 && b.details.getJSONObject(count).getJSONObject("pins").has("20"),"restore archived");
        file[file.length-1]^=1;
        denied(()->ProjectArchive.read(file,scope,code));
        lib.remove(id);
        denied(()->project.search(""));
        denied(()->scoped.search(""));
        check(lib.currentProject().isEmpty() && b.size()==count+1,"remove preserves history");
        for(int i=0;i<9;i++) global.add(PERSONAL,"line"+i,i+new String(new char[900]).replace('\0','字'),"explicit");
        p=lib.preview("next");
        check(p.skipped>0 && p.included.length()>=2,"whole memory records bounded");
        check(b.details.getJSONObject(0).getJSONObject("pins").has("20"),"exclusions survive moves");
        b.clearHistory(false);
        check(data.has("projects") && data.has(Memories.KEY),"clear chat keeps explicit global and project memories");
        b.clearHistory(true);
        check(!data.has("projects") && !data.has(Memories.KEY),"switch account forgets workspace");
        current[0]=false;
        denied(()->lib.create("stale"));
        denied(()->global.search(""));
    }
}
