package dev.noclip.backrooms.level3;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.level3.Level3Layout.Kind;
import dev.noclip.backrooms.level3.Level3Layout.Tile;
import dev.noclip.backrooms.level3.Level3Plan.HallKind;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Phase 4 zoned industrial ambience and restrained cross-space micro-anomalies for Level 3 station rooms.
 * All stateful cooldown maps are registered via ServerState.track(...).
 */
final class Level3StationEvents {
	private static final Map<UUID, Integer> NEXT_AMBIENCE = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> NEXT_ANOMALY = ServerState.track(new HashMap<>());

	private Level3StationEvents() {
	}

	static void tickPlayer(ServerLevel level, ServerPlayer player, long seed, int now) {
		if (player.isSpectator() || now % 40 != 0) return;

		RandomSource rng = level.getRandom();
		Tile tile = Level3Layout.tile(seed, player.getBlockX(), player.getBlockZ());
		HallKind roomKind = (tile.kind() == Kind.HALL && tile.hall() != null) ? tile.hall().kind() : null;

		if (roomKind != null && now >= NEXT_AMBIENCE.computeIfAbsent(player.getUUID(), k -> now + 100)) {
			boolean played = switch (roomKind) {
				case TRANSFORMER_BAY -> {
					level.playSound(null, player.getX(), player.getY(), player.getZ(),
							Level3Sounds.HUM, SoundSource.AMBIENT, 0.50F, 0.52F);
					yield true;
				}
				case PUMP_ROOM -> {
					level.playSound(null, player.getX(), player.getY(), player.getZ(),
							Level3Sounds.SLUDGE, SoundSource.AMBIENT, 0.36F, 0.78F);
					level.playSound(null, player.getX(), player.getY(), player.getZ(),
							Level3Sounds.HUM, SoundSource.AMBIENT, 0.25F, 0.64F);
					yield true;
				}
				case CONTROL_ROOM -> {
					if (rng.nextBoolean()) {
						level.playSound(null, player.getX(), player.getY(), player.getZ(),
								Level3Sounds.CRACKLE, SoundSource.AMBIENT, 0.26F, 1.08F);
					} else {
						level.playSound(null, player.getX(), player.getY(), player.getZ(),
								SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.AMBIENT, 0.24F, 0.85F);
					}
					yield true;
				}
				default -> false;
			};
			NEXT_AMBIENCE.put(player.getUUID(), now + (played ? 20 * (8 + rng.nextInt(6)) : 100));
		}

		if (player.isCreative() || roomKind == null) return;
		if (Level3Events.nearSafety(seed, player.getBlockX(), player.getBlockZ())) return;
		if (now < NEXT_ANOMALY.computeIfAbsent(player.getUUID(), k -> now + 20 * 60)) return;

		BlockPos fired = switch (roomKind) {
			case CONTROL_ROOM -> rng.nextInt(100) < 18 ? tryControlNeedleSpike(level, player, true) : null;
			case PUMP_ROOM -> rng.nextInt(100) < 18 ? tryPhantomValveRelease(level, player) : null;
			case LOCKER_ROOM -> rng.nextInt(100) < 18
					? (rng.nextBoolean() ? tryPhantomLockerDoor(level, player) : tryTimeclockPunch(level, player))
					: null;
			default -> null;
		};
		NEXT_ANOMALY.put(player.getUUID(), now + (fired != null ? 20 * (120 + rng.nextInt(60)) : 20 * 25));
	}

	/** Control-room needle spike: triggers brief alarm crackle & spark when the player isn't staring at it. */
	static BlockPos tryControlNeedleSpike(ServerLevel level, ServerPlayer player) {
		return tryControlNeedleSpike(level, player, false);
	}

	private static BlockPos tryControlNeedleSpike(ServerLevel level, ServerPlayer player, boolean requireLookingAway) {
		BlockPos around = player.blockPosition();
		BlockPos found = findMatchingAtHeight(level, around, Level3Blocks.STATION_CONTROL_DESK,
				Level3ChunkGenerator.FLOOR_Y + 1, 10, st -> true);
		if (found == null) {
			found = findMatchingAtHeight(level, around, Level3Blocks.STATION_GRID_BOARD,
					Level3ChunkGenerator.FLOOR_Y + 2, 10, st -> true);
		}
		if (found == null) return null;
		if (requireLookingAway && isLookingAt(player, found)) return null;

		level.playSound(null, found, Level3Sounds.CRACKLE, SoundSource.BLOCKS, 0.70F, 1.18F);
		level.playSound(null, found, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.55F, 0.72F);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
				found.getX() + 0.5, found.getY() + 0.9, found.getZ() + 0.5,
				8, 0.22, 0.12, 0.22, 0.03);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.anomaly_needle_spike"));
		return found;
	}

	/** Phantom valve release: flips a closed red gate valve OPEN with a pressurized steam/sludge hiss. */
	static BlockPos tryPhantomValveRelease(ServerLevel level, ServerPlayer player) {
		BlockPos found = findMatchingAtHeight(level, player.blockPosition(), Level3Blocks.STATION_RED_VALVE,
				Level3ChunkGenerator.FLOOR_Y + 2, 10, st -> !st.getValue(Level3StationBlocks.OPEN));
		if (found == null) return null;
		BlockState st = level.getBlockState(found);
		level.setBlock(found, st.setValue(Level3StationBlocks.OPEN, true), 3);
		level.playSound(null, found, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.75F, 0.92F);
		level.playSound(null, found, Level3Sounds.SLUDGE, SoundSource.BLOCKS, 0.45F, 1.08F);
		level.sendParticles(ParticleTypes.CLOUD,
				found.getX() + 0.5, found.getY() + 0.5, found.getZ() + 0.5,
				8, 0.18, 0.15, 0.18, 0.02);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.anomaly_valve"));
		return found;
	}

	/** Phantom locker door: opens a closed twin locker (both lower and upper halves) behind the scenes. */
	static BlockPos tryPhantomLockerDoor(ServerLevel level, ServerPlayer player) {
		BlockPos found = findMatchingAtHeight(level, player.blockPosition(), Level3Blocks.STATION_LOCKER,
				Level3ChunkGenerator.FLOOR_Y + 1, 10, st -> !st.getValue(Level3StationBlocks.OPEN));
		if (found == null) return null;
		BlockState st = level.getBlockState(found);
		boolean isUpper = st.getValue(Level3StationBlocks.UPPER);
		level.setBlock(found, st.setValue(Level3StationBlocks.OPEN, true), 3);
		BlockPos matePos = isUpper ? found.below() : found.above();
		BlockState mate = level.getBlockState(matePos);
		if (mate.is(Level3Blocks.STATION_LOCKER) && mate.getValue(Level3StationBlocks.UPPER) == !isUpper) {
			level.setBlock(matePos, mate.setValue(Level3StationBlocks.OPEN, true), 3);
		}
		level.playSound(null, found, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.72F, 1.02F);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.anomaly_locker"));
		return found;
	}

	/** Phantom shift timeclock punch: an unstaffed mechanical timeclock stamps on its own nearby. */
	static BlockPos tryTimeclockPunch(ServerLevel level, ServerPlayer player) {
		BlockPos found = findMatchingAtHeight(level, player.blockPosition(), Level3Blocks.STATION_TIMECLOCK,
				Level3ChunkGenerator.FLOOR_Y + 2, 10, st -> true);
		if (found == null) return null;
		level.playSound(null, found, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.75F, 1.25F);
		level.playSound(null, found, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.35F, 0.75F);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.anomaly_timeclock"));
		return found;
	}

	private static boolean isLookingAt(ServerPlayer player, BlockPos pos) {
		Vec3 look = player.getLookAngle();
		double lh = Math.hypot(look.x, look.z);
		if (lh <= 1.0E-4) return false;
		double dx = pos.getX() + 0.5 - player.getX();
		double dz = pos.getZ() + 0.5 - player.getZ();
		double dh = Math.hypot(dx, dz);
		if (dh <= 1.0E-4) return false;
		double dot = (look.x * dx + look.z * dz) / (lh * dh);
		return dot >= -0.20;
	}

	private static BlockPos findMatchingAtHeight(ServerLevel level, BlockPos center, Block block, int y,
			int radius, Predicate<BlockState> predicate) {
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				cursor.set(center.getX() + dx, y, center.getZ() + dz);
				if (!level.isLoaded(cursor)) continue;
				BlockState st = level.getBlockState(cursor);
				if (!st.is(block) || !predicate.test(st)) continue;
				double d2 = dx * dx + dz * dz;
				if (d2 < bestDist) {
					bestDist = d2;
					best = cursor.immutable();
				}
			}
		}
		return best;
	}
}
