package dev.noclip.backrooms.level4;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure deterministic layout plan for one 112x112 region of Level 4 ("Abandoned Office"):
 * 16x16 cells of 7x7 blocks, merging open-plan office bays with structural columns, glass-partitioned suites,
 * double-height rainy atriums with Almond Water fountains, dark wings, and three faction bases
 * (M.E.G. Base Omega, Amor Incrementum, and T.B.D.).
 */
final class Level4Plan {
	static final int N = 16, CELL = 7, SIZE = N * CELL;
	static final int MARGIN = 2;
	static final int NORTH = 0, EAST = 1, SOUTH = 2, WEST = 3;
	static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
	private static final int PLAN_SALT = 401, EDGE_SALT = 402, OMEGA_SALT = 409, ATRIUM_ZERO_SALT = 413,
			OFFICE_ROOMS_SALT = 417, OFFICE_PHASE2_SALT = 419, OFFICE_PHASE3_SALT = 423;
	static final int OMEGA_SPREAD = 8;
	static final int ATRIUM_ZERO_SPREAD = 12;
	private static final ConcurrentHashMap<Key, Level4Plan> CACHE = new ConcurrentHashMap<>();

	enum ZoneKind {
		/** Wide open-plan office bay with regular structural pillars. */
		OPEN_OFFICE,
		/** Partitioned offices, meeting rooms, breakrooms, and copy rooms. */
		SUITE,
		/** Enclosed conference / meeting room with whiteboard, table, and blinds. */
		MEETING_ROOM,
		/** Open-plan cubicle farm with thin fabric-and-glass partitions and workstation desks. */
		CUBICLE_FARM,
		/** Tiled public restroom with sink vanity bank, stalls, toilets, and urinals. */
		RESTROOM,
		/** Employee kitchenette & breakroom with coffee maker, sink, fridge, and seating. */
		BREAKROOM,
		/** Corporate reception lobby with wood-slat accent wall, reception desk, and lounge. */
		RECEPTION_LOBBY,
		/** Copy & records archive room with steel shelving, filing cabinets, and shredder. */
		ARCHIVE_ROOM,
		/** Enclosed executive/manager office with mahogany desk, bookshelves, and diplomas. */
		MANAGER_OFFICE,
		/** Enclosed data/wiring room with raised floor, glowing server racks, UPS, and overhead trays. */
		SERVER_ROOM,
		/** Utility/janitor supply closet with mop basin, supply cart, and galvanized shelving. */
		JANITOR_CLOSET,
		/** Double-height rainy atrium with a central Almond Water fountain. */
		ATRIUM,
		/** Ultra-rare full-tower hollow rainy megastructure ("Atrium Zero"). */
		ATRIUM_ZERO,
		/** Open-sky central rain shaft ringed by glass perimeter corridors. */
		LIGHTWELL,
		/** Unlit/flickering abandoned wing where rare entities lurk. */
		DARK_WING,
		/** Half-built bare-concrete office wing abandoned mid-renovation. */
		UNFINISHED_WING,
		/** Abandoned elevator waiting hall with open vertical hoist shafts. */
		ELEVATOR_LOBBY,
		/** Sunken tiered presentation auditorium with dimly lit front stage. */
		AUDITORIUM,
		/** Two-story mezzanine office wing with grand stairs and glass overlook. */
		MEZZANINE,
		/** M.E.G. Base Omega safe stronghold (with permanent Level 5 & 6 stairwells). */
		OMEGA_BASE,
		/** Amor Incrementum fungal greenhouse (hostile unless holding a religious item). */
		AMOR_CAMP,
		/** T.B.D. cluttered storage room (sells useless curios). */
		TBD_ROOM,
		/** Solid structural drywall core (houses elevators, exits, and windowed perimeter bays). */
		SOLID_CORE,
		/** Open outdoor misty rain canyon separating office skyscrapers. */
		OUTSIDE
	}

	enum Edge {
		WALL,
		GLASS_WALL,
		OPEN,
		DOOR
	}

	record RoomBox(int i, int j, int w, int h, ZoneKind kind) {
		int cx() {
			return i + w / 2;
		}

		int cz() {
			return j + h / 2;
		}
	}

	record PlacedExit(int cell, int dir, Level4Exit exit, boolean permanent) {
	}

	private record Key(long seed, int rx, int rz) {
	}

	final ZoneKind[] zones = new ZoneKind[N * N];
	final int[] roomId = new int[N * N];
	final int[] balconyDir = new int[N * N];
	final Edge[] edges = new Edge[N * N * 4];
	final List<RoomBox> rooms = new ArrayList<>();
	final List<PlacedExit> exits = new ArrayList<>();
	final boolean hasOmega;
	final boolean hasAmor;
	final boolean hasTbd;
	final boolean hasAtrium;
	final boolean hasAtriumZero;
	final int tunnelJ;
	final int tunnelI0;
	final int tunnelI1;

	static Level4Plan of(long seed, int rx, int rz) {
		if (CACHE.size() > 512) CACHE.clear();
		return CACHE.computeIfAbsent(new Key(seed, rx, rz), k -> new Level4Plan(seed, rx, rz));
	}

	private Level4Plan(long seed, int rx, int rz) {
		SplittableRandom rng = new SplittableRandom(Level4Layout.hash(seed, rx, rz, PLAN_SALT));
		Arrays.fill(zones, ZoneKind.OPEN_OFFICE);
		Arrays.fill(roomId, -1);
		Arrays.fill(balconyDir, -1);
		Arrays.fill(edges, Edge.OPEN);

		// Carve a 2-cell outdoor misty canyon around the 12x12 skyscraper core, keeping 2 skybridges per side
		for (int i = 0; i < N; i++) {
			for (int j = 0; j < N; j++) {
				if (i < MARGIN || i >= N - MARGIN || j < MARGIN || j >= N - MARGIN) {
					zones[cell(i, j)] = ZoneKind.OUTSIDE;
				}
			}
		}
		for (int k : edgeOpenings(seed, rx, rz, EAST)) {
			zones[cell(N - 2, k)] = ZoneKind.OPEN_OFFICE;
			zones[cell(N - 1, k)] = ZoneKind.OPEN_OFFICE;
		}
		for (int k : edgeOpenings(seed, rx - 1, rz, EAST)) {
			zones[cell(0, k)] = ZoneKind.OPEN_OFFICE;
			zones[cell(1, k)] = ZoneKind.OPEN_OFFICE;
		}
		for (int k : edgeOpenings(seed, rx, rz, SOUTH)) {
			zones[cell(k, N - 2)] = ZoneKind.OPEN_OFFICE;
			zones[cell(k, N - 1)] = ZoneKind.OPEN_OFFICE;
		}
		for (int k : edgeOpenings(seed, rx, rz - 1, SOUTH)) {
			zones[cell(k, 0)] = ZoneKind.OPEN_OFFICE;
			zones[cell(k, 1)] = ZoneKind.OPEN_OFFICE;
		}

		this.hasAtriumZero = isAtriumZeroRegion(seed, rx, rz);
		if (hasAtriumZero) {
			this.hasOmega = false;
			this.hasAmor = false;
			this.hasTbd = false;
			this.hasAtrium = false;
			this.tunnelJ = -1;
			this.tunnelI0 = -1;
			this.tunnelI1 = -1;
			for (int i = MARGIN; i < N - MARGIN; i++) {
				for (int j = MARGIN; j < N - MARGIN; j++) {
					zones[cell(i, j)] = ZoneKind.ATRIUM_ZERO;
				}
			}
			for (int i = 0; i < N; i++) {
				edges[cell(i, 0) * 4 + NORTH] = zones[cell(i, 0)] == ZoneKind.OUTSIDE ? Edge.WALL : Edge.OPEN;
				edges[cell(i, N - 1) * 4 + SOUTH] = zones[cell(i, N - 1)] == ZoneKind.OUTSIDE ? Edge.WALL : Edge.OPEN;
				edges[cell(0, i) * 4 + WEST] = zones[cell(0, i)] == ZoneKind.OUTSIDE ? Edge.WALL : Edge.OPEN;
				edges[cell(N - 1, i) * 4 + EAST] = zones[cell(N - 1, i)] == ZoneKind.OUTSIDE ? Edge.WALL : Edge.OPEN;
			}
			for (int c = 0; c < N * N; c++) {
				int i = c % N, j = c / N;
				ZoneKind z = zones[c];
				for (int d : new int[] {EAST, SOUTH}) {
					int a = i + DX[d], b = j + DZ[d];
					if (!inside(a, b)) continue;
					ZoneKind nz = zones[cell(a, b)];
					if (z == ZoneKind.OUTSIDE && nz == ZoneKind.OUTSIDE) {
						setEdge(c, d, Edge.OPEN);
					} else if (z == ZoneKind.OUTSIDE || nz == ZoneKind.OUTSIDE) {
						setEdge(c, d, Edge.WALL);
					} else {
						setEdge(c, d, Edge.OPEN);
					}
				}
			}
			return;
		}

		this.hasOmega = isOmegaRegion(seed, rx, rz);
		boolean omegaPlaced = hasOmega && placeBox(rng, 5, 5, ZoneKind.OMEGA_BASE, 5, 5);
		this.hasAtrium = rng.nextInt(100) < 55 && placeExteriorAtrium(rng);
		if (rng.nextInt(100) < 42) placeLightwell(rng);
		this.hasAmor = !hasOmega && rng.nextInt(100) < 3 && placeBox(rng, 3, 3, ZoneKind.AMOR_CAMP, -1, -1);
		this.hasTbd = !hasOmega && !hasAmor && rng.nextInt(100) < 4 && placeBox(rng, 2, 3, ZoneKind.TBD_ROOM, -1, -1);
		if (rng.nextInt(100) < 42) placeBox(rng, 3, 3, ZoneKind.DARK_WING, -1, -1);
		if (rng.nextInt(100) < 38) placeBox(rng, rng.nextBoolean() ? 3 : 2, 2, ZoneKind.UNFINISHED_WING, -1, -1);
		if (rng.nextInt(100) < 34) placeBox(rng, 3, 3, ZoneKind.AUDITORIUM, -1, -1);
		if (rng.nextInt(100) < 38) placeBox(rng, 3, 2, ZoneKind.MEZZANINE, -1, -1);
		if (rng.nextInt(100) < 45) placeBox(rng, 2, 1, ZoneKind.ELEVATOR_LOBBY, -1, -1);

		// Add 2 structural solid cores inside the open office tower
		for (int k = 0; k < 2; k++) placeBox(rng, 1 + rng.nextInt(2), 1, ZoneKind.SOLID_CORE, -1, -1);

		// Carve 3..4 enclosed office suites / meeting rooms / breakrooms
		int suites = 3 + rng.nextInt(2);
		for (int k = 0; k < suites; k++) {
			int w = 1 + rng.nextInt(2), h = 1 + rng.nextInt(2);
			placeBox(rng, w, h, ZoneKind.SUITE, -1, -1);
		}

		placeOfficeRooms(seed, rx, rz);

		buildEdges(rng, seed, rx, rz);
		ensureConnected(rng);
		placeExits(rng, omegaPlaced);
		placeBalconies(rng);

		int[] tun = findMepTunnel(rng);
		this.tunnelJ = tun != null ? tun[0] : -1;
		this.tunnelI0 = tun != null ? tun[1] : -1;
		this.tunnelI1 = tun != null ? tun[2] : -1;
	}

	boolean isTunnelCell(int i, int j) {
		return tunnelJ >= 0 && j == tunnelJ && i >= tunnelI0 && i <= tunnelI1;
	}

	private int[] findMepTunnel(SplittableRandom rng) {
		if (rng.nextInt(100) >= 65) return null;
		int startJ = MARGIN + 1 + rng.nextInt((N - MARGIN - 1) - (MARGIN + 1));
		for (int off = 0; off < N - 2 * MARGIN - 2; off++) {
			int j = MARGIN + 1 + Math.floorMod(startJ + off - (MARGIN + 1), N - 2 * MARGIN - 2);
			int runStart = -1;
			for (int i = MARGIN + 1; i < N - MARGIN - 1; i++) {
				int c = cell(i, j);
				boolean ok = (zones[c] == ZoneKind.OPEN_OFFICE || zones[c] == ZoneKind.SUITE)
						&& balconyDir[c] < 0
						&& exits.stream().noneMatch(e -> e.cell() == c);
				if (ok) {
					if (runStart < 0) runStart = i;
					if (i - runStart + 1 >= 5) {
						return new int[] {j, runStart, i};
					}
				} else {
					runStart = -1;
				}
			}
		}
		return null;
	}

	static int[] omegaRegionInBlock(long seed, int bx, int bz) {
		int pick = Math.floorMod(Level4Layout.hash(seed, bx, bz, OMEGA_SALT), OMEGA_SPREAD * OMEGA_SPREAD);
		return new int[] {bx * OMEGA_SPREAD + pick % OMEGA_SPREAD, bz * OMEGA_SPREAD + pick / OMEGA_SPREAD};
	}

	static boolean isOmegaRegion(long seed, int rx, int rz) {
		int bx = Math.floorDiv(rx, OMEGA_SPREAD), bz = Math.floorDiv(rz, OMEGA_SPREAD);
		int[] picked = omegaRegionInBlock(seed, bx, bz);
		return rx == picked[0] && rz == picked[1];
	}

	static int[] atriumZeroRegionInBlock(long seed, int bx, int bz) {
		int total = ATRIUM_ZERO_SPREAD * ATRIUM_ZERO_SPREAD;
		int start = Math.floorMod(Level4Layout.hash(seed, bx, bz, ATRIUM_ZERO_SALT), total);
		for (int off = 0; off < total; off++) {
			int idx = (start + off) % total;
			int rx = bx * ATRIUM_ZERO_SPREAD + idx % ATRIUM_ZERO_SPREAD;
			int rz = bz * ATRIUM_ZERO_SPREAD + idx / ATRIUM_ZERO_SPREAD;
			if (Math.abs(rx) <= 1 && Math.abs(rz) <= 1) continue;
			if (isOmegaRegion(seed, rx, rz)) continue;
			return new int[] {rx, rz};
		}
		return new int[] {bx * ATRIUM_ZERO_SPREAD, bz * ATRIUM_ZERO_SPREAD};
	}

	static boolean isAtriumZeroRegion(long seed, int rx, int rz) {
		if (Math.abs(rx) <= 1 && Math.abs(rz) <= 1) return false;
		int bx = Math.floorDiv(rx, ATRIUM_ZERO_SPREAD), bz = Math.floorDiv(rz, ATRIUM_ZERO_SPREAD);
		int[] picked = atriumZeroRegionInBlock(seed, bx, bz);
		return rx == picked[0] && rz == picked[1];
	}

	static int cell(int i, int j) {
		return j * N + i;
	}

	static int opposite(int d) {
		return (d + 2) & 3;
	}

	static boolean inside(int i, int j) {
		return i >= 0 && j >= 0 && i < N && j < N;
	}

	boolean walkable(int i, int j) {
		return inside(i, j) && zones[cell(i, j)] != ZoneKind.SOLID_CORE && zones[cell(i, j)] != ZoneKind.OUTSIDE;
	}

	static boolean isSkybridgeCell(int i, int j) {
		return i < MARGIN || i >= N - MARGIN || j < MARGIN || j >= N - MARGIN;
	}

	boolean nearHumanBase(int i, int j) {
		for (RoomBox room : rooms) {
			int pad = switch (room.kind()) {
				case OMEGA_BASE -> 3;
				case AMOR_CAMP, TBD_ROOM -> 2;
				default -> -1;
			};
			if (pad < 0) continue;
			if (i >= room.i() - pad && i < room.i() + room.w() + pad
					&& j >= room.j() - pad && j < room.j() + room.h() + pad) {
				return true;
			}
		}
		return false;
	}

	Edge edge(int c, int d) {
		return edges[c * 4 + d];
	}

	private void setEdge(int c, int d, Edge e) {
		edges[c * 4 + d] = e;
		int i = c % N + DX[d], j = c / N + DZ[d];
		if (inside(i, j)) edges[cell(i, j) * 4 + opposite(d)] = e;
	}

	private boolean placeLightwell(SplittableRandom rng) {
		for (int attempt = 0; attempt < 30; attempt++) {
			int i = (MARGIN + 1) + rng.nextInt((N - MARGIN - 1) - (MARGIN + 1) - 3 + 1);
			int j = (MARGIN + 1) + rng.nextInt((N - MARGIN - 1) - (MARGIN + 1) - 3 + 1);
			if (!free(i - 1, j - 1, 5, 5)) continue;
			int id = rooms.size();
			rooms.add(new RoomBox(i, j, 3, 3, ZoneKind.LIGHTWELL));
			for (int a = i; a < i + 3; a++) {
				for (int b = j; b < j + 3; b++) {
					int c = cell(a, b);
					if (a == i + 1 && b == j + 1) {
						zones[c] = ZoneKind.OUTSIDE;
						roomId[c] = -1;
					} else {
						zones[c] = ZoneKind.LIGHTWELL;
						roomId[c] = id;
					}
				}
			}
			return true;
		}
		return false;
	}

	private void placeBalconies(SplittableRandom rng) {
		for (int i = MARGIN; i < N - MARGIN; i++) {
			for (int j = MARGIN; j < N - MARGIN; j++) {
				int dir = -1;
				if (i == MARGIN) dir = WEST;
				else if (i == N - MARGIN - 1) dir = EAST;
				else if (j == MARGIN) dir = NORTH;
				else if (j == N - MARGIN - 1) dir = SOUTH;
				else continue;

				int c = cell(i, j);
				if (zones[c] != ZoneKind.OPEN_OFFICE || nearHumanBase(i, j)) continue;
				int ni = i + DX[dir], nj = j + DZ[dir];
				if (!inside(ni, nj) || zones[cell(ni, nj)] != ZoneKind.OUTSIDE) continue;
				boolean hasExit = false;
				for (PlacedExit pe : exits) {
					if (pe.cell() == c) {
						hasExit = true;
						break;
					}
				}
				if (hasExit) continue;

				boolean openSides = true;
				for (int d = 0; d < 4; d++) {
					if (d == dir) continue;
					if (edge(c, d) != Edge.OPEN) {
						openSides = false;
						break;
					}
					int ai = i + DX[d], aj = j + DZ[d];
					if (inside(ai, aj) && balconyDir[cell(ai, aj)] >= 0) {
						openSides = false;
						break;
					}
				}
				if (!openSides) continue;
				if (rng.nextInt(100) < 22) balconyDir[c] = dir;
			}
		}
	}

	private boolean placeExteriorAtrium(SplittableRandom rng) {
		int[][] candidates = {
				{MARGIN, MARGIN + 1}, {MARGIN, N - MARGIN - 4},
				{N - MARGIN - 3, MARGIN + 1}, {N - MARGIN - 3, N - MARGIN - 4},
				{MARGIN + 1, MARGIN}, {N - MARGIN - 4, MARGIN},
				{MARGIN + 1, N - MARGIN - 3}, {N - MARGIN - 4, N - MARGIN - 3}
		};
		for (int attempt = 0; attempt < 8; attempt++) {
			int[] pick = candidates[rng.nextInt(candidates.length)];
			int i = pick[0], j = pick[1];
			if (!freeIndoor(i, j, 3, 3)) continue;
			int id = rooms.size();
			rooms.add(new RoomBox(i, j, 3, 3, ZoneKind.ATRIUM));
			for (int a = i; a < i + 3; a++) {
				for (int b = j; b < j + 3; b++) {
					int c = cell(a, b);
					zones[c] = ZoneKind.ATRIUM;
					roomId[c] = id;
				}
			}
			return true;
		}
		return placeBox(rng, 3, 3, ZoneKind.ATRIUM, -1, -1);
	}

	private boolean freeIndoor(int i, int j, int w, int h) {
		for (int a = i - 1; a <= i + w; a++) {
			for (int b = j - 1; b <= j + h; b++) {
				if (!inside(a, b)) return false;
				ZoneKind z = zones[cell(a, b)];
				if (a >= i && a < i + w && b >= j && b < j + h) {
					if (z != ZoneKind.OPEN_OFFICE || isSkybridgeCell(a, b)) return false;
				} else if (z != ZoneKind.OPEN_OFFICE && z != ZoneKind.OUTSIDE) {
					return false;
				}
			}
		}
		return true;
	}

	private boolean placeBox(SplittableRandom rng, int w, int h, ZoneKind kind, int fixedI, int fixedJ) {
		int tries = fixedI >= 0 ? 1 : 40;
		for (int attempt = 0; attempt < tries; attempt++) {
			int i = fixedI >= 0 ? fixedI : (MARGIN + 1) + rng.nextInt((N - MARGIN - 1) - (MARGIN + 1) - w + 1);
			int j = fixedJ >= 0 ? fixedJ : (MARGIN + 1) + rng.nextInt((N - MARGIN - 1) - (MARGIN + 1) - h + 1);
			if (!free(i - 1, j - 1, w + 2, h + 2)) continue;
			int id = rooms.size();
			rooms.add(new RoomBox(i, j, w, h, kind));
			for (int a = i; a < i + w; a++) {
				for (int b = j; b < j + h; b++) {
					int c = cell(a, b);
					zones[c] = kind;
					roomId[c] = id;
				}
			}
			return true;
		}
		return false;
	}

	private void placeOfficeRooms(long seed, int rx, int rz) {
		SplittableRandom officeRng = new SplittableRandom(Level4Layout.hash(seed, rx, rz, OFFICE_ROOMS_SALT));
		// 1. Public restroom (1 per region, strictly interior so it never touches exterior windows)
		boolean horizRest = officeRng.nextBoolean();
		if (!placeInteriorOnlyBox(officeRng, horizRest ? 2 : 1, horizRest ? 1 : 2, ZoneKind.RESTROOM, true)) {
			if (!placeInteriorOnlyBox(officeRng, horizRest ? 1 : 2, horizRest ? 2 : 1, ZoneKind.RESTROOM, true)) {
				if (!placeInteriorOnlyBox(officeRng, horizRest ? 2 : 1, horizRest ? 1 : 2, ZoneKind.RESTROOM, false)) {
					placeInteriorOnlyBox(officeRng, horizRest ? 1 : 2, horizRest ? 2 : 1, ZoneKind.RESTROOM, false);
				}
			}
		}

		// 2. Conference / meeting rooms (1..2 per region)
		boolean bigMeeting = officeRng.nextInt(100) < 42;
		boolean m1Placed = bigMeeting && placeBox(officeRng, 2, 2, ZoneKind.MEETING_ROOM, -1, -1);
		if (!m1Placed) {
			boolean mh = officeRng.nextBoolean();
			if (!placeBox(officeRng, mh ? 2 : 1, mh ? 1 : 2, ZoneKind.MEETING_ROOM, -1, -1)) {
				if (!placeInteriorOnlyBox(officeRng, mh ? 2 : 1, mh ? 1 : 2, ZoneKind.MEETING_ROOM, false)) {
					placeInteriorOnlyBox(officeRng, mh ? 1 : 2, mh ? 2 : 1, ZoneKind.MEETING_ROOM, false);
				}
			}
		}
		if (officeRng.nextInt(100) < 60) {
			boolean mh2 = officeRng.nextBoolean();
			if (!placeBox(officeRng, mh2 ? 2 : 1, mh2 ? 1 : 2, ZoneKind.MEETING_ROOM, -1, -1)) {
				placeInteriorOnlyBox(officeRng, mh2 ? 2 : 1, mh2 ? 1 : 2, ZoneKind.MEETING_ROOM, false);
			}
		}

		// 3. Cubicle farm (1 per region, 3x2 / 2x3 or fallback 2x2)
		boolean ch = officeRng.nextBoolean();
		if (!placeBox(officeRng, ch ? 3 : 2, ch ? 2 : 3, ZoneKind.CUBICLE_FARM, -1, -1)) {
			if (!placeBox(officeRng, ch ? 2 : 3, ch ? 3 : 2, ZoneKind.CUBICLE_FARM, -1, -1)) {
				if (!placeBox(officeRng, 2, 2, ZoneKind.CUBICLE_FARM, -1, -1)) {
					placeInteriorOnlyBox(officeRng, 2, 2, ZoneKind.CUBICLE_FARM, false);
				}
			}
		}

		// Phase 2 spaces (dedicated RNG so Phase 1 placements stay identical)
		SplittableRandom phase2Rng = new SplittableRandom(Level4Layout.hash(seed, rx, rz, OFFICE_PHASE2_SALT));
		// 4. Reception lobby (2x2 preferred, fallback 2x1 / 1x2)
		if (!placeBox(phase2Rng, 2, 2, ZoneKind.RECEPTION_LOBBY, -1, -1)) {
			boolean lh = phase2Rng.nextBoolean();
			if (!placeInteriorOnlyBox(phase2Rng, lh ? 2 : 1, lh ? 1 : 2, ZoneKind.RECEPTION_LOBBY, true)) {
				if (!placeInteriorOnlyBox(phase2Rng, lh ? 1 : 2, lh ? 2 : 1, ZoneKind.RECEPTION_LOBBY, false)) {
					placeInteriorOnlyBox(phase2Rng, lh ? 2 : 1, lh ? 1 : 2, ZoneKind.RECEPTION_LOBBY, false);
				}
			}
		}
		// 5. Employee breakroom (2x1 or 1x2, strictly interior)
		boolean bh = phase2Rng.nextBoolean();
		if (!placeInteriorOnlyBox(phase2Rng, bh ? 2 : 1, bh ? 1 : 2, ZoneKind.BREAKROOM, true)) {
			if (!placeInteriorOnlyBox(phase2Rng, bh ? 1 : 2, bh ? 2 : 1, ZoneKind.BREAKROOM, true)) {
				if (!placeInteriorOnlyBox(phase2Rng, bh ? 2 : 1, bh ? 1 : 2, ZoneKind.BREAKROOM, false)) {
					placeInteriorOnlyBox(phase2Rng, bh ? 1 : 2, bh ? 2 : 1, ZoneKind.BREAKROOM, false);
				}
			}
		}
		// 6. Archive & copy room (2x1 or 1x2, strictly interior)
		boolean ah = phase2Rng.nextBoolean();
		if (!placeInteriorOnlyBox(phase2Rng, ah ? 2 : 1, ah ? 1 : 2, ZoneKind.ARCHIVE_ROOM, true)) {
			if (!placeInteriorOnlyBox(phase2Rng, ah ? 1 : 2, ah ? 2 : 1, ZoneKind.ARCHIVE_ROOM, true)) {
				if (!placeInteriorOnlyBox(phase2Rng, ah ? 2 : 1, ah ? 1 : 2, ZoneKind.ARCHIVE_ROOM, false)) {
					placeInteriorOnlyBox(phase2Rng, ah ? 1 : 2, ah ? 2 : 1, ZoneKind.ARCHIVE_ROOM, false);
				}
			}
		}

		SplittableRandom phase3Rng = new SplittableRandom(Level4Layout.hash(seed, rx, rz, OFFICE_PHASE3_SALT));
		// 7. Manager / executive office (2x1 or 1x2, strictly interior)
		boolean mh = phase3Rng.nextBoolean();
		if (!placeInteriorOnlyBox(phase3Rng, mh ? 2 : 1, mh ? 1 : 2, ZoneKind.MANAGER_OFFICE, true)) {
			if (!placeInteriorOnlyBox(phase3Rng, mh ? 1 : 2, mh ? 2 : 1, ZoneKind.MANAGER_OFFICE, true)) {
				if (!placeInteriorOnlyBox(phase3Rng, mh ? 2 : 1, mh ? 1 : 2, ZoneKind.MANAGER_OFFICE, false)) {
					placeInteriorOnlyBox(phase3Rng, mh ? 1 : 2, mh ? 2 : 1, ZoneKind.MANAGER_OFFICE, false);
				}
			}
		}

		// 8. Server / wiring room (2x1 or 1x2, strictly interior)
		boolean sh = phase3Rng.nextBoolean();
		if (!placeInteriorOnlyBox(phase3Rng, sh ? 2 : 1, sh ? 1 : 2, ZoneKind.SERVER_ROOM, true)) {
			if (!placeInteriorOnlyBox(phase3Rng, sh ? 1 : 2, sh ? 2 : 1, ZoneKind.SERVER_ROOM, true)) {
				if (!placeInteriorOnlyBox(phase3Rng, sh ? 2 : 1, sh ? 1 : 2, ZoneKind.SERVER_ROOM, false)) {
					placeInteriorOnlyBox(phase3Rng, sh ? 1 : 2, sh ? 2 : 1, ZoneKind.SERVER_ROOM, false);
				}
			}
		}

		// 9. Janitor / utility closet (1x1, strictly interior)
		if (!placeInteriorOnlyBox(phase3Rng, 1, 1, ZoneKind.JANITOR_CLOSET, true)) {
			placeInteriorOnlyBox(phase3Rng, 1, 1, ZoneKind.JANITOR_CLOSET, false);
		}
	}

	private boolean placeInteriorOnlyBox(SplittableRandom rng, int w, int h, ZoneKind kind, boolean padded) {
		int minI = MARGIN + 1, maxI = N - MARGIN - 1 - w;
		int minJ = MARGIN + 1, maxJ = N - MARGIN - 1 - h;
		if (maxI < minI || maxJ < minJ) return false;
		int startI = minI + rng.nextInt(maxI - minI + 1);
		int startJ = minJ + rng.nextInt(maxJ - minJ + 1);
		int spanI = maxI - minI + 1, spanJ = maxJ - minJ + 1;
		for (int di = 0; di < spanI; di++) {
			for (int dj = 0; dj < spanJ; dj++) {
				int i = minI + ((startI - minI + di) % spanI);
				int j = minJ + ((startJ - minJ + dj) % spanJ);
				boolean ok = padded ? free(i - 1, j - 1, w + 2, h + 2) : free(i, j, w, h);
				if (!ok) continue;
				int id = rooms.size();
				rooms.add(new RoomBox(i, j, w, h, kind));
				for (int a = i; a < i + w; a++) {
					for (int b = j; b < j + h; b++) {
						int c = cell(a, b);
						zones[c] = kind;
						roomId[c] = id;
					}
				}
				return true;
			}
		}
		return false;
	}

	private boolean free(int i, int j, int w, int h) {
		for (int a = i; a < i + w; a++) {
			for (int b = j; b < j + h; b++) {
				if (!inside(a, b)) return false;
				if (zones[cell(a, b)] != ZoneKind.OPEN_OFFICE) return false;
			}
		}
		return true;
	}

	private void buildEdges(SplittableRandom rng, long seed, int rx, int rz) {
		// Region outer boundaries are walls except for the 2 skybridges per side
		for (int i = 0; i < N; i++) {
			edges[cell(i, 0) * 4 + NORTH] = zones[cell(i, 0)] == ZoneKind.OUTSIDE ? Edge.WALL : Edge.OPEN;
			edges[cell(i, N - 1) * 4 + SOUTH] = zones[cell(i, N - 1)] == ZoneKind.OUTSIDE ? Edge.WALL : Edge.OPEN;
			edges[cell(0, i) * 4 + WEST] = zones[cell(0, i)] == ZoneKind.OUTSIDE ? Edge.WALL : Edge.OPEN;
			edges[cell(N - 1, i) * 4 + EAST] = zones[cell(N - 1, i)] == ZoneKind.OUTSIDE ? Edge.WALL : Edge.OPEN;
		}

		// Walls around rooms, cores, factions, and outdoor canyon perimeter
		for (int c = 0; c < N * N; c++) {
			int i = c % N, j = c / N;
			ZoneKind z = zones[c];
			for (int d : new int[] {EAST, SOUTH}) {
				int a = i + DX[d], b = j + DZ[d];
				if (!inside(a, b)) continue;
				int nc = cell(a, b);
				ZoneKind nz = zones[nc];
				if (z == ZoneKind.OUTSIDE && nz == ZoneKind.OUTSIDE) {
					setEdge(c, d, Edge.OPEN);
				} else if (z == ZoneKind.OUTSIDE || nz == ZoneKind.OUTSIDE) {
					setEdge(c, d, Edge.WALL);
				} else if (z == ZoneKind.SOLID_CORE || nz == ZoneKind.SOLID_CORE) {
					setEdge(c, d, Edge.WALL);
				} else if (roomId[c] != roomId[nc]) {
					if ((z == ZoneKind.CUBICLE_FARM && nz == ZoneKind.OPEN_OFFICE)
							|| (nz == ZoneKind.CUBICLE_FARM && z == ZoneKind.OPEN_OFFICE)) {
						setEdge(c, d, Edge.OPEN);
					} else if (z == ZoneKind.RESTROOM || nz == ZoneKind.RESTROOM
							|| z == ZoneKind.ARCHIVE_ROOM || nz == ZoneKind.ARCHIVE_ROOM
							|| z == ZoneKind.SERVER_ROOM || nz == ZoneKind.SERVER_ROOM
							|| z == ZoneKind.JANITOR_CLOSET || nz == ZoneKind.JANITOR_CLOSET) {
						setEdge(c, d, Edge.WALL);
					} else {
						boolean glass = ((z == ZoneKind.SUITE || nz == ZoneKind.SUITE) && rng.nextInt(100) < 45)
								|| ((z == ZoneKind.MEETING_ROOM || nz == ZoneKind.MEETING_ROOM) && rng.nextInt(100) < 55)
								|| ((z == ZoneKind.MANAGER_OFFICE || nz == ZoneKind.MANAGER_OFFICE) && rng.nextInt(100) < 40)
								|| ((z == ZoneKind.RECEPTION_LOBBY || nz == ZoneKind.RECEPTION_LOBBY) && rng.nextInt(100) < 45)
								|| ((z == ZoneKind.BREAKROOM || nz == ZoneKind.BREAKROOM)
										&& (z == ZoneKind.OPEN_OFFICE || nz == ZoneKind.OPEN_OFFICE)
										&& rng.nextInt(100) < 35);
						setEdge(c, d, glass ? Edge.GLASS_WALL : Edge.WALL);
					}
				} else if (z == ZoneKind.OPEN_OFFICE && !isSkybridgeCell(i, j) && !isSkybridgeCell(a, b) && rng.nextInt(100) < 6) {
					// Occasional partial drywall/glass divider in open office
					setEdge(c, d, rng.nextBoolean() ? Edge.GLASS_WALL : Edge.WALL);
				}
			}
		}

		// Open doorways into each placed room/atrium/faction
		for (RoomBox room : rooms) {
			if (room.kind() == ZoneKind.SOLID_CORE) continue;
			if (room.kind() == ZoneKind.OMEGA_BASE) {
				// 4 cardinal entrances into Omega Base
				setEdge(cell(room.cx(), room.j()), NORTH, Edge.OPEN);
				setEdge(cell(room.cx(), room.j() + room.h() - 1), SOUTH, Edge.OPEN);
				setEdge(cell(room.i(), room.cz()), WEST, Edge.OPEN);
				setEdge(cell(room.i() + room.w() - 1, room.cz()), EAST, Edge.OPEN);
				continue;
			}
			if (room.kind() == ZoneKind.ATRIUM || room.kind() == ZoneKind.LIGHTWELL) {
				// Wide open archways into the atrium or lightwell ring (only toward indoor walkable neighbors)
				if (walkable(room.cx(), room.j() - 1)) setEdge(cell(room.cx(), room.j()), NORTH, Edge.OPEN);
				if (walkable(room.cx(), room.j() + room.h())) setEdge(cell(room.cx(), room.j() + room.h() - 1), SOUTH, Edge.OPEN);
				if (walkable(room.i() - 1, room.cz())) setEdge(cell(room.i(), room.cz()), WEST, Edge.OPEN);
				if (walkable(room.i() + room.w(), room.cz())) setEdge(cell(room.i() + room.w() - 1, room.cz()), EAST, Edge.OPEN);
				if (room.kind() == ZoneKind.ATRIUM) {
					for (int a = room.i(); a < room.i() + room.w(); a++) {
						if (isSkybridgeCell(a, room.j() - 1) && walkable(a, room.j() - 1)) setEdge(cell(a, room.j()), NORTH, Edge.OPEN);
						if (isSkybridgeCell(a, room.j() + room.h()) && walkable(a, room.j() + room.h())) setEdge(cell(a, room.j() + room.h() - 1), SOUTH, Edge.OPEN);
					}
					for (int b = room.j(); b < room.j() + room.h(); b++) {
						if (isSkybridgeCell(room.i() - 1, b) && walkable(room.i() - 1, b)) setEdge(cell(room.i(), b), WEST, Edge.OPEN);
						if (isSkybridgeCell(room.i() + room.w(), b) && walkable(room.i() + room.w(), b)) setEdge(cell(room.i() + room.w() - 1, b), EAST, Edge.OPEN);
					}
				}
				continue;
			}
			if (room.kind() == ZoneKind.DARK_WING || room.kind() == ZoneKind.UNFINISHED_WING) {
				if (walkable(room.cx(), room.j() - 1)) setEdge(cell(room.cx(), room.j()), NORTH, Edge.OPEN);
				if (walkable(room.i() - 1, room.cz())) setEdge(cell(room.i(), room.cz()), WEST, Edge.OPEN);
				if (room.kind() == ZoneKind.UNFINISHED_WING && walkable(room.i() + room.w(), room.cz())) {
					setEdge(cell(room.i() + room.w() - 1, room.cz()), EAST, Edge.OPEN);
				}
				continue;
			}
			if (room.kind() == ZoneKind.ELEVATOR_LOBBY) {
				if (walkable(room.i(), room.j() + 1)) setEdge(cell(room.i(), room.j()), SOUTH, Edge.OPEN);
				if (walkable(room.i() + 1, room.j() + 1)) setEdge(cell(room.i() + 1, room.j()), SOUTH, Edge.OPEN);
				if (walkable(room.i() - 1, room.j())) setEdge(cell(room.i(), room.j()), WEST, Edge.OPEN);
				if (walkable(room.i() + room.w(), room.j())) setEdge(cell(room.i() + room.w() - 1, room.j()), EAST, Edge.OPEN);
				continue;
			}
			if (room.kind() == ZoneKind.AUDITORIUM) {
				if (walkable(room.cx(), room.j() - 1)) setEdge(cell(room.cx(), room.j()), NORTH, Edge.OPEN);
				if (walkable(room.i() - 1, room.j())) setEdge(cell(room.i(), room.j()), WEST, Edge.DOOR);
				if (walkable(room.i() + room.w(), room.j())) setEdge(cell(room.i() + room.w() - 1, room.j()), EAST, Edge.DOOR);
				continue;
			}
			if (room.kind() == ZoneKind.MEZZANINE) {
				if (walkable(room.cx(), room.j() - 1)) setEdge(cell(room.cx(), room.j()), NORTH, Edge.OPEN);
				if (walkable(room.cx(), room.j() + room.h())) setEdge(cell(room.cx(), room.j() + room.h() - 1), SOUTH, Edge.OPEN);
				if (walkable(room.i() - 1, room.j())) setEdge(cell(room.i(), room.j()), WEST, Edge.OPEN);
				if (walkable(room.i() + room.w(), room.j())) setEdge(cell(room.i() + room.w() - 1, room.j()), EAST, Edge.OPEN);
				continue;
			}
			if (room.kind() == ZoneKind.CUBICLE_FARM) {
				continue;
			}
			// Suites, Meeting Rooms, Restrooms, Breakrooms, Reception Lobbies, Archives, Amor Camp, T.B.D. Room get 1..2 entrances
			List<int[]> sides = new ArrayList<>();
			for (int a = room.i(); a < room.i() + room.w(); a++) {
				if (walkable(a, room.j() - 1) && isDoorNeighborAllowed(zones[cell(a, room.j() - 1)])) {
					sides.add(new int[] {cell(a, room.j()), NORTH});
				}
				if (walkable(a, room.j() + room.h()) && isDoorNeighborAllowed(zones[cell(a, room.j() + room.h())])) {
					sides.add(new int[] {cell(a, room.j() + room.h() - 1), SOUTH});
				}
			}
			for (int b = room.j(); b < room.j() + room.h(); b++) {
				if (walkable(room.i() - 1, b) && isDoorNeighborAllowed(zones[cell(room.i() - 1, b)])) {
					sides.add(new int[] {cell(room.i(), b), WEST});
				}
				if (walkable(room.i() + room.w(), b) && isDoorNeighborAllowed(zones[cell(room.i() + room.w(), b)])) {
					sides.add(new int[] {cell(room.i() + room.w() - 1, b), EAST});
				}
			}
			if (room.kind() == ZoneKind.RECEPTION_LOBBY) {
				int openings = (sides.size() > 1) ? 2 : 1;
				for (int n = 0; n < openings && !sides.isEmpty(); n++) {
					int[] pick = sides.remove(rng.nextInt(sides.size()));
					setEdge(pick[0], pick[1], Edge.OPEN);
				}
				ensureSolidWall(room);
				continue;
			}
			int doors = ((room.kind() == ZoneKind.SUITE || (room.kind() == ZoneKind.MEETING_ROOM && room.w() == 2 && room.h() == 2))
					&& sides.size() > 1 && rng.nextBoolean()) ? 2 : 1;
			for (int n = 0; n < doors && !sides.isEmpty(); n++) {
				int[] pick = sides.remove(rng.nextInt(sides.size()));
				setEdge(pick[0], pick[1], Edge.DOOR);
			}
			if (room.kind() == ZoneKind.MEETING_ROOM || room.kind() == ZoneKind.BREAKROOM
					|| room.kind() == ZoneKind.MANAGER_OFFICE) {
				ensureSolidWall(room);
			}
		}
	}

	private void ensureSolidWall(RoomBox room) {
		int[] fallbackGlass = null;
		for (int a = room.i(); a < room.i() + room.w(); a++) {
			for (int b = room.j(); b < room.j() + room.h(); b++) {
				int c = cell(a, b);
				for (int d = 0; d < 4; d++) {
					int ni = a + DX[d], nj = b + DZ[d];
					if (!inside(ni, nj) || zones[cell(ni, nj)] == ZoneKind.OUTSIDE) continue;
					if (roomId[cell(ni, nj)] == roomId[c]) continue;
					Edge e = edge(c, d);
					if (e == Edge.WALL) return;
					if (e == Edge.GLASS_WALL && fallbackGlass == null) {
						fallbackGlass = new int[] {c, d};
					}
				}
			}
		}
		if (fallbackGlass != null) {
			setEdge(fallbackGlass[0], fallbackGlass[1], Edge.WALL);
		}
	}

	private static boolean isDoorNeighborAllowed(ZoneKind z) {
		return z != ZoneKind.RESTROOM && z != ZoneKind.BREAKROOM && z != ZoneKind.ARCHIVE_ROOM
				&& z != ZoneKind.MANAGER_OFFICE && z != ZoneKind.SERVER_ROOM && z != ZoneKind.JANITOR_CLOSET;
	}

	private static int[] edgeOpenings(long seed, int rx, int rz, int side) {
		SplittableRandom rng = new SplittableRandom(Level4Layout.hash(seed, rx, rz, EDGE_SALT + side));
		int a = 3 + rng.nextInt(4);
		int b = 9 + rng.nextInt(4);
		return new int[] {a, b};
	}

	/** Ensures every walkable cell in the region reaches every other walkable cell. */
	private void ensureConnected(SplittableRandom rng) {
		int[] comp = new int[N * N];
		int[] queue = new int[N * N];
		while (true) {
			Arrays.fill(comp, -1);
			int nextComp = 0;
			for (int start = 0; start < N * N; start++) {
				if (zones[start] == ZoneKind.SOLID_CORE || zones[start] == ZoneKind.OUTSIDE || comp[start] >= 0) continue;
				int head = 0, tail = 0;
				queue[tail++] = start;
				comp[start] = nextComp;
				while (head < tail) {
					int c = queue[head++];
					int i = c % N, j = c / N;
					for (int d = 0; d < 4; d++) {
						Edge e = edge(c, d);
						if (e != Edge.OPEN && e != Edge.DOOR) continue;
						int a = i + DX[d], b = j + DZ[d];
						if (!walkable(a, b)) continue;
						int nc = cell(a, b);
						if (comp[nc] < 0) {
							comp[nc] = nextComp;
							queue[tail++] = nc;
						}
					}
				}
				nextComp++;
			}
			if (nextComp <= 1) break;
			List<int[]> bridges = new ArrayList<>();
			for (int c = 0; c < N * N; c++) {
				if (comp[c] < 0) continue;
				int i = c % N, j = c / N;
				for (int d : new int[] {EAST, SOUTH}) {
					int a = i + DX[d], b = j + DZ[d];
					if (!walkable(a, b)) continue;
					int nc = cell(a, b);
					if (comp[nc] != comp[c]) bridges.add(new int[] {c, d});
				}
			}
			if (bridges.isEmpty()) break;
			int[] b = bridges.get(rng.nextInt(bridges.size()));
			setEdge(b[0], b[1], Edge.DOOR);
		}
	}

	private void placeExits(SplittableRandom rng, boolean omegaPlaced) {
		java.util.Set<Integer> usedCells = new java.util.HashSet<>();
		if (omegaPlaced) {
			for (RoomBox room : rooms) {
				if (room.kind() != ZoneKind.OMEGA_BASE) continue;
				// Permanent Level 5 & Level 6 stairwells inside Omega Base's corners
				int c5 = cell(room.i(), room.j());
				int c6 = cell(room.i() + room.w() - 1, room.j());
				exits.add(new PlacedExit(c5, NORTH, Level4Exit.OMEGA_STAIRS_5, true));
				exits.add(new PlacedExit(c6, NORTH, Level4Exit.OMEGA_STAIRS_6, true));
				usedCells.add(c5);
				usedCells.add(c6);
			}
		}

		List<int[]> wallSpots = new ArrayList<>();
		List<Integer> floorSpots = new ArrayList<>();
		for (int i = MARGIN + 1; i < N - MARGIN - 1; i++) {
			for (int j = MARGIN + 1; j < N - MARGIN - 1; j++) {
				int c = cell(i, j);
				ZoneKind z = zones[c];
				if (z != ZoneKind.OPEN_OFFICE && z != ZoneKind.SUITE && z != ZoneKind.DARK_WING) continue;
				floorSpots.add(c);
				for (int d = 0; d < 4; d++) {
					int ni = i + DX[d], nj = j + DZ[d];
					if (inside(ni, nj) && zones[cell(ni, nj)] == ZoneKind.OUTSIDE) continue;
					if (edge(c, d) == Edge.WALL) wallSpots.add(new int[] {c, d});
				}
			}
		}
		if (wallSpots.isEmpty()) return;

		for (Level4Exit ex : Level4Exit.values()) {
			if (ex == Level4Exit.OMEGA_STAIRS_5 || ex == Level4Exit.OMEGA_STAIRS_6) continue;
			if (rng.nextDouble() >= ex.chance) continue;
			if (ex == Level4Exit.HATCH_2) {
				while (!floorSpots.isEmpty()) {
					int c = floorSpots.remove(rng.nextInt(floorSpots.size()));
					if (usedCells.add(c)) {
						exits.add(new PlacedExit(c, NORTH, ex, false));
						break;
					}
				}
			} else {
				while (!wallSpots.isEmpty()) {
					int[] spot = wallSpots.remove(rng.nextInt(wallSpots.size()));
					if (usedCells.add(spot[0])) {
						exits.add(new PlacedExit(spot[0], spot[1], ex, !ex.vanishing));
						break;
					}
				}
			}
		}
	}
}
