package com.risound.extension.audio.player;

import static com.risound.extension.system.shared.Lang.text;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.reflect.Method;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.ResourceType;
import app.revanced.extension.shared.Utils;
import com.risound.extension.network.lyrics.LyricsHooks;
import com.risound.extension.download.local.SoundCloudLikes;
import com.risound.extension.ui.recommendations.DislikeAction;
import com.risound.extension.ui.settings.BoolSettings;
import com.risound.extension.ui.settings.Settings;
import com.risound.extension.system.shared.Colors;
import com.risound.extension.system.shared.Reflect;
import com.risound.extension.ui.theme.RiSoundTheme;

/**
 * Player controls bar and gesture enhancement for Now Playing.
 * Relocates secondary controls (Dislike, Speed/DSP pill, Shuffle, 3-mode Repeat)
 * to a clean, borderless (or optionally outlined) horizontal row positioned below
 * the waveform and above the bottom action bar.
 */
public final class VersionsButton {
    private static final int FALLBACK_ACCENT = 0xFF4C7BFE;
    private static final int CONTROLS_BAR_ID = 0x41534c50;
    private static final int STATUS_PILL_ID = 0x41534c59;
    private static final int SEEK_TAG = 0x41534c58;
    private static final int R_TAG = 0x41534c57;

    private VersionsButton() {
    }

    /** Called when a player page is bound with a track item. */
    public static void attach(View page) {
        try {
            if (!(page instanceof RelativeLayout)) return;
            RelativeLayout relativePage = (RelativeLayout) page;

            clearAboutTrackBackground(page);
            setupDoubleTapSeek(relativePage);

            BottomControlsBar bar = (BottomControlsBar) relativePage.findViewById(CONTROLS_BAR_ID);
            if (bar == null) {
                bar = new BottomControlsBar(relativePage);
            }
            bar.updateState();
        } catch (Throwable ex) {
            Logger.printException(() -> "VersionsButton.attach error", ex);
        }
    }

    private static void clearAboutTrackBackground(View page) {
        try {
            int behindId = id("track_page_behind");
            if (behindId == 0) return;
            View behind = page.findViewById(behindId);
            if (behind == null) return;
            behind.setBackground(null);
            behind.setOutlineProvider(null);
            try {
                Method m = Reflect.findMethod(behind.getClass(), "setShrinkwrapBackground", candidate -> candidate.getParameterCount() == 1 && candidate.getParameterTypes()[0] == int.class && candidate.getReturnType() == void.class, int.class);
                m.invoke(behind, 0);
            } catch (Throwable ignored) {
            }
            try {
                Method m = Reflect.findMethod(behind.getClass(), "setShrinkwrapBackgroundColor", candidate -> candidate.getParameterCount() == 1 && candidate.getParameterTypes()[0] == int.class && candidate.getReturnType() == void.class, int.class);
                m.invoke(behind, 0);
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
        }
    }

    private static void setupDoubleTapSeek(RelativeLayout page) {
        int artId = id("track_page_artwork");
        if (artId == 0) return;
        View artwork = page.findViewById(artId);
        if (artwork == null || artwork.getTag(SEEK_TAG) != null) return;
        artwork.setTag(SEEK_TAG, Boolean.TRUE);

        GestureDetector detector = new GestureDetector(page.getContext(), new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                long action = Settings.getLong(Settings.COVER_DOUBLE_TAP, 0L);
                if (action == 1L) {
                    vibrateClick(page.getContext());
                    String urn = PlaybackEvents.playingUrn();
                    if (urn != null && !urn.isEmpty()) {
                        Utils.runOnBackgroundThread(() -> {
                            try {
                                boolean liked = SoundCloudLikes.toggle(urn);
                                Utils.runOnMainThread(() -> showFlyingHeart(page, liked));
                            } catch (Throwable ignored) {
                            }
                        });
                    }
                    return true;
                } else if (action == 2L) {
                    vibrateClick(page.getContext());
                    if (!LyricsHooks.toggleFromPage(page)) {
                        Toast.makeText(page.getContext(), text("Текст песни недоступен", "Lyrics unavailable"), Toast.LENGTH_SHORT).show();
                    }
                    return true;
                }
                if (!BoolSettings.PLAYER_DOUBLE_TAP_SEEK.get()) return false;
                float x = e.getX();
                float width = artwork.getWidth();
                boolean forward = x > width / 2f;
                int deltaSec = forward ? 10 : -10;
                seekRelative(deltaSec * 1000L);
                showSeekPill(page, forward);
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                long action = Settings.getLong(Settings.COVER_LONG_PRESS, 0L);
                if (action == 1L) {
                    vibrateClick(page.getContext());
                    VersionsPopup.show(page.getContext(), () -> {
                        BottomControlsBar bar = page.findViewById(CONTROLS_BAR_ID);
                        if (bar != null) bar.updateState();
                    });
                }
            }
        });

        artwork.setOnTouchListener((v, event) -> {
            detector.onTouchEvent(event);
            return false;
        });
    }

    private static void vibrateClick(Context context) {
        try {
            Vibrator vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK));
                } else {
                    vibrator.vibrate(15);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void showFlyingHeart(RelativeLayout page, boolean liked) {
        Context context = page.getContext();
        float density = context.getResources().getDisplayMetrics().density;
        int accent = RiSoundTheme.palette(context, "special");
        if (accent == 0) accent = FALLBACK_ACCENT;

        TextView heart = new TextView(context);
        heart.setText(liked ? "♥" : "♡");
        heart.setTextColor(liked ? Colors.withAlpha(accent, 0xEE) : 0xDDFFFFFF);
        heart.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 52);
        heart.setGravity(Gravity.CENTER);
        heart.setShadowLayer(12f * density, 0f, 4f * density, 0x66000000);

        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.addRule(RelativeLayout.CENTER_IN_PARENT);
        page.addView(heart, params);

        heart.setScaleX(0.6f);
        heart.setScaleY(0.6f);
        heart.setAlpha(0f);
        heart.animate()
                .alpha(0.95f)
                .scaleX(1.35f)
                .scaleY(1.35f)
                .setDuration(180)
                .withEndAction(() -> heart.animate()
                        .translationY(-28f * density)
                        .scaleX(1.0f)
                        .scaleY(1.0f)
                        .alpha(0f)
                        .setDuration(420)
                        .withEndAction(() -> page.removeView(heart))
                        .start())
                .start();
    }

    private static void showGesturePill(RelativeLayout page, String text) {
        Context context = page.getContext();
        TextView pill = new TextView(context);
        pill.setText(text);
        pill.setTextColor(0xFFFFFFFF);
        pill.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
        pill.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        pill.setGravity(Gravity.CENTER);
        int padH = Math.round(context.getResources().getDisplayMetrics().density * 16);
        int padV = Math.round(context.getResources().getDisplayMetrics().density * 8);
        pill.setPadding(padH, padV, padH, padV);

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(1000);
        int accent = RiSoundTheme.palette(context, "special");
        if (accent == 0) accent = FALLBACK_ACCENT;
        bg.setColor(Colors.withAlpha(accent, 0xDD));
        bg.setStroke(Math.round(context.getResources().getDisplayMetrics().density * 1), 0x55FFFFFF);
        pill.setBackground(bg);
        pill.setElevation(context.getResources().getDisplayMetrics().density * 8);

        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.addRule(RelativeLayout.CENTER_IN_PARENT);
        page.addView(pill, params);
        pill.setAlpha(0f);
        pill.animate().alpha(1f).setDuration(140).withEndAction(() ->
                pill.postDelayed(() -> pill.animate().alpha(0f).setDuration(220)
                        .withEndAction(() -> page.removeView(pill)).start(), 650)).start();
    }

    public static void seekRelative(long deltaMs) {
        try {
            Object session = com.risound.extension.network.lyrics.LyricsClock.getMediaSession();
            if (session != null) {
                Method getController = session.getClass().getMethod("getController");
                Object controller = getController.invoke(session);
                Method getPlaybackState = controller.getClass().getMethod("getPlaybackState");
                Object state = getPlaybackState.invoke(controller);
                Method getPosition = state.getClass().getMethod("getPosition");
                long currentPos = (long) getPosition.invoke(state);
                long target = Math.max(0, currentPos + deltaMs);
                Method getTransportControls = controller.getClass().getMethod("getTransportControls");
                Object transport = getTransportControls.invoke(controller);
                Method seekTo = transport.getClass().getMethod("seekTo", long.class);
                seekTo.invoke(transport, target);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void showSeekPill(RelativeLayout page, boolean forward) {
        Context context = page.getContext();
        TextView pill = new TextView(context);
        pill.setText(forward ? "+10с" : "-10с");
        pill.setTextColor(0xFFFFFFFF);
        pill.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15);
        pill.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        pill.setGravity(Gravity.CENTER);
        int padH = Math.round(context.getResources().getDisplayMetrics().density * 16);
        int padV = Math.round(context.getResources().getDisplayMetrics().density * 10);
        pill.setPadding(padH, padV, padH, padV);

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(1000);
        int accent = RiSoundTheme.palette(context, "special");
        if (accent == 0) accent = FALLBACK_ACCENT;
        bg.setColor(Colors.withAlpha(accent, 0xDD));
        bg.setStroke(Math.round(context.getResources().getDisplayMetrics().density * 1), 0x55FFFFFF);
        pill.setBackground(bg);
        pill.setElevation(context.getResources().getDisplayMetrics().density * 8);

        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.addRule(RelativeLayout.CENTER_VERTICAL);
        if (forward) {
            params.addRule(RelativeLayout.ALIGN_PARENT_END);
            params.rightMargin = Math.round(context.getResources().getDisplayMetrics().density * 36);
        } else {
            params.addRule(RelativeLayout.ALIGN_PARENT_START);
            params.leftMargin = Math.round(context.getResources().getDisplayMetrics().density * 36);
        }

        pill.setAlpha(0f);
        pill.setScaleX(0.7f);
        pill.setScaleY(0.7f);
        page.addView(pill, params);

        pill.animate().alpha(1f).scaleX(1.1f).scaleY(1.1f).setDuration(160)
                .withEndAction(() -> {
                    pill.animate().scaleX(1f).scaleY(1f).setDuration(80)
                            .withEndAction(() -> {
                                pill.animate().alpha(0f).scaleX(0.8f).scaleY(0.8f).setDuration(240).setStartDelay(300)
                                        .withEndAction(() -> page.removeView(pill)).start();
                            }).start();
                }).start();
    }

    private static void showStatusPill(RelativeLayout page, String message) {
        if (page == null || message == null) return;
        Context context = page.getContext();
        View old = page.findViewById(STATUS_PILL_ID);
        if (old != null) page.removeView(old);

        TextView pill = new TextView(context);
        pill.setId(STATUS_PILL_ID);
        pill.setText(message);
        pill.setTextColor(0xFFFFFFFF);
        pill.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        pill.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        pill.setGravity(Gravity.CENTER);

        float density = context.getResources().getDisplayMetrics().density;
        int padH = Math.round(14 * density);
        int padV = Math.round(6 * density);
        pill.setPadding(padH, padV, padH, padV);

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(1000);
        int accent = RiSoundTheme.palette(context, "special");
        if (accent == 0) accent = FALLBACK_ACCENT;
        bg.setColor(0xDD14161E);
        bg.setStroke(Math.round(1 * density), Colors.withAlpha(accent, 0x88));
        pill.setBackground(bg);
        pill.setElevation(density * 6);

        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.addRule(RelativeLayout.ABOVE, CONTROLS_BAR_ID);
        params.addRule(RelativeLayout.CENTER_HORIZONTAL);
        params.bottomMargin = Math.round(6 * density);

        pill.setAlpha(0f);
        pill.setScaleX(0.85f);
        pill.setScaleY(0.85f);
        page.addView(pill, params);

        pill.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(150)
                .withEndAction(() -> pill.animate().alpha(0f).scaleX(0.9f).scaleY(0.9f).setDuration(200)
                        .setStartDelay(900).withEndAction(() -> page.removeView(pill)).start()).start();
    }

    private static int id(String name) {
        return Utils.getResourceIdentifier(ResourceType.ID, name);
    }

    /**
     * Modern secondary player controls bar attached below the waveform.
     */
    private static final class BottomControlsBar extends LinearLayout {
        private final RelativeLayout parentPage;
        private final FrameLayout slotDislike;
        private final FrameLayout slotSpeed;
        private final FrameLayout slotShuffle;
        private final FrameLayout slotRepeat;
        private final ImageButton dislikeBtn;
        private final TextView speedBtn;
        private final ImageButton shuffleBtn;
        private final ImageButton repeatBtn;

        BottomControlsBar(RelativeLayout page) {
            super(page.getContext());
            this.parentPage = page;
            setId(CONTROLS_BAR_ID);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);

            float density = getResources().getDisplayMetrics().density;
            int hPad = Math.round(24 * density);
            setPadding(hPad, 0, hPad, 0);

            Context context = getContext();

            // 1. Dislike slot
            slotDislike = createSlot(context);
            dislikeBtn = createIconButton(context, "risound_dislike");
            dislikeBtn.setContentDescription(text("Не нравится", "Not for me"));
            dislikeBtn.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                DislikeAction.run(context);
            });
            slotDislike.addView(dislikeBtn);

            // 2. Speed / DSP pill slot
            slotSpeed = createSlot(context);
            speedBtn = new TextView(context);
            speedBtn.setText("1.0×");
            speedBtn.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11);
            speedBtn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            speedBtn.setGravity(Gravity.CENTER);
            int spHPad = Math.round(10 * density);
            speedBtn.setPadding(spHPad, 0, spHPad, 0);
            speedBtn.setMinimumWidth(Math.round(48 * density));
            speedBtn.setClickable(true);
            speedBtn.setFocusable(true);
            FrameLayout.LayoutParams speedLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(28 * density), Gravity.CENTER);
            speedBtn.setLayoutParams(speedLp);
            speedBtn.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                VersionSpeed sp = TrackVersions.cycleSpeed();
                showStatusPill(parentPage, text("Скорость: " + sp.label(), "Speed: " + sp.label()));
                updateState();
            });
            speedBtn.setOnLongClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                VersionsPopup.show(context, this::updateState);
                return true;
            });
            slotSpeed.addView(speedBtn);

            // 3. Shuffle slot
            slotShuffle = createSlot(context);
            shuffleBtn = createIconButton(context, "risound_play_mode_shuffle");
            shuffleBtn.setContentDescription(text("Перемешивание", "Shuffle"));
            shuffleBtn.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                Object manager = PlayModeButton.queueManager();
                if (manager != null) {
                    try {
                        Object queue = PlayQueueApi.queue(manager);
                        boolean isShuffled = queue != null && PlayQueueApi.isShuffled(queue);
                        if (isShuffled) {
                            PlayQueueApi.unshuffle(manager);
                            showStatusPill(parentPage, text("Перемешивание выключено", "Shuffle off"));
                        } else {
                            PlayMode.SHUFFLE.applyTo(manager);
                            showStatusPill(parentPage, text("Перемешивание включено", "Shuffle on"));
                        }
                        updateState();
                    } catch (Throwable ex) {
                        Logger.printException(() -> "Shuffle button error", ex);
                    }
                }
            });
            slotShuffle.addView(shuffleBtn);

            // 4. Repeat slot (3-mode toggle)
            slotRepeat = createSlot(context);
            repeatBtn = createIconButton(context, "risound_play_mode_repeat_all");
            repeatBtn.setContentDescription(text("Повтор", "Repeat"));
            repeatBtn.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                Object manager = PlayModeButton.queueManager();
                if (manager != null) {
                    try {
                        Object queue = PlayQueueApi.queue(manager);
                        String currentRepeat = queue != null ? PlayQueueApi.repeatName(queue) : PlayQueueApi.REPEAT_NONE;
                        if (PlayQueueApi.REPEAT_NONE.equals(currentRepeat)) {
                            PlayQueueApi.setRepeat(manager, PlayQueueApi.REPEAT_ALL);
                            showStatusPill(parentPage, text("Повтор всей очереди", "Repeat all"));
                        } else if (PlayQueueApi.REPEAT_ALL.equals(currentRepeat)) {
                            PlayQueueApi.setRepeat(manager, PlayQueueApi.REPEAT_ONE);
                            showStatusPill(parentPage, text("Повтор текущего трека", "Repeat one"));
                        } else {
                            PlayQueueApi.setRepeat(manager, PlayQueueApi.REPEAT_NONE);
                            showStatusPill(parentPage, text("Повтор выключен", "Repeat off"));
                        }
                        updateState();
                    } catch (Throwable ex) {
                        Logger.printException(() -> "Repeat button error", ex);
                    }
                }
            });
            slotRepeat.addView(repeatBtn);

            // Assemble row with equal slots
            addView(slotDislike);
            addView(slotSpeed);
            addView(slotShuffle);
            addView(slotRepeat);

            // Position bar above player_bottom_bar and constrain waveform_container
            int bottomBarId = id("player_bottom_bar");
            RelativeLayout.LayoutParams barLp = new RelativeLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.round(40 * density));
            if (bottomBarId != 0) {
                barLp.addRule(RelativeLayout.ABOVE, bottomBarId);
            } else {
                barLp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
            }
            barLp.bottomMargin = Math.round(2 * density);
            parentPage.addView(this, barLp);

            // Constrain waveform above this bar so they don't collide
            int waveId = id("waveform_container");
            if (waveId != 0) {
                View wave = parentPage.findViewById(waveId);
                if (wave != null && wave.getLayoutParams() instanceof RelativeLayout.LayoutParams) {
                    RelativeLayout.LayoutParams rlp = (RelativeLayout.LayoutParams) wave.getLayoutParams();
                    rlp.addRule(RelativeLayout.ABOVE, CONTROLS_BAR_ID);
                    rlp.topMargin = Math.max(rlp.topMargin, Math.round(4 * density));
                    wave.setLayoutParams(rlp);
                }
            }
        }

        private FrameLayout createSlot(Context context) {
            FrameLayout slot = new FrameLayout(context);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f);
            slot.setLayoutParams(lp);
            return slot;
        }

        private ImageButton createIconButton(Context context, String resName) {
            ImageButton btn = new ImageButton(context);
            int resId = Utils.getResourceIdentifier(ResourceType.DRAWABLE, resName);
            if (resId != 0) btn.setImageResource(resId);
            btn.setScaleType(ImageView.ScaleType.FIT_CENTER);
            float density = getResources().getDisplayMetrics().density;
            int size = Math.round(36 * density);
            int pad = Math.round(7 * density);
            btn.setPadding(pad, pad, pad, pad);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size, Gravity.CENTER);
            btn.setLayoutParams(lp);
            return btn;
        }

        void updateState() {
            Context context = getContext();
            int accent = RiSoundTheme.palette(context, "special");
            if (accent == 0) accent = FALLBACK_ACCENT;
            boolean outlined = BoolSettings.PLAYER_BUTTON_OUTLINE.get();
            float density = getResources().getDisplayMetrics().density;

            // 1. Dislike button state
            boolean showDislike = BoolSettings.PLAYER_DISLIKE_BUTTON.get() && DislikeAction.isAvailable();
            slotDislike.setVisibility(showDislike ? VISIBLE : GONE);
            dislikeBtn.setVisibility(showDislike ? VISIBLE : GONE);
            styleButton(dislikeBtn, false, accent, outlined, density);

            // 2. Speed button state
            boolean showSpeed = BoolSettings.PLAYER_SHOW_SPEED_BUTTON.get();
            slotSpeed.setVisibility(showSpeed ? VISIBLE : GONE);
            speedBtn.setVisibility(showSpeed ? VISIBLE : GONE);
            boolean speedLit = TrackVersions.anyOn();
            VersionSpeed currentSpeed = TrackVersions.speed();
            float factor = TrackVersions.speedFactor();
            String speedLabel = (currentSpeed == VersionSpeed.NORMAL) ? "1.0×" : String.format(java.util.Locale.US, "%.2f×", factor);
            speedBtn.setText(speedLabel);
            speedBtn.setTextColor(speedLit ? accent : 0xEEFFFFFF);
            styleView(speedBtn, speedLit, accent, outlined, density, true);

            // 3. Shuffle button state
            boolean showShuffle = BoolSettings.PLAYER_SHOW_SHUFFLE_BUTTON.get();
            slotShuffle.setVisibility(showShuffle ? VISIBLE : GONE);
            shuffleBtn.setVisibility(showShuffle ? VISIBLE : GONE);
            boolean shuffleLit = false;
            Object manager = PlayModeButton.queueManager();
            if (manager != null) {
                try {
                    Object queue = PlayQueueApi.queue(manager);
                    shuffleLit = queue != null && PlayQueueApi.isShuffled(queue);
                } catch (Throwable ignored) {
                }
            }
            shuffleBtn.setColorFilter(shuffleLit ? accent : 0xCCFFFFFF);
            styleButton(shuffleBtn, shuffleLit, accent, outlined, density);

            // 4. Repeat button state
            boolean showRepeat = BoolSettings.PLAYER_REPEAT_BUTTON.get();
            slotRepeat.setVisibility(showRepeat ? VISIBLE : GONE);
            repeatBtn.setVisibility(showRepeat ? VISIBLE : GONE);
            String repeatMode = PlayQueueApi.REPEAT_NONE;
            if (manager != null) {
                try {
                    Object queue = PlayQueueApi.queue(manager);
                    if (queue != null) repeatMode = PlayQueueApi.repeatName(queue);
                } catch (Throwable ignored) {
                }
            }
            boolean repeatLit = !PlayQueueApi.REPEAT_NONE.equals(repeatMode);
            int repeatIcon;
            if (PlayQueueApi.REPEAT_ONE.equals(repeatMode)) {
                repeatIcon = Utils.getResourceIdentifier(ResourceType.DRAWABLE, "risound_play_mode_repeat_one");
            } else if (PlayQueueApi.REPEAT_ALL.equals(repeatMode)) {
                repeatIcon = Utils.getResourceIdentifier(ResourceType.DRAWABLE, "risound_play_mode_repeat_all");
            } else {
                repeatIcon = Utils.getResourceIdentifier(ResourceType.DRAWABLE, "risound_play_mode_order");
                if (repeatIcon == 0) repeatIcon = Utils.getResourceIdentifier(ResourceType.DRAWABLE, "ic_actions_repeat");
            }
            if (repeatIcon != 0) repeatBtn.setImageResource(repeatIcon);
            repeatBtn.setColorFilter(repeatLit ? accent : 0xCCFFFFFF);
            styleButton(repeatBtn, repeatLit, accent, outlined, density);

            // Overall visibility: hide bar if all buttons are toggled off
            boolean anyVisible = showDislike || showSpeed || showShuffle || showRepeat;
            setVisibility(anyVisible ? VISIBLE : GONE);
        }

        private void styleButton(ImageButton btn, boolean lit, int accent, boolean outlined, float density) {
            styleView(btn, lit, accent, outlined, density, false);
        }

        private void styleView(View v, boolean lit, int accent, boolean outlined, float density, boolean isPill) {
            GradientDrawable shape = new GradientDrawable();
            shape.setShape(GradientDrawable.RECTANGLE);
            shape.setCornerRadius(1000); // Fully rounded capsule/circle

            if (outlined) {
                shape.setColor(lit ? Colors.withAlpha(accent, 0x22) : 0x14FFFFFF);
                shape.setStroke(Math.max(1, Math.round(density)), lit ? Colors.withAlpha(accent, 0x88) : 0x33FFFFFF);
            } else {
                shape.setColor(lit ? Colors.withAlpha(accent, 0x25) : 0x0CFFFFFF);
                shape.setStroke(0, 0);
            }

            GradientDrawable mask = new GradientDrawable();
            mask.setShape(GradientDrawable.RECTANGLE);
            mask.setCornerRadius(1000);
            mask.setColor(0xFFFFFFFF);

            int rippleColor = Colors.withAlpha(accent, 0x30);
            RippleDrawable ripple = new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, mask);
            v.setBackground(ripple);
        }
    }
}
