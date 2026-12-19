package dev.noclip.backrooms.level13_fd;

import dev.noclip.backrooms.core.ServerState;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/**
 * Erratic orange-night day cycle (day 4-12 min, orange dusk 2-7 min), hourly almond-scented rain
 * and storms, fading arrival party music, and electronic interference for Level 13_fd.
 */
public final class Level13FdWeather {
	public static final int MIN_DAY_TICKS = 4800;
	public static final int MAX_DAY_TICKS = 14400;
	public static final int MIN_NIGHT_TICKS = 2400;
	public static final int MAX_NIGHT_TICKS = 8400;
	public static final int TRANSITION_TICKS = 400;
	public static final int RAIN_CYCLE_TICKS = 18000;
	public static final int RAIN_DURATION_TICKS = 3200;
	public static final int MUSIC_DURATION_TICKS = 1600;

	public static final class Climate {
		public boolean orangeNight;
		public int phaseTicks;
		public int phaseLength;
		public int rainTicks;
		public boolean raining;
		public boolean storming;
		public float orangeFactor;
		public float stormFactor;
		public int overrideMode; // 0 = auto, 1 = force day, 2 = force orange, 3 = force rain, 4 = force storm
		final Random rng;

		Climate(long seed) {
			this.rng = new Random(seed ^ 0x13FD_C11A_7E01L);
			this.orangeNight = false;
			this.phaseLength = MIN_DAY_TICKS + rng.nextInt(MAX_DAY_TICKS - MIN_DAY_TICKS + 1);
			this.rainTicks = 600;
		}
	}

	private static final Map<ResourceKey<Level>, Climate> CLIMATES = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> ARRIVAL_MUSIC = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> RAIN_SOUND_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> STATIC_CD = ServerState.track(new HashMap<>());

	private Level13FdWeather() {
	}

	public static Climate climate(ServerLevel level) {
		long seed = Level13FdChunkGenerator.planSeed(level.getChunkSource().randomState());
		return CLIMATES.computeIfAbsent(level.dimension(), k -> new Climate(seed));
	}

	public static void setOverride(ServerLevel level, int mode) {
		Climate c = climate(level);
		c.overrideMode = mode;
		switch (mode) {
			case 1 -> {
				c.orangeNight = false;
				c.orangeFactor = 0.0F;
				c.raining = false;
				c.storming = false;
				c.stormFactor = 0.0F;
			}
			case 2 -> {
				c.orangeNight = true;
				c.orangeFactor = 1.0F;
			}
			case 3 -> {
				c.raining = true;
				c.storming = false;
				c.stormFactor = 0.45F;
			}
			case 4 -> {
				c.raining = true;
				c.storming = true;
				c.stormFactor = 1.0F;
			}
			default -> {
			}
		}
	}

	/** Pure step function usable in unit tests without a ServerLevel. */
	public static void step(Climate c, int dtTicks) {
		if (c.overrideMode != 0) return;
		c.phaseTicks += dtTicks;
		if (c.phaseTicks >= c.phaseLength) {
			c.phaseTicks = 0;
			c.orangeNight = !c.orangeNight;
			c.phaseLength = c.orangeNight
					? MIN_NIGHT_TICKS + c.rng.nextInt(MAX_NIGHT_TICKS - MIN_NIGHT_TICKS + 1)
					: MIN_DAY_TICKS + c.rng.nextInt(MAX_DAY_TICKS - MIN_DAY_TICKS + 1);
		}
		float targetOrange = c.orangeNight ? 1.0F : 0.0F;
		float delta = dtTicks / (float) TRANSITION_TICKS;
		if (c.orangeFactor < targetOrange) c.orangeFactor = Math.min(targetOrange, c.orangeFactor + delta);
		else if (c.orangeFactor > targetOrange) c.orangeFactor = Math.max(targetOrange, c.orangeFactor - delta);

		c.rainTicks += dtTicks;
		if (!c.raining && c.rainTicks >= RAIN_CYCLE_TICKS) {
			c.rainTicks = 0;
			c.raining = true;
			c.storming = c.rng.nextInt(5) == 0;
		} else if (c.raining && c.rainTicks >= RAIN_DURATION_TICKS) {
			c.rainTicks = 0;
			c.raining = false;
			c.storming = false;
		}
		float targetStorm = c.storming ? 1.0F : (c.raining ? 0.45F : 0.0F);
		if (c.stormFactor < targetStorm) c.stormFactor = Math.min(targetStorm, c.stormFactor + delta * 2.0F);
		else if (c.stormFactor > targetStorm) c.stormFactor = Math.max(targetStorm, c.stormFactor - delta * 2.0F);
	}

	static void forceOrangeSurge(ServerLevel level) {
		Climate c = climate(level);
		c.orangeNight = true;
		c.phaseTicks = 0;
		c.phaseLength = MIN_NIGHT_TICKS + c.rng.nextInt(MAX_NIGHT_TICKS - MIN_NIGHT_TICKS + 1);
	}

	static void onEnter(ServerPlayer player) {
		ARRIVAL_MUSIC.put(player.getUUID(), 0);
	}

	static void tickPlayer(ServerPlayer player, ServerLevel level) {
		Climate c = climate(level);
		long now = level.getGameTime();
		// Advance climate once per level per player tick bucket using level owner check
		if (level.players().isEmpty() || level.players().getFirst() == player) {
			step(c, 1);
		}
		Level13FdState.setOrange(player, c.orangeFactor);
		Level13FdState.setStorm(player, c.stormFactor);

		// Electronic static pulse (mild interference in radios/cameras)
		float staticVal = c.storming ? 0.45F : (c.orangeFactor > 0.5F ? 0.25F : 0.12F);
		Level13FdState.setStaticInterference(player, staticVal);

		// Soft fading arrival party music during first ~80 seconds
		Integer elapsed = ARRIVAL_MUSIC.get(player.getUUID());
		if (elapsed != null) {
			if (elapsed == 0 || (elapsed % 260 == 0 && elapsed < MUSIC_DURATION_TICKS)) {
				float vol = Math.max(0.05F, 0.36F * (1.0F - elapsed / (float) MUSIC_DURATION_TICKS));
				level.playSound(null, player.getX() + 14.0, player.getY() + 1.0, player.getZ() + 12.0,
						Level13FdEvents.partyMusicSound(), SoundSource.AMBIENT, vol, 0.94F);
			}
			if (elapsed >= MUSIC_DURATION_TICKS) ARRIVAL_MUSIC.remove(player.getUUID());
			else ARRIVAL_MUSIC.put(player.getUUID(), elapsed + 1);
		}

		// Rain/storm glass ambience (quiets down during an active mirage; muffled inside windowless FLOWER_SHOP refuge)
		if (c.stormFactor > 0.1F && Level13FdState.illusionStage(player) == 0) {
			long nextRain = RAIN_SOUND_CD.getOrDefault(player.getUUID(), 0L);
			if (now >= nextRain) {
				RAIN_SOUND_CD.put(player.getUUID(), now + 110);
				long seed = Level13FdChunkGenerator.planSeed(level.getChunkSource().randomState());
				int cx = Level13FdPlan.cellOf(player.getBlockX());
				int cz = Level13FdPlan.cellOf(player.getBlockZ());
				var lm = Level13FdPlan.landmarkAt(seed, cx, cz);
				boolean inShop = (lm != null && lm.kind() == Level13FdPlan.LandmarkKind.FLORIST_GALLERIA)
						|| (lm == null && Level13FdPlan.spaceAt(seed, cx, cz) == Level13FdPlan.SpaceKind.FLOWER_SHOP);
				float vol = (c.storming ? 0.48F : 0.32F) * (inShop ? 0.35F : 1.0F);
				float pitch = inShop ? 0.68F : (0.95F + level.getRandom().nextFloat() * 0.1F);
				level.playSound(null, player.getX(), player.getY() + 3.0, player.getZ(),
						c.storming ? Level13FdEvents.stormGlassSound() : Level13FdEvents.rainGlassSound(),
						SoundSource.WEATHER, vol, pitch);
			}
		}

		// Occasional subtle electronic static crackle
		long nextStatic = STATIC_CD.getOrDefault(player.getUUID(), now + 240);
		if (now >= nextStatic) {
			STATIC_CD.put(player.getUUID(), now + 480 + level.getRandom().nextInt(600));
			level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
					Level13FdEvents.radioStaticSound(), SoundSource.AMBIENT, 0.16F, 0.9F + level.getRandom().nextFloat() * 0.25F);
		}
	}

	static void leave(ServerPlayer player) {
		ARRIVAL_MUSIC.remove(player.getUUID());
		RAIN_SOUND_CD.remove(player.getUUID());
		STATIC_CD.remove(player.getUUID());
		Level13FdState.setOrange(player, 0.0F);
		Level13FdState.setStorm(player, 0.0F);
		Level13FdState.setStaticInterference(player, 0.0F);
	}
}
