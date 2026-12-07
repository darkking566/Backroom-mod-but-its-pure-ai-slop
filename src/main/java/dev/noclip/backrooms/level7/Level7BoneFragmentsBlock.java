package dev.noclip.backrooms.level7;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * B13 white bone fragments lying on (or drifting over) the twilight ledges. Each is a source of the slow bone rain
 * (structures doc #11): chips sink past it from a few blocks above, so the rain thickens around the skeletons.
 */
public final class Level7BoneFragmentsBlock extends Block implements SimpleWaterloggedBlock {
	private static final DustParticleOptions CHIP = new DustParticleOptions(0xE4DFD0, 0.8F);
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 3, 15);

	public Level7BoneFragmentsBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.WATERLOGGED, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BlockStateProperties.WATERLOGGED);
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) != 0) return;
		level.addParticle(CHIP, pos.getX() + random.nextDouble() * 6 - 2.5, pos.getY() + 2 + random.nextDouble() * 7,
				pos.getZ() + random.nextDouble() * 6 - 2.5, 0, -0.02, 0);
	}
}
