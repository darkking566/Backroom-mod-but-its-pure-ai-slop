package dev.noclip.backrooms.level4;

import dev.noclip.backrooms.TestFilter;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.level0p1.ZenithBlocks;
import dev.noclip.backrooms.level1.Level1Blocks;
import dev.noclip.backrooms.level1.Level1Items;
import dev.noclip.backrooms.level2.Level2Blocks;
import dev.noclip.backrooms.level4.Level4Layout.Kind;
import dev.noclip.backrooms.level4.Level4Layout.Tile;
import dev.noclip.backrooms.level4.Level4Plan.PlacedExit;
import dev.noclip.backrooms.level4.Level4Plan.ZoneKind;
import dev.noclip.backrooms.level4.Level4PoiPlan.PlacedPoi;
import dev.noclip.backrooms.level4.Level4PoiPlan.PoiKind;
import dev.noclip.backrooms.props.BackroomsProps;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plays Level 4 in a real client:
 * - Enter from Level 2 ("4")
 * - Views of open office, rainy double-height atrium, M.E.G. Base Omega, Amor Incrementum, T.B.D., dark wing
 * - Water cooler & fountain capped at 2 Almond Water bottles
 * - Three faction interactions (Omega medic/cot, Amor hostility -> pacified by Brass Crucifix, T.B.D. curio trade)
 * - Entity 2 trap window damage + painting it black
 * - Wild vanishing exit disappearing after losing sight
 * - Dark wing breaker restoring broken lights
 */
public final class Level4ClientTest implements FabricClientGameTest {
	private static final int STAND = Level4ChunkGenerator.FLOOR_Y + 1;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runCommand("gamemode survival @a");
			server.runOnServer(s -> {
				Level4Monsters.holdOff(s, 20 * 60 * 20);
				Level4Wanderers.holdOff(s, 20 * 60 * 20);
				Level4VanishingExits.holdOff(s, 20 * 60 * 20);
			});

			enterFromLevel2(context, game);
			long seed = server.computeOnServer(s -> Level4ChunkGenerator.planSeed(level4(s).getChunkSource().randomState()));
			BlockPos arrival = server.computeOnServer(s -> player(s).blockPosition());
			server.runOnServer(s -> {
				Tile tile = Level4Layout.tile(seed, arrival.getX(), arrival.getZ());
				check(tile.kind() == Kind.AIR, "arrived inside non-air at " + arrival);
				check(!player(s).isInWall(), "arrived inside a wall");
			});

			server.runCommand("gamemode spectator @a");
			if (TestFilter.section("views")) views(context, game, seed, arrival);
			if (TestFilter.section("water")) waterSources(context, game, seed, arrival);
			if (TestFilter.section("factions")) factions(context, game, seed, arrival);
			if (TestFilter.section("windows")) trapWindows(context, game, seed, arrival);
			if (TestFilter.section("vanish")) vanishingExits(context, game, seed, arrival);
			if (TestFilter.section("wanderers")) wanderers(context, game, seed, arrival);
			if (TestFilter.section("extras")) extras(context, game, seed, arrival);
			if (TestFilter.section("pois")) pois(context, game, seed, arrival);
			if (TestFilter.section("office")) officeRooms(context, game, seed, arrival);
			if (TestFilter.section("atriumzero")) atriumZero(context, game, seed, arrival);
			if (TestFilter.section("blocks")) checkBlocks(game);
		}
	}

	private static void enterFromLevel2(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runCommand("execute in noclip_backrooms:level_2 run tp @a 2.5 33 2.5");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		server.runOnServer(s -> check(LevelExits.isOpen("4"), "Level 4 did not open its way in"));
		server.runOnServer(s -> LevelExits.use(player(s), "4"));
		server.waitFor(s -> Level4.is(player(s).level()), 100);
		game.getConnection().waitForChunksDownload();
		context.waitTicks(30);
		game.getConnection().waitForChunksRender();
	}

	private static void views(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		shoot(context, game, from.getX() + 0.5, STAND, from.getZ() + 0.5, 25, 4, false, "level4_open_office");

		int[] atrium = findZone(seed, from, ZoneKind.ATRIUM);
		if (atrium != null) shoot(context, game, atrium[0] + 4.5, STAND, atrium[1] + 4.5, 135, 3, false, "level4_atrium");
		int[] omega = findZone(seed, from, ZoneKind.OMEGA_BASE);
		if (omega != null) {
			shoot(context, game, omega[0] + 0.5, STAND, omega[1] + 2.2, 165, 6, true, "level4_omega_base");
			game.getServer().runOnServer(s -> {
				ServerLevel l4 = level4(s);
				boolean hasDesk = false, hasGlass = false;
				for (int ox = -14; ox <= 14; ox++) {
					for (int oz = -14; oz <= 14; oz++) {
						var st = l4.getBlockState(new BlockPos(omega[0] + ox, STAND, omega[1] + oz));
						var stUp = l4.getBlockState(new BlockPos(omega[0] + ox, STAND + 1, omega[1] + oz));
						if (st.is(Level1Blocks.OFFICE_DESK)) hasDesk = true;
						if (st.is(Level4Blocks.OFFICE_GLASS_WALL) || stUp.is(Level4Blocks.OFFICE_GLASS_WALL)) hasGlass = true;
					}
				}
				check(hasDesk && hasGlass, "expected OMEGA_BASE interior command desks and glass dividers");
			});
		}
		int[] amor = findZone(seed, from, ZoneKind.AMOR_CAMP);
		if (amor != null) shoot(context, game, amor[0] + 0.8, STAND, amor[1] + 1.8, 135, 10, true, "level4_amor_camp");
		int[] tbd = findZone(seed, from, ZoneKind.TBD_ROOM);
		if (tbd != null) shoot(context, game, tbd[0] + 0.5, STAND, tbd[1] + 2.2, 180, 6, true, "level4_tbd_room");
		int[] dark = findZone(seed, from, ZoneKind.DARK_WING);
		if (dark != null) shoot(context, game, dark[0] + 0.5, STAND, dark[1] + 0.5, -35, 4, false, "level4_dark_wing");

		int[] elev = findExitView(seed, from, Level4Exit.ELEVATOR_3);
		if (elev != null) shoot(context, game, elev[2] + 0.5, STAND, elev[3] + 0.5, elev[4], 5, false, "level4_elevator");
		int[] stairs5 = findExitView(seed, from, Level4Exit.OMEGA_STAIRS_5);
		if (stairs5 != null) shoot(context, game, stairs5[2] + 0.5, STAND, stairs5[3] + 0.5, stairs5[4], -8, false, "level4_stairwell");
		int[] base71 = findExitView(seed, from, Level4Exit.BASEMENT_71);
		if (base71 != null) shoot(context, game, base71[2] + 0.5, STAND, base71[3] + 0.5, base71[4], 18, false, "level4_basement");

		// Batch 1 structures: cubicle mazes, unfinished concrete wing, elevated glass skybridge
		int[] cubicle = findKind(seed, from, Kind.CUBICLE_GLASS);
		check(cubicle != null, "expected cubicle glass partition near arrival");
		int[] cubicleStand = indoorStandNextTo(seed, cubicle[0], cubicle[1]);
		if (cubicleStand != null) {
			float cubYaw = (float) (Math.toDegrees(Math.atan2((cubicle[1] + 0.5) - (cubicleStand[1] + 0.5),
					(cubicle[0] + 0.5) - (cubicleStand[0] + 0.5))) - 90.0);
			shoot(context, game, cubicleStand[0] + 0.5, STAND, cubicleStand[1] + 0.5, cubYaw, 10, false, "level4_cubicles");
		}
		game.getServer().runOnServer(s -> {
			ServerLevel l4 = level4(s);
			var lower = l4.getBlockState(new BlockPos(cubicle[0], Level4ChunkGenerator.FLOOR_Y + 1, cubicle[1]));
			var upper = l4.getBlockState(new BlockPos(cubicle[0], Level4ChunkGenerator.FLOOR_Y + 2, cubicle[1]));
			check(lower.is(Level4Blocks.OFFICE_CUBICLE_PANEL) && !lower.getValue(Level4OfficeBlocks.UPPER),
					"cubicle lower half should be thin cubicle panel (upper=false)");
			check(upper.is(Level4Blocks.OFFICE_CUBICLE_PANEL) && upper.getValue(Level4OfficeBlocks.UPPER),
					"cubicle upper half should be thin cubicle panel with frosted glass (upper=true)");
			check(l4.getBlockState(new BlockPos(cubicle[0], Level4ChunkGenerator.FLOOR_Y + 3, cubicle[1])).isAir(),
					"cubicle top clearance should remain open air");
		});

		int[] unfinished = findZone(seed, from, ZoneKind.UNFINISHED_WING);
		if (unfinished != null) {
			shoot(context, game, unfinished[0] + 0.5, STAND, unfinished[1] + 0.5, 35, 5, false, "level4_unfinished_wing");
			game.getServer().runOnServer(s -> {
				ServerLevel l4 = level4(s);
				var fl = l4.getBlockState(new BlockPos(unfinished[0], Level4ChunkGenerator.FLOOR_Y, unfinished[1]));
				check(!fl.is(Level4Blocks.OFFICE_CARPET) && !fl.is(Level4Blocks.OFFICE_DAMP_CARPET),
						"unfinished wing should have bare concrete floor instead of carpet");
			});
		}

		int[] elevBridge = findElevatedBridgeStand(seed, from);
		if (elevBridge != null) {
			shoot(context, game, elevBridge[0] + 0.5, STAND + 2.0, elevBridge[1] + 0.5, elevBridge[2], 3, false, "level4_elevated_bridge");
			Level4Layout.BridgeInfo bridgeInfo = Level4Layout.skybridgeInfo(seed, elevBridge[0], elevBridge[1]);
			boolean ew = bridgeInfo != null && bridgeInfo.eastWest();
			int bdx = ew ? 1 : 0;
			int bdz = ew ? 0 : 1;
			int bx0 = elevBridge[0] - 14 * bdx;
			int bz0 = elevBridge[1] - 14 * bdz;
			shoot(context, game, bx0 + 5 * bdx + 0.5, STAND + 2.0, bz0 + 5 * bdz + 0.5, ew ? 90f : 180f, 20f, false, "level4_elevated_bridge_stairs");
			game.getServer().runOnServer(s -> {
				ServerLevel l4 = level4(s);
				check(l4.getBlockState(new BlockPos(elevBridge[0], Level4ChunkGenerator.FLOOR_Y, elevBridge[1])).isAir(),
						"elevated bridge underside should remain open canyon air");
				check(!l4.getBlockState(new BlockPos(elevBridge[0], Level4ChunkGenerator.FLOOR_Y + 2, elevBridge[1])).isAir(),
						"elevated bridge floor deck should exist at FLOOR_Y + 2");
				Direction forward = ew ? Direction.EAST : Direction.SOUTH;
				Direction backward = forward.getOpposite();
				for (int sPos : new int[] {0, 1, 27, 28}) {
					int sx = bx0 + sPos * bdx, sz = bz0 + sPos * bdz;
					check(!l4.getBlockState(new BlockPos(sx, Level4ChunkGenerator.FLOOR_Y, sz)).isAir(),
							"elevated bridge threshold/landing floor should be solid at s=" + sPos);
					check(l4.getBlockState(new BlockPos(sx, Level4ChunkGenerator.FLOOR_Y + 1, sz)).isAir(),
							"elevated bridge threshold/landing lower clearance should be air at s=" + sPos);
					check(l4.getBlockState(new BlockPos(sx, Level4ChunkGenerator.FLOOR_Y + 2, sz)).isAir(),
							"elevated bridge threshold/landing upper clearance should be air at s=" + sPos);
				}
				for (int[] stair : new int[][] {{2, 1, 0}, {3, 2, 0}, {26, 1, 1}, {25, 2, 1}}) {
					int sPos = stair[0], stepH = stair[1];
					Direction expectedFacing = stair[2] == 0 ? forward : backward;
					int sx = bx0 + sPos * bdx, sz = bz0 + sPos * bdz;
					for (int dy = 0; dy < stepH; dy++) {
						check(l4.getBlockState(new BlockPos(sx, Level4ChunkGenerator.FLOOR_Y + dy, sz)).is(Blocks.POLISHED_ANDESITE),
								"expected polished andesite base under stair at s=" + sPos + " dy=" + dy);
					}
					var stState = l4.getBlockState(new BlockPos(sx, Level4ChunkGenerator.FLOOR_Y + stepH, sz));
					check(stState.is(Blocks.POLISHED_ANDESITE_STAIRS) && stState.getValue(StairBlock.FACING) == expectedFacing,
							"expected aligned stair facing " + expectedFacing + " at s=" + sPos + " stepH=" + stepH);
					check(l4.getBlockState(new BlockPos(sx, Level4ChunkGenerator.FLOOR_Y + stepH + 1, sz)).isAir(),
							"expected stair headroom +1 clear at s=" + sPos);
					check(l4.getBlockState(new BlockPos(sx, Level4ChunkGenerator.FLOOR_Y + stepH + 2, sz)).isAir(),
							"expected stair headroom +2 clear at s=" + sPos);
				}
				for (int sPos : new int[] {4, 24}) {
					int sx = bx0 + sPos * bdx, sz = bz0 + sPos * bdz;
					check(!l4.getBlockState(new BlockPos(sx, Level4ChunkGenerator.FLOOR_Y + 2, sz)).isAir(),
							"elevated bridge midDeck floor should start cleanly at s=" + sPos);
					check(l4.getBlockState(new BlockPos(sx, Level4ChunkGenerator.FLOOR_Y + 3, sz)).isAir()
									&& l4.getBlockState(new BlockPos(sx, Level4ChunkGenerator.FLOOR_Y + 4, sz)).isAir(),
							"elevated bridge midDeck headroom should be clear at s=" + sPos);
				}
			});
		}

		// Batch 2 structures: open-sky lightwell & recessed rain balcony
		int[] lightwell = findZone(seed, from, ZoneKind.LIGHTWELL);
		if (lightwell != null) {
			shoot(context, game, lightwell[0] + 0.5, STAND, lightwell[1] + 0.5, 45, 5, false, "level4_lightwell");
			game.getServer().runOnServer(s -> {
				ServerLevel l4 = level4(s);
				int[] shaft = findLightwellShaft(seed, new BlockPos(lightwell[0], STAND, lightwell[1]));
				check(shaft != null, "expected open-sky shaft inside lightwell");
				check(l4.canSeeSky(new BlockPos(shaft[0], STAND, shaft[1])), "lightwell shaft should see sky");
				check(l4.getBlockState(new BlockPos(shaft[0], Level4ChunkGenerator.FLOOR_Y, shaft[1])).is(net.minecraft.world.level.block.Blocks.WATER),
						"lightwell shaft bottom should hold rain water pool");
			});
		}

		int[] balcony = findKind(seed, from, Kind.BALCONY_FLOOR);
		if (balcony != null) {
			shoot(context, game, balcony[0] + 0.5, STAND, balcony[1] + 0.5, 0, 0, false, "level4_balcony");
			int[] balconyRail = findKind(seed, from, Kind.BALCONY_RAIL);
			game.getServer().runOnServer(s -> {
				ServerLevel l4 = level4(s);
				check(l4.canSeeSky(new BlockPos(balcony[0], STAND, balcony[1])), "recessed rain balcony should see open sky");
				check(!l4.getBlockState(new BlockPos(balcony[0], Level4ChunkGenerator.FLOOR_Y, balcony[1])).isAir(),
						"balcony floor should be solid concrete");
				if (balconyRail != null) {
					var railState = l4.getBlockState(new BlockPos(balconyRail[0], Level4ChunkGenerator.FLOOR_Y + 2, balconyRail[1]));
					check(railState.is(Blocks.IRON_BARS) && ((railState.getValue(BlockStateProperties.EAST) && railState.getValue(BlockStateProperties.WEST))
									|| (railState.getValue(BlockStateProperties.NORTH) && railState.getValue(BlockStateProperties.SOUTH))),
							"balcony iron bar railing should be connected horizontally");
				}
			});
		}

		int[] fireDoorView = findFireDoorWithSignView(seed, from);
		if (fireDoorView != null) {
			shoot(context, game, fireDoorView[0] + 0.5, STAND, fireDoorView[1] + 0.5, fireDoorView[6], -8, false, "level4_fire_door");
			game.getServer().runOnServer(s -> {
				ServerLevel l4 = level4(s);
				check(l4.getBlockState(new BlockPos(fireDoorView[2], Level4ChunkGenerator.FLOOR_Y + 1, fireDoorView[3])).is(Level4Blocks.OFFICE_FIRE_DOOR),
						"expected office fire door lower half");
				check(l4.getBlockState(new BlockPos(fireDoorView[2], Level4ChunkGenerator.FLOOR_Y + 2, fireDoorView[3])).is(Level4Blocks.OFFICE_FIRE_DOOR),
						"expected office fire door upper half");
				check(l4.getBlockState(new BlockPos(fireDoorView[2], Level4ChunkGenerator.FLOOR_Y + 3, fireDoorView[3])).is(Level4Blocks.OFFICE_DRYWALL_UPPER),
						"expected solid drywall lintel above office fire door");
				check(l4.getBlockState(new BlockPos(fireDoorView[4], Level4ChunkGenerator.FLOOR_Y + 3, fireDoorView[5])).is(Level4Blocks.OFFICE_EXIT_SIGN),
						"expected exit sign mounted flush on lintel front above door");
			});
		}

		// Batch 3 structures: open elevator shaft lobby & sunken tiered auditorium
		int[] elevLobby = findZone(seed, from, ZoneKind.ELEVATOR_LOBBY);
		if (elevLobby != null) {
			shoot(context, game, elevLobby[0] + 0.5, STAND, elevLobby[1] + 2.0, 180, 10, false, "level4_elevator_lobby");
			game.getServer().runOnServer(s -> {
				ServerLevel l4 = level4(s);
				int[] shaft = findKind(seed, new BlockPos(elevLobby[0], STAND, elevLobby[1]), Kind.ELEVATOR_SHAFT);
				check(shaft != null, "expected open vertical elevator shaft near lobby");
				check(l4.getBlockState(new BlockPos(shaft[0], Level4ChunkGenerator.FLOOR_Y - 12, shaft[1])).isAir(),
						"elevator shaft should drop deeply below FLOOR_Y");
				// +14: a stalled freight elevator hangs iron-bar cables up to FLOOR_Y + 12 in this column
				check(l4.getBlockState(new BlockPos(shaft[0], Level4ChunkGenerator.FLOOR_Y + 14, shaft[1])).isAir(),
						"elevator shaft should rise high above FLOOR_Y");
			});
		}

		int[] auditorium = findZone(seed, from, ZoneKind.AUDITORIUM);
		if (auditorium != null) {
			shoot(context, game, auditorium[0] + 0.5, STAND - 2.0, auditorium[1] + 0.5, 180, 12, false, "level4_auditorium");
			game.getServer().runOnServer(s -> {
				ServerLevel l4 = level4(s);
				check(l4.getBlockState(new BlockPos(auditorium[0], Level4ChunkGenerator.FLOOR_Y, auditorium[1])).isAir(),
						"sunken auditorium floor should be lowered below FLOOR_Y");
				check(!l4.getBlockState(new BlockPos(auditorium[0], Level4ChunkGenerator.FLOOR_Y - 3, auditorium[1])).isAir(),
						"sunken auditorium pit floor should exist at FLOOR_Y - 3");
				boolean hasBench = false, hasDesk = false, hasFrame = false;
				for (int ax = -11; ax <= 11; ax++) {
					for (int az = -11; az <= 11; az++) {
						for (int ay = Level4ChunkGenerator.FLOOR_Y - 3; ay <= Level4ChunkGenerator.FLOOR_Y + 3; ay++) {
							var st = l4.getBlockState(new BlockPos(auditorium[0] + ax, ay, auditorium[1] + az));
							if (st.is(ZenithBlocks.STATION_BENCH)) hasBench = true;
							if (st.is(Level1Blocks.OFFICE_DESK)) hasDesk = true;
							if (st.is(Level4Blocks.OFFICE_ELEVATOR_FRAME)) hasFrame = true;
						}
					}
				}
				check(hasBench && hasDesk && hasFrame,
						"expected tiered benches, stage podium desk, and screen bezel frame in AUDITORIUM");
			});
		}

		// Batch 4 structures: 2-story mezzanine, dark wing ceiling plenum crawlway, sub-level MEP corridor
		int[] mezzanine = findZone(seed, from, ZoneKind.MEZZANINE);
		if (mezzanine != null) {
			shoot(context, game, mezzanine[0] + 0.5, Level4ChunkGenerator.FLOOR_Y + 7.0, mezzanine[1] + 0.5, 135, 12, false, "level4_mezzanine");
			game.getServer().runOnServer(s -> {
				ServerLevel l4 = level4(s);
				check(!l4.getBlockState(new BlockPos(mezzanine[0], Level4ChunkGenerator.FLOOR_Y + 6, mezzanine[1])).isAir(),
						"mezzanine 2F floor slab should exist at FLOOR_Y + 6");
				check(l4.getBlockState(new BlockPos(mezzanine[0], Level4ChunkGenerator.FLOOR_Y + 7, mezzanine[1])).isAir(),
						"mezzanine 2F headroom should remain clear air");
			});
		}

		int[] tunnelSpot = findSubTunnelCorridor(seed, from);
		if (tunnelSpot != null) {
			shoot(context, game, tunnelSpot[0] + 0.5, Level4ChunkGenerator.FLOOR_Y - 5.0, tunnelSpot[1] + 0.5, 90, 2, false, "level4_sub_tunnel");
			game.getServer().runOnServer(s -> {
				ServerLevel l4 = level4(s);
				check(l4.getBlockState(new BlockPos(tunnelSpot[0], Level4ChunkGenerator.FLOOR_Y - 5, tunnelSpot[1])).isAir(),
						"sub-level MEP tunnel corridor should be hollow at FLOOR_Y - 5");
				var subFloor = l4.getBlockState(new BlockPos(tunnelSpot[0], Level4ChunkGenerator.FLOOR_Y - 6, tunnelSpot[1]));
				check(subFloor.is(Level2Blocks.FLOOR_CABLE_DUCT) || subFloor.is(Level2Blocks.DRAIN_GRATE),
						"expected Level 2 cable duct or drain grate floor in sub-level MEP tunnel");
				var subWallPipe = l4.getBlockState(new BlockPos(tunnelSpot[0], Level4ChunkGenerator.FLOOR_Y - 4, tunnelSpot[1] - 2));
				check(subWallPipe.is(Level2Blocks.STEEL_PIPES) || subWallPipe.is(Level2Blocks.VALVE_PIPES)
						|| subWallPipe.is(Level2Blocks.LEAKING_PIPES) || subWallPipe.is(Level2Blocks.MACHINE_PANEL),
						"expected mounted Level 2 wall pipes in sub-level MEP tunnel");
			});
		}

		if (dark != null) {
			game.getServer().runOnServer(s -> {
				ServerLevel l4 = level4(s);
				int[] plenumSpot = findPlenumCrawl(seed, new BlockPos(dark[0], STAND, dark[1]));
				check(plenumSpot != null, "expected plenum crawlspace above DARK_WING");
				check(l4.getBlockState(new BlockPos(plenumSpot[0], Level4ChunkGenerator.FLOOR_Y + 6, plenumSpot[1])).isAir(),
						"ceiling plenum crawlspace should be hollow at FLOOR_Y + 6");
				boolean hasDuctOrPipe = false;
				for (int px = -12; px <= 12 && !hasDuctOrPipe; px++) {
					for (int pz = -12; pz <= 12; pz++) {
						var st = l4.getBlockState(new BlockPos(dark[0] + px, Level4ChunkGenerator.FLOOR_Y + 8, dark[1] + pz));
						if (st.is(Level2Blocks.OVERHEAD_PIPE_BRIDGE) || st.is(Level4Blocks.OFFICE_ELEVATOR_FRAME)) {
							hasDuctOrPipe = true;
							break;
						}
					}
				}
				check(hasDuctOrPipe, "expected overhead pipe bridges or steel HVAC ducts inside DARK_WING plenum");
			});
		}

		int[] rainView = findRainWindowView(seed, from);
		if (rainView != null) {
			shoot(context, game, rainView[0] + 0.5, STAND, rainView[1] + 0.5, rainView[2], 2, false, "level4_rain_window_view");
			game.getServer().runOnServer(s -> {
				ServerLevel l4 = level4(s);
				check(l4.isRaining(), "Level 4 server should be raining");
				int[] out = findKind(seed, new BlockPos(rainView[0], STAND, rainView[1]), Kind.OUTSIDE_AIR);
				check(out != null, "expected OUTSIDE_AIR near rain window");
				BlockPos outPos = new BlockPos(out[0], STAND + 1, out[1]);
				check(l4.canSeeSky(outPos), "OUTSIDE_AIR should see sky for rain rendering at " + outPos);
				check(l4.getBlockState(new BlockPos(out[0], Level4ChunkGenerator.MAX_Y, out[1])).isAir(),
						"OUTSIDE_AIR MAX_Y should remain open air");
			});
		}
	}

	private static void waterSources(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] cooler = findKind(seed, from, Kind.WATER_COOLER);
		check(cooler != null, "no water cooler found near arrival");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo(cooler[0] + 0.5, STAND, cooler[1] + 1.5);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 4));
		});
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos pos = new BlockPos(cooler[0], STAND, cooler[1]);
			BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false);
			p.gameMode.useItemOn(p, level4(s), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
			p.gameMode.useItemOn(p, level4(s), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
			p.gameMode.useItemOn(p, level4(s), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
			check(level4(s).getBlockState(pos).getValue(Level4WaterSourceBlock.BOTTLES) == 0, "cooler should empty after 2 bottles");
			int almondCount = 0;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				ItemStack st = p.getInventory().getItem(i);
				if (st.is(Level1Items.ALMOND_WATER)) almondCount += st.getCount();
			}
			check(almondCount == 2, "expected exactly 2 Almond Water bottles, got " + almondCount);
		});
		server.runCommand("gamemode spectator @a");
	}

	private static void awaitResidents(TestSingleplayerContext game, long seed, String tag, int count) {
		game.getServer().waitFor(s -> {
			Level4Bases.populateNear(level4(s), seed, player(s));
			return level4(s).getEntitiesOfClass(Person.class, new AABB(player(s).blockPosition()).inflate(28),
					e -> e.entityTags().contains(tag)).size() >= count;
		}, 20 * 20);
	}

	private static void factions(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		// 1. M.E.G. Base Omega: 10 personnel, >= 4 active guards that fight monsters
		int[] omega = findZone(seed, from, ZoneKind.OMEGA_BASE);
		check(omega != null, "no M.E.G. Base Omega found");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> player(s).teleportTo(omega[0] + 0.5, STAND, omega[1] + 0.5));
		game.getConnection().waitForChunksDownload();
		awaitResidents(game, seed, Level4Bases.STAFF_TAG, 10);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Level4Bases.populateNear(level4(s), seed, p);
			var staff = level4(s).getEntitiesOfClass(Person.class, new AABB(p.blockPosition()).inflate(28),
					e -> e.entityTags().contains(Level4Bases.STAFF_TAG));
			check(staff.size() == 10, "expected 10 Omega personnel, got " + staff.size());
			var guards = level4(s).getEntitiesOfClass(Person.class, new AABB(p.blockPosition()).inflate(28),
					e -> e.entityTags().contains(Level4Bases.OMEGA_GUARD_TAG));
			check(guards.size() >= 4, "expected >= 4 Omega guards, got " + guards.size());
			Person guard = guards.getFirst();
			var hound = dev.noclip.backrooms.monsters.Monsters.HOUND.create(level4(s), net.minecraft.world.entity.EntitySpawnReason.NATURAL);
			check(hound != null, "failed to create test hound");
			hound.snapTo(guard.getX() + 3.0, STAND, guard.getZ(), 0, 0);
			hound.addTag("noclip_backrooms_level4_guard_test_hound");
			level4(s).addFreshEntity(hound);
		});
		context.waitTicks(60);
		server.runOnServer(s -> {
			var hounds = level4(s).getEntities(dev.noclip.backrooms.monsters.Monsters.HOUND,
					new AABB(player(s).blockPosition()).inflate(32),
					e -> e.entityTags().contains("noclip_backrooms_level4_guard_test_hound"));
			boolean damagedOrDead = hounds.isEmpty() || hounds.getFirst().getHealth() < hounds.getFirst().getMaxHealth();
			check(damagedOrDead, "Omega guard did not engage nearby monster");
			hounds.forEach(net.minecraft.world.entity.Entity::discard);
		});

		// 2. Amor Incrementum: 10 fightable members, hostile without relic, trade + direct relic offering
		int[] amor = findZone(seed, from, ZoneKind.AMOR_CAMP);
		check(amor != null, "no Amor Incrementum camp found");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setHealth(p.getMaxHealth());
			p.teleportTo(amor[0] + 0.5, STAND, amor[1] + 0.5);
		});
		game.getConnection().waitForChunksDownload();
		awaitResidents(game, seed, Level4Bases.AMOR_TAG, 10);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Level4Bases.populateNear(level4(s), seed, p);
			var cultists = level4(s).getEntitiesOfClass(Person.class, new AABB(p.blockPosition()).inflate(18),
					e -> e.entityTags().contains(Level4Bases.AMOR_TAG));
			check(cultists.size() == 10, "expected 10 Amor members, got " + cultists.size());
			check(!cultists.getFirst().isInvulnerable(), "Amor members should be fightable");
			// Loading the camp takes a while and they are already swinging: start from full health so two hits cannot kill.
			p.setHealth(p.getMaxHealth());
		});
		float beforeHp = server.computeOnServer(s -> player(s).getHealth());
		context.waitTicks(65);
		float afterHp = server.computeOnServer(s -> player(s).getHealth());
		check(afterHp < beforeHp, "Amor Incrementum did not attack outsider without religious relic");

		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Level4Items.BRASS_CRUCIFIX));
			p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Economy.LOST_COIN, 2));
			var cultists = level4(s).getEntitiesOfClass(Person.class, new AABB(p.blockPosition()).inflate(18),
					e -> e.entityTags().contains(Level4Bases.AMOR_TAG));
			check(!cultists.isEmpty(), "expected Amor cultist nearby");
			var res = net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker()
					.interact(p, level4(s), InteractionHand.MAIN_HAND, cultists.getFirst(), null);
			check(res == net.minecraft.world.InteractionResult.SUCCESS, "expected Amor interact to succeed");
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			check(p.getOffhandItem().getCount() == 1, "expected Amor trade to consume 1 lost_coin");
			p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Level4Items.FADED_ICON_FRAME));
			var cultists = level4(s).getEntitiesOfClass(Person.class, new AABB(p.blockPosition()).inflate(18),
					e -> e.entityTags().contains(Level4Bases.AMOR_TAG));
			var offerRes = net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker()
					.interact(p, level4(s), InteractionHand.MAIN_HAND, cultists.getFirst(), null);
			check(offerRes == net.minecraft.world.InteractionResult.SUCCESS, "expected direct relic offer to succeed");
			check(!p.getMainHandItem().is(Level4Items.FADED_ICON_FRAME), "expected direct relic offer to consume faded_icon_frame");
		});

		// 3. T.B.D.: 6 members, refuse hoard crate, only sell useless curios
		int[] tbd = findZone(seed, from, ZoneKind.TBD_ROOM);
		check(tbd != null, "no T.B.D. room found");
		server.runOnServer(s -> player(s).teleportTo(tbd[0] + 0.5, STAND, tbd[1] + 0.5));
		game.getConnection().waitForChunksDownload();
		awaitResidents(game, seed, Level4Bases.TBD_TAG, 6);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Level4Bases.populateNear(level4(s), seed, p);
			var members = level4(s).getEntitiesOfClass(Person.class, new AABB(p.blockPosition()).inflate(18),
					e -> e.entityTags().contains(Level4Bases.TBD_TAG));
			check(members.size() == 6, "expected 6 T.B.D. members, got " + members.size());
			int[] crate = findKind(seed, p.blockPosition(), Kind.TBD_HOARD);
			check(crate != null, "expected T.B.D. hoard crate");
			BlockPos cratePos = new BlockPos(crate[0], STAND, crate[1]);
			BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(cratePos), Direction.SOUTH, cratePos, false);
			var crateRes = p.gameMode.useItemOn(p, level4(s), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
			check(crateRes == net.minecraft.world.InteractionResult.SUCCESS, "expected hoard crate interact");

			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Economy.LOST_COIN, 2));
			var buyRes = net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker()
					.interact(p, level4(s), InteractionHand.MAIN_HAND, members.getFirst(), null);
			check(buyRes == net.minecraft.world.InteractionResult.SUCCESS, "expected T.B.D. trade to succeed");
			check(p.getMainHandItem().getCount() == 1, "expected T.B.D. trade to consume 1 lost_coin");
			boolean gotCurio = false;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				ItemStack st = p.getInventory().getItem(i);
				if (!st.isEmpty() && Level4Items.CURIOS.contains(st.getItem())) gotCurio = true;
			}
			check(gotCurio, "expected T.B.D. to sell only useless curios");
		});
		server.runCommand("gamemode spectator @a");
	}

	private static void trapWindows(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		server.runOnServer(s -> {
			check(Level4Windows.isTrapWindow(Level4Blocks.OFFICE_TRAP_WINDOW.defaultBlockState()), "trap window should be trap");
			check(!Level4Windows.isTrapWindow(Level4Blocks.OFFICE_RAIN_WINDOW.defaultBlockState()), "rain window should be safe");
			check(!Level4Windows.isTrapWindow(Level4Blocks.OFFICE_BLACKED_WINDOW.defaultBlockState()), "blacked window should be safe");
		});

		int[] win = findKind(seed, from, Kind.WINDOW_TRAP);
		check(win != null, "no OFFICE_TRAP_WINDOW found");
		int[] trapStand = indoorStandNextTo(seed, win[0], win[1]);
		double standX = trapStand != null ? trapStand[0] + 0.5 : win[0] + 0.5;
		double standZ = trapStand != null ? trapStand[1] + 0.5 : win[1] + 1.8;
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setHealth(p.getMaxHealth());
			p.teleportTo(standX, STAND, standZ);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			double dx = win[0] + 0.5 - p.getX(), dz = win[1] + 0.5 - p.getZ();
			float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
			p.setYRot(yaw);
			p.setYHeadRot(yaw);
		});
		game.getConnection().waitForChunksDownload();
		server.runOnServer(s -> Level4Windows.spawnNearbyWindowEntities(level4(s), player(s)));
		context.waitTicks(22);
		server.runOnServer(s -> {
			var windows = level4(s).getEntitiesOfClass(
					dev.noclip.backrooms.monsters.windowentity.WindowEntity.class,
					new AABB(new BlockPos(win[0], STAND + 1, win[1])).inflate(6.0));
			check(!windows.isEmpty(), "expected 3D WindowEntity outside trap window at " + win[0] + "," + win[1]);
		});
		game.getConnection().waitForChunksRender();
		context.takeScreenshot("level4_trap_window");

		// Verify walking around to the outdoor/opposite side causes the window-bound entity to vanish rather than hover staring backward
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			double outX = win[0] + 0.5 + (win[0] + 0.5 - standX) * 4.0;
			double outZ = win[1] + 0.5 + (win[1] + 0.5 - standZ) * 4.0;
			p.teleportTo(outX, STAND, outZ);
		});
		context.waitTicks(6);
		server.runOnServer(s -> {
			var leftover = level4(s).getEntitiesOfClass(
					dev.noclip.backrooms.monsters.windowentity.WindowEntity.class,
					new AABB(new BlockPos(win[0], STAND + 1, win[1])).inflate(6.0));
			check(leftover.isEmpty(), "expected WindowEntity to vanish when viewed from opposite/outside side");
			player(s).teleportTo(standX, STAND, standZ);
			player(s).setDeltaMovement(Vec3.ZERO);
			player(s).resetFallDistance();
			player(s).setHealth(player(s).getMaxHealth());
		});
		context.waitTicks(2);

		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos pos = new BlockPos(win[0], STAND + 1, win[1]);
			check(level4(s).getBlockState(pos).is(Level4Blocks.OFFICE_TRAP_WINDOW), "expected trap window at " + pos);
			// Standing within GRAB_DIST, the window's own periodic grab may have just hit; clear its hurt cooldown
			p.invulnerableTime = 0;
			float hpBefore = p.getHealth();
			BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false);
			p.gameMode.useItemOn(p, level4(s), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
			check(p.getHealth() < hpBefore, "expected empty-hand touch on trap window to hurt player");

			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.INK_SAC));
			p.gameMode.useItemOn(p, level4(s), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
			check(level4(s).getBlockState(pos).is(Level4Blocks.OFFICE_BLACKED_WINDOW), "trap window was not painted black");
		});

		// Verify open rain window is safe to view empty-handed, yet still paintable with Charcoal
		int[] rainWin = findKind(seed, from, Kind.WINDOW_RAIN);
		check(rainWin != null, "no OFFICE_RAIN_WINDOW found");
		int[] rainStand = indoorStandNextTo(seed, rainWin[0], rainWin[1]);
		double rStandX = rainStand != null ? rainStand[0] + 0.5 : rainWin[0] + 0.5;
		double rStandZ = rainStand != null ? rainStand[1] + 0.5 : rainWin[1] + 1.8;
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setHealth(p.getMaxHealth());
			p.teleportTo(rStandX, STAND, rStandZ);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		game.getConnection().waitForChunksDownload();
		context.waitTicks(12);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos pos = new BlockPos(rainWin[0], STAND + 1, rainWin[1]);
			if (level4(s).getBlockState(pos).is(Level4Blocks.OFFICE_RAIN_WINDOW)) {
				float hpBefore = p.getHealth();
				BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false);
				p.gameMode.useItemOn(p, level4(s), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
				check(p.getHealth() == hpBefore, "expected empty-hand touch on rain window to be safe");

				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHARCOAL));
				p.gameMode.useItemOn(p, level4(s), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
				check(level4(s).getBlockState(pos).is(Level4Blocks.OFFICE_BLACKED_WINDOW), "rain window was not painted black");
			}
		});
		server.runCommand("gamemode spectator @a");
	}

	private static void vanishingExits(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] found = findVanishingExit(seed, from);
		check(found != null, "no vanishing exit found near arrival");
		server.runOnServer(s -> {
			Level4VanishingExits.setChanceForTest(100);
			Level4VanishingExits.holdOff(s, 0);
		});
		server.runCommand("gamemode survival @a");
		BlockPos exitPos = new BlockPos(found[0], found[1], found[2]);
		server.runOnServer(s -> player(s).teleportTo(found[3] + 0.5, STAND, found[4] + 0.5));
		game.getConnection().waitForChunksDownload();
		// Look at exit
		server.runCommand("rotate @p " + found[5] + " 0");
		context.waitTicks(20);
		// Turn away for > 4 seconds
		server.runCommand("rotate @p " + ((found[5] + 180) % 360) + " 0");
		context.waitTicks(110);
		server.runOnServer(s -> {
			check(!(level4(s).getBlockState(exitPos).getBlock() instanceof Level4ExitBlock),
					"wild vanishing exit did not vanish after looking away at " + exitPos);
			Level4VanishingExits.setChanceForTest(55);
		});
		server.runCommand("gamemode spectator @a");
	}

	private static void wanderers(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo(from.getX() + 0.5, STAND, from.getZ() + 0.5);
		});
		game.getConnection().waitForChunksDownload();
		context.waitTicks(15);

		java.util.UUID[] firstId = new java.util.UUID[1];
		Vec3[] startPos = new Vec3[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			int count = Level4Wanderers.spawnNear(level4(s), seed, p, 3);
			check(count >= 1, "expected at least 1 roaming wanderer to spawn near arrival");
			var list = level4(s).getEntitiesOfClass(Person.class, new AABB(p.blockPosition()).inflate(48),
					e -> e.entityTags().contains(Level4Wanderers.TAG));
			check(!list.isEmpty(), "expected spawned wanderer with tag");
			Person w = list.getFirst();
			firstId[0] = w.getUUID();
			startPos[0] = w.position();
			Tile tile = Level4Layout.tile(seed, w.getBlockX(), w.getBlockZ());
			check(Level4Wanderers.isWanderZone(tile.zone()), "wanderer spawned outside wander zone: " + tile.zone());
			p.teleportTo(w.getX() + 3.0, STAND, w.getZ() + 3.0);
		});
		game.getConnection().waitForChunksDownload();
		server.runOnServer(s -> {
			Person w = (Person) level4(s).getEntity(firstId[0]);
			ServerPlayer p = player(s);
			double dx = w.getX() - p.getX(), dz = w.getZ() - p.getZ();
			float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
			p.setYRot(yaw);
			p.setYHeadRot(yaw);
		});
		context.waitTicks(12);
		game.getConnection().waitForChunksRender();
		context.takeScreenshot("level4_wanderers");

		// Move player away (>4.5 blocks) so wanderer is not paused facing player, then wait for it to stroll
		server.runOnServer(s -> player(s).teleportTo(from.getX() + 0.5, STAND, from.getZ() + 0.5));
		context.waitTicks(140);
		server.runOnServer(s -> {
			Person w = (Person) level4(s).getEntity(firstId[0]);
			check(w != null && w.isAlive(), "wanderer disappeared prematurely");
			double moved = w.position().subtract(startPos[0]).horizontalDistance();
			check(moved > 0.3, "expected wanderer to stroll at least 0.3 blocks, moved=" + moved);

			// Test chat & barter interaction
			ServerPlayer p = player(s);
			p.teleportTo(w.getX() + 1.2, STAND, w.getZ() + 1.2);
			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			var chatRes = net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker()
					.interact(p, level4(s), InteractionHand.MAIN_HAND, w, null);
			check(chatRes == net.minecraft.world.InteractionResult.SUCCESS, "expected wanderer chat to succeed");

			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Economy.LOST_COIN, 2));
			var tradeRes = net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker()
					.interact(p, level4(s), InteractionHand.MAIN_HAND, w, null);
			check(tradeRes == net.minecraft.world.InteractionResult.SUCCESS, "expected wanderer barter to succeed");
			check(p.getMainHandItem().getCount() == 1, "expected wanderer barter to consume 1 lost_coin");
			int almond = 0, bottles = 0;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				ItemStack st = p.getInventory().getItem(i);
				if (st.is(Level1Items.ALMOND_WATER)) almond += st.getCount();
				if (st.is(Items.GLASS_BOTTLE)) bottles += st.getCount();
			}
			check(almond >= 1 && bottles >= 1, "expected Almond Water and Glass Bottle from wanderer barter");

			// Also verify T.B.D. curios can be sold to wanderers for Backrooms common currency + sterile bandage (2026-11-29:
			// no credits in the Backrooms)
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Level4Items.CALENDAR_1998));
			long creditsBefore = p.getInventory().countItem(Economy.LOST_COIN);
			var curioRes = net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker()
					.interact(p, level4(s), InteractionHand.MAIN_HAND, w, null);
			check(curioRes == net.minecraft.world.InteractionResult.SUCCESS, "expected wanderer curio trade to succeed");
			check(!p.getMainHandItem().is(Level4Items.CALENDAR_1998), "expected wanderer curio trade to consume calendar_1998");
			check(p.getInventory().countItem(Economy.LOST_COIN) >= creditsBefore + 2,
					"expected wanderer curio trade to give 2 coins");
			boolean hasBandage = false;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				if (p.getInventory().getItem(i).is(dev.noclip.backrooms.items.BackroomsItems.STERILE_BANDAGE)) hasBandage = true;
			}
			check(hasBandage, "expected wanderer curio trade to grant sterile_bandage");
		});
		server.runCommand("gamemode spectator @a");
	}

	private static void extras(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		server.runCommand("gamemode survival @a");

		// 1. Scattered Almond Water bottle cluster pickup
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.getInventory().clearContent();
			p.teleportTo(from.getX() + 0.5, STAND, from.getZ() + 0.5);
			BlockPos clusterPos = new BlockPos(from.getX(), STAND, from.getZ() + 1);
			level4(s).setBlock(clusterPos, Level4Blocks.ALMOND_BOTTLE_CLUSTER.defaultBlockState(), 3);
			BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clusterPos), Direction.NORTH, clusterPos, false);
			p.gameMode.useItemOn(p, level4(s), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
			check(level4(s).getBlockState(clusterPos).isAir(), "almond_bottle_cluster should vanish after pickup");
			int water = 0;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				ItemStack st = p.getInventory().getItem(i);
				if (st.is(Level1Items.ALMOND_WATER)) water += st.getCount();
			}
			check(water >= 1, "expected at least 1 Almond Water from cluster, got " + water);
		});

		// 2. Client-only Smiler rumor: active on client, zero server Smiler entities
		context.runOnClient(client -> check(Level4Client.triggerRumorForTest(client), "expected client-only rumor Smiler to spawn"));
		context.runOnClient(client -> check(Level4Client.hasActiveRumor(), "expected active rumor Smiler on client"));
		server.runOnServer(s -> {
			var smilers = level4(s).getEntities(dev.noclip.backrooms.monsters.Monsters.SMILER,
					new AABB(player(s).blockPosition()).inflate(32), e -> true);
			check(smilers.isEmpty(), "Smiler rumor must remain 100% client-only with zero server entities");
		});
		context.runOnClient(Level4Client::clearForTest);

		// 3. Settled at M.E.G. Base Omega -> returning from Level 2 brings player back to settled Omega Base
		int[] omega = findZone(seed, from, ZoneKind.OMEGA_BASE);
		check(omega != null, "no OMEGA_BASE found near arrival");
		int[] cot = null;
		for (int dx = -20; dx <= 20 && cot == null; dx++) {
			for (int dz = -20; dz <= 20; dz++) {
				if (Level4Layout.tile(seed, omega[0] + dx, omega[1] + dz).kind() == Kind.OMEGA_COT) {
					cot = new int[] {omega[0] + dx, omega[1] + dz};
					break;
				}
			}
		}
		check(cot != null, "no OMEGA_COT found inside Omega Base");
		int cotX = cot[0], cotZ = cot[1];
		BlockPos[] settledPos = new BlockPos[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo(cotX + 1.5, STAND, cotZ + 0.5);
		});
		game.getConnection().waitForChunksDownload();
		context.waitTicks(10);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos cotPos = new BlockPos(cotX, STAND, cotZ);
			BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(cotPos), Direction.EAST, cotPos, false);
			p.gameMode.useItemOn(p, level4(s), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
			settledPos[0] = p.blockPosition();
		});

		server.runCommand("execute in noclip_backrooms:level_2 run tp @a 2.5 33 2.5");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(15);
		server.runOnServer(s -> LevelExits.use(player(s), "4"));
		server.waitFor(s -> Level4.is(player(s).level()), 100);
		game.getConnection().waitForChunksDownload();
		context.waitTicks(15);
		server.runOnServer(s -> {
			BlockPos returned = player(s).blockPosition();
			check(returned.closerThan(settledPos[0], 8.0),
					"expected return to settled Omega Base near " + settledPos[0] + ", got " + returned);
		});
		server.runCommand("gamemode spectator @a");
	}

	private static void pois(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();

		// 1. Breakroom corner
		int[] breakroom = findPoi(seed, from, PoiKind.BREAKROOM_CORNER);
		check(breakroom != null, "no BREAKROOM_CORNER POI found");
		shoot(context, game, breakroom[0] + 3.5, STAND, breakroom[2] + 3.5, poiYawTo(breakroom[3]), 14, false, "level4_poi_breakroom");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			int[] counterUv = Level4PoiPlan.uvToLocal(breakroom[3], 1, 1);
			int[] sinkUv = Level4PoiPlan.uvToLocal(breakroom[3], 3, 1);
			check(l4.getBlockState(new BlockPos(breakroom[0] + counterUv[0], STAND, breakroom[2] + counterUv[1]))
					.is(ZenithBlocks.KITCHEN_COUNTER), "expected Zenith KITCHEN_COUNTER in BREAKROOM_CORNER");
			check(l4.getBlockState(new BlockPos(breakroom[0] + sinkUv[0], STAND, breakroom[2] + sinkUv[1]))
					.is(ZenithBlocks.KITCHEN_SINK), "expected Zenith KITCHEN_SINK in BREAKROOM_CORNER");
		});

		// 2. M.E.G. chalk wall
		int[] chalk = findPoi(seed, from, PoiKind.MEG_CHALK_WALL);
		check(chalk != null, "no MEG_CHALK_WALL POI found");
		int chalkDir = chalk[3], chalkRoom = chalk[5];
		int sx, sz;
		float chalkYaw;
		if (chalkRoom == -2) {
			sx = chalk[0] + 1;
			sz = chalk[2];
			chalkYaw = 90;
		} else {
			int[] uv = Level4PoiPlan.uvToLocal(chalkDir, 2, 1);
			sx = chalk[0] + uv[0];
			sz = chalk[2] + uv[1];
			chalkYaw = poiYawTo(chalkDir);
		}
		shoot(context, game, sx + (chalkRoom == -2 ? 1.5 : Level4Plan.DX[chalkDir] * 1.6 + 0.5),
				STAND, sz + (chalkRoom == -2 ? 0.5 : Level4Plan.DZ[chalkDir] * 1.6 + 0.5),
				chalkYaw, 0, false, "level4_poi_chalk");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			BlockPos signPos = new BlockPos(sx, STAND + 1, sz);
			check(l4.getBlockState(signPos).is(Level4Blocks.MEG_CHALK_SIGN), "expected meg_chalk_sign at " + signPos);
			ServerPlayer p = player(s);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(signPos), Direction.UP, signPos, false));
		});
		server.runCommand("gamemode spectator @a");

		// 3. Sealed meeting room (screenshot + tear caution tape)
		int[] meeting = findPoi(seed, from, PoiKind.SEALED_MEETING_ROOM);
		check(meeting != null, "no SEALED_MEETING_ROOM POI found");
		int doorDir = Level4Plan.opposite(meeting[3]);
		int dx = meeting[0] + (doorDir == Level4Plan.WEST ? 0 : doorDir == Level4Plan.EAST ? Level4Plan.CELL : 3);
		int dz = meeting[2] + (doorDir == Level4Plan.NORTH ? 0 : doorDir == Level4Plan.SOUTH ? Level4Plan.CELL : 3);
		shoot(context, game, dx + Level4Plan.DX[doorDir] * 2.2 + 0.5, STAND, dz + Level4Plan.DZ[doorDir] * 2.2 + 0.5,
				poiYawTo(doorDir), 6, false, "level4_poi_meeting");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			BlockPos tapePos = new BlockPos(dx, STAND, dz);
			check(l4.getBlockState(tapePos).is(Level4Blocks.CAUTION_TAPE_BARRIER), "expected caution_tape_barrier at " + tapePos);
			ServerPlayer p = player(s);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(tapePos), Direction.UP, tapePos, false));
			check(l4.getBlockState(tapePos).isAir() && l4.getBlockState(tapePos.above()).isAir(), "expected caution tape torn to air");
		});
		server.runCommand("gamemode spectator @a");

		// 4. Ceiling drip spot (screenshot + bottle murky water)
		int[] drip = findPoi(seed, from, PoiKind.CEILING_DRIP_SPOT);
		check(drip != null, "no CEILING_DRIP_SPOT POI found");
		shoot(context, game, drip[0] + 1.2, STAND, drip[2] + 1.2, -45, 2, false, "level4_poi_drip");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
			BlockPos bucket = new BlockPos(drip[0] + 3, STAND, drip[2] + 3);
			check(l4.getBlockState(bucket).is(Level4Blocks.DRIP_BUCKET)
					&& l4.getBlockState(bucket).getValue(Level4Blocks.DripBucketBlock.WATER_LEVEL) == 2,
					"expected DRIP_BUCKET at level 2 in CEILING_DRIP_SPOT");
			p.gameMode.useItemOn(p, l4, p.getMainHandItem(), InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(bucket), Direction.UP, bucket, false));
			check(p.getInventory().countItem(BackroomsItems.MURKY_WATER_VIAL) >= 1, "expected murky_water_vial from drip bucket");
			check(l4.getBlockState(bucket).getValue(Level4Blocks.DripBucketBlock.WATER_LEVEL) == 1,
					"expected DRIP_BUCKET water level to drop to 1 after bottling");
		});
		server.runCommand("gamemode spectator @a");

		// 5. Active terminal island
		int[] terminal = findPoi(seed, from, PoiKind.ACTIVE_TERMINAL_ISLAND);
		check(terminal != null, "no ACTIVE_TERMINAL_ISLAND POI found");
		shoot(context, game, terminal[0] + 1.4, STAND, terminal[2] + 1.4, -45, 14, false, "level4_poi_terminal");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			boolean foundDeskPc = false;
			for (int cx = 0; cx < Level4Plan.CELL; cx++) {
				for (int cz = 0; cz < Level4Plan.CELL; cz++) {
					BlockPos deskPos = new BlockPos(terminal[0] + cx, STAND, terminal[2] + cz);
					check(!l4.getBlockState(deskPos).is(BackroomsProps.PROP_DESKTOP_COMPUTER),
							"terminal computer should sit on a desk, not on the floor at " + deskPos);
					if (l4.getBlockState(deskPos).is(Level1Blocks.OFFICE_DESK)
							&& l4.getBlockState(deskPos.above()).is(BackroomsProps.PROP_DESKTOP_COMPUTER)) {
						foundDeskPc = true;
					}
				}
			}
			check(foundDeskPc, "expected desktop computer sitting on office_desk inside ACTIVE_TERMINAL_ISLAND");
		});

		// 6. Window paint cart (screenshot + grab dye & paint adjacent trap window)
		int[] cart = findPoi(seed, from, PoiKind.WINDOW_PAINT_CART);
		check(cart != null, "no WINDOW_PAINT_CART POI found");
		int[] barrelUv = Level4PoiPlan.uvToLocal(cart[3], 3, 1);
		int bx = cart[0] + barrelUv[0], bz = cart[2] + barrelUv[1];
		shoot(context, game, bx + Level4Plan.DX[cart[3]] * 2.0 + 0.5, STAND, bz + Level4Plan.DZ[cart[3]] * 2.0 + 0.5,
				poiYawTo(cart[3]), 10, false, "level4_poi_paint_cart");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			p.getInventory().clearContent();
			BlockPos barrel = new BlockPos(bx, STAND, bz);
			int[] paintUv = Level4PoiPlan.uvToLocal(cart[3], 2, 1);
			check(l4.getBlockState(new BlockPos(cart[0] + paintUv[0], STAND, cart[2] + paintUv[1])).is(Level4Blocks.PAINT_BUCKET),
					"expected PAINT_BUCKET on paint cart");
			check(l4.getBlockState(barrel).is(Level4Blocks.INDUSTRIAL_TOOLBOX),
					"expected INDUSTRIAL_TOOLBOX on paint cart at " + barrel);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrel), Direction.UP, barrel, false));
			var blackDye = BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("black_dye"));
			check(p.getInventory().countItem(blackDye) >= 2 && p.getInventory().countItem(Items.CHARCOAL) >= 1,
					"expected black dye and charcoal from paint cart");
			int[] trapUv = Level4PoiPlan.uvToLocal(cart[3], 3, 0);
			int wallDir = Level4Plan.opposite(cart[3]);
			int wx = cart[0] + (wallDir == Level4Plan.SOUTH ? 3 : wallDir == Level4Plan.EAST ? Level4Plan.CELL : trapUv[0]);
			int wz = cart[2] + (wallDir == Level4Plan.SOUTH ? Level4Plan.CELL : wallDir == Level4Plan.EAST ? 3 : trapUv[1]);
			BlockPos trapPos = new BlockPos(wx, STAND + 1, wz);
			check(l4.getBlockState(trapPos).is(Level4Blocks.OFFICE_TRAP_WINDOW), "expected trap window near paint cart at " + trapPos);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(blackDye));
			p.gameMode.useItemOn(p, l4, p.getMainHandItem(), InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(trapPos), Direction.UP, trapPos, false));
			check(l4.getBlockState(trapPos).is(Level4Blocks.OFFICE_BLACKED_WINDOW), "expected trap window painted black");
		});
		server.runCommand("gamemode spectator @a");

		// 7. Missing wanderer camp (screenshot + 1-time loot)
		int[] camp = findPoi(seed, from, PoiKind.MISSING_WANDERER_CAMP);
		check(camp != null, "no MISSING_WANDERER_CAMP POI found");
		int campStandY = camp[4] + 1;
		BlockPos[] campBarrelRef = new BlockPos[1];
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			player(s).teleportTo(camp[0] + 3.5, campStandY, camp[2] + 3.5);
			boolean hasBag = false, hasLight = false;
			for (int x = camp[0]; x < camp[0] + Level4Plan.CELL; x++) {
				for (int z = camp[2]; z < camp[2] + Level4Plan.CELL; z++) {
					BlockPos cand = new BlockPos(x, campStandY, z);
					var st = l4.getBlockState(cand);
					if (campBarrelRef[0] == null && st.is(Level4Blocks.MEG_SUPPLY_CRATE)) {
						campBarrelRef[0] = cand;
					}
					if (st.is(Level4Blocks.CAMP_SLEEPING_BAG)) hasBag = true;
					if (st.is(Level1Blocks.FLOODLIGHT)) hasLight = true;
				}
			}
			check(campBarrelRef[0] != null, "expected MEG_SUPPLY_CRATE inside MISSING_WANDERER_CAMP");
			check(hasBag && hasLight, "expected CAMP_SLEEPING_BAG and FLOODLIGHT inside MISSING_WANDERER_CAMP");
		});
		game.getConnection().waitForChunksDownload();
		BlockPos cb = campBarrelRef[0];
		double camX = cb.getX() + 0.5 + (cb.getX() - camp[0] <= 2 ? 1.8 : -1.8);
		double camZ = cb.getZ() + 0.5 + (cb.getZ() - camp[2] <= 2 ? 1.8 : -1.8);
		float campYaw = (float) (Math.toDegrees(Math.atan2((cb.getZ() + 0.5) - camZ, (cb.getX() + 0.5) - camX)) - 90.0);
		shoot(context, game, camX, campStandY, camZ, campYaw, 18, false, "level4_poi_camp");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			p.getInventory().clearContent();
			BlockPos campBarrel = cb;
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(campBarrel), Direction.UP, campBarrel, false));
			int firstBandages = p.getInventory().countItem(Level1Items.BANDAGE);
			check(firstBandages >= 1, "expected bandage from wanderer camp barrel");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(campBarrel), Direction.UP, campBarrel, false));
			check(p.getInventory().countItem(Level1Items.BANDAGE) == firstBandages, "camp barrel loot must be one-time only");
		});
		server.runCommand("gamemode spectator @a");

		// 10. Amor field shrine (screenshot + breaking planter triggers desecration flag)
		int[] shrine = findPoi(seed, from, PoiKind.AMOR_FIELD_SHRINE);
		check(shrine != null, "no AMOR_FIELD_SHRINE POI found");
		shoot(context, game, shrine[0] + 1.5, STAND, shrine[2] + 1.5, -45, 18, false, "level4_poi_amor_shrine");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			BlockPos planterPos = new BlockPos(shrine[0] + 3, Level4ChunkGenerator.FLOOR_Y, shrine[2] + 3);
			check(l4.getBlockState(planterPos).is(Level4Blocks.AMOR_PLANTER), "expected amor_planter at " + planterPos);
			p.teleportTo(planterPos.getX() + 0.5, STAND, planterPos.getZ() + 1.5);
			check(p.gameMode.destroyBlock(planterPos), "failed to break shrine planter in survival");
			check(Level4PoiEvents.isAmorDesecrated(l4, p.getUUID()), "breaking shrine must mark player as Amor desecrated");
		});
		server.runCommand("gamemode spectator @a");

		// === BATCH 2 POIs (#8, #9, #11, #12, #14, #15) ===

		// 8. Locked PBX Room (locked iron door refuses hand, opens with CROWBAR; 1-time parts + breaker toggle)
		int[] pbx = findPoi(seed, from, PoiKind.LOCKED_PBX_ROOM);
		check(pbx != null, "no LOCKED_PBX_ROOM POI found");
		int pbxDoorDir = Level4Plan.opposite(pbx[3]);
		int pbxDx = pbx[0] + (pbxDoorDir == Level4Plan.WEST ? 0 : pbxDoorDir == Level4Plan.EAST ? Level4Plan.CELL : 3);
		int pbxDz = pbx[2] + (pbxDoorDir == Level4Plan.NORTH ? 0 : pbxDoorDir == Level4Plan.SOUTH ? Level4Plan.CELL : 3);
		shoot(context, game, pbxDx + Level4Plan.DX[pbxDoorDir] * 2.2 + 0.5, STAND, pbxDz + Level4Plan.DZ[pbxDoorDir] * 2.2 + 0.5,
				poiYawTo(pbxDoorDir), 6, false, "level4_poi_pbx");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			p.getInventory().clearContent();
			BlockPos doorPos = new BlockPos(pbxDx, STAND, pbxDz);
			check(l4.getBlockState(doorPos).is(Blocks.IRON_DOOR), "expected locked iron door at " + doorPos);
			check(!l4.getBlockState(doorPos).getValue(DoorBlock.OPEN), "PBX iron door should start locked");
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(doorPos), Direction.UP, doorPos, false));
			check(!l4.getBlockState(doorPos).getValue(DoorBlock.OPEN), "empty hand must not open PBX iron door");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Level1Items.CROWBAR));
			p.gameMode.useItemOn(p, l4, p.getMainHandItem(), InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(doorPos), Direction.UP, doorPos, false));
			check(l4.getBlockState(doorPos).getValue(DoorBlock.OPEN), "crowbar should pry open PBX iron door");

			int[] pbxBarrelUv = Level4PoiPlan.uvToLocal(pbx[3], 5, 2);
			int[] rack1Uv = Level4PoiPlan.uvToLocal(pbx[3], 1, 5);
			int[] rack2Uv = Level4PoiPlan.uvToLocal(pbx[3], 2, 5);
			check(l4.getBlockState(new BlockPos(pbx[0] + rack1Uv[0], STAND, pbx[2] + rack1Uv[1])).is(ZenithBlocks.SERVER_RACK)
					&& l4.getBlockState(new BlockPos(pbx[0] + rack2Uv[0], STAND, pbx[2] + rack2Uv[1])).is(ZenithBlocks.SERVER_RACK),
					"expected Zenith SERVER_RACK inside PBX room");
			BlockPos barrelPos = new BlockPos(pbx[0] + pbxBarrelUv[0], STAND, pbx[2] + pbxBarrelUv[1]);
			check(l4.getBlockState(barrelPos).is(Level4Blocks.INDUSTRIAL_TOOLBOX),
					"expected INDUSTRIAL_TOOLBOX inside PBX room at " + barrelPos);
			p.teleportTo(pbx[0] + 3.5, STAND, pbx[2] + 3.5);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			int batteries = p.getInventory().countItem(BackroomsItems.BATTERY_CELL);
			check(batteries == 1 && p.getInventory().countItem(BackroomsItems.CAPACITOR) >= 1, "expected PBX electrical parts");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			check(p.getInventory().countItem(BackroomsItems.BATTERY_CELL) == batteries, "PBX toolbox loot must be one-time only");

			int[] breakerUv = Level4PoiPlan.uvToLocal(pbx[3], 5, 5);
			BlockPos breakerPos = new BlockPos(pbx[0] + breakerUv[0], STAND + 1, pbx[2] + breakerUv[1]);
			check(l4.getBlockState(breakerPos).is(Level4Blocks.OFFICE_BREAKER),
					"expected wall OFFICE_BREAKER inside PBX room at " + breakerPos);
			var brRes = p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(breakerPos), Direction.UP, breakerPos, false));
			check(brRes == net.minecraft.world.InteractionResult.SUCCESS, "PBX breaker switch failed");
		});
		server.runCommand("gamemode spectator @a");

		// 9. Delayed reflection dark mirror (screenshot + single 2-tall silhouette + touch + 3s stare sanity drain)
		int[] mirror = findPoi(seed, from, PoiKind.DELAYED_REFLECTION_MIRROR);
		check(mirror != null, "no DELAYED_REFLECTION_MIRROR POI found");
		BlockPos[] mirrorBlockRef = new BlockPos[2]; // [0]=mirror (prefers silhouette=2), [1]=stand
		int mirrorBaseY = mirror[4];
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			player(s).teleportTo(mirror[0] + 3.5, mirrorBaseY + 1, mirror[2] + 3.5);
			boolean sawTop = false, sawPlain = false;
			for (int my : new int[] {mirrorBaseY + 3, mirrorBaseY + 2}) {
				for (int x = mirror[0]; x <= mirror[0] + Level4Plan.CELL; x++) {
					for (int z = mirror[2]; z <= mirror[2] + Level4Plan.CELL; z++) {
						BlockPos cand = new BlockPos(x, my, z);
						var bs = l4.getBlockState(cand);
						if (!bs.is(Level4Blocks.OFFICE_DARK_MIRROR)) continue;
						int sil = bs.getValue(Level4Blocks.OfficeDarkMirrorBlock.SILHOUETTE);
						if (sil == 2) sawTop = true;
						if (sil == 0) sawPlain = true;
						if (mirrorBlockRef[0] == null || sil == 2) {
							for (Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
								BlockPos st = new BlockPos(x + d.getStepX() * 2, mirrorBaseY + 1, z + d.getStepZ() * 2);
								BlockPos mid = new BlockPos(x + d.getStepX(), mirrorBaseY + 1, z + d.getStepZ());
								if (l4.getBlockState(st).isAir() && l4.getBlockState(st.above()).isAir()
										&& l4.getBlockState(mid).isAir() && l4.getBlockState(mid.above()).isAir()
										&& Level4Layout.tile(seed, st.getX(), st.getZ()).walkable()) {
									mirrorBlockRef[0] = cand;
									mirrorBlockRef[1] = st;
									break;
								}
							}
						}
					}
				}
			}
			check(sawTop && sawPlain, "expected single 2-tall silhouette (silhouette=2) flanked by plain mirror panes (silhouette=0)");
			check(mirrorBlockRef[0] != null && mirrorBlockRef[1] != null, "expected OFFICE_DARK_MIRROR and walkable viewpoint");
		});
		game.getConnection().waitForChunksDownload();
		BlockPos mBlock = mirrorBlockRef[0], mStand = mirrorBlockRef[1];
		double mdx = (mBlock.getX() + 0.5) - (mStand.getX() + 0.5);
		double mdy = (mBlock.getY() + 0.5) - (mStand.getY() + 1.62);
		double mdz = (mBlock.getZ() + 0.5) - (mStand.getZ() + 0.5);
		float mYaw = (float) Math.toDegrees(Math.atan2(-mdx, mdz));
		float mPitch = (float) Math.toDegrees(-Math.atan2(mdy, Math.hypot(mdx, mdz)));
		shoot(context, game, mStand.getX() + 0.5, mStand.getY(), mStand.getZ() + 0.5, mYaw, mPitch, false, "level4_poi_mirror");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			var touchRes = p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(mBlock), Direction.UP, mBlock, false));
			check(touchRes == net.minecraft.world.InteractionResult.SUCCESS, "expected mirror touch response");
			dev.noclip.backrooms.core.rpg.PlayerRpg.set(p,
					dev.noclip.backrooms.core.rpg.PlayerRpg.get(p).withSanity(40.0F));
		});
		context.waitTicks(70);
		server.runOnServer(s -> {
			float sanAfter = dev.noclip.backrooms.core.rpg.PlayerRpg.get(player(s)).sanity();
			check(sanAfter < 40.0F, "staring at OFFICE_DARK_MIRROR should drain sanity, was " + sanAfter);
		});
		server.runCommand("gamemode spectator @a");

		// 11. T.B.D. overflow wire cage (screenshot + 1-time loot)
		int[] cage = findPoi(seed, from, PoiKind.TBD_OVERFLOW_CAGE);
		check(cage != null, "no TBD_OVERFLOW_CAGE POI found");
		shoot(context, game, cage[0] + 2.5, STAND, cage[2] + 5.5, -90, 8, false, "level4_poi_tbd_cage");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			check(l4.getBlockState(new BlockPos(cage[0] + 5, STAND, cage[2] + 5)).is(Level4Blocks.TBD_HOARD_CRATE),
					"expected TBD_HOARD_CRATE in cage");
			check(l4.getBlockState(new BlockPos(cage[0] + 6, STAND, cage[2] + 5)).is(Level4Blocks.TBD_CURIO_SHELF),
					"expected TBD_CURIO_SHELF in cage");
			var cageCorner = l4.getBlockState(new BlockPos(cage[0] + 4, STAND, cage[2] + 4));
			check(cageCorner.is(Blocks.IRON_BARS) && cageCorner.getValue(BlockStateProperties.EAST)
					&& cageCorner.getValue(BlockStateProperties.SOUTH),
					"expected connected iron bars corner in TBD_OVERFLOW_CAGE");
			check(l4.getBlockState(new BlockPos(cage[0] + 5, Level4ChunkGenerator.FLOOR_Y + 3, cage[2] + 5)).is(Blocks.IRON_BARS),
					"expected enclosed iron bars roof mesh over TBD_OVERFLOW_CAGE");
			BlockPos barrelPos = new BlockPos(cage[0] + 5, STAND, cage[2] + 6);
			BlockPos safePos = new BlockPos(cage[0] + 6, STAND, cage[2] + 6);
			check(l4.getBlockState(barrelPos).is(Level4Blocks.MEG_SUPPLY_CRATE)
					&& l4.getBlockState(safePos).is(Level4Blocks.OFFICE_STEEL_SAFE),
					"expected MEG_SUPPLY_CRATE and OFFICE_STEEL_SAFE inside TBD_OVERFLOW_CAGE");
			p.getInventory().clearContent();
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			int count1 = 0;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) count1 += p.getInventory().getItem(i).getCount();
			check(count1 >= 1, "expected loot from TBD overflow cage barrel");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			int count2 = 0;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) count2 += p.getInventory().getItem(i).getCount();
			check(count2 == count1, "TBD cage barrel loot must be one-time only");
		});
		server.runCommand("gamemode spectator @a");

		// 12. Plenum maintenance hub (screenshot inside ceiling plenum + 1-time toolbox loot)
		int[] hub = findPoi(seed, from, PoiKind.PLENUM_MAINTENANCE_HUB);
		check(hub != null, "no PLENUM_MAINTENANCE_HUB POI found");
		shoot(context, game, hub[0] + 4.3, Level4ChunkGenerator.FLOOR_Y + 6.0, hub[2] + 4.3, 135, 10, false, "level4_poi_plenum_hub");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			check(l4.getBlockState(new BlockPos(hub[0] + 3, Level4ChunkGenerator.FLOOR_Y + 5, hub[2] + 3)).is(Blocks.IRON_BARS),
					"expected iron bars peep grate below plenum hub");
			check(l4.getBlockState(new BlockPos(hub[0] + 2, Level4ChunkGenerator.FLOOR_Y + 5, hub[2] + 3)).is(Blocks.POLISHED_ANDESITE),
					"expected polished andesite platform in plenum hub");
			check(l4.getBlockState(new BlockPos(hub[0] + 4, Level4ChunkGenerator.FLOOR_Y + 8, hub[2] + 4)).is(Level1Blocks.CAGED_LAMP),
					"expected hanging caged lamp in plenum hub");
			p.getInventory().clearContent();
			BlockPos barrelPos = new BlockPos(hub[0] + 2, Level4ChunkGenerator.FLOOR_Y + 6, hub[2] + 2);
			check(l4.getBlockState(barrelPos).is(Level4Blocks.INDUSTRIAL_TOOLBOX),
					"expected INDUSTRIAL_TOOLBOX inside PLENUM_MAINTENANCE_HUB");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			int gears = p.getInventory().countItem(BackroomsItems.STEEL_GEAR);
			check(gears == 1 && p.getInventory().countItem(BackroomsItems.IRON_PIPE) == 1, "expected plenum toolbox loot");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			check(p.getInventory().countItem(BackroomsItems.STEEL_GEAR) == gears, "plenum toolbox loot must be one-time only");
		});
		server.runCommand("gamemode spectator @a");

		// 14. Stalled freight elevator (screenshot from threshold + descend cab + 1-time accident crate)
		int[] fe = findPoi(seed, from, PoiKind.STALLED_FREIGHT_ELEVATOR);
		check(fe != null, "no STALLED_FREIGHT_ELEVATOR POI found");
		shoot(context, game, fe[0] + 3.5, STAND, fe[2] + 3.5, 180, 28, false, "level4_poi_freight_elev");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			check(l4.getBlockState(new BlockPos(fe[0] + 2, STAND, fe[2] + 2)).is(Level4Blocks.OFFICE_ELEVATOR_FRAME),
					"expected dedicated OFFICE_ELEVATOR_FRAME on freight elevator threshold");
			check(l4.getBlockState(new BlockPos(fe[0] + 3, Level4ChunkGenerator.FLOOR_Y, fe[2] + 1)).is(Blocks.IRON_TRAPDOOR),
					"expected open iron trapdoor on stalled cab roof");
			check(l4.getBlockState(new BlockPos(fe[0] + 3, Level4ChunkGenerator.FLOOR_Y - 1, fe[2] + 1)).is(Blocks.LADDER),
					"expected ladder down into stalled freight cab");
			check(l4.getBlockState(new BlockPos(fe[0] + 2, Level4ChunkGenerator.FLOOR_Y - 3, fe[2] + 1)).is(Blocks.REDSTONE_TORCH),
					"expected emergency redstone torch inside stalled freight cab");
			check(l4.getBlockState(new BlockPos(fe[0] + 4, STAND + 1, fe[2] + 2)).is(Level4Blocks.CAUTION_TAPE_BARRIER),
					"expected caution tape barrier across freight elevator gap");
			p.teleportTo(fe[0] + 3.5, Level4ChunkGenerator.FLOOR_Y - 3, fe[2] + 1.5);
			p.getInventory().clearContent();
			BlockPos barrelPos = new BlockPos(fe[0] + 4, Level4ChunkGenerator.FLOOR_Y - 3, fe[2] + 1);
			check(l4.getBlockState(barrelPos).is(Level4Blocks.MEG_SUPPLY_CRATE),
					"expected MEG_SUPPLY_CRATE inside STALLED_FREIGHT_ELEVATOR");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			int alloys = p.getInventory().countItem(Level1Items.ALLOY);
			check(alloys >= 2 && p.getInventory().countItem(Level1Items.BANDAGE) >= 2
					&& p.getInventory().countItem(BackroomsItems.PURIFIED_ALMOND_ESSENCE) >= 1,
					"expected M.E.G. accident crate loot in stalled freight cab");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			check(p.getInventory().countItem(Level1Items.ALLOY) == alloys, "accident crate loot must be one-time only");
		});
		server.runCommand("gamemode spectator @a");

		// 15. Evacuated outpost (screenshot + cot heals without overwriting Omega respawn + 1-time locker)
		int[] outpost = findPoi(seed, from, PoiKind.EVACUATED_OUTPOST);
		check(outpost != null, "no EVACUATED_OUTPOST POI found");
		shoot(context, game, outpost[0] + 4.5, STAND, outpost[2] + 4.5, 135, 14, false, "level4_poi_outpost");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			dev.noclip.backrooms.core.trip.Trips.settle(p, LevelData.RespawnData.of(l4.dimension(), from, 0.0F, 0.0F));
			var settledBefore = dev.noclip.backrooms.core.trip.Trips.settledSpot(p);
			p.setHealth(4.0F);
			dev.noclip.backrooms.core.rpg.PlayerRpg.set(p,
					dev.noclip.backrooms.core.rpg.PlayerRpg.get(p).withSanity(15.0F));

			BlockPos cotPos = new BlockPos(outpost[0] + 2, STAND, outpost[2] + 2);
			check(l4.getBlockState(cotPos).is(Level4Blocks.OMEGA_COT), "expected OMEGA_COT at evacuated outpost");
			check(l4.getBlockState(new BlockPos(outpost[0] + Level4Plan.CELL + 2, STAND, outpost[2] + Level4Plan.CELL + 2))
					.is(Level1Blocks.FLOODLIGHT), "expected FLOODLIGHT at evacuated outpost");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(cotPos), Direction.UP, cotPos, false));
			check(p.getHealth() > 4.0F, "outpost cot should heal player");
			check(dev.noclip.backrooms.core.rpg.PlayerRpg.get(p).sanity() > 15.0F, "outpost cot should restore sanity");
			check(java.util.Objects.equals(settledBefore, dev.noclip.backrooms.core.trip.Trips.settledSpot(p)),
					"EVACUATED_OUTPOST cot must NEVER overwrite Omega settled base");

			p.getInventory().clearContent();
			BlockPos lockerPos = new BlockPos(outpost[0] + 5, STAND, outpost[2] + 2);
			check(l4.getBlockState(lockerPos).is(Level4Blocks.OMEGA_LOCKER), "expected OMEGA_LOCKER at evacuated outpost");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(lockerPos), Direction.UP, lockerPos, false));
			check(p.getInventory().countItem(Level1Items.BANDAGE) == 1
					&& p.getInventory().countItem(Level1Items.ALMOND_WATER) == 1,
					"expected evacuated outpost locker depleted supplies");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(lockerPos), Direction.UP, lockerPos, false));
			check(p.getInventory().countItem(Level1Items.ALMOND_WATER) == 1,
					"outpost locker loot must be one-time only");
		});
		server.runCommand("gamemode spectator @a");

		// === BATCH 3 POIs (#13, #16, #17) ===

		// 13. Storm breach corridor (shattered outer window sill + storm carpet + washed-in supply barrel)
		int[] storm = findPoi(seed, from, PoiKind.STORM_BREACH_CORRIDOR);
		check(storm != null, "no STORM_BREACH_CORRIDOR POI found");
		int[] stormCamUv = Level4PoiPlan.uvToLocal(storm[3], 3, 5);
		int stormWallDir = Level4Plan.opposite(storm[3]);
		shoot(context, game, storm[0] + stormCamUv[0] + 0.5, STAND, storm[2] + stormCamUv[1] + 0.5,
				poiYawTo(storm[3]), 8, false, "level4_poi_storm_breach");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			int[] wallUv = Level4PoiPlan.uvToLocal(storm[3], 3, 0);
			int wx = storm[0] + (stormWallDir == Level4Plan.SOUTH ? 3 : stormWallDir == Level4Plan.EAST ? Level4Plan.CELL : wallUv[0]);
			int wz = storm[2] + (stormWallDir == Level4Plan.SOUTH ? Level4Plan.CELL : stormWallDir == Level4Plan.EAST ? 3 : wallUv[1]);
			check(l4.getBlockState(new BlockPos(wx, STAND, wz)).is(Level4Blocks.OFFICE_RADIATOR_WALL),
					"expected 1-block radiator sill at storm breach");
			check(l4.getBlockState(new BlockPos(wx, STAND + 1, wz)).isAir(),
					"expected open air shattered storm breach at " + wx + "," + wz);
			check(l4.getBlockState(new BlockPos(storm[0] + 3, Level4ChunkGenerator.FLOOR_Y + 5, storm[2] + 3))
					.is(Level4Blocks.OFFICE_TROFFER_BROKEN), "expected broken troffer over storm breach corridor");

			int[] stBarrelUv = Level4PoiPlan.uvToLocal(storm[3], 4, 2);
			BlockPos barrelPos = new BlockPos(storm[0] + stBarrelUv[0], STAND, storm[2] + stBarrelUv[1]);
			check(l4.getBlockState(barrelPos).is(Level4Blocks.MEG_SUPPLY_CRATE),
					"expected MEG_SUPPLY_CRATE in STORM_BREACH_CORRIDOR");
			p.getInventory().clearContent();
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			int batteries = p.getInventory().countItem(BackroomsItems.BATTERY_CELL);
			check(batteries >= 1 && p.getInventory().countItem(Items.GLASS_BOTTLE) >= 2,
					"expected storm-washed battery cells and glass bottles");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			check(p.getInventory().countItem(BackroomsItems.BATTERY_CELL) == batteries,
					"storm breach barrel loot must be one-time only");
		});
		server.runCommand("gamemode spectator @a");

		// 16. Corrupted Red Atrium (poisonous crimson pool + sneak-sample Toxic Spore Sac & Red Room Shard)
		int[] redAtrium = findPoi(seed, from, PoiKind.CORRUPTED_RED_ATRIUM);
		check(redAtrium != null, "no CORRUPTED_RED_ATRIUM POI found");
		shoot(context, game, redAtrium[0] + 0.5, STAND, redAtrium[2] + 0.5, -45, 16, false, "level4_poi_red_atrium");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			BlockPos poolPos = new BlockPos(redAtrium[0] + 3, STAND, redAtrium[2] + 2);
			check(l4.getBlockState(poolPos).is(Level4Blocks.CORRUPTED_FOUNTAIN_POOL),
					"expected CORRUPTED_FOUNTAIN_POOL at " + poolPos);
			check(l4.getBlockState(new BlockPos(redAtrium[0] + 2, STAND, redAtrium[2] + 2)).is(Level2Blocks.VOID_CONCRETE)
					&& l4.getBlockState(new BlockPos(redAtrium[0] + 2, STAND + 1, redAtrium[2] + 2)).is(Level1Blocks.DESK_PLANT_DEAD),
					"expected VOID_CONCRETE basin and DESK_PLANT_DEAD at corrupted red atrium corners");
			check(!l4.getBlockState(poolPos).getValue(Level4Blocks.CorruptedFountainPoolBlock.SAMPLED),
					"corrupted pool should start unsampled");
			p.teleportTo(redAtrium[0] + 3.5, STAND, redAtrium[2] + 1.5);
			p.removeAllEffects();
			dev.noclip.backrooms.core.rpg.PlayerRpg.set(p,
					dev.noclip.backrooms.core.rpg.PlayerRpg.get(p).withSanity(40.0F));
			p.setShiftKeyDown(false);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(poolPos), Direction.NORTH, poolPos, false));
			check(p.hasEffect(net.minecraft.world.effect.MobEffects.POISON)
					&& p.hasEffect(net.minecraft.world.effect.MobEffects.NAUSEA),
					"drinking directly from corrupted pool must inflict POISON and NAUSEA");
			check(dev.noclip.backrooms.core.rpg.PlayerRpg.get(p).sanity() < 40.0F,
					"drinking from corrupted pool must drain sanity");

			p.removeAllEffects();
			p.getInventory().clearContent();
			p.setShiftKeyDown(true);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(poolPos), Direction.NORTH, poolPos, false));
			check(l4.getBlockState(poolPos).getValue(Level4Blocks.CorruptedFountainPoolBlock.SAMPLED),
					"sneak-sampling should lower corrupted pool");
			check(p.getInventory().countItem(BackroomsItems.TOXIC_SPORE_SAC) == 1
					&& p.getInventory().countItem(BackroomsItems.RED_ROOM_SHARD) == 1,
					"expected 1 toxic_spore_sac and 1 red_room_shard from careful sampling");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(poolPos), Direction.NORTH, poolPos, false));
			check(p.getInventory().countItem(BackroomsItems.TOXIC_SPORE_SAC) == 1,
					"corrupted pool sampling must be one-time only");
			p.setShiftKeyDown(false);
		});
		server.runCommand("gamemode spectator @a");

		// 17. Sub-tunnel abyss door (chiller salvage + deep dark pit + Basement 71/2 exit door)
		int[] abyss = findPoi(seed, from, PoiKind.SUBTUNNEL_ABYSS_DOOR);
		check(abyss != null, "no SUBTUNNEL_ABYSS_DOOR POI found");
		shoot(context, game, abyss[0] + 3.5, Level4ChunkGenerator.FLOOR_Y - 5, abyss[2] + 2.5, 0, 22, false, "level4_poi_abyss_door");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			check(l4.getBlockState(new BlockPos(abyss[0] + 1, Level4ChunkGenerator.FLOOR_Y - 16, abyss[2] + 6))
					.is(Blocks.CONCRETE.black()), "expected black concrete abyss pit floor at FLOOR_Y - 16");
			check(l4.getBlockState(new BlockPos(abyss[0] + 1, Level4ChunkGenerator.FLOOR_Y - 5, abyss[2] + 5))
					.is(Level4Blocks.OFFICE_ELEVATOR_FRAME), "expected gunmetal chiller tower at abyss threshold");
			check(l4.getBlockState(new BlockPos(abyss[0] + 3, Level4ChunkGenerator.FLOOR_Y - 9, abyss[2] + 8))
					.is(Blocks.STONE_BRICK_STAIRS), "expected 3-wide descending stone stairs above abyss chasm");
			check(l4.getBlockState(new BlockPos(abyss[0] + 3, Level4ChunkGenerator.FLOOR_Y - 11, abyss[2] + 12))
					.is(Level4Blocks.OFFICE_BASEMENT_71), "expected abyss exit door at deep south landing");

			p.getInventory().clearContent();
			BlockPos barrelPos = new BlockPos(abyss[0] + 2, Level4ChunkGenerator.FLOOR_Y - 5, abyss[2] + 4);
			check(l4.getBlockState(barrelPos).is(Level4Blocks.INDUSTRIAL_TOOLBOX),
					"expected INDUSTRIAL_TOOLBOX at SUBTUNNEL_ABYSS_DOOR chiller");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			check(p.getInventory().countItem(BackroomsItems.ELECTRIC_MOTOR) == 1
					&& p.getInventory().countItem(BackroomsItems.PIPE_VALVE) == 1,
					"expected electric_motor and pipe_valve from chiller barrel");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			check(p.getInventory().countItem(BackroomsItems.ELECTRIC_MOTOR) == 1,
					"chiller barrel loot must be one-time only");
		});
		server.runCommand("gamemode spectator @a");

		// === BATCH 4 POIs (#18, #19, #20) ===

		// 18. Frozen Friday 1998 (all lit + dry carpet + monster-free + silent + 1998 desk drawer)
		int[] frozen = findPoi(seed, from, PoiKind.FROZEN_FRIDAY_1998);
		check(frozen != null, "no FROZEN_FRIDAY_1998 POI found");
		shoot(context, game, frozen[0] + 1.5, STAND, frozen[2] + 1.5, -45, 10, false, "level4_poi_frozen_1998");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			check(Level4PoiPlan.isFrozenFriday(seed, frozen[0] + 3, frozen[2] + 3),
					"expected isFrozenFriday at 1998 anchor");
			check(l4.getBlockState(new BlockPos(frozen[0] + 3, Level4ChunkGenerator.FLOOR_Y, frozen[2] + 3))
					.is(Level4Blocks.OFFICE_CARPET), "expected spotless dry carpet in Frozen Friday 1998");
			check(l4.getBlockState(new BlockPos(frozen[0] + 3, Level4ChunkGenerator.FLOOR_Y + 5, frozen[2] + 3))
					.is(Level4Blocks.OFFICE_TROFFER_LIT), "expected 100% lit troffers in Frozen Friday 1998");
			check(l4.getBlockState(new BlockPos(frozen[0] + 2, STAND, frozen[2] + 4))
					.is(Level1Blocks.OFFICE_DESK), "expected OFFICE_DESK in Frozen Friday 1998");
			check(l4.getBlockState(new BlockPos(frozen[0] + 2, STAND + 1, frozen[2] + 4))
					.is(BackroomsProps.PROP_DESKTOP_COMPUTER), "expected desktop computer sitting on desk in Frozen Friday 1998");
			check(l4.getBlockState(new BlockPos(frozen[0] + 2, STAND, frozen[2] + 3))
					.is(BackroomsProps.PROP_OFFICE_CHAIR), "expected OFFICE_CHAIR facing desk in Frozen Friday 1998");
			int frozenSecondary = 0;
			boolean sawSecondaryDeskPc = false;
			for (int dci = -2; dci <= 2; dci++) {
				for (int dcj = -2; dcj <= 2; dcj++) {
					if (dci == 0 && dcj == 0) continue;
					int fsx = frozen[0] + dci * Level4Plan.CELL;
					int fsz = frozen[2] + dcj * Level4Plan.CELL;
					if (!Level4PoiPlan.isFrozenFriday(seed, fsx + 3, fsz + 3)) continue;
					frozenSecondary++;
					if (l4.getBlockState(new BlockPos(fsx + 2, STAND, fsz + 4)).is(Level1Blocks.OFFICE_DESK)
							&& l4.getBlockState(new BlockPos(fsx + 2, STAND + 1, fsz + 4)).is(BackroomsProps.PROP_DESKTOP_COMPUTER)) {
						sawSecondaryDeskPc = true;
					}
				}
			}
			check(frozenSecondary == 0 || sawSecondaryDeskPc, "expected secondary Frozen Friday cells to be furnished with desk + PC");
			p.getInventory().clearContent();
			BlockPos barrelPos = new BlockPos(frozen[0] + 5, STAND, frozen[2] + 2);
			check(l4.getBlockState(barrelPos).is(Level4Blocks.OFFICE_STEEL_SAFE),
					"expected OFFICE_STEEL_SAFE in Frozen Friday 1998");
			p.teleportTo(frozen[0] + 4.5, STAND, frozen[2] + 2.5);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			check(p.getInventory().countItem(Level4Items.CALENDAR_1998) == 1
					&& p.getInventory().countItem(Economy.LOST_COIN) == 2
					&& p.getInventory().countItem(Level1Items.ALMOND_WATER) >= 2,
					"expected 1998 desk drawer loot");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			check(p.getInventory().countItem(Level4Items.CALENDAR_1998) == 1,
					"Frozen Friday drawer loot must be one-time only");
		});
		server.runCommand("gamemode spectator @a");

		// 19. Inverted Mirror Lightwell (double-height mirrored gallery + eye-level upside-down shaft + permanent Level 13 exit + cache)
		int[] inv = findPoi(seed, from, PoiKind.INVERTED_MIRROR_LIGHTWELL);
		check(inv != null, "no INVERTED_MIRROR_LIGHTWELL POI found");
		shoot(context, game, inv[0] + 4.5, STAND, inv[2] + 4.5, -45, -16, false, "level4_poi_inverted_well");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			check(Level4PoiPlan.isInvertedLightwell(seed, inv[0] + 3, inv[2] + 3),
					"expected isInvertedLightwell at ring anchor");
			check(Level4PoiPlan.isInvertedLightwell(seed, inv[0] + Level4Plan.CELL + 3, inv[2] + Level4Plan.CELL + 3),
					"expected isInvertedLightwell across shaft center");
			check(l4.getBlockState(new BlockPos(inv[0] + 2, STAND, inv[2] + 1)).is(Level4Blocks.OFFICE_DOOR_13),
					"expected permanent OFFICE_DOOR_13 inside inverted lightwell");
			check(l4.getBlockState(new BlockPos(inv[0] + 1, STAND, inv[2] + 1)).is(Level4Blocks.OFFICE_DARK_MIRROR),
					"expected dark mirror portal frame around Level 13 exit door");
			check(l4.getBlockState(new BlockPos(inv[0] + 3, Level4ChunkGenerator.FLOOR_Y + 10, inv[2] + 3))
					.is(Level4Blocks.OFFICE_CARPET), "expected upside-down carpet ceiling over inverted lightwell ring");
			check(l4.getBlockState(new BlockPos(inv[0] + Level4Plan.CELL + 1, Level4ChunkGenerator.FLOOR_Y + 13, inv[2] + Level4Plan.CELL + 3))
					.is(Level4Blocks.OFFICE_CARPET), "expected inverted ceiling carpet overhead in lightwell shaft rim");
			var rimMirror = l4.getBlockState(new BlockPos(inv[0] + Level4Plan.CELL + 1, Level4ChunkGenerator.FLOOR_Y + 12, inv[2] + Level4Plan.CELL + 3));
			check(rimMirror.is(Level4Blocks.OFFICE_DARK_MIRROR)
					&& rimMirror.getValue(Level4Blocks.OfficeDarkMirrorBlock.SILHOUETTE) == 0,
					"expected plain silhouette=0 dark mirror on inverted lightwell shaft rim");
			p.getInventory().clearContent();
			BlockPos barrelPos = new BlockPos(inv[0] + 5, STAND, inv[2] + 1);
			check(l4.getBlockState(barrelPos).is(Level4Blocks.MEG_SUPPLY_CRATE),
					"expected MEG_SUPPLY_CRATE in inverted lightwell corner");
			p.teleportTo(inv[0] + 4.5, STAND, inv[2] + 2.5);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			check(p.getInventory().countItem(BackroomsItems.ANOMALOUS_MIRROR_GLASS) == 1
					&& p.getInventory().countItem(BackroomsItems.PURIFIED_ALMOND_ESSENCE) == 1,
					"expected mirrored lightwell cache loot");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(barrelPos), Direction.UP, barrelPos, false));
			check(p.getInventory().countItem(BackroomsItems.ANOMALOUS_MIRROR_GLASS) == 1,
					"inverted lightwell cache must be one-time only");
		});
		server.runCommand("gamemode spectator @a");

		// 20. Executive Broadcast Suite (mahogany executive office + red phone + vault safe)
		int[] exec = findPoi(seed, from, PoiKind.EXECUTIVE_BROADCAST_SUITE);
		check(exec != null, "no EXECUTIVE_BROADCAST_SUITE POI found");
		shoot(context, game, exec[0] + 1.5, STAND, exec[2] + 1.5, -45, 16, false, "level4_poi_executive");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			check(l4.getBlockState(new BlockPos(exec[0] + 3, Level4ChunkGenerator.FLOOR_Y, exec[2] + 3))
					.is(Blocks.DARK_OAK_PLANKS), "expected mahogany dark_oak_planks executive floor");
			check(l4.getBlockState(new BlockPos(exec[0] + 2, STAND, exec[2] + 3))
					.is(Blocks.DARK_OAK_STAIRS), "expected carved dark_oak_stairs desk wing in executive suite");
			boolean hasBroadcastScreen = false;
			for (int cx = 0; cx < Level4Plan.CELL && !hasBroadcastScreen; cx++) {
				for (int cz = 0; cz < Level4Plan.CELL; cz++) {
					if (l4.getBlockState(new BlockPos(exec[0] + cx, STAND + 1, exec[2] + cz))
							.is(Level4Blocks.EXECUTIVE_BROADCAST_SCREEN)) {
						hasBroadcastScreen = true;
						break;
					}
				}
			}
			check(hasBroadcastScreen, "expected glowing EXECUTIVE_BROADCAST_SCREEN monitor wall in executive suite");
			int audDir = Level4Plan.opposite(exec[3]);
			int ax = exec[0] + (audDir == Level4Plan.WEST ? 0 : audDir == Level4Plan.EAST ? Level4Plan.CELL : 3);
			int az = exec[2] + (audDir == Level4Plan.NORTH ? 0 : audDir == Level4Plan.SOUTH ? Level4Plan.CELL : 3);
			var audWall = l4.getBlockState(new BlockPos(ax, STAND + 1, az));
			check(audWall.is(Level4Blocks.OFFICE_GLASS_WALL) || audWall.isAir() || audWall.is(Level4Blocks.OFFICE_FIRE_DOOR),
					"expected panoramic glass overlook or archway facing Auditorium at " + ax + "," + az + ", got " + audWall);
			BlockPos phonePos = new BlockPos(exec[0] + 3, STAND, exec[2] + 3);
			check(l4.getBlockState(phonePos).is(Level4Blocks.EXECUTIVE_RED_PHONE),
					"expected EXECUTIVE_RED_PHONE on executive desk");
			var phoneRes = p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(phonePos), Direction.UP, phonePos, false));
			check(phoneRes == net.minecraft.world.InteractionResult.SUCCESS, "executive red phone broadcast failed");

			p.getInventory().clearContent();
			BlockPos safePos = new BlockPos(exec[0] + 5, STAND, exec[2] + 5);
			check(l4.getBlockState(safePos).is(Level4Blocks.OFFICE_STEEL_SAFE),
					"expected OFFICE_STEEL_SAFE in EXECUTIVE_BROADCAST_SUITE");
			check(l4.getBlockState(new BlockPos(exec[0] + 5, STAND, exec[2] + 4)).isAir(),
					"expected no raw iron_block next to executive safe");
			p.teleportTo(exec[0] + 4.5, STAND, exec[2] + 4.5);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(safePos), Direction.UP, safePos, false));
			check(p.getInventory().countItem(BackroomsItems.PURIFIED_ALMOND_ESSENCE) == 2
					&& p.getInventory().countItem(BackroomsItems.MICROCHIP) == 1
					&& p.getInventory().countItem(BackroomsItems.HIGH_VOLTAGE_COIL) == 1,
					"expected executive vault safe loot");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(safePos), Direction.UP, safePos, false));
			check(p.getInventory().countItem(BackroomsItems.MICROCHIP) == 1,
					"executive vault safe loot must be one-time only");
		});
		server.runCommand("gamemode spectator @a");
	}

	private static void atriumZero(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] az = Level4Plan.atriumZeroRegionInBlock(seed, 0, 0);
		int baseX = az[0] * Level4Plan.SIZE;
		int baseZ = az[1] * Level4Plan.SIZE;

		shoot(context, game, baseX + 20.5, 33.5, baseZ + 56.5, -90, -12, false, "level4_atrium_zero_entry");
		shoot(context, game, baseX + 56.5, 33.5, baseZ + 66.5, 180, -18, false, "level4_atrium_zero_basin");
		shoot(context, game, baseX + 20.5, 49.5, baseZ + 53.5, -75, 22, false, "level4_atrium_zero_upper");
		shoot(context, game, baseX + 56.5, 19.5, baseZ + 58.5, 180, -4, false, "level4_atrium_zero_catwalk");

		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			p.getInventory().clearContent();

			BlockPos plaquePos = new BlockPos(baseX + Level4AtriumZero.CENTER, STAND, baseZ + Level4AtriumZero.CENTER);
			check(l4.getBlockState(plaquePos).is(Level4Blocks.ATRIUM_ZERO_PLAQUE), "expected ATRIUM_ZERO_PLAQUE at center");
			check(l4.getBlockState(new BlockPos(baseX + 35, 127, baseZ + 35)).isAir(), "expected open-sky shaft top at y=127");
			check(l4.getBlockState(new BlockPos(baseX + 95, 49, baseZ + 16)).is(Level4Blocks.MEG_SUPPLY_CRATE), "expected upper camp supply crate");
			check(l4.getBlockState(new BlockPos(baseX + 96, 49, baseZ + 16)).is(Level4Blocks.OFFICE_STEEL_SAFE), "expected upper camp steel safe");
			check(l4.getBlockState(new BlockPos(baseX + 96, 49, baseZ + 18)).is(Level4Blocks.CAMP_SLEEPING_BAG), "expected upper camp sleeping bag");
			check(l4.getBlockState(new BlockPos(baseX + 60, 25, baseZ + 67)).is(Blocks.LADDER), "expected lower catwalk access ladder");
			check(l4.getBlockState(new BlockPos(baseX + 56, 19, baseZ + 44)).is(Level4Blocks.OFFICE_DOOR_11), "expected permanent Level 11 exit door");
			check(l4.getBlockState(new BlockPos(baseX + 56, 21, baseZ + 45)).is(Level4Blocks.OFFICE_EXIT_SIGN), "expected exit sign above Level 11 door");

			// Plaque interaction (one-time)
			p.teleportTo(baseX + 56.5, STAND, baseZ + 58.5);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(plaquePos), Direction.UP, plaquePos, false));
			check(p.getInventory().countItem(BackroomsItems.PURIFIED_ALMOND_ESSENCE) == 2
					&& p.getInventory().countItem(Level1Items.ALMOND_WATER) == 2,
					"expected plaque one-time Almond Water & Essence reward");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(plaquePos), Direction.UP, plaquePos, false));
			check(p.getInventory().countItem(BackroomsItems.PURIFIED_ALMOND_ESSENCE) == 2,
					"plaque reward must be one-time only");

			// Upper survey camp safe interaction (one-time)
			p.getInventory().clearContent();
			BlockPos campSafe = new BlockPos(baseX + 96, 49, baseZ + 16);
			p.teleportTo(baseX + 95.5, 49.0, baseZ + 17.5);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(campSafe), Direction.UP, campSafe, false));
			check(p.getInventory().countItem(Level1Items.ALLOY) == 2
					&& p.getInventory().countItem(Level4Items.RAIN_GLASS_ORB) == 1,
					"expected upper camp safe loot");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(campSafe), Direction.UP, campSafe, false));
			check(p.getInventory().countItem(Level4Items.RAIN_GLASS_ORB) == 1,
					"upper camp safe loot must be one-time only");

			// Lower catwalk vault safe interaction (one-time)
			p.getInventory().clearContent();
			BlockPos catwalkSafe = new BlockPos(baseX + 58, 19, baseZ + 46);
			p.teleportTo(baseX + 56.5, 19.0, baseZ + 46.5);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(catwalkSafe), Direction.UP, catwalkSafe, false));
			check(p.getInventory().countItem(BackroomsItems.PURIFIED_ALMOND_ESSENCE) == 3
					&& p.getInventory().countItem(BackroomsItems.MICROCHIP) == 1
					&& p.getInventory().countItem(BackroomsItems.HIGH_VOLTAGE_COIL) == 1,
					"expected lower catwalk vault safe loot");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(catwalkSafe), Direction.UP, catwalkSafe, false));
			check(p.getInventory().countItem(BackroomsItems.MICROCHIP) == 1,
					"lower catwalk vault safe loot must be one-time only");
		});
		server.runCommand("gamemode spectator @a");
	}

	/** Returns {cellOriginX, cellOriginZ, dir, baseY, roomId} for the nearest matching POI. */
	private static int[] findPoi(long seed, BlockPos from, PoiKind target) {
		int rx0 = Math.floorDiv(from.getX(), Level4Plan.SIZE), rz0 = Math.floorDiv(from.getZ(), Level4Plan.SIZE);
		for (int r = 0; r <= 7; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
					int rx = rx0 + dx, rz = rz0 + dz;
					Level4PoiPlan poiPlan = Level4PoiPlan.of(seed, rx, rz);
					for (PlacedPoi poi : poiPlan.pois) {
						if (poi.kind() != target) continue;
						return new int[] {
								rx * Level4Plan.SIZE + poi.cellI() * Level4Plan.CELL,
								poi.baseY(),
								rz * Level4Plan.SIZE + poi.cellJ() * Level4Plan.CELL,
								poi.dir(),
								poi.baseY(),
								poi.roomId()
						};
					}
				}
			}
		}
		return null;
	}

	private static float poiYawTo(int dirIntoRoom) {
		return switch (dirIntoRoom) {
			case Level4Plan.SOUTH -> 180.0F;
			case Level4Plan.NORTH -> 0.0F;
			case Level4Plan.EAST -> 90.0F;
			default -> 270.0F;
		};
	}

	private static void checkBlocks(TestSingleplayerContext game) {
		game.getServer().runOnServer(s -> {
			Language lang = Language.getInstance();
			for (Block block : Level4Blocks.ALL) {
				String key = block.getDescriptionId();
				check(lang.has(key), "missing translation: " + key);
			}
			check(lang.has("level.noclip_backrooms.4"), "missing level 4 name");
			check(lang.has("entity.noclip_backrooms.window_entity"), "missing window_entity name");
			check(lang.has("item.noclip_backrooms.window_entity_spawn_egg"), "missing window_entity_spawn_egg name");
			check(lang.has(Level4Items.BRASS_CRUCIFIX.getDescriptionId()), "missing crucifix name");
			check(lang.has(Level4Items.RAIN_GLASS_ORB.getDescriptionId()), "missing rain orb name");
			for (String role : new String[] {"drifter", "barterer", "scout", "cartographer", "restless"}) {
				check(lang.has("entity.noclip_backrooms.level4_wanderer." + role), "missing wanderer role: " + role);
			}
			for (String msg : new String[] {"wanderer_tip_omega", "wanderer_tip_atrium", "wanderer_tip_windows",
					"wanderer_tip_exits", "wanderer_tip_amor", "wanderer_tip_tbd", "wanderer_tip_barter",
					"wanderer_barter_coin", "wanderer_barter_alloy", "wanderer_barter_paper", "wanderer_barter_curio",
					"wanderer_barter_tech", "wanderer_barter_done",
					"wanderer_aid_drifter", "wanderer_aid_barterer", "wanderer_aid_scout",
					"wanderer_aid_cartographer", "wanderer_aid_restless",
					"amor_offered", "tbd_hoard_refuse",
					"window_lure", "window_rain_lure", "window_grab", "window_touch_grab",
					"almond_pickup", "returned_omega",
					"poi.chalk_slashed", "poi.chalk_omega", "poi.chalk_safe", "poi.tape_torn",
					"poi.breakroom_empty", "poi.breakroom_almond", "poi.breakroom_note",
					"poi.meeting_memo_wait", "poi.meeting_memo_breaker", "poi.meeting_memo_exit",
					"poi.meeting_memo_empty", "poi.drip_murky", "poi.drip_plenum_hint",
					"poi.drip_hint", "poi.terminal_notice", "poi.terminal_salvage",
					"poi.paint_cart_empty", "poi.paint_cart_take", "poi.camp_empty",
					"poi.camp_loot", "poi.amor_shrine_broken", "poi.amor_desecrated",
					"poi.amor_forgiven",
					"poi.pbx_locked", "poi.pbx_pried", "poi.pbx_loot", "poi.pbx_empty",
					"poi.pbx_breaker_wait", "poi.pbx_power_on", "poi.pbx_power_off",
					"poi.mirror_touch", "poi.mirror_shadow", "poi.mirror_omen_13",
					"poi.tbd_cage_curio", "poi.tbd_cage_rare", "poi.tbd_cage_empty",
					"poi.plenum_loot", "poi.plenum_empty", "poi.freight_loot", "poi.freight_empty",
					"poi.outpost_cot", "poi.outpost_cot_wait", "poi.outpost_locker",
					"poi.outpost_locker_empty",
					"poi.storm_loot", "poi.storm_empty", "poi.red_atrium_poison",
					"poi.red_atrium_sample", "poi.red_atrium_sampled", "poi.abyss_loot",
					"poi.abyss_empty", "poi.abyss_exit",
					"poi.frozen_enter", "poi.frozen_loot", "poi.frozen_empty", "poi.frozen_email",
					"poi.mirror_well_loot", "poi.mirror_well_empty", "poi.exec_phone_wait",
					"poi.exec_broadcast_landmark", "poi.exec_broadcast_omega",
					"poi.exec_vault_loot", "poi.exec_vault_empty", "poi.exec_screen_static",
					"office.whiteboard_blank", "office.whiteboard_kpi", "office.whiteboard_omega",
					"office.whiteboard_notes", "office.whiteboard_warning", "office.projector_blank",
					"office.blinds_open", "office.blinds_closed", "office.clock_1700",
					"office.sink_wash", "office.sink_off", "office.mirror_gaze",
					"office.toilet_flush", "office.toilet_refill", "office.stall_locked"}) {
				check(lang.has("message.noclip_backrooms.level4." + msg), "missing wanderer message: " + msg);
			}
		});
	}

	private static void officeRooms(ClientGameTestContext context, TestSingleplayerContext game, long seed, BlockPos from) {
		var server = game.getServer();
		int[] meeting = findOfficeRoom(seed, from, ZoneKind.MEETING_ROOM);
		check(meeting != null, "no MEETING_ROOM found near arrival");
		shoot(context, game, meeting[0] + 0.5, STAND, meeting[1] + 0.5, meeting[2], 7, false, "level4_meeting_room");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			BlockPos boardPos = findBlockInBox(l4, meeting[3], meeting[4], meeting[5], meeting[6], STAND + 1,
					b -> b.is(Level4Blocks.OFFICE_WHITEBOARD) || b.is(Level4Blocks.OFFICE_PROJECTOR_SCREEN));
			BlockPos tablePos = findBlockInBox(l4, meeting[3], meeting[4], meeting[5], meeting[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_CONFERENCE_TABLE));
			check(boardPos != null, "expected whiteboard or projector screen in MEETING_ROOM");
			check(tablePos != null, "expected conference table in MEETING_ROOM");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(boardPos), Direction.NORTH, boardPos, false));
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(boardPos), Direction.NORTH, boardPos, false));
			if (l4.getBlockState(boardPos).is(Level4Blocks.OFFICE_WHITEBOARD)
					&& l4.getBlockState(boardPos).getValue(Level4OfficeBlocks.STYLE) <= 1) {
				BlockPos shifted = Level4OfficeEvents.tryWhiteboardShift(l4, p, boardPos, 6, false);
				check(shifted != null && l4.getBlockState(shifted).getValue(Level4OfficeBlocks.STYLE) >= 2,
						"expected Level4OfficeEvents.tryWhiteboardShift to advance whiteboard style");
			}
			BlockPos clockPos = findBlockInBox(l4, meeting[3], meeting[4], meeting[5], meeting[6], STAND + 2,
					b -> b.is(Level4Blocks.OFFICE_WALL_CLOCK));
			if (clockPos != null) {
				p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
						new BlockHitResult(Vec3.atCenterOf(clockPos), Direction.NORTH, clockPos, false));
				p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
						new BlockHitResult(Vec3.atCenterOf(clockPos), Direction.NORTH, clockPos, false));
			}
			BlockPos blindPos = findBlockInBox(l4, meeting[3], meeting[4], meeting[5], meeting[6], STAND + 1,
					b -> b.is(Level4Blocks.OFFICE_BLINDS));
			if (blindPos != null) {
				boolean before = l4.getBlockState(blindPos).getValue(Level4OfficeBlocks.OPEN);
				p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
						new BlockHitResult(Vec3.atCenterOf(blindPos), Direction.NORTH, blindPos, false));
				check(l4.getBlockState(blindPos).getValue(Level4OfficeBlocks.OPEN) != before,
						"expected OFFICE_BLINDS to toggle OPEN state on interact");
			}
			p.sendOverlayMessage(Component.empty());
		});
		server.runCommand("gamemode spectator @a");

		int[] cubicleFarm = findOfficeRoom(seed, from, ZoneKind.CUBICLE_FARM);
		check(cubicleFarm != null, "no CUBICLE_FARM found near arrival");
		shoot(context, game, cubicleFarm[0] + 0.5, STAND, cubicleFarm[1] + 0.5, cubicleFarm[2], 11, false, "level4_cubicle_farm");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			BlockPos panelPos = findBlockInBox(l4, cubicleFarm[3], cubicleFarm[4], cubicleFarm[5], cubicleFarm[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_CUBICLE_PANEL));
			BlockPos deskPos = findBlockInBox(l4, cubicleFarm[3], cubicleFarm[4], cubicleFarm[5], cubicleFarm[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_WORKSTATION_DESK));
			BlockPos chairPos = findBlockInBox(l4, cubicleFarm[3], cubicleFarm[4], cubicleFarm[5], cubicleFarm[6], STAND,
					b -> b.is(BackroomsProps.PROP_OFFICE_CHAIR));
			check(panelPos != null, "expected thin OFFICE_CUBICLE_PANEL in CUBICLE_FARM");
			check(deskPos != null, "expected OFFICE_WORKSTATION_DESK in CUBICLE_FARM");
			check(chairPos != null, "expected 3D PROP_OFFICE_CHAIR in CUBICLE_FARM");
		});

		int[] restroom = findOfficeRoom(seed, from, ZoneKind.RESTROOM);
		check(restroom != null, "no RESTROOM found near arrival");
		shoot(context, game, restroom[0] + 0.5, STAND, restroom[1] + 0.5, restroom[2], 9, false, "level4_restroom");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			BlockPos sinkPos = findBlockInBox(l4, restroom[3], restroom[4], restroom[5], restroom[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_SINK_VANITY));
			BlockPos mirrorPos = findBlockInBox(l4, restroom[3], restroom[4], restroom[5], restroom[6], STAND + 1,
					b -> b.is(Level4Blocks.OFFICE_BATHROOM_MIRROR));
			BlockPos toiletPos = findBlockInBox(l4, restroom[3], restroom[4], restroom[5], restroom[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_TOILET));
			BlockPos stallDoorPos = findBlockInBox(l4, restroom[3], restroom[4], restroom[5], restroom[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_STALL_DOOR) && !b.getValue(Level4OfficeBlocks.LOCKED));
			check(sinkPos != null && mirrorPos != null && toiletPos != null && stallDoorPos != null,
					"expected sink, mirror, toilet, and stall door in RESTROOM");
			boolean runningBefore = l4.getBlockState(sinkPos).getValue(Level4OfficeBlocks.RUNNING);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(sinkPos), Direction.NORTH, sinkPos, false));
			check(l4.getBlockState(sinkPos).getValue(Level4OfficeBlocks.RUNNING) != runningBefore,
					"expected sink faucet to toggle RUNNING state");
			boolean doorOpenBefore = l4.getBlockState(stallDoorPos).getValue(Level4OfficeBlocks.OPEN);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(stallDoorPos), Direction.NORTH, stallDoorPos, false));
			check(l4.getBlockState(stallDoorPos).getValue(Level4OfficeBlocks.OPEN) != doorOpenBefore
					&& l4.getBlockState(stallDoorPos.above()).getValue(Level4OfficeBlocks.OPEN) != doorOpenBefore,
					"expected restroom stall door lower & upper halves to toggle together");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(mirrorPos), Direction.NORTH, mirrorPos, false));
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(mirrorPos), Direction.NORTH, mirrorPos, false));
			if (l4.getBlockState(sinkPos).getValue(Level4OfficeBlocks.RUNNING)) {
				l4.setBlock(sinkPos, l4.getBlockState(sinkPos).setValue(Level4OfficeBlocks.RUNNING, false), 3);
			}
			BlockPos phantomSink = Level4OfficeEvents.tryPhantomFaucet(l4, p, sinkPos, 8);
			check(phantomSink != null && l4.getBlockState(phantomSink).getValue(Level4OfficeBlocks.RUNNING),
					"expected Level4OfficeEvents.tryPhantomFaucet to turn on a restroom sink");
			p.sendOverlayMessage(Component.empty());
		});
		server.runCommand("gamemode spectator @a");

		// Phase 2: Breakroom, Reception Lobby, Archive Room
		int[] breakroom = findOfficeRoom(seed, from, ZoneKind.BREAKROOM);
		check(breakroom != null, "no BREAKROOM found near arrival");
		shoot(context, game, breakroom[0] + 0.5, STAND, breakroom[1] + 0.5, breakroom[2], 9, false, "level4_breakroom");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			BlockPos counterPos = findBlockInBox(l4, breakroom[3], breakroom[4], breakroom[5], breakroom[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_KITCHEN_COUNTER));
			BlockPos sinkPos = findBlockInBox(l4, breakroom[3], breakroom[4], breakroom[5], breakroom[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_KITCHEN_SINK));
			BlockPos coffeePos = findBlockInBox(l4, breakroom[3], breakroom[4], breakroom[5], breakroom[6], STAND + 1,
					b -> b.is(Level4Blocks.OFFICE_COFFEE_MAKER));
			BlockPos fridgePos = findBlockInBox(l4, breakroom[3], breakroom[4], breakroom[5], breakroom[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_FRIDGE));
			check(counterPos != null, "expected KITCHEN_COUNTER in BREAKROOM");
			check(sinkPos != null, "expected KITCHEN_SINK in BREAKROOM");
			check(coffeePos != null, "expected COFFEE_MAKER in BREAKROOM");
			check(fridgePos != null, "expected FRIDGE in BREAKROOM");
			boolean sinkBefore = l4.getBlockState(sinkPos).getValue(Level4OfficeBlocks.RUNNING);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(sinkPos), Direction.NORTH, sinkPos, false));
			check(l4.getBlockState(sinkPos).getValue(Level4OfficeBlocks.RUNNING) != sinkBefore,
					"expected OFFICE_KITCHEN_SINK to toggle RUNNING state");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(coffeePos), Direction.NORTH, coffeePos, false));
			boolean fridgeBefore = l4.getBlockState(fridgePos).getValue(Level4OfficeBlocks.OPEN);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(fridgePos), Direction.NORTH, fridgePos, false));
			check(l4.getBlockState(fridgePos).getValue(Level4OfficeBlocks.OPEN) != fridgeBefore
					&& l4.getBlockState(fridgePos.above()).getValue(Level4OfficeBlocks.OPEN) != fridgeBefore,
					"expected OFFICE_FRIDGE lower & upper doors to toggle together");
			p.sendOverlayMessage(Component.empty());
		});
		server.runCommand("gamemode spectator @a");

		int[] reception = findOfficeRoom(seed, from, ZoneKind.RECEPTION_LOBBY);
		check(reception != null, "no RECEPTION_LOBBY found near arrival");
		shoot(context, game, reception[0] + 0.5, STAND, reception[1] + 0.5, reception[2], 7, false, "level4_reception_lobby");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			BlockPos deskPos = findBlockInBox(l4, reception[3], reception[4], reception[5], reception[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_RECEPTION_DESK));
			BlockPos sofaPos = findBlockInBox(l4, reception[3], reception[4], reception[5], reception[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_LOBBY_SOFA));
			BlockPos logoPos = findBlockInBox(l4, reception[3], reception[4], reception[5], reception[6], STAND + 1,
					b -> b.is(Level4Blocks.OFFICE_COMPANY_LOGO));
			BlockPos dirPos = findBlockInBox(l4, reception[3], reception[4], reception[5], reception[6], STAND + 1,
					b -> b.is(Level4Blocks.OFFICE_DIRECTORY_BOARD));
			BlockPos woodWall = findBlockInBox(l4, reception[3], reception[4], reception[5], reception[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_WOOD_SLAT_WALL));
			check(deskPos != null, "expected OFFICE_RECEPTION_DESK in RECEPTION_LOBBY");
			check(sofaPos != null, "expected OFFICE_LOBBY_SOFA in RECEPTION_LOBBY");
			check(logoPos != null, "expected OFFICE_COMPANY_LOGO in RECEPTION_LOBBY");
			check(dirPos != null, "expected OFFICE_DIRECTORY_BOARD in RECEPTION_LOBBY");
			check(woodWall != null, "expected OFFICE_WOOD_SLAT_WALL in RECEPTION_LOBBY");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(dirPos), Direction.NORTH, dirPos, false));
			p.sendOverlayMessage(Component.empty());
		});
		server.runCommand("gamemode spectator @a");

		int[] archive = findOfficeRoom(seed, from, ZoneKind.ARCHIVE_ROOM);
		check(archive != null, "no ARCHIVE_ROOM found near arrival");
		shoot(context, game, archive[0] + 0.5, STAND, archive[1] + 0.5, archive[2], 9, false, "level4_archive_room");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			BlockPos shelfPos = findBlockInBox(l4, archive[3], archive[4], archive[5], archive[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_ARCHIVE_SHELF));
			BlockPos cabinetPos = findBlockInBox(l4, archive[3], archive[4], archive[5], archive[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_FILING_CABINET));
			BlockPos shredderPos = findBlockInBox(l4, archive[3], archive[4], archive[5], archive[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_PAPER_SHREDDER));
			check(shelfPos != null && cabinetPos != null && shredderPos != null,
					"expected archive shelf, filing cabinet, and paper shredder in ARCHIVE_ROOM");
			boolean openBefore = l4.getBlockState(cabinetPos).getValue(Level4OfficeBlocks.OPEN);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(cabinetPos), Direction.NORTH, cabinetPos, false));
			check(l4.getBlockState(cabinetPos).getValue(Level4OfficeBlocks.OPEN) != openBefore,
					"expected OFFICE_FILING_CABINET drawer to toggle OPEN state");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(shredderPos), Direction.NORTH, shredderPos, false));
			check(Level4OfficeEvents.tryPhantomShredder(l4, p, shredderPos, 6) != null,
					"expected Level4OfficeEvents.tryPhantomShredder to find shredder");
			p.sendOverlayMessage(Component.empty());
		});
		server.runCommand("gamemode spectator @a");

		// Phase 3: Manager Office, Server Room, Janitor Closet
		int[] manager = findOfficeRoom(seed, from, ZoneKind.MANAGER_OFFICE);
		check(manager != null, "no MANAGER_OFFICE found near arrival");
		shoot(context, game, manager[0] + 0.5, STAND, manager[1] + 0.5, manager[2], 9, false, "level4_manager_office");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			BlockPos deskPos = findBlockInBox(l4, manager[3], manager[4], manager[5], manager[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_EXECUTIVE_DESK));
			BlockPos chairPos = findBlockInBox(l4, manager[3], manager[4], manager[5], manager[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_EXECUTIVE_CHAIR));
			BlockPos lampPos = findBlockInBox(l4, manager[3], manager[4], manager[5], manager[6], STAND + 1,
					b -> b.is(Level4Blocks.OFFICE_DESK_LAMP));
			BlockPos diplomaPos = findBlockInBox(l4, manager[3], manager[4], manager[5], manager[6], STAND + 1,
					b -> b.is(Level4Blocks.OFFICE_DIPLOMA_FRAME));
			check(deskPos != null && chairPos != null && lampPos != null && diplomaPos != null,
					"expected desk, chair, lamp, and diploma in MANAGER_OFFICE");
			boolean litBefore = l4.getBlockState(lampPos).getValue(Level4OfficeBlocks.LIT);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(lampPos), Direction.NORTH, lampPos, false));
			check(l4.getBlockState(lampPos).getValue(Level4OfficeBlocks.LIT) != litBefore,
					"expected OFFICE_DESK_LAMP to toggle LIT state");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(diplomaPos), Direction.NORTH, diplomaPos, false));
			BlockPos flickeredLamp = Level4OfficeEvents.tryExecutiveLampFlicker(l4, p, lampPos, 6);
			check(flickeredLamp != null && l4.getBlockState(flickeredLamp).getValue(Level4OfficeBlocks.LIT) == litBefore,
					"expected Level4OfficeEvents.tryExecutiveLampFlicker to toggle desk lamp");
			p.sendOverlayMessage(Component.empty());
		});
		server.runCommand("gamemode spectator @a");

		int[] srv = findOfficeRoom(seed, from, ZoneKind.SERVER_ROOM);
		check(srv != null, "no SERVER_ROOM found near arrival");
		shoot(context, game, srv[0] + 0.5, STAND, srv[1] + 0.5, srv[2], 7, false, "level4_server_room");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			BlockPos rackPos = findBlockInBox(l4, srv[3], srv[4], srv[5], srv[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_SERVER_RACK));
			BlockPos consolePos = findBlockInBox(l4, srv[3], srv[4], srv[5], srv[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_PATCH_CONSOLE));
			BlockPos upsPos = findBlockInBox(l4, srv[3], srv[4], srv[5], srv[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_UPS_UNIT));
			BlockPos trayPos = findBlockInBox(l4, srv[3], srv[4], srv[5], srv[6], STAND + 3,
					b -> b.is(Level4Blocks.OFFICE_CABLE_TRAY));
			check(rackPos != null && consolePos != null && upsPos != null && trayPos != null,
					"expected server rack, patch console, UPS, and overhead cable tray in SERVER_ROOM");
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(rackPos), Direction.NORTH, rackPos, false));
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(consolePos), Direction.NORTH, consolePos, false));
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(consolePos), Direction.NORTH, consolePos, false));
			p.sendOverlayMessage(Component.empty());
		});
		server.runCommand("gamemode spectator @a");

		int[] janitor = findOfficeRoom(seed, from, ZoneKind.JANITOR_CLOSET);
		check(janitor != null, "no JANITOR_CLOSET found near arrival");
		shoot(context, game, janitor[0] + 0.5, STAND, janitor[1] + 0.5, janitor[2], 12, false, "level4_janitor_closet");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			ServerLevel l4 = level4(s);
			ServerPlayer p = player(s);
			BlockPos mopPos = findBlockInBox(l4, janitor[3], janitor[4], janitor[5], janitor[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_MOP_SINK));
			BlockPos cartPos = findBlockInBox(l4, janitor[3], janitor[4], janitor[5], janitor[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_JANITOR_CART));
			BlockPos shelfPos = findBlockInBox(l4, janitor[3], janitor[4], janitor[5], janitor[6], STAND,
					b -> b.is(Level4Blocks.OFFICE_UTILITY_SHELF));
			check(mopPos != null && cartPos != null && shelfPos != null,
					"expected mop sink, janitor cart, and utility shelf in JANITOR_CLOSET");
			boolean runningBefore = l4.getBlockState(mopPos).getValue(Level4OfficeBlocks.RUNNING);
			p.gameMode.useItemOn(p, l4, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(mopPos), Direction.NORTH, mopPos, false));
			check(l4.getBlockState(mopPos).getValue(Level4OfficeBlocks.RUNNING) != runningBefore,
					"expected OFFICE_MOP_SINK to toggle RUNNING state");
			p.sendOverlayMessage(Component.empty());
		});
		server.runCommand("gamemode spectator @a");
	}

	private static BlockPos findBlockInBox(ServerLevel level, int x0, int z0, int x1, int z1, int y,
			java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> pred) {
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				BlockPos p = new BlockPos(x, y, z);
				if (pred.test(level.getBlockState(p))) return p;
			}
		}
		return null;
	}

	private static int[] findOfficeRoom(long seed, BlockPos from, ZoneKind target) {
		int rx0 = Math.floorDiv(from.getX(), Level4Plan.SIZE), rz0 = Math.floorDiv(from.getZ(), Level4Plan.SIZE);
		for (int r = 0; r <= 5; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
					Level4Plan plan = Level4Plan.of(seed, rx0 + dx, rz0 + dz);
					for (Level4Plan.RoomBox box : plan.rooms) {
						if (box.kind() != target) continue;
						int x0 = (rx0 + dx) * Level4Plan.SIZE + box.i() * Level4Plan.CELL;
						int z0 = (rz0 + dz) * Level4Plan.SIZE + box.j() * Level4Plan.CELL;
						int x1 = x0 + box.w() * Level4Plan.CELL;
						int z1 = z0 + box.h() * Level4Plan.CELL;
						return switch (target) {
							case MEETING_ROOM -> pickMeetingCamera(seed, x0, z0, x1, z1);
							case CUBICLE_FARM -> pickCubicleCamera(seed, x0, z0, x1, z1);
							case RESTROOM -> pickRestroomCamera(seed, x0, z0, x1, z1);
							case BREAKROOM -> pickBreakroomCamera(seed, x0, z0, x1, z1);
							case RECEPTION_LOBBY -> pickReceptionCamera(seed, x0, z0, x1, z1);
							case ARCHIVE_ROOM -> pickArchiveCamera(seed, x0, z0, x1, z1);
							case MANAGER_OFFICE -> pickManagerCamera(seed, x0, z0, x1, z1);
							case SERVER_ROOM -> pickServerCamera(seed, x0, z0, x1, z1);
							case JANITOR_CLOSET -> pickJanitorCamera(seed, x0, z0, x1, z1);
							default -> new int[] {x0 + 2, z0 + 2, 0, x0, z0, x1, z1};
						};
					}
				}
			}
		}
		return null;
	}

	private static boolean isOpenStandingAir(long seed, int x, int z) {
		Tile tile = Level4Layout.tile(seed, x, z);
		if (tile.kind() != Kind.AIR) return false;
		var p1 = Level4OfficeRooms.placementAt(seed, x, STAND, z, tile);
		var p2 = Level4OfficeRooms.placementAt(seed, x, STAND + 1, z, tile);
		return (p1 == null || p1.piece() == Level4OfficeRooms.Piece.NONE)
				&& (p2 == null || p2.piece() == Level4OfficeRooms.Piece.NONE);
	}

	private static boolean hasShoulderClearance(long seed, int sx, int sz) {
		if (!isOpenStandingAir(seed, sx, sz)) return false;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) continue;
				Tile nt = Level4Layout.tile(seed, sx + dx, sz + dz);
				if (nt.kind() != Kind.AIR) return false;
				var np = Level4OfficeRooms.placementAt(seed, sx + dx, STAND + 1, sz + dz, nt);
				if (np != null && np.piece() != Level4OfficeRooms.Piece.NONE) return false;
			}
		}
		return true;
	}

	private static boolean eyeLineClear(long seed, double sx, double sz, double tx, double tz) {
		double dist = Math.hypot(tx - sx, tz - sz);
		if (dist < 1.0) return false;
		int steps = (int) Math.ceil(dist * 2.5);
		for (int i = 1; i < steps; i++) {
			double t = i / (double) steps;
			if (t * dist > dist - 0.75) break;
			int ix = (int) Math.floor(sx + (tx - sx) * t);
			int iz = (int) Math.floor(sz + (tz - sz) * t);
			Tile tile = Level4Layout.tile(seed, ix, iz);
			if (tile.kind() != Kind.AIR) return false;
			var p2 = Level4OfficeRooms.placementAt(seed, ix, STAND + 1, iz, tile);
			if (p2 != null && p2.piece() != Level4OfficeRooms.Piece.NONE) return false;
		}
		return true;
	}

	private static int[] pickMeetingCamera(long seed, int x0, int z0, int x1, int z1) {
		int bx = (x0 + x1) / 2, bz = (z0 + z1) / 2;
		Direction bDir = Direction.SOUTH;
		boolean foundBoard = false;
		for (int x = x0 + 1; x < x1 && !foundBoard; x++) {
			for (int z = z0 + 1; z < z1 && !foundBoard; z++) {
				var p = Level4OfficeRooms.placementAt(seed, x, STAND + 1, z, Level4Layout.tile(seed, x, z));
				if (p != null && (p.piece() == Level4OfficeRooms.Piece.WHITEBOARD
						|| p.piece() == Level4OfficeRooms.Piece.PROJECTOR_SCREEN)) {
					bx = x;
					bz = z;
					bDir = p.facing();
					if (p.part() == Level4OfficeBlocks.OfficePart.MID) foundBoard = true;
				}
			}
		}
		int bestX = x0 + 2, bestZ = z0 + 2;
		double bestScore = Double.NEGATIVE_INFINITY;
		for (int pass = 0; pass < 2 && bestScore == Double.NEGATIVE_INFINITY; pass++) {
			for (int x = x0 + 1; x < x1; x++) {
				for (int z = z0 + 1; z < z1; z++) {
					boolean ok = pass == 0 ? hasShoulderClearance(seed, x, z) : isOpenStandingAir(seed, x, z);
					if (!ok || !eyeLineClear(seed, x + 0.5, z + 0.5, bx + 0.5, bz + 0.5)) continue;
					double dist = Math.hypot(x - bx, z - bz);
					if (dist < 2.5) continue;
					double forwardDot = ((x - bx) * bDir.getStepX() + (z - bz) * bDir.getStepZ()) / dist;
					if (forwardDot < 0.3) continue;
					double sideOffset = Math.abs((x - bx) * bDir.getStepZ() - (z - bz) * bDir.getStepX()) / dist;
					double score = dist * 2.0 + forwardDot * 3.0 + Math.min(sideOffset, 0.5) * 4.0;
					if (score > bestScore) {
						bestScore = score;
						bestX = x;
						bestZ = z;
					}
				}
			}
		}
		int yaw = (int) Math.round(Math.toDegrees(Math.atan2((bz + 0.5) - (bestZ + 0.5), (bx + 0.5) - (bestX + 0.5))) - 90.0);
		return new int[] {bestX, bestZ, yaw, x0, z0, x1, z1};
	}

	private static int[] pickCubicleCamera(long seed, int x0, int z0, int x1, int z1) {
		int bestX = x0 + 2, bestZ = z0 + 2, bestYaw = 0;
		double bestScore = Double.NEGATIVE_INFINITY;
		for (int x = x0 + 1; x < x1; x++) {
			for (int z = z0 + 1; z < z1; z++) {
				if (!hasShoulderClearance(seed, x, z)) continue;
				for (int deg = 0; deg < 360; deg += 15) {
					double rad = Math.toRadians(deg);
					double vx = -Math.sin(rad), vz = Math.cos(rad);
					if (!eyeLineClear(seed, x + 0.5, z + 0.5, x + 0.5 + vx * 3.0, z + 0.5 + vz * 3.0)) continue;
					int desks = 0, panels = 0;
					for (int tx = x0 + 1; tx < x1; tx++) {
						for (int tz = z0 + 1; tz < z1; tz++) {
							double ddx = tx - x, ddz = tz - z;
							double dist = Math.hypot(ddx, ddz);
							if (dist < 2.2 || dist > 9.5) continue;
							double cos = (ddx * vx + ddz * vz) / dist;
							if (cos < 0.82) continue;
							Tile t = Level4Layout.tile(seed, tx, tz);
							var p = Level4OfficeRooms.placementAt(seed, tx, STAND, tz, t);
							if (p == null) continue;
							if (p.piece() == Level4OfficeRooms.Piece.WORKSTATION_DESK) desks++;
							else if (p.piece() == Level4OfficeRooms.Piece.CUBICLE_PANEL) panels++;
						}
					}
					double score = desks * 4.0 + panels * 2.0 + Math.min(desks, 4) * 3.0;
					if (score > bestScore) {
						bestScore = score;
						bestX = x;
						bestZ = z;
						bestYaw = deg;
					}
				}
			}
		}
		return new int[] {bestX, bestZ, bestYaw, x0, z0, x1, z1};
	}

	@FunctionalInterface
	private interface PieceScorer {
		void accumulate(Level4OfficeRooms.Piece p1, Level4OfficeRooms.Piece p2, int[] counts);
	}

	private static int[] scoreSightlineCamera(long seed, int x0, int z0, int x1, int z1,
			boolean requireShoulder, double minEyeClear, double maxRange, double cosMin,
			PieceScorer accum, java.util.function.ToDoubleFunction<int[]> scoreFn) {
		int bestX = x0 + 2, bestZ = z0 + 3, bestYaw = 0;
		double bestScore = Double.NEGATIVE_INFINITY;
		for (int pass = requireShoulder ? 0 : 1; pass < 2 && bestScore == Double.NEGATIVE_INFINITY; pass++) {
			for (int x = x0 + 1; x < x1; x++) {
				for (int z = z0 + 1; z < z1; z++) {
					if (!(pass == 0 ? hasShoulderClearance(seed, x, z) : isOpenStandingAir(seed, x, z))) continue;
					for (int deg = 0; deg < 360; deg += 15) {
						double rad = Math.toRadians(deg);
						double vx = -Math.sin(rad), vz = Math.cos(rad);
						if (!eyeLineClear(seed, x + 0.5, z + 0.5, x + 0.5 + vx * minEyeClear, z + 0.5 + vz * minEyeClear)) continue;
						int[] counts = new int[6];
						for (int tx = x0 + 1; tx < x1; tx++) {
							for (int tz = z0 + 1; tz < z1; tz++) {
								double ddx = tx - x, ddz = tz - z;
								double dist = Math.hypot(ddx, ddz);
								if (dist < 1.5 || dist > maxRange) continue;
								if ((ddx * vx + ddz * vz) / dist < cosMin) continue;
								Tile t = Level4Layout.tile(seed, tx, tz);
								var p1 = Level4OfficeRooms.placementAt(seed, tx, STAND, tz, t);
								var p2 = Level4OfficeRooms.placementAt(seed, tx, STAND + 1, tz, t);
								accum.accumulate(p1 != null ? p1.piece() : null, p2 != null ? p2.piece() : null, counts);
							}
						}
						double score = scoreFn.applyAsDouble(counts);
						if (score > bestScore) {
							bestScore = score;
							bestX = x;
							bestZ = z;
							bestYaw = deg;
						}
					}
				}
			}
		}
		return new int[] {bestX, bestZ, bestYaw, x0, z0, x1, z1};
	}

	private static int[] pickRestroomCamera(long seed, int x0, int z0, int x1, int z1) {
		return scoreSightlineCamera(seed, x0, z0, x1, z1, false, 5.0, 11.5, 0.72, (p1, p2, c) -> {
			if (p1 == Level4OfficeRooms.Piece.SINK_VANITY) c[0]++;
			else if (p1 == Level4OfficeRooms.Piece.STALL_DOOR) c[1]++;
			else if (p1 == Level4OfficeRooms.Piece.TOILET || p1 == Level4OfficeRooms.Piece.URINAL) c[2]++;
			else if (p1 == Level4OfficeRooms.Piece.WET_FLOOR_SIGN) c[3]++;
			if (p2 == Level4OfficeRooms.Piece.BATHROOM_MIRROR) c[4]++;
		}, c -> Math.min(c[0], 3) * 4.0 + Math.min(c[4], 3) * 2.0 + Math.min(c[1], 2) * 5.0
				+ Math.min(c[2], 2) * 4.0 + Math.min(c[3], 1) * 5.0 + c[0] + c[1]);
	}

	private static int[] pickBreakroomCamera(long seed, int x0, int z0, int x1, int z1) {
		return scoreSightlineCamera(seed, x0, z0, x1, z1, false, 4.5, 11.5, 0.72, (p1, p2, c) -> {
			if (p1 == Level4OfficeRooms.Piece.KITCHEN_SINK || p1 == Level4OfficeRooms.Piece.KITCHEN_COUNTER) c[0]++;
			else if (p1 == Level4OfficeRooms.Piece.FRIDGE) c[1]++;
			else if (p1 == Level4OfficeRooms.Piece.BREAKROOM_TABLE || p1 == Level4OfficeRooms.Piece.LOBBY_SOFA) c[2]++;
			else if (p1 == Level4OfficeRooms.Piece.VENDING || p1 == Level4OfficeRooms.Piece.WATER_COOLER) c[3]++;
			if (p2 == Level4OfficeRooms.Piece.COFFEE_MAKER) c[4]++;
		}, c -> Math.min(c[0], 3) * 4.0 + Math.min(c[1], 1) * 6.0 + Math.min(c[4], 1) * 6.0
				+ Math.min(c[2], 2) * 4.0 + Math.min(c[3], 1) * 3.0 + c[0]);
	}

	private static int[] pickReceptionCamera(long seed, int x0, int z0, int x1, int z1) {
		return scoreSightlineCamera(seed, x0, z0, x1, z1, true, 4.5, 13.0, 0.75, (p1, p2, c) -> {
			if (p1 == Level4OfficeRooms.Piece.RECEPTION_DESK) c[0]++;
			else if (p1 == Level4OfficeRooms.Piece.LOBBY_SOFA) c[1]++;
			else if (p1 == Level4OfficeRooms.Piece.COFFEE_TABLE) c[2]++;
			if (p2 == Level4OfficeRooms.Piece.COMPANY_LOGO) c[3]++;
			else if (p2 == Level4OfficeRooms.Piece.DIRECTORY_BOARD) c[4]++;
		}, c -> Math.min(c[3], 3) * 6.0 + Math.min(c[4], 1) * 6.0 + Math.min(c[0], 3) * 5.0
				+ Math.min(c[1], 2) * 3.0 + Math.min(c[2], 1) * 2.0);
	}

	private static int[] pickArchiveCamera(long seed, int x0, int z0, int x1, int z1) {
		return scoreSightlineCamera(seed, x0, z0, x1, z1, false, 4.5, 11.5, 0.72, (p1, p2, c) -> {
			if (p1 == Level4OfficeRooms.Piece.ARCHIVE_SHELF) c[0]++;
			else if (p1 == Level4OfficeRooms.Piece.FILING_CABINET) c[1]++;
			else if (p1 == Level4OfficeRooms.Piece.PAPER_SHREDDER) c[2]++;
			else if (p1 == Level4OfficeRooms.Piece.MAIL_CART || p1 == Level4OfficeRooms.Piece.PHOTOCOPIER) c[3]++;
		}, c -> Math.min(c[0], 4) * 4.0 + Math.min(c[1], 3) * 5.0 + Math.min(c[2], 1) * 6.0
				+ Math.min(c[3], 2) * 4.0 + c[0]);
	}

	private static int[] pickManagerCamera(long seed, int x0, int z0, int x1, int z1) {
		return scoreSightlineCamera(seed, x0, z0, x1, z1, false, 4.0, 12.0, 0.72, (p1, p2, c) -> {
			if (p1 == Level4OfficeRooms.Piece.EXECUTIVE_DESK) c[0]++;
			else if (p1 == Level4OfficeRooms.Piece.EXECUTIVE_CHAIR) c[1]++;
			else if (p1 == Level4OfficeRooms.Piece.BOOKSHELF) c[2]++;
			else if (p1 == Level4OfficeRooms.Piece.LOBBY_SOFA || p1 == Level4OfficeRooms.Piece.STEEL_SAFE) c[3]++;
			if (p2 == Level4OfficeRooms.Piece.DIPLOMA_FRAME || p2 == Level4OfficeRooms.Piece.DESK_LAMP) c[4]++;
		}, c -> Math.min(c[0], 3) * 6.0 + Math.min(c[1], 1) * 5.0 + Math.min(c[2], 2) * 4.0
				+ Math.min(c[4], 2) * 5.0 + Math.min(c[3], 2) * 2.0);
	}

	private static int[] pickServerCamera(long seed, int x0, int z0, int x1, int z1) {
		return scoreSightlineCamera(seed, x0, z0, x1, z1, false, 5.0, 12.5, 0.72, (p1, p2, c) -> {
			if (p1 == Level4OfficeRooms.Piece.SERVER_RACK) c[0]++;
			else if (p1 == Level4OfficeRooms.Piece.PATCH_CONSOLE) c[1]++;
			else if (p1 == Level4OfficeRooms.Piece.UPS_UNIT) c[2]++;
		}, c -> Math.min(c[0], 6) * 4.5 + Math.min(c[1], 1) * 7.0 + Math.min(c[2], 2) * 4.0 + c[0]);
	}

	private static int[] pickJanitorCamera(long seed, int x0, int z0, int x1, int z1) {
		return scoreSightlineCamera(seed, x0, z0, x1, z1, true, 2.2, 6.5, 0.65, (p1, p2, c) -> {
			if (p1 == Level4OfficeRooms.Piece.MOP_SINK) c[0]++;
			else if (p1 == Level4OfficeRooms.Piece.JANITOR_CART) c[1]++;
			else if (p1 == Level4OfficeRooms.Piece.UTILITY_SHELF) c[2]++;
		}, c -> Math.min(c[0], 1) * 10.0 + Math.min(c[1], 1) * 8.0 + Math.min(c[2], 2) * 4.0);
	}

	private static int[] findZone(long seed, BlockPos from, ZoneKind target) {
		int rx0 = Math.floorDiv(from.getX(), Level4Plan.SIZE), rz0 = Math.floorDiv(from.getZ(), Level4Plan.SIZE);
		for (int r = 0; r <= 10; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
					Level4Plan plan = Level4Plan.of(seed, rx0 + dx, rz0 + dz);
					for (Level4Plan.RoomBox box : plan.rooms) {
						if (box.kind() != target) continue;
						int x = (rx0 + dx) * Level4Plan.SIZE + box.cx() * Level4Plan.CELL + 3;
						int z = (rz0 + dz) * Level4Plan.SIZE + box.cz() * Level4Plan.CELL + 3;
						if (Level4Layout.tile(seed, x, z).kind() == Kind.AIR) return new int[] {x, z};
						if (target == ZoneKind.LIGHTWELL) {
							int cornerX = (rx0 + dx) * Level4Plan.SIZE + box.i() * Level4Plan.CELL + 3;
							int cornerZ = (rz0 + dz) * Level4Plan.SIZE + box.j() * Level4Plan.CELL + 3;
							if (Level4Layout.tile(seed, cornerX, cornerZ).kind() == Kind.AIR) return new int[] {cornerX, cornerZ};
						}
						return new int[] {x - 2, z - 2};
					}
				}
			}
		}
		return null;
	}

	private static int[] findKind(long seed, BlockPos from, Kind target) {
		for (int r = 0; r < 180; r += 1) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
					int x = from.getX() + dx, z = from.getZ() + dz;
					if (Level4Layout.tile(seed, x, z).kind() == target) return new int[] {x, z};
				}
			}
		}
		return null;
	}

	private static int[] indoorStandNextTo(long seed, int wx, int wz) {
		int[][] dirs = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}};
		for (int[] d : dirs) {
			int sx = wx + d[0], sz = wz + d[1];
			if (Level4Layout.tile(seed, sx, sz).kind() == Kind.AIR) return new int[] {sx, sz};
		}
		return null;
	}

	private static int[] findFireDoorWithSignView(long seed, BlockPos from) {
		for (int r = 1; r <= 120; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
					int x = from.getX() + dx, z = from.getZ() + dz;
					Tile t = Level4Layout.tile(seed, x, z);
					if (t.kind() != Kind.FIRE_DOOR || !t.exitSign() || Level4PoiPlan.atCell(seed, x, z) != null
							|| Level4ChunkGenerator.isSealedMeetingDoor(seed, x, z)
							|| Level4ChunkGenerator.isPbxRoomEdge(seed, x, z)) continue;
					int[][] sides = Math.floorMod(z, Level4Plan.CELL) == 0
							? new int[][] {{0, 1, 180}, {0, -1, 0}}
							: new int[][] {{1, 0, 90}, {-1, 0, 270}};
					for (int[] s : sides) {
						int sx = x + s[0], sz = z + s[1];
						int cx = x + 2 * s[0], cz = z + 2 * s[1];
						if (Level4Layout.tile(seed, sx, sz).kind() == Kind.AIR
								&& Level4Layout.tile(seed, cx, cz).kind() == Kind.AIR
								&& Level4PoiPlan.atCell(seed, sx, sz) == null
								&& Level4PoiPlan.atCell(seed, cx, cz) == null) {
							return new int[] {cx, cz, x, z, sx, sz, s[2]};
						}
					}
				}
			}
		}
		return null;
	}

	private static int[] findPlenumCrawl(long seed, BlockPos from) {
		for (int dx = -12; dx <= 12; dx++) {
			for (int dz = -12; dz <= 12; dz++) {
				int x = from.getX() + dx, z = from.getZ() + dz;
				Level4Layout.PlenumInfo pi = Level4Layout.plenumInfo(seed, x, z);
				if (pi != null && !pi.wallShell() && pi.ladderDir() < 0 && !pi.duct()) {
					return new int[] {x, z};
				}
			}
		}
		return null;
	}

	private static int[] findSubTunnelCorridor(long seed, BlockPos from) {
		int rx0 = Math.floorDiv(from.getX(), Level4Plan.SIZE), rz0 = Math.floorDiv(from.getZ(), Level4Plan.SIZE);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				Level4Plan plan = Level4Plan.of(seed, rx0 + dx, rz0 + dz);
				if (plan.tunnelJ < 0) continue;
				int ci = (plan.tunnelI0 + plan.tunnelI1) / 2;
				int x = (rx0 + dx) * Level4Plan.SIZE + ci * Level4Plan.CELL + 3;
				int z = (rz0 + dz) * Level4Plan.SIZE + plan.tunnelJ * Level4Plan.CELL + 3;
				Level4Layout.SubTunnelInfo sub = Level4Layout.subTunnelInfo(seed, x, z);
				if (sub != null && sub.corridor()) return new int[] {x, z};
			}
		}
		return null;
	}

	private static int[] findLightwellShaft(long seed, BlockPos from) {
		for (int dx = -14; dx <= 14; dx++) {
			for (int dz = -14; dz <= 14; dz++) {
				int x = from.getX() + dx, z = from.getZ() + dz;
				if (Level4Layout.isLightwellShaft(seed, x, z)
						&& Math.floorMod(x, Level4Plan.CELL) == 3
						&& Math.floorMod(z, Level4Plan.CELL) == 3) {
					return new int[] {x, z};
				}
			}
		}
		return null;
	}

	private static int[] findElevatedBridgeStand(long seed, BlockPos from) {
		int rx0 = Math.floorDiv(from.getX(), Level4Plan.SIZE), rz0 = Math.floorDiv(from.getZ(), Level4Plan.SIZE);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				int x0 = (rx0 + dx) * Level4Plan.SIZE, z0 = (rz0 + dz) * Level4Plan.SIZE;
				for (int lx = 0; lx < Level4Plan.SIZE; lx++) {
					for (int lz = 0; lz < Level4Plan.SIZE; lz++) {
						int x = x0 + lx, z = z0 + lz;
						Level4Layout.BridgeInfo bi = Level4Layout.skybridgeInfo(seed, x, z);
						if (bi != null && bi.elevated() && bi.spanPos() == 14 && bi.perpPos() == 3
								&& Level4Layout.tile(seed, x, z).kind() == Kind.AIR) {
							return new int[] {x, z, bi.eastWest() ? 270 : 0};
						}
					}
				}
			}
		}
		return null;
	}

	private static int[] findRainWindowView(long seed, BlockPos from) {
		int[] win = findKind(seed, from, Kind.WINDOW_RAIN);
		if (win == null) return null;
		int[][] dirs = {{0, 2, 180}, {0, -2, 0}, {2, 0, 90}, {-2, 0, 270}};
		for (int[] d : dirs) {
			int sx = win[0] + d[0], sz = win[1] + d[1];
			int midX = win[0] + d[0] / 2, midZ = win[1] + d[1] / 2;
			if (Level4Layout.tile(seed, sx, sz).kind() == Kind.AIR
					&& Level4Layout.tile(seed, midX, midZ).kind() == Kind.AIR) {
				return new int[] {sx, sz, d[2]};
			}
		}
		return null;
	}

	private static int[] findExitView(long seed, BlockPos from, Level4Exit target) {
		int rx0 = Math.floorDiv(from.getX(), Level4Plan.SIZE), rz0 = Math.floorDiv(from.getZ(), Level4Plan.SIZE);
		for (int r = 0; r <= 10; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
					Level4Plan plan = Level4Plan.of(seed, rx0 + dx, rz0 + dz);
					for (PlacedExit pe : plan.exits) {
						if (pe.exit() != target) continue;
						int[] view = exitViewFromPlaced(seed, rx0 + dx, rz0 + dz, pe);
						if (view != null) return view;
					}
				}
			}
		}
		return null;
	}

	private static int[] findVanishingExit(long seed, BlockPos from) {
		int rx0 = Math.floorDiv(from.getX(), Level4Plan.SIZE), rz0 = Math.floorDiv(from.getZ(), Level4Plan.SIZE);
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				Level4Plan plan = Level4Plan.of(seed, rx0 + dx, rz0 + dz);
				for (PlacedExit pe : plan.exits) {
					if (!pe.exit().vanishing || pe.exit() == Level4Exit.HATCH_2) continue;
					int[] view = exitViewFromPlaced(seed, rx0 + dx, rz0 + dz, pe);
					if (view != null) return view;
				}
			}
		}
		return null;
	}

	/** Returns {ex, ey, ez, standX, standZ, yaw} for an exit, accounting for 3D stairwell/basement offsets. */
	private static int[] exitViewFromPlaced(long seed, int rx, int rz, PlacedExit pe) {
		int cx = pe.cell() % Level4Plan.N, cz = pe.cell() / Level4Plan.N;
		int baseX = rx * Level4Plan.SIZE + cx * Level4Plan.CELL;
		int baseZ = rz * Level4Plan.SIZE + cz * Level4Plan.CELL;
		int doorDepth = (pe.exit() == Level4Exit.ELEVATOR_3 || pe.exit() == Level4Exit.BASEMENT_71 || !pe.exit().hasStructure()) ? 0 : 1;
		int ex = switch (pe.dir()) {
			case Level4Plan.WEST -> baseX + doorDepth;
			case Level4Plan.EAST -> baseX + Level4Plan.CELL - 1 - doorDepth;
			default -> baseX + 3;
		};
		int ez = switch (pe.dir()) {
			case Level4Plan.NORTH -> baseZ + doorDepth;
			case Level4Plan.SOUTH -> baseZ + Level4Plan.CELL - 1 - doorDepth;
			default -> baseZ + 3;
		};
		int ey = switch (pe.exit()) {
			case STAIRS_5, OMEGA_STAIRS_5, STAIRS_6, OMEGA_STAIRS_6 -> Level4ChunkGenerator.FLOOR_Y + 3;
			case BASEMENT_71 -> Level4ChunkGenerator.FLOOR_Y - 1;
			default -> STAND;
		};
		int standDepth = pe.exit().hasStructure() ? 4 : 3;
		int sx = switch (pe.dir()) {
			case Level4Plan.WEST -> baseX + standDepth;
			case Level4Plan.EAST -> baseX + Level4Plan.CELL - 1 - standDepth;
			default -> baseX + 3;
		};
		int sz = switch (pe.dir()) {
			case Level4Plan.NORTH -> baseZ + standDepth;
			case Level4Plan.SOUTH -> baseZ + Level4Plan.CELL - 1 - standDepth;
			default -> baseZ + 3;
		};
		if (Level4Layout.tile(seed, ex, ez).kind() != Kind.EXIT_DOOR) return null;
		if (Level4Layout.tile(seed, sx, sz).kind() != Kind.AIR) return null;
		int yaw = switch (pe.dir()) {
			case Level4Plan.NORTH -> 180;
			case Level4Plan.SOUTH -> 0;
			case Level4Plan.EAST -> 270;
			default -> 90;
		};
		return new int[] {ex, ey, ez, sx, sz, yaw};
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game, double x, double y, double z, float yaw, float pitch, boolean populate, String name) {
		var server = game.getServer();
		server.runOnServer(s -> player(s).teleportTo(x, y, z));
		server.runCommand("rotate @p " + yaw + " " + pitch);
		game.getConnection().waitForChunksDownload();
		if (populate) {
			long seed = server.computeOnServer(s -> Level4ChunkGenerator.planSeed(level4(s).getChunkSource().randomState()));
			server.runOnServer(s -> Level4Bases.populateNear(level4(s), seed, player(s)));
		}
		context.waitTicks(12);
		game.getConnection().waitForChunksRender();
		context.takeScreenshot(name);
	}

	private static ServerLevel level4(MinecraftServer server) {
		return Level4.open(server);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
