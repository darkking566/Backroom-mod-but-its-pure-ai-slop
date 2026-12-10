package dev.noclip.backrooms.level9;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level9.Level9ChunkGenerator.Column;
import dev.noclip.backrooms.level9.Level9Layout.Street;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Level 9's anti-bareness rules (docs/5-樓層/016-Level9-黑暗郊區.md 三), checked on every {@code gradlew build}. Each
 * batch switches its rule on in {@link #RULES}; the guard's own self-tests show a bare street or house is caught.
 */
class Level9RichnessGuardTest {
	enum Rule { LAMPS, STREETS, HOUSES, INTERIORS }

	/** Rules a finished batch holds the generator to (B03 lamps; B05 streets; B07 houses and interiors). */
	static final Set<Rule> RULES = Set.of(Rule.LAMPS, Rule.STREETS);

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	/** Rule 4: what a stretch of main street shows (at least three kinds of these per segment). */
	enum StreetFeature { SLOPE, PUDDLE, LEAVES, DRAIN, MARKING }

	static boolean dressedStreet(Set<StreetFeature> seen) {
		return seen.size() >= 3;
	}

	@Test
	void guardCatchesABareStreet() {
		assertFalse(dressedStreet(Set.of()), "a flat bare street must fail");
		assertFalse(dressedStreet(Set.of(StreetFeature.SLOPE, StreetFeature.MARKING)), "two kinds are not enough");
		assertTrue(dressedStreet(Set.of(StreetFeature.SLOPE, StreetFeature.PUDDLE, StreetFeature.MARKING)));
	}

	@Test
	void lampsLineTheStreetsInTheirThreeStates() {
		if (!RULES.contains(Rule.LAMPS)) return;
		for (long seed : Level9LayoutTest.SEEDS) {
			Map<Level9Streets.LampMode, Integer> modes = new EnumMap<>(Level9Streets.LampMode.class);
			int segments = 0;
			for (int k = 0; k < 30; k++) {
				int[] seg = Level9Layout.nearestSegment(seed, (k * 7919) % 40_000 - 20_000, (k * 104_729) % 40_000 - 20_000);
				Street street = new Street(seg[0] == 1, seg[1], seg[2], 0, 1, 0, true);
				int lamps = 0;
				for (int side = -1; side <= 1; side += 2) {
					Street sided = new Street(street.vertical(), street.line(), street.seg(), 0, side, 0, true);
					for (int along = 0; along < Level9Layout.CELL; along++) {
						int[] w = sided.world(Level9Streets.LAMP_ROW, along);
						Column c = Level9ChunkGenerator.column(seed, w[0], w[1]);
						if (!Level9Streets.lampAt(c)) continue;
						lamps++;
						BlockState head = Level9ChunkGenerator.blockAt(seed, c, c.ground() + Level9Streets.POST + 1);
						assertTrue(head.is(Blocks.REDSTONE_WALL_TORCH) || head.is(Blocks.SOUL_WALL_TORCH), "no head on lamp at " + w[0] + "," + w[1]);
						assertEquals(Level9Streets.FOOT, Level9ChunkGenerator.blockAt(seed, c, c.ground() + 1));
						modes.merge(Level9Streets.mode(seed, c.x(), c.z()), 1, Integer::sum);
					}
				}
				assertTrue(lamps >= 8, "segment " + seg[1] + "/" + seg[2] + " has only " + lamps + " lamps");
				segments++;
			}
			int total = modes.values().stream().mapToInt(Integer::intValue).sum();
			double steady = modes.getOrDefault(Level9Streets.LampMode.STEADY, 0) / (double) total;
			double flicker = modes.getOrDefault(Level9Streets.LampMode.FLICKER, 0) / (double) total;
			assertTrue(steady > 0.4 && steady < 0.6, "steady share " + steady);
			assertTrue(flicker > 0.12 && flicker < 0.28, "flicker share " + flicker);
			assertEquals(30, segments);
		}
	}

	/** What one side of a segment shows, walking its road. */
	static Set<StreetFeature> features(long seed, Street street) {
		Set<StreetFeature> seen = java.util.EnumSet.noneOf(StreetFeature.class);
		int lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
		for (int along = 20; along < Level9Layout.CELL - 20; along++) {
			for (int offset = 0; offset < 5; offset++) {
				int[] w = street.world(offset, along);
				Column c = Level9ChunkGenerator.column(seed, w[0], w[1]);
				if (c.paved() != 0 || c.crossing()) continue;
				BlockState top = Level9ChunkGenerator.blockAt(seed, c, c.ground());
				BlockState over = Level9ChunkGenerator.blockAt(seed, c, c.ground() + 1);
				int h = c.ground() * 2 + (c.half() ? 1 : 0);
				lowest = Math.min(lowest, h);
				highest = Math.max(highest, h);
				if (top == Level9Streets.PUDDLE || over == Level9Streets.PUDDLE_HALF) seen.add(StreetFeature.PUDDLE);
				if (top == Level9Streets.DRAIN) seen.add(StreetFeature.DRAIN);
				if (top == Level9Streets.PAINT || over == Level9Streets.PAINT_HALF) seen.add(StreetFeature.MARKING);
				if (over.is(Blocks.LEAF_LITTER)) seen.add(StreetFeature.LEAVES);
			}
		}
		if (highest - lowest >= 1) seen.add(StreetFeature.SLOPE);
		return seen;
	}

	@Test
	void streetsAreNeverFlatBareLines() {
		if (!RULES.contains(Rule.STREETS)) return;
		for (long seed : Level9LayoutTest.SEEDS) {
			for (int k = 0; k < 30; k++) {
				int[] seg = Level9Layout.nearestSegment(seed, (k * 7919) % 40_000 - 20_000, (k * 104_729) % 40_000 - 20_000);
				for (int side = -1; side <= 1; side += 2) {
					Street street = new Street(seg[0] == 1, seg[1], seg[2], 0, side, 0, true);
					Set<StreetFeature> seen = features(seed, street);
					assertTrue(dressedStreet(seen), "bare street " + seg[1] + "/" + seg[2] + " side " + side + ": " + seen);
				}
			}
		}
	}

	@Test
	void everyLevel9BlockIdHasItsPrefix() throws Exception {
		Set<String> bad = new HashSet<>();
		String src = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/dev/noclip/backrooms/level9/Level9Blocks.java"));
		var m = java.util.regex.Pattern.compile("register(?:NoItem)?\\(\"([a-z0-9_]+)\"").matcher(src);
		while (m.find()) if (!m.group(1).startsWith("l9_")) bad.add(m.group(1));
		assertTrue(bad.isEmpty(), "Level 9 block ids without l9_: " + bad);
	}
}
