package com.hlhaya.porta;

import android.app.Dialog;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;

/** 项目工作区管理、对话归属移动、项目内搜索与 PORTA3 加密快照导入/导出。 */
final class WorkspaceSheets {

    static String currentProjectName(MainActivity app) {
        try {
            JSONObject p = MobileLibrary.project(app.book, app.position);
            return p == null ? "" : p.optString("name", "");
        } catch (Exception e) { return ""; }
    }

    static void open(MainActivity app) {
        try { app.library().check(); }
        catch (Exception e) { app.toast("临时对话或请求进行中无法管理项目。"); return; }

        LinearLayout root = ChatSheets.sheetBox(app);
        final Dialog[] ref = {null};

        LinearLayout bar = app.stack(true);
        app.place(bar, app.medallion("folder", app.ACCENT, app.ACCENT_SOFT, 34, 17), 34, 34, 0);
        LinearLayout head = app.stack(false);
        head.setPadding(app.dp(10), 0, app.dp(6), 0);
        head.addView(app.single("项目与记忆", 16.5f, app.INK));
        head.addView(app.label("项目设定、显式记忆与 PORTA3 快照", 11.5f, app.MUTE, false));
        app.place(bar, head, 0, -2, 1);
        TextView memBtn = app.centered("记忆库", 12.5f, app.ACCENT, true);
        memBtn.setPadding(app.dp(11), app.dp(6), app.dp(11), app.dp(6));
        app.tapCard(memBtn, app.ACCENT_SOFT, 14, app.BUBBLE_LINE, () -> {
            Motion.tick(memBtn);
            String curId = "";
            try { curId = app.library().currentProject(); } catch (Exception ignored) {}
            MemorySheets.open(app, curId, currentProjectName(app), curId.isEmpty() ? 0 : 1);
        });
        app.place(bar, memBtn, -2, 32, 0);
        app.place(bar, app.action("cross", "关闭", app.MUTE, 18, () -> { if (ref[0] != null) ref[0].dismiss(); }), 40, 40, 0);
        root.addView(bar);
        app.gap(root, 10);

        LinearLayout currentBox = app.stack(false);
        root.addView(currentBox);

        LinearLayout tools = app.stack(true);
        TextView newBtn = app.centered("新建项目", 13.5f, app.ON_ACCENT, true);
        app.place(tools, newBtn, 0, 40, 1.15f);
        app.place(tools, new Space(app), 8, 1, 0);
        TextView impBtn = app.centered("导入 PORTA3 快照", 13.5f, app.INK, true);
        app.place(tools, impBtn, 0, 40, 1);
        root.addView(tools);
        app.gap(root, 10);

        ScrollView scroll = ChatSheets.cappedScroll(app, 0.48f);
        LinearLayout list = app.stack(false);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -2));

        Runnable[] paint = {null};
        paint[0] = () -> {
            currentBox.removeAllViews();
            list.removeAllViews();
            try {
                MobileLibrary lib = app.library();
                String curId = lib.currentProject();
                JSONArray raw = lib.list();
                List<JSONObject> active = new ArrayList<>(), archived = new ArrayList<>();
                for (int i = 0; i < raw.length(); i++) {
                    JSONObject p = raw.getJSONObject(i);
                    if (p.optBoolean("archived")) archived.add(p); else active.add(p);
                }

                if (app.normal == null && app.position < app.book.size()) {
                    LinearLayout banner = app.stack(true);
                    banner.setBackground(app.card(app.PAPER_ALT, 14, app.LINE_SOFT));
                    banner.setPadding(app.dp(12), app.dp(10), app.dp(10), app.dp(10));
                    LinearLayout info = app.stack(false);
                    String curName = currentProjectName(app);
                    info.addView(app.single(curName.isEmpty() ? "当前对话：普通对话区" : "当前对话：" + curName, 13.5f, app.INK));
                    info.addView(app.label("移动对话会清除原项目的上下文固定标记，保留排除标记", 11.5f, app.MUTE, false));
                    app.place(banner, info, 0, -2, 1);
                    TextView moveBtn = app.centered("归属", 12.5f, app.ACCENT, true);
                    moveBtn.setPadding(app.dp(10), app.dp(6), app.dp(10), app.dp(6));
                    app.tapCard(moveBtn, app.ACCENT_SOFT, 12, app.BUBBLE_LINE, () -> pickProjectMove(app, active, curId, paint[0]));
                    app.place(banner, moveBtn, -2, 32, 0);
                    currentBox.addView(banner);
                    app.gap(currentBox, 10);
                }

                if (active.isEmpty() && archived.isEmpty()) {
                    LinearLayout empty = app.stack(false);
                    empty.setBackground(app.card(app.PAPER_ALT, 16, app.LINE_SOFT));
                    empty.setPadding(app.dp(16), app.dp(18), app.dp(16), app.dp(18));
                    empty.addView(app.label("暂无项目", 15, app.INK, true));
                    app.gap(empty, 4);
                    empty.addView(app.label("可为不同主题创建最多 40 个项目，分别管理专属指令、背景资料、模型覆盖、显式记忆与加密快照。", 12.5f, app.MUTE, false));
                    list.addView(empty);
                    return;
                }
                for (JSONObject p : active) {
                    list.addView(projectRow(app, p, curId.equals(p.optString("id")), ref, paint[0]));
                    app.gap(list, 8);
                }
                if (!archived.isEmpty()) {
                    TextView h = app.label("已归档项目（只读，禁止发送）", 12, app.MUTE, true);
                    h.setPadding(app.dp(4), app.dp(4), app.dp(4), app.dp(6));
                    list.addView(h);
                    for (JSONObject p : archived) {
                        list.addView(projectRow(app, p, curId.equals(p.optString("id")), ref, paint[0]));
                        app.gap(list, 8);
                    }
                }
            } catch (Exception e) {
                list.addView(app.label("书库状态已更新，请关闭后重新打开。", 13.5f, app.RED, false));
            }
        };

        app.tapCard(newBtn, app.ACCENT, 20, 0, () -> {
            Motion.tap(newBtn);
            PortaDialog.input(app, "新建项目", "", "输入项目名称（1–96 字）", 96, name -> {
                try {
                    app.library().create(name);
                    app.toast("已创建项目");
                    paint[0].run();
                } catch (Exception e) {
                    app.toast("Project limit".equals(e.getMessage()) ? "当前空间已达 40 个项目上限。" : "请填写有效的项目名称。");
                }
            });
        });
        app.tapCard(impBtn, app.PAPER_ALT, 20, app.LINE, () -> {
            Motion.tap(impBtn);
            if (ref[0] != null) ref[0].dismiss();
            ProjectBackupSheet.importArchive(app);
        });
        paint[0].run();
        ref[0] = ChatSheets.bottomSheet(app, root);
    }

    private static View projectRow(MainActivity app, JSONObject p, boolean isCurrent, Dialog[] parentRef, Runnable refresh) {
        String id = p.optString("id"), name = p.optString("name");
        String model = p.optString("model"), prompt = p.optString("prompt"), bg = p.optString("background");
        boolean archived = p.optBoolean("archived");

        LinearLayout card = app.stack(false);
        card.setPadding(app.dp(13), app.dp(11), app.dp(13), app.dp(11));
        app.tapCard(card, isCurrent ? app.ACCENT_SOFT : app.PAPER_ALT, 15, isCurrent ? app.BUBBLE_LINE : app.LINE_SOFT, () -> {
            Motion.tick(card);
            openDetail(app, p, parentRef, refresh);
        });

        LinearLayout top = app.stack(true);
        app.place(top, app.single(name, 15, isCurrent ? app.ACCENT : app.INK), 0, -2, 1);
        if (isCurrent) top.addView(app.badge("当前", app.ACCENT, app.SURFACE));
        if (archived) {
            app.place(top, new Space(app), 6, 1, 0);
            top.addView(app.badge("已归档", app.COPPER, app.COPPER_SOFT));
        } else if (!model.isEmpty()) {
            app.place(top, new Space(app), 6, 1, 0);
            TextView mb = app.badge(model, app.MUTE, app.SURFACE);
            mb.setMaxWidth(app.dp(120));
            top.addView(mb);
        }
        card.addView(top);
        String desc = !prompt.isEmpty() ? "指令：" + prompt : !bg.isEmpty() ? "背景：" + bg : "点击管理设定、项目记忆、对话检索与 PORTA3 导出";
        app.gap(card, 4);
        TextView sub = app.single(desc.replace('\n', ' '), 12, app.MUTE);
        sub.setTypeface(Typeface.DEFAULT);
        card.addView(sub);
        return card;
    }

    private static void pickProjectMove(MainActivity app, List<JSONObject> active, String curId, Runnable onDone) {
        ActionSheet menu = new ActionSheet(app, "移动当前对话归属", "仅可移入未归档项目或普通对话区");
        menu.add("chat", "普通对话区" + (curId.isEmpty() ? "（当前）" : ""), "使用全局显式记忆",
                app.ACCENT, app.ACCENT_SOFT, app.INK, () -> moveTo(app, "", onDone));
        for (JSONObject p : active) {
            String id = p.optString("id"), name = p.optString("name");
            menu.add("folder", name + (id.equals(curId) ? "（当前）" : ""),
                    p.optString("model").isEmpty() ? "沿用当前空间模型" : "项目模型：" + p.optString("model"),
                    app.COPPER, app.COPPER_SOFT, app.INK, () -> moveTo(app, id, onDone));
        }
        menu.show();
    }

    private static void moveTo(MainActivity app, String targetId, Runnable onDone) {
        try {
            app.library().move(targetId);
            app.toast(targetId.isEmpty() ? "已移回普通对话区" : "已移动当前对话到该项目");
            onDone.run();
        } catch (Exception e) { app.toast("无法移动对话，请确认项目未归档。"); }
    }

    private static void openDetail(MainActivity app, JSONObject initial, Dialog[] workspaceRef, Runnable parentRefresh) {
        final String id = initial.optString("id");
        final JSONObject[] proj = {initial};
        LinearLayout root = ChatSheets.sheetBox(app);
        final Dialog[] ref = {null};

        LinearLayout bar = app.stack(true);
        TextView titleView = app.single(proj[0].optString("name"), 16.5f, app.INK);
        app.place(bar, titleView, 0, -2, 1);
        app.place(bar, app.action("cross", "关闭", app.MUTE, 18, () -> { if (ref[0] != null) ref[0].dismiss(); }), 42, 42, 0);
        root.addView(bar);
        app.gap(root, 6);

        TextView metaView = app.label("", 12, app.MUTE, false);
        root.addView(metaView);
        app.gap(root, 10);

        LinearLayout actions = app.stack(true);
        TextView newChatBtn = app.centered("新建项目对话", 13.5f, app.ON_ACCENT, true);
        app.place(actions, newChatBtn, 0, 40, 1.15f);
        app.place(actions, new Space(app), 8, 1, 0);
        TextView editBtn = app.centered("编辑设定", 13.5f, app.INK, true);
        app.place(actions, editBtn, 0, 40, 0.9f);
        app.place(actions, new Space(app), 8, 1, 0);
        TextView memBtn = app.centered("项目记忆", 13.5f, app.ACCENT, true);
        app.place(actions, memBtn, 0, 40, 0.9f);
        root.addView(actions);
        app.gap(root, 10);

        LinearLayout searchBox = app.stack(true);
        searchBox.setBackground(app.card(app.PAPER_ALT, 15, app.LINE_SOFT));
        searchBox.setPadding(app.dp(12), 0, app.dp(8), 0);
        app.place(searchBox, app.symbol("search", app.MUTE), 16, 16, 0);
        EditText query = new EditText(app);
        query.setSingleLine(true); query.setSaveEnabled(false);
        query.setBackground(null); query.setTextSize(14);
        query.setTextColor(app.INK); query.setHintTextColor(app.MUTE);
        query.setHint("搜索本项目内的对话");
        query.setPadding(app.dp(8), 0, app.dp(4), 0);
        app.place(searchBox, query, 0, 38, 1);
        root.addView(searchBox);
        app.gap(root, 8);

        ScrollView scroll = ChatSheets.cappedScroll(app, 0.34f);
        LinearLayout hitsBox = app.stack(false);
        scroll.addView(hitsBox);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -2));

        app.gap(root, 10);
        app.line(root);
        app.gap(root, 10);

        LinearLayout gov = app.stack(true);
        TextView exportBtn = app.centered("导出 PORTA3", 12.5f, app.ACCENT, true);
        TextView archiveBtn = app.centered("", 12.5f, app.COPPER, true);
        TextView deleteBtn = app.centered("删除项目", 12.5f, app.RED, true);
        app.place(gov, exportBtn, 0, 38, 1.15f);
        app.place(gov, new Space(app), 6, 1, 0);
        app.place(gov, archiveBtn, 0, 38, 1);
        app.place(gov, new Space(app), 6, 1, 0);
        app.place(gov, deleteBtn, 0, 38, 0.9f);
        root.addView(gov);

        Runnable[] sync = {null};
        sync[0] = () -> {
            boolean archived = proj[0].optBoolean("archived");
            titleView.setText(proj[0].optString("name"));
            String m = proj[0].optString("model");
            metaView.setText((archived ? "已归档（只读，禁止发送）" : "进行中")
                    + "  ·  " + (m.isEmpty() ? "跟随空间默认模型" : "专属模型 " + m));
            newChatBtn.setEnabled(!archived);
            newChatBtn.setAlpha(archived ? 0.45f : 1f);
            app.tapCard(newChatBtn, app.ACCENT, 20, 0, () -> {
                try {
                    app.library().startChat(id);
                    if (ref[0] != null) ref[0].dismiss();
                    if (workspaceRef != null && workspaceRef[0] != null) workspaceRef[0].dismiss();
                } catch (Exception e) { app.toast("无法在已归档项目或已满书库中新建对话。"); }
            });
            app.tapCard(editBtn, app.PAPER_ALT, 20, app.LINE_SOFT, () -> openConfigEditor(app, proj[0], updated -> {
                proj[0] = updated;
                sync[0].run();
                parentRefresh.run();
            }));
            app.tapCard(memBtn, app.ACCENT_SOFT, 20, app.BUBBLE_LINE, () ->
                    MemorySheets.open(app, id, proj[0].optString("name"), 1));
            archiveBtn.setText(archived ? "取消归档" : "归档项目");
            app.tapCard(exportBtn, app.ACCENT_SOFT, 18, app.BUBBLE_LINE, () -> ProjectBackupSheet.exportArchive(app, id, proj[0].optString("name")));
            app.tapCard(archiveBtn, app.COPPER_SOFT, 18, app.LINE_SOFT, () -> {
                try {
                    boolean next = !archived;
                    app.library().archive(id, next);
                    proj[0].put("archived", next);
                    app.toast(next ? "已归档项目（停止发送新消息）" : "已恢复项目为活跃状态");
                    sync[0].run();
                    parentRefresh.run();
                } catch (Exception e) { app.toast("操作失败，请重新打开。"); }
            });
            app.tapCard(deleteBtn, app.RED_SOFT, 18, app.RED_LINE, () -> PortaDialog.confirm(app,
                    "删除项目「" + proj[0].optString("name") + "」？",
                    "删除项目不会删除对话。该项目内的所有对话会自动保留并移回普通对话区。", true, () -> {
                        try {
                            app.library().remove(id);
                            if (ref[0] != null) ref[0].dismiss();
                            app.toast("已删除项目，对话均已保留。");
                            parentRefresh.run();
                        } catch (Exception e) { app.toast("无法删除该项目。"); }
                    }));

            hitsBox.removeAllViews();
            try {
                List<ChatBook.Hit> hits = app.library().search(id, query.getText().toString());
                if (hits.isEmpty()) {
                    TextView empty = app.centered(query.length() == 0 ? "本项目暂无对话，点上方「新建项目对话」开始" : "本项目没有匹配对话",
                            13, app.MUTE, false);
                    app.pad(empty, 8, 20);
                    hitsBox.addView(empty);
                } else {
                    for (ChatBook.Hit h : hits) {
                        LinearLayout row = app.stack(false);
                        row.setPadding(app.dp(12), app.dp(9), app.dp(12), app.dp(9));
                        app.tapCard(row, app.PAPER_ALT, 13, app.LINE_SOFT, () -> {
                            if (ref[0] != null) ref[0].dismiss();
                            if (workspaceRef != null && workspaceRef[0] != null) workspaceRef[0].dismiss();
                            app.openChat(h.index, h.line);
                        });
                        row.addView(app.single(app.book.title(h.index), 14, app.INK));
                        if (!h.preview.isEmpty()) {
                            app.gap(row, 2);
                            TextView pv = app.single(h.preview, 12, app.MUTE);
                            pv.setTypeface(Typeface.DEFAULT);
                            row.addView(pv);
                        }
                        hitsBox.addView(row);
                        app.gap(hitsBox, 6);
                    }
                }
            } catch (Exception e) {
                hitsBox.addView(app.label("无法读取项目对话列表。", 13, app.RED, false));
            }
        };
        query.addTextChangedListener(Ui.changed(s -> sync[0].run()));
        sync[0].run();
        ref[0] = ChatSheets.bottomSheet(app, root);
    }

    private static void openConfigEditor(MainActivity app, JSONObject proj, java.util.function.Consumer<JSONObject> onSaved) {
        LinearLayout root = ChatSheets.sheetBox(app);
        final Dialog[] ref = {null};
        LinearLayout bar = app.stack(true);
        app.place(bar, app.single("编辑项目设定", 16.5f, app.INK), 0, -2, 1);
        app.place(bar, app.action("cross", "关闭", app.MUTE, 18, () -> { if (ref[0] != null) ref[0].dismiss(); }), 42, 42, 0);
        root.addView(bar);

        ScrollView sc = ChatSheets.cappedScroll(app, 0.54f);
        LinearLayout body = app.stack(false);
        sc.addView(body);
        EditText nameE = MemorySheets.editBox(app, body, "项目名称（1–96 字）", "项目名称", proj.optString("name"), 96, false);
        EditText modelE = MemorySheets.editBox(app, body, "项目专属模型 ID（留空沿用当前空间模型）", "可选模型 ID", proj.optString("model"), 160, false);
        EditText promptE = MemorySheets.editBox(app, body, "项目系统指令（最多 2048 字，仅本项目生效）", "如：回答保持简明、附带结论与风险清单", proj.optString("prompt"), 2048, true);
        EditText bgE = MemorySheets.editBox(app, body, "项目背景资料（最多 4096 字，仅作参考）", "补充项目背景、术语约定等参考资料", proj.optString("background"), 4096, true);
        TextView err = app.label("", 13, app.RED, false);
        err.setVisibility(View.GONE);
        app.gap(body, 8);
        body.addView(err);
        root.addView(sc, new LinearLayout.LayoutParams(-1, -2));
        app.gap(root, 10);

        root.addView(app.button("保存项目设定", true, () -> {
            try {
                String n = nameE.getText().toString().trim();
                String m = modelE.getText().toString().trim();
                String p = promptE.getText().toString().trim();
                String b = bgE.getText().toString().trim();
                app.library().configure(proj.getString("id"), n, p, b, m);
                JSONObject copy = new JSONObject(proj.toString()).put("name", n).put("model", m).put("prompt", p).put("background", b);
                if (ref[0] != null) ref[0].dismiss();
                app.toast("已保存项目设定");
                onSaved.accept(copy);
            } catch (Exception e) {
                err.setText("请检查名称（不能为空）及模型 ID 格式。");
                err.setVisibility(View.VISIBLE);
            }
        }));
        ref[0] = ChatSheets.bottomSheet(app, root);
    }
}
