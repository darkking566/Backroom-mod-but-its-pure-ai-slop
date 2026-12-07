package dev.noclip.backrooms.level7;

import java.util.EnumSet;
import net.minecraft.core.Direction;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Level 7 ("Thalassophobia", docs/5-樓層/014-Level7-深海恐懼症.md) height bands and B02 skeleton terrain.
 * <ul>
 *   <li>Water fills {@code y <= 127}; the sea surface is the plane {@code y = 128}.</li>
 *   <li>Daylight {@code 96..127}, twilight {@code -72..95}, midnight {@code -200..-73}, abyss below, its floor near
 *       {@code y = -250} (2026-12-07: the sea was made far deeper; the bands keep their order and grew with it).</li>
 *   <li>Start region {@code (0, 0)}: the entrance house sits on a concrete ceiling fragment ({@code y = 133}),
 *       above the shallow shelf that tops the tall seamount (Wikidot: it lies almost right below the entrance room);
 *       past the shelf the seabed drops near-vertically into the deep (Fandom).</li>
 * </ul>
 */
public final class Level7Layout {
	/** 2026-12-07: the sea floor pushed about 270 deeper (user: 巨幅拉伸到海底的距離); the surface stays at y = 127. */
	public static final int MIN_Y = -288;
	public static final int HEIGHT = 480;
	public static final int MAX_Y = MIN_Y + HEIGHT - 1;
	public static final int REGION_SIZE = 160;

	/** Top water block; the surface plane is {@code SEA_TOP + 1}. */
	public static final int SEA_TOP = 127;
	public static final int SURFACE_Y = SEA_TOP + 1;
	public static final int DAYLIGHT_MIN_Y = 96;
	public static final int TWILIGHT_MIN_Y = -72;
	public static final int MIDNIGHT_MIN_Y = -200;
	/** Mean height of the open abyss floor. */
	static final int FLOOR_MEAN = -250;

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
		// B10 island litter; tarred furniture sinking from the drift wreckage
		DRIFTWOOD_PILE(1, 1, 1), SCRAP_PILE(1, 1, 1), CAMPFIRE_ASH(1, 1, 1), STACKED_WARDROBE(1, 1, 2), TAR_BEDFRAME(2, 1, 1),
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
		SHIP_PIPE(1, 1, 1), SHIPPING_CONTAINER(3, 2, 2), WRECKED_BUNK(1, 2, 1), SHIP_CRATE(1, 1, 1), EMERGENCY_LIGHT(1, 1, 1), SHIP_LOG(1, 1, 1),
		// 2026-12-07 island caches
		OFFICE_CABINET(1, 1, 1), HOUSE_CHEST(1, 1, 1), TOWER_LOCKER(1, 1, 1), REEF_CACHE(1, 1, 1);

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
	 * Islands (2026-12-07 rework, user: fewer, each different and worth landing on): one in about seven regions, of four
	 * kinds, each with its own cache ({@link Level7Islands}). The start region has none (the Fortress of Submission and
	 * its cultists were removed the same day).
	 */
	public enum IslandKind { REEF, CEILING, SUNKEN_HOUSE, RUST_TOWER }

	public record Island(IslandKind kind, int cx, int cz, int radius, int peak, long hash) {
	}

	/**
	 * The old six-in-ten island slot. The far-sea features (bone ledges, exits, abyss bones, drift wreckage) still keep
	 * out of it, so they stay as common as before even though most slots now hold open sea.
	 */
	static boolean islandSlot(long seed, int rx, int rz) {
		if (rx == 0 && rz == 0 || isRingRegion(rx, rz)) return false;
		if (gravityZone(seed, rx, rz) != null || Level7Shipwreck.isShipwreckRegion(seed, rx, rz)) return false;
		return Math.floorMod(regionHash(seed, rx, rz), 10) < 6;
	}

	public static @Nullable Island island(long seed, int rx, int rz) {
		if (!islandSlot(seed, rx, rz)) return null;
		long h = regionHash(seed, rx, rz);
		if (Math.floorMod(h >>> 48, 4L) != 0) return null;
		IslandKind kind = IslandKind.values()[(int) Math.floorMod(h >>> 52, 4L)];
		int cx = 40 + (int) Math.floorMod(h >>> 8, 81L);
		int cz = 40 + (int) Math.floorMod(h >>> 20, 81L);
		return new Island(kind, cx, cz, 9 + (int) Math.floorMod(h >>> 32, 7L), 14 + (int) Math.floorMod(h >>> 40, 9L), h);
	}

	public static long regionHash(long seed, int rx, int rz) {
		long h = seed ^ (rx * 0x632BE59BD9B4E019L) ^ (rz * 0x9E3779B97F4A7C15L) ^ 0x7A11L;
		h ^= h >>> 33;
		h *= 0xFF51AFD7ED558CCDL;
		h ^= h >>> 33;
		h *= 0xC4CEB9FE1A85EC53L;
		return h ^ (h >>> 33);
	}

	/** Top rock of the island column at (x, z), or {@link Integer#MIN_VALUE} (the caller fills it from the seabed). */
	public static int islandTop(long seed, int x, int z) {
		Island is = island(seed, regionCoord(x), regionCoord(z));
		return is == null ? Integer.MIN_VALUE : Level7Islands.rockTop(is, localCoord(x), localCoord(z));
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

	/**
	 * 2026-12-07 (user: the anomaly did not read): 3 to 5 streams of sea water falling upward, 2 x 2, from the surface into
	 * the mirrored sea, so it shows where that sea comes from; swim into one and it carries you up. Region-local corners.
	 */
	public static java.util.List<int[]> risingStreams(GravityZone g) {
		var out = new java.util.ArrayList<int[]>();
		int n = 3 + (int) Math.floorMod(g.hash() >>> 20, 3L);
		double ph = (g.hash() >>> 24 & 0xFF) / 255.0 * Math.PI * 2;
		for (int k = 0; k < n; k++) {
			double a = ph + k * Math.PI * 2 / n;
			int x = g.wallX() + (int) Math.round(Math.cos(a) * g.mirrorSpan() * 0.3);
			int z = g.wallZ() + (int) Math.round(Math.sin(a) * g.mirrorSpan() * 0.3);
			int across = g.alongX() ? z - g.wallZ() : x - g.wallX();
			if (across >= -3 && across <= 3) continue; // never in or against the wall
			out.add(new int[] {x, z});
		}
		return out;
	}

	/** What the anomaly puts at (x, y, z): its water and which way that water's down points, or null. */
	public static @Nullable Direction gravityPull(long seed, int x, int y, int z) {
		GravityZone g = gravityZone(seed, regionCoord(x), regionCoord(z));
		if (g == null) return null;
		int lx = localCoord(x);
		int lz = localCoord(z);
		if (y >= SURFACE_Y && y < MIRROR_Y) {
			for (int[] s : risingStreams(g)) {
				if (lx - s[0] >= 0 && lx - s[0] <= 1 && lz - s[1] >= 0 && lz - s[1] <= 1) return Direction.UP;
			}
		}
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

	/**
	 * The seam made visible (2026-12-07; its scattered pockets of nothing read as dark boxes): one shimmering sheet of
	 * glitch shards through the seam's middle, parallel to the wall, where the two downs meet.
	 */
	public static boolean onSeamSheet(long seed, int x, int y, int z) {
		GravityZone g = gravityZone(seed, regionCoord(x), regionCoord(z));
		if (g == null || !inSeam(seed, x, y, z)) return false;
		int lx = localCoord(x), lz = localCoord(z);
		boolean plane = g.alongX() ? lz == g.seamZ() : lx == g.seamX();
		return plane && Math.floorMod((g.alongX() ? lx : lz) * 7 + y * 3 + (int) (g.hash() & 15), 3) != 0;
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
		if (islandSlot(seed, rx, rz) || gravityZone(seed, rx, rz) != null || isRingRegion(rx, rz) || Level7Shipwreck.isShipwreckRegion(seed, rx, rz)) return null;
		int k = (int) Math.floorMod(h, 6L);
		if (k > 2) return null;
		int cx = 40 + (int) Math.floorMod(h >>> 8, 81L);
		int cz = 40 + (int) Math.floorMod(h >>> 20, 81L);
		return switch (k) {
			case 0 -> new BoneLedge(LedgeKind.SKELETONS, cx, cz, 20 + (int) Math.floorMod(h >>> 32, 31L), h);
			case 1 -> new BoneLedge(LedgeKind.FISH, cx, cz, 48 + (int) Math.floorMod(h >>> 32, 31L), h);
			// B14 #15: a broad mound off the floor, its top in the midnight band
			default -> new BoneLedge(LedgeKind.MIDNIGHT, cx, cz, -170 + (int) Math.floorMod(h >>> 32, 41L), h);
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
		// the flank steepens with depth, so even a spur 300 tall stays inside its region
		double out = d - rim;
		int top = l.top() - (int) Math.ceil(out * LEDGE_SLOPE + out * out * 0.9) + rough;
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

	/** B14 #16: tar-and-rock mounds on the abyss floor, in one 32-block cell of five, wholly inside it. */
	static double abyssHeap(long seed, int x, int z) {
		// not under a bone ledge (same test as boneLedge, without its island and anomaly checks), nor the start
		int rx = regionCoord(x), rz = regionCoord(z);
		if (rx == 0 && rz == 0 || Math.floorMod(regionHash(seed ^ 0xB0E5L, rx, rz), 6L) <= 2 || Level7Shipwreck.isShipwreckRegion(seed, rx, rz)) return 0;
		long h = regionHash(seed ^ 0x4EA9L, Math.floorDiv(x, 32), Math.floorDiv(z, 32));
		if (Math.floorMod(h, 5) > 0) return 0;
		int r = 7 + (int) Math.floorMod(h >>> 8, 6L);
		int cx = r + (int) Math.floorMod(h >>> 16, (long) (32 - 2 * r)), cz = r + (int) Math.floorMod(h >>> 28, (long) (32 - 2 * r));
		double d = Math.hypot(Math.floorMod(x, 32) - cx, Math.floorMod(z, 32) - cz) / r;
		if (d >= 1) return 0;
		double k = 1 - d * d;
		return (6 + Math.floorMod(h >>> 40, 9L)) * k * k; // a smooth tar mound, not a cone
	}

	/** B14 #16: a few skeleton pieces worn down by the pressure, lying half-sunk in the abyss floor. */
	public static java.util.List<Placed> abyssBones(long seed, int rx, int rz) {
		long h = regionHash(seed ^ 0xAB15L, rx, rz);
		if (rx == 0 && rz == 0 || isRingRegion(rx, rz) || Math.floorMod(h, 3) != 0 || islandSlot(seed, rx, rz) || Level7Shipwreck.isShipwreckRegion(seed, rx, rz)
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
		if (rx == 0 && rz == 0 || isRingRegion(rx, rz) || islandSlot(seed, rx, rz) || gravityZone(seed, rx, rz) != null || Level7Shipwreck.isShipwreckRegion(seed, rx, rz)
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
		if (rx == 0 && rz == 0 || islandSlot(seed, rx, rz) || gravityZone(seed, rx, rz) != null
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
		Island is = island(seed, regionCoord(x), regionCoord(z));
		if (is != null) top = Math.max(top, Level7Islands.columnTop(is, localCoord(x), localCoord(z)));
		if (isStartRegion(x, z)) top = Math.max(top, HOUSE_ROOF_Y);
		if (gravityZone(seed, regionCoord(x), regionCoord(z)) != null) top = Math.max(top, MIRROR_Y + 1);
		// B22 the wreck's bow, funnels and mast stand up to y = 170 near its region's west side
		if (localCoord(x) <= 60 && Level7Shipwreck.isShipwreckRegion(seed, regionCoord(x), regionCoord(z))) top = Math.max(top, Level7Shipwreck.TOP_Y);
		return top;
	}

	/** Everything placed on an island: its cache, furniture and litter, region-local x / z with world y. */
	public static java.util.List<Placed> islandPieces(long seed, Island is) {
		return Level7Islands.pieces(is);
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

	/** The regular spaces of docs/5-樓層/014-Level7-深海恐懼症（結構與地標）.md, in its numbering (the fortress, #04, removed 2026-12-07). */
	public enum SpaceId {
		ENTRANCE_HOUSE(true), METAL_CABIN(true), ROCK_ISLAND(false),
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
		return EnumSet.of(SpaceId.ENTRANCE_HOUSE, SpaceId.METAL_CABIN, SpaceId.ROCK_ISLAND,
				SpaceId.GRAVITY_WATER_WALLS, SpaceId.GRAVITY_SEAM, SpaceId.START_SHELF_AND_CLIFF, SpaceId.DRIFT_WRECKAGE,
				SpaceId.JAWED_SKELETONS, SpaceId.BITTEN_FISH_BONES, SpaceId.SEAMOUNT_LEVEL8_CAVE, SpaceId.MIDNIGHT_BONE_FIELD,
				SpaceId.ABYSS_TAR_AND_FALSE_FLOOR, SpaceId.LEVEL9_RING, SpaceId.SURFACE_EXIT_LANDMARKS, SpaceId.UNDERWATER_EXIT_OBJECTS);
	}

	/** Room box {minX, maxX, minY, maxY, minZ, maxZ} in world coordinates, or null before the space exists. */
	public static int @Nullable [] spaceBounds(SpaceId space) {
		return switch (space) {
			case ENTRANCE_HOUSE -> new int[] {HOUSE_MIN, HOUSE_MAX, SLAB_Y, HOUSE_ROOF_Y, HOUSE_MIN, HOUSE_MAX};
			case METAL_CABIN -> new int[] {CABIN_MIN_X, CABIN_MAX_X, CABIN_FLOOR_Y, CABIN_ROOF_Y, CABIN_MIN_Z, CABIN_MAX_Z};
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
			// region-local: islands sit wherever their region's hash puts them (Level7LayoutTest checks each kind)
			case ROCK_ISLAND -> new int[] {0, REGION_SIZE - 1, SEA_TOP - 8, SEA_TOP + 48, 0, REGION_SIZE - 1};
			default -> null;
		};
	}

	/** Groups of real-size multi-block or 3D props in the space (rule 4 wants at least 3). */
	public static int propGroups(SpaceId space) {
		return switch (space) {
			case ENTRANCE_HOUSE -> HOUSE_PIECES.size();
			// bunk bed, folding chair, bookshelf, the stair with its hatch
			case METAL_CABIN -> 4;
			// each kind: its cache plus furniture or litter (reef: stash, ash, driftwood, bones; tower: locker, scrap,
			// lamp; house: chest, table, chair, bookcase; ceiling: cabinet, bookcase, table, chairs, lamp)
			case ROCK_ISLAND -> 4;
			// water wall, mirrored sea, the streams falling up into it, sideways boat(s)
			case GRAVITY_WATER_WALLS -> 4;
			// the shimmering sheet of shards, the two waters meeting, the rising streams above it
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

	/**
	 * The open abyss floor (2026-12-07 rework; the old short ripples read as rows of bumps): broad basins and rises,
	 * a few long ridges, rare trenches, some mid-size swell and a little grit so no 16 x 16 patch is flat. The wreck's
	 * region rises into a plateau that holds the hull where it always lay, near y = 10.
	 */
	static int deepFloorY(long seed, int x, int z) {
		double basin = fbm(seed ^ 0xBA51L, x, z, 260, 2) * 26;
		double ridge = Math.pow(Math.max(0, 1 - Math.abs(valueNoise(seed ^ 0x41D6EL, x, z, 150)) * 4), 2) * 34;
		double trench = Math.pow(Math.max(0, 1 - Math.abs(valueNoise(seed ^ 0x7E4C4L, x, z, 340)) * 14), 2) * -28;
		double swell = fbm(seed ^ 0x5E11L, x, z, 40, 2) * 11;
		double grit = fbm(seed ^ 0x6417L, x, z, 20, 2) * 10.0;
		double h = FLOOR_MEAN + basin + ridge + trench + swell + grit + boulder(seed, x, z);
		int rx = regionCoord(x), rz = regionCoord(z);
		if (Level7Shipwreck.isShipwreckRegion(seed, rx, rz)) {
			// the plateau: an irregular blob round the region's middle, flat-ish near y = 8..16, cliffs down to the abyss
			double dx = localCoord(x) - REGION_SIZE / 2.0, dz = localCoord(z) - REGION_SIZE / 2.0;
			double a = Math.atan2(dz, dx);
			double edge = 74 + 6 * Math.sin(3 * a + (seed & 7)) + 4 * Math.cos(5 * a - (seed >>> 3 & 7));
			double t = Math.clamp((edge + 14 - Math.hypot(dx, dz)) / 14, 0, 1);
			double top = 12 + fbm(seed ^ 0x9147L, x, z, 30, 2) * 4 + grit;
			h = h + (top - h) * (t * t * (3 - 2 * t));
		}
		// a soft bottom: the deepest trenches flatten out above the bedrock instead of being cut off flat
		double low = MIN_Y + 12;
		if (h < low) h = low - (low - h) * 0.5;
		return (int) Math.round(h + abyssHeap(seed, x, z));
	}

	/** Loose rock on the floor: in three 9-block cells of four, one rounded boulder 3-6 across and 1-4 high. */
	static double boulder(long seed, int x, int z) {
		long h = regionHash(seed ^ 0xB0D1L, Math.floorDiv(x, 9), Math.floorDiv(z, 9));
		if (Math.floorMod(h, 4) == 0) return 0;
		double r = 1.6 + (h >>> 8 & 15) / 15.0 * 1.6;
		double cx = 3 + (h >>> 16 & 7) * 0.45, cz = 3 + (h >>> 24 & 7) * 0.45;
		double d = Math.hypot(Math.floorMod(x, 9) - cx, Math.floorMod(z, 9) - cz) / r;
		return d >= 1 ? 0 : (1 + (h >>> 32 & 3)) * Math.sqrt(1 - d * d);
	}

	/** Smooth gradient noise, roughly -1..1, with the given cell size (stateless: hashed gradients, quintic blend). */
	static double valueNoise(long seed, int x, int z, int cell) {
		// each noise gets its own lattice offset, so no two octaves line up
		x += (int) (seed & 1023);
		z += (int) (seed >>> 10 & 1023);
		int gx = Math.floorDiv(x, cell), gz = Math.floorDiv(z, cell);
		double fx = (double) Math.floorMod(x, cell) / cell, fz = (double) Math.floorMod(z, cell) / cell;
		double sx = fx * fx * fx * (fx * (fx * 6 - 15) + 10), sz = fz * fz * fz * (fz * (fz * 6 - 15) + 10);
		double a = grad(seed, gx, gz, fx, fz), b = grad(seed, gx + 1, gz, fx - 1, fz);
		double c = grad(seed, gx, gz + 1, fx, fz - 1), d = grad(seed, gx + 1, gz + 1, fx - 1, fz - 1);
		return Math.clamp(((a + (b - a) * sx) * (1 - sz) + (c + (d - c) * sx) * sz) * 1.4, -1, 1);
	}

	private static double grad(long seed, int gx, int gz, double dx, double dz) {
		double angle = (regionHash(seed, gx, gz) >>> 11) * 0x1.0p-53 * Math.PI * 2;
		return Math.cos(angle) * dx + Math.sin(angle) * dz;
	}

	static double fbm(long seed, int x, int z, int cell, int octaves) {
		double sum = 0, amp = 1, norm = 0;
		for (int o = 0; o < octaves; o++) {
			sum += valueNoise(seed + o * 0x9E37L, x, z, Math.max(2, cell >> o)) * amp;
			norm += amp;
			amp *= 0.5;
		}
		return sum / norm;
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
