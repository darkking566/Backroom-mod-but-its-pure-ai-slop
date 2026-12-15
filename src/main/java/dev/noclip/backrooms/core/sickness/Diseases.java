package dev.noclip.backrooms.core.sickness;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.core.sickness.Sickness.Disease;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import org.jspecify.annotations.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.CampfireBlock;

/**
 * The three illnesses of Level 9 (四.9, Fandom's microbes; the gruesome parts left out, decision 11):
 * <ul>
 *   <li>{@link #HYDROLYSIS} hydrolysis bacteria, from still water and the fog's damp: a day without symptoms, then
 *   fever (slow, hungry, dizzy now and then), then confusion (hungrier, dizzier), then breathlessness (no running,
 *   a heart every minute) until treated;</li>
 *   <li>{@link #MANDELA} the Mandela virus, from expired almond water: an itch (rinsing with hot water and good almond
 *   water stops it there), then a day of tiredness (slow hands, the mind slipping), then sudden health — the worst
 *   sign: ten minutes later, death, and nothing saves you (the user, 2026-12-10);</li>
 *   <li>{@link #CANINE} canine syndrome, from a hound's bite (once hounds exist): headaches and a growl only you hear,
 *   then hunger for blood (the mind going, light hurts), then moments out of control; then death. Almond water only
 *   slows it.</li>
 * </ul>
 */
public final class Diseases {
	public static final String HYDROLYSIS = "hydrolysis", MANDELA = "mandela", CANINE = "canine";
	/** How far a drink of good almond water holds the hound virus back. */
	static final long ALMOND_DELAY = 2_400;
	/** Rinsing needs hot water: a lit campfire this close (the camps' hot water, 四.9 原創對應). */
	static final int HOT_WATER = 4;

	/** Per player: almond water drunk so far (the use statistic), to notice a new drink. */
	private static final Map<UUID, Integer> DRUNK = ServerState.track(new HashMap<>());
	/** Decoupled hook invoked when canine syndrome turns lethal (monsters registers hound spawning here). */
	private static @Nullable BiConsumer<ServerLevel, ServerPlayer> canineDeathHook;

	private Diseases() {
	}

	public static void onCanineDeath(BiConsumer<ServerLevel, ServerPlayer> hook) {
		canineDeathHook = hook;
	}

	static void register() {
		long day = Sickness.DAY;
		Sickness.define(new Disease(HYDROLYSIS, new long[] {day, day, day, Long.MAX_VALUE}, Diseases::hydrolysis, null));
		Sickness.define(new Disease(MANDELA, new long[] {day, day, 12_000}, Diseases::mandela, Diseases::die));
		Sickness.define(new Disease(CANINE, new long[] {day, day, day}, Diseases::canine, Diseases::canineDie));
	}

	/** An effect only the sick player notices: no particles, no icon others could see. */
	private static void feel(ServerPlayer player, Holder<MobEffect> effect, int amplifier) {
		player.addEffect(new MobEffectInstance(effect, 60, amplifier, false, false, true));
	}

	private static void hear(ServerPlayer player, net.minecraft.sounds.SoundEvent sound, float pitch) {
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
				SoundSource.PLAYERS, player.getX(), player.getY(), player.getZ(), 0.6F, pitch, player.getRandom().nextLong()));
	}

	private static void say(ServerPlayer player, String key) {
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.sickness." + key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}

	private static boolean chance(ServerPlayer player, int oneIn) {
		return player.getRandom().nextInt(oneIn) == 0;
	}

	private static void hydrolysis(ServerPlayer player, int stage, long inStage) {
		if (stage == 0) return;
		feel(player, MobEffects.HUNGER, stage >= 2 ? 1 : 0);
		feel(player, MobEffects.SLOWNESS, stage >= 3 ? 1 : 0);
		if (chance(player, stage >= 2 ? 40 : 60)) player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, false, true));
		if (stage >= 3) {
			player.setSprinting(false);
			if (inStage % 1200 < 20 && player.level() instanceof ServerLevel level) {
				player.hurtServer(level, level.damageSources().magic(), 1.0F);
				say(player, "breathless");
			}
		}
	}

	private static void mandela(ServerPlayer player, int stage, long inStage) {
		switch (stage) {
			case 0 -> {
				if (chance(player, 45)) {
					say(player, "itch");
					hear(player, SoundEvents.WOOL_HIT, 1.4F);
				}
			}
			case 1 -> {
				feel(player, MobEffects.MINING_FATIGUE, 0);
				feel(player, MobEffects.WEAKNESS, 0);
				PlayerRpg.drainSanity(player, 0.05F);
				if (chance(player, 90)) say(player, "tired");
			}
			default -> {
				// the end stage feels like health: everything lifts (原文: the most dangerous sign)
				player.removeEffect(MobEffects.MINING_FATIGUE);
				player.removeEffect(MobEffects.WEAKNESS);
				if (inStage < 20) say(player, "better");
			}
		}
	}

	private static void canine(ServerPlayer player, int stage, long inStage) {
		feel(player, MobEffects.HUNGER, 0);
		if (chance(player, 50)) hear(player, SoundEvents.POLAR_BEAR_WARNING, 0.6F);
		if (stage >= 1) {
			PlayerRpg.drainSanity(player, 0.15F);
			if (player.level().getBrightness(LightLayer.BLOCK, player.blockPosition()) >= 12) feel(player, MobEffects.SLOWNESS, 0);
		}
		if (stage >= 2 && chance(player, 30)) {
			var look = player.getLookAngle();
			player.push(look.x * 0.9, 0.1, look.z * 0.9);
			player.hurtMarked = true;
			say(player, "lunge");
		}
	}

	/** The disease's end. */
	private static void die(ServerPlayer player, int stage, long inStage) {
		if (player.level() instanceof ServerLevel level) player.hurtServer(level, level.damageSources().magic(), Float.MAX_VALUE);
	}

	/** Canine syndrome's end: fatal collapse, then spawns a Hound via the decoupled monsters hook. */
	private static void canineDie(ServerPlayer player, int stage, long inStage) {
		if (!(player.level() instanceof ServerLevel level)) return;
		double x = player.getX(), y = player.getY(), z = player.getZ();
		player.hurtServer(level, level.damageSources().magic(), Float.MAX_VALUE);
		if (canineDeathHook != null) {
			// Ensure player position is preserved even if death moved/dropped state
			player.setPos(x, y, z);
			canineDeathHook.accept(level, player);
		}
	}

	/**
	 * Once a second for the sick: a new drink of good almond water slows the hound virus, and, near hot water, rinses
	 * the Mandela virus away while it is still only an itch.
	 */
	static void second(ServerPlayer player) {
		Item almond = BuiltInRegistries.ITEM.getValue(BackroomsMod.id("almond_water"));
		int drunk = player.getStats().getValue(Stats.ITEM_USED.get(almond));
		Integer before = DRUNK.put(player.getUUID(), drunk);
		if (before == null || drunk <= before) return;
		if (Sickness.stage(player, CANINE) >= 0) Sickness.delay(player, CANINE, ALMOND_DELAY * (drunk - before));
		if (Sickness.stage(player, MANDELA) == 0 && nearHotWater(player)) {
			Sickness.cure(player, MANDELA);
			say(player, "rinsed");
		}
	}

	public static boolean nearHotWater(ServerPlayer player) {
		BlockPos at = player.blockPosition();
		for (BlockPos p : BlockPos.betweenClosed(at.offset(-HOT_WATER, -2, -HOT_WATER), at.offset(HOT_WATER, 2, HOT_WATER))) {
			var state = player.level().getBlockState(p);
			if (state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT)) return true;
		}
		return false;
	}

	/** How much protection from damp the player wears: a full waterproof suit 1, full leather half (四.9, 原創). */
	public static double waterproof(ServerPlayer player) {
		int leather = 0;
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			var id = BuiltInRegistries.ITEM.getKey(player.getItemBySlot(slot).getItem()).getPath();
			if (id.startsWith("l9_hazmat")) return 1.0;
			if (id.startsWith("leather_")) leather++;
		}
		return leather == 4 ? 0.5 : 0;
	}
}
