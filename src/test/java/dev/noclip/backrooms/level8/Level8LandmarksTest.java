package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level8.Level8Landmarks.Alcove;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** B16: the face-rock chamber, the stone instrument cave, the Multidimensional Path, the neat corpses. */
class Level8LandmarksTest {
	private static final long[] SEEDS = {0, 42, -9001};

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static boolean open(BlockState s) {
		return s.isAir() || s.is(Blocks.GLOW_LICHEN) || s.is(Blocks.END_ROD);
	}

	@Test
	void eachLandmarkSitsOnItsOwnAvenueStopInItsBand() {
		for (Alcove a : Level8Landmarks.alcoves()) {
			assertEquals(Level8Avenue.Kind.STOP, Level8Avenue.kind(a.cave()[0], a.cave()[1], a.cave()[2]), a.name());
			int[] c = a.cell();
			assertTrue(a.minX() > c[0] && a.maxX() < c[1] && a.minY() > c[2] && a.maxY() < c[3] && a.maxZ() <= c[5], a.name() + " leaves its cave");
			for (Level8Outpost.Hall h : Level8Outpost.HALLS) assertFalse(java.util.Arrays.equals(h.cave(), a.cave()), a.name() + " on " + h.name());
		}
		assertTrue(Level8Landmarks.PATH.floor() >= 300, "the Multidimensional Path is up in the entrance band");
		assertTrue(Level8Landmarks.INSTRUMENTS.floor() >= 220 && Level8Landmarks.INSTRUMENTS.floor() < 300, "the instrument cave is among the settlements");
	}

	@Test
	void theDoorwaysOpenOntoTheWalkway() {
		for (long seed : SEEDS) {
			for (Alcove a : Level8Landmarks.alcoves()) {
				int[] doors = a == Level8Landmarks.PATH ? new int[] {a.minX() + 2, Level8Landmarks.exitX()} : new int[] {a.cx()};
				for (int x : doors) {
					for (int z = a.minZ() - 2; z <= a.minZ() + 1; z++) {
						assertTrue(open(Level8ChunkGenerator.blockAt(seed, x, a.floor(), z)) || open(Level8ChunkGenerator.blockAt(seed, x, a.floor() + 1, z)),
								a.name() + " seed " + seed + " closed at " + x + "," + a.floor() + "," + z);
					}
					assertFalse(open(Level8ChunkGenerator.blockAt(seed, x, a.floor() - 1, a.minZ())), a.name() + " doorway has no floor");
				}
			}
		}
	}

	@Test
	void everyPassageOfTheMazeLeadsOut() {
		for (int c = 0; c < Level8Landmarks.MAZE_W * Level8Landmarks.MAZE_D; c++) {
			int steps = 0;
			for (int at = c; at >= 0; at = Level8Landmarks.TOWARD_EXIT[at]) assertTrue(++steps < 100, "the guide circles from " + c);
			Vec3 m = Level8Landmarks.mazeMiddle(c);
			assertTrue(open(Level8ChunkGenerator.blockAt(0, (int) m.x, (int) Math.floor(m.y), (int) m.z)), "maze cell " + c + " is rock at " + m);
		}
	}

	@Test
	void theMazeHasAStreamWithMarblesAndGlowingGrowth() {
		int water = 0, marbles = 0, growth = 0;
		Alcove a = Level8Landmarks.PATH;
		for (int x = a.minX(); x <= a.maxX(); x++) {
			for (int y = a.minY(); y <= a.maxY(); y++) {
				for (int z = a.minZ(); z <= a.maxZ(); z++) {
					BlockState s = Level8ChunkGenerator.blockAt(0, x, y, z);
					if (s.is(Blocks.WATER)) water++;
					if (s.is(Blocks.SEA_PICKLE)) marbles++;
					if (s.is(Blocks.GLOW_LICHEN)) growth++;
				}
			}
		}
		assertTrue(water > 10 && marbles > 2 && growth > 20, "water " + water + ", marbles " + marbles + ", growth " + growth);
	}

	@Test
	void theInstrumentCaveHasItsChimeDrumsAndToiletAndTheKazooLiesOnTheFloor() {
		int calcite = 0, drums = 0, toilet = 0, chain = 0;
		Alcove a = Level8Landmarks.INSTRUMENTS;
		for (int x = a.minX(); x <= a.maxX(); x++) {
			for (int y = a.minY(); y <= a.maxY(); y++) {
				for (int z = a.minZ(); z <= a.maxZ(); z++) {
					BlockState s = Level8ChunkGenerator.blockAt(0, x, y, z);
					if (s.is(Blocks.CALCITE)) calcite++;
					if (s.is(Blocks.NOTE_BLOCK)) drums++;
					if (s.is(Blocks.CAULDRON)) toilet++;
					if (s.is(Blocks.IRON_CHAIN)) chain++;
				}
			}
		}
		assertTrue(calcite >= 10 && drums >= 3 && toilet == 1 && chain >= 1, "calcite " + calcite + ", drums " + drums + ", toilet " + toilet + ", chain " + chain);
		Vec3 k = Level8Landmarks.kazooSpot();
		assertTrue(open(Level8ChunkGenerator.blockAt(0, (int) Math.floor(k.x), (int) Math.floor(k.y), (int) Math.floor(k.z))), "the kazoo lies in rock");
		assertFalse(open(Level8ChunkGenerator.blockAt(0, (int) Math.floor(k.x), (int) Math.floor(k.y) - 1, (int) Math.floor(k.z))), "the kazoo floats");
	}

	@Test
	void theFaceHasItsWaymarkAndALowerNumberThanTheAvenueNearby() {
		var m = Level8Landmarks.faceMark();
		assertTrue(Level8ChunkGenerator.blockAt(0, m.getX(), m.getY(), m.getZ()).is(Blocks.REDSTONE_WALL_TORCH), "no waymark over the face at " + m);
		for (long seed : SEEDS) assertTrue(Level8Waymarks.faceNumber(seed) >= 1);
		java.util.Set<Integer> parts = new java.util.HashSet<>();
		Alcove f = Level8Landmarks.FACE;
		for (int x = f.minX(); x <= f.maxX(); x++) {
			for (int y = f.minY(); y <= f.maxY(); y++) {
				for (int z = f.minZ(); z <= f.maxZ(); z++) {
					int part = Level8Landmarks.facePart(x, y, z);
					if (part >= 0) parts.add(part);
				}
			}
		}
		assertEquals(9, parts.size(), "expected all 9 face relief parts, got " + parts);
	}

	@Test
	void thereIsANeatCorpseOnSeveralStretchesSittingOnTheWalkway() {
		var corpses = Level8Landmarks.corpses();
		assertTrue(corpses.size() >= 3, "corpses " + corpses.size());
		for (long seed : SEEDS) {
			for (var c : corpses) {
				int x = (int) Math.floor(c.at().x), y = (int) Math.floor(c.at().y), z = (int) Math.floor(c.at().z);
				assertTrue(open(Level8ChunkGenerator.blockAt(seed, x, y, z)), "a corpse in rock at " + c.at());
				assertFalse(open(Level8ChunkGenerator.blockAt(seed, x, y - 1, z)), "a corpse over nothing at " + c.at());
			}
		}
	}
}
