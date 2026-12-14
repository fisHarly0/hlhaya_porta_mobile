package com.hlhaya.porta;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.json.*;

/** Legacy data stays at the root. Official credentials and reports live only in memory. */
final class Spaces {
    static final String BASE="https://api.hlhaya.cn/v1";
    final JSONObject local;
    private String secret="";
    JSONObject active;
    JSONObject report;
    LocalDate end;
    Spaces(JSONObject data) { local=active=data; }
    boolean linked() { return active!=local; }
    String key() { return linked()?secret:local.optString("key",""); }
    String base() { return linked()?BASE:local.optString("base",""); }

    void connect(String key,String[] ids) throws Exception {
        Relay.checkKey(key);
        if(ids.length==0) throw new Relay.Problem("没有可用的官方模型。");
        String scope=android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256")
                .digest((BASE+"\n"+key).getBytes(StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);
        JSONObject profiles=local.optJSONObject("official");
        if(profiles==null) local.put("official",profiles=new JSONObject());
        JSONObject space=profiles.optJSONObject(scope);
        if(space==null) {
            space=new JSONObject().put("theme",active.optInt("theme")).put("stream",active.optBoolean("stream",true));
            profiles.put(scope,space);
        }
        String selected=space.optString("model");
        if(!Arrays.asList(ids).contains(selected)) selected=ids[0];
        space.put("models",new JSONArray(Arrays.asList(ids))).put("model",selected);
        report=null; end=null; secret=key; active=space;
    }
    void leave() { active=local; secret=""; report=null; end=null; }

    static LocalDate today() { return LocalDate.now(ZoneId.of("Asia/Taipei")); }
    static String route(LocalDate end) {
        return "usage?days=90&timezone=Asia%2FTaipei&start_date="+end.minusDays(89)+"&end_date="+end;
    }
    static boolean denied(JSONObject data) {
        return !data.optBoolean("isValid",true) || !"active".equals(data.optString("status","active"));
    }
    static String balance(JSONObject data) {
        if(data==null) return "额度暂不可用";
        boolean limited="quota_limited".equals(data.optString("mode"));
        if(!limited && !"unrestricted".equals(data.optString("mode"))) return "额度暂不可用";
        boolean wallet=!limited && data.has("balance");
        JSONObject quota=limited?data.optJSONObject("quota"):null;
        Object amount=(quota==null?data:quota).opt(wallet?"balance":"remaining");
        String label=limited?"密钥剩余额度":wallet?"钱包余额":"订阅剩余额度";
        if(!(amount instanceof Number) || !"USD".equals(data.optString("unit","USD"))) return label+"  —";
        if(!wallet && !limited && ((Number)amount).doubleValue()==-1) return "订阅额度不限";
        return label+"  "+money(amount);
    }
    static String money(Object amount) {
        if(!(amount instanceof Number)) return "—";
        double n=((Number)amount).doubleValue();
        if(!Double.isFinite(n)) return "—";
        if(n>0 && n<0.0001) return "< 0.0001 USD";
        return String.format(Locale.US,n!=0 && Math.abs(n)<1?"%.4f USD":"%,.2f USD",n);
    }
    // No guessing dates from the last edit of an old conversation.
    void record(JSONObject reply) throws JSONException {
        if(linked()) { report=null; end=null; return; }
        LocalDate now=today();
        JSONObject ledger=local.optJSONObject("ledger");
        if(ledger==null) local.put("ledger",ledger=new JSONObject());
        Iterator<String> keys=ledger.keys();
        while(keys.hasNext()) if(keys.next().compareTo(now.minusDays(89).toString())<0) keys.remove();
        String day=now.toString();
        JSONObject row=ledger.optJSONObject(day);
        if(row==null) ledger.put(day,row=new JSONObject().put("date",day).put("total_tokens",0));
        row.put("requests",row.optLong("requests")+1);
        JSONObject usage=reply.optJSONObject("usage");
        if(row.has("total_tokens") && usage!=null && usage.opt("total_tokens") instanceof Number)
            row.put("total_tokens",row.optLong("total_tokens")+usage.optLong("total_tokens"));
        else row.remove("total_tokens");
    }
    JSONArray days() {
        if(linked()) return report==null?null:report.optJSONArray("daily_usage");
        JSONArray list=new JSONArray();
        JSONObject ledger=local.optJSONObject("ledger");
        if(ledger!=null) for(Iterator<String> it=ledger.keys();it.hasNext();) list.put(ledger.optJSONObject(it.next()));
        return list;
    }
}
