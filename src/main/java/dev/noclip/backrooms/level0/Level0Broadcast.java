package dev.noclip.backrooms.level0;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * Overhead PA intercom broadcast event in Level 0 (inspired by Found Footage intercom sequences):
 * occasionally crackles to life from the ceiling speakers above the corridors with a vintage chime,
 * brief lamp flicker, muffled facility announcements, distorted static, or uncanny reversed broadcasts.
 */
public final class Level0Broadcast {
	private static final int INITIAL_GRACE_TICKS = 1800; // 90s calm window on first entering Level 0
	private static final int COOLDOWN_MIN_TICKS = 3600; // 3m minimum between broadcasts
	private static final int COOLDOWN_RANGE_TICKS = 2400; // up to 5m
	private static final int NORMAL_LINES = 4;
	private static final int DISTORTED_LINES = 3;
	private static final int EERIE_LINES = 3;

	public enum Kind {
		NORMAL,
		DISTORTED,
		EERIE
	}

	private record ActiveBroadcast(
			Kind kind,
			int lineIndex,
			BlockPos speakerPos,
			int startedTick,
			boolean messageSent,
			List<BlockPos> flickeredLamps,
			boolean lampsRestored
	) {
	}

	private static final Map<UUID, Integer> NEXT_ALLOWED = new HashMap<>();
	private static final Map<UUID, ActiveBroadcast> ACTIVE = new HashMap<>();

	private Level0Broadcast() {
	}

	/** Whether a broadcast event is currently playing for this player (pauses calm sanity recovery). */
	public static boolean isActive(ServerPlayer player) {
		return ACTIVE.containsKey(player.getUUID());
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> clearAll());
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			ServerLevel level0 = server.getLevel(Level0.LEVEL_0);
			if (level0 != null) {
				for (ActiveBroadcast b : ACTIVE.values()) {
					restoreLamps(level0, b.flickeredLamps());
				}
			}
			clearAll();
		});
		ServerTickEvents.END_SERVER_TICK.register(Level0Broadcast::tick);

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("backrooms")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("l0event")
								.then(Commands.literal("broadcast")
										.executes(ctx -> runCommand(ctx.getSource(), null))
										.then(Commands.literal("normal").executes(ctx -> runCommand(ctx.getSource(), Kind.NORMAL)))
										.then(Commands.literal("distorted").executes(ctx -> runCommand(ctx.getSource(), Kind.DISTORTED)))
										.then(Commands.literal("eerie").executes(ctx -> runCommand(ctx.getSource(), Kind.EERIE)))))));
	}

	private static int runCommand(net.minecraft.commands.CommandSourceStack source, Kind kind) {
		ServerPlayer player = source.getPlayer();
		if (player == null || player.level().dimension() != Level0.LEVEL_0) return 0;
		ServerLevel level = player.level();
		Kind chosen = kind != null ? kind : pickKind(level.getRandom());
		boolean started = trigger(level, player, chosen, level.getServer().getTickCount());
		source.sendSuccess(() -> Component.literal("Level 0 broadcast (" + chosen + ") triggered=" + started), false);
		return started ? 1 : 0;
	}

	private static void clearAll() {
		NEXT_ALLOWED.clear();
		ACTIVE.clear();
	}

	private static void tick(MinecraftServer server) {
		ServerLevel level = server.getLevel(Level0.LEVEL_0);
		if (level == null) return;
		int now = server.getTickCount();
		long seed = Level0ChunkGenerator.mazeSeed(level.getChunkSource().randomState());
		RandomSource random = level.getRandom();

		tickActive(server, level, now);

		// Clean up cooldowns for players who left Level 0.
		NEXT_ALLOWED.keySet().removeIf(id -> {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			return p == null || p.level().dimension() != Level0.LEVEL_0;
		});

		if (now % 20 != 0) return;

		for (ServerPlayer player : level.players()) {
			if (player.isSpectator() || player.isCreative() || !player.isAlive()) continue;
			UUID id = player.getUUID();
			NEXT_ALLOWED.putIfAbsent(id, now + INITIAL_GRACE_TICKS);
			if (ACTIVE.containsKey(id) || now < NEXT_ALLOWED.getOrDefault(id, 0)) continue;

			BlockPos origin = player.blockPosition();
			Maze.Zone zone = Maze.zoneAt(seed, origin.getX(), origin.getZ());
			if (zone == Maze.Zone.RED_ROOM || ManilaRoomPlan.nearbyRoom(seed, origin.getX(), origin.getZ(), 18) != null) {
				continue;
			}
			// Roughly ~1/180 per second once cooldown expires (~3 minutes average wait).
			if (random.nextInt(180) == 0) {
				trigger(level, player, pickKind(random), now);
			}
		}
	}

	/** Starts an overhead intercom broadcast near the player; returns false if one is already running. */
	public static boolean trigger(ServerLevel level, ServerPlayer player, Kind kind, int now) {
		UUID id = player.getUUID();
		if (ACTIVE.containsKey(id)) return false;

		RandomSource rng = level.getRandom();
		Vec3 look = player.getLookAngle().multiply(1, 0, 1);
		double len = look.length();
		double dx = len > 1e-4 ? (look.x / len) * 6.0 : 0.0;
		double dz = len > 1e-4 ? (look.z / len) * 6.0 : 6.0;
		BlockPos speaker = BlockPos.containing(player.getX() + dx, Level0ChunkGenerator.CEILING_Y - 0.3, player.getZ() + dz);

		List<BlockPos> flickered = flickerNearbyLamps(level, player.blockPosition(), kind == Kind.EERIE ? 3 : 2);
		if (kind == Kind.EERIE) {
			level.playSound(null, speaker, ModSounds.INTERCOM_EERIE, SoundSource.AMBIENT, 0.85F, 0.96F + rng.nextFloat() * 0.08F);
		} else {
			level.playSound(null, speaker, ModSounds.INTERCOM_CHIME, SoundSource.AMBIENT, 0.80F, 0.97F + rng.nextFloat() * 0.06F);
		}

		int lineCount = switch (kind) {
			case NORMAL -> NORMAL_LINES;
			case DISTORTED -> DISTORTED_LINES;
			case EERIE -> EERIE_LINES;
		};
		ACTIVE.put(id, new ActiveBroadcast(kind, rng.nextInt(lineCount), speaker, now, false, flickered, false));
		NEXT_ALLOWED.put(id, now + COOLDOWN_MIN_TICKS + rng.nextInt(COOLDOWN_RANGE_TICKS));
		return true;
	}

	private static void tickActive(MinecraftServer server, ServerLevel level, int now) {
		for (Iterator<Map.Entry<UUID, ActiveBroadcast>> it = ACTIVE.entrySet().iterator(); it.hasNext(); ) {
			var entry = it.next();
			ActiveBroadcast b = entry.getValue();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			int age = now - b.startedTick();

			if (player == null || !player.isAlive() || player.level().dimension() != Level0.LEVEL_0) {
				restoreLamps(level, b.flickeredLamps());
				it.remove();
				continue;
			}

			// Restore the brief lamp blink after 14 ticks (~0.7s).
			if (!b.lampsRestored() && age >= 14) {
				restoreLamps(level, b.flickeredLamps());
				b = new ActiveBroadcast(b.kind(), b.lineIndex(), b.speakerPos(), b.startedTick(), b.messageSent(), b.flickeredLamps(), true);
				entry.setValue(b);
			}

			// At 30 ticks (~1.5s, right as the chime tails off), play static + deliver the PA broadcast line.
			if (!b.messageSent() && age >= 30) {
				deliverBroadcast(level, player, b);
				b = new ActiveBroadcast(b.kind(), b.lineIndex(), b.speakerPos(), b.startedTick(), true, b.flickeredLamps(), b.lampsRestored());
				entry.setValue(b);
			}

			// End broadcast at 135 ticks (~6.75s) with a faint PA relay click off.
			if (age >= 135) {
				level.playSound(null, b.speakerPos(), SoundEvents.LEVER_CLICK, SoundSource.AMBIENT, 0.45F, 0.52F);
				restoreLamps(level, b.flickeredLamps());
				it.remove();
			}
		}
	}

	private static void deliverBroadcast(ServerLevel level, ServerPlayer player, ActiveBroadcast b) {
		String prefix = switch (b.kind()) {
			case NORMAL -> "normal";
			case DISTORTED -> "distorted";
			case EERIE -> "eerie";
		};
		ChatFormatting color = switch (b.kind()) {
			case NORMAL -> ChatFormatting.YELLOW;
			case DISTORTED -> ChatFormatting.GRAY;
			case EERIE -> ChatFormatting.DARK_RED;
		};
		Component line = Component.translatable("message.noclip_backrooms.level0.broadcast." + prefix + "." + b.lineIndex())
				.withStyle(color);
		player.sendOverlayMessage(line);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.level0.broadcast.tag")
				.withStyle(ChatFormatting.DARK_GRAY)
				.append(Component.literal(" "))
				.append(line));

		if (b.kind() != Kind.EERIE) {
			level.playSound(null, b.speakerPos(), ModSounds.INTERCOM_STATIC, SoundSource.AMBIENT,
					b.kind() == Kind.DISTORTED ? 0.85F : 0.62F, b.kind() == Kind.DISTORTED ? 0.88F : 1.0F);
		}
		if (!player.isCreative()) {
			switch (b.kind()) {
				case NORMAL -> PlayerRpg.drainSanity(player, 1.5F);
				case DISTORTED -> PlayerRpg.drainSanity(player, 3.0F);
				case EERIE -> {
					PlayerRpg.drainSanity(player, 4.5F);
					player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0, true, false, true));
					ShadowHallucination.triggerNear(level, player);
				}
			}
		}
	}

	private static Kind pickKind(RandomSource rng) {
		int roll = rng.nextInt(100);
		if (roll < 45) return Kind.NORMAL;
		if (roll < 80) return Kind.DISTORTED;
		return Kind.EERIE;
	}

	private static List<BlockPos> flickerNearbyLamps(ServerLevel level, BlockPos origin, int maxCount) {
		List<BlockPos> turnedOff = new ArrayList<>();
		for (int dx = -10; dx <= 10 && turnedOff.size() < maxCount; dx++) {
			for (int dz = -10; dz <= 10 && turnedOff.size() < maxCount; dz++) {
				BlockPos p = new BlockPos(origin.getX() + dx, Level0ChunkGenerator.CEILING_Y, origin.getZ() + dz);
				if (level.isLoaded(p) && level.getBlockState(p).is(ModBlocks.FLUORESCENT_LIGHT)) {
					level.setBlock(p, ModBlocks.BROKEN_FLUORESCENT_LIGHT.defaultBlockState(), Block.UPDATE_ALL);
					turnedOff.add(p);
				}
			}
		}
		return turnedOff;
	}

	private static void restoreLamps(ServerLevel level, List<BlockPos> lamps) {
		for (BlockPos p : lamps) {
			if (level.isLoaded(p) && level.getBlockState(p).is(ModBlocks.BROKEN_FLUORESCENT_LIGHT)) {
				level.setBlock(p, ModBlocks.FLUORESCENT_LIGHT.defaultBlockState(), Block.UPDATE_ALL);
			}
		}
	}
}
