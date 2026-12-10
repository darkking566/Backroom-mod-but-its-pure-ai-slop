package dev.noclip.backrooms.level9;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.noclip.backrooms.level9.Level9Layout.Band;
import dev.noclip.backrooms.level9.Level9Layout.Landing;
import dev.noclip.backrooms.level9.Level9Layout.Spot;
import dev.noclip.backrooms.level9.Level9Layout.Street;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** B02: Level 9's dynamic dimension resources, the street network's bands and the three landings. */
class Level9LayoutTest {
	static final long[] SEEDS = {0L, 1L, -7L, 0x5EEDL, Long.MAX_VALUE};

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void dynamicDimensionResources() throws Exception {
		assertFalse(Files.exists(Path.of("src/main/resources/data/noclip_backrooms/dimension/level_9.json")),
				"Level 9 is a dynamic dimension; a static dimension/level_9.json is forbidden");
		JsonObject type = JsonParser.parseString(Files.readString(
				Path.of("src/main/resources/data/noclip_backrooms/dimension_type/level_9.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		assertEquals(Level9Layout.MIN_Y, type.get("min_y").getAsInt());
		assertEquals(Level9Layout.HEIGHT, type.get("height").getAsInt());
		assertTrue(type.get("has_fixed_time").getAsBoolean(), "stuck at midnight");
		assertTrue(Files.exists(Path.of("src/main/resources/data/noclip_backrooms/worldgen/biome/level_9.json")));
	}

	@Test
	void everyBandShowsUpAndSuburbsComeInClusters() {
		for (long seed : SEEDS) {
			Map<Band, Integer> seen = new EnumMap<>(Band.class);
			for (int x = -4000; x < 4000; x += 13) {
				for (int z = -4000; z < 4000; z += 17) seen.merge(Level9Layout.band(Level9Layout.street(seed, x, z)), 1, Integer::sum);
			}
			int total = seen.values().stream().mapToInt(Integer::intValue).sum();
			for (Band band : Band.values()) assertTrue(seen.getOrDefault(band, 0) > 0, band + " never appears, seed " + seed);
			double forest = seen.get(Band.FOREST) / (double) total, lots = seen.get(Band.LOTS) / (double) total;
			assertTrue(forest > 0.15 && forest < 0.75, "forest share " + forest + " seed " + seed);
			assertTrue(lots > 0.08, "house-lot share " + lots + " seed " + seed);
		}
	}

	@Test
	void highwaysRunTheirLength() {
		for (long seed : SEEDS) {
			int found = 0;
			for (int i = -200; i < 200; i++) {
				if (!Level9Layout.highwayLine(seed, i)) continue;
				Level9Layout.Highway h = Level9Layout.section(seed, i, 3);
				assertTrue(h.length() >= Level9Layout.HIGHWAY_MIN && h.length() <= Level9Layout.HIGHWAY_MAX);
				// Every segment of the section is a street, whatever the cells round it are.
				for (int z = Math.min(h.start(), h.end()); z < Math.max(h.start(), h.end()); z += Level9Layout.CELL) {
					assertTrue(Level9Layout.vertical(seed, i, Math.floorDiv(z, Level9Layout.CELL)), "gap in highway " + i + " at " + z);
				}
				assertEquals(0, h.progress(h.start()), 1e-9);
				assertEquals(h.length(), h.progress(h.end()), 1e-9);
				found++;
			}
			assertTrue(found > 40, "only " + found + " highway lines in 400, seed " + seed);
		}
	}

	@Test
	void streetLandingsAreOnTheRoad() {
		for (long seed : SEEDS) {
			for (int k = 0; k < 40; k++) {
				int x = (k * 7919) % 50_000 - 25_000, z = (k * 104_729) % 50_000 - 25_000;
				Spot spot = Level9Layout.landing(seed, Landing.STREET, x, z);
				Street s = Level9Layout.street(seed, (int) Math.floor(spot.x()), (int) Math.floor(spot.z()));
				assertNotNull(s);
				assertEquals(Band.ROAD, Level9Layout.band(s), "street landing off the road at " + spot);
				var under = Level9ChunkGenerator.blockAt(seed, (int) Math.floor(spot.x()), (int) Math.ceil(spot.y()) - 1, (int) Math.floor(spot.z()));
				assertTrue(under == Level9Streets.ASPHALT || under == Level9Streets.ASPHALT_HALF || under == Level9Streets.PAINT
						|| under == Level9Streets.PUDDLE || under == Level9Streets.PAINT_HALF || under == Level9Streets.PUDDLE_HALF, "not standing on the road at " + spot + ": " + under);
			}
		}
	}

	@Test
	void porchLandingsAreInAFrontLotFacingTheStreet() {
		for (long seed : SEEDS) {
			for (int k = 0; k < 40; k++) {
				int x = (k * 7919) % 50_000 - 25_000, z = (k * 104_729) % 50_000 - 25_000;
				Spot spot = Level9Layout.landing(seed, Landing.PORCH, x, z);
				Street s = Level9Layout.street(seed, (int) Math.floor(spot.x()), (int) Math.floor(spot.z()));
				assertNotNull(s);
				assertEquals(Band.LOTS, Level9Layout.band(s), "porch not in a lot at " + spot);
				assertTrue(s.d() < Level9Layout.LOT_NEAR + Level9Layout.LOT_D, "porch beyond the lot at " + spot);
			}
		}
	}

	@Test
	void caveLandingsAreAtAMouthWithATrailDownToTheStreet() {
		for (long seed : SEEDS) {
			int caves = 0;
			for (int k = 0; k < 30; k++) {
				int x = (k * 7919) % 50_000 - 25_000, z = (k * 104_729) % 50_000 - 25_000;
				Spot spot = Level9Layout.cave(seed, x, z);
				if (spot == null) continue;
				caves++;
				int bx = (int) Math.floor(spot.x()), bz = (int) Math.floor(spot.z());
				Level9ChunkGenerator.Column c = Level9ChunkGenerator.column(seed, bx, bz);
				assertNotNull(c.mouth(), "cave landing not at a mouth: " + spot);
				assertEquals(Band.FOREST, c.band(), "cave mouth out of the forest at " + spot);
				assertEquals(Level9ChunkGenerator.GRAVEL, Level9ChunkGenerator.blockAt(seed, c, (int) spot.y() - 1), "no gravel underfoot at " + spot);
				assertTrue(c.trees().stream().noneMatch(t -> t.x() == bx && t.z() == bz), "a tree grows out of the landing at " + spot);
				// The trail: gravel then dirt, unbroken, all the way down to the sidewalk.
				Street st = c.mouth().street();
				for (int o = Level9Layout.LOT_NEAR; o < Level9Layout.MOUTH_DEPTH; o++) {
					int[] w = new Street(st.vertical(), st.line(), st.seg(), 0, st.side(), 0, true).world(o, c.mouth().trailAlong());
					Level9ChunkGenerator.Column t = Level9ChunkGenerator.column(seed, w[0], w[1]);
					var top = Level9ChunkGenerator.blockAt(seed, t, t.ground());
					assertTrue(top == Level9ChunkGenerator.TRAIL || top == Level9ChunkGenerator.GRAVEL, "trail broken at " + o + ": " + top);
				}
			}
			assertTrue(caves >= 28, "only " + caves + " of 30 arrivals found a cave mouth, seed " + seed);
		}
	}
}
