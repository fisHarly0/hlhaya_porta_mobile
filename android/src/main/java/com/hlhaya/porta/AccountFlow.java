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
    private int seq;
    private volatile long lastSilentSyncMs;

    AccountFlow(Context context, Host host, OfficialAccount account, ExecutorService io, Handler main) {
        this.host = host;
        this.account = account;
        this.sessionVault = new AccountSessionVault(context);
        this.io = io;
        this.main = main;
    }

    void cancelPending() { seq++; }

    void persistSession() {
        AccountSessionVault.Saved saved = account.savedSession(host.currentGroupId(), host.currentModel());
        if (saved != null) sessionVault.save(saved);
    }

    void clearPersistedSession() { sessionVault.clear(); }

    void loadAgreement() {
        io.execute(() -> {
            try { account.loadAgreement(); main.post(() -> { if (!host.isClosed()) host.publish(); }); }
            catch (Exception ignored) { }
        });
    }

    void tryAutoRestore() {
        int ticket = ++seq;
        io.execute(() -> {
            AccountSessionVault.Saved saved = sessionVault.load();
            if (saved == null || saved.refreshToken.isEmpty()) return;
            try {
                if (!account.restoreFromSaved(saved)) { sessionVault.clear(); return; }
                Plaza plaza = account.tryStartPortaSession();
                AccountSessionVault.Saved rotated = account.savedSession(saved.groupId, saved.model);
                if (rotated != null) sessionVault.save(rotated);
                main.post(() -> {
                    if (host.isClosed() || ticket != seq || host.isTemporary()) {
                        if (plaza != null) new Thread(plaza::revoke).start();
                        return;
                    }
                    if (plaza != null) {
                        host.adoptNativePlaza(plaza, saved.groupId, saved.model, true);
                        return;
                    }
                    OfficialAccount.KeyEntry chosen = saved.activeKeyId > 0L ? account.findKey(saved.activeKeyId) : null;
                    if (chosen == null) chosen = account.singleActiveKey();
                    if (chosen != null) host.connectOfficialKey(chosen.rawKey, chosen.id, true);
                    else host.publish();
                });
            } catch (OfficialAccount.SessionExpired | Relay.Denied revoked) {
                sessionVault.clear();
                account.logout(null);
            } catch (Exception offline) {
                // Keep saved refresh token when offline so the next launch can restore cleanly.
            }
        });
    }

    void login(String email, String password, String acceptedRevision) {
        int ticket = ++seq;
        host.setBusy(true);
        host.toast("正在登录 hlhaya 账号…");
        io.execute(() -> {
            try {
                if (account.login(email, password, acceptedRevision) == OfficialAccount.Outcome.NEED_2FA) {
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
        host.setBusy(true);
        host.toast("正在验证动态码…");
        io.execute(() -> {
            try {
                account.verify2FA(code);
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
        host.setBusy(true);
        host.toast("正在注册 hlhaya 账号…");
        io.execute(() -> {
            try {
                account.register(email, password, verifyCode, promoCode, acceptedRevision);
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
                account.refreshSiteUsageSilent(30);
                lastSilentSyncMs = System.currentTimeMillis();
                persistSession();
                main.post(() -> {
                    if (host.isClosed() || ticket != seq) return;
                    host.setBusy(false);
                    if (afterRefresh != null) afterRefresh.run();
                    else host.publish();
                });
            } catch (Exception error) {
                handleAuthedOpError(ticket, error, "刷新账号信息失败，请稍后重试。");
            }
        });
    }

    private void completeSignIn(int ticket, String fallbackToast) throws Exception {
        Plaza plaza = account.tryStartPortaSession();
        lastSilentSyncMs = System.currentTimeMillis();
        persistSession();
        main.post(() -> {
            if (host.isClosed() || ticket != seq) {
                if (plaza != null) new Thread(plaza::revoke).start();
                return;
            }
            host.setBusy(false);
            if (plaza != null) {
                host.adoptNativePlaza(plaza, 0L, "", false);
                return;
            }
            OfficialAccount.KeyEntry single = account.singleActiveKey();
            if (single != null) host.connectOfficialKey(single.rawKey, single.id, false);
            else host.toast(fallbackToast + "，请选择或创建一个通道进入对话");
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
                : error instanceof Relay.Problem ? error.getMessage() : "无法连接 api.hlhaya.cn，请检查网络后重试。";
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
