package com.michele.eclipse.net;

import com.michele.eclipse.Eclipse;
import com.michele.eclipse.EclipseSchedule;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Tells a client which eclipse, if any, is running in the level it is in.
 * A null schedule means "no eclipse"; the client then lets the sky go back to
 * normal.
 */
public record EclipseSyncPayload(@Nullable EclipseSchedule schedule) implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<EclipseSyncPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(Eclipse.MOD_ID, "sync"));

	public static final StreamCodec<FriendlyByteBuf, EclipseSyncPayload> CODEC =
			CustomPacketPayload.codec(EclipseSyncPayload::write, EclipseSyncPayload::new);

	private EclipseSyncPayload(FriendlyByteBuf buf) {
		this(buf.readBoolean() ? EclipseSchedule.read(buf) : null);
	}

	private void write(FriendlyByteBuf buf) {
		buf.writeBoolean(this.schedule != null);
		if (this.schedule != null) {
			this.schedule.write(buf);
		}
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
