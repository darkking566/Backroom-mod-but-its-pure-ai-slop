package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

/** B17: the Rotness Jungle and its temple. */
class Level8JungleTest {
	private static final long[] SEEDS = {0, 42, -9001};

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static BlockState at(long seed, int x, int y, int z) {
		return Level8ChunkGenerator.blockAt(seed, x, y, z);
	}

	private static boolean passable(BlockState s) {
		return s.isAir() || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.FERN) || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.BROWN_MUSHROOM);
	}

	@Test
	void theJungleIsItsOwnWalledCaveBesideAnAvenueStopAmongTheSettlements() {
		assertEquals(Level8Avenue.Kind.STOP, Level8Avenue.kind(Level8Jungle.WALK[0], Level8Jungle.WALK[1], Level8Jungle.WALK[2]));
		assertNull(Level8Avenue.kind(Level8Jungle.CELL[0], Level8Jungle.CELL[1], Level8Jungle.CELL[2]));
		assertTrue(Level8Jungle.FEET >= Level8Layout.SETTLEMENT_MIN_Y && Level8Jungle.FEET < Level8Layout.UPPER_MIN_Y);
		for (Direction d : Direction.values()) assertTrue(Level8Jungle.closes(Level8Jungle.CELL[0], Level8Jungle.CELL[1], Level8Jungle.CELL[2], d));
		for (long seed : SEEDS) assertFalse(Level8Caves.shuffles(seed, Level8Jungle.CELL[0], Level8Jungle.CELL[1], Level8Jungle.CELL[2]), "the jungle reshuffles");
	}

	@Test
	void thePilgrimsPathRunsFromTheWalkwayUpToTheTempleWithNoStepHigherThanOne() {
		for (long seed : SEEDS) {
			int x = Level8Jungle.CX, last = Level8Jungle.FEET - 1;
			for (int z = Level8Jungle.CZ + 2; z < Level8Jungle.TEMPLE_Z - 3; z++) {
				int floor = Level8Jungle.CZ + 2 <= z && z < Level8Jungle.Z0 ? Level8Jungle.FEET - 1 : Level8Jungle.ground(x, z);
				assertTrue(Math.abs(floor - last) <= 1, "a step of " + (floor - last) + " at z " + z);
				assertFalse(passable(at(seed, x, floor, z)), "no floor on the path at z " + z);
				assertTrue(passable(at(seed, x, floor + 1, z)) && passable(at(seed, x, floor + 2, z)), "the path is blocked at z " + z + ": " + at(seed, x, floor + 1, z));
				last = floor;
			}
			assertTrue(at(seed, Level8Jungle.CX, Level8Jungle.TEMPLE_TOP, Level8Jungle.TEMPLE_Z).is(Blocks.MOSSY_STONE_BRICKS), "no temple platform");
		}
	}

	@Test
	void aForestOfMushroomsUnderARoofOfVents() {
		int stems = 0, caps = 0, glow = 0, vents = 0, moss = 0;
		for (int x = Level8Jungle.X0; x < Level8Jungle.X0 + Level8Caves.CELL; x++) {
			for (int z = Level8Jungle.Z0; z < Level8Jungle.Z0 + Level8Caves.CELL; z++) {
				for (int y = Level8Jungle.Y0; y < Level8Jungle.Y0 + Level8Caves.CELL; y++) {
					BlockState s = at(0, x, y, z);
					if (s.is(Blocks.MUSHROOM_STEM)) stems++;
					if (s.is(Blocks.RED_MUSHROOM_BLOCK) || s.is(Blocks.BROWN_MUSHROOM_BLOCK)) caps++;
					if (s.is(Blocks.SHROOMLIGHT)) glow++;
					if (s.is(Blocks.IRON_BARS)) vents++;
					if (s.is(Blocks.MOSS_BLOCK)) moss++;
				}
			}
		}
		assertTrue(stems > 20 && caps > 60 && glow > 10 && vents > 50 && moss > 300,
				"stems " + stems + ", caps " + caps + ", glow " + glow + ", vents " + vents + ", moss " + moss);
	}

	@Test
	void theVentLadderClimbsTheWallThroughTheRoof() {
		int x = Level8Jungle.LADDER_X, z = Level8Jungle.LADDER_Z;
		for (int y = Level8Jungle.ladderFoot().getY(); y <= Level8Jungle.ROOF + 3; y++) {
			assertTrue(at(0, x, y, z).is(Blocks.LADDER), "no ladder at y " + y);
		}
		assertFalse(at(0, x - 1, Level8Jungle.ladderFoot().getY() + 1, z).isAir(), "the ladder hangs on nothing");
		assertFalse(at(0, x, Level8Jungle.ROOF + 4, z).isAir(), "the vent shaft is open to the next cave");
	}
}
