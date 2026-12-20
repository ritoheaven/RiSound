package com.risound.extension.ui.settings.controls;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

import com.risound.extension.system.shared.ui.Colors;

/**
 * Pure-code Material 3 Expressive Slider.
 * <p>
 * Specifications per M3 Expressive guidelines:
 * - Thick expressive track: 16dp height with 8dp rounded ends.
 * - Visual gap: 6dp gap between active and inactive tracks at the thumb.
 * - Vertical capsule thumb: 4dp × 40dp with 2dp corner radius.
 * - Floating pill indicator: animated value tooltip appearing above the thumb while dragging.
 * - 100% crash-free: does not require MaterialComponents or external XML theme attributes.
 */
public final class M3ExpressiveSlider extends View {
    private static final int VIEW_HEIGHT_DP = 56;
    private static final int TRACK_HEIGHT_DP = 16;
    private static final int TRACK_RADIUS_DP = 8;
    private static final int THUMB_WIDTH_DP = 4;
    private static final int THUMB_HEIGHT_DP = 36;
    private static final int GAP_DP = 6;
    private static final int PADDING_HORIZONTAL_DP = 14;

    private final Paint activeTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inactiveTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF activeRect = new RectF();
    private final RectF inactiveRect = new RectF();
    private final RectF thumbRect = new RectF();
    private final RectF pillRect = new RectF();
    private final Rect textBounds = new Rect();

    /** How much of a colour a disabled control keeps. */
    private static final float DISABLED_ALPHA = .38f;

    private final float density;
    private final int touchSlop;
    private final int accentColor;
    private final int onAccentColor;
    private int max = 100;
    private int progress = 0;

    private IntConsumer onChange;
    private IntConsumer onRelease;
    private IntFunction<String> valueFormatter;

    private boolean isDragging = false;
    private float pillScale = 0f;
    private ValueAnimator pillAnimator;
    private float touchDownX = 0f;

    /** The accent is required: the control has no look of its own to fall back on. */
    public M3ExpressiveSlider(Context context, int accent) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        accentColor = accent;
        onAccentColor = Colors.contrast(accent);

        setSaveEnabled(false);
        setFocusable(true);

        activeTrackPaint.setColor(accent);
        inactiveTrackPaint.setColor(Colors.withAlpha(accent, 0x38));
        thumbPaint.setColor(accent);
        pillPaint.setColor(accent);
        textPaint.setTextSize(12f * density);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
        textPaint.setColor(onAccentColor);
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        invalidate();
    }

    public void setParams(int max, int progress, IntFunction<String> formatter,
                          IntConsumer onChange, IntConsumer onRelease) {
        this.max = Math.max(1, max);
        this.progress = Math.max(0, Math.min(progress, this.max));
        this.valueFormatter = formatter;
        this.onChange = onChange;
        this.onRelease = onRelease;
        invalidate();
    }

    public void setProgress(int newProgress) {
        int clamped = Math.max(0, Math.min(newProgress, max));
        if (this.progress != clamped) {
            this.progress = clamped;
            invalidate();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int preferredHeight = Math.round(VIEW_HEIGHT_DP * density);
        setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec), preferredHeight);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;

        float x = event.getX();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touchDownX = x;
                isDragging = false;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;

            case MotionEvent.ACTION_MOVE:
                if (!isDragging && Math.abs(x - touchDownX) > touchSlop) {
                    isDragging = true;
                    animatePill(1f);
                }
                if (isDragging) {
                    updateProgressFromTouch(x);
                }
                return true;

            case MotionEvent.ACTION_UP:
                if (!isDragging) {
                    // Tap to set value
                    updateProgressFromTouch(x);
                    // The tap is the slider's click; a drag is not.
                    performClick();
                }
                isDragging = false;
                animatePill(0f);
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                if (onRelease != null) onRelease.accept(progress);
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;

            case MotionEvent.ACTION_CANCEL:
                isDragging = false;
                animatePill(0f);
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void updateProgressFromTouch(float x) {
        float padding = PADDING_HORIZONTAL_DP * density;
        float trackWidth = getWidth() - (2f * padding);
        if (trackWidth <= 0) return;

        float ratio = Math.max(0f, Math.min(1f, (x - padding) / trackWidth));
        int newProgress = Math.round(ratio * max);
        if (newProgress != progress) {
            progress = newProgress;
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            if (onChange != null) onChange.accept(progress);
            invalidate();
        }
    }

    private void animatePill(float target) {
        if (pillAnimator != null) pillAnimator.cancel();
        pillAnimator = ValueAnimator.ofFloat(pillScale, target);
        pillAnimator.setDuration(180);
        pillAnimator.setInterpolator(target > 0.5f ? new OvershootInterpolator(1.2f) : new DecelerateInterpolator());
        pillAnimator.addUpdateListener(a -> {
            pillScale = (float) a.getAnimatedValue();
            invalidate();
        });
        pillAnimator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (pillAnimator != null) pillAnimator.cancel();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float width = getWidth();
        float height = getHeight();
        if (width <= 0 || height <= 0) return;

        float state = isEnabled() ? 1f : DISABLED_ALPHA;
        activeTrackPaint.setColor(scaleAlpha(accentColor, state));
        inactiveTrackPaint.setColor(scaleAlpha(Colors.withAlpha(accentColor, 0x38), state));
        thumbPaint.setColor(scaleAlpha(accentColor, state));

        float padding = PADDING_HORIZONTAL_DP * density;
        float trackWidth = width - (2f * padding);
        if (trackWidth <= 0) return;

        float trackHeight = TRACK_HEIGHT_DP * density;
        float trackRadius = TRACK_RADIUS_DP * density;
        float gap = GAP_DP * density;
        float halfGap = gap / 2f;

        // Position track in lower portion of the view (leaving room for tooltip above)
        float trackCenterY = height - (trackHeight / 2f) - (6f * density);
        float trackTop = trackCenterY - (trackHeight / 2f);
        float trackBottom = trackCenterY + (trackHeight / 2f);

        float ratio = (float) progress / (float) max;
        float thumbX = padding + (ratio * trackWidth);

        // 1. Active Track (Left)
        float activeRight = Math.max(padding, thumbX - halfGap);
        if (activeRight > padding + (4f * density) && ratio > 0.02f) {
            float corner = Math.min(trackRadius, (activeRight - padding) / 2f);
            activeRect.set(padding, trackTop, activeRight, trackBottom);
            canvas.drawRoundRect(activeRect, corner, corner, activeTrackPaint);
        }

        // 2. Inactive Track (Right)
        float inactiveLeft = Math.min(width - padding, thumbX + halfGap);
        float remainingWidth = (width - padding) - inactiveLeft;
        if (remainingWidth > (4f * density) && ratio < 0.98f) {
            float corner = Math.min(trackRadius, remainingWidth / 2f);
            inactiveRect.set(inactiveLeft, trackTop, width - padding, trackBottom);
            canvas.drawRoundRect(inactiveRect, corner, corner, inactiveTrackPaint);
        }

        // 3. Vertical Capsule Thumb (4dp × 36dp, 2dp corner radius)
        float thumbW = THUMB_WIDTH_DP * density;
        float thumbH = THUMB_HEIGHT_DP * density;
        thumbRect.set(thumbX - (thumbW / 2f), trackCenterY - (thumbH / 2f),
                thumbX + (thumbW / 2f), trackCenterY + (thumbH / 2f));
        canvas.drawRoundRect(thumbRect, thumbW / 2f, thumbW / 2f, thumbPaint);

        // 4. Floating Pill Indicator (Animated while dragging)
        if (isEnabled() && pillScale > 0.01f && valueFormatter != null) {
            String label = valueFormatter.apply(progress);
            if (label != null && !label.isEmpty()) {
                textPaint.getTextBounds(label, 0, label.length(), textBounds);
                float pillW = Math.max(34f * density, textBounds.width() + (18f * density));
                float pillH = 24f * density;
                float pillCenterY = trackTop - (pillH / 2f) - (4f * density);

                float pillLeft = Math.max(4f * density, Math.min(width - pillW - (4f * density), thumbX - (pillW / 2f)));
                pillRect.set(pillLeft, pillCenterY - (pillH / 2f), pillLeft + pillW, pillCenterY + (pillH / 2f));

                canvas.save();
                canvas.scale(pillScale, pillScale, thumbX, pillCenterY);
                canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillPaint);

                // Draw label text vertically centered inside pill
                Paint.FontMetrics fm = textPaint.getFontMetrics();
                float textY = pillCenterY - (fm.ascent + fm.descent) / 2f;
                canvas.drawText(label, pillRect.centerX(), textY, textPaint);
                canvas.restore();
            }
        }
    }

    /** The colour with its own alpha multiplied by {@code scale}. */
    private static int scaleAlpha(int color, float scale) {
        int alpha = Math.round(((color >>> 24) & 0xff) * scale);
        return (color & 0x00FFFFFF) | (alpha << 24);
    }
}
