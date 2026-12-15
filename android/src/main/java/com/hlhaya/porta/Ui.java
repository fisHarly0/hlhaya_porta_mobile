package com.hlhaya.porta;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.InputType;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.function.Consumer;

class Ui extends Activity {
    final RefreshHint refresh=new RefreshHint(this);
    void focusInput(EditText target) {
        target.requestFocus();
        target.post(()->{
            if(target.isAttachedToWindow() && target.hasFocus())
                getSystemService(android.view.inputmethod.InputMethodManager.class)
                        .showSoftInput(target,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        });
    }
    void hideSoftKeys(View anchor) {
        View target = anchor != null ? anchor : getCurrentFocus();
        if (target != null && target.getWindowToken() != null)
            getSystemService(android.view.inputmethod.InputMethodManager.class)
                    .hideSoftInputFromWindow(target.getWindowToken(),0);
    }
    int PAPER, PAPER_ALT, SURFACE, SURFACE_HEAD, INK, INK_BODY, MUTE, FAINT;
    int ICE, LINE, LINE_SOFT, RED, RED_SOFT, RED_LINE;
    int ACCENT, ACCENT_SOFT, ON_ACCENT, COPPER, COPPER_SOFT, BUBBLE, BUBBLE_LINE;
    boolean dark;
    boolean entrance, fullEntrance;
    static final String[] MODES = {"跟随系统","浅色","深色"};

    void appearance(int mode) {
        int mask = android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        dark = mode == 2 || (mode == 0 && (getResources().getConfiguration().uiMode & mask)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES);
        PAPER = dark ? 0xff000000 : 0xfff5f2e9;
        PAPER_ALT = dark ? 0xff03100a : 0xffece8dc;
        SURFACE = dark ? 0xff061a12 : 0xfffaf8f2;
        SURFACE_HEAD = dark ? 0xff09261b : 0xffe3decf;
        INK = dark ? 0xffe6fff2 : 0xff0b1f15;
        INK_BODY = dark ? 0xffc7f0dc : 0xff1c3a2b;
        MUTE = dark ? 0xff68b896 : 0xff3d5e4d;
        FAINT = dark ? 0xff4f9477 : 0xff4d6b5b;
        ICE = dark ? 0xff0a241a : 0xffe6e2d5;
        LINE = dark ? 0xff0e4a33 : 0xffb7c4b4;
        LINE_SOFT = dark ? 0xff083020 : 0xffd6d9cc;
        BUBBLE = dark ? 0xff0a2a1e : 0xffe2ede7;
        BUBBLE_LINE = dark ? 0xff14543d : 0xffc4d9ce;
        RED = dark ? 0xffff6b6b : 0xffb3261e;
        RED_SOFT = dark ? 0xff291010 : 0xfff9e8e6;
        RED_LINE = dark ? 0xff5e2222 : 0xffe4bdb9;
        ACCENT = dark ? 0xff3ae8a5 : 0xff0e6b47;
        ACCENT_SOFT = dark ? 0xff09291d : 0xffe1ede6;
        ON_ACCENT = dark ? 0xff02140c : 0xffffffff;
        COPPER = dark ? 0xffe0a342 : 0xffc07d2a;
        COPPER_SOFT = dark ? 0xff241a0a : 0xfff3e9d8;
        setTheme(dark ? android.R.style.Theme_Material_NoActionBar :
                android.R.style.Theme_Material_Light_NoActionBar);
        getWindow().setStatusBarColor(PAPER);
        getWindow().setNavigationBarColor(PAPER);
        // 使用不透明的窗口底色，避免系统把整扇窗口当作透明图层合成。
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(PAPER));
        getWindow().getDecorView().setSystemUiVisibility(dark ? 0 :
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }

    void toast(String text) { Toast.makeText(this,text,Toast.LENGTH_LONG).show(); }
    int dp(float x) { return Math.round(x * getResources().getDisplayMetrics().density); }
    void pad(View v, int x, int y) { v.setPadding(dp(x), dp(y), dp(x), dp(y)); }
    LinearLayout stack(boolean row) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        if (row) v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }
    void place(LinearLayout p, View v, int w, int h, float weight) {
        p.addView(v, new LinearLayout.LayoutParams(w > 0 ? dp(w) : w, h > 0 ? dp(h) : h, weight));
    }
    void line(LinearLayout p) {
        View v = new View(this); v.setBackgroundColor(LINE_SOFT);
        p.addView(v, new LinearLayout.LayoutParams(-1, 1));
    }
    void insetLine(LinearLayout p, int startDp) {
        View v = new View(this); v.setBackgroundColor(LINE_SOFT);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 1);
        lp.setMarginStart(dp(startDp)); lp.setMarginEnd(dp(14));
        p.addView(v, lp);
    }
    void gap(LinearLayout p, int height) {
        place(p, new Space(this), 1, height, 0);
    }
    TextView label(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        t.setLineSpacing(dp(2.5f), 1);
        return t;
    }
    GradientDrawable shape(int bg, float corner, boolean stroke) {
        return card(bg, corner, stroke ? LINE : 0);
    }
    GradientDrawable card(int bg, float corner, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(corner)); d.setColor(bg);
        if (strokeColor != 0) d.setStroke(dp(1), strokeColor);
        return d;
    }
    GradientDrawable corners(int bg, float tl, float tr, float br, float bl, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        float r1 = dp(tl), r2 = dp(tr), r3 = dp(br), r4 = dp(bl);
        d.setCornerRadii(new float[]{r1,r1, r2,r2, r3,r3, r4,r4});
        d.setColor(bg);
        if (strokeColor != 0) d.setStroke(dp(1), strokeColor);
        return d;
    }
    void softShadow(View v, float elevationDp) {
        v.setElevation(dark ? 0 : dp(elevationDp));
        if (!dark && Build.VERSION.SDK_INT >= 28) {
            v.setOutlineAmbientShadowColor(0x160b1f15);
            v.setOutlineSpotShadowColor(0x240b1f15);
        }
    }
    int rippleColor() { return dark ? 0x263ae8a5 : 0x1a0e6b47; }
    void tap(View t, int bg, float corner, Runnable fn) {
        tapCard(t, bg, corner, 0, fn);
    }
    void tapCard(View t, int bg, float corner, int strokeColor, Runnable fn) {
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor()),
                card(bg, corner, strokeColor), card(Color.WHITE, corner, 0)));
        t.setFocusable(true);
        t.setOnClickListener(v -> fn.run());
    }
    LinearLayout panelCard(LinearLayout parent) {
        LinearLayout box = stack(false);
        box.setBackground(card(dark ? PAPER_ALT : SURFACE, 18, dark ? LINE : LINE_SOFT));
        box.setClipToOutline(true);
        parent.addView(box, new LinearLayout.LayoutParams(-1, -2));
        return box;
    }
    FrameLayout medallion(String icon, int tint, int fill, int boxDp, int iconDp) {
        FrameLayout box = new FrameLayout(this);
        box.setBackground(card(fill, Math.round(boxDp * 0.34f), 0));
        box.addView(symbol(icon, tint), new FrameLayout.LayoutParams(dp(iconDp), dp(iconDp), Gravity.CENTER));
        return box;
    }
    TextView badge(String text, int fg, int bg) {
        TextView t = single(text, 11.5f, fg);
        t.setBackground(card(bg, 10, 0));
        t.setPadding(dp(8), dp(3), dp(8), dp(3));
        return t;
    }
    TextView button(String text, boolean filled, Runnable fn) {
        TextView t = label(text, 15, filled ? ON_ACCENT : INK, true);
        t.setMinHeight(dp(48)); t.setGravity(Gravity.CENTER);
        tapCard(t, filled ? ACCENT : PAPER_ALT, 24, filled ? 0 : LINE, () -> { Motion.tap(t); fn.run(); });
        pad(t, 16, 8);
        return t;
    }
    /** 自定义编辑感开关行，替代系统早期样式 Switch，保留精确文本节点供无障碍与测试定位。 */
    LinearLayout toggleRow(String title, String subtitle, boolean initial, Consumer<Boolean> onChange) {
        final boolean[] checked = {initial};
        LinearLayout row = stack(true);
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(16), dp(12), dp(14), dp(12));

        LinearLayout copy = stack(false);
        copy.addView(label(title, 15.5f, INK, false));
        if (subtitle != null && !subtitle.isEmpty()) {
            gap(copy, 3);
            copy.addView(label(subtitle, 12.5f, MUTE, false));
        }
        place(row, copy, 0, -2, 1);
        place(row, new Space(this), 12, 1, 0);

        FrameLayout track = new FrameLayout(this);
        View thumb = new View(this);
        int travel = dp(20);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.START | Gravity.CENTER_VERTICAL);
        tlp.setMarginStart(dp(3));
        track.addView(thumb, tlp);
        place(row, track, 48, 28, 0);

        Runnable paintState = () -> {
            boolean on = checked[0];
            track.setBackground(card(on ? ACCENT : SURFACE_HEAD, 14, on ? 0 : LINE));
            thumb.setBackground(card(on ? ON_ACCENT : SURFACE, 11, on ? 0 : LINE));
            float dest = on ? travel : 0;
            if (thumb.isAttachedToWindow() && Motion.enabled())
                thumb.animate().translationX(dest).setDuration(155).setInterpolator(Motion.EASE).start();
            else thumb.setTranslationX(dest);
            row.setSelected(on);
        };
        paintState.run();
        tap(row, Color.TRANSPARENT, 14, () -> {
            checked[0] = !checked[0];
            Motion.tick(row);
            paintState.run();
            onChange.accept(checked[0]);
        });
        return row;
    }
    EditText field(LinearLayout page, String title, String hint, String text, boolean secret) {
        gap(page, 16);
        page.addView(label(title, 13.5f, INK, true));
        gap(page, 7);
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | (secret ? InputType.TYPE_TEXT_VARIATION_PASSWORD :
                InputType.TYPE_TEXT_VARIATION_URI) | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setSaveEnabled(false);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        e.setTextSize(15); e.setTextColor(INK); e.setHintTextColor(MUTE);
        e.setBackground(card(dark ? PAPER : PAPER_ALT, 14, LINE)); e.setMinHeight(dp(50)); pad(e, 14, 8);
        e.setOnFocusChangeListener((v, has) -> e.setBackground(card(dark ? PAPER : SURFACE, 14, has ? ACCENT : LINE)));
        e.setText(text); e.setHint(hint);
        e.setContentDescription(title);
        page.addView(e);
        return e;
    }

    TextView centered(String s, float size, int color, boolean bold) {
        TextView t = label(s,size,color,bold);
        t.setGravity(Gravity.CENTER); return t;
    }
    TextView single(String s, float size, int color) {
        TextView v = label(s,size,color,true); v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END); return v;
    }

    View symbol(String kind, int color) {
        return new Glyph(this,kind,color);
    }

    void iconTap(FrameLayout hit,int corner,Runnable click) {
        tap(hit,Color.TRANSPARENT,corner,()->{
            View icon=hit.getChildAt(0);
            if(icon instanceof Glyph && "copy".equals(((Glyph)icon).name)) Motion.confirm(hit);
            else Motion.tick(hit);
            click.run();
            if(icon instanceof Glyph) ((Glyph)icon).confirmCopy(ACCENT);
        });
    }

    View action(String kind, String name, Runnable click) {
        return action(kind, name, INK, 21, click);
    }
    View action(String kind, String name, int color, int sizeDp, Runnable click) {
        FrameLayout hit = new Motion.Pressable(this);
        hit.addView(symbol(kind,color), new FrameLayout.LayoutParams(dp(sizeDp),dp(sizeDp),Gravity.CENTER));
        hit.setContentDescription(name);
        iconTap(hit,24,click);
        return hit;
    }

    LinearLayout option(String icon, String title, int color, Runnable click) {
        LinearLayout row = stack(true);
        tap(row, Color.TRANSPARENT,14,() -> { Motion.tick(row); click.run(); });
        row.setMinimumHeight(dp(52));
        pad(row,12,8);
        place(row,symbol(icon,color),20,20,0);
        TextView text = label(title,15.5f,color,false);
        text.setPadding(dp(14),0,0,0);
        place(row,text,0,-2,1);
        return row;
    }

    void modePicker(LinearLayout page,int current,java.util.function.IntConsumer select) {
        LinearLayout modes=stack(true);
        modes.setBackground(card(dark ? PAPER : PAPER_ALT,22,LINE_SOFT));
        pad(modes,4,4);
        for(int i=0;i<MODES.length;i++) {
            int index=i;
            boolean selected=current==i;
            TextView label=centered(MODES[i],14,selected?ON_ACCENT:INK,true);
            label.setSelected(selected);
            tap(label,selected?ACCENT:Color.TRANSPARENT,18,()->{ Motion.tick(label); select.accept(index); });
            place(modes,label,0,42,1);
        }
        page.addView(modes);
    }

    void heading(LinearLayout p, String title) {
        TextView t = label(title,12.5f,MUTE,true);
        t.setPadding(dp(14),dp(14),dp(12),dp(6));
        p.addView(t);
    }

    static android.text.TextWatcher changed(Consumer<String> change) {
        return new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) { }
            public void onTextChanged(CharSequence s,int start,int before,int count) { }
            public void afterTextChanged(android.text.Editable s) { change.accept(s.toString()); }
        };
    }
}
