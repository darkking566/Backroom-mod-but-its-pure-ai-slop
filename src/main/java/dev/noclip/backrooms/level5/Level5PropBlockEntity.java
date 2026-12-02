package dev.noclip.backrooms.level5;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** BlockEntity marker for Level 5 multi-block Blender 3D hotel props (attached to part=0 master cell). */
public final class Level5PropBlockEntity extends BlockEntity {
	public Level5PropBlockEntity(BlockPos pos, BlockState state) {
		super(Level5Blocks.PROP_BLOCK_ENTITY, pos, state);
	}
}
