package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Settlement field desk / workbench / medical rack:
 * variant 0 = tactical reception / leader desk,
 * variant 1 = Hammotz tailor sewing bench,
 * variant 2 = medical supply rack.
 */
public class Level8FieldDeskBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level8FieldDeskBlock> CODEC = simpleCodec(Level8FieldDeskBlock::new);
	public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 2);
	private static final VoxelShape FULL = Block.box(0, 0, 0, 16, 16, 16);
	private static final VoxelShape[] DESK_SHAPES = new VoxelShape[] {
			Level8PropBlock.rotateShape(Direction.SOUTH, 0, 0, 1, 16, 15, 15),
			Level8PropBlock.rotateShape(Direction.WEST, 0, 0, 1, 16, 15, 15),
			Level8PropBlock.rotateShape(Direction.NORTH, 0, 0, 1, 16, 15, 15),
			Level8PropBlock.rotateShape(Direction.EAST, 0, 0, 1, 16, 15, 15)
	};

	public Level8FieldDeskBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(VARIANT, 0));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, VARIANT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(VARIANT) == 2 ? FULL : DESK_SHAPES[state.getValue(FACING).get2DDataValue()];
	}
}
