package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.org.Orgs;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.Camps.Camp;
import dev.noclip.backrooms.core.people.Newcomers;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.Stock.Good;
import dev.noclip.backrooms.core.people.Trips;
import dev.noclip.backrooms.level9.Level9Outpost.Outpost;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The people of Level 9's settlements (四.8) living their days through core/people/Camps. B10: Site 9.3, M.E.G.'s outpost
 * (Level9Outpost): the chief at the left desk and the recruiter at the right (posted; the chief cannot die), the medic, the
 * instructor (drills in the yard), two scavengers (out to the houses down the street through core/people/Trips; one lost
 * leaves the stock short) and two lodgers (one may be taken on as a scavenger when one is lost; now and then one is just
 * gone, 原文「成員最終消失或選擇離開」). Empty places fill again through core/people/Newcomers.
 * <p>The other settlements (B12–B13) join here as more kinds of place beside the outposts.
 * <p>shortcut: no "short-handed" notice on the board, no joining at the recruiter (joining is at the headquarters), no
 * labour for a bed (outposts have no beds that settle you, 2026-12-01); trips and stock are in memory.
 */
final class Level9Camp {
	static final String TAG = "noclip_backrooms_l9_s93";
	private static final String ROLE = "noclip_backrooms_l9_role_";
	static final List<String[]> ROSTER = List.of(new String[] {"chief", "meg_patrol"}, new String[] {"recruiter", "clerk"},
			new String[] {"medic", "medic"}, new String[] {"instructor", "meg_patrol"}, new String[] {"scavenger", "drifter"},
			new String[] {"scavenger", "mechanic"}, new String[] {"lodger", "wanderer"}, new String[] {"lodger", "colonist"});
	static final Set<String> POSTED = Set.of("chief", "recruiter"), IMMORTAL = Set.of("chief");
	static final Camp CAMP = new Camp(p -> p.entityTags().contains(ROLE + "scavenger"), s -> s.is(Blocks.BARREL), true);
	static final int TRIP_TICKS = 4 * 60 * 20, REST_TICKS = 3 * 60 * 20;
	static final double LOST = 0.1, LEAVES = 0.15;
	/** Out of the building: Level 9 is colder than inside but kinder than Level 8's caves. */
	static final float CHILL = 100F / (8 * 60 * 20);
	private static final double NEAR = 64;

	private static final class State {
		final Trips.Trip trip;

		State(long now) {
			trip = new Trips.Trip(now, REST_TICKS, 2);
		}
	}

	private static final Map<ServerLevel, Map<String, State>> STATES = ServerState.track(new WeakHashMap<>());

	private static final Camps.Site SITE = new Camps.Site() {
		@Override
		public @Nullable Camp camp(ServerLevel level, BlockPos at) {
			return Level9.is(level) && outpost(level, at) != null ? CAMP : null;
		}

		@Override
		public long key(BlockPos at) {
			Outpost o = Level9Outpost.at(seed, at.getX(), at.getZ());
			return o == null ? 0 : o.name().hashCode();
		}

		@Override
		public boolean resident(Person person) {
			return person.entityTags().contains(TAG) && POSTED.stream().noneMatch(role -> is(person, role));
		}

		@Override
		public BlockPos middle(Person person) {
			Outpost o = outpost((ServerLevel) person.level(), person.blockPosition());
			return o == null ? person.blockPosition() : Level9Camp.middle((ServerLevel) person.level(), o);
		}

		@Override
		public boolean inside(BlockPos at) {
			Outpost o = Level9Outpost.at(seed, at.getX(), at.getZ());
			return o != null && o.inside(at.getX(), at.getZ());
		}

		@Override
		public boolean roam(BlockPos at) {
			return Level9Outpost.at(seed, at.getX(), at.getZ()) != null;
		}

		@Override
		public @Nullable BlockPos search(Person person, RandomSource random) {
			// The yard, where things get dropped off.
			Outpost o = outpost((ServerLevel) person.level(), person.blockPosition());
			if (o == null) return null;
			int[] w = o.world(2 + random.nextInt(Level9Outpost.W - 4), 2 + random.nextInt(Level9Outpost.BV0 - 3));
			return new BlockPos(w[0], person.getBlockY(), w[1]);
		}

		@Override
		public boolean work(BlockState block) {
			return block.is(Blocks.BREWING_STAND) || block.is(Blocks.CRAFTING_TABLE) || block.is(Blocks.NOTE_BLOCK)
					|| block.is(Blocks.TARGET) || block.is(Blocks.HAY_BLOCK);
		}

		@Override
		public float chill(ServerLevel level, Person person) {
			Outpost o = outpost(level, person.blockPosition());
			return o != null && o.inside(person.getBlockX(), person.getBlockZ()) ? 0 : CHILL;
		}

		@Override
		public @Nullable Good gift(ItemStack held) {
			String id = BuiltInRegistries.ITEM.getKey(held.getItem()).getPath();
			if (id.equals("almond_water")) return Good.WATER;
			if (id.contains("bandage")) return Good.MEDICINE;
			return held.has(DataComponents.FOOD) ? Good.FOOD : null;
		}

		@Override
		public void reward(ServerLevel level, ServerPlayer player, Person person) {
			Orgs.reward(player, "meg", 1);
		}

		@Override
		public String leaves(Person person) {
			return is(person, "medic") ? "noclip_backrooms:bandage" : "noclip_backrooms:almond_water";
		}
	};

	/**
	 * Level 9's plan seed (Camps.Site's key/inside/roam get no level). Every Level 9 is made from the world's seed, so
	 * one value serves them all; it is set before anything here asks.
	 */
	private static volatile long seed;

	private Level9Camp() {
	}

	static void register() {
		Camps.site(Level9.KEY, SITE);
		PlayerTicks.register(Level9Camp::tick);
		Level9Watch.quietZone((level, at) -> outpost(level, at) != null);
	}

	static @Nullable Outpost outpost(ServerLevel level, BlockPos at) {
		seed = Level9Events.seed(level);
		return Level9Outpost.at(seed, at.getX(), at.getZ());
	}

	static boolean is(Person person, String role) {
		return person.entityTags().contains(ROLE + role);
	}

	static String look(Person person) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(person.getType()).getPath().substring("person_".length());
	}

	static int floor(ServerLevel level, Outpost o) {
		return Level9Outpost.floor(Level9Events.seed(level), o);
	}

	static BlockPos pos(ServerLevel level, Outpost o, int u, int v) {
		int[] w = o.world(u, v);
		return new BlockPos(w[0], floor(level, o) + 1, w[1]);
	}

	static BlockPos middle(ServerLevel level, Outpost o) {
		return pos(level, o, Level9Outpost.DOORWAY, 15);
	}

	static AABB area(ServerLevel level, Outpost o) {
		int[] a = o.world(-8, -Level9Outpost.D), b = o.world(Level9Outpost.W + 8, Level9Outpost.D + 8);
		int f = floor(level, o);
		return new AABB(Math.min(a[0], b[0]), f - 4, Math.min(a[1], b[1]), Math.max(a[0], b[0]) + 1, f + 8, Math.max(a[1], b[1]) + 1);
	}

	static List<Person> people(ServerLevel level, Outpost o) {
		return level.getEntitiesOfClass(Person.class, area(level, o), p -> p.entityTags().contains(TAG)
				&& o.grounds(p.getBlockX(), p.getBlockZ()));
	}

	private static State state(ServerLevel level, Outpost o) {
		return STATES.computeIfAbsent(level, k -> new HashMap<>()).computeIfAbsent(o.name(), k -> new State(level.getGameTime()));
	}

	static boolean away(Person person) {
		return STATES.values().stream().flatMap(m -> m.values().stream()).anyMatch(s -> s.trip.walking(person.getUUID()));
	}

	/** The outposts someone is near enough for their people to be loaded and living. */
	static List<Outpost> watched(ServerLevel level) {
		seed = Level9Events.seed(level);
		List<Outpost> out = new java.util.ArrayList<>();
		for (ServerPlayer p : level.players()) {
			for (Outpost o : Level9Outpost.around(seed, p.getBlockX(), p.getBlockZ())) {
				if (out.contains(o)) continue;
				BlockPos m = middle(level, o);
				if (p.position().distanceTo(Vec3.atCenterOf(m)) < NEAR && level.areEntitiesLoaded(ChunkPos.pack(m.getX() >> 4, m.getZ() >> 4))) out.add(o);
			}
		}
		return out;
	}

	private static void tick(ServerPlayer player) {
		ServerLevel level = player.level();
		if (!Level9.is(level) || level.players().getFirst() != player) return;
		int now = level.getServer().getTickCount();
		for (Outpost o : watched(level)) {
			if (now % 20 == 0) Newcomers.fill(level, place(o));
			for (Person person : people(level, o)) {
				if (POSTED.stream().anyMatch(role -> is(person, role))) post(level, o, person);
				else if (!away(person) && Camps.lives(level, person)) Camps.tick(level, person, now);
			}
			Trips.tick(level, kind(level, o), state(level, o).trip, people(level, o), level.getRandom()::nextDouble);
		}
	}

	/** Someone at a post keeps to it and turns to whoever comes near. */
	private static void post(ServerLevel level, Outpost o, Person person) {
		String role = POSTED.stream().filter(r -> is(person, r)).findFirst().orElseThrow();
		BlockPos spot = spot(level, o, role, 0);
		if (person.position().distanceTo(Vec3.atBottomCenterOf(spot)) > 0.3) person.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, person.getYRot(), 0);
		ServerPlayer near = null;
		for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceTo(person) < 6) near = p;
		Camps.face(person, near != null ? near.position() : Vec3.atCenterOf(pos(level, o, Level9Outpost.DOORWAY, Level9Outpost.BV0)));
	}

	/** Where each starts: the chief and the recruiter behind their desks, the rest down the aisle toward the HQ door. */
	static BlockPos spot(ServerLevel level, Outpost o, String role, int index) {
		if (role.equals("chief")) return pos(level, o, 10, 14);
		if (role.equals("recruiter")) return pos(level, o, 20, 14);
		int i = 0;
		for (String[] r : ROSTER) {
			if (r[0].equals(role) && index-- == 0) break;
			i++;
		}
		return pos(level, o, i % 2 == 0 ? 13 : 18, 12 + i);
	}

	private static Newcomers.Place place(Outpost o) {
		return new Newcomers.Place() {
			@Override
			public String name() {
				return o.name();
			}

			@Override
			public List<String[]> roster() {
				return ROSTER;
			}

			@Override
			public boolean loaded(ServerLevel level) {
				int[] a = o.world(0, 0), b = o.world(Level9Outpost.W - 1, Level9Outpost.D - 1);
				for (int x = Math.min(a[0], b[0]) >> 4; x <= Math.max(a[0], b[0]) >> 4; x++) {
					for (int z = Math.min(a[1], b[1]) >> 4; z <= Math.max(a[1], b[1]) >> 4; z++) {
						if (!level.areEntitiesLoaded(ChunkPos.pack(x, z))) return false;
					}
				}
				return true;
			}

			@Override
			public List<Person> people(ServerLevel level) {
				return Level9Camp.people(level, o);
			}

			@Override
			public boolean is(Person person, String role) {
				return Level9Camp.is(person, role);
			}

			@Override
			public long away(ServerLevel level, String role) {
				State s = STATES.getOrDefault(level, Map.of()).get(o.name());
				return s == null || !role.equals("scavenger") ? 0 : s.trip.away.size();
			}

			@Override
			public BlockPos spot(ServerLevel level, String role, int index) {
				return Level9Camp.spot(level, o, role, index);
			}

			@Override
			public BlockPos entry(ServerLevel level) {
				// in off the street, at the gate
				return pos(level, o, Level9Outpost.DOORWAY, -2);
			}

			@Override
			public @Nullable Person spawn(ServerLevel level, String role, String look, BlockPos at) {
				return Level9Camp.spawn(level, role, look, at);
			}
		};
	}

	/** The scavengers' trips: down the street to the houses and back; each one home brings food and water. */
	private static Trips.Kind kind(ServerLevel level, Outpost o) {
		return new Trips.Kind() {
			@Override
			public Trips.Home home() {
				return new Trips.Home() {
					@Override
					public boolean is(Person person, String role) {
						return Level9Camp.is(person, role);
					}

					@Override
					public String look(Person person) {
						return Level9Camp.look(person);
					}

					@Override
					public @Nullable Person spawn(ServerLevel l, String role, String look, BlockPos at) {
						return Level9Camp.spawn(l, role, look, at);
					}

					@Override
					public BlockPos middle() {
						return Level9Camp.middle(level, o);
					}

					@Override
					public Vec3 out(boolean east) {
						// Out of the gate and along the front of the lots to the corner; the street (a step lower) is
						// beyond Routes' flat ground, so they go out of sight there.
						return Vec3.atBottomCenterOf(pos(level, o, east ? Level9Outpost.W - 1 : 0, 0));
					}
				};
			}

			@Override
			public String role() {
				return "scavenger";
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
			public void start(ServerLevel l, Trips.Trip trip, List<Person> going, long now) {
				trip.east = l.getRandom().nextBoolean();
			}

			@Override
			public void home(ServerLevel l, Trips.Trip trip, List<Person> back, int lost, long now) {
				BlockPos m = Level9Camp.middle(l, o);
				Camps.stock(Level9.KEY, m).add(Good.FOOD, back.size());
				Camps.stock(Level9.KEY, m).add(Good.WATER, back.size());
				List<Person> lodgers = people(l, o).stream().filter(p -> Level9Camp.is(p, "lodger")).toList();
				if (lost > 0 && !lodgers.isEmpty()) {
					// one of the lodgers is taken on in the lost one's place
					Person p = lodgers.getFirst();
					p.removeTag(ROLE + "lodger");
					p.addTag(ROLE + "scavenger");
					p.setCustomName(Component.translatable("resident.noclip_backrooms.l9_scavenger"));
				} else if (lodgers.size() > 1 && l.getRandom().nextDouble() < LEAVES) {
					// and now and then one of them is simply gone
					lodgers.getLast().discard();
				}
			}
		};
	}

	/** Puts one of the outpost's people into the world (then the tags: tagging first gets them cleared on load). */
	static @Nullable Person spawn(ServerLevel level, String role, String look, BlockPos at) {
		Person person = People.type(look).create(level, EntitySpawnReason.EVENT);
		if (person == null) return null;
		person.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
		person.setNoAi(true);
		person.setInvulnerable(IMMORTAL.contains(role));
		person.setCustomName(Component.translatable("resident.noclip_backrooms.l9_" + role));
		person.setCustomNameVisible(true);
		person.setPersistenceRequired();
		level.addFreshEntity(person);
		person.addTag(TAG);
		person.addTag(ROLE + role);
		return person;
	}

	// --- tests --------------------------------------------------------------------------------------------------

	static void startNow(ServerLevel level, Outpost o) {
		state(level, o).trip.rest = 0;
	}

	static void endTripNow(ServerLevel level, Outpost o, boolean allLost) {
		Trips.Trip t = state(level, o).trip;
		if (!t.away.isEmpty() && t.leaving.isEmpty()) Trips.home(level, kind(level, o), t, level.getGameTime(), () -> allLost ? 0 : 1);
	}

	static int leavingOrAway(ServerLevel level, Outpost o) {
		Trips.Trip t = state(level, o).trip;
		return t.leaving.size() + t.away.size();
	}

	static int awayNow(ServerLevel level, Outpost o) {
		return state(level, o).trip.away.size();
	}
}
