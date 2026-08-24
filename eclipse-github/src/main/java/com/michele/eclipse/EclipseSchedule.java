package com.michele.eclipse;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;

/**
 * A running eclipse, described purely as a function of the level's game time.
 *
 * Because everything derives from an absolute start tick, one packet at the
 * start is enough: the client rebuilds the exact same curve locally and stays in
 * step without any further traffic, and it can evaluate it at any partial tick
 * so the animation runs at frame rate rather than at 20 Hz.
 *
 * @param startTime      game time the eclipse began at
 * @param ingressTicks   first contact approach
 * @param totalityTicks  how long the sun stays fully covered
 * @param egressTicks    departure
 * @param pathAngle      direction the moon crosses in, radians, in the sky plane
 * @param abortTime      game time {@code /eclipse stop} was used, or {@link #NO_ABORT}
 * @param abortTicks     how long the aborted eclipse takes to wind down
 */
public record EclipseSchedule(long startTime, int ingressTicks, int totalityTicks, int egressTicks,
                              float pathAngle, long abortTime, int abortTicks) {

	public static final long NO_ABORT = Long.MIN_VALUE;

	public static EclipseSchedule create(long startTime, int ingress, int totality, int egress, float pathAngle) {
		return new EclipseSchedule(startTime, Math.max(ingress, 1), Math.max(totality, 1), Math.max(egress, 1),
				pathAngle, NO_ABORT, 0);
	}

	public int totalTicks() {
		return this.ingressTicks + this.totalityTicks + this.egressTicks;
	}

	public boolean aborting() {
		return this.abortTime != NO_ABORT;
	}

	/** Wind the eclipse down from wherever it currently is, without a speed jump. */
	public EclipseSchedule abortedAt(long gameTime, int ticks) {
		if (this.aborting()) {
			return this;
		}
		return new EclipseSchedule(this.startTime, this.ingressTicks, this.totalityTicks, this.egressTicks,
				this.pathAngle, gameTime, Math.max(ticks, 1));
	}

	/**
	 * Position along the schedule, in ticks, with an abort folded in.
	 *
	 * An abort replays the rest of the eclipse on a compressed clock rather than
	 * cutting or reversing it. The warp is quadratic and starts at unit rate, so
	 * the moon keeps moving forward at exactly the speed it already had and simply
	 * accelerates away.
	 */
	public float elapsed(long gameTime, float partialTick) {
		float raw = (float)(gameTime - this.startTime) + partialTick;
		if (!this.aborting()) {
			return Math.max(raw, 0.0F);
		}

		float stop = (float)(this.abortTime - this.startTime);
		if (raw <= stop) {
			return Math.max(raw, 0.0F);
		}

		float total = this.totalTicks();
		float remaining = total - stop;
		if (remaining <= 0.0F) {
			return total;
		}

		// never slower than simply letting it finish
		float window = Math.min(this.abortTicks, remaining);
		float rate = window / remaining;
		float x = Mth.clamp((raw - stop) / window, 0.0F, 1.0F);
		return stop + remaining * (rate * x + (1.0F - rate) * x * x);
	}

	public boolean finished(long gameTime) {
		if (this.aborting()) {
			float stop = (float)(this.abortTime - this.startTime);
			float remaining = this.totalTicks() - stop;
			if (remaining <= 0.0F) {
				return true;
			}
			return gameTime - this.abortTime >= Math.min(this.abortTicks, Mth.ceil(remaining));
		}
		return gameTime - this.startTime >= this.totalTicks();
	}

	public float totalityHalfWidth() {
		return EclipseMath.totalityHalfWidth(this.pathAngle);
	}

	public float offset(long gameTime, float partialTick) {
		return EclipseMath.offset(this.elapsed(gameTime, partialTick),
				this.ingressTicks, this.totalityTicks, this.egressTicks, this.totalityHalfWidth());
	}

	public float coverage(long gameTime, float partialTick) {
		return EclipseMath.coverage(this.offset(gameTime, partialTick), this.pathAngle);
	}

	/** How far the eclipse has taken over the sky, for cross-fading vanilla's sun and moon. */
	public float handover(long gameTime, float partialTick) {
		return EclipseMath.handover(this.elapsed(gameTime, partialTick), this.totalTicks());
	}

	public void write(FriendlyByteBuf buf) {
		buf.writeLong(this.startTime);
		buf.writeVarInt(this.ingressTicks);
		buf.writeVarInt(this.totalityTicks);
		buf.writeVarInt(this.egressTicks);
		buf.writeFloat(this.pathAngle);
		buf.writeLong(this.abortTime);
		buf.writeVarInt(this.abortTicks);
	}

	public static EclipseSchedule read(FriendlyByteBuf buf) {
		return new EclipseSchedule(buf.readLong(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
				buf.readFloat(), buf.readLong(), buf.readVarInt());
	}
}
