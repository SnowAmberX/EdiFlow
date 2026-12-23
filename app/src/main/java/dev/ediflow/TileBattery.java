package dev.ediflow;

import android.bluetooth.BluetoothDevice;
import android.os.SystemClock;

/** Process-local battery observations and ownership of the visible tile's probe. Main thread only. */
final class TileBattery {
    private static final TileBatteryCache<BluetoothDevice> CACHE = new TileBatteryCache<>();
    private static int panels;
    private static Read active;

    private TileBattery() {}

    static void panelOpened() {
        panels++;
        if (active != null) active.close();
    }

    static void panelClosed() {
        panels--;
    }

    static boolean read(Object owner, BluetoothDevice device) {
        if (panels != 0 || active != null) return false;
        active = new Read(owner, device);
        active.session.start();
        return true;
    }

    static void cancel(Object owner) {
        if (active != null && active.owner == owner) active.close();
    }

    static void watch(Object owner, BluetoothDevice device, Runnable changed) {
        CACHE.watch(owner, device, changed);
    }

    static void stopWatching(Object owner) {
        CACHE.stopWatching(owner);
    }

    static TileBatteryCache.Sample sample(BluetoothDevice device) {
        return CACHE.get(device, SystemClock.elapsedRealtime());
    }

    static void remember(BluetoothDevice device, int left, int right) {
        CACHE.put(device, left, right, SystemClock.elapsedRealtime());
    }

    static void forget(BluetoothDevice device) {
        CACHE.remove(device);
    }

    static void clear() {
        CACHE.clear();
    }

    private static final class Read {
        final Object owner;
        final BluetoothDevice device;
        final BudsSession session;

        Read(Object owner, BluetoothDevice device) {
            this.owner = owner;
            this.device = device;
            session = BudsSession.batteryOnly(device, this::onState);
        }

        void onState(BudsSession.State state) {
            if (active != this || state.busy) return;
            close();
            if (!state.failed) remember(device, state.left, state.right);
        }

        void close() {
            active = null;
            session.close();
        }
    }
}
