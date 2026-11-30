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
	static void throughDoor(ServerPlayer player) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return;
		player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 0.6F);
		player.level().playSound(null, player.blockPosition(), SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.9F, 0.8F);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.first_trip.door_locked").withStyle(ChatFormatting.GRAY));
	}
}
