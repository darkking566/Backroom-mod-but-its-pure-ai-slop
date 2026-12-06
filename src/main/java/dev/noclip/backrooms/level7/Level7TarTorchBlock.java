package dev.noclip.backrooms.level7;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The fortress's light (lamp states table: tar torches): a stake wrapped in tar-soaked rag, smoky and low. */
public final class Level7TarTorchBlock extends Block {
	public static final MapCodec<Level7TarTorchBlock> CODEC = simpleCodec(Level7TarTorchBlock::new);
	private static final VoxelShape SHAPE = Block.box(6, 0, 6, 10, 15, 10);

	public Level7TarTorchBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		double x = pos.getX() + 0.5, y = pos.getY() + 1.0, z = pos.getZ() + 0.5;
		level.addParticle(ParticleTypes.LARGE_SMOKE, x, y + 0.1, z, 0, 0.02, 0);
		if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.FLAME, x, y - 0.05, z, 0, 0.005, 0);
	}
}
