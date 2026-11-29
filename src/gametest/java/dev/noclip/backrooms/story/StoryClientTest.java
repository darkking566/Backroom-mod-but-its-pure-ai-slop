package dev.noclip.backrooms.story;

import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.ending.Endings;
import dev.noclip.backrooms.core.story.FirstTrip;
import dev.noclip.backrooms.core.story.MissionBoardScreen;
import dev.noclip.backrooms.core.story.MissionClient;
import dev.noclip.backrooms.core.story.Missions;
import dev.noclip.backrooms.core.story.StoryBlocks;
import dev.noclip.backrooms.frontrooms.FrontroomsTown;
import dev.noclip.backrooms.frontrooms.InstituteLayout;
import dev.noclip.backrooms.frontrooms.Nights398;
import dev.noclip.backrooms.frontrooms.TownLife;
import dev.noclip.backrooms.level0.Level0;
import dev.noclip.backrooms.level0.Level0Guide;
import dev.noclip.backrooms.level0.Level0Space;
import dev.noclip.backrooms.level1.Level1;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * The story (docs/1-遊戲玩法/README.md, "M.E.G. 任務主線"). First trip: a newcomer falls into Level 0, finds a
 * cable from where they landed to a glowing door 120 to 150 blocks away, writing on the walls beside it and what the
 * researchers left; every other way out says there is nothing there; the door takes them to the institute; after that,
 * Level 0's exits open as they do for everyone, and falling in again lays no cable. Run alone with
 * gradlew runClientGameTest -Plevels=story
 */
public final class StoryClientTest implements FabricClientGameTest {
	private static final int STAND_Y = 33;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runCommand("gamemode survival @a");
			server.runCommand("time set noon");
			check(!server.computeOnServer(s -> FirstTrip.done(player(s))), "a new player counts as having been to the institute");

			// Falling in for the first time: a cable from the landing.
			server.runOnServer(s -> LevelExits.fallInto(player(s), "0"));
			server.waitFor(s -> Level0.is(player(s).level()) && player(s).hasAttached(FirstTrip.DOOR), 600);
			Vec3 landing = server.computeOnServer(s -> player(s).position());
			BlockPos door = server.computeOnServer(s -> player(s).getAttached(FirstTrip.DOOR));
			double away = Math.hypot(Level0Space.nearest(door.getX() - landing.x), Level0Space.nearest(door.getZ() - landing.z));
			check(away >= 115 && away <= 155, String.format(Locale.ROOT, "the door is %.0f blocks from the landing", away));
			check(server.computeOnServer(s -> level0(s).getBlockState(door).is(StoryBlocks.GUIDE_DOOR)
					&& level0(s).getBlockState(door.above()).is(StoryBlocks.GUIDE_DOOR)), "no door where the cable ends");
			int cable = server.computeOnServer(s -> count(level0(s), BlockPos.containing(landing), 6));
			check(cable > 0, "no cable by the landing");
			Level0Guide.Laid laid = Level0Guide.last();
			check(laid.cable() >= 120 && laid.writing() >= 8 && laid.relics() == 5, "the cable laid: " + laid);
			check(server.computeOnServer(s -> FirstTrip.following(player(s))), "the newcomer is not following the cable");

			game.getConnection().waitForChunksRender();
			context.waitTicks(20);
			context.takeScreenshot("story_first_trip_landing");

			// Every other way out: nothing on the other side.
			server.runOnServer(s -> LevelExits.use(player(s), "1"));
			context.waitTicks(40);
			check(server.computeOnServer(s -> Level0.is(player(s).level())), "an exit opened on the first trip");

			// The writing nearest the landing, read from in front of it.
			Vec3[] words = server.computeOnServer(s -> nearestWriting(level0(s), landing));
			check(words != null, "no writing near the landing");
			// tp's "facing" aims from the feet; turn by hand so the eyes look level at the wall.
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0 run tp @s %.2f %d %.2f %.1f 0",
					words[1].x, STAND_Y, words[1].z, yaw(words[1], words[0])));
			game.getConnection().waitForChunksRender();
			context.waitTicks(20);
			context.takeScreenshot("story_first_trip_writing");

			// The glowing door, from down the corridor; then through it.
			BlockPos front = server.computeOnServer(s -> inFront(level0(s), door));
			Vec3 corridor = server.computeOnServer(s -> backFrom(level0(s), door, front, 7));
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0 run tp @s %.2f %d %.2f %.1f -5",
					corridor.x, STAND_Y, corridor.z, yaw(corridor, Vec3.atCenterOf(door))));
			game.getConnection().waitForChunksRender();
			context.waitTicks(20);
			context.takeScreenshot("story_first_trip_door");
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0 run tp @s %.1f %d %.1f %.1f 5",
					front.getX() + 0.5, STAND_Y, front.getZ() + 0.5, yaw(Vec3.atCenterOf(front), Vec3.atCenterOf(door))));
			context.waitTicks(10);
			context.takeScreenshot("story_first_trip_door_close");
			String aim = context.computeOnClient(client -> client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
					? client.level.getBlockState(hit.getBlockPos()) + " at " + hit.getBlockPos() : String.valueOf(client.hitResult));
			check(aim.contains("guide_door"), "the crosshair is not on the door: " + aim);
			context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
			server.waitFor(s -> player(s).level().dimension() == Home.FRONTROOMS, 400);
			check(server.computeOnServer(s -> FirstTrip.done(player(s)) && !player(s).hasAttached(FirstTrip.DOOR)),
					"through the door, the player still counts as on their first trip");
			// The briefing (frontrooms.Briefing, 2026-11-29): the door's light, then the player wakes standing in front of
			// the commander, who talks while the camera stays on him; when he is done, the first job is given, not chosen.
			check(server.computeOnServer(s -> !Missions.isBriefed(s)), "mission was already briefed before the commander spoke");
			server.waitFor(s -> player(s).level().dimension() == Home.FRONTROOMS
					&& player(s).position().distanceTo(dev.noclip.backrooms.frontrooms.Briefing.stand()) < 1.5, 200);
			context.waitFor(client -> dev.noclip.backrooms.frontrooms.BriefingClient.talking(), 600);
			// The commander glows while the team is unbriefed (Missions.tickHomeGuidance runs now and then, and the people
			// are put back at their posts as the institute loads).
			server.waitFor(s -> !s.getLevel(Home.FRONTROOMS).getEntitiesOfClass(
					dev.noclip.backrooms.core.people.Person.class, player(s).getBoundingBox().inflate(24),
					p -> p.entityTags().contains(dev.noclip.backrooms.core.trade.ShopRole.MASTER.tag())
							&& p.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING)).isEmpty(), 200);
			context.waitTicks(40);
			context.takeScreenshot("story_briefing");
			check(context.computeOnClient(client -> dev.noclip.backrooms.frontrooms.BriefingClient.isLocked()), "the player can move during the briefing");
			// Hurry through his lines (space finishes a line, then goes on).
			for (int i = 0; i < dev.noclip.backrooms.frontrooms.Briefing.LINES * 2 + 6
					&& context.computeOnClient(client -> dev.noclip.backrooms.frontrooms.BriefingClient.talking()); i++) {
				context.getInput().pressKey(GLFW.GLFW_KEY_SPACE);
				context.waitTicks(6);
			}
			context.waitFor(client -> MissionClient.state().hasExploration(), 200);
			check(server.computeOnServer(s -> Missions.isBriefed(s)), "after the briefing the team is not briefed");
			check(server.computeOnServer(s -> player(s).getInventory().contains(new net.minecraft.world.item.ItemStack(dev.noclip.backrooms.core.field.FieldKit.CAMERA))),
					"the first job (a Level 0 survey) did not issue a Polaroid camera");
			context.waitFor(client -> client.gui.screen() instanceof MissionBoardScreen, 100);
			context.waitTicks(8);
			context.takeScreenshot("story_mission_board");
			check(context.computeOnClient(client -> "mission.noclip_backrooms.chain.seek_truth".equals(MissionClient.state().expTitleKey())),
					"the first assignment is not 'Seeking the Truth'");
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitFor(client -> client.gui.screen() == null, 60);

			// The first assignment can be done in Level 0: reading a note left behind there ticks its objective.
			server.runCommand("execute as @a in noclip_backrooms:level_0 run tp @s 3.5 " + STAND_Y + " 3.5");
			server.waitFor(s -> Level0.is(player(s).level()), 200);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				BlockPos at = p.blockPosition().north(2);
				level0(s).setBlockAndUpdate(at, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(dev.noclip.backrooms.BackroomsMod.id("field_note")).defaultBlockState());
				net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(p, level0(s), net.minecraft.world.InteractionHand.MAIN_HAND,
						new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), net.minecraft.core.Direction.SOUTH, at, false));
			});
			context.waitFor(client -> MissionClient.state().expObjectives().stream().anyMatch(o -> o.labelKey().endsWith("read_note_l0") && o.done()), 100);
			// The hint to the manila room points the same way from a spot and from its copy one Stage over (Level 0 has no
			// edges: before, the arrow turned round after the player was carried across one).
			check(server.computeOnServer(s -> {
				int px = player(s).getBlockX(), pz = player(s).getBlockZ(), period = dev.noclip.backrooms.level0.Level0Space.PERIOD;
				int[] a = dev.noclip.backrooms.level0.Level0MissionHelper.findNearestFeature(level0(s), px, pz, "manila_room");
				int[] b = dev.noclip.backrooms.level0.Level0MissionHelper.findNearestFeature(level0(s), px + period, pz, "manila_room");
				int[] c = dev.noclip.backrooms.level0.Level0MissionHelper.findNearestFeature(level0(s), px - period + 7, pz + period, "manila_room");
				// The same room (its copies are a whole Stage apart), and never further than the shortest way round.
				return a != null && b != null && c != null
						&& Math.floorMod(b[0] - a[0], period) == 0 && Math.floorMod(b[1] - a[1], period) == 0
						&& Math.floorMod(c[0] - a[0], period) == 0 && Math.floorMod(c[1] - a[1], period) == 0
						&& Math.hypot(a[0] - px, a[1] - pz) <= period * 0.75 && Math.hypot(b[0] - px - period, b[1] - pz) <= period * 0.75;
			}), "the hint to the manila room changes across Level 0's edge");
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:frontrooms run tp @s %.1f %d %.1f 180 5",
					dev.noclip.backrooms.frontrooms.Briefing.stand().x, (int) dev.noclip.backrooms.frontrooms.Briefing.stand().y, dev.noclip.backrooms.frontrooms.Briefing.stand().z));
			server.waitFor(s -> player(s).level().dimension() == Home.FRONTROOMS, 200);
			// That was a trip: its report comes up; close it before the next talk (talks wait while a screen is open).
			context.waitFor(client -> client.gui.screen() instanceof dev.noclip.backrooms.core.trip.MissionReportScreen, 200);
			context.runOnClient(client -> client.gui.screen().onClose());
			context.waitFor(client -> client.gui.screen() == null, 60);

			// Bringing an assignment home (MissionChain): everyone is paid, the commander's words show over his head and
			// in the chat, then the next assignment is given and the board opens for everyone.
			long paidBefore = server.computeOnServer(s -> dev.noclip.backrooms.core.economy.Wallet.of(player(s)));
			server.runCommand("execute as @a run backrooms mission complete");
			server.waitFor(s -> !s.getLevel(Home.FRONTROOMS).getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class,
					player(s).getBoundingBox().inflate(48)).isEmpty(), 200);
			context.waitTicks(10);
			context.takeScreenshot("story_commander_says");
			check(server.computeOnServer(s -> dev.noclip.backrooms.core.economy.Wallet.of(player(s))) == paidBefore,
					"the commander paid money for an assignment (he gives experience only)");
			// After the first one, M.E.G.'s exchanger walks up and introduces the common currency; then the quota starts.
			context.waitFor(client -> dev.noclip.backrooms.frontrooms.BriefingClient.talking(), 1600);
			context.waitTicks(80);
			context.takeScreenshot("story_exchanger");
			check(server.computeOnServer(s -> !dev.noclip.backrooms.core.quota.Quota.data(s).active()), "the quota started before the exchanger spoke");
			for (int i = 0; i < dev.noclip.backrooms.frontrooms.Briefing.EXCHANGER_LINES * 2 + 6
					&& context.computeOnClient(client -> dev.noclip.backrooms.frontrooms.BriefingClient.talking()); i++) {
				context.getInput().pressKey(GLFW.GLFW_KEY_SPACE);
				context.waitTicks(6);
			}
			server.waitFor(s -> dev.noclip.backrooms.core.quota.Quota.data(s).active(), 200);
			check(server.computeOnServer(s -> dev.noclip.backrooms.core.quota.Quota.data(s).required()) == dev.noclip.backrooms.core.quota.QuotaMath.FIRST_QUOTA,
					"the first quota is not 10 coins");
			context.waitFor(client -> "mission.noclip_backrooms.chain.echoes".equals(MissionClient.state().expTitleKey()), 1600);
			context.waitFor(client -> client.gui.screen() instanceof MissionBoardScreen, 200);
			context.waitTicks(8);
			context.takeScreenshot("story_second_assignment");
			check(server.computeOnServer(s -> s.getLevel(Home.FRONTROOMS).getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class,
					player(s).getBoundingBox().inflate(48)).isEmpty()), "the commander's words stayed up after he finished");
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitFor(client -> client.gui.screen() == null, 60);
			context.runOnClient(client -> dev.noclip.backrooms.core.rpg.InventoryStatsPanel.selectTab(2));
			context.getInput().pressKey(GLFW.GLFW_KEY_E);
			context.waitFor(client -> client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen, 100);
			context.waitTicks(6);
			context.takeScreenshot("story_inventory_mission");
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitFor(client -> client.gui.screen() == null, 60);
			context.waitTicks(10);
			context.takeScreenshot("story_mission_hud");

			// The containment cells follow the assignments (MissionChain.specimens): bring three more home (four in all,
			// up to Level 1's first) and B1's first cell holds a smiler.
			for (int i = 0; i < 3; i++) {
				int done = server.computeOnServer(s -> Missions.completedCount(s));
				server.runCommand("execute as @a run backrooms mission complete");
				server.waitFor(s -> Missions.completedCount(s) == done + 1, 200);
				context.waitFor(client -> client.gui.screen() instanceof MissionBoardScreen, 1800);
				context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
				context.waitFor(client -> client.gui.screen() == null, 60);
			}
			check(server.computeOnServer(s -> Missions.completedCount(s)) == 4, "four assignments should be done by now");
			check(context.computeOnClient(client -> "mission.noclip_backrooms.chain.dogs_smell_fear".equals(MissionClient.state().expTitleKey())),
					"the fifth assignment is not the hound hunt");
			BlockPos cell = server.computeOnServer(s -> dev.noclip.backrooms.frontrooms.Containment.cells().getFirst());
			check(server.computeOnServer(s -> dev.noclip.backrooms.frontrooms.Containment.cells().size()) == 3, "B1 should have three containment cells");
			// B1's corridor runs in front of the cells' observation glass (z 9): stand there, looking in.
			int glass = 7;
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:frontrooms run tp @s %d %d %d",
					cell.getX(), cell.getY(), glass));
			server.waitFor(s -> !s.getLevel(Home.FRONTROOMS).getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(cell).inflate(4),
					e -> e.entityTags().contains(dev.noclip.backrooms.frontrooms.Containment.TAG + "_0")).isEmpty(), 300);
			check(server.computeOnServer(s -> s.getLevel(Home.FRONTROOMS).getEntitiesOfClass(dev.noclip.backrooms.monsters.smiler.Smiler.class,
					new AABB(cell).inflate(4), e -> e.entityTags().contains(dev.noclip.backrooms.frontrooms.Containment.TAG)).size()) == 1,
					"the first containment cell does not hold one smiler");
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:frontrooms run tp @s %.1f %d %.1f 0 10",
					cell.getX() + 0.5, cell.getY(), glass + 0.5));
			game.getConnection().waitForChunksRender();
			context.waitTicks(20);
			context.takeScreenshot("story_containment_cell");

			// 398's good ending: someone who knows the truth and has had every letter from home walks past every person
			// without a face on a night of 398; a lit door stands at the street's end; through it, home.
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.setAttached(Endings.STATE, new Endings.State(false, "", Endings.FULL_FILES_MASK));
				p.setAttached(TownLife.LETTERS_HAD, (1 << TownLife.LETTERS) - 1);
			});
			server.runCommand("gamemode creative @a");
			int ground = Nights398.DOOR.getY();
			server.runCommand("execute as @a in noclip_backrooms:frontrooms run tp @s -60 " + ground + " 80.5");
			server.runCommand("time set midnight");
			server.waitFor(s -> Nights398.active(s.getLevel(Home.FRONTROOMS)), 200);
			int houses = FrontroomsTown.houses().size();
			server.waitFor(s -> faceless(s).size() >= houses, 600);
			check(!server.computeOnServer(s -> s.getLevel(Home.FRONTROOMS).getBlockState(Nights398.DOOR).is(StoryBlocks.GUIDE_DOOR)),
					"the door at the street's end is lit before anyone has walked past the people without faces");
			// They stroll about the lawns, so find each one where it stands now, just before walking past it.
			for (int i = 0; i < houses; i++) {
				int which = i;
				Vec3 face = server.computeOnServer(s -> {
					var all = faceless(s);
					return which < all.size() ? all.get(which) : null;
				});
				if (face == null) continue;
				server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:frontrooms run tp @s %.2f %.2f %.2f",
						face.x + 1.2, face.y, face.z));
				context.waitTicks(25);
			}
			server.waitFor(s -> s.getLevel(Home.FRONTROOMS).getBlockState(Nights398.DOOR).is(StoryBlocks.GUIDE_DOOR), 60);
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:frontrooms run tp @s %.1f %d %.1f 90 0",
					Nights398.DOOR.getX() + 6.5, ground, Nights398.DOOR.getZ() + 0.5));
			game.getConnection().waitForChunksRender();
			context.waitTicks(20);
			context.takeScreenshot("story_398_door");
			server.runOnServer(s -> Nights398.throughDoor(player(s)));
			server.waitFor(s -> player(s).level().dimension() == net.minecraft.world.level.Level.OVERWORLD && Endings.isFree(player(s)), 200);
			context.waitTicks(10);
			context.takeScreenshot("story_398_home");

			mirroredContents(server);

			// The second trip: no cable, existing guide door still works, and exits open.
			server.runCommand("gamemode survival @a");
			server.runOnServer(s -> LevelExits.fallInto(player(s), "0"));
			server.waitFor(s -> Level0.is(player(s).level()), 400);
			game.getConnection().waitForChunksRender();
			// Falling in plays the wake-up animation (the camera on the carpet against a wall); aim only once it is over.
			context.waitFor(client -> !dev.noclip.backrooms.level0.NoclipFallClient.isLocked(), 400);
			context.waitTicks(10);
			check(!server.computeOnServer(s -> player(s).hasAttached(FirstTrip.DOOR)), "a cable on the second trip");
			check(server.computeOnServer(s -> {
				for (int x = -80; x <= 80; x += 23) {
					for (int z = -80; z <= 80; z += 29) {
						if (!dev.noclip.backrooms.level0.Level0MissionHelper.verifyColumnMatchesWorld(0L, x, z)) return false;
					}
				}
				return true;
			}), "Level 0 fast column fill diverged from worldBlockAt");
			BlockPos stand = server.computeOnServer(s -> {
				ServerPlayer p = player(s);
				BlockPos atPos = p.blockPosition();
				BlockPos at = atPos.north();
				ServerLevel l0 = level0(s);
				l0.setBlockAndUpdate(atPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
				l0.setBlockAndUpdate(atPos.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
				l0.setBlockAndUpdate(at, StoryBlocks.GUIDE_DOOR.defaultBlockState()
						.setValue(StoryBlocks.Door.FACING, net.minecraft.core.Direction.SOUTH)
						.setValue(StoryBlocks.Door.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
				l0.setBlockAndUpdate(at.above(), StoryBlocks.GUIDE_DOOR.defaultBlockState()
						.setValue(StoryBlocks.Door.FACING, net.minecraft.core.Direction.SOUTH)
						.setValue(StoryBlocks.Door.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
				return atPos;
			});
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0 run tp @s %.1f %d %.1f 180 5",
					stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5));
			game.getConnection().waitForChunksRender();
			context.waitTicks(10);
			String aim2 = context.computeOnClient(client -> client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
					? client.level.getBlockState(hit.getBlockPos()) + " at " + hit.getBlockPos() : String.valueOf(client.hitResult));
			check(aim2.contains("guide_door"), "the crosshair is not on the existing door: " + aim2);
			context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
			server.waitFor(s -> player(s).level().dimension() == Home.FRONTROOMS, 400);
			context.waitFor(client -> client.gui.screen() instanceof dev.noclip.backrooms.core.trip.MissionReportScreen, 100);
			context.runOnClient(client -> client.gui.screen().onClose());
			server.runOnServer(s -> LevelExits.fallInto(player(s), "0"));
			server.waitFor(s -> Level0.is(player(s).level()), 400);
			server.runOnServer(s -> LevelExits.use(player(s), "1"));
			server.waitFor(s -> Level1.is(player(s).level()), 400);

			// Dying before ever reaching the institute (FirstTrip.rescue, called where such a death wakes): M.E.G.'s
			// search team brings them in; that ends their first trip. (The team is briefed by now, so no talk.)
			server.runOnServer(s -> {
				player(s).removeAttached(FirstTrip.DONE);
				player(s).removeAttached(dev.noclip.backrooms.core.radio.Radio.ISSUED);
			});
			check(!server.computeOnServer(s -> FirstTrip.done(player(s))), "could not put the player back on a first trip");
			server.runOnServer(s -> FirstTrip.rescue(player(s)));
			server.waitFor(s -> player(s).level().dimension() == Home.FRONTROOMS && FirstTrip.done(player(s)), 200);

			// Setting out (2026-11-29): a new stretch of one's own, listed as open with who is in it; others can join it.
			context.waitTicks(40);
			deploy(context, "deploy_new", "");
			server.waitFor(s -> Home.inBackrooms(player(s).level().dimension()), 300);
			String first = server.computeOnServer(s -> player(s).level().dimension().identifier().getPath());
			String key = server.computeOnServer(s -> dev.noclip.backrooms.core.BackroomsDimensions.key(player(s).level()));
			check(server.computeOnServer(s -> dev.noclip.backrooms.core.BackroomsDimensions.instances(s, key).stream()
					.anyMatch(i -> i.path().equals(first) && i.players().contains(player(s).getGameProfile().name()))),
					"the new stretch is not listed as open with the player in it");
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:frontrooms run tp @s %.1f %d %.1f",
					dev.noclip.backrooms.frontrooms.Briefing.stand().x, (int) dev.noclip.backrooms.frontrooms.Briefing.stand().y, dev.noclip.backrooms.frontrooms.Briefing.stand().z));
			server.waitFor(s -> player(s).level().dimension() == Home.FRONTROOMS, 200);
			deploy(context, "deploy_join", first);
			server.waitFor(s -> Home.inBackrooms(player(s).level().dimension()), 300);
			check(server.computeOnServer(s -> player(s).level().dimension().identifier().getPath()).equals(first), "joining did not go into that stretch");
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:frontrooms run tp @s %.1f %d %.1f",
					dev.noclip.backrooms.frontrooms.Briefing.stand().x, (int) dev.noclip.backrooms.frontrooms.Briefing.stand().y, dev.noclip.backrooms.frontrooms.Briefing.stand().z));
			server.waitFor(s -> player(s).level().dimension() == Home.FRONTROOMS, 200);
			deploy(context, "deploy_new", "");
			server.waitFor(s -> Home.inBackrooms(player(s).level().dimension()), 300);
			check(!server.computeOnServer(s -> player(s).level().dimension().identifier().getPath()).equals(first), "a new stretch was not new");
		}
	}

	/** Presses a setting-out choice on M.E.G.'s board (as the set-out screen does). */
	private static void deploy(ClientGameTestContext context, String action, String arg) {
		context.runOnClient(client -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
				new dev.noclip.backrooms.core.story.MissionActionPayload(action, arg)));
	}

	/** The yaw that looks from {@code from} toward {@code to}. */
	private static double yaw(Vec3 from, Vec3 to) {
		return Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
	}

	/** Up to {@code steps} blocks straight out from the door over open floor, to see it from down the corridor. */
	private static Vec3 backFrom(ServerLevel level, BlockPos door, BlockPos front, int steps) {
		var out = level.getBlockState(door).getValue(StoryBlocks.Door.FACING);
		BlockPos at = front;
		for (int d = 1; d < steps; d++) {
			BlockPos next = front.relative(out, d);
			if (!level.getBlockState(next).getCollisionShape(level, next).isEmpty()
					|| !level.getBlockState(next.above()).getCollisionShape(level, next.above()).isEmpty()) break;
			at = next;
		}
		return Vec3.atBottomCenterOf(at);
	}

	private static BlockPos inFront(ServerLevel level, BlockPos door) {
		var facing = level.getBlockState(door).getValue(StoryBlocks.Door.FACING);
		return door.relative(facing);
	}

	/** The writing nearest {@code from}, and where to stand to read it: a few steps out from its wall, on open floor. */
	private static Vec3[] nearestWriting(ServerLevel level, Vec3 from) {
		Entity best = null;
		for (Display.TextDisplay text : level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(from, from).inflate(60),
				e -> e.entityTags().contains(Level0Guide.WRITING_TAG))) {
			if (best == null || text.distanceToSqr(from) < best.distanceToSqr(from)) best = text;
		}
		if (best == null) return null;
		var out = net.minecraft.core.Direction.fromYRot(best.getYRot());
		Vec3 stand = best.position();
		for (int d = 1; d <= 3; d++) {
			BlockPos p = BlockPos.containing(best.getX() + out.getStepX() * d, STAND_Y, best.getZ() + out.getStepZ() * d);
			if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || !level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) break;
			stand = Vec3.atBottomCenterOf(p);
		}
		return new Vec3[] {best.position(), stand};
	}

	/**
	 * Level 0's copies hold what the Stage's block entities hold (level0.Level0Mirror): a chest filled in the Stage is
	 * filled in a copy already loaded, and a sign written in the Stage reads the same in a copy loaded afterwards.
	 */
	private static void mirroredContents(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server) {
		BlockPos chest = new BlockPos(15, STAND_Y, 15), sign = new BlockPos(17, STAND_Y, 15);
		BlockPos chestCopy = chest.offset(Level0Space.PERIOD, 0, 0), signCopy = sign.offset(0, 0, Level0Space.PERIOD);
		server.runOnServer(s -> {
			ServerLevel level = level0(s);
			level.getChunk(chest);
			level.getChunk(chestCopy);
			level.setBlockAndUpdate(chest, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
			level.setBlockAndUpdate(sign, net.minecraft.world.level.block.Blocks.OAK_SIGN.defaultBlockState());
		});
		server.runOnServer(s -> {
			ServerLevel level = level0(s);
			((net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(chest))
					.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
			((net.minecraft.world.level.block.entity.SignBlockEntity) level.getBlockEntity(sign)).setText(
					new net.minecraft.world.level.block.entity.SignText().setMessage(0, net.minecraft.network.chat.Component.literal("LOOK UP")), true);
		});
		check(server.computeOnServer(s -> level0(s).getBlockEntity(chestCopy) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity copy
				&& copy.getItem(0).is(net.minecraft.world.item.Items.DIAMOND) && copy.getItem(0).getCount() == 3),
				"the chest's copy across the Stage's edge does not hold what the chest holds");
		check(server.computeOnServer(s -> {
			ServerLevel level = level0(s);
			level.getChunk(signCopy);
			return level.getBlockEntity(signCopy) instanceof net.minecraft.world.level.block.entity.SignBlockEntity copy
					&& copy.getFrontText().getMessage(0, false).getString().equals("LOOK UP");
		}), "the sign's copy loaded later does not read what the sign says");
	}

	/** Where the people without faces of a night of 398 stand, in the order of their lawns. */
	private static java.util.List<Vec3> faceless(MinecraftServer server) {
		return server.getLevel(Home.FRONTROOMS).getEntitiesOfClass(dev.noclip.backrooms.monsters.faceling.Faceling.class,
				new AABB(-130, 50, 40, 0, 90, 130), f -> f.entityTags().contains(Nights398.TAG)).stream()
				.sorted(java.util.Comparator.comparing(f -> f.entityTags().stream().filter(t -> t.startsWith(Nights398.TAG + "_lawn_"))
						.findFirst().orElse("")))
				.map(Entity::position).toList();
	}

	private static int count(ServerLevel level, BlockPos around, int r) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(around.offset(-r, -1, -r), around.offset(r, 1, r))) {
			if (level.getBlockState(p).is(StoryBlocks.GUIDE_CABLE)) n++;
		}
		return n;
	}

	private static ServerLevel level0(MinecraftServer server) {
		return Level0.open(server);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
