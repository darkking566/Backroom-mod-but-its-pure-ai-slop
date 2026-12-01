package dev.noclip.backrooms.core.org;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: put a held license in use ({@code action} "equip"; an empty {@code license} takes it off). */
public record LicenseActionPayload(String action, String license) implements CustomPacketPayload {
	public static final Type<LicenseActionPayload> TYPE = new Type<>(BackroomsMod.id("license_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, LicenseActionPayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, LicenseActionPayload::action,
			ByteBufCodecs.STRING_UTF8, LicenseActionPayload::license,
			LicenseActionPayload::new);

	@Override
	public Type<LicenseActionPayload> type() {
		return TYPE;
	}
}
