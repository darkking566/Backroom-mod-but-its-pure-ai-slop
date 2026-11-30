package dev.noclip.backrooms.core.anchor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The pedestal a reality anchor core rests on (AnchorCores): dark stone, a glowing core over it while it is there,
 * humming and shedding sparks to whoever comes near. Right-click to take the core. It cannot be broken.
 */
public final class AnchorPedestalBlock extends Block {
	public static final BooleanProperty CORE = BooleanProperty.create("core");
	/** Which core (AnchorCores.Site): its colour. */
	public static final IntegerProperty SITE = IntegerProperty.create("site", 0, 2);
	private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

	AnchorPedestalBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(CORE, false).setValue(SITE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CORE, SITE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel server) {
			AnchorCores.take(serverPlayer, server, pos, state);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(CORE)) return;
		double x = pos.getX() + 0.5, y = pos.getY() + 0.85, z = pos.getZ() + 0.5;
		for (int i = 0; i < 2; i++) {
			level.addParticle(ParticleTypes.END_ROD, x + (random.nextDouble() - 0.5) * 0.8, y + random.nextDouble() * 0.6,
					z + (random.nextDouble() - 0.5) * 0.8, 0, 0.02 + random.nextDouble() * 0.03, 0);
		}
		if (random.nextInt(12) == 0) {
			level.playLocalSound(x, y, z, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.9F, 0.55F + random.nextFloat() * 0.1F, false);
		}
	}
}
