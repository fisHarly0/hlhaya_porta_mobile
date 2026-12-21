package com.hlhaya.porta;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.MediaStore;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.IOException;
import java.util.UUID;

/** Pure helpers for image-only prompts, plaza vision guard, and zero-permission FileProvider camera capture. */
final class PhotoCapture {
    static final String IMAGE_ONLY_PROMPT = "请识别并描述这张图片的内容。";
    static final String IMAGE_ONLY_SHOWN = "[图片] 识别图片";
    static final String PLAZA_TEXT_ONLY_MSG = "当前广场直连会话暂仅支持文字，请在「账号与通道」切换到通道密钥后使用识图。";

    private PhotoCapture() { }

    static String resolvePrompt(String rawDraft, boolean hasPhoto) {
        String trimmed = rawDraft == null ? "" : rawDraft.trim();
        if (trimmed.isEmpty() && hasPhoto) return IMAGE_ONLY_PROMPT;
        return trimmed;
    }

    static String resolveShown(String rawDraft, boolean hasPhoto) {
        String trimmed = rawDraft == null ? "" : rawDraft.trim();
        if (!hasPhoto) return trimmed;
        if (trimmed.isEmpty()) return IMAGE_ONLY_SHOWN;
        return "[图片] " + trimmed;
    }

    static File createTempFile(Context context) throws IOException {
        File dir = new File(context.getCacheDir(), "camera");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("camera cache dir unavailable");
        File[] stale = dir.listFiles();
        if (stale != null) {
            for (File f : stale) {
                if (f.isFile() && f.getName().startsWith("capture-")) {
                    // Remove abandoned captures before allocating a new one.
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                }
            }
        }
        return new File(dir, "capture-" + UUID.randomUUID() + ".jpg");
    }

    static Intent createCameraIntent(Context context, File target) {
        Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", target);
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        intent.putExtra(MediaStore.EXTRA_OUTPUT, uri);
        intent.setClipData(ClipData.newRawUri("photo", uri));
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return intent;
    }

    static void deleteQuietly(File file) {
        if (file != null) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }
}
