package com.hlhaya.porta;

import java.net.*;
import java.util.*;
import org.json.*;
import static com.hlhaya.porta.CoreChecks.check;

final class PlazaChecks {
    interface Action { void run() throws Exception; }
    static void denied(Action action) throws Exception {
        try { action.run(); throw new AssertionError("accepted invalid grant or route"); }
        catch(Exception expected) { check(true,"rejected"); }
    }
    static JSONObject group(long id,String model) throws Exception {
        return new JSONObject().put("id",id).put("name","group "+id).put("rate_multiplier",2)
                .put("user_rate_multiplier",0).put("private","hidden")
                .put("models",new JSONArray().put(new JSONObject().put("name",model)));
    }
    static void run() throws Exception {
        Plaza.Login login=new Plaza.Login();
        URI link=URI.create(login.url());
        Map<String,String> query=new HashMap<>();
        for(String pair:link.getRawQuery().split("&")) {
            String[] kv=pair.split("=",2);
            query.put(kv[0],URLDecoder.decode(kv[1],"UTF-8"));
        }
        check(link.toString().startsWith(Plaza.ISSUER+"/oauth/authorize?") &&
                "S256".equals(query.get("code_challenge_method")) && !query.containsKey("code_verifier"),"PKCE");
        String uri=Plaza.CALLBACK+"?code=0123456789abcdefghijkl&state="+query.get("state")+"&iss=https%3A%2F%2Fapi.hlhaya.cn";
        denied(()->login.consume(uri+"&state=fake"));
        denied(()->login.consume(uri.replace("api.hlhaya.cn","other.invalid")));
        denied(()->login.consume(uri+"extra"));
        String form=login.consume(uri);
        denied(()->login.consume(uri));
        check(Plaza.hash(form.split("code_verifier=")[1]).equals(query.get("code_challenge")),"verifier");
        String token="TEST-0123456789abcdefghijklmnopqrstu";
        JSONObject grant=new JSONObject().put("token_type","Bearer").put("scope",Plaza.SCOPE).put("sub","one")
                .put("access_token",token).put("expires_in",600);
        JSONArray groups=new JSONArray().put(group(11,"test")).put(group(22,"chat/wide"));
        JSONObject catalog=new JSONObject().put("groups",groups).put("sub","one");
        List<String> calls=new ArrayList<>();
        Plaza.Transport http=(path,post,bearer)->{
            calls.add(path);
            if(path.equals("/oauth/token") && post.equals(form) && bearer==null) return grant;
            if(path.equals("/api/v1/porta/model-plaza") && post==null && token.equals(bearer)) return catalog;
            if(path.equals("/oauth/revoke") && post.contains(token)) return new JSONObject();
            throw new AssertionError(path);
        };
        JSONObject wallet=new JSONObject().put("mode","unrestricted").put("unit","CNY").put("balance",0.1234);
        catalog.put("report",wallet);
        groups.getJSONObject(0).getJSONArray("models").getJSONObject(0).put("fixed_sale_rate",0.15);
        Plaza p=Plaza.exchange(http,form);
        check(Spaces.balance(p.report).contains("0.1234 CNY"),"station currency");
        check(p.list().getJSONObject(0).getJSONArray("models").getJSONObject(0).getDouble("fixed_sale_rate")==0.15,"fixed sale preserved");
        wallet.remove("unit"); p.refresh();
        check(p.report==null,"never guess currency");
        wallet.put("unit","CNY"); p.refresh();
        check(!p.list().toString().contains("hidden") && p.list().getJSONObject(0).getDouble("user_rate_multiplier")==0,"projection");
        p.list().getJSONObject(0).put("id",22);
        Spaces s=new Spaces(new JSONObject().put("key","original"));
        denied(()->s.select(p,22,"test"));
        check(!s.linked(),"no implicit login or fallback");
        s.select(p,11,"test");
        JSONObject first=s.active;
        first.put("compose","private draft");
        String backup=s.backupScope();
        Relay r=new Relay().bind(s);
        JSONObject payload=Relay.payload("test",new JSONArray(),"hello",true);
        denied(()->r.endpoint(s.base(),s.key(),"chat/completions",Relay.payload("test",new JSONArray(),"hi",false,"private-image")));
        check(r.endpoint(s.base(),s.key(),"chat/completions",payload).equals(Plaza.API+"/chat/completions")
                && payload.getLong("group_id")==11,"scoped gateway");
        denied(()->r.endpoint(s.base(),s.key(),"models",null));
        denied(()->r.endpoint("https://example.org/v1",s.key(),"chat/completions",payload));
        denied(()->r.endpoint(s.base(),s.key(),"chat/completions",Relay.payload("chat/wide",new JSONArray(),"hi",false)));
        denied(()->r.endpoint(s.base(),s.key(),"chat/completions",payload));
        s.select(p,22,"chat/wide");
        check(backup.equals(s.backupScope()) && first==s.active && "private draft".equals(s.active.optString("compose")),"same-account cross-group continuity");
        check(s.group==22 && "chat/wide".equals(s.active.optString("model")),"group model updated");
        // Different hlhaya account strictly isolates history & drafts
        String otherToken="TEST-OTHER-9876543210abcdefghijklmnopq";
        JSONObject otherGrant=new JSONObject().put("token_type","Bearer").put("scope",Plaza.SCOPE).put("sub","two")
                .put("access_token",otherToken).put("expires_in",600);
        JSONObject otherCatalog=new JSONObject().put("groups",groups).put("sub","two");
        Plaza.Transport otherHttp=(path,post,bearer)->{
            if(path.equals("/api/v1/porta/model-plaza") && otherToken.equals(bearer)) return otherCatalog;
            if(path.equals("/oauth/revoke")) return new JSONObject();
            throw new AssertionError(path);
        };
        Plaza other=Plaza.adopt(otherHttp,otherGrant,System.nanoTime());
        s.select(other,22,"chat/wide");
        check(!backup.equals(s.backupScope()) && first!=s.active && !s.active.has("compose"),"cross-account isolation");
        other.revoke();
        s.leave();
        check(!s.local.toString().contains(token) && "original".equals(s.key()),"no grant on disk");
        p.revoke();
        denied(()->s.select(p,11,"test"));
        check(calls.size()==5 && Collections.frequency(calls,"/api/v1/porta/model-plaza")==3,"no key created");
        Plaza again=Plaza.exchange(http,form);
        s.select(again,11,"test");
        check(first==s.active && backup.equals(s.backupScope()),"relogin scope");
        groups.put(group(11,"duplicate"));
        denied(again::refresh);
        denied(()->again.models(11,"test"));
        groups.remove(2);
        catalog.put("sub","other");
        denied(()->Plaza.exchange(http,form));
        catalog.put("sub","one"); grant.put("scope","admin");
        denied(()->Plaza.exchange(http,form));
    }
}
