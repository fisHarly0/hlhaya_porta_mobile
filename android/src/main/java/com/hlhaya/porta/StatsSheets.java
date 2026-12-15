package com.hlhaya.porta;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** 365 天本机活动统计面板、JSON 导出与日/月 USD 本机预算控制。 */
final class StatsSheets {
    private static final int[] RANGES = {7, 30, 90, 365};

    static String budgetBadge(JSONObject state) {
        JSONObject lim = state == null ? null : state.optJSONObject("limits");
        if (lim == null) return "预算未启用";
        long d = lim.optLong("daily", 0), m = lim.optLong("monthly", 0);
        if (d <= 0 && m <= 0) return "预算未启用";
        StringBuilder sb = new StringBuilder();
        if (d > 0) sb.append("日 $").append(fmtUsd(d / 1e9));
        if (m > 0) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append("月 $").append(fmtUsd(m / 1e9));
        }
        return sb.toString();
    }

    static String quickSummary(MainActivity app) {
        try {
            JSONObject report = app.library().activity(30);
            JSONObject total = report.optJSONObject("total");
            long att = total == null ? 0 : total.optLong("attempts", 0);
            if (att <= 0) return "近 30 天暂无本机请求明细（支持 1–365 天统计与 JSON 导出）";
            StringBuilder sb = new StringBuilder();
            sb.append("近 30 天 ").append(num(att)).append(" 次请求");
            if (total.has("successRatio"))
                sb.append(" · 成功率 ").append(pct(total.optDouble("successRatio")));
            if (total.has("estimatedUSD"))
                sb.append(" · 估算 $").append(fmtUsd(total.optDouble("estimatedUSD")));
            return sb.toString();
        } catch (Exception e) {
            return "支持 1–365 天请求耗时、缓存命中、模型分布与 JSON 导出";
        }
    }

    static void openActivity(MainActivity app) {
        final MobileLibrary lib;
        try { lib = app.library(); lib.check(); }
        catch (Exception e) { app.toast("当前状态无法查看活动统计，请稍后重试。"); return; }

        LinearLayout root = ChatSheets.sheetBox(app);
        final Dialog[] ref = {null};
        final int[] days = {30};
        final JSONObject[] current = {null};

        LinearLayout bar = app.stack(true);
        app.place(bar, app.medallion("chart", app.ACCENT, app.ACCENT_SOFT, 34, 17), 34, 34, 0);
        LinearLayout head = app.stack(false);
        head.setPadding(app.dp(10), 0, app.dp(6), 0);
        head.addView(app.single("本机 365 天活动统计", 16.5f, app.INK));
        head.addView(app.label("台北日历 · 缺失不补零 · 临时对话不落账", 11.5f, app.MUTE, false));
        app.place(bar, head, 0, -2, 1);
        app.place(bar, app.action("cross", "关闭", app.MUTE, 18, () -> { if (ref[0] != null) ref[0].dismiss(); }), 42, 42, 0);
        root.addView(bar);
        app.gap(root, 10);

        LinearLayout seg = app.stack(true);
        seg.setBackground(app.card(app.dark ? app.PAPER : app.PAPER_ALT, 18, app.LINE_SOFT));
        app.pad(seg, 4, 4);
        TextView[] tabs = new TextView[RANGES.length];
        root.addView(seg);
        app.gap(root, 10);

        ScrollView scroll = ChatSheets.cappedScroll(app, 0.56f);
        LinearLayout content = app.stack(false);
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -2));

        app.gap(root, 10);
        LinearLayout foot = app.stack(true);
        TextView copyBtn = app.centered("复制摘要", 14, app.INK, true);
        copyBtn.setMinHeight(app.dp(44));
        app.tapCard(copyBtn, app.PAPER_ALT, 22, app.LINE, () -> {
            if (current[0] == null) return;
            String text = plainSummary(current[0], days[0]);
            app.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Porta", text));
            app.toast("已复制近 " + days[0] + " 天统计摘要");
        });
        app.place(foot, copyBtn, 0, 44, 1);
        app.place(foot, new Space(app), 10, 1, 0);
        TextView exportBtn = app.centered("导出 JSON 报告", 14, app.ON_ACCENT, true);
        exportBtn.setMinHeight(app.dp(44));
        app.tapCard(exportBtn, app.ACCENT, 22, 0, () -> {
            if (current[0] == null) return;
            final JSONObject snap = current[0];
            final int range = days[0];
            PortaDialog.confirm(app, "导出近 " + range + " 天本地统计？",
                    "将保存为明文 JSON（含日期、模型请求次数、耗时、缓存覆盖与本机估算费用），不包含对话正文或密钥。",
                    "选择保存位置", "取消", false, true, () -> {
                        try {
                            byte[] raw = snap.toString(2).getBytes(StandardCharsets.UTF_8);
                            if (ref[0] != null) ref[0].dismiss();
                            app.files.saveBytes("Porta-Activity-" + range + "d-" + System.currentTimeMillis() + ".json",
                                    "application/json", raw, "已导出本地活动统计 JSON。");
                        } catch (Exception ex) { app.toast("生成统计文件失败。"); }
                    }, null);
        });
        app.place(foot, exportBtn, 0, 44, 1.35f);
        root.addView(foot);

        Runnable[] render = {null};
        for (int i = 0; i < RANGES.length; i++) {
            int idx = i;
            tabs[i] = app.centered(RANGES[i] + " 天", 13.5f, app.INK, true);
            app.place(seg, tabs[i], 0, 36, 1);
            app.tap(tabs[i], Color.TRANSPARENT, 14, () -> {
                days[0] = RANGES[idx];
                Motion.tick(tabs[idx]);
                render[0].run();
            });
        }

        render[0] = () -> {
            for (int i = 0; i < RANGES.length; i++) {
                boolean active = days[0] == RANGES[i];
                tabs[i].setTextColor(active ? app.ON_ACCENT : app.INK);
                tabs[i].setBackground(app.card(active ? app.ACCENT : Color.TRANSPARENT, 14, 0));
            }
            content.removeAllViews();
            try {
                JSONObject report = app.library().activity(days[0]);
                current[0] = report;
                paintReport(app, content, report, days[0]);
                scroll.scrollTo(0, 0);
            } catch (Exception e) {
                content.addView(app.label("空间状态已更新，请关闭后重新打开。", 13.5f, app.RED, false));
            }
        };
        render[0].run();
        ref[0] = ChatSheets.bottomSheet(app, root);
    }

    private static void paintReport(Ui u, LinearLayout host, JSONObject report, int days) {
        JSONObject total = report.optJSONObject("total");
        long att = total == null ? 0 : total.optLong("attempts", 0);
        if (att == 0) {
            LinearLayout empty = u.stack(false);
            empty.setBackground(u.card(u.PAPER_ALT, 16, u.LINE_SOFT));
            empty.setPadding(u.dp(16), u.dp(18), u.dp(16), u.dp(18));
            empty.addView(u.label("近 " + days + " 天暂无记录", 15, u.INK, true));
            u.gap(empty, 5);
            empty.addView(u.label("发送对话后将在此统计首字耗时、总耗时、缓存命中与本机估算费用。已设单价的模型才会累计估值。", 12.5f, u.MUTE, false));
            host.addView(empty);
            return;
        }

        LinearLayout row1 = u.stack(true);
        kpi(u, row1, "请求与成功率", num(att) + " 次",
                total.has("successRatio") ? "成功 " + pct(total.optDouble("successRatio")) : "无成功数据", true);
        kpi(u, row1, "本机估算费用",
                total.has("estimatedUSD") ? "$" + fmtUsd(total.optDouble("estimatedUSD")) : "未计价",
                "已计价 " + total.optLong("priced", 0) + " / " + total.optLong("sent", 0) + " 次", false);
        host.addView(row1);
        u.gap(host, 8);

        LinearLayout row2 = u.stack(true);
        long withIn = total.optLong("withInput", 0), withOut = total.optLong("withOutput", 0);
        String tokVal = (withIn > 0 ? shortNum(total.optLong("input")) : "—") + " / "
                + (withOut > 0 ? shortNum(total.optLong("output")) : "—");
        String cacheSub = total.has("cacheRatio") ? "缓存命中 " + pct(total.optDouble("cacheRatio"))
                : "缓存覆盖 " + total.optLong("withCache", 0) + " 次";
        kpi(u, row2, "输入 / 输出 Tokens", tokVal, cacheSub, true);
        String ttft = total.has("averageFirstMs") ? fmtMs(total.optDouble("averageFirstMs")) : "—";
        String dur = total.has("averageMs") ? fmtMs(total.optDouble("averageMs")) : "—";
        kpi(u, row2, "平均首字 / 总耗时", ttft + " / " + dur,
                "首字覆盖 " + total.optLong("firstCount", 0) + " 次", false);
        host.addView(row2);
        u.gap(host, 10);

        LinearLayout outcomes = u.stack(false);
        outcomes.setBackground(u.card(u.PAPER_ALT, 14, u.LINE_SOFT));
        outcomes.setPadding(u.dp(13), u.dp(10), u.dp(13), u.dp(10));
        TextView outLine = u.label(String.format(Locale.US,
                "完成 %d  ·  失败 %d  ·  中断 %d  ·  取消 %d  ·  可能计费 %d",
                total.optLong("completed"), total.optLong("failed"), total.optLong("interrupted"),
                total.optLong("cancelled"), total.optLong("possiblyBilled")), 12.5f, u.MUTE, false);
        outLine.setFontFeatureSettings("tnum");
        outcomes.addView(outLine);
        host.addView(outcomes);

        JSONObject models = report.optJSONObject("models");
        if (models != null && models.length() > 0) {
            u.gap(host, 14);
            host.addView(u.label("按模型分布", 13.5f, u.MUTE, true));
            u.gap(host, 6);
            List<Map.Entry<String, JSONObject>> list = new ArrayList<>();
            for (Iterator<String> it = models.keys(); it.hasNext(); ) {
                String k = it.next();
                JSONObject obj = models.optJSONObject(k);
                if (obj != null) list.add(new AbstractMap.SimpleEntry<>(k, obj));
            }
            list.sort((a, b) -> Long.compare(b.getValue().optLong("attempts"), a.getValue().optLong("attempts")));
            for (int i = 0; i < list.size(); i++) {
                String name = list.get(i).getKey().isEmpty() ? "其他聚合模型" : list.get(i).getKey();
                JSONObject m = list.get(i).getValue();
                LinearLayout card = u.stack(false);
                card.setBackground(u.card(u.PAPER_ALT, 14, u.LINE_SOFT));
                card.setPadding(u.dp(13), u.dp(10), u.dp(13), u.dp(10));
                LinearLayout top = u.stack(true);
                u.place(top, u.single(name, 14, u.INK), 0, -2, 1);
                String right = m.has("estimatedUSD") ? "$" + fmtUsd(m.optDouble("estimatedUSD")) : m.optLong("attempts") + " 次";
                TextView badge = u.label(right, 13, m.has("estimatedUSD") ? u.COPPER : u.ACCENT, true);
                badge.setFontFeatureSettings("tnum");
                badge.setPadding(u.dp(8), 0, 0, 0);
                top.addView(badge);
                card.addView(top);
                u.gap(card, 4);
                StringBuilder meta = new StringBuilder();
                meta.append(num(m.optLong("attempts"))).append(" 次");
                if (m.has("successRatio")) meta.append(" · 成功 ").append(pct(m.optDouble("successRatio")));
                if (m.has("averageFirstMs")) meta.append(" · 首字 ").append(fmtMs(m.optDouble("averageFirstMs")));
                if (m.optLong("withInput") > 0 || m.optLong("withOutput") > 0)
                    meta.append(" · ").append(shortNum(m.optLong("input"))).append("↑/").append(shortNum(m.optLong("output"))).append("↓");
                if (m.has("cacheRatio")) meta.append(" · 缓存 ").append(pct(m.optDouble("cacheRatio")));
                TextView sub = u.label(meta.toString(), 12, u.MUTE, false);
                sub.setFontFeatureSettings("tnum");
                card.addView(sub);
                host.addView(card);
                if (i + 1 < list.size()) u.gap(host, 6);
            }
        }

        JSONArray dayRows = report.optJSONArray("days");
        List<JSONObject> activeDays = new ArrayList<>();
        if (dayRows != null) {
            for (int i = dayRows.length() - 1; i >= 0 && activeDays.size() < 10; i--) {
                JSONObject d = dayRows.optJSONObject(i);
                if (d != null && d.optLong("attempts", 0) > 0) activeDays.add(d);
            }
        }
        if (!activeDays.isEmpty()) {
            u.gap(host, 14);
            host.addView(u.label("最近活跃日期（最多显示 10 天）", 13.5f, u.MUTE, true));
            u.gap(host, 6);
            LinearLayout box = u.stack(false);
            box.setBackground(u.card(u.PAPER_ALT, 14, u.LINE_SOFT));
            box.setPadding(u.dp(13), u.dp(8), u.dp(13), u.dp(8));
            for (int i = 0; i < activeDays.size(); i++) {
                JSONObject d = activeDays.get(i);
                LinearLayout line = u.stack(true);
                line.setPadding(0, u.dp(5), 0, u.dp(5));
                TextView dt = u.label(d.optString("date"), 12.5f, u.INK, true);
                dt.setTypeface(Typeface.MONOSPACE);
                u.place(line, dt, 0, -2, 1);
                String val = d.optLong("attempts") + " 次" + (d.has("estimatedUSD") ? "  ·  $" + fmtUsd(d.optDouble("estimatedUSD")) : "");
                TextView st = u.label(val, 12.5f, u.MUTE, false);
                st.setFontFeatureSettings("tnum");
                line.addView(st);
                box.addView(line);
                if (i + 1 < activeDays.size()) u.line(box);
            }
            host.addView(box);
        }
        u.gap(host, 8);
    }

    static void openBudgets(MainActivity app, Runnable onSaved) {
        try { app.library().check(); }
        catch (Exception e) { app.toast("请先等待当前请求完成。"); return; }

        JSONObject lim = app.state == null ? null : app.state.optJSONObject("limits");
        double curDaily = lim == null ? 0 : lim.optLong("daily", 0) / 1e9;
        double curMonthly = lim == null ? 0 : lim.optLong("monthly", 0) / 1e9;

        LinearLayout root = ChatSheets.sheetBox(app);
        final Dialog[] ref = {null};

        LinearLayout bar = app.stack(true);
        app.place(bar, app.medallion("shield", app.COPPER, app.COPPER_SOFT, 34, 17), 34, 34, 0);
        LinearLayout head = app.stack(false);
        head.setPadding(app.dp(10), 0, app.dp(6), 0);
        head.addView(app.single("本机费用预算控制", 16.5f, app.INK));
        head.addView(app.label("按本机估算累计在下一次发送前拦截（默认关闭）", 12, app.MUTE, false));
        app.place(bar, head, 0, -2, 1);
        app.place(bar, app.action("cross", "关闭", app.MUTE, 18, () -> { if (ref[0] != null) ref[0].dismiss(); }), 42, 42, 0);
        root.addView(bar);
        app.gap(root, 12);

        LinearLayout info = app.stack(false);
        info.setBackground(app.card(app.COPPER_SOFT, 14, app.LINE_SOFT));
        info.setPadding(app.dp(13), uPad(app, 10), app.dp(13), uPad(app, 10));
        info.addView(app.label("设为 0 表示关闭该周期限制。启用后，临时对话、未设单价的模型或本期含未知费用的请求将暂停发送；可随时将预算设为 0 或补充单价恢复。本机估值不能替代站点账单。",
                12.5f, app.INK_BODY, false));

        ScrollView sc = ChatSheets.cappedScroll(app, 0.58f);
        LinearLayout form = app.stack(false);
        form.addView(info);
        EditText dailyEdit = numField(app, form, "每日预算上限（USD，0 为关闭）", curDaily > 0 ? trimNum(curDaily) : "0");
        EditText monthEdit = numField(app, form, "每月预算上限（USD，0 为关闭）", curMonthly > 0 ? trimNum(curMonthly) : "0");

        app.gap(form, 12);
        LinearLayout presets = app.stack(true);
        String[] labels = {"全部关闭", "$1 / $10", "$5 / $50", "$20 / $200"};
        double[][] vals = {{0, 0}, {1, 10}, {5, 50}, {20, 200}};
        for (int i = 0; i < labels.length; i++) {
            int idx = i;
            if (i > 0) app.place(presets, new Space(app), 6, 1, 0);
            TextView chip = app.centered(labels[i], 12, app.INK, true);
            chip.setFontFeatureSettings("tnum");
            app.tapCard(chip, app.PAPER_ALT, 14, app.LINE_SOFT, () -> {
                Motion.tick(chip);
                dailyEdit.setText(trimNum(vals[idx][0]));
                monthEdit.setText(trimNum(vals[idx][1]));
            });
            app.place(presets, chip, 0, 34, 1);
        }
        form.addView(presets);

        app.gap(form, 10);
        TextView err = app.label("", 13, app.RED, false);
        err.setVisibility(View.GONE);
        form.addView(err);
        sc.addView(form);
        root.addView(sc, new LinearLayout.LayoutParams(-1, -2));
        app.gap(root, 10);

        root.addView(app.button("保存本机预算", true, () -> {
            try {
                double d = parseUsd(dailyEdit.getText().toString());
                double m = parseUsd(monthEdit.getText().toString());
                app.library().budgets(d, m);
                if (ref[0] != null) ref[0].dismiss();
                app.toast(d == 0 && m == 0 ? "已关闭本机费用预算" : "已保存本机费用预算");
                if (onSaved != null) onSaved.run();
            } catch (Exception e) {
                err.setText("请输入 0 至 1,000,000 之间的有效金额。");
                err.setVisibility(View.VISIBLE);
            }
        }));
        ref[0] = ChatSheets.bottomSheet(app, root);
    }

    private static EditText numField(Ui u, LinearLayout parent, String label, String value) {
        u.gap(parent, 12);
        parent.addView(u.label(label, 13, u.INK, true));
        u.gap(parent, 6);
        EditText e = new EditText(u);
        e.setSingleLine(true);
        e.setSaveEnabled(false);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setFontFeatureSettings("tnum");
        e.setTextSize(15); e.setTextColor(u.INK); e.setHintTextColor(u.MUTE);
        e.setBackground(u.card(u.dark ? u.PAPER : u.PAPER_ALT, 14, u.LINE));
        e.setMinHeight(u.dp(46)); u.pad(e, 14, 8);
        e.setOnFocusChangeListener((v, has) -> e.setBackground(u.card(u.dark ? u.PAPER : u.SURFACE, 14, has ? u.ACCENT : u.LINE)));
        e.setText(value);
        parent.addView(e);
        return e;
    }

    private static void kpi(Ui u, LinearLayout row, String title, String value, String sub, boolean first) {
        if (!first) u.place(row, new Space(u), 8, 1, 0);
        LinearLayout card = u.stack(false);
        card.setBackground(u.card(u.PAPER_ALT, 14, u.LINE_SOFT));
        card.setPadding(u.dp(12), u.dp(10), u.dp(12), u.dp(10));
        card.addView(u.label(title, 11.5f, u.MUTE, false));
        u.gap(card, 4);
        TextView v = u.single(value, 15.5f, u.INK);
        v.setFontFeatureSettings("tnum");
        card.addView(v);
        u.gap(card, 3);
        TextView s = u.single(sub, 11.5f, u.FAINT);
        s.setTypeface(Typeface.DEFAULT);
        s.setFontFeatureSettings("tnum");
        card.addView(s);
        u.place(row, card, 0, -2, 1);
    }

    private static String plainSummary(JSONObject report, int days) {
        JSONObject t = report.optJSONObject("total");
        if (t == null || t.optLong("attempts") == 0) return "Porta 近 " + days + " 天暂无本地活动记录。";
        StringBuilder sb = new StringBuilder("Porta 本地活动统计（近 " + days + " 天 · Asia/Taipei）\n");
        sb.append("请求: ").append(num(t.optLong("attempts"))).append(" 次（完成 ")
                .append(t.optLong("completed")).append(" / 失败 ").append(t.optLong("failed"))
                .append(" / 中断 ").append(t.optLong("interrupted")).append(" / 取消 ")
                .append(t.optLong("cancelled")).append("）\n");
        if (t.optLong("withInput") > 0 || t.optLong("withOutput") > 0)
            sb.append("Tokens: 输入 ").append(num(t.optLong("input"))).append(" / 输出 ").append(num(t.optLong("output"))).append("\n");
        if (t.has("cacheRatio")) sb.append("缓存命中率: ").append(pct(t.optDouble("cacheRatio"))).append("\n");
        if (t.has("averageFirstMs")) sb.append("平均首字耗时: ").append(fmtMs(t.optDouble("averageFirstMs"))).append("\n");
        if (t.has("estimatedUSD")) sb.append("本机估算费用: $").append(fmtUsd(t.optDouble("estimatedUSD"))).append(" USD\n");
        return sb.toString().trim();
    }

    private static double parseUsd(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) return 0;
        double v = Double.parseDouble(s);
        if (!Double.isFinite(v) || v < 0 || v > 1000000) throw new IllegalArgumentException();
        return v;
    }
    private static String trimNum(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.4f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
    private static String fmtUsd(double v) {
        if (v > 0 && v < 0.0001) return "<0.0001";
        return String.format(Locale.US, v != 0 && v < 1 ? "%.4f" : "%,.2f", v);
    }
    private static String fmtMs(double ms) {
        return ms >= 1000 ? String.format(Locale.US, "%.1fs", ms / 1000.0) : Math.round(ms) + "ms";
    }
    private static String pct(double r) { return String.format(Locale.US, "%.1f%%", r * 100.0); }
    private static String num(long n) { return String.format(Locale.US, "%,d", n); }
    private static String shortNum(long n) {
        if (n >= 1_000_000) return String.format(Locale.US, "%.1fM", n / 1e6);
        if (n >= 10_000) return String.format(Locale.US, "%.1fK", n / 1e3);
        return num(n);
    }
    private static int uPad(Ui u, int dp) { return u.dp(dp); }
}
