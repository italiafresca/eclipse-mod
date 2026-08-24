package com.michele.eclipse;

import net.minecraft.util.Mth;

/**
 * All the geometry and easing behind the eclipse, in one pure place so the
 * server and the client necessarily agree on it.
 *
 * Everything is expressed in "sun core half-widths": 1.0 is the half-width of
 * the bright square at the centre of vanilla's sun sprite. Distances only turn
 * into world units at draw time.
 *
 * Facts taken from the 1.21.11 assets: every celestial sprite is 32x32 with its
 * bright core on texels 12..19, i.e. the middle 25% of the texture, and the sun
 * quad is 30 units half-size at distance 100. So the sun's visible core is 7.5
 * units across the half-width.
 */
public final class EclipseMath {

	/** The bright core occupies the middle 25% of every vanilla celestial sprite. */
	public static final float CORE_FRAC = 0.25F;
	/** Vanilla's sun quad half-size. */
	public static final float SUN_QUAD = 30.0F;
	/** Half-width of the sun's visible core, in world units at distance 100. */
	public static final float SUN_CORE = SUN_QUAD * CORE_FRAC;

	/**
	 * How much wider than the sun the eclipsing moon is drawn. Vanilla's moon is
	 * actually smaller than the sun (5 units against 7.5), which could only ever
	 * give an annular eclipse, so it is scaled up. Kept barely above 1 so it still
	 * reads as the moon rather than as an oversized disc.
	 */
	public static final float MOON_RATIO = 1.12F;
	/** Half-width of the eclipsing moon's core, in world units at distance 100. */
	public static final float MOON_CORE = SUN_CORE * MOON_RATIO;

	/** Where the moon enters and leaves, in sun core half-widths. */
	public static final float MAX_OFFSET = 5.0F;
	/** Darkness at totality. Not 1.0: totality is deep twilight, not a black screen. */
	public static final float MAX_DARKNESS = 0.90F;

	/** Ticks the vanilla sun/moon take to hand over to the eclipse and back. */
	public static final float HANDOVER_TICKS = 40.0F;

	private EclipseMath() {
	}

	/**
	 * The offset below which the moon's square fully contains the sun's square,
	 * i.e. the half-width of totality. Depends on the path angle because both
	 * bodies are axis-aligned squares.
	 */
	public static float totalityHalfWidth(float pathAngle) {
		float dominant = Math.max(Math.abs(Mth.cos(pathAngle)), Math.abs(Mth.sin(pathAngle)));
		return (MOON_RATIO - 1.0F) / Math.max(dominant, 1.0E-4F);
	}

	/**
	 * Signed offset of the moon from the sun at {@code t} ticks into the eclipse.
	 *
	 * The moon eases in with constant deceleration, drifts across totality at a
	 * constant speed, then mirrors on the way out. Speeds are matched at both
	 * joins, so the motion is C1 continuous and never visibly changes gear.
	 */
	public static float offset(float t, int ingress, int totality, int egress, float d0) {
		float drift = 2.0F * d0 / Math.max(totality, 1);
		float span = MAX_OFFSET - d0;
		if (t <= 0.0F) {
			return -MAX_OFFSET;
		}
		if (t < ingress) {
			// quadratic with h(0)=0, h(1)=1, h'(1) = drift: decelerates into totality
			float b = Mth.clamp(drift * ingress / span, 0.0F, 2.0F);
			float a = 2.0F - b;
			float x = t / Math.max(ingress, 1);
			return -(MAX_OFFSET - span * (a * x + (1.0F - a) * x * x));
		}
		if (t < ingress + totality) {
			return -d0 + drift * (t - ingress);
		}
		float b = Mth.clamp(drift * egress / span, 0.0F, 2.0F);
		float x = Mth.clamp((t - ingress - totality) / Math.max(egress, 1), 0.0F, 1.0F);
		return d0 + span * (b * x + (1.0F - b) * x * x);
	}

	/**
	 * Fraction of the sun's core hidden by the moon's core. Both are axis-aligned
	 * squares on the same sky plane, so this is an exact rectangle overlap rather
	 * than an approximation.
	 */
	public static float coverage(float offset, float pathAngle) {
		float x = overlap(offset * Mth.cos(pathAngle));
		float z = overlap(offset * Mth.sin(pathAngle));
		return Mth.clamp(x * z * 0.25F, 0.0F, 1.0F);
	}

	private static float overlap(float centre) {
		return Math.max(0.0F, Math.min(1.0F, centre + MOON_RATIO) - Math.max(-1.0F, centre - MOON_RATIO));
	}

	/**
	 * How dark the world gets. Deliberately not linear in coverage: daylight holds
	 * up until the sun is nearly gone, then falls away quickly, which is both what
	 * really happens and what makes totality land.
	 */
	public static float darkness(float coverage) {
		return (1.0F - Mth.sqrt(Math.max(0.0F, 1.0F - coverage))) * MAX_DARKNESS;
	}

	/**
	 * Alpha for vanilla's sun sprite. It stays at full strength right through the
	 * partial phases so the moon eats the bright core geometrically; only once the
	 * core is essentially gone does it drop, which kills the daylight aureole and
	 * leaves the sprite's own faint glow as a halo around the black moon.
	 */
	public static float sunAlpha(float coverage) {
		return 1.0F - 0.55F * smoothstep(0.96F, 1.0F, coverage);
	}

	/** The moon fades in well before first contact so it is seen approaching. */
	public static float moonAlpha(float offset) {
		return smoothstep(MAX_OFFSET, 3.4F, Math.abs(offset));
	}

	/** Brightness of the moon's face while it is still clear of the sun. */
	public static final float MOON_LIT = 0.85F;
	/** Brightness once it is covering the sun. */
	public static final float MOON_SHADOW = 0.40F;

	/**
	 * How brightly the moon's face is drawn.
	 *
	 * Occlusion comes from alpha, not from colour, so this is free to be chosen
	 * for legibility. It starts bright enough that the moon is unmistakably the
	 * moon, craters and all, and dims as it moves onto the sun - which is also
	 * roughly what happens, since its lit face turns away as it aligns. It never
	 * goes to black: the sky at totality is darker than a black square would be,
	 * so a black moon reads as a hole rather than as a body.
	 */
	public static float moonBrightness(float coverage) {
		return Mth.lerp(smoothstep(0.0F, 0.30F, coverage), MOON_LIT, MOON_SHADOW);
	}

	/** Stars only come out once it is properly dark. */
	public static float starBrightness(float darkness) {
		return smoothstep(0.55F, MAX_DARKNESS, darkness) * 0.85F;
	}

	/**
	 * Cross-fade that hands the sky over to the eclipse and back, so the vanilla
	 * moon never pops in or out.
	 */
	public static float handover(float t, float total) {
		return smoothstep(0.0F, HANDOVER_TICKS, t) * smoothstep(total, total - HANDOVER_TICKS, t);
	}

	public static float smoothstep(float edge0, float edge1, float x) {
		if (edge0 == edge1) {
			return x < edge0 ? 0.0F : 1.0F;
		}
		float t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0F, 1.0F);
		return t * t * (3.0F - 2.0F * t);
	}
}
