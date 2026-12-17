package dev.noclip.backrooms.level12;

import dev.noclip.backrooms.core.LevelExits;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * Level 12 (docs/5-樓層/019-Level12-矩陣.md), B02: in from Level 11 (both of its ways call the exit key "12"), standing
 * beside the chair facing the door, the room as planned; out through the open corner into the white; the level closes
 * once everyone has left.
 */
public final class Level12ClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runOnServer(s -> {
				if (!LevelExits.isOpen("12")) throw new IllegalStateException("Exit key 12 is not open");
				player(s).setInvulnerable(true);
				player(s).setGameMode(GameType.CREATIVE);
			});
			go(context, game, "11", s -> dev.noclip.backrooms.core.BackroomsDimensions.is(player(s).level(), "11"));
			go(context, game, "12", s -> Level12.is(player(s).level()));
			server.runOnServer(Level12ClientTest::expectRoom);
			shoot(context, game, "l12_b02_arrival");

			// the open corner, looking out into the white
			server.runOnServer(s -> player(s).teleportTo((ServerLevel) player(s).level(), 1.5, Level12ChunkGenerator.FLOOR + 1, -1.5,
					Set.of(), -135, 5, true));
			shoot(context, game, "l12_b02_corner");
			server.runOnServer(s -> player(s).teleportTo((ServerLevel) player(s).level(), 40.5, Level12ChunkGenerator.FLOOR + 1, -40.5,
					Set.of(), 45, 5, true));
			shoot(context, game, "l12_b02_white_back");

			server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
			server.runOnServer(s -> LevelExits.fallInto(player(s), "0"));
			server.waitFor(s -> Level12.active(s) == null, 600);
		}
	}

	/** Beside the chair, facing the door, on the floor, and every block of the room and around it as planned. */
	private static void expectRoom(MinecraftServer s) {
		ServerPlayer p = player(s);
		ServerLevel level = (ServerLevel) p.level();
		if (Math.abs(p.getX() - Level12Travel.X) > 0.01 || Math.abs(p.getZ() - Level12Travel.Z) > 0.01
				|| p.getY() != Level12ChunkGenerator.FLOOR + 1) {
			throw new IllegalStateException("Arrived away from the chair: " + p.position());
		}
		for (int x = -24; x <= 24; x++) {
			for (int z = -24; z <= 24; z++) {
				for (int y = Level12ChunkGenerator.FLOOR - 2; y <= Level12ChunkGenerator.CEILING + 1; y++) {
					var want = Level12ChunkGenerator.blockAt(x, y, z);
					var got = level.getBlockState(new BlockPos(x, y, z));
					if (got.getBlock() != want.getBlock()) {
						throw new IllegalStateException("At " + x + "," + y + "," + z + " the world has " + got + ", the plan " + want);
					}
				}
			}
		}
	}

	static void go(ClientGameTestContext context, TestSingleplayerContext game, String key,
			java.util.function.Predicate<MinecraftServer> arrived) {
		game.getServer().runOnServer(s -> LevelExits.use(player(s), key));
		game.getServer().waitFor(arrived, 200);
		game.getConnection().waitForChunksRender();
		context.waitTicks(10);
	}

	static void shoot(ClientGameTestContext context, TestSingleplayerContext game, String name) {
		game.getConnection().waitForChunksRender();
		context.waitTicks(10);
		context.takeScreenshot(name);
	}

	static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
