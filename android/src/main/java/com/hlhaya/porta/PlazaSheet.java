package com.hlhaya.porta;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;

/** hlhaya 官方模型广场：分组优先与同名模型跨分组对比，绝不替用户自动选择收费分组。 */
final class PlazaSheet {
    // 严格遵循 docs/mobile-core-0150.md：站点完成 porta-android 注册与 App Link 上线前不展示可用登录按钮。
    static final boolean LOGIN_ENABLED = false;

    static void show(MainActivity app, JSONArray groups) {
        if (app.isDestroyed() || app.isFinishing()) return;
        LinearLayout root = ChatSheets.sheetBox(app);
        final Dialog[] ref = {null};
        final int[] pickedGroup = {0};
        final String[] filter = {""};

        LinearLayout bar = app.stack(true);
        app.place(bar, app.medallion("globe", app.COPPER, app.COPPER_SOFT, 34, 17), 34, 34, 0);
        LinearLayout head = app.stack(false);
        head.setPadding(app.dp(10), 0, app.dp(6), 0);
        head.addView(app.single("hlhaya 模型广场", 16.5f, app.INK));
        String balText = app.spaces.report != null ? Spaces.balance(app.spaces.report) : "钱包余额暂不可用";
        TextView bal = app.single(balText, 12, app.COPPER);
        bal.setFontFeatureSettings("tnum");
        head.addView(bal);
        app.place(bar, head, 0, -2, 1);

        TextView refreshBtn = app.centered("刷新", 12.5f, app.ACCENT, true);
        refreshBtn.setPadding(app.dp(10), app.dp(6), app.dp(10), app.dp(6));
        app.tapCard(refreshBtn, app.ACCENT_SOFT, 14, app.BUBBLE_LINE, () -> {
            Motion.tick(refreshBtn);
            if (ref[0] != null) ref[0].dismiss();
            app.official.refresh();
        });
        app.place(bar, refreshBtn, -2, 32, 0);
        app.place(bar, app.action("cross", "关闭", app.MUTE, 18, () -> {
            if (ref[0] != null) ref[0].dismiss();
        }), 40, 40, 0);
        root.addView(bar);
        app.gap(root, 8);

        LinearLayout searchBox = app.stack(true);
        searchBox.setBackground(app.card(app.PAPER_ALT, 16, app.LINE_SOFT));
        searchBox.setPadding(app.dp(12), 0, app.dp(4), 0);
        app.place(searchBox, app.symbol("search", app.MUTE), 17, 17, 0);
        EditText query = new EditText(app);
        query.setSingleLine(true); query.setSaveEnabled(false);
        query.setBackground(null); query.setTextSize(14);
        query.setTextColor(app.INK); query.setHintTextColor(app.MUTE);
        query.setHint("按模型名跨分组搜索，或先选下方分组");
        query.setPadding(app.dp(8), 0, app.dp(4), 0);
        query.setOnFocusChangeListener((v, has) -> searchBox.setBackground(app.card(app.PAPER_ALT, 16, has ? app.ACCENT : app.LINE_SOFT)));
        app.place(searchBox, query, 0, 40, 1);
        View clear = app.action("cross", "清空搜索", app.MUTE, 15, () -> query.setText(""));
        clear.setVisibility(View.GONE);
        app.place(searchBox, clear, 36, 36, 0);
        root.addView(searchBox);
        app.gap(root, 8);

        HorizontalScrollView groupStrip = new HorizontalScrollView(app);
        groupStrip.setHorizontalScrollBarEnabled(false);
        LinearLayout groupTabs = app.stack(true);
        groupStrip.addView(groupTabs);
        root.addView(groupStrip);
        app.gap(root, 8);

        TextView groupNote = app.label("", 12, app.MUTE, false);
        groupNote.setFontFeatureSettings("tnum");
        root.addView(groupNote);
        app.gap(root, 8);

        ScrollView scroll = ChatSheets.cappedScroll(app, 0.46f);
        LinearLayout list = app.stack(false);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -2));

        Runnable[] paint = {null};
        paint[0] = () -> {
            groupTabs.removeAllViews();
            list.removeAllViews();
            if (groups == null || groups.length() == 0) {
                groupStrip.setVisibility(View.GONE);
                groupNote.setText("当前授权没有可用分组，请刷新或重新登录。");
                return;
            }
            String q = filter[0];
            boolean searching = !q.isEmpty();
            groupStrip.setVisibility(searching ? View.GONE : View.VISIBLE);
            if (!searching) {
                if (pickedGroup[0] >= groups.length()) pickedGroup[0] = 0;
                for (int i = 0; i < groups.length(); i++) {
                    int idx = i;
                    JSONObject g = groups.optJSONObject(i);
                    if (g == null) continue;
                    boolean active = i == pickedGroup[0];
                    LinearLayout chip = app.stack(true);
                    chip.setPadding(app.dp(12), app.dp(7), app.dp(12), app.dp(7));
                    app.tapCard(chip, active ? app.ACCENT : app.PAPER_ALT, 16, active ? 0 : app.LINE_SOFT, () -> {
                        pickedGroup[0] = idx;
                        Motion.tick(chip);
                        paint[0].run();
                    });
                    String label = g.optString("name") + " · " + rateText(g.opt("rate_multiplier"));
                    TextView tv = app.single(label, 12.5f, active ? app.ON_ACCENT : app.INK);
                    tv.setFontFeatureSettings("tnum");
                    chip.addView(tv);
                    groupTabs.addView(chip);
                    if (i + 1 < groups.length()) app.place(groupTabs, new Space(app), 8, 1, 0);
                }
                JSONObject sel = groups.optJSONObject(pickedGroup[0]);
                if (sel == null) return;
                groupNote.setText(groupSummary(sel));
                JSONArray models = sel.optJSONArray("models");
                if (models == null || models.length() == 0) {
                    list.addView(app.label("该分组暂无可用模型。", 13.5f, app.MUTE, false));
                    return;
                }
                for (int j = 0; j < models.length(); j++) {
                    JSONObject m = models.optJSONObject(j);
                    if (m != null) list.addView(modelRow(app, sel, m, false, ref));
                    if (j + 1 < models.length()) app.gap(list, 6);
                }
            } else {
                int hits = 0;
                for (int i = 0; i < groups.length(); i++) {
                    JSONObject g = groups.optJSONObject(i);
                    JSONArray models = g == null ? null : g.optJSONArray("models");
                    if (models == null) continue;
                    for (int j = 0; j < models.length(); j++) {
                        JSONObject m = models.optJSONObject(j);
                        String name = m == null ? "" : m.optString("name");
                        if (!name.toLowerCase(Locale.ROOT).contains(q)) continue;
                        if (hits > 0) app.gap(list, 6);
                        list.addView(modelRow(app, g, m, true, ref));
                        hits++;
                    }
                }
                groupNote.setText(hits > 0 ? "找到 " + hits + " 个模型（同名模型请明确核对所属分组与倍率）" : "没有匹配的模型");
            }
            scroll.scrollTo(0, 0);
        };

        query.addTextChangedListener(Ui.changed(s -> {
            filter[0] = s.trim().toLowerCase(Locale.ROOT);
            clear.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
            paint[0].run();
        }));
        paint[0].run();
        ref[0] = ChatSheets.bottomSheet(app, root);
    }

    private static View modelRow(MainActivity app, JSONObject group, JSONObject model, boolean showGroup, Dialog[] ref) {
        long gid = group.optLong("id");
        String gname = group.optString("name");
        String mname = model.optString("name");
        boolean current = app.spaces.plaza != null && app.spaces.group == gid
                && mname.equals(app.spaces.active.optString("model"));

        LinearLayout card = app.stack(false);
        card.setPadding(app.dp(13), app.dp(10), app.dp(13), app.dp(10));
        app.tapCard(card, current ? app.ACCENT_SOFT : app.PAPER_ALT, 14, current ? app.BUBBLE_LINE : app.LINE_SOFT, () -> {
            Motion.tap(card);
            String detail = "将进入分组「" + gname + "」（ID #" + gid + "）并选用 " + mname + "。\n"
                    + pricingLine(group, model)
                    + "\n\n不同分组的对话和草稿独立隔离，不转发旧组历史；当前官方接入仅支持纯文本。";
            PortaDialog.confirm(app, "确认进入该分组并对话？", detail, "确认进入", "取消", false, true, () -> {
                try {
                    app.official.select(gid, mname);
                    if (ref[0] != null) ref[0].dismiss();
                } catch (Exception e) {
                    app.toast("所选分组或模型已失效，请刷新目录后重选。");
                }
            }, null);
        });

        LinearLayout top = app.stack(true);
        TextView title = app.single(mname, 14.5f, current ? app.ACCENT : app.INK);
        app.place(top, title, 0, -2, 1);
        if (current) top.addView(app.badge("当前", app.ACCENT, app.SURFACE));
        else if (showGroup) top.addView(app.badge(gname, app.COPPER, app.COPPER_SOFT));
        card.addView(top);
        app.gap(card, 4);
        TextView price = app.label(pricingLine(group, model), 12, app.MUTE, false);
        price.setFontFeatureSettings("tnum");
        price.setMaxLines(2);
        price.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(price);
        return card;
    }

    private static String groupSummary(JSONObject g) {
        StringBuilder sb = new StringBuilder();
        sb.append("分组 #").append(g.optLong("id")).append(" · ").append(g.optString("name"));
        sb.append(" · 分组倍率 ").append(rateText(g.opt("rate_multiplier")));
        if (!g.isNull("user_rate_multiplier") && g.has("user_rate_multiplier"))
            sb.append(" · 个人倍率 ").append(rateText(g.opt("user_rate_multiplier")));
        return sb.toString();
    }

    private static String pricingLine(JSONObject g, JSONObject m) {
        // 站点按实际调用定价，固定售价绝不与分组倍率相乘。
        if (!m.isNull("fixed_sale_rate") && m.has("fixed_sale_rate"))
            return "固定售价 " + fmtNum(m.opt("fixed_sale_rate")) + "（不叠加分组倍率）";
        StringBuilder sb = new StringBuilder("分组倍率 ").append(rateText(g.opt("rate_multiplier")));
        if (!g.isNull("user_rate_multiplier") && g.has("user_rate_multiplier"))
            sb.append(" · 个人倍率 ").append(rateText(g.opt("user_rate_multiplier")));
        if (!m.isNull("rate_multiplier") && m.has("rate_multiplier"))
            sb.append(" · 模型倍率 ").append(rateText(m.opt("rate_multiplier")));
        else sb.append(" · 模型倍率未标明");
        return sb.toString();
    }

    private static String rateText(Object raw) {
        if (!(raw instanceof Number)) return "未知";
        double v = ((Number) raw).doubleValue();
        if (!Double.isFinite(v)) return "未知";
        return fmtNum(raw) + "×";
    }

    private static String fmtNum(Object raw) {
        if (!(raw instanceof Number)) return "—";
        double v = ((Number) raw).doubleValue();
        if (v == 0) return "0";
        if (v == Math.rint(v)) return String.valueOf((long) v);
        return String.format(Locale.US, "%.4f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}
