package com.hlhaya.porta;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Authenticated API helpers for hlhaya group subscriptions (/api/v1/subscriptions),
 * subscription/check-in cards (/api/v1/subscription-cards*), and limited shop (/api/v1/shop/*).
 * Wallet recharge remains strictly redeem-code-only. Coupon codes and claimed codes never persist.
 */
public final class OfficialCommerceOps {
    private static final Pattern IPV4 = Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$");

    static final class ApiError extends Relay.Problem {
        final int status;

        ApiError(int status, String message) {
            super(message == null || message.trim().isEmpty()
                ? "请求未成功（HTTP " + status + "），请稍后重试。"
                : message.trim());
            this.status = status;
        }
    }

    private OfficialCommerceOps() {}

    /** Exact integer fen formatting without floating-point drift. */
    public static String formatFen(long minor) {
        boolean neg = minor < 0L;
        long abs = neg ? (minor == Long.MIN_VALUE ? Long.MAX_VALUE : -minor) : minor;
        long yuan = abs / 100L;
        long fen = abs % 100L;
        return (neg ? "-¥" : "¥") + yuan + "." + (fen < 10L ? "0" : "") + fen;
    }

    public static boolean isCardCode(String raw) {
        return OfficialHttp.sanitizeInput(raw).toUpperCase(Locale.ROOT).startsWith("CARD-");
    }

    /** Validates external checkout URLs strictly: HTTPS only, public host, no userinfo/control chars. */
    public static String safeHttpsCheckoutUrl(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || trimmed.length() > 2048) return "";
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (ch <= 0x20 || ch == 0x7f) return "";
        }
        try {
            URI uri = new URI(trimmed);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || !"https".equalsIgnoreCase(scheme)) return "";
            if (host == null || host.isEmpty()) return "";
            if (uri.getRawUserInfo() != null && !uri.getRawUserInfo().isEmpty()) return "";
            String lower = host.toLowerCase(Locale.ROOT);
            if ("localhost".equals(lower) || lower.endsWith(".local") || lower.endsWith(".invalid") || lower.endsWith(".localhost")) {
                return "";
            }
            if (lower.startsWith("[") && lower.endsWith("]")) {
                String inner = lower.substring(1, lower.length() - 1);
                if ("::1".equals(inner) || "::".equals(inner) || inner.startsWith("fc") || inner.startsWith("fd") || inner.startsWith("fe80")) {
                    return "";
                }
            }
            Matcher m = IPV4.matcher(lower);
            if (m.matches()) {
                int a = Integer.parseInt(m.group(1));
                int b = Integer.parseInt(m.group(2));
                if (a > 255 || b > 255) return "";
                if (a == 0 || a == 10 || a == 127) return "";
                if (a == 169 && b == 254) return "";
                if (a == 172 && b >= 16 && b <= 31) return "";
                if (a == 192 && b == 168) return "";
            }
            return uri.toASCIIString();
        } catch (Exception ignored) {
            return "";
        }
    }

    /** Unknown write outcomes must be recovered via the original operation_id, never re-issued blindly. */
    public static boolean isUnknownWriteError(Exception error) {
        if (error instanceof IOException) return true;
        if (error instanceof ApiError api) {
            return api.status == 0 || api.status >= 500 || api.status == 429;
        }
        return false;
    }

    static String encodeSegment(String raw) {
        return URLEncoder.encode(raw == null ? "" : raw, StandardCharsets.UTF_8).replace("+", "%20");
    }

    static Object sendAuthedData(String method, String path, JSONObject body, String jwt) throws Exception {
        OfficialHttp.RawResponse res = OfficialHttp.sendHttp(method, path, body, jwt, null, null);
        if (res.status == 401) throw new Relay.Denied();
        if (res.status < 200 || res.status >= 300) {
            String msg = res.json != null ? res.json.optString("message", "") : "";
            String code = res.json != null ? res.json.optString("code", "") : "";
            String reason = res.json != null ? res.json.optString("reason", "") : "";
            if (msg.isEmpty() && res.json != null) msg = res.json.optString("error", "");
            if (msg.isEmpty()) {
                Relay.Problem mapped = OfficialHttp.mapError(res.status, code, msg, reason, path);
                msg = mapped.getMessage();
            }
            throw new ApiError(res.status, msg);
        }
        JSONObject env = res.json != null ? res.json : new JSONObject();
        Object rawCode = env.opt("code");
        if (rawCode instanceof Number n && n.intValue() != 0) {
            throw new ApiError(res.status, env.optString("message", "操作未完成，请稍后重试。"));
        }
        if (rawCode instanceof String s && !s.isEmpty()) {
            throw new ApiError(res.status, env.optString("message", "操作未完成，请稍后重试。"));
        }
        Object data = env.opt("data");
        return data == null || data == JSONObject.NULL ? new JSONObject() : data;
    }

    static JSONArray fetchSubscriptions(String jwt) throws Exception {
        Object data = sendAuthedData("GET", "/api/v1/subscriptions", null, jwt);
        return data instanceof JSONArray arr ? arr : new JSONArray();
    }

    static JSONObject fetchCards(String jwt, boolean activeOnly, long before) throws Exception {
        long safeBefore = Math.max(0L, before);
        String path = "/api/v1/subscription-cards?before=" + safeBefore + "&active_only=" + activeOnly;
        Object data = sendAuthedData("GET", path, null, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject fetchBalanceSummary(String jwt) throws Exception {
        Object data = sendAuthedData("GET", "/api/v1/subscription-cards/balance-summary", null, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject checkInCard(String jwt, String operationId, long contractId) throws Exception {
        String op = OfficialHttp.sanitizeInput(operationId);
        if (op.isEmpty() || contractId <= 0L) throw new ApiError(400, "签到参数无效。");
        JSONObject body = new JSONObject().put("operation_id", op).put("contract_id", contractId);
        Object data = sendAuthedData("POST", "/api/v1/subscription-cards/check-in", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject redeemCard(String jwt, String operationId, String rawCode) throws Exception {
        String op = OfficialHttp.sanitizeInput(operationId);
        String code = OfficialHttp.sanitizeInput(rawCode);
        if (op.isEmpty() || code.isEmpty()) throw new ApiError(400, "请输入有效的订阅卡码。");
        JSONObject body = new JSONObject().put("operation_id", op).put("code", code);
        Object data = sendAuthedData("POST", "/api/v1/subscription-cards/redeem", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject queryCardOperation(String jwt, String operationId) throws Exception {
        String op = OfficialHttp.sanitizeInput(operationId);
        if (op.isEmpty()) throw new ApiError(400, "操作编号无效。");
        Object data = sendAuthedData("GET", "/api/v1/subscription-cards/operations/" + encodeSegment(op), null, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject fetchCardUsage(String jwt, String before) throws Exception {
        String cleanBefore = OfficialHttp.sanitizeInput(before);
        String path = cleanBefore.isEmpty()
            ? "/api/v1/subscription-cards/usage"
            : "/api/v1/subscription-cards/usage?before=" + encodeSegment(cleanBefore);
        Object data = sendAuthedData("GET", path, null, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject fetchShopCatalog(String jwt) throws Exception {
        Object data = sendAuthedData("GET", "/api/v1/shop/products", null, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject createShopOrder(
        String jwt, long productId, long revision, String operationId, String couponCode
    ) throws Exception {
        String op = OfficialHttp.sanitizeInput(operationId);
        if (productId <= 0L || op.isEmpty()) throw new ApiError(400, "下单参数无效，请刷新商品后重试。");
        JSONObject body = new JSONObject()
            .put("product_id", productId)
            .put("revision", revision)
            .put("operation_id", op);
        String cleanCoupon = OfficialHttp.sanitizeInput(couponCode);
        if (!cleanCoupon.isEmpty()) body.put("coupon_code", cleanCoupon);
        Object data = sendAuthedData("POST", "/api/v1/shop/orders", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONArray fetchShopOrders(String jwt) throws Exception {
        Object data = sendAuthedData("GET", "/api/v1/shop/orders", null, jwt);
        return data instanceof JSONArray arr ? arr : new JSONArray();
    }

    static void cancelShopOrder(String jwt, String orderId) throws Exception {
        String id = OfficialHttp.sanitizeInput(orderId);
        if (id.isEmpty()) throw new ApiError(400, "订单编号无效。");
        sendAuthedData("POST", "/api/v1/shop/orders/" + encodeSegment(id) + "/cancel", null, jwt);
    }

    static JSONArray claimShopDelivery(String jwt, String orderId) throws Exception {
        String id = OfficialHttp.sanitizeInput(orderId);
        if (id.isEmpty()) throw new ApiError(400, "订单编号无效。");
        Object data = sendAuthedData("GET", "/api/v1/shop/orders/" + encodeSegment(id) + "/delivery", null, jwt);
        return data instanceof JSONArray arr ? arr : new JSONArray();
    }

    static JSONArray fetchInventoryCards(String jwt, long before) throws Exception {
        long safeBefore = Math.max(0L, before);
        Object data = sendAuthedData("GET", "/api/v1/subscription-cards/inventory?before=" + safeBefore, null, jwt);
        return data instanceof JSONArray arr ? arr : new JSONArray();
    }

    static JSONObject activateInventoryCard(String jwt, long id) throws Exception {
        if (id <= 0L) throw new ApiError(400, "卡片编号无效。");
        JSONObject body = new JSONObject().put("id", id).put("operation_id", "warehouse-period-" + id);
        Object data = sendAuthedData("POST", "/api/v1/subscription-cards/inventory/activate", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONArray fetchWalletCards(String jwt) throws Exception {
        Object data = sendAuthedData("GET", "/api/v1/cards", null, jwt);
        return data instanceof JSONArray arr ? arr : new JSONArray();
    }

    static JSONObject activateWalletCard(String jwt, long id) throws Exception {
        if (id <= 0L) throw new ApiError(400, "福利卡编号无效。");
        JSONObject body = new JSONObject().put("id", id);
        Object data = sendAuthedData("POST", "/api/v1/cards/activate", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONArray fetchCardActivations(String jwt, long before) throws Exception {
        long safeBefore = Math.max(0L, before);
        Object data = sendAuthedData("GET", "/api/v1/subscription-cards/activations?before=" + safeBefore, null, jwt);
        return data instanceof JSONArray arr ? arr : new JSONArray();
    }

    static JSONObject activateSubscriptionCard(
        String jwt, String operationId, long activationId, long expectedRevision
    ) throws Exception {
        String op = OfficialHttp.sanitizeInput(operationId);
        if (op.isEmpty() || activationId <= 0L || expectedRevision < 0L) {
            throw new ApiError(400, "激活参数无效。");
        }
        JSONObject body = new JSONObject()
            .put("operation_id", op)
            .put("activation_id", activationId)
            .put("expected_revision", expectedRevision);
        Object data = sendAuthedData("POST", "/api/v1/subscription-cards/activate", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject previewWalletBundle(String jwt, long id) throws Exception {
        if (id <= 0L) throw new ApiError(400, "组合卡编号无效。");
        JSONObject body = new JSONObject().put("id", id);
        Object data = sendAuthedData("POST", "/api/v1/cards/preview-entitlement", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject activateWalletBundle(String jwt, long id, String fingerprint) throws Exception {
        String fp = OfficialHttp.sanitizeInput(fingerprint);
        if (id <= 0L || fp.isEmpty()) throw new ApiError(400, "组合卡确认指纹无效，请重新预览。");
        JSONObject body = new JSONObject().put("id", id).put("fingerprint", fp);
        Object data = sendAuthedData("POST", "/api/v1/cards/activate-entitlement", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONArray fetchBenefitIssues(String jwt, long before, int limit) throws Exception {
        long safeBefore = Math.max(0L, before);
        int safeLimit = Math.max(1, Math.min(50, limit));
        String path = "/api/v1/memberships/benefits?before=" + safeBefore + "&limit=" + safeLimit;
        Object data = sendAuthedData("GET", path, null, jwt);
        return data instanceof JSONArray arr ? arr : new JSONArray();
    }

    static JSONObject activateBenefitIssue(String jwt, long id, String operationId) throws Exception {
        String op = OfficialHttp.sanitizeInput(operationId);
        if (id <= 0L || op.isEmpty()) throw new ApiError(400, "权益激活参数无效。");
        JSONObject body = new JSONObject().put("id", id).put("operation_id", op);
        Object data = sendAuthedData("POST", "/api/v1/memberships/benefits/activate", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }
}
