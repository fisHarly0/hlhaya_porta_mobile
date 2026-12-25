package com.hlhaya.porta

import com.hlhaya.porta.ui.personal.CardPeriodItem
import com.hlhaya.porta.ui.personal.CardPlanItem
import com.hlhaya.porta.ui.personal.ShopProductItem
import com.hlhaya.porta.ui.personal.buildShopCategoryTabs
import com.hlhaya.porta.ui.personal.cardBenefitText
import com.hlhaya.porta.ui.personal.cardKindLabel
import com.hlhaya.porta.ui.personal.countAvailableTickets
import com.hlhaya.porta.ui.personal.cycleDeckPeriodId
import com.hlhaya.porta.ui.personal.deckThicknessSliceCount
import com.hlhaya.porta.ui.personal.estimateLotteryPlan
import com.hlhaya.porta.ui.personal.filterEligibleCheckInCards
import com.hlhaya.porta.ui.personal.filterPopupAnnouncements
import com.hlhaya.porta.ui.personal.formatCnyNullable
import com.hlhaya.porta.ui.personal.formatGiftStateLabel
import com.hlhaya.porta.ui.personal.formatInboxGiftAttachmentLabel
import com.hlhaya.porta.ui.personal.formatInboxGiftFacts
import com.hlhaya.porta.ui.personal.formatInboxGiftValidity
import com.hlhaya.porta.ui.personal.formatInboxKindLabel
import com.hlhaya.porta.ui.personal.formatMessageTime
import com.hlhaya.porta.ui.personal.formatPrizeBundleNote
import com.hlhaya.porta.ui.personal.formatPrizeTicketScope
import com.hlhaya.porta.ui.personal.formatPrizeValue
import com.hlhaya.porta.ui.personal.formatQuoteMoney
import com.hlhaya.porta.ui.personal.isEligibilityBundlePrize
import com.hlhaya.porta.ui.personal.isEligibilityPendingPrize
import com.hlhaya.porta.ui.personal.isLotteryDefinitive409
import com.hlhaya.porta.ui.personal.isTenDrawBlocked
import com.hlhaya.porta.ui.personal.lotteryReasonText
import com.hlhaya.porta.ui.personal.lotteryTicketKindLabel
import com.hlhaya.porta.ui.personal.lotteryTicketScopeLabel
import com.hlhaya.porta.ui.personal.nextCheckInPeriodId
import com.hlhaya.porta.ui.personal.parseLotteryBundle
import com.hlhaya.porta.ui.personal.parseLotteryQuote
import com.hlhaya.porta.ui.personal.parseMessagesBundle
import com.hlhaya.porta.ui.personal.parseShopBundle
import com.hlhaya.porta.ui.personal.parseShopCheckout
import com.hlhaya.porta.ui.personal.parseShopDeliveryCodes
import com.hlhaya.porta.ui.personal.parseSubscriptionsBundle
import com.hlhaya.porta.ui.personal.parseWalletExtras
import com.hlhaya.porta.ui.personal.selectDeckFrontPeriodId
import com.hlhaya.porta.ui.personal.shopOrderStateHint
import com.hlhaya.porta.ui.personal.sortActiveCards
import com.hlhaya.porta.ui.personal.sortLotteryRevealOrder
import com.hlhaya.porta.ui.personal.splitFenParts
import com.hlhaya.porta.ui.personal.splitShopDescriptionBullets
import com.hlhaya.porta.ui.personal.tenDrawBlockMessage
import com.hlhaya.porta.ui.personal.ticketPunchHoles
import com.hlhaya.porta.ui.personal.walletCardKindLabel
import com.hlhaya.porta.ui.personal.walletCardStateLabel
import com.hlhaya.porta.ui.plaza.ModelCatalog
import com.hlhaya.porta.ui.plaza.ModelVendor
import java.io.IOException
import org.junit.Test

/** Pure contract checks for group subscriptions, subscription/check-in cards, and limited shop. */
class CommerceSmoke {
    @Test fun fenFormattingAndCardCodeRouting() {
        check(OfficialCommerceOps.formatFen(0L) == "¥0.00")
        check(OfficialCommerceOps.formatFen(5L) == "¥0.05")
        check(OfficialCommerceOps.formatFen(150L) == "¥1.50")
        check(OfficialCommerceOps.formatFen(12345L) == "¥123.45")
        check(OfficialCommerceOps.formatFen(-99L) == "-¥0.99")
        check(OfficialCommerceOps.isCardCode(" \u200Bcard-abc-123 "))
        check(!OfficialCommerceOps.isCardCode("BAL-123456"))
    }

    @Test fun safeHttpsCheckoutUrlValidation() {
        check(OfficialCommerceOps.safeHttpsCheckoutUrl("https://pay.hlhaya.cn/order/123").startsWith("https://"))
        check(OfficialCommerceOps.safeHttpsCheckoutUrl("http://pay.hlhaya.cn/order/123").isEmpty())
        check(OfficialCommerceOps.safeHttpsCheckoutUrl("javascript:alert(1)").isEmpty())
        check(OfficialCommerceOps.safeHttpsCheckoutUrl("intent://evil/#Intent;end").isEmpty())
        check(OfficialCommerceOps.safeHttpsCheckoutUrl("https://localhost/pay").isEmpty())
        check(OfficialCommerceOps.safeHttpsCheckoutUrl("https://127.0.0.1/pay").isEmpty())
        check(OfficialCommerceOps.safeHttpsCheckoutUrl("https://192.168.1.5/pay").isEmpty())
        check(OfficialCommerceOps.safeHttpsCheckoutUrl("https://user@pay.hlhaya.cn/pay").isEmpty())
    }

    @Test fun unknownWriteErrorClassification() {
        check(OfficialCommerceOps.isUnknownWriteError(IOException("timeout")))
        check(OfficialCommerceOps.isUnknownWriteError(OfficialCommerceOps.ApiError(503, "busy")))
        check(OfficialCommerceOps.isUnknownWriteError(OfficialCommerceOps.ApiError(429, "limit")))
        check(!OfficialCommerceOps.isUnknownWriteError(OfficialCommerceOps.ApiError(400, "bad")))
        check(!OfficialCommerceOps.isUnknownWriteError(OfficialCommerceOps.ApiError(403, "denied")))
        check(!OfficialCommerceOps.isUnknownWriteError(OfficialCommerceOps.ApiError(404, "missing")))
        check(!OfficialCommerceOps.isUnknownWriteError(OfficialCommerceOps.ApiError(409, "conflict")))
    }

    @Test fun cardAndShopParsingContracts() {
        val subRaw = """
            {
              "activeCardsStatus": 200,
              "activeCards": {
                "available_credit_cny": null,
                "reserved_credit_cny": "1.20",
                "unlimited": false,
                "items": [
                  {"id":1,"period_id":10,"status":"active","can_check_in":false,"check_in_reason":"not_checkin","remaining_claims":0,"plan":{"id":1,"name":"Pass","kind":"pass","days":30,"all_models":true}},
                  {"id":2,"period_id":11,"status":"active","can_check_in":true,"check_in_reason":"active","remaining_claims":5,"plan":{"id":2,"name":"Checkin","kind":"checkin","days":7,"daily_credit_minor":200,"all_models":true}},
                  {"id":3,"period_id":12,"status":"active","can_check_in":false,"check_in_reason":"not_checkin","remaining_claims":0,"plan":{"id":3,"name":"Monthly","kind":"monthly","days":30,"cycle_credit_minor":1000,"all_models":true}},
                  {"id":4,"period_id":13,"status":"active","can_check_in":false,"check_in_reason":"not_checkin","remaining_claims":0,"plan":{"id":4,"name":"Unlimited","kind":"unlimited","days":30,"all_models":true}}
                ]
              }
            }
        """.trimIndent()
        val cards = parseSubscriptionsBundle(subRaw).activeCards!!
        check(cards.availableCreditCny == null && formatCnyNullable(cards.availableCreditCny) == "待确认")
        check(sortActiveCards(cards.items).map { it.plan.kind } == listOf("unlimited", "monthly", "checkin", "pass"))
        check(cards.items.first { it.plan.kind == "checkin" }.canCheckIn)

        val shopRaw = """
            {"catalogStatus":200,"catalog":{"checkout_enabled":true,"currency":"CNY","items":[{"id":7,"title":"月卡","price_minor":2990,"available":3,"revision":2,"kind":"card"}]},"ordersStatus":200,"orders":[]}
        """.trimIndent()
        val shop = parseShopBundle(shopRaw)
        val catalog = shop.catalog!!
        check(catalog.checkoutEnabled && catalog.items.single().priceMinor == 2990L)

        val badCheckout = """{"order":{"id":"o1","title":"月卡","state":"pending","price_minor":2990},"checkout_url":"http://evil.invalid/pay"}"""
        val parsedCheckout = parseShopCheckout(badCheckout)!!
        check(parsedCheckout.checkoutUrl.isEmpty()) { "non-HTTPS checkout_url must be rejected" }
    }

    @Test fun deckFrontSelectionContract() {
        fun stub(periodId: Long, kind: String, canCheckIn: Boolean) = CardPeriodItem(
            contractId = periodId,
            periodId = periodId,
            plan = CardPlanItem(periodId, 1L, kind, kind, 7, null, true, null, 0L, 0L, 7, false, true),
            startsAt = "2026-12-01",
            expiresAt = "2026-12-31",
            revokedAt = null,
            status = "active",
            todayClaim = null,
            remainingClaims = if (canCheckIn) 3 else 0,
            canCheckIn = canCheckIn,
            checkInReason = if (canCheckIn) "active" else "not_checkin",
        )
        check(selectDeckFrontPeriodId(emptyList(), null) == null)
        val withCheckIn = listOf(stub(13L, "unlimited", false), stub(12L, "monthly", false), stub(11L, "checkin", true))
        check(selectDeckFrontPeriodId(withCheckIn, null) == 11L)
        check(selectDeckFrontPeriodId(withCheckIn, 12L) == 12L)
        check(selectDeckFrontPeriodId(withCheckIn, 999L) == 11L)
        val withoutCheckIn = listOf(stub(13L, "unlimited", false), stub(12L, "monthly", false))
        check(selectDeckFrontPeriodId(withoutCheckIn, null) == 13L)

        // Bounded O(1) physical thickness slices
        check(deckThicknessSliceCount(1) == 0)
        check(deckThicknessSliceCount(2) == 0)
        check(deckThicknessSliceCount(3) == 1)
        check(deckThicknessSliceCount(4) == 2)
        check(deckThicknessSliceCount(5) == 3)
        check(deckThicknessSliceCount(20) == 3)

        // Circular cycling & check-in jump
        check(cycleDeckPeriodId(withCheckIn, 11L, +1) == 13L)
        check(cycleDeckPeriodId(withCheckIn, 13L, -1) == 11L)
        check(cycleDeckPeriodId(emptyList(), 11L, +1) == null)
        val twoCheckIns = listOf(stub(13L, "checkin", true), stub(12L, "monthly", false), stub(11L, "checkin", true))
        check(nextCheckInPeriodId(twoCheckIns, 13L) == 11L)
        check(nextCheckInPeriodId(withCheckIn, 11L) == null)
    }

    @Test fun shopPricingLayoutHelpersContract() {
        check(splitFenParts(2990L) == ("29" to ".90"))
        check(splitFenParts(0L) == ("0" to ".00"))
        check(splitFenParts(-99L) == ("-0" to ".99"))
        check(splitShopDescriptionBullets("- 第一条\n\n• 第二条\n  第三条") == listOf("第一条", "第二条", "第三条"))

        val singleCat = listOf(
            ShopProductItem(1L, "月卡", "", "订阅卡", 2990L, "CNY", 10L, 5L, 1L, 1L, "card"),
            ShopProductItem(2L, "季卡", "", "订阅卡", 7990L, "CNY", 10L, 5L, 1L, 1L, "card"),
        )
        check(buildShopCategoryTabs(singleCat).isEmpty())

        val multiCat = listOf(
            ShopProductItem(1L, "月卡", "", "订阅卡", 2990L, "CNY", 10L, 5L, 1L, 1L, "card"),
            ShopProductItem(2L, "额度包", "", "", 5000L, "CNY", 10L, 5L, 1L, 1L, "balance"),
        )
        check(buildShopCategoryTabs(multiCat) == listOf("ALL" to "全部", "订阅卡" to "订阅卡", "balance" to "余额兑换码"))
    }

    @Test fun apiMaintenanceEf17b9aCompatibilityContracts() {
        // 1. Lottery timed balance, strict pool tickets & purchase_eligibility bundle prizes
        val lotRaw = """
            {
              "poolsStatus": 200,
              "pools": {
                "revision": 7,
                "items": [{
                  "id": "standard", "name": "进阶福利池", "state": "open", "ready": true,
                  "price_minor": 10, "paid_used": 0, "coupon_used": 0,
                  "daily_limit": {"kind": "unlimited", "value": 0}, "coupon_counts_daily": false,
                  "payment": {"use_general_default": true, "allow_mix": true, "order": ["pool_ticket", "general_ticket", "balance"]},
                  "prizes": [
                    {"key": "t1", "name": "高阶专池券", "kind": "draw_ticket", "amount_minor": 0, "quantity": 2, "weight_bp": 1000, "visual_tier": "rare", "ticket_pool_ids": ["premium"]},
                    {"key": "e1", "name": "隐藏签到卡资格", "kind": "bundle", "amount_minor": 0, "quantity": 1, "weight_bp": 500, "visual_tier": "epic", "items": [{"kind": "purchase_eligibility", "product_ids": [12], "count": 2, "duration_seconds": 604800, "activation": "pending"}]}
                  ]
                }]
              },
              "walletStatus": 200,
              "wallet": {
                "balance_cny": "8.00",
                "temp_balance_cny": "0.35",
                "tickets": [
                  {"id": 11, "remaining": 2, "spec": {"pool_ids": ["standard"]}, "available_at": "2026-12-23T00:00:00Z"},
                  {"id": 12, "remaining": 3, "spec": {"pool_ids": []}, "available_at": "2026-12-23T00:00:00Z"}
                ]
              }
            }
        """.trimIndent()
        val lot = parseLotteryBundle(lotRaw)
        val pool = lot.pools!!.items.single()
        val wallet = lot.wallet!!
        check(wallet.tempBalanceCny == "0.35")
        check(lotteryTicketKindLabel(listOf("basic")) == "基础池免费券")
        check(lotteryTicketScopeLabel(listOf("premium")) == "仅限 高阶福利池（¥1.00）")
        check(lotteryTicketScopeLabel(emptyList()) == "全奖池通用（含后续高阶池）")
        check(formatPrizeTicketScope(pool.prizes[0]) == "仅限 高阶福利池")
        check(isEligibilityBundlePrize(pool.prizes[1]) && isEligibilityPendingPrize(pool.prizes[1]))
        check(formatPrizeValue(pool.prizes[1]) == "2 次")
        check(formatPrizeBundleNote(pool.prizes[1]).contains("7 天有效") && formatPrizeBundleNote(pool.prizes[1]).contains("入卡包待激活"))

        val nowMs = java.time.Instant.parse("2026-12-24T00:00:00Z").toEpochMilli()
        val plan = estimateLotteryPlan(pool, wallet, 10, useGeneral = true, freeOnly = false, nowMs = nowMs)!!
        check(plan.dedicated == 2 && plan.general == 3 && plan.paid == 5)
        check(plan.summary.contains("限时余额 ¥0.35") && plan.summary.contains("永久余额 ¥0.15"))

        val splitQuote = parseLotteryQuote("""{"quote_id":"q2","revision":7,"request":{"pool_id":"standard","count":10,"use_general":false,"free_ticket_only":false},"tickets":[],"paid_count":10,"coupon_count":0,"fee_cny":"1.00","temp_fee_cny":"0.35","permanent_fee_cny":"0.65","expires_at":"2026-12-24T06:00:00Z"}""")!!
        check(splitQuote.tempFeeCny == "0.35" && splitQuote.permanentFeeCny == "0.65")

        // 2. Inbox 3-way gifts & permanent validity for reward_credit
        val msgRaw = """
            {
              "inboxStatus": 200,
              "inbox": {
                "unread": 2, "through_id": 99,
                "messages": [
                  {"id": 99, "kind": "root_message", "name": "资格券发放", "gift_benefit_id": 501, "gift_state": "pending", "gift": {"name": "T 签到资格", "gift_kind": "purchase_eligibility", "product_titles": ["T 签到周卡"], "valid_days": 0, "eligibility_count": 1}},
                  {"id": 98, "kind": "root_message", "name": "额度补偿", "gift_state": "active", "gift": {"name": "GPT 补偿额度", "gift_kind": "call_credit", "kind": "reward_credit", "days": 0, "credit_valid_days": 0, "cycle_credit_minor": 1000}}
                ]
              }
            }
        """.trimIndent()
        val msgs = parseMessagesBundle(msgRaw).inbox.messages
        val eligGift = msgs[0].gift!!
        val creditGift = msgs[1].gift!!
        check(msgs[0].giftBenefitId == 501L)
        check(formatInboxGiftAttachmentLabel(eligGift) == "随信附赠购买资格券")
        check(formatInboxGiftValidity(eligGift) == "永久有效")
        check(formatInboxGiftFacts(eligGift).contains("已解锁商品" to "T 签到周卡"))
        check(formatInboxGiftAttachmentLabel(creditGift) == "随信附赠调用额度")
        check(formatInboxGiftValidity(creditGift) == "永久有效")
        check(formatInboxGiftFacts(creditGift).contains("调用额度" to "¥10.00"))
        check(formatInboxGiftFacts(creditGift).none { it.first == "周期额度" || it.second == "0 天" })

        // 3. Balance summary, reward_credit card, pending BenefitIssue, Shop direct delivery & gated checkin
        val subBundle = parseSubscriptionsBundle("""
            {
              "activeCardsStatus": 200,
              "activeCards": {"items": [{"id": 9, "period_id": 90, "status": "active", "plan": {"id": 9, "name": "永久额度", "kind": "reward_credit", "days": 0, "cycle_credit_minor": 500, "all_models": true}}]},
              "balanceSummaryStatus": 200,
              "balanceSummary": {"permanent_balance_cny": "20.00", "general_temp_cny": "3.00", "general_lottery_temp_cny": "2.50", "general_permanent_credit_cny": "5.00", "general_available_cny": "28.00", "scoped_credits_total_cny": "10.00"}
            }
        """.trimIndent())
        val rcPlan = subBundle.activeCards!!.items.single().plan
        check(cardKindLabel(rcPlan.kind) == "调用额度" && cardBenefitText(rcPlan).contains("永久有效"))
        val balSum = subBundle.balanceSummary!!
        check(balSum.generalLotteryTempCny == "2.50" && balSum.generalPermanentCreditCny == "5.00")

        val extras = parseWalletExtras("""{"benefitIssuesStatus":200,"benefitIssues":[{"id":701,"state":"pending","spec":{"kind":"purchase_eligibility","count":1,"duration_seconds":259200}},{"id":702,"state":"pending","spec":{"kind":"subscription_window_reset"}}]}""")
        check(extras.pendingBenefits.size == 1 && extras.pendingBenefits.single().id == 701L)

        val shop = parseShopBundle("""
            {
              "catalogStatus": 200,
              "catalog": {
                "checkout_enabled": false, "wallet_checkout_enabled": true, "external_checkout_enabled": false,
                "items": [
                  {"id": 1, "title": "通用月订阅", "price_minor": 1990, "available": 10, "revision": 1, "kind": "card", "fulfillment_mode": "direct_entitlement"},
                  {"id": 2, "title": "隐藏T签到卡", "price_minor": 990, "available": 10, "revision": 1, "kind": "card", "eligibility": {"hidden_until_unlocked": true}, "qualification": {"allowed": false}}
                ]
              },
              "ordersStatus": 200,
              "orders": [{"id": "ord_1", "title": "通用月订阅", "state": "paid", "price_minor": 1990, "fulfillment_mode": "direct_entitlement"}]
            }
        """.trimIndent())
        val cat = shop.catalog!!
        check(cat.isAnyCheckoutOpen && cat.isWalletOnlyCheckout)
        check(cat.items.size == 1 && cat.items.single().isDirectEntitlement)
        check(shop.orders.single().isDirectEntitlement && shopOrderStateHint("paid", "direct_entitlement").contains("直接生效"))
        check(parseShopDeliveryCodes("""{"items":[{"id":"d1","kind":"card","code":"","fulfillment_mode":"direct_entitlement"}]}""").single().fulfillmentMode == "direct_entitlement")

        // 4. New Claude 5.6, Gemini 4 & GPT-6.3 catalog metadata
        val opus56 = ModelCatalog.inspect("claude-opus-5-6")
        check(opus56.vendor == ModelVendor.ANTHROPIC && opus56.displayName == "Claude Opus 5.6" && "推理" in opus56.tags && "多模态" in opus56.tags)
        val gemini4Neon = ModelCatalog.inspect("models/gemini-4-neon")
        check(gemini4Neon.vendor == ModelVendor.GOOGLE && gemini4Neon.displayName == "Gemini 4 Neon" && "轻量" in gemini4Neon.tags && "多模态" in gemini4Neon.tags)
        val gpt63 = ModelCatalog.inspect("gpt-6.3-sol")
        check(gpt63.vendor == ModelVendor.OPENAI && gpt63.displayName == "GPT-6.3 Sol" && "多模态" in gpt63.tags)
    }

    @Test fun lotteryContractsAndHelpers() {
        val raw = """
            {
              "poolsStatus": 200,
              "pools": {
                "revision": 3,
                "day": {"date": "2026-12-22", "ends_at": "2026-12-22T16:00:00Z"},
                "display": {"flip_ms": {"epic": 600}, "fast_default": false, "reduced_motion": false, "broadcast_enabled": true},
                "items": [{
                  "id": "daily", "name": "日常福利池", "state": "open", "ready": true,
                  "ten_available": false, "ten_unavailable_reasons": ["daily_budget_insufficient"],
                  "price_minor": 100, "paid_used": 1, "coupon_used": 2,
                  "daily_limit": {"kind": "finite", "value": 5}, "coupon_counts_daily": false,
                  "prizes": [
                    {"key": "p1", "name": "谢谢", "kind": "none", "amount_minor": 0, "quantity": 1, "weight_bp": 5000, "visual_tier": "inferior"},
                    {"key": "p2", "name": "余额", "kind": "balance", "amount_minor": 250, "quantity": 2, "weight_bp": 4500, "visual_tier": "uncommon"},
                    {"key": "p3", "name": "史诗券", "kind": "draw_ticket", "amount_minor": 0, "quantity": 3, "weight_bp": 500, "visual_tier": "epic"}
                  ]
                }]
              },
              "walletStatus": 200,
              "wallet": {
                "balance_cny": "12.5000",
                "pending_usage": 1,
                "tickets": [
                  {"id": 1, "remaining": 2, "original": 4, "spec": {"pool_ids": []}, "available_at": "2026-12-20T00:00:00Z", "expires_at": "2026-12-30T00:00:00Z"},
                  {"id": 2, "remaining": 5, "original": 5, "spec": {"pool_ids": ["daily"]}, "available_at": "2026-12-20T00:00:00Z", "expires_at": null},
                  {"id": 3, "remaining": 9, "original": 9, "spec": {"pool_ids": []}, "available_at": null, "expires_at": null},
                  {"id": 4, "remaining": 3, "original": 3, "spec": {"pool_ids": []}, "available_at": "2026-12-01T00:00:00Z", "expires_at": "2026-12-10T00:00:00Z"}
                ],
                "token_progress": {"remainder": 5000, "issued_total": 2},
                "token_rule": {"enabled": true, "threshold": 10000, "tickets_per_step": 1},
                "preferences": {"fast_flip": true}
              },
              "recordsStatus": 200,
              "records": {
                "items": [{
                  "batch_id": "b1", "operation_id": "op-1", "pool_id": "daily", "count": 3, "fee_cny": "1.0000",
                  "items": [
                    {"draw_index": 0, "prize": {"key": "p3", "name": "史诗券", "kind": "draw_ticket", "amount_minor": 0, "quantity": 3, "weight_bp": 500, "visual_tier": "epic"}},
                    {"draw_index": 1, "prize": {"key": "p1", "name": "谢谢", "kind": "none", "amount_minor": 0, "quantity": 1, "weight_bp": 5000, "visual_tier": "inferior"}},
                    {"draw_index": 2, "prize": {"key": "p2", "name": "余额", "kind": "balance", "amount_minor": 250, "quantity": 2, "weight_bp": 4500, "visual_tier": "uncommon"}}
                  ]
                }]
              },
              "broadcast": {"items": [{"nickname": "a***", "prize": "史诗券"}]}
            }
        """.trimIndent()
        val bundle = parseLotteryBundle(raw)
        val pool = bundle.pools!!.items.single()
        val wallet = bundle.wallet!!
        val batch = bundle.records.single()

        check(isTenDrawBlocked(pool, 10))
        check(!isTenDrawBlocked(pool, 1))
        check(tenDrawBlockMessage(pool).contains("预算"))
        check(formatPrizeValue(pool.prizes[0]) == "—")
        check(formatPrizeValue(pool.prizes[1]) == "¥5.00")
        check(formatPrizeValue(pool.prizes[2]) == "3 张")
        check(formatQuoteMoney("1.500000") == "¥1.50")
        check(formatQuoteMoney("0.0050") == "¥0.005")
        check(lotteryReasonText("daily_limit") == "今日付费次数不足")
        check(isLotteryDefinitive409(409, "balance_insufficient"))
        check(!isLotteryDefinitive409(500, "balance_insufficient"))

        val nowMs = java.time.Instant.parse("2026-12-22T02:00:00Z").toEpochMilli()
        check(countAvailableTickets(wallet.tickets, "daily", true, nowMs) == 2)
        check(countAvailableTickets(wallet.tickets, "daily", false, nowMs) == 5)
        check(countAvailableTickets(wallet.tickets, "other", false, nowMs) == 0)
        check(ticketPunchHoles(wallet.tickets[0]) == listOf(true, true, false, false))
        check(ticketPunchHoles(wallet.tickets[0].copy(remaining = 1, original = 20)).isEmpty())
        check(sortLotteryRevealOrder(batch.items, emptySet()) == listOf(1, 2, 0))
        check(bundle.broadcast.single().nickname == "a***")

        val quoteRaw = """{"quote_id":"q1","revision":3,"request":{"pool_id":"daily","count":1,"use_general":true,"free_ticket_only":false},"tickets":[{"lot_id":1,"count":1,"general":true}],"paid_count":0,"coupon_count":1,"fee_cny":"0.0000","expires_at":"2026-12-22T03:00:00Z"}"""
        val q = parseLotteryQuote(quoteRaw)!!
        check(q.quoteId == "q1" && q.couponCount == 1 && q.paidCount == 0 && formatQuoteMoney(q.feeCny) == "¥0.00")
    }

    @Test fun messagesInboxAndAnnouncementsContract() {
        val raw = """
            {
              "inboxStatus": 200,
              "inbox": {
                "unread": 2,
                "through_id": 42,
                "next_before": 10,
                "messages": [
                  {"id": 42, "kind": "root_message", "name": "站长回复", "body": "已收到你的反馈", "occurred_at": "2026-12-22T08:00:00Z", "read_at": null},
                  {"id": 41, "kind": "card_received", "name": "赠礼月卡", "occurred_at": "2026-12-21T08:00:00Z", "read_at": null, "gift_state": "pending", "gift": {"name": "体验月卡", "kind": "monthly", "days": 30}},
                  {"id": 40, "kind": "entitlements_received", "name": "已读消息", "occurred_at": "2026-12-20T08:00:00Z", "read_at": "2026-12-20T09:00:00Z"}
                ]
              },
              "announcementsStatus": 200,
              "announcements": [
                {"id": 7, "title": "维护通知", "content": "今晚升级接口", "notify_mode": "popup", "read_at": null, "created_at": "2026-12-22T07:00:00Z"},
                {"id": 6, "title": "历史公告", "content": "已完成", "notify_mode": "normal", "read_at": "2026-12-21T07:00:00Z", "created_at": "2026-12-20T07:00:00Z"}
              ]
            }
        """.trimIndent()
        val bundle = parseMessagesBundle(raw)
        check(bundle.inbox.messages.size == 3 && bundle.inbox.throughId == 42L && bundle.inbox.nextBefore == 10L)
        check(bundle.inbox.unread == 2 && bundle.unreadAnnouncements == 1 && bundle.totalUnread == 3)
        check(bundle.inbox.messages[1].gift?.name == "体验月卡" && formatGiftStateLabel("pending") == "待领取")
        check(formatInboxKindLabel("root_message") == "站长私信")
        check(formatInboxKindLabel("entitlements_received") == "直发权益")
        check(formatMessageTime("2026-12-22T08:00:00Z").isNotBlank())

        val partial = parseMessagesBundle("""{"inboxStatus":404,"inboxError":"unavailable","announcementsStatus":200,"announcements":[{"id":1,"title":"公告","content":"内容","notify_mode":"normal","read_at":null}]}""")
        check(partial.inboxStatus == 404 && partial.inbox.messages.isEmpty())
        check(partial.announcementsStatus == 200 && partial.unreadAnnouncements == 1 && partial.totalUnread == 1)

        // Login-gated startup popup filters
        val popups = filterPopupAnnouncements(bundle.announcements)
        check(popups.size == 1 && popups.single().id == 7L)

        fun stubCard(id: Long, kind: String, canCheckIn: Boolean) = CardPeriodItem(
            contractId = id, periodId = id,
            plan = CardPlanItem(id, 1L, kind, kind, 7, null, true, null, 100L, 0L, 7, false, true),
            startsAt = "2026-12-01", expiresAt = "2026-12-31", revokedAt = null, status = "active",
            todayClaim = null, remainingClaims = if (canCheckIn) 3 else 0, canCheckIn = canCheckIn,
            checkInReason = if (canCheckIn) "active" else "claimed",
        )
        val eligible = filterEligibleCheckInCards(listOf(
            stubCard(1L, "checkin", true),
            stubCard(2L, "checkin", false),
            stubCard(3L, "monthly", true),
            stubCard(4L, "unlimited", false),
        ))
        check(eligible.map { it.contractId } == listOf(1L))
    }

    @Test fun walletExtrasParsingContract() {
        val raw = """
            {
              "cardActivationsStatus": 200,
              "cardActivations": [
                {"activation_id": 301, "revision": 2, "status": "pending", "activation_deadline": "2026-12-28T16:00:00Z", "source_kind": "redeem_code", "plan": {"name": "季度订阅", "kind": "monthly", "days": 90}},
                {"activation_id": 302, "revision": 1, "status": "activation_review", "activation_deadline": "2026-12-29T16:00:00Z", "source_kind": "grant", "plan": {"name": "审核中卡", "kind": "pass", "days": 30}}
              ],
              "inventoryCardsStatus": 200,
              "inventoryCards": [
                {"id": 101, "name": "签到周卡", "state": "pending", "expires_at": "2026-12-30T16:00:00Z"},
                {"id": 102, "name": "月卡", "state": "active", "expires_at": "2027-01-15T16:00:00Z"}
              ],
              "walletCardsStatus": 200,
              "walletCards": [
                {"id": 201, "state": "pending", "source": "root", "claim_deadline": "2026-12-25T16:00:00Z", "group_names": ["GPT"], "label_name": "测试", "template": {"name": "体验卡", "kind": "discount", "days": 7, "rate": 0.5, "amount": 0}},
                {"id": 202, "state": "active", "source": "tier", "expires_at": "2027-01-01T00:00:00Z", "template": {"name": "余额赠卡", "kind": "balance", "amount": 5.5}},
                {"id": 203, "state": "pending", "source": "root", "template": {"name": "组合礼包", "kind": "bundle", "days": 30}}
              ],
              "lotteryWalletStatus": 200,
              "lotteryWallet": {
                "tickets": [
                  {"id": 401, "remaining": 2, "spec": {"pool_ids": []}, "available_at": null, "claim_deadline": "2026-12-30T00:00:00Z"},
                  {"id": 402, "remaining": 3, "spec": {"pool_ids": ["daily"]}, "available_at": "2026-12-20T00:00:00Z"},
                  {"id": 403, "remaining": 0, "spec": {"pool_ids": []}, "available_at": null}
                ]
              }
            }
        """.trimIndent()
        val extras = parseWalletExtras(raw)
        check(extras.activations.size == 2 && extras.activations[0].activationId == 301L && extras.activations[0].revision == 2L && extras.activations[1].status == "activation_review")
        check(extras.inventory.size == 2 && extras.inventory.count { it.state == "pending" } == 1)
        check(extras.walletCards.size == 3 && extras.walletCards[0].groupNames == listOf("GPT") && extras.walletCards[0].rate == 0.5)
        check(extras.walletCards[1].amount == 5.5 && extras.walletCards[2].kind == "bundle")
        check(extras.pendingTickets.size == 1 && extras.pendingTickets.single().id == 401L && extras.pendingTickets.single().remaining == 2)
        check(walletCardKindLabel("discount") == "折扣卡" && walletCardKindLabel("identity") == "身份卡" && walletCardKindLabel("bundle") == "组合卡")
        check(walletCardStateLabel("pending") == "待激活" && walletCardStateLabel("activation_review") == "待审核" && walletCardStateLabel("refund_hold") == "退款冻结")
    }

    @Test fun sessionExpiryClassificationContract() {
        val defExpired = OfficialCommerceClient.CallResult.failure(OfficialAccount.SessionExpired("expired"), "fallback")
        check(defExpired.sessionExpired && defExpired.status == 401 && !defExpired.unknown)

        val transientRefresh = OfficialCommerceClient.CallResult.failure(
            OfficialAccount.RefreshTemporarilyUnavailable("network jitter"), "fallback"
        )
        check(!transientRefresh.sessionExpired && transientRefresh.status == 0)

        val subEndpoint401 = OfficialCommerceClient.CallResult.failure(Relay.Denied(), "fallback")
        check(!subEndpoint401.sessionExpired && subEndpoint401.status == 401)

        val subEndpoint403 = OfficialCommerceClient.CallResult.failure(OfficialCommerceOps.ApiError(403, "denied"), "fallback")
        check(!subEndpoint403.sessionExpired && subEndpoint403.status == 403)

        val netTimeout = OfficialCommerceClient.CallResult.failure(IOException("timeout"), "fallback")
        check(!netTimeout.sessionExpired && netTimeout.unknown)
    }
}
