package dev.noclip.backrooms.level2;

import static dev.noclip.backrooms.level2.Level2Plan.CELL;
import static dev.noclip.backrooms.level2.Level2Plan.N;
import static dev.noclip.backrooms.level2.Level2Plan.SIZE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

class Level2PoiPlanTest {
	private static final long[] SEEDS = {1L, 42L, -7L, 20261130L};

	@Test
	void sameSeedSameSpotsAndEveryKindTurnsUp() {
		Map<Level2PoiPlan.Poi, Integer> seen = new EnumMap<>(Level2PoiPlan.Poi.class);
		int regions = 0, common = 0, uncommon = 0, rare = 0, veryRare = 0;
		for (long seed : SEEDS) {
			for (int rx = -6; rx < 6; rx++) {
				for (int rz = -6; rz < 6; rz++) {
					Level2PoiPlan plan = Level2PoiPlan.of(seed, rx, rz);
					long here = plan.sites.stream().filter(site -> site.poi().common()).count();
					long rareHere = plan.sites.stream().filter(site -> site.poi().rare()).count();
					long veryRareHere = plan.sites.stream().filter(site -> site.poi().veryRare()).count();
					long uncommonHere = plan.sites.size() - here - rareHere - veryRareHere;
					assertTrue(here <= 3 && uncommonHere <= 1 && rareHere <= 1 && veryRareHere <= 1, plan.sites.toString());
					veryRare += (int) veryRareHere;
					assertTrue(plan.sites.stream().filter(site -> site.poi().place == Level2PoiPlan.Place.ROOM).count() <= 1,
							plan.sites.toString());
					for (Level2PoiPlan.Site site : plan.sites) seen.merge(site.poi(), 1, Integer::sum);
					assertEquals(plan.sites.size(), new HashSet<>(plan.sites.stream().map(Level2PoiPlan.Site::cell).toList()).size());
					regions++;
					common += (int) here;
					uncommon += (int) uncommonHere;
					rare += (int) rareHere;
				}
			}
		}
		System.out.println("Level 2 POIs over " + regions + " regions: " + seen);
		// Each very rare one should turn up in something like one region in twenty-five.
		for (Level2PoiPlan.Poi poi : Level2PoiPlan.Poi.values()) {
			if (!poi.veryRare()) continue;
			int count = seen.getOrDefault(poi, 0);
			assertTrue(count >= regions * 2 / 100 && count <= regions * 7 / 100, poi + " " + count + " in " + regions + " regions");
		}
		assertEquals(Level2PoiPlan.Poi.values().length, seen.size(), seen.toString());
		assertTrue(common >= regions * 18 / 10, common + " common ones in " + regions + " regions");
		assertTrue(uncommon >= regions * 8 / 10, uncommon + " uncommon ones in " + regions + " regions");
		assertTrue(rare >= regions * 25 / 100 && rare <= regions * 45 / 100, rare + " rare ones in " + regions + " regions");
		Level2PoiPlan once = Level2PoiPlan.of(42L, 0, 0);
		for (int i = 0; i < 600; i++) Level2PoiPlan.of(42L, i, 99);
		assertEquals(once.sites, Level2PoiPlan.of(42L, 0, 0).sites);
	}

	/** Only free cells; a way past is always left; each thing stands where its column says it does. */
	@Test
	void nothingIsBlockedOrCovered() {
		for (long seed : SEEDS) {
			for (int rx = -4; rx < 4; rx++) {
				for (int rz = -4; rz < 4; rz++) {
					Level2Plan plan = Level2Plan.of(seed, rx, rz);
					for (Level2PoiPlan.Site site : Level2PoiPlan.of(seed, rx, rz).sites) {
						String at = site + " seed " + seed + " region " + rx + "," + rz;
						if (site.poi().place == Level2PoiPlan.Place.ROOM) checkRoom(seed, plan, rx, rz, site, at);
						else checkCell(seed, plan, rx, rz, site, at);
					}
				}
			}
		}
	}

	/** Nothing is spawned in the old terminus. */
	@Test
	void theTerminusIsQuiet() {
		int checked = 0;
		for (long seed : SEEDS) {
			for (int rx = -6; rx < 6; rx++) {
				for (int rz = -6; rz < 6; rz++) {
					for (Level2PoiPlan.Site site : Level2PoiPlan.of(seed, rx, rz).sites) {
						if (site.poi() != Level2PoiPlan.Poi.TRAM_TERMINUS) continue;
						assertTrue(Level2Layout.noSpawn(seed, rx * SIZE + site.cell() % N * CELL + 7, rz * SIZE + site.cell() / N * CELL + 7),
								site.toString());
						checked++;
					}
				}
			}
		}
		assertTrue(checked > 0);
	}

	/** The burnt-out battery's circuit has no working lamp but the violet one over the battery. */
	@Test
	void theDeadBatteryTakesItsCircuitDown() {
		int checked = 0;
		for (long seed : SEEDS) {
			for (int rx = -6; rx < 6; rx++) {
				for (int rz = -6; rz < 6; rz++) {
					for (Level2PoiPlan.Site site : Level2PoiPlan.of(seed, rx, rz).sites) {
						if (site.poi() != Level2PoiPlan.Poi.DEAD_BATTERY) continue;
						int x = rx * SIZE + site.cell() % N * CELL + 2, z = rz * SIZE + site.cell() / N * CELL + 2;
						assertEquals(Level2Layout.Light.VIOLET, Level2Layout.light(seed, x, z), site.toString());
						int[] box = Level2Layout.circuit(x, z);
						for (int a = box[0]; a <= box[2]; a++) {
							for (int b = box[1]; b <= box[3]; b++) {
								Level2Layout.Light lamp = Level2Layout.light(seed, a, b);
								assertTrue(a == x && b == z || lamp == Level2Layout.Light.NONE || lamp == Level2Layout.Light.DEAD
										|| lamp == Level2Layout.Light.DEAD_BULB, site + " " + lamp + " at " + a + "," + b);
							}
						}
						checked++;
					}
				}
			}
		}
		assertTrue(checked > 0);
	}

	private static void checkCell(long seed, Level2Plan plan, int rx, int rz, Level2PoiPlan.Site site, String at) {
		int cell = site.cell(), i = cell % N, j = cell / N;
		assertTrue(plan.roomOf[cell] < 0 && !plan.manhole(cell) && cell != plan.shaftCell, at);
		for (int d = 0; d < 4; d++) {
			Level2Plan.Feature feature = plan.feature(cell, d);
			if (site.poi().place == Level2PoiPlan.Place.DOORSTEP) {
				assertTrue(feature != Level2Plan.Feature.EXIT && feature != Level2Plan.Feature.WINDOW, at);
			} else {
				assertEquals(Level2Plan.Feature.NONE, feature, at);
			}
		}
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
				// The track's second row lies out on the walkway; everything else stands against a wall.
				if (spot.thing() == Level2PoiPlan.Thing.RAIL || spot.thing() == Level2PoiPlan.Thing.SLEEPERS) continue;
				int back = site.side(), front = Level2Plan.opposite(back);
				Level2Layout.Kind behind = Level2Layout.tile(seed, x + Level2Plan.DX[back], z + Level2Plan.DZ[back]).kind();
				if (spot.thing() == Level2PoiPlan.Thing.ROPE) {
					assertTrue(behind == Level2Layout.Kind.DOOR || behind == Level2Layout.Kind.LOCKED_DOOR, at + " " + behind);
				} else {
					assertEquals(Level2Layout.Kind.WALL, behind, at);
				}
				for (int step = 1; step <= (site.poi().place == Level2PoiPlan.Place.NICHE ? 2 : 1); step++) {
					Level2Layout.Kind ahead = Level2Layout.tile(seed, x + Level2Plan.DX[front] * step, z + Level2Plan.DZ[front] * step).kind();
					assertTrue(ahead.walkable(), at + " " + ahead + " " + step + " ahead");
				}
			}
		}
		assertEquals(site.poi().place == Level2PoiPlan.Place.STRIP ? 6 : 3, columns, at);
	}

	/** A fitted room: an eligible one, and from its open doors every bit of floor and every thing in it can be reached. */
	private static void checkRoom(long seed, Level2Plan plan, int rx, int rz, Level2PoiPlan.Site site, String at) {
		Level2Plan.Room room = plan.rooms.get(plan.roomOf[site.cell()]);
		assertTrue(room.kind() == Level2Plan.RoomKind.EMPTY || room.kind() == Level2Plan.RoomKind.STORAGE
				|| room.kind() == Level2Plan.RoomKind.MACHINES, at + " " + room.kind());
		int baseX = rx * SIZE, baseZ = rz * SIZE;
		Set<Long> reached = new HashSet<>();
		Deque<int[]> open = new ArrayDeque<>();
		for (int doorway : plan.doorways) {
			int lx = doorway % SIZE, lz = doorway / SIZE;
			if (lx >= room.x0() && lx <= room.x1() && lz >= room.z0() && lz <= room.z1()) open.add(new int[] {lx, lz});
		}
		assertTrue(!open.isEmpty(), at + ": no way in");
		open.forEach(from -> reached.add(key(from[0], from[1])));
		while (!open.isEmpty()) {
			int[] from = open.pop();
			for (int d = 0; d < 4; d++) {
				int x = from[0] + Level2Plan.DX[d], z = from[1] + Level2Plan.DZ[d];
				if (x < room.x0() || x > room.x1() || z < room.z0() || z > room.z1()) continue;
				if (Level2Layout.tile(seed, baseX + x, baseZ + z).kind().walkable() && reached.add(key(x, z))) open.add(new int[] {x, z});
			}
		}
		int things = 0;
		for (int x = room.x0() + 1; x < room.x1(); x++) {
			for (int z = room.z0() + 1; z < room.z1(); z++) {
				Level2Layout.Kind kind = Level2Layout.tile(seed, baseX + x, baseZ + z).kind();
				Level2PoiPlan.Spot spot = Level2PoiPlan.at(seed, baseX + x, baseZ + z);
				if (kind.walkable()) assertTrue(reached.contains(key(x, z)), at + ": cut off floor at " + x + "," + z);
				if (spot == null) {
					assertTrue(kind != Level2Layout.Kind.POI, at);
					continue;
				}
				things++;
				assertEquals(spot.thing().solid(), kind == Level2Layout.Kind.POI, at);
				// Nothing tall under the lamp, except the crate the warehouse's one lamp is there to show.
				assertTrue(x != (room.x0() + room.x1()) / 2 || z != (room.z0() + room.z1()) / 2
						|| spot.thing() == Level2PoiPlan.Thing.BIG_CRATE || spot.thing() == Level2PoiPlan.Thing.RAIL, at);
				// Floor in front of it, and its back to the wall.
				int front = spot.facing(), back = Level2Plan.opposite(front);
				// The two wide ones stand out on the floor: it is enough that each solid thing can be walked up to.
				if (site.poi().wide()) {
					boolean beside = !spot.thing().solid();
					for (int d = 0; d < 4; d++) beside |= reached.contains(key(x + Level2Plan.DX[d], z + Level2Plan.DZ[d]));
					assertTrue(beside, at + ": walled in " + spot);
					continue;
				}
				// The satchel is walled in on purpose: take the planks down to reach it.
				if (spot.thing() == Level2PoiPlan.Thing.SATCHEL) {
					for (int d = 0; d < 4; d++) {
						if (d == back) continue;
						Level2PoiPlan.Spot planks = Level2PoiPlan.at(seed, baseX + x + Level2Plan.DX[d], baseZ + z + Level2Plan.DZ[d]);
						assertTrue(planks != null && planks.thing() == Level2PoiPlan.Thing.BARRICADE, at + ": open side of the barricade");
					}
				} else {
					assertTrue(reached.contains(key(x + Level2Plan.DX[front], z + Level2Plan.DZ[front])), at + ": nowhere to stand at " + spot);
				}
				Level2Layout.Kind behind = Level2Layout.tile(seed, baseX + x + Level2Plan.DX[back], baseZ + z + Level2Plan.DZ[back]).kind();
				// What lies one step in from the wall: the track before the wreck, the planks before the satchel.
				if (behind != Level2Layout.Kind.WALL) {
					Level2PoiPlan.Spot other = Level2PoiPlan.at(seed, baseX + x + Level2Plan.DX[back], baseZ + z + Level2Plan.DZ[back]);
					assertTrue(other != null && (spot.thing() == Level2PoiPlan.Thing.RAIL
							|| spot.thing() == Level2PoiPlan.Thing.BARRICADE && other.thing() == Level2PoiPlan.Thing.SATCHEL), at + " " + spot);
				}
			}
		}
		assertTrue(things >= 5, at + ": only " + things + " things");
	}

	private static long key(int x, int z) {
		return (long) x << 32 | z & 0xFFFFFFFFL;
	}
}
