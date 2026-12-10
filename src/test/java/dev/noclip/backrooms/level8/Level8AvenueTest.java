package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.core.gravity.Gravity;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class Level8AvenueTest {
	// Level8Caves.open loads the outpost's plan blocks: alone (not after another bootstrapping test) it needs this.
	@BeforeAll
	static void bootstrap() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	@Test
	void spiralsDownToTheBottomWithTheOutpostOnTheSettlementBand() {
		List<int[]> stops = Level8Avenue.stops();
		int[] first = stops.getFirst(), last = stops.getLast();
		assertEquals(Level8Caves.FIRST_X, first[0]);
		assertEquals(Level8Caves.FIRST_Y, first[1]);
		assertEquals(0, last[1], "ends on the bottom layer");
		double length = Level8Avenue.length();
		assertTrue(length > 3200 && length < 3700, "about 3,500 blocks: " + length);
		int[] outpost = Level8Avenue.outpost();
		double floor = outpost[1] * Level8Caves.CELL + Level8Caves.HALF + Level8Caves.FLOOR;
		assertTrue(floor >= Level8Layout.SETTLEMENT_MIN_Y && floor < Level8Layout.UPPER_MIN_Y, "the outpost's floor is on the settlement band: " + floor);
		for (int[] s : stops) {
			double r = Math.max(Math.abs(s[0] * Level8Caves.CELL + Level8Caves.HALF), Math.abs(s[2] * Level8Caves.CELL + Level8Caves.HALF));
			assertTrue(r < 400, "inside the cylinder");
			assertFalse(Level8Caves.entranceCell(s[0], s[1], s[2]));
		}
		long marks = Level8Avenue.marks().stream().filter(m -> m.number() <= OUTPOST_MARK).count();
		assertTrue(marks > 45, "about 56 markers to the outpost: " + marks);
		assertTrue(Level8Avenue.marks().stream().anyMatch(Level8Avenue.Mark::beforeTurn), "turns are announced");
		long turns = stops.stream().filter(s -> Level8Avenue.kind(s[0], s[1], s[2]) == Level8Avenue.Kind.TURN).count();
		System.out.printf("L8 ROUTE: %d stops, %.0f blocks, %d markers, %d turning caves, outpost cave %d,%d,%d at %.0f blocks, floor y %.0f%n",
				stops.size(), length, Level8Avenue.marks().size(), turns, outpost[0], outpost[1], outpost[2],
				Level8Avenue.along(stops.indexOf(outpost)), floor);
	}

	private static final int OUTPOST_MARK = Level8Avenue.OUTPOST_AT / Level8Avenue.MARK_EVERY;

	@Test
	void avenueCavesAreFixedAndRampsHoldNothingElse() {
		long seed = 7L;
		int turns = 0;
		for (int[] s : Level8Avenue.stops()) {
			Level8Avenue.Kind k = Level8Avenue.kind(s[0], s[1], s[2]);
			assertTrue(Level8Caves.exists(seed, s[0], s[1], s[2]));
			assertFalse(Level8Caves.flippable(seed, s[0], s[1], s[2]));
			assertFalse(Level8Caves.shuffles(seed, s[0], s[1], s[2]));
			if (k == Level8Avenue.Kind.TURN) {
				turns++;
				assertTrue(Level8Caves.gravity(seed, s[0], s[1], s[2]).getAxis().isHorizontal());
			} else {
				assertEquals(Direction.DOWN, Level8Caves.gravity(seed, s[0], s[1], s[2]));
			}
		}
		assertTrue(turns >= 3, "a few announced turning caves: " + turns);
		List<int[]> stops = Level8Avenue.stops();
		for (int i = 0; i + 1 < stops.size(); i++) {
			int[] a = stops.get(i), b = stops.get(i + 1);
			int dx = b[0] - a[0], dz = b[2] - a[2];
			if (Math.abs(dx) + Math.abs(dz) == 1 && a[1] == b[1]) {
				Direction d = Direction.getApproximateNearest(dx, 0, dz);
				assertTrue(Level8Caves.open(seed, a[0], a[1], a[2], d), "flat step " + i + " is open");
			} else {
				assertEquals(a[1] - 1, b[1], "a ramp goes down one layer");
				assertEquals(Level8Avenue.RAMP_CELLS, Math.abs(dx) + Math.abs(dz), "over four cells");
			}
		}
	}

	/** Walks the centre line in each cave's own frame: always ground under you, room to stand, small steps. */
	@Test
	void walkableFromEndToEnd() {
		java.util.List<String> bad = new java.util.ArrayList<>();
		for (long seed : new long[] {1L, 42L, -9001L}) {
			List<Vec3> line = Level8Avenue.line();
			double lastHeight = Double.NaN;
			Direction lastGravity = null;
			for (int i = 0; i + 1 < line.size(); i++) {
				Vec3 a = line.get(i), b = line.get(i + 1);
				int[] sa = Level8Avenue.stops().get(i), sb = Level8Avenue.stops().get(i + 1);
				if (Level8Avenue.kind(sa[0], sa[1], sa[2]) == Level8Avenue.Kind.TURN || Level8Avenue.kind(sb[0], sb[1], sb[2]) == Level8Avenue.Kind.TURN) {
					lastGravity = null;
					continue;
				}
				for (double t = 0; t < 1.0; t += 0.5 / a.distanceTo(b)) {
					Vec3 p = a.add(b.subtract(a).scale(t));
					Direction g = Level8Caves.gravity(seed, Math.floorDiv((int) Math.floor(p.x), Level8Caves.CELL),
							Math.floorDiv((int) Math.floor(p.y), Level8Caves.CELL), Math.floorDiv((int) Math.floor(p.z), Level8Caves.CELL));
					Vec3 down = new Vec3(g.getStepX(), g.getStepY(), g.getStepZ());
					// From the line, go toward the floor until something solid.
					int k = 0;
					while (k < 8 && open(seed, p.add(down.scale(k + 1)))) k++;
					assertTrue(k < 8, "no ground under the avenue near " + p + " (seed " + seed + ")");
					Vec3 feet = p.add(down.scale(k));
					assertTrue(passable(seed, feet.subtract(down)) && passable(seed, feet.subtract(down.scale(2))), "no headroom at " + feet + " (seed " + seed + ")");
					double height = -feet.dot(down);
					if (g == lastGravity) {
						double step = height - lastHeight;
						if (step > 1.01 || step < -3.01) bad.add(String.format("%.0f@(%.0f,%.0f,%.0f)%s", step, feet.x, feet.y, feet.z,
								Level8Avenue.kind(Math.floorDiv((int) feet.x, 32), Math.floorDiv((int) feet.y, 32), Math.floorDiv((int) feet.z, 32))));
					}
					lastHeight = height;
					lastGravity = g;
				}
			}
		}
		assertTrue(bad.isEmpty(), bad.size() + " steps you cannot climb: " + bad);
	}

	/** Air only: a puddle's water you swim on top of, level with the floor around it. */
	private static boolean open(long seed, Vec3 p) {
		return Level8Caves.fill(seed, Level8Caves.Versions.NONE, (int) Math.floor(p.x), (int) Math.floor(p.y), (int) Math.floor(p.z)) == Level8Caves.Fill.AIR;
	}

	private static boolean passable(long seed, Vec3 p) {
		int x = (int) Math.floor(p.x), y = (int) Math.floor(p.y), z = (int) Math.floor(p.z);
		Level8Caves.Fill f = Level8Caves.fill(seed, Level8Caves.Versions.NONE, x, y, z);
		return f == Level8Caves.Fill.AIR || f == Level8Caves.Fill.PUDDLE;
	}

	@Test
	void outpostCaveIsDown() {
		int[] o = Level8Avenue.outpost();
		assertNotNull(Level8Avenue.kind(o[0], o[1], o[2]));
		assertEquals(Direction.DOWN, Level8Caves.gravity(0L, o[0], o[1], o[2]));
	}
}
