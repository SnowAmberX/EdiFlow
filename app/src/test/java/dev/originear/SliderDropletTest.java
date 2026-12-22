package dev.originear;

public final class SliderDropletTest {
    public static void main(String[] args) {
        leavesTheMiddleOfEachIntervalClear();
        pullsTheLeadingEdgeBeforeContact();
        joinsAtContactAndStretchesOnlyOnSeparation();
        clearsConnectionMemoryOnResetAndNewMark();
        joinsAndSeparatesAtAmbientSpacing();
        scalesWithDisplayDensity();
        System.out.println("SliderDropletTest passed");
    }

    private static void leavesTheMiddleOfEachIntervalClear() {
        SliderDroplet drop = new SliderDroplet();
        sample(drop, 0, 27.3f);
        assert drop.visible && !drop.joined : "A small isolated bead appears within reach";
        sample(drop, 0, 27.4f);
        assert !drop.visible : "The effect ends at 38% of the interval";
        sample(drop, 0, 36f);
        assert !drop.visible : "The midpoint is clear from either mark";
        drop.update(0, 0f, 72f, 1f, 11f, 0f);
        assert !drop.visible && drop.front == 11f && drop.span == 22f
                : "A settled slider returns to the 22dp circle";
    }

    private static void pullsTheLeadingEdgeBeforeContact() {
        SliderDroplet leadingRight = new SliderDroplet(), leadingLeft = new SliderDroplet();
        sample(leadingRight, 0, 24f);
        sample(leadingLeft, 0, -24f);
        assert leadingRight.visible && !leadingRight.joined;
        assert leadingRight.front > 11f && leadingRight.height(11f) > 0f
                : "The front stretches beyond the resting radius";
        assert leadingRight.height(-11f) == 0f : "The rear keeps its resting edge";
        assert leadingRight.direction == 1f && leadingLeft.direction == -1f
                : "The leading edge points toward the mark";
        assert leadingRight.front == leadingLeft.front
                && leadingRight.height(11f) == leadingLeft.height(11f) : "Both directions mirror";
    }

    private static void joinsAtContactAndStretchesOnlyOnSeparation() {
        SliderDroplet drop = new SliderDroplet();
        sample(drop, 0, 24f);
        assert drop.visible && !drop.joined : "Approaching drops must remain separate";
        assert drop.front < drop.beadCenter - drop.beadWidth;
        sample(drop, 0, 23f);
        assert drop.joined : "Contact joins the two lobes";
        sample(drop, 0, 24f);
        float between = (drop.front + drop.beadCenter - drop.beadWidth) / 2f;
        assert drop.joined && drop.height(between) > 0f : "Separation briefly keeps a neck";
        sample(drop, 0, 24.5f);
        assert !drop.joined : "The neck breaks at the separation limit";
        sample(drop, 0, 24f);
        assert !drop.joined : "The broken neck needs another contact";
    }

    private static void clearsConnectionMemoryOnResetAndNewMark() {
        SliderDroplet drop = new SliderDroplet();
        sample(drop, 0, 23f);
        sample(drop, 1, 24f);
        assert !drop.joined : "A different mark cannot inherit the old neck";
        sample(drop, 1, 23f);
        drop.reset();
        sample(drop, 1, 24f);
        assert !drop.joined : "Cancellation or a mode change discards old contact";
    }

    private static void scalesWithDisplayDensity() {
        SliderDroplet base = new SliderDroplet(), scaled = new SliderDroplet();
        sample(base, 0, 23f);
        scaled.update(0, 69f, 216f, 3f, 33f, 1f);
        assert base.joined && scaled.joined;
        assert Math.abs(scaled.front / 3f - base.front) < .001f;
        assert Math.abs(scaled.height(36f) / 3f - base.height(12f)) < .001f;
    }

    private static void joinsAndSeparatesAtAmbientSpacing() {
        SliderDroplet drop = new SliderDroplet();
        float spacing = 36f;
        drop.update(3, spacing / 2f, spacing, 1f, 11f, 1f);
        assert !drop.visible && !drop.joined : "The ambient midpoint stays clear";
        drop.update(3, 13f, spacing, 1f, 11f, 1f);
        assert drop.visible && drop.joined : "The closer ambient droplets merge on contact";
        drop.update(3, 13.5f, spacing, 1f, 11f, 1f);
        assert drop.visible && !drop.joined : "The smaller interval has its own rupture boundary";
        drop.update(3, spacing / 2f, spacing, 1f, 11f, 1f);
        assert !drop.visible && !drop.joined : "The merged shape releases before the midpoint";
    }

    private static void sample(SliderDroplet drop, int mark, float distance) {
        drop.update(mark, distance, 72f, 1f, 11f, 1f);
    }
}
