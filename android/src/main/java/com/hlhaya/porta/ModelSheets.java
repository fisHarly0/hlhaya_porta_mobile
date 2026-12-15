package com.hlhaya.porta;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import org.json.JSONObject;

/** 自定义服务模型的显式协议方言（Chat / DeepSeek / Responses / Anthropic / Gemini）与本机单价配置。 */
final class ModelSheets {
    private static final ModelProfile.Protocol[] PROTOS = {
            ModelProfile.Protocol.CHAT, ModelProfile.Protocol.DEEPSEEK, ModelProfile.Protocol.RESPONSES,
            ModelProfile.Protocol.ANTHROPIC, ModelProfile.Protocol.GEMINI
    };
    private static final String[] PROTO_NAMES = {"Chat（默认）", "DeepSeek", "Responses", "Anthropic", "Gemini"};
    private static final int[] CTX_KIB = {16, 32, 64, 96};
    private static final String[] EFFORTS = {"", "low", "medium", "high"};
    private static final String[] EFFORT_NAMES = {"默认", "low", "medium", "high"};

    static String summary(MainActivity app, String model) {
        if (model == null || model.trim().isEmpty()) return "填写或选择模型 ID 后，可配置请求协议与本机估算单价。";
        String id = model.trim();
        try {
            ModelProfile p = ModelProfile.read(app.state == null ? null : app.state.optJSONObject("profiles"), id);
            StringBuilder sb = new StringBuilder();
            sb.append("协议 ").append(protoLabel(p.protocol)).append("  ·  上下文 ").append(p.contextBytes / 1024).append(" KiB");
            if (p.maxOutput > 0) sb.append("  ·  输出上限 ").append(p.maxOutput);
            if (!p.effort.isEmpty()) sb.append("  ·  强度 ").append(p.effort);
            JSONObject prices = app.state == null ? null : app.state.optJSONObject("prices");
            JSONObject row = prices == null ? null : prices.optJSONObject(id);
            if (row != null) {
                sb.append("\n单价：输入 $").append(trimNum(row.optDouble("input")))
                        .append(" / 输出 $").append(trimNum(row.optDouble("output"))).append(" 每百万 Tokens");
            } else {
                sb.append("\n本机单价：未设置（开启本机预算前需补充单价）");
            }
            return sb.toString();
        } catch (Exception e) {
            return "默认协议 OpenAI Chat · 96 KiB";
        }
    }

    static String protoBadge(MainActivity app, String model) {
        if (model == null || model.trim().isEmpty()) return "Chat";
        try {
            ModelProfile p = ModelProfile.read(app.state == null ? null : app.state.optJSONObject("profiles"), model.trim());
            return protoLabel(p.protocol);
        } catch (Exception e) { return "Chat"; }
    }

    static void open(MainActivity app, String rawModel, Runnable onSaved) {
        if (app.spaces.linked()) {
            app.toast("官方空间由站点路由控制，仅自定义服务支持协议配置。");
            return;
        }
        String model = rawModel == null ? "" : rawModel.trim();
        if (!Relay.validModel(model)) {
            app.toast("请先填写有效的模型 ID。");
            return;
        }
        final ModelProfile initial;
        try { initial = app.library().profile(model); }
        catch (Exception e) { app.toast("当前状态无法修改模型协议，请稍后重试。"); return; }

        JSONObject prices = app.state == null ? null : app.state.optJSONObject("prices");
        JSONObject curPrice = prices == null ? null : prices.optJSONObject(model);

        LinearLayout root = ChatSheets.sheetBox(app);
        final Dialog[] ref = {null};
        final ModelProfile.Protocol[] selected = {initial.protocol};
        final int[] ctxBytes = {initial.contextBytes};
        final String[] effort = {initial.effort};

        LinearLayout bar = app.stack(true);
        app.place(bar, app.medallion("sliders", app.ACCENT, app.ACCENT_SOFT, 34, 17), 34, 34, 0);
        LinearLayout head = app.stack(false);
        head.setPadding(app.dp(10), 0, app.dp(6), 0);
        head.addView(app.single("模型协议与单价", 16.5f, app.INK));
        TextView mSub = app.single(model, 12, app.ACCENT);
        mSub.setTypeface(Typeface.MONOSPACE);
        head.addView(mSub);
        app.place(bar, head, 0, -2, 1);
        app.place(bar, app.action("cross", "关闭", app.MUTE, 18, () -> { if (ref[0] != null) ref[0].dismiss(); }), 42, 42, 0);
        root.addView(bar);
        app.gap(root, 10);

        ScrollView scroll = ChatSheets.cappedScroll(app, 0.64f);
        LinearLayout body = app.stack(false);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -2));

        body.addView(app.label("请求协议方言", 13, app.INK, true));
        app.gap(body, 6);
        TextView[] protoChips = new TextView[PROTOS.length];
        LinearLayout pRow1 = app.stack(true), pRow2 = app.stack(true);
        for (int i = 0; i < PROTOS.length; i++) {
            TextView chip = app.centered(PROTO_NAMES[i], 13, app.INK, true);
            protoChips[i] = chip;
            LinearLayout target = i < 3 ? pRow1 : pRow2;
            if ((i < 3 && i > 0) || i > 3) app.place(target, new Space(app), 6, 1, 0);
            app.place(target, chip, 0, 38, 1);
        }
        body.addView(pRow1);
        app.gap(body, 6);
        body.addView(pRow2);
        app.gap(body, 8);

        TextView protoHint = app.label("", 12, app.MUTE, false);
        protoHint.setBackground(app.card(app.PAPER_ALT, 12, app.LINE_SOFT));
        app.pad(protoHint, 12, 9);
        body.addView(protoHint);

        app.gap(body, 11);
        body.addView(app.label("上下文正文预算上限", 13, app.INK, true));
        app.gap(body, 6);
        LinearLayout ctxRow = app.stack(true);
        TextView[] ctxChips = new TextView[CTX_KIB.length];
        for (int i = 0; i < CTX_KIB.length; i++) {
            if (i > 0) app.place(ctxRow, new Space(app), 6, 1, 0);
            TextView c = app.centered(CTX_KIB[i] + " KiB", 12.5f, app.INK, true);
            c.setFontFeatureSettings("tnum");
            ctxChips[i] = c;
            app.place(ctxRow, c, 0, 36, 1);
        }
        body.addView(ctxRow);

        app.gap(body, 11);
        TextView outLabel = app.label("最大输出 Tokens（0 为服务端默认）", 13, app.INK, true);
        body.addView(outLabel);
        app.gap(body, 6);
        EditText maxOutEdit = numInput(app, initial.maxOutput == 0 ? "0" : String.valueOf(initial.maxOutput), false);
        body.addView(maxOutEdit);

        LinearLayout effortWrap = app.stack(false);
        app.gap(effortWrap, 11);
        effortWrap.addView(app.label("推理强度（仅 Responses 协议）", 13, app.INK, true));
        app.gap(effortWrap, 6);
        LinearLayout effortRow = app.stack(true);
        TextView[] effortChips = new TextView[EFFORTS.length];
        for (int i = 0; i < EFFORTS.length; i++) {
            if (i > 0) app.place(effortRow, new Space(app), 6, 1, 0);
            TextView c = app.centered(EFFORT_NAMES[i], 12.5f, app.INK, true);
            effortChips[i] = c;
            app.place(effortRow, c, 0, 36, 1);
        }
        effortWrap.addView(effortRow);
        body.addView(effortWrap);

        app.gap(body, 12);
        app.line(body);
        app.gap(body, 11);
        body.addView(app.label("本机估算单价（USD / 百万 Tokens，可选）", 13, app.INK, true));
        app.gap(body, 4);
        body.addView(app.label("仅用于本机费用估值与预算拦截，忽略阶梯和缓存折扣，不追溯改价。", 12, app.MUTE, false));
        app.gap(body, 8);
        LinearLayout priceRow = app.stack(true);
        LinearLayout inCol = app.stack(false), outCol = app.stack(false);
        inCol.addView(app.label("输入 ($/M)", 12, app.MUTE, true));
        app.gap(inCol, 4);
        EditText inPrice = numInput(app, curPrice == null ? "" : trimNum(curPrice.optDouble("input")), true);
        inPrice.setHint("如 2.5");
        inCol.addView(inPrice);
        outCol.addView(app.label("输出 ($/M)", 12, app.MUTE, true));
        app.gap(outCol, 4);
        EditText outPrice = numInput(app, curPrice == null ? "" : trimNum(curPrice.optDouble("output")), true);
        outPrice.setHint("如 10");
        outCol.addView(outPrice);
        app.place(priceRow, inCol, 0, -2, 1);
        app.place(priceRow, new Space(app), 10, 1, 0);
        app.place(priceRow, outCol, 0, -2, 1);
        body.addView(priceRow);

        app.gap(body, 10);
        TextView err = app.label("", 13, app.RED, false);
        err.setVisibility(View.GONE);
        body.addView(err);
        app.gap(body, 8);

        Runnable[] sync = {null};
        sync[0] = () -> {
            ModelProfile.Protocol cur = selected[0];
            for (int i = 0; i < PROTOS.length; i++) {
                boolean on = PROTOS[i] == cur;
                protoChips[i].setTextColor(on ? app.ON_ACCENT : app.INK);
                protoChips[i].setBackground(app.card(on ? app.ACCENT : app.PAPER_ALT, 14, on ? 0 : app.LINE_SOFT));
            }
            protoHint.setText(protoHintText(cur, model));
            outLabel.setText(cur == ModelProfile.Protocol.ANTHROPIC
                    ? "最大输出 Tokens（Anthropic 必填，1–65536）"
                    : "最大输出 Tokens（0 为服务端默认，最大 65536）");
            effortWrap.setVisibility(cur == ModelProfile.Protocol.RESPONSES ? View.VISIBLE : View.GONE);
            for (int i = 0; i < CTX_KIB.length; i++) {
                boolean on = ctxBytes[0] == CTX_KIB[i] * 1024;
                ctxChips[i].setTextColor(on ? app.ON_ACCENT : app.INK);
                ctxChips[i].setBackground(app.card(on ? app.ACCENT : app.PAPER_ALT, 13, on ? 0 : app.LINE_SOFT));
            }
            for (int i = 0; i < EFFORTS.length; i++) {
                boolean on = EFFORTS[i].equals(effort[0]);
                effortChips[i].setTextColor(on ? app.ON_ACCENT : app.INK);
                effortChips[i].setBackground(app.card(on ? app.ACCENT : app.PAPER_ALT, 13, on ? 0 : app.LINE_SOFT));
            }
        };

        for (int i = 0; i < PROTOS.length; i++) {
            int idx = i;
            app.tap(protoChips[i], Color.TRANSPARENT, 14, () -> {
                selected[0] = PROTOS[idx];
                if (selected[0] != ModelProfile.Protocol.RESPONSES) effort[0] = "";
                if (selected[0] == ModelProfile.Protocol.ANTHROPIC) {
                    String s = maxOutEdit.getText().toString().trim();
                    if (s.isEmpty() || "0".equals(s)) maxOutEdit.setText("4096");
                }
                err.setVisibility(View.GONE);
                Motion.tick(protoChips[idx]);
                sync[0].run();
            });
        }
        for (int i = 0; i < CTX_KIB.length; i++) {
            int idx = i;
            app.tap(ctxChips[i], Color.TRANSPARENT, 13, () -> {
                ctxBytes[0] = CTX_KIB[idx] * 1024;
                Motion.tick(ctxChips[idx]);
                sync[0].run();
            });
        }
        for (int i = 0; i < EFFORTS.length; i++) {
            int idx = i;
            app.tap(effortChips[i], Color.TRANSPARENT, 13, () -> {
                effort[0] = EFFORTS[idx];
                Motion.tick(effortChips[idx]);
                sync[0].run();
            });
        }
        sync[0].run();

        app.gap(root, 10);
        LinearLayout foot = app.stack(true);
        TextView resetBtn = app.centered("恢复默认", 14, app.INK, true);
        app.tapCard(resetBtn, app.PAPER_ALT, 22, app.LINE, () -> {
            try {
                app.library().profile(model, null);
                if (ref[0] != null) ref[0].dismiss();
                app.toast("已恢复默认 OpenAI Chat 协议");
                if (onSaved != null) onSaved.run();
            } catch (Exception e) {
                err.setText("无法重置协议，请检查服务状态。");
                err.setVisibility(View.VISIBLE);
            }
        });
        app.place(foot, resetBtn, 0, 44, 1);
        app.place(foot, new Space(app), 10, 1, 0);
        TextView saveBtn = app.centered("保存配置", 14, app.ON_ACCENT, true);
        app.tapCard(saveBtn, app.ACCENT, 22, 0, () -> {
            try {
                if (selected[0] == ModelProfile.Protocol.GEMINI && !model.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,159}")) {
                    err.setText("Gemini 协议要求模型 ID 不含路径斜杠或特殊字符。");
                    err.setVisibility(View.VISIBLE);
                    return;
                }
                String rawOut = maxOutEdit.getText().toString().trim();
                int maxOut = rawOut.isEmpty() ? 0 : Integer.parseInt(rawOut);
                String ef = selected[0] == ModelProfile.Protocol.RESPONSES ? effort[0] : "";
                ModelProfile next = new ModelProfile(selected[0], ctxBytes[0], maxOut, ef);
                String rawIn = inPrice.getText().toString().trim(), rawOutP = outPrice.getText().toString().trim();
                boolean setPrice = !rawIn.isEmpty() || !rawOutP.isEmpty();
                double pIn = 0, pOut = 0;
                if (setPrice) {
                    if (rawIn.isEmpty() || rawOutP.isEmpty()) {
                        err.setText("设置本机单价时，输入与输出单价请同时填写（可填 0）。");
                        err.setVisibility(View.VISIBLE);
                        return;
                    }
                    pIn = Double.parseDouble(rawIn);
                    pOut = Double.parseDouble(rawOutP);
                }
                MobileLibrary lib = app.library();
                lib.profile(model, next);
                if (setPrice) lib.price(model, pIn, pOut);
                if (ref[0] != null) ref[0].dismiss();
                app.toast("已保存 " + model + " 的协议与单价配置");
                if (onSaved != null) onSaved.run();
            } catch (Exception e) {
                err.setText(selected[0] == ModelProfile.Protocol.ANTHROPIC
                        ? "请核对参数：Anthropic 必须填写 1–65536 的最大输出 Tokens，单价需在 0–1,000,000 之间。"
                        : "请核对数值范围：最大输出 0–65536，单价 0–1,000,000。");
                err.setVisibility(View.VISIBLE);
            }
        });
        app.place(foot, saveBtn, 0, 44, 1.35f);
        root.addView(foot);
        ref[0] = ChatSheets.bottomSheet(app, root);
    }

    private static EditText numInput(Ui u, String initial, boolean decimal) {
        EditText e = new EditText(u);
        e.setSingleLine(true); e.setSaveEnabled(false);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | (decimal ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0));
        e.setFontFeatureSettings("tnum");
        e.setTextSize(14.5f); e.setTextColor(u.INK); e.setHintTextColor(u.MUTE);
        e.setBackground(u.card(u.dark ? u.PAPER : u.PAPER_ALT, 13, u.LINE));
        e.setMinHeight(u.dp(44)); u.pad(e, 12, 8);
        e.setOnFocusChangeListener((v, has) -> e.setBackground(u.card(u.dark ? u.PAPER : u.SURFACE, 13, has ? u.ACCENT : u.LINE)));
        e.setText(initial);
        return e;
    }

    private static String protoLabel(ModelProfile.Protocol p) {
        for (int i = 0; i < PROTOS.length; i++) if (PROTOS[i] == p) return PROTO_NAMES[i];
        return "Chat（默认）";
    }

    private static String protoHintText(ModelProfile.Protocol p, String model) {
        switch (p) {
            case DEEPSEEK: return "沿用 /chat/completions 并在流式模式请求用量明细。仅支持纯文本，不做自动降级。";
            case RESPONSES: return "发送至 /responses（store=false），可选推理强度。仅支持纯文本，不做自动降级。";
            case ANTHROPIC: return "发送至 /messages（x-api-key + anthropic-version），必填最大输出量。仅支持纯文本。";
            case GEMINI:
                boolean ok = model.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,159}");
                return (ok ? "" : "警告：当前模型 ID 包含路径字符，Gemini 协议会拒绝发送。\n")
                        + "发送至 /v1beta/models/<id>（x-goog-api-key）。仅支持纯文本，不做自动降级。";
            default: return "默认兼容 OpenAI Chat Completions 协议，保留图片发送支持。";
        }
    }

    private static String trimNum(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.4f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}
