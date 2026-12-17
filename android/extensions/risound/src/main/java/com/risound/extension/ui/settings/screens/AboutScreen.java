package com.risound.extension.ui.settings.screens;

import static com.risound.extension.system.shared.text.Lang.text;

import android.widget.LinearLayout;

import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.system.update.UpdateChecker;
import com.risound.extension.ui.settings.framework.LogoMark;
import com.risound.extension.ui.settings.framework.SectionScreen;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.rows.SupportLinks;

/**
 * Unified About & Credits screen:
 * - App overview & version details
 * - Development & authorship: Heaven Rito (@ritoheaven)
 * - Community, contact, and project support
 * - Comprehensive Credits: Heaven Rito, Allvoid, ReVanced Team, Wallhaven, LRCLIB, Last.fm/Deezer, AndroidX/Material Design
 * - Frequently Asked Questions (FAQ)
 */
public final class AboutScreen extends SectionScreen {
    public static final String ID = "about";

    public AboutScreen(SettingsUi ui) {
        super(ui);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String title() {
        return text("О приложении", "About");
    }

    @Override
    public String description() {
        return text("Информация о RiSound, автор, связь, FAQ и благодарности",
                "Information about RiSound, author, contact, FAQ, and credits");
    }

    @Override
    public String iconKey() {
        return "about";
    }

    @Override
    public String keywords() {
        return text("автор разработчик risound allvoid heaven rito telegram канал о программе версия лицензия credits поддержка faq",
                "author developer risound allvoid heaven rito telegram channel about version license credits support faq");
    }

    @Override
    public String summary() {
        return text("Версия ", "Version ") + UpdateChecker.VERSION;
    }

    @Override
    public void fill(LinearLayout list) {
        int accent = RiSoundTheme.palette(activity, "special");
        if (accent == 0) accent = 0xFF4C7BFE;
        LinearLayout hero = new LinearLayout(activity);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(android.view.Gravity.CENTER);
        hero.setPadding(0, ui.dp(16), 0, ui.dp(12));

        android.widget.ImageView logo = new android.widget.ImageView(activity);
        logo.setImageDrawable(new LogoMark(accent));
        hero.addView(logo, new LinearLayout.LayoutParams(ui.dp(64), ui.dp(64)));

        android.widget.TextView title = ui.createText("H2.Primary", "RiSound");
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0, ui.dp(8), 0, ui.dp(2));
        hero.addView(title);

        android.widget.TextView version = ui.createText("Body.Secondary", "v" + UpdateChecker.VERSION + " • Expressive Edition");
        version.setGravity(android.view.Gravity.CENTER);
        hero.addView(version);

        list.addView(hero);

        list.addView(ui.createSubHeading(text("О проекте", "About Project")));
        list.addView(ui.createActionRow(
                text("RiSound", "RiSound"),
                text("Версия " + UpdateChecker.VERSION + " • Expressive Edition\n"
                                + "Масштабная модификация клиента SoundCloud: дизайн Material 3 Expressive, "
                                + "разблокировка HQ Audio, вырезание рекламы, пак адаптивных иконок и полезные QoL-функции.",
                        "Version " + UpdateChecker.VERSION + " • Expressive Edition\n"
                                + "Comprehensive SoundCloud client modification: Material 3 Expressive UI, "
                                + "HQ audio unlock, ad removal, adaptive vector icon pack, and streaming QoL features."),
                null
        ).icon("theme"));

        list.addView(ui.createSubHeading(text("Разработка и авторство", "Development & Authorship")));
        list.addView(SupportLinks.developerRow(ui));
        list.addView(SupportLinks.channelRow(ui,
                text("@ritoheaven — релизы, анонсы, музыка и новости проекта",
                        "@ritoheaven — releases, announcements, music, and project news")));
        list.addView(SupportLinks.contactRow(ui));
        list.addView(SupportLinks.copyChannelRow(ui));

        list.addView(ui.createActionRow(
                text("Поддержать автора", "Support the Developer"),
                text("Поддержать разработку и музыкальные релизы Heaven Rito напрямую через Telegram: @ritoheaven",
                        "Support development and music releases by Heaven Rito directly via Telegram: @ritoheaven"),
                v -> SupportLinks.open(ui, SupportLinks.TELEGRAM)
        ).icon("favorite").chevron());

        list.addView(ui.createSubHeading(text("Благодарности (Credits)", "Credits & Attribution")));
        list.addView(ui.createActionRow(
                text("Heaven Rito (@ritoheaven)", "Heaven Rito (@ritoheaven)"),
                text("Автор ребрендинга, UI Material 3 Expressive, векторных иконок и QoL-фич",
                        "Creator of rebranding, Material 3 Expressive UI, vector icons, and QoL features"),
                v -> SupportLinks.open(ui, SupportLinks.TELEGRAM)
        ).icon("music").chevron());

        list.addView(ui.createActionRow(
                text("Allvoid (Arsound)", "Allvoid (Arsound)"),
                text("Оригинальный создатель модификации Arsound\nGitHub: github.com/Allvoid/arsound",
                        "Original creator of the Arsound modification\nGitHub: github.com/Allvoid/arsound"),
                v -> SupportLinks.open(ui, SupportLinks.ORIGINAL_PROJECT)
        ).icon("link").chevron());

        list.addView(ui.createActionRow(
                text("ReVanced Team", "ReVanced Team"),
                text("Модульная платформа и архитектура патчей для Android (revanced.app)",
                        "Modular patcher platform and architecture for Android (revanced.app)"),
                v -> SupportLinks.open(ui, SupportLinks.REVANCED)
        ).icon("link").chevron());

        list.addView(ui.createActionRow(
                text("Wallhaven API", "Wallhaven API"),
                text("Каталог качественных обоев высокой четкости (wallhaven.cc)",
                        "High definition wallpaper catalog API (wallhaven.cc)"),
                v -> SupportLinks.open(ui, "https://wallhaven.cc")
        ).icon("link").chevron());

        list.addView(ui.createActionRow(
                text("LRCLIB", "LRCLIB"),
                text("Открытая база синхронизированных текстов песен (lrclib.net)",
                        "Open source synchronized lyrics provider (lrclib.net)"),
                v -> SupportLinks.open(ui, "https://lrclib.net")
        ).icon("link").chevron());

        list.addView(ui.createActionRow(
                text("Last.fm & Deezer", "Last.fm & Deezer"),
                text("Скробблинг, метаданные треков и поиск дискографии",
                        "Scrobbling, track metadata, and discography search"),
                v -> SupportLinks.open(ui, "https://www.last.fm")
        ).icon("link").chevron());

        list.addView(ui.createActionRow(
                text("AndroidX & Material Design", "AndroidX & Material Design"),
                text("Компоненты Material 3 Expressive и библиотеки Android Jetpack",
                        "Material 3 Expressive guidelines and Android Jetpack libraries"),
                v -> SupportLinks.open(ui, "https://m3.material.io")
        ).icon("link").chevron());

        list.addView(ui.createSubHeading(text("Частые вопросы (FAQ)", "FAQ & Guide")));
        list.addView(ui.createActionRow(
                text("Material 3 Expressive", "Material 3 Expressive"),
                text("Динамическая системная палитра Monet, скругления 28dp, нативные переключатели, слайдеры и плавные физические анимации.",
                        "Dynamic system Monet palette, 28dp curves, native switches, sliders, and fluid physics animations."),
                null
        ).icon("theme"));

        list.addView(ui.createActionRow(
                text("HQ Audio и без рекламы", "HQ Audio & Ad-Free"),
                text("RiSound разблокирует стриминг в высоком качестве (HQ) и полностью вырезает аудиорекламу и баннеры подписки.",
                        "RiSound unlocks high quality streaming and eliminates all audio ads and subscription banners."),
                null
        ).icon("playback"));

        list.addView(ui.createActionRow(
                text("Таймер сна и Моя волна", "Sleep Timer & My Wave"),
                text("Таймер сна с мягким затуханием звука, умная персональная рекомендательная лента и чистые ссылки при шеринге без трекеров.",
                        "Sleep timer with smooth volume fade, smart personal recommendation feed, and clean sharing links without trackers."),
                null
        ).icon("settings"));
    }
}
