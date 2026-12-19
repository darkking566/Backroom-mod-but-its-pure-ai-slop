package dev.noclip.backrooms.level13_fd;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level13_fd.Level13FdPlan.SpaceKind;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Exhaustive 18-scene (6 core spaces x 3 variants) regression, invariant, lore-support,
 * zero-vanilla-leak, and performance guard suite for Level 13_fd ("The Illusion Greenhouse").
 */
class Level13FdVariantsTest {
	private static final long SEED = 0x13FD_4422_2026L;

	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void all18SpaceVariantCombinationsExistAndMeetRichnessAndRedLineInvariants() {
		Set<String> allMapped = new HashSet<>();
		for (SpaceKind kind : SpaceKind.values()) {
			for (int variant = 0; variant < 3; variant++) {
				int[] cell = Level13FdPlan.findNearestSpaceVariant(SEED, 0, 0, kind, variant, 64);
				assertNotNull(cell, "missing cell for " + kind + " v" + variant);
				int bx = cell[0] * Level13FdPlan.CELL;
				int bz = cell[1] * Level13FdPlan.CELL;

				// 1. Floating with zero pillars & pure air outside deck envelope
				for (int y = 0; y < Level13FdPlan.DECK_Y - 2; y++) {
					assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx + 16, y, bz + 16).isAir(),
							kind + " v" + variant + " not floating at y=" + y);
				}
				for (int y = Level13FdPlan.DECK_Y + 10; y < Level13FdPlan.HEIGHT; y++) {
					assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx + 16, y, bz + 16).isAir(),
							kind + " v" + variant + " stray block above roof at y=" + y);
				}

				// 2. safeVisitPosition is always walkable
				double[] pos = Level13FdPlan.safeVisitPosition(cell[0], cell[1], kind);
				int vx = (int) Math.floor(pos[0]);
				int vy = (int) Math.floor(pos[1]);
				int vz = (int) Math.floor(pos[2]);
				assertFalse(Level13FdChunkGenerator.blockAt(SEED, vx, vy - 1, vz).isAir(),
						"no floor under safeVisitPosition for " + kind + " v" + variant);
				assertTrue(Level13FdChunkGenerator.blockAt(SEED, vx, vy, vz).isAir(),
						"feet blocked at safeVisitPosition for " + kind + " v" + variant);
				assertTrue(Level13FdChunkGenerator.blockAt(SEED, vx, vy + 1, vz).isAir(),
						"head blocked at safeVisitPosition for " + kind + " v" + variant);

				// 3. Scan full cell: >= 6 distinct non-air blocks & zero vanilla leaks
				Set<Block> blocks = new HashSet<>();
				Set<String> variantIds = new HashSet<>();
				Set<String> dy1Ids = new HashSet<>();
				Set<String> dy0Ids = new HashSet<>();
				for (int lx = 0; lx < Level13FdPlan.CELL; lx++) {
					for (int lz = 0; lz < Level13FdPlan.CELL; lz++) {
						for (int dy = -2; dy <= 8; dy++) {
							BlockState s = Level13FdChunkGenerator.blockAt(SEED, bx + lx, Level13FdPlan.DECK_Y + dy, bz + lz);
							if (s.isAir()) continue;
							blocks.add(s.getBlock());
							String id = Level13FdChunkGenerator.mappedBlockId(s, kind, lx, dy, lz);
							assertTrue(id.startsWith("l13f_"),
									"vanilla block leaked in " + kind + " v" + variant + ": " + id);
							assertNotEquals("iron_bars", id);
							variantIds.add(id);
							allMapped.add(id);
							if (dy == 0) dy0Ids.add(id);
							if (dy == 1) dy1Ids.add(id);
						}
					}
				}
				assertTrue(blocks.size() >= 6, kind + " v" + variant + " too sparse: " + blocks.size());

				// 4. Space-specific invariants across all 3 variants
				switch (kind) {
					case CORRIDOR -> {
						assertTrue(dy0Ids.contains("l13f_planter_curb"), "CORRIDOR v" + variant + " missing planter curb");
						assertTrue(dy1Ids.contains("l13f_event_chair"), "CORRIDOR v" + variant + " missing event chair");
						assertTrue(dy1Ids.contains("l13f_rose_cluster") || dy1Ids.contains("l13f_hydrangea_bush"),
								"CORRIDOR v" + variant + " missing dy=1 flora");
						if (variant == 1) {
							assertTrue(variantIds.contains("l13f_flower_arch"), "CORRIDOR v1 missing flower arch");
						}
						if (variant == 2) {
							assertFalse(Level13FdChunkGenerator.blockAt(SEED, bx + 12, Level13FdPlan.DECK_Y, bz + 7).isAir(),
									"CORRIDOR v2 missing viewing alcove floor");
						}
					}
					case BANQUET -> {
						// LORE_PAGE(2) sits on solid table at (16,2,15) -> (16,1,15) must be solid!
						assertFalse(Level13FdChunkGenerator.blockAt(SEED, bx + 16, Level13FdPlan.DECK_Y + 1, bz + 15).isAir(),
								"BANQUET v" + variant + " missing support beneath LORE_PAGE(2)");
						if (variant == 0) {
							assertTrue(variantIds.contains("l13f_table_centerpiece"), "BANQUET v0 missing centerpiece");
							assertTrue(variantIds.contains("l13f_drape_canopy"), "BANQUET v0 missing drape canopy");
						} else if (variant == 1) {
							assertTrue(variantIds.contains("l13f_champagne_stand"), "BANQUET v1 missing champagne stand");
						} else {
							assertTrue(variantIds.contains("l13f_folded_chair"), "BANQUET v2 missing folded chairs");
						}
					}
					case MACHINE_WALL -> {
						// LORE_PAGE(0) sits on solid floor at (16,1,11)
						assertFalse(Level13FdChunkGenerator.blockAt(SEED, bx + 16, Level13FdPlan.DECK_Y, bz + 11).isAir(),
								"MACHINE_WALL v" + variant + " missing floor under LORE_PAGE(0)");
						assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx + 16, Level13FdPlan.DECK_Y + 1, bz + 11).isAir(),
								"MACHINE_WALL v" + variant + " LORE_PAGE(0) blocked");
						// Outer walkable bypass ring lz=10, lx=10..22
						for (int lx = 10; lx <= 22; lx++) {
							assertFalse(Level13FdChunkGenerator.blockAt(SEED, bx + lx, Level13FdPlan.DECK_Y, bz + 10).isAir());
							assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx + lx, Level13FdPlan.DECK_Y + 1, bz + 10).isAir());
							assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx + lx, Level13FdPlan.DECK_Y + 2, bz + 10).isAir());
						}
						// Sealed core perimeter dy=1..2
						for (int k = 13; k <= 19; k++) {
							for (int dy = 1; dy <= 2; dy++) {
								BlockState n = Level13FdChunkGenerator.blockAt(SEED, bx + k, Level13FdPlan.DECK_Y + dy, bz + 13);
								BlockState s = Level13FdChunkGenerator.blockAt(SEED, bx + k, Level13FdPlan.DECK_Y + dy, bz + 19);
								BlockState w = Level13FdChunkGenerator.blockAt(SEED, bx + 13, Level13FdPlan.DECK_Y + dy, bz + k);
								BlockState e = Level13FdChunkGenerator.blockAt(SEED, bx + 19, Level13FdPlan.DECK_Y + dy, bz + k);
								assertFalse(n.isAir() || s.isAir() || w.isAir() || e.isAir(),
										"MACHINE_WALL v" + variant + " core unsealed");
								if (variant == 1) {
									assertNotEquals(Blocks.GLASS, n.getBlock(), "MACHINE_WALL v1 must be wood-sealed");
									assertNotEquals(Blocks.GLASS, s.getBlock(), "MACHINE_WALL v1 must be wood-sealed");
									assertNotEquals(Blocks.GLASS, w.getBlock(), "MACHINE_WALL v1 must be wood-sealed");
									assertNotEquals(Blocks.GLASS, e.getBlock(), "MACHINE_WALL v1 must be wood-sealed");
								}
							}
						}
						if (variant == 2) {
							assertTrue(variantIds.contains("l13f_floor_puddle"), "MACHINE_WALL v2 missing cooling puddles");
						}
					}
					case SKY_BRIDGE -> {
						assertEquals(Blocks.GLASS,
								Level13FdChunkGenerator.blockAt(SEED, bx + 16, Level13FdPlan.DECK_Y, bz + 16).getBlock());
						assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx + 16, Level13FdPlan.DECK_Y - 1, bz + 16).isAir());
						assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx + 16, Level13FdPlan.DECK_Y - 2, bz + 16).isAir());
					}
					case FLOWER_SHOP -> {
						// Zero glass, narrowed 2-block doorway (17 closed at dy=1..3), painting & counter present
						for (int lx = 11; lx <= 21; lx++) {
							for (int lz = 11; lz <= 21; lz++) {
								for (int dy = 1; dy <= 5; dy++) {
									assertNotEquals(Blocks.GLASS,
											Level13FdChunkGenerator.blockAt(SEED, bx + lx, Level13FdPlan.DECK_Y + dy, bz + lz).getBlock(),
											"GLASS leaked in FLOWER_SHOP v" + variant);
								}
							}
						}
						assertFalse(Level13FdChunkGenerator.blockAt(SEED, bx + 17, Level13FdPlan.DECK_Y + 1, bz + 11).isAir(),
								"FLOWER_SHOP v" + variant + " doorway should be narrowed to 2 blocks (15..16)");
						assertTrue(variantIds.contains("l13f_blank_painting"), "FLOWER_SHOP v" + variant + " missing blank painting");
						assertTrue(variantIds.contains("l13f_shop_counter"), "FLOWER_SHOP v" + variant + " missing shop counter");
						if (variant == 1) {
							assertTrue(variantIds.contains("l13f_dried_bouquet"), "FLOWER_SHOP v1 missing dried bouquets");
						}
					}
					case GHOST_OUTPOST -> {
						// Zero beds across all 3 variants + LORE_PAGE(1) floor at (15,0,19)
						for (int lx = 11; lx <= 21; lx++) {
							for (int lz = 11; lz <= 21; lz++) {
								for (int dy = 0; dy <= 5; dy++) {
									Block b = Level13FdChunkGenerator.blockAt(SEED, bx + lx, Level13FdPlan.DECK_Y + dy, bz + lz).getBlock();
									assertFalse(b.getDescriptionId().contains("bed"),
											"Bed found in GHOST_OUTPOST v" + variant);
								}
							}
						}
						assertFalse(Level13FdChunkGenerator.blockAt(SEED, bx + 15, Level13FdPlan.DECK_Y, bz + 19).isAir(),
								"GHOST_OUTPOST v" + variant + " missing floor under LORE_PAGE(1)");
						assertTrue(variantIds.contains("l13f_steel_grate"), "GHOST_OUTPOST v" + variant + " missing steel grate");
						if (variant == 0) assertTrue(variantIds.contains("l13f_dead_radio"));
						if (variant == 1) assertTrue(variantIds.contains("l13f_blank_sheet_stack"));
						if (variant == 2) assertTrue(variantIds.contains("l13f_empty_shelf"));
					}
				}
			}
		}

		// Confirm every Phase 1 & Phase 2 signature block actually appears across the 18 scenes
		for (String required : new String[] {
				"l13f_planter_curb", "l13f_blank_painting", "l13f_shop_counter", "l13f_steel_grate",
				"l13f_hanging_vine", "l13f_hanging_basket", "l13f_flower_arch", "l13f_tall_fern",
				"l13f_rose_cluster", "l13f_hydrangea_bush", "l13f_empty_vase", "l13f_watering_can",
				"l13f_table_centerpiece", "l13f_drape_canopy", "l13f_champagne_stand", "l13f_boiler_core",
				"l13f_gauge_panel", "l13f_floor_puddle", "l13f_dried_bouquet", "l13f_empty_shelf",
				"l13f_dead_radio", "l13f_folded_chair", "l13f_blank_sheet_stack"
		}) {
			assertTrue(allMapped.contains(required), "required upgrade block missing across 18 scenes: " + required);
		}
	}

	@Test
	void corridorGeneratesSingleAndTwoBlockCascadingVinesOutsideWalkway() {
		int singleVines = 0;
		int twoBlockPairs = 0;
		for (int variant = 0; variant < 3; variant++) {
			int[] cell = Level13FdPlan.findNearestSpaceVariant(SEED, 0, 0, SpaceKind.CORRIDOR, variant, 64);
			assertNotNull(cell, "cannot find CORRIDOR v" + variant);
			int bx = cell[0] * Level13FdPlan.CELL;
			int bz = cell[1] * Level13FdPlan.CELL;
			for (int lx = 0; lx < Level13FdPlan.CELL; lx++) {
				for (int lz = 0; lz < Level13FdPlan.CELL; lz++) {
					for (int dy = 1; dy <= 5; dy++) {
						BlockState s = Level13FdChunkGenerator.blockAt(SEED, bx + lx, Level13FdPlan.DECK_Y + dy, bz + lz);
						boolean isVine = s == Level13FdChunkGenerator.HANGING_VINE_STANDIN
								|| s == Level13FdChunkGenerator.HANGING_VINE_UPPER_STANDIN
								|| s == Level13FdChunkGenerator.HANGING_VINE_TIP_STANDIN;
						if (!isVine) continue;
						boolean inCenterWalkway = (lx >= 15 && lx <= 17) || (lz >= 15 && lz <= 17);
						assertFalse(inCenterWalkway,
								"CORRIDOR vine must not hang over central walkway at " + lx + "," + dy + "," + lz);
						if (s == Level13FdChunkGenerator.HANGING_VINE_STANDIN) {
							singleVines++;
						} else if (s == Level13FdChunkGenerator.HANGING_VINE_UPPER_STANDIN) {
							BlockState below = Level13FdChunkGenerator.blockAt(
									SEED, bx + lx, Level13FdPlan.DECK_Y + dy - 1, bz + lz);
							assertEquals(Level13FdChunkGenerator.HANGING_VINE_TIP_STANDIN, below,
									"upper vine must connect seamlessly to lower tip directly below");
							twoBlockPairs++;
						}
					}
				}
			}
		}
		assertTrue(singleVines > 0, "expected single-block hanging vines in CORRIDOR");
		assertTrue(twoBlockPairs > 0, "expected 2-block cascading vines in CORRIDOR");
	}

	@Test
	void wallMountedBoardsAndTabletopPropsNeverFloatAcrossAll18Scenes() {
		Set<String> wallMounted = Set.of("l13f_outpost_board", "l13f_blank_sign", "l13f_blank_painting");
		Set<String> floorOrTableSupported = Set.of(
				"l13f_pixel_price_tag", "l13f_empty_vase", "l13f_watering_can", "l13f_leftover_plate",
				"l13f_table_centerpiece", "l13f_dead_radio", "l13f_blank_sheet_stack", "l13f_folded_chair",
				"l13f_event_chair", "l13f_sandbag", "l13f_champagne_stand", "l13f_floor_puddle",
				"l13f_tall_fern", "l13f_rose_cluster", "l13f_hydrangea_bush", "l13f_toxic_flora",
				"l13f_flower_pot_lush");
		Set<String> seen = new HashSet<>();
		for (SpaceKind kind : SpaceKind.values()) {
			for (int variant = 0; variant < 3; variant++) {
				int[] cell = Level13FdPlan.findNearestSpaceVariant(SEED, 0, 0, kind, variant, 64);
				assertNotNull(cell, "cannot find " + kind + " v" + variant);
				int bx = cell[0] * Level13FdPlan.CELL;
				int bz = cell[1] * Level13FdPlan.CELL;
				for (int lx = 0; lx < Level13FdPlan.CELL; lx++) {
					for (int lz = 0; lz < Level13FdPlan.CELL; lz++) {
						for (int dy = 1; dy <= 6; dy++) {
							int wx = bx + lx;
							int wy = Level13FdPlan.DECK_Y + dy;
							int wz = bz + lz;
							BlockState s = Level13FdChunkGenerator.blockAt(SEED, wx, wy, wz);
							if (s.isAir()) continue;
							String id = Level13FdChunkGenerator.mappedBlockId(s, kind, lx, dy, lz);
							seen.add(id);
							if (wallMounted.contains(id)) {
								int dx = (lx == 12) ? -1 : (lx == 20 ? 1 : 0);
								int dz = (dx == 0) ? (lz == 12 ? -1 : (lz == 20 ? 1 : 0)) : 0;
								assertTrue(dx != 0 || dz != 0,
										id + " must sit flush against an interior wall in " + kind + " v" + variant
												+ " at local " + lx + "," + dy + "," + lz);
								BlockState back = Level13FdChunkGenerator.blockAt(SEED, wx + dx, wy, wz + dz);
								assertFalse(back.isAir(),
										id + " has air behind it in " + kind + " v" + variant
												+ " at local " + lx + "," + dy + "," + lz);
								String backId = Level13FdChunkGenerator.mappedBlockId(back, kind, lx + dx, dy, lz + dz);
								assertNotEquals("l13f_steel_grate", backId,
										id + " backed by grate in " + kind + " v" + variant);
								assertNotEquals("l13f_greenhouse_glass", backId,
										id + " backed by glass in " + kind + " v" + variant);
							}
							if (floorOrTableSupported.contains(id)) {
								BlockState below = Level13FdChunkGenerator.blockAt(SEED, wx, wy - 1, wz);
								assertFalse(below.isAir(),
										id + " floats with air underneath in " + kind + " v" + variant
												+ " at local " + lx + "," + dy + "," + lz);
							}
						}
					}
				}
			}
		}
		assertTrue(seen.contains("l13f_outpost_board"), "expected l13f_outpost_board across 18 scenes");
		assertTrue(seen.contains("l13f_blank_sign"), "expected l13f_blank_sign across 18 scenes");
		assertTrue(seen.contains("l13f_pixel_price_tag"), "expected l13f_pixel_price_tag across 18 scenes");
	}

	@Test
	void storySetpiecesAndWallInscriptionsSitOnSolidSurfaces() {
		java.util.Set<String> seenHints = new java.util.HashSet<>();
		for (SpaceKind kind : SpaceKind.values()) {
			for (int variant = 0; variant < 3; variant++) {
				int[] cell = Level13FdPlan.findNearestSpaceVariant(SEED, 0, 0, kind, variant, 64);
				assertNotNull(cell, "cannot find " + kind + " v" + variant);
				int bx = cell[0] * Level13FdPlan.CELL;
				int bz = cell[1] * Level13FdPlan.CELL;
				if (kind == SpaceKind.BANQUET && variant == 2) {
					assertEquals(Level13FdChunkGenerator.FOLDED_CHAIR_STANDIN,
							Level13FdChunkGenerator.blockAt(SEED, bx + 14, Level13FdPlan.DECK_Y + 1, bz + 15),
							"BANQUET v2 missing tipped chair beside story plate");
					assertEquals(Level13FdChunkGenerator.PLATE_STANDIN,
							Level13FdChunkGenerator.blockAt(SEED, bx + 15, Level13FdPlan.DECK_Y + 2, bz + 15),
							"BANQUET v2 missing steaming leftover plate beside LORE_PAGE(2)");
					assertFalse(Level13FdChunkGenerator.blockAt(SEED, bx + 16, Level13FdPlan.DECK_Y + 1, bz + 15).isAir(),
							"BANQUET v2 missing table under LORE_PAGE(2)");
				}
				if (kind == SpaceKind.GHOST_OUTPOST && variant == 1) {
					assertEquals(Level13FdChunkGenerator.FOLDED_CHAIR_STANDIN,
							Level13FdChunkGenerator.blockAt(SEED, bx + 14, Level13FdPlan.DECK_Y + 1, bz + 18),
							"GHOST_OUTPOST v1 missing folded chair beside LORE_PAGE(1)");
					assertFalse(Level13FdChunkGenerator.blockAt(SEED, bx + 15, Level13FdPlan.DECK_Y, bz + 19).isAir(),
							"GHOST_OUTPOST v1 missing floor under LORE_PAGE(1)");
				}
				for (int cxOff = 0; cxOff < 2; cxOff++) {
					for (int czOff = 0; czOff < 2; czOff++) {
						net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(
								(bx >> 4) + cxOff, (bz >> 4) + czOff);
						for (dev.noclip.backrooms.core.ExitSigns.Hint hint : Level13FdStory.storyHints(SEED, cp)) {
							seenHints.add(hint.key());
							if (hint.floor()) {
								int fx = (int) Math.floor(hint.at().x);
								int fy = (int) Math.floor(hint.at().y) - 1;
								int fz = (int) Math.floor(hint.at().z);
								assertFalse(Level13FdChunkGenerator.blockAt(SEED, fx, fy, fz).isAir(),
										"floor inscription floats: " + hint.key());
							} else {
								// Step 0.52 back from facing to locate backing wall block
								int wx = (int) Math.floor(hint.at().x - hint.facing().getStepX() * 0.52);
								int wy = (int) Math.floor(hint.at().y);
								int wz = (int) Math.floor(hint.at().z - hint.facing().getStepZ() * 0.52);
								assertFalse(Level13FdChunkGenerator.blockAt(SEED, wx, wy, wz).isAir(),
										"wall inscription lacks backing wall: " + hint.key() + " at " + wx + "," + wy + "," + wz);
							}
						}
					}
				}
			}
		}
		for (String required : new String[] {
				"l13f.story_day_zero", "l13f.story_holmes_1", "l13f.story_holmes_2", "l13f.story_ingram",
				"l13f.poem_1", "l13f.poem_2", "l13f.poem_3", "l13f.poem_4"
		}) {
			assertTrue(seenHints.contains(required), "missing story/poem inscription: " + required);
		}
	}

	@Test
	void chunkQueryPerformanceAcross18VariantsStaysUnder4Ms() {
		int chunks = 64;
		long start = System.nanoTime();
		int count = 0;
		for (int c = 0; c < chunks; c++) {
			int minX = (c % 8) * 16;
			int minZ = (c / 8) * 16;
			for (int x = 0; x < 16; x++) {
				for (int z = 0; z < 16; z++) {
					for (int y = Level13FdPlan.DECK_Y - 2; y <= Level13FdPlan.DECK_Y + 9; y++) {
						if (!Level13FdChunkGenerator.blockAt(SEED, minX + x, y, minZ + z).isAir()) count++;
					}
				}
			}
		}
		double ms = (System.nanoTime() - start) / 1_000_000.0 / chunks;
		assertTrue(count > 1000);
		assertTrue(ms < 4.0, "64-chunk average exceeded 4 ms budget: " + ms);
	}
}
