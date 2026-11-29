package dev.noclip.backrooms.frontrooms;

import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.story.FirstTrip;
import dev.noclip.backrooms.core.story.Missions;
import dev.noclip.backrooms.core.trade.ShopRole;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The talks on screen at M.E.G. (the user, 2026-11-29), all with the camera held on whoever speaks, black bars and the
 * lines one by one (frontrooms.BriefingClient):
 * <ul>
 * <li>the first arrival: through the glowing door at the end of the cable the screen fills with its light; the player
 * wakes standing in front of the commander, who tells them where they are and what M.E.G. wants; then the first
 * assignment is theirs, no choosing (core.story.Missions.forceFirstMission);</li>
 * <li>dying on that first trip: M.E.G.'s search team found them; they wake from black in front of the commander, who
 * tells them so, then the same;</li>
 * <li>after the first assignment is brought home: M.E.G.'s exchanger (the buyer) walks up, says he saw what they brought
 * back, that they buy it and the Backrooms' common currency, and wants that currency (the quota starts).</li>
 * </ul>
 */
public final class Briefing {
	/** The commander's lines on the first arrival, in order (language keys briefing.noclip_backrooms.line.N). */
	public static final int LINES = 8;
	/** How long the door's light takes to fill the screen before the player is taken through (ticks). */
	static final int DOOR_TICKS = 24;
	/** If the client never says it is done (closed the game mid-way), what comes next comes anyway after this. */
	private static final int TIMEOUT_TICKS = 20 * 120;

	/** Someone hearing a talk out: what happens when they are done (or time runs out). */
	private record Pending(int until, Runnable then) {
	}

	private static final Map<UUID, Pending> PENDING = new HashMap<>();
	/** Came through the glowing door at the end of the cable, or brought back by M.E.G. after dying on the first trip. */
	private static final Set<UUID> THROUGH_DOOR = new HashSet<>();
	private static final Set<UUID> RESCUED = new HashSet<>();

	private Briefing() {
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(BriefingPayload.TYPE, BriefingPayload.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BriefingPayload.Done.TYPE, BriefingPayload.Done.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(BriefingPayload.Done.TYPE, (payload, ctx) ->
				ctx.server().execute(() -> finish(ctx.player())));
		Missions.setBriefing(Briefing::start);
		Missions.setFirstExchange(Briefing::exchanger);
		FirstTrip.setRescue(Briefing::rescue);
		dev.noclip.backrooms.core.trip.Report.setQuiet(player -> PENDING.containsKey(player.getUUID()));
		ServerTickEvents.END_SERVER_TICK.register(Briefing::tick);
	}

	/** Where the player stands to be briefed: in front of the commander's counter, looking at him. */
	public static Vec3 stand() {
		return stand(0);
	}

	/** The places in front of the counter, side by side, so a team being briefed together does not stand in one spot. */
	public static Vec3 stand(int slot) {
		InstituteLayout.Spot k = InstituteLayout.spot('k');
		int side = (slot + 1) / 2 * (slot % 2 == 1 ? -1 : 1);
		return new Vec3(k.x() + 0.5 + side * 1.3, InstituteLayout.FLOOR + 1, k.z() + 2.6 + (slot == 0 ? 0 : 0.4));
	}

	/** The commander's face. */
	static Vec3 face() {
		InstituteLayout.Spot k = InstituteLayout.spot('k');
		return new Vec3(k.x() + 0.5, InstituteLayout.FLOOR + 1 + 1.62, k.z() + 0.5);
	}

	/** Whether this player is hearing a talk right now. */
	public static boolean talking(ServerPlayer player) {
		return PENDING.containsKey(player.getUUID());
	}

	/** The door at the end of the cable: fills the screen with its light, then takes the player through. */
	public static void throughDoor(ServerPlayer player, Runnable take) {
		ServerPlayNetworking.send(player, BriefingPayload.talk("door", 0, 0, 0, List.of()));
		THROUGH_DOOR.add(player.getUUID());
		MinecraftServer server = player.level().getServer();
		Later.in(server, DOOR_TICKS, () -> {
			if (!player.isRemoved() && !player.hasDisconnected() && player.isAlive()) take.run();
		});
	}

	/**
	 * Died on the first trip: M.E.G. brings them in. They wake at the institute, in front of the commander, who tells them
	 * how they were found (if the team has not been briefed yet; else they simply wake there).
	 */
	static void rescue(ServerPlayer player) {
		RESCUED.add(player.getUUID());
		Home.send(player);
		MinecraftServer server = player.level().getServer();
		Later.in(server, 2, () -> {
			if (player.isRemoved() || player.hasDisconnected()) return;
			FirstTrip.markDone(player);
			if (!Missions.isBriefed(server)) start(player);
			else RESCUED.remove(player.getUUID());
		});
	}

	/** Called (via Missions) when someone of a team that has not been briefed gets home; returns whether it started. */
	static boolean start(ServerPlayer player) {
		if (PENDING.containsKey(player.getUUID())) return true;
		boolean rescued = RESCUED.remove(player.getUUID());
		boolean door = THROUGH_DOOR.remove(player.getUUID());
		if (player.level().dimension() != Home.FRONTROOMS || !(rescued || door)) return false;
		MinecraftServer server = player.level().getServer();
		int slot = Math.min(PENDING.size(), 6);
		PENDING.put(player.getUUID(), new Pending(server.getTickCount() + TIMEOUT_TICKS, () -> Missions.forceFirstMission(player)));
		// A tick later: the arrival's own teleport has settled.
		Later.in(server, 1, () -> {
			if (player.isRemoved() || player.hasDisconnected() || !(player.level() instanceof ServerLevel level) || level.dimension() != Home.FRONTROOMS) return;
			Vec3 at = stand(slot);
			Vec3 face = face();
			level.getChunk(net.minecraft.core.BlockPos.containing(at));
			player.stopRiding();
			player.teleportTo(level, at.x, at.y, at.z, java.util.Set.<Relative>of(), 180.0F, 8.0F, true);
			player.setDeltaMovement(Vec3.ZERO);
			List<String> lines = rescued ? rescueLines() : arrivalLines();
			ServerPlayNetworking.send(player, BriefingPayload.talk(rescued ? "talk_dark" : "talk", face.x, face.y, face.z, lines));
		});
		return true;
	}

	static List<String> arrivalLines() {
		List<String> lines = new ArrayList<>();
		for (int i = 1; i <= LINES; i++) lines.add("briefing.noclip_backrooms.line." + i);
		return lines;
	}

	/** The commander to someone M.E.G. found dead on the first trip: how they were found, then the rest of the briefing. */
	static List<String> rescueLines() {
		List<String> lines = new ArrayList<>();
		for (int i = 1; i <= 4; i++) lines.add("briefing.noclip_backrooms.rescue." + i);
		for (int i = 5; i <= LINES; i++) lines.add("briefing.noclip_backrooms.line." + i);
		return lines;
	}

	// ------------------------------------------------------------------ the exchanger walks up

	/** The exchanger's lines after the first assignment is brought home. */
	public static final int EXCHANGER_LINES = 5;
	/** Ticks the exchanger takes to walk up to the player. */
	private static final int WALK_TICKS = 70;

	/**
	 * After the first assignment's debrief (via Missions): the exchanger walks up to someone of the team at the
	 * institute and talks to everyone there; then {@code then} runs (the quota starts, the next assignment comes).
	 */
	static void exchanger(MinecraftServer server, Runnable then) {
		ServerLevel level = server.getLevel(Home.FRONTROOMS);
		List<ServerPlayer> here = level == null ? List.of() : level.players().stream().filter(p -> !p.isSpectator()).toList();
		Person buyer = level == null ? null : buyer(level);
		if (here.isEmpty() || buyer == null) {
			then.run();
			return;
		}
		ServerPlayer near = here.getFirst();
		Vec3 home = buyer.position();
		float homeYaw = buyer.getYRot();
		Vec3 target = near.position().add(near.getLookAngle().multiply(1, 0, 1).normalize().scale(1.8));
		List<String> lines = new ArrayList<>();
		for (int i = 1; i <= EXCHANGER_LINES; i++) lines.add("briefing.noclip_backrooms.exchanger." + i);
		// Everyone at the institute hears him out; when the last is done (or time is up), he goes back to his counter.
		Set<UUID> waiting = new HashSet<>();
		Runnable done = () -> {
			if (!buyer.isRemoved()) walk(server, buyer, buyer.position(), home, WALK_TICKS, homeYaw);
			then.run();
		};
		for (ServerPlayer p : here) {
			waiting.add(p.getUUID());
			PENDING.put(p.getUUID(), new Pending(server.getTickCount() + TIMEOUT_TICKS + WALK_TICKS, () -> {
				waiting.remove(p.getUUID());
				if (waiting.isEmpty()) done.run();
			}));
			ServerPlayNetworking.send(p, new BriefingPayload("scene", 0, 0, 0, lines, buyer.getId(), "briefing.noclip_backrooms.exchanger_name"));
		}
		walk(server, buyer, home, target, WALK_TICKS, Float.NaN);
	}

	/** Moves a person step by step (the client animates the legs from the movement), facing where it goes. */
	private static void walk(MinecraftServer server, Person person, Vec3 from, Vec3 to, int ticks, float endYaw) {
		Vec3 d = to.subtract(from);
		float yaw = (float) (Math.atan2(-d.x, d.z) * 180.0 / Math.PI);
		for (int t = 1; t <= ticks; t++) {
			double f = t / (double) ticks;
			Vec3 at = from.add(d.scale(f));
			boolean last = t == ticks;
			Later.in(server, t, () -> {
				if (person.isRemoved()) return;
				float face = last && !Float.isNaN(endYaw) ? endYaw : yaw;
				person.snapTo(at.x, at.y, at.z, face, 0);
				person.setYHeadRot(face);
				person.yBodyRot = face;
			});
		}
	}

	private static Person buyer(ServerLevel level) {
		InstituteLayout.Spot y = InstituteLayout.spot('y');
		AABB around = new AABB(y.x() - 10, InstituteLayout.FLOOR - 2, y.z() - 10, y.x() + 10, InstituteLayout.FLOOR + 6, y.z() + 10);
		List<Person> found = level.getEntitiesOfClass(Person.class, around, p -> p.isAlive() && p.entityTags().contains(ShopRole.BUYER.tag()));
		return found.isEmpty() ? null : found.getFirst();
	}

	// ------------------------------------------------------------------

	private static void finish(ServerPlayer player) {
		Pending pending = PENDING.remove(player.getUUID());
		if (pending != null) pending.then().run();
	}

	private static void tick(MinecraftServer server) {
		if (PENDING.isEmpty()) return;
		int now = server.getTickCount();
		List<Runnable> due = new ArrayList<>();
		PENDING.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player != null && now < entry.getValue().until()) return false;
			due.add(entry.getValue().then());
			return true;
		});
		due.forEach(Runnable::run);
	}
}
