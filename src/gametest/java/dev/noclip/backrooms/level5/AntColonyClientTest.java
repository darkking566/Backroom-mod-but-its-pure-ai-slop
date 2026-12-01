package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.level1.AntColonies;
import dev.noclip.backrooms.level1.Level1;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.antcolony.AntColony;
import net.minecraft.client.CameraType;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.EntitySpawnReason;

/**
 * Entity 89 on a bare platform, then in Levels 5 and 1: ignores you at three blocks, climbs on at one, bruises but cannot
 * kill, comes off when you crouch empty-handed, and can find a dark corner to spawn in.
 */
public final class AntColonyClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("difficulty normal");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("gamerule natural_health_regeneration false");
			server.runCommand("time set noon");
			server.runCommand("fill -16 199 -16 16 199 16 minecraft:smooth_stone");
			server.runCommand("gamemode survival @a");
			server.runCommand("tp @a 0.5 200 0.5 0 35");
			context.waitTicks(10);

			AntColony ants = server.computeOnServer(s -> {
				AntColony colony = Monsters.ANT_COLONY.create(s.overworld(), EntitySpawnReason.COMMAND);
				colony.snapTo(0.5, 200, 3.5, 0, 0);
				colony.setPersistenceRequired();
				s.overworld().addFreshEntity(colony);
				return colony;
			});
			context.waitTicks(40);
			server.runOnServer(s -> check(!ants.isClinging() && ants.distanceToSqr(0.5, 200, 3.5) < 0.5,
					"colony bothered a player three blocks away"));
			context.takeScreenshot("ant_colony_huddle");

			server.runCommand("tp @a 0.5 200 2.5 0 60");
			server.waitFor(s -> ants.isClinging(), 40);
			context.waitTicks(10);
			context.takeScreenshot("ant_colony_clinging_first_person");
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 -25");
			context.waitTicks(10);
			context.takeScreenshot("ant_colony_clinging_third_person");
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
			server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setHealth(6.0F));
			context.waitTicks(600);
			server.runOnServer(s -> {
				var player = s.getPlayerList().getPlayers().getFirst();
				check(ants.isClinging(), "colony let go on its own");
				check(player.getHealth() < 6.0F, "colony never bit");
				check(player.isAlive() && player.getHealth() >= 3.0F, "bites went past bruising: " + player.getHealth());
				check(ants.isAlive() && ants.position().distanceTo(player.position()) < 0.5, "colony did not stay on the player");
			});

			// Crouching with the flashlight still in hand does nothing; an empty hand brushes them off.
			server.runCommand("item replace entity @a weapon.mainhand with noclip_backrooms:flashlight");
			context.getInput().holdKey(options -> options.keyShift);
			context.waitTicks(60);
			server.runOnServer(s -> check(ants.isClinging(), "brushed off with something in hand"));
			server.runCommand("clear @a");
			server.waitFor(s -> !ants.isClinging(), 100);
			context.getInput().releaseKey(options -> options.keyShift);
			context.waitTicks(40);
			server.runOnServer(s -> check(!ants.isClinging(), "colony climbed straight back on after being brushed off"));

			// Level 5: somewhere nearby there is a dark corner for a natural colony.
			server.runCommand("kill @e[type=!minecraft:player]");
			server.runCommand("gamemode spectator @a");
			server.runOnServer(s -> {
				var level = Level5.open(s);
				s.getPlayerList().getPlayers().getFirst().teleportTo(level, 200.5, Level5ChunkGenerator.FLOOR_Y + 1, 200.5,
						java.util.Set.of(), 0, 30, true);
			});
			game.getConnection().waitForChunksDownload();
			context.waitTicks(40);
			server.runOnServer(s -> {
				var level = Level5.open(s);
				long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
				var spawned = Level5Monsters.trySpawnAnts(level, seed, s.getPlayerList().getPlayers().getFirst(), 400);
				check(spawned instanceof AntColony, "no dark corner found for a colony within 24 blocks");
			});

			// Level 1, which the page names: the same dark corners exist there.
			server.runOnServer(s -> {
				var level = Level1.open(s);
				s.getPlayerList().getPlayers().getFirst().teleportTo(level, 200.5, 33, 200.5,
						java.util.Set.of(), 0, 30, true);
			});
			game.getConnection().waitForChunksDownload();
			context.waitTicks(40);
			server.runOnServer(s -> check(AntColonies.trySpawnNear(Level1.open(s), s.getPlayerList().getPlayers().getFirst(), 4000) != null,
					"no dark corner found for a colony in Level 1"));
		}
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
