package dev.noclip.backrooms.level10;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level10.Level10Buildings.Building;
import dev.noclip.backrooms.level10.Level10Buildings.Kind;
import dev.noclip.backrooms.level10.Level10Layout.Column;
import dev.noclip.backrooms.level10.Level10Layout.Cover;
import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Level 10's anti-bareness rules (docs/5-樓層/017-Level10-豐裕麥田.md 三), checked on every {@code gradlew build}: no plot
 * is a flat bare sheet, no track a ruler line, no building a box. The guard's own self-tests show bare things are caught.
 */
class Level10RichnessGuardTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	// --- rule 2: plots ---------------------------------------------------------------------------------------------

	enum PlotFeature { UNDULATING, HEDGED, RUTS, PUDDLE, LODGED, POST, STONES }

	/** A plot passes with ground that rolls, a hedge along it, and one field detail at least. */
	static boolean dressedPlot(Set<PlotFeature> seen) {
		Set<PlotFeature> details = EnumSet.copyOf(seen.isEmpty() ? EnumSet.noneOf(PlotFeature.class) : seen);
		details.removeAll(EnumSet.of(PlotFeature.UNDULATING, PlotFeature.HEDGED));
		return seen.contains(PlotFeature.UNDULATING) && seen.contains(PlotFeature.HEDGED) && !details.isEmpty();
	}

	static Set<PlotFeature> plot(long seed, int pi, int pj) {
		Set<PlotFeature> seen = EnumSet.noneOf(PlotFeature.class);
		int x0 = Level10Layout.baseX(seed, pi) - 3, x1 = Level10Layout.baseX(seed, pi + 1) + 3;
		int z0 = Level10Layout.baseZ(seed, pj) - 3, z1 = Level10Layout.baseZ(seed, pj + 1) + 3;
		int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				Column c = Level10Layout.column(seed, x, z);
				if (c.pi() != pi || c.pj() != pj) {
					if (c.cover() == Cover.HEDGE) seen.add(PlotFeature.HEDGED);
					continue;
				}
				switch (c.cover()) {
					case HEDGE -> seen.add(PlotFeature.HEDGED);
					case RUT, MEDIAN -> seen.add(PlotFeature.RUTS);
					case PUDDLE -> seen.add(PlotFeature.PUDDLE);
					case LODGED -> seen.add(PlotFeature.LODGED);
					case WHEAT, STUBBLE, CANOLA -> {
						low = Math.min(low, c.ground());
						high = Math.max(high, c.ground());
					}
					default -> {
					}
				}
			}
		}
		if (high - low >= 1) seen.add(PlotFeature.UNDULATING);
		if (Level10Layout.fieldPost(seed, pi, pj) != null) seen.add(PlotFeature.POST);
		if (Level10Layout.stones(seed, pi, pj) != null) seen.add(PlotFeature.STONES);
		return seen;
	}

	@Test
	void guardCatchesABarePlot() {
		assertFalse(dressedPlot(Set.of()), "a flat bare plot must fail");
		assertFalse(dressedPlot(EnumSet.of(PlotFeature.UNDULATING, PlotFeature.HEDGED)), "a plot needs a field detail");
		assertFalse(dressedPlot(EnumSet.of(PlotFeature.HEDGED, PlotFeature.RUTS)), "a flat plot must fail");
		assertTrue(dressedPlot(EnumSet.of(PlotFeature.UNDULATING, PlotFeature.HEDGED, PlotFeature.LODGED)));
	}

	@Test
	void plotsAreNeverFlatBareSheets() {
		for (long seed : Level10LayoutTest.SEEDS) {
			for (int k = 0; k < 24; k++) {
				int pi = (k * 7919) % 400 - 200, pj = (k * 104_729) % 400 - 200;
				// a plot that is mostly lake is a lake, not a field
				Column mid = Level10Layout.column(seed, (Level10Layout.baseX(seed, pi) + Level10Layout.baseX(seed, pi + 1)) / 2,
						(Level10Layout.baseZ(seed, pj) + Level10Layout.baseZ(seed, pj + 1)) / 2);
				if (mid.water() != Level10Layout.NO_LAKE) continue;
				Set<PlotFeature> seen = plot(seed, pi, pj);
				assertTrue(dressedPlot(seen), "bare plot " + pi + "/" + pj + " (seed " + seed + "): " + seen);
			}
		}
	}

	// --- rule 4: tracks --------------------------------------------------------------------------------------------

	/** One stretch of track passes if it bends, has both ruts and the grass between, and a puddle or a junction. */
	static boolean dressedTrack(boolean bends, boolean ruts, boolean median, boolean puddleOrJunction) {
		return bends && ruts && median && puddleOrJunction;
	}

	@Test
	void guardCatchesARulerTrack() {
		assertFalse(dressedTrack(false, true, true, true), "a straight track must fail");
		assertFalse(dressedTrack(true, true, false, true), "a track needs its grass strip");
		assertFalse(dressedTrack(true, true, true, false), "a track needs a puddle or a junction");
		assertTrue(dressedTrack(true, true, true, true));
	}

	@Test
	void longRoadsAreNeverRulerLines() {
		for (long seed : Level10LayoutTest.SEEDS) {
			for (int k = 0; k < 6; k++) {
				Level10Layout.Road road = Level10Layout.nearestRoad(seed, (k * 7919) % 20_000 - 10_000, (k * 104_729) % 20_000 - 10_000);
				// stretches of 300 blocks along the road
				for (int from = 0; from + 300 <= road.length(); from += 600) {
					Set<Integer> centres = new HashSet<>();
					boolean ruts = false, median = false, puddle = false, junction = false;
					for (int p = from; p < from + 300; p++) {
						int z = road.start() + p, tx = Level10Layout.trackXAt(seed, road.line(), z);
						centres.add(tx);
						for (int x = tx - 4; x <= tx + 4; x++) {
							Cover cover = Level10Layout.column(seed, x, z).cover();
							ruts |= cover == Cover.RUT;
							median |= cover == Cover.MEDIAN;
							puddle |= cover == Cover.PUDDLE;
						}
						// a z-line's track crossing this one
						int pj = Level10Layout.plotZ(seed, tx, z);
						junction |= Level10Layout.trackZ(seed, pj, Level10Layout.plotX(seed, tx, z))
								&& Math.abs(z - Level10Layout.trackZAt(seed, pj, tx)) <= 1;
					}
					assertTrue(dressedTrack(centres.size() > 1, ruts, median, puddle || junction),
							"bare road stretch at " + road.line() + "/" + (road.start() + from) + ": bends " + centres.size() + ", ruts " + ruts
									+ ", median " + median + ", puddle " + puddle + ", junction " + junction);
				}
			}
		}
	}

	// --- rule 3: buildings -----------------------------------------------------------------------------------------

	/** What a building's inside is made of and holds: distinct blocks, groups of two or more props, kinds of clutter. */
	record Inside(int kinds, int groups, int clutter) {
	}

	/** Props that make up a multi-block object when two or more stand together (a stack, a pile, a table with its chairs). */
	/** Built after bootstrap (the block fields are not there before it). */
	static final class Props {
	static final Map<Block, Integer> FAMILY = Map.ofEntries(
			Map.entry(Blocks.HAY_BLOCK, 0), Map.entry(Blocks.BAMBOO_BLOCK, 1), Map.entry(Blocks.TARGET, 2), Map.entry(Blocks.BEE_NEST, 3),
			Map.entry(Blocks.BARREL, 4), Map.entry(Blocks.STONECUTTER, 5), Map.entry(Blocks.BEEHIVE, 5), Map.entry(Level10Buildings.BEDROLL.getBlock(), 6),
			Map.entry(Blocks.LECTERN, 7), Map.entry(Blocks.CHISELED_BOOKSHELF, 8), Map.entry(Level10Buildings.LOOSE_HAY.getBlock(), 9),
			Map.entry(Blocks.BIRCH_FENCE, 10), Map.entry(Blocks.BIRCH_FENCE_GATE, 10), Map.entry(Blocks.BREWING_STAND, 4), Map.entry(Blocks.SMITHING_TABLE, 8), Map.entry(Blocks.CRAFTING_TABLE, 8));
	/** What an "empty" building still has lying about (三.3: hay, dust, scattered wood, and the like). */
	static final Set<Block> CLUTTER = Set.of(Blocks.HAY_BLOCK, Level10Buildings.LOOSE_HAY.getBlock(), Blocks.BAMBOO_BLOCK, Blocks.TARGET, Blocks.BARREL,
			Blocks.BREWING_STAND, Blocks.DRIED_KELP_BLOCK, Blocks.SMITHING_TABLE, Blocks.CHISELED_BOOKSHELF, Blocks.CANDLE, Blocks.SOUL_LANTERN);
	}

	static Inside inside(Building b) {
		Kind k = b.kind();
		Set<Block> kinds = new HashSet<>(), clutter = new HashSet<>();
		boolean[][][] seen = new boolean[k.w][k.h][k.d];
		int groups = 0;
		for (int u = 1; u < k.w - 1; u++) {
			for (int v = 1; v < k.d - 1; v++) {
				for (int dy = 1; dy < k.h; dy++) {
					BlockState s = Level10Buildings.at(b, u, v, dy);
					if (s == null || s.isAir()) continue;
					kinds.add(s.getBlock());
					if (Props.CLUTTER.contains(s.getBlock())) clutter.add(s.getBlock());
					Integer family = Props.FAMILY.get(s.getBlock());
					if (family == null || seen[u][dy][v]) continue;
					if (flood(b, u, v, dy, family, seen) >= 2) groups++;
				}
			}
		}
		return new Inside(kinds.size(), groups, clutter.size());
	}

	private static int flood(Building b, int u0, int v0, int dy0, int family, boolean[][][] seen) {
		Kind k = b.kind();
		ArrayDeque<int[]> todo = new ArrayDeque<>();
		todo.add(new int[] {u0, v0, dy0});
		seen[u0][dy0][v0] = true;
		int n = 0;
		while (!todo.isEmpty()) {
			int[] p = todo.poll();
			n++;
			for (int[] d : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
				int u = p[0] + d[0], v = p[1] + d[1], dy = p[2] + d[2];
				if (u < 1 || v < 1 || dy < 1 || u >= k.w - 1 || v >= k.d - 1 || dy >= k.h || seen[u][dy][v]) continue;
				BlockState s = Level10Buildings.at(b, u, v, dy);
				if (s == null || !Integer.valueOf(family).equals(Props.FAMILY.get(s.getBlock()))) continue;
				seen[u][dy][v] = true;
				todo.add(new int[] {u, v, dy});
			}
		}
		return n;
	}

	/** Rule 3: varied inside, things grouped, and clutter even where nothing else is. The outhouse is one seat in a box (四.2). */
	static boolean dressedInside(Kind kind, Inside in) {
		if (kind == Kind.OUTHOUSE) return in.kinds() >= 3;
		return in.kinds() >= 6 && in.groups() >= 2 && in.clutter() >= 3;
	}

	enum BarnFeature { ROOF, DOOR, LOFT }

	static Set<BarnFeature> barn(Building b) {
		Kind k = b.kind();
		Set<BarnFeature> seen = EnumSet.noneOf(BarnFeature.class);
		int open = 0;
		for (int u = 0; u < k.w; u++) {
			BlockState s = Level10Buildings.at(b, u, 0, 2);
			if (s == null || s.isAir()) open++;
			for (int v = 0; v < k.d; v++) {
				for (int dy = 4; dy < k.h; dy++) {
					BlockState r = Level10Buildings.at(b, u, v, dy);
					if (r != null && r.getBlock() instanceof StairBlock) seen.add(BarnFeature.ROOF);
					if (r != null && dy == 6 && u > 0 && u < k.w - 1 && v > 0 && v < k.d - 1 && !r.isAir()) seen.add(BarnFeature.LOFT);
				}
			}
		}
		if (open >= 3) seen.add(BarnFeature.DOOR);
		return seen;
	}

	@Test
	void guardCatchesABox() {
		assertFalse(dressedInside(Kind.BARN, new Inside(2, 0, 0)), "an empty box must fail");
		assertFalse(dressedInside(Kind.SHED, new Inside(7, 1, 3)), "one group is not enough");
		assertFalse(dressedInside(Kind.STABLE, new Inside(7, 2, 2)), "two kinds of clutter are not enough");
		assertTrue(dressedInside(Kind.BARN, new Inside(8, 3, 4)));
	}

	@Test
	void buildingsAreNeverBoxes() {
		for (long seed : Level10LayoutTest.SEEDS) {
			int checked = 0;
			for (int pi = -40; pi <= 40 && checked < 160; pi++) {
				for (int pj = -40; pj <= 40 && checked < 160; pj += 3) {
					Building b = Level10Buildings.of(seed, pi, pj);
					if (b == null) continue;
					checked++;
					Inside in = inside(b);
					assertTrue(dressedInside(b.kind(), in), b.variant() + " " + b.kind() + " roll " + b.roll() + " facing " + b.facing() + ": " + in);
					if (b.kind() == Kind.BARN) {
						Set<BarnFeature> f = barn(b);
						assertTrue(f.size() >= 2, "barn " + b.variant() + " roll " + b.roll() + ": " + f);
					}
				}
			}
			assertTrue(checked >= 60, "only " + checked + " buildings looked at");
		}
	}
}
