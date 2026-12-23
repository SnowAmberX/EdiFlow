package dev.ediflow;

import java.util.HashMap;
import java.util.Map;

final class TileBatteryCache<T> {
    private static final long TTL_MS = 60_000;
    private final Map<T, Sample> samples = new HashMap<>();
    private Object observerOwner;
    private T observedDevice;
    private Runnable observer;

    static final class Sample {
        final int percent;
        final long expires;

        Sample(int percent, long expires) {
            this.percent = percent;
            this.expires = expires;
        }
    }

    void put(T device, int left, int right, long now) {
        samples.values().removeIf(sample -> sample.expires <= now);
        int percent = TilePresentation.batteryPercent(left, right);
        if (percent < 0) remove(device);
        else samples.put(device, new Sample(percent, now + TTL_MS));
        if (observer != null && observedDevice.equals(device)) observer.run();
    }

    void watch(Object owner, T device, Runnable changed) {
        if (device == null) {
            stopWatching(owner);
            return;
        }
        observerOwner = owner;
        observedDevice = device;
        observer = changed;
    }

    void stopWatching(Object owner) {
        if (observerOwner != owner) return;
        observerOwner = null;
        observedDevice = null;
        observer = null;
    }

    Sample get(T device, long now) {
        Sample sample = samples.get(device);
        if (sample != null && sample.expires <= now) {
            remove(device);
            return null;
        }
        return sample;
    }

    void remove(T device) { samples.remove(device); }
    void clear() { samples.clear(); }
}
