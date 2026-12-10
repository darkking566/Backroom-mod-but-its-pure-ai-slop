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
		for (var hall : Level8Outpost.HALLS) {
			for (int x = hall.minX(); x <= hall.maxX(); x++) {
				for (int y = hall.minY(); y <= hall.maxY(); y++) {
					for (int z = hall.minZ(); z <= hall.maxZ(); z++) {
						assertNull(Level8Avenue.walkway(x, y, z), "the walkway runs into " + hall.name() + " at " + x + "," + y + "," + z);
					}
				}
			}
		}
		// Each settlement's people look for work within 24 of their middle: never in the other hall.
		var a = Level8Outpost.NEST.middle();
		var b = Level8Outpost.HAMMOTZ.middle();
		assertTrue(Math.abs(a.getX() - b.getX()) > 24 + 7, "the halls are close enough to borrow each other's furniture");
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
	void intoHammotzAndToTheBack() {
		var hall = Level8Outpost.HAMMOTZ;
		for (long seed : SEEDS) {
			int x = hall.cx(), feet = hall.floor();
			assertTrue(Level8ChunkGenerator.blockAt(seed, x, feet, hall.minZ() - 1).isAir(), "no walkway at Hammotz's doorway");
			for (int z = hall.minZ(); z < hall.maxZ(); z++) {
				for (int h = 0; h <= 1; h++) assertTrue(Level8ChunkGenerator.blockAt(seed, x, feet + h, z).isAir(), "Hammotz's aisle blocked at z " + z);
				assertFalse(Level8ChunkGenerator.blockAt(seed, x, feet - 1, z).isAir(), "a hole in Hammotz's floor at z " + z);
			}
		}
	}

	@Test
	void noTunnelRunsIntoTheHallWall() {
		for (var hall : Level8Outpost.HALLS) {
			int[] o = hall.cave();
			for (long seed : SEEDS) {
				assertFalse(Level8Caves.open(seed, o[0], o[1], o[2], Direction.SOUTH), hall.name());
				assertFalse(Level8Caves.open(seed, o[0], o[1], o[2] + 1, Direction.NORTH), hall.name());
			}
		}
	}

	@Test
	void explorersTellOfARealCaveWithItsWay() {
		assertTrue(Level8Hammotz.compass(1, 0).endsWith(".east") && Level8Hammotz.compass(0, 1).endsWith(".south"));
		assertTrue(Level8Hammotz.compass(-1, -1).endsWith(".northwest") && Level8Hammotz.compass(0, -3).endsWith(".north"));
		for (long seed : SEEDS) {
			var said = (net.minecraft.network.chat.contents.TranslatableContents) Level8Hammotz.report(seed, net.minecraft.util.RandomSource.create(seed)).getContents();
			assertTrue(said.getKey().startsWith("message.noclip_backrooms.l8_explorer."), said.getKey());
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
		for (var settlement : Level8Camp.SETTLEMENTS) {
			java.util.Map<String, Integer> seen = new java.util.HashMap<>();
			for (String[] r : settlement.roster()) {
				var at = Level8Camp.spot(settlement, r[0], seen.merge(r[0], 1, Integer::sum) - 1);
				assertTrue(Level8ChunkGenerator.blockAt(1, at.getX(), at.getY(), at.getZ()).isAir(), r[0] + " starts inside furniture at " + at);
				assertTrue(settlement.ground(at) && Level8Camp.at(at) == settlement, r[0] + " starts off " + settlement.name() + "'s ground");
			}
		}
	}

	@Test
	void theGuidesWayIsOpenGroundDownTheAvenue() {
		var way = Level8Hammotz.way();
		assertTrue(way.size() >= 7, "the guide's way is only " + way.size() + " points");
		for (long seed : SEEDS) {
			for (var at : way) {
				int x = (int) Math.floor(at.x), y = (int) Math.floor(at.y), z = (int) Math.floor(at.z);
				assertTrue(Level8ChunkGenerator.blockAt(seed, x, y, z).isAir() && Level8ChunkGenerator.blockAt(seed, x, y + 1, z).isAir(), "the way is blocked at " + at);
				// Where the ramp begins the walkway already dips a block: the guide steps down (they fall, not climb).
				assertTrue(!Level8ChunkGenerator.blockAt(seed, x, y - 1, z).isAir() || !Level8ChunkGenerator.blockAt(seed, x, y - 2, z).isAir(),
						"nothing to stand on at " + at);
			}
		}
	}

	@Test
	void theBonfireIsWhereTheGuideStopsWithItsFiresAndTheLostGirlsPlace() {
		var hall = Level8Outpost.BONFIRE;
		var end = Level8Hammotz.way().getLast();
		assertTrue(Math.abs(end.x - (hall.cx() + 0.5)) < 1 && Math.abs(end.z - (hall.cz() + 0.5)) < 1, "the guide stops away from the bonfire's doorway: " + end);
		for (long seed : SEEDS) {
			for (int[] f : Level8Outpost.FIRES) {
				assertTrue(Level8ChunkGenerator.blockAt(seed, hall.cx() + f[0], hall.floor(), hall.minZ() + f[1]).is(Blocks.CAMPFIRE), "no fire at " + f[0] + "," + f[1]);
			}
			var at = Level8Bonfire.lostSpot();
			int x = (int) Math.floor(at.x), y = (int) Math.floor(at.y), z = (int) Math.floor(at.z);
			assertTrue(Level8ChunkGenerator.blockAt(seed, x, y, z).isAir() && Level8ChunkGenerator.blockAt(seed, x, y + 1, z).isAir(), "the lost girl's place is in rock");
			assertFalse(Level8ChunkGenerator.blockAt(seed, x, y - 1, z).isAir(), "the lost girl's place is over air");
		}
		assertTrue(Level8Bonfire.lostSpot().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(hall.middle())) > Level8Bonfire.ABOUT,
				"from the lost girl's place one is still about the camp");
	}
}
