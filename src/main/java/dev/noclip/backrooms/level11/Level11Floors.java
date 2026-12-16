package dev.noclip.backrooms.level11;

import static dev.noclip.backrooms.core.PlanNoise.below;
import static dev.noclip.backrooms.core.PlanNoise.unit;
import static dev.noclip.backrooms.level11.L11.of;
import static dev.noclip.backrooms.level11.L11.tinted;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.level11.L11.Mat;
import dev.noclip.backrooms.level11.Level11Layout.Arch;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Ring;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * One storey of a Level 11 building (附件〈高樓內裝〉第二、三節): the facade around it, the stair and lift core in the
 * middle, a corridor ring around the core, rooms in the bands outside it with their walls and doors, lights, and what
 * is in each room ({@link Level11Furnish}). A plan is four layers of codes over the footprint: the slab, then the three
 * blocks of room above it. The roof is plan {@code floors}. Pure and cached per building and floor.
 */
public final class Level11Floors {
	/** What a floor is for. */
	public enum Use {
		LOBBY, OFFICE, HOME, HOTEL, WARD, SHOP, HALL, CLASS, MECH, RAW, VACANT, ROOF
	}

	/** How a floor is divided. */
	public enum Template {
		OPEN, CELLULAR, HALLS
	}

	/** What a room is; picks its floor, walls and furniture. */
	public enum Kind {
		CORRIDOR, LOBBY, OPEN_OFFICE, OFFICE, MEETING, BREAK, APARTMENT, HOTEL_ROOM, WARD, SHOP, HALL, CLASSROOM, MECH, STORAGE, RAW,
		VACANT, RESTROOM, ROOFTOP
	}

	/** A room: its free cells {@code [x0,x1]×[z0,z1]} in plan coordinates, its kind, the door it opens from (-1: none). */
	public record Room(int x0, int z0, int x1, int z1, Kind kind, int doorX, int doorZ, int tint) {
		public int w() {
			return x1 - x0 + 1;
		}

		public int d() {
			return z1 - z0 + 1;
		}
	}

	/** A storey: codes at the slab and the three blocks above it, index {@code z * w + x}. */
	public record Plan(int w, int d, int[] slab, int[] l1, int[] l2, int[] l3, Use use, Template template, List<Room> rooms) {
		public int at(int layer, int x, int z) {
			int i = z * w + x;
			return switch (layer) {
				case 0 -> slab[i];
				case 1 -> l1[i];
				case 2 -> l2[i];
				default -> l3[i];
			};
		}

		public void put(int layer, int x, int z, int code) {
			if (x < 0 || z < 0 || x >= w || z >= d) return;
			int i = z * w + x;
			switch (layer) {
				case 0 -> slab[i] = code;
				case 1 -> l1[i] = code;
				case 2 -> l2[i] = code;
				default -> l3[i] = code;
			}
		}

		public boolean free(int x, int z) {
			if (x < 0 || z < 0 || x >= w || z >= d) return false;
			int i = z * w + x;
			return l1[i] == L11.AIR && l2[i] == L11.AIR;
		}
	}

	/** The core: outer box with its walls. Towers: stairwell, wall, two lifts, a service room. Others: the stairwell. */
	public static final int TOWER_CORE_W = 12, CORE_D = 8, STAIR_CORE_W = 6;

	private static final int CACHE = 384;
	private static final Map<Long, Plan> PLANS = ServerState.track(Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, Plan> eldest) {
			return size() > CACHE;
		}
	}));

	private Level11Floors() {
	}

	public static Plan plan(long seed, Building b, int floor) {
		long key = b.id() * 1031 + floor;
		Plan p = PLANS.get(key);
		if (p == null) {
			p = make(seed, b, floor);
			PLANS.put(key, p);
		}
		return p;
	}

	// --- what each floor is --------------------------------------------------------------------------------------

	static int salt(Building b, int floor) {
		return (int) (b.id() ^ b.id() >>> 32) + floor * 7919;
	}

	public static Use use(long seed, Building b, int floor) {
		if (floor >= b.floors()) return Use.ROOF;
		int s = salt(b, floor);
		Arch a = b.arch();
		if (floor == 0) {
			return switch (a) {
				case MIXED, SHOPS, STRIP_MALL -> Use.SHOP;
				case HOUSE -> Use.HOME;
				case WAREHOUSE, FACTORY, CHURCH_OLD -> Use.HALL;
				case SCHOOL -> Use.CLASS;
				case APARTMENT -> unit(seed, s, 1, 401) < 0.5 ? Use.SHOP : Use.LOBBY;
				default -> Use.LOBBY;
			};
		}
		if (a.tower && floor % 15 == 14) return Use.MECH;
		if (a == Arch.UNFINISHED && (floor >= built(b) || (b.dead() && floor == 2)
				|| (!b.dead() && floor == 4 && Level11Scenes.isSceneCell(Level11Layout.cellOf(b.x0()), Level11Layout.cellOf(b.z0()))))) {
			return Use.RAW;
		}
		if (b.dead() && floor > 0 && unit(seed, s, 93, 493) < 0.12) return Use.RAW;
		if (b.dead() && unit(seed, s, 2, 402) < 0.3) return Use.VACANT;
		if (unit(seed, s, 3, 403) < 0.07) return Use.VACANT;
		return switch (a) {
			case OFFICE, SPIRE, DECO, OFFICE_LOW -> Use.OFFICE;
			case HOTEL -> Use.HOTEL;
			case HOSPITAL -> Use.WARD;
			case MIXED -> floor <= 2 ? Use.OFFICE : Use.HOME;
			case WAREHOUSE, FACTORY, CHURCH_OLD -> Use.HALL;
			case SCHOOL -> Use.CLASS;
			case SHOPS, STRIP_MALL -> Use.HOME;
			case UNFINISHED -> unit(seed, s, 4, 404) < 0.5 ? Use.OFFICE : Use.HOME;
			default -> Use.HOME;
		};
	}

	/** An unfinished tower is fitted out to here; above it, bare slabs and columns. */
	static int built(Building b) {
		return 1 + (int) (Math.floorMod(b.id(), 1000) / 1000.0 * Math.max(1, b.floors() / 2));
	}

	static Template template(long seed, Building b, int floor, Use use) {
		int s = salt(b, floor);
		double r = unit(seed, s, 5, 405);
		return switch (use) {
			case OFFICE -> r < 0.4 ? Template.OPEN : r < 0.75 ? Template.CELLULAR : Template.HALLS;
			case HOME, HOTEL, WARD -> Template.CELLULAR;
			case CLASS -> Template.HALLS;
			default -> Template.OPEN;
		};
	}

	static boolean lit(long seed, Building b, int floor) {
		if (b.dead()) return false;
		double r = unit(seed, salt(b, floor), 6, 406);
		return r < (b.ring() == Ring.EDGE ? 0.7 : 0.9);
	}

	// --- making a plan ------------------------------------------------------------------------------------------

	static Plan make(long seed, Building b, int floor) {
		int w = b.w(), d = b.d(), n = w * d;
		Use use = use(seed, b, floor);
		Template t = template(seed, b, floor, use);
		Plan p = new Plan(w, d, new int[n], new int[n], new int[n], new int[n], use, t, new ArrayList<>());
		if (b.shell()) {
			shell(seed, b, floor, p);
			return p;
		}
		int s = salt(b, floor);
		int floorCode = floorCode(seed, b, floor, use);
		for (int i = 0; i < n; i++) p.slab[i] = floorCode;
		int[] core = coreBox(b);
		if (use == Use.ROOF) {
			roof(seed, b, p, core);
			Level11Furnish.furnish(seed, b, floor, p);
			return p;
		}
		facade(seed, b, floor, p);
		if (core != null) core(seed, b, floor, p, core);
		if (use == Use.RAW) {
			// W05: bare concrete, a few warm work lights, the builders' leftovers
			raw(seed, b, p, core);
			lights(seed, b, floor, p, lit(seed, b, floor), core);
			Level11Furnish.furnish(seed, b, floor, p);
			return p;
		}
		rooms(seed, b, floor, p, core, use, t, s);
		if (b.dead() && floor > 0 && floor < b.floors()) deadCityTwist(seed, b, floor, p, core, s);
		boolean lit = lit(seed, b, floor);
		lights(seed, b, floor, p, lit, core);
		Level11Furnish.furnish(seed, b, floor, p);
		return p;
	}

	static int floorCode(long seed, Building b, int floor, Use use) {
		int tint = below(seed, salt(b, floor), 7, 407, 16);
		return switch (use) {
			case OFFICE, HOTEL -> tinted(Mat.CARPET, tint);
			case HOME -> unit(seed, salt(b, floor), 8, 408) < 0.5 ? of(Mat.FLOOR_WOOD) : of(Mat.FLOOR_VINYL);
			case WARD, CLASS -> of(Mat.FLOOR_VINYL);
			case LOBBY -> of(b.arch() == Arch.DECO || b.arch() == Arch.HOTEL ? Mat.FLOOR_TERRAZZO : Mat.FLOOR_TILE);
			case SHOP -> of(Mat.FLOOR_TILE);
			case ROOF -> of(Mat.ROOF_GRAVEL);
			default -> of(Mat.SLAB_CONCRETE);
		};
	}

	/** The core's outer box in plan coordinates {x0,z0,x1,z1}, or null for a one-storey building. */
	static int[] coreBox(Building b) {
		if (b.floors() < 2) return null;
		int cw = b.arch().tower ? TOWER_CORE_W : STAIR_CORE_W;
		int x0 = (b.w() - cw) / 2, z0 = (b.d() - CORE_D) / 2;
		if (x0 < 1 || z0 < 1) return null;
		return new int[] {x0, z0, x0 + cw - 1, z0 + CORE_D - 1};
	}

	// --- the facade ----------------------------------------------------------------------------------------------

	/** Which facade family an arch and style draw. */
	enum Skin {
		CURTAIN, PUNCHED, PANEL, BRICK, STONE, RAW, BAY
	}

	static Skin skin(Building b) {
		return switch (b.arch()) {
			case OFFICE, SPIRE -> b.style() < 6 ? Skin.CURTAIN : Skin.STONE;
			case HOTEL -> b.style() < 3 ? Skin.CURTAIN : Skin.STONE;
			case DECO, CHURCH_OLD -> Skin.STONE;
			case RESI_EAST, PANEL -> Skin.PANEL;
			case RESI_SLIM -> Skin.BAY;
			case UNFINISHED -> Skin.RAW;
			case APARTMENT, SHOPS, WAREHOUSE, FACTORY, SCHOOL -> b.style() < 5 ? Skin.BRICK : Skin.PUNCHED;
			default -> b.style() < 4 ? Skin.PUNCHED : Skin.BRICK;
		};
	}

	static Mat wallMat(Building b, Skin skin) {
		return switch (skin) {
			case CURTAIN -> Mat.SPANDREL;
			case STONE -> b.style() % 2 == 0 ? Mat.STONE_BEIGE : Mat.STONE_GREY;
			case PANEL -> b.dead() ? Mat.CONCRETE_RAW : Mat.PANEL_GREY;
			case BRICK -> b.style() % 3 == 0 ? Mat.BRICK_BROWN : b.dead() ? Mat.BRICK_RAW : Mat.BRICK_RED;
			case RAW -> Mat.CONCRETE_RAW;
			case BAY -> Mat.FACADE_TILE;
			default -> b.dead() ? Mat.PLASTER_OLD : b.style() % 2 == 0 ? Mat.STUCCO : Mat.CONCRETE;
		};
	}

	static Mat glass(Building b) {
		if (b.dead()) return Mat.WINDOW_OLD;
		return switch (b.style() % 4) {
			case 0 -> Mat.CURTAIN_BLUE;
			case 1 -> Mat.CURTAIN_GREEN;
			case 2 -> Mat.CURTAIN_GREY;
			default -> Mat.WINDOW;
		};
	}

	/** The trim a facade is picked out in (string courses, corners), or null for skins that have none. */
	static @Nullable Mat trim(Skin skin, Mat wall) {
		return switch (skin) {
			case STONE -> Mat.CORNICE;
			case BRICK -> Mat.STONE_BEIGE;
			case PUNCHED -> wall == Mat.CONCRETE ? Mat.STONE_BEIGE : Mat.CONCRETE;
			default -> null;
		};
	}

	/** Whether this storey's slab edge is a string course (brick and render every floor, stone every third). */
	static boolean course(Skin skin, int floor) {
		return floor > 0 && (skin == Skin.STONE ? floor % 3 == 0 : skin == Skin.BRICK || skin == Skin.PUNCHED);
	}

	/** Where along a face a cell is, and whether it is on the entrance side. */
	static int faceOf(Building b, int x, int z) {
		int w = b.w(), d = b.d();
		if (z == 0) return L11.NORTH;
		if (z == d - 1) return L11.SOUTH;
		if (x == 0) return L11.WEST;
		if (x == w - 1) return L11.EAST;
		return -1;
	}

	static void facade(long seed, Building b, int floor, Plan p) {
		int w = p.w(), d = p.d();
		Skin skin = skin(b);
		// a glass tower stands on a stone podium: its two lowest storeys are stone with big windows
		if (skin == Skin.CURTAIN && b.arch().tower && b.floors() >= 10 && floor <= 1) skin = Skin.STONE;
		// an estate tower stands on two storeys of cream stone
		if (skin == Skin.BAY && floor <= 1) skin = Skin.STONE;
		Mat wall = wallMat(b, skin), glass = skin == Skin.CURTAIN ? glass(b) : b.dead() ? Mat.WINDOW_OLD : Mat.WINDOW;
		boolean ground = floor == 0;
		Use use = p.use();
		boolean rawAbove = skin == Skin.RAW && floor >= built(b);
		Mat trim = trim(skin, wall);
		// a darker plinth round the ground floor, a frieze under the roof
		Mat plinth = wall == Mat.STONE_GREY || wall == Mat.PANEL_GREY ? Mat.CONCRETE_DARK : Mat.STONE_GREY;
		boolean top = floor > 0 && floor == b.floors() - 1;
		for (int z = 0; z < d; z++) {
			for (int x = 0; x < w; x++) {
				int face = faceOf(b, x, z);
				if (face < 0) continue;
				boolean corner = (x == 0 || x == w - 1) && (z == 0 || z == d - 1);
				int along = face == L11.NORTH || face == L11.SOUTH ? x : z;
				int span = face == L11.NORTH || face == L11.SOUTH ? w : d;
				if (skin == Skin.BAY) {
					bay(b, floor, p, x, z, face, along, span, corner, glass);
					continue;
				}
				if (rawAbove) {
					// bare structure: columns every six, an edge kerb, nothing else
					if (corner || along % 6 == 0) for (int l = 1; l <= 3; l++) p.put(l, x, z, of(Mat.COLUMN));
					else if (unit(seed, x + floor * 131, z, 409) < 0.3) p.put(1, x, z, of(Mat.SCAFFOLD));
					continue;
				}
				p.put(0, x, z, of(skin == Skin.CURTAIN ? Mat.SPANDREL : trim != null && course(skin, floor) ? trim : wall));
				if (corner) {
					// quoins: the corner in the trim stone on brick and render
					Mat c = skin == Skin.CURTAIN ? Mat.MULLION : trim != null && skin != Skin.STONE ? trim : wall;
					for (int l = 1; l <= 3; l++) p.put(l, x, z, of(ground && l == 1 && skin != Skin.CURTAIN ? plinth : c));
					continue;
				}
				boolean front = face == b.front();
				if (ground && front && (use == Use.SHOP || use == Use.LOBBY)) {
					int mid = span / 2;
					boolean door = along == mid || along == mid - 1;
					boolean pier = along % 5 == 0;
					if (door) {
						p.put(1, x, z, of(Mat.DOOR_GLASS, face));
						p.put(2, x, z, L11.top(of(Mat.DOOR_GLASS, face)));
					} else {
						int c = of(pier ? wall : Mat.STOREFRONT);
						p.put(1, x, z, c);
						p.put(2, x, z, c);
					}
					p.put(3, x, z, use == Use.SHOP ? L11.of(Mat.AWNING, face, b.tint()) : of(wall));
					continue;
				}
				if (ground && front) {
					int mid = span / 2;
					if (along == mid) {
						Mat door = b.arch() == Arch.HOUSE ? Mat.DOOR_APARTMENT : b.arch() == Arch.WAREHOUSE || b.arch() == Arch.FACTORY ? Mat.DOOR_FIRE
								: Mat.DOOR_GLASS;
						p.put(1, x, z, of(door, face));
						p.put(2, x, z, L11.top(of(door, face)));
						p.put(3, x, z, of(wall));
						continue;
					}
				}
				switch (skin) {
					case CURTAIN -> {
						int c = along % 3 == 0 ? of(Mat.MULLION) : of(glass);
						for (int l = 1; l <= 3; l++) p.put(l, x, z, c);
					}
					case PANEL -> {
						boolean win = along % 4 == 1 || along % 4 == 2;
						p.put(1, x, z, of(wall));
						p.put(2, x, z, win ? of(glass) : of(wall));
						p.put(3, x, z, win ? of(glass) : of(wall));
					}
					default -> {
						int bay = skin == Skin.STONE ? 4 : 3;
						boolean win = along % bay != 0 && span > 4;
						p.put(1, x, z, of(wall));
						p.put(2, x, z, win ? of(glass) : of(wall));
						p.put(3, x, z, win && skin != Skin.STONE ? of(glass) : of(wall));
						if (top && trim != null) p.put(3, x, z, of(Mat.CORNICE));
					}
				}
				if (ground && skin != Skin.CURTAIN && skin != Skin.RAW && p.at(1, x, z) == of(wall)) p.put(1, x, z, of(plinth));
				// weathering: patched brick in a darker batch; rain streaks of old plaster under some windows, all the way down
				if (!ground && (wall == Mat.BRICK_RED || wall == Mat.BRICK_BROWN)) {
					if (unit(seed, (int) b.id() + along / 4 * 7 + face * 101, floor / 2, 441) < 0.22) {
						Mat other = wall == Mat.BRICK_RED ? Mat.BRICK_BROWN : Mat.BRICK_RED;
						for (int l = 1; l <= 3; l++) if (p.at(l, x, z) == of(wall)) p.put(l, x, z, of(other));
					}
				} else if (!ground && (wall == Mat.STUCCO || wall == Mat.CONCRETE) && along % 3 != 0
						&& unit(seed, (int) b.id() + along * 13, face, 442) < 0.18 && p.at(1, x, z) == of(wall)) {
					p.put(1, x, z, of(Mat.PLASTER_OLD));
				}
			}
		}
	}

	/**
	 * An estate tower's storey (F01, F02): tiled wall in the building's tint, bays of two windows round a recessed
	 * balcony, a cream band every sixth floor.
	 */
	private static void bay(Building b, int floor, Plan p, int x, int z, int face, int along, int span, boolean corner, Mat glass) {
		int tile = L11.tinted(Mat.FACADE_TILE, b.tint()), cream = of(Mat.STONE_BEIGE);
		// from afar the photos show brown walls with dark slots, not a cream grid: cream only every sixth floor's edge
		p.put(0, x, z, floor % 6 == 0 ? cream : tile);
		if (corner) {
			for (int l = 1; l <= 3; l++) p.put(l, x, z, tile);
			return;
		}
		int k = Math.floorMod(along - span / 2, 8);
		switch (k) {
			case 1, 7 -> {
				p.put(1, x, z, tile);
				p.put(2, x, z, of(glass));
				p.put(3, x, z, of(glass));
			}
			case 3, 4, 5 -> {
				// the balcony: a rail, open above it into the dark room behind
				p.put(1, x, z, of(Mat.RAILING, face));
				p.put(2, x, z, L11.AIR);
				p.put(3, x, z, k == 4 ? tile : L11.AIR);
			}
			default -> {
				for (int l = 1; l <= 3; l++) p.put(l, x, z, tile);
			}
		}
	}

	/**
	 * What stands out from the walls (outside the footprint, so drawn straight into the world): fire escapes down the
	 * front of brick and render blocks of five storeys or more, and window AC boxes hung under some windows.
	 */
	static void outside(long seed, Building b, L11.Sink sink) {
		Skin skin = skin(b);
		if (b.shell() || (skin != Skin.BRICK && skin != Skin.PUNCHED) || b.arch() == Arch.HOUSE || b.arch() == Arch.CHURCH_OLD) return;
		int w = b.w(), d = b.d();
		for (int face : new int[] {L11.NORTH, L11.EAST, L11.SOUTH, L11.WEST}) {
			boolean ns = face == L11.NORTH || face == L11.SOUTH;
			int span = ns ? w : d;
			if (span < 9) continue;
			boolean escape = face == b.front() && b.floors() >= 5;
			int e0 = span / 4 - 1, e1 = e0 + 3;
			for (int along = 1; along < span - 1; along++) {
				int x = ns ? b.x0() + along : face == L11.WEST ? b.x0() - 1 : b.x1() + 1;
				int z = ns ? (face == L11.NORTH ? b.z0() - 1 : b.z1() + 1) : b.z0() + along;
				boolean win = along % 3 != 0;
				for (int floor = 1; floor < b.floors(); floor++) {
					int y = b.floorY(floor);
					if (escape && along >= e0 && along <= e1) {
						// a landing of grating with a rail round it at each floor, a ladder down at one end
						sink.set(x, y, z, of(Mat.METAL_PANEL));
						sink.set(x, y + 1, z, along == e0 ? of(Mat.LADDER, face) : of(Mat.RAILING, face));
						if (along == e0) for (int l = 2; l <= 3; l++) sink.set(x, y + l, z, of(Mat.LADDER, face));
						continue;
					}
					if (win && unit(seed, (int) b.id() + along * 31, floor * 17 + face, 431) < 0.07) sink.set(x, y + 1, z, of(Mat.AC_UNIT, face));
				}
			}
		}
	}

	/**
	 * The top of a tall tower above its roof storey (drawn straight into the world, like {@link #outside}): stepped
	 * stone tiers and a mast on Art Deco, a glass taper on spires, one set-back storey on hotels. Kept under the sky limit.
	 */
	static void crown(Building b, L11.Sink sink) {
		if (b.shell() || !b.arch().tower || b.floors() < 12) return;
		int base = b.roofY() + 5, room = Level11Layout.MAX_Y - base;
		int first = b.arch() == Arch.SPIRE ? 2 : 3;
		// the crown in the building's own stone (a glass hotel gets beige)
		Mat stone = skin(b) == Skin.CURTAIN ? Mat.STONE_BEIGE : wallMat(b, skin(b));
		if (b.arch() == Arch.DECO || b.arch() == Arch.SPIRE || b.arch() == Arch.HOTEL) {
			// a drum from the roof deck up to the crown, round the stair house, with a doorway on the north side
			int x0 = b.x0() + first, x1 = b.x1() - first, z0 = b.z0() + first, z1 = b.z1() - first, mid = (x0 + x1) / 2;
			if (x1 - x0 < 4 || z1 - z0 < 4) return;
			Mat wall = b.arch() == Arch.SPIRE ? Mat.CURTAIN_GREY : stone;
			for (int z = z0; z <= z1; z++) {
				for (int x = x0; x <= x1; x++) {
					if (x != x0 && x != x1 && z != z0 && z != z1) continue;
					for (int y = b.roofY() + 1; y < base; y++) {
						if (z == z0 && Math.abs(x - mid) <= 1 && y <= b.roofY() + 2) continue;
						sink.set(x, y, z, of(wall));
					}
				}
			}
		}
		switch (b.arch()) {
			case DECO -> {
				int y = base;
				for (int tier = 1; tier <= 2 && room - (y - base) >= 6; tier++) {
					int in = tier * 3;
					if (b.w() - 2 * in < 5 || b.d() - 2 * in < 5) break;
					y = block(b, sink, in, y, 4, stone, Mat.WINDOW);
				}
				int mx = (b.x0() + b.x1()) / 2, mz = (b.z0() + b.z1()) / 2;
				for (int k = 0; k < 10 && y + k <= Level11Layout.MAX_Y; k++) sink.set(mx, y + k, mz, of(Mat.COLUMN));
			}
			case SPIRE -> {
				int y = base;
				for (int in = 2; b.w() - 2 * in >= 3 && b.d() - 2 * in >= 3 && y + 2 <= Level11Layout.MAX_Y; in += 2) {
					y = block(b, sink, in, y, 2, Mat.CURTAIN_BLUE, Mat.CURTAIN_GREY);
				}
			}
			case HOTEL -> {
				if (room >= 6 && b.w() > 10 && b.d() > 10) block(b, sink, 3, base, 4, stone, Mat.WINDOW);
			}
			case RESI_SLIM -> {
				// the estate tower's crown: an open cream frame round the roof, two rings, a capped box on top
				int y0 = b.roofY() + 1, y1 = b.roofY() + 8;
				if (y1 + 4 > Level11Layout.MAX_Y) return;
				int x0 = b.x0() + 1, x1 = b.x1() - 1, z0 = b.z0() + 1, z1 = b.z1() - 1;
				for (int z = z0; z <= z1; z++) {
					for (int x = x0; x <= x1; x++) {
						if (x != x0 && x != x1 && z != z0 && z != z1) continue;
						boolean pier = (x == x0 || x == x1) && (z == z0 || z == z1) || Math.floorMod(x - x0, 4) == 0 && (z == z0 || z == z1)
								|| Math.floorMod(z - z0, 4) == 0 && (x == x0 || x == x1);
						for (int y = y0; y <= y1; y++) {
							if (pier || y == y1 || y == y0 + 3) sink.set(x, y, z, of(Mat.STONE_BEIGE));
						}
					}
				}
				if (b.w() > 12 && b.d() > 12) block(b, sink, 5, y1 + 1, 3, Mat.STONE_BEIGE, Mat.STONE_BEIGE);
			}
			default -> {
			}
		}
	}

	/** One storey-like box inset {@code in} from the walls, {@code h} high, its sides wall with a row of {@code band}, roofed. */
	private static int block(Building b, L11.Sink sink, int in, int y, int h, Mat wall, Mat band) {
		int x0 = b.x0() + in, x1 = b.x1() - in, z0 = b.z0() + in, z1 = b.z1() - in;
		for (int z = z0; z <= z1; z++) {
			for (int x = x0; x <= x1; x++) {
				boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
				for (int dy = 0; dy < h; dy++) {
					if (edge) sink.set(x, y + dy, z, of(dy == h / 2 && (x + z) % 3 != 0 ? band : wall));
				}
				sink.set(x, y + h, z, of(edge ? Mat.CORNICE : Mat.ROOF_TAR));
			}
		}
		return y + h + 1;
	}

	// --- the core ------------------------------------------------------------------------------------------------

	/**
	 * Stairwell: 4×6 inside the core's wall (u 0..3 west-east, v 0..5 north-south). Each storey climbs four: landing at
	 * v0..1 on the slab; flight A up on u0..1 (v2 at +1, v3 at +2) to the landing at v4..5 (+2); flight B back on u2..3
	 * (v3 at +3, v2 at +4, which is the next slab). Headroom: no slab over u0..1 v3..5 and u2..3 v3..5.
	 */
	static void core(long seed, Building b, int floor, Plan p, int[] c) {
		int x0 = c[0], z0 = c[1], x1 = c[2], z1 = c[3];
		int wall = of(Mat.CORE_WALL);
		for (int z = z0; z <= z1; z++) {
			for (int x = x0; x <= x1; x++) {
				p.put(0, x, z, of(Mat.SLAB_CONCRETE));
				for (int l = 1; l <= 3; l++) p.put(l, x, z, wall);
			}
		}
		stairwell(p, x0 + 1, z0 + 1, floor, b.floors(), floor == b.floors());
		// the stair door, in the north wall over u1
		int dx = x0 + 2, dz = z0;
		p.put(1, dx, dz, of(Mat.DOOR_FIRE, L11.NORTH));
		p.put(2, dx, dz, L11.top(of(Mat.DOOR_FIRE, L11.NORTH)));
		if (b.arch().tower) {
			// two lifts facing north: doors in the wall at u5..6 and u7..8, a call panel between
			for (int k = 0; k < 2; k++) {
				int ex = x0 + 6 + k * 2;
				for (int u = 0; u < 2; u++) {
					p.put(1, ex + u, dz, of(Mat.ELEVATOR_DOOR, L11.NORTH));
					p.put(2, ex + u, dz, L11.top(of(Mat.ELEVATOR_DOOR, L11.NORTH)));
				}
			}
			p.put(2, x0 + 10, dz, of(Mat.ELEVATOR_PANEL, L11.NORTH));
		}
	}

	/** One storey of the stairwell whose free inside starts at (sx, sz). */
	static void stairwell(Plan p, int sx, int sz, int floor, int floors, boolean roof) {
		int fill = of(Mat.CORE_WALL), slab = of(Mat.STAIR_LANDING);
		for (int v = 0; v < 6; v++) {
			for (int u = 0; u < 4; u++) {
				int x = sx + u, z = sz + v;
				boolean flightA = u < 2;
				// the slab: landing, the foot of flight A, the top step of the flight from below, holes elsewhere
				int s;
				if (v <= 1) s = slab;
				else if (v == 2) s = flightA ? slab : floor == 0 ? slab : L11.of(Mat.STAIRS_CONCRETE, L11.NORTH);
				else s = floor == 0 ? slab : L11.AIR;
				p.put(0, x, z, s);
				int a = L11.AIR, b2 = L11.AIR, c3 = L11.AIR;
				if (!roof) {
					if (flightA) {
						if (v == 2) a = L11.of(Mat.STAIRS_CONCRETE, L11.SOUTH);
						if (v == 3) {
							a = fill;
							b2 = L11.of(Mat.STAIRS_CONCRETE, L11.SOUTH);
						}
						if (v >= 4) {
							a = fill;
							b2 = slab;
						}
					} else {
						if (v == 2) c3 = fill;
						if (v == 3) {
							b2 = fill;
							c3 = L11.of(Mat.STAIRS_CONCRETE, L11.NORTH);
						}
						if (v >= 4) {
							a = fill;
							b2 = slab;
						}
					}
				}
				p.put(1, x, z, a);
				p.put(2, x, z, b2);
				p.put(3, x, z, c3);
			}
		}
	}

	// --- rooms ---------------------------------------------------------------------------------------------------

	static void rooms(long seed, Building b, int floor, Plan p, int[] core, Use use, Template t, int s) {
		int w = p.w(), d = p.d();
		Kind main = switch (use) {
			case LOBBY -> Kind.LOBBY;
			case OFFICE -> t == Template.OPEN ? Kind.OPEN_OFFICE : Kind.OFFICE;
			case HOME -> Kind.APARTMENT;
			case HOTEL -> Kind.HOTEL_ROOM;
			case WARD -> Kind.WARD;
			case SHOP -> Kind.SHOP;
			case CLASS -> Kind.CLASSROOM;
			case MECH -> Kind.MECH;
			case VACANT -> Kind.VACANT;
			default -> Kind.HALL;
		};
		int tint = below(seed, s, 9, 410, 16);
		// the corridor zone: the core plus two around it, inside the facade
		int kx0 = 1, kz0 = 1, kx1 = w - 2, kz1 = d - 2;
		if (core != null) {
			kx0 = Math.max(1, core[0] - 2);
			kz0 = Math.max(1, core[1] - 2);
			kx1 = Math.min(w - 2, core[2] + 2);
			kz1 = Math.min(d - 2, core[3] + 2);
		}
		if (t == Template.OPEN || core == null) {
			p.rooms().add(new Room(1, 1, w - 2, d - 2, main, -1, -1, tint));
			return;
		}
		int wallCode = use == Use.OFFICE && unit(seed, s, 10, 411) < 0.4 ? of(Mat.PARTITION_GLASS)
				: use == Use.HOME || use == Use.HOTEL ? tinted(Mat.WALLPAPER, tint) : tinted(Mat.DRYWALL, tint);
		int doorMat = use == Use.HOME ? Mat.DOOR_APARTMENT.ordinal() : Mat.DOOR_OFFICE.ordinal();
		int lo = t == Template.HALLS ? 10 : use == Use.HOTEL ? 5 : use == Use.HOME ? 7 : 5;
		int hi = t == Template.HALLS ? 16 : use == Use.HOTEL ? 6 : use == Use.HOME ? 10 : 9;
		// north and south bands span the width; west and east bands fill between them
		band(seed, s, p, true, 1, w - 2, 1, kz0 - 1, kx0, kx1, L11.SOUTH, lo, hi, wallCode, doorMat, main, tint, 0);
		band(seed, s, p, true, 1, w - 2, kz1 + 1, d - 2, kx0, kx1, L11.NORTH, lo, hi, wallCode, doorMat, main, tint, 1);
		band(seed, s, p, false, kz0, kz1, 1, kx0 - 1, kz0, kz1, L11.EAST, lo, hi, wallCode, doorMat, main, tint, 2);
		band(seed, s, p, false, kz0, kz1, kx1 + 1, w - 2, kz0, kz1, L11.WEST, lo, hi, wallCode, doorMat, main, tint, 3);
		p.rooms().add(new Room(kx0, kz0, kx1, kz1, Kind.CORRIDOR, -1, -1, tint));
	}

	/**
	 * A band of rooms. {@code alongX}: the band runs along x over {@code [a0,a1]}, across z over {@code [c0,c1]}
	 * (else swapped). {@code toward}: the side the corridor is on; its wall row is the band's last row on that side.
	 * {@code [k0,k1]}: where along the band the corridor is (rooms must reach it to get a door).
	 */
	static void band(long seed, int s, Plan p, boolean alongX, int a0, int a1, int c0, int c1, int k0, int k1, int toward, int lo,
			int hi, int wallCode, int doorMat, Kind main, int tint, int band) {
		int thick = c1 - c0 + 1;
		if (thick < 4 || a1 - a0 < 3) {
			if (thick > 0 && a1 >= a0) p.rooms().add(alongX ? new Room(a0, c0, a1, c1, Kind.CORRIDOR, -1, -1, tint)
					: new Room(c0, a0, c1, a1, Kind.CORRIDOR, -1, -1, tint));
			return;
		}
		boolean wallHigh = toward == L11.SOUTH || toward == L11.EAST;
		int wallRow = wallHigh ? c1 : c0;
		int r0 = wallHigh ? c0 : c0 + 1, r1 = wallHigh ? c1 - 1 : c1;
		// split along: the first room reaches past k0, the last starts before k1
		List<int[]> segs = new ArrayList<>();
		int at = a0, k = 0;
		while (at <= a1) {
			int len = lo + below(seed, s, band * 64 + k, 412, hi - lo + 1);
			int end = at + len - 1;
			if (k == 0) end = Math.max(end, k0 + 1);
			if (a1 - end < lo + 1) end = a1;
			end = Math.min(end, a1);
			segs.add(new int[] {at, end});
			at = end + 2;
			k++;
		}
		// every room must reach the corridor for its door: merge the ones that do not into their neighbour toward it
		for (int i = 0; i < segs.size() && segs.size() > 1;) {
			int[] g = segs.get(i);
			if (Math.max(g[0] + 1, k0) <= Math.min(g[1] - 1, k1)) {
				i++;
				continue;
			}
			if (g[1] - 1 < k0 && i + 1 < segs.size()) {
				segs.get(i + 1)[0] = g[0];
				segs.remove(i);
			} else if (i > 0) {
				segs.get(i - 1)[1] = g[1];
				segs.remove(i);
				i--;
			} else i++;
		}
		int doorFace = toward;
		for (int i = 0; i < segs.size(); i++) {
			int[] g = segs.get(i);
			// walls: the row toward the corridor, and the divider after each room
			for (int a = g[0]; a <= g[1]; a++) wall(p, alongX, a, wallRow, wallCode);
			if (g[1] + 1 <= a1) for (int c = c0; c <= c1; c++) wall(p, alongX, g[1] + 1, c, wallCode);
			int lo2 = Math.max(g[0] + 1, k0), hi2 = Math.min(g[1] - 1, k1);
			int da = lo2 <= hi2 ? lo2 + below(seed, s, band * 64 + i, 413, hi2 - lo2 + 1) : -1;
			Kind kind = kindFor(seed, s, band * 64 + i, main, g[1] - g[0] + 1, r1 - r0 + 1);
			if (da >= 0) {
				int dx = alongX ? da : wallRow, dz = alongX ? wallRow : da;
				int door = (kind == Kind.MEETING && wallCode == of(Mat.PARTITION_GLASS)) ? Mat.DOOR_GLASS.ordinal() : doorMat;
				p.put(1, dx, dz, door | doorFace << 10);
				p.put(2, dx, dz, L11.top(door | doorFace << 10));
				p.rooms().add(alongX ? new Room(g[0], r0, g[1], r1, kind, dx, dz, tint) : new Room(r0, g[0], r1, g[1], kind, dx, dz, tint));
			} else {
				p.rooms().add(alongX ? new Room(g[0], r0, g[1], r1, kind, -1, -1, tint) : new Room(r0, g[0], r1, g[1], kind, -1, -1, tint));
			}
		}
	}

	static Kind kindFor(long seed, int s, int k, Kind main, int len, int depth) {
		double r = unit(seed, s, k, 414);
		if (len * depth <= 12) return main == Kind.APARTMENT || main == Kind.HOTEL_ROOM ? main : r < 0.5 ? Kind.STORAGE : Kind.RESTROOM;
		return switch (main) {
			case OFFICE -> r < 0.15 ? Kind.MEETING : r < 0.25 ? Kind.BREAK : r < 0.3 ? Kind.STORAGE : Kind.OFFICE;
			case WARD -> r < 0.12 ? Kind.STORAGE : Kind.WARD;
			case CLASSROOM -> r < 0.15 ? Kind.STORAGE : Kind.CLASSROOM;
			default -> main;
		};
	}

	private static void wall(Plan p, boolean alongX, int a, int c, int code) {
		int x = alongX ? a : c, z = alongX ? c : a;
		if (x <= 0 || z <= 0 || x >= p.w() - 1 || z >= p.d() - 1) return;
		for (int l = 1; l <= 3; l++) p.put(l, x, z, code);
	}

	// --- lights --------------------------------------------------------------------------------------------------

	static void lights(long seed, Building b, int floor, Plan p, boolean lit, int[] core) {
		int on = of(Mat.LIGHT_PANEL), glow = of(Mat.LIGHT_PANEL_GLOW), off = of(Mat.LIGHT_TUBE_DARK);
		for (Room r : p.rooms()) {
			int step = r.kind() == Kind.CORRIDOR ? 4 : r.kind() == Kind.HALL || r.kind() == Kind.LOBBY ? 5 : 3;
			for (int z = r.z0() + 1; z <= r.z1(); z += step) {
				for (int x = r.x0() + 1; x <= r.x1(); x += step) {
					if (p.at(3, x, z) != L11.AIR) continue;
					if (core != null && x >= core[0] && x <= core[2] && z >= core[1] && z <= core[3]) continue;
					boolean bad = !lit || unit(seed, x + floor * 61, z + (int) b.id(), 415) < 0.06;
					// one panel in four casts light (a checkerboard every other row); the rest only glow
					boolean real = Math.floorMod((x - r.x0()) / step, 2) == 0 && Math.floorMod((z - r.z0()) / step, 2) == 0;
					p.put(3, x, z, bad ? off : real ? on : glow);
				}
			}
		}
	}

	// --- bare and solid floors ----------------------------------------------------------------------------------

	static void raw(long seed, Building b, Plan p, int[] core) {
		for (int z = 1; z < p.d() - 1; z++) {
			for (int x = 1; x < p.w() - 1; x++) {
				if (core != null && x >= core[0] && x <= core[2] && z >= core[1] && z <= core[3]) continue;
				if (x % 6 == 0 && z % 6 == 0) for (int l = 1; l <= 3; l++) p.put(l, x, z, of(Mat.COLUMN));
				else if (unit(seed, x, z + (int) b.id(), 416) < 0.015) p.put(1, x, z, of(Mat.GRAVEL));
			}
		}
		p.rooms().add(new Room(1, 1, p.w() - 2, p.d() - 2, Kind.RAW, -1, -1, 0));
	}

	/**
	 * Fandom dead-city interior twists (主檔第四節 8): stairs that suddenly snap off, and doors opening straight into
	 * solid raw concrete walls, without removing the room's main corridor doorway.
	 */
	static void deadCityTwist(long seed, Building b, int floor, Plan p, int[] core, int s) {
		if (core != null && unit(seed, s, 91, 491) < 0.15) {
			// Cut off the upper flight of the stairwell and leave rubble on the landing
			int sx = core[0] + 1, sz = core[1] + 1;
			p.put(3, sx + 2, sz + 3, L11.AIR);
			p.put(3, sx + 3, sz + 3, L11.AIR);
			p.put(2, sx + 2, sz + 4, L11.AIR);
			p.put(2, sx + 3, sz + 4, L11.AIR);
			p.put(1, sx, sz, Level11Props.get("rubble_pile").code(L11.NORTH));
		}
		if (unit(seed, s, 92, 492) < 0.25) {
			for (Room r : p.rooms()) {
				if (r.kind() == Kind.CORRIDOR || r.w() < 4 || r.d() < 4) continue;
				int fx = r.x0() + 1, fz = r.z0();
				if (fx == r.doorX() && fz == r.doorZ()) continue;
				// A fake interior door backed immediately by raw concrete
				p.put(1, fx, fz, L11.of(Mat.DOOR_OFFICE, L11.SOUTH));
				p.put(2, fx, fz, L11.top(L11.of(Mat.DOOR_OFFICE, L11.SOUTH)));
				p.put(1, fx, fz + 1, of(Mat.CONCRETE_RAW));
				p.put(2, fx, fz + 1, of(Mat.CONCRETE_RAW));
				p.put(3, fx, fz + 1, of(Mat.CONCRETE_RAW));
				break;
			}
		}
	}

	/** Wikidot's concrete cliff: a building with no way in, solid behind its windows. */
	static void shell(long seed, Building b, int floor, Plan p) {
		int fill = of(Mat.CLIFF);
		if (floor >= b.floors()) {
			for (int i = 0; i < p.slab.length; i++) p.slab[i] = of(Mat.ROOF_TAR);
			return;
		}
		for (int i = 0; i < p.slab.length; i++) {
			p.slab[i] = fill;
			p.l1[i] = fill;
			p.l2[i] = fill;
			p.l3[i] = fill;
		}
		for (int z = 0; z < p.d(); z++) {
			for (int x = 0; x < p.w(); x++) {
				int face = faceOf(b, x, z);
				if (face < 0) continue;
				int along = face == L11.NORTH || face == L11.SOUTH ? x : z;
				boolean corner = (x == 0 || x == p.w() - 1) && (z == 0 || z == p.d() - 1);
				if (!corner && along % 3 != 0) {
					p.put(2, x, z, of(Mat.WINDOW_OLD));
					p.put(3, x, z, of(Mat.WINDOW_OLD));
				}
			}
		}
	}

	// --- the roof ------------------------------------------------------------------------------------------------

	static boolean inCore(int[] core, int x, int z, int margin) {
		return core != null && x >= core[0] - margin && x <= core[2] + margin && z >= core[1] - margin && z <= core[3] + margin;
	}

	static void roof(long seed, Building b, Plan p, int[] core) {
		int w = p.w(), d = p.d();
		int s = salt(b, b.floors());
		for (int z = 0; z < d; z++) {
			for (int x = 0; x < w; x++) {
				if (faceOf(b, x, z) >= 0) {
					p.put(0, x, z, of(Mat.CORNICE));
					p.put(1, x, z, of(Mat.PARAPET));
					// a glass tower's skin carries on up past the roof as a screen round the plant
					if (skin(b) == Skin.CURTAIN && b.arch().tower) {
						int along = x == 0 || x == w - 1 ? z : x;
						for (int l = 1; l <= 3; l++) p.put(l, x, z, of(along % 3 == 0 ? Mat.MULLION : glass(b)));
					}
				}
			}
		}
		if (core != null) {
			// the stair house: the last flight comes up through the roof into it
			int x0 = core[0], z0 = core[1];
			for (int z = z0; z < z0 + CORE_D; z++) {
				for (int x = x0; x < x0 + STAIR_CORE_W; x++) {
					p.put(0, x, z, of(Mat.SLAB_CONCRETE));
					for (int l = 1; l <= 3; l++) p.put(l, x, z, of(Mat.CORE_WALL));
				}
			}
			stairwell(p, x0 + 1, z0 + 1, b.floors(), b.floors(), true);
			p.put(1, x0 + 2, z0, of(Mat.DOOR_FIRE, L11.NORTH));
			p.put(2, x0 + 2, z0, L11.top(of(Mat.DOOR_FIRE, L11.NORTH)));
			if (b.arch().tower) {
				// the lift machine room
				for (int z = z0; z < z0 + CORE_D; z++) {
					for (int x = x0 + STAIR_CORE_W; x <= core[2]; x++) {
						for (int l = 1; l <= 3; l++) p.put(l, x, z, of(Mat.METAL_PANEL));
					}
				}
			}
		}
		// rooftop gear: AC units, vents, a water tank on homes
		int units = 2 + below(seed, s, 1, 417, 5), placed = 0;
		for (int k = 0; k < units * 4 && placed < units; k++) {
			int x = 2 + below(seed, s, 10 + k, 418, Math.max(1, w - 4)), z = 2 + below(seed, s, 20 + k, 419, Math.max(1, d - 4));
			if (p.at(1, x, z) != L11.AIR || faceOf(b, x, z) >= 0 || inCore(core, x, z, 1)) continue;
			// the first is always a vent and the second an AC unit, so every roof has both
			p.put(1, x, z, placed == 0 || placed % 3 == 2 ? of(Mat.VENT) : of(Mat.AC_UNIT, below(seed, s, 30 + k, 420, 4)));
			placed++;
		}
		// a small roof the dice missed: the first free gravel for a vent, the next for an AC unit
		for (int z = 1; z < d - 1 && placed < 2; z++) {
			for (int x = 1; x < w - 1 && placed < 2; x++) {
				if (p.at(1, x, z) != L11.AIR || faceOf(b, x, z) >= 0 || inCore(core, x, z, 0)) continue;
				p.put(1, x, z, placed == 0 ? of(Mat.VENT) : of(Mat.AC_UNIT, L11.SOUTH));
				placed++;
			}
		}
		if ((b.arch() == Arch.RESI_WEST || b.arch() == Arch.APARTMENT || b.arch() == Arch.RESI_EAST) && w > 8 && d > 8) {
			int tx = 2, tz = 2;
			boolean ok = true;
			for (int z = tz; z < tz + 2; z++) for (int x = tx; x < tx + 2; x++) ok &= p.at(1, x, z) == L11.AIR;
			if (ok) {
				for (int z = tz; z < tz + 2; z++) {
					for (int x = tx; x < tx + 2; x++) {
						p.put(1, x, z, of(Mat.SCAFFOLD));
						p.put(2, x, z, of(Mat.WATER_TANK));
						p.put(3, x, z, of(Mat.WATER_TANK));
					}
				}
			}
		}
		p.rooms().add(new Room(1, 1, w - 2, d - 2, Kind.ROOFTOP, -1, -1, 0));
	}
}
