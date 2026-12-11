package dev.noclip.backrooms.level9;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The signpost highway's green arrow sign (四.6) on top of its post: a plate along the road, the arrow pointing FACING,
 * the way to the city. The words (miles left) are written on it by Level9Exits.
 */
public class Level9ArrowSignBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level9ArrowSignBlock> CODEC = simpleCodec(Level9ArrowSignBlock::new);
	private static final VoxelShape ALONG_Z = Block.box(7, 2, 0, 9, 14, 16), ALONG_X = Block.box(0, 2, 7, 16, 14, 9);

	public Level9ArrowSignBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ALONG_Z : ALONG_X;
	}
}
