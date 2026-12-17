package dev.noclip.backrooms.level12;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.BlockHitResult;

/** Level 12's door, the room's and the one out in the white: no hand opens it; trying it is a step of the way out. */
public class Level12DoorBlock extends DoorBlock {
	public Level12DoorBlock(BlockSetType type, Properties properties) {
		super(type, properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer sp && Level12.is(level)) {
			Level12Escape.door(sp, state.getValue(HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER ? pos : pos.below());
		}
		return InteractionResult.SUCCESS;
	}
}
