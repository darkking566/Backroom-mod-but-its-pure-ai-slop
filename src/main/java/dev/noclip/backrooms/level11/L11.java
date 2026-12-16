package dev.noclip.backrooms.level11;

/**
 * The words Level 11's plan writes the city in (docs/5-樓層/018-Level11-無盡城市.md): one int per block, so the plan stays
 * pure (no registry, unit-testable) and fast. Low 10 bits: what it is (a {@link Mat} below {@link #PROP_BASE}, or a prop,
 * {@link Level11Props}, from it up); then facing (2 bits: north, east, south, west), tint (4 bits, the 16 paint and fabric
 * colours), and the upper-half bit (a door's top, a stair or slab turned over). {@link Level11Blocks} turns a code into
 * its block state.
 */
public final class L11 {
	public static final int AIR = 0;
	/** Props are numbered from here: code {@code PROP_BASE + i} is {@link Level11Props#all()}{@code .get(i)}. */
	public static final int PROP_BASE = 512;
	public static final int NORTH = 0, EAST = 1, SOUTH = 2, WEST = 3;
	private static final int FACE_SHIFT = 10, TINT_SHIFT = 12, TOP_BIT = 1 << 16;

	private L11() {
	}

	/** What a Level 11 block is made of. Order is the save-independent code; append only. */
	public enum Mat {
		AIR(Shape.AIR),
		// ground and streets
		BEDROCK(Shape.CUBE), FOUNDATION(Shape.CUBE), ASPHALT(Shape.CUBE), ASPHALT_CRACKED(Shape.CUBE), LANE_WHITE(Shape.FACING),
		LANE_YELLOW(Shape.FACING), CROSSWALK(Shape.FACING), ROAD_MARK(Shape.FACING), SIDEWALK(Shape.CUBE), CURB(Shape.CUBE),
		PAVERS(Shape.CUBE), GRASS(Shape.CUBE), DEAD_GRASS(Shape.CUBE), SOIL(Shape.CUBE), GRAVEL(Shape.CUBE),
		CANAL_STONE(Shape.CUBE), WATER(Shape.WATER), TREE_LOG(Shape.PILLAR), LEAVES(Shape.LEAVES), DEAD_LEAVES(Shape.LEAVES),
		SHRUB(Shape.PLANT), DRY_SHRUB(Shape.PLANT), TALL_GRASS(Shape.PLANT),
		// facades
		CONCRETE(Shape.CUBE), CONCRETE_DARK(Shape.CUBE), CONCRETE_RAW(Shape.CUBE), CLIFF(Shape.CUBE), MIRROR(Shape.CUBE),
		CURTAIN_BLUE(Shape.GLASS), CURTAIN_GREEN(Shape.GLASS), CURTAIN_GREY(Shape.GLASS), WINDOW(Shape.GLASS), WINDOW_OLD(Shape.GLASS),
		SPANDREL(Shape.CUBE), MULLION(Shape.CUBE), BRICK_RED(Shape.CUBE), BRICK_BROWN(Shape.CUBE), BRICK_RAW(Shape.CUBE),
		STONE_BEIGE(Shape.CUBE), STONE_GREY(Shape.CUBE), STUCCO(Shape.CUBE), PANEL_GREY(Shape.CUBE), PANEL_COLOUR(Shape.TINTED),
		TILE_TAN(Shape.CUBE), TILE_WHITE(Shape.CUBE), METAL_PANEL(Shape.CUBE), CORNICE(Shape.CUBE), AWNING(Shape.TINTED),
		STOREFRONT(Shape.GLASS), SHUTTER(Shape.CUBE), PARAPET(Shape.CUBE),
		// inside
		SLAB_CONCRETE(Shape.CUBE), CARPET(Shape.TINTED), FLOOR_TILE(Shape.CUBE), FLOOR_WOOD(Shape.CUBE), FLOOR_VINYL(Shape.CUBE),
		FLOOR_DARK_WOOD(Shape.CUBE), FLOOR_TERRAZZO(Shape.CUBE), DRYWALL(Shape.TINTED), WALL_TILE(Shape.CUBE), WALL_WOOD(Shape.CUBE),
		WALLPAPER(Shape.TINTED), CEILING_TILE(Shape.CUBE), CEILING_RAW(Shape.CUBE), CORE_WALL(Shape.CUBE), PARTITION_GLASS(Shape.GLASS),
		COLUMN(Shape.PILLAR), STAIRS_CONCRETE(Shape.STAIRS), STAIR_LANDING(Shape.CUBE), RAILING(Shape.RAIL),
		DOOR_OFFICE(Shape.DOOR), DOOR_APARTMENT(Shape.DOOR), DOOR_FIRE(Shape.DOOR), DOOR_GLASS(Shape.DOOR),
		ELEVATOR_DOOR(Shape.FACING), ELEVATOR_PANEL(Shape.FACING), SHAFT(Shape.CUBE),
		LIGHT_PANEL(Shape.LIGHT), LIGHT_TUBE_DARK(Shape.CUBE),
		// streets' furniture
		STREET_LAMP_POLE(Shape.RAIL), STREET_LAMP_HEAD(Shape.LIGHT), TRAFFIC_POLE(Shape.RAIL), TRAFFIC_LIGHT(Shape.FACING),
		BOLLARD(Shape.RAIL), FENCE_METAL(Shape.RAIL), SCAFFOLD(Shape.RAIL), RAIL_TRACK(Shape.FACING), ROOF_GRAVEL(Shape.CUBE),
		ROOF_TAR(Shape.CUBE), WATER_TANK(Shape.CUBE), AC_UNIT(Shape.FACING), VENT(Shape.CUBE), MANHOLE(Shape.CUBE),
		NEON(Shape.LIGHT), BILLBOARD(Shape.FACING), PLASTER_OLD(Shape.CUBE), COBBLE(Shape.CUBE), DEAD_LOG(Shape.PILLAR),
		UNRENDERED(Shape.CUBE), LADDER(Shape.FACING), SAND(Shape.CUBE),
		/** A ceiling panel that only looks lit (most of them: real light from every one would be too slow). */
		LIGHT_PANEL_GLOW(Shape.LIGHT),
		/** Two blocks long (core/LongBedBlock): the code's top bit marks the foot. */
		BED_DOUBLE(Shape.BED), BED_SINGLE(Shape.BED), BED_HOTEL(Shape.BED), BED_HOSPITAL(Shape.BED),
		/** An organization's headquarters door (headquarters/OutpostDoorBlock): the tint picks Level11Bases.DOOR_ORGS, the top bit the upper half. */
		OUTPOST_DOOR(Shape.OUTPOST),
		/** Things on the street that are ways out when used (Level11ExitBlock; the key: Level11Exits.clickKey). */
		EXIT_BUTTON(Shape.EXIT), EXIT_ARCADE(Shape.EXIT), EXIT_POSTER(Shape.EXIT), EXIT_SIGN(Shape.EXIT), EXIT_TIMETABLE(Shape.EXIT),
		EXIT_VALVE(Shape.EXIT), EXIT_BUS(Shape.EXIT),
		/** B21 & B25: changing billboards, pushable multi-block cars (tint = part 0..11), and W10's painting. */
		BILLBOARD_ALT(Shape.FACING), BILLBOARD_GLITCH(Shape.FACING), CAR_SEDAN(Shape.CAR), CAR_TAXI(Shape.CAR), CAR_VAN(Shape.CAR),
		PAINTING_1790(Shape.FACING),
		/** 2026-12-16 scene rebuild: the small-tile cladding of the dead city's slim residential towers (tint = colour). */
		FACADE_TILE(Shape.TINTED);

		public final Shape shape;

		Mat(Shape shape) {
			this.shape = shape;
		}

		public int code() {
			return ordinal();
		}
	}

	/** How a {@link Mat} becomes a block (see {@link Level11Blocks}). */
	public enum Shape {
		AIR, CUBE, TINTED, PILLAR, GLASS, LEAVES, PLANT, WATER, STAIRS, RAIL, DOOR, FACING, LIGHT, BED, OUTPOST, EXIT, CAR
	}

	public static int of(Mat mat) {
		return mat.ordinal();
	}

	public static int of(Mat mat, int facing) {
		return mat.ordinal() | (facing & 3) << FACE_SHIFT;
	}

	public static int of(Mat mat, int facing, int tint) {
		return mat.ordinal() | (facing & 3) << FACE_SHIFT | (tint & 15) << TINT_SHIFT;
	}

	public static int tinted(Mat mat, int tint) {
		return mat.ordinal() | (tint & 15) << TINT_SHIFT;
	}

	public static int prop(int index, int facing, int tint) {
		return PROP_BASE + index | (facing & 3) << FACE_SHIFT | (tint & 15) << TINT_SHIFT;
	}

	public static int top(int code) {
		return code | TOP_BIT;
	}

	public static int kind(int code) {
		return code & 1023;
	}

	public static boolean isProp(int code) {
		return kind(code) >= PROP_BASE;
	}

	public static Mat mat(int code) {
		return Mat.values()[kind(code)];
	}

	public static int facing(int code) {
		return code >>> FACE_SHIFT & 3;
	}

	public static int tint(int code) {
		return code >>> TINT_SHIFT & 15;
	}

	public static boolean isTop(int code) {
		return (code & TOP_BIT) != 0;
	}

	/** Turns a facing a quarter clockwise {@code turns} times. */
	public static int turn(int facing, int turns) {
		return (facing + turns) & 3;
	}

	public static int opposite(int facing) {
		return (facing + 2) & 3;
	}

	public static int dx(int facing) {
		return facing == EAST ? 1 : facing == WEST ? -1 : 0;
	}

	public static int dz(int facing) {
		return facing == SOUTH ? 1 : facing == NORTH ? -1 : 0;
	}

	/** Where a plan writes its blocks: a chunk's sections, a test's box, a single column. */
	public interface Sink {
		/** Writes a block; outside the sink's box it is dropped. {@link #AIR} is skipped (sinks start empty). */
		void set(int x, int y, int z, int code);

		/** Explicitly clears a previously written block back to {@link #AIR} (for late room/underground carving). */
		default void clear(int x, int y, int z) {
		}

		int minX();

		int minZ();

		int maxX();

		int maxZ();

		/** Whether anything in {@code [x0,x1]×[z0,z1]} lies inside this sink (to skip whole buildings). */
		default boolean touches(int x0, int z0, int x1, int z1) {
			return x1 >= minX() && x0 <= maxX() && z1 >= minZ() && z0 <= maxZ();
		}
	}
}
