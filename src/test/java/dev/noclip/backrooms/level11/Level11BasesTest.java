package dev.noclip.backrooms.level11;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level11.Level11Bases.Base;
import dev.noclip.backrooms.level11.Level11Bases.Frame;
import dev.noclip.backrooms.level11.Level11Bases.Spot;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * B14–B17: every base meets 主檔第三節 5 (a boundary, a way in, trading, sleeping and working, at least four people
 * standing where they can stand), the organizations' doors are theirs, and U.E.C. keeps M.E.G. out.
 */
class Level11BasesTest {
	private static final Set<String> TRADE = Set.of("checkout_counter", "bakery_case", "pharmacy_counter", "checkout_register");
	private static final Set<String> WORK = Set.of("workbench", "tool_cabinet", "pallet", "plank_stack", "cement_bags", "generator_mech",
			"workbench_paint", "wheelbarrow", "paint_buckets");

	static Level11LayoutTest.BoxSink plan(long seed, Base base) {
		Level11Layout.Cell c = Level11Layout.cell(seed, base.i, base.j);
		Level11LayoutTest.BoxSink box = new Level11LayoutTest.BoxSink(c.x0() - 2, c.z0() - 2, c.x1() + 2, c.z1() + 2);
		Level11Plan.fill(seed, box);
		return box;
	}

	@Test
	void everyBaseHasItsParts() {
		for (long seed : Level11LayoutTest.SEEDS) {
			for (Base base : Base.values()) {
				Level11Layout.Cell cell = Level11Layout.cell(seed, base.i, base.j);
				assertEquals(Level11Layout.Use.SITE, cell.use(), base + " is not a site");
				Level11LayoutTest.BoxSink box = plan(seed, base);
				Frame f = Level11Bases.frame(seed, base);
				int trade = 0, work = 0, beds = 0, doors = 0, edge = 0, closed = 0, gates = 0;
				for (int u = 0; u < f.w(); u++) {
					for (int v = 0; v < f.d(); v++) {
						int x = f.x(u, v), z = f.z(u, v);
						int c = box.at(x, Level11Layout.GROUND + 1, z);
						String n = Level11LayoutTest.name(c);
						if (TRADE.contains(n)) trade++;
						if (WORK.contains(n)) work++;
						if (c != L11.AIR && !L11.isProp(c) && L11.mat(c).shape == L11.Shape.BED && !L11.isTop(c)) beds++;
						if (c != L11.AIR && !L11.isProp(c) && L11.mat(c) == L11.Mat.OUTPOST_DOOR && !L11.isTop(c)) {
							doors++;
							assertEquals(base.org, Level11Bases.DOOR_ORGS.get(L11.tint(c)), base + "'s door is someone else's");
						}
						boolean onEdge = u == 0 || v == 0 || u == f.w() - 1 || v == f.d() - 1;
						if (!onEdge) continue;
						edge++;
						if (Level11Bases.inGate(base, f, u, v)) {
							gates++;
							assertEquals(L11.AIR, c, base + "'s gate is blocked at " + x + "," + z);
						} else if (c != L11.AIR) closed++;
					}
				}
				String at = base + " (seed " + seed + ")";
				assertTrue(trade >= 2, at + ": " + trade + " stall counters");
				assertTrue(work >= 2, at + ": " + work + " work pieces");
				assertTrue(beds >= 2, at + ": " + beds + " beds");
				assertEquals(base.org == null ? 0 : 1, doors, at + ": headquarters doors");
				assertTrue(gates >= 5, at + ": gate " + gates);
				// the capital is an open square (bollards and planters, every other cell); the rest are closed all round
				if (base == Base.CAPITAL) assertTrue(closed * 2 >= edge - gates - 4, at + ": " + closed + " of " + edge + " edge cells marked");
				else assertEquals(edge - gates, closed, at + ": holes in the boundary");
			}
		}
	}

	@Test
	void everyoneStandsOnOpenGround() {
		for (long seed : Level11LayoutTest.SEEDS) {
			for (Base base : Base.values()) {
				List<Spot> spots = Level11Bases.spots(seed, base);
				assertTrue(spots.size() >= 4, base + ": only " + spots.size() + " people");
				Level11LayoutTest.BoxSink box = plan(seed, base);
				Level11Layout.Cell cell = Level11Layout.cell(seed, base.i, base.j);
				for (Spot s : spots) {
					String at = base + " " + s.role() + " at " + s.x() + "," + s.z() + " (seed " + seed + ")";
					assertTrue(s.x() > cell.x0() && s.x() < cell.x1() && s.z() > cell.z0() && s.z() < cell.z1(), at + ": outside the base");
					assertEquals(L11.AIR, box.at(s.x(), s.y(), s.z()), at + ": feet in " + Level11LayoutTest.name(box.at(s.x(), s.y(), s.z())));
					assertEquals(L11.AIR, box.at(s.x(), s.y() + 1, s.z()), at + ": head in " + Level11LayoutTest.name(box.at(s.x(), s.y() + 1, s.z())));
					assertTrue(box.at(s.x(), s.y() - 1, s.z()) != L11.AIR, at + ": nothing underfoot");
				}
				if (base.org != null) assertTrue(spots.stream().anyMatch(s -> s.kind().equals("org:" + base.org)), base + ": nobody at the counter");
			}
		}
	}

	/** 主檔第五節 1: Level 3's M.E.G. door comes out of the same door in Beta base, on open ground inside the fence. */
	@Test
	void levelThreeComesOutOfBetasDoor() {
		for (long seed : Level11LayoutTest.SEEDS) {
			int[] l = Level11Places.landing(seed, "3");
			Frame f = Level11Bases.frame(seed, Base.BETA);
			int[] local = f.local(l[0], l[1]);
			assertTrue(local[0] > 0 && local[1] > 0 && local[0] < f.w() - 1 && local[1] < f.d() - 1, "Level 3 lands outside Beta base: " + l[0] + "," + l[1]);
			Level11LayoutTest.BoxSink box = plan(seed, Base.BETA);
			int y = Level11Layout.GROUND + 1;
			assertEquals(L11.AIR, box.at(l[0], y, l[1]), "feet");
			assertEquals(L11.AIR, box.at(l[0], y + 1, l[1]), "head");
			boolean door = false;
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					int c = box.at(l[0] + dx, y, l[1] + dz);
					door |= c != L11.AIR && !L11.isProp(c) && L11.mat(c) == L11.Mat.OUTPOST_DOOR;
				}
			}
			assertTrue(door, "no M.E.G. door within 3 blocks of where Level 3 lands");
		}
	}

	/** B15: the walkway's deck is walkable from end to end, and both stairs come up onto it with room overhead. */
	@Test
	void walkwayStairsReachTheDeck() {
		for (long seed : Level11LayoutTest.SEEDS) {
			int[] w = Level11Bases.walkway(seed);
			int x = w[0], za = w[1], zb = w[2], deck = w[3];
			Level11LayoutTest.BoxSink box = new Level11LayoutTest.BoxSink(x - 4, za - 2, x + 10, zb + 2);
			Level11Plan.fill(seed, box);
			for (int z = za; z <= zb; z++) {
				assertTrue(box.at(x, deck, z) != L11.AIR, "deck missing at z " + z + " (seed " + seed + ")");
				assertEquals(L11.AIR, box.at(x, deck + 1, z), "deck blocked at z " + z);
				assertEquals(L11.AIR, box.at(x, deck + 2, z), "no headroom on the deck at z " + z);
			}
			for (int z : new int[] {za, zb}) {
				for (int s = 1; s <= 5; s++) {
					int sx = x + 1 + s, sy = deck - s + 1;
					assertEquals(L11.Mat.STAIRS_CONCRETE, L11.mat(box.at(sx, sy, z)), "stair " + s + " at z " + z);
					assertEquals(L11.AIR, box.at(sx, sy + 1, z), "stair " + s + " blocked at z " + z + " (seed " + seed + ")");
					assertEquals(L11.AIR, box.at(sx, sy + 2, z), "stair " + s + " has no headroom at z " + z + " (seed " + seed + ")");
				}
			}
		}
	}

	@Test
	void uecKeepsMegOut() {
		assertTrue(Level11Bases.uecLetsIn(false, 0));
		assertTrue(Level11Bases.uecLetsIn(false, 19));
		assertFalse(Level11Bases.uecLetsIn(true, 0));
		assertFalse(Level11Bases.uecLetsIn(false, 20));
	}

	@Test
	void framesRoundTrip() {
		for (Base base : Base.values()) {
			Frame f = Level11Bases.frame(1L, base);
			for (int u = 0; u < f.w(); u += 7) {
				for (int v = 0; v < f.d(); v += 5) {
					int[] back = f.local(f.x(u, v), f.z(u, v));
					assertEquals(u, back[0], base + " u");
					assertEquals(v, back[1], base + " v");
				}
			}
			// into the base from the gate is +v
			int x0 = f.x(3, 0), z0 = f.z(3, 0), x1 = f.x(3, 1), z1 = f.z(3, 1);
			assertEquals(L11.dx(f.in()), x1 - x0, base + " in x");
			assertEquals(L11.dz(f.in()), z1 - z0, base + " in z");
		}
	}
}
