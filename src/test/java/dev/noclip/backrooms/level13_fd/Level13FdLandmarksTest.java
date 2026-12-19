package dev.noclip.backrooms.level13_fd;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.core.ExitSigns;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.LandmarkKind;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.LandmarkPlacement;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Pure deterministic tests for Level 13_fd's three 64x64 (2x2-cell) floating landmarks:
 * Grand Conservatory Rotunda, Suspended Fog Sky-Ring, and Two-Story Blank Florist Galleria.
 */
class Level13FdLandmarksTest {
	private static final long SEED = 0x13FD_7A4D_2026L;

	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void allThreeLandmarksAppearNearSpawnWithoutOverlappingOriginAcrossSeeds() {
		long[] seeds = {SEED, 0L, -1L, 0x13FD_2026_1219L, 0xCAFE_BABE_1234L};
		for (long s : seeds) {
			for (int[] safe : new int[][] {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				assertNull(Level13FdPlan.landmarkAt(s, safe[0], safe[1]),
						"landmark overlapped spawn neighborhood " + safe[0] + "," + safe[1] + " for seed " + s);
			}
			for (LandmarkKind kind : LandmarkKind.values()) {
				LandmarkPlacement lm = Level13FdPlan.findNearestLandmark(s, 0, 0, kind, 2);
				assertNotNull(lm, "missing landmark " + kind + " within 2 macro-regions for seed " + s);
				assertEquals(kind, lm.kind());
			}
		}
	}

	@Test
	void allThreeLandmarksAreTallRichFloatingLeakFreeAndSupported() {
		Set<String> allIds = new HashSet<>();
		Set<String> wallMounted = Set.of("l13f_blank_painting", "l13f_blank_sign");
		Set<String> floorSupported = Set.of(
				"l13f_empty_vase", "l13f_watering_can", "l13f_leftover_plate", "l13f_table_centerpiece",
				"l13f_blank_sheet_stack", "l13f_folded_chair", "l13f_event_chair", "l13f_sandbag",
				"l13f_champagne_stand", "l13f_tall_fern", "l13f_rose_cluster", "l13f_hydrangea_bush",
				"l13f_toxic_flora", "l13f_flower_pot_lush");

		for (LandmarkKind kind : LandmarkKind.values()) {
			LandmarkPlacement lm = Level13FdPlan.findNearestLandmark(SEED, 0, 0, kind, 2);
			assertNotNull(lm, "missing " + kind);
			int bx = lm.minBlockX();
			int bz = lm.minBlockZ();

			// 1. Safe visit position is walkable with clear headroom
			double[] visit = Level13FdPlan.safeLandmarkVisitPosition(lm);
			int vx = (int) Math.floor(visit[0]);
			int vy = (int) Math.floor(visit[1]);
			int vz = (int) Math.floor(visit[2]);
			assertFalse(Level13FdChunkGenerator.blockAt(SEED, vx, vy - 1, vz).isAir(),
					"no floor under safeLandmarkVisitPosition for " + kind);
			assertTrue(Level13FdChunkGenerator.blockAt(SEED, vx, vy, vz).isAir(),
					"feet blocked at safeLandmarkVisitPosition for " + kind);
			assertTrue(Level13FdChunkGenerator.blockAt(SEED, vx, vy + 1, vz).isAir(),
					"head blocked at safeLandmarkVisitPosition for " + kind);

			// 2. All 8 perimeter corridor doorways remain open
			int[][] portals = {
					{bx + 16, bz}, {bx + 48, bz}, {bx + 16, bz + 63}, {bx + 48, bz + 63},
					{bx, bz + 16}, {bx, bz + 48}, {bx + 63, bz + 16}, {bx + 63, bz + 48}
			};
			for (int[] p : portals) {
				assertFalse(Level13FdChunkGenerator.blockAt(SEED, p[0], Level13FdPlan.DECK_Y, p[1]).isAir(),
						"portal floor missing for " + kind + " at " + p[0] + "," + p[1]);
				assertTrue(Level13FdChunkGenerator.blockAt(SEED, p[0], Level13FdPlan.DECK_Y + 1, p[1]).isAir(),
						"portal doorway blocked for " + kind + " at " + p[0] + "," + p[1]);
			}

			// 3. Full 64x64 vertical scan: zero pillars below DECK_Y-2, tall peak, >=10 blocks, zero leaks, anti-floating
			for (int y = 0; y < Level13FdPlan.DECK_Y - 2; y++) {
				assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx + 31, y, bz + 31).isAir(),
						kind + " not floating at y=" + y);
			}
			int maxDySeen = -10;
			Set<Block> blocks = new HashSet<>();
			Set<String> mappedIds = new HashSet<>();
			for (int gx = 0; gx < 64; gx++) {
				for (int gz = 0; gz < 64; gz++) {
					for (int dy = -2; dy <= kind.maxDy; dy++) {
						int wx = bx + gx;
						int wy = Level13FdPlan.DECK_Y + dy;
						int wz = bz + gz;
						BlockState s = Level13FdChunkGenerator.blockAt(SEED, wx, wy, wz);
						if (s.isAir()) continue;
						if (dy > maxDySeen) maxDySeen = dy;
						blocks.add(s.getBlock());
						String id = Level13FdChunkGenerator.mappedBlockIdForLandmark(s, kind, gx, dy, gz);
						assertTrue(id.startsWith("l13f_"),
								"vanilla block leaked in landmark " + kind + " at " + gx + "," + dy + "," + gz + ": " + id);
						mappedIds.add(id);
						allIds.add(id);

						if (kind == LandmarkKind.FLORIST_GALLERIA
								&& gx >= 8 && gx <= 55 && gz >= 8 && gz <= 55 && dy >= 0) {
							assertNotEquals(Blocks.GLASS, s.getBlock(),
									"FLORIST_GALLERIA must have ZERO glass at " + gx + "," + dy + "," + gz);
						}

						if (dy >= 1 && wallMounted.contains(id)) {
							int dx = (gx == 9) ? -1 : (gx == 54 ? 1 : 0);
							int dz = (dx == 0) ? (gz == 9 ? -1 : (gz == 54 ? 1 : 0)) : 0;
							assertTrue(dx != 0 || dz != 0,
									id + " not flush on interior wall in " + kind + " at " + gx + "," + dy + "," + gz);
							BlockState back = Level13FdChunkGenerator.blockAt(SEED, wx + dx, wy, wz + dz);
							assertFalse(back.isAir(),
									id + " has air behind it in " + kind + " at " + gx + "," + dy + "," + gz);
						}
						if (dy >= 1 && floorSupported.contains(id)) {
							BlockState below = Level13FdChunkGenerator.blockAt(SEED, wx, wy - 1, wz);
							assertFalse(below.isAir(),
									id + " floats with air underneath in " + kind + " at " + gx + "," + dy + "," + gz);
						}
					}
				}
			}

			int minHeight = switch (kind) {
				case ROTUNDA -> 30;
				case SKY_RING -> 20;
				case FLORIST_GALLERIA -> 15;
			};
			assertTrue(maxDySeen >= minHeight, kind + " maxDy too short: " + maxDySeen + " < " + minHeight);
			assertTrue(blocks.size() >= 10, kind + " too sparse: " + blocks.size());

			if (kind == LandmarkKind.SKY_RING) {
				assertEquals(Blocks.GLASS,
						Level13FdChunkGenerator.blockAt(SEED, bx + 31, Level13FdPlan.DECK_Y, bz + 31).getBlock(),
						"SKY_RING center oculus should be glass");
				assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx + 31, Level13FdPlan.DECK_Y - 1, bz + 31).isAir());
				assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx + 31, Level13FdPlan.DECK_Y - 2, bz + 31).isAir());
				assertTrue(mappedIds.contains("l13f_bridge_glass"), "SKY_RING missing bridge glass");
			}
			if (kind == LandmarkKind.ROTUNDA) {
				assertTrue(mappedIds.contains("l13f_ancient_bark"), "ROTUNDA missing giant tree bark");
				assertTrue(mappedIds.contains("l13f_grand_stair"), "ROTUNDA missing grand stairs");
				assertTrue(mappedIds.contains("l13f_crystal_chandelier"), "ROTUNDA missing chandeliers");
			}
			if (kind == LandmarkKind.FLORIST_GALLERIA) {
				assertTrue(mappedIds.contains("l13f_blank_painting"), "GALLERIA missing blank paintings");
				assertTrue(mappedIds.contains("l13f_blank_sign"), "GALLERIA missing blank signs");
				assertTrue(mappedIds.contains("l13f_dried_bouquet"), "GALLERIA missing dried bouquets");
				assertTrue(mappedIds.contains("l13f_crystal_chandelier"), "GALLERIA missing chandeliers");
			}

			// 4. Landmark floor inscriptions rest on solid floor
			int hintCount = 0;
			for (int cxOff = 0; cxOff < 4; cxOff++) {
				for (int czOff = 0; czOff < 4; czOff++) {
					ChunkPos cp = new ChunkPos((bx >> 4) + cxOff, (bz >> 4) + czOff);
					for (ExitSigns.Hint hint : Level13FdStory.storyHints(SEED, cp)) {
						hintCount++;
						assertTrue(hint.floor(), "expected floor inscription in landmark " + kind);
						int fx = (int) Math.floor(hint.at().x);
						int fy = (int) Math.floor(hint.at().y) - 1;
						int fz = (int) Math.floor(hint.at().z);
						assertFalse(Level13FdChunkGenerator.blockAt(SEED, fx, fy, fz).isAir(),
								"landmark floor inscription floats: " + hint.key() + " at " + fx + "," + fy + "," + fz);
					}
				}
			}
			assertEquals(1, hintCount, "expected exactly 1 floor inscription inside landmark " + kind);
		}

		for (String hero : new String[] {"l13f_crystal_chandelier", "l13f_ancient_bark", "l13f_grand_stair"}) {
			assertTrue(allIds.contains(hero), "new hero block missing across landmarks: " + hero);
		}
	}

	@Test
	void landmarkChunkQueryBudgetRemainsUnder4MsPerChunk() {
		LandmarkPlacement lm = Level13FdPlan.findNearestLandmark(SEED, 0, 0, LandmarkKind.ROTUNDA, 2);
		assertNotNull(lm);
		int chunks = 16; // full 64x64 rotunda footprint
		int bx = lm.minBlockX();
		int bz = lm.minBlockZ();
		int maxY = Level13FdPlan.DECK_Y + LandmarkKind.ROTUNDA.maxDy;
		long start = System.nanoTime();
		int nonAir = 0;
		for (int c = 0; c < chunks; c++) {
			int minX = bx + (c % 4) * 16;
			int minZ = bz + (c / 4) * 16;
			for (int x = 0; x < 16; x++) {
				for (int z = 0; z < 16; z++) {
					for (int y = Level13FdPlan.DECK_Y - 2; y <= maxY; y++) {
						if (!Level13FdChunkGenerator.blockAt(SEED, minX + x, y, minZ + z).isAir()) nonAir++;
					}
				}
			}
		}
		double msPerChunk = (System.nanoTime() - start) / 1_000_000.0 / chunks;
		assertTrue(nonAir > 2000, "rotunda looks too empty: " + nonAir);
		assertTrue(msPerChunk < 4.0, "rotunda blockAt too slow: " + msPerChunk + " ms/chunk");
	}
}
