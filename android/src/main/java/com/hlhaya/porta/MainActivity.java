package com.hlhaya.porta;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.concurrent.*;
import org.json.*;

public final class MainActivity extends Ui {
    private Vault vault;
    private JSONObject state;
    private int tab;
    private LinearLayout screen;
    private EditText composer;
    private String draft = "", notice = "", usage = "";
    private int position;
    private Relay request;
    private TextView busyStatus;
    private boolean newAnswer;
    private Opening opening;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        appearance(0);
        vault = new Vault(this);
        try {
            state = vault.load();
            appearance(mode());
            entrance = b == null && state.optBoolean("intro",true) && Motion.enabled();
            if (entrance && android.os.Build.VERSION.SDK_INT >= 31) {
                getSplashScreen().setOnExitAnimationListener(splash -> splash.remove());
            }
            position = state.optInt("active", 0);
            render();
        } catch (Exception e) {
            new AlertDialog.Builder(this).setTitle("本机数据无法解密")
                .setMessage("可以退出后重试。重置会删除这台手机保存的密钥和会话。")
                .setCancelable(false).setNegativeButton("退出",(d,w) -> finish())
                .setPositiveButton("确认重置",(d,w) -> reset()).show();
        }
    }

    private void reset() {
        try {
            vault.clear(); drafts.clear(); state = new JSONObject(); usage = ""; position = 0;
            draft = ""; notice = ""; tab = HOME; appearance(0); render();
        } catch (Exception e) { toast("清除失败，请检查系统存储后重试。"); }
    }

    private void toast(String text) { Toast.makeText(this,text,Toast.LENGTH_LONG).show(); }
    private void set(String key, Object value) {
        try { state.put(key,value); } catch (JSONException e) { throw new IllegalStateException(e); }
    }
    private void persist() {
        set("active",position);
        try { vault.save(state); }
        catch (Exception e) { toast("本机加密保存失败。本次更改仅在当前页面有效。"); }
    }
    private String get(String key) { return state.optString(key, ""); }
    private JSONArray chats() {
        if (state.optJSONArray("chats") == null) set("chats",new JSONArray());
        return state.optJSONArray("chats");
    }
    private JSONArray history() {
        JSONArray a = chats().optJSONArray(position);
        return a == null ? new JSONArray() : a;
    }
    private void hideKeys() {
        View v = getCurrentFocus();
        if (v != null) getSystemService(InputMethodManager.class).hideSoftInputFromWindow(v.getWindowToken(),0);
    }
    private static final int HOME = 0, MODELS = 1, COMPUTER = 2, SETTINGS = 3;
    private int parent = HOME;
    private FrameLayout root;
    private HistoryDrawer drawer;
    // 草稿只活在当前进程里。切换会话时按历史数组位置隔离，避免串到别的聊天。
    private final android.util.SparseArray<String> drafts = new android.util.SparseArray<>();

    private boolean canNavigate() {
        if (request == null) return true;
        toast("请先等待回复或停止当前请求。");
        return false;
    }
    private void change(int target) {
        if (!canNavigate()) return;
        if (composer != null) draft = composer.getText().toString();
        if (target == MODELS || target == COMPUTER) parent = tab;
        hideKeys(); tab = target; notice = ""; render();
    }
    @Override public void onBackPressed() {
        if (opening != null && opening.isAttachedToWindow()) { opening.finish(); return; }
        if (drawer != null) { closeDrawer(); return; }
        if (request != null) { cancel(); return; }
        if (tab == HOME) super.onBackPressed();
        else change(tab == SETTINGS ? HOME : parent);
    }
    private void newChat() {
        if (!canNavigate()) return;
        openChat(chats().length());
        EditText target = composer;
        target.requestFocus();
        target.post(() -> {
            if (target.isAttachedToWindow() && target.hasFocus())
                getSystemService(InputMethodManager.class).showSoftInput(target,InputMethodManager.SHOW_IMPLICIT);
        });
    }
    private void openChat(int index) {
        hideKeys();
        if (composer != null) drafts.put(position,composer.getText().toString());
        position = index;
        draft = drafts.get(index,"");
        notice = ""; tab = HOME;
        persist(); render();
    }
    private void forgetChats() {
        drafts.clear();
        set("chats",new JSONArray());
        position = 0;
        draft = "";
        persist();
        change(HOME);
    }
    private void deleteChat(int index) {
        confirm("删除这条对话？","删除后无法恢复。",() -> {
            hideKeys();
            drafts.put(position,composer.getText().toString());
            int end = chats().length();
            chats().remove(index);
            for(int i=index;i<end;i++) drafts.put(i,drafts.get(i+1,""));
            drafts.delete(end);
            if (position == index) position = chats().length();
            else if (position > index) position--;
            draft = drafts.get(position,"");
            notice = "";
            persist(); render(); showDrawer();
        });
    }
    private void showDrawer() {
        if (!canNavigate() || drawer != null) return;
        hideKeys();
        drawer = new HistoryDrawer(this,chats(),position,this::closeDrawer,this::newChat,
                () -> change(SETTINGS),this::openChat,this::deleteChat);
        screen.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        root.addView(drawer);
    }
    private void closeDrawer() {
        hideKeys();
        root.removeView(drawer);
        drawer = null;
        screen.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }
    private void confirm(String title,String detail,Runnable yes) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(detail)
                .setNegativeButton("取消",null).setPositiveButton("确认",(d,w) -> yes.run()).show();
    }

    private void render() {
        composer = null;
        drawer = null;
        root = new FrameLayout(this);
        screen = stack(false);
        screen.setBackgroundColor(PAPER);
        screen.setFocusableInTouchMode(true);
        root.addView(screen);
        opening = tab == HOME && entrance ? new Opening(this) : null;
        ChatPage chat = tab == HOME ? new ChatPage(this,opening) : null;
        if (chat != null) {
            screen.addView(chat.bar(get("model"),this::showDrawer,this::pickModel,this::newChat));
        } else {
            LinearLayout bar = stack(true);
            pad(bar,6,4);
            place(bar,action("back","返回",this::onBackPressed),48,48,0);
            String title = tab == SETTINGS ? "设置" : tab == MODELS ? "模型服务" : "连接电脑";
            place(bar,single(title,19,INK),0,-2,1);
            screen.addView(bar);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = stack(false);
        pad(page,tab == SETTINGS ? 12 : 20,16);
        scroll.addView(page);
        place(screen,scroll,-1,0,1);
        if (chat != null) {
            boolean waiting = request != null;
            chat.messages(page,scroll,history(),waiting ? draft : null,newAnswer);
            newAnswer = false;
            if (!notice.isEmpty()) {
                TextView t = label(notice,14,RED,false);
                t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
                pad(t,16,5); screen.addView(t);
            }
            composer = chat.composer(screen,draft,waiting,waiting ? this::cancel : this::send);
        } else if (tab == MODELS) settings(page);
        else if (tab == COMPUTER) Companion.show(this,page,get("bot"),bot -> {set("bot",bot); persist();});
        else preferences(page);
        if (tab != HOME) Motion.appear(page,0,dp(6),190);
        if (opening != null) opening.attach(root,screen);
        setContentView(root);
        entrance = false;
    }

    private int mode() {
        int selected = state.optInt("theme",0);
        return selected >= 0 && selected < MODES.length ? selected : 0;
    }

    private void preferences(LinearLayout page) {
        heading(page,"外观");
        LinearLayout modes = stack(true);
        modes.setBackground(shape(ICE,22,false));
        pad(modes,4,4);
        for (int i=0;i<MODES.length;i++) {
            int index = i;
            boolean selected = mode() == i;
            TextView label = centered(MODES[i],14,selected ? ON_ACCENT : INK,true);
            label.setSelected(selected);
            tap(label,selected ? ACCENT : android.graphics.Color.TRANSPARENT,22,() -> {
                set("theme",index); persist(); appearance(index); render();
            });
            place(modes,label,0,44,1);
        }
        page.addView(modes);
        gap(page,6);
        Switch intro = new Switch(this);
        intro.setText("开场动画");
        intro.setTextColor(INK);
        intro.setTextSize(16);
        intro.setChecked(state.optBoolean("intro",true));
        intro.setOnCheckedChangeListener((v,on) -> { set("intro",on); persist(); });
        pad(intro,12,12);
        place(page,intro,-1,-2,0);
        TextView replay = button("重播开场",false,() -> {
            if (!Motion.enabled()) { toast("系统已关闭动画。"); return; }
            entrance = true;
            change(HOME);
        });
        replay.setTextColor(ACCENT);
        page.addView(replay);
        gap(page,10); line(page); gap(page,10);
        heading(page,"对话");
        LinearLayout models = option("sliders","模型服务",INK,() -> change(MODELS));
        TextView model = single(get("model").isEmpty() ? "未设置" : get("model"),14,MUTE);
        model.setMaxWidth(dp(125));
        place(models,model,-2,-2,0);
        place(models,symbol("next",MUTE),18,18,0);
        page.addView(models);
        LinearLayout computer = option("computer","连接电脑",INK,() -> change(COMPUTER));
        place(computer,symbol("next",MUTE),18,18,0);
        page.addView(computer);
        gap(page,14); line(page); gap(page,12);
        heading(page,"本机数据");
        page.addView(option("chat","清空历史对话",INK,() ->
                confirm("清空本机对话和草稿？","模型设置和密钥会保留。",this::forgetChats)));
        page.addView(option("bin","清除本机数据",RED,() ->
                confirm("清除本机数据？","将删除所有对话、密钥和电脑连接设置，无法恢复。",this::reset)));
    }

    private void pickModel() {
        if (!canNavigate()) return;
        JSONArray ids = state.optJSONArray("models");
        if (get("model").isEmpty()) { change(MODELS); return; }
        if (ids == null || ids.length() == 0) ids = new JSONArray().put(get("model"));
        String[] list = new String[ids.length()];
        int selected = -1;
        for(int i=0;i<list.length;i++) {
            list[i] = ids.optString(i);
            if (get("model").equals(list[i])) selected = i;
        }
        new AlertDialog.Builder(this).setTitle("选择模型").setSingleChoiceItems(list,selected,(d,i) -> {
            d.dismiss();
            set("model",list[i]); persist(); change(HOME);
        }).setNeutralButton("模型设置",(d,w) -> change(MODELS)).show();
    }

    private void settings(LinearLayout page) {
        page.addView(label(get("key").isEmpty() ? "选择一个模型后，就可以开始对话。你的草稿会保留。" :
                "切换模型会保留当前对话。密钥加密保存在这台手机上。",15,MUTE,false));
        EditText url = field(page,"服务地址","https://example.com/v1",get("base"),false);
        EditText key = field(page,"API Key",get("key").isEmpty() ? "输入密钥" : "已保存，留空保留原密钥","",true);
        EditText model = field(page,"模型 ID","可手动填写，或从列表选择",get("model"),false);
        gap(page,8);
        page.addView(label("支持兼容 OpenAI Chat Completions 的服务。发送时，问题和最近的对话会交给你选择的服务处理。",13,MUTE,false));
        gap(page,12);
        TextView status = label("",14,RED,false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        page.addView(status);
        page.addView(button("获取模型并选择",true,() -> configure(url,key,model,true,status)));
        gap(page,10);
        page.addView(button("保存并返回对话",false,() -> configure(url,key,model,false,status)));
        gap(page,20); line(page); gap(page,18);
        TextView balance = label(usage.isEmpty() ? "部分服务支持查看账户余额和用量。" : usage,14,MUTE,false);
        page.addView(balance); gap(page,10);
        page.addView(button("查询余额和用量",false,() -> {
            if (get("key").isEmpty()) { toast("请先保存模型设置。"); return; }
            if (!url.getText().toString().equals(get("base")) || key.length() != 0) {
                toast("地址或密钥有改动，请先保存。"); return;
            }
            fetch("usage",get("base"),get("key"),null,status,data -> {
                usage = Relay.usage(data); balance.setText(usage);
            });
        }));
    }

    private void configure(EditText url, EditText input, EditText model, boolean discover, TextView status) {
        if (request != null) return;
        try {
            String base = Relay.base(url.getText().toString());
            String supplied = input.getText().toString().trim();
            if (!base.equals(get("base")) && supplied.isEmpty() && !get("key").isEmpty())
                throw new Relay.Problem("更换地址必须重新填写密钥。");
            String key = supplied.isEmpty() ? get("key") : supplied;
            Relay.checkKey(key);
            String id = model.getText().toString().trim();
            if (!discover && !Relay.validModel(id)) throw new Relay.Problem("请填写模型 ID 或先获取模型。");
            boolean changed = !base.equals(get("base")) || !key.equals(get("key"));
            Runnable next = () -> {
                hideKeys();
                if (discover) {
                    fetch("models",base,key,null,status,data -> {
                        String[] list = Relay.models(data);
                        new AlertDialog.Builder(this).setTitle("选择并保存对话模型")
                            .setItems(list,(d,i) -> save(base,key,list[i],modelList(list),changed))
                            .setNegativeButton("取消",null).show();
                    });
                } else save(base,key,id,changed ? new JSONArray() : state.optJSONArray("models"),changed);
            };
            if (changed && !get("key").isEmpty())
                confirm("切换服务或账号？","成功保存新配置后，将清空本机旧会话和草稿，避免发给新账号。",next);
            else next.run();
        } catch (Relay.Problem e) { status.setText(e.getMessage()); }
    }

    private static JSONArray modelList(String[] items) {
        JSONArray list = new JSONArray();
        for(String item : items) list.put(item);
        return list;
    }

    private void save(String base,String key,String id,JSONArray list,boolean changed) {
        if (changed) {
            if (!get("key").isEmpty()) draft = "";
            drafts.clear();
            position = 0; usage = ""; set("chats",new JSONArray());
        }
        set("base",base); set("key",key); set("model",id); set("models",list);
        persist(); change(HOME);
    }

    private void send() {
        if (request != null) return;
        draft = composer.getText().toString().trim();
        if (draft.isEmpty()) { toast("请先输入消息。"); return; }
        if (get("key").isEmpty() || get("model").isEmpty()) { change(MODELS); return; }
        if (position >= chats().length() && chats().length() >= 20) {
            toast("本机已有 20 个会话，请先清理历史。"); return;
        }
        if (history().length() >= 80) { toast("该会话已完成 40 轮，请新建会话。"); return; }
        final String text = draft;
        try {
            JSONObject payload = Relay.payload(get("model"),history(),text);
            hideKeys(); notice = "";
            fetch("chat/completions",get("base"),get("key"),payload,null,data -> {
                String reply = Relay.answer(data);
                JSONArray h = history();
                h.put(Relay.message("user",text)); h.put(Relay.message("assistant",reply));
                if (position == chats().length()) chats().put(h);
                draft = ""; drafts.delete(position); newAnswer = true; persist(); render();
            });
            render();
        } catch (Exception e) { toast("消息生成失败，请缩短内容。"); }
    }

    interface Completion { void accept(JSONObject data) throws Exception; }
    private void fetch(String route,String base,String key,JSONObject body,TextView status,Completion done) {
        if (request != null) { toast("请求进行中。"); return; }
        Relay active = new Relay(); request = active; busyStatus = status;
        if (status != null) { status.setTextColor(INK); status.setText("正在连接…"); }
        worker.execute(() -> {
            try {
                JSONObject data = active.call(base,key,route,body);
                runOnUiThread(() -> {
                    if (request != active || isDestroyed() || isFinishing()) return;
                    request = null; busyStatus = null;
                    if (status != null) { status.setText(""); status.setTextColor(RED); }
                    try { done.accept(data); } catch (Exception e) { fail(status,e); }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (request != active || isDestroyed() || isFinishing()) return;
                    request = null; busyStatus = null; fail(status,e);
                });
            }
        });
    }
    private void fail(TextView status, Exception e) {
        String msg = e instanceof Relay.Problem ? e.getMessage() :
                e instanceof JSONException ? "响应格式不兼容，请检查模型服务和设置。" :
                "无法完成请求，请检查网络、证书和地址。";
        if (status == null) {
            notice = msg + " 草稿已保留，请先核对用量。"; render();
        } else { status.setTextColor(RED); status.setText(msg); }
    }
    private void cancel() {
        Relay old = request; request = null;
        if (old != null) new Thread(old::stop).start();
        if (busyStatus != null) {
            busyStatus.setText("查询已停止。");
            busyStatus.setTextColor(MUTE);
            busyStatus = null;
            return;
        }
        notice = "已停止等待，服务端可能仍会计费。";
        render();
    }
    @Override protected void onPause() {
        if (opening != null && opening.isAttachedToWindow()) opening.finish();
        super.onPause();
    }
    @Override protected void onDestroy() {
        if (request != null) { Relay old = request; request = null; busyStatus = null; new Thread(old::stop).start(); }
        worker.shutdownNow(); super.onDestroy();
    }
}
