package dev.ediflow;

import java.util.Arrays;

public final class A2dpRefreshTest {
    private static final String FIRST = "first";
    private static final String SECOND = "second";
    private static final String UNRELATED = "speaker";

    public static void main(String[] args) {
        A2dpRefresh<String> refresh = new A2dpRefresh<>();
        refresh.connected(FIRST);
        assert select(refresh).unique() == null : "A connect event cannot establish the target";
        assert select(refresh, FIRST).allows(FIRST) : "The system snapshot establishes the target";

        refresh.connected(UNRELATED);
        assert select(refresh, FIRST, UNRELATED).allows(FIRST) : "Keep the active target";
        assert select(refresh, FIRST, SECOND).ambiguous() : "Reject two matching devices";
        refresh.disconnected(SECOND);
        assert select(refresh, FIRST, SECOND).allows(FIRST) : "Ignore a stale departing entry";

        refresh.disconnected(FIRST);
        assert select(refresh, FIRST).unique() == null : "Do not restore the just disconnected target";
        refresh.connected(FIRST);
        assert select(refresh, FIRST).allows(FIRST) : "A fresh connect permits a fresh snapshot";

        refresh.disconnected(FIRST);
        refresh.mediaOutputAdded(UNRELATED::equals);
        assert select(refresh, FIRST).unique() == null : "An unrelated output cannot restore the target";
        refresh.mediaOutputAdded(FIRST::equals);
        assert select(refresh).unique() == null : "An audio output cannot establish the target";
        assert select(refresh, FIRST).allows(FIRST) : "The profile snapshot still establishes the target";

        refresh.disconnected(FIRST);
        refresh.mediaOutputAdded(FIRST::equals);
        assert select(refresh, FIRST).allows(FIRST) : "A matching output can clear a stale departure";
        refresh.disconnected(FIRST);
        assert select(refresh).unique() == null : "Observe the completed removal";
        assert select(refresh, FIRST).allows(FIRST) : "A later system snapshot permits reconnection";
        refresh.disconnected(FIRST);
        refresh.clear();
        assert select(refresh, FIRST).allows(FIRST) : "Do not carry events across Bluetooth bindings";
        System.out.println("A2dpRefreshTest passed");
    }

    private static HeadsetSelection<String> select(A2dpRefresh<String> refresh, String... devices) {
        return refresh.select(Arrays.asList(devices), device -> true,
                device -> UNRELATED.equals(device) ? device : "FitBuds Turbo");
    }
}
