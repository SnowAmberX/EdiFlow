package dev.ediflow;

import android.Manifest;
import android.app.Activity;
import android.app.StatusBarManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Toast;
import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.function.Consumer;

public final class PanelActivity extends Activity implements HeadsetLink.Callback {
    private static final String CONNECT = Manifest.permission.BLUETOOTH_CONNECT;
    private static final int NEARBY = 7;
    private PanelView panel;
    private CompanionSetup companion;
    private HeadsetLink link;
    private OptionsSheet sheet;
    private BudsSession.State current;
    private long started, firstReport, completed;
    private boolean visible, requesting, appSettings;
    private final Consumer<Boolean> blurListener = this::applyBlur;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        panel = new PanelView(this);
        setContentView(panel);
        panel.setOnClickListener(v -> finish());
        panel.refresh.setOnClickListener(v -> reload());
        panel.status.setOnClickListener(v -> reload());
        panel.permissions.setOnClickListener(v -> requestAccess());
        panel.bluetooth.setOnClickListener(v -> open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        panel.edifier.setOnClickListener(v -> open(getPackageManager()
                .getLaunchIntentForPackage("com.edifier.edifierconnect")));
        for (int i = 0; i < panel.noise.length; i++) {
            final int mode = PanelView.MODES[i];
            panel.noise[i].setOnClickListener(v -> {
                if (mode == Symbol.ANC && current != null && current.mode >= 1 && current.mode <= 4) return;
                change(session -> session.setMode(mode));
            });
        }
        panel.setSliderListener((ambient,value) -> change(session -> {
            if (ambient) session.setAmbient(value);
            else session.setMode(value);
        }));
        panel.scene.setOnClickListener(v -> options(OptionsSheet.Page.SCENE));
        panel.quality.setOnClickListener(v -> options(OptionsSheet.Page.QUALITY));
        panel.touch.setOnClickListener(v -> options(OptionsSheet.Page.TOUCH));
        panel.bottom.setOnClickListener(v -> addTile());
        companion = new CompanionSetup(this, panel.companion);
        panel.companion.setOnClickListener(v -> companion.click(link == null ? null : link.selectedDevice()));
        setEntry(getIntent());
    }

    private void change(Consumer<BudsSession> action) {
        if (link != null && current != null && !current.busy) link.change(action);
    }

    private void options(OptionsSheet.Page page) {
        if (sheet != null || current == null || current.busy) return;
        sheet = new OptionsSheet(this, page, current, this::change, () -> panel.bluetooth.performClick());
        sheet.setOnDismissListener(dialog -> { if (sheet == dialog) sheet = null; });
        sheet.show();
        if (page == OptionsSheet.Page.TOUCH) change(BudsSession::loadTouches);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        setEntry(intent);
    }

    private void setEntry(Intent intent) {
        String action = intent.getAction();
        boolean preferences = TileService.ACTION_QS_TILE_PREFERENCES.equals(action);
        boolean fromTile = EarTile.OPEN_PANEL.equals(action) || preferences;
        boolean allowAssociation = Intent.ACTION_MAIN.equals(action) || preferences;
        panel.setAddTileVisible(!fromTile);
        panel.setCompanionVisible(allowAssociation);
        companion.enter(allowAssociation);
    }

    private void applyBlur(boolean enabled) {
        Window window = getWindow();
        WindowManager.LayoutParams params = window.getAttributes();
        params.setBlurBehindRadius(enabled ? panel.dp(36) : 0);
        params.dimAmount = enabled ? 0.26f : 0.40f;
        window.setAttributes(params);
        if (enabled) window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
        else window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
        panel.glass(enabled);
    }

    @Override protected void onStart() {
        super.onStart();
        TileBattery.panelOpened();
        visible = true;
        getWindowManager().addCrossWindowBlurEnabledListener(blurListener);
        connect();
    }

    @Override protected void onResume() {
        super.onResume();
        setTranslucent(true);
        companion.resume();
    }

    @Override protected void onPause() {
        companion.pause();
        super.onPause();
    }

    @Override protected void onDestroy() {
        companion.close();
        super.onDestroy();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == CompanionSetup.APPROVAL) companion.result(result);
    }

    @Override protected void onStop() {
        visible = false;
        getWindowManager().removeCrossWindowBlurEnabledListener(blurListener);
        release();
        TileBattery.panelClosed();
        super.onStop();
    }

    private void release() {
        if (link != null) link.close();
        link = null;
        clearPanelState();
    }

    private void clearPanelState() {
        if (sheet != null) sheet.dismiss();
        sheet = null;
        current = null;
    }

    private boolean hasAccess() {
        return checkSelfPermission(CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestAccess() {
        if (hasAccess()) connect();
        else if (appSettings) open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName())));
        else if (!requesting) {
            requesting = true;
            requestPermissions(new String[]{CONNECT}, NEARBY);
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != NEARBY) return;
        requesting = false;
        appSettings = !hasAccess() && !shouldShowRequestPermissionRationale(CONNECT);
        if (visible && link == null) connect();
    }

    private void reload() {
        if (!hasAccess()) requestAccess();
        else if (link == null) connect();
        else link.refresh();
    }

    private void connect() {
        release();
        if (!hasAccess()) {
            panel.waiting("需要附近的设备权限", appSettings ? "前往应用权限设置" : "允许访问附近的设备");
            return;
        }
        link = new HeadsetLink(this, this);
        link.start();
    }

    @Override public void searching() {
        clearPanelState();
        started = SystemClock.elapsedRealtime();
        firstReport = completed = -1;
        panel.finding();
    }

    @Override public void ready(BudsSession.State state) {
        current = state;
        long elapsed = SystemClock.elapsedRealtime() - started;
        if (firstReport < 0 && (state.mode >= 0 || state.scene >= 0 || state.quality >= 0
                || state.caseState >= 0 || state.left >= 0 || state.right >= 0)) firstReport = elapsed;
        if (completed < 0 && !state.busy && firstReport >= 0) completed = elapsed;
        panel.show(state);
        if (sheet != null) {
            if (state.failed && state.mode < 0 && state.scene < 0 && state.quality < 0) sheet.dismiss();
            else sheet.update(state);
        }
    }

    @Override public void dump(String prefix, FileDescriptor fd, PrintWriter writer, String[] args) {
        super.dump(prefix, fd, writer, args);
        writer.println(prefix + "OriginEar firstReportMs=" + firstReport + " panelReadyMs=" + completed);
    }

    @Override public void unavailable(String reason) {
        clearPanelState();
        panel.waiting(reason, null);
    }

    private void addTile() {
        StatusBarManager bar = getSystemService(StatusBarManager.class);
        if (bar == null) { showTileHelp(); return; }
        try {
            bar.requestAddTileService(new ComponentName(this, EarTile.class), getString(R.string.tile_name),
                    Icon.createWithResource(this, R.drawable.tile_earbuds), getMainExecutor(), result -> {
                if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) {
                    toast("已添加「Ediflow」按钮");
                } else if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                    toast("「Ediflow」按钮已在控制中心");
                } else {
                    showTileHelp();
                }
            });
        } catch (SecurityException | UnsupportedOperationException e) {
            showTileHelp();
        }
    }

    private void showTileHelp() {
        toast("下拉控制中心，点右上角编辑，找到「Ediflow」并添加");
    }

    private void open(Intent intent) {
        if (intent == null) { toast("未找到漫步者应用"); return; }
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            toast("无法打开，请从桌面进入");
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
