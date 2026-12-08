package dev.noclip.backrooms.secretary;

import dev.noclip.backrooms.core.look.Look;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.shadowsecretary.ShadowSecretary;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Shadow Secretary affection: forces each one (head pat, cheek touch, gift, hug from behind, held and carried)
 * on a flat floor and screenshots it in third person, so the reach of the posed clips can be judged.
 * gradlew runClientGameTest -Plevels=secretary
 */
public final class ShadowSecretaryClientTest implements FabricClientGameTest {
	private static final int Y = 100;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			TestServerContext server = game.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamemode survival @a");
			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				for (int x = -16; x <= 16; x++) {
					for (int z = -16; z <= 16; z++) {
						level.setBlock(new BlockPos(x, Y - 1, z), Blocks.SMOOTH_QUARTZ.defaultBlockState(), Block.UPDATE_ALL);
						for (int y = Y; y < Y + 6; y++) {
							level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
						}
					}
				}
			});
			place(server, 0.5, 0.2, 180.0F);
			game.getConnection().waitForChunksDownload();
			context.runOnClient(client -> Look.setEnabled(false));
			int id = server.computeOnServer(s -> {
				ShadowSecretary m = Monsters.SHADOW_SECRETARY.create(s.overworld(), EntitySpawnReason.COMMAND);
				m.snapTo(0.5, Y, -1.5, 0.0F, 0.0F);
				s.overworld().addFreshEntity(m);
				calm(m);
				return m.getId();
			});
			context.waitTicks(20);

			// head pat: player faces her; shot from behind the player and from the side
			start(server, id, "startTouch", ShadowSecretary.INTERACT_PAT);
			context.waitTicks(20);
			camera(context, CameraType.THIRD_PERSON_BACK);
			context.waitTicks(22);
			context.takeScreenshot("secretary_pat_back");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ -90 -5");
			context.waitTicks(4);
			context.takeScreenshot("secretary_pat_side");
			check(server.computeOnServer(s -> player(s).hasEffect(MobEffects.REGENERATION)), "the head pat gave no regeneration");
			check(server.computeOnServer(s -> state(s, id)) == ShadowSecretary.INTERACT_PAT, "the head pat ended early");
			double patDist = server.computeOnServer(s -> Math.sqrt(flatDist(s, id)));
			check(Math.abs(patDist - ShadowSecretary.PAT_DISTANCE) < 0.2, "she patted from " + patDist + " instead of " + ShadowSecretary.PAT_DISTANCE);
			waitIdle(context, server, id);

			// cheek touch
			place(server, 0.5, 0.2, 180.0F);
			start(server, id, "startTouch", ShadowSecretary.INTERACT_CHEEK);
			context.waitTicks(58);
			context.takeScreenshot("secretary_cheek_back");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ -90 -5");
			context.waitTicks(4);
			context.takeScreenshot("secretary_cheek_side");
			double cheekDist = server.computeOnServer(s -> Math.sqrt(flatDist(s, id)));
			check(Math.abs(cheekDist - ShadowSecretary.CHEEK_DISTANCE) < 0.2, "she touched from " + cheekDist);
			waitIdle(context, server, id);

			// gift: she offers from a distance, hands it over once the player comes within 2 blocks
			place(server, 0.5, 2.5, 180.0F);
			server.runOnServer(s -> player(s).getInventory().clearContent());
			start(server, id, "startGift", 0);
			context.waitTicks(56);
			context.takeScreenshot("secretary_gift_offer");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ -110 5");
			context.waitTicks(4);
			context.takeScreenshot("secretary_gift_offer_side");
			check(server.computeOnServer(s -> player(s).getInventory().isEmpty()), "the gift came before the player walked up");
			place(server, 0.5, 0.0, 180.0F);
			context.waitTicks(5);
			String got = server.computeOnServer(s -> {
				var inv = player(s).getInventory();
				for (int i = 0; i < inv.getContainerSize(); i++) {
					if (!inv.getItem(i).isEmpty()) return BuiltInRegistries.ITEM.getKey(inv.getItem(i).getItem()).toString();
				}
				return "";
			});
			check(!got.isEmpty(), "the gift was not handed over");
			check(!server.computeOnServer(s -> (Boolean) call(s, id, "startGift", 0)), "a second gift came without the 8 minute cooldown");
			waitIdle(context, server, id);

			// hug from behind: the player stands still, she comes round on her own
			place(server, 0.5, 3.5, 180.0F);
			server.runOnServer(s -> {
				ShadowSecretary m = mob(s, id);
				set(m, "hugCooldown", 0);
				set(m, "interactionCooldown", 100000);
			});
			int waited = 0;
			while (server.computeOnServer(s -> state(s, id)) != ShadowSecretary.INTERACT_HUG && waited < 20 * 20) {
				context.waitTicks(10);
				waited += 10;
			}
			check(server.computeOnServer(s -> state(s, id)) == ShadowSecretary.INTERACT_HUG,
					"no hug after 20 s of standing still: " + server.computeOnServer(s -> diag(s, id)));
			context.waitTicks(30);
			camera(context, CameraType.THIRD_PERSON_FRONT);
			context.waitTicks(4);
			context.takeScreenshot("secretary_hug_front");
			camera(context, CameraType.THIRD_PERSON_BACK);
			context.waitTicks(4);
			context.takeScreenshot("secretary_hug_back");
			check(server.computeOnServer(s -> state(s, id)) == ShadowSecretary.INTERACT_HUG, "the hug broke while the player stood still");
			double hugDist = server.computeOnServer(s -> Math.sqrt(flatDist(s, id)));
			check(Math.abs(hugDist - ShadowSecretary.HUG_DISTANCE) < 0.2, "she hugged from " + hugDist);
			server.runCommand("execute as @a at @s run tp @s ~0.6 ~ ~ ~ ~");
			context.waitTicks(5);
			check(server.computeOnServer(s -> state(s, id)) != ShadowSecretary.INTERACT_HUG, "she kept hugging after the player moved");
			context.waitTicks(10);
			context.takeScreenshot("secretary_hug_let_go");
			server.runOnServer(s -> set(mob(s, id), "interactionCooldown", 100000));
			waitIdle(context, server, id);

			// held: pat on the back; then carried a few steps
			place(server, 0.5, 0.0, 180.0F);
			server.runOnServer(s -> {
				ShadowSecretary m = mob(s, id);
				m.snapTo(0.5, Y, -1.5, 0.0F, 0.0F);
				set(m, "pickupCooldown", 0);
			});
			context.waitTicks(2);
			check(server.computeOnServer(s -> mob(s, id).tryPickUpPlayer(s.overworld(), player(s))), "she could not pick the player up");
			server.runOnServer(s -> set(mob(s, id), "carrying", true));
			double[] from = server.computeOnServer(s -> new double[] {mob(s, id).getX(), mob(s, id).getZ()});
			context.waitTicks(20);
			camera(context, CameraType.THIRD_PERSON_FRONT);
			context.waitTicks(10);
			context.takeScreenshot("secretary_held");
			context.waitTicks(30);
			context.takeScreenshot("secretary_carried");
			double moved = server.computeOnServer(s -> Math.hypot(mob(s, id).getX() - from[0], mob(s, id).getZ() - from[1]));
			check(moved > 0.5, "she did not walk while carrying (moved " + moved + ")");
			check(server.computeOnServer(s -> s.overworld().noCollision(player(s), player(s).getBoundingBox())), "the carried player is in a wall");
			int held = 0;
			while (server.computeOnServer(s -> mob(s, id).isVehicle()) && held < 20 * 14) {
				context.waitTicks(10);
				held += 10;
			}
			check(!server.computeOnServer(s -> mob(s, id).isVehicle()), "she never set the player down");
			camera(context, CameraType.FIRST_PERSON);
			context.runOnClient(client -> Look.setEnabled(false));
		}
	}

	/** Keeps her own random goals (curious looks, pick-ups, gifts) from cutting into the forced ones. */
	private static void calm(ShadowSecretary m) {
		set(m, "interactionCooldown", 100000);
		set(m, "pickupCooldown", 100000);
		set(m, "comfortCooldown", 100000);
		set(m, "hugCooldown", 100000);
	}

	private static void place(TestServerContext server, double x, double z, float yaw) {
		server.runCommand("tp @a " + x + " " + Y + " " + z + " " + yaw + " -5");
	}

	private static void camera(ClientGameTestContext context, CameraType type) {
		context.runOnClient(client -> client.options.setCameraType(type));
	}

	private static void start(TestServerContext server, int id, String method, int kind) {
		check(server.computeOnServer(s -> (Boolean) call(s, id, method, kind)), method + " " + kind + " refused to start");
	}

	private static Object call(MinecraftServer s, int id, String method, int kind) {
		try {
			ShadowSecretary m = mob(s, id);
			if (method.equals("startGift")) {
				Method mt = ShadowSecretary.class.getDeclaredMethod(method, ServerLevel.class, Player.class);
				mt.setAccessible(true);
				return mt.invoke(m, s.overworld(), player(s));
			}
			Method mt = ShadowSecretary.class.getDeclaredMethod(method, ServerLevel.class, Player.class, int.class);
			mt.setAccessible(true);
			return mt.invoke(m, s.overworld(), player(s), kind);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void set(ShadowSecretary m, String field, Object value) {
		try {
			Field f = ShadowSecretary.class.getDeclaredField(field);
			f.setAccessible(true);
			f.set(m, value);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void waitIdle(ClientGameTestContext context, TestServerContext server, int id) {
		int waited = 0;
		while (server.computeOnServer(s -> state(s, id)) != ShadowSecretary.INTERACT_NONE && waited < 20 * 15) {
			context.waitTicks(10);
			waited += 10;
		}
		check(server.computeOnServer(s -> state(s, id)) == ShadowSecretary.INTERACT_NONE, "an interaction never ended");
		server.runOnServer(s -> {
			ShadowSecretary m = mob(s, id);
			calm(m);
			m.snapTo(0.5, Y, -1.5, 0.0F, 0.0F);
			m.getNavigation().stop();
		});
		context.waitTicks(10);
	}

	private static String diag(MinecraftServer s, int id) {
		ShadowSecretary m = mob(s, id);
		ServerPlayer p = player(s);
		StringBuilder b = new StringBuilder("her " + m.position() + " player " + p.position() + " yaw " + p.getYRot()
				+ " onGround " + p.onGround() + " state " + m.interactionState() + " ducking " + m.isDucking());
		for (String f : new String[] {"idleTicks", "hugCooldown", "interactionTicks", "interactionCooldown", "idleWatch"}) {
			try {
				Field fl = ShadowSecretary.class.getDeclaredField(f);
				fl.setAccessible(true);
				b.append(' ').append(f).append('=').append(fl.get(m));
			} catch (ReflectiveOperationException e) {
				b.append(' ').append(f).append("=?");
			}
		}
		try {
			Field gs = net.minecraft.world.entity.Mob.class.getDeclaredField("goalSelector");
			gs.setAccessible(true);
			((net.minecraft.world.entity.ai.goal.GoalSelector) gs.get(m)).getAvailableGoals().stream().filter(g -> g.isRunning())
					.forEach(g -> b.append(" running:").append(g.getGoal().getClass().getSimpleName()));
		} catch (ReflectiveOperationException e) {
			b.append(" goals=?");
		}
		return b.toString();
	}

	private static double flatDist(MinecraftServer s, int id) {
		ShadowSecretary m = mob(s, id);
		ServerPlayer p = player(s);
		double dx = m.getX() - p.getX(), dz = m.getZ() - p.getZ();
		return dx * dx + dz * dz;
	}

	private static int state(MinecraftServer s, int id) {
		return mob(s, id).interactionState();
	}

	private static ShadowSecretary mob(MinecraftServer s, int id) {
		return (ShadowSecretary) s.overworld().getEntity(id);
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
