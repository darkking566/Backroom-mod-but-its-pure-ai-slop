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
 * Level 9's settlements on the streets (四.8), each a fenced yard and a low concrete block on two front lots of a suburb street:
 * <ul>
 *   <li>Site 9.3, M.E.G.'s outpost (決策 3, B10): the chief's and the recruiter's desks, bunks along the back wall, the
 *       medic's corner, the supply barrels either side of the steel door to M.E.G.'s headquarters; the instructor drills
 *       newcomers in the yard.</li>
 *   <li>The Ninth Medical Center (B12): the director's desk and the clinician's, sickbeds down both sides, the
 *       pharmacologists' benches and the biologist's table; Kappa IV's bodies guard the gate.</li>
 * </ul>
 * <p>Findable by rule (四 "據點放哪"): the world is cut into regions of {@link #REGION}×{@link #REGION} cells; in each,
 * the fit street sides (a suburb street, no highway at either end, no cave trail on that side) are taken in a hashed
 * order, the first for the outpost, the next for the medical center. A region with too few (mostly forest) goes without.
 * <p>Lot coordinates as in Level9Houses: u along the street from the first lot's start, v away from it, dy up from the floor.
 */
final class Level9Places {
	static final int REGION = 3;
	static final int FIRST_LOT = 2, W = 2 * Level9Layout.LOT_W, D = Level9Layout.LOT_D, H = 13;
	/** The tree house's room (walls included) and the height of its floor; the trunk's two by two at TRUNK_U, TRUNK_V. */
	static final int TU0 = 9, TU1 = 22, TV0 = 8, TV1 = 19, UP = 5, TRUNK_U = 15, TRUNK_V = 13;
	/** The building (walls included), its wall height, the doorway's u, the HQ door's u in the back wall. */
	static final int BU0 = 5, BU1 = 26, BV0 = 10, BV1 = 21, WALL = 4, DOORWAY = 15, HQ_U = 15;

	// plan stand-ins (Level9ChunkGenerator.placed swaps the door for M.E.G.'s; the rest are Level 9's or plain)
	static final BlockState FENCE = Level9Houses.POST, CONCRETE = Level9Houses.FOUNDATION, FLOOR = Level9Houses.TILE;
	static final BlockState HQ_DOOR = Blocks.IRON_DOOR.defaultBlockState();
	static final BlockState BARREL = Blocks.BARREL.defaultBlockState(), MEDIC = Blocks.BREWING_STAND.defaultBlockState(),
			SORTING = Blocks.CRAFTING_TABLE.defaultBlockState(), RADIO = Blocks.NOTE_BLOCK.defaultBlockState(),
			DESK = Blocks.SMITHING_TABLE.defaultBlockState(), TARGET = Blocks.TARGET.defaultBlockState(),
			DUMMY = Blocks.HAY_BLOCK.defaultBlockState(), LAB = Blocks.CAULDRON.defaultBlockState();
	/** The medical center's sickbeds down the side walls: the v of each pair. */
	static final int[] SICKBEDS = {15, 17};

	enum Kind { S93, CLINIC, SHOP, TREEHOUSE, AEG }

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
		java.util.List<Place> out = new java.util.ArrayList<>(Kind.values().length);
		int n = REGION * REGION * 4;
		int start = (int) Math.floorMod(Level9Layout.hash(seed, ri, rj, 94), (long) n);
		for (int k = 0; k < n && out.size() < Kind.values().length; k++) {
			int c = (start + k) % n;
			int i = ri * REGION + c % REGION, j = rj * REGION + c / REGION % REGION;
			boolean vertical = (c / (REGION * REGION) & 1) == 0;
			int side = (c / (REGION * REGION * 2) & 1) == 0 ? 1 : -1;
			boolean street = vertical ? Level9Layout.vertical(seed, i, j) && !Level9Layout.highwayLine(seed, i)
					: Level9Layout.horizontal(seed, i, j) && !Level9Layout.highwayLine(seed, i) && !Level9Layout.highwayLine(seed, i + 1);
			if (!street) continue;
			int line = vertical ? i : j, seg = vertical ? j : i;
			if (Level9Layout.mouth(seed, vertical, line, seg, side) != null) continue;
			out.add(new Place(Kind.values()[out.size()], vertical, line, seg, side));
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
			// a nearer one can only be one ring further out
			if (best != null && bestD < (r - 1) * (double) REGION * Level9Layout.CELL) break;
		}
		return best;
	}

	/** The one floor level of the whole site: the ground at its middle. */
	static int floor(long seed, Place o) {
		int[] m = o.world(W / 2, D / 2);
		return Level9Layout.ground(seed, m[0], m[1], o.street());
	}

	/** The plan block at lot coordinates; null keeps the (flattened) ground as it is. */
	static @Nullable BlockState at(Kind kind, Street s, int u, int v, int dy) {
		if (u < 0 || u >= W || v < 0 || v >= D || dy < 0) return null;
		if (kind == Kind.TREEHOUSE) return treehouse(s, u, v, dy);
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
				if (kind == Kind.S93 && v == BV1 && u == HQ_U && dy <= 2) return HQ_DOOR.setValue(BlockStateProperties.HORIZONTAL_FACING, along)
						.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
				if (v == BV0 && (u == 8 || u == 9 || u == 22 || u == 23) && (dy == 2 || dy == 3)) return Level9Houses.WINDOW;
				return CONCRETE;
			}
			if (dy == WALL) {
				if ((u == 10 || u == 21) && v == 15 || u == HQ_U && (v == 12 || v == 18)) return Level9Houses.CEILING_LIGHT;
				return Level9Houses.AIR;
			}
			if (dy != 1) return Level9Houses.AIR;
			if (kind == Kind.CLINIC) return clinic(away, along, u, v);
			if (kind == Kind.SHOP) return shop(away, u, v);
			if (kind == Kind.AEG) return aeg(away, u, v);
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
			if (kind == Kind.S93 && v == 4 && (u == 26 || u == 28)) return TARGET;
			if (kind == Kind.S93 && v == 7 && u == 27) return DUMMY;
		}
		return Level9Houses.AIR;
	}

	/** The medical center's floor: desks, sickbeds down both sides (heads to the wall), the labs' benches by the front. */
	private static BlockState clinic(Direction away, Direction along, int u, int v) {
		if (v == 13 && (u >= 9 && u <= 11 || u >= 19 && u <= 21)) return DESK;
		for (int bv : SICKBEDS) {
			if (v != bv) continue;
			if (u == BU0 + 1 || u == BU0 + 2) return bed(along.getOpposite(), u == BU0 + 1);
			if (u == BU1 - 1 || u == BU1 - 2) return bed(along, u == BU1 - 1);
		}
		if ((v == BV1 - 1 || v == BV1 - 2) && (u == 8 || u == 10 || u == 21 || u == 23)) return bed(away, v == BV1 - 1);
		if (v == BV1 - 1 && (u == HQ_U - 2 || u == HQ_U + 2)) return BARREL;
		if (v == BV0 + 1 && (u == BU0 + 1 || u == BU0 + 2)) return MEDIC;
		if (v == BV0 + 1 && u == BU1 - 1) return LAB;
		return Level9Houses.AIR;
	}

	private static BlockState bed(Direction facing, boolean head) {
		return Level9Houses.BED.setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
				.setValue(BlockStateProperties.BED_PART, head ? BedPart.HEAD : BedPart.FOOT);
	}

	/** The village shop's floor: three stalls across the front, the order desk at the back, the bar in a corner, bunks. */
	private static BlockState shop(Direction away, int u, int v) {
		if (v == 13 && (u >= 7 && u <= 9 || u >= 14 && u <= 16 || u >= 21 && u <= 23)) return DESK;
		if (v == 17 && u >= 14 && u <= 16) return DESK;
		if ((v == BV1 - 1 || v == BV1 - 2) && (u == 8 || u == 10 || u == 21 || u == 23)) return bed(away, v == BV1 - 1);
		if (v == BV1 - 1 && (u == HQ_U - 2 || u == HQ_U + 2)) return BARREL;
		if (u == BU0 + 1 && (v == 16 || v == 17)) return MEDIC;
		return Level9Houses.AIR;
	}

	/** The A.E.G. outpost's floor: the registration desk, the gear racks, four bunks. */
	private static BlockState aeg(Direction away, int u, int v) {
		if (v == 13 && u >= 8 && u <= 22 && u != DOORWAY && u != DOORWAY + 1) return DESK;
		if (v == BV1 - 1 && u >= 18 && u <= 23) return BARREL;
		if ((v == BV1 - 1 || v == BV1 - 2) && (u == 7 || u == 9 || u == 11 || u == 13)) return bed(away, v == BV1 - 1);
		if (u == BU1 - 1 && (v == 15 || v == 16)) return RADIO;
		return Level9Houses.AIR;
	}

	/**
	 * The tree house bar (Fandom: behind a row of houses): a nightwood trunk through a plank room up on posts, a ladder
	 * to its door, the bar counter and stools inside, the crown over the roof.
	 */
	private static @Nullable BlockState treehouse(Street s, int u, int v, int dy) {
		Direction away = Level9Houses.away(s);
		boolean trunk = (u == TRUNK_U || u == TRUNK_U + 1) && (v == TRUNK_V || v == TRUNK_V + 1);
		if (dy == 0) return null;
		if (trunk && dy <= H - 2) return Level9Forest.LOG;
		int du = Math.max(TRUNK_U - u, u - TRUNK_U - 1), dv = Math.max(TRUNK_V - v, v - TRUNK_V - 1);
		if (dy >= UP + 5 && dy <= H - 1 && du * du + dv * dv <= (dy == H - 1 ? 9 : 25)) return Level9Forest.LEAVES;
		boolean room = u >= TU0 && u <= TU1 && v >= TV0 && v <= TV1;
		boolean wall = room && (u == TU0 || u == TU1 || v == TV0 || v == TV1);
		if (room) {
			if (dy < UP) return (u == TU0 || u == TU1) && (v == TV0 || v == TV1) || u == DOORWAY && v == TV0 ? Level9Forest.LOG : Level9Houses.AIR;
			if (dy == UP) return Level9Houses.PLANKS;
			if (dy == UP + 4) return Level9Houses.SHINGLES;
			if (wall) {
				if (v == TV0 && (u == DOORWAY || u == DOORWAY + 1) && dy <= UP + 2) return Level9Houses.AIR;
				if ((v == TV0 || v == TV1) && (u == 11 || u == 20) && dy == UP + 2) return Level9Houses.WINDOW;
				return Level9Houses.SIDING;
			}
			if (dy == UP + 3) return (u == 12 || u == 19) && v == 13 ? Level9Houses.CEILING_LIGHT : Level9Houses.AIR;
			if (dy != UP + 1) return Level9Houses.AIR;
			if (v == 16 && u >= 11 && u <= 13) return DESK;
			if (v == 14 && (u == 11 || u == 13) || v == 11 && (u == 19 || u == 20)) return Level9Houses.CHAIR;
			return Level9Houses.AIR;
		}
		// the ladder up to the door
		if (u == DOORWAY && v == TV0 - 1 && dy <= UP) return Blocks.LADDER.defaultBlockState()
				.setValue(BlockStateProperties.HORIZONTAL_FACING, away.getOpposite());
		if (dy == 1) {
			boolean gate = v == 1 && u >= DOORWAY - 1 && u <= DOORWAY + 2;
			if (!gate && (v == 1 || v == D - 1) || (u == 0 || u == W - 1) && v >= 1) return FENCE;
		}
		return Level9Houses.AIR;
	}
}
