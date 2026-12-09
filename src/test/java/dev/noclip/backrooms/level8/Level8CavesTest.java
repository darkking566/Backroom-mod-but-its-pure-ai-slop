package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.core.gravity.Gravity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** B06 cave network (Level8Caves): reachable, never a deadly drop, three real profiles, honest slots, safe reshuffles. */
class Level8CavesTest {
	private static final long[] SEEDS = {0L, 1L, -7L, 0x5EEDL, 20261209L};
	private static final int VERSIONS = 4;

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	/** The caves reachable from the first one through open tunnels (breadth first, up to {@code limit}). */
	static List<int[]> reachable(long seed, int limit) {
		List<int[]> out = new ArrayList<>();
		Set<Long> seen = new HashSet<>();
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		queue.add(new int[] {Level8Caves.FIRST_X, Level8Caves.FIRST_Y, Level8Caves.FIRST_Z});
		seen.add(Level8Caves.key(Level8Caves.FIRST_X, Level8Caves.FIRST_Y, Level8Caves.FIRST_Z));
		while (!queue.isEmpty() && out.size() < limit) {
			int[] c = queue.poll();
			out.add(c);
			for (Direction d : Direction.values()) {
				if (!Level8Caves.open(seed, c[0], c[1], c[2], d)) continue;
				int[] n = {c[0] + d.getStepX(), c[1] + d.getStepY(), c[2] + d.getStepZ()};
				if (seen.add(Level8Caves.key(n[0], n[1], n[2]))) queue.add(n);
			}
		}
		return out;
	}

	@Test
	void theNetworkReachesFarAndDownFromTheFirstCave() {
		for (long seed : SEEDS) {
			List<int[]> caves = reachable(seed, 6000);
			assertEquals(6000, caves.size(), "seed " + seed + ": only " + caves.size() + " caves reachable from the first");
			int lowest = caves.stream().mapToInt(c -> c[1]).min().orElseThrow();
			assertEquals(0, lowest, "seed " + seed + ": 6000 caves from the first never reach the bottom layer");
		}
	}

	@Test
	void tunnelsNeverRunAlongACavesGravity() {
		for (long seed : SEEDS) {
			for (int[] c : reachable(seed, 300)) {
				Direction g = Level8Caves.gravity(seed, c[0], c[1], c[2]);
				for (Direction d : Direction.values()) {
					if (!Level8Caves.open(seed, c[0], c[1], c[2], d)) continue;
					assertNotEquals(g.getAxis(), d.getAxis(), "a shaft at " + c[0] + "," + c[1] + "," + c[2]);
					assertNotEquals(g.getOpposite(), Level8Caves.gravity(seed, c[0] + d.getStepX(), c[1] + d.getStepY(), c[2] + d.getStepZ()),
							"opposite gravities joined at " + c[0] + "," + c[1] + "," + c[2]);
				}
			}
		}
	}

	/** Where a tunnel comes into a cave, the floor is at most three blocks below the tunnel's floor, in every version. */
	@Test
	void walkingInFromATunnelIsNeverAFall() {
		for (long seed : SEEDS) {
			for (int[] c : reachable(seed, 150)) {
				for (int v = 0; v < VERSIONS; v++) {
					Level8Caves.Cell cell = Level8Caves.cell(seed, c[0], c[1], c[2], v);
					Vec3 end = Level8Caves.tunnelEnd(seed, c[0], c[1], c[2]);
					// Straight down (in the cave's frame) from the tunnel's floor, 2.3 below its end.
					int drop = 0;
					while (true) {
						Vec3 at = end.add(Gravity.toWorld(cell.gravity(), new Vec3(0, -Level8Caves.TUNNEL_RADIUS - 0.5 - drop, 0)));
						BlockPos p = BlockPos.containing(at);
						if (Level8Caves.fill(seed, cell, p.getX(), p.getY(), p.getZ()) != Level8Caves.Fill.AIR) break;
						drop++;
						assertTrue(drop <= 3, "seed " + seed + " cave " + c[0] + "," + c[1] + "," + c[2] + " v" + v + " " + cell.type()
								+ ": a drop of more than 3 where the tunnels come in");
					}
				}
			}
		}
	}

	/**
	 * Measures (not a rule, the plan leaves it open) how far a flip throws you: from the middle of each flippable cave's
	 * floor to its rock along each side direction. Written to build/l8_flip_falls.txt for the plan's results table.
	 */
	@Test
	void measureFlipFalls() throws java.io.IOException {
		int[] histogram = new int[40];
		int total = 0, over10 = 0, max = 0;
		for (long seed : SEEDS) {
			for (int[] c : reachable(seed, 300)) {
				for (int v = 0; v < VERSIONS; v++) {
					Level8Caves.Cell cell = Level8Caves.cell(seed, c[0], c[1], c[2], v);
					if (!cell.flippable()) continue;
					Vec3 start = cell.center().add(Gravity.toWorld(cell.gravity(), new Vec3(0.5, Level8Caves.FLOOR + 1.5, 0.5)));
					for (Direction d : Direction.values()) {
						if (d.getAxis() == cell.gravity().getAxis()) continue;
						int fall = 0;
						while (fall < 39) {
							BlockPos p = BlockPos.containing(start.add(d.getStepX() * (fall + 1.0), d.getStepY() * (fall + 1.0), d.getStepZ() * (fall + 1.0)));
							if (Level8Caves.fill(seed, cell, p.getX(), p.getY(), p.getZ()) != Level8Caves.Fill.AIR) break;
							fall++;
						}
						histogram[fall]++;
						total++;
						if (fall > 10) over10++;
						max = Math.max(max, fall);
					}
				}
			}
		}
		StringBuilder out = new StringBuilder("flip falls from the middle of the floor: " + total + " cases, over 10 blocks "
				+ over10 + " (" + Math.round(100.0 * over10 / total) + "%), max " + max + "; fall:count");
		for (int i = 0; i < histogram.length; i++) if (histogram[i] > 0) out.append(' ').append(i).append(':').append(histogram[i]);
		java.nio.file.Files.writeString(java.nio.file.Path.of("build/l8_flip_falls.txt"), out.toString());
		assertTrue(total > 100);
	}

	@Test
	void slotsPointDownTheCaveExceptTheLyingOnes() {
		int canyons = 0, lying = 0;
		for (long seed : SEEDS) {
			for (int[] c : reachable(seed, 300)) {
				for (int v = 0; v < VERSIONS; v++) {
					Level8Caves.Cell cell = Level8Caves.cell(seed, c[0], c[1], c[2], v);
					if (cell.type() != Level8Caves.Type.VADOSE) continue;
					canyons++;
					Direction slot = Level8Caves.slotDirection(seed, cell);
					if (cell.lying()) {
						lying++;
						assertNotEquals(cell.gravity(), slot, "a lying canyon's slot points down after all");
					} else {
						assertEquals(cell.gravity(), slot, "an honest canyon's slot is not on its floor");
					}
				}
			}
		}
		double share = (double) lying / canyons;
		assertTrue(share > 0.15 && share < 0.35, "lying canyons should be about a quarter, are " + share);
	}

	/** A new version changes the cave (most of them) but nothing within SEAM of its faces, nor its gravity. */
	@Test
	void reshufflingKeepsTheSeamsAndTheGravity() {
		long seed = 0x5EEDL;
		int changed = 0, caves = 0;
		for (int[] c : reachable(seed, 60)) {
			if (!Level8Caves.shuffles(seed, c[0], c[1], c[2])) continue;
			caves++;
			Level8Caves.Cell a = Level8Caves.cell(seed, c[0], c[1], c[2], 0), b = Level8Caves.cell(seed, c[0], c[1], c[2], 1);
			assertEquals(a.gravity(), b.gravity());
			assertEquals(a.strength(), b.strength());
			int differ = 0;
			for (int x = 0; x < Level8Caves.CELL; x++) {
				for (int y = 0; y < Level8Caves.CELL; y++) {
					for (int z = 0; z < Level8Caves.CELL; z++) {
						int wx = c[0] * Level8Caves.CELL + x, wy = c[1] * Level8Caves.CELL + y, wz = c[2] * Level8Caves.CELL + z;
						boolean same = Level8Caves.fill(seed, a, wx, wy, wz) == Level8Caves.fill(seed, b, wx, wy, wz);
						boolean seam = Math.min(Math.min(x, y), z) < Level8Caves.SEAM
								|| Math.max(Math.max(x, y), z) >= Level8Caves.CELL - Level8Caves.SEAM;
						if (seam) assertTrue(same, "the seam changed at " + wx + "," + wy + "," + wz);
						if (!same) differ++;
					}
				}
			}
			if (differ > 500) changed++;
		}
		assertTrue(changed >= caves * 0.8, changed + " of " + caves + " caves look different after a reshuffle");
	}

	/** Rule 三.2 in each cave's own frame: tubes and breakdown chambers are never flat and always have ground features. */
	@Test
	void openCavesPassTheBarenessRuleInTheirOwnFrame() {
		int audited = 0;
		for (long seed : SEEDS) {
			for (int[] c : reachable(seed, 60)) {
				for (int v = 0; v < VERSIONS; v++) {
					Level8Caves.Cell cell = Level8Caves.cell(seed, c[0], c[1], c[2], v);
					if (cell.type() == Level8Caves.Type.VADOSE) continue;
					Vec3 mid = cell.center();
					Level8RichnessGuardTest.Sampler local = (x, y, z) -> {
						BlockPos p = BlockPos.containing(mid.add(Gravity.toWorld(cell.gravity(), new Vec3(x + 0.5, y + 0.5, z + 0.5))));
						return block(Level8Caves.fill(seed, cell, p.getX(), p.getY(), p.getZ()));
					};
					if (Level8RichnessGuardTest.auditPatch(cell.type() + " " + c[0] + "," + c[1] + "," + c[2] + " v" + v + " seed " + seed,
							-15, 14, -8, -8, local)) {
						audited++;
					}
				}
			}
		}
		assertTrue(audited > 100, "only " + audited + " caves were open enough to audit");
	}

	private static BlockState block(Level8Caves.Fill fill) {
		return switch (fill) {
			case AIR -> Blocks.AIR.defaultBlockState();
			case ROCK -> Blocks.STONE.defaultBlockState();
			case RUBBLE -> Blocks.GRAVEL.defaultBlockState();
			case PUDDLE -> Blocks.WATER.defaultBlockState();
			case SPIKE_FLOOR, SPIKE_CEILING -> Blocks.POINTED_DRIPSTONE.defaultBlockState();
		};
	}
}
