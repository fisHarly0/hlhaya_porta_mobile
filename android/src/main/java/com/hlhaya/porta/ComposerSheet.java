package com.hlhaya.porta;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.Locale;

/** 类似 QQ 的全屏长文输入工作台：支持大段排版、实时行数/字数统计、快捷插入与一键发送。 */
final class ComposerSheet {
    private static final int MAX_CHARS = 8000;

    static void open(Ui u, EditText source, boolean allowPersonalLearning, Runnable onDocument,
                     Runnable onDictate, Runnable onSend) {
        if (source == null || !source.isEnabled()) return;
        LinearLayout root = u.stack(false);
        root.setBackgroundColor(u.PAPER);

        final Dialog[] ref = {null};
        final boolean[] synced = {false};

        EditText editor = new EditText(u);
        Runnable syncBack = () -> {
            if (synced[0]) return;
            synced[0] = true;
            String val = editor.getText().toString();
            int sel = Math.max(0, Math.min(editor.getSelectionEnd(), val.length()));
            if (!val.equals(source.getText().toString())) source.setText(val);
            source.setSelection(sel);
        };

        LinearLayout bar = u.stack(true);
        bar.setBackgroundColor(u.SURFACE_HEAD);
        bar.setPadding(u.dp(8), u.dp(6), u.dp(12), u.dp(6));
        u.place(bar, u.action("down", "收起全屏输入", u.INK, 19, () -> {
            syncBack.run();
            if (ref[0] != null) ref[0].dismiss();
        }), 44, 44, 0);

        LinearLayout head = u.stack(false);
        head.setPadding(u.dp(4), 0, u.dp(8), 0);
        head.addView(u.single("长文输入", 16, u.INK));
        TextView stats = u.label("", 12, u.MUTE, false);
        stats.setFontFeatureSettings("tnum");
        head.addView(stats);
        u.place(bar, head, 0, -2, 1);

        TextView clearBtn = u.centered("清空", 13, u.MUTE, true);
        clearBtn.setPadding(u.dp(12), u.dp(6), u.dp(12), u.dp(6));
        u.tapCard(clearBtn, u.PAPER_ALT, 14, u.LINE_SOFT, () -> {
            String cur = editor.getText().toString();
            if (cur.isEmpty()) return;
            if (cur.length() > 60) {
                PortaDialog.confirm(u, "清空当前草稿？", "已输入 " + cur.length() + " 字，清空后无法撤销。", true, () -> editor.setText(""));
            } else editor.setText("");
        });
        u.place(bar, clearBtn, -2, 34, 0);
        root.addView(bar);
        u.line(root);

        ScrollView scroll = new ScrollView(u);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(true);
        editor.setBackground(null);
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        editor.setTextSize(16.5f);
        editor.setTextColor(u.INK);
        editor.setHintTextColor(u.MUTE);
        editor.setHighlightColor(u.dark ? 0x553ae8a5 : 0x3d0e6b47);
        editor.setHint("在此从容编辑长段内容、粘贴资料或分段提问…");
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setLineSpacing(u.dp(6.5f), 1f);
        editor.setPadding(u.dp(20), u.dp(16), u.dp(20), u.dp(24));
        editor.setSaveEnabled(false);
        editor.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_CHARS)});
        editor.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN
                | (allowPersonalLearning ? 0 : android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING));
        if (!allowPersonalLearning) editor.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        scroll.addView(editor, new FrameLayout.LayoutParams(-1, -1));
        u.place(root, scroll, -1, 0, 1);
        u.line(root);

        LinearLayout foot = u.stack(true);
        foot.setBackgroundColor(u.SURFACE);
        foot.setPadding(u.dp(12), u.dp(8), u.dp(12), u.dp(10));
        if (onDocument != null) {
            TextView docBtn = miniTool(u, "file", "文档", () -> {
                syncBack.run();
                if (ref[0] != null) ref[0].dismiss();
                onDocument.run();
            });
            foot.addView(docBtn);
            u.place(foot, new Space(u), 8, 1, 0);
        }
        if (onDictate != null) {
            TextView micBtn = miniTool(u, "mic", "听写", () -> {
                syncBack.run();
                if (ref[0] != null) ref[0].dismiss();
                onDictate.run();
            });
            foot.addView(micBtn);
            u.place(foot, new Space(u), 8, 1, 0);
        }
        u.place(foot, new Space(u), 0, 1, 1);

        TextView doneBtn = u.centered("收起", 14, u.INK, true);
        doneBtn.setPadding(u.dp(16), u.dp(8), u.dp(16), u.dp(8));
        u.tapCard(doneBtn, u.PAPER_ALT, 20, u.LINE_SOFT, () -> {
            Motion.tick(doneBtn);
            syncBack.run();
            if (ref[0] != null) ref[0].dismiss();
        });
        u.place(foot, doneBtn, -2, 42, 0);
        u.place(foot, new Space(u), 8, 1, 0);

        TextView sendBtn = u.centered("发送", 14.5f, u.ON_ACCENT, true);
        sendBtn.setPadding(u.dp(20), u.dp(8), u.dp(20), u.dp(8));
        u.tapCard(sendBtn, u.ACCENT, 21, 0, () -> {
            if (editor.getText().toString().trim().isEmpty()) { u.toast("请先输入消息。"); return; }
            Motion.tap(sendBtn);
            syncBack.run();
            if (ref[0] != null) ref[0].dismiss();
            if (onSend != null) onSend.run();
        });
        u.place(foot, sendBtn, -2, 42, 0);
        root.addView(foot);

        Runnable updateStats = () -> {
            String t = editor.getText().toString();
            int len = t.length();
            int lines = Math.max(1, editor.getLineCount());
            if (lines == 1 && t.indexOf('\n') >= 0) lines = t.split("\n", -1).length;
            stats.setText(String.format(Locale.US, "%d 行  ·  %,d / %,d 字", lines, len, MAX_CHARS));
            stats.setTextColor(len >= 7800 ? u.RED : len >= 7200 ? u.COPPER : u.MUTE);
            clearBtn.setVisibility(len == 0 ? View.GONE : View.VISIBLE);
            boolean canSend = !t.trim().isEmpty();
            sendBtn.setEnabled(canSend);
            sendBtn.setAlpha(canSend ? 1f : 0.45f);
        };
        editor.addTextChangedListener(Ui.changed(s -> updateStats.run()));
        String initial = source.getText().toString();
        editor.setText(initial);
        int startPos = Math.max(0, Math.min(source.getSelectionEnd(), initial.length()));
        editor.setSelection(startPos);
        editor.post(updateStats);

        Dialog d = new Dialog(u, u.dark ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            if (android.os.Build.VERSION.SDK_INT >= 30) w.setDecorFitsSystemWindows(false);
            w.setBackgroundDrawable(new ColorDrawable(u.PAPER));
            w.setStatusBarColor(u.SURFACE_HEAD);
            w.setNavigationBarColor(u.SURFACE);
            w.getDecorView().setSystemUiVisibility(u.dark ? 0
                    : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        Keyboard.attach(root);
        d.setOnDismissListener(x -> syncBack.run());
        d.show();
        Motion.appear(root, 0, u.dp(20), 200);
        ref[0] = d;
        u.focusInput(editor);
    }

    private static TextView miniTool(Ui u, String icon, String text, Runnable click) {
        TextView t = u.centered(text, 13, u.INK, true);
        t.setPadding(u.dp(12), u.dp(6), u.dp(12), u.dp(6));
        u.tapCard(t, u.PAPER_ALT, 16, u.LINE_SOFT, () -> { Motion.tick(t); click.run(); });
        t.setMinimumHeight(u.dp(36));
        return t;
    }
}
