package com.risound.extension.download.local.likes;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;
import com.risound.extension.settings.Settings;
import com.risound.extension.system.login.AccountStore;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;



/**
 * SoundCloud's limit of likes: the warning before it and the notice after it.
 * <p>
 * SoundCloud limits the likes of an account per day. Past the limit the server takes new likes (and, with a transfer,
 * most of a long list) and does not keep them: the app takes the heart back a moment later, with no word, and the
 * account is barred from liking for about a day. A user cannot tell that from a bug. So:
 * <ul>
 * <li>every like given on SoundCloud (by a tap on a heart, or by a transfer: both go through
 * {@code LikeToggler.toggleTrackLike}) is counted in {@link LikeBudget}; near the limit a notice warns, once in half
 * a day;</li>
 * <li>a short while after a like, the app looks whether the track is still liked; one that is not, and was not
 * un-liked by the user, was refused: a notice says what happened, and that it passes by itself;</li>
 * <li>a refusal (429, 403) pauses the likes of every path for an hour at first, twice as long with each refusal in a
 * row and at most a day: {@link #tryAcquire} is asked before a like is sent, and a success starts the pauses anew.</li>
 * </ul>
 * <p>
 * Cost: nothing runs on its own. A like adds a number to a short list, saved a few seconds later (one write for a
 * burst), and sets one timer; the check, one read of the likes the app already holds, runs once per burst of likes.
 * Nothing is asked of the server, and nothing is looked at while the user does not like.
 */
public final class LikeLimit {
    private static final String LOG_KEY = "like_budget_log";
    private static final String WARNED_KEY = "like_budget_warned_at";
    private static final String NOTICE_KEY = "like_blocked_notice_at";
    private static final String BLOCKED_KEY = "like_blocked_at";
    /** The moment likes may go again (the pause after a refusal), and how many refusals in a row set it. */
    private static final String GATE_UNTIL_KEY = "like_gate_until";
    private static final String GATE_ATTEMPTS_KEY = "like_gate_attempts";
    /** The values of an older version, kept for every account at once in the settings file, see {@link #takeOver}. */
    private static final String[] LEGACY_LONG_KEYS = {WARNED_KEY, NOTICE_KEY, BLOCKED_KEY, GATE_UNTIL_KEY, GATE_ATTEMPTS_KEY};
    /** The state of the like limit of each account apart; it stays on this phone (it does not travel in the settings backup). */
    private static final String PREFERENCES = "risound_like_limit";
    /** The shared values of an older version were taken over: set once, so no other account copies them again. */
    private static final String LEGACY_TAKEN = "legacy_taken";

    /** The likes are looked at this long after the first of a burst, so a transfer is looked at once, not at every like. */
    private static final long CHECK_AFTER_MS = 20_000;
    /** A like is looked at only when it is this old: SoundCloud takes a refused one back a few seconds after it. */
    private static final long MIN_AGE_MS = 12_000;
    private static final long SAVE_AFTER_MS = 4_000;
    /** The notice of a refusal is not repeated within this time. */
    private static final long NOTICE_GAP_MS = 3L * 60 * 60 * 1000;
    /** The first pause after a refusal; it doubles with each refusal in a row, up to {@link #GATE_MAX_MS}. */
    private static final long GATE_FIRST_MS = 60L * 60 * 1000;
    private static final long GATE_MAX_MS = 24L * 60 * 60 * 1000;
    private static final int RECENT_MAX = 200;

    private static final Object LOCK = new Object();
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    /** Likes given and not looked at yet, with their time. */
    private static final Map<String, Long> RECENT = new LinkedHashMap<>();
    /** The account each like of {@link #RECENT} was given by: the check reads the likes of the account signed in. */
    private static final Map<String, String> RECENT_OWNER = new LinkedHashMap<>();
    private static LikeBudget budget;
    /** The account {@link #budget} is of: another account's likes are counted from its own list. */
    private static String budgetOwner;

    private LikeLimit() {
    }

    private static SharedPreferences preferences() {
        Context context = Utils.getContext();
        return context == null ? null : context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    /**
     * Takes over the values of an older version, kept for every account at once in the settings file: copied under the
     * key of the account chosen by {@link AccountStore#migrationTarget()} at its first look, and marked done, so no
     * other account ever copies them again. The old keys stay in the settings file; nothing reads them again.
     */
    private static void takeOver(SharedPreferences preferences, String owner) {
        if (preferences.getBoolean(LEGACY_TAKEN, false)) return;
        String log = Settings.getString(LOG_KEY, "");
        boolean legacy = !log.isEmpty();
        for (String key : LEGACY_LONG_KEYS) if (Settings.getLong(key, 0) != 0) legacy = true;
        if (!legacy) {
            preferences.edit().putBoolean(LEGACY_TAKEN, true).apply();
            return;
        }
        String target = AccountStore.migrationTarget();
        if (!owner.equals(target)) return;
        SharedPreferences.Editor editor = preferences.edit();
        if (!log.isEmpty()) editor.putString(AccountStore.key(owner, LOG_KEY), log);
        for (String key : LEGACY_LONG_KEYS) {
            long value = Settings.getLong(key, 0);
            if (value != 0) editor.putLong(AccountStore.key(owner, key), value);
        }
        editor.putBoolean(LEGACY_TAKEN, true).apply();
    }

    private static long getLong(String key, long fallback) {
        SharedPreferences preferences = preferences();
        String owner = AccountStore.currentKey();
        if (preferences == null || owner == null) return fallback;
        takeOver(preferences, owner);
        return preferences.getLong(AccountStore.key(owner, key), fallback);
    }

    private static void putLong(String key, long value) {
        SharedPreferences preferences = preferences();
        String owner = AccountStore.currentKey();
        if (preferences == null || owner == null) return;
        takeOver(preferences, owner);
        preferences.edit().putLong(AccountStore.key(owner, key), value).apply();
    }

    private static String getString(String key, String fallback) {
        SharedPreferences preferences = preferences();
        String owner = AccountStore.currentKey();
        if (preferences == null || owner == null) return fallback;
        takeOver(preferences, owner);
        return preferences.getString(AccountStore.key(owner, key), fallback);
    }

    /**
     * Injection point, from {@code LikeHearts.toggle}: a like or an un-like of a SoundCloud track is about to be
     * written. Never throws: a failure here must not stop a like.
     */
    public static void onToggle(Object urn, boolean like) {
        try {
            String id = String.valueOf(urn);
            // A heart tapped while the transfer's daily likes use up the limit: a notice says so.
            if (like) DailyLikeQueue.onManualLike(id);
            long now = System.currentTimeMillis();
            // The account of the like, kept with it: the check below reads the likes of the account signed in now, and
            // a like of another account would read as refused after a switch.
            String owner = like ? DailyLikeQueue.ownerName() : null;
            int count = -1;
            synchronized (LOCK) {
                if (!like) {
                    RECENT.remove(id);
                    RECENT_OWNER.remove(id);
                    return;
                }
                load();
                budget.add(now);
                RECENT.put(id, now);
                RECENT_OWNER.put(id, owner == null ? "" : owner);
                if (RECENT.size() > RECENT_MAX) {
                    Iterator<String> oldest = RECENT.keySet().iterator();
                    String gone = oldest.next();
                    oldest.remove();
                    RECENT_OWNER.remove(gone);
                }
                if (budget.shouldWarn(now, getLong(WARNED_KEY, 0))) {
                    count = budget.count(now);
                    putLong(WARNED_KEY, now);
                }
            }
            if (!HANDLER.hasCallbacks(SAVE)) HANDLER.postDelayed(SAVE, SAVE_AFTER_MS);
            if (!HANDLER.hasCallbacks(CHECK)) HANDLER.postDelayed(CHECK, CHECK_AFTER_MS);
            if (count >= 0) {
                int shown = count;
                HANDLER.post(() -> LikeLimitBanner.show(LikeLimitBanner.Kind.NEAR, shown));
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "Like limit: could not count a like", ex);
        }
    }

    /** The server answered a like with a refusal that means the limit (429, 403): no need to wait to look. */
    public static void onRefused() {
        refused();
    }

    /** Whether likes are paused now: the server refused one and the pause it set has not passed. */
    public static boolean blocked() {
        return blockedUntil() > System.currentTimeMillis();
    }

    /** The moment the pause ends, in wall milliseconds; 0 when none was ever set. */
    public static long blockedUntil() {
        synchronized (LOCK) {
            return getLong(GATE_UNTIL_KEY, 0);
        }
    }

    /**
     * Whether a like may be sent now. Every like path asks this before it sends one: while the server refuses likes,
     * another one costs the account and is not kept.
     */
    public static boolean tryAcquire() {
        return !blocked();
    }

    /**
     * The server refused a like (429, 403) or a like was found not kept: likes are paused, an hour at first and twice
     * as long with each refusal in a row, at most a day. Called from the answer to a like and from the check.
     */
    public static void onServerRefusal() {
        try {
            synchronized (LOCK) {
                latch(System.currentTimeMillis());
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "Like limit: could not pause the likes", ex);
        }
    }

    /** The server accepted a like: the pauses of a row of refusals start again from an hour. */
    public static void onAccepted() {
        try {
            synchronized (LOCK) {
                if (getLong(GATE_ATTEMPTS_KEY, 0) != 0) putLong(GATE_ATTEMPTS_KEY, 0);
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "Like limit: could not clear the pause count", ex);
        }
    }

    /** Sets or lengthens the pause for a refusal now. Under {@link #LOCK}. */
    private static long latch(long now) {
        int attempts = (int) Math.min(30, getLong(GATE_ATTEMPTS_KEY, 0)) + 1;
        long wait = GATE_FIRST_MS;
        for (int i = 1; i < attempts && wait < GATE_MAX_MS; i++) wait = Math.min(GATE_MAX_MS, wait * 2);
        putLong(GATE_ATTEMPTS_KEY, attempts);
        long until = Math.max(getLong(GATE_UNTIL_KEY, 0), now + wait);
        putLong(GATE_UNTIL_KEY, until);
        return until;
    }

    private static final Runnable SAVE = () -> {
        synchronized (LOCK) {
            // The account of the budget it was read for, not the one signed in now: a switch between the like and
            // this write must not put one account's count under another's key.
            String owner = budgetOwner;
            SharedPreferences preferences = preferences();
            if (budget == null || owner == null || preferences == null) return;
            preferences.edit().putString(AccountStore.key(owner, LOG_KEY), budget.serialize()).apply();
        }
    };

    private static final Runnable CHECK = () -> Utils.runOnBackgroundThread(LikeLimit::check);

    /** Looks whether the likes given a while ago are still likes. Off the main thread. */
    private static void check() {
        try {
            long now = System.currentTimeMillis();
            // The likes due, with their time and their account: they go back into RECENT when they cannot be looked at yet.
            Map<String, Long> due = new LinkedHashMap<>();
            Map<String, String> dueOwner = new LinkedHashMap<>();
            boolean waiting;
            synchronized (LOCK) {
                for (Iterator<Map.Entry<String, Long>> it = RECENT.entrySet().iterator(); it.hasNext(); ) {
                    Map.Entry<String, Long> entry = it.next();
                    if (now - entry.getValue() >= MIN_AGE_MS) {
                        due.put(entry.getKey(), entry.getValue());
                        dueOwner.put(entry.getKey(), RECENT_OWNER.remove(entry.getKey()));
                        it.remove();
                    }
                }
                waiting = !RECENT.isEmpty();
            }
            if (due.isEmpty()) {
                if (waiting) HANDLER.postDelayed(CHECK, CHECK_AFTER_MS);
                return;
            }
            Set<String> liked = SoundCloudLikes.alreadyLiked(new ArrayList<>(due.keySet()));
            // The likes cannot be read yet (the app is still starting): nothing is known, so nothing is said; the
            // due likes go back to the front of RECENT (a like given again meanwhile keeps its newer time) and are
            // looked at again, not lost.
            if (liked == null) {
                synchronized (LOCK) {
                    Map<String, Long> back = new LinkedHashMap<>(due);
                    back.putAll(RECENT);
                    RECENT.clear();
                    RECENT.putAll(back);
                    Map<String, String> backOwner = new LinkedHashMap<>(dueOwner);
                    backOwner.putAll(RECENT_OWNER);
                    RECENT_OWNER.clear();
                    RECENT_OWNER.putAll(backOwner);
                    waiting = !RECENT.isEmpty();
                }
                if (waiting) HANDLER.postDelayed(CHECK, CHECK_AFTER_MS);
                return;
            }
            if (waiting) HANDLER.postDelayed(CHECK, CHECK_AFTER_MS);
            String account = DailyLikeQueue.ownerName();
            int lost = 0;
            for (String id : due.keySet()) {
                // The account was switched meanwhile: its likes read as not liked, which says nothing about a refusal.
                String owner = dueOwner.get(id);
                boolean otherAccount = owner != null && !owner.isEmpty() && !owner.equals(account);
                if (!otherAccount && !liked.contains(id)) lost++;
            }
            int looked = due.size();
            int notKept = lost;
            Logger.printInfo(() -> "Like limit: " + looked + " likes looked at, " + notKept + " not kept");
            if (lost > 0) refused();
            else confirmed();
        } catch (Throwable ex) {
            Logger.printException(() -> "Like limit: could not look at the likes", ex);
        }
    }

    /** A like was not kept by the server: the pause, and the notice, at most once in a few hours. */
    private static void refused() {
        try {
            long now = System.currentTimeMillis();
            boolean show;
            long until;
            synchronized (LOCK) {
                putLong(BLOCKED_KEY, now);
                until = latch(now);
                show = LikeBudget.due(now, getLong(NOTICE_KEY, 0), NOTICE_GAP_MS);
                if (show) putLong(NOTICE_KEY, now);
            }
            long hours = Math.max(1, (until - now + 3_599_999) / 3_600_000);
            Logger.printInfo(() -> "Like limit: a like was not kept by the server, likes paused for " + hours + " h"
                    + (show ? ", the notice is shown" : ""));
            if (show) HANDLER.post(() -> LikeLimitBanner.show(LikeLimitBanner.Kind.BLOCKED, 0));
        } catch (Throwable ex) {
            Logger.printException(() -> "Like limit: could not tell of a refused like", ex);
        }
    }

    /** A like was kept: the notice of a refusal, if there was one, has passed, and the pauses start over. */
    private static void confirmed() {
        synchronized (LOCK) {
            if (getLong(GATE_ATTEMPTS_KEY, 0) != 0) putLong(GATE_ATTEMPTS_KEY, 0);
            if (getLong(BLOCKED_KEY, 0) != 0) {
                putLong(BLOCKED_KEY, 0);
                putLong(NOTICE_KEY, 0);
            }
        }
    }

    /** Reads the saved likes of the account in use the first time they are needed. Under {@link #LOCK}. */
    private static void load() {
        String owner = AccountStore.currentKey();
        if (budget != null && java.util.Objects.equals(owner, budgetOwner)) return;
        budget = new LikeBudget(getString(LOG_KEY, ""));
        budgetOwner = owner;
    }
}
