package com.hlhaya.porta.ui.theme

import com.hlhaya.porta.PortaUiState
import org.json.JSONArray
import org.json.JSONObject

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
    val photoId: String = "",
    val photoIds: List<String> = emptyList(),
    val model: String = "",
) {
    val allPhotoIds: List<String>
        get() = if (photoIds.isNotEmpty()) photoIds else if (photoId.isNotEmpty()) listOf(photoId) else emptyList()
}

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
    val displayName: String = "",
    val provider: String = "",
    val contextWindow: Long? = null,
    val inputPrice: Double? = null,
    val outputPrice: Double? = null,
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
    val updated: Long = 0L,
    val pinned: Boolean = false,
)

data class BranchNode(
    val index: Int,
    val id: String,
    val parentId: String,
    val forkTurn: Int,
    val title: String,
    val turns: Int,
    val draft: String,
    val updated: Long,
    val isCurrent: Boolean,
    val turnPreviews: List<String>,
)

data class AccountKeyItem(
    val id: Long,
    val name: String,
    val masked: String,
    val groupId: Long,
    val groupName: String,
    val rateMultiplier: Double,
    val status: String,
    val active: Boolean,
)

data class AvailableGroupItem(
    val id: Long,
    val name: String,
    val platform: String,
    val rateMultiplier: Double,
)

data class LoginAgreementDoc(
    val id: String,
    val title: String,
    val content: String,
)

data class LoginAgreementState(
    val loaded: Boolean = false,
    val enabled: Boolean = false,
    val revision: String = "",
    val updatedAt: String = "",
    val documents: List<LoginAgreementDoc> = emptyList(),
    val registrationEnabled: Boolean = true,
    val emailVerifyEnabled: Boolean = true,
    val promoCodeEnabled: Boolean = true,
)

data class SiteTrendPoint(
    val date: String,
    val requests: Long,
    val totalTokens: Long,
    val inputTokens: Long,
    val outputTokens: Long,
    val cacheReadTokens: Long,
    val actualCost: Double,
)

data class SiteModelUsage(
    val model: String,
    val requests: Long,
    val totalTokens: Long,
    val actualCost: Double,
)

data class SiteUsageReport(
    val loaded: Boolean = false,
    val days: Int = 30,
    val todayRequests: Long = 0,
    val todayTokens: Long = 0,
    val todayActualCost: Double = 0.0,
    val totalRequests: Long = 0,
    val totalTokens: Long = 0,
    val totalActualCost: Double = 0.0,
    val activeApiKeys: Long = 0,
    val averageDurationMs: Double = 0.0,
    val rpm: Long = 0,
    val tpm: Long = 0,
    val trend: List<SiteTrendPoint> = emptyList(),
    val models: List<SiteModelUsage> = emptyList(),
)

data class RedeemRecord(
    val id: Long,
    val code: String,
    val type: String,
    val value: Double,
    val usedAt: String,
)

data class OfficialAccountState(
    val signedIn: Boolean = false,
    val requires2FA: Boolean = false,
    val maskedEmail: String = "",
    val email: String = "",
    val username: String = "",
    val balanceText: String = "",
    val activeKeyId: Long = 0L,
    val keys: List<AccountKeyItem> = emptyList(),
    val availableGroups: List<AvailableGroupItem> = emptyList(),
    val agreement: LoginAgreementState = LoginAgreementState(),
    val siteUsage: SiteUsageReport = SiteUsageReport(),
    val redeemHistory: List<RedeemRecord> = emptyList(),
) {
    val displayName: String get() = username.ifBlank { email.substringBefore("@") }
    val activeKey: AccountKeyItem? get() = keys.firstOrNull { it.id == activeKeyId && activeKeyId > 0L }
}

data class PortaSnapshot(
    val ready: Boolean = false,
    val busy: Boolean = false,
    val generating: Boolean = false,
    val accountBusy: Boolean = false,
    val space: String = "LOCAL",
    val event: String = "",
    val appearance: AppearancePrefs = AppearancePrefs(),
    val index: Int = 0,
    val draft: String = "",
    val pendingPrompt: String = "",
    val pendingHasPhoto: Boolean = false,
    val pendingPhotoCount: Int = 0,
    val messages: List<ChatMsg> = emptyList(),
    val versions: Map<Int, VersionMeta> = emptyMap(),
    val stream: String = "",
    val thought: String = "",
    val hasPhoto: Boolean = false,
    val photoCount: Int = 0,
    val photoSeq: Int = 0,
    val isPlaza: Boolean = false,
    val model: String = "",
    val models: List<String> = emptyList(),
    val reasoningEffort: String = "",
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
    val account: OfficialAccountState = OfficialAccountState(),
    val branches: List<BranchNode> = emptyList(),
    val runtime: TurnRuntime = TurnRuntime(),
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
            val singleId = row.optString("photoId", "")
            val idArr = row.optJSONArray("photoIds")
            val multiIds = if (idArr != null && idArr.length() > 0) {
                buildList(idArr.length()) {
                    for (j in 0 until idArr.length()) {
                        val pid = idArr.optString(j, "")
                        if (pid.isNotBlank()) add(pid)
                    }
                }
            } else if (singleId.isNotBlank()) listOf(singleId) else emptyList()
            add(
                ChatMsg(
                    line = i,
                    role = row.optString("role", ""),
                    content = row.optString("content", ""),
                    reasoningSummary = row.optString("reasoning_summary", ""),
                    reasoningContent = row.optString("reasoning_content", ""),
                    photoId = singleId.ifBlank { multiIds.firstOrNull().orEmpty() },
                    photoIds = multiIds,
                    model = row.optString("model", ""),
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
                    val ctx = if (m.has("context_window") && !m.isNull("context_window")) m.optLong("context_window", 0L).takeIf { it > 0L } else null
                    add(
                        PlazaModel(
                            name = m.optString("name", ""),
                            rateMultiplier = optNullableDouble(m, "rate_multiplier"),
                            fixedSaleRate = optNullableDouble(m, "fixed_sale_rate"),
                            displayName = m.optString("display_name", ""),
                            provider = m.optString("provider", ""),
                            contextWindow = ctx,
                            inputPrice = optNullableDouble(m, "input_price"),
                            outputPrice = optNullableDouble(m, "output_price"),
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
        generating = root.optBoolean("generating", false),
        accountBusy = root.optBoolean("accountBusy", false),
        space = state.space,
        event = state.event,
        appearance = appearance,
        index = root.optInt("index", 0),
        draft = root.optString("draft", ""),
        pendingPrompt = root.optString("pendingPrompt", ""),
        pendingHasPhoto = root.optBoolean("pendingHasPhoto", false),
        pendingPhotoCount = root.optInt("pendingPhotoCount", if (root.optBoolean("pendingHasPhoto", false)) 1 else 0),
        messages = messages,
        versions = versions,
        stream = root.optString("stream", ""),
        thought = root.optString("thought", ""),
        hasPhoto = root.optBoolean("hasPhoto", false),
        photoCount = root.optInt("photoCount", if (root.optBoolean("hasPhoto", false)) 1 else 0),
        photoSeq = root.optInt("photoSeq", 0),
        isPlaza = root.optBoolean("isPlaza", false),
        model = root.optString("model", ""),
        models = models,
        reasoningEffort = root.optString("reasoningEffort", ""),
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
        account = parseAccount(root.optJSONObject("account")),
        branches = parseBranches(root.optJSONArray("branches")),
        runtime = parseTurnRuntime(root.optJSONObject("runtime")),
    )
}
