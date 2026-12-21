package com.hlhaya.porta;

import java.util.*;
import java.util.concurrent.Executor;
import org.json.*;

/**
 * Native in-app hlhaya account client (https://api.hlhaya.cn/api/v1/*).
 * Active tokens and raw API keys stay in RAM and are never serialized into UI snapshots.
 */
final class OfficialAccount {
    enum Outcome { SIGNED_IN, NEED_2FA }

    static final class PortaGrant {
        final JSONObject json;
        final long startNanos;
        PortaGrant(JSONObject json, long startNanos) { this.json = json; this.startNanos = startNanos; }
    }

    static final class PortaUnavailable extends Exception { }
    static final class SessionExpired extends Relay.Problem {
        SessionExpired(String message) { super(message); }
    }

    static final class KeyEntry {
        final long id;
        final String name, rawKey, masked, groupName, status;
        final long groupId;
        final double rateMultiplier;

        KeyEntry(long id, String name, String rawKey, long groupId, String groupName, double rateMultiplier, String status) {
            this.id = id;
            this.name = name;
            this.rawKey = rawKey;
            this.masked = OfficialAccountOps.maskKey(rawKey);
            this.groupId = groupId;
            this.groupName = groupName;
            this.rateMultiplier = rateMultiplier;
            this.status = status;
        }
    }

    static final class GroupEntry {
        final long id;
        final String name, platform;
        final double rateMultiplier;

        GroupEntry(long id, String name, String platform, double rateMultiplier) {
            this.id = id; this.name = name; this.platform = platform; this.rateMultiplier = rateMultiplier;
        }
    }

    private volatile String accessToken = "";
    private volatile String refreshToken = "";
    private volatile String tempToken = "";
    private volatile String agreementCookie = "";
    private volatile String maskedEmail = "";
    private volatile String email = "";
    private volatile String username = "";
    private volatile long userId = 0L;
    private volatile double balance = Double.NaN;
    private volatile long activeKeyId = 0L;
    private volatile List<KeyEntry> keys = Collections.emptyList();
    private volatile List<GroupEntry> groups = Collections.emptyList();
    private volatile JSONObject siteUsage = new JSONObject();
    private volatile JSONArray redeemHistory = new JSONArray();
    private volatile int siteUsageDays = 30;
    private long sessionGeneration = 0L;
    private final java.util.concurrent.atomic.AtomicInteger usageSeq = new java.util.concurrent.atomic.AtomicInteger();
    private volatile Runnable onSessionRotated;
    private volatile OfficialHttp.AgreementInfo agreement =
        new OfficialHttp.AgreementInfo(false, false, "", "", Collections.emptyList(), true, true, true);
    private final Object exchangeLock = new Object();

    synchronized long sessionGeneration() { return sessionGeneration; }
    synchronized long advanceSessionGeneration() { return ++sessionGeneration; }
    void setOnSessionRotated(Runnable listener) { this.onSessionRotated = listener; }
    private static void revokeQuietly(String rt) {
        if (rt == null || rt.isEmpty()) return;
        Thread t = new Thread(() -> {
            try { OfficialHttp.requestRaw("POST", "/api/v1/auth/logout", new JSONObject().put("refresh_token", rt), null, null); }
            catch (Exception ignored) { }
        }, "porta-rt-revoke");
        t.setDaemon(true); t.start();
    }

    synchronized boolean signedIn() { return !accessToken.isEmpty(); }
    synchronized boolean pending2FA() { return !tempToken.isEmpty() && accessToken.isEmpty(); }
    synchronized void setActiveKeyId(long keyId) { activeKeyId = keyId; }
    synchronized long activeKeyId() { return activeKeyId; }

    synchronized String accountScopeKey() {
        if (userId > 0L) return "uid:" + userId;
        if (!email.isEmpty()) return "email:" + email.toLowerCase(Locale.ROOT);
        if (!username.isEmpty()) return "user:" + username.toLowerCase(Locale.ROOT);
        return "";
    }

    synchronized List<String> legacyScopeHints() {
        List<String> out = new ArrayList<>(keys.size() + 2);
        for (KeyEntry k : keys) if (!k.rawKey.isEmpty()) out.add(k.rawKey);
        if (userId > 0L && !email.isEmpty()) out.add("account:email:" + email.toLowerCase(Locale.ROOT));
        if (userId > 0L && !username.isEmpty()) out.add("account:user:" + username.toLowerCase(Locale.ROOT));
        return out;
    }

    synchronized AccountSessionVault.Saved savedSession(long groupId, String model) {
        if (refreshToken.isEmpty()) return null;
        return new AccountSessionVault.Saved(refreshToken, activeKeyId, groupId, model, email, username);
    }

    synchronized void cancel2FA() { tempToken = ""; agreementCookie = ""; maskedEmail = ""; }

    OfficialHttp.AgreementInfo loadAgreement() throws Exception {
        OfficialHttp.AgreementInfo info = OfficialHttp.fetchAgreement();
        agreement = info;
        return info;
    }

    OfficialHttp.AgreementInfo currentAgreement() { return agreement; }

    synchronized KeyEntry singleActiveKey() {
        List<KeyEntry> active = new ArrayList<>();
        for (KeyEntry k : keys) if ("active".equalsIgnoreCase(k.status) && !k.rawKey.isEmpty()) active.add(k);
        return active.size() == 1 ? active.get(0) : null;
    }

    synchronized KeyEntry findKey(long id) {
        for (KeyEntry k : keys) if (k.id == id && !k.rawKey.isEmpty()) return k;
        return null;
    }

    synchronized String balanceDisplay() {
        if (!Double.isFinite(balance)) return "";
        return String.format(Locale.US, "钱包余额  ¥%,.2f CNY", balance);
    }

    synchronized JSONObject snapshot() throws JSONException {
        JSONObject out = new JSONObject();
        out.put("signedIn", !accessToken.isEmpty())
           .put("requires2FA", !tempToken.isEmpty() && accessToken.isEmpty())
           .put("maskedEmail", maskedEmail)
           .put("email", email)
           .put("username", username)
           .put("balanceText", balanceDisplay())
           .put("activeKeyId", activeKeyId);
        JSONArray kArr = new JSONArray();
        for (KeyEntry k : keys) {
            // Never serialize rawKey into UI snapshot JSON.
            kArr.put(new JSONObject()
                .put("id", k.id).put("name", k.name).put("masked", k.masked)
                .put("groupId", k.groupId).put("groupName", k.groupName)
                .put("rateMultiplier", k.rateMultiplier).put("status", k.status)
                .put("active", k.id == activeKeyId));
        }
        out.put("keys", kArr);
        JSONArray gArr = new JSONArray();
        for (GroupEntry g : groups) {
            gArr.put(new JSONObject()
                .put("id", g.id).put("name", g.name).put("platform", g.platform).put("rateMultiplier", g.rateMultiplier));
        }
        out.put("availableGroups", gArr);
        out.put("agreement", agreement.toJson());
        out.put("siteUsage", siteUsage);
        out.put("redeemHistory", redeemHistory);
        return out;
    }

    Outcome login(String rawEmail, String password, String acceptedRevision) throws Exception {
        return login(rawEmail, password, acceptedRevision, sessionGeneration());
    }

    Outcome login(String rawEmail, String password, String acceptedRevision, long expectedGen) throws Exception {
        String cleanedEmail = OfficialHttp.sanitizeInput(rawEmail);
        if (cleanedEmail.isEmpty() || !cleanedEmail.contains("@") || password == null || password.isEmpty()) {
            throw new Relay.Problem("请输入有效的邮箱和密码。");
        }
        String cookie = "";
        String rev = OfficialHttp.sanitizeInput(acceptedRevision);
        if (!rev.isEmpty()) cookie = OfficialHttp.acceptAgreement(rev);
        JSONObject body = new JSONObject().put("email", cleanedEmail).put("password", password);
        JSONObject data = OfficialHttp.requestObject("POST", "/api/v1/auth/login", body, null, null, cookie);
        if (data.optBoolean("requires_2fa", false)) {
            String tmp = data.optString("temp_token", "").trim();
            if (tmp.isEmpty()) throw new Relay.Problem("服务端未返回两步验证会话，请稍后重试。");
            synchronized (this) {
                if (sessionGeneration != expectedGen) throw new SessionExpired("登录已取消。");
                clearLocked();
                tempToken = tmp; agreementCookie = cookie;
                maskedEmail = data.optString("user_email_masked", cleanedEmail);
            }
            return Outcome.NEED_2FA;
        }
        applyAuthData(data, expectedGen);
        return Outcome.SIGNED_IN;
    }

    void register(String email, String password, String verifyCode, String promoCode, String acceptedRevision) throws Exception {
        register(email, password, verifyCode, promoCode, acceptedRevision, sessionGeneration());
    }

    void register(String email, String password, String verifyCode, String promoCode, String acceptedRevision, long expectedGen) throws Exception {
        JSONObject data = OfficialAccountOps.register(email, password, verifyCode, promoCode, acceptedRevision);
        applyAuthData(data, expectedGen);
    }

    void verify2FA(String code) throws Exception { verify2FA(code, sessionGeneration()); }

    void verify2FA(String code, long expectedGen) throws Exception {
        String cleaned = OfficialHttp.sanitizeInput(code);
        String tmp, cookie;
        synchronized (this) { tmp = tempToken; cookie = agreementCookie; }
        if (tmp.isEmpty()) throw new Relay.Problem("两步验证会话已失效，请重新登录。");
        if (!cleaned.matches("\\d{6}")) throw new Relay.Problem("请输入 6 位动态验证码。");
        JSONObject body = new JSONObject().put("temp_token", tmp).put("totp_code", cleaned);
        JSONObject data = OfficialHttp.requestObject("POST", "/api/v1/auth/login/2fa", body, null, null, cookie);
        applyAuthData(data, expectedGen);
    }

    boolean restoreFromSaved(AccountSessionVault.Saved saved) throws Exception {
        return restoreFromSaved(saved, sessionGeneration());
    }

    boolean restoreFromSaved(AccountSessionVault.Saved saved, long expectedGen) throws Exception {
        if (saved == null || saved.refreshToken.isEmpty()) return false;
        JSONObject data = OfficialHttp.requestObject(
            "POST", "/api/v1/auth/refresh",
            new JSONObject().put("refresh_token", saved.refreshToken), null, null, null
        );
        String nextAt = data.optString("access_token", "").trim();
        String nextRt = data.optString("refresh_token", "").trim();
        if (nextAt.isEmpty()) return false;
        synchronized (this) {
            if (sessionGeneration != expectedGen) {
                if (!nextRt.isEmpty() && !nextRt.equals(saved.refreshToken)) revokeQuietly(nextRt);
                return false;
            }
            clearLocked();
            accessToken = nextAt;
            refreshToken = nextRt.isEmpty() ? saved.refreshToken : nextRt;
            email = saved.email;
            username = saved.username;
            activeKeyId = saved.activeKeyId;
        }
        return true;
    }

    PortaGrant exchangePortaSession() throws Exception {
        synchronized (exchangeLock) { return exchangePortaLocked(true); }
    }

    private PortaGrant exchangePortaLocked(boolean allowJwtRefresh) throws Exception {
        String jwt;
        synchronized (this) { jwt = accessToken; }
        if (jwt.isEmpty()) throw new SessionExpired("登录状态已失效，请重新登录。");
        long start = System.nanoTime();
        JSONObject body = new JSONObject().put("client_id", Plaza.CLIENT);
        OfficialHttp.RawResponse res = OfficialHttp.sendHttp("POST", "/api/v1/porta/session", body, jwt, null);
        if (res.status == 200 && res.json != null) {
            synchronized (this) { if (!jwt.equals(accessToken)) throw new SessionExpired("账号会话已切换。"); }
            return new PortaGrant(res.json, start);
        }
        if (res.status == 404) throw new PortaUnavailable();
        String portaErr = res.json != null ? res.json.optString("error", "") : "";
        String code = res.json != null ? res.json.optString("code", "") : "";
        if (res.status == 401) {
            if (allowJwtRefresh && refreshJwtLocked(jwt)) return exchangePortaLocked(false);
            throw new SessionExpired("登录状态已过期，请重新登录。");
        }
        if (res.status == 403) {
            if ("access_denied".equals(portaErr)) throw new SessionExpired("登录授权已被撤销，请重新登录。");
            throw new Relay.Problem("当前账号暂不可使用官方模型广场，请检查站点权限。");
        }
        if (res.status == 429 || "RATE_LIMITED".equals(code)) throw new Relay.Problem("请求过于频繁，请稍后再试。");
        if (res.status == 503) throw new Relay.Problem("官方模型广场服务暂时不可用，请稍后再试。");
        throw new Relay.Problem("获取官方会话失败（HTTP " + res.status + "），请稍后重试。");
    }

    private boolean refreshJwtLocked(String expiredJwt) {
        String rt;
        synchronized (this) {
            if (accessToken.isEmpty()) return false;
            if (!expiredJwt.equals(accessToken)) return true;
            if (refreshToken.isEmpty()) return false;
            rt = refreshToken;
        }
        try {
            JSONObject data = OfficialHttp.requestObject("POST", "/api/v1/auth/refresh", new JSONObject().put("refresh_token", rt), null, null);
            String nextAt = data.optString("access_token", "").trim();
            String nextRt = data.optString("refresh_token", "").trim();
            if (nextAt.isEmpty()) return false;
            boolean updated;
            synchronized (this) {
                if (!rt.equals(refreshToken)) return false;
                accessToken = nextAt;
                if (!nextRt.isEmpty()) refreshToken = nextRt;
                updated = true;
            }
            if (updated) {
                Runnable hook = onSessionRotated;
                if (hook != null) hook.run();
            }
            return true;
        } catch (Exception ignored) { return false; }
    }

    interface JwtTask<T> { T run(String jwt) throws Exception; }
    <T> T withFreshJwt(JwtTask<T> task) throws Exception {
        String jwt;
        synchronized (this) { jwt = accessToken; }
        if (jwt.isEmpty()) throw new Relay.Denied();
        try {
            return task.run(jwt);
        } catch (Relay.Denied denied) {
            synchronized (exchangeLock) {
                if (!refreshJwtLocked(jwt)) throw denied;
            }
            String next;
            synchronized (this) { next = accessToken; }
            return task.run(next);
        }
    }

    Plaza tryStartPortaSession() throws Exception {
        try {
            PortaGrant grant = exchangePortaSession();
            Plaza plaza = Plaza.adopt(Plaza.HTTPS, grant.json, grant.startNanos);
            refreshProfileSilent();
            return plaza;
        } catch (PortaUnavailable unavailable) {
            refreshAccountData();
            return null;
        }
    }

    void refreshAccountData() throws Exception {
        withFreshJwt(token -> {
            JSONObject profile = null;
            try {
                profile = OfficialHttp.requestObject("GET", "/api/v1/user/profile", null, token, null);
            } catch (Relay.Denied denied) {
                throw denied;
            } catch (Exception ignored) {
                // Login response already supplied user identity/balance; do not fail sign-in on a transient profile hiccup.
            }
            List<GroupEntry> nextGroups = OfficialAccountOps.fetchAvailableGroups(token);
            Map<Long, GroupEntry> groupById = new HashMap<>();
            for (GroupEntry g : nextGroups) groupById.put(g.id, g);
            List<KeyEntry> nextKeys = OfficialAccountOps.fetchKeys(token, groupById);
            JSONObject resolvedProfile = profile;
            synchronized (this) {
                if (!token.equals(accessToken)) return null;
                if (resolvedProfile != null) applyUserFieldsLocked(resolvedProfile);
                groups = nextGroups;
                keys = nextKeys;
                if (activeKeyId != 0L && findKey(activeKeyId) == null) activeKeyId = 0L;
            }
            return null;
        });
    }

    void refreshSiteUsage(int days) throws Exception {
        final int targetDays = days <= 7 ? 7 : days <= 30 ? 30 : 90;
        final int reqSeq = usageSeq.incrementAndGet();
        JSONObject usage = withFreshJwt(jwt -> OfficialAccountOps.fetchSiteUsage(jwt, targetDays));
        JSONArray hist = null;
        try { hist = withFreshJwt(OfficialAccountOps::fetchRedeemHistory); } catch (Exception ignored) { }
        synchronized (this) {
            if (accessToken.isEmpty() || usageSeq.get() != reqSeq) return;
            siteUsageDays = targetDays;
            siteUsage = usage;
            if (hist != null) redeemHistory = hist;
        }
    }

    void refreshSiteUsageSilent(int days) {
        try { refreshSiteUsage(days); } catch (Exception ignored) { }
    }

    boolean refreshProfileSilent() {
        if (!signedIn()) return false;
        try {
            JSONObject profile = withFreshJwt(jwt -> OfficialHttp.requestObject("GET", "/api/v1/user/profile", null, jwt, null));
            synchronized (this) {
                if (accessToken.isEmpty()) return false;
                applyUserFieldsLocked(profile);
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    String redeemCode(String code) throws Exception {
        if (OfficialCommerceOps.isCardCode(code)) {
            JSONObject data = withFreshJwt(jwt -> OfficialCommerceOps.redeemCard(jwt, UUID.randomUUID().toString(), code));
            JSONObject plan = data.optJSONObject("plan");
            String name = plan != null ? plan.optString("name", "").trim() : "";
            return name.isEmpty() ? "订阅卡已兑换，已显示原周期。" : "订阅卡兑换成功：" + name;
        }
        OfficialAccountOps.RedeemResult res = withFreshJwt(jwt -> OfficialAccountOps.redeem(jwt, code));
        synchronized (this) {
            if (!accessToken.isEmpty()) {
                if (Double.isFinite(res.newBalance)) {
                    balance = res.newBalance;
                } else if ("balance".equalsIgnoreCase(res.type) && Double.isFinite(balance) && res.value > 0) {
                    balance += res.value;
                }
            }
        }
        try {
            JSONObject profile = withFreshJwt(jwt -> OfficialHttp.requestObject("GET", "/api/v1/user/profile", null, jwt, null));
            synchronized (this) {
                if (!accessToken.isEmpty()) applyUserFieldsLocked(profile);
            }
        } catch (Exception ignored) { }
        try {
            JSONArray hist = withFreshJwt(OfficialAccountOps::fetchRedeemHistory);
            synchronized (this) {
                if (!accessToken.isEmpty()) redeemHistory = hist;
            }
        } catch (Exception ignored) { }
        return res.message;
    }

    KeyEntry createKey(String rawName, long groupId) throws Exception {
        String cleanName = rawName == null ? "" : rawName.trim();
        if (cleanName.isEmpty()) cleanName = "Porta Mobile";
        if (cleanName.length() > 64) cleanName = cleanName.substring(0, 64);
        JSONObject body = new JSONObject().put("name", cleanName);
        if (groupId > 0L) body.put("group_id", groupId);
        String idem = "porta-mobile-" + UUID.randomUUID().toString();
        JSONObject created = withFreshJwt(jwt -> OfficialHttp.requestObject("POST", "/api/v1/keys", body, jwt, idem));
        Map<Long, GroupEntry> groupById = new HashMap<>();
        synchronized (this) { for (GroupEntry g : groups) groupById.put(g.id, g); }
        KeyEntry entry = OfficialAccountOps.parseKey(created, groupById);
        if (entry == null || entry.rawKey.isEmpty()) {
            throw new Relay.Problem("密钥已创建但未返回可用凭证，请刷新列表。");
        }
        try { refreshAccountData(); } catch (Exception ignored) {
            synchronized (this) {
                if (!accessToken.isEmpty()) {
                    List<KeyEntry> merged = new ArrayList<>();
                    merged.add(entry); merged.addAll(keys); keys = merged;
                }
            }
        }
        return entry;
    }

    void logout(Executor io) {
        String rt;
        synchronized (this) { sessionGeneration++; rt = refreshToken; clearLocked(); }
        if (rt != null && !rt.isEmpty() && io != null) {
            io.execute(() -> {
                try { OfficialHttp.requestRaw("POST", "/api/v1/auth/logout", new JSONObject().put("refresh_token", rt), null, null); }
                catch (Exception ignored) { }
            });
        }
    }

    private synchronized void clearLocked() {
        accessToken = ""; refreshToken = ""; tempToken = ""; agreementCookie = "";
        maskedEmail = ""; email = ""; username = ""; userId = 0L; balance = Double.NaN; activeKeyId = 0L;
        keys = Collections.emptyList(); groups = Collections.emptyList();
        siteUsage = new JSONObject(); redeemHistory = new JSONArray();
    }

    private void applyAuthData(JSONObject data, long expectedGen) throws Relay.Problem {
        String at = data.optString("access_token", "").trim();
        String rt = data.optString("refresh_token", "").trim();
        if (at.isEmpty()) throw new Relay.Problem("登录响应缺少访问令牌，请稍后重试。");
        synchronized (this) {
            if (sessionGeneration != expectedGen) {
                revokeQuietly(rt);
                throw new SessionExpired("登录已取消。");
            }
            clearLocked();
            accessToken = at;
            refreshToken = rt;
            JSONObject user = data.optJSONObject("user");
            if (user != null) applyUserFieldsLocked(user);
        }
    }

    private void applyUserFieldsLocked(JSONObject user) {
        long uid = user.optLong("id", 0L);
        if (uid > 0L) userId = uid;
        String em = user.optString("email", "").trim();
        if (!em.isEmpty()) email = em;
        String un = user.optString("username", "").trim();
        if (!un.isEmpty()) username = un;
        if (user.has("balance") && !user.isNull("balance")) {
            double b = user.optDouble("balance", Double.NaN);
            if (Double.isFinite(b)) balance = b;
        }
    }
}
