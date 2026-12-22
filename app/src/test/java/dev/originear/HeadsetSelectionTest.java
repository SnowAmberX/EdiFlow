package dev.originear;

public final class HeadsetSelectionTest {
    public static void main(String[] args) {
        HeadsetSelection<String> current = new HeadsetSelection<>();
        current.consider("B", false, "EDIFIER FitBuds Turbo");
        current.consider("C", true, null);
        current.consider("D", true, "EDIFIER FitBuds Pro");
        current.consider("E", true, "FitBuds Turbo 2");
        current.consider("F", true, "Other FitBuds Turbo");
        assert current.unique() == null && !current.allows("A");
        current.consider("B", true, "FitBuds-Turbo");
        assert "B".equals(current.unique()) && current.allows("B");
        assert !current.allows("A") : "Do not forward an old click to a replacement";
        current.consider("A", true, "EDIFIER FitBuds Turbo");
        assert current.ambiguous() && !current.allows("B") && !current.allows("A");
        System.out.println("HeadsetSelectionTest passed");
    }
}
