package dev.noclip.backrooms.story;

import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.ending.Endings;
import dev.noclip.backrooms.core.story.FirstTrip;
import dev.noclip.backrooms.core.story.StoryBlocks;
import dev.noclip.backrooms.core.story.Wanderer;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.frontrooms.FrontroomsTown;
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
 * The start of the game (docs/1-遊戲玩法/README.md, "遊戲進程：一切都在地圖裡"). A newcomer falls into Level 0 and finds
 * a cable from where they landed to a glowing door 120 to 150 blocks away, writing on the walls beside it and what the
 * researchers left; the door does not open, and nothing answers a call for a pickup; falling in again lays no cable;
 * dying alone wakes them in the level they died in. Also 398's good ending and Level 0's mirrored contents. Run alone
 * with gradlew runClientGameTest -Plevels=story
 */
public final class StoryClientTest implements FabricClientGameTest {
	private static final int STAND_Y = 33;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule immediate_respawn true");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runCommand("gamemode survival @a");
			server.runCommand("time set noon");
			check(!server.computeOnServer(s -> FirstTrip.done(player(s))), "a new player counts as having had their cable");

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
			check(laid.cable() >= 120 && laid.writing() >= 8 && laid.relics() == 4, "the cable laid: " + laid);

			game.getConnection().waitForChunksRender();
			context.waitTicks(20);
			context.takeScreenshot("story_first_trip_landing");

			// What lies on the floor near the landing (StartKit): for a player alone, one flashlight and one walkie-talkie.
			BlockPos lamp = server.computeOnServer(s -> pickup(level0(s), BlockPos.containing(landing), StoryBlocks.Kind.FLASHLIGHT));
			BlockPos walkie = server.computeOnServer(s -> pickup(level0(s), BlockPos.containing(landing), StoryBlocks.Kind.WALKIE_TALKIE));
			check(lamp != null && walkie != null, "nothing lying near the landing: " + lamp + ", " + walkie);
			check(server.computeOnServer(s -> count(level0(s), BlockPos.containing(landing), 8, StoryBlocks.FLOOR_PICKUP)) == 2,
					"more than one of each lying near a player alone");
			context.waitFor(client -> !dev.noclip.backrooms.level0.NoclipFallClient.isLocked(), 400);
			Vec3 lampAt = Vec3.atBottomCenterOf(lamp);
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0 run tp @s %.2f %.2f %.2f %.1f 55",
					landing.x, landing.y, landing.z, yaw(landing, lampAt)));
			context.runOnClient(client -> { if (!client.gui.hud.isHidden()) client.gui.hud.toggle(); });
			context.waitTicks(10);
			context.takeScreenshot("story_start_kit");
			context.runOnClient(client -> { if (client.gui.hud.isHidden()) client.gui.hud.toggle(); });
			// A right click picks one up, a left click the other.
			server.runOnServer(s -> player(s).gameMode.useItemOn(player(s), level0(s), net.minecraft.world.item.ItemStack.EMPTY,
					net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(lamp),
							net.minecraft.core.Direction.UP, lamp, false)));
			server.runOnServer(s -> player(s).gameMode.destroyBlock(walkie));
			check(server.computeOnServer(s -> player(s).getInventory().countItem(dev.noclip.backrooms.level0.ModItems.FLASHLIGHT) == 1
					&& player(s).getInventory().countItem(dev.noclip.backrooms.core.economy.Economy.MEG_RADIO) == 1),
					"picking them up did not put a flashlight and a walkie-talkie in the inventory");
			check(server.computeOnServer(s -> level0(s).getBlockState(lamp).isAir() && level0(s).getBlockState(walkie).isAir()),
					"what was picked up is still on the floor");

			// The writing nearest the landing, read from in front of it.
			Vec3[] words = server.computeOnServer(s -> nearestWriting(level0(s), landing));
			check(words != null, "no writing near the landing");
			// tp's "facing" aims from the feet; turn by hand so the eyes look level at the wall.
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0 run tp @s %.2f %d %.2f %.1f 0",
					words[1].x, STAND_Y, words[1].z, yaw(words[1], words[0])));
			game.getConnection().waitForChunksRender();
			context.waitTicks(20);
			context.takeScreenshot("story_first_trip_writing");

			// The glowing door, from down the corridor; it does not open (2026-11-30).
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
			context.waitTicks(40);
			check(server.computeOnServer(s -> Level0.is(player(s).level())), "the door at the end of the cable opened");
			check(server.computeOnServer(s -> level0(s).getBlockState(door).is(StoryBlocks.GUIDE_DOOR)), "the door is gone");

			// The words beside the door lie that it is the way out (2026-11-30).
			Vec3[] lie = server.computeOnServer(s -> writing(level0(s), Vec3.atCenterOf(door), "graffiti.noclip_backrooms.hint."));
			check(lie != null, "no lie written by the door");
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0 run tp @s %.2f %d %.2f %.1f 0",
					lie[1].x, STAND_Y, lie[1].z, yaw(lie[1], lie[0])));
			game.getConnection().waitForChunksRender();
			context.waitTicks(20);
			context.takeScreenshot("story_door_lie");

			// Warnings come three ways (core.story.Omens, 2026-11-30): on a wall nearby, over the level's broadcast, and by
			// walkie-talkie (the player still carries the one picked up at the landing); and thoughts in the chat.
			check(server.computeOnServer(s -> dev.noclip.backrooms.core.story.Omens.warn(player(s), "ceiling",
					dev.noclip.backrooms.core.story.Omens.Source.BROADCAST)), "no broadcast");
			check(server.computeOnServer(s -> dev.noclip.backrooms.core.story.Omens.warn(player(s), "ceiling",
					dev.noclip.backrooms.core.story.Omens.Source.RADIO)), "no walkie-talkie warning, though the player carries one");
			server.runOnServer(s -> dev.noclip.backrooms.core.story.Whispers.whisper(player(s)));
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0 run tp @s %.2f %d %.2f %.1f 0",
					words[1].x, STAND_Y, words[1].z, yaw(words[1], words[0])));
			context.waitTicks(5);
			check(server.computeOnServer(s -> dev.noclip.backrooms.core.story.Omens.warn(player(s), "ceiling",
					dev.noclip.backrooms.core.story.Omens.Source.WALL)), "nowhere to write a warning, beside a wall");
			game.getConnection().waitForChunksRender();
			context.waitTicks(20);
			context.takeScreenshot("story_omens");

			// Every way out of Level 0 has a few words written beside it (level0.ExitHints, 2026-11-30).
			Vec3 hint = server.computeOnServer(s -> dev.noclip.backrooms.level0.ExitHints.nearest(level0(s), BlockPos.containing(landing), 30));
			check(hint != null, "no exit within 300 blocks of the landing");
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0 run tp @s %.2f %d %.2f 180 -15",
					hint.x, STAND_Y, hint.z + 4.5));
			game.getConnection().waitForChunksRender();
			server.waitFor(s -> !level0(s).getEntitiesOfClass(Display.TextDisplay.class, new AABB(hint, hint).inflate(1.5),
					e -> e.entityTags().contains(dev.noclip.backrooms.level0.ExitHints.TAG)).isEmpty(), 200);
			context.waitTicks(20);
			context.takeScreenshot("story_exit_hint");

			// The wanderer (2026-11-30): until he has shown the way, nothing in Level 0 leads into Level 1.
			check(!server.computeOnServer(s -> Wanderer.led(player(s))), "a newcomer already knows the way to Level 1");
			server.runOnServer(s -> LevelExits.use(player(s), "1"));
			context.waitTicks(20);
			check(server.computeOnServer(s -> Level0.is(player(s).level())), "the way into Level 1 opened before the wanderer showed it");
			BlockPos placed = server.computeOnServer(s -> Wanderer.placed(level0(s)));
			check(placed != null, "no wanderer in this stretch of Level 0");
			double fromLanding = Math.hypot(Level0Space.nearest(placed.getX() - landing.x), Level0Space.nearest(placed.getZ() - landing.z));
			check(fromLanding >= 35 && fromLanding <= 95, String.format(Locale.ROOT, "the wanderer is %.0f blocks from the landing", fromLanding));
			server.runCommand(String.format(Locale.ROOT, "execute as @a in noclip_backrooms:level_0 run tp @s %d %d %d",
					placed.getX(), placed.getY(), placed.getZ() + 3));
			game.getConnection().waitForChunksRender();
			server.waitFor(s -> Wanderer.find(level0(s)) != null, 100);
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ facing entity @e[tag=" + Wanderer.TAG + ",limit=1] eyes");
			context.waitTicks(10);
			context.takeScreenshot("story_wanderer");
			// He asks for two photos and lends a camera.
			check(server.computeOnServer(s -> Wanderer.talk(player(s), Wanderer.find(level0(s)))), "the wanderer had nothing to say");
			java.util.List<String> wanted = server.computeOnServer(s -> Wanderer.wanted(Wanderer.find(level0(s))));
			check(wanted.size() == 2, "the wanderer asked for " + wanted);
			check(server.computeOnServer(s -> player(s).getInventory().countItem(dev.noclip.backrooms.core.field.FieldKit.CAMERA)) == 1,
					"no camera lent");
			// The photos, handed in: he takes them and leads the way.
			server.runOnServer(s -> {
				for (String subject : wanted) {
					var photo = new net.minecraft.world.item.ItemStack(dev.noclip.backrooms.core.field.FieldKit.PHOTO);
					var tag = new net.minecraft.nbt.CompoundTag();
					tag.putString("subject", subject);
					photo.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
					player(s).getInventory().add(photo);
				}
			});
			check(server.computeOnServer(s -> Wanderer.talk(player(s), Wanderer.find(level0(s)))), "the wanderer went to trading too soon");
			check(server.computeOnServer(s -> player(s).getInventory().countItem(dev.noclip.backrooms.core.field.FieldKit.PHOTO)) == 0,
					"the wanderer did not take the photos");
			// Keep up with him until the wall flickers.
			for (int t = 0; t < 150 && !server.computeOnServer(s -> Wanderer.led(player(s))); t++) {
				server.runCommand("execute as @a at @e[tag=" + Wanderer.TAG + ",limit=1] run tp @s ~ ~ ~2");
				context.waitTicks(20);
			}
			check(server.computeOnServer(s -> Wanderer.led(player(s))), "the wanderer never showed the way");
			BlockPos flicker = server.computeOnServer(s -> {
				Person w = Wanderer.find(level0(s));
				for (BlockPos p : BlockPos.betweenClosed(w.blockPosition().offset(-14, -1, -14), w.blockPosition().offset(14, 2, 14))) {
					if (level0(s).getBlockState(p).is(dev.noclip.backrooms.level1.Level1Blocks.FLICKERING_WALLPAPER)) return p.immutable();
				}
				return null;
			});
			check(flicker != null, "no flickering wall near the wanderer");
			server.runCommand("execute as @a at @e[tag=" + Wanderer.TAG + ",limit=1] run tp @s ~ ~ ~ facing "
					+ flicker.getX() + " " + (flicker.getY() + 1) + " " + flicker.getZ());
			context.waitTicks(20);
			context.takeScreenshot("story_wanderer_wall");
			check(!server.computeOnServer(s -> Wanderer.talk(player(s), Wanderer.find(level0(s)))), "the wanderer does not trade afterwards");

			// Nobody answers a call for a pickup (there is no way to the institute for now).
			check(!server.computeOnServer(s -> dev.noclip.backrooms.core.trip.Extraction.start(player(s), player(s).position(), 6)),
					"a pickup is on its way");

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

			// Falling in again: no cable.
			server.runCommand("gamemode survival @a");
			server.runOnServer(s -> LevelExits.fallInto(player(s), "0"));
			server.waitFor(s -> Level0.is(player(s).level()), 400);
			game.getConnection().waitForChunksRender();
			context.waitFor(client -> !dev.noclip.backrooms.level0.NoclipFallClient.isLocked(), 400);
			context.waitTicks(10);
			context.waitTicks(40);
			check(Level0Guide.last() == laid, "a new cable was laid on the second fall");
			check(server.computeOnServer(s -> {
				for (int x = -80; x <= 80; x += 23) {
					for (int z = -80; z <= 80; z += 29) {
						if (!dev.noclip.backrooms.level0.Level0MissionHelper.verifyColumnMatchesWorld(0L, x, z)) return false;
					}
				}
				return true;
			}), "Level 0 fast column fill diverged from worldBlockAt");

			// Dying alone wakes them in the level they died in (2026-11-30), in the same stretch.
			server.runCommand("execute in noclip_backrooms:level_1 run tp @a 0 40 0");
			server.waitFor(s -> Level1.is(player(s).level()), 400);
			String stretch = server.computeOnServer(s -> player(s).level().dimension().identifier().getPath());
			server.runCommand("kill @a");
			context.waitTicks(10);
			server.waitFor(s -> player(s).isAlive() && Level1.is(player(s).level()), 400);
			check(server.computeOnServer(s -> player(s).level().dimension().identifier().getPath()).equals(stretch),
					"woke in another stretch of Level 1");
		}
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
		return writing(level, from, "");
	}

	/** Like {@link #nearestWriting}, among the lines whose language key starts with {@code key}. */
	private static Vec3[] writing(ServerLevel level, Vec3 from, String key) {
		Entity best = null;
		for (Display.TextDisplay text : level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(from, from).inflate(60),
				e -> e.entityTags().contains(Level0Guide.WRITING_TAG) && (key.isEmpty()
						|| e.getText().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().startsWith(key)))) {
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
		return count(level, around, r, StoryBlocks.GUIDE_CABLE);
	}

	private static int count(ServerLevel level, BlockPos around, int r, net.minecraft.world.level.block.Block block) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(around.offset(-r, -1, -r), around.offset(r, 1, r))) {
			if (level.getBlockState(p).is(block)) n++;
		}
		return n;
	}

	/** The nearest thing of this kind lying on the floor round {@code around}, or null. */
	private static BlockPos pickup(ServerLevel level, BlockPos around, StoryBlocks.Kind kind) {
		BlockPos best = null;
		for (BlockPos p : BlockPos.betweenClosed(around.offset(-8, -1, -8), around.offset(8, 1, 8))) {
			var state = level.getBlockState(p);
			if (state.is(StoryBlocks.FLOOR_PICKUP) && state.getValue(StoryBlocks.FloorPickup.KIND) == kind
					&& (best == null || p.distSqr(around) < best.distSqr(around))) best = p.immutable();
		}
		return best;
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
