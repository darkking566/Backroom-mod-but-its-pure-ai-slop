package dev.noclip.backrooms.level13_fd;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.items.BackroomsConsumableItem;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.SpaceKind;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Plan C "Mirage" megalophobia system for Level 13_fd (docs/5-樓層/019c-Level13_fd-幻境溫室.md 四.1):
 * gazing through transparent greenhouse glass builds a hidden gaze meter (faster with low sanity,
 * orange dusk, or storms; passive trigger after lingering on glass sky bridges).
 * When triggered, spawns one of three massive client-rendered vistas, clears fog, drains sanity,
 * renders almond water ineffective, and clears when looking away and moving >= 15 blocks or
 * entering a windowless {@link SpaceKind#FLOWER_SHOP}.
 */
public final class Level13FdIllusion {
	public static final double GAZE_THRESHOLD = 100.0; // ~5 sec at 20 pts/sec base
	public static final double BASE_GAZE_PER_TICK = 1.0; // 20 pts/sec -> 5 sec
	public static final int COOLDOWN_TICKS = 3600; // 180s
	public static final int MAX_ACTIVE_TICKS = 400; // 20s before blackout fail-safe
	public static final double ESCAPE_DISTANCE = 15.0;
	public static final int BRIDGE_PASSIVE_TICKS = 200; // 10s

	private static final class Session {
		int stage; // 0 inactive, 1 omen, 2 vista rising, 3 paranoia
		int vista = Level13FdState.VISTA_NONE;
		int activeTicks;
		int fadeAwayTicks;
		float intensity;
		Vec3 originPos = Vec3.ZERO;
		float originYaw;
		@Nullable UUID entityUuid;
		long lastWhisperTick;
		long lastDroneTick;
	}

	private static final Map<UUID, Double> GAZE = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> BRIDGE_TIME = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> COOLDOWN_UNTIL = ServerState.track(new HashMap<>());
	private static final Map<UUID, Session> SESSIONS = ServerState.track(new HashMap<>());

	private Level13FdIllusion() {
	}

	public static void register() {
		Level13FdMirageEntity.register();
		BackroomsConsumableItem.ALMOND_WATER_SUPPRESSORS.add(Level13FdIllusion::suppressAlmondWater);
	}

	private static boolean suppressAlmondWater(ServerPlayer player) {
		if (!Level13Fd.is(player.level()) || !isActive(player)) return false;
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.almond_ineffective")
				.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		return true;
	}

	public static boolean isActive(ServerPlayer player) {
		Session s = SESSIONS.get(player.getUUID());
		return s != null && s.stage > 0;
	}

	public static int chooseVistaForLook(float pitchDeg, boolean onBridge, long hashSeed) {
		if (onBridge || pitchDeg >= 30.0F) return Level13FdState.VISTA_ABYSS;
		if (pitchDeg <= -28.0F) return Level13FdState.VISTA_DOME;
		int pick = Math.floorMod((int) (hashSeed >>> 16), 3);
		return pick == 0 ? Level13FdState.VISTA_BLOOMS : (pick == 1 ? Level13FdState.VISTA_DOME : Level13FdState.VISTA_ABYSS);
	}

	public static double gazeRate(double sanityRatio, float orangeFactor, float stormFactor) {
		double rate = BASE_GAZE_PER_TICK;
		if (sanityRatio < 0.60) rate *= 1.8;
		if (orangeFactor > 0.5F || stormFactor > 0.4F) rate *= 1.5;
		return rate;
	}

	public static boolean isLookingAway(float playerYaw, float originYaw) {
		double diff = Math.abs(wrapDegrees(playerYaw - originYaw));
		return diff >= 95.0;
	}

	private static double wrapDegrees(double deg) {
		double d = deg % 360.0;
		if (d >= 180.0) d -= 360.0;
		if (d < -180.0) d += 360.0;
		return d;
	}

	public static void forceTrigger(ServerPlayer player, ServerLevel level, int vista) {
		clear(player, level);
		startSession(player, level, vista);
	}

	public static void clear(ServerPlayer player, ServerLevel level) {
		Session s = SESSIONS.remove(player.getUUID());
		if (s != null && s.entityUuid != null) {
			var e = level.getEntity(s.entityUuid);
			if (e != null) e.discard();
		}
		GAZE.remove(player.getUUID());
		BRIDGE_TIME.remove(player.getUUID());
		Level13FdState.setIllusionStage(player, 0);
		Level13FdState.setIllusionVista(player, Level13FdState.VISTA_NONE);
		Level13FdState.setIllusionIntensity(player, 0.0F);
	}

	static void leave(ServerPlayer player) {
		UUID id = player.getUUID();
		Session s = SESSIONS.remove(id);
		if (s != null && s.entityUuid != null && player.level() instanceof ServerLevel sl) {
			var e = sl.getEntity(s.entityUuid);
			if (e != null) e.discard();
		}
		GAZE.remove(id);
		BRIDGE_TIME.remove(id);
		COOLDOWN_UNTIL.remove(id);
		Level13FdState.setIllusionStage(player, 0);
		Level13FdState.setIllusionVista(player, Level13FdState.VISTA_NONE);
		Level13FdState.setIllusionIntensity(player, 0.0F);
	}

	static void tick(ServerPlayer player, ServerLevel level) {
		if (player.isSpectator()) return;
		UUID id = player.getUUID();
		long now = level.getGameTime();
		long seed = Level13FdChunkGenerator.planSeed(level.getChunkSource().randomState());
		int cellX = Level13FdPlan.cellOf(player.getBlockX());
		int cellZ = Level13FdPlan.cellOf(player.getBlockZ());
		var lm = Level13FdPlan.landmarkAt(seed, cellX, cellZ);
		boolean inSafeRefuge = (lm != null && lm.kind() == Level13FdPlan.LandmarkKind.FLORIST_GALLERIA)
				|| (lm == null && Level13FdPlan.spaceAt(seed, cellX, cellZ) == SpaceKind.FLOWER_SHOP);
		SpaceKind space = inSafeRefuge ? SpaceKind.FLOWER_SHOP : Level13FdPlan.spaceAt(seed, cellX, cellZ);

		Session active = SESSIONS.get(id);
		if (active != null && active.stage > 0) {
			tickActive(player, level, active, space, now);
			return;
		}

		// Safe windowless refuge never accumulates gaze
		if (space == SpaceKind.FLOWER_SHOP || now < COOLDOWN_UNTIL.getOrDefault(id, 0L)) {
			GAZE.put(id, Math.max(0.0, GAZE.getOrDefault(id, 0.0) - 2.0));
			BRIDGE_TIME.remove(id);
			return;
		}

		boolean onBridgeGlass = level.getBlockState(player.blockPosition().below()).is(Level13FdBlocks.BRIDGE_GLASS);
		if (onBridgeGlass) {
			int bt = BRIDGE_TIME.getOrDefault(id, 0) + 1;
			BRIDGE_TIME.put(id, bt);
			if (bt >= BRIDGE_PASSIVE_TICKS) {
				BRIDGE_TIME.remove(id);
				startSession(player, level, Level13FdState.VISTA_ABYSS);
				return;
			}
		} else {
			BRIDGE_TIME.remove(id);
		}

		// Raycast up to 3.5 blocks for transparent greenhouse glass
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(3.5)),
				ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		boolean gazingGlass = false;
		if (hit.getType() == HitResult.Type.BLOCK) {
			BlockState bs = level.getBlockState(hit.getBlockPos());
			gazingGlass = bs.is(Level13FdBlocks.GREENHOUSE_GLASS) || bs.is(Level13FdBlocks.BRIDGE_GLASS);
		}

		double gaze = GAZE.getOrDefault(id, 0.0);
		if (gazingGlass) {
			var stats = PlayerRpg.get(player);
			double sanityRatio = stats.sanity() / Math.max(1.0, stats.maxSanity());
			gaze += gazeRate(sanityRatio, Level13FdState.orange(player), Level13FdState.storm(player));
		} else {
			gaze = Math.max(0.0, gaze - 1.5);
		}
		GAZE.put(id, gaze);
		if (gaze >= GAZE_THRESHOLD) {
			GAZE.put(id, 0.0);
			int vista = chooseVistaForLook(player.getXRot(), onBridgeGlass, now ^ id.getMostSignificantBits());
			startSession(player, level, vista);
		}
	}

	private static void startSession(ServerPlayer player, ServerLevel level, int vista) {
		Session s = new Session();
		s.stage = 1;
		s.vista = vista;
		s.originPos = player.position();
		s.originYaw = player.getYRot();
		s.lastDroneTick = level.getGameTime() - 100;

		Vec3 spawnPos = switch (vista) {
			case Level13FdState.VISTA_DOME -> new Vec3(player.getX(), player.getY() + 36.0, player.getZ());
			case Level13FdState.VISTA_ABYSS -> new Vec3(player.getX(), Level13FdPlan.DECK_Y - 26.0, player.getZ());
			default -> {
				Vec3 flat = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
				yield new Vec3(player.getX() + flat.x * 46.0, player.getY() - 6.0, player.getZ() + flat.z * 46.0);
			}
		};

		Level13FdMirageEntity mirage = new Level13FdMirageEntity(Level13FdMirageEntity.TYPE, level);
		mirage.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
		// Add to world first, then configure/tag per CLAUDE.md rule
		if (level.addFreshEntity(mirage)) {
			mirage.configure(player.getUUID(), vista, player.getYRot());
			s.entityUuid = mirage.getUUID();
		}
		SESSIONS.put(player.getUUID(), s);
		Level13FdState.setIllusionStage(player, 1);
		Level13FdState.setIllusionVista(player, vista);
		Level13FdState.setIllusionIntensity(player, 0.1F);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				Level13FdEvents.mirageDroneSound(), SoundSource.AMBIENT, 0.72F, 0.78F);
	}

	private static void tickActive(ServerPlayer player, ServerLevel level, Session s, SpaceKind space, long now) {
		s.activeTicks++;
		boolean escaping = space == SpaceKind.FLOWER_SHOP
				|| (isLookingAway(player.getYRot(), s.originYaw) && player.position().distanceTo(s.originPos) >= ESCAPE_DISTANCE);

		if (escaping) {
			s.fadeAwayTicks += 2;
			s.intensity = Math.max(0.0F, s.intensity - 0.04F);
			if (s.fadeAwayTicks >= 60 || s.intensity <= 0.01F) {
				finishSession(player, level, s, now, false);
				return;
			}
		} else {
			s.fadeAwayTicks = 0;
			s.intensity = Math.min(1.0F, s.intensity + 0.025F);
			if (s.activeTicks >= 100) s.stage = 3;
			else if (s.activeTicks >= 30) s.stage = 2;
		}

		// Sync mirage entity position loosely so distant giant never falls out of tracking
		if (s.entityUuid != null && level.getEntity(s.entityUuid) instanceof Level13FdMirageEntity mirage) {
			mirage.setIntensity(s.intensity);
		}

		if (s.stage == 3 && !escaping) {
			if (s.activeTicks % 20 == 0) {
				PlayerRpg.drainSanity(player, 1.8F);
			}
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0, true, false, false));
			if (now - s.lastWhisperTick >= 70) {
				s.lastWhisperTick = now;
				String key = "message.noclip_backrooms.l13f.mirage_whisper." + Math.floorMod((int) (now / 70), 3);
				player.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.ITALIC));
			}
		}

		if (now - s.lastDroneTick >= 90) {
			s.lastDroneTick = now;
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					Level13FdEvents.mirageDroneSound(), SoundSource.AMBIENT, 0.55F * s.intensity, 0.72F);
		}

		Level13FdState.setIllusionStage(player, s.stage);
		Level13FdState.setIllusionIntensity(player, s.intensity);

		// 20-second blackout safety cap
		if (s.activeTicks >= MAX_ACTIVE_TICKS) {
			finishSession(player, level, s, now, true);
		}
	}

	private static void finishSession(ServerPlayer player, ServerLevel level, Session s, long now, boolean blackout) {
		if (s.entityUuid != null) {
			var e = level.getEntity(s.entityUuid);
			if (e != null) e.discard();
		}
		SESSIONS.remove(player.getUUID());
		COOLDOWN_UNTIL.put(player.getUUID(), now + COOLDOWN_TICKS);
		Level13FdState.setIllusionStage(player, 0);
		Level13FdState.setIllusionVista(player, Level13FdState.VISTA_NONE);
		Level13FdState.setIllusionIntensity(player, 0.0F);
		if (blackout) {
			player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 45, 0, true, false, false));
			PlayerRpg.drainSanity(player, 20.0F);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.mirage_blackout")
					.withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
		}
	}
}
