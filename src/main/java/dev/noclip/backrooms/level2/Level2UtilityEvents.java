package dev.noclip.backrooms.level2;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.level2.Level2Plan.Room;
import dev.noclip.backrooms.level2.Level2Plan.RoomKind;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Zoned room ambience, four subtle micro-anomalies, and non-spoilery pipe telemetry clues for Level 2 utility rooms.
 * Uses only Level2Sounds.* and tracks all per-server state via ServerState.track.
 */
final class Level2UtilityEvents {
	private record TimedPos(BlockPos pos, long tick) {
	}

	private static final class PendingKnock {
		final double x;
		final double y;
		final double z;
		int remaining;
		long nextTick;

		PendingKnock(double x, double y, double z, int remaining, long nextTick) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.remaining = remaining;
			this.nextTick = nextTick;
		}
	}

	private static final Map<UUID, Long> LAST_AMBIENCE = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> LAST_KNOCK = ServerState.track(new HashMap<>());
	private static final Map<UUID, PendingKnock> PENDING_KNOCK = ServerState.track(new HashMap<>());
	private static final Map<UUID, TimedPos> LAST_VALVE_TURN = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> LAST_VALVE_HISS = ServerState.track(new HashMap<>());
	private static final Map<UUID, TimedPos> LAST_LOCKER_CLOSED = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> LAST_LOCKER_TRIGGER = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> LAST_GAUGE_JUMP = ServerState.track(new HashMap<>());

	private Level2UtilityEvents() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Level2UtilityEvents::tick);
	}

	static void recordValveTurn(ServerPlayer player, BlockPos pos, long tick) {
		LAST_VALVE_TURN.put(player.getUUID(), new TimedPos(pos.immutable(), tick));
	}

	static void recordLockerClosed(ServerPlayer player, BlockPos basePos, long tick) {
		LAST_LOCKER_CLOSED.put(player.getUUID(), new TimedPos(basePos.immutable(), tick));
	}

	private static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			UUID id = player.getUUID();
			if (!Level2.is(player.level())) {
				clearPlayerState(id);
				continue;
			}
			ServerLevel level = player.level();
			tickPendingKnock(level, id, now);
			if (Math.floorMod(now + player.getId(), 20L) != 0L) continue;

			long seed = Level2ChunkGenerator.planSeed(level.getChunkSource().randomState());
			tickZoneAmbience(level, player, seed, now);
			if (tryPhantomPipeKnock(level, player, now, false)) continue;
			if (tryPhantomValveHiss(level, player, now, false)) continue;
			tryPhantomCrewLocker(level, player, now, false);
		}
	}

	private static void clearPlayerState(UUID id) {
		LAST_AMBIENCE.remove(id);
		LAST_KNOCK.remove(id);
		PENDING_KNOCK.remove(id);
		LAST_VALVE_TURN.remove(id);
		LAST_VALVE_HISS.remove(id);
		LAST_LOCKER_CLOSED.remove(id);
		LAST_LOCKER_TRIGGER.remove(id);
		LAST_GAUGE_JUMP.remove(id);
	}

	private static void tickPendingKnock(ServerLevel level, UUID id, long now) {
		PendingKnock pending = PENDING_KNOCK.get(id);
		if (pending == null || now < pending.nextTick) return;
		RandomSource random = level.getRandom();
		level.playSound(null, pending.x, pending.y, pending.z, Level2Sounds.PIPE_KNOCK, SoundSource.AMBIENT,
				0.26F, 0.92F + random.nextFloat() * 0.12F);
		pending.remaining--;
		if (pending.remaining <= 0) {
			PENDING_KNOCK.remove(id);
		} else {
			pending.nextTick = now + 10L;
		}
	}

	private static void tickZoneAmbience(ServerLevel level, ServerPlayer player, long seed, long now) {
		UUID id = player.getUUID();
		long last = LAST_AMBIENCE.getOrDefault(id, -10000L);
		RandomSource random = level.getRandom();
		if (now - last < 220L + random.nextInt(140)) return;

		int px = player.getBlockX(), pz = player.getBlockZ();
		int rx = Math.floorDiv(px, Level2Plan.SIZE), rz = Math.floorDiv(pz, Level2Plan.SIZE);
		int lx = Math.floorMod(px, Level2Plan.SIZE), lz = Math.floorMod(pz, Level2Plan.SIZE);
		Level2Plan plan = Level2Plan.of(seed, rx, rz);
		int rIdx = plan.roomOf[Level2Plan.cell(lx / Level2Plan.CELL, lz / Level2Plan.CELL)];
		if (rIdx < 0) return;

		Room room = plan.rooms.get(rIdx);
		RoomKind kind = room.kind();
		int variant = Level2UtilityRooms.variant(seed, rx, rz, room);
		double sx = player.getX() + (random.nextDouble() - 0.5) * 4.0;
		double sy = Level2ChunkGenerator.FLOOR_Y + 2.0;
		double sz = player.getZ() + (random.nextDouble() - 0.5) * 4.0;

		SoundEvent sound = switch (kind) {
			case BOOSTER_PUMP_ROOM -> variant != 2
					? (random.nextInt(3) == 0 ? Level2Sounds.PIPE_KNOCK : Level2Sounds.HUM)
					: null;
			case STEAM_MANIFOLD_ROOM -> random.nextInt(4) == 0 ? Level2Sounds.PIPE_KNOCK : Level2Sounds.STEAM;
			case WATER_TREATMENT_ROOM -> Level2Sounds.DRIP;
			case MAINTENANCE_SHOP, CREW_BOOTH -> random.nextInt(5) == 0
					? (random.nextBoolean() ? Level2Sounds.PIPE_KNOCK : Level2Sounds.METAL_LATCH)
					: null;
			default -> null;
		};
		if (sound == null) return;
		float vol = (kind == RoomKind.MAINTENANCE_SHOP || kind == RoomKind.CREW_BOOTH) ? 0.16F : 0.24F;
		level.playSound(null, sx, sy, sz, sound, SoundSource.AMBIENT, vol, 0.9F + random.nextFloat() * 0.18F);
		LAST_AMBIENCE.put(id, now);
	}

	/** Micro-anomaly 1: three subtle metal pipe knocks behind a solitary player. */
	static boolean tryPhantomPipeKnock(ServerLevel level, ServerPlayer player, long now, boolean force) {
		UUID id = player.getUUID();
		long seed = Level2ChunkGenerator.planSeed(level.getChunkSource().randomState());
		RoomKind kind = Level2Layout.roomKindAt(seed, player.getBlockX(), player.getBlockZ());
		boolean alone = isAloneInRange(level, player, 18.0);
		long sinceLast = now - LAST_KNOCK.getOrDefault(id, -10000L);
		int roll = force ? 0 : level.getRandom().nextInt(100);
		if (!force && !Level2UtilityRooms.shouldTriggerPipeKnock(kind, alone, sinceLast, roll)) {
			return false;
		}
		Vec3 look = player.getLookAngle();
		double len = Math.hypot(look.x, look.z);
		double bx = len > 1e-4 ? -look.x / len : 0.0;
		double bz = len > 1e-4 ? -look.z / len : -1.0;
		double kx = player.getX() + bx * 4.0;
		double ky = Level2ChunkGenerator.FLOOR_Y + 2.2;
		double kz = player.getZ() + bz * 4.0;
		level.playSound(null, kx, ky, kz, Level2Sounds.PIPE_KNOCK, SoundSource.AMBIENT, 0.28F, 0.95F);
		PENDING_KNOCK.put(id, new PendingKnock(kx, ky, kz, 2, now + 10L));
		LAST_KNOCK.put(id, now);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.anomaly_pipe_knock"));
		return true;
	}

	/** Micro-anomaly 2: an untouched adjacent valve or trap vents briefly after you turn another valve and walk away. */
	static boolean tryPhantomValveHiss(ServerLevel level, ServerPlayer player, long now, boolean force) {
		UUID id = player.getUUID();
		TimedPos turn = LAST_VALVE_TURN.get(id);
		if (turn == null) return false;
		long seed = Level2ChunkGenerator.planSeed(level.getChunkSource().randomState());
		RoomKind kind = Level2Layout.roomKindAt(seed, player.getBlockX(), player.getBlockZ());
		long sinceTurn = now - turn.tick();
		double dist = Math.sqrt(turn.pos().distToCenterSqr(player.position()));
		long sinceHiss = now - LAST_VALVE_HISS.getOrDefault(id, -10000L);
		int roll = force ? 0 : level.getRandom().nextInt(100);
		if (!force && !Level2UtilityRooms.shouldTriggerValveHiss(kind, sinceTurn, dist, sinceHiss, roll)) {
			return false;
		}
		BlockPos hissPos = findAlternateSteamSpot(level, player.blockPosition(), turn.pos());
		if (hissPos == null) hissPos = turn.pos();
		level.playSound(null, hissPos, Level2Sounds.STEAM, SoundSource.BLOCKS, 0.42F, 1.05F);
		level.sendParticles(ParticleTypes.CLOUD,
				hissPos.getX() + 0.5, hissPos.getY() + 0.8, hissPos.getZ() + 0.5,
				8, 0.16, 0.16, 0.16, 0.02);
		LAST_VALVE_HISS.put(id, now);
		LAST_VALVE_TURN.remove(id);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.anomaly_valve_hiss"));
		return true;
	}

	/** Micro-anomaly 3: a freshly latched Crew Locker clicks quietly back ajar once you look away and step toward the exit. */
	static boolean tryPhantomCrewLocker(ServerLevel level, ServerPlayer player, long now, boolean force) {
		UUID id = player.getUUID();
		TimedPos closed = LAST_LOCKER_CLOSED.get(id);
		if (closed == null) return false;
		BlockPos basePos = closed.pos();
		BlockState lower = level.getBlockState(basePos);
		if (!lower.is(Level2Blocks.CREW_LOCKER_LOWER) || lower.getValue(Level2UtilityBlocks.OPEN)) {
			return false;
		}
		long seed = Level2ChunkGenerator.planSeed(level.getChunkSource().randomState());
		RoomKind kind = Level2Layout.roomKindAt(seed, player.getBlockX(), player.getBlockZ());
		double dist = Math.sqrt(basePos.distToCenterSqr(player.position()));
		boolean lookingAway = isLookingAway(player, basePos);
		long sinceClosed = now - closed.tick();
		long sinceTrigger = now - LAST_LOCKER_TRIGGER.getOrDefault(id, -10000L);
		int roll = force ? 0 : level.getRandom().nextInt(100);
		if (!force && !Level2UtilityRooms.shouldTriggerCrewLocker(kind, lookingAway, dist, sinceClosed, sinceTrigger, roll)) {
			return false;
		}
		level.setBlock(basePos, lower.setValue(Level2UtilityBlocks.OPEN, true), Block.UPDATE_ALL);
		BlockPos upperPos = basePos.above();
		BlockState upper = level.getBlockState(upperPos);
		if (upper.is(Level2Blocks.CREW_LOCKER_UPPER)) {
			level.setBlock(upperPos, upper.setValue(Level2UtilityBlocks.OPEN, true), Block.UPDATE_ALL);
		}
		level.playSound(null, basePos, Level2Sounds.METAL_LATCH, SoundSource.BLOCKS, 0.48F, 0.9F);
		LAST_LOCKER_TRIGGER.put(id, now);
		LAST_LOCKER_CLOSED.remove(id);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.anomaly_locker_ajar"));
		return true;
	}

	/** Micro-anomaly 4 & telemetry bridge: shows climate + compass landmark clue, and occasionally flickers the gauge needle. */
	static boolean tryGaugeNeedleJump(ServerLevel level, BlockPos pos, ServerPlayer player, int style) {
		long seed = Level2ChunkGenerator.planSeed(level.getChunkSource().randomState());
		int x = pos.getX(), z = pos.getZ();
		Level2Plan plan = Level2Layout.plan(seed, x, z);
		String climateKey = Level2UtilityRooms.sectorTelemetryKey(
				Level2Layout.hot(seed, x, z),
				Level2Layout.cold(seed, x, z),
				Level2Layout.gas(seed, x, z),
				plan.hotX >= 0,
				plan.coldX >= 0,
				plan.gasX >= 0);
		Level2UtilityRooms.LandmarkClue clue = Level2UtilityRooms.nearestLandmarkClue(seed, x, z);
		Component msg = clue != null
				? Component.translatable("message.noclip_backrooms.level2.utility.telemetry_with_clue",
						Component.translatable(climateKey),
						Component.translatable(clue.targetKey()),
						Component.translatable(clue.directionKey()),
						Component.translatable(clue.bandKey()))
				: Component.translatable(climateKey);
		player.sendOverlayMessage(msg);

		long now = level.getGameTime();
		UUID id = player.getUUID();
		long sinceJump = now - LAST_GAUGE_JUMP.getOrDefault(id, -10000L);
		boolean jumped = Level2UtilityRooms.shouldTriggerGaugeJump(style, sinceJump, level.getRandom().nextInt(100));
		level.playSound(null, pos, Level2Sounds.TERMINAL, SoundSource.BLOCKS, 0.45F, jumped ? 1.12F : 1.0F);
		if (jumped) {
			LAST_GAUGE_JUMP.put(id, now);
			level.playSound(null, pos, Level2Sounds.ELECTRIC_SHOCK, SoundSource.BLOCKS, 0.18F, 1.35F);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
					pos.getX() + 0.5, pos.getY() + 0.72, pos.getZ() + 0.5,
					6, 0.15, 0.15, 0.15, 0.02);
		}
		return jumped;
	}

	private static boolean isAloneInRange(ServerLevel level, ServerPlayer self, double range) {
		double maxSq = range * range;
		for (ServerPlayer other : level.players()) {
			if (other != self && other.distanceToSqr(self) <= maxSq) return false;
		}
		return true;
	}

	private static boolean isLookingAway(ServerPlayer player, BlockPos target) {
		Vec3 look = player.getLookAngle();
		double dx = target.getX() + 0.5 - player.getX();
		double dz = target.getZ() + 0.5 - player.getZ();
		double dLen = Math.hypot(dx, dz);
		double lLen = Math.hypot(look.x, look.z);
		if (dLen < 1e-4 || lLen < 1e-4) return false;
		double dot = (dx * look.x + dz * look.z) / (dLen * lLen);
		return dot < -0.25;
	}

	private static BlockPos findAlternateSteamSpot(ServerLevel level, BlockPos around, BlockPos exclude) {
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int dy = -1; dy <= 1; dy++) {
			for (int dx = -10; dx <= 10; dx++) {
				for (int dz = -10; dz <= 10; dz++) {
					cursor.set(around.getX() + dx, around.getY() + dy, around.getZ() + dz);
					if (cursor.equals(exclude)) continue;
					BlockState st = level.getBlockState(cursor);
					if (st.is(Level2Blocks.HANDWHEEL_MANIFOLD) || st.is(Level2Blocks.STEAM_TRAP_UNIT)) {
						return cursor.immutable();
					}
				}
			}
		}
		return null;
	}
}
