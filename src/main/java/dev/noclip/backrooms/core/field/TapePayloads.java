package dev.noclip.backrooms.core.field;

import io.netty.buffer.ByteBuf;
import dev.noclip.backrooms.BackroomsMod;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The packets of the video tapes (core.field.Tapes). */
public final class TapePayloads {
	private TapePayloads() {
	}

	/** Server to client: start ({@code on}) or stop recording tape {@code tape}. */
	public record Record(UUID tape, boolean on) implements CustomPacketPayload {
		public static final Type<Record> TYPE = new Type<>(BackroomsMod.id("tape_record"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Record> CODEC = StreamCodec.composite(
				UUIDUtil.STREAM_CODEC, Record::tape, ByteBufCodecs.BOOL, Record::on, Record::new);

		@Override
		public Type<TapePayloads.Record> type() {
			return TYPE;
		}
	}

	/** A piece of a tape: client to server after recording, server to client to watch it. */
	public record Chunk(UUID tape, int index, int total, byte[] data) implements CustomPacketPayload {
		public static final Type<Chunk> TYPE = new Type<>(BackroomsMod.id("tape_chunk"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Chunk> CODEC = StreamCodec.composite(
				UUIDUtil.STREAM_CODEC, Chunk::tape, ByteBufCodecs.VAR_INT, Chunk::index, ByteBufCodecs.VAR_INT, Chunk::total,
				ByteBufCodecs.byteArray(TapeData.CHUNK), Chunk::data, Chunk::new);

		@Override
		public Type<Chunk> type() {
			return TYPE;
		}
	}

	/** Client to server: the camcorder's night vision on or off (it runs the battery down). */
	public record Night(boolean on) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<Night> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("tape_night"));
		public static final StreamCodec<ByteBuf, Night> CODEC = ByteBufCodecs.BOOL.map(Night::new, Night::on);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client to server: start or stop the camcorder in hand. */
	public record Toggle(boolean on) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<Toggle> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("tape_toggle"));
		public static final StreamCodec<ByteBuf, Toggle> CODEC = ByteBufCodecs.BOOL.map(Toggle::new, Toggle::on);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
