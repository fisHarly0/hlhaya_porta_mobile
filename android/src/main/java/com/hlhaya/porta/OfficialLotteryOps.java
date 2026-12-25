package com.hlhaya.porta;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONObject;

/**
 * Authenticated API helpers for hlhaya lottery (/api/v1/lottery/*).
 * Reuses OfficialCommerceOps transport and error mapping; server determines all draw outcomes.
 */
final class OfficialLotteryOps {
    private static final Set<String> VALID_PREFERENCES = new HashSet<>(Arrays.asList(
        "use_general", "free_only", "credit_only", "fast_flip", "broadcast_consent"
    ));

    private OfficialLotteryOps() {}

    static JSONObject fetchPools(String jwt) throws Exception {
        Object data = OfficialCommerceOps.sendAuthedData("GET", "/api/v1/lottery/pools", null, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject fetchWallet(String jwt) throws Exception {
        Object data = OfficialCommerceOps.sendAuthedData("GET", "/api/v1/lottery/wallet", null, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject fetchBroadcast(String jwt) throws Exception {
        Object data = OfficialCommerceOps.sendAuthedData("GET", "/api/v1/lottery/broadcast", null, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject fetchRecords(String jwt, String before, String operationId, boolean all) throws Exception {
        StringBuilder qs = new StringBuilder();
        String cleanBefore = OfficialHttp.sanitizeInput(before);
        String cleanOp = OfficialHttp.sanitizeInput(operationId);
        if (!cleanBefore.isEmpty()) {
            qs.append(qs.length() == 0 ? '?' : '&').append("before=").append(OfficialCommerceOps.encodeSegment(cleanBefore));
        }
        if (!cleanOp.isEmpty()) {
            qs.append(qs.length() == 0 ? '?' : '&').append("operation_id=").append(OfficialCommerceOps.encodeSegment(cleanOp));
        }
        if (all) {
            qs.append(qs.length() == 0 ? '?' : '&').append("all=true");
        }
        String path = "/api/v1/lottery/records" + qs;
        Object data = OfficialCommerceOps.sendAuthedData("GET", path, null, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject quote(
        String jwt, String poolId, int count, boolean useGeneral, boolean freeTicketOnly
    ) throws Exception {
        String cleanPool = OfficialHttp.sanitizeInput(poolId);
        if (cleanPool.isEmpty() || (count != 1 && count != 10)) {
            throw new OfficialCommerceOps.ApiError(400, "抽卡报价参数无效。");
        }
        JSONObject body = new JSONObject()
            .put("pool_id", cleanPool)
            .put("count", count)
            .put("use_general", useGeneral)
            .put("free_ticket_only", freeTicketOnly);
        Object data = OfficialCommerceOps.sendAuthedData("POST", "/api/v1/lottery/quote", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject draw(
        String jwt, String poolId, int count, boolean useGeneral, boolean freeTicketOnly,
        String quoteId, String operationId
    ) throws Exception {
        String cleanPool = OfficialHttp.sanitizeInput(poolId);
        String cleanQuote = OfficialHttp.sanitizeInput(quoteId);
        String cleanOp = OfficialHttp.sanitizeInput(operationId);
        if (cleanPool.isEmpty() || cleanQuote.isEmpty() || cleanOp.isEmpty() || (count != 1 && count != 10)) {
            throw new OfficialCommerceOps.ApiError(400, "抽卡提交参数无效。");
        }
        JSONObject body = new JSONObject()
            .put("pool_id", cleanPool)
            .put("count", count)
            .put("use_general", useGeneral)
            .put("free_ticket_only", freeTicketOnly)
            .put("quote_id", cleanQuote)
            .put("operation_id", cleanOp);
        Object data = OfficialCommerceOps.sendAuthedData("POST", "/api/v1/lottery/draw", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject savePreference(String jwt, String field, boolean value) throws Exception {
        String cleanField = OfficialHttp.sanitizeInput(field);
        if (!VALID_PREFERENCES.contains(cleanField)) {
            throw new OfficialCommerceOps.ApiError(400, "无效的抽卡偏好项。");
        }
        JSONObject body = new JSONObject()
            .put("field", cleanField)
            .put("value", value);
        Object data = OfficialCommerceOps.sendAuthedData("POST", "/api/v1/lottery/preferences", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static JSONObject activateTicket(String jwt, long id, String operationId) throws Exception {
        String cleanOp = OfficialHttp.sanitizeInput(operationId);
        if (id <= 0L || cleanOp.isEmpty()) {
            throw new OfficialCommerceOps.ApiError(400, "免费券激活参数无效。");
        }
        JSONObject body = new JSONObject()
            .put("id", id)
            .put("operation_id", cleanOp);
        Object data = OfficialCommerceOps.sendAuthedData("POST", "/api/v1/lottery/ticket-activate", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }
}
