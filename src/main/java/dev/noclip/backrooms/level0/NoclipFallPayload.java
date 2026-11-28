package dev.noclip.backrooms.level0;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Triggers (or cancels when {@code durationTicks <= 0}) the client-side camera animation for falling into the
 * Backrooms: landing face/cheek pressed near a yellow wall, slowly pushing up to stand, then unlocking movement.
 */
public record NoclipFallPayload(
		int durationTicks,
		float startYaw,
		float endYaw,
		float rollSign,
		float wallOffsetX,
		float wallOffsetZ
) implements CustomPacketPayload {
	public static final Type<NoclipFallPayload> TYPE = new Type<>(BackroomsMod.id("noclip_fall"));

	public static final StreamCodec<RegistryFriendlyByteBuf, NoclipFallPayload> STREAM_CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeVarInt(p.durationTicks);
				buf.writeFloat(p.startYaw);
				buf.writeFloat(p.endYaw);
				buf.writeFloat(p.rollSign);
				buf.writeFloat(p.wallOffsetX);
				buf.writeFloat(p.wallOffsetZ);
			},
			buf -> new NoclipFallPayload(
					buf.readVarInt(),
					buf.readFloat(),
					buf.readFloat(),
					buf.readFloat(),
					buf.readFloat(),
					buf.readFloat()
			)
	);

	public static NoclipFallPayload cancel() {
		return new NoclipFallPayload(0, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
