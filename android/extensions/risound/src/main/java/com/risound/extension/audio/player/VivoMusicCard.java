package com.risound.extension.audio.player;

import static com.risound.extension.system.shared.text.Lang.text;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;

import org.json.JSONArray;

import app.revanced.extension.shared.Logger;

/**
 * The music player in the control centre and on the lock screen of vivo phones with OriginOS ("Origin Player",
 * com.vivo.musicwidgetmix) shows only the apps of its own list of package names. SoundCloud and RiSound are not on
 * it, so the player says "Not playing" while RiSound plays.
 * <p>
 * The list is the secure setting "music_app_white_list" (the player's built-in list when the setting is absent), see
 * {@link VivoPlayerList}. An app may write secure settings only with WRITE_SECURE_SETTINGS, which only adb can grant.
 * So the command ({@link #adbCommand}) grants the permission, wakes {@link VivoMusicCardReceiver}, which adds RiSound
 * to the list, and restarts the player so it reads the list again. After that {@link #onActivityResumed} quietly
 * puts RiSound back on the list once per launch when it may write it, because a vivo update or cloud config can
 * replace the list.
 */
public final class VivoMusicCard {
    private static final String PLAYER_PACKAGE = "com.vivo.musicwidgetmix";
    static final String PERMISSION = "android.permission.WRITE_SECURE_SETTINGS";

    private static final String DESCRIBE_MISSING_RU = "Плеер в шторке не видит RiSound. Нажмите, чтобы узнать, как его добавить.";
    private static final String DESCRIBE_MISSING_EN = "The control centre player does not see RiSound. Tap to see how to add it.";

    public enum State {
        /** Not a phone with Origin Player. */
        NOT_VIVO(DESCRIBE_MISSING_RU, DESCRIBE_MISSING_EN),
        /** RiSound is on the player's list. */
        LISTED("RiSound в списке плеера. Если плеер его всё равно не показывает — перезагрузите телефон.",
                "RiSound is on the player's list. If the player still does not show it, restart the phone."),
        /** RiSound is not on the list. */
        NOT_LISTED(DESCRIBE_MISSING_RU, DESCRIBE_MISSING_EN),
        /** Android did not let RiSound read the list. */
        UNREADABLE("Не удалось прочитать список плеера. Нажмите, чтобы посмотреть, как добавить RiSound.",
                "Could not read the player's list. Tap to see how to add RiSound.");

        private final String russian;
        private final String english;

        State(String russian, String english) {
            this.russian = russian;
            this.english = english;
        }

        /** A short line for the settings: whether the player sees RiSound. */
        String describe() {
            return text(russian, english);
        }
    }

    private VivoMusicCard() {
    }

    /** True on a phone with Origin Player, or where its list exists. */
    public static boolean isSupported(Context context) {
        try {
            context.getPackageManager().getPackageInfo(PLAYER_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException ex) {
            try {
                return VivoPlayerList.stored(context) != null;
            } catch (RuntimeException readEx) {
                return false;
            }
        }
    }

    public static boolean canWrite(Context context) {
        return context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED;
    }

    public static State state(Context context) {
        if (!isSupported(context)) return State.NOT_VIVO;
        try {
            // Without the setting the player uses its built-in list, which has the package of the Chinese build.
            JSONArray entries = VivoPlayerList.parse(VivoPlayerList.stored(context));
            return VivoPlayerList.contains(entries, context.getPackageName()) ? State.LISTED : State.NOT_LISTED;
        } catch (Exception ex) {
            Logger.printException(() -> "Could not read the vivo music player list", ex);
            return State.UNREADABLE;
        }
    }

    /**
     * Adds RiSound to the player's list, keeping every app already on it. Needs WRITE_SECURE_SETTINGS.
     *
     * @return What the list holds now.
     */
    public static State addToList(Context context) {
        if (!isSupported(context)) return State.NOT_VIVO;
        try {
            String current = VivoPlayerList.stored(context);
            JSONArray list = VivoPlayerList.parse(current);
            if (VivoPlayerList.contains(list, context.getPackageName())) return State.LISTED;

            // Not a "cooperate" app: the player controls it through its media session, like any other.
            list.put(VivoPlayerList.entry(context.getPackageName(), "RiSound", false, true));
            VivoPlayerList.store(context, list);
            Logger.printInfo(() -> "Added RiSound to the vivo music player list"
                    + (current == null ? " (with the built-in list)" : ""));
            return state(context);
        } catch (Exception ex) {
            Logger.printException(() -> "Could not add RiSound to the vivo music player list", ex);
            return State.UNREADABLE;
        }
    }

    /** The command for a computer with adb: grants the permission, adds RiSound, restarts the player. */
    public static String adbCommand(Context context) {
        return "adb shell \"" + shellCommand(context) + "\"";
    }

    /** The same command for a terminal on the phone itself, such as aShell with Shizuku. */
    public static String shellCommand(Context context) {
        String packageName = context.getPackageName();
        return "pm grant " + packageName + " " + PERMISSION
                + " && am broadcast -n " + packageName + "/" + VivoMusicCardReceiver.class.getName()
                + " && am force-stop " + PLAYER_PACKAGE;
    }

    /** Whether this launch already checked the list. */
    private static volatile boolean checked;

    /**
     * Called when an activity comes to the screen. Once per launch: when RiSound may write the list and is not on
     * it (a vivo update or cloud config replaced it), puts itself back on the list in the background. Without the
     * permission it does nothing and shows nothing; adding by hand is the {@link #adbCommand}.
     */
    public static void onActivityResumed(Activity activity) {
        if (checked) return;
        checked = true;
        try {
            if (isSupported(activity) && canWrite(activity) && state(activity) == State.NOT_LISTED) {
                new Thread(() -> addToList(activity), "risound-vivo-card").start();
            }
        } catch (Throwable ignored) {
        }
    }

    /** A short line for the settings: whether the player sees RiSound. */
    public static String describe(State state) {
        return state.describe();
    }
}
