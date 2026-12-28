package com.hlhaya.porta;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Private local store for EXIF-stripped sent photos, with RAM-only isolation for temporary chats. */
final class PhotoStore {
    private static final int MAX_FILES = 180;
    private static final int MAX_CACHE = 36;
    private static final int MAX_TEMP = 64;
    private static final int MAX_DECODE_EDGE = 1080;

    private final File dir;
    private final Map<String, Bitmap> tempMap = new LinkedHashMap<>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> eldest) {
            return size() > MAX_TEMP;
        }
    };
    private final Map<String, Bitmap> cache = new LinkedHashMap<>(24, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> eldest) {
            return size() > MAX_CACHE;
        }
    };

    PhotoStore(Context context) {
        this.dir = new File(context.getFilesDir(), "sent_photos");
    }

    static boolean validId(String id) {
        return id != null && id.matches("[0-9a-f]{16}");
    }

    String save(PhotoData photo, boolean temporary) {
        if (photo == null) return null;
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        if (temporary) {
            Bitmap ramBmp = decodeBoundedBytes(photo.jpeg);
            if (ramBmp == null) ramBmp = photo.preview;
            synchronized (tempMap) {
                if (ramBmp != null) tempMap.put(id, ramBmp);
            }
            return id;
        }
        if (photo.jpeg == null || photo.jpeg.length == 0) return null;
        if (!dir.exists() && !dir.mkdirs()) return null;
        File tmp = new File(dir, id + ".tmp");
        File dest = new File(dir, id + ".jpg");
        try {
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(photo.jpeg);
                out.flush();
            }
            if (!tmp.renameTo(dest)) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                return null;
            }
        } catch (IOException err) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            return null;
        }
        pruneOldFiles();
        return id;
    }

    private static Bitmap decodeBoundedBytes(byte[] jpeg) {
        if (jpeg == null || jpeg.length == 0) return null;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, opts);
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null;
        opts.inSampleSize = 1;
        while (Math.max(opts.outWidth, opts.outHeight) / opts.inSampleSize > MAX_DECODE_EDGE) {
            opts.inSampleSize *= 2;
        }
        opts.inJustDecodeBounds = false;
        return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, opts);
    }

    java.util.List<String> saveAll(java.util.List<PhotoData> photos, boolean temporary) {
        if (photos == null || photos.isEmpty()) return java.util.Collections.emptyList();
        java.util.List<String> ids = new java.util.ArrayList<>(photos.size());
        for (PhotoData p : photos) {
            String id = save(p, temporary);
            if (id != null && !id.isEmpty()) ids.add(id);
        }
        return ids;
    }

    Bitmap load(String id) {
        if (!validId(id)) return null;
        synchronized (tempMap) {
            Bitmap t = tempMap.get(id);
            if (t != null && !t.isRecycled()) return t;
        }
        synchronized (cache) {
            Bitmap c = cache.get(id);
            if (c != null && !c.isRecycled()) return c;
        }
        File file = new File(dir, id + ".jpg");
        if (!file.isFile() || file.length() <= 0L) return null;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null;
        opts.inSampleSize = 1;
        while (Math.max(opts.outWidth, opts.outHeight) / opts.inSampleSize > MAX_DECODE_EDGE) {
            opts.inSampleSize *= 2;
        }
        opts.inJustDecodeBounds = false;
        Bitmap decoded = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        if (decoded != null) {
            synchronized (cache) { cache.put(id, decoded); }
        }
        return decoded;
    }

    void clearTemp() {
        synchronized (tempMap) { tempMap.clear(); }
    }

    private void pruneOldFiles() {
        File[] files = dir.listFiles((d, name) -> name.endsWith(".jpg"));
        if (files == null || files.length <= MAX_FILES) return;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified));
        int removeCount = files.length - MAX_FILES;
        for (int i = 0; i < removeCount; i++) {
            //noinspection ResultOfMethodCallIgnored
            files[i].delete();
        }
    }
}
