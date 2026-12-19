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
 * Anti-plainness richness guard and performance check for Level 13_fd ("The Illusion Greenhouse").
 */
class Level13FdRichnessGuardTest {
	private static final long SEED = 0x13FD_9988_7766L;

	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void everySpaceKindHasAtLeastSixDistinctNonAirBlocks() {
		for (SpaceKind kind : SpaceKind.values()) {
			int[] cell = Level13FdPlan.findNearestSpaceVariant(SEED, 0, 0, kind, 0, 64);
			assertNotNull(cell, "cannot find " + kind + " v0");
			int bx = cell[0] * Level13FdPlan.CELL;
			int bz = cell[1] * Level13FdPlan.CELL;
			Set<Block> blocks = new HashSet<>();
			for (int lx = 0; lx < Level13FdPlan.CELL; lx++) {
				for (int lz = 0; lz < Level13FdPlan.CELL; lz++) {
					for (int y = Level13FdPlan.DECK_Y - 2; y <= Level13FdPlan.DECK_Y + 8; y++) {
						BlockState s = Level13FdChunkGenerator.blockAt(SEED, bx + lx, y, bz + lz);
						if (!s.isAir()) blocks.add(s.getBlock());
					}
				}
			}
			assertTrue(blocks.size() >= 6, kind + " must have >= 6 distinct non-air blocks, found " + blocks.size());
		}
	}

	@Test
	void flowerShopHasNoGlassWindowsOrSkylights() {
		int[] cell = Level13FdPlan.findNearestSpace(SEED, 0, 0, SpaceKind.FLOWER_SHOP, 40);
		assertNotNull(cell);
		int bx = cell[0] * Level13FdPlan.CELL;
		int bz = cell[1] * Level13FdPlan.CELL;
		for (int lx = 11; lx <= 21; lx++) {
			for (int lz = 11; lz <= 21; lz++) {
				for (int dy = 1; dy <= 5; dy++) {
					Block b = Level13FdChunkGenerator.blockAt(SEED, bx + lx, Level13FdPlan.DECK_Y + dy, bz + lz).getBlock();
					assertNotEquals(Blocks.GLASS, b,
							"FLOWER_SHOP must remain completely windowless at local " + lx + "," + dy + "," + lz);
				}
			}
		}
	}

	@Test
	void ghostOutpostContainsNoBeds() {
		int[] cell = Level13FdPlan.findNearestSpace(SEED, 0, 0, SpaceKind.GHOST_OUTPOST, 40);
		assertNotNull(cell);
		int bx = cell[0] * Level13FdPlan.CELL;
		int bz = cell[1] * Level13FdPlan.CELL;
		for (int lx = 11; lx <= 21; lx++) {
			for (int lz = 11; lz <= 21; lz++) {
				for (int dy = 0; dy <= 5; dy++) {
					Block b = Level13FdChunkGenerator.blockAt(SEED, bx + lx, Level13FdPlan.DECK_Y + dy, bz + lz).getBlock();
					assertFalse(b.getDescriptionId().contains("bed"),
							"GHOST_OUTPOST must not look lived-in (found " + b + ")");
				}
			}
		}
	}

	@Test
	void machineWallCoreIsSealedAndBypassIsWalkable() {
		int[] cell = Level13FdPlan.findNearestSpace(SEED, 0, 0, SpaceKind.MACHINE_WALL, 40);
		assertNotNull(cell);
		int bx = cell[0] * Level13FdPlan.CELL;
		int bz = cell[1] * Level13FdPlan.CELL;
		// Walkable ring around core along lz = 10, lx = 10..22
		for (int lx = 10; lx <= 22; lx++) {
			assertFalse(Level13FdChunkGenerator.blockAt(SEED, bx + lx, Level13FdPlan.DECK_Y, bz + 10).isAir());
			assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx + lx, Level13FdPlan.DECK_Y + 1, bz + 10).isAir());
			assertTrue(Level13FdChunkGenerator.blockAt(SEED, bx + lx, Level13FdPlan.DECK_Y + 2, bz + 10).isAir());
		}
		// Core perimeter walls at lx=13/19, lz=13/19 are sealed at eye height (dy=1..2)
		for (int k = 13; k <= 19; k++) {
			assertFalse(Level13FdChunkGenerator.blockAt(SEED, bx + k, Level13FdPlan.DECK_Y + 1, bz + 13).isAir());
			assertFalse(Level13FdChunkGenerator.blockAt(SEED, bx + k, Level13FdPlan.DECK_Y + 1, bz + 19).isAir());
			assertFalse(Level13FdChunkGenerator.blockAt(SEED, bx + 13, Level13FdPlan.DECK_Y + 1, bz + k).isAir());
			assertFalse(Level13FdChunkGenerator.blockAt(SEED, bx + 19, Level13FdPlan.DECK_Y + 1, bz + k).isAir());
		}
	}

	@Test
	void phase1BugsAreFixedAndNoVanillaStandInsLeak() {
		Set<String> allIds = new HashSet<>();
		Set<String> corridorDy1Ids = new HashSet<>();
		Set<String> corridorDy0Ids = new HashSet<>();
		Set<String> banquetDy0Ids = new HashSet<>();
		Set<String> shopIds = new HashSet<>();
		Set<String> machineIds = new HashSet<>();
		Set<String> outpostIds = new HashSet<>();

		for (SpaceKind kind : SpaceKind.values()) {
			int[] cell = Level13FdPlan.findNearestSpaceVariant(SEED, 0, 0, kind, 0, 64);
			assertNotNull(cell, "cannot find " + kind + " v0");
			int bx = cell[0] * Level13FdPlan.CELL;
			int bz = cell[1] * Level13FdPlan.CELL;
			for (int lx = 0; lx < Level13FdPlan.CELL; lx++) {
				for (int lz = 0; lz < Level13FdPlan.CELL; lz++) {
					for (int dy = -2; dy <= 8; dy++) {
						BlockState s = Level13FdChunkGenerator.blockAt(SEED, bx + lx, Level13FdPlan.DECK_Y + dy, bz + lz);
						if (s.isAir()) continue;
						String id = Level13FdChunkGenerator.mappedBlockId(s, kind, lx, dy, lz);
						assertTrue(id.startsWith("l13f_"),
								"vanilla block leaked into " + kind + " at " + lx + "," + dy + "," + lz + ": " + id);
						assertNotEquals("iron_bars", id);
						allIds.add(id);
						if (kind == SpaceKind.CORRIDOR && dy == 0) corridorDy0Ids.add(id);
						if (kind == SpaceKind.CORRIDOR && dy == 1) corridorDy1Ids.add(id);
						if (kind == SpaceKind.BANQUET && dy == 0) banquetDy0Ids.add(id);
						if (kind == SpaceKind.FLOWER_SHOP) shopIds.add(id);
						if (kind == SpaceKind.MACHINE_WALL) machineIds.add(id);
						if (kind == SpaceKind.GHOST_OUTPOST) outpostIds.add(id);
					}
				}
			}
		}

		// Bug 1 regression guard: corridor dy=1 MUST actually have flowers and event chairs
		assertTrue(corridorDy1Ids.contains("l13f_event_chair"), "CORRIDOR dy=1 missing event chairs: " + corridorDy1Ids);
		assertTrue(corridorDy1Ids.contains("l13f_rose_cluster"), "CORRIDOR dy=1 missing roses: " + corridorDy1Ids);
		assertTrue(corridorDy1Ids.contains("l13f_hydrangea_bush"), "CORRIDOR dy=1 missing hydrangeas: " + corridorDy1Ids);
		assertTrue(corridorDy1Ids.contains("l13f_tall_fern"), "CORRIDOR dy=1 missing tall ferns: " + corridorDy1Ids);
		assertTrue(corridorDy1Ids.contains("l13f_toxic_flora"), "CORRIDOR dy=1 missing toxic flora: " + corridorDy1Ids);
		assertTrue(allIds.contains("l13f_hanging_vine"), "missing hanging vines");
		assertTrue(allIds.contains("l13f_hanging_basket"), "missing hanging baskets");
		assertTrue(allIds.contains("l13f_flower_arch"), "missing flower arches");

		// Bug 2 regression guard: PLANTER_CURB and BLANK_PAINTING MUST appear
		assertTrue(corridorDy0Ids.contains("l13f_planter_curb"), "CORRIDOR dy=0 missing planter curb");
		assertTrue(banquetDy0Ids.contains("l13f_planter_curb"), "BANQUET dy=0 missing planter curb");
		assertTrue(shopIds.contains("l13f_blank_painting"), "FLOWER_SHOP missing blank paintings");

		// Bug 3 regression guard: dedicated florist wooden counter + vase & watering can
		assertTrue(shopIds.contains("l13f_shop_counter"), "FLOWER_SHOP missing shop counter");
		assertTrue(shopIds.contains("l13f_empty_vase"), "FLOWER_SHOP missing empty vase");
		assertTrue(shopIds.contains("l13f_watering_can"), "FLOWER_SHOP missing watering can");

		// Bug 4 regression guard: industrial steel grate replaces vanilla iron bars
		assertTrue(outpostIds.contains("l13f_steel_grate"), "GHOST_OUTPOST missing steel grate");
		assertTrue(machineIds.contains("l13f_steel_grate") || allIds.contains("l13f_steel_grate"), "missing steel grate");
	}

	@Test
	void chunkQueryBudgetUnder4MsPerChunk() {
		int chunks = 64;
		long start = System.nanoTime();
		int nonAir = 0;
		for (int c = 0; c < chunks; c++) {
			int minX = (c % 8) * 16;
			int minZ = (c / 8) * 16;
			for (int x = 0; x < 16; x++) {
				for (int z = 0; z < 16; z++) {
					for (int y = Level13FdPlan.DECK_Y - 2; y <= Level13FdPlan.DECK_Y + 9; y++) {
						if (!Level13FdChunkGenerator.blockAt(SEED, minX + x, y, minZ + z).isAir()) nonAir++;
					}
				}
			}
		}
		double msPerChunk = (System.nanoTime() - start) / 1_000_000.0 / chunks;
		assertTrue(nonAir > 1000);
		assertTrue(msPerChunk < 4.0, "blockAt too slow: " + msPerChunk + " ms/chunk");
	}
}
