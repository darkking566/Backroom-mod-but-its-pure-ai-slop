package dev.noclip.backrooms.core.org;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.trade.ShopOffer;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: open (or refresh) an organization's screen on {@code tab} ("people", "shop", "board", "intel") with
 * where the player stands and what it has for them. Prices are already in Backrooms common currency, licenses counted.
 *
 * @param enemyMember an organization the player belongs to that is hostile to this one ("" for none)
 * @param intel       language keys of the intel the player has been told
 * @param intelLocked how many more pieces it would tell with more favor
 */
public record OrgViewPayload(String org, String tab, boolean joinable, boolean member, boolean banned, int favor,
		String enemyMember, List<String> enemies, String license, int licenseFavor, List<OfferView> offers, List<JobView> jobs,
		List<String> intel, int intelLocked) implements CustomPacketPayload {
	public static final Type<OrgViewPayload> TYPE = new Type<>(BackroomsMod.id("org_view"));

	/** A shop line, and whether the player's favor opens it yet. */
	public record OfferView(ShopOffer offer, int minFavor, boolean open) {
		static final StreamCodec<RegistryFriendlyByteBuf, OfferView> STREAM_CODEC = StreamCodec.composite(
				ShopOffer.STREAM_CODEC, OfferView::offer,
				ByteBufCodecs.VAR_INT, OfferView::minFavor,
				ByteBufCodecs.BOOL, OfferView::open,
				OfferView::new);
	}

	/**
	 * A job on the board ({@code state}: an OrgStanding.JobState name; {@code have}: how many of what it asks the player
	 * carries).
	 */
	public record JobView(String id, String type, String target, int count, int favor, int pay, int minFavor, String state,
			int cooldownTicks, int have) {
		static final StreamCodec<RegistryFriendlyByteBuf, JobView> STREAM_CODEC = StreamCodec.of((buf, j) -> {
			buf.writeUtf(j.id());
			buf.writeUtf(j.type());
			buf.writeUtf(j.target());
			buf.writeVarInt(j.count());
			buf.writeVarInt(j.favor());
			buf.writeVarInt(j.pay());
			buf.writeVarInt(j.minFavor());
			buf.writeUtf(j.state());
			buf.writeVarInt(j.cooldownTicks());
			buf.writeVarInt(j.have());
		}, buf -> new JobView(buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
				buf.readVarInt(), buf.readUtf(), buf.readVarInt(), buf.readVarInt()));
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, OrgViewPayload> STREAM_CODEC = StreamCodec.of((buf, v) -> {
		buf.writeUtf(v.org());
		buf.writeUtf(v.tab());
		buf.writeBoolean(v.joinable());
		buf.writeBoolean(v.member());
		buf.writeBoolean(v.banned());
		buf.writeVarInt(v.favor());
		buf.writeUtf(v.enemyMember());
		ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).encode(buf, v.enemies());
		buf.writeUtf(v.license());
		buf.writeVarInt(v.licenseFavor());
		OfferView.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, v.offers());
		JobView.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, v.jobs());
		ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).encode(buf, v.intel());
		buf.writeVarInt(v.intelLocked());
	}, buf -> new OrgViewPayload(buf.readUtf(), buf.readUtf(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
			buf.readVarInt(), buf.readUtf(), ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).decode(buf), buf.readUtf(),
			buf.readVarInt(), OfferView.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
			JobView.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).decode(buf), buf.readVarInt()));

	@Override
	public Type<OrgViewPayload> type() {
		return TYPE;
	}
}
