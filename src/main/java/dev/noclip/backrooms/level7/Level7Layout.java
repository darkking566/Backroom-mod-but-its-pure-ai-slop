package dev.noclip.backrooms.level7;

import java.util.EnumSet;
import net.minecraft.core.Direction;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Level 7 ("Thalassophobia", docs/5-樓層/014-Level7-深海恐懼症.md) height bands and B02 skeleton terrain.
 * <ul>
 *   <li>Water fills {@code y <= 127}; the sea surface is the plane {@code y = 128}.</li>
 *   <li>Daylight {@code 96..127}, twilight {@code 56..95}, midnight {@code 24..55}, abyss {@code 0..23}.</li>
 *   <li>Start region {@code (0, 0)}: the entrance house sits on a concrete ceiling fragment ({@code y = 133}),
 *       above the shallow shelf that tops the tall seamount (Wikidot: it lies almost right below the entrance room);
 *       past the shelf the seabed drops near-vertically into the deep (Fandom).</li>
 * </ul>
 */
public final class Level7Layout {
	public static final int MIN_Y = 0;
	public static final int HEIGHT = 192;
	public static final int MAX_Y = MIN_Y + HEIGHT - 1;
	public static final int REGION_SIZE = 160;

	/** Top water block; the surface plane is {@code SEA_TOP + 1}. */
	public static final int SEA_TOP = 127;
	public static final int SURFACE_Y = SEA_TOP + 1;
	public static final int DAYLIGHT_MIN_Y = 96;
	public static final int TWILIGHT_MIN_Y = 56;
	public static final int MIDNIGHT_MIN_Y = 24;

	/** Entrance house in region (0, 0): 9x9 footprint, floor block (= ceiling slab) at y = 133. */
	public static final int HOUSE_CENTER = 80;
	public static final int HOUSE_MIN = HOUSE_CENTER - 4;
	public static final int HOUSE_MAX = HOUSE_CENTER + 4;
	public static final int SLAB_Y = 133;
	public static final int HOUSE_ROOF_Y = SLAB_Y + 4;
	/** Front door in the south wall; the porch hole right outside drops straight to the sea. */
	public static final int DOOR_X = HOUSE_CENTER;
	public static final int DOOR_Z = HOUSE_MAX;
	public static final int PORCH_MIN_Z = HOUSE_MAX + 1;
	public static final int PORCH_MAX_Z = HOUSE_MAX + 2;
	/**
	 * B07 rope ladder: hangs from the threshold one block east of the door, down to the shelf, so the plunge column
	 * straight out of the door stays clear and the climb back ends right beside the doorway.
	 */
	public static final int LADDER_X = DOOR_X + 1;
	public static final int LADDER_Z = PORCH_MIN_Z;

	static final int SHELF_TOP = 123;
	static final int SHELF_RADIUS = 30;
	static final int CLIFF_WIDTH = 6;
	static final int SLAB_RADIUS = 20;

	public enum Band { SKY, DAYLIGHT, TWILIGHT, MIDNIGHT, ABYSS }

	/** Furniture and props the generator lays out (block-model pieces, props.BigPropBlock), with their footprint. */
	public enum Piece {
		HOUSE_BOOKCASE(2, 1, 2), COFFEE_TABLE(2, 1, 1), HOUSE_CHAIR(1, 1, 1), FLUORESCENT_LAMP(1, 1, 1),
		// B09 metal cabin: its shell blocks, then its pieces
		HULL_PLATE(1, 1, 1), RIVET_WALL(1, 1, 1), HULL_GRATE(1, 1, 1),
		METAL_BUNK_BED(1, 2, 1), FOLDING_CHAIR(1, 1, 1), CABIN_BOOKSHELF(2, 1, 2), RICKETY_STAIRS(1, 1, 1),
		HULL_HATCH(1, 1, 1), BROKEN_LAMP(1, 1, 1);

		public final int width;
		public final int depth;
		public final int height;

		Piece(int width, int depth, int height) {
			this.width = width;
			this.depth = depth;
			this.height = height;
		}

		public int cells() {
			return width * depth * height;
		}
	}

	/**
	 * B09 sealed metal cabin (Fandom, the main way in): one only, fixed on the surface about 40 blocks east of the
	 * house. 7 x 5 footprint; floor at the sea top, an ice-cold knee-deep pool inside, three blocks of headroom, a
	 * roof hatch reached by a rickety two-step stair. Arrivals from other levels land on its stair landing.
	 */
	public static final int CABIN_MIN_X = HOUSE_CENTER + 37;
	public static final int CABIN_MAX_X = CABIN_MIN_X + 6;
	public static final int CABIN_MIN_Z = HOUSE_CENTER - 2;
	public static final int CABIN_MAX_Z = HOUSE_CENTER + 2;
	public static final int CABIN_FLOOR_Y = SEA_TOP;
	public static final int CABIN_ROOF_Y = CABIN_FLOOR_Y + 4;
	/** The rusted skirt hangs this far into the sea, so the cabin reads as a floating hull. */
	public static final int CABIN_SKIRT_Y = CABIN_FLOOR_Y - 2;
	public static final int HATCH_X = CABIN_MAX_X - 1;
	public static final int HATCH_Z = CABIN_MAX_Z - 1;

	public static final java.util.List<Placed> CABIN_PIECES = java.util.List.of(
			new Placed(Piece.METAL_BUNK_BED, CABIN_MIN_X + 1, CABIN_FLOOR_Y + 1, CABIN_MIN_Z + 1, Direction.NORTH),
			new Placed(Piece.FOLDING_CHAIR, CABIN_MIN_X + 2, CABIN_FLOOR_Y + 1, CABIN_MAX_Z - 1, Direction.NORTH),
			new Placed(Piece.CABIN_BOOKSHELF, CABIN_MAX_X - 1, CABIN_FLOOR_Y + 1, CABIN_MIN_Z + 2, Direction.WEST),
			new Placed(Piece.RICKETY_STAIRS, HATCH_X - 1, CABIN_FLOOR_Y + 1, HATCH_Z, Direction.EAST),
			new Placed(Piece.HULL_PLATE, HATCH_X, CABIN_FLOOR_Y + 1, HATCH_Z, Direction.NORTH),
			new Placed(Piece.RICKETY_STAIRS, HATCH_X, CABIN_FLOOR_Y + 2, HATCH_Z, Direction.EAST),
			new Placed(Piece.HULL_HATCH, HATCH_X, CABIN_ROOF_Y, HATCH_Z, Direction.WEST),
			new Placed(Piece.BROKEN_LAMP, CABIN_MIN_X + 3, CABIN_ROOF_Y - 1, HOUSE_CENTER, Direction.NORTH));

	/** Where people arriving from other levels appear: on the top stair, under the hatch. */
	public static double[] cabinArrival() {
		return new double[] {HATCH_X + 0.5, CABIN_FLOOR_Y + 3, HATCH_Z + 0.5};
	}

	static boolean inCabin(int lx, int lz) {
		return lx >= CABIN_MIN_X && lx <= CABIN_MAX_X && lz >= CABIN_MIN_Z && lz <= CABIN_MAX_Z;
	}

	/** A piece laid out with its part 0 at (x, y, z) in region-local x/z and world y. */
	public record Placed(Piece piece, int x, int y, int z, Direction facing) {
	}

	/**
	 * B08 entrance house (Wikidot + Fandom): the bookcase of solid paper books on the left wall as you come in, the
	 * coffee table and its chair, and the flickering tube in the middle of the ceiling. The arrival spot and the
	 * walk from it to the door stay clear.
	 */
	public static final java.util.List<Placed> HOUSE_PIECES = java.util.List.of(
			new Placed(Piece.HOUSE_BOOKCASE, HOUSE_MIN + 1, SLAB_Y + 1, HOUSE_CENTER - 1, Direction.EAST),
			new Placed(Piece.COFFEE_TABLE, HOUSE_CENTER + 1, SLAB_Y + 1, HOUSE_CENTER, Direction.NORTH),
			new Placed(Piece.HOUSE_CHAIR, HOUSE_CENTER + 1, SLAB_Y + 1, HOUSE_CENTER + 1, Direction.NORTH),
			new Placed(Piece.FLUORESCENT_LAMP, HOUSE_CENTER, HOUSE_ROOF_Y - 1, HOUSE_CENTER, Direction.NORTH));

	/** The 16 regular spaces of docs/5-樓層/014-Level7-深海恐懼症（結構與地標）.md, in its numbering. */
	public enum SpaceId {
		ENTRANCE_HOUSE(true), METAL_CABIN(true), ROCK_ISLAND(false), FORTRESS_OF_SUBMISSION(true),
		GRAVITY_WATER_WALLS(false), GRAVITY_SEAM(false), SURFACE_EXIT_LANDMARKS(false),
		START_SHELF_AND_CLIFF(false), LEVEL9_RING(false), DRIFT_WRECKAGE(false),
		JAWED_SKELETONS(false), BITTEN_FISH_BONES(false), UNDERWATER_EXIT_OBJECTS(false),
		SEAMOUNT_LEVEL8_CAVE(false), MIDNIGHT_BONE_FIELD(false), ABYSS_TAR_AND_FALSE_FLOOR(false);

		/** Indoor spaces are audited as rooms (distinct blocks, 3D props, nothing floating); outdoor ones by relief. */
		public final boolean indoor;

		SpaceId(boolean indoor) {
			this.indoor = indoor;
		}
	}

	/**
	 * Spaces a batch has finished, so Level7RichnessGuardTest holds them to the anti-bareness rules. A batch adds its
	 * space here together with its bounds in {@link #spaceBounds} and its prop count in {@link #propGroups}.
		 */
	public static Set<SpaceId> implementedSpaces() {
		return EnumSet.of(SpaceId.ENTRANCE_HOUSE, SpaceId.METAL_CABIN);
	}

	/** Room box {minX, maxX, minY, maxY, minZ, maxZ} in world coordinates, or null before the space exists. */
	public static int @Nullable [] spaceBounds(SpaceId space) {
		return switch (space) {
			case ENTRANCE_HOUSE -> new int[] {HOUSE_MIN, HOUSE_MAX, SLAB_Y, HOUSE_ROOF_Y, HOUSE_MIN, HOUSE_MAX};
			case METAL_CABIN -> new int[] {CABIN_MIN_X, CABIN_MAX_X, CABIN_FLOOR_Y, CABIN_ROOF_Y, CABIN_MIN_Z, CABIN_MAX_Z};
			default -> null;
		};
	}

	/** Groups of real-size multi-block or 3D props in the space (rule 4 wants at least 3). */
	public static int propGroups(SpaceId space) {
		return switch (space) {
			case ENTRANCE_HOUSE -> HOUSE_PIECES.size();
			// bunk bed, folding chair, bookshelf, the stair with its hatch
			case METAL_CABIN -> 4;
			default -> 0;
		};
	}

	private Level7Layout() {
	}

	public static Band bandAt(int y) {
		if (y > SEA_TOP) return Band.SKY;
		if (y >= DAYLIGHT_MIN_Y) return Band.DAYLIGHT;
		if (y >= TWILIGHT_MIN_Y) return Band.TWILIGHT;
		if (y >= MIDNIGHT_MIN_Y) return Band.MIDNIGHT;
		return Band.ABYSS;
	}

	public static int regionCoord(int worldCoord) {
		return Math.floorDiv(worldCoord, REGION_SIZE);
	}

	public static int localCoord(int worldCoord) {
		return Math.floorMod(worldCoord, REGION_SIZE);
	}

	static boolean isStartRegion(int x, int z) {
		return regionCoord(x) == 0 && regionCoord(z) == 0;
	}

	/** Where an arriving player stands: inside the entrance house, a step back from the door. */
	public static double[] arrival() {
		return new double[] {HOUSE_CENTER + 0.5, SLAB_Y + 1, HOUSE_CENTER + 0.5};
	}

	/** Top solid block of the seabed column at (x, z). */
	public static int seabedY(long seed, int x, int z) {
		int deep = deepFloorY(seed, x, z);
		if (!isStartRegion(x, z)) return deep;
		double dx = localCoord(x) - HOUSE_CENTER;
		double dz = localCoord(z) - HOUSE_CENTER;
		double d = Math.hypot(dx, dz);
		double angle = Math.atan2(dz, dx);
		double phase = ((seed >>> 8) & 0xFFFFL) / 65535.0 * Math.PI * 2.0;
		double radius = SHELF_RADIUS + 4.0 * Math.sin(3 * angle + phase) + 2.0 * Math.cos(5 * angle - phase);
		int shelf = SHELF_TOP + (int) Math.round(1.4 * Math.sin(x * 0.31 + phase) + 1.1 * Math.cos(z * 0.27 - phase));
		if (d <= radius) return shelf;
		if (d >= radius + CLIFF_WIDTH) return deep;
		double t = (d - radius) / CLIFF_WIDTH;
		return (int) Math.round(shelf + (deep - shelf) * t * t * (3.0 - 2.0 * t));
	}

	/** Undulating abyss floor everywhere outside the start shelf: never flat (tar ridges and troughs). */
	static int deepFloorY(long seed, int x, int z) {
		double pa = (seed & 0xFFFFL) / 65535.0 * Math.PI * 2.0;
		double pb = ((seed >>> 16) & 0xFFFFL) / 65535.0 * Math.PI * 2.0;
		// Two short diagonal ripples (about 8-12 blocks) keep every 16x16 patch rough; long waves make the ridges.
		double h = 12.0
				+ Math.sin(x * 0.043 + pa) * 3.0
				+ Math.cos(z * 0.051 + pb) * 3.0
				+ Math.sin((x + z) * 0.13 + pb) * 2.0
				+ Math.sin(x * 0.61 + z * 0.47 + pa) * 2.0
				+ Math.cos(x * 0.43 - z * 0.67 + pb) * 1.8;
		return (int) Math.round(Math.clamp(h, 2.0, 23.0));
	}

	/** The irregular concrete ceiling fragment the entrance house sits on. */
	static boolean inCeilingSlab(long seed, int x, int z) {
		if (!isStartRegion(x, z)) return false;
		double dx = localCoord(x) - HOUSE_CENTER;
		double dz = localCoord(z) - HOUSE_CENTER;
		double angle = Math.atan2(dz, dx);
		double phase = ((seed >>> 24) & 0xFFFFL) / 65535.0 * Math.PI * 2.0;
		double radius = SLAB_RADIUS + 3.0 * Math.sin(4 * angle + phase) + 1.5 * Math.cos(7 * angle);
		return Math.hypot(dx, dz) <= radius;
	}

	static boolean inPorchHole(int lx, int lz) {
		return lx >= DOOR_X - 1 && lx <= DOOR_X + 1 && lz >= PORCH_MIN_Z && lz <= PORCH_MAX_Z;
	}
}
