package com.risound.extension.ui.theme.effect;

import static com.risound.extension.ui.theme.effect.Keyframes.progress;
import static com.risound.extension.ui.theme.effect.Keyframes.pulse;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;

import com.risound.extension.ui.theme.CustomTheme;

/**
 * Customizable particle scene supporting shapes (circles, stars, snowflakes, sparks, notes, vinyl),
 * adjustable density, speed, trajectory (up, down, chaotic, spiral), size, and opacity.
 */
public final class CustomParticleScene implements EffectScene {
    private static final class Particle {
        float x, y, size, duration, delay, dx, dy, rotSpeed;
        int color;
    }

    private final EffectBrush brush;
    private final String shape;
    private final String trajectory;
    private final float speed;
    private final float sizeScale;
    private final float opacityScale;
    private final int customColor;
    private final Particle[] particles;
    private final Path shapePath = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public CustomParticleScene(EffectBrush brush, CustomTheme theme) {
        this.brush = brush;
        this.shape = theme != null && theme.particleShape != null ? theme.particleShape : CustomTheme.SHAPE_SPARKS;
        this.trajectory = theme != null && theme.particleTrajectory != null ? theme.particleTrajectory : CustomTheme.TRAJECTORY_UP;
        this.speed = theme != null && theme.particleSpeed > 0 ? theme.particleSpeed : 1.0f;
        this.sizeScale = theme != null && theme.particleSize > 0 ? theme.particleSize / 100f : 1.0f;
        this.opacityScale = theme != null && theme.particleOpacity > 0 ? theme.particleOpacity / 100f : 0.8f;

        int parsedColor = 0;
        if (theme != null && theme.particleColor != null && !theme.particleColor.isEmpty()) {
            try {
                parsedColor = Color.parseColor(theme.particleColor);
            } catch (Throwable ignored) {
            }
        }
        this.customColor = parsedColor;

        ParticleRandom random = new ParticleRandom();
        float density = theme != null && theme.particleDensity > 0 ? theme.particleDensity / 100f : 1.0f;
        int baseCount = CustomTheme.SHAPE_VINYL.equals(shape) ? 8 : 22;
        int count = Particles.count(baseCount, density);
        particles = new Particle[count];

        for (int i = 0; i < particles.length; i++) {
            Particle p = particles[i] = new Particle();
            p.x = random.next();
            p.y = random.next();
            p.size = (3f + random.next() * 5f) * sizeScale;
            float baseDuration = (5f + random.next() * 6f) / Math.max(0.2f, speed);
            p.duration = baseDuration;
            p.delay = -random.next() * p.duration;
            p.dx = random.next() * 50f - 25f;
            p.dy = random.next() * 50f - 25f;
            p.rotSpeed = random.next() * 120f - 60f;
            p.color = customColor != 0 ? customColor : brush.accent;
        }
    }

    @Override
    public void layout(Rect bounds) {
    }

    @Override
    public void draw(Canvas canvas, float time, float w, float h) {
        float dp = brush.dp;
        for (Particle p : particles) {
            float t = progress(time, p.duration, p.delay);
            if (t < 0) continue;

            float opacity = (t < 0.15f ? t / 0.15f : 1f - (t - 0.15f) / 0.85f) * opacityScale;
            float x, y;

            switch (trajectory) {
                case CustomTheme.TRAJECTORY_DOWN:
                    x = (p.x * w + p.dx * dp * t) % w;
                    y = (p.y * h + h * t) % h;
                    break;
                case CustomTheme.TRAJECTORY_CHAOTIC:
                    float wave = (float) Math.sin(t * Math.PI * 2 + p.dx);
                    x = (p.x * w + wave * 40f * dp) % w;
                    y = (p.y * h + (float) Math.cos(t * Math.PI * 2 + p.dy) * 40f * dp) % h;
                    break;
                case CustomTheme.TRAJECTORY_SPIRAL:
                    float angle = t * (float) Math.PI * 4;
                    float radius = 30f * dp * (1f + (float) Math.sin(t * Math.PI));
                    x = (p.x * w + (float) Math.cos(angle) * radius) % w;
                    y = (h - (t * (h + 40f * dp))) % h;
                    break;
                case CustomTheme.TRAJECTORY_UP:
                default:
                    x = (p.x * w + p.dx * dp * t) % w;
                    y = h + 10f * dp - (h + 40f * dp) * t;
                    break;
            }

            if (x < 0) x += w;
            if (y < 0) y += h;

            drawParticle(canvas, x, y, p, t, dp, opacity);
        }
    }

    private void drawParticle(Canvas canvas, float x, float y, Particle p, float t, float dp, float opacity) {
        int color = p.color;
        float r = p.size * dp / 2f;

        switch (shape) {
            case CustomTheme.SHAPE_STARS:
                drawStar(canvas, x, y, r, color, opacity);
                break;
            case CustomTheme.SHAPE_SNOW:
                drawSnowflake(canvas, x, y, r, color, opacity);
                break;
            case CustomTheme.SHAPE_NOTES:
                drawNote(canvas, x, y, r, color, opacity);
                break;
            case CustomTheme.SHAPE_VINYL:
                drawVinyl(canvas, x, y, r * 1.8f, color, opacity, t * p.rotSpeed);
                break;
            case CustomTheme.SHAPE_SPARKS:
                brush.halo(canvas, x, y, r + 4f * dp, color, opacity * 0.7f);
                brush.circle(canvas, x, y, r, color, opacity);
                break;
            case CustomTheme.SHAPE_CIRCLES:
            default:
                brush.circle(canvas, x, y, r, color, opacity);
                break;
        }
    }

    private void drawStar(Canvas canvas, float cx, float cy, float r, int color, float opacity) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(brush.tint(color));
        paint.setAlpha(brush.paintAlpha(opacity));
        shapePath.reset();
        shapePath.moveTo(cx, cy - r);
        shapePath.lineTo(cx + r * 0.35f, cy - r * 0.35f);
        shapePath.lineTo(cx + r, cy);
        shapePath.lineTo(cx + r * 0.35f, cy + r * 0.35f);
        shapePath.lineTo(cx, cy + r);
        shapePath.lineTo(cx - r * 0.35f, cy + r * 0.35f);
        shapePath.lineTo(cx - r, cy);
        shapePath.lineTo(cx - r * 0.35f, cy - r * 0.35f);
        shapePath.close();
        canvas.drawPath(shapePath, paint);
    }

    private void drawSnowflake(Canvas canvas, float cx, float cy, float r, int color, float opacity) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, r * 0.25f));
        paint.setColor(brush.tint(color));
        paint.setAlpha(brush.paintAlpha(opacity));
        for (int i = 0; i < 3; i++) {
            float angle = (float) (i * Math.PI / 3);
            float dx = (float) Math.cos(angle) * r;
            float dy = (float) Math.sin(angle) * r;
            canvas.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, paint);
        }
    }

    private void drawNote(Canvas canvas, float cx, float cy, float r, int color, float opacity) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(brush.tint(color));
        paint.setAlpha(brush.paintAlpha(opacity));
        canvas.drawOval(cx - r, cy + r * 0.2f, cx, cy + r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.2f, r * 0.22f));
        canvas.drawLine(cx, cy + r * 0.4f, cx, cy - r, paint);
        canvas.drawLine(cx, cy - r, cx + r * 0.5f, cy - r * 0.8f, paint);
    }

    private void drawVinyl(Canvas canvas, float cx, float cy, float r, int color, float opacity, float rotation) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF161616);
        paint.setAlpha(brush.paintAlpha(opacity));
        canvas.drawCircle(cx, cy, r, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(0.8f, r * 0.08f));
        paint.setColor(0x44FFFFFF);
        paint.setAlpha(brush.paintAlpha(opacity * 0.5f));
        canvas.drawCircle(cx, cy, r * 0.7f, paint);
        canvas.drawCircle(cx, cy, r * 0.45f, paint);

        // Center label in accent color
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(brush.tint(color));
        paint.setAlpha(brush.paintAlpha(opacity));
        canvas.drawCircle(cx, cy, r * 0.28f, paint);

        // Center spindle hole
        paint.setColor(0xFF000000);
        canvas.drawCircle(cx, cy, r * 0.08f, paint);
    }
}
