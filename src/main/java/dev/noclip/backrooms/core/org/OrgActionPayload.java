package dev.noclip.backrooms.core.org;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client to server, from an organization's screen: {@code action} is "join", "leave", "trade" ({@code arg}: the offer's
 * index, {@code times}), "take", "drop" or "turn_in" ({@code arg}: the job id), or "tab" ({@code arg}: the tab to show).
 */
public record OrgActionPayload(String org, String action, String arg, int times) implements CustomPacketPayload {
	public static final Type<OrgActionPayload> TYPE = new Type<>(BackroomsMod.id("org_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OrgActionPayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, OrgActionPayload::org,
			ByteBufCodecs.STRING_UTF8, OrgActionPayload::action,
			ByteBufCodecs.STRING_UTF8, OrgActionPayload::arg,
			ByteBufCodecs.VAR_INT, OrgActionPayload::times,
			OrgActionPayload::new);

	@Override
	public Type<OrgActionPayload> type() {
		return TYPE;
	}
}
