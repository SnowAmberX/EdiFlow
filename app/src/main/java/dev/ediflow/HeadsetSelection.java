package dev.ediflow;

import java.util.Locale;
import java.util.function.Function;

/** Evaluates a fresh snapshot of devices on the A2DP profile. */
final class HeadsetSelection<T> {
    private T first;
    private boolean multiple;

    void consider(T device, boolean bonded, String name) {
        if (!bonded || !matches(name)) return;
        if (first == null) first = device;
        else if (!first.equals(device)) multiple = true;
    }

    T unique() { return multiple ? null : first; }
    boolean ambiguous() { return multiple; }
    boolean allows(T previous) { return previous != null && previous.equals(unique()); }

    String displayName(Function<T, String> alias, Function<T, String> name) {
        T device = unique();
        if (device == null) return null;
        return TilePresentation.displayName(name.apply(device), alias.apply(device));
    }


    static <T> T associationTarget(Iterable<T> bondedDevices, T preferred, Function<T, String> name) {
        HeadsetSelection<T> matches = new HeadsetSelection<>();
        for (T device : bondedDevices) {
            String systemName = name.apply(device);
            if (!matches(systemName)) continue;
            if (device.equals(preferred)) return device;
            matches.consider(device, true, systemName);
        }
        return matches.unique();
    }

    private static boolean matches(String name) {
        if (name == null) return false;
        String key = name.toLowerCase(Locale.ROOT).replaceAll("[ _-]", "");
        return key.equals("edifierfitbudsturbo") || key.equals("fitbudsturbo");
    }
}
