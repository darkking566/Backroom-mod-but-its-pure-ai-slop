package dev.noclip.backrooms.org;

import dev.noclip.backrooms.core.org.Orgs;
import dev.noclip.backrooms.headquarters.Headquarters;
import dev.noclip.backrooms.org.meg.MegBlocks;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/**
 * Every organization's headquarters but M.E.G.'s (OrgCompounds), in a real game: being sent there lands you in front of
 * its hall, one of its people is behind the counter, the transport pad is there, the hall cannot be broken but the open
 * ground can be built on; the Black Knights have none. A screenshot of each from where newcomers arrive, and one inside.
 * Run alone with gradlew runClientGameTest -Plevels=org
 */
public final class OrgCompoundsClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			server.runOnServer(s -> s.getPlayerList().getPlayers().forEach(p -> {
				p.setAttached(dev.noclip.backrooms.core.story.FirstTrip.DONE, true);
				p.setAttached(dev.noclip.backrooms.core.story.Wanderer.LED, true);
			}));
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode survival @a");
			server.runCommand("effect give @a resistance infinite 4 true");
			server.runCommand("effect give @a night_vision infinite 0 true");
			server.runCommand("time set 6000");
			context.runOnClient(client -> { if (!client.gui.hud.isHidden()) client.gui.hud.toggle(); });

			check(!server.computeOnServer(s -> Headquarters.send(player(s), "black_knights")), "the Black Knights have a headquarters");

			List<String> failures = new ArrayList<>();
			for (String org : OrgCompounds.STYLES.keySet()) {
				check(server.computeOnServer(s -> Headquarters.send(player(s), org)), org + ": could not be sent there");
				server.waitFor(s -> Headquarters.is(player(s).level()) && org.equals(Headquarters.orgAt(player(s).getBlockX(), player(s).getBlockZ())), 200);
				game.getConnection().waitForChunksRender();
				BlockPos desk = OrgCompounds.deskOf(org);
				// Its person turns up once the chunk's entities are in.
				boolean met = false;
				for (int i = 0; i < 15 && !met; i++) {
					context.waitTicks(20);
					met = server.computeOnServer(s -> !level(s).getEntities((Entity) null, new AABB(desk).inflate(8),
							e -> org.equals(Orgs.orgOf(e))).isEmpty());
				}
				if (!met) failures.add(org + ": nobody behind the counter");
				int people = server.computeOnServer(s -> level(s).getEntities((Entity) null, new AABB(desk).inflate(24),
						e -> org.equals(Orgs.orgOf(e))).size());
				if (people > 1) failures.add(org + ": " + people + " of its people, not one");
				boolean pad = server.computeOnServer(s -> {
					for (BlockPos p : BlockPos.betweenClosed(desk.offset(-16, -2, -16), desk.offset(16, 2, 24))) {
						if (level(s).getBlockState(p).is(MegBlocks.TRANSPORT_PAD)) return true;
					}
					return false;
				});
				if (!pad) failures.add(org + ": no transport pad");
				// The hall is the organization's; the ground out by the arrival is anyone's.
				BlockPos wallish = desk.offset(0, 0, -2);
				if (OrgCompounds.STYLES.get(org).feature() != OrgCompounds.Feature.CAMP && !Headquarters.fixed(wallish)) {
					failures.add(org + ": the hall can be broken at " + wallish);
				}
				// Beds to settle in (2026-12-01).
				boolean beds = server.computeOnServer(s -> {
					int n = 0;
					for (BlockPos p : BlockPos.betweenClosed(desk.offset(-16, -2, -16), desk.offset(16, 2, 30))) {
						if (level(s).getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.BedBlock) n++;
					}
					return n >= 2;
				});
				if (!beds) failures.add(org + ": no bed to settle in");
				BlockPos open = Headquarters.zoneOf(org).offset(40, OrgCompounds.GROUND + 1, 40);
				if (Headquarters.fixed(open)) failures.add(org + ": the open ground is not free to build on");
				context.waitTicks(20);
				context.takeScreenshot("org_" + org);
				// And from inside, by the pad, looking at the counter.
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					BlockPos at = Headquarters.zoneOf(org).offset(0, OrgCompounds.GROUND + 1, 5);
					p.teleportTo(level(s), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 180, 10, true);
				});
				game.getConnection().waitForChunksRender();
				context.waitTicks(20);
				context.takeScreenshot("org_" + org + "_inside");
			}
			check(failures.isEmpty(), String.join("; ", failures));
			// Settling: right-click a bed in B.N.T.G.'s hall; dying in the Backrooms then wakes you there (2026-12-01).
			server.runOnServer(s -> {
				BlockPos bed = Headquarters.zoneOf("bntg").offset(4, OrgCompounds.GROUND + 1, OrgCompounds.STYLES.get("bntg").halfDepth() - 1);
				player(s).teleportTo(level(s), bed.getX() + 0.5, bed.getY(), bed.getZ() - 1.5, java.util.Set.of(), 0, 30, true);
			});
			game.getConnection().waitForChunksRender();
			context.waitTicks(10);
			context.getInput().pressMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT);
			context.waitTicks(10);
			check("bntg".equals(server.computeOnServer(s -> player(s).getAttached(dev.noclip.backrooms.core.trip.Trips.HOME_ORG))),
					"the bed did not settle the player with B.N.T.G.");
			server.runOnServer(s -> dev.noclip.backrooms.core.LevelExits.fallInto(player(s), "0"));
			server.waitFor(s -> dev.noclip.backrooms.level0.Level0.is(player(s).level()), 400);
			context.waitTicks(40);
			server.runCommand("kill @a");
			context.waitFor(client -> client.player != null && client.player.isDeadOrDying());
			context.runOnClient(client -> client.player.respawn());
			server.waitFor(s -> player(s).isAlive() && Headquarters.is(player(s).level()), 400);
			check("bntg".equals(server.computeOnServer(s -> Headquarters.orgAt(player(s).getBlockX(), player(s).getBlockZ()))),
					"dying in Level 0 did not wake the player at B.N.T.G.'s headquarters");
		}
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static ServerLevel level(MinecraftServer server) {
		return Headquarters.level(server);
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}
}
