package com.hlhaya.porta.ui.theme

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

internal fun parseAccount(obj: JSONObject?): OfficialAccountState {
    if (obj == null) return OfficialAccountState()
    val kArr = obj.optJSONArray("keys") ?: JSONArray()
    val keys = buildList(kArr.length()) {
        for (i in 0 until kArr.length()) {
            val row = kArr.optJSONObject(i) ?: continue
            val id = row.optLong("id", 0L)
            if (id <= 0L) continue
            add(
                AccountKeyItem(
                    id = id,
                    name = row.optString("name", ""),
                    masked = row.optString("masked", ""),
                    groupId = row.optLong("groupId", 0L),
                    groupName = row.optString("groupName", "默认分组"),
                    rateMultiplier = row.optDouble("rateMultiplier", 1.0).takeIf { it.isFinite() && it > 0 } ?: 1.0,
                    status = row.optString("status", "active"),
                    active = row.optBoolean("active", false),
                )
            )
        }
    }
    val gArr = obj.optJSONArray("availableGroups") ?: JSONArray()
    val groups = buildList(gArr.length()) {
        for (i in 0 until gArr.length()) {
            val row = gArr.optJSONObject(i) ?: continue
            val id = row.optLong("id", 0L)
            if (id <= 0L) continue
            add(
                AvailableGroupItem(
                    id = id,
                    name = row.optString("name", ""),
                    platform = row.optString("platform", ""),
                    rateMultiplier = row.optDouble("rateMultiplier", 1.0).takeIf { it.isFinite() && it > 0 } ?: 1.0,
                )
            )
        }
    }
    val agObj = obj.optJSONObject("agreement")
    val agDocsArr = agObj?.optJSONArray("documents") ?: JSONArray()
    val agDocs = buildList(agDocsArr.length()) {
        for (i in 0 until agDocsArr.length()) {
            val d = agDocsArr.optJSONObject(i) ?: continue
            val title = d.optString("title", "")
            if (title.isNotBlank()) {
                add(LoginAgreementDoc(d.optString("id", "doc-$i"), title, d.optString("content", "")))
            }
        }
    }
    val agreement = LoginAgreementState(
        loaded = agObj?.optBoolean("loaded", false) ?: false,
        enabled = agObj?.optBoolean("enabled", false) ?: false,
        revision = agObj?.optString("revision", "") ?: "",
        updatedAt = agObj?.optString("updatedAt", "") ?: "",
        documents = agDocs,
        registrationEnabled = agObj?.optBoolean("registrationEnabled", true) ?: true,
        emailVerifyEnabled = agObj?.optBoolean("emailVerifyEnabled", true) ?: true,
        promoCodeEnabled = agObj?.optBoolean("promoCodeEnabled", true) ?: true,
    )
    return OfficialAccountState(
        signedIn = obj.optBoolean("signedIn", false),
        requires2FA = obj.optBoolean("requires2FA", false),
        maskedEmail = obj.optString("maskedEmail", ""),
        email = obj.optString("email", ""),
        username = obj.optString("username", ""),
        balanceText = obj.optString("balanceText", ""),
        activeKeyId = obj.optLong("activeKeyId", 0L),
        keys = keys,
        availableGroups = groups,
        agreement = agreement,
        siteUsage = parseSiteUsage(obj.optJSONObject("siteUsage")),
        redeemHistory = parseRedeemHistory(obj.optJSONArray("redeemHistory")),
    )
}

private fun parseSiteUsage(obj: JSONObject?): SiteUsageReport {
    if (obj == null || !obj.optBoolean("loaded", false)) return SiteUsageReport()
    val tArr = obj.optJSONArray("trend") ?: JSONArray()
    val trend = buildList(tArr.length()) {
        for (i in 0 until tArr.length()) {
            val r = tArr.optJSONObject(i) ?: continue
            add(
                SiteTrendPoint(
                    date = r.optString("date", ""),
                    requests = r.optLong("requests", 0L),
                    totalTokens = r.optLong("totalTokens", 0L),
                    inputTokens = r.optLong("inputTokens", 0L),
                    outputTokens = r.optLong("outputTokens", 0L),
                    cacheReadTokens = r.optLong("cacheReadTokens", 0L),
                    actualCost = r.optDouble("actualCost", 0.0).takeIf { it.isFinite() && it >= 0 } ?: 0.0,
                )
            )
        }
    }
    val mArr = obj.optJSONArray("models") ?: JSONArray()
    val models = buildList(mArr.length()) {
        for (i in 0 until mArr.length()) {
            val m = mArr.optJSONObject(i) ?: continue
            add(
                SiteModelUsage(
                    model = m.optString("model", ""),
                    requests = m.optLong("requests", 0L),
                    totalTokens = m.optLong("totalTokens", 0L),
                    actualCost = m.optDouble("actualCost", 0.0).takeIf { it.isFinite() && it >= 0 } ?: 0.0,
                )
            )
        }
    }
    return SiteUsageReport(
        loaded = true,
        days = obj.optInt("days", 30),
        todayRequests = obj.optLong("todayRequests", 0L),
        todayTokens = obj.optLong("todayTokens", 0L),
        todayActualCost = obj.optDouble("todayActualCost", 0.0).takeIf { it.isFinite() && it >= 0 } ?: 0.0,
        totalRequests = obj.optLong("totalRequests", 0L),
        totalTokens = obj.optLong("totalTokens", 0L),
        totalActualCost = obj.optDouble("totalActualCost", 0.0).takeIf { it.isFinite() && it >= 0 } ?: 0.0,
        activeApiKeys = obj.optLong("activeApiKeys", 0L),
        averageDurationMs = obj.optDouble("averageDurationMs", 0.0).takeIf { it.isFinite() && it >= 0 } ?: 0.0,
        rpm = obj.optLong("rpm", 0L),
        tpm = obj.optLong("tpm", 0L),
        trend = trend,
        models = models,
    )
}

private fun parseRedeemHistory(arr: JSONArray?): List<RedeemRecord> {
    if (arr == null) return emptyList()
    return buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val r = arr.optJSONObject(i) ?: continue
            add(
                RedeemRecord(
                    id = r.optLong("id", i.toLong()),
                    code = r.optString("code", ""),
                    type = r.optString("type", "balance"),
                    value = r.optDouble("value", 0.0).takeIf { it.isFinite() } ?: 0.0,
                    usedAt = r.optString("usedAt", ""),
                )
            )
        }
    }
}

internal fun parseBranches(arr: JSONArray?): List<BranchNode> {
    if (arr == null) return emptyList()
    return buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            val pArr = row.optJSONArray("turnPreviews") ?: JSONArray()
            val previews = buildList(pArr.length()) {
                for (j in 0 until pArr.length()) add(pArr.optString(j, ""))
            }
            add(
                BranchNode(
                    index = row.optInt("index", 0),
                    id = row.optString("id", "chat-$i"),
                    parentId = row.optString("parentId", ""),
                    forkTurn = row.optInt("forkTurn", -1),
                    title = row.optString("title", "新对话"),
                    turns = row.optInt("turns", 0),
                    draft = row.optString("draft", ""),
                    updated = row.optLong("updated", 0L),
                    isCurrent = row.optBoolean("current", false),
                    turnPreviews = previews,
                )
            )
        }
    }
}

fun parseHistoryHits(json: String): List<HistoryHit> {
    val arr = runCatching { JSONArray(json) }.getOrElse { JSONArray() }
    return buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            add(
                HistoryHit(
                    index = row.optInt("index", 0),
                    line = row.optInt("line", -1),
                    title = row.optString("title", "新对话"),
                    preview = row.optString("preview", ""),
                    updated = row.optLong("updated", 0L),
                    pinned = row.optBoolean("pinned", false),
                )
            )
        }
    }
}

internal fun parseMemories(arr: JSONArray?): List<MemoryItem> {
    if (arr == null) return emptyList()
    return buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            add(
                MemoryItem(
                    id = row.optString("id", ""),
                    revision = row.optInt("revision", 0),
                    category = row.optString("category", "PREFERENCE"),
                    label = row.optString("label", ""),
                    text = row.optString("text", ""),
                    enabled = row.optBoolean("enabled", true),
                )
            )
        }
    }
}

private fun parseTotals(obj: JSONObject?): ActivityTotals {
    if (obj == null) return ActivityTotals()
    return ActivityTotals(
        attempts = obj.optLong("attempts", 0),
        completed = obj.optLong("completed", 0),
        failed = obj.optLong("failed", 0),
        interrupted = obj.optLong("interrupted", 0),
        cancelled = obj.optLong("cancelled", 0),
        possiblyBilled = obj.optLong("possiblyBilled", 0),
        input = obj.optLong("input", 0),
        output = obj.optLong("output", 0),
        cache = obj.optLong("cache", 0),
        withInput = obj.optLong("withInput", 0),
        withOutput = obj.optLong("withOutput", 0),
        withCache = obj.optLong("withCache", 0),
        sent = obj.optLong("sent", 0),
        firstCount = obj.optLong("firstCount", 0),
        averageFirstMs = optNullableDouble(obj, "averageFirstMs"),
        averageMs = optNullableDouble(obj, "averageMs"),
        successRatio = optNullableDouble(obj, "successRatio"),
        cacheRatio = optNullableDouble(obj, "cacheRatio"),
        priced = obj.optLong("priced", 0),
        estimatedUsd = optNullableDouble(obj, "estimatedUSD"),
    )
}

internal fun parseActivity(obj: JSONObject?): ActivityReport {
    if (obj == null) return ActivityReport()
    val daysArr = obj.optJSONArray("days") ?: JSONArray()
    val days = buildList(daysArr.length()) {
        for (i in 0 until daysArr.length()) {
            val d = daysArr.optJSONObject(i) ?: continue
            add(ActivityDay(d.optString("date", ""), parseTotals(d)))
        }
    }
    val modelsObj = obj.optJSONObject("models")
    val models = buildMap {
        if (modelsObj != null) {
            val keys = modelsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                put(k, parseTotals(modelsObj.optJSONObject(k)))
            }
        }
    }
    return ActivityReport(
        timezone = obj.optString("timezone", "Asia/Taipei"),
        days = days,
        models = models,
        total = parseTotals(obj.optJSONObject("total")),
    )
}

internal fun optNullableDouble(obj: JSONObject, key: String): Double? {
    if (!obj.has(key) || obj.isNull(key)) return null
    val v = obj.optDouble(key, Double.NaN)
    return if (v.isFinite()) v else null
}

fun formatTokensCompact(tokens: Long): String = when {
    tokens >= 1_000_000L -> String.format(Locale.US, "%.2fM", tokens / 1_000_000.0)
    tokens >= 10_000L -> String.format(Locale.US, "%.1fK", tokens / 1_000.0)
    else -> String.format(Locale.US, "%,d", tokens)
}

fun formatUsd(amount: Double): String = when {
    amount > 0.0 && amount < 0.0001 -> "< $0.0001"
    amount != 0.0 && kotlin.math.abs(amount) < 1.0 -> String.format(Locale.US, "$%.4f", amount)
    else -> String.format(Locale.US, "$%,.2f", amount)
}

data class InterruptedTurn(
    val prompt: String = "",
    val text: String = "",
    val thought: String = "",
    val elapsedMs: Long = 0L,
)

data class TurnRuntime(
    val turnStartedMs: Long = 0L,
    val lastTurnMs: Long = 0L,
    val queuePaused: Boolean = false,
    val queued: List<String> = emptyList(),
    val interrupted: InterruptedTurn? = null,
)

internal fun parseTurnRuntime(obj: JSONObject?): TurnRuntime {
    if (obj == null) return TurnRuntime()
    val qArr = obj.optJSONArray("queued") ?: JSONArray()
    val queued = buildList(qArr.length()) {
        for (i in 0 until qArr.length()) {
            val s = qArr.optString(i, "")
            if (s.isNotBlank()) add(s)
        }
    }
    val intObj = obj.optJSONObject("interrupted")
    val interrupted = intObj?.takeIf { it.optString("text", "").isNotBlank() }?.let {
        InterruptedTurn(
            prompt = it.optString("prompt", ""),
            text = it.optString("text", ""),
            thought = it.optString("thought", ""),
            elapsedMs = it.optLong("elapsedMs", 0L),
        )
    }
    return TurnRuntime(
        turnStartedMs = obj.optLong("turnStartedMs", 0L),
        lastTurnMs = obj.optLong("lastTurnMs", 0L),
        queuePaused = obj.optBoolean("queuePaused", false),
        queued = queued,
        interrupted = interrupted,
    )
}
