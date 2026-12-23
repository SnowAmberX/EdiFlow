package dev.ediflow;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/** Filters stale entries while the system profile catches up with a disconnect. */
final class A2dpRefresh<T> {
    private final Set<T> departing = new HashSet<>();

    void connected(T device) {
        departing.remove(device);
    }

    void mediaOutputAdded(Predicate<T> matchesOutput) {
        departing.removeIf(matchesOutput);
    }

    void disconnected(T device) {
        departing.add(device);
    }

    void clear() {
        departing.clear();
    }

    HeadsetSelection<T> select(List<T> devices, Predicate<T> bonded, Function<T, String> name) {
        departing.retainAll(devices);
        HeadsetSelection<T> selection = new HeadsetSelection<>();
        for (T device : devices) {
            if (!departing.contains(device)) {
                selection.consider(device, bonded.test(device), name.apply(device));
            }
        }
        return selection;
    }
}
