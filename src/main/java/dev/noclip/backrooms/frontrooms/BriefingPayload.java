package dev.noclip.backrooms.frontrooms;

import dev.noclip.backrooms.BackroomsMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client, a talk on screen (see {@link Briefing}). Phases: {@code door} fades the screen to the light of the
 * glowing door; {@code talk} wakes the player from that light; {@code talk_dark} wakes them from black (brought back
 * after dying); {@code scene} starts without a fade (someone walks up and talks). The camera keeps to the entity
 * {@code entity} if it is not -1, else to {@code (x, y, z)}; {@code speaker} is the language key of the name shown.
 */
public record BriefingPayload(String phase, double x, double y, double z, List<String> lines, int entity, String speaker)
		implements CustomPacketPayload {
	public static final Type<BriefingPayload> TYPE = new Type<>(BackroomsMod.id("briefing"));

	public static final StreamCodec<FriendlyByteBuf, BriefingPayload> STREAM_CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeUtf(p.phase);
				buf.writeDouble(p.x);
				buf.writeDouble(p.y);
				buf.writeDouble(p.z);
				buf.writeVarInt(p.lines.size());
				for (String line : p.lines) buf.writeUtf(line);
				buf.writeInt(p.entity);
				buf.writeUtf(p.speaker);
			},
			buf -> {
				String phase = buf.readUtf();
				double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
				int n = buf.readVarInt();
				List<String> lines = new ArrayList<>(n);
				for (int i = 0; i < n; i++) lines.add(buf.readUtf());
				return new BriefingPayload(phase, x, y, z, lines, buf.readInt(), buf.readUtf());
			});

	/** The commander's talk, the camera on a point. */
	public static BriefingPayload talk(String phase, double x, double y, double z, List<String> lines) {
		return new BriefingPayload(phase, x, y, z, lines, -1, "briefing.noclip_backrooms.speaker");
	}

	@Override
	public Type<BriefingPayload> type() {
		return TYPE;
	}

	/** Client to server: the player has heard it out. */
	public record Done() implements CustomPacketPayload {
		public static final Type<Done> TYPE = new Type<>(BackroomsMod.id("briefing_done"));
		public static final StreamCodec<FriendlyByteBuf, Done> STREAM_CODEC = StreamCodec.unit(new Done());

		@Override
		public Type<Done> type() {
			return TYPE;
		}
	}
}
