package com.hlhaya.porta;

import java.time.LocalDate;
import java.util.Iterator;
import org.json.*;

/** 每次尝试只落一次日汇总。客户端无法判断服务端是否扣费，缺少用量不能补零。 */
final class RequestLog {
    static final String KEY="requestDays";
    enum Outcome {
        COMPLETED("completed"), FAILED("failed"), INTERRUPTED("interrupted"), CANCELLED("cancelled");
        final String field;
        Outcome(String field) { this.field=field; }
    }
    private final Spaces spaces;
    private final JSONObject scope;
    private final Runnable save;
    private boolean closed;
    private volatile boolean sent;
    private volatile long tokens=-1;

    RequestLog(Spaces spaces,Runnable save) {
        this.spaces=spaces;
        scope=spaces==null?null:spaces.active;
        this.save=save;
    }
    private final ActivityStats.Observation usageSnapshot=new ActivityStats.Observation();
    private volatile String model="";
    private volatile long start,first;
    void model(String name) { model=name; }
    void sending() { start=System.nanoTime(); sent=true; }
    void text() { if(first==0) first=System.nanoTime(); }
    static long total(JSONObject usage) {
        Object value=usage==null?null:usage.opt("total_tokens");
        if(!(value instanceof Number)) return -1;
        double n=((Number)value).doubleValue();
        return n>=0 && n<=Integer.MAX_VALUE && n==Math.rint(n)?(long)n:-1;
    }
    void observe(JSONObject usage) {
        usageSnapshot.read(usage);
        long value=total(usage);
        if(value>=0) tokens=value; // 流的多帧通常给出累计数，不能逐帧相加。
    }
    private static void add(JSONObject row,String name,long n) throws JSONException {
        long current=row.optLong(name,0);
        if(current>=0 && current<=Long.MAX_VALUE-n) row.put(name,current+n);
    }
    // 主线程串行收尾。停止与迟到结果共用同一票据。
    void finish(Outcome outcome) {
        if(closed) return;
        closed=true;
        if(scope==null || scope!=spaces.active) return;
        LocalDate now=Spaces.today();
        try {
            JSONObject days=scope.optJSONObject(KEY);
            if(days==null) scope.put(KEY,days=new JSONObject());
            String day=now.toString(), start=now.minusDays(89).toString();
            Iterator<String> keys=days.keys();
            while(keys.hasNext()) {
                String key=keys.next();
                if(key.compareTo(start)<0 || key.compareTo(day)>0) keys.remove();
            }
            JSONObject row=days.optJSONObject(day);
            if(row==null) days.put(day,row=new JSONObject().put("date",day));
            add(row,outcome.field,1);
            // 请求已交给网络层但未成功完成，只有账单能确认费用。
            if(sent && outcome!=Outcome.COMPLETED) add(row,"possiblyBilled",1);
            long observed=tokens;
            if(observed>=0) {
                add(row,"reported",1);
                add(row,"knownTokens",observed);
            }
            ActivityStats.record(scope,now,model,outcome,usageSnapshot,this.start,first,System.nanoTime());
            if(spaces.linked()) { spaces.report=null; spaces.end=null; }
        } catch(JSONException invalid) { return; }
        if(outcome!=Outcome.COMPLETED && save!=null) save.run();
    }
    static JSONArray days(JSONObject space) {
        JSONArray result=new JSONArray();
        JSONObject days=space.optJSONObject(KEY);
        if(days==null) return result;
        LocalDate now=Spaces.today();
        for(int i=0;i<90;i++) {
            JSONObject row=days.optJSONObject(now.minusDays(i).toString());
            if(row!=null) try { result.put(new JSONObject(row.toString())); }
            catch(JSONException invalid) { /* 单日损坏不影响其他日期。 */ }
        }
        return result;
    }
}
