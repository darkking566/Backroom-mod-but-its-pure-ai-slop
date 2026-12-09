package dev.noclip.backrooms.gravity;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.gravity.Gravity;
import dev.noclip.backrooms.level8.Level8;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * B04 six-way gravity trial (docs/5-樓層/015-Level8-洞穴系統.md 四.3, route B), with the real client's keys in a 9x9x9 room
 * carved out of Level 8's rock: for each direction the body falls onto the right face, client and server agree, it
 * walks, jumps and crouches on that face, places and breaks a block by looking at the floor, and falling hurts.
 * Run with -Plevels=gravity.
 */
public final class GravityClientTest implements FabricClientGameTest {
	/** Air from MIN to MAX inclusive on every axis; rock all round. */
	static final int MIN = 196;
	static final int MAX = 204;
	static final int MID = 200;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			enterRoom(context, game);

			// Ceiling first (falls 7 blocks: must hurt), then a wall, then the rest.
			for (Direction g : new Direction[] {Direction.UP, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.DOWN}) {
				trial(context, game, g);
			}

			// Leaving the level always stands you upright.
			server.runOnServer(s -> pull(Level8.active(s), Direction.UP));
			context.waitTicks(10);
			check(server.computeOnServer(s -> Gravity.of(player(s))) == Direction.UP, "never turned up before leaving");
			server.runOnServer(s -> LevelExits.use(player(s), "7"));
			server.waitFor(s -> !Level8.is(player(s).level()), 120);
			context.waitTicks(10);
			check(server.computeOnServer(s -> Gravity.of(player(s))) == Direction.DOWN, "gravity stayed turned after leaving Level 8");
			check(context.computeOnClient(c -> Gravity.of(c.player)) == Direction.DOWN, "client gravity stayed turned after leaving");
		}
	}

	/** Level 8, a lit 9x9x9 air room carved out of the rock, standing in the middle of its floor in survival. */
	static void enterRoom(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		game.getConnection().waitForChunksRender();
		server.runCommand("gamerule send_command_feedback false");
		server.runCommand("gamerule noclip_backrooms:edge_shift false");
		server.runOnServer(s -> LevelExits.use(player(s), "8"));
		server.waitFor(s -> Level8.is(player(s).level()), 100);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SPECTATOR);
			p.teleportTo(Level8.active(s), MID + 0.5, MID, MID + 0.5, Set.of(), 0, 0, true);
		});
		game.getConnection().waitForChunksDownload();
		server.runOnServer(s -> {
			var level = Level8.active(s);
			// A stone shell first: the caves (B06) may run right past the room.
			for (BlockPos pos : BlockPos.betweenClosed(MIN - 1, MIN - 1, MIN - 1, MAX + 1, MAX + 1, MAX + 1)) level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
			for (BlockPos pos : BlockPos.betweenClosed(MIN, MIN, MIN, MAX, MAX, MAX)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
			// Level 8's caves decide gravity everywhere now: one zone over the room (and two blocks past it) overrides them.
			pull(level, Direction.DOWN);
			// A lamp in the middle of the ceiling so the dark shots show something.
			level.setBlock(new BlockPos(MID, MAX + 1, MID), Blocks.GLOWSTONE.defaultBlockState(), 2);
		});
		game.getConnection().waitForChunksRender();

		// Upright first: stand on the floor in survival.
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.teleportTo(Level8.active(s), MID + 0.5, MIN, MID + 0.5, Set.of(), 0, 0, true);
		});
		context.waitTicks(20);
	}

	private static void trial(ClientGameTestContext context, TestSingleplayerContext game, Direction g) {
		var server = game.getServer();
		String name = g.getSerializedName();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setHealth(p.getMaxHealth());
			p.getFoodData().setFoodLevel(20);
			// Start from the middle of the room so every direction has a fall to make.
			p.teleportTo(Level8.active(s), MID + 0.5, MID - 0.9, MID + 0.5, Set.of(), 0, 0, true);
			p.setDeltaMovement(Vec3.ZERO);
			p.resetFallDistance();
		});
		context.waitTicks(5);
		server.runOnServer(s -> pull(Level8.active(s), g));
		waitGrounded(context, game, g, "after turning " + name);
		check(context.computeOnClient(c -> Gravity.of(c.player)) == g, name + ": client never turned");
		if (g == Direction.UP) {
			float health = server.computeOnServer(s -> player(s).getHealth());
			check(health < server.computeOnServer(s -> player(s).getMaxHealth()), name + ": a 7-block fall onto the ceiling did not hurt");
		}
		checkOnFace(context, game, g, name + " landed");

		// Walk forward for a second: really moves along the face, server agrees.
		Vec3 before = clientPos(context);
		context.getInput().holdKeyFor(o -> o.keyUp, 10);
		context.waitTicks(10);
		Vec3 walked = clientPos(context).subtract(before);
		check(Math.abs(walked.dot(Gravity.up(g))) < 0.05, name + ": walking left the face " + walked);
		check(walked.length() > 1.0, name + ": walked only " + walked.length() + " blocks");
		checkOnFace(context, game, g, name + " after walking");

		// Jump: leaves the face along up, comes back.
		double startHeight = clientPos(context).dot(Gravity.up(g));
		context.getInput().holdKeyFor(o -> o.keyJump, 3);
		double peak = startHeight;
		for (int i = 0; i < 12; i++) {
			context.waitTicks(1);
			peak = Math.max(peak, clientPos(context).dot(Gravity.up(g)));
		}
		check(peak - startHeight > 0.8, name + ": jumped only " + (peak - startHeight));
		waitGrounded(context, game, g, name + " after jumping");
		checkOnFace(context, game, g, name + " after jumping");

		// Crouch: the box shortens along up.
		context.getInput().holdKey(o -> o.keyShift);
		context.waitTicks(6);
		check(server.computeOnServer(s -> player(s).getPose()) == Pose.CROUCHING, name + ": not crouching");
		double crouched = context.computeOnClient(c -> extentAlong(c.player.getBoundingBox(), Gravity.up(g)));
		check(crouched < 1.6, name + ": crouched box still " + crouched + " tall");
		context.getInput().releaseKey(o -> o.keyShift);
		context.waitTicks(6);
		check(context.computeOnClient(c -> extentAlong(c.player.getBoundingBox(), Gravity.up(g))) > 1.7, name + ": did not stand up again");

		// Turn back to the middle and look down at the floor ahead: the aim hits the floor face; place a block there and break it.
		context.runOnClient(c -> {
			c.player.setYRot(180);
			c.player.yRotO = 180;
			c.player.setXRot(45);
			c.player.xRotO = 45;
		});
		server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COBBLESTONE, 4)));
		context.waitTicks(4);
		HitResult hit = context.computeOnClient(c -> c.hitResult);
		check(hit instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK && b.getDirection() == g.getOpposite(),
				name + ": aiming down did not hit the floor face, got " + describe(hit));
		BlockPos floor = ((BlockHitResult) hit).getBlockPos();
		BlockPos placed = floor.relative(g.getOpposite());
		context.getInput().pressKey(o -> o.keyUse);
		context.waitTicks(4);
		check(server.computeOnServer(s -> player(s).level().getBlockState(placed).is(Blocks.COBBLESTONE)),
				name + ": no block placed at " + placed + " on " + floor);
		shoot(context, game, name);
		server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
		context.waitTicks(2);
		context.getInput().pressKey(o -> o.keyAttack);
		context.waitTicks(4);
		check(server.computeOnServer(s -> player(s).level().getBlockState(placed).isAir()), name + ": could not break " + placed);
		server.runOnServer(s -> player(s).setGameMode(GameType.SURVIVAL));
		context.runOnClient(c -> {
			c.player.setXRot(0);
			c.player.xRotO = 0;
		});
		context.waitTicks(4);
	}

	static void waitGrounded(ClientGameTestContext context, TestSingleplayerContext game, Direction g, String what) {
		for (int i = 0; i < 80; i++) {
			context.waitTicks(1);
			if (context.computeOnClient(c -> c.player.onGround())) {
				context.waitTicks(3);
				return;
			}
		}
		throw new IllegalStateException(what + ": never landed, client at " + clientPos(context));
	}

	/** Resting on the room's face the gravity points at, and the server agrees where. */
	static void checkOnFace(ClientGameTestContext context, TestSingleplayerContext game, Direction g, String what) {
		context.waitTicks(3);
		AABB box = context.computeOnClient(c -> c.player.getBoundingBox());
		double face = g.getAxisDirection() == Direction.AxisDirection.POSITIVE ? MAX + 1 : MIN;
		double side = g.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.max(g.getAxis()) : box.min(g.getAxis());
		check(Math.abs(side - face) < 0.01, what + ": box " + box + " not against the " + g + " face at " + face);
		Vec3 client = clientPos(context);
		Vec3 serverPos = game.getServer().computeOnServer(s -> player(s).position());
		check(client.distanceTo(serverPos) < 0.01, what + ": client " + client + " and server " + serverPos + " disagree");
		check(game.getServer().computeOnServer(s -> Gravity.of(player(s))) == g, what + ": server gravity changed");
	}

	static double extentAlong(AABB box, Vec3 up) {
		return Math.abs(up.x) * box.getXsize() + Math.abs(up.y) * box.getYsize() + Math.abs(up.z) * box.getZsize();
	}

	static Vec3 clientPos(ClientGameTestContext context) {
		return context.computeOnClient(c -> c.player.position());
	}

	static String describe(HitResult hit) {
		return hit instanceof BlockHitResult b ? b.getType() + " " + b.getBlockPos() + " " + b.getDirection() : String.valueOf(hit);
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game, String name) {
		var server = game.getServer();
		context.runOnClient(c -> {
			c.player.setXRot(15);
			c.player.xRotO = 15;
		});
		server.runCommand("effect give @a minecraft:night_vision 10 0 true");
		context.waitTicks(8);
		System.out.println("GRAVDIAG " + name + " " + context.computeOnClient(c -> {
			var cam = c.gameRenderer.mainCamera();
			return "cam=" + cam.position() + " fwd=" + cam.forwardVector() + " up=" + cam.upVector() + " block=" + c.level.getBlockState(cam.blockPosition())
					+ " player=" + c.player.position() + " eye=" + c.player.getEyePosition();
		}));
		context.takeScreenshot("gravity_" + name + "_lit_audit");
		server.runCommand("effect clear @a minecraft:night_vision");
		context.waitTicks(4);
		context.takeScreenshot("gravity_" + name + "_play");
		context.runOnClient(c -> {
			c.player.setXRot(45);
			c.player.xRotO = 45;
		});
	}

	/** The room, two blocks past its walls (so the turn's edge check never looks outside it). */
	static final AABB PADDED = new AABB(MIN - 2, MIN - 2, MIN - 2, MAX + 3, MAX + 3, MAX + 3);

	/** Turns the room's gravity (a listed zone over it, id 99). */
	static void pull(net.minecraft.server.level.ServerLevel level, Direction g) {
		dev.noclip.backrooms.core.gravity.GravityZones.put(level, new dev.noclip.backrooms.core.gravity.GravityZones.Zone(99, PADDED, g, 1.0F, false));
	}

	static void check(boolean ok, String message) {
		if (!ok) throw new IllegalStateException(message);
	}

	static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
