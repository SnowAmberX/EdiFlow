package dev.ediflow;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.companion.AssociationInfo;
import android.companion.AssociationRequest;
import android.companion.BluetoothDeviceFilter;
import android.companion.CompanionDeviceManager;
import android.companion.ObservingDevicePresenceRequest;
import android.content.IntentSender;
import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

@SuppressLint("MissingPermission")
final class CompanionSetup {
    static final int APPROVAL = 9;
    private final Activity activity;
    private final TextView button;
    private final CompanionDeviceManager manager;
    private boolean desktop, foreground, closed, observationFailed;
    private int observedId = -1;
    private CompanionDeviceManager.Callback pending;

    CompanionSetup(Activity activity, TextView button) {
        this.activity = activity;
        this.button = button;
        manager = activity.getPackageManager().hasSystemFeature(PackageManager.FEATURE_COMPANION_DEVICE_SETUP)
                ? activity.getSystemService(CompanionDeviceManager.class) : null;
    }

    void enter(boolean desktop) {
        this.desktop = desktop;
        update();
    }

    void resume() {
        foreground = true;
        update();
    }

    void pause() { foreground = false; }

    void close() {
        closed = true;
        pending = null;
    }

    private List<AssociationInfo> associations() {
        if (manager == null) return null;
        try {
            List<AssociationInfo> result = new ArrayList<>();
            for (AssociationInfo association : manager.getMyAssociations()) {
                if (!association.isSelfManaged() && association.getDeviceMacAddress() != null) {
                    result.add(association);
                }
            }
            return result;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private void update() {
        if (closed || !desktop || !foreground) return;
        List<AssociationInfo> current = associations();
        if (current == null) {
            button.setText("耳机关联不可用");
        } else if (pending != null) {
            button.setText("等待系统确认关联");
        } else if (current.isEmpty()) {
            observedId = -1;
            observationFailed = false;
            button.setText("关联耳机");
        } else {
            if (current.size() == 1 && !observationFailed) observe(current.get(0));
            button.setText(current.size() != 1 || observationFailed ? "管理耳机关联" : "取消耳机关联");
        }
        button.setEnabled(pending == null);
    }

    void click(BluetoothDevice preferred) {
        if (!desktop || !foreground || closed || pending != null) return;
        List<AssociationInfo> current = associations();
        if (current == null) {
            toast("系统耳机关联服务不可用");
            return;
        }
        if (!current.isEmpty()) {
            if (current.size() == 1) manage(current.get(0));
            else toast("系统中有多条漫流关联，请先在系统设置中管理关联");
            return;
        }
        if (activity.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED) {
            toast("请先允许访问附近的设备");
            return;
        }
        try {
            BluetoothManager bluetooth = activity.getSystemService(BluetoothManager.class);
            BluetoothAdapter adapter = bluetooth == null ? null : bluetooth.getAdapter();
            if (adapter == null || !adapter.isEnabled()) {
                toast("请先打开蓝牙");
                return;
            }
            BluetoothDevice device = HeadsetSelection.associationTarget(
                    adapter.getBondedDevices(), preferred, BluetoothDevice::getName);
            if (device == null) {
                toast("请先配对 FitBuds Turbo；已配对多副时请先连接其中一副");
                return;
            }
            AssociationRequest request = new AssociationRequest.Builder()
                    .setSingleDevice(true)
                    .addDeviceFilter(new BluetoothDeviceFilter.Builder()
                            .setAddress(device.getAddress()).build())
                    .build();
            requestApproval(request);
        } catch (RuntimeException ignored) {
            toast("无法读取已配对耳机");
        }
    }

    private void requestApproval(AssociationRequest request) {
        pending = new CompanionDeviceManager.Callback() {
            @Override public void onAssociationPending(IntentSender approval) {
                if (pending != this || closed) return;
                if (!desktop || !foreground || activity.isFinishing()) {
                    pending = null;
                    return;
                }
                try {
                    activity.startIntentSenderForResult(approval, APPROVAL, null, 0, 0, 0);
                } catch (IntentSender.SendIntentException | RuntimeException ignored) {
                    fail("无法打开系统关联确认");
                }
            }

            @Override public void onAssociationCreated(AssociationInfo association) {
                if (pending != this || closed) return;
                result(Activity.RESULT_OK);
            }

            @Override public void onFailure(CharSequence reason) {
                fail("未能关联耳机，请重试");
            }

            private void fail(String message) {
                if (pending != this || closed) return;
                pending = null;
                update();
                toast(message);
            }
        };
        update();
        try {
            manager.associate(request, activity.getMainExecutor(), pending);
        } catch (RuntimeException ignored) {
            pending = null;
            update();
            toast("系统无法发起耳机关联");
        }
    }

    void result(int code) {
        if (closed) return;
        boolean wasPending = pending != null;
        pending = null;
        if (code == Activity.RESULT_OK) {
            List<AssociationInfo> current = associations();
            if (current != null && current.size() == 1) {
                observationFailed = false;
                observe(current.get(0));
                if (wasPending) toast(observationFailed ? "耳机已关联，暂时无法观察连接" : "耳机已关联");
            } else if (wasPending) {
                toast("系统尚未确认耳机关联");
            }
        } else if (wasPending) {
            toast("未完成耳机关联");
        }
        update();
    }

    private void manage(AssociationInfo association) {
        AlertDialog.Builder dialog = new AlertDialog.Builder(activity)
                .setTitle(observationFailed ? "耳机已关联，连接观察暂不可用" : "取消耳机关联？")
                .setMessage("取消漫流的系统关联后，仍可使用已配对耳机和控制面板。")
                .setPositiveButton("取消关联", (ignored, which) -> remove(association))
                .setNeutralButton("返回", null);
        if (observationFailed) {
            dialog.setNegativeButton("重试观察", (ignored, which) -> {
                observationFailed = false;
                observe(association);
                update();
                toast(observationFailed ? "仍无法观察耳机连接" : "已请求观察耳机连接");
            });
        }
        dialog.show();
    }

    @SuppressWarnings("deprecation")
    private void observe(AssociationInfo association) {
        if (association.getId() == observedId) return;
        try {
            if (Build.VERSION.SDK_INT >= 36) {
                manager.startObservingDevicePresence(requestFor(association));
            } else {
                manager.startObservingDevicePresence(association.getDeviceMacAddress().toString());
            }
            observedId = association.getId();
        } catch (RuntimeException ignored) {
            observationFailed = true;
        }
    }

    private static ObservingDevicePresenceRequest requestFor(AssociationInfo association) {
        return new ObservingDevicePresenceRequest.Builder().setAssociationId(association.getId()).build();
    }

    @SuppressWarnings("deprecation")
    private void remove(AssociationInfo association) {
        try {
            try {
                if (Build.VERSION.SDK_INT >= 36) {
                    manager.stopObservingDevicePresence(requestFor(association));
                } else {
                    manager.stopObservingDevicePresence(association.getDeviceMacAddress().toString());
                }
            } catch (RuntimeException ignored) {
                // An inactive observer must not prevent removal of the system association.
            }
            observedId = -1;
            manager.disassociate(association.getId());
            List<AssociationInfo> current = associations();
            boolean removed = current != null && current.stream()
                    .noneMatch(item -> item.getId() == association.getId());
            observationFailed = !removed;
            toast(removed ? "已取消耳机关联" : "系统尚未确认取消关联");
        } catch (RuntimeException ignored) {
            observationFailed = true;
            toast("无法取消耳机关联，请重试");
        }
        update();
    }

    private void toast(String message) {
        if (!closed && !activity.isFinishing()) {
            Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
        }
    }
}
