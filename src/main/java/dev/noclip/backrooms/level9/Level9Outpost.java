package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.level9.Level9Layout.Street;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.Nullable;

/**
 * Site 9.3, M.E.G.'s outpost (四.8, 決策 3, B10): a fenced yard and a low concrete block on two front lots of a suburb
 * street. Inside: the chief's and the recruiter's desks, bunks along the back wall, the medic's corner, the supply barrels
 * either side of the steel door to M.E.G.'s headquarters. The yard is where the instructor drills newcomers.
 * <p>Findable by rule (四 "據點放哪"): the world is cut into regions of {@link #REGION}×{@link #REGION} cells and each
 * region has one outpost, on the first fit street side in a hashed order (a suburb street, no highway at either end, no
 * cave trail on that side). A region with none fit (all forest) has none.
 * <p>Lot coordinates as in Level9Houses: u along the street from the first lot's start, v away from it, dy up from the floor.
 */
final class Level9Outpost {
	static final int REGION = 3;
	static final int FIRST_LOT = 2, W = 2 * Level9Layout.LOT_W, D = Level9Layout.LOT_D, H = 8;
	/** The building (walls included), its wall height, the doorway's u, the HQ door's u in the back wall. */
	static final int BU0 = 5, BU1 = 26, BV0 = 10, BV1 = 21, WALL = 4, DOORWAY = 15, HQ_U = 15;

	// plan stand-ins (Level9ChunkGenerator.placed swaps the door for M.E.G.'s; the rest are Level 9's or plain)
	static final BlockState FENCE = Level9Houses.POST, CONCRETE = Level9Houses.FOUNDATION, FLOOR = Level9Houses.TILE;
	static final BlockState HQ_DOOR = Blocks.IRON_DOOR.defaultBlockState();
	static final BlockState BARREL = Blocks.BARREL.defaultBlockState(), MEDIC = Blocks.BREWING_STAND.defaultBlockState(),
			SORTING = Blocks.CRAFTING_TABLE.defaultBlockState(), RADIO = Blocks.NOTE_BLOCK.defaultBlockState(),
			DESK = Blocks.SMITHING_TABLE.defaultBlockState(), TARGET = Blocks.TARGET.defaultBlockState(),
			DUMMY = Blocks.HAY_BLOCK.defaultBlockState();

	/** One outpost: the street side whose lots {@link #FIRST_LOT} and the next it stands on. */
	record Outpost(boolean vertical, int line, int seg, int side) {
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
			return l[0] > BU0 && l[0] < BU1 && l[1] > BV0 && l[1] < BV1;
		}

		/** Unique on its level. */
		String name() {
			return "s93_" + (vertical ? "v" : "h") + line + "_" + seg + "_" + side;
		}
	}

	private static final int CACHE = 256;
	private static final Outpost NONE = new Outpost(false, Integer.MIN_VALUE, 0, 0);
	private static final Map<Long, Outpost> PICKS = new LinkedHashMap<>(64, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, Outpost> eldest) {
			return size() > CACHE;
		}
	};

	private Level9Outpost() {
	}

	/** The outpost of region {@code (ri, rj)} (cells {@code [ri*REGION, (ri+1)*REGION)} along x, likewise z), or null. */
	static @Nullable Outpost in(long seed, int ri, int rj) {
		long key = Level9Layout.hash(seed, ri, rj, 93);
		Outpost o;
		synchronized (PICKS) {
			o = PICKS.get(key);
		}
		if (o == null) {
			o = pick(seed, ri, rj);
			synchronized (PICKS) {
				PICKS.put(key, o);
			}
		}
		return o == NONE ? null : o;
	}

	private static Outpost pick(long seed, int ri, int rj) {
		int n = REGION * REGION * 4;
		int start = (int) Math.floorMod(Level9Layout.hash(seed, ri, rj, 94), (long) n);
		for (int k = 0; k < n; k++) {
			int c = (start + k) % n;
			int i = ri * REGION + c % REGION, j = rj * REGION + c / REGION % REGION;
			boolean vertical = (c / (REGION * REGION) & 1) == 0;
			int side = (c / (REGION * REGION * 2) & 1) == 0 ? 1 : -1;
			boolean street = vertical ? Level9Layout.vertical(seed, i, j) && !Level9Layout.highwayLine(seed, i)
					: Level9Layout.horizontal(seed, i, j) && !Level9Layout.highwayLine(seed, i) && !Level9Layout.highwayLine(seed, i + 1);
			if (!street) continue;
			int line = vertical ? i : j, seg = vertical ? j : i;
			if (Level9Layout.mouth(seed, vertical, line, seg, side) != null) continue;
			return new Outpost(vertical, line, seg, side);
		}
		return NONE;
	}

	/** The outpost a street side's segment has, if any. */
	static @Nullable Outpost of(long seed, Street s) {
		int i = s.vertical() ? s.line() : s.seg(), j = s.vertical() ? s.seg() : s.line();
		Outpost o = in(seed, Math.floorDiv(i, REGION), Math.floorDiv(j, REGION));
		return o != null && o.vertical() == s.vertical() && o.line() == s.line() && o.seg() == s.seg() && o.side() == s.side() ? o : null;
	}

	/** Whether a front lot is part of an outpost (no house there). */
	static boolean on(long seed, Street s, int lot) {
		return (lot == FIRST_LOT || lot == FIRST_LOT + 1) && of(seed, s) != null;
	}

	/** The outposts of the regions round a spot's (any outpost within a region's width of it is among them). */
	static java.util.List<Outpost> around(long seed, int x, int z) {
		int ri = Math.floorDiv(Math.floorDiv(x, Level9Layout.CELL), REGION), rj = Math.floorDiv(Math.floorDiv(z, Level9Layout.CELL), REGION);
		java.util.List<Outpost> out = new java.util.ArrayList<>(9);
		for (int di = -1; di <= 1; di++) {
			for (int dj = -1; dj <= 1; dj++) {
				Outpost o = in(seed, ri + di, rj + dj);
				if (o != null) out.add(o);
			}
		}
		return out;
	}

	/** The outpost whose grounds hold a spot, or null. */
	static @Nullable Outpost at(long seed, int x, int z) {
		for (Outpost o : around(seed, x, z)) if (o.grounds(x, z)) return o;
		return null;
	}

	/** The nearest outpost to a spot (searched region ring by ring), or null. */
	static @Nullable Outpost nearest(long seed, int x, int z) {
		int ri = Math.floorDiv(Math.floorDiv(x, Level9Layout.CELL), REGION), rj = Math.floorDiv(Math.floorDiv(z, Level9Layout.CELL), REGION);
		Outpost best = null;
		double bestD = Double.MAX_VALUE;
		for (int r = 0; r < 8; r++) {
			for (int di = -r; di <= r; di++) {
				for (int dj = -r; dj <= r; dj++) {
					if (Math.max(Math.abs(di), Math.abs(dj)) != r) continue;
					Outpost o = in(seed, ri + di, rj + dj);
					if (o == null) continue;
					int[] m = o.world(W / 2, D / 2);
					double d = Math.hypot(m[0] - x, m[1] - z);
					if (d < bestD) {
						bestD = d;
						best = o;
					}
				}
			}
			// a nearer one can only be one ring further out
			if (best != null && bestD < (r - 1) * (double) REGION * Level9Layout.CELL) break;
		}
		return best;
	}

	/** The one floor level of the whole site: the ground at its middle. */
	static int floor(long seed, Outpost o) {
		int[] m = o.world(W / 2, D / 2);
		return Level9Layout.ground(seed, m[0], m[1], o.street());
	}

	/** The plan block at lot coordinates; null keeps the (flattened) ground as it is. */
	static @Nullable BlockState at(Street s, int u, int v, int dy) {
		if (u < 0 || u >= W || v < 0 || v >= D || dy < 0) return null;
		boolean building = u >= BU0 && u <= BU1 && v >= BV0 && v <= BV1;
		boolean wall = building && (u == BU0 || u == BU1 || v == BV0 || v == BV1);
		if (dy == 0) return wall ? CONCRETE : building ? FLOOR : null;
		if (dy >= H) return null;
		Direction away = Level9Houses.away(s), along = Level9Houses.along(s);
		if (building) {
			if (dy == WALL + 1) return CONCRETE;
			if (dy > WALL + 1) return Level9Houses.AIR;
			if (wall) {
				if (v == BV0 && (u == DOORWAY || u == DOORWAY + 1) && dy <= 2) return Level9Houses.AIR;
				if (v == BV1 && u == HQ_U && dy <= 2) return HQ_DOOR.setValue(BlockStateProperties.HORIZONTAL_FACING, along)
						.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
				if (v == BV0 && (u == 8 || u == 9 || u == 22 || u == 23) && (dy == 2 || dy == 3)) return Level9Houses.WINDOW;
				return CONCRETE;
			}
			if (dy == WALL) {
				if ((u == 10 || u == 21) && v == 15 || u == HQ_U && (v == 12 || v == 18)) return Level9Houses.CEILING_LIGHT;
				return Level9Houses.AIR;
			}
			if (dy != 1) return Level9Houses.AIR;
			// the chief's desk (left) and the recruiter's (right), facing the doorway
			if (v == 13 && (u >= 9 && u <= 11 || u >= 19 && u <= 21)) return DESK;
			// bunks along the back wall, heads to it, either side of the clear way to the HQ door
			if ((v == BV1 - 1 || v == BV1 - 2) && (u == 6 || u == 8 || u == 10 || u == 21 || u == 23 || u == 25)) {
				return Level9Houses.BED.setValue(BlockStateProperties.HORIZONTAL_FACING, away)
						.setValue(BlockStateProperties.BED_PART, v == BV1 - 1 ? BedPart.HEAD : BedPart.FOOT);
			}
			if (v == BV1 - 1 && (u == HQ_U - 2 || u == HQ_U + 2)) return BARREL;
			if (v == BV0 + 1 && u == BU0 + 1) return SORTING;
			if (v == BV0 + 2 && u == BU0 + 1) return RADIO;
			if (v == BV0 + 1 && u == BU1 - 1) return MEDIC;
			return Level9Houses.AIR;
		}
		if (dy == 1) {
			boolean gate = v == 1 && u >= DOORWAY - 1 && u <= DOORWAY + 2;
			if (!gate && (v == 1 || v == D - 1) || (u == 0 || u == W - 1) && v >= 1) return FENCE;
			// the drill yard: targets and a straw dummy
			if (v == 4 && (u == 26 || u == 28)) return TARGET;
			if (v == 7 && u == 27) return DUMMY;
		}
		return Level9Houses.AIR;
	}
}
