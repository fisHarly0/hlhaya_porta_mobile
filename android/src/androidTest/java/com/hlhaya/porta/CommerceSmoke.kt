package com.hlhaya.porta

import com.hlhaya.porta.ui.personal.CardPeriodItem
import com.hlhaya.porta.ui.personal.CardPlanItem
import com.hlhaya.porta.ui.personal.ShopProductItem
import com.hlhaya.porta.ui.personal.buildShopCategoryTabs
import com.hlhaya.porta.ui.personal.cycleDeckPeriodId
import com.hlhaya.porta.ui.personal.deckThicknessSliceCount
import com.hlhaya.porta.ui.personal.formatCnyNullable
import com.hlhaya.porta.ui.personal.nextCheckInPeriodId
import com.hlhaya.porta.ui.personal.parseShopBundle
import com.hlhaya.porta.ui.personal.parseShopCheckout
import com.hlhaya.porta.ui.personal.parseSubscriptionsBundle
import com.hlhaya.porta.ui.personal.selectDeckFrontPeriodId
import com.hlhaya.porta.ui.personal.sortActiveCards
import com.hlhaya.porta.ui.personal.splitFenParts
import com.hlhaya.porta.ui.personal.splitShopDescriptionBullets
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
}
