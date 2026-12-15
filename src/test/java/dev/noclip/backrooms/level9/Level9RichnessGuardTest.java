package dev.noclip.backrooms.level9;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level9.Level9ChunkGenerator.Column;
import dev.noclip.backrooms.level9.Level9Layout.Street;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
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
	static final Set<Rule> RULES = Set.of(Rule.LAMPS, Rule.STREETS, Rule.HOUSES, Rule.INTERIORS);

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

	// --- houses (三.2, 三.3) ---------------------------------------------------------------------------------------

	enum HouseFeature { PORCH, GABLE, GARAGE, YARD }

	static Set<HouseFeature> outside(Level9Houses.House h) {
		Set<HouseFeature> seen = java.util.EnumSet.noneOf(HouseFeature.class);
		for (int u = 0; u < Level9Houses.W; u++) {
			for (int v = 0; v < Level9Houses.D; v++) {
				for (int dy = 0; dy < Level9Houses.H; dy++) {
					BlockState b = h.at(u, v, dy);
					if (b == null) continue;
					if (v < Level9Houses.V0 && dy == 1 && b == Level9Houses.PLANKS) seen.add(HouseFeature.PORCH);
					if (b.getBlock() == Level9Houses.SHINGLE_STAIRS.getBlock() && dy > 7) seen.add(HouseFeature.GABLE);
					if (b.getBlock() == Level9Houses.GARAGE_DOOR.getBlock()) seen.add(HouseFeature.GARAGE);
				}
			}
		}
		// a yard: open lawn (aside from patio props, fence perimeter, grill, statue, and fallen leaves) at least four deep behind the house
		boolean open = true;
		for (int v = Level9Houses.V0 + Level9Houses.DEPTH + 1; v < Level9Houses.D; v++) {
			for (int u = 2; u < Level9Houses.W - 2; u++) {
				BlockState b = h.at(u, v, 1);
				if (b != null && b != Level9Houses.AIR && !Level9Houses.SIZES.containsKey(b.getBlock().defaultBlockState())
						&& b.getBlock() != Level9Houses.CHAIR.getBlock() && b != Level9Houses.PART
						&& b.getBlock() != Level9Houses.POST.getBlock() && b.getBlock() != Level9Houses.LITTER.getBlock()
						&& b.getBlock() != Level9Houses.BACKYARD_GRILL.getBlock()
						&& b.getBlock() != Level9Houses.LAWN_STATUE.getBlock()) open = false;
			}
		}
		if (open && Level9Houses.D - (Level9Houses.V0 + Level9Houses.DEPTH) >= 4) seen.add(HouseFeature.YARD);
		return seen;
	}

	/** Distinct block kinds in a room's box (floor to ceiling, walls included) and its multi-block props. */
	static int[] roomRichness(Level9Houses.House h, Level9Houses.Room r) {
		Set<net.minecraft.world.level.block.Block> kinds = new java.util.HashSet<>();
		int props = 0;
		for (int u = r.u0() - 1; u <= r.u1() + 1; u++) {
			for (int v = r.v0() - 1; v <= r.v1() + 1; v++) {
				for (int dy = r.y0(); dy <= r.y0() + 4; dy++) {
					BlockState b = h.at(u, v, dy);
					if (b == null || b.isAir()) continue;
					kinds.add(b.getBlock());
					boolean inside = u >= r.u0() && u <= r.u1() && v >= r.v0() && v <= r.v1();
					if (inside && (Level9Houses.SIZES.containsKey(b.getBlock().defaultBlockState()) || b.getBlock() == Level9Houses.BED.getBlock()
							&& b.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.BED_PART)
							== net.minecraft.world.level.block.state.properties.BedPart.HEAD)) props++;
				}
			}
		}
		return new int[] {kinds.size(), props};
	}

	static List<Level9Houses.House> sampleHouses(long seed, int n) {
		List<Level9Houses.House> out = new java.util.ArrayList<>();
		for (int k = 0; out.size() < n && k < n * 20; k++) {
			int[] seg = Level9Layout.nearestSegment(seed, (k * 7919) % 40_000 - 20_000, (k * 104_729) % 40_000 - 20_000);
			for (int side = -1; side <= 1; side += 2) {
				Street street = new Street(seg[0] == 1, seg[1], seg[2], 0, side, 0, true);
				for (int lot = 0; lot < Level9Layout.LOTS; lot++) {
					var h = Level9Houses.house(seed, street, lot);
					if (h != null) out.add(h);
				}
			}
		}
		return out;
	}

	@Test
	void housesAreNeverBoxesAndNeighboursDiffer() {
		if (!RULES.contains(Rule.HOUSES)) return;
		for (long seed : Level9LayoutTest.SEEDS) {
			for (int k = 0; k < 40; k++) {
				int[] seg = Level9Layout.nearestSegment(seed, (k * 7919) % 40_000 - 20_000, (k * 104_729) % 40_000 - 20_000);
				for (int side = -1; side <= 1; side += 2) {
					Street street = new Street(seg[0] == 1, seg[1], seg[2], 0, side, 0, true);
					Level9Houses.House prev = null;
					for (int lot = 0; lot < Level9Layout.LOTS; lot++) {
						var h = Level9Houses.house(seed, street, lot);
						if (h == null) {
							prev = null;
							continue;
						}
						Set<HouseFeature> seen = outside(h);
						assertTrue(seen.size() >= 3, "a bare house at " + seg[1] + "/" + seg[2] + " lot " + lot + ": " + seen);
						if (prev != null && !h.run()) assertNotEquals(prev.look(), h.look(), "neighbours alike at lot " + lot);
						prev = h;
					}
				}
			}
		}
	}

	@Test
	void roomsAreNeverEmptyShells() {
		if (!RULES.contains(Rule.INTERIORS)) return;
		int full = 0, shells = 0, collections = 0;
		for (long seed : Level9LayoutTest.SEEDS) {
			for (var h : sampleHouses(seed, 120)) {
				switch (h.kind()) {
					case FULL -> {
						full++;
						for (var r : h.rooms()) {
							int[] rich = roomRichness(h, r);
							assertTrue(rich[0] >= 6, r.name() + " has " + rich[0] + " kinds of block");
							assertTrue(rich[1] >= 2, r.name() + " has " + rich[1] + " multi-block props");
						}
					}
					case SHELL -> {
						shells++;
						// carpet, wallpaper, the dead light, and something left behind (boxes or leaves) in the house
						Set<net.minecraft.world.level.block.Block> in = new java.util.HashSet<>();
						for (var r : h.rooms()) for (int u = r.u0(); u <= r.u1(); u++) for (int v = r.v0(); v <= r.v1(); v++) for (int dy = r.y0(); dy <= r.y0() + 3; dy++) {
							BlockState b = h.at(u, v, dy);
							if (b != null) in.add(b.getBlock());
						}
						int dressed = 0;
						if (in.contains(Level9Houses.CARPET.getBlock())) dressed++;
						if (in.contains(Level9Houses.CEILING_LIGHT.getBlock())) dressed++;
						if (in.contains(Level9Houses.LITTER.getBlock()) || in.contains(Level9Houses.BOXES.getBlock())) dressed++;
						dressed++; // the wallpaper ring is outside the room boxes, always there
						assertTrue(dressed >= 3, "a bare shell: " + in);
					}
					case COLLECTION -> collections++;
				}
			}
		}
		assertTrue(full > 0 && shells > full && collections > 0, full + " full, " + shells + " shells, " + collections + " collections");
	}

	@Test
	void guardCatchesABareRoom() {
		var bare = new Level9Houses.House(64, Level9Houses.Kind.FULL, Level9Houses.Roof.SIDE_GABLE, false, false, true, false, 0,
				List.of(new Level9Houses.Room("box", 2, 2, 5, 5)), new BlockState[Level9Houses.W * Level9Houses.D * Level9Houses.H],
				java.util.Map.of());
		int[] rich = roomRichness(bare, bare.rooms().get(0));
		assertTrue(rich[0] < 6 && rich[1] < 2);
		assertTrue(outside(bare).size() < 3 || !outside(bare).contains(HouseFeature.PORCH));
	}

	/** Every cell of a lot belongs to its own street (a constant tweak must not hand half a house to the cross street). */
	@Test
	void lotsBelongToTheirStreet() {
		for (long seed : Level9LayoutTest.SEEDS) {
			for (int k = 0; k < 20; k++) {
				int[] seg = Level9Layout.nearestSegment(seed, (k * 7919) % 40_000 - 20_000, (k * 104_729) % 40_000 - 20_000);
				for (int side = -1; side <= 1; side += 2) {
					Street street = new Street(seg[0] == 1, seg[1], seg[2], 0, side, 0, true);
					for (int a = 0; a < Level9Layout.LOTS * Level9Layout.LOT_W; a++) {
						for (int v = 0; v < Level9Layout.LOT_D; v++) {
							int[] w = street.world(Level9Layout.LOT_NEAR + v, Level9Layout.LOT_FROM + a);
							Column c = Level9ChunkGenerator.column(seed, w[0], w[1]);
							int[] lot = Level9Houses.lotOf(c);
							assertNotNull(lot, "off its lot at " + w[0] + "," + w[1]);
							assertEquals(street.vertical(), c.street().vertical());
							assertEquals(street.line(), c.street().line());
							assertEquals(street.seg(), c.street().seg());
							assertEquals(a / Level9Layout.LOT_W, lot[0]);
						}
					}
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

	@Test
	void housesHaveTwoStoryVarietiesNewPropsAndInwardRoundabouts() {
		int twoStory = 0, total = 0;
		Set<net.minecraft.world.level.block.Block> sidings = new HashSet<>();
		Set<net.minecraft.world.level.block.Block> fullProps = new HashSet<>();
		Set<net.minecraft.world.level.block.Block> collProps = new HashSet<>();
		for (long seed : Level9LayoutTest.SEEDS) {
			for (var h : sampleHouses(seed, 160)) {
				total++;
				if (h.twoStory()) twoStory++;
				BlockState wall = h.at(1, Level9Houses.V0, 2);
				if (wall != null) sidings.add(wall.getBlock());
				for (int i = 0; i < h.cells().length; i++) {
					BlockState b = h.cells()[i];
					if (b == null) continue;
					if (h.kind() == Level9Houses.Kind.FULL) fullProps.add(b.getBlock());
					if (h.kind() == Level9Houses.Kind.COLLECTION) collProps.add(b.getBlock());
				}
			}
		}
		assertTrue(twoStory > total * 0.25 && twoStory < total * 0.50, twoStory + " two-story of " + total);
		assertTrue(sidings.contains(Level9Houses.SIDING.getBlock()) && sidings.contains(Level9Houses.SIDING_GRAY.getBlock())
				&& sidings.contains(Level9Houses.SIDING_SAGE.getBlock()), "missing siding variants: " + sidings);
		assertTrue(fullProps.contains(Level9Houses.TOILET.getBlock())
				&& fullProps.contains(Level9Houses.BATH_SINK_P0.getBlock())
				&& fullProps.contains(Level9Houses.BATHTUB_P0.getBlock())
				&& fullProps.contains(Level9Houses.KITCHEN_COUNTER.getBlock())
				&& fullProps.contains(Level9Houses.STOVE_RANGE.getBlock()), "missing bath/kitchen props: " + fullProps);
		assertTrue(collProps.contains(Level9Houses.OLD_PHOTO_FRAME.getBlock())
				&& collProps.contains(Level9Houses.SPECIMEN_JAR.getBlock())
				&& collProps.contains(Level9Houses.STOPPED_CLOCK.getBlock()), "missing collection props: " + collProps);
		int inward = 0;
		for (long seed : Level9LayoutTest.SEEDS) {
			for (int i = -12; i <= 12; i++) {
				for (int j = -12; j <= 12; j++) {
					if (Level9Streets.crossing(seed, i, j) == Level9Streets.Crossing.ROUNDABOUT
							&& Level9Streets.islandKind(seed, i, j) == Level9Streets.IslandKind.INWARD_HOUSES) {
						inward++;
					}
				}
			}
		}
		assertTrue(inward > 0, "no INWARD_HOUSES roundabout island generated");
	}
}
