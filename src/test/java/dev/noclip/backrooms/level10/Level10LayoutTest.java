package dev.noclip.backrooms.level10;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level10.Level10Layout.Column;
import dev.noclip.backrooms.level10.Level10Layout.Cover;
import dev.noclip.backrooms.level10.Level10Layout.Road;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Level 10's field plan (docs/5-樓層/017-Level10-豐裕麥田.md 二, 三, 七.1). */
class Level10LayoutTest {
	static final long[] SEEDS = {1L, -7_301_993_422L, 42_424_242L};

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	/** Everything a 1,200-block square shows. */
	static Map<Cover, Integer> census(long seed, int cx, int cz, int half, int step) {
		Map<Cover, Integer> n = new EnumMap<>(Cover.class);
		for (int x = cx - half; x < cx + half; x += step) {
			for (int z = cz - half; z < cz + half; z += step) n.merge(Level10Layout.column(seed, x, z).cover(), 1, Integer::sum);
		}
		return n;
	}

	@Test
	void theFieldIsMostlyWheatWithLakesHedgesAndTracks() {
		for (long seed : SEEDS) {
			Map<Cover, Integer> n = census(seed, 0, 0, 600, 3);
			int total = n.values().stream().mapToInt(Integer::intValue).sum();
			double wheat = (n.getOrDefault(Cover.WHEAT, 0) + n.getOrDefault(Cover.LODGED, 0)) / (double) total;
			double water = n.getOrDefault(Cover.WATER, 0) / (double) total;
			assertTrue(wheat > 0.45, "seed " + seed + ": wheat only " + wheat + " " + n);
			assertTrue(water > 0.02 && water < 0.12, "seed " + seed + ": water " + water + " " + n);
			for (Cover c : new Cover[] {Cover.HEDGE, Cover.GAP, Cover.RUT, Cover.MEDIAN, Cover.STUBBLE, Cover.MEADOW, Cover.BUILDING, Cover.LODGED}) {
				assertTrue(n.getOrDefault(c, 0) > 0, "seed " + seed + ": no " + c + " " + n);
			}
		}
	}

	@Test
	void everyBuildingKindAndAStoryBarnStandNearby() {
		for (long seed : SEEDS) {
			Set<Level10Buildings.Kind> kinds = new HashSet<>();
			int meg = 0, story = 0;
			for (int pi = -25; pi <= 25; pi++) {
				for (int pj = -25; pj <= 25; pj++) {
					Level10Buildings.Building b = Level10Buildings.of(seed, pi, pj);
					if (b == null) continue;
					kinds.add(b.kind());
					if (b.variant() == Level10Buildings.Variant.MEG) meg++;
					if (b.variant() == Level10Buildings.Variant.STORY) story++;
				}
			}
			assertEquals(Set.of(Level10Buildings.Kind.values()), kinds, "seed " + seed);
			assertTrue(meg >= 3, "seed " + seed + ": M.E.G. barns " + meg);
			assertTrue(story >= 1, "seed " + seed + ": no story barn within 2,000 blocks");
		}
	}

	@Test
	void longRoadsRun3000To5000AndArrivalsStandOnTheirStrip() {
		for (long seed : SEEDS) {
			for (int k = 0; k < 20; k++) {
				int ax = (k * 7919) % 40_000 - 20_000, az = (k * 104_729) % 40_000 - 20_000;
				Road r = Level10Layout.nearestRoad(seed, ax, az);
				assertTrue(r.length() >= Level10Layout.ROAD_MIN && r.length() <= Level10Layout.ROAD_MAX, "length " + r.length());
				int[] at = Level10Travel.spot(seed, ax, az);
				Column c = Level10Layout.column(seed, at[0], at[1]);
				assertEquals(Cover.MEDIAN, c.cover(), "seed " + seed + " arrival " + at[0] + "," + at[1]);
				assertEquals(Level10Layout.NO_LAKE, c.water());
				assertTrue(Math.abs(at[1] - r.start()) < 200, "arrival far from the road's start");
				// the strip runs on along the road: most of it is walkable track
				int track = 0;
				for (int p = 0; p < r.length(); p += 25) {
					int z = r.start() + p, x = Level10Layout.trackXAt(seed, r.line(), z);
					Cover cv = Level10Layout.column(seed, x, z).cover();
					if (cv == Cover.MEDIAN || cv == Cover.GAP || cv == Cover.PUDDLE || cv == Cover.RUT || cv == Cover.PATCH) track++;
				}
				assertTrue(track * 25 > r.length() * 0.85, "seed " + seed + ": road " + r + " is off its track (" + track + ")");
			}
		}
	}

	@Test
	void buildingsStandOnDryGroundAndKeepTheirDoorsClear() {
		for (long seed : SEEDS) {
			for (int pi = -10; pi <= 10; pi++) {
				for (int pj = -10; pj <= 10; pj++) {
					Level10Buildings.Building b = Level10Buildings.of(seed, pi, pj);
					if (b == null) continue;
					for (int x = b.minX(); x <= b.maxX(); x++) {
						for (int z = b.minZ(); z <= b.maxZ(); z++) {
							Column c = Level10Layout.column(seed, x, z);
							assertEquals(Cover.BUILDING, c.cover(), "seed " + seed + " " + b + " at " + x + "," + z);
						}
					}
					// in front of the door: not hedge, not water
					int[] out = b.world(b.kind().w / 2, -2);
					Column c = Level10Layout.column(seed, out[0], out[1]);
					assertNotEquals(Cover.HEDGE, c.cover(), "seed " + seed + " door blocked " + b);
					assertNotEquals(Cover.WATER, c.cover(), "seed " + seed + " door in water " + b);
				}
			}
		}
	}

	@Test
	void lakesNeverSpillOverTheirBanks() {
		for (long seed : SEEDS) {
			for (int x = -400; x < 400; x++) {
				for (int z = -400; z < 400; z++) {
					Column c = Level10Layout.column(seed, x, z);
					if (c.water() == Level10Layout.NO_LAKE) continue;
					for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
						Column n = Level10Layout.column(seed, x + d[0], z + d[1]);
						if (n.water() != Level10Layout.NO_LAKE) continue;
						assertTrue(n.ground() >= c.water(), "seed " + seed + ": water at " + x + "," + z + " spills to " + n);
					}
				}
			}
		}
	}

	/** Not a check: writes build/level10-map.png, a top-down look at the plan, for eyeballing. */
	@Test
	void writeMap() throws Exception {
		long seed = SEEDS[0];
		int half = 640;
		BufferedImage img = new BufferedImage(half * 2, half * 2, BufferedImage.TYPE_INT_RGB);
		for (int x = -half; x < half; x++) {
			for (int z = -half; z < half; z++) {
				Column c = Level10Layout.column(seed, x, z);
				int rgb = switch (c.cover()) {
					case WHEAT -> 0xd8b84a;
					case LODGED -> 0xb89838;
					case STUBBLE -> 0xc8b890;
					case CANOLA -> 0xf0e020;
					case MEADOW -> 0x7a9a4a;
					case MUD -> 0x6a5a40;
					case WATER -> 0x3a5a70 - Math.max(0, c.ground() - Level10Layout.GROUND) * 0x000000;
					case HEDGE -> 0x2a4a22;
					case GAP -> 0x8a7a50;
					case RUT -> 0x6a5030;
					case MEDIAN -> 0x6a8a3a;
					case VERGE -> 0x7a9040;
					case PUDDLE -> 0x5a7a90;
					case YARD -> 0x9a9a70;
					case BUILDING -> c.building().variant() == Level10Buildings.Variant.STORY ? 0xff2020
							: c.building().variant() == Level10Buildings.Variant.MEG ? 0x20a040 : 0x8a2a20;
					case PATCH -> 0x404040;
				};
				img.setRGB(x + half, z + half, rgb);
			}
		}
		new File("build").mkdirs();
		ImageIO.write(img, "png", new File("build/level10-map.png"));
	}

	/** 四.7: wherever you arrive, the family's barn stands within 2,000 blocks (one to every super-cell). */
	@Test
	void theStoryBarnIsNeverFar() {
		int per = Level10Layout.SUPER / Level10Layout.PLOT;
		for (long seed : SEEDS) {
			for (int k = 0; k < 20; k++) {
				int[] at = Level10Travel.spot(seed, (k * 7919) % 60_000 - 30_000, (k * 104_729) % 60_000 - 30_000);
				int si = Math.floorDiv(Level10Layout.plotX(seed, at[0], at[1]), per), sj = Math.floorDiv(Level10Layout.plotZ(seed, at[0], at[1]), per);
				double best = Double.MAX_VALUE;
				for (int di = -1; di <= 1; di++) {
					for (int dj = -1; dj <= 1; dj++) {
						int[] cell = Level10Layout.storyCell(seed, si + di, sj + dj);
						Level10Buildings.Building b = Level10Buildings.of(seed, cell[0], cell[1]);
						assertNotNull(b, "no building in the story plot " + cell[0] + "/" + cell[1]);
						assertEquals(Level10Buildings.Variant.STORY, b.variant());
						best = Math.min(best, Math.hypot(b.minX() - at[0], b.minZ() - at[1]));
					}
				}
				assertTrue(best <= 2000, "the story barn is " + best + " blocks from the arrival at " + at[0] + "," + at[1]);
			}
		}
	}

	/** Level10Exits finds a barn's papers through the plots of the chunk's columns: each paper must lie in its barn's plot. */
	@Test
	void everyPaperLiesInItsBarnsPlot() {
		int papers = 0;
		for (long seed : SEEDS) {
			for (int pi = -40; pi <= 40; pi++) {
				for (int pj = -40; pj <= 40; pj++) {
					Level10Buildings.Building b = Level10Buildings.of(seed, pi, pj);
					if (b == null || b.kind() != Level10Buildings.Kind.BARN || b.variant() == Level10Buildings.Variant.PLAIN) continue;
					for (int[] at : b.variant() == Level10Buildings.Variant.MEG ? new int[][] {Level10Buildings.NOTICE_AT, Level10Buildings.SLIP_AT}
							: new int[][] {Level10Buildings.DIARY_AT}) {
						int[] w = b.world(at[0], at[2]);
						Level10Layout.Column c = Level10ChunkGenerator.column(seed, w[0], w[1]);
						assertEquals(pi + "/" + pj, c.pi() + "/" + c.pj(), b.variant() + " paper at " + w[0] + "," + w[1] + " (seed " + seed + ")");
						papers++;
					}
				}
			}
		}
		assertTrue(papers > 20, "only " + papers + " papers looked at");
	}
}
