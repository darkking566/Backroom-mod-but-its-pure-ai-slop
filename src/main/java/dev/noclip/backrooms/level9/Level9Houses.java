package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.level9.Level9Layout.Street;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.jspecify.annotations.Nullable;

/**
 * The houses of the front lots (四.3, 三.2–3): a raised porch, a gable roof (ridge along the street or facing it), a
 * garage on some, a back yard; walls two thick, siding outside and wallpaper inside; a living room across the front and a
 * kitchen and a bedroom behind. Three kinds: empty shells (65%), fully furnished (25%), and collections (10%), one room
 * crammed with one kind of thing. Front doors are mostly locked (picked by holding use), windows boarded.
 * <p>Neighbours differ by construction: a lot's look is its segment's base look stepped on by its index, so two lots
 * side by side never share roof and garage. Now and then a whole side of a segment is one house repeated (Wikidot: two
 * houses exactly alike; Fandom: the same house over and over).
 * <p>A house is built once into a dense array in lot coordinates (u along the street, v away from it, y up from the lot
 * floor) of plan stand-ins, swapped for Level 9's blocks by {@link Level9ChunkGenerator#placed}.
 */
final class Level9Houses {
	enum Kind { SHELL, FULL, COLLECTION }

	enum Roof { SIDE_GABLE, FRONT_GABLE }

	/** A room's floor box in lot coordinates (inclusive). */
	record Room(String name, int u0, int v0, int u1, int v1) {
	}

	/** One house. {@code look} is what neighbours must not share; {@code run} marks a repeated stretch. */
	record House(int floor, Kind kind, Roof roof, boolean garage, boolean porchRoof, boolean locked, boolean run, int look,
			List<Room> rooms, BlockState[] cells, Map<Integer, int[]> masters) {
		@Nullable BlockState at(int u, int v, int dy) {
			if (u < 0 || u >= W || v < 0 || v >= D || dy < 0 || dy >= H) return null;
			return cells[index(u, v, dy)];
		}
	}

	static final int W = Level9Layout.LOT_W, D = Level9Layout.LOT_D, H = 16;
	/** The house body: front wall row, depth. */
	static final int V0 = 6, DEPTH = 13;
	static final int PORCH_FROM = 3;

	// --- plan stand-ins (swapped in placed()) ---
	static final BlockState SIDING = Blocks.WARPED_PLANKS.defaultBlockState();
	static final BlockState SHINGLES = Blocks.DEEPSLATE_TILES.defaultBlockState();
	static final BlockState SHINGLE_STAIRS = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState();
	static final BlockState SHINGLE_SLAB = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
	static final BlockState PLANKS = Blocks.SPRUCE_PLANKS.defaultBlockState();
	static final BlockState CARPET = Blocks.SANDSTONE.defaultBlockState();
	static final BlockState WALLPAPER = Blocks.CUT_SANDSTONE.defaultBlockState();
	static final BlockState TILE = Blocks.POLISHED_DIORITE.defaultBlockState();
	static final BlockState FOUNDATION = Blocks.ANDESITE.defaultBlockState();
	static final BlockState WINDOW = Blocks.GLASS.defaultBlockState();
	static final BlockState GARAGE_DOOR = Blocks.IRON_BLOCK.defaultBlockState();
	static final BlockState POST = Blocks.SPRUCE_FENCE.defaultBlockState();
	static final BlockState LOCKED_DOOR = Blocks.SPRUCE_DOOR.defaultBlockState();
	static final BlockState OPEN_DOOR = Blocks.BIRCH_DOOR.defaultBlockState();
	static final BlockState CEILING_LIGHT = Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true);
	/** Porch light: a wall lever, powered = lit. */
	static final BlockState PORCH_LIGHT = Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL);
	static final BlockState TV = Blocks.LECTERN.defaultBlockState();
	static final BlockState BED = Blocks.BED.red().defaultBlockState();
	static final BlockState SOFA = Blocks.LOOM.defaultBlockState();
	static final BlockState FRIDGE = Blocks.SMOKER.defaultBlockState();
	/** The kitchen cupboard (Level9CupboardBlock), searched once. */
	static final BlockState CUPBOARD = Blocks.CHISELED_BOOKSHELF.defaultBlockState();
	static final BlockState TABLE = Blocks.STONECUTTER.defaultBlockState();
	static final BlockState CHAIR = Blocks.BEEHIVE.defaultBlockState();
	static final BlockState BOXES = Blocks.CARTOGRAPHY_TABLE.defaultBlockState();
	static final BlockState PART = Blocks.BARRIER.defaultBlockState();
	static final BlockState LITTER = Blocks.LEAF_LITTER.defaultBlockState();
	static final BlockState AIR = Blocks.AIR.defaultBlockState();

	/** Footprints of the multi-block props (width along facing's right, height, depth behind), as MultiPartPropBlock. */
	static final Map<BlockState, int[]> SIZES = Map.of(SOFA, new int[] {2, 1, 1}, FRIDGE, new int[] {2, 3, 1},
			TABLE, new int[] {2, 1, 1}, BOXES, new int[] {2, 2, 2});

	private static final int CACHE = 512;
	private static final Map<Long, House> HOUSES = new LinkedHashMap<>(64, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, House> eldest) {
			return size() > CACHE;
		}
	};
	private static final House NONE = new House(0, Kind.SHELL, Roof.SIDE_GABLE, false, false, false, false, 0, List.of(),
			new BlockState[0], Map.of());

	private Level9Houses() {
	}

	static int index(int u, int v, int dy) {
		return (dy * D + v) * W + u;
	}

	/** {lot, u, v} of a column on a front lot, or null. */
	static int @Nullable [] lotOf(Level9ChunkGenerator.Column c) {
		Street s = c.street();
		if (s == null || c.crossing()) return null;
		int v = c.offset() - Level9Layout.LOT_NEAR, a = c.along() - Level9Layout.LOT_FROM;
		if (v < 0 || v >= D || a < 0 || a >= Level9Layout.LOTS * W) return null;
		return new int[] {a / W, a % W, v};
	}

	/** The house on a lot, or null where a cave trail crosses it, a house burned down (Level9Sites, → 84) or Site 9.3 stands. */
	static @Nullable House house(long seed, Street s, int lot) {
		long key = Level9Layout.hash(seed, s.line() * 2 + (s.vertical() ? 1 : 0), s.seg() * 16 + lot * 2 + (s.side() > 0 ? 1 : 0), 80);
		House h;
		synchronized (HOUSES) {
			h = HOUSES.get(key);
		}
		if (h == null) {
			h = Level9Layout.trailLot(seed, s, lot) || Level9Sites.ruinLot(seed, s, lot) || Level9Outpost.on(seed, s, lot) ? NONE : build(seed, s, lot);
			synchronized (HOUSES) {
				HOUSES.put(key, h);
			}
		}
		return h == NONE ? null : h;
	}

	/** The house block at a column and height, or null where the lot is plain ground. */
	static @Nullable BlockState at(long seed, Level9ChunkGenerator.Column c, int y) {
		int[] l = lotOf(c);
		if (l == null) return null;
		House h = house(seed, c.street(), l[0]);
		return h == null ? null : h.at(l[1], l[2], y - h.floor());
	}

	/** A prop part's master, in world coordinates, or null. */
	static int @Nullable [] master(long seed, Level9ChunkGenerator.Column c, int y) {
		int[] l = lotOf(c);
		if (l == null) return null;
		House h = house(seed, c.street(), l[0]);
		if (h == null) return null;
		int[] m = h.masters().get(index(l[1], l[2], y - h.floor()));
		if (m == null) return null;
		int[] w = c.street().world(Level9Layout.LOT_NEAR + m[1], Level9Layout.LOT_FROM + l[0] * W + m[0]);
		return new int[] {w[0], h.floor() + m[2], w[1]};
	}

	// --- building ------------------------------------------------------------------------------------------------

	/** The way +v (away from the street) and +u (along it) run in the world. */
	static Direction away(Street s) {
		return Level9Streets.towardRoad(s).getOpposite();
	}

	static Direction along(Street s) {
		return s.vertical() ? Direction.SOUTH : Direction.EAST;
	}

	private static House build(long seed, Street s, int lot) {
		int sid = s.line() * 2 + (s.vertical() ? 1 : 0), seg = s.seg() * 2 + (s.side() > 0 ? 1 : 0);
		boolean run = Level9Layout.unit(seed, sid, seg, 81) < 0.08;
		int base = (int) Math.floorMod(Level9Layout.hash(seed, sid, seg, 82), 4L);
		int look = Math.floorMod(base + (run ? 0 : lot), 4);
		int who = run ? 0 : lot; // a repeated run is one house: everything else hashes off the same id
		double k = Level9Layout.unit(seed, sid * 8 + who, seg, 83);
		Kind kind = k < 0.65 ? Kind.SHELL : k < 0.90 ? Kind.FULL : Kind.COLLECTION;
		Roof roof = (look & 1) == 0 ? Roof.SIDE_GABLE : Roof.FRONT_GABLE;
		boolean garage = (look & 2) != 0;
		boolean porchRoof = Level9Layout.unit(seed, sid * 8 + who, seg, 84) < 0.6;
		boolean locked = Level9Layout.unit(seed, sid * 8 + lot, seg, 85) < 0.85;
		int floor = Level9Layout.lotFloor(seed, s, lot);
		Builder b = new Builder(away(s), along(s));
		int u0 = 1, w = garage ? 10 : 13;
		b.house(u0, w, roof, porchRoof, locked, Level9Layout.unit(seed, sid * 8 + lot, seg, 86) < 0.12);
		if (garage) b.garage(12, 4);
		List<Room> rooms = b.rooms(u0, w);
		long fseed = Level9Layout.hash(seed, sid * 8 + who, seg, 87);
		switch (kind) {
			case FULL -> b.furnish(rooms, fseed);
			case COLLECTION -> b.collection(rooms, fseed);
			case SHELL -> b.shell(rooms, fseed);
		}
		b.yard(kind, u0, w);
		return new House(floor, kind, roof, garage, porchRoof, locked, run, look, rooms, b.cells, b.masters);
	}

	/** Fills one lot's cells. */
	private static final class Builder {
		final BlockState[] cells = new BlockState[W * D * H];
		final Map<Integer, int[]> masters = new HashMap<>();
		final Direction away, along;
		final java.util.Set<Integer> reserved = new java.util.HashSet<>();

		Builder(Direction away, Direction along) {
			this.away = away;
			this.along = along;
		}

		void set(int u, int v, int dy, BlockState s) {
			if (u < 0 || u >= W || v < 0 || v >= D || dy < 0 || dy >= H) return;
			cells[index(u, v, dy)] = s;
		}

		@Nullable BlockState get(int u, int v, int dy) {
			if (u < 0 || u >= W || v < 0 || v >= D || dy < 0 || dy >= H) return AIR;
			return cells[index(u, v, dy)];
		}

		/** The world direction of a local one: +u, -u, +v, -v. */
		Direction world(int du, int dv) {
			if (du > 0) return along;
			if (du < 0) return along.getOpposite();
			return dv > 0 ? away : away.getOpposite();
		}

		/** The local step {du, dv} of a world direction. */
		int[] local(Direction d) {
			if (d == along) return new int[] {1, 0};
			if (d == along.getOpposite()) return new int[] {-1, 0};
			return d == away ? new int[] {0, 1} : new int[] {0, -1};
		}

		void house(int u0, int w, Roof roof, boolean porchRoof, boolean locked, boolean porchLit) {
			int u1 = u0 + w - 1, v1 = V0 + DEPTH - 1;
			// foundation and floor
			for (int u = u0; u <= u1; u++) {
				for (int v = V0; v <= v1; v++) {
					set(u, v, 0, FOUNDATION);
					boolean outer = u == u0 || u == u1 || v == V0 || v == v1;
					boolean inner = !outer && (u == u0 + 1 || u == u1 - 1 || v == V0 + 1 || v == v1 - 1);
					set(u, v, 1, outer ? SIDING : CARPET);
					for (int dy = 2; dy <= 4; dy++) set(u, v, dy, outer ? SIDING : inner ? WALLPAPER : AIR);
					set(u, v, 5, outer ? SIDING : PLANKS);
				}
			}
			// front door through both walls
			int du = Level9Layout.DOOR_U;
			Direction in = away;
			BlockState door = (locked ? LOCKED_DOOR : OPEN_DOOR).setValue(DoorBlock.FACING, in.getOpposite())
					.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
			set(du, V0, 2, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
			set(du, V0, 3, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
			set(du, V0 + 1, 2, AIR);
			set(du, V0 + 1, 3, AIR);
			// windows: front either side of the door, sides and back; the inner wall opens into a niche
			for (int u : new int[] {u0 + 2, (u0 + u1) / 2 + 2, u1 - 2}) {
				if (Math.abs(u - du) < 2) continue;
				window(u, V0, u, V0 + 1);
				window(u, v1, u, v1 - 1);
			}
			for (int v = V0 + 3; v <= v1 - 3; v += 4) {
				window(u0, v, u0 + 1, v);
				window(u1, v, u1 - 1, v);
			}
			// porch: deck, step, posts and roof, and its light by the door
			for (int u = u0; u <= u1; u++) {
				for (int v = PORCH_FROM; v < V0; v++) set(u, v, 1, PLANKS);
				set(u, PORCH_FROM - 1, 0, FOUNDATION);
			}
			set(du, PORCH_FROM - 1, 1, Level9Streets.CURB); // the step up
			for (int v = 0; v < PORCH_FROM - 1; v++) set(du, v, 0, Level9Streets.SIDEWALK); // the front walk
			reserve(du, V0 + 2);
			if (porchRoof) {
				for (int u : new int[] {u0, u1}) for (int dy = 2; dy <= 4; dy++) set(u, PORCH_FROM, dy, POST);
				for (int u = u0; u <= u1; u++) for (int v = PORCH_FROM; v < V0; v++) set(u, v, 5, SHINGLE_SLAB);
			}
			int lu = du + 1;
			set(lu, V0 - 1, 3, PORCH_LIGHT.setValue(LeverBlock.FACING, in.getOpposite()).setValue(LeverBlock.POWERED, porchLit));
			roof(u0, u1, V0, v1, roof);
		}

		void window(int u, int v, int iu, int iv) {
			set(u, v, 2, WINDOW);
			set(u, v, 3, WINDOW);
			set(iu, iv, 2, AIR);
			set(iu, iv, 3, AIR);
		}

		/** A gable roof of shingle stairs with a block's overhang, gable ends in siding. */
		void roof(int u0, int u1, int v0, int v1, Roof roof) {
			boolean side = roof == Roof.SIDE_GABLE;
			int lo = side ? v0 - 1 : u0 - 1, hi = side ? v1 + 1 : u1 + 1;
			int ro = side ? u0 - 1 : v0 - 1, rf = side ? u1 + 1 : v1 + 1;
			Direction up = side ? away : along;
			for (int k = 0; lo + k <= hi - k; k++) {
				int dy = 5 + k, a = lo + k, b = hi - k;
				for (int r = ro; r <= rf; r++) {
					if (a == b) {
						put(side, r, a, dy, SHINGLES);
						put(side, r, a, dy + 1, SHINGLE_SLAB);
						continue;
					}
					put(side, r, a, dy, SHINGLE_STAIRS.setValue(StairBlock.FACING, up).setValue(StairBlock.HALF, Half.BOTTOM));
					put(side, r, b, dy, SHINGLE_STAIRS.setValue(StairBlock.FACING, up.getOpposite()).setValue(StairBlock.HALF, Half.BOTTOM));
				}
				// gable ends: siding between the slopes on the two end walls, above the attic floor
				if (dy > 5) {
					for (int across = a + 1; across < b; across++) {
						put(side, side ? u0 : v0, across, dy, SIDING);
						put(side, side ? u1 : v1, across, dy, SIDING);
					}
				}
			}
		}

		/** side: r runs along u, a along v; else r along v, a along u. */
		private void put(boolean side, int r, int a, int dy, BlockState s) {
			if (side) set(r, a, dy, s);
			else set(a, r, dy, s);
		}

		void garage(int gu0, int gw) {
			int gu1 = gu0 + gw - 1, gv1 = V0 + 6;
			for (int u = gu0; u <= gu1; u++) {
				for (int v = 0; v < V0; v++) set(u, v, 0, FOUNDATION); // the driveway
				for (int v = V0; v <= gv1; v++) {
					boolean wall = u == gu1 || v == V0 || v == gv1 || u == gu0;
					set(u, v, 0, FOUNDATION);
					for (int dy = 1; dy <= 4; dy++) set(u, v, dy, wall ? SIDING : AIR);
					set(u, v, 5, SHINGLE_SLAB);
				}
				if (u > gu0 && u < gu1) for (int dy = 1; dy <= 3; dy++) set(u, V0, dy, GARAGE_DOOR);
			}
		}

		/** Living room across the front, kitchen and bedroom behind a wallpaper partition. */
		List<Room> rooms(int u0, int w) {
			int iu0 = u0 + 2, iu1 = u0 + w - 3, iv0 = V0 + 2, iv1 = V0 + DEPTH - 3;
			int pv = iv0 + 4, mu = (iu0 + iu1) / 2;
			for (int u = iu0; u <= iu1; u++) for (int dy = 2; dy <= 4; dy++) set(u, pv, dy, WALLPAPER);
			for (int v = pv + 1; v <= iv1; v++) for (int dy = 2; dy <= 4; dy++) set(mu, v, dy, WALLPAPER);
			for (int dy = 2; dy <= 3; dy++) {
				set(iu0 + 1, pv, dy, AIR);
				set(iu1 - 1, pv, dy, AIR);
			}
			for (int u : new int[] {iu0 + 1, iu1 - 1}) {
				reserve(u, pv - 1);
				reserve(u, pv + 1);
			}
			for (int u = iu0; u < mu; u++) for (int v = pv + 1; v <= iv1; v++) set(u, v, 1, TILE);
			List<Room> rooms = List.of(new Room("living", iu0, iv0, iu1, pv - 1), new Room("kitchen", iu0, pv + 1, mu - 1, iv1),
					new Room("bedroom", mu + 1, pv + 1, iu1, iv1));
			for (Room r : rooms) set((r.u0() + r.u1()) / 2, (r.v0() + r.v1()) / 2, 4, CEILING_LIGHT);
			return rooms;
		}

		/** Places a prop at its master cell (local), with its parts; false if any cell is taken or outside the room. */
		boolean prop(Room room, BlockState prop, int u, int v, Direction facing) {
			int[] size = SIZES.getOrDefault(prop, new int[] {1, 1, 1});
			int[] right = local(facing.getClockWise()), back = local(facing.getOpposite());
			List<int[]> at = new ArrayList<>();
			for (int dx = 0; dx < size[0]; dx++) {
				for (int dz = 0; dz < size[2]; dz++) {
					int cu = u + right[0] * dx + back[0] * dz, cv = v + right[1] * dx + back[1] * dz;
					if (cu < room.u0() || cu > room.u1() || cv < room.v0() || cv > room.v1()) return false;
					for (int dy = 0; dy < size[1]; dy++) {
						if (get(cu, cv, 2 + dy) != AIR) return false;
						at.add(new int[] {cu, cv, 2 + dy});
					}
				}
			}
			// keep doorways clear
			for (int[] c : at) if (doorway(c[0], c[1])) return false;
			for (int i = 0; i < at.size(); i++) {
				int[] c = at.get(i);
				if (i == 0) {
					BlockState s = prop;
					if (s.hasProperty(HorizontalDirectionalBlock.FACING)) s = s.setValue(HorizontalDirectionalBlock.FACING, facing);
					set(c[0], c[1], c[2], s);
				} else {
					set(c[0], c[1], c[2], PART);
					masters.put(index(c[0], c[1], c[2]), new int[] {u, v, 2});
				}
			}
			return true;
		}

		void reserve(int u, int v) {
			reserved.add(v * W + u);
		}

		/** Cells just inside an opening (front door, partition doorways): never furnished. */
		boolean doorway(int u, int v) {
			return reserved.contains(v * W + u);
		}

		/** The prop anywhere along row v of the room, nearest the middle first. */
		boolean row(Room room, BlockState prop, int v, Direction facing) {
			int mid = (room.u0() + room.u1()) / 2;
			for (int k = 0; k <= room.u1() - room.u0() + 1; k++) {
				int u = mid + ((k & 1) == 0 ? k / 2 : -(k + 1) / 2);
				if (u >= room.u0() && u <= room.u1() && prop(room, prop, u, v, facing)) return true;
			}
			return false;
		}

		/** A bed: head against the far wall, foot toward the room. */
		boolean bed(Room room, int u, int v, Direction facing) {
			int[] f = local(facing.getOpposite());
			int fu = u + f[0], fv = v + f[1];
			if (fu < room.u0() || fu > room.u1() || fv < room.v0() || fv > room.v1()) return false;
			if (get(u, v, 2) != AIR || get(fu, fv, 2) != AIR || doorway(u, v) || doorway(fu, fv)) return false;
			BlockState b = BED.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
			set(u, v, 2, b.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
			set(fu, fv, 2, b.setValue(BlockStateProperties.BED_PART, BedPart.FOOT));
			return true;
		}

		boolean one(Room room, BlockState s, int u, int v, Direction facing) {
			if (u < room.u0() || u > room.u1() || v < room.v0() || v > room.v1() || get(u, v, 2) != AIR || doorway(u, v)) return false;
			set(u, v, 2, s.hasProperty(HorizontalDirectionalBlock.FACING) ? s.setValue(HorizontalDirectionalBlock.FACING, facing) : s);
			return true;
		}

		/** Wikidot's furnished house: sofa, TV, bed, fridge, a kitchen table; nothing switches on. */
		void furnish(List<Room> rooms, long seed) {
			Room living = rooms.get(0), kitchen = rooms.get(1), bedroom = rooms.get(2);
			Direction toStreet = away.getOpposite();
			// living: TV against the front wall, sofa facing it from the back, a low table between, an armchair
			int mid = (living.u0() + living.u1()) / 2;
			for (int k = 0; k < 6; k++) if (one(living, TV, mid + ((k & 1) == 0 ? k / 2 + 1 : -(k + 1) / 2), living.v0(), away)) break;
			row(living, SOFA, living.v1(), toStreet);
			row(living, TABLE, living.v0() + 2, toStreet);
			one(living, CHAIR, living.u0(), living.v0() + 1, along);
			one(living, CHAIR, living.u1(), living.v0() + 1, along.getOpposite());
			// kitchen: fridge in a back corner, table and chairs
			row(kitchen, FRIDGE, kitchen.v1(), toStreet);
			row(kitchen, CUPBOARD, kitchen.v1(), toStreet);
			if (!row(kitchen, TABLE, kitchen.v0() + 1, toStreet)) row(kitchen, TABLE, kitchen.v0(), toStreet);
			one(kitchen, CHAIR, kitchen.u0(), kitchen.v0(), away);
			one(kitchen, CHAIR, kitchen.u1(), kitchen.v0(), away);
			// bedroom: bed with its head to the back wall, a table for a desk, a chair
			if (!bed(bedroom, bedroom.u1(), bedroom.v1(), away)) bed(bedroom, bedroom.u0(), bedroom.v1(), away);
			if (!row(bedroom, TABLE, bedroom.v0(), away.getOpposite())) row(bedroom, TABLE, bedroom.v0() + 1, away.getOpposite());
			one(bedroom, CHAIR, bedroom.u0(), bedroom.v0() + 1, toStreet);
		}

		/** Fandom's collection house: the living room crammed with dead TVs stacked on each other; the rest stripped. */
		void collection(List<Room> rooms, long seed) {
			Room living = rooms.get(0);
			for (int u = living.u0(); u <= living.u1(); u++) {
				for (int v = living.v0(); v <= living.v1(); v++) {
					if (doorway(u, v) || ((u + v) & 3) == 0) continue; // paths between the stacks
					int tall = 1 + (int) Math.floorMod(seed >>> ((u * 7 + v) & 31), 3L);
					for (int dy = 0; dy < tall; dy++) set(u, v, 2 + dy, TV.setValue(HorizontalDirectionalBlock.FACING, away.getOpposite()));
				}
			}
			shell(rooms.subList(1, rooms.size()), seed);
		}

		/** The empty shell: carpet, wallpaper, the dead light, boxes left in a corner, leaves blown in. */
		void shell(List<Room> rooms, long seed) {
			int i = 0;
			for (Room r : rooms) {
				if (((seed >>> (i * 3)) & 1) == 0) {
					row(r, BOXES, r.v1() - 1, away.getOpposite());
				}
				if (r.name().equals("kitchen") && ((seed >>> 9) & 1) == 0) row(r, CUPBOARD, r.v1(), away.getOpposite());
				for (int u = r.u0(); u <= r.u1(); u++) {
					for (int v = r.v0(); v <= r.v1(); v++) {
						if (get(u, v, 2) == AIR && Math.floorMod((u * 31 + v * 17) ^ (int) seed, 7) == 0) set(u, v, 2, LITTER);
					}
				}
				i++;
			}
		}

		/** The back yard: a garden table and chairs behind a furnished house; nothing but lawn behind the rest. */
		void yard(Kind kind, int u0, int w) {
			if (kind != Kind.FULL) return;
			Room yard = new Room("yard", u0 + 1, V0 + DEPTH + 1, u0 + w - 2, D - 2);
			// on the lawn, so at dy 1
			int mu = (yard.u0() + yard.u1()) / 2, mv = (yard.v0() + yard.v1()) / 2;
			set(mu, mv, 1, TABLE.setValue(HorizontalDirectionalBlock.FACING, away));
			set(mu + local(away.getClockWise())[0], mv + local(away.getClockWise())[1], 1, PART);
			masters.put(index(mu + local(away.getClockWise())[0], mv + local(away.getClockWise())[1], 1), new int[] {mu, mv, 1});
			set(mu, mv - 1, 1, CHAIR.setValue(HorizontalDirectionalBlock.FACING, away));
			set(mu, mv + 1, 1, CHAIR.setValue(HorizontalDirectionalBlock.FACING, away.getOpposite()));
		}
	}

	/** The stand-ins of a slab half, so the guard can read it. */
	static boolean isSlab(BlockState s) {
		return s.hasProperty(SlabBlock.TYPE) && s.getValue(SlabBlock.TYPE) == SlabType.BOTTOM;
	}
}
