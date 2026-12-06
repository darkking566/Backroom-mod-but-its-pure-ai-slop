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
	void entranceHouseHasAFloorAWayOutAndAWayBack() {
		long seed = 42L;
		int c = Level7Layout.HOUSE_CENTER;
		int y = Level7Layout.SLAB_Y;
		assertFalse(Level7ChunkGenerator.blockAt(standIn(), seed, c, y, c).isAir(), "house floor");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, c, y + 1, c).isAir(), "standing room inside");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, c, y + 2, c).isAir());
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.DOOR_X, y + 1, Level7Layout.DOOR_Z).isAir(), "doorway");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.DOOR_X - 1, y, Level7Layout.PORCH_MIN_Z).isAir(), "porch hole");
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.DOOR_X - 1, Level7Layout.SEA_TOP, Level7Layout.PORCH_MIN_Z)
				.is(Blocks.WATER), "sea right below the porch");
		for (int ly = Level7Layout.seabedY(seed, Level7Layout.DOOR_X, Level7Layout.LADDER_Z) + 1; ly <= y; ly++) {
			assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, Level7Layout.DOOR_X, ly, Level7Layout.LADDER_Z).is(Blocks.LADDER),
					"ladder back up at y=" + ly);
		}
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), seed, c, Level7Layout.HOUSE_ROOF_Y, c).is(Blocks.SEA_LANTERN), "ceiling light");
	}

	@Test
	void outsideTheStartRegionThereIsNothingAboveTheSea() {
		for (int y = Level7Layout.SURFACE_Y; y <= Level7Layout.MAX_Y; y += 7) {
			assertTrue(Level7ChunkGenerator.blockAt(standIn(), 9L, 500, y, 500).isAir());
		}
		assertTrue(Level7ChunkGenerator.blockAt(standIn(), 9L, 500, Level7Layout.SEA_TOP, 500).is(Blocks.WATER));
	}

	/** Distinct vanilla stand-ins for the l7_ materials: unit tests cannot register blocks. */
	static Level7ChunkGenerator.Palette standIn() {
		return new Level7ChunkGenerator.Palette(Blocks.BASALT.defaultBlockState(), Blocks.TUFF.defaultBlockState(),
				Blocks.BLACKSTONE.defaultBlockState(), Blocks.MOSS_BLOCK.defaultBlockState(), Blocks.SMOOTH_STONE.defaultBlockState(),
				Blocks.HAY_BLOCK.defaultBlockState(), Blocks.SPONGE.defaultBlockState(), Blocks.POLISHED_ANDESITE.defaultBlockState(),
				Blocks.STONE.defaultBlockState(), Blocks.STRIPPED_OAK_LOG.defaultBlockState());
	}

	@Test
	void terrainAndHouseUseTheLevel7Materials() {
		var m = standIn();
		var palette = java.util.List.of(m.basalt(), m.tideRock(), m.tarRock(), m.carpetScrap(), m.slab(), m.carpet(), m.puddle(),
				m.wall(), m.roof(), m.beam());
		java.util.Set<net.minecraft.world.level.block.state.BlockState> seen = new java.util.HashSet<>();
		for (long seed : SEEDS) {
			for (int x = -40; x < 200; x += 3) {
				for (int z = -40; z < 200; z += 5) {
					int top = Level7Layout.seabedY(seed, x, z);
					for (int y = 1; y <= top; y++) {
						var state = Level7ChunkGenerator.blockAt(m, seed, x, y, z);
						if (state.is(Blocks.LADDER) || state.is(Blocks.DARK_OAK_LOG)) continue; // B07 rope ladder and post
						assertTrue(palette.contains(state), "not an l7_ material: " + state + " at " + x + "," + y + "," + z);
						seen.add(state);
					}
				}
			}
		}
		for (var b : java.util.List.of(m.basalt(), m.tideRock(), m.tarRock(), m.carpetScrap())) {
			assertTrue(seen.contains(b), "terrain never uses " + b);
		}
		int c = Level7Layout.HOUSE_CENTER;
		assertEquals(m.carpet(), Level7ChunkGenerator.blockAt(m, 0L, c + 1, Level7Layout.SLAB_Y, c + 1), "house floor");
		assertEquals(m.puddle(), Level7ChunkGenerator.blockAt(m, 0L, Level7Layout.DOOR_X, Level7Layout.SLAB_Y, Level7Layout.DOOR_Z - 1), "puddle by the door");
		assertEquals(m.wall(), Level7ChunkGenerator.blockAt(m, 0L, Level7Layout.HOUSE_MIN, Level7Layout.SLAB_Y + 1, c));
		assertEquals(m.roof(), Level7ChunkGenerator.blockAt(m, 0L, c + 1, Level7Layout.HOUSE_ROOF_Y, c + 2));
		assertEquals(m.beam(), Level7ChunkGenerator.blockAt(m, 0L, c + 1, Level7Layout.HOUSE_ROOF_Y, c));
		assertEquals(m.slab(), Level7ChunkGenerator.blockAt(m, 0L, c + 12, Level7Layout.SLAB_Y, c));
	}
}
