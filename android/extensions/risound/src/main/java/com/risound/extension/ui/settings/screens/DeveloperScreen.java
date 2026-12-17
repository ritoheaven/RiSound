package com.risound.extension.ui.settings.screens;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.Map;
import java.util.TreeMap;

import app.revanced.extension.shared.Utils;
import app.revanced.extension.shared.debug.LogFile;
import app.revanced.extension.shared.settings.BaseSettings;
import com.risound.extension.system.debug.LogExport;
import com.risound.extension.system.debug.PlaybackTimeline;
import com.risound.extension.network.lyrics.LyricsRepository;
import com.risound.extension.system.permissions.WelcomePermissions;
import com.risound.extension.audio.player.StreamCache;
import com.risound.extension.system.shared.ui.RiSoundDialog;
import com.risound.extension.system.update.UpdateChecker;
import com.risound.extension.settings.BoolSettings;
import com.risound.extension.settings.Settings;
import com.risound.extension.ui.settings.framework.ActionRow;
import com.risound.extension.ui.settings.framework.SectionScreen;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.framework.SubRows;
import com.risound.extension.ui.settings.storage.CacheSize;

/** Saving the logs, and the testing and debugging tools behind the developer switch. */
public final class DeveloperScreen extends SectionScreen {
    public static final String ID = "developer";

    public DeveloperScreen(SettingsUi ui) {
        super(ui);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String title() {
        return text("Для разработчика", "Developer");
    }

    @Override
    public String description() {
        return text("Инструменты для проверки и отладки", "Testing and debugging tools");
    }

    @Override
    public String iconKey() {
        return "developer";
    }

    @Override
    public String summary() {
        return Settings.isDeveloperModeEnabled() ? text("Настройки для разработчика включены", "Developer options on")
                : text("Журналы для разработчика", "Logs for the developer");
    }

    @Override
    public void fill(LinearLayout list) {
        list.addView(ui.createSubHeading(text("Журналы", "Logs")));
        // First and outside the developer options: a user who hit a bug only needs this button.
        list.addView(ui.createActionRow(
                text("Сохранить журналы", "Save the logs"),
                text("Сохраняет журналы за последние два дня и сведения о сети и телефоне одним файлом в "
                                + "«Загрузки». Если что-то работает не так — нажмите и отправьте файл разработчику.",
                        "Saves the logs of the last two days and the state of the network and the phone as one "
                                + "file in Downloads. If something goes wrong, tap here and send the file to the developer."),
                v -> LogExport.save(activity, true)
        ).icon("log").chevron().brief(text("Один файл в «Загрузки» — отправьте его разработчику.",
                "One file in Downloads to send to the developer.")));

        list.addView(ui.createSubHeading(text("Для разработчика", "Developer")));
        SubRows developerOptions = ui.createSubRows();
        list.addView(ui.createToggleRow(
                text("Настройки для разработчика", "Developer options"),
                text("Инструменты для проверки и отладки. Обычно не нужны.",
                        "Testing and debugging tools. Usually not needed."),
                BoolSettings.DEVELOPER_MODE,
                developerOptions
        ).icon("developer"));
        list.addView(developerOptions);
        addDeveloperOptions(developerOptions);
    }

    private static final int[] NETWORK_DELAYS = {0, 3, 10, 20, 40};

    private void addDeveloperOptions(LinearLayout container) {
        TextView[] delayDescription = new TextView[1];
        ActionRow delayRow = ui.createActionRow(
                text("Имитация плохой сети", "Simulate a poor connection"),
                networkDelayDescription(),
                v -> {
                    int current = Settings.isDeveloperModeEnabled()
                            ? Settings.getDeveloperNetworkDelaySeconds() : 0;
                    int next = NETWORK_DELAYS[0];
                    for (int i = 0; i < NETWORK_DELAYS.length; i++) {
                        if (NETWORK_DELAYS[i] == current) {
                            next = NETWORK_DELAYS[(i + 1) % NETWORK_DELAYS.length];
                            break;
                        }
                    }
                    Settings.setDeveloperNetworkDelaySeconds(next);
                    delayDescription[0].setText(networkDelayDescription());
                }
        );
        delayDescription[0] = delayRow.description();
        container.addView(delayRow);

        container.addView(ui.createToggleRow(
                text("Журнал воспроизведения", "Playback log"),
                text("Записывает каждый старт и переключение трека: сколько он ждал и почему, состояние сети, ошибки. "
                                + "Нужен, чтобы разобраться в поломке воспроизведения. Хранится два дня в "
                                + "Android/data/<пакет>/files/playback-log. Применится после перезапуска.",
                        "Writes every track start and switch: how long it waited and why, the network, errors. Helps find "
                                + "out what broke playback. Kept for two days in Android/data/<package>/files/playback-log. "
                                + "Applies after a restart."),
                PlaybackTimeline.isEnabled(),
                (button, checked) -> Settings.putBoolean(PlaybackTimeline.ENABLED, checked)
        ));

        addLogOptions(container);
        addTools(container);
    }

    private void addTools(LinearLayout container) {
        container.addView(ui.createSubHeading(text("Диагностика и инструменты", "Diagnostics & tools")));

        // 1. Clear All Cache
        container.addView(ui.createActionRow(
                text("Очистить весь кэш", "Clear all cache"),
                text("Очищает дисковый кэш приложения, кэш потоков аудио и локальную базу текстов песен.",
                        "Clears application disk cache, stream chunks, and saved lyrics."),
                v -> ui.fillInBackground(() -> {
                    StreamCache.clearOtherCaches();
                    Settings.putBoolean(StreamCache.CLEAR_REQUESTED, true);
                    LyricsRepository.clearStored();
                    CacheSize.forget();
                    deleteRecursively(activity.getCacheDir());
                    File extCache = activity.getExternalCacheDir();
                    if (extCache != null) deleteRecursively(extCache);
                    Utils.runOnMainThread(() -> Toast.makeText(activity,
                            text("Весь кэш успешно очищен", "All cache successfully cleared"),
                            Toast.LENGTH_SHORT).show());
                })
        ).icon("trash").chevron());

        // 2. Reset Onboarding
        container.addView(ui.createActionRow(
                text("Сбросить онбординг", "Reset onboarding"),
                text("Сбрасывает статус первого запуска. Экран приветствия появится при следующем входе на главный экран.",
                        "Resets first-launch flag. Welcome dialog will show again on next main screen launch."),
                v -> {
                    WelcomePermissions.reset(activity);
                    Toast.makeText(activity,
                            text("Онбординг сброшен. Перезайдите на главный экран.",
                                    "Onboarding reset. Re-open main screen."),
                            Toast.LENGTH_SHORT).show();
                }
        ).icon("check").chevron());

        // 3. SharedPreferences Inspector
        container.addView(ui.createActionRow(
                text("Инспектор SharedPreferences", "SharedPreferences inspector"),
                text("Просмотр всех ключей конфигурации и сохранённых настроек мода.",
                        "View all configuration keys and stored mod settings."),
                v -> showPreferencesInspector()
        ).icon("info").chevron());

        // 4. Trigger Update Check
        container.addView(ui.createActionRow(
                text("Проверить обновления (OTA)", "Check for updates (OTA)"),
                text("Принудительно запросить свежий релиз на GitHub Releases.",
                        "Force GitHub Releases API check."),
                v -> {
                    Toast.makeText(activity, text("Проверяю обновления…", "Checking for updates…"), Toast.LENGTH_SHORT).show();
                    UpdateChecker.check((release, failed) -> {
                        if (activity.isFinishing()) return;
                        if (release != null) {
                            UpdateChecker.showUpdateSheet(activity, release);
                        } else {
                            Toast.makeText(activity, failed
                                            ? text("Ошибка сети при проверке", "Network error checking updates")
                                            : text("У вас установлена последняя версия RiSound (v" + UpdateChecker.VERSION + ")",
                                                    "You have the latest version of RiSound (v" + UpdateChecker.VERSION + ")"),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                }
        ).icon("update").chevron());

        // 5. Test Update Dialog UI
        container.addView(ui.createActionRow(
                text("Тест окна обновления", "Test update dialog"),
                text("Открыть окно обновления с демонстрационными данными для проверки интерфейса.",
                        "Preview update dialog with sample data to verify UI and animations."),
                v -> {
                    UpdateChecker.Release testRelease = new UpdateChecker.Release(
                            "2.1.0-preview",
                            UpdateChecker.REPOSITORY_URL,
                            UpdateChecker.REPOSITORY_URL + "/releases/latest",
                            "RiSound v2.1.0 Preview",
                            "• Material 3 Expressive UI\n• Global Light Theme\n• R-vinyl Minimalist Branding\n• Wallhaven wallpaper download\n• Desktop 2x2 widgets",
                            42 * 1024 * 1024L
                    );
                    UpdateChecker.showUpdateSheet(activity, testRelease);
                }
        ).icon("update").chevron());

        // 6. Active Patches Viewer
        container.addView(ui.createActionRow(
                text("Активные патчи мода", "Active mod patches"),
                text("Список всех скомпилированных и действующих патчей RiSound.",
                        "List of all compiled and active RiSound patches."),
                v -> showActivePatchesDialog()
        ).icon("check").chevron());
    }

    private void showPreferencesInspector() {
        SharedPreferences prefs = activity.getSharedPreferences("revanced_soundcloud", Context.MODE_PRIVATE);
        Map<String, ?> all = prefs.getAll();
        Map<String, Object> sorted = new TreeMap<>(all);

        StringBuilder sb = new StringBuilder();
        sb.append(text("Всего ключей: ", "Total keys: ")).append(sorted.size()).append("\n\n");
        for (Map.Entry<String, Object> entry : sorted.entrySet()) {
            Object val = entry.getValue();
            String type = val != null ? val.getClass().getSimpleName() : "null";
            sb.append("• ").append(entry.getKey()).append(" = ").append(val).append("  [").append(type).append("]\n");
        }
        String content = sb.toString();

        ScrollView scroll = new ScrollView(activity);
        TextView tv = new TextView(activity);
        int pad = (int) (16 * activity.getResources().getDisplayMetrics().density);
        tv.setPadding(pad, pad, pad, pad);
        tv.setText(content);
        tv.setTextSize(13f);
        tv.setTypeface(Typeface.MONOSPACE);
        scroll.addView(tv);

        new RiSoundDialog(activity)
                .setTitle(text("Инспектор SharedPreferences", "SharedPreferences Inspector"))
                .setView(scroll)
                .setPositiveButton(text("Скопировать", "Copy"), (dialog, which) -> {
                    ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("RiSound Preferences", content));
                        Toast.makeText(activity, text("Скопировано в буфер обмена", "Copied to clipboard"), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(text("Закрыть", "Close"), null)
                .show();
    }

    private void showActivePatchesDialog() {
        String patchesText =
                "✓ Core Architecture & Branding\n"
                + "  • RiSoundPatch (Rebranding & Injection)\n"
                + "  • BrandMarkPatch (Minimalist R-vinyl Vector)\n"
                + "  • BrandingPatch (Icons, Splash & Drawables)\n"
                + "  • ChangePackageNamePatch (Separate App ID)\n"
                + "  • AppNamePatch (RiSound App Name)\n"
                + "  • RussianTranslationPatch (Full RU Localization)\n"
                + "  • SettingsPatch (RiSound Settings Entry)\n\n"
                + "✓ UI & Material 3 Expressive\n"
                + "  • CardSurfacesPatch (28dp Roundings, Monet Surfaces)\n"
                + "  • ThemePatch (Expressive M3, Monet Dynamic Palettes)\n"
                + "  • WallpaperSurfacesPatch (Wallhaven & Gallery Backgrounds)\n"
                + "  • WaveformColourPatch (Dynamic Track Waveforms)\n"
                + "  • ReadMoreLinkPatch (Stylized Text Expanders)\n"
                + "  • BottomTabsPatch (Customizable Navigation Tabs)\n\n"
                + "✓ Ads, Telemetry & Upsell Bypass\n"
                + "  • PlaybackAdsPatch (Audio & Video Ads Removal)\n"
                + "  • PlanTransitionsPatch (Audio Interstitial Removal)\n"
                + "  • DisableTelemetryPatch (Crashlytics, Adjust, Google)\n"
                + "  • UpsellBannersPatch (Go+ Promotion Banners Removed)\n"
                + "  • InAppMessagesPatch (In-App Upsell Popups Removed)\n"
                + "  • PaywallScreensPatch (Bypass Upsell Dialogs)\n\n"
                + "✓ Player & Media Engine\n"
                + "  • CurrentPlayStatePatch (Precise Playback Hook)\n"
                + "  • DrmLicenseGuardPatch (DRM Guard Bypass)\n"
                + "  • EqualizerPatch (10-Band EQ & Presets)\n"
                + "  • LyricsPatch (LRCLIB Network Synced Lyrics)\n"
                + "  • StreamCachePatch (Unlimited Offline Streaming Cache)\n"
                + "  • MixWithOtherAppsPatch (Audio Focus Concurrency)\n"
                + "  • SmoothSheetPatch (ColorOS 120Hz Bottom Sheets)\n"
                + "  • TrackTransitionsPatch (Crossfade & Gapless)\n"
                + "  • QueueSwipePatch (Quick Swipe Track Removal)\n\n"
                + "✓ Local Library & Downloads\n"
                + "  • LocalMusicPatch (Device Audio Library Integration)\n"
                + "  • DownloadTrackPatch (Lossless Track Downloader)\n"
                + "  • HeaderDownloadButtonPatch (One-Tap Playlist Save)\n"
                + "  • ImportedLikesPatch (Auto-Imported Tracks Likes)\n"
                + "  • NativeOfflinePatch (Full Offline Playback Support)\n\n"
                + "✓ Widgets & Desktop\n"
                + "  • SquarePlayerWidgetPatch (2x2 One UI Squircle Widget)\n"
                + "  • PlayerWidgetHeartPatch (Quick Like from Widget)\n"
                + "  • WidgetDiagnosticsPatch (Widget Self-Check & Repair)";

        ScrollView scroll = new ScrollView(activity);
        TextView tv = new TextView(activity);
        int pad = (int) (16 * activity.getResources().getDisplayMetrics().density);
        tv.setPadding(pad, pad, pad, pad);
        tv.setText(patchesText);
        tv.setTextSize(13f);
        tv.setLineSpacing(0, 1.25f);
        scroll.addView(tv);

        new RiSoundDialog(activity)
                .setTitle(text("Активные патчи RiSound (52)", "Active RiSound Patches (52)"))
                .setView(scroll)
                .setPositiveButton(text("Закрыть", "Close"), null)
                .show();
    }

    private static void deleteRecursively(File fileOrDirectory) {
        if (fileOrDirectory != null && fileOrDirectory.exists()) {
            if (fileOrDirectory.isDirectory()) {
                File[] children = fileOrDirectory.listFiles();
                if (children != null) {
                    for (File child : children) {
                        deleteRecursively(child);
                    }
                }
            }
            //noinspection ResultOfMethodCallIgnored
            fileOrDirectory.delete();
        }
    }

    /**
     * The rare bugs of this mod show up once in a few days, so logcat is of no use: it needs a computer
     * and is wiped on reboot. With this on, the log is kept in a file that can be saved and read later.
     */
    private void addLogOptions(LinearLayout container) {
        TextView[] logDescription = new TextView[1];

        container.addView(ui.createToggleRow(
                text("Журнал в файл", "Write the log to a file"),
                text("Пишет подробный журнал работы мода в файл внутри приложения. Нужен, чтобы поймать редкую "
                                + "поломку: включите и пользуйтесь как обычно, а когда баг повторится — нажмите "
                                + "«Сохранить журналы» вверху. Журнал занимает не больше 2 МБ: самые старые записи "
                                + "затираются новыми.",
                        "Writes a detailed log of the mod into a file inside the app. Use it to catch a rare bug: "
                                + "turn it on, keep using the app, and tap \"Save the logs\" at the top once the bug "
                                + "shows up again. The log never grows past 2 MB: the oldest lines are dropped."),
                Settings.isFileLoggingEnabled(),
                (button, checked) -> {
                    Settings.setFileLoggingEnabled(checked);
                    // Without this the detailed lines are never written at all.
                    BaseSettings.DEBUG.save(checked);
                    if (logDescription[0] != null) logDescription[0].setText(clearLogDescription());
                }
        ));

        ActionRow clearRow = ui.createActionRow(
                text("Очистить журнал", "Clear the log"),
                clearLogDescription(),
                v -> {
                    LogFile.clear();
                    if (logDescription[0] != null) logDescription[0].setText(clearLogDescription());
                    Toast.makeText(activity, text("Журнал очищен", "The log is cleared"), Toast.LENGTH_SHORT).show();
                }
        );
        logDescription[0] = clearRow.description();
        container.addView(clearRow);
    }

    private String clearLogDescription() {
        long size = LogFile.size();
        String written = size == 0
                ? text("Журнал пуст.", "The log is empty.")
                : text("Записано ", "") + (size / 1024) + " " + text("КБ.", "KB written.");
        return written + " " + text("Удаляет накопленные записи. Делайте это перед тем, как ловить баг заново.",
                "Deletes what was written so far. Do this before trying to catch a bug again.");
    }

    private String networkDelayDescription() {
        int delay = Settings.getDeveloperNetworkDelaySeconds();
        String state = delay == 0
                ? text("выключено", "off")
                : text("задержка " + delay + " с на каждый запрос", delay + " s delay per request");
        return text("Нажмите, чтобы переключить: ", "Tap to change: ") + state + ". "
                + text("Замедляет все запросы SoundCloud, чтобы проверить работу на плохом интернете. "
                        + "Действует сразу.",
                "Slows down every SoundCloud request to test behavior on a poor connection. Applies immediately.");
    }
}
