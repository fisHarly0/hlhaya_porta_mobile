package com.hlhaya.porta;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** 分组编辑感卡片设置页与模型服务配置页（从 MainActivity 拆出的纯视图层）。 */
final class SettingsPage {

    interface PrefActions {
        void openPersonal();
        void logout();
        void theme(int mode);
        void intro(boolean on);
        void replay();
        void stream(boolean on);
        void openModels();
        void openComputer();
        void backup(boolean save);
        void clearChats();
        void resetAll();
    }

    interface ModelActions {
        void configure(EditText url,EditText key,EditText model,boolean discover,TextView status);
        void checkUsage(EditText url,EditText key,TextView status,TextView balance);
        default void configureProtocol(String model,Runnable onSaved) {}
    }

    static void preferences(Ui u,LinearLayout page,boolean linked,int mode,String introLabel,boolean introOn,
                            String streamLabel,boolean streamOn,String modelName,PrefActions a) {
        u.heading(page,"账号与空间");
        LinearLayout accountCard=u.panelCard(page);
        accountCard.addView(cardRow(u,"user","个人记录",linked?"已连接 hlhaya 官方空间":"本机记录与官方密钥接入",
                linked?u.COPPER:u.ACCENT,linked?u.COPPER_SOFT:u.ACCENT_SOFT,u.INK,
                u.badge(linked?"hlhaya":"本机",linked?u.COPPER:u.ACCENT,linked?u.COPPER_SOFT:u.ACCENT_SOFT),a::openPersonal));
        if(linked) {
            u.insetLine(accountCard,62);
            accountCard.addView(cardRow(u,"back","退出授权","返回原本地空间并保留此密钥加密对话",
                    u.RED,u.RED_SOFT,u.RED,null,a::logout));
        }

        u.heading(page,"外观");
        LinearLayout lookCard=u.panelCard(page);
        LinearLayout pickerWrap=u.stack(false);
        pickerWrap.setPadding(u.dp(14),u.dp(14),u.dp(14),u.dp(8));
        u.modePicker(pickerWrap,mode,a::theme);
        lookCard.addView(pickerWrap);
        u.insetLine(lookCard,16);
        lookCard.addView(u.toggleRow(introLabel,"冷启动展示六边形折面组装与落位",introOn,a::intro));
        u.insetLine(lookCard,16);
        lookCard.addView(cardRow(u,"replay","重播开场","回到首页预览一次开场落位",
                u.ACCENT,u.ACCENT_SOFT,u.ACCENT,null,a::replay));

        u.heading(page,"对话与连接");
        LinearLayout chatCard=u.panelCard(page);
        chatCard.addView(u.toggleRow(streamLabel,"边生成边显示。服务不支持时可关闭。",streamOn,a::stream));
        u.insetLine(chatCard,16);
        TextView modelBadge=u.single(modelName.isEmpty()?"未设置":modelName,13,modelName.isEmpty()?u.FAINT:u.MUTE);
        modelBadge.setTypeface(Typeface.DEFAULT);
        modelBadge.setMaxWidth(u.dp(120));
        chatCard.addView(cardRow(u,"sliders","模型服务",null,u.ACCENT,u.ACCENT_SOFT,u.INK,modelBadge,a::openModels));
        if(!linked) {
            u.insetLine(chatCard,62);
            chatCard.addView(cardRow(u,"computer","连接电脑","通过 Telegram 私聊配对桌面审批桥",
                    u.COPPER,u.COPPER_SOFT,u.INK,null,a::openComputer));
        }

        u.heading(page,linked?"当前空间":"本机数据");
        LinearLayout dataCard=u.panelCard(page);
        dataCard.addView(cardRow(u,"attach","加密备份","只保存当前空间的文字问答和标记",
                u.ACCENT,u.ACCENT_SOFT,u.INK,null,()->a.backup(true)));
        u.insetLine(dataCard,62);
        dataCard.addView(cardRow(u,"chat","从备份恢复","验证恢复码后追加，跳过重复对话",
                u.ACCENT,u.ACCENT_SOFT,u.INK,null,()->a.backup(false)));
        u.insetLine(dataCard,62);
        dataCard.addView(cardRow(u,"chat","清空历史对话","移除对话、草稿与回收站，保留模型设置",
                u.COPPER,u.COPPER_SOFT,u.INK,null,a::clearChats));
        if(!linked) {
            u.insetLine(dataCard,62);
            dataCard.addView(cardRow(u,"bin","清除本机数据","删除所有空间的对话、密钥与电脑连接设置",
                    u.RED,u.RED_SOFT,u.RED,null,a::resetAll));
        }
        u.gap(page,24);
    }

    static void models(Ui u,LinearLayout page,String savedBase,boolean hasKey,String savedModel,
                       String savedUsage,ModelActions a) {
        LinearLayout formCard=u.panelCard(page);
        formCard.setPadding(u.dp(18),u.dp(16),u.dp(18),u.dp(18));
        formCard.addView(u.label(hasKey
                ? "切换模型会保留当前对话。密钥加密保存在这台手机上。"
                : "选择一个模型后，就可以开始对话。你的草稿会保留。",14,u.MUTE,false));
        EditText url=u.field(formCard,"服务地址","https://example.com/v1",savedBase,false);
        EditText key=u.field(formCard,"API Key",hasKey?"已保存，留空保留原密钥":"输入密钥","",true);
        EditText model=u.field(formCard,"模型 ID","可手动填写，或从列表选择",savedModel,false);
        u.gap(formCard,10);
        formCard.addView(u.label("默认兼容 OpenAI Chat Completions，也可在下方面板按模型切换 DeepSeek / Responses / Anthropic / Gemini 方言。",12.5f,u.MUTE,false));
        u.gap(formCard,10);
        TextView status=u.label("",13.5f,u.RED,false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        formCard.addView(status);
        u.gap(formCard,8);
        formCard.addView(u.button("获取模型并选择",true,()->a.configure(url,key,model,true,status)));
        u.gap(formCard,10);
        formCard.addView(u.button("保存并返回对话",false,()->a.configure(url,key,model,false,status)));

        u.gap(page,14);
        LinearLayout protoCard=u.panelCard(page);
        protoCard.setPadding(u.dp(18),u.dp(16),u.dp(18),u.dp(18));
        LinearLayout ph=u.stack(true);
        u.place(ph,u.medallion("sliders",u.ACCENT,u.ACCENT_SOFT,32,16),32,32,0);
        TextView pt=u.single("协议与本机单价",15.5f,u.INK);
        pt.setPadding(u.dp(10),0,u.dp(8),0);
        u.place(ph,pt,0,-2,1);
        TextView pBadge=u.badge(u instanceof MainActivity ? ModelSheets.protoBadge((MainActivity)u,savedModel) : "Chat",
                u.ACCENT,u.ACCENT_SOFT);
        ph.addView(pBadge);
        protoCard.addView(ph);
        u.gap(protoCard,8);
        TextView pInfo=u.label(u instanceof MainActivity ? ModelSheets.summary((MainActivity)u,savedModel)
                : "可为不同模型设置显式协议与本地单价。",13,u.MUTE,false);
        pInfo.setFontFeatureSettings("tnum");
        protoCard.addView(pInfo);
        u.gap(protoCard,12);
        Runnable syncProto=()->{
            String id=model.getText().toString().trim();
            if(id.isEmpty()) id=savedModel;
            if(u instanceof MainActivity) {
                pBadge.setText(ModelSheets.protoBadge((MainActivity)u,id));
                pInfo.setText(ModelSheets.summary((MainActivity)u,id));
            }
        };
        protoCard.addView(u.button("配置当前模型协议与单价",false,()->{
            String id=model.getText().toString().trim();
            a.configureProtocol(id.isEmpty()?savedModel:id,syncProto);
        }));

        u.gap(page,14);
        LinearLayout usageCard=u.panelCard(page);
        usageCard.setPadding(u.dp(18),u.dp(16),u.dp(18),u.dp(18));
        usageCard.addView(u.label("余额与用量",15.5f,u.INK,true));
        u.gap(usageCard,6);
        TextView balance=u.label(savedUsage.isEmpty()?"部分服务支持查看账户余额和用量。":savedUsage,14,savedUsage.isEmpty()?u.MUTE:u.INK,false);
        balance.setFontFeatureSettings("tnum");
        usageCard.addView(balance);
        u.gap(usageCard,12);
        usageCard.addView(u.button("查询余额和用量",false,()->a.checkUsage(url,key,status,balance)));
        u.gap(page,24);
    }

    private static LinearLayout cardRow(Ui u,String icon,String title,String subtitle,
                                        int tint,int wellBg,int textColor,View trailing,Runnable click) {
        LinearLayout row=u.stack(true);
        row.setMinimumHeight(u.dp(58));
        row.setPadding(u.dp(14),u.dp(11),u.dp(12),u.dp(11));
        u.tap(row,Color.TRANSPARENT,0,()->{ Motion.tick(row); click.run(); });
        u.place(row,u.medallion(icon,tint,wellBg,36,18),36,36,0);
        LinearLayout copy=u.stack(false);
        copy.setPadding(u.dp(12),0,u.dp(8),0);
        copy.addView(u.label(title,15.5f,textColor,false));
        if(subtitle!=null && !subtitle.isEmpty()) {
            u.gap(copy,2);
            copy.addView(u.label(subtitle,12.5f,u.MUTE,false));
        }
        u.place(row,copy,0,-2,1);
        if(trailing!=null) {
            u.place(row,trailing,-2,-2,0);
            u.place(row,new Space(u),6,1,0);
        }
        u.place(row,u.symbol("next",u.FAINT),16,16,0);
        return row;
    }
}
