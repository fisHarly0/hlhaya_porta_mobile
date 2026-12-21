package com.hlhaya.porta;

import android.os.Handler;
import java.util.concurrent.ExecutorService;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Async facade for hlhaya group subscriptions, subscription/check-in cards, and limited shop.
 * Guards every callback with sessionGeneration so account switches/logouts never leak stale data.
 */
public final class OfficialCommerceClient {
    public static final class CallResult {
        public final boolean ok;
        public final int status;
        public final boolean unknown;
        public final String json;
        public final String error;

        CallResult(boolean ok, int status, boolean unknown, String json, String error) {
            this.ok = ok;
            this.status = status;
            this.unknown = unknown;
            this.json = json == null ? "{}" : json;
            this.error = error == null ? "" : error;
        }

        static CallResult success(String json) { return new CallResult(true, 200, false, json, ""); }
        static CallResult failure(Exception err, String fallback) {
            int status = err instanceof OfficialCommerceOps.ApiError api ? api.status : (err instanceof Relay.Denied ? 401 : 0);
            boolean unknown = OfficialCommerceOps.isUnknownWriteError(err);
            String msg = err instanceof Relay.Problem ? err.getMessage() : OfficialHttp.describeNetworkError(err, fallback);
            return new CallResult(false, status, unknown, "{}", msg);
        }
    }

    private final OfficialAccount account;
    private final ExecutorService io;
    private final Handler main;
    private final BooleanSupplier isClosed;
    private final Runnable onSessionExpired;

    OfficialCommerceClient(
        OfficialAccount account,
        ExecutorService io,
        Handler main,
        BooleanSupplier isClosed,
        Runnable onSessionExpired
    ) {
        this.account = account;
        this.io = io;
        this.main = main;
        this.isClosed = isClosed;
        this.onSessionExpired = onSessionExpired;
    }

    private void postIfCurrent(long gen, Consumer<CallResult> cb, CallResult res) {
        main.post(() -> {
            if (isClosed.getAsBoolean() || account.sessionGeneration() != gen) return;
            if (!res.ok && res.status == 401 && onSessionExpired != null) {
                onSessionExpired.run();
            }
            cb.accept(res);
        });
    }

    private int errStatus(Exception err) {
        return err instanceof OfficialCommerceOps.ApiError api ? api.status : (err instanceof Relay.Denied ? 401 : 0);
    }

    private String errMsg(Exception err, String fallback) {
        return err instanceof Relay.Problem ? err.getMessage() : OfficialHttp.describeNetworkError(err, fallback);
    }

    public void loadSubscriptionsAndCards(Consumer<CallResult> cb) {
        long gen = account.sessionGeneration();
        io.execute(() -> {
            try {
                JSONObject out = new JSONObject();
                try {
                    out.put("activeCards", account.withFreshJwt(jwt -> OfficialCommerceOps.fetchCards(jwt, true, 0L)));
                    out.put("activeCardsStatus", 200);
                } catch (Exception e) {
                    out.put("activeCardsStatus", errStatus(e));
                    out.put("activeCardsError", errMsg(e, "订阅卡读取失败，不代表没有订阅卡。"));
                }
                try {
                    out.put("historyCards", account.withFreshJwt(jwt -> OfficialCommerceOps.fetchCards(jwt, false, 0L)));
                    out.put("historyCardsStatus", 200);
                } catch (Exception e) {
                    out.put("historyCardsStatus", errStatus(e));
                    out.put("historyCardsError", errMsg(e, "历史周期读取失败。"));
                }
                try {
                    out.put("subscriptions", account.withFreshJwt(OfficialCommerceOps::fetchSubscriptions));
                    out.put("subscriptionsStatus", 200);
                } catch (Exception e) {
                    out.put("subscriptionsStatus", errStatus(e));
                    out.put("subscriptionsError", errMsg(e, "分组订阅读取失败。"));
                }
                postIfCurrent(gen, cb, CallResult.success(out.toString()));
            } catch (Exception fatal) {
                postIfCurrent(gen, cb, CallResult.failure(fatal, "订阅信息读取失败，请稍后重试。"));
            }
        });
    }

    public void loadMoreCardHistory(long beforePeriodId, Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(jwt -> OfficialCommerceOps.fetchCards(jwt, false, beforePeriodId)).toString(), "加载历史周期失败。", cb);
    }

    public void loadCardUsage(String beforeId, Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(jwt -> OfficialCommerceOps.fetchCardUsage(jwt, beforeId)).toString(), "读取卡内支付记录失败。", cb);
    }

    public void checkInCard(String operationId, long contractId, Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(jwt -> OfficialCommerceOps.checkInCard(jwt, operationId, contractId)).toString(), "签到失败，请稍后查询原操作。", cb);
    }

    public void redeemCard(String operationId, String code, Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(jwt -> OfficialCommerceOps.redeemCard(jwt, operationId, code)).toString(), "兑换订阅卡失败，请稍后查询原操作。", cb);
    }

    public void queryCardOperation(String operationId, Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(jwt -> OfficialCommerceOps.queryCardOperation(jwt, operationId)).toString(), "查询操作回执失败。", cb);
    }

    public void loadShop(Consumer<CallResult> cb) {
        long gen = account.sessionGeneration();
        io.execute(() -> {
            try {
                JSONObject out = new JSONObject();
                try {
                    out.put("catalog", account.withFreshJwt(OfficialCommerceOps::fetchShopCatalog));
                    out.put("catalogStatus", 200);
                } catch (Exception e) {
                    out.put("catalogStatus", errStatus(e));
                    out.put("catalogError", errMsg(e, "读取商店商品失败，请稍后重试。"));
                }
                try {
                    out.put("orders", account.withFreshJwt(OfficialCommerceOps::fetchShopOrders));
                    out.put("ordersStatus", 200);
                } catch (Exception e) {
                    out.put("ordersStatus", errStatus(e));
                    out.put("ordersError", errMsg(e, "读取商店订单失败，请稍后重试。"));
                }
                postIfCurrent(gen, cb, CallResult.success(out.toString()));
            } catch (Exception fatal) {
                postIfCurrent(gen, cb, CallResult.failure(fatal, "商店读取失败，请稍后重试。"));
            }
        });
    }

    public void createShopOrder(
        long productId, long revision, String operationId, String couponCode, Consumer<CallResult> cb
    ) {
        runJson(() -> account.withFreshJwt(jwt ->
            OfficialCommerceOps.createShopOrder(jwt, productId, revision, operationId, couponCode)
        ).toString(), "下单失败，请先核对订单列表。", cb);
    }

    public void cancelShopOrder(String orderId, Consumer<CallResult> cb) {
        runJson(() -> {
            account.withFreshJwt(jwt -> { OfficialCommerceOps.cancelShopOrder(jwt, orderId); return null; });
            return "{\"ok\":true}";
        }, "取消订单失败，请刷新核对。", cb);
    }

    public void claimShopDelivery(String orderId, Consumer<CallResult> cb) {
        runJson(() -> {
            JSONArray codes = account.withFreshJwt(jwt -> OfficialCommerceOps.claimShopDelivery(jwt, orderId));
            return new JSONObject().put("items", codes).toString();
        }, "领取兑换码失败，请稍后重试。", cb);
    }

    private interface JsonWork { String run() throws Exception; }

    private void runJson(JsonWork work, String fallback, Consumer<CallResult> cb) {
        long gen = account.sessionGeneration();
        io.execute(() -> {
            try {
                postIfCurrent(gen, cb, CallResult.success(work.run()));
            } catch (Exception err) {
                postIfCurrent(gen, cb, CallResult.failure(err, fallback));
            }
        });
    }
}
