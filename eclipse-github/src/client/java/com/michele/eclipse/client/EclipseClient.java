package com.michele.eclipse.client;

import com.michele.eclipse.net.EclipseSyncPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class EclipseClient implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(EclipseSyncPayload.TYPE,
				(payload, context) -> ClientEclipse.set(payload.schedule()));

		// never carry an eclipse across worlds; the server resyncs on join
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ClientEclipse.set(null));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientEclipse.set(null));
	}
}
