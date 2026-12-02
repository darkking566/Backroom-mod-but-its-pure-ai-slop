package dev.noclip.backrooms.level0;

import dev.noclip.backrooms.BackroomsMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Sent just before StageLoop carries a player over an edge, so the client covers the chunks reloading (EdgeStatic). */
public record StageLoopPayload() implements CustomPacketPayload {
	public static final StageLoopPayload INSTANCE = new StageLoopPayload();
	public static final Type<StageLoopPayload> TYPE = new Type<>(BackroomsMod.id("stage_loop"));
	public static final StreamCodec<ByteBuf, StageLoopPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
