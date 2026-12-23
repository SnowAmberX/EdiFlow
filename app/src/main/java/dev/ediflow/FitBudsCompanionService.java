package dev.ediflow;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.companion.AssociationInfo;
import android.companion.CompanionDeviceManager;
import android.companion.CompanionDeviceService;
import android.companion.DevicePresenceEvent;
import android.os.Build;

@SuppressWarnings("deprecation")
public final class FitBudsCompanionService extends CompanionDeviceService {
    enum Event { CONNECTED, DISCONNECTED, CHECK }

    interface Listener {
        void onCompanionPresence(BluetoothDevice device, Event event);
    }

    private static Listener listener;

    static void watch(Listener watcher) { listener = watcher; }

    static void unwatch(Listener watcher) {
        if (listener == watcher) listener = null;
    }

    @Override public void onDevicePresenceEvent(DevicePresenceEvent event) {
        Event kind;
        switch (event.getEvent()) {
            case DevicePresenceEvent.EVENT_BT_CONNECTED: kind = Event.CONNECTED; break;
            case DevicePresenceEvent.EVENT_BT_DISCONNECTED: kind = Event.DISCONNECTED; break;
            default: return;
        }
        if (event.getAssociationId() == DevicePresenceEvent.NO_ASSOCIATION) return;
        if (listener == null && kind != Event.DISCONNECTED) return;
        CompanionDeviceManager manager = getSystemService(CompanionDeviceManager.class);
        if (manager == null) return;
        try {
            for (AssociationInfo association : manager.getMyAssociations()) {
                if (association.getId() == event.getAssociationId()) {
                    notifyListener(association, kind);
                    return;
                }
            }
        } catch (SecurityException | IllegalStateException ignored) {
            // Presence is only a hint. The tile retains its ordinary A2DP observers.
        }
    }

    @Override public void onDeviceAppeared(AssociationInfo association) {
        if (Build.VERSION.SDK_INT < 36) notifyListener(association, Event.CHECK);
    }

    @Override public void onDeviceDisappeared(AssociationInfo association) {
        if (Build.VERSION.SDK_INT < 36) notifyListener(association, Event.CHECK);
    }

    private void notifyListener(AssociationInfo association, Event event) {
        if (association.isSelfManaged() || association.getDeviceMacAddress() == null
                || (listener == null && event != Event.DISCONNECTED)) return;
        BluetoothManager bluetooth = getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = bluetooth == null ? null : bluetooth.getAdapter();
        if (adapter == null) return;
        // Resolve a local device key without starting any Bluetooth operation.
        BluetoothDevice device = adapter.getRemoteDevice(association.getDeviceMacAddress().toByteArray());
        if (event == Event.DISCONNECTED) TileBattery.forget(device);
        if (listener != null) listener.onCompanionPresence(device, event);
    }
}
