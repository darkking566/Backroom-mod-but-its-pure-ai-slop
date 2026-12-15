package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The 3x2 M.E.G. fluorescent yellow-green welcome signboard on the entrance pool's north shore (part 0..2 bottom
 * west-to-east, 3..5 top west-to-east). Recessed from the south face so ExitSigns' text sits cleanly in front.
 */
public class Level8WelcomeSignBlock extends Block {
	public static final MapCodec<Level8WelcomeSignBlock> CODEC = simpleCodec(Level8WelcomeSignBlock::new);
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 5);
	private static final VoxelShape SHAPE = Block.box(0, 0, 10, 16, 16, 15);

	public Level8WelcomeSignBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(PART, 0));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PART);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}
}
