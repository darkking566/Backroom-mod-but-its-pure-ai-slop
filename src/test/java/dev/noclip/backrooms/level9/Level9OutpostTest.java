package dev.noclip.backrooms.level9;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level9.Level9Outpost.Outpost;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Site 9.3 (四.8, B10): findable by rule, on its own two lots, with its door. */
class Level9OutpostTest {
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
			Outpost o = Level9Outpost.nearest(SEED, (int) spot.x(), (int) spot.z());
			assertNotNull(o, "no outpost near " + x + "," + z);
			int[] m = o.world(Level9Outpost.W / 2, Level9Outpost.D / 2);
			double d = Math.hypot(m[0] - spot.x(), m[1] - spot.z());
			if (d > 2 * Level9Outpost.REGION * Level9Layout.CELL) far++;
		}
		assertTrue(far <= 4, far + " of 40 arrivals have their nearest outpost more than two regions off");
	}

	@Test
	void itStandsOnItsOwnLotsWithTheDoorToHeadquarters() {
		Outpost o = Level9Outpost.nearest(SEED, 0, 0);
		assertNotNull(o);
		assertNull(Level9Houses.house(SEED, o.street(), Level9Outpost.FIRST_LOT));
		assertNull(Level9Houses.house(SEED, o.street(), Level9Outpost.FIRST_LOT + 1));
		int floor = Level9Outpost.floor(SEED, o);
		int doors = 0;
		for (int u = 0; u < Level9Outpost.W; u++) {
			for (int v = 0; v < Level9Outpost.D; v++) {
				int[] w = o.world(u, v);
				var c = Level9ChunkGenerator.column(SEED, w[0], w[1], false);
				assertNotNull(c.site(), "no site at " + u + "," + v);
				assertEquals(Level9Sites.Kind.OUTPOST, c.site().kind());
				assertEquals(floor, c.ground());
				assertEquals(u, c.site().a());
				assertEquals(v, c.site().b());
				assertEquals(o, Level9Outpost.at(SEED, w[0], w[1]));
				for (int dy = 1; dy <= 2; dy++) if (Level9ChunkGenerator.blockAt(SEED, c, floor + dy).is(Blocks.IRON_DOOR)) doors++;
			}
		}
		assertEquals(2, doors, "the HQ door, both halves");
		// the doorway is open and the way to the HQ door clear
		for (int v = Level9Outpost.BV0; v < Level9Outpost.BV1; v++) {
			int[] w = o.world(Level9Outpost.HQ_U, v);
			assertTrue(Level9ChunkGenerator.blockAt(SEED, w[0], floor + 1, w[1]).isAir(), "blocked at v " + v);
		}
	}

	@Test
	void outpostsStayOffCaveTrailsAndHighways() {
		for (int ri = -10; ri <= 10; ri++) {
			for (int rj = -10; rj <= 10; rj++) {
				Outpost o = Level9Outpost.in(SEED, ri, rj);
				if (o == null) continue;
				assertNull(Level9Layout.mouth(SEED, o.vertical(), o.line(), o.seg(), o.side()));
				if (o.vertical()) assertTrue(!Level9Layout.highwayLine(SEED, o.line()));
			}
		}
	}
}
