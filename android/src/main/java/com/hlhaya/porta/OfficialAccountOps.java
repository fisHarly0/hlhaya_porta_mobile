package com.hlhaya.porta;

import java.net.URLEncoder;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.json.*;

/**
 * Auxiliary live hlhaya account API operations: email registration, redeem codes, and site usage charts.
 */
final class OfficialAccountOps {
    static int sendVerifyCode(String rawEmail) throws Exception {
        String email = OfficialHttp.sanitizeEmail(rawEmail);
        if (email.isEmpty() || !email.contains("@")) {
            throw new Relay.Problem("请输入有效的邮箱地址。");
        }
        JSONObject data = OfficialHttp.requestObject(
            "POST", "/api/v1/auth/send-verify-code",
            new JSONObject().put("email", email), null, null, null
        );
        int countdown = data.optInt("countdown", 60);
        return countdown > 0 ? countdown : 60;
    }

    static JSONObject register(
        String rawEmail, String password, String verifyCode, String promoCode, String acceptedRevision
    ) throws Exception {
        String email = OfficialHttp.sanitizeEmail(rawEmail);
        if (email.isEmpty() || !email.contains("@")) throw new Relay.Problem("请输入有效的邮箱地址。");
        if (password == null || password.length() < 6) throw new Relay.Problem("请设置至少 6 位登录密码。");
        String code = OfficialHttp.sanitizeInput(verifyCode);
        String promo = OfficialHttp.sanitizeInput(promoCode);
        String cookie = "";
        String rev = OfficialHttp.sanitizeInput(acceptedRevision);
        if (!rev.isEmpty()) cookie = OfficialHttp.acceptAgreement(rev);

        JSONObject body = new JSONObject()
            .put("email", email)
            .put("password", password)
            .put("verify_code", code);
        if (!promo.isEmpty()) body.put("promo_code", promo);
        return OfficialHttp.requestAuthPost("/api/v1/auth/register", body, cookie);
    }

    static final class RedeemResult {
        final String message, type;
        final double value, newBalance;
        RedeemResult(String message, String type, double value, double newBalance) {
            this.message = message;
            this.type = type;
            this.value = value;
            this.newBalance = newBalance;
        }
    }

    static RedeemResult redeem(String accessToken, String rawCode) throws Exception {
        String code = OfficialHttp.sanitizeInput(rawCode);
        if (code.isEmpty()) throw new Relay.Problem("请输入兑换码。");
        JSONObject data = OfficialHttp.requestObject(
            "POST", "/api/v1/redeem",
            new JSONObject().put("code", code), accessToken, null, null
        );
        String type = data.optString("type", "balance");
        double val = data.optDouble("value", 0.0);
        double newBalance = data.has("new_balance") && !data.isNull("new_balance")
            ? data.optDouble("new_balance", Double.NaN) : Double.NaN;
        String msg;
        if ("balance".equalsIgnoreCase(type) && Double.isFinite(val) && val > 0) {
            msg = String.format(Locale.US, "兑换成功，已到账 ¥%,.2f", val);
        } else if ("subscription".equalsIgnoreCase(type)) {
            int days = data.optInt("validity_days", 0);
            msg = days > 0 ? "兑换成功，已开通 " + days + " 天订阅套餐" : "兑换成功，订阅套餐已生效";
        } else if ("concurrency".equalsIgnoreCase(type) && val > 0) {
            msg = String.format(Locale.US, "兑换成功，并发额度 +%.0f", val);
        } else {
            msg = "兑换码已成功使用";
        }
        return new RedeemResult(msg, type, Double.isFinite(val) ? val : 0.0, newBalance);
    }

    static JSONArray fetchRedeemHistory(String accessToken) throws Exception {
        Object data = OfficialHttp.requestData("GET", "/api/v1/redeem/history", null, accessToken, null, null);
        JSONArray raw = data instanceof JSONArray ? (JSONArray) data
            : data instanceof JSONObject ? ((JSONObject) data).optJSONArray("items") : null;
        JSONArray out = new JSONArray();
        if (raw != null) {
            for (int i = 0; i < raw.length() && out.length() < 15; i++) {
                JSONObject row = raw.optJSONObject(i);
                if (row == null) continue;
                out.put(new JSONObject()
                    .put("id", row.optLong("id", i))
                    .put("code", maskRedeem(row.optString("code", "")))
                    .put("type", row.optString("type", "balance"))
                    .put("value", row.optDouble("value", 0.0))
                    .put("usedAt", row.optString("used_at", row.optString("created_at", ""))));
            }
        }
        return out;
    }

    static JSONObject fetchSiteUsage(String accessToken, int rawDays) throws Exception {
        int days = rawDays <= 7 ? 7 : rawDays <= 30 ? 30 : 90;
        LocalDate end = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        LocalDate start = end.minusDays(days - 1L);
        String tz = URLEncoder.encode("Asia/Shanghai", "UTF-8");

        JSONObject stats = OfficialHttp.requestObject(
            "GET", "/api/v1/usage/dashboard/stats", null, accessToken, null, null
        );
        String snapPath = "/api/v1/usage/dashboard/snapshot-v2?start_date=" + start
            + "&end_date=" + end + "&granularity=day&include_trend=true&include_model_stats=true&timezone=" + tz;
        JSONObject snap = OfficialHttp.requestObject("GET", snapPath, null, accessToken, null, null);

        JSONArray trendOut = new JSONArray();
        JSONArray rawTrend = snap.optJSONArray("trend");
        if (rawTrend != null) {
            for (int i = 0; i < rawTrend.length(); i++) {
                JSONObject p = rawTrend.optJSONObject(i);
                if (p == null) continue;
                trendOut.put(new JSONObject()
                    .put("date", p.optString("date", ""))
                    .put("requests", p.optLong("requests", 0L))
                    .put("totalTokens", p.optLong("total_tokens", 0L))
                    .put("inputTokens", p.optLong("input_tokens", 0L))
                    .put("outputTokens", p.optLong("output_tokens", 0L))
                    .put("cacheReadTokens", p.optLong("cache_read_tokens", 0L))
                    .put("actualCost", safeNum(p.optDouble("actual_cost", 0.0)))
                    .put("cost", safeNum(p.optDouble("cost", 0.0))));
            }
        }

        JSONArray modelsOut = new JSONArray();
        JSONArray rawModels = snap.optJSONArray("models");
        if (rawModels != null) {
            for (int i = 0; i < rawModels.length() && modelsOut.length() < 12; i++) {
                JSONObject m = rawModels.optJSONObject(i);
                if (m == null) continue;
                modelsOut.put(new JSONObject()
                    .put("model", m.optString("model", ""))
                    .put("requests", m.optLong("requests", 0L))
                    .put("totalTokens", m.optLong("total_tokens", 0L))
                    .put("actualCost", safeNum(m.optDouble("actual_cost", 0.0))));
            }
        }

        return new JSONObject()
            .put("loaded", true)
            .put("days", days)
            .put("todayRequests", stats.optLong("today_requests", 0L))
            .put("todayTokens", stats.optLong("today_tokens", 0L))
            .put("todayActualCost", safeNum(stats.optDouble("today_actual_cost", 0.0)))
            .put("totalRequests", stats.optLong("total_requests", 0L))
            .put("totalTokens", stats.optLong("total_tokens", 0L))
            .put("totalActualCost", safeNum(stats.optDouble("total_actual_cost", 0.0)))
            .put("activeApiKeys", stats.optLong("active_api_keys", 0L))
            .put("averageDurationMs", safeNum(stats.optDouble("average_duration_ms", 0.0)))
            .put("rpm", stats.optLong("rpm", 0L))
            .put("tpm", stats.optLong("tpm", 0L))
            .put("trend", trendOut)
            .put("models", modelsOut);
    }

    static List<OfficialAccount.GroupEntry> fetchAvailableGroups(String token) throws Exception {
        Object data = OfficialHttp.requestData("GET", "/api/v1/groups/available", null, token, null);
        JSONArray arr = data instanceof JSONArray ? (JSONArray) data
            : data instanceof JSONObject ? ((JSONObject) data).optJSONArray("items") : null;
        List<OfficialAccount.GroupEntry> out = new ArrayList<>();
        if (arr != null) {
            for (int i = 0; i < arr.length() && out.size() < 200; i++) {
                JSONObject g = arr.optJSONObject(i);
                if (g == null) continue;
                long id = g.optLong("id", 0L);
                String name = g.optString("name", "").trim();
                String status = g.optString("status", "active");
                if (id <= 0L || name.isEmpty() || !"active".equalsIgnoreCase(status)) continue;
                double rate = g.optDouble("rate_multiplier", 1.0);
                if (!Double.isFinite(rate) || rate <= 0) rate = 1.0;
                out.add(new OfficialAccount.GroupEntry(id, name, g.optString("platform", ""), rate));
            }
        }
        return out;
    }

    static List<OfficialAccount.KeyEntry> fetchKeys(String token, Map<Long, OfficialAccount.GroupEntry> groupById) throws Exception {
        Object data = OfficialHttp.requestData("GET", "/api/v1/keys?page=1&page_size=50", null, token, null);
        JSONArray arr = data instanceof JSONArray ? (JSONArray) data
            : data instanceof JSONObject ? ((JSONObject) data).optJSONArray("items") : null;
        List<OfficialAccount.KeyEntry> out = new ArrayList<>();
        if (arr != null) {
            for (int i = 0; i < arr.length() && out.size() < 100; i++) {
                OfficialAccount.KeyEntry entry = parseKey(arr.optJSONObject(i), groupById);
                if (entry != null && "active".equalsIgnoreCase(entry.status) && !entry.rawKey.isEmpty()) {
                    out.add(entry);
                }
            }
        }
        return out;
    }

    static OfficialAccount.KeyEntry parseKey(JSONObject row, Map<Long, OfficialAccount.GroupEntry> groupById) {
        if (row == null) return null;
        long id = row.optLong("id", 0L);
        String raw = row.optString("key", "").trim();
        if (id <= 0L || raw.isEmpty()) return null;
        String name = row.optString("name", "").trim();
        if (name.isEmpty()) name = "密钥 #" + id;
        long groupId = row.isNull("group_id") ? 0L : row.optLong("group_id", 0L);
        String groupName = "";
        double rate = 1.0;
        JSONObject grp = row.optJSONObject("group");
        if (grp != null) {
            if (groupId <= 0L) groupId = grp.optLong("id", 0L);
            groupName = grp.optString("name", "").trim();
            double r = grp.optDouble("rate_multiplier", 1.0);
            if (Double.isFinite(r) && r > 0) rate = r;
        }
        if (groupName.isEmpty() && groupId > 0L) {
            OfficialAccount.GroupEntry fallback = groupById.get(groupId);
            if (fallback != null) { groupName = fallback.name; rate = fallback.rateMultiplier; }
        }
        if (groupName.isEmpty()) groupName = "默认分组";
        return new OfficialAccount.KeyEntry(id, name, raw, groupId, groupName, rate, row.optString("status", "active"));
    }

    static String maskKey(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        if (raw.length() <= 8) return "••••" + raw.substring(Math.max(0, raw.length() - 2));
        return raw.substring(0, Math.min(4, raw.length())) + "····" + raw.substring(raw.length() - 4);
    }

    static JSONObject buildSnapshot(
        boolean signedIn, boolean requires2FA, String maskedEmail, String email, String username,
        String balanceText, long activeKeyId, List<OfficialAccount.KeyEntry> keys,
        List<OfficialAccount.GroupEntry> groups, OfficialHttp.AgreementInfo agreement,
        JSONObject siteUsage, JSONArray redeemHistory
    ) throws JSONException {
        JSONObject out = new JSONObject()
            .put("signedIn", signedIn).put("requires2FA", requires2FA)
            .put("maskedEmail", maskedEmail).put("email", email).put("username", username)
            .put("balanceText", balanceText).put("activeKeyId", activeKeyId);
        JSONArray kArr = new JSONArray();
        for (OfficialAccount.KeyEntry k : keys) {
            kArr.put(new JSONObject()
                .put("id", k.id).put("name", k.name).put("masked", k.masked)
                .put("groupId", k.groupId).put("groupName", k.groupName)
                .put("rateMultiplier", k.rateMultiplier).put("status", k.status)
                .put("active", k.id == activeKeyId));
        }
        JSONArray gArr = new JSONArray();
        for (OfficialAccount.GroupEntry g : groups) {
            gArr.put(new JSONObject()
                .put("id", g.id).put("name", g.name).put("platform", g.platform).put("rateMultiplier", g.rateMultiplier));
        }
        return out.put("keys", kArr).put("availableGroups", gArr)
            .put("agreement", agreement.toJson())
            .put("siteUsage", siteUsage).put("redeemHistory", redeemHistory);
    }

    static OfficialAccount.KeyEntry createRemoteKey(
        String token, String rawName, long groupId, List<OfficialAccount.GroupEntry> currentGroups
    ) throws Exception {
        String cleanName = rawName == null ? "" : rawName.trim();
        if (cleanName.isEmpty()) cleanName = "Porta Mobile";
        if (cleanName.length() > 64) cleanName = cleanName.substring(0, 64);
        JSONObject body = new JSONObject().put("name", cleanName);
        if (groupId > 0L) body.put("group_id", groupId);
        String idem = "porta-mobile-" + UUID.randomUUID().toString();
        JSONObject created = OfficialHttp.requestObject("POST", "/api/v1/keys", body, token, idem);
        Map<Long, OfficialAccount.GroupEntry> groupById = new HashMap<>();
        for (OfficialAccount.GroupEntry g : currentGroups) groupById.put(g.id, g);
        OfficialAccount.KeyEntry entry = parseKey(created, groupById);
        if (entry == null || entry.rawKey.isEmpty()) {
            throw new Relay.Problem("密钥已创建但未返回可用凭证，请刷新列表。");
        }
        return entry;
    }

    private static double safeNum(double v) { return Double.isFinite(v) && v >= 0 ? v : 0.0; }

    private static String maskRedeem(String code) {
        String c = code == null ? "" : code.trim();
        if (c.length() <= 8) return c;
        return c.substring(0, 4) + "····" + c.substring(c.length() - 4);
    }
}
