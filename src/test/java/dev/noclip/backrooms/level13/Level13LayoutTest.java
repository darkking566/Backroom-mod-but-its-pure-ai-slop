package dev.noclip.backrooms.level13;

import static dev.noclip.backrooms.level13.Level13ChunkGenerator.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level13.Level13Plan.Band;
import dev.noclip.backrooms.level13.Level13Plan.Damage;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Structural, vertical-connectivity, damage-rate, and chunk-generation performance tests for Level 13
 * (docs/5-樓層/019b-Level13-溫水煮青蛙.md 二 & 三).
 */
final class Level13LayoutTest {
	static final long[] SEEDS = {1L, 42_424_242L, -9_876_543L};

	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void bandsAndFloorNumbersMap290StoriesCleanly() {
		for (Band band : Band.values()) {
			assertEquals(0, Math.floorMod(band.anchorX(), Level13Plan.CELL), band + " anchorX must align with CELL");
		}
		assertEquals(Band.GROUND, Level13Plan.bandAt(-15_984));
		assertEquals(Band.HIGH, Level13Plan.bandAt(0));
		assertEquals(Band.MID, Level13Plan.bandAt(15_984));

		assertEquals(1, Level13Plan.floorNumber(-15_984, Level13Plan.floorY(0) + 1));
		assertEquals(16, Level13Plan.floorNumber(-15_984, Level13Plan.floorY(15) + 1));
		assertEquals(140, Level13Plan.floorNumber(15_984, Level13Plan.floorY(0) + 1));
		assertEquals(155, Level13Plan.floorNumber(15_984, Level13Plan.floorY(15) + 1));
		assertEquals(275, Level13Plan.floorNumber(0, Level13Plan.floorY(0) + 1));
		assertEquals(277, Level13Plan.floorNumber(0, Level13Plan.floorY(2) + 1));
		assertEquals(283, Level13Plan.floorNumber(0, Level13Plan.floorY(8) + 1));
		assertEquals(290, Level13Plan.floorNumber(0, Level13Plan.floorY(15) + 1));
		assertEquals(6, Level13Plan.storyForFloor(Band.HIGH, 283) - Level13Plan.storyForFloor(Band.HIGH, 277));
	}

	@Test
	void arrivalSpotsAreSafeAndPerspectiveCorridorIsClear() {
		for (long seed : SEEDS) {
			for (Band band : Band.values()) {
				int ax = band.anchorX();
				for (int story : new int[] {0, 2, 4, 8, 15}) {
					int y = Level13Plan.floorY(story);
					assertFalse(blockAt(seed, ax + 1, y, 1).isAir(), "floor solid at " + band + " story " + story);
					assertTrue(blockAt(seed, ax + 1, y + 1, 1).isAir(), "feet clear at " + band + " story " + story);
					assertTrue(blockAt(seed, ax + 1, y + 2, 1).isAir(), "head clear at " + band + " story " + story);
					assertEquals(LIGHT_CORRIDOR, blockAt(seed, ax + 1, y + 4, 1), "ceiling light at " + band + " story " + story);
					assertEquals(CEILING, blockAt(seed, ax + 1, y + 4, 2), "ceiling is white plaster at " + band);
				}
			}
			int y277 = Level13Plan.floorY(2);
			for (int z = -20; z <= 36; z++) {
				assertTrue(blockAt(seed, 1, y277 + 1, z).isAir(), "corridor blocked at z=" + z);
				assertTrue(blockAt(seed, 1, y277 + 2, z).isAir(), "corridor head blocked at z=" + z);
			}
			// Left and right walls of the perspective corridor match CMU color
			assertEquals(WALL_CMU, blockAt(seed, 3, y277 + 1, 8));
			assertEquals(WALL_CMU, blockAt(seed, -1, y277 + 1, 8));
		}
	}

	@Test
	void stairwellWalksContinuouslyFrom275FThrough277FAnd283FTo290F() {
		for (long seed : SEEDS) {
			BlockPos start = new BlockPos(1, Level13Plan.floorY(0) + 1, 5);
			BlockPos target277 = new BlockPos(4, Level13Plan.floorY(2) + 1, 5);
			BlockPos target283 = new BlockPos(4, Level13Plan.floorY(8) + 1, 5);
			BlockPos target290 = new BlockPos(4, Level13Plan.floorY(15) + 1, 5);

			Set<BlockPos> visited = new HashSet<>();
			Queue<BlockPos> queue = new ArrayDeque<>();
			queue.add(start);
			visited.add(start);

			int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
			while (!queue.isEmpty()) {
				BlockPos cur = queue.poll();
				for (int[] d : dirs) {
					int nx = cur.getX() + d[0];
					int nz = cur.getZ() + d[1];
					if (nx < 0 || nx > 7 || nz < 3 || nz > 7) continue;
					for (int dy = -1; dy <= 1; dy++) {
						int ny = cur.getY() + dy;
						if (ny < Level13Plan.FLOOR_BASE + 1 || ny > Level13Plan.TOP_CEILING) continue;
						BlockPos next = new BlockPos(nx, ny, nz);
						if (visited.contains(next)) continue;
						if (canStandAt(seed, next)) {
							visited.add(next);
							queue.add(next);
						}
					}
				}
			}

			assertTrue(visited.contains(target277), "277F stairwell landing unreachable for seed " + seed);
			assertTrue(visited.contains(target283), "283F stairwell landing unreachable for seed " + seed);
			assertTrue(visited.contains(target290), "290F stairwell landing unreachable for seed " + seed);
		}
	}

	private static boolean canStandAt(long seed, BlockPos feet) {
		BlockState below = blockAt(seed, feet.getX(), feet.getY() - 1, feet.getZ());
		BlockState atFeet = blockAt(seed, feet.getX(), feet.getY(), feet.getZ());
		BlockState atHead = blockAt(seed, feet.getX(), feet.getY() + 1, feet.getZ());
		// Standing either on a solid block (atFeet air, below solid) or on a stair at feet.getY()
		boolean onStair = atFeet.getBlock() instanceof StairBlock && atHead.isAir()
				&& blockAt(seed, feet.getX(), feet.getY() + 2, feet.getZ()).isAir();
		boolean onFloor = !below.isAir() && atFeet.isAir() && atHead.isAir();
		return onFloor || onStair;
	}

	@Test
	void midBandDamageMatchesAppendixRates() {
		int total = 0, destroyed = 0, damaged = 0;
		for (int cx = 670; cx < 695; cx++) {
			for (int cz = -12; cz < 12; cz++) {
				for (int s = 0; s < Level13Plan.STORIES; s++) {
					total++;
					Damage d = Level13Plan.cellDamage(12345L, cx, cz, s);
					if (d == Damage.DESTROYED) destroyed++;
					else if (d == Damage.DAMAGED) damaged++;
				}
			}
		}
		double pDest = destroyed / (double) total;
		double pDmg = damaged / (double) total;
		assertTrue(pDest >= 0.09 && pDest <= 0.15, "destroyed ratio " + pDest + " outside 9–15%");
		assertTrue(pDmg >= 0.36 && pDmg <= 0.46, "damaged ratio " + pDmg + " outside 36–46%");
	}

	@Test
	void pureGeneratorIsFastUnderFourMsPerChunk() {
		long sink = 0;
		// Warmup
		for (int x = 0; x < 32; x++) {
			for (int z = 0; z < 32; z++) {
				for (int y = Level13Plan.MIN_Y; y <= Level13Plan.TOP_CEILING + 2; y++) {
					sink += blockAt(1L, x, y, z).hashCode();
				}
			}
		}
		long t0 = System.nanoTime();
		int chunks = 16;
		for (int c = 0; c < chunks; c++) {
			int minX = c * 16;
			for (int x = 0; x < 16; x++) {
				for (int z = 0; z < 16; z++) {
					for (int y = Level13Plan.MIN_Y; y <= Level13Plan.TOP_CEILING + 2; y++) {
						sink += blockAt(42L, minX + x, y, z).hashCode();
					}
				}
			}
		}
		long elapsedNs = System.nanoTime() - t0;
		double msPerChunk = elapsedNs / 1_000_000.0 / chunks;
		assertNotEquals(0L, sink);
		assertTrue(msPerChunk < 4.0, "expected < 4.0 ms/chunk, got " + msPerChunk);
	}
}
