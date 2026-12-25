package com.hlhaya.porta.ui.personal

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject

data class AnnouncementItem(
    val id: Long,
    val title: String,
    val content: String,
    val notifyMode: String,
    val startsAt: String,
    val endsAt: String,
    val readAt: String?,
    val createdAt: String,
) {
    val isUnread: Boolean get() = readAt.isNullOrBlank()
}

data class InboxGiftInfo(
    val name: String,
    val kind: String,
    val days: Int,
    val dailyCreditMinor: Long,
    val cycleCreditMinor: Long,
    val claimHours: Int,
    val giftKind: String = "", // subscription_card | purchase_eligibility | call_credit
    val durationSeconds: Long = 0L,
    val creditValidDays: Int = 0,
    val productTitles: List<String> = emptyList(),
    val eligibilityCount: Int = 0,
    val validDays: Int = 0,
    val activation: String = "",
)

data class InboxMessageItem(
    val id: Long,
    val kind: String,
    val name: String,
    val body: String,
    val occurredAt: String,
    val deadline: String,
    val readAt: String?,
    val giftCount: Int,
    val giftState: String,
    val cardPending: Boolean,
    val gift: InboxGiftInfo?,
    val giftBenefitId: Long = 0L,
    val cardId: Long = 0L,
) {
    val isUnread: Boolean get() = readAt.isNullOrBlank()
    val hasGiftOrCard: Boolean get() = gift != null || giftBenefitId > 0L || cardId > 0L || giftCount > 0
}

data class InboxPageState(
    val messages: List<InboxMessageItem> = emptyList(),
    val unread: Int = 0,
    val throughId: Long = 0L,
    val nextBefore: Long = 0L,
)

data class MessagesBundle(
    val inbox: InboxPageState = InboxPageState(),
    val inboxStatus: Int = 0,
    val inboxError: String = "",
    val announcements: List<AnnouncementItem> = emptyList(),
    val announcementsStatus: Int = 0,
    val announcementsError: String = "",
) {
    val unreadAnnouncements: Int get() = announcements.count { it.isUnread }
    val totalUnread: Int get() = inbox.unread + unreadAnnouncements
}

fun formatInboxKindLabel(kind: String): String = when (kind.trim()) {
    "root_message" -> "站长私信"
    "card_received" -> "权益卡到账"
    "entitlements_received" -> "直发权益"
    "card_expiring" -> "权益即将到期"
    "upgrade_expiring" -> "会员升级到期"
    "card_revoked" -> "权益变更"
    "identity_ended" -> "身份变更"
    else -> "系统通知"
}

fun formatGiftStateLabel(state: String): String = when (state.trim()) {
    "active" -> "已生效"
    "pending" -> "待领取"
    "expired" -> "已过期"
    "revoked" -> "已撤回"
    else -> ""
}

fun isEligibilityInboxGift(gift: InboxGiftInfo?): Boolean =
    gift != null && (gift.giftKind == "purchase_eligibility" || gift.kind == "purchase_eligibility")

fun isCreditInboxGift(gift: InboxGiftInfo?): Boolean =
    gift != null && (gift.giftKind == "call_credit" || gift.kind == "reward_credit")

fun formatInboxGiftAttachmentLabel(gift: InboxGiftInfo?): String = when {
    isEligibilityInboxGift(gift) -> "随信附赠购买资格券"
    isCreditInboxGift(gift) -> "随信附赠调用额度"
    else -> "随信附赠礼品"
}

fun formatInboxGiftValidity(gift: InboxGiftInfo): String =
    if (isEligibilityInboxGift(gift)) {
        if (gift.validDays > 0) "${gift.validDays} 天有效" else "永久有效"
    } else {
        when {
            gift.durationSeconds > 0L -> "${gift.durationSeconds} 秒"
            gift.days > 0 -> "${gift.days} 天"
            gift.kind == "reward_credit" && gift.creditValidDays > 0 -> "${gift.creditValidDays} 天"
            else -> "永久有效"
        }
    }

fun formatInboxGiftFacts(gift: InboxGiftInfo): List<Pair<String, String>> = buildList {
    if (isEligibilityInboxGift(gift)) {
        if (gift.productTitles.isNotEmpty()) {
            add("已解锁商品" to gift.productTitles.joinToString("、"))
        }
        add("有效期" to formatInboxGiftValidity(gift))
        add("购买资格" to if (gift.eligibilityCount > 0) "可购 ${gift.eligibilityCount} 次" else "有效期内不限次")
    } else {
        add("有效期" to formatInboxGiftValidity(gift))
        if (gift.dailyCreditMinor > 0L) {
            add("每日签到额度" to formatFen(gift.dailyCreditMinor))
        }
        if (gift.cycleCreditMinor > 0L) {
            add((if (isCreditInboxGift(gift)) "调用额度" else "周期额度") to formatFen(gift.cycleCreditMinor))
        }
        if (!isCreditInboxGift(gift) && gift.creditValidDays > 0 && (gift.dailyCreditMinor > 0L || gift.cycleCreditMinor > 0L)) {
            add("到账额度有效期" to "${gift.creditValidDays} 天")
        }
    }
}

private val FMT_SAME_YEAR = DateTimeFormatter.ofPattern("MM-dd HH:mm")
private val FMT_OTHER_YEAR = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

fun formatMessageTime(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return runCatching {
        val instant = runCatching { Instant.parse(trimmed) }
            .getOrElse { OffsetDateTime.parse(trimmed).toInstant() }
        val local = instant.atZone(ZoneId.systemDefault())
        val sameYear = local.year == LocalDate.now().year
        local.format(if (sameYear) FMT_SAME_YEAR else FMT_OTHER_YEAR)
    }.getOrDefault(trimmed.take(16).replace('T', ' '))
}

private fun optNullableStr(obj: JSONObject, key: String): String? {
    if (!obj.has(key) || obj.isNull(key)) return null
    val s = obj.optString(key, "").trim()
    return s.ifEmpty { null }
}

fun parseAnnouncements(arr: JSONArray?): List<AnnouncementItem> {
    if (arr == null) return emptyList()
    val out = ArrayList<AnnouncementItem>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.optLong("id", 0L)
        if (id <= 0L) continue
        out.add(
            AnnouncementItem(
                id = id,
                title = o.optString("title", "").trim().ifEmpty { "系统公告" },
                content = o.optString("content", "").trim(),
                notifyMode = o.optString("notify_mode", "").trim(),
                startsAt = optNullableStr(o, "starts_at").orEmpty(),
                endsAt = optNullableStr(o, "ends_at").orEmpty(),
                readAt = optNullableStr(o, "read_at"),
                createdAt = optNullableStr(o, "created_at").orEmpty(),
            )
        )
    }
    return out
}

fun parseInboxPage(obj: JSONObject?): InboxPageState {
    if (obj == null) return InboxPageState()
    val arr = obj.optJSONArray("messages") ?: JSONArray()
    val items = ArrayList<InboxMessageItem>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.optLong("id", 0L)
        if (id <= 0L) continue
        val giftObj = o.optJSONObject("gift")
        val gift = giftObj?.let { g ->
            val titlesArr = g.optJSONArray("product_titles")
            val titles = if (titlesArr == null) emptyList() else List(titlesArr.length()) { titlesArr.optString(it, "").trim() }.filter { it.isNotEmpty() }
            val durationSec = when {
                g.has("duration_seconds") && !g.isNull("duration_seconds") -> g.optLong("duration_seconds", 0L)
                g.has("reward_valid_seconds") && !g.isNull("reward_valid_seconds") -> g.optLong("reward_valid_seconds", 0L)
                else -> 0L
            }
            InboxGiftInfo(
                name = g.optString("name", "").trim().ifEmpty { "赠礼权益" },
                kind = g.optString("kind", "").trim(),
                days = g.optInt("days", 0),
                dailyCreditMinor = g.optLong("daily_credit_minor", 0L),
                cycleCreditMinor = g.optLong("cycle_credit_minor", 0L),
                claimHours = g.optInt("claim_hours", 0),
                giftKind = g.optString("gift_kind", "").trim(),
                durationSeconds = durationSec,
                creditValidDays = g.optInt("credit_valid_days", 0),
                productTitles = titles,
                eligibilityCount = g.optInt("eligibility_count", 0),
                validDays = g.optInt("valid_days", 0),
                activation = g.optString("activation", "").trim(),
            )
        }
        items.add(
            InboxMessageItem(
                id = id,
                kind = o.optString("kind", "").trim(),
                name = o.optString("name", "").trim().ifEmpty { formatInboxKindLabel(o.optString("kind", "")) },
                body = optNullableStr(o, "body").orEmpty(),
                occurredAt = optNullableStr(o, "occurred_at").orEmpty(),
                deadline = optNullableStr(o, "deadline").orEmpty(),
                readAt = optNullableStr(o, "read_at"),
                giftCount = o.optInt("gift_count", 0),
                giftState = optNullableStr(o, "gift_state").orEmpty(),
                cardPending = o.optBoolean("card_pending", false),
                gift = gift,
                giftBenefitId = o.optLong("gift_benefit_id", 0L),
                cardId = o.optLong("card_id", 0L),
            )
        )
    }
    return InboxPageState(
        messages = items,
        unread = obj.optInt("unread", 0).coerceAtLeast(0),
        throughId = obj.optLong("through_id", 0L).coerceAtLeast(0L),
        nextBefore = obj.optLong("next_before", 0L).coerceAtLeast(0L),
    )
}

fun parseMessagesBundle(raw: String): MessagesBundle {
    val root = runCatching { JSONObject(raw) }.getOrNull() ?: return MessagesBundle()
    return MessagesBundle(
        inbox = parseInboxPage(root.optJSONObject("inbox")),
        inboxStatus = root.optInt("inboxStatus", 0),
        inboxError = root.optString("inboxError", ""),
        announcements = parseAnnouncements(root.optJSONArray("announcements")),
        announcementsStatus = root.optInt("announcementsStatus", 0),
        announcementsError = root.optString("announcementsError", ""),
    )
}
