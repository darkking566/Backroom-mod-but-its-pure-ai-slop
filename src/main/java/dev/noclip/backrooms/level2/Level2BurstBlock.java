package dev.noclip.backrooms.level2;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** The burst main of a point of interest: steam, and the moths that come to it, until the valve is shut. */
final class Level2BurstBlock extends Level2WallDetailBlock {
	Level2BurstBlock(Properties properties) {
		super(properties, 0, 0, 6, 16, 16, 16);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		Direction out = state.getValue(FACING);
		double x = pos.getX() + 0.5 + out.getStepX() * 0.1, y = pos.getY() + 0.6, z = pos.getZ() + 0.5 + out.getStepZ() * 0.1;
		level.addParticle(ParticleTypes.CLOUD, x, y, z, out.getStepX() * 0.06, 0.02, out.getStepZ() * 0.06);
		// the moths
		level.addParticle(ParticleTypes.ASH, x + random.nextDouble() - 0.5, y + random.nextDouble(), z + random.nextDouble() - 0.5, 0, 0, 0);
		if (random.nextInt(35) == 0) {
			level.playLocalSound(x, y, z, Level2Sounds.STEAM, SoundSource.BLOCKS, 0.55F, 0.9F + random.nextFloat() * 0.18F, false);
		}
	}
}
