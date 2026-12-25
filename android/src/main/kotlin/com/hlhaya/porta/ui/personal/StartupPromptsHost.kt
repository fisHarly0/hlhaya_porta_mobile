package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.overlay.OverlayPrefs
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import java.time.LocalDate
import java.util.UUID
import org.json.JSONObject

fun filterPopupAnnouncements(items: List<AnnouncementItem>): List<AnnouncementItem> =
    items.filter { it.isUnread && it.notifyMode == "popup" }

fun filterEligibleCheckInCards(items: List<CardPeriodItem>): List<CardPeriodItem> =
    items.filter { it.plan.kind == "checkin" && it.canCheckIn }

/**
 * Login-gated startup prompt host:
 * 1. Important popup announcements (notify_mode == "popup", unread) — signed-in users ONLY.
 * 2. Daily check-in tear-calendar modal — ONLY when the signed-in user holds at least one active
 *    check-in card with server-confirmed can_check_in == true, at most once per server day.
 */
@Composable
fun StartupPromptsHost(
    snapshot: PortaSnapshot,
    controller: PortaController,
    blocked: Boolean,
    onOpenSubscriptions: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val signedIn = snapshot.account.signedIn
    val accountKey = "${snapshot.account.email}_${snapshot.account.username}"

    var checkedAccountKey by remember { mutableStateOf("") }
    var popupAnnouncements by remember { mutableStateOf<List<AnnouncementItem>>(emptyList()) }
    var pendingCheckInCards by remember { mutableStateOf<List<CardPeriodItem>>(emptyList()) }
    var pendingServerToday by remember { mutableStateOf("") }
    var pendingCheckInDayKey by remember { mutableStateOf("") }
    var checkingInId by remember { mutableStateOf<Long?>(null) }
    var claimedClaims by remember { mutableStateOf<Map<Long, CardClaimItem>>(emptyMap()) }
    var pendingOpIds by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var checkInError by remember { mutableStateOf("") }

    LaunchedEffect(signedIn, accountKey, blocked) {
        if (!signedIn) {
            checkedAccountKey = ""
            popupAnnouncements = emptyList()
            pendingCheckInCards = emptyList()
            pendingServerToday = ""
            pendingCheckInDayKey = ""
            claimedClaims = emptyMap()
            pendingOpIds = emptyMap()
            checkInError = ""
            return@LaunchedEffect
        }
        if (blocked || checkedAccountKey == accountKey) return@LaunchedEffect
        checkedAccountKey = accountKey

        controller.commerce().loadMessagesBundle { res ->
            if (res.ok) {
                val parsed = parseMessagesBundle(res.json)
                popupAnnouncements = filterPopupAnnouncements(parsed.announcements)
            }
        }
        controller.commerce().loadSubscriptionsAndCards { res ->
            if (res.ok) {
                val bundle = parseSubscriptionsBundle(res.json)
                if (bundle.activeCardsStatus != 200) {
                    checkedAccountKey = ""
                    return@loadSubscriptionsAndCards
                }
                val active = bundle.activeCards
                val modalCards = resolveCheckInModalCards(active?.items.orEmpty())
                val serverToday = active?.today.orEmpty().ifBlank {
                    active?.serverTime.orEmpty().take(10).ifBlank { LocalDate.now().toString() }
                }
                val dayKey = "${accountKey}_$serverToday"
                if (modalCards.isNotEmpty() && OverlayPrefs.lastCheckInPromptDay(context) != dayKey) {
                    pendingCheckInCards = modalCards
                    pendingServerToday = serverToday
                    pendingCheckInDayKey = dayKey
                    claimedClaims = emptyMap()
                    pendingOpIds = emptyMap()
                    checkInError = ""
                }
            } else {
                checkedAccountKey = ""
            }
        }
    }

    if (!signedIn || blocked) return

    val currentAnn = popupAnnouncements.firstOrNull()
    if (currentAnn != null) {
        ImportantAnnouncementDialog(
            item = currentAnn,
            onDismiss = {
                popupAnnouncements = popupAnnouncements.drop(1)
                controller.commerce().markAnnouncementRead(currentAnn.id) {}
            },
        )
        return
    }

    if (pendingCheckInCards.isNotEmpty()) {
        DailyCheckInDialog(
            cards = pendingCheckInCards,
            todayStr = pendingServerToday.ifBlank { LocalDate.now().toString() },
            checkingInId = checkingInId,
            claimedClaims = claimedClaims,
            errorMessage = checkInError,
            onClearError = { checkInError = "" },
            onCheckIn = { card, onClaimed ->
                if (checkingInId != null || isCheckInCardClaimed(card, claimedClaims.keys)) return@DailyCheckInDialog
                checkingInId = card.contractId
                checkInError = ""
                val opId = pendingOpIds[card.contractId] ?: UUID.randomUUID().toString()
                pendingOpIds = pendingOpIds + (card.contractId to opId)
                controller.commerce().checkInCard(opId, card.contractId) { res ->
                    checkingInId = null
                    if (res.ok) {
                        pendingOpIds = pendingOpIds - card.contractId
                        val parsed = runCatching { parseCardClaim(JSONObject(res.json)) }.getOrNull()
                        val claim = parsed ?: CardClaimItem(
                            id = 1L,
                            contractId = card.contractId,
                            periodId = card.periodId,
                            day = pendingServerToday,
                            amountMinor = card.plan.dailyCreditMinor,
                            payoutTarget = card.plan.payoutTarget,
                        )
                        PortaHaptics.confirm(view)
                        val nextClaims = claimedClaims + (card.contractId to claim)
                        claimedClaims = nextClaims
                        controller.onAccountBalanceUpdated()
                        if (pendingCheckInCards.all { isCheckInCardClaimed(it, nextClaims.keys) } && pendingCheckInDayKey.isNotBlank()) {
                            OverlayPrefs.markCheckInPromptSeen(context, pendingCheckInDayKey)
                        }
                        onClaimed(claim)
                    } else if (res.unknown) {
                        checkInError = "网络波动导致签到结果未确认，已保留同一请求编号，再点一次即可安全核对。"
                    } else {
                        pendingOpIds = pendingOpIds - card.contractId
                        checkInError = if (res.status == 403) {
                            "今天无法签到（已领取、次数用完或不可叠加），请以卡包状态为准。"
                        } else {
                            res.error.ifBlank { "签到失败，请稍后重试。" }
                        }
                    }
                }
            },
            onDismiss = {
                if (checkingInId != null) return@DailyCheckInDialog
                if (pendingCheckInDayKey.isNotBlank()) OverlayPrefs.markCheckInPromptSeen(context, pendingCheckInDayKey)
                pendingCheckInCards = emptyList()
            },
            onOpenSubscriptions = {
                if (checkingInId != null) return@DailyCheckInDialog
                if (pendingCheckInDayKey.isNotBlank()) OverlayPrefs.markCheckInPromptSeen(context, pendingCheckInDayKey)
                pendingCheckInCards = emptyList()
                onOpenSubscriptions()
            },
        )
    }
}

@Composable
private fun ImportantAnnouncementDialog(
    item: AnnouncementItem,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    StudioDialog(onDismiss = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(colors.panelHi).padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text("重要公告", color = colors.copperText, style = PortaType.micro, fontWeight = FontWeight.Medium)
            }
            if (item.createdAt.isNotBlank()) {
                Text(formatMessageTime(item.createdAt), color = colors.subText, style = PortaType.micro.tnum())
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(item.title, color = colors.text, style = PortaType.title)
        if (item.startsAt.isNotBlank() || item.endsAt.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            val range = listOfNotNull(
                item.startsAt.takeIf { it.isNotBlank() }?.let(::formatMessageTime),
                item.endsAt.takeIf { it.isNotBlank() }?.let(::formatMessageTime),
            ).joinToString(" 至 ")
            Text("有效时间：$range", color = colors.subText, style = PortaType.micro.tnum())
        }
        Spacer(Modifier.height(10.dp))
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
            Text(item.content.ifBlank { "请查看站点公告详情。" }, color = colors.text, style = PortaType.body)
        }
        Spacer(Modifier.height(16.dp))
        StudioPillButton("我知道了", primary = true, modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
    }
}
