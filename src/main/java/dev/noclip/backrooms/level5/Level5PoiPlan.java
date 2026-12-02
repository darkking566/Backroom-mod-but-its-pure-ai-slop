package dev.noclip.backrooms.level5;

import static dev.noclip.backrooms.level5.Level5Plan.BOILER_START_J;
import static dev.noclip.backrooms.level5.Level5Plan.CELL;
import static dev.noclip.backrooms.level5.Level5Plan.N;
import static dev.noclip.backrooms.level5.Level5Plan.SIZE;

import dev.noclip.backrooms.level5.Level5Plan.CorridorVariant;
import dev.noclip.backrooms.level5.Level5Plan.PlacedExit;
import dev.noclip.backrooms.level5.Level5Plan.ZoneKind;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure deterministic POI planner for Level 5 ("Terror Hotel").
 * Places all 24 documented POIs across 4 rarity tiers (8 Common, 8 Uncommon, 5 Rare, 3 Ultra-Rare)
 * plus M.E.G. Housekeeping Outpost &amp; Beverly Room's "The Originals" table per 112x112 region
 * without overlapping exits, landing points, Beverly entrances, or Boiler vertical shafts.
 */
final class Level5PoiPlan {
	private static final int POI_SALT = 577;
	private static final ConcurrentHashMap<Key, Level5PoiPlan> CACHE = new ConcurrentHashMap<>();

	enum PoiRarity {
		COMMON,
		UNCOMMON,
		RARE,
		ULTRA_RARE
	}

	enum PoiKind {
		// Common (8)
		UNCOLLECTED_CART(PoiRarity.COMMON),
		HALF_PACKED_LUGGAGE(PoiRarity.COMMON),
		SPINNING_PHONOGRAPH(PoiRarity.COMMON),
		RINGING_PHONE(PoiRarity.COMMON),
		LUGGAGE_BARRICADE(PoiRarity.COMMON),
		VANISHING_STAIN(PoiRarity.COMMON),
		LEAKING_PIPE_SPOT(PoiRarity.COMMON),
		MECHANIC_CORNER(PoiRarity.COMMON),
		// Uncommon (8)
		HOTEL_HOME(PoiRarity.UNCOMMON),
		MEG_HOUSEKEEPING(PoiRarity.UNCOMMON),
		LOST_HALLWAYS_STUDY(PoiRarity.UNCOMMON),
		ETERNAL_BANQUET(PoiRarity.UNCOMMON),
		STARING_GALLERY(PoiRarity.UNCOMMON),
		LOCKED_LUXURY_SUITE(PoiRarity.UNCOMMON),
		ENGINEER_LOG(PoiRarity.UNCOMMON),
		MOTH_NEST_OUTSKIRTS(PoiRarity.UNCOMMON),
		LUGGAGE_ROOM(PoiRarity.UNCOMMON),
		// Rare (6)
		ORIGINALS_TABLE(PoiRarity.RARE),
		SAMANTHA_NOOK(PoiRarity.RARE),
		STUCK_ELEVATOR(PoiRarity.RARE),
		PARTY_WALL(PoiRarity.RARE),
		FURNACE_WHISPERS(PoiRarity.RARE),
		LOST_AND_FOUND(PoiRarity.RARE),
		// Ultra-Rare (3)
		BEAST_OFFICE(PoiRarity.ULTRA_RARE),
		VESTIBULE(PoiRarity.ULTRA_RARE),
		MOTH_QUEEN_BOILER(PoiRarity.ULTRA_RARE);

		final PoiRarity rarity;

		PoiKind(PoiRarity rarity) {
			this.rarity = rarity;
		}
	}

	record PlacedPoi(PoiKind kind, int cellI, int cellJ) {
		int cell() {
			return Level5Plan.cell(cellI, cellJ);
		}
	}

	private record Key(long seed, int rx, int rz) {
	}

	final List<PlacedPoi> pois = new ArrayList<>();
	private final Map<Integer, PlacedPoi> byCell = new HashMap<>();

	static Level5PoiPlan of(long seed, int rx, int rz) {
		if (CACHE.size() > 512) CACHE.clear();
		return CACHE.computeIfAbsent(new Key(seed, rx, rz), k -> new Level5PoiPlan(seed, rx, rz));
	}

	static PlacedPoi atCell(long seed, int x, int z) {
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		int px = Math.floorMod(x, SIZE), pz = Math.floorMod(z, SIZE);
		return of(seed, rx, rz).byCell.get(Level5Plan.cell(px / CELL, pz / CELL));
	}

	PlacedPoi atCellIndex(int cell) {
		return byCell.get(cell);
	}

	private Level5PoiPlan(long seed, int rx, int rz) {
		Level5Plan plan = Level5Plan.of(seed, rx, rz);
		SplittableRandom rng = new SplittableRandom(Level5Layout.hash(seed, rx, rz, POI_SALT));
		Set<Integer> blocked = buildBlockedSet(seed, rx, rz, plan);

		// 1. Guaranteed Faction Anchors: M.E.G. Housekeeping Outpost at Main/Boiler junction & The Originals in Beverly (5,5)
		int megCell = pickMegJunctionCell(plan, blocked, rng);
		if (megCell >= 0) place(PoiKind.MEG_HOUSEKEEPING, megCell, blocked);
		int origCell = Level5Plan.cell(5, 5);
		if (!blocked.contains(origCell)) place(PoiKind.ORIGINALS_TABLE, origCell, blocked);

		Map<ZoneKind, List<Integer>> byZone = collectAvailableCellsByZone(plan, blocked);

		// 2. Common POIs (#1..#8): pick 6 per region across Main Hall & Boiler Wing
		PoiKind[] commonOrder = {
				PoiKind.UNCOLLECTED_CART, PoiKind.HALF_PACKED_LUGGAGE, PoiKind.SPINNING_PHONOGRAPH,
				PoiKind.RINGING_PHONE, PoiKind.LUGGAGE_BARRICADE, PoiKind.VANISHING_STAIN,
				PoiKind.LEAKING_PIPE_SPOT, PoiKind.MECHANIC_CORNER
		};
		shuffleKinds(rng, commonOrder);
		int commonPlaced = 0;
		for (PoiKind k : commonOrder) {
			if (commonPlaced >= 6 && rng.nextInt(100) < 50) continue;
			if (tryPlaceKind(k, plan, rng, byZone, blocked)) commonPlaced++;
		}

		// 3. Uncommon POIs (#9, #11..#16 + Luggage Room)
		PoiKind[] uncommonKinds = {
				PoiKind.HOTEL_HOME, PoiKind.LOST_HALLWAYS_STUDY, PoiKind.ETERNAL_BANQUET,
				PoiKind.STARING_GALLERY, PoiKind.LOCKED_LUXURY_SUITE, PoiKind.ENGINEER_LOG,
				PoiKind.MOTH_NEST_OUTSKIRTS, PoiKind.LUGGAGE_ROOM
		};
		for (PoiKind k : uncommonKinds) {
			if (rng.nextInt(100) < 32) tryPlaceKind(k, plan, rng, byZone, blocked);
		}

		// 4. Rare POIs (#18..#21 + Lost & Found Switchboard)
		PoiKind[] rareKinds = {
				PoiKind.SAMANTHA_NOOK, PoiKind.STUCK_ELEVATOR, PoiKind.PARTY_WALL,
				PoiKind.FURNACE_WHISPERS, PoiKind.LOST_AND_FOUND
		};
		for (PoiKind k : rareKinds) {
			if (rng.nextInt(100) < 24) tryPlaceKind(k, plan, rng, byZone, blocked);
		}

		// 5. Ultra-Rare POIs (#22..#24): keep origin (0,0) free of ultra-rare Boss rooms
		PoiKind[] ultraKinds = {PoiKind.BEAST_OFFICE, PoiKind.VESTIBULE, PoiKind.MOTH_QUEEN_BOILER};
		for (PoiKind k : ultraKinds) {
			if (rx == 0 && rz == 0 && k != PoiKind.VESTIBULE) continue;
			if (rng.nextInt(100) < 10) tryPlaceKind(k, plan, rng, byZone, blocked);
		}
	}

	private static Set<Integer> buildBlockedSet(long seed, int rx, int rz, Level5Plan plan) {
		Set<Integer> blocked = new HashSet<>();
		for (PlacedExit pe : plan.exits) blocked.add(pe.cell());
		int[] land = Level5Layout.landing(seed, rx * SIZE, rz * SIZE);
		int li = Math.floorMod(land[0], SIZE) / CELL;
		int lj = Math.floorMod(land[1], SIZE) / CELL;
		blocked.add(Level5Plan.cell(li, lj));

		// Protect Beverly Room central Mahjong table, all 4 entrances, Boiler Pit, and Descent shaft
		blocked.add(Level5Plan.cell(7, 7));
		blocked.add(Level5Plan.cell(7, 5));
		blocked.add(Level5Plan.cell(5, 7));
		blocked.add(Level5Plan.cell(9, 7));
		blocked.add(Level5Plan.cell(7, 9));
		for (int c = 0; c < N * N; c++) {
			if (plan.hasAtrium382 && Level5Atrium382.inAtriumFootprint((c % N) * CELL + 3, (c / N) * CELL + 3)) {
				blocked.add(c);
				continue;
			}
			ZoneKind z = plan.zones[c];
			if (z == ZoneKind.BOILER_PIT || z == ZoneKind.DESCENT
					|| z == ZoneKind.GRAND_STAIR || z == ZoneKind.PALM_COURT || z == ZoneKind.MIRROR_HALL) {
				blocked.add(c);
			}
			if (plan.variants[c] == CorridorVariant.CRAWLSPACE || plan.variants[c] == CorridorVariant.CURVED_CORNER
					|| plan.brickedDoorDir[c] >= 0) {
				blocked.add(c);
			}
		}
		return blocked;
	}

	private static int pickMegJunctionCell(Level5Plan plan, Set<Integer> blocked, SplittableRandom rng) {
		int[] preferred = rng.nextBoolean()
				? new int[] {Level5Plan.cell(13, 10), Level5Plan.cell(2, 10)}
				: new int[] {Level5Plan.cell(2, 10), Level5Plan.cell(13, 10)};
		for (int c : preferred) {
			if (!blocked.contains(c) && (plan.zones[c] == ZoneKind.MAIN_CORRIDOR || plan.zones[c] == ZoneKind.SERVICE_CORRIDOR)) return c;
		}
		for (int i = 1; i < N - 1; i++) {
			int c = Level5Plan.cell(i, BOILER_START_J - 1);
			if (!blocked.contains(c) && (plan.zones[c] == ZoneKind.MAIN_CORRIDOR || plan.zones[c] == ZoneKind.SERVICE_CORRIDOR)) return c;
		}
		return -1;
	}

	private static Map<ZoneKind, List<Integer>> collectAvailableCellsByZone(Level5Plan plan, Set<Integer> blocked) {
		Map<ZoneKind, List<Integer>> map = new EnumMap<>(ZoneKind.class);
		for (ZoneKind z : ZoneKind.values()) map.put(z, new ArrayList<>());
		for (int j = 1; j < N - 1; j++) {
			for (int i = 1; i < N - 1; i++) {
				int c = Level5Plan.cell(i, j);
				if (blocked.contains(c)) continue;
				map.get(plan.zones[c]).add(c);
			}
		}
		return map;
	}

	private boolean tryPlaceKind(PoiKind kind, Level5Plan plan, SplittableRandom rng, Map<ZoneKind, List<Integer>> byZone, Set<Integer> blocked) {
		ZoneKind[] targets = switch (kind) {
			case UNCOLLECTED_CART, VANISHING_STAIN, LUGGAGE_BARRICADE, RINGING_PHONE,
					HOTEL_HOME, STARING_GALLERY ->
				new ZoneKind[] {ZoneKind.MAIN_CORRIDOR, ZoneKind.COLUMN_LOBBY};
			case PARTY_WALL, VESTIBULE, BEAST_OFFICE ->
				new ZoneKind[] {ZoneKind.MAIN_CORRIDOR};
			case HALF_PACKED_LUGGAGE ->
				new ZoneKind[] {ZoneKind.GUEST_ROOM, ZoneKind.SUITE_ROOM, ZoneKind.MAIN_CORRIDOR};
			case LOCKED_LUXURY_SUITE ->
				new ZoneKind[] {ZoneKind.SUITE_ROOM, ZoneKind.GUEST_ROOM};
			case SPINNING_PHONOGRAPH ->
				new ZoneKind[] {ZoneKind.MAIN_CORRIDOR, ZoneKind.LOUNGE};
			case LEAKING_PIPE_SPOT, MECHANIC_CORNER, ENGINEER_LOG ->
				new ZoneKind[] {ZoneKind.BOILER_WALKWAY, ZoneKind.BOILER_MACHINERY};
			case LOST_HALLWAYS_STUDY ->
				new ZoneKind[] {ZoneKind.LIBRARY, ZoneKind.MAIN_CORRIDOR};
			case ETERNAL_BANQUET ->
				new ZoneKind[] {ZoneKind.DINING, ZoneKind.BANQUET, ZoneKind.MAIN_CORRIDOR};
			case MOTH_NEST_OUTSKIRTS, MOTH_QUEEN_BOILER ->
				new ZoneKind[] {ZoneKind.HIVE, ZoneKind.BOILER_MACHINERY, ZoneKind.BOILER_WALKWAY};
			case SAMANTHA_NOOK ->
				new ZoneKind[] {ZoneKind.COLUMN_LOBBY, ZoneKind.MAIN_CORRIDOR};
			case STUCK_ELEVATOR ->
				new ZoneKind[] {ZoneKind.LIFT_LOBBY};
			case FURNACE_WHISPERS ->
				new ZoneKind[] {ZoneKind.FURNACE_ROOM, ZoneKind.BOILER_MACHINERY};
			case LUGGAGE_ROOM ->
				new ZoneKind[] {ZoneKind.GUEST_ROOM, ZoneKind.LINEN_CLOSET, ZoneKind.COLUMN_LOBBY};
			case LOST_AND_FOUND ->
				new ZoneKind[] {ZoneKind.GUEST_ROOM, ZoneKind.LINEN_CLOSET, ZoneKind.SERVICE_CORRIDOR, ZoneKind.MAIN_CORRIDOR};
			case MEG_HOUSEKEEPING, ORIGINALS_TABLE ->
				new ZoneKind[] {};
		};
		for (ZoneKind z : targets) {
			List<Integer> list = byZone.get(z);
			if (list == null || list.isEmpty()) continue;
			int start = rng.nextInt(list.size());
			for (int k = 0; k < list.size(); k++) {
				int c = list.get((start + k) % list.size());
				boolean needsDeadEnd = kind == PoiKind.VESTIBULE
						|| kind == PoiKind.PARTY_WALL
						|| (kind == PoiKind.BEAST_OFFICE && z == ZoneKind.MAIN_CORRIDOR);
				// The gallery's portrait hangs on the west wall: without one it would float in the doorway.
				if (!blocked.contains(c)
						// Sealed POIs (vestibule, party wall, corridor beast office) may only close off a dead end.
						&& (!needsDeadEnd || isDeadEnd(plan, c))
						&& (kind != PoiKind.STARING_GALLERY || plan.edge(c, Level5Plan.WEST) == Level5Plan.Edge.WALL)) {
					place(kind, c, blocked);
					return true;
				}
			}
		}
		return false;
	}

	private static boolean isDeadEnd(Level5Plan plan, int c) {
		int open = 0, other = 0;
		for (int d = 0; d < 4; d++) {
			if (plan.edge(c, d) == Level5Plan.Edge.OPEN) open++;
			else if (plan.edge(c, d) != Level5Plan.Edge.WALL) other++;
		}
		return plan.zones[c] == ZoneKind.MAIN_CORRIDOR && open == 1 && other == 0;
	}

	private void place(PoiKind kind, int cell, Set<Integer> blocked) {
		blocked.add(cell);
		PlacedPoi p = new PlacedPoi(kind, cell % N, cell / N);
		pois.add(p);
		byCell.put(cell, p);
	}

	private static void shuffleKinds(SplittableRandom rng, PoiKind[] arr) {
		for (int i = arr.length - 1; i > 0; i--) {
			int j = rng.nextInt(i + 1);
			PoiKind tmp = arr[i];
			arr[i] = arr[j];
			arr[j] = tmp;
		}
	}
}
