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

	enum Layout { STANDARD_BATH, L_OPEN, TWO_STORY }

	/** A room's floor box in lot coordinates (inclusive); {@code y0} is the floor's dy (1 for ground, 5 for 2F). */
	record Room(String name, int u0, int v0, int u1, int v1, int y0) {
		Room(String name, int u0, int v0, int u1, int v1) {
			this(name, u0, v0, u1, v1, 1);
		}
	}

	/** One house. {@code look} is what neighbours must not share; {@code run} marks a repeated stretch. */
	record House(int floor, Kind kind, Roof roof, boolean garage, boolean porchRoof, boolean locked, boolean run, int look,
			List<Room> rooms, BlockState[] cells, Map<Integer, int[]> masters) {
		@Nullable BlockState at(int u, int v, int dy) {
			if (u < 0 || u >= W || v < 0 || v >= D || dy < 0 || dy >= H) return null;
			return cells[index(u, v, dy)];
		}

		boolean twoStory() {
			return rooms.stream().anyMatch(r -> r.y0() > 1);
		}
	}

	static final int W = Level9Layout.LOT_W, D = Level9Layout.LOT_D, H = 22;
	/** The house body: front wall row, depth. */
	static final int V0 = 6, DEPTH = 13;
	static final int PORCH_FROM = 3;

	// --- plan stand-ins (swapped in placed()) ---
	static final BlockState SIDING = Blocks.WARPED_PLANKS.defaultBlockState();
	static final BlockState SIDING_GRAY = Blocks.CRIMSON_PLANKS.defaultBlockState();
	static final BlockState SIDING_SAGE = Blocks.MANGROVE_PLANKS.defaultBlockState();
	static final BlockState SHINGLES = Blocks.DEEPSLATE_TILES.defaultBlockState();
	static final BlockState SHINGLE_STAIRS = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState();
	static final BlockState SHINGLE_SLAB = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
	static final BlockState PLANKS = Blocks.SPRUCE_PLANKS.defaultBlockState();
	static final BlockState STAIRS = Blocks.SPRUCE_STAIRS.defaultBlockState();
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
	static final BlockState BATHTUB_P0 = Blocks.GLAZED_TERRACOTTA.white().defaultBlockState();
	static final BlockState BATHTUB_P1 = Blocks.GLAZED_TERRACOTTA.lightGray().defaultBlockState();
	static final BlockState BATH_SINK_P0 = Blocks.GLAZED_TERRACOTTA.cyan().defaultBlockState();
	static final BlockState BATH_SINK_P1 = Blocks.GLAZED_TERRACOTTA.lightBlue().defaultBlockState();
	static final BlockState TOILET = Blocks.GLAZED_TERRACOTTA.magenta().defaultBlockState();
	static final BlockState KITCHEN_COUNTER = Blocks.GLAZED_TERRACOTTA.brown().defaultBlockState();
	static final BlockState STOVE_RANGE = Blocks.GLAZED_TERRACOTTA.gray().defaultBlockState();
	static final BlockState OLD_PHOTO_FRAME = Blocks.GLAZED_TERRACOTTA.black().defaultBlockState();
	static final BlockState SPECIMEN_JAR = Blocks.GLAZED_TERRACOTTA.lime().defaultBlockState();
	static final BlockState STOPPED_CLOCK = Blocks.GLAZED_TERRACOTTA.yellow().defaultBlockState();
	static final BlockState MAILBOX = Blocks.GLAZED_TERRACOTTA.blue().defaultBlockState();
	static final BlockState PORCH_BUCKET = Blocks.GLAZED_TERRACOTTA.orange().defaultBlockState();
	static final BlockState BACKYARD_GRILL = Blocks.GLAZED_TERRACOTTA.red().defaultBlockState();
	static final BlockState LAWN_STATUE = Blocks.GLAZED_TERRACOTTA.purple().defaultBlockState();
	static final BlockState PART = Blocks.BARRIER.defaultBlockState();
	static final BlockState LITTER = Blocks.LEAF_LITTER.defaultBlockState();
	static final BlockState AIR = Blocks.AIR.defaultBlockState();

	/** Footprints of the multi-block props (width along facing's right, height, depth behind), as MultiPartPropBlock/BigPropBlock. */
	static final Map<BlockState, int[]> SIZES = Map.of(
			SOFA, new int[] {2, 1, 1}, FRIDGE, new int[] {2, 3, 1}, TABLE, new int[] {2, 1, 1},
			BOXES, new int[] {2, 2, 2}, BATHTUB_P0, new int[] {2, 1, 1}, BATH_SINK_P0, new int[] {1, 2, 1});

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
			h = Level9Layout.trailLot(seed, s, lot) || Level9Sites.ruinLot(seed, s, lot)
					|| Level9Sites.abandonedLot(seed, s, lot) || Level9Highway.bridgeLot(seed, s, lot)
					|| Level9Highway.campLot(seed, s, lot) || Level9Places.on(seed, s, lot) ? NONE : build(seed, s, lot);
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
		long fseed = Level9Layout.hash(seed, sid * 8 + who, seg, 87);
		double sv = Level9Layout.unit(seed, sid * 8 + who, seg, 88);
		BlockState wallSiding = sv < 0.50 ? SIDING : sv < 0.75 ? SIDING_GRAY : SIDING_SAGE;
		double lv = Level9Layout.unit(seed, sid * 8 + who, seg, 90);
		Layout layout = lv < 0.32 ? Layout.STANDARD_BATH : lv < 0.62 ? Layout.L_OPEN : Layout.TWO_STORY;
		Builder b = new Builder(away(s), along(s), wallSiding);
		int u0 = 1, w = garage ? 11 : 13;
		boolean porchLit = Level9Layout.unit(seed, sid * 8 + lot, seg, 86) < 0.12;
		boolean hasBucket = Math.floorMod(fseed >>> 4, 10L) < 7;
		b.house(u0, w, roof, porchRoof, locked, porchLit, layout == Layout.TWO_STORY, hasBucket);
		if (garage) b.garage(12, 4);
		List<Room> rooms = b.rooms(u0, w, layout);
		switch (kind) {
			case FULL -> b.furnish(rooms, layout, fseed);
			case COLLECTION -> b.collection(rooms, fseed);
			case SHELL -> b.shell(rooms, fseed);
		}
		b.yard(kind, u0, w, fseed);
		return new House(floor, kind, roof, garage, porchRoof, locked, run, look, rooms, b.cells, b.masters);
	}

	/** Fills one lot's cells. */
	private static final class Builder {
		final BlockState[] cells = new BlockState[W * D * H];
		final Map<Integer, int[]> masters = new HashMap<>();
		final Direction away, along;
		final BlockState siding;
		final java.util.Set<Integer> reserved = new java.util.HashSet<>();

		Builder(Direction away, Direction along, BlockState siding) {
			this.away = away;
			this.along = along;
			this.siding = siding;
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

		void house(int u0, int w, Roof roof, boolean porchRoof, boolean locked, boolean porchLit,
				boolean twoStory, boolean hasBucket) {
			int u1 = u0 + w - 1, v1 = V0 + DEPTH - 1;
			int wallTop = twoStory ? 9 : 5;
			// foundation, 1F, optional 2F floor/walls & ceiling
			for (int u = u0; u <= u1; u++) {
				for (int v = V0; v <= v1; v++) {
					set(u, v, 0, FOUNDATION);
					boolean outer = u == u0 || u == u1 || v == V0 || v == v1;
					boolean inner = !outer && (u == u0 + 1 || u == u1 - 1 || v == V0 + 1 || v == v1 - 1);
					set(u, v, 1, outer ? siding : CARPET);
					for (int dy = 2; dy <= 4; dy++) set(u, v, dy, outer ? siding : inner ? WALLPAPER : AIR);
					if (twoStory) {
						set(u, v, 5, outer ? siding : CARPET);
						for (int dy = 6; dy <= 8; dy++) set(u, v, dy, outer ? siding : inner ? WALLPAPER : AIR);
						set(u, v, 9, outer ? siding : PLANKS);
					} else {
						set(u, v, 5, outer ? siding : PLANKS);
					}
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
			// windows: 1F (+ 2F if twoStory) front either side of door, sides and back; inner wall opens into niche
			for (int u : new int[] {u0 + 2, (u0 + u1) / 2 + 2, u1 - 2}) {
				if (Math.abs(u - du) >= 2) {
					window(u, V0, u, V0 + 1, 2);
					if (twoStory) window(u, V0, u, V0 + 1, 6);
				}
				window(u, v1, u, v1 - 1, 2);
				if (twoStory) window(u, v1, u, v1 - 1, 6);
			}
			for (int v = V0 + 3; v <= v1 - 3; v += 4) {
				window(u0, v, u0 + 1, v, 2);
				window(u1, v, u1 - 1, v, 2);
				if (twoStory) {
					window(u0, v, u0 + 1, v, 6);
					window(u1, v, u1 - 1, v, 6);
				}
			}
			if (twoStory) {
				// walkable interior stairs up the front-right wall u = iu1, v = V0 + 2 .. V0 + 5, facing away
				int su = u1 - 2;
				for (int step = 0; step < 4; step++) {
					int sv = V0 + 2 + step;
					reserve(su, sv);
					for (int dy = 2; dy <= 8; dy++) set(su, sv, dy, AIR);
					set(su, sv, 2 + step, STAIRS.setValue(StairBlock.FACING, away).setValue(StairBlock.HALF, Half.BOTTOM));
				}
				reserve(su, V0 + 6);
			}
			// porch: deck, step, mailbox, bucket, posts and roof, and its light by the door
			for (int u = u0; u <= u1; u++) {
				for (int v = PORCH_FROM; v < V0; v++) set(u, v, 1, PLANKS);
				set(u, PORCH_FROM - 1, 0, FOUNDATION);
			}
			set(du, PORCH_FROM - 1, 1, Level9Streets.CURB); // the step up
			for (int v = 0; v < PORCH_FROM - 1; v++) set(du, v, 0, Level9Streets.SIDEWALK); // the front walk
			int mailU = du + 2 <= u1 ? du + 2 : du - 2;
			set(mailU, 1, 1, MAILBOX.setValue(HorizontalDirectionalBlock.FACING, away.getOpposite()));
			if (hasBucket) set(u0 + 1, PORCH_FROM, 2, PORCH_BUCKET.setValue(HorizontalDirectionalBlock.FACING, away.getOpposite()));
			reserve(du, V0 + 2);
			reserve(du, V0 + 3); // keep b07 inside landing spot clear
			if (porchRoof) {
				for (int u : new int[] {u0, u1}) for (int dy = 2; dy <= 4; dy++) set(u, PORCH_FROM, dy, POST);
				for (int u = u0; u <= u1; u++) for (int v = PORCH_FROM; v < V0; v++) set(u, v, 5, SHINGLE_SLAB);
			}
			int lu = du + 1;
			set(lu, V0 - 1, 3, PORCH_LIGHT.setValue(LeverBlock.FACING, in.getOpposite()).setValue(LeverBlock.POWERED, porchLit));
			roof(u0, u1, V0, v1, roof, wallTop);
		}

		void window(int u, int v, int iu, int iv, int yBase) {
			set(u, v, yBase, WINDOW);
			set(u, v, yBase + 1, WINDOW);
			set(iu, iv, yBase, AIR);
			set(iu, iv, yBase + 1, AIR);
		}

		/** A gable roof of shingle stairs starting at {@code baseDy}, gable ends in siding. */
		void roof(int u0, int u1, int v0, int v1, Roof roof, int baseDy) {
			boolean side = roof == Roof.SIDE_GABLE;
			int lo = side ? v0 - 1 : u0 - 1, hi = side ? v1 + 1 : u1 + 1;
			int ro = side ? u0 - 1 : v0 - 1, rf = side ? u1 + 1 : v1 + 1;
			Direction up = side ? away : along;
			for (int k = 0; lo + k <= hi - k; k++) {
				int dy = baseDy + k, a = lo + k, b = hi - k;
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
				if (dy > baseDy) {
					for (int across = a + 1; across < b; across++) {
						put(side, side ? u0 : v0, across, dy, siding);
						put(side, side ? u1 : v1, across, dy, siding);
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
					for (int dy = 1; dy <= 4; dy++) set(u, v, dy, wall ? siding : AIR);
					set(u, v, 5, SHINGLE_SLAB);
				}
				if (u > gu0 && u < gu1) for (int dy = 1; dy <= 3; dy++) set(u, V0, dy, GARAGE_DOOR);
			}
		}

		/** Three floor plans: STANDARD_BATH (1F with enclosed bathroom), L_OPEN (open living-kitchen), TWO_STORY (1F + 2F). */
		List<Room> rooms(int u0, int w, Layout layout) {
			int iu0 = u0 + 2, iu1 = u0 + w - 3, iv0 = V0 + 2, iv1 = V0 + DEPTH - 3;
			int pv = iv0 + 4, mu = (iu0 + iu1) / 2;
			List<Room> rooms = new ArrayList<>();
			switch (layout) {
				case STANDARD_BATH -> {
					int bathWall = iu1 - 2; // bathroom = iu1-1..iu1 (2 wide), iv0..pv-1
					for (int u = iu0; u <= iu1; u++) for (int dy = 2; dy <= 4; dy++) set(u, pv, dy, WALLPAPER);
					for (int v = iv0; v < pv; v++) for (int dy = 2; dy <= 4; dy++) set(bathWall, v, dy, WALLPAPER);
					for (int v = pv + 1; v <= iv1; v++) for (int dy = 2; dy <= 4; dy++) set(mu, v, dy, WALLPAPER);
					doorCut(bathWall, pv - 2, 1);
					doorCut(iu0 + 1, pv, 1);
					doorCut(mu, pv + 2, 1);
					for (int u = bathWall + 1; u <= iu1; u++) for (int v = iv0; v < pv; v++) set(u, v, 1, TILE);
					for (int u = iu0; u < mu; u++) for (int v = pv + 1; v <= iv1; v++) set(u, v, 1, TILE);
					rooms.add(new Room("living", iu0, iv0, bathWall - 1, pv - 1, 1));
					rooms.add(new Room("bathroom", bathWall + 1, iv0, iu1, pv - 1, 1));
					rooms.add(new Room("kitchen", iu0, pv + 1, mu - 1, iv1, 1));
					rooms.add(new Room("bedroom", mu + 1, pv + 1, iu1, iv1, 1));
				}
				case L_OPEN -> {
					int divU = mu + 1; // left L-shape: living + open kitchen (u = iu0..mu), right: bathroom + bedroom
					for (int v = iv0; v <= iv1; v++) for (int dy = 2; dy <= 4; dy++) set(divU, v, dy, WALLPAPER);
					for (int u = divU + 1; u <= iu1; u++) for (int dy = 2; dy <= 4; dy++) set(u, pv, dy, WALLPAPER);
					doorCut(divU, iv0 + 1, 1);
					doorCut(divU, pv + 2, 1);
					for (int u = iu0; u <= mu; u++) for (int v = pv + 1; v <= iv1; v++) set(u, v, 1, TILE);
					for (int u = divU + 1; u <= iu1; u++) for (int v = iv0; v < pv; v++) set(u, v, 1, TILE);
					rooms.add(new Room("living", iu0, iv0, mu, pv - 1, 1));
					rooms.add(new Room("kitchen", iu0, pv, mu, iv1, 1));
					rooms.add(new Room("bathroom", divU + 1, iv0, iu1, pv - 1, 1));
					rooms.add(new Room("bedroom", divU + 1, pv + 1, iu1, iv1, 1));
				}
				case TWO_STORY -> {
					// Ground floor: living + stairs at u=iu1, kitchen (back-left), half_bath (back-right)
					for (int u = iu0; u <= iu1; u++) for (int dy = 2; dy <= 4; dy++) set(u, pv, dy, WALLPAPER);
					for (int v = pv + 1; v <= iv1; v++) for (int dy = 2; dy <= 4; dy++) set(mu, v, dy, WALLPAPER);
					doorCut(iu0 + 1, pv, 1);
					doorCut(mu + 1, pv, 1);
					for (int u = iu0; u < mu; u++) for (int v = pv + 1; v <= iv1; v++) set(u, v, 1, TILE);
					for (int u = mu + 1; u <= iu1; u++) for (int v = pv + 1; v <= iv1; v++) set(u, v, 1, TILE);
					rooms.add(new Room("living", iu0, iv0, iu1 - 1, pv - 1, 1));
					rooms.add(new Room("kitchen", iu0, pv + 1, mu - 1, iv1, 1));
					rooms.add(new Room("half_bath", mu + 1, pv + 1, iu1, iv1, 1));
					// 2nd floor (y0 = 5): master_bedroom (front), upstairs_bath (back-left), study (back-right), stairs landing (iu1, pv)
					for (int u = iu0; u <= iu1 - 2; u++) for (int dy = 6; dy <= 8; dy++) set(u, pv, dy, WALLPAPER);
					for (int v = pv + 1; v <= iv1; v++) for (int dy = 6; dy <= 8; dy++) set(mu, v, dy, WALLPAPER);
					doorCut(iu0 + 1, pv, 5);
					doorCut(iu1 - 2, pv, 5); // into master_bedroom near stair landing
					for (int u = iu0; u < mu; u++) for (int v = pv + 1; v <= iv1; v++) set(u, v, 5, TILE);
					rooms.add(new Room("master_bedroom", iu0, iv0, iu1 - 1, pv - 1, 5));
					rooms.add(new Room("upstairs_bath", iu0, pv + 1, mu - 1, iv1, 5));
					rooms.add(new Room("study", mu + 1, pv + 1, iu1, iv1, 5));
				}
			}
			for (Room r : rooms) set((r.u0() + r.u1()) / 2, (r.v0() + r.v1()) / 2, r.y0() + 3, CEILING_LIGHT);
			return rooms;
		}

		private void doorCut(int u, int v, int y0) {
			set(u, v, y0 + 1, AIR);
			set(u, v, y0 + 2, AIR);
			reserve(u, v - 1);
			reserve(u, v + 1);
			reserve(u - 1, v);
			reserve(u + 1, v);
		}

		/** Places a prop at its master cell (local), with its parts; false if any cell is taken or outside the room. */
		boolean prop(Room room, BlockState prop, int u, int v, Direction facing) {
			int[] size = SIZES.getOrDefault(prop, new int[] {1, 1, 1});
			int[] right = local(facing.getClockWise()), back = local(facing.getOpposite());
			int yBase = room.y0() + 1;
			List<int[]> at = new ArrayList<>();
			for (int dx = 0; dx < size[0]; dx++) {
				for (int dz = 0; dz < size[2]; dz++) {
					int cu = u + right[0] * dx + back[0] * dz, cv = v + right[1] * dx + back[1] * dz;
					if (cu < room.u0() || cu > room.u1() || cv < room.v0() || cv > room.v1()) return false;
					for (int dy = 0; dy < size[1]; dy++) {
						if (get(cu, cv, yBase + dy) != AIR) return false;
						at.add(new int[] {cu, cv, yBase + dy});
					}
				}
			}
			// keep doorways & stairs clear
			for (int[] c : at) if (doorway(c[0], c[1])) return false;
			BlockState secondPart = prop == BATHTUB_P0 ? BATHTUB_P1 : prop == BATH_SINK_P0 ? BATH_SINK_P1 : null;
			for (int i = 0; i < at.size(); i++) {
				int[] c = at.get(i);
				if (i == 0) {
					BlockState s = prop;
					if (s.hasProperty(HorizontalDirectionalBlock.FACING)) s = s.setValue(HorizontalDirectionalBlock.FACING, facing);
					set(c[0], c[1], c[2], s);
				} else if (secondPart != null) {
					set(c[0], c[1], c[2], secondPart.setValue(HorizontalDirectionalBlock.FACING, facing));
				} else {
					set(c[0], c[1], c[2], PART);
					masters.put(index(c[0], c[1], c[2]), new int[] {u, v, yBase});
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
			int fu = u + f[0], fv = v + f[1], yBase = room.y0() + 1;
			if (fu < room.u0() || fu > room.u1() || fv < room.v0() || fv > room.v1()) return false;
			if (get(u, v, yBase) != AIR || get(fu, fv, yBase) != AIR || doorway(u, v) || doorway(fu, fv)) return false;
			BlockState b = BED.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
			set(u, v, yBase, b.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
			set(fu, fv, yBase, b.setValue(BlockStateProperties.BED_PART, BedPart.FOOT));
			return true;
		}

		boolean one(Room room, BlockState s, int u, int v, Direction facing) {
			int yBase = room.y0() + 1;
			if (u < room.u0() || u > room.u1() || v < room.v0() || v > room.v1() || get(u, v, yBase) != AIR || doorway(u, v)) return false;
			set(u, v, yBase, s.hasProperty(HorizontalDirectionalBlock.FACING) ? s.setValue(HorizontalDirectionalBlock.FACING, facing) : s);
			return true;
		}

		/** Wikidot's furnished house: every room across all three floor plans hits richness & clear paths. */
		void furnish(List<Room> rooms, Layout layout, long seed) {
			Direction toStreet = away.getOpposite();
			for (Room r : rooms) {
				switch (r.name()) {
					case "living" -> {
						int mid = (r.u0() + r.u1()) / 2;
						for (int k = 0; k < 6; k++) if (one(r, TV, mid + ((k & 1) == 0 ? k / 2 + 1 : -(k + 1) / 2), r.v0(), away)) break;
						if (!row(r, SOFA, r.v1(), toStreet)) row(r, SOFA, r.v1() - 1, toStreet);
						if (!row(r, TABLE, r.v0() + 1, toStreet)) row(r, TABLE, r.v0() + 2, toStreet);
						one(r, CHAIR, r.u0(), r.v0() + 1, along);
						one(r, CHAIR, r.u1(), r.v0() + 1, along.getOpposite());
					}
					case "kitchen" -> {
						row(r, FRIDGE, r.v1(), toStreet);
						if (!one(r, STOVE_RANGE, r.u0(), r.v1(), toStreet)) one(r, STOVE_RANGE, r.u1(), r.v1(), toStreet);
						if (!one(r, KITCHEN_COUNTER, r.u1(), r.v1(), toStreet)) one(r, KITCHEN_COUNTER, r.u0(), r.v1(), toStreet);
						row(r, CUPBOARD, r.v1(), toStreet);
						if (!row(r, TABLE, r.v0() + 1, toStreet)) row(r, TABLE, r.v0(), toStreet);
						if (!one(r, CHAIR, r.u0(), r.v0(), away)) one(r, CHAIR, r.u1(), r.v0(), away);
					}
					case "bedroom", "master_bedroom" -> {
						if (!bed(r, r.u1(), r.v1(), away) && !bed(r, r.u0(), r.v1(), away)) {
							bed(r, (r.u0() + r.u1()) / 2, r.v1(), away);
						}
						if (!row(r, TABLE, r.v0(), away.getOpposite())) row(r, TABLE, r.v0() + 1, away.getOpposite());
						if (r.name().equals("master_bedroom") && !row(r, SOFA, r.v0() + 2, away)) row(r, BOXES, r.v0() + 1, away);
						if (!one(r, CHAIR, r.u0(), r.v0() + 1, toStreet)) one(r, CHAIR, r.u1(), r.v0() + 1, toStreet);
						if (r.name().equals("master_bedroom")) one(r, TV, r.u1(), r.v0(), away);
					}
					case "bathroom", "upstairs_bath" -> {
						if (!row(r, BATHTUB_P0, r.v0(), away)) row(r, BATHTUB_P0, r.v0() + 1, away);
						if (!row(r, BATH_SINK_P0, r.v1(), toStreet)) row(r, BATH_SINK_P0, r.v1() - 1, toStreet);
						if (!one(r, TOILET, r.u1(), r.v1(), toStreet)) one(r, TOILET, r.u0(), r.v1(), toStreet);
						if (!one(r, PORCH_BUCKET, r.u0(), r.v1(), toStreet)) one(r, PORCH_BUCKET, r.u1(), r.v0() + 1, away.getOpposite());
					}
					case "half_bath" -> {
						row(r, BATH_SINK_P0, r.v1(), toStreet);
						if (!one(r, TOILET, r.u1(), r.v1(), toStreet)) one(r, TOILET, r.u0(), r.v1(), toStreet);
						if (!row(r, TABLE, r.v0(), away) && !row(r, TABLE, r.v0() + 1, away)) {
							if (!row(r, BOXES, r.v0(), away)) row(r, BOXES, r.v0() + 1, away);
						}
					}
					case "study" -> {
						if (!row(r, TABLE, r.v0(), away.getOpposite())) row(r, TABLE, r.v0() + 1, away.getOpposite());
						if (!row(r, BOXES, r.v1() - 1, toStreet)) row(r, SOFA, r.v1(), toStreet);
						if (!one(r, CHAIR, r.u0(), r.v0() + 1, toStreet)) one(r, CHAIR, r.u1(), r.v0(), toStreet);
						set(r.u1(), r.v1(), r.y0() + 2, ((seed & 1) == 0 ? OLD_PHOTO_FRAME : STOPPED_CLOCK)
								.setValue(HorizontalDirectionalBlock.FACING, toStreet));
					}
				}
			}
		}

		/** Fandom's collection house: 6 distinct obsessive hoarding themes in living room; rest stripped. */
		void collection(List<Room> rooms, long seed) {
			Room living = rooms.get(0);
			int theme = (int) Math.floorMod(seed, 6L);
			Direction chairDir = (seed & 8) == 0 ? away : along;
			for (int u = living.u0(); u <= living.u1(); u++) {
				for (int v = living.v0(); v <= living.v1(); v++) {
					if (doorway(u, v)) continue;
					switch (theme) {
						case 0 -> { // Stacked dead TVs
							if (((u + v) & 3) == 0) continue;
							int tall = 1 + (int) Math.floorMod(seed >>> ((u * 7 + v) & 31), 3L);
							for (int dy = 0; dy < tall; dy++) set(u, v, living.y0() + 1 + dy, TV.setValue(HorizontalDirectionalBlock.FACING, away.getOpposite()));
						}
						case 1 -> { // Cult-like rows of wooden chairs facing one corner
							if (u == living.u0() + 1) continue;
							set(u, v, living.y0() + 1, CHAIR.setValue(HorizontalDirectionalBlock.FACING, chairDir));
						}
						case 2 -> { // Packing crates, archive cupboards & dark glass piles
							if (((u + v) & 2) == 0 && (u != living.u1() || v != living.v1())) continue;
							if (((u ^ v) & 1) == 0) {
								prop(living, BOXES, u, v, away.getOpposite());
							} else {
								int h = 1 + (int) Math.floorMod(seed >>> ((u * 5 + v * 3) & 31), 2L);
								for (int dy = 0; dy < h; dy++) {
									set(u, v, living.y0() + 1 + dy, dy == 0
											? CUPBOARD.setValue(HorizontalDirectionalBlock.FACING, away.getOpposite())
											: Blocks.TINTED_GLASS.defaultBlockState());
								}
							}
						}
						case 3 -> { // Wall-to-wall faded monochrome portrait frames (solid walls only) + lone chair facing wall
							if (!placeGalleryOnWall(living, OLD_PHOTO_FRAME, u, v)
									&& u == (living.u0() + living.u1()) / 2 && v == (living.v0() + living.v1()) / 2) {
								set(u, v, living.y0() + 1, CHAIR.setValue(HorizontalDirectionalBlock.FACING, away));
							}
						}
						case 4 -> { // Tables/counters packed with formalin eye specimen jars
							if (((u + v) & 2) == 0) continue;
							set(u, v, living.y0() + 1, KITCHEN_COUNTER.setValue(HorizontalDirectionalBlock.FACING, away.getOpposite()));
							set(u, v, living.y0() + 2, SPECIMEN_JAR.setValue(HorizontalDirectionalBlock.FACING, away.getOpposite()));
						}
						default -> { // Walls covered in clocks stopped at midnight (solid walls only) + lone altar
							if (!placeGalleryOnWall(living, STOPPED_CLOCK, u, v)
									&& u == (living.u0() + living.u1()) / 2 && v == (living.v0() + living.v1()) / 2) {
								set(u, v, living.y0() + 1, KITCHEN_COUNTER.setValue(HorizontalDirectionalBlock.FACING, away.getOpposite()));
								set(u, v, living.y0() + 2, SPECIMEN_JAR.setValue(HorizontalDirectionalBlock.FACING, away.getOpposite()));
							}
						}
					}
				}
			}
			shell(rooms.subList(1, rooms.size()), seed);
		}

		private boolean placeGalleryOnWall(Room room, BlockState prop, int u, int v) {
			Direction wallFace = v == room.v0() ? away : v == room.v1() ? away.getOpposite()
					: u == room.u0() ? along : u == room.u1() ? along.getOpposite() : null;
			if (wallFace == null) return false;
			int wu = u == room.u0() ? u - 1 : u == room.u1() ? u + 1 : u;
			int wv = v == room.v0() ? v - 1 : v == room.v1() ? v + 1 : v;
			for (int dy : new int[] {2, 3}) {
				if (dy == 3 && ((u + v) & 1) != 0) continue;
				int y = room.y0() + dy;
				BlockState backing = get(wu, wv, y);
				if ((backing == WALLPAPER || backing == SIDING || backing == SIDING_GRAY || backing == SIDING_SAGE)
						&& get(u, v, y) == AIR) {
					set(u, v, y, prop.setValue(HorizontalDirectionalBlock.FACING, wallFace));
				}
			}
			return true;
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
						if (get(u, v, r.y0() + 1) == AIR && Math.floorMod((u * 31 + v * 17) ^ (int) seed, 7) == 0) {
							set(u, v, r.y0() + 1, LITTER);
						}
					}
				}
				i++;
			}
		}

		/** The back yard: optional perimeter fence with rear gate, dead leaves, lawn statue, plus patio furniture & kettle grill behind FULL houses. */
		void yard(Kind kind, int u0, int w, long seed) {
			int u1 = u0 + w - 1, v0 = V0 + DEPTH, gateU = (u0 + u1) / 2;
			if (Math.floorMod(seed >>> 12, 10L) < 7) {
				for (int u = u0; u <= u1; u++) {
					for (int v = v0; v < D; v++) {
						if (!isYardFence(u, v, u0, u1, v0, gateU)) continue;
						boolean[] dirs = new boolean[4];
						if (isYardFence(u + 1, v, u0, u1, v0, gateU)) dirs[along.get2DDataValue()] = true;
						if (isYardFence(u - 1, v, u0, u1, v0, gateU)) dirs[along.getOpposite().get2DDataValue()] = true;
						if (isYardFence(u, v + 1, u0, u1, v0, gateU)) dirs[away.get2DDataValue()] = true;
						if (v == v0 || isYardFence(u, v - 1, u0, u1, v0, gateU)) dirs[away.getOpposite().get2DDataValue()] = true;
						set(u, v, 1, Level9Places.connectFence(POST,
								dirs[Direction.NORTH.get2DDataValue()], dirs[Direction.SOUTH.get2DDataValue()],
								dirs[Direction.EAST.get2DDataValue()], dirs[Direction.WEST.get2DDataValue()]));
					}
				}
			}
			for (int u = u0 + 1; u <= u1 - 1; u++) {
				for (int v = v0 + 1; v <= D - 2; v++) {
					if (Math.floorMod((u * 29 + v * 19) ^ (int) seed, 11) == 0) set(u, v, 1, LITTER);
				}
			}
			// weathered concrete lawn statue (~22% of lots): either on front lawn edge or backyard corner
			if (Math.floorMod(seed >>> 16, 9L) < 2) {
				int su = u0 + 1, sv = Math.floorMod(seed >>> 20, 2L) == 0 ? 1 : v0 + 2;
				BlockState cur = get(su, sv, 1);
				if (Math.abs(su - Level9Layout.DOOR_U) >= 2 && (cur == null || cur == AIR || cur == LITTER)) {
					set(su, sv, 1, LAWN_STATUE.setValue(HorizontalDirectionalBlock.FACING, away.getOpposite()));
				}
			}
			if (kind != Kind.FULL) return;
			Room yard = new Room("yard", u0 + 1, V0 + DEPTH + 1, u0 + w - 2, D - 2);
			int mu = (yard.u0() + yard.u1()) / 2, mv = (yard.v0() + yard.v1()) / 2;
			set(mu, mv, 1, TABLE.setValue(HorizontalDirectionalBlock.FACING, away));
			set(mu + local(away.getClockWise())[0], mv + local(away.getClockWise())[1], 1, PART);
			masters.put(index(mu + local(away.getClockWise())[0], mv + local(away.getClockWise())[1], 1), new int[] {mu, mv, 1});
			set(mu, mv - 1, 1, CHAIR.setValue(HorizontalDirectionalBlock.FACING, away));
			set(mu, mv + 1, 1, CHAIR.setValue(HorizontalDirectionalBlock.FACING, away.getOpposite()));
			int gu = yard.u0() + 1, gv = yard.v0() + 1;
			BlockState gc = get(gu, gv, 1);
			if (gc == null || gc == AIR || gc == LITTER) {
				set(gu, gv, 1, BACKYARD_GRILL.setValue(HorizontalDirectionalBlock.FACING, away.getOpposite()));
			}
		}

		private static boolean isYardFence(int u, int v, int u0, int u1, int v0, int gateU) {
			if (v < v0 || v >= D || u < u0 || u > u1) return false;
			if (v == D - 1) return u != gateU && u != gateU + 1;
			return u == u0 || u == u1;
		}
	}

	/** The stand-ins of a slab half, so the guard can read it. */
	static boolean isSlab(BlockState s) {
		return s.hasProperty(SlabBlock.TYPE) && s.getValue(SlabBlock.TYPE) == SlabType.BOTTOM;
	}
}
