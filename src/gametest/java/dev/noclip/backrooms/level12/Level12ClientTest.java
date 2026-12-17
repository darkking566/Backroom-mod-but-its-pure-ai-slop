package dev.noclip.backrooms.level12;

import dev.noclip.backrooms.core.LevelExits;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
			if (dev.noclip.backrooms.TestFilter.section("clues")) clues(context, game);
			if (dev.noclip.backrooms.TestFilter.section("mind")) mind(context, game);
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

	/** B06 (四.5): the writing where the plan puts it, the papers and the backpack, and the typescript off the desk. */
	private static void clues(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		long seed = server.computeOnServer(s -> Level12ChunkGenerator.planSeed(((ServerLevel) player(s).level()).getChunkSource().randomState()));
		var hints = Level12Clues.hints(seed);
		BlockPos pack = Level12Clues.backpack(seed);
		Level12Plan.Door door = Level12Plan.door(seed);
		// the room: pencil by the door, the arrow at the corner, papers on the desk; the typescript in hand
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.getInventory().clearContent();
			// from the north-west corner toward the door: the papers on the desk, the pencil beside the door
			p.teleportTo((ServerLevel) p.level(), -2.5, Level12ChunkGenerator.FLOOR + 1, -2.5, Set.of(), -30, 22, true);
		});
		context.waitTicks(40);
		shoot(context, game, "l12_b06_room");
		server.runOnServer(s -> written(s, hints, java.util.List.of("l12.pencil", "l12.chalk_arrow"), new net.minecraft.world.phys.Vec3(Level12ChunkGenerator.DESK_X + 0.5,
				Level12ChunkGenerator.FLOOR + 1 + Level12Clues.DESK_TOP, Level12ChunkGenerator.DESK_Z + 0.5)));
		server.runOnServer(s -> player(s).teleportTo((ServerLevel) player(s).level(), 1.5, Level12ChunkGenerator.FLOOR + 1, 0.3, Set.of(), 180, 55, true));
		shoot(context, game, "l12_b06_arrow");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			use(p, new BlockPos(Level12ChunkGenerator.DESK_X, Level12ChunkGenerator.FLOOR + 1, Level12ChunkGenerator.DESK_Z));
			var book = p.getInventory().getItem(p.getInventory().findSlotMatchingItem(Level12Clues.typescript()));
			if (!book.is(net.minecraft.world.item.Items.WRITTEN_BOOK)) throw new IllegalStateException("No typescript off the desk");
			use(p, new BlockPos(Level12ChunkGenerator.DESK_X, Level12ChunkGenerator.FLOOR + 1, Level12ChunkGenerator.DESK_Z));
			int books = 0;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(net.minecraft.world.item.Items.WRITTEN_BOOK)) books++;
			if (books != 1) throw new IllegalStateException(books + " typescripts after two clicks");
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, Level12Clues.typescript());
		});
		context.waitTicks(5);
		context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.BookViewScreen(
				net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(client.player.getMainHandItem()))));
		context.waitTicks(10);
		context.takeScreenshot("l12_b06_typescript");
		context.runOnClient(client -> { if (client.gui.screen() != null) client.gui.screen().onClose(); });
		// the backpack and its note
		Direction home = Level12Plan.toward(pack.getX(), pack.getZ(), 0, 0);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SPECTATOR);
			BlockPos eye = pack.relative(home, 4);
			p.teleportTo((ServerLevel) p.level(), eye.getX() + 0.5, Level12ChunkGenerator.FLOOR + 2.5, eye.getZ() + 0.5, Set.of(),
					home.getOpposite().toYRot(), 40, true);
		});
		context.waitTicks(40);
		shoot(context, game, "l12_b06_backpack");
		server.runOnServer(s -> written(s, hints, java.util.List.of("l12.backpack_note"), net.minecraft.world.phys.Vec3.atBottomCenterOf(pack)));
		// the door in the white: carving over it, chalk beside it
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos eye = new BlockPos(door.x(), 0, door.z()).relative(door.facing(), 5);
			p.teleportTo((ServerLevel) p.level(), eye.getX() + 0.5, Level12ChunkGenerator.FLOOR + 2.2, eye.getZ() + 0.5, Set.of(),
					door.facing().getOpposite().toYRot(), 15, true);
		});
		context.waitTicks(40);
		shoot(context, game, "l12_b06_door");
		server.runOnServer(s -> {
			written(s, hints, java.util.List.of("l12.door_carving", "l12.door_chalk"), null);
			player(s).getInventory().clearContent();
		});
	}

	/**
	 * B05 (四.4, 四.6, 四.7): a photo here comes out white, named [NULL], and pays for the landmark once; the white at the
	 * edge when the sitting is done; the knock; a chair more and a piece going down; sanity going; and after leaving, the
	 * haze for three minutes and the photo a test card.
	 */
	private static void mind(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.teleportTo((ServerLevel) p.level(), 1.5, Level12ChunkGenerator.FLOOR + 1, 1.5, Set.of(), 135, 10, true);
			p.getInventory().clearContent();
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(dev.noclip.backrooms.core.field.FieldKit.CAMERA));
		});
		int hums = server.computeOnServer(s -> Level12Events.hums);
		context.waitTicks(170);
		if (server.computeOnServer(s -> Level12Events.hums) - hums < 2) throw new IllegalStateException("The room's hum is not playing");
		java.util.UUID first = photograph(context, game);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			var photo = photos(p).getFirst();
			var tag = photo.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();
			if (!"level12_room".equals(tag.getStringOr("subject", "")) || tag.getIntOr("value", -1) != Level12Events.LANDMARK_VALUE) {
				throw new IllegalStateException("First photo here: " + tag);
			}
			if (!"[NULL]".equals(photo.getHoverName().getString())) throw new IllegalStateException("Named " + photo.getHoverName().getString());
			if (!p.getAttachedOrElse(Level12Events.PHOTOGRAPHED, false)) throw new IllegalStateException("The landmark was not marked");
		});
		server.waitFor(s -> dev.noclip.backrooms.core.field.Photos.load(s, first) != null, 200);
		server.runOnServer(s -> {
			byte[] pixels = dev.noclip.backrooms.core.field.Photos.load(s, first);
			long sum = 0;
			for (byte b : pixels) sum += b & 255;
			if (sum / pixels.length < 220) throw new IllegalStateException("The photo is not white: mean " + sum / pixels.length);
		});
		context.waitTicks(45);
		photograph(context, game);
		server.runOnServer(s -> {
			var photos = photos(player(s));
			int value = photos.getLast().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag().getIntOr("value", -1);
			if (photos.size() != 2 || value != 0) throw new IllegalStateException("Second photo: " + photos.size() + " photos, worth " + value);
		});
		look(context, game, first, "l12_b05_photo_inside");

		// the sitting done: the edge goes white for a moment
		BlockPos chair = new BlockPos(Level12ChunkGenerator.CHAIR_X, Level12ChunkGenerator.FLOOR + 1, Level12ChunkGenerator.CHAIR_Z);
		server.runOnServer(s -> use(player(s), chair));
		context.waitTicks(3);
		context.runOnClient(client -> Level12Client.satFor(Level12Escape.SIT - 3));
		context.waitTicks(8);
		if (!context.computeOnClient(client -> Level12Client.flash() > 0.5F)) throw new IllegalStateException("No white at the edge");
		context.takeScreenshot("l12_b05_sat");
		// the knock, partway through the wait, once
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.stopRiding();
			Level12Escape.Progress pr = Level12Escape.progress(p);
			pr.phase = Level12Escape.Phase.RETURNED;
			pr.knocked = false;
			pr.returnedAt = s.getTickCount() - Level12Escape.KNOCK_AT;
		});
		context.waitTicks(5);
		server.runOnServer(s -> {
			Level12Escape.Progress pr = Level12Escape.progress(player(s));
			if (!pr.knocked) throw new IllegalStateException("No knock");
			pr.phase = Level12Escape.Phase.START;
		});

		// out in the white: sanity goes; a chair more behind, a piece going down nearby
		float before = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo((ServerLevel) p.level(), 200.5, Level12ChunkGenerator.FLOOR + 1, 0.5, Set.of(), -90, 0, true);
			return dev.noclip.backrooms.core.rpg.PlayerRpg.get(p).sanityRatio();
		});
		context.waitTicks(100);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			float after = dev.noclip.backrooms.core.rpg.PlayerRpg.get(p).sanityRatio();
			if (after >= before) throw new IllegalStateException("Sanity did not go 200 out: " + before + " -> " + after);
			ServerLevel level = (ServerLevel) p.level();
			// facing east: behind is west
			for (int x = 180; x < 200; x++) level.setBlockAndUpdate(new BlockPos(x, Level12ChunkGenerator.FLOOR + 1, 0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			if (!Level12Events.oneMore(p, level)) throw new IllegalStateException("No chair more");
			BlockPos side = new BlockPos(197, Level12ChunkGenerator.FLOOR + 1, 0);
			BlockPos centre = new BlockPos(200, Level12ChunkGenerator.FLOOR + 1, 0);
			for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-9, 0, -9), centre.offset(9, 0, 9))) {
				if (level.getBlockState(pos).getBlock() instanceof Level12FurnitureBlock) level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			}
			level.setBlockAndUpdate(side, Level12ChunkGenerator.furniture(new Level12Plan.Piece(Level12Kind.WOOD_CHAIR, net.minecraft.core.Direction.NORTH,
					Level12FurnitureBlock.Pose.UPRIGHT, false)));
			if (!Level12Events.sink(p, level)) throw new IllegalStateException("Nothing went down");
			if (level.getBlockState(side).getValue(Level12FurnitureBlock.POSE) != Level12FurnitureBlock.Pose.SUNK) throw new IllegalStateException("Not the chair");
			Level12Plan.Door door = Level12Plan.door(Level12ChunkGenerator.planSeed(level.getChunkSource().randomState()));
			if (level.getBlockState(side).getValue(Level12FurnitureBlock.FACING) != Level12Plan.toward(side.getX(), side.getZ(), door.x(), door.z())) {
				throw new IllegalStateException("The sunk chair does not face the door");
			}
			p.teleportTo(level, 200.5, Level12ChunkGenerator.FLOOR + 1, 0.5, Set.of(), 90, 15, true);
		});
		shoot(context, game, "l12_b05_behind");

		// out: the haze, and the photo is a test card anywhere else
		server.runOnServer(s -> LevelExits.fallInto(player(s), "1"));
		server.waitFor(s -> dev.noclip.backrooms.core.BackroomsDimensions.is(player(s).level(), "1"), 200);
		server.runOnServer(s -> {
			if (!Level12Haze.hazed(player(s))) throw new IllegalStateException("No haze after leaving");
		});
		look(context, game, first, "l12_b05_photo_outside");
		if (!context.computeOnClient(client -> dev.noclip.backrooms.core.field.PhotoImage.testCard("12",
				dev.noclip.backrooms.core.BackroomsDimensions.key(client.level)))) throw new IllegalStateException("Not a test card outside");
		server.runOnServer(s -> Level12Haze.leftAgo(player(s), Level12Haze.HAZE - 10));
		context.waitTicks(40);
		server.runOnServer(s -> {
			if (Level12Haze.hazed(player(s))) throw new IllegalStateException("The haze did not lift");
		});
		go(context, game, "12", s -> Level12.is(player(s).level()));
		server.runOnServer(s -> player(s).getInventory().clearContent());
	}

	/** The writing with these keys is there, and something lies at {@code lying} (if given); checked while it is near and loaded. */
	private static void written(MinecraftServer s, java.util.List<dev.noclip.backrooms.core.ExitSigns.Hint> hints, java.util.List<String> keys,
			net.minecraft.world.phys.@org.jspecify.annotations.Nullable Vec3 lying) {
		ServerLevel level = (ServerLevel) player(s).level();
		for (var h : hints) {
			if (!keys.contains(h.key())) continue;
			var around = new net.minecraft.world.phys.AABB(h.at(), h.at()).inflate(0.5);
			if (level.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, around,
					e -> e.entityTags().contains(dev.noclip.backrooms.core.ExitSigns.TAG)).isEmpty()) {
				throw new IllegalStateException("Not written: " + h.key() + " at " + h.at());
			}
		}
		if (lying != null && level.getEntitiesOfClass(net.minecraft.world.entity.Display.ItemDisplay.class, new net.minecraft.world.phys.AABB(lying, lying).inflate(1),
				e -> e.entityTags().contains(Level12Clues.TAG)).isEmpty()) throw new IllegalStateException("Nothing lying at " + lying);
	}

	/** Up with the camera, the shutter, down; the new photo's id. */
	private static java.util.UUID photograph(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		int had = server.computeOnServer(s -> photos(player(s)).size());
		context.getInput().holdMouse(1);
		context.waitFor(client -> dev.noclip.backrooms.core.field.Viewfinder.showing(client), 100);
		context.waitTicks(5);
		context.getInput().pressMouse(0);
		server.waitFor(s -> photos(player(s)).size() > had, 100);
		context.getInput().releaseMouse(1);
		context.waitFor(client -> !dev.noclip.backrooms.core.field.Viewfinder.showing(client), 100);
		return server.computeOnServer(s -> dev.noclip.backrooms.core.field.Photos.id(photos(player(s)).getLast()));
	}

	private static java.util.List<net.minecraft.world.item.ItemStack> photos(ServerPlayer p) {
		java.util.List<net.minecraft.world.item.ItemStack> out = new java.util.ArrayList<>();
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			var stack = p.getInventory().getItem(i);
			if (stack.is(dev.noclip.backrooms.core.field.FieldKit.PHOTO)) out.add(stack);
		}
		return out;
	}

	/** Holds the photo up and looks at it, developed. */
	private static void look(ClientGameTestContext context, TestSingleplayerContext game, java.util.UUID id, String name) {
		game.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			var photo = photos(p).stream().filter(st -> id.equals(dev.noclip.backrooms.core.field.Photos.id(st))).findFirst().orElseThrow();
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, photo.copy());
			p.gameMode.useItem(p, p.level(), p.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
		});
		context.waitFor(client -> client.gui.screen() instanceof dev.noclip.backrooms.core.field.PhotoScreen screen && screen.showingPicture(), 200);
		context.waitFor(client -> dev.noclip.backrooms.core.field.PhotoClient.developed(id) >= 1, 600);
		context.waitTicks(2);
		context.takeScreenshot(name);
		context.runOnClient(client -> client.gui.screen().onClose());
		game.getServer().runOnServer(s -> player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
				new net.minecraft.world.item.ItemStack(dev.noclip.backrooms.core.field.FieldKit.CAMERA)));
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
			if (!((ServerLevel) player(s).level()).getEntities(net.minecraft.world.entity.EntityTypes.ITEM_DISPLAY, e -> !e.entityTags().contains(Level12Clues.TAG)).isEmpty()) {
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
