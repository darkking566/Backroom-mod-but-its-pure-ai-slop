package dev.noclip.backrooms.level4;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level4.Level4Layout.Kind;
import dev.noclip.backrooms.level4.Level4Plan.ZoneKind;
import org.junit.jupiter.api.Test;

/** The door to M.E.G.'s headquarters in Base Omega (headquarters.OutpostDoorBlock): exactly one in every Omega, in the command hub. */
class OutpostDoorOmegaTest {
	@Test
	void everyOmegaHasOneDoor() {
		int bases = 0;
		for (long seed = 10; seed <= 16; seed++) {
			for (int rx = -4; rx <= 4; rx++) {
				for (int rz = -4; rz <= 4; rz++) {
					Level4Plan plan = Level4Plan.of(seed, rx, rz);
					for (Level4Plan.RoomBox room : plan.rooms) {
						if (room.kind() != ZoneKind.OMEGA_BASE) continue;
						bases++;
						int x0 = rx * Level4Plan.SIZE + room.i() * Level4Plan.CELL, z0 = rz * Level4Plan.SIZE + room.j() * Level4Plan.CELL;
						int doors = 0;
						for (int x = x0; x < x0 + room.w() * Level4Plan.CELL; x++) {
							for (int z = z0; z < z0 + room.h() * Level4Plan.CELL; z++) {
								if (Level4Layout.tile(seed, x, z).kind() == Kind.HQ_DOOR) doors++;
							}
						}
						assertEquals(1, doors, "Omega at region " + rx + ", " + rz + " of seed " + seed);
					}
				}
			}
		}
		assertTrue(bases > 0, "no Omega found to check");
	}
}
