package com.risound.extension.ui.branding;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import java.util.ArrayList;
import java.util.List;

import app.revanced.extension.shared.Logger;

/**
 * Which launcher entry is enabled. Every icon variant is its own entry (an activity alias of SoundCloud's start
 * screen), and only one of them is enabled. SoundCloud's own icon switch disables the start screen itself, which also
 * breaks the app restart and links that open it, so the start screen keeps no launcher entry and is never disabled.
 * <p>
 * The system is the source of truth for what is enabled; the preferences only remember what the user meant, so a
 * change interrupted halfway (the process killed, an alias missing) is reconciled against the full alias set on the
 * next start or retry instead of leaving two entries or none.
 */
final class LauncherAlias {
    /** Must match the alias names the branding patch adds to the manifest. */
    static final String ALIAS_PREFIX = "com.soundcloud.android.launcher.RiSoundIcon_";

    private LauncherAlias() {
    }

    private static ComponentName component(Context context, String id) {
        return new ComponentName(context.getPackageName(), ALIAS_PREFIX + id);
    }

    /** The variant chosen last, remembered so the picker does not ask the system about all 34 manifest aliases. */
    private static final String PREFERENCES_NAME = "risound_app_icon";
    private static final String CHOSEN = "chosen";
    /**
     * The variant a change is switching to: written before the first component is touched and cleared only once it is
     * the single enabled entry, so an interrupted change is finished on the next start instead of being forgotten.
     */
    private static final String PENDING = "pending";

    /** Whether the alias set was already reconciled in this process; later changes are reconciled on their own. */
    private static volatile boolean reconciled;

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    /** Whether the launcher entry of the variant is on: switched on, or the default one never switched. */
    private static boolean isOn(PackageManager manager, Context context, String id) {
        int state = manager.getComponentEnabledSetting(component(context, id));
        return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                || (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && id.equals(IconCatalog.defaultId()));
    }

    /**
     * The RiSound aliases the branding patch declares, in its order. {@link AppIconList} holds only the curated
     * picker rows, so the full manifest set is kept here; it must match {@code APP_ICONS} in the patches
     * ({@code misc/branding/AppIcons.kt}).
     */
    private static final String[] MANIFEST_RISOUND_IDS = {
            "classic", "monogram_rs", "monogram_ri", "waves_neon", "equalizer", "vinyl", "resonance",
            "aurora_emerald", "amber_fire", "cobalt_matrix", "crimson_bass", "violet_pulse", "monochrome_dark",
            "monochrome_light", "vaporwave", "gold_lux", "glass_frost", "underground", "monet_dynamic",
            "cyber_glitch",
    };

    /**
     * Every alias the branding patch puts in the manifest, in patch order: all twenty RiSound
     * variants and all fourteen SoundCloud ones. {@link IconCatalog#rows()} is curated for the picker and leaves some
     * out, so it is not the set to reconcile against.
     */
    static List<String> manifestIds() {
        List<String> ids = new ArrayList<>();
        for (String id : MANIFEST_RISOUND_IDS) ids.add(id);
        for (String[] row : SoundCloudIconList.ICONS) ids.add(row[0]);
        return ids;
    }

    /**
     * The variants whose launcher entry is on right now, in the order of {@link #manifestIds()}. A missing alias is
     * off; a failed read is not, and is left to the caller.
     */
    private static List<String> enabledIds(Context context, PackageManager manager, List<String> known) {
        List<String> enabled = new ArrayList<>();
        for (String id : known) {
            try {
                if (isOn(manager, context, id)) enabled.add(id);
            } catch (IllegalArgumentException missing) {
                // No such alias in the manifest: there is no launcher entry to be on.
            }
        }
        return enabled;
    }

    /**
     * What to switch so that exactly one launcher entry is on: the target is always switched on (even if it already
     * is), then every other entry that is on is switched off. Pure, so the states an interrupted change can leave
     * behind are tested without a device.
     */
    static final class Plan {
        final String enable;
        final List<String> disable;

        Plan(String enable, List<String> disable) {
            this.enable = enable;
            this.disable = disable;
        }
    }

    /**
     * The switches of a reconciliation.
     *
     * @param desired  The variant asked for, or null when only the current state is known.
     * @param enabled  The variants whose launcher entry is on.
     * @param known    Every variant the manifest may hold.
     * @param fallback The variant to show when nothing better is known: the default one.
     */
    static Plan plan(String desired, List<String> enabled, List<String> known, String fallback) {
        String target;
        if (known.contains(desired)) {
            target = desired;
        } else if (enabled.size() == 1 && known.contains(enabled.get(0))) {
            // No intent, one entry on: a valid choice, kept rather than reset to the default.
            target = enabled.get(0);
        } else if (known.contains(fallback)) {
            target = fallback;
        } else {
            target = known.isEmpty() ? fallback : known.get(0);
        }
        List<String> disable = new ArrayList<>();
        for (String id : known) {
            if (!id.equals(target) && enabled.contains(id)) disable.add(id);
        }
        return new Plan(target, disable);
    }

    /**
     * The entry to settle on when the one asked for turns out not to be in the manifest: the one shown so far while
     * it is still on, else the default while it is on, else any entry that is on, else the default.
     */
    static String unavailableFallback(String shown, List<String> enabled, String fallback) {
        if (shown != null && enabled.contains(shown)) return shown;
        if (enabled.contains(fallback)) return fallback;
        if (!enabled.isEmpty()) return enabled.get(0);
        return fallback;
    }

    /**
     * Whether a failed switch means the alias is not in the manifest: then there is no launcher entry that could be
     * left enabled. Any other failure is operational, and the remembered intent is kept for a retry.
     */
    static boolean missingAlias(Exception error) {
        return error instanceof IllegalArgumentException;
    }

    /**
     * Carries out a plan: the target first, so the launcher never loses its only entry.
     *
     * @return Whether every switch succeeded. A missing alias does not count against it: nothing can be left on.
     */
    private static boolean execute(Context context, PackageManager manager, Plan plan) {
        manager.setComponentEnabledSetting(component(context, plan.enable),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        boolean done = true;
        for (String id : plan.disable) {
            try {
                manager.setComponentEnabledSetting(component(context, id),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
            } catch (Exception ex) {
                if (missingAlias(ex)) {
                    // No such alias in the manifest: there is no launcher entry to leave enabled.
                    Logger.printInfo(() -> "Launcher entry " + id + " is not in the manifest");
                } else {
                    Logger.printException(() -> "Could not disable the launcher entry " + id, ex);
                    done = false;
                }
            }
        }
        return done;
    }

    /** What one reconciliation left: the entry to show, and whether the alias set may now be trusted. */
    static final class Repair {
        final String id;
        final boolean complete;

        Repair(String id, boolean complete) {
            this.id = id;
            this.complete = complete;
        }
    }

    /**
     * Whether {@link #current} must reconcile before answering: this process has not checked the whole alias set
     * yet, or a change is still unfinished and has to be retried.
     */
    static boolean needsReconcile(boolean reconciled, String pending) {
        return !reconciled || pending != null;
    }

    /** The variant whose launcher entry is enabled; the default one if the user never changed it. */
    static String current(Context context) {
        PackageManager manager = context.getPackageManager();
        if (needsReconcile(reconciled, preferences(context).getString(PENDING, null))) {
            synchronized (LauncherAlias.class) {
                if (needsReconcile(reconciled, preferences(context).getString(PENDING, null))) {
                    Repair repair = reconcile(context, manager);
                    reconciled = repair.complete;
                    return repair.id;
                }
            }
        }
        String chosen = preferences(context).getString(CHOSEN, null);
        try {
            // The remembered one, checked with one question to the system.
            if (chosen != null && isOn(manager, context, chosen)) return chosen;
            // Never changed: the default entry is on as the manifest made it.
            if (chosen == null && isOn(manager, context, IconCatalog.defaultId())
                    && manager.getComponentEnabledSetting(component(context, IconCatalog.defaultId()))
                    == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) {
                return IconCatalog.defaultId();
            }
        } catch (Exception ignored) {
            // An alias missing from the manifest: the whole list is asked.
        }
        synchronized (LauncherAlias.class) {
            return scan(context, manager);
        }
    }

    /**
     * Makes the system match the remembered intent: finishes an interrupted change, drops strays, and switches the
     * default on when nothing is left enabled. Runs at the first {@link #current} of a process, and again after that
     * for as long as an unfinished intent is remembered.
     */
    private static Repair reconcile(Context context, PackageManager manager) {
        SharedPreferences preferences = preferences(context);
        String pending = preferences.getString(PENDING, null);
        String chosen = preferences.getString(CHOSEN, null);
        List<String> known = manifestIds();
        List<String> enabled;
        try {
            enabled = enabledIds(context, manager, known);
        } catch (Exception ex) {
            // The system could not say what is on: nothing is switched, cleared or recorded on a guess.
            Logger.printException(() -> "Could not read the app icon entries", ex);
            return new Repair(chosen != null ? chosen : IconCatalog.defaultId(), false);
        }
        String desired = pending != null && known.contains(pending) ? pending
                : chosen != null && known.contains(chosen) ? chosen : null;
        Plan plan = plan(desired, enabled, known, IconCatalog.defaultId());
        try {
            if (execute(context, manager, plan)) {
                return record(preferences, plan.enable);
            }
            return new Repair(plan.enable, false);
        } catch (Exception ex) {
            if (!missingAlias(ex)) {
                Logger.printException(() -> "Could not repair the app icon", ex);
                return new Repair(unavailableFallback(chosen, enabled, IconCatalog.defaultId()), false);
            }
            // The target alias is not in the manifest: it can never be shown. Drop the stale intent instead of
            // retrying it forever, and settle on an entry that exists; nothing on is switched off first.
            SharedPreferences.Editor stale = preferences.edit().remove(PENDING);
            if (plan.enable.equals(chosen)) stale.remove(CHOSEN);
            stale.apply();
            String keep = enabled.isEmpty() ? IconCatalog.defaultId()
                    : unavailableFallback(chosen, enabled, IconCatalog.defaultId());
            Plan settle = plan(keep, enabled, known, IconCatalog.defaultId());
            try {
                if (execute(context, manager, settle)) {
                    return record(preferences, settle.enable);
                }
                return new Repair(settle.enable, false);
            } catch (Exception again) {
                Logger.printException(() -> "Could not repair the app icon", again);
                return new Repair(unavailableFallback(chosen, enabled, IconCatalog.defaultId()), false);
            }
        }
    }

    /** Records the one entry that is on, and the mark that follows it. */
    private static Repair record(SharedPreferences preferences, String id) {
        preferences.edit().putString(CHOSEN, id).remove(PENDING).apply();
        BrandMark.onIconChanged(id);
        return new Repair(id, true);
    }

    /** Asks the system about every entry and repairs what it finds: for an install whose icon changed unremembered. */
    private static String scan(Context context, PackageManager manager) {
        List<String> known = manifestIds();
        String chosen = preferences(context).getString(CHOSEN, null);
        List<String> enabled;
        try {
            enabled = enabledIds(context, manager, known);
        } catch (Exception ex) {
            Logger.printException(() -> "Could not read the app icon entries", ex);
            return chosen != null ? chosen : IconCatalog.defaultId();
        }
        Plan plan = plan(null, enabled, known, IconCatalog.defaultId());
        try {
            if (execute(context, manager, plan)) {
                preferences(context).edit().putString(CHOSEN, plan.enable).apply();
                BrandMark.onIconChanged(plan.enable);
                return plan.enable;
            }
        } catch (Exception ex) {
            Logger.printException(() -> "Could not repair the app icon", ex);
        }
        // Nothing was recorded: answer with what the system actually shows.
        return unavailableFallback(chosen, enabled, IconCatalog.defaultId());
    }

    /**
     * Shows another icon. The new entry is enabled before the old one is disabled, so the app always has one.
     * The launcher redraws within a few seconds; some launchers drop the shortcut from the home screen.
     */
    static boolean apply(Context context, String id) {
        // Serialized with current(): a reconciliation must not read the aliases halfway through a change.
        synchronized (LauncherAlias.class) {
            try {
                List<String> known = manifestIds();
                if (!known.contains(id)) return false;
                SharedPreferences preferences = preferences(context);
                // The intent reaches the disk before the first component is touched: if the process dies halfway,
                // the next start finishes the change instead of being left with two entries (or none).
                if (!preferences.edit().putString(PENDING, id).commit()) {
                    Logger.printInfo(() -> "Could not remember the app icon change");
                    return false;
                }
                PackageManager manager = context.getPackageManager();
                Plan plan = plan(id, enabledIds(context, manager, known), known, IconCatalog.defaultId());
                if (!execute(context, manager, plan)) {
                    // A stray could not be switched off: the intent stays, and the next start finishes the change.
                    return false;
                }
                preferences.edit().putString(CHOSEN, id).remove(PENDING).apply();
                BrandMark.onIconChanged(id);
                Logger.printInfo(() -> "App icon changed to " + id);
                return true;
            } catch (Exception ex) {
                Logger.printException(() -> "Could not change the app icon", ex);
                return false;
            }
        }
    }
}
