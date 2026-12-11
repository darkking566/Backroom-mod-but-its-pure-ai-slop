package dev.noclip.backrooms.level10;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What grows on Level 10's ground (docs/5-樓層/017-Level10-豐裕麥田.md 二.1): ripe wheat, lodged wheat, stubble, canola,
 * meadow grass. None of it grows or spreads; it stands on the field soil, the meadow, the ruts' grass strip, the soil.
 */
public class Level10PlantBlock extends VegetationBlock {
	public static final MapCodec<Level10PlantBlock> CODEC = simpleCodec(p -> new Level10PlantBlock(p, Block.column(12, 0, 13)));
	private final VoxelShape shape;

	public Level10PlantBlock(Properties properties, VoxelShape shape) {
		super(properties);
		this.shape = shape;
	}

	@Override
	protected MapCodec<? extends VegetationBlock> codec() {
		return CODEC;
	}

	@Override
	protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
		return state.is(Level10Blocks.FIELD_SOIL) || state.is(Level10Blocks.MEADOW) || state.is(Level10Blocks.SOIL) || state.is(Level10Blocks.RUT)
				|| state.is(Level10Blocks.LAKE_MUD) || super.mayPlaceOn(state, level, pos);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shape;
	}
}
