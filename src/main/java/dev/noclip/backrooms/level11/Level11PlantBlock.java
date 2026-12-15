package dev.noclip.backrooms.level11;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Shrubs and tall grass in Level 11's parks and verges; they stand on anything solid (the park's own grass block). */
public class Level11PlantBlock extends VegetationBlock {
	public static final MapCodec<Level11PlantBlock> CODEC = simpleCodec(Level11PlantBlock::new);
	private static final VoxelShape SHAPE = Block.column(12, 0, 13);

	public Level11PlantBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends VegetationBlock> codec() {
		return CODEC;
	}

	@Override
	protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
		return state.isFaceSturdy(level, pos, net.minecraft.core.Direction.UP);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}
}
