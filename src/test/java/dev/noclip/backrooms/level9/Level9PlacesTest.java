package dev.noclip.backrooms.level9;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level9.Level9Places.Place;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Site 9.3 (四.8, B10): findable by rule, on its own two lots, with its door. */
class Level9PlacesTest {
	private static final long SEED = 99;

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void anArrivalAlwaysHasOneWithinReach() {
		int far = 0;
		for (int k = 0; k < 40; k++) {
			int x = (int) (Level9Layout.unit(SEED, k, 0, 1) * 200_000) - 100_000, z = (int) (Level9Layout.unit(SEED, k, 1, 1) * 200_000) - 100_000;
			var spot = Level9Layout.landing(SEED, Level9Layout.Landing.STREET, x, z);
			for (Level9Places.Kind kind : Level9Places.NEAR) {
				Place o = Level9Places.nearest(SEED, (int) spot.x(), (int) spot.z(), kind);
				assertNotNull(o, "no " + kind + " near " + x + "," + z);
				int[] m = o.world(Level9Places.W / 2, Level9Places.D / 2);
				double d = Math.hypot(m[0] - spot.x(), m[1] - spot.z());
				if (d > 2 * Level9Places.REGION * Level9Layout.CELL) far++;
			}
		}
		assertTrue(far <= 8, far + " of 80 (arrival, kind) pairs have their nearest outpost more than two regions off");
	}

	@Test
	void theFarOnesAreWithinFourRegionsOfAnyArrival() {
		for (int k = 0; k < 20; k++) {
			int x = (int) (Level9Layout.unit(SEED, k, 2, 1) * 200_000) - 100_000, z = (int) (Level9Layout.unit(SEED, k, 3, 1) * 200_000) - 100_000;
			for (Level9Places.Kind kind : Level9Places.Kind.values()) {
				if (!Level9Places.far(kind)) continue;
				Place o = Level9Places.nearest(SEED, x, z, kind);
				assertNotNull(o, "no " + kind + " near " + x + "," + z);
				int[] m = o.world(Level9Places.W / 2, Level9Places.D / 2);
				assertTrue(Math.hypot(m[0] - x, m[1] - z) < 4 * Level9Places.REGION * Level9Layout.CELL, kind + " too far from " + x + "," + z);
			}
		}
	}

	@Test
	void siteNinePointFourHasItsLabBelowAndALadderDown() {
		Place o = Level9Places.nearest(SEED, 0, 0, Level9Places.Kind.S94);
		assertNotNull(o);
		int floor = Level9Places.floor(SEED, o);
		int[] w = o.world(Level9Places.SHAFT_U, Level9Places.BV1 - 1);
		var c = Level9ChunkGenerator.column(SEED, w[0], w[1], false);
		for (int dy = -Level9Places.LAB_DEPTH + 1; dy <= 1; dy++) assertTrue(Level9ChunkGenerator.blockAt(SEED, c, floor + dy).is(Blocks.LADDER), "no ladder at " + dy);
		int[] in = o.world(15, 15);
		var lab = Level9ChunkGenerator.column(SEED, in[0], in[1], false);
		assertTrue(Level9ChunkGenerator.blockAt(SEED, lab, floor - 3).isAir(), "the lab is not hollow");
	}

	@Test
	void itStandsOnItsOwnLotsWithTheDoorToHeadquarters() {
		Place o = Level9Places.nearest(SEED, 0, 0, Level9Places.Kind.S93);
		assertNotNull(o);
		assertNull(Level9Houses.house(SEED, o.street(), Level9Places.FIRST_LOT));
		assertNull(Level9Houses.house(SEED, o.street(), Level9Places.FIRST_LOT + 1));
		int floor = Level9Places.floor(SEED, o);
		int doors = 0;
		for (int u = 0; u < Level9Places.W; u++) {
			for (int v = 0; v < Level9Places.D; v++) {
				int[] w = o.world(u, v);
				var c = Level9ChunkGenerator.column(SEED, w[0], w[1], false);
				assertNotNull(c.site(), "no site at " + u + "," + v);
				assertEquals(Level9Sites.Kind.PLACE, c.site().kind());
				assertEquals(floor, c.ground());
				assertEquals(u, c.site().a());
				assertEquals(v, c.site().b());
				assertEquals(o, Level9Places.at(SEED, w[0], w[1]));
				for (int dy = 1; dy <= 2; dy++) if (Level9ChunkGenerator.blockAt(SEED, c, floor + dy).is(Blocks.IRON_DOOR)) doors++;
			}
		}
		assertEquals(2, doors, "the HQ door, both halves");
		// the doorway is open and the way to the HQ door clear
		for (int v = Level9Places.BV0; v < Level9Places.BV1; v++) {
			int[] w = o.world(Level9Places.HQ_U, v);
			assertTrue(Level9ChunkGenerator.blockAt(SEED, w[0], floor + 1, w[1]).isAir(), "blocked at v " + v);
		}
	}

	@Test
	void outpostsStayOffCaveTrailsAndHighways() {
		for (int ri = -10; ri <= 10; ri++) {
			for (int rj = -10; rj <= 10; rj++) {
				var places = Level9Places.in(SEED, ri, rj);
				assertEquals(places.size(), places.stream().map(o -> o.vertical() + ":" + o.line() + ":" + o.seg() + ":" + o.side()).distinct().count());
				for (Place o : places) {
					assertNull(Level9Layout.mouth(SEED, o.vertical(), o.line(), o.seg(), o.side()));
					if (o.vertical()) assertTrue(!Level9Layout.highwayLine(SEED, o.line()));
				}
			}
		}
	}

	@Test
	void theMedicalCenterHasSickbedsAndNoDoorToHeadquarters() {
		Place o = Level9Places.nearest(SEED, 0, 0, Level9Places.Kind.CLINIC);
		assertNotNull(o);
		int floor = Level9Places.floor(SEED, o), beds = 0, doors = 0;
		for (int u = 0; u < Level9Places.W; u++) {
			for (int v = 0; v < Level9Places.D; v++) {
				int[] w = o.world(u, v);
				var c = Level9ChunkGenerator.column(SEED, w[0], w[1], false);
				var b = Level9ChunkGenerator.blockAt(SEED, c, floor + 1);
				if (b.is(Blocks.BED.red())) beds++;
				if (b.is(Blocks.IRON_DOOR)) doors++;
			}
		}
		assertEquals(0, doors);
		assertEquals(2 * (2 * Level9Places.SICKBEDS.length + 4), beds, "sickbeds and the staff's beds, two halves each");
	}

	@Test
	void upgradedSettlementsPlaceSignatureArchitectureAndProps() {
		java.util.Set<net.minecraft.world.level.block.Block> seen = new java.util.HashSet<>();
		for (Level9Places.Kind kind : Level9Places.Kind.values()) {
			Place o = Level9Places.nearest(SEED, 0, 0, kind);
			assertNotNull(o, "no settlement of kind " + kind);
			int floor = Level9Places.floor(SEED, o);
			for (int u = 0; u < Level9Places.W; u++) {
				for (int v = 0; v < Level9Places.D; v++) {
					int[] w = o.world(u, v);
					var c = Level9ChunkGenerator.column(SEED, w[0], w[1], false);
					int minDy = kind == Level9Places.Kind.S94 ? -Level9Places.LAB_DEPTH : 0;
					for (int dy = minDy; dy < Level9Places.H; dy++) {
						seen.add(Level9ChunkGenerator.blockAt(SEED, c, floor + dy).getBlock());
					}
				}
			}
		}
		for (var expected : java.util.List.of(
				Level9Places.CONCRETE, Level9Places.AEG_PANEL, Level9Places.GOTHIC_ARCH,
				Level9Places.DESK, Level9Places.RADIO, Level9Places.CURTAIN_STAND,
				Level9Places.IV_STAND, Level9Places.LAB, Level9Places.SHELF,
				Level9Places.SANDBAG, Level9Places.FREEZER, Level9Places.FREEZER_TOP,
				Level9Places.JAR, Level9Places.BAR_COUNTER, Level9Places.BOTTLE_RACK)) {
			assertTrue(seen.contains(expected.getBlock()), "missing upgraded settlement block: " + expected);
		}
	}
}
