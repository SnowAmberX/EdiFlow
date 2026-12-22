package dev.originear;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public final class EarTile extends TileService {
    static final String OPEN_PANEL = "dev.originear.OPEN_PANEL";

    @Override public void onStartListening() {
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setState(Tile.STATE_INACTIVE);
        tile.setLabel("耳机");
        tile.setSubtitle("FitBuds Turbo");
        tile.setContentDescription("打开 FitBuds Turbo 控制面板");
        tile.updateTile();
    }

    @Override public void onClick() {
        if (isLocked()) unlockAndRun(this::openPanel);
        else openPanel();
    }

    @SuppressWarnings("deprecation")
    private void openPanel() {
        Intent panel = new Intent(this, PanelActivity.class).setAction(OPEN_PANEL)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, panel,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        } else {
            startActivityAndCollapse(panel);
        }
    }
}
