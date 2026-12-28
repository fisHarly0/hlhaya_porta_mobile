package com.hlhaya.porta;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.MediaStore;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

/** Pure helpers for multi-image decks, image-only prompts, plaza vision guard, picker ClipData, and camera capture. */
public final class PhotoCapture {
    public static final int MAX_PHOTOS = 20;
    static final int MAX_TOTAL_BYTES = 20 * 1024 * 1024;
    private static final int MAX_URI_SCAN = 48;

    static final String IMAGE_ONLY_PROMPT = "请识别并描述这张图片的内容。";
    static final String MULTI_IMAGE_ONLY_PROMPT = "请结合这几张图片的内容进行识别与解答。";
    static final String IMAGE_ONLY_SHOWN = "[图片] 识别图片";
    static final String PLAZA_TEXT_ONLY_MSG = "当前广场直连会话暂仅支持文字，请在「账号与通道」切换到通道密钥后使用识图。";
    static final String MAX_PHOTOS_MSG = "单次最多添加 " + MAX_PHOTOS + " 张图片。";
    static final String MAX_BYTES_MSG = "单次图片总大小已达上限，请精简后再添加。";

    private PhotoCapture() { }

    static String resolvePrompt(String rawDraft, boolean hasPhoto) {
        return resolvePrompt(rawDraft, hasPhoto ? 1 : 0);
    }

    static String resolvePrompt(String rawDraft, int photoCount) {
        String trimmed = rawDraft == null ? "" : rawDraft.trim();
        if (!trimmed.isEmpty() || photoCount <= 0) return trimmed;
        return photoCount == 1 ? IMAGE_ONLY_PROMPT : MULTI_IMAGE_ONLY_PROMPT;
    }

    static String resolveShown(String rawDraft, boolean hasPhoto) {
        return resolveShown(rawDraft, hasPhoto ? 1 : 0);
    }

    static String resolveShown(String rawDraft, int photoCount) {
        String trimmed = rawDraft == null ? "" : rawDraft.trim();
        if (photoCount <= 0) return trimmed;
        if (trimmed.isEmpty()) {
            return photoCount == 1 ? IMAGE_ONLY_SHOWN : "[图片] 识别 " + photoCount + " 张图片";
        }
        return "[图片] " + trimmed;
    }

    static Intent createPickIntent() {
        return new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .setType("image/*")
            .addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
    }

    static List<Uri> extractContentUris(Intent data) {
        if (data == null) return Collections.emptyList();
        LinkedHashSet<Uri> out = new LinkedHashSet<>();
        ClipData clip = data.getClipData();
        if (clip != null) {
            int n = Math.min(clip.getItemCount(), MAX_URI_SCAN);
            for (int i = 0; i < n; i++) {
                ClipData.Item item = clip.getItemAt(i);
                Uri u = item == null ? null : item.getUri();
                if (u != null && "content".equals(u.getScheme())) out.add(u);
            }
        }
        Uri single = data.getData();
        if (single != null && "content".equals(single.getScheme()) && out.size() < MAX_URI_SCAN) {
            out.add(single);
        }
        return out.isEmpty() ? Collections.emptyList() : new ArrayList<>(out);
    }

    static List<Uri> filterContentUris(List<Uri> uris) {
        if (uris == null || uris.isEmpty()) return Collections.emptyList();
        LinkedHashSet<Uri> out = new LinkedHashSet<>();
        for (Uri u : uris) {
            if (u != null && "content".equals(u.getScheme())) {
                out.add(u);
                if (out.size() >= MAX_URI_SCAN) break;
            }
        }
        return out.isEmpty() ? Collections.emptyList() : new ArrayList<>(out);
    }

    static final class Deck {
        enum AddResult { ADDED, LIMIT_COUNT, LIMIT_BYTES }

        private final List<PhotoData> items = new ArrayList<>(MAX_PHOTOS);

        int count() { return items.size(); }
        boolean isEmpty() { return items.isEmpty(); }
        int remainingSlots() { return Math.max(0, MAX_PHOTOS - items.size()); }

        int totalBytes() {
            int sum = 0;
            for (PhotoData d : items) if (d.jpeg != null) sum += d.jpeg.length;
            return sum;
        }

        AddResult add(PhotoData photo) {
            if (photo == null) return AddResult.LIMIT_BYTES;
            if (items.size() >= MAX_PHOTOS) return AddResult.LIMIT_COUNT;
            int bytes = photo.jpeg == null ? 0 : photo.jpeg.length;
            if (!items.isEmpty() && totalBytes() + bytes > MAX_TOTAL_BYTES) return AddResult.LIMIT_BYTES;
            items.add(photo);
            return AddResult.ADDED;
        }

        AddResult replaceSingle(PhotoData photo) {
            if (photo == null) return AddResult.LIMIT_BYTES;
            items.clear();
            return add(photo);
        }

        boolean removeAt(int index) {
            if (index < 0 || index >= items.size()) return false;
            items.remove(index);
            return true;
        }

        void clear() { items.clear(); }

        Bitmap firstPreview() { return items.isEmpty() ? null : items.get(0).preview; }

        List<Bitmap> previews() {
            if (items.isEmpty()) return Collections.emptyList();
            List<Bitmap> out = new ArrayList<>(items.size());
            for (PhotoData d : items) if (d.preview != null) out.add(d.preview);
            return out;
        }

        List<PhotoData> snapshot() {
            return items.isEmpty() ? Collections.emptyList() : new ArrayList<>(items);
        }

        List<String> urls() {
            if (items.isEmpty()) return Collections.emptyList();
            List<String> out = new ArrayList<>(items.size());
            for (PhotoData d : items) if (d.url != null && !d.url.isEmpty()) out.add(d.url);
            return out;
        }
    }

    static final class MergeOutcome {
        final int added;
        final String notice;
        MergeOutcome(int added, String notice) {
            this.added = added;
            this.notice = notice;
        }
    }

    static MergeOutcome mergeBatch(
        Deck deck, List<PhotoData> incoming, boolean hitCountCap, int failedCount, boolean fromShare
    ) {
        int added = 0;
        boolean countCapped = hitCountCap;
        boolean byteCapped = false;
        if (incoming != null) {
            for (PhotoData d : incoming) {
                Deck.AddResult r = deck.add(d);
                if (r == Deck.AddResult.ADDED) {
                    added++;
                } else {
                    recycleQuietly(d);
                    if (r == Deck.AddResult.LIMIT_COUNT) countCapped = true;
                    else byteCapped = true;
                }
            }
        }
        String msg = "";
        if (added > 0) {
            if (countCapped) msg = "已添加 " + added + " 张图片（单次最多 " + MAX_PHOTOS + " 张）";
            else if (byteCapped) msg = "已添加 " + added + " 张图片（总大小已达上限）";
            else if (failedCount > 0) msg = "已添加 " + added + " 张图片，" + failedCount + " 张无法读取或超限";
            else if (fromShare) msg = added == 1 ? "已导入分享图片" : "已导入 " + added + " 张分享图片";
        } else {
            if (countCapped) msg = MAX_PHOTOS_MSG;
            else if (byteCapped) msg = MAX_BYTES_MSG;
            else msg = fromShare ? "无法读取分享的图片。" : "图片处理失败或超过 2 MiB 限制。";
        }
        return new MergeOutcome(added, msg);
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

    static void recycleBitmapQuietly(Bitmap bmp) {
        if (bmp != null && !bmp.isRecycled()) {
            try { bmp.recycle(); } catch (Exception ignored) { }
        }
    }

    static void recycleQuietly(PhotoData data) {
        if (data != null) recycleBitmapQuietly(data.preview);
    }

    static void recycleBatch(List<PhotoData> list) {
        if (list == null) return;
        for (PhotoData d : list) recycleQuietly(d);
    }

    static void deleteQuietly(File file) {
        if (file != null) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }
}
