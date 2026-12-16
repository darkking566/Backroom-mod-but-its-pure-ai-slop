package dev.noclip.backrooms.level11;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level11.L11.Mat;
import dev.noclip.backrooms.level11.Level11Floors.Plan;
import dev.noclip.backrooms.level11.Level11Layout.Arch;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Cell;
import dev.noclip.backrooms.level11.Level11Layout.Ring;
import dev.noclip.backrooms.level11.Level11Layout.Use;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Level 11's city plan (docs/5-樓層/018-Level11-無盡城市.md 二, 三; 附件〈高樓內裝〉第二、三節). */
class Level11LayoutTest {
	static final long[] SEEDS = {1L, -7_301_993_422L, 42_424_242L};

	/** A box of codes, for plan tests. */
	static final class BoxSink implements L11.Sink {
		final int x0, z0, x1, z1;
		final int[] codes;

		BoxSink(int x0, int z0, int x1, int z1) {
			this.x0 = x0;
			this.z0 = z0;
			this.x1 = x1;
			this.z1 = z1;
			codes = new int[(x1 - x0 + 1) * (z1 - z0 + 1) * Level11Layout.HEIGHT];
		}

		int index(int x, int y, int z) {
			return ((y - Level11Layout.MIN_Y) * (z1 - z0 + 1) + (z - z0)) * (x1 - x0 + 1) + (x - x0);
		}

		@Override
		public void set(int x, int y, int z, int code) {
			if (code == L11.AIR || x < x0 || x > x1 || z < z0 || z > z1 || y < Level11Layout.MIN_Y || y > Level11Layout.MAX_Y) return;
			codes[index(x, y, z)] = code;
		}

		@Override
		public void clear(int x, int y, int z) {
			if (x < x0 || x > x1 || z < z0 || z > z1 || y < Level11Layout.MIN_Y || y > Level11Layout.MAX_Y) return;
			codes[index(x, y, z)] = L11.AIR;
		}

		int at(int x, int y, int z) {
			if (x < x0 || x > x1 || z < z0 || z > z1 || y < Level11Layout.MIN_Y || y > Level11Layout.MAX_Y) return L11.AIR;
			return codes[index(x, y, z)];
		}

		@Override
		public int minX() {
			return x0;
		}

		@Override
		public int minZ() {
			return z0;
		}

		@Override
		public int maxX() {
			return x1;
		}

		@Override
		public int maxZ() {
			return z1;
		}
	}

	static List<Building> buildings(long seed, int half) {
		List<Building> out = new ArrayList<>();
		for (int i = -half; i < half; i++) {
			for (int j = -half; j < half; j++) out.addAll(Level11Layout.cell(seed, i, j).buildings());
		}
		return out;
	}

	@Test
	void buildingsStandInsideTheirCellsAndNeverOnAStreet() {
		for (long seed : SEEDS) {
			for (int[] at : new int[][] {{0, 0}, {30, -10}, {60, 40}}) {
				for (int i = at[0] - 6; i < at[0] + 6; i++) {
					for (int j = at[1] - 6; j < at[1] + 6; j++) {
						Cell c = Level11Layout.cell(seed, i, j);
						for (Building b : c.buildings()) {
							// a scene over several cells: inside the scene's ground instead
							Level11Scenes.Scene sc = c.site() != null && c.site().id().startsWith("scene_") ? Level11Scenes.standard(c.site().id().substring(6)) : null;
							int[] box = sc != null ? Level11Scenes.box(sc) : new int[] {c.x0(), c.z0(), c.x1(), c.z1()};
							assertTrue(b.x0() >= box[0] && b.x1() <= box[2] && b.z0() >= box[1] && b.z1() <= box[3], "outside its cell: " + b);
							for (int x = b.x0(); x <= b.x1(); x += 3) {
								for (int z = b.z0(); z <= b.z1(); z += 3) {
									assertFalse(Level11Streets.spot(x, z).street(), "on a street at " + x + "," + z + ": " + b);
								}
							}
							assertTrue(b.roofY() + 5 <= Level11Layout.MAX_Y, "too tall: " + b);
						}
						for (int k = 0; k < c.buildings().size(); k++) {
							for (int m = k + 1; m < c.buildings().size(); m++) {
								Building a = c.buildings().get(k), b = c.buildings().get(m);
								boolean overlap = a.x0() <= b.x1() && b.x0() <= a.x1() && a.z0() <= b.z1() && b.z0() <= a.z1();
								assertFalse(overlap, "overlapping " + a + " " + b);
							}
						}
					}
				}
			}
		}
	}

	@Test
	void theCityHasEveryKindAndTheRingsChangeIt() {
		long seed = SEEDS[0];
		Map<Use, Integer> uses = new EnumMap<>(Use.class);
		Map<Arch, Integer> arches = new EnumMap<>(Arch.class);
		for (int i = -20; i < 20; i++) {
			for (int j = -20; j < 20; j++) {
				Cell c = Level11Layout.cell(seed, i, j);
				uses.merge(c.use(), 1, Integer::sum);
				for (Building b : c.buildings()) arches.merge(b.arch(), 1, Integer::sum);
			}
		}
		for (Use u : List.of(Use.TOWERS, Use.MIDRISE, Use.LOWRISE, Use.PARK, Use.PLAZA)) assertTrue(uses.getOrDefault(u, 0) > 0, "no " + u + ": " + uses);
		for (Arch a : List.of(Arch.OFFICE, Arch.RESI_WEST, Arch.HOTEL, Arch.MIXED, Arch.APARTMENT, Arch.SHOPS)) {
			assertTrue(arches.getOrDefault(a, 0) > 0, "no " + a + ": " + arches);
		}
		// far out, the dead city: only towers and mid-rise, no parks
		int dead = 0;
		for (int i = 60; i < 70; i++) {
			for (int j = 0; j < 10; j++) {
				Cell c = Level11Layout.cell(seed, i, j);
				assertEquals(Ring.DEAD, c.ring());
				assertNotEquals(Use.PARK, c.use());
				dead += c.buildings().size();
			}
		}
		assertTrue(dead > 100, "the dead city is crowded: " + dead);
	}

	@Test
	void everyTowerIsEnterableAndOnlyLowBuildingsAreShells() {
		for (long seed : SEEDS) {
			for (Building b : buildings(seed, 10)) {
				if (b.arch().tower) assertFalse(b.shell(), "a tower must be enterable: " + b);
				if (b.shell()) assertTrue(b.floors() <= 8, "shells are low or mid: " + b);
			}
		}
	}

	@Test
	void adjacentFloorsDiffer() {
		int same = 0, pairs = 0;
		for (long seed : SEEDS) {
			for (Building b : buildings(seed, 8)) {
				if (!b.arch().tower || b.shell()) continue;
				for (int f = 1; f + 1 < b.floors(); f++) {
					Plan p = Level11Floors.plan(seed, b, f), q = Level11Floors.plan(seed, b, f + 1);
					pairs++;
					if (java.util.Arrays.equals(p.l1(), q.l1()) && java.util.Arrays.equals(p.l2(), q.l2())) same++;
				}
			}
		}
		assertTrue(pairs > 500, "few floors: " + pairs);
		assertTrue(same < pairs / 100, same + " of " + pairs + " floor pairs are identical");
	}

	@Test
	void stairsClimbEveryStoreyWithHeadroom() {
		long seed = SEEDS[1];
		int checked = 0;
		for (Building b : buildings(seed, 6)) {
			if (b.shell() || b.floors() < 3) continue;
			int[] core = Level11Floors.coreBox(b);
			if (core == null) continue;
			BoxSink box = new BoxSink(b.x0(), b.z0(), b.x1(), b.z1());
			Level11Buildings.draw(seed, b, box);
			int sx = b.x0() + core[0] + 1, sz = b.z0() + core[1] + 1;
			for (int f = 0; f < b.floors(); f++) {
				int y = b.floorY(f);
				// the walk: landing (feet y+1), A1 (y+2), A2 (y+3), landing L1 (y+3), B1 (y+4), B2 (y+5) = next landing
				int[][] steps = {{0, 0, 1}, {0, 2, 2}, {0, 3, 3}, {0, 4, 3}, {2, 4, 3}, {2, 3, 4}, {2, 2, 5}, {2, 0, 5}};
				for (int[] s : steps) {
					for (int u = s[0]; u < s[0] + 2; u++) {
						int x = sx + u, z = sz + s[1], feet = y + s[2];
						assertTrue(solid(box.at(x, feet - 1, z)), "nothing to stand on in " + b + " floor " + f + " at " + x + "," + (feet - 1) + "," + z);
						assertTrue(clear(box.at(x, feet, z)) && clear(box.at(x, feet + 1, z)),
								"no headroom in " + b + " floor " + f + " at " + x + "," + feet + "," + z + ": " + name(box.at(x, feet, z)) + "/"
										+ name(box.at(x, feet + 1, z)));
					}
				}
				checked++;
			}
		}
		assertTrue(checked > 50, "checked " + checked + " storeys");
	}

	static String name(int code) {
		return code == L11.AIR ? "air" : L11.isProp(code) ? Level11Props.of(code).name() : L11.mat(code).name();
	}

	static boolean isStep(int code) {
		return code != L11.AIR && !L11.isProp(code) && L11.mat(code) == Mat.STAIRS_CONCRETE;
	}

	static boolean solid(int code) {
		return code != L11.AIR && !L11.isProp(code) && L11.mat(code).shape != L11.Shape.PLANT;
	}

	/** Room to stand: air, a stair (you stand in it as you climb), a ceiling light or a door. */
	static boolean clear(int code) {
		if (code == L11.AIR) return true;
		if (L11.isProp(code)) return !Level11Props.of(code).solid();
		Mat m = L11.mat(code);
		return m == Mat.STAIRS_CONCRETE || m == Mat.LIGHT_PANEL || m.shape == L11.Shape.DOOR;
	}

	@Test
	void everyRoomHasADoorToTheCorridor() {
		long seed = SEEDS[2];
		int rooms = 0;
		for (Building b : buildings(seed, 6)) {
			if (b.shell()) continue;
			for (int f = 1; f < b.floors(); f++) {
				Plan p = Level11Floors.plan(seed, b, f);
				if (p.template() == Level11Floors.Template.OPEN) continue;
				for (Level11Floors.Room r : p.rooms()) {
					if (r.kind() == Level11Floors.Kind.CORRIDOR) continue;
					rooms++;
					assertTrue(r.doorX() >= 0, "a room without a door in " + b + " floor " + f + ": " + r);
					assertEquals(L11.Shape.DOOR, L11.mat(p.at(1, r.doorX(), r.doorZ())).shape, "the door is not a door: " + r);
				}
			}
		}
		assertTrue(rooms > 300, "rooms " + rooms);
	}

	@Test
	void codesAreValid() {
		long seed = SEEDS[0];
		Set<Integer> seen = new HashSet<>();
		for (Building b : buildings(seed, 4)) {
			for (int f = 0; f <= b.floors(); f++) {
				Plan p = Level11Floors.plan(seed, b, f);
				for (int[] layer : new int[][] {p.slab(), p.l1(), p.l2(), p.l3()}) {
					for (int c : layer) seen.add(c);
				}
			}
		}
		for (int c : seen) {
			if (L11.isProp(c)) assertTrue(L11.kind(c) - L11.PROP_BASE < Level11Props.all().size(), "no prop " + c);
			else assertTrue(L11.kind(c) < Mat.values().length, "no mat " + c);
		}
	}

	/** Plan cost per chunk (附件〈高樓內裝〉第五節: average ≤ 8 ms, p95 ≤ 20 ms; the world's own writes come on top). */
	@Test
	void chunksPlanFast() {
		long seed = SEEDS[0];
		// warm up
		for (int k = 0; k < 40; k++) Level11Plan.fill(seed, new BoxSink(k * 16, 0, k * 16 + 15, 15));
		Level11Layout.class.getName();
		List<Long> times = new ArrayList<>();
		for (int cx = -12; cx < 12; cx++) {
			for (int cz = -12; cz < 12; cz++) {
				long t = System.nanoTime();
				Level11Plan.fill(seed, new BoxSink(cx * 16 + 640, cz * 16, cx * 16 + 655, cz * 16 + 15));
				times.add(System.nanoTime() - t);
			}
		}
		times.sort(null);
		double avg = times.stream().mapToLong(Long::longValue).average().orElse(0) / 1e6;
		double p95 = times.get(times.size() * 95 / 100) / 1e6;
		System.out.printf("Level 11 plan: %.2f ms average, %.2f ms p95 per chunk%n", avg, p95);
		assertTrue(avg < 8 && p95 < 20, String.format("too slow: %.2f avg, %.2f p95", avg, p95));
	}

	/** B02: each way in lands on open ground outside every building, each somewhere of its own. */
	@Test
	void everyWayInLandsOnOpenGround() {
		for (long seed : SEEDS) {
			java.util.Set<String> seen = new java.util.HashSet<>();
			for (String from : new String[] {null, "3", "4", "9", "10"}) {
				int[] at = Level11Travel.spot(seed, from, 0, 0);
				Level11Plan.ColumnSink c = Level11Plan.column(seed, at[0], at[1]);
				int ground = c.at(Level11Layout.GROUND);
				assertTrue(ground != L11.AIR && !L11.isProp(ground) && L11.mat(ground) != L11.Mat.WATER,
						"from " + from + " lands on " + ground + " at " + at[0] + "," + at[1]);
				for (int y = Level11Layout.GROUND + 1; y <= Level11Layout.GROUND + 2; y++) {
					int code = c.at(y);
					assertTrue(code == L11.AIR || L11.isProp(code) && !Level11Props.of(code).solid()
							|| !L11.isProp(code) && L11.mat(code).shape == L11.Shape.PLANT,
							"from " + from + " stands in " + code + " at " + at[0] + "," + y + "," + at[1]);
				}
				for (Building b : Level11Layout.cellAt(seed, at[0], at[1]).buildings()) {
					assertFalse(b.contains(at[0], at[1]), "from " + from + " lands inside " + b);
				}
				assertTrue(seen.add(at[0] + "," + at[1]), "from " + from + " shares a landing");
			}
		}
	}
}
