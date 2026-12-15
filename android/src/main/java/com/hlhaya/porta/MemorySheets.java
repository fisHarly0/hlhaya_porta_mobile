package com.hlhaya.porta;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputFilter;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import org.json.*;

/** 三层显式记忆管理（全局 / 项目 / 当前对话）与逐轮上下文固定/排除标记。 */
final class MemorySheets {
    private static final Memories.Category[] CATS = Memories.Category.values();
    private static final String[] CAT_LABELS = {"偏好", "个人", "背景", "约束", "决策"};
    private static final String[] SCOPE_LABELS = {"全局记忆", "项目记忆", "当前对话"};

    static void open(MainActivity app, String projectId, String projectName, int initialScope) {
        try { app.library().check(); }
        catch (Exception e) { app.toast("临时对话或请求进行中无法管理记忆。"); return; }

        final String projId = projectId == null ? "" : projectId;
        final String projName = projectName == null ? "" : projectName;
        final boolean hasProject = !projId.isEmpty();
        final boolean hasSession = app.normal == null && app.position < app.book.size();
        final int[] scope = {initialScope == 1 && !hasProject ? 0 : initialScope == 2 && !hasSession ? 0 : initialScope};
        final String[] filter = {""};

        LinearLayout root = ChatSheets.sheetBox(app);
        final Dialog[] ref = {null};

        LinearLayout bar = app.stack(true);
        app.place(bar, app.medallion("spark", app.ACCENT, app.ACCENT_SOFT, 34, 17), 34, 34, 0);
        LinearLayout head = app.stack(false);
        head.setPadding(app.dp(10), 0, app.dp(6), 0);
        head.addView(app.single("显式记忆管理", 16.5f, app.INK));
        head.addView(app.label("仅保存你主动确认的条目 · 不自动提取 · 上限 8 KiB", 11.5f, app.MUTE, false));
        app.place(bar, head, 0, -2, 1);
        app.place(bar, app.action("cross", "关闭", app.MUTE, 18, () -> { if (ref[0] != null) ref[0].dismiss(); }), 42, 42, 0);
        root.addView(bar);
        app.gap(root, 10);

        LinearLayout seg = app.stack(true);
        seg.setBackground(app.card(app.dark ? app.PAPER : app.PAPER_ALT, 18, app.LINE_SOFT));
        app.pad(seg, 4, 4);
        TextView[] tabs = new TextView[3];
        for (int i = 0; i < 3; i++) {
            tabs[i] = app.centered(SCOPE_LABELS[i], 13, app.INK, true);
            app.place(seg, tabs[i], 0, 36, 1);
        }
        root.addView(seg);
        app.gap(root, 8);

        TextView scopeHint = app.label("", 12, app.MUTE, false);
        root.addView(scopeHint);
        app.gap(root, 8);

        LinearLayout searchBox = app.stack(true);
        searchBox.setBackground(app.card(app.PAPER_ALT, 16, app.LINE_SOFT));
        searchBox.setPadding(app.dp(12), 0, app.dp(4), 0);
        app.place(searchBox, app.symbol("search", app.MUTE), 16, 16, 0);
        EditText query = new EditText(app);
        query.setSingleLine(true); query.setSaveEnabled(false);
        query.setBackground(null); query.setTextSize(14);
        query.setTextColor(app.INK); query.setHintTextColor(app.MUTE);
        query.setHint("按标签或正文搜索当前作用域记忆");
        query.setPadding(app.dp(8), 0, app.dp(4), 0);
        app.place(searchBox, query, 0, 38, 1);
        View clear = app.action("cross", "清空搜索", app.MUTE, 15, () -> query.setText(""));
        clear.setVisibility(View.GONE);
        app.place(searchBox, clear, 34, 34, 0);
        root.addView(searchBox);
        app.gap(root, 8);

        ScrollView scroll = ChatSheets.cappedScroll(app, 0.46f);
        LinearLayout list = app.stack(false);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -2));

        app.gap(root, 10);
        TextView addBtn = app.button("新增显式记忆", true, null);
        root.addView(addBtn);

        Runnable[] paint = {null};
        for (int i = 0; i < 3; i++) {
            int idx = i;
            app.tap(tabs[i], Color.TRANSPARENT, 14, () -> {
                scope[0] = idx;
                Motion.tick(tabs[idx]);
                paint[0].run();
            });
        }
        query.addTextChangedListener(Ui.changed(s -> {
            filter[0] = s;
            clear.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
            paint[0].run();
        }));

        paint[0] = () -> {
            for (int i = 0; i < 3; i++) {
                boolean on = scope[0] == i;
                tabs[i].setTextColor(on ? app.ON_ACCENT : app.INK);
                tabs[i].setBackground(app.card(on ? app.ACCENT : Color.TRANSPARENT, 14, 0));
            }
            list.removeAllViews();
            Memories store = resolveScope(app, scope[0], projId);
            boolean available = store != null;
            addBtn.setEnabled(available);
            addBtn.setAlpha(available ? 1f : 0.45f);
            if (scope[0] == 0) scopeHint.setText("作用于普通对话区（非项目对话）。同名标签时范围更小的记忆优先。");
            else if (scope[0] == 1) scopeHint.setText(hasProject
                    ? "作用于项目「" + projName + "」内的所有对话（不混入全局记忆）。"
                    : "当前未选择项目。请从「项目与记忆」进入某个项目后管理项目记忆。");
            else scopeHint.setText(hasSession
                    ? "仅作用于当前这条对话，优先级最高（可覆盖项目或全局同名标签）。"
                    : "请先发送一条消息保存当前对话后，再添加对话级记忆。");

            if (!available) return;
            try {
                JSONArray items = store.search(filter[0]);
                if (items.length() == 0) {
                    TextView empty = app.centered(filter[0].trim().isEmpty() ? "当前作用域还没有已确认记忆" : "没有匹配的记忆条目", 13.5f, app.MUTE, false);
                    app.pad(empty, 12, 24);
                    list.addView(empty);
                    return;
                }
                for (int i = 0; i < items.length(); i++) {
                    JSONObject row = items.getJSONObject(i);
                    list.addView(memoryCard(app, row, scope[0], projId, paint[0]));
                    if (i + 1 < items.length()) app.gap(list, 8);
                }
            } catch (Exception e) {
                list.addView(app.label("记忆作用域已失效，请重新打开。", 13.5f, app.RED, false));
            }
        };

        addBtn.setOnClickListener(v -> {
            Motion.tap(addBtn);
            Memories store = resolveScope(app, scope[0], projId);
            if (store == null) return;
            openEditor(app, scope[0], projId, null, null, paint[0]);
        });
        paint[0].run();
        ref[0] = ChatSheets.bottomSheet(app, root);
    }

    private static Memories resolveScope(MainActivity app, int scope, String projectId) {
        try {
            MobileLibrary lib = app.library();
            if (scope == 0) return lib.global();
            if (scope == 1) return projectId.isEmpty() ? null : lib.projectMemory(projectId);
            return app.position < app.book.size() ? lib.session() : null;
        } catch (Exception e) { return null; }
    }

    private static View memoryCard(MainActivity app, JSONObject row, int scope, String projId, Runnable refresh) {
        String id = row.optString("id");
        int rev = row.optInt("revision", 1);
        String catName = row.optString("category", "PREFERENCE");
        String label = row.optString("label");
        String text = row.optString("text");
        String source = row.optString("source");
        boolean enabled = row.optBoolean("enabled", true);

        LinearLayout card = app.stack(false);
        card.setBackground(app.card(app.PAPER_ALT, 15, enabled ? app.LINE_SOFT : app.LINE));
        card.setPadding(app.dp(13), app.dp(11), app.dp(13), app.dp(10));
        if (!enabled) card.setAlpha(0.72f);

        LinearLayout top = app.stack(true);
        top.addView(app.badge(catLabel(catName), enabled ? app.ACCENT : app.MUTE, enabled ? app.ACCENT_SOFT : app.SURFACE_HEAD));
        app.place(top, new Space(app), 8, 1, 0);
        app.place(top, app.single(label, 14.5f, app.INK), 0, -2, 1);
        TextView meta = app.badge(enabled ? "v" + rev : "已停用", enabled ? app.MUTE : app.COPPER, app.SURFACE);
        meta.setFontFeatureSettings("tnum");
        top.addView(meta);
        card.addView(top);

        app.gap(card, 6);
        TextView body = app.label(text, 13.5f, app.INK_BODY, false);
        body.setMaxLines(4);
        body.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(body);
        app.gap(card, 6);

        LinearLayout foot = app.stack(true);
        TextView src = app.single("来源：" + source, 11.5f, app.FAINT);
        src.setTypeface(Typeface.DEFAULT);
        app.place(foot, src, 0, -2, 1);
        foot.addView(miniBtn(app, enabled ? "停用" : "启用", app.MUTE, () -> {
            try {
                Memories m = resolveScope(app, scope, projId);
                if (m != null) m.revise(id, rev, Memories.Category.valueOf(catName), label, text, !enabled);
                refresh.run();
            } catch (Exception e) { app.toast("修订号已变化，请刷新后重试。"); refresh.run(); }
        }));
        app.place(foot, new Space(app), 6, 1, 0);
        foot.addView(miniBtn(app, "编辑", app.ACCENT, () -> openEditor(app, scope, projId, row, null, refresh)));
        app.place(foot, new Space(app), 6, 1, 0);
        foot.addView(miniBtn(app, "删除", app.RED, () -> PortaDialog.confirm(app, "删除记忆「" + label + "」？",
                "删除后不会再附带到后续对话上下文中。", true, () -> {
                    try {
                        Memories m = resolveScope(app, scope, projId);
                        if (m != null) m.delete(id, rev);
                        refresh.run();
                    } catch (Exception e) { app.toast("无法删除该条记忆，状态可能已更新。"); refresh.run(); }
                })));
        card.addView(foot);
        return card;
    }

    static String turnFlag(Ui u, int index) {
        if (index < 0 || !(u instanceof MainActivity)) return "";
        MainActivity app = (MainActivity) u;
        if (app.normal != null || app.position >= app.book.size()) return "";
        JSONObject d = app.book.details.optJSONObject(app.position);
        JSONObject p = d == null ? null : d.optJSONObject("pins");
        return p == null ? "" : p.optString(Integer.toString(index / 2), "");
    }

    static void addTurnActions(ActionSheet menu, MainActivity app, int index, String value, Runnable onUpdated) {
        if (index < 0 || app.normal != null) return;
        int turn = index / 2;
        String cur = turnFlag(app, index);
        boolean pOn = TurnSelection.Mode.PIN.name().equals(cur), eOn = TurnSelection.Mode.EXCLUDE.name().equals(cur);
        menu.divider();
        menu.add("pin", pOn ? "取消固定本轮" : "固定本轮上下文", "固定后尽量保留整轮问答在上下文中",
                app.ACCENT, app.ACCENT_SOFT, app.INK, () -> {
                    try { app.library().mark(turn, pOn ? TurnSelection.Mode.NORMAL : TurnSelection.Mode.PIN); onUpdated.run(); app.toast(pOn ? "已取消固定" : "已固定本轮"); }
                    catch (Exception e) { app.toast("对话状态已变化，请重试。"); }
                });
        menu.add("ban", eOn ? "取消排除本轮" : "排除本轮上下文", "排除后本轮不发给模型也不入短摘",
                app.COPPER, app.COPPER_SOFT, app.INK, () -> {
                    try { app.library().mark(turn, eOn ? TurnSelection.Mode.NORMAL : TurnSelection.Mode.EXCLUDE); onUpdated.run(); app.toast(eOn ? "已恢复本轮" : "已排除本轮"); }
                    catch (Exception e) { app.toast("对话状态已变化，请重试。"); }
                });
        menu.add("spark", "存入显式记忆", "打开确认表单保存为长期或本对话记忆",
                app.ACCENT, app.ACCENT_SOFT, app.INK, () -> openQuickAdd(app, value));
    }

    static void openQuickAdd(MainActivity app, String rawText) {
        if (app.normal != null) { app.toast("临时对话不支持保存显式记忆。"); return; }
        String projId = "";
        try { projId = app.library().currentProject(); }
        catch (Exception e) { app.toast("请先等待当前请求完成。"); return; }
        int targetScope = app.position < app.book.size() ? 2 : !projId.isEmpty() ? 1 : 0;
        String clipped = rawText == null ? "" : rawText.trim();
        if (clipped.length() > 1024) clipped = clipped.substring(0, 1020) + "…";
        openEditor(app, targetScope, projId, null, clipped, () -> {});
    }

    private static void openEditor(MainActivity app, int scope, String projId, JSONObject existing, String prefill, Runnable onSaved) {
        boolean editing = existing != null;
        LinearLayout root = ChatSheets.sheetBox(app);
        final Dialog[] ref = {null};
        final Memories.Category[] cat = {editing ? Memories.Category.valueOf(existing.optString("category", "PREFERENCE"))
                : Memories.Category.PREFERENCE};

        LinearLayout bar = app.stack(true);
        app.place(bar, app.single(editing ? "编辑显式记忆" : "新增显式记忆", 16.5f, app.INK), 0, -2, 1);
        app.place(bar, app.action("cross", "关闭", app.MUTE, 18, () -> { if (ref[0] != null) ref[0].dismiss(); }), 42, 42, 0);
        root.addView(bar);
        app.gap(root, 10);

        ScrollView sc = ChatSheets.cappedScroll(app, 0.56f);
        LinearLayout form = app.stack(false);
        form.addView(app.label("分类（写入：" + SCOPE_LABELS[scope] + "）", 13, app.INK, true));
        app.gap(form, 6);
        LinearLayout catRow = app.stack(true);
        TextView[] chips = new TextView[CATS.length];
        Runnable[] paintCats = {null};
        for (int i = 0; i < CATS.length; i++) {
            int idx = i;
            if (i > 0) app.place(catRow, new Space(app), 5, 1, 0);
            chips[i] = app.centered(CAT_LABELS[i], 12.5f, app.INK, true);
            app.place(catRow, chips[i], 0, 34, 1);
            app.tap(chips[i], Color.TRANSPARENT, 13, () -> {
                cat[0] = CATS[idx];
                Motion.tick(chips[idx]);
                paintCats[0].run();
            });
        }
        paintCats[0] = () -> {
            for (int i = 0; i < CATS.length; i++) {
                boolean on = cat[0] == CATS[i];
                chips[i].setTextColor(on ? app.ON_ACCENT : app.INK);
                chips[i].setBackground(app.card(on ? app.ACCENT : app.PAPER_ALT, 13, on ? 0 : app.LINE_SOFT));
            }
        };
        paintCats[0].run();
        form.addView(catRow);

        String bodyInit = editing ? existing.optString("text") : (prefill == null ? "" : prefill);
        EditText labelEdit = editBox(app, form, "短标签（1–64 字，同作用域不可重名）", "如：回答风格 / 代码语言",
                editing ? existing.optString("label") : "", 64, false);
        EditText textEdit = editBox(app, form, "记忆正文（1–1024 字）", "填写希望模型参考的明确事实、约束或偏好",
                bodyInit, 1024, true);
        EditText srcEdit = editing ? null : editBox(app, form, "来源说明（1–128 字）", "用户手动确认",
                prefill != null ? "从对话手动确认保存" : "用户手动确认", 128, false);

        app.gap(form, 8);
        TextView err = app.label("", 13, app.RED, false);
        err.setVisibility(View.GONE);
        form.addView(err);
        sc.addView(form);
        root.addView(sc, new LinearLayout.LayoutParams(-1, -2));
        app.gap(root, 10);

        root.addView(app.button(editing ? "确认修订记忆" : "确认保存记忆", true, () -> {
            try {
                Memories m = resolveScope(app, scope, projId);
                if (m == null) throw new IllegalStateException("作用域已不可用");
                String lbl = labelEdit.getText().toString().trim();
                String txt = textEdit.getText().toString().trim();
                if (editing) {
                    m.revise(existing.getString("id"), existing.getInt("revision"), cat[0], lbl, txt,
                            existing.optBoolean("enabled", true));
                } else {
                    String src = srcEdit.getText().toString().trim();
                    m.add(cat[0], lbl, txt, src.isEmpty() ? "用户手动确认" : src);
                }
                if (ref[0] != null) ref[0].dismiss();
                app.toast(editing ? "已更新显式记忆" : "已保存显式记忆");
                onSaved.run();
            } catch (Exception e) {
                String msg = e.getMessage();
                if ("Duplicate memory".equals(msg)) err.setText("同作用域已存在相同正文的记忆。");
                else if ("Conflicting label".equals(msg)) err.setText("同作用域已存在相同标签，请更换标签名或编辑原条目。");
                else if ("Memory limit".equals(msg)) err.setText("当前作用域已达 64 条上限，请先删除旧条目。");
                else err.setText("请填写非空且合法的标签与正文。");
                err.setVisibility(View.VISIBLE);
            }
        }));
        ref[0] = ChatSheets.bottomSheet(app, root);
    }

    static void openTurnMarks(MainActivity app, Runnable onChanged) {
        if (app.normal != null || app.position >= app.book.size()) {
            app.toast("仅已保存的普通对话支持逐轮固定或排除。");
            return;
        }
        JSONArray history = app.book.messages(app.position);
        int turns = history.length() / 2;
        if (turns == 0) { app.toast("当前对话还没有已完成的问答轮次。"); return; }

        LinearLayout root = ChatSheets.sheetBox(app);
        final Dialog[] ref = {null};

        LinearLayout bar = app.stack(true);
        app.place(bar, app.medallion("pin", app.COPPER, app.COPPER_SOFT, 34, 17), 34, 34, 0);
        LinearLayout head = app.stack(false);
        head.setPadding(app.dp(10), 0, app.dp(6), 0);
        head.addView(app.single("逐轮上下文标记", 16.5f, app.INK));
        head.addView(app.label("固定保留完整问答 · 排除则移出正文与短摘", 11.5f, app.MUTE, false));
        app.place(bar, head, 0, -2, 1);
        app.place(bar, app.action("cross", "关闭", app.MUTE, 18, () -> { if (ref[0] != null) ref[0].dismiss(); }), 42, 42, 0);
        root.addView(bar);
        app.gap(root, 10);

        ScrollView scroll = ChatSheets.cappedScroll(app, 0.56f);
        LinearLayout list = app.stack(false);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -2));

        Runnable[] paint = {null};
        paint[0] = () -> {
            list.removeAllViews();
            JSONObject detail = app.book.details.optJSONObject(app.position);
            JSONObject pins = detail == null ? null : detail.optJSONObject("pins");
            for (int t = 0; t < turns; t++) {
                int turn = t;
                String rawMode = pins == null ? "" : pins.optString(Integer.toString(t), "");
                TurnSelection.Mode cur = TurnSelection.Mode.PIN.name().equals(rawMode) ? TurnSelection.Mode.PIN
                        : TurnSelection.Mode.EXCLUDE.name().equals(rawMode) ? TurnSelection.Mode.EXCLUDE
                        : TurnSelection.Mode.NORMAL;

                LinearLayout card = app.stack(false);
                card.setBackground(app.card(app.PAPER_ALT, 14, cur == TurnSelection.Mode.PIN ? app.BUBBLE_LINE
                        : cur == TurnSelection.Mode.EXCLUDE ? app.RED_LINE : app.LINE_SOFT));
                card.setPadding(app.dp(12), app.dp(10), app.dp(12), app.dp(10));

                String q = history.optJSONObject(t * 2).optString("content").replace('\n', ' ').trim();
                String a = history.optJSONObject(t * 2 + 1).optString("content").replace('\n', ' ').replace("**", "").replace("`", "").trim();
                TextView qLine = app.single("第 " + (t + 1) + " 轮 · " + q, 13.5f, app.INK);
                card.addView(qLine);
                app.gap(card, 3);
                TextView aLine = app.single("回复：" + a, 12, app.MUTE);
                aLine.setTypeface(Typeface.DEFAULT);
                card.addView(aLine);
                app.gap(card, 8);

                LinearLayout pills = app.stack(true);
                TurnSelection.Mode[] modes = {TurnSelection.Mode.NORMAL, TurnSelection.Mode.PIN, TurnSelection.Mode.EXCLUDE};
                String[] names = {"默认", "固定发送", "排除本轮"};
                for (int k = 0; k < 3; k++) {
                    if (k > 0) app.place(pills, new Space(app), 6, 1, 0);
                    TurnSelection.Mode m = modes[k];
                    boolean on = cur == m;
                    int bg = !on ? app.SURFACE : m == TurnSelection.Mode.PIN ? app.ACCENT
                            : m == TurnSelection.Mode.EXCLUDE ? app.RED : app.SURFACE_HEAD;
                    int fg = !on ? app.MUTE : m == TurnSelection.Mode.PIN ? app.ON_ACCENT
                            : m == TurnSelection.Mode.EXCLUDE ? Color.WHITE : app.INK;
                    TextView pill = app.centered(names[k], 12, fg, true);
                    app.tapCard(pill, bg, 12, on ? 0 : app.LINE_SOFT, () -> {
                        try {
                            app.library().mark(turn, m);
                            Motion.tick(pill);
                            paint[0].run();
                            if (onChanged != null) onChanged.run();
                        } catch (Exception e) { app.toast("对话状态已变更，请重新打开。"); }
                    });
                    app.place(pills, pill, 0, 32, 1);
                }
                card.addView(pills);
                list.addView(card);
                if (t + 1 < turns) app.gap(list, 8);
            }
        };
        paint[0].run();
        ref[0] = ChatSheets.bottomSheet(app, root);
    }

    static EditText editBox(Ui u, LinearLayout parent, String title, String hint, String value, int max, boolean multi) {
        u.gap(parent, 12);
        parent.addView(u.label(title, 12.5f, u.INK, true));
        u.gap(parent, 5);
        EditText e = new EditText(u);
        e.setSaveEnabled(false);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        if (!multi) e.setSingleLine(true);
        else { e.setMinLines(3); e.setMaxLines(5); e.setGravity(Gravity.TOP | Gravity.START); }
        e.setTextSize(14.5f); e.setTextColor(u.INK); e.setHintTextColor(u.MUTE);
        e.setBackground(u.card(u.dark ? u.PAPER : u.PAPER_ALT, 13, u.LINE));
        u.pad(e, 12, 9);
        e.setOnFocusChangeListener((v, has) -> e.setBackground(u.card(u.dark ? u.PAPER : u.SURFACE, 13, has ? u.ACCENT : u.LINE)));
        e.setHint(hint); e.setText(value);
        parent.addView(e);
        return e;
    }

    private static TextView miniBtn(Ui u, String label, int color, Runnable run) {
        TextView t = u.centered(label, 12, color, true);
        t.setPadding(u.dp(10), u.dp(5), u.dp(10), u.dp(5));
        u.tapCard(t, u.SURFACE, 11, u.LINE_SOFT, () -> { Motion.tick(t); run.run(); });
        return t;
    }

    private static String catLabel(String name) {
        for (int i = 0; i < CATS.length; i++) if (CATS[i].name().equals(name)) return CAT_LABELS[i];
        return "偏好";
    }
}
