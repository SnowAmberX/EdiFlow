package dev.originear;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.Consumer;

final class OptionsSheet extends Dialog {
    enum Page { SCENE, QUALITY, TOUCH, GESTURE }
    private static final int[] GESTURES = {1,3,8,2,4,9};
    private static final String[] NAMES = {"左耳双击","左耳三击","左耳长按","右耳双击","右耳三击","右耳长按"};
    private static final String[] FUNCTIONS = {"无","播放 / 暂停","上一曲","下一曲","音量加","音量减","降噪模式轮换","场景选择","语音助手"};
    private final Consumer<Consumer<BudsSession>> change;
    private final Runnable bluetooth;
    private final LinearLayout rows;
    private final TextView heading;
    private Page page;
    private int gesture;
    private BudsSession.State state;

    OptionsSheet(Context c, Page page, BudsSession.State state,
                 Consumer<Consumer<BudsSession>> change, Runnable bluetooth) {
        super(c, android.R.style.Theme_Material_NoActionBar);
        this.page = page;
        this.change = change;
        this.bluetooth = bluetooth;
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM);
        window.setDimAmount(.42f);
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        setCanceledOnTouchOutside(true);
        LinearLayout sheet = new LinearLayout(c);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(14),dp(5),dp(14),dp(18));
        sheet.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets i = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                    | android.view.WindowInsets.Type.displayCutout());
            v.setPadding(dp(14)+i.left,dp(5)+i.top,dp(14)+i.right,dp(18)+i.bottom);
            return insets;
        });
        GradientDrawable glass = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xF039393A,0xE8222224,0xEE272729});
        int r = dp(28);
        glass.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});
        glass.setStroke(1,0x44FFFFFF);
        sheet.setBackground(glass);
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        heading = text("",17,0xFFF4F4F4);
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(dp(48),0,0,0);
        head.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        TextView close = text("×",26,Color.WHITE);
        close.setContentDescription("关闭");
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(v -> dismiss());
        head.addView(close,dp(48),dp(54));
        sheet.addView(head);
        ScrollView scroll = new ScrollView(c);
        rows = new LinearLayout(c);
        rows.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable card = new GradientDrawable();
        card.setColor(0x18FFFFFF);
        card.setCornerRadius(dp(18));
        rows.setBackground(card);
        rows.setClipToOutline(true);
        scroll.addView(rows);
        sheet.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
        setContentView(sheet);
        window.setLayout(-1,-2);
        update(state);
    }

    void update(BudsSession.State current) {
        state = current;
        rows.removeAllViews();
        if (current == null) { dismiss(); return; }
        switch (page) {
            case SCENE:
                heading.setText("场景模式");
                choices(PanelView.SCENES, current.scene, i -> apply(s -> s.setScene(i)));
                break;
            case QUALITY:
                heading.setText("音质");
                choices(PanelView.PRESETS, current.quality, i -> apply(s -> s.setQuality(i)));
                row("高清音频 LDAC","蓝牙设置  ›", v -> { dismiss(); bluetooth.run(); });
                break;
            case TOUCH:
                heading.setText("操控设置");
                for (int i=0; i<GESTURES.length; i++) {
                    int index = i;
                    int f = state.touch(GESTURES[i]);
                    row(NAMES[i], f < 1 ? "—" : FUNCTIONS[f-1]+"  ›",
                            f < 1 || state.busy ? null : v -> {
                                gesture = index;
                                page = Page.GESTURE;
                                update(state);
                            });
                }
                row(state.busy ? state.message : state.failed ? "未完全确认，重新读取" : "重新读取",
                        "", state.busy ? null : v -> change.accept(BudsSession::loadTouches));
                break;
            case GESTURE:
                heading.setText(NAMES[gesture]);
                int id = GESTURES[gesture];
                choices(FUNCTIONS, current.touch(id)-1, i -> {
                    page = Page.TOUCH;
                    update(state);
                    change.accept(s -> s.setTouch(id,i+1));
                });
                break;
        }
    }

    private void choices(String[] items, int selected, Consumer<Integer> onChoice) {
        for (int i=0; i<items.length; i++) {
            int index = i;
            boolean checked = i == selected;
            View item = row(items[i], checked ? "◉" : "○",
                    selected < 0 || state.busy ? null : v -> onChoice.accept(index));
            item.setSelected(checked);
        }
    }

    private void apply(Consumer<BudsSession> action) {
        dismiss();
        change.accept(action);
    }

    private View row(String title, String summary, View.OnClickListener listener) {
        Context c = getContext();
        if (rows.getChildCount() > 0) {
            View divider = new View(c);
            divider.setBackgroundColor(0x25FFFFFF);
            LinearLayout.LayoutParams rule = new LinearLayout.LayoutParams(-1,1);
            rule.setMargins(dp(16),0,dp(16),0);
            rows.addView(divider,rule);
        }
        LinearLayout line = new LinearLayout(c);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setMinimumHeight(dp(54));
        line.setPadding(dp(17),dp(8),dp(17),dp(8));
        line.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF),
                new ColorDrawable(Color.TRANSPARENT),new ColorDrawable(Color.WHITE)));
        line.addView(text(title,16,0xFFFAFAFA),new LinearLayout.LayoutParams(0,-2,1));
        boolean radio = summary.equals("◉") || summary.equals("○");
        TextView info = text(summary,radio ? 21 : 14,summary.equals("◉") ? 0xFF51ADFF : 0xD0F6F6F6);
        if (radio) info.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.addView(info);
        if (listener != null) line.setOnClickListener(listener);
        else line.setAlpha(.53f);
        rows.addView(line);
        return line;
    }

    private TextView text(String title, int size, int color) {
        TextView t = new TextView(getContext());
        t.setText(title);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    private int dp(int n) { return Math.round(n * getContext().getResources().getDisplayMetrics().density); }
}
