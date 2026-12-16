package com.hlhaya.porta;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Pure data model, strict HTTPS allowlist, SemVer comparator, and JSON parsers
 * for official hlhaya update manifests and GitHub Releases fallback.
 */
public final class AppUpdateModel {
    private static final Pattern HEX64 = Pattern.compile("^[0-9a-f]{64}$");
    private static final Pattern BODY_SHA256 = Pattern.compile("(?i)sha[-_ ]?256\\s*[:=]?\\s*`?([0-9a-f]{64})`?");
    private static final Pattern BODY_BUILD = Pattern.compile("(?i)\\bbuild\\s*[:#]?\\s*(\\d{1,9})\\b");
    private static final Pattern IPV4 = Pattern.compile("^\\d+\\.\\d+\\.\\d+\\.\\d+$");

    public static final class Release {
        public final String version;
        public final long build;
        public final long minSupportedBuild;
        public final boolean force;
        public final String notes;
        public final String apkUrl;
        public final String sha256;
        public final long sizeBytes;
        public final String publishedAt;
        public final String releaseUrl;
        public final String source; // "official" or "github"

        public Release(
            String version,
            long build,
            long minSupportedBuild,
            boolean force,
            String notes,
            String apkUrl,
            String sha256,
            long sizeBytes,
            String publishedAt,
            String releaseUrl,
            String source
        ) {
            this.version = safe(version);
            this.build = Math.max(0L, build);
            this.minSupportedBuild = Math.max(0L, minSupportedBuild);
            this.force = force;
            this.notes = safe(notes);
            this.apkUrl = safe(apkUrl);
            this.sha256 = normalizeSha256(sha256);
            this.sizeBytes = Math.max(0L, sizeBytes);
            this.publishedAt = safe(publishedAt);
            this.releaseUrl = safe(releaseUrl);
            this.source = safe(source);
        }

        public String uniqueKey() {
            return version + ":" + build;
        }
    }

    private AppUpdateModel() {}

    static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    public static String normalizeSha256(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim().toLowerCase(Locale.ROOT);
        if (cleaned.startsWith("sha256:")) {
            cleaned = cleaned.substring("sha256:".length()).trim();
        }
        return HEX64.matcher(cleaned).matches() ? cleaned : "";
    }

    public static String extractSha256FromText(String text) {
        if (text == null || text.isEmpty()) return "";
        Matcher m = BODY_SHA256.matcher(text);
        return m.find() ? normalizeSha256(m.group(1)) : "";
    }

    public static long extractBuildFromText(String text) {
        if (text == null || text.isEmpty()) return 0L;
        Matcher m = BODY_BUILD.matcher(text);
        if (!m.find()) return 0L;
        try {
            return Long.parseLong(m.group(1));
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    /**
     * Strict HTTPS allowlist for update manifests, APK downloads, and every redirect hop.
     */
    public static boolean isAllowedUpdateHost(String url) {
        if (url == null || url.trim().isEmpty()) return false;
        try {
            URI uri = URI.create(url.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme())) return false;
            if (uri.getUserInfo() != null && !uri.getUserInfo().isEmpty()) return false;
            int port = uri.getPort();
            if (port != -1 && port != 443) return false;
            String host = uri.getHost();
            if (host == null || host.isEmpty()) return false;
            host = host.toLowerCase(Locale.ROOT);
            if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
            if (host.isEmpty() || host.contains(":") || IPV4.matcher(host).matches()) return false;
            if ("api.hlhaya.cn".equals(host)) return true;
            if (host.endsWith(".hlhaya.cn") && host.length() > ".hlhaya.cn".length()) return true;
            return "github.com".equals(host)
                || "api.github.com".equals(host)
                || "objects.githubusercontent.com".equals(host)
                || "release-assets.githubusercontent.com".equals(host)
                || "github-releases.githubusercontent.com".equals(host);
        } catch (Exception ignored) {
            return false;
        }
    }

    public static String cleanVersionTag(String raw) {
        String v = safe(raw);
        if (v.startsWith("android/")) v = v.substring("android/".length());
        if (v.startsWith("ios/")) v = v.substring("ios/".length());
        if ((v.startsWith("v") || v.startsWith("V")) && v.length() > 1 && Character.isDigit(v.charAt(1))) {
            v = v.substring(1);
        }
        return v;
    }

    public static int compareSemVer(String aRaw, String bRaw) {
        String a = cleanVersionTag(aRaw);
        String b = cleanVersionTag(bRaw);
        int aBuildIdx = a.indexOf('+');
        if (aBuildIdx >= 0) a = a.substring(0, aBuildIdx);
        int bBuildIdx = b.indexOf('+');
        if (bBuildIdx >= 0) b = b.substring(0, bBuildIdx);

        String[] aParts = splitPre(a);
        String[] bParts = splitPre(b);
        int[] aNums = parseCore(aParts[0]);
        int[] bNums = parseCore(bParts[0]);
        for (int i = 0; i < 3; i++) {
            if (aNums[i] != bNums[i]) return Integer.compare(aNums[i], bNums[i]);
        }
        String aPre = aParts[1];
        String bPre = bParts[1];
        if (aPre.isEmpty() && bPre.isEmpty()) return 0;
        if (aPre.isEmpty()) return 1;  // stable > prerelease
        if (bPre.isEmpty()) return -1; // prerelease < stable
        String[] aIds = aPre.split("\\.");
        String[] bIds = bPre.split("\\.");
        int len = Math.min(aIds.length, bIds.length);
        for (int i = 0; i < len; i++) {
            boolean aDig = isAllDigits(aIds[i]);
            boolean bDig = isAllDigits(bIds[i]);
            int cmp;
            if (aDig && bDig) {
                cmp = Long.compare(parseLongSafe(aIds[i]), parseLongSafe(bIds[i]));
            } else if (aDig != bDig) {
                cmp = aDig ? -1 : 1;
            } else {
                cmp = aIds[i].compareToIgnoreCase(bIds[i]);
            }
            if (cmp != 0) return cmp;
        }
        return Integer.compare(aIds.length, bIds.length);
    }

    public static boolean isNewer(Release remote, String localVersion, long localBuild) {
        if (remote == null || remote.version.isEmpty()) return false;
        if (remote.build > 0 && localBuild > 0) {
            if (remote.build != localBuild) return remote.build > localBuild;
            return compareSemVer(remote.version, localVersion) > 0;
        }
        return compareSemVer(remote.version, localVersion) > 0;
    }

    public static boolean isMandatory(Release remote, long localBuild) {
        if (remote == null) return false;
        if (remote.force) return true;
        return remote.minSupportedBuild > 0 && localBuild > 0 && localBuild < remote.minSupportedBuild;
    }

    /**
     * Parses official hlhaya update manifest (supports both bare JSON and harly-api {code:0, data:{...}} envelope).
     * Requires allowlisted HTTPS apk_url AND valid 64-hex sha256.
     */
    public static Release parseOfficialJson(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(json);
            if (root.has("code") && root.optInt("code", 0) != 0) return null;
            JSONObject obj = root.optJSONObject("data");
            if (obj == null) obj = root;

            String version = cleanVersionTag(obj.optString("version", ""));
            long build = obj.optLong("build", obj.optLong("version_code", 0L));
            long minBuild = obj.optLong("min_supported_build", obj.optLong("min_build", 0L));
            boolean force = obj.optBoolean("force", false);
            String notes = obj.optString("notes", obj.optString("changelog", obj.optString("release_notes", "")));
            String apkUrl = safe(obj.optString("apk_url", obj.optString("download_url", "")));
            String sha256 = normalizeSha256(obj.optString("sha256", obj.optString("apk_sha256", "")));
            long sizeBytes = obj.optLong("size_bytes", obj.optLong("size", 0L));
            String publishedAt = obj.optString("published_at", "");
            String releaseUrl = safe(obj.optString("release_url", ""));
            if (!releaseUrl.isEmpty() && !isAllowedUpdateHost(releaseUrl)) releaseUrl = "";

            if (version.isEmpty() || !isAllowedUpdateHost(apkUrl) || sha256.isEmpty()) return null;
            return new Release(version, build, minBuild, force, notes, apkUrl, sha256, sizeBytes, publishedAt, releaseUrl, "official");
        } catch (Exception ignored) {
            return null;
        }
    }

    /**
     * Parses GitHub Releases API JSON (/releases/latest) as secondary fallback.
     */
    public static Release parseGitHubReleaseJson(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(json);
            if (root.optBoolean("draft", false)) return null;
            String tag = cleanVersionTag(root.optString("tag_name", root.optString("name", "")));
            if (tag.isEmpty()) return null;
            String body = root.optString("body", "");
            String publishedAt = root.optString("published_at", "");
            String htmlUrl = safe(root.optString("html_url", ""));
            if (!htmlUrl.isEmpty() && !isAllowedUpdateHost(htmlUrl)) htmlUrl = "";

            JSONArray assets = root.optJSONArray("assets");
            JSONObject bestAsset = null;
            int bestScore = -1;
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.optJSONObject(i);
                    if (a == null) continue;
                    String name = safe(a.optString("name", "")).toLowerCase(Locale.ROOT);
                    String dl = safe(a.optString("browser_download_url", ""));
                    if (!name.endsWith(".apk") || !isAllowedUpdateHost(dl)) continue;
                    if (name.contains("selftest") || name.contains("androidtest")) continue;
                    int score = 1;
                    if (name.contains("standard")) score += 4;
                    if (name.contains("release")) score += 4;
                    if (name.contains("debug")) score -= 2;
                    if (score > bestScore) {
                        bestScore = score;
                        bestAsset = a;
                    }
                }
            }
            if (bestAsset == null) return null;
            String apkUrl = safe(bestAsset.optString("browser_download_url", ""));
            long sizeBytes = bestAsset.optLong("size", 0L);
            String sha256 = normalizeSha256(bestAsset.optString("digest", ""));
            if (sha256.isEmpty()) sha256 = extractSha256FromText(body);
            long build = extractBuildFromText(body);
            return new Release(tag, build, 0L, false, body, apkUrl, sha256, sizeBytes, publishedAt, htmlUrl, "github");
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String[] splitPre(String v) {
        int dash = v.indexOf('-');
        if (dash < 0) return new String[] { v, "" };
        return new String[] { v.substring(0, dash), v.substring(dash + 1) };
    }

    private static int[] parseCore(String core) {
        int[] out = new int[] { 0, 0, 0 };
        String[] parts = core.split("\\.");
        for (int i = 0; i < Math.min(3, parts.length); i++) {
            out[i] = (int) Math.min(Integer.MAX_VALUE, parseLongSafe(parts[i]));
        }
        return out;
    }

    private static boolean isAllDigits(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) return false;
        }
        return true;
    }

    private static long parseLongSafe(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (Exception ignored) {
            return 0L;
        }
    }
}
