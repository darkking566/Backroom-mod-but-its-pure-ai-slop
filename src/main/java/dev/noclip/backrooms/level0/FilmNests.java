package dev.noclip.backrooms.level0;

import dev.noclip.backrooms.level0.film.FilmProps;
import dev.noclip.backrooms.props.BackroomsProps;
import dev.noclip.backrooms.props.MultiPartPropBlock;
import dev.noclip.backrooms.props.PropParts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Where Level 0's film-store furniture stands (docs/5-樓層/001-Level0-大廳.md, section 8.3 to 8.5).
 *
 * Like the original Backrooms, most of Level 0 holds nothing at all; the furniture only fills a few places, and fills
 * them full ("nests"): one showroom sector per Stage (every room a display set), a room packed to the ceiling in some
 * Classic and Corridor sectors, a misplaced living room under the Arches, a stockroom booth among the Cubicles, a patio
 * set in some atriums, a lone chair in the middle of a pillar hall, and a few things spilt into the room beside a nest.
 *
 * Everything is decided in template coordinates by the chunk generator (Level 0 repeats one Stage, Level0Space), from
 * the plan without the furniture ({@link Level0ChunkGenerator#baseBlockAt}): a piece only goes where that plan has air
 * over carpet, inside one maze cell (ix, iz in 1..9), off the doorways. Nest cells never take part in Edge Shift.
 * The generator lays the blocks; a multi-block piece's part blocks learn their master as their chunk loads.
 */
final class FilmNests {
	enum Kind { SHOWROOM, PACKED, STOCKROOM, LIVING, PATIO, LONE, SPILL }

	private static final int SALT = 401;
	private static final int CELL = Maze.CELL;
	private static final int FLOOR_Y = Level0ChunkGenerator.FLOOR_Y;
	private static final Direction[] DIRS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

	/** The film props, apart so the plan's own logic loads without the block registry (unit tests). */
	private static final class Pieces {
		private static final Block[] SOFAS = {FilmProps.SOFA_TAN, FilmProps.SOFA_BROWN, FilmProps.SOFA_TROPICAL,
				FilmProps.SOFA_QUILTED, FilmProps.LOVESEAT_FLORAL};
		private static final Block[] RECLINERS = {FilmProps.RECLINER_LEATHER, FilmProps.RECLINER_MAUVE,
				FilmProps.RECLINER_TAN, FilmProps.RECLINER_BLUEGREY};
		private static final Block[] ARMCHAIRS = {FilmProps.SWIVEL_CHAIR_TEAL, FilmProps.ARMCHAIR_WOOD_TRIM,
				FilmProps.ACCENT_CHAIR_DIAMOND};
		private static final Block[] CEILING_SIGNS = {FilmProps.SIGN_SALE75, FilmProps.SIGN_MUST_GO, FilmProps.SIGN_ON_SALE};
		private static final Block[] WALL_SIGNS = {FilmProps.BANNER_NO_CREDIT, FilmProps.SIGN_PIRATE, FilmProps.WATERCOLOR_PRINT};
		private static final Block[] AGAINST_WALL = {FilmProps.CARPET_ROLLS, FilmProps.WICKER_SCREEN, FilmProps.ARMOIRE,
				FilmProps.BOOKCASE_HUTCH, FilmProps.ENTERTAINMENT_CENTER, FilmProps.COAT_RACK};
		private static final Block[] PILES = {FilmProps.FURNITURE_PILE, FilmProps.CHAIR_PILE, FilmProps.CHAIR_PILE,
				FilmProps.SOFA_PILE, FilmProps.OTTOMAN_PILE, FilmProps.MATTRESS_STACK};
		private static final Block[] LONE = {FilmProps.LADDERBACK_CHAIR, FilmProps.LADDERBACK_CHAIR, FilmProps.SCHOOL_CHAIR,
				FilmProps.CARDBOARD_STANDEE, FilmProps.MANNEQUIN, FilmProps.MANNEQUIN_WAVING, FilmProps.TORCHIERE};
		private static final Block[] SPILT = {FilmProps.VHS_SCATTER, FilmProps.VHS_TAPE_ON_FLOOR, FilmProps.BOX_STACK,
				FilmProps.LADDERBACK_CHAIR, FilmProps.OTTOMAN_TUFTED, FilmProps.LAUNDRY_PILE, FilmProps.VHS_TAPE_ON_FLOOR};
	}

	private FilmNests() {
	}

	// ---------------------------------------------------------------- where

	/** A nest chosen for a sector: its cell, its kind and which way it spills. */
	record SectorNest(int cx, int cz, Kind kind, Direction spill) {
	}

	/** What kind of nest a maze cell (template coordinates) is, or null for the empty rest of Level 0. */
	static Kind kindAt(long seed, int cx, int cz) {
		Caches caches = Caches.of(seed);
		long key = cellKey(cx, cz);
		Byte known = caches.kinds.get(key);
		if (known != null) return known < 0 ? null : Kind.values()[known];
		Kind kind = computeKind(seed, cx, cz);
		caches.kinds.put(key, (byte) (kind == null ? -1 : kind.ordinal()));
		return kind;
	}

	static boolean isNestCell(long seed, int cx, int cz) {
		return kindAt(seed, cx, cz) != null;
	}

	/**
	 * Whether a cell lies in its Stage's showroom sector. The maze leaves those rooms open (no core walls; Maze.isWall),
	 * so this may look only at sectors, never at walls.
	 */
	static boolean isShowroomCell(long seed, int cx, int cz) {
		int sx = Math.floorDiv(cx, Maze.SECTOR), sz = Math.floorDiv(cz, Maze.SECTOR);
		return isShowroomSector(seed, sx, sz);
	}

	static boolean isShowroomSector(long seed, int sx, int sz) {
		long chosen = showroomSector(seed, Maze.stageCoord(sx), Maze.stageCoord(sz));
		return chosen != Long.MIN_VALUE && chosen == cellKey(sx, sz);
	}

	private static Kind computeKind(long seed, int cx, int cz) {
		int sx = Math.floorDiv(cx, Maze.SECTOR), sz = Math.floorDiv(cz, Maze.SECTOR);
		if (isShowroomSector(seed, sx, sz)) return eligible(seed, cx, cz) ? Kind.SHOWROOM : null;
		SectorNest nest = sectorNest(seed, sx, sz);
		if (nest != null && nest.cx() == cx && nest.cz() == cz) return nest.kind();
		if (isPatioCell(seed, cx, cz)) return Kind.PATIO;
		for (Direction d : DIRS) {
			int nx = cx - d.getStepX(), nz = cz - d.getStepZ();
			SectorNest beside = sectorNest(seed, Math.floorDiv(nx, Maze.SECTOR), Math.floorDiv(nz, Maze.SECTOR));
			if (beside == null || beside.cx() != nx || beside.cz() != nz || beside.spill() != d) continue;
			if (nest != null && nest.cx() == cx && nest.cz() == cz) continue;
			if (isShowroomCell(seed, cx, cz) || !eligible(seed, cx, cz)) continue;
			return Kind.SPILL;
		}
		return null;
	}

	/** The one nest a sector may hold (the showroom sector and the Stage's safe hub hold none of these). */
	static SectorNest sectorNest(long seed, int sx, int sz) {
		Caches caches = Caches.of(seed);
		long key = cellKey(sx, sz);
		if (caches.sectors.containsKey(key)) return caches.sectors.get(key);
		SectorNest nest = computeSectorNest(seed, sx, sz);
		caches.sectors.put(key, nest);
		return nest;
	}

	private static SectorNest computeSectorNest(long seed, int sx, int sz) {
		if (isSafeSector(sx, sz) || isShowroomSector(seed, sx, sz)) return null;
		Maze.Zone zone = Maze.baseZoneForSector(seed, sx, sz);
		int roll = Math.floorMod(Maze.hash(seed, sx, sz, SALT), 100);
		Kind kind = switch (zone) {
			case CLASSIC -> roll < 20 ? Kind.PACKED : null;
			case CORRIDORS -> roll < 30 ? Kind.PACKED : null;
			case ARCHES -> roll < 30 ? Kind.LIVING : null;
			case CUBICLES -> roll < 60 ? Kind.STOCKROOM : null;
			case PILLARS -> roll < 60 ? Kind.LONE : null;
			default -> null;
		};
		if (kind == null) return null;
		int cells = Maze.SECTOR * Maze.SECTOR;
		int start = Math.floorMod(Maze.hash(seed, sx, sz, SALT + 1), cells);
		Direction spill = DIRS[Math.floorMod(Maze.hash(seed, sx, sz, SALT + 2), 4)];
		for (int i = 0; i < cells; i++) {
			int pick = (start + i * 7) % cells;
			int cx = sx * Maze.SECTOR + pick % Maze.SECTOR, cz = sz * Maze.SECTOR + pick / Maze.SECTOR;
			if (eligible(seed, cx, cz)) return new SectorNest(cx, cz, kind, kind == Kind.LONE ? null : spill);
		}
		return null;
	}

	/** The sector a Stage keeps for its showroom (packed as a cell key), or Long.MIN_VALUE if it has no ordinary one. */
	static long showroomSector(long seed, int stx, int stz) {
		Caches caches = Caches.of(seed);
		long key = cellKey(stx, stz);
		Long known = caches.showrooms.get(key);
		if (known != null) return known;
		// The ordinary sector with the most free rooms (no staircase complex, Manila room or exit claiming them), a
		// Classic one by preference when it has at least two thirds of its rooms free; ties broken by the seed.
		long bestClassic = Long.MIN_VALUE, bestOther = Long.MIN_VALUE;
		int classicFree = -1, otherFree = -1;
		long tie = Maze.hash(seed, stx, stz, SALT + 3);
		for (int lz = 0; lz < Maze.STAGE_SECTORS; lz++) {
			for (int lx = 0; lx < Maze.STAGE_SECTORS; lx++) {
				int sx = stx * Maze.STAGE_SECTORS + lx, sz = stz * Maze.STAGE_SECTORS + lz;
				if (isSafeSector(sx, sz)) continue;
				Maze.Zone zone = Maze.baseZoneForSector(seed, sx, sz);
				boolean classic = zone == Maze.Zone.CLASSIC;
				if (!classic && zone != Maze.Zone.ARCHES && zone != Maze.Zone.PILLARS && zone != Maze.Zone.CUBICLES
						&& zone != Maze.Zone.CORRIDORS) {
					continue;
				}
				int free = 0;
				for (int i = 0; i < Maze.SECTOR * Maze.SECTOR; i++) {
					if (eligible(seed, sx * Maze.SECTOR + i % Maze.SECTOR, sz * Maze.SECTOR + i / Maze.SECTOR)) free++;
				}
				int score = free * 64 + (int) Math.floorMod(tie >>> (lx * 5 + lz), 64);
				if (classic && score > classicFree) {
					classicFree = score;
					bestClassic = cellKey(sx, sz);
				} else if (!classic && score > otherFree) {
					otherFree = score;
					bestOther = cellKey(sx, sz);
				}
			}
		}
		long chosen = classicFree >= 24 * 64 || otherFree < 0 || classicFree >= otherFree ? bestClassic : bestOther;
		if (chosen == Long.MIN_VALUE) chosen = bestOther;
		caches.showrooms.put(key, chosen);
		return chosen;
	}

	/** The origin sector, and each Stage's safe hub (Maze keeps a Classic sector there), stay empty. */
	static boolean isSafeSector(int sx, int sz) {
		if (sx == 0 && sz == 0) return true;
		int stx = Maze.stageCoord(sx), stz = Maze.stageCoord(sz);
		int lx = Math.floorMod(sx, Maze.STAGE_SECTORS), lz = Math.floorMod(sz, Maze.STAGE_SECTORS);
		return stx == 0 && stz == 0 ? lx == 0 && lz == 0 : lx == 2 && lz == 2;
	}

	/** An ordinary room: none of the planned rooms, doors, stairs, pits or atriums. */
	private static boolean eligible(long seed, int cx, int cz) {
		int x = cx * CELL + Maze.CENTER, z = cz * CELL + Maze.CENTER;
		if (nearOrigin(cx, cz)) return false;
		Maze.Zone zone = Maze.zoneAt(seed, x, z);
		if (zone == Maze.Zone.CHASM || zone == Maze.Zone.MEGATHALL || zone == Maze.Zone.PITS
				|| zone == Maze.Zone.RED_ROOM) {
			return false;
		}
		return !ManilaRoomPlan.isProtectedCell(seed, cx, cz)
				&& !StaircasePlan.isProtectedCell(seed, cx, cz)
				&& !Maze.isStairwellCell(seed, cx, cz)
				&& !ZonePoiPlan.isProtectedCell(seed, cx, cz)
				&& !Exits.isProtectedCell(seed, cx, cz)
				&& !Maze.isPitCell(seed, cx, cz)
				&& !Maze.isSunkenCell(seed, cx, cz)
				&& !Maze.isAtriumCell(seed, cx, cz);
	}

	/** The rooms touching blocks -32..31 round the origin, kept as generated (Level 0's own checks stand there). */
	private static boolean nearOrigin(int cx, int cz) {
		return cx * CELL <= 31 && cx * CELL + CELL - 1 >= -32 && cz * CELL <= 31 && cz * CELL + CELL - 1 >= -32;
	}

	/** Half the atriums get a patio set in their north-west cell. */
	private static boolean isPatioCell(long seed, int cx, int cz) {
		if (Math.floorMod(cx, 2) != 0 || Math.floorMod(cz, 2) != 0 || nearOrigin(cx, cz)) return false;
		if (!Maze.isAtriumCell(seed, cx, cz)) return false;
		int sx = Math.floorDiv(cx, Maze.SECTOR), sz = Math.floorDiv(cz, Maze.SECTOR);
		if (isSafeSector(sx, sz) || isShowroomSector(seed, sx, sz)) return false;
		if (ZonePoiPlan.isProtectedCell(seed, cx, cz) || Exits.isProtectedCell(seed, cx, cz)) return false;
		return Math.floorMod(Maze.hash(seed, cx / 2, cz / 2, SALT + 4), 2) == 0;
	}

	// ---------------------------------------------------------------- what

	/** The furniture block at a template position, or null. Only asked where the plan without furniture has air. */
	static BlockState blockAt(long seed, int x, int y, int z) {
		if (y <= FLOOR_Y || y > FLOOR_Y + 24) return null;
		int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
		Kind kind = kindAt(seed, cx, cz);
		if (kind == null) return null;
		return plan(seed, cx, cz, kind).blocks.get(BlockPos.asLong(x, y, z));
	}

	/** The master of the multi-block piece a part block at this template position belongs to, or null. */
	static BlockPos masterOf(long seed, int x, int y, int z) {
		int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
		Kind kind = kindAt(seed, cx, cz);
		if (kind == null) return null;
		Long master = plan(seed, cx, cz, kind).masters.get(BlockPos.asLong(x, y, z));
		return master == null ? null : BlockPos.of(master);
	}

	static Plan plan(long seed, int cx, int cz, Kind kind) {
		Caches caches = Caches.of(seed);
		long key = cellKey(cx, cz);
		Plan plan = caches.plans.get(key);
		if (plan == null) {
			plan = build(seed, cx, cz, kind);
			caches.plans.put(key, plan);
		}
		return plan;
	}

	/** One cell's furniture: block states by position, and each part block's master. */
	static final class Plan {
		final Map<Long, BlockState> blocks = new HashMap<>();
		final Map<Long, Long> masters = new HashMap<>();
		final List<Block> pieces = new ArrayList<>();
	}

	private static Plan build(long seed, int cx, int cz, Kind kind) {
		Builder b = new Builder(seed, cx, cz);
		long h = Maze.hash(seed, cx, cz, SALT + 5);
		switch (kind) {
			case SHOWROOM -> showroom(b, seed, cx, cz, h);
			case PACKED -> packed(b, h, false);
			case STOCKROOM -> packed(b, h, true);
			case LIVING -> living(b, h, true);
			case PATIO -> patio(b, h);
			case LONE -> lone(b, h);
			case SPILL -> spill(b, h);
		}
		return b.plan;
	}

	// ---------------------------------------------------------------- the nests

	private static void showroom(Builder b, long seed, int cx, int cz, long h) {
		int sx = Math.floorDiv(cx, Maze.SECTOR), sz = Math.floorDiv(cz, Maze.SECTOR);
		int lx = Math.floorMod(cx, Maze.SECTOR), lz = Math.floorMod(cz, Maze.SECTOR);
		// Fixed roles by place in the sector: the store front near one corner, the VHS corner, the piled-up back.
		long roles = Maze.hash(seed, sx, sz, SALT + 6);
		int front = Math.floorMod(roles, 4);
		int frontLx = (front & 1) == 0 ? 0 : Maze.SECTOR - 1, frontLz = (front & 2) == 0 ? 0 : Maze.SECTOR - 1;
		int backLx = Maze.SECTOR - 1 - frontLx, backLz = Maze.SECTOR - 1 - frontLz;
		int distance = Math.abs(lx - frontLx) + Math.abs(lz - frontLz);
		if (lx == frontLx && lz == frontLz) {
			storeFront(b, h);
			return;
		}
		if (lx == Math.floorMod(roles >>> 8, Maze.SECTOR) && lz == Math.floorMod(roles >>> 16, Maze.SECTOR)) {
			vhsCorner(b, h);
			return;
		}
		// The deep end of the showroom is piled up (section 8.5: deeper, more piled and more disordered).
		if (Math.abs(lx - backLx) + Math.abs(lz - backLz) <= 1) {
			packed(b, h, false);
			return;
		}
		// One in ten rooms repeats the room west of it exactly, price tags and all.
		long setHash = h;
		if (Math.floorMod(h >>> 40, 10) == 0 && lx > 0) {
			setHash = Maze.hash(b.seed, cx - 1, cz, SALT + 5);
		}
		boolean misplaced = Math.floorMod(setHash >>> 20, 100) < 25 + distance * 3;
		int roll = Math.floorMod(setHash >>> 8, 100);
		if (roll < 40) living(b, setHash, misplaced);
		else if (roll < 60) bedroom(b, setHash, misplaced);
		else if (roll < 75) dining(b, setHash, misplaced);
		else if (roll < 90) reclinerRow(b, setHash, misplaced);
		else patio(b, setHash);
		// The store around the sets: sale signs overhead, banners on the walls, rolled carpet against them.
		if (Math.floorMod(h >>> 28, 10) < 7) b.ceilingSign(pick(Pieces.CEILING_SIGNS, h >>> 30), h);
		if (Math.floorMod(h >>> 33, 10) < 4) b.wallSign(pick(Pieces.WALL_SIGNS, h >>> 35), h >>> 3);
		if (Math.floorMod(h >>> 37, 10) < 4) b.againstWall(pick(Pieces.AGAINST_WALL, h >>> 39), h >>> 5);
	}

	private static void storeFront(Builder b, long h) {
		Frame f = b.frame(h);
		f.at(FilmProps.CHECKOUT_COUNTER, -1, 1, 0);
		f.at(FilmProps.MANNEQUIN, -3, -1, 0);
		f.at(FilmProps.MANNEQUIN_WAVING, 3, -1, 0);
		f.at(FilmProps.CARDBOARD_STANDEE, 2, 3, 2);
		f.at(FilmProps.SHIP_WHEEL, -3, 3, 1);
		f.at(FilmProps.THRONE, 0, -3, 0);
		f.at(FilmProps.FAX_MACHINE, 1, 2, 2);
		b.ceilingSign(FilmProps.SIGN_MUST_GO, h);
		b.wallSign(FilmProps.BANNER_NO_CREDIT, h >>> 3);
	}

	private static void vhsCorner(Builder b, long h) {
		Frame f = b.frame(h);
		f.at(FilmProps.TV_VCR, 0, 1, 2);
		f.at(FilmProps.VHS_SHELF, -2, -2, 0);
		f.at(FilmProps.VHS_SHELF, -1, -2, 0);
		f.at(FilmProps.VHS_SHELF, 1, -2, 0);
		f.at(FilmProps.VHS_PILE_LARGE, 2, 2, 0);
		f.at(FilmProps.VHS_BOX, -2, 1, 0);
		f.at(FilmProps.VHS_PILE_SMALL, -1, 2, 1);
		f.at(FilmProps.VHS_SCATTER, 0, -1, 0);
		f.at(FilmProps.VHS_SCATTER, 1, 0, 3);
		f.at(FilmProps.VHS_TAPE_ON_FLOOR, -1, 0, 1);
		f.at(FilmProps.RECLINER_LEATHER, 0, -2, 0);
	}

	/** A living room: sofa, coffee table on a rug, two chairs facing the sofa, lamps. Misplaced: one thing is wrong. */
	private static void living(Builder b, long h, boolean misplaced) {
		Frame f = b.frame(h);
		int wrong = misplaced ? 1 + Math.floorMod(h >>> 44, 3) : 0;
		Block sofa = pick(Pieces.SOFAS, h >>> 12);
		if (wrong == 1) f.at(sofa, 1, -2, 2); // the sofa turned its back on the room
		else f.at(sofa, -1, -2, 0);
		f.at(FilmProps.ORIENTAL_RUG, 0, -1, 0);
		f.at(FilmProps.COFFEE_TABLE_GLASS, 0, 0, 0);
		f.at(pick(Pieces.RECLINERS, h >>> 16), -1, 2, wrong == 2 ? 1 : 2); // one chair staring at the wall
		f.at(pick(Pieces.ARMCHAIRS, h >>> 18), 1, 2, 2);
		f.at(FilmProps.END_TABLE_LAMP, -3, -2, 0);
		f.at(FilmProps.TORCHIERE, 3, -2, 0);
		if (wrong == 3) f.at(FilmProps.SHOWROOM_BED, 2, 1, 1); // a bed where the room should be
		else f.at(FilmProps.TV_TRAY, 3, 1, 3);
	}

	private static void bedroom(Builder b, long h, boolean misplaced) {
		Frame f = b.frame(h);
		f.at(FilmProps.SHOWROOM_BED, -1, 1, misplaced ? 2 : 0);
		f.at(FilmProps.NIGHTSTAND, -2, 1, 0);
		f.at(FilmProps.NIGHTSTAND, 1, 1, 0);
		f.at(FilmProps.DRESSER, 0, -3, 2);
		f.at(FilmProps.ARMOIRE, 3, -2, 3);
		f.at(FilmProps.LAUNDRY_BASKET, -3, -2, 1);
		b.ceiling(FilmProps.CHANDELIER, 5, 5);
	}

	private static void dining(Builder b, long h, boolean misplaced) {
		Frame f = b.frame(h);
		if (misplaced) {
			// The dining set traded for two sofas squeezed face to face.
			f.at(pick(Pieces.SOFAS, h >>> 12), -1, -1, 0);
			f.at(pick(Pieces.SOFAS, h >>> 14), 1, 1, 2);
		} else {
			f.at(FilmProps.DINING_SET, -1, 0, 0);
		}
		f.at(FilmProps.BOOKCASE_HUTCH, 3, -2, 3);
		f.at(FilmProps.BISTRO_SET, -3, 2, 0);
		b.ceiling(FilmProps.CHANDELIER, 5, 5);
	}

	/** A row of recliners all facing one way, a TV in front of them. Misplaced: they face the wall instead. */
	private static void reclinerRow(Builder b, long h, boolean misplaced) {
		Frame f = b.frame(h);
		for (int u = -2; u <= 2; u++) f.at(pick(Pieces.RECLINERS, h >>> (u + 3) * 4), u, -1, misplaced ? 2 : 0);
		f.at(FilmProps.FIVE_LEGGED_STOOL, -2, 1, 0);
		if (!misplaced) f.at(FilmProps.TV_VCR, 0, 2, 2);
		f.at(FilmProps.OTTOMAN_DIAMOND, 1, 1, 0);
	}

	private static void patio(Builder b, long h) {
		Frame f = b.frame(h);
		f.at(FilmProps.PATIO_UMBRELLA_SET, -1, 0, 0);
		f.at(FilmProps.SUN_LOUNGER, 2, 1, 2);
		f.at(FilmProps.SUN_LOUNGER, 3, 1, 2);
		f.at(FilmProps.WICKER_CHAIR, -3, 0, 1);
		f.at(FilmProps.RESIN_CHAIR, -3, -2, 1);
	}

	/**
	 * A room packed to the ceiling: a pile in each corner quarter, the gaps filled with boxes, a one-block path left
	 * along the walls and through the middle. A stockroom (Cubicles) is the store's back room: boxes, mattresses,
	 * rolled carpet, laundry.
	 */
	private static void packed(Builder b, long h, boolean stockroom) {
		int[][] quarters = {{2, 2}, {6, 2}, {2, 6}, {6, 6}};
		for (int q = 0; q < quarters.length; q++) {
			long qh = Maze.hash(b.seed, b.cx * 4 + q, b.cz, SALT + 7) ^ h;
			int x0 = quarters[q][0], z0 = quarters[q][1];
			if (stockroom) {
				if (Math.floorMod(qh, 4) == 0) continue;
				Block big = Math.floorMod(qh >>> 4, 3) == 0 ? FilmProps.CARPET_ROLLS : FilmProps.MATTRESS_STACK;
				b.putIn(big, x0, z0, x0 + 2, z0 + 2, qh >>> 8);
				Block[] small = {FilmProps.BOX_STACK, FilmProps.BOX_STACK, FilmProps.BOX_STACK, FilmProps.LAUNDRY_PILE,
						FilmProps.LAUNDRY_BASKET, FilmProps.FAX_MACHINE, FilmProps.BARE_MATTRESS};
				b.fill(small, x0, z0, x0 + 2, z0 + 2, qh >>> 12, 80);
			} else {
				b.putIn(pick(Pieces.PILES, qh), x0, z0, x0 + 2, z0 + 2, qh >>> 8);
				Block[] small = {FilmProps.BOX_STACK, FilmProps.BOX_STACK, FilmProps.OTTOMAN_TUFTED,
						FilmProps.LADDERBACK_CHAIR, FilmProps.SCHOOL_CHAIR};
				b.fill(small, x0, z0, x0 + 2, z0 + 2, qh >>> 12, 90);
			}
		}
	}

	/** One thing alone in the middle of a pillar hall, facing the way you most likely came. */
	private static void lone(Builder b, long h) {
		Block block = pick(Pieces.LONE, h);
		Direction facing = DIRS[Math.floorMod(h >>> 8, 4)];
		int[][] spots = {{5, 4}, {4, 5}, {6, 5}, {5, 6}, {5, 3}, {3, 5}, {7, 5}, {5, 7}};
		int start = Math.floorMod(h >>> 12, spots.length);
		for (int i = 0; i < spots.length; i++) {
			int[] s = spots[(start + i) % spots.length];
			if (b.put(block, s[0], s[1], facing)) return;
		}
	}

	/** One to three things that seem to have come out of the nest next door. */
	private static void spill(Builder b, long h) {
		int count = 1 + Math.floorMod(h, 3);
		for (int i = 0; i < count; i++) {
			long ih = Maze.hash(b.seed, b.cx, b.cz * 8 + i, SALT + 8);
			Block block = pick(Pieces.SPILT, ih);
			for (int t = 0; t < 6; t++) {
				int ix = 2 + Math.floorMod(ih >>> (4 + t * 6), 7), iz = 2 + Math.floorMod(ih >>> (7 + t * 6), 7);
				if (b.put(block, ix, iz, DIRS[Math.floorMod(ih >>> (2 + t), 4)])) break;
			}
		}
	}

	private static Block pick(Block[] blocks, long h) {
		return blocks[Math.floorMod(h, blocks.length)];
	}

	// ---------------------------------------------------------------- placing

	/** A set laid out around the cell centre: u to the right of `front`, v toward it; rot turns a piece clockwise. */
	record Frame(Builder b, Direction front) {
		boolean at(Block block, int u, int v, int rot) {
			Direction right = front.getClockWise();
			int ix = Maze.CENTER + right.getStepX() * u + front.getStepX() * v;
			int iz = Maze.CENTER + right.getStepZ() * u + front.getStepZ() * v;
			Direction facing = front;
			for (int i = 0; i < Math.floorMod(rot, 4); i++) facing = facing.getClockWise();
			return b.put(block, ix, iz, facing);
		}
	}

	static final class Builder {
		final long seed;
		final int cx, cz;
		final Plan plan = new Plan();
		private final Set<Long> taken = new HashSet<>();
		private final Map<Long, BlockState> base = new HashMap<>();

		Builder(long seed, int cx, int cz) {
			this.seed = seed;
			this.cx = cx;
			this.cz = cz;
		}

		Frame frame(long h) {
			return new Frame(this, DIRS[Math.floorMod(h >>> 2, 4)]);
		}

		/** A floor-standing piece with its master at (ix, iz) just above the floor. */
		boolean put(Block block, int ix, int iz, Direction facing) {
			BlockPos master = new BlockPos(cx * CELL + ix, FLOOR_Y + 1, cz * CELL + iz);
			List<BlockPos> cells = block instanceof MultiPartPropBlock multi
					? multi.occupiedPositions(master, facing) : List.of(master);
			for (BlockPos p : cells) {
				if (!free(p)) return false;
				if (p.getY() == FLOOR_Y + 1 && (!isFloor(baseAt(p.below())) || nextToOpening(p))) return false;
			}
			record(block, master, facing, cells);
			return true;
		}

		/** The first spot in a rectangle (and turn) where a piece fits wholly inside it. */
		boolean putIn(Block block, int x0, int z0, int x1, int z1, long h) {
			int start = Math.floorMod(h, 4);
			for (int t = 0; t < 4; t++) {
				Direction facing = DIRS[(start + t) % 4];
				for (int ix = x0; ix <= x1; ix++) {
					for (int iz = z0; iz <= z1; iz++) {
						BlockPos master = new BlockPos(cx * CELL + ix, FLOOR_Y + 1, cz * CELL + iz);
						List<BlockPos> cells = block instanceof MultiPartPropBlock multi
								? multi.occupiedPositions(master, facing) : List.of(master);
						boolean inside = true;
						for (BlockPos p : cells) {
							int px = p.getX() - cx * CELL, pz = p.getZ() - cz * CELL;
							if (px < x0 || px > x1 || pz < z0 || pz > z1) inside = false;
						}
						if (inside && put(block, ix, iz, facing)) return true;
					}
				}
			}
			return false;
		}

		/** Fill a rectangle's remaining floor with small pieces, each spot with the given chance (percent). */
		void fill(Block[] blocks, int x0, int z0, int x1, int z1, long h, int chance) {
			int i = 0;
			for (int ix = x0; ix <= x1; ix++) {
				for (int iz = z0; iz <= z1; iz++, i++) {
					long ih = Maze.hash(seed, cx * CELL + ix, cz * CELL + iz, SALT + 9) ^ h;
					if (Math.floorMod(ih, 100) >= chance) continue;
					put(pick(blocks, ih >>> 7), ix, iz, DIRS[Math.floorMod(ih >>> 3, 4)]);
				}
			}
		}

		/** A piece hung just under the ceiling over (ix, iz). */
		boolean ceiling(Block block, int ix, int iz) {
			int x = cx * CELL + ix, z = cz * CELL + iz;
			for (int y = FLOOR_Y + 3; y <= FLOOR_Y + 20; y++) {
				if (baseAt(new BlockPos(x, y, z)).isAir()) continue;
				BlockPos at = new BlockPos(x, y - 1, z);
				if (y - 1 < FLOOR_Y + 3 || !free(at)) return false;
				record(block, at, Direction.SOUTH, List.of(at));
				return true;
			}
			return false;
		}

		/** A sale sign over the walkway near one side of the room. */
		void ceilingSign(Block block, long h) {
			int[][] spots = {{5, 2}, {2, 5}, {8, 5}, {5, 8}};
			int start = Math.floorMod(h, spots.length);
			for (int i = 0; i < spots.length; i++) {
				int[] s = spots[(start + i) % spots.length];
				if (ceiling(block, s[0], s[1])) return;
			}
		}

		/** A sign hung on a wall at eye height, facing into the room. */
		void wallSign(Block block, long h) {
			int start = Math.floorMod(h, 4);
			for (int i = 0; i < 4; i++) {
				Direction facing = DIRS[(start + i) % 4];
				for (int k : new int[] {5, 4, 6, 3, 7}) {
					int[] s = edgeSpot(facing, k);
					BlockPos at = new BlockPos(cx * CELL + s[0], FLOOR_Y + 2, cz * CELL + s[1]);
					BlockPos wall = at.relative(facing.getOpposite());
					if (!free(at) || baseAt(wall).isAir() || !baseAt(at.below()).isAir()) continue;
					record(block, at, facing, List.of(at));
					return;
				}
			}
		}

		/** Something tall standing back to a wall. */
		void againstWall(Block block, long h) {
			int start = Math.floorMod(h, 4);
			for (int i = 0; i < 4; i++) {
				Direction facing = DIRS[(start + i) % 4];
				for (int k : new int[] {2, 7, 3, 6}) {
					int[] s = edgeSpot(facing, k);
					BlockPos at = new BlockPos(cx * CELL + s[0], FLOOR_Y + 1, cz * CELL + s[1]);
					if (baseAt(at.relative(facing.getOpposite())).isAir()) continue;
					if (put(block, s[0], s[1], facing)) return;
				}
			}
		}

		/** The spot along the wall a piece facing `facing` would have its back to, k blocks along that wall. */
		private static int[] edgeSpot(Direction facing, int k) {
			return switch (facing) {
				case SOUTH -> new int[] {k, 1};
				case NORTH -> new int[] {k, CELL - 1};
				case EAST -> new int[] {1, k};
				default -> new int[] {CELL - 1, k};
			};
		}

		private boolean free(BlockPos p) {
			int ix = p.getX() - cx * CELL, iz = p.getZ() - cz * CELL;
			if (ix < 1 || ix > CELL - 1 || iz < 1 || iz > CELL - 1) return false;
			if (taken.contains(p.asLong())) return false;
			return baseAt(p).isAir();
		}

		/** A floor block beside an opening in the room's outer wall: kept clear so no doorway is blocked. */
		private boolean nextToOpening(BlockPos p) {
			int ix = p.getX() - cx * CELL, iz = p.getZ() - cz * CELL;
			if (ix == 1 && baseAt(p.west()).isAir()) return true;
			if (ix == CELL - 1 && baseAt(p.east()).isAir()) return true;
			if (iz == 1 && baseAt(p.north()).isAir()) return true;
			return iz == CELL - 1 && baseAt(p.south()).isAir();
		}

		private BlockState baseAt(BlockPos p) {
			return base.computeIfAbsent(p.asLong(), k -> Level0ChunkGenerator.baseBlockAt(seed, p.getX(), p.getY(), p.getZ(),
					Maze.EpochSource.ZERO));
		}

		private static boolean isFloor(BlockState state) {
			return state.is(ModBlocks.CARPET) || state.is(ModBlocks.DRY_CARPET) || state.is(ModBlocks.THICK_CARPET);
		}

		private void record(Block block, BlockPos master, Direction facing, List<BlockPos> cells) {
			BlockState state = block.defaultBlockState();
			if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
				state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
			}
			BlockState part = BackroomsProps.PROP_PART.defaultBlockState();
			for (BlockPos p : cells) {
				taken.add(p.asLong());
				if (p.equals(master)) {
					plan.blocks.put(p.asLong(), state);
				} else {
					plan.blocks.put(p.asLong(), part);
					plan.masters.put(p.asLong(), master.asLong());
				}
			}
			plan.pieces.add(block);
		}
	}

	// ---------------------------------------------------------------- the world

	static void register() {
		// The generator lays every block of a piece; its part blocks learn their master once their chunk has loaded.
		PropParts.linkOnLoad(Level0::is, (level, pos) -> {
			long seed = Level0ChunkGenerator.mazeSeed(level.getChunkSource().randomState());
			int tx = Level0Space.template(pos.getX()), tz = Level0Space.template(pos.getZ());
			BlockPos master = masterOf(seed, tx, pos.getY(), tz);
			return master == null ? null : master.offset(pos.getX() - tx, 0, pos.getZ() - tz);
		});
	}

	// ---------------------------------------------------------------- caches

	private static long cellKey(int a, int b) {
		return ((long) a << 32) ^ (b & 0xFFFFFFFFL);
	}

	/** Per thread (the generator runs on several), cleared when the seed changes or they grow large. */
	private static final class Caches {
		private static final ThreadLocal<Caches> LOCAL = ThreadLocal.withInitial(Caches::new);
		long seed;
		boolean set;
		final Map<Long, Byte> kinds = new HashMap<>();
		final Map<Long, SectorNest> sectors = new HashMap<>();
		final Map<Long, Long> showrooms = new HashMap<>();
		final Map<Long, Plan> plans = new HashMap<>();

		static Caches of(long seed) {
			Caches c = LOCAL.get();
			if (!c.set || c.seed != seed || c.kinds.size() > 20000 || c.plans.size() > 400) {
				c.kinds.clear();
				c.sectors.clear();
				c.showrooms.clear();
				c.plans.clear();
				c.seed = seed;
				c.set = true;
			}
			return c;
		}
	}
}
