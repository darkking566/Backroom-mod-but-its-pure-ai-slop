package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.look.Look;
import dev.noclip.backrooms.level6.Level6;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * Level 7 B02: arrive through the exit key "7", stand inside the entrance house, step out of the door into the sea
 * without fall damage, climb back up the ladder, leave for Level 6 and see the empty Level 7 deleted.
 * B05: depth band shots, light shafts, surface haze, and the skin deposit building outdoors and washing off at sea.
 */
public final class Level7ClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");

			// Arrive the way Level 6's ocean door sends people: LevelExits "7".
			server.runOnServer(s -> LevelExits.use(player(s), "7"));
			server.waitFor(s -> Level7.is(player(s).level()), 100);
			game.getConnection().waitForChunksDownload();
			game.getConnection().waitForChunksRender();
			context.waitTicks(20);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				int c = Level7Layout.HOUSE_CENTER;
				if (p.getBlockX() != c || p.getBlockZ() != c || p.getBlockY() != Level7Layout.SLAB_Y + 1) {
					throw new IllegalStateException("Expected to arrive inside the entrance house, got " + p.blockPosition());
				}
				if (!p.onGround()) throw new IllegalStateException("Arrived standing on nothing at " + p.blockPosition());
			});

			// Inside the house looking at the door, then out over the porch hole looking down at the sea.
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, Level7Layout.SLAB_Y + 1, Level7Layout.HOUSE_MIN + 1.5, 0, 10, "l7_b02_house_door");
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, Level7Layout.SLAB_Y + 1.5, Level7Layout.DOOR_Z - 0.5, 0, 70, "l7_b02_porch_down");
			shoot(context, game, Level7Layout.HOUSE_CENTER + 45.5, Level7Layout.SURFACE_Y + 14, Level7Layout.HOUSE_CENTER + 45.5, 135, 18, "l7_b02_sea_overview");
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, Level7Layout.SURFACE_Y + 12, Level7Layout.HOUSE_CENTER + 44.5, 180, 40, "l7_b02_shelf_edge");
			// B03: underwater lit audit sees through the water; the play shot stays murky.
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, 104, Level7Layout.HOUSE_CENTER + 52.5, 180, 15, "l7_b03_underwater_cliff");

			// B05: the four bands seen from the open water off the shelf, looking back at the cliff; each darker and closer.
			// The cliff foot is at most 36 blocks out; 8 more puts it at daylight-fog distance (the deep bands hide it).
			double off = Level7Layout.HOUSE_CENTER + 44.5;
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, 112, off, 180, 5, "l7_b05_band_daylight");
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, 75, off, 180, 5, "l7_b05_band_twilight");
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, 40, off, 180, 5, "l7_b05_band_midnight");
			int[] floor = new int[1];
			server.runOnServer(s -> floor[0] = Level7.active(s).getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,
					Level7Layout.HOUSE_CENTER, (int) off));
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, Math.min(Level7Layout.MIDNIGHT_MIN_Y - 1.5, floor[0] + 2.5), off, 180, 20,
					"l7_b05_band_abyss");
			// light shafts falling through the porch hole, and the bone haze and foam around the post on the surface
			shoot(context, game, Level7Layout.DOOR_X + 0.5, 125.2, Level7Layout.POST_Z + 3.5, 180, -12, "l7_b05_light_shafts");
			shoot(context, game, Level7Layout.DOOR_X + 4.5, Level7Layout.SURFACE_Y + 3, Level7Layout.POST_Z + 6.5, 145, 28, "l7_b05_surface_haze");

			// B05: standing outdoors on the slab, bone dust settles on the skin; the sea washes it off; the grit shows.
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				p.setAttached(Level7Events.SKIN_DEPOSIT, 0);
				p.teleportTo(Level7.active(s), Level7Layout.HOUSE_CENTER + 10.5, Level7Layout.SLAB_Y + 1, Level7Layout.HOUSE_CENTER + 0.5,
						Set.of(), 90, 0, true);
			});
			context.waitTicks(70);
			server.runOnServer(s -> {
				int d = Level7Events.deposit(player(s));
				if (d < 2) throw new IllegalStateException("No bone dust settled after 3 s outdoors: " + d);
				player(s).setAttached(Level7Events.SKIN_DEPOSIT, 85);
			});
			context.waitTicks(10);
			context.takeScreenshot("l7_b05_skin_grit");
			server.runOnServer(s -> player(s).teleportTo(Level7.active(s), Level7Layout.HOUSE_CENTER + 0.5, 110, Level7Layout.HOUSE_CENTER + 52.5,
					Set.of(), 180, 0, true));
			context.waitTicks(50);
			server.runOnServer(s -> {
				int d = Level7Events.deposit(player(s));
				if (d > 80) throw new IllegalStateException("The sea did not wash the bone dust off: " + d);
			});

			// Step out of the door in survival: fall 5 blocks into the water, no damage.
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				p.setHealth(p.getMaxHealth());
				p.teleportTo(Level7.active(s), Level7Layout.DOOR_X + 0.5, Level7Layout.SLAB_Y + 1, Level7Layout.PORCH_MIN_Z + 0.5,
						Set.of(), 0, 0, true);
			});
			server.waitFor(s -> player(s).isInWater(), 60);
			context.waitTicks(20);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				if (p.getHealth() < p.getMaxHealth()) throw new IllegalStateException("Falling into the sea hurt: " + p.getHealth());
			});

			// The ladder in the porch hole leads back up to the house floor.
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				for (int y = Level7Layout.SEA_TOP; y <= Level7Layout.SLAB_Y; y++) {
					var pos = new net.minecraft.core.BlockPos(Level7Layout.DOOR_X, y, Level7Layout.LADDER_Z);
					if (!l7.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.LADDER)) {
						throw new IllegalStateException("No ladder back up at " + pos);
					}
				}
			});

			// Leave for Level 6; the empty Level 7 is deleted after its idle time.
			server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
			server.runOnServer(s -> LevelExits.use(player(s), "6"));
			server.waitFor(s -> Level6.is(player(s).level()), 120);
			server.waitFor(s -> Level7.active(s) == null, 400);
		} finally {
			context.runOnClient(c -> Look.setLitAuditMode(false));
		}
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game,
			double x, double y, double z, float yaw, float pitch, String name) {
		var server = game.getServer();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SPECTATOR);
			p.teleportTo(Level7.active(s), x, y, z, Set.of(), yaw, pitch, true);
		});
		game.getConnection().waitForChunksDownload();
		game.getConnection().waitForChunksRender();
		context.waitTicks(6);
		context.runOnClient(c -> Look.setLitAuditMode(true));
		server.runCommand("effect give @a minecraft:night_vision 10 0 true");
		context.waitTicks(6);
		context.takeScreenshot(name + "_lit_audit");
		context.runOnClient(c -> Look.setLitAuditMode(false));
		server.runCommand("effect clear @a minecraft:night_vision");
		context.waitTicks(6);
		context.takeScreenshot(name + "_play");
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
