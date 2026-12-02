package dev.noclip.backrooms.org.meg;

import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.economy.Wallet;
import dev.noclip.backrooms.core.locker.Lockers;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.quota.Quota;
import dev.noclip.backrooms.core.trade.ShopRole;
import dev.noclip.backrooms.core.trade.Shops;
import dev.noclip.backrooms.core.trade.Treatment;
import dev.noclip.backrooms.core.trip.Extraction;
import dev.noclip.backrooms.core.trip.MissionReportScreen;
import dev.noclip.backrooms.core.trip.Trips;
import dev.noclip.backrooms.level0.Level0;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * M.E.G.'s headquarters in the headquarters dimension (docs/1-遊戲玩法/組織與總部維度.md), in a real game: a call for a
 * pickup is answered only near an outpost's door and lands in the lobby with a report; the door itself takes one in and
 * remembers the level; an unbuilt organisation's door stays shut; its people are at their posts; the building cannot be
 * broken but the open ground and the work area can be built on; the wall and the barrier ring keep everyone in; the
 * locker; every wing is open and the medic serves; a transport pad shows where to set out to and sends people in.
 * Screenshots of the lobby, the building from outside, the grounds and the wall, the wings and B1.
 * Run alone with gradlew runClientGameTest -Plevels=meg
 */
public final class MegClientTest implements FabricClientGameTest {
	private static final int STAND_Y = 33;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			// Not a newcomer: the first trip's cable (core.story.FirstTrip) belongs to the story test.
			server.runOnServer(s -> s.getPlayerList().getPlayers().forEach(p -> { p.setAttached(dev.noclip.backrooms.core.story.FirstTrip.DONE, true); p.setAttached(dev.noclip.backrooms.core.story.Wanderer.LED, true); }));
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runCommand("gamemode survival @a");
			server.runCommand("effect give @a resistance infinite 4 true");
			server.runCommand("effect give @a night_vision infinite 0 true");
			server.runCommand("time set 6000");

			// Into Level 0, settle, call a pickup, and be brought to the institute.
			server.runCommand("execute as @a in noclip_backrooms:level_0 run tp @s 3.5 " + STAND_Y + " 3.5");
			server.waitFor(s -> Level0.is(player(s).level()), 200);
			server.runOnServer(s -> Trips.settle(player(s), LevelData.RespawnData.of(player(s).level().dimension(), player(s).blockPosition(), 0, 0)));
			check(!server.computeOnServer(s -> Trips.extract(player(s))), "a pickup was answered with no outpost near");
			// With an outpost's door a few steps away (as in First Light, EL3A, Gamma, Omega), M.E.G. answers.
			BlockPos doorAt = server.computeOnServer(s -> player(s).blockPosition().east(3));
			server.runOnServer(s -> {
				ServerLevel l0 = player(s).level();
				l0.setBlockAndUpdate(doorAt, dev.noclip.backrooms.headquarters.OutpostDoorBlock.of("meg", false, Direction.Axis.Z));
				l0.setBlockAndUpdate(doorAt.above(), dev.noclip.backrooms.headquarters.OutpostDoorBlock.of("meg", true, Direction.Axis.Z));
			});
			check(server.computeOnServer(s -> Trips.extract(player(s))), "no pickup at an outpost");
			server.runCommand("execute as @a run backrooms extract now");
			server.waitFor(s -> player(s).level().dimension() == Home.HEADQUARTERS, 200);
			context.waitFor(client -> client.gui.screen() instanceof MissionReportScreen, 200);
			context.runOnClient(client -> client.gui.screen().onClose());
			game.getConnection().waitForChunksRender();
			context.waitTicks(40);
			context.takeScreenshot("meg_lobby");

			// The objects stand where the plans put them, and a multi-block one's other blocks know the one that draws it.
			InstituteFurnishing.Place table = InstituteFurnishing.places().stream()
					.filter(p -> p.type().id().equals("inst_interview_table")).findFirst().orElseThrow();
			server.runOnServer(s -> {
				BlockPos master = new BlockPos(table.x(), InstituteLayout.FLOOR + 1, table.z());
				check(level(s).getBlockState(master).is(InstituteProps.block("inst_interview_table")), "no interview table in the receiving room");
				int[] part = InstituteFurnishing.cells(table).get(1);
				BlockPos partPos = new BlockPos(part[0], InstituteLayout.FLOOR + 1 + part[1], part[2]);
				check(level(s).getBlockEntity(partPos) instanceof dev.noclip.backrooms.props.PropBlockEntity be && be.masterPos().equals(master),
						"the table's other half does not know its master");
			});

			// The two-storey hall's high ceiling still lights its floor without help from the sky.
			server.runOnServer(s -> {
				int darkest = 15;
				for (int x = InstituteLayout.ATRIUM_MIN; x <= InstituteLayout.ATRIUM_MAX; x++) {
					for (int z = InstituteLayout.ATRIUM_MAX + 1; z <= 34; z++) {
						if (!InstituteLayout.hall(x, z)) continue;
						BlockPos at = new BlockPos(x, InstituteLayout.FLOOR + 1, z);
						if (level(s).getBlockState(at).isAir()) darkest = Math.min(darkest, level(s).getBrightness(net.minecraft.world.level.LightLayer.BLOCK, at));
					}
				}
				System.out.println("institute hall darkest block light: " + darkest);
				check(darkest >= 8, "the hall is dim at night: " + darkest);
			});

			// Its people, each at their post.
			server.waitFor(s -> people(s) >= 5, 400);
			for (ShopRole role : new ShopRole[] {ShopRole.MASTER, ShopRole.BUYER, ShopRole.SUPPLIER, ShopRole.MEDIC, ShopRole.QUARTERMASTER}) {
				check(server.computeOnServer(s -> count(s, role)) == 1, "not exactly one " + role.id() + " at the institute");
			}
			// And M.E.G.'s own person by the arrival, for joining, the board, the shop and intel (core.org).
			check(Institute.liaisonSpot() != null, "no open floor by the arrival for M.E.G.'s person");
			server.waitFor(s -> !level(s).getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(Institute.liaisonSpot()).inflate(2),
					e -> "meg".equals(dev.noclip.backrooms.core.org.Orgs.orgOf(e))).isEmpty(), 200);

			// The codex (headquarters.Codex): M.E.G. is met first and its wall frames Levels 0 to 20, one frame for each.
			check("meg".equals(dev.noclip.backrooms.headquarters.Codex.order().getFirst()), "M.E.G. is not the first wall");
			java.util.List<String> wallLevels = dev.noclip.backrooms.headquarters.Codex.levels("meg");
			check(wallLevels.contains("0") && wallLevels.contains("1") && !wallLevels.contains("21"), "M.E.G.'s wall frames " + wallLevels);
			MegZone megPlan = new MegZone();
			BlockPos firstFrame = megPlan.codexWall().slot(0);
			server.waitFor(s -> level(s).getBlockEntity(firstFrame) instanceof dev.noclip.backrooms.headquarters.CodexFrameBlockEntity f
					&& "0".equals(f.level()), 300);
			check(server.computeOnServer(s -> level(s).getBlockEntity(megPlan.codexWall().slot(wallLevels.size() - 1))
					instanceof dev.noclip.backrooms.headquarters.CodexFrameBlockEntity f && wallLevels.getLast().equals(f.level())),
					"the wall's last frame is not for " + wallLevels.getLast());
			// A photo from another level is refused; one taken in Level 0 hangs, and comes back when taken down.
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(firstFrame), Direction.SOUTH, firstFrame, false);
				BlockState frameState = level(s).getBlockState(firstFrame);
				for (String taken : new String[] {"1", "0"}) {
					net.minecraft.world.item.ItemStack photo = new net.minecraft.world.item.ItemStack(dev.noclip.backrooms.core.field.FieldKit.PHOTO);
					net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
					tag.putString("level", taken);
					photo.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
					p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, photo);
					frameState.useItemOn(photo, level(s), p, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
					boolean hung = !((dev.noclip.backrooms.headquarters.CodexFrameBlockEntity) level(s).getBlockEntity(firstFrame)).photo().isEmpty();
					check(hung == taken.equals("0"), "a photo from Level " + taken + (hung ? " was hung" : " was not hung") + " in Level 0's frame");
				}
			});
			look(server, firstFrame.getX() + 4.5, firstFrame.getZ() + 4.5, 180);
			context.waitTicks(20);
			context.takeScreenshot("meg_codex_wall");
			// The memorial stands in the receiving room and remembers how someone died.
			BlockPos memorialAt = megPlan.memorial();
			server.waitFor(s -> level(s).getBlockState(memorialAt).is(dev.noclip.backrooms.headquarters.CodexBlocks.MEMORIAL), 300);
			server.runOnServer(s -> {
				dev.noclip.backrooms.headquarters.Memorial.died(player(s), net.minecraft.network.chat.Component.literal("a test"));
				var entry = dev.noclip.backrooms.headquarters.Memorial.of(s, player(s).getUUID());
				check(entry != null && entry.deaths() == 1 && entry.death().isPresent() && entry.deepest() >= 1, "the memorial did not remember: " + entry);
				level(s).getBlockState(memorialAt).useWithoutItem(level(s), player(s), new BlockHitResult(Vec3.atCenterOf(memorialAt), Direction.EAST, memorialAt, false));
			});

			// Every wing stands open from the start, and the medic serves.
			for (InstituteLayout.Door d : InstituteLayout.doors()) check(open(server, d), "a blast door is shut: " + d);
			InstituteLayout.Spot medic = InstituteLayout.spot('n');
			server.runOnServer(s -> Wallet.set(player(s), 1000));
			stand(server, medic.x(), medic.z() - 2);
			check(server.computeOnServer(s -> Shops.trade(player(s), ShopRole.MEDIC, 0, 1)) == Shops.Outcome.DONE, "the medic does not serve");
			server.runOnServer(s -> player(s).setHealth(4.0F));
			check(server.computeOnServer(s -> Treatment.treat(player(s))), "no treatment");
			check(server.computeOnServer(s -> player(s).getHealth() == player(s).getMaxHealth()), "the treatment did not heal");

			// The building cannot be broken; its work area can be built in.
			InstituteLayout.Spot a = InstituteLayout.spot('a');
			BlockPos lobbyFloor = new BlockPos(a.x(), InstituteLayout.FLOOR, a.z());
			stand(server, a.x(), a.z());
			check(!server.computeOnServer(s -> player(s).gameMode.destroyBlock(lobbyFloor.east())), "the lobby floor broke");
			check(server.computeOnServer(s -> level(s).getBlockState(lobbyFloor.east()).is(MegBlocks.INSTITUTE_FLOOR)), "the lobby floor is gone");
			BlockPos work = new BlockPos(-36, InstituteLayout.FLOOR + 1, -25);
			check(InstituteLayout.workArea(work.getX(), work.getY(), work.getZ()), "the test's work spot is not in a work area");
			server.runOnServer(s -> level(s).setBlockAndUpdate(work, Blocks.CHEST.defaultBlockState()));
			stand(server, work.getX(), work.getZ() + 2);
			check(server.computeOnServer(s -> player(s).gameMode.destroyBlock(work)), "a chest in the work area could not be broken");
			// Out on the open ground (where the research grounds stood) anyone may build; the building is M.E.G.'s.
			check(!server.computeOnServer(s -> dev.noclip.backrooms.headquarters.Headquarters.fixed(new BlockPos(-100, InstituteLayout.FLOOR + 1, -60))), "the open ground is M.E.G.'s");
			check(server.computeOnServer(s -> dev.noclip.backrooms.headquarters.Headquarters.fixed(lobbyFloor)), "the lobby floor is not M.E.G.'s");

			// The locker keeps things for its owner.
			stand(server, a.x(), a.z());
			server.runOnServer(s -> Lockers.open(player(s)));
			context.waitFor(client -> client.gui.screen() instanceof ContainerScreen, 100);
			context.takeScreenshot("meg_locker");
			context.runOnClient(client -> client.gui.screen().onClose());

			// A transport pad shows where to set out to, and sends the player into a new stretch of the level they came from.
			InstituteLayout.Spot lobbyPad = InstituteLayout.lobbyPads().getFirst();
			BlockPos lobbyPadPos = new BlockPos(lobbyPad.x(), InstituteLayout.FLOOR + 1, lobbyPad.z());
			check(server.computeOnServer(s -> level(s).getBlockState(lobbyPadPos).is(MegBlocks.TRANSPORT_PAD)), "no lobby pad block");
			stand(server, lobbyPad.x(), lobbyPad.z() + 2);
			server.runOnServer(s -> level(s).getBlockState(lobbyPadPos).useWithoutItem(level(s), player(s),
					new BlockHitResult(Vec3.atCenterOf(lobbyPadPos), Direction.UP, lobbyPadPos, false)));
			context.waitFor(client -> client.gui.screen() instanceof dev.noclip.backrooms.headquarters.DepartureScreen, 100);
			context.takeScreenshot("meg_departure");
			context.runOnClient(client -> client.gui.screen().onClose());
			check("0".equals(server.computeOnServer(s -> dev.noclip.backrooms.headquarters.Departure.home(player(s)))), "setting out does not go back to Level 0, where the door was");
			check(!server.computeOnServer(s -> dev.noclip.backrooms.headquarters.Departure.go(player(s), "1", "")), "set out to a level the player did not come from");
			check(server.computeOnServer(s -> dev.noclip.backrooms.headquarters.Departure.go(player(s), "0", "")), "the pad would not send the player in");
			server.waitFor(s -> Level0.is(player(s).level()), 200);
			// Through an outpost's door: it takes the player to M.E.G.'s lobby and remembers where they came from.
			server.runOnServer(s -> {
				ServerLevel l0 = player(s).level();
				BlockPos at = player(s).blockPosition().east(2);
				l0.setBlockAndUpdate(at, dev.noclip.backrooms.headquarters.OutpostDoorBlock.of("meg", false, Direction.Axis.Z));
				l0.setBlockAndUpdate(at.above(), dev.noclip.backrooms.headquarters.OutpostDoorBlock.of("meg", true, Direction.Axis.Z));
				// An organisation with no headquarters (the Black Knights, nobody joins them) keeps its door shut.
				BlockPos shut = at.north(2);
				l0.setBlockAndUpdate(shut, dev.noclip.backrooms.headquarters.OutpostDoorBlock.of("black_knights", false, Direction.Axis.Z));
				l0.getBlockState(shut).useWithoutItem(l0, player(s), new BlockHitResult(Vec3.atCenterOf(shut), Direction.EAST, shut, false));
				check(Level0.is(player(s).level()), "an unbuilt headquarters' door let the player through");
				l0.getBlockState(at.above()).useWithoutItem(l0, player(s), new BlockHitResult(Vec3.atCenterOf(at.above()), Direction.EAST, at.above(), false));
			});
			server.waitFor(s -> player(s).level().dimension() == Home.HEADQUARTERS, 200);
			context.waitFor(client -> client.gui.screen() instanceof MissionReportScreen, 200);
			context.runOnClient(client -> client.gui.screen().onClose());
			check(server.computeOnServer(s -> player(s).position().distanceTo(Institute.arrival()) < 3), "the door did not lead to the lobby");
			check("0".equals(server.computeOnServer(s -> player(s).getAttached(dev.noclip.backrooms.headquarters.Headquarters.CAME_FROM))), "the door did not remember the level");

			// The quarantine wall: whoever gets past it is walked back in.
			server.runCommand("gamemode spectator @a");
			server.runCommand("execute as @a in noclip_backrooms:headquarters run tp @s 0.5 80 160.5 0 -5");
			game.getConnection().waitForChunksRender();
			context.waitTicks(60);
			context.takeScreenshot("meg_wall");
			server.runCommand("gamemode survival @a");
			server.runCommand("execute as @a in noclip_backrooms:headquarters run tp @s 0.5 70 230.5");
			server.waitFor(s -> player(s).position().distanceTo(Institute.arrival()) < 3, 100);
			// Past the wall a ring of barrier blocks stands to the top of the world, then nothing.
			server.runOnServer(s -> {
				int r = MegGrounds.WALL_OUT + 1;
				check(level(s).getBlockState(new BlockPos(0, 200, r + 1)).is(Blocks.BARRIER), "no barrier ring past the wall");
				check(level(s).getBlockState(new BlockPos(0, InstituteLayout.FLOOR, r + 5)).isAir(), "something past the barrier ring");
			});

			// The building from its forecourt, and the grounds.
			server.runCommand("gamemode spectator @a");
			shoot(context, server, game, "meg_institute_outside", 0.5, 67, 70.5, 180, -12);
			shoot(context, server, game, "meg_grounds", 75.5, 125, 125.5, 145, 28);
			// Inside: the atrium with the specimen chamber, the balconies, the receiving room, the containment cells.
			shoot(context, server, game, "meg_atrium", 0.5, InstituteLayout.FLOOR + 1, 21.5, 180, -28);
			shoot(context, server, game, "meg_hall", -0.5, InstituteLayout.FLOOR + 1, 32.5, 180, -12);
			shoot(context, server, game, "meg_entrance_up", -6.5, InstituteLayout.FLOOR + 1, 33.5, 210, -30);
			shoot(context, server, game, "meg_entrance_back", 0.5, InstituteLayout.FLOOR + 1, 22.5, 0, -22);
			shoot(context, server, game, "meg_hall_side", 10.5, InstituteLayout.FLOOR + 1, 21.5, 115, -15);
			shoot(context, server, game, "meg_wing_quarters", -27.5, InstituteLayout.FLOOR + 1, 0.5, 90, 0);
			shoot(context, server, game, "meg_wing_east", 26.5, InstituteLayout.FLOOR + 1, 0.5, -90, 0);
			shoot(context, server, game, "meg_wing_armoury", 27.5, InstituteLayout.FLOOR + 1, -6.5, -140, 5);
			shoot(context, server, game, "meg_wing_signs", 14.5, InstituteLayout.FLOOR + 1, 0.5, -90, -8);
			shoot(context, server, game, "meg_room_armoury", 26.5, InstituteLayout.FLOOR + 2, -12.5, -115, 15);
			shoot(context, server, game, "meg_room_medical", 26.5, InstituteLayout.FLOOR + 2, 9.5, -40, 12);
			shoot(context, server, game, "meg_room_lounge", 12.5, InstituteLayout.FLOOR + 1, 33.5, -135, 8);
			shoot(context, server, game, "meg_room_dorm", -44.5, InstituteLayout.FLOOR + 1, -3.5, 180, 15);
			shoot(context, server, game, "meg_room_ops", -23.5, InstituteLayout.FLOOR + 2, -33.5, -65, 15);
			shoot(context, server, game, "meg_room_cells", -14.5, InstituteLayout.B1_FLOOR + 2, 3.5, -20, 12);
			shoot(context, server, game, "meg_south_office", -31.5, InstituteLayout.F2_FLOOR + 2, 19.5, -20, 18);
			shoot(context, server, game, "meg_south_samples", -31.5, InstituteLayout.F3_FLOOR + 2, 4.5, 0, 18);
			shoot(context, server, game, "meg_gallery_north", -22.5, InstituteLayout.F2_FLOOR + 2, -15.5, -125, 14);
			shoot(context, server, game, "meg_gallery_side", -17.5, InstituteLayout.F3_FLOOR + 2, -23.5, 0, 14);
			shoot(context, server, game, "meg_gallery_south", -22.5, InstituteLayout.F3_FLOOR + 2, 22.5, -115, 14);
			shoot(context, server, game, "meg_balcony", -19.5, InstituteLayout.F2_FLOOR + 1, 19.5, 225, 8);
			shoot(context, server, game, "meg_atrium_top", 9.5, InstituteLayout.F3_FLOOR + 1, 9.5, 135, 35);
			shoot(context, server, game, "meg_receiving", -28.5, InstituteLayout.FLOOR + 1, 31.5, 135, 5);
			shoot(context, server, game, "meg_cells", 0.5, InstituteLayout.B1_FLOOR + 1, 2.5, 0, 5);
			shoot(context, server, game, "meg_gate", 1.5, InstituteLayout.B1_FLOOR + 2, -10.5, 180, 5);
			shoot(context, server, game, "meg_observation", -46.5, InstituteLayout.FLOOR + 1, 23.5, -100, 5);
			shoot(context, server, game, "meg_lockers", -44.5, InstituteLayout.FLOOR + 1, 6.5, -75, 5);
			shoot(context, server, game, "meg_operations", 8.5, InstituteLayout.FLOOR + 1, -30.5, 140, 5);
			shoot(context, server, game, "meg_labs", -42.5, InstituteLayout.F2_FLOOR + 1, -8.5, 180, 0);
			shoot(context, server, game, "meg_tanks", -36.5, InstituteLayout.F3_FLOOR + 1, 4.5, 20, 0);
			server.runCommand("gamemode survival @a");

			// Staircases meet every upper landing cleanly (no full-block 1m bump at top step).
			server.runOnServer(s -> {
				ServerLevel fr = level(s);
				for (InstituteLayout.Flight f : InstituteLayout.flights()) {
					for (int x = f.minX(); x <= f.maxX(); x++) {
						for (int z = f.minZ(); z <= f.maxZ(); z++) {
							int surface = f.low() + 1 + f.step(x, z);
							BlockState st = fr.getBlockState(new BlockPos(x, surface, z));
							check(st.getBlock() instanceof net.minecraft.world.level.block.StairBlock,
									"institute stair at (" + x + "," + surface + "," + z + ") is not StairBlock: " + st);
							if (surface == f.high()) {
								BlockPos landingHead = new BlockPos(x + f.dx(), f.high() + 1, z + f.dz());
								check(fr.getBlockState(landingHead).getCollisionShape(fr, landingHead).isEmpty(),
										"upper landing blocked at " + landingHead);
							}
						}
					}
				}
			});

			InstituteLayout.Spot quartermaster = InstituteLayout.spot('q');
			look(server, quartermaster.x() + 0.5, quartermaster.z() + 8.5, 180);
			context.waitTicks(20);
			context.takeScreenshot("meg_armoury");

			// B1: the pads send people in.
			InstituteLayout.Spot pad = InstituteLayout.pads().getFirst();
			server.runCommand("execute as @a in noclip_backrooms:headquarters run tp @s 1.5 %d -11.5 0 12".formatted(InstituteLayout.B1_FLOOR + 1));
			game.getConnection().waitForChunksRender();
			context.waitTicks(20);
			context.takeScreenshot("meg_b1");

			// The deep area is dim but never dark enough at eye height to hurry the Wretch rejection, and the wings' staff is at work.
			server.runOnServer(s -> {
				// B1 (plan 1) and the operations room on the ground floor (plan 2).
				for (int floor = 1; floor <= 2; floor++) {
					int darkest = 15, brightest = 0;
					for (int x = InstituteLayout.MIN_X; x <= InstituteLayout.MAX_X; x++) {
						for (int z = InstituteLayout.MIN_Z; z <= InstituteLayout.MAX_Z; z++) {
							char ch = InstituteLayout.plan(floor, x, z);
							BlockPos at = new BlockPos(x, InstituteLayout.floorY(floor) + 2, z);
							if (!InstituteLayout.deep(floor, x, z) || ch == ';' || !InstituteLayout.open(ch) || !level(s).isLoaded(at)
									|| !level(s).getBlockState(at).isAir()) continue;
							int light = level(s).getBrightness(net.minecraft.world.level.LightLayer.BLOCK, at);
							darkest = Math.min(darkest, light);
							brightest = Math.max(brightest, light);
						}
					}
					System.out.println("institute deep floor " + floor + " block light at the eyes: " + darkest + ".." + brightest);
					check(darkest >= 4, "the deep area is dark enough to hurry the rejection: " + darkest);
				}
			});
			server.runCommand("effect clear @a night_vision");
			shoot(context, server, game, "meg_deep_dark", 1.5, InstituteLayout.B1_FLOOR + 2, -8.5, 180, 0);
			server.runCommand("effect give @a night_vision infinite 0 true");
			shoot(context, server, game, "meg_b1_west", -20.5, InstituteLayout.B1_FLOOR + 3, -32.5, -35, 18);
			shoot(context, server, game, "meg_b1_south", 19.5, InstituteLayout.B1_FLOOR + 3, 3.5, 125, 16);
			shoot(context, server, game, "meg_workers", -12.5, InstituteLayout.FLOOR + 2, -26.5, 130, 18);
			// A person's name shows through glass, not through a wall. Tried high above the building, where nothing is in the way.
			server.runCommand("gamemode spectator @a");
			server.runCommand("execute as @a in noclip_backrooms:headquarters run tp @s 0.5 150 4.5 180 0");
			int named = server.computeOnServer(s -> {
				var mob = dev.noclip.backrooms.core.people.People.type("colonist").create(level(s), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				mob.snapTo(0.5, 150, 0.5, 0, 0);
				mob.setNoAi(true);
				mob.setCustomName(net.minecraft.network.chat.Component.literal("name check"));
				mob.setCustomNameVisible(true);
				level(s).addFreshEntity(mob);
				return mob.getId();
			});
			for (String between : new String[] {"air", "stone", "glass"}) {
				server.runCommand("execute in noclip_backrooms:headquarters run fill -1 149 2 1 153 2 " + between);
				context.waitTicks(20);
				boolean shown = context.computeOnClient(client -> client.getEntityRenderDispatcher()
						.extractEntity(client.level.getEntity(named), 1.0F).nameTag != null);
				check(shown != between.equals("stone"), "name tag shown with " + between + " in the way: " + shown);
			}
			server.runCommand("execute in noclip_backrooms:headquarters run fill -1 149 2 1 153 2 air");
			server.runOnServer(s -> level(s).getEntity(named).discard());
			server.runCommand("gamemode survival @a");
			shoot(context, server, game, "meg_pad", -5.5, InstituteLayout.FLOOR + 3, 16.5, 40, 35);
			check(server.computeOnServer(s -> level(s).getEntitiesOfClass(Person.class,
					new net.minecraft.world.phys.AABB(-48, 54, -36, 48, 76, 36), p -> p.entityTags().stream().anyMatch(t -> t.startsWith(Institute.TAG + "_worker_")))
					.size()) >= 5, "the wings' staff is not at work");
			context.waitTicks(100);
			for (int i = 0; i < InstituteLayout.WORKERS.size(); i++) {
				String tag = Institute.TAG + "_worker_" + i;
				check(server.computeOnServer(s -> level(s).getEntitiesOfClass(Person.class,
						new net.minecraft.world.phys.AABB(-48, 54, -36, 48, 76, 36), p -> p.entityTags().contains(tag)).size()) <= 1, "a worker came twice: " + tag);
			}

			// From a pad, M.E.G. sends people in without the commander.
			server.runCommand("execute as @a in noclip_backrooms:headquarters run tp @s %.1f %d %.1f".formatted(pad.x() + 0.5, InstituteLayout.B1_FLOOR + 1, pad.z() + 0.5));
			context.waitTicks(5);
			check(server.computeOnServer(s -> dev.noclip.backrooms.headquarters.Departure.go(player(s), "0", "")), "the B1 pad would not send the player in");
			server.waitFor(s -> Level0.is(player(s).level()), 200);
			check(!server.computeOnServer(s -> Extraction.running(player(s))), "a pickup is still running");

		}
	}

	/** A spectator's picture from a place, looking a way. */
	private static void shoot(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext game, String name,
			double x, double y, double z, float yaw, float pitch) {
		server.runCommand("execute as @a in noclip_backrooms:headquarters run tp @s %.1f %.1f %.1f %.1f %.1f".formatted(x, y, z, yaw, pitch));
		game.getConnection().waitForChunksRender();
		context.runOnClient(client -> { if (!client.gui.hud.isHidden()) client.gui.hud.toggle(); });
		context.waitTicks(30);
		context.takeScreenshot(name);
		context.runOnClient(client -> { if (client.gui.hud.isHidden()) client.gui.hud.toggle(); });
	}

	private static boolean open(TestServerContext server, InstituteLayout.Door door) {
		return server.computeOnServer(s -> {
			BlockState state = level(s).getBlockState(new BlockPos(door.x(), door.y(), door.z()));
			BlockState lamp = level(s).getBlockState(new BlockPos(door.x(), door.y() + 2, door.z()));
			return state.getValue(BlastDoorBlock.OPEN) && lamp.getValue(DoorLampBlock.UNLOCKED);
		});
	}

	private static InstituteLayout.Door door(int requires) {
		return InstituteLayout.doors().stream().filter(d -> d.requires() == requires).findFirst().orElseThrow();
	}

	private static void stand(TestServerContext server, int x, int z) {
		stand(server, x, z, InstituteLayout.FLOOR + 1);
	}

	private static void stand(TestServerContext server, int x, int z, int y) {
		server.runCommand("execute as @a in noclip_backrooms:headquarters run tp @s %.1f %d %.1f".formatted(x + 0.5, y, z + 0.5));
		try {
			server.waitFor(s -> player(s).blockPosition().getX() == x && player(s).blockPosition().getZ() == z, 40);
		} catch (AssertionError e) {
			throw new AssertionError("could not stand at " + x + ", " + y + ", " + z + ": the player is at "
					+ server.computeOnServer(s -> player(s).blockPosition() + " in " + player(s).level().dimension().identifier()));
		}
	}

	private static void look(TestServerContext server, double x, double z, float yaw) {
		server.runCommand("execute as @a in noclip_backrooms:headquarters run tp @s %.1f %d %.1f %.1f 10".formatted(x, InstituteLayout.FLOOR + 1, z, yaw));
	}

	private static int people(MinecraftServer server) {
		ServerLevel level = level(server);
		return level.getEntitiesOfClass(Person.class, new net.minecraft.world.phys.AABB(-40, 40, -30, 40, 80, 30),
				p -> p.entityTags().contains(Institute.TAG)).size();
	}

	private static int count(MinecraftServer server, ShopRole role) {
		return level(server).getEntitiesOfClass(Person.class, new net.minecraft.world.phys.AABB(-40, 40, -30, 40, 80, 30),
				p -> p.entityTags().contains(role.tag())).size();
	}

	private static ServerLevel level(MinecraftServer server) {
		return server.getLevel(Home.HEADQUARTERS);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
