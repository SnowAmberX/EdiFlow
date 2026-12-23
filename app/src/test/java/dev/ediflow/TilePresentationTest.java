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
        System.out.println("TilePresentationTest passed");
    }
}
