package com.standoff.casesim;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class CacheManager {
    // Replace with the user's Google Drive direct link once uploaded.
    public static final String DEFAULT_CACHE_URL = "";
    private static final int MIN_REQUIRED_FILES = 10;

    public interface Listener {
        void onStatus(String message, int percent);
        void onSuccess(int filesVerified, long totalBytes);
        void onError(String message);
    }

    public static File getCacheDir(Context ctx) {
        File ext = ctx.getExternalFilesDir("game_cache");
        File dir = ext != null ? ext : new File(ctx.getFilesDir(), "game_cache");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static File getAssetFile(Context ctx, String relPath) {
        return new File(getCacheDir(ctx), relPath);
    }

    private static File findActiveManifest(File cacheDir) {
        File hd = new File(cacheDir, "cache_manifest_hd.json");
        if (hd.isFile() && hd.length() > 64) return hd;
        File core = new File(cacheDir, "cache_manifest.json");
        if (core.isFile() && core.length() > 64) return core;
        return null;
    }

    /**
     * Strict real-cache check: requires a valid manifest JSON (cache_manifest_hd.json or cache_manifest.json)
     * with at least MIN_REQUIRED_FILES real files actually present on disk matching their recorded byte size.
     * The app cannot launch into auth, menu, or matches without passing this check.
     */
    public static boolean isCacheReady(Context ctx) {
        try {
            File cacheDir = getCacheDir(ctx);
            File mf = findActiveManifest(cacheDir);
            if (mf == null) return false;
            JSONObject json = new JSONObject(readTextFile(mf));
            JSONArray files = json.optJSONArray("files");
            if (files == null || files.length() < MIN_REQUIRED_FILES) return false;

            for (int i = 0; i < files.length(); i++) {
                JSONObject o = files.optJSONObject(i);
                if (o == null) return false;
                String path = o.optString("path", "");
                if (path.isEmpty()) return false;
                File f = new File(cacheDir, path);
                if (!f.isFile() || f.length() <= 0) return false;
                long expectedBytes = o.has("bytes") ? o.optLong("bytes", -1L) : o.optLong("size", -1L);
                if (expectedBytes > 0 && f.length() != expectedBytes) return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static int getManifestFileCount(Context ctx) {
        try {
            File mf = findActiveManifest(getCacheDir(ctx));
            if (mf == null) return 0;
            JSONObject json = new JSONObject(readTextFile(mf));
            int count = json.optInt("filesCount", 0);
            if (count > 0) return count;
            JSONArray arr = json.optJSONArray("files");
            return arr != null ? arr.length() : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    public static long getCacheSizeBytes(Context ctx) {
        return dirSize(getCacheDir(ctx));
    }

    private static long dirSize(File f) {
        if (!f.exists()) return 0;
        if (f.isFile()) return f.length();
        long s = 0;
        File[] list = f.listFiles();
        if (list != null) {
            for (File c : list) s += dirSize(c);
        }
        return s;
    }

    public static String readTextFile(File f) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (InputStream in = new BufferedInputStream(new FileInputStream(f))) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
        }
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }

    public static String sha256File(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new BufferedInputStream(new FileInputStream(f))) {
            byte[] buf = new byte[32768];
            int r;
            while ((r = in.read(buf)) != -1) md.update(buf, 0, r);
        }
        byte[] d = md.digest();
        StringBuilder sb = new StringBuilder(64);
        for (byte b : d) sb.append(String.format(java.util.Locale.US, "%02x", b & 0xFF));
        return sb.toString();
    }

    public static String crc32File(File f) throws Exception {
        CRC32 crc = new CRC32();
        try (InputStream in = new BufferedInputStream(new FileInputStream(f))) {
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) != -1) crc.update(buf, 0, r);
        }
        return String.format(java.util.Locale.US, "%08x", crc.getValue() & 0xFFFFFFFFL);
    }

    public static void downloadAndInstall(final Context ctx, final String rawUrl, final Listener listener) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                File tmpZip = new File(getCacheDir(ctx), "_download.tmp.zip");
                try {
                    String url = rawUrl == null ? "" : rawUrl.trim();
                    if (url.isEmpty()) {
                        listener.onError("Укажи прямую ссылку на архив кэша (Google Drive).");
                        return;
                    }
                    // Normalize standard Google Drive share link to direct download URL
                    Matcher m = Pattern.compile("drive\\.google\\.com/file/d/([A-Za-z0-9_-]+)").matcher(url);
                    if (m.find()) {
                        url = "https://drive.google.com/uc?export=download&id=" + m.group(1);
                    }

                    listener.onStatus("Подключение к серверу кэша...", 2);
                    downloadWithDriveConfirm(url, tmpZip, listener);

                    listener.onStatus("Распаковка файлов игры...", 82);
                    File cacheDir = getCacheDir(ctx);
                    String canonicalRoot = cacheDir.getCanonicalPath() + File.separator;
                    int extracted = 0;

                    try (ZipInputStream zis = new ZipInputStream(new BufferedInputStream(new FileInputStream(tmpZip)))) {
                        ZipEntry ze;
                        byte[] buf = new byte[65536];
                        while ((ze = zis.getNextEntry()) != null) {
                            if (ze.isDirectory()) { zis.closeEntry(); continue; }
                            File outFile = new File(cacheDir, ze.getName());
                            if (!outFile.getCanonicalPath().startsWith(canonicalRoot)) {
                                throw new SecurityException("Небезопасный путь в архиве: " + ze.getName());
                            }
                            File parent = outFile.getParentFile();
                            if (parent != null && !parent.exists()) parent.mkdirs();
                            try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(outFile))) {
                                int r;
                                while ((r = zis.read(buf)) != -1) bos.write(buf, 0, r);
                            }
                            zis.closeEntry();
                            extracted++;
                        }
                    }

                    listener.onStatus("Проверка целостности кэша...", 92);
                    int verified = verifyManifest(cacheDir, listener);
                    tmpZip.delete();

                    if (verified < MIN_REQUIRED_FILES) {
                        listener.onError("Архив не содержит настоящего манифеста кэша DRAVEN (" + verified + " файлов).");
                        return;
                    }
                    long totalBytes = getCacheSizeBytes(ctx);
                    listener.onStatus("Кэш проверен и готов!", 100);
                    listener.onSuccess(verified, totalBytes);
                } catch (Exception e) {
                    if (tmpZip.exists()) tmpZip.delete();
                    listener.onError("Ошибка загрузки: " + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
                }
            }
        }).start();
    }

    private static void downloadWithDriveConfirm(String startUrl, File outFile, Listener listener) throws Exception {
        String currentUrl = startUrl;
        String cookieHeader = null;
        for (int attempt = 0; attempt < 4; attempt++) {
            HttpURLConnection conn = (HttpURLConnection) new URL(currentUrl).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", "DRAVEN-Android/3.1.1");
            if (cookieHeader != null) conn.setRequestProperty("Cookie", cookieHeader);

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_TEMP || code == HttpURLConnection.HTTP_MOVED_PERM || code == 303 || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null) throw new Exception("Пустой редирект.");
                currentUrl = loc;
                continue;
            }
            if (code < 200 || code >= 300) {
                conn.disconnect();
                throw new Exception("HTTP " + code);
            }

            Map<String, List<String>> hdrs = conn.getHeaderFields();
            List<String> setCookies = hdrs.get("Set-Cookie");
            if (setCookies != null && !setCookies.isEmpty()) {
                StringBuilder cb = new StringBuilder();
                for (String sc : setCookies) {
                    String kv = sc.split(";", 2)[0];
                    if (cb.length() > 0) cb.append("; ");
                    cb.append(kv);
                }
                cookieHeader = cb.toString();
            }

            String ct = conn.getContentType();
            if (ct != null && ct.toLowerCase().contains("text/html")) {
                ByteArrayOutputStream htmlBos = new ByteArrayOutputStream();
                try (InputStream in = conn.getInputStream()) {
                    byte[] b = new byte[4096];
                    int r;
                    while ((r = in.read(b)) != -1 && htmlBos.size() < 262144) htmlBos.write(b, 0, r);
                }
                conn.disconnect();
                String html = new String(htmlBos.toByteArray(), StandardCharsets.UTF_8);
                Matcher formAct = Pattern.compile("action=\"(https://drive\\.usercontent\\.google\\.com/download[^\"]*)\"").matcher(html);
                if (formAct.find()) {
                    String action = formAct.group(1).replace("&amp;", "&");
                    Matcher uuidM = Pattern.compile("name=\"uuid\"[^>]*value=\"([^\"]+)\"").matcher(html);
                    Matcher idM = Pattern.compile("name=\"id\"[^>]*value=\"([^\"]+)\"").matcher(html);
                    if (uuidM.find() && idM.find()) {
                        currentUrl = action + "?id=" + idM.group(1) + "&export=download&confirm=t&uuid=" + uuidM.group(1);
                        continue;
                    }
                }
                Matcher conf = Pattern.compile("confirm=([0-9A-Za-z_-]+)").matcher(html);
                if (conf.find()) {
                    currentUrl = startUrl + (startUrl.contains("?") ? "&" : "?") + "confirm=" + conf.group(1);
                    continue;
                }
                throw new Exception("Google Drive вернул страницу вместо архива. Проверь, что доступ по ссылке открыт.");
            }

            long total = -1;
            String clHdr = conn.getHeaderField("Content-Length");
            if (clHdr != null) {
                try { total = Long.parseLong(clHdr.trim()); } catch (NumberFormatException ignored) {}
            }
            if (total < 0) total = conn.getContentLength();

            long read = 0;
            try (InputStream in = new BufferedInputStream(conn.getInputStream());
                 BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(outFile))) {
                byte[] buf = new byte[65536];
                int r;
                long lastUi = 0;
                while ((r = in.read(buf)) != -1) {
                    out.write(buf, 0, r);
                    read += r;
                    long now = System.currentTimeMillis();
                    if (now - lastUi > 120) {
                        lastUi = now;
                        int pct = total > 0 ? (int) Math.min(80, 5 + (read * 75L / total)) : 35;
                        String mb = String.format(java.util.Locale.US, "%.1f МБ", read / (1024.0 * 1024.0));
                        String tot = total > 0 ? String.format(java.util.Locale.US, " / %.1f МБ", total / (1024.0 * 1024.0)) : "";
                        listener.onStatus("Скачивание кэша: " + mb + tot, pct);
                    }
                }
            }
            conn.disconnect();
            return;
        }
        throw new Exception("Слишком много перенаправлений при скачивании.");
    }

    private static int verifyManifest(File cacheDir, Listener listener) throws Exception {
        File mf = findActiveManifest(cacheDir);
        if (mf == null) return 0;
        JSONObject json = new JSONObject(readTextFile(mf));
        JSONArray files = json.optJSONArray("files");
        if (files == null || files.length() == 0) return 0;
        int ok = 0;
        int total = files.length();
        for (int i = 0; i < total; i++) {
            JSONObject o = files.getJSONObject(i);
            String path = o.getString("path");
            File f = new File(cacheDir, path);
            if (!f.isFile()) throw new Exception("Не найден файл: " + path);
            long expectedBytes = o.has("bytes") ? o.optLong("bytes", -1L) : o.optLong("size", -1L);
            if (expectedBytes > 0 && f.length() != expectedBytes) {
                throw new Exception("Неверный размер файла: " + path);
            }
            String expectedSha = o.optString("sha256", "");
            if (!expectedSha.isEmpty()) {
                String actualSha = sha256File(f);
                if (!expectedSha.equalsIgnoreCase(actualSha)) {
                    throw new Exception("Не совпала SHA-256 сумма: " + path);
                }
            } else {
                String expectedCrc = o.optString("crc32", "");
                if (!expectedCrc.isEmpty()) {
                    String actualCrc = crc32File(f);
                    if (!expectedCrc.equalsIgnoreCase(actualCrc)) {
                        throw new Exception("Не совпала CRC-32 сумма: " + path);
                    }
                }
            }
            ok++;
            if (i % 10 == 0 || i == total - 1) {
                int pct = 92 + (ok * 7) / total;
                listener.onStatus("Проверка целостности: " + ok + " / " + total, pct);
            }
        }
        return ok;
    }
}
