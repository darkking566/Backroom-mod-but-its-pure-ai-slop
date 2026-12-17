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
			if (dev.noclip.backrooms.TestFilter.section("white")) white(context, game);
			if (dev.noclip.backrooms.TestFilter.section("escape")) escape(context, game);

			server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
			server.runOnServer(s -> LevelExits.fallInto(player(s), "0"));
			server.waitFor(s -> Level12.active(s) == null, 600);
		}
	}

	/** B03 (三.2, 三.3): out from the room every 50 blocks, the door in the white, and every piece in every state. */
	private static void white(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
		// the catalogue: a row per kind, whole then worn, upright / fallen / sunk, all facing the camera
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			int x0 = -40, z0 = 40, i = 0;
			for (var kind : Level12Kind.values()) {
				int j = 0;
				for (boolean worn : new boolean[] {false, true}) {
					for (var pose : Level12FurnitureBlock.Pose.values()) {
						level.setBlock(new BlockPos(x0 + j * 2, Level12ChunkGenerator.FLOOR + 1, z0 + i * 2),
								Level12Blocks.FURNITURE.get(kind).defaultBlockState().setValue(Level12FurnitureBlock.FACING, net.minecraft.core.Direction.SOUTH)
										.setValue(Level12FurnitureBlock.POSE, pose).setValue(Level12FurnitureBlock.WORN, worn), 2);
						j++;
					}
				}
				i++;
			}
			player(s).teleportTo(level, x0 + 5.5, Level12ChunkGenerator.FLOOR + 9, z0 + 34, Set.of(), 180, 30, true);
		});
		context.waitTicks(40);
		shoot(context, game, "l12_b03_catalogue");
		context.waitTicks(40);
		for (int d = 50; d <= 300; d += 50) {
			int at = d;
			server.runOnServer(s -> player(s).teleportTo((ServerLevel) player(s).level(), at + 0.5, Level12ChunkGenerator.FLOOR + 1, 0.5,
					Set.of(), -90, 8, true));
			shoot(context, game, "l12_b03_out_" + d);
		}
		server.runOnServer(s -> {
			ServerLevel level = (ServerLevel) player(s).level();
			Level12Plan.Door door = Level12Plan.door(Level12ChunkGenerator.planSeed(level.getChunkSource().randomState()));
			var f = door.facing();
			// stand six blocks out on the side it faces, looking back at it
			player(s).teleportTo(level, door.x() + 0.5 + f.getStepX() * 6, Level12ChunkGenerator.FLOOR + 1, door.z() + 0.5 + f.getStepZ() * 6,
					Set.of(), f.getOpposite().toYRot(), 5, true);
		});
		shoot(context, game, "l12_b03_door");
	}

	/** B04 (四.2, 四.3): sit, try the door, round through the door in the white, wait, the door opens; and out of order. */
	private static void escape(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		BlockPos chair = new BlockPos(Level12ChunkGenerator.CHAIR_X, Level12ChunkGenerator.FLOOR + 1, Level12ChunkGenerator.CHAIR_Z);
		BlockPos roomDoor = new BlockPos(Level12ChunkGenerator.DOOR_X, Level12ChunkGenerator.FLOOR + 1, Level12ChunkGenerator.DOOR_Z);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.teleportTo((ServerLevel) p.level(), Level12Travel.X, Level12ChunkGenerator.FLOOR + 1, Level12Travel.Z, Set.of(), 0, 0, true);
		});
		context.waitTicks(5);
		// sit: the player rides an unseen seat over the chair, low enough to look seated
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			use(p, chair);
			if (!p.isPassenger()) throw new IllegalStateException("Not sitting after using the chair");
			double rel = p.getY() - chair.getY();
			System.out.println("[l12] seated at y+" + rel + " (vehicle at y+" + (p.getVehicle().getY() - chair.getY()) + ")");
			if (Math.abs(rel - (Level12Escape.SEAT_Y - 0.6)) > 0.05) throw new IllegalStateException("Seated at y+" + rel);
			if (Math.abs(p.getX() - (chair.getX() + 0.5)) > 0.01 || Math.abs(p.getZ() - (chair.getZ() + 0.5)) > 0.01) {
				throw new IllegalStateException("Seated off the chair at " + p.position());
			}
		});
		context.waitTicks(10);
		shoot(context, game, "l12_b04_seated");
		// rising early starts the count over
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.stopRiding();
		});
		context.waitTicks(3);
		server.runOnServer(s -> {
			Level12Escape.Progress pr = Level12Escape.progress(player(s));
			if (pr.seat != null || pr.sat != 0 || pr.phase != Level12Escape.Phase.START) throw new IllegalStateException("Rising did not reset the sitting");
			if (!((ServerLevel) player(s).level()).getEntities(net.minecraft.world.entity.EntityTypes.ITEM_DISPLAY, e -> true).isEmpty()) {
				throw new IllegalStateException("The seat was left behind");
			}
			use(player(s), chair);
			Level12Escape.progress(player(s)).sat = Level12Escape.SIT - 2;
		});
		context.waitTicks(4);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			expectPhase(p, Level12Escape.Phase.SAT);
			p.stopRiding();
			// out of order: the white's door before trying the room's
			use(p, outerDoor(s));
			expectPhase(p, Level12Escape.Phase.START);
			if (p.blockPosition().getZ() != Level12ChunkGenerator.DOOR_Z - 1 || !Level12ChunkGenerator.inRoom(p.getBlockX(), p.getBlockZ())) {
				throw new IllegalStateException("The white's door did not put the player back in the room: " + p.position());
			}
			Level12Escape.progress(p).phase = Level12Escape.Phase.SAT;
			use(p, roomDoor);
			expectPhase(p, Level12Escape.Phase.TRIED);
			if (p.level().getBlockState(roomDoor).getValue(net.minecraft.world.level.block.DoorBlock.OPEN)) throw new IllegalStateException("The room's door opened by hand");
			use(p, outerDoor(s));
			expectPhase(p, Level12Escape.Phase.RETURNED);
			// too early: still locked, the wait kept
			use(p, roomDoor);
			expectPhase(p, Level12Escape.Phase.RETURNED);
			// the wait over: the quarter that stays shut
			Level12Escape.progress(p).returnedAt -= Level12Escape.WAIT;
			if (Level12Escape.tryRoomDoor(p, (ServerLevel) p.level(), 0.9, 0.0)) throw new IllegalStateException("Opened on a refusing roll");
			expectPhase(p, Level12Escape.Phase.START);
			// and the three in four: it opens, onto an open level
			Level12Escape.progress(p).phase = Level12Escape.Phase.RETURNED;
			if (!Level12Escape.tryRoomDoor(p, (ServerLevel) p.level(), 0.1, 0.0)) throw new IllegalStateException("Did not open");
			if (!p.level().getBlockState(roomDoor).getValue(net.minecraft.world.level.block.DoorBlock.OPEN)) throw new IllegalStateException("The room's door is not open");
			if (!"1".equals(Level12Escape.opening((ServerLevel) p.level()).to())) throw new IllegalStateException("Opened to " + Level12Escape.opening((ServerLevel) p.level()));
		});
		server.runOnServer(s -> player(s).teleportTo((ServerLevel) player(s).level(), roomDoor.getX() + 1.5, roomDoor.getY(), roomDoor.getZ() - 1.5,
				Set.of(), 0, 10, true));
		context.waitTicks(5);
		shoot(context, game, "l12_b04_open");
		// walk through: into Level 1
		server.runOnServer(s -> player(s).teleportTo((ServerLevel) player(s).level(), roomDoor.getX() + 0.5, roomDoor.getY(), roomDoor.getZ() + 0.5,
				Set.of(), 0, 0, true));
		server.waitFor(s -> dev.noclip.backrooms.core.BackroomsDimensions.is(player(s).level(), "1"), 200);
		server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
	}

	private static BlockPos outerDoor(MinecraftServer s) {
		ServerLevel level = (ServerLevel) player(s).level();
		Level12Plan.Door d = Level12Plan.door(Level12ChunkGenerator.planSeed(level.getChunkSource().randomState()));
		BlockPos pos = new BlockPos(d.x(), Level12ChunkGenerator.FLOOR + 1, d.z());
		level.getChunk(pos);
		return pos;
	}

	private static void use(ServerPlayer p, BlockPos pos) {
		var state = p.level().getBlockState(pos);
		var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
		state.useWithoutItem(p.level(), p, hit);
	}

	private static void expectPhase(ServerPlayer p, Level12Escape.Phase want) {
		if (Level12Escape.progress(p).phase != want) throw new IllegalStateException("Phase " + Level12Escape.progress(p).phase + ", wanted " + want);
	}

	/** Beside the chair, facing the door, on the floor, and every block of the room and around it as planned. */
	private static void expectRoom(MinecraftServer s) {
		ServerPlayer p = player(s);
		ServerLevel level = (ServerLevel) p.level();
		if (Math.abs(p.getX() - Level12Travel.X) > 0.01 || Math.abs(p.getZ() - Level12Travel.Z) > 0.01
				|| p.getY() != Level12ChunkGenerator.FLOOR + 1) {
			throw new IllegalStateException("Arrived away from the chair: " + p.position());
		}
		long seed = Level12ChunkGenerator.planSeed(level.getChunkSource().randomState());
		for (int x = -24; x <= 24; x++) {
			for (int z = -24; z <= 24; z++) {
				for (int y = Level12ChunkGenerator.FLOOR - 2; y <= Level12ChunkGenerator.CEILING + 1; y++) {
					var want = Level12ChunkGenerator.stateAt(seed, x, y, z);
					var got = level.getBlockState(new BlockPos(x, y, z));
					if (got != want) {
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
