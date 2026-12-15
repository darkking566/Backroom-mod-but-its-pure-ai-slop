package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.level9.Level9Layout.Street;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.Nullable;

/**
 * Level 9's settlements on the streets (四.8), each tailored to its faction on two front lots of a suburb street:
 * <ul>
 *   <li>Site 9.3 ({@code S93}): fortified concrete outpost with tactical sandbag yard, divided security hall,
 *       dorm/medic bay, armory shelves, and the steel door to M.E.G.'s headquarters;</li>
 *   <li>Ninth Medical Center ({@code CLINIC}): white-trimmed clinic with rain canopy, red-cross emblem, reception hall,
 *       curtained sickbed wards with IV stands, and a dedicated glass research lab;</li>
 *   <li>Village Shop ({@code SHOP}): timber veranda market with three stocked vendor stalls, special-order rear desk,
 *       and corner lounge bar;</li>
 *   <li>A.E.G. Outpost ({@code AEG}): concrete + red/black steel-banded armed patrol post with rooftop searchlights,
 *       iron perimeter bars, dual radios, and gear racks;</li>
 *   <li>Site 9.4 Ruin ({@code S94}): breached concrete administrative ruin above an airtight-bulkheaded underground lab;</li>
 *   <li>Cannibals' Fake Shelter ({@code CANNIBAL}): warm residential facade & cozy dining area concealing a stainless
 *       meat freezer and glowing formalin eye jars in the back kitchen corner;</li>
 *   <li>Treehouse Bar ({@code TREEHOUSE}), Site 9.5 ({@code MEGCN}), and Demon's Dawn ({@code DAWN}).</li>
 * </ul>
 * <p>Lot coordinates as in Level9Houses: u along the street from the first lot's start, v away from it, dy up from floor.
 * All stand-ins here are vanilla blocks mapped to {@code l9_*} blocks by {@link Level9ChunkGenerator#placed}.
 */
final class Level9Places {
	static final int REGION = 3;
	static final int FIRST_LOT = 2, W = 2 * Level9Layout.LOT_W, D = Level9Layout.LOT_D, H = 16;
	/** The tree house's room (walls included) and the height of its floor; the trunk's two by two at TRUNK_U, TRUNK_V. */
	static final int TU0 = 9, TU1 = 22, TV0 = 8, TV1 = 19, UP = 5, TRUNK_U = 15, TRUNK_V = 13;
	/** Site 9.4's lab under the building: its depth, and the ladder shaft down at (SHAFT_U, BV1 - 1). */
	static final int LAB_DEPTH = 6, SHAFT_U = 8;
	/** The two outsides' walls: Site 9.5's grey ring, Demon's Dawn's black one (both closed, 四.8). */
	static final int FORT_H = 8, DAWN_H = 11;
	static final BlockState FORT_WALL = Blocks.TUFF_BRICKS.defaultBlockState(), FORT_GATE = Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
			SEARCHLIGHT = Blocks.SEA_LANTERN.defaultBlockState(), DAWN_WALL = Blocks.DEEPSLATE_BRICKS.defaultBlockState(),
			DAWN_SPIRE = Blocks.BLACKSTONE.defaultBlockState(), DAWN_GATE = Blocks.DARK_OAK_PLANKS.defaultBlockState(),
			PUMPKIN = Blocks.JACK_O_LANTERN.defaultBlockState(), DAWN_GLOW = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
	/** The building (walls included), its wall height, the doorway's u, the HQ door's u in the back wall. */
	static final int BU0 = 5, BU1 = 26, BV0 = 10, BV1 = 21, WALL = 4, DOORWAY = 15, HQ_U = 15;

	// Plan stand-ins (swapped for l9_* / BackroomsProps in Level9ChunkGenerator.placed)
	static final BlockState FENCE = Level9Houses.POST, CONCRETE = Blocks.TUFF_BRICKS.defaultBlockState(), FLOOR = Level9Houses.TILE;
	static final BlockState AEG_PANEL = Blocks.RED_NETHER_BRICKS.defaultBlockState();
	static final BlockState GOTHIC_ARCH = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
	static final BlockState HQ_DOOR = Blocks.IRON_DOOR.defaultBlockState();
	static final BlockState BARREL = Blocks.BARREL.defaultBlockState(),
			MEDIC = Blocks.CHERRY_FENCE_GATE.defaultBlockState(),
			SORTING = Blocks.CRAFTING_TABLE.defaultBlockState(),
			RADIO = Blocks.BIRCH_FENCE_GATE.defaultBlockState(),
			DESK = Blocks.OAK_FENCE_GATE.defaultBlockState(),
			CURTAIN_STAND = Blocks.JUNGLE_FENCE_GATE.defaultBlockState(),
			IV_STAND = Blocks.ACACIA_FENCE_GATE.defaultBlockState(),
			SHELF = Blocks.BAMBOO_FENCE_GATE.defaultBlockState(),
			SANDBAG = Blocks.MANGROVE_FENCE_GATE.defaultBlockState(),
			BAR_COUNTER = Blocks.CRIMSON_FENCE_GATE.defaultBlockState(),
			BOTTLE_RACK = Blocks.WARPED_FENCE_GATE.defaultBlockState(),
			TARGET = Blocks.TARGET.defaultBlockState(),
			DUMMY = Blocks.HAY_BLOCK.defaultBlockState(),
			LAB = Blocks.CHERRY_FENCE_GATE.defaultBlockState();
	static final BlockState CLINIC_TRIM = Blocks.SMOOTH_QUARTZ.defaultBlockState(),
			CLINIC_CROSS = Blocks.CONCRETE.red().defaultBlockState();
	/** The medical center's sickbeds down the side walls: the v of each pair. */
	static final int[] SICKBEDS = {15, 17};

	/** The cannibals' tells (decision 7): 2-block tall stainless freezer and glowing eye jars in back kitchen corner. */
	static final int FREEZER_U = BU1 - 1, FREEZER_V = BV1 - 1, JARS_U = BU1 - 3;
	static final BlockState FREEZER = Blocks.FURNACE.defaultBlockState(),
			FREEZER_TOP = Blocks.ENDER_CHEST.defaultBlockState(),
			JAR = Blocks.PALE_OAK_FENCE_GATE.defaultBlockState();

	enum Kind { S93, CLINIC, SHOP, TREEHOUSE, AEG, S94, MEGCN, DAWN, CANNIBAL }

	/** The kinds every region has; the rest (四.8: 比較遠的街區群) stand in one region of each two by two. */
	static final java.util.List<Kind> NEAR = java.util.List.of(Kind.S93, Kind.CLINIC, Kind.SHOP, Kind.TREEHOUSE, Kind.AEG);

	static boolean far(Kind kind) {
		return !NEAR.contains(kind);
	}

	/** The kinds region (ri, rj) has, in the order they take its street sides. */
	static java.util.List<Kind> kinds(long seed, int ri, int rj) {
		java.util.List<Kind> out = new java.util.ArrayList<>(NEAR);
		for (Kind k : Kind.values()) {
			if (!far(k)) continue;
			long h = Level9Layout.hash(seed, Math.floorDiv(ri, 2), Math.floorDiv(rj, 2), 95 + k.ordinal());
			if (Math.floorMod(h, 4L) == (Math.floorMod(ri, 2) * 2 + Math.floorMod(rj, 2))) out.add(k);
		}
		return out;
	}

	/** One settlement: what it is and the street side whose lots {@link #FIRST_LOT} and the next it stands on. */
	record Place(Kind kind, boolean vertical, int line, int seg, int side) {
		Street street() {
			return new Street(vertical, line, seg, Level9Layout.LOT_NEAR + D / 2.0, side, 0, true);
		}

		/** World {x, z} of lot coordinates. */
		int[] world(int u, int v) {
			return street().world(Level9Layout.LOT_NEAR + v, Level9Layout.LOT_FROM + FIRST_LOT * Level9Layout.LOT_W + u);
		}

		/** Lot coordinates {u, v} of a world spot (any spot: they may be out of the outpost). */
		int[] local(int x, int z) {
			int across = vertical ? x : z, at = vertical ? z : x, lineAt = line * Level9Layout.CELL;
			int offset = side > 0 ? across - lineAt : lineAt - 1 - across;
			return new int[] {at - seg * Level9Layout.CELL - Level9Layout.LOT_FROM - FIRST_LOT * Level9Layout.LOT_W,
					offset - Level9Layout.LOT_NEAR};
		}

		boolean grounds(int x, int z) {
			int[] l = local(x, z);
			return l[0] >= 0 && l[0] < W && l[1] >= -Level9Layout.LOT_NEAR && l[1] < D;
		}

		boolean inside(int x, int z) {
			int[] l = local(x, z);
			if (kind == Kind.TREEHOUSE) return l[0] > TU0 && l[0] < TU1 && l[1] > TV0 && l[1] < TV1;
			return l[0] > BU0 && l[0] < BU1 && l[1] > BV0 && l[1] < BV1;
		}

		/** Unique on its level. */
		String name() {
			return kind.name().toLowerCase(java.util.Locale.ROOT) + "_" + (vertical ? "v" : "h") + line + "_" + seg + "_" + side;
		}
	}

	private static final int CACHE = 256;
	private static final Map<Long, java.util.List<Place>> PICKS = new LinkedHashMap<>(64, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, java.util.List<Place>> eldest) {
			return size() > CACHE;
		}
	};

	private Level9Places() {
	}

	/** The settlements of region {@code (ri, rj)} (cells {@code [ri*REGION, (ri+1)*REGION)} along x, likewise z). */
	static java.util.List<Place> in(long seed, int ri, int rj) {
		long key = Level9Layout.hash(seed, ri, rj, 93);
		java.util.List<Place> o;
		synchronized (PICKS) {
			o = PICKS.get(key);
		}
		if (o == null) {
			o = pick(seed, ri, rj);
			synchronized (PICKS) {
				PICKS.put(key, o);
			}
		}
		return o;
	}

	/** One kind's settlement in a region, or null. */
	static @Nullable Place in(long seed, int ri, int rj, Kind kind) {
		for (Place p : in(seed, ri, rj)) if (p.kind() == kind) return p;
		return null;
	}

	private static java.util.List<Place> pick(long seed, int ri, int rj) {
		java.util.List<Kind> kinds = kinds(seed, ri, rj);
		java.util.List<Place> out = new java.util.ArrayList<>(kinds.size());
		int n = REGION * REGION * 4;
		int start = (int) Math.floorMod(Level9Layout.hash(seed, ri, rj, 94), (long) n);
		for (int k = 0; k < n && out.size() < kinds.size(); k++) {
			int c = (start + k) % n;
			int i = ri * REGION + c % REGION, j = rj * REGION + c / REGION % REGION;
			boolean vertical = (c / (REGION * REGION) & 1) == 0;
			int side = (c / (REGION * REGION * 2) & 1) == 0 ? 1 : -1;
			boolean street = vertical ? Level9Layout.vertical(seed, i, j) && !Level9Layout.highwayLine(seed, i)
					: Level9Layout.horizontal(seed, i, j) && !Level9Layout.highwayLine(seed, i) && !Level9Layout.highwayLine(seed, i + 1);
			if (!street) continue;
			int line = vertical ? i : j, seg = vertical ? j : i;
			if (Level9Layout.mouth(seed, vertical, line, seg, side) != null) continue;
			out.add(new Place(kinds.get(out.size()), vertical, line, seg, side));
		}
		return java.util.List.copyOf(out);
	}

	/** The settlement a street side's segment has, if any. */
	static @Nullable Place of(long seed, Street s) {
		int i = s.vertical() ? s.line() : s.seg(), j = s.vertical() ? s.seg() : s.line();
		for (Place o : in(seed, Math.floorDiv(i, REGION), Math.floorDiv(j, REGION))) {
			if (o.vertical() == s.vertical() && o.line() == s.line() && o.seg() == s.seg() && o.side() == s.side()) return o;
		}
		return null;
	}

	/** Whether a front lot is part of a settlement (no house there). */
	static boolean on(long seed, Street s, int lot) {
		return (lot == FIRST_LOT || lot == FIRST_LOT + 1) && of(seed, s) != null;
	}

	/** The settlements of the regions round a spot's (any within a region's width of it is among them). */
	static java.util.List<Place> around(long seed, int x, int z) {
		int ri = Math.floorDiv(Math.floorDiv(x, Level9Layout.CELL), REGION), rj = Math.floorDiv(Math.floorDiv(z, Level9Layout.CELL), REGION);
		java.util.List<Place> out = new java.util.ArrayList<>(18);
		for (int di = -1; di <= 1; di++) {
			for (int dj = -1; dj <= 1; dj++) out.addAll(in(seed, ri + di, rj + dj));
		}
		return out;
	}

	/** The settlement whose grounds hold a spot, or null. */
	static @Nullable Place at(long seed, int x, int z) {
		for (Place o : around(seed, x, z)) if (o.grounds(x, z)) return o;
		return null;
	}

	/** The nearest settlement of a kind to a spot (searched region ring by ring), or null. */
	static @Nullable Place nearest(long seed, int x, int z, Kind kind) {
		int ri = Math.floorDiv(Math.floorDiv(x, Level9Layout.CELL), REGION), rj = Math.floorDiv(Math.floorDiv(z, Level9Layout.CELL), REGION);
		Place best = null;
		double bestD = Double.MAX_VALUE;
		for (int r = 0; r < 8; r++) {
			for (int di = -r; di <= r; di++) {
				for (int dj = -r; dj <= r; dj++) {
					if (Math.max(Math.abs(di), Math.abs(dj)) != r) continue;
					Place o = in(seed, ri + di, rj + dj, kind);
					if (o == null) continue;
					int[] m = o.world(W / 2, D / 2);
					double d = Math.hypot(m[0] - x, m[1] - z);
					if (d < bestD) {
						bestD = d;
						best = o;
					}
				}
			}
			if (best != null && bestD < (r - 1) * (double) REGION * Level9Layout.CELL) break;
		}
		return best;
	}

	/** The one floor level of the whole site: the ground at its middle. */
	static int floor(long seed, Place o) {
		int[] m = o.world(W / 2, D / 2);
		return Level9Layout.ground(seed, m[0], m[1], o.street());
	}

	/** Sets explicit horizontal connections on a fence or iron bars placed directly into a chunk. */
	static BlockState connectFence(BlockState base, boolean north, boolean south, boolean east, boolean west) {
		return base.setValue(BlockStateProperties.NORTH, north)
				.setValue(BlockStateProperties.SOUTH, south)
				.setValue(BlockStateProperties.EAST, east)
				.setValue(BlockStateProperties.WEST, west);
	}

	private static boolean isYardFence(int u, int v) {
		boolean gate = v == 1 && u >= DOORWAY - 1 && u <= DOORWAY + 2;
		return !gate && (v == 1 || v == D - 1) || (u == 0 || u == W - 1) && v >= 1 && v < D;
	}

	private static BlockState yardFence(BlockState base, Direction along, Direction away, int u, int v) {
		boolean[] dirs = new boolean[4];
		if (isYardFence(u + 1, v)) dirs[along.get2DDataValue()] = true;
		if (isYardFence(u - 1, v)) dirs[along.getOpposite().get2DDataValue()] = true;
		if (isYardFence(u, v + 1)) dirs[away.get2DDataValue()] = true;
		if (isYardFence(u, v - 1)) dirs[away.getOpposite().get2DDataValue()] = true;
		return connectFence(base, dirs[Direction.NORTH.get2DDataValue()], dirs[Direction.SOUTH.get2DDataValue()],
				dirs[Direction.EAST.get2DDataValue()], dirs[Direction.WEST.get2DDataValue()]);
	}

	private static BlockState prop(BlockState base, Direction facing) {
		return base.hasProperty(HorizontalDirectionalBlock.FACING) ? base.setValue(HorizontalDirectionalBlock.FACING, facing) : base;
	}

	/** The plan block at lot coordinates; null keeps the (flattened) ground as it is. */
	static @Nullable BlockState at(Kind kind, Street s, int u, int v, int dy) {
		if (u < 0 || u >= W || v < 0 || v >= D) return null;
		if (kind == Kind.S94 && dy < 0) return lab(Level9Houses.away(s), Level9Houses.along(s), u, v, dy);
		if (dy < 0) return null;
		if (kind == Kind.TREEHOUSE) return treehouse(s, u, v, dy);
		if (kind == Kind.MEGCN || kind == Kind.DAWN) return walled(kind, u, v, dy);
		if (kind == Kind.S94 && u == SHAFT_U && v == BV1 - 1 && dy <= 1) return ladder(Level9Houses.away(s));
		boolean building = u >= BU0 && u <= BU1 && v >= BV0 && v <= BV1;
		boolean wall = building && (u == BU0 || u == BU1 || v == BV0 || v == BV1);
		Direction away = Level9Houses.away(s), along = Level9Houses.along(s), toStreet = away.getOpposite();
		if (dy == 0) {
			if (wall) return concretePlinth(kind);
			if (building) return kind == Kind.SHOP || kind == Kind.CANNIBAL ? Level9Houses.PLANKS : FLOOR;
			// Extended wooden porch/veranda floor for SHOP and CANNIBAL
			if ((kind == Kind.SHOP || kind == Kind.CANNIBAL) && u >= BU0 + 1 && u <= BU1 - 1 && v >= BV0 - 3 && v <= BV0 - 1) {
				return Level9Houses.PLANKS;
			}
			return null;
		}
		if (dy >= H) return null;

		// Raised front pediment Red Cross emblem on Clinic canopy
		if (kind == Kind.CLINIC && v == BV0 - 2 && Math.abs(u - DOORWAY) <= 1 && (dy == 5 || dy == 6)) {
			boolean cross = (dy == 5) || (dy == 6 && u == DOORWAY);
			return cross ? CLINIC_CROSS : CLINIC_TRIM;
		}

		// Roof silhouette per faction
		if (dy > WALL) {
			if (kind == Kind.S93 || kind == Kind.AEG) return militaryRoof(kind, u, v, dy);
			BlockState roof = settlementRoof(kind, away, u, v, dy);
			return roof != null ? roof : Level9Houses.AIR;
		}

		if (building) {
			if (wall) return outerWall(kind, away, along, u, v, dy);
			if (dy == WALL) {
				if (kind != Kind.S94 && ((u == 10 || u == 21) && v == 15 || u == HQ_U && (v == 12 || v == 18))) return Level9Houses.CEILING_LIGHT;
				return Level9Houses.AIR;
			}
			// Interior structure (partitions & multi-high furniture at dy = 2..3)
			BlockState mid = interiorMid(kind, away, along, u, v, dy);
			if (mid != null) return mid;
			if (dy != 1) return Level9Houses.AIR;
			return switch (kind) {
				case S93 -> s93(away, along, u, v);
				case CLINIC -> clinic(away, along, u, v);
				case SHOP -> shop(away, u, v);
				case AEG -> aeg(away, u, v);
				case S94 -> office(away, u, v);
				case CANNIBAL -> cannibal(away, u, v);
				default -> Level9Houses.AIR;
			};
		}

		// Exterior awnings, porch lights & perimeter yard structures
		if (dy == 3 && v == BV0 - 1 && (u == DOORWAY - 1 || u == DOORWAY + 2)) {
			return Level9Houses.PORCH_LIGHT.setValue(net.minecraft.world.level.block.LeverBlock.FACING, toStreet)
					.setValue(net.minecraft.world.level.block.LeverBlock.POWERED, kind != Kind.S94);
		}
		if ((kind == Kind.CLINIC || kind == Kind.SHOP || kind == Kind.CANNIBAL) && dy <= 3 && v == BV0 - 2
				&& (u == DOORWAY - 2 || u == DOORWAY + 3 || kind == Kind.SHOP && (u == BU0 + 2 || u == BU1 - 2))) {
			return FENCE;
		}
		if ((kind == Kind.CLINIC || kind == Kind.SHOP || kind == Kind.CANNIBAL) && dy == 4
				&& v >= BV0 - 2 && v <= BV0 - 1
				&& ((kind == Kind.SHOP && u >= BU0 + 1 && u <= BU1 - 1) || (u >= DOORWAY - 2 && u <= DOORWAY + 3))) {
			if (kind == Kind.CLINIC) {
				return v == BV0 - 2 && u == DOORWAY ? CLINIC_CROSS : CLINIC_TRIM;
			}
			return Level9Houses.PLANKS;
		}
		if (dy == 1) {
			if (isYardFence(u, v)) {
				return yardFence(kind == Kind.AEG ? Blocks.IRON_BARS.defaultBlockState() : FENCE, along, away, u, v);
			}
			if (kind == Kind.AEG && v >= 2 && v <= 4 && (u == 1 || u == W - 2)) return Blocks.IRON_BARS.defaultBlockState();
			// Site 9.3: tactical sandbag barricades flanking the entrance yard + drill targets
			if (kind == Kind.S93 && v == 5 && (u >= 6 && u <= 11 || u >= 19 && u <= 24)) return prop(SANDBAG, toStreet);
			if (kind == Kind.S93 && v == 4 && (u == 26 || u == 28)) return TARGET;
			if (kind == Kind.S93 && v == 7 && u == 27) return DUMMY;
		}
		return Level9Houses.AIR;
	}

	private static BlockState concretePlinth(Kind kind) {
		return switch (kind) {
			case CLINIC -> CLINIC_TRIM;
			case SHOP -> Level9Houses.FOUNDATION;
			case CANNIBAL -> Level9Houses.FOUNDATION;
			default -> CONCRETE;
		};
	}

	private static BlockState outerWall(Kind kind, Direction away, Direction along, int u, int v, int dy) {
		Direction toStreet = away.getOpposite();
		if (v == BV0 && (u == DOORWAY || u == DOORWAY + 1) && dy <= 2) {
			if (kind != Kind.CANNIBAL) return Level9Houses.AIR;
			return Level9Houses.OPEN_DOOR.setValue(DoorBlock.FACING, toStreet)
					.setValue(DoorBlock.HINGE, u == DOORWAY ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT)
					.setValue(DoorBlock.HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
		}
		if (kind == Kind.S93 && v == BV1 && u == HQ_U && dy <= 2) {
			return HQ_DOOR.setValue(BlockStateProperties.HORIZONTAL_FACING, along)
					.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
		}
		if (v == BV0 && (u == 8 || u == 9 || u == 22 || u == 23) && (dy == 2 || dy == 3)) {
			return kind == Kind.S94 ? Level9Houses.AIR : Level9Houses.WINDOW;
		}
		if (kind == Kind.CLINIC && (u == BU0 || u == BU1) && (v == 13 || v == 16) && (dy == 2 || dy == 3)) {
			return Level9Houses.WINDOW;
		}
		if (kind == Kind.S94 && dy >= 2 && Math.floorMod(u * 7 + v * 13 + dy * 5, 11) == 0) return Level9Houses.AIR;
		if (kind == Kind.CLINIC) return dy == WALL ? CLINIC_TRIM : dy == 1 ? CONCRETE : CLINIC_TRIM;
		if (kind == Kind.AEG) return dy == 2 ? AEG_PANEL : CONCRETE;
		if (kind == Kind.SHOP) return Level9Houses.SIDING_SAGE;
		if (kind == Kind.CANNIBAL) return Level9Houses.SIDING;
		return CONCRETE;
	}

	/** Flat tactical concrete parapet + corner rooftop searchlights for S93 & AEG. */
	private static @Nullable BlockState militaryRoof(Kind kind, int u, int v, int dy) {
		boolean roofBox = u >= BU0 - 1 && u <= BU1 + 1 && v >= BV0 - 1 && v <= BV1 + 1;
		if (!roofBox) return null;
		boolean rim = u == BU0 - 1 || u == BU1 + 1 || v == BV0 - 1 || v == BV1 + 1;
		boolean corner = (u == BU0 || u == BU1) && (v == BV0 || v == BV1);
		if (dy == WALL + 1) {
			if (kind == Kind.AEG && rim) return AEG_PANEL;
			return CONCRETE;
		}
		if (dy == WALL + 2) {
			if (kind == Kind.AEG && corner) return FENCE;
			if (rim && (u % 2 == 0 || v % 2 == 0)) return CONCRETE;
			return null;
		}
		if (dy == WALL + 3 && kind == Kind.AEG && corner) return SEARCHLIGHT;
		return null;
	}

	/** Pitched gable roof with 1-block overhang for Clinic, Shop, Ruin & Cannibal settlements. */
	private static @Nullable BlockState settlementRoof(Kind kind, Direction away, int u, int v, int dy) {
		int k = dy - (WALL + 1);
		if (k < 0) return null;
		int lo = BV0 - 1 + k, hi = BV1 + 1 - k;
		if (lo > hi || u < BU0 - 1 || u > BU1 + 1 || v < lo || v > hi) return null;
		if (kind == Kind.S94 && Math.floorMod(u * 11 + v * 17 + dy * 7, 5) == 0) return null;
		if (k == 0 && u >= BU0 && u <= BU1 && v >= BV0 && v <= BV1) {
			return kind == Kind.CLINIC ? CLINIC_TRIM : kind == Kind.SHOP || kind == Kind.CANNIBAL ? Level9Houses.PLANKS : CONCRETE;
		}
		if (lo == hi) return Level9Houses.SHINGLES;
		if (v == lo) {
			return Level9Houses.SHINGLE_STAIRS.setValue(net.minecraft.world.level.block.StairBlock.FACING, away)
					.setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.BOTTOM);
		}
		if (v == hi) {
			return Level9Houses.SHINGLE_STAIRS.setValue(net.minecraft.world.level.block.StairBlock.FACING, away.getOpposite())
					.setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.BOTTOM);
		}
		if (u == BU0 || u == BU1) {
			if (kind == Kind.CLINIC) return CLINIC_TRIM;
			if (kind == Kind.SHOP) return Level9Houses.SIDING_SAGE;
			if (kind == Kind.CANNIBAL) return Level9Houses.SIDING;
			return CONCRETE;
		}
		if (kind == Kind.CLINIC && v == lo + 1 && ((u == DOORWAY && k >= 2 && k <= 4) || (k == 3 && Math.abs(u - DOORWAY) <= 1))) {
			return CLINIC_CROSS;
		}
		return null;
	}

	/** Interior partition walls & second-block props (dy >= 2) while leaving all NPC posts & pathways clear. */
	private static @Nullable BlockState interiorMid(Kind kind, Direction away, Direction along, int u, int v, int dy) {
		Direction toStreet = away.getOpposite();
		if (kind == Kind.S93) {
			// Partition wall at v = 16 separating reception hall from rear dorm/armory/HQ-door hall (openways u = 10, 14..16, 20)
			if (v == 16 && u > BU0 && u < BU1 && u != 10 && (u < 14 || u > 16) && u != 20 && dy <= 3) {
				return dy == 2 && (u == 8 || u == 22) ? Level9Houses.WINDOW : CONCRETE;
			}
		}
		if (kind == Kind.CLINIC) {
			// Glass-partitioned biological lab at front-right corner (u = BU1 - 4..BU1 - 1, v = BV0 + 1..BV0 + 3, door at u = BU1 - 2, v = 13 clear? Keep v=13..14 for NPC)
			if (u == BU1 - 3 && v >= BV0 + 1 && v <= BV0 + 2 && dy <= 3) return dy == 2 ? Level9Houses.WINDOW : CLINIC_TRIM;
		}
		if (kind == Kind.CANNIBAL) {
			if (dy == 2 && u == FREEZER_U && v == FREEZER_V) return prop(FREEZER_TOP, toStreet);
			if (dy == 2 && v == BV1 - 1 && (u == JARS_U || u == JARS_U - 1)) return prop(JAR, toStreet);
		}
		if (kind == Kind.S94) {
			if (v == 15 && (u == 9 || u == 10 || u == 21 || u == 22) && dy <= 2) return CONCRETE;
		}
		return null;
	}

	/** Site 9.3: divided security counter, radio desk, rear HQ bunks, medical corner, supply racks & barrels. */
	private static BlockState s93(Direction away, Direction along, int u, int v) {
		Direction toStreet = away.getOpposite();
		if (v == 16 && u > BU0 && u < BU1 && u != 10 && (u < 14 || u > 16) && u != 20) return CONCRETE;
		if (v == 13 && (u >= 9 && u <= 11 || u >= 19 && u <= 21)) return prop(DESK, toStreet);
		if ((v == BV1 - 1 || v == BV1 - 2) && (u == 6 || u == 8 || u == 10 || u == 21 || u == 23 || u == 25)) {
			return bed(away, v == BV1 - 1);
		}
		if (v == BV1 - 1 && (u == HQ_U - 2 || u == HQ_U + 2)) return BARREL;
		if (v == BV1 - 1 && (u == 18 || u == 19)) return prop(SHELF, toStreet);
		if (v == BV0 + 1 && u == BU0 + 1) return SORTING;
		if (v == BV0 + 2 && u == BU0 + 1) return prop(RADIO, along);
		if (v == BV0 + 1 && u == BU1 - 1) return prop(LAB, along.getOpposite());
		if (v == BV0 + 2 && u == BU1 - 1) return prop(IV_STAND, along.getOpposite());
		return Level9Houses.AIR;
	}

	/** Ninth Medical Center: reception counters, side sickbeds with curtain stands + IVs, and front-right lab. */
	private static BlockState clinic(Direction away, Direction along, int u, int v) {
		Direction toStreet = away.getOpposite();
		if (v == 13 && (u >= 9 && u <= 11 || u >= 19 && u <= 21)) return prop(DESK, toStreet);
		for (int bv : SICKBEDS) {
			if (v != bv) continue;
			if (u == BU0 + 1 || u == BU0 + 2) return bed(along.getOpposite(), u == BU0 + 1);
			if (u == BU1 - 1 || u == BU1 - 2) return bed(along, u == BU1 - 1);
		}
		if ((v == SICKBEDS[0] - 1 || v == SICKBEDS[1] + 1)) {
			if (u == BU0 + 1) return prop(v < SICKBEDS[1] ? IV_STAND : CURTAIN_STAND, along);
			if (u == BU1 - 1) return prop(v < SICKBEDS[1] ? CURTAIN_STAND : IV_STAND, along.getOpposite());
		}
		if ((v == BV1 - 1 || v == BV1 - 2) && (u == 8 || u == 10 || u == 21 || u == 23)) return bed(away, v == BV1 - 1);
		if (v == BV1 - 1 && (u == HQ_U - 2 || u == HQ_U + 2)) return BARREL;
		if (v == BV0 + 1 && (u == BU0 + 1 || u == BU0 + 2)) return prop(MEDIC, away);
		if (u == BU1 - 3 && (v == BV0 + 1 || v == BV0 + 2)) return CLINIC_TRIM;
		if (v == BV0 + 1 && (u == BU1 - 1 || u == BU1 - 2)) return prop(LAB, away);
		if (v == BV0 + 2 && u == BU1 - 1) return prop(JAR, along.getOpposite());
		return Level9Houses.AIR;
	}

	private static BlockState bed(Direction facing, boolean head) {
		return Level9Houses.BED.setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
				.setValue(BlockStateProperties.BED_PART, head ? BedPart.HEAD : BedPart.FOOT);
	}

	/** Village Shop: three stocked stalls across front, special-order rear counter, corner bar lounge & bunks. */
	private static BlockState shop(Direction away, int u, int v) {
		Direction toStreet = away.getOpposite();
		if (v == 13 && (u >= 7 && u <= 9 || u >= 14 && u <= 16 || u >= 21 && u <= 23)) return prop(DESK, toStreet);
		if (v == 15 && (u >= 7 && u <= 9 || u >= 21 && u <= 23)) return prop(SHELF, toStreet);
		if (v == 17 && u >= 14 && u <= 16) return prop(DESK, toStreet);
		if ((v == BV1 - 1 || v == BV1 - 2) && (u == 8 || u == 10 || u == 21 || u == 23)) return bed(away, v == BV1 - 1);
		if (v == BV1 - 1 && (u == HQ_U - 2 || u == HQ_U + 2)) return BARREL;
		if (u == BU0 + 1 && (v == 16 || v == 17)) return prop(BAR_COUNTER, away);
		if (u == BU0 + 2 && (v == 16 || v == 17)) return prop(Level9Houses.CHAIR, toStreet);
		return Level9Houses.AIR;
	}

	private static BlockState ladder(Direction away) {
		return Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, away.getOpposite());
	}

	/** Cannibals' fake shelter: cozy reception, dining bar, kitchen stove + stainless freezer + eye jars in corner. */
	private static BlockState cannibal(Direction away, int u, int v) {
		Direction toStreet = away.getOpposite();
		if (v == 13 && u >= 13 && u <= 17) return prop(DESK, toStreet);
		if ((v == BV1 - 1 || v == BV1 - 2) && (u == 6 || u == 8 || u == 10 || u == 12)) return bed(away, v == BV1 - 1);
		if (v == 16 && u >= 17 && u <= 21) return prop(BAR_COUNTER, toStreet);
		if (v == 15 && (u == 18 || u == 20)) return prop(Level9Houses.CHAIR, away);
		if (u == FREEZER_U && v == FREEZER_V) return prop(FREEZER, toStreet);
		if (v == BV1 - 1 && (u == JARS_U || u == JARS_U - 1)) return prop(Level9Houses.KITCHEN_COUNTER, toStreet);
		if (v == BV1 - 1 && u == FREEZER_U - 4) return prop(Level9Houses.STOVE_RANGE, toStreet);
		if (v == BV1 - 1 && u == FREEZER_U - 1) return prop(LAB, toStreet);
		return Level9Houses.AIR;
	}

	/** Site 9.4 ruins above: breached office cubicles, counters & rusted filing cabinets. */
	private static BlockState office(Direction away, int u, int v) {
		if (v == 15 && (u == 9 || u == 10 || u == 21 || u == 22)) return CONCRETE;
		if ((v == 13 || v == 17) && (u >= 11 && u <= 13 || u >= 18 && u <= 20)) return prop(DESK, away.getOpposite());
		if ((v == 14 || v == 18) && (u == 12 || u == 19)) return prop(Level9Houses.CHAIR, away.getOpposite());
		if (v == BV0 + 1 && (u >= 6 && u <= 7 || u >= 24 && u <= 25)) return Level9Houses.CUPBOARD.setValue(BlockStateProperties.HORIZONTAL_FACING, away);
		return Level9Houses.AIR;
	}

	/** Site 9.4's underground research wing (strictly sealed off via airtight bulkhead at u = 10 & observation window). */
	private static @Nullable BlockState lab(Direction away, Direction along, int u, int v, int dy) {
		if (dy < -LAB_DEPTH || u < BU0 || u > BU1 || v < BV0 || v > BV1) return null;
		if (u == SHAFT_U && v == BV1 - 1) return dy == -LAB_DEPTH ? CONCRETE : ladder(away);
		if (dy == -LAB_DEPTH || u == BU0 || u == BU1 || v == BV0 || v == BV1) return CONCRETE;
		// Airtight bulkhead divider separating ladder airlock (u = BU0..9) from lab chamber (u = 11..BU1)
		if (u == 10 && !((v == 15 || v == 16) && dy <= -LAB_DEPTH + 2)) {
			if (dy == -LAB_DEPTH + 2 && (v == 13 || v == 18)) return Level9Houses.WINDOW;
			return CONCRETE;
		}
		if (dy == -1) return (u == 12 || u == 20) && v == 15 ? Level9Houses.CEILING_LIGHT : Level9Houses.AIR;
		if (dy != -LAB_DEPTH + 1) return Level9Houses.AIR;
		if (v == BV0 + 1 && u >= 9 && u <= 22) return Level9Houses.CUPBOARD.setValue(BlockStateProperties.HORIZONTAL_FACING, away);
		if (v == 16 && (u >= 17 && u <= 19)) return prop(LAB, away.getOpposite());
		if (v == 16 && u == 20) return prop(RADIO, along.getOpposite());
		if (v == 16 && u == 12) return prop(DESK, away.getOpposite());
		return Level9Houses.AIR;
	}

	/** Site 9.5 or Demon's Dawn: military perimeter with searchlights vs gothic dark citadel with upper party glow. */
	private static @Nullable BlockState walled(Kind kind, int u, int v, int dy) {
		boolean dawn = kind == Kind.DAWN;
		int h = dawn ? DAWN_H : FORT_H;
		if (u < 1 || u > W - 2 || v < 2 || v > D - 1 || dy == 0) return null;
		boolean edge = u == 1 || u == W - 2 || v == 2 || v == D - 1;
		boolean corner = (u == 1 || u == W - 2) && (v == 2 || v == D - 1);
		if (corner && dy > h) {
			if (dawn) return dy <= h + 4 ? DAWN_SPIRE : null;
			return dy == h + 1 ? FORT_WALL : dy == h + 2 ? AEG_PANEL : dy == h + 3 ? SEARCHLIGHT : null;
		}
		if (dy > h) return dawn && edge && dy == h + 1 && Math.floorMod(u + v, 4) == 0 ? PUMPKIN : null;
		if (dy == h) return dawn ? DAWN_WALL : FORT_WALL;
		if (!edge) {
			// Warm eerie party backlight inside Demon's Dawn right behind upper gothic arch windows
			if (dawn && dy == 5 && (u == 2 || u == W - 3 || v == 3 || v == D - 2)) {
				return DAWN_GLOW;
			}
			return Level9Houses.AIR;
		}
		if (v == 2 && u >= DOORWAY - 1 && u <= DOORWAY + 2 && dy <= 4) return dawn ? DAWN_GATE : FORT_GATE;
		if (dawn && dy >= 5 && dy <= 7 && !corner && Math.floorMod(u + v, 3) != 0) return GOTHIC_ARCH;
		if (!dawn && dy == h - 2) return AEG_PANEL;
		return dawn ? DAWN_WALL : FORT_WALL;
	}

	/** The A.E.G. outpost's floor: armored counter, stocked gear shelves, four patrol bunks & dual radio consoles. */
	private static BlockState aeg(Direction away, int u, int v) {
		Direction toStreet = away.getOpposite();
		if (v == 13 && u >= 8 && u <= 22 && u != DOORWAY && u != DOORWAY + 1) return prop(DESK, toStreet);
		if (v == BV1 - 1 && u >= 18 && u <= 22) return prop(SHELF, toStreet);
		if (v == BV1 - 1 && u == 23) return BARREL;
		if ((v == BV1 - 1 || v == BV1 - 2) && (u == 7 || u == 9 || u == 11 || u == 13)) return bed(away, v == BV1 - 1);
		if (u == BU1 - 1 && (v == 15 || v == 16)) return prop(RADIO, toStreet);
		return Level9Houses.AIR;
	}

	/** The tree house bar: dark walnut bar counter, wall bottle rack, string lights, wooden stools. */
	private static @Nullable BlockState treehouse(Street s, int u, int v, int dy) {
		Direction away = Level9Houses.away(s), along = Level9Houses.along(s), toStreet = away.getOpposite();
		boolean trunk = (u == TRUNK_U || u == TRUNK_U + 1) && (v == TRUNK_V || v == TRUNK_V + 1);
		if (dy == 0) return null;
		if (trunk && dy <= H - 2) return Level9Forest.LOG;
		int du = Math.max(TRUNK_U - u, u - TRUNK_U - 1), dv = Math.max(TRUNK_V - v, v - TRUNK_V - 1);
		if (dy >= UP + 7 && dy <= H - 1 && du * du + dv * dv <= (dy == H - 1 ? 9 : 25)) return Level9Forest.LEAVES;
		boolean roof = u >= TU0 - 1 && u <= TU1 + 1 && v >= TV0 - 1 && v <= TV1 + 1;
		if (roof && (dy == UP + 4 || dy == UP + 5 || dy == UP + 6)) {
			if (dy == UP + 4) {
				boolean rim = u == TU0 - 1 || u == TU1 + 1 || v == TV0 - 1 || v == TV1 + 1;
				return rim ? Level9Houses.SHINGLE_SLAB : Level9Houses.SHINGLES;
			}
			if (dy == UP + 5 && u >= TU0 + 1 && u <= TU1 - 1 && v >= TV0 + 1 && v <= TV1 - 1) return Level9Houses.SHINGLES;
			if (dy == UP + 6 && u >= TU0 + 3 && u <= TU1 - 3 && v >= TV0 + 3 && v <= TV1 - 3) return Level9Houses.SHINGLE_SLAB;
			return Level9Houses.AIR;
		}
		boolean room = u >= TU0 && u <= TU1 && v >= TV0 && v <= TV1;
		boolean wall = room && (u == TU0 || u == TU1 || v == TV0 || v == TV1);
		if (room && dy <= UP + 3) {
			if (dy < UP) return (u == TU0 || u == TU1) && (v == TV0 || v == TV1) || u == DOORWAY && v == TV0 ? Level9Forest.LOG : Level9Houses.AIR;
			if (dy == UP) return Level9Houses.PLANKS;
			if (wall) {
				if (v == TV0 && (u == DOORWAY || u == DOORWAY + 1) && dy <= UP + 2) return Level9Houses.AIR;
				if ((v == TV0 || v == TV1) && (u == 11 || u == 20) && dy == UP + 2) return Level9Houses.WINDOW;
				return Level9Houses.SIDING;
			}
			if (dy == UP + 3) return (u == 12 || u == 19) && v == 13 ? Level9Houses.CEILING_LIGHT : Level9Houses.AIR;
			if (dy == UP + 2 && v == TV1 - 1 && (u == 11 || u == 13)) return prop(BOTTLE_RACK, toStreet);
			if (dy != UP + 1) return Level9Houses.AIR;
			if (v == 16 && u >= 11 && u <= 13) return prop(BAR_COUNTER, toStreet);
			if (v == 14 && (u == 11 || u == 13) || v == 11 && (u == 19 || u == 20)) return prop(Level9Houses.CHAIR, away);
			return Level9Houses.AIR;
		}
		if (u == DOORWAY && v == TV0 - 1 && dy <= UP) {
			return Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, toStreet);
		}
		if (dy == 1 && isYardFence(u, v)) return yardFence(FENCE, along, away, u, v);
		return Level9Houses.AIR;
	}
}
