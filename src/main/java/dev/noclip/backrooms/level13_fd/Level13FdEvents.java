package dev.noclip.backrooms.level13_fd;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.field.Evidence;
import dev.noclip.backrooms.core.story.Whispers;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.SpaceKind;
import dev.noclip.backrooms.monsters.phyllodoce.Phyllodoce;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Single server-tick hub for Level 13_fd (via {@link PlayerTicks}, zero extra END_SERVER_TICK):
 * drives weather, Plan C illusions, delayed toxin/tripping, exits, rare Phyllodoce spawns,
 * all 12 micro-events, 8 custom Whispers, and 8 {@link Evidence} photography landmarks.
 */
public final class Level13FdEvents {
	public enum MicroEvent {
		MACHINE_WALL_SURGE,
		SUDDEN_ORANGE_DUSK,
		LED_CASCADE_OUT,
		STONE_TRIP_SHIFT,
		BLANK_PRICE_FLICKER,
		LEFTOVER_WARMTH,
		ALMOND_ROOF_DRIP,
		DISTANT_PARTY_ECHO,
		PLANTER_SOIL_BULGE,
		FOG_RIFT_GLIMPSE,
		OUTPOST_STATIC_CALL,
		CAMERA_PIXEL_GLITCH
	}

	public static final int WHISPER_COUNT = 8;
	public static final int LANDMARK_COUNT = 11;

	private static final Set<UUID> PRESENT = ServerState.track(new HashSet<>());
	private static final Map<UUID, Long> EVENT_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> MACHINE_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> AMBIENT_FX_CD = ServerState.track(new HashMap<>());

	private static final class Sounds {
		static final SoundEvent RAIN_GLASS = sound("l13f_rain_glass");
		static final SoundEvent STORM_GLASS = sound("l13f_storm_glass");
		static final SoundEvent MACHINE_HUM = sound("l13f_machine_hum");
		static final SoundEvent PARTY_MUSIC = sound("l13f_party_music");
		static final SoundEvent MIRAGE_DRONE = sound("l13f_mirage_drone");
		static final SoundEvent RADIO_STATIC = sound("l13f_radio_static");
		static final SoundEvent STONE_TRIP = sound("l13f_stone_trip");
		static final SoundEvent PHYLLODOCE_HISS = sound("l13f_phyllodoce_hiss");

		static void init() {
		}
	}

	private Level13FdEvents() {
	}

	private static SoundEvent sound(String path) {
		Identifier id = BackroomsMod.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	static SoundEvent rainGlassSound() {
		return Sounds.RAIN_GLASS;
	}

	static SoundEvent stormGlassSound() {
		return Sounds.STORM_GLASS;
	}

	static SoundEvent machineHumSound() {
		return Sounds.MACHINE_HUM;
	}

	static SoundEvent partyMusicSound() {
		return Sounds.PARTY_MUSIC;
	}

	static SoundEvent mirageDroneSound() {
		return Sounds.MIRAGE_DRONE;
	}

	static SoundEvent radioStaticSound() {
		return Sounds.RADIO_STATIC;
	}

	static SoundEvent stoneTripSound() {
		return Sounds.STONE_TRIP;
	}

	public static SoundEvent phyllodoceHissSound() {
		return Sounds.PHYLLODOCE_HISS;
	}

	public static void register() {
		Sounds.init();
		Whispers.ownLines(Level13Fd.KEY, WHISPER_COUNT);
		Evidence.registerSceneSpot(Level13FdEvents::sceneSpot);
		PlayerTicks.register(Level13FdEvents::tick);
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer sp) cleanupPlayer(sp);
		});
	}

	private static void tick(ServerPlayer player) {
		UUID id = player.getUUID();
		if (!Level13Fd.is(player.level()) || !(player.level() instanceof ServerLevel level)) {
			if (PRESENT.remove(id)) cleanupPlayer(player);
			return;
		}
		if (PRESENT.add(id)) {
			Level13FdWeather.onEnter(player);
		}
		Level13FdWeather.tickPlayer(player, level);
		Level13FdIllusion.tick(player, level);
		Level13FdToxin.tick(player, level);
		Level13FdExits.tick(player, level);
		Level13FdSpawns.tick(player, level);
		tickAmbientAndMicroEvents(player, level);
	}

	private static void cleanupPlayer(ServerPlayer player) {
		UUID id = player.getUUID();
		Level13FdWeather.leave(player);
		Level13FdIllusion.leave(player);
		Level13FdToxin.leave(player);
		Level13FdExits.leave(player);
		Level13FdSpawns.leave(player);
		Level13FdStory.leave(player);
		EVENT_CD.remove(id);
		MACHINE_CD.remove(id);
		AMBIENT_FX_CD.remove(id);
	}

	private static void tickAmbientAndMicroEvents(ServerPlayer player, ServerLevel level) {
		if (player.isSpectator()) return;
		long now = level.getGameTime();
		UUID id = player.getUUID();
		long seed = Level13FdChunkGenerator.planSeed(level.getChunkSource().randomState());
		int cx = Level13FdPlan.cellOf(player.getBlockX());
		int cz = Level13FdPlan.cellOf(player.getBlockZ());
		SpaceKind kind = Level13FdPlan.spaceAt(seed, cx, cz);
		int variant = Level13FdPlan.spaceVariant(seed, cx, cz);
		var lm = Level13FdPlan.landmarkAt(seed, cx, cz);

		// Sealed machine wall low hum (higher-pitched overheating throb in V2)
		if (lm == null) {
			Level13FdStory.tickStoryEcho(player, level, kind, variant, cx, cz);
		}
		if (lm == null && kind == SpaceKind.MACHINE_WALL && now >= MACHINE_CD.getOrDefault(id, 0L)) {
			MACHINE_CD.put(id, now + (variant == 2 ? 78 : 110));
			float pitch = (variant == 2 ? 1.08F : 0.85F) + level.getRandom().nextFloat() * 0.15F;
			float vol = variant == 2 ? 0.46F : 0.35F;
			level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
					Sounds.MACHINE_HUM, SoundSource.AMBIENT, vol, pitch);
		}

		// Zoned ambient particles: machine steam from grates, banquet warmth, sky-bridge void mist, landmark motes
		if (now >= AMBIENT_FX_CD.getOrDefault(id, 0L)) {
			AMBIENT_FX_CD.put(id, now + 45);
			if (lm != null) {
				tickLandmarkParticles(player, level, lm.kind());
			} else {
				tickZonedParticles(player, level, kind, variant);
			}
		}

		// Periodic micro-events (every 45-90s)
		long nextEv = EVENT_CD.getOrDefault(id, now + 500);
		if (now >= nextEv) {
			EVENT_CD.put(id, now + 900 + level.getRandom().nextInt(900));
			MicroEvent ev = pickEventForSpace(kind, level.getRandom().nextInt(MicroEvent.values().length));
			triggerMicroEvent(player, level, ev);
		}
	}

	private static void tickLandmarkParticles(ServerPlayer player, ServerLevel level, Level13FdPlan.LandmarkKind kind) {
		double ox = player.getX() + (level.getRandom().nextDouble() - 0.5) * 10.0;
		double oz = player.getZ() + (level.getRandom().nextDouble() - 0.5) * 10.0;
		switch (kind) {
			case ROTUNDA -> level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR,
					ox, player.getY() + 3.5, oz, 3, 2.5, 1.5, 2.5, 0.01);
			case SKY_RING -> level.sendParticles(ParticleTypes.CLOUD,
					ox, Level13FdPlan.DECK_Y - 5.5, oz, 4, 2.0, 0.5, 2.0, 0.02);
			case FLORIST_GALLERIA -> level.sendParticles(ParticleTypes.ASH,
					ox, player.getY() + 2.5, oz, 2, 2.0, 1.0, 2.0, 0.005);
		}
	}

	private static void tickZonedParticles(ServerPlayer player, ServerLevel level, SpaceKind kind, int variant) {
		BlockPos origin = player.blockPosition();
		switch (kind) {
			case MACHINE_WALL -> {
				int count = variant == 2 ? 6 : 3;
				BlockPos grate = findNearbyBlock(level, origin, 6, -1, 3,
						bs -> bs.is(Level13FdBlocks.STEEL_GRATE) || bs.is(Level13FdBlocks.MACHINE_VENT));
				if (grate != null) {
					level.sendParticles(ParticleTypes.CLOUD, grate.getX() + 0.5, grate.getY() + 0.5, grate.getZ() + 0.5,
							count, 0.25, 0.25, 0.25, 0.015);
				}
			}
			case BANQUET -> {
				if (variant == 2) {
					double px = Math.floorDiv(player.getBlockX(), Level13FdPlan.CELL) * Level13FdPlan.CELL + 15.5;
					double pz = Math.floorDiv(player.getBlockZ(), Level13FdPlan.CELL) * Level13FdPlan.CELL + 15.5;
					if (player.distanceToSqr(px, Level13FdPlan.DECK_Y + 2.0, pz) <= 12.0 * 12.0) {
						level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, px, Level13FdPlan.DECK_Y + 2.45,
								pz, 2, 0.12, 0.06, 0.12, 0.008);
					}
					break;
				}
				BlockPos dish = findNearbyBlock(level, origin, 6, 0, 2,
						bs -> bs.is(Level13FdBlocks.LEFTOVER_PLATE) || bs.is(Level13FdBlocks.CHAMPAGNE_STAND));
				if (dish != null) {
					level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, dish.getX() + 0.5, dish.getY() + 0.45,
							dish.getZ() + 0.5, 2, 0.16, 0.08, 0.16, 0.008);
				}
			}
			case SKY_BRIDGE -> {
				double ox = player.getX() + (level.getRandom().nextDouble() - 0.5) * 6.0;
				double oz = player.getZ() + (level.getRandom().nextDouble() - 0.5) * 6.0;
				level.sendParticles(ParticleTypes.CLOUD, ox, Level13FdPlan.DECK_Y - 5.0, oz, 3, 1.2, 0.4, 1.2, 0.02);
			}
			default -> {
			}
		}
	}

	private static @Nullable BlockPos findNearbyBlock(ServerLevel level, BlockPos center, int rXZ, int minDY, int maxDY,
			java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> match) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int dx = -rXZ; dx <= rXZ; dx += 2) {
			for (int dz = -rXZ; dz <= rXZ; dz += 2) {
				for (int dy = minDY; dy <= maxDY; dy++) {
					m.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
					if (match.test(level.getBlockState(m))) return m.immutable();
				}
			}
		}
		return null;
	}

	public static MicroEvent pickEventForSpace(SpaceKind kind, int roll) {
		return switch (kind) {
			case MACHINE_WALL -> (roll & 1) == 0 ? MicroEvent.MACHINE_WALL_SURGE : MicroEvent.LED_CASCADE_OUT;
			case FLOWER_SHOP -> (roll & 1) == 0 ? MicroEvent.BLANK_PRICE_FLICKER : MicroEvent.CAMERA_PIXEL_GLITCH;
			case BANQUET -> (roll & 1) == 0 ? MicroEvent.LEFTOVER_WARMTH : MicroEvent.DISTANT_PARTY_ECHO;
			case GHOST_OUTPOST -> MicroEvent.OUTPOST_STATIC_CALL;
			case SKY_BRIDGE -> MicroEvent.FOG_RIFT_GLIMPSE;
			case CORRIDOR -> MicroEvent.values()[Math.floorMod(roll, MicroEvent.values().length)];
		};
	}

	public static void triggerMicroEvent(ServerPlayer player, ServerLevel level, MicroEvent ev) {
		switch (ev) {
			case MACHINE_WALL_SURGE -> {
				level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
						Sounds.MACHINE_HUM, SoundSource.AMBIENT, 0.72F, 1.25F);
				msg(player, "event.noclip_backrooms.l13f.machine_surge");
			}
			case SUDDEN_ORANGE_DUSK -> {
				Level13FdWeather.forceOrangeSurge(level);
				msg(player, "event.noclip_backrooms.l13f.orange_dusk");
			}
			case LED_CASCADE_OUT -> {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 4.2, player.getZ(), 10, 2.0, 0.2, 2.0, 0.02);
				msg(player, "event.noclip_backrooms.l13f.led_cascade");
			}
			case STONE_TRIP_SHIFT -> {
				Level13FdToxin.triggerTrip(player, level, level.getGameTime());
			}
			case BLANK_PRICE_FLICKER -> {
				msg(player, "event.noclip_backrooms.l13f.blank_price_flicker");
			}
			case LEFTOVER_WARMTH -> {
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, player.getX(), player.getY() + 1.0, player.getZ(), 4, 0.6, 0.2, 0.6, 0.01);
				msg(player, "event.noclip_backrooms.l13f.leftover_warmth");
			}
			case ALMOND_ROOF_DRIP -> {
				level.sendParticles(ParticleTypes.DRIPPING_WATER, player.getX(), player.getY() + 4.0, player.getZ(), 12, 1.5, 0.2, 1.5, 0.0);
				msg(player, "event.noclip_backrooms.l13f.almond_drip");
			}
			case DISTANT_PARTY_ECHO -> {
				level.playSound(null, player.getX() + 16.0, player.getY() + 1.0, player.getZ() - 12.0,
						Sounds.PARTY_MUSIC, SoundSource.AMBIENT, 0.26F, 0.90F);
				msg(player, "event.noclip_backrooms.l13f.party_echo");
			}
			case PLANTER_SOIL_BULGE -> {
				level.sendParticles(ParticleTypes.CRIT, player.getX() + 1.5, player.getY() + 0.3, player.getZ(), 8, 0.4, 0.2, 0.4, 0.02);
				msg(player, "event.noclip_backrooms.l13f.soil_bulge");
			}
			case FOG_RIFT_GLIMPSE -> {
				msg(player, "event.noclip_backrooms.l13f.fog_rift");
			}
			case OUTPOST_STATIC_CALL -> {
				level.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
						Sounds.RADIO_STATIC, SoundSource.AMBIENT, 0.50F, 0.82F);
				msg(player, "event.noclip_backrooms.l13f.outpost_static");
			}
			case CAMERA_PIXEL_GLITCH -> {
				BlockPos painting = findNearbyBlock(level, player.blockPosition(), 6, 0, 3,
						bs -> bs.is(Level13FdBlocks.BLANK_PAINTING));
				if (painting != null) {
					level.sendParticles(ParticleTypes.END_ROD, painting.getX() + 0.5, painting.getY() + 0.5,
							painting.getZ() + 0.5, 8, 0.35, 0.35, 0.35, 0.01);
					level.sendParticles(ParticleTypes.PORTAL, painting.getX() + 0.5, painting.getY() + 0.5,
							painting.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
				}
				level.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
						Sounds.RADIO_STATIC, SoundSource.AMBIENT, 0.32F, 1.45F);
				msg(player, "event.noclip_backrooms.l13f.pixel_glitch");
			}
		}
	}

	private static void msg(ServerPlayer player, String key) {
		player.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}

	/**
	 * Registers all 8 Evidence photography landmarks for Level 13_fd:
	 * 6 space vistas + active Plan C mirage (180) + agitated Phyllodoce (170).
	 */
	public static Evidence.@Nullable Spot sceneSpot(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 look) {
		if (!Level13Fd.is(level)) return null;
		// Priority 1: Active Plan C megalophobia mirage
		if (Level13FdIllusion.isActive(player)) {
			return new Evidence.Spot("l13f_mirage_active", 180, 12.0);
		}
		// Priority 2: Dynamic agitated/hunting Greenhouse Phyllodoce in view
		List<Phyllodoce> worms = level.getEntitiesOfClass(Phyllodoce.class, new AABB(player.blockPosition()).inflate(20.0));
		Vec3 dir = look.lengthSqr() > 1e-4 ? look.normalize() : player.getLookAngle().normalize();
		for (Phyllodoce w : worms) {
			if (!w.isDynamicPhotogenic()) continue;
			Vec3 to = w.position().subtract(eye);
			if (to.lengthSqr() > 1e-4 && to.normalize().dot(dir) > 0.72) {
				return new Evidence.Spot("l13f_phyllodoce_agitated", 170, to.length());
			}
		}
		// Priority 3: Monumental 64x64 floating landmarks
		long seed = Level13FdChunkGenerator.planSeed(level.getChunkSource().randomState());
		int cellX = Level13FdPlan.cellOf(player.getBlockX());
		int cellZ = Level13FdPlan.cellOf(player.getBlockZ());
		var lm = Level13FdPlan.landmarkAt(seed, cellX, cellZ);
		if (lm != null) {
			return switch (lm.kind()) {
				case ROTUNDA -> new Evidence.Spot("l13f_grand_rotunda", 175, 10.0);
				case SKY_RING -> new Evidence.Spot("l13f_fog_sky_ring", 170, 8.0);
				case FLORIST_GALLERIA -> new Evidence.Spot("l13f_blank_galleria", 165, 8.0);
			};
		}
		// Priority 4: Space landmarks (6 distinct space kinds)
		SpaceKind space = Level13FdPlan.spaceAt(seed, cellX, cellZ);
		return switch (space) {
			case CORRIDOR -> new Evidence.Spot("l13f_led_corridor", 110, 6.0);
			case MACHINE_WALL -> new Evidence.Spot("l13f_machine_wall", 130, 5.0);
			case FLOWER_SHOP -> new Evidence.Spot("l13f_blank_flower_shop", 150, 4.0);
			case BANQUET -> new Evidence.Spot("l13f_banquet_leftovers", 135, 5.0);
			case SKY_BRIDGE -> new Evidence.Spot("l13f_sky_bridge", 145, 6.0);
			case GHOST_OUTPOST -> new Evidence.Spot("l13f_ghost_outpost", 155, 5.0);
		};
	}

	/** Exposed count helper for unit tests. */
	public static int landmarkCount() {
		return LANDMARK_COUNT;
	}
}
