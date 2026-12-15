package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Waterproof tent canvas roof/canopy (orange or olive green). */
public class Level8TentCanvasBlock extends Block {
	public static final MapCodec<Level8TentCanvasBlock> CODEC = simpleCodec(Level8TentCanvasBlock::new);
	public static final BooleanProperty GREEN = BooleanProperty.create("green");
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 10, 16);

	public Level8TentCanvasBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(GREEN, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(GREEN);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}
}
