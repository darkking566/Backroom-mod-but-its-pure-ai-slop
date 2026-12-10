package dev.noclip.backrooms.level9;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A porch light by the front door, on the wall behind it (FACING points away from the wall). Mostly off (二.3); B08's watch turns them on. */
public class Level9PorchLightBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level9PorchLightBlock> CODEC = simpleCodec(Level9PorchLightBlock::new);
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	private static final Map<Direction, VoxelShape> SHAPES = Map.of(
			Direction.NORTH, Block.box(5, 3, 11, 11, 12, 16), Direction.SOUTH, Block.box(5, 3, 0, 11, 12, 5),
			Direction.WEST, Block.box(11, 3, 5, 16, 12, 11), Direction.EAST, Block.box(0, 3, 5, 5, 12, 11));

	public Level9PorchLightBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}
}
