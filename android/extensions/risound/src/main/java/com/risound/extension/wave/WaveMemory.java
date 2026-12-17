package com.risound.extension.wave;

import android.content.Context;
import android.content.SharedPreferences;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;
import com.risound.extension.audio.player.PlaybackEvents;
import com.risound.extension.system.login.AccountStore;

/**
 * Keeps what the player learned about the taste ({@link WaveLedger}) in the preferences of this phone and reads each
 * finished listen into it. The player's statistics call {@link #onTrackStarted} and {@link #onListen}; the wave reads
 * {@link #ledger()}.
 * <p>
 * The ledger is kept for each SoundCloud account apart, under the key of {@link AccountStore} (the account's name in the
 * account manager): a switch does not carry one account's taste to another. The data of older versions, kept for every
 * account at once, is taken over by the first account once, see {@link AccountStore}.
 * <p>
 * The hooks run on the player's thread and must not wait for the disk: they only hand the listen to
 * {@link WaveLearner}, and a background thread loads the ledger, fills it and saves it. The ledger is loaded in the
 * background as soon as a track starts ({@link #warmUp}).
 */
public final class WaveMemory {
    private static final String PREFERENCES_NAME = "risound_wave";
    private static final String LEDGER = "ledger";
    private static final WaveLearner LEARNER = new WaveLearner();
    /** Guards reading, changing and saving the ledger (the disk work). Never taken on the player's thread. */
    private static final Object DISK = new Object();
    /** The ledger of one account, kept as one value: a reader never sees the ledger of one with the account of another. */
    private static final class Kept {
        final String owner;
        final WaveLedger ledger;

        Kept(String owner, WaveLedger ledger) {
            this.owner = owner;
            this.ledger = ledger;
        }
    }

    /** Null until it is read from the preferences. */
    private static volatile Kept kept;

    private WaveMemory() {
    }

    private static SharedPreferences preferences(String owner) {
        Context context = Utils.getContext();
        if (context == null || owner == null) return null;
        SharedPreferences preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        AccountStore.takeOver(preferences, owner);
        return preferences;
    }

    /**
     * The ledger read from the preferences, null while there is no context to read them with (then nothing is kept in
     * memory, or an empty ledger would stay and be saved over the real one) or nobody is signed in.
     */
    private static WaveLedger loaded() {
        String owner = AccountStore.currentKey();
        if (owner == null) return null;
        Kept current = kept;
        if (current != null && owner.equals(current.owner)) return current.ledger;
        synchronized (DISK) {
            current = kept;
            if (current != null && owner.equals(current.owner)) return current.ledger;
            SharedPreferences preferences = preferences(owner);
            if (preferences == null) return null;
            WaveLedger ledger = WaveLedger.parse(preferences.getString(AccountStore.key(owner, LEDGER), ""));
            kept = new Kept(owner, ledger);
            return ledger;
        }
    }

    /**
     * What was learned. May read the preferences the first time, so not for the player's thread: the wave builder and
     * the settings call it.
     */
    static WaveLedger ledger() {
        WaveLedger current = loaded();
        return current != null ? current : new WaveLedger();
    }

    /**
     * Reads the ledger on a background thread if it is not read yet, so the settings and the wave find it ready. The
     * account is asked there, not on the player's thread (the account manager is a binder call).
     */
    public static void warmUp() {
        if (kept != null) return;
        Utils.runOnBackgroundThread(WaveMemory::loaded);
    }

    /**
     * A track starts. Its length, if SoundCloud knows it, is kept until the listen ends: only then the wave can tell a
     * short track heard to its end from one switched off. Player thread; never blocks.
     *
     * @param durationMs The length of the track, 0 if not known.
     */
    public static void onTrackStarted(String urn, long durationMs) {
        try {
            LEARNER.noteLength(urn, durationMs);
            warmUp();
        } catch (Throwable ex) {
            Logger.printException(() -> "My Wave: could not note the track", ex);
        }
    }

    /**
     * The player's position report ({@code PlaybackEvents.onProgress}), about twice a second. The length it carries is
     * the exact one of the playing track, better than SoundCloud's data given at the start (a preview, or a track
     * whose data had no length). Player thread; never blocks.
     */
    public static void onProgress(long durationMs) {
        try {
            LEARNER.noteLength(PlaybackEvents.playingUrn(), durationMs);
        } catch (Throwable ex) {
            Logger.printException(() -> "My Wave: could not note the length", ex);
        }
    }

    /**
     * A listen ended: a track switched off in the first seconds is remembered as skipped, one heard to a good length as
     * heard. Only SoundCloud tracks count. Player thread; the ledger is filled in the background.
     */
    public static void onListen(String urn, long playedMs) {
        try {
            if (!LEARNER.listenEnded(urn, playedMs, System.currentTimeMillis())) return;
            Utils.runOnBackgroundThread(WaveMemory::learnWaiting);
        } catch (Throwable ex) {
            Logger.printException(() -> "My Wave: could not note the listen", ex);
        }
    }

    /** Puts the waiting listens into the ledger and saves it. Background thread. */
    private static void learnWaiting() {
        synchronized (DISK) {
            // No context or no account yet: the listens wait for the next time.
            String owner = AccountStore.currentKey();
            if (owner == null) return;
            WaveLedger ledger = loaded();
            Kept current = kept;
            if (ledger == null || current == null || !owner.equals(current.owner)) return;
            if (LEARNER.applyTo(ledger)) save(owner, ledger);
        }
    }

    private static void save(String owner, WaveLedger ledger) {
        SharedPreferences preferences = preferences(owner);
        if (preferences != null) preferences.edit().putString(AccountStore.key(owner, LEDGER), ledger.format()).apply();
    }

    /** Forgets what was learned: the skipped and the heard tracks, of the account in use. */
    public static void forget() {
        synchronized (DISK) {
            LEARNER.dropWaiting();
            String owner = AccountStore.currentKey();
            if (owner == null) return;
            SharedPreferences preferences = preferences(owner);
            if (preferences == null) return;
            kept = new Kept(owner, new WaveLedger());
            preferences.edit().remove(AccountStore.key(owner, LEDGER)).apply();
        }
    }

    /** How many tracks are remembered as skipped, for the settings. */
    public static int skippedCount() {
        return ledger().skipped().size();
    }

    /** How many tracks are remembered as heard. */
    public static int heardCount() {
        return ledger().heardNewestFirst().size();
    }
}
