package com.mycompany.myapp.ota;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import com.mycompany.myapp.hardware.TlsHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handles in-app GitHub Releases OTA update checking, direct APK downloading,
 * and triggering Android's system package installer without leaving for a browser.
 */
public class OtaUpdateManager {

    private static final String LATEST_RELEASE_API =
            "https://api.github.com/repos/hackeraryan07/Aandroid4/releases/latest";
    private static final Pattern VERSION_CODE_PATTERN =
            Pattern.compile("versionCode\\s*[:=]\\s*(\\d+)", Pattern.CASE_INSENSITIVE);

    public static final class ReleaseInfo {
        public final String versionName;
        public final int versionCode;
        public final String downloadUrl;
        public final long sizeBytes;
        public final String notes;

        ReleaseInfo(String versionName, int versionCode, String downloadUrl, long sizeBytes, String notes) {
            this.versionName = versionName;
            this.versionCode = versionCode;
            this.downloadUrl = downloadUrl;
            this.sizeBytes = sizeBytes;
            this.notes = notes;
        }
    }

    public interface CheckCallback {
        void onUpdateAvailable(ReleaseInfo release, String currentVersionName, int currentVersionCode);
        void onUpToDate(String currentVersionName, int currentVersionCode);
        void onError(String message);
    }

    public interface DownloadCallback {
        void onProgress(int percent, long downloadedBytes, long totalBytes);
        void onReadyToInstall(File apkFile);
        void onError(String message);
    }

    private final Context appContext;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean downloadCancelled = false;

    public OtaUpdateManager(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public static File getUpdateApkFile(Context context) {
        File baseDir = context.getExternalFilesDir("updates");
        if (baseDir == null || (!baseDir.exists() && !baseDir.mkdirs()) || !baseDir.canWrite()) {
            baseDir = new File(context.getFilesDir(), "updates");
            if (!baseDir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                baseDir.mkdirs();
            }
        }
        return new File(baseDir, ApkFileProvider.APK_PATH_SEGMENT);
    }

    public void cleanupOldApks() {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                File apk = getUpdateApkFile(appContext);
                if (apk.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    apk.delete();
                }
            }
        });
    }

    public String getCurrentVersionName() {
        try {
            PackageInfo info = appContext.getPackageManager()
                    .getPackageInfo(appContext.getPackageName(), 0);
            return info.versionName != null ? info.versionName : "1.0";
        } catch (PackageManager.NameNotFoundException e) {
            return "1.0";
        }
    }

    public int getCurrentVersionCode() {
        try {
            PackageInfo info = appContext.getPackageManager()
                    .getPackageInfo(appContext.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return (int) info.getLongVersionCode();
            }
            //noinspection deprecation
            return info.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return 1;
        }
    }

    public void checkForUpdate(final CheckCallback callback) {
        final String currentName = getCurrentVersionName();
        final int currentCode = getCurrentVersionCode();

        executor.execute(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    URL url = new URL(LATEST_RELEASE_API);
                    conn = (HttpURLConnection) url.openConnection();
                    TlsHelper.configureConnection(appContext, conn);
                    conn.setConnectTimeout(10_000);
                    conn.setReadTimeout(12_000);
                    conn.setRequestProperty("Accept", "application/vnd.github+json");
                    conn.setRequestProperty("User-Agent", "DeskBuddy-Android-OTA");

                    int code = conn.getResponseCode();
                    if (code == 404) {
                        postUpToDate(callback, currentName, currentCode);
                        return;
                    }
                    if (code < 200 || code >= 300) {
                        postError(callback, "GitHub returned HTTP " + code);
                        return;
                    }

                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(conn.getInputStream()))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            sb.append(line);
                        }
                    }

                    JSONObject json = new JSONObject(sb.toString());
                    String tag = json.optString("tag_name", "").trim();
                    String cleanVersion = tag.startsWith("v") || tag.startsWith("V")
                            ? tag.substring(1) : tag;
                    String body = json.optString("body", "");

                    int remoteCode = parseVersionCode(body);
                    JSONArray assets = json.optJSONArray("assets");
                    String apkUrl = null;
                    long apkSize = 0L;

                    if (assets != null) {
                        for (int i = 0; i < assets.length(); i++) {
                            JSONObject asset = assets.optJSONObject(i);
                            if (asset == null) continue;
                            String name = asset.optString("name", "").toLowerCase(Locale.US);
                            if (name.endsWith(".apk")) {
                                apkUrl = asset.optString("browser_download_url", null);
                                apkSize = asset.optLong("size", 0L);
                                break;
                            }
                        }
                    }

                    if (apkUrl == null || apkUrl.isEmpty()) {
                        postError(callback, "No APK found in latest GitHub release.");
                        return;
                    }

                    boolean newer = (remoteCode > 0)
                            ? (remoteCode > currentCode)
                            : compareSemVer(cleanVersion, currentName) > 0;

                    if (newer) {
                        final ReleaseInfo info = new ReleaseInfo(
                                cleanVersion.isEmpty() ? "Latest" : cleanVersion,
                                remoteCode,
                                apkUrl,
                                apkSize,
                                body
                        );
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                callback.onUpdateAvailable(info, currentName, currentCode);
                            }
                        });
                    } else {
                        postUpToDate(callback, currentName, currentCode);
                    }
                } catch (Throwable t) {
                    postError(callback, "Offline or GitHub unreachable.");
                } finally {
                    if (conn != null) {
                        conn.disconnect();
                    }
                }
            }
        });
    }

    public void downloadUpdate(final ReleaseInfo release, final DownloadCallback callback) {
        downloadCancelled = false;
        executor.execute(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    String targetUrl = release.downloadUrl;
                    for (int hop = 0; hop < 6; hop++) {
                        URL url = new URL(targetUrl);
                        conn = (HttpURLConnection) url.openConnection();
                        TlsHelper.configureConnection(appContext, conn);
                        conn.setInstanceFollowRedirects(false);
                        conn.setConnectTimeout(15_000);
                        conn.setReadTimeout(30_000);
                        conn.setRequestProperty("User-Agent", "DeskBuddy-Android-OTA");
                        conn.setRequestProperty("Accept-Encoding", "identity");

                        int status = conn.getResponseCode();
                        if (status == HttpURLConnection.HTTP_MOVED_TEMP
                                || status == HttpURLConnection.HTTP_MOVED_PERM
                                || status == HttpURLConnection.HTTP_SEE_OTHER
                                || status == 307 || status == 308) {
                            String next = conn.getHeaderField("Location");
                            conn.disconnect();
                            conn = null;
                            if (next == null || next.isEmpty()) {
                                throw new IllegalStateException("Empty redirect URL");
                            }
                            targetUrl = next;
                        } else {
                            break;
                        }
                    }

                    if (conn == null) {
                        postDownloadError(callback, "Too many redirects.");
                        return;
                    }
                    int status = conn.getResponseCode();
                    if (status < 200 || status >= 300) {
                        postDownloadError(callback, "Download failed (HTTP " + status + ")");
                        return;
                    }

                    long totalBytes = conn.getContentLength();
                    if (totalBytes <= 0L) {
                        totalBytes = release.sizeBytes;
                    }

                    final File outFile = getUpdateApkFile(appContext);
                    File tempFile = new File(outFile.getParentFile(), "downloading.apk");
                    if (tempFile.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        tempFile.delete();
                    }

                    long downloaded = 0L;
                    int lastPercent = -1;
                    byte[] buf = new byte[8192];

                    try (InputStream in = new BufferedInputStream(conn.getInputStream());
                         FileOutputStream out = new FileOutputStream(tempFile)) {
                        int read;
                        while ((read = in.read(buf)) != -1) {
                            if (downloadCancelled) {
                                //noinspection ResultOfMethodCallIgnored
                                tempFile.delete();
                                return;
                            }
                            out.write(buf, 0, read);
                            downloaded += read;

                            final int pct = totalBytes > 0
                                    ? (int) Math.min(100L, (downloaded * 100L) / totalBytes)
                                    : 0;
                            if (pct != lastPercent) {
                                lastPercent = pct;
                                final long dlNow = downloaded;
                                final long totNow = totalBytes;
                                mainHandler.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        callback.onProgress(pct, dlNow, totNow);
                                    }
                                });
                            }
                        }
                        out.flush();
                    }

                    if (outFile.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        outFile.delete();
                    }
                    if (!tempFile.renameTo(outFile)) {
                        postDownloadError(callback, "Could not save update file.");
                        return;
                    }

                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onReadyToInstall(outFile);
                        }
                    });
                } catch (Throwable t) {
                    if (!downloadCancelled) {
                        String detail = t.getClass().getSimpleName();
                        if (t.getMessage() != null && !t.getMessage().isEmpty()) {
                            detail += ": " + t.getMessage();
                        }
                        if (detail.length() > 70) {
                            detail = detail.substring(0, 70);
                        }
                        postDownloadError(callback, "Download error (" + detail + ")");
                    }
                } finally {
                    if (conn != null) {
                        conn.disconnect();
                    }
                }
            }
        });
    }

    public void cancelDownload() {
        downloadCancelled = true;
    }

    public boolean canInstallPackages() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return appContext.getPackageManager().canRequestPackageInstalls();
        }
        return true;
    }

    public Intent buildUnknownSourcesPermissionIntent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return new Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + appContext.getPackageName())
            );
        }
        return new Intent(Settings.ACTION_SECURITY_SETTINGS);
    }

    public Intent buildInstallApkIntent(File apkFile) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        Uri apkUri;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            apkUri = ApkFileProvider.getUpdateApkUri();
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } else {
            apkUri = Uri.fromFile(apkFile);
        }
        intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return intent;
    }

    public void release() {
        downloadCancelled = true;
        executor.shutdownNow();
    }

    private void postUpToDate(final CheckCallback callback, final String name, final int code) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                callback.onUpToDate(name, code);
            }
        });
    }

    private void postError(final CheckCallback callback, final String message) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                callback.onError(message);
            }
        });
    }

    private void postDownloadError(final DownloadCallback callback, final String message) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                callback.onError(message);
            }
        });
    }

    private static int parseVersionCode(String body) {
        if (body == null) {
            return -1;
        }
        Matcher m = VERSION_CODE_PATTERN.matcher(body);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {
                return -1;
            }
        }
        return -1;
    }

    static int compareSemVer(String remote, String local) {
        if (remote == null) remote = "";
        if (local == null) local = "";
        String[] rParts = remote.replaceAll("[^0-9.]", "").split("\\.");
        String[] lParts = local.replaceAll("[^0-9.]", "").split("\\.");
        int len = Math.max(rParts.length, lParts.length);
        for (int i = 0; i < len; i++) {
            int r = (i < rParts.length && !rParts[i].isEmpty()) ? safeInt(rParts[i]) : 0;
            int l = (i < lParts.length && !lParts[i].isEmpty()) ? safeInt(lParts[i]) : 0;
            if (r != l) {
                return Integer.compare(r, l);
            }
        }
        return 0;
    }

    private static int safeInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
