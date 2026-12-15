package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.core.Cold;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.props.BigPropBlock;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The bonfire community's 2x1 hot wooden bath tub (Phase 1): once you have earned bathing from the fire keeper
 * (Level8Bonfire), right-clicking or stepping into the tub washes the cave chill away with rising steam.
 */
public class Level8BathTubBlock extends BigPropBlock {
	private static final Map<UUID, Long> LAST_WARM = ServerState.track(new HashMap<>());

	public Level8BathTubBlock(Properties properties) {
		super(properties, 2, 1, 14);
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return simpleCodec(Level8BathTubBlock::new);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		if (!Level8Bonfire.canBathe(server, sp)) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_bath.work_first"));
			return InteractionResult.SUCCESS;
		}
		bathe(server, sp, pos);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean intersects) {
		if (!(level instanceof ServerLevel server) || !(entity instanceof ServerPlayer sp)) return;
		if (!Level8Bonfire.canBathe(server, sp)) return;
		long now = server.getGameTime();
		Long prev = LAST_WARM.get(sp.getUUID());
		if (prev != null && now - prev < 40 && now >= prev) return;
		LAST_WARM.put(sp.getUUID(), now);
		if (Cold.get(sp) > 0.0) {
			bathe(server, sp, pos);
		} else {
			server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 4, 0.25, 0.15, 0.25, 0.015);
		}
	}

	private static void bathe(ServerLevel server, ServerPlayer sp, BlockPos pos) {
		Cold.set(sp, 0.0);
		server.playSound(null, pos, SoundEvents.PLAYER_SPLASH, SoundSource.BLOCKS, 0.6F, 1.15F);
		server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 8, 0.35, 0.2, 0.35, 0.02);
		sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_bath.warm"));
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
					pos.getX() + 0.25 + random.nextDouble() * 0.5,
					pos.getY() + 0.85,
					pos.getZ() + 0.25 + random.nextDouble() * 0.5,
					0.0, 0.02, 0.0);
		}
	}
}
