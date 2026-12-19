package dev.noclip.backrooms.level13_fd;

import dev.noclip.backrooms.core.ServerState;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Uneven stone path tripping, delayed omega-amygdalin toxin (90s silent latency before
 * nausea/dizziness/slowness/cardiac damage), and 3 rewritten lore pages for Level 13_fd.
 */
public final class Level13FdToxin {
	/** 90 seconds silent incubation matching "no symptoms while chewing". */
	public static final int LATENCY_TICKS = 1800;
	/** Stage thresholds after ingestion. */
	public static final int SEVERE_TICKS = 3600;
	public static final int CRITICAL_TICKS = 5400;

	public enum Stage {
		CLEAN,
		LATENT,
		SYMPTOMATIC,
		SEVERE,
		CRITICAL
	}

	private static final Map<UUID, Long> TRIP_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> EAT_CD = ServerState.track(new HashMap<>());

	private Level13FdToxin() {
	}

	public static void register() {
		Level13FdBlocks.onEatPlate = Level13FdToxin::eatFromWorld;
		Level13FdBlocks.onEatFlora = Level13FdToxin::eatFromWorld;
		Level13FdBlocks.onReadLore = Level13FdToxin::readLore;
	}

	public static Stage stageFor(int toxinTicks) {
		if (toxinTicks <= 0) return Stage.CLEAN;
		if (toxinTicks < LATENCY_TICKS) return Stage.LATENT;
		if (toxinTicks < SEVERE_TICKS) return Stage.SYMPTOMATIC;
		if (toxinTicks < CRITICAL_TICKS) return Stage.SEVERE;
		return Stage.CRITICAL;
	}

	public static void ingest(ServerPlayer player) {
		int cur = Level13FdState.toxinTicks(player);
		if (cur == 0) {
			Level13FdState.setToxinTicks(player, 1);
		} else if (cur < LATENCY_TICKS) {
			Level13FdState.setToxinTicks(player, Math.min(LATENCY_TICKS - 1, cur + 300));
		}
		player.getFoodData().eat(2, 0.2F);
		// Deliberately deceptive calm feedback
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.food_mild")
				.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}

	public static void cure(ServerPlayer player) {
		if (Level13FdState.toxinTicks(player) > 0) {
			Level13FdState.setToxinTicks(player, 0);
			player.removeEffect(MobEffects.NAUSEA);
			player.removeEffect(MobEffects.SLOWNESS);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.toxin_cured")
					.withStyle(ChatFormatting.GREEN));
		}
	}

	private static void eatFromWorld(ServerPlayer player, BlockPos pos) {
		long now = player.level().getGameTime();
		if (now < EAT_CD.getOrDefault(player.getUUID(), 0L)) return;
		EAT_CD.put(player.getUUID(), now + 40);
		ingest(player);
	}

	private static void readLore(ServerPlayer player, int variant) {
		Level13FdStory.readLorePage(player, variant);
	}

	static void tick(ServerPlayer player, ServerLevel level) {
		if (player.isSpectator() || player.isCreative()) return;
		long now = level.getGameTime();
		UUID id = player.getUUID();

		// Uneven stone path sprint trip check
		if (player.isSprinting() && player.onGround()
				&& level.getBlockState(player.blockPosition().below()).is(Level13FdBlocks.STONE_PATH)
				&& now >= TRIP_CD.getOrDefault(id, 0L)
				&& level.getRandom().nextInt(140) == 0) {
			triggerTrip(player, level, now);
		}

		// Delayed toxin progression
		int t = Level13FdState.toxinTicks(player);
		if (t > 0) {
			// Drinking milk cures omega-amygdalin
			ItemStack active = player.getUseItem();
			if (active.is(Items.MILK_BUCKET)) {
				cure(player);
				return;
			}
			t++;
			Level13FdState.setToxinTicks(player, t);
			Stage stage = stageFor(t);
			if (t == LATENCY_TICKS) {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.toxin_onset")
						.withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
			} else if (t == SEVERE_TICKS) {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.toxin_severe")
						.withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
			} else if (t == CRITICAL_TICKS) {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.toxin_critical")
						.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
			}

			if (stage == Stage.SYMPTOMATIC && t % 120 == 0) {
				player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 90, 0, true, false, false));
				player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 0, true, false, false));
			} else if (stage == Stage.SEVERE && t % 100 == 0) {
				player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, true, false, false));
				player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 110, 1, true, false, false));
				player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 35, 0, true, false, false));
				player.hurtServer(level, level.damageSources().magic(), 1.0F);
			} else if (stage == Stage.CRITICAL && t % 80 == 0) {
				player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 1, true, false, false));
				player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 120, 2, true, false, false));
				player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, true, false, false));
				player.hurtServer(level, level.damageSources().magic(), 2.0F);
			}
		}
	}

	static void triggerTrip(ServerPlayer player, ServerLevel level, long now) {
		TRIP_CD.put(player.getUUID(), now + 260);
		player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 14, 2, true, false, false));
		player.hurtMarked = true;
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				Level13FdEvents.stoneTripSound(), SoundSource.PLAYERS, 0.55F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.stone_trip")
				.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}

	static void leave(ServerPlayer player) {
		TRIP_CD.remove(player.getUUID());
		EAT_CD.remove(player.getUUID());
	}
}
