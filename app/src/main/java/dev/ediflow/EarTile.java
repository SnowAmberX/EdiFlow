package dev.ediflow;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.text.TextUtils;

import java.util.List;
import java.util.Objects;

public final class EarTile extends TileService {
    static final String OPEN_PANEL = "dev.ediflow.OPEN_PANEL";

    private static final int A2DP = BluetoothProfile.A2DP;
    private Listening listening;
    private BluetoothDevice displayedDevice;
    private TileIcon artwork;

    @Override public void onStartListening() {
        stopMonitoring();
        BluetoothManager manager = getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        if (adapter != null && hasBluetoothAccess()) {
            listening = new Listening(adapter);
            listening.start();
        } else {
            showDevice(null, null);
        }
    }

    @Override public void onStopListening() {
        stopMonitoring();
    }

    @Override public void onDestroy() {
        stopMonitoring();
        super.onDestroy();
    }

    private boolean hasBluetoothAccess() {
        return checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void stopMonitoring() {
        Listening previous = listening;
        listening = null;
        if (previous != null) previous.close();
    }

    private void showDevice(BluetoothDevice device, String name) {
        showDevice(device, name, -1);
    }

    private void showDevice(BluetoothDevice device, String name, int percent) {
        displayedDevice = name == null ? null : device;
        Tile tile = getQsTile();
        if (tile == null) return;
        if (artwork == null) artwork = new TileIcon(this);
        Icon icon = artwork.image(name != null, percent);
        String label = name == null ? getString(R.string.tile_name) : name;
        int state = name == null ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE;
        String description = getString(R.string.tile_open_description, label);
        if (tile.getState() == state && tile.getIcon() == icon && TextUtils.equals(tile.getLabel(), label)
                && tile.getSubtitle() == null
                && TextUtils.equals(tile.getContentDescription(), description)) return;
        tile.setState(state);
        tile.setIcon(icon);
        tile.setLabel(label);
        tile.setSubtitle(null);
        tile.setContentDescription(description);
        tile.updateTile();
    }

    /** Reads only system A2DP state for the lifetime of a visible tile. */
    @SuppressLint("MissingPermission")
    private final class Listening extends BroadcastReceiver
            implements FitBudsCompanionService.Listener {
        private final BluetoothAdapter adapter;
        private final Handler main = new Handler(Looper.getMainLooper());
        private final A2dpRefresh<BluetoothDevice> devices = new A2dpRefresh<>();
        private final Runnable settle = this::recheck;
        private final Runnable expireBattery = this::renderBattery;
        private final AudioDeviceCallback audioCallback = new AudioDeviceCallback() {
            @Override public void onAudioDevicesAdded(AudioDeviceInfo[] added) {
                onAudioOutputsChanged(added, true);
            }

            @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) {
                onAudioOutputsChanged(removed, false);
            }
        };
        private AudioManager monitoredAudio;
        private BluetoothDevice batteryDevice;
        private String batteryLabel;
        private boolean attemptedRead, batteryPaused;
        private Binding binding;
        private boolean registered;
        private int remainingChecks;

        Listening(BluetoothAdapter adapter) {
            this.adapter = adapter;
        }

        void start() {
            try {
                IntentFilter filter = new IntentFilter(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
                filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
                // The system Bluetooth process uses a separate privileged UID.
                registerReceiver(this, filter, Context.RECEIVER_EXPORTED);
                registered = true;
                FitBudsCompanionService.watch(this);
                AudioManager audio = getSystemService(AudioManager.class);
                if (audio != null) {
                    audio.registerAudioDeviceCallback(audioCallback, main);
                    monitoredAudio = audio;
                }
                refresh();
            } catch (SecurityException ignored) {
                permissionLost();
            }
        }

        @Override public void onReceive(Context context, Intent intent) {
            if (listening != this) return;
            String action = intent.getAction();
            if (BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED.equals(action)) {
                BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE,
                        BluetoothDevice.class);
                int state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1);
                if (device == null) return;
                if (state == BluetoothProfile.STATE_CONNECTED) {
                    devices.connected(device);
                } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                    onClassicDisconnect(device);
                } else {
                    return;
                }
                recheckConnection();
            } else if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)) {
                refresh();
            }
        }

        @Override public void onCompanionPresence(BluetoothDevice device, FitBudsCompanionService.Event event) {
            if (listening != this || !hasBluetoothAccess()) return;
            if (event == FitBudsCompanionService.Event.CONNECTED) devices.connected(device);
            else if (event == FitBudsCompanionService.Event.DISCONNECTED) onClassicDisconnect(device);
            recheckConnection();
        }

        private void onClassicDisconnect(BluetoothDevice device) {
            devices.disconnected(device);
            TileBattery.forget(device);
            if (device.equals(displayedDevice)) select(null, null);
        }

        private void onAudioOutputsChanged(AudioDeviceInfo[] outputs, boolean added) {
            if (listening != this) return;
            boolean a2dpChanged = false;
            for (AudioDeviceInfo output : outputs) {
                if (!output.isSink() || output.getType() != AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) continue;
                a2dpChanged = true;
                String address = output.getAddress();
                if (added && !TextUtils.isEmpty(address)) {
                    devices.mediaOutputAdded(device -> address.equalsIgnoreCase(device.getAddress()));
                }
            }
            if (a2dpChanged) recheckConnection();
        }

        private void recheckConnection() {
            // The profile list may lag behind either system callback.
            remainingChecks = 2;
            main.removeCallbacks(settle);
            main.postDelayed(settle, 250);
            refresh();
        }

        private void recheck() {
            if (remainingChecks == 0 || (binding != null && !binding.available)) return;
            remainingChecks--;
            refresh();
            scheduleRecheck();
        }

        private void scheduleRecheck() {
            if (remainingChecks > 0 && (binding == null || binding.available)
                    && !main.hasCallbacks(settle)) {
                main.postDelayed(settle, 300);
            }
        }

        private void refresh() {
            if (listening != this) return;
            if (!hasBluetoothAccess()) {
                permissionLost();
                return;
            }
            try {
                if (!adapter.isEnabled()) {
                    TileBattery.clear();
                    closeBinding();
                    select(null, null);
                    return;
                }
                if (binding == null) {
                    Binding next = new Binding();
                    binding = next;
                    if (adapter.getProfileProxy(getApplicationContext(), next, A2DP)) {
                        main.postDelayed(next.timeout, 3000);
                    } else {
                        binding = null;
                        select(null, null);
                    }
                }
                if (binding == null || !binding.available) return;
                List<BluetoothDevice> connected = binding.proxy.getConnectedDevices();
                if (displayedDevice != null && !connected.contains(displayedDevice)) {
                    TileBattery.forget(displayedDevice);
                }
                HeadsetSelection<BluetoothDevice> selection = devices.select(connected,
                        device -> device.getBondState() == BluetoothDevice.BOND_BONDED,
                        BluetoothDevice::getName);
                String label = selection.displayName(BluetoothDevice::getAlias, BluetoothDevice::getName);
                select(selection.unique(), label);
            } catch (SecurityException ignored) {
                permissionLost();
            }
        }

        private void select(BluetoothDevice device, String label) {
            if (!Objects.equals(batteryDevice, device)) {
                TileBattery.cancel(this);
                batteryDevice = device;
                TileBattery.watch(this, device, this::renderBattery);
                attemptedRead = false;
            }
            batteryLabel = label;
            renderBattery();
            if (listening == this && device != null && label != null
                    && !attemptedRead && !batteryPaused) {
                attemptedRead = TileBattery.sample(device) != null
                        || TileBattery.read(this, device);
            }
        }

        private void renderBattery() {
            if (listening != this) return;
            if (!hasBluetoothAccess()) {
                permissionLost();
                return;
            }
            main.removeCallbacks(expireBattery);
            TileBatteryCache.Sample sample = batteryDevice == null
                    ? null : TileBattery.sample(batteryDevice);
            showDevice(batteryDevice, batteryLabel, sample == null ? -1 : sample.percent);
            if (sample != null) {
                long delay = sample.expires - SystemClock.elapsedRealtime();
                main.postDelayed(expireBattery, Math.max(1L, delay));
            }
        }

        void pauseBattery() {
            batteryPaused = true;
            TileBattery.cancel(this);
        }

        private void permissionLost() {
            if (listening != this) return;
            stopMonitoring();
            showDevice(null, null);
        }

        private void closeBinding() {
            main.removeCallbacks(settle);
            remainingChecks = 0;
            Binding old = binding;
            binding = null;
            devices.clear();
            if (old == null) return;
            main.removeCallbacks(old.timeout);
            if (old.proxy != null) adapter.closeProfileProxy(A2DP, old.proxy);
        }

        void close() {
            FitBudsCompanionService.unwatch(this);
            TileBattery.stopWatching(this);
            pauseBattery();
            if (monitoredAudio != null) monitoredAudio.unregisterAudioDeviceCallback(audioCallback);
            main.removeCallbacksAndMessages(null);
            if (registered) unregisterReceiver(this);
            closeBinding();
        }

        private final class Binding implements BluetoothProfile.ServiceListener {
            BluetoothProfile proxy;
            boolean available;
            final Runnable timeout = () -> {
                if (listening != Listening.this || binding != this || available) return;
                // Display the fallback without rejecting a late result for this listener.
                showDevice(null, null);
            };

            @Override public void onServiceConnected(int profile, BluetoothProfile service) {
                if (listening != Listening.this || binding != this) {
                    adapter.closeProfileProxy(profile, service);
                    return;
                }
                main.removeCallbacks(timeout);
                proxy = service;
                available = true;
                refresh();
                scheduleRecheck();
            }

            @Override public void onServiceDisconnected(int profile) {
                if (listening != Listening.this || binding != this) return;
                available = false;
                select(null, null);
            }
        }
    }


    @Override public void onClick() {
        if (listening != null) listening.pauseBattery();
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
