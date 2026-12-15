package com.hlhaya.porta;


import android.content.Intent;
import android.net.Uri;
import android.speech.RecognizerIntent;

import java.io.InputStream;
import java.util.Locale;
import java.util.ArrayList;
import java.util.concurrent.Executor;

/** 系统选择器结果只回到发起选择的编辑框。不得自动发送、自动读取剪贴板或保留录音。 */
final class DraftInputs {
    private static final int DOCUMENT=76, VOICE=77;
    enum Issue { CANCELLED, UNAVAILABLE, INVALID, BUSY }
    interface Listener {
        void ready(Preview preview);
        void failed(Issue issue);
    }
    interface Host {
        void startActivityForResult(Intent intent,int code);
        boolean isDestroyed();
        boolean isFinishing();
        android.content.ContentResolver getContentResolver();
        void runOnUiThread(Runnable action);
    }
    interface Target {
        boolean isEnabled();
        boolean isAttachedToWindow();
        String getText();
        void setText(String text);
    }
    private final Host app;
    private final Executor worker;
    private Listener waiting;
    private Target target;
    private int request, generation;

    DraftInputs(Host app,Executor worker) { this.app=app; this.worker=worker; }
    final class Preview {
        final DraftMaterial material;
        private final Target field;
        private final int token;
        private Preview(DraftMaterial material,Target field,int token) {
            this.material=material; this.field=field; this.token=token;
        }
        boolean insert(int page,int from,int to) {
            if(!current(token,field) || page<0 || page>=material.pages.size()) return false;
            String text=material.pages.get(page);
            if(from<0 || to>text.length() || from>=to || Character.isLowSurrogate(text.charAt(from)) ||
                    (to<text.length() && Character.isLowSurrogate(text.charAt(to)))) return false;
            try {
                String value=DraftMaterial.append(field.getText().toString(),text.substring(from,to));
                generation++;
                field.setText(value);

                return true;
            } catch(java.io.IOException e) { return false; }
        }
        void discard() { if(generation==token) generation++; }
    }
    void document(Target field,Listener listener) {
        Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/*","application/json","application/xml",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document","application/octet-stream"});
        launch(field,listener,DOCUMENT,pick);
    }
    // 离线偏好由外部识别器决定，不能向用户承诺不联网。
    void dictate(Target field,Listener listener) {
        Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE,Locale.getDefault().toLanguageTag())
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);
        launch(field,listener,VOICE,intent);
    }
    private void launch(Target field,Listener listener,int code,Intent intent) {
        if(request!=0 || !current(generation,field)) { listener.failed(Issue.BUSY); return; }
        generation++;
        waiting=listener; target=field; request=code;
        try { app.startActivityForResult(intent,code); }
        catch(RuntimeException e) { reset(); listener.failed(Issue.UNAVAILABLE); }
    }
    private boolean current(int token,Target field) {
        return token==generation && !app.isDestroyed() && !app.isFinishing() && field!=null &&
                field.isEnabled() && field.isAttachedToWindow();
    }
    private void reset() { waiting=null; target=null; request=0; }
    void result(int code,int status,Intent data) {
        if(code!=request || request==0) return;
        final int token=generation;
        final Target field=target;
        final Listener listener=waiting;
        reset();
        if(!current(token,field)) return;
        if(status!=-1 || data==null) { listener.failed(Issue.CANCELLED); return; }
        if(code==VOICE) {
            DraftMaterial words;
            try {
                ArrayList<String> values=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                words=DraftMaterial.speech(values==null || values.isEmpty()?null:values.get(0));
            } catch(Exception e) { listener.failed(Issue.INVALID); return; }
            listener.ready(new Preview(words,field,token));
            return;
        }
        Uri uri=data.getData();
        if(uri==null || !"content".equals(uri.getScheme())) { listener.failed(Issue.INVALID); return; }
        worker.execute(()->{
            DraftMaterial value;
            try(InputStream in=app.getContentResolver().openInputStream(uri)) { value=DraftMaterial.read(in); }
            catch(Exception e) {
                app.runOnUiThread(()->{ if(current(token,field)) listener.failed(Issue.INVALID); });
                return;
            }
            app.runOnUiThread(()->{
                if(current(token,field)) listener.ready(new Preview(value,field,token));
            });
        });
    }
}
