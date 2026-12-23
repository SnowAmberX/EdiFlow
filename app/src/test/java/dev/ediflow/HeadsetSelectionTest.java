package dev.ediflow;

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
        assert "我的耳机".equals(current.displayName(device -> "我的耳机", device -> "FitBuds Turbo"));
        assert "FitBuds Turbo".equals(current.displayName(device -> null, device -> "FitBuds Turbo"));
        assert "FitBuds Turbo".equals(current.displayName(device -> "  ", device -> "FitBuds Turbo"));
        current.consider("A", true, "EDIFIER FitBuds Turbo");
        assert current.ambiguous() && !current.allows("B") && !current.allows("A");
        assert current.displayName(device -> device, device -> device) == null;
        assert "B".equals(HeadsetSelection.associationTarget(java.util.Arrays.asList("A", "B"), "B",
                device -> "EDIFIER FitBuds Turbo"));
        assert HeadsetSelection.associationTarget(java.util.Arrays.asList("A", "B"), null,
                device -> "FitBuds Turbo") == null : "Do not guess between two paired devices";
        assert HeadsetSelection.associationTarget(java.util.Collections.singletonList("A"), "A",
                device -> "FitBuds Turbo 2") == null : "A preferred device still must be supported";
        assert "A".equals(HeadsetSelection.associationTarget(java.util.Collections.singletonList("A"),
                "B", device -> "FitBuds Turbo")) : "Use only a device present in the paired snapshot";
        System.out.println("HeadsetSelectionTest passed");
    }
}
