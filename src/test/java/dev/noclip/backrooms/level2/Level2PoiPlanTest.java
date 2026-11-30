package dev.noclip.backrooms.level2;

import static dev.noclip.backrooms.level2.Level2Plan.CELL;
import static dev.noclip.backrooms.level2.Level2Plan.N;
import static dev.noclip.backrooms.level2.Level2Plan.SIZE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class Level2PoiPlanTest {
	private static final long[] SEEDS = {1L, 42L, -7L, 20261130L};

	@Test
	void sameSeedSameSpotsAndEveryKindTurnsUp() {
		Set<Level2PoiPlan.Poi> seen = EnumSet.noneOf(Level2PoiPlan.Poi.class);
		int regions = 0, spots = 0;
		for (long seed : SEEDS) {
			for (int rx = -3; rx < 3; rx++) {
				for (int rz = -3; rz < 3; rz++) {
					Level2PoiPlan plan = Level2PoiPlan.of(seed, rx, rz);
					assertTrue(plan.sites.size() <= 3);
					for (Level2PoiPlan.Site site : plan.sites) seen.add(site.poi());
					assertEquals(plan.sites.size(), new HashSet<>(plan.sites.stream().map(Level2PoiPlan.Site::cell).toList()).size());
					regions++;
					spots += plan.sites.size();
				}
			}
		}
		assertEquals(EnumSet.allOf(Level2PoiPlan.Poi.class), seen);
		assertTrue(spots >= regions * 18 / 10, spots + " points of interest in " + regions + " regions");
		Level2PoiPlan once = Level2PoiPlan.of(42L, 0, 0);
		for (int i = 0; i < 600; i++) Level2PoiPlan.of(42L, i, 99);
		assertEquals(once.sites, Level2PoiPlan.of(42L, 0, 0).sites);
	}

	/** Only free cells; a way past is always left; each thing stands where its column says it does. */
	@Test
	void nothingIsBlockedOrCovered() {
		for (long seed : SEEDS) {
			for (int rx = -2; rx < 2; rx++) {
				for (int rz = -2; rz < 2; rz++) {
					Level2Plan plan = Level2Plan.of(seed, rx, rz);
					for (Level2PoiPlan.Site site : Level2PoiPlan.of(seed, rx, rz).sites) {
						check(seed, plan, rx, rz, site);
					}
				}
			}
		}
	}

	private static void check(long seed, Level2Plan plan, int rx, int rz, Level2PoiPlan.Site site) {
		int cell = site.cell(), i = cell % N, j = cell / N;
		String at = site + " seed " + seed + " region " + rx + "," + rz;
		assertTrue(plan.roomOf[cell] < 0 && !plan.manhole(cell) && cell != plan.shaftCell, at);
		for (int d = 0; d < 4; d++) assertEquals(Level2Plan.Feature.NONE, plan.feature(cell, d), at);
		assertTrue(plan.markTo[cell] < 0, at);

		int baseX = rx * SIZE + i * CELL, baseZ = rz * SIZE + j * CELL;
		int columns = 0;
		for (int ox = 0; ox < CELL; ox++) {
			for (int oz = 0; oz < CELL; oz++) {
				int x = baseX + ox, z = baseZ + oz;
				assertNull(Level2Layout.parts(seed, x, z), at);
				Level2PoiPlan.Spot spot = Level2PoiPlan.at(seed, x, z);
				Level2Layout.Kind kind = Level2Layout.tile(seed, x, z).kind();
				if (spot == null) {
					assertTrue(kind != Level2Layout.Kind.POI, at);
					continue;
				}
				columns++;
				assertEquals(spot.thing().solid(), kind == Level2Layout.Kind.POI, at);
				if (!spot.thing().solid()) assertTrue(kind.walkable(), at + " " + kind);
				// The column stands against a wall, and in front of it there is floor to stand on.
				int back = site.side(), front = Level2Plan.opposite(back);
				assertEquals(Level2Layout.Kind.WALL,
						Level2Layout.tile(seed, x + Level2Plan.DX[back], z + Level2Plan.DZ[back]).kind(), at);
				for (int step = 1; step <= (site.poi().place == Level2PoiPlan.Place.NICHE ? 2 : 1); step++) {
					Level2Layout.Kind ahead = Level2Layout.tile(seed, x + Level2Plan.DX[front] * step, z + Level2Plan.DZ[front] * step).kind();
					assertTrue(ahead.walkable(), at + " " + ahead + " " + step + " ahead");
				}
			}
		}
		assertEquals(3, columns, at);
		assertNotNull(site.poi());
	}
}
