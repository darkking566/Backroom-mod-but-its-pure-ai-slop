package dev.noclip.backrooms.level5;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Multi-block Level 5 hotel furniture/equipment rendered via a high-detail Blender 3D .obj mesh
 * on the part=0 master cell while inheriting Level5BigBlock's multi-cell footprint & breaking behavior.
 */
final class Level5BlenderPropBlock extends Level5BigBlock implements EntityBlock {
	Level5BlenderPropBlock(Properties properties, int width, int depth, int top) {
		super(properties, width, depth, top);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) == 0 ? new Level5PropBlockEntity(pos, state) : null;
	}
}
