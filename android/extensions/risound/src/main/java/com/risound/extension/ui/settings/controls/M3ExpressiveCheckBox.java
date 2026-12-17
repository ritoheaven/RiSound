package com.risound.extension.ui.settings.controls;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.animation.OvershootInterpolator;
import android.widget.CompoundButton;

import com.risound.extension.system.shared.ui.Colors;

/**
 * Pure-code Material 3 Expressive CheckBox.
 * <p>
 * Specifications:
 * - Rounded square: 18dp × 18dp with 4dp corner radius.
 * - OFF: 2dp outline, transparent interior.
 * - ON: solid accent fill with crisp checkmark ().
 * - 100% crash-free: does not require MaterialComponents or external XML theme attributes.
 */
public final class M3ExpressiveCheckBox extends CompoundButton {
    private static final int BOX_SIZE_DP = 18;
    private static final int CORNER_RADIUS_DP = 4;
    private static final int OUTLINE_WIDTH_DP = 2;

    private final Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint checkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF boxRect = new RectF();
    private final Path checkPath = new Path();

    private final float density;
    private int accentColor = 0xFF4C7BFE;
    private int secondaryColor = 0xFF888888;
    private int onAccentColor = 0xFFFFFFFF;

    private float progress = 0f;
    private ValueAnimator animator;

    public M3ExpressiveCheckBox(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;

        setSaveEnabled(false);
        setFocusable(true);
        setClickable(true);

        checkPaint.setStyle(Paint.Style.STROKE);
        checkPaint.setStrokeCap(Paint.Cap.ROUND);
        checkPaint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setColors(int accent, int secondary) {
        this.accentColor = accent;
        this.secondaryColor = secondary;
        this.onAccentColor = Colors.contrast(accent);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int size = Math.round(28f * density); // Touch target with 18dp box centered
        setMeasuredDimension(resolveSize(size, widthMeasureSpec), resolveSize(size, heightMeasureSpec));
    }

    @Override
    public void setChecked(boolean checked) {
        boolean changed = isChecked() != checked;
        super.setChecked(checked);
        float target = checked ? 1f : 0f;
        if (isAttachedToWindow() && getWidth() > 0 && changed) {
            if (animator != null) animator.cancel();
            animator = ValueAnimator.ofFloat(progress, target);
            animator.setDuration(180);
            animator.setInterpolator(new OvershootInterpolator(1.2f));
            animator.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        } else {
            if (animator != null) animator.cancel();
            progress = target;
            invalidate();
        }
    }

    @Override
    public boolean performClick() {
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        return super.performClick();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        // The view may be gone before the animation ends: it is not kept running for it.
        if (animator != null) animator.cancel();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float width = getWidth();
        float height = getHeight();
        if (width <= 0 || height <= 0) return;

        float boxSize = BOX_SIZE_DP * density;
        float radius = CORNER_RADIUS_DP * density;
        float stroke = OUTLINE_WIDTH_DP * density;

        float cx = width / 2f;
        float cy = height / 2f;
        boxRect.set(cx - (boxSize / 2f), cy - (boxSize / 2f), cx + (boxSize / 2f), cy + (boxSize / 2f));

        // 1. Draw Box (Solid fill in ON, outline in OFF)
        if (progress > 0.01f) {
            boxPaint.setStyle(Paint.Style.FILL);
            boxPaint.setColor(accentColor);
            boxPaint.setAlpha(Math.round(255 * progress));
            canvas.drawRoundRect(boxRect, radius, radius, boxPaint);
        }

        if (progress < 0.99f) {
            boxPaint.setStyle(Paint.Style.STROKE);
            boxPaint.setStrokeWidth(stroke);
            int outlineColor = Colors.withAlpha(secondaryColor, Math.round(0x99 * (1f - progress)));
            boxPaint.setColor(outlineColor);
            canvas.drawRoundRect(boxRect, radius, radius, boxPaint);
        }

        // 2. Draw Checkmark ()
        if (progress > 0.15f) {
            float checkAlpha = Math.min(1f, (progress - 0.15f) / 0.85f);
            checkPaint.setColor(onAccentColor);
            checkPaint.setStrokeWidth(2f * density);
            checkPaint.setAlpha(Math.round(255 * checkAlpha));

            checkPath.reset();
            checkPath.moveTo(cx - (0.28f * boxSize), cy - (0.02f * boxSize));
            checkPath.lineTo(cx - (0.06f * boxSize), cy + (0.22f * boxSize));
            checkPath.lineTo(cx + (0.30f * boxSize), cy - (0.22f * boxSize));
            canvas.drawPath(checkPath, checkPaint);
        }
    }
}
