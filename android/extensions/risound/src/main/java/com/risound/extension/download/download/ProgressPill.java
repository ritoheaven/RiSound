package com.risound.extension.download.download;

import static com.risound.extension.system.shared.ui.Dimens.dp;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;
import com.risound.extension.media.Media;
import com.risound.extension.media.OfflineProgress;
import com.risound.extension.system.shared.text.Lang;
import com.risound.extension.system.shared.reflect.Screens;
import com.risound.extension.ui.theme.RiSoundTheme;

/**
 * A small round counter at the bottom of the main screen while a playlist is checked or downloaded:
 * "14 of 48", nothing more.
 * <p>
 * The counter stands above the bottom navigation, or above the collapsed player when there is one.
 * When the player appears or goes away, the counter slides to its new place. While the player is
 * open on the whole screen, the counter is hidden.
 */
public final class ProgressPill {
    private static final String TAG = "risound_progress_pill";
    private static final long HIDE_DELAY_MS = 1_500;

    private ProgressPill() {
    }

    /** Tracks checked so far and in all, while a check runs. Zero total means no check, below zero a list still loading. */
    private static int checked, checkTotal;
    /** Tracks of the current downloads: those not started yet, and all of them. */
    private static final Set<String> pending = new HashSet<>();
    private static final Set<String> batch = new HashSet<>();

    private static WeakReference<Activity> activity = new WeakReference<>(null);
    private static int shownDone = -1, shownTotal = -1, shownFailed = -1;

    private static String text(int done, int total) {
        return Lang.russian()
                ? done + " из " + total
                : done + " of " + total;
    }

    /** The count of a batch with failures in it: "59 of 64, 5 failed". */
    private static String text(int done, int total, int failed) {
        if (failed <= 0) return text(done, total);
        return Lang.text(done + " из " + total + ", не удалось: " + failed,
                done + " of " + total + ", " + failed + " failed");
    }

    // region Counting

    /** Called when a playlist check is asked for, before its list of tracks has loaded. */
    static void onCheckLoading() {
        onCheckStarted(-1);
    }

    /** Called when the list of tracks to check has loaded. */
    static void onCheckStarted(int total) {
        Utils.runOnMainThread(() -> {
            checked = 0;
            checkTotal = total;
            refresh();
        });
    }

    static void onChecked(int done) {
        Utils.runOnMainThread(() -> {
            if (checkTotal <= 0) return;
            checked = Math.min(done, checkTotal);
            refresh();
        });
    }

    /** Called when the check ended, with or without a result. */
    static void onCheckFinished() {
        Utils.runOnMainThread(() -> {
            checkTotal = 0;
            refresh();
        });
    }

    /** Called before the downloads of a playlist are started. */
    static void onDownloadsQueued(Iterable<String> trackIds) {
        Utils.runOnMainThread(() -> {
            if (batch.isEmpty()) beginBatch();
            for (String id : trackIds) {
                if (batch.add(id)) pending.add(id);
            }
            refresh();
        });
    }

    /** A new batch starts: nothing is pending, and the failures of the last batch are over. */
    private static void beginBatch() {
        pending.clear();
        DownloadFailures.clearAll();
    }

    /**
     * Called when protected tracks are handed to SoundCloud's own offline library: they are part of the count like the
     * files RiSound downloads, and are done when that library has them. While they only wait for Wi-Fi they are left
     * out of the count ({@link #progressOf}).
     */
    static void onNativeQueued(Iterable<String> trackIds) {
        Utils.runOnMainThread(() -> {
            if (batch.isEmpty()) beginBatch();
            for (String id : trackIds) batch.add(id);
            refresh();
        });
    }

    /** Called when a download of the batch was started, or could not start at all. */
    static void onDownloadStarted(String trackId, boolean started) {
        Utils.runOnMainThread(() -> {
            pending.remove(trackId);
            // A track that did not start is left out of the count.
            if (!started) batch.remove(trackId);
            refresh();
        });
    }

    /** Called when the set of running downloads may have changed. */
    static void onDownloadsChanged() {
        Utils.runOnMainThread(ProgressPill::refresh);
    }

    /**
     * What goes on with a track of the batch: it downloads (or waits for its turn), it only waits for Wi-Fi, or there
     * is nothing more to wait for. A protected track that SoundCloud keeps "requested" on mobile data does nothing until
     * Wi-Fi comes, and the user was told so; counting it kept "0 of 15" at the bottom for good.
     */
    private static OfflineProgress progressOf(String id) {
        if (pending.contains(id) || DownloadProgress.isDownloading(id) || Media.offline().isJustRequested(id)) {
            return OfflineProgress.RUNNING;
        }
        return Media.offline().progressOf(id);
    }

    /** How many tracks of the batch are done, how many failed, and how many only wait for Wi-Fi. */
    private static final class BatchCount {
        int done, failed, waitingForWifi;
    }

    private static BatchCount countBatch() {
        BatchCount count = new BatchCount();
        for (String id : batch) {
            // A track that failed is not done: it is counted as failed until the batch ends.
            if (DownloadFailures.contains(id)) {
                count.failed++;
                continue;
            }
            switch (progressOf(id)) {
                case NONE:
                    count.done++;
                    break;
                case WAITING_FOR_WIFI:
                    count.waitingForWifi++;
                    break;
                default:
                    break;
            }
        }
        return count;
    }

    // endregion

    // region Screen

    public static void onActivityResumed(Activity resumed) {
        if (!Screens.isMainActivity(resumed)) return;
        activity = new WeakReference<>(resumed);
        shownDone = shownTotal = shownFailed = -1;
        refresh();
    }

    /** Whether downloads of a batch are counted now: its end tells the failures. Main thread. */
    static boolean hasBatch() {
        return !batch.isEmpty();
    }

    /** Draws the current numbers, or hides the counter when nothing is counted. */
    private static void refresh() {
        Activity current = activity.get();
        if (current == null || current.isFinishing()) return;

        int done, total, failed = 0;
        if (checkTotal != 0) {
            done = checked;
            total = checkTotal;
        } else if (!batch.isEmpty()) {
            BatchCount count = countBatch();
            done = count.done;
            failed = count.failed;
            // What only waits for Wi-Fi is not counted; it comes back into the count when the download goes on.
            total = batch.size() - count.waitingForWifi;
            if (total <= 0) {
                hide(current);
                return;
            }
        } else {
            hide(current);
            return;
        }
        if (done == shownDone && total == shownTotal && failed == shownFailed) return;
        shownDone = done;
        shownTotal = total;
        shownFailed = failed;

        try {
            TextView view = pill(current);
            if (view == null) return;
            view.setText(total < 0 ? "…" : text(done, total, failed));
            show(view);
            if (checkTotal == 0 && done + failed >= total) {
                // All downloads ended: the final numbers (with the failures) stay for a moment, then the counter goes.
                view.removeCallbacks(FINISH);
                view.postDelayed(FINISH, HIDE_DELAY_MS);
            }
        } catch (Exception ex) {
            Logger.printException(() -> "Progress counter: could not draw", ex);
        }
    }

    private static final Runnable FINISH = () -> {
        if (checkTotal != 0) return;
        List<String> waiting = new ArrayList<>();
        for (String id : batch) {
            // A failed track is not waited for: its download is over, even if the offline library still says otherwise.
            if (DownloadFailures.contains(id)) continue;
            OfflineProgress progress = progressOf(id);
            if (progress == OfflineProgress.RUNNING) return;
            if (progress == OfflineProgress.WAITING_FOR_WIFI) waiting.add(id);
        }
        // The final count was on screen: the failures are told once, then the counter goes.
        DownloadTrackPatch.reportFailures();
        // What only waits for Wi-Fi stays, to be counted again when it goes on; everything else is done.
        batch.retainAll(waiting);
        pending.clear();
        refresh();
    };

    private static TextView pill(Activity current) {
        ViewGroup content = current.findViewById(android.R.id.content);
        if (content == null) return null;
        View existing = content.findViewWithTag(TAG);
        if (existing instanceof TextView) return (TextView) existing;

        TextView view = new TextView(current);
        view.setTag(TAG);
        view.setTextColor(RiSoundTheme.palette(current, "primary"));
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setGravity(Gravity.CENTER);
        int horizontal = dp(current, 16), vertical = dp(current, 8);
        view.setPadding(horizontal, vertical, horizontal, vertical);
        GradientDrawable background = new GradientDrawable();
        // In the colours of the chosen theme: its dialog surface with a thin accent edge.
        background.setColor((RiSoundTheme.palette(current, "dialog") & 0x00ffffff) | 0xf2000000);
        background.setStroke(Math.max(1, dp(current, 1)), (RiSoundTheme.palette(current, "special") & 0x00ffffff) | 0x66000000);
        background.setCornerRadius(dp(current, 100));
        view.setBackground(background);
        view.setElevation(dp(current, 6));
        view.setVisibility(View.GONE);

        // The holder moves with the player bar, the counter inside fades in and out on its own.
        FrameLayout holder = new FrameLayout(current);
        holder.setClipChildren(false);
        holder.setClipToPadding(false);
        int shadow = dp(current, 8);
        holder.setPadding(shadow, shadow, shadow, shadow);
        holder.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(holder, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));

        com.risound.extension.system.shared.ui.AboveBottomBar.attach(current, content, holder, view);
        return view;
    }

    private static void show(TextView view) {
        boolean leaving = view.getTag(TAG.hashCode()) != null;
        if (view.getVisibility() == View.VISIBLE && !leaving) return;
        view.setTag(TAG.hashCode(), null);
        if (view.getVisibility() != View.VISIBLE) {
            view.setAlpha(0f);
            view.setVisibility(View.VISIBLE);
        }
        view.animate().alpha(1f).setDuration(200).withEndAction(null).start();
    }

    private static void hide(Activity current) {
        shownDone = shownTotal = shownFailed = -1;
        ViewGroup content = current.findViewById(android.R.id.content);
        if (content == null) return;
        View view = content.findViewWithTag(TAG);
        if (view == null || view.getVisibility() != View.VISIBLE) return;
        // Marks the counter as going away, so a new count shows it again.
        view.setTag(TAG.hashCode(), Boolean.TRUE);
        view.animate().alpha(0f).setDuration(200).withEndAction(() -> {
            if (view.getTag(TAG.hashCode()) != null) view.setVisibility(View.GONE);
        }).start();
    }

    // endregion
}
