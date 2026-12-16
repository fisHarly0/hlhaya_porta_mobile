package com.hlhaya.porta

import org.json.JSONArray
import org.json.JSONObject

internal fun seedSignedInOfficialAuditState(c: PortaController) {
    val accF = PortaController::class.java.getDeclaredField("account").apply { isAccessible = true }
    val spacesF = PortaController::class.java.getDeclaredField("spaces").apply { isAccessible = true }
    val pubM = PortaController::class.java.getDeclaredMethod("publish").apply { isAccessible = true }
    val acc = accF.get(c) as OfficialAccount
    val sp = spacesF.get(c) as Spaces
    fun setAcc(name: String, v: Any) = OfficialAccount::class.java.getDeclaredField(name).apply { isAccessible = true }.set(acc, v)
    setAcc("accessToken", "audit-only-ram-token")
    setAcc("username", "Harly")
    setAcc("email", "harly@hlhaya.cn")
    setAcc("balance", 128.45)
    setAcc("activeKeyId", 11L)
    setAcc("keys", listOf(
        OfficialAccount.KeyEntry(11L, "Porta Mobile", "sk-audit-key-9f2a", 1L, "官方主力分组", 1.0, "active"),
        OfficialAccount.KeyEntry(12L, "轻享备用", "sk-audit-key-3b7c", 2L, "极速特惠分组", 0.65, "active"),
    ))
    setAcc("groups", listOf(OfficialAccount.GroupEntry(1L, "官方主力分组", "anthropic", 1.0)))
    val trend = JSONArray()
    val costs = doubleArrayOf(1.2, 2.8, 1.9, 4.5, 3.1, 6.2, 5.4, 3.8, 7.1, 4.9)
    for (k in costs.indices) {
        trend.put(JSONObject().put("date", "2026-12-${String.format("%02d", 7 + k)}").put("requests", 8 + k * 3).put("totalTokens", (22 + k * 9) * 1000L).put("actualCost", costs[k]))
    }
    val models = JSONArray()
        .put(JSONObject().put("model", "claude-sonnet-4-6").put("requests", 84).put("totalTokens", 312000).put("actualCost", 21.4))
        .put(JSONObject().put("model", "gpt-5.4").put("requests", 42).put("totalTokens", 185000).put("actualCost", 12.8))
        .put(JSONObject().put("model", "gemini-2.5-pro").put("requests", 26).put("totalTokens", 110000).put("actualCost", 4.6))
    setAcc("siteUsage", JSONObject().put("loaded", true).put("days", 30).put("todayRequests", 18).put("todayTokens", 64200).put("todayActualCost", 4.92).put("totalRequests", 152).put("totalTokens", 607000).put("totalActualCost", 38.80).put("activeApiKeys", 2).put("averageDurationMs", 2100.0).put("trend", trend).put("models", models))
    setAcc("redeemHistory", JSONArray().put(JSONObject().put("id", 1).put("code", "HLHY····8899").put("type", "balance").put("value", 100.0).put("usedAt", "2026-12-15T18:20:00Z")))
    sp.connect("sk-audit-key-9f2a", arrayOf("claude-sonnet-4-6", "claude-opus-4-1", "gpt-5.4", "gpt-4o-mini", "gemini-2.5-pro", "gemini-2.5-flash", "deepseek-r1", "grok-3"))
    pubM.invoke(c)
}
