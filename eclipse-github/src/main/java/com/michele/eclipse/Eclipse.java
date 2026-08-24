package com.michele.eclipse;

import com.michele.eclipse.net.EclipseSyncPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

public final class Eclipse implements ModInitializer {

	public static final String MOD_ID = "eclipse";

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.playS2C().register(EclipseSyncPayload.TYPE, EclipseSyncPayload.CODEC);

		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> EclipseCommand.register(dispatcher));

		ServerTickEvents.END_SERVER_TICK.register(ServerEclipses::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> ServerEclipses.clear());

		// keep anyone who was not around when it started in the loop
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ServerEclipses.syncTo(handler.getPlayer()));
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> ServerEclipses.syncTo(player));
	}
}
