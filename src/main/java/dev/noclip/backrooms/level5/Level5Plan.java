package dev.noclip.backrooms.level5;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deterministic layout plan for one 112x112 region of Level 5 ("Terror Hotel"):
 * 16x16 cells of 7x7 blocks containing the central 5x5 Beverly Room ballroom, Main Hall corridors,
 * all Phase 3 large rooms and corridor geometry variants (Suite, Adjoining, Jogged, Curved,
 * Alcove, Dining, Library, Lounge, Grand Stair, Palm Court, Banquet, Mirror Hall),
 * all Boiler Room &amp; vertical structures (Walkway, Machinery, Pit, Catwalk, Furnace Room, Hive,
 * Crawlspace, Descent shaft), plus spatial anomalies (Hundred-Doors Beverly, Bricked-Up Doors).
 */
final class Level5Plan {
	static final int N = 16, CELL = 7, SIZE = N * CELL;
	static final int NORTH = 0, EAST = 1, SOUTH = 2, WEST = 3;
	static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
	static final int BOILER_START_J = 11;

	private static final int PLAN_SALT = 501;
	private static final ConcurrentHashMap<Key, Level5Plan> CACHE = new ConcurrentHashMap<>();

	enum ZoneKind {
		BEVERLY,
		COLUMN_LOBBY,
		LIFT_LOBBY,
		MAIN_CORRIDOR,
		SERVICE_CORRIDOR,
		GUEST_ROOM,
		SUITE_ROOM,
		LINEN_CLOSET,
		RESTROOM,
		DINING,
		HOTEL_KITCHEN,
		LIBRARY,
		LOUNGE,
		LAUNDRY_ROOM,
		GRAND_STAIR,
		PALM_COURT,
		BANQUET,
		MIRROR_HALL,
		BOILER_WALKWAY,
		BOILER_MACHINERY,
		BOILER_PIT,
		BOILER_ROW,
		FURNACE_ROOM,
		CATWALK,
		HIVE,
		DESCENT;

		boolean isBoiler() {
			return switch (this) {
				case BOILER_WALKWAY, BOILER_MACHINERY, BOILER_PIT, BOILER_ROW, FURNACE_ROOM, CATWALK, HIVE, DESCENT -> true;
				default -> false;
			};
		}

		boolean isRoomLike() {
			return this == GUEST_ROOM || this == SUITE_ROOM || this == LINEN_CLOSET || this == RESTROOM;
		}
	}

	enum CorridorVariant {
		NONE,
		JOGGED,
		CURVED_CORNER,
		ALCOVE,
		CRAWLSPACE
	}

	enum Edge {
		WALL,
		OPEN,
		DOOR,
		IRON_DOOR
	}

	record PlacedExit(int cell, int dir, Level5Exit exit) {
	}

	private record Key(long seed, int rx, int rz) {
	}

	final ZoneKind[] zones = new ZoneKind[N * N];
	final CorridorVariant[] variants = new CorridorVariant[N * N];
	final int[] roomId = new int[N * N];
	final int[] brickedDoorDir = new int[N * N];
	/** Cells of a long guest hall: room doors down both sides. */
	final boolean[] guestHall = new boolean[N * N];
	final Edge[] edges = new Edge[N * N * 4];
	final List<PlacedExit> exits = new ArrayList<>();
	final boolean hundredDoorsBeverly;
	final boolean hasAtrium382;
	final int pitI;
	final int pitJ;
	final int catwalkI;
	final int catwalkJ;
	final int descentI;
	final int descentJ;
	final int descentOpenDir;

	static Level5Plan of(long seed, int rx, int rz) {
		if (CACHE.size() > 512) CACHE.clear();
		return CACHE.computeIfAbsent(new Key(seed, rx, rz), k -> new Level5Plan(seed, rx, rz));
	}

	private Level5Plan(long seed, int rx, int rz) {
		SplittableRandom rng = new SplittableRandom(Level5Layout.hash(seed, rx, rz, PLAN_SALT));
		Arrays.fill(zones, ZoneKind.MAIN_CORRIDOR);
		Arrays.fill(variants, CorridorVariant.NONE);
		Arrays.fill(roomId, -1);
		Arrays.fill(brickedDoorDir, -1);
		Arrays.fill(edges, Edge.WALL);

		this.hundredDoorsBeverly = Math.floorMod(Level5Layout.hash(seed, rx, rz, 571), 7) == 0;
		this.hasAtrium382 = (Math.abs(rx) >= 2 || Math.abs(rz) >= 2)
				&& Math.floorMod(Level5Layout.hash(seed, rx, rz, 593), 20) == 0;
		int nextRoom = 1;

		// 1. Boiler Room wing occupies j = 11..15 (31.25% of region)
		for (int j = BOILER_START_J; j < N; j++) {
			for (int i = 0; i < N; i++) {
				zones[cell(i, j)] = ZoneKind.BOILER_WALKWAY;
			}
		}

		// 2. Central 5x5 Beverly Room at i = 5..9, j = 5..9
		int bevId = nextRoom++;
		assignRect(5, 5, 5, 5, ZoneKind.BEVERLY, bevId);

		// 3. Column Lobby (3x3) in North-West or North-East wing
		boolean colLeft = rng.nextBoolean();
		int colI = colLeft ? 1 : 11;
		assignRect(colI, 1, 3, 3, ZoneKind.COLUMN_LOBBY, nextRoom++);

		// 4. Lift Lobby (2x1) on the opposite side of Beverly Room
		int liftI = colLeft ? 12 : 1;
		int liftJ = 6;
		assignRect(liftI, liftJ, 2, 1, ZoneKind.LIFT_LOBBY, nextRoom++);

		// 5. Phase 3 Main Hall Large Rooms (Slot A opposite Column Lobby; Slot B opposite Lift Lobby)
		ZoneKind slotAKind = pickSlotAKind(rng);
		int aW = slotAKind == ZoneKind.BANQUET ? 4 : 3;
		int aH = (slotAKind == ZoneKind.DINING || slotAKind == ZoneKind.BANQUET || slotAKind == ZoneKind.HOTEL_KITCHEN) ? 4 : 3;
		int aI = colLeft ? (slotAKind == ZoneKind.BANQUET ? 11 : 11) : (slotAKind == ZoneKind.BANQUET ? 1 : 2);
		assignRect(aI, 1, aW, aH, slotAKind, nextRoom++);

		ZoneKind slotBKind = pickSlotBKind(rng, slotAKind);
		int bW = (slotBKind == ZoneKind.LOUNGE || slotBKind == ZoneKind.LAUNDRY_ROOM) ? 2 : 3;
		int bI = colLeft ? 1 : ((slotBKind == ZoneKind.LOUNGE || slotBKind == ZoneKind.LAUNDRY_ROOM) ? 13 : 12);
		assignRect(bI, 6, bW, 3, slotBKind, nextRoom++);

		// 6. Optional 5x1 Mirror Hall along i=5..9, j=2 (35% chance)
		boolean hasMirrorHall = rng.nextInt(100) < 35;
		if (hasMirrorHall) {
			int mirId = nextRoom++;
			for (int i = 5; i <= 9; i++) {
				int c = cell(i, 2);
				zones[c] = ZoneKind.MIRROR_HALL;
				roomId[c] = mirId;
				if (i < 9) openEdge(c, EAST, Edge.OPEN);
			}
			openEdge(cell(5, 2), WEST, Edge.OPEN);
			openEdge(cell(9, 2), EAST, Edge.OPEN);
		}

		// 7. Boiler Wing structured zones (flipped X cleanly on 50% of regions, leaving i=0,15 & j=15 intact)
		boolean flipBoiler = rng.nextBoolean();
		this.catwalkI = flipBoiler ? 12 : 1;
		this.catwalkJ = 12;
		assignRect(catwalkI, catwalkJ, 3, 3, ZoneKind.CATWALK, nextRoom++);

		this.pitI = flipBoiler ? 9 : 5;
		this.pitJ = 12;
		assignRect(pitI, pitJ, 2, 2, ZoneKind.BOILER_PIT, nextRoom++);

		int machI = flipBoiler ? 6 : 8;
		assignRect(machI, 12, 2, 2, ZoneKind.BOILER_MACHINERY, nextRoom++);

		// A long row of horizontal boilers, with the maintenance lift in one of its walls
		assignRect(5, 14, 4, 1, ZoneKind.BOILER_ROW, nextRoom++);

		int specialI = flipBoiler ? 3 : 11;
		boolean isFurnace = rng.nextBoolean();
		assignRect(specialI, 12, 2, 2, isFurnace ? ZoneKind.FURNACE_ROOM : ZoneKind.HIVE, nextRoom++);

		this.descentI = flipBoiler ? 1 : 14;
		this.descentJ = 13;
		this.descentOpenDir = flipBoiler ? EAST : WEST;
		int descentCell = cell(descentI, descentJ);
		zones[descentCell] = ZoneKind.DESCENT;
		roomId[descentCell] = nextRoom++;

		// 8. Connect Main Hall cells via randomized spanning tree + loops
		connectWing(rng, 0, BOILER_START_J - 1, false);

		// 9. Open Beverly Room's four cardinal entrances into surrounding corridors
		openEdge(cell(7, 5), NORTH, Edge.OPEN);
		openEdge(cell(5, 7), WEST, Edge.OPEN);
		openEdge(cell(9, 7), EAST, Edge.OPEN);
		openEdge(cell(7, 9), SOUTH, Edge.OPEN);

		// 10. Connect Boiler Wing (keep Pit, Furnace Room, and Descent access rules exact)
		connectWing(rng, BOILER_START_J, N - 1, true);
		openEdge(cell(pitI, pitJ), NORTH, Edge.OPEN);
		openEdge(cell(pitI + 1, pitJ + 1), SOUTH, Edge.OPEN);
		if (isFurnace) {
			openEdge(cell(specialI, 12), NORTH, Edge.IRON_DOOR);
		}
		openEdge(descentCell, descentOpenDir, Edge.OPEN);

		// 11. Connect Main Hall & Beverly to Boiler Room via Iron Fire Doors
		openEdge(cell(7, 10), SOUTH, Edge.IRON_DOOR);
		openEdge(cell(2, 10), SOUTH, Edge.IRON_DOOR);
		openEdge(cell(13, 10), SOUTH, Edge.IRON_DOOR);

		// 11b. Long guest halls: straight runs with a room behind every door
		carveGuestHall(1, 5, 9);
		carveGuestHall(BOILER_START_J - 1, 3, 4);
		carveGuestHall(BOILER_START_J - 1, 10, 11);

		// 12. Convert eligible leaf corridor cells into Guest Rooms, 2-cell Suites/Restrooms, Linen Closets & Adjoining Doors
		carveGuestRoomsAndSuites(rng, nextRoom);

		// 12b. Back-of-house Service Corridors bordering the Boiler Room wing (j = 10)
		for (int i = 0; i < N; i++) {
			int c = cell(i, BOILER_START_J - 1);
			if (zones[c] == ZoneKind.MAIN_CORRIDOR && !guestHall[c]) {
				zones[c] = ZoneKind.SERVICE_CORRIDOR;
			}
		}

		// 13. Aligned inter-region border passages (match adjacent regions seamlessly)
		setEdgeOneWay(cell(0, 2), WEST, Edge.OPEN);
		setEdgeOneWay(cell(N - 1, 2), EAST, Edge.OPEN);
		setEdgeOneWay(cell(0, 8), WEST, Edge.OPEN);
		setEdgeOneWay(cell(N - 1, 8), EAST, Edge.OPEN);
		setEdgeOneWay(cell(0, 13), WEST, Edge.OPEN);
		setEdgeOneWay(cell(N - 1, 13), EAST, Edge.OPEN);
		setEdgeOneWay(cell(3, 0), NORTH, Edge.IRON_DOOR);
		setEdgeOneWay(cell(3, N - 1), SOUTH, Edge.IRON_DOOR);
		setEdgeOneWay(cell(12, 0), NORTH, Edge.IRON_DOOR);
		setEdgeOneWay(cell(12, N - 1), SOUTH, Edge.IRON_DOOR);

		// 14. Guarantee 100% single-component connectivity across all 256 cells
		ensureFullConnectivity();

		// 15. Place exits BEFORE corridor surface variants so exits stay 100% clear
		placeExits(rng, liftI, liftJ);

		// 16. Decorate eligible corridors with Jogged / Curved / Alcove / Crawlspace & Bricked Doors
		assignCorridorVariantsAndAnomalies(rng);
	}

	private ZoneKind pickSlotAKind(SplittableRandom rng) {
		return switch (rng.nextInt(6)) {
			case 0 -> ZoneKind.DINING;
			case 1 -> ZoneKind.BANQUET;
			case 2 -> ZoneKind.LIBRARY;
			case 3 -> ZoneKind.GRAND_STAIR;
			case 4 -> ZoneKind.HOTEL_KITCHEN;
			default -> ZoneKind.PALM_COURT;
		};
	}

	private ZoneKind pickSlotBKind(SplittableRandom rng, ZoneKind slotAKind) {
		ZoneKind[] choices = {ZoneKind.LOUNGE, ZoneKind.LAUNDRY_ROOM, ZoneKind.LIBRARY, ZoneKind.GRAND_STAIR, ZoneKind.PALM_COURT};
		ZoneKind pick = choices[rng.nextInt(choices.length)];
		if (pick == slotAKind) {
			pick = slotAKind == ZoneKind.LOUNGE ? ZoneKind.LAUNDRY_ROOM : ZoneKind.LOUNGE;
		}
		return pick;
	}

	private void assignRect(int i0, int j0, int w, int h, ZoneKind kind, int id) {
		for (int j = j0; j < j0 + h; j++) {
			for (int i = i0; i < i0 + w; i++) {
				int c = cell(i, j);
				zones[c] = kind;
				roomId[c] = id;
			}
		}
		openRoomInternals(i0, j0, w, h);
	}

	private void openRoomInternals(int i0, int j0, int w, int h) {
		for (int j = j0; j < j0 + h; j++) {
			for (int i = i0; i < i0 + w; i++) {
				int c = cell(i, j);
				if (i + 1 < i0 + w) openEdge(c, EAST, Edge.OPEN);
				if (j + 1 < j0 + h) openEdge(c, SOUTH, Edge.OPEN);
			}
		}
	}

	private void connectWing(SplittableRandom rng, int jMin, int jMax, boolean boilerWing) {
		int[] parent = new int[N * N];
		for (int i = 0; i < parent.length; i++) parent[i] = i;

		for (int j = jMin; j <= jMax; j++) {
			for (int i = 0; i < N; i++) {
				int c = cell(i, j);
				for (int d : new int[] {EAST, SOUTH}) {
					int ni = i + DX[d], nj = j + DZ[d];
					if (ni >= 0 && ni < N && nj >= jMin && nj <= jMax && edge(c, d) == Edge.OPEN) {
						union(parent, c, cell(ni, nj));
					}
				}
			}
		}

		List<int[]> candidates = new ArrayList<>();
		for (int j = jMin; j <= jMax; j++) {
			for (int i = 0; i < N; i++) {
				int c = cell(i, j);
				if (isExcludedFromSpanning(c, boilerWing)) continue;
				for (int d : new int[] {EAST, SOUTH}) {
					int ni = i + DX[d], nj = j + DZ[d];
					if (ni < 0 || ni >= N || nj < jMin || nj > jMax) continue;
					int nc = cell(ni, nj);
					if (isExcludedFromSpanning(nc, boilerWing)) continue;
					if (!canSpanBetween(c, d, nc)) continue;
					if (edge(c, d) == Edge.WALL) {
						candidates.add(new int[] {c, d, nc});
					}
				}
			}
		}
		shuffle(rng, candidates);

		for (int[] e : candidates) {
			int a = e[0], d = e[1], b = e[2];
			if (find(parent, a) != find(parent, b)) {
				union(parent, a, b);
				openEdge(a, d, Edge.OPEN);
			} else if (rng.nextInt(100) < 24) {
				openEdge(a, d, Edge.OPEN);
			}
		}
	}

	private boolean canSpanBetween(int c, int dir, int nc) {
		// Keep Mirror Hall strictly a 1x5 east-west corridor so twin mirrors stay continuous on N/S walls
		if ((zones[c] == ZoneKind.MIRROR_HALL || zones[nc] == ZoneKind.MIRROR_HALL) && (dir == NORTH || dir == SOUTH)) {
			return false;
		}
		return true;
	}

	private boolean isExcludedFromSpanning(int c, boolean boilerWing) {
		ZoneKind z = zones[c];
		return boilerWing
				? (z == ZoneKind.BOILER_PIT || z == ZoneKind.FURNACE_ROOM || z == ZoneKind.DESCENT)
				: (z == ZoneKind.BEVERLY);
	}

	private void carveGuestRoomsAndSuites(SplittableRandom rng, int nextRoom) {
		int converted = 0;
		for (int j = 1; j < BOILER_START_J - 1; j++) {
			for (int i = 1; i < N - 1; i++) {
				int c = cell(i, j);
				if (zones[c] != ZoneKind.MAIN_CORRIDOR || guestHall[c] || isProtectedVestibule(i, j)) continue;

				int openCount = 0;
				int openDir = -1;
				for (int d = 0; d < 4; d++) {
					if (edge(c, d) == Edge.OPEN) {
						openCount++;
						openDir = d;
					}
				}
				if (openCount == 1 && openDir >= 0) {
					int neighbor = cell(i + DX[openDir], j + DZ[openDir]);
					if (zones[neighbor] == ZoneKind.MAIN_CORRIDOR && rng.nextInt(100) < 70) {
						zones[c] = ZoneKind.GUEST_ROOM;
						openEdge(c, openDir, Edge.DOOR);
						converted++;
					}
				}
			}
		}
		if (converted < 4) {
			for (int j = 1; j < BOILER_START_J - 1 && converted < 6; j++) {
				for (int i = 1; i < N - 1 && converted < 6; i++) {
					int c = cell(i, j);
					if (zones[c] != ZoneKind.MAIN_CORRIDOR || guestHall[c] || isProtectedVestibule(i, j)) continue;
					int openCount = 0;
					int openDir = -1;
					for (int d = 0; d < 4; d++) {
						if (edge(c, d) != Edge.WALL) {
							openCount++;
							openDir = d;
						}
					}
					if (openCount == 1 && openDir >= 0) {
						zones[c] = ZoneKind.GUEST_ROOM;
						openEdge(c, openDir, Edge.DOOR);
						converted++;
					}
				}
			}
		}

		// Upgrade adjacent Guest Room pairs into 2-cell Suites, 2-cell Public Restrooms, or Adjoining Rooms
		boolean madeRestroom = false;
		for (int j = 1; j < BOILER_START_J - 1; j++) {
			for (int i = 1; i < N - 1; i++) {
				int c = cell(i, j);
				if (zones[c] != ZoneKind.GUEST_ROOM) continue;
				for (int d : new int[] {EAST, SOUTH}) {
					int ni = i + DX[d], nj = j + DZ[d];
					int nc = cell(ni, nj);
					if (zones[nc] != ZoneKind.GUEST_ROOM || edge(c, d) != Edge.WALL) continue;
					if (roomId[c] < 0 && roomId[nc] < 0) {
						int roll = rng.nextInt(100);
						if (!madeRestroom || roll < 26) {
							int rrId = nextRoom++;
							zones[c] = ZoneKind.RESTROOM;
							zones[nc] = ZoneKind.RESTROOM;
							roomId[c] = rrId;
							roomId[nc] = rrId;
							openEdge(c, d, Edge.OPEN);
							madeRestroom = true;
						} else if (roll < 62) {
							int suiteId = nextRoom++;
							zones[c] = ZoneKind.SUITE_ROOM;
							zones[nc] = ZoneKind.SUITE_ROOM;
							roomId[c] = suiteId;
							roomId[nc] = suiteId;
							openEdge(c, d, Edge.OPEN);
						} else if (roll < 82) {
							openEdge(c, d, Edge.DOOR);
						}
					} else if (rng.nextInt(100) < 35) {
						openEdge(c, d, Edge.DOOR);
					}
					break;
				}
			}
		}

		// Convert a realistic share of single guest rooms into Back-of-House Linen Closets
		int linenCount = 0;
		int singleRooms = 0;
		for (int c = 0; c < N * BOILER_START_J; c++) {
			if (zones[c] == ZoneKind.GUEST_ROOM && roomId[c] < 0) singleRooms++;
		}
		for (int j = 1; j < BOILER_START_J - 1; j++) {
			for (int i = 1; i < N - 1; i++) {
				int c = cell(i, j);
				if (zones[c] != ZoneKind.GUEST_ROOM || roomId[c] >= 0) continue;
				if (singleRooms <= 2) break;
				if (linenCount == 0 || rng.nextInt(100) < 22) {
					zones[c] = ZoneKind.LINEN_CLOSET;
					linenCount++;
					singleRooms--;
				}
			}
		}
	}

	/** Cells i0..i1 of row j become a hall; every plain corridor cell above or below becomes a room off it. */
	private void carveGuestHall(int j, int i0, int i1) {
		for (int i = i0; i <= i1; i++) {
			if (zones[cell(i, j)] != ZoneKind.MAIN_CORRIDOR) return;
		}
		for (int i = i0; i <= i1; i++) {
			int c = cell(i, j);
			guestHall[c] = true;
			if (i > i0 || zones[cell(i - 1, j)] == ZoneKind.MAIN_CORRIDOR) openEdge(c, WEST, Edge.OPEN);
			if (i < i1 || zones[cell(i + 1, j)] == ZoneKind.MAIN_CORRIDOR) openEdge(c, EAST, Edge.OPEN);
			for (int d : new int[] {NORTH, SOUTH}) {
				int nj = j + DZ[d];
				if (nj < 0 || nj >= BOILER_START_J) continue;
				int room = cell(i, nj);
				if ((zones[room] != ZoneKind.MAIN_CORRIDOR && zones[room] != ZoneKind.GUEST_ROOM)
						|| guestHall[room] || isProtectedVestibule(i, nj)) continue;
				zones[room] = ZoneKind.GUEST_ROOM;
				for (int side = 0; side < 4; side++) openEdge(room, side, Edge.WALL);
				openEdge(c, d, Edge.DOOR);
			}
		}
	}

	private static boolean isProtectedVestibule(int i, int j) {
		return (i == 7 && (j == 4 || j == 10))
				|| (j == 7 && (i == 4 || i == 10))
				|| (j == 10 && (i == 2 || i == 13));
	}

	private void ensureFullConnectivity() {
		while (true) {
			boolean[] visited = new boolean[N * N];
			int[] queue = new int[N * N];
			int head = 0, tail = 0;
			int start = cell(7, 7);
			visited[start] = true;
			queue[tail++] = start;
			while (head < tail) {
				int c = queue[head++];
				int i = c % N, j = c / N;
				for (int d = 0; d < 4; d++) {
					if (edge(c, d) == Edge.WALL) continue;
					int ni = i + DX[d], nj = j + DZ[d];
					if (ni < 0 || ni >= N || nj < 0 || nj >= N) continue;
					int nc = cell(ni, nj);
					if (!visited[nc]) {
						visited[nc] = true;
						queue[tail++] = nc;
					}
				}
			}
			if (tail == N * N) return;

			boolean bridged = false;
			for (int c = 0; c < N * N && !bridged; c++) {
				if (!visited[c] || isIsolatedSpecial(zones[c])) continue;
				int i = c % N, j = c / N;
				for (int d = 0; d < 4; d++) {
					int ni = i + DX[d], nj = j + DZ[d];
					if (ni < 0 || ni >= N || nj < 0 || nj >= N) continue;
					int nc = cell(ni, nj);
					if (visited[nc] || isIsolatedSpecial(zones[nc])) continue;
					if (!canSpanBetween(c, d, nc)) continue;
					Edge link = zones[c].isBoiler() != zones[nc].isBoiler()
							? Edge.IRON_DOOR
							: (zones[nc].isRoomLike() || zones[c].isRoomLike() ? Edge.DOOR : Edge.OPEN);
					openEdge(c, d, link);
					bridged = true;
					break;
				}
			}
			if (!bridged) {
				for (int c = 0; c < N * N; c++) {
					if (!visited[c]) {
						int i = c % N, j = c / N;
						for (int d = 0; d < 4; d++) {
							int ni = i + DX[d], nj = j + DZ[d];
							if (ni >= 0 && ni < N && nj >= 0 && nj < N && visited[cell(ni, nj)]) {
								openEdge(c, d, Edge.OPEN);
								bridged = true;
								break;
							}
						}
						if (bridged) break;
					}
				}
			}
		}
	}

	private static boolean isIsolatedSpecial(ZoneKind z) {
		return z == ZoneKind.BOILER_PIT || z == ZoneKind.FURNACE_ROOM || z == ZoneKind.DESCENT;
	}

	private void placeExits(SplittableRandom rng, int liftI, int liftJ) {
		int liftCell = cell(liftI, liftJ);
		int liftDir = -1;
		for (int d : new int[] {NORTH, SOUTH, WEST, EAST}) {
			if (edge(liftCell, d) == Edge.WALL) {
				liftDir = d;
				break;
			}
		}
		if (liftDir < 0) liftDir = NORTH;
		exits.add(new PlacedExit(liftCell, liftDir, Level5Exit.ELEVATOR_3));
		addMaintenanceLift();

		List<PlacedExit> stairCandidates = new ArrayList<>();
		for (int j = 1; j < BOILER_START_J - 1; j++) {
			for (int i = 1; i < N - 1; i++) {
				int c = cell(i, j);
				if (zones[c] != ZoneKind.MAIN_CORRIDOR || guestHall[c]) continue;
				for (int d = 0; d < 4; d++) {
					if (edge(c, d) == Edge.WALL) {
						stairCandidates.add(new PlacedExit(c, d, Level5Exit.STAIRS_4));
						break;
					}
				}
			}
		}
		if (!stairCandidates.isEmpty()) {
			exits.add(stairCandidates.get(rng.nextInt(stairCandidates.size())));
		} else {
			for (int j = 0; j < BOILER_START_J; j++) {
				for (int i = 0; i < N; i++) {
					int c = cell(i, j);
					if (zones[c] != ZoneKind.MAIN_CORRIDOR) continue;
					for (int d = 0; d < 4; d++) {
						if (edge(c, d) == Edge.WALL) {
							exits.add(new PlacedExit(c, d, Level5Exit.STAIRS_4));
							return;
						}
					}
				}
			}
		}
	}

	private void addMaintenanceLift() {
		for (int i = 5; i <= 8; i++) {
			for (int d : new int[] {SOUTH, NORTH}) {
				if (edge(cell(i, 14), d) == Edge.WALL) {
					exits.add(new PlacedExit(cell(i, 14), d, Level5Exit.ELEVATOR_3));
					return;
				}
			}
		}
	}

	private void assignCorridorVariantsAndAnomalies(SplittableRandom rng) {
		boolean[] hasExit = new boolean[N * N];
		for (PlacedExit pe : exits) hasExit[pe.cell()] = true;

		for (int j = 1; j < N - 1; j++) {
			for (int i = 1; i < N - 1; i++) {
				int c = cell(i, j);
				if (hasExit[c] || guestHall[c]) continue;
				ZoneKind z = zones[c];
				if (z == ZoneKind.MAIN_CORRIDOR) {
					if (isProtectedVestibule(i, j)) continue;
					boolean nOpen = edge(c, NORTH) == Edge.OPEN;
					boolean sOpen = edge(c, SOUTH) == Edge.OPEN;
					boolean eOpen = edge(c, EAST) == Edge.OPEN;
					boolean wOpen = edge(c, WEST) == Edge.OPEN;
					boolean straightNS = nOpen && sOpen && !eOpen && !wOpen;
					boolean straightEW = eOpen && wOpen && !nOpen && !sOpen;
					int openCount = (nOpen ? 1 : 0) + (sOpen ? 1 : 0) + (eOpen ? 1 : 0) + (wOpen ? 1 : 0);
					boolean lCorner = openCount == 2 && !straightNS && !straightEW;

					int roll = rng.nextInt(100);
					if ((straightNS || straightEW) && roll < 22) {
						variants[c] = CorridorVariant.JOGGED;
					} else if (lCorner && roll < 32) {
						variants[c] = CorridorVariant.CURVED_CORNER;
					} else if ((straightNS || straightEW || openCount == 1) && hasSolidWall(c) && roll >= 55 && roll < 75) {
						variants[c] = CorridorVariant.ALCOVE;
					} else if (hasSolidWall(c) && roll >= 86) {
						for (int d = 0; d < 4; d++) {
							if (edge(c, d) == Edge.WALL) {
								brickedDoorDir[c] = d;
								break;
							}
						}
					}
				} else if (z == ZoneKind.BOILER_WALKWAY) {
					boolean nOpen = edge(c, NORTH) == Edge.OPEN;
					boolean sOpen = edge(c, SOUTH) == Edge.OPEN;
					boolean eOpen = edge(c, EAST) == Edge.OPEN;
					boolean wOpen = edge(c, WEST) == Edge.OPEN;
					boolean straight = (nOpen && sOpen && !eOpen && !wOpen) || (eOpen && wOpen && !nOpen && !sOpen);
					boolean touchesIron = edge(c, NORTH) == Edge.IRON_DOOR || edge(c, SOUTH) == Edge.IRON_DOOR
							|| edge(c, EAST) == Edge.IRON_DOOR || edge(c, WEST) == Edge.IRON_DOOR;
					boolean adjSpecial = touchesZone(i, j, ZoneKind.BOILER_PIT) || touchesZone(i, j, ZoneKind.DESCENT);
					if (straight && !touchesIron && !adjSpecial && rng.nextInt(100) < 22) {
						variants[c] = CorridorVariant.CRAWLSPACE;
					}
				}
			}
		}
	}

	private boolean hasSolidWall(int c) {
		return edge(c, NORTH) == Edge.WALL || edge(c, SOUTH) == Edge.WALL
				|| edge(c, EAST) == Edge.WALL || edge(c, WEST) == Edge.WALL;
	}

	private boolean touchesZone(int i, int j, ZoneKind z) {
		for (int d = 0; d < 4; d++) {
			int ni = i + DX[d], nj = j + DZ[d];
			if (ni >= 0 && ni < N && nj >= 0 && nj < N && zones[cell(ni, nj)] == z) return true;
		}
		return false;
	}

	static int cell(int i, int j) {
		return j * N + i;
	}

	Edge edge(int cell, int dir) {
		return edges[cell * 4 + dir];
	}

	private void setEdgeOneWay(int cell, int dir, Edge kind) {
		edges[cell * 4 + dir] = kind;
	}

	private void openEdge(int cell, int dir, Edge kind) {
		edges[cell * 4 + dir] = kind;
		int i = cell % N, j = cell / N;
		int ni = i + DX[dir], nj = j + DZ[dir];
		if (ni >= 0 && ni < N && nj >= 0 && nj < N) {
			edges[cell(ni, nj) * 4 + (dir ^ 2)] = kind;
		}
	}

	private static int find(int[] parent, int x) {
		while (parent[x] != x) {
			parent[x] = parent[parent[x]];
			x = parent[x];
		}
		return x;
	}

	private static void union(int[] parent, int a, int b) {
		int ra = find(parent, a), rb = find(parent, b);
		if (ra != rb) parent[ra] = rb;
	}

	private static void shuffle(SplittableRandom rng, List<int[]> list) {
		for (int i = list.size() - 1; i > 0; i--) {
			int j = rng.nextInt(i + 1);
			int[] tmp = list.get(i);
			list.set(i, list.get(j));
			list.set(j, tmp);
		}
	}
}
