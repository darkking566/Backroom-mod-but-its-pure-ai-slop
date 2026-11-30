package dev.noclip.backrooms.level2;

import dev.noclip.backrooms.core.LevelExits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A door to another level, set flush into a tunnel wall. PART counts up from the floor (0 is the bottom block);
 * the oversized floor-to-ceiling doors use all four. Right-click any part to go through.
 *
 * <p>A few give themselves away to whoever stands near: a piano echoes behind the door to 126, sand drifts out from
 * under the door to 101, and something drones far down the dugout to 902.
 */
final class Level2ExitBlock extends Block {
	static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);
	final Level2Exit exit;

	Level2ExitBlock(Properties properties, Level2Exit exit) {
		super(properties);
		this.exit = exit;
		registerDefaultState(stateDefinition.any().setValue(PART, 0));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer) LevelExits.use(serverPlayer, exit.level);
		return InteractionResult.SUCCESS;
	}

	/** A minor pentatonic, two octaves: note block pitches (0.5 is F#3, each semitone 2^(1/12)). */
	private static final int[] PIANO = {3, 6, 8, 10, 13, 15, 18, 20, 22};

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(PART) != 0) return;
		double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
		switch (exit) {
			case PIANO -> {
				if (random.nextInt(3) != 0) return;
				float pitch = (float) Math.pow(2, (PIANO[random.nextInt(PIANO.length)] - 12) / 12.0);
				// Muffled by the door and far off down a hall: soft, with a fainter copy an octave down for the room.
				level.playLocalSound(x, y, z, SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.BLOCKS, 0.45F, pitch, true);
				level.playLocalSound(x, y + 1, z, SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.BLOCKS, 0.15F, pitch / 2, true);
			}
			case DAWN -> {
				for (int i = 0; i < 2; i++) {
					level.addParticle(ParticleTypes.WHITE_ASH, x + (random.nextDouble() - 0.5) * 1.4, pos.getY() + 0.05,
							z + (random.nextDouble() - 0.5) * 1.4, 0, 0.01, 0);
				}
			}
			case DUGOUT -> {
				if (random.nextInt(6) == 0) {
					level.playLocalSound(x, y, z, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.5F, 0.5F + random.nextFloat() * 0.1F, true);
				}
			}
			default -> {
			}
		}
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PART);
	}
}
