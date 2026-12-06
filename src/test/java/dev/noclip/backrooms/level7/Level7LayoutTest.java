package dev.noclip.backrooms.level7;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** B02 skeleton of Level 7: dynamic dimension resources, height bands, start shelf and drop, entrance house. */
class Level7LayoutTest {
	private static final long[] SEEDS = {0L, 1L, -7L, 0x5EEDL, Long.MAX_VALUE};

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void dynamicDimensionResourcesAre192High() throws Exception {
		assertFalse(Files.exists(Path.of("src/main/resources/data/noclip_backrooms/dimension/level_7.json")),
				"Level 7 is a dynamic dimension; a static dimension/level_7.json is forbidden");
		JsonObject type = JsonParser.parseString(Files.readString(
				Path.of("src/main/resources/data/noclip_backrooms/dimension_type/level_7.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		assertEquals(Level7Layout.MIN_Y, type.get("min_y").getAsInt());
		assertEquals(Level7Layout.HEIGHT, type.get("height").getAsInt());
		assertEquals(Level7Layout.HEIGHT, type.get("logical_height").getAsInt());
		assertTrue(Files.exists(Path.of("src/main/resources/data/noclip_backrooms/worldgen/biome/level_7.json")));
	}

	@Test
	void bandsMatchThePlan() {
		assertEquals(Level7Layout.Band.SKY, Level7Layout.bandAt(128));
		assertEquals(Level7Layout.Band.DAYLIGHT, Level7Layout.bandAt(127));
		assertEquals(Level7Layout.Band.DAYLIGHT, Level7Layout.bandAt(96));
		assertEquals(Level7Layout.Band.TWILIGHT, Level7Layout.bandAt(95));
		assertEquals(Level7Layout.Band.TWILIGHT, Level7Layout.bandAt(56));
		assertEquals(Level7Layout.Band.MIDNIGHT, Level7Layout.bandAt(55));
		assertEquals(Level7Layout.Band.MIDNIGHT, Level7Layout.bandAt(24));
		assertEquals(Level7Layout.Band.ABYSS, Level7Layout.bandAt(23));
	}

	@Test
	void doorThresholdIsFiveAboveTheSea() {
		assertEquals(133, Level7Layout.SLAB_Y);
		assertEquals(5, Level7Layout.SLAB_Y - Level7Layout.SURFACE_Y);
	}

	@Test
	void startShelfIsShallowThenDropsNearVertically() {
		for (long seed : SEEDS) {
			int c = Level7Layout.HOUSE_CENTER;
			int shelf = Level7Layout.seabedY(seed, c, c);
			assertTrue(shelf >= 120 && shelf <= Level7Layout.SEA_TOP - 1, "shelf a few blocks deep, got " + shelf);
			// Along every compass direction the floor goes from the shelf to the deep within a handful of blocks.
			for (int[] dir : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int lastShelf = -1, firstDeep = -1;
				for (int r = 0; r < 70; r++) {
					int y = Level7Layout.seabedY(seed, c + dir[0] * r, c + dir[1] * r);
					if (y >= 118) lastShelf = r;
					if (firstDeep < 0 && y < Level7Layout.TWILIGHT_MIN_Y) firstDeep = r;
				}
				assertTrue(firstDeep > 0, "the deep must be reached");
				assertTrue(firstDeep - lastShelf <= Level7Layout.CLIFF_WIDTH + 1,
						"drop must be near-vertical: shelf ends at " + lastShelf + ", deep at " + firstDeep);
			}
		}
	}

	@Test
	void deepFloorIsNeverFlat() {
		for (long seed : SEEDS) {
			for (int[] o : new int[][] {{400, 400}, {-900, 250}, {3000, -1700}}) {
				double sum = 0, sq = 0;
				int n = 0;
				for (int dx = 0; dx < 16; dx++) {
					for (int dz = 0; dz < 16; dz++) {
						int y = Level7Layout.seabedY(seed, o[0] + dx, o[1] + dz);
						assertTrue(y >= 2 && y < Level7Layout.MIDNIGHT_MIN_Y);
						sum += y;
						sq += (double) y * y;
						n++;
					}
				}
				double mean = sum / n;
				assertTrue(Math.sqrt(sq / n - mean * mean) > 1.3, "16x16 deep floor sample too flat at " + o[0] + "," + o[1]);
			}
		}
	}

	@Test
	void entranceHouseHasAFloorAWayOutAndAWayBack() {
		long seed = 42L;
		int c = Level7Layout.HOUSE_CENTER;
		int y = Level7Layout.SLAB_Y;
		assertFalse(Level7ChunkGenerator.blockAt(seed, c, y, c).isAir(), "house floor");
		assertTrue(Level7ChunkGenerator.blockAt(seed, c, y + 1, c).isAir(), "standing room inside");
		assertTrue(Level7ChunkGenerator.blockAt(seed, c, y + 2, c).isAir());
		assertTrue(Level7ChunkGenerator.blockAt(seed, Level7Layout.DOOR_X, y + 1, Level7Layout.DOOR_Z).isAir(), "doorway");
		assertTrue(Level7ChunkGenerator.blockAt(seed, Level7Layout.DOOR_X - 1, y, Level7Layout.PORCH_MIN_Z).isAir(), "porch hole");
		assertTrue(Level7ChunkGenerator.blockAt(seed, Level7Layout.DOOR_X - 1, Level7Layout.SEA_TOP, Level7Layout.PORCH_MIN_Z)
				.is(Blocks.WATER), "sea right below the porch");
		for (int ly = Level7Layout.seabedY(seed, Level7Layout.DOOR_X, Level7Layout.LADDER_Z) + 1; ly <= y; ly++) {
			assertTrue(Level7ChunkGenerator.blockAt(seed, Level7Layout.DOOR_X, ly, Level7Layout.LADDER_Z).is(Blocks.LADDER),
					"ladder back up at y=" + ly);
		}
		assertTrue(Level7ChunkGenerator.blockAt(seed, c, Level7Layout.HOUSE_ROOF_Y, c).is(Blocks.SEA_LANTERN), "ceiling light");
	}

	@Test
	void outsideTheStartRegionThereIsNothingAboveTheSea() {
		for (int y = Level7Layout.SURFACE_Y; y <= Level7Layout.MAX_Y; y += 7) {
			assertTrue(Level7ChunkGenerator.blockAt(9L, 500, y, 500).isAir());
		}
		assertTrue(Level7ChunkGenerator.blockAt(9L, 500, Level7Layout.SEA_TOP, 500).is(Blocks.WATER));
	}
}
