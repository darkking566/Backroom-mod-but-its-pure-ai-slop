package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.org.Orgs;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.Camps.Camp;
import dev.noclip.backrooms.core.people.Newcomers;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.Stock;
import dev.noclip.backrooms.core.people.Stock.Good;
import dev.noclip.backrooms.items.BackroomsItems;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The people of Level 8's settlements (主企劃 四.8) living their days through core/people/Camps; one Camps.Site serves
 * them all (a level has one), each person belonging to the settlement whose tag they carry.
 * <ul>
 *   <li>The Empty Nest (B12): the commander at the counter (posted, cannot die), the two-strong waymark crew (out to
 *       repaint: Level8Upkeep), the radio operator, the medic, the surveyor and a guard.</li>
 *   <li>Hammotz (B13): the leader at the desk (posted, cannot die), two explorers (out into the lost caves: Level8Hammotz),
 *       the researcher, the tailor at the loom and the guide (posted: they serve players).</li>
 *   <li>The bonfire community (B14): the keeper by the water butt (posted: gives work for a bath and a bunk), the cook,
 *       two fishers and a water carrier (out to the lake and the pools: Level8Bonfire), a caretaker, and Kara with her
 *       mother by the fire (posted: Kara's story).</li>
 * </ul>
 * They get thirsty, hungry, tired and, outside the halls, cold; they drink and eat from the supply barrels, sleep on the
 * cots and warm up at the stove. Whoever is missing (dead, lost outside) is replaced by a newcomer walking in off the
 * avenue after a while.
 * <p>shortcut: fewer people than the plan's ranges; no talk between them yet.
 */
final class Level8Camp {
	private static final String ROLE = "noclip_backrooms_l8_role_";

	/**
	 * One settlement: its hall, the tag its people carry, its roster (role, look, in the order filled), the roles that
	 * keep a post instead of living through Camps, the roles that cannot die, its Camps.Camp, its camp key and the
	 * organization a gift earns favor with (null: none).
	 */
	record Settlement(String name, Level8Outpost.Hall hall, String tag, List<String[]> roster, Set<String> posted,
			Set<String> immortal, Camp camp, long key, @Nullable String org) {
		/** The ground: the hall and the walkway in front of it. */
		boolean ground(BlockPos at) {
			return at.getX() >= hall.minX() - 6 && at.getX() <= hall.maxX() + 6 && at.getZ() >= hall.cz() - 3
					&& at.getZ() <= hall.maxZ() && Math.abs(at.getY() - hall.floor()) <= 4;
		}

		AABB area() {
			return new AABB(hall.minX() - 16, hall.minY() - 4, hall.cz() - 16, hall.maxX() + 17, hall.maxY() + 4, hall.maxZ() + 17);
		}
	}

	static final Settlement NEST = new Settlement("nest", Level8Outpost.NEST, "noclip_backrooms_l8_nest",
			List.of(new String[] {"commander", "meg_patrol"}, new String[] {"crew", "mechanic"}, new String[] {"crew", "mechanic"},
					new String[] {"radio", "clerk"}, new String[] {"medic", "medic"}, new String[] {"surveyor", "technician"},
					new String[] {"guard", "meg_patrol"}),
			Set.of("commander"), Set.of("commander"),
			new Camp(p -> p.entityTags().contains(ROLE + "crew"), s -> s.is(Blocks.BARREL) || s.is(Level8Blocks.CRATE_STACK), true), 1, "meg");
	static final Settlement HAMMOTZ = new Settlement("hammotz", Level8Outpost.HAMMOTZ, "noclip_backrooms_l8_hammotz",
			List.of(new String[] {"leader", "elder"}, new String[] {"explorer", "drifter"}, new String[] {"explorer", "drifter"},
					new String[] {"researcher", "technician"}, new String[] {"tailor", "colonist"}, new String[] {"guide", "wanderer"}),
			Set.of("leader", "tailor", "guide"), Set.of("leader"),
			new Camp(p -> p.entityTags().contains(ROLE + "explorer"), s -> s.is(Blocks.BARREL) || s.is(Level8Blocks.CRATE_STACK), true), 2, null);
	static final Settlement BONFIRE = new Settlement("bonfire", Level8Outpost.BONFIRE, "noclip_backrooms_l8_bonfire",
			List.of(new String[] {"keeper", "granny"}, new String[] {"cook", "colonist"}, new String[] {"fisher", "drifter"},
					new String[] {"fisher", "drifter"}, new String[] {"carrier", "mechanic"}, new String[] {"caretaker", "student"},
					new String[] {"mother", "maiden"}, new String[] {"kara", "girl"}),
			Set.of("keeper", "mother", "kara"), Set.of("kara"),
			new Camp(p -> p.entityTags().contains(ROLE + "carrier"), s -> s.is(Blocks.BARREL) || s.is(Level8Blocks.CRATE_STACK), true), 3, null);
	static final List<Settlement> SETTLEMENTS = List.of(NEST, HAMMOTZ, BONFIRE);

	/** The Empty Nest's roster and tag, kept by name (B12). */
	static final List<String[]> ROSTER = NEST.roster();
	static final String TAG = NEST.tag();
	/** Out of the halls: cold to the bone in four minutes. */
	static final float CHILL = 100F / (4 * 60 * 20);
	private static final double NEAR = 64;
	private static final Map<UUID, Long> CHATTER_UNTIL = ServerState.track(new HashMap<>());

	private static final Camps.Site SITE = new Camps.Site() {
		@Override
		public @Nullable Camp camp(ServerLevel level, BlockPos at) {
			Settlement s = Level8.is(level) ? at(at) : null;
			return s == null ? null : s.camp();
		}

		@Override
		public long key(BlockPos at) {
			Settlement s = at(at);
			return s == null ? 0 : s.key();
		}

		@Override
		public boolean resident(Person person) {
			Settlement s = of(person);
			return s != null && s.posted().stream().noneMatch(role -> is(person, role));
		}

		@Override
		public BlockPos middle(Person person) {
			Settlement s = of(person);
			return (s == null ? NEST : s).hall().middle();
		}

		@Override
		public boolean inside(BlockPos at) {
			return Level8Outpost.inside(at.getX(), at.getY(), at.getZ());
		}

		@Override
		public boolean roam(BlockPos at) {
			return at(at) != null;
		}

		@Override
		public @Nullable BlockPos search(Person person, RandomSource random) {
			// Along the walkway either side of the doorway, where things get dropped.
			Settlement s = of(person);
			Level8Outpost.Hall hall = (s == null ? NEST : s).hall();
			int dx = random.nextInt(25) - 12;
			if (Math.abs(dx) <= 2) return null;
			return new BlockPos(hall.cx() + dx, hall.floor(), hall.cz() + random.nextInt(3) - 1);
		}

		@Override
		public boolean work(BlockState block) {
			return block.is(Level8Blocks.MAP_TABLE) || block.is(Level8Blocks.RADIO_DESK) || block.is(Level8Blocks.FIELD_DESK)
					|| block.is(Level8Blocks.LAB_BENCH) || block.is(Level8Blocks.SOUP_CAULDRON) || block.is(Level8Blocks.GEAR_RACK)
					|| block.is(Blocks.CARTOGRAPHY_TABLE) || block.is(Blocks.NOTE_BLOCK) || block.is(Blocks.STRIPPED_SPRUCE_LOG)
					|| block.is(Blocks.LOOM) || block.is(Blocks.BREWING_STAND) || block.is(Blocks.SMOKER) || block.is(Blocks.CAULDRON);
		}

		@Override
		public boolean warm(BlockState block) {
			return block.is(Blocks.CAMPFIRE) || block.is(Level8Blocks.HOT_BATH_TUB) || block.is(Level8Blocks.SOUP_CAULDRON);
		}

		@Override
		public float chill(ServerLevel level, Person person) {
			BlockPos at = person.blockPosition();
			return Level8Outpost.inside(at.getX(), at.getY(), at.getZ()) ? 0 : CHILL;
		}

		@Override
		public @Nullable Good gift(ItemStack held) {
			String id = BuiltInRegistries.ITEM.getKey(held.getItem()).getPath();
			if (id.equals("almond_water")) return Good.WATER;
			if (id.equals("bandage") || held.is(BackroomsItems.FIELD_BANDAGE) || held.is(BackroomsItems.ROUGH_BANDAGE)
					|| held.is(BackroomsItems.STERILE_BANDAGE)) return Good.MEDICINE;
			return held.has(DataComponents.FOOD) ? Good.FOOD : null;
		}

		@Override
		public void reward(ServerLevel level, ServerPlayer player, Person person) {
			// Only members earn favor (Orgs.reward sees to that); Hammotz is no organization.
			Settlement s = of(person);
			if (s != null && s.org() != null) Orgs.reward(player, s.org(), 1);
		}

		@Override
		public String leaves(Person person) {
			return is(person, "medic") ? "noclip_backrooms:bandage" : "noclip_backrooms:almond_water";
		}
	};

	private Level8Camp() {
	}

	static void register() {
		Camps.site(Level8.KEY, SITE);
		PlayerTicks.register(Level8Camp::tick);
	}

	/** The settlement whose ground holds this spot, or null. */
	static @Nullable Settlement at(BlockPos at) {
		for (Settlement s : SETTLEMENTS) if (s.ground(at)) return s;
		return null;
	}

	/** The settlement this person belongs to, or null. */
	static @Nullable Settlement of(Person person) {
		for (Settlement s : SETTLEMENTS) if (person.entityTags().contains(s.tag())) return s;
		return null;
	}

	/** The Empty Nest's ground (B12). */
	static boolean ground(BlockPos at) {
		return NEST.ground(at);
	}

	static List<Person> people(ServerLevel level, Settlement s) {
		return level.getEntitiesOfClass(Person.class, s.area(), p -> p.entityTags().contains(s.tag()));
	}

	/** The Empty Nest's people (B12). */
	static List<Person> people(ServerLevel level) {
		return people(level, NEST);
	}

	/** A settlement as core.people.Trips sees it: its people, its hall, the walkway out east or west of the hall. */
	static dev.noclip.backrooms.core.people.Trips.Home home(Settlement s) {
		return new dev.noclip.backrooms.core.people.Trips.Home() {
			@Override
			public boolean is(Person person, String role) {
				return Level8Camp.is(person, role);
			}

			@Override
			public String look(Person person) {
				return Level8Camp.look(person);
			}

			@Override
			public @Nullable Person spawn(ServerLevel level, String role, String look, BlockPos at) {
				return Level8Camp.spawn(level, s, role, look, at);
			}

			@Override
			public BlockPos middle() {
				return s.hall().middle();
			}

			@Override
			public net.minecraft.world.phys.Vec3 out(boolean east) {
				int out = dev.noclip.backrooms.core.people.Trips.OUT;
				return new net.minecraft.world.phys.Vec3(s.hall().cx() + (east ? out : -out) + 0.5, s.hall().floor(), s.hall().cz() + 0.5);
			}
		};
	}

	static String look(Person person) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(person.getType()).getPath().substring("person_".length());
	}

	static boolean is(Person person, String role) {
		return person.entityTags().contains(ROLE + role);
	}

	/** Someone is near enough the settlement for its people to be loaded and living. */
	static boolean watched(ServerLevel level, Settlement s) {
		BlockPos door = s.hall().middle();
		if (!level.areEntitiesLoaded(ChunkPos.pack(door.getX() >> 4, door.getZ() >> 4))) return false;
		Vec3 middle = Vec3.atCenterOf(door);
		return level.players().stream().anyMatch(p -> p.position().distanceTo(middle) < NEAR);
	}

	private static void tick(ServerPlayer player) {
		ServerLevel level = player.level();
		// The level's first player ticks the camps for everyone, once a tick.
		if (!Level8.is(level) || level.players().getFirst() != player) return;
		int now = level.getServer().getTickCount();
		for (Settlement s : SETTLEMENTS) {
			if (!watched(level, s)) continue;
			if (now % 20 == 0) {
				fill(level, s);
				ambientChatter(level, s, level.getGameTime());
			}
			if (now % 60 == 0) adjustLamps(level, s);
			for (Person person : people(level, s)) {
				if (s.posted().stream().anyMatch(role -> is(person, role))) {
					if (!Level8Hammotz.guiding(person)) post(level, s, person);
				} else if (!Level8Upkeep.away(person) && !Level8Hammotz.away(person) && !Level8Bonfire.away(person) && Camps.lives(level, person)) {
					Camps.tick(level, person, now);
				}
			}
			if (s == NEST) Level8Upkeep.tick(level, now);
			else if (s == HAMMOTZ) Level8Hammotz.tick(level, now);
			else Level8Bonfire.tick(level, now);
		}
	}

	/** Someone at a post keeps to it (back to it when jostled off at all) and turns to whoever comes near. */
	private static void post(ServerLevel level, Settlement s, Person person) {
		String role = s.posted().stream().filter(r -> is(person, r)).findFirst().orElseThrow();
		BlockPos spot = spot(s, role, 0);
		if (person.position().distanceTo(Vec3.atBottomCenterOf(spot)) > 0.3) person.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, person.getYRot(), 0);
		ServerPlayer near = null;
		for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceTo(person) < 6) near = p;
		Camps.face(person, near != null ? near.position() : s.hall().doorway());
	}

	/** Emits subtle state-driven NPC chatter when two residents stand near each other and a player is close by. */
	private static void ambientChatter(ServerLevel level, Settlement s, long gameTime) {
		List<Person> list = people(level, s);
		if (list.size() < 2) return;
		boolean huddled = false;
		for (int i = 0; i < list.size() && !huddled; i++) {
			for (int j = i + 1; j < list.size(); j++) {
				if (list.get(i).distanceToSqr(list.get(j)) <= 64.0) {
					huddled = true;
					break;
				}
			}
		}
		if (!huddled) return;
		Vec3 mid = Vec3.atCenterOf(s.hall().middle());
		Stock stock = Camps.stock(Level8.KEY, s.hall().middle());
		boolean low = stock.count(Good.FOOD) < Stock.LOW || stock.count(Good.WATER) < Stock.LOW;
		String awayRole = s == NEST ? "crew" : s == HAMMOTZ ? "explorer" : "carrier";
		String kind = low ? "low" : away(level, s, awayRole) > 0 ? "away" : "idle";
		Component line = Component.translatable("message.noclip_backrooms.l8_chatter." + kind + "." + s.name())
				.withStyle(ChatFormatting.GRAY);
		for (ServerPlayer sp : level.players()) {
			if (sp.isSpectator() || sp.position().distanceToSqr(mid) > 24.0 * 24.0) continue;
			if (gameTime < CHATTER_UNTIL.getOrDefault(sp.getUUID(), 0L)) continue;
			CHATTER_UNTIL.put(sp.getUUID(), gameTime + 900 + sp.getRandom().nextInt(400));
			sp.sendSystemMessage(line);
		}
	}

	/** Dims half of a hall's work lamps when supplies run low, and restores all lamps when well-stocked. */
	private static void adjustLamps(ServerLevel level, Settlement s) {
		Stock stock = Camps.stock(Level8.KEY, s.hall().middle());
		boolean low = stock.count(Good.FOOD) < Stock.LOW || stock.count(Good.WATER) < Stock.LOW;
		Level8Outpost.Hall h = s.hall();
		for (BlockPos pos : BlockPos.betweenClosed(h.minX(), h.minY(), h.minZ(), h.maxX(), h.maxY(), h.maxZ())) {
			if (((pos.getX() + pos.getY() + pos.getZ()) & 1) == 0) continue;
			BlockState st = level.getBlockState(pos);
			if (!st.is(Level8Blocks.WORK_LAMP)) continue;
			boolean want = !low;
			if (st.getValue(Level8WorkLampBlock.LIT) != want) {
				level.setBlock(pos, st.setValue(Level8WorkLampBlock.LIT, want), Block.UPDATE_CLIENTS);
			}
		}
	}

	/** How many of a role are out of the hall (away on a trip, guiding someone): they still hold their place. */
	private static long away(ServerLevel level, Settlement s, String role) {
		return s == NEST ? Level8Upkeep.awayCount(level, role) : s == HAMMOTZ ? Level8Hammotz.awayCount(level, role)
				: Level8Bonfire.awayCount(level, role);
	}

	/** Fills empty places: at once the first time, then a newcomer from the avenue some while after someone is gone. */
	private static void fill(ServerLevel level, Settlement s) {
		Newcomers.fill(level, new Newcomers.Place() {
			@Override
			public String name() {
				return s.name();
			}

			@Override
			public List<String[]> roster() {
				return s.roster();
			}

			@Override
			public boolean loaded(ServerLevel l) {
				Level8Outpost.Hall hall = s.hall();
				for (int dx = -1; dx <= 1; dx++) {
					for (int dz = -1; dz <= 1; dz++) {
						if (!l.areEntitiesLoaded(ChunkPos.pack((hall.cx() >> 4) + dx, (hall.maxZ() >> 4) + dz))) return false;
					}
				}
				return true;
			}

			@Override
			public List<Person> people(ServerLevel l) {
				return Level8Camp.people(l, s);
			}

			@Override
			public boolean is(Person person, String role) {
				return Level8Camp.is(person, role);
			}

			@Override
			public long away(ServerLevel l, String role) {
				return Level8Camp.away(l, s, role);
			}

			@Override
			public BlockPos spot(ServerLevel l, String role, int index) {
				return Level8Camp.spot(s, role, index);
			}

			@Override
			public BlockPos entry(ServerLevel l) {
				// In off the avenue, on the walkway a little up the way.
				return new BlockPos(s.hall().cx() - 8, s.hall().floor(), s.hall().cz());
			}

			@Override
			public @Nullable Person spawn(ServerLevel l, String role, String look, BlockPos at) {
				return Level8Camp.spawn(l, s, role, look, at);
			}
		});
	}

	/** Tests: as if every empty place had been empty long enough. */
	static void hurry(ServerLevel level) {
		Newcomers.hurry(level);
	}

	/** The Empty Nest's starting spots (B12). */
	static BlockPos spot(String role, int index) {
		return spot(NEST, role, index);
	}

	/** Where each starts: the one at the front desk behind it, the rest down beside the aisle (kept clear to the back). */
	static BlockPos spot(Settlement s, String role, int index) {
		Level8Outpost.Hall hall = s.hall();
		if (role.equals("commander")) return new BlockPos(hall.cx() + 3, hall.floor(), hall.minZ() + 3);
		if (role.equals("leader")) return new BlockPos(hall.cx() - 3, hall.floor(), hall.minZ() + 3);
		if (role.equals("tailor")) return new BlockPos(hall.cx() + 3, hall.floor(), hall.minZ() + 3);
		if (role.equals("keeper")) return new BlockPos(hall.cx() - 3, hall.floor(), hall.minZ() + 3);
		if (role.equals("kara")) return new BlockPos(hall.cx() - 3, hall.floor(), hall.minZ() + 7);
		if (role.equals("mother")) return new BlockPos(hall.cx() - 2, hall.floor(), hall.minZ() + 7);
		int i = 0;
		for (String[] r : s.roster()) {
			if (r[0].equals(role) && index-- == 0) break;
			i++;
		}
		return new BlockPos(hall.cx() + 1, hall.floor(), hall.minZ() + i);
	}

	/** The Empty Nest's (B12). */
	static @Nullable Person spawn(ServerLevel level, String role, String look, BlockPos at) {
		return spawn(level, NEST, role, look, at);
	}

	/** Puts one of a settlement's people into the world (then the tags: tagging first gets them cleared on load). */
	static @Nullable Person spawn(ServerLevel level, Settlement s, String role, String look, BlockPos at) {
		Person person = People.type(look).create(level, EntitySpawnReason.EVENT);
		if (person == null) return null;
		person.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
		person.setNoAi(true);
		person.setInvulnerable(s.immortal().contains(role));
		person.setCustomName(Component.translatable("resident.noclip_backrooms.l8_" + role));
		person.setCustomNameVisible(true);
		person.setPersistenceRequired();
		level.addFreshEntity(person);
		person.addTag(s.tag());
		person.addTag(ROLE + role);
		// The tailor serves at the loom (core.trade.Shops answers the click).
		if (s == HAMMOTZ && role.equals("tailor")) person.addTag(dev.noclip.backrooms.core.trade.ShopRole.L8_TAILOR.tag());
		return person;
	}
}
