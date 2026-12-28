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
    private String accountScope="";
    JSONObject active;
    JSONObject report;
    LocalDate end;
    Spaces(JSONObject data) { local=active=data; }
    boolean linked() { return active!=local; }
    Plaza plaza;
    long group;
    String key() { return plaza!=null?plaza.token():linked()?secret:local.optString("key",""); }
    String backupScope() throws Exception {
        if(plaza!=null) return "plaza:"+plaza.accountScope();
        if(linked() && accountScope.startsWith("uid:") && accountScope.length()>4) {
            return "plaza:"+Plaza.hash(Plaza.ISSUER+"\n"+accountScope.substring(4));
        }
        String id=linked() && !accountScope.isEmpty()?"account:"+accountScope:key();
        return ChatArchive.scope(linked(),base(),id);
    }
    void select(Plaza grant,long id,String model) throws Exception {
        JSONArray models=grant.models(id,model);
        JSONObject accounts=local.optJSONObject("plaza");
        if(accounts==null) local.put("plaza",accounts=new JSONObject());
        String scope=grant.accountScope();
        JSONObject space=accounts.optJSONObject(scope);
        JSONObject officialProfiles=local.optJSONObject("official");
        String officialUidScope=!grant.subject().isEmpty()?scopeHash("account:uid:"+grant.subject()):"";
        if(space==null && officialProfiles!=null && !officialUidScope.isEmpty()) {
            JSONObject moved=officialProfiles.optJSONObject(officialUidScope);
            if(moved!=null) {
                officialProfiles.remove(officialUidScope);
                space=moved;
                accounts.put(scope,space);
            }
        }
        if(space==null) {
            space=new JSONObject().put("theme",active.optInt("theme",1)).put("stream",active.optBoolean("stream",true));
            accounts.put(scope,space);
        }
        String legacyGroup=grant.scope(id);
        if(!scope.equals(legacyGroup)) migrate(space,accounts,legacyGroup);
        if(officialProfiles!=null && !officialUidScope.isEmpty()) {
            migrate(space,officialProfiles,officialUidScope);
        }
        space.put("model",model).put("models",models);
        secret=""; accountScope=""; active=space; group=id; plaza=grant;
        report=grant.report; end=today();
    }
    String base() { return linked()?BASE:local.optString("base",""); }

    void connect(String key,String[] ids) throws Exception {
        connect(key,ids,"",Collections.emptyList());
    }

    void connect(String key,String[] ids,String accountKey,Collection<String> legacyHints) throws Exception {
        String cleanedAccount=accountKey==null?"":accountKey.trim();
        if(plaza!=null && cleanedAccount.isEmpty()) throw new Relay.Denied();
        Relay.checkKey(key);
        if(ids.length==0) throw new Relay.Problem("没有可用的官方模型。");
        String scope=cleanedAccount.isEmpty()?scopeHash(key):scopeHash("account:"+cleanedAccount);
        JSONObject profiles=local.optJSONObject("official");
        if(profiles==null) local.put("official",profiles=new JSONObject());
        JSONObject space=profiles.optJSONObject(scope);
        JSONObject plazaAccounts=local.optJSONObject("plaza");
        String plazaUidScope=cleanedAccount.startsWith("uid:") && cleanedAccount.length()>4
                ? Plaza.hash(Plaza.ISSUER+"\n"+cleanedAccount.substring(4)) : "";
        if(space==null && plazaAccounts!=null && !plazaUidScope.isEmpty()) {
            JSONObject moved=plazaAccounts.optJSONObject(plazaUidScope);
            if(moved!=null) {
                plazaAccounts.remove(plazaUidScope);
                space=moved;
                profiles.put(scope,space);
            }
        }
        if(space==null) {
            space=new JSONObject().put("theme",active.optInt("theme",1)).put("stream",active.optBoolean("stream",true));
            profiles.put(scope,space);
        }
        if(plazaAccounts!=null && !plazaUidScope.isEmpty()) {
            migrate(space,plazaAccounts,plazaUidScope);
        }
        if(!cleanedAccount.isEmpty()) {
            migrate(space,profiles,scopeHash(key));
            if(legacyHints!=null) {
                for(String hint:legacyHints) {
                    if(hint==null || hint.trim().isEmpty()) continue;
                    String h=scopeHash(hint.trim());
                    if(!scope.equals(h)) migrate(space,profiles,h);
                }
            }
        }
        String selected=space.optString("model");
        if(!Arrays.asList(ids).contains(selected)) selected=ids[0];
        space.put("models",new JSONArray(Arrays.asList(ids))).put("model",selected);
        plaza=null; group=0; report=null; end=null; secret=key; accountScope=cleanedAccount; active=space;
    }
    void leave() { plaza=null; group=0; accountScope=""; active=local; secret=""; report=null; end=null; }

    private static String scopeHash(String material) throws Exception {
        return android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256")
                .digest((BASE+"\n"+material).getBytes(StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);
    }

    private static void migrate(JSONObject target,JSONObject owner,String oldKey) {
        if(owner==null || oldKey==null || oldKey.isEmpty()) return;
        JSONObject src=owner.optJSONObject(oldKey);
        if(src==null || src==target) return;
        mergeBucket(target,src);
        owner.remove(oldKey);
    }

    private static void mergeBucket(JSONObject target,JSONObject source) {
        try {
            JSONArray tChats=target.optJSONArray("chats");
            if(tChats==null) { tChats=new JSONArray(); target.put("chats",tChats); }
            JSONArray tDetails=target.optJSONArray("details");
            if(tDetails==null) { tDetails=new JSONArray(); target.put("details",tDetails); }
            while(tDetails.length()<tChats.length()) tDetails.put(new JSONObject());

            Set<String> seenCids=new HashSet<>();
            Set<String> seenSigs=new HashSet<>();
            for(int i=0;i<tChats.length();i++) {
                JSONObject d=tDetails.optJSONObject(i);
                String cid=d==null?"":d.optString("cid","");
                if(!cid.isEmpty()) seenCids.add(cid);
                JSONArray m=tChats.optJSONArray(i);
                if(m!=null && m.length()>0) seenSigs.add(m.toString());
            }

            JSONArray sChats=source.optJSONArray("chats");
            JSONArray sDetails=source.optJSONArray("details");
            if(sChats!=null) {
                for(int i=0;i<sChats.length() && tChats.length()<ChatBook.LIMIT;i++) {
                    JSONArray m=sChats.optJSONArray(i);
                    if(m==null || m.length()==0) continue;
                    JSONObject d=sDetails!=null && i<sDetails.length()?sDetails.optJSONObject(i):null;
                    String cid=d==null?"":d.optString("cid","");
                    String sig=m.toString();
                    if((!cid.isEmpty() && seenCids.contains(cid)) || seenSigs.contains(sig)) continue;
                    tChats.put(m);
                    tDetails.put(d!=null?d:new JSONObject());
                    if(!cid.isEmpty()) seenCids.add(cid);
                    seenSigs.add(sig);
                }
            }

            JSONArray sProjects=source.optJSONArray("projects");
            if(sProjects!=null && sProjects.length()>0) {
                JSONArray tProjects=target.optJSONArray("projects");
                if(tProjects==null) { tProjects=new JSONArray(); target.put("projects",tProjects); }
                Set<String> pids=new HashSet<>();
                for(int i=0;i<tProjects.length();i++) {
                    JSONObject p=tProjects.optJSONObject(i);
                    if(p!=null && !p.optString("id","").isEmpty()) pids.add(p.optString("id"));
                }
                for(int i=0;i<sProjects.length();i++) {
                    JSONObject p=sProjects.optJSONObject(i);
                    if(p==null) continue;
                    String pid=p.optString("id","");
                    if(!pid.isEmpty() && pids.add(pid)) tProjects.put(p);
                }
            }

            for(String field:new String[]{"memory","activityYear","profiles","prices","limits","reasoningEffort"}) {
                if(!target.has(field) && source.has(field)) target.put(field,source.opt(field));
            }
            if(target.optString("compose","").isEmpty() && !source.optString("compose","").isEmpty()) {
                target.put("compose",source.optString("compose"));
            }
        } catch(Exception ignored) { }
    }

    static LocalDate today() { return LocalDate.now(ZoneId.of("Asia/Taipei")); }
    static String route(LocalDate end) {
        return "usage?days=90&timezone=Asia%2FTaipei&start_date="+end.minusDays(89)+"&end_date="+end;
    }
    static boolean denied(JSONObject data) {
        return !data.optBoolean("isValid",true) || !"active".equals(data.optString("status","active"));
    }
    static boolean isWalletReport(JSONObject data) {
        return data!=null && "unrestricted".equals(data.optString("mode")) && data.has("balance");
    }
    static String balance(JSONObject data) {
        if(data==null) return "额度暂不可用";
        boolean limited="quota_limited".equals(data.optString("mode"));
        if(!limited && !"unrestricted".equals(data.optString("mode"))) return "额度暂不可用";
        boolean wallet=!limited && data.has("balance");
        JSONObject quota=limited?data.optJSONObject("quota"):null;
        Object amount=(quota==null?data:quota).opt(wallet?"balance":"remaining");
        String label=limited?"密钥剩余额度":wallet?"钱包余额":"订阅剩余额度";
        String unit=data.optString("unit","USD");
        if(!(amount instanceof Number) || !("USD".equals(unit) || "CNY".equals(unit))) return label+"  —";
        if(!wallet && !limited && ((Number)amount).doubleValue()==-1) return "订阅额度不限";
        return label+"  "+money(amount,unit);
    }
    static String money(Object amount) { return money(amount,"USD"); }
    private static String money(Object amount,String unit) {
        if(!(amount instanceof Number)) return "—";
        double n=((Number)amount).doubleValue();
        if(!Double.isFinite(n)) return "—";
        if(n>0 && n<0.0001) return "< 0.0001 "+unit;
        return String.format(Locale.US,n!=0 && Math.abs(n)<1?"%.4f %s":"%,.2f %s",n,unit);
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
        long tokens=RequestLog.total(usage);
        if(row.has("total_tokens") && tokens>=0 && row.optLong("total_tokens")<=Long.MAX_VALUE-tokens)
            row.put("total_tokens",row.optLong("total_tokens")+tokens);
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
