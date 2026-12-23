package dev.ediflow;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.animation.LinearInterpolator;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

final class PanelView extends FrameLayout {
    static final int[] MODES = {Symbol.ANC, Symbol.HEAR, Symbol.OFF};
    static final String[] SCENES = {"音乐", "游戏", "空间音效"};
    static final String[] PRESETS = {"经典", "低音增强", "清晰人声", "高音增强", "自定义"};
    private final SliderRow slider;
    final Line scene, quality, touch;
    private static final int TEXT = 0xFFFAFAFA, SUB = 0xCEF4F4F4, BLUE = 0xFF087FFF;
    private static final int IDLE = 0x26FFFFFF;
    private final ScrollView glass;
    private final LinearLayout body;
    private final View bottomDivider, companionDivider;
    final FrameLayout refresh;
    private final Symbol refreshIcon;
    private final ObjectAnimator spin;
    final TextView status, bluetooth, edifier, bottom, permissions, companion;
    final Choice[] noise = new Choice[3];
    private final Battery left, right, chargingCase;

    PanelView(Context c) {
        super(c);
        setOnApplyWindowInsetsListener((v, wi) -> {
            android.graphics.Insets insets = wi.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout());
            setPadding(insets.left + dp(16), insets.top + dp(12),
                    insets.right + dp(16), insets.bottom + dp(12));
            return wi;
        });
        glass = new ScrollView(c);
        glass.setVerticalScrollBarEnabled(false);
        glass.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        glass.setClipToOutline(true);
        glass(false);
        addView(glass, new LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER));
        body = column();
        body.setClickable(true);
        glass.addView(body, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

        LinearLayout header = row();
        header.setPadding(dp(10), dp(8), dp(10), dp(8));
        body.addView(header, full());
        ImageView icon = new ImageView(c);
        icon.setImageResource(R.drawable.buds);
        icon.setPadding(dp(11), dp(11), dp(11), dp(11));
        header.addView(icon, square(48));
        LinearLayout titles = column();
        header.addView(titles, portion());
        titles.addView(label("FitBuds Turbo", 20, TEXT, false), full());
        status = label("", 13, SUB, false);
        status.setPadding(0, dp(2), 0, 0);
        status.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        titles.addView(status, full());
        refresh = new FrameLayout(c);
        refreshIcon = new Symbol(c, Symbol.REFRESH);
        refresh.setContentDescription("刷新耳机状态");
        refresh.setBackground(new InsetDrawable(ripple(0x18FFFFFF, 18), dp(6)));
        refresh.addView(refreshIcon, new LayoutParams(dp(25), dp(25), Gravity.CENTER));
        header.addView(refresh, square(48));
        spin = ObjectAnimator.ofFloat(refreshIcon, View.ROTATION, 0f, 360f);
        spin.setDuration(950);
        spin.setInterpolator(new LinearInterpolator());
        spin.setRepeatCount(ObjectAnimator.INFINITE);
        divider();

        ImageView artwork = new ImageView(c);
        artwork.setImageResource(R.drawable.fitbuds);
        body.addView(artwork, new LinearLayout.LayoutParams(MATCH_PARENT, dp(86)));
        LinearLayout batteries = row();
        batteries.setPadding(dp(20), dp(3), dp(20), dp(14));
        left = new Battery("L", "左耳");
        right = new Battery("R", "右耳");
        chargingCase = new Battery("", "充电盒");
        batteries.addView(left, portion());
        batteries.addView(right, portion());
        batteries.addView(chargingCase, portion());
        body.addView(batteries, full());
        permissions = action("允许访问附近的设备", 49, true);
        permissions.setBackground(ripple(BLUE, 22));
        permissions.setVisibility(GONE);

        LinearLayout controls = column();
        controls.setBackground(round(0x16FFFFFF, 24));
        controls.setPadding(dp(5), dp(15), dp(5), dp(10));
        LinearLayout modes = row();
        String[] labels = {"降噪", "环境声", "降噪关"};
        for (int i = 0; i < noise.length; i++) {
            noise[i] = new Choice(MODES[i], labels[i], "噪声控制");
            modes.addView(noise[i], portion());
        }
        controls.addView(modes, full());
        slider = new SliderRow(c);
        controls.addView(slider, full());
        inset(controls, 13, 0, 10);
        LinearLayout list = column();
        list.setBackground(round(0x16FFFFFF, 24));
        quality = new Line("音质");
        scene = new Line("场景模式");
        touch = new Line("操控设置");
        for (Line item : new Line[]{quality, scene, touch}) {
            if (item != quality) {
                View separator = new View(c);
                separator.setBackgroundColor(0x25FFFFFF);
                LinearLayout.LayoutParams sep = new LinearLayout.LayoutParams(MATCH_PARENT, 1);
                sep.setMargins(dp(17), 0, dp(17), 0);
                list.addView(separator, sep);
            }
            list.addView(item, full());
        }
        inset(list, 13, 0, 12);
        LinearLayout actions = row();
        bluetooth = label("蓝牙设置", 14, TEXT, true);
        edifier = label("打开漫步者", 14, TEXT, true);
        for (TextView button : new TextView[]{bluetooth, edifier}) {
            button.setBackground(ripple(0x2BFFFFFF, 22));
            button.setMinHeight(dp(48));
            LinearLayout.LayoutParams weight = portion();
            weight.setMargins(dp(5), 0, dp(5), 0);
            actions.addView(button, weight);
        }
        inset(actions, 8, 0, 13);
        bottomDivider = divider();
        bottom = action("添加到控制中心", 55, false);
        companionDivider = divider();
        companion = action("关联耳机", 55, false);
    }

    void setCompanionVisible(boolean visible) {
        int visibility = visible ? VISIBLE : GONE;
        companionDivider.setVisibility(visibility);
        companion.setVisibility(visibility);
    }

    void setAddTileVisible(boolean visible) {
        int visibility = visible ? VISIBLE : GONE;
        bottomDivider.setVisibility(visibility);
        bottom.setVisibility(visibility);
    }

    void setSliderListener(SliderRow.Selection listener) { slider.selection = listener; }

    final class Line extends LinearLayout {
        final TextView value;
        Line(String text) {
            super(PanelView.this.getContext());
            setGravity(Gravity.CENTER_VERTICAL);
            setBackground(ripple(Color.TRANSPARENT, 22));
            setPadding(dp(17), dp(7), dp(15), dp(7));
            setMinimumHeight(dp(53));
            TextView title = label(text, 16, TEXT, true);
            title.setGravity(Gravity.START);
            addView(title, portion());
            value = label("", 14, SUB, false);
            addView(value);
            TextView arrow = label("›", 23, SUB, false);
            arrow.setPadding(dp(9),0,0,dp(2));
            arrow.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(arrow);
        }
        void update(String text, boolean enabled) {
            value.setText(text);
            setEnabled(enabled);
            setAlpha(enabled ? 1f : .62f);
        }
    }

    @Override protected void onMeasure(int width, int height) {
        int room = MeasureSpec.getSize(width) - getPaddingLeft() - getPaddingRight();
        int desired = Math.max(dp(324), Math.round(MeasureSpec.getSize(width) * .79f));
        glass.getLayoutParams().width = Math.max(1, Math.min(room, Math.min(dp(370), desired)));
        super.onMeasure(width, height);
    }

    void glass(boolean blur) {
        int[] shades = blur ? new int[]{0xB039393A, 0x91222224, 0xAF272729}
                : new int[]{0xE13C3C3E, 0xDB272729, 0xE02B2B2D};
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, shades);
        bg.setCornerRadius(dp(39));
        bg.setStroke(Math.max(1,dp(.65f)), 0x40FFFFFF);
        glass.setBackground(bg);
    }

    private boolean refreshing;

    void finding() {
        waiting("正在查找已连接的耳机", null);
        setRefreshing(true);
    }

    private void setRefreshing(boolean busy) {
        refreshing = busy;
        if (busy && isShown() && getWindowVisibility() == VISIBLE) {
            if (!spin.isStarted()) spin.start();
        } else stopSpin();
    }

    private void stopSpin() {
        spin.cancel();
        refreshIcon.setRotation(0);
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (spin == null) return;
        if (visibility == VISIBLE) setRefreshing(refreshing);
        else stopSpin();
    }

    @Override protected void onDetachedFromWindow() {
        stopSpin();
        super.onDetachedFromWindow();
    }

    void waiting(String message, String permissionAction) {
        show(null);
        status.setText(message);
        if (permissionAction != null) {
            permissions.setText(permissionAction);
            permissions.setVisibility(VISIBLE);
        }
    }

    void show(BudsSession.State state) {
        permissions.setVisibility(GONE);
        boolean usable = state != null && !state.busy;
        String message = state == null ? "" : state.message;
        status.setText(message.isEmpty() ? "已连接" : message);
        status.setTextColor(state != null && state.failed ? 0xFFFFD493 : SUB);
        setRefreshing(state != null && state.busy);
        left.set(state == null ? -1 : state.left);
        right.set(state == null ? -1 : state.right);
        chargingCase.set(state == null ? -1 : state.caseLevel);
        if (state != null && state.caseState == 3) chargingCase.note("离线");
        if (state != null && state.caseState == 1 && state.caseLevel >= 0)
            chargingCase.note(state.caseLevel + "% ↑");
        int mode = state == null ? -1 : state.mode;
        int group = mode >= 1 && mode <= 4 ? Symbol.ANC : mode;
        for (int i = 0; i < noise.length; i++) {
            noise[i].update(usable && mode >= 1, group == MODES[i]);
        }
        slider.bind(mode, state == null ? FitBudsProtocol.UNKNOWN_AMBIENT : state.ambientDb, usable);
        int sound = state == null ? -1 : state.quality;
        quality.update(sound < 0 ? "—" : PRESETS[sound], usable);
        int scenario = state == null ? -1 : state.scene;
        scene.update(scenario < 0 ? "—" : SCENES[scenario], usable && scenario >= 0);
        touch.update("", usable && (mode > 0 || sound >= 0 || scenario >= 0 || state.left >= 0 || state.right >= 0));
    }

    private final class Battery extends LinearLayout {
        final String description;
        final TextView percent;
        final View fill;
        Battery(String side, String description) {
            super(PanelView.this.getContext());
            this.description = description;
            setGravity(Gravity.CENTER);
            setOrientation(VERTICAL);
            TextView ear = label(side, 14, 0xFF242426, true);
            ear.setBackground(round(TEXT, 11));
            if (side.isEmpty()) {
                ImageView box = new ImageView(getContext());
                box.setImageResource(R.drawable.charging_case);
                addView(box, square(21));
            } else addView(ear, square(21));
            FrameLayout track = new FrameLayout(getContext());
            track.setBackground(round(0x30FFFFFF, 3));
            fill = new View(getContext());
            track.addView(fill, new LayoutParams(0, MATCH_PARENT));
            LayoutParams bar = new LayoutParams(dp(42), dp(5));
            bar.setMargins(0, dp(7), 0, dp(4));
            addView(track, bar);
            percent = label("—", 15, TEXT, false);
            addView(percent, full());
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        }
        void note(String text) {
            percent.setText(text);
            setContentDescription(description + text);
        }
        void set(int value) {
            String text = value < 0 ? "—" : value + "%";
            percent.setText(text);
            setContentDescription(description + "电量" + (value < 0 ? "未知" : text));
            fill.getLayoutParams().width = value <= 0 ? 0 : Math.max(1, dp(42) * value / 100);
            fill.setBackground(round(value <= 15 ? 0xFFFF8369 : 0xFF12CF68, 3));
            fill.requestLayout();
        }
    }

    final class Choice extends LinearLayout {
        private final FrameLayout disc;
        Choice(int kind, String caption, String section) {
            super(PanelView.this.getContext());
            setGravity(Gravity.CENTER);
            setOrientation(VERTICAL);
            setFocusable(true);
            setContentDescription(section + "，" + caption);
            disc = new FrameLayout(getContext());
            disc.addView(new Symbol(getContext(), kind),
                    new FrameLayout.LayoutParams(dp(27), dp(27), Gravity.CENTER));
            addView(disc, square(52));
            TextView text = label(caption, 14, TEXT, false);
            text.setPadding(0, dp(5), 0, dp(4));
            addView(text, full());
            setBackground(ripple(Color.TRANSPARENT, 22));
        }
        void update(boolean enabled, boolean active) {
            if (!enabled && isEnabled()) {
                // A press must not survive a change of the connected headset.
                cancelLongPress();
                setPressed(false);
                cancelPendingInputEvents();
            }
            setEnabled(enabled);
            setSelected(active);
            setAlpha(enabled || active ? 1f : .51f);
            disc.setBackground(round(active ? BLUE : IDLE, 26));
        }
    }

    int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private TextView label(String title, int size, int color, boolean bold) {
        TextView t = new TextView(getContext());
        t.setText(title);
        t.setTextSize(size);
        t.setIncludeFontPadding(false);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private TextView action(String caption, int height, boolean padded) {
        TextView t = label(caption, padded ? 17 : 16, TEXT, true);
        t.setMinHeight(dp(height));
        t.setPadding(dp(8), dp(7), dp(8), dp(7));
        t.setBackground(ripple(Color.TRANSPARENT, 1));
        if (padded) inset(t, 18, 0, 13);
        else body.addView(t, full());
        return t;
    }

    private View divider() {
        View line = new View(getContext());
        line.setBackgroundColor(0x36FFFFFF);
        body.addView(line, new LinearLayout.LayoutParams(MATCH_PARENT, Math.max(1,dp(.5f))));
        return line;
    }

    private LinearLayout row() {
        LinearLayout v = new LinearLayout(getContext());
        v.setGravity(Gravity.CENTER);
        return v;
    }

    private LinearLayout column() {
        LinearLayout v = row();
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    private LinearLayout.LayoutParams full() { return new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT); }
    private LinearLayout.LayoutParams square(int n) { return new LinearLayout.LayoutParams(dp(n), dp(n)); }
    private LinearLayout.LayoutParams portion() { return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1); }
    private void inset(View v, int side, int top, int bottom) {
        LinearLayout.LayoutParams params = full();
        params.setMargins(dp(side),dp(top),dp(side),dp(bottom));
        body.addView(v, params);
    }
    private GradientDrawable round(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }
    private RippleDrawable ripple(int color, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), round(color, radius),
                round(Color.WHITE, radius));
    }
}
