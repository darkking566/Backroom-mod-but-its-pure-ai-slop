package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.props.SunkenBigPropBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** B22 micro-event #08: turn the rusted valve and the engine room's lower deck drains for half a minute (loud). */
public final class Level7DrainValveBlock extends SunkenBigPropBlock {
	static final int DRY_TICKS = 600, LOUD_RANGE = 48;

	public Level7DrainValveBlock(Properties properties) {
		super(properties, 1, 1, 16);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server && !server.getBlockTicks().hasScheduledTick(pos, this) && Level7Ship.drain(server, pos, true)) {
			server.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.4F, 0.5F);
			server.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.6F, 0.5F);
			server.scheduleTick(pos, this, DRY_TICKS);
			Level7Thing.hear(server, Vec3.atCenterOf(pos), LOUD_RANGE);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (Level7Ship.drain(level, pos, false)) level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.6F, 0.5F);
	}
}
