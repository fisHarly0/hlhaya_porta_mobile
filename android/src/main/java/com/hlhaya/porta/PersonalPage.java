package com.hlhaya.porta;

import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;
import org.json.*;

final class PersonalPage {
    interface Actions {
        void authorize(EditText input,TextView status);
        void refresh(TextView status);
        void logout();
        void pick();
    }
    private final Ui ui;
    private final LinearLayout page;
    private final Spaces space;
    private final Actions actions;
    private final LocalDate end;
    private final Map<String,JSONObject> dates=new HashMap<>();
    private View selected;
    private TextView detail;
    private long peak=1;
    PersonalPage(Ui ui,LinearLayout page,Spaces space,Actions actions) {
        this.ui=ui; this.page=page; this.space=space; this.actions=actions;
        end=space.linked() && space.end!=null?space.end:Spaces.today();
    }
    private void gap(int height) { ui.gap(page,height); }
    private void title(String label) { gap(18); page.addView(ui.label(label,17,ui.INK,true)); gap(10); }
    private void note(String value) { page.addView(ui.label(value,13,ui.MUTE,false)); }
    private static String number(long n) { return n<0?"—":String.format(Locale.US,"%,d",n); }
    private static long count(JSONObject row,String field) {
        return row!=null && row.opt(field) instanceof Number ? row.optLong(field,-1):-1;
    }
    private static String summary(JSONObject row) {
        return number(count(row,"requests"))+" 次   ·   "+number(count(row,"total_tokens"))+" tokens";
    }
    TextView show() {
        boolean official=space.linked();
        LinearLayout bar=ui.stack(true);
        ui.place(bar,ui.label(official?"hlhaya  ·  当前密钥":"本机对话",16,ui.INK,true),0,-2,1);
        TextView status=ui.label("",14,ui.RED,false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if(official) {
            TextView refresh=ui.button("刷新",false,()->actions.refresh(status));
            refresh.setTextColor(ui.ACCENT); bar.addView(refresh);
        }
        page.addView(bar);
        if(official) {
            gap(7);
            page.addView(ui.label(Spaces.balance(space.report),22,ui.INK,true));
            gap(6); page.addView(status);
            if(space.report!=null) {
                JSONObject usage=space.report.optJSONObject("usage");
                JSONObject total=usage==null?null:usage.optJSONObject("total");
                if(total!=null) note("累计  "+summary(total)+"   ·   "+Spaces.money(total.opt("actual_cost")));
            }
        } else {
            gap(5); note("从本版本起记录完成的回复。缺失的用量不作估算。");
        }
        JSONArray rows=space.days();
        if(rows!=null) draw(rows);
        else { gap(12); note("暂无逐日数据，请稍后刷新。"); }
        if(official) {
            JSONArray models=space.report==null?null:space.report.optJSONArray("model_stats");
            if(models!=null && models.length()>0) {
                title("模型用量");
                List<JSONObject> list=new ArrayList<>();
                for(int i=0;i<models.length();i++) if(models.optJSONObject(i)!=null) list.add(models.optJSONObject(i));
                list.sort((a,b)->Long.compare(count(b,"requests"),count(a,"requests")));
                for(int i=0;i<Math.min(5,list.size());i++) {
                    JSONObject m=list.get(i);
                    page.addView(ui.single(m.optString("model","—"),15,ui.INK));
                    note(summary(m)+"   ·   "+Spaces.money(m.opt("actual_cost"))); gap(10);
                }
            }
            title("官方服务");
            page.addView(ui.button("选择模型   ·   "+space.active.optString("model"),true,actions::pick));
            gap(12); note("退出后返回原来的本机空间。此密钥的对话和草稿加密保留，再次授权可查看。退出不会撤销站点密钥。");
            gap(12); page.addView(ui.button("退出授权",false,actions::logout));
        } else {
            title("连接 hlhaya");
            note("用个人密钥读取可用模型、余额与用量。官方对话将发送到 api.hlhaya.cn。本机对话不会带入，密钥仅在本次使用期间有效。");
            EditText input=ui.field(page,"个人密钥","输入 API Key","",true);
            page.addView(status);
            page.addView(ui.button("授权并查看",true,()->actions.authorize(input,status)));
        }
        gap(20);
        return status;
    }
    private void metric(LinearLayout bar,String label,String value) {
        LinearLayout col=ui.stack(false);
        col.addView(ui.label(label,12,ui.MUTE,false));
        ui.gap(col,3); col.addView(ui.label(value,16,ui.INK,true));
        ui.place(bar,col,0,-2,1);
    }
    private void draw(JSONArray rows) {
        for(int i=0;i<rows.length();i++) {
            JSONObject r=rows.optJSONObject(i);
            if(r==null || count(r,"requests")<0 || dates.put(r.optString("date"),r)!=null) {
                note("逐日数据不完整，请稍后重试。"); return;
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
        title("近 90 天   ·   活跃 "+active+" 天");
        LinearLayout metrics=ui.stack(true);
        metric(metrics,space.linked()?"请求":"完成回复",number(requests));
        metric(metrics,"Tokens",known?number(tokens):"—");
        if(space.linked()) metric(metrics,"实际扣费",priced?Spaces.money(cost):"—");
        page.addView(metrics); gap(14);
        LocalDate start=end.minusDays(89);
        LocalDate monday=start.minusDays(start.getDayOfWeek().getValue()-1);
        detail=ui.label("",13,ui.INK,false);
        detail.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        for(int y=0;y<7;y++) {
            LinearLayout row=ui.stack(true);
            ui.place(row,ui.label(y%2==0?"一二三四五六日".substring(y,y+1):"",11,ui.MUTE,false),21,22,0);
            for(LocalDate week=monday;!week.isAfter(end);week=week.plusWeeks(1)) {
                LocalDate date=week.plusDays(y);
                FrameLayout hit=new FrameLayout(ui);
                ui.place(row,hit,0,22,1);
                if(date.isBefore(start) || date.isAfter(end)) continue;
                JSONObject data=dates.get(date.toString());
                long n=Math.max(0,count(data,"requests"));
                float tone=n==0?0:(float)(0.26+0.74*Math.sqrt((double)n/peak));
                View dot=new View(ui);
                dot.setBackground(ui.shape((Integer)new android.animation.ArgbEvaluator().evaluate(tone,ui.ICE,ui.ACCENT),4,false));
                hit.addView(dot,new FrameLayout.LayoutParams(ui.dp(15),ui.dp(15),17));
                String info=date+"   "+(data==null?"无记录":summary(data)+(space.linked()?"   ·   "+Spaces.money(data.opt("actual_cost")):""));
                hit.setContentDescription(info); hit.setFocusable(true);
                View.OnClickListener select=v->{
                    if(selected!=null) selected.setBackground(null);
                    selected=v;
                    android.graphics.drawable.GradientDrawable ring=ui.shape(Color.TRANSPARENT,6,false);
                    ring.setStroke(ui.dp(1),ui.INK); v.setBackground(ring); detail.setText(info);
                };
                hit.setOnClickListener(select);
                if(date.equals(end)) select.onClick(hit);
            }
            page.addView(row);
        }
        gap(6);
        note("颜色越深，"+(space.linked()?"请求次数":"完成回复")+"越多。点按日期查看明细。");
        note(start+"   —   "+end+"    ·    UTC+8");
        gap(10); page.addView(detail);
    }
}
