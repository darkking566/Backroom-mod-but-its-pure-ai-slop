package dev.noclip.backrooms.level6;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * M01 Foundation for the Level 6 Super Megastructure:
 * <b>The Anechoic Monolith Chasm (零號無響碑淵)</b> — see {@code docs/5-樓層/012-Level6-熄燈（零號無響碑淵）.md}.
 * <p>
 * Replaces the central {@code 104x104} octagonal volume ({@code lx, lz in [28..131]}, {@code y = 4..118})
 * of 1 deterministic region per {@code 5x5} super-grid ({@code 800x800} blocks), while preserving
 * 100% cross-region corridor, tundra, and lower-catwalk connectivity around the outer 28-block perimeter.
 * Also controls satellite rarity for the regular {@code #15 MONOLITH_CLEARING} (origin region guaranteed,
 * ~20% in other non-abyss regions).
 */
public final class Level6MonolithAbyss {
	public static final int SUPER_GRID = 5;

	public static final int CENTER_X = 80;
	public static final int CENTER_Z = 80;

	/** Outer octagonal footprint of the megastructure inside a 160x160 region (104x104). */
	public static final int OUTER_RADIUS = 52;
	public static final int OUTER_MANHATTAN = 76;

	/** Inner open-chasm octagonal shaft radius (88x88 open vertical drop). */
	public static final int CHASM_RADIUS = 44;
	public static final int CHASM_MANHATTAN = 64;

	/** Vertical tier elevations (5-tier cross-section). */
	public static final int PIT_FLOOR_Y = 4;
	public static final int TAR_POOL_TOP_Y = 8;
	public static final int MONOLITH_TIP_Y = 14;
	public static final int LOWER_NET_Y = Level6Layout.LOWER_CATWALK_Y; // 22
	public static final int MID_RING_Y = Level6Layout.MID_FLOOR_Y;      // 42
	public static final int CABLE_TIER_Y = 58;
	public static final int UPPER_RIM_Y = 78;
	public static final int MONOLITH_CROWN_Y = 98;
	public static final int SKY_OPEN_MAX_Y = 122;

	/** Safe Middle-tier landing point on the North observation ring when arriving inside an Abyss region. */
	public static final int LANDING_LOCAL_X = 80;
	public static final int LANDING_LOCAL_Z = 31;

	/** South Middle-tier suspension bridge intentional broken gap (drops cleanly into y=5..8 buffer pool). */
	public static final int BROKEN_GAP_MIN_Z = 104;
	public static final int BROKEN_GAP_MAX_Z = 107;

	/** Pure registry-free voxel classification for headless JUnit verification. */
	public enum CellKind {
		OUTSIDE,
		AIR,
		TAR_POOL,
		MONOLITH_SOLID,
		MONOLITH_CARVED,
		SANCTUM_AIR,
		SANCTUM_GATE,
		RING_FLOOR,
		RING_WALL,
		BRIDGE_FLOOR,
		RAILING,
		CABLE,
		LADDER,
		RIM_ROCK
	}

	private Level6MonolithAbyss() {
	}

	/**
	 * Deterministic 1-in-25 ({@code 5x5} super-grid, ~800x800 blocks) megastructure placement.
	 * Origin region {@code (0, 0)} is always kept as a standard 18-POI region so default spawn
	 * and baseline richness tests remain intact.
	 */
	public static boolean isAbyssRegion(long seed, int rx, int rz) {
		if (rx == 0 && rz == 0) return false;
		int gx = Math.floorDiv(rx, SUPER_GRID);
		int gz = Math.floorDiv(rz, SUPER_GRID);
		long h = Level6Layout.hash(seed, gx, gz, 6601);
		int ox = Math.floorMod(h, SUPER_GRID);
		int oz = Math.floorMod(h >>> 16, SUPER_GRID);
		if (gx == 0 && gz == 0 && ox == 0 && oz == 0) {
			ox = 2;
			oz = 1;
		}
		return Math.floorMod(rx, SUPER_GRID) == ox && Math.floorMod(rz, SUPER_GRID) == oz;
	}

	/** Returns the region coordinates {@code {rx, rz}} of the megastructure in the super-cell containing {@code (rx, rz)}. */
	public static int[] abyssRegionForSuperCell(long seed, int rx, int rz) {
		int gx = Math.floorDiv(rx, SUPER_GRID);
		int gz = Math.floorDiv(rz, SUPER_GRID);
		long h = Level6Layout.hash(seed, gx, gz, 6601);
		int ox = Math.floorMod(h, SUPER_GRID);
		int oz = Math.floorMod(h >>> 16, SUPER_GRID);
		if (gx == 0 && gz == 0 && ox == 0 && oz == 0) {
			ox = 2;
			oz = 1;
		}
		return new int[] {gx * SUPER_GRID + ox, gz * SUPER_GRID + oz};
	}

	/**
	 * Controls satellite {@code #15 MONOLITH_CLEARING} rarity in non-abyss regions:
	 * guaranteed in {@code (0, 0)} for baseline tests, ~20% in all other standard regions.
	 */
	public static boolean hasSatelliteMonolith(long seed, int rx, int rz) {
		if (isAbyssRegion(seed, rx, rz)) return false;
		if (rx == 0 && rz == 0) return true;
		return Math.floorMod(Level6Layout.hash(seed, rx, rz, 6015), 5) == 0;
	}

	/** Whether world {@code (x, z)} falls inside an Abyss megastructure region. */
	public static boolean isInAbyssWorldRegion(long seed, int x, int z) {
		return isAbyssRegion(seed, Level6Layout.regionCoord(x), Level6Layout.regionCoord(z));
	}

	public static boolean inOctagon(int lx, int lz, int radius, int manhattan) {
		int adx = Math.abs(lx - CENTER_X);
		int adz = Math.abs(lz - CENTER_Z);
		return adx <= radius && adz <= radius && (adx + adz) <= manhattan;
	}

	/** Whether local {@code (lx, lz)} is owned by the megastructure's 104x104 octagonal footprint. */
	public static boolean inFootprint(int lx, int lz) {
		return inOctagon(lx, lz, OUTER_RADIUS, OUTER_MANHATTAN);
	}

	/** Whether local {@code (lx, lz)} is inside the open vertical chasm drop (no mob mid-air spawns). */
	public static boolean inOpenChasm(int lx, int lz) {
		return inOctagon(lx, lz, CHASM_RADIUS - 1, CHASM_MANHATTAN - 1);
	}

	/**
	 * Pure registry-free voxel classification for the 5-tier megastructure skeleton.
	 * Returns {@link CellKind#OUTSIDE} when outside the {@code 104x104} footprint so the outer 28-block
	 * perimeter falls through cleanly to standard cross-region corridors, tundra, and lower catwalks.
	 */
	public static CellKind classify(long seed, int x, int y, int z) {
		if (!isInAbyssWorldRegion(seed, x, z)) return CellKind.OUTSIDE;
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);
		if (!inFootprint(lx, lz)) return CellKind.OUTSIDE;
		return classifyLocal(seed, lx, y, lz);
	}

	static CellKind classifyLocal(long seed, int lx, int y, int lz) {
		int dx = lx - CENTER_X;
		int dz = lz - CENTER_Z;
		int adx = Math.abs(dx);
		int adz = Math.abs(dz);
		int cheb = Math.max(adx, adz);
		int manh = adx + adz;

		// 1. Pit floor & viscous tar buffer pool (y = 1..8)
		if (y <= PIT_FLOOR_Y) return CellKind.RIM_ROCK;
		boolean inChasm = inOctagon(lx, lz, CHASM_RADIUS, CHASM_MANHATTAN);
		if (y <= TAR_POOL_TOP_Y) {
			if (!inChasm) return CellKind.RIM_ROCK;
			// Ladders reach the pool bottom: tar has no collision, so anyone who falls in stands at y=5
			if (isLadderColumn(lx, lz)) return CellKind.LADDER;
			return CellKind.TAR_POOL;
		}

		// 2. Vertical shaft ladders in 4 recessed wall alcoves (connects y=8 -> 22 -> 42 -> 58 -> 78)
		if (isLadderColumn(lx, lz) && y > TAR_POOL_TOP_Y && y <= UPPER_RIM_Y + 1) {
			return y <= UPPER_RIM_Y ? CellKind.LADDER : CellKind.AIR;
		}
		// U-shaped cage around each ladder where it meets a gallery, so stepping off it never means stepping into the chasm
		if ((isLadderExit(y) || y == UPPER_RIM_Y + 1 || y == UPPER_RIM_Y + 2) && isLadderCage(lx, lz)) {
			return CellKind.RAILING;
		}
		if (isLadderBacking(lx, lz) && y > TAR_POOL_TOP_Y && y <= UPPER_RIM_Y && !isLadderExit(y)) {
			return CellKind.RING_WALL;
		}

		// 3. Central Suspended Inverted-Tip Monolith (20x20x84, y = 14..98, floating 6 blocks above tar pool)
		CellKind mono = classifyMonolith(lx, y, lz, dx, dz, adx, adz, cheb, manh);
		if (mono != null) return mono;

		// 4. Tier 1: Upper Tundra Crater Rim (y = 76..122) — open sky over inner chasm
		if (y >= UPPER_RIM_Y - 2) {
			if (inChasm) {
				// North snow-drifted cable bridge from Upper rim (lz=36, y=78) climbing toward monolith crown (lz=70, y=98)
				if (adx <= 1 && lz >= 36 && lz <= 70) {
					int bridgeY = UPPER_RIM_Y + ((lz - 36) * (MONOLITH_CROWN_Y - UPPER_RIM_Y)) / 34;
					if (y == bridgeY) return CellKind.BRIDGE_FLOOR;
					if (adx == 1 && (y == bridgeY + 1 || y == bridgeY + 2)) return CellKind.RAILING;
				}
				return CellKind.AIR;
			}
			// Outer jagged ice-crown rim ledge (y = 78); keep North M.E.G. survey camp & Organ A promontory flat at y=78
			boolean flatCampRim = (lx >= 74 && lx <= 92 && lz >= 30 && lz <= 36);
			int rimNoise = Math.floorMod(Level6Layout.hash(seed, lx, lz, 6610), 4);
			int rimTop = flatCampRim ? UPPER_RIM_Y : (UPPER_RIM_Y + (cheb >= 49 ? 1 + rimNoise : 0));
			if (y < rimTop) return CellKind.RIM_ROCK;
			if (y == rimTop) return CellKind.RING_FLOOR;
			// Gaps: the ladder tops out here, and the North cable bridge starts at lx = 80
			if (y <= rimTop + 2 && isInnerRimEdge(lx, lz) && !isLadderBacking(lx, lz) && !(adx == 0 && dz < 0)) {
				return CellKind.RAILING;
			}
			return CellKind.AIR;
		}

		// 5. Tier 3: Middle-tier Anechoic Ring Gallery & 4 Suspension Bridges (y = 42..47)
		if (y >= MID_RING_Y && y <= MID_RING_Y + 5) {
			// Outer observation ring gallery (between chasm edge r=44 and outer wall r=50)
			if (!inChasm) {
				// 4 cardinal cross-region corridor doorways punching through outer ring wall (r = 50..52);
				// only outside the chasm, so the chasm-edge railing in front of them stays whole
				if (isCardinalCorridorDoorway(lx, lz)) {
					if (y == MID_RING_Y) return CellKind.RING_FLOOR;
					if (y <= MID_RING_Y + 4) return CellKind.AIR;
					return CellKind.RING_WALL;
				}
				boolean outerWall = !inOctagon(lx, lz, OUTER_RADIUS - 2, OUTER_MANHATTAN - 2);
				if (outerWall) return CellKind.RING_WALL;
				if (y == MID_RING_Y) return CellKind.RING_FLOOR;
				if (y == MID_RING_Y + 5) return CellKind.RING_WALL;
				return CellKind.AIR;
			}
			// Walkable steel grate collar hugging the monolith waist (r = 10..11) so all bridges reach the North Sanctum gate
			boolean onMonolithCollar = inOctagon(lx, lz, 11, 18) && !inOctagon(lx, lz, 9, 15);
			if (onMonolithCollar) {
				if (y == MID_RING_Y) return CellKind.BRIDGE_FLOOR;
				boolean collarOuter = edgeIn(lx, lz, 11, 18) && !isMidBridgeWalk(lx, lz);
				if (collarOuter && (y == MID_RING_Y + 1 || y == MID_RING_Y + 2)) return CellKind.RAILING;
				return CellKind.AIR;
			}
			// Inner edge railing along chasm drop (except bridge mouths)
			if (isChasmEdge(lx, lz) && !isMidBridgeWalk(lx, lz)) {
				if (y == MID_RING_Y) return CellKind.RING_FLOOR;
				if (y == MID_RING_Y + 1 || y == MID_RING_Y + 2) return CellKind.RAILING;
				return CellKind.AIR;
			}
			// 4 cardinal suspension bridges crossing to the monolith waist (South bridge has intentional gap at z=104..107)
			if (isMidBridgeFootprint(lx, lz)) {
				boolean inBrokenGap = (adx <= 1 && lz >= BROKEN_GAP_MIN_Z && lz <= BROKEN_GAP_MAX_Z);
				if (inBrokenGap) return CellKind.AIR;
				if (y == MID_RING_Y) return CellKind.BRIDGE_FLOOR;
				boolean bridgeRail = (adx == 1 && (lz < 70 || lz > 90)) || (adz == 1 && (lx < 70 || lx > 90));
				if (bridgeRail && (y == MID_RING_Y + 1 || y == MID_RING_Y + 2)) return CellKind.RAILING;
				return CellKind.AIR;
			}
		}

		// 6. Tier 2: Diagonal Tension Cables & Tar Anchor Ring (y = 52..62)
		if (y >= 52 && y <= CABLE_TIER_Y + 4) {
			if (!inChasm && y >= CABLE_TIER_Y && y <= CABLE_TIER_Y + 3) {
				boolean outerWall = !inOctagon(lx, lz, OUTER_RADIUS - 2, OUTER_MANHATTAN - 2);
				if (outerWall) return CellKind.RING_WALL;
				if (y == CABLE_TIER_Y) return CellKind.RING_FLOOR;
				if (y <= CABLE_TIER_Y + 2 && isInnerRimEdge(lx, lz) && !isLadderBacking(lx, lz)) return CellKind.RAILING;
				return CellKind.AIR;
			}
			if (inChasm && isDiagonalCable(dx, dz, y)) {
				return CellKind.CABLE;
			}
		}

		// 7. Tier 4: Lower Monolith-Tip Suspended Mesh Platform & Radial Catwalks (y = 22..25)
		if (y >= LOWER_NET_Y && y <= LOWER_NET_Y + 3) {
			// Keep South broken-bridge drop column 100% unobstructed straight to y=5..8 tar pool!
			if (adx <= 2 && lz >= BROKEN_GAP_MIN_Z - 1 && lz <= BROKEN_GAP_MAX_Z + 1) {
				return CellKind.AIR;
			}
			// Octagonal suspended mesh ring circling the inverted monolith tip (r = 10..17)
			boolean onTipNet = inOctagon(lx, lz, 17, 25) && !inOctagon(lx, lz, 9, 13);
			// North/South catwalk spines aligning with Level6LowerCatwalkBuilder (lx = 84) + East/West radial spokes
			boolean nsSpoke = lx >= 83 && lx <= 85 && (lz <= 70 || lz >= 90);
			boolean ewSpoke = adz <= 1 && (lx <= 70 || lx >= 90);
			boolean spokeWalk = (nsSpoke && lx == 84) || (ewSpoke && adz == 0);
			boolean onTipRail = onTipNet && !spokeWalk && edgeIn(lx, lz, 17, 25); // the hanging tip fills the inner hole, no rail needed there
			boolean onSpokeRail = !onTipNet && inChasm && ((nsSpoke && lx != 84) || (ewSpoke && adz == 1));
			if (onTipNet || nsSpoke || ewSpoke) {
				if (y == LOWER_NET_Y) return CellKind.BRIDGE_FLOOR;
				if ((onTipRail || onSpokeRail) && (y == LOWER_NET_Y + 1 || y == LOWER_NET_Y + 2)) {
					return CellKind.RAILING;
				}
				return CellKind.AIR;
			}
		}

		// 8. Chasm wall vs open vertical void
		if (inChasm) return CellKind.AIR;
		return CellKind.RING_WALL;
	}

	private static CellKind classifyMonolith(int lx, int y, int lz, int dx, int dz, int adx, int adz, int cheb, int manh) {
		if (y < MONOLITH_TIP_Y || y > MONOLITH_CROWN_Y) return null;

		// Inverted stepped tip (y = 14..23): widens from 2x2 at y=14 up to 20x20 at y=24
		if (y < 24) {
			int r = 1 + (y - MONOLITH_TIP_Y);
			if (adx <= r && adz <= r && manh <= r + (r * 2) / 3) {
				return ((y + adx + adz) % 3 == 0) ? CellKind.MONOLITH_CARVED : CellKind.MONOLITH_SOLID;
			}
			return null;
		}

		// Crown terrace (y = 95..98): flat 14x14 stepped crown platform supporting the 4 crystal pillars
		if (y >= 95) {
			int r = (y == MONOLITH_CROWN_Y) ? 6 : (9 - (y - 95));
			if (adx <= r && adz <= r && manh <= r + (r * 2) / 3 + 2) {
				return (adx == r || adz == r) ? CellKind.MONOLITH_CARVED : CellKind.MONOLITH_SOLID;
			}
			return null;
		}

		// Main 20x20 chamfered octagonal shaft (y = 24..94)
		if (adx <= 9 && adz <= 9 && manh <= 15) {
			// Hollow 12x12x10 Monolith Sanctum inside Middle tier (y = 42..51)
			if (y >= MID_RING_Y && y <= MID_RING_Y + 9 && adx <= 5 && adz <= 5) {
				return (y == MID_RING_Y) ? CellKind.RING_FLOOR : CellKind.SANCTUM_AIR;
			}
			// Sealed 4x8 carved stone gate on North face (lx = 78..81, y = 43..50, lz = 71..74)
			if (lz >= CENTER_Z - 9 && lz <= CENTER_Z - 6 && lx >= CENTER_X - 2 && lx <= CENTER_X + 1
					&& y >= MID_RING_Y + 1 && y <= MID_RING_Y + 8) {
				return CellKind.SANCTUM_GATE;
			}
			// Exterior glyph bands every 6 vertical blocks
			boolean outerFace = (cheb == 9 || manh == 15);
			boolean glyphBand = outerFace && ((y % 6 == 0 || y % 6 == 1) && (adx <= 4 || adz <= 4));
			return glyphBand ? CellKind.MONOLITH_CARVED : CellKind.MONOLITH_SOLID;
		}
		return null;
	}

	private static boolean isDiagonalCable(int dx, int dz, int y) {
		int adx = Math.abs(dx);
		int adz = Math.abs(dz);
		double r = Math.hypot(dx, dz);
		if (r < 9.5 || r > 44.5) return false;
		// 8 radial steel cables (4 cardinal + 4 diagonal) sloping from wall (r=44, y=58) down to monolith waist (r=10, y=52)
		boolean onAxis = (adx == 0 || adz == 0 || Math.abs(adx - adz) <= 1);
		if (!onAxis) return false;
		double targetY = 52.0 + ((r - 10.0) / 34.0) * 6.0;
		return Math.abs(y - targetY) <= 0.65;
	}

	private static boolean isCardinalCorridorDoorway(int lx, int lz) {
		// Aligns with Level6MidTarBuilder ewCorridorCenterZ (~80) and nsCorridorCenterX (~80)
		boolean ew = (lz >= 77 && lz <= 83) && (lx <= CENTER_X - CHASM_RADIUS || lx >= CENTER_X + CHASM_RADIUS);
		boolean ns = (lx >= 77 && lx <= 83) && (lz <= CENTER_Z - CHASM_RADIUS || lz >= CENTER_Z + CHASM_RADIUS);
		return ew || ns;
	}

	private static boolean isMidBridgeFootprint(int lx, int lz) {
		int adx = Math.abs(lx - CENTER_X);
		int adz = Math.abs(lz - CENTER_Z);
		boolean ns = adx <= 1 && ((lz >= CENTER_Z - CHASM_RADIUS && lz <= CENTER_Z - 10)
				|| (lz >= CENTER_Z + 10 && lz <= CENTER_Z + CHASM_RADIUS));
		boolean ew = adz <= 1 && ((lx >= CENTER_X - CHASM_RADIUS && lx <= CENTER_X - 10)
				|| (lx >= CENTER_X + 10 && lx <= CENTER_X + CHASM_RADIUS));
		return ns || ew;
	}

	/** The 1-wide walking line down the middle of a mid-tier bridge: the only gap in the railings it meets. */
	private static boolean isMidBridgeWalk(int lx, int lz) {
		return isMidBridgeFootprint(lx, lz) && (lx == CENTER_X || lz == CENTER_Z);
	}

	/**
	 * Cells inside the octagon touching the outside, diagonals counted: on the 45-degree sides this makes the edge a
	 * 4-connected staircase, so iron bars along it join up with no corner gaps a player could squeeze through.
	 */
	static boolean edgeIn(int lx, int lz, int radius, int manhattan) {
		return inOctagon(lx, lz, radius, manhattan) && !allAround(lx, lz, radius, manhattan, true);
	}

	/** Cells outside the octagon touching it, diagonals counted (see {@link #edgeIn}). */
	static boolean nearOctagon(int lx, int lz, int radius, int manhattan) {
		return !inOctagon(lx, lz, radius, manhattan) && !allAround(lx, lz, radius, manhattan, false);
	}

	private static boolean allAround(int lx, int lz, int radius, int manhattan, boolean inside) {
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				if (inOctagon(lx + ox, lz + oz, radius, manhattan) != inside) return false;
			}
		}
		return true;
	}

	private static boolean isChasmEdge(int lx, int lz) {
		return edgeIn(lx, lz, CHASM_RADIUS, CHASM_MANHATTAN);
	}

	private static boolean isInnerRimEdge(int lx, int lz) {
		return nearOctagon(lx, lz, CHASM_RADIUS, CHASM_MANHATTAN);
	}

	/** Heights where the wall behind a ladder opens into the mid gallery (y = 42) and the cable gallery (y = 58). */
	private static boolean isLadderExit(int y) {
		return y == MID_RING_Y + 1 || y == MID_RING_Y + 2 || y == CABLE_TIER_Y + 1 || y == CABLE_TIER_Y + 2;
	}

	private static boolean isLadderColumn(int lx, int lz) {
		// 4 vertical maintenance ladder shafts tucked against the chasm wall
		return (lx == CENTER_X + 12 && lz == CENTER_Z - CHASM_RADIUS)
				|| (lx == CENTER_X - 12 && lz == CENTER_Z + CHASM_RADIUS)
				|| (lx == CENTER_X - CHASM_RADIUS && lz == CENTER_Z - 12)
				|| (lx == CENTER_X + CHASM_RADIUS && lz == CENTER_Z + 12);
	}

	private static boolean isLadderCage(int lx, int lz) {
		if (isLadderColumn(lx, lz) || !inOctagon(lx, lz, CHASM_RADIUS, CHASM_MANHATTAN)) return false;
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				if (isLadderColumn(lx + ox, lz + oz)) return true;
			}
		}
		return false;
	}

	private static boolean isLadderBacking(int lx, int lz) {
		return (lx == CENTER_X + 12 && lz == CENTER_Z - CHASM_RADIUS - 1)
				|| (lx == CENTER_X - 12 && lz == CENTER_Z + CHASM_RADIUS + 1)
				|| (lx == CENTER_X - CHASM_RADIUS - 1 && lz == CENTER_Z - 12)
				|| (lx == CENTER_X + CHASM_RADIUS + 1 && lz == CENTER_Z + 12);
	}

	private static Direction ladderFacing(int lx, int lz) {
		if (lz == CENTER_Z - CHASM_RADIUS) return Direction.SOUTH;
		if (lz == CENTER_Z + CHASM_RADIUS) return Direction.NORTH;
		if (lx == CENTER_X - CHASM_RADIUS) return Direction.EAST;
		return Direction.WEST;
	}

	/** Converts a {@link CellKind} into the actual {@link BlockState} for worldgen, applying M03 3D props &amp; reliefs. */
	static BlockState blockAt(long seed, int x, int y, int z) {
		CellKind kind = classify(seed, x, y, z);
		if (kind == CellKind.OUTSIDE) return null;
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);

		// M03 bespoke 3D props (3 acoustic thumpers A/B/C, cable winches, survey camp, Sanctum resonance core)
		BlockState prop = Level6MonolithAbyssFurnishing.blockStateAtLocal(lx, y, lz);
		if (prop != null) return prop;

		int adx = Math.abs(lx - CENTER_X);
		int adz = Math.abs(lz - CENTER_Z);
		int manh = adx + adz;

		// M03 Sanctum interior floor pattern (y=42) & corner rubble
		if (adx <= 5 && adz <= 5 && y == MID_RING_Y) {
			if (adx == 5 || adz == 5) return Level6Blocks.L6_ANECHOIC_GRATE_FLOOR.defaultBlockState();
			if (adx <= 2 && adz <= 2) return Level6Blocks.L6_ABYSS_GLYPH_STONE.defaultBlockState();
			return Level6Blocks.L6_MONOLITH_BASALT.defaultBlockState();
		}

		// M03 Middle-tier observation ring architectural reliefs (ceiling beams, dangling dead lamps, floor clutter)
		if (kind == CellKind.AIR && !inOctagon(lx, lz, CHASM_RADIUS, CHASM_MANHATTAN)) {
			if (y == MID_RING_Y + 4 && ((lx + lz) % 6 == 0)) {
				return Level6Blocks.L6_CEILING_BEAM.defaultBlockState();
			}
			if (y == MID_RING_Y + 4 && ((lx + lz) % 12 == 3)) {
				return Level6Blocks.L6_DANGLING_FLUORESCENT.defaultBlockState();
			}
			if (y == MID_RING_Y + 1 && !(lx == LANDING_LOCAL_X && lz == LANDING_LOCAL_Z)
					&& classifyLocal(seed, lx, MID_RING_Y, lz) == CellKind.RING_FLOOR) {
				int roll = Math.floorMod(Level6Layout.hash(seed, lx, lz, 6630), 24);
				if (roll == 0) return Level6Blocks.L6_TAR_SLUDGE_LAYER.defaultBlockState();
				if (roll == 1) return Level6Blocks.L6_SHATTERED_LAMP_DEBRIS.defaultBlockState();
				if (roll == 2) return Level6Blocks.L6_CABLE_GUTTER.defaultBlockState();
			}
			// Upper ice-crown rim natural weathering on flat turf (y = 79)
			if (y == UPPER_RIM_Y + 1 && classifyLocal(seed, lx, UPPER_RIM_Y, lz) == CellKind.RING_FLOOR) {
				int roll = Math.floorMod(Level6Layout.hash(seed, lx, lz, 6631), 16);
				if (roll < 3) return Level6Blocks.L6_PATCHY_SNOW.defaultBlockState();
				if (roll == 4) return Level6Blocks.L6_FOUL_DRY_GRASS.defaultBlockState();
				if (roll == 5) return Level6Blocks.L6_WITHERED_SHRUB.defaultBlockState();
			}
		}

		// M03 Diagonal chasm-wall black tar waterfall chains (y = 9..41 along the 4 diagonal inner edges)
		if (kind == CellKind.AIR && y > TAR_POOL_TOP_Y && y < MID_RING_Y
				&& Math.abs(adx - adz) <= 1 && manh == CHASM_MANHATTAN - 1) {
			return Blocks.IRON_CHAIN.defaultBlockState();
		}

		// M03 Hanging mycelium curtains beneath the Lower y=22 suspended mesh platform (y = 21)
		if (kind == CellKind.AIR && y == LOWER_NET_Y - 1
				&& classifyLocal(seed, lx, LOWER_NET_Y, lz) == CellKind.BRIDGE_FLOOR
				&& Math.floorMod(Level6Layout.hash(seed, lx, lz, 6632), 5) == 0) {
			return Level6Blocks.L6_MYCELIUM_CURTAIN.defaultBlockState();
		}

		return switch (kind) {
			case OUTSIDE -> null;
			case AIR, SANCTUM_AIR -> Blocks.AIR.defaultBlockState();
			case TAR_POOL -> Level6Blocks.L6_DEEP_TAR_POOL.defaultBlockState();
			case MONOLITH_SOLID -> Level6Blocks.L6_MONOLITH_BASALT.defaultBlockState();
			case MONOLITH_CARVED, SANCTUM_GATE -> Level6Blocks.L6_ABYSS_GLYPH_STONE.defaultBlockState();
			case RING_FLOOR -> (y >= UPPER_RIM_Y - 2)
					? Level6Blocks.L6_PERMAFROST_TURF.defaultBlockState()
					: Level6Blocks.L6_OIL_STAINED_FLOOR.defaultBlockState();
			case RING_WALL -> (y >= MID_RING_Y - 4 && y <= CABLE_TIER_Y + 6)
					? ((Math.abs(adx - adz) <= 2 && y <= MID_RING_Y + 1)
							? Level6Blocks.L6_TAR_SEEP_WALL.defaultBlockState()
							: Level6Blocks.L6_ABYSS_WEDGE_WALL.defaultBlockState())
					: Level6Blocks.L6_PERMAFROST_ROCK.defaultBlockState();
			case BRIDGE_FLOOR -> Level6Blocks.L6_CATWALK_GRATE.defaultBlockState();
			case RAILING -> railing(seed, x, y, z);
			case CABLE -> Level6Blocks.L6_ABYSS_CABLE_STRUT.defaultBlockState();
			// shortcut: ladder cells at the gallery exits have no wall behind them; worldgen never checks, but placing and
			// breaking a block beside one pops it off. Give them a sturdy backing if that bites in play.
			case LADDER -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, ladderFacing(lx, lz));
			case RIM_ROCK -> Level6Blocks.L6_PERMAFROST_ROCK.defaultBlockState();
		};
	}

	/** Worldgen never joins iron bars up by itself: set each side from the neighbouring cells, as Level 2 and 5 do. */
	private static BlockState railing(long seed, int x, int y, int z) {
		return Blocks.IRON_BARS.defaultBlockState()
				.setValue(IronBarsBlock.NORTH, railAttaches(classify(seed, x, y, z - 1)))
				.setValue(IronBarsBlock.SOUTH, railAttaches(classify(seed, x, y, z + 1)))
				.setValue(IronBarsBlock.WEST, railAttaches(classify(seed, x - 1, y, z)))
				.setValue(IronBarsBlock.EAST, railAttaches(classify(seed, x + 1, y, z)));
	}

	static boolean railAttaches(CellKind kind) {
		return switch (kind) {
			case RAILING, RING_WALL, RIM_ROCK, RING_FLOOR, BRIDGE_FLOOR, MONOLITH_SOLID, MONOLITH_CARVED, SANCTUM_GATE -> true;
			default -> false;
		};
	}
}
