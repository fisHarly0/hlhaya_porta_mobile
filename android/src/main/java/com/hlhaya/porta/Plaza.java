package com.hlhaya.porta;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Official login has no configurable issuer, redirect destination or client secret. */
final class Plaza {
    static final String ISSUER="https://api.hlhaya.cn", API=ISSUER+"/api/v1/porta";
    static final String CALLBACK=ISSUER+"/porta/android/callback", CLIENT="porta-android";
    static final String SCOPE="profile:read models:read balance:read chat:invoke";
    interface Transport { JSONObject send(String path,String form,String bearer) throws Exception; }
    static final Transport HTTPS=(path,form,bearer)->{
        HttpsURLConnection c=(HttpsURLConnection)new URL(ISSUER+path).openConnection();
        try {
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setConnectTimeout(10000); c.setReadTimeout(15000);
            if(bearer!=null) c.setRequestProperty("Authorization","Bearer "+bearer);
            if(form!=null) {
                byte[] bytes=form.getBytes(StandardCharsets.UTF_8);
                c.setRequestMethod("POST");
                c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream out=c.getOutputStream()) { out.write(bytes); }
            }
            int code=c.getResponseCode();
            if(code<200 || code>=300) throw Relay.status(code);
            if("/oauth/revoke".equals(path)) return new JSONObject();
            try(InputStream in=c.getInputStream(); ByteArrayOutputStream buffer=new ByteArrayOutputStream()) {
                byte[] bytes=new byte[8192];
                for(int n;(n=in.read(bytes))!=-1;) {
                    if(buffer.size()+n>2097152) throw new IOException();
                    buffer.write(bytes,0,n);
                }
                return new JSONObject(StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(buffer.toByteArray())).toString());
            }
        } finally { c.disconnect(); }
    };
    static String encode(byte[] raw) { return Base64.getUrlEncoder().withoutPadding().encodeToString(raw); }
    static String hash(String value) throws Exception {
        return encode(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    }
    private static String nonce() {
        byte[] bytes=new byte[32]; new SecureRandom().nextBytes(bytes); return encode(bytes);
    }
    private static String esc(String text) throws Exception { return URLEncoder.encode(text,"UTF-8"); }
    static final class Login {
        private final String state=nonce(), verifier=nonce();
        private final long start=System.nanoTime();
        private boolean used;
        String url() throws Exception {
            return ISSUER+"/oauth/authorize?response_type=code&client_id="+CLIENT+"&scope="+esc(SCOPE)+
                    "&redirect_uri="+esc(CALLBACK)+"&state="+state+"&code_challenge_method=S256&code_challenge="+hash(verifier);
        }
        synchronized String consume(String uri) throws Exception {
            if(used || (System.nanoTime()-start)>=300000000000L || uri==null || uri.length()>4096 ||
                    !uri.startsWith(CALLBACK+"?") || uri.indexOf('#')>=0) throw new IllegalArgumentException();
            Map<String,String> fields=new HashMap<>();
            for(String pair:uri.substring(CALLBACK.length()+1).split("&")) {
                String[] kv=pair.split("=",2);
                if(kv.length!=2 || fields.put(URLDecoder.decode(kv[0],"UTF-8"),URLDecoder.decode(kv[1],"UTF-8"))!=null)
                    throw new IllegalArgumentException();
            }
            if(!state.equals(fields.get("state")) || !ISSUER.equals(fields.get("iss"))) throw new IllegalArgumentException();
            used=true;
            String code=fields.get("code");
            if(fields.containsKey("error") || code==null || !code.matches("[A-Za-z0-9._~-]{16,512}")) throw new Relay.Denied();
            return "grant_type=authorization_code&client_id="+CLIENT+"&redirect_uri="+esc(CALLBACK)+
                    "&code="+esc(code)+"&code_verifier="+verifier;
        }
    }

    private final Transport transport;
    private volatile String token;
    private final String subject;
    private volatile long deadline;
    private volatile long wallDeadlineMs;
    private volatile JSONArray groups=new JSONArray();
    JSONObject report;
    static Plaza exchange(Transport transport,String form) throws Exception {
        long start=System.nanoTime();
        return adopt(transport,transport.send("/oauth/token",form,null),start);
    }
    static Plaza adopt(Transport transport,JSONObject grant,long start) throws Exception {
        Plaza session=new Plaza(transport,grant,start);
        try { session.refresh(); return session; }
        catch(Exception e) { session.revoke(); throw e; }
    }
    private Plaza(Transport transport,JSONObject grant,long start) throws Exception {
        this.transport=transport;
        token=field(grant,"access_token");
        subject=field(grant,"sub");
        long ttl=positive(grant,"expires_in");
        if(!token.matches("[a-zA-Z0-9._~-]{32,1024}") || !subject.matches("[a-zA-Z0-9._~-]{1,128}") ||
                !"Bearer".equals(grant.opt("token_type")) || !SCOPE.equals(grant.opt("scope")) || ttl>3600)
            throw new Relay.Denied();
        deadline=start+ttl*1000000000L;
        wallDeadlineMs=System.currentTimeMillis()+ttl*1000L;
    }
    synchronized void replaceGrant(JSONObject grant,long start) throws Exception {
        String nextToken=field(grant,"access_token");
        String nextSub=field(grant,"sub");
        long ttl=positive(grant,"expires_in");
        if(!nextToken.matches("[a-zA-Z0-9._~-]{32,1024}") || !subject.equals(nextSub) ||
                !"Bearer".equals(grant.opt("token_type")) || !SCOPE.equals(grant.opt("scope")) || ttl>3600)
            throw new Relay.Denied();
        token=nextToken;
        deadline=start+ttl*1000000000L;
        wallDeadlineMs=System.currentTimeMillis()+ttl*1000L;
    }
    private static String field(JSONObject data,String key) throws Exception {
        if(!(data.opt(key) instanceof String)) throw new Relay.Denied();
        return data.getString(key);
    }
    private static long positive(JSONObject data,String key) throws Exception {
        Object raw=data.opt(key);
        if(!(raw instanceof Number)) throw new Relay.Denied();
        double n=((Number)raw).doubleValue();
        if(!(n>0 && n<=9007199254740991L && n==Math.rint(n))) throw new Relay.Denied();
        return (long)n;
    }
    private static String name(JSONObject data) throws Exception {
        String value=field(data,"name");
        if(!Relay.validModel(value) || !value.equals(value.trim())) throw new Relay.Denied();
        return value;
    }
    private static void rate(JSONObject source,JSONObject target,String key,boolean required) throws Exception {
        if(!required && source.isNull(key)) return;
        Object value=source.opt(key);
        if(!(value instanceof Number) || !Double.isFinite(((Number)value).doubleValue()) || ((Number)value).doubleValue()<0)
            throw new Relay.Denied();
        target.put(key,value);
    }
    private static void optionalLabel(JSONObject source,JSONObject target,String key) throws JSONException {
        Object value=source.opt(key);
        if(value instanceof String) {
            String clean=((String)value).trim();
            if(Relay.validModel(clean)) target.put(key,clean);
        }
    }
    private static void optionalPositiveLong(JSONObject source,JSONObject target,String key,long max) throws JSONException {
        Object value=source.opt(key);
        if(value instanceof Number) {
            double n=((Number)value).doubleValue();
            if(n>0 && n<=max && n==Math.rint(n)) target.put(key,(long)n);
        }
    }
    private static void optionalNonNegDouble(JSONObject source,JSONObject target,String key) throws JSONException {
        Object value=source.opt(key);
        if(value instanceof Number) {
            double n=((Number)value).doubleValue();
            if(Double.isFinite(n) && n>=0) target.put(key,n);
        }
    }
    String token() { return remaining()<=0L?"":token; }
    long remaining() {
        if(token.isEmpty()) return 0L;
        long monoLeft=Math.max(0L,(deadline-System.nanoTime())/1000000L);
        long wallLeft=Math.max(0L,wallDeadlineMs-System.currentTimeMillis());
        return Math.min(monoLeft,wallLeft);
    }
    long renewDelayMs() { long left=remaining(); return left<=60000L?0L:left-60000L; }
    boolean needsRenew() { return remaining()<=60000L; }
    String subject() { return subject; }
    String accountScope() throws Exception { return hash(ISSUER+"\n"+subject); }
    String scope(long group) throws Exception { return hash(ISSUER+"\n"+subject+"\n"+group); }
    void refresh() throws Exception {
        groups=new JSONArray(); report=null;
        String access=token();
        if(access.isEmpty()) throw new Relay.Denied();
        JSONObject data=transport.send("/api/v1/porta/model-plaza",null,access);
        if(!subject.equals(data.opt("sub"))) throw new Relay.Denied();
        JSONArray rows=data.getJSONArray("groups"), result=new JSONArray();
        if(rows.length()>256) throw new Relay.Denied();
        Set<Long> ids=new HashSet<>();
        for(int i=0;i<rows.length();i++) {
            JSONObject row=rows.getJSONObject(i);
            long id=positive(row,"id");
            JSONArray source=row.getJSONArray("models"), models=new JSONArray();
            if(!ids.add(id) || source.length()<1 || source.length()>1000) throw new Relay.Denied();
            JSONObject clean=new JSONObject().put("id",id).put("name",name(row)).put("models",models);
            rate(row,clean,"rate_multiplier",true); rate(row,clean,"user_rate_multiplier",false);
            Set<String> names=new HashSet<>();
            for(int j=0;j<source.length();j++) {
                JSONObject m=source.getJSONObject(j);
                String label=name(m);
                if(!names.add(label)) throw new Relay.Denied();
                JSONObject item=new JSONObject().put("name",label);
                rate(m,item,"rate_multiplier",false);
                rate(m,item,"fixed_sale_rate",false);
                optionalLabel(m,item,"display_name");
                optionalLabel(m,item,"provider");
                optionalPositiveLong(m,item,"context_window",100_000_000L);
                optionalNonNegDouble(m,item,"input_price");
                optionalNonNegDouble(m,item,"output_price");
                models.put(item);
            }
            result.put(clean);
        }
        if(!access.equals(token())) throw new Relay.Denied();
        JSONObject wallet=data.optJSONObject("report");
        if(wallet!=null && "CNY".equals(wallet.opt("unit")) && "unrestricted".equals(wallet.opt("mode"))
                && wallet.opt("balance") instanceof Number && Double.isFinite(wallet.optDouble("balance"))) {
            // Do not let a currency-less or legacy report label this wallet as USD.
            report=new JSONObject().put("mode","unrestricted").put("unit","CNY").put("balance",wallet.get("balance"));
        }
        groups=result;
    }
    JSONArray list() throws JSONException { return token().isEmpty()?new JSONArray():new JSONArray(groups.toString()); }
    JSONArray models(long group,String model) throws Exception {
        JSONArray rows=groups;
        if(token().isEmpty()) throw new Relay.Denied();
        for(int i=0;i<rows.length();i++) {
            JSONObject row=rows.getJSONObject(i);
            if(row.getLong("id")!=group) continue;
            JSONArray a=row.getJSONArray("models"), names=new JSONArray();
            boolean found=false;
            for(int j=0;j<a.length();j++) {
                String value=a.getJSONObject(j).getString("name");
                if(model.equals(value)) found=true;
                names.put(value);
            }
            if(found) return names;
        }
        throw new Relay.Problem("请重新选择分组和模型。");
    }
    String firstModelInGroup(long group) {
        JSONArray rows=groups;
        for(int i=0;i<rows.length();i++) {
            JSONObject row=rows.optJSONObject(i);
            if(row==null || row.optLong("id")!=group) continue;
            JSONArray a=row.optJSONArray("models");
            if(a!=null && a.length()>0) {
                JSONObject first=a.optJSONObject(0);
                if(first!=null) return first.optString("name","");
            }
        }
        return "";
    }
    void revoke() {
        String old=token; token=""; deadline=0L; wallDeadlineMs=0L; groups=new JSONArray(); report=null;
        if(!old.isEmpty()) try { transport.send("/oauth/revoke","client_id="+CLIENT+"&token="+esc(old),null); }
        catch(Exception ignored) { /* Local logout wins even if the site is offline. */ }
    }
}
