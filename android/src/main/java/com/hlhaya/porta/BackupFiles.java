package com.hlhaya.porta;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import java.io.*;
import java.util.concurrent.Executor;
import java.util.function.*;
import org.json.*;

/** 一次设置页有效。页面或空间变更后，选择器与后台任务都不能回写。 */
final class BackupFiles {
    private static final int WRITE=74, READ=75;
    private final Ui ui;
    private final Executor worker;
    private final BooleanSupplier current;
    private final Consumer<ChatBook> merge;
    private int awaiting;
    private boolean busy;
    private byte[] encrypted;
    private String scope;
    private ChatBook source;

    BackupFiles(Ui ui,Executor worker,BooleanSupplier current,Consumer<ChatBook> merge) {
        this.ui=ui; this.worker=worker; this.current=current; this.merge=merge;
    }
    private boolean valid() {
        return !ui.isDestroyed() && !ui.isFinishing() && current.getAsBoolean();
    }
    private void finish() {
        busy=false; awaiting=0; encrypted=null; source=null; scope=null;
    }
    private void failed(String message) {
        finish();
        if(valid()) ui.toast(message);
    }
    private void picker(int action) {
        if(!valid()) return;
        awaiting=action;
        Intent intent=action==WRITE ? new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,"Porta-"+System.currentTimeMillis()+".porta")
                : new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*");
        try { ui.startActivityForResult(intent.addCategory(Intent.CATEGORY_OPENABLE),action); }
        catch(RuntimeException e) { failed("无法打开系统文件选择器。"); }
    }
    // 消息在完成后只读。复制容器和可修改的展示字段，避免后台遍历正在编辑的数组。
    private ChatBook snapshot(ChatBook book) throws JSONException {
        ChatBook copy=new ChatBook(new JSONObject());
        for(int i=0;i<book.size();i++) {
            JSONArray msgs=new JSONArray(), from=book.messages(i);
            for(int j=0;j<from.length();j++) msgs.put(from.get(j));
            copy.chats.put(msgs);
            copy.details.put(new JSONObject(book.details.getJSONObject(i),
                    new String[]{"name","pin","archived","trash","updated"}));
        }
        return copy;
    }
    void start(boolean save,Spaces spaces,ChatBook book) { start(save,spaces,book,false); }
    void start(boolean save,Spaces spaces,ChatBook book,boolean allVersions) {
        if(busy || !valid()) return;
        busy=true;
        try {
            scope=spaces.backupScope();
            source=snapshot(book);
        } catch(Exception e) { failed("请先配置当前空间的模型服务。"); return; }
        if(!save) { picker(READ); return; }
        worker.execute(()->{
            try {
                String code=ChatArchive.code();
                byte[] bytes=ChatArchive.export(source,scope,code,allVersions);
                ui.runOnUiThread(()->{
                    if(!valid()) return;
                    encrypted=bytes;
                    PortaDialog.secretCopy(ui,"请单独保存恢复码",
                        "复制并妥善保管，丢失后无法找回。只备份已完成的文字问答、标题与标记；恢复还需要相同服务、空间和密钥。",
                        code,"已保存，选位置",()->picker(WRITE),this::finish);
                });
            } catch(Exception e) {
                ui.runOnUiThread(()->failed(e instanceof ChatArchive.Empty?"暂无可备份的完整对话。":"无法生成备份，请检查对话或文件大小（最多 4 MB）。"));
            }
        });
    }
    void result(int request,int status,Intent data) {
        if(request!=awaiting || awaiting==0 || !valid()) return;
        awaiting=0;
        if(status!=Activity.RESULT_OK) { finish(); return; }
        Uri uri=data==null?null:data.getData();
        if(uri==null || !"content".equals(uri.getScheme())) { failed("请选择有效的备份文件。"); return; }
        if(request==WRITE) {
            worker.execute(()->{
                try(OutputStream out=ui.getContentResolver().openOutputStream(uri,"wt")) { out.write(encrypted); }
                catch(Exception e) { ui.runOnUiThread(()->failed("写入失败，请检查存储空间。")); return; }
                ui.runOnUiThread(()->{ finish(); if(valid()) ui.toast("已写入加密备份。"); });
            });
            return;
        }
        PortaDialog.secretInput(ui,"验证备份","粘贴恢复码","验证",code->read(uri,code),this::finish);
    }
    private void read(Uri uri,String code) {
        worker.execute(()->{
            try(InputStream in=ui.getContentResolver().openInputStream(uri)) {
                ChatBook additions=ChatArchive.restore(ChatFiles.bytes(in,ChatArchive.MAX),scope,code,source);
                ui.runOnUiThread(()->{
                    finish();
                    if(!valid()) return;
                    if(additions.size()==0) { ui.toast("对话已存在，未作修改。"); return; }
                    PortaDialog.confirm(ui,"追加 "+additions.size()+" 条对话？",
                        "相同问答已跳过。不会覆盖现有对话、草稿或设置。",false,
                        ()->{ if(valid()) merge.accept(additions); });
                });
            } catch(Exception e) {
                ui.runOnUiThread(()->failed(e instanceof ChatArchive.DifferentSpace?"请切换到备份时使用的服务、空间和密钥。":
                    e instanceof ChatArchive.Limit?"恢复将超出对话容量。":"验证失败，请检查恢复码与文件（最多 4 MB）。"));
            }
        });
    }
}
