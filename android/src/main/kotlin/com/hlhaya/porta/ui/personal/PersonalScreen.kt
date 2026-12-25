package com.hlhaya.porta.ui.personal

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.PortaButtonVariant
import com.hlhaya.porta.ui.components.PortaSubPageTopBar
import com.hlhaya.porta.ui.components.PortaUnderlineTabs
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.plaza.AccountWalletCard
import com.hlhaya.porta.ui.plaza.ModelCatalog
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType

@Composable
fun PersonalScreen(
    snapshot: PortaSnapshot,
    controller: PortaController,
    onBack: () -> Unit,
    onOpenPlaza: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val motion = LocalPortaMotion.current

    val accountKey = "${snapshot.account.signedIn}_${snapshot.account.email}_${snapshot.account.username}"
    var centerTab by remember(accountKey) { mutableIntStateOf(if (snapshot.account.signedIn) 0 else 4) }
    var windowDays by remember(snapshot.space) { mutableIntStateOf(90) }
    var selectedDate by remember(snapshot.space) { mutableStateOf<String?>(null) }
    var showBudgetDialog by remember(snapshot.space) { mutableStateOf(false) }
    var showRedeemDialog by remember(accountKey) { mutableStateOf(false) }
    var redeemPrefill by remember(accountKey) { mutableStateOf("") }
    var cardRedeemPrefill by remember(accountKey) { mutableStateOf("") }
    var showMessages by remember(accountKey) { mutableStateOf(false) }
    var messagesBundle by remember(accountKey) { mutableStateOf(MessagesBundle()) }
    var messagesLoading by remember(accountKey) { mutableStateOf(false) }

    fun reloadMessages() {
        messagesLoading = true
        controller.commerce().loadMessagesBundle { res ->
            messagesLoading = false
            if (res.ok) messagesBundle = parseMessagesBundle(res.json)
        }
    }

    LaunchedEffect(accountKey, snapshot.account.signedIn) {
        if (snapshot.account.signedIn) {
            if (!snapshot.account.siteUsage.loaded) controller.loadSiteUsage(30)
            controller.syncBalanceOnResume()
            reloadMessages()
        }
    }

    if (showMessages && snapshot.account.signedIn) {
        MessagesCenterView(
            controller = controller,
            bundle = messagesBundle,
            loading = messagesLoading,
            onBundleChange = { messagesBundle = it },
            onRefresh = { reloadMessages() },
            onBack = { showMessages = false },
            onGoToSubscriptions = { showMessages = false; centerTab = 0 },
            onGoToShop = { showMessages = false; centerTab = 1 },
            modifier = modifier,
        )
        return
    }

    val signed = snapshot.isOfficial || snapshot.account.signedIn || snapshot.groups.isNotEmpty()
    val balLine = ModelCatalog.resolveBalanceHeadline(snapshot)

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag(PortaTags.PERSONAL)
            .background(colors.bg)
            .navigationBarsPadding(),
    ) {
        PortaSubPageTopBar(
            title = "个人中心",
            onBack = onBack,
            largeTitle = true,
            trailing = {
                if (snapshot.account.signedIn) {
                    val unreadTotal = messagesBundle.totalUnread
                    Box(contentAlignment = Alignment.TopEnd) {
                        StudioIconButton(
                            icon = if (unreadTotal > 0) Icons.Rounded.Notifications else Icons.Rounded.NotificationsNone,
                            contentDescription = "消息中心",
                            tint = if (unreadTotal > 0) colors.primary else colors.textSecondary,
                            onClick = {
                                showMessages = true
                                if (messagesBundle.inboxStatus == 0 && messagesBundle.announcementsStatus == 0) reloadMessages()
                            },
                        )
                        if (unreadTotal > 0) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp, end = 6.dp)
                                    .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                                    .clip(shapes.full)
                                    .background(colors.danger)
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (unreadTotal > 99) "99+" else "$unreadTotal",
                                    color = Color.White,
                                    style = PortaType.labelSmall,
                                )
                            }
                        }
                    }
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PortaSpacing.gutter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AccountWalletCard(
                snapshot = snapshot,
                balanceHeadline = balLine,
                compact = true,
                onRefresh = if (signed) ({ controller.refresh() }) else null,
                onLogout = if (signed) ({ controller.logout() }) else null,
                modifier = Modifier.widthIn(max = 640.dp),
            ) {
                if (snapshot.account.signedIn) {
                    PortaButton(
                        text = "兑换码充值",
                        onClick = { redeemPrefill = ""; showRedeemDialog = true },
                        variant = PortaButtonVariant.PRIMARY,
                        modifier = Modifier.weight(1f),
                    )
                    StudioTextButton(text = "账号与通道", onClick = onOpenPlaza)
                } else {
                    PortaButton(
                        text = if (signed) "选择对话通道" else "登录 hlhaya",
                        onClick = onOpenPlaza,
                        variant = PortaButtonVariant.PRIMARY,
                        modifier = Modifier.weight(1f),
                    )
                    if (!signed) StudioTextButton("自定义服务", onClick = onOpenSettings)
                }
            }
        }

        if (snapshot.account.signedIn) {
            Spacer(Modifier.height(6.dp))
            PortaUnderlineTabs(
                tabs = listOf(0 to "卡包", 1 to "商店", 2 to "抽卡", 3 to "用量", 4 to "本机"),
                selected = centerTab,
                onSelect = { centerTab = it },
                modifier = Modifier.widthIn(max = 640.dp).align(Alignment.CenterHorizontally),
            )
        } else {
            Spacer(Modifier.height(8.dp))
        }

        val activeTab = if (snapshot.account.signedIn) centerTab else 4
        AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                if (!motion.enabled || motion.isStepStyle) {
                    fadeIn(motion.fadeThrough()) togetherWith fadeOut(motion.fadeThrough())
                } else {
                    fadeIn(motion.fadeThrough()) togetherWith fadeOut(motion.exitTween(120))
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "personal_tab_body",
        ) { tab ->
            if (tab == 2) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = PortaSpacing.gutter),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(modifier = Modifier.fillMaxSize().widthIn(max = 640.dp)) {
                        LotteryTab(
                            controller = controller,
                            accountKey = accountKey,
                            onGoToSubscriptions = { centerTab = 0 },
                            onGoToShop = { centerTab = 1 },
                        )
                    }
                }
            } else {
                val tabScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(tabScroll)
                        .padding(horizontal = PortaSpacing.gutter)
                        .padding(bottom = PortaSpacing.space8),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                        when (tab) {
                            0 -> SubscriptionsTab(
                                controller = controller,
                                accountKey = accountKey,
                                walletBalanceText = balLine,
                                prefillCardCode = cardRedeemPrefill,
                                onClearPrefillCardCode = { cardRedeemPrefill = "" },
                                onOpenRedeemDialog = { code -> redeemPrefill = code; showRedeemDialog = true },
                            )
                            1 -> ShopTab(
                                controller = controller,
                                accountKey = accountKey,
                                onRedeemStandardCode = { code -> redeemPrefill = code; showRedeemDialog = true },
                                onRedeemCardCode = { code -> cardRedeemPrefill = code; centerTab = 0 },
                                onGoToSubscriptions = { centerTab = 0 },
                            )
                            3 -> SiteUsageAnalyticsSection(
                                report = snapshot.account.siteUsage,
                                redeemHistory = snapshot.account.redeemHistory,
                                onChangeDays = { days -> controller.loadSiteUsage(days) },
                            )
                            else -> LocalActivitySection(
                                snapshot = snapshot,
                                windowDays = windowDays,
                                selectedDate = selectedDate,
                                onSelectWindowDays = { windowDays = it },
                                onSelectDate = { selectedDate = it },
                                onOpenBudget = { showBudgetDialog = true },
                                onToast = { controller.toast(it) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBudgetDialog) {
        BudgetEditorDialog(
            initialDaily = snapshot.limits.dailyUsd,
            initialMonthly = snapshot.limits.monthlyUsd,
            onSave = { d, m -> controller.budgets(d, m); showBudgetDialog = false },
            onDismiss = { showBudgetDialog = false },
        )
    }
    if (showRedeemDialog) {
        RedeemCodeDialog(
            busy = snapshot.busy,
            initialCode = redeemPrefill,
            onRedeem = { controller.redeemCode(it) },
            onDismiss = { showRedeemDialog = false; redeemPrefill = "" },
        )
    }
}
