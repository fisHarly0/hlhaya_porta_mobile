package com.hlhaya.porta.ui.personal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.PortaEmptyState
import com.hlhaya.porta.ui.components.PortaListSkeleton
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.PortaSubPageTopBar
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import java.time.Instant
import java.util.UUID

@Composable
internal fun MessagesCenterView(
    controller: PortaController,
    bundle: MessagesBundle,
    loading: Boolean,
    onBundleChange: (MessagesBundle) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onGoToSubscriptions: () -> Unit = {},
    onGoToShop: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    BackHandler(onBack = onBack)

    var tab by remember { mutableIntStateOf(if (bundle.inbox.unread > 0 || bundle.unreadAnnouncements == 0) 0 else 1) }
    var inboxFilter by remember { mutableIntStateOf(0) } // 0=全部, 1=未读, 2=含权益
    var loadingMore by remember { mutableStateOf(false) }
    var markingAll by remember { mutableStateOf(false) }
    var activatingBenefitId by remember { mutableStateOf<Long?>(null) }
    var selectedInbox by remember { mutableStateOf<InboxMessageItem?>(null) }
    var selectedAnn by remember { mutableStateOf<AnnouncementItem?>(null) }

    val inboxUnread = bundle.inbox.unread
    val annUnread = bundle.unreadAnnouncements
    val canMarkAll = if (tab == 0) inboxUnread > 0 && bundle.inbox.throughId > 0L else annUnread > 0
    val latestBundle by rememberUpdatedState(bundle)
    val latestOnBundleChange by rememberUpdatedState(onBundleChange)

    fun markSingleInboxRead(item: InboxMessageItem) {
        val current = latestBundle.inbox.messages.firstOrNull { it.id == item.id } ?: item
        if (!current.isUnread) return
        val nowIso = Instant.now().toString()
        val updated = latestBundle.inbox.messages.map {
            if (it.id == item.id) it.copy(readAt = nowIso) else it
        }
        val nextUnread = (latestBundle.inbox.unread - 1).coerceAtLeast(0)
        latestOnBundleChange(latestBundle.copy(inbox = latestBundle.inbox.copy(messages = updated, unread = nextUnread)))
        if (selectedInbox?.id == item.id) selectedInbox = selectedInbox?.copy(readAt = nowIso)
        controller.commerce().markInboxRead(item.id) { res ->
            if (!res.ok && res.error.isNotBlank()) controller.toast(res.error)
        }
    }

    fun activateInboxGift(item: InboxMessageItem) {
        val benefitId = item.giftBenefitId
        if (benefitId <= 0L || item.giftState != "pending" || activatingBenefitId != null) return
        activatingBenefitId = benefitId
        controller.commerce().activateBenefitIssue(benefitId, UUID.randomUUID().toString()) { res ->
            activatingBenefitId = null
            if (res.ok) {
                val curBundle = latestBundle
                val nowIso = Instant.now().toString()
                val wasUnread = curBundle.inbox.messages.firstOrNull { it.id == item.id }?.isUnread == true
                val updated = curBundle.inbox.messages.map { m ->
                    if (m.id == item.id) m.copy(giftState = "active", readAt = m.readAt ?: nowIso)
                    else if (m.giftBenefitId == benefitId) m.copy(giftState = "active")
                    else m
                }
                val nextUnread = if (wasUnread) (curBundle.inbox.unread - 1).coerceAtLeast(0) else curBundle.inbox.unread
                latestOnBundleChange(curBundle.copy(inbox = curBundle.inbox.copy(messages = updated, unread = nextUnread)))
                if (selectedInbox?.id == item.id) {
                    selectedInbox = selectedInbox?.copy(giftState = "active", readAt = selectedInbox?.readAt ?: nowIso)
                }
                if (wasUnread) controller.commerce().markInboxRead(item.id) { }
                controller.toast("随信赠礼已激活生效")
            } else {
                controller.toast(res.error.ifBlank { "激活赠礼失败，请稍后重试。" })
                onRefresh()
            }
        }
    }

    fun markSingleAnnRead(item: AnnouncementItem) {
        if (!item.isUnread) return
        val nowIso = Instant.now().toString()
        val updated = bundle.announcements.map {
            if (it.id == item.id) it.copy(readAt = nowIso) else it
        }
        onBundleChange(bundle.copy(announcements = updated))
        controller.commerce().markAnnouncementRead(item.id) { res ->
            if (!res.ok && res.error.isNotBlank()) controller.toast(res.error)
        }
    }

    fun markAllCurrentRead() {
        if (markingAll) return
        markingAll = true
        if (tab == 0) {
            val through = bundle.inbox.throughId
            if (through <= 0L) { markingAll = false; return }
            controller.commerce().markAllInboxRead(through) { res ->
                markingAll = false
                if (res.ok) {
                    val nowIso = Instant.now().toString()
                    val updated = bundle.inbox.messages.map {
                        if (it.id <= through && it.isUnread) it.copy(readAt = nowIso) else it
                    }
                    onBundleChange(bundle.copy(inbox = bundle.inbox.copy(messages = updated, unread = 0)))
                    controller.toast("私信已全部标为已读")
                } else if (res.error.isNotBlank()) {
                    controller.toast(res.error)
                }
            }
        } else {
            val unreadItems = bundle.announcements.filter { it.isUnread }
            if (unreadItems.isEmpty()) { markingAll = false; return }
            val nowIso = Instant.now().toString()
            val updatedIds = unreadItems.map { it.id }.toSet()
            onBundleChange(bundle.copy(announcements = bundle.announcements.map {
                if (it.id in updatedIds) it.copy(readAt = nowIso) else it
            }))
            var remaining = unreadItems.size
            unreadItems.forEach { ann ->
                controller.commerce().markAnnouncementRead(ann.id) { _ ->
                    remaining--
                    if (remaining <= 0) markingAll = false
                }
            }
            controller.toast("公告已全部标为已读")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .navigationBarsPadding(),
    ) {
        PortaSubPageTopBar(
            title = "消息中心",
            onBack = onBack,
            trailing = {
                if (canMarkAll) {
                    StudioTextButton(if (markingAll) "处理中" else "全部已读", enabled = !markingAll) { markAllCurrentRead() }
                }
                StudioIconButton(Icons.Rounded.Refresh, "刷新消息", onRefresh)
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PortaSpacing.space4)
                .padding(bottom = PortaSpacing.space3),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PortaSlidingSegment(
                options = listOf(
                    0 to (if (inboxUnread > 0) "私信 ($inboxUnread)" else "私信"),
                    1 to (if (annUnread > 0) "公告 ($annUnread)" else "公告"),
                ),
                selected = tab,
                compact = true,
                onSelect = { tab = it },
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PortaSpacing.space4)
                .padding(bottom = PortaSpacing.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (tab == 0) {
                    if (loading && bundle.inboxStatus == 0) {
                        PortaListSkeleton(rows = 3)
                    } else if (bundle.inboxStatus != 200 && bundle.inboxError.isNotBlank()) {
                        PortaEmptyState(title = "私信读取未完成", description = bundle.inboxError, actionLabel = "重试", onAction = onRefresh)
                    } else if (bundle.inbox.messages.isEmpty()) {
                        PortaEmptyState(title = "暂无私信消息", description = "站长发送的系统通知或福利将在此显示")
                    } else {
                        val allMsgs = bundle.inbox.messages
                        val unreadLoaded = allMsgs.count { it.isUnread }
                        val giftLoaded = allMsgs.count { it.hasGiftOrCard }
                        PortaSlidingSegment(
                            options = listOf(
                                0 to "全部 (${allMsgs.size})",
                                1 to "未读 ($unreadLoaded)",
                                2 to "含权益 ($giftLoaded)",
                            ),
                            selected = inboxFilter,
                            compact = true,
                            onSelect = { inboxFilter = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val visibleMsgs = when (inboxFilter) {
                            1 -> allMsgs.filter { it.isUnread }
                            2 -> allMsgs.filter { it.hasGiftOrCard }
                            else -> allMsgs
                        }
                        if (visibleMsgs.isEmpty()) {
                            PortaEmptyState(
                                title = "当前筛选下暂无私信",
                                description = "可切回全部查看历史通知",
                                actionLabel = "查看全部",
                                onAction = { inboxFilter = 0 },
                            )
                        } else {
                            visibleMsgs.forEach { msg ->
                                InboxMessageCard(msg) {
                                    selectedInbox = msg
                                    markSingleInboxRead(msg)
                                }
                            }
                        }
                        if (bundle.inbox.nextBefore > 0L) {
                            Spacer(Modifier.height(4.dp))
                            StudioPillButton(
                                text = if (loadingMore) "加载中…" else "加载更早私信",
                                primary = false,
                                enabled = !loadingMore,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                loadingMore = true
                                controller.commerce().loadMoreInbox(bundle.inbox.nextBefore) { res ->
                                    loadingMore = false
                                    if (res.ok) {
                                        val next = parseInboxPage(runCatching { org.json.JSONObject(res.json) }.getOrNull())
                                        val seen = bundle.inbox.messages.map { it.id }.toSet()
                                        val merged = bundle.inbox.messages + next.messages.filter { it.id !in seen }
                                        onBundleChange(
                                            bundle.copy(
                                                inbox = bundle.inbox.copy(
                                                    messages = merged,
                                                    nextBefore = next.nextBefore,
                                                    unread = next.unread.coerceAtLeast(bundle.inbox.unread),
                                                )
                                            )
                                        )
                                    } else if (res.error.isNotBlank()) {
                                        controller.toast(res.error)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (loading && bundle.announcementsStatus == 0) {
                        PortaListSkeleton(rows = 3)
                    } else if (bundle.announcementsStatus != 200 && bundle.announcementsError.isNotBlank()) {
                        PortaEmptyState(title = "公告读取未完成", description = bundle.announcementsError, actionLabel = "重试", onAction = onRefresh)
                    } else if (bundle.announcements.isEmpty()) {
                        PortaEmptyState(title = "暂无站点公告", description = "站点维护与活动公告将在此显示")
                    } else {
                        bundle.announcements.forEach { ann ->
                            AnnouncementCard(ann) {
                                selectedAnn = ann
                                markSingleAnnRead(ann)
                            }
                        }
                    }
                }
            }
        }
    }

    selectedInbox?.let { msg ->
        StudioDialog(onDismiss = { selectedInbox = null }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MessageTagBadge(formatInboxKindLabel(msg.kind), colors.accent, colors.accentSoft)
                if (msg.occurredAt.isNotBlank()) {
                    Text(formatMessageTime(msg.occurredAt), color = colors.subText, style = PortaType.micro.tnum())
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(msg.name, color = colors.text, style = PortaType.title)
            msg.gift?.let { g ->
                val stateLabel = formatGiftStateLabel(msg.giftState)
                val facts = formatInboxGiftFacts(g)
                val isPendingGift = msg.giftState == "pending"
                val isDoneGift = msg.giftState == "active" || msg.giftState == "claimed"
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.m)
                        .background(colors.bg)
                        .border(
                            width = 1.dp,
                            color = if (isPendingGift) colors.warning else colors.outlineStrong,
                            shape = shapes.m,
                        ),
                ) {
                    if (!colors.isTerminal) {
                        Box(Modifier.size(12.dp).offset(x = (-6).dp).align(Alignment.CenterStart).clip(CircleShape).background(colors.surface))
                        Box(Modifier.size(12.dp).offset(x = 6.dp).align(Alignment.CenterEnd).clip(CircleShape).background(colors.surface))
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(formatInboxGiftAttachmentLabel(g), color = colors.subText, style = PortaType.micro)
                                Text(g.name, color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
                            }
                            if (isDoneGift) {
                                MessageTagBadge("已生效", colors.primary, colors.primaryContainer)
                            } else if (stateLabel.isNotBlank()) {
                                MessageTagBadge(stateLabel, colors.copperText, colors.panelHi)
                            }
                        }
                        facts.forEach { (k, v) ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(k, color = colors.subText, style = PortaType.micro)
                                Text(v, color = colors.text, style = PortaType.caption.tnum(), fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
            if (msg.deadline.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text("截止时间：${formatMessageTime(msg.deadline)}", color = colors.subText, style = PortaType.micro.tnum())
            }
            Spacer(Modifier.height(10.dp))
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                Text(msg.body.ifBlank { "无附加正文内容。" }, color = colors.text, style = PortaType.body)
            }
            Spacer(Modifier.height(16.dp))
            val canDirectActivate = msg.giftBenefitId > 0L && msg.giftState == "pending"
            val activeDest: Pair<String, () -> Unit>? = when {
                msg.giftState == "active" && isEligibilityInboxGift(msg.gift) -> "前往商店选购" to onGoToShop
                msg.giftState == "active" && isCreditInboxGift(msg.gift) -> "查看调用额度" to onGoToSubscriptions
                msg.giftState == "active" || msg.cardPending || msg.kind != "root_message" -> "前往卡包查看" to onGoToSubscriptions
                else -> null
            }
            if (canDirectActivate) {
                val busyAct = activatingBenefitId == msg.giftBenefitId
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioPillButton("稍后", primary = false, modifier = Modifier.weight(1f)) { selectedInbox = null }
                    StudioPillButton(
                        text = if (busyAct) "激活中…" else "激活赠礼",
                        primary = true,
                        enabled = activatingBenefitId == null,
                        modifier = Modifier.weight(1.4f),
                    ) { activateInboxGift(msg) }
                }
            } else if (activeDest != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioPillButton("关闭", primary = false, modifier = Modifier.weight(1f)) { selectedInbox = null }
                    StudioPillButton(activeDest.first, primary = true, modifier = Modifier.weight(1.4f)) {
                        selectedInbox = null
                        activeDest.second()
                    }
                }
            } else {
                StudioPillButton("知道了", primary = true, modifier = Modifier.fillMaxWidth()) { selectedInbox = null }
            }
        }
    }

    selectedAnn?.let { ann ->
        StudioDialog(onDismiss = { selectedAnn = null }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ann.notifyMode == "popup") {
                    MessageTagBadge("重要公告", colors.copperText, colors.panelHi)
                } else {
                    MessageTagBadge("站点公告", colors.accent, colors.accentSoft)
                }
                if (ann.createdAt.isNotBlank()) {
                    Text(formatMessageTime(ann.createdAt), color = colors.subText, style = PortaType.micro.tnum())
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(ann.title, color = colors.text, style = PortaType.title)
            if (ann.startsAt.isNotBlank() || ann.endsAt.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                val range = listOfNotNull(
                    ann.startsAt.takeIf { it.isNotBlank() }?.let(::formatMessageTime),
                    ann.endsAt.takeIf { it.isNotBlank() }?.let(::formatMessageTime),
                ).joinToString(" 至 ")
                Text("有效时间：$range", color = colors.subText, style = PortaType.micro.tnum())
            }
            Spacer(Modifier.height(10.dp))
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                Text(ann.content.ifBlank { "暂无正文内容。" }, color = colors.text, style = PortaType.body)
            }
            Spacer(Modifier.height(16.dp))
            StudioPillButton("知道了", primary = true, modifier = Modifier.fillMaxWidth()) { selectedAnn = null }
        }
    }
}

@Composable
private fun InboxMessageCard(msg: InboxMessageItem, onClick: () -> Unit) {
    val colors = LocalPortaColors.current
    val giftLabel = msg.gift?.let { g ->
        val st = formatGiftStateLabel(msg.giftState)
        val validity = formatInboxGiftValidity(g)
        buildString {
            append(g.name).append(" · ").append(validity)
            if (st.isNotBlank()) append(" · ").append(st)
        }
    } ?: formatGiftStateLabel(msg.giftState)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.panel)
            .border(1.dp, if (msg.isUnread) colors.accent.copy(alpha = 0.45f) else colors.hairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            if (msg.isUnread) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(colors.accent))
                Spacer(Modifier.width(6.dp))
            }
            MessageTagBadge(formatInboxKindLabel(msg.kind), colors.accent, colors.accentSoft)
            Spacer(Modifier.weight(1f))
            if (msg.occurredAt.isNotBlank()) {
                Text(formatMessageTime(msg.occurredAt), color = colors.subText, style = PortaType.micro.tnum())
            }
        }
        Text(
            msg.name,
            color = colors.text,
            style = PortaType.label,
            fontWeight = if (msg.isUnread) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (msg.body.isNotBlank()) {
            Text(msg.body, color = colors.subText, style = PortaType.caption, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (giftLabel.isNotBlank()) {
            val isPendingGift = msg.giftState == "pending"
            val tint = if (isPendingGift) colors.warning else colors.primary
            val bg = if (isPendingGift) colors.warningContainer else colors.primaryContainer
            MessageTagBadge(giftLabel, tint, bg)
        }
    }
}
