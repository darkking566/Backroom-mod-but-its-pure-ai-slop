package dev.noclip.backrooms.level11;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A Level 11 block that faces a way, with a shape drawn facing north (railings, lifts, traffic lights, AC units). */
public class Level11FacingBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level11FacingBlock> CODEC = simpleCodec(p -> new Level11FacingBlock(p, Shapes.block(), false));
	private final Map<Direction, VoxelShape> shapes;
	private final boolean passable;

	/** passable: people walk through it (its shape is only for aiming). */
	public Level11FacingBlock(Properties properties, VoxelShape north, boolean passable) {
		super(properties);
		this.shapes = Shapes.rotateHorizontal(north);
		this.passable = passable;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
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
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shapes.get(state.getValue(FACING));
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return passable ? Shapes.empty() : shapes.get(state.getValue(FACING));
	}
}
