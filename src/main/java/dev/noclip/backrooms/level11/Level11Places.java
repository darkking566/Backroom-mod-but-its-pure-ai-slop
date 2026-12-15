package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.level11.Level11Layout.Arch;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Cell;
import dev.noclip.backrooms.level11.Level11Layout.Ring;
import dev.noclip.backrooms.level11.Level11Layout.Use;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * Where each site sits, and where each way in arrives (主檔第五節 1). The bases, the exit street and the scenes add
 * their sites here in their batches.
 */
final class Level11Places {
	private Level11Places() {
	}

	/** The cell of M.E.G. Beta base (B15), west of the capital. */
	static final int BETA_I = -9, BETA_J = 3;

	private static final Level11Sites.Site[] BASES = java.util.Arrays.stream(Level11Bases.Base.values()).map(Level11Bases::site)
			.toArray(Level11Sites.Site[]::new);

	static Level11Sites.@Nullable Site at(long seed, int i, int j) {
		Level11Bases.Base base = Level11Bases.at(i, j);
		if (base != null) return BASES[base.ordinal()];
		return Level11Scenes.siteAt(i, j);
	}

	/** {x, z, yaw} for a player arriving from this level, or null for the default (the capital's boulevard). */
	static int @Nullable [] landing(long seed, @Nullable String from) {
		if (from == null) return null;
		return switch (from) {
			// Level 3 Base Gamma's M.E.G. door: out of the same door in Beta base (M.E.G.'s own passage), into the yard
			case "3" -> {
				int[] d = Level11Bases.doorstep(seed, Level11Bases.Base.BETA);
				yield new int[] {d[0], d[1], yaw(d[2])};
			}
			// Level 4's city door: the front door of an office tower, from the outside
			case "4" -> {
				Building b = find(seed, 4, -4, x -> (x.arch() == Arch.OFFICE || x.arch() == Arch.OFFICE_LOW) && !x.shell() && x.ring() == Ring.HUB);
				yield b == null ? null : door(b);
			}
			// Level 9's road: a road through the low suburbs, still walking the way you came
			case "9" -> {
				Cell c = findCell(seed, 30, 8, x -> x.use() == Use.LOWRISE && x.ring() == Ring.EDGE);
				yield c == null ? null : street(c.i(), c.j(), L11.SOUTH);
			}
			// Level 10's long road: the city's outer edge, where the road turns to asphalt, facing in
			case "10" -> {
				Cell c = findCell(seed, 0, 44, x -> x.ring() == Ring.EDGE && x.use() != Use.TOWERS);
				yield c == null ? null : street(c.i(), c.j(), L11.NORTH);
			}
			default -> null;
		};
	}

	/** On the street along a cell's west side, in its middle, looking along it ({@code facing}). */
	static int[] street(int i, int j, int facing) {
		// a canal runs down some x lines: then the street on the cell's east side
		int x = Level11Layout.canalLine(i) ? (i + 1) * Level11Layout.P - 2 : i * Level11Layout.P + 2;
		return new int[] {x, j * Level11Layout.P + Level11Layout.P / 2, yaw(facing)};
	}

	/** Two steps outside a building's front door (the middle of its front face), facing it. */
	static int[] door(Building b) {
		int f = b.front(), mx = b.x0() + b.w() / 2, mz = b.z0() + b.d() / 2;
		return switch (f) {
			case L11.NORTH -> new int[] {mx, b.z0() - 3, yaw(L11.SOUTH)};
			case L11.SOUTH -> new int[] {mx, b.z1() + 3, yaw(L11.NORTH)};
			case L11.WEST -> new int[] {b.x0() - 3, mz, yaw(L11.EAST)};
			default -> new int[] {b.x1() + 3, mz, yaw(L11.WEST)};
		};
	}

	static int yaw(int facing) {
		return switch (facing) {
			case L11.SOUTH -> 0;
			case L11.WEST -> 90;
			case L11.NORTH -> 180;
			default -> -90;
		};
	}

	static @Nullable Building find(long seed, int ci, int cj, Predicate<Building> want) {
		for (int r = 0; r < 16; r++) {
			for (int i = ci - r; i <= ci + r; i++) {
				for (int j = cj - r; j <= cj + r; j++) {
					if (Math.max(Math.abs(i - ci), Math.abs(j - cj)) != r) continue;
					for (Building b : Level11Layout.cell(seed, i, j).buildings()) if (want.test(b)) return b;
				}
			}
		}
		return null;
	}

	static @Nullable Cell findCell(long seed, int ci, int cj, Predicate<Cell> want) {
		for (int r = 0; r < 16; r++) {
			for (int i = ci - r; i <= ci + r; i++) {
				for (int j = cj - r; j <= cj + r; j++) {
					if (Math.max(Math.abs(i - ci), Math.abs(j - cj)) != r) continue;
					Cell c = Level11Layout.cell(seed, i, j);
					if (want.test(c)) return c;
				}
			}
		}
		return null;
	}
}
