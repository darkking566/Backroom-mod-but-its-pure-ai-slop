package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Level 8 anti-bareness guard (docs/5-樓層/015-Level8-洞穴系統.md section 三). Started in B03; every later batch that
 * finishes a landmark lists it in {@link Level8Layout#implementedLandmarks()} and from then on this test holds it to:
 * <ul>
 *   <li>rule 2, caves: every 16x16 patch that is mostly open has floor and ceiling height stddev above
 *       {@value #MIN_RELIEF_STDDEV}, and at least {@value #MIN_GROUND_FEATURES} kinds of ground feature;</li>
 *   <li>rule 4, rooms (settlements, ruins): at least {@value #MIN_DISTINCT_BLOCKS} distinct blocks, nothing floating,
 *       at least {@value #MIN_PROP_GROUPS} real-size prop groups, and things at low, middle and high level;</li>
 *   <li>rule 1 of section 九: every block and item id registered in level8 starts with l8_.</li>
 * </ul>
 */
class Level8RichnessGuardTest {
	static final double MIN_RELIEF_STDDEV = 1.5;
	static final int MIN_GROUND_FEATURES = 2;
	static final int MIN_DISTINCT_BLOCKS = 6;
	static final int MIN_PROP_GROUPS = 3;
	private static final int PATCH = 16;
	private static final long[] SEEDS = {0L, 1L, -7L, 0x5EEDL, 20261209L, Long.MAX_VALUE};

	interface Sampler {
		BlockState at(int x, int y, int z);
	}

	/** The plan's ground features (rule 2): stone spikes, rubble, puddles, cracks. */
	enum Feature { SPIKE, RUBBLE, PUDDLE, CRACK }

	/** Which feature a block on or just above a cave floor is. Batches that add l8_ ground blocks list them here. */
	static @Nullable Feature feature(BlockState state) {
		if (state.is(Blocks.POINTED_DRIPSTONE) || state.is(Blocks.DRIPSTONE_BLOCK) || state.is(Blocks.END_ROD)) return Feature.SPIKE;
		if (state.is(Blocks.GRAVEL)) return Feature.RUBBLE;
		if (state.is(Blocks.WATER)) return Feature.PUDDLE;
		return null;
	}

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void allThirtyTwoLandmarksAreListedInTheDocsNumbering() {
		assertEquals(32, Level8Layout.Landmark.values().length, "structures doc lists exactly 32 landmarks");
		assertEquals(8, Level8Layout.Landmark.ENTRANCE_POOL.number());
		assertEquals(13, Level8Layout.Landmark.EMPTY_NEST.number());
		assertEquals(28, Level8Layout.Landmark.HAMMOTZ_CAMP_4.number());
		assertEquals(32, Level8Layout.Landmark.FLESH_BOUNDARY.number());
	}

	@Test
	void implementedLandmarksPassTheirRules() {
		for (Level8Layout.Landmark landmark : Level8Layout.implementedLandmarks()) {
			int[] box = Level8Layout.auditBox(landmark);
			assertNotNull(box, landmark + " is implemented but has no box to audit");
			for (long seed : SEEDS) {
				Sampler world = (x, y, z) -> Level8ChunkGenerator.blockAt(seed, x, y, z);
				if (landmark.audit == Level8Layout.Audit.CAVE) {
					auditCave(landmark + " seed " + seed, box, world);
				} else {
					auditRoom(landmark + " seed " + seed, box, Level8Layout.propGroups(landmark), world);
				}
			}
		}
	}

	@Test
	void scatteredOldCampsPassTheRoomRule() {
		long seed = 0x5EEDL;
		for (Level8Scattered.Kind target : new Level8Scattered.Kind[] {
				Level8Scattered.Kind.OLD_CAMP_BRIDGE,
				Level8Scattered.Kind.OLD_CAMP_SURVEYOR,
				Level8Scattered.Kind.OLD_CAMP_CACHE}) {
			Level8Caves.Cell found = null;
			for (int[] c : Level8CavesTest.reachable(seed, 2500)) {
				Level8Caves.Cell cell = Level8Caves.cell(seed, c[0], c[1], c[2], 0);
				if (Level8Scattered.kind(seed, cell) == target) {
					found = cell;
					break;
				}
			}
			assertNotNull(found, "no scattered cave found for " + target);
			final Level8Caves.Cell campCell = found;
			auditRoom("scattered " + target, Level8Scattered.roomBox(campCell), 3,
					(x, y, z) -> Level8ChunkGenerator.caveBlock(seed, campCell, x, y, z));
		}
	}

	@Test
	void caveAuditRejectsFlatOrBareCavesAndAcceptsARichOne() {
		int[] box = {0, 15, 0, 20, 0, 15};
		BlockState stone = Blocks.STONE.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();
		Sampler flat = (x, y, z) -> y <= 4 || y >= 12 ? stone : air;
		assertThrows(AssertionError.class, () -> auditCave("flat cave", box, flat));

		Sampler bumpyBare = (x, y, z) -> y <= 3 + (x * 7 + z * 3) % 7 || y >= 12 + (x + z * 5) % 7 ? stone : air;
		assertThrows(AssertionError.class, () -> auditCave("bumpy but bare", box, bumpyBare));

		Sampler rich = (x, y, z) -> {
			int floor = 3 + (x * 7 + z * 3) % 7;
			if (y >= 12 + (x + z * 5) % 7) return stone;
			if (y < floor) return stone;
			if (y == floor) return (x + z) % 4 == 0 ? Blocks.GRAVEL.defaultBlockState() : stone;
			if (y == floor + 1 && x % 5 == 0 && z % 3 == 0) return Blocks.WATER.defaultBlockState();
			return air;
		};
		auditCave("rich cave", box, rich);
	}

	@Test
	void roomAuditRejectsBareFloatingOrLowOnlyRoomsAndAcceptsAFurnishedOne() {
		int[] box = {0, 8, 0, 6, 0, 8};
		BlockState[] trims = {Blocks.STONE.defaultBlockState(), Blocks.OAK_PLANKS.defaultBlockState(),
				Blocks.STONE_BRICKS.defaultBlockState(), Blocks.SMOOTH_STONE.defaultBlockState(),
				Blocks.LANTERN.defaultBlockState(), Blocks.BOOKSHELF.defaultBlockState()};
		Sampler bare = (x, y, z) -> shell(box, x, y, z) ? trims[0] : Blocks.AIR.defaultBlockState();
		assertThrows(AssertionError.class, () -> auditRoom("bare room", box, 3, bare));

		Sampler furnished = (x, y, z) -> {
			if (shell(box, x, y, z)) return trims[Math.floorMod(x + y + z, trims.length)];
			if (x == 2 && z == 2 && y == 1) return Blocks.CRAFTING_TABLE.defaultBlockState();
			if (x == 1 && z == 5 && y >= 1 && y <= 3) return Blocks.BOOKSHELF.defaultBlockState();
			if (x == 4 && z == 4 && y == 5) return Blocks.COBWEB.defaultBlockState();
			return Blocks.AIR.defaultBlockState();
		};
		auditRoom("furnished room", box, 3, furnished);
		assertThrows(AssertionError.class, () -> auditRoom("furnished, too few props", box, 2, furnished));

		Sampler lowOnly = (x, y, z) -> {
			if (shell(box, x, y, z)) return trims[Math.floorMod(x + y + z, trims.length)];
			if (x == 2 && z == 2 && y == 1) return Blocks.CRAFTING_TABLE.defaultBlockState();
			return Blocks.AIR.defaultBlockState();
		};
		assertThrows(AssertionError.class, () -> auditRoom("only low furniture", box, 3, lowOnly));

		Sampler floating = (x, y, z) -> {
			if (x == 2 && z == 2 && y == 0) return Blocks.AIR.defaultBlockState();
			return furnished.at(x, y, z);
		};
		assertThrows(AssertionError.class, () -> auditRoom("floating table", box, 3, floating));
	}

	@Test
	void everyLevel8IdHasThePrefix() throws Exception {
		Pattern register = Pattern.compile("register\\w*\\(\\s*\"([a-z0-9_./]+)\"");
		Path dir = Path.of("src/main/java/dev/noclip/backrooms/level8");
		try (Stream<Path> files = Files.walk(dir)) {
			for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
				var m = register.matcher(Files.readString(file, StandardCharsets.UTF_8));
				while (m.find()) {
					assertTrue(m.group(1).startsWith("l8_"), file.getFileName() + " registers " + m.group(1) + " without l8_");
				}
			}
		}
	}

	/** Air, water and anything you can walk through (cobweb, the invisible light) count as open cave. */
	private static boolean open(BlockState state) {
		return !state.blocksMotion();
	}

	/** Rule 2: every mostly-open 16x16 patch of the box has a rough floor and ceiling and enough ground features. */
	static void auditCave(String name, int[] b, Sampler world) {
		int audited = 0;
		for (int x0 = b[0]; x0 + PATCH - 1 <= b[1]; x0 += PATCH / 2) {
			for (int z0 = b[4]; z0 + PATCH - 1 <= b[5]; z0 += PATCH / 2) {
				if (auditPatch(name + " patch " + x0 + "," + z0, b[2], b[3], x0, z0, world)) audited++;
			}
		}
		assertTrue(audited > 0, name + ": no 16x16 patch of open cave in " + java.util.Arrays.toString(b));
	}

	/** Returns false (and checks nothing) when under half the patch's columns have any open cave. */
	static boolean auditPatch(String name, int minY, int maxY, int x0, int z0, Sampler world) {
		double floorSum = 0, floorSq = 0, ceilSum = 0, ceilSq = 0;
		int columns = 0;
		Set<Feature> features = EnumSet.noneOf(Feature.class);
		for (int x = x0; x < x0 + PATCH; x++) {
			for (int z = z0; z < z0 + PATCH; z++) {
				int floor = Integer.MIN_VALUE;
				for (int y = minY + 1; y <= maxY; y++) {
					if (open(world.at(x, y, z)) && !open(world.at(x, y - 1, z))) {
						floor = y - 1;
						break;
					}
				}
				if (floor == Integer.MIN_VALUE) continue;
				int ceiling = floor + 1;
				while (ceiling <= maxY && open(world.at(x, ceiling, z))) ceiling++;
				if (ceiling > maxY) continue;
				columns++;
				floorSum += floor;
				floorSq += (double) floor * floor;
				ceilSum += ceiling;
				ceilSq += (double) ceiling * ceiling;
				for (int dy = 0; dy <= 1; dy++) {
					Feature f = feature(world.at(x, floor + dy, z));
					if (f != null) features.add(f);
				}
			}
		}
		if (columns < PATCH * PATCH / 2) return false;
		double floorStd = Math.sqrt(Math.max(0, floorSq / columns - Math.pow(floorSum / columns, 2)));
		double ceilStd = Math.sqrt(Math.max(0, ceilSq / columns - Math.pow(ceilSum / columns, 2)));
		assertTrue(floorStd > MIN_RELIEF_STDDEV, name + ": floor too flat, stddev " + floorStd);
		assertTrue(ceilStd > MIN_RELIEF_STDDEV, name + ": ceiling too flat, stddev " + ceilStd);
		assertTrue(features.size() >= MIN_GROUND_FEATURES, name + ": ground features " + features + ", needs " + MIN_GROUND_FEATURES);
		return true;
	}

	/** Rule 4: not a bare box, nothing standing on air, enough props, and furnished low, middle and high. */
	static void auditRoom(String name, int[] b, int propGroups, Sampler world) {
		assertTrue(propGroups >= MIN_PROP_GROUPS, name + " needs " + MIN_PROP_GROUPS + " real-size prop groups, has " + propGroups);
		Set<Block> distinct = new HashSet<>();
		boolean[] tiers = new boolean[3];
		int innerHeight = b[3] - b[2] - 1;
		for (int x = b[0]; x <= b[1]; x++) {
			for (int y = b[2]; y <= b[3]; y++) {
				for (int z = b[4]; z <= b[5]; z++) {
					BlockState s = world.at(x, y, z);
					if (s.isAir() || s.is(Blocks.WATER)) continue;
					distinct.add(s.getBlock());
					boolean inside = x > b[0] && x < b[1] && z > b[4] && z < b[5] && y > b[2] && y < b[3];
					if (!inside) continue;
					tiers[Math.min(2, (y - b[2] - 1) * 3 / innerHeight)] = true;
					if (y == b[2] + 1) assertFalse(world.at(x, y - 1, z).isAir(), name + ": " + s + " floats over air at " + x + "," + y + "," + z);
				}
			}
		}
		assertTrue(distinct.size() >= MIN_DISTINCT_BLOCKS, name + " uses only " + distinct.size() + " distinct blocks, needs " + MIN_DISTINCT_BLOCKS);
		assertTrue(tiers[0] && tiers[1] && tiers[2], name + " is not furnished at every height (low, middle, high): "
				+ tiers[0] + "," + tiers[1] + "," + tiers[2]);
	}

	private static boolean shell(int[] b, int x, int y, int z) {
		return x == b[0] || x == b[1] || y == b[2] || y == b[3] || z == b[4] || z == b[5];
	}
}
