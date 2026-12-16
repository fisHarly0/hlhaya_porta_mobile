package com.hlhaya.porta;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Build;
import androidx.core.content.pm.PackageInfoCompat;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Network check, redirect-safe APK downloader, SHA-256 + signing-certificate verifier,
 * and local cache cleaner for Porta Android self-update.
 */
public final class AppUpdater {
    public static final String OFFICIAL_LATEST_URL =
        "https://api.hlhaya.cn/api/v1/porta/mobile/latest?platform=android&channel=stable";
    public static final String GITHUB_LATEST_URL =
        "https://api.github.com/repos/fisHarly0/hlhaya_porta_mobile/releases/latest";

    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 12000;
    private static final int DOWNLOAD_READ_TIMEOUT_MS = 25000;
    private static final int MAX_JSON_BYTES = 512 * 1024;
    private static final long MAX_APK_BYTES = 128L * 1024L * 1024L;
    private static final int MAX_REDIRECTS = 5;
    private static final String CACHE_DIR_NAME = "updates";

    public enum CheckStatus { UPDATE_AVAILABLE, UP_TO_DATE, ERROR }

    /** Raised when the same-origin APK build returned HTTP 404 (manifest rolled forward during cache window). */
    public static final class StaleReleaseException extends IOException {
        public StaleReleaseException() { super("更新包已切换至新版本，正在重新获取清单"); }
    }

    public static final class CheckResult {
        public final CheckStatus status;
        public final AppUpdateModel.Release release;
        public final String message;

        public CheckResult(CheckStatus status, AppUpdateModel.Release release, String message) {
            this.status = status;
            this.release = release;
            this.message = message == null ? "" : message;
        }
    }

    public interface ProgressListener {
        void onProgress(long downloadedBytes, long totalBytes);
        void onVerifying();
    }

    private AppUpdater() {}

    public static String readCurrentVersion(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            if (info.versionName != null && !info.versionName.trim().isEmpty()) {
                return info.versionName.trim();
            }
        } catch (Exception ignored) {}
        return "0.15.0-dev.2";
    }

    public static long readCurrentBuild(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return PackageInfoCompat.getLongVersionCode(info);
        } catch (Exception ignored) {
            return 13L;
        }
    }

    /**
     * Checks official api.hlhaya.cn first, falling back cleanly to GitHub Releases on error/404.
     */
    public static CheckResult checkLatest(String localVersion, long localBuild) {
        String ua = "PortaAndroid/" + AppUpdateModel.cleanVersionTag(localVersion);
        int officialCode = -1;
        try {
            HttpPayload res = fetchJson(OFFICIAL_LATEST_URL, ua, "application/json", false);
            officialCode = res.code;
            if (res.code == 200) {
                AppUpdateModel.Release rel = AppUpdateModel.parseOfficialJson(res.body);
                if (rel != null) {
                    if (AppUpdateModel.isNewer(rel, localVersion, localBuild)) {
                        return new CheckResult(CheckStatus.UPDATE_AVAILABLE, rel, "");
                    }
                    return new CheckResult(CheckStatus.UP_TO_DATE, rel, "当前已是最新版本");
                }
            }
        } catch (Exception ignored) {
            // Fall through to GitHub Releases fallback
        }

        try {
            HttpPayload gh = fetchJson(GITHUB_LATEST_URL, ua, "application/vnd.github+json", true);
            if (gh.code == 200) {
                AppUpdateModel.Release rel = AppUpdateModel.parseGitHubReleaseJson(gh.body);
                if (rel != null) {
                    if (AppUpdateModel.isNewer(rel, localVersion, localBuild)) {
                        return new CheckResult(CheckStatus.UPDATE_AVAILABLE, rel, "");
                    }
                    return new CheckResult(CheckStatus.UP_TO_DATE, rel, "当前已是最新版本");
                }
                return new CheckResult(CheckStatus.UP_TO_DATE, null, "当前已是最新版本");
            }
            if (gh.code == 404 && (officialCode == 404 || officialCode == -1)) {
                return new CheckResult(CheckStatus.UP_TO_DATE, null, "当前已是最新版本（暂未发布更新通道）");
            }
            return new CheckResult(CheckStatus.ERROR, null, "检查更新失败（HTTP " + gh.code + "）");
        } catch (Exception e) {
            if (officialCode == 404) {
                return new CheckResult(CheckStatus.UP_TO_DATE, null, "当前已是最新版本（官方更新源待部署）");
            }
            return new CheckResult(CheckStatus.ERROR, null, "检查更新失败，请检查网络连接");
        }
    }

    /**
     * Downloads APK with manual allowlisted redirect resolution, verifies SHA-256 and package signing certificate.
     */
    public static File downloadAndVerify(
        Context context,
        AppUpdateModel.Release release,
        long localBuild,
        AtomicBoolean cancelled,
        ProgressListener listener
    ) throws IOException {
        if (release == null || !AppUpdateModel.isAllowedUpdateHost(release.apkUrl)) {
            throw new IOException("不受信任的安装包下载地址");
        }
        if ("official".equals(release.source) && release.sha256.isEmpty()) {
            throw new IOException("官方更新清单缺少 SHA-256 校验值");
        }
        File dir = updateCacheDir(context);
        File partFile = new File(dir, "porta-update.apk.part");
        String ua = "PortaAndroid/" + AppUpdateModel.cleanVersionTag(readCurrentVersion(context));

        HttpURLConnection conn = openAllowedGet(release.apkUrl, ua, "application/vnd.android.package-archive, */*", false, DOWNLOAD_READ_TIMEOUT_MS);
        try {
            int code = conn.getResponseCode();
            if (code == 404 && "official".equals(release.source) && release.apkUrl.contains("/api/v1/porta/mobile/download/")) {
                throw new StaleReleaseException();
            }
            if (code != 200) {
                throw new IOException("下载失败（HTTP " + code + "）");
            }
            long total = conn.getContentLengthLong();
            if (total <= 0) total = release.sizeBytes;
            if (total > MAX_APK_BYTES) {
                throw new IOException("安装包体积异常，已终止下载");
            }
            String actualSha = streamAndHash(conn.getInputStream(), partFile, total, cancelled, listener);
            if (listener != null) listener.onVerifying();
            if (!release.sha256.isEmpty() && !release.sha256.equalsIgnoreCase(actualSha)) {
                deleteQuietly(partFile);
                throw new IOException("安装包 SHA-256 校验未通过，已自动删除");
            }
            verifyApkPackage(context, partFile, localBuild);

            String safeVer = release.version.replaceAll("[^0-9A-Za-z._-]", "_");
            File target = new File(dir, "porta-" + safeVer + "-" + release.build + ".apk");
            cleanOtherFiles(dir, partFile.getName());
            deleteQuietly(target);
            if (!partFile.renameTo(target)) {
                deleteQuietly(partFile);
                throw new IOException("保存安装包失败");
            }
            return target;
        } finally {
            conn.disconnect();
        }
    }

    /**
     * Streams bytes into dest while hashing with SHA-256 and enforcing size limits + cancellation.
     * Package-private so PortaSmoke can verify streaming & digest checks against a local loopback server.
     */
    static String streamAndHash(
        InputStream in,
        File dest,
        long expectedTotal,
        AtomicBoolean cancelled,
        ProgressListener listener
    ) throws IOException {
        File parent = dest.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        deleteQuietly(dest);
        MessageDigest sha;
        try {
            sha = MessageDigest.getInstance("SHA-256");
        } catch (Exception e) {
            throw new IOException("无法初始化 SHA-256 校验", e);
        }
        long downloaded = 0L;
        long lastNotifyBytes = 0L;
        byte[] buf = new byte[16 * 1024];
        try (InputStream src = in; FileOutputStream out = new FileOutputStream(dest)) {
            int n;
            while ((n = src.read(buf)) >= 0) {
                if (cancelled != null && cancelled.get()) {
                    throw new IOException("已取消下载");
                }
                if (n == 0) continue;
                downloaded += n;
                if (downloaded > MAX_APK_BYTES) {
                    throw new IOException("安装包超出允许体积上限，已终止下载");
                }
                sha.update(buf, 0, n);
                out.write(buf, 0, n);
                if (listener != null && (downloaded - lastNotifyBytes >= 65536L || (expectedTotal > 0 && downloaded >= expectedTotal))) {
                    lastNotifyBytes = downloaded;
                    listener.onProgress(downloaded, expectedTotal);
                }
            }
            out.flush();
        } catch (IOException e) {
            deleteQuietly(dest);
            throw e;
        }
        if (downloaded == 0L) {
            deleteQuietly(dest);
            throw new IOException("下载内容为空");
        }
        if (listener != null) listener.onProgress(downloaded, Math.max(expectedTotal, downloaded));
        return toHex(sha.digest());
    }

    /**
     * Verifies downloaded APK packageName, versionCode non-downgrade, and matching signing certificate.
     */
    static void verifyApkPackage(Context context, File apkFile, long localBuild) throws IOException {
        PackageManager pm = context.getPackageManager();
        int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        PackageInfo archive = pm.getPackageArchiveInfo(apkFile.getAbsolutePath(), flags);
        if (archive == null) {
            deleteQuietly(apkFile);
            throw new IOException("下载文件不是有效的 Android 安装包");
        }
        if (!context.getPackageName().equals(archive.packageName)) {
            deleteQuietly(apkFile);
            throw new IOException("安装包应用标识不匹配，已拒绝安装");
        }
        long archiveBuild = PackageInfoCompat.getLongVersionCode(archive);
        if (localBuild > 0 && archiveBuild < localBuild) {
            deleteQuietly(apkFile);
            throw new IOException("安装包版本号低于当前版本，已拒绝降级");
        }
        try {
            PackageInfo installed = pm.getPackageInfo(context.getPackageName(), flags);
            Set<String> installedDigests = certDigests(installed);
            Set<String> archiveDigests = certDigests(archive);
            if (!installedDigests.isEmpty() && !archiveDigests.isEmpty()) {
                boolean match = false;
                for (String d : archiveDigests) {
                    if (installedDigests.contains(d)) { match = true; break; }
                }
                if (!match) {
                    deleteQuietly(apkFile);
                    throw new IOException("安装包签名证书与当前应用不一致，已拒绝安装");
                }
            }
        } catch (IOException e) {
            throw e;
        } catch (Exception ignored) {
            // If OS cannot enumerate installed certs, Android PackageInstaller still enforces signature match.
        }
    }

    public static void cleanupInstalledCache(Context context, long currentBuild) {
        File dir = new File(context.getCacheDir(), CACHE_DIR_NAME);
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            String name = f.getName();
            if (name.endsWith(".part")) {
                deleteQuietly(f);
                continue;
            }
            if (name.endsWith(".apk")) {
                int dash = name.lastIndexOf('-');
                int dot = name.lastIndexOf('.');
                if (dash > 0 && dot > dash) {
                    try {
                        long cachedBuild = Long.parseLong(name.substring(dash + 1, dot));
                        if (cachedBuild > 0 && cachedBuild <= currentBuild) {
                            deleteQuietly(f);
                        }
                    } catch (Exception ignored) {
                        deleteQuietly(f);
                    }
                }
            }
        }
    }

    private static File updateCacheDir(Context context) {
        File dir = new File(context.getCacheDir(), CACHE_DIR_NAME);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private static void cleanOtherFiles(File dir, String keepName) {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (!f.getName().equals(keepName)) deleteQuietly(f);
        }
    }

    private static HttpPayload fetchJson(String url, String ua, String accept, boolean githubHeaders) throws IOException {
        HttpURLConnection conn = openAllowedGet(url, ua, accept, githubHeaders, READ_TIMEOUT_MS);
        try {
            int code = conn.getResponseCode();
            InputStream stream = code >= 200 && code < 400 ? conn.getInputStream() : conn.getErrorStream();
            String body = stream == null ? "" : readBoundedUtf8(stream, MAX_JSON_BYTES);
            return new HttpPayload(code, body);
        } finally {
            conn.disconnect();
        }
    }

    private static HttpURLConnection openAllowedGet(
        String initialUrl,
        String ua,
        String accept,
        boolean githubHeaders,
        int readTimeoutMs
    ) throws IOException {
        String current = initialUrl;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            if (!AppUpdateModel.isAllowedUpdateHost(current)) {
                throw new IOException("拒绝重定向至不受信任的地址");
            }
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setRequestMethod("GET");
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(readTimeoutMs);
            conn.setRequestProperty("User-Agent", ua);
            conn.setRequestProperty("Accept", accept);
            if (githubHeaders && hop == 0) {
                conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            }
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.trim().isEmpty()) {
                    throw new IOException("重定向目标为空");
                }
                current = URI.create(current).resolve(loc.trim()).toString();
                continue;
            }
            return conn;
        }
        throw new IOException("重定向次数过多");
    }

    private static String readBoundedUtf8(InputStream in, int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int total = 0;
        try (InputStream src = in) {
            int n;
            while ((n = src.read(buf)) >= 0) {
                total += n;
                if (total > maxBytes) throw new IOException("响应体积超限");
                out.write(buf, 0, n);
            }
        }
        return out.toString(StandardCharsets.UTF_8.name());
    }

    @SuppressWarnings("deprecation")
    private static Set<String> certDigests(PackageInfo info) throws Exception {
        Set<String> out = new HashSet<>();
        Signature[] sigs = null;
        if (Build.VERSION.SDK_INT >= 28 && info.signingInfo != null) {
            SigningInfo si = info.signingInfo;
            sigs = si.hasMultipleSigners() ? si.getApkContentsSigners() : si.getSigningCertificateHistory();
        } else if (info.signatures != null) {
            sigs = info.signatures;
        }
        if (sigs == null) return out;
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        for (Signature s : sigs) {
            if (s != null) out.add(toHex(md.digest(s.toByteArray())));
        }
        return out;
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format(Locale.ROOT, "%02x", b & 0xff));
        }
        return sb.toString();
    }

    private static void deleteQuietly(File file) {
        if (file != null && file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    private static final class HttpPayload {
        final int code;
        final String body;
        HttpPayload(int code, String body) { this.code = code; this.body = body; }
    }
}
