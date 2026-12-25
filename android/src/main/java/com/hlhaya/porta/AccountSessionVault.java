package com.hlhaya.porta;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;

/**
 * Hardware-backed Android Keystore AES-256-GCM encrypted store for hlhaya session restoration.
 * Strictly separated from local Vault/spaces.local. Stores only refresh token and non-secret selection metadata;
 * never stores plaintext passwords or raw sk-... API keys.
 */
final class AccountSessionVault {
    private static final String ALIAS = "porta.account.session.v1";
    private static final String PREF_NAME = "porta_account_session";
    private static final String KEY_BLOB = "blob";

    static final class Saved {
        final String refreshToken;
        final long activeKeyId;
        final long groupId;
        final String model;
        final String email;
        final String username;

        Saved(String refreshToken, long activeKeyId, long groupId, String model, String email, String username) {
            this.refreshToken = refreshToken == null ? "" : refreshToken;
            this.activeKeyId = activeKeyId;
            this.groupId = groupId;
            this.model = model == null ? "" : model;
            this.email = email == null ? "" : email;
            this.username = username == null ? "" : username;
        }
    }

    private final SharedPreferences prefs;
    private final ExecutorService writer = Executors.newSingleThreadExecutor();
    private final AtomicLong writeEpoch = new AtomicLong();

    AccountSessionVault(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    long currentEpoch() { return writeEpoch.get(); }

    void saveAsync(Saved saved, long expectedEpoch) {
        if (saved == null || saved.refreshToken.isEmpty() || writer.isShutdown()) return;
        try {
            writer.execute(() -> saveIfEpoch(saved, expectedEpoch));
        } catch (Exception ignored) { }
    }

    synchronized void saveIfEpoch(Saved saved, long expectedEpoch) {
        if (saved == null || saved.refreshToken.isEmpty() || writeEpoch.get() != expectedEpoch) return;
        saveLocked(saved);
    }

    void clearAndAdvanceEpoch() {
        writeEpoch.incrementAndGet();
        if (writer.isShutdown()) {
            clearLocked();
            return;
        }
        try { writer.execute(this::clearLocked); } catch (Exception ignored) { }
    }

    void close() {
        writer.shutdown();
    }

    private SecretKey secretKey(boolean create) throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(ALIAS)) return (SecretKey) ks.getKey(ALIAS, null);
        if (!create) return null;
        KeyGenerator gen = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
        return gen.generateKey();
    }

    private void deleteKeyQuietly() {
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (ks.containsAlias(ALIAS)) ks.deleteEntry(ALIAS);
        } catch (Exception ignored) { }
    }

    private String encryptRecord(byte[] plain) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, secretKey(true));
        byte[] encrypted = cipher.doFinal(plain);
        return Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP)
            + "." + Base64.encodeToString(encrypted, Base64.NO_WRAP);
    }

    synchronized void save(Saved saved) {
        if (saved == null || saved.refreshToken.isEmpty()) {
            clear();
            return;
        }
        saveLocked(saved);
    }

    private void saveLocked(Saved saved) {
        try {
            JSONObject obj = new JSONObject()
                .put("rt", saved.refreshToken)
                .put("keyId", saved.activeKeyId)
                .put("groupId", saved.groupId)
                .put("model", saved.model)
                .put("email", saved.email)
                .put("username", saved.username);
            byte[] plain = obj.toString().getBytes(StandardCharsets.UTF_8);
            String record;
            try {
                record = encryptRecord(plain);
            } catch (Exception staleKey) {
                deleteKeyQuietly();
                record = encryptRecord(plain);
            }
            prefs.edit().putString(KEY_BLOB, record).commit();
        } catch (Exception ignored) { }
    }

    synchronized Saved load() {
        String blob = prefs.getString(KEY_BLOB, null);
        if (blob == null || blob.isEmpty()) return null;
        try {
            String[] parts = blob.split("\\.", 2);
            if (parts.length != 2) return null;
            SecretKey key = secretKey(false);
            if (key == null) return null;
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
            byte[] plain = cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP));
            JSONObject obj = new JSONObject(new String(plain, StandardCharsets.UTF_8));
            String rt = obj.optString("rt", "").trim();
            if (rt.isEmpty()) return null;
            return new Saved(
                rt,
                obj.optLong("keyId", 0L),
                obj.optLong("groupId", 0L),
                obj.optString("model", ""),
                obj.optString("email", ""),
                obj.optString("username", "")
            );
        } catch (Exception corrupted) {
            clear();
            return null;
        }
    }

    synchronized void clear() {
        writeEpoch.incrementAndGet();
        clearLocked();
    }

    private synchronized void clearLocked() {
        try { prefs.edit().clear().commit(); } catch (Exception ignored) { }
    }
}
