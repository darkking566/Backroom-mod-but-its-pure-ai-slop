package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The tunnel the client test walks from a down cave into a sideways one (Level8CavesClientTest step 2), for many
 * worlds at once: along its centre line there is always ground, room to stand, and no step you cannot climb.
 */
class Level8SeamWalkTest {
	@Test
	void seamTunnelsAreWalkable() {
		List<String> bad = new ArrayList<>();
		int pairs = 0;
		for (long seed = 1; seed <= 150; seed++) {
			int[] pair = null;
			Direction way = null;
			for (int[] c : reachable(seed, 400)) {
				if (Level8Caves.gravity(seed, c[0], c[1], c[2]) != Direction.DOWN || Level8Avenue.kind(c[0], c[1], c[2]) != null
						|| Level8Caves.flippable(seed, c[0], c[1], c[2])) continue;
				for (Direction d : Direction.Plane.HORIZONTAL) {
					if (Level8Caves.open(seed, c[0], c[1], c[2], d) && !Level8Caves.flippable(seed, c[0] + d.getStepX(), c[1], c[2] + d.getStepZ())
							&& Level8Caves.gravity(seed, c[0] + d.getStepX(), c[1], c[2] + d.getStepZ()).getAxis().isHorizontal()) {
						pair = c;
						way = d;
						break;
					}
				}
				if (pair != null) break;
			}
			if (pair == null) continue;
			pairs++;
			String why = walk(seed, pair, way);
			if (why != null) bad.add("seed " + seed + " cave " + pair[0] + "," + pair[1] + "," + pair[2] + " " + way + ": " + why);
		}
		System.out.println("L8 SEAMS: " + pairs + " pairs, " + bad.size() + " bad");
		assertTrue(bad.isEmpty(), bad.size() + " of " + pairs + " seam tunnels cannot be walked: " + bad);
	}

	/** Null if walkable; otherwise where and why not. */
	static String walk(long seed, int[] from, Direction way) {
		int[] to = {from[0] + way.getStepX(), from[1], from[2] + way.getStepZ()};
		Vec3 a = Level8Caves.tunnelEnd(seed, from[0], from[1], from[2]), b = Level8Caves.tunnelEnd(seed, to[0], to[1], to[2]);
		double lastHeight = Double.NaN;
		Direction lastGravity = null;
		for (double t = 0; t <= 1.0; t += 0.5 / a.distanceTo(b)) {
			Vec3 p = a.add(b.subtract(a).scale(t));
			Direction g = Level8Caves.gravity(seed, Math.floorDiv((int) Math.floor(p.x), Level8Caves.CELL),
					Math.floorDiv((int) Math.floor(p.y), Level8Caves.CELL), Math.floorDiv((int) Math.floor(p.z), Level8Caves.CELL));
			Vec3 down = new Vec3(g.getStepX(), g.getStepY(), g.getStepZ());
			if (!open(seed, p)) return String.format("line in rock at (%.1f,%.1f,%.1f) t=%.2f", p.x, p.y, p.z, t);
			int k = 0;
			while (k < 8 && open(seed, p.add(down.scale(k + 1)))) k++;
			if (k >= 8) return String.format("no ground at (%.1f,%.1f,%.1f)", p.x, p.y, p.z);
			Vec3 feet = p.add(down.scale(k));
			if (!passable(seed, feet.subtract(down))) return String.format("no headroom at (%.1f,%.1f,%.1f) %s", feet.x, feet.y, feet.z, g);
			// whole blocks: the line slopes, and its fraction made an ordinary one-block step read as 1.08
			double height = -new Vec3(Math.floor(feet.x), Math.floor(feet.y), Math.floor(feet.z)).dot(down);
			if (g == lastGravity) {
				double step = height - lastHeight;
				if (step > 1.01 || step < -3.01) return String.format("step %.0f at (%.1f,%.1f,%.1f) %s t=%.2f", step, feet.x, feet.y, feet.z, g, t);
			}
			lastHeight = height;
			lastGravity = g;
		}
		return null;
	}

	private static boolean open(long seed, Vec3 p) {
		return Level8Caves.fill(seed, Level8Caves.Versions.NONE, (int) Math.floor(p.x), (int) Math.floor(p.y), (int) Math.floor(p.z)) == Level8Caves.Fill.AIR;
	}

	private static boolean passable(long seed, Vec3 p) {
		Level8Caves.Fill f = Level8Caves.fill(seed, Level8Caves.Versions.NONE, (int) Math.floor(p.x), (int) Math.floor(p.y), (int) Math.floor(p.z));
		return f == Level8Caves.Fill.AIR || f == Level8Caves.Fill.PUDDLE;
	}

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
}
