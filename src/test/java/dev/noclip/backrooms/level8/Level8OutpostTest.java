package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class Level8OutpostTest {
	/** -2470609507885678353 put waymark 57 inside the hall before the markers treated the hall as a wall. */
	private static final long[] SEEDS = {1, 42, -9001, -2470609507885678353L};

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void theHallLeavesTheWalkwayAndTheWaymarksAlone() {
		for (int x = Level8Outpost.MIN_X; x <= Level8Outpost.MAX_X; x++) {
			for (int y = Level8Outpost.MIN_Y; y <= Level8Outpost.MAX_Y; y++) {
				for (int z = Level8Outpost.MIN_Z; z <= Level8Outpost.MAX_Z; z++) {
					assertNull(Level8Avenue.walkway(x, y, z), "the walkway runs into the hall at " + x + "," + y + "," + z);
				}
			}
		}
		// The wall a marker goes on depends on each world's cave shapes: many worlds.
		for (long seed : java.util.stream.LongStream.concat(java.util.Arrays.stream(SEEDS), java.util.stream.LongStream.range(0, 200)).toArray()) {
			for (var m : Level8Waymarks.markers(seed).values()) {
				var p = m.pos();
				assertFalse(Level8Outpost.inside(p.getX(), p.getY(), p.getZ()), "waymark " + m.mark().number() + " is inside the hall, seed " + seed);
			}
		}
	}

	@Test
	void fromTheWalkwayStraightInToTheHeadquartersDoor() {
		for (long seed : SEEDS) {
			int x = Level8Outpost.CX, feet = Level8Outpost.FLOOR;
			// The walkway's edge just outside the doorway is open, with ground under it.
			assertTrue(Level8ChunkGenerator.blockAt(seed, x, feet, Level8Outpost.MIN_Z - 1).isAir(), "no walkway at the doorway");
			assertFalse(Level8ChunkGenerator.blockAt(seed, x, feet - 1, Level8Outpost.MIN_Z - 1).isAir(), "no ground at the doorway");
			for (int z = Level8Outpost.MIN_Z; z < Level8Outpost.door().getZ(); z++) {
				for (int h = 0; h <= 1; h++) {
					BlockState s = Level8ChunkGenerator.blockAt(seed, x, feet + h, z);
					assertTrue(s.isAir(), "blocked at " + x + "," + (feet + h) + "," + z + " by " + s);
				}
				assertFalse(Level8ChunkGenerator.blockAt(seed, x, feet - 1, z).isAir(), "a hole in the floor at z " + z);
			}
			assertTrue(Level8ChunkGenerator.blockAt(seed, x, feet, Level8Outpost.door().getZ()).is(Blocks.IRON_DOOR), "no door");
		}
	}

	@Test
	void noTunnelRunsIntoTheHallWall() {
		int[] o = Level8Avenue.outpost();
		for (long seed : SEEDS) {
			assertFalse(Level8Caves.open(seed, o[0], o[1], o[2], Direction.SOUTH));
			assertFalse(Level8Caves.open(seed, o[0], o[1], o[2] + 1, Direction.NORTH));
		}
	}

	@Test
	void unrepaintedWaymarksFadeAStepAtATime() {
		long step = Level8Upkeep.FADE_STEP;
		assertTrue(Level8Upkeep.fade(100, 100) == 0 && Level8Upkeep.fade(100, 100 + step - 1) == 0);
		assertTrue(Level8Upkeep.fade(100, 100 + step) == 1 && Level8Upkeep.fade(100, 100 + 2 * step) == 2);
		assertTrue(Level8Upkeep.fade(100, 100 + 99 * step) == 3, "fading stops at barely there");
		assertTrue(Level8Upkeep.stretchOf(1) == 0 && Level8Upkeep.stretchOf(10) == 0 && Level8Upkeep.stretchOf(11) == 1);
		assertTrue(Level8Upkeep.stretchOf(Level8Avenue.marks().size()) == Level8Upkeep.stretches() - 1);
	}

	@Test
	void theCampsGroundIsTheHallAndTheWalkwayBeforeIt() {
		assertTrue(Level8Camp.ground(Level8Outpost.middle()));
		assertTrue(Level8Camp.ground(new net.minecraft.core.BlockPos(Level8Outpost.CX - 8, Level8Outpost.FLOOR, Level8Outpost.CZ)));
		assertFalse(Level8Camp.ground(new net.minecraft.core.BlockPos(Level8Outpost.CX + 40, Level8Outpost.FLOOR, Level8Outpost.CZ)));
		for (String[] r : Level8Camp.ROSTER) {
			var at = Level8Camp.spot(r[0], 0);
			assertTrue(Level8ChunkGenerator.blockAt(1, at.getX(), at.getY(), at.getZ()).isAir(), r[0] + " starts inside furniture at " + at);
		}
	}
}
