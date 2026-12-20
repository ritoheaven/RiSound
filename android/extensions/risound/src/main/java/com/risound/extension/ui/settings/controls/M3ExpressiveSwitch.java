package com.risound.extension.ui.settings.controls;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.CompoundButton;

import com.risound.extension.system.shared.ui.Colors;

/**
 * Pure-code Material 3 Expressive Switch.
 * <p>
 * Specifications per M3 Expressive guidelines:
 * - Pill track: 52dp × 32dp with 2dp outline when OFF.
 * - Thumb: increases from 16dp (OFF) to 24dp (ON) with spring animation.
 * - Iconography: vector checkmark () when ON, subtle cross () when OFF.
 * - Haptics: fluid tactile feedback on toggle.
 * - 100% crash-free: does not require MaterialComponents or external XML theme attributes.
 */
public final class M3ExpressiveSwitch extends CompoundButton {
    private static final int TRACK_WIDTH_DP = 52;
    private static final int TRACK_HEIGHT_DP = 32;
    private static final int THUMB_OFF_DP = 16;
    private static final int THUMB_ON_DP = 24;
    private static final int OUTLINE_WIDTH_DP = 2;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path iconPath = new Path();
    private final RectF trackRect = new RectF();

    private final float density;
    private final int touchSlop;

    /** How much of a colour a disabled control keeps. */
    private static final float DISABLED_ALPHA = .38f;

    private final int accentColor;
    private final int secondaryColor;
    private final int onAccentColor;
    private final int surfaceContainerColor;

    private float progress = 0f;
    private ValueAnimator animator;
    private float startTouchX;
    private boolean isDragging;

    /** The colours are required: the control has no look of its own to fall back on. */
    public M3ExpressiveSwitch(Context context, int accent, int secondary, int surface) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        accentColor = accent;
        secondaryColor = secondary;
        surfaceContainerColor = surface;
        onAccentColor = Colors.contrast(accent);

        setSaveEnabled(false);
        setFocusable(true);
        setClickable(true);

        outlinePaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        iconPaint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = Math.round(TRACK_WIDTH_DP * density);
        int height = Math.round(TRACK_HEIGHT_DP * density);
        setMeasuredDimension(resolveSize(width, widthMeasureSpec), resolveSize(height, heightMeasureSpec));
    }

    @Override
    public void setChecked(boolean checked) {
        boolean changed = isChecked() != checked;
        super.setChecked(checked);
        float target = checked ? 1f : 0f;
        if (isAttachedToWindow() && getWidth() > 0 && changed) {
            animateProgress(target);
        } else {
            if (animator != null) animator.cancel();
            progress = target;
            invalidate();
        }
    }

    private void animateProgress(float target) {
        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(progress, target);
        animator.setDuration(220);
        animator.setInterpolator(target > 0.5f ? new OvershootInterpolator(1.15f) : new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) animator.cancel();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startTouchX = event.getX();
                isDragging = false;
                setPressed(true);
                return true;

            case MotionEvent.ACTION_MOVE:
                if (Math.abs(event.getX() - startTouchX) > touchSlop) {
                    isDragging = true;
                }
                return true;

            case MotionEvent.ACTION_UP:
                setPressed(false);
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                if (!isDragging) {
                    // CompoundButton#performClick toggles: the same as toggle(), through the click path.
                    performClick();
                } else {
                    boolean newState = event.getX() > (getWidth() / 2f);
                    if (newState != isChecked()) {
                        setChecked(newState);
                    } else {
                        animateProgress(newState ? 1f : 0f);
                    }
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                setPressed(false);
                isDragging = false;
                animateProgress(isChecked() ? 1f : 0f);
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float width = getWidth();
        float height = getHeight();
        if (width <= 0 || height <= 0) return;
        float state = isEnabled() ? 1f : DISABLED_ALPHA;

        float stroke = OUTLINE_WIDTH_DP * density;
        float radius = height / 2f;

        // 1. Draw Track
        trackRect.set(stroke / 2f, stroke / 2f, width - stroke / 2f, height - stroke / 2f);
        int offTrackColor = Colors.withAlpha(secondaryColor, 0x33);
        int trackColor = blendColors(offTrackColor, accentColor, progress);
        trackPaint.setColor(scaleAlpha(trackColor, state));
        trackPaint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(trackRect, radius, radius, trackPaint);

        // Track Outline in OFF state (fades out as switch turns ON)
        if (progress < 0.99f) {
            int outlineColor = Colors.withAlpha(secondaryColor, Math.round(0x88 * (1f - progress)));
            outlinePaint.setColor(scaleAlpha(outlineColor, state));
            outlinePaint.setStrokeWidth(stroke);
            canvas.drawRoundRect(trackRect, radius, radius, outlinePaint);
        }

        // 2. Compute Thumb Geometry
        float thumbOffSize = THUMB_OFF_DP * density;
        float thumbOnSize = THUMB_ON_DP * density;
        float thumbSize = thumbOffSize + (thumbOnSize - thumbOffSize) * progress;
        float thumbRadius = thumbSize / 2f;

        float minThumbX = radius;
        float maxThumbX = width - radius;
        float thumbX = minThumbX + (maxThumbX - minThumbX) * progress;
        float thumbY = radius;

        // 3. Draw Thumb
        int offThumbColor = secondaryColor;
        int thumbColor = blendColors(offThumbColor, onAccentColor, progress);
        thumbPaint.setColor(scaleAlpha(thumbColor, state));
        thumbPaint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(thumbX, thumbY, thumbRadius, thumbPaint);

        // A disabled control has no glyph: only its dimmed track and thumb are left.
        if (!isEnabled()) return;

        // 4. Draw Thumb Icons (Checkmark when ON, Cross when OFF)
        if (progress > 0.15f) {
            // Checkmark ()
            float checkAlpha = Math.min(1f, (progress - 0.15f) / 0.85f);
            iconPaint.setColor(Colors.withAlpha(accentColor, Math.round(255 * checkAlpha)));
            iconPaint.setStrokeWidth(2f * density);

            iconPath.reset();
            iconPath.moveTo(thumbX - 0.35f * thumbRadius, thumbY + 0.02f * thumbRadius);
            iconPath.lineTo(thumbX - 0.08f * thumbRadius, thumbY + 0.32f * thumbRadius);
            iconPath.lineTo(thumbX + 0.38f * thumbRadius, thumbY - 0.28f * thumbRadius);
            canvas.drawPath(iconPath, iconPaint);
        } else {
            // Minimal Cross () in OFF state
            float crossAlpha = Math.min(1f, (0.15f - progress) / 0.15f);
            int crossColor = Colors.withAlpha(surfaceContainerColor, Math.round(220 * crossAlpha));
            iconPaint.setColor(crossColor);
            iconPaint.setStrokeWidth(1.6f * density);

            float d = 0.26f * thumbRadius;
            canvas.drawLine(thumbX - d, thumbY - d, thumbX + d, thumbY + d, iconPaint);
            canvas.drawLine(thumbX - d, thumbY + d, thumbX + d, thumbY - d, iconPaint);
        }
    }

    /** The colour with its own alpha multiplied by {@code scale}. */
    private static int scaleAlpha(int color, float scale) {
        int alpha = Math.round(((color >>> 24) & 0xff) * scale);
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private static int blendColors(int from, int to, float ratio) {
        float clamped = Math.max(0f, Math.min(1f, ratio));
        float inverse = 1f - clamped;
        float a = ((from >> 24) & 0xff) * inverse + ((to >> 24) & 0xff) * clamped;
        float r = ((from >> 16) & 0xff) * inverse + ((to >> 16) & 0xff) * clamped;
        float g = ((from >> 8) & 0xff) * inverse + ((to >> 8) & 0xff) * clamped;
        float b = (from & 0xff) * inverse + (to & 0xff) * clamped;
        return ((int) a << 24) | ((int) r << 16) | ((int) g << 8) | (int) b;
    }
}
