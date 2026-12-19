package dev.noclip.backrooms.level13_fd;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level13_fd.Level13FdPlan.SpaceKind;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Pure deterministic layout tests for Level 13_fd ("The Illusion Greenhouse").
 */
class Level13FdLayoutTest {
	private static final long SEED = 0x13FD_2026_1219L;

	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void originAndNeighborsAreCorridors() {
		assertEquals(SpaceKind.CORRIDOR, Level13FdPlan.spaceAt(SEED, 0, 0));
		assertEquals(SpaceKind.CORRIDOR, Level13FdPlan.spaceAt(SEED, 1, 0));
		assertEquals(SpaceKind.CORRIDOR, Level13FdPlan.spaceAt(SEED, -1, 0));
		assertEquals(SpaceKind.CORRIDOR, Level13FdPlan.spaceAt(SEED, 0, 1));
		assertEquals(SpaceKind.CORRIDOR, Level13FdPlan.spaceAt(SEED, 0, -1));
	}

	@Test
	void allSixSpaceKindsAppearInReasonableRatios() {
		Map<SpaceKind, Integer> counts = new EnumMap<>(SpaceKind.class);
		for (SpaceKind k : SpaceKind.values()) counts.put(k, 0);
		int total = 0;
		for (int cx = -20; cx <= 20; cx++) {
			for (int cz = -20; cz <= 20; cz++) {
				SpaceKind k = Level13FdPlan.spaceAt(SEED, cx, cz);
				counts.merge(k, 1, Integer::sum);
				total++;
			}
		}
		for (SpaceKind k : SpaceKind.values()) {
			assertTrue(counts.get(k) > 0, "missing space kind: " + k);
			assertNotNull(Level13FdPlan.findNearestSpace(SEED, 0, 0, k, 32), "nearest not found: " + k);
		}
		double corridorShare = counts.get(SpaceKind.CORRIDOR) / (double) total;
		double shopShare = counts.get(SpaceKind.FLOWER_SHOP) / (double) total;
		double outpostShare = counts.get(SpaceKind.GHOST_OUTPOST) / (double) total;
		assertTrue(corridorShare >= 0.45 && corridorShare <= 0.68, "corridor share out of range: " + corridorShare);
		assertTrue(shopShare >= 0.02 && shopShare <= 0.12, "shop share out of range: " + shopShare);
		assertTrue(outpostShare >= 0.01 && outpostShare <= 0.08, "outpost share out of range: " + outpostShare);
	}

	@Test
	void staggeredArrivalsStayAtLeast300BlocksApart() {
		List<int[]> occupied = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			int[] cell = Level13FdPlan.pickStaggeredCell(SEED, occupied);
			assertEquals(SpaceKind.CORRIDOR, Level13FdPlan.spaceAt(SEED, cell[0], cell[1]));
			if (i == 0) {
				assertArrayEquals(new int[] {0, 0}, cell);
			} else {
				for (int[] other : occupied) {
					double dist = Math.hypot((cell[0] - other[0]) * (double) Level13FdPlan.CELL,
							(cell[1] - other[1]) * (double) Level13FdPlan.CELL);
					assertTrue(dist >= Level13FdPlan.STAGGER_MIN_BLOCKS,
							"arrival too close (" + dist + "): " + cell[0] + "," + cell[1]);
				}
			}
			occupied.add(cell);
		}
	}

	@Test
	void greenhouseFloatsWithNoPillarsAndHollowSkyBridge() {
		int[] bridge = Level13FdPlan.findNearestSpace(SEED, 0, 0, SpaceKind.SKY_BRIDGE, 40);
		assertNotNull(bridge);
		int bx = bridge[0] * Level13FdPlan.CELL + 16;
		int bz = bridge[1] * Level13FdPlan.CELL + 16;
		// Pure air everywhere below deck underdeck (y = 0..125)
		for (int y = 0; y < Level13FdPlan.DECK_Y - 2; y++) {
			assertTrue(Level13FdChunkGenerator.blockAt(SEED, 16, y, 16).isAir(), "unexpected block at origin y=" + y);
			assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx, y, bz).isAir(), "unexpected block under bridge y=" + y);
		}
		// Sky bridge center glass floor has empty air immediately beneath it (y = 126..127)
		assertEquals(Blocks.GLASS, Level13FdChunkGenerator.blockAt(SEED, bx, Level13FdPlan.DECK_Y, bz).getBlock());
		assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx, Level13FdPlan.DECK_Y - 1, bz).isAir());
		assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx, Level13FdPlan.DECK_Y - 2, bz).isAir());
	}

	@Test
	void allSpaceVisitPositionsAreWalkableAndEdgesConnect() {
		for (SpaceKind kind : SpaceKind.values()) {
			int[] cell = Level13FdPlan.findNearestSpace(SEED, 0, 0, kind, 40);
			assertNotNull(cell);
			double[] pos = Level13FdPlan.safeVisitPosition(cell[0], cell[1], kind);
			int wx = (int) Math.floor(pos[0]);
			int wy = (int) Math.floor(pos[1]);
			int wz = (int) Math.floor(pos[2]);
			BlockState below = Level13FdChunkGenerator.blockAt(SEED, wx, wy - 1, wz);
			BlockState feet = Level13FdChunkGenerator.blockAt(SEED, wx, wy, wz);
			BlockState head = Level13FdChunkGenerator.blockAt(SEED, wx, wy + 1, wz);
			assertFalse(below.isAir(), "no floor under visit pos for " + kind);
			assertTrue(feet.isAir(), "feet blocked at visit pos for " + kind);
			assertTrue(head.isAir(), "head blocked at visit pos for " + kind);

			// All four cell boundaries keep the central corridor open (lx/lz == 16)
			int baseX = cell[0] * Level13FdPlan.CELL;
			int baseZ = cell[1] * Level13FdPlan.CELL;
			for (int[] edge : new int[][] {
					{baseX + 16, baseZ}, {baseX + 16, baseZ + 31},
					{baseX, baseZ + 16}, {baseX + 31, baseZ + 16}}) {
				assertFalse(Level13FdChunkGenerator.blockAt(SEED, edge[0], Level13FdPlan.DECK_Y, edge[1]).isAir(),
						"edge floor missing for " + kind + " at " + edge[0] + "," + edge[1]);
				assertTrue(Level13FdChunkGenerator.blockAt(SEED, edge[0], Level13FdPlan.DECK_Y + 1, edge[1]).isAir(),
						"edge doorway blocked for " + kind + " at " + edge[0] + "," + edge[1]);
			}
		}
	}
}
