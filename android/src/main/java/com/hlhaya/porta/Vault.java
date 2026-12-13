package com.hlhaya.porta;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;

/** 凭据和会话一起保存，避免切换模型服务后把旧对话带给新账号。 */
final class Vault {
    private static final String ALIAS = "porta.private.v1";
    private final SharedPreferences prefs;

    Vault(Context context) {
        prefs = context.getSharedPreferences("private", Context.MODE_PRIVATE);
    }

    private SecretKey key(boolean create) throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(ALIAS)) return (SecretKey) ks.getKey(ALIAS, null);
        if (!create) throw new IllegalStateException();
        KeyGenerator gen = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
        return gen.generateKey();
    }

    // 所有实例共享写入顺序。重建页面和清空资料前等待旧写入结束。
    private static final java.util.concurrent.ExecutorService writer =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private static volatile java.util.concurrent.Future<?> pending;
    private static void flush() throws Exception {
        java.util.concurrent.Future<?> last=pending;
        if(last!=null) last.get();
    }
    void enqueue(JSONObject state,Runnable failed) {
        String snapshot=state.toString();
        pending=writer.submit(() -> {
            try { write(snapshot); } catch(Exception e) { failed.run(); }
        });
    }
    void open(java.util.concurrent.Executor io,java.util.function.Consumer<JSONObject> deliver) {
        io.execute(()->{
            JSONObject state;
            try { state=load(); }
            catch(Exception e) { state=null; }
            deliver.accept(state);
        });
    }

    JSONObject load() throws Exception {
        flush();
        String blob = prefs.getString("state", null);
        if (blob == null) return new JSONObject();
        String[] parts = blob.split("\\.");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(false),
                new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
        byte[] data = cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP));
        return new JSONObject(new String(data, StandardCharsets.UTF_8));
    }

    void save(JSONObject state) throws Exception { flush(); write(state.toString()); }

    private void write(String snapshot) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key(true));
        byte[] bytes = cipher.doFinal(snapshot.getBytes(StandardCharsets.UTF_8));
        String record = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP)
                + "." + Base64.encodeToString(bytes, Base64.NO_WRAP);
        if (!prefs.edit().putString("state", record).commit()) throw new java.io.IOException();
    }

    void clear() throws Exception {
        flush();
        if (!prefs.edit().clear().commit()) throw new java.io.IOException();
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        ks.deleteEntry(ALIAS);
    }
}
