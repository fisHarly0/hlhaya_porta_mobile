package com.hlhaya.porta;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;
import org.json.*;

/** 卡片化个人记录看板：钱包余额、等宽数字 KPI、横向可滑 90 天热力图与模型占比条。 */
final class PersonalPage {
    interface Actions {
        void authorize(EditText input,TextView status);
        void refresh(TextView status);
        void logout();
        void pick();
        default void openActivity() {}
        default void openBudgets() {}
        default void openPlaza() {}
    }
    private final Ui ui;
    private final LinearLayout page;
    private final Spaces space;
    private final Actions actions;
    private final LocalDate end;
    private final Map<String,JSONObject> dates=new HashMap<>();
    private View selected;
    private TextView detailDate, detailStat;
    private long peak=1;

    PersonalPage(Ui ui,LinearLayout page,Spaces space,Actions actions) {
        this.ui=ui; this.page=page; this.space=space; this.actions=actions;
        end=space.linked() && space.end!=null?space.end:Spaces.today();
    }
    private void gap(int height) { ui.gap(page,height); }
    private TextView note(LinearLayout host,String value) {
        TextView t=ui.label(value,12.5f,ui.MUTE,false);
        host.addView(t);
        return t;
    }
    private static String number(long n) { return n<0?"—":String.format(Locale.US,"%,d",n); }
    private static long count(JSONObject row,String field) {
        return row!=null && row.opt(field) instanceof Number ? row.optLong(field,-1):-1;
    }
    private static String summary(JSONObject row) {
        return number(count(row,"requests"))+" 次   ·   "+number(count(row,"total_tokens"))+" tokens";
    }

    TextView show() {
        boolean official=space.linked(), plaza=space.plaza!=null;
        TextView status=ui.label("",13.5f,ui.RED,false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);

        LinearLayout hero=ui.panelCard(page);
        hero.setPadding(ui.dp(18),ui.dp(16),ui.dp(18),ui.dp(18));
        LinearLayout bar=ui.stack(true);
        ui.place(bar,ui.medallion(plaza?"globe":"user",official?ui.COPPER:ui.ACCENT,official?ui.COPPER_SOFT:ui.ACCENT_SOFT,36,18),36,36,0);
        LinearLayout idCopy=ui.stack(false);
        idCopy.setPadding(ui.dp(12),0,ui.dp(8),0);
        idCopy.addView(ui.single(plaza?"hlhaya  ·  模型广场":official?"hlhaya  ·  当前密钥":"本机对话",15.5f,ui.INK));
        TextView sub=ui.single(plaza?"分组 #"+space.group+"  ·  独立加密空间":official?"api.hlhaya.cn 独立加密空间":"仅记录本版本起已完成的回复",12,ui.MUTE);
        sub.setTypeface(Typeface.DEFAULT);
        idCopy.addView(sub);
        ui.place(bar,idCopy,0,-2,1);
        if(official) {
            TextView refresh=ui.centered("刷新",13,ui.ACCENT,true);
            refresh.setPadding(ui.dp(12),uPad(7),ui.dp(12),uPad(7));
            ui.tapCard(refresh,ui.ACCENT_SOFT,16,ui.BUBBLE_LINE,()->{ Motion.tap(refresh); actions.refresh(status); });
            ui.place(bar,refresh,-2,34,0);
        }
        hero.addView(bar);

        if(official) {
            ui.gap(hero,14);
            TextView bal=ui.label(Spaces.balance(space.report),23,ui.INK,true);
            bal.setFontFeatureSettings("tnum");
            hero.addView(bal);
            if(space.report!=null) {
                JSONObject usage=space.report.optJSONObject("usage");
                JSONObject total=usage==null?null:usage.optJSONObject("total");
                if(total!=null) {
                    ui.gap(hero,6);
                    TextView tot=note(hero,"累计  "+summary(total)+"   ·   "+Spaces.money(total.opt("actual_cost")));
                    tot.setFontFeatureSettings("tnum");
                }
            }
            ui.gap(hero,6); hero.addView(status);
        } else {
            ui.gap(hero,8);
            note(hero,"缺失的旧用量不作估算。本机活动与官方密钥记录完全隔离。");
        }

        JSONArray rows=space.days();
        if(rows!=null) draw(rows);
        else {
            gap(12);
            LinearLayout empty=ui.panelCard(page);
            empty.setPadding(ui.dp(18),ui.dp(16),ui.dp(18),ui.dp(16));
            note(empty,"暂无逐日数据，请稍后刷新。");
        }

        drawLocalStatsCard();

        if(official) {
            JSONArray models=space.report==null?null:space.report.optJSONArray("model_stats");
            if(models!=null && models.length()>0) drawModels(models);
            gap(14);
            LinearLayout service=ui.panelCard(page);
            service.setPadding(ui.dp(18),ui.dp(16),ui.dp(18),ui.dp(18));
            service.addView(ui.label("官方服务",15.5f,ui.INK,true));
            ui.gap(service,12);
            if(plaza) {
                service.addView(ui.button("切换分组与模型（模型广场）",true,actions::openPlaza));
                ui.gap(service,10);
            }
            service.addView(ui.button("选择模型   ·   "+space.active.optString("model"),!plaza,actions::pick));
            ui.gap(service,12);
            note(service,plaza
                    ? "退出后返回原本地空间并尝试撤销本次浏览器授权。本分组对话和草稿加密保留，重新登录后可查看。"
                    : "退出后返回原来的本机空间。此密钥的对话和草稿加密保留，再次授权可查看。退出不会撤销站点密钥。");
            ui.gap(service,12);
            TextView exit=ui.centered("退出授权",15,ui.RED,true);
            exit.setMinHeight(ui.dp(46));
            ui.tapCard(exit,ui.RED_SOFT,23,ui.RED_LINE,()->{ Motion.tap(exit); actions.logout(); });
            service.addView(exit);
        } else {
            gap(14);
            LinearLayout connect=ui.panelCard(page);
            connect.setPadding(ui.dp(18),ui.dp(16),ui.dp(18),ui.dp(18));
            LinearLayout ch=ui.stack(true);
            ui.place(ch,ui.medallion("spark",ui.COPPER,ui.COPPER_SOFT,32,16),32,32,0);
            TextView ct=ui.label("连接 hlhaya",16,ui.INK,true);
            ct.setPadding(ui.dp(10),0,0,0);
            ch.addView(ct);
            connect.addView(ch);
            ui.gap(connect,10);
            note(connect,"用个人密钥读取可用模型、余额与用量。官方对话将发送到 api.hlhaya.cn。本机对话不会带入，密钥仅在本次使用期间有效。");
            EditText input=ui.field(connect,"个人密钥","输入 API Key","",true);
            ui.gap(connect,8);
            connect.addView(status);
            ui.gap(connect,8);
            connect.addView(ui.button("授权并查看",true,()->actions.authorize(input,status)));
            drawPlazaCard();
        }
        gap(24);
        return status;
    }

    private void drawLocalStatsCard() {
        gap(14);
        LinearLayout card=ui.panelCard(page);
        card.setPadding(ui.dp(18),ui.dp(16),ui.dp(18),ui.dp(18));
        LinearLayout head=ui.stack(true);
        ui.place(head,ui.medallion("chart",ui.ACCENT,ui.ACCENT_SOFT,32,16),32,32,0);
        TextView title=ui.single("365 天统计与预算",15.5f,ui.INK);
        title.setPadding(ui.dp(10),0,ui.dp(8),0);
        ui.place(head,title,0,-2,1);
        String bText=StatsSheets.budgetBadge(space.active);
        boolean active=!"预算未启用".equals(bText);
        TextView badge=ui.badge(bText,active?ui.COPPER:ui.MUTE,active?ui.COPPER_SOFT:ui.PAPER_ALT);
        badge.setFontFeatureSettings("tnum");
        head.addView(badge);
        card.addView(head);
        ui.gap(card,8);
        String sum=ui instanceof MainActivity ? StatsSheets.quickSummary((MainActivity)ui)
                : "支持 1–365 天本地统计、JSON 导出与日/月费用预算";
        TextView desc=note(card,sum);
        desc.setFontFeatureSettings("tnum");
        ui.gap(card,12);
        LinearLayout btns=ui.stack(true);
        TextView statsBtn=ui.centered("365 天明细与导出",13.5f,ui.ACCENT,true);
        statsBtn.setMinHeight(ui.dp(42));
        ui.tapCard(statsBtn,ui.ACCENT_SOFT,20,ui.BUBBLE_LINE,()->{ Motion.tap(statsBtn); actions.openActivity(); });
        ui.place(btns,statsBtn,0,42,1.15f);
        ui.place(btns,new Space(ui),8,1,0);
        TextView budgetBtn=ui.centered("本机预算设置",13.5f,ui.INK,true);
        budgetBtn.setMinHeight(ui.dp(42));
        ui.tapCard(budgetBtn,ui.PAPER_ALT,20,ui.LINE_SOFT,()->{ Motion.tap(budgetBtn); actions.openBudgets(); });
        ui.place(btns,budgetBtn,0,42,1);
        card.addView(btns);
    }

    private void drawPlazaCard() {
        gap(14);
        LinearLayout card=ui.panelCard(page);
        card.setPadding(ui.dp(18),ui.dp(16),ui.dp(18),ui.dp(16));
        LinearLayout head=ui.stack(true);
        ui.place(head,ui.medallion("globe",ui.COPPER,ui.COPPER_SOFT,32,16),32,32,0);
        TextView title=ui.single("浏览器授权 · 模型广场",15.5f,ui.INK);
        title.setPadding(ui.dp(10),0,ui.dp(8),0);
        ui.place(head,title,0,-2,1);
        head.addView(ui.badge(PlazaSheet.LOGIN_ENABLED?"已开放":"待站点接入",
                PlazaSheet.LOGIN_ENABLED?ui.ACCENT:ui.MUTE,PlazaSheet.LOGIN_ENABLED?ui.ACCENT_SOFT:ui.PAPER_ALT));
        card.addView(head);
        ui.gap(card,8);
        if(PlazaSheet.LOGIN_ENABLED) {
            note(card,"通过系统浏览器完成账号登录与授权，无需创建 API Key，按分组浏览模型倍率与 CNY 钱包余额。");
            ui.gap(card,12);
            card.addView(ui.button("登录 hlhaya 模型广场",true,actions::openPlaza));
        } else {
            note(card,"客户端已完成浏览器 PKCE 授权与模型广场选组界面；待 api.hlhaya.cn 完成 porta-android 注册与 App Link 上线后自动开放，当前请使用上方个人密钥接入。");
        }
    }

    private int uPad(int dp) { return ui.dp(dp); }

    private void metricCard(LinearLayout bar,String label,String value,boolean first) {
        if(!first) ui.place(bar,new Space(ui),8,1,0);
        LinearLayout col=ui.stack(false);
        col.setBackground(ui.card(ui.dark ? ui.SURFACE : ui.PAPER_ALT,14,ui.LINE_SOFT));
        col.setPadding(ui.dp(12),ui.dp(11),ui.dp(12),ui.dp(11));
        col.addView(ui.label(label,11.5f,ui.MUTE,false));
        ui.gap(col,4);
        TextView val=ui.single(value,15.5f,ui.INK);
        val.setFontFeatureSettings("tnum");
        col.addView(val);
        ui.place(bar,col,0,-2,1);
    }

    private void drawModels(JSONArray models) {
        List<JSONObject> list=new ArrayList<>();
        for(int i=0;i<models.length();i++) if(models.optJSONObject(i)!=null) list.add(models.optJSONObject(i));
        if(list.isEmpty()) return;
        list.sort((a,b)->Long.compare(count(b,"requests"),count(a,"requests")));
        long topReq=Math.max(1,count(list.get(0),"requests"));
        gap(14);
        LinearLayout card=ui.panelCard(page);
        card.setPadding(ui.dp(18),ui.dp(16),ui.dp(18),ui.dp(16));
        card.addView(ui.label("模型用量",15.5f,ui.INK,true));
        ui.gap(card,12);
        int shown=Math.min(5,list.size());
        for(int i=0;i<shown;i++) {
            JSONObject m=list.get(i);
            long req=Math.max(0,count(m,"requests"));
            LinearLayout top=ui.stack(true);
            ui.place(top,ui.single(m.optString("model","—"),14,ui.INK),0,-2,1);
            TextView cost=ui.label(Spaces.money(m.opt("actual_cost")),13,ui.ACCENT,true);
            cost.setFontFeatureSettings("tnum");
            cost.setPadding(ui.dp(8),0,0,0);
            top.addView(cost);
            card.addView(top);
            ui.gap(card,3);
            TextView meta=note(card,summary(m));
            meta.setFontFeatureSettings("tnum");
            ui.gap(card,6);
            FrameLayout track=new FrameLayout(ui);
            track.setBackground(ui.card(ui.dark ? ui.PAPER : ui.PAPER_ALT,3,0));
            LinearLayout fillBar=ui.stack(true);
            float ratio=Math.max(0.06f,(float)req/(float)topReq);
            View fill=new View(ui);
            fill.setBackground(ui.card(i==0 ? ui.ACCENT : ui.COPPER,3,0));
            ui.place(fillBar,fill,0,6,ratio);
            if(ratio<1f) ui.place(fillBar,new Space(ui),0,6,1f-ratio);
            track.addView(fillBar,new FrameLayout.LayoutParams(-1,ui.dp(6)));
            card.addView(track,new LinearLayout.LayoutParams(-1,ui.dp(6)));
            if(i+1<shown) ui.gap(card,12);
        }
    }

    private void draw(JSONArray rows) {
        for(int i=0;i<rows.length();i++) {
            JSONObject r=rows.optJSONObject(i);
            if(r==null || count(r,"requests")<0 || dates.put(r.optString("date"),r)!=null) {
                gap(12);
                LinearLayout err=ui.panelCard(page);
                err.setPadding(ui.dp(18),ui.dp(14),ui.dp(18),ui.dp(14));
                note(err,"逐日数据不完整，请稍后重试。"); return;
            }
        }
        int active=0;
        long requests=0,tokens=0;
        double cost=0;
        boolean priced=true,known=true;
        for(int i=0;i<90;i++) {
            JSONObject r=dates.get(end.minusDays(i).toString());
            if(r==null) continue;
            long n=count(r,"requests");
            if(n>0) active++;
            requests+=n; peak=Math.max(peak,n);
            if(count(r,"total_tokens")<0) known=false;
            else tokens+=count(r,"total_tokens");
            if(!(r.opt("actual_cost") instanceof Number)) priced=false;
            else cost+=r.optDouble("actual_cost");
        }

        gap(14);
        LinearLayout card=ui.panelCard(page);
        card.setPadding(ui.dp(18),ui.dp(16),ui.dp(18),ui.dp(16));

        LinearLayout head=ui.stack(true);
        ui.place(head,ui.label("近 90 天   ·   活跃 "+active+" 天",15.5f,ui.INK,true),0,-2,1);
        LinearLayout legend=ui.stack(true);
        legend.addView(ui.label("少",11,ui.FAINT,false));
        ui.place(legend,new Space(ui),4,1,0);
        float[] steps={0f,0.32f,0.55f,0.78f,1f};
        android.animation.ArgbEvaluator eval=new android.animation.ArgbEvaluator();
        int zeroCell=ui.dark ? 0xFF0E291E : ui.ICE;
        for(float s:steps) {
            View sq=new View(ui);
            int c=s==0 ? zeroCell : (Integer)eval.evaluate(s,ui.ICE,ui.ACCENT);
            sq.setBackground(ui.card(c,3,0));
            ui.place(legend,sq,9,9,0);
            ui.place(legend,new Space(ui),3,1,0);
        }
        legend.addView(ui.label("多",11,ui.FAINT,false));
        head.addView(legend);
        card.addView(head);
        ui.gap(card,12);

        LinearLayout metrics=ui.stack(true);
        metricCard(metrics,space.linked()?"请求":"完成回复",number(requests),true);
        metricCard(metrics,"Tokens",known?number(tokens):"—",false);
        if(space.linked()) metricCard(metrics,"实际扣费",priced?Spaces.money(cost):"—",false);
        card.addView(metrics);
        ui.gap(card,14);

        LocalDate start=end.minusDays(89);
        LocalDate monday=start.minusDays(start.getDayOfWeek().getValue()-1);
        LinearLayout mapRow=ui.stack(true);
        mapRow.setGravity(Gravity.TOP);

        LinearLayout daysCol=ui.stack(false);
        for(int y=0;y<7;y++) {
            TextView dl=ui.centered(y%2==0?"一二三四五六日".substring(y,y+1):"",11,ui.MUTE,false);
            ui.place(daysCol,dl,18,26,0);
        }
        mapRow.addView(daysCol);
        ui.place(mapRow,new Space(ui),4,1,0);

        HorizontalScrollView hScroll=new HorizontalScrollView(ui);
        hScroll.setHorizontalScrollBarEnabled(false);
        hScroll.setHorizontalFadingEdgeEnabled(true);
        hScroll.setFadingEdgeLength(ui.dp(14));
        hScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout grid=ui.stack(false);

        LinearLayout detailCard=ui.stack(false);
        detailCard.setBackground(ui.card(ui.dark ? ui.PAPER : ui.PAPER_ALT,13,ui.LINE_SOFT));
        detailCard.setPadding(ui.dp(13),ui.dp(10),ui.dp(13),ui.dp(10));
        detailDate=ui.label("",12,ui.MUTE,true);
        detailDate.setFontFeatureSettings("tnum");
        detailStat=ui.label("",13.5f,ui.INK,false);
        detailStat.setFontFeatureSettings("tnum");
        detailStat.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        detailCard.addView(detailDate);
        ui.gap(detailCard,3);
        detailCard.addView(detailStat);

        for(int y=0;y<7;y++) {
            LinearLayout row=ui.stack(true);
            for(LocalDate week=monday;!week.isAfter(end);week=week.plusWeeks(1)) {
                LocalDate date=week.plusDays(y);
                FrameLayout hit=new FrameLayout(ui);
                ui.place(row,hit,26,26,0);
                if(date.isBefore(start) || date.isAfter(end)) continue;
                JSONObject data=dates.get(date.toString());
                long n=Math.max(0,count(data,"requests"));
                float tone=n==0?0:(float)(0.26+0.74*Math.sqrt((double)n/peak));
                View dot=new View(ui);
                int fill=n==0 ? zeroCell : (Integer)eval.evaluate(tone,ui.ICE,ui.ACCENT);
                dot.setBackground(ui.card(fill,5,0));
                hit.addView(dot,new FrameLayout.LayoutParams(ui.dp(20),ui.dp(20),Gravity.CENTER));
                String statText=data==null?"无记录":summary(data)+(space.linked()?"   ·   "+Spaces.money(data.opt("actual_cost")):"");
                String info=date+"   "+statText;
                hit.setContentDescription(info); hit.setFocusable(true);
                View.OnClickListener select=v->{
                    if(selected!=null && selected!=v) { Motion.tick(v); selected.setBackground(null); }
                    selected=v;
                    v.setBackground(ui.card(Color.TRANSPARENT,7,ui.ACCENT));
                    detailDate.setText(date+"   ·   UTC+8");
                    detailStat.setText(statText);
                };
                hit.setOnClickListener(select);
                if(date.equals(end)) select.onClick(hit);
            }
            grid.addView(row);
        }
        hScroll.addView(grid);
        hScroll.post(()->hScroll.fullScroll(View.FOCUS_RIGHT));
        ui.place(mapRow,hScroll,0,-2,1);
        card.addView(mapRow);

        ui.gap(card,10);
        note(card,start+"   —   "+end+"   ·   点按日期查看明细");
        ui.gap(card,10);
        card.addView(detailCard);
    }
}
