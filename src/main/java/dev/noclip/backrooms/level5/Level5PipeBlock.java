package dev.noclip.backrooms.level5;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 3-axis Boiler Room pipe with a snug cylindrical/square collision shape along its axis. */
class Level5PipeBlock extends RotatedPillarBlock {
	private final VoxelShape shapeX;
	private final VoxelShape shapeY;
	private final VoxelShape shapeZ;

	Level5PipeBlock(Properties properties, double radiusPx) {
		super(properties);
		double lo = 8.0 - radiusPx;
		double hi = 8.0 + radiusPx;
		this.shapeX = Block.box(0, lo, lo, 16, hi, hi);
		this.shapeY = Block.box(lo, 0, lo, hi, 16, hi);
		this.shapeZ = Block.box(lo, lo, 0, hi, hi, 16);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(AXIS)) {
			case X -> shapeX;
			case Y -> shapeY;
			case Z -> shapeZ;
		};
	}
}
