package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level8.Level8SideCaves.Side;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** B18: the danger band's places beside the avenue. */
class Level8SideCavesTest {
	private static final long[] SEEDS = {0, 42, -9001};

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static Map<Block, Integer> count(Side s) {
		Map<Block, Integer> n = new HashMap<>();
		int c = Level8Caves.CELL, y0 = s.walk()[1] * c, k = Math.max(1, s.depth());
		int x0 = Math.min(s.walk()[0], s.walk()[0] + s.out().getStepX() * k) * c, z0 = Math.min(s.walk()[2], s.walk()[2] + s.out().getStepZ() * k) * c;
		int x1 = Math.max(s.walk()[0], s.walk()[0] + s.out().getStepX() * k) * c + c, z1 = Math.max(s.walk()[2], s.walk()[2] + s.out().getStepZ() * k) * c + c;
		for (int x = x0; x < x1; x++) {
			for (int y = y0; y < y0 + c; y++) {
				for (int z = z0; z < z1; z++) n.merge(Level8ChunkGenerator.blockAt(0, x, y, z).getBlock(), 1, Integer::sum);
			}
		}
		return n;
	}

	@Test
	void eachPlaceIsOnItsOwnDangerBandStopWalledOffAndNeverReshuffled() {
		for (Side s : Level8SideCaves.SIDES) {
			assertEquals(Level8Avenue.Kind.STOP, Level8Avenue.kind(s.walk()[0], s.walk()[1], s.walk()[2]), s.name());
			int[] band = switch (s.name()) {
				case "woodland", "town", "church", "hive", "camp4", "ledge205" -> new int[] {Level8Layout.ANCIENT_MIN_Y, Level8Layout.DANGER_MIN_Y};
				case "pool", "old_camp", "road", "ring69" -> new int[] {0, Level8Layout.ANCIENT_MIN_Y};
				case "silver", "wall93" -> new int[] {Level8Layout.SETTLEMENT_MIN_Y, Level8Layout.HEIGHT};
				default -> new int[] {Level8Layout.DANGER_MIN_Y, Level8Layout.SETTLEMENT_MIN_Y};
			};
			assertTrue(s.feet() >= band[0] && s.feet() < band[1], s.name() + " at " + s.feet());
			for (int d = 1; d <= s.depth(); d++) {
				int cx = s.walk()[0] + s.out().getStepX() * d, cz = s.walk()[2] + s.out().getStepZ() * d;
				assertNull(Level8Avenue.kind(cx, s.walk()[1], cz), s.name() + " digs into the avenue");
				for (Direction dir : Direction.values()) assertTrue(Level8SideCaves.closes(cx, s.walk()[1], cz, dir));
				for (long seed : SEEDS) {
					assertFalse(Level8Caves.shuffles(seed, cx, s.walk()[1], cz), s.name() + " reshuffles");
					// A random sideways pull dropped the in-game test's player to death in the jungle (B17's cell had it too).
					assertEquals(Direction.DOWN, Level8Caves.gravity(seed, cx, s.walk()[1], cz), s.name() + " pulls sideways");
					assertEquals(1.0F, Level8Caves.strength(seed, cx, s.walk()[1], cz));
					assertFalse(Level8Caves.flippable(seed, cx, s.walk()[1], cz), s.name() + " can flip");
				}
			}
			for (Side o : Level8SideCaves.SIDES) {
				if (o != s && java.util.Arrays.equals(o.walk(), s.walk())) assertTrue(o.out() == s.out().getOpposite(), s.name() + " and " + o.name() + " dig the same side");
			}
		}
	}

	@Test
	void theJunglePullsStraightDownToo() {
		int[] c = Level8Jungle.CELL;
		for (long seed : SEEDS) {
			assertEquals(Direction.DOWN, Level8Caves.gravity(seed, c[0], c[1], c[2]));
			assertFalse(Level8Caves.flippable(seed, c[0], c[1], c[2]));
		}
	}

	@Test
	void theDoorwaysOpenFromTheWalkwayIntoEachCave() {
		for (long seed : SEEDS) {
			for (Side s : Level8SideCaves.SIDES) {
				int end = s.depth() == 0 ? 8 : Level8Caves.CELL / 2 + 2;
				for (int o = 2; o <= end; o++) {
					int[] w = s.world(0, o);
					BlockState feet = Level8ChunkGenerator.blockAt(seed, w[0], s.feet(), w[1]), head = Level8ChunkGenerator.blockAt(seed, w[0], s.feet() + 1, w[1]);
					boolean open = (feet.isAir() || feet.is(Blocks.COBWEB)) && (head.isAir() || head.is(Blocks.COBWEB));
					// The cordon's wire stops you, by design.
					if (s == Level8SideCaves.CORDON && o == 6) assertTrue(feet.is(Blocks.IRON_BARS), "no wire across the cordon");
					else assertTrue(open, s.name() + " seed " + seed + " closed " + o + " out: " + feet + " / " + head);
				}
			}
		}
	}

	@Test
	void eachPlaceHasWhatItIsKnownFor() {
		var barrens = count(Level8SideCaves.BARRENS);
		assertTrue(barrens.getOrDefault(Blocks.OAK_FENCE, 0) > 40 && barrens.getOrDefault(Blocks.MUD, 0) > 100 && barrens.getOrDefault(Blocks.IRON_CHAIN, 0) > 5, "barrens " + barrens);
		var mine = count(Level8SideCaves.MINE);
		assertTrue(mine.getOrDefault(Blocks.RAIL, 0) > 10 && mine.getOrDefault(Blocks.COPPER_ORE, 0) > 10 && mine.getOrDefault(Blocks.BLAST_FURNACE, 0) >= 1, "mine " + mine);
		var cordon = count(Level8SideCaves.CORDON);
		assertTrue(cordon.getOrDefault(Blocks.IRON_BARS, 0) > 10 && cordon.getOrDefault(Blocks.SEA_LANTERN, 0) == 2, "cordon " + cordon);
		var spiders = count(Level8SideCaves.SPIDERS);
		assertTrue(spiders.getOrDefault(Blocks.COBWEB, 0) > 300, "spiders " + spiders.get(Blocks.COBWEB));
		var tar = count(Level8SideCaves.TAR);
		assertTrue(tar.getOrDefault(Blocks.CONCRETE.black(), 0) > 40, "tar " + tar.get(Blocks.CONCRETE.black()));
		var movile = count(Level8SideCaves.MOVILE);
		assertTrue(movile.getOrDefault(Blocks.SOUL_LANTERN, 0) >= 15 && movile.getOrDefault(Blocks.DYED_TERRACOTTA.yellow(), 0) > 50, "movile " + movile);
		var woodland = count(Level8SideCaves.WOODLAND);
		assertTrue(woodland.getOrDefault(Blocks.CALCITE, 0) > 60 && woodland.getOrDefault(Blocks.CRIMSON_NYLIUM, 0) > 20, "woodland " + woodland.get(Blocks.CALCITE));
		var town = count(Level8SideCaves.TOWN);
		assertTrue(town.getOrDefault(Blocks.STONE_BRICKS, 0) > 100 && town.getOrDefault(Blocks.COBBLESTONE_WALL, 0) > 10
				&& town.getOrDefault(Blocks.STRIPPED_SPRUCE_LOG, 0) >= 8 && town.getOrDefault(Blocks.OAK_SLAB, 0) >= 8
				&& town.getOrDefault(Blocks.IRON_BARS, 0) >= 4, "town " + town);
		var church = count(Level8SideCaves.CHURCH);
		assertTrue(church.getOrDefault(Blocks.STONE_BRICKS, 0) > 60 && church.getOrDefault(Blocks.IRON_BARS, 0) > 20, "church " + church);
		var hive = count(Level8SideCaves.HIVE);
		assertTrue(hive.getOrDefault(Blocks.WOOL.white(), 0) + hive.getOrDefault(Blocks.WOOL.lightGray(), 0) > 150, "hive " + hive.get(Blocks.WOOL.white()));
		var camp4 = count(Level8SideCaves.CAMP4);
		assertTrue(camp4.getOrDefault(Blocks.DARK_OAK_DOOR, 0) == 2 && camp4.getOrDefault(Blocks.CAMPFIRE, 0) == 1, "camp 4 " + camp4);
		var pool = count(Level8SideCaves.POOL);
		assertTrue(pool.getOrDefault(Blocks.WATER, 0) > 100 && pool.getOrDefault(Blocks.PACKED_ICE, 0) > 20 && pool.getOrDefault(Blocks.SUSPICIOUS_GRAVEL, 0) == 5, "pool " + pool);
		var old = count(Level8SideCaves.OLD_CAMP);
		assertTrue(old.getOrDefault(Blocks.OAK_PLANKS, 0) >= 9 && old.getOrDefault(Blocks.LADDER, 0) >= 3, "old camps " + old);
		var road = count(Level8SideCaves.ROAD);
		assertTrue(road.getOrDefault(Blocks.CONCRETE.black(), 0) > 60 && road.getOrDefault(Blocks.OCHRE_FROGLIGHT, 0) > 0, "road " + road);
		Side m = Level8SideCaves.MOVILE;
		assertEquals(Level8Caves.Air.H2S, Level8Caves.air(0, m.walk()[0] + m.out().getStepX() * 2, m.walk()[1], m.walk()[2] + m.out().getStepZ() * 2));
	}

	@Test
	void theDoorTo203OpensOnAStepAndTheWorldEndsInFlesh() {
		Side camp = Level8SideCaves.CAMP4;
		int half = Level8Caves.CELL / 2;
		int[] before = camp.world(0, half + Level8SideCaves.DOOR_O - 1), door = camp.world(0, half + Level8SideCaves.DOOR_O),
				step = camp.world(0, half + Level8SideCaves.DOOR_O + 1);
		int base = camp.ground(before[0], before[1]) + 1;
		assertTrue(Level8ChunkGenerator.blockAt(0, door[0], base, door[1]).is(Blocks.DARK_OAK_DOOR), "no door in camp 4's back wall");
		assertTrue(Level8ChunkGenerator.blockAt(0, step[0], base, step[1]).isAir() && Level8ChunkGenerator.blockAt(0, step[0], base + 1, step[1]).isAir());
		assertTrue(Level8SideCaves.door203(step[0], base, step[1]));
		assertFalse(Level8SideCaves.door203(before[0], base, before[1]));
		assertTrue(Level8ChunkGenerator.blockAt(0, 1700, 100, 0).is(Blocks.NETHER_WART_BLOCK), "no flesh past the edge");
		for (var p : Level8Avenue.line()) assertTrue(Math.hypot(p.x, p.z) < Level8ChunkGenerator.FLESH_RADIUS - Level8ChunkGenerator.FLESH_BAND - 64, "the avenue runs into the flesh");
	}

	@Test
	void theDeepTarPoolAndTheCordonGuardsStandOnSomething() {
		Side tar = Level8SideCaves.TAR;
		int[] deep = Level8SideCaves.pits(tar)[2];
		assertTrue(Level8ChunkGenerator.blockAt(0, deep[0], tar.ground(deep[0], deep[1]), deep[1]).is(Blocks.CONCRETE.black()), "the deep pool is not tar");
		for (Level8Danger.Post p : Level8Danger.POSTS) {
			var at = p.at();
			int x = (int) Math.floor(at.x), y = (int) Math.floor(at.y), z = (int) Math.floor(at.z);
			assertFalse(Level8ChunkGenerator.blockAt(0, x, y - 1, z).isAir(), p.role() + " over air at " + at);
			assertFalse(Level8ChunkGenerator.blockAt(0, x, y, z).isSolid(), p.role() + " inside a block at " + at);
		}
	}
}
