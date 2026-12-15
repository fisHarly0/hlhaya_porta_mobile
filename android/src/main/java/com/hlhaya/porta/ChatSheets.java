package com.hlhaya.porta;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import java.util.function.IntSupplier;

/** 对话扩展交互面板：上下文窗口预览与长上下文开关、回答版本与重生成、语音/文档分页选段预览。 */
final class ChatSheets {

    static Dialog bottomSheet(Ui u,View body) {
        Dialog d=new Dialog(u);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setCancelable(true); d.setCanceledOnTouchOutside(true);
        FrameLayout wrap=new FrameLayout(u);
        wrap.setPadding(u.dp(8),u.dp(12),u.dp(8),u.dp(10));
        wrap.addView(body,new FrameLayout.LayoutParams(-1,-2));
        d.setContentView(wrap);
        Window w=d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.BOTTOM);
        w.setDimAmount(u.dark ? .54f : .30f); w.setWindowAnimations(0);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        w.setLayout(Math.min(u.dp(540),u.getResources().getDisplayMetrics().widthPixels),-2);
        d.show(); Motion.appear(wrap,0,u.dp(24),210);
        return d;
    }

    static ScrollView cappedScroll(Ui u,float ratio) {
        int cap=Math.round(u.getResources().getDisplayMetrics().heightPixels * ratio);
        ScrollView s=new ScrollView(u) {
            @Override protected void onMeasure(int w,int h) { super.onMeasure(w,MeasureSpec.makeMeasureSpec(cap,MeasureSpec.AT_MOST)); }
        };
        s.setVerticalScrollBarEnabled(false);
        return s;
    }

    static LinearLayout sheetBox(Ui u) {
        LinearLayout root=u.stack(false);
        root.setBackground(u.card(u.SURFACE,26,u.dark?u.LINE:u.LINE_SOFT));
        u.softShadow(root,6); root.setPadding(u.dp(16),u.dp(10),u.dp(16),u.dp(16));
        View handle=new View(u); handle.setBackground(u.card(u.LINE,2,0));
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(u.dp(36),u.dp(4));
        hp.gravity=Gravity.CENTER_HORIZONTAL; hp.bottomMargin=u.dp(8);
        root.addView(handle,hp);
        return root;
    }

    static void context(Ui u,ChatContext.Control control,String prompt) {
        final ChatContext[] state={null};
        final ChatPlan[] plan={null};
        final MainActivity app=u instanceof MainActivity ? (MainActivity)u : null;
        final boolean ordinary=app!=null && app.normal==null && app.position<app.book.size();
        try {
            state[0]=control.preview(prompt);
            if(ordinary) plan[0]=app.library().preview(prompt);
        } catch(Exception e) { u.toast("开始对话后可查看上下文范围（归档项目不可预览）。"); return; }

        LinearLayout root=sheetBox(u);
        final Dialog[] ref={null};

        LinearLayout bar=u.stack(true);
        u.place(bar,u.medallion("layers",u.ACCENT,u.ACCENT_SOFT,34,17),34,34,0);
        LinearLayout titleCol=u.stack(false);
        titleCol.setPadding(u.dp(10),0,u.dp(6),0);
        titleCol.addView(u.single("上下文发送范围",16.5f,u.INK));
        titleCol.addView(u.label("按实际模型预算、显式记忆与逐轮标记估算",12,u.MUTE,false));
        u.place(bar,titleCol,0,-2,1);
        u.place(bar,u.action("cross","关闭",u.MUTE,18,()->{ if(ref[0]!=null) ref[0].dismiss(); }),42,42,0);
        root.addView(bar);
        u.gap(root,12);

        LinearLayout stats=u.stack(false);
        stats.setBackground(u.card(u.PAPER_ALT,16,u.LINE_SOFT));
        stats.setPadding(u.dp(14),u.dp(12),u.dp(14),u.dp(12));
        TextView turnSummary=u.label("",15,u.INK,true);
        turnSummary.setFontFeatureSettings("tnum");
        stats.addView(turnSummary);
        u.gap(stats,4);
        TextView budgetText=u.label("",12.5f,u.MUTE,false);
        budgetText.setFontFeatureSettings("tnum");
        stats.addView(budgetText);
        TextView extraText=u.label("",12,u.ACCENT,false);
        extraText.setFontFeatureSettings("tnum");
        extraText.setVisibility(View.GONE);
        stats.addView(extraText);
        u.gap(stats,10);

        FrameLayout track=new FrameLayout(u);
        track.setBackground(u.card(u.dark ? u.PAPER : u.SURFACE,4,u.LINE_SOFT));
        LinearLayout fillRow=u.stack(true);
        track.addView(fillRow,new FrameLayout.LayoutParams(-1,u.dp(7)));
        stats.addView(track,new LinearLayout.LayoutParams(-1,u.dp(7)));
        root.addView(stats);

        Runnable paint=()->{
            ChatContext c=state[0];
            ChatPlan p=plan[0];
            int budgetBytes=ChatContext.TEXT_BYTES;
            if(ordinary && p!=null) {
                try { budgetBytes=app.library().profile(p.model).contextBytes; } catch(Exception ignored) {}
            }
            int turns=p!=null ? p.turns.length() : c.turns();
            int totalTurns=c.end/2, omit=Math.max(0,totalTurns-turns);
            if(turns==0) turnSummary.setText("本次仅发送当前提问（未附带历史轮次）");
            else turnSummary.setText(String.format(Locale.US,"附带 %d 轮完整对话%s",turns,omit>0?"  ·  未带 "+omit+" 轮":""));
            float kb=c.bytes/1024f, maxKb=budgetBytes/1024f;
            String mTag=p!=null && !p.model.isEmpty() ? "  ·  "+p.model : "";
            budgetText.setText(String.format(Locale.US,"正文预算  %.1f / %.0f KiB  ·  上限 %d 轮%s",
                    kb,maxKb,c.extended?ChatContext.EXTENDED:ChatContext.NORMAL,mTag));
            if(p!=null && (p.included.length()>0 || p.skipped>0 || p.excerpts.length()>0)) {
                StringBuilder sb=new StringBuilder();
                if(p.included.length()>0 || p.skipped>0) {
                    sb.append("附带记忆 ").append(p.included.length()).append(" 条");
                    if(p.skipped>0) sb.append("（跳过 ").append(p.skipped).append(" 条）");
                }
                if(p.excerpts.length()>0) {
                    if(sb.length()>0) sb.append("  ·  ");
                    sb.append("早期原文短摘 ").append(p.excerpts.length()).append(" 轮");
                }
                extraText.setText(sb.toString());
                extraText.setVisibility(View.VISIBLE);
            } else extraText.setVisibility(View.GONE);
            fillRow.removeAllViews();
            float ratio=Math.max(0.03f,Math.min(1f,(float)c.bytes/(float)Math.max(1024,budgetBytes)));
            View barFill=new View(u);
            barFill.setBackground(u.card(ratio>0.78f?u.COPPER:u.ACCENT,4,0));
            u.place(fillRow,barFill,0,7,ratio);
            if(ratio<1f) u.place(fillRow,new Space(u),0,7,1f-ratio);
        };
        Runnable refresh=()->{
            try {
                state[0]=control.preview(prompt);
                if(ordinary) plan[0]=app.library().preview(prompt);
                paint.run();
            } catch(Exception e) {
                u.toast("对话状态已变化，请重新打开。");
                if(ref[0]!=null) ref[0].dismiss();
            }
        };
        paint.run();

        u.gap(root,12);
        LinearLayout toggleCard=u.stack(false);
        toggleCard.setBackground(u.card(u.PAPER_ALT,16,u.LINE_SOFT));
        toggleCard.addView(u.toggleRow("扩展长上下文（最多 64 轮）",
                "开启后会向模型发送更早轮次并可能增加消耗。新对话与分支默认关闭。",
                state[0].extended,on->{
                    try { control.setExtended(on); refresh.run(); }
                    catch(Exception e) { u.toast("对话状态已变化，请重新打开。"); if(ref[0]!=null) ref[0].dismiss(); }
                }));
        if(ordinary) {
            u.insetLine(toggleCard,16);
            boolean extOn=app.book.details.optJSONObject(app.position).optBoolean("extract",false);
            toggleCard.addView(u.toggleRow("携带早期对话原文短摘",
                    "自动附带被窗口舍弃的最多 8 轮短摘（≤4 KiB），按当前回答实时重算，不额外请求模型。",
                    extOn,on->{
                        try { app.library().extracts(on); refresh.run(); }
                        catch(Exception e) { u.toast("无法修改短摘开关。"); if(ref[0]!=null) ref[0].dismiss(); }
                    }));
        }
        root.addView(toggleCard);

        if(ordinary) {
            u.gap(root,10);
            LinearLayout btns=u.stack(true);
            TextView markBtn=u.centered("逐轮固定 / 排除",13.5f,u.ACCENT,true);
            u.tapCard(markBtn,u.ACCENT_SOFT,20,u.BUBBLE_LINE,()->{
                Motion.tap(markBtn);
                MemorySheets.openTurnMarks(app,refresh);
            });
            u.place(btns,markBtn,0,42,1);
            u.place(btns,new Space(u),8,1,0);
            TextView memBtn=u.centered("管理本对话记忆",13.5f,u.INK,true);
            u.tapCard(memBtn,u.PAPER_ALT,20,u.LINE_SOFT,()->{
                Motion.tap(memBtn);
                if(ref[0]!=null) ref[0].dismiss();
                String pid="";
                try { pid=app.library().currentProject(); } catch(Exception ignored) {}
                MemorySheets.open(app,pid,WorkspaceSheets.currentProjectName(app),2);
            });
            u.place(btns,memBtn,0,42,1);
            root.addView(btns);
        }
        ref[0]=bottomSheet(u,root);
    }

    static void openVersions(MainActivity app,int line) {
        final AnswerActions actions;
        try { actions=app.answerAt(line); }
        catch(AnswerVersions.Rejected e) { app.toast(issueText(e.issue)); return; }

        LinearLayout root=sheetBox(app);
        final Dialog[] ref={null};
        final boolean[] running={false};

        LinearLayout bar=app.stack(true);
        app.place(bar,app.medallion("replay",app.ACCENT,app.ACCENT_SOFT,34,17),34,34,0);
        LinearLayout head=app.stack(false);
        head.setPadding(app.dp(10),0,app.dp(6),0);
        LinearLayout tRow=app.stack(true);
        tRow.addView(app.single("回答版本与重生成",16.5f,app.INK));
        app.place(tRow,new Space(app),8,1,0);
        tRow.addView(app.badge("共 "+actions.versions.answers.size()+" 版",app.ACCENT,app.ACCENT_SOFT));
        head.addView(tRow);
        String sub=actions.versions.forks ? "对较早轮次切版或重生成将新开分支，保留原对话与草稿" : "切换已有版本不产生模型请求";
        head.addView(app.label(sub,12,app.MUTE,false));
        app.place(bar,head,0,-2,1);
        app.place(bar,app.action("cross","关闭",app.MUTE,18,()->{
            if(running[0]) actions.cancel();
            if(ref[0]!=null) ref[0].dismiss();
        }),42,42,0);
        root.addView(bar);
        app.gap(root,10);

        LinearLayout listWrap=app.stack(false);
        ScrollView listScroll=cappedScroll(app,0.34f);
        LinearLayout items=app.stack(false);
        for(int i=0;i<actions.versions.answers.size();i++) {
            int idx=i; boolean active=i==actions.versions.selected;
            AnswerVersions.Answer ans=actions.versions.answers.get(i);
            LinearLayout card=app.stack(false);
            app.tapCard(card,active?app.ACCENT_SOFT:app.PAPER_ALT,14,active?app.BUBBLE_LINE:app.LINE_SOFT,()->{
                if(running[0]) return;
                Motion.confirm(card);
                try { actions.select(idx); if(ref[0]!=null) ref[0].dismiss(); }
                catch(AnswerVersions.Rejected e) { app.toast(issueText(e.issue)); }
            });
            card.setPadding(app.dp(13),app.dp(10),app.dp(13),app.dp(10));
            LinearLayout top=app.stack(true);
            top.addView(app.label("第 "+(i+1)+" 版",14,active?app.ACCENT:app.INK,true));
            app.place(top,new Space(app),0,1,1);
            if(active) top.addView(app.badge("当前",app.ACCENT,app.SURFACE));
            card.addView(top); app.gap(card,4);
            TextView snip=app.label(ans.text.replace('\n',' ').trim(),12.5f,app.MUTE,false);
            snip.setMaxLines(2); snip.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(snip); items.addView(card);
            if(i+1<actions.versions.answers.size()) app.gap(items,8);
        }
        listScroll.addView(items);
        listWrap.addView(listScroll,new LinearLayout.LayoutParams(-1,-2));
        root.addView(listWrap);

        LinearLayout liveBox=app.stack(false);
        liveBox.setVisibility(View.GONE);
        liveBox.setBackground(app.card(app.PAPER_ALT,16,app.LINE_SOFT));
        liveBox.setPadding(app.dp(14),uPad(app,12),app.dp(14),uPad(app,12));
        LinearLayout liveHead=app.stack(true);
        View dot=new View(app);
        dot.setBackground(app.card(app.ACCENT,4,0));
        app.place(liveHead,dot,8,8,0);
        TextView liveLabel=app.label("正在重新生成…",13.5f,app.ACCENT,true);
        liveLabel.setPadding(app.dp(8),0,0,0);
        app.place(liveHead,liveLabel,0,-2,1);
        liveBox.addView(liveHead);
        app.gap(liveBox,8);
        ScrollView liveScroll=new ScrollView(app);
        liveScroll.setVerticalScrollBarEnabled(false);
        TextView liveText=app.label("等待模型返回…",14.5f,app.INK_BODY,false);
        liveText.setLineSpacing(app.dp(5),1);
        liveText.setTextIsSelectable(true);
        liveScroll.addView(liveText);
        liveBox.addView(liveScroll,new LinearLayout.LayoutParams(-1,Math.round(app.getResources().getDisplayMetrics().heightPixels * 0.28f)));
        root.addView(liveBox);

        app.gap(root,12);
        TextView status=app.label("",13,app.RED,false);
        status.setVisibility(View.GONE);
        root.addView(status);

        if(actions.versions.needsPhoto) {
            TextView warn=app.label("图片提问不再持有原图，请重新选图后再发送。",13,app.COPPER,false);
            warn.setPadding(app.dp(4),0,app.dp(4),app.dp(4));
            root.addView(warn);
        } else {
            TextView actionBtn=app.button("重新生成一版",true,null);
            View.OnClickListener[] trigger={null};
            trigger[0]=v->{
                if(running[0]) { actions.cancel(); return; }
                running[0]=true;
                listWrap.setVisibility(View.GONE);
                liveBox.setVisibility(View.VISIBLE);
                status.setVisibility(View.GONE);
                liveLabel.setText("正在重新生成…");
                liveText.setText("等待模型返回…");
                actionBtn.setText("停止生成");
                actionBtn.setTextColor(app.RED);
                actionBtn.setBackground(app.card(app.RED_SOFT,24,app.RED_LINE));
                actions.regenerate(new AnswerActions.Listener(){
                    public void progress(String text) {
                        liveText.setText(text);
                        liveScroll.post(()->liveScroll.fullScroll(View.FOCUS_DOWN));
                    }
                    public void completed(int index) {
                        running[0]=false;
                        if(ref[0]!=null && ref[0].isShowing()) ref[0].dismiss();
                        app.toast("已生成新版本");
                    }
                    public void rejected(AnswerVersions.Issue issue) {
                        running[0]=false;
                        liveLabel.setText("未完成 · 原回答保持不变");
                        status.setText(issueText(issue));
                        status.setVisibility(View.VISIBLE);
                        actionBtn.setText("关闭");
                        actionBtn.setTextColor(app.INK);
                        actionBtn.setBackground(app.card(app.PAPER_ALT,24,app.LINE));
                        actionBtn.setOnClickListener(x->{ if(ref[0]!=null) ref[0].dismiss(); });
                    }
                });
            };
            actionBtn.setOnClickListener(trigger[0]);
            root.addView(actionBtn);
        }
        ref[0]=bottomSheet(app,root);
        ref[0].setOnCancelListener(d->{ if(running[0]) actions.cancel(); });
    }

    static DraftInputs.Listener draftListener(Ui u,String title,IntSupplier draftLen) {
        return new DraftInputs.Listener(){
            public void ready(DraftInputs.Preview preview) {
                draftPreview(u,title,preview,draftLen.getAsInt());
            }
            public void failed(DraftInputs.Issue issue) {
                if(issue==DraftInputs.Issue.CANCELLED) return;
                u.toast(issue==DraftInputs.Issue.UNAVAILABLE ? "当前设备不支持或未启用此输入方式。"
                        : issue==DraftInputs.Issue.BUSY ? "请先完成当前输入操作。"
                        : "无法读取内容，请选择 4 MB 以内的文本或 DOCX 文档。");
            }
        };
    }

    static void draftPreview(Ui u,String title,DraftInputs.Preview preview,int currentDraftLen) {
        LinearLayout root=u.stack(false);
        root.setBackgroundColor(u.PAPER);
        root.setFitsSystemWindows(true);

        final Dialog[] ref={null};
        final int[] page={0};
        final boolean[] inserted={false};
        int totalPages=preview.material.pages.size();

        LinearLayout bar=u.stack(true);
        bar.setBackgroundColor(u.SURFACE_HEAD);
        bar.setPadding(u.dp(8),u.dp(6),u.dp(10),u.dp(6));
        u.place(bar,u.action("back","取消",()->{
            preview.discard();
            if(ref[0]!=null) ref[0].dismiss();
        }),46,46,0);
        LinearLayout head=u.stack(false);
        head.setPadding(u.dp(4),0,u.dp(8),0);
        head.addView(u.single(title,16,u.INK));
        TextView hint=u.label("确认后仅插入草稿，不会自动发送",12,u.MUTE,false);
        head.addView(hint);
        u.place(bar,head,0,-2,1);
        TextView pageBadge=u.badge("1 / "+totalPages,u.ACCENT,u.ACCENT_SOFT);
        if(totalPages<=1) pageBadge.setVisibility(View.GONE);
        u.place(bar,pageBadge,-2,-2,0);
        root.addView(bar);
        u.line(root);

        TextView meter=u.label("",12.5f,u.MUTE,false);
        meter.setFontFeatureSettings("tnum");
        meter.setPadding(u.dp(18),u.dp(10),u.dp(18),u.dp(8));
        meter.setBackgroundColor(u.PAPER_ALT);
        root.addView(meter);
        u.line(root);

        ScrollView scroll=new ScrollView(u);
        scroll.setFillViewport(true);
        TextView body=u.label("",15.5f,u.INK_BODY,false);
        body.setTextIsSelectable(true);
        body.setHighlightColor(u.dark ? 0x553ae8a5 : 0x3d0e6b47);
        body.setLineSpacing(u.dp(6.5f),1);
        body.setPadding(u.dp(18),u.dp(16),u.dp(18),u.dp(24));
        scroll.addView(body);
        u.place(root,scroll,-1,0,1);
        u.line(root);

        LinearLayout footer=u.stack(false);
        footer.setBackgroundColor(u.SURFACE);
        footer.setPadding(u.dp(16),u.dp(10),u.dp(16),u.dp(14));

        LinearLayout nav=u.stack(true);
        TextView prevBtn=u.centered("上一页",13.5f,u.INK,true);
        TextView nextBtn=u.centered("下一页",13.5f,u.INK,true);
        if(totalPages>1) {
            u.place(nav,prevBtn,0,40,1);
            u.place(nav,new Space(u),10,1,0);
            u.place(nav,nextBtn,0,40,1);
            footer.addView(nav);
            u.gap(footer,10);
        }

        TextView confirm=u.centered("插入草稿",15,u.ON_ACCENT,true);
        confirm.setFocusable(false);
        confirm.setFocusableInTouchMode(false);
        u.tapCard(confirm,u.ACCENT,24,0,()->{
            String text=preview.material.pages.get(page[0]);
            int s=body.getSelectionStart(), e=body.getSelectionEnd();
            int from=0, to=text.length();
            if(s>=0 && e>=0 && s!=e) { from=Math.min(s,e); to=Math.max(s,e); }
            if(preview.insert(page[0],from,to)) {
                Motion.confirm(confirm);
                inserted[0]=true;
                if(ref[0]!=null) ref[0].dismiss();
                u.toast("已插入草稿，检查后再发送。");
            } else {
                u.toast("选段加上已有草稿超过 8,000 字上限，请长按拖选较短片段后再插入。");
            }
        });
        footer.addView(confirm,new LinearLayout.LayoutParams(-1,u.dp(48)));
        root.addView(footer);

        final Runnable[] sync={null};
        sync[0]=()->{
            String text=preview.material.pages.get(page[0]);
            body.setText(text);
            scroll.scrollTo(0,0);
            pageBadge.setText((page[0]+1)+" / "+totalPages);
            int sep=currentDraftLen==0?0:2;
            int total=currentDraftLen+sep+text.length();
            boolean over=total>DraftMaterial.MAX_DRAFT;
            meter.setText(String.format(Locale.US,"本页 %,d 字  ·  直接插入将占 %,d / 8,000 字%s",
                    text.length(),total,over?"（请长按拖选部分片段）":"（可长按拖选片段）"));
            meter.setTextColor(over?u.COPPER:u.MUTE);
            if(totalPages>1) {
                boolean hasPrev=page[0]>0, hasNext=page[0]+1<totalPages;
                prevBtn.setEnabled(hasPrev); prevBtn.setAlpha(hasPrev?1f:0.4f);
                nextBtn.setEnabled(hasNext); nextBtn.setAlpha(hasNext?1f:0.4f);
                u.tapCard(prevBtn,u.PAPER_ALT,20,u.LINE_SOFT,()->{ if(page[0]>0) { page[0]--; sync[0].run(); } });
                u.tapCard(nextBtn,u.PAPER_ALT,20,u.LINE_SOFT,()->{ if(page[0]+1<totalPages) { page[0]++; sync[0].run(); } });
            }
        };
        sync[0].run();

        Dialog d=new Dialog(u,u.dark ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
        d.setContentView(root);
        Window w=d.getWindow();
        if(w!=null) {
            w.setBackgroundDrawable(new ColorDrawable(u.PAPER));
            w.setStatusBarColor(u.PAPER);
            w.setNavigationBarColor(u.SURFACE);
            w.getDecorView().setSystemUiVisibility(u.dark ? 0
                    : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT);
        }
        d.setOnDismissListener(x->{ if(!inserted[0]) preview.discard(); });
        d.show();
        Motion.appear(root,0,u.dp(18),200);
        ref[0]=d;
    }

    static void wire(MainActivity app,ChatPage page,boolean allowTemp,boolean saved,Runnable temp,java.util.function.Supplier<String> draft) {
        if(allowTemp) {
            page.temporary=temp;
            page.workspace=()->WorkspaceSheets.open(app);
        }
        page.dictate=()->app.dictate(draftListener(app,"语音听写预览",()->draft.get().length()));
        page.document=()->app.chooseDocument(draftListener(app,"文档摘录预览",()->draft.get().length()));
        if(saved) page.context=()->context(app,app.contextControl(),draft.get());
    }

    static void backupMode(Ui u,Runnable standard,Runnable full) {
        ActionSheet menu=new ActionSheet(u,"加密备份","将生成独立 256 位恢复码，请与备份文件分开保存");
        menu.add("shield","标准加密备份（推荐）","仅保存当前选中回答，兼容旧版客户端",
                u.ACCENT,u.ACCENT_SOFT,u.INK,standard);
        menu.add("layers","完整备份（含全部版本）","连同每轮重生成的候选回答一并加密保存",
                u.COPPER,u.COPPER_SOFT,u.INK,full);
        menu.show();
    }

    private static int uPad(Ui u,int dp) { return u.dp(dp); }

    private static String issueText(AnswerVersions.Issue issue) {
        switch(issue) {
            case BUSY: return "请先等待当前请求或图片处理完成。";
            case FULL: return "对话已满 100 条（含回收站），请先彻底删除旧对话。";
            case IMAGE_REQUIRED: return "图片提问需重新选图后再发送。";
            case TEMPORARY_BRANCH: return "临时对话仅支持重生成最后一条回复。";
            case VERSION_LIMIT: return "已达到本条回答版本上限，仍可切换已有版本。";
            case CANCELLED: return "已停止重新生成，原回答保持不变。";
            case INCOMPLETE: return "新回复未完整结束，未覆盖原回答。";
            case STALE: return "对话状态已更新，请重新打开。";
            default: return "未能完成操作，请检查模型设置、网络和本机预算。";
        }
    }
}
