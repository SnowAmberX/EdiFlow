package dev.originear;

import java.util.Locale;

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

    private static boolean matches(String name) {
        if (name == null) return false;
        String key = name.toLowerCase(Locale.ROOT).replaceAll("[ _-]", "");
        return key.equals("edifierfitbudsturbo") || key.equals("fitbudsturbo");
    }
}
