package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The metal cabin's roof hatch (structures doc #02): opened by hand. A strong arm lifts it silently; anyone else
 * wrenches it with a rusted shriek that carries over the water ({@link #LOUD_RANGE} blocks; the Thing of Level 7
 * comes to look, Level7Thing#hear).
 */
public final class Level7HatchBlock extends TrapDoorBlock {
	/** Strength points that open it without a sound. */
	static final int QUIET_STRENGTH = 3;
	static final float LOUD_RANGE = 48.0F;

	public Level7HatchBlock(Properties properties) {
		super(BlockSetType.COPPER, properties);
	}

	static boolean quiet(int strength) {
		return strength >= QUIET_STRENGTH;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		BlockState next = state.cycle(OPEN);
		level.setBlock(pos, next, Block.UPDATE_CLIENTS | Block.UPDATE_NEIGHBORS);
		if (quiet(PlayerRpg.get(sp).strength())) {
			level.playSound(null, pos, SoundEvents.COPPER_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.15F, 0.8F);
		} else {
			level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.6F, 0.55F);
			level.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.6F, 0.5F);
			level.gameEvent(player, GameEvent.BLOCK_OPEN, pos);
			if (level instanceof net.minecraft.server.level.ServerLevel server) Level7Thing.hear(server, net.minecraft.world.phys.Vec3.atCenterOf(pos), LOUD_RANGE);
		}
		return InteractionResult.SUCCESS;
	}
}
