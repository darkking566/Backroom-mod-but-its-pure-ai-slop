package dev.noclip.backrooms.frontrooms;

import dev.noclip.backrooms.BackroomsMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client, the first arrival at M.E.G. (see {@link Briefing}): {@code door} fades the screen to the light of the
 * glowing door; {@code talk} wakes the player in front of the commander, who tells them the lines (language keys) while
 * the camera looks at {@code (x, y, z)}.
 */
public record BriefingPayload(String phase, double x, double y, double z, List<String> lines) implements CustomPacketPayload {
	public static final Type<BriefingPayload> TYPE = new Type<>(BackroomsMod.id("briefing"));

	public static final StreamCodec<FriendlyByteBuf, BriefingPayload> STREAM_CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeUtf(p.phase);
				buf.writeDouble(p.x);
				buf.writeDouble(p.y);
				buf.writeDouble(p.z);
				buf.writeVarInt(p.lines.size());
				for (String line : p.lines) buf.writeUtf(line);
			},
			buf -> {
				String phase = buf.readUtf();
				double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
				int n = buf.readVarInt();
				List<String> lines = new ArrayList<>(n);
				for (int i = 0; i < n; i++) lines.add(buf.readUtf());
				return new BriefingPayload(phase, x, y, z, lines);
			});

	@Override
	public Type<BriefingPayload> type() {
		return TYPE;
	}

	/** Client to server: the player has heard the commander out. */
	public record Done() implements CustomPacketPayload {
		public static final Type<Done> TYPE = new Type<>(BackroomsMod.id("briefing_done"));
		public static final StreamCodec<FriendlyByteBuf, Done> STREAM_CODEC = StreamCodec.unit(new Done());

		@Override
		public Type<Done> type() {
			return TYPE;
		}
	}
}
