package dev.noclip.backrooms.level10;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A small iron cook stove: a farmhouse kitchen's, or the story barn's, knocked over on its side (四.7). */
public class Level10StoveBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level10StoveBlock> CODEC = simpleCodec(Level10StoveBlock::new);
	public static final BooleanProperty TIPPED = BooleanProperty.create("tipped");
	private static final VoxelShape STANDING = Block.box(1, 0, 2, 15, 15, 14), ON_SIDE = Block.box(0, 0, 1, 16, 10, 15);

	public Level10StoveBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TIPPED, false));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, TIPPED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(TIPPED) ? ON_SIDE : STANDING;
	}
}
