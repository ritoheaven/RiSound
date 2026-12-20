package com.risound.extension.audio.player.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;

import com.risound.extension.system.shared.ui.Dimens;

/**
 * A wheel of the timer window: the labels of a {@link TimerWheel} slide up and down under the finger and snap to
 * the nearest one. It replaces the platform NumberPicker, which could not follow the theme or the dialog's look.
 * The value is an index into the wheel; {@link TimerWheel} says what index stands for.
 */
final class TimerWheelView extends View {
    /** The height of one label, so how far a step of the wheel is. */
    private static final float ITEM_DP = 44f;
    private static final float TEXT_SP = 30f;

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bold = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float itemHeight;
    private final int textColor;
    private final int touchSlop;

    private String[] labels = new String[0];
    private int value;
    /** Where the wheel stands now, in indexes: fractional while it moves. */
    private float offset;
    private ValueAnimator snap;
    private float touchY;
    private float touchX;
    private float touchOffset;
    private boolean dragging;
    private boolean moved;

    /** Answers a change of the value, after it was chosen. */
    interface OnValueChanged {
        void onValueChanged(int value);
    }

    private OnValueChanged listener;

    TimerWheelView(Context context, int textColor) {
        super(context);
        this.textColor = textColor;
        itemHeight = Dimens.dpExact(context, ITEM_DP);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        float size = Dimens.dpExact(context, TEXT_SP);
        text.setTextSize(size);
        text.setTextAlign(Paint.Align.CENTER);
        bold.setTextSize(size);
        bold.setTextAlign(Paint.Align.CENTER);
        bold.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        setClickable(true);
        setFocusable(true);
    }

    /** Puts the wheel on the labels of this range, keeping the value if it still fits. */
    void setRange(TimerWheel wheel) {
        labels = wheel.labels();
        setValue(Math.max(0, Math.min(value, labels.length - 1)));
    }

    void setOnValueChangedListener(OnValueChanged listener) {
        this.listener = listener;
    }

    int getValue() {
        return value;
    }

    /** Moves the wheel without telling the listener, as the platform picker did. */
    void setValue(int newValue) {
        if (labels.length == 0) return;
        value = Math.max(0, Math.min(newValue, labels.length - 1));
        offset = value;
        if (snap != null) snap.cancel();
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled() || labels.length == 0) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touchX = event.getX();
                touchY = event.getY();
                touchOffset = offset;
                dragging = true;
                moved = false;
                if (snap != null) snap.cancel();
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging) return false;
                if (Math.hypot(event.getX() - touchX, event.getY() - touchY) > touchSlop) moved = true;
                offset = touchOffset + (touchY - event.getY()) / itemHeight;
                // No wrapping: the ends of the range simply stop.
                offset = Math.max(0f, Math.min(offset, labels.length - 1));
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!dragging) return false;
                dragging = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                // A tap that did not turn the wheel is its click; a turn is not.
                boolean tap = event.getActionMasked() == MotionEvent.ACTION_UP && !moved;
                snapTo(Math.round(offset));
                if (tap) performClick();
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void snapTo(int target) {
        int index = Math.max(0, Math.min(target, labels.length - 1));
        if (snap != null) snap.cancel();
        snap = ValueAnimator.ofFloat(offset, index);
        snap.setDuration(180);
        snap.setInterpolator(new DecelerateInterpolator());
        snap.addUpdateListener(a -> {
            offset = (float) a.getAnimatedValue();
            invalidate();
        });
        snap.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                boolean changed = value != index;
                value = index;
                offset = index;
                invalidate();
                if (changed) {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    if (listener != null) listener.onValueChanged(value);
                }
            }
        });
        snap.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (snap != null) snap.cancel();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (labels.length == 0) return;
        float centerY = getHeight() / 2f;
        int first = Math.max(0, (int) Math.floor(offset - 2));
        int last = Math.min(labels.length - 1, (int) Math.ceil(offset + 2));
        for (int i = first; i <= last; i++) {
            float distance = Math.abs(i - offset);
            if (distance > 2.2f) continue;
            float fade = Math.max(0f, 1f - distance * .32f);
            Paint paint = distance < .5f ? bold : text;
            paint.setColor(textColor);
            paint.setAlpha(Math.round(255 * fade));
            float y = centerY + (i - offset) * itemHeight;
            canvas.drawText(labels[i], getWidth() / 2f, y - (paint.ascent() + paint.descent()) / 2f, paint);
        }
    }
}
