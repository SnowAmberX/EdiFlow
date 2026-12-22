package dev.originear;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Monochrome controls in a 32-unit grid. */
final class Symbol extends View {
    static final int OFF = 6, HEAR = 5, ANC = 1, GAME_OFF = 10, GAME_ON = 11, REFRESH = 12;
    private final int kind;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape = new Path();
    private final DashPathEffect dots = new DashPathEffect(new float[]{1.5f, 3.7f}, 0);
    Symbol(Context context, int kind) {
        super(context);
        this.kind = kind;
        pen.setColor(0xFFFFFFFF);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setStrokeWidth(2);
        if (kind == REFRESH) {
            pen.setStrokeWidth(2.65f);
            shape.moveTo(19.1f, 11.9f);
            shape.quadTo(17.5f, 11.7f, 18.6f, 10.5f);
            shape.lineTo(24.6f, 4.5f);
            shape.quadTo(25.8f, 3.3f, 26, 5);
            shape.lineTo(26.7f, 11.6f);
            shape.quadTo(26.85f, 12.9f, 25.5f, 12.7f);
            shape.close();
            return;
        }
        if (kind != GAME_ON && kind != GAME_OFF) return;
        shape.moveTo(16, 9);
        shape.cubicTo(8, 7, 6, 7, 3.5f, 19);
        shape.cubicTo(2, 27, 6, 28, 11, 22);
        shape.lineTo(21, 22);
        shape.cubicTo(26, 28, 30, 27, 28.5f, 19);
        shape.cubicTo(26, 7, 24, 7, 16, 9);
        shape.close();
    }

    @Override protected void onDraw(Canvas c) {
        c.scale(getWidth()/32f, getHeight()/32f);
        pen.setStyle(Paint.Style.STROKE);
        if (kind == REFRESH) {
            c.drawArc(5.3f, 5.3f, 26.7f, 26.7f, 12, 300, false, pen);
            pen.setStyle(Paint.Style.FILL);
            c.drawPath(shape, pen);
        } else if (kind == GAME_ON || kind == GAME_OFF) {
            c.drawPath(shape, pen);
            c.drawLine(8, 15, 13, 15, pen);
            c.drawLine(10.5f, 12.5f, 10.5f, 17.5f, pen);
            pen.setStyle(Paint.Style.FILL);
            c.drawCircle(22.5f, 13.5f, 1.35f, pen);
            c.drawCircle(19.5f, 16.5f, 1.35f, pen);
        } else {
            if (kind == HEAR) pen.setPathEffect(dots);
            c.drawArc(5, 3, 27, 25, 132, 276, false, pen);
            pen.setPathEffect(null);
            pen.setStyle(Paint.Style.FILL);
            c.drawCircle(16, 14, 5.8f, pen);
            c.drawArc(6, 20, 26, 37, 180, 180, true, pen);
        }
        if (kind == OFF || kind == GAME_OFF) {
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(2.7f);
            c.drawLine(3.5f, 4, 28.5f, 29, pen);
            pen.setStrokeWidth(2);
        }
    }
}
