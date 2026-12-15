package com.hlhaya.porta;

import java.util.*;
import java.util.regex.*;
import org.json.*;

/** 延续旧版聊天数组。展示信息与草稿单独存放，绝不作为模型消息。 */
final class ChatBook {
    static final int LIMIT = 100;
    final JSONArray chats, details;
    final JSONObject state;

    ChatBook(JSONObject state) {
        this.state = state;
        chats = array("chats");
        details = array("details");
        while (details.length() < chats.length()) details.put(new JSONObject());
    }
    private JSONArray array(String key) {
        if (state.optJSONArray(key) == null) put(state,key,new JSONArray());
        return state.optJSONArray(key);
    }
    static void put(JSONObject obj,String key,Object value) {
        try { obj.put(key,value); } catch (JSONException e) { throw new IllegalStateException(e); }
    }
    int size() { return chats.length(); }
    int active() {
        int i = state.optInt("active",0);
        return i>=0 && i<size() && !trash(i) ? i : size();
    }
    JSONArray messages(int i) {
        JSONArray a=chats.optJSONArray(i);
        return a==null ? new JSONArray() : a;
    }
    private JSONObject info(int i) { return details.optJSONObject(i); }
    String draft(int i) { return i==size() ? state.optString("compose","") : info(i).optString("draft",""); }
    void draft(int i,String s) {
        put(i==size() ? state : info(i), i==size() ? "compose" : "draft",s.isEmpty() ? null : s);
    }
    void rename(int i,String s) {
        String name=s.trim();
        put(info(i),"name",name.isEmpty()?null:name);
    }
    boolean pinned(int i) { return info(i).optBoolean("pin"); }
    boolean trash(int i) { return info(i).optBoolean("trash"); }
    void togglePin(int i) { put(info(i),"pin",!pinned(i)); }
    void trash(int i,boolean drop) { put(info(i),"trash",drop); }
    long time(int i) { return info(i).optLong("updated",0); }
    int trashCount() {
        int n=0;
        for (int i=0;i<size();i++) if (trash(i)) n++;
        return n;
    }
    int erase(int i,int current) {
        chats.remove(i);
        details.remove(i);
        return current==i ? size() : current>i ? current-1 : current;
    }
    String title(int i) {
        String custom=info(i).optString("name","");
        if (!custom.isEmpty()) return custom;
        String first=body(i,0).replace('\n',' ').trim();
        if(first.isEmpty()) return "新对话";
        return first.codePointCount(0,first.length())<=48 ? first : first.substring(0,first.offsetByCodePoints(0,48))+"…";
    }
    String body(int i,int j) {
        JSONObject m=messages(i).optJSONObject(j);
        return m==null ? "" : m.optString("content","");
    }
    // 只复制所选问题之前的完整轮次。原聊天和未发草稿都保留。
    int branch(int i,int before) {
        if (size()>=LIMIT || before<0 || before%2!=0 || before>=messages(i).length()) return -1;
        JSONArray copy=new JSONArray();
        for (int j=0;j<before;j++) copy.put(messages(i).opt(j));
        chats.put(copy);
        details.put(new JSONObject());
        int dest=size()-1;
        draft(dest,body(i,before));
        inheritProject(i,info(dest),before/2);
        rename(dest,"分支 · "+title(i));
        put(info(dest),"updated",System.currentTimeMillis());
        return dest;
    }
    void inheritProject(int i,JSONObject dest,int turns) {
        put(dest,"project",info(i).opt("project"));
        TurnSelection.inheritExclusions(info(i),dest,turns);
    }
    void clearHistory(boolean accountChange) {
        for(String key:new String[]{"chats","details","compose","ledger",RequestLog.KEY,"activityYear"})
            state.remove(key);
        if(accountChange) {
            state.remove("projects");
            state.remove(Memories.KEY);
            state.remove("profiles");
            state.remove("limits");
            state.remove("prices");
        }
    }
    void complete(int i,String prompt,String reply) throws JSONException {
        complete(i,prompt,reply,null);
    }
    void complete(int i,String prompt,String reply,Thought thought) throws JSONException {
        JSONObject user=Relay.message("user",prompt), assistant=Relay.message("assistant",reply);
        if(thought!=null) thought.save(assistant);
        if(i==size()) {
            draft(i,"");
            chats.put(new JSONArray());
            details.put(new JSONObject());
        }
        messages(i).put(user).put(assistant);
        draft(i,"");
        put(info(i),"updated",System.currentTimeMillis());
    }
    static final class Hit {
        final int index,line;
        final String preview;
        Hit(int i,int j,String s) { index=i; line=j; preview=s; }
    }
    // 只扫描可见空间。标题、草稿和同一消息的多次出现各自只占一行。
    private void matches(List<Hit> out,int i,Pattern pattern,int limit) {
        String d=draft(i);
        if(pattern==null) {
            String end=body(i,messages(i).length()-1);
            out.add(new Hit(i,-1,d.isEmpty()?plain(end,0):"草稿 · "+snippet(d,0)));
            return;
        }
        int before=out.size();
        Matcher dm=pattern.matcher(d);
        if(dm.find()) out.add(new Hit(i,-1,"草稿 · "+snippet(d,dm.start())));
        for(int j=messages(i).length()-1;j>=0 && out.size()<limit;j--) {
            String s=body(i,j);
            Matcher m=pattern.matcher(s);
            if(!m.find()) continue;
            String role=j%2==1?"回复":"提问";
            out.add(new Hit(i,j,"第 "+(j/2+1)+" 轮"+role+" · "+plain(s,m.start())));
        }
        if(out.size()==before && pattern.matcher(title(i)).find())
            out.add(new Hit(i,-1,snippet(body(i,0),0)));
    }

    boolean archived(int i) { return info(i).optBoolean("archived"); }
    void toggleArchive(int i) { put(info(i),"archived",!archived(i)); }
    int archiveCount() {
        int count=0;
        for(int i=0;i<size();i++) if(archived(i) && !trash(i)) count++;
        return count;
    }

    boolean extended(int index) {
        return index>=0 && index<size() && info(index).optBoolean("extendedContext",false);
    }
    void extended(int index,boolean enabled) {
        if(index<0 || index>=size() || trash(index)) throw new IllegalArgumentException();
        put(info(index),"extendedContext",enabled?Boolean.TRUE:null);
    }

    // 历史条数与实际请求的正文预算分开。保留原先超长正文的存储量级。
    static boolean canContinue(JSONArray history) {
        if(history.length()<80) return true;
        if(history.length()>=800) return false;
        long used=0;
        for(int n=0;n<history.length();n++) {
            JSONObject line=history.optJSONObject(n);
            if(line==null) return false;
            used+=line.optString("content","").length();
            used+=line.optString(Thought.SUMMARY,"").length()+line.optString(Thought.DETAIL,"").length();
        }
        return used<=39L*(8000+64000+Thought.LIMIT);
    }

    private static String plain(String value,int position) {
        return snippet(value,position).replace("**","").replace("`","").replaceFirst("^#{1,6} +","");
    }
    static String snippet(String text,int position) {
        int left=Math.max(0,position-9), right=Math.min(text.length(),left+88);
        if(left>0 && Character.isLowSurrogate(text.charAt(left))) left--;
        if(right<text.length() && Character.isLowSurrogate(text.charAt(right))) right--;
        return (left>0?"…":"")+text.substring(left,right).replace('\n',' ').replace('\r',' ').trim();
    }
    List<Hit> list(boolean deleted,Pattern pattern) {
        return list(deleted,false,pattern,Integer.MAX_VALUE);
    }
    List<Hit> list(boolean deleted,boolean archiveOnly,Pattern pattern,int limit) {
        return list(deleted,archiveOnly,pattern,limit,null);
    }
    List<Hit> list(boolean deleted,boolean archiveOnly,Pattern pattern,int limit,String project) {
        List<Integer> indices=new ArrayList<>();
        for(int i=0;i<size();i++) {
            if(project!=null && !project.equals(info(i).opt("project"))) continue;
            if(trash(i)!=deleted) continue;
            if(!deleted && (archiveOnly || pattern==null) && archived(i)!=archiveOnly) continue;
            indices.add(i);
        }
        indices.sort((a,b)->{
            int order=deleted?0:Boolean.compare(pinned(b),pinned(a));
            if(order==0) order=Long.compare(time(b),time(a));
            return order==0?Integer.compare(b,a):order;
        });
        List<Hit> hits=new ArrayList<>();
        for(int i:indices) {
            if(hits.size()>=limit) break;
            matches(hits,i,pattern,limit);
        }
        return hits;
    }
    String group(int i) {
        if (pinned(i)) return "置顶";
        long time=time(i);
        if(time<=0) return "更早";
        Calendar c=Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY,0); c.set(Calendar.MINUTE,0);
        c.set(Calendar.SECOND,0); c.set(Calendar.MILLISECOND,0);
        if(time>=c.getTimeInMillis()) return "今天";
        c.add(Calendar.DAY_OF_MONTH,-1);
        if(time>=c.getTimeInMillis()) return "昨天";
        c.add(Calendar.DAY_OF_MONTH,-5);
        return time>=c.getTimeInMillis()?"近七天":"更早";
    }
}
