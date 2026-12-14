package com.hlhaya.porta;

import java.util.*;
import java.util.regex.*;
import org.json.*;

/** 延续旧版聊天数组。展示信息与草稿单独存放，绝不作为模型消息。 */
final class ChatBook {
    static final int LIMIT = 100;
    final JSONArray chats, details;
    private final JSONObject state;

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
    private static void put(JSONObject obj,String key,Object value) {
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
        rename(dest,"分支 · "+title(i));
        put(info(dest),"updated",System.currentTimeMillis());
        return dest;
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
    private Hit hit(int i,Pattern pattern) {
        String d=draft(i);
        if(pattern==null) {
            String end=body(i,messages(i).length()-1);
            return new Hit(i,-1,d.isEmpty()?plain(end,0):"草稿 · "+snippet(d,0));
        }
        boolean titleMatch=pattern.matcher(title(i)).find();
        for(int j=0;j<messages(i).length();j++) {
            String s=body(i,j);
            Matcher m=pattern.matcher(s);
            if(m.find()) return new Hit(i,j,j%2==1?plain(s,m.start()):snippet(s,m.start()));
        }
        Matcher dm=pattern.matcher(d);
        if(dm.find()) return new Hit(i,-1,"草稿 · "+snippet(d,dm.start()));
        return titleMatch ? new Hit(i,-1,snippet(body(i,0),0)) : null;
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
        List<Hit> hits=new ArrayList<>();
        for (int i=0;i<size();i++) {
            if (trash(i)!=deleted) continue;
            Hit h=hit(i,pattern);
            if(h!=null) hits.add(h);
        }
        hits.sort((a,b)-> {
            int order=deleted?0:Boolean.compare(pinned(b.index),pinned(a.index));
            if(order==0) order=Long.compare(time(b.index),time(a.index));
            return order==0?Integer.compare(b.index,a.index):order;
        });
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
