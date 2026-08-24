package com.michele.eclipse;

import java.util.HashMap;
import java.util.Map;
import com.michele.eclipse.net.EclipseSyncPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Which eclipse is running in which dimension, server side.
 *
 * The schedule is the whole state: there is nothing to tick, so the server only
 * has to notice when one has finished and keep late arrivals in the loop.
 */
public final class ServerEclipses {

	/** How long {@code /eclipse stop} takes to wind an eclipse down, in ticks. */
	public static final int ABORT_TICKS = 160;
	/** Resend interval, so a client that missed a packet repairs itself. */
	private static final long RESYNC_INTERVAL = 100L;

	private static final Map<ResourceKey<Level>, EclipseSchedule> ACTIVE = new HashMap<>();

	private ServerEclipses() {
	}

	public static @Nullable EclipseSchedule get(ServerLevel level) {
		return ACTIVE.get(level.dimension());
	}

	public static void start(ServerLevel level, EclipseSchedule schedule) {
		ACTIVE.put(level.dimension(), schedule);
		broadcast(level, schedule);
	}

	/** @return false if there was nothing to stop. */
	public static boolean stop(ServerLevel level, int abortTicks) {
		EclipseSchedule current = ACTIVE.get(level.dimension());
		if (current == null) {
			return false;
		}
		EclipseSchedule aborted = current.abortedAt(level.getGameTime(), abortTicks);
		ACTIVE.put(level.dimension(), aborted);
		broadcast(level, aborted);
		return true;
	}

	public static void tick(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			EclipseSchedule schedule = ACTIVE.get(level.dimension());
			if (schedule == null) {
				continue;
			}
			if (schedule.finished(level.getGameTime())) {
				ACTIVE.remove(level.dimension());
				broadcast(level, null);
			} else if (level.getGameTime() % RESYNC_INTERVAL == 0L) {
				broadcast(level, schedule);
			}
		}
	}

	public static void syncTo(ServerPlayer player) {
		send(player, ACTIVE.get(player.level().dimension()));
	}

	public static void clear() {
		ACTIVE.clear();
	}

	private static void broadcast(ServerLevel level, @Nullable EclipseSchedule schedule) {
		for (ServerPlayer player : level.players()) {
			send(player, schedule);
		}
	}

	private static void send(ServerPlayer player, @Nullable EclipseSchedule schedule) {
		if (ServerPlayNetworking.canSend(player, EclipseSyncPayload.TYPE)) {
			ServerPlayNetworking.send(player, new EclipseSyncPayload(schedule));
		}
	}
}
