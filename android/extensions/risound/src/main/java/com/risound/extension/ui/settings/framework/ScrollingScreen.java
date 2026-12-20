package com.risound.extension.ui.settings.framework;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.ResourceType;
import app.revanced.extension.shared.Utils;
import com.risound.extension.system.shared.ui.DesignTokens;
import com.risound.extension.system.shared.ui.RiSoundDialog;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.settings.Settings;
import com.risound.extension.ui.settings.storage.DataReset;
import com.risound.extension.ui.settings.transfer.TransferScreen;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntFunction;

/** A screen that is a list under a toolbar, in a scroll view. */
public abstract class ScrollingScreen extends SettingsScreen {
    private static final java.util.Map<String, Integer> SAVED_SCROLL_POSITIONS = new java.util.HashMap<>();
    /** One gate for both reset entrypoints: the toolbar button here and the row on the Updates screen. */
    private static final AtomicBoolean DATA_RESET_RUNNING = new AtomicBoolean();
    private ScrollView screenScroll;

    public ScrollingScreen(SettingsUi ui) {
        super(ui);
    }

    /** A screen with the toolbar and a scrolling list. Returns the root; the list is the last child of the scroll view. */
    protected LinearLayout createScreen(LinearLayout[] listOut) {
        LinearLayout root = ui.createRoot();
        root.addView(ui.createToolbar());

        ScrollView scrollView = new ScrollView(activity);
        scrollView.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        screenScroll = scrollView;
        // The page puts the rows that screens add into cards.
        LinearLayout list = new SettingsPage(ui);
        scrollView.addView(list);
        root.addView(scrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        listOut[0] = list;

        // Restore scroll position without jumping to top on toggle
        android.os.Bundle state = activity.restoredState();
        int savedY = state != null ? state.getInt("risound_scroll_y", 0) : 0;
        if (savedY <= 0 && this instanceof SectionScreen) {
            Integer memo = SAVED_SCROLL_POSITIONS.get(((SectionScreen) this).id());
            if (memo != null) savedY = memo;
        }
        if (savedY > 0) {
            final int targetY = savedY;
            scrollView.post(() -> {
                scrollView.scrollTo(0, targetY);
            });
        }

        return root;
    }

    /** Claims the shared reset gate; false when a reset from either entrypoint is already running. */
    protected static boolean beginDataReset() {
        return DATA_RESET_RUNNING.compareAndSet(false, true);
    }

    /** Releases the shared reset gate. */
    protected static void endDataReset() {
        DATA_RESET_RUNNING.set(false);
    }

    /**
     * Runs one SoundCloud data reset behind the shared gate. {@code row} is disabled while it runs and enabled
     * again on every outcome; the app restarts only when the whole reset succeeded.
     */
    protected final void runDataReset(View row, String running, String failed, IntFunction<String> partial) {
        if (!beginDataReset()) {
            // Another entrypoint is already resetting: say it is running instead of ignoring the tap.
            Toast.makeText(activity, running, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Context context = activity.getApplicationContext();
            if (row != null) row.setEnabled(false);
            Toast.makeText(activity, running, Toast.LENGTH_LONG).show();
            Utils.runOnBackgroundThread(() -> {
                DataReset.Result result = null;
                Throwable failure = null;
                try {
                    // Waits for the settings to be on the disk, so not on the main thread.
                    Settings.flush();
                    result = DataReset.resetKeepingLogin(context);
                } catch (Throwable ex) {
                    failure = ex;
                }
                DataReset.Result finalResult = result;
                Throwable finalFailure = failure;
                try {
                    Utils.runOnMainThread(() ->
                            finishDataReset(row, context, finalResult, finalFailure, failed, partial));
                } catch (Throwable ex) {
                    // The result can no longer reach the main thread: release the gate here instead of leaving it stuck.
                    endDataReset();
                    if (row != null) row.post(() -> row.setEnabled(true));
                    logFailure("Could not show the data reset result", ex);
                }
            });
        } catch (Throwable ex) {
            // The background work never started: release now instead of leaving the gate and the row stuck.
            endDataReset();
            if (row != null) row.setEnabled(true);
            logFailure("Could not start the data reset", ex);
            Toast.makeText(activity, failed, Toast.LENGTH_LONG).show();
        }
    }

    /** The partial message for a count of entries (files or folders), with the matching Russian plural. */
    protected static String partialResetMessage(int entries) {
        int lastTwo = entries % 100;
        int last = entries % 10;
        String entryWord;
        if (lastTwo >= 11 && lastTwo <= 14) entryWord = "элементов";
        else if (last == 1) entryWord = "элемент";
        else if (last >= 2 && last <= 4) entryWord = "элемента";
        else entryWord = "элементов";
        return com.risound.extension.system.shared.text.Lang.text(
                "Кэш очищен не полностью: не удалось удалить " + entries + " " + entryWord
                        + ". Попробуйте ещё раз.",
                "Cache was only partly cleared: " + entries + (entries == 1 ? " entry" : " entries")
                        + " could not be deleted. Try again.");
    }

    /** Logs an exception with its stack trace, or an Error without pretending it is an Exception. */
    private static void logFailure(String message, Throwable failure) {
        if (failure instanceof Exception) {
            Logger.printInfo(() -> message, (Exception) failure);
        } else {
            Logger.printException(() -> message, failure);
        }
    }

    /** Shows the outcome, restarts only after a complete reset, and always releases the gate and the row. */
    private void finishDataReset(View row, Context context, DataReset.Result result, Throwable failure,
            String failed, IntFunction<String> partial) {
        try {
            if (failure != null) {
                logFailure("Could not reset the data", failure);
            }
            if (result == null || !result.listed()) {
                Toast.makeText(activity, failed, Toast.LENGTH_LONG).show();
                return;
            }
            if (result.failures() > 0) {
                // Partly removed: say so instead of claiming success and restarting into half-cleared data.
                Toast.makeText(activity, partial.apply(result.failures()), Toast.LENGTH_LONG).show();
                return;
            }
            try {
                Utils.restartApp(context);
            } catch (Throwable ex) {
                // The reset itself succeeded: do not claim it failed, and do not delete anything again.
                logFailure("Could not restart the app after the data reset", ex);
                Toast.makeText(activity, com.risound.extension.system.shared.text.Lang.text(
                        "Данные очищены, но приложение не удалось перезапустить. Перезапустите его вручную.",
                        "Data was cleared, but the app could not restart. Restart it manually."),
                        Toast.LENGTH_LONG).show();
            }
        } finally {
            if (row != null) row.setEnabled(true);
            endDataReset();
        }
    }

    @Override
    public void onSaveInstanceState(android.os.Bundle outState) {
        super.onSaveInstanceState(outState);
        if (screenScroll != null) {
            int y = screenScroll.getScrollY();
            outState.putInt("risound_scroll_y", y);
            if (this instanceof SectionScreen) {
                SAVED_SCROLL_POSITIONS.put(((SectionScreen) this).id(), y);
            }
        }
    }

    public void saveCurrentScroll() {
        if (screenScroll != null && this instanceof SectionScreen) {
            SAVED_SCROLL_POSITIONS.put(((SectionScreen) this).id(), screenScroll.getScrollY());
        }
    }

    protected View createTitle(String title, boolean withLogo) {
        LinearLayout titleRow = new LinearLayout(activity);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setPadding(ui.dimen("spacing_m"), ui.dimen("spacing_s"), ui.dimen("spacing_m"), ui.dimen("spacing_l"));
        if (withLogo) {
            int accent = RiSoundTheme.palette(activity, "special");
            if (accent == 0) accent = 0xFF4C7BFE;
            ImageView logo = new ImageView(activity);
            logo.setImageDrawable(new LogoMark(accent));
            logo.setBackground(null);
            logo.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(ui.dp(36), ui.dp(36));
            logoParams.rightMargin = ui.dp(10);
            titleRow.addView(logo, logoParams);
        }
        TextView titleView = ui.createText("H1.Primary", title);
        // Without the font's extra top and bottom room, the word sits in the middle of the logo, not low beside it.
        titleView.setIncludeFontPadding(false);
        titleView.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(titleView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        if (withLogo) {
            int accent = RiSoundTheme.palette(activity, "special");
            if (accent == 0) accent = 0xFF4C7BFE;

            // Clickable version pill opening update history
            TextView versionChip = new TextView(activity);
            versionChip.setText("v" + com.risound.extension.system.update.UpdateChecker.VERSION);
            DesignTokens.caption(versionChip, ui.secondary());
            versionChip.setGravity(Gravity.CENTER_VERTICAL);
            versionChip.setPadding(ui.dp(9), ui.dp(3), ui.dp(9), ui.dp(3));
            GradientDrawable chipBg = new GradientDrawable();
            chipBg.setCornerRadius(ui.pillRadius());
            chipBg.setColor(com.risound.extension.system.shared.ui.Colors.withAlpha(accent, 0x1F));
            chipBg.setStroke(Math.max(1, ui.dp(1)), com.risound.extension.system.shared.ui.Colors.withAlpha(accent, 0x44));
            android.graphics.drawable.RippleDrawable chipRipple = new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(com.risound.extension.system.shared.ui.Colors.withAlpha(accent, 0x1F)),
                    chipBg, null);
            versionChip.setBackground(chipRipple);
            versionChip.setClickable(true);
            versionChip.setFocusable(true);
            versionChip.setOnClickListener(v -> WhatsNewDialog.show(activity));
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            chipParams.leftMargin = ui.dp(10);
            titleRow.addView(versionChip, chipParams);

            // Expanding spacer
            View spacer = new View(activity);
            LinearLayout.LayoutParams spacerParams = new LinearLayout.LayoutParams(0, 1, 1f);
            titleRow.addView(spacer, spacerParams);

            // Right side quick action buttons: Backup and Reset
            // 1. Backup button
            ImageView backupBtn = new ImageView(activity);
            android.graphics.drawable.Drawable backupIcon = SettingsIcons.icon(activity, "storage");
            if (backupIcon != null) backupBtn.setImageDrawable(backupIcon);
            backupBtn.setColorFilter(accent);
            int p = ui.dp(8);
            backupBtn.setPadding(p, p, p, p);
            backupBtn.setBackground(ui.ripple(ui.dp(20)));
            backupBtn.setContentDescription(com.risound.extension.system.shared.text.Lang.text(
                    "Резервная копия настроек", "Back up settings"));
            backupBtn.setOnClickListener(v -> activity.startActivity(ui.screenIntent(TransferScreen.ID)));
            LinearLayout.LayoutParams backupParams = new LinearLayout.LayoutParams(ui.dp(40), ui.dp(40));
            backupParams.rightMargin = ui.dp(6);
            titleRow.addView(backupBtn, backupParams);

            // 2. Reset button
            ImageView resetBtn = new ImageView(activity);
            android.graphics.drawable.Drawable resetIcon = SettingsIcons.icon(activity, "retry");
            if (resetIcon != null) resetBtn.setImageDrawable(resetIcon);
            resetBtn.setColorFilter(ui.secondary());
            resetBtn.setPadding(p, p, p, p);
            resetBtn.setBackground(ui.ripple(ui.dp(20)));
            resetBtn.setContentDescription(com.risound.extension.system.shared.text.Lang.text(
                    "Сброс кэша приложения", "Reset app cache"));
            resetBtn.setOnClickListener(v -> {
                new RiSoundDialog(activity)
                        .setTitle(com.risound.extension.system.shared.text.Lang.text("Сброс кэша приложения", "Reset app cache"))
                        .setMessage(com.risound.extension.system.shared.text.Lang.text(
                                "Очистить временный кэш SoundCloud и обновить списки треков? Ваши настройки, импортированные треки и логин сохранятся.",
                                "Clear temporary SoundCloud cache and refresh track lists? Settings, imported tracks, and login will be kept."))
                        .setPositiveButton(com.risound.extension.system.shared.text.Lang.text("Сбросить", "Reset"), (d, w) ->
                                runDataReset(resetBtn,
                                        com.risound.extension.system.shared.text.Lang.text("Очищаю кэш…", "Clearing cache…"),
                                        com.risound.extension.system.shared.text.Lang.text(
                                                "Не удалось очистить кэш. Попробуйте ещё раз.",
                                                "Could not clear the cache. Try again."),
                                        ScrollingScreen::partialResetMessage))
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            });
            LinearLayout.LayoutParams resetParams = new LinearLayout.LayoutParams(ui.dp(40), ui.dp(40));
            titleRow.addView(resetBtn, resetParams);
        }
        return titleRow;
    }

    /** Scrolls to the row the search led to and lets it glow in the theme's accent a couple of times. */
    @Override
    public void revealRow(String title) {
        if (screenScroll == null || screenScroll.getChildCount() == 0) return;
        View content = screenScroll.getChildAt(0);
        View row = findRow(content, title);
        // An entry that is only a heading ("Тема", "Обои") has no row; scroll to the heading instead.
        if (row == null) row = findHeading(content, title);
        if (row == null) return;
        // A row inside a collapsed group of options: show the switch that owns it rather than do nothing.
        if (!row.isShown()) row = owningToggle(row, content);
        if (row == null || !row.isShown()) return;

        int top = 0;
        for (View view = row; view != content && view.getParent() instanceof View; view = (View) view.getParent()) {
            top += view.getTop();
        }
        screenScroll.smoothScrollTo(0, Math.max(0, top - ui.dp(140)));

        ColorDrawable glow = new ColorDrawable(
                RiSoundTheme.palette(activity, "special"));
        glow.setAlpha(0);
        View target = row;
        target.setForeground(glow);
        ValueAnimator pulse = ValueAnimator.ofInt(0, 70, 8, 70, 0);
        pulse.setStartDelay(300);
        pulse.setDuration(1500);
        pulse.addUpdateListener(animation -> glow.setAlpha((Integer) animation.getAnimatedValue()));
        pulse.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                target.setForeground(null);
            }
        });
        pulse.start();
    }

    /** The heading of a card that reads {@code title}, or null. A real row with the same words wins over it. */
    private static View findHeading(View view, String title) {
        if (view instanceof GroupHeading && title.contentEquals(((GroupHeading) view).getText())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findHeading(group.getChildAt(i), title);
                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * The switch row just above the collapsed {@link SubRows} that holds {@code row}, or null if the row is not inside
     * such a group. The setting is not switched on: a search tap must not change what the user chose.
     */
    private static View owningToggle(View row, View content) {
        for (View view = row; view != content && view.getParent() instanceof ViewGroup; view = (View) view.getParent()) {
            if (view instanceof SubRows) {
                ViewGroup parent = (ViewGroup) view.getParent();
                int index = parent.indexOfChild(view);
                return index > 0 ? parent.getChildAt(index - 1) : null;
            }
        }
        return null;
    }

    /** The row whose title reads {@code title}: the first one that takes a tap, else any. */
    private static SettingRow findRow(View view, String title) {
        SettingRow any = null;
        if (view instanceof SettingRow && title.contentEquals(((SettingRow) view).title().getText())) {
            SettingRow row = (SettingRow) view;
            if (row.hasOnClickListeners()) return row;
            any = row;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                SettingRow found = findRow(group.getChildAt(i), title);
                if (found == null) continue;
                if (found.hasOnClickListeners()) return found;
                if (any == null) any = found;
            }
        }
        return any;
    }
}
