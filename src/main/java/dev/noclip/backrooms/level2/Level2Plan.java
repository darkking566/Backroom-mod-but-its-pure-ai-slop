package dev.noclip.backrooms.level2;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The plan of one 80x80 region of tunnels: a 16x16 grid of 5-block cells carved into a maze that likes to keep
 * going straight, a few rooms set into it, and what is set into the tunnel walls (room doors, exits, windows).
 * Regions join up through three openings on every edge, worked out the same way from both sides.
 */
final class Level2Plan {
	static final int N = 16, CELL = 5, SIZE = N * CELL;
	/** Directions: index into dx/dz, and bit (1 << d) in open[]. */
	static final int NORTH = 0, EAST = 1, SOUTH = 2, WEST = 3;
	static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
	static final int HOT_RADIUS = 14;
	static final int COLD_RADIUS = 12;
	static final int GAS_RADIUS = 10;
	private static final int EDGE_OPENINGS = 3;
	private static final int PLAN = 201, EDGE = 202, HALLS = 212, DEEP = 213, LATE = 214, FOLD = 215;
	static final int UTILITY_PHASE1_SALT = 217;
	static final int UTILITY_PHASE2_SALT = 219;
	private static final int MAX_HALLS = 2;
	private static final ConcurrentHashMap<Key, Level2Plan> CACHE = new ConcurrentHashMap<>();

	enum RoomKind {
		/** Bare four walls, usually dark. */
		EMPTY,
		/** Crates, oil drums, dismantled parts. */
		STORAGE,
		/** Rows of machine cabinets. */
		MACHINES,
		/** No light, no sound: the doorway is the only light there is. */
		VOID,
		/** B.N.T.G. Office Area EL3A outpost: lit, safe, stocked with supplies and terminals. */
		EL3A,
		/** Ancient Macchina ruins: brick & copper machinery with blue pulsing lights. */
		MACCHINA,
		/** Open to the tunnels: columns of bundled pipes from floor to ceiling. */
		PIPE_HALL,
		/** Open at the ends: two long corridors with pipes and bars between them. */
		TWIN_RUN,
		/** Open on every side: a ring of corridor round one great block of machinery. */
		BOILER_LOOP,
		/** Open: one cell wide and ten long, wall to wall, thick pipes along both sides. */
		TRUNK,
		/** A bare room behind doors, bent round a corner. */
		L_ROOM,
		/** Open on every side: a walkway round a pit three blocks down, pumps and standing water in it. */
		SUMP,
		/** Open on every side: the roof up at 44, crossed catwalks half way, a ladder to each. */
		CATWALK_HALL,
		/** The Zero Boiler's well, the middle of its region; see {@link Level2Boiler}. */
		BOILER_SHAFT,
		/** Phase 1 realistic utility rooms: twin booster pumps, valve control dispatch, water treatment. */
		BOOSTER_PUMP_ROOM,
		VALVE_CONTROL_ROOM,
		WATER_TREATMENT_ROOM,
		/** Phase 2 realistic utility rooms: maintenance shop, crew duty booth, steam manifold station. */
		MAINTENANCE_SHOP,
		CREW_BOOTH,
		STEAM_MANIFOLD_ROOM;

		/** Halls are part of the tunnels: no doors, lamps like a tunnel's. */
		boolean hall() {
			return this == PIPE_HALL || this == TWIN_RUN || this == BOILER_LOOP || this == TRUNK || this == SUMP || this == CATWALK_HALL || this == BOILER_SHAFT;
		}

		boolean utilityPhase1() {
			return this == BOOSTER_PUMP_ROOM || this == VALVE_CONTROL_ROOM || this == WATER_TREATMENT_ROOM;
		}

		boolean utilityPhase2() {
			return this == MAINTENANCE_SHOP || this == CREW_BOOTH || this == STEAM_MANIFOLD_ROOM;
		}

		boolean utility() {
			return utilityPhase1() || utilityPhase2();
		}

		boolean renovated() {
			return this == STORAGE || this == MACHINES || this == L_ROOM;
		}
	}

	enum Feature {
		NONE, DOOR, LOCKED_DOOR, EXIT, WINDOW
	}

	record Room(int i, int j, int w, int h, RoomKind kind, boolean lit) {
		int x0() {
			return i * CELL;
		}

		int z0() {
			return j * CELL;
		}

		int x1() {
			return (i + w) * CELL - 1;
		}

		int z1() {
			return (j + h) * CELL - 1;
		}
	}

	record Key(long seed, int rx, int rz) {
	}

	/** Open sides of each cell, as bits 1 << direction. */
	final byte[] open = new byte[N * N];
	final int[] roomOf = new int[N * N];
	final List<Room> rooms = new ArrayList<>();
	/** What is set into each cell's wall on each side: index cell * 4 + direction. */
	final Feature[] features = new Feature[N * N * 4];
	final Level2Exit[] exits = new Level2Exit[N * N * 4];
	/** Local block positions (z * SIZE + x) of the gaps in room walls behind room doors. */
	final List<Integer> doorways = new ArrayList<>();
	/** Local block position of the middle of the hot, cold, and burst-pipe gas zones, or -1. */
	int hotX = -1, hotZ = -1;
	int coldX = -1, coldZ = -1;
	int gasX = -1, gasZ = -1;
	/** The cell whose wall holds the door to 811, or -1. */
	int bladeCell = -1;
	/** Whether this region hosts an Office Area EL3A outpost (and thus B.N.T.G. narrow-gauge rails). */
	boolean hasEl3a;
	/**
	 * Earlier wanderers' marks (Wikidot: the standard exits are "often marked by earlier wanderers' signs"): in cells
	 * near a door marked 1, 3 or 4, the way to go towards it (a direction), or -1; and which door.
	 */
	final byte[] markTo = new byte[N * N];
	final Level2Exit[] markFor = new Level2Exit[N * N];
	static final int MARK_DEPTH = 7;

	/**
	 * A crawlway under a straight run of tunnel, from the manhole in cell underCell to the one underLength - 1 cells
	 * further along underAxis (0 along X, 1 along Z); and the dead end whose back is a shaft down. -1 for none.
	 */
	int underCell = -1, underAxis, underLength;
	int shaftCell = -1;
	/** The cell of tunnel folded into Level 38, or -1; and the wall (a direction) its warning is written on. */
	int foldCell = -1, foldWall;

	static Level2Plan of(long seed, int rx, int rz) {
		// Chunks are generated on several threads; plans are cheap, so a full cache is simply dropped.
		if (CACHE.size() > 512) CACHE.clear();
		return CACHE.computeIfAbsent(new Key(seed, rx, rz), key -> new Level2Plan(seed, rx, rz));
	}

	private Level2Plan(long seed, int rx, int rz) {
		SplittableRandom random = new SplittableRandom(Level2Layout.hash(seed, rx, rz, PLAN));
		Arrays.fill(roomOf, -1);
		Arrays.fill(features, Feature.NONE);
		if (Level2Boiler.at(seed, rx, rz)) {
			// The well is the whole middle: tunnels round it, and nothing else in the region.
			rooms.add(new Room(Level2Boiler.CELL0, Level2Boiler.CELL0, Level2Boiler.CELLS, Level2Boiler.CELLS, RoomKind.BOILER_SHAFT, true));
			for (int a = 0; a < Level2Boiler.CELLS; a++) {
				for (int b = 0; b < Level2Boiler.CELLS; b++) roomOf[cell(Level2Boiler.CELL0 + a, Level2Boiler.CELL0 + b)] = 0;
			}
			carveMaze(random);
			addLoops(random);
			openEdges(seed, rx, rz);
			openHalls(random);
			placeMarks();
			return;
		}
		placeRooms(random);
		// Halls draw from their own stream, so the rooms stay where they were without them.
		SplittableRandom halls = new SplittableRandom(Level2Layout.hash(seed, rx, rz, HALLS));
		placeHalls(halls);
		placeUtilityPhase1Rooms(seed, rx, rz, new SplittableRandom(Level2Layout.hash(seed, rx, rz, UTILITY_PHASE1_SALT)));
		placeUtilityPhase2Rooms(seed, rx, rz, new SplittableRandom(Level2Layout.hash(seed, rx, rz, UTILITY_PHASE2_SALT)));
		carveMaze(random);
		addLoops(random);
		openEdges(seed, rx, rz);
		openHalls(halls);
		placeRoomDoors(random);
		placeHotZone(random);
		placeExits(random);
		placeWindows(random);
		placeMarks();
		placeLateExits(new SplittableRandom(Level2Layout.hash(seed, rx, rz, LATE)));
		placeFold(new SplittableRandom(Level2Layout.hash(seed, rx, rz, FOLD)));
		placeColdZone(random);
		placeGasZone(random);
		SplittableRandom deep = new SplittableRandom(Level2Layout.hash(seed, rx, rz, DEEP));
		placeUndercroft(seed, rx, rz, deep);
		placeShaft(seed, rx, rz, deep);
	}

	/** Whether a manhole or shaft would trip over a cell's floor, walls or air. */
	boolean quiet(long seed, int rx, int rz, int c) {
		for (int d = 0; d < 4; d++) {
			if (features[c * 4 + d] != Feature.NONE) return false;
		}
		int i = c % N, j = c / N;
		if (markTo[c] >= 0 || Level2Layout.isRailCell(this, i, j)) return false;
		if (Level2Layout.isOfficePatch(seed, rx * SIZE + i * CELL, rz * SIZE + j * CELL)) return false;
		return bladeCell < 0 || Math.abs(i - bladeCell % N) + Math.abs(j - bladeCell / N) > Level2Layout.BLADE_TRAIL;
	}

	/**
	 * Out of reach of heat, cold and gas, which are felt by x and z alone. Three cells in from the edge, so the
	 * zones of the next region cannot reach either.
	 */
	boolean calm(int c) {
		int i = c % N, j = c / N;
		if (roomOf[c] >= 0 || i < 3 || j < 3 || i > N - 4 || j > N - 4) return false;
		int x = i * CELL + 2, z = j * CELL + 2;
		return !within(x, z, hotX, hotZ, HOT_RADIUS) && !within(x, z, coldX, coldZ, COLD_RADIUS) && !within(x, z, gasX, gasZ, GAS_RADIUS);
	}

	static boolean within(int x, int z, int zx, int zz, int radius) {
		return zx >= 0 && Math.abs(x - zx) + Math.abs(z - zz) <= radius + 3;
	}

	private void placeUndercroft(long seed, int rx, int rz, SplittableRandom random) {
		// Drawn more often than wanted: fewer than half the regions that try have a run that fits (about one in five do).
		if (random.nextInt(100) >= 42) return;
		for (int attempt = 0; attempt < 200; attempt++) {
			int c = random.nextInt(N * N);
			int axis = straightAxis(c);
			if (axis < 0 || !calm(c) || !quiet(seed, rx, rz, c)) continue;
			int length = 1, longest = 1;
			while (length < 5) {
				int next = c + (axis == 0 ? 1 : N) * length;
				if (next >= N * N || straightAxis(next) != axis || !calm(next)) break;
				length++;
				// Only the two ends open up; the cells between just have the crawlway under them.
				if (quiet(seed, rx, rz, next)) longest = length;
			}
			if (longest < 3) continue;
			underCell = c;
			underAxis = axis;
			underLength = longest;
			return;
		}
	}

	private void placeShaft(long seed, int rx, int rz, SplittableRandom random) {
		if (random.nextInt(100) >= 12) return;
		for (int attempt = 0; attempt < 400; attempt++) {
			int c = random.nextInt(N * N);
			if (openings(c) != 1 || !calm(c) || !quiet(seed, rx, rz, c)) continue;
			shaftCell = c;
			return;
		}
	}

	/** Whether a manhole opens in cell c. */
	boolean manhole(int c) {
		return underCell >= 0 && (c == underCell || c == underCell + (underAxis == 0 ? 1 : N) * (underLength - 1));
	}

	static int cell(int i, int j) {
		return j * N + i;
	}

	static int opposite(int d) {
		return (d + 2) & 3;
	}

	boolean isOpen(int cell, int d) {
		return (open[cell] & (1 << d)) != 0;
	}

	int openings(int cell) {
		return Integer.bitCount(open[cell]);
	}

	/** -1 unless the cell is a straight run: 0 along X (open east and west), 1 along Z. */
	int straightAxis(int cell) {
		int o = open[cell];
		if (o == ((1 << EAST) | (1 << WEST))) return 0;
		if (o == ((1 << NORTH) | (1 << SOUTH))) return 1;
		return -1;
	}

	Feature feature(int cell, int d) {
		return features[cell * 4 + d];
	}

	private boolean inside(int i, int j) {
		return i >= 0 && j >= 0 && i < N && j < N;
	}

	// Rooms stay off the edge rows (the edges carry the openings to the next region) and apart from each other,
	// so the maze around them stays in one piece.
	private void placeRooms(SplittableRandom random) {
		int wanted = 2 + random.nextInt(3);
		for (int attempt = 0; attempt < 40 && rooms.size() < wanted; attempt++) {
			int w = 2 + random.nextInt(2), h = 2 + random.nextInt(2);
			int i = 1 + random.nextInt(N - 1 - w), j = 1 + random.nextInt(N - 1 - h);
			if (!free(i - 1, j - 1, w + 2, h + 2)) continue;
			int roll = random.nextInt(100);
			RoomKind kind;
			if (!hasEl3a && roll < 14) {
				kind = RoomKind.EL3A;
				hasEl3a = true;
			} else if (roll < 22) {
				kind = RoomKind.MACCHINA;
			} else if (roll < 48) {
				kind = RoomKind.EMPTY;
			} else if (roll < 74) {
				kind = RoomKind.STORAGE;
			} else if (roll < 92) {
				kind = RoomKind.MACHINES;
			} else {
				kind = RoomKind.VOID;
			}
			boolean lit = kind == RoomKind.EL3A || kind == RoomKind.MACCHINA || (kind != RoomKind.VOID && random.nextInt(100) < 45);
			rooms.add(new Room(i, j, w, h, kind, lit));
			for (int a = i; a < i + w; a++) {
				for (int b = j; b < j + h; b++) roomOf[cell(a, b)] = rooms.size() - 1;
			}
		}
	}

	// At most two to a region, each kind with its own odds; they keep the same distance from everything as rooms do.
	private void placeHalls(SplittableRandom random) {
		RoomKind[] kinds = {RoomKind.PIPE_HALL, RoomKind.TWIN_RUN, RoomKind.BOILER_LOOP, RoomKind.TRUNK, RoomKind.L_ROOM,
				RoomKind.SUMP, RoomKind.CATWALK_HALL};
		int[] odds = {25, 25, 20, 20, 15, 15, 12};
		int[][] size = {{3, 3}, {2, 5}, {3, 3}, {1, 10}, {3, 3}, {3, 3}, {3, 3}};
		int first = random.nextInt(kinds.length), placed = 0;
		for (int n = 0; n < kinds.length && placed < MAX_HALLS; n++) {
			int k = (first + n) % kinds.length;
			if (random.nextInt(100) >= odds[k]) continue;
			for (int attempt = 0; attempt < 40; attempt++) {
				boolean turned = random.nextBoolean();
				int w = size[k][turned ? 1 : 0], h = size[k][turned ? 0 : 1];
				int i = 1 + random.nextInt(N - 1 - w), j = 1 + random.nextInt(N - 1 - h);
				if (!free(i - 1, j - 1, w + 2, h + 2)) continue;
				boolean lit = kinds[k].hall() || random.nextInt(100) < 45;
				rooms.add(new Room(i, j, w, h, kinds[k], lit));
				for (int a = i; a < i + w; a++) {
					for (int b = j; b < j + h; b++) roomOf[cell(a, b)] = rooms.size() - 1;
				}
				placed++;
				break;
			}
		}
	}

	/** Inserts 2-4 Phase 1 realistic utility rooms from an independent RNG stream after halls and before maze carving. */
	private void placeUtilityPhase1Rooms(long seed, int rx, int rz, SplittableRandom random) {
		RoomKind[] kinds = {RoomKind.BOOSTER_PUMP_ROOM, RoomKind.VALVE_CONTROL_ROOM, RoomKind.WATER_TREATMENT_ROOM};
		int wanted = 2 + random.nextInt(3);
		int first = random.nextInt(kinds.length);
		for (int slot = 0; slot < wanted; slot++) {
			RoomKind kind = slot < kinds.length ? kinds[(first + slot) % kinds.length] : kinds[random.nextInt(kinds.length)];
			int w = 2, h = 2;
			if (kind == RoomKind.VALVE_CONTROL_ROOM) {
				int shapeRoll = random.nextInt(100);
				if (shapeRoll < 20) {
					w = 2;
					h = 1;
				} else if (shapeRoll < 40) {
					w = 1;
					h = 2;
				}
			}
			for (int attempt = 0; attempt < 40; attempt++) {
				int i = 1 + random.nextInt(N - 1 - w), j = 1 + random.nextInt(N - 1 - h);
				if (!free(i - 1, j - 1, w + 2, h + 2)) continue;
				int variant = Level2UtilityRooms.variant(seed, rx, rz, i, j);
				boolean lit = variant != 2;
				rooms.add(new Room(i, j, w, h, kind, lit));
				for (int a = i; a < i + w; a++) {
					for (int b = j; b < j + h; b++) roomOf[cell(a, b)] = rooms.size() - 1;
				}
				break;
			}
		}
	}

	/** Inserts 2-3 Phase 2 realistic utility rooms from an independent RNG stream after Phase 1 and before maze carving. */
	private void placeUtilityPhase2Rooms(long seed, int rx, int rz, SplittableRandom random) {
		RoomKind[] kinds = {RoomKind.MAINTENANCE_SHOP, RoomKind.CREW_BOOTH, RoomKind.STEAM_MANIFOLD_ROOM};
		int wanted = 2 + random.nextInt(2);
		int first = random.nextInt(kinds.length);
		for (int slot = 0; slot < wanted; slot++) {
			RoomKind kind = slot < kinds.length ? kinds[(first + slot) % kinds.length] : kinds[random.nextInt(kinds.length)];
			int w = 2, h = 2;
			if (kind == RoomKind.CREW_BOOTH) {
				if (random.nextBoolean()) {
					w = 2;
					h = 1;
				} else {
					w = 1;
					h = 2;
				}
			}
			for (int attempt = 0; attempt < 40; attempt++) {
				int i = 1 + random.nextInt(N - 1 - w), j = 1 + random.nextInt(N - 1 - h);
				if (!free(i - 1, j - 1, w + 2, h + 2)) continue;
				int variant = Level2UtilityRooms.variant(seed, rx, rz, i, j);
				boolean lit = variant != 2;
				rooms.add(new Room(i, j, w, h, kind, lit));
				for (int a = i; a < i + w; a++) {
					for (int b = j; b < j + h; b++) roomOf[cell(a, b)] = rooms.size() - 1;
				}
				break;
			}
		}
	}

	/** The ways into the halls: gaps as wide as a tunnel, no door. */
	private void openHalls(SplittableRandom random) {
		for (Room room : rooms) {
			if (!room.kind().hall()) continue;
			int i = room.i(), j = room.j(), w = room.w(), h = room.h();
			boolean alongX = w > h;
			switch (room.kind()) {
				// One end each: the two corridors meet there.
				case TWIN_RUN -> {
					if (alongX) {
						openHall(i, j + random.nextInt(h), WEST);
						openHall(i + w - 1, j + random.nextInt(h), EAST);
					} else {
						openHall(i + random.nextInt(w), j, NORTH);
						openHall(i + random.nextInt(w), j + h - 1, SOUTH);
					}
				}
				case TRUNK -> {
					if (alongX) {
						openHall(i, j, WEST);
						openHall(i + w - 1, j, EAST);
						openHall(i + 3, j, NORTH);
						openHall(i + 6, j, SOUTH);
					} else {
						openHall(i, j, NORTH);
						openHall(i, j + h - 1, SOUTH);
						openHall(i, j + 3, WEST);
						openHall(i, j + 6, EAST);
					}
				}
				// Two ways in from each side.
				case BOILER_SHAFT -> {
					for (int k : new int[] {2, 7}) {
						openHall(i + k, j, NORTH);
						openHall(i + k, j + h - 1, SOUTH);
						openHall(i, j + k, WEST);
						openHall(i + w - 1, j + k, EAST);
					}
				}
				default -> {
					openHall(i + 1, j, NORTH);
					openHall(i + 1, j + h - 1, SOUTH);
					openHall(i, j + 1, WEST);
					openHall(i + w - 1, j + 1, EAST);
				}
			}
		}
	}

	/** Opens hall cell (a, b) on its side `side` into the tunnel cell beyond. */
	private void openHall(int a, int b, int side) {
		int outside = cell(a + DX[side], b + DZ[side]), toward = opposite(side);
		open[outside] |= (byte) (1 << toward);
		// The three blocks across the tunnel, one step into the hall.
		int x = (outside % N) * CELL + 2 + DX[toward] * 3, z = (outside / N) * CELL + 2 + DZ[toward] * 3;
		for (int k = -1; k <= 1; k++) doorways.add((z + DX[toward] * k) * SIZE + x + DZ[toward] * k);
	}

	/** Whether the cell on side d of cell c is a trunk, which has no wall of its own behind that side. */
	private boolean facesTrunk(int c, int d) {
		int a = c % N + DX[d], b = c / N + DZ[d];
		return inside(a, b) && roomOf[cell(a, b)] >= 0 && rooms.get(roomOf[cell(a, b)]).kind() == RoomKind.TRUNK;
	}

	/** An L-shaped room's missing quarter: local block (u, v) of its 15x15. */
	static boolean cutAway(Room room, int u, int v) {
		int turn = (room.i() + 2 * room.j()) & 3;
		int last = 3 * CELL - 1;
		return ((turn & 1) == 0 ? u : last - u) >= 7 && ((turn & 2) == 0 ? v : last - v) >= 7;
	}

	private boolean free(int i, int j, int w, int h) {
		for (int a = i; a < i + w; a++) {
			for (int b = j; b < j + h; b++) {
				if (inside(a, b) && roomOf[cell(a, b)] >= 0) return false;
			}
		}
		return true;
	}

	private void connect(int c, int d) {
		int i = c % N, j = c / N;
		open[c] |= (byte) (1 << d);
		open[cell(i + DX[d], j + DZ[d])] |= (byte) (1 << opposite(d));
	}

	private boolean mazeCell(int i, int j) {
		return inside(i, j) && roomOf[cell(i, j)] < 0;
	}

	// A depth-first maze that keeps the way it was going most of the time, for the long runs of tunnel.
	private void carveMaze(SplittableRandom random) {
		boolean[] seen = new boolean[N * N];
		int[] came = new int[N * N];
		int[] stack = new int[N * N];
		int start;
		do {
			start = random.nextInt(N * N);
		} while (roomOf[start] >= 0);
		int top = 0;
		stack[top++] = start;
		seen[start] = true;
		came[start] = -1;
		int[] choices = new int[4];
		while (top > 0) {
			int c = stack[top - 1];
			int i = c % N, j = c / N, count = 0;
			boolean ahead = false;
			for (int d = 0; d < 4; d++) {
				int a = i + DX[d], b = j + DZ[d];
				if (!mazeCell(a, b) || seen[cell(a, b)]) continue;
				choices[count++] = d;
				if (d == came[c]) ahead = true;
			}
			if (count == 0) {
				top--;
				continue;
			}
			int d = ahead && random.nextInt(100) < 72 ? came[c] : choices[random.nextInt(count)];
			connect(c, d);
			int next = cell(i + DX[d], j + DZ[d]);
			seen[next] = true;
			came[next] = d;
			stack[top++] = next;
		}
	}

	// A few extra openings, for the intersections.
	private void addLoops(SplittableRandom random) {
		for (int c = 0; c < N * N; c++) {
			int i = c % N, j = c / N;
			if (roomOf[c] >= 0) continue;
			for (int d : new int[] {EAST, SOUTH}) {
				if (!mazeCell(i + DX[d], j + DZ[d]) || isOpen(c, d)) continue;
				if (random.nextInt(100) < 7) connect(c, d);
			}
		}
	}

	private void openEdges(long seed, int rx, int rz) {
		for (int k : edgeOpenings(seed, rx, rz, EAST)) open[cell(N - 1, k)] |= 1 << EAST;
		for (int k : edgeOpenings(seed, rx - 1, rz, EAST)) open[cell(0, k)] |= 1 << WEST;
		for (int k : edgeOpenings(seed, rx, rz, SOUTH)) open[cell(k, N - 1)] |= 1 << SOUTH;
		for (int k : edgeOpenings(seed, rx, rz - 1, SOUTH)) open[cell(k, 0)] |= 1 << NORTH;
	}

	/** Where the east (or south) edge of a region opens into the next one; both sides ask the same question. */
	private static int[] edgeOpenings(long seed, int rx, int rz, int side) {
		SplittableRandom random = new SplittableRandom(Level2Layout.hash(seed, rx, rz, EDGE + side));
		int[] picked = new int[EDGE_OPENINGS];
		int count = 0;
		while (count < EDGE_OPENINGS) {
			int k = 1 + random.nextInt(N - 2);
			boolean taken = false;
			for (int n = 0; n < count; n++) taken |= picked[n] == k;
			if (!taken) picked[count++] = k;
		}
		return picked;
	}

	private void placeRoomDoors(SplittableRandom random) {
		for (int r = 0; r < rooms.size(); r++) {
			Room room = rooms.get(r);
			if (room.kind().hall()) continue;
			List<int[]> walls = new ArrayList<>();
			for (int a = room.i(); a < room.i() + room.w(); a++) {
				for (int b = room.j(); b < room.j() + room.h(); b++) {
					for (int d = 0; d < 4; d++) {
						int ma = a - DX[d], mb = b - DZ[d];
						// From maze cell (ma, mb), looking d, is room cell (a, b).
						// No door into the quarter an L-shaped room is missing.
						boolean solid = room.kind() == RoomKind.L_ROOM && cutAway(room, (a - room.i()) * CELL + 2, (b - room.j()) * CELL + 2);
						if (mazeCell(ma, mb) && !solid) walls.add(new int[] {cell(ma, mb), d, a, b});
					}
				}
			}
			int doors = room.kind() == RoomKind.EL3A || random.nextInt(100) < 30 ? 2 : 1;
			for (int n = 0; n < doors && !walls.isEmpty(); n++) {
				int[] wall = walls.remove(random.nextInt(walls.size()));
				int c = wall[0], d = wall[1];
				if (features[c * 4 + d] != Feature.NONE) continue;
				boolean unlocked = room.kind() == RoomKind.EL3A || room.kind() == RoomKind.MACCHINA || room.kind().utility() || random.nextInt(100) < 55;
				features[c * 4 + d] = unlocked ? Feature.DOOR : Feature.LOCKED_DOOR;
				int i = c % N, j = c / N;
				// The middle of the cell's wall on side d, then one step on into the room's own wall.
				int x = i * CELL + 2 + DX[d] * 3, z = j * CELL + 2 + DZ[d] * 3;
				doorways.add(z * SIZE + x);
			}
		}
	}

	private void placeHotZone(SplittableRandom random) {
		if (random.nextInt(100) >= 35) return;
		int c;
		do {
			c = random.nextInt(N * N);
		} while (roomOf[c] >= 0);
		hotX = c % N * CELL + 2;
		hotZ = c / N * CELL + 2;
	}

	private void placeColdZone(SplittableRandom random) {
		if (random.nextInt(100) >= 28) return;
		for (int attempt = 0; attempt < 24; attempt++) {
			int c = random.nextInt(N * N);
			if (roomOf[c] >= 0) continue;
			int x = c % N * CELL + 2, z = c / N * CELL + 2;
			if (hotX >= 0 && Math.abs(x - hotX) + Math.abs(z - hotZ) <= HOT_RADIUS + COLD_RADIUS) continue;
			coldX = x;
			coldZ = z;
			return;
		}
	}

	private void placeGasZone(SplittableRandom random) {
		if (random.nextInt(100) >= 28) return;
		for (int attempt = 0; attempt < 24; attempt++) {
			int c = random.nextInt(N * N);
			if (roomOf[c] >= 0) continue;
			gasX = c % N * CELL + 2;
			gasZ = c / N * CELL + 2;
			return;
		}
	}

	private void placeExits(SplittableRandom random) {
		for (Level2Exit exit : Level2Exit.values()) {
			if (!exit.late()) placeExit(random, exit);
		}
	}

	/** The exits added later draw from their own stream, so the older exits, windows and marks stay where they were. */
	private void placeLateExits(SplittableRandom random) {
		for (Level2Exit exit : Level2Exit.values()) {
			if (exit.late()) placeExit(random, exit);
		}
	}

	/**
	 * Level 38 (Wikidot: wanderers may "suddenly and seamlessly" find themselves there while walking Level 2): in about
	 * a third of regions one plain stretch of straight tunnel is folded into it. Walk through its middle and you are
	 * gone (Level2Wanders); a warning is written on its wall (Level2ExitSigns).
	 */
	private void placeFold(SplittableRandom random) {
		if (random.nextDouble() >= Level2Exit.findability(38)) return;
		for (int attempt = 0; attempt < 40; attempt++) {
			int c = random.nextInt(N * N);
			int axis = straightAxis(c);
			if (roomOf[c] >= 0 || axis < 0 || c == underCell || c == shaftCell || manhole(c)) continue;
			// Both of its walls plain, so the warning has somewhere to go and nothing else is set there.
			int left = axis == 0 ? NORTH : EAST;
			if (features[c * 4 + left] != Feature.NONE || features[c * 4 + opposite(left)] != Feature.NONE) continue;
			if (facesTrunk(c, left) || facesTrunk(c, opposite(left))) continue;
			foldCell = c;
			foldWall = random.nextBoolean() ? left : opposite(left);
			return;
		}
	}

	private void placeExit(SplittableRandom random, Level2Exit exit) {
		if (random.nextDouble() >= exit.chance) return;
		if (exit.place == Level2Exit.Place.HOT && hotX < 0) return;
		{
			for (int attempt = 0; attempt < 60; attempt++) {
				int c = random.nextInt(N * N);
				int axis = straightAxis(c);
				if (roomOf[c] >= 0 || axis < 0) continue;
				if (exit.place == Level2Exit.Place.HOT) {
					int x = c % N * CELL + 2, z = c / N * CELL + 2;
					if (Math.abs(x - hotX) + Math.abs(z - hotZ) > HOT_RADIUS - 4) continue;
				}
				int d = axis == 0 ? (random.nextBoolean() ? NORTH : SOUTH) : (random.nextBoolean() ? EAST : WEST);
				if (features[c * 4 + d] != Feature.NONE || facesTrunk(c, d)) d = opposite(d);
				if (features[c * 4 + d] != Feature.NONE || facesTrunk(c, d)) continue;
				features[c * 4 + d] = Feature.EXIT;
				exits[c * 4 + d] = exit;
				if (exit == Level2Exit.BLADE) bladeCell = c;
				break;
			}
		}
	}

	/** From each standard exit, a short walk back along the tunnels, marking which way it lies. */
	private void placeMarks() {
		Arrays.fill(markTo, (byte) -1);
		int[] depth = new int[N * N];
		Arrays.fill(depth, Integer.MAX_VALUE);
		for (int c = 0; c < N * N; c++) {
			for (int d = 0; d < 4; d++) {
				Level2Exit exit = exits[c * 4 + d];
				if (exit == Level2Exit.MARKED_1 || exit == Level2Exit.MARKED_3 || exit == Level2Exit.MARKED_4) {
					depth[c] = 0;
				}
			}
		}
		int[] queue = new int[N * N];
		for (int c = 0; c < N * N; c++) {
			for (int d = 0; d < 4; d++) {
				Level2Exit exit = exits[c * 4 + d];
				if (exit != Level2Exit.MARKED_1 && exit != Level2Exit.MARKED_3 && exit != Level2Exit.MARKED_4) continue;
				int head = 0, tail = 0;
				queue[tail++] = c;
				int[] seen = new int[N * N];
				Arrays.fill(seen, -1);
				seen[c] = 0;
				while (head < tail) {
					int at = queue[head++];
					if (seen[at] >= MARK_DEPTH) continue;
					int i = at % N, j = at / N;
					for (int way = 0; way < 4; way++) {
						int a = i + DX[way], b = j + DZ[way];
						if (!isOpen(at, way) || !mazeCell(a, b)) continue;
						int next = cell(a, b);
						if (seen[next] >= 0) continue;
						seen[next] = seen[at] + 1;
						queue[tail++] = next;
						// Nearer exits win where their marks would meet.
						if (seen[next] < depth[next]) {
							depth[next] = seen[next];
							markTo[next] = (byte) opposite(way);
							markFor[next] = exit;
						}
					}
				}
			}
		}
	}

	// Rare windows at the ends of dead-end tunnels, on the far wall.
	private void placeWindows(SplittableRandom random) {
		for (int c = 0; c < N * N; c++) {
			if (roomOf[c] >= 0 || openings(c) != 1 || random.nextInt(100) >= 15) continue;
			int way = Integer.numberOfTrailingZeros(open[c]);
			int d = opposite(way);
			if (features[c * 4 + d] == Feature.NONE && !facesTrunk(c, d)) features[c * 4 + d] = Feature.WINDOW;
		}
	}
}
