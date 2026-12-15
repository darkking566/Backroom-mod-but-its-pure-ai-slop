package dev.noclip.backrooms.level2;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.level1.Level1;
import dev.noclip.backrooms.level2.Level2Layout.Kind;
import dev.noclip.backrooms.level2.Level2Layout.Tile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plays Level 2 in a real client: down Level 1's stairs into the tunnels, a look around, a room door and a locked
 * one, every kind of exit (one refusing, one back up to Level 1), a light circuit going out, the heat, a window.
 */
public final class Level2ClientTest implements FabricClientGameTest {
	private static final int STAND = Level2ChunkGenerator.FLOOR_Y + 1;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!dev.noclip.backrooms.TestFilter.level("level2")) return;
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runCommand("gamemode survival @a");
			// Packs are tested on their own below; until then none turn up by chance.
			server.runOnServer(s -> {
				Level2Hounds.holdOff(s, 20 * 60 * 20);
				Level2Monsters.holdOff(s, 20 * 60 * 20);
			});

			enterFromLevel1(context, game);
			long seed = server.computeOnServer(s -> Level2ChunkGenerator.planSeed(level2(s).getChunkSource().randomState()));
			BlockPos arrival = server.computeOnServer(s -> player(s).blockPosition());
			server.runOnServer(s -> {
				check(Level2Layout.tile(seed, arrival.getX(), arrival.getZ()).kind() == Kind.FLOOR, "arrived off the tunnel floor at " + arrival);
				check(!player(s).isInWall(), "arrived inside a wall");
				checkGenerated(level2(s), seed, arrival);
			});

			server.runCommand("gamemode spectator @a");
			// -Psections=boiler skips straight to the boiler.
			boolean rest = dev.noclip.backrooms.TestFilter.section("rest");
			for (int yaw = 0; rest && yaw < 360; yaw += 90) {
				shoot(context, game, arrival.getX() + 0.5, STAND, arrival.getZ() + 0.5, yaw, 5, "level2_arrival_yaw_" + yaw);
			}
			if (rest) {
				views(context, game, seed, arrival);
				profiles(context, game, seed, arrival);
				halls(context, game, seed, arrival);
				doors(context, game, seed, arrival);
				exits(context, game, seed, arrival);
			}
			// Going to other levels and back can leave a freshly made Level 2 with its own seed: let the empty ones
			// close, then carry on from where the player actually is.
			context.waitTicks(120);
			long now = server.computeOnServer(s -> Level2ChunkGenerator.planSeed(player(s).level().getChunkSource().randomState()));
			BlockPos here = server.computeOnServer(s -> player(s).blockPosition());
			if (rest) {
				circuit(context, game, now, here);
				heat(context, game, now, here);
				anomalies(context, game, now, here);
				window(context, game, now, here);
				hounds(context, game, now, here);
				monsters(context, game, now, here);
				facilities(context, game, now, here);
				depths(context, game, now, here);
			}
			if (dev.noclip.backrooms.TestFilter.section("boiler")) boiler(context, game, now, here);
			if (dev.noclip.backrooms.TestFilter.section("utility") || dev.noclip.backrooms.TestFilter.section("utility_p1")) utilityPhase1(context, game, now, here);
			if (dev.noclip.backrooms.TestFilter.section("utility") || dev.noclip.backrooms.TestFilter.section("utility_p2")) utilityPhase2(context, game, now, here);
			if (dev.noclip.backrooms.TestFilter.section("utility") || dev.noclip.backrooms.TestFilter.section("utility_p3")) utilityPhase3(context, game, now, here);
			if (dev.noclip.backrooms.TestFilter.section("utility") || dev.noclip.backrooms.TestFilter.section("utility_p4")) utilityPhase4(context, game, now, here);
			if (rest) {
				pois(context, game, now, here);
				checkBlocks(game);
			}
		}
	}

	/** Level 1's stairs down lead here now: Level 2 has opened "2". */
	private static void enterFromLevel1(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runCommand("execute in noclip_backrooms:level_1 run tp @a 32.5 33 41.5");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		server.runOnServer(s -> check(LevelExits.isOpen("2"), "Level 2 did not open its way in"));
		server.runOnServer(s -> LevelExits.use(player(s), "2"));
		server.waitFor(s -> Level2.is(player(s).level()), 100);
		game.getConnection().waitForChunksDownload();
		context.waitTicks(30);
		game.getConnection().waitForChunksRender();
	}

	/** Down a long run of tunnel with its pipe bank, from inside the bank's walkway. */
	private static void views(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		int[] bank = nearest(seed, from, tile -> tile.kind() == Kind.BANK, 0);
		Tile tile = Level2Layout.tile(seed, bank[0], bank[1]);
		int out = tile.dir();
		int along = (out + 1) & 3;
		double x = bank[0] + 0.5 + Level2Plan.DX[out] * 1.0 - Level2Plan.DX[along] * 2, z = bank[1] + 0.5 + Level2Plan.DZ[out] * 1.0 - Level2Plan.DZ[along] * 2;
		shoot(context, game, x, STAND, z, yaw(along), 8, "level2_tunnel");
		shoot(context, game, x, STAND, z, yaw(Level2Plan.opposite(out)), 10, "level2_pipe_bank");
		int[] machine = nearest(seed, from, t -> t.kind() == Kind.MACHINE, 0);
		Tile m = Level2Layout.tile(seed, machine[0], machine[1]);
		shoot(context, game, machine[0] + 0.5 + Level2Plan.DX[m.dir()] * 2.2, STAND, machine[1] + 0.5 + Level2Plan.DZ[m.dir()] * 2.2,
				yaw(Level2Plan.opposite(m.dir())), 15, "level2_machine");
		int[] marked = nearest(seed, from, t -> t.kind() == Kind.FLOOR, 0, (x2, z2) -> Level2Layout.mark(seed, x2, z2) != null);
		int markFacing = Level2Layout.mark(seed, marked[0], marked[1]).facing();
		shoot(context, game, marked[0] + 0.5 + Level2Plan.DX[markFacing] * 1.2, STAND, marked[1] + 0.5 + Level2Plan.DZ[markFacing] * 1.2,
				yaw(Level2Plan.opposite(markFacing)), 10, "level2_wanderer_mark");
		int[] dark = nearest(seed, from, t -> t.kind() == Kind.FLOOR, 0, (x2, z2) -> Level2Layout.light(seed, x2, z2) == Level2Layout.Light.VIOLET);
		shoot(context, game, dark[0] + 2.5, STAND, dark[1] + 0.5, 90, -10, "level2_emergency_light");
	}

	/** Each tunnel cross-section, looking along it, with night vision so the shape shows; and the world agrees. */
	private static void profiles(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		server.runCommand("effect give @a minecraft:night_vision 120 0 true");
		for (Level2Layout.Profile profile : Level2Layout.Profile.values()) {
			if (profile == Level2Layout.Profile.PLAIN) continue;
			// The middle of a cell with another of the same beside it, so the picture shows a run.
			int[] at = nearest(seed, from, tile -> tile.kind() == Kind.FLOOR, 0, (x, z) -> {
				if (Math.floorMod(x, Level2Plan.CELL) != 2 || Math.floorMod(z, Level2Plan.CELL) != 2) return false;
				if (Level2Layout.profile(seed, x, z) != profile) return false;
				return Level2Layout.profile(seed, x + Level2Plan.CELL, z) == profile || Level2Layout.profile(seed, x, z + Level2Plan.CELL) == profile;
			});
			boolean alongX = Level2Layout.lightAxis(seed, at[0], at[1]) == 0;
			double x = at[0] + 0.5 - (alongX ? 2 : 0), z = at[1] + 0.5 - (alongX ? 0 : 2);
			shoot(context, game, x, STAND, z, alongX ? -90 : 0, 12, "level2_profile_" + profile.name().toLowerCase(Locale.ROOT));
			server.runOnServer(s -> checkGenerated(level2(s), seed, new BlockPos(at[0], STAND, at[1])));
		}
		// One niche head-on, from the middle of the tunnel.
		int[] niche = nearest(seed, from, tile -> tile.kind() == Kind.ALCOVE, 0);
		int out = Level2Layout.tile(seed, niche[0], niche[1]).dir();
		shoot(context, game, niche[0] + 0.5 + Level2Plan.DX[out] * 2.3, STAND, niche[1] + 0.5 + Level2Plan.DZ[out] * 2.3,
				yaw(Level2Plan.opposite(out)), 8, "level2_niche");
		server.runCommand("effect clear @a minecraft:night_vision");
	}

	/** Each floor plan from a corner of it, with night vision; and the world agrees with the generator. */
	private static void halls(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		server.runCommand("effect give @a minecraft:night_vision 120 0 true");
		for (Level2Plan.RoomKind kind : new Level2Plan.RoomKind[] {Level2Plan.RoomKind.PIPE_HALL, Level2Plan.RoomKind.TWIN_RUN,
				Level2Plan.RoomKind.BOILER_LOOP, Level2Plan.RoomKind.TRUNK, Level2Plan.RoomKind.L_ROOM}) {
			int[] at = nearest(seed, from, tile -> tile.kind() == Kind.ROOM, 0, (x, z) -> Level2Layout.roomKindAt(seed, x, z) == kind);
			Level2Plan plan = Level2Layout.plan(seed, at[0], at[1]);
			int baseX = Math.floorDiv(at[0], Level2Plan.SIZE) * Level2Plan.SIZE, baseZ = Math.floorDiv(at[1], Level2Plan.SIZE) * Level2Plan.SIZE;
			Level2Plan.Room room = plan.rooms.get(plan.roomOf[Level2Plan.cell((at[0] - baseX) / Level2Plan.CELL, (at[1] - baseZ) / Level2Plan.CELL)]);
			boolean alongX = room.w() > room.h();
			// From (stand) towards (look), in blocks from the room's low corner: along and across for the long ones.
			double[] stand, look;
			if (kind == Level2Plan.RoomKind.TRUNK) {
				stand = new double[] {2.5, 2.5};
				look = alongX ? new double[] {20, 2.5} : new double[] {2.5, 20};
			} else if (kind == Level2Plan.RoomKind.TWIN_RUN) {
				stand = alongX ? new double[] {3.5, 2.5} : new double[] {2.5, 3.5};
				look = alongX ? new double[] {12, 6} : new double[] {6, 12};
			} else if (kind == Level2Plan.RoomKind.L_ROOM) {
				// From the end of one arm along it, past the bend.
				boolean cutRight = Level2Plan.cutAway(room, 13, 7) && !Level2Plan.cutAway(room, 1, 7);
				boolean cutLow = Level2Plan.cutAway(room, 7, 13) && !Level2Plan.cutAway(room, 7, 1);
				double v = cutLow ? 3.5 : 11.5;
				stand = new double[] {cutRight ? 12.5 : 2.5, v};
				look = new double[] {cutRight ? 2 : 13, cutLow ? 8 : 7};
			} else {
				stand = new double[] {1.5, 1.5};
				look = new double[] {8, 8};
			}
			double x = baseX + room.x0() + stand[0], z = baseZ + room.z0() + stand[1];
			float toward = (float) Math.toDegrees(Math.atan2(-(look[0] - stand[0]), look[1] - stand[1]));
			shoot(context, game, x, STAND, z, toward, 8, "level2_hall_" + kind.name().toLowerCase(Locale.ROOT));
			server.runOnServer(s -> checkGenerated(level2(s), seed, new BlockPos(at[0], STAND, at[1])));
		}
		server.runCommand("effect clear @a minecraft:night_vision");
	}

	/** A room door opens with a right-click; a locked one rattles and stays shut. */
	private static void doors(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] door = nearest(seed, from, tile -> tile.kind() == Kind.DOOR, 0);
		int out = Level2Layout.tile(seed, door[0], door[1]).dir();
		shoot(context, game, door[0] + 0.5 + Level2Plan.DX[out] * 2.5, STAND, door[1] + 0.5 + Level2Plan.DZ[out] * 2.5,
				yaw(Level2Plan.opposite(out)), 10, "level2_room_door");
		useBlockFrom(context, game, door, out, 1.6);
		server.runOnServer(s -> check(level2(s).getBlockState(new BlockPos(door[0], STAND, door[1])).getValue(DoorBlock.OPEN), "the room door did not open"));
		server.runCommand("gamemode spectator @a");
		shoot(context, game, door[0] + 0.5 - Level2Plan.DX[out] * 1.5, STAND, door[1] + 0.5 - Level2Plan.DZ[out] * 1.5,
				yaw(Level2Plan.opposite(out)), 15, "level2_room");

		int[] locked = nearest(seed, from, tile -> tile.kind() == Kind.LOCKED_DOOR, 0);
		int lockedOut = Level2Layout.tile(seed, locked[0], locked[1]).dir();
		useBlockFrom(context, game, locked, lockedOut, 1.6);
		context.takeScreenshot("level2_locked_door");
		server.runOnServer(s -> check(!level2(s).getBlockState(new BlockPos(locked[0], STAND, locked[1])).getValue(DoorBlock.OPEN), "a locked door opened"));
		server.runCommand("gamemode spectator @a");
	}

	/** Every kind of door out, as generated; one to a level that is not there yet refuses; "1" goes back up. */
	private static void exits(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		for (Level2Exit exit : Level2Exit.values()) {
			int[] at = nearest(seed, from, tile -> tile.kind() == Kind.EXIT && tile.exit() == exit, 0);
			int out = Level2Layout.tile(seed, at[0], at[1]).dir();
			float pitch = exit.height == 4 ? -15 : 10;
			shoot(context, game, at[0] + 0.5 + Level2Plan.DX[out] * 2.6, STAND, at[1] + 0.5 + Level2Plan.DZ[out] * 2.6,
					yaw(Level2Plan.opposite(out)), pitch, "level2_exit_" + exit.level);
		}
		// A door to a level that is not built yet (31) refuses and keeps the player in Level 2.
		int[] closed = nearest(seed, from, tile -> tile.kind() == Kind.EXIT && tile.exit() == Level2Exit.PLYWOOD, 0);
		int refused = LevelExits.refusals();
		useBlockFrom(context, game, closed, Level2Layout.tile(seed, closed[0], closed[1]).dir(), 1.6);
		server.runOnServer(s -> {
			check(LevelExits.refusals() > refused, "the door to Level 31 did not refuse");
			check(Level2.is(player(s).level()), "a closed door let the player through");
		});
		// The door marked "4" now goes on to Level 4, and Level 4's way back is "2".
		int[] four = nearest(seed, from, tile -> tile.kind() == Kind.EXIT && tile.exit() == Level2Exit.MARKED_4, 0);
		useBlockFrom(context, game, four, Level2Layout.tile(seed, four[0], four[1]).dir(), 1.6);
		server.waitFor(s -> dev.noclip.backrooms.level4.Level4.is(player(s).level()), 100);
		server.runOnServer(s -> LevelExits.use(player(s), "2"));
		server.waitFor(s -> Level2.is(player(s).level()), 100);
		// The door marked "3" goes on down to Level 3, and Level 3's way back is "2".
		int[] three = nearest(seed, from, tile -> tile.kind() == Kind.EXIT && tile.exit() == Level2Exit.MARKED_3, 0);
		useBlockFrom(context, game, three, Level2Layout.tile(seed, three[0], three[1]).dir(), 1.6);
		server.waitFor(s -> dev.noclip.backrooms.level3.Level3.is(player(s).level()), 100);
		server.runOnServer(s -> LevelExits.use(player(s), "2"));
		server.waitFor(s -> Level2.is(player(s).level()), 100);
		int[] one = nearest(seed, from, tile -> tile.kind() == Kind.EXIT && tile.exit() == Level2Exit.MARKED_1, 0);
		useBlockFrom(context, game, one, Level2Layout.tile(seed, one[0], one[1]).dir(), 1.6);
		server.waitFor(s -> Level1.is(player(s).level()), 100);
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		context.takeScreenshot("level2_back_in_level1");
		// And down again.
		server.runOnServer(s -> LevelExits.use(player(s), "2"));
		server.waitFor(s -> Level2.is(player(s).level()), 100);
		server.runCommand("gamemode spectator @a");
	}

	/** Lights are in series: break one and the whole circuit goes dark. */
	private static void circuit(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] lamp = nearest(seed, from, tile -> tile.kind() == Kind.FLOOR, 0,
				(x, z) -> Level2Layout.light(seed, x, z) == Level2Layout.Light.WHITE && litInCircuit(seed, x, z) >= 3
						// The check below breaks the lamp at ceiling height.
						&& Level2Layout.profile(seed, x, z) != Level2Layout.Profile.LOW_PIPES);
		shoot(context, game, lamp[0] + 0.5, STAND, lamp[1] + 3.5, 180, -8, "level2_circuit_on");
		int[] counts = server.computeOnServer(s -> {
			ServerLevel level = level2(s);
			BlockPos pos = new BlockPos(lamp[0], Level2ChunkGenerator.TOP, lamp[1]);
			int before = countLit(level, pos);
			level.destroyBlock(pos, false);
			return new int[] {before, countLit(level, pos)};
		});
		check(counts[0] >= 3, "fewer lights on the circuit than planned: " + counts[0]);
		check(counts[1] == 0, "lights stayed on after one on their circuit broke: " + counts[1]);
		context.waitTicks(20);
		context.takeScreenshot("level2_circuit_off");
	}

	/** The hot stretches wear you down. */
	private static void heat(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] hot = nearest(seed, from, tile -> tile.kind() == Kind.FLOOR, 0, (x, z) -> Level2Layout.hot(seed, x, z) && Level2Layout.hot(seed, x + 3, z));
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.1f %d %.1f 90 5", hot[0] + 0.5, STAND, hot[1] + 0.5));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(70);
		game.getConnection().waitForChunksRender();
		context.takeScreenshot("level2_hot");
		server.runOnServer(s -> check(Level2Heat.feelingIt(player(s)), "standing in a hot stretch did nothing: wanted " + hot[0] + ", " + hot[1]
				+ " in level 2, got " + player(s).blockPosition() + " in " + player(s).level().dimension()
				+ " spectator=" + player(s).isSpectator() + " alive=" + player(s).isAlive()));
		server.runCommand("gamemode spectator @a");
	}

	/** Cold stretches freeze you, burst pipes leak putrid gas, and office corridors are bare. */
	private static void anomalies(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] cold = nearest(seed, from, tile -> tile.kind() == Kind.FLOOR, 0, (x, z) -> Level2Layout.cold(seed, x, z));
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.1f %d %.1f 90 5", cold[0] + 0.5, STAND, cold[1] + 0.5));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(35);
		server.runOnServer(s -> check(Level2Heat.feelingCold(player(s)), "standing in a cold stretch did nothing"));
		server.runCommand("gamemode spectator @a");

		int[] gas = nearest(seed, from, tile -> tile.kind() == Kind.FLOOR, 0, (x, z) -> Level2Layout.gas(seed, x, z));
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.1f %d %.1f 90 5", gas[0] + 0.5, STAND, gas[1] + 0.5));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(35);
		server.runOnServer(s -> check(Level2Heat.feelingGas(player(s)), "standing in a gas leak did nothing"));
		server.runCommand("gamemode spectator @a");

		int[] office = nearest(seed, from, tile -> tile.kind() == Kind.FLOOR, 0, (x, z) -> Level2Layout.isOfficePatch(seed, x, z));
		shoot(context, game, office[0] + 0.5, STAND, office[1] + 0.5, 0, 5, "level2_office_corridor");

		// Facing a run of each brick wall, with night vision so the bricks show: no block should look like its neighbour.
		server.runCommand("effect give @a minecraft:night_vision 60 0 true");
		for (Block wall : new Block[] {Level2Blocks.PAINTED_BRICK_WALL, Level2Blocks.MUDDY_BRICK_WALL, Level2Blocks.BLACK_BRICK_WALL}) {
			int[] brick = nearest(seed, from, tile -> tile.kind() == Kind.FLOOR, 0, (x, z) -> {
				for (int k = 0; k < 6; k++) {
					if (!Level2ChunkGenerator.blockAt(seed, x + 1, STAND + 1, z + k).is(wall)) return false;
					for (int back = 0; back <= 2; back++) {
						if (!Level2ChunkGenerator.blockAt(seed, x - back, STAND, z + k).isAir()
								|| !Level2ChunkGenerator.blockAt(seed, x - back, STAND + 1, z + k).isAir()) return false;
					}
				}
				return true;
			});
			String name = BuiltInRegistries.BLOCK.getKey(wall).getPath().replace("_wall", "");
			shoot(context, game, brick[0] - 1.5, STAND, brick[1] + 3, -90, 0, "level2_" + name);
		}
		server.runCommand("effect clear @a minecraft:night_vision");
	}

	/** Do not go near the windows. */
	private static void window(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] window = nearest(seed, from, tile -> tile.kind() == Kind.WINDOW, 0);
		int out = Level2Layout.tile(seed, window[0], window[1]).dir();
		shoot(context, game, window[0] + 0.5 + Level2Plan.DX[out] * 3.5, STAND, window[1] + 0.5 + Level2Plan.DZ[out] * 3.5,
				yaw(Level2Plan.opposite(out)), 0, "level2_window");
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.2f %d %.2f %.1f 0",
				window[0] + 0.5 + Level2Plan.DX[out] * 1.5, STAND, window[1] + 0.5 + Level2Plan.DZ[out] * 1.5, yaw(Level2Plan.opposite(out))));
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		server.waitFor(s -> player(s).getHealth() < player(s).getMaxHealth(), 100);
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		server.runCommand("gamemode spectator @a");
	}

	private static void hounds(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.1f %d %.1f", from.getX() + 0.5, STAND, from.getZ() + 0.5));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		int came = server.computeOnServer(s -> Level2Hounds.spawnPack(player(s)));
		check(came == 2, "a pack of " + came + " hounds");
		server.runCommand("kill @e[tag=" + Level2Hounds.TAG + "]");
		server.runCommand("gamemode spectator @a");
	}

	private static void monsters(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.1f %d %.1f", from.getX() + 0.5, STAND, from.getZ() + 0.5));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		int spawned = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			int count = 0;
			for (Level2Monsters.Entry entry : Level2Monsters.POOL) {
				if (Level2Monsters.spawnOne(p, entry.type()) != null) count++;
			}
			return count;
		});
		check(spawned == Level2Monsters.POOL.size(), "only " + spawned + "/" + Level2Monsters.POOL.size() + " Level 2 monsters spawned");
		check(server.computeOnServer(s -> Level2Monsters.spawnOne(player(s), Monsters.SHEPHERD_SNAKE) != null), "no room for a shepherd snake");
		server.runCommand("kill @e[tag=" + Level2Monsters.TAG + "]");
		server.runCommand("gamemode spectator @a");
	}

	private static void facilities(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] el3a = nearest(seed, from, tile -> tile.kind() == Kind.ROOM, 0,
				(x, z) -> Level2Layout.roomKindAt(seed, x, z) == Level2Plan.RoomKind.EL3A);
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.1f %d %.1f", el3a[0] + 0.5, STAND, el3a[1] + 0.5));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		int staff = server.computeOnServer(s -> {
			ServerLevel l2 = level2(s);
			ServerPlayer p = player(s);
			Level2Bases.populateNearEl3a(l2, seed, p);
			return l2.getEntitiesOfClass(Person.class, new AABB(p.blockPosition()).inflate(48)).size();
		});
		check(staff > 0, "no B.N.T.G. staff spawned at EL3A");
		context.takeScreenshot("level2_el3a");

		// The supply chest has loot, and lanterns hang near the corners: {chest x, chest z, items, lanterns, lantern x, lantern z}.
		int[] base = server.computeOnServer(s -> {
			ServerLevel l2 = level2(s);
			ServerPlayer p = player(s);
			int[] found = {0, 0, 0, 0, 0, 0};
			boolean chest = false;
			for (int dx = -24; dx <= 24; dx++) {
				for (int dz = -24; dz <= 24; dz++) {
					int x = el3a[0] + dx, z = el3a[1] + dz;
					if (Level2Layout.roomKindAt(seed, x, z) != Level2Plan.RoomKind.EL3A) continue;
					BlockState top = l2.getBlockState(new BlockPos(x, Level2ChunkGenerator.FLOOR_Y + 4, z));
					if (top.is(Blocks.LANTERN) && top.getValue(LanternBlock.HANGING)) {
						found[3]++;
						found[4] = x;
						found[5] = z;
					}
					if (!chest && l2.getBlockEntity(new BlockPos(x, STAND, z)) instanceof ChestBlockEntity box) {
						chest = true;
						found[0] = x;
						found[1] = z;
						box.unpackLootTable(p);
						for (int i = 0; i < box.getContainerSize(); i++) if (!box.getItem(i).isEmpty()) found[2]++;
					}
				}
			}
			return found;
		});
		check(base[0] != 0 || base[1] != 0, "no supply chest at EL3A");
		check(base[2] > 0, "the EL3A supply chest is empty");
		check(base[3] >= 4, "only " + base[3] + " hanging corner lanterns at EL3A");
		// Stand by the chest and look up at a corner lantern.
		double ex = base[0] + 0.5, ez = base[1] - 0.5, eye = STAND + 1.62;
		double lx = base[4] + 0.5 - ex, lz = base[5] + 0.5 - ez, ly = Level2ChunkGenerator.FLOOR_Y + 4.5 - eye;
		float lanternYaw = (float) Math.toDegrees(Math.atan2(-lx, lz));
		float lanternPitch = (float) -Math.toDegrees(Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)));
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.2f %d %.2f", ex, STAND, ez));
		context.waitTicks(5);
		context.getInput().lookAt(lanternYaw, lanternPitch);
		context.waitTicks(5);
		context.takeScreenshot("level2_el3a_lantern");

		// Which way the chest faces: the world must agree with the generator, and the photo is taken from its front.
		Direction chestFacing = server.computeOnServer(s -> {
			BlockPos at = new BlockPos(base[0], STAND, base[1]);
			Direction placed = level2(s).getBlockState(at).getValue(ChestBlock.FACING);
			check(placed == Level2ChunkGenerator.blockAt(seed, base[0], STAND, base[1]).getValue(ChestBlock.FACING),
					"the EL3A chest faces " + placed + ", not the way the generator turned it");
			return placed;
		});
		System.out.println("[Level2ClientTest] EL3A chest at " + base[0] + ", " + base[1] + " faces " + chestFacing);
		double fx = base[0] + 0.5 + chestFacing.getStepX() * 2.5, fz = base[1] + 0.5 + chestFacing.getStepZ() * 2.5;
		float chestYaw = chestFacing.getOpposite().toYRot();
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.2f %d %.2f", fx, STAND, fz));
		context.waitTicks(5);
		context.getInput().lookAt(chestYaw, 40);
		context.waitTicks(5);
		context.takeScreenshot("level2_el3a_chest");

		int[] rail = nearest(seed, from, tile -> tile.kind() == Kind.FLOOR, 0,
				(x, z) -> Level2Layout.railAxis(seed, x, z) >= 0);
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.1f %d %.1f", rail[0] + 0.5, STAND, rail[1] + 0.5));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		int carts = server.computeOnServer(s -> {
			ServerLevel l2 = level2(s);
			ServerPlayer p = player(s);
			Level2Bases.populateNearRail(l2, seed, p);
			return l2.getEntitiesOfClass(MinecartChest.class, new AABB(p.blockPosition()).inflate(36)).size();
		});
		check(carts > 0, "no cargo minecart spawned on Level 2 rail");
		int cargo = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			int items = 0;
			for (MinecartChest cart : level2(s).getEntitiesOfClass(MinecartChest.class, new AABB(p.blockPosition()).inflate(36))) {
				cart.unpackChestVehicleLootTable(p);
				for (int i = 0; i < cart.getContainerSize(); i++) if (!cart.getItem(i).isEmpty()) items++;
			}
			return items;
		});
		check(cargo > 0, "the cargo minecart is empty");
		context.takeScreenshot("level2_rail");

		server.runCommand("kill @e[tag=" + Level2Bases.STAFF_TAG + "]");
		server.runCommand("kill @e[tag=" + Level2Bases.CART_TAG + "]");
		server.runCommand("gamemode spectator @a");
	}

	/** Phase 1 realistic utility rooms (Booster Pump, Valve Control, Water Treatment x3 variants) + room signs + interactions. */
	private static void utilityPhase1(ClientGameTestContext context, TestSingleplayerContext game, long ignoredSeed, BlockPos ignoredFrom) {
		var server = game.getServer();
		server.runCommand("gamemode spectator @a");
		server.runCommand("execute as @a in noclip_backrooms:level_2 run tp @s 2.5 33 2.5");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		long seed = server.computeOnServer(s -> Level2ChunkGenerator.planSeed(level2(s).getChunkSource().randomState()));
		BlockPos from = server.computeOnServer(s -> player(s).blockPosition());
		checkBlocks(game);

		record RoomTarget(Level2Plan.RoomKind kind, int variant, String shotName) {
		}
		List<RoomTarget> targets = List.of(
				new RoomTarget(Level2Plan.RoomKind.BOOSTER_PUMP_ROOM, 0, "level2_utility_booster_pump_v0"),
				new RoomTarget(Level2Plan.RoomKind.BOOSTER_PUMP_ROOM, 1, "level2_utility_booster_pump_v1"),
				new RoomTarget(Level2Plan.RoomKind.BOOSTER_PUMP_ROOM, 2, "level2_utility_booster_pump_v2"),
				new RoomTarget(Level2Plan.RoomKind.VALVE_CONTROL_ROOM, 0, "level2_utility_valve_control_v0"),
				new RoomTarget(Level2Plan.RoomKind.VALVE_CONTROL_ROOM, 1, "level2_utility_valve_control_v1"),
				new RoomTarget(Level2Plan.RoomKind.VALVE_CONTROL_ROOM, 2, "level2_utility_valve_control_v2"),
				new RoomTarget(Level2Plan.RoomKind.WATER_TREATMENT_ROOM, 0, "level2_utility_water_treatment_v0"),
				new RoomTarget(Level2Plan.RoomKind.WATER_TREATMENT_ROOM, 1, "level2_utility_water_treatment_v1"),
				new RoomTarget(Level2Plan.RoomKind.WATER_TREATMENT_ROOM, 2, "level2_utility_water_treatment_v2"));

		int hx = Math.floorDiv(from.getX(), Level2Plan.SIZE);
		int hz = Math.floorDiv(from.getZ(), Level2Plan.SIZE);
		List<int[]> visitedRooms = new ArrayList<>();

		// Phase A: capture all 9 room screenshots + chunk/generator parity check BEFORE any interactions so actionbar stays clean.
		for (RoomTarget target : targets) {
			int[] found = findUtilityRoom(seed, hx, hz, target.kind(), target.variant());
			check(found != null, "Could not find Phase 1 room " + target.kind() + " v" + target.variant());
			int rx = found[0], rz = found[1], rIdx = found[2];
			visitedRooms.add(new int[] {rx, rz, rIdx});
			Level2Plan plan = Level2Plan.of(seed, rx, rz);
			Level2Plan.Room room = plan.rooms.get(rIdx);
			int baseX = rx * Level2Plan.SIZE, baseZ = rz * Level2Plan.SIZE;

			double[] cam = pickUtilityCamera(seed, rx, rz, plan, room);
			float pitch = target.kind() == Level2Plan.RoomKind.VALVE_CONTROL_ROOM ? 8.0F : 12.0F;
			shoot(context, game, cam[0], STAND, cam[1], (float) cam[2], pitch, target.shotName());

			int midX = baseX + (room.x0() + room.x1()) / 2;
			int midZ = baseZ + (room.z0() + room.z1()) / 2;
			server.runOnServer(s -> checkGenerated(level2(s), seed, new BlockPos(midX, STAND, midZ)));
		}

		// Shoot corridor utility_room_sign beside a Phase 1 steel door (still zero actionbar text).
		int[] signSpot = findUtilitySignSpot(seed, hx, hz, 0, 2);
		check(signSpot != null, "Could not find corridor utility_room_sign");
		int sx = signSpot[0], sz = signSpot[1], sh = signSpot[2], sFacing = signSpot[3];
		double camX = sx + 0.5 + Level2Plan.DX[sFacing] * 2.1;
		double camZ = sz + 0.5 + Level2Plan.DZ[sFacing] * 2.1;
		double targetX = sx + 0.5 - Level2Plan.DX[sFacing] * 0.45;
		double targetZ = sz + 0.5 - Level2Plan.DZ[sFacing] * 0.45;
		float signYaw = (float) Math.toDegrees(Math.atan2(-(targetX - camX), targetZ - camZ));
		shoot(context, game, camX, STAND, camZ, signYaw, sh == 3 ? -12.0F : 4.0F, "level2_utility_room_sign");

		// Phase B: verify sign + all live block interactions AFTER all screenshots are saved.
		server.runOnServer(s -> {
			ServerLevel l2 = level2(s);
			BlockPos pos = new BlockPos(sx, Level2ChunkGenerator.FLOOR_Y + sh, sz);
			BlockState signState = l2.getBlockState(pos);
			check(signState.is(Level2Blocks.UTILITY_ROOM_SIGN), "Missing utility_room_sign at " + pos);
			BlockPos behind = pos.offset(-Level2Plan.DX[sFacing], 0, -Level2Plan.DZ[sFacing]);
			check(!l2.getBlockState(behind).isAir(), "utility_room_sign floating with air behind at " + behind);
			InteractionResult res = signState.useWithoutItem(l2, player(s), new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
			check(res == InteractionResult.SUCCESS, "utility_room_sign interaction failed");
		});

		boolean verifiedHandwheel = false, verifiedConsole = false, verifiedBoard = false, verifiedSink = false;
		for (int[] found : visitedRooms) {
			if (verifiedHandwheel && verifiedConsole && verifiedBoard && verifiedSink) break;
			int rx = found[0], rz = found[1], rIdx = found[2];
			Level2Plan plan = Level2Plan.of(seed, rx, rz);
			Level2Plan.Room room = plan.rooms.get(rIdx);
			Level2Plan.RoomKind kind = room.kind();
			boolean needed = (kind == Level2Plan.RoomKind.VALVE_CONTROL_ROOM && (!verifiedHandwheel || !verifiedConsole || !verifiedBoard))
					|| (kind == Level2Plan.RoomKind.BOOSTER_PUMP_ROOM && !verifiedBoard)
					|| (kind == Level2Plan.RoomKind.WATER_TREATMENT_ROOM && !verifiedSink);
			if (!needed) continue;

			int baseX = rx * Level2Plan.SIZE, baseZ = rz * Level2Plan.SIZE;
			int midX = baseX + (room.x0() + room.x1()) / 2;
			int midZ = baseZ + (room.z0() + room.z1()) / 2;
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.1f %d %.1f", midX + 0.5, STAND, midZ + 0.5));
			game.getConnection().waitForChunksDownload();
			context.waitTicks(2);

			boolean[] flags = server.computeOnServer(s -> {
				ServerLevel l2 = level2(s);
				ServerPlayer sp = player(s);
				boolean hw = false, con = false, brd = false, snk = false;
				for (int lx = room.x0() + 1; lx < room.x1(); lx++) {
					for (int lz = room.z0() + 1; lz < room.z1(); lz++) {
						for (int h = 1; h <= 2; h++) {
							BlockPos p = new BlockPos(baseX + lx, Level2ChunkGenerator.FLOOR_Y + h, baseZ + lz);
							BlockState st = l2.getBlockState(p);
							if (st.is(Level2Blocks.HANDWHEEL_MANIFOLD)) {
								boolean before = st.getValue(Level2UtilityBlocks.OPEN);
								InteractionResult res = st.useWithoutItem(l2, sp, new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false));
								check(res == InteractionResult.SUCCESS, "handwheel_manifold failed");
								check(l2.getBlockState(p).getValue(Level2UtilityBlocks.OPEN) == !before, "handwheel_manifold OPEN did not toggle");
								hw = true;
							} else if (st.is(Level2Blocks.VALVE_CONTROL_CONSOLE)) {
								InteractionResult res = st.useWithoutItem(l2, sp, new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false));
								check(res == InteractionResult.SUCCESS, "valve_control_console failed");
								con = true;
							} else if (st.is(Level2Blocks.PIPE_SCHEMATIC_BOARD)) {
								InteractionResult res = st.useWithoutItem(l2, sp, new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false));
								check(res == InteractionResult.SUCCESS, "pipe_schematic_board failed");
								brd = true;
							} else if (st.is(Level2Blocks.SAMPLING_SINK)) {
								boolean before = st.getValue(Level2UtilityBlocks.RUNNING);
								InteractionResult res = st.useWithoutItem(l2, sp, new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false));
								check(res == InteractionResult.SUCCESS, "sampling_sink failed");
								check(l2.getBlockState(p).getValue(Level2UtilityBlocks.RUNNING) == !before, "sampling_sink RUNNING did not toggle");
								snk = true;
							}
						}
					}
				}
				return new boolean[] {hw, con, brd, snk};
			});
			verifiedHandwheel |= flags[0];
			verifiedConsole |= flags[1];
			verifiedBoard |= flags[2];
			verifiedSink |= flags[3];
		}

		check(verifiedHandwheel, "Never interacted with handwheel_manifold");
		check(verifiedConsole, "Never interacted with valve_control_console");
		check(verifiedBoard, "Never interacted with pipe_schematic_board");
		check(verifiedSink, "Never interacted with sampling_sink");
	}

	/** Phase 2 realistic utility rooms (Maintenance Shop, Crew Booth, Steam Manifold x3 variants) + double-locker sync + interactions. */
	private static void utilityPhase2(ClientGameTestContext context, TestSingleplayerContext game, long ignoredSeed, BlockPos ignoredFrom) {
		var server = game.getServer();
		server.runCommand("gamemode spectator @a");
		server.runCommand("execute as @a in noclip_backrooms:level_2 run tp @s 2.5 33 2.5");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		long seed = server.computeOnServer(s -> Level2ChunkGenerator.planSeed(level2(s).getChunkSource().randomState()));
		BlockPos from = server.computeOnServer(s -> player(s).blockPosition());
		checkBlocks(game);

		record RoomTarget(Level2Plan.RoomKind kind, int variant, String shotName) {
		}
		List<RoomTarget> targets = List.of(
				new RoomTarget(Level2Plan.RoomKind.MAINTENANCE_SHOP, 0, "level2_utility_maintenance_shop_v0"),
				new RoomTarget(Level2Plan.RoomKind.MAINTENANCE_SHOP, 1, "level2_utility_maintenance_shop_v1"),
				new RoomTarget(Level2Plan.RoomKind.MAINTENANCE_SHOP, 2, "level2_utility_maintenance_shop_v2"),
				new RoomTarget(Level2Plan.RoomKind.CREW_BOOTH, 0, "level2_utility_crew_booth_v0"),
				new RoomTarget(Level2Plan.RoomKind.CREW_BOOTH, 1, "level2_utility_crew_booth_v1"),
				new RoomTarget(Level2Plan.RoomKind.CREW_BOOTH, 2, "level2_utility_crew_booth_v2"),
				new RoomTarget(Level2Plan.RoomKind.STEAM_MANIFOLD_ROOM, 0, "level2_utility_steam_manifold_v0"),
				new RoomTarget(Level2Plan.RoomKind.STEAM_MANIFOLD_ROOM, 1, "level2_utility_steam_manifold_v1"),
				new RoomTarget(Level2Plan.RoomKind.STEAM_MANIFOLD_ROOM, 2, "level2_utility_steam_manifold_v2"));

		int hx = Math.floorDiv(from.getX(), Level2Plan.SIZE);
		int hz = Math.floorDiv(from.getZ(), Level2Plan.SIZE);
		List<int[]> visitedRooms = new ArrayList<>();

		// Phase A: capture all 9 room screenshots + generator parity check BEFORE any interactions.
		for (RoomTarget target : targets) {
			int[] found = findUtilityRoom(seed, hx, hz, target.kind(), target.variant());
			check(found != null, "Could not find Phase 2 room " + target.kind() + " v" + target.variant());
			int rx = found[0], rz = found[1], rIdx = found[2];
			visitedRooms.add(new int[] {rx, rz, rIdx});
			Level2Plan plan = Level2Plan.of(seed, rx, rz);
			Level2Plan.Room room = plan.rooms.get(rIdx);
			int baseX = rx * Level2Plan.SIZE, baseZ = rz * Level2Plan.SIZE;

			double[] cam = pickUtilityCamera(seed, rx, rz, plan, room);
			float pitch = target.kind() == Level2Plan.RoomKind.CREW_BOOTH ? 8.0F : 12.0F;
			shoot(context, game, cam[0], STAND, cam[1], (float) cam[2], pitch, target.shotName());

			int midX = baseX + (room.x0() + room.x1()) / 2;
			int midZ = baseZ + (room.z0() + room.z1()) / 2;
			server.runOnServer(s -> checkGenerated(level2(s), seed, new BlockPos(midX, STAND, midZ)));
		}

		// Shoot Phase 2 corridor utility_room_sign before triggering any interactions.
		int[] signSpot = findUtilitySignSpot(seed, hx, hz, 3, 5);
		check(signSpot != null, "Could not find Phase 2 corridor utility_room_sign");
		int sx = signSpot[0], sz = signSpot[1], sh = signSpot[2], sFacing = signSpot[3];
		double camX = sx + 0.5 + Level2Plan.DX[sFacing] * 2.1;
		double camZ = sz + 0.5 + Level2Plan.DZ[sFacing] * 2.1;
		double targetX = sx + 0.5 - Level2Plan.DX[sFacing] * 0.45;
		double targetZ = sz + 0.5 - Level2Plan.DZ[sFacing] * 0.45;
		float signYaw = (float) Math.toDegrees(Math.atan2(-(targetX - camX), targetZ - camZ));
		shoot(context, game, camX, STAND, camZ, signYaw, sh == 3 ? -12.0F : 4.0F, "level2_utility_sign_p2");

		// Phase B: verify sign + Phase 2 live interactions (workbench, double-locker sync, punch clock, log desk, steam trap, condensate tank).
		server.runOnServer(s -> {
			ServerLevel l2 = level2(s);
			BlockPos pos = new BlockPos(sx, Level2ChunkGenerator.FLOOR_Y + sh, sz);
			BlockState signState = l2.getBlockState(pos);
			check(signState.is(Level2Blocks.UTILITY_ROOM_SIGN), "Missing Phase 2 utility_room_sign at " + pos);
			BlockPos behind = pos.offset(-Level2Plan.DX[sFacing], 0, -Level2Plan.DZ[sFacing]);
			check(!l2.getBlockState(behind).isAir(), "Phase 2 utility_room_sign floating with air behind at " + behind);
			InteractionResult res = signState.useWithoutItem(l2, player(s), new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
			check(res == InteractionResult.SUCCESS, "Phase 2 utility_room_sign interaction failed");
		});

		boolean verifiedWorkbench = false, verifiedLocker = false, verifiedClock = false;
		boolean verifiedDesk = false, verifiedTrap = false, verifiedCondensate = false;
		for (int[] found : visitedRooms) {
			if (verifiedWorkbench && verifiedLocker && verifiedClock && verifiedDesk && verifiedTrap && verifiedCondensate) break;
			int rx = found[0], rz = found[1], rIdx = found[2];
			Level2Plan plan = Level2Plan.of(seed, rx, rz);
			Level2Plan.Room room = plan.rooms.get(rIdx);
			Level2Plan.RoomKind kind = room.kind();
			boolean needed = (kind == Level2Plan.RoomKind.MAINTENANCE_SHOP && !verifiedWorkbench)
					|| (kind == Level2Plan.RoomKind.CREW_BOOTH && (!verifiedLocker || !verifiedClock || !verifiedDesk))
					|| (kind == Level2Plan.RoomKind.STEAM_MANIFOLD_ROOM && (!verifiedTrap || !verifiedCondensate));
			if (!needed) continue;

			int baseX = rx * Level2Plan.SIZE, baseZ = rz * Level2Plan.SIZE;
			int midX = baseX + (room.x0() + room.x1()) / 2;
			int midZ = baseZ + (room.z0() + room.z1()) / 2;
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.1f %d %.1f", midX + 0.5, STAND, midZ + 0.5));
			game.getConnection().waitForChunksDownload();
			context.waitTicks(2);

			boolean[] flags = server.computeOnServer(s -> {
				ServerLevel l2 = level2(s);
				ServerPlayer sp = player(s);
				boolean wb = false, lck = false, clk = false, dsk = false, trp = false, cnd = false;
				for (int lx = room.x0() + 1; lx < room.x1(); lx++) {
					for (int lz = room.z0() + 1; lz < room.z1(); lz++) {
						for (int h = 1; h <= 2; h++) {
							BlockPos p = new BlockPos(baseX + lx, Level2ChunkGenerator.FLOOR_Y + h, baseZ + lz);
							BlockState st = l2.getBlockState(p);
							if (!wb && st.is(Level2Blocks.HEAVY_WORKBENCH)) {
								check(st.useWithoutItem(l2, sp, new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false)) == InteractionResult.SUCCESS,
										"heavy_workbench failed");
								wb = true;
							} else if (!lck && st.is(Level2Blocks.CREW_LOCKER_LOWER)) {
								boolean before = st.getValue(Level2UtilityBlocks.OPEN);
								check(l2.getBlockState(p.above()).is(Level2Blocks.CREW_LOCKER_UPPER), "crew_locker_lower missing upper partner");
								check(l2.getBlockState(p.above()).getValue(Level2UtilityBlocks.OPEN) == before, "crew_locker halves out of sync before");
								check(st.useWithoutItem(l2, sp, new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false)) == InteractionResult.SUCCESS,
										"crew_locker_lower failed");
								check(l2.getBlockState(p).getValue(Level2UtilityBlocks.OPEN) == !before, "crew_locker_lower OPEN did not toggle");
								check(l2.getBlockState(p.above()).getValue(Level2UtilityBlocks.OPEN) == !before, "crew_locker_upper OPEN did not sync");
								lck = true;
							} else if (!clk && st.is(Level2Blocks.PUNCH_CLOCK_WALL)) {
								check(st.useWithoutItem(l2, sp, new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false)) == InteractionResult.SUCCESS,
										"punch_clock_wall failed");
								clk = true;
							} else if (!dsk && st.is(Level2Blocks.INSPECTION_LOG_DESK)) {
								check(st.useWithoutItem(l2, sp, new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false)) == InteractionResult.SUCCESS,
										"inspection_log_desk failed");
								dsk = true;
							} else if (!trp && st.is(Level2Blocks.STEAM_TRAP_UNIT)) {
								check(st.useWithoutItem(l2, sp, new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false)) == InteractionResult.SUCCESS,
										"steam_trap_unit failed");
								trp = true;
							} else if (!cnd && st.is(Level2Blocks.CONDENSATE_TANK)) {
								check(st.useWithoutItem(l2, sp, new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false)) == InteractionResult.SUCCESS,
										"condensate_tank failed");
								cnd = true;
							}
						}
					}
				}
				return new boolean[] {wb, lck, clk, dsk, trp, cnd};
			});
			verifiedWorkbench |= flags[0];
			verifiedLocker |= flags[1];
			verifiedClock |= flags[2];
			verifiedDesk |= flags[3];
			verifiedTrap |= flags[4];
			verifiedCondensate |= flags[5];
		}

		check(verifiedWorkbench, "Never interacted with heavy_workbench");
		check(verifiedLocker, "Never verified double crew_locker sync");
		check(verifiedClock, "Never interacted with punch_clock_wall");
		check(verifiedDesk, "Never interacted with inspection_log_desk");
		check(verifiedTrap, "Never interacted with steam_trap_unit");
		check(verifiedCondensate, "Never interacted with condensate_tank");
	}

	private static void utilityPhase3(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		record RoomTarget(Level2Plan.RoomKind kind, int variant, String shotName) {
		}
		List<RoomTarget> targets = List.of(
				new RoomTarget(Level2Plan.RoomKind.STORAGE, 0, "level2_utility_storage_v0"),
				new RoomTarget(Level2Plan.RoomKind.STORAGE, 1, "level2_utility_storage_v1"),
				new RoomTarget(Level2Plan.RoomKind.STORAGE, 2, "level2_utility_storage_v2"),
				new RoomTarget(Level2Plan.RoomKind.MACHINES, 0, "level2_utility_machines_v0"),
				new RoomTarget(Level2Plan.RoomKind.MACHINES, 1, "level2_utility_machines_v1"),
				new RoomTarget(Level2Plan.RoomKind.MACHINES, 2, "level2_utility_machines_v2"),
				new RoomTarget(Level2Plan.RoomKind.L_ROOM, 0, "level2_utility_l_room_v0"),
				new RoomTarget(Level2Plan.RoomKind.L_ROOM, 1, "level2_utility_l_room_v1"),
				new RoomTarget(Level2Plan.RoomKind.L_ROOM, 2, "level2_utility_l_room_v2"));

		int hx = Math.floorDiv(from.getX(), Level2Plan.SIZE);
		int hz = Math.floorDiv(from.getZ(), Level2Plan.SIZE);

		for (RoomTarget target : targets) {
			int[] found = findUtilityRoom(seed, hx, hz, target.kind(), target.variant());
			check(found != null, "Could not find Phase 3 room " + target.kind() + " v" + target.variant());
			int rx = found[0], rz = found[1], rIdx = found[2];
			Level2Plan plan = Level2Plan.of(seed, rx, rz);
			Level2Plan.Room room = plan.rooms.get(rIdx);
			double[] cam = pickUtilityCamera(seed, rx, rz, plan, room);
			shoot(context, game, cam[0], STAND, cam[1], (float) cam[2], 12.0F, target.shotName());
			BlockPos checkPos = new BlockPos((int) Math.floor(cam[0]), STAND, (int) Math.floor(cam[1]));
			server.runOnServer(s -> checkGenerated(level2(s), seed, checkPos));
		}

		// Corridor sign for renovated room (signKind 6..8).
		int[] signSpot = findUtilitySignSpot(seed, hx, hz, 6, 8);
		check(signSpot != null, "Could not find Phase 3 utility_room_sign");
		int sx = signSpot[0], sz = signSpot[1], sh = signSpot[2], sFacing = signSpot[3];
		double camX = sx + 0.5 + Level2Plan.DX[sFacing] * 2.1;
		double camZ = sz + 0.5 + Level2Plan.DZ[sFacing] * 2.1;
		double targetX = sx + 0.5 - Level2Plan.DX[sFacing] * 0.45;
		double targetZ = sz + 0.5 - Level2Plan.DZ[sFacing] * 0.45;
		float signYaw = (float) Math.toDegrees(Math.atan2(-(targetX - camX), targetZ - camZ));
		shoot(context, game, camX, STAND, camZ, signYaw, sh == 3 ? -12.0F : 4.0F, "level2_utility_sign_p3");

		server.runOnServer(s -> {
			ServerLevel l2 = level2(s);
			BlockPos pos = new BlockPos(sx, Level2ChunkGenerator.FLOOR_Y + sh, sz);
			BlockState signState = l2.getBlockState(pos);
			check(signState.is(Level2Blocks.UTILITY_ROOM_SIGN), "Missing Phase 3 utility_room_sign at " + pos);
			BlockPos behind = pos.offset(-Level2Plan.DX[sFacing], 0, -Level2Plan.DZ[sFacing]);
			check(!l2.getBlockState(behind).isAir(), "Phase 3 utility_room_sign floating with air behind at " + behind);
			InteractionResult res = signState.useWithoutItem(l2, player(s), new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
			check(res == InteractionResult.SUCCESS, "Phase 3 utility_room_sign interaction failed");

			// Confirm at least one EMPTY room in nearby regions stayed untouched (no utility_room_sign outside its doors).
			boolean checkedEmpty = false;
			outer:
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					int rx = hx + dx, rz = hz + dz;
					if (Level2Boiler.at(seed, rx, rz)) continue;
					Level2Plan p = Level2Plan.of(seed, rx, rz);
					int baseX = rx * Level2Plan.SIZE, baseZ = rz * Level2Plan.SIZE;
					for (Level2Plan.Room r : p.rooms) {
						if (r.kind() != Level2Plan.RoomKind.EMPTY) continue;
						checkedEmpty = true;
						for (int doorway : p.doorways) {
							int wx = doorway % Level2Plan.SIZE, wz = doorway / Level2Plan.SIZE;
							if (wx < r.x0() || wx > r.x1() || wz < r.z0() || wz > r.z1()) continue;
							for (int ox = -2; ox <= 2; ox++) {
								for (int oz = -2; oz <= 2; oz++) {
									BlockPos checkSignPos = new BlockPos(baseX + wx + ox, Level2ChunkGenerator.FLOOR_Y + 2, baseZ + wz + oz);
									if (l2.isLoaded(checkSignPos)) {
										check(!l2.getBlockState(checkSignPos).is(Level2Blocks.UTILITY_ROOM_SIGN),
												"EMPTY room wrongly received utility_room_sign at " + checkSignPos);
									}
								}
							}
						}
						break outer;
					}
				}
			}
			check(checkedEmpty, "No EMPTY room found near spawn to verify isolation");
		});
	}

	private static void utilityPhase4(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int hx = Math.floorDiv(from.getX(), Level2Plan.SIZE);
		int hz = Math.floorDiv(from.getZ(), Level2Plan.SIZE);

		// 1) Crew locker phantom reopen across both lower & upper halves.
		int[] crew = findUtilityRoom(seed, hx, hz, Level2Plan.RoomKind.CREW_BOOTH, 0);
		check(crew != null, "Phase 4: missing CREW_BOOTH v0");
		Level2Plan crewPlan = Level2Plan.of(seed, crew[0], crew[1]);
		Level2Plan.Room crewRoom = crewPlan.rooms.get(crew[2]);
		int cBaseX = crew[0] * Level2Plan.SIZE, cBaseZ = crew[1] * Level2Plan.SIZE;
		int cMidX = cBaseX + (crewRoom.x0() + crewRoom.x1()) / 2;
		int cMidZ = cBaseZ + (crewRoom.z0() + crewRoom.z1()) / 2;
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.1f %d %.1f", cMidX + 0.5, STAND, cMidZ + 0.5));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(2);

		server.runOnServer(s -> {
			ServerLevel l2 = level2(s);
			ServerPlayer sp = player(s);
			BlockPos baseLocker = null;
			for (int lx = crewRoom.x0() + 1; lx < crewRoom.x1() && baseLocker == null; lx++) {
				for (int lz = crewRoom.z0() + 1; lz < crewRoom.z1() && baseLocker == null; lz++) {
					BlockPos p = new BlockPos(cBaseX + lx, Level2ChunkGenerator.FLOOR_Y + 1, cBaseZ + lz);
					if (l2.getBlockState(p).is(Level2Blocks.CREW_LOCKER_LOWER)) baseLocker = p;
				}
			}
			check(baseLocker != null, "Phase 4: missing CREW_LOCKER_LOWER in CREW_BOOTH");
			BlockState low = l2.getBlockState(baseLocker);
			BlockState up = l2.getBlockState(baseLocker.above());
			check(up.is(Level2Blocks.CREW_LOCKER_UPPER), "Phase 4: missing CREW_LOCKER_UPPER above lower");
			if (low.getValue(Level2UtilityBlocks.OPEN)) {
				l2.setBlock(baseLocker, low.setValue(Level2UtilityBlocks.OPEN, false), Block.UPDATE_ALL);
			}
			if (up.getValue(Level2UtilityBlocks.OPEN)) {
				l2.setBlock(baseLocker.above(), up.setValue(Level2UtilityBlocks.OPEN, false), Block.UPDATE_ALL);
			}
			long nowTick = l2.getGameTime();
			Level2UtilityEvents.recordLockerClosed(sp, baseLocker, nowTick);
			check(Level2UtilityEvents.tryPhantomCrewLocker(l2, sp, nowTick + 60, true),
					"Phase 4: tryPhantomCrewLocker did not trigger");
			check(l2.getBlockState(baseLocker).getValue(Level2UtilityBlocks.OPEN), "Phase 4: lower locker stayed closed");
			check(l2.getBlockState(baseLocker.above()).getValue(Level2UtilityBlocks.OPEN), "Phase 4: upper locker stayed closed");
		});

		// 2) Pipe knock in BOOSTER_PUMP_ROOM.
		int[] pump = findUtilityRoom(seed, hx, hz, Level2Plan.RoomKind.BOOSTER_PUMP_ROOM, 0);
		check(pump != null, "Phase 4: missing BOOSTER_PUMP_ROOM v0");
		Level2Plan pumpPlan = Level2Plan.of(seed, pump[0], pump[1]);
		Level2Plan.Room pumpRoom = pumpPlan.rooms.get(pump[2]);
		int pMidX = pump[0] * Level2Plan.SIZE + (pumpRoom.x0() + pumpRoom.x1()) / 2;
		int pMidZ = pump[1] * Level2Plan.SIZE + (pumpRoom.z0() + pumpRoom.z1()) / 2;
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.1f %d %.1f", pMidX + 0.5, STAND, pMidZ + 0.5));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(2);
		server.runOnServer(s -> {
			ServerLevel l2 = level2(s);
			check(Level2UtilityEvents.tryPhantomPipeKnock(l2, player(s), l2.getGameTime(), true),
					"Phase 4: tryPhantomPipeKnock failed");
		});

		// 3 & 4) Valve hiss + telemetry gauge clue in VALVE_CONTROL_ROOM v0.
		int[] valve = findUtilityRoom(seed, hx, hz, Level2Plan.RoomKind.VALVE_CONTROL_ROOM, 0);
		check(valve != null, "Phase 4: missing VALVE_CONTROL_ROOM v0");
		Level2Plan vPlan = Level2Plan.of(seed, valve[0], valve[1]);
		Level2Plan.Room vRoom = vPlan.rooms.get(valve[2]);
		int vBaseX = valve[0] * Level2Plan.SIZE, vBaseZ = valve[1] * Level2Plan.SIZE;
		int vMidX = vBaseX + (vRoom.x0() + vRoom.x1()) / 2;
		int vMidZ = vBaseZ + (vRoom.z0() + vRoom.z1()) / 2;
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.1f %d %.1f", vMidX + 0.5, STAND, vMidZ + 0.5));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(2);
		server.runOnServer(s -> {
			ServerLevel l2 = level2(s);
			ServerPlayer sp = player(s);
			BlockPos hwPos = null, consolePos = null;
			for (int lx = vRoom.x0() + 1; lx < vRoom.x1(); lx++) {
				for (int lz = vRoom.z0() + 1; lz < vRoom.z1(); lz++) {
					BlockPos p = new BlockPos(vBaseX + lx, Level2ChunkGenerator.FLOOR_Y + 1, vBaseZ + lz);
					BlockState st = l2.getBlockState(p);
					if (hwPos == null && st.is(Level2Blocks.HANDWHEEL_MANIFOLD)) hwPos = p;
					if (consolePos == null && st.is(Level2Blocks.VALVE_CONTROL_CONSOLE)) consolePos = p;
				}
			}
			check(hwPos != null && consolePos != null, "Phase 4: missing handwheel/console in VALVE_CONTROL_ROOM");
			long nowTick = l2.getGameTime();
			Level2UtilityEvents.recordValveTurn(sp, hwPos, nowTick);
			check(Level2UtilityEvents.tryPhantomValveHiss(l2, sp, nowTick + 80, true),
					"Phase 4: tryPhantomValveHiss failed");
			Level2UtilityEvents.tryGaugeNeedleJump(l2, consolePos, sp, 0);
		});
	}

	private static int[] findUtilityRoom(long seed, int hx, int hz, Level2Plan.RoomKind kind, int variant) {
		for (int ring = 0; ring <= 14; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					int rx = hx + dx, rz = hz + dz;
					if (Level2Boiler.at(seed, rx, rz)) continue;
					Level2Plan plan = Level2Plan.of(seed, rx, rz);
					for (int r = 0; r < plan.rooms.size(); r++) {
						Level2Plan.Room room = plan.rooms.get(r);
						if (room.kind() != kind || Level2UtilityRooms.variant(seed, rx, rz, room) != variant) continue;
						int probeX = rx * Level2Plan.SIZE + room.x0() + 2;
						int probeZ = rz * Level2Plan.SIZE + room.z0() + 2;
						if (room.kind().renovated() && Level2PoiPlan.site(seed, probeX, probeZ) != null) continue;
						int midX = rx * Level2Plan.SIZE + (room.x0() + room.x1()) / 2;
						int midZ = rz * Level2Plan.SIZE + (room.z0() + room.z1()) / 2;
						if (room.kind().utility() && variant == 2 && Level2PoiPlan.deadBattery(seed, midX, midZ) >= 0) continue;
						if (room.kind().renovated() && Level2PoiPlan.deadBattery(seed, probeX, probeZ) >= 0) continue;
						return new int[] {rx, rz, r};
					}
				}
			}
		}
		return null;
	}

	private static double[] pickUtilityCamera(long seed, int rx, int rz, Level2Plan plan, Level2Plan.Room room) {
		int baseX = rx * Level2Plan.SIZE, baseZ = rz * Level2Plan.SIZE;
		double bestScore = -1.0;
		double bestX = baseX + room.x0() + 2.5, bestZ = baseZ + room.z0() + 2.5, bestYaw = 0.0;
		for (int lx = room.x0() + 1; lx < room.x1(); lx++) {
			for (int lz = room.z0() + 1; lz < room.z1(); lz++) {
				if (Level2Layout.tile(seed, baseX + lx, baseZ + lz).kind() != Kind.ROOM) continue;
				if (Level2UtilityRooms.pieceAt(seed, rx, rz, plan, room, lx, lz, 2) != null) continue;
				for (int yawDeg = 0; yawDeg < 360; yawDeg += 30) {
					double rad = Math.toRadians(yawDeg);
					double fx = -Math.sin(rad), fz = Math.cos(rad);
					double score = 0.0;
					for (int tx = room.x0() + 1; tx < room.x1(); tx++) {
						for (int tz = room.z0() + 1; tz < room.z1(); tz++) {
							double dx = tx - lx, dz = tz - lz;
							double dist = Math.hypot(dx, dz);
							if (dist < 1.8 || dist > 8.5) continue;
							double dot = (dx * fx + dz * fz) / dist;
							if (dot < 0.62) continue;
							for (int h = 1; h <= 2; h++) {
								Level2UtilityRooms.Piece p = Level2UtilityRooms.pieceAt(seed, rx, rz, plan, room, tx, tz, h);
								if (p == null) continue;
								double frontFactor = ((lx - tx) * Level2Plan.DX[p.dir()] + (lz - tz) * Level2Plan.DZ[p.dir()]) > 0 ? 1.4 : 1.0;
								score += frontFactor * dot * switch (p.prop()) {
									case BOOSTER_PUMP_BODY, PIPE_SCHEMATIC_BOARD, VALVE_CONTROL_CONSOLE, FILTRATION_TANK_LOWER, FILTRATION_TANK_UPPER,
											HEAVY_WORKBENCH, PEGBOARD_TOOL_RACK, CREW_LOCKER_LOWER, CREW_LOCKER_UPPER, INSPECTION_LOG_DESK,
											STEAM_HEADER_TANK, STEAM_TRAP_UNIT, MACHINE_CABINET, MACHINE_PANEL, INSULATED_PIPE_ELBOW -> 6.0;
									case PUMP_MOTOR_HOUSING, PUMP_STARTER_CABINET, HANDWHEEL_MANIFOLD, LOCKOUT_VALVE_TAG, CHEMICAL_DOSING_DRUM, SAMPLING_SINK,
											PARTS_DRAWER_CABINET, GAS_CYLINDER_RACK, PUNCH_CLOCK_WALL, CREW_COFFEE_TABLE, CONDENSATE_TANK, LUMBER_STACK -> 4.0;
									default -> 1.5;
								};
							}
						}
					}
					int fxCell = (int) Math.round(lx + fx * 1.5), fzCell = (int) Math.round(lz + fz * 1.5);
					if (fxCell > room.x0() && fxCell < room.x1() && fzCell > room.z0() && fzCell < room.z1()
							&& Level2Layout.tile(seed, baseX + fxCell, baseZ + fzCell).kind() == Kind.ROOM) {
						score += 2.5;
					}
					if (score > bestScore) {
						bestScore = score;
						bestX = baseX + lx + 0.5;
						bestZ = baseZ + lz + 0.5;
						bestYaw = yawDeg;
					}
				}
			}
		}
		return new double[] {bestX, bestZ, bestYaw};
	}

	private static int[] findUtilitySignSpot(long seed, int hx, int hz, int minSignKind, int maxSignKind) {
		for (int ring = 0; ring <= 8; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					int rx = hx + dx, rz = hz + dz;
					if (Level2Boiler.at(seed, rx, rz)) continue;
					int baseX = rx * Level2Plan.SIZE, baseZ = rz * Level2Plan.SIZE;
					for (int lx = 0; lx < Level2Plan.SIZE; lx++) {
						for (int lz = 0; lz < Level2Plan.SIZE; lz++) {
							int wx = baseX + lx, wz = baseZ + lz;
							Level2UtilityRooms.SignSpot spot = Level2UtilityRooms.signAt(seed, wx, wz, 2);
							if (spot == null || spot.signKind() < minSignKind || spot.signKind() > maxSignKind) continue;
							int f = spot.facing();
							if (Level2Layout.tile(seed, wx + Level2Plan.DX[f], wz + Level2Plan.DZ[f]).kind() == Kind.FLOOR
									&& Level2Layout.tile(seed, wx + Level2Plan.DX[f] * 2, wz + Level2Plan.DZ[f] * 2).kind() == Kind.FLOOR) {
								return new int[] {wx, wz, 2, f};
							}
						}
					}
				}
			}
		}
		return null;
	}

	private static void checkBlocks(TestSingleplayerContext game) {
		game.getServer().runOnServer(s -> {
			ServerLevel level = level2(s);
			for (Block block : Level2Blocks.ALL) {
				check(Language.getInstance().has(block.getDescriptionId()), "no name for " + block);
				if (block.getLootTable().isEmpty() || block instanceof DoorBlock) continue;
				var drops = Block.getDrops(block.defaultBlockState(), level, new BlockPos(3, 3, 3), null);
				check(dev.noclip.backrooms.core.LevelBlocks.dropsRight(block, drops), block + " drops itself although a level block, or not although furniture (core.LevelBlocks)");
			}
		});
	}

	/** Every column within 24 blocks of here matches the generator. */
	private static void checkGenerated(ServerLevel level, long seed, BlockPos around) {
		for (int x = around.getX() - 24; x < around.getX() + 24; x++) {
			for (int z = around.getZ() - 24; z < around.getZ() + 24; z++) {
				for (int y : new int[] {0, Level2ChunkGenerator.FLOOR_Y, STAND, STAND + 1, STAND + 2, Level2ChunkGenerator.TOP, Level2ChunkGenerator.CEILING_Y}) {
					BlockState expected = Level2ChunkGenerator.blockAt(seed, x, y, z);
					// The circuit check breaks one lamp and puts the rest of its run out, which may reach what is looked at later.
					BlockState found = level.getBlockState(new BlockPos(x, y, z));
					if (expected.getBlock() instanceof Level2LightBlock lamp && (found.isAir() || found.is(lamp.broken()))) continue;
					// Far enough in, "someone's old arrow" is sometimes chalked on a floor nearby (core.field.Drift).
					if (expected.isAir() && found.is(dev.noclip.backrooms.core.field.FieldKit.CHALK_MARK)) continue;
					check(dev.noclip.backrooms.AfterBeds.differs(expected, found) || found.is(expected.getBlock()),"world differs from generator at " + x + ", " + y + ", " + z + ": " + level.getBlockState(new BlockPos(x, y, z)) + " not " + expected);
				}
			}
		}
	}

	/** The pit, the crawlway, the shaft and the catwalks: a picture of each, and up its stairs or ladder on foot. */
	private static void depths(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		server.runCommand("effect give @a minecraft:night_vision 300 0 true");

		// The sump: seen from the walkway, then up the west stairs from the pit floor.
		int[] pit = nearest(seed, from, tile -> tile.kind() == Kind.PIT, 0);
		Level2Plan.Room sump = hall(seed, pit);
		int baseX = Math.floorDiv(pit[0], Level2Plan.SIZE) * Level2Plan.SIZE, baseZ = Math.floorDiv(pit[1], Level2Plan.SIZE) * Level2Plan.SIZE;
		double x0 = baseX + sump.x0(), z0 = baseZ + sump.z0();
		shoot(context, game, x0 + 2.2, STAND, z0 + 2.2, -45, 30, "level2_sump");
		server.runOnServer(s -> checkGenerated(level2(s), seed, new BlockPos(pit[0], STAND, pit[1])));
		climb(context, game, x0 + 7.5, Level2Layout.PIT_Y + 1, z0 + 7.5, yaw(Level2Plan.WEST), STAND, "out of the sump");

		// The crawlway: the manhole, the passage, and up the ladder at the near end.
		int[] hatch = nearest(seed, from, tile -> tile.kind() == Kind.HATCH, 0);
		int up = Level2Layout.parts(seed, hatch[0], hatch[1])[STAND - 1].data();
		double hx = hatch[0] + 0.5, hz = hatch[1] + 0.5;
		shoot(context, game, hx + Level2Plan.DX[up] * 1.8, STAND, hz + Level2Plan.DZ[up] * 1.8, yaw(Level2Plan.opposite(up)), 40, "level2_manhole");
		shoot(context, game, hx + Level2Plan.DX[up], Level2Layout.CRAWL_Y + 1, hz + Level2Plan.DZ[up], yaw(up), 5, "level2_crawlway");
		climb(context, game, hx, Level2Layout.CRAWL_Y + 1, hz, yaw(Level2Plan.opposite(up)), STAND, "out of the crawlway");

		// The shaft: over the edge without a scratch, and back up.
		int[] mouth = nearest(seed, from, tile -> tile.kind() == Kind.SHAFT, 0,
				(x, z) -> Level2Layout.parts(seed, x, z)[STAND - 1] != null && Level2Layout.parts(seed, x, z)[STAND - 1].kind() == Level2Layout.PartKind.LADDER);
		int away = Level2Layout.parts(seed, mouth[0], mouth[1])[STAND - 1].data();
		double mx = mouth[0] + 0.5, mz = mouth[1] + 0.5;
		shoot(context, game, mx - Level2Plan.DX[away] * 1.4, STAND, mz - Level2Plan.DZ[away] * 1.4, yaw(away), 55, "level2_shaft");
		// Beside the ladder, so nothing but the water breaks the fall.
		int side = (away + 1) & 3;
		server.runCommand("gamemode survival @a");
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.2f %d %.2f",
				mx + Level2Plan.DX[side], STAND, mz + Level2Plan.DZ[side]));
		float health = server.computeOnServer(s -> player(s).getHealth());
		context.waitTicks(60);
		server.runOnServer(s -> {
			check(player(s).getY() < Level2Layout.SHAFT_Y + 3, "did not fall down the shaft: " + player(s).position());
			check(player(s).getHealth() >= health, "falling down the shaft hurt");
		});
		context.getInput().lookAt(yaw(away), -35);
		context.takeScreenshot("level2_shaft_bottom");
		climb(context, game, mx, Level2Layout.SHAFT_Y + 1, mz, yaw(Level2Plan.opposite(away)), STAND, "out of the shaft");

		// The catwalk hall: from below, up the west ladder, and a look round from the deck.
		int[] foot = nearest(seed, from, tile -> tile.kind() == Kind.LADDER, 0,
				(x, z) -> Level2Layout.parts(seed, x, z)[STAND].data() == Level2Plan.EAST);
		double fx = foot[0] + 0.5, fz = foot[1] + 0.5;
		shoot(context, game, fx + 11, STAND, fz + 10, 130, -25, "level2_catwalk_below");
		server.runOnServer(s -> checkGenerated(level2(s), seed, new BlockPos(foot[0], STAND, foot[1])));
		// Up facing the wall, then a step back out onto the deck.
		climb(context, game, fx, STAND, fz, yaw(Level2Plan.WEST), Level2Layout.DECK_Y + 1, "up to the catwalk", yaw(Level2Plan.EAST));
		shoot(context, game, fx + 1, Level2Layout.DECK_Y + 1, fz + 0.5, yaw(Level2Plan.EAST), 20, "level2_catwalk");
		server.runCommand("effect clear @a minecraft:night_vision");
	}

	/** The Zero Boiler: the well from the rim, from below and from the control room, and one ladder really climbed. */
	private static void boiler(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] best = null;
		long closest = Long.MAX_VALUE;
		int hx = Math.floorDiv(from.getX(), Level2Plan.SIZE), hz = Math.floorDiv(from.getZ(), Level2Plan.SIZE);
		for (int rx = hx - 8; rx <= hx + 8; rx++) {
			for (int rz = hz - 8; rz <= hz + 8; rz++) {
				long far = (long) (rx - hx) * (rx - hx) + (long) (rz - hz) * (rz - hz);
				if (far >= closest || !Level2Boiler.at(seed, rx, rz)) continue;
				closest = far;
				best = new int[] {rx, rz};
			}
		}
		check(best != null, "no boiler nearby");
		int x0 = best[0] * Level2Plan.SIZE + Level2Boiler.CELL0 * Level2Plan.CELL;
		int z0 = best[1] * Level2Plan.SIZE + Level2Boiler.CELL0 * Level2Plan.CELL;
		server.runCommand("gamemode spectator @a");
		shoot(context, game, x0 + 2.5, STAND, z0 + 25, -90, 5, "level2_boiler_rim");
		server.runOnServer(s -> checkGenerated(level2(s), seed, new BlockPos(x0 + 2, STAND, z0 + 25)));
		shoot(context, game, x0 + 6.5, Level2Boiler.STOKER + 1, z0 + 6.5, -45, -30, "level2_boiler_from_below");
		shoot(context, game, x0 + 25, Level2Boiler.CONTROL + 1, z0 + 6.5, 0, 40, "level2_boiler_control");
		server.runCommand("effect give @a minecraft:night_vision 60 0 true");
		shoot(context, game, x0 + 4.5, STAND + 7, z0 + 4.5, -45, 35, "level2_boiler_night_vision");
		// Out of the water onto the stoker floor, up the ladder on the west face: a step to the side at the top.
		climb(context, game, x0 + 16.5, Level2Boiler.WATER_TOP, z0 + 20.5, yaw(Level2Plan.EAST), Level2Boiler.STOKER + 1,
				"out of the water", yaw(Level2Plan.SOUTH));
		light(context, game, seed, x0, z0);
		server.runCommand("effect clear @a minecraft:night_vision");
	}

	/** Turns the three valves by hand, waits out the steam, then empties the safe once. */
	private static void light(ClientGameTestContext context, TestSingleplayerContext game, long seed, int x0, int z0) {
		var server = game.getServer();
		BlockPos door = new BlockPos(x0 + 24, Level2Boiler.STOKER + 1, z0 + 17);
		BlockPos safe = new BlockPos(x0 + 21, Level2Boiler.STOKER + 1, z0 + Level2Boiler.ROOM1);
		server.runCommand("gamemode survival @a");
		context.waitTicks(5);
		server.runOnServer(s -> check(!net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.invoker()
				.beforeBlockBreak(level2(s), player(s), door.east(3), level2(s).getBlockState(door.east(3)), null), "the boiler's shell can be broken"));
		int[] cold = server.computeOnServer(s -> brightness(level2(s), x0, z0));
		walkAtDoor(context, game, x0, z0);
		server.runOnServer(s -> check(player(s).getZ() < z0 + 17, "walked through the shut furnace door"));
		// The safe stays shut while the boiler is cold, however you got to it.
		press(context, game, safe, -1, 1);
		server.runOnServer(s -> check(coins(player(s)) == 0, "the safe opened cold"));
		press(context, game, new BlockPos(x0 + 29, Level2Boiler.CONTROL + 1, z0 + 1), 1, 3);
		press(context, game, new BlockPos(x0 + 22, Level2Boiler.GALLERY + 1, z0 + 16), -1, 3);
		press(context, game, new BlockPos(x0 + 22, Level2Boiler.STOKER + 1, z0 + 16), -1, 3);
		steam(context, game, x0, z0);
		// Out of the way of the steam while it blows.
		server.runCommand("gamemode spectator @a");
		shoot(context, game, x0 + 4.5, STAND + 7, z0 + 4.5, -45, 35, "level2_boiler_steaming");
		context.waitTicks(Level2BoilerEvents.WARM_UP + Level2BoilerEvents.PRESSURE);
		server.runOnServer(s -> {
			check(level2(s).getBlockState(door).getValue(DoorBlock.OPEN), "the furnace door did not open");
			check(level2(s).getBlockState(door.east()).getValue(DoorBlock.OPEN), "only half the furnace door opened");
			check(level2(s).getBlockState(new BlockPos(x0 + 24, 43, z0 + 17))
					.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT), "the windows are dark");
		});
		server.runCommand("effect clear @a minecraft:night_vision");
		context.waitTicks(20);
		int[] lit = server.computeOnServer(s -> brightness(level2(s), x0, z0));
		System.out.println("[Level2ClientTest] boiler block light cold " + Arrays.toString(cold) + " lit " + Arrays.toString(lit));
		for (int i = 0; i < lit.length; i++) {
			check(lit[i] >= 7, "dim after ignition at " + Arrays.toString(WALKS[i]) + ": " + lit[i]);
		}
		shoot(context, game, x0 + 2.5, STAND, z0 + 25, -90, 5, "level2_boiler_rim_lit");
		shoot(context, game, x0 + 6.5, Level2Boiler.STOKER + 1, z0 + 6.5, -45, -30, "level2_boiler_from_below_lit");
		shoot(context, game, x0 + 4.5, STAND + 7, z0 + 4.5, -45, 35, "level2_boiler_lit");
		// Straight at the north face: the windows level with the control room, and the ones under the bridges.
		shoot(context, game, x0 + 25.0, Level2Boiler.CONTROL + 1, z0 + 6.5, 0, 0, "level2_boiler_windows_top");
		shoot(context, game, x0 + 25.0, 25, z0 + 5.5, 0, 5, "level2_boiler_windows_low");
		shoot(context, game, x0 + 24.5, Level2Boiler.STOKER + 1, z0 + 15.2, 0, 10, "level2_boiler_door");
		walkAtDoor(context, game, x0, z0);
		server.runOnServer(s -> check(player(s).getZ() > z0 + 19, "could not walk into the storeroom, stopped at z " + (player(s).getZ() - z0)));
		shoot(context, game, x0 + 25.0, Level2Boiler.STOKER + 1, z0 + 19.5, 0, 15, "level2_boiler_storeroom");
		press(context, game, safe, -1, 1);
		server.runOnServer(s -> check(coins(player(s)) == 15, "the safe held " + coins(player(s)) + " coins"));
		press(context, game, safe, -1, 1);
		server.runOnServer(s -> check(coins(player(s)) == 15, "the safe gave twice"));
		server.runOnServer(s -> player(s).getInventory().clearContent());
	}

	/** Points on the walks, {u, y, v}: the rim, the four bridges, both ring walks and the control room. */
	private static final int[][] WALKS = {{2, 33, 2}, {47, 33, 47}, {10, 33, 24}, {39, 33, 25}, {24, 33, 10}, {24, 33, 43},
			{15, 23, 15}, {34, 23, 34}, {25, 23, 15}, {25, 23, 34}, {15, 13, 15}, {34, 13, 34}, {25, 13, 15}, {25, 13, 34}, {25, 41, 5}};

	private static int[] brightness(ServerLevel level, int x0, int z0) {
		return Arrays.stream(WALKS).mapToInt(at -> level.getBrightness(LightLayer.BLOCK, new BlockPos(x0 + at[0], at[1], z0 + at[2]))).toArray();
	}

	/**
	 * Straight after the third valve: a survival player on a vent is scalded once by its blast and pushed; one clinging
	 * to something climbable at another vent is not.
	 */
	private static void steam(ClientGameTestContext context, TestSingleplayerContext game, int x0, int z0) {
		var server = game.getServer();
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		float full = server.computeOnServer(s -> player(s).getHealth());
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.2f 33 %.2f", x0 + 10.9, z0 + 24.5));
		server.runCommand("gamemode survival @a");
		server.waitFor(s -> player(s).getHealth() < full, 400);
		context.waitTicks(40);
		server.runOnServer(s -> {
			float lost = full - player(s).getHealth();
			check(lost > 1 && lost <= 2, "one blast took " + lost);
			check(Math.abs(player(s).getX() - (x0 + 10.9)) > 0.1, "the steam did not push");
		});
		// The next vent of the same group, with scaffolding to cling to.
		BlockPos vent = new BlockPos(x0 + 24, 33, z0 + 10);
		server.runOnServer(s -> level2(s).setBlockAndUpdate(vent, Blocks.SCAFFOLDING.defaultBlockState()));
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.2f 33 %.2f", x0 + 24.5, z0 + 10.5));
		context.waitTicks(5);
		float before = server.computeOnServer(s -> player(s).getHealth());
		context.waitTicks(200);
		server.runOnServer(s -> {
			check(player(s).onClimbable(), "not on the scaffolding");
			check(player(s).getHealth() >= before, "scalded while climbing: " + (before - player(s).getHealth()));
			level2(s).removeBlock(vent, false);
			player(s).setHealth(player(s).getMaxHealth());
		});
	}

	/** In survival, walks south at the furnace door from the stoker floor. */
	private static void walkAtDoor(ClientGameTestContext context, TestSingleplayerContext game, int x0, int z0) {
		var server = game.getServer();
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.2f %d %.2f 0 0",
				x0 + 24.5, Level2Boiler.STOKER + 1, z0 + 15.3));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(15);
		context.getInput().lookAt(0, 0);
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(30);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(5);
	}

	/** In survival, stands a block and a half from a fitting on its z side, looks down at it and right-clicks. */
	private static void press(ClientGameTestContext context, TestSingleplayerContext game, BlockPos at, int side, int times) {
		var server = game.getServer();
		float yaw = side > 0 ? 180 : 0;
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.2f %d %.2f %.1f 40",
				at.getX() + 0.5, at.getY(), at.getZ() + 0.5 + side * 1.3, yaw));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(15);
		context.getInput().lookAt(yaw, 40);
		context.waitTicks(3);
		for (int i = 0; i < times; i++) {
			context.getInput().pressMouse(1);
			context.waitTicks(8);
		}
	}

	private static int coins(ServerPlayer player) {
		return player.getInventory().countItem(dev.noclip.backrooms.core.economy.Economy.LOST_COIN);
	}

	/**
	 * Each point of interest: a picture, and its right-click. Those that give something give it once; maps and notices only
	 * talk.
	 */
	private static void pois(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		server.runCommand("effect give @a minecraft:night_vision 900 0 true");
		server.runOnServer(s -> Level2Hounds.holdOff(s, 20 * 900));
		for (Level2PoiPlan.Poi poi : Level2PoiPlan.Poi.values()) {
			Level2PoiPlan.Thing wanted = switch (poi) {
				case PARTS_TROLLEY -> Level2PoiPlan.Thing.TROLLEY;
				case STRIPPED_WIRING -> Level2PoiPlan.Thing.WIRING;
				case REPAIR_LADDER -> Level2PoiPlan.Thing.TOOLBOX;
				case FOLDING_REST -> Level2PoiPlan.Thing.PAPERS;
				case FLASHLIGHT_CRATE -> Level2PoiPlan.Thing.CRATE;
				case LIQUID_DRUMS -> Level2PoiPlan.Thing.DRUM;
				case JERRY_MAP -> Level2PoiPlan.Thing.MAP;
				case MEG_SUBBASE -> Level2PoiPlan.Thing.NOTICE;
				case RAIL_PREP -> Level2PoiPlan.Thing.PILE;
				case PACKING_ROOM -> Level2PoiPlan.Thing.NUMBERED_CRATE;
				case PC_NOOK -> Level2PoiPlan.Thing.TERMINAL_LIT;
				case VOID_ROPE -> Level2PoiPlan.Thing.ROPE;
				case DERAILED_TRAIN -> Level2PoiPlan.Thing.HOPPER;
				case DEAD_BATTERY -> Level2PoiPlan.Thing.BIG_BATTERY;
				case BURST_MAIN -> Level2PoiPlan.Thing.VALVE;
				case STRAGGLERS_HALL -> Level2PoiPlan.Thing.LOOSE_BOARDS;
				case SURVIVORS_BARRICADE -> Level2PoiPlan.Thing.SATCHEL;
				case TRAM_TERMINUS -> Level2PoiPlan.Thing.CABLE_CART;
				case MACCHINA_HOME -> Level2PoiPlan.Thing.ARMOR_RACK;
				case HOLLOW_WAREHOUSE -> Level2PoiPlan.Thing.BIG_CRATE;
			};
			int h = wanted.height;
			int[] at = nearest(seed, from, tile -> true, 0, (x, z) -> {
				Level2PoiPlan.Spot spot = Level2PoiPlan.at(seed, x, z);
				// the middle drum or map panel, so all three are in the picture
				return spot != null && spot.poi() == poi && spot.at(h) == wanted
						&& (poi != Level2PoiPlan.Poi.LIQUID_DRUMS && poi != Level2PoiPlan.Poi.JERRY_MAP
								|| Math.floorMod(x, Level2Plan.CELL) == 2 || Math.floorMod(z, Level2Plan.CELL) == 2);
			});
			Level2PoiPlan.Spot spot = Level2PoiPlan.at(seed, at[0], at[1]);
			int out = spot.facing();
			boolean room = poi.place == Level2PoiPlan.Place.ROOM;
			double far = room ? 3.5 : 1.7;
			double x = at[0] + 0.5 + Level2Plan.DX[out] * far, z = at[1] + 0.5 + Level2Plan.DZ[out] * far;
			String name = "level2_poi_" + poi.name().toLowerCase(Locale.ROOT);
			server.runCommand("gamemode spectator @a");
			shoot(context, game, x, STAND, z, yaw(Level2Plan.opposite(out)), room ? 18 : wanted.height > 1 ? 10 : 32, name);
			int side = (out + 1) & 3;
			shoot(context, game, x + Level2Plan.DX[side] * 1.6 - Level2Plan.DX[out] * 0.3, STAND, z + Level2Plan.DZ[side] * 1.6 - Level2Plan.DZ[out] * 0.3,
					yaw(Level2Plan.opposite(out)) - (room ? -55 : 40), room ? 18 : 30, name + "_side");
			server.runOnServer(s -> {
				BlockPos pos = new BlockPos(at[0], Level2ChunkGenerator.FLOOR_Y + h, at[1]);
				check(level2(s).getBlockState(pos).is(Level2ChunkGenerator.poi(spot, wanted).getBlock()), poi + " is not in the world: " + level2(s).getBlockState(pos));
				checkGenerated(level2(s), seed, pos);
				player(s).getInventory().clearContent();
				player(s).setHealth(player(s).getMaxHealth());
			});
			if (poi == Level2PoiPlan.Poi.MEG_SUBBASE) checkSupplyChest(game, seed, at);
			if (poi == Level2PoiPlan.Poi.RAIL_PREP) continue;
			// Take down the length of planks in front of the satchel.
			if (poi == Level2PoiPlan.Poi.SURVIVORS_BARRICADE) {
				BlockPos planks = new BlockPos(at[0] + Level2Plan.DX[out], STAND, at[1] + Level2Plan.DZ[out]);
				server.runOnServer(s -> {
					check(level2(s).getBlockState(planks).is(Level2Blocks.PLANK_BARRICADE), "no planks before the satchel");
					level2(s).removeBlock(planks, false);
				});
			}
			if (poi == Level2PoiPlan.Poi.BURST_MAIN) {
				burstMain(context, game, seed, at, out);
				continue;
			}
			// Aim at the thing itself: what hangs is flat on the wall, the rest sit low.
			boolean hung = wanted == Level2PoiPlan.Thing.WIRING || wanted == Level2PoiPlan.Thing.MAP || wanted == Level2PoiPlan.Thing.NOTICE;
			double tx = at[0] + 0.5 - (hung ? Level2Plan.DX[out] * 0.45 : 0), tz = at[1] + 0.5 - (hung ? Level2Plan.DZ[out] * 0.45 : 0);
			double ty = Level2ChunkGenerator.FLOOR_Y + h + (hung ? 0.5
					: wanted == Level2PoiPlan.Thing.PAPERS || wanted == Level2PoiPlan.Thing.ROPE || wanted == Level2PoiPlan.Thing.LOOSE_BOARDS ? 0.05 : 0.35);
			double ax = at[0] + 0.5 + Level2Plan.DX[out] * 1.3, az = at[1] + 0.5 + Level2Plan.DZ[out] * 1.3;
			double dx = tx - ax, dz = tz - az, dy = ty - (STAND + 1.62);
			float aimYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
			float aimPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
			server.runCommand("gamemode survival @a");
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.2f %d %.2f %.1f %.1f", ax, STAND, az, aimYaw, aimPitch));
			game.getConnection().waitForChunksDownload();
			context.waitTicks(10);
			context.getInput().lookAt(aimYaw, aimPitch);
			context.waitTicks(3);
			if (poi == Level2PoiPlan.Poi.LIQUID_DRUMS) {
				context.getInput().pressMouse(1);
				context.waitTicks(8);
				server.runOnServer(s -> check(carried(player(s)) == 0, "a drum gave something without a bottle"));
				server.runCommand("item replace entity @a weapon.mainhand with minecraft:glass_bottle");
				context.waitTicks(5);
			}
			float sanity = server.computeOnServer(s -> PlayerRpg.get(player(s)).sanity());
			context.getInput().pressMouse(1);
			context.waitTicks(10);
			int first = server.computeOnServer(s -> carried(player(s)));
			context.takeScreenshot(name + "_used");
			// The warehouse's lamp goes out when its crate is opened, and comes back.
			if (poi == Level2PoiPlan.Poi.HOLLOW_WAREHOUSE) {
				BlockPos lamp = new BlockPos(at[0], Level2ChunkGenerator.CEILING_Y, at[1]);
				server.runOnServer(s -> {
					BlockState now = level2(s).getBlockState(lamp);
					check(now.getBlock() instanceof Level2AxisBlock && !(now.getBlock() instanceof Level2LightBlock), "the lamp stayed lit: " + now);
				});
				context.waitTicks(220);
				server.runOnServer(s -> check(level2(s).getBlockState(lamp).getBlock() instanceof Level2LightBlock, "the lamp never came back: " + level2(s).getBlockState(lamp)));
			}
			boolean talks = poi == Level2PoiPlan.Poi.JERRY_MAP || poi == Level2PoiPlan.Poi.MEG_SUBBASE;
			if (poi == Level2PoiPlan.Poi.FOLDING_REST || talks) {
				check(!talks || first == 0, poi + " handed out something");
				System.out.println("[Level2ClientTest] " + poi + " at " + at[0] + ", " + at[1] + " found " + first);
				continue;
			}
			server.runOnServer(s -> {
				check(first > 0, poi + " gave nothing");
				check(poi != Level2PoiPlan.Poi.LIQUID_DRUMS || !player(s).getInventory().contains(new ItemStack(Items.GLASS_BOTTLE)),
						"the bottle was not used up");
				check(poi != Level2PoiPlan.Poi.VOID_ROPE || PlayerRpg.get(player(s)).sanity() < sanity, "pulling the rope cost no sanity");
			});
			if (poi == Level2PoiPlan.Poi.LIQUID_DRUMS) server.runCommand("item replace entity @a weapon.mainhand with minecraft:glass_bottle");
			context.waitTicks(5);
			int before = server.computeOnServer(s -> carried(player(s)));
			context.getInput().pressMouse(1);
			context.waitTicks(10);
			int after = server.computeOnServer(s -> carried(player(s)));
			check(after == before, poi + " gave twice: " + before + " then " + after);
			System.out.println("[Level2ClientTest] " + poi + " at " + at[0] + ", " + at[1] + " gave " + first);
		}
		server.runCommand("effect clear @a minecraft:night_vision");
		server.runCommand("gamemode spectator @a");
	}

	/** The cabinet behind the burst main stays shut until the wheel beside it has had three turns. */
	private static void burstMain(ClientGameTestContext context, TestSingleplayerContext game, long seed, int[] valve, int out) {
		var server = game.getServer();
		int[] cabinet = nearest(seed, new BlockPos(valve[0], STAND, valve[1]), tile -> tile.kind() == Kind.POI, 0, (x, z) -> {
			Level2PoiPlan.Spot spot = Level2PoiPlan.at(seed, x, z);
			return spot != null && spot.thing() == Level2PoiPlan.Thing.VALVE_CABINET;
		});
		int[] main = {2 * valve[0] - cabinet[0], 2 * valve[1] - cabinet[1]};
		lookAndClick(context, game, cabinet, out);
		server.runOnServer(s -> check(carried(player(s)) == 0, "the cabinet opened with the steam on"));
		for (int turn = 0; turn < 3; turn++) lookAndClick(context, game, valve, out);
		server.runOnServer(s -> check(level2(s).getBlockState(new BlockPos(main[0], STAND, main[1])).is(Level2Blocks.BURST_MAIN_CLOSED),
				"three turns did not shut the main"));
		lookAndClick(context, game, cabinet, out);
		int first = server.computeOnServer(s -> carried(player(s)));
		check(first > 0, "the cabinet gave nothing");
		context.takeScreenshot("level2_poi_burst_main_used");
		lookAndClick(context, game, cabinet, out);
		int after = server.computeOnServer(s -> carried(player(s)));
		check(after == first, "the cabinet gave twice: " + first + " then " + after);
		System.out.println("[Level2ClientTest] BURST_MAIN at " + valve[0] + ", " + valve[1] + " gave " + first);
	}

	/** Stands 1.3 out from the thing at this column, aims at it and right-clicks. */
	private static void lookAndClick(ClientGameTestContext context, TestSingleplayerContext game, int[] at, int out) {
		double ax = at[0] + 0.5 + Level2Plan.DX[out] * 1.3, az = at[1] + 0.5 + Level2Plan.DZ[out] * 1.3;
		double dx = at[0] + 0.5 - ax, dz = at[1] + 0.5 - az, dy = Level2ChunkGenerator.FLOOR_Y + 1.35 - (STAND + 1.62);
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		game.getServer().runCommand("gamemode survival @a");
		game.getServer().runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.2f %d %.2f %.1f %.1f",
				ax, STAND, az, yaw, pitch));
		context.waitTicks(10);
		context.getInput().lookAt(yaw, pitch);
		context.waitTicks(3);
		context.getInput().pressMouse(1);
		context.waitTicks(10);
	}

	/** The sub-base's chest is within reach of its notice and holds the level's supplies. */
	private static void checkSupplyChest(TestSingleplayerContext game, long seed, int[] notice) {
		int[] chest = nearest(seed, new BlockPos(notice[0], STAND, notice[1]), tile -> tile.kind() == Kind.POI, 0, (x, z) -> {
			Level2PoiPlan.Spot spot = Level2PoiPlan.at(seed, x, z);
			return spot != null && spot.thing() == Level2PoiPlan.Thing.CHEST;
		});
		game.getServer().runOnServer(s -> {
			check(level2(s).getBlockEntity(new BlockPos(chest[0], STAND, chest[1])) instanceof ChestBlockEntity, "no supply chest in the sub-base");
			ChestBlockEntity box = (ChestBlockEntity) level2(s).getBlockEntity(new BlockPos(chest[0], STAND, chest[1]));
			box.unpackLootTable(player(s));
			check(!box.isEmpty(), "the sub-base chest is empty");
		});
	}

	/** How many things the player has, empty bottles aside. */
	private static int carried(ServerPlayer player) {
		int count = 0;
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!stack.is(Items.GLASS_BOTTLE)) count += stack.getCount();
		}
		return count;
	}

	private static Level2Plan.Room hall(long seed, int[] at) {
		Level2Plan plan = Level2Layout.plan(seed, at[0], at[1]);
		int cell = Level2Plan.cell(Math.floorMod(at[0], Level2Plan.SIZE) / Level2Plan.CELL, Math.floorMod(at[1], Level2Plan.SIZE) / Level2Plan.CELL);
		return plan.rooms.get(plan.roomOf[cell]);
	}

	private static void climb(ClientGameTestContext context, TestSingleplayerContext game, double x, int y, double z, float yaw, int top, String what) {
		climb(context, game, x, y, z, yaw, top, what, yaw);
	}

	/**
	 * In survival, from (x, y, z), holds forward facing yaw until up at height top, turns to off, and expects to end up
	 * standing there.
	 */
	private static void climb(ClientGameTestContext context, TestSingleplayerContext game, double x, int y, double z, float yaw, int top, String what, float off) {
		var server = game.getServer();
		server.runCommand("gamemode survival @a");
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.2f %d %.2f %.1f 0", x, y, z, yaw));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		context.getInput().lookAt(yaw, 0);
		context.waitTicks(3);
		double[] highest = {0};
		context.getInput().holdKey(options -> options.keyUp);
		for (int tick = 0; tick < 100 && highest[0] < (off == yaw ? top - 0.05 : top + 0.7); tick++) {
			context.waitTick();
			highest[0] = Math.max(highest[0], context.computeOnClient(client -> client.player.getY()));
		}
		if (off != yaw) context.getInput().lookAt(off, 0);
		context.waitTicks(4);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(10);
		server.runOnServer(s -> check(player(s).getY() >= top - 0.05, "could not walk " + what + ": at " + player(s).position() + " highest " + highest[0]));
	}

	/** Stands in front of a block in a wall, facing it, and right-clicks it at chest height. */
	private static void useBlockFrom(ClientGameTestContext context, TestSingleplayerContext game, int[] at, int out, double distance) {
		var server = game.getServer();
		float yaw = yaw(Level2Plan.opposite(out));
		server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.2f %d %.2f %.1f 20",
				at[0] + 0.5 + Level2Plan.DX[out] * distance, STAND, at[1] + 0.5 + Level2Plan.DZ[out] * distance, yaw));
		server.runCommand("gamemode survival @a");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		context.getInput().lookAt(yaw, 20);
		context.waitTicks(3);
		context.getInput().pressMouse(1);
		context.waitTicks(10);
	}

	private static int litInCircuit(long seed, int x, int z) {
		int[] box = Level2Layout.circuit(x, z);
		int lit = 0;
		for (int a = box[0]; a <= box[2]; a++) {
			for (int b = box[1]; b <= box[3]; b++) {
				Level2Layout.Light light = Level2Layout.light(seed, a, b);
				if (light == Level2Layout.Light.WHITE || light == Level2Layout.Light.WARM || light == Level2Layout.Light.BULB) lit++;
			}
		}
		return lit;
	}

	private static int countLit(ServerLevel level, BlockPos around) {
		int[] box = Level2Layout.circuit(around.getX(), around.getZ());
		int lit = 0;
		for (int x = box[0]; x <= box[2]; x++) {
			for (int z = box[1]; z <= box[3]; z++) {
				// Lamps under low pipes hang a block lower.
				for (int y = around.getY() - 1; y <= around.getY(); y++) {
					if (level.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof Level2LightBlock) lit++;
				}
			}
		}
		return lit;
	}

	private static int[] nearest(long seed, BlockPos from, Predicate<Tile> wanted, int unused) {
		return nearest(seed, from, wanted, unused, (x, z) -> true);
	}

	private interface Where {
		boolean test(int x, int z);
	}

	/** The nearest column (by rings around from) whose tile is wanted. */
	private static int[] nearest(long seed, BlockPos from, Predicate<Tile> wanted, int unused, Where where) {
		int x0 = from.getX(), z0 = from.getZ();
		for (int ring = 0; ring < 900; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					int x = x0 + dx, z = z0 + dz;
					if (wanted.test(Level2Layout.tile(seed, x, z)) && where.test(x, z)) return new int[] {x, z};
				}
			}
		}
		throw new AssertionError("nothing like that within 900 blocks");
	}

	/** The yaw that looks along a plan direction. */
	private static float yaw(int dir) {
		return (float) Math.toDegrees(Math.atan2(-Level2Plan.DX[dir], Level2Plan.DZ[dir]));
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game, double x, double y, double z, float yaw, float pitch, String name) {
		game.getServer().runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_2 run tp @s %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(25);
		game.getConnection().waitForChunksRender();
		context.runOnClient(client -> client.gui.toastManager().clear());
		context.waitTick();
		context.takeScreenshot(name);
	}

	private static ServerLevel level2(MinecraftServer server) {
		ServerLevel active = Level2.active(server);
		return active != null ? active : Level2.open(server);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
