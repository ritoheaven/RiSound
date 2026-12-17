package com.risound.extension.ui.settings.rows;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;
import com.risound.extension.ui.settings.framework.ActionRow;
import com.risound.extension.ui.settings.framework.SettingsUi;

/**
 * The author's links and the rows that the About and Support screens both show, kept in one place so the two screens
 * do not drift apart.
 */
public final class SupportLinks {
    public static final String TELEGRAM = "https://t.me/ritoheaven";
    public static final String ORIGINAL_PROJECT = "https://github.com/Allvoid/arsound";
    public static final String REVANCED = "https://revanced.app";

    private SupportLinks() {
    }

    /** Opens a link, or says that no app took it. */
    public static void open(SettingsUi ui, String url) {
        try {
            ui.activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ex) {
            Toast.makeText(ui.activity, text("Не удалось открыть ссылку", "Could not open link"), Toast.LENGTH_SHORT).show();
        }
    }

    /** The row of Heaven Rito, the author and artist. */
    public static ActionRow developerRow(SettingsUi ui) {
        ActionRow row = ui.createActionRow(
                text("Heaven Rito", "Heaven Rito"),
                text("Developer / Artist • Создатель RiSound Expressive Edition",
                        "Developer / Artist • Creator of RiSound Expressive Edition"),
                v -> open(ui, TELEGRAM));
        row.icon("music").chevron();
        return row;
    }

    /** The row of the Telegram channel; each screen words what is posted there in its own way. */
    public static ActionRow channelRow(SettingsUi ui, String description) {
        ActionRow row = ui.createActionRow(
                text("Telegram-канал", "Telegram Channel"),
                description,
                v -> open(ui, TELEGRAM));
        row.icon("link").chevron();
        return row;
    }

    /** The row that writes to the author. */
    public static ActionRow contactRow(SettingsUi ui) {
        ActionRow row = ui.createActionRow(
                text("Связаться с автором / Предложить идею", "Contact Author / Suggest Feature"),
                text("Написать в Telegram @ritoheaven (вопросы, багрепорты, пожелания)",
                        "Write in Telegram @ritoheaven (questions, bug reports, requests)"),
                v -> open(ui, TELEGRAM));
        row.icon("chat").chevron();
        return row;
    }

    /** The row that copies the channel link. */
    public static ActionRow copyChannelRow(SettingsUi ui) {
        ActionRow row = ui.createActionRow(
                text("Скопировать ссылку на канал", "Copy Channel Link"),
                text("t.me/ritoheaven", "t.me/ritoheaven"),
                v -> {
                    ClipboardManager cm = (ClipboardManager) ui.activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("Telegram", TELEGRAM));
                        Toast.makeText(ui.activity, text("Ссылка скопирована в буфер обмена", "Link copied to clipboard"),
                                Toast.LENGTH_SHORT).show();
                    }
                });
        row.icon("link");
        return row;
    }
}
