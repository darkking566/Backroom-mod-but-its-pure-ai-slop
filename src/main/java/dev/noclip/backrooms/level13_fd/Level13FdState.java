package dev.noclip.backrooms.level13_fd;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.BackroomsMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;

/**
 * Synced player attachments for Level 13_fd client visuals (orange dusk factor, storm factor,
 * Plan C illusion stage/vista/intensity, and omega-amygdalin toxin timer).
 */
public final class Level13FdState {
	public static final int VISTA_NONE = -1;
	public static final int VISTA_BLOOMS = 0;
	public static final int VISTA_DOME = 1;
	public static final int VISTA_ABYSS = 2;

	private static final class Holder {
		static final AttachmentType<Float> ORANGE = AttachmentRegistry.create(
				BackroomsMod.id("l13f_orange"),
				b -> b.initializer(() -> 0.0F).syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));
		static final AttachmentType<Float> STORM = AttachmentRegistry.create(
				BackroomsMod.id("l13f_storm"),
				b -> b.initializer(() -> 0.0F).syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));
		static final AttachmentType<Integer> ILLUSION_STAGE = AttachmentRegistry.create(
				BackroomsMod.id("l13f_illusion_stage"),
				b -> b.initializer(() -> 0).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
		static final AttachmentType<Integer> ILLUSION_VISTA = AttachmentRegistry.create(
				BackroomsMod.id("l13f_illusion_vista"),
				b -> b.initializer(() -> VISTA_NONE).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
		static final AttachmentType<Float> ILLUSION_INTENSITY = AttachmentRegistry.create(
				BackroomsMod.id("l13f_illusion_intensity"),
				b -> b.initializer(() -> 0.0F).syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));
		static final AttachmentType<Integer> TOXIN_TICKS = AttachmentRegistry.create(
				BackroomsMod.id("l13f_toxin_ticks"),
				b -> b.initializer(() -> 0).persistent(Codec.INT)
						.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
		static final AttachmentType<Float> STATIC_INTERFERENCE = AttachmentRegistry.create(
				BackroomsMod.id("l13f_static"),
				b -> b.initializer(() -> 0.0F).syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));
	}

	private Level13FdState() {
	}

	public static void register() {
		Holder.ORANGE.toString();
		Holder.STORM.toString();
		Holder.ILLUSION_STAGE.toString();
		Holder.ILLUSION_VISTA.toString();
		Holder.ILLUSION_INTENSITY.toString();
		Holder.TOXIN_TICKS.toString();
		Holder.STATIC_INTERFERENCE.toString();
	}

	public static float orange(Player p) {
		Float v = p.getAttached(Holder.ORANGE);
		return v == null ? 0.0F : v;
	}

	public static void setOrange(Player p, float v) {
		p.setAttached(Holder.ORANGE, Math.max(0.0F, Math.min(1.0F, v)));
	}

	public static float storm(Player p) {
		Float v = p.getAttached(Holder.STORM);
		return v == null ? 0.0F : v;
	}

	public static void setStorm(Player p, float v) {
		p.setAttached(Holder.STORM, Math.max(0.0F, Math.min(1.0F, v)));
	}

	public static int illusionStage(Player p) {
		Integer v = p.getAttached(Holder.ILLUSION_STAGE);
		return v == null ? 0 : v;
	}

	public static void setIllusionStage(Player p, int stage) {
		p.setAttached(Holder.ILLUSION_STAGE, Math.max(0, Math.min(3, stage)));
	}

	public static int illusionVista(Player p) {
		Integer v = p.getAttached(Holder.ILLUSION_VISTA);
		return v == null ? VISTA_NONE : v;
	}

	public static void setIllusionVista(Player p, int vista) {
		p.setAttached(Holder.ILLUSION_VISTA, vista);
	}

	public static float illusionIntensity(Player p) {
		Float v = p.getAttached(Holder.ILLUSION_INTENSITY);
		return v == null ? 0.0F : v;
	}

	public static void setIllusionIntensity(Player p, float intensity) {
		p.setAttached(Holder.ILLUSION_INTENSITY, Math.max(0.0F, Math.min(1.0F, intensity)));
	}

	public static int toxinTicks(Player p) {
		Integer v = p.getAttached(Holder.TOXIN_TICKS);
		return v == null ? 0 : v;
	}

	public static void setToxinTicks(Player p, int ticks) {
		p.setAttached(Holder.TOXIN_TICKS, Math.max(0, ticks));
	}

	public static float staticInterference(Player p) {
		Float v = p.getAttached(Holder.STATIC_INTERFERENCE);
		return v == null ? 0.0F : v;
	}

	public static void setStaticInterference(Player p, float v) {
		p.setAttached(Holder.STATIC_INTERFERENCE, Math.max(0.0F, Math.min(1.0F, v)));
	}
}
