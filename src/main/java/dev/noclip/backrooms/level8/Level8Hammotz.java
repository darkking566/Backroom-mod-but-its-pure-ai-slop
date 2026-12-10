package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.Stock.Good;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.economy.Wallet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Hammotz cavers' main base at work (附件 #14, B13): the two explorers go out past the avenue into the lost caves and
 * come back saying what they saw (a real cave nearby that is hot, holds carbon dioxide or can flip, with its direction
 * and distance: the plan's "they tell you the landmarks about"); sometimes the caves have shuffled and they are late,
 * sometimes one does not come back at all (the leader tells you; a newcomer takes the place in time). The laboratory
 * makes food turn up out of nowhere (原文), a portion every few minutes. The leader repeats the latest news.
 * <p>The guide (hired for {@value #GUIDE_PRICE} credits: right-click, then again to pay) walks a player down the avenue to
 * {@link #GUIDE_TO}, where the bonfire community will be (B14), waiting whenever they fall behind and saying what lies
 * ahead; then they go home (away a while, holding their place). A player who wanders off loses the guide, and the fee.
 * <p>shortcut: explorers go out only while someone is near the base (no trips as numbers); the "go out with an explorer"
 * job is later. A guide caught mid-walk by a server restart stands where they were (the state is in memory).
 */
final class Level8Hammotz {
	static final int TRIP_TICKS = 4 * 60 * 20, REST_TICKS = 3 * 60 * 20, LATE_TICKS = 2 * 60 * 20;
	static final double LOST = 0.1, LATE = 0.25;
	/** The laboratory turns up a portion of food this often. */
	static final int LAB_TICKS = 5 * 60 * 20;
	/** How far round the base (in caves) the explorers know about. */
	private static final int SCOUT = 4;
	/** The guide's fee in credits, and where they take you: five stops on, past the ramp down. */
	static final int GUIDE_PRICE = 60;
	static final int[] GUIDE_TO = Level8Avenue.stopAfter(Level8Outpost.HAMMOTZ.cave(), 5);
	/** The guide waits beyond this, gives up beyond {@link #LEAVE} or after {@link #GUIDE_TICKS}; home after {@link #HOME_TICKS}. */
	static final double WAIT = 8, LEAVE = 48, ARRIVED = 3, SPEED = 0.16;
	static final int GUIDE_TICKS = 6 * 60 * 20, HOME_TICKS = 3 * 60 * 20;

	/** Someone being walked down the avenue: the guide, the player, the way (feet height), where along it. */
	private static final class Guiding {
		final UUID guide, player;
		final List<Vec3> way;
		final long started;
		int next;
		boolean warned;

		Guiding(UUID guide, UUID player, List<Vec3> way, long started) {
			this.guide = guide;
			this.player = player;
			this.way = way;
			this.started = started;
		}
	}

	private static final class State {
		final Level8Trips.Trip trip;
		boolean late, lateRolled;
		@Nullable Component news;
		long lab;
		@Nullable Guiding guiding;
		/** The guide is walking home until then (0: not away). */
		long guideHome;
		/** Who last asked the guide's price, and when (the second click pays). */
		final Map<UUID, Long> asked = new HashMap<>();
		final Map<UUID, Long> clicked = new HashMap<>();

		State(long now) {
			trip = new Level8Trips.Trip(now, REST_TICKS, 2);
			lab = now + LAB_TICKS;
		}
	}

	private static final Map<ServerLevel, State> STATES = ServerState.track(new WeakHashMap<>());

	private static final Level8Trips.Kind EXPLORERS = new Level8Trips.Kind() {
		@Override
		public Level8Camp.Settlement settlement() {
			return Level8Camp.HAMMOTZ;
		}

		@Override
		public String role() {
			return "explorer";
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
		public void start(ServerLevel level, Level8Trips.Trip trip, List<Person> going, long now) {
			trip.east = level.getRandom().nextBoolean();
		}

		@Override
		public void home(ServerLevel level, Level8Trips.Trip trip, List<Person> back, int lost, long now) {
			State s = state(level);
			Component report = back.isEmpty() ? null : report(Level8ChunkGenerator.planSeed(level.getChunkSource().randomState()), level.getRandom());
			if (!back.isEmpty()) {
				Person first = back.getFirst();
				if (s.late) say(level, first, Component.translatable("message.noclip_backrooms.l8_explorer.late"));
				say(level, first, report);
			}
			s.news = lost > 0 ? Component.translatable("message.noclip_backrooms.l8_leader.lost", lost) : report;
			s.late = false;
			s.lateRolled = false;
		}
	};

	private Level8Hammotz() {
	}

	static void register() {
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || !(entity instanceof Person p) || !p.entityTags().contains(Level8Camp.HAMMOTZ.tag())
					|| !(Level8Camp.is(p, "leader") || Level8Camp.is(p, "guide")) || !(player instanceof ServerPlayer sp)) {
				return InteractionResult.PASS;
			}
			if (hand != InteractionHand.MAIN_HAND) return InteractionResult.SUCCESS;
			State s = state((ServerLevel) world);
			// One click reaches the server twice (with and without the spot clicked on): answer once.
			long now = world.getGameTime();
			Long last = s.clicked.put(sp.getUUID(), now);
			if (last != null && now - last < 5 && now >= last) return InteractionResult.SUCCESS;
			if (Level8Camp.is(p, "leader")) {
				sp.sendSystemMessage(line(p, s.news != null ? s.news : Component.translatable("message.noclip_backrooms.l8_leader.idle")));
			} else {
				hire((ServerLevel) world, s, sp, p, now);
			}
			return InteractionResult.SUCCESS;
		});
		PlayerTicks.register(Level8Hammotz::walkGuide);
	}

	/** The first click names the fee; a second within ten seconds pays it and sets off. */
	private static void hire(ServerLevel level, State s, ServerPlayer player, Person guide, long now) {
		if (s.guiding != null) return;
		Long asked = s.asked.get(player.getUUID());
		if (asked == null || now - asked > 200) {
			s.asked.put(player.getUUID(), now);
			player.sendSystemMessage(line(guide, Component.translatable("message.noclip_backrooms.l8_guide.offer", GUIDE_PRICE)));
			return;
		}
		s.asked.remove(player.getUUID());
		if (!Wallet.take(player, GUIDE_PRICE)) {
			player.sendSystemMessage(line(guide, Component.translatable("message.noclip_backrooms.l8_guide.poor", GUIDE_PRICE)));
			return;
		}
		s.guiding = new Guiding(guide.getUUID(), player.getUUID(), way(), now);
		player.sendSystemMessage(line(guide, Component.translatable("message.noclip_backrooms.l8_guide.go")));
	}

	/** Out of the hall to the walkway, then stop by stop down the avenue to {@link #GUIDE_TO}: feet height all along. */
	static List<Vec3> way() {
		Level8Outpost.Hall hall = Level8Outpost.HAMMOTZ;
		List<Vec3> way = new ArrayList<>();
		way.add(new Vec3(hall.cx() + 0.5, hall.floor(), hall.minZ() + 1.5));
		way.add(new Vec3(hall.cx() + 0.5, hall.floor(), hall.cz() + 0.5));
		List<int[]> stops = Level8Avenue.stops();
		List<Vec3> line = Level8Avenue.line();
		boolean on = false;
		for (int i = 0; i < stops.size(); i++) {
			if (on) way.add(line.get(i).add(0.5, -2, 0.5));
			if (java.util.Arrays.equals(stops.get(i), hall.cave())) on = true;
			if (java.util.Arrays.equals(stops.get(i), GUIDE_TO)) break;
		}
		return way;
	}

	/** Each tick (the level's first player): the guide walks on, waits, gives up or arrives. */
	private static void walkGuide(ServerPlayer first) {
		ServerLevel level = first.level();
		if (!Level8.is(level) || level.players().getFirst() != first) return;
		State s = STATES.get(level);
		if (s == null || s.guiding == null) return;
		Guiding g = s.guiding;
		if (!(level.getEntity(g.guide) instanceof Person guide) || !guide.isAlive()) {
			s.guiding = null;
			return;
		}
		ServerPlayer player = level.getServer().getPlayerList().getPlayer(g.player);
		long now = level.getGameTime();
		if (player == null || player.level() != level || player.distanceTo(guide) > LEAVE || now - g.started > GUIDE_TICKS) {
			if (player != null) player.sendSystemMessage(line(guide, Component.translatable("message.noclip_backrooms.l8_guide.gave_up")));
			goHome(s, guide, now);
			return;
		}
		Vec3 target = g.way.get(g.next);
		Camps.face(guide, player.distanceTo(guide) > WAIT ? player.position() : target);
		if (player.distanceTo(guide) > WAIT) return;
		Vec3 gap = new Vec3(target.x - guide.getX(), 0, target.z - guide.getZ());
		if (gap.horizontalDistance() < 0.3) {
			g.next++;
			// The ramp down begins at the stop before the destination.
			if (!g.warned && g.next >= g.way.size() - 2) {
				g.warned = true;
				player.sendSystemMessage(line(guide, Component.translatable("message.noclip_backrooms.l8_guide.ramp")));
			}
			if (g.next >= g.way.size()) {
				player.sendSystemMessage(line(guide, Component.translatable("message.noclip_backrooms.l8_guide.arrived")));
				goHome(s, guide, now);
			}
			return;
		}
		Vec3 step = gap.length() > SPEED ? gap.normalize().scale(SPEED) : gap;
		guide.move(MoverType.SELF, new Vec3(step.x, -0.1, step.z));
		// A ledge up of a block on the way: the guide climbs it.
		if (guide.horizontalCollision) guide.move(MoverType.SELF, new Vec3(step.x, 1.05, step.z));
	}

	/** The guide leaves (walking home off the world) and holds their place until back. */
	private static void goHome(State s, Person guide, long now) {
		s.guiding = null;
		s.guideHome = now + HOME_TICKS;
		guide.discard();
	}

	private static State state(ServerLevel level) {
		return STATES.computeIfAbsent(level, l -> new State(l.getGameTime()));
	}

	/** Called by Level8Camp each tick while someone is near the base. */
	static void tick(ServerLevel level, long ignored) {
		State s = state(level);
		long now = level.getGameTime();
		Level8Trips.Trip t = s.trip;
		// Due back: one time in four the caves have shuffled behind them and they are late.
		if (!t.away.isEmpty() && t.leaving.isEmpty() && t.back > 0 && now >= t.back && !s.lateRolled) {
			s.lateRolled = true;
			if (level.getRandom().nextDouble() < LATE) {
				s.late = true;
				t.back = now + LATE_TICKS;
			}
		}
		List<Person> people = Level8Camp.people(level, Level8Camp.HAMMOTZ);
		Level8Trips.tick(level, EXPLORERS, t, people, level.getRandom()::nextDouble);
		if (s.guideHome > 0 && now >= s.guideHome) {
			s.guideHome = 0;
			Level8Camp.spawn(level, Level8Camp.HAMMOTZ, "guide", "wanderer", Level8Camp.spot(Level8Camp.HAMMOTZ, "guide", 0));
		}
		if (now >= s.lab) {
			s.lab = now + LAB_TICKS;
			if (people.stream().anyMatch(p -> Level8Camp.is(p, "researcher"))) {
				Camps.stock(Level8.KEY, Level8Outpost.HAMMOTZ.middle()).add(Good.FOOD, 1);
			}
		}
	}

	static boolean away(Person person) {
		return STATES.values().stream().anyMatch(s -> s.trip.walking(person.getUUID()));
	}

	/** This one is walking a player down the avenue. */
	static boolean guiding(Person person) {
		return STATES.values().stream().anyMatch(s -> s.guiding != null && s.guiding.guide.equals(person.getUUID()));
	}

	static long awayCount(ServerLevel level, String role) {
		State s = STATES.get(level);
		if (s == null) return 0;
		if (role.equals("guide")) return (s.guiding != null ? 1 : 0) + (s.guideHome > 0 ? 1 : 0);
		return role.equals("explorer") ? s.trip.away.size() : 0;
	}

	/**
	 * What an explorer saw: one cave within {@value #SCOUT} caves of the base that is hot, holds carbon dioxide or can
	 * flip (none: the caves were quiet), with its compass direction and distance in blocks.
	 */
	static Component report(long seed, RandomSource random) {
		int[] home = Level8Outpost.HAMMOTZ.cave();
		List<int[]> found = new ArrayList<>();
		List<String> what = new ArrayList<>();
		for (int dx = -SCOUT; dx <= SCOUT; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -SCOUT; dz <= SCOUT; dz++) {
					int cx = home[0] + dx, cy = home[1] + dy, cz = home[2] + dz;
					Level8Caves.Air air = Level8Caves.air(seed, cx, cy, cz);
					String kind = air == Level8Caves.Air.HOT ? "hot" : air == Level8Caves.Air.CO2 ? "co2"
							: Level8Caves.flippable(seed, cx, cy, cz) && Level8Caves.cell(seed, cx, cy, cz, 0).type() != Level8Caves.Type.ROCK ? "flip" : null;
					if (kind == null) continue;
					found.add(new int[] {dx, dy, dz});
					what.add(kind);
				}
			}
		}
		if (found.isEmpty()) return Component.translatable("message.noclip_backrooms.l8_explorer.quiet");
		int i = random.nextInt(found.size());
		int[] d = found.get(i);
		int blocks = (int) Math.round(Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]) * Level8Caves.CELL / 10.0) * 10;
		return Component.translatable("message.noclip_backrooms.l8_explorer." + what.get(i), Component.translatable(compass(d[0], d[2])), blocks,
				Component.translatable(d[1] > 0 ? "message.noclip_backrooms.l8_explorer.up" : d[1] < 0 ? "message.noclip_backrooms.l8_explorer.down"
						: "message.noclip_backrooms.l8_explorer.level"));
	}

	/** The eight-point compass word for an offset east (x) and south (z). */
	static String compass(int x, int z) {
		String[] names = {"east", "southeast", "south", "southwest", "west", "northwest", "north", "northeast"};
		int octant = (int) Math.round(Math.atan2(z, x) / (Math.PI / 4));
		return "message.noclip_backrooms.l8_dir." + names[(octant + 8) % 8];
	}

	private static Component line(Person who, Component what) {
		return Component.empty().append(who.getDisplayName().copy().withStyle(ChatFormatting.YELLOW)).append(": ").append(what);
	}

	/** Said aloud to the players near this person. */
	private static void say(ServerLevel level, Person who, @Nullable Component what) {
		if (what == null) return;
		for (ServerPlayer p : level.players()) if (p.distanceTo(who) < 24) p.sendSystemMessage(line(who, what));
	}

	/** Tests. */
	static void startNow(ServerLevel level) {
		state(level).trip.rest = 0;
	}

	static void endTripNow(ServerLevel level, boolean allLost) {
		Level8Trips.Trip t = state(level).trip;
		if (!t.away.isEmpty() && t.leaving.isEmpty()) Level8Trips.home(level, EXPLORERS, t, level.getGameTime(), () -> allLost ? 0 : 1);
	}

	static int awayNow(ServerLevel level) {
		return state(level).trip.away.size();
	}

	static @Nullable Component news(ServerLevel level) {
		return state(level).news;
	}

	static void labNow(ServerLevel level) {
		state(level).lab = 0;
	}

	static boolean guidingNow(ServerLevel level) {
		return state(level).guiding != null;
	}

	static boolean guideHomeNow(ServerLevel level) {
		State s = state(level);
		if (s.guideHome == 0) return false;
		s.guideHome = level.getGameTime();
		return true;
	}
}
