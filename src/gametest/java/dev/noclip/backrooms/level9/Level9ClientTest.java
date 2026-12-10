package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.level7.Level7;
import dev.noclip.backrooms.level8.Level8;
import dev.noclip.backrooms.level9.Level9Layout.Band;
import dev.noclip.backrooms.level9.Level9Layout.Landing;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * Level 9 B02: the three exits already leading to "9" each land somewhere of their own (Level 7's ring door on a porch,
 * Level 8's crack on a street, Level 8's road end at a cave mouth in the woods); leaving deletes the empty level.
 */
public final class Level9ClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runOnServer(s -> {
				if (!LevelExits.isOpen("9")) throw new IllegalStateException("Exit key 9 is not open");
				player(s).setInvulnerable(true);
				player(s).setGameMode(GameType.CREATIVE);
			});

			// Level 7's ring door -> a porch.
			go(context, game, "7", s -> Level7.is(player(s).level()));
			go(context, game, "9", s -> Level9.is(player(s).level()));
			server.runOnServer(s -> expect(s, Landing.PORCH, Band.LOTS));
			shoot(context, game, "l9_b02_porch");

			// Level 8's crack: stood on its suspicious gravel -> a street.
			go(context, game, "8", s -> Level8.is(player(s).level()));
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.level().setBlockAndUpdate(p.blockPosition().below(), Blocks.SUSPICIOUS_GRAVEL.defaultBlockState());
			});
			go(context, game, "9", s -> Level9.is(player(s).level()));
			server.runOnServer(s -> expect(s, Landing.STREET, Band.ROAD));
			shoot(context, game, "l9_b02_street");
			lamps(context, game);

			// Level 8's road end (plain cave floor) -> a cave mouth in the forest.
			go(context, game, "8", s -> Level8.is(player(s).level()));
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.level().setBlockAndUpdate(p.blockPosition().below(), Blocks.STONE.defaultBlockState());
			});
			go(context, game, "9", s -> Level9.is(player(s).level()));
			server.runOnServer(s -> expect(s, Landing.CAVE, Band.FOREST));
			shoot(context, game, "l9_b02_cave");

			// Back out; the empty Level 9 is deleted after its idle time.
			server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
			go(context, game, "8", s -> Level8.is(player(s).level()));
			server.waitFor(s -> Level9.active(s) == null, 400);
		}
	}

	/**
	 * B03/B04: the nearest steady lamp up the street is a lit sodium lamp throwing light on the road; the zone reaches the
	 * client; a minute outside in survival chills.
	 */
	private static void lamps(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		BlockPos[] head = new BlockPos[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = (ServerLevel) p.level();
			long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
			for (int r = 0; r < 200 && head[0] == null; r++) {
				for (int dx = -r; dx <= r && head[0] == null; dx++) {
					for (int dz = -r; dz <= r && head[0] == null; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
						var c = Level9ChunkGenerator.column(seed, p.getBlockX() + dx, p.getBlockZ() + dz);
						if (Level9Streets.lampAt(c) && Level9Streets.mode(seed, c.x(), c.z()) == Level9Streets.LampMode.STEADY) {
							head[0] = new BlockPos(c.x(), c.ground() + Level9Streets.POST + 1, c.z());
						}
					}
				}
			}
			if (head[0] == null) throw new IllegalStateException("No steady lamp near " + p.position());
			level.getChunk(head[0]);
			var state = level.getBlockState(head[0]);
			if (!state.is(Level9Blocks.SODIUM_LAMP) || !state.getValue(Level9LampBlock.LIT)) {
				throw new IllegalStateException("Expected a lit sodium lamp at " + head[0] + ", found " + state);
			}
			var facing = state.getValue(Level9LampBlock.FACING);
			BlockPos road = head[0].relative(facing, 2).below(Level9Streets.POST);
			p.teleportTo(level, road.getX() + 0.5 + facing.getStepX() * 6, road.getY(), road.getZ() + 0.5 + facing.getStepZ() * 6,
					java.util.Set.of(), facing.getOpposite().toYRot(), -10, true);
		});
		game.getConnection().waitForChunksDownload();
		context.waitTicks(40);
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			BlockPos below = head[0].below(Level9Streets.POST);
			int light = level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, below.relative(level.getBlockState(head[0]).getValue(Level9LampBlock.FACING)));
			if (light < 8) throw new IllegalStateException("The lamp at " + head[0] + " lights the ground under it only to " + light);
		});
		shoot(context, game, "l9_b03_lamp");
		int zone = context.computeOnClient(c -> c.player.getAttachedOrElse(Level9Events.ZONE, -1));
		if (zone != 0) throw new IllegalStateException("The street's zone did not reach the client: " + zone);
		server.runOnServer(s -> {
			player(s).setGameMode(GameType.SURVIVAL);
			dev.noclip.backrooms.core.Cold.set(player(s), 0);
		});
		context.waitTicks(100);
		server.runOnServer(s -> {
			double cold = dev.noclip.backrooms.core.Cold.get(player(s));
			player(s).setGameMode(GameType.CREATIVE);
			if (cold <= 0.1) throw new IllegalStateException("Five seconds outside did not chill: " + cold);
		});
	}

	private static void go(ClientGameTestContext context, TestSingleplayerContext game, String key,
			java.util.function.Predicate<MinecraftServer> arrived) {
		game.getServer().runOnServer(s -> LevelExits.use(player(s), key));
		game.getServer().waitFor(arrived, 200);
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
	}

	private static void expect(MinecraftServer s, Landing kind, Band band) {
		ServerPlayer p = player(s);
		ServerLevel level = (ServerLevel) p.level();
		if (Level9Travel.last(p) != kind) throw new IllegalStateException("Expected a " + kind + " landing, got " + Level9Travel.last(p));
		long seed = Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
		Band at = Level9Layout.band(Level9Layout.street(seed, p.getBlockX(), p.getBlockZ()));
		if (at != band) throw new IllegalStateException(kind + " landing in " + at + " at " + p.position());
		BlockPos feet = p.blockPosition();
		if (!level.getBlockState(feet).isAir() || !level.getBlockState(feet.above()).isAir() || level.getBlockState(feet.below()).isAir()) {
			throw new IllegalStateException(kind + " landing not standing on ground at " + p.position());
		}
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game, String name) {
		game.getConnection().waitForChunksRender();
		context.waitTicks(6);
		game.getServer().runCommand("effect give @a minecraft:night_vision 10 0 true");
		context.waitTicks(6);
		context.takeScreenshot(name + "_lit_audit");
		game.getServer().runCommand("effect clear @a minecraft:night_vision");
		context.waitTicks(6);
		context.takeScreenshot(name + "_play");
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
