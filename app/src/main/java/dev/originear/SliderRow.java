package dev.originear;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** Show a local drag preview. Only a release sends one command. */
final class SliderRow extends LinearLayout {
    interface Selection { void select(boolean ambient, int value); }
    Selection selection;
    private static final String[] ANC = {"深度","舒适","宽频","防风噪"};
    private static final String[] AMBIENT_DB = {"−3 dB","−2 dB","−1 dB","0 dB","+1 dB","+2 dB","+3 dB"};
    private static final int CONTOUR_STEPS = 160;
    private static final float[] CONTOUR = new float[CONTOUR_STEPS + 1];
    static {
        for (int i = 0; i <= CONTOUR_STEPS; i++) {
            CONTOUR[i] = (float) (.5 - .5 * Math.cos(Math.PI * i / CONTOUR_STEPS));
        }
    }
    private final Steps bar;
    private final TextView[] labels = new TextView[4];
    private boolean ambient, touching, cancelled;
    private int actual = -1;
    private int pending = -1;
    private int revision;

    SliderRow(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setPadding(dp(6),0,dp(6),dp(4));
        bar = new Steps(c);
        addView(bar, new LayoutParams(-1,dp(44)));
        LinearLayout captions = new LinearLayout(c);
        for (int i = 0; i < labels.length; i++) {
            TextView t = new Caption(c);
            t.setIncludeFontPadding(false);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(13);
            int index = i;
            t.setOnClickListener(v -> choose(ambient ? index * 3 : index));
            labels[i] = t;
            captions.addView(t, new LayoutParams(0,-2,1));
        }
        addView(captions);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar view) {}
            public void onProgressChanged(SeekBar view, int p, boolean fromUser) {
                if (fromUser && !touching) choose(p); // Keyboard or accessibility action.
            }
            public void onStopTrackingTouch(SeekBar view) {}
        });
    }

    // A caption can be rebound from an ANC preset to a dB endpoint during a press.
    private final class Caption extends TextView {
        private int pressedRevision;
        Caption(Context context) { super(context); }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) pressedRevision = revision;
            if (pressedRevision == revision) return super.onTouchEvent(event);
            MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.onTouchEvent(cancel);
            cancel.recycle();
            return true;
        }
    }

    void bind(int mode, int db, boolean idle) {
        boolean environment = mode == 5;
        boolean visible = mode >= 1 && mode <= 5;
        boolean sameMode = ambient == environment;
        setVisibility(visible ? VISIBLE : GONE);
        int next = environment ? (db >= -3 && db <= 3 ? db + 3 : -1) : mode - 1;
        boolean enabled = idle && next >= 0 && mode <= 5;
        if (touching && ambient == environment && actual == next && enabled) return;
        if (ambient != environment || actual != next || bar.isEnabled() != enabled) {
            revision++;
            for (TextView label : labels) label.cancelPendingInputEvents();
        }
        if (touching) cancelled = true;
        if (!sameMode || !visible || touching) bar.liquid.reset();
        if (idle || !sameMode || !visible || next < 0) pending = -1;
        ambient = environment;
        actual = next;
        bar.setMax(ambient ? 6 : 3);
        if (!sameMode) {
            // Centre the end captions on the first and last ticks, leaving 0 dB in the middle.
            alignEndpoint(labels[0], bar.getPaddingLeft());
            alignEndpoint(labels[2], bar.getPaddingRight());
        }
        bar.setContentDescription(ambient ? "环境声增益" : "降噪档位");
        bar.setEnabled(enabled);
        for (TextView t : labels) t.setEnabled(enabled);
        labels[1].setClickable(!ambient);
        labels[1].setEnabled(enabled && !ambient);
        labels[3].setVisibility(ambient ? GONE : VISIBLE);
        setAlpha(enabled ? 1f : .52f);
        restore(sameMode && visible);
    }

    private void alignEndpoint(TextView caption, int inset) {
        LayoutParams layout = (LayoutParams) caption.getLayoutParams();
        layout.width = ambient ? 2 * inset : 0;
        layout.weight = ambient ? 0f : 1f;
        caption.setLayoutParams(layout);
    }

    private void choose(int p) {
        choose(p, false);
    }

    private void choose(int p, boolean released) {
        if (!bar.isEnabled() || p == actual || selection == null) {
            restore(true, released);
            return;
        }
        pending = p;
        restore(true, released);
        selection.select(ambient, ambient ? p - 3 : p + 1);
        // An accepted operation publishes its busy state synchronously.
        if (pending >= 0 && bar.isEnabled()) {
            pending = -1;
            restore(true);
        }
    }

    private void restore(boolean animate) {
        restore(animate, false);
    }

    private void restore(boolean animate, boolean released) {
        int shown = pending >= 0 ? pending : actual;
        int step = Math.max(0, Math.min(shown, bar.getMax()));
        bar.setProgress(step);
        describe(shown);
        bar.moveDot(step / (float) bar.getMax(), animate && shown >= 0, released);
    }

    private void describe(int index) {
        String[] values = ambient ? AMBIENT_DB : ANC;
        for (int i = 0; i < labels.length; i++) {
            int step = ambient ? i * 3 : i;
            labels[i].setText(step < values.length ? values[step] : "");
            boolean selected = step < values.length && index == step;
            labels[i].setTextColor(selected ? 0xFFFFFFFF : 0xD0F6F6F6);
            labels[i].setSelected(selected);
        }
        bar.setStateDescription(index >= 0 && index < values.length ? values[index] : "未读取");
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private final class Steps extends SeekBar {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path droplet = new Path();
        private final SliderDroplet liquid = new SliderDroplet();
        private final float[] contourHeights = new float[CONTOUR_STEPS + 1];
        private final ValueAnimator motion = ValueAnimator.ofFloat(0f, 1f);
        private float dotPosition, destination, lift, pulse, from, initialLift;
        private long travel;
        private boolean pressing, selecting;
        private int pointerId;

        Steps(Context c) {
            super(c);
            setLayoutDirection(LAYOUT_DIRECTION_LTR);
            setThumb(null);
            setProgressDrawable(new ColorDrawable(0));
            setBackground(null);
            setPadding(dp(30), 0, dp(30), 0);
            motion.setInterpolator(new LinearInterpolator());
            motion.addUpdateListener(animation -> frame(animation.getAnimatedFraction()
                    * animation.getDuration()));
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                if (!isEnabled()) return false;
                touching = true;
                cancelled = false;
                pointerId = e.getPointerId(0);
                startPress();
                setPressed(true);
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            if (!touching) return false;
            if (action == MotionEvent.ACTION_CANCEL) {
                endTouch();
                liquid.reset();
                restore(true, true);
            } else if (action == MotionEvent.ACTION_POINTER_UP
                    && e.getPointerId(e.getActionIndex()) == pointerId) {
                cancelled = true;
                liquid.reset();
                restore(true, true);
            } else if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE
                    || action == MotionEvent.ACTION_UP) {
                int pointer = e.findPointerIndex(pointerId);
                if (!cancelled && pointer >= 0) preview(e.getX(pointer));
                if (action == MotionEvent.ACTION_UP) {
                    endTouch();
                    if (cancelled || pointer < 0) {
                        liquid.reset();
                        restore(true, true);
                    } else choose(getProgress(), true);
                }
            }
            return true;
        }

        private void preview(float x) {
            int width = getWidth() - getPaddingLeft() - getPaddingRight();
            if (width <= 0) return;
            float position = Math.max(0f, Math.min(1f, (x - getPaddingLeft()) / width));
            int step = Math.round(position * getMax());
            if (getProgress() != step) {
                setProgress(step);
                describe(step);
            }
            dotPosition = position;
            invalidate();
        }

        private void endTouch() {
            touching = false;
            setPressed(false);
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        }

        private boolean canAnimate() {
            return ValueAnimator.areAnimatorsEnabled() && isShown() && getWindowVisibility() == VISIBLE;
        }

        private void startPress() {
            motion.cancel();
            liquid.reset();
            pressing = true;
            initialLift = lift;
            pulse = 0f;
            if (canAnimate()) {
                motion.setDuration(110);
                motion.start();
            } else {
                lift = 0f;
            }
        }

        private void frame(float millis) {
            if (pressing) {
                lift = initialLift + (1f - initialLift) * SliderDroplet.smooth(millis / 110f);
            } else {
                float u = SliderDroplet.clamp(millis / travel);
                float v = SliderDroplet.clamp((millis - travel) / 180f);
                float remaining = 1f - u;
                float progress = selecting ? SliderDroplet.smooth(u)
                        : 1f - remaining * remaining * remaining;
                float distance = destination - from;
                float bounce = (float) Math.sin(v * Math.PI);
                float overshoot = Math.min(.04f / getMax(), Math.abs(distance) * .3f);
                dotPosition = SliderDroplet.clamp(from + distance * progress
                        + Math.signum(distance) * overshoot * bounce * (1f - v));
                lift = (initialLift + (1f - initialLift) * SliderDroplet.smooth(millis / 90f))
                        * (1f - SliderDroplet.smooth(v));
                pulse = bounce;
                if (v == 1f) {
                    dotPosition = destination;
                    lift = pulse = 0f;
                }
            }
            invalidate();
        }

        private void moveDot(float target, boolean animate, boolean released) {
            if (animate && !pressing && motion.isStarted() && destination == target) return;
            motion.cancel();
            destination = target;
            pressing = false;
            if (animate && canAnimate() && (dotPosition != target || lift > 0f)) {
                from = dotPosition;
                initialLift = lift;
                selecting = !released;
                travel = selecting ? Math.round(260 + 40 * Math.abs(target - from) * getMax()) : 145;
                motion.setDuration(travel + 180);
                motion.start();
            } else {
                dotPosition = target;
                lift = pulse = 0f;
                liquid.reset();
                invalidate();
            }
        }

        @Override public void onVisibilityAggregated(boolean visible) {
            super.onVisibilityAggregated(visible);
            if (!visible && motion != null) stopMotion();
        }

        @Override protected void onDetachedFromWindow() {
            stopMotion();
            super.onDetachedFromWindow();
        }

        private void stopMotion() {
            if (touching) {
                endTouch();
                restore(false);
            }
            motion.cancel();
            dotPosition = destination;
            pressing = false;
            lift = pulse = 0f;
            liquid.reset();
        }

        @Override protected synchronized void onDraw(Canvas canvas) {
            float start = getPaddingLeft(), end = getWidth() - getPaddingRight(), mid = getHeight()/2f;
            float density = getResources().getDisplayMetrics().density;
            float trackRadius = 10f * density, spacing = (end - start) / getMax();
            paint.setColor(0x24FFFFFF);
            canvas.drawRoundRect(start - trackRadius, mid - trackRadius, end + trackRadius,
                    mid + trackRadius, trackRadius, trackRadius, paint);
            paint.setColor(0xAAFFFFFF);
            for (int i = 0; i <= getMax(); i++) {
                canvas.drawCircle(start + spacing * i, mid, 3f * density, paint);
            }
            if (actual >= 0) {
                float x = start + (end - start) * dotPosition;
                int mark = Math.round(dotPosition * getMax());
                float nearest = start + spacing * mark;
                float radius = (11f + .8f * pulse) * density;
                paint.setColor(0xFF1689FF);
                drawDroplet(canvas, x, nearest, mid, mark, spacing, density, radius);
                paint.setColor(0xFFFFFFFF);
                canvas.drawCircle(x, mid, 3.5f * density, paint);
            }
        }

        private void drawDroplet(Canvas canvas, float x, float nearest, float y, int mark,
                                 float spacing, float density, float radius) {
            liquid.update(mark, nearest - x, spacing, density, radius, lift);
            if (!liquid.visible) {
                canvas.drawCircle(x, y, radius, paint);
                return;
            }
            float direction = liquid.direction;
            if (!liquid.joined) {
                paint.setAlpha(Math.round(255 * liquid.opacity));
                drawOval(canvas, x + direction * liquid.beadCenter, y, liquid.beadWidth, liquid.bead);
                paint.setAlpha(255);
            }
            droplet.rewind();
            droplet.moveTo(x - direction * radius, y);
            for (int i = 1; i <= CONTOUR_STEPS; i++) {
                float u = CONTOUR[i] * liquid.span - radius;
                contourHeights[i] = liquid.height(u);
                droplet.lineTo(x + direction * u, y - contourHeights[i]);
            }
            for (int i = CONTOUR_STEPS - 1; i > 0; i--) {
                float u = CONTOUR[i] * liquid.span - radius;
                droplet.lineTo(x + direction * u, y + contourHeights[i]);
            }
            droplet.close();
            canvas.drawPath(droplet, paint);
        }

        private void drawOval(Canvas canvas, float x, float y, float width, float height) {
            canvas.drawOval(x - width, y - height, x + width, y + height, paint);
        }
    }
}
