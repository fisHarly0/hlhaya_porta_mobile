package com.hlhaya.porta.ui.theme

import com.hlhaya.porta.PortaUiState
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class AppearancePrefs(
    val theme: Int = 1,          // 0=跟随系统, 1=浅色, 2=深色
    val contrast: Double = 1.0,  // 0.5=柔和, 1.0=标准, 1.5=高对比
    val speed: Double = 1.0,     // 0.01=关闭, 1.0=标准, 2.0=极速
    val glass: Boolean = true,
    val terminalDark: Boolean = false,
    val intro: Boolean = true,
    val introSeen: Boolean = false,
    val stream: Boolean = true,
)

data class ChatMsg(
    val line: Int,
    val role: String,
    val content: String,
    val reasoningSummary: String = "",
    val reasoningContent: String = "",
)

data class VersionMeta(val line: Int, val count: Int, val selected: Int)

data class ProjectItem(
    val id: String,
    val name: String,
    val prompt: String,
    val background: String,
    val model: String,
    val archived: Boolean,
    val chats: Int,
)

data class MemoryItem(
    val id: String,
    val revision: Int,
    val category: String,
    val label: String,
    val text: String,
    val enabled: Boolean,
)

data class ModelProfileItem(
    val model: String,
    val protocol: String,
    val maxBytes: Int,
    val maxOutput: Int,
    val effort: String,
)

data class PriceItem(val model: String, val input: Double, val output: Double)

data class ActivityTotals(
    val attempts: Long = 0,
    val completed: Long = 0,
    val failed: Long = 0,
    val interrupted: Long = 0,
    val cancelled: Long = 0,
    val possiblyBilled: Long = 0,
    val input: Long = 0,
    val output: Long = 0,
    val cache: Long = 0,
    val withInput: Long = 0,
    val withOutput: Long = 0,
    val withCache: Long = 0,
    val sent: Long = 0,
    val firstCount: Long = 0,
    val averageFirstMs: Double? = null,
    val averageMs: Double? = null,
    val successRatio: Double? = null,
    val cacheRatio: Double? = null,
    val priced: Long = 0,
    val estimatedUsd: Double? = null,
)

data class ActivityDay(val date: String, val stats: ActivityTotals)

data class ActivityReport(
    val timezone: String = "Asia/Taipei",
    val days: List<ActivityDay> = emptyList(),
    val models: Map<String, ActivityTotals> = emptyMap(),
    val total: ActivityTotals = ActivityTotals(),
)

data class BudgetLimits(val dailyUsd: Double = 0.0, val monthlyUsd: Double = 0.0)

data class PlazaModel(
    val name: String,
    val rateMultiplier: Double?,
    val fixedSaleRate: Double?,
)

data class PlazaGroup(
    val id: Long,
    val name: String,
    val rateMultiplier: Double,
    val userRateMultiplier: Double?,
    val models: List<PlazaModel>,
)

data class HistoryHit(
    val index: Int,
    val line: Int,
    val title: String,
    val preview: String,
)

data class PortaSnapshot(
    val ready: Boolean = false,
    val busy: Boolean = false,
    val space: String = "LOCAL",
    val event: String = "",
    val appearance: AppearancePrefs = AppearancePrefs(),
    val index: Int = 0,
    val draft: String = "",
    val messages: List<ChatMsg> = emptyList(),
    val versions: Map<Int, VersionMeta> = emptyMap(),
    val stream: String = "",
    val thought: String = "",
    val hasPhoto: Boolean = false,
    val model: String = "",
    val models: List<String> = emptyList(),
    val extended: Boolean = false,
    val extract: Boolean = false,
    val pins: Map<Int, String> = emptyMap(),
    val projectId: String = "",
    val projects: List<ProjectItem> = emptyList(),
    val previewPages: List<String> = emptyList(),
    val globalMemory: List<MemoryItem> = emptyList(),
    val projectMemory: List<MemoryItem> = emptyList(),
    val sessionMemory: List<MemoryItem> = emptyList(),
    val profiles: Map<String, ModelProfileItem> = emptyMap(),
    val prices: Map<String, PriceItem> = emptyMap(),
    val limits: BudgetLimits = BudgetLimits(),
    val activity: ActivityReport = ActivityReport(),
    val groups: List<PlazaGroup> = emptyList(),
    val groupId: Long = 0L,
    val balance: String = "额度暂不可用",
) {
    val isTemporary: Boolean get() = space == "TEMPORARY"
    val isOfficial: Boolean get() = space == "OFFICIAL"
    val currentProject: ProjectItem? get() = projects.firstOrNull { it.id == projectId && projectId.isNotEmpty() }
    val currentGroup: PlazaGroup? get() = groups.firstOrNull { it.id == groupId && groupId > 0L }
}

fun parseSnapshot(state: PortaUiState): PortaSnapshot {
    val root = runCatching { JSONObject(state.json) }.getOrElse { JSONObject() }
    val appObj = root.optJSONObject("appearance") ?: JSONObject()
    val appearance = AppearancePrefs(
        theme = appObj.optInt("theme", 1).coerceIn(0, 2),
        contrast = appObj.optDouble("contrast", 1.0).takeIf { it.isFinite() && it > 0 } ?: 1.0,
        speed = appObj.optDouble("speed", 1.0).takeIf { it.isFinite() && it > 0 } ?: 1.0,
        glass = appObj.optBoolean("glass", true),
        terminalDark = appObj.optBoolean("terminalDark", false),
        intro = appObj.optBoolean("intro", true),
        introSeen = appObj.optBoolean("introSeen", false),
        stream = appObj.optBoolean("stream", true),
    )

    val msgsArr = root.optJSONArray("messages") ?: JSONArray()
    val messages = buildList(msgsArr.length()) {
        for (i in 0 until msgsArr.length()) {
            val row = msgsArr.optJSONObject(i) ?: continue
            add(
                ChatMsg(
                    line = i,
                    role = row.optString("role", ""),
                    content = row.optString("content", ""),
                    reasoningSummary = row.optString("reasoning_summary", ""),
                    reasoningContent = row.optString("reasoning_content", ""),
                )
            )
        }
    }

    val verArr = root.optJSONArray("versions") ?: JSONArray()
    val versions = buildMap {
        for (i in 0 until verArr.length()) {
            val row = verArr.optJSONObject(i) ?: continue
            val line = row.optInt("line", -1)
            if (line >= 0) put(line, VersionMeta(line, row.optInt("count", 1), row.optInt("selected", 0)))
        }
    }

    val pinsObj = root.optJSONObject("pins")
    val pins = buildMap {
        if (pinsObj != null) {
            val keys = pinsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                k.toIntOrNull()?.let { put(it, pinsObj.optString(k, "NORMAL")) }
            }
        }
    }

    val modelsArr = root.optJSONArray("models") ?: JSONArray()
    val models = buildList {
        for (i in 0 until modelsArr.length()) {
            val m = modelsArr.optString(i, "")
            if (m.isNotBlank()) add(m)
        }
    }

    val projectsArr = root.optJSONArray("projects") ?: JSONArray()
    val projects = buildList {
        for (i in 0 until projectsArr.length()) {
            val p = projectsArr.optJSONObject(i) ?: continue
            add(
                ProjectItem(
                    id = p.optString("id", ""),
                    name = p.optString("name", ""),
                    prompt = p.optString("prompt", ""),
                    background = p.optString("background", ""),
                    model = p.optString("model", ""),
                    archived = p.optBoolean("archived", false),
                    chats = p.optInt("chats", 0),
                )
            )
        }
    }

    val previewArr = root.optJSONArray("preview") ?: JSONArray()
    val previewPages = buildList {
        for (i in 0 until previewArr.length()) add(previewArr.optString(i, ""))
    }

    val profilesObj = root.optJSONObject("profiles")
    val profiles = buildMap {
        if (profilesObj != null) {
            val keys = profilesObj.keys()
            while (keys.hasNext()) {
                val m = keys.next()
                val p = profilesObj.optJSONObject(m) ?: continue
                put(
                    m,
                    ModelProfileItem(
                        model = m,
                        protocol = p.optString("protocol", "CHAT"),
                        maxBytes = p.optInt("contextBytes", 98304),
                        maxOutput = p.optInt("maxOutput", 0),
                        effort = p.optString("effort", ""),
                    )
                )
            }
        }
    }

    val pricesObj = root.optJSONObject("prices")
    val prices = buildMap {
        if (pricesObj != null) {
            val keys = pricesObj.keys()
            while (keys.hasNext()) {
                val m = keys.next()
                val p = pricesObj.optJSONObject(m) ?: continue
                put(m, PriceItem(m, p.optDouble("input", 0.0), p.optDouble("output", 0.0)))
            }
        }
    }

    val limitsObj = root.optJSONObject("limits")
    val limits = BudgetLimits(
        dailyUsd = (limitsObj?.optLong("daily", 0L) ?: 0L) / 1e9,
        monthlyUsd = (limitsObj?.optLong("monthly", 0L) ?: 0L) / 1e9,
    )

    val groupsArr = root.optJSONArray("groups") ?: JSONArray()
    val groups = buildList {
        for (i in 0 until groupsArr.length()) {
            val g = groupsArr.optJSONObject(i) ?: continue
            val mArr = g.optJSONArray("models") ?: JSONArray()
            val gModels = buildList {
                for (j in 0 until mArr.length()) {
                    val m = mArr.optJSONObject(j) ?: continue
                    add(
                        PlazaModel(
                            name = m.optString("name", ""),
                            rateMultiplier = optNullableDouble(m, "rate_multiplier"),
                            fixedSaleRate = optNullableDouble(m, "fixed_sale_rate"),
                        )
                    )
                }
            }
            add(
                PlazaGroup(
                    id = g.optLong("id", 0L),
                    name = g.optString("name", ""),
                    rateMultiplier = g.optDouble("rate_multiplier", 1.0),
                    userRateMultiplier = optNullableDouble(g, "user_rate_multiplier"),
                    models = gModels,
                )
            )
        }
    }

    return PortaSnapshot(
        ready = state.ready,
        busy = state.busy,
        space = state.space,
        event = state.event,
        appearance = appearance,
        index = root.optInt("index", 0),
        draft = root.optString("draft", ""),
        messages = messages,
        versions = versions,
        stream = root.optString("stream", ""),
        thought = root.optString("thought", ""),
        hasPhoto = root.optBoolean("hasPhoto", false),
        model = root.optString("model", ""),
        models = models,
        extended = root.optBoolean("extended", false),
        extract = root.optBoolean("extract", false),
        pins = pins,
        projectId = root.optString("project", ""),
        projects = projects,
        previewPages = previewPages,
        globalMemory = parseMemories(root.optJSONArray("globalMemory")),
        projectMemory = parseMemories(root.optJSONArray("projectMemory")),
        sessionMemory = parseMemories(root.optJSONArray("sessionMemory")),
        profiles = profiles,
        prices = prices,
        limits = limits,
        activity = parseActivity(root.optJSONObject("activity")),
        groups = groups,
        groupId = root.optLong("group", 0L),
        balance = root.optString("balance", "额度暂不可用"),
    )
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
                )
            )
        }
    }
}

private fun parseMemories(arr: JSONArray?): List<MemoryItem> {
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

private fun parseActivity(obj: JSONObject?): ActivityReport {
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

private fun optNullableDouble(obj: JSONObject, key: String): Double? {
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
