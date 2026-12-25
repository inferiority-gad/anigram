package org.telegram.messenger;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Compact Anigram verification badge with a shield silhouette and orbit/star mark. */
public final class AnigramBadgeDrawable extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int role;
    public AnigramBadgeDrawable(int role) { this.role = role; paint.setStyle(Paint.Style.FILL); }
    @Override public void draw(Canvas canvas) {
        Rect b=getBounds(); float w=b.width(), h=b.height();
        if(w<=0||h<=0)return;
        canvas.save(); canvas.translate(b.left,b.top); canvas.scale(w/24f,h/24f);
        int accent=role==3?Color.rgb(0,152,234):role==2?Color.rgb(38,190,135):role==1?Color.rgb(45,135,255):Color.rgb(145,82,255);
        Path shield=new Path(); shield.moveTo(12,1); shield.cubicTo(15,2,19,2,22,4); shield.lineTo(21,13); shield.cubicTo(20,18,16,21,12,23); shield.cubicTo(8,21,4,18,3,13); shield.lineTo(2,4); shield.cubicTo(5,2,9,2,12,1); shield.close();
        paint.setColor(accent); canvas.drawPath(shield,paint);
        paint.setColor(Color.WHITE); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.7f); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND);
        Path orbit=new Path(); orbit.moveTo(5.5f,14.5f); orbit.cubicTo(7,6,17,5,18.5f,11); canvas.drawPath(orbit,paint);
        Path letter=new Path(); letter.moveTo(7.5f,17); letter.lineTo(12,7); letter.lineTo(16.5f,17); letter.moveTo(9.4f,13); letter.lineTo(14.6f,13); canvas.drawPath(letter,paint);
        paint.setStyle(Paint.Style.FILL); canvas.drawCircle(18.2f,6.3f,1.5f,paint); canvas.drawCircle(5.2f,7.3f,.7f,paint); canvas.drawCircle(18.5f,17.5f,.65f,paint);
        canvas.restore();
    }
    @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
    @Override public void setColorFilter(android.graphics.ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}