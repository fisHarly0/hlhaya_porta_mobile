package com.hlhaya.porta;

import java.time.LocalDate;
import java.util.*;
import org.json.*;

/** Per-space local estimates. Keep coverage counts to distinguish a zero from a missing field. */
final class ActivityStats {
    private static final String KEY="activityYear";
    private static final long MAX=9007199254740991L;
    private static final String[] SUMS={"attempts","completed","failed","interrupted","cancelled","possiblyBilled",
            "input","output","cache","written","withInput","withOutput","withCache","eligibleCache","eligibleInput",
            "sent","durationMs","firstCount","firstMs","priced","estimatedNanoUSD"};
    private static long count(JSONObject row,String key) {
        if(row==null || !(row.opt(key) instanceof Number)) return -1;
        double value=((Number)row.opt(key)).doubleValue();
        return value>=0 && value<=Integer.MAX_VALUE && value==Math.rint(value)?(long)value:-1;
    }
    private static JSONObject child(JSONObject parent,String key) throws JSONException {
        JSONObject object=parent.optJSONObject(key);
        if(object==null) parent.put(key,object=new JSONObject());
        return object;
    }
    private static void add(JSONObject row,String field,long n) throws JSONException {
        if(n>=0) row.put(field,Math.min(MAX,row.optLong(field)+n));
    }
    static final class Observation {
        long input=-1,output=-1,cache=-1,write=-1;
        boolean separate;
        synchronized void read(JSONObject raw) {
            if(raw==null) return;
            long in=count(raw,"prompt_tokens"),out=count(raw,"completion_tokens");
            long hit=count(raw.optJSONObject("prompt_tokens_details"),"cached_tokens");
            if(hit<0) hit=count(raw,"cache_read");
            if(hit<0) hit=count(raw,"prompt_cache_hit_tokens");
            long newCache=count(raw,"cache_write");
            if(in>=0) input=in;
            if(out>=0) output=out;
            if(hit>=0) cache=hit;
            if(newCache>=0) write=newCache;
            separate|=raw.optBoolean("separate_cache");
        }
        synchronized void addTo(JSONObject row,JSONObject price) throws JSONException {
            if(input>=0) { add(row,"input",input); add(row,"withInput",1); }
            if(output>=0) { add(row,"output",output); add(row,"withOutput",1); }
            if(write>=0) add(row,"written",write);
            long denominator=separate?input+cache+write:input;
            if(cache>=0) {
                add(row,"cache",cache); add(row,"withCache",1);
                if(input>=0 && (!separate || write>=0) && cache<=denominator) {
                    add(row,"eligibleCache",cache); add(row,"eligibleInput",denominator);
                }
            }
            if(price==null || input<0 || output<0 || separate && (cache<0 || write<0)) return;
            double nanos=1000*(denominator*price.getDouble("input")+output*price.getDouble("output"));
            if(nanos>=0 && nanos<=MAX-row.optLong("estimatedNanoUSD")) {
                add(row,"estimatedNanoUSD",Math.round(nanos)); add(row,"priced",1);
            }
        }
    }
    static void price(JSONObject state,String model,double input,double output) throws JSONException {
        if(!Relay.validModel(model) || !(input>=0 && input<=1000000 && output>=0 && output<=1000000))
            throw new IllegalArgumentException();
        JSONObject prices=child(state,"prices");
        if(prices.length()>=100 && !prices.has(model)) throw new IllegalStateException();
        prices.put(model,new JSONObject().put("input",input).put("output",output));
    }
    static void limits(JSONObject state,double daily,double monthly) throws JSONException {
        if(!(daily>=0 && daily<=1000000 && monthly>=0 && monthly<=1000000)) throw new IllegalArgumentException();
        state.put("limits",new JSONObject().put("daily",Math.ceil(daily*1e9)).put("monthly",Math.ceil(monthly*1e9)));
    }
    static void guard(JSONObject state,String model,boolean temporary) throws Relay.Problem {
        JSONObject limits=state.optJSONObject("limits");
        if(limits==null || limits.optLong("daily")==0 && limits.optLong("monthly")==0) return;
        JSONObject prices=state.optJSONObject("prices");
        if(temporary || prices==null || prices.optJSONObject(model)==null)
            throw new Relay.Problem("已启用本机预算，临时对话或未设单价的模型无法估算费用。");
        LocalDate today=Spaces.today();
        JSONObject year=state.optJSONObject(KEY);
        if(year==null) return;
        long daily=limits.optLong("daily"),monthly=limits.optLong("monthly"),sum=0;
        for(int n=0;n<today.getDayOfMonth();n++) {
            if(n>0 && monthly==0) break;
            JSONObject day=year.optJSONObject(today.minusDays(n).toString());
            if(day==null) continue;
            long cost=0;
            for(Iterator<String> it=day.keys();it.hasNext();) {
                JSONObject row=day.optJSONObject(it.next());
                if(row==null || row.optLong("sent")>row.optLong("priced"))
                    throw new Relay.Problem("本期存在未知费用，请先核对账单和本机预算。");
                cost=Math.min(MAX,cost+row.optLong("estimatedNanoUSD"));
            }
            sum=Math.min(MAX,sum+cost);
            if(n==0 && daily>0 && cost>=daily || monthly>0 && sum>=monthly)
                throw new Relay.Problem("已达到本机预算，请核对费用和预算设置。");
        }
    }
    static void record(JSONObject state,LocalDate now,String model,RequestLog.Outcome outcome,Observation usage,
                       long start,long first,long end) throws JSONException {
        if(!Relay.validModel(model)) return;
        JSONObject year=child(state,KEY);
        String day=now.toString(),cutoff=now.minusDays(364).toString();
        for(Iterator<String> it=year.keys();it.hasNext();) {
            String key=it.next();
            if(key.compareTo(cutoff)<0 || key.compareTo(day)>0) it.remove();
        }
        JSONObject models=child(year,day);
        JSONObject row=child(models,models.has(model) || models.length()<64?model:"");
        add(row,"attempts",1); add(row,outcome.field,1);
        if(start!=0) {
            add(row,"sent",1); add(row,"durationMs",Math.max(0,(end-start)/1000000L));
            if(first!=0) { add(row,"firstCount",1); add(row,"firstMs",Math.max(0,(first-start)/1000000L)); }
            if(outcome!=RequestLog.Outcome.COMPLETED) add(row,"possiblyBilled",1);
            JSONObject prices=state.optJSONObject("prices");
            usage.addTo(row,prices==null?null:prices.optJSONObject(model));
        }
    }
    private static void merge(JSONObject target,JSONObject row) throws JSONException {
        for(String key:SUMS) if(row.has(key)) add(target,key,row.getLong(key));
    }
    private static JSONObject ratios(JSONObject row) throws JSONException {
        if(row.optLong("eligibleInput")>0) row.put("cacheRatio",row.optDouble("eligibleCache",0)/row.getLong("eligibleInput"));
        if(row.optLong("firstCount")>0) row.put("averageFirstMs",row.getDouble("firstMs")/row.getLong("firstCount"));
        if(row.optLong("sent")>0) row.put("averageMs",row.getDouble("durationMs")/row.getLong("sent"));
        if(row.optLong("attempts")>0) row.put("successRatio",row.optDouble("completed",0)/row.getLong("attempts"));
        if(row.optLong("priced")>0) row.put("estimatedUSD",row.getDouble("estimatedNanoUSD")/1e9);
        return row;
    }
    static JSONObject export(JSONObject state,int days,LocalDate end) throws JSONException {
        if(days<1 || days>365) throw new IllegalArgumentException();
        JSONObject year=state.optJSONObject(KEY),models=new JSONObject(),all=new JSONObject();
        JSONArray rows=new JSONArray();
        for(int n=days-1;n>=0;n--) {
            String key=end.minusDays(n).toString();
            JSONObject entries=year==null?null:year.optJSONObject(key);
            JSONObject day=new JSONObject().put("date",key);
            if(entries!=null) for(Iterator<String> it=entries.keys();it.hasNext();) {
                String model=it.next();
                JSONObject stats=entries.getJSONObject(model);
                merge(child(models,model),stats); merge(day,stats); merge(all,stats);
            }
            rows.put(ratios(day));
        }
        for(Iterator<String> it=models.keys();it.hasNext();) ratios(models.getJSONObject(it.next()));
        return new JSONObject().put("timezone","Asia/Taipei").put("days",rows).put("models",models).put("total",ratios(all));
    }
}
