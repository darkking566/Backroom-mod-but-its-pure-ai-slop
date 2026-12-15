package dev.noclip.backrooms.monsters.troglosidae;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Coagulating venom inflicted by Troglosidae's whip-like mandibles (Fandom Level 8):
 * solidifies blood into a jelly-like clot (Slowness II for 5s + 4s bleeding ticks),
 * cured immediately by drinking Almond Water / Almond Elixir / Aged Almond Reserve (1A).
 */
public final class TroglosidaeVenom {
	public static final int DURATION_TICKS = 4 * 20;
	public static final int BLEED_INTERVAL = 20;
	public static final float BLEED_DAMAGE = 1.0F;
	private static final DustParticleOptions CLOT_DUST = new DustParticleOptions(0x7A0C12, 1.0F);

	private static final Map<UUID, Integer> ACTIVE = ServerState.track(new HashMap<>());

	private TroglosidaeVenom() {
	}

	public static void register() {
		PlayerTicks.register(TroglosidaeVenom::tick);
	}

	public static void apply(ServerPlayer player) {
		if (player.isCreative() || player.isSpectator()) return;
		boolean fresh = !ACTIVE.containsKey(player.getUUID());
		ACTIVE.put(player.getUUID(), DURATION_TICKS);
		player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1));
		if (fresh) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.troglosidae.venom"));
		}
	}

	/** Clears coagulating venom and its slowness immediately (Almond Water cure). */
	public static boolean cure(ServerPlayer player) {
		Integer removed = ACTIVE.remove(player.getUUID());
		if (removed == null || removed <= 0) return false;
		player.removeEffect(MobEffects.SLOWNESS);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.troglosidae.cured"));
		return true;
	}

	/** Pure step function for unit tests. */
	public static int nextRemainingTicks(int currentTicks, boolean cured) {
		if (cured || currentTicks <= 1) return 0;
		return currentTicks - 1;
	}

	public static boolean shouldDealBleedTick(int remainingTicks) {
		return remainingTicks > 0 && remainingTicks % BLEED_INTERVAL == 0;
	}

	private static void tick(ServerPlayer player) {
		Integer rem = ACTIVE.get(player.getUUID());
		if (rem == null) return;
		if (!player.isAlive() || player.isCreative() || player.isSpectator() || !(player.level() instanceof ServerLevel level)) {
			ACTIVE.remove(player.getUUID());
			return;
		}
		if (shouldDealBleedTick(rem)) {
			player.hurtServer(level, level.damageSources().magic(), BLEED_DAMAGE);
			level.sendParticles(CLOT_DUST, player.getX(), player.getY() + 0.9, player.getZ(), 8, 0.25, 0.35, 0.25, 0.02);
		}
		int next = nextRemainingTicks(rem, false);
		if (next <= 0) {
			ACTIVE.remove(player.getUUID());
		} else {
			ACTIVE.put(player.getUUID(), next);
		}
	}
}
