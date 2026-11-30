package dev.noclip.backrooms.level2;

import static dev.noclip.backrooms.level2.Level2Plan.CELL;
import static dev.noclip.backrooms.level2.Level2Plan.N;
import static dev.noclip.backrooms.level2.Level2Plan.SIZE;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where the points of interest of one region stand (docs/5-樓層/007-Level2-廢棄維修通道（興趣點）.md). A pure function of
 * seed and region, laid over a finished {@link Level2Plan}: it only takes places the structure left free, and draws
 * from its own random stream so adding one never moves a tunnel.
 */
final class Level2PoiPlan {
	private static final long SALT = 0x504F49L;
	private static final Map<Level2Plan.Key, Level2PoiPlan> CACHE = new ConcurrentHashMap<>();

	/** The back row of a dead end; a stretch cut out of a pipe bank; the bare wall across from one. */
	enum Place { DEAD_END, NICHE, WALL }

	enum Thing {
		SPACE, TROLLEY, LADDER, TOOLBOX, CHAIR, PAPERS, CRATE, DRUM, WIRING;

		/** Whether it takes the column (wiring hangs on the wall above floor you can still walk on). */
		boolean solid() {
			return this != SPACE && this != WIRING;
		}
	}

	/** The three things are the three columns along the wall. */
	enum Poi {
		PARTS_TROLLEY(Place.NICHE, Thing.SPACE, Thing.TROLLEY, Thing.SPACE),
		STRIPPED_WIRING(Place.WALL, Thing.SPACE, Thing.WIRING, Thing.SPACE),
		REPAIR_LADDER(Place.NICHE, Thing.LADDER, Thing.TOOLBOX, Thing.SPACE),
		FOLDING_REST(Place.DEAD_END, Thing.CHAIR, Thing.PAPERS, Thing.CHAIR),
		FLASHLIGHT_CRATE(Place.DEAD_END, Thing.SPACE, Thing.CRATE, Thing.SPACE),
		LIQUID_DRUMS(Place.NICHE, Thing.DRUM, Thing.DRUM, Thing.DRUM);

		final Place place;
		private final Thing[] things;

		Poi(Place place, Thing... things) {
			this.place = place;
			this.things = things;
		}
	}

	/** side is the wall the things stand against. */
	record Site(Poi poi, int cell, int side) {
	}

	/** facing is away from that wall, towards where you stand. */
	record Spot(Poi poi, Thing thing, int facing) {
	}

	private final Site[] byCell = new Site[N * N];
	final List<Site> sites = new ArrayList<>();

	private Level2PoiPlan(long seed, int rx, int rz) {
		Level2Plan plan = Level2Plan.of(seed, rx, rz);
		SplittableRandom random = new SplittableRandom(seed ^ rx * 0x9E3779B97F4A7C15L ^ rz * 0xC2B2AE3D27D4EB4FL ^ SALT);
		int want = 2 + random.nextInt(2);
		List<Poi> types = new ArrayList<>(Arrays.asList(Poi.values()));
		while (!types.isEmpty() && sites.size() < want) {
			Poi poi = types.remove(random.nextInt(types.size()));
			List<Site> candidates = new ArrayList<>();
			for (int cell = 0; cell < N * N; cell++) {
				int side = byCell[cell] == null ? side(seed, plan, rx, rz, cell, poi.place) : -1;
				if (side >= 0) candidates.add(new Site(poi, cell, side));
			}
			if (candidates.isEmpty()) continue;
			Site site = candidates.get(random.nextInt(candidates.size()));
			byCell[site.cell()] = site;
			sites.add(site);
		}
	}

	/** The wall of this cell the POI would stand against, or -1 if it cannot go here. */
	private static int side(long seed, Level2Plan plan, int rx, int rz, int cell, Place place) {
		int i = cell % N, j = cell / N;
		// quiet: no door, window or exit, no red mark, rail or office; calm: no room, hot, cold or gas, not by the edge.
		if (!plan.quiet(seed, rx, rz, cell) || !plan.calm(cell) || cell == plan.shaftCell) return -1;
		for (int k = 0; k < plan.underLength && plan.underCell >= 0; k++) {
			if (cell == plan.underCell + k * (plan.underAxis == 0 ? 1 : N)) return -1;
		}
		if (Level2Layout.floodedStage(seed, rx * SIZE + i * CELL + 2, rz * SIZE + j * CELL + 2) > 0) return -1;
		if (place == Place.DEAD_END) {
			return plan.openings(cell) == 1 ? Level2Plan.opposite(Integer.numberOfTrailingZeros(plan.open[cell] & 0xF)) : -1;
		}
		if (plan.straightAxis(cell) < 0 || Level2Layout.profile(seed, plan, rx, rz, i, j) != Level2Layout.Profile.PLAIN) return -1;
		int bank = Level2Layout.bankSide(seed, plan, rx, rz, i, j);
		if (bank < 0) return -1;
		return place == Place.NICHE ? bank : Level2Plan.opposite(bank);
	}

	static Level2PoiPlan of(long seed, int rx, int rz) {
		if (CACHE.size() > 512) CACHE.clear();
		return CACHE.computeIfAbsent(new Level2Plan.Key(seed, rx, rz), key -> new Level2PoiPlan(seed, rx, rz));
	}

	/** The POI whose cell this column is in, or null. */
	static Site site(long seed, int x, int z) {
		return of(seed, Math.floorDiv(x, SIZE), Math.floorDiv(z, SIZE))
				.byCell[Level2Plan.cell(Math.floorMod(x, SIZE) / CELL, Math.floorMod(z, SIZE) / CELL)];
	}

	/** What a POI puts in this column, or null if the column is none of its three. */
	static Spot at(long seed, int x, int z) {
		Site site = site(seed, x, z);
		if (site == null) return null;
		int ox = Math.floorMod(x, CELL), oz = Math.floorMod(z, CELL);
		int along = site.side() == Level2Plan.NORTH || site.side() == Level2Plan.SOUTH ? ox : oz;
		if (along < 1 || along > 3 || !Level2Layout.bankColumn(site.side(), ox, oz)) return null;
		return new Spot(site.poi(), site.poi().things[along - 1], Level2Plan.opposite(site.side()));
	}
}
