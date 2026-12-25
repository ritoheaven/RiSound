package com.risound.extension.system.update;

import static com.risound.extension.system.shared.ui.Dimens.dp;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;
import com.risound.extension.system.debug.CrashLog;
import com.risound.extension.download.download.DownloadIndex;
import com.risound.extension.download.download.DownloadProgress;
import com.risound.extension.download.download.MusicAccess;
import com.risound.extension.download.download.ProgressPill;
import com.risound.extension.download.local.library.WatchFolder;
import com.risound.extension.system.login.LoginLogsButton;
import com.risound.extension.network.network.NetworkBanner;
import com.risound.extension.system.permissions.WelcomePermissions;
import com.risound.extension.audio.player.ui.MiniPlayerRipple;
import com.risound.extension.audio.player.VivoMusicCard;
import com.risound.extension.network.search.SearchSourceSwitch;
import com.risound.extension.settings.Settings;
import com.risound.extension.system.shared.ui.RiSoundDialog;
import com.risound.extension.system.shared.text.Lang;
import com.risound.extension.system.shared.reflect.Screens;
import com.risound.extension.ui.theme.RiSoundTheme;

/**
 * Checks GitHub Releases for newer versions of RiSound and provides in-app OTA download & installation.
 */
@SuppressWarnings("unused")
public final class UpdateChecker {
    /** Injected from version.properties via RiSoundVersion. */
    public static final String VERSION = RiSoundVersion.VERSION_NAME;

    public static final String REPOSITORY_URL = "https://github.com/ritoheaven/RiSound";
    public static final String TELEGRAM_URL = "https://t.me/ritoheaven";
    private static final String LATEST_RELEASE_API =
            "https://api.github.com/repos/ritoheaven/RiSound/releases/latest";
    private static final String LATEST_RELEASE_BY_TAG_API =
            "https://api.github.com/repos/ritoheaven/RiSound/releases/tags/";

    public interface Callback {
        /** Called on the main thread. {@code release} is null if there is no newer version or the check failed. */
        void onResult(Release release, boolean failed);
    }

    public static final class Release {
        public final String version;
        public final String url;
        public final String downloadUrl;
        public final String title;
        public final String body;
        public final long fileSize;

        public Release(String version, String url, String downloadUrl, String title, String body, long fileSize) {
            this.version = version;
            this.url = url;
            this.downloadUrl = downloadUrl;
            this.title = title;
            this.body = body;
            this.fileSize = fileSize;
        }
    }

    private static WeakReference<Activity> resumedActivity = new WeakReference<>(null);
    /** The release to offer, until the user has closed its dialog in any way. */
    private static Release pendingRelease;
    /** An accepted update waiting for the install permission: resumes on return once it is granted. */
    private static Release pendingInstallRelease;
    private static WeakReference<Activity> dialogActivity = new WeakReference<>(null);
    private static WeakReference<Dialog> activeDialog = new WeakReference<>(null);
    private static boolean checkedThisLaunch;

    private UpdateChecker() {
    }

    /** The features that follow the screens, in the order they run on each screen. */
    private static ScreenHooks screenHooks() {
        return new ScreenHooks()
                .add("update check", activity -> startCheckOnce())
                .add("update dialog", activity -> showPendingRelease())
                .add("network banner", NetworkBanner::onActivityResumed, NetworkBanner::onActivityPaused)
                .add("permissions", WelcomePermissions::onActivityResumed)
                .add("music access", MusicAccess::onActivityResumed)
                .add("download index", DownloadIndex::onActivityResumed)
                .add("download progress", DownloadProgress::onActivityResumed, DownloadProgress::onActivityPaused)
                .add("progress pill", ProgressPill::onActivityResumed)
                .add("search switch", SearchSourceSwitch::onActivityResumed, SearchSourceSwitch::onActivityPaused)
                .add("watch folder", WatchFolder::onActivityResumed)
                .add("login logs", LoginLogsButton::onActivityResumed)
                .add("accounts", com.risound.extension.system.login.AccountEntry::onActivityResumed)
                .add("mini player ripple", MiniPlayerRipple::onActivityResumed)
                .add("vivo card", VivoMusicCard::onActivityResumed)
                .add("batched preferences", activity -> {
                }, activity -> com.risound.extension.system.shared.data.BatchedPreferences.flushAll());
    }

    /**
     * Injection point. Called when the application starts.
     * Checks for an update in the background and shows it on the first screen that opens.
     */
    public static void onApplicationCreate(Application application) {
        CrashLog.install(application);
        com.risound.extension.audio.player.ui.SleepTimer.onAppStart(application);
        com.risound.extension.offline.offline.NativeOffline.onAppStart(application);
        com.risound.extension.network.network.NetworkPatch.onApplicationCreate();
        ScreenHooks hooks = screenHooks();
        application.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityResumed(Activity activity) {
                resumedActivity = new WeakReference<>(activity);
                Release pendingInstall = pendingInstallRelease;
                if (pendingInstall != null
                        && activity.getPackageManager().canRequestPackageInstalls()) {
                    pendingInstallRelease = null;
                    startDownloadAndInstall(activity, pendingInstall);
                }
                hooks.resumed(activity);
            }

            @Override
            public void onActivityPaused(Activity activity) {
                if (resumedActivity.get() == activity) resumedActivity = new WeakReference<>(null);
                hooks.paused(activity);
            }

            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
            }

            @Override
            public void onActivityStarted(Activity activity) {
            }

            @Override
            public void onActivityStopped(Activity activity) {
            }

            @Override
            public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
            }

            @Override
            public void onActivityDestroyed(Activity activity) {
            }
        });
    }

    /** The activity on screen, or null. */
    public static Activity resumedActivity() {
        return resumedActivity.get();
    }

    private static void startCheckOnce() {
        if (checkedThisLaunch || !Settings.isUpdateCheckEnabled()) return;
        checkedThisLaunch = true;
        check((release, failed) -> {
            if (release == null) return;
            pendingRelease = release;
            showPendingRelease();
        });
    }

    /** Checks for a newer release in the background. */
    public static void check(Callback callback) {
        Utils.runOnBackgroundThread(() -> {
            Release release = null;
            boolean failed = false;
            try {
                release = fetchNewerRelease();
            } catch (Exception ex) {
                failed = true;
                Logger.printInfo(() -> "Update check failed", ex);
            }
            Release result = release;
            boolean resultFailed = failed;
            new Handler(Looper.getMainLooper()).post(() -> callback.onResult(result, resultFailed));
        });
    }

    private static Release fetchNewerRelease() throws Exception {
        // The latest tag comes from the web redirect, not the API: api.github.com allows 60 requests/hour per IP and
        // a shared carrier address exhausts that silently (HTTP 403, no dialog). The tag is enough to know there is a
        // newer release; the details (notes, exact asset, size) are best-effort below.
        String tag = resolveLatestTag();
        if (tag == null) return fetchNewerReleaseFromApi();

        String version = tag.startsWith("v") ? tag.substring(1) : tag;
        if (compareVersions(version, VERSION) <= 0) return null;

        String url = REPOSITORY_URL + "/releases/tag/" + tag;
        String title = "RiSound " + tag;
        String body = "";
        String downloadUrl = REPOSITORY_URL + "/releases/download/" + tag
                + "/RiSound-v" + version + "-release.apk";
        long fileSize = 0;
        try {
            JSONObject json = fetchReleaseJson(LATEST_RELEASE_BY_TAG_API + tag);
            if (json != null) {
                url = json.optString("html_url", url);
                title = json.optString("name", title);
                body = json.optString("body", body);
                JSONArray assets = json.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject asset = assets.optJSONObject(i);
                        if (asset != null) {
                            String name = asset.optString("name", "");
                            if (name.endsWith(".apk")) {
                                downloadUrl = asset.optString("browser_download_url", downloadUrl);
                                fileSize = asset.optLong("size", 0);
                                if (name.contains("release")) break;
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            // Rate-limited or offline: the constructed download URL above still works.
        }
        if (TextUtils.isEmpty(body)) {
            body = fetchReleaseBodyFromHtml(tag);
        }
        return new Release(version, url, downloadUrl, title, body, fileSize);
    }

    /** The latest release tag from the /releases/latest redirect Location (.../releases/tag/vX.Y.Z), or null. */
    private static String resolveLatestTag() {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(REPOSITORY_URL + "/releases/latest").openConnection();
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(10_000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("User-Agent", "RiSound-OTA/" + VERSION);
            int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_MOVED_PERM && code != HttpURLConnection.HTTP_MOVED_TEMP) return null;
            String location = connection.getHeaderField("Location");
            return ReleaseVersion.redirectTag(location);
        } catch (Exception ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /** One release by tag from the API, or null when it cannot be fetched (rate limit, no such tag). */
    private static JSONObject fetchReleaseJson(String apiUrl) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(apiUrl).openConnection();
        try {
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(10_000);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "RiSound-OTA/" + VERSION);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            return new JSONObject(read(connection.getInputStream()));
        } finally {
            connection.disconnect();
        }
    }

    /**
     * The release notes from the release page HTML, for when the API is rate-limited (HTTP 403): the page is not.
     * The notes sit between the markdown-body div and the Box-footer; tags are stripped down to text.
     */
    private static String fetchReleaseBodyFromHtml(String tag) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(REPOSITORY_URL + "/releases/tag/" + tag).openConnection();
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(15_000);
            connection.setRequestProperty("User-Agent", "RiSound-OTA/" + VERSION);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return "";
            String html = read(connection.getInputStream());
            int start = html.indexOf("markdown-body");
            if (start < 0) return "";
            int gt = html.indexOf('>', start);
            if (gt < 0) return "";
            int end = html.indexOf("Box-footer", gt);
            if (end <= gt) return "";
            String frag = html.substring(gt + 1, end);
            frag = frag.replaceAll("(?i)<br[^>]*>", "\n");
            frag = frag.replaceAll("(?i)</(p|li|h[1-6]|tr|pre|div)>", "\n");
            frag = frag.replaceAll("(?i)<li[^>]*>", "\n• ");
            frag = frag.replaceAll("<[^>]+>", "");
            frag = frag.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                    .replace("&#39;", "'").replace("&nbsp;", " ").replace("&amp;", "&");
            frag = frag.replaceAll("\n{3,}", "\n\n").trim();
            return frag.length() > 4000 ? frag.substring(0, 4000) : frag;
        } catch (Exception ignored) {
            return "";
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /** The original whole-check via /releases/latest JSON, kept as the fallback when the redirect gives no tag. */
    private static Release fetchNewerReleaseFromApi() throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(LATEST_RELEASE_API).openConnection();
        try {
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(10_000);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "RiSound-OTA/" + VERSION);
            int code = connection.getResponseCode();
            // No published release yet.
            if (code == HttpURLConnection.HTTP_NOT_FOUND) return null;
            if (code != HttpURLConnection.HTTP_OK) throw new IllegalStateException("HTTP " + code);

            JSONObject json = new JSONObject(read(connection.getInputStream()));
            String tag = json.optString("tag_name", "");
            String url = json.optString("html_url", REPOSITORY_URL + "/releases/latest");
            String title = json.optString("name", "RiSound " + tag);
            String body = json.optString("body", "");
            String version = tag.startsWith("v") ? tag.substring(1) : tag;

            String downloadUrl = null;
            long fileSize = 0;
            JSONArray assets = json.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset != null) {
                        String name = asset.optString("name", "");
                        if (name.endsWith(".apk")) {
                            downloadUrl = asset.optString("browser_download_url", null);
                            fileSize = asset.optLong("size", 0);
                            if (name.contains("release")) break;
                        }
                    }
                }
            }

            return compareVersions(version, VERSION) > 0
                    ? new Release(version, url, downloadUrl, title, body, fileSize)
                    : null;
        } finally {
            connection.disconnect();
        }
    }

    private static String read(InputStream stream) throws Exception {
        try (InputStream input = stream) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
                // The release answer is a few kilobytes; a captive portal or a proxy could send anything.
                if (output.size() > MAX_ANSWER_BYTES) throw new IOException("The answer of GitHub is too big");
            }
            return output.toString("UTF-8");
        }
    }

    private static final int MAX_ANSWER_BYTES = 4 * 1024 * 1024;

    /** See {@link ReleaseVersion#compare}. */
    static int compareVersions(String first, String second) {
        return ReleaseVersion.compare(first, second);
    }

    private static void showPendingRelease() {
        Activity activity = resumedActivity.get();
        Release release = pendingRelease;
        if (activity == null || release == null || activity.isFinishing() || !Screens.isMainActivity(activity)) return;
        Dialog shown = activeDialog.get();
        if (shown != null && shown.isShowing() && dialogActivity.get() == activity) return;
        dialogActivity = new WeakReference<>(activity);
        Runnable clear = () -> {
            if (pendingRelease == release) pendingRelease = null;
        };
        Dialog dialog = showUpdateDialog(activity, release, clear);
        // Back and a tap outside dismiss it without a button: the release must not come back on the next resume.
        dialog.setOnDismissListener(d -> clear.run());
        activeDialog = new WeakReference<>(dialog);
    }

    public static Dialog showUpdateSheet(Context context, Release release) {
        return showUpdateDialog(context, release, () -> {});
    }

    /**
     * Shows Material 3 Expressive update dialog with release notes, action buttons and direct APK download.
     */
    public static Dialog showUpdateDialog(Context context, Release release, Runnable onClosed) {
        boolean ru = Lang.russian();
        int accent = RiSoundTheme.palette(context, "special");
        int primary = RiSoundTheme.palette(context, "primary");
        int secondary = RiSoundTheme.palette(context, "secondary");
        int surface = RiSoundTheme.palette(context, "dialog");

        int dp8 = dp(context, 8);
        int dp12 = dp(context, 12);
        int dp16 = dp(context, 16);
        int dp20 = dp(context, 20);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp20, 0, dp20, dp8);

        // Version & Header Banner Card
        LinearLayout headerCard = new LinearLayout(context);
        headerCard.setOrientation(LinearLayout.VERTICAL);
        headerCard.setPadding(dp16, dp12, dp16, dp12);
        GradientDrawable headerBg = new GradientDrawable();
        headerBg.setColor((accent & 0x00FFFFFF) | 0x18000000);
        headerBg.setCornerRadius(dp(context, 16));
        headerBg.setStroke(dp(context, 1), (accent & 0x00FFFFFF) | 0x30000000);
        headerCard.setBackground(headerBg);

        TextView titleView = new TextView(context);
        String releaseTitle = !TextUtils.isEmpty(release.title) ? release.title : ("RiSound v" + release.version);
        titleView.setText(releaseTitle);
        titleView.setTextColor(primary);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        headerCard.addView(titleView);

        TextView subView = new TextView(context);
        String sizeStr = release.fileSize > 0
                ? String.format(Locale.getDefault(), " • %.1f MB", release.fileSize / 1048576.0)
                : "";
        String subText = (ru ? "Доступна новая версия: " : "New version available: ")
                + "v" + release.version + sizeStr + (ru ? " (у вас v" : " (you have v") + VERSION + ")";
        subView.setText(subText);
        subView.setTextColor(secondary);
        subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        subView.setPadding(0, dp(context, 4), 0, 0);
        headerCard.addView(subView);

        content.addView(headerCard);

        // Changelog section
        TextView changelogHeading = new TextView(context);
        changelogHeading.setText(ru ? "Что нового:" : "What's new:");
        changelogHeading.setTextColor(accent);
        changelogHeading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        changelogHeading.setTypeface(Typeface.DEFAULT_BOLD);
        changelogHeading.setPadding(dp(context, 4), dp12, dp(context, 4), dp(context, 6));
        content.addView(changelogHeading);

        TextView changelogText = new TextView(context);
        String notes = !TextUtils.isEmpty(release.body) ? release.body.trim() : (ru
                ? "Улучшения дизайна Material 3 Expressive, оптимизация и исправления."
                : "Material 3 Expressive improvements, performance optimizations and fixes.");
        changelogText.setText(notes);
        changelogText.setTextColor(secondary);
        changelogText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        changelogText.setLineSpacing(dp(context, 2), 1.15f);
        changelogText.setTextIsSelectable(true);

        ScrollView changelogScroll = new ScrollView(context);
        changelogScroll.addView(changelogText);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scrollParams.height = Math.min(dp(context, 180), context.getResources().getDisplayMetrics().heightPixels / 4);
        content.addView(changelogScroll, scrollParams);

        RiSoundDialog dialog = new RiSoundDialog(context)
                .setTitle(ru ? "Обновление RiSound" : "RiSound Update")
                .setView(content)
                .setNeutralButton("GitHub", (d, which) -> {
                    onClosed.run();
                    openUrl(context, release.url);
                })
                .setNegativeButton(ru ? "Позже" : "Later", (d, which) -> onClosed.run())
                .setPositiveButton(ru ? "Обновить сейчас" : "Update now", (d, which) -> {
                    onClosed.run();
                    startDownloadAndInstall(context, release);
                });

        return dialog.show();
    }

    /**
     * Downloads APK with horizontal progress bar and launches system package installer via FileProvider.
     */
    private static void startDownloadAndInstall(Context context, Release release) {
        boolean ru = Lang.russian();
        if (TextUtils.isEmpty(release.downloadUrl)) {
            Toast.makeText(context, ru ? "APK не найден в релизе. Открываю GitHub…" : "APK not found. Opening GitHub…",
                    Toast.LENGTH_SHORT).show();
            openUrl(context, release.url);
            return;
        }

        // Check Unknown App Sources permission before starting
        if (!context.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(context, ru
                            ? "Разрешите установку из этого источника для RiSound"
                            : "Please allow install from this source for RiSound",
                    Toast.LENGTH_LONG).show();
            try {
                Intent settingsIntent = new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                settingsIntent.setData(Uri.parse("package:" + context.getPackageName()));
                if (!(context instanceof Activity)) {
                    settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                }
                context.startActivity(settingsIntent);
            } catch (Exception ex) {
                Logger.printException(() -> "Could not open unknown sources settings", ex);
            }
            // Wait for the permission here instead of downloading pointlessly: onActivityResumed resumes.
            pendingInstallRelease = release;
            return;
        }

        // Build Progress Dialog
        int dp16 = dp(context, 16);
        int dp20 = dp(context, 20);
        int accent = RiSoundTheme.palette(context, "special");
        int secondary = RiSoundTheme.palette(context, "secondary");

        LinearLayout progressLayout = new LinearLayout(context);
        progressLayout.setOrientation(LinearLayout.VERTICAL);
        progressLayout.setPadding(dp20, 0, dp20, dp16);

        TextView statusView = new TextView(context);
        statusView.setText(ru ? "Подключение к серверу…" : "Connecting to server…");
        statusView.setTextColor(secondary);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        statusView.setPadding(0, 0, 0, dp(context, 10));
        progressLayout.addView(statusView);

        ProgressBar progressBar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setIndeterminate(false);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        progressLayout.addView(progressBar);

        final java.util.concurrent.atomic.AtomicBoolean cancelled = new java.util.concurrent.atomic.AtomicBoolean(false);

        Dialog progressDialog = new RiSoundDialog(context)
                .setTitle(ru ? "Загрузка обновления" : "Downloading Update")
                .setView(progressLayout)
                .setNegativeButton(ru ? "Отмена" : "Cancel", (d, which) -> cancelled.set(true))
                .show();
        progressDialog.setOnCancelListener(d -> cancelled.set(true));

        Handler handler = new Handler(Looper.getMainLooper());
        final android.app.Activity hostActivity = context instanceof android.app.Activity ? (android.app.Activity) context : null;

        Utils.runOnBackgroundThread(() -> {
            File targetApk = null;
            HttpURLConnection conn = null;
            try {
                File dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (dir == null) dir = new File(context.getCacheDir(), "updates");
                if (!dir.exists()) dir.mkdirs();

                String safeVersion = release.version.replaceAll("[^A-Za-z0-9._-]", "_");
                targetApk = new File(dir, "RiSound-v" + safeVersion + ".apk");
                if (targetApk.exists()) targetApk.delete();

                URL url = new URL(release.downloadUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(15_000);
                conn.setReadTimeout(30_000);
                conn.setInstanceFollowRedirects(true);
                conn.setRequestProperty("User-Agent", "RiSound-OTA/" + VERSION);

                int code = conn.getResponseCode();
                // GitHub Release Assets redirect to AWS S3 with 307/308 (301/302 are followed above already).
                if (code == 307 || code == 308) {
                    String redirectUrl = conn.getHeaderField("Location");
                    if (redirectUrl != null) {
                        conn.disconnect();
                        url = new URL(redirectUrl);
                        conn = (HttpURLConnection) url.openConnection();
                        conn.setConnectTimeout(15_000);
                        conn.setReadTimeout(30_000);
                        conn.setRequestProperty("User-Agent", "RiSound-OTA/" + VERSION);
                        code = conn.getResponseCode();
                    }
                }

                if (code != HttpURLConnection.HTTP_OK) {
                    throw new IllegalStateException("HTTP " + code);
                }

                long totalBytes = conn.getContentLengthLong();
                if (totalBytes <= 0) totalBytes = release.fileSize;

                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(targetApk)) {
                    byte[] buffer = new byte[16384];
                    int read;
                    long downloaded = 0;
                    long lastUpdateTime = 0;

                    while ((read = in.read(buffer)) != -1) {
                        if (cancelled.get()) {
                            targetApk.delete();
                            return;
                        }
                        out.write(buffer, 0, read);
                        downloaded += read;

                        long now = System.currentTimeMillis();
                        if (now - lastUpdateTime > 150) {
                            lastUpdateTime = now;
                            final int percent = totalBytes > 0 ? (int) (downloaded * 100 / totalBytes) : 0;
                            final long curBytes = downloaded;
                            final long maxBytes = totalBytes;
                            handler.post(() -> {
                                if (hostActivity != null && (hostActivity.isFinishing() || hostActivity.isDestroyed())) return;
                                if (progressDialog.isShowing()) {
                                    progressBar.setProgress(percent);
                                    if (maxBytes > 0) {
                                        statusView.setText(String.format(Locale.getDefault(),
                                                "%d%% • %.1f / %.1f MB", percent,
                                                curBytes / 1048576.0, maxBytes / 1048576.0));
                                    } else {
                                        statusView.setText(String.format(Locale.getDefault(),
                                                "%.1f MB", curBytes / 1048576.0));
                                    }
                                }
                            });
                        }
                    }
                    out.flush();
                }

                final File finalApk = targetApk;
                final Context appContext = context.getApplicationContext() != null
                        ? context.getApplicationContext() : context;
                handler.post(() -> {
                    // Dismissed even when the screen is gone: the window would leak with it.
                    if (progressDialog.isShowing()) {
                        try {
                            progressDialog.dismiss();
                        } catch (Exception ignored) {
                        }
                    }
                    // The installer opens from the app context: the finished download is not dropped with the screen.
                    if (!cancelled.get() && finalApk.exists() && finalApk.length() > 0) {
                        installApk(appContext, finalApk);
                    }
                });

            } catch (Exception ex) {
                Logger.printException(() -> "Error downloading update APK", ex);
                if (targetApk != null && targetApk.exists()) targetApk.delete();
                handler.post(() -> {
                    if (progressDialog.isShowing()) {
                        try {
                            progressDialog.dismiss();
                        } catch (Exception ignored) {
                        }
                    }
                    if (hostActivity != null && (hostActivity.isFinishing() || hostActivity.isDestroyed())) return;
                    Toast.makeText(context,
                            ru ? "Ошибка при скачивании: " + ex.getMessage() : "Download error: " + ex.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    /**
     * The updater's FileProvider authority: unique next to the host app's own {@code <package>.fileprovider},
     * which the patched manifest already declares. The updater resource patch registers the same name.
     */
    static String fileProviderAuthority(String packageName) {
        return packageName + ".risound.fileprovider";
    }

    /**
     * Launches the system package installer via FileProvider.
     */
    public static void installApk(Context context, File apkFile) {
        boolean ru = Lang.russian();
        try {
            if (!context.getPackageManager().canRequestPackageInstalls()) {
                Toast.makeText(context, ru
                                ? "Разрешите установку неизвестных приложений для RiSound"
                                : "Please allow installing unknown apps for RiSound",
                        Toast.LENGTH_LONG).show();
                Intent settingsIntent = new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                settingsIntent.setData(Uri.parse("package:" + context.getPackageName()));
                if (!(context instanceof Activity)) {
                    settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                }
                context.startActivity(settingsIntent);
                return;
            }

            Uri apkUri = FileProvider.getUriForFile(
                    context,
                    fileProviderAuthority(context.getPackageName()),
                    apkFile
            );

            Intent installIntent = new Intent(Intent.ACTION_VIEW);
            installIntent.setDataAndType(apkUri, "application/vnd.android.package-archive");
            installIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            installIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(installIntent);

        } catch (Exception ex) {
            Logger.printException(() -> "Could not install APK: " + apkFile, ex);
            Toast.makeText(context,
                    ru ? "Не удалось запустить установку: " + ex.getMessage()
                            : "Could not start installation: " + ex.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    public static void openUrl(Context context, String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            if (!(context instanceof Activity)) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception ex) {
            Logger.printException(() -> "Could not open " + url, ex);
        }
    }
}
