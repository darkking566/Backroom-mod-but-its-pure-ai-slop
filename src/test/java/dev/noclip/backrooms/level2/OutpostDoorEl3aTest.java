package dev.noclip.backrooms.level2;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The door to B.N.T.G.'s headquarters in Office Area EL3A (Level2ChunkGenerator, headquarters.OutpostDoorBlock): two
 * blocks south of the workbench in the room's middle, always inside the room with a step of floor between it and the wall.
 */
class OutpostDoorEl3aTest {
	@Test
	void theDoorIsAlwaysInsideTheRoom() {
		int rooms = 0;
		for (long seed = 1; seed <= 20; seed++) {
			for (int rx = -3; rx <= 3; rx++) {
				for (int rz = -3; rz <= 3; rz++) {
					for (Level2Plan.Room room : Level2Plan.of(seed, rx, rz).rooms) {
						if (room.kind() != Level2Plan.RoomKind.EL3A) continue;
						rooms++;
						int cx = (room.x0() + room.x1()) / 2, cz = (room.z0() + room.z1()) / 2;
						assertTrue(cz + 2 <= room.z1() - 2, "door too near the south wall in an EL3A of seed " + seed);
						assertTrue(cx > room.x0() && cx < room.x1(), "door on a side wall in an EL3A of seed " + seed);
					}
				}
			}
		}
		assertTrue(rooms > 0, "no EL3A found to check");
	}
}
