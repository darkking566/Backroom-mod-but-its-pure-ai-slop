package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.ExitSigns;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.level7.Level7;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Level 8 B02: the exit key "8" (what Level 6's deep rift and Level 7's seamount crevice call) surfaces you in the
 * entrance pool facing the M.E.G. welcome sign; you can climb ashore; leaving deletes the empty level.
 */
public final class Level8ClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");

			server.runOnServer(s -> {
				if (!LevelExits.isOpen("8")) throw new IllegalStateException("Exit key 8 is not open");
				// Idle underwater while the chunks download: a lagging server catching up drowned the player (twice in five runs).
				player(s).setInvulnerable(true);
				LevelExits.use(player(s), "8");
			});
			server.waitFor(s -> Level8.is(player(s).level()), 100);
			game.getConnection().waitForChunksDownload();
			game.getConnection().waitForChunksRender();
			context.waitTicks(10);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				if (!p.isInWater()) throw new IllegalStateException("Arrived out of the water at " + p.position());
				if (Math.hypot(p.getX() - Level8Layout.POOL_X - 0.5, p.getZ() - Level8Layout.POOL_Z - 0.5) > 3) {
					throw new IllegalStateException("Arrived away from the pool's middle at " + p.position());
				}
				// They sink a little at first; what matters is open air right over the water to come up into.
				var surface = new net.minecraft.core.BlockPos(p.getBlockX(), Level8Layout.POOL_TOP + 1, p.getBlockZ());
				if (!p.level().getBlockState(surface).isAir() || !p.level().getBlockState(surface.above()).isAir()) {
					throw new IllegalStateException("No air over the pool at " + surface);
				}
			});

			// The welcome sign's words are written once the chunk's entities are in (ExitSigns runs once a second).
			server.waitFor(s -> !Level8.active(s).getEntitiesOfClass(Display.TextDisplay.class,
					new AABB(Level8Layout.POOL_X - 3, Level8Layout.SIGN_Y - 2, Level8Layout.SIGN_Z - 2,
							Level8Layout.POOL_X + 4, Level8Layout.SIGN_Y + 4, Level8Layout.SIGN_Z + 3),
					e -> e.entityTags().contains(ExitSigns.TAG)).isEmpty(), 200);

			shoot(context, game, Level8Layout.POOL_X + 0.5, Level8Layout.POOL_TOP + 0.4, Level8Layout.POOL_Z + 0.5,
					Level8Layout.ARRIVAL_YAW, 0, "l8_b02_arrival");
			shoot(context, game, Level8Layout.POOL_X + 0.5, Level8Layout.POOL_TOP + 7, Level8Layout.POOL_Z + 14.5, 180, 25,
					"l8_b02_cavern");

			// Swim north in survival until standing dry on the shore.
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				p.setInvulnerable(false);
				p.setAirSupply(p.getMaxAirSupply());
				double[] at = Level8Layout.arrival();
				p.teleportTo(Level8.active(s), at[0], at[1], at[2], Set.of(), Level8Layout.ARRIVAL_YAW, 0, true);
			});
			for (int i = 0; i < 160; i++) {
				context.waitTicks(1);
				boolean[] done = {false};
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					if (p.onGround() && !p.isInWater() && p.getY() >= Level8Layout.POOL_TOP + 1) {
						done[0] = true;
						return;
					}
					double up = p.isInWater() || p.horizontalCollision ? 0.42 : p.getDeltaMovement().y;
					p.setDeltaMovement(new Vec3(0, up, -0.2));
					p.hurtMarked = true;
				});
				if (done[0]) break;
			}
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				if (p.isInWater() || p.getY() < Level8Layout.POOL_TOP + 1) {
					throw new IllegalStateException("Could not climb ashore, stuck at " + p.position());
				}
			});

			// Back the way most people come (Level 7); the empty Level 8 is deleted after its idle time.
			server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
			server.runOnServer(s -> LevelExits.use(player(s), "7"));
			server.waitFor(s -> Level7.is(player(s).level()), 120);
			server.waitFor(s -> Level8.active(s) == null, 400);
		}
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game,
			double x, double y, double z, float yaw, float pitch, String name) {
		var server = game.getServer();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SPECTATOR);
			p.teleportTo(Level8.active(s), x, y, z, Set.of(), yaw, pitch, true);
		});
		game.getConnection().waitForChunksDownload();
		game.getConnection().waitForChunksRender();
		context.waitTicks(6);
		server.runCommand("effect give @a minecraft:night_vision 10 0 true");
		context.waitTicks(6);
		context.takeScreenshot(name + "_lit_audit");
		server.runCommand("effect clear @a minecraft:night_vision");
		context.waitTicks(6);
		context.takeScreenshot(name + "_play");
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
