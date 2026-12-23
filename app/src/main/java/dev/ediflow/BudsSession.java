package dev.ediflow;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.ediflow.FitBudsProtocol.Query;
import dev.ediflow.FitBudsProtocol.Report;

import static dev.ediflow.FitBudsProtocol.UNKNOWN_AMBIENT;

/** Controls the private FitBuds Turbo RFCOMM service on an already-paired device. */
@SuppressLint("MissingPermission") // The Activity checks BLUETOOTH_CONNECT before starting.
public final class BudsSession {
    private static final UUID SERVICE = UUID.fromString("EDF00000-EDFE-DFED-FEDF-EDFEDFEDFEDF");
    private static final long CONNECT_TIMEOUT_MS = 10_000;
    private static final long QUERY_TIMEOUT_MS = 2_500;
    private static final long BATTERY_CONNECT_TIMEOUT_MS = 1_800;
    private static final long BATTERY_QUERY_TIMEOUT_MS = 1_200;
    private static final long QUERY_INTERVAL_MS = 125;
    private static final long WRITE_SETTLE_MS = 100;
    private static final Query[] QUERIES = Query.values();
    private static final int PANEL_QUERIES = Query.BATTERY.bit() | Query.MODE.bit()
            | Query.SCENE.bit() | Query.QUALITY.bit();
    private static final int TOUCH_QUERIES = ((1 << QUERIES.length) - 1) & ~PANEL_QUERIES;

    public interface Listener {
        void onState(State state);
    }

    public static final class State {
        public final int left, right, caseLevel, caseState, mode, ambientDb, scene, quality;
        public final boolean busy, failed;
        public final String message;
        private final int[] touches;

        private State(BudsSession session, boolean busy) {
            left = session.left;
            right = session.right;
            caseLevel = session.caseLevel;
            caseState = session.caseState;
            mode = session.mode;
            ambientDb = session.ambientDb;
            scene = session.scene;
            quality = session.quality;
            touches = session.touches.clone();
            this.busy = busy;
            failed = session.failed;
            message = session.message;
        }

        public int touch(int gestureId) {
            Query query = FitBudsProtocol.touchQuery(gestureId);
            return query == null ? -1 : touches[query.ordinal()];
        }
    }

    private final BluetoothDevice device;
    private final Listener listener;
    private final boolean batteryOnly;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Connection connection;
    private Request request;
    private Runnable deadline;
    private boolean closed, connected;
    private int left = -1, right = -1, caseLevel = -1, caseState = -1;
    private int mode = -1, ambientDb = UNKNOWN_AMBIENT, scene = -1, quality = -1;
    private final int[] touches = new int[QUERIES.length];
    private boolean failed;
    private String message = "";

    public BudsSession(BluetoothDevice device, Listener listener) {
        this(device, listener, false);
    }

    static BudsSession batteryOnly(BluetoothDevice device, Listener listener) {
        return new BudsSession(device, listener, true);
    }

    private BudsSession(BluetoothDevice device, Listener listener, boolean batteryOnly) {
        this.batteryOnly = batteryOnly;
        this.device = device;
        this.listener = listener;
        Arrays.fill(touches, -1);
    }

    public void start() {
        if (closed || connection != null) {
            return;
        }
        Connection next = new Connection();
        connection = next;
        failed = false;
        message = "正在连接耳机";
        scheduleDeadline(() -> disconnect(next, "连接超时，点此重试"),
                batteryOnly ? BATTERY_CONNECT_TIMEOUT_MS : CONNECT_TIMEOUT_MS);
        new Thread(() -> receive(next), "FitBuds reader").start();
        publish();
    }

    public void refresh() {
        if (connection == null) {
            start();
        } else if (idle()) {
            begin(PANEL_QUERIES, -1, UNKNOWN_AMBIENT, null);
        }
    }

    public void setMode(int target) {
        if (idle() && mode >= 0 && mode != target && target >= 1 && target <= 6) {
            begin(Query.MODE.bit(), target, UNKNOWN_AMBIENT, FitBudsProtocol.setMode(target));
        }
    }

    public void setAmbient(int db) {
        if (idle() && mode == 5 && ambientDb != UNKNOWN_AMBIENT && ambientDb != db
                && db >= -3 && db <= 3) {
            begin(Query.MODE.bit(), 5, db, FitBudsProtocol.setAmbient(db));
        }
    }

    public void setScene(int target) {
        if (idle() && scene >= 0 && scene != target && target >= 0 && target <= 2) {
            begin(Query.SCENE.bit(), target, UNKNOWN_AMBIENT, FitBudsProtocol.setScene(target));
        }
    }

    public void setQuality(int target) {
        if (idle() && quality >= 0 && quality != target && target >= 0 && target <= 4) {
            begin(Query.QUALITY.bit(), target, UNKNOWN_AMBIENT, FitBudsProtocol.setQuality(target));
        }
    }

    public void loadTouches() {
        if (idle()) {
            Arrays.fill(touches, -1);
            begin(TOUCH_QUERIES, -1, UNKNOWN_AMBIENT, null);
        }
    }

    public void setTouch(int gestureId, int function) {
        Query query = FitBudsProtocol.touchQuery(gestureId);
        if (idle() && query != null && function >= 1 && function <= 9) {
            int current = touches[query.ordinal()];
            if (current >= 0 && current != function) {
                begin(query.bit(), function, UNKNOWN_AMBIENT,
                        FitBudsProtocol.setTouch(gestureId, function));
            }
        }
    }

    private boolean idle() {
        return !batteryOnly && connected && request == null;
    }

    boolean isBusy() {
        return request != null || (connection != null && !connected);
    }

    boolean hasTransport() {
        return connection != null;
    }

    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        main.removeCallbacksAndMessages(null);
        release();
    }

    private void receive(Connection current) {
        try {
            BluetoothSocket socket = device.createRfcommSocketToServiceRecord(SERVICE);
            if (!current.attach(socket)) {
                closeSocket(socket);
                return;
            }
            socket.connect();
            InputStream input = socket.getInputStream();
            OutputStream output = socket.getOutputStream();
            main.post(() -> onConnected(current, output));

            FitBudsProtocol.Decoder decoder = new FitBudsProtocol.Decoder();
            byte[] buffer = new byte[256];
            int count;
            while (!current.stopped && (count = input.read(buffer)) != -1) {
                decoder.receive(buffer, count, report -> {
                    Request issued = current.issued;
                    boolean queried = issued != null
                            && (issued.queriesIssued & report.query.bit()) != 0;
                    main.post(() -> onReport(current, queried ? issued : null, report));
                });
            }
            main.post(() -> onTransportLost(current));
        } catch (IOException e) {
            main.post(() -> onTransportLost(current));
        } catch (SecurityException e) {
            main.post(() -> disconnect(current, "蓝牙权限不可用，点此重试"));
        }
    }

    private void onConnected(Connection current, OutputStream output) {
        if (connection != current) {
            return;
        }
        current.output = output;
        connected = true;
        if (batteryOnly) begin(Query.BATTERY.bit(), -1, UNKNOWN_AMBIENT, null);
        else refresh();
    }

    private void onTransportLost(Connection current) {
        disconnect(current, connected ? "耳机已断开，点此重试" : "无法连接耳机，点此重试");
    }

    private void begin(int queries, int target, int ambientTarget, byte[] write) {
        Connection current = connection;
        Request next = new Request(queries, target, ambientTarget);
        request = next;
        failed = false;
        message = target == -1 ? "正在读取耳机状态" : "正在确认设置";
        scheduleDeadline(() -> {
            if (!next.written) {
                disconnect(current, "耳机通信超时，点此重试");
                return;
            }
            if (target == -1) {
                finish("耳机状态未完整返回，点此重试");
                return;
            }
            if (next.confirmed == 0) {
                invalidate(QUERIES[Integer.numberOfTrailingZeros(queries)], ambientTarget);
            }
            finish("设置未能确认，点此重试");
        }, batteryOnly ? BATTERY_QUERY_TIMEOUT_MS : QUERY_TIMEOUT_MS);
        current.writer.execute(() -> send(current, next, write));
        publish();
    }

    private void send(Connection current, Request next, byte[] write) {
        try {
            if (write != null) {
                current.output.write(write);
                current.output.flush();
                Thread.sleep(WRITE_SETTLE_MS);
            }
            current.issued = next;
            for (Query query : QUERIES) {
                if ((next.queries & query.bit()) != 0) {
                    // FitBuds Turbo can drop queries sent back-to-back in one batch.
                    if (next.queriesIssued != 0) {
                        Thread.sleep(QUERY_INTERVAL_MS);
                    }
                    next.queriesIssued |= query.bit();
                    current.output.write(query.packet());
                }
            }
            current.output.flush();
            main.post(() -> {
                if (request == next) {
                    next.written = true;
                    completeIfConfirmed(next);
                }
            });
        } catch (IOException e) {
            main.post(() -> onTransportLost(current));
        } catch (SecurityException e) {
            main.post(() -> disconnect(current, "蓝牙权限不可用，点此重试"));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void onReport(Connection current, Request issued, Report report) {
        if (connection != current) {
            return;
        }
        if (batteryOnly && (report.query != Query.BATTERY || issued == null || issued != request)) {
            return;
        }
        boolean loadingTouchReport = report.query.gestureId != 0
                && request != null && request.queries == TOUCH_QUERIES;
        if (loadingTouchReport && issued != request) {
            return;
        }
        switch (report.query) {
            case BATTERY:
                left = report.value;
                right = report.secondary;
                caseLevel = report.caseLevel;
                caseState = report.caseState;
                if (!batteryOnly) TileBattery.remember(device, left, right);
                break;
            case MODE:
                mode = report.value;
                ambientDb = report.secondary;
                break;
            case SCENE:
                scene = report.value;
                break;
            case QUALITY:
                quality = report.value;
                break;
            default:
                touches[report.query.ordinal()] = report.value;
        }
        if (issued != null && request == issued) {
            int flag = report.query.bit();
            boolean known = issued.ambientTarget == UNKNOWN_AMBIENT
                    || report.secondary != UNKNOWN_AMBIENT;
            if (known) {
                issued.confirmed |= flag;
            }
            if (issued.target == -1 || (issued.target == report.value
                    && (issued.ambientTarget == UNKNOWN_AMBIENT
                    || issued.ambientTarget == report.secondary))) {
                issued.pending &= ~flag;
                if (completeIfConfirmed(issued)) {
                    return;
                }
            } else {
                issued.pending |= flag;
            }
        }
        if (!loadingTouchReport) {
            publish();
        }
    }

    private void invalidate(Query query, int ambientTarget) {
        switch (query) {
            case MODE:
                if (ambientTarget == UNKNOWN_AMBIENT) {
                    mode = -1;
                }
                ambientDb = UNKNOWN_AMBIENT;
                break;
            case SCENE:
                scene = -1;
                break;
            case QUALITY:
                quality = -1;
                break;
            default:
                touches[query.ordinal()] = -1;
        }
    }

    private boolean completeIfConfirmed(Request current) {
        if (!current.written || current.pending != 0) {
            return false;
        }
        finish("");
        return true;
    }

    private void finish(String status) {
        cancelDeadline();
        request = null;
        failed = !status.isEmpty();
        message = status;
        publish();
    }

    private void disconnect(Connection current, String status) {
        if (connection != current) {
            return;
        }
        release();
        failed = true;
        message = status;
        publish();
    }

    private void release() {
        cancelDeadline();
        Connection previous = connection;
        connection = null;
        request = null;
        connected = false;
        left = right = caseLevel = caseState = mode = scene = quality = -1;
        ambientDb = UNKNOWN_AMBIENT;
        Arrays.fill(touches, -1);
        if (previous != null) {
            previous.stop();
        }
    }

    private void scheduleDeadline(Runnable task, long delay) {
        cancelDeadline();
        deadline = task;
        main.postDelayed(task, delay);
    }

    private void cancelDeadline() {
        if (deadline != null) {
            main.removeCallbacks(deadline);
            deadline = null;
        }
    }

    private void publish() {
        if (!closed) {
            listener.onState(new State(this, isBusy()));
        }
    }

    private static void closeSocket(BluetoothSocket socket) {
        try {
            socket.close();
        } catch (IOException ignored) {
            // The session relinquishes the socket even if Android reports a close error.
        }
    }

    private static final class Connection {
        final ExecutorService writer = Executors.newSingleThreadExecutor();
        volatile boolean stopped;
        volatile Request issued;
        OutputStream output;
        private BluetoothSocket socket;

        synchronized boolean attach(BluetoothSocket socket) {
            if (stopped) {
                return false;
            }
            this.socket = socket;
            return true;
        }

        void stop() {
            BluetoothSocket previous;
            synchronized (this) {
                stopped = true;
                previous = socket;
                socket = null;
            }
            writer.shutdownNow();
            if (previous != null) {
                closeSocket(previous);
            }
        }
    }

    private static final class Request {
        final int queries, target, ambientTarget;
        int pending, confirmed;
        boolean written;
        volatile int queriesIssued;

        Request(int queries, int target, int ambientTarget) {
            this.queries = queries;
            this.target = target;
            this.ambientTarget = ambientTarget;
            pending = queries;
        }
    }
}
