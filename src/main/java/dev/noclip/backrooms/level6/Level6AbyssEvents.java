package dev.noclip.backrooms.level6;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import com.mojang.serialization.Codec;
import dev.noclip.backrooms.BackroomsMod;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * M04 Dynamic Acoustic Resonance Engine for the Level 6 Super Megastructure:
 * <b>The Anechoic Monolith Chasm (零號無響碑淵)</b>.
 * <p>
 * Manages the 3-organ tuning state machine (Organ A: Upper Wind Bell, Organ B: Middle Tuning Fork,
 * Organ C: Lower Sub-Hammer), 60-second full-chasm sonar pulse &amp; glyph-lighting climax,
 * Sanctum gate opening, calm sanity recovery aura, and {@code /backrooms l6abyss} playtest command.
 */
public final class Level6AbyssEvents {
	public static final int ORGAN_A_BIT = 1;
	public static final int ORGAN_B_BIT = 2;
	public static final int ORGAN_C_BIT = 4;
	public static final int ALL_ORGANS_MASK = ORGAN_A_BIT | ORGAN_B_BIT | ORGAN_C_BIT;

	/** Full-chasm resonance climax duration: 60 seconds = 1200 ticks. */
	public static final int RESONANCE_DURATION_TICKS = 1200;
	private static final int PULSE_INTERVAL_TICKS = 80; // every 4 seconds

	public enum Phase {
		DORMANT,
		TUNING,
		RESONATING,
		SANCTUM_OPEN
	}

	/** Per-region acoustic resonance state (tracked &amp; auto-cleared across world switches via ServerState). */
	public static final class AbyssProgress {
		int organsMask;
		Phase phase = Phase.DORMANT;
		int resonanceTicksLeft;
		int pulseStep;

		public Phase phase() {
			return phase;
		}

		public int organsActivatedCount() {
			return Integer.bitCount(organsMask);
		}

		/** Activates an organ bit (A=1, B=2, C=4). Returns true if newly activated. */
		public boolean activateOrgan(int bit) {
			if (phase == Phase.RESONATING || phase == Phase.SANCTUM_OPEN) return false;
			if ((organsMask & bit) != 0) return false;
			organsMask |= bit;
			if (organsMask == ALL_ORGANS_MASK) {
				phase = Phase.RESONATING;
				resonanceTicksLeft = RESONANCE_DURATION_TICKS;
				pulseStep = 0;
			} else {
				phase = Phase.TUNING;
			}
			return true;
		}

		/** Advances resonance countdown by {@code deltaTicks}; returns true on the exact tick the Sanctum opens. */
		public boolean tickResonance(int deltaTicks) {
			if (phase != Phase.RESONATING) return false;
			resonanceTicksLeft = Math.max(0, resonanceTicksLeft - deltaTicks);
			if (resonanceTicksLeft == 0) {
				phase = Phase.SANCTUM_OPEN;
				return true;
			}
			return false;
		}

		public void forceOpen() {
			organsMask = ALL_ORGANS_MASK;
			resonanceTicksLeft = 0;
			phase = Phase.SANCTUM_OPEN;
		}
	}

	/** Keyed by level and its seed too: each visit to Level 6 is a fresh instance with its own layout. */
	private static final Map<String, AbyssProgress> REGIONS = ServerState.track(new HashMap<>());

	/** Sanctums whose reward the player already took (kept with the player, through death and restarts). */
	private static final AttachmentType<List<String>> CLAIMED = AttachmentRegistry.create(BackroomsMod.id("l6_abyss_claimed"),
			builder -> builder.initializer(List::of).persistent(Codec.STRING.listOf()).copyOnDeath());

	private Level6AbyssEvents() {
	}

	static void register() {
		// Needed: the 60 s resonance countdown and sonar pulses run on their own, between clicks
		ServerTickEvents.END_SERVER_TICK.register(Level6AbyssEvents::tickServer);

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("backrooms")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("l6abyss")
								.executes(ctx -> teleportToNearestAbyss(ctx.getSource()))
								.then(Commands.literal("tp").executes(ctx -> teleportToNearestAbyss(ctx.getSource())))
								.then(Commands.literal("open").executes(ctx -> forceOpenCurrentAbyss(ctx.getSource())))
								.then(Commands.literal("status").executes(ctx -> printAbyssStatus(ctx.getSource()))))));
	}

	public static long regionKey(int rx, int rz) {
		return ((long) rx << 32) | (rz & 0xFFFFFFFFL);
	}

	public static AbyssProgress progressFor(ServerLevel level, int rx, int rz) {
		return REGIONS.computeIfAbsent(regionId(level, rx, rz), k -> new AbyssProgress());
	}

	private static String regionId(ServerLevel level, int rx, int rz) {
		long seed = Level6ChunkGenerator.planSeed(level.getChunkSource().randomState());
		return level.dimension() + "|" + Long.toHexString(seed) + "|" + rx + "|" + rz;
	}

	/** Called by {@link Level6AbyssOrganBlock}: a resonator bit, or {@link Level6AbyssOrganBlock#SANCTUM_CORE}. */
	static InteractionResult use(ServerLevel level, ServerPlayer player, BlockPos pos, int organ) {
		return switch (organ) {
			case ORGAN_A_BIT -> handleOrganClick(level, player, pos, organ, "message.noclip_backrooms.level6.abyss.organ_a");
			case ORGAN_B_BIT -> handleOrganClick(level, player, pos, organ, "message.noclip_backrooms.level6.abyss.organ_b");
			case ORGAN_C_BIT -> handleOrganClick(level, player, pos, organ, "message.noclip_backrooms.level6.abyss.organ_c");
			default -> handleSanctumCoreClick(level, player, pos);
		};
	}

	private static InteractionResult handleOrganClick(ServerLevel level, ServerPlayer player, BlockPos pos,
			int bit, String organMsgKey) {
		long seed = Level6ChunkGenerator.planSeed(level.getChunkSource().randomState());
		int rx = Level6Layout.regionCoord(pos.getX());
		int rz = Level6Layout.regionCoord(pos.getZ());
		if (!Level6MonolithAbyss.isAbyssRegion(seed, rx, rz)) return InteractionResult.PASS;

		AbyssProgress prog = progressFor(level, rx, rz);
		boolean newlyActivated = prog.activateOrgan(bit);

		// Play rich acoustic strike + sonar sweep
		level.playSound(null, pos, Level6Sounds.ABYSS_THUMPER, SoundSource.BLOCKS, 1.15F, 0.85F + level.getRandom().nextFloat() * 0.25F);
		level.playSound(null, pos, Level6Sounds.ABYSS_SONAR_PULSE, SoundSource.BLOCKS, 0.95F, 0.92F);
		emitLocalSonarRing(level, Vec3.atCenterOf(pos), 14.0, 40);

		if (!newlyActivated) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.abyss.organ_already")
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			return InteractionResult.SUCCESS;
		}

		int count = prog.organsActivatedCount();
		broadcastInRegion(level, rx, rz, Component.translatable(organMsgKey, count)
				.withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));

		if (prog.phase() == Phase.RESONATING) {
			BlockPos center = new BlockPos(rx * Level6Layout.REGION_SIZE + Level6MonolithAbyss.CENTER_X,
					Level6MonolithAbyss.MID_RING_Y + 4, rz * Level6Layout.REGION_SIZE + Level6MonolithAbyss.CENTER_Z);
			level.playSound(null, center, Level6Sounds.ABYSS_MONOLITH_DRONE, SoundSource.AMBIENT, 1.4F, 0.72F);
			broadcastInRegion(level, rx, rz, Component.translatable("message.noclip_backrooms.level6.abyss.resonance_start")
					.withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
		}
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult handleSanctumCoreClick(ServerLevel level, ServerPlayer player, BlockPos pos) {
		int rx = Level6Layout.regionCoord(pos.getX());
		int rz = Level6Layout.regionCoord(pos.getZ());

		level.playSound(null, pos, Level6Sounds.ABYSS_SONAR_PULSE, SoundSource.BLOCKS, 0.9F, 1.15F);
		emitLocalSonarRing(level, Vec3.atCenterOf(pos), 6.0, 28);
		PlayerRpg.restoreSanity(player, 25.0F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.abyss.sanctum_log")
				.withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));

		String id = regionId(level, rx, rz);
		List<String> claimed = player.getAttachedOrCreate(CLAIMED);
		if (!claimed.contains(id)) {
			List<String> updated = new ArrayList<>(claimed);
			updated.add(id);
			player.setAttached(CLAIMED, List.copyOf(updated));
			Economy.giveCoins(player, 180);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.abyss.sanctum_reward", 180)
					.withStyle(ChatFormatting.GOLD));
		}
		return InteractionResult.SUCCESS;
	}

	private static void tickServer(MinecraftServer server) {
		int tick = server.getTickCount();
		if ((tick % 10) != 0) return;
		ServerLevel level = Level6.active(server);
		if (level == null || level.players().isEmpty()) return;

		long seed = Level6ChunkGenerator.planSeed(level.getChunkSource().randomState());
		Set<Long> tickedRegions = new HashSet<>();

		for (ServerPlayer sp : level.players()) {
			int rx = Level6Layout.regionCoord(sp.getBlockX());
			int rz = Level6Layout.regionCoord(sp.getBlockZ());
			if (!Level6MonolithAbyss.isAbyssRegion(seed, rx, rz)) continue;

			int lx = Level6Layout.localCoord(sp.getBlockX());
			int lz = Level6Layout.localCoord(sp.getBlockZ());
			if (!Level6MonolithAbyss.inFootprint(lx, lz)) continue;

			AbyssProgress prog = progressFor(level, rx, rz);
			long rKey = regionKey(rx, rz);

			// Calm sanity recovery inside the opened Monolith Sanctum
			int adx = Math.abs(lx - Level6MonolithAbyss.CENTER_X);
			int adz = Math.abs(lz - Level6MonolithAbyss.CENTER_Z);
			if (prog.phase() == Phase.SANCTUM_OPEN
					&& adx <= 5 && adz <= 5
					&& sp.getBlockY() >= Level6MonolithAbyss.MID_RING_Y
					&& sp.getBlockY() <= Level6MonolithAbyss.MID_RING_Y + 9) {
				if ((tick % 40) == 0) {
					PlayerRpg.restoreSanity(sp, 1.5F);
				}
			}

			// Subtle anechoic heartbeat cue while dormant inside the open chasm
			if (prog.phase() == Phase.DORMANT && (tick % 80) == 0 && Level6MonolithAbyss.inOpenChasm(lx, lz)) {
				level.playSound(null, sp.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 0.45F, 0.72F);
			}

			// Per-region resonance & sonar pulse update (once per active Abyss region per tick)
			if (tickedRegions.add(rKey)) {
				tickAbyssRegion(level, rx, rz, prog, tick);
			}
		}
	}

	private static void tickAbyssRegion(ServerLevel level, int rx, int rz, AbyssProgress prog, int tick) {
		int baseX = rx * Level6Layout.REGION_SIZE;
		int baseZ = rz * Level6Layout.REGION_SIZE;

		// Tuning phase: every 6s emit local sonar outline rings from each activated organ
		if (prog.phase() == Phase.TUNING && (tick % 120) == 0) {
			if ((prog.organsMask & ORGAN_A_BIT) != 0) {
				emitLocalSonarRing(level, Vec3.atCenterOf(Level6MonolithAbyssFurnishing.ORGAN_A_ORIGIN.offset(baseX, 0, baseZ)), 16.0, 36);
			}
			if ((prog.organsMask & ORGAN_B_BIT) != 0) {
				emitLocalSonarRing(level, Vec3.atCenterOf(Level6MonolithAbyssFurnishing.ORGAN_B_ORIGIN.offset(baseX, 0, baseZ)), 16.0, 36);
			}
			if ((prog.organsMask & ORGAN_C_BIT) != 0) {
				emitLocalSonarRing(level, Vec3.atCenterOf(Level6MonolithAbyssFurnishing.ORGAN_C_ORIGIN.offset(baseX, 0, baseZ)), 16.0, 36);
			}
		}

		// 60-second full-chasm resonance climax
		if (prog.phase() == Phase.RESONATING) {
			boolean finished = prog.tickResonance(10);
			if ((tick % PULSE_INTERVAL_TICKS) == 0) {
				prog.pulseStep++;
				BlockPos center = new BlockPos(baseX + Level6MonolithAbyss.CENTER_X,
						Level6MonolithAbyss.MID_RING_Y + 4, baseZ + Level6MonolithAbyss.CENTER_Z);
				level.playSound(null, center, Level6Sounds.ABYSS_SONAR_PULSE, SoundSource.AMBIENT, 1.35F, 0.85F);
				if ((prog.pulseStep % 2) == 0) {
					level.playSound(null, center, Level6Sounds.ABYSS_MONOLITH_DRONE, SoundSource.AMBIENT, 1.25F, 0.70F);
				}
				emitFullChasmSonarWave(level, baseX, baseZ, prog.pulseStep);
				pulseMonolithGlyphBand(level, baseX, baseZ, prog.pulseStep);
			}
			if (finished) {
				openSanctumGate(level, baseX, baseZ);
				broadcastInRegion(level, rx, rz, Component.translatable("message.noclip_backrooms.level6.abyss.sanctum_opened")
						.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
			}
		}
	}

	private static void emitLocalSonarRing(ServerLevel level, Vec3 origin, double radius, int points) {
		for (int i = 0; i < points; i++) {
			double angle = (Math.PI * 2.0 * i) / points;
			double px = origin.x + Math.cos(angle) * radius;
			double pz = origin.z + Math.sin(angle) * radius;
			level.sendParticles(ParticleTypes.END_ROD, px, origin.y + 0.5, pz, 1, 0.05, 0.05, 0.05, 0.01);
		}
	}

	/** Outlines the 84-block suspended monolith, 4 suspension bridges, and chasm rim with cold-white sonar particles. */
	private static void emitFullChasmSonarWave(ServerLevel level, int baseX, int baseZ, int step) {
		double cx = baseX + Level6MonolithAbyss.CENTER_X + 0.5;
		double cz = baseZ + Level6MonolithAbyss.CENTER_Z + 0.5;
		int waveY = 18 + ((step * 12) % 78);

		// Expanding ring at monolith perimeter (r=11) & chasm rim (r=43)
		for (int i = 0; i < 48; i++) {
			double ang = (Math.PI * 2.0 * i) / 48.0;
			level.sendParticles(ParticleTypes.END_ROD,
					cx + Math.cos(ang) * 11.5, waveY, cz + Math.sin(ang) * 11.5, 1, 0.08, 0.3, 0.08, 0.01);
			if (i % 2 == 0) {
				level.sendParticles(ParticleTypes.SNOWFLAKE,
						cx + Math.cos(ang) * 43.0, Level6MonolithAbyss.MID_RING_Y + 2.5, cz + Math.sin(ang) * 43.0,
						1, 0.1, 0.4, 0.1, 0.01);
			}
		}
	}

	/** Sweeps RESONATING=true across glyph stone bands on the 20x20x84 monolith exterior. */
	private static void pulseMonolithGlyphBand(ServerLevel level, int baseX, int baseZ, int step) {
		int activeBandY = 24 + ((step % 12) * 6);
		int prevBandY = 24 + (((step + 11) % 12) * 6);
		setGlyphBandState(level, baseX, baseZ, prevBandY, false);
		setGlyphBandState(level, baseX, baseZ, activeBandY, true);
	}

	private static void setGlyphBandState(ServerLevel level, int baseX, int baseZ, int bandY, boolean resonating) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dy = 0; dy <= 1; dy++) {
			int y = bandY + dy;
			for (int d = -9; d <= 9; d++) {
				updateGlyphIfPresent(level, pos.set(baseX + Level6MonolithAbyss.CENTER_X + d, y, baseZ + Level6MonolithAbyss.CENTER_Z - 9), resonating);
				updateGlyphIfPresent(level, pos.set(baseX + Level6MonolithAbyss.CENTER_X + d, y, baseZ + Level6MonolithAbyss.CENTER_Z + 9), resonating);
				updateGlyphIfPresent(level, pos.set(baseX + Level6MonolithAbyss.CENTER_X - 9, y, baseZ + Level6MonolithAbyss.CENTER_Z + d), resonating);
				updateGlyphIfPresent(level, pos.set(baseX + Level6MonolithAbyss.CENTER_X + 9, y, baseZ + Level6MonolithAbyss.CENTER_Z + d), resonating);
			}
		}
	}

	private static void updateGlyphIfPresent(ServerLevel level, BlockPos pos, boolean resonating) {
		if (!level.hasChunkAt(pos)) return;
		BlockState st = level.getBlockState(pos);
		if (st.is(Level6Blocks.L6_ABYSS_GLYPH_STONE)
				&& st.getValue(Level6Blocks.AbyssGlyphStoneBlock.RESONATING) != resonating) {
			level.setBlock(pos, st.setValue(Level6Blocks.AbyssGlyphStoneBlock.RESONATING, resonating), 2);
		}
	}

	/** Slides open the 4x8 carved stone gate on the North face of the monolith into the Monolith Sanctum. */
	public static void openSanctumGate(ServerLevel level, int baseX, int baseZ) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int lx = Level6MonolithAbyss.CENTER_X - 2; lx <= Level6MonolithAbyss.CENTER_X + 1; lx++) {
			for (int lz = Level6MonolithAbyss.CENTER_Z - 9; lz <= Level6MonolithAbyss.CENTER_Z - 6; lz++) {
				for (int y = Level6MonolithAbyss.MID_RING_Y + 1; y <= Level6MonolithAbyss.MID_RING_Y + 8; y++) {
					pos.set(baseX + lx, y, baseZ + lz);
					if (level.hasChunkAt(pos) && !level.getBlockState(pos).isAir()) {
						level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
					}
				}
			}
		}
		// Keep key glyph bands softly glowing once the Sanctum is open
		for (int y = 30; y <= 84; y += 12) {
			setGlyphBandState(level, baseX, baseZ, y, true);
		}
		BlockPos gatePos = new BlockPos(baseX + Level6MonolithAbyss.CENTER_X,
				Level6MonolithAbyss.MID_RING_Y + 3, baseZ + Level6MonolithAbyss.CENTER_Z - 8);
		level.playSound(null, gatePos, Level6Sounds.ABYSS_GATE_OPEN, SoundSource.BLOCKS, 1.5F, 0.72F);
	}

	private static void broadcastInRegion(ServerLevel level, int rx, int rz, Component message) {
		for (ServerPlayer sp : level.players()) {
			if (Level6Layout.regionCoord(sp.getBlockX()) == rx && Level6Layout.regionCoord(sp.getBlockZ()) == rz) {
				sp.sendSystemMessage(message);
			}
		}
	}

	private static int teleportToNearestAbyss(net.minecraft.commands.CommandSourceStack source) {
		ServerPlayer player = source.getPlayer();
		if (player == null) return 0;
		ServerLevel l6 = Level6.open(source.getServer());
		if (l6 == null) return 0;

		long seed = Level6ChunkGenerator.planSeed(l6.getChunkSource().randomState());
		int rx = Level6.is(player.level()) ? Level6Layout.regionCoord(player.getBlockX()) : 0;
		int rz = Level6.is(player.level()) ? Level6Layout.regionCoord(player.getBlockZ()) : 0;
		int[] abyss = Level6MonolithAbyss.abyssRegionForSuperCell(seed, rx, rz);
		double tx = abyss[0] * Level6Layout.REGION_SIZE + Level6MonolithAbyss.LANDING_LOCAL_X + 0.5;
		double ty = Level6MonolithAbyss.MID_RING_Y + 1.0;
		double tz = abyss[1] * Level6Layout.REGION_SIZE + Level6MonolithAbyss.LANDING_LOCAL_Z + 0.5;

		player.stopRiding();
		player.teleportTo(l6, tx, ty, tz, Set.of(), 0.0F, 0.0F, true); // yaw=0 -> facing South straight at the monolith!
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		source.sendSuccess(() -> Component.literal("已傳送至《零號無響碑淵》區域 (" + abyss[0] + ", " + abyss[1] + ") 北側觀測環廊"), false);
		return 1;
	}

	private static int forceOpenCurrentAbyss(net.minecraft.commands.CommandSourceStack source) {
		ServerPlayer player = source.getPlayer();
		if (player == null || !Level6.is(player.level())) return 0;
		ServerLevel l6 = player.level();
		long seed = Level6ChunkGenerator.planSeed(l6.getChunkSource().randomState());
		int rx = Level6Layout.regionCoord(player.getBlockX());
		int rz = Level6Layout.regionCoord(player.getBlockZ());
		if (!Level6MonolithAbyss.isAbyssRegion(seed, rx, rz)) {
			source.sendFailure(Component.literal("你目前不在《零號無響碑淵》區域內（請先執行 /backrooms l6abyss）"));
			return 0;
		}
		AbyssProgress prog = progressFor(l6, rx, rz);
		prog.forceOpen();
		openSanctumGate(l6, rx * Level6Layout.REGION_SIZE, rz * Level6Layout.REGION_SIZE);
		source.sendSuccess(() -> Component.literal("已開啟《碑心無響聖所》北側刻文巨門！"), false);
		return 1;
	}

	private static int printAbyssStatus(net.minecraft.commands.CommandSourceStack source) {
		ServerPlayer player = source.getPlayer();
		if (player == null || !Level6.is(player.level())) return 0;
		ServerLevel l6 = player.level();
		long seed = Level6ChunkGenerator.planSeed(l6.getChunkSource().randomState());
		int rx = Level6Layout.regionCoord(player.getBlockX());
		int rz = Level6Layout.regionCoord(player.getBlockZ());
		int[] abyss = Level6MonolithAbyss.abyssRegionForSuperCell(seed, rx, rz);
		AbyssProgress prog = progressFor(l6, abyss[0], abyss[1]);
		source.sendSuccess(() -> Component.literal("最近碑淵區=(" + abyss[0] + "," + abyss[1] + ") 狀態=" + prog.phase()
				+ " 已啟用諧振器=" + prog.organsActivatedCount() + "/3"), false);
		return 1;
	}
}
