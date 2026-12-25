package com.hlhaya.porta.ui.personal

import java.math.BigDecimal
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

data class LotteryLimit(val kind: String = "unset", val value: Int = 0)
data class LotteryScope(val kind: String = "", val groupIds: List<Long> = emptyList(), val models: List<String> = emptyList())
data class LotteryTerms(val activation: String = "", val validSeconds: Long? = null, val claimSeconds: Long? = null)
data class LotteryPrizeItem(
    val kind: String = "",
    val productIds: List<Long> = emptyList(),
    val count: Int? = null,
    val durationSeconds: Long? = null,
    val activation: String = "",
)

data class LotteryPrize(
    val key: String,
    val name: String,
    val kind: String,
    val amountMinor: Long,
    val quantity: Int,
    val weightBp: Int,
    val visualTier: String,
    val scope: LotteryScope,
    val terms: LotteryTerms,
    val ticketPoolIds: List<String> = emptyList(),
    val items: List<LotteryPrizeItem> = emptyList(),
)

data class LotteryPool(
    val id: String,
    val name: String,
    val description: String,
    val state: String,
    val ready: Boolean,
    val tenAvailable: Boolean,
    val tenUnavailableReasons: List<String>,
    val pauseReasons: List<String>,
    val priceMinor: Long,
    val paidUsed: Int,
    val couponUsed: Int,
    val dailyLimit: LotteryLimit,
    val couponCountsDaily: Boolean,
    val prizes: List<LotteryPrize>,
    val useGeneralDefault: Boolean,
    val allowMix: Boolean = true,
    val paymentOrder: List<String> = listOf("pool_ticket", "general_ticket", "balance"),
)

data class LotteryDisplayConfig(
    val flipMs: Map<String, Int> = emptyMap(),
    val fastDefault: Boolean = false,
    val reducedMotion: Boolean = false,
    val broadcastEnabled: Boolean = false,
)

data class LotteryPoolsState(
    val items: List<LotteryPool> = emptyList(),
    val revision: Int = 0,
    val dayDate: String = "",
    val dayEndsAt: String = "",
    val display: LotteryDisplayConfig = LotteryDisplayConfig(),
)

data class LotteryTicket(
    val id: Long,
    val remaining: Int,
    val original: Int?,
    val poolIds: List<String>,
    val availableAt: String?,
    val expiresAt: String?,
    val claimDeadline: String?,
)

data class LotteryTokenRule(val enabled: Boolean, val threshold: Long, val ticketsPerStep: Int)

data class LotteryPreferences(
    val useGeneral: Boolean? = null,
    val freeOnly: Boolean? = null,
    val creditOnly: Boolean? = null,
    val fastFlip: Boolean? = null,
    val broadcastConsent: Boolean? = null,
)

data class LotteryWallet(
    val balanceCny: String = "0",
    val tempBalanceCny: String = "0",
    val tickets: List<LotteryTicket> = emptyList(),
    val tokenRemainder: Long = 0L,
    val tokenIssuedTotal: Long = 0L,
    val pendingUsage: Int = 0,
    val cashFallbackDefault: Boolean = true,
    val tokenRule: LotteryTokenRule? = null,
    val preferences: LotteryPreferences = LotteryPreferences(),
    val serverTime: String = "",
)

data class LotteryDrawRequest(
    val poolId: String,
    val count: Int,
    val useGeneral: Boolean,
    val freeTicketOnly: Boolean,
    val quoteId: String = "",
    val operationId: String = "",
)

data class LotteryQuoteTicket(val lotId: Long, val count: Int, val general: Boolean)

data class LotteryQuote(
    val quoteId: String,
    val revision: Int,
    val request: LotteryDrawRequest,
    val tickets: List<LotteryQuoteTicket>,
    val paidCount: Int,
    val couponCount: Int,
    val feeCny: String,
    val expiresAt: String,
    val tempFeeCny: String = "0",
    val permanentFeeCny: String = "0",
)

data class LotteryDrawItem(val drawIndex: Int, val prize: LotteryPrize)

data class LotteryBatch(
    val batchId: String,
    val operationId: String,
    val poolId: String,
    val count: Int,
    val feeCny: String,
    val items: List<LotteryDrawItem>,
    val status: String,
    val tempFeeCny: String = "0",
    val permanentFeeCny: String = "0",
)

data class LotteryBroadcastItem(val nickname: String, val prize: String)
data class LotteryRecordsPage(val items: List<LotteryBatch> = emptyList(), val nextBefore: String = "")

data class LotteryBundle(
    val pools: LotteryPoolsState? = null,
    val poolsStatus: Int = 0,
    val poolsError: String = "",
    val wallet: LotteryWallet? = null,
    val walletStatus: Int = 0,
    val walletError: String = "",
    val records: List<LotteryBatch> = emptyList(),
    val nextBefore: String = "",
    val recordsStatus: Int = 0,
    val recordsError: String = "",
    val broadcast: List<LotteryBroadcastItem> = emptyList(),
)

val LOTTERY_REASON_TEXT: Map<String, String> = mapOf(
    "shared_inventory_unavailable" to "共用卡方案暂不可发行，等待站长处理",
    "root_resume_required" to "等待站长确认恢复",
    "manual_closed" to "奖池尚未开放",
    "inventory_insufficient" to "奖品库存不足，等待补充",
    "daily_budget_insufficient" to "今日发奖预算已用完",
    "total_budget_insufficient" to "发奖总预算不足",
    "batch_unavailable" to "当前资源不足十连，可选择单抽",
    "daily_limit" to "今日付费次数不足",
    "balance_insufficient" to "可用余额不足",
    "free_tickets_insufficient" to "可用免费券不足",
    "pool_unavailable" to "奖池尚未解锁",
    "mixed_payment_disabled" to "该奖池不支持混合支付",
)

private const val LOTTERY_CONFLICT_MSG = "配置或资产已变化，请重新预览；开奖结果请按原请求编号查询"

fun lotteryReasonText(raw: String): String = LOTTERY_REASON_TEXT[raw.trim()] ?: raw.trim()

fun isLotteryDefinitive409(status: Int, rawError: String): Boolean {
    if (status != 409) return false
    val key = rawError.trim()
    return LOTTERY_REASON_TEXT.containsKey(key) || key == LOTTERY_CONFLICT_MSG
}

fun lotteryTierRank(tier: String): Int = when (tier) {
    "inferior" -> 0
    "common" -> 1
    "uncommon" -> 2
    "rare" -> 3
    "epic" -> 4
    else -> 1
}

fun lotteryTierName(tier: String): String = when (tier) {
    "inferior" -> "普通"
    "common" -> "常见"
    "uncommon" -> "优良"
    "rare" -> "稀有"
    "epic" -> "史诗"
    else -> "常见"
}

fun formatQuoteMoney(raw: String): String {
    val clean = raw.trim().removePrefix("¥")
    if (clean.isEmpty()) return "¥0.00"
    val parts = clean.split('.', limit = 2)
    val whole = parts[0].ifEmpty { "0" }
    val frac = (parts.getOrNull(1) ?: "").trimEnd('0').padEnd(2, '0')
    return "¥$whole.$frac"
}

fun formatLotteryMoney(raw: String): String {
    val clean = raw.trim().removePrefix("¥")
    val num = runCatching { BigDecimal(clean) }.getOrNull() ?: return "¥${clean.ifEmpty { "0.00" }}"
    val nonZeroSubCent = num.compareTo(BigDecimal.ZERO) != 0 && num.abs() < BigDecimal("0.01")
    return if (nonZeroSubCent) "¥${num.setScale(8, java.math.RoundingMode.HALF_UP).toPlainString()}"
    else "¥${num.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()}"
}

fun formatPrizeValue(prize: LotteryPrize): String = when (prize.kind) {
    "balance", "call_credit" -> {
        val totalMinor = runCatching { Math.multiplyExact(prize.amountMinor, prize.quantity.toLong()) }
            .getOrDefault(prize.amountMinor * prize.quantity.toLong())
        formatFen(totalMinor)
    }
    "draw_ticket" -> "${prize.quantity} 张"
    "none" -> "—"
    "bundle" -> {
        val elig = prize.items.firstOrNull { it.kind == "purchase_eligibility" }
        if (elig != null && prize.items.size == 1) {
            if ((elig.count ?: 0) > 0) "${elig.count} 次" else "有效期内不限次"
        } else "组合礼包"
    }
    else -> "组合礼包"
}

fun formatPrizeScope(scope: LotteryScope): String = buildList {
    if (scope.kind == "all_allowed") add("所有已获准调用的模型")
    if (scope.models.isNotEmpty()) add(scope.models.joinToString("、"))
    if (scope.groupIds.isNotEmpty()) add("分组 ${scope.groupIds.joinToString("、")}")
}.joinToString(" · ")

fun parseIsoMillis(iso: String?): Long? =
    iso?.trim()?.takeIf { it.isNotEmpty() }?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

fun countAvailableTickets(tickets: List<LotteryTicket>, poolId: String, general: Boolean, nowMs: Long): Int =
    tickets.filter { t ->
        if (t.remaining <= 0 || t.availableAt.isNullOrBlank()) return@filter false
        val expMs = parseIsoMillis(t.expiresAt)
        if (expMs != null && expMs <= nowMs) return@filter false
        if (general) t.poolIds.isEmpty() else t.poolIds.contains(poolId)
    }.sumOf { it.remaining }

fun remainingDailyPaidDraws(pool: LotteryPool?): Int? {
    if (pool == null || pool.dailyLimit.kind == "unlimited") return null
    val used = pool.paidUsed + if (pool.couponCountsDaily) pool.couponUsed else 0
    return (pool.dailyLimit.value - used).coerceAtLeast(0)
}

fun isTenDrawBlocked(pool: LotteryPool?, count: Int): Boolean =
    count == 10 && pool != null && pool.ready && !pool.tenAvailable

fun tenDrawBlockMessage(pool: LotteryPool?): String {
    val reasons = pool?.tenUnavailableReasons.orEmpty()
    return when {
        reasons.any { it == "daily_budget_insufficient" || it == "total_budget_insufficient" } ->
            "奖池剩余发奖预算不足以支持十连。免费券仍可用于单抽。"
        reasons.any { it == "inventory_insufficient" || it == "shared_inventory_unavailable" } ->
            "奖池剩余奖品库存不足以支持十连。免费券仍可用于单抽。"
        else -> "奖池当前资源不足以支持十连。可先单抽，或稍后再试。"
    }
}

fun sortLotteryRevealOrder(items: List<LotteryDrawItem>, alreadyRevealed: Set<Int>): List<Int> =
    items.mapIndexedNotNull { idx, item ->
        if (idx in alreadyRevealed) null else idx to lotteryTierRank(item.prize.visualTier)
    }.sortedWith(compareBy({ it.second }, { it.first })).map { it.first }

private fun JSONObject.optNullStr(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

private fun JSONObject.optNullBool(key: String): Boolean? =
    if (!has(key) || isNull(key)) null else optBoolean(key)

private fun JSONObject.optStrList(key: String): List<String> {
    val arr = optJSONArray(key) ?: return emptyList()
    return List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
}

private fun JSONObject.optLongListLocal(key: String): List<Long> {
    val arr = optJSONArray(key) ?: return emptyList()
    return List(arr.length()) { arr.optLong(it) }
}

private fun parsePrize(o: JSONObject): LotteryPrize {
    val s = o.optJSONObject("scope") ?: JSONObject()
    val t = o.optJSONObject("terms") ?: JSONObject()
    val itemsArr = o.optJSONArray("items")
    val prizeItems = if (itemsArr == null) emptyList() else (0 until itemsArr.length()).mapNotNull { i ->
        val it = itemsArr.optJSONObject(i) ?: return@mapNotNull null
        LotteryPrizeItem(
            kind = it.optString("kind", ""),
            productIds = it.optLongListLocal("product_ids"),
            count = if (it.has("count") && !it.isNull("count")) it.optInt("count") else null,
            durationSeconds = if (it.has("duration_seconds") && !it.isNull("duration_seconds")) it.optLong("duration_seconds") else null,
            activation = it.optString("activation", ""),
        )
    }
    return LotteryPrize(
        key = o.optString("key", ""),
        name = o.optString("name", "奖品"),
        kind = o.optString("kind", "none"),
        amountMinor = o.optLong("amount_minor", 0L),
        quantity = o.optInt("quantity", 1),
        weightBp = o.optInt("weight_bp", 0),
        visualTier = o.optString("visual_tier", "common"),
        scope = LotteryScope(s.optString("kind", ""), s.optLongListLocal("group_ids"), s.optStrList("models")),
        terms = LotteryTerms(
            activation = t.optString("activation", ""),
            validSeconds = if (t.has("valid_seconds") && !t.isNull("valid_seconds")) t.optLong("valid_seconds") else null,
            claimSeconds = if (t.has("claim_seconds") && !t.isNull("claim_seconds")) t.optLong("claim_seconds") else null,
        ),
        ticketPoolIds = o.optStrList("ticket_pool_ids"),
        items = prizeItems,
    )
}

fun parseLotteryPools(obj: JSONObject?): LotteryPoolsState? {
    if (obj == null) return null
    val arr = obj.optJSONArray("items") ?: JSONArray()
    val items = List(arr.length()) { idx ->
        val p = arr.getJSONObject(idx)
        val lim = p.optJSONObject("daily_limit") ?: JSONObject()
        val prizesArr = p.optJSONArray("prizes") ?: JSONArray()
        val payment = p.optJSONObject("payment")
        LotteryPool(
            id = p.optString("id", ""),
            name = p.optString("name", p.optString("id", "奖池")),
            description = p.optString("description", ""),
            state = p.optString("state", "unpublished"),
            ready = p.optBoolean("ready", false),
            tenAvailable = !p.has("ten_available") || p.isNull("ten_available") || p.optBoolean("ten_available", true),
            tenUnavailableReasons = p.optStrList("ten_unavailable_reasons"),
            pauseReasons = p.optStrList("pause_reasons"),
            priceMinor = p.optLong("price_minor", 0L),
            paidUsed = p.optInt("paid_used", 0),
            couponUsed = p.optInt("coupon_used", 0),
            dailyLimit = LotteryLimit(lim.optString("kind", "unset"), lim.optInt("value", 0)),
            couponCountsDaily = p.optBoolean("coupon_counts_daily", false),
            prizes = List(prizesArr.length()) { parsePrize(prizesArr.getJSONObject(it)) },
            useGeneralDefault = payment?.optBoolean("use_general_default", true) ?: true,
            allowMix = payment?.let { !it.has("allow_mix") || it.isNull("allow_mix") || it.optBoolean("allow_mix", true) } ?: true,
            paymentOrder = payment?.optStrList("order")?.takeIf { it.isNotEmpty() } ?: listOf("pool_ticket", "general_ticket", "balance"),
        )
    }
    val d = obj.optJSONObject("display") ?: JSONObject()
    val flipObj = d.optJSONObject("flip_ms") ?: JSONObject()
    val flipMap = mutableMapOf<String, Int>()
    val it = flipObj.keys()
    while (it.hasNext()) { val k = it.next(); flipMap[k] = flipObj.optInt(k, 300) }
    val day = obj.optJSONObject("day") ?: JSONObject()
    return LotteryPoolsState(
        items = items,
        revision = obj.optInt("revision", 0),
        dayDate = day.optString("date", ""),
        dayEndsAt = day.optString("ends_at", ""),
        display = LotteryDisplayConfig(
            flipMs = flipMap,
            fastDefault = d.optBoolean("fast_default", false),
            reducedMotion = d.optBoolean("reduced_motion", false),
            broadcastEnabled = d.optBoolean("broadcast_enabled", false),
        ),
    )
}

fun parseLotteryWallet(obj: JSONObject?): LotteryWallet? {
    if (obj == null) return null
    val tArr = obj.optJSONArray("tickets") ?: JSONArray()
    val tickets = List(tArr.length()) { idx ->
        val t = tArr.getJSONObject(idx)
        val spec = t.optJSONObject("spec") ?: JSONObject()
        LotteryTicket(
            id = t.optLong("id", 0L),
            remaining = t.optInt("remaining", 0),
            original = if (t.has("original") && !t.isNull("original")) t.optInt("original") else null,
            poolIds = spec.optStrList("pool_ids"),
            availableAt = t.optNullStr("available_at"),
            expiresAt = t.optNullStr("expires_at"),
            claimDeadline = t.optNullStr("claim_deadline"),
        )
    }
    val prog = obj.optJSONObject("token_progress") ?: JSONObject()
    val rule = obj.optJSONObject("token_rule")?.let {
        LotteryTokenRule(it.optBoolean("enabled", false), it.optLong("threshold", 0L), it.optInt("tickets_per_step", 0))
    }
    val prefs = obj.optJSONObject("preferences") ?: JSONObject()
    val policy = obj.optJSONObject("credit_policy")
    return LotteryWallet(
        balanceCny = obj.optString("balance_cny", "0"),
        tempBalanceCny = obj.optString("temp_balance_cny", "0"),
        tickets = tickets,
        tokenRemainder = prog.optLong("remainder", 0L),
        tokenIssuedTotal = prog.optLong("issued_total", 0L),
        pendingUsage = obj.optInt("pending_usage", 0),
        cashFallbackDefault = policy?.optBoolean("cash_fallback_default", true) ?: true,
        tokenRule = rule,
        preferences = LotteryPreferences(
            useGeneral = prefs.optNullBool("use_general"),
            freeOnly = prefs.optNullBool("free_only"),
            creditOnly = prefs.optNullBool("credit_only"),
            fastFlip = prefs.optNullBool("fast_flip"),
            broadcastConsent = prefs.optNullBool("broadcast_consent"),
        ),
        serverTime = obj.optString("server_time", ""),
    )
}

fun parseLotteryBatch(obj: JSONObject): LotteryBatch {
    val arr = obj.optJSONArray("items") ?: JSONArray()
    return LotteryBatch(
        batchId = obj.optString("batch_id", ""),
        operationId = obj.optString("operation_id", ""),
        poolId = obj.optString("pool_id", ""),
        count = obj.optInt("count", arr.length()),
        feeCny = obj.optString("fee_cny", "0"),
        items = List(arr.length()) { idx ->
            val row = arr.getJSONObject(idx)
            LotteryDrawItem(row.optInt("draw_index", idx), parsePrize(row.optJSONObject("prize") ?: JSONObject()))
        },
        status = obj.optString("status", ""),
        tempFeeCny = obj.optString("temp_fee_cny", "0"),
        permanentFeeCny = obj.optString("permanent_fee_cny", "0"),
    )
}

fun parseLotteryRecordsPage(obj: JSONObject?): LotteryRecordsPage {
    if (obj == null) return LotteryRecordsPage()
    val arr = obj.optJSONArray("items") ?: JSONArray()
    val items = List(arr.length()) { parseLotteryBatch(arr.getJSONObject(it)) }
    val next = obj.optString("next_before", "").ifBlank { items.lastOrNull()?.batchId.orEmpty() }
    return LotteryRecordsPage(items = items, nextBefore = next)
}

fun parseLotteryQuote(rawJson: String): LotteryQuote? = runCatching {
    val obj = JSONObject(rawJson)
    val req = obj.optJSONObject("request") ?: JSONObject()
    val tArr = obj.optJSONArray("tickets") ?: JSONArray()
    LotteryQuote(
        quoteId = obj.optString("quote_id", ""),
        revision = obj.optInt("revision", 0),
        request = LotteryDrawRequest(
            poolId = req.optString("pool_id", ""),
            count = req.optInt("count", 1),
            useGeneral = req.optBoolean("use_general", true),
            freeTicketOnly = req.optBoolean("free_ticket_only", false),
        ),
        tickets = List(tArr.length()) { idx ->
            val t = tArr.getJSONObject(idx)
            LotteryQuoteTicket(t.optLong("lot_id", 0L), t.optInt("count", 0), t.optBoolean("general", false))
        },
        paidCount = obj.optInt("paid_count", 0),
        couponCount = obj.optInt("coupon_count", 0),
        feeCny = obj.optString("fee_cny", "0"),
        expiresAt = obj.optString("expires_at", ""),
        tempFeeCny = obj.optString("temp_fee_cny", "0"),
        permanentFeeCny = obj.optString("permanent_fee_cny", "0"),
    )
}.getOrNull()

fun parseLotteryBundle(rawJson: String): LotteryBundle = runCatching {
    val root = JSONObject(rawJson)
    val pools = if (root.optInt("poolsStatus") == 200) parseLotteryPools(root.optJSONObject("pools")) else null
    val wallet = if (root.optInt("walletStatus") == 200) parseLotteryWallet(root.optJSONObject("wallet")) else null
    val recordsPage = if (root.optInt("recordsStatus") == 200) parseLotteryRecordsPage(root.optJSONObject("records")) else LotteryRecordsPage()
    val bArr = root.optJSONObject("broadcast")?.optJSONArray("items") ?: JSONArray()
    val broadcast = List(bArr.length()) { idx ->
        val row = bArr.getJSONObject(idx)
        LotteryBroadcastItem(row.optString("nickname", ""), row.optString("prize", ""))
    }.filter { it.prize.isNotBlank() }
    LotteryBundle(
        pools = pools,
        poolsStatus = root.optInt("poolsStatus", 0),
        poolsError = root.optString("poolsError", ""),
        wallet = wallet,
        walletStatus = root.optInt("walletStatus", 0),
        walletError = root.optString("walletError", ""),
        records = recordsPage.items,
        nextBefore = recordsPage.nextBefore,
        recordsStatus = root.optInt("recordsStatus", 0),
        recordsError = root.optString("recordsError", ""),
        broadcast = broadcast,
    )
}.getOrDefault(LotteryBundle())
