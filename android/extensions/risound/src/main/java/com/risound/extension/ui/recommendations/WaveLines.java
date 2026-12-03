package com.risound.extension.ui.recommendations;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.AudioManager;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import com.risound.extension.audio.player.AudioLevel;
import com.risound.extension.system.shared.Colors;
import com.risound.extension.system.shared.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.theme.ThemeEffect;

/**
 * Material 3 Expressive 48-ray radial visualizer for "My Wave":
 * ambient accent glow, 48 smoothly interpolated audio-reactive petals,
 * rotating inner orbital ring + loading arc, volumetric 66dp Play/Pause button,
 * and zero allocations in {@link #onDraw(Canvas)}.
 */
public final class WaveLines extends View {
    private static final long VOLUME_EVERY_MS = 500;
    private static final int RAYS = 48;

    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint orbitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint orbitHighlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint loadingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint buttonBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint buttonRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path trianglePath = new Path();
    private final RectF orbitRect = new RectF();
    private final RectF loadingRect = new RectF();

    private final float[] rayCurrent = new float[RAYS];
    private final float[] rayCos = new float[RAYS];
    private final float[] raySin = new float[RAYS];

    private final int accent;
    private final int secondary;
    private final int contrastInk;
    private final int viewHeight;
    private final float dp;
    private final AudioManager audio;
    private final Runnable frame = this::invalidate;

    private boolean playing;
    private boolean loading;
    private boolean running;
    private boolean still;
    private boolean viewVisible = true;
    private float level;
    private float phase;
    private float orbitAngle;
    private float loadingAngle;
    private float loadingAlpha;
    private long lastFrame;
    private float volume = 0.6f;
    private long volumeAt;
    private float markProgress;
    private float press;
    private boolean touching;

    public WaveLines(Context context, int accent, int secondary, int page) {
        super(context);
        this.accent = accent != 0 ? accent : 0xFF4C7BFE;
        int sec = secondary != 0 ? secondary : RiSoundTheme.palette(context, "secondary");
        this.secondary = sec != 0 ? sec : this.accent;
        this.contrastInk = Colors.contrast(this.accent);
        this.dp = Dimens.dpExact(context, 1);
        this.viewHeight = Dimens.dp(context, 210);
        this.audio = context.getSystemService(AudioManager.class);

        for (int i = 0; i < RAYS; i++) {
            double rad = (2.0 * Math.PI * i) / RAYS;
            rayCos[i] = (float) Math.cos(rad);
            raySin[i] = (float) Math.sin(rad);
        }

        glowPaint.setStyle(Paint.Style.FILL);

        rayPaint.setStyle(Paint.Style.STROKE);
        rayPaint.setStrokeCap(Paint.Cap.ROUND);
        rayPaint.setStrokeWidth(2.6f * dp);

        orbitPaint.setStyle(Paint.Style.STROKE);
        orbitPaint.setStrokeWidth(1.2f * dp);

        orbitHighlightPaint.setStyle(Paint.Style.STROKE);
        orbitHighlightPaint.setStrokeCap(Paint.Cap.ROUND);
        orbitHighlightPaint.setStrokeWidth(2.2f * dp);

        loadingPaint.setStyle(Paint.Style.STROKE);
        loadingPaint.setStrokeCap(Paint.Cap.ROUND);
        loadingPaint.setStrokeWidth(2.6f * dp);
        loadingPaint.setColor(0xFFFFFFFF);

        shadowPaint.setStyle(Paint.Style.FILL);
        buttonBgPaint.setStyle(Paint.Style.FILL);
        buttonRimPaint.setStyle(Paint.Style.STROKE);
        buttonRimPaint.setStrokeWidth(1.2f * dp);

        markPaint.setStyle(Paint.Style.FILL);
        markPaint.setColor(contrastInk);

        setClickable(true);
        setFocusable(true);
    }

    public void setPlaying(boolean playing) {
        if (this.playing == playing) return;
        this.playing = playing;
        lastFrame = 0;
        scheduleNext();
    }

    public void setLoading(boolean loading) {
        if (this.loading == loading) return;
        this.loading = loading;
        lastFrame = 0;
        scheduleNext();
    }

    public void setRunning(boolean running) {
        if (this.running == running) return;
        this.running = running;
        lastFrame = 0;
        still = running && ThemeEffect.isStill(getContext());
        if (running && viewVisible) invalidate();
        else removeCallbacks(frame);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        float cx = w / 2f;
        float cy = h / 2f;
        float glowR = Math.min(w * 0.44f, 104f * dp);
        glowPaint.setShader(new RadialGradient(
                cx, cy, glowR,
                new int[]{
                        Colors.withAlpha(accent, 0x58),
                        Colors.withAlpha(secondary, 0x1E),
                        0x00000000
                },
                new float[]{0.22f, 0.60f, 1f},
                Shader.TileMode.CLAMP
        ));
        shadowPaint.setShader(new RadialGradient(
                cx, cy + 4f * dp, 40f * dp,
                new int[]{0x55000000, 0x00000000},
                new float[]{0.55f, 1f},
                Shader.TileMode.CLAMP
        ));
        float orbitR = 38.5f * dp;
        orbitRect.set(cx - orbitR, cy - orbitR, cx + orbitR, cy + orbitR);
        float loadR = 36f * dp;
        loadingRect.set(cx - loadR, cy - loadR, cx + loadR, cy + loadR);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateVisibility();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(frame);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        updateVisibility();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        updateVisibility();
    }

    private void updateVisibility() {
        boolean visible = isAttachedToWindow() && getWindowVisibility() == VISIBLE && isShown();
        if (viewVisible == visible) return;
        viewVisible = visible;
        if (!visible) {
            removeCallbacks(frame);
        } else if (running) {
            lastFrame = 0;
            invalidate();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), viewHeight);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            float reach = 42f * dp;
            touching = Math.hypot(event.getX() - getWidth() / 2f, event.getY() - getHeight() / 2f) <= reach;
        }
        if (!touching) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                press = 1f;
                animate().scaleX(0.94f).scaleY(0.94f).setDuration(85).start();
                invalidate();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                press = 0f;
                animate().scaleX(1f).scaleY(1f).setDuration(200).start();
                invalidate();
                break;
            default:
                break;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        return super.performClick();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float seconds = lastFrame == 0 ? 0f : Math.min(0.05f, (now - lastFrame) / 1000f);
        lastFrame = now;

        boolean animating = running && viewVisible && !still;
        if (animating) {
            float signal = AudioLevel.current();
            float vol = playing && signal < 0f ? Math.max(0.35f, getSystemVolume(now)) : 0f;
            level = WaveLevel.follow(level, WaveLevel.target(playing, signal, vol, now / 1000.0), seconds);
            if (!playing && level < 0.005f) level = 0f;
            if (playing || level > 0.005f) {
                phase += seconds * (playing ? (2.2f + level * 2.8f) : 1.0f);
                orbitAngle = (orbitAngle + seconds * (48f + level * 64f)) % 360f;
            }
        } else {
            level = playing ? 0.5f : 0f;
        }

        float markTarget = playing ? 1f : 0f;
        markProgress += (markTarget - markProgress) * Math.min(1f, seconds * 14f);
        if (!animating || Math.abs(markTarget - markProgress) < 0.005f) {
            markProgress = markTarget;
        }

        float loadTarget = loading ? 1f : 0f;
        loadingAlpha += (loadTarget - loadingAlpha) * Math.min(1f, seconds * 10f);
        if (!loading && loadingAlpha < 0.005f) loadingAlpha = 0f;
        if (loading || loadingAlpha > 0.005f) {
            loadingAngle = (loadingAngle + seconds * 270f) % 360f;
        }

        float width = getWidth();
        float height = getHeight();
        float cx = width / 2f;
        float cy = height / 2f;

        // 1. Ambient radial glow
        glowPaint.setAlpha(Math.round(255 * (0.30f + 0.60f * level + 0.10f * press)));
        canvas.drawCircle(cx, cy, Math.min(width * 0.44f, 104f * dp), glowPaint);

        // 2. 48 radial audio-reactive petals
        float baseR = 44f * dp;
        float lerp = animating ? Math.min(1f, seconds * 12f) : 1f;
        for (int i = 0; i < RAYS; i++) {
            float target = 0f;
            if (playing || level > 0.005f) {
                float h1 = (float) Math.sin(i * 0.26f + phase * 1.4f);
                float h2 = (float) Math.cos(i * 0.52f - phase * 0.9f);
                float h3 = (float) Math.sin(i * 0.91f + phase * 2.1f);
                float wave = 0.5f + 0.5f * (0.50f * h1 + 0.32f * h2 + 0.18f * h3);
                target = Math.max(0.08f, wave * (0.28f + 0.72f * level));
            }
            rayCurrent[i] += (target - rayCurrent[i]) * lerp;
            if (!playing && rayCurrent[i] < 0.005f) rayCurrent[i] = 0f;

            float len = (3.5f + 34f * rayCurrent[i]) * dp;
            int rayAlpha = Math.round(255 * (0.20f + 0.72f * rayCurrent[i]));
            rayPaint.setColor(Colors.withAlpha(i % 2 == 0 ? accent : secondary, rayAlpha));
            float x1 = cx + rayCos[i] * baseR;
            float y1 = cy + raySin[i] * baseR;
            float x2 = cx + rayCos[i] * (baseR + len);
            float y2 = cy + raySin[i] * (baseR + len);
            canvas.drawLine(x1, y1, x2, y2, rayPaint);
        }

        // 3. Rotating inner orbital ring + highlight
        orbitPaint.setColor(Colors.withAlpha(accent, playing ? 0x44 : 0x26));
        canvas.drawCircle(cx, cy, 38.5f * dp, orbitPaint);
        if (playing || level > 0.01f) {
            orbitHighlightPaint.setColor(Colors.withAlpha(0xFFFFFFFF, Math.round(255 * (0.35f + 0.45f * level))));
            canvas.drawArc(orbitRect, orbitAngle, 58f, false, orbitHighlightPaint);
        }

        // 4. Volumetric 66dp Play/Pause button + loading arc
        drawCenterButton(canvas, cx, cy);

        scheduleNext();
    }

    private void drawCenterButton(Canvas canvas, float cx, float cy) {
        float radius = 33f * dp;

        canvas.drawCircle(cx, cy + 4f * dp, 40f * dp, shadowPaint);

        int bgColor = Colors.blend(accent, 0xFFFFFFFF, 0.12f * press + 0.08f * level) | 0xFF000000;
        buttonBgPaint.setColor(bgColor);
        canvas.drawCircle(cx, cy, radius, buttonBgPaint);

        buttonRimPaint.setColor(0x38FFFFFF);
        canvas.drawCircle(cx, cy, radius - 0.6f * dp, buttonRimPaint);

        if (loadingAlpha > 0.005f) {
            loadingPaint.setAlpha(Math.round(255 * loadingAlpha));
            float sweep = 95f + 45f * (float) Math.sin(Math.toRadians(loadingAngle * 1.5));
            canvas.drawArc(loadingRect, loadingAngle, sweep, false, loadingPaint);
        }

        float size = 12.5f * dp;
        float t = markProgress;
        if (t < 0.5f) {
            float scale = 1f - t * 2f;
            float shift = size * 0.18f;
            trianglePath.reset();
            trianglePath.moveTo(cx - size * 0.72f + shift, cy - size);
            trianglePath.lineTo(cx + size * Math.max(0.05f, scale) + shift, cy);
            trianglePath.lineTo(cx - size * 0.72f + shift, cy + size);
            trianglePath.close();
            markPaint.setAlpha(Math.round(255 * scale));
            canvas.drawPath(trianglePath, markPaint);
        } else {
            float grow = (t - 0.5f) * 2f;
            float bar = size * 0.40f;
            float gap = size * 0.28f;
            float round = bar / 2f;
            markPaint.setAlpha(Math.round(255 * grow));
            canvas.drawRoundRect(cx - gap - bar, cy - size * grow, cx - gap, cy + size * grow, round, round, markPaint);
            canvas.drawRoundRect(cx + gap, cy - size * grow, cx + gap + bar, cy + size * grow, round, round, markPaint);
        }
        markPaint.setAlpha(255);
    }

    private float getSystemVolume(long now) {
        if (audio == null) return 0.6f;
        if (volumeAt != 0 && now - volumeAt < VOLUME_EVERY_MS) return volume;
        volumeAt = now;
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        volume = max <= 0 ? 0.6f : audio.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) max;
        return volume;
    }

    private void scheduleNext() {
        removeCallbacks(frame);
        if (!running || !viewVisible || still) return;
        boolean raysMoving = false;
        for (int i = 0; i < RAYS; i++) {
            if (rayCurrent[i] > 0.005f) {
                raysMoving = true;
                break;
            }
        }
        boolean moving = playing
                || loading
                || loadingAlpha > 0.005f
                || level > 0.005f
                || raysMoving
                || Math.abs(markProgress - (playing ? 1f : 0f)) > 0.005f;
        if (moving) postInvalidateOnAnimation();
    }
}
