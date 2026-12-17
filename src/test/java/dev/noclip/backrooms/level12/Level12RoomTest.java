package dev.noclip.backrooms.level12;

import static dev.noclip.backrooms.level12.Level12ChunkGenerator.*;
import static org.junit.jupiter.api.Assertions.*;


import dev.noclip.backrooms.level12.Level12FurnitureBlock.Pose;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.DoorBlock;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Level 12's room, the white and what stands in it (docs/5-樓層/019-Level12-矩陣.md 二.1). */
final class Level12RoomTest {
	static final long[] SEEDS = {1L, -7_301_993_422L, 42_424_242L, 9L};

	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void whiteFloorRunsOnForever() {
		for (int[] at : new int[][] {{100, 100}, {-5000, 30}, {7, -7}, {123456, -654321}}) {
			assertEquals(GROUND, blockAt(1L, at[0], FLOOR, at[1]));
			assertTrue(blockAt(1L, at[0], CEILING + 2, at[1]).isAir());
		}
	}

	@Test
	void roomIsClosedExceptTheNorthEastCorner() {
		int y = FLOOR + 1;
		assertEquals(WHITE, blockAt(1L, -WALL, y, WALL));
		assertEquals(WHITE, blockAt(1L, WALL, y, WALL));
		assertEquals(WHITE, blockAt(1L, -WALL, y, -WALL));
		assertTrue(blockAt(1L, WALL, y, -WALL).isAir());
		assertTrue(blockAt(1L, WALL, y, -2).isAir());
		assertEquals(WHITE, blockAt(1L, WALL, y, -1));
		assertTrue(blockAt(1L, 2, y, -WALL).isAir());
		assertEquals(WHITE, blockAt(1L, 1, y, -WALL));
		assertEquals(WHITE, blockAt(1L, 0, CEILING, 0));
		assertTrue(blockAt(1L, WALL, CEILING, -WALL).isAir());
		assertEquals(FLOOR_PAINT, blockAt(1L, 0, FLOOR, 0));
	}

	@Test
	void deskChairDoorAndTheHole() {
		assertEquals(Level12Kind.DESK, Level12Plan.piece(1L, DESK_X, DESK_Z).kind());
		Level12Plan.Piece chair = Level12Plan.piece(1L, CHAIR_X, CHAIR_Z);
		assertEquals(Level12Kind.ROOM_CHAIR, chair.kind());
		assertEquals(Direction.SOUTH, chair.facing(), "the chair faces the door across the desk");
		assertEquals(HOLE, blockAt(1L, DESK_X, FLOOR, DESK_Z));
		assertTrue(blockAt(1L, DOOR_X, FLOOR + 1, DOOR_Z).getBlock() instanceof DoorBlock);
		assertTrue(blockAt(1L, DOOR_X, FLOOR + 2, DOOR_Z).getBlock() instanceof DoorBlock);
		assertEquals(WHITE, blockAt(1L, DOOR_X, FLOOR + 3, DOOR_Z));
		int ax = (int) Math.floor(Level12Travel.X), az = (int) Math.floor(Level12Travel.Z);
		assertNull(Level12Plan.piece(1L, ax, az));
		assertTrue(blockAt(1L, ax, FLOOR + 1, az).isAir() && blockAt(1L, ax, FLOOR + 2, az).isAir());
	}

	@Test
	void theDoorOutInTheWhiteStandsAloneFacingTheRoom() {
		java.util.Set<Direction> ways = new java.util.HashSet<>();
		for (long seed = 0; seed < 200; seed++) {
			Level12Plan.Door door = Level12Plan.door(seed);
			double r = Math.hypot(door.x(), door.z());
			assertTrue(r >= Level12Plan.DOOR_MIN - 1 && r <= Level12Plan.DOOR_MIN + Level12Plan.DOOR_SPAN + 1, "door at " + r);
			assertEquals(Level12Plan.toward(door.x(), door.z(), 0, 0), door.facing());
			assertTrue(blockAt(seed, door.x(), FLOOR + 1, door.z()).getBlock() instanceof DoorBlock);
			assertTrue(blockAt(seed, door.x(), FLOOR + 3, door.z()).isAir());
			for (int dx = -Level12Plan.CLEAR_DOOR; dx <= Level12Plan.CLEAR_DOOR; dx++) {
				for (int dz = -Level12Plan.CLEAR_DOOR; dz <= Level12Plan.CLEAR_DOOR; dz++) {
					assertNull(Level12Plan.piece(seed, door.x() + dx, door.z() + dz));
				}
			}
			ways.add(door.facing());
		}
		assertEquals(4, ways.size(), "the door turns up in every direction across openings");
	}

	@Test
	void furnitureGetsDenserAndWorseFurtherOut() {
		for (long seed : SEEDS) {
			int[] count = new int[3], worn = new int[3], sunk = new int[3], cells = new int[3];
			Map<Level12Kind, Integer> kinds = new EnumMap<>(Level12Kind.class);
			Level12Plan.Door door = Level12Plan.door(seed);
			for (int x = -300; x <= 300; x++) {
				for (int z = -300; z <= 300; z++) {
					double r = Math.hypot(x, z);
					int band = r < Level12Plan.NEAR ? 0 : r < Level12Plan.FAR ? 1 : 2;
					if (r > 300) continue;
					cells[band]++;
					Level12Plan.Piece p = Level12Plan.piece(seed, x, z);
					if (p == null) continue;
					if (Level12ChunkGenerator.inRoom(x, z)) continue;
					assertTrue(r >= Level12Plan.CLEAR_ROOM, "furniture in the room's doorway at " + x + "," + z);
					count[band]++;
					if (p.worn()) worn[band]++;
					if (p.pose() == Pose.SUNK) sunk[band]++;
					if (band == 0) assertEquals(Pose.UPRIGHT, p.pose());
					if (band == 0) assertFalse(p.worn());
					if (p.kind().chair() && p.pose() == Pose.SUNK) assertEquals(Level12Plan.toward(x, z, door.x(), door.z()), p.facing());
					kinds.merge(p.kind(), 1, Integer::sum);
				}
			}
			double d0 = count[0] / (double) cells[0], d1 = count[1] / (double) cells[1], d2 = count[2] / (double) cells[2];
			assertTrue(d0 < d1 && d1 < d2, "density " + d0 + " " + d1 + " " + d2);
			assertTrue(worn[2] / (double) count[2] > worn[1] / (double) count[1], "worse further out");
			assertTrue(sunk[2] / (double) count[2] > 0.4, "most of the far furniture sunk");
			assertEquals(Level12Kind.LOOSE.length, kinds.size(), "every kind turns up: " + kinds);
		}
	}
}
