package dev.noclip.backrooms.level12;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The way out of Level 12 (docs/5-樓層/019-Level12-矩陣.md 四.2, 四.3; 原文's steps, the times shortened by 決策 1):
 * sit in the room's chair for {@link #SIT} ticks, try the room's door (locked), find the same door out in the white and
 * go through it (back into the room), wait {@link #WAIT} ticks, try the room's door again: three times in four it opens,
 * for {@link #OPEN} ticks, onto one of the shallower levels; anyone who walks through then goes there (決策 6). Out of
 * order, it is as if nothing was done. Each player's own progress; no words, only sounds.
 */
final class Level12Escape {
	static final int SIT = 90 * 20, WAIT = 5 * 60 * 20, OPEN = 6 * 20, KNOCK_AT = 150 * 20;
	/** 決策 4: a quarter of the time the door stays locked anyway. */
	static final double OPENS = 0.75;
	/** 原文's eight; only those already open are drawn (決策 4). */
	static final List<String> DESTINATIONS = List.of("1", "4", "10", "13", "19", "23", "25", "34", "287");

	enum Phase {
		/** Nothing done yet (or undone). */
		START,
		/** Sat long enough; next, the room's door. */
		SAT,
		/** Tried the room's door; next, the door out in the white. */
		TRIED,
		/** Back through the other door; wait, then the room's door again. */
		RETURNED
	}

	enum Step {
		SAT_ENOUGH, ROOM_DOOR, OUTER_DOOR
	}

	/**
	 * Where a step leads (pure, 四.3): the expected step moves on, anything out of order starts over. Sitting again, or
	 * trying the locked door again, changes nothing.
	 */
	static Phase next(Phase phase, Step step) {
		return switch (step) {
			case SAT_ENOUGH -> phase == Phase.START ? Phase.SAT : phase;
			case ROOM_DOOR -> phase == Phase.SAT || phase == Phase.TRIED ? Phase.TRIED : Phase.START;
			case OUTER_DOOR -> phase == Phase.TRIED ? Phase.RETURNED : Phase.START;
		};
	}

	/**
	 * After the room's door stayed locked: still waiting keeps the wait (trying early loses nothing); after the full wait
	 * the door's quarter of refusals means all over again; before that, an ordinary step.
	 */
	static Phase afterLocked(Phase phase, int waited) {
		if (phase == Phase.RETURNED) return waited < WAIT ? Phase.RETURNED : Phase.START;
		return next(phase, Step.ROOM_DOOR);
	}

	/** Whether the room's door opens when tried in RETURNED after waiting {@code waited} ticks, on a roll in [0, 1). */
	static boolean opens(int waited, double roll) {
		return waited >= WAIT && roll < OPENS;
	}

	/** The destination for a roll in [0, 1) among those open, or null when none is. */
	static @Nullable String destination(Set<String> open, double roll) {
		List<String> can = DESTINATIONS.stream().filter(open::contains).toList();
		return can.isEmpty() ? null : can.get(Math.min(can.size() - 1, (int) (roll * can.size())));
	}

	static final class Progress {
		Phase phase = Phase.START;
		int sat;
		int returnedAt;
		/** 四.7 #4: the knock, at most once a wait. */
		boolean knocked;
		@Nullable UUID seat;
	}

	/** The room's door standing open in one opening of the level: until when, and to where. */
	record Opening(int until, String to) {
	}

	private static final Map<UUID, Progress> PROGRESS = ServerState.track(new HashMap<>());
	private static final Map<ResourceKey<Level>, Opening> OPENINGS = ServerState.track(new HashMap<>());

	private Level12Escape() {
	}

	static void register() {
		PlayerTicks.register(Level12Escape::tick);
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
			if (Level12.is(origin) && !Level12.is(destination)) forget(player);
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((old, player, alive) -> forget(old));
		ServerPlayerEvents.LEAVE.register(Level12Escape::forget);
	}

	static @Nullable Progress peek(ServerPlayer player) {
		return PROGRESS.get(player.getUUID());
	}

	static Progress progress(ServerPlayer player) {
		return PROGRESS.computeIfAbsent(player.getUUID(), u -> new Progress());
	}

	private static void forget(ServerPlayer player) {
		Progress p = PROGRESS.remove(player.getUUID());
		if (p != null && p.seat != null && player.level() instanceof ServerLevel level) {
			Entity seat = level.getEntity(p.seat);
			if (seat != null) seat.discard();
		}
	}

	/** Right-click on the room's chair: sit down on an unseen seat (Display entities carry riders and draw nothing). */
	static void sit(ServerPlayer player, BlockPos chair) {
		if (player.isPassenger() || !(player.level() instanceof ServerLevel level)) return;
		Display.ItemDisplay seat = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		seat.setPos(chair.getX() + 0.5, chair.getY() + SEAT_Y, chair.getZ() + 0.5);
		level.addFreshEntity(seat);
		if (!player.startRiding(seat, true, true)) {
			seat.discard();
			return;
		}
		Progress p = progress(player);
		p.seat = seat.getUUID();
		p.sat = 0;
	}

	/** How high above the chair's block the seat stands: a rider's hips sit at the seat entity, the chair's seat is 9 px up. */
	static final double SEAT_Y = 0.55;

	/** Right-click on an l12 door: the room's one, or the one out in the white. */
	static void door(ServerPlayer player, BlockPos pos) {
		if (!(player.level() instanceof ServerLevel level) || !Level12.is(level)) return;
		boolean room = Level12ChunkGenerator.inRoom(pos.getX(), pos.getZ());
		Progress p = progress(player);
		if (!room) {
			// it does not open: you are simply on the other side of the room's door, back inside
			p.phase = next(p.phase, Step.OUTER_DOOR);
			if (p.phase == Phase.RETURNED) {
				p.returnedAt = level.getServer().getTickCount();
				p.knocked = false;
			}
			player.stopRiding();
			player.teleportTo(level, Level12ChunkGenerator.DOOR_X + 0.5, Level12ChunkGenerator.FLOOR + 1, Level12ChunkGenerator.DOOR_Z - 1 + 0.5,
					Set.of(), 180, 0, true);
			player.setDeltaMovement(Vec3.ZERO);
			level.playSound(null, player.blockPosition(), SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 0.9F);
			return;
		}
		if (OPENINGS.containsKey(level.dimension())) return;
		tryRoomDoor(player, level, level.getRandom().nextDouble(), level.getRandom().nextDouble());
	}

	/** Trying the room's door with two rolls (opens, which way): the test drives this directly. */
	static boolean tryRoomDoor(ServerPlayer player, ServerLevel level, double roll, double which) {
		Progress p = progress(player);
		int now = level.getServer().getTickCount();
		String to = p.phase == Phase.RETURNED && opens(now - p.returnedAt, roll) ? destination(LevelExits.openLevels(), which) : null;
		BlockPos lower = new BlockPos(Level12ChunkGenerator.DOOR_X, Level12ChunkGenerator.FLOOR + 1, Level12ChunkGenerator.DOOR_Z);
		if (to == null) {
			// locked: the handle gives, the bolt does not
			p.phase = afterLocked(p.phase, now - p.returnedAt);
			level.playSound(null, lower, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 1.6F);
			return false;
		}
		p.phase = Phase.START;
		BlockState state = level.getBlockState(lower);
		if (state.getBlock() instanceof DoorBlock door) door.setOpen(null, level, state, lower, true);
		OPENINGS.put(level.dimension(), new Opening(now + OPEN, to));
		return true;
	}

	static @Nullable Opening opening(ServerLevel level) {
		return OPENINGS.get(level.dimension());
	}

	static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level12.is(level)) return;
		Progress p = PROGRESS.get(player.getUUID());
		if (p != null && p.seat != null) {
			Entity seat = level.getEntity(p.seat);
			if (seat == null || player.getVehicle() != seat) {
				if (seat != null) seat.discard();
				p.seat = null;
				p.sat = 0;
			} else if (++p.sat == SIT) {
				p.phase = next(p.phase, Step.SAT_ENOUGH);
				// 四.2: the edge of sight whitens for a moment and the hum stops a beat; no words
				level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.AMBIENT, 0.4F, 0.5F);
			}
		}
		// 四.7 #4: partway through the wait, two knocks on the room's door from outside, where there is nothing
		if (p != null && p.phase == Phase.RETURNED && !p.knocked && level.getServer().getTickCount() - p.returnedAt >= KNOCK_AT) {
			p.knocked = true;
			level.playSound(null, new BlockPos(Level12ChunkGenerator.DOOR_X, Level12ChunkGenerator.FLOOR + 1, Level12ChunkGenerator.DOOR_Z + 1),
					Level12Events.KNOCK, SoundSource.BLOCKS, 0.9F, 1.0F);
		}
		Opening open = OPENINGS.get(level.dimension());
		if (open == null) return;
		BlockPos lower = new BlockPos(Level12ChunkGenerator.DOOR_X, Level12ChunkGenerator.FLOOR + 1, Level12ChunkGenerator.DOOR_Z);
		if (level.getServer().getTickCount() >= open.until()) {
			OPENINGS.remove(level.dimension());
			BlockState state = level.getBlockState(lower);
			if (state.getBlock() instanceof DoorBlock door) door.setOpen(null, level, state, lower, false);
			return;
		}
		// through the doorway: in it, or past it outside the south wall
		if (Math.abs(player.getX() - (lower.getX() + 0.5)) < 0.9 && player.getZ() > lower.getZ() - 0.2 && player.getZ() < lower.getZ() + 2) {
			LevelExits.use(player, open.to());
		}
	}
}
