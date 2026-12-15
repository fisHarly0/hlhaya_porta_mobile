package com.hlhaya.porta;

import android.app.Dialog;
import android.widget.*;
import org.json.JSONObject;

/** PORTA3 单项目加密快照导出（显式勾选是否附带记忆）与后台解密预览导入。 */
final class ProjectBackupSheet {

    static void exportArchive(MainActivity app, String projectId, String projectName) {
        LinearLayout root = ChatSheets.sheetBox(app);
        final Dialog[] ref = {null};
        final boolean[] includeMemory = {false};

        LinearLayout bar = app.stack(true);
        app.place(bar, app.medallion("shield", app.ACCENT, app.ACCENT_SOFT, 34, 17), 34, 34, 0);
        LinearLayout head = app.stack(false);
        head.setPadding(app.dp(10), 0, app.dp(6), 0);
        head.addView(app.single("导出 PORTA3 项目快照", 16.5f, app.INK));
        head.addView(app.label(projectName, 12, app.MUTE, false));
        app.place(bar, head, 0, -2, 1);
        app.place(bar, app.action("cross", "关闭", app.MUTE, 18, () -> { if (ref[0] != null) ref[0].dismiss(); }), 42, 42, 0);
        root.addView(bar);
        app.gap(root, 10);

        LinearLayout info = app.stack(false);
        info.setBackground(app.card(app.PAPER_ALT, 14, app.LINE_SOFT));
        info.setPadding(app.dp(13), app.dp(10), app.dp(13), app.dp(10));
        info.addView(app.label("仅包含该项目非回收站的非空对话、全部回答版本、项目设定与排除标记（≤4 MiB）。绝不包含草稿、API 密钥、思考正文或记忆修订历史。",
                12.5f, app.MUTE, false));
        root.addView(info);
        app.gap(root, 10);

        LinearLayout toggleWrap = app.stack(false);
        toggleWrap.setBackground(app.card(app.PAPER_ALT, 14, app.LINE_SOFT));
        toggleWrap.addView(app.toggleRow("包含项目与会话显式记忆",
                "默认关闭。开启后将把当前项目及下属对话的显式记忆一并加密写入快照。", false, on -> includeMemory[0] = on));
        root.addView(toggleWrap);
        app.gap(root, 14);

        root.addView(app.button("生成加密快照与恢复码", true, () -> {
            final JSONObject snap;
            final String scope;
            try {
                MobileLibrary lib = app.library();
                scope = lib.backupScope();
                snap = lib.projectSnapshot(projectId, includeMemory[0]);
            } catch (Exception e) {
                app.toast("无法生成快照，请先配置当前空间服务或确认项目状态。");
                return;
            }
            if (ref[0] != null) ref[0].dismiss();
            app.worker.execute(() -> {
                try {
                    String code = ChatArchive.code();
                    byte[] sealed = ProjectArchive.seal(snap, code);
                    app.runOnUiThread(() -> {
                        if (app.isDestroyed() || app.isFinishing()) return;
                        PortaDialog.secretCopy(app, "请单独保存 PORTA3 恢复码",
                                "恢复码与 .porta 文件请分开保管，丢失无法找回。恢复时需在同一服务空间内解密。",
                                code, "已保存，选择导出位置", () -> app.files.saveBytes(
                                        "Porta-Project-" + System.currentTimeMillis() + ".porta",
                                        "application/octet-stream", sealed, "已写入 PORTA3 项目加密快照。"),
                                null);
                    });
                } catch (Exception e) {
                    app.runOnUiThread(() -> app.toast("加密快照生成失败，请检查项目大小（最多 4 MB）。"));
                }
            });
        }));
        ref[0] = ChatSheets.bottomSheet(app, root);
    }

    static void importArchive(MainActivity app) {
        final String scope;
        try { scope = app.library().backupScope(); }
        catch (Exception e) { app.toast("请先配置当前空间的模型服务后再导入快照。"); return; }

        app.files.openBytes(ChatArchive.MAX, raw -> PortaDialog.secretInput(app,
                "解密 PORTA3 项目快照", "粘贴导出时的恢复码", "验证并预览", code -> app.worker.execute(() -> {
                    try {
                        ProjectArchive.Import item = ProjectArchive.read(raw, scope, code);
                        app.runOnUiThread(() -> {
                            if (app.isDestroyed() || app.isFinishing()) return;
                            String detail = "项目名称：" + item.name() + "\n包含对话：" + item.count()
                                    + " 条\n恢复范围：当前账号空间\n\n确认后将作为「已归档新项目」导入，不覆盖现有项目或对话。";
                            PortaDialog.confirm(app, "确认导入项目快照？", detail, "确认导入", "取消", false, true, () -> {
                                try {
                                    app.library().restore(item);
                                    app.toast("已导入项目「" + item.name() + "」（已归档）");
                                } catch (Exception e) {
                                    String msg = e instanceof ChatArchive.DifferentSpace ? "请切换到导出时使用的服务空间。"
                                            : e instanceof ChatArchive.Limit ? "导入后将超出项目数（40）或对话总数（100）上限。"
                                            : "Already restored".equals(e.getMessage()) ? "相同项目快照已导入过，不能重复导入。"
                                            : "导入失败，页面或空间状态已变化。";
                                    app.toast(msg);
                                }
                            }, null);
                        });
                    } catch (Exception e) {
                        app.runOnUiThread(() -> app.toast(e instanceof ChatArchive.DifferentSpace
                                ? "空间不匹配：请切换到导出时使用的服务、空间和密钥。"
                                : "验证失败，请检查恢复码与是否为有效的 PORTA3 快照文件。"));
                    }
                }), null));
    }
}
