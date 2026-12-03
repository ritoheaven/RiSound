package com.risound.extension.ui.settings;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/**
 * Clean RiSound calligraphic logo mark drawn on a transparent background.
 */
public final class LogoMark extends Drawable {
    private static final float GRID = 108f;
    private static final Path LOGO_PATH = buildLogoPath();

    private final Paint paint = fillPaint();

    LogoMark(LogoColors colors) {
        paint.setColor(colors.accent != 0 ? colors.accent : colors.letter);
    }

    public LogoMark(int color) {
        paint.setColor(color != 0 ? color : 0xFFFFFFFF);
    }

    public static void drawLogo(Canvas canvas, float cx, float cy, float size, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color != 0 ? color : 0xFFFFFFFF);
        float scale = size / GRID;
        int save = canvas.save();
        canvas.translate(cx - GRID * scale / 2, cy - GRID * scale / 2);
        canvas.scale(scale, scale);
        canvas.drawPath(LOGO_PATH, p);
        canvas.restoreToCount(save);
    }

    private static Paint fillPaint() {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        return p;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        float scale = Math.min(bounds.width(), bounds.height()) / GRID;
        int save = canvas.save();
        canvas.translate(bounds.exactCenterX() - GRID * scale / 2, bounds.exactCenterY() - GRID * scale / 2);
        canvas.scale(scale, scale);
        canvas.drawPath(LOGO_PATH, paint);
        canvas.restoreToCount(save);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    private static Path buildLogoPath() {
        Path p = new Path();
        p.setFillType(Path.FillType.EVEN_ODD);
        p.moveTo(50.2f, 17.1f);
        p.lineTo(56.0f, 17.1f);
        p.lineTo(56.3f, 17.4f);
        p.lineTo(56.0f, 17.8f);
        p.lineTo(51.4f, 18.1f);
        p.lineTo(46.3f, 19.2f);
        p.lineTo(42.9f, 20.3f);
        p.lineTo(37.5f, 22.7f);
        p.lineTo(33.3f, 25.2f);
        p.lineTo(30.1f, 27.8f);
        p.lineTo(26.7f, 31.3f);
        p.lineTo(23.6f, 35.6f);
        p.lineTo(21.7f, 39.3f);
        p.lineTo(20.8f, 42.3f);
        p.lineTo(20.3f, 45.6f);
        p.lineTo(20.3f, 48.5f);
        p.lineTo(21.3f, 54.9f);
        p.lineTo(22.1f, 57.2f);
        p.lineTo(23.8f, 59.9f);
        p.lineTo(26.5f, 62.2f);
        p.lineTo(29.0f, 62.5f);
        p.lineTo(30.5f, 61.4f);
        p.lineTo(30.9f, 60.3f);
        p.lineTo(30.8f, 59.3f);
        p.lineTo(31.2f, 59.0f);
        p.lineTo(33.1f, 60.8f);
        p.lineTo(33.6f, 62.0f);
        p.lineTo(33.9f, 62.0f);
        p.lineTo(40.0f, 37.7f);
        p.lineTo(40.9f, 33.3f);
        p.lineTo(40.9f, 31.2f);
        p.lineTo(40.2f, 30.5f);
        p.lineTo(38.3f, 30.4f);
        p.lineTo(35.8f, 32.3f);
        p.lineTo(31.7f, 36.3f);
        p.lineTo(29.0f, 40.5f);
        p.lineTo(27.4f, 44.6f);
        p.lineTo(26.7f, 48.1f);
        p.lineTo(26.7f, 52.1f);
        p.lineTo(27.8f, 55.1f);
        p.lineTo(27.7f, 55.5f);
        p.lineTo(26.7f, 54.8f);
        p.lineTo(25.5f, 53.2f);
        p.lineTo(24.2f, 50.0f);
        p.lineTo(23.9f, 46.7f);
        p.lineTo(24.4f, 42.4f);
        p.lineTo(26.2f, 37.9f);
        p.lineTo(27.8f, 35.4f);
        p.lineTo(30.2f, 32.4f);
        p.lineTo(35.6f, 27.8f);
        p.lineTo(42.4f, 24.0f);
        p.lineTo(48.2f, 21.9f);
        p.lineTo(52.1f, 21.1f);
        p.lineTo(58.2f, 20.9f);
        p.lineTo(63.0f, 22.0f);
        p.lineTo(66.3f, 23.9f);
        p.lineTo(68.0f, 25.7f);
        p.lineTo(69.4f, 27.9f);
        p.lineTo(69.9f, 29.6f);
        p.lineTo(70.2f, 32.0f);
        p.lineTo(69.9f, 35.4f);
        p.lineTo(69.4f, 37.4f);
        p.lineTo(68.0f, 40.2f);
        p.lineTo(66.6f, 42.3f);
        p.lineTo(64.7f, 44.1f);
        p.lineTo(62.0f, 46.0f);
        p.lineTo(59.1f, 47.3f);
        p.lineTo(55.5f, 47.9f);
        p.lineTo(52.8f, 47.9f);
        p.lineTo(49.7f, 47.4f);
        p.lineTo(54.1f, 29.4f);
        p.lineTo(57.5f, 28.6f);
        p.lineTo(57.9f, 28.6f);
        p.lineTo(57.9f, 29.2f);
        p.lineTo(53.2f, 46.7f);
        p.lineTo(53.2f, 47.1f);
        p.lineTo(53.9f, 47.1f);
        p.lineTo(56.7f, 46.2f);
        p.lineTo(59.4f, 44.6f);
        p.lineTo(62.5f, 41.6f);
        p.lineTo(63.9f, 39.7f);
        p.lineTo(64.8f, 37.8f);
        p.lineTo(65.7f, 34.2f);
        p.lineTo(65.7f, 30.4f);
        p.lineTo(65.3f, 28.6f);
        p.lineTo(64.5f, 26.9f);
        p.lineTo(62.6f, 24.6f);
        p.lineTo(60.3f, 24.2f);
        p.lineTo(56.3f, 24.2f);
        p.lineTo(52.0f, 24.7f);
        p.lineTo(45.8f, 26.6f);
        p.lineTo(51.4f, 25.5f);
        p.lineTo(51.0f, 27.0f);
        p.lineTo(46.7f, 27.7f);
        p.lineTo(42.8f, 27.8f);
        p.lineTo(42.1f, 30.2f);
        p.lineTo(44.7f, 30.5f);
        p.lineTo(45.4f, 31.6f);
        p.lineTo(45.4f, 32.8f);
        p.lineTo(36.6f, 68.7f);
        p.lineTo(35.4f, 72.4f);
        p.lineTo(34.0f, 74.8f);
        p.lineTo(32.4f, 76.5f);
        p.lineTo(29.7f, 77.9f);
        p.lineTo(25.0f, 79.2f);
        p.lineTo(24.3f, 81.4f);
        p.lineTo(20.0f, 82.1f);
        p.lineTo(20.0f, 81.3f);
        p.lineTo(20.7f, 78.8f);
        p.lineTo(26.5f, 77.1f);
        p.lineTo(29.0f, 75.3f);
        p.lineTo(30.8f, 72.6f);
        p.lineTo(32.0f, 69.0f);
        p.close();
        p.moveTo(50.2f, 17.1f);
        p.lineTo(44.0f, 18.1f);
        p.lineTo(39.0f, 19.6f);
        p.lineTo(32.5f, 22.5f);
        p.lineTo(29.0f, 24.7f);
        p.lineTo(24.8f, 28.1f);
        p.lineTo(22.1f, 31.1f);
        p.lineTo(19.7f, 34.7f);
        p.lineTo(17.6f, 39.4f);
        p.lineTo(16.6f, 42.8f);
        p.lineTo(16.1f, 46.4f);
        p.lineTo(16.2f, 52.0f);
        p.lineTo(17.6f, 57.0f);
        p.lineTo(19.3f, 60.1f);
        p.lineTo(21.2f, 62.0f);
        p.lineTo(23.5f, 62.9f);
        p.lineTo(25.5f, 62.6f);
        p.lineTo(27.1f, 64.7f);
        p.lineTo(29.4f, 65.9f);
        p.lineTo(31.3f, 66.0f);
        p.lineTo(32.9f, 65.2f);
        p.lineTo(32.0f, 68.9f);
        p.close();
        p.moveTo(77.8f, 25.7f);
        p.lineTo(78.2f, 25.7f);
        p.lineTo(80.1f, 27.9f);
        p.lineTo(80.9f, 29.6f);
        p.lineTo(81.7f, 32.8f);
        p.lineTo(81.5f, 37.0f);
        p.lineTo(79.9f, 41.7f);
        p.lineTo(76.3f, 46.6f);
        p.lineTo(72.6f, 49.5f);
        p.lineTo(66.4f, 52.5f);
        p.lineTo(61.0f, 53.7f);
        p.lineTo(64.0f, 60.1f);
        p.lineTo(68.3f, 72.9f);
        p.lineTo(70.7f, 79.1f);
        p.lineTo(75.9f, 89.1f);
        p.lineTo(75.3f, 89.0f);
        p.lineTo(74.5f, 88.0f);
        p.lineTo(71.3f, 83.0f);
        p.lineTo(67.6f, 75.3f);
        p.lineTo(65.3f, 69.0f);
        p.close();
        p.moveTo(77.8f, 25.7f);
        p.lineTo(79.0f, 30.0f);
        p.lineTo(78.8f, 33.9f);
        p.lineTo(77.9f, 37.1f);
        p.lineTo(75.2f, 41.6f);
        p.lineTo(71.7f, 45.1f);
        p.lineTo(68.7f, 47.1f);
        p.lineTo(64.9f, 48.9f);
        p.lineTo(58.2f, 50.6f);
        p.lineTo(61.7f, 58.3f);
        p.lineTo(65.3f, 68.9f);
        p.close();
        p.moveTo(49.3f, 50.5f);
        p.lineTo(51.4f, 50.5f);
        p.lineTo(52.0f, 50.8f);
        p.lineTo(58.1f, 70.6f);
        p.lineTo(62.0f, 79.2f);
        p.lineTo(66.8f, 86.7f);
        p.lineTo(72.2f, 92.2f);
        p.lineTo(75.5f, 94.4f);
        p.lineTo(78.8f, 95.9f);
        p.lineTo(82.9f, 96.8f);
        p.lineTo(86.4f, 96.9f);
        p.lineTo(90.7f, 96.1f);
        p.lineTo(94.2f, 94.2f);
        p.lineTo(96.3f, 92.3f);
        p.lineTo(97.2f, 91.0f);
        p.lineTo(98.3f, 87.6f);
        p.lineTo(99.9f, 88.4f);
        p.lineTo(100.6f, 89.5f);
        p.lineTo(100.8f, 91.0f);
        p.lineTo(100.4f, 93.0f);
        p.lineTo(99.2f, 95.2f);
        p.lineTo(96.1f, 98.0f);
        p.lineTo(93.3f, 99.4f);
        p.lineTo(90.3f, 100.0f);
        p.lineTo(86.7f, 100.2f);
        p.lineTo(83.6f, 99.8f);
        p.lineTo(79.4f, 98.4f);
        p.lineTo(76.0f, 96.4f);
        p.lineTo(72.9f, 95.3f);
        p.lineTo(69.3f, 93.3f);
        p.lineTo(66.6f, 91.1f);
        p.lineTo(62.2f, 86.4f);
        p.lineTo(58.5f, 80.7f);
        p.lineTo(55.5f, 74.9f);
        p.lineTo(52.9f, 68.3f);
        p.lineTo(50.4f, 59.7f);
        p.lineTo(50.1f, 59.7f);
        p.lineTo(47.8f, 69.1f);
        p.close();
        p.moveTo(49.3f, 50.5f);
        p.lineTo(48.9f, 50.6f);
        p.lineTo(44.3f, 69.1f);
        p.close();
        p.moveTo(47.7f, 69.3f);
        p.lineTo(45.5f, 77.8f);
        p.lineTo(45.5f, 78.4f);
        p.lineTo(47.8f, 78.0f);
        p.lineTo(47.7f, 79.1f);
        p.lineTo(41.9f, 78.8f);
        p.lineTo(44.3f, 69.3f);
        p.close();
        p.moveTo(32.4f, 80.7f);
        p.lineTo(44.4f, 81.4f);
        p.lineTo(47.3f, 81.9f);
        p.lineTo(49.7f, 81.9f);
        p.lineTo(53.7f, 81.1f);
        p.lineTo(54.3f, 81.3f);
        p.lineTo(53.9f, 83.7f);
        p.lineTo(53.2f, 84.1f);
        p.lineTo(51.0f, 84.5f);
        p.lineTo(45.2f, 84.6f);
        p.lineTo(38.7f, 84.0f);
        p.lineTo(34.0f, 84.0f);
        p.lineTo(26.6f, 85.2f);
        p.lineTo(26.5f, 84.5f);
        p.lineTo(27.3f, 81.9f);
        p.lineTo(30.9f, 80.9f);
        p.lineTo(32.4f, 80.9f);
        p.close();
        p.moveTo(90.5f, 84.5f);
        p.lineTo(92.2f, 84.6f);
        p.lineTo(93.0f, 85.1f);
        p.lineTo(93.3f, 85.6f);
        p.lineTo(92.9f, 85.7f);
        p.lineTo(92.1f, 87.2f);
        p.lineTo(91.4f, 89.6f);
        p.lineTo(90.3f, 91.7f);
        p.lineTo(88.8f, 93.0f);
        p.lineTo(86.7f, 93.8f);
        p.lineTo(83.8f, 94.0f);
        p.lineTo(82.6f, 93.6f);
        p.lineTo(84.4f, 92.9f);
        p.lineTo(86.0f, 91.5f);
        p.lineTo(87.1f, 89.6f);
        p.lineTo(87.3f, 88.3f);
        p.lineTo(88.6f, 85.6f);
        p.lineTo(90.5f, 84.6f);
        p.close();
        return p;
    }
}
