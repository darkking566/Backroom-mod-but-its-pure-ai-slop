package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Industrial caged work lamp (hanging or standing, lit or dead). */
public class Level8WorkLampBlock extends Block {
	public static final MapCodec<Level8WorkLampBlock> CODEC = simpleCodec(Level8WorkLampBlock::new);
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final BooleanProperty HANGING = BlockStateProperties.HANGING;
	private static final VoxelShape HANGING_SHAPE = Block.box(4, 7, 4, 12, 16, 12);
	private static final VoxelShape STANDING_SHAPE = Block.box(4, 0, 4, 12, 9, 12);

	public Level8WorkLampBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LIT, true).setValue(HANGING, true));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT, HANGING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		boolean hanging = context.getClickedFace() == Direction.DOWN;
		return defaultBlockState().setValue(HANGING, hanging).setValue(LIT, true);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(HANGING) ? HANGING_SHAPE : STANDING_SHAPE;
	}
}
