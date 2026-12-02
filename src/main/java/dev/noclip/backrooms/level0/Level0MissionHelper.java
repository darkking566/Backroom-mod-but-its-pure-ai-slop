package dev.noclip.backrooms.level0;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Pure-math Level 0 mission helpers exposed outside the package so {@link dev.noclip.backrooms.core.field.Evidence}
 * and {@link dev.noclip.backrooms.core.story.Missions} can detect zones and compute compass coordinates without
 * loading distant chunks or breaking {@link Maze} encapsulation.
 */
public final class Level0MissionHelper {
	private static final int SEARCH_CELL_RADIUS = 36;

	private Level0MissionHelper() {
	}

	/** Returns the mission scene identifier at {@code pos} in Level 0, or null if in a standard hall. */
	public static String sceneAt(ServerLevel level, BlockPos pos) {
		long seed = Level0ChunkGenerator.mazeSeed(level.getChunkSource().randomState());
		int x = pos.getX(), z = pos.getZ();
		if (ManilaRoomPlan.roomAtBlock(seed, x, z) != null) return "manila_room";
		Maze.Zone zone = Maze.zoneAt(seed, x, z);
		return switch (zone) {
			case PITS -> "pitfalls";
			case CHASM -> "chasm_rift";
			case RED_ROOM -> "red_room_altar";
			default -> null;
		};
	}

	/**
	 * Finds the nearest pure-math target center {@code [x, z]} for a Level 0 scene feature
	 * without loading any chunks.
	 */
	public static int[] findNearestFeature(ServerLevel level, int px, int pz, String featureId) {
		// Level 0 is one Stage repeated without edges (Level0Space): only the region's centre Stage is real, every other
		// Stage is a copy of it, and walking over an edge carries the player back by a whole Stage. So look for the
		// feature in the centre Stage only and point along the shortest way round the torus: the hint then keeps pointing
		// at the same place however often the player crosses an edge (before, it chose a copy past the edge, which turned
		// behind the player once they were carried back).
		long seed = Level0ChunkGenerator.mazeSeed(level.getChunkSource().randomState());
		int originX = Level0Space.template(px) - Math.floorMod(px, Level0Space.PERIOD);
		int originZ = Level0Space.template(pz) - Math.floorMod(pz, Level0Space.PERIOD);
		int cells = Level0Space.PERIOD / Maze.CELL;
		Maze.Zone targetZone = switch (featureId) {
			case "red_room_altar" -> Maze.Zone.RED_ROOM;
			case "pitfalls" -> Maze.Zone.PITS;
			case "chasm_rift" -> Maze.Zone.CHASM;
			default -> null;
		};
		if (targetZone == null && !"manila_room".equals(featureId)) return null;
		double best = Double.MAX_VALUE, bestPoi = Double.MAX_VALUE;
		int[] found = null, foundPoi = null;
		for (int i = 0; i < cells; i++) {
			for (int j = 0; j < cells; j++) {
				int cx = Math.floorDiv(originX, Maze.CELL) + i, cz = Math.floorDiv(originZ, Maze.CELL) + j;
				int tx, tz;
				boolean poi = false;
				if (targetZone == null) {
					ManilaRoomPlan.Room room = ManilaRoomPlan.roomForCell(seed, cx, cz);
					if (room == null) continue;
					tx = (room.cx0() + 1) * Maze.CELL + 5;
					tz = (room.cz0() + 1) * Maze.CELL + 5;
				} else {
					if (Maze.zoneAt(seed, cx * Maze.CELL + 1, cz * Maze.CELL + 1) != targetZone) continue;
					poi = targetZone == Maze.Zone.RED_ROOM && ZonePoiPlan.isRedRoomPoiCell(seed, cx, cz);
					tx = cx * Maze.CELL + Maze.CELL / 2;
					tz = cz * Maze.CELL + Maze.CELL / 2;
				}
				double dx = Level0Space.nearest(tx - px), dz = Level0Space.nearest(tz - pz);
				double d = dx * dx + dz * dz;
				int[] at = {px + (int) Math.round(dx), pz + (int) Math.round(dz)};
				if (d < best) {
					best = d;
					found = at;
				}
				if (poi && d < bestPoi) {
					bestPoi = d;
					foundPoi = at;
				}
			}
		}
		// The red room's altar if there is one, else the nearest red room cell.
		return foundPoi != null ? foundPoi : found;
	}

	private static long distSq(int x0, int z0, int x1, int z1) {
		long dx = (long) x1 - x0;
		long dz = (long) z1 - z0;
		return dx * dx + dz * dz;
	}

	/** Verifies inside a bootstrapped server/test that fast column fill matches worldBlockAt bit-for-bit. */
	public static boolean verifyColumnMatchesWorld(long seed, int x, int z) {
		var col = new net.minecraft.world.level.block.state.BlockState[Level0ChunkGenerator.HEIGHT];
		Level0ChunkGenerator.fillColumnStates(seed, x, z, col);
		for (int i = 0; i < Level0ChunkGenerator.HEIGHT; i++) {
			int y = Level0ChunkGenerator.MIN_Y + i;
			if (!col[i].equals(Level0ChunkGenerator.worldBlockAt(seed, x, y, z))) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Where the wanderer keeps shop once he has shown the way (core.story.Wanderer; the user, 2026-12-01): inside the
	 * Manila Room of the Stage at (x, z), a few steps off its middle. The column only: the caller finds the floor.
	 */
	public static BlockPos manilaShop(ServerLevel level, int x, int z) {
		long seed = Level0ChunkGenerator.mazeSeed(level.getChunkSource().randomState());
		int stageBlocks = ManilaRoomPlan.REGION_SECTORS * Maze.SECTOR * Maze.CELL;
		ManilaRoomPlan.Room room = ManilaRoomPlan.roomInRegion(seed,
				Math.floorDiv(Level0Space.template(x), stageBlocks), Math.floorDiv(Level0Space.template(z), stageBlocks));
		return room == null ? null : new BlockPos(room.centerX() - 3, Level0ChunkGenerator.FLOOR_Y + 1, room.centerZ());
	}
}
