package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.level8.Level8SideCaves.Side;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.favoredbird.FavoredBird;
import dev.noclip.backrooms.monsters.mothbrood.MothLarva;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Spawns and maintains Neo Moville ({@link Level8SideCaves#MOVILE}) ecosystem:
 * floating bioluminescent Favored Birds (Entity 37) hovering above the sulfur bacterial mats,
 * plus resident Moth Larvae prey when difficulty is not Peaceful.
 */
public final class Level8Movile {
	public static final String FAVORED_BIRD_TAG = "noclip_backrooms.l8_movile_favored_bird";
	public static final String MOTH_PREY_TAG = "noclip_backrooms.l8_movile_moth_prey";
	public static final int BIRD_COUNT = 4;
	public static final int LARVA_PREY_COUNT = 2;
	private static final double NEAR_RANGE = 54.0;

	private Level8Movile() {
	}

	static void register() {
		PlayerTicks.register(Level8Movile::tick);
	}

	public static AABB movileBounds() {
		Side s = Level8SideCaves.MOVILE;
		int c = Level8Caves.CELL;
		int cx1 = s.walk()[0] + s.out().getStepX();
		int cx2 = s.walk()[0] + s.out().getStepX() * s.depth();
		int cz1 = s.walk()[2] + s.out().getStepZ();
		int cz2 = s.walk()[2] + s.out().getStepZ() * s.depth();
		return new AABB(
				Math.min(cx1, cx2) * c + 1, s.feet() - 5, Math.min(cz1, cz2) * c + 1,
				Math.max(cx1, cx2) * c + c - 1, s.feet() + 16, Math.max(cz1, cz2) * c + c - 1);
	}

	private static void tick(ServerPlayer player) {
		if (player.tickCount % 20 != 0) return;
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level) || player.isSpectator()) return;
		if (level.players().isEmpty() || level.players().getFirst() != player) return;

		Side s = Level8SideCaves.MOVILE;
		Vec3 middle = s.middle();
		if (!level.isLoaded(BlockPos.containing(middle))) return;
		if (level.players().stream().noneMatch(p -> !p.isSpectator() && p.position().distanceToSqr(middle) < NEAR_RANGE * NEAR_RANGE)) {
			return;
		}

		AABB box = movileBounds();
		if (!entitiesLoaded(level, box)) return;

		maintainBirds(level, s, box);
		if (level.getDifficulty() != Difficulty.PEACEFUL) {
			maintainLarvae(level, s, box);
		}
	}

	private static void maintainBirds(ServerLevel level, Side s, AABB box) {
		int existing = level.getEntitiesOfClass(FavoredBird.class, box, m -> m.isAlive() && m.entityTags().contains(FAVORED_BIRD_TAG)).size();
		int[][] spots = {{-5, 26}, {5, 36}, {-6, 50}, {6, 62}};
		for (int i = existing; i < BIRD_COUNT; i++) {
			int[] off = spots[i % spots.length];
			int[] w = s.world(off[0], off[1]);
			FavoredBird bird = Monsters.FAVORED_BIRD.create(level, EntitySpawnReason.NATURAL);
			if (bird == null) continue;
			boolean placed = false;
			for (int radius = 0; radius <= 3 && !placed; radius++) {
				for (int dx = -radius; dx <= radius && !placed; dx++) {
					for (int dz = -radius; dz <= radius && !placed; dz++) {
						int x = w[0] + dx;
						int z = w[1] + dz;
						double y = Math.min(s.roof(x, z) - 2.0, s.ground(x, z) + 3.2);
						bird.snapTo(x + 0.5, y, z + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
						if (level.noCollision(bird)) {
							placed = true;
						}
					}
				}
			}
			if (!placed) {
				bird.snapTo(w[0] + 0.5, s.ground(w[0], w[1]) + 3.0, w[1] + 0.5, 0.0F, 0.0F);
			}
			bird.setFemale(i != 1);
			bird.setPersistenceRequired();
			level.addFreshEntity(bird);
			bird.addTag(FAVORED_BIRD_TAG);
		}
	}

	private static void maintainLarvae(ServerLevel level, Side s, AABB box) {
		int existing = level.getEntitiesOfClass(MothLarva.class, box, m -> m.isAlive() && m.entityTags().contains(MOTH_PREY_TAG)).size();
		int[][] spots = {{-8, 30}, {8, 54}};
		for (int i = existing; i < LARVA_PREY_COUNT; i++) {
			int[] off = spots[i % spots.length];
			int[] w = s.world(off[0], off[1]);
			MothLarva larva = Monsters.MOTH_LARVA.create(level, EntitySpawnReason.NATURAL);
			if (larva == null) continue;
			int y = s.ground(w[0], w[1]) + 1;
			larva.snapTo(w[0] + 0.5, y, w[1] + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
			if (!level.noCollision(larva)) continue;
			larva.setPersistenceRequired();
			level.addFreshEntity(larva);
			larva.addTag(MOTH_PREY_TAG);
		}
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

	public static int favoredBirds(ServerLevel level) {
		return level.getEntitiesOfClass(FavoredBird.class, movileBounds(), m -> m.isAlive() && m.entityTags().contains(FAVORED_BIRD_TAG)).size();
	}
}
