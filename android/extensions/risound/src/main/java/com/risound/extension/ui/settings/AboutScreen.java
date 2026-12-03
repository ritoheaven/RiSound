package com.risound.extension.ui.settings;

import static com.risound.extension.system.shared.Lang.text;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.system.update.UpdateChecker;

/**
 * Unified About & Credits screen:
 * - App overview & version details
 * - Development & authorship: Heaven Rito (@ritoheaven)
 * - Community, contact, and project support
 * - Comprehensive Credits: Heaven Rito, Allvoid/Arsound, ReVanced Team, Wallhaven, LRCLIB, Last.fm/Deezer, AndroidX/Material Design
 * - Frequently Asked Questions (FAQ)
 */
final class AboutScreen extends SectionScreen {
    static final String ID = "about";

    private static final String AUTHOR_TELEGRAM = "https://t.me/ritoheaven";
    private static final String ORIGINAL_PROJECT_URL = "https://github.com/Allvoid/arsound";

    AboutScreen(SettingsUi ui) {
        super(ui);
    }

    @Override
    String id() {
        return ID;
    }

    @Override
    String title() {
        return text("О приложении", "About");
    }

    @Override
    String description() {
        return text("Информация о RiSound, автор, связь, FAQ и благодарности",
                "Information about RiSound, author, contact, FAQ, and credits");
    }

    @Override
    String iconKey() {
        return "about";
    }

    @Override
    String keywords() {
        return text("автор разработчик risound arsound allvoid heaven rito telegram канал о программе версия лицензия credits поддержка faq",
                "author developer risound arsound allvoid heaven rito telegram channel about version license credits support faq");
    }

    @Override
    String summary() {
        return text("Версия ", "Version ") + UpdateChecker.VERSION;
    }

    @Override
    void fill(LinearLayout list) {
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
        list.addView(ui.createActionRow(
                text("Heaven Rito", "Heaven Rito"),
                text("Developer / Artist • Создатель RiSound Expressive Edition",
                        "Developer / Artist • Creator of RiSound Expressive Edition"),
                v -> openUrl(AUTHOR_TELEGRAM)
        ).icon("music").chevron());

        list.addView(ui.createActionRow(
                text("Telegram-канал", "Telegram Channel"),
                text("@ritoheaven — релизы, анонсы, музыка и новости проекта",
                        "@ritoheaven — releases, announcements, music, and project news"),
                v -> openUrl(AUTHOR_TELEGRAM)
        ).icon("link").chevron());

        list.addView(ui.createActionRow(
                text("Связаться с автором / Предложить идею", "Contact Author / Suggest Feature"),
                text("Написать в Telegram @ritoheaven (вопросы, багрепорты, пожелания)",
                        "Write in Telegram @ritoheaven (questions, bug reports, requests)"),
                v -> openUrl(AUTHOR_TELEGRAM)
        ).icon("chat").chevron());

        list.addView(ui.createActionRow(
                text("Скопировать ссылку на канал", "Copy Channel Link"),
                text("t.me/ritoheaven", "t.me/ritoheaven"),
                v -> {
                    ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("Telegram", AUTHOR_TELEGRAM));
                        Toast.makeText(activity, text("Ссылка скопирована в буфер обмена", "Link copied to clipboard"),
                                Toast.LENGTH_SHORT).show();
                    }
                }
        ).icon("link"));

        list.addView(ui.createActionRow(
                text("Поддержать автора", "Support the Developer"),
                text("Поддержать разработку и музыкальные релизы Heaven Rito напрямую через Telegram: @ritoheaven",
                        "Support development and music releases by Heaven Rito directly via Telegram: @ritoheaven"),
                v -> openUrl(AUTHOR_TELEGRAM)
        ).icon("favorite").chevron());

        list.addView(ui.createSubHeading(text("Благодарности (Credits)", "Credits & Attribution")));
        list.addView(ui.createActionRow(
                text("Heaven Rito (@ritoheaven)", "Heaven Rito (@ritoheaven)"),
                text("Автор ребрендинга, UI Material 3 Expressive, векторных иконок и QoL-фич",
                        "Creator of rebranding, Material 3 Expressive UI, vector icons, and QoL features"),
                v -> openUrl(AUTHOR_TELEGRAM)
        ).icon("music").chevron());

        list.addView(ui.createActionRow(
                text("Allvoid (Arsound)", "Allvoid (Arsound)"),
                text("Оригинальный создатель модификации Arsound\nGitHub: github.com/Allvoid/arsound",
                        "Original creator of the Arsound modification\nGitHub: github.com/Allvoid/arsound"),
                v -> openUrl(ORIGINAL_PROJECT_URL)
        ).icon("link").chevron());

        list.addView(ui.createActionRow(
                text("ReVanced Team", "ReVanced Team"),
                text("Модульная платформа и архитектура патчей для Android (revanced.app)",
                        "Modular patcher platform and architecture for Android (revanced.app)"),
                v -> openUrl("https://revanced.app")
        ).icon("link").chevron());

        list.addView(ui.createActionRow(
                text("Wallhaven API", "Wallhaven API"),
                text("Каталог качественных обоев высокой четкости (wallhaven.cc)",
                        "High definition wallpaper catalog API (wallhaven.cc)"),
                v -> openUrl("https://wallhaven.cc")
        ).icon("link").chevron());

        list.addView(ui.createActionRow(
                text("LRCLIB", "LRCLIB"),
                text("Открытая база синхронизированных текстов песен (lrclib.net)",
                        "Open source synchronized lyrics provider (lrclib.net)"),
                v -> openUrl("https://lrclib.net")
        ).icon("link").chevron());

        list.addView(ui.createActionRow(
                text("Last.fm & Deezer", "Last.fm & Deezer"),
                text("Скробблинг, метаданные треков и поиск дискографии",
                        "Scrobbling, track metadata, and discography search"),
                v -> openUrl("https://www.last.fm")
        ).icon("link").chevron());

        list.addView(ui.createActionRow(
                text("AndroidX & Material Design", "AndroidX & Material Design"),
                text("Компоненты Material 3 Expressive и библиотеки Android Jetpack",
                        "Material 3 Expressive guidelines and Android Jetpack libraries"),
                v -> openUrl("https://m3.material.io")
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

    private void openUrl(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            activity.startActivity(intent);
        } catch (Exception ex) {
            Toast.makeText(activity, text("Не удалось открыть ссылку", "Could not open link"), Toast.LENGTH_SHORT).show();
        }
    }
}
