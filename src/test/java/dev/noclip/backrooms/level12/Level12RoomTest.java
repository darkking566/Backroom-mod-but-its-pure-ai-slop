package dev.noclip.backrooms.level12;

import static dev.noclip.backrooms.level12.Level12ChunkGenerator.*;
import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.DoorBlock;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Level 12's room and the white (docs/5-樓層/019-Level12-矩陣.md 二.1). */
final class Level12RoomTest {
	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void whiteFloorRunsOnForeverAndNothingStandsOnIt() {
		for (int[] at : new int[][] {{100, 100}, {-5000, 30}, {7, -7}, {123456, -654321}}) {
			assertEquals(WHITE, blockAt(at[0], FLOOR, at[1]));
			for (int y = FLOOR + 1; y <= CEILING + 2; y++) assertTrue(blockAt(at[0], y, at[1]).isAir(), "air above the white at " + at[0] + "," + y + "," + at[1]);
		}
	}

	@Test
	void roomIsClosedExceptTheNorthEastCorner() {
		int y = FLOOR + 1;
		// south-west, south-east and north-west corners are walled
		assertEquals(WHITE, blockAt(-WALL, y, WALL));
		assertEquals(WHITE, blockAt(WALL, y, WALL));
		assertEquals(WHITE, blockAt(-WALL, y, -WALL));
		// the north-east corner opens: both walls run out a few blocks before it
		assertTrue(blockAt(WALL, y, -WALL).isAir());
		assertTrue(blockAt(WALL, y, -2).isAir());
		assertEquals(WHITE, blockAt(WALL, y, -1));
		assertTrue(blockAt(2, y, -WALL).isAir());
		assertEquals(WHITE, blockAt(1, y, -WALL));
		// the ceiling covers the inside, not the open corner's wall line
		assertEquals(WHITE, blockAt(0, CEILING, 0));
		assertEquals(WHITE, blockAt(HALF, CEILING, -HALF));
		assertTrue(blockAt(WALL, CEILING, -WALL).isAir());
	}

	@Test
	void deskChairDoorAndTheHole() {
		assertEquals(CHAIR, blockAt(CHAIR_X, FLOOR + 1, CHAIR_Z));
		assertEquals(DESK, blockAt(-1, FLOOR + 1, DESK_Z));
		assertEquals(DESK, blockAt(0, FLOOR + 1, DESK_Z));
		assertEquals(HOLE, blockAt(-1, FLOOR, DESK_Z));
		assertTrue(blockAt(DOOR_X, FLOOR + 1, DOOR_Z).getBlock() instanceof DoorBlock);
		assertTrue(blockAt(DOOR_X, FLOOR + 2, DOOR_Z).getBlock() instanceof DoorBlock);
		assertEquals(WHITE, blockAt(DOOR_X, FLOOR + 3, DOOR_Z));
		// the arrival spot is open floor
		int ax = (int) Math.floor(Level12Travel.X), az = (int) Math.floor(Level12Travel.Z);
		assertTrue(blockAt(ax, FLOOR + 1, az).isAir() && blockAt(ax, FLOOR + 2, az).isAir());
	}
}
