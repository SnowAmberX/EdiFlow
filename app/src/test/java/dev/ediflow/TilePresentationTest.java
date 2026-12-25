package dev.ediflow;

public final class TilePresentationTest {
    public static void main(String[] args) {
        assert "FitBuds Turbo".equals(TilePresentation.displayName("EDIFIER FitBuds Turbo", null));
        assert "FitBuds Turbo".equals(TilePresentation.displayName("EDIFIER FitBuds Turbo", "EDIFIER FitBuds Turbo"));
        assert "FitBuds Turbo".equals(TilePresentation.displayName("FitBuds Turbo", " "));
        assert "我的耳机".equals(TilePresentation.displayName("EDIFIER FitBuds Turbo", "我的耳机"));
        assert "FitBuds Turbo".equals(TilePresentation.displayName("Edifier-Fit Buds_Turbo", null));
        assert "FitBuds Turbo".equals(TilePresentation.displayName("FitBuds-Turbo", "FitBuds-Turbo"));
        assert "EDIFIER-FitBuds Turbo".equals(
                TilePresentation.displayName("EDIFIER FitBuds Turbo", "EDIFIER-FitBuds Turbo"));
        assert TilePresentation.batteryPercent(92, 38) == 38;
        assert TilePresentation.batteryPercent(38, 92) == 38;
        assert TilePresentation.batteryPercent(49, -1) == 49;
        assert TilePresentation.batteryPercent(-1, 67) == 67;
        assert TilePresentation.batteryPercent(200, 55) == 55;
        assert TilePresentation.batteryPercent(0, 55) == 55;
        assert TilePresentation.batteryPercent(18, 0) == 18;
        assert TilePresentation.batteryPercent(0, 0) == -1;
        assert TilePresentation.batteryPercent(0, 101) == -1;
        assert TilePresentation.batteryPercent(-1, -1) == -1;

        assert !TilePresentation.showsBatteryMeter(false, 37);
        assert !TilePresentation.showsBatteryMeter(true, -1);
        assert !TilePresentation.showsBatteryMeter(true, 0);
        assert !TilePresentation.showsBatteryMeter(true, 101);
        assert TilePresentation.showsBatteryMeter(true, 1);
        assert TilePresentation.showsBatteryMeter(true, 100);

        assertSeam(1, 3.768f, .15624f);
        assertSeam(37, 9.816f, .68f);
        assertSeam(99, 20.232f, .15624f);
        assertSeam(100, 20.4f, 0f);
        System.out.println("TilePresentationTest passed");
    }

    private static void assertSeam(int percent, float expectedCenter, float expectedHalfCut) {
        float center = TilePresentation.meterSeamCenter(percent);
        float halfCut = TilePresentation.meterSeamHalfCut(percent);
        assert Math.abs(center - expectedCenter) < .0001f : percent;
        assert Math.abs(halfCut - expectedHalfCut) < .0001f : percent;
        assert center - halfCut >= 3.6f : percent;
        assert center + halfCut <= 20.4f : percent;
    }
}
