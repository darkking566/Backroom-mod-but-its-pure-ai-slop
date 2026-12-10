package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level8.Level8Caves.Air;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** B15: drowned diving tubes, flood-prone caves, the cold pools. */
class Level8WaterTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void someCavesBelowTheSettlementsAreDrownedAndSomeFloodNeverOnTheAvenue() {
		int drowned = 0, prone = 0, down = 0;
		for (long seed : new long[] {1, 42, -9001}) {
			for (int cx = -12; cx <= 12; cx++) {
				for (int cy = 0; cy < 12; cy++) {
					for (int cz = -12; cz <= 12; cz++) {
						boolean d = Level8Caves.flooded(seed, cx, cy, cz), f = Level8Caves.floodProne(seed, cx, cy, cz);
						assertFalse(d && f, "a drowned cave is not also flood-prone");
						if ((d || f) && Level8Avenue.kind(cx, cy, cz) != null) throw new AssertionError("the avenue floods at " + cx + "," + cy + "," + cz);
						if (d) assertTrue(cy * Level8Caves.CELL < Level8Layout.SETTLEMENT_MIN_Y, "a drowned cave up among the settlements");
						if (Level8Caves.shuffles(seed, cx, cy, cz) && Level8Caves.gravity(seed, cx, cy, cz) == net.minecraft.core.Direction.DOWN) down++;
						if (d) drowned++;
						if (f) prone++;
					}
				}
			}
		}
		assertTrue(drowned > down * 0.01 && drowned < down * 0.1, "drowned " + drowned + " of " + down + " down caves");
		assertTrue(prone > down * 0.1 && prone < down * 0.4, "flood-prone " + prone + " of " + down);
	}

	@Test
	void aDrownedCaveHasNoAirLeft() {
		long seed = 42;
		for (int cx = -12; cx <= 12; cx++) {
			for (int cy = 0; cy < 7; cy++) {
				for (int cz = -12; cz <= 12; cz++) {
					if (!Level8Caves.flooded(seed, cx, cy, cz)) continue;
					int water = 0;
					for (int i = 0; i < Level8Caves.CELL; i++) {
						for (int j = 0; j < Level8Caves.CELL; j++) {
							for (int k = 0; k < Level8Caves.CELL; k += 4) {
								var s = Level8ChunkGenerator.blockAt(seed, cx * Level8Caves.CELL + i, cy * Level8Caves.CELL + k, cz * Level8Caves.CELL + j);
								assertFalse(s.isAir(), "air in a drowned cave at " + cx + "," + cy + "," + cz);
								if (s.is(Blocks.BUBBLE_COLUMN)) water++;
							}
						}
					}
					assertTrue(water > 0, "a drowned cave with no water");
					return;
				}
			}
		}
		throw new AssertionError("no drowned cave near the middle of seed 42");
	}

	@Test
	void theColdPoolsChillTwiceAsFast() {
		double high = Level8Survival.nextCold(10, true, false, false, Air.NORMAL), low = Level8Survival.nextCold(10, true, true, false, Air.NORMAL);
		assertTrue(low - 10 > (high - 10) * 1.9, "pool water " + low + " against " + high);
	}
}
