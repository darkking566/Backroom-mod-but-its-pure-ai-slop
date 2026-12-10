package dev.noclip.backrooms.core.field;

import dev.noclip.backrooms.core.floors.Floors;
import dev.noclip.backrooms.core.quota.Quota;
import dev.noclip.backrooms.core.quota.QuotaMath;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The camcorder and its tapes. Used, the camcorder is raised on its holder's screen; recording starts and stops from
 * there, and records what they see and hear (their client) until stopped, put away, or 30 seconds are up; the tape comes up to the server, is kept in the world save, and becomes a
 * recording. Whoever holds a recording can watch it anywhere, on their own screen; it sells to the buyer. What it is worth is decided here, from
 * what was in front of the holder while it ran.
 */
public final class Tapes {
	private static final Logger LOG = LoggerFactory.getLogger(Tapes.class);
	private static final String ID_KEY = "tape";
	/** A tape shorter than this shows nothing worth paying for. */
	private static final int MIN_TICKS = 60, UPLOAD_TICKS = 1200, WATCH_COOLDOWN = 40;

	private static final class Session {
		final UUID tape = UUID.randomUUID();
		final int started;
		final ResourceKey<Level> dimension;
		final String where;
		/** What has been on it, each subject once. */
		final Map<String, Evidence.Shot> seen = new LinkedHashMap<>();
		final TapeData.Assembly upload = new TapeData.Assembly();
		UUID player;
		int ended;

		Session(ServerPlayer player, int now) {
			this.player = player.getUUID();
			this.started = now;
			this.dimension = player.level().dimension();
			String key = Floors.key(player.level());
			this.where = key == null ? "" : key;
		}
	}

	/** By player: recording now. */
	private static final Map<UUID, Session> RECORDING = new HashMap<>();
	/** By tape: stopped, waiting for the client to send it. */
	private static final Map<UUID, Session> UPLOADING = new HashMap<>();

	/** How long night vision runs on one point of the camcorder's battery (its wear), in ticks. */
	public static final int NIGHT_TICKS_PER_POINT = 300;
	/** By player: night vision on, and for how many ticks since the last point it cost. */
	private static final Map<UUID, Integer> NIGHT = dev.noclip.backrooms.core.ServerState.track(new HashMap<>());

	/** Raises or lowers the camcorder's viewfinder; set by the client. */
	public static Runnable raise = () -> {
	};

	private Tapes() {
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(TapePayloads.Record.TYPE, TapePayloads.Record.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TapePayloads.Chunk.TYPE, TapePayloads.Chunk.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TapePayloads.Chunk.TYPE, TapePayloads.Chunk.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TapePayloads.Toggle.TYPE, TapePayloads.Toggle.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TapePayloads.Chunk.TYPE, (payload, context) -> receive(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(TapePayloads.Toggle.TYPE, (payload, context) -> toggle(context.player(), payload.on()));
		PayloadTypeRegistry.serverboundPlay().register(TapePayloads.Night.TYPE, TapePayloads.Night.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TapePayloads.Night.TYPE, (payload, context) -> {
			if (payload.on() && holding(context.player()) != null) NIGHT.putIfAbsent(context.player().getUUID(), 0);
			else NIGHT.remove(context.player().getUUID());
		});
		ServerTickEvents.END_SERVER_TICK.register(Tapes::tick);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			RECORDING.clear();
			UPLOADING.clear();
		});
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		UPLOADING.values().removeIf(s -> now - s.ended > UPLOAD_TICKS);
		// Night vision drains the battery while it is on; put away, it is off.
		NIGHT.entrySet().removeIf(e -> {
			ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
			InteractionHand hand = player == null || !player.isAlive() ? null : holding(player);
			if (hand == null) return true;
			if (e.getValue() + 1 < NIGHT_TICKS_PER_POINT) {
				e.setValue(e.getValue() + 1);
				return false;
			}
			e.setValue(0);
			player.getItemInHand(hand).hurtAndBreak(1, player, hand);
			return false;
		});
		for (Iterator<Session> it = RECORDING.values().iterator(); it.hasNext(); ) {
			Session session = it.next();
			ServerPlayer player = server.getPlayerList().getPlayer(session.player);
			if (player == null) {
				it.remove();
				continue;
			}
			// Dying loses the tape.
			if (!player.isAlive() || player.isSpectator()) {
				it.remove();
				ServerPlayNetworking.send(player, new TapePayloads.Record(session.tape, false));
				continue;
			}
			InteractionHand hand = holding(player);
			int age = now - session.started;
			if (hand == null || player.level().dimension() != session.dimension || age >= TapeData.MAX_SECONDS * 20) {
				it.remove();
				stop(player, session, hand);
				continue;
			}
			if (age % 20 == 10) {
				Evidence.Shot shot = Evidence.frame(player, 1);
				if (!shot.id().equals("scene")) session.seen.putIfAbsent(shot.id(), shot);
				if (Evidence.subjectInFrame(player, 1) instanceof dev.noclip.backrooms.monsters.photoshop.Photoshop ps) {
					ps.onFilmedBy(player);
				}
			}
		}
	}

	/** Starts or stops recording, as asked from the viewfinder. */
	private static void toggle(ServerPlayer player, boolean on) {
		if (!on) {
			Session session = RECORDING.remove(player.getUUID());
			if (session != null) stop(player, session, holding(player));
			return;
		}
		InteractionHand hand = holding(player);
		if (hand == null || !player.isAlive() || player.isSpectator() || RECORDING.containsKey(player.getUUID())) return;
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) return;
		// A second before another tape can be started.
		player.getCooldowns().addCooldown(stack, 20);
		Session session = new Session(player, player.level().getServer().getTickCount());
		RECORDING.put(player.getUUID(), session);
		ServerPlayNetworking.send(player, new TapePayloads.Record(session.tape, true));
	}

	private static InteractionHand holding(ServerPlayer player) {
		if (player.getMainHandItem().is(FieldKit.CAMCORDER)) return InteractionHand.MAIN_HAND;
		return player.getOffhandItem().is(FieldKit.CAMCORDER) ? InteractionHand.OFF_HAND : null;
	}

	private static void stop(ServerPlayer player, Session session, InteractionHand hand) {
		session.ended = player.level().getServer().getTickCount();
		if (session.ended - session.started < MIN_TICKS) session.seen.clear();
		UPLOADING.put(session.tape, session);
		ServerPlayNetworking.send(player, new TapePayloads.Record(session.tape, false));
		if (hand != null) player.getItemInHand(hand).hurtAndBreak(1, player, hand);
		player.sendOverlayMessage(Component.translatable("tape.noclip_backrooms.stopped"));
	}

	private static void receive(ServerPlayer player, TapePayloads.Chunk chunk) {
		Session session = UPLOADING.get(chunk.tape());
		if (session == null || !session.player.equals(player.getUUID())) return;
		MinecraftServer server = player.level().getServer();
		try {
			byte[] bytes = session.upload.add(chunk.index(), chunk.total(), chunk.data());
			if (bytes == null) return;
			UPLOADING.remove(chunk.tape());
			TapeData.decode(bytes);
			Path file = file(server, chunk.tape());
			Files.createDirectories(file.getParent());
			Files.write(file, bytes);
		} catch (IOException e) {
			UPLOADING.remove(chunk.tape());
			LOG.warn("Could not keep tape {} from {}", chunk.tape(), player.getScoreboardName(), e);
			player.sendOverlayMessage(Component.translatable("tape.noclip_backrooms.lost").withStyle(ChatFormatting.RED));
			return;
		}
		give(player, session);
	}

	private static void give(ServerPlayer player, Session session) {
		int value = Math.max(5, session.seen.values().stream().mapToInt(Evidence.Shot::value).sum());
		CompoundTag tag = new CompoundTag();
		tag.putString(ID_KEY, session.tape.toString());
		tag.putString("level", session.where);
		tag.putInt("value", value);
		tag.putInt("day", QuotaMath.day(Quota.data(player.level().getServer()).homeTicks()));
		ItemStack tape = new ItemStack(FieldKit.RECORDING);
		tape.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		String where = session.where.isEmpty() ? "?" : session.where;
		tape.set(DataComponents.CUSTOM_NAME, Component.translatable("item.noclip_backrooms.recorded_tape.of", where, value)
				.withStyle(style -> style.withItalic(false)));
		if (!player.getInventory().add(tape)) player.drop(tape, false);
		// What is on the tape counts for photo assignments, as a photo of it would.
		for (String subject : session.seen.keySet()) {
			dev.noclip.backrooms.core.guild.Contracts.onPhoto(player, subject, session.where);
		}
		player.sendOverlayMessage(Component.translatable("tape.noclip_backrooms.saved", value));
	}

	// shortcut: a tape destroyed other than by selling leaves its file (a few MB at most); clean up if saves grow.
	private static Path file(MinecraftServer server, UUID id) {
		return server.getWorldPath(LevelResource.ROOT).resolve("noclip_backrooms_tapes").resolve(id + ".tape");
	}

	private static UUID id(ItemStack tape) {
		CustomData data = tape.get(DataComponents.CUSTOM_DATA);
		String id = data == null ? "" : data.copyTag().getStringOr(ID_KEY, "");
		try {
			return id.isEmpty() ? null : UUID.fromString(id);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/** Sold: the film goes with it. */
	static void forget(MinecraftServer server, ItemStack tape) {
		UUID id = id(tape);
		if (id == null) return;
		try {
			Files.deleteIfExists(file(server, id));
		} catch (IOException e) {
			LOG.warn("Could not delete tape {}", id, e);
		}
	}

	private static void watch(ServerPlayer player, ItemStack tape) {
		UUID id = id(tape);
		try {
			if (id == null) throw new IOException("no tape id");
			Path file = file(player.level().getServer(), id);
			if (Files.size(file) > TapeData.MAX_BYTES) throw new IOException("too large");
			byte[] bytes = Files.readAllBytes(file);
			int total = TapeData.chunks(bytes);
			for (int i = 0; i < total; i++) ServerPlayNetworking.send(player, new TapePayloads.Chunk(id, i, total, TapeData.chunk(bytes, i)));
			player.getCooldowns().addCooldown(tape, WATCH_COOLDOWN);
		} catch (IOException e) {
			LOG.warn("Could not play tape {}", id, e);
			player.sendOverlayMessage(Component.translatable("tape.noclip_backrooms.lost").withStyle(ChatFormatting.RED));
		}
	}

	static final class Camcorder extends Item {
		Camcorder(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			// The viewfinder is the holder's screen alone: nothing changes here until it asks to record.
			if (level.isClientSide()) raise.run();
			return InteractionResult.CONSUME;
		}
	}

	/** A recorded tape: use it to watch it. */
	static final class Recorded extends Item {
		Recorded(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
			if (player instanceof ServerPlayer serverPlayer) watch(serverPlayer, stack);
			return InteractionResult.SUCCESS;
		}
	}
}
