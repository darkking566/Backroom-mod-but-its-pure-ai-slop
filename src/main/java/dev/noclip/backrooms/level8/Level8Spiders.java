package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.level8.Level8SideCaves.Side;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.arachnid.CaveArachnidSwarm;
import dev.noclip.backrooms.monsters.arachnid.GlyphScorpion;
import dev.noclip.backrooms.monsters.troglosidae.Troglosidae;
import dev.noclip.backrooms.monsters.troglosidae.TroglosidaeWebs;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Spawns and maintains the arachnid colonies inside Level 8's spider nests ({@link Level8SideCaves#SPIDERS})
 * and the Veiled glyph scorpions around the Masked Church ruins ({@link Level8SideCaves#CHURCH}).
 */
final class Level8Spiders {
	static final String NEST_TAG = "noclip_backrooms.l8_nest_spider";
	static final String SWARM_TAG = "noclip_backrooms.l8_nest_swarm";
	static final String SCORPION_NEST_TAG = "noclip_backrooms.l8_nest_scorpion";
	static final String SCORPION_CHURCH_TAG = "noclip_backrooms.l8_church_scorpion";
	static final int COLONY_SIZE = 4;
	static final int SWARM_COLONY_SIZE = 3;
	static final int NEST_SCORPION_SIZE = 2;
	static final int CHURCH_SCORPION_SIZE = 2;
	private static final double NEAR_RANGE = 42.0;

	private static final class State {
		boolean initialWebsWoven;
	}

	private static final Map<ServerLevel, State> STATES = ServerState.track(new WeakHashMap<>());

	private Level8Spiders() {
	}

	static void register() {
		PlayerTicks.register(Level8Spiders::tick);
	}

	static AABB cellBounds(Side s) {
		int c = Level8Caves.CELL;
		int cx = s.walk()[0] + s.out().getStepX();
		int cz = s.walk()[2] + s.out().getStepZ();
		return new AABB(cx * c + 1, s.feet() - 5, cz * c + 1, cx * c + c - 1, s.feet() + 12, cz * c + c - 1);
	}

	static AABB nestBounds() {
		return cellBounds(Level8SideCaves.SPIDERS);
	}

	static AABB churchBounds() {
		return cellBounds(Level8SideCaves.CHURCH);
	}

	static BlockPos nestThreshold() {
		Side s = Level8SideCaves.SPIDERS;
		return BlockPos.containing(s.worldVec(0, s.first(), s.feet()));
	}

	private static void tick(ServerPlayer player) {
		if (player.tickCount % 20 != 0) return;
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level) || player.isSpectator()) return;
		if (level.players().isEmpty() || level.players().getFirst() != player) return;
		if (level.getDifficulty() == Difficulty.PEACEFUL) return;

		tickSpiderNests(level);
		tickChurchScorpions(level);
	}

	private static void tickSpiderNests(ServerLevel level) {
		Side s = Level8SideCaves.SPIDERS;
		Vec3 middle = s.middle();
		if (!isNearReady(level, s, middle)) return;

		State state = STATES.computeIfAbsent(level, l -> new State());
		AABB box = nestBounds();
		BlockPos threshold = nestThreshold();
		if (!entitiesLoaded(level, box)) return;

		if (!state.initialWebsWoven) {
			state.initialWebsWoven = true;
			// Pre-weave sprawling cobweb blankets on perimeter walls, egg sacs, deep back wall, and high vaulted ceiling
			for (int[] off : new int[][] {{-10, 26}, {10, 26}, {-11, 33}, {11, 33}, {-8, 40}, {8, 40}}) {
				int[] w = s.world(off[0], off[1]);
				BlockPos anchor = new BlockPos(w[0], s.ground(w[0], w[1]) + 2, w[1]);
				TroglosidaeWebs.weaveNestCluster(level, box, threshold, anchor, 22, level.getRandom());
			}
			int[] backWall = s.world(0, 42);
			TroglosidaeWebs.weaveNestCluster(level, box, threshold,
					new BlockPos(backWall[0], s.ground(backWall[0], backWall[1]) + 3, backWall[1]), 26, level.getRandom());
			for (int[] off : new int[][] {{0, 32}, {0, 37}}) {
				int[] w = s.world(off[0], off[1]);
				BlockPos ceiling = new BlockPos(w[0], s.roof(w[0], w[1]) - 1, w[1]);
				TroglosidaeWebs.weaveNestCluster(level, box, threshold, ceiling, 24, level.getRandom());
			}
		}

		maintainColony(level, s, box, Monsters.TROGLOSIDAE, Troglosidae.class, NEST_TAG, COLONY_SIZE,
				new int[][] {{-5, 29}, {5, 29}, {-3, 35}, {3, 34}}, spider -> {
					spider.setNestHome(box, threshold);
					spider.setPersistenceRequired();
				}, spider -> spider.weaveInitialNest(level));

		maintainColony(level, s, box, Monsters.CAVE_ARACHNID_SWARM, CaveArachnidSwarm.class, SWARM_TAG, SWARM_COLONY_SIZE,
				new int[][] {{-7, 25}, {7, 25}, {0, 32}}, swarm -> {
					swarm.setNestHome(box);
					swarm.setPersistenceRequired();
				}, null);

		maintainColony(level, s, box, Monsters.GLYPH_SCORPION, GlyphScorpion.class, SCORPION_NEST_TAG, NEST_SCORPION_SIZE,
				new int[][] {{-4, 39}, {4, 38}}, scorpion -> {
					scorpion.setTerritory(box);
					scorpion.setPersistenceRequired();
				}, null);
	}

	private static void tickChurchScorpions(ServerLevel level) {
		Side s = Level8SideCaves.CHURCH;
		Vec3 middle = s.middle();
		if (!isNearReady(level, s, middle)) return;

		AABB box = churchBounds();
		if (!entitiesLoaded(level, box)) return;

		maintainColony(level, s, box, Monsters.GLYPH_SCORPION, GlyphScorpion.class, SCORPION_CHURCH_TAG, CHURCH_SCORPION_SIZE,
				new int[][] {{-5, 39}, {5, 39}}, scorpion -> {
					scorpion.setTerritory(box);
					scorpion.setPersistenceRequired();
				}, null);
	}

	private static boolean isNearReady(ServerLevel level, Side s, Vec3 middle) {
		if (!level.isLoaded(BlockPos.containing(middle))) return false;
		return level.players().stream().anyMatch(p -> !p.isSpectator() && p.position().distanceToSqr(middle) < NEAR_RANGE * NEAR_RANGE);
	}

	private static boolean entitiesLoaded(ServerLevel level, AABB box) {
		int minCx = Math.floorDiv((int) Math.floor(box.minX), 16);
		int maxCx = Math.floorDiv((int) Math.ceil(box.maxX), 16);
		int minCz = Math.floorDiv((int) Math.floor(box.minZ), 16);
		int maxCz = Math.floorDiv((int) Math.ceil(box.maxZ), 16);
		for (int cx = minCx; cx <= maxCx; cx++) {
			for (int cz = minCz; cz <= maxCz; cz++) {
				if (!level.areEntitiesLoaded(ChunkPos.pack(cx, cz))) return false;
			}
		}
		return true;
	}

	private static <T extends Mob> void maintainColony(
			ServerLevel level,
			Side side,
			AABB box,
			EntityType<T> type,
			Class<T> clazz,
			String tag,
			int cap,
			int[][] spots,
			Consumer<T> configureBeforeAdd,
			Consumer<T> afterAdd) {
		var existing = level.getEntitiesOfClass(clazz, box.inflate(8.0),
				mob -> mob.isAlive() && mob.entityTags().contains(tag));
		int needed = cap - existing.size();
		if (needed <= 0) return;

		int[] deltas = {0, 1, -1, 2, -2};
		for (int i = 0; i < spots.length && needed > 0; i++) {
			int[] off = spots[(i + level.getRandom().nextInt(spots.length)) % spots.length];
			int[] base = side.world(off[0], off[1]);
			T mob = type.create(level, EntitySpawnReason.NATURAL);
			if (mob == null) continue;
			boolean placed = false;
			for (int dx : deltas) {
				for (int dz : deltas) {
					int x = base[0] + dx, z = base[1] + dz;
					int gy = side.ground(x, z);
					BlockPos feet = new BlockPos(x, gy + 1, z);
					if (!level.hasChunkAt(feet)
							|| !level.getBlockState(feet.below()).blocksMotion()
							|| level.getBlockState(feet).is(Blocks.WATER)
							|| level.getBlockState(feet.below()).is(Blocks.WATER)) {
						continue;
					}
					mob.snapTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
					if (level.noCollision(mob)) {
						placed = true;
						break;
					}
				}
				if (placed) break;
			}
			if (!placed) continue;
			configureBeforeAdd.accept(mob);
			level.addFreshEntity(mob);
			mob.addTag(tag);
			if (afterAdd != null) afterAdd.accept(mob);
			needed--;
		}
	}

	static int count(ServerLevel level) {
		return level.getEntitiesOfClass(Troglosidae.class, nestBounds().inflate(6.0),
				mob -> mob.isAlive() && mob.entityTags().contains(NEST_TAG)).size();
	}

	static int swarmsInNest(ServerLevel level) {
		return level.getEntitiesOfClass(CaveArachnidSwarm.class, nestBounds().inflate(6.0),
				mob -> mob.isAlive() && mob.entityTags().contains(SWARM_TAG)).size();
	}

	static int scorpionsInNest(ServerLevel level) {
		return level.getEntitiesOfClass(GlyphScorpion.class, nestBounds().inflate(6.0),
				mob -> mob.isAlive() && mob.entityTags().contains(SCORPION_NEST_TAG)).size();
	}

	static int scorpionsInChurch(ServerLevel level) {
		return level.getEntitiesOfClass(GlyphScorpion.class, churchBounds().inflate(6.0),
				mob -> mob.isAlive() && mob.entityTags().contains(SCORPION_CHURCH_TAG)).size();
	}

	static int websInNest(ServerLevel level) {
		AABB box = nestBounds();
		int minX = (int) Math.floor(box.minX), maxX = (int) Math.ceil(box.maxX);
		int minY = (int) Math.floor(box.minY), maxY = (int) Math.ceil(box.maxY);
		int minZ = (int) Math.floor(box.minZ), maxZ = (int) Math.ceil(box.maxZ);
		int webs = 0;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				for (int z = minZ; z <= maxZ; z++) {
					pos.set(x, y, z);
					if (level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.COBWEB)) webs++;
				}
			}
		}
		return webs;
	}
}
