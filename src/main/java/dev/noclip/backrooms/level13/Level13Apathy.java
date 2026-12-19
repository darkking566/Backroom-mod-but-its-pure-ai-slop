package dev.noclip.backrooms.level13;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.level13.Level13Plan.Band;
import dev.noclip.backrooms.level13.Level13Plan.Zone;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * Level 13 "Boiling Frogs" apathy mechanic (docs/5-樓層/019b-Level13-溫水煮青蛙.md 四.1):
 * gradual domestic comfort pulls wanderers from 0..29 (warm comfort) -> 30..64 (lethargy) ->
 * 65..94 (room attachment) -> 100 ("ten-year disappearance": blackout, -35 sanity, wake in
 * another vacant apartment). Leaving retains a brief residual gloom period (footnote 6).
 */
public final class Level13Apathy {
	public enum Stage {
		WARM_WATER,
		LETHARGIC,
		ATTACHED,
		VANISHED
	}

	public static final double MAX = 100.0;
	public static final double THRESHOLD_LETHARGIC = 30.0;
	public static final double THRESHOLD_ATTACHED = 65.0;
	public static final double THRESHOLD_VANISH = 95.0;
	public static final int RESTOCK_TICKS = 1200;
	public static final int LINGER_TICKS = 2400;

	private record PendingRestock(ResourceKey<Level> dimension, long readyAt) {
	}

	private static final Map<UUID, Long> IMMUNE_UNTIL = ServerState.track(new HashMap<>());
	private static final Map<UUID, BlockPos> BOUND_ROOM = ServerState.track(new HashMap<>());
	private static final Map<UUID, Vec3> LAST_POS = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> LAST_WHISPER = ServerState.track(new HashMap<>());
	private static final Map<BlockPos, PendingRestock> EMPTY_FRIDGES = ServerState.track(new HashMap<>());

	private static final class Holder {
		static final AttachmentType<Double> APATHY = AttachmentRegistry.create(
				BackroomsMod.id("l13_apathy"),
				builder -> builder.initializer(() -> 0.0).persistent(Codec.DOUBLE)
						.syncWith(ByteBufCodecs.DOUBLE, AttachmentSyncPredicate.targetOnly()));
		static final AttachmentType<Integer> LINGER = AttachmentRegistry.create(
				BackroomsMod.id("l13_linger"),
				builder -> builder.initializer(() -> 0).persistent(Codec.INT)
						.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
	}

	private Level13Apathy() {
	}

	public static AttachmentType<Double> apathyType() {
		return Holder.APATHY;
	}

	public static AttachmentType<Integer> lingerType() {
		return Holder.LINGER;
	}

	public static void register() {
		apathyType();
		lingerType();
		PlayerTicks.register(Level13Apathy::tick);
	}

	public static Stage stageFor(double apathy) {
		if (apathy < THRESHOLD_LETHARGIC) return Stage.WARM_WATER;
		if (apathy < THRESHOLD_ATTACHED) return Stage.LETHARGIC;
		if (apathy < THRESHOLD_VANISH) return Stage.ATTACHED;
		return Stage.VANISHED;
	}

	public static double nextApathy(double current, boolean inApartment, boolean inBntgHub,
			boolean still, boolean movingInCorridor, double dtSeconds) {
		double delta = 0.0;
		if (inBntgHub) {
			delta = -0.60 * dtSeconds;
		} else if (inApartment) {
			delta = (still ? 0.45 : 0.25) * dtSeconds;
		} else if (movingInCorridor) {
			delta = -0.35 * dtSeconds;
		}
		return Math.max(0.0, Math.min(MAX, current + delta));
	}

	public static boolean shouldDrainAttachmentSanity(double apathy, double distanceFromRoom) {
		return apathy >= THRESHOLD_ATTACHED && distanceFromRoom > 15.0;
	}

	public static double get(Player player) {
		Double v = player.getAttached(apathyType());
		return v == null ? 0.0 : v;
	}

	public static void set(Player player, double apathy) {
		player.setAttached(apathyType(), Math.max(0.0, Math.min(MAX, apathy)));
	}

	public static void add(ServerPlayer player, double delta) {
		long now = player.level().getGameTime();
		if (delta > 0.0 && now < IMMUNE_UNTIL.getOrDefault(player.getUUID(), 0L)) {
			return;
		}
		set(player, get(player) + delta);
	}

	public static void grantImmunity(ServerPlayer player, int ticks) {
		IMMUNE_UNTIL.put(player.getUUID(), player.level().getGameTime() + ticks);
	}

	public static void scheduleFridgeRestock(ServerLevel level, BlockPos lowerPos, long readyAt) {
		EMPTY_FRIDGES.put(lowerPos.immutable(), new PendingRestock(level.dimension(), readyAt));
	}

	public static void processRestocks(ServerLevel level) {
		if (EMPTY_FRIDGES.isEmpty()) return;
		long now = level.getGameTime();
		List<BlockPos> done = new ArrayList<>();
		for (var entry : EMPTY_FRIDGES.entrySet()) {
			PendingRestock pending = entry.getValue();
			if (!pending.dimension().equals(level.dimension()) || now < pending.readyAt()) continue;
			BlockPos pos = entry.getKey();
			if (!level.isLoaded(pos)) continue;
			boolean observed = level.players().stream().anyMatch(p -> p.distanceToSqr(Vec3.atCenterOf(pos)) < 64.0);
			if (observed) continue;
			BlockState lower = level.getBlockState(pos);
			if (lower.is(Level13Blocks.FRIDGE)) {
				level.setBlock(pos, lower.setValue(Level13FridgeBlock.HALF, DoubleBlockHalf.LOWER)
						.setValue(Level13FridgeBlock.STOCKED, true), 3);
				BlockState upper = level.getBlockState(pos.above());
				if (upper.is(Level13Blocks.FRIDGE)) {
					level.setBlock(pos.above(), upper.setValue(Level13FridgeBlock.HALF, DoubleBlockHalf.UPPER)
							.setValue(Level13FridgeBlock.STOCKED, true), 3);
				}
			}
			done.add(pos);
		}
		for (BlockPos pos : done) EMPTY_FRIDGES.remove(pos);
	}

	/** Decision 3: max-apathy blackout -> -35 sanity and wake up disoriented in another vacant room on the same floor. */
	public static void triggerVanish(ServerPlayer player) {
		ServerLevel level = (ServerLevel) player.level();
		BlockPos at = player.blockPosition();
		Band band = Level13Plan.bandAt(at.getX());
		int story = Level13Plan.storyFromY(at.getY());
		int targetCellX = Level13Plan.cellOf(at.getX()) + 2;
		int targetCellZ = Level13Plan.cellOf(at.getZ()) + 1;
		int baseY = Level13Plan.floorY(story);

		// Pick open bedroom floor (lx=15, lz=17) inside target cell, falling back to corridor if destroyed
		double destX = targetCellX * Level13Plan.CELL + 15.5;
		double destY = baseY + 1.0;
		double destZ = targetCellZ * Level13Plan.CELL + 17.5;
		BlockPos candidate = BlockPos.containing(destX, destY, destZ);
		if (level.getBlockState(candidate.below()).isAir()
				|| level.getBlockState(candidate).blocksMotion()
				|| level.getBlockState(candidate.above()).blocksMotion()) {
			destX = targetCellX * Level13Plan.CELL + 1.5;
			destZ = targetCellZ * Level13Plan.CELL + 1.5;
		}
		// Keep inside the band
		if (Level13Plan.bandAt((int) Math.floor(destX)) != band) {
			destX = band.anchorX() + Level13Travel.ARRIVAL_X;
			destZ = Level13Travel.ARRIVAL_Z;
		}

		player.stopRiding();
		player.teleportTo(level, destX, destY, destZ, Set.of(), 180.0F, 0.0F, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0, true, false));
		PlayerRpg.drainSanity(player, 35.0F);
		set(player, 40.0);
		BOUND_ROOM.remove(player.getUUID());
		level.playSound(null, destX, destY, destZ, SoundEvents.PORTAL_AMBIENT, SoundSource.AMBIENT, 0.5F, 0.65F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.vanished").withStyle(ChatFormatting.GOLD));
	}

	private static void tick(ServerPlayer player) {
		if (player.tickCount % 20 != 0) return;

		if (!Level13.is(player.level())) {
			double left = get(player);
			if (left > 0.0) {
				if (left >= THRESHOLD_LETHARGIC && !player.isCreative() && !player.isSpectator()) {
					player.setAttached(lingerType(), LINGER_TICKS);
				}
				set(player, 0.0);
				BOUND_ROOM.remove(player.getUUID());
			}
			Integer linger = player.getAttached(lingerType());
			if (linger != null && linger > 0) {
				int next = Math.max(0, linger - 20);
				player.setAttached(lingerType(), next);
				if (next == 1800) {
					player.sendSystemMessage(Component.translatable("whisper.noclip_backrooms.l13.linger.0")
							.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
				} else if (next == 600) {
					player.sendSystemMessage(Component.translatable("whisper.noclip_backrooms.l13.linger.1")
							.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
				}
			}
			LAST_POS.remove(player.getUUID());
			return;
		}

		ServerLevel level = (ServerLevel) player.level();
		if (player.tickCount % 40 == 0) {
			processRestocks(level);
		}
		if (player.isCreative() || player.isSpectator()) {
			return;
		}

		BlockPos pos = player.blockPosition();
		int lx = Math.floorMod(pos.getX(), Level13Plan.CELL);
		int lz = Math.floorMod(pos.getZ(), Level13Plan.CELL);
		Zone zone = Level13Plan.zoneAt(lx, lz);
		boolean inApartment = zone == Zone.WEST_APT || zone == Zone.EAST_APT;
		boolean inBntgHub = Level13Outpost.inHub(pos);

		Vec3 prev = LAST_POS.put(player.getUUID(), player.position());
		boolean still = prev == null || prev.distanceToSqr(player.position()) < 0.04;
		boolean movingInCorridor = (zone == Zone.CORRIDOR || zone == Zone.STAIRWELL) && !still;

		double cur = get(player);
		long now = level.getGameTime();
		boolean immune = now < IMMUNE_UNTIL.getOrDefault(player.getUUID(), 0L);
		double updated = nextApathy(cur, inApartment && !immune, inBntgHub, still, movingInCorridor, 1.0);
		if (Math.abs(updated - cur) > 1e-4) {
			set(player, updated);
		}

		Stage stage = stageFor(updated);
		if (stage == Stage.WARM_WATER) {
			if (inApartment && player.tickCount % 200 == 0) {
				if (player.getFoodData().getFoodLevel() < 18) {
					player.getFoodData().eat(1, 0.2F);
				}
				PlayerRpg.restoreSanity(player, 0.5F);
			}
			BOUND_ROOM.remove(player.getUUID());
		} else if (stage == Stage.LETHARGIC) {
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 0, true, false));
			if (inApartment && zone != Zone.CORRIDOR) {
				maybeWhisper(player, now, "whisper.noclip_backrooms.l13.stay." + (pos.getZ() & 1));
			}
		} else if (stage == Stage.ATTACHED) {
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 0, true, false));
			BlockPos bound = BOUND_ROOM.get(player.getUUID());
			if (bound == null && inApartment && !inBntgHub) {
				bound = pos.immutable();
				BOUND_ROOM.put(player.getUUID(), bound);
			}
			if (bound != null && shouldDrainAttachmentSanity(updated, Math.sqrt(pos.distSqr(bound)))) {
				PlayerRpg.drainSanity(player, 0.6F);
				maybeWhisper(player, now, "whisper.noclip_backrooms.l13.attached");
			} else if (player.tickCount % 240 == 0) {
				maybeWhisper(player, now, "whisper.noclip_backrooms.l13.old_things");
			}
		} else if (updated >= MAX) {
			triggerVanish(player);
		}
	}

	private static void maybeWhisper(ServerPlayer player, long now, String key) {
		long last = LAST_WHISPER.getOrDefault(player.getUUID(), -9999L);
		if (now - last < 400L) return;
		LAST_WHISPER.put(player.getUUID(), now);
		player.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
	}
}
