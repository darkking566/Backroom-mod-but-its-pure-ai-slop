package dev.noclip.backrooms.level13;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.level13.Level13Plan.Band;
import dev.noclip.backrooms.level13.Level13Plan.ElevatorState;
import dev.noclip.backrooms.level13.Level13Plan.Zone;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Inconsistent four-state elevator interaction for Level 13 (docs/5-樓層/019b-Level13-溫水煮青蛙.md 四.3):
 * WORKING cycles between 277F / 283F / 290F / 144F / 1F (or floor +1 while sneaking, and 1F->70 downward),
 * OUT_OF_ORDER refuses, GLITCHY drops the passenger onto a random wrong floor across bands, and JAMMED scrapes shut.
 */
public final class Level13Elevator {
	public record Stop(Band band, int story) {
		public int floorNumber() {
			return band.floorNumber(story);
		}
	}

	public static final List<Stop> TOWER_STOPS = List.of(
			new Stop(Band.HIGH, Level13Plan.storyForFloor(Band.HIGH, 277)),
			new Stop(Band.HIGH, Level13Plan.storyForFloor(Band.HIGH, 283)),
			new Stop(Band.HIGH, Level13Plan.STORIES - 1), // 290F
			new Stop(Band.MID, 4), // 144F
			new Stop(Band.GROUND, 0) // 1F
	);

	private static final Map<UUID, Long> LAST_USE = ServerState.track(new HashMap<>());

	private Level13Elevator() {
	}

	public static void register() {
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || !(world instanceof ServerLevel level)
					|| !Level13.is(level) || !(player instanceof ServerPlayer sp)) {
				return InteractionResult.PASS;
			}
			BlockPos pos = hit.getBlockPos();
			BlockState clicked = level.getBlockState(pos);
			if (!clicked.is(Level13Blocks.DOOR_ELEVATOR) && !clicked.is(Level13Blocks.ELEVATOR_FRAME)) {
				return InteractionResult.PASS;
			}
			int lx = Math.floorMod(pos.getX(), Level13Plan.CELL);
			int lz = Math.floorMod(pos.getZ(), Level13Plan.CELL);
			if (Level13Plan.zoneAt(lx, lz) != Zone.ELEVATOR) {
				return InteractionResult.PASS;
			}
			return use(sp, level, pos);
		});
	}

	public static Stop nextStop(Band currentBand, int currentStory, boolean sneak) {
		if (sneak) {
			int next = (currentStory + 1) % Level13Plan.STORIES;
			return new Stop(currentBand, next);
		}
		for (int i = 0; i < TOWER_STOPS.size(); i++) {
			Stop s = TOWER_STOPS.get(i);
			if (s.band() == currentBand && s.story() == currentStory) {
				return TOWER_STOPS.get((i + 1) % TOWER_STOPS.size());
			}
		}
		return TOWER_STOPS.getFirst();
	}

	/** Executes elevator interaction directly (also callable by gametests). */
	public static InteractionResult use(ServerPlayer player, ServerLevel level, BlockPos pos) {
		long now = level.getGameTime();
		if (now - LAST_USE.getOrDefault(player.getUUID(), -999L) < 20L) {
			return InteractionResult.SUCCESS;
		}
		LAST_USE.put(player.getUUID(), now);

		long seed = Level13ChunkGenerator.planSeed(level.getChunkSource().randomState());
		int cellX = Level13Plan.cellOf(pos.getX());
		int cellZ = Level13Plan.cellOf(pos.getZ());
		ElevatorState state = Level13Plan.elevatorState(seed, cellX, cellZ);
		Band curBand = Level13Plan.bandAt(pos.getX());
		int curStory = Level13Plan.storyFromY(pos.getY());

		switch (state) {
			case OUT_OF_ORDER -> {
				level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 0.65F);
				player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l13.elevator.out_of_order")
						.withStyle(ChatFormatting.GRAY));
			}
			case JAMMED -> {
				level.playSound(null, pos, Level13Events.elevatorMoveSound(), SoundSource.BLOCKS, 0.75F, 0.85F);
				if (!player.isCreative() && !player.isSpectator()) {
					PlayerRpg.drainSanity(player, 3.0F);
				}
				player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l13.elevator.jammed")
						.withStyle(ChatFormatting.DARK_RED));
			}
			case GLITCHY -> {
				level.playSound(null, pos, Level13Events.elevatorMoveSound(), SoundSource.BLOCKS, 0.65F, 0.85F);
				Band[] bands = Band.values();
				Band targetBand = bands[(int) (Math.abs(seed ^ now ^ cellX) % bands.length)];
				int targetStory = (int) (Math.abs(pos.getX() + pos.getZ() + now) % Level13Plan.STORIES);
				Level13Travel.teleportToStory(player, level, targetBand, targetStory);
				level.playSound(null, player.blockPosition(), Level13Events.elevatorBellSound(), SoundSource.BLOCKS, 0.75F, 0.85F);
				player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l13.elevator.glitchy",
						targetBand.floorNumber(targetStory)).withStyle(ChatFormatting.GOLD));
			}
			case WORKING -> {
				if (player.isShiftKeyDown() && curBand == Band.GROUND && curStory == 0) {
					level.playSound(null, pos, Level13Events.elevatorMoveSound(), SoundSource.BLOCKS, 0.7F, 0.9F);
					LevelExits.use(player, "70");
					return InteractionResult.SUCCESS;
				}
				level.playSound(null, pos, Level13Events.elevatorMoveSound(), SoundSource.BLOCKS, 0.65F, 1.0F);
				Stop next = nextStop(curBand, curStory, player.isShiftKeyDown());
				Level13Travel.teleportToStory(player, level, next.band(), next.story());
				level.playSound(null, player.blockPosition(), Level13Events.elevatorBellSound(), SoundSource.BLOCKS, 0.8F, 1.0F);
				player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l13.elevator.arrived",
						next.floorNumber()).withStyle(ChatFormatting.AQUA));
			}
		}
		return InteractionResult.SUCCESS;
	}
}
