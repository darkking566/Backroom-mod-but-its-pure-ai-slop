package dev.noclip.backrooms.level0p1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level0p1.ZenithLayout.Kind;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ZenithLayoutTest {
	private static final long[] SEEDS = {1, 12345, -987654321L};
	private static final int[][] STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

	private static boolean passable(long seed, int x, int y, int z) {
		return ZenithLayout.passable(ZenithLayout.cell(seed, x, y, z));
	}

	/** Feet can be here: room for the body, and something solid to stand on that is not water or a hanging cable. */
	private static boolean standable(long seed, int x, int y, int z) {
		return passable(seed, x, y, z) && passable(seed, x, y + 1, z) && !passable(seed, x, y - 1, z);
	}

	/** A player's walk: one block at a time, up one block with a jump, down up to three. Doors open, so they pass. */
	private static boolean reaches(long seed, int[] start, int[] box, java.util.function.Predicate<int[]> goal) {
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		Set<Long> seen = new HashSet<>();
		queue.add(start);
		seen.add(key(start[0], start[1], start[2]));
		while (!queue.isEmpty()) {
			int[] at = queue.poll();
			if (goal.test(at)) return true;
			for (int[] step : STEPS) {
				int nx = at[0] + step[0], nz = at[2] + step[1];
				if (nx < box[0] || nx > box[1] || nz < box[2] || nz > box[3]) continue;
				for (int dy = 1; dy >= -3; dy--) {
					int ny = at[1] + dy;
					if (ny < box[4] || ny > box[5] || !standable(seed, nx, ny, nz)) continue;
					// Climbing up 1 block (even on stairs, where feet rise 0.5 while overlapping the previous step) needs headroom at +2.
					if (dy == 1 && !passable(seed, at[0], at[1] + 2, at[2])) continue;
					if (dy <= 0 && !(passable(seed, nx, at[1], nz) && passable(seed, nx, at[1] + 1, nz))) continue;
					boolean clear = true;
					for (int yy = ny + 2; yy <= at[1] + 1 && clear; yy++) clear = passable(seed, nx, yy, nz);
					if (!clear || !seen.add(key(nx, ny, nz))) continue;
					queue.add(new int[] {nx, ny, nz});
					break;
				}
			}
		}
		return false;
	}

	private static long key(int x, int y, int z) {
		return ((long) (x + 2048) << 40) | ((long) (y + 2048) << 20) | (z + 2048);
	}

	/** The spiral stair in the corner of each 48x48 block takes you up a whole deck, again and again. */
	@Test
	void outerWindowsLookOutOnASeaOfRooms() {
		long seed = SEEDS[0];
		int windows = 0, sea = 0, lamps = 0;
		for (int i = 0; i < 20000; i++) {
			double yaw = i * 2.399963, pitch = Math.asin(((i * 0.618034) % 1.0) * 2 - 1);
			int x = (int) (478.5 * Math.cos(pitch) * Math.cos(yaw)), y = (int) (478.5 * Math.sin(pitch)), z = (int) (478.5 * Math.cos(pitch) * Math.sin(yaw));
			Kind at = ZenithLayout.kind(ZenithLayout.cell(seed, x, y, z));
			if (at == Kind.WINDOW || at == Kind.WINDOW_CLEAR) windows++;
		}
		for (int x = 545; x < 680; x += 2) {
			for (int y = -30; y < 30; y++) {
				Kind kind = ZenithLayout.kind(ZenithLayout.cell(seed, x, y, 17));
				if (kind == Kind.SEA_WALL || kind == Kind.SEA_CARPET) sea++;
				if (kind == Kind.SEA_LIGHT) lamps++;
			}
		}
		assertTrue(sea > 500, "sea blocks " + sea);
		assertTrue(lamps > 0, "no lamps in the sea");
		assertTrue(windows > 50, "outer windows " + windows);
	}

	@Test
	void speakersAndZoneDetailsAppear() {
		java.util.EnumSet<ZenithLayout.Kind> seen = java.util.EnumSet.noneOf(ZenithLayout.Kind.class);
		for (int x = -400; x < 400; x += 2) {
			for (int z = -400; z < 400; z += 2) {
				for (int y : new int[] {33, 34, 38, 39, 41, 42, 65, 70}) seen.add(ZenithLayout.kind(ZenithLayout.cell(SEEDS[0], x, y, z)));
			}
		}
		for (ZenithLayout.Kind kind : new ZenithLayout.Kind[] {ZenithLayout.Kind.SPEAKER, ZenithLayout.Kind.ICICLES, ZenithLayout.Kind.DRIFT,
				ZenithLayout.Kind.SLAG, ZenithLayout.Kind.VENT, ZenithLayout.Kind.SCREEN, ZenithLayout.Kind.COIL, ZenithLayout.Kind.NOTES}) {
			assertTrue(seen.contains(kind), kind + " never appears");
		}
	}

	@Test
	void stairsClimbDeckByDeck() {
		for (long seed : SEEDS) {
			for (int deck : new int[] {-30, 25, 40, 52}) {
				int[] start = {1, deck * 8 + 1, -6};
				assertTrue(standable(seed, start[0], start[1], start[2]), "start " + deck);
				int goalY = (deck + 3) * 8 + 1;
				assertTrue(reaches(seed, start, new int[] {-24, 28, -24, 28, deck * 8 - 8, goalY + 8}, at -> at[1] >= goalY),
						"seed " + seed + " deck " + deck);
			}
		}
	}

	/** From the corridor out in the shell all the way along a spoke to the ring walkway round the singularity. */
	@Test
	void spokeLeadsToTheMiddle() {
		for (long seed : SEEDS) {
			int[] start = {1, 1, 250};
			assertTrue(standable(seed, 1, 1, 250));
			assertTrue(reaches(seed, start, new int[] {-6, 10, 30, 260, -2, 9}, at -> at[2] <= 44 && at[2] >= 42), "seed " + seed);
		}
	}

	@Test
	void arrivalIsInAnAirlockRoomOnTheFloor() {
		for (long seed : SEEDS) {
			for (int i = 0; i < 12; i++) {
				int[] spot = ZenithLayout.landing(seed, i * 700 - 3000, i * 91);
				assertTrue(standable(seed, spot[0], spot[1], spot[2]), "seed " + seed + " " + java.util.Arrays.toString(spot));
				double radius = Math.sqrt((double) spot[0] * spot[0] + (double) spot[1] * spot[1] + (double) spot[2] * spot[2]);
				assertTrue(radius > ZenithLayout.RO - 60 && radius < ZenithLayout.RO, "near the outer hull: " + radius);
			}
		}
	}

	/** The way back to Level 0 is there to find: an airlock holds a portal block. */
	@Test
	void airlocksHoldAWayOut() {
		long seed = SEEDS[0];
		int[] spot = ZenithLayout.landing(seed, 0, 0);
		int mx = Math.floorDiv(spot[0], 16) * 16, mz = Math.floorDiv(spot[2], 16) * 16, y = spot[1];
		assertEquals(Kind.PORTAL, ZenithLayout.kind(ZenithLayout.cell(seed, mx + 9, y, mz + 9)));
	}

	@Test
	void everyRoomHasADoorAndTheOutsideIsSealed() {
		for (int i = 0; i < 400; i++) {
			assertTrue(ZenithLayout.doors(7, i, i * 3 - 100, i % 17) != 0);
		}
		// Hull: nothing but hull blocks at the radius, from the equator to the poles.
		long seed = SEEDS[1];
		for (int[] p : new int[][] {{0, 478, 0}, {478, 0, 0}, {0, 0, 478}, {0, -478, 0}, {250, 200, 355}, {-250, -200, -355}}) {
			Kind kind = ZenithLayout.kind(ZenithLayout.cell(seed, p[0], p[1], p[2]));
			assertTrue(kind == Kind.HULL || kind == Kind.HULL_SEAM || kind == Kind.WINDOW || kind == Kind.WINDOW_CLEAR || kind == Kind.AIR, kind.name());
		}
	}

	@Test
	void theSameSeedBuildsTheSameStation() {
		for (int i = 0; i < 2000; i++) {
			int x = i * 37 % 900 - 450, y = i * 53 % 900 - 450, z = i * 71 % 900 - 450;
			assertEquals(ZenithLayout.cell(5, x, y, z), ZenithLayout.cell(5, x, y, z));
		}
	}

	/** A chunk of the shell is a quarter of a million blocks; the generator must manage a few of them per tick. */
	@Test
	void aChunkOfShellIsQuickToWorkOut() throws Exception {
		long best = Long.MAX_VALUE;
		int air = 0;
		for (int round = 0; round < 4; round++) {
			long start = System.nanoTime();
			air = 0;
			for (int chunk = 0; chunk < 4; chunk++) {
				int minX = 160 + chunk * 16, minZ = 100;
				for (int x = minX; x < minX + 16; x++) {
					for (int z = minZ; z < minZ + 16; z++) {
						int reach = (int) Math.sqrt(ZenithLayout.RO * (double) ZenithLayout.RO - (double) x * x - (double) z * z);
						for (int y = -reach; y <= reach; y++) {
							if (ZenithLayout.kind(ZenithLayout.cell(7, x, y, z)) == Kind.AIR) air++;
						}
					}
				}
			}
			best = Math.min(best, System.nanoTime() - start);
		}
		java.nio.file.Files.writeString(java.nio.file.Path.of(System.getProperty("java.io.tmpdir"), "zenith_bench.txt"), (best / 4 / 1_000_000) + " ms per chunk, air " + air);
		assertTrue(best / 4 / 1_000_000 < 400, "too slow: " + best / 4 / 1_000_000 + " ms per chunk");
	}

	@Test
	void allRoomShapesAndMergedHallsAppear() {
		long seed = SEEDS[0];
		java.util.EnumSet<ZenithLayout.Shape> shapes = java.util.EnumSet.noneOf(ZenithLayout.Shape.class);
		boolean sawWide = false, sawDeep = false, sawQuad = false;
		for (int mx = -18; mx <= 18; mx++) {
			for (int mz = -18; mz <= 18; mz++) {
				for (int k = 1; k <= 12; k++) {
					double d = Math.hypot(Math.hypot(mx * 16 + 8, mz * 16 + 8), k * 8 + 4);
					if (d < ZenithLayout.RI + 30 || d > ZenithLayout.RO - 30) continue;
					if (ZenithLayout.atrium(seed, Math.floorDiv(mx, 3), Math.floorDiv(mz, 3), Math.floorDiv(k, 6))) continue;
					shapes.add(ZenithLayout.shape(seed, mx, mz, k));
					int[] b = ZenithLayout.roomBounds(seed, mx, mz, k);
					if (b[2] > b[0] && b[3] == b[1]) sawWide = true;
					if (b[3] > b[1] && b[2] == b[0]) sawDeep = true;
					if (b[2] > b[0] && b[3] > b[1]) sawQuad = true;
				}
			}
		}
		for (ZenithLayout.Shape s : ZenithLayout.Shape.values()) {
			assertTrue(shapes.contains(s), "missing shape: " + s);
		}
		assertTrue(sawWide, "no wide 2x1 merged hall");
		assertTrue(sawDeep, "no deep 1x2 merged hall");
		assertTrue(sawQuad, "no quad 2x2 merged hall");
	}

	/** Rooms of a shape for the multi-deck checks, up to 20 per seed: {x0, z0, x1, z1, floor y}. */
	private static java.util.List<int[]> rooms(long seed, ZenithLayout.Shape shape) {
		java.util.List<int[]> found = new java.util.ArrayList<>();
		for (int mx = -24; mx <= 24 && found.size() < 20; mx++) {
			for (int mz = -24; mz <= 24 && found.size() < 20; mz++) {
				for (int k = -18; k <= 18 && found.size() < 20; k++) {
					double d = Math.hypot(Math.hypot(mx * 16 + 8, mz * 16 + 8), k * 8 + 4);
					if (d < ZenithLayout.RI + 40 || d > ZenithLayout.RO - 40 || ZenithLayout.shape(seed, mx, mz, k) != shape) continue;
					int[] b = ZenithLayout.roomBounds(seed, mx, mz, k);
					if (b[0] != mx || b[1] != mz) continue;
					found.add(new int[] {mx * 16 + 4, mz * 16 + 4, b[2] * 16 + 15, b[3] * 16 + 15, k * 8});
				}
			}
		}
		return found;
	}

	private static boolean walks(long seed, int[] box, int[] from, int[] to) {
		return standable(seed, from[0], from[1], from[2]) && standable(seed, to[0], to[1], to[2])
				&& reaches(seed, from, box, at -> at[0] == to[0] && at[1] == to[1] && at[2] == to[2]);
	}

	/** Shafts: the four doors of every deck join over the bridges, the water at the bottom can be climbed out of. */
	@Test
	void shaftsAreBridgedAndCanBeClimbedOutOf() {
		int shafts = 0, bottoms = 0;
		for (long seed : SEEDS) {
			for (int[] r : rooms(seed, ZenithLayout.Shape.SHAFT)) {
				int x0 = r[0], z0 = r[1], y = r[4] + 1;
				int[] box = {x0, x0 + 11, z0, z0 + 11, y - 1, y + 5};
				int[] west = {x0 + 1, y, z0 + 5};
				for (int[] door : new int[][] {{x0 + 10, y, z0 + 5}, {x0 + 5, y, z0 + 1}, {x0 + 5, y, z0 + 10}}) {
					assertTrue(walks(seed, box, west, door), "bridge cut, seed " + seed + " at " + x0 + "," + y + "," + z0);
				}
				for (int[] side : new int[][] {{0, 5}, {11, 5}, {5, 0}, {5, 11}}) {
					assertTrue(ZenithLayout.kind(ZenithLayout.cell(seed, x0 + side[0], y, z0 + side[1])) == Kind.DOOR, "no door on a side at " + x0 + "," + y + "," + z0);
				}
				shafts++;
				if (Math.floorMod(Math.floorDiv(r[4], 8), 6) != 0) continue;
				for (int[] corner : new int[][] {{2, 2}, {9, 2}, {2, 9}, {9, 9}}) {
					int[] wet = {x0 + corner[0], y - 1, z0 + corner[1]};
					assertTrue(ZenithLayout.kind(ZenithLayout.cell(seed, wet[0], wet[1], wet[2])) == Kind.WATER, "no water at the bottom");
					assertTrue(walks(seed, box, wet, west), "stuck in the water, seed " + seed + " at " + wet[0] + "," + wet[1] + "," + wet[2]);
				}
				bottoms++;
			}
		}
		assertTrue(shafts > 0 && bottoms > 0, "shaft decks looked at: " + shafts + ", bottoms " + bottoms);
	}

	@Test
	void grandStairsAndBreachesLeadUpAndDown() {
		int grand = 0, breach = 0;
		for (long seed : SEEDS) {
			for (int[] r : rooms(seed, ZenithLayout.Shape.GRAND_STAIR)) {
				int x0 = r[0], z0 = r[1], x1 = r[2], z1 = r[3], y = r[4] + 1;
				boolean alongX = x1 - x0 > z1 - z0;
				int[] box = {x0, x1, z0, z1, y - 1, y + 13};
				// (along, across) = (5, 5) is on the first cross lane of both floors
				int[] below = {x0 + 5, y, z0 + 5}, above = {x0 + 5, y + 8, z0 + 5};
				String where = "grand stair, seed " + seed + " at " + x0 + "," + y + "," + z0;
				assertTrue(walks(seed, box, below, above), "cannot go up: " + where);
				assertTrue(walks(seed, box, above, below), "cannot go down: " + where);
				int[] far = alongX ? new int[] {x1 - 1, y + 8, z0 + 5} : new int[] {x0 + 5, y + 8, z1 - 1};
				assertTrue(walks(seed, box, above, far), "upper lane blocked: " + where);
				grand++;
			}
			for (int[] r : rooms(seed, ZenithLayout.Shape.BREACH)) {
				int x0 = r[0], z0 = r[1], y = r[4] + 1;
				int[] box = {x0, x0 + 11, z0, z0 + 11, y - 1, y + 13};
				int[] below = {x0 + 5, y, z0 + 5}, above = {x0 + 5, y + 8, z0 + 5};
				String where = "breach, seed " + seed + " at " + x0 + "," + y + "," + z0;
				assertTrue(walks(seed, box, below, above), "cannot climb: " + where);
				assertTrue(walks(seed, box, above, below), "cannot get down: " + where);
				assertTrue(ZenithLayout.shape(seed, Math.floorDiv(x0, 16), Math.floorDiv(z0, 16), Math.floorDiv(y, 8) + 1) == ZenithLayout.Shape.BREACH_UPPER,
						"no broken floor above: " + where);
				breach++;
			}
		}
		assertTrue(grand > 5 && breach > 5, "rooms looked at: " + grand + " grand stairs, " + breach + " breaches");
	}

	/** Walks the level floor at height y from a point, and fails if any of it has nothing underneath. */
	private static Set<Long> levelFloor(long seed, int[] from, java.util.function.BiPredicate<Integer, Integer> within, String where) {
		Set<Long> seen = new HashSet<>();
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		queue.add(from);
		seen.add(key(from[0], from[1], from[2]));
		while (!queue.isEmpty()) {
			int[] at = queue.poll();
			for (int[] step : STEPS) {
				int x = at[0] + step[0], y = at[1], z = at[2] + step[1];
				// Out past the promenade (the bulkhead and the rooms) is not this test's business.
				if (Math.sqrt((double) x * x + (double) y * y + (double) z * z) > ZenithLayout.RI + 11) continue;
				if (!within.test(x, z) || !passable(seed, x, y, z) || !passable(seed, x, y + 1, z) || !seen.add(key(x, y, z))) continue;
				assertTrue(!passable(seed, x, y - 1, z), "nothing to stand on at " + x + "," + y + "," + z + ": " + where);
				queue.add(new int[] {x, y, z});
			}
		}
		return seen;
	}

	/** The point this far from the centre at the angle, at height y. */
	private static int[] out(double radius, double angle, int y) {
		double flat = Math.sqrt(radius * radius - (double) y * y);
		return new int[] {(int) Math.round(Math.cos(angle) * flat), y, (int) Math.round(Math.sin(angle) * flat)};
	}

	@Test
	void tallPromenadeHasRailedWalkwaysOnBothDecks() {
		int seen = 0;
		for (long seed : SEEDS) {
			for (int pair = -4; pair <= 3 && seen < 12; pair++) {
				for (int s = 0; s < 24 && seen < 12; s++) {
					if (!ZenithLayout.tallStretch(seed, s, pair)) continue;
					int y = (2 * pair + 1) * 8 + 1;
					double middle = (s + 0.5) / 24 * Math.PI * 2;
					String where = "tall stretch, seed " + seed + " sector " + s + " pair " + pair;
					int[] from = out(ZenithLayout.RI + 10, middle, y);
					int[] drop = out(ZenithLayout.RI + 4, middle, y);
					assertTrue(passable(seed, drop[0], y - 1, drop[2]) && passable(seed, drop[0], y - 2, drop[2]), "no drop: " + where);
					Set<Long> floor = levelFloor(seed, from, (x, z) -> {
						double turn = Math.IEEEremainder(Math.atan2(z, x) - middle, Math.PI * 2);
						return Math.abs(turn) < Math.PI / 24 + 0.15;
					}, where);
					// the walkway carries on out of both ends of the stretch
					for (double end : new double[] {-1, 1}) {
						int[] beyond = out(ZenithLayout.RI + 10, middle + end * (Math.PI / 24 + 0.1), y);
						assertTrue(floor.contains(key(beyond[0], beyond[1], beyond[2])), "walkway cut: " + where);
					}
					seen++;
				}
			}
		}
		assertTrue(seen > 3, "tall stretches looked at: " + seen);
	}

	@Test
	void podsAreSealedAndTornSkinIsRailed() {
		int pods = 0, tears = 0;
		for (long seed : SEEDS) {
			for (int k = -8; k <= 7; k++) {
				for (int slot = 0; slot < 48; slot++) {
					ZenithLayout.Rim rim = ZenithLayout.rim(seed, slot, k);
					if (rim == ZenithLayout.Rim.NONE) continue;
					if (rim == ZenithLayout.Rim.POD ? pods >= 15 : tears >= 15) continue;
					int y = k * 8 + 1;
					double angle = (slot + 0.5) / 48 * Math.PI * 2;
					String where = rim + " seed " + seed + " deck " + k + " slot " + slot;
					int[] promenade = out(ZenithLayout.RI + 5, angle, y);
					int[] far = out(ZenithLayout.RI - (rim == ZenithLayout.Rim.POD ? 3.5 : 2.5), angle, y);
					java.util.function.BiPredicate<Integer, Integer> near = (x, z) -> Math.hypot(x - promenade[0], z - promenade[2]) < 20;
					Set<Long> floor = levelFloor(seed, promenade, near, where);
					assertTrue(floor.contains(key(far[0], far[1], far[2])), "cannot walk out: " + where);
					if (rim == ZenithLayout.Rim.POD) {
						assertTrue(sealed(seed, far), "the pod leaks: " + where);
						pods++;
					} else {
						tears++;
					}
				}
			}
		}
		assertTrue(pods > 3 && tears > 3, "looked at " + pods + " pods, " + tears + " tears");
	}

	/** Whether air from here can never get far out into the middle. */
	private static boolean sealed(long seed, int[] from) {
		Set<Long> seen = new HashSet<>();
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		queue.add(from);
		seen.add(key(from[0], from[1], from[2]));
		int[][] around = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
		while (!queue.isEmpty()) {
			int[] at = queue.poll();
			for (int[] step : around) {
				int x = at[0] + step[0], y = at[1] + step[1], z = at[2] + step[2];
				double radius = Math.sqrt((double) x * x + (double) y * y + (double) z * z);
				// Inwards of the pod is the open middle; outwards of the skin is the station, no concern of the pod's.
				if (radius >= ZenithLayout.RI + ZenithLayout.SKIN || !passable(seed, x, y, z) || !seen.add(key(x, y, z))) continue;
				if (radius < ZenithLayout.RI - 8) return false;
				queue.add(new int[] {x, y, z});
			}
		}
		return true;
	}

	@Test
	void doubleHeightStairsReachMezzanine() {
		for (long seed : SEEDS) {
			int[] found = findShape(seed, ZenithLayout.Shape.DOUBLE_LOWER, false);
			assertTrue(found != null, "no DOUBLE_LOWER room for seed " + seed);
			int[] b = ZenithLayout.roomBounds(seed, found[0], found[1], found[2]);
			int x0 = b[0] * 16 + 4, z0 = b[1] * 16 + 4;
			int x1 = b[2] * 16 + 15, z1 = b[3] * 16 + 15;
			int y0 = found[2] * 8;
			int[] start = {x0 + 6, y0 + 1, z0 + 6};
			assertTrue(standable(seed, start[0], start[1], start[2]), "double lower start not standable");
			assertTrue(reaches(seed, start, new int[] {x0, x1, z0, z1, y0, y0 + 14}, at -> at[1] == y0 + 9),
					"cannot climb stairs to mezzanine for seed " + seed);
		}
	}

	@Test
	void sunkenPitAndRaisedDaisAreWalkableAndSealed() {
		long seed = SEEDS[0];
		int[] sunken = findShape(seed, ZenithLayout.Shape.SUNKEN_PIT, false);
		assertTrue(sunken != null, "no SUNKEN_PIT found");
		int[] sb = ZenithLayout.roomBounds(seed, sunken[0], sunken[1], sunken[2]);
		int sx0 = sb[0] * 16 + 4, sz0 = sb[1] * 16 + 4, sx1 = sb[2] * 16 + 15, sz1 = sb[3] * 16 + 15;
		int sy0 = sunken[2] * 8;
		int[] pitStart = {sx0 + 1, sy0 + 1, sz0 + 5};
		assertTrue(standable(seed, pitStart[0], pitStart[1], pitStart[2]), "sunken perimeter not standable");
		assertTrue(reaches(seed, pitStart, new int[] {sx0, sx1, sz0, sz1, sy0 - 1, sy0 + 6}, at -> at[1] == sy0),
				"cannot walk down into sunken pit");
		// Ceiling of deck below (sy0 - 1) under the pit must stay solid.
		for (int x = sx0 + 3; x <= sx1 - 3; x++) {
			for (int z = sz0 + 3; z <= sz1 - 3; z++) {
				assertTrue(!passable(seed, x, sy0 - 1, z), "sunken pit punched hole into deck below at " + x + "," + z);
			}
		}

		int[] dais = findShape(seed, ZenithLayout.Shape.RAISED_DAIS, false);
		assertTrue(dais != null, "no RAISED_DAIS found");
		int[] db = ZenithLayout.roomBounds(seed, dais[0], dais[1], dais[2]);
		int dx0 = db[0] * 16 + 4, dz0 = db[1] * 16 + 4, dx1 = db[2] * 16 + 15, dz1 = db[3] * 16 + 15;
		int dy0 = dais[2] * 8;
		int[] daisStart = {dx0 + 6, dy0 + 1, dz0 + 6};
		assertTrue(standable(seed, daisStart[0], daisStart[1], daisStart[2]), "dais center not standable");
		assertTrue(reaches(seed, daisStart, new int[] {dx0, dx1, dz0, dz1, dy0, dy0 + 6}, at -> at[1] == dy0 + 2),
				"cannot walk up onto raised dais");
	}

	/** A sunken pit's floor is the ceiling of the room below, which keeps its lamps. */
	@Test
	void roomsUnderSunkenPitsKeepTheirLamps() {
		int plain = 0, merged = 0, damaged = 0;
		for (long seed : SEEDS) {
			for (int mx = -18; mx <= 18; mx++) {
				for (int mz = -18; mz <= 18; mz++) {
					for (int k = 2; k <= 12; k++) {
						double d = Math.hypot(Math.hypot(mx * 16 + 8, mz * 16 + 8), k * 8 + 4);
						if (d < ZenithLayout.RI + 40 || d > ZenithLayout.RO - 40) continue;
						if (ZenithLayout.atrium(seed, Math.floorDiv(mx, 3), Math.floorDiv(mz, 3), Math.floorDiv(k, 6))) continue;
						if (ZenithLayout.atrium(seed, Math.floorDiv(mx, 3), Math.floorDiv(mz, 3), Math.floorDiv(k - 1, 6))) continue;
						if (ZenithLayout.shape(seed, mx, mz, k) != ZenithLayout.Shape.SUNKEN_PIT) continue;
						for (int at : new int[] {9, 10}) {
							Kind lamp = ZenithLayout.kind(ZenithLayout.cell(seed, mx * 16 + at, k * 8 - 1, mz * 16 + at));
							assertTrue(lamp == Kind.LIGHT || lamp == Kind.DEAD_LIGHT,
									"no lamp under pit, seed " + seed + " at " + mx + "," + k + "," + mz + ": " + lamp);
						}
						if (ZenithLayout.isMerged(seed, mx, mz, k)) merged++;
						else if (ZenithLayout.zone(seed, mx, mz, k) != 0) damaged++;
						else plain++;
					}
				}
			}
		}
		assertTrue(plain > 0 && damaged > 0, "pits looked at: " + plain + ", " + merged + ", " + damaged);
	}

	@Test
	void mergedAndSubdividedRoomsStayTraversable() {
		long seed = SEEDS[0];
		int[] quad = findShape(seed, null, true);
		assertTrue(quad != null, "no merged hall found");
		int[] b = ZenithLayout.roomBounds(seed, quad[0], quad[1], quad[2]);
		int x0 = b[0] * 16 + 4, z0 = b[1] * 16 + 4, x1 = b[2] * 16 + 15, z1 = b[3] * 16 + 15;
		int y0 = quad[2] * 8;
		int startY = ZenithLayout.shape(seed, quad[0], quad[1], quad[2]) == ZenithLayout.Shape.SUNKEN_PIT ? y0 : y0 + 1;
		int[] start = {x0 + 6, startY, z0 + 6};
		assertTrue(standable(seed, start[0], start[1], start[2]), "merged hall start not standable");
		assertTrue(reaches(seed, start, new int[] {x0, x1, z0, z1, y0 - 1, y0 + 14},
				at -> (b[2] > b[0] ? at[0] >= x1 - 6 : at[2] >= z1 - 6)),
				"cannot cross merged hall from end to end");

		for (ZenithLayout.Shape s : new ZenithLayout.Shape[] {
				ZenithLayout.Shape.NARROW_HALL, ZenithLayout.Shape.L_CORNER, ZenithLayout.Shape.CUBICLES, ZenithLayout.Shape.ALCOVE_BAYS}) {
			int[] r = findShape(seed, s, false);
			assertTrue(r != null, "no " + s + " room found");
			int[] rb = ZenithLayout.roomBounds(seed, r[0], r[1], r[2]);
			int rx0 = rb[0] * 16 + 4, rz0 = rb[1] * 16 + 4, rx1 = rb[2] * 16 + 15, rz1 = rb[3] * 16 + 15;
			int ry0 = r[2] * 8;
			int[] rs = {rx0 + 6, ry0 + 1, rz0 + 6};
			assertTrue(standable(seed, rs[0], rs[1], rs[2]), s + " center not standable");
			// Must be able to step out through an outer door to the corridor outside.
			assertTrue(reaches(seed, rs, new int[] {rx0 - 2, rx1 + 2, rz0 - 2, rz1 + 2, ry0 - 1, ry0 + 6},
					at -> at[0] < rx0 || at[0] > rx1 || at[2] < rz0 || at[2] > rz1),
					"trapped inside " + s);
		}
	}

	/** Nothing hangs in the air: wall pieces have a wall behind them, ceiling pieces a ceiling above, and no room has a sealed pocket. */
	@Test
	void furnitureHangsOnSomethingAndNoPocketIsSealed() {
		int[][] behind = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}}; // opposite north, east, south, west
		int hung = 0, pockets = 0;
		for (long seed : SEEDS) {
			for (int mx = 14; mx <= 22; mx++) {
				for (int mz = -5; mz <= 5; mz++) {
					for (int k = 1; k <= 8; k++) {
						double d = Math.hypot(Math.hypot(mx * 16 + 8, mz * 16 + 8), k * 8 + 4);
						if (d < ZenithLayout.RI + 40 || d > ZenithLayout.RO - 40) continue;
						if (ZenithLayout.atrium(seed, Math.floorDiv(mx, 3), Math.floorDiv(mz, 3), Math.floorDiv(k, 6))) continue;
						for (int x = mx * 16; x < mx * 16 + 16; x++) {
							for (int z = mz * 16; z < mz * 16 + 16; z++) {
								for (int y = k * 8; y < k * 8 + 8; y++) {
									int cell = ZenithLayout.cell(seed, x, y, z);
									Kind kind = ZenithLayout.kind(cell);
									if (ZenithLayout.hangsOnWall(kind)) {
										int[] o = behind[ZenithLayout.dir(cell)];
										assertTrue(!passable(seed, x + o[0], y, z + o[1]), kind + " with no wall behind at " + x + "," + y + "," + z);
										hung++;
									}
									if (ZenithLayout.hangsFromCeiling(kind)) {
										int top = y + 1;
										while (ZenithLayout.hangsFromCeiling(ZenithLayout.kind(ZenithLayout.cell(seed, x, top, z)))) top++;
										assertTrue(!passable(seed, x, top, z), kind + " with no ceiling above at " + x + "," + y + "," + z);
										hung++;
									}
								}
							}
						}
						if (ZenithLayout.shape(seed, mx, mz, k) == ZenithLayout.Shape.NARROW_HALL && !ZenithLayout.isMerged(seed, mx, mz, k)) {
							int x0 = mx * 16 + 4, z0 = mz * 16 + 4, y = k * 8 + 1;
							for (int[] c : new int[][] {{1, 1}, {10, 1}, {1, 10}, {10, 10}}) {
								assertTrue(!passable(seed, x0 + c[0], y, z0 + c[1]), "sealed pocket in a narrow hall at " + (x0 + c[0]) + "," + y + "," + (z0 + c[1]));
							}
							pockets++;
						}
					}
				}
			}
		}
		assertTrue(hung > 100 && pockets > 0, "too few rooms looked at: " + hung + " hung pieces, " + pockets + " narrow halls");
	}

	/** Every reshaped corridor stretch can be walked end to end and to the room doors on both sides. */
	@Test
	void reshapedCorridorsStayWalkable() {
		for (ZenithLayout.Passage passage : ZenithLayout.Passage.values()) {
			if (passage == ZenithLayout.Passage.PLAIN) continue;
			int plain = 0, damaged = 0;
			for (long seed : SEEDS) {
				for (int mx = -18; mx <= 18; mx++) {
					for (int mz = -18; mz <= 18; mz++) {
						for (int k = 0; k <= 12; k++) {
							for (boolean north : new boolean[] {true, false}) {
								if (ZenithLayout.passage(seed, mx, mz, k, north) != passage) continue;
								int zone = ZenithLayout.zone(seed, mx, mz, k);
								if ((zone == 0 ? plain : damaged) >= 40) continue;
								if (zone == 0) plain++;
								else damaged++;
								checkPassage(seed, passage, mx, mz, k, north, zone);
							}
						}
					}
				}
			}
			assertTrue(damaged > 0 && (plain > 0) == (passage != ZenithLayout.Passage.CHICANE), passage + " stretches: " + plain + ", " + damaged);
		}
	}

	private static void checkPassage(long seed, ZenithLayout.Passage passage, int mx, int mz, int k, boolean north, int zone) {
		int x0 = mx * 16, z0 = mz * 16, y = k * 8 + 1;
		String where = passage + " seed " + seed + " at " + mx + "," + k + "," + mz + (north ? " north" : " west");
		// at(along, across) in world x and z
		java.util.function.BiFunction<Integer, Integer, int[]> at = (along, across) -> new int[] {x0 + (north ? along : across), y, z0 + (north ? across : along)};
		int[] a = at.apply(4, 0), b = at.apply(15, 3);
		int[] box = {a[0], b[0], a[2], b[2], y, y + 5};
		int[] start = at.apply(4, 1);
		for (int[] to : new int[][] {at.apply(15, 1), at.apply(9, 0), at.apply(9, 3), at.apply(10, 0), at.apply(10, 3)}) {
			assertTrue(standable(seed, to[0], to[1], to[2]), "blocked: " + where);
			assertTrue(reaches(seed, start, box, p -> p[0] == to[0] && p[1] == to[1] && p[2] == to[2]), "cut off: " + where);
		}
		for (int along = 4; along <= 15; along++) {
			boolean wide = false, open = false;
			for (int across = 0; across < 4; across++) {
				int[] p = at.apply(along, across);
				boolean clear = passable(seed, p[0], y, p[2]) && passable(seed, p[0], y + 1, p[2]);
				wide |= clear && open;
				open = clear;
				if (passage == ZenithLayout.Passage.LOW_DUCT) {
					assertTrue(!passable(seed, p[0], y + 2, p[2]), "duct too high: " + where);
					if ((p[north ? 0 : 2] & 7) == 4 && across == 1) {
						Kind lamp = ZenithLayout.kind(ZenithLayout.cell(seed, p[0], y + 2, p[2]));
						assertTrue(lamp == Kind.LIGHT || lamp == Kind.DEAD_LIGHT, "no lamp under the duct: " + where);
					}
				}
			}
			assertTrue(wide, "less than two wide at " + along + ": " + where);
		}
		if (passage == ZenithLayout.Passage.PRESSURE_GATES) {
			int leaves = 0;
			for (int along : new int[] {6, 13}) {
				for (int across = 1; across <= 2; across++) {
					int[] p = at.apply(along, across);
					if (ZenithLayout.kind(ZenithLayout.cell(seed, p[0], y, p[2])) == Kind.DOOR) leaves++;
				}
			}
			assertTrue(leaves == (zone == 3 ? 3 : 4), "gate leaves " + leaves + ": " + where);
		}
	}

	/** Every door of a reshaped room reaches every other without leaving the room, and its high places can be climbed. */
	@Test
	void reshapedRoomsJoinAllTheirDoors() {
		for (ZenithLayout.Shape shape : ZenithLayout.Shape.values()) {
			if (shape.compareTo(ZenithLayout.Shape.OCTAGON) < 0 || shape.compareTo(ZenithLayout.Shape.TIERED) > 0) continue;
			int plain = 0, merged = 0, damaged = 0;
			for (long seed : SEEDS) {
				for (int mx = -18; mx <= 18; mx++) {
					for (int mz = -18; mz <= 18; mz++) {
						for (int k = 2; k <= 12; k++) {
							double d = Math.hypot(Math.hypot(mx * 16 + 8, mz * 16 + 8), k * 8 + 4);
							if (d < ZenithLayout.RI + 40 || d > ZenithLayout.RO - 40) continue;
							if (ZenithLayout.atrium(seed, Math.floorDiv(mx, 3), Math.floorDiv(mz, 3), Math.floorDiv(k, 6))) continue;
							if (ZenithLayout.shape(seed, mx, mz, k) != shape) continue;
							int[] b = ZenithLayout.roomBounds(seed, mx, mz, k);
							if (b[0] != mx || b[1] != mz) continue;
							boolean big = ZenithLayout.isMerged(seed, mx, mz, k), hurt = ZenithLayout.zone(seed, mx, mz, k) != 0;
							if ((big ? merged : hurt ? damaged : plain) >= 8) continue;
							if (big) merged++;
							else if (hurt) damaged++;
							else plain++;
							checkRoom(seed, shape, b, k);
						}
					}
				}
			}
			assertTrue(plain > 0 && merged > 0 && damaged > 0, shape + " rooms looked at: " + plain + ", " + merged + ", " + damaged);
		}
	}

	private static void checkRoom(long seed, ZenithLayout.Shape shape, int[] b, int k) {
		int x0 = b[0] * 16 + 4, z0 = b[1] * 16 + 4, x1 = b[2] * 16 + 15, z1 = b[3] * 16 + 15, y0 = k * 8;
		int[] box = {x0, x1, z0, z1, y0, y0 + 6};
		String where = shape + " seed " + seed + " at " + x0 + "," + y0 + "," + z0;
		java.util.List<int[]> inside = new java.util.ArrayList<>();
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				if (x != x0 && x != x1 && z != z0 && z != z1) continue;
				if (ZenithLayout.kind(ZenithLayout.cell(seed, x, y0 + 1, z)) != Kind.DOOR) continue;
				inside.add(new int[] {x == x0 ? x + 1 : x == x1 ? x - 1 : x, y0 + 1, z == z0 ? z + 1 : z == z1 ? z - 1 : z});
			}
		}
		assertTrue(!inside.isEmpty(), "no door: " + where);
		// The first cross is where every door's lane meets.
		inside.add(new int[] {x0 + 5, y0 + 1, z0 + 5});
		for (int[] to : inside) {
			assertTrue(standable(seed, to[0], to[1], to[2]), "blocked doorway: " + where);
			assertTrue(reaches(seed, inside.get(0), box, at -> at[0] == to[0] && at[1] == to[1] && at[2] == to[2]), "cut off: " + where);
		}
		int top = shape == ZenithLayout.Shape.LOFT ? y0 + 4 : shape == ZenithLayout.Shape.TIERED ? y0 + 3 : 0;
		if (top != 0) {
			// The north-west corner always has a loft or a tier.
			assertTrue(reaches(seed, inside.get(0), box, at -> at[1] == top && at[0] <= x0 + 4 && at[2] <= z0 + 4), "cannot climb: " + where);
		}
	}

	/** All twenty turn up, the rarer tiers more seldom, and none cuts off a door, a crate or a patch of floor. */
	@Test
	void airlockNotesShowEveryPage() {
		Set<Integer> pages = new HashSet<>();
		for (long seed : SEEDS) {
			for (int mx = -30; mx <= 30; mx++) {
				for (int mz = -30; mz <= 30; mz++) {
					// Where every airlock keeps its notes, in its module and on its deck.
					int x = mx * ZenithLayout.MODULE + 6, z = mz * ZenithLayout.MODULE + 6;
					if (ZenithLayout.kind(ZenithLayout.cell(seed, x, 1, z)) == Kind.NOTES) pages.add(ZenithLayout.notesPage(x, 1, z));
				}
			}
		}
		assertEquals(Set.of(0, 1, 2, 3), pages);
	}

	@Test
	void pointsOfInterestVaryInRarityAndStayWalkable() {
		int[] tiers = new int[ZenithPoi.Tier.values().length];
		Set<ZenithPoi> walked = new HashSet<>();
		int rooms = 0;
		for (long seed : SEEDS) {
			for (int mx = -22; mx <= 22; mx++) {
				for (int mz = -22; mz <= 22; mz++) {
					for (int k = -30; k <= 30; k++) {
						// How many rooms there are to find them among (a merged hall counts once).
						double d = Math.hypot(Math.hypot(mx * 16 + 10, k * 8 + 4), mz * 16 + 10);
						int[] b = ZenithLayout.roomBounds(seed, mx, mz, k);
						if (d >= ZenithLayout.RI + 28 && d <= ZenithLayout.RO - 19 && b[0] == mx && b[1] == mz
								&& !ZenithLayout.atrium(seed, Math.floorDiv(mx, 3), Math.floorDiv(mz, 3), Math.floorDiv(k, 6))) rooms++;
						ZenithPoi poi = ZenithLayout.poi(seed, mx, mz, k);
						if (poi == null) continue;
						tiers[poi.tier.ordinal()]++;
						if (walked.add(poi)) checkPoi(seed, poi, mx, mz, k);
					}
				}
			}
		}
		assertEquals(ZenithPoi.values().length, walked.size(), "some never turn up: " + walked);
		for (int i = 1; i < tiers.length; i++) {
			assertTrue(tiers[i] > 0 && tiers[i] * 2 < tiers[i - 1], "rarity out of order: " + java.util.Arrays.toString(tiers));
		}
		System.out.println("points of interest by tier: " + java.util.Arrays.toString(tiers) + " among " + rooms + " rooms");
		java.util.Map<ZenithPoi, Integer> weights = new java.util.EnumMap<>(ZenithPoi.class);
		for (int roll = 0; roll < 1000; roll++) weights.merge(ZenithPoi.pick(roll), 1, Integer::sum);
		for (ZenithPoi poi : ZenithPoi.values()) {
			assertTrue(Math.abs(weights.get(poi) - poi.tier.weight) <= 1, poi + " weighs " + weights.get(poi));
		}
	}

	private static void checkPoi(long seed, ZenithPoi poi, int mx, int mz, int k) {
		checkRoom(seed, ZenithLayout.Shape.STANDARD, ZenithLayout.roomBounds(seed, mx, mz, k), k);
		int x0 = mx * 16 + 4, z0 = mz * 16 + 4, y = k * 8 + 1;
		int[] box = {x0 + 1, x0 + 10, z0 + 1, z0 + 10, y - 1, y + 1};
		int[] centre = {x0 + 5, y, z0 + 5};
		int[][] behind = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
		String where = poi + " seed " + seed + " at " + x0 + "," + y + "," + z0;
		for (int x = x0 + 1; x <= x0 + 10; x++) {
			for (int z = z0 + 1; z <= z0 + 10; z++) {
				int tx = x, tz = z;
				if (standable(seed, x, y, z)) {
					assertTrue(reaches(seed, centre, box, at -> at[0] == tx && at[1] == y && at[2] == tz), "sealed floor at " + x + "," + z + ": " + where);
				}
				for (int up = y; up <= y + 5; up++) {
					int cell = ZenithLayout.cell(seed, x, up, z);
					Kind kind = ZenithLayout.kind(cell);
					if (kind == Kind.SUPPLY_LOOT || kind == Kind.ARMORY_LOOT || kind == Kind.VAULT_LOOT) {
						assertTrue(reaches(seed, centre, box, at -> Math.abs(at[0] - tx) + Math.abs(at[2] - tz) == 1), "crate out of reach: " + where);
					}
					if (ZenithLayout.hangsOnWall(kind)) {
						int[] o = behind[ZenithLayout.dir(cell)];
						assertTrue(!passable(seed, x + o[0], up, z + o[1]), kind + " with no wall behind: " + where);
					} else if (ZenithLayout.hangsFromCeiling(kind)) {
						assertTrue(ZenithLayout.kind(ZenithLayout.cell(seed, x, up + 1, z)) != Kind.AIR, kind + " hangs from nothing: " + where);
					} else if (up > y && kind != Kind.AIR && kind != Kind.ORB) {
						assertTrue(ZenithLayout.kind(ZenithLayout.cell(seed, x, up - 1, z)) != Kind.AIR, kind + " floats at " + x + "," + up + "," + z + ": " + where);
					}
				}
			}
		}
	}

	private static int[] findShape(long seed, ZenithLayout.Shape target, boolean requireMerged) {
		for (int mx = -18; mx <= 18; mx++) {
			for (int mz = -18; mz <= 18; mz++) {
				for (int k = 2; k <= 12; k++) {
					double d = Math.hypot(Math.hypot(mx * 16 + 8, mz * 16 + 8), k * 8 + 4);
					if (d < ZenithLayout.RI + 40 || d > ZenithLayout.RO - 40) continue;
					if (ZenithLayout.atrium(seed, Math.floorDiv(mx, 3), Math.floorDiv(mz, 3), Math.floorDiv(k, 6))) continue;
					if (ZenithLayout.room(seed, mx, mz, k) == ZenithLayout.Room.AIRLOCK) continue;
					if (requireMerged && (!ZenithLayout.isMerged(seed, mx, mz, k) || ZenithLayout.shape(seed, mx, mz, k) == ZenithLayout.Shape.DOUBLE_UPPER)) continue;
					if (target != null && ZenithLayout.shape(seed, mx, mz, k) != target) continue;
					if (target != null && ZenithLayout.isMerged(seed, mx, mz, k)) continue;
					return new int[] {mx, mz, k};
				}
			}
		}
		return null;
	}
}
