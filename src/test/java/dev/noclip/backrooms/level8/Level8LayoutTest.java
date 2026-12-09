package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** B02 skeleton of Level 8: dynamic dimension resources, height bands, the entrance pool, its shore and the sign. */
class Level8LayoutTest {
	private static final long[] SEEDS = {0L, 1L, -7L, 0x5EEDL, Long.MAX_VALUE};

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void dynamicDimensionResourcesAre384High() throws Exception {
		assertFalse(Files.exists(Path.of("src/main/resources/data/noclip_backrooms/dimension/level_8.json")),
				"Level 8 is a dynamic dimension; a static dimension/level_8.json is forbidden");
		JsonObject type = JsonParser.parseString(Files.readString(
				Path.of("src/main/resources/data/noclip_backrooms/dimension_type/level_8.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		assertEquals(Level8Layout.MIN_Y, type.get("min_y").getAsInt());
		assertEquals(384, type.get("height").getAsInt());
		assertEquals(Level8Layout.HEIGHT, type.get("logical_height").getAsInt());
		assertTrue(Files.exists(Path.of("src/main/resources/data/noclip_backrooms/worldgen/biome/level_8.json")));
	}

	@Test
	void bandsMatchThePlan() {
		assertEquals(Level8Layout.Band.UPPER, Level8Layout.bandAt(383));
		assertEquals(Level8Layout.Band.UPPER, Level8Layout.bandAt(300));
		assertEquals(Level8Layout.Band.SETTLEMENT, Level8Layout.bandAt(299));
		assertEquals(Level8Layout.Band.SETTLEMENT, Level8Layout.bandAt(220));
		assertEquals(Level8Layout.Band.DANGER, Level8Layout.bandAt(219));
		assertEquals(Level8Layout.Band.DANGER, Level8Layout.bandAt(140));
		assertEquals(Level8Layout.Band.ANCIENT, Level8Layout.bandAt(139));
		assertEquals(Level8Layout.Band.ANCIENT, Level8Layout.bandAt(60));
		assertEquals(Level8Layout.Band.COLD_POOL, Level8Layout.bandAt(59));
		assertEquals(Level8Layout.Band.UPPER, Level8Layout.bandAt(Level8Layout.POOL_TOP));
	}

	@Test
	void bedrockAboveAndBelowRockElsewhere() {
		for (long seed : SEEDS) {
			assertTrue(Level8ChunkGenerator.blockAt(seed, 500, Level8Layout.MIN_Y, -300).is(Blocks.BEDROCK));
			assertTrue(Level8ChunkGenerator.blockAt(seed, 500, Level8Layout.MAX_Y, -300).is(Blocks.BEDROCK));
			assertTrue(Level8ChunkGenerator.blockAt(seed, 500, 200, -300).is(Blocks.STONE));
		}
	}

	@Test
	void arrivalSurfacesInThePoolUnderOpenAir() {
		for (long seed : SEEDS) {
			double[] at = Level8Layout.arrival();
			int x = (int) Math.floor(at[0]), y = (int) Math.floor(at[1]), z = (int) Math.floor(at[2]);
			assertTrue(Level8ChunkGenerator.blockAt(seed, x, y, z).is(Blocks.WATER), "arrival is not in water");
			assertTrue(Level8ChunkGenerator.blockAt(seed, x, y - 2, z).is(Blocks.WATER), "pool is too shallow to come up out of");
			for (int up = 1; up <= 3; up++) assertTrue(Level8ChunkGenerator.blockAt(seed, x, y + up, z).isAir(), "no air above the pool");
		}
	}

	@Test
	void poolWaterNeverTouchesOpenAirSideways() {
		// Every water block's sideways neighbours are water or solid: the pool never spills or flows.
		for (long seed : SEEDS) {
			int r = Level8Layout.CAVERN_REACH + 1;
			int waterCells = 0;
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					for (int y = Level8Layout.POOL_TOP - 8; y <= Level8Layout.POOL_TOP + 1; y++) {
						if (!Level8ChunkGenerator.blockAt(seed, x, y, z).is(Blocks.WATER)) continue;
						waterCells++;
						for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
							BlockState n = Level8ChunkGenerator.blockAt(seed, x + d[0], y, z + d[1]);
							assertFalse(n.isAir(), "water at " + x + "," + y + "," + z + " spills sideways (seed " + seed + ")");
						}
						assertFalse(Level8ChunkGenerator.blockAt(seed, x, y - 1, z).isAir(), "water floats over air");
					}
				}
			}
			assertTrue(waterCells > 80, "pool too small: " + waterCells);
		}
	}

	@Test
	void dryShoreWithinAFewStrokes() {
		for (long seed : SEEDS) {
			int shoreCells = 0;
			for (int x = -9; x <= 9; x++) {
				for (int z = -9; z <= 9; z++) {
					if (!Level8Layout.inCavern(seed, x, z) || Level8Layout.inPool(seed, x, z)) continue;
					int floor = Level8Layout.floorY(seed, x, z);
					if (floor < Level8Layout.POOL_TOP || floor > Level8Layout.POOL_TOP + 1) continue;
					if (Level8ChunkGenerator.blockAt(seed, x, floor + 1, z).isAir() && Level8ChunkGenerator.blockAt(seed, x, floor + 2, z).isAir()) {
						shoreCells++;
					}
				}
			}
			assertTrue(shoreCells > 40, "almost no shore to climb onto: " + shoreCells);
		}
	}

	@Test
	void caveIsNotFlat() {
		for (long seed : SEEDS) {
			double sum = 0, sq = 0;
			int n = 0;
			for (int x = -12; x <= 12; x++) {
				for (int z = -12; z <= 12; z++) {
					if (!Level8Layout.inCavern(seed, x, z)) continue;
					int c = Level8Layout.ceilingY(seed, x, z);
					sum += c;
					sq += (double) c * c;
					n++;
				}
			}
			double mean = sum / n;
			assertTrue(Math.sqrt(sq / n - mean * mean) > 1.5, "ceiling is flat");
		}
	}

	@Test
	void welcomeSignStandsOnTheShoreFacingThePool() {
		for (long seed : SEEDS) {
			int x = Level8Layout.POOL_X, y = Level8Layout.SIGN_Y, z = Level8Layout.SIGN_Z;
			assertTrue(Level8Layout.inCavern(seed, x, z) && !Level8Layout.inPool(seed, x, z));
			for (int dx = -1; dx <= 1; dx++) {
				assertTrue(Level8ChunkGenerator.blockAt(seed, x + dx, y, z).is(Blocks.DARK_OAK_PLANKS));
				assertTrue(Level8ChunkGenerator.blockAt(seed, x + dx, y + 1, z).is(Blocks.DARK_OAK_PLANKS));
			}
			assertTrue(Level8ChunkGenerator.blockAt(seed, x, y, z + 1).is(Blocks.LIGHT), "no glow in front of the paint");
			assertTrue(y + 2 < Level8Layout.ceilingY(seed, x, z), "sign is buried in the ceiling");
		}
		assertEquals(net.minecraft.core.Direction.SOUTH, Level8Exits.welcome().facing());
	}
}
