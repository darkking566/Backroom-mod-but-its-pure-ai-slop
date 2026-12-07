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
		HULL_HATCH(1, 1, 1), BROKEN_LAMP(1, 1, 1),
		// B10 islands and the Fortress of Submission
		DRIFTWOOD_PILE(1, 1, 1), SCRAP_PILE(1, 1, 1), CAMPFIRE_ASH(1, 1, 1),
		TAR_ALTAR(2, 2, 2), TAR_TORCH(1, 1, 1), STACKED_WARDROBE(1, 1, 2), TAR_BEDFRAME(2, 1, 1), TAR_WALL(1, 1, 1),
		// B11 gravity anomaly
		SIDEWAYS_BOAT(3, 1, 1), GRAVITY_WATER(1, 1, 1), GLITCH_SHARD(1, 1, 1),
		// B12 drift wreckage
		BROKEN_SKIFF(3, 1, 1), WRECK_CRATE(1, 1, 1),
		// B13 twilight bone ledges
		JAWED_SKULL(2, 2, 2), GIANT_RIBCAGE(3, 2, 2), FINNED_LEG(3, 1, 1), FISH_SKULL(3, 2, 2), FISH_SPINE(4, 1, 2),
		FISH_TAIL(2, 1, 3), TWISTED_I_BEAM(3, 1, 1), ELECTRICAL_BOX(1, 1, 1), BONE_FRAGMENTS(1, 1, 1),
		// B14 midnight and abyss
		CARPET_FIBER(1, 1, 1), BUBBLE_VENT(1, 1, 1), BURIED_TABLE(2, 1, 1), BURIED_CHAIR(1, 1, 1),
		// B15 exits
		RUSTED_CAR(3, 2, 2), WARNING_BUOY(1, 1, 2), L8_CREVICE(1, 1, 2), NOT_AN_EXIT_DOOR(1, 1, 2), RING_DOOR(1, 1, 2),
		HOSPITAL_DOOR(1, 1, 2), MODERN_DOOR(1, 1, 2), FALSE_FLOOR(1, 1, 1), ORANGE_HAZE(1, 1, 1), FOG_CORE(1, 1, 1), ARCH_GATE(1, 1, 1),
		// B22 the sunken colossus
		CAPTAIN_SAFE(1, 1, 1), DRAIN_VALVE(1, 1, 1), HOLD_CAR(3, 2, 2),
		// the wreck refit (part carries a lamp's colour and state, or a page's variant, for the last two)
		HELM_WHEEL(1, 1, 2), ENGINE_TELEGRAPH(1, 1, 2), LIFEBOAT_DAVIT(1, 2, 3), CRYSTAL_CHANDELIER(2, 2, 2), VELVET_CHAIR(1, 1, 1),
		SHIP_PIPE(1, 1, 1), SHIPPING_CONTAINER(3, 2, 2), WRECKED_BUNK(1, 2, 1), SHIP_CRATE(1, 1, 1), EMERGENCY_LIGHT(1, 1, 1), SHIP_LOG(1, 1, 1);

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

	/**
	 * B10 rock islands (Wikidot: just as desolate; no plants): at most one per region, in about six regions of ten,
	 * 18-34 across and 6-16 above the sea, jagged, standing on a rock stack from the seabed. The start region's own
	 * island, due north of the house and nearer than any other, carries the Fortress of Submission.
	 */
	public record Island(int cx, int cz, int radius, int peak, long hash, boolean fortress) {
	}

	public static final int FORT_ISLAND_X = HOUSE_CENTER;
	public static final int FORT_ISLAND_Z = 22;
	/** The fortress stands on a levelled platform, 16 x 14. */
	public static final int FORT_Y = SEA_TOP + 6;
	public static final int FORT_MIN_X = FORT_ISLAND_X - 8;
	public static final int FORT_MAX_X = FORT_ISLAND_X + 7;
	public static final int FORT_MIN_Z = FORT_ISLAND_Z - 7;
	public static final int FORT_MAX_Z = FORT_ISLAND_Z + 6;
	public static final int FORT_WALL_TOP = FORT_Y + 3;

	public static @Nullable Island island(long seed, int rx, int rz) {
		if (rx == 0 && rz == 0) return new Island(FORT_ISLAND_X, FORT_ISLAND_Z, 17, 9, regionHash(seed, 0, 0), true);
		if (isRingRegion(rx, rz)) return null;
		if (gravityZone(seed, rx, rz) != null || Level7Shipwreck.isShipwreckRegion(seed, rx, rz)) return null;
		long h = regionHash(seed, rx, rz);
		if (Math.floorMod(h, 10) >= 6) return null;
		int cx = 30 + (int) Math.floorMod(h >>> 8, 101L);
		int cz = 30 + (int) Math.floorMod(h >>> 20, 101L);
		return new Island(cx, cz, 9 + (int) Math.floorMod(h >>> 32, 9L), 6 + (int) Math.floorMod(h >>> 40, 11L), h, false);
	}

	public static long regionHash(long seed, int rx, int rz) {
		long h = seed ^ (rx * 0x632BE59BD9B4E019L) ^ (rz * 0x9E3779B97F4A7C15L) ^ 0x7A11L;
		h ^= h >>> 33;
		h *= 0xFF51AFD7ED558CCDL;
		h ^= h >>> 33;
		h *= 0xC4CEB9FE1A85EC53L;
		return h ^ (h >>> 33);
	}

	/**
	 * Top solid block of the island column at (x, z), or {@link Integer#MIN_VALUE} where there is none. Past the shore
	 * the rock stack slopes down under the water. The fortress platform is levelled.
	 */
	public static int islandTop(long seed, int x, int z) {
		Island is = island(seed, regionCoord(x), regionCoord(z));
		if (is == null) return Integer.MIN_VALUE;
		int lx = localCoord(x);
		int lz = localCoord(z);
		if (is.fortress() && lx >= FORT_MIN_X && lx <= FORT_MAX_X && lz >= FORT_MIN_Z && lz <= FORT_MAX_Z) return FORT_Y;
		double dx = lx - is.cx();
		double dz = lz - is.cz();
		double reach = is.radius() * 1.25 * 1.3;
		if (Math.abs(dx) > reach || Math.abs(dz) > reach) return Integer.MIN_VALUE;
		double a = Math.atan2(dz, dx);
		double ph = (is.hash() >>> 12 & 0xFFFF) / 65535.0 * Math.PI * 2;
		double wobble = is.fortress() ? 0.06 : 0.18;
		double r = is.radius() * (1 + wobble * Math.sin(3 * a + ph) + wobble * 0.55 * Math.cos(5 * a - ph));
		double d = Math.hypot(dx, dz) / r;
		if (d > 1.25) return Integer.MIN_VALUE;
		if (d > 1.0) return SEA_TOP - (int) Math.round((d - 1.0) * 40);
		double t = 1.0 - d;
		// a jagged crown: crossed ridges that grow toward the middle, with a few needle spikes
		double ridge = Math.abs(Math.sin(x * 0.55 + ph) * Math.cos(z * 0.47 - ph));
		double needle = Math.max(0, Math.sin(x * 1.31 + z * 0.77 + ph) * Math.sin(z * 1.17 - x * 0.59)) * 4.0;
		double h = is.peak() * t * (0.5 + 0.5 * ridge) + needle * Math.sqrt(t) * 1.5;
		return SEA_TOP + 1 + (int) Math.round(h);
	}

	/**
	 * B11 gravity anomaly (structures doc #05/#06, Fandom), far out at sea in about one region in five that is at least
	 * two regions from the start: a standing water wall 30-60 wide and 24-40 high, two thick, with a boat or two
	 * stuck sideways on its face; a flat mirrored sea hanging at y = 176 over the same water, 40-80 across; and under
	 * the wall's foot the 24 x 24 x 16 seam where the two gravities meet.
	 */
	public record GravityZone(int wallX, int wallZ, boolean alongX, int width, int height, int mirrorSpan, long hash) {
		/** The seam's middle: just off the wall's south (or east) face, under the water. */
		public int seamX() {
			return alongX ? wallX : wallX + 14;
		}

		public int seamZ() {
			return alongX ? wallZ + 14 : wallZ;
		}
	}

	public static final int MIRROR_Y = 176;
	public static final int SEAM_MIN_Y = SEA_TOP - 15;

	public static @Nullable GravityZone gravityZone(long seed, int rx, int rz) {
		if (Math.abs(rx) + Math.abs(rz) < 2 || Level7Shipwreck.isShipwreckRegion(seed, rx, rz)) return null;
		long h = regionHash(seed ^ 0x6A7B1L, rx, rz);
		if (Math.floorMod(h, 5) != 0) return null;
		return new GravityZone(60 + (int) Math.floorMod(h >>> 8, 41L), 60 + (int) Math.floorMod(h >>> 16, 41L), (h & 0x1000000L) != 0,
				30 + (int) Math.floorMod(h >>> 28, 31L), 24 + (int) Math.floorMod(h >>> 36, 17L), 40 + (int) Math.floorMod(h >>> 44, 41L), h);
	}

	/** What the anomaly puts at (x, y, z): its water and which way that water's down points, or null. */
	public static @Nullable Direction gravityPull(long seed, int x, int y, int z) {
		GravityZone g = gravityZone(seed, regionCoord(x), regionCoord(z));
		if (g == null) return null;
		int lx = localCoord(x);
		int lz = localCoord(z);
		if (y >= MIRROR_Y && y <= MIRROR_Y + 1) {
			double ph = (g.hash() >>> 50) / 16384.0;
			double r = g.mirrorSpan() / 2.0 * (1 + 0.12 * Math.sin(Math.atan2(lz - g.wallZ(), lx - g.wallX()) * 3 + ph));
			if (Math.hypot(lx - g.wallX(), lz - g.wallZ()) <= r) return Direction.UP;
			return null;
		}
		int along = g.alongX() ? lx - g.wallX() : lz - g.wallZ();
		int across = g.alongX() ? lz - g.wallZ() : lx - g.wallX();
		if (y < SURFACE_Y || Math.abs(along) > g.width() / 2 || (across != 0 && across != 1)) return null;
		int top = SEA_TOP + g.height() - (int) Math.round(3 * Math.abs(Math.sin(along * 0.21 + g.hash() % 7)) + 2 * Math.sin(along * 0.57));
		if (y > top) return null;
		// each face falls into the middle of the wall
		if (g.alongX()) return across == 0 ? Direction.SOUTH : Direction.NORTH;
		return across == 0 ? Direction.EAST : Direction.WEST;
	}

	/** Inside the seam's box (for its contents and for the disorientation on entering). */
	public static boolean inSeam(long seed, int x, int y, int z) {
		GravityZone g = gravityZone(seed, regionCoord(x), regionCoord(z));
		if (g == null || y < SEAM_MIN_Y || y > SEA_TOP) return false;
		return Math.abs(localCoord(x) - g.seamX()) <= 12 && Math.abs(localCoord(z) - g.seamZ()) <= 12;
	}

	/**
	 * B13 twilight bone ledges (structures doc #11 / #12, Wikidot). The deep floor lies far below the twilight band, so
	 * the bones rest on steep-sided rock spurs whose flat top is in the band: jawed, fin-legged skeletons (one always
	 * 54 south of the house) or a bitten giant fish with rusted scrap to hide behind (小小's ground, B19).
	 */
	public enum LedgeKind { SKELETONS, FISH, MIDNIGHT }

	public record BoneLedge(LedgeKind kind, int x, int z, int top, long hash) {
	}

	/** Flat top radius and how fast the flanks drop (blocks down per block out). */
	static final int LEDGE_FLAT = 11;
	static final int LEDGE_SLOPE = 5;
	static final int MIDNIGHT_FLAT = 16;

	public static @Nullable BoneLedge boneLedge(long seed, int rx, int rz) {
		long h = regionHash(seed ^ 0xB0E5L, rx, rz);
		if (rx == 0 && rz == 0) return new BoneLedge(LedgeKind.SKELETONS, HOUSE_CENTER, HOUSE_CENTER + 54, 66, h);
		if (island(seed, rx, rz) != null || gravityZone(seed, rx, rz) != null || isRingRegion(rx, rz) || Level7Shipwreck.isShipwreckRegion(seed, rx, rz)) return null;
		int k = (int) Math.floorMod(h, 6L);
		if (k > 2) return null;
		int cx = 40 + (int) Math.floorMod(h >>> 8, 81L);
		int cz = 40 + (int) Math.floorMod(h >>> 20, 81L);
		return switch (k) {
			case 0 -> new BoneLedge(LedgeKind.SKELETONS, cx, cz, 60 + (int) Math.floorMod(h >>> 32, 11L), h);
			case 1 -> new BoneLedge(LedgeKind.FISH, cx, cz, 72 + (int) Math.floorMod(h >>> 32, 15L), h);
			// B14 #15: a broad low mound on the floor, its top in the midnight band
			default -> new BoneLedge(LedgeKind.MIDNIGHT, cx, cz, 30 + (int) Math.floorMod(h >>> 32, 13L), h);
		};
	}

	/** Top rock of the bone ledge at (x, z), or {@link Integer#MIN_VALUE} off it (the caller clips at the seabed). */
	public static int ledgeTop(long seed, int x, int z) {
		BoneLedge l = boneLedge(seed, regionCoord(x), regionCoord(z));
		if (l == null) return Integer.MIN_VALUE;
		double dx = localCoord(x) - l.x();
		double dz = localCoord(z) - l.z();
		double d = Math.hypot(dx, dz);
		int flat = l.kind() == LedgeKind.MIDNIGHT ? MIDNIGHT_FLAT : LEDGE_FLAT;
		if (d <= flat - 1) return l.top();
		double rim = flat + 1.5 * Math.sin(Math.atan2(dz, dx) * 4 + Math.floorMod(l.hash() >>> 40, 7L));
		int rough = (int) Math.round(1.2 * Math.sin(x * 0.9 + z * 0.7));
		if (d <= rim) return l.top() - (d > flat - 0.5 ? 1 : 0);
		int top = l.top() - (int) Math.ceil((d - rim) * LEDGE_SLOPE) + rough;
		return top < MIN_Y ? Integer.MIN_VALUE : top;
	}

	/** The bones and scrap on a ledge, on its flat top (region-local x / z). */
	public static java.util.List<Placed> ledgeProps(BoneLedge l) {
		int x = l.x(), z = l.z(), y = l.top() + 1;
		if (l.kind() == LedgeKind.SKELETONS) {
			return java.util.List.of(
					// lying whole along x
					new Placed(Piece.JAWED_SKULL, x - 8, y, z - 5, Direction.NORTH),
					new Placed(Piece.GIANT_RIBCAGE, x - 6, y, z - 5, Direction.NORTH),
					new Placed(Piece.FINNED_LEG, x - 3, y, z - 5, Direction.NORTH),
					new Placed(Piece.FINNED_LEG, x - 3, y, z - 4, Direction.NORTH),
					// a second turned along z
					new Placed(Piece.JAWED_SKULL, x + 4, y, z - 8, Direction.EAST),
					new Placed(Piece.GIANT_RIBCAGE, x + 4, y, z - 6, Direction.EAST),
					new Placed(Piece.FINNED_LEG, x + 4, y, z - 3, Direction.EAST),
					// a third pulled apart
					new Placed(Piece.JAWED_SKULL, x + 2, y, z + 6, Direction.SOUTH),
					new Placed(Piece.FINNED_LEG, x - 5, y, z + 4, Direction.NORTH),
					new Placed(Piece.GIANT_RIBCAGE, x - 6, y, z + 7, Direction.NORTH));
		}
		if (l.kind() == LedgeKind.MIDNIGHT) {
			// #15: a fish skeleton nobody could name (two heads, its spine bent back on itself), more skeletons, and
			// half-buried tables and chairs; the green carpet fibres are scattered by the generator
			return java.util.List.of(
					new Placed(Piece.FISH_SKULL, x - 11, y, z - 3, Direction.NORTH),
					new Placed(Piece.FISH_SPINE, x - 8, y, z - 2, Direction.NORTH),
					new Placed(Piece.FISH_SPINE, x - 4, y, z - 2, Direction.EAST),
					new Placed(Piece.FISH_SPINE, x - 4, y, z + 2, Direction.SOUTH),
					new Placed(Piece.FISH_SKULL, x - 8, y, z + 4, Direction.SOUTH),
					new Placed(Piece.FISH_TAIL, x - 4, y, z - 6, Direction.EAST),
					new Placed(Piece.JAWED_SKULL, x + 6, y, z - 9, Direction.WEST),
					new Placed(Piece.GIANT_RIBCAGE, x + 3, y, z - 12, Direction.NORTH),
					new Placed(Piece.FINNED_LEG, x + 9, y, z + 7, Direction.EAST),
					new Placed(Piece.GIANT_RIBCAGE, x + 8, y, z + 10, Direction.SOUTH),
					new Placed(Piece.BURIED_TABLE, x + 2, y, z + 3, Direction.NORTH),
					new Placed(Piece.BURIED_CHAIR, x + 4, y, z + 4, Direction.WEST),
					new Placed(Piece.BURIED_CHAIR, x + 1, y, z + 1, Direction.SOUTH),
					new Placed(Piece.BURIED_TABLE, x - 11, y, z + 8, Direction.EAST));
		}
		return java.util.List.of(
				new Placed(Piece.FISH_SKULL, x - 7, y, z - 1, Direction.NORTH),
				new Placed(Piece.FISH_SPINE, x - 4, y, z, Direction.NORTH),
				new Placed(Piece.FISH_SPINE, x, y, z, Direction.NORTH),
				new Placed(Piece.FISH_TAIL, x + 4, y, z, Direction.NORTH),
				new Placed(Piece.TWISTED_I_BEAM, x - 3, y, z + 4, Direction.NORTH),
				new Placed(Piece.ELECTRICAL_BOX, x + 2, y, z + 5, Direction.NORTH),
				new Placed(Piece.SCRAP_PILE, x + 5, y, z + 3, Direction.NORTH),
				// a low wall of hull plates: stay still behind it and 小小 does not notice you (B19)
				new Placed(Piece.HULL_PLATE, x - 1, y, z + 7, Direction.NORTH),
				new Placed(Piece.HULL_PLATE, x, y, z + 7, Direction.NORTH),
				new Placed(Piece.HULL_PLATE, x + 1, y, z + 7, Direction.NORTH),
				new Placed(Piece.HULL_PLATE, x, y + 1, z + 7, Direction.NORTH));
	}

	/**
	 * B14 #14: the start seamount's sheer face drops from the shelf into the midnight band, then a scree apron with
	 * ridges flares out to the deep floor. The Level 8 cave (Wikidot) is cut into its east side at the bottom of the
	 * midnight band: a tar- and carpet-strewn mouth, a rising tunnel, and a 14 x 12 x 18 chamber whose top is a
	 * dry pocket of air and dripstone (B15 opens the way on to Level 8 from its dry ledge).
	 */
	static final int TALUS_TOP = 38;
	static final int APRON_WIDTH = 34;
	public static final int CAVE_WATERLINE = 44;
	static final int CHAMBER_MIN_X = HOUSE_CENTER + 12, CHAMBER_MAX_X = HOUSE_CENTER + 25;
	static final int CHAMBER_MIN_Z = HOUSE_CENTER - 6, CHAMBER_MAX_Z = HOUSE_CENTER + 5;
	static final int CHAMBER_MIN_Y = 34, CHAMBER_MAX_Y = 51;
	/** West of this the chamber floor is the dry ledge just above the waterline. */
	public static final int DRY_LEDGE_MAX_X = HOUSE_CENTER + 16;
	static final int TUNNEL_END_X = HOUSE_CENTER + 76;

	/** Inside the Level 8 cave (start region, region-local coordinates). */
	public static boolean inLevel8Cave(int lx, int y, int lz) {
		if (lx < CHAMBER_MIN_X || lx > TUNNEL_END_X || y < 22 || y > CHAMBER_MAX_Y || Math.abs(lz - HOUSE_CENTER) > 7) return false;
		if (lx <= CHAMBER_MAX_X && lz >= CHAMBER_MIN_Z && lz <= CHAMBER_MAX_Z && y <= CHAMBER_MAX_Y) {
			if (y < (lx <= DRY_LEDGE_MAX_X ? CAVE_WATERLINE + 1 : CHAMBER_MIN_Y)) return false;
			boolean shell = lx == CHAMBER_MIN_X || lz == CHAMBER_MIN_Z || lz == CHAMBER_MAX_Z || y == CHAMBER_MAX_Y;
			return !shell || Math.floorMod(lx * 73 + y * 31 + lz * 17, 3) != 0; // rough walls
		}
		if (lx < CHAMBER_MAX_X) return false;
		double t = (lx - CHAMBER_MAX_X) / (double) (TUNNEL_END_X - CHAMBER_MAX_X);
		double cy = 39 - 13 * t;
		double cz = HOUSE_CENTER + 2 * Math.sin(lx * 0.15);
		double ny = (y - cy) / 2.6, nz = (lz - cz) / 3.0;
		return ny * ny + nz * nz <= 1.0;
	}

	/** The cave's mouth half (tar and carpet on its floor), as opposed to the dry dripstone chamber. */
	public static boolean inCaveMouth(int lx) {
		return lx > CHAMBER_MAX_X + 6;
	}

	/** B14 #16: tar-and-rock heaps on the abyss floor, one at most per 32-block cell (5 to a region side), wholly inside it. */
	static double abyssHeap(long seed, int x, int z) {
		// not under a bone ledge (same test as boneLedge, without its island and anomaly checks), nor the start
		int rx = regionCoord(x), rz = regionCoord(z);
		if (rx == 0 && rz == 0 || Math.floorMod(regionHash(seed ^ 0xB0E5L, rx, rz), 6L) <= 2 || Level7Shipwreck.isShipwreckRegion(seed, rx, rz)) return 0;
		long h = regionHash(seed ^ 0x4EA9L, Math.floorDiv(x, 32), Math.floorDiv(z, 32));
		if (Math.floorMod(h, 5) > 1) return 0;
		int r = 7 + (int) Math.floorMod(h >>> 8, 6L);
		int cx = r + (int) Math.floorMod(h >>> 16, (long) (32 - 2 * r)), cz = r + (int) Math.floorMod(h >>> 28, (long) (32 - 2 * r));
		double d = Math.hypot(Math.floorMod(x, 32) - cx, Math.floorMod(z, 32) - cz) / r;
		if (d >= 1) return 0;
		return (6 + Math.floorMod(h >>> 40, 9L)) * Math.pow(1 - d, 1.3) + 1.5 * Math.sin(x * 0.8 + z * 0.55) * (1 - d);
	}

	/** B14 #16: a few skeleton pieces worn down by the pressure, lying half-sunk in the abyss floor. */
	public static java.util.List<Placed> abyssBones(long seed, int rx, int rz) {
		long h = regionHash(seed ^ 0xAB15L, rx, rz);
		if (rx == 0 && rz == 0 || isRingRegion(rx, rz) || Math.floorMod(h, 3) != 0 || island(seed, rx, rz) != null || Level7Shipwreck.isShipwreckRegion(seed, rx, rz)
				|| Math.floorMod(regionHash(seed ^ 0xB0E5L, rx, rz), 6L) <= 2) return java.util.List.of();
		int cx = 30 + (int) Math.floorMod(h >>> 8, 100L), cz = 30 + (int) Math.floorMod(h >>> 20, 100L);
		int x0 = rx * REGION_SIZE, z0 = rz * REGION_SIZE;
		return java.util.List.of(
				new Placed(Piece.GIANT_RIBCAGE, cx, seabedY(seed, x0 + cx, z0 + cz), cz, Direction.from2DDataValue((int) (h >>> 32 & 3))),
				new Placed(Piece.FINNED_LEG, cx + 5, seabedY(seed, x0 + cx + 5, z0 + cz + 3), cz + 3, Direction.NORTH),
				new Placed(Piece.JAWED_SKULL, cx - 4, seabedY(seed, x0 + cx - 4, z0 + cz - 3), cz - 3, Direction.EAST));
	}

	/**
	 * B15 #09 the ring of pipes and stone pillars on the way to Level 9 (Wikidot): about 150 west of the house, on a
	 * raised floor at y = 108, 22 across, a round stone platform in the middle with a wooden door on it. 小小's nest:
	 * tar in layers, bone chips, dried skins hanging on the pipes. Its region has nothing else in it.
	 */
	public static final int RING_RX = -1, RING_RZ = 0, RING_X = 90, RING_Z = 80, RING_FLOOR = 108;
	static final int RING_RADIUS = 11;

	public static boolean isRingRegion(int rx, int rz) {
		return rx == RING_RX && rz == RING_RZ;
	}

	/** Top of the ring's raised floor at a world column, or MIN_VALUE off it. */
	public static int ringFloor(int x, int z) {
		if (!isRingRegion(regionCoord(x), regionCoord(z))) return Integer.MIN_VALUE;
		double d = Math.hypot(localCoord(x) - RING_X, localCoord(z) - RING_Z);
		if (d <= RING_RADIUS + 3) return RING_FLOOR;
		return RING_FLOOR - (int) Math.ceil((d - RING_RADIUS - 3) * LEDGE_SLOPE) + (int) Math.round(Math.sin(x * 0.9 + z * 0.7));
	}

	/**
	 * B15 #07 / #13 the far-sea exit objects (Fandom), one in about every sixth empty region: the floating door marked
	 * "not an exit" (Level 4), the rusted car (Tau), the full-size hospital (49) in the twilight water; the modernist
	 * house ringed with canoes (833), the pink stone arch (128) and the orange fog behind its buoys (38) on the surface;
	 * a false patch of abyss floor (7.5).
	 */
	public enum ExitKind {
		NOT_AN_EXIT_DOOR("4"), RUSTED_CAR("tau"), HOSPITAL("49"), MODERN_HOUSE("833"), PINK_ARCH("128"), ORANGE_FOG("38"),
		FALSE_FLOOR("7.5");

		public final String level;

		ExitKind(String level) {
			this.level = level;
		}
	}

	/** Centre of the object, region-local x / z; y is its base. */
	public record ExitSite(ExitKind kind, int x, int y, int z) {
	}

	public static final int HOSPITAL_Y = 70;

	public static @Nullable ExitSite exitSite(long seed, int rx, int rz) {
		if (rx == 0 && rz == 0 || isRingRegion(rx, rz) || island(seed, rx, rz) != null || gravityZone(seed, rx, rz) != null || Level7Shipwreck.isShipwreckRegion(seed, rx, rz)
				|| Math.floorMod(regionHash(seed ^ 0xB0E5L, rx, rz), 6L) <= 2) return null;
		long h = regionHash(seed ^ 0xE817L, rx, rz);
		if (Math.floorMod(h, 3) != 0) return null;
		ExitKind kind = ExitKind.values()[(int) Math.floorMod(h >>> 8, (long) ExitKind.values().length)];
		int cx = 50 + (int) Math.floorMod(h >>> 16, 61L), cz = 50 + (int) Math.floorMod(h >>> 28, 61L);
		int y = switch (kind) {
			case NOT_AN_EXIT_DOOR -> 82;
			case RUSTED_CAR -> 76;
			case HOSPITAL -> HOSPITAL_Y;
			case MODERN_HOUSE, PINK_ARCH, ORANGE_FOG -> SEA_TOP;
			case FALSE_FLOOR -> MIN_Y;
		};
		return new ExitSite(kind, cx, y, cz);
	}

	/** Where the sideways boats sit: part 0 of each, on the south (east) face, half way up. */
	public static java.util.List<Placed> sidewaysBoats(GravityZone g) {
		var out = new java.util.ArrayList<Placed>();
		int n = 1 + (int) Math.floorMod(g.hash() >>> 52, 2L);
		for (int i = 0; i < n; i++) {
			int off = (i == 0 ? -1 : 1) * (4 + (int) Math.floorMod(g.hash() >>> (54 + i * 3), 7L)) - 1;
			int y = SURFACE_Y + 6 + (int) Math.floorMod(g.hash() >>> (58 + i), 10L);
			// facing away from the wall; BigPropBlock lays width toward the facing's left-hand side
			out.add(g.alongX() ? new Placed(Piece.SIDEWAYS_BOAT, g.wallX() + off + 2, y, g.wallZ() + 2, Direction.SOUTH)
					: new Placed(Piece.SIDEWAYS_BOAT, g.wallX() + 2, y, g.wallZ() + off, Direction.EAST));
		}
		return out;
	}

	/**
	 * B12 drift wreckage (structures doc #10, original): a 12 x 8 spill on the surface in a few regions only (the
	 * daylight band stays the emptiest sea), with a half-sunk skiff, crates to open, driftwood, and furniture sinking
	 * slowly down to y = 110.
	 */
	public static java.util.@Nullable List<Placed> driftWreckage(long seed, int rx, int rz) {
		if (rx == 0 && rz == 0 || island(seed, rx, rz) != null || gravityZone(seed, rx, rz) != null
				|| Level7Shipwreck.isShipwreckRegion(seed, rx, rz)) return null;
		long h = regionHash(seed ^ 0xD81F7L, rx, rz);
		if (Math.floorMod(h, 4) != 0) return null;
		int cx = 40 + (int) Math.floorMod(h >>> 8, 81L);
		int cz = 40 + (int) Math.floorMod(h >>> 20, 81L);
		var out = new java.util.ArrayList<Placed>();
		out.add(new Placed(Piece.BROKEN_SKIFF, cx + 1, SEA_TOP, cz, Direction.from2DDataValue((int) (h >>> 30 & 3))));
		out.add(new Placed(Piece.WRECK_CRATE, cx - 4, SEA_TOP, cz - 2, Direction.NORTH));
		out.add(new Placed(Piece.WRECK_CRATE, cx + 4, SEA_TOP, cz + 3, Direction.EAST));
		if ((h & 0x400000000L) != 0) out.add(new Placed(Piece.WRECK_CRATE, cx - 1, SEA_TOP, cz + 3, Direction.SOUTH));
		out.add(new Placed(Piece.DRIFTWOOD_PILE, cx - 5, SEA_TOP, cz + 2, Direction.NORTH));
		out.add(new Placed(Piece.DRIFTWOOD_PILE, cx + 5, SEA_TOP, cz - 3, Direction.WEST));
		// sinking furniture: a wardrobe tumbling, a bedframe further down
		out.add(new Placed(Piece.STACKED_WARDROBE, cx - 2, SEA_TOP - 7, cz - 3, Direction.EAST));
		out.add(new Placed(Piece.TAR_BEDFRAME, cx + 2, 110, cz + 1, Direction.NORTH));
		return out;
	}

	/** Highest block a column may hold (the generator's loop stops there). */
	public static int columnTop(long seed, int x, int z) {
		int top = Math.max(SEA_TOP, islandTop(seed, x, z) + 3);
		if (isStartRegion(x, z)) top = Math.max(top, Math.max(HOUSE_ROOF_Y, FORT_WALL_TOP + 1));
		if (gravityZone(seed, regionCoord(x), regionCoord(z)) != null) top = Math.max(top, MIRROR_Y + 1);
		// B22 the wreck's bow, funnels and mast stand up to y = 170 near its region's west side
		if (localCoord(x) <= 60 && Level7Shipwreck.isShipwreckRegion(seed, regionCoord(x), regionCoord(z))) top = Math.max(top, Level7Shipwreck.TOP_Y);
		return top;
	}

	/** The cold-bleaching litter on an island: driftwood, a scrap heap and an old fire's ash, at hashed shore spots. */
	public static java.util.List<Placed> islandLitter(long seed, Island is) {
		var out = new java.util.ArrayList<Placed>();
		Piece[] kinds = {Piece.DRIFTWOOD_PILE, Piece.SCRAP_PILE, Piece.CAMPFIRE_ASH, Piece.DRIFTWOOD_PILE};
		for (int i = 0; i < kinds.length; i++) {
			double a = (is.hash() >>> (8 * i) & 0xFF) / 255.0 * Math.PI * 2;
			double rr = is.radius() * (i == 2 ? 0.35 : 0.6);
			int lx = is.cx() + (int) Math.round(Math.cos(a) * rr);
			int lz = is.cz() + (int) Math.round(Math.sin(a) * rr);
			if (is.fortress() && lx >= FORT_MIN_X - 1 && lx <= FORT_MAX_X + 1 && lz >= FORT_MIN_Z - 1 && lz <= FORT_MAX_Z + 1) continue;
			out.add(new Placed(kinds[i], lx, Integer.MIN_VALUE, lz, Direction.from2DDataValue(i)));
		}
		return out;
	}

	/**
	 * The Fortress of Submission (Wikidot): shanties of stacked furniture glued fast with black tar on the nearest
	 * island; the tar altar in the middle, tar torches for light, wardrobes and bedframes piled into the walls.
	 */
	public static final java.util.List<Placed> FORT_PIECES = java.util.List.of(
			new Placed(Piece.TAR_ALTAR, FORT_ISLAND_X, FORT_Y + 1, FORT_ISLAND_Z, Direction.SOUTH),
			new Placed(Piece.TAR_TORCH, FORT_ISLAND_X - 3, FORT_Y + 1, FORT_ISLAND_Z - 3, Direction.NORTH),
			new Placed(Piece.TAR_TORCH, FORT_ISLAND_X + 2, FORT_Y + 1, FORT_ISLAND_Z - 3, Direction.NORTH),
			new Placed(Piece.TAR_TORCH, FORT_ISLAND_X - 3, FORT_Y + 1, FORT_ISLAND_Z + 2, Direction.NORTH),
			new Placed(Piece.TAR_TORCH, FORT_ISLAND_X + 2, FORT_Y + 1, FORT_ISLAND_Z + 2, Direction.NORTH),
			new Placed(Piece.STACKED_WARDROBE, FORT_MIN_X + 1, FORT_Y + 1, FORT_MIN_Z + 5, Direction.EAST),
			new Placed(Piece.STACKED_WARDROBE, FORT_MAX_X - 1, FORT_Y + 1, FORT_MAX_Z - 3, Direction.WEST),
			new Placed(Piece.TAR_BEDFRAME, FORT_MIN_X + 2, FORT_Y + 1, FORT_MAX_Z - 1, Direction.NORTH),
			new Placed(Piece.TAR_BEDFRAME, FORT_MAX_X - 4, FORT_Y + 1, FORT_MIN_Z + 1, Direction.NORTH),
			new Placed(Piece.CAMPFIRE_ASH, FORT_MAX_X - 3, FORT_Y + 1, FORT_ISLAND_Z, Direction.NORTH));

	/** Fortress shell: the stacked-furniture ring wall (gaps south and west) and the two shanty roofs. */
	static boolean fortWall(int lx, int y, int lz) {
		if (y <= FORT_Y || y > FORT_WALL_TOP + 1) return false;
		boolean ring = lx == FORT_MIN_X || lx == FORT_MAX_X || lz == FORT_MIN_Z || lz == FORT_MAX_Z;
		boolean gap = (lz == FORT_MAX_Z && lx >= FORT_ISLAND_X - 1 && lx <= FORT_ISLAND_X)
				|| (lx == FORT_MIN_X && lz >= FORT_ISLAND_Z - 1 && lz <= FORT_ISLAND_Z);
		if (ring && !gap) {
			// ragged top: wardrobes and doors stacked to different heights
			int top = FORT_WALL_TOP - (Math.floorMod(lx * 7 + lz * 13, 5) == 0 ? 1 : 0) + (Math.floorMod(lx * 3 + lz * 5, 7) == 0 ? 1 : 0);
			return y <= top;
		}
		// shanty roofs leaning off the north wall (west) and the east wall
		boolean west = lx >= FORT_MIN_X + 1 && lx <= FORT_MIN_X + 4 && lz >= FORT_MIN_Z + 1 && lz <= FORT_MIN_Z + 3;
		boolean east = lx >= FORT_MAX_X - 3 && lx <= FORT_MAX_X - 1 && lz >= FORT_ISLAND_Z - 2 && lz <= FORT_ISLAND_Z + 2;
		return (west || east) && y == FORT_WALL_TOP;
	}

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
		return EnumSet.of(SpaceId.ENTRANCE_HOUSE, SpaceId.METAL_CABIN, SpaceId.ROCK_ISLAND, SpaceId.FORTRESS_OF_SUBMISSION,
				SpaceId.GRAVITY_WATER_WALLS, SpaceId.GRAVITY_SEAM, SpaceId.START_SHELF_AND_CLIFF, SpaceId.DRIFT_WRECKAGE,
				SpaceId.JAWED_SKELETONS, SpaceId.BITTEN_FISH_BONES, SpaceId.SEAMOUNT_LEVEL8_CAVE, SpaceId.MIDNIGHT_BONE_FIELD,
				SpaceId.ABYSS_TAR_AND_FALSE_FLOOR, SpaceId.LEVEL9_RING, SpaceId.SURFACE_EXIT_LANDMARKS, SpaceId.UNDERWATER_EXIT_OBJECTS);
	}

	/** Room box {minX, maxX, minY, maxY, minZ, maxZ} in world coordinates, or null before the space exists. */
	public static int @Nullable [] spaceBounds(SpaceId space) {
		return switch (space) {
			case ENTRANCE_HOUSE -> new int[] {HOUSE_MIN, HOUSE_MAX, SLAB_Y, HOUSE_ROOF_Y, HOUSE_MIN, HOUSE_MAX};
			case METAL_CABIN -> new int[] {CABIN_MIN_X, CABIN_MAX_X, CABIN_FLOOR_Y, CABIN_ROOF_Y, CABIN_MIN_Z, CABIN_MAX_Z};
			case FORTRESS_OF_SUBMISSION -> new int[] {FORT_MIN_X, FORT_MAX_X, FORT_Y, FORT_WALL_TOP + 1, FORT_MIN_Z, FORT_MAX_Z};
			// the start region's island; every island is audited for relief by Level7RichnessGuardTest
			// region-local boxes: the anomaly sits wherever its region's hash puts it (relief and contents: Level7LayoutTest)
			case GRAVITY_WATER_WALLS -> new int[] {0, REGION_SIZE - 1, SURFACE_Y, MIRROR_Y + 1, 0, REGION_SIZE - 1};
			case GRAVITY_SEAM -> new int[] {0, REGION_SIZE - 1, SEAM_MIN_Y, SEA_TOP, 0, REGION_SIZE - 1};
			case DRIFT_WRECKAGE -> new int[] {0, REGION_SIZE - 1, 110, SEA_TOP, 0, REGION_SIZE - 1};
			case LEVEL9_RING -> new int[] {RING_X - 14, RING_X + 14, RING_FLOOR - 2, RING_FLOOR + 12, RING_Z - 14, RING_Z + 14};
			case SURFACE_EXIT_LANDMARKS -> new int[] {0, REGION_SIZE - 1, SEA_TOP - 2, SEA_TOP + 10, 0, REGION_SIZE - 1};
			case UNDERWATER_EXIT_OBJECTS -> new int[] {0, REGION_SIZE - 1, HOSPITAL_Y, DAYLIGHT_MIN_Y - 1, 0, REGION_SIZE - 1};
			case SEAMOUNT_LEVEL8_CAVE -> new int[] {CHAMBER_MIN_X, TUNNEL_END_X, 22, CHAMBER_MAX_Y, HOUSE_CENTER - 7, HOUSE_CENTER + 7};
			case MIDNIGHT_BONE_FIELD -> new int[] {0, REGION_SIZE - 1, MIDNIGHT_MIN_Y, TWILIGHT_MIN_Y - 1, 0, REGION_SIZE - 1};
			case ABYSS_TAR_AND_FALSE_FLOOR -> new int[] {0, REGION_SIZE - 1, MIN_Y, MIDNIGHT_MIN_Y - 1, 0, REGION_SIZE - 1};
			case JAWED_SKELETONS, BITTEN_FISH_BONES -> new int[] {0, REGION_SIZE - 1, TWILIGHT_MIN_Y, DAYLIGHT_MIN_Y - 1, 0, REGION_SIZE - 1};
			case START_SHELF_AND_CLIFF -> new int[] {HOUSE_CENTER - 36, HOUSE_CENTER + 36, SHELF_TOP - 3, SEA_TOP, HOUSE_CENTER - 36, HOUSE_CENTER + 36};
			case ROCK_ISLAND -> new int[] {FORT_ISLAND_X - 17, FORT_ISLAND_X + 17, SEA_TOP, SEA_TOP + 17, FORT_ISLAND_Z - 17, FORT_ISLAND_Z + 17};
			default -> null;
		};
	}

	/** Groups of real-size multi-block or 3D props in the space (rule 4 wants at least 3). */
	public static int propGroups(SpaceId space) {
		return switch (space) {
			case ENTRANCE_HOUSE -> HOUSE_PIECES.size();
			// bunk bed, folding chair, bookshelf, the stair with its hatch
			case METAL_CABIN -> 4;
			// driftwood, scrap heap, the old fire's ash
			case ROCK_ISLAND -> 3;
			// water wall, mirrored sea, sideways boat(s)
			case GRAVITY_WATER_WALLS -> 3;
			// voids, glitch shards, the two waters meeting
			case GRAVITY_SEAM -> 3;
			// the shelf's loose boulders, tar spots and washed-down carpet; the cliff drop
			case START_SHELF_AND_CLIFF -> 3;
			// skiff, crates, driftwood, sinking furniture
			case DRIFT_WRECKAGE -> 4;
			// three skeletons (skull, ribcage, fin legs) and the drifting bone fragments
			case JAWED_SKELETONS -> 4;
			// the fish skeleton, I-beam, electrical box, scrap heap, hull-plate cover
			case BITTEN_FISH_BONES -> 5;
			// pillars, pipes, the platform and its door, the nest litter
			case LEVEL9_RING -> 4;
			// the modernist house with its canoes, the pink arch, the fog and its buoys
			case SURFACE_EXIT_LANDMARKS -> 3;
			// the door, the car, the hospital (with its beds and counter)
			case UNDERWATER_EXIT_OBJECTS -> 3;
			// tar and carpet at the mouth, the tunnel, the dry chamber's dripstone
			case SEAMOUNT_LEVEL8_CAVE -> 3;
			// the nameless fish, more skeletons, half-buried tables and chairs, carpet fibres
			case MIDNIGHT_BONE_FIELD -> 4;
			// tar heaps, bubbling vents, eroded bones, the false floor
			case ABYSS_TAR_AND_FALSE_FLOOR -> 4;
			// altar, torches, wardrobes, bedframes, ash
			case FORTRESS_OF_SUBMISSION -> 5;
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
		double ridge = 2.5 * Math.sin(angle * 7 + phase) + 1.5 * Math.sin(angle * 13 - 2 * phase);
		double talus = TALUS_TOP + ridge;
		if (d <= radius + CLIFF_WIDTH) {
			double t = (d - radius) / CLIFF_WIDTH;
			return (int) Math.round(shelf + (talus - shelf) * t * t * (3.0 - 2.0 * t));
		}
		double t = (d - radius - CLIFF_WIDTH) / APRON_WIDTH;
		if (t >= 1) return deep;
		double scree = 1.4 * Math.sin(x * 0.7 + z * 0.3) + 1.1 * Math.cos(x * 0.29 - z * 0.83);
		return (int) Math.round(Math.max(deep, talus + (deep - talus) * Math.pow(t, 0.7) + scree * (1 - t)));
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
		return (int) Math.round(Math.clamp(h, 2.0, 23.0) + abyssHeap(seed, x, z));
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
