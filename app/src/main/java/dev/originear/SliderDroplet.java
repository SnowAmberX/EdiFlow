package dev.originear;

/** Cross-section of the slider's two liquid surfaces, in view pixels. */
final class SliderDroplet {
    private int attached = -1;
    boolean visible, joined;
    float opacity, bead, beadWidth, beadCenter, direction, front, span;
    private float core, mainHeightSquared, deform, blend, leadingEdge, contactWindow;

    void reset() {
        attached = -1;
    }

    void update(int mark, float offset, float spacing, float unit, float radius, float lift) {
        float distance = Math.abs(offset);
        direction = offset < 0f ? -1f : 1f;
        float reach = spacing * .38f;
        front = core = radius;
        span = core + core;
        visible = joined = false;
        if (reach <= 0 || distance >= reach) {
            reset();
            return;
        }
        float active = clamp(1f - distance / reach);
        float near = smooth(active / .26f);
        float room = clamp((spacing / unit - 32f) / 40f);
        float seed = Math.max(.3f * unit, Math.min(3f * unit, reach - core - .5f * unit));
        bead = seed + near * (3f * unit - seed + lift * (1.6f + 3.1f * room) * unit);
        leadingEdge = distance + bead;
        float protrusion = leadingEdge - core;
        if (protrusion <= 0f) {
            attached = mark;
            return;
        }
        visible = true;
        float stretch = near * lift * (1.25f + 2.95f * room) * unit
                * smooth(distance / (core + bead));
        float pull = lift * smooth(active / .18f) * smooth(protrusion / ((8f + 8f * room) * unit));
        float extra = pull * (3.8f + 2.3f * room) * unit;
        float gap = distance - core - bead - stretch - extra;
        float limit = Math.min(5.2f * unit, spacing * .067f) * near * lift;
        if (gap <= 0) attached = mark;
        else if (gap >= limit || attached != mark) reset();
        joined = attached == mark;
        float release = joined && gap > 0 ? clamp(gap / limit) : 0;
        float tail = joined && gap > 0 ? gap * (1f + .40f * (1f - release)) : 0;
        float extent = (stretch + tail) * smooth(protrusion / (3f * unit));
        beadWidth = bead + extent * .26f;
        beadCenter = distance - (beadWidth - bead);
        front = core + extent * .48f + extra;
        deform = Math.min(1.15f, (extra + tail * .48f) / (6.2f * unit));
        float mainHeight = core * (1f - .145f * deform);
        mainHeightSquared = mainHeight * mainHeight;
        blend = bead * bead * (.42f + 1.52f * smooth(-gap / (.55f * bead)))
                * (1f - smooth(release));
        contactWindow = smooth(protrusion / (4f * unit));
        span = core + (joined ? Math.max(front, leadingEdge) : front);
        opacity = near + (1f - near) * smooth(1f - gap / Math.max(.1f * unit, reach - core - seed));
    }

    float height(float x) {
        float a = x / (x < 0f ? core : front);
        float p = mainHeightSquared * (1f - a * a);
        if (x >= 0f) {
            float taper = 1f + 2.8f * deform * a * a;
            p /= taper * (float) Math.sqrt(taper);
        }
        if (!joined) {
            return (float) Math.sqrt(Math.max(0f, p));
        }
        float b = (x - beadCenter) / beadWidth;
        float q = bead * bead * (1f - b * b);
        float window = contactWindow * smooth((leadingEdge - x) / beadWidth)
                * smooth((x + core) / core);
        float k = blend * window;
        float t = k > 0 ? Math.max(0f, 1f - Math.abs(p - q) / k) : 0f;
        return (float) Math.sqrt(Math.max(0f, Math.max(p, q) + k * t * t * t / 6f));
    }

    static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    static float smooth(float value) {
        float t = clamp(value);
        return t * t * (3f - 2f * t);
    }
}
