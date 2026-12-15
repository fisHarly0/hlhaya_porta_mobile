package com.hlhaya.porta;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;

/** 每次只读写用户在系统选择器指定的文件。不索取目录权限或保留 URI 授权。 */
final class ChatFiles {
    private static final int INSERT=71, EXPORT=72, PHOTO=73, SAVE_BYTES=76, OPEN_BYTES=77;
    private final Activity app;
    private final Executor io;
    private final Consumer<String> toast;
    final DraftInputs inputs;
    private String markdown, savedNotice;
    private byte[] outgoing;
    private int incomingLimit;
    private Consumer<byte[]> incoming;
    private EditText destination;
    ChatFiles(Activity app,Executor io,Consumer<String> toast) {
        this.app=app; this.io=io; this.toast=toast;
        inputs=new DraftInputs(app,io);
    }

    PhotoAttachment photo;
    boolean loading;
    private int generation;
    private Consumer<PhotoAttachment> preview;

    void clearPhoto() {
        generation++;
        photo=null; loading=false; preview=null;
    }
    void picture(EditText target,Consumer<PhotoAttachment> show) {
        if(loading) { toast.accept("图片正在处理。"); return; }
        destination=target;
        preview=show;
        launch(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*"),PHOTO);
    }
    void insert(EditText target) {
        destination=target;
        Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/*","application/json"});
        launch(picker,INSERT);
    }

    static String markdown(String title,JSONArray history) {
        StringBuilder s=new StringBuilder("# ").append(title.replace('\n',' ')).append("\n");
        for(int i=0;i<history.length();i++) {
            JSONObject m=history.optJSONObject(i);
            s.append("\n## ").append("user".equals(m.optString("role"))?"我":"Porta")
                .append("\n\n").append(m.optString("content")).append('\n');
        }
        return s.toString();
    }

    void export(String title,JSONArray history) {
        markdown=markdown(title,history);
        Intent picker=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/markdown").putExtra(Intent.EXTRA_TITLE,"Porta-"+System.currentTimeMillis()+".md");
        launch(picker,EXPORT);
    }
    void saveBytes(String filename,String mime,byte[] payload,String successText) {
        outgoing=payload; savedNotice=successText;
        Intent picker=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(mime).putExtra(Intent.EXTRA_TITLE,filename);
        launch(picker,SAVE_BYTES);
    }
    void openBytes(int maxBytes,Consumer<byte[]> onLoaded) {
        incomingLimit=maxBytes; incoming=onLoaded;
        launch(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),OPEN_BYTES);
    }

    private void launch(Intent picker,int code) {
        try { app.startActivityForResult(picker,code); }
        catch(ActivityNotFoundException|SecurityException e) {
            toast.accept("无法打开系统文件选择器。");
            markdown=null; destination=null; preview=null; outgoing=null; savedNotice=null; incoming=null;
        }
    }

    static byte[] bytes(InputStream stream,int limit) throws IOException {
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        byte[] block=new byte[4096];
        for(int n;(n=stream.read(block))!=-1;) {
            if(data.size()+n>limit) throw new IOException();
            data.write(block,0,n);
        }
        return data.toByteArray();
    }
    static String read(InputStream stream) throws IOException {
        String value=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes(stream,32000))).toString();
        if(value.startsWith("\ufeff")) value=value.substring(1);
        if(value.trim().isEmpty() || value.indexOf('\0')!=-1 || value.length()>8000) throw new IOException();
        return value;
    }

    void result(int request,int status,Intent data) {
        inputs.result(request,status,data);
        if(request==SAVE_BYTES || request==OPEN_BYTES) {
            byte[] payload=outgoing; String notice=savedNotice;
            int limit=incomingLimit; Consumer<byte[]> cb=incoming;
            outgoing=null; savedNotice=null; incoming=null;
            if(status!=Activity.RESULT_OK || data==null) return;
            Uri uri=data.getData();
            if(uri==null || !"content".equals(uri.getScheme())) { toast.accept("请选择有效的文件。"); return; }
            if(request==SAVE_BYTES && payload!=null) {
                io.execute(()->{
                    try(OutputStream out=app.getContentResolver().openOutputStream(uri,"wt")) { out.write(payload); }
                    catch(Exception e) { app.runOnUiThread(()->toast.accept("写入失败，请检查目标文件夹和存储空间。")); return; }
                    app.runOnUiThread(()->toast.accept(notice!=null?notice:"文件已保存。"));
                });
            } else if(request==OPEN_BYTES && cb!=null) {
                io.execute(()->{
                    try(InputStream in=app.getContentResolver().openInputStream(uri)) {
                        byte[] raw=bytes(in,limit);
                        app.runOnUiThread(()->cb.accept(raw));
                    } catch(Exception e) {
                        app.runOnUiThread(()->toast.accept("读取失败，请检查文件权限或大小限制（最多 "+(limit/1048576)+" MB）。"));
                    }
                });
            }
            return;
        }
        if(request!=INSERT && request!=EXPORT && request!=PHOTO) return;
        Consumer<PhotoAttachment> show=preview;
        preview=null;
        EditText field=destination;
        String output=markdown;
        destination=null; markdown=null;
        if(status!=Activity.RESULT_OK || data==null) return;
        Uri uri=data.getData();
        if(uri==null || !"content".equals(uri.getScheme()) || (request==EXPORT?output==null:field==null)) {
            toast.accept("文件还没有处理，请重新选择。"); return;
        }
        if(request==PHOTO) {
            if(show==null) return;
            int token=++generation;
            loading=true;
            io.execute(()->{
                PhotoAttachment decoded=null;
                try(InputStream in=app.getContentResolver().openInputStream(uri)) {
                    decoded=PhotoAttachment.read(in);
                } catch(Exception | OutOfMemoryError ignored) { /* 保留已有附件，允许换一张。 */ }
                PhotoAttachment result=decoded;
                app.runOnUiThread(()->{
                    if(token!=generation) return;
                    loading=false;
                    if(!field.isAttachedToWindow() || !field.isEnabled()) return;
                    if(result==null) { toast.accept("无法读取图片。请换一张 12 MB 以内的较小图片。"); return; }
                    photo=result;
                    show.accept(result);
                });
            });
            return;
        }
        io.execute(()->{
            try {
                if(request==INSERT) {
                    String value;
                    try(InputStream in=app.getContentResolver().openInputStream(uri)) { value=read(in); }
                    app.runOnUiThread(()->{
                        if(!field.isAttachedToWindow() || !field.isEnabled()) return;
                        String append=field.length()==0 ? value : "\n\n"+value;
                        if(append.length()+field.length()>8000) { toast.accept("加上草稿后超过 8000 字，未插入。"); return; }
                        field.append(append);
                        field.setSelection(field.length());
                        toast.accept("已插入草稿，检查内容后再发送。");
                    });
                } else {
                    try(OutputStream out=app.getContentResolver().openOutputStream(uri,"wt")) {
                        out.write(output.getBytes(StandardCharsets.UTF_8));
                    }
                    app.runOnUiThread(()->toast.accept("已导出 Markdown 文件。"));
                }
            } catch(Exception e) {
                app.runOnUiThread(()->toast.accept(request==INSERT?
                    "请选择 8000 字以内的 UTF-8 文本。":"无法写入，请检查目标文件夹和存储空间。"));
            }
        });
    }
}
