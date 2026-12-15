package com.hlhaya.porta;

import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputFilter;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.Locale;

final class ChatPage {
    private final Ui u;
    private final EditText input;
    private LinearLayout holder;
    private static final int MAX_CHARS = 8000;
    private static final String[] TITLES = {"写点东西","总结内容","找找灵感","翻译文字"};
    private static final String[] SUBS = {"起草与润色","提炼核心要点","发散创意方向","自然地道互译"};
    private static final String[] PROMPTS = {"帮我写一段","请帮我总结下面这段内容，提炼出要点。\n",
            "围绕这个主题，给我几个不同的创意方向。\n","请把下面的文字翻译成自然的中文。\n"};
    private static final String[] ICONS = {"pen","summary","spark","translate"};
    private static final boolean[] WARM = {false,true,true,false};

    private final Opening opening;
    private final ChatFiles files;

    ChatPage(Ui ui,Opening first,ChatFiles files) {
        this.files=files;
        opening = first;
        u = ui;
        input = new EditText(ui);
    }

    LinearLayout bar(String model, Runnable drawer, Runnable select, Runnable create) {
        return bar(model, false, drawer, select, create);
    }

    LinearLayout bar(String model, boolean linked, Runnable drawer, Runnable select, Runnable create) {
        LinearLayout wrap = u.stack(false);
        LinearLayout bar = u.stack(true);
        bar.setPadding(u.dp(8),u.dp(6),u.dp(8),u.dp(4));
        u.place(bar,u.action("menu","历史对话",drawer),48,48,0);

        FrameLayout pickerHit = new Motion.Pressable(u);
        pickerHit.setContentDescription("选择模型");
        u.tap(pickerHit,Color.TRANSPARENT,24,select);
        LinearLayout pill = u.stack(true);
        pill.setBackground(u.card(u.PAPER_ALT,19,u.LINE_SOFT));
        pill.setPadding(u.dp(12),u.dp(7),u.dp(10),u.dp(7));
        View dot = new View(u);
        int dotColor = linked ? u.COPPER : !model.isEmpty() ? u.ACCENT : u.FAINT;
        dot.setBackground(u.card(dotColor,4,0));
        u.place(pill,dot,7,7,0);
        u.place(pill,new Space(u),7,1,0);
        TextView title = u.single(model.isEmpty() ? "Porta" : model,15.5f,u.INK);
        int maxW = Math.max(u.dp(68),Math.min(u.dp(186),u.getResources().getDisplayMetrics().widthPixels-u.dp(184)));
        title.setMaxWidth(maxW);
        u.place(pill,title,-2,-2,0);
        u.place(pill,new Space(u),5,1,0);
        u.place(pill,u.symbol("down",u.MUTE),13,13,0);
        pickerHit.addView(pill,new FrameLayout.LayoutParams(-2,u.dp(36),Gravity.CENTER));

        u.place(bar,new Space(u),0,1,1);
        u.place(bar,pickerHit,-2,48,0);
        u.place(bar,new Space(u),0,1,1);
        u.place(bar,u.action("new","新建对话",create),48,48,0);
        wrap.addView(bar);

        if(u instanceof MainActivity && workspace!=null) {
            String projName = WorkspaceSheets.currentProjectName((MainActivity)u);
            if(!projName.isEmpty()) {
                LinearLayout strip = u.stack(true);
                strip.setPadding(u.dp(14),u.dp(5),u.dp(14),u.dp(6));
                LinearLayout chip = u.stack(true);
                chip.setPadding(u.dp(10),u.dp(5),u.dp(10),u.dp(5));
                u.tapCard(chip,u.ACCENT_SOFT,12,u.BUBBLE_LINE,()->{ Motion.tick(chip); workspace.run(); });
                u.place(chip,u.symbol("folder",u.ACCENT),14,14,0);
                u.place(chip,new Space(u),6,1,0);
                TextView pLabel = u.single("项目 · "+projName,12.5f,u.ACCENT);
                u.place(chip,pLabel,0,-2,1);
                u.place(chip,u.symbol("next",u.ACCENT),13,13,0);
                strip.addView(chip,new LinearLayout.LayoutParams(-1,-2));
                wrap.addView(strip);
            }
        }
        if (opening!=null) opening.reveal(wrap,985,-7);
        return wrap;
    }

    private void suggest(int index) {
        if (!input.isEnabled()) return;
        String current = input.getText().toString();
        for (String existing : PROMPTS) {
            if (current.startsWith(existing)) {
                input.getText().replace(0,existing.length(),PROMPTS[index]);
                focusComposerEnd();
                return;
            }
        }
        input.getText().insert(0,PROMPTS[index]);
        focusComposerEnd();
    }

    private void focusComposerEnd() {
        input.setSelection(input.length());
        input.requestFocus();
        input.post(() -> {
            if (input.isAttachedToWindow() && input.hasFocus())
                u.getSystemService(InputMethodManager.class).showSoftInput(input,InputMethodManager.SHOW_IMPLICIT);
        });
    }

    private View shortcut(int index) {
        boolean warm = WARM[index];
        int tint = warm ? u.COPPER : u.ACCENT;
        int well = warm ? u.COPPER_SOFT : u.ACCENT_SOFT;
        FrameLayout wrap = new Motion.Pressable(u);
        LinearLayout card = u.stack(true);
        u.tapCard(card,u.dark ? u.PAPER_ALT : u.SURFACE,16,u.dark ? u.LINE : u.LINE_SOFT,() -> suggest(index));
        card.setPadding(u.dp(12),u.dp(12),u.dp(12),u.dp(12));
        card.setMinimumHeight(u.dp(62));
        u.place(card,u.medallion(ICONS[index],tint,well,34,17),34,34,0);
        LinearLayout copy = u.stack(false);
        copy.setPadding(u.dp(10),0,0,0);
        copy.addView(u.single(TITLES[index],14.5f,u.INK));
        u.gap(copy,2);
        TextView sub = u.single(SUBS[index],11.5f,u.MUTE);
        sub.setTypeface(Typeface.DEFAULT);
        copy.addView(sub);
        u.place(card,copy,0,-2,1);
        wrap.addView(card,new FrameLayout.LayoutParams(-1,-2));
        if (opening!=null) opening.reveal(wrap,1270+index*42,12);
        return wrap;
    }

    void welcome(LinearLayout page) {
        page.setGravity(Gravity.CENTER);
        PortaMark.Home mark = new PortaMark.Home(u);
        u.place(page,mark,66,66,0);
        if (opening!=null) opening.logoTarget(mark);
        u.gap(page,18);
        TextView title = u.centered("今天想聊点什么？",24,u.INK,true);
        title.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        title.setLetterSpacing(-0.01f);
        page.addView(title);
        if (opening!=null) opening.reveal(title,1180,11);
        u.gap(page,13);
        View ornament = new View(u);
        ornament.setBackground(u.card(u.COPPER,2,0));
        ornament.setAlpha(0.55f);
        u.place(page,ornament,26,2,0);
        if (opening!=null) opening.reveal(ornament,1225,6);
        u.gap(page,24);

        int gridWidth = Math.min(u.dp(344),u.getResources().getDisplayMetrics().widthPixels-u.dp(38));
        LinearLayout grid = u.stack(false);
        for(int i=0;i<4;i+=2) {
            LinearLayout row = u.stack(true);
            u.place(row,shortcut(i),0,-2,1);
            u.place(row,new Space(u),10,1,0);
            u.place(row,shortcut(i+1),0,-2,1);
            grid.addView(row);
            if(i==0) u.gap(grid,10);
        }
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(gridWidth,-2);
        glp.gravity = Gravity.CENTER_HORIZONTAL;
        page.addView(grid,glp);
        u.gap(page,40);
    }

    LinearLayout tempBar(String model,Runnable exit) {
        LinearLayout wrap=u.stack(false);
        LinearLayout bar=u.stack(true);
        bar.setPadding(u.dp(12),u.dp(7),u.dp(12),u.dp(7));
        LinearLayout pill=u.stack(true);
        pill.setBackground(u.card(u.COPPER_SOFT,16,u.dark?u.LINE:u.LINE_SOFT));
        pill.setPadding(u.dp(10),u.dp(6),u.dp(11),u.dp(6));
        View dot=new View(u);
        dot.setBackground(u.card(u.COPPER,4,0));
        u.place(pill,dot,7,7,0);
        u.place(pill,new Space(u),7,1,0);
        pill.addView(u.single("临时对话 · 不留记录",13,u.COPPER));
        u.place(bar,pill,-2,34,0);
        TextView m=u.single(model.isEmpty()?"":model,12.5f,u.MUTE);
        m.setTypeface(Typeface.DEFAULT);
        m.setPadding(u.dp(10),0,u.dp(8),0);
        u.place(bar,m,0,-2,1);
        TextView end=u.centered("结束",13.5f,u.ACCENT,true);
        end.setContentDescription("结束临时对话");
        end.setPadding(u.dp(14),u.dp(7),u.dp(14),u.dp(7));
        u.tapCard(end,u.ACCENT_SOFT,17,u.BUBBLE_LINE,()->{ Motion.tap(end); exit.run(); });
        u.place(bar,end,-2,34,0);
        wrap.addView(bar);
        u.line(wrap);
        return wrap;
    }

    Runnable temporary, dictate, document, context, workspace;
    private Runnable lastSubmit;
    private LinearLayout photos;
    private void showPhoto(PhotoAttachment photo) { photo.show(u,photos,files::clearPhoto); }
    private void tools() {
        ActionSheet menu=new ActionSheet(u,"添加到消息","图片、文档摘录、语音与对话设置");
        menu.add("image","添加图片","长边最多 1600 像素 · 需要支持图片的模型",
                u.COPPER,u.COPPER_SOFT,u.INK,()->files.picture(input,this::showPhoto));
        if(dictate!=null) menu.add("mic","语音听写","系统识别生成待确认草稿（可能联网）",
                u.COPPER,u.COPPER_SOFT,u.INK,dictate);
        menu.add("file","导入文档选段","TXT / Markdown / DOCX / 代码 · 分页选段插入",
                u.ACCENT,u.ACCENT_SOFT,u.INK,document!=null?document:()->files.insert(input));
        if(context!=null) menu.add("layers","上下文范围","查看发送轮次、短摘、逐轮标记与 64 轮开关",
                u.ACCENT,u.ACCENT_SOFT,u.INK,context);
        if(workspace!=null) menu.add("folder","项目与记忆","管理项目设定、显式记忆与 PORTA3 加密快照",
                u.ACCENT,u.ACCENT_SOFT,u.INK,workspace);
        menu.add("expand","全屏长文输入","切换至宽阔独立编辑页，支持大段排版与快捷发送",
                u.ACCENT,u.ACCENT_SOFT,u.INK,()->ComposerSheet.open(u,input,temporary!=null,document,dictate,lastSubmit));
        if(temporary!=null) menu.add("chat","临时对话","不存本机历史，服务方仍可能留存及计费",
                u.COPPER,u.COPPER_SOFT,u.INK,temporary);
        menu.divider();
        menu.section("快速起草");
        for(int i=0;i<TITLES.length;i++) {
            int item=i;
            boolean warm=WARM[i];
            menu.add(ICONS[i],TITLES[i],SUBS[i],
                    warm?u.COPPER:u.ACCENT,warm?u.COPPER_SOFT:u.ACCENT_SOFT,u.INK,()->suggest(item));
        }
        menu.show();
    }

    View noticeCard(String text,Runnable dismiss) {
        LinearLayout card=u.stack(true);
        card.setBackground(u.card(u.RED_SOFT,16,u.RED_LINE));
        card.setPadding(u.dp(12),u.dp(8),u.dp(4),u.dp(8));
        u.place(card,u.symbol("alert",u.RED),18,18,0);
        TextView t=u.label(text,13.5f,u.RED,false);
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        t.setPadding(u.dp(10),0,u.dp(4),0);
        u.place(card,t,0,-2,1);
        u.place(card,u.action("cross","关闭提示",u.RED,16,()->{ card.setVisibility(View.GONE); dismiss.run(); }),36,36,0);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.setMargins(u.dp(14),u.dp(4),u.dp(14),u.dp(4));
        card.setLayoutParams(lp);
        return card;
    }

    void detach(LinearLayout screen) { screen.removeView(holder); }

    EditText composer(LinearLayout screen,String draft,boolean busy,Runnable submit) {
        lastSubmit = submit;
        holder = u.stack(false);
        holder.setClipToPadding(false);
        holder.setClipChildren(false);
        holder.setPadding(u.dp(14),u.dp(6),u.dp(14),u.dp(12));

        photos=u.stack(true);
        photos.setVisibility(View.GONE);
        holder.addView(photos);
        if(!busy && files.photo!=null) showPhoto(files.photo);

        LinearLayout shell = u.stack(false);
        int shellBg = busy ? u.PAPER_ALT : u.SURFACE;
        shell.setBackground(u.card(shellBg,22,busy ? u.LINE_SOFT : u.LINE));
        u.softShadow(shell,busy ? 0 : 1.5f);
        shell.setPadding(u.dp(6),u.dp(4),u.dp(6),u.dp(5));

        LinearLayout inputRow = u.stack(true);
        inputRow.setGravity(Gravity.TOP);
        inputRow.setPadding(u.dp(10),u.dp(4),u.dp(4),u.dp(2));

        input.setBackground(null);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE |
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setTextSize(16);
        input.setLineSpacing(u.dp(3.5f),1f);
        input.setTextColor(u.INK);
        input.setHighlightColor(u.dark ? 0x553ae8a5 : 0x3d0e6b47);
        input.setHintTextColor(u.MUTE);
        input.setHint(busy?"正在生成回复…":"给 Porta 发消息");
        input.setMaxLines(4);
        input.setMinHeight(u.dp(38));
        input.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        input.setSaveEnabled(false);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI |
                android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN);
        input.setOnKeyListener((v,key,event)->{
            if(key!=KeyEvent.KEYCODE_ENTER || !event.isCtrlPressed() || busy) return false;
            if(event.getAction()==KeyEvent.ACTION_DOWN && event.getRepeatCount()==0 && input.isEnabled())
                submit.run();
            return true;
        });
        if(temporary==null) {
            input.setImeOptions(input.getImeOptions() | android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        }
        input.setContentDescription("消息内容");
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_CHARS)});
        input.setEnabled(!busy);
        input.setPadding(0,u.dp(6),u.dp(4),u.dp(4));
        input.setOnFocusChangeListener((v,has)->{
            if(!busy) shell.setBackground(u.card(u.SURFACE,22,has ? u.ACCENT : u.LINE));
        });
        u.place(inputRow,input,0,-2,1);

        Runnable openFull = () -> ComposerSheet.open(u,input,temporary!=null,document,dictate,submit);
        FrameLayout expandHit = new Motion.Pressable(u);
        FrameLayout expandWell = new FrameLayout(u);
        expandWell.setBackground(u.card(u.ACCENT_SOFT,14,u.BUBBLE_LINE));
        expandWell.addView(u.symbol("expand",u.ACCENT),
                new FrameLayout.LayoutParams(u.dp(15),u.dp(15),Gravity.CENTER));
        expandHit.addView(expandWell,new FrameLayout.LayoutParams(u.dp(30),u.dp(30),Gravity.CENTER));
        expandHit.setContentDescription("展开全屏输入");
        u.iconTap(expandHit,18,openFull);
        expandHit.setVisibility(View.GONE);
        u.place(inputRow,expandHit,34,36,0);

        if(!busy) {
            inputRow.setOnClickListener(v->u.focusInput(input));
            inputRow.setFocusable(false);
            inputRow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        shell.addView(inputRow);

        LinearLayout actionBar = u.stack(true);
        actionBar.setPadding(u.dp(2),u.dp(2),u.dp(2),0);

        FrameLayout plus = new Motion.Pressable(u);
        FrameLayout plusWell = new FrameLayout(u);
        plusWell.setBackground(u.card(u.PAPER_ALT,18,0));
        plusWell.addView(u.symbol("add",busy ? u.FAINT : u.ACCENT),
                new FrameLayout.LayoutParams(u.dp(19),u.dp(19),Gravity.CENTER));
        plus.addView(plusWell,new FrameLayout.LayoutParams(u.dp(36),u.dp(36),Gravity.CENTER));
        plus.setContentDescription("写作工具");
        u.iconTap(plus,20,this::tools);
        plus.setEnabled(!busy);
        plus.setAlpha(busy ? .55f : 1f);
        u.place(actionBar,plus,40,40,0);

        TextView metaChip = u.label("",12,u.MUTE,true);
        metaChip.setFontFeatureSettings("tnum");
        metaChip.setPadding(u.dp(10),u.dp(5),u.dp(10),u.dp(5));
        metaChip.setVisibility(View.GONE);
        u.tapCard(metaChip,u.PAPER_ALT,12,u.LINE_SOFT,openFull);
        u.place(actionBar,new Space(u),6,1,0);
        u.place(actionBar,metaChip,-2,-2,0);
        u.place(actionBar,new Space(u),0,1,1);

        FrameLayout hit = new Motion.Pressable(u);
        FrameLayout circle = new FrameLayout(u);
        View activeGlyph = u.symbol(busy ? "stop" : "send",u.ON_ACCENT);
        View idleGlyph = u.symbol("send",u.FAINT);
        circle.addView(idleGlyph,new FrameLayout.LayoutParams(u.dp(19),u.dp(19),Gravity.CENTER));
        circle.addView(activeGlyph,new FrameLayout.LayoutParams(u.dp(19),u.dp(19),Gravity.CENTER));
        hit.addView(circle,new FrameLayout.LayoutParams(u.dp(36),u.dp(36),Gravity.CENTER));
        hit.setContentDescription(busy ? "停止" : "发送");
        u.iconTap(hit,20,submit);
        u.place(actionBar,hit,42,40,0);
        shell.addView(actionBar);

        Runnable syncExpand = () -> {
            String text = input.getText().toString();
            int len = text.length();
            int lines = Math.max(1, input.getLineCount());
            int nl = text.indexOf('\n') >= 0 ? text.split("\n",-1).length : 1;
            int shownLines = Math.max(lines, nl);
            boolean multi = !busy && (shownLines >= 2 || len >= 36);
            expandHit.setVisibility(multi ? View.VISIBLE : View.GONE);
            int g = (multi ? Gravity.TOP : Gravity.CENTER_VERTICAL) | Gravity.START;
            if(input.getGravity() != g) input.setGravity(g);
            if(!busy && (shownLines >= 2 || len >= 120)) {
                metaChip.setVisibility(View.VISIBLE);
                metaChip.setText(len >= 6500
                        ? String.format(Locale.US,"%,d / %,d 字",len,MAX_CHARS)
                        : String.format(Locale.US,"%d 行 · %,d 字 · 全屏",shownLines,len));
                metaChip.setTextColor(len >= 7800 ? u.RED : len >= 7200 ? u.COPPER : u.MUTE);
            } else {
                metaChip.setVisibility(View.GONE);
            }
        };

        input.addTextChangedListener(Ui.changed(text -> {
            syncExpand.run();
            input.post(syncExpand);
            boolean enabled = busy || !text.trim().isEmpty();
            boolean changed = enabled != hit.isEnabled() || !hit.isAttachedToWindow();
            if(changed) {
                circle.setBackground(u.card(enabled ? u.ACCENT : u.SURFACE_HEAD,18,0));
                activeGlyph.setVisibility(enabled ? View.VISIBLE : View.GONE);
                idleGlyph.setVisibility(enabled ? View.GONE : View.VISIBLE);
                if(hit.isAttachedToWindow() && Motion.enabled()) {
                    float size = enabled ? 1f : .94f;
                    circle.animate().scaleX(size).scaleY(size).setDuration(150).start();
                } else {
                    float size = enabled || !Motion.enabled() ? 1f : .94f;
                    circle.setScaleX(size); circle.setScaleY(size);
                }
            }
            hit.setEnabled(enabled);
        }));
        input.setText(busy ? "" : draft);
        input.setSelection(input.length());
        holder.addView(shell,new LinearLayout.LayoutParams(-1,-2));
        screen.addView(holder);
        if (opening!=null) opening.reveal(holder,1080,12);
        return input;
    }
}
