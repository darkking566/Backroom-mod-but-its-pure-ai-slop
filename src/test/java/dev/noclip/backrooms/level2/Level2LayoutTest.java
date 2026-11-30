package dev.noclip.backrooms.level2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level2.Level2Layout.Kind;
import dev.noclip.backrooms.level2.Level2Layout.Tile;
import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class Level2LayoutTest {
	private static final long SEED = 12345;
	private static final int SIZE = Level2Plan.SIZE;
	private static final int[][] STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

	/** Every tunnel and every room with an unlocked door can be walked to, across region edges. */
	@Test
	void everyWalkableBlockIsReachable() {
		// Search a 5x5-region window and check the middle 3x3 regions, so nothing depends on the window's edge.
		int min = -2 * SIZE, size = 5 * SIZE;
		Kind[][] kinds = new Kind[size][size];
		for (int i = 0; i < size; i++) {
			for (int j = 0; j < size; j++) kinds[i][j] = Level2Layout.tile(SEED, min + i, min + j).kind();
		}
		boolean[][] seen = new boolean[size][size];
		int[] start = Level2Layout.landing(SEED, 0, 0);
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		queue.add(new int[] {start[0] - min, start[1] - min});
		seen[start[0] - min][start[1] - min] = true;
		while (!queue.isEmpty()) {
			int[] at = queue.poll();
			for (int[] step : STEPS) {
				int a = at[0] + step[0], b = at[1] + step[1];
				if (a < 0 || b < 0 || a >= size || b >= size || seen[a][b] || !kinds[a][b].walkable()) continue;
				seen[a][b] = true;
				queue.add(new int[] {a, b});
			}
		}
		int lockedRooms = 0;
		for (int i = SIZE; i < 4 * SIZE; i++) {
			for (int j = SIZE; j < 4 * SIZE; j++) {
				Kind kind = kinds[i][j];
				if (kind == Kind.FLOOR || kind == Kind.DOOR) {
					assertTrue(seen[i][j], "unreachable tunnel at " + (min + i) + ", " + (min + j));
				} else if ((kind == Kind.ROOM || kind == Kind.VOID) && !seen[i][j]) {
					Level2Plan.RoomKind room = Level2Layout.roomKindAt(SEED, min + i, min + j);
					assertTrue(room == null || !room.hall(), "unreachable corner of a hall at " + (min + i) + ", " + (min + j));
					lockedRooms++;
				}
			}
		}
		// Rooms behind nothing but locked doors exist; they must not be most of them.
		assertTrue(lockedRooms < 9 * SIZE * SIZE / 20, "too much of the level is shut away: " + lockedRooms);
	}

	/** Two of the three blocks across a straight tunnel stay clear of pipes; one where both walls carry them. */
	@Test
	void tunnelsStayWalkable() {
		for (int x = -SIZE; x < SIZE; x++) {
			for (int z = -SIZE; z < SIZE; z++) {
				if (Level2Layout.tile(SEED, x, z).kind() != Kind.BANK) continue;
				Tile tile = Level2Layout.tile(SEED, x, z);
				// Out from a bank block, the way it faces, there are two blocks of floor.
				int clear = 0;
				int wide = Level2Layout.profile(SEED, x, z) == Level2Layout.Profile.TWIN_BANKS ? 1 : 2;
				for (int k = 1; k <= wide; k++) {
					Kind out = Level2Layout.tile(SEED, x + Level2Plan.DX[tile.dir()] * k, z + Level2Plan.DZ[tile.dir()] * k).kind();
					if (out == Kind.FLOOR) clear++;
				}
				assertTrue(clear >= wide, "pipes block the tunnel at " + x + ", " + z);
			}
		}
	}

	/** Every kind of exit turns up within a few regions, and each one opens onto the tunnel it faces. */
	@Test
	void everyExitTurnsUpFacingATunnel() {
		Set<Level2Exit> found = EnumSet.noneOf(Level2Exit.class);
		int span = 10 * SIZE;
		for (int x = -span; x < span; x++) {
			for (int z = -span; z < span; z++) {
				Tile tile = Level2Layout.tile(SEED, x, z);
				if (tile.kind() != Kind.EXIT) continue;
				found.add(tile.exit());
				int fx = x + Level2Plan.DX[tile.dir()], fz = z + Level2Plan.DZ[tile.dir()];
				assertEquals(Kind.FLOOR, Level2Layout.tile(SEED, fx, fz).kind(), "exit " + tile.exit() + " at " + x + ", " + z + " faces a wall");
				if (tile.exit().place == Level2Exit.Place.HOT) assertTrue(Level2Layout.hot(SEED, x, z), "boiler hatch outside the heat");
			}
		}
		assertEquals(EnumSet.allOf(Level2Exit.class), found, "missing exits");
	}

	/** Lower levels are rarer: in a big area, the way back up to Level 1 is the rarest door of all. */
	@Test
	void lowerLevelsAreHarderToFind() {
		int[] counts = new int[Level2Exit.values().length];
		int span = 12 * SIZE;
		for (int x = -span; x < span; x++) {
			for (int z = -span; z < span; z++) {
				Tile tile = Level2Layout.tile(SEED, x, z);
				if (tile.kind() == Kind.EXIT) counts[tile.exit().ordinal()]++;
			}
		}
		int up = counts[Level2Exit.MARKED_1.ordinal()];
		assertTrue(up > 0, "no way back up at all");
		for (Level2Exit exit : Level2Exit.values()) {
			if (exit.place == Level2Exit.Place.WALL && exit.level.length() >= 3) {
				assertTrue(counts[exit.ordinal()] > up, exit + " is rarer than the way up to Level 1");
			}
		}
	}

	/** Doors, windows and machines face open floor, and room doors have a gap behind them. */
	@Test
	void doorsAndWindowsFaceTheTunnel() {
		for (int x = -2 * SIZE; x < 2 * SIZE; x++) {
			for (int z = -2 * SIZE; z < 2 * SIZE; z++) {
				Tile tile = Level2Layout.tile(SEED, x, z);
				switch (tile.kind()) {
					case DOOR, LOCKED_DOOR, WINDOW, MACHINE, BANK -> {
						int fx = x + Level2Plan.DX[tile.dir()], fz = z + Level2Plan.DZ[tile.dir()];
						assertTrue(Level2Layout.tile(SEED, fx, fz).kind().walkable(), tile.kind() + " at " + x + ", " + z + " faces no floor");
						if (tile.kind() == Kind.DOOR || tile.kind() == Kind.LOCKED_DOOR) {
							int bx = x - Level2Plan.DX[tile.dir()], bz = z - Level2Plan.DZ[tile.dir()];
							Kind behind = Level2Layout.tile(SEED, bx, bz).kind();
							assertTrue(behind == Kind.ROOM || behind == Kind.VOID, "door at " + x + ", " + z + " opens onto " + behind);
						}
					}
					default -> {
					}
				}
			}
		}
	}

	/** Earlier wanderers' marks lead to the door they name, and are painted on a wall. */
	@Test
	void marksLeadToTheirDoors() {
		int marks = 0;
		for (int rx = -3; rx <= 3; rx++) {
			for (int rz = -3; rz <= 3; rz++) {
				Level2Plan plan = Level2Plan.of(SEED, rx, rz);
				for (int c = 0; c < Level2Plan.N * Level2Plan.N; c++) {
					if (plan.markTo[c] < 0) continue;
					int at = c, steps = 0;
					while (!hasExit(plan, at, plan.markFor[c])) {
						assertTrue(plan.markTo[at] >= 0 && steps++ <= Level2Plan.MARK_DEPTH, "marks lose the way in region " + rx + ", " + rz);
						int d = plan.markTo[at];
						at = Level2Plan.cell(at % Level2Plan.N + Level2Plan.DX[d], at / Level2Plan.N + Level2Plan.DZ[d]);
					}
				}
			}
		}
		for (int x = -2 * SIZE; x < 2 * SIZE; x++) {
			for (int z = -2 * SIZE; z < 2 * SIZE; z++) {
				Level2Layout.Mark mark = Level2Layout.mark(SEED, x, z);
				if (mark == null) continue;
				marks++;
				assertEquals(Kind.FLOOR, Level2Layout.tile(SEED, x, z).kind(), "a mark floating off the floor at " + x + ", " + z);
				int wx = x - Level2Plan.DX[mark.facing()], wz = z - Level2Plan.DZ[mark.facing()];
				assertEquals(Kind.WALL, Level2Layout.tile(SEED, wx, wz).kind(), "a mark with no wall behind it at " + x + ", " + z);
			}
		}
		assertTrue(marks > 5, "hardly any marks: " + marks);
	}

	private static boolean hasExit(Level2Plan plan, int cell, Level2Exit exit) {
		for (int d = 0; d < 4; d++) {
			if (plan.exits[cell * 4 + d] == exit) return true;
		}
		return false;
	}

	/** Some of the level is hot, most of it is not, and arriving never puts you in the heat. */
	@Test
	void heatIsPatchy() {
		int hot = 0, total = 0;
		for (int x = -4 * SIZE; x < 4 * SIZE; x += 3) {
			for (int z = -4 * SIZE; z < 4 * SIZE; z += 3) {
				total++;
				if (Level2Layout.hot(SEED, x, z)) hot++;
			}
		}
		assertTrue(hot > 0 && hot < total / 8, "hot " + hot + " of " + total);
		for (int x = -400; x <= 400; x += 37) {
			int[] spot = Level2Layout.landing(SEED, x, -x);
			assertEquals(Kind.FLOOR, Level2Layout.tile(SEED, spot[0], spot[1]).kind());
			assertFalse(Level2Layout.hot(SEED, spot[0], spot[1]));
			assertFalse(Level2Layout.cold(SEED, spot[0], spot[1]));
			assertFalse(Level2Layout.gas(SEED, spot[0], spot[1]));
		}
	}

	/** Cold zones, gas leak zones, and bare office corridors appear; office corridors have no pipes. */
	@Test
	void anomaliesAndOfficeCorridorsAppear() {
		int cold = 0, gas = 0, office = 0;
		for (int x = -6 * SIZE; x < 6 * SIZE; x += 5) {
			for (int z = -6 * SIZE; z < 6 * SIZE; z += 5) {
				if (Level2Layout.cold(SEED, x, z)) cold++;
				if (Level2Layout.gas(SEED, x, z)) gas++;
				if (Level2Layout.isOfficePatch(SEED, x, z)) {
					office++;
					assertFalse(Level2Layout.tile(SEED, x + 1, z + 1).kind() == Kind.BANK, "office corridor has pipes");
				}
			}
		}
		assertTrue(cold > 0, "no cold zones appeared");
		assertTrue(gas > 0, "no gas zones appeared");
		assertTrue(office > 0, "no office corridors appeared");
	}

	/** EL3A outposts, Macchina ruins, and narrow-gauge rail lines appear; EL3A is never hot. */
	@Test
	void facilitiesAndRailsAppear() {
		int el3a = 0, macchina = 0, rails = 0;
		for (int x = -6 * SIZE; x < 6 * SIZE; x += 5) {
			for (int z = -6 * SIZE; z < 6 * SIZE; z += 5) {
				Level2Plan.RoomKind kind = Level2Layout.roomKindAt(SEED, x, z);
				if (kind == Level2Plan.RoomKind.EL3A) {
					el3a++;
					assertFalse(Level2Layout.hot(SEED, x, z), "EL3A should not be hot");
				} else if (kind == Level2Plan.RoomKind.MACCHINA) {
					macchina++;
				}
				if (Level2Layout.railAxis(SEED, x + 2, z + 2) >= 0) rails++;
			}
		}
		assertTrue(el3a > 0, "no EL3A rooms appeared");
		assertTrue(macchina > 0, "no Macchina rooms appeared");
		assertTrue(rails > 0, "no railway tracks appeared");
	}

	/** Toolboxes, cable reels, and lumber stacks appear in storage rooms and dead-end corners. */
	@Test
	void debrisPropsAppear() {
		int toolbox = 0, reel = 0, lumber = 0;
		for (int x = -4 * SIZE; x < 4 * SIZE; x++) {
			for (int z = -4 * SIZE; z < 4 * SIZE; z++) {
				Kind k = Level2Layout.tile(SEED, x, z).kind();
				if (k == Kind.TOOLBOX) toolbox++;
				else if (k == Kind.CABLE_REEL) reel++;
				else if (k == Kind.LUMBER_STACK) lumber++;
			}
		}
		assertTrue(toolbox > 0, "no toolboxes appeared");
		assertTrue(reel > 0, "no cable reels appeared");
		assertTrue(lumber > 0, "no lumber stacks appeared");
	}

	@Test
	void wallDetailsHangOnSolidWall() {
		int details = 0;
		for (int x = -4 * SIZE; x < 4 * SIZE; x++) {
			for (int z = -4 * SIZE; z < 4 * SIZE; z++) {
				Level2Layout.WallDetail detail = Level2Layout.wallDetail(SEED, x, z);
				if (detail == null || Level2Layout.tile(SEED, x, z).kind() != Kind.FLOOR) continue;
				details++;
				int wx = x - Level2Plan.DX[detail.dir()], wz = z - Level2Plan.DZ[detail.dir()];
				assertEquals(Kind.WALL, Level2Layout.tile(SEED, wx, wz).kind(), "a wall detail with no wall behind it at " + x + ", " + z);
				assertFalse(Level2Layout.isNoclipWall(SEED, wx, wz), "a wall detail hung on a noclip wall at " + x + ", " + z);
			}
		}
		assertTrue(details > 0, "no wall details appeared");
	}

	@Test
	void el3aChestsNeverFaceTheCraftingTable() {
		Set<Integer> roomTurns = new java.util.HashSet<>();
		int rooms = 0;
		for (int rx = -12; rx < 12; rx++) {
			for (int rz = -12; rz < 12; rz++) {
				for (Level2Plan.Room room : Level2Plan.of(SEED, rx, rz).rooms) {
					if (room.kind() != Level2Plan.RoomKind.EL3A) continue;
					rooms++;
					int x = rx * SIZE + room.x0(), z = rz * SIZE + room.z0();
					roomTurns.add(Level2Layout.roomTurn(SEED, x, z, room));
					// 2D data value 1 is west, where the crafting table stands.
					assertTrue(Level2Layout.chestTurn(SEED, x, z, room) != 1, "an EL3A chest faces the crafting table in region " + rx + ", " + rz);
				}
			}
		}
		assertTrue(rooms > 3, "only " + rooms + " EL3A rooms to check");
		assertTrue(roomTurns.size() > 1, "every EL3A is turned the same way");
		assertTrue(roomTurns.contains(1), "no EL3A here would have turned its chest west, so this checks nothing");
	}

	/** All six tunnel cross-sections turn up, each keeping the rules that let it be walked. */
	@Test
	void tunnelProfilesTurnUpAndKeepTheirRules() {
		Set<Level2Layout.Profile> found = EnumSet.noneOf(Level2Layout.Profile.class);
		int alcoves = 0;
		for (int x = -3 * SIZE; x < 3 * SIZE; x++) {
			for (int z = -3 * SIZE; z < 3 * SIZE; z++) {
				Level2Layout.Profile profile = Level2Layout.profile(SEED, x, z);
				found.add(profile);
				if (Level2Layout.mark(SEED, x, z) != null) {
					assertTrue(profile != Level2Layout.Profile.TWIN_BANKS && profile != Level2Layout.Profile.ZIGZAG_BANKS
							&& profile != Level2Layout.Profile.ALCOVES, "a mark lost its wall at " + x + ", " + z);
				}
				Tile tile = Level2Layout.tile(SEED, x, z);
				if (tile.kind() != Kind.ALCOVE) continue;
				alcoves++;
				// Only the front is open: the niche never breaks through into anything.
				int open = 0;
				for (int[] step : STEPS) {
					if (Level2Layout.tile(SEED, x + step[0], z + step[1]).kind() != Kind.WALL) open++;
				}
				assertTrue(open == 1, "a niche opens " + open + " ways at " + x + ", " + z);
				Tile front = Level2Layout.tile(SEED, x + Level2Plan.DX[tile.dir()], z + Level2Plan.DZ[tile.dir()]);
				assertTrue(front.kind() == Kind.FLOOR, "a niche faces no floor at " + x + ", " + z);
			}
		}
		assertTrue(found.size() == Level2Layout.Profile.values().length, "only " + found);
		assertTrue(alcoves > 50, "too few niches: " + alcoves);
		int[] landing = Level2Layout.landing(SEED, 0, 0);
		assertTrue(Level2Layout.profile(SEED, landing[0], landing[1]) == Level2Layout.Profile.PLAIN, "landed in a changed tunnel");
	}

	/** All five floor plans turn up, at most two to a region, and nothing set into a wall backs onto a trunk. */
	@Test
	void hallsTurnUpAndBackNothing() {
		Set<Level2Plan.RoomKind> found = EnumSet.noneOf(Level2Plan.RoomKind.class);
		for (int rx = -4; rx < 4; rx++) {
			for (int rz = -4; rz < 4; rz++) {
				int halls = 0;
				for (Level2Plan.Room room : Level2Plan.of(SEED, rx, rz).rooms) {
					found.add(room.kind());
					if (room.kind().hall() || room.kind() == Level2Plan.RoomKind.L_ROOM) halls++;
				}
				assertTrue(halls <= 2, halls + " halls in region " + rx + ", " + rz);
			}
		}
		assertTrue(found.containsAll(EnumSet.range(Level2Plan.RoomKind.PIPE_HALL, Level2Plan.RoomKind.CATWALK_HALL)), "only " + found);
		// Every L-shaped room has its lamp, whichever way it is turned.
		Set<Integer> turns = new java.util.HashSet<>();
		for (int rx = -6; rx < 6; rx++) {
			for (int rz = -6; rz < 6; rz++) {
				for (Level2Plan.Room room : Level2Plan.of(SEED, rx, rz).rooms) {
					if (room.kind() != Level2Plan.RoomKind.L_ROOM) continue;
					turns.add((room.i() + 2 * room.j()) & 3);
					int lamps = 0;
					for (int x = room.x0(); x <= room.x1(); x++) {
						for (int z = room.z0(); z <= room.z1(); z++) {
							if (Level2Layout.light(SEED, rx * SIZE + x, rz * SIZE + z) != Level2Layout.Light.NONE) lamps++;
						}
					}
					assertTrue(lamps == 1, lamps + " lamps in the L room at region " + rx + ", " + rz);
				}
			}
		}
		assertTrue(turns.size() == 4, "L rooms only turned " + turns);
		for (int x = -3 * SIZE; x < 3 * SIZE; x++) {
			for (int z = -3 * SIZE; z < 3 * SIZE; z++) {
				Tile tile = Level2Layout.tile(SEED, x, z);
				if (Level2Layout.roomKindAt(SEED, x, z) != null && Level2Layout.light(SEED, x, z) != Level2Layout.Light.NONE) {
					// The emptied warehouse hangs its one lamp over its crate.
					assertTrue(tile.kind().walkable() || tile.kind() == Kind.PIT || tile.kind() == Kind.POI && Level2PoiPlan.hollow(SEED, x, z),
							"a lamp buried at " + x + ", " + z);
				}
				if (Level2Layout.isNoclipWall(SEED, x, z)) {
					for (int d = 0; d < 4; d++) {
						assertTrue(Level2Layout.roomKindAt(SEED, x + Level2Plan.DX[d], z + Level2Plan.DZ[d]) != Level2Plan.RoomKind.TRUNK,
								"a thin wall you can slip into at " + x + ", " + z);
					}
				}
				if (tile.kind() != Kind.EXIT && tile.kind() != Kind.WINDOW && tile.kind() != Kind.DOOR) continue;
				int bx = x - Level2Plan.DX[tile.dir()], bz = z - Level2Plan.DZ[tile.dir()];
				assertTrue(Level2Layout.roomKindAt(SEED, bx, bz) != Level2Plan.RoomKind.TRUNK, "backs onto a trunk at " + x + ", " + z);
				if (tile.kind() == Kind.DOOR) {
					Kind behind = Level2Layout.tile(SEED, bx, bz).kind();
					Kind beyond = Level2Layout.tile(SEED, bx - Level2Plan.DX[tile.dir()], bz - Level2Plan.DZ[tile.dir()]).kind();
					assertTrue(behind.walkable() && beyond.walkable(), "a door opens onto a wall at " + x + ", " + z);
				}
			}
		}
	}

	/** Down the pit, under the floor, down the shaft and up on the catwalk: everywhere you can get, you can get back from. */
	@Test
	void whatGoesDownComesBackUp() {
		String[] names = {"sump", "undercroft", "shaft", "catwalk"};
		// The height of someone standing at the far end of each.
		int[] far = {Level2Layout.PIT_Y + 1, Level2Layout.CRAWL_Y + 1, Level2Layout.SHAFT_Y + 1, Level2Layout.DECK_Y + 1};
		for (int kind = 0; kind < names.length; kind++) {
			int found = 0;
			for (int rx = -12; rx <= 12 && found < 3; rx++) {
				for (int rz = -12; rz <= 12 && found < 3; rz++) {
					if (!has(Level2Plan.of(SEED, rx, rz), kind)) continue;
					found++;
					thereAndBack(rx, rz, far[kind], names[kind] + " in region " + rx + ", " + rz);
				}
			}
			assertTrue(found == 3, "only " + found + " regions with a " + names[kind]);
		}
	}

	/** The Zero Boiler: one region in 36, everything reachable has a way back, the break in the bridge drops into water. */
	@Test
	void theBoilerWellCanBeClimbedOutOf() {
		int found = 0;
		for (int rx = 0; rx < 12; rx++) {
			for (int rz = 0; rz < 12; rz++) {
				if (!Level2Boiler.at(SEED, rx, rz)) continue;
				if (found++ > 0) continue;
				// Standing height on each floor, and swimming at the surface.
				for (int far : new int[] {Level2Boiler.STOKER + 1, Level2Boiler.GALLERY + 1, Level2Boiler.CONTROL + 1, Level2Boiler.WATER_TOP}) {
					thereAndBack(rx, rz, far, "boiler height " + far + " in region " + rx + ", " + rz);
				}
				int x0 = rx * SIZE + Level2Boiler.CELL0 * Level2Plan.CELL, z0 = rz * SIZE + Level2Boiler.CELL0 * Level2Plan.CELL;
				for (int u = Level2Boiler.GAP_U0; u <= Level2Boiler.GAP_U1; u++) {
					for (int v = Level2Boiler.GAP_V0; v <= Level2Boiler.GAP_V1; v++) {
						Level2Layout.Part[] parts = Level2Layout.parts(SEED, x0 + u, z0 + v);
						for (int y = Level2Boiler.WATER_TOP + 1; y <= Level2Boiler.MAIN + 2; y++) {
							assertTrue(parts[y].kind() == Level2Layout.PartKind.AIR, "something under the break at y " + y);
						}
						assertTrue(parts[Level2Boiler.WATER_TOP].kind() == Level2Layout.PartKind.WATER, "no water under the break");
					}
				}
				for (int x = x0; x <= x0 + Level2Boiler.LAST; x++) {
					for (int z = z0; z <= z0 + Level2Boiler.LAST; z++) {
						assertFalse(Level2Layout.hot(SEED, x, z) || Level2Layout.cold(SEED, x, z) || Level2Layout.gas(SEED, x, z), "a zone reaches the well");
						assertTrue(Level2Layout.noSpawn(SEED, x, z), "things spawn in the well");
					}
				}
				// Three valves, each with room to stand before it, and the storeroom's ten containers.
				java.util.Map<Level2Boiler.Fixture, Integer> fixtures = new java.util.EnumMap<>(Level2Boiler.Fixture.class);
				for (int u = 0; u <= Level2Boiler.LAST; u++) {
					for (int v = 0; v <= Level2Boiler.LAST; v++) {
						Level2Layout.Part[] parts = Level2Layout.parts(SEED, x0 + u, z0 + v);
						for (int y = 0; y < Level2ChunkGenerator.HEIGHT; y++) {
							if (parts[y] == null || parts[y].kind() != Level2Layout.PartKind.FIXTURE) continue;
							Level2Boiler.Fixture fixture = Level2Boiler.Fixture.values()[parts[y].data()];
							fixtures.merge(fixture, 1, Integer::sum);
							int out = fixture == Level2Boiler.Fixture.VALVE_A ? 1 : -1;
							if (fixture.name().startsWith("VALVE")) {
								assertTrue(Level2Layout.parts(SEED, x0 + u, z0 + v + out)[y].open(), "no room before " + fixture);
							}
						}
					}
				}
				assertEquals(1, fixtures.get(Level2Boiler.Fixture.VALVE_A));
				assertEquals(1, fixtures.get(Level2Boiler.Fixture.VALVE_B));
				assertEquals(1, fixtures.get(Level2Boiler.Fixture.VALVE_C));
				assertEquals(4, fixtures.get(Level2Boiler.Fixture.SUPPLY));
				assertEquals(4, fixtures.get(Level2Boiler.Fixture.MATERIAL));
				assertEquals(1, fixtures.get(Level2Boiler.Fixture.HOPPER));
				assertEquals(1, fixtures.get(Level2Boiler.Fixture.SAFE));
				assertEquals(64, fixtures.get(Level2Boiler.Fixture.WINDOW));
				// Every dark lamp the ignition will look for is really there, and each window is lit by one step.
				int lamps = 0, windows = 0;
				for (int i = 0; i < Level2Boiler.WINDOW_Y.length; i++) {
					for (int[] spot : Level2Boiler.ignition(i)) {
						if (spot[3] == 0) windows++;
						if (spot[3] != 1) continue;
						Level2Layout.Part part = Level2Layout.parts(SEED, x0 + spot[0], z0 + spot[2])[spot[1]];
						if (part.kind() == Level2Layout.PartKind.FIXTURE && part.data() == Level2Boiler.Fixture.LAMP.ordinal()) lamps++;
					}
				}
				assertEquals(64, windows);
				assertEquals(fixtures.get(Level2Boiler.Fixture.LAMP), lamps);
				assertTrue(lamps >= 60, "only " + lamps + " lamps light up");
				// Not a threshold, only a note for the log: what the well costs to lay out beside plain tunnels.
				for (int round = 0; round < 3; round++) {
					long well = System.nanoTime();
					for (int u = 0; u <= Level2Boiler.LAST; u++) {
						for (int v = 0; v <= Level2Boiler.LAST; v++) Level2Layout.parts(SEED, x0 + u, z0 + v);
					}
					long plain = System.nanoTime();
					for (int u = 0; u <= Level2Boiler.LAST; u++) {
						for (int v = 0; v <= Level2Boiler.LAST; v++) Level2Layout.parts(SEED, x0 + u + Level2Plan.SIZE, z0 + v);
					}
					System.out.printf("boiler well 2500 columns %.1f ms, next region %.1f ms%n", (plain - well) / 1e6, (System.nanoTime() - plain) / 1e6);
				}
				// Arriving there puts you in a tunnel, not in the well.
				int[] spot = Level2Layout.landing(SEED, x0 + 25, z0 + 25);
				assertTrue(Level2Layout.roomKindAt(SEED, spot[0], spot[1]) == null, "landed in the well");
			}
		}
		assertTrue(found == 4, found + " boilers in 12x12 regions");
	}

	private static boolean has(Level2Plan plan, int kind) {
		return switch (kind) {
			case 1 -> plan.underCell >= 0;
			case 2 -> plan.shaftCell >= 0;
			default -> plan.rooms.stream().anyMatch(room -> room.kind() == (kind == 0 ? Level2Plan.RoomKind.SUMP : Level2Plan.RoomKind.CATWALK_HALL));
		};
	}

	private static final int SOLID = 0, OPEN = 1, LADDER = 2, STAIR = 3, WATER = 4;
	private static final int SPAN = 3 * SIZE, LOW = 3, HIGH = 47;

	private static int index(int x, int y, int z) {
		return (x * SPAN + z) * (HIGH - LOW) + y - LOW;
	}

	/** Walks the region and its neighbours in three dimensions: no jumping, up only by stairs and ladders, any drop down. */
	private static void thereAndBack(int rx, int rz, int far, String what) {
		int minX = (rx - 1) * SIZE, minZ = (rz - 1) * SIZE;
		byte[] block = new byte[SPAN * SPAN * (HIGH - LOW)];
		for (int x = 0; x < SPAN; x++) {
			for (int z = 0; z < SPAN; z++) {
				boolean walkable = Level2Layout.tile(SEED, minX + x, minZ + z).kind().walkable();
				Level2Layout.Part[] parts = Level2Layout.parts(SEED, minX + x, minZ + z);
				for (int y = LOW; y < HIGH; y++) {
					int is = walkable && y > Level2ChunkGenerator.FLOOR_Y && y <= Level2ChunkGenerator.TOP ? OPEN : SOLID;
					Level2Layout.Part part = parts == null ? null : parts[y];
					if (part != null) {
						is = switch (part.kind()) {
							case LADDER, WET_LADDER -> LADDER;
							case STAIR -> STAIR;
							case WATER -> WATER;
							default -> part.open() ? OPEN : SOLID;
						};
					} else if (parts != null && y > Level2ChunkGenerator.FLOOR_Y && y <= Level2ChunkGenerator.TOP) {
						// A column with parts is open above its floor unless its tile says otherwise.
						Kind kind = Level2Layout.tile(SEED, minX + x, minZ + z).kind();
						if (kind == Kind.PIT || kind == Kind.LADDER || kind == Kind.HATCH || kind == Kind.SHAFT || kind == Kind.RIM) is = OPEN;
					}
					block[index(x, y, z)] = (byte) is;
				}
			}
		}
		int[] start = Level2Layout.landing(SEED, rx * SIZE + SIZE / 2, rz * SIZE + SIZE / 2);
		java.util.Map<Integer, java.util.List<Integer>> from = new java.util.HashMap<>();
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		int first = index(start[0] - minX, Level2ChunkGenerator.FLOOR_Y + 1, start[1] - minZ);
		from.put(first, new java.util.ArrayList<>());
		queue.add(new int[] {start[0] - minX, Level2ChunkGenerator.FLOOR_Y + 1, start[1] - minZ});
		boolean reached = false;
		while (!queue.isEmpty()) {
			int[] at = queue.poll();
			reached |= at[1] == far;
			for (int[] next : moves(block, at[0], at[1], at[2])) {
				int to = index(next[0], next[1], next[2]);
				if (!from.containsKey(to)) {
					from.put(to, new java.util.ArrayList<>());
					queue.add(next);
				}
				from.get(to).add(index(at[0], at[1], at[2]));
			}
		}
		assertTrue(reached, "never got to the far end of the " + what);
		// Backwards from the start: every place reached must lead there.
		Set<Integer> back = new java.util.HashSet<>();
		ArrayDeque<Integer> home = new ArrayDeque<>();
		back.add(first);
		home.add(first);
		while (!home.isEmpty()) {
			for (int before : from.get(home.poll())) {
				if (back.add(before)) home.add(before);
			}
		}
		for (int node : from.keySet()) {
			assertTrue(back.contains(node), "no way back from x " + (minX + node / (HIGH - LOW) / SPAN) + " y " + (node % (HIGH - LOW) + LOW)
					+ " z " + (minZ + node / (HIGH - LOW) % SPAN) + " near the " + what);
		}
	}

	private static boolean fits(byte[] block, int x, int y, int z) {
		return x >= 0 && z >= 0 && x < SPAN && z < SPAN && y > LOW && y + 1 < HIGH
				&& block[index(x, y, z)] != SOLID && block[index(x, y, z)] != STAIR && block[index(x, y + 1, z)] != SOLID;
	}

	/** Whether someone with their feet here stays here. */
	private static boolean held(byte[] block, int x, int y, int z) {
		int under = block[index(x, y - 1, z)];
		return under == SOLID || under == STAIR || under == LADDER || block[index(x, y, z)] == LADDER || block[index(x, y, z)] == WATER;
	}

	private static java.util.List<int[]> moves(byte[] block, int x, int y, int z) {
		java.util.List<int[]> out = new java.util.ArrayList<>();
		int here = block[index(x, y, z)], under = block[index(x, y - 1, z)];
		if ((here == LADDER || here == WATER && under == LADDER) && fits(block, x, y + 1, z)) out.add(new int[] {x, y + 1, z});
		if ((here == LADDER || under == LADDER) && fits(block, x, y - 1, z)) out.add(new int[] {x, y - 1, z});
		for (int[] step : STEPS) {
			int a = x + step[0], b = z + step[1];
			if (a < 0 || b < 0 || a >= SPAN || b >= SPAN) continue;
			// Up a stair.
			if (y + 2 < HIGH && fits(block, a, y + 1, b) && block[index(a, y, b)] == STAIR) out.add(new int[] {a, y + 1, b});
			if (!fits(block, a, y, b)) continue;
			// Walk across and fall to whatever holds.
			int down = y;
			while (down > LOW + 1 && !held(block, a, down, b)) down--;
			out.add(new int[] {a, down, b});
		}
		return out;
	}
}

