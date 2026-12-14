package com.hlhaya.porta;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.text.InputType;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;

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
    int PAPER, INK, MUTE, ICE, SURFACE, LINE, RED, ACCENT, ON_ACCENT, BUBBLE;
    boolean dark;
    boolean entrance;
    static final String[] MODES = {"跟随系统","浅色","深色"};

    void appearance(int mode) {
        int mask = android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        dark = mode == 2 || (mode == 0 && (getResources().getConfiguration().uiMode & mask)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES);
        PAPER = dark ? 0xff141b1b : 0xfffaf9f5;
        SURFACE = dark ? 0xff202a29 : 0xffffffff;
        INK = dark ? 0xfff1f3ed : 0xff1c2928;
        MUTE = dark ? 0xffabbcb6 : 0xff646f6c;
        ICE = dark ? 0xff273331 : 0xffeeefe9;
        LINE = dark ? 0xff3c4a47 : 0xffe1e3dc;
        BUBBLE = dark ? 0xff23433d : 0xffe3efe9;
        RED = dark ? 0xffff9c94 : 0xffa83933;
        ACCENT = dark ? 0xff85d6be : 0xff146859;
        ON_ACCENT = dark ? 0xff0f2923 : 0xffffffff;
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
        View v = new View(this); v.setBackgroundColor(LINE);
        p.addView(v, new LinearLayout.LayoutParams(-1, 1));
    }
    void gap(LinearLayout p, int height) {
        place(p, new Space(this), 1, height, 0);
    }
    TextView label(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        t.setLineSpacing(dp(2), 1);
        return t;
    }
    GradientDrawable shape(int bg, int corner, boolean stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(corner)); d.setColor(bg);
        if (stroke) d.setStroke(dp(1), LINE);
        return d;
    }
    void tap(View t, int bg, int corner, Runnable fn) {
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(dark ? 0x31ffffff : 0x20146859),
                shape(bg, corner, false), shape(Color.WHITE, corner, false)));
        t.setFocusable(true);
        t.setOnClickListener(v -> fn.run());
    }
    TextView button(String text, boolean filled, Runnable fn) {
        TextView t = label(text, 15, filled ? ON_ACCENT : INK, true);
        t.setMinHeight(dp(48)); t.setGravity(Gravity.CENTER);
        tap(t, filled ? ACCENT : ICE, 24, fn);
        pad(t, 12, 8);
        return t;
    }
    EditText field(LinearLayout page, String title, String hint, String text, boolean secret) {
        gap(page, 17);
        page.addView(label(title, 14, INK, true));
        gap(page, 7);
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | (secret ? InputType.TYPE_TEXT_VARIATION_PASSWORD :
                InputType.TYPE_TEXT_VARIATION_URI) | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setSaveEnabled(false);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        e.setTextSize(15); e.setTextColor(INK); e.setHintTextColor(MUTE);
        e.setBackground(shape(SURFACE, 12, true)); e.setMinHeight(dp(52)); pad(e, 14, 8);
        e.setText(text); e.setHint(hint);
        e.setContentDescription(title);
        page.addView(e);
        return e;
    }

    TextView centered(String s, int size, int color, boolean bold) {
        TextView t = label(s,size,color,bold);
        t.setGravity(Gravity.CENTER); return t;
    }
    TextView single(String s, int size, int color) {
        TextView v = label(s,size,color,true); v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END); return v;
    }

    View symbol(String kind, int color) {
        return new Glyph(this,kind,color);
    }

    void iconTap(FrameLayout hit,int corner,Runnable click) {
        tap(hit,Color.TRANSPARENT,corner,()->{
            click.run();
            View icon=hit.getChildAt(0);
            if(icon instanceof Glyph) ((Glyph)icon).confirmCopy(ACCENT);
        });
    }

    View action(String kind, String name, Runnable click) {
        FrameLayout hit = new Motion.Pressable(this);
        hit.addView(symbol(kind,INK), new FrameLayout.LayoutParams(dp(23),dp(23),Gravity.CENTER));
        hit.setContentDescription(name);
        iconTap(hit,24,click);
        return hit;
    }

    LinearLayout option(String icon, String title, int color, Runnable click) {
        LinearLayout row = stack(true);
        tap(row, Color.TRANSPARENT,14,click);
        row.setMinimumHeight(dp(52));
        pad(row,12,8);
        place(row,symbol(icon,color),21,21,0);
        TextView text = label(title,16,color,false);
        text.setPadding(dp(14),0,0,0);
        place(row,text,0,-2,1);
        return row;
    }

    void modePicker(LinearLayout page,int current,java.util.function.IntConsumer select) {
        LinearLayout modes=stack(true);
        modes.setBackground(shape(ICE,22,false));
        pad(modes,4,4);
        for(int i=0;i<MODES.length;i++) {
            int index=i;
            boolean selected=current==i;
            TextView label=centered(MODES[i],14,selected?ON_ACCENT:INK,true);
            label.setSelected(selected);
            tap(label,selected?ACCENT:Color.TRANSPARENT,22,()->select.accept(index));
            place(modes,label,0,44,1);
        }
        page.addView(modes);
    }

    void heading(LinearLayout p, String title) {
        TextView t = label(title,13,MUTE,false);
        pad(t,12,10);
        p.addView(t);
    }

    static android.text.TextWatcher changed(java.util.function.Consumer<String> change) {
        return new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) { }
            public void onTextChanged(CharSequence s,int start,int before,int count) { }
            public void afterTextChanged(android.text.Editable s) { change.accept(s.toString()); }
        };
    }
}
