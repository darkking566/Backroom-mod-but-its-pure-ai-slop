package dev.noclip.backrooms.level10;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The farmhouse door that hums with no draught behind it (docs/5-樓層/017-Level10-豐裕麥田.md 七.4, Wikidot → Level 5):
 * opened, it leads to the hotel.
 */
public class Level10QuietDoorBlock extends DoorBlock {
	public Level10QuietDoorBlock(BlockSetType type, Properties properties) {
		super(type, properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!state.getValue(OPEN) && player instanceof ServerPlayer sp && Level10.is(level)) {
			dev.noclip.backrooms.core.LevelExits.use(sp, "5");
		}
		return super.useWithoutItem(state, level, pos, player, hit);
	}
}
