package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.level5.Level5Plan.ZoneKind;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side logic for Level 5's 1-382 brass grille elevators:
 * - Floor 0: exits to Level 3 ("Electrical Station")
 * - Floors 1..12: transports the player to a Lift Lobby in another region of Level 5
 * - Floors 13..382: warns once; pressing again within 30s applies fatal damage handled by BackroomsDeath
 */
final class Level5Elevator {
	private static final int WARN_TICKS = 20 * 30;
	private static final Map<UUID, Integer> WARNED_UNTIL = new HashMap<>();
	private static final Set<UUID> VISITED_FLOOR_7 = java.util.concurrent.ConcurrentHashMap.newKeySet();
	private static final int[][] FLOOR_OFFSETS = {
			{1, 0}, {-1, 0}, {0, 1}, {0, -1},
			{1, 1}, {-1, 1}, {1, -1}, {-1, -1},
			{2, 0}, {-2, 0}, {0, 2}, {0, -2}
	};

	private Level5Elevator() {
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(Level5ElevatorPayload.Open.TYPE, Level5ElevatorPayload.Open.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Level5ElevatorPayload.Select.TYPE, Level5ElevatorPayload.Select.STREAM_CODEC);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			WARNED_UNTIL.clear();
			VISITED_FLOOR_7.clear();
		});
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp) || !(world instanceof ServerLevel level)
					|| !Level5.is(level) || !level.getBlockState(hit.getBlockPos()).is(Level5Blocks.HOTEL_BRASS_GATE)) {
				return InteractionResult.PASS;
			}
			long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
			if (!isLiftBay(seed, hit.getBlockPos())) return InteractionResult.PASS;
			openPanel(sp, hit.getBlockPos());
			return InteractionResult.SUCCESS;
		});
		ServerPlayNetworking.registerGlobalReceiver(Level5ElevatorPayload.Select.TYPE, (payload, ctx) -> {
			ServerPlayer player = ctx.player();
			ctx.server().execute(() -> handleSelect(player, payload.pos(), payload.floor()));
		});
	}

	/** A brass grille set into a lift lobby wall (not one of the many brass railings elsewhere). */
	static boolean isLiftBay(long seed, BlockPos pos) {
		Level5Layout.Tile tile = Level5Layout.tile(seed, pos.getX(), pos.getZ());
		return tile.zone() == ZoneKind.LIFT_LOBBY && tile.kind() == Level5Layout.Kind.WALL
				&& Level5ChunkGenerator.blockAt(seed, pos.getX(), pos.getY(), pos.getZ()).is(Level5Blocks.HOTEL_BRASS_GATE);
	}

	static boolean isWarned(ServerPlayer player) {
		Integer until = WARNED_UNTIL.get(player.getUUID());
		return until != null && player.level().getServer().getTickCount() <= until;
	}

	static boolean hasVisitedFloor7(ServerPlayer player) {
		return VISITED_FLOOR_7.contains(player.getUUID());
	}

	static void openPanel(ServerPlayer player, BlockPos pos) {
		ServerPlayNetworking.send(player, new Level5ElevatorPayload.Open(pos, isWarned(player)));
	}

	static void handleSelect(ServerPlayer player, BlockPos pos, int floor) {
		if (!Level5.is(player.level()) || !(player.level() instanceof ServerLevel level)) return;
		if (player.blockPosition().distSqr(pos) > 12 * 12) return;

		if (floor == 0) {
			WARNED_UNTIL.remove(player.getUUID());
			level.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.85F, 1.05F);
			level.playSound(null, pos, Level5Sounds.ELEVATOR_BELL, SoundSource.BLOCKS, 0.85F, 1.0F);
			LevelExits.use(player, Level5Exit.ELEVATOR_3.level);
			return;
		}

		if (floor >= 1 && floor <= 12) {
			WARNED_UNTIL.remove(player.getUUID());
			if (floor == 7) VISITED_FLOOR_7.add(player.getUUID());
			int curRx = Math.floorDiv(pos.getX(), Level5Plan.SIZE);
			int curRz = Math.floorDiv(pos.getZ(), Level5Plan.SIZE);
			int[] off = FLOOR_OFFSETS[(floor - 1) % FLOOR_OFFSETS.length];
			int dstRx = curRx + off[0];
			int dstRz = curRz + off[1];
			long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
			Level5Plan dstPlan = Level5Plan.of(seed, dstRx, dstRz);
			int targetCell = -1;
			for (int c = 0; c < Level5Plan.N * Level5Plan.N; c++) {
				if (dstPlan.zones[c] == ZoneKind.LIFT_LOBBY) {
					targetCell = c;
					break;
				}
			}
			int ci = targetCell >= 0 ? targetCell % Level5Plan.N : 7;
			int cj = targetCell >= 0 ? targetCell / Level5Plan.N : 4;
			int tx = dstRx * Level5Plan.SIZE + ci * Level5Plan.CELL + 3;
			int tz = dstRz * Level5Plan.SIZE + cj * Level5Plan.CELL + 3;
			BlockPos floorPos = new BlockPos(tx, Level5ChunkGenerator.FLOOR_Y, tz);
			level.getChunk(floorPos);
			player.stopRiding();
			player.teleportTo(level, tx + 0.5, Level5ChunkGenerator.FLOOR_Y + 1, tz + 0.5,
					Set.of(), player.getYRot(), player.getXRot(), true);
			player.setDeltaMovement(Vec3.ZERO);
			player.resetFallDistance();
			level.playSound(null, tx, Level5ChunkGenerator.FLOOR_Y + 1, tz,
					Level5Sounds.ELEVATOR_BELL, SoundSource.BLOCKS, 0.9F, 1.0F);
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.elevator_arrived", floor));
			return;
		}

		if (floor >= 13 && floor <= 382) {
			int now = level.getServer().getTickCount();
			Integer until = WARNED_UNTIL.get(player.getUUID());
			if (until == null || now > until) {
				WARNED_UNTIL.put(player.getUUID(), now + WARN_TICKS);
				level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.9F, 0.55F);
				Component msg = Component.translatable("message.noclip_backrooms.level5.elevator_warn_13")
						.withStyle(ChatFormatting.RED);
				player.sendOverlayMessage(msg);
				player.sendSystemMessage(msg);
				return;
			}
			WARNED_UNTIL.remove(player.getUUID());
			level.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.0F, 0.6F);
			level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.5F);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.level5.elevator_fatal_13")
					.withStyle(ChatFormatting.DARK_RED));
			if (!player.isCreative() && !player.isSpectator()) {
				player.invulnerableTime = 0;
				if (!player.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE)) {
					player.kill(level);
				}
			}
		}
	}
}
