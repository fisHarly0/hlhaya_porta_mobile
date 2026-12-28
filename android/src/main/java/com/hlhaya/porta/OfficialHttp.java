package com.hlhaya.porta;

import java.io.*;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Strictly pinned HTTPS JSON transport for api.hlhaya.cn without redirects or caching. */
final class OfficialHttp {
    static final String ISSUER = "https://api.hlhaya.cn";
    static final String USER_AGENT = "PortaAndroid/0.15.0";
    static final String AGREEMENT_COOKIE = "hlhaya_login_agreement";
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    static String sanitizeInput(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("[\\u00A0\\u200B-\\u200D\\uFEFF]", "").trim();
    }

    static String sanitizeEmail(String raw) {
        String s = sanitizeInput(raw);
        if (s.isEmpty()) return "";
        return s.replace('＠', '@').replace('。', '.').replace('．', '.')
            .replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    static String describeNetworkError(Exception error, String fallback) {
        if (error instanceof Relay.Problem) return error.getMessage();
        if (error instanceof java.net.SocketTimeoutException) {
            return "连接 api.hlhaya.cn 超时，请检查网络后重试。";
        }
        if (error instanceof java.net.UnknownHostException) {
            return "无法解析 api.hlhaya.cn，请检查网络或 DNS 设置。";
        }
        if (error instanceof javax.net.ssl.SSLException) {
            return "HTTPS 安全连接失败，请检查系统时间或网络代理后重试。";
        }
        if (error instanceof IOException) {
            return "网络连接中断，请稍后重试。";
        }
        return fallback;
    }

    static boolean isTransientSocketError(Exception e) {
        return e instanceof EOFException
            || e instanceof java.net.SocketException
            || e instanceof javax.net.ssl.SSLHandshakeException;
    }

    static JSONObject requestAuthPost(String path, JSONObject body, String cookie) throws Exception {
        try {
            return requestObject("POST", path, body, null, null, cookie);
        } catch (Exception first) {
            if (!isTransientSocketError(first)) throw first;
            try { Thread.sleep(250L); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); throw first; }
            return requestObject("POST", path, body, null, null, cookie);
        }
    }

    static JSONObject postAuthRefresh(String refreshToken) throws Exception {
        JSONObject body = new JSONObject().put("refresh_token", refreshToken);
        try {
            return requestObject("POST", "/api/v1/auth/refresh", body, null, null, null);
        } catch (IOException first) {
            // HyperOS GreezeManager unfreezes UID sockets ~200-400ms after screen unlock; pause briefly and retry once.
            try { Thread.sleep(350L); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); throw first; }
            return requestObject("POST", "/api/v1/auth/refresh", body, null, null, null);
        }
    }

    static final class RawResponse {
        final int status;
        final JSONObject json;
        final String agreementCookie;
        RawResponse(int status, JSONObject json, String agreementCookie) {
            this.status = status; this.json = json; this.agreementCookie = agreementCookie;
        }
    }

    static final class AgreementRequired extends Relay.Problem {
        AgreementRequired(String message) { super(message); }
    }

    static final class AgreementInfo {
        final boolean loaded, enabled, registrationEnabled, emailVerifyEnabled, promoCodeEnabled;
        final String revision, updatedAt;
        final List<JSONObject> docs;
        AgreementInfo(
            boolean loaded, boolean enabled, String revision, String updatedAt, List<JSONObject> docs,
            boolean registrationEnabled, boolean emailVerifyEnabled, boolean promoCodeEnabled
        ) {
            this.loaded = loaded; this.enabled = enabled; this.revision = revision;
            this.updatedAt = updatedAt; this.docs = docs;
            this.registrationEnabled = registrationEnabled;
            this.emailVerifyEnabled = emailVerifyEnabled;
            this.promoCodeEnabled = promoCodeEnabled;
        }
        JSONObject toJson() throws JSONException {
            JSONArray arr = new JSONArray();
            for (JSONObject d : docs) arr.put(d);
            return new JSONObject().put("loaded", loaded).put("enabled", enabled)
                .put("revision", revision).put("updatedAt", updatedAt).put("documents", arr)
                .put("registrationEnabled", registrationEnabled)
                .put("emailVerifyEnabled", emailVerifyEnabled)
                .put("promoCodeEnabled", promoCodeEnabled);
        }
    }

    static AgreementInfo fetchAgreement() throws Exception {
        JSONObject data;
        try {
            data = requestObject("GET", "/api/v1/settings/public", null, null, null, null);
        } catch (Exception first) {
            if (!isTransientSocketError(first)) throw first;
            data = requestObject("GET", "/api/v1/settings/public", null, null, null, null);
        }
        boolean enabled = data.optBoolean("login_agreement_enabled", false);
        String revision = data.optString("login_agreement_revision", "").trim();
        String updatedAt = data.optString("login_agreement_updated_at", "").trim();
        JSONArray rawDocs = data.optJSONArray("login_agreement_documents");
        List<JSONObject> docs = new ArrayList<>();
        if (rawDocs != null) {
            for (int i = 0; i < rawDocs.length() && docs.size() < 16; i++) {
                JSONObject d = rawDocs.optJSONObject(i);
                if (d == null) continue;
                String title = d.optString("title", "").trim();
                String content = d.optString("content_md", "");
                if (!title.isEmpty()) {
                    docs.add(new JSONObject().put("id", d.optString("id", "doc-" + i))
                        .put("title", title).put("content", content));
                }
            }
        }
        return new AgreementInfo(
            true, enabled && !docs.isEmpty() && !revision.isEmpty(), revision, updatedAt, docs,
            data.optBoolean("registration_enabled", true),
            data.optBoolean("email_verify_enabled", true),
            data.optBoolean("promo_code_enabled", true)
        );
    }

    static String acceptAgreement(String revision) throws Exception {
        JSONObject body = new JSONObject().put("revision", revision).put("accepted", true);
        RawResponse res;
        try {
            res = sendHttp("POST", "/api/v1/auth/login-agreement/accept", body, null, null, null);
        } catch (IOException first) {
            try { Thread.sleep(250L); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); throw first; }
            res = sendHttp("POST", "/api/v1/auth/login-agreement/accept", body, null, null, null);
        }
        if (res.status == 409) throw new AgreementRequired("站点服务条款已更新，请重新阅读并同意。");
        if (res.status < 200 || res.status >= 300) {
            String code = res.json != null ? res.json.optString("code", "") : "";
            String msg = res.json != null ? res.json.optString("message", "") : "";
            String reason = res.json != null ? res.json.optString("reason", "") : "";
            throw mapError(res.status, code, msg, reason, "/api/v1/auth/login-agreement/accept");
        }
        JSONObject data = res.json != null ? res.json.optJSONObject("data") : null;
        if (data != null && !data.optBoolean("required", true)) return "";
        if (res.agreementCookie == null || res.agreementCookie.isEmpty()) {
            throw new Relay.Problem("服务端未返回条款确认凭证，请稍后重试。");
        }
        return res.agreementCookie;
    }

    static JSONObject requestObject(String method, String path, JSONObject body, String bearer, String idempotencyKey) throws Exception {
        return requestObject(method, path, body, bearer, idempotencyKey, null);
    }

    static JSONObject requestObject(String method, String path, JSONObject body, String bearer, String idempotencyKey, String cookie) throws Exception {
        Object data = requestData(method, path, body, bearer, idempotencyKey, cookie);
        if (data instanceof JSONObject) return (JSONObject) data;
        throw new Relay.Problem("服务端返回格式异常，请稍后重试。");
    }

    static Object requestData(String method, String path, JSONObject body, String bearer, String idempotencyKey) throws Exception {
        return requestData(method, path, body, bearer, idempotencyKey, null);
    }

    static Object requestData(String method, String path, JSONObject body, String bearer, String idempotencyKey, String cookie) throws Exception {
        JSONObject env = requestRaw(method, path, body, bearer, idempotencyKey, cookie);
        Object rawCode = env.opt("code");
        if (rawCode instanceof Number && ((Number) rawCode).intValue() != 0) {
            throw mapError(((Number) rawCode).intValue(), "", env.optString("message", ""), env.optString("reason", ""), path);
        }
        if (rawCode instanceof String && !((String) rawCode).isEmpty()) {
            throw mapError(400, (String) rawCode, env.optString("message", ""), env.optString("reason", ""), path);
        }
        Object data = env.opt("data");
        return data == null || data == JSONObject.NULL ? new JSONObject() : data;
    }

    static JSONObject requestRaw(String method, String path, JSONObject body, String bearer, String idempotencyKey) throws Exception {
        return requestRaw(method, path, body, bearer, idempotencyKey, null);
    }

    static JSONObject requestRaw(String method, String path, JSONObject body, String bearer, String idempotencyKey, String cookie) throws Exception {
        RawResponse res = sendHttp(method, path, body, bearer, idempotencyKey, cookie);
        if (res.status < 200 || res.status >= 300) {
            String code = res.json != null ? res.json.optString("code", "") : "";
            String msg = res.json != null ? res.json.optString("message", "") : "";
            String reason = res.json != null ? res.json.optString("reason", "") : "";
            throw mapError(res.status, code, msg, reason, path);
        }
        return res.json != null ? res.json : new JSONObject();
    }

    static RawResponse sendHttp(String method, String path, JSONObject body, String bearer, String idempotencyKey) throws Exception {
        return sendHttp(method, path, body, bearer, idempotencyKey, null);
    }

    static RawResponse sendHttp(String method, String path, JSONObject body, String bearer, String idempotencyKey, String cookie) throws Exception {
        HttpsURLConnection c = (HttpsURLConnection) new URL(ISSUER + path).openConnection();
        try {
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            c.setRequestMethod(method);
            c.setRequestProperty("User-Agent", USER_AGENT);
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("Accept-Language", "zh-CN");
            if (bearer != null && !bearer.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + bearer);
            if (idempotencyKey != null && !idempotencyKey.isEmpty()) c.setRequestProperty("Idempotency-Key", idempotencyKey);
            if (cookie != null && !cookie.isEmpty()) c.setRequestProperty("Cookie", AGREEMENT_COOKIE + "=" + cookie);
            if (body != null) {
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                c.setRequestProperty("Content-Type", "application/json");
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream out = c.getOutputStream()) { out.write(bytes); }
            }
            int status = c.getResponseCode();
            String capturedCookie = extractAgreementCookie(c.getHeaderFields());
            InputStream stream = status >= 200 && status < 300 ? c.getInputStream() : c.getErrorStream();
            String text = readUtf8(stream);
            JSONObject json = null;
            if (!text.trim().isEmpty()) {
                try { json = new JSONObject(text); } catch (Exception ignored) { }
            }
            return new RawResponse(status, json, capturedCookie);
        } finally {
            c.disconnect();
        }
    }

    static String extractAgreementCookie(Map<String, List<String>> headers) {
        if (headers == null) return "";
        for (Map.Entry<String, List<String>> e : headers.entrySet()) {
            if (e.getKey() == null || !"set-cookie".equalsIgnoreCase(e.getKey()) || e.getValue() == null) continue;
            for (String raw : e.getValue()) {
                if (raw == null) continue;
                String first = raw.split(";", 2)[0].trim();
                String prefix = AGREEMENT_COOKIE + "=";
                if (first.startsWith(prefix)) return first.substring(prefix.length()).trim();
            }
        }
        return "";
    }

    private static String readUtf8(InputStream in) throws IOException {
        if (in == null) return "";
        try (InputStream src = in; ByteArrayOutputStream buf = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[8192];
            for (int n; (n = src.read(chunk)) != -1; ) {
                if (buf.size() + n > MAX_BYTES) throw new IOException("response too large");
                buf.write(chunk, 0, n);
            }
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(buf.toByteArray())).toString();
        }
    }

    static boolean isLoginAuthPath(String path) {
        return "/api/v1/auth/login".equals(path) || "/api/v1/auth/login/2fa".equals(path);
    }

    static Relay.Problem mapError(int status, String code, String message, String reason, String path) {
        String upperCode = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        String upperReason = reason == null ? "" : reason.trim().toUpperCase(Locale.ROOT);
        if (upperCode.startsWith("LOGIN_AGREEMENT_") || upperReason.startsWith("LOGIN_AGREEMENT_")) {
            if ("LOGIN_AGREEMENT_UNAVAILABLE".equals(upperCode) || "LOGIN_AGREEMENT_UNAVAILABLE".equals(upperReason)) {
                return new Relay.Problem("站点暂时无法校验服务条款，请稍后重试。");
            }
            if ("LOGIN_AGREEMENT_CHANGED".equals(upperCode) || "LOGIN_AGREEMENT_CHANGED".equals(upperReason)) {
                return new AgreementRequired("站点服务条款已更新，请重新阅读并同意。");
            }
            return new AgreementRequired("请先阅读并同意 hlhaya 服务条款与免责声明后再登录。");
        }
        String lower = (message + " " + reason + " " + code).toLowerCase(Locale.ROOT);
        if (lower.contains("captcha") || lower.contains("turnstile")) {
            return new Relay.Problem("站点已开启人机验证，当前暂不支持应用内密码登录，请改用「个人密钥」登录。");
        }
        if (lower.contains("2fa") || lower.contains("totp")) {
            return new Relay.Problem("动态验证码无效或已过期，请核对后重试。");
        }
        if (status == 400 && (isLoginAuthPath(path) || "/api/v1/auth/register".equals(path) || "/api/v1/auth/send-verify-code".equals(path))
            && !"INVALID_CREDENTIALS".equals(upperReason) && !"INVALID_CREDENTIALS".equals(upperCode)
            && !(lower.contains("email") && lower.contains("password"))) {
            if (lower.contains("email")) return new Relay.Problem("邮箱格式不正确，请检查是否包含多余字符。");
            if (lower.contains("password")) return new Relay.Problem("密码格式不符合要求，请核对后重试。");
        }
        if (status != 401 || isLoginAuthPath(path)) {
            if ("INVALID_CREDENTIALS".equals(upperReason) || "INVALID_CREDENTIALS".equals(upperCode)
                || (lower.contains("invalid") && (lower.contains("email") || lower.contains("password") || lower.contains("credential")))
                || (message != null && (message.contains("密码错误") || message.contains("邮箱或密码")))) {
                return new Relay.Problem("邮箱或密码不正确，请核对后重试。");
            }
        }
        if ("REDEEM_CODE_NOT_FOUND".equals(upperCode) || lower.contains("redeem code not found")) {
            return new Relay.Problem("兑换码不存在，请核对是否输入有误。");
        }
        if ("REDEEM_CODE_USED".equals(upperCode) || lower.contains("redeem code already used")) {
            return new Relay.Problem("该兑换码已被使用，请勿重复兑换。");
        }
        if ("REDEEM_CODE_EXPIRED".equals(upperCode) || lower.contains("redeem code expired")) {
            return new Relay.Problem("该兑换码已过期，请联系发卡方确认。");
        }
        if ("REDEEM_CODE_LOCKED".equals(upperCode) || lower.contains("being processed")) {
            return new Relay.Problem("该兑换码正在处理中，请稍候刷新余额确认。");
        }
        if ("REDEEM_RATE_LIMITED".equals(upperCode)) {
            return new Relay.Problem("兑换尝试过于频繁，请稍后再试。");
        }
        if (status == 401) return new Relay.Denied();
        if (status == 403 && "/api/v1/auth/refresh".equals(path)) return new Relay.Denied();
        if (status == 403) return new Relay.Problem("当前账号无权登录或已被限制，请联系站点管理员。");
        if (status == 429) return new Relay.Problem("操作过于频繁，请稍后再试。");
        if (status >= 500) return new Relay.Problem("hlhaya 服务暂时繁忙，请稍后再试。");
        if (message != null && !message.trim().isEmpty() && message.length() <= 120) {
            return new Relay.Problem(message.trim());
        }
        return new Relay.Problem("请求未成功（HTTP " + status + "），请稍后重试。");
    }
}
