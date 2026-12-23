package dev.ediflow;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;

final class TileIcon {
    private static final int SIZE = 154;
    private static final float CENTER = 77f;
    private static final float RADIUS = 70f;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable earbuds;
    private Icon offline, unknown, battery;
    private int renderedPercent = -1;

    TileIcon(Context context) {
        earbuds = context.getDrawable(R.drawable.tile_earbuds).mutate();
        earbuds.setBounds(0, 0, SIZE, SIZE);
        stroke.setColor(Color.WHITE);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(14f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
    }

    Icon image(boolean connected, int percent) {
        if (!connected) {
            if (offline == null) offline = render(false, -1);
            return offline;
        }
        if (percent <= 0 || percent > 100) {
            if (unknown == null) unknown = render(true, -1);
            return unknown;
        }
        if (battery == null || renderedPercent != percent) {
            battery = render(true, percent);
            renderedPercent = percent;
        }
        return battery;
    }

    private Icon render(boolean connected, int percent) {
        Bitmap bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        stroke.setAlpha(64);
        canvas.drawCircle(CENTER, CENTER, RADIUS, stroke);
        if (connected && percent > 0) {
            stroke.setAlpha(255);
            if (percent == 100) {
                canvas.drawCircle(CENTER, CENTER, RADIUS, stroke);
            } else {
                canvas.drawArc(CENTER - RADIUS, CENTER - RADIUS, CENTER + RADIUS,
                        CENTER + RADIUS, -90f, percent * 3.6f, false, stroke);
            }
        }
        earbuds.setAlpha(connected ? 255 : 168);
        earbuds.draw(canvas);
        canvas.save();
        canvas.translate(SIZE, 0f);
        canvas.scale(-1f, 1f);
        earbuds.draw(canvas);
        canvas.restore();
        return Icon.createWithBitmap(bitmap);
    }
}
