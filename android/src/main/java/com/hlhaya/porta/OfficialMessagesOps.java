package com.hlhaya.porta;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Authenticated API helpers for hlhaya site announcements (/api/v1/announcements)
 * and entitlement/admin direct-message inbox (/api/v1/inbox).
 */
final class OfficialMessagesOps {
    private OfficialMessagesOps() {}

    static JSONArray fetchAnnouncements(String jwt, boolean unreadOnly) throws Exception {
        String path = unreadOnly ? "/api/v1/announcements?unread_only=1" : "/api/v1/announcements";
        Object data = OfficialCommerceOps.sendAuthedData("GET", path, null, jwt);
        return data instanceof JSONArray arr ? arr : new JSONArray();
    }

    static void markAnnouncementRead(String jwt, long id) throws Exception {
        if (id <= 0L) throw new OfficialCommerceOps.ApiError(400, "公告编号无效。");
        OfficialCommerceOps.sendAuthedData("POST", "/api/v1/announcements/" + id + "/read", null, jwt);
    }

    static JSONObject fetchInbox(String jwt, long beforeId, int limit) throws Exception {
        long safeBefore = Math.max(0L, beforeId);
        int safeLimit = Math.max(1, Math.min(50, limit));
        String path = "/api/v1/inbox?before_id=" + safeBefore + "&limit=" + safeLimit;
        Object data = OfficialCommerceOps.sendAuthedData("GET", path, null, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }

    static void markInboxRead(String jwt, long id) throws Exception {
        if (id <= 0L) throw new OfficialCommerceOps.ApiError(400, "私信编号无效。");
        OfficialCommerceOps.sendAuthedData("POST", "/api/v1/inbox/" + id + "/read", null, jwt);
    }

    static JSONObject markAllInboxRead(String jwt, long throughId) throws Exception {
        if (throughId <= 0L) throw new OfficialCommerceOps.ApiError(400, "游标编号无效。");
        JSONObject body = new JSONObject().put("through_id", throughId);
        Object data = OfficialCommerceOps.sendAuthedData("POST", "/api/v1/inbox/read-all", body, jwt);
        return data instanceof JSONObject obj ? obj : new JSONObject();
    }
}
