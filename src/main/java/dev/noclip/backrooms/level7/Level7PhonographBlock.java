package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.props.SunkenBigPropBlock;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The captain's dry-cabin brass phonograph ({@code l7_ship_phonograph}): carryable furniture ({@code KEEP})
 * that winds up and plays a warped shellac waltz record on right-click with cooldown protection.
 */
public final class Level7PhonographBlock extends SunkenBigPropBlock {
	private static final int PLAY_COOLDOWN_TICKS = 85;
	private static final Map<BlockPos, Long> LAST_PLAYED_TICK = ServerState.track(new HashMap<>());

	public Level7PhonographBlock(Properties properties) {
		super(properties, 1, 1, 15);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		long now = server.getServer().getTickCount(); // not the level's clock: a new Level 7 starts that at 0
		long prev = LAST_PLAYED_TICK.getOrDefault(pos, Long.MIN_VALUE);
		if (prev != Long.MIN_VALUE && now >= prev && now - prev < PLAY_COOLDOWN_TICKS) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l7_ship_phonograph.playing"));
			return InteractionResult.SUCCESS;
		}
		LAST_PLAYED_TICK.put(pos.immutable(), now);
		float pitch = 0.96F + server.getRandom().nextFloat() * 0.06F;
		server.playSound(null, pos, Level7Sounds.PHONOGRAPH, SoundSource.RECORDS, 0.85F, pitch);
		server.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 4, 0.25, 0.15, 0.25, 0.5);
		sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l7_ship_phonograph.play"));
		return InteractionResult.SUCCESS;
	}
}
