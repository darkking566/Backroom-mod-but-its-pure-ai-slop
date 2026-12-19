package dev.noclip.backrooms.level13_fd;

import dev.noclip.backrooms.core.ExitSigns;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.SpaceKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * All six Fandom exits for Level 13_fd (docs/5-樓層/019c-Level13_fd-幻境溫室.md 六.2) plus
 * subtle environmental hints via {@link ExitSigns}:
 * <ul>
 *   <li>{@code "1"} (open): crouch 3s on {@code l13f_stone_path_anomaly} (guaranteed every 4x4 cells).</li>
 *   <li>{@code "-13"} (pending): touch/climb rare {@code l13f_roof_breach}.</li>
 *   <li>{@code "void"} (pending): fall below {@code y=80}; safely wakes back on deck with -30 sanity if closed.</li>
 *   <li>{@code "14"} (pending): rare {@code l13f_white_threshold} luminous tile.</li>
 *   <li>{@code "45"} (pending): rare collapse when critically toxic or near zero sanity.</li>
 *   <li>{@code "996"} (pending): rare spatial corner anomaly hook.</li>
 * </ul>
 */
public final class Level13FdExits {
	public static final int CROUCH_TICKS = 60; // 3 seconds
	private static final int EXIT_HINT_COLOR = 0xC8D8CE;

	private static final Map<UUID, Integer> CROUCH_PROGRESS = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> RETRY_AT = ServerState.track(new HashMap<>());

	private Level13FdExits() {
	}

	public static void register() {
		ExitSigns.level(Level13Fd::is, EXIT_HINT_COLOR).extra(Level13FdExits::plannedHints).register();
		Level13FdBlocks.onTouchBreach = (sp, pos) -> tryExit(sp, "-13", "message.noclip_backrooms.l13f.exit_pending_neg13");
		Level13FdBlocks.onTouchThreshold = (sp, pos) -> tryExit(sp, "14", "message.noclip_backrooms.l13f.exit_pending_14");
	}

	private static List<ExitSigns.Hint> plannedHints(ServerLevel level, ChunkPos chunk) {
		long seed = Level13FdChunkGenerator.planSeed(level.getChunkSource().randomState());
		List<ExitSigns.Hint> out = new ArrayList<>();
		int minX = chunk.getMinBlockX();
		int minZ = chunk.getMinBlockZ();
		int cx = Level13FdPlan.cellOf(minX);
		int cz = Level13FdPlan.cellOf(minZ);
		SpaceKind kind = Level13FdPlan.spaceAt(seed, cx, cz);

		// Anomaly stone exit sign near (16, 24)
		int ax = cx * Level13FdPlan.CELL + 16;
		int az = cz * Level13FdPlan.CELL + 24;
		if (kind == SpaceKind.CORRIDOR && Math.floorMod(cx, 4) == 1 && Math.floorMod(cz, 4) == 1
				&& ax >= minX && ax <= chunk.getMaxBlockX() && az >= minZ && az <= chunk.getMaxBlockZ()) {
			out.add(new ExitSigns.Hint("l13f.to_1",
					new Vec3(ax - 1.5, Level13FdPlan.DECK_Y + 2.2, az + 0.5),
					Direction.EAST, false, 120, EXIT_HINT_COLOR));
		}
		if (kind == SpaceKind.CORRIDOR && Math.abs(cx) + Math.abs(cz) >= 3
				&& Level13FdPlan.hashBucket(seed, cx, 6, cz, 18) == 0) {
			int rx = cx * Level13FdPlan.CELL + 16;
			int rz = cz * Level13FdPlan.CELL + 20;
			if (rx >= minX && rx <= chunk.getMaxBlockX() && rz >= minZ && rz <= chunk.getMaxBlockZ()) {
				out.add(new ExitSigns.Hint("l13f.to_neg13",
						new Vec3(rx - 1.5, Level13FdPlan.DECK_Y + 2.2, rz + 0.5),
						Direction.EAST, false, 120, EXIT_HINT_COLOR));
			}
		}
		out.addAll(Level13FdStory.storyHints(seed, chunk));
		return out;
	}

	static void tick(ServerPlayer player, ServerLevel level) {
		if (player.isSpectator()) return;
		UUID id = player.getUUID();
		long now = level.getGameTime();

		// Void drop below y = 80
		if (player.getY() <= Level13FdPlan.VOID_Y) {
			if (LevelExits.isOpen("void")) {
				LevelExits.use(player, "void");
			} else {
				// Safe recovery onto main origin corridor with sanity penalty so player never dies stuck in void
				double[] home = Level13FdPlan.arrivalCenter(0, 0);
				player.stopRiding();
				player.teleportTo(level, home[0], home[1], home[2], Set.of(), 0.0F, 0.0F, true);
				player.setDeltaMovement(Vec3.ZERO);
				player.resetFallDistance();
				player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, true, false, false));
				PlayerRpg.drainSanity(player, 30.0F);
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.void_fallback")
						.withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
			}
			return;
		}

		BlockPos below = player.blockPosition().below();
		if (level.getBlockState(below).is(Level13FdBlocks.STONE_PATH_ANOMALY)) {
			if (player.isCrouching()) {
				int prog = CROUCH_PROGRESS.getOrDefault(id, 0) + 1;
				CROUCH_PROGRESS.put(id, prog);
				if (prog % 15 == 0) {
					level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 0.1, player.getZ(), 6, 0.3, 0.1, 0.3, 0.02);
				}
				if (prog >= CROUCH_TICKS) {
					CROUCH_PROGRESS.remove(id);
					if (LevelExits.isOpen("1")) {
						LevelExits.use(player, "1");
					} else {
						player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.exit_pending_1")
								.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
					}
				}
				return;
			}
		}
		CROUCH_PROGRESS.remove(id);

		// White threshold (14) step check
		if (level.getBlockState(below).is(Level13FdBlocks.WHITE_THRESHOLD) && now >= RETRY_AT.getOrDefault(id, 0L)) {
			tryExit(player, "14", "message.noclip_backrooms.l13f.exit_pending_14");
		}

		// Rare collapse check to Level 45 when critically toxic or near zero sanity
		if ((Level13FdToxin.stageFor(Level13FdState.toxinTicks(player)) == Level13FdToxin.Stage.CRITICAL
				|| PlayerRpg.get(player).sanity() <= 5.0F)
				&& now >= RETRY_AT.getOrDefault(id, 0L)
				&& level.getRandom().nextInt(600) == 0) {
			tryExit(player, "45", "message.noclip_backrooms.l13f.exit_pending_45");
		}

		// Extremely rare spatial glitch hook (Level 996)
		if (now >= RETRY_AT.getOrDefault(id, 0L) && level.getRandom().nextInt(24000) == 0) {
			tryExit(player, "996", "message.noclip_backrooms.l13f.exit_pending_996");
		}
	}

	private static void tryExit(ServerPlayer player, String key, String fallbackMsg) {
		long now = player.level().getGameTime();
		if (now < RETRY_AT.getOrDefault(player.getUUID(), 0L)) return;
		RETRY_AT.put(player.getUUID(), now + 200);
		if (LevelExits.isOpen(key)) {
			LevelExits.use(player, key);
		} else {
			player.sendSystemMessage(Component.translatable(fallbackMsg).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
	}

	static void leave(ServerPlayer player) {
		CROUCH_PROGRESS.remove(player.getUUID());
		RETRY_AT.remove(player.getUUID());
	}
}
