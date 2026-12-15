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
	/** Damp toward the hydrolysis bacteria (Level9Survival.nextDamp), kept with the player. */
	public static final AttachmentType<Double> DAMP = AttachmentRegistry.create(Level9.id("l9_damp"),
			builder -> builder.initializer(() -> 0.0).persistent(Codec.DOUBLE));
	private static final double STANDARD_RANGE = 18.0;

	private Level9Events() {
	}

	static void register() {
		Cold.registerLevel(Level9::is);
		dev.noclip.backrooms.core.sickness.Sickness.register();
		PhotoImage.monochrome(Level9.KEY);
		FlashlightRules.register(Level9.KEY, (level, player, infinite) -> new FlashlightRules.BeamModifier(
				STANDARD_RANGE * (infinite ? 4.0 / 3.0 : 1.0) * Level9Survival.BEAM_SCALE, 12, false, (float) Level9Survival.BEAM_SCALE));
		PlayerTicks.register(Level9Events::tick);
		Level9Hunters.register();
		Level9Fog.register();
		Level9Micro.register();
		Level9Watch.register();
		Level9Exits.register();
		Level9Camp.register();
	}

	static long seed(ServerLevel level) {
		return Level9ChunkGenerator.planSeed(level.getChunkSource().randomState());
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level9.is(level)) {
			if (player.hasAttached(ZONE)) player.removeAttached(ZONE);
			Level9Watch.leave(player);
			Level9Exits.leave(player);
			return;
		}
		if (player.isSpectator()) return;
		Cold.frost(player);
		Level9Watch.tick(player, level);
		if (player.tickCount % 20 != 0) return;
		Level9Exits.second(player, level);
		BlockPos at = player.blockPosition();
		int zone = Level9Survival.zone(Level9Layout.band(Level9Layout.street(seed(level), at.getX(), at.getZ())));
		if (player.getAttachedOrElse(ZONE, -1) != zone) player.setAttached(ZONE, zone);
		if (player.isCreative()) return;
		Level9Survival.Shelter shelter = shelter(level, player);
		Level9Watch.second(player, level, shelter != Level9Survival.Shelter.OUTSIDE);
		Cold.set(player, Level9Survival.nextCold(Cold.get(player), shelter, player.isInWater()));
		if (dev.noclip.backrooms.core.sickness.Sickness.stage(player, dev.noclip.backrooms.core.sickness.Diseases.HYDROLYSIS) < 0) {
			double damp = Level9Survival.nextDamp(player.getAttachedOrElse(DAMP, 0.0), player.isInWater(), zone, shelter,
					dev.noclip.backrooms.core.sickness.Diseases.waterproof(player));
			if (damp >= Level9Survival.DAMP_FULL) {
				damp = 0;
				dev.noclip.backrooms.core.sickness.Sickness.infect(player, dev.noclip.backrooms.core.sickness.Diseases.HYDROLYSIS);
			}
			player.setAttached(DAMP, damp);
		}
		Cold.hurt(level, player);
		Level9Monsters.second(player, level);
	}

	static Level9Survival.Shelter shelter(ServerLevel level, ServerPlayer player) {
		BlockPos at = player.blockPosition();
		var place = Level9Camp.place(level, at);
		if (place != null && Level9Camp.safe(place.kind()) && place.inside(at.getX(), at.getZ())) return Level9Survival.Shelter.CAMP;
		return level.canSeeSky(BlockPos.containing(player.getEyePosition())) ? Level9Survival.Shelter.OUTSIDE : Level9Survival.Shelter.INDOORS;
	}
}
