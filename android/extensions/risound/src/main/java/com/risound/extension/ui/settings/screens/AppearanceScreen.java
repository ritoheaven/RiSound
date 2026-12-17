package com.risound.extension.ui.settings.screens;

import static com.risound.extension.system.shared.text.Lang.text;

import android.widget.LinearLayout;

import com.risound.extension.ui.settings.search.SearchEntry;
import com.risound.extension.system.shared.ui.RiSoundDialog;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.wallpaper.WallpaperRows;
import com.risound.extension.ui.wallpaper.WallpaperStore;
import com.risound.extension.widgets.widget.WidgetHeart;
import com.risound.extension.settings.BoolSettings;
import com.risound.extension.settings.Settings;
import com.risound.extension.ui.settings.framework.ActionRow;
import com.risound.extension.ui.settings.framework.SectionScreen;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.framework.SubRows;
import com.risound.extension.ui.settings.preview.ParticlePreviewCard;
import com.risound.extension.ui.settings.rows.CardRows;
import com.risound.extension.ui.settings.rows.SoundCloudLinks;
import com.risound.extension.ui.settings.theme.CustomThemeScreen;
import com.risound.extension.ui.settings.theme.ThemeDropdown;
import com.risound.extension.ui.theme.NightMode;

/** Theme, wallpaper, app icon and language. */
public final class AppearanceScreen extends SectionScreen {
    /** The state line of the links row; the user changes it in the system's page and comes back. */
    private android.widget.TextView linksDescription;

    @Override
    public void onResume() {
        if (linksDescription != null) linksDescription.setText(SoundCloudLinks.describe(activity));
    }
    @Override
    public void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        if (requestCode != WallpaperRows.REQUEST_OWN_PICTURE || resultCode != android.app.Activity.RESULT_OK
                || data == null || data.getData() == null) return;
        WallpaperRows.onPicturePicked(activity, data.getData());
    }

    static final String ID = "appearance";

    public AppearanceScreen(SettingsUi ui) {
        super(ui);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String title() {
        return text("Оформление", "Appearance");
    }

    @Override
    public String description() {
        return text("Тема, обои, анимация, плеер, иконка приложения, язык", "Theme, wallpaper, animation, player, app icon, language");
    }

    @Override
    public String iconKey() {
        return "appearance";
    }

    @Override
    public String keywords() {
        return text("тема цвет обои фон иконка язык анимация плеер оформление", "theme color wallpaper background icon language animation player appearance");
    }

    @Override
    public String summary() {
        String current = RiSoundTheme.current();
        String name = RiSoundTheme.SOUNDCLOUD.equals(current) ? "SoundCloud" : current;
        for (RiSoundTheme.Theme theme : RiSoundTheme.all(activity)) {
            if (theme.id.equals(current)) name = theme.name();
        }
        return text("Тема ", "Theme ") + name + text(" · обои ", " · wallpaper ")
                + (WallpaperStore.isActive() ? text("вкл", "on") : text("выкл", "off"));
    }

    @Override
    public void fill(LinearLayout list) {
        list.addView(ui.createSubHeading(text("Стиль интерфейса", "Interface style")));
        list.addView(ui.createToggleRow(
                text("Material 3 Expressive (BETA)", "Material 3 Expressive (BETA)"),
                text("Динамическая системная палитра Monet (Material You), выразительные скругления (28dp), акцентные контейнеры и плавная физика анимаций.",
                        "Dynamic Monet (Material You) system palette, expressive rounded corners (28dp), tonal containers, and fluid physics animations."),
                BoolSettings.MATERIAL_EXPRESSIVE,
                (button, checked) -> RiSoundTheme.promptRestart(activity)
        ).icon("theme").brief(text("Динамические цвета системы, скругления 28dp и акцентные формы.",
                "Dynamic system colors, 28dp curves, and expressive containers.")));

        list.addView(ui.createToggleRow(
                text("AMOLED режим (глубокий чёрный)", "AMOLED mode (deep black)"),
                text("Чистый чёрный цвет фона (#000000) для поверхностей при активном Material 3 Expressive.",
                        "Pure black background (#000000) for surfaces when Material 3 Expressive is active."),
                BoolSettings.MATERIAL_EXPRESSIVE_AMOLED,
                (button, checked) -> RiSoundTheme.promptRestart(activity)
        ).icon("theme").brief(text("Чистый чёрный фон #000000.", "Pure black background #000000.")));

        // The theme picker is not a row of its own: the search finds it by the theme names, Monet's "Material You" and its colours.
        StringBuilder themeNames = new StringBuilder("RiSound, SoundCloud");
        for (RiSoundTheme.Theme theme : RiSoundTheme.all(activity)) themeNames.append(", ").append(theme.name());
        SearchEntry themeEntry = ui.recordForSearch(text("Тема", "Theme"),
                themeNames + text(", Material You, цвета обоев", ", Material You, wallpaper colours"));
        if (themeEntry != null) themeEntry.addKeywords(text("оформление стиль цвет внешний вид тёмная светлая режим ночь день",
                "appearance style colour look dark light mode night day"));
        addThemeRows(list);
        new WallpaperRows(ui).addTo(list);
        new CardRows(ui).addTo(list);
        addPlayerRows(list);
        addHomeRows(list);

        list.addView(ui.createSubHeading(text("Приложение", "App")));
        addLanguageRow(list);
        ActionRow links = ui.createActionRow(text("Открывать ссылки SoundCloud в RiSound", "Open SoundCloud links in RiSound"),
                text("Ссылки на треки, плейлисты и профили из браузера и мессенджеров открываются в RiSound. Android "
                                + "разрешает это только вручную, один раз: в системном окне «Открывать по умолчанию».",
                        "Links to tracks, playlists and profiles from a browser or a messenger open in RiSound. Android "
                                + "allows it only by hand, once: in the system page \"Open by default\"."),
                v -> SoundCloudLinks.open(activity));
        links.icon("link").chevron();
        linksDescription = links.description();
        linksDescription.setText(SoundCloudLinks.describe(activity));
        list.addView(links);
        list.addView(ui.openScreenRow(text("Иконка приложения", "App icon"),
                text("Цвет и градиент значка на рабочем столе", "Colour and gradient of the home screen icon"),
                AppIconScreen.ID).icon("appicon"));
    }

    /** The theme picker, the colours of the own theme and the animated background. */
    private void addThemeRows(LinearLayout list) {
        list.addView(ui.createSubHeading(text("Тема", "Theme")));
        list.addView(new ThemeDropdown(ui).create());
        RiSoundTheme.Theme shown = RiSoundTheme.currentTheme(activity);
        String alwaysDark = shown != null && shown.darkOnly
                ? text(" Тема «", " Theme \"") + shown.name()
                        + text("» всегда тёмная: светлый режим её не меняет.",
                        "\" is always dark: the light mode does not change it.")
                : "";
        list.addView(ui.createChoiceRow(
                text("Режим темы", "Theme mode"),
                text("Тёмная по умолчанию. Светлая включает светлый вид SoundCloud и светлые цвета темы, «Как на телефоне» "
                                + "повторяет системную тёмную тему. Приложение перезапустится.",
                        "Dark by default. Light switches SoundCloud and the theme to their light look; System follows the "
                                + "phone's dark theme. The app restarts.")
                        + alwaysDark,
                Settings.THEME_MODE, NightMode.MODE_DARK,
                new long[]{NightMode.MODE_DARK, NightMode.MODE_LIGHT, NightMode.MODE_SYSTEM},
                new String[]{text("Тёмная", "Dark"), text("Светлая", "Light"), text("Как на телефоне", "System")},
                () -> RiSoundTheme.promptRestart(activity)));
        list.addView(ui.createSliderRow(
                text("Глобальный радиус скругления", "Global corner radius"),
                text("Радиус скругления для всех карточек, диалогов, панелей и плеера (0–28 dp).",
                        "Corner radius for all cards, dialogs, panels, and player (0–28 dp)."),
                28,
                Math.min(28, (int) Settings.getLong(Settings.CARDS_RADIUS, com.risound.extension.ui.theme.CardLook.DEFAULT_RADIUS_DP)),
                value -> value + " dp",
                value -> {},
                value -> {
                    Settings.putLong(Settings.CARDS_RADIUS, value);
                    com.risound.extension.ui.theme.CardSurfaces.onLookChanged();
                    activity.recreate();
                },
                null
        ));
        list.addView(ui.openScreenRow(text("Цвета своей темы", "Custom theme colours"),
                text("Выберите акцент и фон, остальное подберётся само. Тема «Своя тема» из списка выше.",
                        "Pick an accent and a background and the rest follows. This is the \"Custom theme\" of the list above."),
                CustomThemeScreen.ID).icon("theme"));
        SubRows effectOptions = ui.createSubRows();
        list.addView(ui.createToggleRow(
                text("Анимация темы", "Theme animation"),
                text("Лёгкий живой фон: искры у «Алого», звёзды у «Кобальта», светлячки у «Мяты», лепестки у «Сакуры», "
                                + "сканер у «Лайма», снег и иней у «Зимы». Замирает в режиме экономии батареи и когда анимации выключены в Android.",
                        "A light living background: sparks for Scarlet, stars for Cobalt, fireflies for Mint, petals for "
                                + "Sakura, a scanner for Lime, snow and frost for Winter. Stands still in battery saver mode and when Android's "
                                + "animations are off."),
                BoolSettings.THEME_EFFECTS,
                effectOptions,
                (button, checked) -> {
                    com.risound.extension.ui.theme.ThemeBackdrop.reloadImmediate(activity);
                }
        ).icon("animation").brief(text("Лёгкий живой фон: искры, звёзды, снег.", "A light living background: sparks, stars, snow.")));

        String[] effectKeys = {
                "default",
                "scarlet",
                "cobalt",
                "mint",
                "sakura",
                "winter",
                "storm",
                "vinyl",
                "lime",
                "custom",
                "none"
        };
        String[] effectLabels = {
                text("По умолчанию для темы", "Theme default"),
                text("Искры (Алый)", "Sparks (Scarlet)"),
                text("Звёзды и метеоры (Кобальт)", "Stars (Cobalt)"),
                text("Светлячки (Мята)", "Fireflies (Mint)"),
                text("Лепестки сакуры (Сакура)", "Petals (Sakura)"),
                text("Снег и иней (Зима)", "Snow (Winter)"),
                text("Буря и молнии (Шторм)", "Storm"),
                text("Винил (Пластинка)", "Vinyl"),
                text("Квадраты (Лайм)", "Squares (Lime)"),
                text("Свои частицы", "Custom particles"),
                text("Без эффекта", "No effect")
        };
        String currentEffect = Settings.getString(Settings.GLOBAL_THEME_EFFECT, "default");
        int curEffectIdx = 0;
        for (int i = 0; i < effectKeys.length; i++) {
            if (effectKeys[i].equals(currentEffect)) { curEffectIdx = i; break; }
        }

        ParticlePreviewCard previewCard = new ParticlePreviewCard(activity, ui);
        float densityVal = Settings.getLong(Settings.THEME_EFFECTS_DENSITY, 100) / 100f;
        previewCard.setEffect(currentEffect, densityVal);
        effectOptions.addView(previewCard);

        ActionRow[] selectorHolder = new ActionRow[1];
        Runnable openEffectDialog = () -> {
            String cur = Settings.getString(Settings.GLOBAL_THEME_EFFECT, "default");
            int selected = 0;
            for (int i = 0; i < effectKeys.length; i++) {
                if (effectKeys[i].equals(cur)) { selected = i; break; }
            }
            new RiSoundDialog(activity)
                    .setTitle(text("Эффект частиц", "Particle effect"))
                    .setSingleChoiceItems(effectLabels, selected, (dialog, which) -> {
                        Settings.putString(Settings.GLOBAL_THEME_EFFECT, effectKeys[which]);
                        dialog.dismiss();
                        if (selectorHolder[0] != null) {
                            selectorHolder[0].value(effectLabels[which]);
                        }
                        float d = Settings.getLong(Settings.THEME_EFFECTS_DENSITY, 100) / 100f;
                        previewCard.setEffect(effectKeys[which], d);
                        com.risound.extension.ui.theme.ThemeBackdrop.reloadImmediate(activity);
                    })
                    .show();
        };

        previewCard.setOnClickListener(v -> openEffectDialog.run());

        ActionRow effectSelector = ui.createActionRow(text("Эффект частиц", "Particle effect"), "", v -> openEffectDialog.run());
        selectorHolder[0] = effectSelector;
        effectSelector.value(curEffectIdx < effectLabels.length ? effectLabels[curEffectIdx] : effectLabels[0]);
        effectOptions.addView(effectSelector);

        effectOptions.addView(ui.createChoiceRow(text("Количество частиц", "Particle amount"), null,
                Settings.THEME_EFFECTS_DENSITY, 100, new long[]{50, 100, 160},
                new String[]{text("Меньше", "Fewer"), text("Как в макете", "As designed"), text("Больше", "More")},
                () -> {
                    float d = Settings.getLong(Settings.THEME_EFFECTS_DENSITY, 100) / 100f;
                    String eff = Settings.getString(Settings.GLOBAL_THEME_EFFECT, "default");
                    previewCard.setEffect(eff, d);
                    com.risound.extension.ui.theme.ThemeBackdrop.reloadImmediate(activity);
                }));
        list.addView(effectOptions);
    }

    /** The new player and what belongs to it. */
    private void addPlayerRows(LinearLayout list) {
        list.addView(ui.createSubHeading(text("Плеер", "Player")));
        // Part of the new player, so it shows only with it.
        SubRows playerOptions = ui.createSubRows();
        list.addView(ui.createToggleRow(
                text("Новый плеер (бета)", "New player (beta)"),
                text("Полноэкранный плеер в стиле темы: обложка плавно уходит в цвет темы, название и исполнитель без "
                                + "чёрных плашек, волна и время в акценте, кнопки — тёмное стекло, в уведомлении — фон темы. "
                                + "Работает с темами RiSound, "
                                + "не с видом SoundCloud. Приложение перезапустится.",
                        "The full screen player in the theme's style: the artwork fades into the theme's colour, the title "
                                + "and artist without black boxes, the waveform and time in the accent, the buttons in dark "
                                + "glass, the theme's background in the notification. Works with the RiSound themes, not with the SoundCloud look. The app restarts."),
                RiSoundTheme.isPlayerSkinEnabled(),
                (button, checked) -> {
                    Settings.putBoolean(RiSoundTheme.PLAYER_SKIN_KEY, checked);
                    if (!RiSoundTheme.SOUNDCLOUD.equals(RiSoundTheme.current())) RiSoundTheme.promptRestart(activity);
                    playerOptions.follow(checked);
                }
        ).icon("player").brief(text("Полноэкранный плеер в стиле темы.", "A full-screen player in the theme's style.")));
        playerOptions.follow(RiSoundTheme.isPlayerSkinEnabled());
        list.addView(playerOptions);

        list.addView(ui.createToggleRow(
                text("Плавное сворачивание плеера", "Smooth player collapse"),
                text("Плеер сворачивается и раскрывается без рывков: пока он движется, RiSound не перерисовывает "
                                + "обложку зря и ставит анимацию темы на паузу. Если что-то выглядит не так, "
                                + "выключите: плеер станет таким, как в SoundCloud. Действует со следующего движения плеера.",
                        "The player collapses and opens without stutter: while it moves, RiSound does not redraw the "
                                + "artwork needlessly and pauses the theme animation. If something looks wrong, turn it "
                                + "off: the player goes back to SoundCloud's own behaviour. Applies from the next move of the player."),
                BoolSettings.SMOOTH_PLAYER_COLLAPSE
        ).icon("animation").brief(text("Плеер сворачивается без рывков.", "The player collapses without stutter.")));
    }

    /** The home screen header and the widget. */
    private void addHomeRows(LinearLayout list) {
        list.addView(ui.createSubHeading(text("Главная и виджет", "Home and widget")));
        list.addView(ui.createToggleRow(
                text("Без приветствия на главной", "No greeting on the home screen"),
                text("Убирает надпись «Привет, имя / Что послушаем?» над главной, которую ставят некоторые темы: "
                                + "список начинается сразу под верхней панелью. Главная меняется, когда её откроют снова.",
                        "Removes the \"Hello, name / What shall we play?\" heading some themes put above the home "
                                + "screen: the list starts right under the top bar. The home screen changes when it is "
                                + "opened again."),
                BoolSettings.HIDE_HOME_GREETING
        ).icon("home").brief(text("Убирает «Привет, … Что послушаем?».", "Removes \"Hello, … What shall we play?\".")));
        list.addView(ui.createToggleRow(
                text("Без картинки в шапке «Ваши лайки» и «Загрузки»", "No picture at the top of \"Your likes\" and \"Downloads\""),
                text("Убирает сердца за заголовком «Ваши лайки», стрелку за заголовком «Загрузки» и карточки за заголовком покупок: остаётся фон темы. "
                                + "Выключено — картинка в цвете темы. С обоями картинки нет всегда, шапка не закрывает обои. "
                                + "Открытая страница меняется, когда её откроют снова.",
                        "Removes the hearts behind the \"Your likes\" title, the arrow behind the \"Downloads\" title and the cards behind the purchases title: "
                                + "the theme's background stays. Off: the picture in the theme's colour. With a wallpaper "
                                + "there is never a picture, so the header does not cover the wallpaper. A page already "
                                + "open changes when it is opened again."),
                BoolSettings.HIDE_HEADER_ARTWORK
        ).icon("wallpaper").brief(text("Убирает сердца за заголовком «Ваши лайки».", "Removes the hearts behind \"Your likes\".")));
        list.addView(ui.createToggleRow(
                text("Сердечко в виджете под цвет обложки", "Widget heart in the cover colour"),
                text("Сердечко в виджете плеера на рабочем столе берёт цвет обложки играющего трека. У серой обложки и "
                                + "у трека без обложки — цвет акцента темы, а с видом SoundCloud — как у SoundCloud. "
                                + "Выключено — сердечко как у SoundCloud. Виджет обновляется сразу.",
                        "The heart of the player widget on the home screen takes the colour of the playing track's "
                                + "cover. For a grey cover or a track without one it takes the theme's accent, and with "
                                + "the SoundCloud look it stays as SoundCloud draws it. Off: SoundCloud's own heart. "
                                + "The widget updates at once."),
                WidgetHeart.isEnabled(),
                (button, checked) -> {
                    Settings.putBoolean(
                            WidgetHeart.COVER_COLOR_KEY, checked);
                    WidgetHeart.refresh(activity);
                }
        ).icon("widget").brief(text("Сердечко виджета берёт цвет обложки играющего трека.",
                "The widget heart takes the colour of the playing track's cover.")));
        list.addView(ui.openScreenRow(
                text("Виджет рабочего стола", "Desktop widget"),
                text("Стиль фона (прозрачный, стекло, под обложку, цвет темы), скругление, прозрачность и видимость элементов.",
                        "Background style (transparent, frosted glass, cover adaptive, theme surface), corner radius, opacity, and element visibility."),
                WidgetSettingsScreen.ID
        ).icon("widget"));
    }

    /** The app language: as in the system, Russian or English. Android 13+ keeps it per app. */
    private void addLanguageRow(LinearLayout list) {
        if (!LanguageChoice.available()) return;
        String[] labels = LanguageChoice.labels();
        ActionRow row = ui.createActionRow(text("Язык приложения", "App language"), "", v -> LanguageChoice.show(activity));
        row.icon("language").value(labels[LanguageChoice.chosen(activity)]);
        list.addView(row);
    }
}
