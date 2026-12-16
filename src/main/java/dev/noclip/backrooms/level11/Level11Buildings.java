package dev.noclip.backrooms.level11;

import static dev.noclip.backrooms.level11.L11.of;

import dev.noclip.backrooms.level11.L11.Mat;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Cell;

/** Draws Level 11's buildings into a sink, storey by storey from {@link Level11Floors}' plans, clipped to the sink. */
public final class Level11Buildings {
	private Level11Buildings() {
	}

	/** Every building of every cell the sink overlaps. */
	public static void draw(long seed, L11.Sink sink) {
		int i0 = Level11Layout.cellOf(sink.minX()), i1 = Level11Layout.cellOf(sink.maxX());
		int j0 = Level11Layout.cellOf(sink.minZ()), j1 = Level11Layout.cellOf(sink.maxZ());
		for (int i = i0; i <= i1; i++) {
			for (int j = j0; j <= j1; j++) {
				Cell cell = Level11Layout.cell(seed, i, j);
				for (Building b : cell.buildings()) {
					// one wider: what stands out from the walls (Level11Floors.outside)
					if (!sink.touches(b.x0() - 1, b.z0() - 1, b.x1() + 1, b.z1() + 1)) continue;
					// a scene building across several cells is listed in each: draw it from one
					if (i != Math.clamp(i0, Level11Layout.cellOf(b.x0()), Level11Layout.cellOf(b.x1()))
							|| j != Math.clamp(j0, Level11Layout.cellOf(b.z0()), Level11Layout.cellOf(b.z1()))) continue;
					draw(seed, b, sink);
					// scene cells draw their own tops (W16, W17)
					if (cell.site() == null || b.arch() == Level11Layout.Arch.RESI_SLIM) Level11Floors.crown(b, sink);
				}
			}
		}
	}

	public static void draw(long seed, Building b, L11.Sink sink) {
		int x0 = Math.max(b.x0(), sink.minX()), x1 = Math.min(b.x1(), sink.maxX());
		int z0 = Math.max(b.z0(), sink.minZ()), z1 = Math.min(b.z1(), sink.maxZ());
		for (int floor = 0; floor <= b.floors(); floor++) {
			Level11Floors.Plan p = Level11Floors.plan(seed, b, floor);
			int y = b.floorY(floor);
			for (int z = z0; z <= z1; z++) {
				int row = (z - b.z0()) * p.w() - b.x0();
				for (int x = x0; x <= x1; x++) {
					int i = row + x;
					sink.set(x, y, z, p.slab()[i]);
					sink.set(x, y + 1, z, p.l1()[i]);
					sink.set(x, y + 2, z, p.l2()[i]);
					sink.set(x, y + 3, z, p.l3()[i]);
				}
			}
		}
		Level11Floors.outside(seed, b, sink);
		// the stair house's and machine room's roof
		int[] core = Level11Floors.coreBox(b);
		if (core != null && !b.shell()) {
			int y = b.roofY() + 4;
			for (int z = b.z0() + core[1]; z <= b.z0() + core[3]; z++) {
				for (int x = b.x0() + core[0]; x <= b.x0() + core[2]; x++) {
					if (x < x0 || x > x1 || z < z0 || z > z1) continue;
					if (!b.arch().tower && x > b.x0() + core[0] + Level11Floors.STAIR_CORE_W - 1) continue;
					sink.set(x, y, z, of(Mat.ROOF_TAR));
				}
			}
		}
	}
}
