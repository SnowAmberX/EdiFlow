package dev.ediflow;

public final class TileBatteryCacheTest {
    public static void main(String[] args) {
        TileBatteryCache<String> cache = new TileBatteryCache<>();
        cache.put("A", 96, 72, 1_000);
        assert cache.get("A", 60_999).percent == 72;
        assert cache.get("A", 60_999).expires == 61_000;
        assert cache.get("B", 60_999) == null;
        assert cache.get("A", 61_000) == null;

        cache.put("A", 0, 42, 61_000);
        cache.put("B", -1, 69, 61_100);
        assert cache.get("A", 61_100).percent == 42;
        assert cache.get("B", 61_100).percent == 69;
        cache.remove("A");
        assert cache.get("A", 61_101) == null;
        assert cache.get("B", 61_101).percent == 69;
        cache.put("B", 0, -1, 61_102);
        assert cache.get("B", 61_102) == null;
        cache.put("A", 80, -1, 61_103);
        cache.clear();
        assert cache.get("A", 61_103) == null;
        reportsOnlyToTheCurrentOwnerAndDevice();
        System.out.println("TileBatteryCacheTest passed");
    }

    private static void reportsOnlyToTheCurrentOwnerAndDevice() {
        TileBatteryCache<String> cache = new TileBatteryCache<>();
        Object old = new Object(), current = new Object();
        int[] reported = {-1};
        cache.watch(old, "A", () -> reported[0] = cache.get("A", 0).percent);
        cache.put("B", 30, -1, 0);
        assert reported[0] == -1 : "No updates from another device";
        cache.put("A", 60, 55, 0);
        assert reported[0] == 55 : "An observation is visible to the subscriber immediately";
        cache.watch(current, "B", () -> reported[0] = cache.get("B", 1).percent);
        cache.stopWatching(old);
        cache.put("A", 40, -1, 1);
        assert reported[0] == 55 : "No callbacks to the old device";
        cache.put("B", 70, -1, 1);
        assert reported[0] == 70 : "A delayed stop does not affect the new owner";
        cache.stopWatching(current);
        cache.put("B", 80, -1, 2);
        assert reported[0] == 70 : "Stopped listeners are not retained";
    }
}
