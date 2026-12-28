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
    static final class RefreshTemporarilyUnavailable extends Relay.Problem {
        RefreshTemporarilyUnavailable(String message) { super(message); }
    }

    static final class KeyEntry {
        final long id;
        final String name, rawKey, masked, groupName, status;
        final long groupId;
        final double rateMultiplier;

        KeyEntry(long id, String name, String rawKey, long groupId, String groupName, double rateMultiplier, String status) {
            this.id = id; this.name = name; this.rawKey = rawKey;
            this.masked = OfficialAccountOps.maskKey(rawKey);
            this.groupId = groupId; this.groupName = groupName;
            this.rateMultiplier = rateMultiplier; this.status = status;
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

    private volatile String accessToken = "", refreshToken = "", tempToken = "", agreementCookie = "";
    private volatile String maskedEmail = "", email = "", username = "";
    private volatile long accessExpiresAtMs = 0L, userId = 0L, activeKeyId = 0L;
    private volatile double balance = Double.NaN;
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
        agreement = OfficialHttp.fetchAgreement();
        return agreement;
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
        return Double.isFinite(balance) ? String.format(Locale.US, "钱包余额  ¥%,.2f CNY", balance) : "";
    }

    synchronized JSONObject snapshot() throws JSONException {
        return OfficialAccountOps.buildSnapshot(
            !accessToken.isEmpty(), !tempToken.isEmpty() && accessToken.isEmpty(),
            maskedEmail, email, username, balanceDisplay(), activeKeyId,
            keys, groups, agreement, siteUsage, redeemHistory
        );
    }

    Outcome login(String rawEmail, String password, String acceptedRevision) throws Exception {
        return login(rawEmail, password, acceptedRevision, sessionGeneration());
    }

    Outcome login(String rawEmail, String password, String acceptedRevision, long expectedGen) throws Exception {
        String cleanedEmail = OfficialHttp.sanitizeEmail(rawEmail);
        if (cleanedEmail.isEmpty() || !cleanedEmail.contains("@") || password == null || password.isEmpty()) {
            throw new Relay.Problem("请输入有效的邮箱和密码。");
        }
        String cookie = "";
        String rev = OfficialHttp.sanitizeInput(acceptedRevision);
        if (!rev.isEmpty()) cookie = OfficialHttp.acceptAgreement(rev);
        JSONObject body = new JSONObject().put("email", cleanedEmail).put("password", password);
        JSONObject data = OfficialHttp.requestAuthPost("/api/v1/auth/login", body, cookie);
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
        JSONObject data = OfficialHttp.requestAuthPost("/api/v1/auth/login/2fa", body, cookie);
        applyAuthData(data, expectedGen);
    }

    boolean restoreFromSaved(AccountSessionVault.Saved saved) throws Exception {
        return restoreFromSaved(saved, sessionGeneration());
    }

    boolean restoreFromSaved(AccountSessionVault.Saved saved, long expectedGen) throws Exception {
        if (saved == null || saved.refreshToken.isEmpty()) return false;
        synchronized (exchangeLock) {
            synchronized (this) {
                if (sessionGeneration != expectedGen) return false;
                if (!accessToken.isEmpty()) return true;
            }
            JSONObject data = OfficialHttp.postAuthRefresh(saved.refreshToken);
            String nextAt = data.optString("access_token", "").trim();
            String nextRt = data.optString("refresh_token", "").trim();
            if (nextAt.isEmpty()) throw new RefreshTemporarilyUnavailable("服务端刷新响应异常，请稍后重试。");
            synchronized (this) {
                if (sessionGeneration != expectedGen) {
                    if (!nextRt.isEmpty() && !nextRt.equals(saved.refreshToken)) revokeQuietly(nextRt);
                    return false;
                }
                clearLocked();
                accessToken = nextAt;
                refreshToken = nextRt.isEmpty() ? saved.refreshToken : nextRt;
                updateAccessExpiryLocked(data);
                email = saved.email;
                username = saved.username;
                activeKeyId = saved.activeKeyId;
            }
            notifySessionRotated();
            return true;
        }
    }

    PortaGrant exchangePortaSession() throws Exception {
        synchronized (exchangeLock) { return exchangePortaLocked(true); }
    }

    private PortaGrant exchangePortaLocked(boolean allowJwtRefresh) throws Exception {
        String jwt;
        boolean expiredNow;
        synchronized (this) {
            jwt = accessToken;
            expiredNow = !jwt.isEmpty() && accessExpiresAtMs > 0L && System.currentTimeMillis() >= accessExpiresAtMs;
        }
        if (jwt.isEmpty()) throw new SessionExpired("登录状态已失效，请重新登录。");
        if (expiredNow && allowJwtRefresh) {
            refreshJwtOrThrowLocked(jwt);
            synchronized (this) { jwt = accessToken; }
            if (jwt.isEmpty()) throw new SessionExpired("登录状态已失效，请重新登录。");
        }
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
            if (allowJwtRefresh) {
                refreshJwtOrThrowLocked(jwt);
                return exchangePortaLocked(false);
            }
            throw new Relay.Problem("官方广场短期凭证获取未通过，账号登录仍保持有效。");
        }
        if (res.status == 403) {
            if ("access_denied".equals(portaErr)) throw new Relay.Problem("当前账号暂未开通官方广场会话，请改用专用通道或稍后重试。");
            throw new Relay.Problem("当前账号暂不可使用官方模型广场，请检查站点权限。");
        }
        if (res.status == 429 || "RATE_LIMITED".equals(code)) throw new Relay.Problem("请求过于频繁，请稍后再试。");
        if (res.status == 503) throw new Relay.Problem("官方模型广场服务暂时不可用，请稍后再试。");
        throw new Relay.Problem("获取官方会话失败（HTTP " + res.status + "），请稍后重试。");
    }

    private void refreshJwtOrThrowLocked(String failedJwt) throws Exception {
        String rt;
        long expectedGen;
        synchronized (this) {
            if (accessToken.isEmpty()) throw new SessionExpired("登录状态已失效，请重新登录。");
            if (failedJwt != null && !failedJwt.isEmpty() && !failedJwt.equals(accessToken)) return;
            if (refreshToken.isEmpty()) throw new SessionExpired("登录状态已过期，请重新登录。");
            rt = refreshToken;
            expectedGen = sessionGeneration;
        }
        final JSONObject data;
        try {
            data = OfficialHttp.postAuthRefresh(rt);
        } catch (Relay.Denied rejected) {
            synchronized (this) {
                if (!accessToken.isEmpty() && !rt.equals(refreshToken)) return;
            }
            throw new SessionExpired("登录状态已过期，请重新登录。");
        } catch (Exception transientErr) {
            throw new RefreshTemporarilyUnavailable(
                OfficialHttp.describeNetworkError(transientErr, "网络连接波动，登录续期暂未完成，请稍后重试。")
            );
        }
        String nextAt = data.optString("access_token", "").trim();
        String nextRt = data.optString("refresh_token", "").trim();
        if (nextAt.isEmpty()) throw new RefreshTemporarilyUnavailable("服务端刷新响应异常，请稍后重试。");
        synchronized (this) {
            if (sessionGeneration != expectedGen) {
                if (!nextRt.isEmpty() && !nextRt.equals(rt)) revokeQuietly(nextRt);
                throw new SessionExpired("账号会话已切换。");
            }
            if (!rt.equals(refreshToken)) return;
            accessToken = nextAt;
            if (!nextRt.isEmpty()) refreshToken = nextRt;
            updateAccessExpiryLocked(data);
        }
        notifySessionRotated();
    }

    private void notifySessionRotated() {
        Runnable hook = onSessionRotated;
        if (hook != null) hook.run();
    }

    interface JwtTask<T> { T run(String jwt) throws Exception; }
    <T> T withFreshJwt(JwtTask<T> task) throws Exception {
        String jwt;
        boolean expiredNow;
        synchronized (this) {
            jwt = accessToken;
            expiredNow = !jwt.isEmpty() && accessExpiresAtMs > 0L && System.currentTimeMillis() >= accessExpiresAtMs;
        }
        if (jwt.isEmpty()) throw new SessionExpired("登录状态已失效，请重新登录。");
        if (expiredNow) {
            synchronized (exchangeLock) { refreshJwtOrThrowLocked(jwt); }
            synchronized (this) { jwt = accessToken; }
            if (jwt.isEmpty()) throw new SessionExpired("登录状态已失效，请重新登录。");
        }
        try {
            return task.run(jwt);
        } catch (Relay.Denied denied) {
            synchronized (exchangeLock) { refreshJwtOrThrowLocked(jwt); }
            String next;
            synchronized (this) { next = accessToken; }
            if (next.isEmpty()) throw new SessionExpired("登录状态已失效，请重新登录。");
            try {
                return task.run(next);
            } catch (Relay.Denied endpointDenied) {
                throw new OfficialCommerceOps.ApiError(403, "当前操作未获授权，账号登录状态仍有效。");
            }
        }
    }

    Plaza tryStartPortaSession() throws Exception {
        try {
            PortaGrant grant = exchangePortaSession();
            Plaza plaza = Plaza.adopt(Plaza.HTTPS, grant.json, grant.startNanos);
            try { refreshAccountData(); } catch (Exception ignored) { refreshProfileSilent(); }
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
                if (Double.isFinite(res.newBalance)) balance = res.newBalance;
                else if ("balance".equalsIgnoreCase(res.type) && Double.isFinite(balance) && res.value > 0) balance += res.value;
            }
        }
        refreshProfileSilent();
        try {
            JSONArray hist = withFreshJwt(OfficialAccountOps::fetchRedeemHistory);
            synchronized (this) { if (!accessToken.isEmpty()) redeemHistory = hist; }
        } catch (Exception ignored) { }
        return res.message;
    }

    KeyEntry createKey(String rawName, long groupId) throws Exception {
        List<GroupEntry> snapGroups;
        synchronized (this) { snapGroups = new ArrayList<>(groups); }
        KeyEntry entry = withFreshJwt(jwt -> OfficialAccountOps.createRemoteKey(jwt, rawName, groupId, snapGroups));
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
        accessToken = ""; refreshToken = ""; accessExpiresAtMs = 0L; tempToken = ""; agreementCookie = "";
        maskedEmail = ""; email = ""; username = ""; userId = 0L; balance = Double.NaN; activeKeyId = 0L;
        keys = Collections.emptyList(); groups = Collections.emptyList();
        siteUsage = new JSONObject(); redeemHistory = new JSONArray();
    }

    private void updateAccessExpiryLocked(JSONObject data) {
        long expiresIn = data.optLong("expires_in", 0L);
        accessExpiresAtMs = expiresIn > 60L ? System.currentTimeMillis() + (expiresIn - 30L) * 1000L : 0L;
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
            updateAccessExpiryLocked(data);
            JSONObject user = data.optJSONObject("user");
            if (user != null) applyUserFieldsLocked(user);
        }
        notifySessionRotated();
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
