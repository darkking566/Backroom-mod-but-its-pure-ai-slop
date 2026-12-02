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
		// The Trader's Keep's bedrolls belong to its own people, and any bed a camp's person is on or heading to is theirs.
		if (level instanceof net.minecraft.server.level.ServerLevel server && (Residents.inKeep(server, pos) || CampLife.reserved(server, pos, state))) {
			serverPlayer.sendOverlayMessage(Component.translatable("message.noclip_backrooms.bedroll_taken"));
			return InteractionResult.SUCCESS;
		}
		// Where the player stands, beside the cot: always somewhere a player fits.
		LevelData.RespawnData spot = LevelData.RespawnData.of(level.dimension(), serverPlayer.blockPosition(), serverPlayer.getYRot(), 0);
		dev.noclip.backrooms.core.trip.Trips.settle(serverPlayer, spot);
		level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
		serverPlayer.sendOverlayMessage(Component.translatable("message.noclip_backrooms.settled",
				Component.translatable("settlement.noclip_backrooms." + settlement)));
		return InteractionResult.SUCCESS;
	}
}
