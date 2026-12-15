package dev.noclip.backrooms.level9;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level9.Level9Sites.Kind;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Behind the houses (B16): each strange place turns up within a walk, and the exits' spots are what they should be. */
class Level9BackTest {
	private static final long SEED = 99;

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void eachTurnsUpWithinAWalk() {
		for (Kind kind : new Kind[] {Kind.COCOON, Kind.CLUMP, Kind.SUNK, Kind.PLAYGROUND, Kind.GREENHOUSE,
				Kind.INTERLOCKED, Kind.WARPED_PUBLIC}) {
			BlockPos at = Level9Back.find(SEED, 0, 0, kind, 0, 0, 1200);
			assertNotNull(at, "no " + kind + " within 1200");
			// the whole slot is that place: its street stays the nearest one over all of it
			var s = Level9ChunkGenerator.column(SEED, at.getX(), at.getZ(), false).street();
			for (int u = 0; u < Level9Back.W; u++) {
				for (int v = 0; v < Level9Back.ROW0_D; v++) {
					int[] w = s.world(Level9Back.ROW0 + v, Level9Back.FROM + u);
					var site = Level9ChunkGenerator.column(SEED, w[0], w[1], false).site();
					assertTrue(site != null && site.kind() == kind && site.a() == u && site.b() == v, kind + " cut at " + u + "," + v);
				}
			}
		}
		for (int variant = 0; variant < 3; variant++) {
			BlockPos vAt = Level9Back.findWarped(SEED, 0, 0, variant, 8, 8, 2400);
			assertNotNull(vAt, "no WARPED_PUBLIC variant " + variant + " within 2400");
		}
	}

	@Test
	void playgroundGlowWindowNeverUsesTrapWindowBlock() {
		BlockPos win = Level9Back.find(SEED, 0, 0, Kind.PLAYGROUND, Level9Back.TUBE_U0 + 1, Level9Back.TUBE_V - 1, 1200);
		assertNotNull(win);
		var c = Level9ChunkGenerator.column(SEED, win.getX(), win.getZ(), false);
		BlockState bs = Level9ChunkGenerator.blockAt(SEED, c, win.getY() + Level9Back.TUBE_DY);
		assertTrue(bs.is(Level9Back.TUBE_WINDOW.getBlock()) && !bs.is(Level9Houses.WINDOW.getBlock()),
				"playground porthole window must stay distinct from trap window: " + bs);
	}

	@Test
	void theTubeIsACrawlSpaceAndTheGreenhouseOpens() {
		BlockPos tube = Level9Back.find(SEED, 0, 0, Kind.PLAYGROUND, Level9Back.TUBE_U0 + 2, Level9Back.TUBE_V, 900);
		assertNotNull(tube);
		var c = Level9ChunkGenerator.column(SEED, tube.getX(), tube.getZ(), false);
		assertTrue(Level9Back.inTube(c.site(), Level9Back.TUBE_DY));
		assertTrue(Level9ChunkGenerator.blockAt(SEED, c, tube.getY() + Level9Back.TUBE_DY).isAir());
		var top = Level9ChunkGenerator.blockAt(SEED, c, tube.getY() + Level9Back.TUBE_DY + 1);
		assertTrue(top.is(Blocks.QUARTZ_BLOCK), top + " c=" + c.site() + " at " + tube);
		BlockPos door = Level9Back.find(SEED, 0, 0, Kind.GREENHOUSE, Level9Back.DOOR_U, 2, 900);
		assertNotNull(door);
		var d = Level9ChunkGenerator.column(SEED, door.getX(), door.getZ(), false);
		assertTrue(Level9ChunkGenerator.blockAt(SEED, d, door.getY() + 1).isAir());
		var pane = Level9ChunkGenerator.blockAt(SEED, d, door.getY() + 3);
		assertTrue(pane.is(Blocks.STAINED_GLASS.white()), pane + " " + d.site() + " at " + door);
	}

	@Test
	void theSunkHouseHasOnlyItsRoofAboveGround() {
		BlockPos mid = Level9Back.find(SEED, 0, 0, Kind.SUNK, 6, 7, 900);
		assertNotNull(mid);
		var c = Level9ChunkGenerator.column(SEED, mid.getX(), mid.getZ(), false);
		int eaves = mid.getY() + Level9Back.H + 1 - Level9Back.SUNK_BY - 1;
		assertTrue(Level9ChunkGenerator.blockAt(SEED, c, eaves + 7).getBlock() == Level9Houses.SHINGLES.getBlock(),
				"pitched gable roof ridge above ground");
		assertTrue(Level9ChunkGenerator.blockAt(SEED, c, eaves - 1).isAir(), "the room under the roof");
		assertTrue(Level9ChunkGenerator.blockAt(SEED, c, eaves + 8).isAir());
	}
}
