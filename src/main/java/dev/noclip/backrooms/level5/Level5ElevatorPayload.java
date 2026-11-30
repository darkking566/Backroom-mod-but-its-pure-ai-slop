package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Network payloads for Level 5's 1-382 vintage brass elevator panel. */
public final class Level5ElevatorPayload {
	private Level5ElevatorPayload() {
	}

	/** Server -> Client: open the elevator floor selector UI. */
	public record Open(BlockPos pos, boolean warned13) implements CustomPacketPayload {
		public static final Type<Open> TYPE = new Type<>(BackroomsMod.id("level5_elevator_open"));
		public static final StreamCodec<FriendlyByteBuf, Open> STREAM_CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBlockPos(p.pos);
					buf.writeBoolean(p.warned13);
				},
				buf -> new Open(buf.readBlockPos(), buf.readBoolean()));

		@Override
		public Type<Open> type() {
			return TYPE;
		}
	}

	/** Client -> Server: player pressed a floor button (0 = Level 3 exit, 1..12 = hotel floors, 13..382 = forbidden). */
	public record Select(BlockPos pos, int floor) implements CustomPacketPayload {
		public static final Type<Select> TYPE = new Type<>(BackroomsMod.id("level5_elevator_select"));
		public static final StreamCodec<FriendlyByteBuf, Select> STREAM_CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeBlockPos(p.pos);
					buf.writeVarInt(p.floor);
				},
				buf -> new Select(buf.readBlockPos(), buf.readVarInt()));

		@Override
		public Type<Select> type() {
			return TYPE;
		}
	}
}
