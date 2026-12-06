package dev.noclip.backrooms.level7;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * B07 rope ladder (2A): hangs from the entrance house's threshold down to the sea. A rung holds if the rope above it
 * holds, or if it is fixed to a wall like a vanilla ladder, so the whole ladder hangs from its top rung.
 */
public final class Level7RopeLadderBlock extends LadderBlock {
	public static final MapCodec<LadderBlock> CODEC = simpleCodec(Level7RopeLadderBlock::new);

	public Level7RopeLadderBlock(Properties properties) {
		super(properties);
	}

	@Override
	public MapCodec<LadderBlock> codec() {
		return CODEC;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return level.getBlockState(pos.above()).is(this) || super.canSurvive(state, level, pos);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighbor, RandomSource random) {
		if (direction == Direction.UP && !canSurvive(state, level, pos)) {
			return state.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
	}
}
