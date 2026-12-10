package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.Cold;
import dev.noclip.backrooms.core.LongBedBlock;
import dev.noclip.backrooms.core.gravity.Gravity;
import dev.noclip.backrooms.core.people.Camps;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A cot in a Level 8 camp (the Empty Nest's sick bay first, B12): the camp's people sleep in it; a player lying down
 * warms through (Level8Survival.sleep: only with the floor down, not when frozen past waking). It never settles you:
 * one settles at a headquarters bed (the user, 2026-12-01).
 * <p>shortcut: resting is instant. The Empty Nest's cots ask nothing back; the bonfire community's want the keeper's work
 * done first (B14).
 */
final class Level8CotBlock extends LongBedBlock {
	Level8CotBlock(Properties properties) {
		super(properties, 6, true);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		String key;
		boolean bonfire = Level8Outpost.BONFIRE.contains(pos);
		if (Camps.reserved(server, pos, state)) {
			key = "message.noclip_backrooms.l8_cot.taken";
		} else if (bonfire && !Level8Bonfire.lodged(server, serverPlayer)) {
			// The bonfire community's bunks are earned (Level8Bonfire: the keeper's work).
			key = "message.noclip_backrooms.l8_cot.work_first";
		} else {
			key = switch (Level8Survival.sleep(Gravity.of(serverPlayer), Cold.get(serverPlayer))) {
				case NOT_DOWN -> "message.noclip_backrooms.l8_cot.not_down";
				case TOO_COLD -> "message.noclip_backrooms.l8_cot.too_cold";
				case OK -> {
					Cold.set(serverPlayer, 0.0);
					if (bonfire) Level8Bonfire.slept(server, serverPlayer);
					yield "message.noclip_backrooms.l8_cot.rest";
				}
			};
		}
		level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.6F, 0.8F);
		serverPlayer.sendOverlayMessage(Component.translatable(key));
		return InteractionResult.SUCCESS;
	}
}
