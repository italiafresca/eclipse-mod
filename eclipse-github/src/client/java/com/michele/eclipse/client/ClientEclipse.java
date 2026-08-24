package com.michele.eclipse.client;

import com.michele.eclipse.EclipseMath;
import com.michele.eclipse.EclipseSchedule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jspecify.annotations.Nullable;

/**
 * The eclipse as the client sees it.
 *
 * Everything is derived from the synced schedule and the current partial tick,
 * so each value is exact for the frame being drawn rather than for the last
 * tick. The results are memoised per frame because the attribute hook asks for
 * darkness many times while rendering one frame.
 */
public final class ClientEclipse {

	private static @Nullable EclipseSchedule schedule;

	private static long memoTime = Long.MIN_VALUE;
	private static float memoPartial = Float.NaN;
	private static float offset;
	private static float coverage;
	private static float darkness;
	private static float handover;

	private ClientEclipse() {
	}

	public static void set(@Nullable EclipseSchedule value) {
		schedule = value;
		invalidate();
	}

	public static @Nullable EclipseSchedule schedule() {
		return schedule;
	}

	public static boolean isActive() {
		return schedule != null;
	}

	public static float partialTick() {
		return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
	}

	public static float offset(float partialTick) {
		return refresh(partialTick) ? offset : -EclipseMath.MAX_OFFSET;
	}

	public static float coverage(float partialTick) {
		return refresh(partialTick) ? coverage : 0.0F;
	}

	public static float darkness(float partialTick) {
		return refresh(partialTick) ? darkness : 0.0F;
	}

	/** 0 while the sky is vanilla's, 1 once the eclipse owns it. */
	public static float handover(float partialTick) {
		return refresh(partialTick) ? handover : 0.0F;
	}

	public static float sunAlpha(float partialTick) {
		return refresh(partialTick) ? EclipseMath.sunAlpha(coverage) : 1.0F;
	}

	/**
	 * @return whether an eclipse is running, having brought the cached values up
	 *         to date for this frame.
	 */
	private static boolean refresh(float partialTick) {
		EclipseSchedule current = schedule;
		if (current == null) {
			return false;
		}

		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return false;
		}

		long now = level.getGameTime();
		if (now == memoTime && partialTick == memoPartial) {
			return true;
		}

		// self-clearing, in case the closing packet never arrived
		if (current.finished(now)) {
			set(null);
			return false;
		}

		memoTime = now;
		memoPartial = partialTick;
		offset = current.offset(now, partialTick);
		coverage = EclipseMath.coverage(offset, current.pathAngle());
		darkness = EclipseMath.darkness(coverage);
		handover = current.handover(now, partialTick);
		return true;
	}

	private static void invalidate() {
		memoTime = Long.MIN_VALUE;
		memoPartial = Float.NaN;
		offset = -EclipseMath.MAX_OFFSET;
		coverage = 0.0F;
		darkness = 0.0F;
		handover = 0.0F;
	}
}
