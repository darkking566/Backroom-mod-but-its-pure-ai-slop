package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.props.SunkenBigPropBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** B15 the rusted car drifting in the twilight water (Fandom): open its door and you are in Level Tau. */
public final class Level7ExitCarBlock extends SunkenBigPropBlock {
	public Level7ExitCarBlock(Properties properties) {
		super(properties, 3, 2, 26);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer) LevelExits.use(serverPlayer, "tau");
		return InteractionResult.SUCCESS;
	}
}
