package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.level8.Level8SideCaves.Side;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.camocrawler.CamoCrawler;
import dev.noclip.backrooms.monsters.dunkling.Dunkling;
import dev.noclip.backrooms.monsters.landshrimp.LandShrimp;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Spawns and maintains the Arm Woodland ({@link Level8SideCaves#WOODLAND}) fauna:
 * Camo Crawlers (Entity 31), Woodland Dunklings (Entity 12), and amphibious Land Shrimp (Entity 20).
 */
public final class Level8Woodland {
	public static final String CAMO_CRAWLER_TAG = "noclip_backrooms.l8_woodland_camo_crawler";
	public static final String DUNKLING_TAG = "noclip_backrooms.l8_woodland_dunkling";
	public static final String LAND_SHRIMP_TAG = "noclip_backrooms.l8_woodland_land_shrimp";

	public static final int CAMO_CRAWLER_COUNT = 3;
	public static final int DUNKLING_COUNT = 3;
	public static final int LAND_SHRIMP_COUNT = 5;
	private static final double NEAR_RANGE = 56.0;

	private Level8Woodland() {
	}

	static void register() {
		PlayerTicks.register(Level8Woodland::tick);
	}

	public static AABB woodlandBounds() {
		Side s = Level8SideCaves.WOODLAND;
		int c = Level8Caves.CELL;
		int cx1 = s.walk()[0] + s.out().getStepX();
		int cx2 = s.walk()[0] + s.out().getStepX() * s.depth();
		int cz1 = s.walk()[2] + s.out().getStepZ();
		int cz2 = s.walk()[2] + s.out().getStepZ() * s.depth();
		int minCx = Math.min(cx1, cx2);
		int maxCx = Math.max(cx1, cx2);
		int minCz = Math.min(cz1, cz2);
		int maxCz = Math.max(cz1, cz2);
		return new AABB(minCx * c + 1, s.feet() - 6, minCz * c + 1, maxCx * c + c - 1, s.feet() + 18, maxCz * c + c - 1);
	}

	private static void tick(ServerPlayer player) {
		if (player.tickCount % 20 != 0) return;
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level) || player.isSpectator()) return;
		if (level.players().isEmpty() || level.players().getFirst() != player) return;

		Side s = Level8SideCaves.WOODLAND;
		Vec3 middle = s.middle();
		if (!level.isLoaded(BlockPos.containing(middle))) return;
		if (level.players().stream().noneMatch(p -> !p.isSpectator() && p.position().distanceToSqr(middle) < NEAR_RANGE * NEAR_RANGE)) {
			return;
		}

		AABB box = woodlandBounds();
		if (!entitiesLoaded(level, box)) return;

		if (level.getDifficulty() != Difficulty.PEACEFUL) {
			maintain(level, s, box, Monsters.CAMO_CRAWLER, CamoCrawler.class, CAMO_CRAWLER_TAG, CAMO_CRAWLER_COUNT,
					new int[][] {{-7, 30}, {8, 42}, {-6, 58}}, false, crawler -> crawler.setPersistenceRequired());
		}

		maintain(level, s, box, Monsters.DUNKLING, Dunkling.class, DUNKLING_TAG, DUNKLING_COUNT,
				new int[][] {{-5, 34}, {5, 48}, {6, 62}}, false, dunkling -> dunkling.setPersistenceRequired());

		maintain(level, s, box, Monsters.LAND_SHRIMP, LandShrimp.class, LAND_SHRIMP_TAG, LAND_SHRIMP_COUNT,
				new int[][] {{-4, 24}, {4, 28}, {-3, 40}, {3, 52}, {-5, 64}}, true, shrimp -> shrimp.setPersistenceRequired());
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

	private static <T extends Mob> void maintain(
			ServerLevel level,
			Side s,
			AABB box,
			EntityType<T> type,
			Class<T> clazz,
			String tag,
			int desired,
			int[][] spots,
			boolean allowWaterSurface,
			Consumer<T> setup) {
		int existing = level.getEntitiesOfClass(clazz, box, m -> m.isAlive() && m.entityTags().contains(tag)).size();
		for (int i = existing; i < desired; i++) {
			int[] off = spots[i % spots.length];
			int[] w = s.world(off[0], off[1]);
			T mob = type.create(level, EntitySpawnReason.NATURAL);
			if (mob == null) continue;

			boolean placed = false;
			for (int radius = 0; radius <= 4 && !placed; radius++) {
				for (int dx = -radius; dx <= radius && !placed; dx++) {
					for (int dz = -radius; dz <= radius && !placed; dz++) {
						if (radius > 0 && Math.abs(dx) != radius && Math.abs(dz) != radius) continue;
						int x = w[0] + dx;
						int z = w[1] + dz;
						int baseY = s.ground(x, z) + 1;
						BlockPos foot = new BlockPos(x, baseY, z);
						boolean floorOk = allowWaterSurface
								? (level.getBlockState(foot.below()).isSolid() || !level.getFluidState(foot.below()).isEmpty())
								: level.getBlockState(foot.below()).isSolid();
						if (!floorOk) continue;
						mob.snapTo(x + 0.5, baseY, z + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
						if (level.noCollision(mob)) {
							placed = true;
						}
					}
				}
			}
			if (!placed) {
				mob.snapTo(w[0] + 0.5, s.ground(w[0], w[1]) + 1, w[1] + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
			}
			setup.accept(mob);
			level.addFreshEntity(mob);
			mob.addTag(tag);
		}
	}

	public static int camoCrawlers(ServerLevel level) {
		return level.getEntitiesOfClass(CamoCrawler.class, woodlandBounds(), m -> m.isAlive() && m.entityTags().contains(CAMO_CRAWLER_TAG)).size();
	}

	public static int dunklings(ServerLevel level) {
		return level.getEntitiesOfClass(Dunkling.class, woodlandBounds(), m -> m.isAlive() && m.entityTags().contains(DUNKLING_TAG)).size();
	}

	public static int landShrimp(ServerLevel level) {
		return level.getEntitiesOfClass(LandShrimp.class, woodlandBounds(), m -> m.isAlive() && m.entityTags().contains(LAND_SHRIMP_TAG)).size();
	}
}
