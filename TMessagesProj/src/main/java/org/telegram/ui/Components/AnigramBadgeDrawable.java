package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/** Анимированный значок Anigram: щит с буквой A, блеск и искры. */
public class AnigramBadgeDrawable extends Drawable {

    public static final int DEVELOPER = 0, OFFICIAL = 1, TESTER = 2, SUPPORTER = 3, VERIFIED = 4, FOUNDER = 5, EARLY_SUPPORTER = 6, LOCAL_PREMIUM = 7;

    private static final int[][] COLORS = {
            {0xFFC084FC, 0xFF6D28D9},
            {0xFFA78BFA, 0xFF4F46E5},
            {0xFF5EEAD4, 0xFF0F766E},
            {0xFFF9A8D4, 0xFFBE185D},
            {0xFF86EFAC, 0xFF15803D},
            {0xFFFDE68A, 0xFFB45309},
            {0xFF67E8F9, 0xFF0E7490},
            {0xFFFDE68A, 0xFFB45309}
    };

    private final int size;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint letter = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shield = new Path();
    private final Path a = new Path();
    private final Path star = new Path();
    private final Matrix matrix = new Matrix();
    private final LinearGradient shineGradient;

    /** sizePx: AndroidUtilities.dp(24) в профиле, dp(18) в списках. */
    public AnigramBadgeDrawable(int role, int sizePx) {
        size = sizePx;
        int[] c = COLORS[role >= 0 && role < COLORS.length ? role : 0];
        fill.setShader(new LinearGradient(0, 0, 100, 100, c[0], c[1], Shader.TileMode.CLAMP));
        shineGradient = new LinearGradient(0, 0, 30, 12,
                new int[]{0x00FFFFFF, 0xAAFFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
        shine.setShader(shineGradient);

        letter.setColor(0xFFFFFFFF);
        letter.setStyle(Paint.Style.STROKE);
        letter.setStrokeWidth(10);
        letter.setStrokeCap(Paint.Cap.ROUND);
        letter.setStrokeJoin(Paint.Join.ROUND);
        spark.setColor(0xFFFFFFFF);

        shield.moveTo(50, 6);
        shield.quadTo(70, 16, 90, 18);
        shield.quadTo(92, 72, 50, 95);
        shield.quadTo(8, 72, 10, 18);
        shield.quadTo(30, 16, 50, 6);
        shield.close();

        a.moveTo(31, 68);
        a.lineTo(50, 30);
        a.lineTo(69, 68);
        a.moveTo(40, 55);
        a.lineTo(60, 55);
    }

    @Override
    public void draw(Canvas canvas) {
        long now = SystemClock.elapsedRealtime();
        canvas.save();
        canvas.translate(getBounds().left, getBounds().top);
        canvas.scale(getBounds().width() / 100f, getBounds().height() / 100f);

        canvas.drawPath(shield, fill);

        float t = (now % 2600) / 1000f; // блик проходит раз в 2,6 с
        if (t < 1f) {
            matrix.setTranslate(-40 + 160 * t, 0);
            shineGradient.setLocalMatrix(matrix);
            canvas.drawPath(shield, shine);
        }

        canvas.drawPath(a, letter);
        sparkle(canvas, 86, 14, 13, now, 0);
        sparkle(canvas, 12, 66, 9, now, 700);
        canvas.restore();

        invalidateSelf();
    }

    private void sparkle(Canvas canvas, float x, float y, float r, long now, int delay) {
        float k = (float) Math.abs(Math.sin((now + delay) / 450.0));
        float s = r * k;
        star.rewind();
        star.moveTo(x, y - s);
        star.quadTo(x, y, x + s, y);
        star.quadTo(x, y, x, y + s);
        star.quadTo(x, y, x - s, y);
        star.quadTo(x, y, x, y - s);
        canvas.drawPath(star, spark );
    }

    @Override
    public int getIntrinsicWidth() {
        return size;
    }

    @Override
    public int getIntrinsicHeight() {
        return size;
    }

    @Override
    public void setAlpha(int alpha) {
        fill.setAlpha(alpha);
        letter.setAlpha(alpha);
        spark.setAlpha(alpha);
        shine.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        // Цвета значка не перекрашиваются темой.
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}