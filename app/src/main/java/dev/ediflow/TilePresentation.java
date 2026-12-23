package dev.ediflow;

import java.util.Locale;

final class TilePresentation {
    private TilePresentation() {}

    static String displayName(String systemName, String alias) {
        if (alias != null && !alias.trim().isEmpty() && !alias.equals(systemName)) return alias;
        if (systemName == null) return null;
        String key = systemName.toLowerCase(Locale.ROOT).replaceAll("[ _-]", "");
        return key.equals("edifierfitbudsturbo") || key.equals("fitbudsturbo")
                ? "FitBuds Turbo" : systemName;
    }

    static int batteryPercent(int left, int right) {
        boolean leftKnown = left > 0 && left <= 100;
        boolean rightKnown = right > 0 && right <= 100;
        if (leftKnown && rightKnown) return Math.min(left, right);
        if (leftKnown) return left;
        return rightKnown ? right : -1;
    }
}
