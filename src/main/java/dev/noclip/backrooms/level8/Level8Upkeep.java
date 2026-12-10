package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.Routes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Empty Nest's waymark crew at work (主企劃 四.1 and 四.8, B12): every few minutes the crew walks out of the hall and
 * off along the avenue to repaint the stalest stretches of waymarks; each one who comes back repaints a stretch. A
 * stretch not repainted fades a step every {@value #FADE_MINUTES} minutes, down to barely there (Level8WaymarkBlock.FADE).
 * With the crew dead or lost, the avenue slowly goes dark; newcomers (Level8Camp) take the crew's places in time.
 * <p>shortcut: once out of sight they are off the world and the trip is a timer (entities in unloaded chunks stand
 * still, and the stretches lie up to 2,000 blocks off); they are not met on the road. While nobody is near the outpost
 * the crew's trips go on as numbers, with no one lost.
 * <p>shortcut: all of this is in memory; a restart repaints everything.
 */
final class Level8Upkeep {
	/** Markers in a stretch, repainted together. */
	static final int STRETCH = 10;
	static final int FADE_MINUTES = 20;
	static final long FADE_STEP = FADE_MINUTES * 60 * 20L;
	static final int TRIP_TICKS = 3 * 60 * 20, REST_TICKS = 2 * 60 * 20;
	/** The chance each one of the crew does not come back from a trip. */
	static final double LOST = 0.08;
	/** How far down the walkway they walk before they are out of sight. */
	private static final int OUT = 15;

	private static final class Away {
		final UUID id;
		final String look;
		final float health;

		Away(UUID id, String look, float health) {
			this.id = id;
			this.look = look;
			this.health = health;
		}
	}

	private static final class State {
		final long[] painted;
		/** The crew walking out (still in the world) and the crew out of sight, and when they are due back. */
		final List<UUID> leaving = new ArrayList<>();
		final List<Away> away = new ArrayList<>();
		final List<UUID> returning = new ArrayList<>();
		final Map<UUID, List<BlockPos>> paths = new java.util.HashMap<>();
		int[] stretches = new int[0];
		boolean east;
		long back, rest;
		/** The crew at home when the outpost was last loaded (trips go on as numbers without it). */
		int crewHome = 2;

		State(long now) {
			painted = new long[stretches()];
			Arrays.fill(painted, now);
			rest = now + REST_TICKS;
		}
	}

	private static final Map<ServerLevel, State> STATES = ServerState.track(new WeakHashMap<>());

	private Level8Upkeep() {
	}

	static void register() {
		PlayerTicks.register(Level8Upkeep::refresh);
	}

	static int stretches() {
		return (Level8Avenue.marks().size() + STRETCH - 1) / STRETCH;
	}

	static int stretchOf(int markNumber) {
		return (markNumber - 1) / STRETCH;
	}

	/** How faded a marker last repainted at {@code painted} is by {@code now}: 0 fresh .. 3 barely there. */
	static int fade(long painted, long now) {
		return (int) Math.max(0, Math.min(3, (now - painted) / FADE_STEP));
	}

	private static State state(ServerLevel level) {
		return STATES.computeIfAbsent(level, l -> new State(l.getGameTime()));
	}

	static boolean away(Person person) {
		return STATES.values().stream().anyMatch(s -> s.leaving.contains(person.getUUID()) || s.returning.contains(person.getUUID()));
	}

	static boolean anyAway(ServerLevel level) {
		State s = STATES.get(level);
		return s != null && !s.away.isEmpty();
	}

	static long awayCount(ServerLevel level, String role) {
		State s = STATES.get(level);
		return s == null || !role.equals("crew") ? 0 : s.away.size();
	}

	/** Called by Level8Camp each tick while someone is near the outpost (its people are loaded). */
	static void tick(ServerLevel level, long ignored) {
		State s = state(level);
		long now = level.getGameTime();
		List<Person> people = Level8Camp.people(level);
		s.crewHome = (int) people.stream().filter(p -> Level8Camp.is(p, "crew") && !s.leaving.contains(p.getUUID())).count();
		walk(level, s, s.leaving, true);
		walk(level, s, s.returning, false);
		if (s.away.isEmpty() && s.leaving.isEmpty() && now >= s.rest) {
			List<Person> crew = people.stream().filter(p -> Level8Camp.is(p, "crew") && p.isAlive() && p.getHealth() >= 14
					&& !s.returning.contains(p.getUUID())).toList();
			if (!crew.isEmpty()) start(s, crew, now);
			else s.rest = now + REST_TICKS;
		}
		if (!s.away.isEmpty() && s.leaving.isEmpty() && now >= s.back) home(level, s, now, level.getRandom()::nextDouble);
	}

	/** Sets the crew off for the stalest stretches, one each. */
	static void start(State s, List<Person> crew, long now) {
		Integer[] order = new Integer[s.painted.length];
		for (int i = 0; i < order.length; i++) order[i] = i;
		Arrays.sort(order, (a, b) -> Long.compare(s.painted[a], s.painted[b]));
		s.stretches = new int[Math.min(crew.size(), order.length)];
		for (int i = 0; i < s.stretches.length; i++) s.stretches[i] = order[i];
		// Toward the first of them: back up the avenue (west of the outpost's marker) or on down it.
		s.east = s.stretches[0] >= stretchOf(Level8Avenue.OUTPOST_AT / Level8Avenue.MARK_EVERY);
		for (Person p : crew) {
			s.leaving.add(p.getUUID());
			Camps.forget(p);
		}
	}

	private static Vec3 out(State s) {
		return new Vec3(Level8Outpost.CX + (s.east ? OUT : -OUT) + 0.5, Level8Outpost.FLOOR, Level8Outpost.CZ + 0.5);
	}

	/** One tick of the crew walking out of the hall (or back in); off the world once out of sight. */
	private static void walk(ServerLevel level, State s, List<UUID> who, boolean leaving) {
		for (var it = who.iterator(); it.hasNext(); ) {
			UUID id = it.next();
			if (!(level.getEntity(id) instanceof Person p) || !p.isAlive()) {
				s.paths.remove(id);
				it.remove();
				continue;
			}
			BlockPos target = leaving ? BlockPos.containing(out(s)) : Level8Outpost.middle();
			List<BlockPos> path = s.paths.computeIfAbsent(id, k -> {
				List<BlockPos> way = Routes.find(p.blockPosition(), target, at -> Camps.walkable(level, at));
				return way != null ? new ArrayList<>(way) : new ArrayList<>(List.of(target));
			});
			while (!path.isEmpty() && Vec3.atBottomCenterOf(path.getFirst()).subtract(p.position()).horizontalDistance() < 0.1) path.removeFirst();
			if (path.isEmpty()) {
				s.paths.remove(id);
				it.remove();
				if (leaving) {
					s.away.add(new Away(p.getUUID(), Level8Camp.look(p), p.getHealth()));
					p.discard();
				}
				continue;
			}
			Vec3 node = Vec3.atBottomCenterOf(path.getFirst());
			Vec3 gap = new Vec3(node.x - p.getX(), 0, node.z - p.getZ());
			Camps.face(p, node);
			Vec3 step = gap.length() > 0.08 ? gap.normalize().scale(0.08) : gap;
			p.move(MoverType.SELF, new Vec3(step.x, -0.1, step.z));
		}
		if (leaving && who.isEmpty() && !s.away.isEmpty() && s.back == 0) s.back = level.getGameTime() + TRIP_TICKS;
	}

	/** The trip is over: who comes back (each lost when its roll is under {@link #LOST}) repaints a stretch. */
	static void home(ServerLevel level, State s, long now, java.util.function.DoubleSupplier roll) {
		int back = 0;
		for (int i = 0; i < s.away.size(); i++) {
			Away a = s.away.get(i);
			if (roll.getAsDouble() < LOST) continue;
			Person p = Level8Camp.spawn(level, "crew", a.look, BlockPos.containing(out(s)));
			if (p == null) continue;
			p.setHealth(Math.max(1, a.health));
			s.returning.add(p.getUUID());
			if (back < s.stretches.length) s.painted[s.stretches[back]] = now;
			back++;
		}
		s.away.clear();
		s.back = 0;
		s.rest = now + REST_TICKS;
	}

	/** Each second, for every level: the trips go on as numbers while the outpost is unloaded, and markers near players fade. */
	private static void refresh(ServerPlayer player) {
		ServerLevel level = player.level();
		if (!Level8.is(level) || level.players().getFirst() != player || level.getGameTime() % 20 != 0) return;
		State s = state(level);
		long now = level.getGameTime();
		boolean loaded = level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(Level8Outpost.door().getX() >> 4,
				Level8Outpost.door().getZ() >> 4)) && level.players().stream().anyMatch(p -> p.distanceToSqr(Vec3.atCenterOf(Level8Outpost.middle())) < 64 * 64);
		if (!loaded && s.away.isEmpty() && s.leaving.isEmpty() && now >= s.rest && s.crewHome > 0) {
			// Unwatched: a trip done in one go, everyone back.
			Integer[] order = new Integer[s.painted.length];
			for (int i = 0; i < order.length; i++) order[i] = i;
			Arrays.sort(order, (a, b) -> Long.compare(s.painted[a], s.painted[b]));
			for (int i = 0; i < Math.min(s.crewHome, order.length); i++) s.painted[order[i]] = now;
			s.rest = now + TRIP_TICKS + REST_TICKS;
		}
		for (var m : Level8Waymarks.markers(Level8ChunkGenerator.planSeed(level.getChunkSource().randomState())).values()) {
			BlockPos pos = m.pos();
			if (!level.isLoaded(pos) || level.players().stream().noneMatch(p -> pos.closerToCenterThan(p.position(), 96))) continue;
			BlockState state = level.getBlockState(pos);
			if (!state.is(Level8Blocks.WAYMARK)) continue;
			int fade = fade(s.painted[Math.min(s.painted.length - 1, stretchOf(m.mark().number()))], now);
			if (state.getValue(Level8WaymarkBlock.FADE) != fade) level.setBlock(pos, state.setValue(Level8WaymarkBlock.FADE, fade), 2);
		}
	}

	/** Tests: repaint every stretch as of {@code time}. */
	static void paintAll(ServerLevel level, long time) {
		Arrays.fill(state(level).painted, time);
	}

	/** Tests: send the crew out now (or end their trip now, everyone lost or everyone back). */
	static void startNow(ServerLevel level) {
		State s = state(level);
		s.rest = 0;
	}

	static void endTripNow(ServerLevel level, boolean allLost) {
		State s = state(level);
		if (!s.away.isEmpty() && s.leaving.isEmpty()) home(level, s, level.getGameTime(), () -> allLost ? 0 : 1);
	}

	static long lastPainted(ServerLevel level, int stretch) {
		return state(level).painted[stretch];
	}

	static int leavingOrAway(ServerLevel level) {
		State s = state(level);
		return s.leaving.size() + s.away.size();
	}

	static int awayNow(ServerLevel level) {
		return state(level).away.size();
	}
}
