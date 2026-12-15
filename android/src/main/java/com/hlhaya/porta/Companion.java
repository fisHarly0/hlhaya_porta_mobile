package com.hlhaya.porta;

import android.content.*;
import android.net.Uri;
import android.text.InputType;
import android.widget.*;
import java.util.function.Consumer;

/** 电脑完全沿用 023 的出站桥。手机仅生成私聊草稿，发送与核对均在 Telegram 内完成。 */
final class Companion {
    static String command(String action, String id, String code) throws Relay.Problem {
        if (action.equals("pair") || action.equals("approve")) {
            if (!code.matches("[0-9]{6}")) throw new Relay.Problem("请填写六位数字。");
        }
        if (action.equals("pair")) return "/pair " + code;
        if (action.equals("pending") || action.equals("status")) return "/" + action;
        if (!id.matches("[A-Za-z0-9_-]{1,128}")) throw new Relay.Problem("请核对审批单 ID。");
        if (action.equals("approve")) return "/approve " + id + " " + code;
        if (action.equals("reject")) return "/reject " + id;
        throw new Relay.Problem("不支持此操作。");
    }

    static void show(Ui ui, LinearLayout page, String savedBot, Consumer<String> remember) {
        LinearLayout pairCard = ui.panelCard(page);
        pairCard.setPadding(ui.dp(18),ui.dp(16),ui.dp(18),ui.dp(18));
        LinearLayout head = ui.stack(true);
        ui.place(head,ui.medallion("computer",ui.COPPER,ui.COPPER_SOFT,34,17),34,34,0);
        TextView ht = ui.label("桌面远程桥配对",16,ui.INK,true);
        ht.setPadding(ui.dp(10),0,0,0);
        head.addView(ht);
        pairCard.addView(head);
        ui.gap(pairCard,10);
        pairCard.addView(ui.label("先在电脑端打开「扩展与记忆 → 远程通知审批桥」，设置 Telegram 机器人并生成配对码。电脑需保持运行。",13.5f,ui.MUTE,false));
        EditText bot = ui.field(pairCard, "机器人用户名", "@your_porta_bot", savedBot, false);
        EditText pair = ui.field(pairCard, "首次配对", "电脑上的六位配对码，5 分钟有效", "", true);
        pair.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        ui.gap(pairCard,14);
        pairCard.addView(ui.button("前往 Telegram 配对",true,
                () -> draft(ui,bot,remember,"pair","",pair.getText().toString())));
        ui.gap(pairCard,10);
        pairCard.addView(ui.label("仅打开私聊草稿，核对机器人后手动发送。状态、待审内容和结果在私聊中查看。请勿填写 Bot Token。",12.5f,ui.MUTE,false));

        ui.gap(page,14);
        LinearLayout ctrlCard = ui.panelCard(page);
        ctrlCard.setPadding(ui.dp(18),ui.dp(16),ui.dp(18),ui.dp(18));
        ctrlCard.addView(ui.label("已配对的电脑",16,ui.INK,true));
        ui.gap(ctrlCard,12);
        LinearLayout row = ui.stack(true);
        ui.place(row,ui.button("查询状态",false,() -> draft(ui,bot,remember,"status","","")),0,-2,1);
        ui.place(row,new Space(ui),10,1,0);
        ui.place(row,ui.button("待审批",false,() -> draft(ui,bot,remember,"pending","","")),0,-2,1);
        ctrlCard.addView(row);
        EditText id = ui.field(ctrlCard,"审批单 ID","从待审批列表复制","",false);
        EditText code = ui.field(ctrlCard,"确认码","仅批准时需要六位确认码","",true);
        code.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        ui.gap(ctrlCard,14);
        LinearLayout actions = ui.stack(true);
        ui.place(actions,ui.button("拒绝…",false,() -> draft(ui,bot,remember,"reject",id.getText().toString().trim(),"")),0,-2,1);
        ui.place(actions,new Space(ui),10,1,0);
        ui.place(actions,ui.button("批准…",true,() -> draft(ui,bot,remember,"approve",id.getText().toString().trim(),code.getText().toString())),0,-2,1);
        ctrlCard.addView(actions);
        ui.gap(page,24);
    }

    private static void draft(Ui ui, EditText field, Consumer<String> remember, String action, String id, String code) {
        String bot = field.getText().toString().trim().replaceFirst("^@", "");
        if (!bot.matches("(?i)[a-z][a-z0-9_]{1,28}bot")) {
            field.setError("请核对机器人的用户名，应以 bot 结尾。");
            return;
        }
        try {
            String text = command(action,id,code);
            PortaDialog.confirm(ui,"核对私聊对象 @" + bot,
                text + "\n\n这将打开 Telegram 草稿。请确认是你电脑配置的机器人，发送后以电脑回执为准。",
                "打开私聊","取消",false,true,() -> {
                    Uri uri = new Uri.Builder().scheme("tg").authority("resolve")
                            .appendQueryParameter("domain",bot).appendQueryParameter("text",text).build();
                    try {
                        ui.startActivity(new Intent(Intent.ACTION_VIEW,uri).setPackage("org.telegram.messenger"));
                        remember.accept(bot);
                    } catch (ActivityNotFoundException e) {
                        PortaDialog.notice(ui,"未找到 Telegram 安卓版",
                            "请在 @" + bot + " 私聊里手动输入\n\n" + text,"知道了");
                    }
                },null);
        } catch (Relay.Problem e) {
            Toast.makeText(ui,e.getMessage(),Toast.LENGTH_LONG).show();
        }
    }
}
