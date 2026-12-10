package dev.noclip.backrooms.level9;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.core.Cold;
import dev.noclip.backrooms.core.FlashlightRules;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.field.PhotoImage;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Level 9's per-player tick (every per-tick rule of the level joins here, 九.8): which zone you are in (synced, for the
 * client's fog and fading colour), the night's cold, and the fog-shortened flashlight; photos come out black and white.
 */
public final class Level9Events {
	/** The zone the player stands in (Level9Survival.zone), synced to them for Level9Client's fog. */
	public static final AttachmentType<Integer> ZONE = AttachmentRegistry.create(Level9.id("l9_zone"),
			builder -> builder.initializer(() -> 0).persistent(Codec.INT).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
	private static final double STANDARD_RANGE = 18.0;

	private Level9Events() {
	}

	static void register() {
		Cold.registerLevel(Level9::is);
		PhotoImage.monochrome(Level9.KEY);
		FlashlightRules.register(Level9.KEY, (level, player, infinite) -> new FlashlightRules.BeamModifier(
				STANDARD_RANGE * (infinite ? 4.0 / 3.0 : 1.0) * Level9Survival.BEAM_SCALE, 12, false, (float) Level9Survival.BEAM_SCALE));
		PlayerTicks.register(Level9Events::tick);
		Level9Watch.register();
		Level9Exits.register();
	}

	static long seed(ServerLevel level) {
		return Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level9.is(level)) {
			if (player.hasAttached(ZONE)) player.removeAttached(ZONE);
			Level9Watch.leave(player);
			return;
		}
		if (player.isSpectator()) return;
		Cold.frost(player);
		Level9Watch.tick(player, level);
		if (player.tickCount % 20 != 0) return;
		BlockPos at = player.blockPosition();
		int zone = Level9Survival.zone(Level9Layout.band(Level9Layout.street(seed(level), at.getX(), at.getZ())));
		if (player.getAttachedOrElse(ZONE, -1) != zone) player.setAttached(ZONE, zone);
		if (player.isCreative()) return;
		Level9Survival.Shelter shelter = shelter(level, player);
		Level9Watch.second(player, level, shelter != Level9Survival.Shelter.OUTSIDE);
		Cold.set(player, Level9Survival.nextCold(Cold.get(player), shelter, player.isInWater()));
		Cold.hurt(level, player);
	}

	static Level9Survival.Shelter shelter(ServerLevel level, ServerPlayer player) {
		// shortcut: settlements (B10 onward) count as CAMP once they register their grounds; until then a roof is a roof.
		return level.canSeeSky(BlockPos.containing(player.getEyePosition())) ? Level9Survival.Shelter.OUTSIDE : Level9Survival.Shelter.INDOORS;
	}
}
