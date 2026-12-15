package dev.noclip.backrooms.level11;

import static dev.noclip.backrooms.core.PlanNoise.below;
import static dev.noclip.backrooms.core.PlanNoise.unit;

import dev.noclip.backrooms.level11.Level11Floors.Kind;
import dev.noclip.backrooms.level11.Level11Floors.Plan;
import dev.noclip.backrooms.level11.Level11Floors.Room;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Ring;
import java.util.ArrayList;
import java.util.List;

/**
 * What is in each room (附件〈高樓內裝〉第三、四節): a recipe per room kind lays its pieces against the walls, in rows or
 * round a centre, never in front of a door; then the room's state (B13: lived in, left in a hurry, ransacked; the
 * dead city's rooms gutted) scatters what fell. Pieces with things on them are single props ({@code desk_wood_pc}),
 * tall ones get their top piece above.
 */
final class Level11Furnish {
	private Level11Furnish() {
	}

	/** One room being furnished. */
	static final class Room2 {
		final long seed;
		final Plan p;
		final Room r;
		final Building b;
		final int salt;
		int n;
		final boolean[] taken;

		Room2(long seed, Building b, Plan p, Room r, int salt) {
			this.seed = seed;
			this.b = b;
			this.p = p;
			this.r = r;
			this.salt = salt;
			this.taken = new boolean[p.w() * p.d()];
			// nothing in the core (its stair landings are open floor)
			int[] core = Level11Floors.coreBox(b);
			if (core != null) {
				for (int z = core[1]; z <= core[3]; z++) {
					for (int x = core[0]; x <= core[2]; x++) reserve(x, z);
				}
			}
			// keep every way in clear: the cells around each door (the room's own, the corridor's, the lifts')
			for (int z = r.z0() - 1; z <= r.z1() + 1; z++) {
				for (int x = r.x0() - 1; x <= r.x1() + 1; x++) {
					if (x < 0 || z < 0 || x >= p.w() || z >= p.d() || !doorway(p.at(1, x, z))) continue;
					for (int dz = -2; dz <= 2; dz++) {
						for (int dx = -2; dx <= 2; dx++) {
							if (Math.abs(dx) + Math.abs(dz) <= 2) reserve(x + dx, z + dz);
						}
					}
				}
			}
		}

		double rnd() {
			return unit(seed, salt, n++, 501);
		}

		int pick(int bound) {
			return below(seed, salt, n++, 502, Math.max(1, bound));
		}

		String any(String... names) {
			return names[pick(names.length)];
		}

		void reserve(int x, int z) {
			if (x >= 0 && z >= 0 && x < p.w() && z < p.d()) taken[z * p.w() + x] = true;
		}

		boolean in(int x, int z) {
			return x >= r.x0() && x <= r.x1() && z >= r.z0() && z <= r.z1();
		}

		boolean open(int x, int z) {
			return in(x, z) && !taken[z * p.w() + x] && p.free(x, z) && p.at(3, x, z) == L11.AIR | isLight(p.at(3, x, z));
		}

		/** Puts a prop down (and its top piece); false if the spot is not free. */
		boolean put(int x, int z, String name, int facing) {
			Level11Props.Prop prop = Level11Props.find(name);
			if (prop == null || !open(x, z)) return false;
			int tint = r.tint() + (prop.cat().equals("office") ? 0 : pick(3)) & 15;
			p.put(1, x, z, prop.code(facing, tint));
			if (prop.tall()) p.put(2, x, z, Level11Props.get(name + "_top").code(facing, tint));
			taken[z * p.w() + x] = true;
			return true;
		}

		/** A two-block bed: head against a wall, foot out into the room (core/LongBedBlock). */
		boolean bed(L11.Mat mat) {
			for (int[] w : walls()) {
				int fx = w[0] + L11.dx(w[2]), fz = w[1] + L11.dz(w[2]);
				if (!open(fx, fz) || doorway(p.at(1, fx, fz))) continue;
				int code = L11.of(mat, L11.opposite(w[2]));
				p.put(1, w[0], w[1], code);
				p.put(1, fx, fz, L11.top(code));
				taken[w[1] * p.w() + w[0]] = true;
				taken[fz * p.w() + fx] = true;
				return true;
			}
			return false;
		}

		/** Hangs a wall piece at head height (layer 2). */
		boolean hang(int x, int z, String name, int facing) {
			Level11Props.Prop prop = Level11Props.find(name);
			if (prop == null || !in(x, z) || p.at(2, x, z) != L11.AIR) return false;
			p.put(2, x, z, prop.code(facing, r.tint()));
			return true;
		}

		/** Cells along the walls: {x, z, facing away from the wall}. */
		List<int[]> walls() {
			List<int[]> out = new ArrayList<>();
			for (int z = r.z0(); z <= r.z1(); z++) {
				for (int x = r.x0(); x <= r.x1(); x++) {
					if (!open(x, z)) continue;
					if (wall(x, z + 1)) out.add(new int[] {x, z, L11.NORTH});
					else if (wall(x, z - 1)) out.add(new int[] {x, z, L11.SOUTH});
					else if (wall(x + 1, z)) out.add(new int[] {x, z, L11.WEST});
					else if (wall(x - 1, z)) out.add(new int[] {x, z, L11.EAST});
				}
			}
			// shuffle by the room's own hash, so rooms differ
			for (int i = out.size() - 1; i > 0; i--) {
				int j = pick(i + 1);
				int[] t = out.get(i);
				out.set(i, out.get(j));
				out.set(j, t);
			}
			return out;
		}

		boolean wall(int x, int z) {
			if (x < 0 || z < 0 || x >= p.w() || z >= p.d()) return true;
			int c = p.at(1, x, z);
			if (c == L11.AIR || L11.isProp(c)) return false;
			L11.Shape s = L11.mat(c).shape;
			return s != L11.Shape.DOOR && s != L11.Shape.PLANT && s != L11.Shape.BED;
		}

		/** Puts n pieces from the list against the walls. */
		int alongWalls(int n, String... names) {
			int done = 0;
			for (int[] w : walls()) {
				if (done >= n) break;
				if (put(w[0], w[1], any(names), w[2])) done++;
			}
			return done;
		}

		void hangOnWalls(int n, String... names) {
			int done = 0;
			for (int[] w : walls()) {
				if (done >= n) break;
				if (hang(w[0], w[1], any(names), w[2])) done++;
			}
		}

		/** Every free cell of the room, in this room's own shuffled order. */
		List<int[]> spots() {
			List<int[]> out = new ArrayList<>();
			for (int z = r.z0(); z <= r.z1(); z++) {
				for (int x = r.x0(); x <= r.x1(); x++) if (open(x, z)) out.add(new int[] {x, z});
			}
			for (int i = out.size() - 1; i > 0; i--) {
				int j = pick(i + 1);
				int[] t = out.get(i);
				out.set(i, out.get(j));
				out.set(j, t);
			}
			return out;
		}

		/** Puts each of these on a free cell somewhere in the room. */
		void scatter(String... names) {
			List<int[]> free = spots();
			int k = 0;
			for (String n : names) {
				while (k < free.size() && !put(free.get(k)[0], free.get(k)[1], n, pick(4))) k++;
				k++;
			}
		}

		/** A cell well inside the room: at least {@code margin} from its edges. */
		int[] middle(int margin) {
			int w = r.w() - 2 * margin, d = r.d() - 2 * margin;
			if (w < 1 || d < 1) return null;
			return new int[] {r.x0() + margin + pick(w), r.z0() + margin + pick(d)};
		}
	}

	static boolean doorway(int code) {
		if (code == L11.AIR || L11.isProp(code)) return false;
		L11.Mat m = L11.mat(code);
		return m.shape == L11.Shape.DOOR || m == L11.Mat.ELEVATOR_DOOR;
	}

	static boolean isLight(int code) {
		return code != L11.AIR && !L11.isProp(code) && (L11.mat(code) == L11.Mat.LIGHT_PANEL || L11.mat(code) == L11.Mat.LIGHT_PANEL_GLOW || L11.mat(code) == L11.Mat.LIGHT_TUBE_DARK);
	}

	static void furnish(long seed, Building b, int floor, Plan p) {
		int s = Level11Floors.salt(b, floor);
		int k = 0;
		for (Room r : p.rooms()) {
			Room2 c = new Room2(seed, b, p, r, s * 31 + k++);
			switch (r.kind()) {
				case OPEN_OFFICE -> openOffice(c);
				case OFFICE -> office(c);
				case MEETING -> meeting(c);
				case BREAK -> breakRoom(c);
				case LOBBY -> lobby(c);
				case APARTMENT -> apartment(c);
				case HOTEL_ROOM -> hotelRoom(c);
				case WARD -> ward(c);
				case SHOP -> shop(c);
				case HALL -> hall(c);
				case CLASSROOM -> classroom(c);
				case MECH -> mech(c);
				case STORAGE -> storage(c);
				case RESTROOM -> restroom(c);
				case RAW -> raw(c);
				case VACANT -> vacant(c);
				case CORRIDOR -> corridor(c);
				case ROOFTOP -> rooftop(c);
			}
			state(c);
		}
	}

	// --- recipes ---------------------------------------------------------------------------------------------------

	static String desk(Room2 c) {
		String base = c.any("desk_wood", "desk_white", "desk_grey", "desk_dark");
		double r = c.rnd();
		String top = r < 0.4 ? "_pc" : r < 0.55 ? "_crt" : r < 0.7 ? "_laptop" : r < 0.8 ? "_papers" : r < 0.9 ? "_lamp" : "_binders";
		return base + top;
	}

	static void openOffice(Room2 c) {
		// clusters of four: chair, desk facing it, desk back to back, chair; an aisle between clusters
		String chair = c.any("office_chair", "office_chair_black");
		int startZ = c.r.z0() + 1 + c.pick(2), startX = c.r.x0() + 1 + c.pick(2);
		int run = 3 + c.pick(3);
		for (int z = startZ; z + 3 <= c.r.z1() - 1; z += 5) {
			for (int x = startX; x <= c.r.x1() - 1; x++) {
				if ((x - startX) % (run + 1) == run) continue;
				if (c.rnd() < 0.08) continue; // an empty seat
				if (c.put(x, z + 1, desk(c), L11.NORTH)) c.put(x, z, chair, L11.SOUTH);
				if (c.put(x, z + 2, desk(c), L11.SOUTH)) c.put(x, z + 3, chair, L11.NORTH);
			}
		}
		c.alongWalls(2 + c.pick(3), "filing_cabinet", "printer_papers", "photocopier", "water_cooler", "plant_tall", "binder_shelf");
		c.alongWalls(1 + c.pick(2), "plant_tall", "plant_ficus", "trash_bin");
		c.hangOnWalls(1 + c.pick(2), "whiteboard", "notice_board", "wall_clock");
	}

	static void office(Room2 c) {
		int[] spot = null;
		for (int[] w : c.walls()) {
			int bx = w[0] + L11.dx(w[2]), bz = w[1] + L11.dz(w[2]);
			if (c.open(bx, bz)) {
				spot = w;
				break;
			}
		}
		if (spot != null && c.put(spot[0], spot[1], desk(c), spot[2])) {
			c.put(spot[0] + L11.dx(spot[2]), spot[1] + L11.dz(spot[2]), c.any("office_chair", "executive_chair", "office_chair_black"), L11.opposite(spot[2]));
		}
		c.alongWalls(1 + c.pick(3), "filing_cabinet", "bookshelf_office", "binder_shelf", "filing_cabinet_beige", "office_safe");
		c.alongWalls(1, "plant_small", "plant_tall", "coat_rack", "trash_bin", "visitor_chair");
		c.hangOnWalls(1, "whiteboard", "wall_clock", "notice_board", "picture_frame");
	}

	static void meeting(Room2 c) {
		int cx = (c.r.x0() + c.r.x1()) / 2, cz = (c.r.z0() + c.r.z1()) / 2;
		String table = c.any("meeting_table", "meeting_table_white");
		boolean alongX = c.r.w() >= c.r.d();
		int len = Math.max(1, (alongX ? c.r.w() : c.r.d()) - 4);
		for (int i = -len / 2; i < len - len / 2; i++) {
			int x = alongX ? cx + i : cx, z = alongX ? cz : cz + i;
			if (!c.put(x, z, table, L11.NORTH)) continue;
			if (alongX) {
				c.put(x, z - 1, "meeting_chair", L11.SOUTH);
				c.put(x, z + 1, "meeting_chair", L11.NORTH);
			} else {
				c.put(x - 1, z, "meeting_chair", L11.EAST);
				c.put(x + 1, z, "meeting_chair", L11.WEST);
			}
		}
		c.hangOnWalls(1, "projector_screen", "whiteboard");
		c.alongWalls(1, "plant_tall", "water_cooler");
	}

	static void breakRoom(Room2 c) {
		c.alongWalls(3, "kitchen_counter_coffee", "kitchen_counter_microwave", "kitchen_counter_full");
		c.alongWalls(1, "fridge", "vending_machine", "water_cooler");
		int[] m = c.middle(2);
		if (m != null && c.put(m[0], m[1], c.any("dining_table", "cafe_table"), L11.NORTH)) {
			c.put(m[0], m[1] - 1, "cafe_chair", L11.SOUTH);
			c.put(m[0], m[1] + 1, "cafe_chair", L11.NORTH);
		}
		c.alongWalls(1, "trash_bin");
	}

	static void lobby(Room2 c) {
		// a reception desk facing the entrance, a seating group, plants
		c.alongWalls(1, c.b.arch() == Level11Layout.Arch.HOTEL ? "hotel_counter_bell" : "reception_desk_pc");
		int[] m = c.middle(3);
		if (m != null && c.put(m[0], m[1], "coffee_table_glass", L11.NORTH)) {
			c.put(m[0] - 1, m[1] - 1, "lobby_sofa_l", L11.SOUTH);
			c.put(m[0], m[1] - 1, "lobby_sofa_m", L11.SOUTH);
			c.put(m[0] + 1, m[1] - 1, "lobby_sofa_r", L11.SOUTH);
			c.put(m[0] - 1, m[1] + 1, "lobby_armchair", L11.NORTH);
			c.put(m[0] + 1, m[1] + 1, "lobby_armchair", L11.NORTH);
		}
		c.alongWalls(3 + c.pick(3), "plant_tall", "plant_ficus", "fire_extinguisher", "trash_bin", "atm");
		c.hangOnWalls(1, "wall_clock", "notice_board");
	}

	static void apartment(Room2 c) {
		// the bedroom end: a double bed, a single one in bigger flats, nightstands
		c.bed(c.rnd() < 0.7 ? L11.Mat.BED_DOUBLE : L11.Mat.BED_SINGLE);
		if (c.r.w() * c.r.d() > 60) c.bed(L11.Mat.BED_SINGLE);
		// a kitchen run on one wall, a sofa facing a television, a dining table, storage, a bathroom corner
		c.alongWalls(1, "fridge");
		c.alongWalls(2 + c.pick(2), "kitchen_counter_full", "kitchen_counter_microwave", "kitchen_counter_kettle", "stove", "kitchen_sink");
		int[] tv = null;
		for (int[] w : c.walls()) {
			if (c.put(w[0], w[1], c.any("tv_stand_flat", "tv_stand_crt"), w[2])) {
				tv = w;
				break;
			}
		}
		if (tv != null) {
			int f = tv[2], dx = L11.dx(f), dz = L11.dz(f);
			int sx = tv[0] + dx * 3, sz = tv[1] + dz * 3;
			int px = L11.dx(L11.turn(f, 1)), pz = L11.dz(L11.turn(f, 1));
			c.put(tv[0] + dx * 2, tv[1] + dz * 2, "coffee_table", f);
			c.put(sx - px, sz - pz, "sofa_r", L11.opposite(f));
			c.put(sx, sz, "sofa_m", L11.opposite(f));
			c.put(sx + px, sz + pz, "sofa_l", L11.opposite(f));
			if (c.rnd() < 0.5) c.put(tv[0] + dx * 2 + px * 2, tv[1] + dz * 2 + pz * 2, "armchair", L11.turn(f, 3));
		}
		int[] m = c.middle(2);
		if (m != null && c.put(m[0], m[1], c.any("dining_table", "dining_table_dark"), L11.NORTH)) {
			String ch = c.any("dining_chair", "dining_chair_dark");
			c.put(m[0], m[1] - 1, ch, L11.SOUTH);
			c.put(m[0], m[1] + 1, ch, L11.NORTH);
		}
		c.alongWalls(2 + c.pick(2), "wardrobe", "dresser_frame", "bookshelf_home", "nightstand_lamp", "shoe_rack", "washing_machine");
		c.alongWalls(1, "toilet");
		c.alongWalls(1, c.any("bathroom_sink", "bathtub", "shower"));
		c.alongWalls(1 + c.pick(2), "plant_small", "floor_lamp", "fan_standing", "laundry_basket", "moving_boxes", "upright_piano", "toy_box",
				"kids_desk", "radiator", "ironing_board");
		c.hangOnWalls(1 + c.pick(2), "picture_frame", "wall_clock", "wall_shelf", "mirror_cabinet");
	}

	static void hotelRoom(Room2 c) {
		c.bed(L11.Mat.BED_HOTEL);
		if (c.r.w() * c.r.d() > 40 && c.rnd() < 0.4) c.bed(L11.Mat.BED_HOTEL);
		c.alongWalls(1, "hotel_desk_lamp");
		c.alongWalls(1, c.any("tv_stand_flat", "minibar"));
		c.alongWalls(1, "nightstand_lamp");
		c.alongWalls(1, c.any("luggage_rack", "suitcase", "lounge_chair"));
		c.alongWalls(1, c.any("toilet", "bathroom_sink"));
		c.alongWalls(1, c.any("shower", "bathtub", "floor_lamp"));
		c.hangOnWalls(1, "picture_frame", "mirror_cabinet");
	}

	static void ward(Room2 c) {
		int beds = 2 + c.pick(3);
		for (int i = 0; i < beds; i++) c.bed(L11.Mat.BED_HOSPITAL);
		c.alongWalls(2 + c.pick(3), "iv_stand", "patient_monitor", "medical_cart_papers", "hospital_curtain", "wheelchair");
		c.alongWalls(1, "medicine_cabinet", "exam_table", "waiting_chairs");
		c.alongWalls(1, "bathroom_sink", "trash_bin");
	}

	static void shop(Room2 c) {
		// shelving in rows down the middle, fridges and racks on the walls, a till by the door
		int dirX = c.r.w() >= c.r.d() ? 1 : 0;
		String kind = c.any("store_shelf_stocked", "store_shelf_cans", "clothes_rack", "magazine_rack", "bakery_case");
		for (int a = 2; a < (dirX == 1 ? c.r.w() : c.r.d()) - 2; a += 3) {
			for (int b2 = 2; b2 < (dirX == 1 ? c.r.d() : c.r.w()) - 2; b2++) {
				int x = dirX == 1 ? c.r.x0() + a : c.r.x0() + b2, z = dirX == 1 ? c.r.z0() + b2 : c.r.z0() + a;
				c.put(x, z, c.rnd() < 0.15 ? "store_shelf" : kind, dirX == 1 ? L11.EAST : L11.NORTH);
			}
		}
		c.alongWalls(1, "checkout_register");
		c.alongWalls(2 + c.pick(3), "fridge_display", "drink_fridge", "store_shelf_cans", "basket_stack", "shopping_cart", "atm", "mannequin");
	}

	static void hall(Room2 c) {
		for (int z = c.r.z0() + 2; z < c.r.z1() - 1; z += 4) {
			for (int x = c.r.x0() + 2; x < c.r.x1() - 1; x++) {
				if (c.rnd() < 0.55) c.put(x, z, c.any("crate", "crate_small", "pallet", "barrel", "plank_stack", "cable_reel"), L11.NORTH);
			}
		}
		c.alongWalls(2 + c.pick(3), "workbench_paint", "tool_cabinet", "electrical_panel", "boiler", "generator_mech", "ladder_step");
	}

	static void classroom(Room2 c) {
		// the board on the north wall, the teacher's desk before it, pupils' desks in rows facing it
		int boardZ = c.r.z0();
		for (int x = c.r.x0() + 1; x < c.r.x1(); x++) c.hang(x, boardZ, "blackboard", L11.SOUTH);
		c.put((c.r.x0() + c.r.x1()) / 2, boardZ + 1, "teacher_desk_papers", L11.SOUTH);
		for (int z = boardZ + 3; z < c.r.z1(); z += 2) {
			for (int x = c.r.x0() + 1; x < c.r.x1(); x += 2) {
				if (c.put(x, z, c.rnd() < 0.3 ? "school_desk_paper" : "school_desk", L11.SOUTH)) c.put(x, z + 1, "school_chair", L11.NORTH);
			}
		}
		c.alongWalls(1 + c.pick(2), "locker", "globe", "bookshelf_office", "lab_bench_papers");
	}

	static void mech(Room2 c) {
		for (int z = c.r.z0() + 2; z < c.r.z1() - 1; z += 4) {
			for (int x = c.r.x0() + 2; x < c.r.x1() - 1; x += 3) c.put(x, z, c.any("boiler", "pump", "generator_mech", "electrical_panel"), L11.NORTH);
		}
		c.alongWalls(3, "tool_cabinet", "electrical_panel", "barrel", "cable_reel");
		for (int x = c.r.x0(); x <= c.r.x1(); x += 2) c.hang(x, c.r.z1(), "pipe_bundle", L11.NORTH);
	}

	static void storage(Room2 c) {
		c.alongWalls(4 + c.pick(4), "binder_shelf", "store_shelf_stocked", "moving_boxes", "crate_small", "filing_cabinet");
	}

	static void restroom(Room2 c) {
		c.alongWalls(2, "toilet");
		c.alongWalls(1, "bathroom_sink");
		c.hangOnWalls(1, "mirror_cabinet");
	}

	static void raw(Room2 c) {
		// W05 / F04: the builders' leftovers, and dust and paper over everything
		int n = Math.max(3, c.r.w() * c.r.d() / 30);
		String[] what = new String[n];
		what[0] = "dust_pile";
		what[1] = "debris_paper";
		for (int i = 2; i < n; i++) what[i] = c.any("cement_bags", "rebar_bundle", "plank_stack", "rubble_pile", "wheelbarrow", "paint_buckets",
				"construction_barrier", "ladder_step", "pallet", "traffic_cone", "dust_pile", "debris_paper");
		c.scatter(what);
	}

	static void rooftop(Room2 c) {
		if (c.rnd() < 0.4) c.alongWalls(1 + c.pick(2), "barrel", "crate_small", "plant_tall", "cable_reel", "pallet");
	}

	static void vacant(Room2 c) {
		// moved out: boxes by the walls, and dust, paper and a chair left in the middle
		c.alongWalls(1 + c.pick(3), "moving_boxes", "crate_small", "paint_buckets", "ladder_step", "broken_chair");
		c.scatter("dust_pile", "debris_paper", c.any("broken_chair", "fallen_ceiling_tile", "debris_glass"));
	}

	static void corridor(Room2 c) {
		if (c.rnd() < 0.5) c.alongWalls(1, "plant_tall", "fire_extinguisher", "trash_bin", "water_cooler");
	}

	/** What happened here (B13): the hub is as people left it, the edge is untidy, the dead city stripped. */
	static void state(Room2 c) {
		Ring ring = c.b.ring();
		double mess = ring == Ring.DEAD ? 0.06 : ring == Ring.EDGE ? 0.02 : 0.006;
		if (c.r.kind() == Kind.VACANT) mess *= 3;
		int area = c.r.w() * c.r.d();
		int n = (int) Math.round(area * mess);
		for (int i = 0; i < n; i++) {
			int[] m = c.middle(0);
			if (m == null) break;
			String what = ring == Ring.DEAD ? c.any("dust_pile", "debris_paper", "debris_glass", "broken_chair", "fallen_ceiling_tile", "withered_plant")
					: c.any("debris_paper", "fallen_ceiling_tile", "debris_paper", "dust_pile");
			c.put(m[0], m[1], what, c.pick(4));
		}
	}
}
