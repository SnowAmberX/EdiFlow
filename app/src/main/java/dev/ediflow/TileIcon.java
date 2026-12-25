package dev.ediflow;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;

final class TileIcon {
    private static final int SIZE = 154;
    private static final int VIEWPORT = 24;
    private static final float METER_TOP = 19.96f;
    private static final float METER_BOTTOM = 22.76f;
    private static final float METER_RADIUS = 1.4f;
    private static final int TRACK_ALPHA = 71;
    private final Paint meterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable earbuds;
    private Icon offline, unknown, battery;
    private int renderedPercent = -1;

    TileIcon(Context context) {
        earbuds = context.getDrawable(R.drawable.tile_earbuds).mutate();
        earbuds.setBounds(0, 0, VIEWPORT, VIEWPORT);
        meterPaint.setColor(Color.WHITE);
    }

    Icon image(boolean connected, int percent) {
        if (TilePresentation.showsBatteryMeter(connected, percent)) {
            if (battery == null || renderedPercent != percent) {
                battery = render(true, percent);
                renderedPercent = percent;
            }
            return battery;
        }
        if (connected) {
            if (unknown == null) unknown = render(true, -1);
            return unknown;
        }
        if (offline == null) offline = render(false, -1);
        return offline;
    }

    private Icon render(boolean connected, int percent) {
        Bitmap bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float scale = SIZE / (float) VIEWPORT;
        canvas.scale(scale, scale);
        earbuds.setAlpha(connected ? 255 : 168);
        if (percent > 0) {
            canvas.save();
            canvas.translate(12f, 9.91f);
            canvas.scale(.875f, .875f);
            canvas.translate(-12f, -12f);
            earbuds.draw(canvas);
            canvas.restore();
            drawMeter(canvas, percent);
        } else {
            earbuds.draw(canvas);
        }
        return Icon.createWithBitmap(bitmap);
    }

    private void drawMeter(Canvas canvas, int percent) {
        float left = TilePresentation.METER_LEFT;
        float right = left + TilePresentation.METER_WIDTH;
        meterPaint.setAlpha(percent == 100 ? 255 : TRACK_ALPHA);
        canvas.drawRoundRect(left, METER_TOP, right, METER_BOTTOM, METER_RADIUS, METER_RADIUS, meterPaint);
        if (percent == 100) return;

        float center = TilePresentation.meterSeamCenter(percent);
        float halfCut = TilePresentation.meterSeamHalfCut(percent);
        Path fill = new Path();
        fill.moveTo(left, METER_TOP);
        fill.lineTo(center + halfCut, METER_TOP);
        fill.lineTo(center - halfCut, METER_BOTTOM);
        fill.lineTo(left, METER_BOTTOM);
        fill.close();

        Path track = new Path();
        track.addRoundRect(left, METER_TOP, right, METER_BOTTOM, METER_RADIUS, METER_RADIUS, Path.Direction.CW);
        if (fill.op(track, Path.Op.INTERSECT)) {
            meterPaint.setAlpha(255);
            canvas.drawPath(fill, meterPaint);
        }
    }
}
