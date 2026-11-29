package dev.noclip.backrooms.frontrooms;

import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.story.Missions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;

/**
 * The first arrival at M.E.G. (the user, 2026-11-29): going through the glowing door at the end of the cable, the
 * screen fills with its light; the player wakes standing in front of the commander's desk, who tells them where they
 * are and what M.E.G. wants of them (the camera held on him, black bars, the lines one by one); when he is done, the
 * first assignment is theirs, no choosing (core.story.Missions.forceFirstMission). Only until the team is briefed.
 */
public final class Briefing {
	/** The lines, in order (language keys briefing.noclip_backrooms.line.N). */
	public static final int LINES = 8;
	/** How long the door's light takes to fill the screen before the player is taken through (ticks). */
	static final int DOOR_TICKS = 24;
	/** If the client never says it is done (closed the game mid-way), the assignment comes anyway after this. */
	private static final int TIMEOUT_TICKS = 20 * 90;
	private static final Map<UUID, Integer> PENDING = new HashMap<>();
	/** Came through the glowing door at the end of the cable (the briefing is for that arrival only). */
	private static final java.util.Set<UUID> THROUGH_DOOR = new java.util.HashSet<>();

	private Briefing() {
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(BriefingPayload.TYPE, BriefingPayload.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BriefingPayload.Done.TYPE, BriefingPayload.Done.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(BriefingPayload.Done.TYPE, (payload, ctx) ->
				ctx.server().execute(() -> finish(ctx.player())));
		Missions.setBriefing(Briefing::start);
		dev.noclip.backrooms.core.trip.Report.setQuiet(player -> PENDING.containsKey(player.getUUID()));
		ServerTickEvents.END_SERVER_TICK.register(Briefing::tick);
	}

	/** Where the player stands to be briefed: in front of the commander's counter, looking at him. */
	public static Vec3 stand() {
		InstituteLayout.Spot k = InstituteLayout.spot('k');
		return new Vec3(k.x() + 0.5, InstituteLayout.FLOOR + 1, k.z() + 2.6);
	}

	/** The commander's face. */
	static Vec3 face() {
		InstituteLayout.Spot k = InstituteLayout.spot('k');
		return new Vec3(k.x() + 0.5, InstituteLayout.FLOOR + 1 + 1.62, k.z() + 0.5);
	}

	/** The door at the end of the cable: fills the screen with its light, then takes the player through. */
	public static void throughDoor(ServerPlayer player, Runnable take) {
		ServerPlayNetworking.send(player, new BriefingPayload("door", 0, 0, 0, List.of()));
		THROUGH_DOOR.add(player.getUUID());
		MinecraftServer server = player.level().getServer();
		server.schedule(new TickTask(server.getTickCount() + DOOR_TICKS, () -> {
			if (!player.isRemoved() && !player.hasDisconnected() && player.isAlive()) take.run();
		}));
	}

	/** Called (via Missions) when someone of a team that has not been briefed gets home; returns whether it started. */
	static boolean start(ServerPlayer player) {
		if (PENDING.containsKey(player.getUUID())) return true;
		if (player.level().dimension() != Home.FRONTROOMS || !THROUGH_DOOR.remove(player.getUUID())) return false;
		MinecraftServer server = player.level().getServer();
		PENDING.put(player.getUUID(), server.getTickCount() + TIMEOUT_TICKS);
		// A tick later: the arrival's own teleport has settled.
		server.schedule(new TickTask(server.getTickCount() + 1, () -> {
			if (player.isRemoved() || player.hasDisconnected() || !(player.level() instanceof ServerLevel level) || level.dimension() != Home.FRONTROOMS) return;
			Vec3 at = stand();
			Vec3 face = face();
			level.getChunk(net.minecraft.core.BlockPos.containing(at));
			player.stopRiding();
			player.teleportTo(level, at.x, at.y, at.z, java.util.Set.<Relative>of(), 180.0F, 8.0F, true);
			player.setDeltaMovement(Vec3.ZERO);
			List<String> lines = IntStream.rangeClosed(1, LINES).mapToObj(i -> "briefing.noclip_backrooms.line." + i).toList();
			ServerPlayNetworking.send(player, new BriefingPayload("talk", face.x, face.y, face.z, lines));
		}));
		return true;
	}

	private static void finish(ServerPlayer player) {
		if (PENDING.remove(player.getUUID()) == null) return;
		Missions.forceFirstMission(player);
	}

	private static void tick(MinecraftServer server) {
		if (PENDING.isEmpty()) return;
		int now = server.getTickCount();
		PENDING.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null) return true;
			if (now < entry.getValue()) return false;
			Missions.forceFirstMission(player);
			return true;
		});
	}
}
