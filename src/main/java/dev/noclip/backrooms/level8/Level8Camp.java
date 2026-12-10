package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.org.Orgs;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.Camps.Camp;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.Stock.Good;
import dev.noclip.backrooms.items.BackroomsItems;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
 * The Empty Nest's people (主企劃 四.8, B12) living their days through core/people/Camps: the commander at the counter
 * (posted, cannot die), the two-strong waymark crew (they go out for supplies, and out along the avenue to repaint:
 * Level8Upkeep), the radio operator, the medic, the surveyor at the map table and a guard. They get thirsty, hungry,
 * tired and, outside the hall, cold; they drink and eat from the supply barrels, sleep on the cots and warm up at the
 * stove. Whoever is missing (dead, lost outside) is replaced by a newcomer walking in off the avenue after a while.
 * <p>shortcut: 7 people, not the plan's 8-10; no talk between them yet; the escort and find-the-missing jobs are later.
 */
final class Level8Camp {
	static final String TAG = "noclip_backrooms_l8_nest";
	private static final String ROLE = "noclip_backrooms_l8_role_";
	/** Role and look, in the order they are filled. */
	static final List<String[]> ROSTER = List.of(new String[] {"commander", "meg_patrol"}, new String[] {"crew", "mechanic"},
			new String[] {"crew", "mechanic"}, new String[] {"radio", "clerk"}, new String[] {"medic", "medic"},
			new String[] {"surveyor", "technician"}, new String[] {"guard", "meg_patrol"});
	/** A missing person's place is filled this long after it was found empty: ten minutes. */
	static final int REPLACE_TICKS = 10 * 60 * 20;
	/** Out of the hall: cold to the bone in four minutes. */
	static final float CHILL = 100F / (4 * 60 * 20);
	private static final double NEAR = 64;
	/** Per level (the level itself: a rebuilt Level 8 starts over): when each missing place (role#index) was first found empty. */
	private static final Map<ServerLevel, Map<String, Long>> MISSING = ServerState.track(new WeakHashMap<>());

	private static final Camp NEST = new Camp(p -> p.entityTags().contains(ROLE + "crew"), s -> s.is(Blocks.BARREL), true);

	private static final Camps.Site SITE = new Camps.Site() {
		@Override
		public @Nullable Camp camp(ServerLevel level, BlockPos at) {
			return Level8.is(level) && ground(at) ? NEST : null;
		}

		@Override
		public long key(BlockPos at) {
			return 1;
		}

		@Override
		public boolean resident(Person person) {
			return person.entityTags().contains(TAG) && !person.entityTags().contains(ROLE + "commander");
		}

		@Override
		public BlockPos middle(Person person) {
			return Level8Outpost.middle();
		}

		@Override
		public boolean inside(BlockPos at) {
			return Level8Outpost.inside(at.getX(), at.getY(), at.getZ());
		}

		@Override
		public boolean roam(BlockPos at) {
			return ground(at);
		}

		@Override
		public @Nullable BlockPos search(Person person, RandomSource random) {
			// Along the walkway either side of the doorway, where things get dropped.
			int dx = random.nextInt(25) - 12;
			if (Math.abs(dx) <= 2) return null;
			return new BlockPos(Level8Outpost.CX + dx, Level8Outpost.FLOOR, Level8Outpost.CZ + random.nextInt(3) - 1);
		}

		@Override
		public boolean work(BlockState block) {
			return block.is(Blocks.CARTOGRAPHY_TABLE) || block.is(Blocks.NOTE_BLOCK) || block.is(Blocks.STRIPPED_SPRUCE_LOG);
		}

		@Override
		public boolean warm(BlockState block) {
			return block.is(Blocks.CAMPFIRE);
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
			// Only members earn favor (Orgs.reward sees to that).
			Orgs.reward(player, "meg", 1);
		}

		@Override
		public String leaves(Person person) {
			return person.entityTags().contains(ROLE + "medic") ? "noclip_backrooms:bandage" : "noclip_backrooms:almond_water";
		}
	};

	private Level8Camp() {
	}

	static void register() {
		Camps.site(Level8.KEY, SITE);
		PlayerTicks.register(Level8Camp::tick);
	}

	/** The camp's ground: the hall and the walkway in front of it. */
	static boolean ground(BlockPos at) {
		return at.getX() >= Level8Outpost.MIN_X - 6 && at.getX() <= Level8Outpost.MAX_X + 6 && at.getZ() >= Level8Outpost.CZ - 3
				&& at.getZ() <= Level8Outpost.MAX_Z && Math.abs(at.getY() - Level8Outpost.FLOOR) <= 4;
	}

	static AABB area() {
		return new AABB(Level8Outpost.MIN_X - 16, Level8Outpost.MIN_Y - 4, Level8Outpost.CZ - 16, Level8Outpost.MAX_X + 17,
				Level8Outpost.MAX_Y + 4, Level8Outpost.MAX_Z + 17);
	}

	static List<Person> people(ServerLevel level) {
		return level.getEntitiesOfClass(Person.class, area(), p -> p.entityTags().contains(TAG));
	}

	static String look(Person person) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(person.getType()).getPath().substring("person_".length());
	}

	static boolean is(Person person, String role) {
		return person.entityTags().contains(ROLE + role);
	}

	private static void tick(ServerPlayer player) {
		ServerLevel level = player.level();
		// The level's first player ticks the camp for everyone, once a tick.
		if (!Level8.is(level) || level.players().getFirst() != player) return;
		Vec3 middle = Vec3.atCenterOf(Level8Outpost.middle());
		if (level.players().stream().noneMatch(p -> p.position().distanceTo(middle) < NEAR)) return;
		int now = level.getServer().getTickCount();
		if (now % 20 == 0) fill(level);
		for (Person person : people(level)) {
			if (is(person, "commander")) post(level, person);
			else if (!Level8Upkeep.away(person) && Camps.lives(level, person)) Camps.tick(level, person, now);
		}
		Level8Upkeep.tick(level, now);
	}

	/** The commander keeps to the counter and turns to whoever comes near. */
	private static void post(ServerLevel level, Person person) {
		ServerPlayer near = null;
		for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceTo(person) < 6) near = p;
		Camps.face(person, near != null ? near.position() : Level8Outpost.doorway());
	}

	/** Fills empty places: at once the first time, then a newcomer from the avenue some while after someone is gone. */
	private static void fill(ServerLevel level) {
		BlockPos door = Level8Outpost.door();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (!level.areEntitiesLoaded(ChunkPos.pack((door.getX() >> 4) + dx, (door.getZ() >> 4) + dz))) return;
			}
		}
		List<Person> here = people(level);
		Map<String, Long> missing = MISSING.computeIfAbsent(level, k -> new HashMap<>());
		boolean first = here.isEmpty() && missing.isEmpty() && !Level8Upkeep.anyAway(level);
		Map<String, Integer> seen = new HashMap<>();
		for (int i = 0; i < ROSTER.size(); i++) {
			String role = ROSTER.get(i)[0];
			int index = seen.merge(role, 1, Integer::sum) - 1;
			String place = role + "#" + index;
			long count = here.stream().filter(p -> is(p, role)).count() + Level8Upkeep.awayCount(level, role);
			if (count > index) {
				missing.remove(place);
				continue;
			}
			long since = missing.computeIfAbsent(place, k -> level.getGameTime());
			if (first) spawn(level, role, ROSTER.get(i)[1], spot(role, index));
			else if (level.getGameTime() - since >= REPLACE_TICKS) {
				// In off the avenue, on the walkway a little up the way.
				spawn(level, role, ROSTER.get(i)[1], new BlockPos(Level8Outpost.CX - 8, Level8Outpost.FLOOR, Level8Outpost.CZ));
				missing.remove(place);
			}
		}
	}

	/** Tests: as if every empty place had been empty long enough. */
	static void hurry(ServerLevel level) {
		MISSING.getOrDefault(level, Map.of()).replaceAll((place, since) -> since - REPLACE_TICKS);
	}

	/** Where each starts: the commander behind the counter, the rest down the aisle. */
	static BlockPos spot(String role, int index) {
		if (role.equals("commander")) return new BlockPos(Level8Outpost.CX + 3, Level8Outpost.FLOOR, Level8Outpost.MIN_Z + 3);
		// Beside the aisle (kept clear from the doorway to the back): one each, in roster order.
		int i = 0;
		for (String[] r : ROSTER) {
			if (r[0].equals(role) && index-- == 0) break;
			i++;
		}
		return new BlockPos(Level8Outpost.CX + 1, Level8Outpost.FLOOR, Level8Outpost.MIN_Z + i);
	}

	/** Puts one of the camp's people into the world (then the tags: tagging first gets them cleared on load). */
	static @Nullable Person spawn(ServerLevel level, String role, String look, BlockPos at) {
		Person person = People.type(look).create(level, EntitySpawnReason.EVENT);
		if (person == null) return null;
		person.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
		person.setNoAi(true);
		person.setInvulnerable(role.equals("commander"));
		person.setCustomName(Component.translatable("resident.noclip_backrooms.l8_" + role));
		person.setCustomNameVisible(true);
		person.setPersistenceRequired();
		level.addFreshEntity(person);
		person.addTag(TAG);
		person.addTag(ROLE + role);
		return person;
	}
}
