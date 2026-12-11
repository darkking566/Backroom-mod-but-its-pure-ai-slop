package dev.noclip.backrooms.level9;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.BlockHitResult;

/** The burnt-out house's cellar door (Fandom → Level 84): opening it, the stairs below do not go to a cellar. */
public class Level9CellarDoorBlock extends TrapDoorBlock {
	public Level9CellarDoorBlock(BlockSetType type, Properties properties) {
		super(type, properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!state.getValue(OPEN) && player instanceof ServerPlayer sp && Level9.is(level)) {
			dev.noclip.backrooms.core.LevelExits.use(sp, "84");
		}
		return super.useWithoutItem(state, level, pos, player, hit);
	}
}
