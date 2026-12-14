package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.BlastVisualScale;

/** Normalized ray-march radii, calibrated against legacy visible widths at 40 blocks.
 * Preserve the power-15 cutoff. Never feed the radius back into particle velocities. */
final class EmberScale {
    // Only BlastVisualScale may introduce a step between powers 15 and 16.
    private static double large(float power) { return Math.clamp((power - 16.) / 8., 0., 1.); }

    static double ground(float power) {
        return Math.sqrt(Math.clamp(power,.25,32)/3.) * BlastVisualScale.fireball(power)
                * (3.30 + 1.15 * large(power));
    }
    static double air(float power,AirEffect.Form form) {
        return Math.sqrt(Math.clamp(power,.25,48)/3.) * BlastVisualScale.fireball(power)
                * switch(form) {
                    case AIR -> 1.02 + .42 * Math.clamp((power - 6.) / 6., 0., 1.) + .37 * large(power);
                    case HULL -> 1.70;
                    case INTERCEPT -> .91;
                    case GROUND, BREAKUP -> throw new IllegalArgumentException("not an air fireball");
                };
    }
}
