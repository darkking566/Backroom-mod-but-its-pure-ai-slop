package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.level11.L11.Mat;
import dev.noclip.backrooms.level11.Level11Layout.Arch;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Cell;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

import static dev.noclip.backrooms.level11.L11.of;
import static dev.noclip.backrooms.level11.Level11Layout.FLOOR_H;
import static dev.noclip.backrooms.level11.Level11Layout.GROUND;

/**
 * The first four bases (主檔第四節 6, B14–B17), each a whole cell, plus the Amber Camp school beside Beta base: a
 * boundary with a gate, a building at the back (furnished like any other, by its kind), and in the yard the three zones
 * every base must have (主檔第三節 5): trading stalls, a sleeping shelter, a work area. The organizations' bases also get
 * a hut with their headquarters door. Who stands where is a {@link Spot} list; Level11Camp brings them in. Pure.
 *
 * <p>The yard is laid out in the base's own frame: {@code v} goes in from the gate's side, {@code u} along it.
 */
public final class Level11Bases {
	/** The organizations whose door a {@link Mat#OUTPOST_DOOR} code carries, by its tint. */
	public static final List<String> DOOR_ORGS = List.of("meg", "bntg", "uec");

	/** How a base looks and who works there. {@code gate}: the cell side the gate is on (L11 facing). */
	public enum Base {
		/** The capital's market square (B14), on the boulevard where newcomers arrive. */
		CAPITAL(0, 0, L11.WEST, null, Arch.APARTMENT, 6, Mat.BOLLARD),
		/** M.E.G. Beta base (B15): taken-over offices behind a fence; Level 3's Gamma door comes out in front of it. */
		BETA(Level11Places.BETA_I, Level11Places.BETA_J, L11.WEST, "meg", Arch.OFFICE_LOW, 5, Mat.FENCE_METAL),
		/** Amber Camp (B15): the school next to Beta base, its walkway across the street. */
		AMBER(Level11Places.BETA_I, Level11Places.BETA_J - 1, L11.WEST, null, Arch.SCHOOL, 3, Mat.FENCE_METAL),
		/** B.N.T.G.'s New Times Square (B16): neon all round, two guarded ways in. */
		BNTG(6, -3, L11.NORTH, "bntg", Arch.MIXED, 4, Mat.FENCE_METAL),
		/** U.E.C.'s Thebes (B17): a high wall, one gate, heavily guarded. */
		UEC(12, 9, L11.EAST, "uec", Arch.FACTORY, 2, Mat.CONCRETE_DARK);

		public final int i, j, gate, floors;
		public final @Nullable String org;
		public final Arch arch;
		public final Mat wall;

		Base(int i, int j, int gate, @Nullable String org, Arch arch, int floors, Mat wall) {
			this.i = i;
			this.j = j;
			this.gate = gate;
			this.org = org;
			this.arch = arch;
			this.floors = floors;
			this.wall = wall;
		}

		/** The wall's height above the ground. */
		public int wallHeight() {
			return this == UEC ? 5 : this == CAPITAL ? 1 : 2;
		}
	}

	/**
	 * Someone's place: {@code role} (also their name), {@code look} (core.people), where they stand (feet), facing.
	 * {@code kind}: "org" opens the organization's counter, "shop:&lt;role&gt;" a core.trade shop, "guard" keeps the gate,
	 * anything else just lives there.
	 */
	public record Spot(String role, String look, String kind, int x, int y, int z, int facing) {
	}

	private Level11Bases() {
	}

	public static @Nullable Base at(int i, int j) {
		for (Base b : Base.values()) if (b.i == i && b.j == j) return b;
		return null;
	}

	/** The base whose cell holds this point, or null. */
	public static @Nullable Base around(int x, int z) {
		return at(Level11Layout.cellOf(x), Level11Layout.cellOf(z));
	}

	/** U.E.C.'s guards keep out M.E.G.'s people and its friends (主檔第四節 6: they are enemies). */
	public static boolean uecLetsIn(boolean megMember, int megFavor) {
		return !megMember && megFavor < 20;
	}

	// --- the frame -------------------------------------------------------------------------------------------------

	/** A base's yard in its own frame: (u, v) to the world and its directions. */
	public record Frame(int x0, int z0, int x1, int z1, int gate) {
		/** Along the gate side. */
		public int w() {
			return gate == L11.WEST || gate == L11.EAST ? z1 - z0 + 1 : x1 - x0 + 1;
		}

		/** In from the gate side. */
		public int d() {
			return gate == L11.WEST || gate == L11.EAST ? x1 - x0 + 1 : z1 - z0 + 1;
		}

		public int x(int u, int v) {
			return switch (gate) {
				case L11.WEST -> x0 + v;
				case L11.EAST -> x1 - v;
				case L11.NORTH -> x1 - u;
				default -> x0 + u;
			};
		}

		public int z(int u, int v) {
			return switch (gate) {
				case L11.WEST -> z0 + u;
				case L11.EAST -> z1 - u;
				case L11.NORTH -> z0 + v;
				default -> z1 - v;
			};
		}

		/** Facing out through the gate. */
		public int out() {
			return gate;
		}

		/** Facing into the base. */
		public int in() {
			return L11.opposite(gate);
		}

		/** Facing along +u. */
		public int along() {
			return switch (gate) {
				case L11.WEST -> L11.SOUTH;
				case L11.EAST -> L11.NORTH;
				case L11.NORTH -> L11.WEST;
				default -> L11.EAST;
			};
		}

		/** The local (u, v) of a world point. */
		public int[] local(int x, int z) {
			return switch (gate) {
				case L11.WEST -> new int[] {z - z0, x - x0};
				case L11.EAST -> new int[] {z1 - z, x1 - x};
				case L11.NORTH -> new int[] {x1 - x, z - z0};
				default -> new int[] {x - x0, z1 - z};
			};
		}
	}

	public static Frame frame(Base b, int x0, int z0, int x1, int z1) {
		return new Frame(x0, z0, x1, z1, b.gate);
	}

	public static Frame frame(long seed, Base b) {
		Cell c = Level11Layout.cell(seed, b.i, b.j);
		return frame(b, c.x0(), c.z0(), c.x1(), c.z1());
	}

	/** The gate's middle u, and its half width (B.N.T.G. has a second gate at the back). */
	static int gateU(Frame f) {
		return f.w() / 2;
	}

	static final int GATE_HALF = 2;
	/** How deep the building at the back is, and how far from the back edge. */
	static final int BUILDING_D = 14, BACK = 3;

	public static boolean inGate(Base b, Frame f, int u, int v) {
		boolean front = v == 0 && Math.abs(u - gateU(f)) <= GATE_HALF;
		boolean back = b == Base.BNTG && v == f.d() - 1 && Math.abs(u - gateU(f)) <= GATE_HALF;
		return front || back;
	}

	// --- the site ---------------------------------------------------------------------------------------------------

	/** The base's cell as a Level11Sites.Site. */
	static Level11Sites.Site site(Base base) {
		return new Level11Sites.Site() {
			@Override
			public String id() {
				return "base_" + base.name().toLowerCase(java.util.Locale.ROOT);
			}

			@Override
			public List<Building> buildings(long seed, int i, int j, int x0, int z0, int x1, int z1) {
				return List.of(building(seed, base, frame(base, x0, z0, x1, z1)));
			}

			@Override
			public void paint(long seed, Cell cell, L11.Sink sink) {
				Level11Bases.paint(seed, base, frame(base, cell.x0(), cell.z0(), cell.x1(), cell.z1()), sink);
			}
		};
	}

	static Building building(long seed, Base base, Frame f) {
		int u0 = 5, u1 = f.w() - 6, v1 = f.d() - 1 - BACK, v0 = v1 - BUILDING_D + 1;
		int ax = f.x(u0, v0), az = f.z(u0, v0), bx = f.x(u1, v1), bz = f.z(u1, v1);
		long id = Level11Layout.id(seed, base.i, base.j, 0);
		return new Building(id, base.arch, Level11Layout.Ring.HUB, Math.min(ax, bx), Math.min(az, bz), Math.max(ax, bx), Math.max(az, bz),
				base.floors, f.out(), false, base.ordinal() % 8, base.ordinal() * 3 % 16);
	}

	/** The yard's depth in front of the building. */
	static int yard(Frame f) {
		return f.d() - BACK - BUILDING_D;
	}

	static void paint(long seed, Base base, Frame f, L11.Sink sink) {
		Painter p = new Painter(f, sink);
		int w = f.w(), d = f.d(), y = GROUND + 1;
		// the ground (the street pass already laid pavers; not under the building, whose floor it is): a path to the door
		if (base == Base.UEC) for (int u = 0; u < w; u++) for (int v = 0; v < yard(f); v++) p.set(u, GROUND, v, of(Mat.CONCRETE));
		for (int v = 0; v < yard(f); v++) for (int u = gateU(f) - 1; u <= gateU(f) + 1; u++) p.set(u, GROUND, v, of(Mat.FLOOR_TERRAZZO));
		boundary(base, p);
		int yd = yard(f), mid = gateU(f);
		// trade: stalls on the left of the path, awnings over them
		List<Spot> spots = new ArrayList<>();
		trade(base, p, 3, mid - 4, 3, Math.min(10, yd - 4), spots);
		// sleep: a shelter on the right, cots in a row
		shelter(base, p, mid + 4, w - 4, 3, Math.min(10, yd - 4));
		// work: across the yard behind them
		work(base, p, 3, w - 4, Math.min(13, yd - 2), yd - 2);
		// lights
		for (int[] c : new int[][] {{2, 2}, {w - 3, 2}, {2, yd - 1}, {w - 3, yd - 1}}) lamp(p, c[0], c[1]);
		// the notice board by the gate, facing whoever comes in
		p.prop(mid - 3, y, 2, "notice_board", f.out());
		if (base.org != null) hut(base, p, w - 9, yd - 8);
		if (base == Base.BETA || base == Base.AMBER) walkway(seed, base, f, sink);
		if (base == Base.BNTG) {
			neon(p);
			billboards(building(seed, base, f), p);
		}
		// M.E.G.'s way to Level 115 (原文): its sign just inside the fence, by the gate
		if (base == Base.BETA) p.set(mid + GATE_HALF + 2, GROUND + 1, 1, of(Mat.EXIT_SIGN, f.out()));
		if (base == Base.UEC) {
			farm(p, 3, 12, yd - 9, yd - 3);
			barricade(seed, p, mid);
		}
	}

	/** Writes in the base's own frame. */
	record Painter(Frame f, L11.Sink sink) {
		void set(int u, int y, int v, int code) {
			sink.set(f.x(u, v), y, f.z(u, v), code);
		}

		void prop(int u, int y, int v, String name, int facing) {
			Level11Props.place(sink, f.x(u, v), y, f.z(u, v), name, facing);
		}

		boolean in(int u, int v) {
			return u >= 0 && v >= 0 && u < f.w() && v < f.d();
		}
	}

	static void boundary(Base base, Painter p) {
		Frame f = p.f();
		int w = f.w(), d = f.d(), h = base.wallHeight();
		for (int u = 0; u < w; u++) {
			for (int v = 0; v < d; v++) {
				boolean edge = u == 0 || v == 0 || u == w - 1 || v == d - 1;
				if (!edge || inGate(base, f, u, v)) continue;
				if (base == Base.CAPITAL) {
					// an open square: bollards, with planters at the corners and every eight
					if ((u + v) % 8 == 0) p.prop(u, GROUND + 1, v, "planter", f.out());
					else if ((u + v) % 2 == 0) p.set(u, GROUND + 1, v, of(Mat.BOLLARD, face(f, u, v)));
					continue;
				}
				// U.E.C.'s front right of the gate, behind the barricade (W15): a low wall with see-through bars to full height,
				// so the yard's trees and sheds show over the heap as in the photo, not a blank dark wall
				boolean barred = base == Base.UEC && v == 0 && u > gateU(f) + GATE_HALF + 1;
				for (int y = 1; y <= h; y++) {
					if (barred && y > 1) p.set(u, GROUND + y, v, of(Mat.RAILING, face(f, u, v)));
					else p.set(u, GROUND + y, v, base.wall.shape == L11.Shape.RAIL ? of(base.wall, face(f, u, v)) : of(base.wall));
				}
			}
		}
		// gate posts with lamps
		for (int s : new int[] {-1, 1}) {
			int u = gateU(f) + s * (GATE_HALF + 1);
			for (int y = 1; y <= h + 2; y++) p.set(u, GROUND + y, 0, of(Mat.CONCRETE_DARK));
			p.set(u, GROUND + h + 3, 0, of(Mat.STREET_LAMP_HEAD, f.out()));
		}
	}

	/** Which way a fence piece on the edge faces (its rail runs along the edge). */
	static int face(Frame f, int u, int v) {
		return u == 0 || u == f.w() - 1 ? f.along() : f.in();
	}

	static void lamp(Painter p, int u, int v) {
		for (int y = 1; y <= 4; y++) p.set(u, GROUND + y, v, of(Mat.STREET_LAMP_POLE));
		p.set(u, GROUND + 5, v, of(Mat.STREET_LAMP_HEAD, p.f().in()));
	}

	/** Stalls: a counter facing the path, wares on a shelf behind, an awning over both. */
	static void trade(Base base, Painter p, int u0, int u1, int v0, int v1, List<Spot> spots) {
		Frame f = p.f();
		String[] counters = {"checkout_counter", "bakery_case", "pharmacy_counter", "checkout_register"};
		String[] wares = {"store_shelf_stocked", "store_shelf_cans", "crate", "clothes_rack", "fridge_display"};
		int k = 0;
		for (int v = v0; v + 2 <= v1; v += 4) {
			for (int u = u0; u + 1 <= u1; u += 4) {
				p.prop(u, GROUND + 1, v, counters[k % counters.length], f.along());
				p.prop(u, GROUND + 1, v + 1, counters[(k + 1) % counters.length], f.along());
				p.prop(u - 1 >= 1 ? u - 1 : u, GROUND + 1, v + 2, wares[k % wares.length], f.in());
				for (int du = -1; du <= 1; du++) for (int dv = 0; dv <= 2; dv++) p.set(u + du, GROUND + 4, v + dv, L11.tinted(Mat.AWNING, (k * 5 + base.ordinal()) & 15));
				k++;
			}
		}
	}

	/** A roof on posts over a row of cots, heads to the back. */
	static void shelter(Base base, Painter p, int u0, int u1, int v0, int v1) {
		Frame f = p.f();
		for (int u = u0; u <= u1; u++) for (int v = v0; v <= v1; v++) p.set(u, GROUND + 4, v, of(Mat.METAL_PANEL));
		for (int[] c : new int[][] {{u0, v0}, {u1, v0}, {u0, v1}, {u1, v1}}) {
			for (int y = 1; y <= 3; y++) p.set(c[0], GROUND + y, c[1], of(Mat.SCAFFOLD, f.along()));
		}
		Mat bed = base == Base.CAPITAL ? Mat.BED_DOUBLE : Mat.BED_SINGLE;
		for (int u = u0 + 1; u <= u1 - 1; u += 2) {
			// head at the back row, foot toward the gate
			int code = of(bed, f.in());
			p.set(u, GROUND + 1, v1 - 1, code);
			p.set(u, GROUND + 1, v1 - 2, L11.top(code));
			if (v1 - 4 > v0) p.prop(u, GROUND + 1, v1 - 4, u % 4 == 1 ? "suitcase" : "crate_small", f.in());
		}
	}

	/** Benches, tools and the things being sorted. */
	static void work(Base base, Painter p, int u0, int u1, int v0, int v1) {
		Frame f = p.f();
		String[] kit = base == Base.UEC ? new String[] {"workbench", "tool_cabinet", "generator_mech", "workbench_paint", "cable_reel", "barrel"}
				: base == Base.CAPITAL ? new String[] {"plank_stack", "cement_bags", "paint_buckets", "wheelbarrow", "construction_barrier", "ladder_step"}
				: new String[] {"workbench", "pallet", "crate", "tool_cabinet", "crate_small", "barrel"};
		int k = 0;
		for (int u = u0; u <= u1; u += 3) {
			if (Math.abs(u - gateU(f)) <= 2) continue;
			p.prop(u, GROUND + 1, v0, kit[k % kit.length], f.out());
			if (v1 > v0 + 1) p.prop(u, GROUND + 1, v1, kit[(k + 3) % kit.length], f.in());
			k++;
		}
	}

	/** A small concrete hut, its headquarters door facing the gate. */
	static void hut(Base base, Painter p, int u0, int v0) {
		Frame f = p.f();
		int door = DOOR_ORGS.indexOf(base.org);
		for (int u = u0; u < u0 + 5; u++) {
			for (int v = v0; v < v0 + 5; v++) {
				boolean edge = u == u0 || v == v0 || u == u0 + 4 || v == v0 + 4;
				for (int y = 1; y <= 4; y++) if (edge) p.set(u, GROUND + y, v, of(y == 4 ? Mat.CONCRETE_DARK : Mat.CONCRETE));
				p.set(u, GROUND + 5, v, of(Mat.ROOF_TAR));
			}
		}
		int code = L11.of(Mat.OUTPOST_DOOR, f.out(), door);
		p.set(u0 + 2, GROUND + 1, v0, code);
		p.set(u0 + 2, GROUND + 2, v0, L11.top(code));
		p.set(u0 + 2, GROUND + 3, v0, of(Mat.BILLBOARD, f.out()));
	}

	/** Neon signs on the fence (B.N.T.G.: a square ringed by neon, W14). */
	static void neon(Painter p) {
		Frame f = p.f();
		for (int u = 4; u < f.w() - 4; u += 5) {
			if (Math.abs(u - gateU(f)) <= GATE_HALF + 1) continue;
			p.set(u, GROUND + 3, 0, of(Mat.NEON, f.out()));
			p.set(u, GROUND + 4, 0, of(u % 2 == 0 ? Mat.BILLBOARD : Mat.BILLBOARD_ALT, f.out()));
			p.set(u, GROUND + 5, 0, of(Mat.NEON, f.out()));
			p.set(u, GROUND + 3, f.d() - 1, of(Mat.NEON, f.in()));
			p.set(u, GROUND + 4, f.d() - 1, of(u % 2 == 0 ? Mat.BILLBOARD_ALT : Mat.BILLBOARD, f.in()));
		}
	}

	/** W14: the building's face above the doors is one wall of giant signs, each a 5x3 panel in a neon frame. */
	static void billboards(Building b, Painter p) {
		Frame f = p.f();
		Mat[] ads = {Mat.BILLBOARD, Mat.BILLBOARD_ALT, Mat.BILLBOARD_GLITCH, Mat.BILLBOARD_ALT};
		int[] a = f.local(b.x0(), b.z0()), c = f.local(b.x1(), b.z1());
		int u0 = Math.min(a[0], c[0]) + 1, u1 = Math.max(a[0], c[0]) - 1, v = Math.min(a[1], c[1]) - 1;
		int k = 0;
		for (int u = u0; u + 4 <= u1; u += 6) {
			for (int y = GROUND + FLOOR_H + 1, row = 0; y + 3 <= b.roofY(); y += 4, row++, k++) {
				Mat ad = ads[(k + row) % ads.length];
				for (int du = -1; du <= 5; du++) {
					for (int dy = 0; dy <= 3; dy++) {
						boolean frame = du == -1 || du == 5 || dy == 3;
						if (u + du > u1 + 1) continue;
						p.set(u + du, y + dy, v, frame ? of(Mat.NEON, f.out()) : of(ad, f.out()));
					}
				}
			}
		}
	}

	/** W15: the sidewalk outside Thebes's gate heaped into a barricade of broken concrete and junk (off the gateway), trees in it. */
	static void barricade(long seed, Painter p, int mid) {
		Frame f = p.f();
		Mat[] heap = {Mat.CONCRETE_RAW, Mat.BRICK_RAW, Mat.GRAVEL, Mat.CONCRETE_DARK, Mat.METAL_PANEL};
		String[] junk = {"rubble_pile", "construction_barrier", "broken_chair", "pallet", "plank_stack", "crate", "debris_glass",
				"rebar_bundle", "wheelbarrow", "traffic_cone"};
		for (int u = mid + GATE_HALF + 3, k = 0; u < f.w() - 2; u++, k++) {
			if (k % 7 == 3) {
				Level11Streets.tree(seed, f.x(u, -2), f.z(u, -2), Level11Layout.Ring.HUB, p.sink());
				continue;
			}
			// the photo's heap is low: see-through crowd fences tipped every which way, some rubble under them
			int h = 1 + Math.floorMod(u * 7 + k, 2);
			for (int v = -1; v >= -3; v--) {
				int top = Math.max(1, h + v + 2);
				for (int y = 1; y <= top; y++) {
					int r = Math.floorMod(u * 5 + y * 3 + v * 7, 6);
					if (y == 1 && r == 0) p.set(u, GROUND + y, v, of(heap[Math.floorMod(u * 3 + v, heap.length)]));
					else p.set(u, GROUND + y, v, of(Mat.RAILING, r % 2 == 0 ? f.along() : f.out()));
				}
				if (k % 2 == 0 || v == -3) p.prop(u, GROUND + 1 + top, v, junk[Math.floorMod(k * 3 + v, junk.length)], f.out());
			}
		}
	}

	/** U.E.C.'s field: rows of soil and green. */
	static void farm(Painter p, int u0, int u1, int v0, int v1) {
		for (int u = u0; u <= u1; u++) {
			for (int v = v0; v <= v1; v++) {
				p.set(u, GROUND, v, of(Mat.SOIL));
				if (v % 2 == 0) p.set(u, GROUND + 1, v, of(Mat.TALL_GRASS));
			}
		}
	}

	/**
	 * The walkway over the street from Beta base to Amber Camp: a deck on posts at the height of a second floor, stairs
	 * down at both ends. Each cell writes only its own half (a chunk is filled from the cells it lies in).
	 */
	static void walkway(long seed, Base base, Frame f, L11.Sink sink) {
		// both have the gate on the west: u runs south. Amber is north of Beta; the deck runs north-south at v = 8
		int[] wk = walkway(seed);
		int x = wk[0], za = wk[1], zb = wk[2], deck = wk[3];
		int cj = base.j;
		L11.Sink own = new L11.Sink() {
			@Override
			public void set(int px, int py, int pz, int code) {
				if (Level11Layout.cellOf(pz) == cj) sink.set(px, py, pz, code);
			}

			@Override
			public void clear(int px, int py, int pz) {
				if (Level11Layout.cellOf(pz) == cj) sink.clear(px, py, pz);
			}

			@Override
			public int minX() {
				return sink.minX();
			}

			@Override
			public int minZ() {
				return sink.minZ();
			}

			@Override
			public int maxX() {
				return sink.maxX();
			}

			@Override
			public int maxZ() {
				return sink.maxZ();
			}
		};
		for (int z = za; z <= zb; z++) {
			for (int dx = -1; dx <= 1; dx++) own.set(x + dx, deck, z, of(Mat.SLAB_CONCRETE));
			own.set(x - 2, deck + 1, z, of(Mat.RAILING, L11.EAST));
			// not over the top step at either end (the stairs leave the deck eastward there)
			if (z != za && z != zb) own.set(x + 2, deck + 1, z, of(Mat.RAILING, L11.WEST));
			if (Math.floorMod(z - za, 6) == 3 && z > za + 1 && z < zb - 1) {
				Level11Props.place(own, x - 1, deck + 1, z, "planter", L11.EAST);
			}
			if ((z - za) % 8 == 0) for (int y = GROUND + 1; y < deck; y++) own.set(x, y, z, of(Mat.COLUMN));
			// a planted bed outside the west rail: grass and plants on a ledge of the deck, a metal fence on its edge
			if (z > za + 2 && z < zb - 2) {
				for (int dx = -4; dx <= -3; dx++) {
					own.set(x + dx, deck, z, of(Mat.SLAB_CONCRETE));
					own.set(x + dx, deck + 1, z, of(Math.floorMod(z * 7 + dx, 5) == 0 ? Mat.DEAD_GRASS : Mat.GRASS));
				}
				own.set(x - 5, deck + 1, z, of(Mat.FENCE_METAL, L11.EAST));
				own.set(x - 5, deck + 2, z, of(Mat.FENCE_METAL, L11.EAST));
				String plant = Math.floorMod(z * 5, 7) < 3 ? "plant_tall" : Math.floorMod(z, 3) == 0 ? "plant_small" : null;
				if (plant != null) Level11Props.place(own, x - 3 - Math.floorMod(z, 2), deck + 2, z, plant, L11.EAST);
			}
		}
		// stairs down at each end, going east into the yard
		for (int[] end : new int[][] {{za, 1}, {zb, -1}}) {
			for (int s = 1; s <= 5; s++) {
				int sx = x + 1 + s, sz = end[0];
				own.set(sx, deck - s + 1, sz, of(Mat.STAIRS_CONCRETE, L11.WEST));
				for (int y = GROUND + 1; y < deck - s + 1; y++) own.set(sx, y, sz, of(Mat.CONCRETE));
			}
		}
	}

	// --- people -----------------------------------------------------------------------------------------------------

	/** The walkway: its x, its two ends' z (Amber's, Beta's) and the deck's y. */
	public static int[] walkway(long seed) {
		Frame beta = frame(seed, Base.BETA), amber = frame(seed, Base.AMBER);
		return new int[] {beta.x(0, 8), amber.z(amber.w() - 3, 0), beta.z(2, 0), GROUND + 5};
	}

	/** Where someone coming through M.E.G.'s door from Level 3 stands: in front of the hut's door, facing out. */
	public static int[] doorstep(long seed, Base base) {
		Frame f = frame(seed, base);
		int u = f.w() - 9 + 2, v = yard(f) - 8 - 2;
		return new int[] {f.x(u, v), f.z(u, v), f.out()};
	}

	/** Everyone a base keeps, where they stand when it is first filled. */
	public static List<Spot> spots(long seed, Base base) {
		Frame f = frame(seed, base);
		int y = GROUND + 1, mid = gateU(f), yd = yard(f);
		List<Spot> out = new ArrayList<>();
		java.util.function.BiFunction<Integer, Integer, int[]> at = (u, v) -> new int[] {f.x(u, v), f.z(u, v)};
		// behind the first two stalls (between the counter and its wares)
		int[] s1 = at.apply(4, 4), s2 = at.apply(8, 4);
		// at the gate, inside, one on each side of the path
		int[] g1 = at.apply(mid - GATE_HALF - 2, 2), g2 = at.apply(mid + GATE_HALF + 2, 2);
		// the work area, the hut's door, the shelter
		int[] w1 = at.apply(mid + 6, Math.min(13, yd - 2) + 1), hq = at.apply(f.w() - 10, yd - 9), sh = at.apply(mid + 6, 5);
		switch (base) {
			case CAPITAL -> {
				out.add(new Spot("l11_food", "colonist", "shop:l11_food", s1[0], y, s1[1], f.along()));
				out.add(new Spot("l11_goods", "trader", "shop:l11_goods", s2[0], y, s2[1], f.along()));
				out.add(new Spot("l11_ration", "granny", "shop:l11_ration", g1[0], y, g1[1], f.in()));
				out.add(new Spot("l11_foreman", "remodeler", "org:remodeling_co", w1[0], y, w1[1], f.out()));
				out.add(new Spot("l11_resident", "colonist", "live", sh[0], y, sh[1], f.out()));
				out.add(new Spot("l11_resident", "granny", "live", g2[0], y, g2[1], f.in()));
			}
			case BETA -> {
				out.add(new Spot("l11_meg_desk", "meg_patrol", "org:meg", hq[0], y, hq[1], f.out()));
				out.add(new Spot("l11_meg_quartermaster", "meg_patrol", "shop:quartermaster", s1[0], y, s1[1], f.along()));
				out.add(new Spot("l11_meg_guard", "meg_patrol", "guard", g1[0], y, g1[1], f.out()));
				out.add(new Spot("l11_meg_guard", "meg_patrol", "guard", g2[0], y, g2[1], f.out()));
				out.add(new Spot("l11_meg_sorter", "mechanic", "live", w1[0], y, w1[1], f.out()));
				out.add(new Spot("l11_meg_medic", "medic", "shop:medic", s2[0], y, s2[1], f.along()));
			}
			case AMBER -> {
				out.add(new Spot("l11_amber_teacher", "elder", "live", w1[0], y, w1[1], f.out()));
				out.add(new Spot("l11_amber_newcomer", "student", "live", sh[0], y, sh[1], f.out()));
				out.add(new Spot("l11_amber_newcomer", "student", "live", g2[0], y, g2[1], f.in()));
				out.add(new Spot("l11_amber_cook", "granny", "shop:l11_food", s1[0], y, s1[1], f.along()));
			}
			case BNTG -> {
				int[] b1 = at.apply(mid - GATE_HALF - 2, f.d() - 3);
				out.add(new Spot("l11_bntg_desk", "trader", "org:bntg", hq[0], y, hq[1], f.out()));
				out.add(new Spot("l11_bntg_guard", "trader", "guard", g1[0], y, g1[1], f.out()));
				out.add(new Spot("l11_bntg_guard", "trader", "guard", b1[0], y, b1[1], f.in()));
				out.add(new Spot("l11_bntg_stall", "trader", "shop:l11_goods", s1[0], y, s1[1], f.along()));
				out.add(new Spot("l11_bntg_stall", "speednoclipper", "shop:buyer", s2[0], y, s2[1], f.along()));
			}
			case UEC -> {
				int[] fm = at.apply(7, yd - 6);
				out.add(new Spot("l11_uec_desk", "uec", "org:uec", hq[0], y, hq[1], f.out()));
				out.add(new Spot("l11_uec_guard", "uec", "guard", g1[0], y, g1[1], f.out()));
				out.add(new Spot("l11_uec_guard", "uec", "guard", g2[0], y, g2[1], f.out()));
				out.add(new Spot("l11_uec_guard", "uec", "guard", at.apply(mid, 4)[0], y, at.apply(mid, 4)[1], f.out()));
				out.add(new Spot("l11_uec_farmer", "colonist", "live", fm[0], y, fm[1], f.in()));
				out.add(new Spot("l11_uec_smith", "mechanic", "shop:mason", w1[0], y, w1[1], f.out()));
			}
		}
		return out;
	}
}
