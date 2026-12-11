package dev.noclip.backrooms.level10;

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

/**
 * A piece of Level 10's furniture or field gear with a shape of its own (drawn facing north) turned to face its way:
 * the tool rack, the notice board, a trough, the cart, a milk can, a feed sack, the burnt pot, the dog's bowl, posts.
 */
public class Level10PropBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level10PropBlock> CODEC = simpleCodec(p -> new Level10PropBlock(p, Block.box(0, 0, 0, 16, 16, 16)));
	private final Map<Direction, VoxelShape> shapes;

	public Level10PropBlock(Properties properties, VoxelShape north) {
		super(properties);
		shapes = Shapes.rotateHorizontal(north);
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
}
