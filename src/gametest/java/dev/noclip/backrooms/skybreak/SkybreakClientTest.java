package dev.noclip.backrooms.skybreak;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.look.Look;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

/**
 * Verifies the Skybreak scenic dimension: arrival via LevelExits "skybreak", shadowed meadow spawn, glowing golden
 * sunlit patch, five receding right-horizon power pylons, the 3D sky-canopy phenomenon anchor, and captures 1080p
 * screenshots for visual verification against the reference photo.
 */
public final class SkybreakClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");

			// Disable VHS overlay so our clean scenic view screenshots match the pure in-game look
			context.runOnClient(c -> Look.setEnabled(false));

			server.runOnServer(s -> LevelExits.use(player(s), Skybreak.KEY));
			server.waitFor(s -> Skybreak.is(player(s).level()), 100);
			game.getConnection().waitForChunksDownload();
			game.getConnection().waitForChunksRender();
			context.waitTicks(25);

			server.runOnServer(s -> {
				var level = Skybreak.active(s);
				if (level == null) throw new IllegalStateException("Skybreak dimension is not active");
				ServerPlayer p = player(s);
				if (!p.onGround()) throw new IllegalStateException("Arrived floating at " + p.blockPosition());
				// Verify phenomenon anchor entity exists near the player
				AABB box = p.getBoundingBox().inflate(128.0);
				if (level.getEntitiesOfClass(SkybreakPhenomenonEntity.class, box).isEmpty()) {
					throw new IllegalStateException("SkybreakPhenomenonEntity missing");
				}
				// Verify golden sunlit turf & first pylon generated
				BlockPos sunPos = new BlockPos((int) SkybreakLayout.SUN_CENTER_X, SkybreakLayout.GROUND_Y,
						(int) SkybreakLayout.SUN_CENTER_Z);
				if (!level.getBlockState(sunPos).is(SkybreakBlocks.SUNLIT_TURF)) {
					throw new IllegalStateException("Expected sunlit turf at " + sunPos + ", got " + level.getBlockState(sunPos));
				}
				SkybreakLayout.PylonSpec p0 = SkybreakLayout.PYLONS[0];
				BlockPos mastPos = new BlockPos(p0.x() + 5, SkybreakLayout.GROUND_Y + 1, p0.z() + 5);
				if (!level.getBlockState(mastPos).is(SkybreakBlocks.PYLON_LATTICE)) {
					throw new IllegalStateException("Expected colossal pylon base leg at " + mastPos + ", got " + level.getBlockState(mastPos));
				}
			});

			// Clear the arrival title before capturing clean scenic screenshots
			server.runCommand("title @a clear");

			// 1. Hero shot: spawn perspective framing the colossal sky rift, rainbow rays, vast golden valley & 68m pylons
			shoot(context, game, SkybreakLayout.SPAWN_X, SkybreakLayout.SPAWN_Y, SkybreakLayout.SPAWN_Z, 180.0F, -18.0F,
					"skybreak_hero");

			// 2. Standing near the base of Pylon #1 looking up at the 68-block-tall 500kV steel giant & catenary lines
			SkybreakLayout.PylonSpec p0 = SkybreakLayout.PYLONS[0];
			shoot(context, game, p0.x() - 26.0, SkybreakLayout.GROUND_Y + 1.0, p0.z() + 26.0, 225.0F, -28.0F,
					"skybreak_pylon_closeup");

			// 3. Standing inside the vast golden sunlit valley looking straight up into the colossal cloud opening & rays
			shoot(context, game, SkybreakLayout.SUN_CENTER_X, SkybreakLayout.GROUND_Y + 1.0, SkybreakLayout.SUN_CENTER_Z + 18.0,
					180.0F, -34.0F, "skybreak_inside_rays");
		}
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game,
			double x, double y, double z, float yaw, float pitch, String name) {
		game.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo(Skybreak.active(s), x, y, z, Set.of(), yaw, pitch, true);
		});
		context.waitTicks(12);
		game.getConnection().waitForChunksDownload();
		game.getConnection().waitForChunksRender();
		context.waitTicks(8);
		context.takeScreenshot(name);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
