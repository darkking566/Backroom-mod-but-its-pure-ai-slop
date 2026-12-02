package dev.noclip.backrooms.core.story;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.radio.Radio;
import dev.noclip.backrooms.level0.Level0;
import dev.noclip.backrooms.level0.Level0Guide;
import dev.noclip.backrooms.level0.Level0Space;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * The start of a newcomer's trip (docs/1-遊戲玩法/README.md, "遊戲進程：一切都在地圖裡"). The first time someone falls
 * into Level 0 there is a cable on the floor from where they land to a glowing M.E.G. door, with words on the walls
 * along it; the door does not open (the user, 2026-11-30): "cannot be opened, look for another way out", and the
 * walls beside it lie that this is the exit at last. From there they are on their own, like everyone else.
 *
 * Who has had their cable is counted for each player ({@link #DONE}; someone who was issued a radio before this came in
 * has had theirs). A player put into Level 0 by a command gets no cable.
 */
public final class FirstTrip {
	/** Whether the player has had their cable (the attachment's old name, from when it meant reaching the institute). */
	public static final AttachmentType<Boolean> DONE = AttachmentRegistry.create(BackroomsMod.id("first_trip_done"),
			builder -> builder.persistent(Codec.BOOL).copyOnDeath());
	/** The door at the end of the player's cable (lower half). */
	public static final AttachmentType<BlockPos> DOOR = AttachmentRegistry.create(BackroomsMod.id("first_trip_door"),
			builder -> builder.persistent(BlockPos.CODEC).copyOnDeath());
	/** A cable this near the landing (across the torus) is the one to follow; further, it is another trip's. */
	private static final int SAME_STRETCH = 200;
	/** Newcomers whose cable is still being laid. */
	private static final java.util.Set<UUID> LAYING = java.util.concurrent.ConcurrentHashMap.newKeySet();
	private static final java.util.List<java.util.function.Consumer<ServerPlayer>> NEWCOMERS = new java.util.ArrayList<>();

	private FirstTrip() {
	}

	public static void register() {
		StoryBlocks.register();
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server -> KNOCKS.clear());
	}

	/** Told when a newcomer has landed in Level 0 for the first time (the things on the floor near them). */
	public static void onNewcomer(java.util.function.Consumer<ServerPlayer> listener) {
		NEWCOMERS.add(listener);
	}

	/** Whether the player has had their cable (and so their start in Level 0). */
	public static boolean done(ServerPlayer player) {
		return Boolean.TRUE.equals(player.getAttached(DONE)) || Boolean.TRUE.equals(player.getAttached(Radio.ISSUED));
	}

	/**
	 * The player fell into Level 0 from outside (through the ground, waking up lost, sent back). The first time, they
	 * get a cable: the one already laid near them by a teammate, or a new one from where they are.
	 */
	public static void fellIn(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		// After the arrival has settled (the Stage loop has put them in the middle Stage).
		server.schedule(new TickTask(server.getTickCount() + 1, () -> {
			if (player.isRemoved() || player.hasDisconnected() || done(player)) return;
			if (!(player.level() instanceof ServerLevel level0) || !Level0.is(level0)) return;
			player.setAttached(DONE, true);
			for (var listener : NEWCOMERS) listener.accept(player);
			BlockPos door = null;
			for (ServerPlayer other : server.getPlayerList().getPlayers()) {
				if (door != null) break;
				if (other != player && other.level() == level0) door = nearbyDoor(level0, player, other.getAttached(DOOR));
			}
			if (door != null) {
				player.setAttached(DOOR, door);
				return;
			}
			if (!LAYING.add(player.getUUID())) return;
			Level0Guide.lay(level0, player.blockPosition(), laid -> {
				LAYING.remove(player.getUUID());
				if (laid == null) player.removeAttached(DOOR);
				else player.setAttached(DOOR, laid);
			});
		}));
	}

	/** The door, if it stands in Level 0 within reach of the player. */
	private static BlockPos nearbyDoor(ServerLevel level0, ServerPlayer player, BlockPos door) {
		if (door == null) return null;
		double dx = Level0Space.nearest(door.getX() - player.getX()), dz = Level0Space.nearest(door.getZ() - player.getZ());
		if (dx * dx + dz * dz > SAME_STRETCH * SAME_STRETCH) return null;
		level0.getChunk(door);
		return level0.getBlockState(door).is(StoryBlocks.GUIDE_DOOR) ? door : null;
	}

	/** The player tried the glowing door in the Backrooms: it is locked, and it says so. */
	/** Knocks on each locked door (by dimension and lower half) since the server started. */
	private static final java.util.Map<String, Integer> KNOCKS = new java.util.HashMap<>();
	/** The knock that shakes the note out of the door (the user, 2026-12-01: two). */
	static final int KNOCKS_FOR_NOTE = 2;

	/**
	 * Someone knocked on the locked door at the end of the cable (lower half at {@code door}, its face toward
	 * {@code face}). It does not open; on the second knock the note the team before left in it falls out in front
	 * (StoryBlocks.DoorNote): what really happened here, and where to go instead. Once only for each door.
	 */
	static void knock(ServerPlayer player, BlockPos door, net.minecraft.core.Direction face) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return;
		ServerLevel level = player.level();
		level.playSound(null, door, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 0.6F);
		level.playSound(null, door, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.9F, 0.8F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.first_trip.door_locked").withStyle(ChatFormatting.GRAY));
		String key = level.dimension().identifier() + "@" + door.asLong();
		int knocks = KNOCKS.merge(key, 1, Integer::sum);
		if (knocks < KNOCKS_FOR_NOTE || noteNear(level, door)) return;
		BlockPos at = noteSpot(level, door, face);
		if (at == null) return;
		level.setBlock(at, StoryBlocks.DOOR_NOTE.defaultBlockState()
				.setValue(StoryBlocks.DoorNote.FACING, net.minecraft.core.Direction.Plane.HORIZONTAL.getRandomDirection(level.getRandom())),
				net.minecraft.world.level.block.Block.UPDATE_ALL);
		level.playSound(null, at, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0F, 0.7F);
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(at.getX() + 0.5, at.getY(), at.getZ() + 0.5) > 16 * 16) continue;
			p.sendSystemMessage(Component.translatable("message.noclip_backrooms.first_trip.note_fell")
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
	}

	/** Whether the door's note already lies by it. */
	static boolean noteNear(ServerLevel level, BlockPos door) {
		for (BlockPos p : BlockPos.betweenClosed(door.offset(-3, -1, -3), door.offset(3, 1, 3))) {
			if (level.getBlockState(p).is(StoryBlocks.DOOR_NOTE)) return true;
		}
		return false;
	}

	/** Open floor right in front of the door, or else beside that; null if there is none. */
	private static BlockPos noteSpot(ServerLevel level, BlockPos door, net.minecraft.core.Direction face) {
		BlockPos front = door.relative(face);
		BlockPos[] tries = {front, front.relative(face.getClockWise()), front.relative(face.getCounterClockWise()),
				front.relative(face), front.relative(face).relative(face.getClockWise()), front.relative(face).relative(face.getCounterClockWise())};
		for (BlockPos at : tries) {
			if (level.getBlockState(at).isAir() && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP)) {
				return at;
			}
		}
		return null;
	}

	/** Someone picked up the door's note: it is read out, and a copy goes in the pocket unless one is there already. */
	static void readNote(ServerPlayer player) {
		for (int i = 1; i <= NOTE_LINES; i++) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.door_note.line" + i)
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			var content = inventory.getItem(i).get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
			if (content != null && StoryBlocks.DoorNote.TITLE.equals(content.title().raw())) return;
		}
		net.minecraft.world.item.ItemStack note = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WRITTEN_BOOK);
		java.util.List<net.minecraft.server.network.Filterable<Component>> pages = java.util.List.of(
				net.minecraft.server.network.Filterable.passThrough(Component.translatable("book.noclip_backrooms.door_note.page1")),
				net.minecraft.server.network.Filterable.passThrough(Component.translatable("book.noclip_backrooms.door_note.page2")));
		note.set(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT, new net.minecraft.world.item.component.WrittenBookContent(
				net.minecraft.server.network.Filterable.passThrough(StoryBlocks.DoorNote.TITLE), "?", 0, pages, true));
		note.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.translatable("item.noclip_backrooms.door_note"));
		if (!inventory.add(note)) player.drop(note, false);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.door_note.kept").withStyle(ChatFormatting.DARK_GRAY));
	}

	/** Lines of the note read out in the chat (message.noclip_backrooms.door_note.line1..). */
	static final int NOTE_LINES = 4;
}
