package com.hlhaya.porta.ui.personal

import java.math.BigDecimal
import java.util.Locale

private val LOTTERY_POOL_NAME_MAP = mapOf(
    "basic" to "基础福利池",
    "standard" to "进阶福利池",
    "premium" to "高阶福利池",
)

private val LOTTERY_POOL_PRICE_LABEL_MAP = mapOf(
    "basic" to "基础福利池（¥0.01）",
    "standard" to "进阶福利池（¥0.10）",
    "premium" to "高阶福利池（¥1.00）",
)

private val LOTTERY_POOL_TICKET_KIND_MAP = mapOf(
    "basic" to "基础池免费券",
    "standard" to "进阶池免费券",
    "premium" to "高阶池免费券",
)

fun isEligibilityBundlePrize(prize: LotteryPrize): Boolean =
    prize.kind == "bundle" && prize.items.any { it.kind == "purchase_eligibility" }

fun isEligibilityPendingPrize(prize: LotteryPrize): Boolean {
    val item = prize.items.firstOrNull { it.kind == "purchase_eligibility" }
    val act = item?.activation?.takeIf { it.isNotBlank() } ?: prize.terms.activation
    return act == "pending"
}

fun formatPrizeTicketScope(prize: LotteryPrize): String {
    if (prize.ticketPoolIds.isEmpty()) return "全奖池通用免费券"
    return "仅限 " + prize.ticketPoolIds.joinToString("、") { LOTTERY_POOL_NAME_MAP[it] ?: it }
}

fun formatLotteryPoolDisplayName(poolId: String, pools: List<LotteryPool> = emptyList()): String =
    pools.firstOrNull { it.id == poolId }?.name?.takeIf { it.isNotBlank() } ?: LOTTERY_POOL_NAME_MAP[poolId] ?: poolId

fun formatPrizeBundleNote(prize: LotteryPrize): String {
    if (!isEligibilityBundlePrize(prize)) return "组合权益礼包"
    val item = prize.items.firstOrNull { it.kind == "purchase_eligibility" }
    val validText = when {
        item?.durationSeconds != null && item.durationSeconds > 0L ->
            if (item.durationSeconds >= 86_400L) "${Math.round(item.durationSeconds / 86_400.0)} 天有效"
            else "${maxOf(1L, Math.round(item.durationSeconds / 3_600.0))} 小时有效"
        else -> "永久有效"
    }
    val actText = if (isEligibilityPendingPrize(prize)) "入卡包待激活" else "立即生效"
    val extra = if (prize.items.size > 1) "（共 ${prize.items.size} 项权益）" else ""
    return "解锁对应隐藏签到卡购买资格 · $validText · $actText$extra"
}

fun lotteryTicketKindLabel(poolIds: List<String>): String = when {
    poolIds.isEmpty() -> "通用免费券"
    poolIds.size == 1 && LOTTERY_POOL_TICKET_KIND_MAP.containsKey(poolIds[0]) -> LOTTERY_POOL_TICKET_KIND_MAP.getValue(poolIds[0])
    else -> "本池专用券"
}

fun lotteryTicketScopeLabel(poolIds: List<String>): String =
    if (poolIds.isEmpty()) "全奖池通用（含后续高阶池）"
    else "仅限 " + poolIds.joinToString("、") { LOTTERY_POOL_PRICE_LABEL_MAP[it] ?: it }

fun ticketPunchHoles(ticket: LotteryTicket): List<Boolean> {
    val total = maxOf(ticket.remaining, ticket.original ?: ticket.remaining)
    if (total !in 2..12) return emptyList()
    return List(total) { idx -> idx < ticket.remaining }
}

fun formatTicketTimeLeft(expiresAt: String?, nowMs: Long): String {
    val expMs = parseIsoMillis(expiresAt) ?: return "永久有效"
    val sec = ((expMs - nowMs) / 1000L).coerceAtLeast(0L)
    if (sec <= 0L) return "已过期"
    val d = sec / 86_400L
    val h = (sec % 86_400L) / 3_600L
    val m = (sec % 3_600L) / 60L
    return when {
        d > 0L -> "剩 ${d}天${h}时"
        h > 0L -> "剩 ${h}时${m}分"
        else -> "剩 ${maxOf(1L, m)}分"
    }
}

internal fun parseLotteryDecimal(raw: String?): BigDecimal =
    raw?.trim()?.removePrefix("¥")?.takeIf { it.isNotEmpty() }?.let { runCatching { BigDecimal(it) }.getOrNull() } ?: BigDecimal.ZERO

data class LotteryEstimatedPlan(
    val dedicated: Int,
    val general: Int,
    val paid: Int,
    val tempUsed: BigDecimal,
    val permUsed: BigDecimal,
    val orderLabel: String,
    val summary: String,
)

fun estimateLotteryPlan(
    pool: LotteryPool?,
    wallet: LotteryWallet?,
    drawCount: Int,
    useGeneral: Boolean,
    freeOnly: Boolean,
    nowMs: Long,
): LotteryEstimatedPlan? {
    if (pool == null || wallet == null) return null
    val need = drawCount.coerceAtLeast(1)
    var dedicatedPool = countAvailableTickets(wallet.tickets, pool.id, false, nowMs)
    var generalPool = if (useGeneral) countAvailableTickets(wallet.tickets, pool.id, true, nowMs) else 0
    val unit = BigDecimal.valueOf(pool.priceMinor).movePointLeft(2)
    val tempAvail = parseLotteryDecimal(wallet.tempBalanceCny).max(BigDecimal.ZERO)
    val permAvail = parseLotteryDecimal(wallet.balanceCny).max(BigDecimal.ZERO)
    val paidCap = if (freeOnly) 0 else remainingDailyPaidDraws(pool) ?: need

    val order = pool.paymentOrder.ifEmpty { listOf("pool_ticket", "general_ticket", "balance") }
    val orderLabel = order.mapNotNull { step ->
        when (step) {
            "pool_ticket" -> "本池专用券"
            "general_ticket" -> if (useGeneral) "通用免费券" else null
            "balance" -> if (freeOnly) null else "通用限时余额 → 永久主钱包"
            else -> null
        }
    }.joinToString(" → ").ifBlank { "本池专用券" }

    var left = need
    var dedicated = 0
    var general = 0
    for (step in order) {
        if (left <= 0) break
        when (step) {
            "pool_ticket" -> {
                val n = minOf(left, dedicatedPool)
                dedicated += n; dedicatedPool -= n; left -= n
            }
            "general_ticket" -> {
                val n = minOf(left, generalPool)
                general += n; generalPool -= n; left -= n
            }
            "balance" -> left -= minOf(left, paidCap)
        }
    }
    val couponTotal = dedicated + general
    val paid = (need - couponTotal).coerceAtLeast(0)
    val mixDisabled = !pool.allowMix && couponTotal > 0 && paid > 0
    val fee = unit.multiply(BigDecimal.valueOf(paid.toLong()))
    val tempUsed = if (freeOnly) BigDecimal.ZERO else fee.min(tempAvail)
    val permUsed = if (freeOnly) BigDecimal.ZERO else fee.subtract(tempUsed).max(BigDecimal.ZERO)
    val parts = buildList {
        if (dedicated > 0) add("本池券 $dedicated 张")
        if (general > 0) add("通用券 $general 张")
        if (paid > 0) {
            if (freeOnly) {
                add("免费券还差 $paid 张")
            } else {
                if (tempUsed > BigDecimal.ZERO) add("限时余额 ${formatLotteryMoney(tempUsed.toPlainString())}")
                if (permUsed > BigDecimal.ZERO) {
                    val shortTag = if (permUsed > permAvail) "（余额不足）" else ""
                    add("永久余额 ${formatLotteryMoney(permUsed.toPlainString())}$shortTag")
                }
            }
        }
    }
    val summary = when {
        mixDisabled -> "当前券不足 $need 张，且该奖池不支持券与余额混合支付"
        parts.isNotEmpty() -> "预计消耗：${parts.joinToString(" + ")}"
        else -> "暂无可用资产"
    }
    return LotteryEstimatedPlan(dedicated, general, paid, tempUsed, permUsed, orderLabel, summary)
}

/** Chunks N lottery cards into rows of `perRow` (5 per row × 2 rows for 10-draw). */
fun chunkLotteryRows(total: Int, perRow: Int = 5): List<List<Int>> =
    (0 until total.coerceAtLeast(1)).toList().chunked(perRow.coerceAtLeast(1))

/** Compact real-time cost subtitle shown directly on the 单抽 / 十连 buttons. */
fun formatLotteryButtonCost(
    pool: LotteryPool?,
    wallet: LotteryWallet?,
    drawCount: Int,
    useGeneral: Boolean,
    freeOnly: Boolean,
    nowMs: Long,
): String {
    if (pool == null) return "—"
    if (!pool.ready) return "暂未开放"
    if (drawCount == 10 && isTenDrawBlocked(pool, 10)) return "暂不可用"
    val plan = estimateLotteryPlan(pool, wallet, drawCount, useGeneral, freeOnly, nowMs)
        ?: return if (pool.priceMinor > 0L) formatFen(pool.priceMinor * drawCount) else "免费"
    val coupons = plan.dedicated + plan.general
    if (freeOnly && plan.paid > 0) return "免费券差 ${plan.paid} 张"
    if (!pool.allowMix && coupons in 1 until drawCount) return "不可混付"
    val parts = buildList {
        if (coupons > 0) add("$coupons 张券")
        val fee = plan.tempUsed.add(plan.permUsed)
        if (!freeOnly && fee > BigDecimal.ZERO) add(formatLotteryMoney(fee.toPlainString()))
    }
    return parts.joinToString(" + ").ifBlank { "免费" }
}

fun isLotteryDrawButtonEnabled(
    pool: LotteryPool?,
    wallet: LotteryWallet?,
    poolsStatus: Int,
    walletStatus: Int,
    drawCount: Int,
    useGeneral: Boolean,
    freeOnly: Boolean,
    nowMs: Long,
): Boolean {
    if (poolsStatus != 200 || walletStatus != 200 || pool == null || wallet == null || !pool.ready) return false
    if (drawCount == 10 && isTenDrawBlocked(pool, 10)) return false
    val plan = estimateLotteryPlan(pool, wallet, drawCount, useGeneral, freeOnly, nowMs) ?: return false
    val coupons = plan.dedicated + plan.general
    if (freeOnly && plan.paid > 0) return false
    if (!pool.allowMix && coupons in 1 until drawCount) return false
    return true
}

private fun formatCompactPercent(bp: Int): String {
    val pct = bp / 100.0
    val raw = String.format(Locale.US, "%.2f", pct).trimEnd('0').trimEnd('.')
    return "$raw%"
}

/** Extracts top 3 rarity probabilities for the minimalist bag face. */
fun summarizePoolTopOdds(pool: LotteryPool): List<Pair<String, String>> {
    if (pool.prizes.isEmpty()) return emptyList()
    val grouped = pool.prizes.groupBy { it.visualTier }.mapValues { (_, list) -> list.sumOf { it.weightBp } }
    val preferred = listOf("epic", "rare", "uncommon", "common")
    return preferred.mapNotNull { tier ->
        val bp = grouped[tier] ?: 0
        if (bp > 0) lotteryTierName(tier) to formatCompactPercent(bp) else null
    }.take(3)
}
