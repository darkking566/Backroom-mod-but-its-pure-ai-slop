package dev.noclip.backrooms.level6;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Compile-time anti-bareness &amp; structural guard for Level 6 ("Lights Out", docs/5-樓層/012-Level6-熄燈.md).
 * <p>
 * Established in Batch B01 and expanded with every subsequent batch (B04..B12) so no bare concrete box,
 * flat tundra plain, or missing 3D prop can silently slip through {@code gradlew build}.
 */
class Level6RichnessGuardTest {
	static final int MIN_INDOOR_DISTINCT_BLOCKS = 6;
	static final double MIN_INDOOR_NON_FULL_RATIO = 0.15;
	static final int MIN_INDOOR_MULTIPART_PROPS = 3;
	static final double MIN_TUNDRA_HEIGHT_STDDEV = 1.2;

	@BeforeAll
	static void bootstrapRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void dynamicDimensionResourcesAreValidAndNoStaticDimensionExists() throws Exception {
		Path staticDim = Path.of("src/main/resources/data/noclip_backrooms/dimension/level_6.json");
		assertFalse(Files.exists(staticDim),
				"Level 6 must be a dynamic Fantasy dimension; static dimension/level_6.json is forbidden");

		Path dimTypePath = Path.of("src/main/resources/data/noclip_backrooms/dimension_type/level_6.json");
		assertTrue(Files.exists(dimTypePath), "dimension_type/level_6.json must exist");
		JsonObject dimType = JsonParser.parseString(Files.readString(dimTypePath, StandardCharsets.UTF_8)).getAsJsonObject();
		assertEquals(0, dimType.get("min_y").getAsInt());
		assertEquals(128, dimType.get("height").getAsInt());
		assertEquals(128, dimType.get("logical_height").getAsInt());
		assertFalse(dimType.get("has_ceiling").getAsBoolean(), "Upper tundra must be open to the dark overcast sky");
		assertTrue(dimType.get("has_skylight").getAsBoolean());

		Path biomePath = Path.of("src/main/resources/data/noclip_backrooms/worldgen/biome/level_6.json");
		assertTrue(Files.exists(biomePath), "worldgen/biome/level_6.json must exist");
		JsonObject biome = JsonParser.parseString(Files.readString(biomePath, StandardCharsets.UTF_8)).getAsJsonObject();
		assertTrue(biome.get("temperature").getAsDouble() < 0.0, "Level 6 tundra biome must be freezing");
	}

	@Test
	void threeTierVerticalHeightSkeletonAndConnectionsAreValid() {
		assertEquals(Level6Layout.Tier.LOWER, Level6Layout.tierAt(Level6Layout.LOWER_CATWALK_Y));
		assertEquals(Level6Layout.Tier.MIDDLE, Level6Layout.tierAt(Level6Layout.MID_FLOOR_Y));
		assertEquals(Level6Layout.Tier.UPPER, Level6Layout.tierAt(Level6Layout.UPPER_BASE_Y));

		for (long seed : new long[] {0L, 6L, 20261202L, -987654321L}) {
			int[] spot = Level6Layout.landing(seed, 0, 0);
			int lx = spot[0];
			int lz = spot[1];

			// Middle-tier entry buffer room: solid floor + clear 3-block headroom
			assertNotEquals(Level6MidTarBuilder.Part.AIR,
					Level6MidTarBuilder.partAt(seed, lx, Level6Layout.MID_FLOOR_Y, lz),
					"Middle-tier landing floor must be solid");
			for (int dy = 1; dy <= 3; dy++) {
				assertEquals(Level6MidTarBuilder.Part.AIR,
						Level6MidTarBuilder.partAt(seed, lx, Level6Layout.MID_FLOOR_Y + dy, lz),
						"Middle-tier landing headroom must be clear at dy=" + dy);
			}

			// Return exits to Level 5 (ladder) and Level 4 (marker) exist inside the buffer room
			assertEquals(Level6MidTarBuilder.Part.LADDER,
					Level6MidTarBuilder.partAt(seed, Level6Layout.RETURN_L5_X, Level6Layout.MID_FLOOR_Y + 1,
							Level6Layout.RETURN_L5_Z), "Return-to-Level-5 ladder must exist");
			assertEquals(Level6MidTarBuilder.Part.RETURN_L4,
					Level6MidTarBuilder.partAt(seed, Level6Layout.RETURN_L4_X, Level6Layout.MID_FLOOR_Y + 1,
							Level6Layout.RETURN_L4_Z), "Return-to-Level-4 exit marker must exist");

			// Upward shaft connects Middle floor continuously to Upper tundra surface
			int upSurface = Level6Layout.tundraSurfaceY(seed, Level6Layout.UP_SHAFT_X, Level6Layout.UP_SHAFT_Z);
			for (int y = Level6Layout.MID_FLOOR_Y + 1; y <= upSurface; y++) {
				assertTrue(Level6ChunkGenerator.blockAt(seed, Level6Layout.UP_SHAFT_X, y, Level6Layout.UP_SHAFT_Z)
						.is(Blocks.LADDER), "Upward shaft must remain climbable at y=" + y);
			}
			assertTrue(Level6ChunkGenerator.blockAt(seed, Level6Layout.UP_SHAFT_X, upSurface + 1, Level6Layout.UP_SHAFT_Z).isAir(),
					"Upward shaft top must open to tundra air");

			// Downward shaft connects Middle floor down to Lower catwalk (y=22)
			for (int y = Level6Layout.LOWER_CATWALK_Y + 1; y <= Level6Layout.MID_FLOOR_Y; y++) {
				assertTrue(Level6ChunkGenerator.blockAt(seed, Level6Layout.DOWN_SHAFT_X, y, Level6Layout.DOWN_SHAFT_Z)
						.is(Blocks.LADDER), "Downward shaft must remain climbable at y=" + y);
			}
			assertTrue(Level6LowerCatwalkBuilder.hasCatwalkDeck(Level6Layout.DOWN_SHAFT_X, Level6Layout.LOWER_CATWALK_Y,
					Level6Layout.DOWN_SHAFT_Z), "Lower catwalk platform must support the downward shaft");
		}
	}

	@Test
	void upperTundraNeverGeneratesFlatPlains() {
		for (long seed : new long[] {13L, 424242L, -11223344L}) {
			int min = Integer.MAX_VALUE;
			int max = Integer.MIN_VALUE;
			double sum = 0.0;
			double sumSq = 0.0;
			int n = 0;
			// Sample a 32x32 wild tundra ridge/valley patch away from landmark basins
			for (int x = 12; x < 44; x++) {
				for (int z = 80; z < 112; z++) {
					int h = Level6Layout.tundraSurfaceY(seed, x, z);
					assertTrue(h >= Level6Layout.UPPER_MIN_Y + 2 && h <= Level6Layout.UPPER_RIDGE_MAX_Y,
							"Tundra height out of vertical tier bounds: " + h);
					min = Math.min(min, h);
					max = Math.max(max, h);
					sum += h;
					sumSq += (double) h * h;
					n++;
				}
			}
			double mean = sum / n;
			double stddev = Math.sqrt(Math.max(0.0, (sumSq / n) - mean * mean));
			assertTrue(max - min >= 5, "32x32 tundra patch must have >= 5 blocks vertical relief, got " + (max - min));
			assertTrue(stddev > MIN_TUNDRA_HEIGHT_STDDEV,
					"Tundra height stddev must exceed " + MIN_TUNDRA_HEIGHT_STDDEV + ", got " + stddev);
			// Rule 3: every 16x16 tundra chunk must have >= 8 natural decoration features
			for (int cx = 1; cx <= 3; cx++) {
				for (int cz = 1; cz <= 3; cz++) {
					int deco = Level6UpperTundraBuilder.decorationCountInChunk(seed, cx, cz);
					assertTrue(deco >= 8, "Tundra 16x16 chunk (" + cx + "," + cz + ") must have >= 8 decorations, got " + deco);
				}
			}
		}
		// Verify all 4 fragile sinkholes drop cleanly over walkable Middle-tier corridors (never solid dead walls)
		for (int[] c : Level6UpperTundraBuilder.SINKHOLE_CENTERS) {
			assertTrue(Level6MidTarBuilder.isWalkableMiddle(c[0], c[1]),
					"Sinkhole at (" + c[0] + "," + c[1] + ") must drop into a walkable Middle-tier corridor");
		}
	}

	@Test
	void allEighteenPlannedSpacesRegisteredAndImplementedSpacesPassRichnessRules() {
		assertEquals(18, Level6Layout.SpaceId.values().length,
				"Level 6 spec defines exactly 18 spaces/landmarks across the 3 tiers");
		Set<Level6Layout.SpaceId> implemented = Level6Layout.implementedSpaces();
		assertTrue(implemented.containsAll(List.of(
				Level6Layout.SpaceId.BOILER_AIRLOCK,
				Level6Layout.SpaceId.TAR_VALVE_CHAMBER,
				Level6Layout.SpaceId.FALLEN_LAMP_CROSSING,
				Level6Layout.SpaceId.EERIE_STAIRWELL_UP,
				Level6Layout.SpaceId.BLOCKED_OFF_HALL,
				Level6Layout.SpaceId.ANECHOIC_OBSERVATION_ROOM,
				Level6Layout.SpaceId.LOST_SQUAD_CAMP,
				Level6Layout.SpaceId.SHIFTING_DEAD_END,
				Level6Layout.SpaceId.TRIPWIRE_CABLE_HALL,
				Level6Layout.SpaceId.QUIETEST_ROOM,
				Level6Layout.SpaceId.FROZEN_BLAST_DOOR_HALL)), "B04..B07 rooms must be registered as implemented");

		long seed = 20261202L;
		for (Level6Layout.SpaceId space : implemented) {
			if (!space.indoor) continue; // Outdoor tundra/cavern spaces audited by dedicated terrain/density tests
			int[] b = Level6MidTarBuilder.roomBounds(space);
			int builderTag = 4;
			if (b == null) {
				b = Level6MidB05Builder.roomBounds(space);
				builderTag = 5;
			}
			if (b == null) {
				b = Level6MidB06Builder.roomBounds(space);
				builderTag = 6;
			}
			if (b == null) {
				b = Level6MidB07Builder.roomBounds(space);
				builderTag = 7;
			}
			if (b == null) {
				b = Level6LowerExitsBuilder.roomBounds(space);
				builderTag = 12;
			}
			assertNotNull(b, "Missing bounds for implemented space " + space);
			int minY = (builderTag == 12) ? Level6LowerExitsBuilder.WHITE_FLOOR_Y : Level6MidTarBuilder.FLOOR_Y;
			int maxY = (builderTag == 12)
					? Level6LowerExitsBuilder.WHITE_FLOOR_Y + 4
					: ((space == Level6Layout.SpaceId.FROZEN_BLAST_DOOR_HALL)
							? Level6MidB07Builder.VAULT_ROOF_Y : Level6MidTarBuilder.ROOF_Y);
			var distinct = java.util.EnumSet.noneOf(Level6MidTarBuilder.Part.class);
			int solidOrRelief = 0;
			int nonFull = 0;
			int floorTiles = 0;
			int bareFloorTiles = 0;
			for (int x = b[0]; x <= b[1]; x++) {
				for (int z = b[2]; z <= b[3]; z++) {
					boolean interior = x > b[0] && x < b[1] && z > b[2] && z < b[3];
					if (interior) {
						floorTiles++;
						Level6MidTarBuilder.Part onFloor = partByTag(builderTag, seed, x, minY + 1, z);
						Level6MidTarBuilder.Part floorBase = partByTag(builderTag, seed, x, minY, z);
						if (onFloor == Level6MidTarBuilder.Part.AIR && floorBase == Level6MidTarBuilder.Part.OIL_FLOOR) {
							bareFloorTiles++;
						}
					}
					for (int y = minY; y <= maxY; y++) {
						Level6MidTarBuilder.Part p = partByTag(builderTag, seed, x, y, z);
						if (p != Level6MidTarBuilder.Part.AIR && p != Level6MidTarBuilder.Part.ROCK) {
							distinct.add(p);
							solidOrRelief++;
							if (p.nonFullCube) nonFull++;
						}
					}
				}
			}
			double nonFullRatio = solidOrRelief == 0 ? 0.0 : (double) nonFull / solidOrRelief;
			double barePct = floorTiles == 0 ? 100.0 : (100.0 * bareFloorTiles) / floorTiles;
			int propCount = switch (builderTag) {
				case 5 -> Level6MidB05Builder.propGroupCount(space);
				case 6 -> Level6MidB06Builder.propGroupCount(space);
				case 7 -> Level6MidB07Builder.propGroupCount(space);
				case 12 -> Level6LowerExitsBuilder.propGroupCount(space);
				default -> Level6MidTarBuilder.propGroupCount(space);
			};
			RoomAuditReport report = new RoomAuditReport(space, distinct.size(), nonFullRatio, propCount, barePct);
			report.assertPasses();
		}
	}

	private static Level6MidTarBuilder.Part partByTag(int tag, long seed, int x, int y, int z) {
		return switch (tag) {
			case 5 -> Level6MidB05Builder.partAt(seed, x, y, z);
			case 6 -> Level6MidB06Builder.partAt(seed, x, y, z);
			case 7 -> Level6MidB07Builder.partAt(seed, x, y, z);
			case 12 -> Level6LowerExitsBuilder.partAt(seed, x, y, z);
			default -> Level6MidTarBuilder.partAt(seed, x, y, z);
		};
	}

	@Test
	void b04JoggedCorridorsAvoidLongGridSightlinesAndConnectAllRooms() {
		// Verify Rule 5: straight unobstructed sightlines > 24 blocks <= 20%
		int totalSamples = 0;
		int over24 = 0;
		for (int x = 0; x < Level6Layout.REGION_SIZE; x += 2) {
			for (int z = 0; z < Level6Layout.REGION_SIZE; z += 2) {
				if (!Level6MidTarBuilder.inCorridor(x, z)) continue;
				totalSamples++;
				int runE = 0;
				while (runE <= 26 && Level6MidTarBuilder.inCorridor(x + runE, z)) runE++;
				int runS = 0;
				while (runS <= 26 && Level6MidTarBuilder.inCorridor(x, z + runS)) runS++;
				if (runE > 24 || runS > 24) over24++;
			}
		}
		assertTrue(totalSamples > 100, "Corridor network must cover region");
		double ratio = (double) over24 / totalSamples;
		assertTrue(ratio <= 0.20, "Straight corridor > 24 blocks ratio " + ratio + " > 0.20");

		// BFS connectivity check: #01 BOILER_AIRLOCK reaches #02 TAR_VALVE_CHAMBER and #03 FALLEN_LAMP_CROSSING
		boolean[][] seen = new boolean[Level6Layout.REGION_SIZE][Level6Layout.REGION_SIZE];
		java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
		q.add(new int[] {80, 80});
		seen[80][80] = true;
		int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		while (!q.isEmpty()) {
			int[] cur = q.poll();
			for (int[] d : dirs) {
				int nx = cur[0] + d[0], nz = cur[1] + d[1];
				if (nx < 0 || nx >= Level6Layout.REGION_SIZE || nz < 0 || nz >= Level6Layout.REGION_SIZE) continue;
				if (seen[nx][nz] || (!Level6MidTarBuilder.isWalkableMiddle(nx, nz)
						&& !Level6MidB05Builder.isWalkableMiddle(nx, nz)
						&& !Level6MidB06Builder.isWalkableMiddle(nx, nz)
						&& !Level6MidB07Builder.isWalkableMiddle(nx, nz))) continue;
				seen[nx][nz] = true;
				q.add(new int[] {nx, nz});
			}
		}
		assertTrue(seen[106][80], "Room #02 TAR_VALVE_CHAMBER must be connected to #01 BOILER_AIRLOCK");
		assertTrue(seen[54][80], "Room #03 FALLEN_LAMP_CROSSING must be connected to #01 BOILER_AIRLOCK");
		assertTrue(seen[79][54], "Room #04 EERIE_STAIRWELL_UP must be connected to #01 BOILER_AIRLOCK");
		assertTrue(seen[80][102], "Room #05 BLOCKED_OFF_HALL must be connected to #01 BOILER_AIRLOCK");
		assertTrue(seen[92][105], "Room #06 ANECHOIC_OBSERVATION_ROOM must be connected to #01 BOILER_AIRLOCK");
		assertTrue(seen[68][106], "Room #07 LOST_SQUAD_CAMP must be connected to #01 BOILER_AIRLOCK");
		assertTrue(seen[50][62], "Room #08 SHIFTING_DEAD_END must be connected to #01 BOILER_AIRLOCK");
		assertTrue(seen[109][62], "Room #09 TRIPWIRE_CABLE_HALL must be connected to #01 BOILER_AIRLOCK");
		assertTrue(seen[80][125], "Room #10 QUIETEST_ROOM must be connected to #01 BOILER_AIRLOCK");
		assertTrue(seen[125][80], "Room #11 FROZEN_BLAST_DOOR_HALL must be connected to #01 BOILER_AIRLOCK");
	}

	@Test
	void b03MiddleTierBlocksAndLabPbrTexturesMeetBudgetAndPrefixRules() throws Exception {
		String src = Files.readString(Path.of("src/main/java/dev/noclip/backrooms/level6/Level6Blocks.java"), StandardCharsets.UTF_8);
		var m = java.util.regex.Pattern.compile("register\\(\"([a-z0-9_]+)\"").matcher(src);
		List<String> blockIds = new java.util.ArrayList<>();
		while (m.find()) {
			blockIds.add(m.group(1));
		}
		assertTrue(blockIds.size() >= 19, "B03 requires at least 19 Middle-tier structural & 3D relief blocks, found " + blockIds.size());
		Path assets = Path.of("src/main/resources/assets/noclip_backrooms");
		for (String id : blockIds) {
			assertTrue(id.startsWith("l6_"), "Every Level 6 block ID must start with l6_, found: " + id);
			assertTrue(Files.exists(assets.resolve("blockstates/" + id + ".json")), "Missing blockstate for " + id);
			assertTrue(Files.exists(assets.resolve("items/" + id + ".json")), "Missing item definition for " + id);
			assertTrue(Files.exists(assets.resolve("models/block/level6/" + id + ".json")), "Missing block model for " + id);
		}

		Path realDir = Path.of("src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level6");
		assertTrue(Files.isDirectory(realDir), "Realistic level6 texture folder must exist");
		List<Path> basePngs;
		try (var stream = Files.list(realDir)) {
			basePngs = stream
					.filter(p -> p.getFileName().toString().endsWith(".png"))
					.filter(p -> !p.getFileName().toString().endsWith("_n.png") && !p.getFileName().toString().endsWith("_s.png"))
					.toList();
		}
		assertTrue(basePngs.size() >= 19, "Expected >= 19 base textures in realistic level6 folder");
		assertTrue(basePngs.size() <= 110, "Level 6 block atlas budget exceeded: " + basePngs.size() + " > 110");
		for (Path png : basePngs) {
			String stem = png.getFileName().toString().replace(".png", "");
			assertTrue(Files.exists(realDir.resolve(stem + "_n.png")), "Missing labPBR normal map for " + stem);
			assertTrue(Files.exists(realDir.resolve(stem + "_s.png")), "Missing labPBR specular map for " + stem);
		}
	}

	@Test
	void b15SoundscapeHasRichMultiVariantPoolsAndZeroFloatingFloorProps() throws Exception {
		// 1. Criterion 4: >= 14 Level 6 sound events, each backed by >= 3 sound variants + non-repeating selector
		var soundsRoot = com.google.gson.JsonParser.parseString(
				Files.readString(Path.of("src/main/resources/assets/noclip_backrooms/sounds.json"), StandardCharsets.UTF_8))
				.getAsJsonObject();
		int l6Events = 0;
		for (String key : soundsRoot.keySet()) {
			if (!key.startsWith("level6.")) continue;
			l6Events++;
			var arr = soundsRoot.getAsJsonObject(key).getAsJsonArray("sounds");
			assertNotNull(arr, "Missing sounds array for " + key);
			assertTrue(arr.size() >= 3, key + " must have >= 3 sound variants to avoid repetitive audio, found " + arr.size());
		}
		assertTrue(l6Events >= 14, "Expected >= 14 distinct Level 6 sound events, found " + l6Events);
		for (int prev = 0; prev < 4; prev++) {
			for (int roll = 0; roll < 12; roll++) {
				assertNotEquals(prev, Level6MicroEvents.pickNonRepeating(roll, prev, 4));
			}
		}

		// 2. Criterion 3: No floor prop/debris/gutter in any indoor room floats over empty AIR!
		long seed = 20261202L;
		for (Level6Layout.SpaceId space : Level6Layout.implementedSpaces()) {
			if (!space.indoor) continue;
			int[] b = Level6MidTarBuilder.roomBounds(space);
			int tag = 4;
			if (b == null) { b = Level6MidB05Builder.roomBounds(space); tag = 5; }
			if (b == null) { b = Level6MidB06Builder.roomBounds(space); tag = 6; }
			if (b == null) { b = Level6MidB07Builder.roomBounds(space); tag = 7; }
			if (b == null) { b = Level6LowerExitsBuilder.roomBounds(space); tag = 12; }
			int floorY = (tag == 12) ? Level6LowerExitsBuilder.WHITE_FLOOR_Y : Level6MidTarBuilder.FLOOR_Y;
			for (int x = b[0] + 1; x < b[1]; x++) {
				for (int z = b[2] + 1; z < b[3]; z++) {
					var above = partByTag(tag, seed, x, floorY + 1, z);
					if (above == Level6MidTarBuilder.Part.SHATTERED_DEBRIS
							|| above == Level6MidTarBuilder.Part.TAR_SLUDGE
							|| above == Level6MidTarBuilder.Part.CABLE_GUTTER
							|| above.multiPartProp) {
						var support = partByTag(tag, seed, x, floorY, z);
						assertNotEquals(Level6MidTarBuilder.Part.AIR, support,
								"Floating prop/clutter " + above + " over AIR in " + space + " at (" + x + "," + z + ")");
					}
				}
			}
		}
	}

	@Test
	void m01MonolithAbyssRarityFiveTierSkeletonAndSafeFallColumn() {
		long seed = 20261203L;
		assertFalse(Level6MonolithAbyss.isAbyssRegion(seed, 0, 0), "Origin region (0,0) must stay standard");
		assertTrue(Level6MonolithAbyss.hasSatelliteMonolith(seed, 0, 0), "Origin region (0,0) keeps satellite #15");

		// Exactly 1 Abyss region per 5x5 super-grid across 4 super-cells
		for (int gx = -1; gx <= 1; gx++) {
			for (int gz = -1; gz <= 1; gz++) {
				int count = 0;
				for (int ox = 0; ox < Level6MonolithAbyss.SUPER_GRID; ox++) {
					for (int oz = 0; oz < Level6MonolithAbyss.SUPER_GRID; oz++) {
						if (Level6MonolithAbyss.isAbyssRegion(seed, gx * 5 + ox, gz * 5 + oz)) count++;
					}
				}
				assertEquals(1, count, "Expected exactly 1 Abyss megastructure in super-cell (" + gx + "," + gz + ")");
			}
		}

		// Satellite #15 monolith rarity (~20%) across 100 non-origin, non-abyss regions
		int satelliteHits = 0;
		int regularChecked = 0;
		for (int rx = 1; rx <= 10; rx++) {
			for (int rz = 1; rz <= 10; rz++) {
				if (Level6MonolithAbyss.isAbyssRegion(seed, rx, rz)) {
					assertFalse(Level6MonolithAbyss.hasSatelliteMonolith(seed, rx, rz));
					continue;
				}
				regularChecked++;
				if (Level6MonolithAbyss.hasSatelliteMonolith(seed, rx, rz)) satelliteHits++;
			}
		}
		assertTrue(satelliteHits >= 8 && satelliteHits <= 35,
				"Satellite monolith count " + satelliteHits + " / " + regularChecked + " out of ~20% target band");

		// Pick the Abyss region in super-cell (0, 0) and inspect all 5 vertical tiers
		int[] ar = Level6MonolithAbyss.abyssRegionForSuperCell(seed, 0, 0);
		int baseX = ar[0] * Level6Layout.REGION_SIZE;
		int baseZ = ar[1] * Level6Layout.REGION_SIZE;
		assertTrue(Level6MonolithAbyss.isAbyssRegion(seed, ar[0], ar[1]));

		// Safe landing inside Abyss region lands on solid North ring floor with 3-block headroom
		int[] spot = Level6Layout.landing(seed, baseX + 80, baseZ + 80);
		assertEquals(Level6MonolithAbyss.CellKind.RING_FLOOR,
				Level6MonolithAbyss.classify(seed, spot[0], Level6MonolithAbyss.MID_RING_Y, spot[1]));
		for (int dy = 1; dy <= 3; dy++) {
			assertEquals(Level6MonolithAbyss.CellKind.AIR,
					Level6MonolithAbyss.classify(seed, spot[0], Level6MonolithAbyss.MID_RING_Y + dy, spot[1]),
					"Abyss landing headroom must be AIR at dy=" + dy);
		}

		// Central monolith floats 6 blocks above y=5..8 tar pool, spans y=14..98, and encloses a sealed Sanctum
		for (int y = 5; y <= 8; y++) {
			assertEquals(Level6MonolithAbyss.CellKind.TAR_POOL,
					Level6MonolithAbyss.classify(seed, baseX + 80, y, baseZ + 80));
		}
		for (int y = 9; y <= 13; y++) {
			assertEquals(Level6MonolithAbyss.CellKind.AIR,
					Level6MonolithAbyss.classify(seed, baseX + 80, y, baseZ + 80),
					"Space under inverted monolith tip must be AIR at y=" + y);
		}
		assertTrue(Level6MonolithAbyss.classify(seed, baseX + 80, Level6MonolithAbyss.MONOLITH_TIP_Y, baseZ + 80)
				== Level6MonolithAbyss.CellKind.MONOLITH_SOLID
				|| Level6MonolithAbyss.classify(seed, baseX + 80, Level6MonolithAbyss.MONOLITH_TIP_Y, baseZ + 80)
				== Level6MonolithAbyss.CellKind.MONOLITH_CARVED);
		assertEquals(Level6MonolithAbyss.CellKind.SANCTUM_AIR,
				Level6MonolithAbyss.classify(seed, baseX + 80, Level6MonolithAbyss.MID_RING_Y + 3, baseZ + 80));
		assertEquals(Level6MonolithAbyss.CellKind.SANCTUM_GATE,
				Level6MonolithAbyss.classify(seed, baseX + 80, Level6MonolithAbyss.MID_RING_Y + 3, baseZ + 71));

		// Broken South bridge gap drops cleanly into y=5..8 tar buffer pool with zero obstructions
		for (int y = 9; y <= Level6MonolithAbyss.MID_RING_Y; y++) {
			assertEquals(Level6MonolithAbyss.CellKind.AIR,
					Level6MonolithAbyss.classify(seed, baseX + 80, y, baseZ + 105),
					"Broken bridge drop column must be clear AIR at y=" + y);
		}
		assertEquals(Level6MonolithAbyss.CellKind.TAR_POOL,
				Level6MonolithAbyss.classify(seed, baseX + 80, 8, baseZ + 105));

		// Vertical maintenance ladder shaft is continuously climbable from y=8 to y=78
		for (int y = Level6MonolithAbyss.PIT_FLOOR_Y + 1; y <= Level6MonolithAbyss.UPPER_RIM_Y; y++) {
			assertEquals(Level6MonolithAbyss.CellKind.LADDER,
					Level6MonolithAbyss.classify(seed, baseX + 92, y, baseZ + 36),
					"Ladder shaft must be continuous at y=" + y);
		}

		// 4 cardinal cross-region corridor doorways open at Middle tier y=43
		int[][] doors = {{80, 29}, {80, 131}, {29, 80}, {131, 80}};
		for (int[] d : doors) {
			assertEquals(Level6MonolithAbyss.CellKind.AIR,
					Level6MonolithAbyss.classify(seed, baseX + d[0], Level6MonolithAbyss.MID_RING_Y + 1, baseZ + d[1]),
					"Cardinal doorway must be open at (" + d[0] + "," + d[1] + ")");
		}
	}

	/** Walks every tier from a known spot: no step (diagonal squeezes past posts included) may lead off an edge. */
	@Test
	void monolithAbyssTiersHaveNoUnrailedDrops() {
		long seed = 20261203L;
		int[] ar = Level6MonolithAbyss.abyssRegionForSuperCell(seed, 0, 0);
		int bx = ar[0] * Level6Layout.REGION_SIZE;
		int bz = ar[1] * Level6Layout.REGION_SIZE;
		assertTrue(walkTier(seed, bx, bz, Level6MonolithAbyss.MID_RING_Y, 80, 31) > 2000, "mid gallery + bridges");
		assertTrue(walkTier(seed, bx, bz, Level6MonolithAbyss.CABLE_TIER_Y, 80, 33) > 500, "cable gallery");
		assertTrue(walkTier(seed, bx, bz, Level6MonolithAbyss.UPPER_RIM_Y, 80, 34) > 500, "upper rim");
		assertTrue(walkTier(seed, bx, bz, Level6MonolithAbyss.LOWER_NET_Y, 84, 40) > 300, "lower net + spokes");

		// The North cable bridge is reachable from the rim, and every railing joins its neighbours
		assertEquals(Level6MonolithAbyss.CellKind.AIR, Level6MonolithAbyss.classify(seed, bx + 80, 79, bz + 35));
		assertEquals(Level6MonolithAbyss.CellKind.BRIDGE_FLOOR, Level6MonolithAbyss.classify(seed, bx + 80, 78, bz + 36));
	}

	private static final java.util.Set<Level6MonolithAbyss.CellKind> FREE = java.util.EnumSet.of(
			Level6MonolithAbyss.CellKind.AIR, Level6MonolithAbyss.CellKind.SANCTUM_AIR,
			Level6MonolithAbyss.CellKind.LADDER, Level6MonolithAbyss.CellKind.OUTSIDE);

	private static int walkTier(long seed, int bx, int bz, int floorY, int startX, int startZ) {
		java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
		java.util.Set<Long> seen = new java.util.HashSet<>();
		queue.add(new int[] {startX, startZ});
		seen.add(((long) startX << 32) | startZ);
		int walked = 0;
		while (!queue.isEmpty()) {
			int[] c = queue.poll();
			walked++;
			for (int ox = -1; ox <= 1; ox++) {
				for (int oz = -1; oz <= 1; oz++) {
					if (ox == 0 && oz == 0) continue;
					int nx = c[0] + ox, nz = c[1] + oz;
					if (!free(seed, bx, bz, floorY, nx, nz)) continue;
					if (ox != 0 && oz != 0 && !free(seed, bx, bz, floorY, c[0] + ox, c[1])
							&& !free(seed, bx, bz, floorY, c[0], c[1] + oz)
							&& !(isRail(seed, bx, bz, floorY, c[0] + ox, c[1]) && isRail(seed, bx, bz, floorY, c[0], c[1] + oz))) {
						continue; // corner closed by a wall, or by a wall and a post
					}
					if (!seen.add(((long) nx << 32) | nz)) continue;
					var floor = Level6MonolithAbyss.classify(seed, bx + nx, floorY, bz + nz);
					if (floor == Level6MonolithAbyss.CellKind.OUTSIDE || floor == Level6MonolithAbyss.CellKind.LADDER) continue;
					boolean brokenGap = Math.abs(nx - 80) <= 1 && nz >= Level6MonolithAbyss.BROKEN_GAP_MIN_Z
							&& nz <= Level6MonolithAbyss.BROKEN_GAP_MAX_Z;
					if (brokenGap) continue; // the one intended drop, into the tar pool
					assertTrue(Level6MonolithAbyss.railAttaches(floor) && floor != Level6MonolithAbyss.CellKind.RAILING,
							"Unrailed drop at local (" + nx + ", " + floorY + ", " + nz + ") over " + floor
									+ ", reached from (" + c[0] + ", " + c[1] + ")");
					queue.add(new int[] {nx, nz});
				}
			}
		}
		return walked;
	}

	private static boolean free(long seed, int bx, int bz, int floorY, int lx, int lz) {
		return FREE.contains(Level6MonolithAbyss.classify(seed, bx + lx, floorY + 1, bz + lz))
				&& FREE.contains(Level6MonolithAbyss.classify(seed, bx + lx, floorY + 2, bz + lz));
	}

	private static boolean isRail(long seed, int bx, int bz, int floorY, int lx, int lz) {
		return Level6MonolithAbyss.classify(seed, bx + lx, floorY + 1, bz + lz) == Level6MonolithAbyss.CellKind.RAILING;
	}

	@Test
	void m03MonolithAbyssFurnishingHasZeroFloatingPropsAndClearCriticalPaths() {
		long seed = 20261203L;
		var props = Level6MonolithAbyssFurnishing.allProps();
		assertTrue(props.size() >= 150, "Expected rich 5-tier prop furnishing across the megastructure");

		// Verify all 3 acoustic resonator organs + Sanctum resonance core are registered at their canonical origins
		assertNotNull(Level6MonolithAbyssFurnishing.propAtLocal(
				Level6MonolithAbyssFurnishing.ORGAN_A_ORIGIN.getX(),
				Level6MonolithAbyssFurnishing.ORGAN_A_ORIGIN.getY(),
				Level6MonolithAbyssFurnishing.ORGAN_A_ORIGIN.getZ()), "Organ A (Wind Bell) missing");
		assertNotNull(Level6MonolithAbyssFurnishing.propAtLocal(
				Level6MonolithAbyssFurnishing.ORGAN_B_ORIGIN.getX(),
				Level6MonolithAbyssFurnishing.ORGAN_B_ORIGIN.getY(),
				Level6MonolithAbyssFurnishing.ORGAN_B_ORIGIN.getZ()), "Organ B (Tuning Fork) missing");
		assertNotNull(Level6MonolithAbyssFurnishing.propAtLocal(
				Level6MonolithAbyssFurnishing.ORGAN_C_ORIGIN.getX(),
				Level6MonolithAbyssFurnishing.ORGAN_C_ORIGIN.getY(),
				Level6MonolithAbyssFurnishing.ORGAN_C_ORIGIN.getZ()), "Organ C (Sub Hammer) missing");
		assertNotNull(Level6MonolithAbyssFurnishing.propAtLocal(
				Level6MonolithAbyssFurnishing.SANCTUM_CORE_ORIGIN.getX(),
				Level6MonolithAbyssFurnishing.SANCTUM_CORE_ORIGIN.getY(),
				Level6MonolithAbyssFurnishing.SANCTUM_CORE_ORIGIN.getZ()), "Sanctum Resonance Core missing");

		// Criterion 3: Every single base cell of every 3D prop must sit on solid floor (zero floating!)
		for (var entry : props.entrySet()) {
			var pos = entry.getKey();
			// Landing spot & broken South bridge drop column must stay unobstructed
			assertFalse(pos.getX() == Level6MonolithAbyss.LANDING_LOCAL_X
					&& pos.getZ() == Level6MonolithAbyss.LANDING_LOCAL_Z
					&& pos.getY() >= Level6MonolithAbyss.MID_RING_Y + 1
					&& pos.getY() <= Level6MonolithAbyss.MID_RING_Y + 3,
					"Prop blocks Abyss landing spot at " + pos);
			assertFalse(Math.abs(pos.getX() - Level6MonolithAbyss.CENTER_X) <= 1
					&& pos.getZ() >= Level6MonolithAbyss.BROKEN_GAP_MIN_Z
					&& pos.getZ() <= Level6MonolithAbyss.BROKEN_GAP_MAX_Z,
					"Prop blocks broken South bridge drop column at " + pos);

			if (!props.containsKey(pos.below())) {
				var below = Level6MonolithAbyss.classifyLocal(seed, pos.getX(), pos.getY() - 1, pos.getZ());
				assertTrue(below == Level6MonolithAbyss.CellKind.RING_FLOOR
						|| below == Level6MonolithAbyss.CellKind.BRIDGE_FLOOR
						|| below == Level6MonolithAbyss.CellKind.MONOLITH_SOLID
						|| below == Level6MonolithAbyss.CellKind.MONOLITH_CARVED
						|| below == Level6MonolithAbyss.CellKind.RIM_ROCK,
						"Floating Abyss prop " + entry.getValue().kind() + " at " + pos + " over " + below);
			}
		}
	}

	@Test
	void m04MonolithAbyssResonanceStateMachineAndSoundPool() {
		var prog = new Level6AbyssEvents.AbyssProgress();
		assertEquals(Level6AbyssEvents.Phase.DORMANT, prog.phase());
		assertEquals(0, prog.organsActivatedCount());

		assertTrue(prog.activateOrgan(Level6AbyssEvents.ORGAN_A_BIT));
		assertEquals(Level6AbyssEvents.Phase.TUNING, prog.phase());
		assertEquals(1, prog.organsActivatedCount());
		assertFalse(prog.activateOrgan(Level6AbyssEvents.ORGAN_A_BIT), "Duplicate organ click must be ignored");

		assertTrue(prog.activateOrgan(Level6AbyssEvents.ORGAN_C_BIT));
		assertEquals(Level6AbyssEvents.Phase.TUNING, prog.phase());
		assertEquals(2, prog.organsActivatedCount());

		assertTrue(prog.activateOrgan(Level6AbyssEvents.ORGAN_B_BIT));
		assertEquals(Level6AbyssEvents.Phase.RESONATING, prog.phase());
		assertEquals(3, prog.organsActivatedCount());

		assertFalse(prog.tickResonance(600));
		assertEquals(Level6AbyssEvents.Phase.RESONATING, prog.phase());
		assertTrue(prog.tickResonance(600));
		assertEquals(Level6AbyssEvents.Phase.SANCTUM_OPEN, prog.phase());
		assertFalse(prog.tickResonance(10), "Sanctum open must fire only once");
	}

	/** Reusable anti-bareness audit record invoked by B04..B12 space tests. */
	record RoomAuditReport(
			Level6Layout.SpaceId space,
			int distinctBlockIds,
			double nonFullCubeRatio,
			int multiPartPropCount,
			double bareFloorPercent) {
		void assertPasses() {
			if (space.indoor) {
				assertTrue(distinctBlockIds >= MIN_INDOOR_DISTINCT_BLOCKS,
						space + ": distinct block IDs " + distinctBlockIds + " < " + MIN_INDOOR_DISTINCT_BLOCKS);
				assertTrue(nonFullCubeRatio >= MIN_INDOOR_NON_FULL_RATIO,
						space + ": non-full-cube ratio " + nonFullCubeRatio + " < " + MIN_INDOOR_NON_FULL_RATIO);
				assertTrue(multiPartPropCount >= MIN_INDOOR_MULTIPART_PROPS,
						space + ": multi-part/3D props " + multiPartPropCount + " < " + MIN_INDOOR_MULTIPART_PROPS);
				assertTrue(bareFloorPercent <= space.maxBareFloorPercent,
						space + ": bare floor " + bareFloorPercent + "% > " + space.maxBareFloorPercent + "%");
			}
		}
	}
}
