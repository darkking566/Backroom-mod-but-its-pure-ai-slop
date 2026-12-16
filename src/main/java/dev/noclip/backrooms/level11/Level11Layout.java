package dev.noclip.backrooms.level11;

import static dev.noclip.backrooms.core.PlanNoise.below;
import static dev.noclip.backrooms.core.PlanNoise.hash;
import static dev.noclip.backrooms.core.PlanNoise.noise;
import static dev.noclip.backrooms.core.PlanNoise.unit;

import dev.noclip.backrooms.core.ServerState;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Level 11's city plan (docs/5-樓層/018-Level11-無盡城市.md 二.1): streets on a square grid of {@link #P}-block cells,
 * arterials every fifth line, canals in the hub; three rings by distance from the capital at the origin (Wikidot's hub,
 * an edge, Fandom's dead city); each cell a block of buildings, a park, a plaza, a car park or a special site
 * ({@link Level11Sites}). Pure and seeded: the generator, the exits and the tests ask the same questions anywhere.
 */
public final class Level11Layout {
	public static final int MIN_Y = -64, HEIGHT = 384, MAX_Y = MIN_Y + HEIGHT - 1;
	/** The street's surface block; people walk at GROUND + 1. Ground floors' slabs are at GROUND too. */
	public static final int GROUND = 64;
	/** Storey height: slab plus three blocks of room. */
	public static final int FLOOR_H = 4;
	/** Cell pitch: street centre lines every P blocks. */
	public static final int P = 64;
	/** Rings (二.1): the hub to here, the edge to {@link #DEAD_R}, the dead city beyond. Half the capital's width. */
	public static final int HUB_R = 1500, DEAD_R = 3000, CAPITAL_HALF = 440;
	/** The highest a building's roof may go (leaves room under the build limit for its roof gear). */
	public static final int ROOF_LIMIT = MAX_Y - 12;
	/** Canals run along x lines whose index mod 15 is this (north-south), inside the hub and edge. */
	static final int CANAL_EVERY = 15, CANAL_AT = 7;

	public enum Ring {
		HUB, EDGE, DEAD
	}

	/** What a cell holds. */
	public enum Use {
		TOWERS, MIDRISE, LOWRISE, PARK, PLAZA, PARKING, SITE
	}

	/** Building kinds (附件〈高樓內裝〉第二節 1; the low ones for the rest of the city). */
	public enum Arch {
		OFFICE(true, 14, 48), RESI_WEST(true, 12, 36), HOTEL(true, 12, 30), MIXED(true, 10, 26), DECO(true, 18, 52), SPIRE(true, 30, 60),
		RESI_EAST(true, 22, 34), PANEL(true, 9, 14), UNFINISHED(true, 6, 16), HOSPITAL(true, 6, 14),
		APARTMENT(false, 3, 8), OFFICE_LOW(false, 3, 8), SHOPS(false, 1, 3), STRIP_MALL(false, 1, 1), HOUSE(false, 1, 2),
		WAREHOUSE(false, 1, 2), FACTORY(false, 1, 3), SCHOOL(false, 2, 3), CHURCH_OLD(false, 2, 3),
		/** Fandom's estate towers (F01, F02, F05, F06): slim, tiled, bays of windows and balconies, a crown on top. */
		RESI_SLIM(true, 22, 34);

		public final boolean tower;
		public final int minFloors, maxFloors;

		Arch(boolean tower, int minFloors, int maxFloors) {
			this.tower = tower;
			this.minFloors = minFloors;
			this.maxFloors = maxFloors;
		}
	}

	/**
	 * One building. Footprint {@code [x0,x1]×[z0,z1]} inclusive; {@code floors} storeys of {@link #FLOOR_H} from GROUND;
	 * {@code front}: the street side its entrance faces (L11 facing). {@code shell}: Wikidot's concrete cliff, solid and
	 * unbreakable, only ever a low or mid building (決策 9). {@code style}: facade variant; {@code tint}: paint colour.
	 */
	public record Building(long id, Arch arch, Ring ring, int x0, int z0, int x1, int z1, int floors, int front, boolean shell, int style,
			int tint) {
		public int w() {
			return x1 - x0 + 1;
		}

		public int d() {
			return z1 - z0 + 1;
		}

		public int floorY(int floor) {
			return GROUND + floor * FLOOR_H;
		}

		/** The roof slab's y. */
		public int roofY() {
			return floorY(floors);
		}

		public boolean contains(int x, int z) {
			return x >= x0 && x <= x1 && z >= z0 && z <= z1;
		}

		public boolean dead() {
			return ring == Ring.DEAD;
		}
	}

	/** A cell: its interior {@code [x0,x1]×[z0,z1]} (inside the streets around it), its use, its buildings. */
	public record Cell(int i, int j, Ring ring, Use use, int x0, int z0, int x1, int z1, List<Building> buildings,
			Level11Sites.@Nullable Site site) {
		public boolean capital() {
			return Math.abs((x0 + x1) / 2) <= CAPITAL_HALF && Math.abs((z0 + z1) / 2) <= CAPITAL_HALF;
		}

		public @Nullable Building buildingAt(int x, int z) {
			for (Building b : buildings) {
				if (b.contains(x, z)) return b;
			}
			return null;
		}
	}

	private static final int CACHE = 4096;
	private static final Map<Long, Cell> CELLS = ServerState.track(Collections.synchronizedMap(new LinkedHashMap<>(256, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, Cell> eldest) {
			return size() > CACHE;
		}
	}));

	private Level11Layout() {
	}

	// --- rings ----------------------------------------------------------------------------------------------------

	public static Ring ring(int x, int z) {
		double d = Math.hypot(x, z);
		return d < HUB_R ? Ring.HUB : d < DEAD_R ? Ring.EDGE : Ring.DEAD;
	}

	public static boolean inCapital(int x, int z) {
		return Math.abs(x) <= CAPITAL_HALF && Math.abs(z) <= CAPITAL_HALF;
	}

	// --- streets ---------------------------------------------------------------------------------------------------

	public static int cellOf(int coord) {
		return Math.floorDiv(coord, P);
	}

	/** The street line nearest a coordinate (lines at multiples of P). */
	public static int lineOf(int coord) {
		return Math.floorDiv(coord + P / 2, P);
	}

	public static boolean arterial(int line) {
		return Math.floorMod(line, 5) == 0;
	}

	/** A north-south canal runs on this x line (hub and edge only; the caller checks the ring). */
	public static boolean canalLine(int lineX) {
		return Math.floorMod(lineX, CANAL_EVERY) == CANAL_AT;
	}

	/**
	 * Half a street's width at a line (blocks each side of {@code line*P}); {@code along} is a coordinate along the line
	 * (its ring). Arterials 18 wide, the rest 12; in the dead city 8 and 4 (Fandom: buildings almost touching); canals 22.
	 */
	public static int halfWidth(int line, boolean xLine, int along) {
		// the ring at the middle of this segment (crossing to crossing), so a street keeps one width along a block
		if (Level11Scenes.inSpan(line, xLine, cellOf(along))) return 0;
		int at = line * P, mid = cellOf(along) * P + P / 2;
		Ring ring = xLine ? ring(at, mid) : ring(mid, at);
		if (xLine && ring != Ring.DEAD && canalLine(line)) return 11;
		if (ring == Ring.DEAD) return arterial(line) ? 4 : 2;
		// narrow enough that the walls close in over the street (B05 review, 2026-12-16)
		return arterial(line) ? 8 : 5;
	}

	/** Sidewalk width for a street of this half width. */
	public static int sidewalk(int half) {
		return half >= 8 ? 3 : half >= 5 ? 2 : half >= 4 ? 1 : 0;
	}

	// --- cells -----------------------------------------------------------------------------------------------------

	public static Cell cell(long seed, int i, int j) {
		long key = (long) i << 32 ^ (j & 0xFFFFFFFFL) ^ seed * 31;
		Cell c = CELLS.get(key);
		if (c == null) {
			c = makeCell(seed, i, j);
			CELLS.put(key, c);
		}
		return c;
	}

	public static Cell cellAt(long seed, int x, int z) {
		return cell(seed, cellOf(x), cellOf(z));
	}

	public static @Nullable Building buildingAt(long seed, int x, int z) {
		return cellAt(seed, x, z).buildingAt(x, z);
	}

	private static Cell makeCell(long seed, int i, int j) {
		int cx = i * P + P / 2, cz = j * P + P / 2;
		int x0 = i * P + halfWidth(i, true, cz), x1 = (i + 1) * P - halfWidth(i + 1, true, cz) - 1;
		int z0 = j * P + halfWidth(j, false, cx), z1 = (j + 1) * P - halfWidth(j + 1, false, cx) - 1;
		Ring ring = ring(cx, cz);
		Level11Sites.Site site = Level11Sites.at(seed, i, j);
		if (site != null) return new Cell(i, j, ring, Use.SITE, x0, z0, x1, z1, site.buildings(seed, i, j, x0, z0, x1, z1), site);
		Use use = use(seed, i, j, ring, inCapital(cx, cz));
		List<Building> list = new ArrayList<>();
		switch (use) {
			case TOWERS -> towers(seed, i, j, ring, x0, z0, x1, z1, list);
			case MIDRISE -> rows(seed, i, j, ring, x0, z0, x1, z1, false, list);
			case LOWRISE -> lowrise(seed, i, j, ring, x0, z0, x1, z1, list);
			default -> {
			}
		}
		return new Cell(i, j, ring, use, x0, z0, x1, z1, List.copyOf(list), null);
	}

	/** Density from noise, highest in the capital's middle and the dead city's tower fields. */
	static double density(long seed, int i, int j) {
		double n = noise(seed, i / 5.0, j / 5.0, 11) * 0.7 + noise(seed, i / 1.7, j / 1.7, 12) * 0.3;
		double d = Math.hypot(i * P, j * P);
		double core = Math.max(0, 1 - d / 900.0);
		return Math.min(1, n * 0.85 + core * 0.45);
	}

	static Use use(long seed, int i, int j, Ring ring, boolean capital) {
		double r = unit(seed, i, j, 21), d = density(seed, i, j);
		if (ring == Ring.DEAD) {
			if (r < 0.04) return Use.PLAZA;
			return d > 0.45 ? Use.TOWERS : Use.MIDRISE;
		}
		if (!capital) {
			if (r < 0.06) return Use.PARK;
			if (r < 0.09) return Use.PLAZA;
			if (r < 0.15) return Use.PARKING;
		} else if (r < 0.05) return Use.PARK;
		else if (r < 0.09) return Use.PLAZA;
		if (ring == Ring.EDGE) d -= 0.15;
		if (d > 0.58) return Use.TOWERS;
		if (d > 0.38) return Use.MIDRISE;
		return Use.LOWRISE;
	}

	private static int floors(long seed, long id, Arch a, Ring ring, boolean capital) {
		int lo = a.minFloors, hi = a.maxFloors;
		if (capital && a.tower) hi += 8;
		double r = unit(seed, (int) id, (int) (id >>> 32), 31);
		int f = lo + (int) Math.round(r * r * (hi - lo));
		return Math.max(1, Math.min(f, (ROOF_LIMIT - GROUND) / FLOOR_H - 1));
	}

	/** The street side of a footprint nearest a cell edge: where its door goes. */
	static int front(int x0, int z0, int x1, int z1, int cx0, int cz0, int cx1, int cz1) {
		int n = z0 - cz0, s = cz1 - z1, w = x0 - cx0, e = cx1 - x1;
		int best = Math.min(Math.min(n, s), Math.min(w, e));
		return best == s ? L11.SOUTH : best == n ? L11.NORTH : best == e ? L11.EAST : L11.WEST;
	}

	private static Arch towerArch(long seed, long id, Ring ring) {
		double r = unit(seed, (int) id, (int) (id >>> 32), 41);
		if (ring == Ring.DEAD) return r < 0.45 ? Arch.RESI_EAST : r < 0.8 ? Arch.PANEL : Arch.UNFINISHED;
		if (ring == Ring.EDGE) {
			if (r < 0.12) return Arch.RESI_EAST;
			if (r < 0.2) return Arch.PANEL;
		}
		if (r < 0.34) return Arch.OFFICE;
		if (r < 0.5) return Arch.RESI_WEST;
		if (r < 0.6) return Arch.HOTEL;
		if (r < 0.72) return Arch.MIXED;
		if (r < 0.8) return Arch.DECO;
		if (r < 0.84) return Arch.SPIRE;
		if (r < 0.9) return Arch.HOSPITAL;
		if (r < 0.95) return Arch.UNFINISHED;
		return Arch.OFFICE;
	}

	static long id(long seed, int i, int j, int k) {
		return hash(seed, i, j, 900 + k);
	}

	static Building building(long seed, int i, int j, int k, Arch arch, Ring ring, int x0, int z0, int x1, int z1, int front,
			boolean capital) {
		long id = id(seed, i, j, k);
		int floors = floors(seed, id, arch, ring, capital);
		boolean shell = !arch.tower && ring != Ring.DEAD && !capital && arch != Arch.HOUSE && arch != Arch.STRIP_MALL
				&& unit(seed, (int) id, (int) (id >>> 32), 51) < 1 / 3.0;
		int style = below(seed, (int) id, (int) (id >>> 32), 52, 8), tint = below(seed, (int) id, (int) (id >>> 32), 53, 16);
		return new Building(id, arch, ring, x0, z0, x1, z1, floors, front, shell, style, tint);
	}

	/** 1, 2 or 4 towers on their own plots, set back a little behind a plaza. */
	private static void towers(long seed, int i, int j, Ring ring, int x0, int z0, int x1, int z1, List<Building> out) {
		int w = x1 - x0 + 1, d = z1 - z0 + 1;
		boolean capital = inCapital(x0, z0);
		// never one fat tower filling the block: two or four slimmer ones
		int split = 1 + below(seed, i, j, 61, 2);
		int min = 24;
		if (split == 2 && (w < min * 2 + 2 || d < min * 2 + 2)) split = 1;
		if (split == 1 && Math.max(w, d) < min * 2 + 2) split = 0;
		List<int[]> lots = new ArrayList<>();
		if (split == 0) lots.add(new int[] {x0, z0, x1, z1});
		else if (split == 1) {
			if (w >= d) {
				int m = x0 + w / 2;
				lots.add(new int[] {x0, z0, m - 1, z1});
				lots.add(new int[] {m, z0, x1, z1});
			} else {
				int m = z0 + d / 2;
				lots.add(new int[] {x0, z0, x1, m - 1});
				lots.add(new int[] {x0, m, x1, z1});
			}
		} else {
			int mx = x0 + w / 2, mz = z0 + d / 2;
			lots.add(new int[] {x0, z0, mx - 1, mz - 1});
			lots.add(new int[] {mx, z0, x1, mz - 1});
			lots.add(new int[] {x0, mz, mx - 1, z1});
			lots.add(new int[] {mx, mz, x1, z1});
		}
		int k = 0;
		for (int[] lot : lots) {
			int gap = ring == Ring.DEAD ? 1 : 1 + below(seed, i, j, 62 + k, 3);
			int[] f = {lot[0] + gap, lot[1] + gap, lot[2] - gap, lot[3] - gap};
			long id = id(seed, i, j, k);
			Arch arch = towerArch(seed, id, ring);
			if (arch == Arch.PANEL) {
				// panel blocks are long and thin: a slab across the lot
				if (f[2] - f[0] >= f[3] - f[1]) {
					int mid = (f[1] + f[3]) / 2;
					f[1] = mid - 6;
					f[3] = mid + 6;
				} else {
					int mid = (f[0] + f[2]) / 2;
					f[0] = mid - 6;
					f[2] = mid + 6;
				}
			}
			if (f[2] - f[0] + 1 < 22 || f[3] - f[1] + 1 < 13) {
				k++;
				continue;
			}
			out.add(building(seed, i, j, k, arch, ring, f[0], f[1], f[2], f[3], front(f[0], f[1], f[2], f[3], x0, z0, x1, z1), capital));
			k++;
		}
	}

	/** A perimeter of mid-rise buildings shoulder to shoulder along the streets, a yard in the middle. */
	private static void rows(long seed, int i, int j, Ring ring, int x0, int z0, int x1, int z1, boolean low, List<Building> out) {
		boolean capital = inCapital(x0, z0);
		int depth = 12 + below(seed, i, j, 71, 4);
		int gap = ring == Ring.DEAD ? 1 : 0;
		int k = 0;
		// north and south rows run the full width; west and east rows fill between them
		for (int side = 0; side < 4; side++) {
			boolean ns = side < 2;
			int a0 = ns ? x0 : x0, a1 = ns ? x1 : x1;
			if (!ns) {
				a0 = z0 + depth + gap;
				a1 = z1 - depth - gap;
			}
			int at = a0;
			while (at <= a1) {
				int len = 10 + below(seed, i, j, 80 + k, 9);
				int end = Math.min(a1, at + len - 1);
				if (a1 - end < 8) end = a1;
				if (end - at + 1 >= 8) {
					int bx0, bz0, bx1, bz1, front;
					switch (side) {
						case 0 -> {
							bx0 = at;
							bx1 = end;
							bz0 = z0;
							bz1 = z0 + depth - 1;
							front = L11.NORTH;
						}
						case 1 -> {
							bx0 = at;
							bx1 = end;
							bz0 = z1 - depth + 1;
							bz1 = z1;
							front = L11.SOUTH;
						}
						case 2 -> {
							bz0 = at;
							bz1 = end;
							bx0 = x0;
							bx1 = x0 + depth - 1;
							front = L11.WEST;
						}
						default -> {
							bz0 = at;
							bz1 = end;
							bx0 = x1 - depth + 1;
							bx1 = x1;
							front = L11.EAST;
						}
					}
					Arch arch = ring == Ring.DEAD ? (unit(seed, i, j, 90 + k) < 0.5 ? Arch.UNFINISHED : Arch.APARTMENT)
							: low ? Arch.SHOPS : pickMid(seed, i, j, k);
					out.add(building(seed, i, j, k, arch, ring, bx0, bz0, bx1, bz1, front, capital));
				}
				at = end + 1 + gap;
				k++;
			}
		}
	}

	private static Arch pickMid(long seed, int i, int j, int k) {
		double r = unit(seed, i, j, 100 + k);
		return r < 0.45 ? Arch.APARTMENT : r < 0.75 ? Arch.OFFICE_LOW : r < 0.95 ? Arch.SHOPS : Arch.CHURCH_OLD;
	}

	/** The low city: a strip mall behind its car park, a row of shops, houses with yards, a warehouse, a school. */
	private static void lowrise(long seed, int i, int j, Ring ring, int x0, int z0, int x1, int z1, List<Building> out) {
		boolean capital = inCapital(x0, z0);
		double r = unit(seed, i, j, 120);
		if (r < 0.25) {
			// W03: one long row of single-storey shops at the back, the car park in front (south)
			out.add(building(seed, i, j, 0, Arch.STRIP_MALL, ring, x0 + 2, z0 + 2, x1 - 2, z0 + 15, L11.SOUTH, capital));
		} else if (r < 0.5) {
			int w = 14, d = 14;
			int k = 0;
			for (int x = x0 + 1; x + w - 1 <= x1 - 1; x += w + 3) {
				for (int z = z0 + 1; z + d - 1 <= z1 - 1; z += d + 4) {
					out.add(building(seed, i, j, k++, Arch.HOUSE, ring, x + 2, z + 2, x + w - 3, z + d - 3,
							front(x + 2, z + 2, x + w - 3, z + d - 3, x0, z0, x1, z1), capital));
				}
			}
		} else if (r < 0.65) {
			out.add(building(seed, i, j, 0, unit(seed, i, j, 121) < 0.5 ? Arch.WAREHOUSE : Arch.FACTORY, ring, x0 + 3, z0 + 3, x1 - 3, z1 - 3,
					L11.SOUTH, capital));
		} else if (r < 0.72) {
			out.add(building(seed, i, j, 0, Arch.SCHOOL, ring, x0 + 4, z0 + 4, x1 - 4, z0 + 22, L11.NORTH, capital));
		} else {
			rows(seed, i, j, ring, x0, z0, x1, z1, true, out);
		}
	}
}
