package dev.ediflow;

import java.util.Locale;

final class TilePresentation {
    static final float METER_LEFT = 3.6f;
    static final float METER_WIDTH = 16.8f;

    private TilePresentation() {}

    static String displayName(String systemName, String alias) {
        if (alias != null && !alias.trim().isEmpty() && !alias.equals(systemName)) return alias;
        if (systemName == null) return null;
        String key = systemName.toLowerCase(Locale.ROOT).replaceAll("[ _-]", "");
        return key.equals("edifierfitbudsturbo") || key.equals("fitbudsturbo")
                ? "FitBuds Turbo" : systemName;
    }

    static boolean showsBatteryMeter(boolean connected, int percent) {
        return connected && isBatteryPercent(percent);
    }

    static float meterSeamCenter(int percent) {
        return METER_LEFT + METER_WIDTH * percent / 100f;
    }

    static float meterSeamHalfCut(int percent) {
        return Math.min(.68f, METER_WIDTH * Math.min(percent, 100 - percent) / 100f * .93f);
    }

    private static boolean isBatteryPercent(int percent) {
        return percent > 0 && percent <= 100;
    }

    static int batteryPercent(int left, int right) {
        boolean leftKnown = isBatteryPercent(left);
        boolean rightKnown = isBatteryPercent(right);
        if (leftKnown && rightKnown) return Math.min(left, right);
        if (leftKnown) return left;
        return rightKnown ? right : -1;
    }
}
