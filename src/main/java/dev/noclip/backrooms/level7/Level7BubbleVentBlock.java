package dev.noclip.backrooms.level7;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * B14 a crack in the abyss floor that bubbles from nowhere (Wikidot: bubble strings rising from unknown places): a
 * steady string of bubbles climbing a dozen blocks, now and then a burst.
 */
public final class Level7BubbleVentBlock extends Block {
	public Level7BubbleVentBlock(Properties properties) {
		super(properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		int n = random.nextInt(8) == 0 ? 10 : 2;
		for (int i = 0; i < n; i++) {
			level.addParticle(ParticleTypes.BUBBLE, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 1.05 + random.nextDouble() * 4,
					pos.getZ() + 0.3 + random.nextDouble() * 0.4, (random.nextDouble() - 0.5) * 0.02, 0.15 + random.nextDouble() * 0.1,
					(random.nextDouble() - 0.5) * 0.02);
		}
	}
}
