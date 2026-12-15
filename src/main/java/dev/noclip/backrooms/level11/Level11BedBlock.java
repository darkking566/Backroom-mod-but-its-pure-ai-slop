package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.core.LongBedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A Level 11 bed: in the capital's flats and shelter, lying down a while gives back some sanity (B26, Level11Camp). */
public final class Level11BedBlock extends LongBedBlock {
	public Level11BedBlock(Properties properties, double height, boolean alongX) {
		super(properties, height, alongX);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp) || !Level11.is(sl)
				|| Level11Bases.around(pos.getX(), pos.getZ()) != Level11Bases.Base.CAPITAL) {
			return InteractionResult.PASS;
		}
		Level11Camp.restCapitalBed(sl, sp);
		return InteractionResult.SUCCESS;
	}
}
