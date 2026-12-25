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
        public final boolean sessionExpired;
        public final String json;
        public final String error;

        CallResult(boolean ok, int status, boolean unknown, boolean sessionExpired, String json, String error) {
            this.ok = ok;
            this.status = status;
            this.unknown = unknown;
            this.sessionExpired = sessionExpired;
            this.json = json == null ? "{}" : json;
            this.error = error == null ? "" : error;
        }

        static CallResult success(String json) { return new CallResult(true, 200, false, false, json, ""); }
        static CallResult failure(Exception err, String fallback) {
            boolean expired = err instanceof OfficialAccount.SessionExpired;
            int status = err instanceof OfficialCommerceOps.ApiError api ? api.status
                : (expired || err instanceof Relay.Denied ? 401 : 0);
            boolean unknown = !expired && OfficialCommerceOps.isUnknownWriteError(err);
            String msg = err instanceof Relay.Problem ? err.getMessage() : OfficialHttp.describeNetworkError(err, fallback);
            return new CallResult(false, status, unknown, expired, "{}", msg);
        }
    }

    private final OfficialAccount account;
    private final ExecutorService io;
    private final Handler main;
    private final BooleanSupplier isClosed;
    private final Runnable onSessionExpired;
    private final Runnable onBalanceUpdated;

    OfficialCommerceClient(
        OfficialAccount account,
        ExecutorService io,
        Handler main,
        BooleanSupplier isClosed,
        Runnable onSessionExpired
    ) {
        this(account, io, main, isClosed, onSessionExpired, null);
    }

    OfficialCommerceClient(
        OfficialAccount account,
        ExecutorService io,
        Handler main,
        BooleanSupplier isClosed,
        Runnable onSessionExpired,
        Runnable onBalanceUpdated
    ) {
        this.account = account;
        this.io = io;
        this.main = main;
        this.isClosed = isClosed;
        this.onSessionExpired = onSessionExpired;
        this.onBalanceUpdated = onBalanceUpdated;
    }

    private void postIfCurrent(long gen, Consumer<CallResult> cb, CallResult res) {
        main.post(() -> {
            if (isClosed.getAsBoolean() || account.sessionGeneration() != gen) return;
            if (!res.ok && res.sessionExpired && onSessionExpired != null) {
                onSessionExpired.run();
            }
            cb.accept(res);
        });
    }

    private static void rethrowIfSessionExpired(Exception e) throws OfficialAccount.SessionExpired {
        if (e instanceof OfficialAccount.SessionExpired se) throw se;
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
                    rethrowIfSessionExpired(e);
                    out.put("activeCardsStatus", errStatus(e));
                    out.put("activeCardsError", errMsg(e, "订阅卡读取失败，不代表没有订阅卡。"));
                }
                try {
                    out.put("historyCards", account.withFreshJwt(jwt -> OfficialCommerceOps.fetchCards(jwt, false, 0L)));
                    out.put("historyCardsStatus", 200);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
                    out.put("historyCardsStatus", errStatus(e));
                    out.put("historyCardsError", errMsg(e, "历史周期读取失败。"));
                }
                try {
                    out.put("subscriptions", account.withFreshJwt(OfficialCommerceOps::fetchSubscriptions));
                    out.put("subscriptionsStatus", 200);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
                    out.put("subscriptionsStatus", errStatus(e));
                    out.put("subscriptionsError", errMsg(e, "分组订阅读取失败。"));
                }
                try {
                    out.put("inventoryCards", account.withFreshJwt(jwt -> OfficialCommerceOps.fetchInventoryCards(jwt, 0L)));
                    out.put("inventoryCardsStatus", 200);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
                    out.put("inventoryCardsStatus", errStatus(e));
                    out.put("inventoryCardsError", errMsg(e, "待激活仓库卡读取失败。"));
                }
                try {
                    out.put("walletCards", account.withFreshJwt(OfficialCommerceOps::fetchWalletCards));
                    out.put("walletCardsStatus", 200);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
                    out.put("walletCardsStatus", errStatus(e));
                    out.put("walletCardsError", errMsg(e, "福利卡包读取失败。"));
                }
                try {
                    out.put("cardActivations", account.withFreshJwt(jwt -> OfficialCommerceOps.fetchCardActivations(jwt, 0L)));
                    out.put("cardActivationsStatus", 200);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
                    out.put("cardActivationsStatus", errStatus(e));
                    out.put("cardActivationsError", errMsg(e, "待激活订阅卡读取失败。"));
                }
                try {
                    out.put("lotteryWallet", account.withFreshJwt(OfficialLotteryOps::fetchWallet));
                    out.put("lotteryWalletStatus", 200);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
                    out.put("lotteryWalletStatus", errStatus(e));
                    out.put("lotteryWalletError", errMsg(e, "免费券读取失败。"));
                }
                try {
                    out.put("balanceSummary", account.withFreshJwt(OfficialCommerceOps::fetchBalanceSummary));
                    out.put("balanceSummaryStatus", 200);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
                    out.put("balanceSummaryStatus", errStatus(e));
                    out.put("balanceSummaryError", errMsg(e, "余额结构读取失败。"));
                }
                try {
                    out.put("benefitIssues", account.withFreshJwt(jwt -> OfficialCommerceOps.fetchBenefitIssues(jwt, 0L, 40)));
                    out.put("benefitIssuesStatus", 200);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
                    out.put("benefitIssuesStatus", errStatus(e));
                    out.put("benefitIssuesError", errMsg(e, "待激活权益读取失败。"));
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
        runAndRefreshProfile(() -> account.withFreshJwt(jwt -> OfficialCommerceOps.checkInCard(jwt, operationId, contractId)).toString(), "签到失败，请稍后查询原操作。", cb);
    }

    public void redeemCard(String operationId, String code, Consumer<CallResult> cb) {
        runAndRefreshProfile(() -> account.withFreshJwt(jwt -> OfficialCommerceOps.redeemCard(jwt, operationId, code)).toString(), "兑换订阅卡失败，请稍后查询原操作。", cb);
    }

    public void queryCardOperation(String operationId, Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(jwt -> OfficialCommerceOps.queryCardOperation(jwt, operationId)).toString(), "查询操作回执失败。", cb);
    }

    public void activateInventoryCard(long id, Consumer<CallResult> cb) {
        runAndRefreshProfile(() -> account.withFreshJwt(jwt -> OfficialCommerceOps.activateInventoryCard(jwt, id)).toString(), "激活订阅卡失败，请稍后重试。", cb);
    }

    public void activateWalletCard(long id, Consumer<CallResult> cb) {
        runAndRefreshProfile(() -> account.withFreshJwt(jwt -> OfficialCommerceOps.activateWalletCard(jwt, id)).toString(), "激活福利卡失败，请稍后重试。", cb);
    }

    public void activateSubscriptionCard(String operationId, long activationId, long expectedRevision, Consumer<CallResult> cb) {
        runAndRefreshProfile(() -> account.withFreshJwt(jwt ->
            OfficialCommerceOps.activateSubscriptionCard(jwt, operationId, activationId, expectedRevision)
        ).toString(), "激活订阅卡失败，请稍后重试。", cb);
    }

    public void previewWalletBundle(long id, Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(jwt -> OfficialCommerceOps.previewWalletBundle(jwt, id)).toString(), "读取组合卡权益预览失败，请稍后重试。", cb);
    }

    public void activateWalletBundle(long id, String fingerprint, Consumer<CallResult> cb) {
        runAndRefreshProfile(() -> account.withFreshJwt(jwt ->
            OfficialCommerceOps.activateWalletBundle(jwt, id, fingerprint)
        ).toString(), "激活组合卡失败，请稍后重试。", cb);
    }

    public void activateBenefitIssue(long id, String operationId, Consumer<CallResult> cb) {
        runAndRefreshProfile(() -> account.withFreshJwt(jwt ->
            OfficialCommerceOps.activateBenefitIssue(jwt, id, operationId)
        ).toString(), "激活权益失败，请稍后重试。", cb);
    }

    private void runAndRefreshProfile(JsonWork work, String fallback, Consumer<CallResult> cb) {
        long gen = account.sessionGeneration();
        io.execute(() -> {
            try {
                String json = work.run();
                boolean refreshed = account.refreshProfileSilent();
                main.post(() -> {
                    if (isClosed.getAsBoolean() || account.sessionGeneration() != gen) return;
                    if (refreshed && onBalanceUpdated != null) onBalanceUpdated.run();
                    cb.accept(CallResult.success(json));
                });
            } catch (Exception err) {
                postIfCurrent(gen, cb, CallResult.failure(err, fallback));
            }
        });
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
                    rethrowIfSessionExpired(e);
                    out.put("catalogStatus", errStatus(e));
                    out.put("catalogError", errMsg(e, "读取商店商品失败，请稍后重试。"));
                }
                try {
                    out.put("orders", account.withFreshJwt(OfficialCommerceOps::fetchShopOrders));
                    out.put("ordersStatus", 200);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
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
        runAndRefreshProfile(() -> account.withFreshJwt(jwt ->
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

    public void loadLotteryBundle(Consumer<CallResult> cb) {
        long gen = account.sessionGeneration();
        io.execute(() -> {
            try {
                JSONObject out = new JSONObject();
                boolean broadcastEnabled = false;
                try {
                    JSONObject pools = account.withFreshJwt(OfficialLotteryOps::fetchPools);
                    out.put("pools", pools);
                    out.put("poolsStatus", 200);
                    JSONObject display = pools.optJSONObject("display");
                    broadcastEnabled = display != null && display.optBoolean("broadcast_enabled", false);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
                    out.put("poolsStatus", errStatus(e));
                    out.put("poolsError", errMsg(e, "奖池读取失败，请重试。"));
                }
                try {
                    out.put("wallet", account.withFreshJwt(OfficialLotteryOps::fetchWallet));
                    out.put("walletStatus", 200);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
                    out.put("walletStatus", errStatus(e));
                    out.put("walletError", errMsg(e, "免费券和余额读取失败。"));
                }
                try {
                    out.put("records", account.withFreshJwt(jwt -> OfficialLotteryOps.fetchRecords(jwt, "", "", false)));
                    out.put("recordsStatus", 200);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
                    out.put("recordsStatus", errStatus(e));
                    out.put("recordsError", errMsg(e, "抽卡记录读取失败。"));
                }
                if (broadcastEnabled) {
                    try { out.put("broadcast", account.withFreshJwt(OfficialLotteryOps::fetchBroadcast)); }
                    catch (Exception ignored) { }
                }
                postIfCurrent(gen, cb, CallResult.success(out.toString()));
            } catch (Exception fatal) {
                postIfCurrent(gen, cb, CallResult.failure(fatal, "抽卡数据读取失败，请稍后重试。"));
            }
        });
    }

    public void loadLotteryPools(Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(OfficialLotteryOps::fetchPools).toString(), "奖池读取失败，请重试。", cb);
    }

    public void loadLotteryWallet(Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(OfficialLotteryOps::fetchWallet).toString(), "免费券和余额读取失败。", cb);
    }

    public void loadLotteryRecords(String before, String operationId, boolean all, Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(jwt -> OfficialLotteryOps.fetchRecords(jwt, before, operationId, all)).toString(), "抽卡记录读取失败。", cb);
    }

    public void quoteLottery(String poolId, int count, boolean useGeneral, boolean freeOnly, Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(jwt -> OfficialLotteryOps.quote(jwt, poolId, count, useGeneral, freeOnly)).toString(), "获取抽卡报价失败，请重试。", cb);
    }

    public void drawLottery(
        String poolId, int count, boolean useGeneral, boolean freeOnly, String quoteId, String operationId, Consumer<CallResult> cb
    ) {
        long gen = account.sessionGeneration();
        io.execute(() -> {
            try {
                String json = account.withFreshJwt(jwt -> OfficialLotteryOps.draw(jwt, poolId, count, useGeneral, freeOnly, quoteId, operationId)).toString();
                boolean refreshed = account.refreshProfileSilent();
                main.post(() -> {
                    if (isClosed.getAsBoolean() || account.sessionGeneration() != gen) return;
                    if (refreshed && onBalanceUpdated != null) onBalanceUpdated.run();
                    cb.accept(CallResult.success(json));
                });
            } catch (Exception err) {
                postIfCurrent(gen, cb, CallResult.failure(err, "开奖结果暂未确认，请保留操作编号并查询原交易。"));
            }
        });
    }

    public void saveLotteryPreference(String field, boolean value, Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(jwt -> OfficialLotteryOps.savePreference(jwt, field, value)).toString(), "保存抽卡偏好失败，请稍后重试。", cb);
    }

    public void activateLotteryTicket(long id, String operationId, Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(jwt -> OfficialLotteryOps.activateTicket(jwt, id, operationId)).toString(), "激活免费券失败，请稍后重试。", cb);
    }

    public void loadMessagesBundle(Consumer<CallResult> cb) {
        long gen = account.sessionGeneration();
        io.execute(() -> {
            try {
                JSONObject out = new JSONObject();
                try {
                    out.put("inbox", account.withFreshJwt(jwt -> OfficialMessagesOps.fetchInbox(jwt, 0L, 20)));
                    out.put("inboxStatus", 200);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
                    out.put("inboxStatus", errStatus(e));
                    out.put("inboxError", errMsg(e, "私信服务暂不可用，请稍后重试。"));
                }
                try {
                    out.put("announcements", account.withFreshJwt(jwt -> OfficialMessagesOps.fetchAnnouncements(jwt, false)));
                    out.put("announcementsStatus", 200);
                } catch (Exception e) {
                    rethrowIfSessionExpired(e);
                    out.put("announcementsStatus", errStatus(e));
                    out.put("announcementsError", errMsg(e, "公告加载失败，请稍后重试。"));
                }
                postIfCurrent(gen, cb, CallResult.success(out.toString()));
            } catch (Exception fatal) {
                postIfCurrent(gen, cb, CallResult.failure(fatal, "消息读取失败，请稍后重试。"));
            }
        });
    }

    public void loadMoreInbox(long beforeId, Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(jwt -> OfficialMessagesOps.fetchInbox(jwt, beforeId, 20)).toString(), "加载更早私信失败。", cb);
    }

    public void markInboxRead(long id, Consumer<CallResult> cb) {
        runJson(() -> {
            account.withFreshJwt(jwt -> { OfficialMessagesOps.markInboxRead(jwt, id); return null; });
            return "{\"read\":true}";
        }, "标记已读失败，请稍后重试。", cb);
    }

    public void markAllInboxRead(long throughId, Consumer<CallResult> cb) {
        runJson(() -> account.withFreshJwt(jwt -> OfficialMessagesOps.markAllInboxRead(jwt, throughId)).toString(), "全部已读操作失败。", cb);
    }

    public void markAnnouncementRead(long id, Consumer<CallResult> cb) {
        runJson(() -> {
            account.withFreshJwt(jwt -> { OfficialMessagesOps.markAnnouncementRead(jwt, id); return null; });
            return "{\"read\":true}";
        }, "公告已读状态同步失败。", cb);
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
