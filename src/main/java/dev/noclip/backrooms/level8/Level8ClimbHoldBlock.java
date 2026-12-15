package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Natural chipped-rock handhold on vertical cliff walls in VERTICAL_SHAFT caves (Phase 3).
 * Tagged {@code minecraft:climbable}; {@link #FACING} points out from the wall into cave air.
 */
public class Level8ClimbHoldBlock extends Block {
	public static final MapCodec<Level8ClimbHoldBlock> CODEC = simpleCodec(Level8ClimbHoldBlock::new);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	private static final Map<Direction, VoxelShape> SHAPES = Map.of(
			Direction.NORTH, Block.box(2, 1, 14, 14, 15, 16),
			Direction.SOUTH, Block.box(2, 1, 0, 14, 15, 2),
			Direction.WEST, Block.box(14, 1, 2, 16, 15, 14),
			Direction.EAST, Block.box(0, 1, 2, 2, 15, 14),
			Direction.UP, Block.box(2, 0, 2, 14, 2, 14),
			Direction.DOWN, Block.box(2, 14, 2, 14, 16, 14));

	public Level8ClimbHoldBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getClickedFace());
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
		return SHAPES.get(state.getValue(FACING));
	}
}
