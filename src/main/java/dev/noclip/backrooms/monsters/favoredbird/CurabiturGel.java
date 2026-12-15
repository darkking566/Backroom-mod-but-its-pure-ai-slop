package dev.noclip.backrooms.monsters.favoredbird;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.deathmoth.Deathmoth;
import dev.noclip.backrooms.monsters.mothbrood.MothLarva;
import dev.noclip.backrooms.monsters.mothbrood.PraetorMoth;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Curabitur Gel (受眷膠, Wikidot Entity 37):
 * Lighter-than-air, lime-green bioluminescent semi-solid gel harvested from Favored Birds.
 * Holding it or coating oneself with it repels nearby Deathmoths, Larvae, and Praetor Moths;
 * tasting it triggers Dr. Treskosik's sour acidity reaction.
 */
public final class CurabiturGel {
	public static final int COAT_TICKS = 20 * 90;
	public static final double REPEL_RADIUS = 12.0;
	public static final DustParticleOptions LIME_DUST = new DustParticleOptions(0x45E232, 0.78F);

	private static final Map<UUID, Long> COAT_UNTIL = ServerState.track(new HashMap<>());

	private CurabiturGel() {
	}

	public static void register() {
		PlayerTicks.register(CurabiturGel::tick);
	}

	/** Pure helper tested directly: returns true while a repellent gel coat has not expired. */
	public static boolean isCoatActive(long nowTick, long coatUntilTick) {
		return coatUntilTick > nowTick;
	}

	/** Pure helper tested directly: returns true inside the active moth-repelling radius. */
	public static boolean isRepelledDistance(double distSqr) {
		return distSqr <= REPEL_RADIUS * REPEL_RADIUS;
	}

	public static void applyCoat(Player player) {
		long until = player.level().getGameTime() + COAT_TICKS;
		COAT_UNTIL.put(player.getUUID(), until);
	}

	public static boolean hasActiveCoat(Player player) {
		Long until = COAT_UNTIL.get(player.getUUID());
		return until != null && isCoatActive(player.level().getGameTime(), until);
	}

	public static boolean isProtected(Player player) {
		if (player.getMainHandItem().is(Monsters.CURABITUR_GEL) || player.getOffhandItem().is(Monsters.CURABITUR_GEL)) {
			return true;
		}
		return hasActiveCoat(player);
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || player.isSpectator()) return;
		boolean coated = hasActiveCoat(player);
		if (coated && player.tickCount % 6 == 0) {
			level.sendParticles(LIME_DUST, player.getX(), player.getY() + 0.9, player.getZ(), 2, 0.3, 0.45, 0.3, 0.01);
		}
		if (!isProtected(player) || player.tickCount % 5 != 0) return;

		for (Mob moth : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(REPEL_RADIUS),
				m -> m instanceof Deathmoth || m instanceof MothLarva || m instanceof PraetorMoth)) {
			if (!moth.isAlive() || !isRepelledDistance(moth.distanceToSqr(player))) continue;
			if (moth.getTarget() == player) {
				moth.setTarget(null);
			}
			Vec3 away = moth.position().subtract(player.position());
			Vec3 horiz = new Vec3(away.x, 0.0, away.z);
			if (horiz.lengthSqr() < 0.01) horiz = new Vec3(1.0, 0.0, 0.0);
			Vec3 escape = moth.position().add(horiz.normalize().scale(6.0));
			moth.getNavigation().moveTo(escape.x, moth.getY(), escape.z, 1.25);
		}
	}
}
