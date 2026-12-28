package com.hlhaya.porta;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Pure Java helper routines extracted from PortaController so the controller stays under 500 lines.
 * Handles background photo/archive decoding, per-chat model lookup, and scrubbed diagnostics text.
 */
final class PortaControllerSupport {
    private PortaControllerSupport() { }

    private static final String[] LOOK_KEYS = {"theme", "contrast", "speed", "glass", "terminalDark", "intro", "introSeen"};

    /**
     * Appearance is device-wide, not per account space: a background account restore must never
     * flip theme or motion speed mid-launch. Legacy per-space looks migrate once into the root.
     */
    static JSONObject look(Spaces spaces) {
        JSONObject root = spaces.local;
        if (!root.optBoolean("globalLook") && spaces.linked()) {
            try {
                for (String k : LOOK_KEYS) if (spaces.active.has(k)) root.put(k, spaces.active.opt(k));
                root.put("globalLook", true);
            } catch (Exception ignored) { }
        }
        return root;
    }

    static JSONObject preferences(Spaces spaces) throws org.json.JSONException {
        JSONObject s = look(spaces);
        return new JSONObject()
            .put("theme", s.optInt("theme", 1))
            .put("contrast", s.optDouble("contrast", 1))
            .put("speed", s.optDouble("speed", 1))
            .put("glass", s.optBoolean("glass", true))
            .put("terminalDark", s.optBoolean("terminalDark"))
            .put("intro", s.optBoolean("intro", true))
            .put("introSeen", s.optBoolean("introSeen"))
            .put("stream", spaces.active.optBoolean("stream", true));
    }

    static JSONArray versions(JSONArray history) throws org.json.JSONException {
        JSONArray out = new JSONArray();
        for (int i = 1; i < history.length(); i += 2) {
            JSONObject row = history.getJSONObject(i);
            JSONArray others = row.optJSONArray("otherAnswers");
            out.put(new JSONObject()
                .put("line", i)
                .put("count", 1 + (others == null ? 0 : others.length()))
                .put("selected", row.optInt("answerIndex")));
        }
        return out;
    }

    static boolean containsModel(JSONArray models, String model) {
        if (models == null || model == null || model.isEmpty()) return false;
        for (int i = 0; i < models.length(); i++) {
            if (model.equals(models.optString(i, ""))) return true;
        }
        return false;
    }

    static String diagnosticReport(
        String space, String model, boolean ready, boolean generating,
        boolean isPlaza, int messageCount, PortaTurnExtras extras
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("space=").append(space).append('\n');
        sb.append("model=").append(model.isEmpty() ? "(none)" : model).append('\n');
        sb.append("plaza=").append(isPlaza).append('\n');
        sb.append("ready=").append(ready).append('\n');
        sb.append("generating=").append(generating).append('\n');
        sb.append("messages=").append(messageCount).append('\n');
        sb.append("queueSize=").append(extras.queuedSnapshot().size()).append('\n');
        sb.append("queuePaused=").append(extras.isQueuePaused()).append('\n');
        sb.append("lastTurnMs=").append(extras.lastTurnMs()).append('\n');
        sb.append("hasInterrupted=").append(extras.interrupted() != null).append('\n');
        List<String> events = extras.recentEvents();
        if (!events.isEmpty()) {
            sb.append("recentEvents:\n");
            for (String e : events) sb.append("  ").append(e).append('\n');
        }
        return PortaTurnExtras.scrubSensitive(sb.toString());
    }

    static void decodeCameraFile(
        File cam, Consumer<PhotoData> onOk, Consumer<String> onErr, Runnable onPost
    ) {
        try (InputStream in = new FileInputStream(cam)) {
            PhotoData d = PhotoData.read(in);
            onOk.accept(d);
        } catch (Exception e) {
            onErr.accept("照片处理失败，请重试。");
        } finally {
            PhotoCapture.deleteQuietly(cam);
            if (onPost != null) onPost.run();
        }
    }

    static void decodeBitmap(
        Bitmap bmp, boolean recycleSrc, Consumer<PhotoData> onOk, Consumer<String> onErr
    ) {
        try {
            PhotoData d = PhotoData.fromOwnedBitmap(bmp, recycleSrc);
            onOk.accept(d);
        } catch (Exception e) {
            onErr.accept("图片处理失败，请重试。");
        }
    }

    static void handleUriResult(
        Context ctx, int code, Uri uri, JSONObject exportCopy, String scope, String secret,
        Consumer<ProjectArchive.Import> onImport,
        Consumer<String> onNotice, Consumer<String> onError
    ) {
        try {
            if (code == 79) {
                byte[] bytes = ProjectArchive.seal(exportCopy, secret);
                try (OutputStream out = ctx.getContentResolver().openOutputStream(uri, "wt")) {
                    out.write(bytes);
                }
                onNotice.accept("项目已导出。");
            } else try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
                onImport.accept(ProjectArchive.read(PhotoData.bytes(in, 32 * 1024 * 1024), scope, secret));
            }
        } catch (Exception error) {
            onError.accept("文件处理失败。");
        }
    }

    static final class DecodedBatch {
        final java.util.List<PhotoData> photos;
        final boolean truncatedByLimit;
        final int failedCount;
        DecodedBatch(java.util.List<PhotoData> photos, boolean truncatedByLimit, int failedCount) {
            this.photos = photos;
            this.truncatedByLimit = truncatedByLimit;
            this.failedCount = failedCount;
        }
    }

    static DecodedBatch decodeUriBatch(Context ctx, java.util.List<Uri> uris, int maxSlots) {
        return decodeUriBatch(ctx, uris, maxSlots, 0);
    }

    static DecodedBatch decodeUriBatch(Context ctx, java.util.List<Uri> uris, int maxSlots, int existingCount) {
        int cap = Math.max(0, maxSlots);
        java.util.List<PhotoData> out = new java.util.ArrayList<>(Math.min(uris.size(), cap));
        boolean batchCompact = (existingCount + uris.size()) > 6;
        boolean truncated = false;
        int failed = 0;
        for (Uri uri : uris) {
            if (uri == null || !"content".equals(uri.getScheme())) continue;
            if (out.size() >= cap) {
                truncated = true;
                break;
            }
            try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
                if (in == null) {
                    failed++;
                } else {
                    boolean compact = batchCompact || (existingCount + out.size()) >= 5;
                    out.add(PhotoData.read(in, compact));
                }
            } catch (Exception err) {
                failed++;
            }
        }
        return new DecodedBatch(out, truncated, failed);
    }

    static String appendDraft(String current, String incoming) {
        String add = incoming == null ? "" : incoming.trim();
        if (add.isEmpty()) return current == null ? "" : current;
        String base = current == null ? "" : current;
        String next = base.trim().isEmpty() ? add : base + "\n\n" + add;
        return next.length() > DraftMaterial.MAX_DRAFT ? next.substring(0, DraftMaterial.MAX_DRAFT) : next;
    }
}
