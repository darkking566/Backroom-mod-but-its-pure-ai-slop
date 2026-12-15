package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.streamlife.CaveNewt;
import dev.noclip.backrooms.monsters.streamlife.CaveShrimp;
import dev.noclip.backrooms.monsters.streamlife.CaveStreamCritter;
import dev.noclip.backrooms.monsters.streamlife.EyelessFish;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Populates Level 8 ordinary water streams with tiny cave-stream life:
 * <ul>
 *   <li>Guaranteed resident colony in {@link Level8Landmarks#PATH} stream (3 Eyeless Cave Fish,
 *       3 Blind Cave Shrimp, 2 amphibious Cave Newts).</li>
 *   <li>Sparse ambient spawns in ordinary Level 8 cavern water streams outside side caves and landmarks,
 *       strictly excluding Almond Still Water ({@link Level8Blocks#STILL_WATER}).</li>
 * </ul>
 */
public final class Level8StreamLife {
	public static final String PATH_CRITTER_TAG = "noclip_backrooms.l8_path_stream_life";
	public static final String AMBIENT_CRITTER_TAG = "noclip_backrooms.l8_ambient_stream_life";
	public static final int PATH_FISH_TARGET = 3;
	public static final int PATH_SHRIMP_TARGET = 3;
	public static final int PATH_NEWT_TARGET = 2;
	private static final double PATH_NEAR_RANGE = 64.0;
	private static final int AMBIENT_LOCAL_CAP = 5;

	private Level8StreamLife() {
	}

	static void register() {
		PlayerTicks.register(Level8StreamLife::tick);
	}

	public static AABB pathBounds() {
		Level8Landmarks.Alcove a = Level8Landmarks.PATH;
		return new AABB(a.minX(), a.minY() - 1.0, a.minZ(), a.maxX() + 1.0, a.maxY() + 1.0, a.maxZ() + 1.0);
	}

	public static int pathCount(ServerLevel level) {
		return level.getEntitiesOfClass(CaveStreamCritter.class, pathBounds(),
				m -> m.isAlive() && m.entityTags().contains(PATH_CRITTER_TAG)).size();
	}

	private static void tick(ServerPlayer player) {
		if (player.tickCount % 25 != 0) return;
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level) || player.isSpectator()) return;

		maintainPathColony(level, player);
		spawnAmbientStreamLife(level, player);
	}

	private static void maintainPathColony(ServerLevel level, ServerPlayer tickingPlayer) {
		if (level.players().isEmpty() || level.players().getFirst() != tickingPlayer) return;
		Level8Landmarks.Alcove path = Level8Landmarks.PATH;
		Vec3 center = new Vec3((path.minX() + path.maxX()) * 0.5, path.minY() + 2.0, (path.minZ() + path.maxZ()) * 0.5);
		if (!level.isLoaded(BlockPos.containing(center))) return;
		if (level.players().stream().noneMatch(p -> !p.isSpectator() && p.position().distanceToSqr(center) < PATH_NEAR_RANGE * PATH_NEAR_RANGE)) {
			return;
		}
		AABB box = pathBounds();
		if (!entitiesLoaded(level, box)) return;

		List<BlockPos> streamWater = findPathWater(level, path);
		if (streamWater.isEmpty()) return;

		int fishHave = countTagged(level, box, EyelessFish.class, PATH_CRITTER_TAG);
		int shrimpHave = countTagged(level, box, CaveShrimp.class, PATH_CRITTER_TAG);
		int newtHave = countTagged(level, box, CaveNewt.class, PATH_CRITTER_TAG);

		int totalMissing = Math.max(0, PATH_FISH_TARGET - fishHave)
				+ Math.max(0, PATH_SHRIMP_TARGET - shrimpHave)
				+ Math.max(0, PATH_NEWT_TARGET - newtHave);
		if (totalMissing == 0) return;

		int cursor = 0;
		for (int i = fishHave; i < PATH_FISH_TARGET; i++) {
			spawnInPath(level, Monsters.EYELESS_FISH, pickWaterSpot(streamWater, cursor++, PATH_FISH_TARGET + PATH_SHRIMP_TARGET + PATH_NEWT_TARGET));
		}
		for (int i = shrimpHave; i < PATH_SHRIMP_TARGET; i++) {
			spawnInPath(level, Monsters.CAVE_SHRIMP, pickWaterSpot(streamWater, cursor++, PATH_FISH_TARGET + PATH_SHRIMP_TARGET + PATH_NEWT_TARGET));
		}
		for (int i = newtHave; i < PATH_NEWT_TARGET; i++) {
			spawnInPath(level, Monsters.CAVE_NEWT, pickWaterSpot(streamWater, cursor++, PATH_FISH_TARGET + PATH_SHRIMP_TARGET + PATH_NEWT_TARGET));
		}
	}

	private static BlockPos pickWaterSpot(List<BlockPos> streamWater, int slot, int totalSlots) {
		int idx = Math.min(streamWater.size() - 1, (slot * streamWater.size()) / Math.max(1, totalSlots));
		return streamWater.get(idx);
	}

	private static <T extends CaveStreamCritter> void spawnInPath(ServerLevel level, EntityType<T> type, BlockPos pos) {
		T critter = type.create(level, EntitySpawnReason.NATURAL);
		if (critter == null) return;
		critter.snapTo(pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
		critter.setPersistenceRequired();
		level.addFreshEntity(critter);
		critter.addTag(PATH_CRITTER_TAG);
	}

	private static void spawnAmbientStreamLife(ServerLevel level, ServerPlayer player) {
		RandomSource rng = level.getRandom();
		if (rng.nextInt(3) != 0) return;
		if (pathBounds().inflate(8.0).contains(player.position())) return;

		int nearby = level.getEntitiesOfClass(CaveStreamCritter.class, player.getBoundingBox().inflate(32.0), CaveStreamCritter::isAlive).size();
		if (nearby >= AMBIENT_LOCAL_CAP) return;

		BlockPos base = player.blockPosition();
		for (int tries = 0; tries < 14; tries++) {
			int dx = (rng.nextBoolean() ? 1 : -1) * (8 + rng.nextInt(17));
			int dz = (rng.nextBoolean() ? 1 : -1) * (8 + rng.nextInt(17));
			int dy = rng.nextInt(13) - 6;
			BlockPos pos = base.offset(dx, dy, dz);
			if (!isOrdinaryStreamWater(level, pos)) continue;
			if (Level8SideCaves.at(pos) != null || inLandmark(pos)) continue;

			int roll = rng.nextInt(5);
			EntityType<? extends CaveStreamCritter> type = roll < 2
					? Monsters.EYELESS_FISH
					: (roll < 4 ? Monsters.CAVE_SHRIMP : Monsters.CAVE_NEWT);
			CaveStreamCritter critter = type.create(level, EntitySpawnReason.NATURAL);
			if (critter == null) continue;
			critter.snapTo(pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5, rng.nextFloat() * 360.0F, 0.0F);
			if (!level.noCollision(critter)) continue;
			level.addFreshEntity(critter);
			critter.addTag(AMBIENT_CRITTER_TAG);
			return;
		}
	}

	private static boolean isOrdinaryStreamWater(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) return false;
		var state = level.getBlockState(pos);
		return state.is(Blocks.WATER) && !state.is(Level8Blocks.STILL_WATER) && level.getBlockState(pos.above()).isAir();
	}

	private static boolean inLandmark(BlockPos pos) {
		for (Level8Landmarks.Alcove a : Level8Landmarks.alcoves()) {
			if (pos.getX() >= a.minX() && pos.getX() <= a.maxX()
					&& pos.getZ() >= a.minZ() && pos.getZ() <= a.maxZ()) {
				return true;
			}
		}
		return false;
	}

	private static List<BlockPos> findPathWater(ServerLevel level, Level8Landmarks.Alcove path) {
		List<BlockPos> water = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(
				path.minX() + 1, path.minY(), path.minZ() + 1,
				path.maxX() - 1, path.maxY() - 2, path.maxZ() - 1)) {
			if (isOrdinaryStreamWater(level, pos)) {
				water.add(pos.immutable());
			}
		}
		return water;
	}

	private static <T extends CaveStreamCritter> int countTagged(ServerLevel level, AABB box, Class<T> cls, String tag) {
		return level.getEntitiesOfClass(cls, box, m -> m.isAlive() && m.entityTags().contains(tag)).size();
	}

	private static boolean entitiesLoaded(ServerLevel level, AABB box) {
		int minCx = Math.floorDiv((int) Math.floor(box.minX), 16);
		int maxCx = Math.floorDiv((int) Math.floor(box.maxX), 16);
		int minCz = Math.floorDiv((int) Math.floor(box.minZ), 16);
		int maxCz = Math.floorDiv((int) Math.floor(box.maxZ), 16);
		for (int cx = minCx; cx <= maxCx; cx++) {
			for (int cz = minCz; cz <= maxCz; cz++) {
				if (!level.areEntitiesLoaded(ChunkPos.pack(cx, cz))) return false;
			}
		}
		return true;
	}
}
