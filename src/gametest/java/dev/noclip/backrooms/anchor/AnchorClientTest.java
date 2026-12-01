package dev.noclip.backrooms.anchor;

import dev.noclip.backrooms.core.anchor.AnchorCores;
import dev.noclip.backrooms.core.anchor.AnchorPedestalBlock;
import dev.noclip.backrooms.core.ending.Endings;
import dev.noclip.backrooms.level0.Level0;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The reality anchor cores (core.anchor.AnchorCores): one lies deep in each of Levels 1, 2 and 0.1, worked out from
 * each level's generator when someone first comes in and set down when its chunk loads; taking one sets the level off;
 * all three through a green EXIT door in Level 0 close the rift and send everyone home for good.
 * Run alone with gradlew runClientGameTest -Plevels=anchor
 */
public final class AnchorClientTest implements FabricClientGameTest {
	private static final int STAND_Y = 33;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			// Not a newcomer: the first trip's cable and the wanderer belong to the story test.
			server.runOnServer(s -> s.getPlayerList().getPlayers().forEach(p -> {
				p.setAttached(dev.noclip.backrooms.core.story.FirstTrip.DONE, true);
				p.setAttached(dev.noclip.backrooms.core.story.Wanderer.LED, true);
			}));
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runCommand("time set noon");
			server.runCommand("gamemode creative @a");
			BlockPos garage = anchor(context, server, game, "1", "anchor_level1");
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				ServerLevel level = (ServerLevel) p.level();
				var state = level.getBlockState(garage);
				state.useWithoutItem(level, p, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(garage),
						net.minecraft.core.Direction.UP, garage, false));
				check(AnchorCores.carried(p) == 1, "taking Level 1's core gave nothing");
				check(AnchorCores.alarmed(p), "taking Level 1's core set nothing off");
				check(!level.getBlockState(garage).getValue(AnchorPedestalBlock.CORE), "Level 1's core is still on its pedestal");
			});
			context.waitTicks(5);
			context.takeScreenshot("anchor_alarm");
			server.runCommand("execute as @a run backrooms anchor calm");
			anchor(context, server, game, "2", "anchor_level2");
			BlockPos zenith = anchor(context, server, game, "0.1", "anchor_zenith");
			check(zenith.getY() == 1 && Math.abs(Math.hypot(zenith.getX(), zenith.getZ()) - 43) < 2,
					"Zenith Station's core is not on the ring round the middle: " + zenith.toShortString());
			// Home: all three through a green EXIT door in Level 0.
			server.runCommand("clear @a");
			server.runCommand("execute as @a run backrooms anchor give");
			server.runCommand("execute in noclip_backrooms:level_0 run tp @a 3.5 " + STAND_Y + " 3.5");
			server.waitFor(s -> Level0.is(player(s).level()), 400);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				ServerLevel level = (ServerLevel) p.level();
				BlockPos exit = p.blockPosition().east(2);
				level.setBlockAndUpdate(exit, net.minecraft.core.registries.BuiltInRegistries.BLOCK
						.getValue(net.minecraft.resources.Identifier.parse("noclip_backrooms:exit_door")).defaultBlockState());
				p.gameMode.useItemOn(p, level, net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
						new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(exit), net.minecraft.core.Direction.WEST, exit, false));
			});
			server.waitFor(s -> player(s).level().dimension() == net.minecraft.world.level.Level.OVERWORLD && Endings.isFree(player(s)), 200);
			check(server.computeOnServer(s -> AnchorCores.carried(player(s))) == 0, "the cores were not spent at the door");
			context.waitTicks(20);
			context.takeScreenshot("anchor_home");
		}
	}

	/**
	 * Into a level, waits until its anchor core has been worked out and set down, and stands beside it looking at it.
	 * Returns where the pedestal is.
	 */
	private static BlockPos anchor(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,
			TestSingleplayerContext game, String level, String shot) {
		server.runCommand("execute as @a run backrooms tp " + level);
		server.waitFor(s -> level.equals(dev.noclip.backrooms.core.floors.Floors.key(player(s).level())), 400);
		server.waitFor(s -> AnchorCores.spot((ServerLevel) player(s).level()) != null, 1200);
		BlockPos spot = server.computeOnServer(s -> AnchorCores.spot((ServerLevel) player(s).level()));
		server.runCommand(String.format(Locale.ROOT, "execute as @a at @s run tp @s %d %d %d", spot.getX(), spot.getY() + 2, spot.getZ()));
		server.waitFor(s -> ((ServerLevel) player(s).level()).getBlockState(spot).is(AnchorCores.PEDESTAL), 400);
		BlockPos stand = server.computeOnServer(s -> {
			ServerLevel l = (ServerLevel) player(s).level();
			for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
				BlockPos n = spot.relative(d, 2);
				if (l.getBlockState(n).isAir() && l.getBlockState(n.above()).isAir()) return n;
			}
			return spot.above();
		});
		server.runCommand(String.format(Locale.ROOT, "execute as @a at @s run tp @s %.1f %d %.1f facing %.1f %.1f %.1f", stand.getX() + 0.5, stand.getY(),
				stand.getZ() + 0.5, spot.getX() + 0.5, spot.getY() + 0.8, spot.getZ() + 0.5));
		game.getConnection().waitForChunksRender();
		context.waitTicks(20);
		context.takeScreenshot(shot);
		return spot;
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
