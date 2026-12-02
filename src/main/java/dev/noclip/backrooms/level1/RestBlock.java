package dev.noclip.backrooms.level1;

import dev.noclip.backrooms.core.LongBedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A cot or bedroll in a settlement. Lying down on it means settling there: from then on you wake up here instead of at
 * home, until M.E.G. takes you home from here or you sleep somewhere else (core.trip.Trips).
 */
final class RestBlock extends LongBedBlock {
	private final String settlement;

	RestBlock(Properties properties, double height, boolean alongX, String settlement) {
		super(properties, height, alongX);
		this.settlement = settlement;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
		// Outposts have no beds (the user, 2026-12-01): one settles in a bed at an organisation's headquarters.
		level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.6F, 0.7F);
		serverPlayer.sendOverlayMessage(Component.translatable("message.noclip_backrooms.settle_at_headquarters"));
		return InteractionResult.SUCCESS;
	}
}
