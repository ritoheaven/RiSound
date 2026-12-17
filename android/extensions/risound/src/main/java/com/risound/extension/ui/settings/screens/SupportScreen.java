package com.risound.extension.ui.settings.screens;

import static com.risound.extension.system.shared.text.Lang.text;

import android.widget.LinearLayout;

import com.risound.extension.system.update.UpdateChecker;
import com.risound.extension.ui.settings.framework.SectionScreen;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.rows.SupportLinks;

/**
 * Support screen tailored for Heaven Rito:
 * Developer/Artist info, Telegram channel, support/donations, FAQ, and credits.
 */
public final class SupportScreen extends SectionScreen {
    public static final String ID = "support";

    public SupportScreen(SettingsUi ui) {
        super(ui);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String title() {
        return text("Поддержка", "Support");
    }

    @Override
    public String description() {
        return text("Связь с разработчиком, Telegram-канал, помощь и поддержка проекта",
                "Developer contact, Telegram channel, help, and project support");
    }

    @Override
    public String iconKey() {
        return "link";
    }

    @Override
    public String keywords() {
        return text("саппорт поддержка помощь heaven rito telegram канал донат donate чат баг фидбек faq",
                "support help heaven rito telegram channel donate chat bug feedback faq");
    }

    @Override
    public String summary() {
        return text("Telegram: @ritoheaven", "Telegram: @ritoheaven");
    }

    @Override
    public void fill(LinearLayout list) {
        list.addView(ui.createSubHeading(text("Разработчик", "Developer")));
        list.addView(SupportLinks.developerRow(ui));
        list.addView(SupportLinks.channelRow(ui,
                text("@ritoheaven — обновления, музыка, анонсы и релизы",
                        "@ritoheaven — updates, music, announcements, and releases")));

        list.addView(ui.createSubHeading(text("Обратная связь", "Feedback & Community")));
        list.addView(SupportLinks.contactRow(ui));
        list.addView(SupportLinks.copyChannelRow(ui));

        list.addView(ui.createSubHeading(text("Поддержать проект", "Support the Project")));
        list.addView(ui.createActionRow(
                text("Поддержать автора", "Support the Developer"),
                text("Если вам нравится RiSound, вы можете поддержать разработку и музыкальные релизы Heaven Rito напрямую через Telegram: @ritoheaven",
                        "If you enjoy RiSound, you can support development and music releases by Heaven Rito directly via Telegram: @ritoheaven"),
                v -> SupportLinks.open(ui, SupportLinks.TELEGRAM)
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
                v -> SupportLinks.open(ui, SupportLinks.ORIGINAL_PROJECT)
        ).icon("link").chevron());
        list.addView(ui.createActionRow(
                text("ReVanced", "ReVanced"),
                text("Модульная база патчей для Android-приложений (revanced.app)",
                        "Modular patcher foundation for Android apps (revanced.app)"),
                v -> SupportLinks.open(ui, SupportLinks.REVANCED)
        ).icon("link").chevron());
    }
}
