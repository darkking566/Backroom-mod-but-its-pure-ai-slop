package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.core.gravity.Gravity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * Level 8's stone spike ("石釘", 一.3): a thin rock point growing out of whichever face it was placed on. Landing on one
 * that points against your own gravity hurts like vanilla dripstone, whatever way your floor is.
 */
public class Level8SpikeBlock extends RodBlock {
	public static final MapCodec<Level8SpikeBlock> CODEC = simpleCodec(Level8SpikeBlock::new);

	public Level8SpikeBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
	}

	@Override
	protected MapCodec<? extends RodBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getClickedFace());
	}

	@Override
	public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
		if (state.getValue(FACING) == Gravity.of(entity).getOpposite()) {
			entity.causeFallDamage(fallDistance + 2.5, 2.0F, level.damageSources().stalagmite());
		} else {
			super.fallOn(level, state, pos, entity, fallDistance);
		}
	}
}
