package com.risound.extension.ui.settings;

import static com.risound.extension.system.shared.Lang.text;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.risound.extension.system.update.UpdateChecker;

/**
 * Support screen tailored for Heaven Rito:
 * Developer/Artist info, Telegram channel, support/donations, FAQ, and credits.
 */
final class SupportScreen extends SectionScreen {
    static final String ID = "support";

    private static final String TELEGRAM_CHANNEL = "https://t.me/ritoheaven";
    private static final String TELEGRAM_CHAT = "https://t.me/ritoheaven";
    private static final String ORIGINAL_PROJECT_URL = "https://github.com/Allvoid/arsound";

    SupportScreen(SettingsUi ui) {
        super(ui);
    }

    @Override
    String id() {
        return ID;
    }

    @Override
    String title() {
        return text("Поддержка", "Support");
    }

    @Override
    String description() {
        return text("Связь с разработчиком, Telegram-канал, помощь и поддержка проекта",
                "Developer contact, Telegram channel, help, and project support");
    }

    @Override
    String iconKey() {
        return "link";
    }

    @Override
    String keywords() {
        return text("саппорт поддержка помощь heaven rito telegram канал донат donate чат баг фидбек faq",
                "support help heaven rito telegram channel donate chat bug feedback faq");
    }

    @Override
    String summary() {
        return text("Telegram: @ritoheaven", "Telegram: @ritoheaven");
    }

    @Override
    void fill(LinearLayout list) {
        list.addView(ui.createSubHeading(text("Разработчик", "Developer")));
        list.addView(ui.createActionRow(
                text("Heaven Rito", "Heaven Rito"),
                text("Developer / Artist • Создатель RiSound Expressive Edition",
                        "Developer / Artist • Creator of RiSound Expressive Edition"),
                v -> openUrl(TELEGRAM_CHANNEL)
        ).icon("music").chevron());

        list.addView(ui.createActionRow(
                text("Telegram-канал", "Telegram Channel"),
                text("@ritoheaven — обновления, музыка, анонсы и релизы",
                        "@ritoheaven — updates, music, announcements, and releases"),
                v -> openUrl(TELEGRAM_CHANNEL)
        ).icon("link").chevron());

        list.addView(ui.createSubHeading(text("Обратная связь", "Feedback & Community")));
        list.addView(ui.createActionRow(
                text("Связаться с автором / Предложить идею", "Contact Author / Suggest Feature"),
                text("Написать в Telegram @ritoheaven (вопросы, багрепорты, пожелания)",
                        "Write in Telegram @ritoheaven (questions, bug reports, requests)"),
                v -> openUrl(TELEGRAM_CHAT)
        ).icon("chat").chevron());

        list.addView(ui.createActionRow(
                text("Скопировать ссылку на канал", "Copy Channel Link"),
                text("t.me/ritoheaven", "t.me/ritoheaven"),
                v -> {
                    ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("Telegram", TELEGRAM_CHANNEL));
                        Toast.makeText(activity, text("Ссылка скопирована в буфер обмена", "Link copied to clipboard"),
                                Toast.LENGTH_SHORT).show();
                    }
                }
        ).icon("link"));

        list.addView(ui.createSubHeading(text("Поддержать проект", "Support the Project")));
        list.addView(ui.createActionRow(
                text("Поддержать автора", "Support the Developer"),
                text("Если вам нравится RiSound, вы можете поддержать разработку и музыкальные релизы Heaven Rito напрямую через Telegram: @ritoheaven",
                        "If you enjoy RiSound, you can support development and music releases by Heaven Rito directly via Telegram: @ritoheaven"),
                v -> openUrl(TELEGRAM_CHANNEL)
        ).icon("favorite").chevron());

        list.addView(ui.createSubHeading(text("Частые вопросы (FAQ)", "FAQ & Guide")));
        list.addView(ui.createActionRow(
                text("Material 3 Expressive", "Material 3 Expressive"),
                text("Динамическая системная палитра Monet, выразительные скругления 28dp, нативные Material-компоненты (MaterialSwitch, Slider, MaterialCardView) и плавные пружинистые микроанимации.",
                        "Dynamic system Monet palette, expressive 28dp curves, native Material components (MaterialSwitch, Slider, MaterialCardView), and fluid spring micro-interactions."),
                null
        ).icon("theme"));

        list.addView(ui.createActionRow(
                text("HQ Audio и безлимитный стриминг", "HQ Audio & Unlimited Streaming"),
                text("RiSound автоматически снимает региональные ограничения, блокирует аудио- и баннерную рекламу, а также разблокирует стриминг в высоком качестве.",
                        "RiSound automatically removes regional restrictions, blocks audio and banner ads, and unlocks high-quality streaming."),
                null
        ).icon("music"));

        list.addView(ui.createActionRow(
                text("Таймер сна и фокус звука", "Sleep Timer & Audio Focus"),
                text("Установите таймер сна в настройках воспроизведения с плавным затуханием громкости. Опция «Микшировать звук» позволяет слушать музыку одновременно с другими приложениями.",
                        "Set sleep timer in playback settings with smooth volume fade-out. 'Mix with other apps' allows playing music alongside other audio."),
                null
        ).icon("settings"));

        list.addView(ui.createSubHeading(text("Благодарности (Credits)", "Credits")));
        list.addView(ui.createActionRow(
                text("Allvoid / Arsound", "Allvoid / Arsound"),
                text("Оригинальный создатель модификации Arsound\nGitHub: github.com/Allvoid/arsound",
                        "Original creator of the Arsound modification\nGitHub: github.com/Allvoid/arsound"),
                v -> openUrl(ORIGINAL_PROJECT_URL)
        ).icon("link").chevron());
        list.addView(ui.createActionRow(
                text("ReVanced", "ReVanced"),
                text("Модульная база патчей для Android-приложений (revanced.app)",
                        "Modular patcher foundation for Android apps (revanced.app)"),
                v -> openUrl("https://revanced.app")
        ).icon("link").chevron());
    }

    private void openUrl(String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ex) {
            Toast.makeText(activity, text("Не удалось открыть ссылку", "Could not open link"),
                    Toast.LENGTH_SHORT).show();
        }
    }
}
