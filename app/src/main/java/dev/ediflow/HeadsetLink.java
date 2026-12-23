package dev.ediflow;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import java.util.List;
import java.util.function.Consumer;

/** Owns the foreground receiver, A2DP binding and control session for one visible panel. */
@SuppressLint("MissingPermission")
final class HeadsetLink {
    private static final int A2DP = BluetoothProfile.A2DP;
    private static final long DEBOUNCE_MS = 120;
    private static final long RETRY_DELAY_MS = 300;
    private static final int RETRIES = 2;

    interface Callback {
        void searching();
        void ready(BudsSession.State state);
        void unavailable(String reason);
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Context context;
    private final BluetoothAdapter adapter;
    private final Callback callback;
    private final A2dpRefresh<BluetoothDevice> profileRefresh = new A2dpRefresh<>();
    private final Runnable recheck = this::recheck;
    private final Runnable retryControl = this::retryControl;
    private boolean closed, observing;
    private int retries, controlRetries;
    private String unavailableReason;
    private Binding binding;
    private BudsSession session;
    private BluetoothDevice selected;
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (closed) return;
            try {
                if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(intent.getAction())) {
                    updateAdapter();
                } else if (BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED.equals(intent.getAction())) {
                    connectionChanged(intent);
                }
            } catch (SecurityException e) {
                stopObserving();
                unavailable("请允许访问附近的设备");
            }
        }
    };

    HeadsetLink(Context context, Callback callback) {
        this.context = context;
        this.callback = callback;
        BluetoothManager manager = context.getSystemService(BluetoothManager.class);
        adapter = manager == null ? null : manager.getAdapter();
    }

    void start() {
        try {
            if (!observing) {
                IntentFilter filter = new IntentFilter(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
                filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
                // Bluetooth broadcasts can originate from a privileged UID outside system_server.
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
                observing = true;
            }
            updateAdapter();
        } catch (SecurityException e) {
            stopObserving();
            unavailable("请允许访问附近的设备");
        }
    }

    BluetoothDevice selectedDevice() {
        if (closed || binding == null || !binding.available) return null;
        try {
            return currentDevices().unique();
        } catch (SecurityException ignored) {
            return null;
        }
    }

    void refresh() {
        if (closed || (session != null && session.isBusy())) return;
        if (binding != null && binding.service != null && !binding.available) closeBinding();
        start();
        reconcile(true);
    }

    private void updateAdapter() {
        int state = adapter == null ? BluetoothAdapter.STATE_OFF : adapter.getState();
        if (state == BluetoothAdapter.STATE_ON) {
            bind();
        } else if (state == BluetoothAdapter.STATE_OFF || state == BluetoothAdapter.STATE_TURNING_OFF) {
            TileBattery.clear();
            closeBinding();
            unavailable("请先打开蓝牙");
        }
    }

    private void bind() {
        if (binding != null) return;
        unavailableReason = null;
        callback.searching();
        Binding next = new Binding();
        binding = next;
        if (adapter.getProfileProxy(context.getApplicationContext(), next, A2DP)) {
            main.postDelayed(next.timeout, 5000);
        } else {
            closeBinding();
            unavailable("暂时无法读取蓝牙状态");
        }
    }

    private void connectionChanged(Intent intent) {
        BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE,
                BluetoothDevice.class);
        int state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1);
        if (device == null || (state != BluetoothProfile.STATE_CONNECTED
                && state != BluetoothProfile.STATE_DISCONNECTED)) return;
        if (!device.equals(selected)) {
            HeadsetSelection<BluetoothDevice> hint = new HeadsetSelection<>();
            hint.consider(device, bonded(device), device.getName());
            if (hint.unique() == null) return;
        }
        if (state == BluetoothProfile.STATE_CONNECTED) {
            profileRefresh.connected(device);
            if (device.equals(selected) && controlDisconnected()) {
                controlRetries = Math.max(controlRetries, 1);
                scheduleControlRetry();
            }
        } else {
            profileRefresh.disconnected(device);
            TileBattery.forget(device);
            if (device.equals(selected)) unavailable("尚未连接耳机");
        }
        updateAdapter();
        if (binding != null) {
            retries = RETRIES;
            main.removeCallbacks(recheck);
            main.postDelayed(recheck, DEBOUNCE_MS);
        }
    }

    private void recheck() {
        reconcile(false);
        scheduleProfileRetry();
    }

    private void scheduleProfileRetry() {
        if (binding != null && binding.available && retries > 0 && !main.hasCallbacks(recheck)) {
            retries--;
            main.postDelayed(recheck, RETRY_DELAY_MS);
        }
    }

    private void reconcile(boolean refreshSession) {
        if (closed || binding == null || !binding.available) return;
        try {
            applySelection(currentDevices(), refreshSession);
        } catch (SecurityException e) {
            stopObserving();
            unavailable("请允许访问附近的设备");
        }
    }

    private void applySelection(HeadsetSelection<BluetoothDevice> devices, boolean refreshSession) {
        BluetoothDevice device = devices.unique();
        if (device == null) {
            unavailable(devices.ambiguous() ? "请只连接一副 FitBuds Turbo" : "尚未连接耳机");
        } else if (!device.equals(selected) || (refreshSession && !session.isBusy())) {
            controlRetries = RETRIES;
            openSession(device);
        }
    }

    private void openSession(BluetoothDevice device) {
        closeSession();
        unavailableReason = null;
        callback.searching();
        selected = device;
        session = new BudsSession(device, state -> {
            callback.ready(state);
            if (state.failed && controlDisconnected()) scheduleControlRetry();
        });
        session.start();
    }

    private boolean controlDisconnected() {
        return session != null && !session.hasTransport();
    }

    private void scheduleControlRetry() {
        if (controlRetries > 0 && !main.hasCallbacks(retryControl)) {
            main.postDelayed(retryControl, RETRY_DELAY_MS);
        }
    }

    private void retryControl() {
        if (closed || binding == null || !binding.available
                || controlRetries == 0 || !controlDisconnected()) return;
        try {
            HeadsetSelection<BluetoothDevice> devices = currentDevices();
            if (devices.allows(selected)) {
                controlRetries--;
                openSession(selected);
            } else {
                applySelection(devices, false);
            }
        } catch (SecurityException e) {
            stopObserving();
            unavailable("请允许访问附近的设备");
        }
    }

    private HeadsetSelection<BluetoothDevice> currentDevices() {
        List<BluetoothDevice> connected = binding.service.getConnectedDevices();
        if (selected != null && !connected.contains(selected)) TileBattery.forget(selected);
        return profileRefresh.select(connected,
                this::bonded, BluetoothDevice::getName);
    }

    private boolean bonded(BluetoothDevice device) {
        return device.getBondState() == BluetoothDevice.BOND_BONDED;
    }

    void change(Consumer<BudsSession> operation) {
        if (closed || session == null || binding == null || !binding.available) return;
        try {
            // An open control socket does not establish the current media connection.
            HeadsetSelection<BluetoothDevice> devices = currentDevices();
            if (devices.allows(selected)) operation.accept(session);
            else applySelection(devices, false);
        } catch (SecurityException e) {
            stopObserving();
            unavailable("请允许访问附近的设备");
        }
    }

    private void unavailable(String reason) {
        closeSession();
        if (!reason.equals(unavailableReason)) {
            unavailableReason = reason;
            callback.unavailable(reason);
        }
    }

    private void closeSession() {
        main.removeCallbacks(retryControl);
        if (session != null) session.close();
        session = null;
        selected = null;
    }

    private void closeBinding() {
        main.removeCallbacks(recheck);
        retries = 0;
        profileRefresh.clear();
        Binding old = binding;
        binding = null;
        if (old == null) return;
        main.removeCallbacks(old.timeout);
        if (old.service != null) adapter.closeProfileProxy(A2DP, old.service);
    }

    private void stopObserving() {
        if (observing) {
            context.unregisterReceiver(receiver);
            observing = false;
        }
        closeBinding();
    }

    void close() {
        closed = true;
        stopObserving();
        closeSession();
    }

    private final class Binding implements BluetoothProfile.ServiceListener {
        BluetoothProfile service;
        boolean available;
        final Runnable timeout = () -> {
            if (binding != this) return;
            closeBinding();
            unavailable("读取蓝牙状态超时");
        };

        @Override public void onServiceConnected(int profile, BluetoothProfile proxy) {
            if (binding != this) {
                adapter.closeProfileProxy(profile, proxy);
                return;
            }
            main.removeCallbacks(timeout);
            service = proxy;
            available = true;
            reconcile(false);
            scheduleProfileRetry();
        }

        @Override public void onServiceDisconnected(int profile) {
            if (binding != this) return;
            available = false;
            unavailable("蓝牙服务已断开");
        }
    }
}
