package dev.noclip.backrooms.atlas;

import dev.noclip.backrooms.core.look.LevelAtlas;
import dev.noclip.backrooms.level0.Level0;
import dev.noclip.backrooms.level1.Level1;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * The "load only this level's block textures" experiment (core.look.LevelAtlas): how long a block-atlas-only restitch
 * takes next to a whole F3+T reload, how big the atlas gets, and screenshots of Level 0 and Level 1 drawn from an
 * atlas holding only their own textures. Run alone with gradlew runClientGameTest -Plevels=atlas (add -Pshaders for Iris).
 */
public final class LevelAtlasClientTest implements FabricClientGameTest {
	private static final Identifier LEVEL0_SPRITE = Identifier.fromNamespaceAndPath("noclip_backrooms", "block/level0/carpet");
	private static final Identifier LEVEL1_SPRITE = Identifier.fromNamespaceAndPath("noclip_backrooms", "block/level1/attic_hatch");
	private static final int TIMEOUT_TICKS = 20 * 120;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runCommand("gamemode spectator @a");
			server.runCommand("execute as @a in noclip_backrooms:level_0 run tp @s 3.5 33 3.5 0 5");
			server.waitFor(s -> player(s).level().dimension() == Level0.LEVEL_0, 200);
			game.getConnection().waitForChunksRender();
			context.waitTicks(10);
			report(context, "all levels (start)", -1);
			context.takeScreenshot("atlas_level0_all");

			long full = time(context, () -> context.computeOnClient(Minecraft::reloadResourcePacks));
			game.getConnection().waitForChunksRender();
			report(context, "all levels (whole F3+T reload)", full);

			restitch(context, game, "level0", "atlas_level0_only");
			check(present(context, LEVEL0_SPRITE) && !present(context, LEVEL1_SPRITE), "the Level 0 atlas should hold Level 0's textures and not Level 1's");

			server.runCommand("execute as @a in noclip_backrooms:level_1 run tp @s 32.5 33 41.5 0 10");
			server.waitFor(s -> player(s).level().dimension() == Level1.LEVEL_1, 200);
			restitch(context, game, "level1", "atlas_level1_only");
			check(present(context, LEVEL1_SPRITE) && !present(context, LEVEL0_SPRITE), "the Level 1 atlas should hold Level 1's textures and not Level 0's");

			restitch(context, game, null, "atlas_level1_all");
			check(present(context, LEVEL0_SPRITE) && present(context, LEVEL1_SPRITE), "putting every level back lost a texture");
		}
	}

	private static void restitch(ClientGameTestContext context, TestSingleplayerContext game, @Nullable String level, String shot) {
		context.runOnClient(client -> LevelAtlas.resetCounts());
		CompletableFuture<Long> done = context.computeOnClient(client -> LevelAtlas.restitch(client, level));
		context.waitFor(client -> done.isDone(), TIMEOUT_TICKS);
		long ms = done.join();
		game.getConnection().waitForChunksRender();
		context.waitTicks(10);
		report(context, level == null ? "all levels" : level + " only", ms);
		context.takeScreenshot(shot);
	}

	private static long time(ClientGameTestContext context, java.util.function.Supplier<CompletableFuture<?>> start) {
		long t0 = System.nanoTime();
		CompletableFuture<?> done = start.get();
		context.waitFor(client -> done.isDone() && client.gui.overlay() == null, TIMEOUT_TICKS);
		return (System.nanoTime() - t0) / 1_000_000L;
	}

	private static void report(ClientGameTestContext context, String what, long ms) {
		String size = context.computeOnClient(client -> {
			TextureAtlas atlas = client.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
			return atlas.getTexture().getWidth(0) + "x" + atlas.getTexture().getHeight(0) + " (GPU max " + atlas.maxSupportedTextureSize() + ")";
		});
		System.out.printf("[LevelAtlas] %s: %s ms, block atlas %s, sprites kept %d dropped %d%n", what, ms < 0 ? "-" : ms, size,
				LevelAtlas.kept(), LevelAtlas.dropped());
	}

	private static boolean present(ClientGameTestContext context, Identifier sprite) {
		return context.computeOnClient(client -> {
			TextureAtlas atlas = client.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
			return atlas.getSprite(sprite) != atlas.missingSprite();
		});
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}
}
