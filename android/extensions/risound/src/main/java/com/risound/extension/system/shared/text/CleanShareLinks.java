package com.risound.extension.system.shared.text;

import android.app.Application;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

import app.revanced.extension.shared.Logger;
import com.risound.extension.settings.BoolSettings;

/**
 * Monitors clipboard activity in RiSound and strips tracking parameters
 * (e.g. ?si=..., ref=..., utm_*) from copied SoundCloud links.
 */
public final class CleanShareLinks {
    private static volatile boolean initialized;

    private CleanShareLinks() {
    }

    public static void init(Application application) {
        if (initialized || application == null) return;
        initialized = true;
        try {
            ClipboardManager clipboard = (ClipboardManager) application.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.addPrimaryClipChangedListener(() -> {
                    try {
                        if (!BoolSettings.CLEAN_SHARE_LINKS.get()) return;
                        ClipData clip = clipboard.getPrimaryClip();
                        if (clip == null || clip.getItemCount() == 0) return;
                        CharSequence item = clip.getItemAt(0).getText();
                        if (item == null) return;
                        String original = item.toString();
                        if (original.contains("soundcloud.com") && (original.contains("si=") || original.contains("ref=") || original.contains("utm_"))) {
                            String cleaned = CleanLinks.cleanText(original);
                            if (!cleaned.equals(original)) {
                                clipboard.setPrimaryClip(ClipData.newPlainText("RiSound Clean Link", cleaned));
                                Logger.printInfo(() -> "CleanShareLinks: Stripped tracking parameters from clipboard URL");
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                });
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "CleanShareLinks: Failed to initialize clipboard watcher", ex);
        }
    }
}
