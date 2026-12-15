package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.props.BigPropBlock;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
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

	@Test
	void bonfireIsANaturalCavernWithHotBathTubAndTents() {
		var hall = Level8Outpost.BONFIRE;
		Set<Integer> domeHeights = new HashSet<>();
		int tubP0 = 0, tubP1 = 0, tents = 0;
		for (int x = hall.minX(); x <= hall.maxX(); x++) {
			for (int z = hall.minZ(); z <= hall.maxZ(); z++) {
				int dx = x - hall.cx(), lz = z - hall.minZ();
				if (Level8Outpost.bonfireOpen(dx, lz)) {
					int ceiling = -1;
					for (int y = hall.floor(); y <= hall.maxY(); y++) {
						BlockState s = Level8ChunkGenerator.blockAt(0, x, y, z);
						assertFalse(s.is(Blocks.IRON_BLOCK), "bonfire should have no steel shell at " + x + "," + y + "," + z);
						assertFalse(s.is(Blocks.LANTERN), "bonfire should have no artificial lamps at " + x + "," + y + "," + z);
						if (s.is(Blocks.STONE) && ceiling < 0) ceiling = y - hall.floor();
						if (s.is(Blocks.GLAZED_TERRACOTTA.white())) tubP0++;
						if (s.is(Blocks.GLAZED_TERRACOTTA.lightGray())) tubP1++;
						if (s.is(Blocks.WOOL.orange()) || s.is(Blocks.WOOL.green())) tents++;
					}
					if (ceiling > 0) domeHeights.add(ceiling);
				}
			}
		}
		assertTrue(domeHeights.size() >= 3, "bonfire ceiling is still a flat box: heights " + domeHeights);
		assertTrue(tubP0 == 1 && tubP1 == 1, "hot bath tub halves missing: " + tubP0 + "/" + tubP1);
		assertTrue(tents >= 20, "bonfire tent canopies missing: " + tents);
	}

	@Test
	void multiBlockPropStandInsMatchBigPropCellOffsets() {
		// Map table in Empty Nest (facing NORTH: p0 at dx=-2, p1 at dx=-1, lz=5)
		BlockPos nestMap0 = new BlockPos(Level8Outpost.NEST.cx() - 2, Level8Outpost.NEST.floor(), Level8Outpost.NEST.minZ() + 5);
		BlockPos nestMap1 = BigPropBlock.cell(2, 1, nestMap0, Direction.NORTH, 1);
		assertTrue(Level8ChunkGenerator.blockAt(0, nestMap0.getX(), nestMap0.getY(), nestMap0.getZ()).is(Blocks.CARTOGRAPHY_TABLE));
		assertTrue(Level8ChunkGenerator.blockAt(0, nestMap1.getX(), nestMap1.getY(), nestMap1.getZ()).is(Blocks.FLETCHING_TABLE));

		// Map table & lab bench in Hammotz (facing NORTH: p0 at dx=-4, p1 at dx=-3)
		BlockPos hamMap0 = new BlockPos(Level8Outpost.HAMMOTZ.cx() - 4, Level8Outpost.HAMMOTZ.floor(), Level8Outpost.HAMMOTZ.minZ() + 2);
		BlockPos hamMap1 = BigPropBlock.cell(2, 1, hamMap0, Direction.NORTH, 1);
		assertTrue(Level8ChunkGenerator.blockAt(0, hamMap0.getX(), hamMap0.getY(), hamMap0.getZ()).is(Blocks.CARTOGRAPHY_TABLE));
		assertTrue(Level8ChunkGenerator.blockAt(0, hamMap1.getX(), hamMap1.getY(), hamMap1.getZ()).is(Blocks.FLETCHING_TABLE));

		BlockPos hamLab0 = new BlockPos(Level8Outpost.HAMMOTZ.cx() - 4, Level8Outpost.HAMMOTZ.floor(), Level8Outpost.HAMMOTZ.minZ() + 6);
		BlockPos hamLab1 = BigPropBlock.cell(2, 1, hamLab0, Direction.NORTH, 1);
		assertTrue(Level8ChunkGenerator.blockAt(0, hamLab0.getX(), hamLab0.getY(), hamLab0.getZ()).is(Blocks.BREWING_STAND));
		assertTrue(Level8ChunkGenerator.blockAt(0, hamLab1.getX(), hamLab1.getY(), hamLab1.getZ()).is(Blocks.SMITHING_TABLE));

		// Hot bath tub in Bonfire (facing SOUTH: p0 at dx=-4, p1 at dx=-5, lz=2)
		BlockPos tub0 = new BlockPos(Level8Outpost.BONFIRE.cx() - 4, Level8Outpost.BONFIRE.floor(), Level8Outpost.BONFIRE.minZ() + 2);
		BlockPos tub1 = BigPropBlock.cell(2, 1, tub0, Direction.SOUTH, 1);
		assertTrue(Level8ChunkGenerator.blockAt(0, tub0.getX(), tub0.getY(), tub0.getZ()).is(Blocks.GLAZED_TERRACOTTA.white()));
		assertTrue(Level8ChunkGenerator.blockAt(0, tub1.getX(), tub1.getY(), tub1.getZ()).is(Blocks.GLAZED_TERRACOTTA.lightGray()));
	}
}
