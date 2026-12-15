package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.Trips;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Empty Nest's waymark crew at work (主企劃 四.1 and 四.8, B12): every few minutes the crew walks out of the hall and
 * off along the avenue to repaint the stalest stretches of waymarks; each one who comes back repaints a stretch. A
 * stretch not repainted fades a step every {@value #FADE_MINUTES} minutes, down to barely there (Level8WaymarkBlock.FADE).
 * With the crew dead or lost, the avenue slowly goes dark; newcomers (Level8Camp) take the crew's places in time.
 * <p>shortcut: the trip itself is core.people.Trips' timer (the stretches lie up to 2,000 blocks off); they are not met on the road. While nobody is near the outpost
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
	private static final class State {
		final long[] painted;
		int[] stretches = new int[0];
		final Trips.Trip trip;

		State(long now) {
			painted = new long[stretches()];
			Arrays.fill(painted, now);
			trip = new Trips.Trip(now, REST_TICKS, 2);
		}
	}

	/** The crew's trips: set off toward the stalest stretches, one each; each one back repaints one. */
	private static final Trips.Kind CREW = new Trips.Kind() {
		@Override
		public Trips.Home home() {
			return Level8Camp.home(Level8Camp.NEST);
		}

		@Override
		public String role() {
			return "crew";
		}

		@Override
		public int tripTicks() {
			return TRIP_TICKS;
		}

		@Override
		public int restTicks() {
			return REST_TICKS;
		}

		@Override
		public double lost() {
			return LOST;
		}

		@Override
		public void start(ServerLevel level, Trips.Trip trip, List<Person> going, long now) {
			State s = state(level);
			Integer[] order = stalest(s);
			s.stretches = new int[Math.min(going.size(), order.length)];
			for (int i = 0; i < s.stretches.length; i++) s.stretches[i] = order[i];
			// Toward the first of them: back up the avenue (west of the outpost's marker) or on down it.
			trip.east = s.stretches[0] >= stretchOf(Level8Avenue.OUTPOST_AT / Level8Avenue.MARK_EVERY);
		}

		@Override
		public void home(ServerLevel level, Trips.Trip trip, List<Person> back, int lost, long now) {
			State s = state(level);
			for (int i = 0; i < Math.min(back.size(), s.stretches.length); i++) s.painted[s.stretches[i]] = now;
		}
	};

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
		return STATES.values().stream().anyMatch(s -> s.trip.walking(person.getUUID()));
	}

	static boolean anyAway(ServerLevel level) {
		State s = STATES.get(level);
		return s != null && !s.trip.away.isEmpty();
	}

	static long awayCount(ServerLevel level, String role) {
		State s = STATES.get(level);
		return s == null || !role.equals("crew") ? 0 : s.trip.away.size();
	}

	/** Called by Level8Camp each tick while someone is near the outpost (its people are loaded). */
	static void tick(ServerLevel level, long ignored) {
		Trips.tick(level, CREW, state(level).trip, Level8Camp.people(level, Level8Camp.NEST), level.getRandom()::nextDouble);
	}

	private static Integer[] stalest(State s) {
		Integer[] order = new Integer[s.painted.length];
		for (int i = 0; i < order.length; i++) order[i] = i;
		Arrays.sort(order, (x, y) -> Long.compare(s.painted[x], s.painted[y]));
		return order;
	}

	/** Each second, for every level: the trips go on as numbers while the outpost is unloaded, and markers near players fade. */
	private static void refresh(ServerPlayer player) {
		ServerLevel level = player.level();
		if (!Level8.is(level) || level.players().getFirst() != player || level.getGameTime() % 20 != 0) return;
		State s = state(level);
		long now = level.getGameTime();
		Trips.Trip t = s.trip;
		if (!Level8Camp.watched(level, Level8Camp.NEST) && !t.busy() && now >= t.rest && t.home > 0) {
			// Unwatched: a trip done in one go, everyone back.
			Integer[] order = stalest(s);
			for (int i = 0; i < Math.min(t.home, order.length); i++) s.painted[order[i]] = now;
			t.rest = now + TRIP_TICKS + REST_TICKS;
		}
		for (var m : Level8Waymarks.markers(Level8ChunkGenerator.planSeed(level.getChunkSource().randomState())).values()) {
			BlockPos pos = m.pos();
			if (!level.isLoaded(pos) || level.players().stream().noneMatch(p -> pos.closerToCenterThan(p.position(), 96))) continue;
			BlockState state = level.getBlockState(pos);
			if (!state.is(Level8Blocks.WAYMARK)) continue;
			int prevFade = state.getValue(Level8WaymarkBlock.FADE);
			int fade = fade(s.painted[Math.min(s.painted.length - 1, stretchOf(m.mark().number()))], now);
			if (prevFade != fade) {
				level.setBlock(pos, state.setValue(Level8WaymarkBlock.FADE, fade), 2);
				if (prevFade > 0 && fade == 0) {
					level.playSound(null, pos, Level8Sounds.WAYMARK_REPAINT, net.minecraft.sounds.SoundSource.BLOCKS, 0.65F, 1.0F);
				}
			}
		}
	}

	/** Tests: repaint every stretch as of {@code time}. */
	static void paintAll(ServerLevel level, long time) {
		Arrays.fill(state(level).painted, time);
	}

	/** Tests: send the crew out now (or end their trip now, everyone lost or everyone back). */
	static void startNow(ServerLevel level) {
		state(level).trip.rest = 0;
	}

	static void endTripNow(ServerLevel level, boolean allLost) {
		Trips.Trip t = state(level).trip;
		if (!t.away.isEmpty() && t.leaving.isEmpty()) Trips.home(level, CREW, t, level.getGameTime(), () -> allLost ? 0 : 1);
	}

	static long lastPainted(ServerLevel level, int stretch) {
		return state(level).painted[stretch];
	}

	static int leavingOrAway(ServerLevel level) {
		Trips.Trip t = state(level).trip;
		return t.leaving.size() + t.away.size();
	}

	static int awayNow(ServerLevel level) {
		return state(level).trip.away.size();
	}
}
