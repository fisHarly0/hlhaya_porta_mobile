package com.hlhaya.porta;

import android.content.Context;
import android.os.Handler;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/**
 * Coordinates background hlhaya account operations, encrypted Keystore session persistence,
 * email registration, redeem codes, and live site usage analytics without bloating PortaController.
 */
final class AccountFlow {
    interface Host {
        boolean isClosed();
        boolean isBusy();
        boolean isGenerating();
        boolean isTemporary();
        void setBusy(boolean busy);
        void toast(String text);
        void publish();
        void onAccountBalanceUpdated();
        void clearAccountAndLogout();
        void connectOfficialKey(String rawKey, long keyId, boolean silent);
        void adoptNativePlaza(Plaza plaza, long savedGroupId, String savedModel, boolean silent);
        long currentGroupId();
        String currentModel();
    }

    private final Host host;
    private final OfficialAccount account;
    private final AccountSessionVault sessionVault;
    private final ExecutorService io;
    private final Handler main;
    private volatile int seq;
    private volatile long lastSilentSyncMs;

    AccountFlow(Context context, Host host, OfficialAccount account, ExecutorService io, Handler main) {
        this.host = host;
        this.account = account;
        this.sessionVault = new AccountSessionVault(context);
        this.io = io;
        this.main = main;
        this.account.setOnSessionRotated(this::persistSession);
    }

    void cancelPending() { seq++; }

    void close() {
        cancelPending();
        sessionVault.close();
    }

    void persistSession() {
        long vEpoch = sessionVault.currentEpoch();
        AccountSessionVault.Saved saved = account.savedSession(host.currentGroupId(), host.currentModel());
        if (saved != null) sessionVault.saveAsync(saved, vEpoch);
    }

    void clearPersistedSession() { sessionVault.clearAndAdvanceEpoch(); }

    void loadAgreement() {
        io.execute(() -> {
            try { account.loadAgreement(); main.post(() -> { if (!host.isClosed()) host.publish(); }); }
            catch (Exception ignored) { }
        });
    }

    void tryAutoRestore() {
        int ticket = ++seq;
        long gen = account.sessionGeneration();
        long vEpoch = sessionVault.currentEpoch();
        io.execute(() -> {
            AccountSessionVault.Saved saved = sessionVault.load();
            if (saved == null || saved.refreshToken.isEmpty() || ticket != seq || account.sessionGeneration() != gen) return;
            try {
                if (!account.restoreFromSaved(saved, gen)) {
                    if (ticket == seq && account.sessionGeneration() == gen) sessionVault.clearAndAdvanceEpoch();
                    return;
                }
                // Persist rotated refresh token immediately before network calls that might transiently fail.
                AccountSessionVault.Saved rotated = account.savedSession(saved.groupId, saved.model);
                if (rotated != null && ticket == seq) sessionVault.saveAsync(rotated, vEpoch);
                if (ticket != seq || account.sessionGeneration() != gen) return;
                Plaza plaza = null;
                try {
                    plaza = account.tryStartPortaSession();
                } catch (OfficialAccount.SessionExpired | Relay.Denied revoked) {
                    throw revoked;
                } catch (Exception ignored) {
                    // Keep restored account session even if channel list temporarily times out.
                }
                AccountSessionVault.Saved finalSaved = account.savedSession(saved.groupId, saved.model);
                if (finalSaved != null && ticket == seq) sessionVault.saveAsync(finalSaved, vEpoch);
                Plaza readyPlaza = plaza;
                main.post(() -> {
                    if (host.isClosed() || ticket != seq || host.isTemporary() || host.isGenerating()) {
                        if (readyPlaza != null) new Thread(readyPlaza::revoke).start();
                        if (!host.isClosed()) host.publish();
                        return;
                    }
                    if (readyPlaza != null) {
                        host.adoptNativePlaza(readyPlaza, saved.groupId, saved.model, true);
                        loadSiteUsage(30);
                        return;
                    }
                    OfficialAccount.KeyEntry chosen = saved.activeKeyId > 0L ? account.findKey(saved.activeKeyId) : null;
                    if (chosen == null) chosen = account.singleActiveKey();
                    if (chosen != null) host.connectOfficialKey(chosen.rawKey, chosen.id, true);
                    else host.publish();
                    loadSiteUsage(30);
                });
            } catch (OfficialAccount.SessionExpired | Relay.Denied revoked) {
                if (ticket == seq && account.sessionGeneration() == gen) {
                    account.logout(null);
                    sessionVault.clearAndAdvanceEpoch();
                    main.post(() -> { if (!host.isClosed() && ticket == seq) host.publish(); });
                }
            } catch (Exception offline) {
                // Keep saved refresh token when offline so the next launch can restore cleanly.
            }
        });
    }

    void login(String email, String password, String acceptedRevision) {
        int ticket = ++seq;
        long gen = account.advanceSessionGeneration();
        host.setBusy(true);
        host.toast("正在登录 hlhaya 账号…");
        io.execute(() -> {
            try {
                String rev = OfficialHttp.sanitizeInput(acceptedRevision);
                if (rev.isEmpty()) {
                    OfficialHttp.AgreementInfo ag = account.currentAgreement();
                    if (!ag.loaded) {
                        try { ag = account.loadAgreement(); } catch (Exception ignored) { }
                    }
                    if (ag.enabled && !ag.docs.isEmpty()) {
                        throw new OfficialHttp.AgreementRequired("请先阅读并同意 hlhaya 服务条款与免责声明后再登录。");
                    }
                }
                if (account.login(email, password, rev, gen) == OfficialAccount.Outcome.NEED_2FA) {
                    main.post(() -> {
                        if (!host.isClosed() && ticket == seq) {
                            host.setBusy(false);
                            host.toast("请输入 6 位动态验证码完成两步验证");
                        }
                    });
                    return;
                }
                completeSignIn(ticket, "已登录 hlhaya");
            } catch (Exception error) {
                handleAuthError(ticket, error, true);
            }
        });
    }

    void verify2FA(String code) {
        int ticket = ++seq;
        long gen = account.sessionGeneration();
        host.setBusy(true);
        host.toast("正在验证动态码…");
        io.execute(() -> {
            try {
                account.verify2FA(code, gen);
                completeSignIn(ticket, "两步验证通过，已登录 hlhaya");
            } catch (Exception error) {
                handleAuthError(ticket, error, false);
            }
        });
    }

    void sendRegisterCode(String email, Consumer<Integer> onCountdown) {
        int ticket = ++seq;
        host.setBusy(true);
        host.toast("正在发送邮箱验证码…");
        io.execute(() -> {
            try {
                int seconds = OfficialAccountOps.sendVerifyCode(email);
                main.post(() -> {
                    if (host.isClosed() || ticket != seq) return;
                    host.setBusy(false);
                    if (onCountdown != null) onCountdown.accept(seconds);
                    host.toast("验证码已发送至邮箱，请注意查收");
                });
            } catch (Exception error) {
                main.post(() -> {
                    if (host.isClosed() || ticket != seq) return;
                    host.setBusy(false);
                    host.toast(error instanceof Relay.Problem ? error.getMessage() : "发送验证码失败，请检查网络或邮箱。");
                });
            }
        });
    }

    void register(String email, String password, String verifyCode, String promoCode, String acceptedRevision) {
        int ticket = ++seq;
        long gen = account.advanceSessionGeneration();
        host.setBusy(true);
        host.toast("正在注册 hlhaya 账号…");
        io.execute(() -> {
            try {
                account.register(email, password, verifyCode, promoCode, acceptedRevision, gen);
                completeSignIn(ticket, "注册成功，已自动登录 hlhaya");
            } catch (Exception error) {
                handleAuthError(ticket, error, false);
            }
        });
    }

    void createKey(String name, long groupId) {
        int ticket = ++seq;
        host.setBusy(true);
        host.toast("正在创建 Porta 专用通道…");
        io.execute(() -> {
            try {
                OfficialAccount.KeyEntry created = account.createKey(name, groupId);
                persistSession();
                main.post(() -> {
                    if (host.isClosed() || ticket != seq) return;
                    host.setBusy(false);
                    host.connectOfficialKey(created.rawKey, created.id, false);
                });
            } catch (Exception error) {
                handleAuthedOpError(ticket, error, "创建通道失败，请稍后重试。");
            }
        });
    }

    void redeem(String code) {
        int ticket = ++seq;
        host.setBusy(true);
        host.toast("正在核验兑换码…");
        io.execute(() -> {
            try {
                String msg = account.redeemCode(code);
                lastSilentSyncMs = System.currentTimeMillis();
                persistSession();
                main.post(() -> {
                    if (host.isClosed() || ticket != seq) return;
                    host.setBusy(false);
                    host.onAccountBalanceUpdated();
                    host.toast(msg);
                });
            } catch (Exception error) {
                if (error instanceof java.io.IOException) {
                    boolean refreshed = account.refreshProfileSilent();
                    if (refreshed) persistSession();
                    main.post(() -> {
                        if (host.isClosed() || ticket != seq) return;
                        host.setBusy(false);
                        if (refreshed) host.onAccountBalanceUpdated();
                        host.toast("网络连接超时或中断，请确认余额是否已到账后重试。");
                    });
                    return;
                }
                handleAuthedOpError(ticket, error, "兑换未成功，请核对兑换码或稍后重试。");
            }
        });
    }

    void syncSilentIfDue(long minIntervalMs) {
        if (!account.signedIn() || host.isClosed() || host.isTemporary()) return;
        long now = System.currentTimeMillis();
        if (now - lastSilentSyncMs < minIntervalMs) return;
        lastSilentSyncMs = now;
        io.execute(() -> {
            if (!account.refreshProfileSilent()) return;
            persistSession();
            main.post(() -> {
                if (!host.isClosed() && !host.isTemporary()) host.onAccountBalanceUpdated();
            });
        });
    }

    void loadSiteUsage(int days) {
        if (!account.signedIn()) return;
        int ticket = seq;
        io.execute(() -> {
            try {
                account.refreshSiteUsage(days);
                persistSession();
                main.post(() -> { if (!host.isClosed() && ticket == seq) host.publish(); });
            } catch (Exception ignored) { }
        });
    }

    void refreshAccount(Runnable afterRefresh) {
        if (!account.signedIn()) return;
        int ticket = ++seq;
        host.setBusy(true);
        host.publish();
        io.execute(() -> {
            try {
                account.refreshAccountData();
                lastSilentSyncMs = System.currentTimeMillis();
                persistSession();
                main.post(() -> {
                    if (host.isClosed() || ticket != seq) return;
                    host.setBusy(false);
                    if (afterRefresh != null) afterRefresh.run();
                    else host.publish();
                    loadSiteUsage(30);
                });
            } catch (Exception error) {
                handleAuthedOpError(ticket, error, "刷新账号信息失败，请稍后重试。");
            }
        });
    }

    void refreshAccountQuiet() {
        if (!account.signedIn()) return;
        long gen = account.sessionGeneration();
        io.execute(() -> {
            try {
                account.refreshAccountData();
                if (account.sessionGeneration() != gen) return;
                lastSilentSyncMs = System.currentTimeMillis();
                persistSession();
                main.post(() -> { if (!host.isClosed() && account.sessionGeneration() == gen) host.publish(); });
            } catch (Exception ignored) { }
        });
    }

    private void handleSignInRevoked(int ticket, Exception revoked) {
        if (ticket == seq) {
            account.logout(null);
            sessionVault.clearAndAdvanceEpoch();
        }
        main.post(() -> {
            if (host.isClosed() || ticket != seq) return;
            host.setBusy(false);
            host.toast(revoked instanceof OfficialAccount.SessionExpired
                ? revoked.getMessage()
                : "登录会话校验未通过，请重新登录。");
        });
    }

    private void completeSignIn(int ticket, String fallbackToast) {
        lastSilentSyncMs = System.currentTimeMillis();
        persistSession();
        Plaza plaza = null;
        boolean channelLoadFailed = false;
        try {
            plaza = account.tryStartPortaSession();
        } catch (OfficialAccount.SessionExpired | Relay.Denied revoked) {
            handleSignInRevoked(ticket, revoked);
            return;
        } catch (Exception firstErr) {
            try {
                plaza = account.tryStartPortaSession();
            } catch (OfficialAccount.SessionExpired | Relay.Denied revoked) {
                handleSignInRevoked(ticket, revoked);
                return;
            } catch (Exception secondErr) {
                channelLoadFailed = true;
            }
        }
        persistSession();
        Plaza readyPlaza = plaza;
        boolean partial = channelLoadFailed;
        main.post(() -> {
            if (host.isClosed() || ticket != seq) {
                if (readyPlaza != null) new Thread(readyPlaza::revoke).start();
                return;
            }
            host.setBusy(false);
            if (readyPlaza != null) {
                host.adoptNativePlaza(readyPlaza, 0L, "", false);
                loadSiteUsage(30);
                return;
            }
            if (partial) {
                host.toast(fallbackToast + "，通道列表暂未加载完成，请稍候点击刷新。");
                loadSiteUsage(30);
                return;
            }
            OfficialAccount.KeyEntry single = account.singleActiveKey();
            if (single != null) host.connectOfficialKey(single.rawKey, single.id, false);
            else host.toast(fallbackToast + "，请选择或创建一个通道进入对话");
            loadSiteUsage(30);
        });
    }

    private void handleAuthError(int ticket, Exception error, boolean isLogin) {
        if (error instanceof OfficialHttp.AgreementRequired) {
            try { account.loadAgreement(); } catch (Exception ignored) { }
        }
        main.post(() -> {
            if (host.isClosed() || ticket != seq) return;
            host.setBusy(false);
            String msg = error instanceof Relay.Denied
                ? (isLogin ? "邮箱或密码不正确，请核对后重试。" : "验证信息无效，请核对后重试。")
                : OfficialHttp.describeNetworkError(error, "无法连接 api.hlhaya.cn，请检查网络后重试。");
            host.toast(msg);
        });
    }

    private void handleAuthedOpError(int ticket, Exception error, String fallback) {
        main.post(() -> {
            if (host.isClosed() || ticket != seq) return;
            host.setBusy(false);
            if (error instanceof Relay.Denied || error instanceof OfficialAccount.SessionExpired) {
                host.clearAccountAndLogout();
                host.toast("账号登录已过期，请重新登录。");
                return;
            }
            host.toast(error instanceof Relay.Problem ? error.getMessage() : fallback);
        });
    }
}
