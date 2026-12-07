package dev.noclip.backrooms.level7;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Level 7 anti-bareness guard (docs/5-樓層/014-Level7-深海恐懼症.md section 三). Started in B03; every later batch that
 * finishes a space lists it in {@link Level7Layout#implementedSpaces()} and from then on this test holds it to:
 * rule 2 (rooms: at least {@value #MIN_DISTINCT_BLOCKS} distinct blocks, nothing floating), rule 3 (seabed and island
 * relief: 16x16 height stddev above {@value #MIN_RELIEF_STDDEV}) and rule 4 (at least {@value #MIN_PROP_GROUPS}
 * real-size prop groups), plus the l7_ prefix on every block and item id.
 */
class Level7RichnessGuardTest {
	static final int MIN_DISTINCT_BLOCKS = 6;
	static final double MIN_RELIEF_STDDEV = 1.3;
	static final int MIN_PROP_GROUPS = 3;
	private static final long[] SEEDS = {0L, 1L, -7L, 0x5EEDL, 20261206L, Long.MAX_VALUE};

	interface Sampler {
		BlockState at(int x, int y, int z);
	}

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void allPlannedSpacesAreListed() {
		// the doc lists 16; the Fortress of Submission was removed (user, 2026-12-07)
		assertEquals(15, Level7Layout.SpaceId.values().length, "structures doc's regular spaces, less the fortress");
	}

	@Test
	void implementedSpacesPassTheRoomRules() {
		for (Level7Layout.SpaceId space : Level7Layout.implementedSpaces()) {
			int[] b = Level7Layout.spaceBounds(space);
			assertNotNull(b, space + " is implemented but has no bounds to audit");
			assertTrue(Level7Layout.propGroups(space) >= MIN_PROP_GROUPS,
					space + " needs at least " + MIN_PROP_GROUPS + " real-size prop groups, has " + Level7Layout.propGroups(space));
			if (!space.indoor) continue;
			for (long seed : SEEDS) {
				auditRoom(space.name(), b, (x, y, z) -> Level7ChunkGenerator.blockAt(Level7LayoutTest.standIn(), seed, x, y, z));
			}
		}
	}

	/** The sunken colossus is not one of the 16 regular spaces, but its rooms and cabins get the same rules. */
	@Test
	void shipwreckRoomsAndCabinsPassTheRoomRules() {
		var m = Level7LayoutTest.standIn();
		for (long seed : SEEDS) {
			int[] r = Level7Shipwreck.nearest(seed);
			int x0 = r[0] * Level7Layout.REGION_SIZE, z0 = r[1] * Level7Layout.REGION_SIZE;
			Sampler world = (x, y, z) -> Level7ChunkGenerator.blockAt(m, seed, x0 + x, y, z0 + z);
			for (var room : Level7Shipwreck.ROOMS) {
				auditRoom(room.scene() + " (seed " + seed + ")", bounds(room), world);
				long groups = Level7Shipwreck.ROOM_PIECES.stream().filter(p -> room.contains(p.x(), p.y(), p.z())).count()
						+ Level7Shipwreck.ENGINE_PIPES.stream().filter(p -> room.contains(p.x(), p.y(), p.z())).count();
				assertTrue(groups >= MIN_PROP_GROUPS, room.scene() + " has only " + groups + " prop groups");
			}
			int furnished = 0;
			for (int i = 0; i < Level7Shipwreck.CABINS.size(); i++) {
				var kind = Level7Shipwreck.cabinKind(seed, r[0], r[1], i);
				if (kind == Level7Shipwreck.CabinKind.NONE) continue;
				furnished++;
				auditRoom("cabin " + i + " " + kind + " (seed " + seed + ")", bounds(Level7Shipwreck.CABINS.get(i)), world);
				assertTrue(Level7Shipwreck.furnishing(i, kind).size() >= MIN_PROP_GROUPS, kind + " needs " + MIN_PROP_GROUPS + " prop groups");
			}
			assertTrue(furnished >= Level7Shipwreck.CABINS.size() / 2, "most cabin slots hold a cabin, seed " + seed);
		}
	}

	private static int[] bounds(Level7Shipwreck.Room r) {
		return new int[] {r.minX(), r.maxX(), r.minY(), r.maxY(), r.minZ(), r.maxZ()};
	}

	@Test
	void roomAuditRejectsABareBoxAndAcceptsAFurnishedOne() {
		int[] box = {0, 6, 0, 4, 0, 6};
		Sampler bare = (x, y, z) -> shell(box, x, y, z) ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
		assertThrows(AssertionError.class, () -> auditRoom("bare box", box, bare));

		BlockState[] trims = {Blocks.STONE.defaultBlockState(), Blocks.OAK_PLANKS.defaultBlockState(),
				Blocks.STONE_BRICKS.defaultBlockState(), Blocks.SMOOTH_STONE.defaultBlockState(),
				Blocks.SEA_LANTERN.defaultBlockState(), Blocks.BOOKSHELF.defaultBlockState()};
		Sampler furnished = (x, y, z) -> {
			if (shell(box, x, y, z)) return trims[Math.floorMod(x + y + z, trims.length)];
			if (y == 1 && x == 3 && z == 3) return Blocks.CRAFTING_TABLE.defaultBlockState();
			return Blocks.AIR.defaultBlockState();
		};
		auditRoom("furnished box", box, furnished);

		Sampler floating = (x, y, z) -> {
			if (shell(box, x, y, z) && !(y == 0 && x == 3 && z == 3)) return trims[Math.floorMod(x + y + z, trims.length)];
			if (y == 1 && x == 3 && z == 3) return Blocks.CRAFTING_TABLE.defaultBlockState();
			return Blocks.AIR.defaultBlockState();
		};
		assertThrows(AssertionError.class, () -> auditRoom("floating prop", box, floating));
	}

	@Test
	void deepSeabedIsNeverFlat() {
		for (long seed : SEEDS) {
			for (int[] o : new int[][] {{400, 400}, {-900, 250}, {3000, -1700}, {16, 640}}) {
				assertRough("deep seabed at " + o[0] + "," + o[1], seed, o[0], o[1]);
			}
		}
	}

	@Test
	void islandsAreNeverFlatTopped() {
		for (long seed : SEEDS) {
			for (int rx = -5; rx <= 5; rx++) {
				for (int rz = -5; rz <= 5; rz++) {
					var is = Level7Layout.island(seed, rx, rz);
					// the slab and the house are built, not rock: Level7LayoutTest checks what stands on them
					if (is == null || is.kind() == Level7Layout.IslandKind.CEILING || is.kind() == Level7Layout.IslandKind.SUNKEN_HOUSE) continue;
					int x0 = rx * Level7Layout.REGION_SIZE + is.cx() - 8, z0 = rz * Level7Layout.REGION_SIZE + is.cz() - 8;
					double sum = 0, sq = 0;
					for (int dx = 0; dx < 16; dx++) {
						for (int dz = 0; dz < 16; dz++) {
							int y = Math.max(Level7Layout.islandTop(seed, x0 + dx, z0 + dz), Level7Layout.SEA_TOP);
							sum += y;
							sq += (double) y * y;
						}
					}
					double mean = sum / 256;
					double sd = Math.sqrt(Math.max(0, sq / 256 - mean * mean));
					assertTrue(sd > MIN_RELIEF_STDDEV, "island at region " + rx + "," + rz + " too flat: " + sd);
				}
			}
		}
	}

	@Test
	void everyLevel7IdHasThePrefix() throws Exception {
		Pattern register = Pattern.compile("register\\w*\\(\\s*\"([a-z0-9_./]+)\"");
		Path dir = Path.of("src/main/java/dev/noclip/backrooms/level7");
		try (Stream<Path> files = Files.walk(dir)) {
			for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
				var m = register.matcher(Files.readString(file, StandardCharsets.UTF_8));
				while (m.find()) {
					assertTrue(m.group(1).startsWith("l7_"), file.getFileName() + " registers " + m.group(1) + " without l7_");
				}
			}
		}
	}

	/** Rule 2: the room is not a bare box, and nothing that stands on the floor stands on air. */
	static void auditRoom(String name, int[] b, Sampler world) {
		Set<Block> distinct = new HashSet<>();
		for (int x = b[0]; x <= b[1]; x++) {
			for (int y = b[2]; y <= b[3]; y++) {
				for (int z = b[4]; z <= b[5]; z++) {
					BlockState s = world.at(x, y, z);
					if (s.isAir() || s.is(Blocks.WATER)) continue;
					distinct.add(s.getBlock());
					boolean inside = x > b[0] && x < b[1] && z > b[4] && z < b[5] && y == b[2] + 1;
					if (inside) {
						BlockState below = world.at(x, y - 1, z);
						assertFalse(below.isAir(), name + ": " + s + " floats over air at " + x + "," + y + "," + z);
					}
				}
			}
		}
		assertTrue(distinct.size() >= MIN_DISTINCT_BLOCKS,
				name + " uses only " + distinct.size() + " distinct blocks, needs " + MIN_DISTINCT_BLOCKS);
	}

	/** Rule 3: a 16x16 patch of seabed starting at (x0, z0) is visibly uneven. */
	static void assertRough(String name, long seed, int x0, int z0) {
		double sum = 0, sq = 0;
		for (int dx = 0; dx < 16; dx++) {
			for (int dz = 0; dz < 16; dz++) {
				int y = Level7Layout.seabedY(seed, x0 + dx, z0 + dz);
				sum += y;
				sq += (double) y * y;
			}
		}
		double mean = sum / 256;
		double stddev = Math.sqrt(Math.max(0, sq / 256 - mean * mean));
		assertTrue(stddev > MIN_RELIEF_STDDEV, name + " too flat: stddev " + stddev);
	}

	private static boolean shell(int[] b, int x, int y, int z) {
		return x == b[0] || x == b[1] || y == b[2] || y == b[3] || z == b[4] || z == b[5];
	}
}
