package dev.noclip.backrooms.level5;

import net.minecraft.world.level.block.Block;
import java.util.Map;
import java.util.HashMap;
import dev.noclip.backrooms.core.Treasure;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.people.Activity;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.level1.Level1Items;
import dev.noclip.backrooms.level3.Level3;
import dev.noclip.backrooms.level3.Level3Blocks;
import dev.noclip.backrooms.level4.Level4;
import dev.noclip.backrooms.level4.Level4Blocks;
import dev.noclip.backrooms.level5.Level5Layout.Kind;
import dev.noclip.backrooms.level5.Level5Layout.Tile;
import dev.noclip.backrooms.level5.Level5Plan.PlacedExit;
import dev.noclip.backrooms.level5.Level5Plan.ZoneKind;
import dev.noclip.backrooms.level5.Level5PoiPlan.PlacedPoi;
import dev.noclip.backrooms.level5.Level5PoiPlan.PoiKind;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.props.BackroomsProps;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plays Level 5 ("Terror Hotel") Phase 1 &amp; 2 in a real client:
 * - Enter from Level 4 via LevelExits("5")
 * - Verify furnished Column Lobby, Guest Rooms, Beverly Mahjong table, and Boiler Machinery
 * - Verify locked Guest Room doors + unlocking with Room Key
 * - Verify Beverly Room Mahjong force-field repels survival players
 * - Verify Boiler leaking pipe fills 2 Almond Water bottles and runs dry
 * - Verify 1-382 Elevator (Floor 3 intra-level travel, Floor 0 -> Level 3 exit, Floor 13+ warn-then-fatal)
 * - Verify old stairwell ("4") -> Level 4 exit
 */
public final class Level5ClientTest implements FabricClientGameTest {
	private static final int STAND = Level5ChunkGenerator.FLOOR_Y + 1;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runCommand("gamemode spectator @a");

			if (!dev.noclip.backrooms.TestFilter.section("rest") && dev.noclip.backrooms.TestFilter.section("originals")) {
				server.runOnServer(s -> LevelExits.use(player(s), "5"));
				server.waitFor(s -> Level5.is(player(s).level()), 100);
				game.getConnection().waitForChunksDownload();
				long origSeed = server.computeOnServer(s -> Level5ChunkGenerator.planSeed(level5(s).getChunkSource().randomState()));
				checkOriginalsCardTable(context, game, origSeed);
				return;
			}

			enterFromLevel4(context, game);
			long seed = server.computeOnServer(s -> Level5ChunkGenerator.planSeed(level5(s).getChunkSource().randomState()));
			BlockPos arrival = server.computeOnServer(s -> player(s).blockPosition());
			server.runOnServer(s -> {
				ServerLevel l5 = level5(s);
				Tile tile = Level5Layout.tile(seed, arrival.getX(), arrival.getZ());
				check(tile.kind() == Kind.AIR, "arrived inside non-air at " + arrival);
				check(!player(s).isInWall(), "arrived inside a wall");
				check(!Level5.inBoilerRoom(l5, arrival.getX(), arrival.getZ()),
						"arrival should be in Main Hall, not Boiler Room");
			});

			// 1. Main Hall Corridor screenshot
			int[] corrView = findOpenView(seed, ZoneKind.MAIN_CORRIDOR, false);
			if (corrView != null) {
				shoot(context, game, corrView[0] + 0.5, STAND, corrView[1] + 0.5, corrView[2], 4, "level5_main_corridor");
			}

			// 2. Furnished Column Lobby check & screenshot
			int[] lobby = findZoneCenter(seed, ZoneKind.COLUMN_LOBBY);
			check(lobby != null, "expected COLUMN_LOBBY in region 0,0");
			shoot(context, game, lobby[0] + 10.5, STAND, lobby[1] + 10.5, 135, 8, "level5_column_lobby");
			server.runOnServer(s -> {
				ServerLevel l5 = level5(s);
				check(!Level5.inBoilerRoom(l5, lobby[0], lobby[1]), "Column Lobby must not report as Boiler Room");
				if (Level5PoiPlan.atCell(seed, lobby[0] - 2, lobby[1] - 2) == null) {
					check(l5.getBlockState(new BlockPos(lobby[0] - 2, STAND, lobby[1] - 2)).is(Level5Blocks.HOTEL_GRANDFATHER_CLOCK),
							"expected grandfather clock in Column Lobby");
				}
				check(l5.getBlockState(new BlockPos(lobby[0] + 6, STAND, lobby[1] + 7)).is(Level5Blocks.HOTEL_CHESTERFIELD),
						"expected Chesterfield sofa in Column Lobby center");
				check(l5.getBlockState(new BlockPos(lobby[0] - 2, STAND, lobby[1] + 16)).is(Level5Blocks.HOTEL_FRONT_DESK),
						"expected reception front desk in Column Lobby");
				check(l5.getBlockState(new BlockPos(lobby[0] - 2, STAND + 1, lobby[1] + 16)).is(Level5Blocks.HOTEL_SERVICE_BELL),
						"expected service bell on reception desk");
			});

			// 3. Guest Room furnishings & locked door key interaction
			int[] guest = findFurnishedRoom(seed);
			check(guest != null, "expected GUEST_ROOM in region 0,0");
			shoot(context, game, guest[0] - 1.0, STAND, guest[1] - 1.0, 315, 10, "level5_guest_room");
			server.runCommand("gamemode survival @a");
			context.waitTicks(2);
			server.runOnServer(s -> {
				ServerLevel l5 = level5(s);
				BlockPos room = new BlockPos(guest[0] - 3, STAND, guest[1] - 3);
				check(bedParts(l5, room).size() == 6, "expected a 2x3 brass bed in Guest Room");
				check(l5.getBlockState(new BlockPos(guest[0] - 2, STAND, guest[1] - 2)).is(Level5Blocks.HOTEL_WARDROBE),
						"expected wardrobe in Guest Room");
				// Furniture only pays out where blockAt() agrees with the world, with the seed the handler uses.
				long live = Level5ChunkGenerator.planSeed(l5.getChunkSource().randomState());
				for (BlockPos p : new BlockPos[] {new BlockPos(guest[0] - 2, STAND, guest[1] - 2),
						new BlockPos(lobby[0] - 2, STAND, lobby[1] + 16)}) {
					check(Level5ChunkGenerator.blockAt(live, p.getX(), p.getY(), p.getZ()).is(l5.getBlockState(p).getBlock()),
							"generated furniture not recognised at " + p);
				}
				BlockPos doorPos = findNearestLockedDoor(l5, new BlockPos(guest[0], STAND, guest[1]), 48);
				check(doorPos != null, "expected at least one locked guestroom door in region 0,0");
				checkBigFurniture(seed);
				// Breaking one part removes the whole bed (put it back for the screenshots that follow).
				List<BlockPos> parts = bedParts(l5, room);
				List<BlockState> states = parts.stream().map(l5::getBlockState).toList();
				l5.destroyBlock(parts.get(parts.size() - 1), false);
				check(bedParts(l5, room).isEmpty(), "bed should break as a whole");
				for (int i = 0; i < parts.size(); i++) l5.setBlock(parts.get(i), states.get(i), 2 | 16);
				// Every doorway in one map: wall (not a gap) above the two door blocks.
				for (int x = 0; x < Level5Plan.SIZE; x++) {
					for (int z = 0; z < Level5Plan.SIZE; z++) {
						Level5Layout.Kind kind = Level5Layout.tile(seed, x, z).kind();
						if (kind == Level5Layout.Kind.DOOR || kind == Level5Layout.Kind.IRON_DOOR) {
							check(!Level5ChunkGenerator.blockAt(seed, x, STAND + 2, z).isAir(), "gap above the doorway at " + x + ", " + z);
						}
					}
				}
				ServerPlayer p = player(s);
				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Level5Items.HOTEL_ROOM_KEY, 2));
				var hit = new BlockHitResult(Vec3.atCenterOf(doorPos), Direction.NORTH, doorPos, false);
				l5.getBlockState(doorPos).useItemOn(p.getMainHandItem(), l5, p, InteractionHand.MAIN_HAND, hit);
				BlockState after = l5.getBlockState(doorPos);
				check(!after.getValue(Level5RoomDoorBlock.LOCKED) && after.getValue(DoorBlock.OPEN),
						"Room Key should unlock and open hotel_room_door");
				check(p.getMainHandItem().getCount() == 1, "Room Key should consume 1 key on unlock");
			});
			server.runCommand("gamemode spectator @a");

			// 4. Beverly Room Mahjong table screenshot & force-field check
			int bevCx = 7 * Level5Plan.CELL + 3;
			int bevCz = 7 * Level5Plan.CELL + 3;
			shoot(context, game, bevCx - 7.5, STAND, bevCz - 7.5, 315, 6, "level5_beverly_room");
			server.runOnServer(s -> {
				ServerLevel l5 = level5(s);
				check(!Level5.inBoilerRoom(l5, bevCx, bevCz), "Beverly Room must not report as Boiler Room");
				check(l5.getBlockState(new BlockPos(bevCx, STAND, bevCz)).is(Level5Blocks.BEVERLY_MAHJONG_TABLE),
						"expected Mahjong table at Beverly Room center");
				BlockPos rail = new BlockPos(bevCx - 15, STAND + 6, bevCz);
				BlockState bars = l5.getBlockState(rail);
				check(bars.is(Level5Blocks.HOTEL_BRASS_GATE) && bars.getValue(IronBarsBlock.NORTH)
						&& bars.getValue(IronBarsBlock.SOUTH), "gallery railing should be connected: " + bars);
				check(l5.getBlockState(rail.below()).is(Level5Blocks.HOTEL_WALNUT_FLOOR),
						"gallery railing should stand on the walkway");
			});
			server.runOnServer(s -> {
				ServerLevel l5 = level5(s);
				check(l5.getBlockState(new BlockPos(bevCx - 14, STAND, bevCz - 9)).is(Blocks.DARK_OAK_STAIRS)
						&& l5.getBlockState(new BlockPos(bevCx - 14, STAND + 5, bevCz - 4)).is(Blocks.DARK_OAK_STAIRS),
						"expected stairs up to the Beverly gallery");
				check(l5.getBlockState(new BlockPos(bevCx - 15, STAND + 6, bevCz - 4)).isAir(),
						"gallery railing should open at the stair head");
				check(Level5Blocks.HOTEL_SUITCASE.defaultBlockState().is(Treasure.TAG)
						&& Level5Blocks.BOILER_LOCKER.defaultBlockState().is(Treasure.TAG),
						"suitcases and lockers must not be breakable");
				check(Level5PoiEvents.takeRest(player(s)) && !Level5PoiEvents.takeRest(player(s)),
						"Hotel Home rest must have a cooldown");
			});
			shoot(context, game, bevCx - 10.5, STAND + 6, bevCz + 0.5, 60, 15, "level5_beverly_railing");
			server.runCommand("gamemode survival @a");
			server.runOnServer(s -> player(s).teleportTo(level5(s), bevCx + 1.2, STAND, bevCz + 0.5, java.util.Set.of(), 0, 0, true));
			context.waitTicks(22);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				double dist = Math.hypot(p.getX() - (bevCx + 0.5), p.getZ() - (bevCz + 0.5));
				check(dist > 1.35 || p.getDeltaMovement().horizontalDistance() > 0.05,
						"Beverly Mahjong force-field should push player back (dist=" + dist + ")");
			});
			server.runCommand("gamemode spectator @a");

			// 5. Boiler Room walkway + machinery + leaking Almond Water pipe + pit ladder
			int[] boilerView = findOpenView(seed, ZoneKind.BOILER_WALKWAY, true);
			if (boilerView == null) boilerView = findOpenView(seed, ZoneKind.BOILER_WALKWAY, false);
			check(boilerView != null, "expected BOILER_WALKWAY in region 0,0");
			final int[] boilerSpot = boilerView;
			shoot(context, game, boilerSpot[0] + 0.5, STAND, boilerSpot[1] + 0.5, boilerSpot[2], 6, "level5_boiler_room");

			int[] mach = findZoneCenter(seed, ZoneKind.BOILER_MACHINERY);
			check(mach != null, "expected BOILER_MACHINERY in region 0,0");
			shoot(context, game, mach[0] + 0.5, STAND, mach[1] + 0.5, 225, 8, "level5_boiler_machinery");
			server.runCommand("gamemode survival @a");
			context.waitTicks(2);
			server.runOnServer(s -> {
				ServerLevel l5 = level5(s);
				check(Level5.inBoilerRoom(l5, boilerSpot[0], boilerSpot[1]), "Boiler Room marker missing");
				Level5Plan plan = Level5Plan.of(seed, 0, 0);
				int lx = plan.pitI * Level5Plan.CELL + 3;
				int lz = plan.pitJ * Level5Plan.CELL;
				check(l5.getBlockState(new BlockPos(lx, Level5Layout.PIT_FLOOR_Y + 1, lz)).is(Blocks.LADDER),
						"expected escape ladder in Boiler Pit");

				BlockPos pipePos = new BlockPos(mach[0] + 2, STAND + 2, mach[1] + 2);
				check(l5.getBlockState(pipePos).is(Level5Blocks.BOILER_PIPE_LEAK),
						"expected leaking pipe in BOILER_MACHINERY at " + pipePos);
				check(l5.getBlockState(pipePos.below(2)).is(Level5Blocks.BOILER_PIPE_RUST)
						&& l5.getBlockState(pipePos.above()).is(Level5Blocks.BOILER_PIPE_RUST),
						"leaking pipe should be part of a floor-to-ceiling riser");
				check(l5.getBlockState(pipePos.below().west()).is(Level5Blocks.BOILER_HANDWHEEL),
						"expected valve wheel mounted beside the riser");
				ServerPlayer p = player(s);
				p.getInventory().clearContent();
				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 3));
				var hit = new BlockHitResult(Vec3.atCenterOf(pipePos), Direction.WEST, pipePos, false);
				l5.getBlockState(pipePos).useItemOn(p.getMainHandItem(), l5, p, InteractionHand.MAIN_HAND, hit);
				l5.getBlockState(pipePos).useItemOn(p.getMainHandItem(), l5, p, InteractionHand.MAIN_HAND, hit);
				l5.getBlockState(pipePos).useItemOn(p.getMainHandItem(), l5, p, InteractionHand.MAIN_HAND, hit);
				check(l5.getBlockState(pipePos).getValue(Level5Blocks.LeakingPipeBlock.USES) == 0,
						"leaking pipe should have 0 uses after 2 fills");
				check(p.getInventory().countItem(Level1Items.ALMOND_WATER) == 2,
						"expected 2 Almond Water bottles from leaking pipe");
			});
			server.runCommand("gamemode spectator @a");

			// 5b. Phase 3 Structural Variations: Large Hall, Catwalk, Descent shaft, and Boiler Special
			int[] p3Hall = findAnyMainHallLargeRoom(seed);
			check(p3Hall != null, "expected a Phase 3 Main Hall room near spawn");
			shoot(context, game, p3Hall[0] + 0.5, STAND, p3Hall[1] + 0.5, 45, 10, "level5_phase3_hall");

			Level5Plan plan0 = Level5Plan.of(seed, 0, 0);
			int catX = (plan0.catwalkI + 1) * Level5Plan.CELL + 2;
			int catZ = plan0.catwalkJ * Level5Plan.CELL + 2;
			int catCamX = (plan0.catwalkI + 1) * Level5Plan.CELL + 5;
			int catCamZ = (plan0.catwalkJ + 1) * Level5Plan.CELL + 5;
			shoot(context, game, catCamX + 0.5, STAND + 0.5, catCamZ + 0.5, 145, -18, "level5_phase3_catwalk");
			server.runOnServer(s -> {
				ServerLevel l5 = level5(s);
				check(l5.getBlockState(new BlockPos(catX, STAND + 4, catZ)).is(Blocks.LADDER),
						"expected upper catwalk ladder at " + catX + "," + catZ);
				check(l5.getBlockState(new BlockPos(catX, STAND + 4, catZ + 1)).is(Level5Blocks.BOILER_GREEN_WALKWAY),
						"expected elevated catwalk walkway deck");
			});

			int descX = plan0.descentI * Level5Plan.CELL + 3;
			int descZ = plan0.descentJ * Level5Plan.CELL + 3;
			int descLadderX = plan0.descentOpenDir == Level5Plan.WEST
					? plan0.descentI * Level5Plan.CELL + 5
					: plan0.descentI * Level5Plan.CELL + 1;
			double descCamX = plan0.descentOpenDir == Level5Plan.WEST ? descX - 1.2 : descX + 2.2;
			shoot(context, game, descCamX, Level5Layout.DESCENT_FLOOR_Y + 2.2, descZ - 0.8,
					plan0.descentOpenDir == Level5Plan.WEST ? 305 : 55, 12, "level5_phase3_descent");
			server.runOnServer(s -> {
				ServerLevel l5 = level5(s);
				check(l5.getBlockState(new BlockPos(descX, Level5Layout.DESCENT_FLOOR_Y, descZ)).is(Level5Blocks.BOILER_FLOOR_GRATE),
						"expected sealed Level-6 hatch at Descent bottom");
				check(l5.getBlockState(new BlockPos(descLadderX, Level5Layout.DESCENT_FLOOR_Y + 1, descZ)).is(Blocks.LADDER)
						&& l5.getBlockState(new BlockPos(descLadderX, Level5Layout.FLOOR_Y, descZ)).is(Blocks.LADDER),
						"expected continuous climbable ladder from Descent bottom to FLOOR_Y");
			});

			int[] boilerVar = findZoneInNearbyRegions(seed, ZoneKind.HIVE);
			if (boilerVar == null) boilerVar = findZoneInNearbyRegions(seed, ZoneKind.FURNACE_ROOM);
			check(boilerVar != null, "expected HIVE or FURNACE_ROOM in nearby regions");
			shoot(context, game, boilerVar[0] + 0.5, STAND, boilerVar[1] + 0.5, 45, 10, "level5_phase3_boiler_variant");

			// 5c. Phase 4 POIs & Factions: M.E.G. Housekeeping Outpost, The Originals in Beverly, and SavedData loot
			Level5PoiPlan poiPlan0 = Level5PoiPlan.of(seed, 0, 0);
			PlacedPoi megPoi = poiPlan0.pois.stream().filter(p -> p.kind() == PoiKind.MEG_HOUSEKEEPING).findFirst().orElse(null);
			check(megPoi != null, "expected MEG_HOUSEKEEPING POI in region 0,0");
			int megBaseX = megPoi.cellI() * Level5Plan.CELL;
			int megBaseZ = megPoi.cellJ() * Level5Plan.CELL;
			server.runCommand("gamemode survival @a");
			server.runOnServer(s -> player(s).teleportTo(level5(s), megBaseX + 3.5, STAND, megBaseZ + 3.5, java.util.Set.of(), 180, 10, true));
			context.waitTicks(4);
			server.runOnServer(s -> {
				ServerLevel l5 = level5(s);
				ServerPlayer sp = player(s);
				check(l5.getBlockState(new BlockPos(megBaseX + 1, STAND, megBaseZ + 1)).is(BackroomsProps.RELAY_DROPOFF_BOX),
						"expected relay dropoff box at MEG Housekeeping outpost");
				check(l5.getBlockState(new BlockPos(megBaseX + 5, STAND, megBaseZ + 1)).is(Level5Blocks.HOTEL_MAP_TABLE),
						"expected map table at MEG Housekeeping outpost");
				check(l5.getBlockState(new BlockPos(megBaseX + 1, STAND, megBaseZ + 5)).is(Level5Blocks.BOILER_LOCKER)
						&& l5.getBlockState(new BlockPos(megBaseX + 2, STAND, megBaseZ + 1)).is(Level4Blocks.OMEGA_BARRICADE)
						&& l5.getBlockState(new BlockPos(megBaseX + 1, STAND, megBaseZ + 2)).is(Level4Blocks.MEG_SUPPLY_CRATE),
						"outpost needs its locker, barricade and supply crate");
				check(l5.getBlockState(new BlockPos(megBaseX, STAND + 1, megBaseZ + 1)).is(Level5Blocks.HOTEL_MEG_SIGN),
						"outpost needs its M.E.G. sign");
				check(l5.getBlockState(new BlockPos(megBaseX + 3, STAND + 4, megBaseZ + 3)).is(Level3Blocks.FLOODLIGHT)
						&& l5.getBrightness(LightLayer.BLOCK, new BlockPos(megBaseX + 3, STAND, megBaseZ + 3)) >= 10,
						"outpost work light: " + l5.getBlockState(new BlockPos(megBaseX + 3, STAND + 4, megBaseZ + 3)) + " light "
								+ l5.getBrightness(LightLayer.BLOCK, new BlockPos(megBaseX + 3, STAND, megBaseZ + 3)));
				for (int i = 1; i <= 5; i++) {
					check(l5.getBlockState(new BlockPos(megBaseX + 3, STAND, megBaseZ + i)).isAir()
							&& l5.getBlockState(new BlockPos(megBaseX + i, STAND, megBaseZ + 3)).isAir(), "outpost passages must stay open");
				}
				Level5Factions.populateNear(l5, seed, sp);
				List<Person> megStaff = l5.getEntitiesOfClass(Person.class, sp.getBoundingBox().inflate(14),
						p -> p.entityTags().contains(Level5Factions.MEG_SCOUT_TAG));
				check(!megStaff.isEmpty(), "expected M.E.G. Housekeeping NPCs to spawn");
				check(megStaff.getFirst().activity() == Activity.NONE, "a fresh officer has not started working yet");
				BlockPos lockerPos = new BlockPos(megBaseX + 1, STAND, megBaseZ + 5);
				sp.getInventory().clearContent();
				Level5PoiEvents.usePoiContainerForTest(l5, sp, lockerPos);
				check(Level5PoiEvents.isClaimed(l5, lockerPos), "POI locker must persist claimed in SavedData");
				check(sp.getInventory().countItem(Level1Items.ALMOND_WATER) >= 1,
						"MEG Housekeeping locker should grant Almond Water");
			});
			// Standing among them: they stay off work. Gone (spectators do not count): they stay as they were.
			context.waitTicks(25);
			server.runOnServer(s -> check(megStaff(s).stream().allMatch(p -> p.activity() == Activity.NONE),
					"M.E.G. staff must not work while a player is beside them"));
			server.runOnServer(s -> player(s).teleportTo(level5(s), megBaseX + 14.5, STAND, megBaseZ + 3.5, java.util.Set.of(), 90, 10, true));
			server.runCommand("gamemode creative @a");
			context.waitTicks(25);
			server.runOnServer(s -> {
				List<Person> staff = megStaff(s);
				check(staff.stream().filter(p -> p.activity() == Activity.READ).count() == 2
						&& staff.stream().filter(p -> p.activity() == Activity.COUNT).count() == 1,
						"expected officer and medic reading, quartermaster counting, got "
								+ staff.stream().map(p -> p.getName().getString() + " " + p.activity() + " " + p.blockPosition().toShortString()).toList());
			});
			server.runCommand("gamemode spectator @a");
			shoot(context, game, megBaseX + 3.5, STAND + 1.0, megBaseZ + 5.8, 180, 28, "level5_phase4_meg_outpost");
			shoot(context, game, megBaseX + 3.5, STAND + 1.0, megBaseZ + 1.2, 0, 28, "level5_phase4_meg_outpost_south");

			checkOriginalsCardTable(context, game, seed);

			PlacedPoi samplePoi = poiPlan0.pois.stream()
					.filter(p -> p.kind() != PoiKind.MEG_HOUSEKEEPING && p.kind() != PoiKind.ORIGINALS_TABLE)
					.findFirst().orElse(null);
			check(samplePoi != null, "expected additional POI in region 0,0");
			shoot(context, game, samplePoi.cellI() * Level5Plan.CELL + 3.5, STAND,
					samplePoi.cellJ() * Level5Plan.CELL + 3.5, 135, 12, "level5_phase4_poi");

			// 5d. Phase 5 Sounds, Monster Ecology (safe-zone ban + Boiler nests) & Micro-Events
			server.runCommand("gamemode survival @a");
			server.runOnServer(s -> player(s).teleportTo(level5(s), bevCx + 0.5, STAND, bevCz + 3.5, java.util.Set.of(), 0, 0, true));
			context.waitTicks(4);
			server.runOnServer(s -> {
				ServerLevel l5 = level5(s);
				ServerPlayer sp = player(s);
				check(BuiltInRegistries.SOUND_EVENT.containsKey(Level5Sounds.JAZZ.location())
								&& BuiltInRegistries.SOUND_EVENT.containsKey(Level5Sounds.SERVICE_BELL.location())
								&& BuiltInRegistries.SOUND_EVENT.containsKey(Level5Sounds.WHISPER.location()),
						"Level5Sounds must be registered");

				BlockPos bevSafe = new BlockPos(bevCx, STAND, bevCz);
				check(Level5Monsters.isSafeZone(l5, seed, bevSafe),
						"Beverly Room center must be marked safe zone for monsters");
				check(Level5Monsters.trySpawnNearForTest(l5, sp, 12) == 0,
						"Level5Monsters must not spawn monsters inside Beverly Room");

				check(Level5MicroEvents.triggerSoloWhisperForTest(l5, sp),
						"Solo behind-shoulder whisper should fire when player is alone without earplugs");
				Level5Events.grantEarPlugsCalm(sp, 200);
				check(!Level5MicroEvents.triggerSoloWhisperForTest(l5, sp),
						"Hotel ear plugs should block solo behind-shoulder whisper");

				// The machine room has a solid floor: some walkway stretches have nowhere a mob can stand.
				sp.teleportTo(l5, mach[0] + 0.5, STAND, mach[1] + 0.5, java.util.Set.of(), 0, 0, true);
			});
			context.waitTicks(4);
			game.getConnection().waitForChunksDownload();
			server.runOnServer(s -> {
				ServerLevel l5 = level5(s);
				ServerPlayer sp = player(s);
				int boilerSpawned = Level5Monsters.trySpawnNearForTest(l5, sp, 48);
				check(boilerSpawned >= 1, "Expected Boiler Room natural monster spawn (Deathmoth / Death Rat)");
				AABB box = sp.getBoundingBox().inflate(24);
				int nearMoths = l5.getEntities(Monsters.DEATHMOTH, box, Entity::isAlive).size()
						+ l5.getEntities(Monsters.DEATH_RAT, box, Entity::isAlive).size();
				check(nearMoths >= 1, "Expected live Deathmoth or Death Rat in Boiler Room after spawn");
			});
			server.runCommand("gamemode spectator @a");

			// Guest hall and boiler row, for the eye
			Level5Plan hallPlan = Level5Plan.of(seed, 0, 0);
			for (int c = 0; c < Level5Plan.N * Level5Plan.N; c++) {
				if (!hallPlan.guestHall[c]) continue;
				shoot(context, game, c % Level5Plan.N * Level5Plan.CELL + 1.5, STAND,
						c / Level5Plan.N * Level5Plan.CELL + 3.5, 270, 4, "level5_guest_hall");
				break;
			}
			shoot(context, game, 5 * Level5Plan.CELL + 3.5, STAND, 14 * Level5Plan.CELL + 3.5, 270, 4, "level5_boiler_row");

			// The vestibule is walled in; its wood panel is the way in
			BlockPos[] found = {null};
			for (int rx = -4; rx <= 4 && found[0] == null; rx++) {
				for (int rz = -4; rz <= 4 && found[0] == null; rz++) {
					for (var poi : Level5PoiPlan.of(seed, rx, rz).pois) {
						if (poi.kind() != PoiKind.VESTIBULE) continue;
						int baseX = rx * Level5Plan.SIZE + poi.cellI() * Level5Plan.CELL;
						int baseZ = rz * Level5Plan.SIZE + poi.cellJ() * Level5Plan.CELL;
						for (int[] p : new int[][] {{3, 0}, {3, 6}, {0, 3}, {6, 3}}) {
							BlockPos at = new BlockPos(baseX + p[0], STAND, baseZ + p[1]);
							if (Level5ChunkGenerator.blockAt(seed, at.getX(), STAND, at.getZ()).is(Level5Blocks.HOTEL_WOOD_PANEL)) found[0] = at;
						}
					}
				}
			}
			check(found[0] != null, "expected a walled-in vestibule within 81 regions");
			BlockPos panel = found[0];
			server.runOnServer(s -> player(s).teleportTo(level5(s), (Math.floorDiv(panel.getX(), 7) * 7) + 3.5, STAND,
					(Math.floorDiv(panel.getZ(), 7) * 7) + 3.5, java.util.Set.of(), 0, 0, true));
			game.getConnection().waitForChunksDownload();
			context.waitTicks(10);
			server.runOnServer(s -> {
				ServerLevel l5 = level5(s);
				check(l5.getBlockState(panel).is(Level5Blocks.HOTEL_WOOD_PANEL), "vestibule hidden panel missing at " + panel);
				Level5PoiEvents.usePoiContainerForTest(l5, player(s), panel);
				check(l5.getBlockState(panel).isAir() && l5.getBlockState(panel.above()).isAir(),
						"vestibule panel should slide open");
			});

			// 6. Verify STAIRS_4 returns to Level 4
			useExit(context, game, seed, Level5Exit.STAIRS_4);
			server.waitFor(s -> Level4.is(player(s).level()), 100);
			game.getConnection().waitForChunksDownload();

			// Test Floor 13+ 1st-press warn & 2nd-press fatal BackroomsDeath handling in Survival
			server.runOnServer(s -> LevelExits.use(player(s), "5"));
			server.waitFor(s -> Level5.is(player(s).level()), 100);
			server.runCommand("gamemode survival @a");
			context.waitTicks(2);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				BlockPos nearNow = p.blockPosition();
				Level5Elevator.handleSelect(p, nearNow, 13);
				check(Level5.is(p.level()) && p.isAlive() && Level5Elevator.isWarned(p),
						"1st Floor 13 press must warn once without killing");
				Level5Elevator.handleSelect(p, nearNow, 13);
				check(p.isDeadOrDying() || !Level5.is(p.level()),
						"2nd Floor 13 press must trigger fatal BackroomsDeath");
			});
			context.waitFor(client -> client.player != null && client.player.isDeadOrDying(), 100);
			context.runOnClient(client -> client.player.respawn());
			context.waitTicks(10);
			server.runCommand("gamemode spectator @a");

			// Re-enter Level 5, test Floor 3 intra-level move, then Floor 0 -> Level 3 exit
			server.runOnServer(s -> LevelExits.use(player(s), "5"));
			server.waitFor(s -> Level5.is(player(s).level()), 100);
			game.getConnection().waitForChunksDownload();
			long seed2 = server.computeOnServer(s -> Level5ChunkGenerator.planSeed(level5(s).getChunkSource().randomState()));
			BlockPos elevPos1 = exitPos(seed2, Level5Exit.ELEVATOR_3);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.teleportTo(level5(s), elevPos1.getX() + 0.5, STAND, elevPos1.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
				Level5Elevator.handleSelect(p, elevPos1, 3);
				check(Level5.is(p.level()), "Elevator floor 3 should stay in Level 5");
				check(p.blockPosition().distSqr(elevPos1) > 40 * 40, "Elevator floor 3 should teleport to another region");
				Level5Elevator.handleSelect(p, p.blockPosition(), 0);
			});
			server.waitFor(s -> Level3.is(player(s).level()), 100);
		}
	}

	private static void checkOriginalsCardTable(ClientGameTestContext context, TestSingleplayerContext game, long seed) {
		var server = game.getServer();
		int origBaseX = 5 * Level5Plan.CELL;
		int origBaseZ = 5 * Level5Plan.CELL;
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> player(s).teleportTo(level5(s), origBaseX + 6.5, STAND, origBaseZ + 6.5, java.util.Set.of(), 135, 14, true));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(8);
		server.runOnServer(s -> {
			ServerLevel l5 = level5(s);
			ServerPlayer sp = player(s);
			check(l5.getBlockState(new BlockPos(origBaseX + 3, STAND, origBaseZ + 3)).is(Level5Blocks.HOTEL_DINING_TABLE),
					"expected Originals 2x2 card table in Beverly Room (5,5)");
			int chairs = 0;
			for (int lx = 2; lx <= 5; lx++) {
				for (int lz = 2; lz <= 5; lz++) {
					if (l5.getBlockState(new BlockPos(origBaseX + lx, STAND, origBaseZ + lz)).is(Level5Blocks.HOTEL_DINING_CHAIR)) {
						chairs++;
					}
				}
			}
			check(chairs == 8, "expected 8 chairs around Originals card table, got " + chairs);
			Level5Factions.populateNear(l5, seed, sp);
			List<Person> originals = l5.getEntitiesOfClass(Person.class, sp.getBoundingBox().inflate(12),
					p -> p.entityTags().contains(Level5Factions.ORIGINALS_TAG));
			check(originals.size() == 8, "expected all 8 historical Originals seated at the card table, got " + originals.size());
			check(originals.stream().allMatch(p -> p.activity() == Activity.CARDS
					&& l5.getBlockState(p.blockPosition()).is(Level5Blocks.HOTEL_DINING_CHAIR)),
					"every Original should be seated on a chair playing cards");
			sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Level5Items.HOTEL_SILVERWARE, 1));
			Level5Factions.interactOriginalsForTest(l5, sp, originals.getFirst());
			check(sp.getInventory().countItem(Level5Items.HOTEL_SILVERWARE) == 0,
					"Originals trade should consume offered silverware");
			sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Level5Items.HOTEL_SILVERWARE, 1));
			Level5Factions.interactOriginalsForTest(l5, sp, originals.getFirst());
			check(sp.getInventory().countItem(Level5Items.HOTEL_SILVERWARE) == 1,
					"Originals only trade now and then");
			sp.getInventory().clearContent();
		});
		// Step close in survival so the nearest seated players glance sideways while continuing their card game
		server.runOnServer(s -> player(s).teleportTo(level5(s), origBaseX + 5.9, STAND, origBaseZ + 5.9, java.util.Set.of(), 135, 14, true));
		context.waitTicks(12);
		server.runCommand("gamemode spectator @a");
		shoot(context, game, origBaseX + 7.2, STAND + 0.85, origBaseZ + 7.2, 135, 23, "level5_phase4_originals");
		shoot(context, game, origBaseX + 5.85, STAND - 0.10, origBaseZ + 5.85, 135, 14, "level5_originals_cards_closeup");
		server.runOnServer(s -> {
			ServerLevel l5 = level5(s);
			ServerPlayer sp = player(s);
			List<Person> table = l5.getEntitiesOfClass(Person.class, new AABB(new BlockPos(origBaseX + 3, STAND, origBaseZ + 3)).inflate(12),
					p -> p.entityTags().contains(Level5Factions.ORIGINALS_TAG));
			check(!table.isEmpty(), "Originals should still be there before being disturbed");
			Level5Factions.disturbOriginals(l5, sp, table.getFirst());
			check(table.stream().allMatch(Entity::isRemoved), "struck Originals should all leave");
		});
	}

	private static BlockPos findNearestLockedDoor(ServerLevel level, BlockPos center, int radius) {
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-radius, -2, -radius), center.offset(radius, 2, radius))) {
			BlockState s = level.getBlockState(p);
			if (s.getBlock() instanceof Level5RoomDoorBlock
					&& s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
					&& s.getValue(Level5RoomDoorBlock.LOCKED)) {
				return p.immutable();
			}
		}
		return null;
	}

	private static void enterFromLevel4(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runCommand("execute in noclip_backrooms:level_4 run tp @a 3.5 33 3.5");
		game.getConnection().waitForChunksDownload();
		context.waitTicks(15);
		server.runOnServer(s -> check(LevelExits.isOpen("5"), "Level 5 did not open its way in"));
		server.runOnServer(s -> LevelExits.use(player(s), "5"));
		server.waitFor(s -> Level5.is(player(s).level()), 100);
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		game.getConnection().waitForChunksRender();
	}

	private static BlockPos exitPos(long seed, Level5Exit wanted) {
		Level5Plan plan = Level5Plan.of(seed, 0, 0);
		PlacedExit target = plan.exits.stream().filter(pe -> pe.exit() == wanted).findFirst().orElse(null);
		check(target != null, "missing exit " + wanted + " in region 0,0");
		int ci = target.cell() % Level5Plan.N, cj = target.cell() / Level5Plan.N;
		int baseX = ci * Level5Plan.CELL, baseZ = cj * Level5Plan.CELL;
		int ex = switch (target.dir()) {
			case Level5Plan.WEST -> baseX;
			case Level5Plan.EAST -> baseX + Level5Plan.CELL - 1;
			default -> baseX + 3;
		};
		int ez = switch (target.dir()) {
			case Level5Plan.NORTH -> baseZ;
			case Level5Plan.SOUTH -> baseZ + Level5Plan.CELL - 1;
			default -> baseZ + 3;
		};
		return new BlockPos(ex, STAND, ez);
	}

	private static void useExit(ClientGameTestContext context, TestSingleplayerContext game, long seed, Level5Exit wanted) {
		var server = game.getServer();
		Level5Plan plan = Level5Plan.of(seed, 0, 0);
		PlacedExit target = plan.exits.stream().filter(pe -> pe.exit() == wanted).findFirst().orElse(null);
		check(target != null, "missing exit " + wanted + " in region 0,0");
		int ci = target.cell() % Level5Plan.N, cj = target.cell() / Level5Plan.N;
		int sx = ci * Level5Plan.CELL + 3, sz = cj * Level5Plan.CELL + 3;
		BlockPos pos = exitPos(seed, wanted);
		server.runOnServer(s -> player(s).teleportTo(level5(s), sx + 0.5, STAND, sz + 0.5, java.util.Set.of(), 0, 0, true));
		game.getConnection().waitForChunksDownload();
		context.waitTicks(8);
		Direction face = switch (target.dir()) {
			case Level5Plan.NORTH -> Direction.SOUTH;
			case Level5Plan.SOUTH -> Direction.NORTH;
			case Level5Plan.WEST -> Direction.EAST;
			default -> Direction.WEST;
		};
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			var hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
			p.level().getBlockState(pos).useWithoutItem(p.level(), p, hit);
			p.swing(InteractionHand.MAIN_HAND, true);
		});
	}

	private static int[] findOpenView(long seed, ZoneKind zone, boolean litBoilerLamp) {
		Level5Plan plan = Level5Plan.of(seed, 0, 0);
		for (int j = 1; j < Level5Plan.N - 1; j++) {
			for (int i = 1; i < Level5Plan.N - 1; i++) {
				int c = Level5Plan.cell(i, j);
				if (plan.zones[c] != zone) continue;
				int cx = i * Level5Plan.CELL + 3, cz = j * Level5Plan.CELL + 3;
				if (litBoilerLamp && Math.floorMod(Level5Layout.hash(seed, cx, cz, 523), 100) >= 30) continue;
				for (int d = 0; d < 4; d++) {
					if (plan.edge(c, d) == Level5Plan.Edge.OPEN) {
						int yaw = switch (d) {
							case Level5Plan.NORTH -> 180;
							case Level5Plan.EAST -> 270;
							case Level5Plan.SOUTH -> 0;
							default -> 90;
						};
						return new int[] {cx, cz, yaw};
					}
				}
			}
		}
		return null;
	}

	private static int[] findFurnishedRoom(long seed) {
		for (int rz = 0; rz <= 1; rz++) {
			for (int rx = 0; rx <= 1; rx++) {
				Level5Plan plan = Level5Plan.of(seed, rx, rz);
				Level5PoiPlan poiPlan = Level5PoiPlan.of(seed, rx, rz);
				for (int c = 0; c < Level5Plan.N * Level5Plan.N; c++) {
					int ci = rx * Level5Plan.N + c % Level5Plan.N, cj = rz * Level5Plan.N + c / Level5Plan.N;
					if (plan.zones[c] == ZoneKind.GUEST_ROOM && poiPlan.atCellIndex(c) == null
							&& Level5ChunkGenerator.roomStyle(seed, ci, cj) == Level5ChunkGenerator.ROOM_FURNISHED) {
						return new int[] {ci * Level5Plan.CELL + 3, cj * Level5Plan.CELL + 3};
					}
				}
			}
		}
		return null;
	}

	private static int[] findZoneCenter(long seed, ZoneKind zone) {
		Level5Plan plan = Level5Plan.of(seed, 0, 0);
		for (int c = 0; c < Level5Plan.N * Level5Plan.N; c++) {
			if (plan.zones[c] == zone) {
				int ci = c % Level5Plan.N, cj = c / Level5Plan.N;
				return new int[] {ci * Level5Plan.CELL + 3, cj * Level5Plan.CELL + 3};
			}
		}
		return null;
	}

	private static int[] findZoneInNearbyRegions(long seed, ZoneKind wanted) {
		for (int rz = 0; rz <= 1; rz++) {
			for (int rx = 0; rx <= 1; rx++) {
				Level5Plan plan = Level5Plan.of(seed, rx, rz);
				for (int c = 0; c < Level5Plan.N * Level5Plan.N; c++) {
					if (plan.zones[c] == wanted) {
						int ci = c % Level5Plan.N, cj = c / Level5Plan.N;
						return new int[] {
								rx * Level5Plan.SIZE + ci * Level5Plan.CELL + 3,
								rz * Level5Plan.SIZE + cj * Level5Plan.CELL + 3
						};
					}
				}
			}
		}
		return null;
	}

	private static int[] findAnyMainHallLargeRoom(long seed) {
		for (ZoneKind z : new ZoneKind[] {ZoneKind.PALM_COURT, ZoneKind.LIBRARY, ZoneKind.DINING,
				ZoneKind.GRAND_STAIR, ZoneKind.BANQUET, ZoneKind.LOUNGE}) {
			int[] p = findZoneCenter(seed, z);
			if (p != null) {
				// Offset one cell inside 3x3 / 4x4 rooms so view shows interior rather than perimeter door
				return new int[] {p[0] + Level5Plan.CELL, p[1] + Level5Plan.CELL};
			}
		}
		return null;
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game,
			double x, double y, double z, float yaw, float pitch, String name) {
		var server = game.getServer();
		server.runOnServer(s -> player(s).teleportTo(x, y, z));
		server.runCommand("rotate @p " + yaw + " " + pitch);
		game.getConnection().waitForChunksDownload();
		context.waitTicks(12);
		game.getConnection().waitForChunksRender();
		context.takeScreenshot(name);
	}

	private static List<Person> megStaff(MinecraftServer server) {
		return level5(server).getEntitiesOfClass(Person.class, player(server).getBoundingBox().inflate(28),
				// Region 0 only: the next region's outpost can stand within this reach.
				p -> p.getName().getString().startsWith("M.E.G.") && p.getX() >= 0 && p.getX() < Level5Plan.SIZE
						&& p.getZ() >= 0 && p.getZ() < Level5Plan.SIZE);
	}

	private static ServerLevel level5(MinecraftServer server) {
		return Level5.open(server);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}

	/** Several seeds, four regions each: every big piece is whole, doorways stay clear, guest rooms keep their furniture. */
	private static void checkBigFurniture(long worldSeed) {
		Map<Block, Integer> seen = new HashMap<>();
		int guestRooms = 0, noWardrobe = 0, noDesk = 0, floating = 0, shutOff = 0;
		for (long seed : new long[] {worldSeed, 1L, 12345L}) {
			for (int x = 0; x < Level5Plan.SIZE * 2; x++) {
				for (int z = 0; z < Level5Plan.SIZE * 2; z++) {
					Level5Layout.Tile tile = Level5Layout.tile(seed, x, z);
					// the wardrobe asked for at 1,1 marks a tidy guest room (empty and messy ones have none)
					if (tile.zone() == Level5Plan.ZoneKind.GUEST_ROOM && tile.lx() == 1 && tile.lz() == 1
							&& Level5ChunkGenerator.raw(seed, x, STAND, z).is(Level5Blocks.HOTEL_WARDROBE)) {
						guestRooms++;
						if (!Level5ChunkGenerator.blockAt(seed, x, STAND, z).is(Level5Blocks.HOTEL_WARDROBE)) noWardrobe++;
						if (!Level5ChunkGenerator.blockAt(seed, x + 4, STAND, z).is(Level5Blocks.HOTEL_WRITING_DESK)) noDesk++;
					}
					if (tile.lx() == 0 && tile.lz() == 0) shutOff += shutOffByFurniture(seed, x, z);
					for (int y = STAND - 2; y <= STAND + 5; y++) {
						BlockState state = Level5ChunkGenerator.blockAt(seed, x, y, z);
						BlockState before = Level5ChunkGenerator.raw(seed, x, y, z);
						check(state == before || state.isAir() && y == STAND + 1 || before.isAir() || before.getBlock() instanceof Level5BigBlock
										|| before.is(Level5Blocks.HOTEL_DINING_CHAIR),
								"furniture replaced " + before + " at " + x + ", " + y + ", " + z + " seed " + seed);
						if (y == STAND + 1 && (state.is(Level5Blocks.HOTEL_BANKER_LAMP) || state.is(Level5Blocks.HOTEL_SERVICE_BELL)
								|| state.is(Level5Blocks.HOTEL_ROTARY_PHONE))) {
							BlockState under = Level5ChunkGenerator.blockAt(seed, x, STAND, z);
							if (under.isAir() || under.is(Level5Blocks.HOTEL_BRASS_BED)) floating++;
						}
						if (!(state.getBlock() instanceof Level5BigBlock big)) continue;
						String at = state.getBlock() + " at " + x + ", " + y + ", " + z + " seed " + seed;
						check(state.getValue(Level5BigBlock.PART) < big.parts(), "bad part: " + at);
						BlockPos origin = big.origin(new BlockPos(x, y, z), state);
						Direction facing = state.getValue(Level5FacingBlock.FACING);
						for (int part = 0; part < big.parts(); part++) {
							BlockPos p = big.cell(origin, facing, part);
							check(Level5ChunkGenerator.blockAt(seed, p.getX(), p.getY(), p.getZ()) == state.setValue(Level5BigBlock.PART, part),
									"incomplete " + at);
						}
						for (Direction d : Direction.Plane.HORIZONTAL) {
							Level5Layout.Kind kind = Level5Layout.tile(seed, x + d.getStepX(), z + d.getStepZ()).kind();
							check(kind != Level5Layout.Kind.DOOR && kind != Level5Layout.Kind.IRON_DOOR, "blocks a doorway: " + at);
						}
						if (state.getValue(Level5BigBlock.PART) == 0) seen.merge(big, 1, Integer::sum);
					}
				}
			}
		}
		System.out.println("[level5] big furniture " + seen + ", guest rooms " + guestRooms + ", without wardrobe " + noWardrobe + ", without desk " + noDesk + ", floating " + floating + ", ways shut " + shutOff);
		check(seen.size() == 24, "expected all twenty-four big pieces to be generated, got " + seen);
		check(noWardrobe == 0 && noDesk == 0, "tidy guest rooms lost a wardrobe (" + noWardrobe + ") or desk (" + noDesk + ") of " + guestRooms);
		check(floating == 0, "things floating where their table was: " + floating);
		check(shutOff == 0, "furniture cut off ways through: " + shutOff);
	}

	/** Pairs of border tiles of one 7x7 cell that could be walked between before the furniture spread out, and now cannot. */
	private static int shutOffByFurniture(long seed, int cx, int cz) {
		boolean[] before = new boolean[49], after = new boolean[49];
		for (int i = 0; i < 49; i++) {
			before[i] = walkable(Level5ChunkGenerator.raw(seed, cx + i % 7, STAND, cz + i / 7))
					&& walkable(Level5ChunkGenerator.raw(seed, cx + i % 7, STAND + 1, cz + i / 7));
			after[i] = walkable(Level5ChunkGenerator.blockAt(seed, cx + i % 7, STAND, cz + i / 7))
					&& walkable(Level5ChunkGenerator.blockAt(seed, cx + i % 7, STAND + 1, cz + i / 7));
		}
		int lost = 0;
		for (int a = 0; a < 49; a++) {
			if (!border(a) || !before[a]) continue;
			boolean[] was = reach(before, a), is = reach(after, a);
			for (int b = a + 1; b < 49; b++) {
				// only openings on different sides: losing one tile of a wide passage is fine
				if (border(b) && was[b] && after[a] && after[b] && !is[b]) lost++;
			}
		}
		return lost;
	}

	private static boolean walkable(BlockState state) {
		return state.isAir() || state.getBlock() instanceof DoorBlock || state.is(Level5Blocks.HOTEL_BRASS_BED);
	}

	private static boolean border(int i) {
		return i % 7 == 0 || i % 7 == 6 || i / 7 == 0 || i / 7 == 6;
	}

	private static boolean[] reach(boolean[] open, int start) {
		boolean[] seen = new boolean[49];
		java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<>(List.of(start));
		seen[start] = true;
		while (!queue.isEmpty()) {
			int i = queue.pop();
			for (int next : new int[] {i % 7 > 0 ? i - 1 : -1, i % 7 < 6 ? i + 1 : -1, i - 7, i + 7}) {
				if (next >= 0 && next < 49 && open[next] && !seen[next]) {
					seen[next] = true;
					queue.add(next);
				}
			}
		}
		return seen;
	}

	private static List<BlockPos> bedParts(ServerLevel level, BlockPos room) {
		return BlockPos.betweenClosedStream(room.offset(1, 0, 1), room.offset(5, 0, 5))
				.filter(p -> level.getBlockState(p).is(Level5Blocks.HOTEL_BRASS_BED))
				.map(BlockPos::immutable)
				.toList();
	}
}
