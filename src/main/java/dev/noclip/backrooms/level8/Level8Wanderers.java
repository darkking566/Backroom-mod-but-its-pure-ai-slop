package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.Stock;
import dev.noclip.backrooms.core.trade.ShopRole;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The people who move along Level 8 instead of living in one place (主企劃 四.8, B20).
 * <ul>
 *   <li>The B.N.T.G. caravan: two traders and a mule, back and forth along the avenue between the Empty Nest, Hammotz and
 *       the bonfire community. It halts while a player stands near (right-click a trader: dried fruit and vegetables);
 *       at each settlement it tops up the food and medicine stock. One leg in {@value #ROBBED_PERCENT} percent it is
 *       robbed on the way and arrives with nothing, and the settlement goes short.</li>
 *   <li>Camp 4's supply runner: one person from Hammotz down the avenue to the ancient band's camp 4 and back.</li>
 *   <li>The Lost Tribe's hunting party: three hunters camped on a stretch of the avenue above the Nest, moving every
 *       {@value #CAMP_MINUTES} minutes; they speak words nobody knows, and leave a ration by a player close to death.</li>
 * </ul>
 * Each walker is a point moving along the avenue's line whether anyone sees it or not; its people are put in the world
 * only while a player is near, and taken out again after.
 * <p>shortcut: in memory (a restart sends them back to their starts); they keep to the avenue's middle; no UV lamps or
 * vitamins yet (the caravan sells plain food); the hunters camp on the avenue, not off it, and do not hunt.
 */
final class Level8Wanderers {
	private static final String TAG = "noclip_backrooms_l8_wanderer";
	static final double SPEED = 0.1, NEAR = 64, HALT = 5;
	static final int STOP_TICKS = 60 * 20;
	static final int ROBBED_PERCENT = 10;
	static final int FOOD = 3, MEDICINE = 2;
	static final int CAMP_MINUTES = 15;
	static final long CAMP_TICKS = CAMP_MINUTES * 60 * 20L;
	/** A player at or under this share of their health gets a ration from the hunters. */
	static final float LOW = 0.3F;

	/** One group walking a way of feet-height points back and forth, resting at the ends and at the marked stops. */
	static final class Walker {
		final String name;
		final List<Vec3> way;
		/** The settlement (or "" for none) each point is a stop at, or null where it walks on. */
		final String[] stopAt;
		/** Points in a turn cave, where gravity runs another way. */
		final boolean[] turn;
		final String[][] members;
		final List<UUID> ids = new ArrayList<>();
		Vec3 at;
		int next = 1, dir = 1;
		long resting;
		boolean robbed;

		Walker(String name, List<Vec3> way, String[] stopAt, boolean[] turn, String[][] members) {
			this.name = name;
			this.way = way;
			this.stopAt = stopAt;
			this.turn = turn;
			this.members = members;
			at = way.getFirst();
		}

		/**
		 * On a leg into or out of a turn cave.
		 * <p>shortcut: its people are out of sight there (they would float: the cave's gravity runs another way); give
		 * them the turn caves' gravity when someone notices.
		 */
		boolean turning() {
			return turn[next] || turn[Math.clamp(next - dir, 0, turn.length - 1)];
		}

		/** Which way it faces: toward its next point. */
		Vec3 heading() {
			Vec3 d = way.get(next).subtract(at).multiply(1, 0, 1);
			return d.lengthSqr() < 1e-6 ? new Vec3(dir, 0, 0) : d.normalize();
		}
	}

	private static final class State {
		final Walker caravan = caravan(), runner = runner();
		int camp = -1;
		long campSince;
		boolean campLeaving;
		final List<UUID> hunters = new ArrayList<>();
		long nextWord;
	}

	private static final Map<ServerLevel, State> STATES = ServerState.track(new WeakHashMap<>());

	private Level8Wanderers() {
	}

	static void register() {
		PlayerTicks.register(Level8Wanderers::tick);
	}

	/** Feet height at stop {@code i} of the avenue (the line runs two above the floor). */
	private static Vec3 feet(int i) {
		return Level8Avenue.line().get(i).add(0.5, -2, 0.5);
	}

	private static int index(int[] cave) {
		List<int[]> stops = Level8Avenue.stops();
		for (int i = 0; i < stops.size(); i++) if (Arrays.equals(stops.get(i), cave)) return i;
		throw new IllegalStateException("not on the avenue: " + Arrays.toString(cave));
	}

	/** Every stop from {@code from} to {@code to}, the named ones marked. */
	private static Walker walker(String name, int from, int to, Map<Integer, String> stops, String[][] members) {
		List<Vec3> way = new ArrayList<>();
		List<String> stopAt = new ArrayList<>();
		List<Boolean> turns = new ArrayList<>();
		for (int i = from; i <= to; i++) {
			String stop = stops.get(i);
			int[] c = Level8Avenue.stops().get(i);
			turns.add(Level8Avenue.kind(c[0], c[1], c[2]) == Level8Avenue.Kind.TURN);
			Level8Outpost.Hall hall = stop == null ? null
					: Level8Camp.SETTLEMENTS.stream().filter(t -> t.name().equals(stop)).map(Level8Camp.Settlement::hall).findFirst().orElse(null);
			// At a settlement: the walkway in front of its hall (the hall fills that cave).
			way.add(hall == null ? feet(i) : new Vec3(hall.cx() + 0.5, hall.floor(), hall.cz() + 0.5));
			stopAt.add(stop);
		}
		boolean[] turn = new boolean[turns.size()];
		for (int i = 0; i < turn.length; i++) turn[i] = turns.get(i);
		return new Walker(name, way, stopAt.toArray(String[]::new), turn, members);
	}

	static Walker caravan() {
		int nest = index(Level8Outpost.NEST.cave()), hammotz = index(Level8Outpost.HAMMOTZ.cave()), bonfire = index(Level8Outpost.BONFIRE.cave());
		return walker("caravan", nest, bonfire, Map.of(nest, "nest", hammotz, "hammotz", bonfire, "bonfire"),
				new String[][] {{"caravan_trader", "trader"}, {"caravan_hand", "colonist"}, {"mule", ""}});
	}

	static Walker runner() {
		int hammotz = index(Level8Outpost.HAMMOTZ.cave()), camp4 = index(Level8SideCaves.CAMP4.walk());
		return walker("runner", hammotz, camp4, Map.of(hammotz, "hammotz", camp4, "camp4"), new String[][] {{"camp4_runner", "drifter"}});
	}

	/** Where the hunters may camp: plain stops above the Nest, clear of the first cave and of the Nest itself. */
	static List<Integer> campStops() {
		List<Integer> out = new ArrayList<>();
		int nest = index(Level8Outpost.NEST.cave());
		List<int[]> stops = Level8Avenue.stops();
		for (int i = 0; i < nest - 3; i++) {
			int[] c = stops.get(i);
			if (Level8Avenue.along(i) >= 300 && Level8Avenue.kind(c[0], c[1], c[2]) == Level8Avenue.Kind.STOP) out.add(i);
		}
		return out;
	}

	private static State state(ServerLevel level) {
		return STATES.computeIfAbsent(level, k -> new State());
	}

	private static void tick(ServerPlayer first) {
		ServerLevel level = first.level();
		if (!Level8.is(level) || level.players().getFirst() != first) return;
		State s = state(level);
		long now = level.getGameTime();
		walk(level, s.caravan, now);
		walk(level, s.runner, now);
		hunters(level, s, now);
		if (now % 40 == 0) strays(level, s);
	}

	/** On along the way (unless resting or halted by a player), then its people put where it is, or taken out. */
	private static void walk(ServerLevel level, Walker w, long now) {
		ServerPlayer near = nearest(level, w.at, NEAR);
		boolean halted = near != null && near.position().distanceTo(w.at) < HALT;
		if (now >= w.resting && !halted) {
			Vec3 target = w.way.get(w.next);
			Vec3 gap = target.subtract(w.at);
			if (gap.length() <= SPEED) {
				w.at = target;
				String stop = w.stopAt[w.next];
				if (stop != null) arrive(level, w, stop, now);
				if (w.next + w.dir < 0 || w.next + w.dir >= w.way.size()) w.dir = -w.dir;
				w.next += w.dir;
			} else {
				w.at = w.at.add(gap.normalize().scale(SPEED));
			}
		}
		if (near != null && !w.turning() && level.areEntitiesLoaded(ChunkPos.pack(BlockPos.containing(w.at).getX() >> 4, BlockPos.containing(w.at).getZ() >> 4))) {
			place(level, w, near);
		} else {
			clear(level, w.ids);
		}
	}

	/** At a stop: rest there; a caravan tops up the settlement's stock (or, robbed on the way, has nothing to give). */
	private static void arrive(ServerLevel level, Walker w, String stop, long now) {
		w.resting = now + STOP_TICKS;
		if (!w.name.equals("caravan")) return;
		Level8Camp.Settlement s = Level8Camp.SETTLEMENTS.stream().filter(t -> t.name().equals(stop)).findFirst().orElseThrow();
		ServerPlayer near = nearest(level, w.at, 24);
		if (w.robbed) {
			if (near != null) say(near, w.members[0][0], Component.translatable("message.noclip_backrooms.l8_caravan.robbed"));
		} else {
			Stock stock = Camps.stock(Level8.KEY, s.hall().middle());
			stock.add(Stock.Good.FOOD, FOOD);
			stock.add(Stock.Good.MEDICINE, MEDICINE);
			if (near != null) say(near, w.members[0][0], Component.translatable("message.noclip_backrooms.l8_caravan.arrived"));
		}
		// The next leg's luck.
		w.robbed = level.getRandom().nextInt(100) < ROBBED_PERCENT;
	}

	/** Its people in the world, one behind another along the way, facing on (or the player, while halted). */
	private static void place(ServerLevel level, Walker w, ServerPlayer near) {
		Vec3 heading = w.heading();
		for (int i = 0; i < w.members.length; i++) {
			Entity e = i < w.ids.size() ? level.getEntity(w.ids.get(i)) : null;
			if (e == null || !e.isAlive()) {
				e = spawn(level, w.members[i][0], w.members[i][1]);
				if (e == null) return;
				if (i < w.ids.size()) w.ids.set(i, e.getUUID());
				else w.ids.add(e.getUUID());
			}
			Vec3 spot = w.at.subtract(heading.scale(2.2 * i));
			double y = ground(level, spot);
			float yaw = (float) (Math.toDegrees(Math.atan2(-heading.x, heading.z)));
			e.snapTo(spot.x, y, spot.z, yaw, 0);
			if (e instanceof Mob mob && i == 0 && near.distanceTo(e) < HALT + 1) Camps.face(mob, near.position());
		}
	}

	/** The floor under a spot on the way: from three above down to four below, the first place one can stand. */
	private static double ground(ServerLevel level, Vec3 spot) {
		BlockPos base = BlockPos.containing(spot);
		for (int dy = 3; dy >= -4; dy--) {
			BlockPos feet = base.above(dy);
			if (Camps.walkable(level, feet)) return feet.getY();
		}
		return spot.y;
	}

	private static @Nullable Entity spawn(ServerLevel level, String role, String look) {
		Mob mob = look.isEmpty() ? EntityTypes.MULE.create(level, EntitySpawnReason.EVENT) : People.type(look).create(level, EntitySpawnReason.EVENT);
		if (mob == null) return null;
		mob.setNoAi(true);
		mob.setInvulnerable(true);
		if (!look.isEmpty()) {
			mob.setCustomName(Component.translatable("resident.noclip_backrooms.l8_" + role));
			mob.setCustomNameVisible(true);
		}
		level.addFreshEntity(mob);
		mob.addTag(TAG);
		if (role.equals("caravan_trader")) mob.addTag(ShopRole.L8_CARAVAN.tag());
		return mob;
	}

	private static void clear(ServerLevel level, List<UUID> ids) {
		for (UUID id : ids) {
			Entity e = level.getEntity(id);
			if (e != null) e.discard();
		}
		ids.clear();
	}

	/** Wanderers nobody is keeping (left over from before a restart, or from a group gone on): taken out. */
	private static void strays(ServerLevel level, State s) {
		Set<UUID> kept = new HashSet<>(s.caravan.ids);
		kept.addAll(s.runner.ids);
		kept.addAll(s.hunters);
		for (ServerPlayer p : level.players()) {
			for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(NEAR), m -> m.entityTags().contains(TAG))) {
				if (!kept.contains(m.getUUID())) m.discard();
			}
		}
	}

	/** The hunting party: camp, talk in their own tongue, leave a ration by someone near death, move on now and then. */
	private static void hunters(ServerLevel level, State s, long now) {
		List<Integer> spots = campStops();
		RandomSource random = level.getRandom();
		if (s.camp < 0) {
			s.camp = spots.get(random.nextInt(spots.size()));
			s.campSince = now;
		}
		Vec3 middle = feet(s.camp);
		ServerPlayer near = nearest(level, middle, NEAR);
		if (near == null || !level.areEntitiesLoaded(ChunkPos.pack(BlockPos.containing(middle).getX() >> 4, BlockPos.containing(middle).getZ() >> 4))) {
			clear(level, s.hunters);
			// They break camp only unseen.
			if (s.campLeaving || now - s.campSince >= CAMP_TICKS) {
				s.camp = spots.get(random.nextInt(spots.size()));
				s.campSince = now;
				s.campLeaving = false;
			}
			return;
		}
		String[] looks = {"drifter", "wanderer", "drifter"};
		for (int i = 0; i < looks.length; i++) {
			Entity e = i < s.hunters.size() ? level.getEntity(s.hunters.get(i)) : null;
			if (e == null || !e.isAlive()) {
				e = spawn(level, "tribe_hunter", looks[i]);
				if (e == null) return;
				if (i < s.hunters.size()) s.hunters.set(i, e.getUUID());
				else s.hunters.add(e.getUUID());
				double angle = i * Math.PI * 2 / looks.length;
				Vec3 spot = middle.add(Math.cos(angle) * 1.8, 0, Math.sin(angle) * 1.8);
				e.snapTo(spot.x, ground(level, spot), spot.z, 0, 0);
			}
			if (e instanceof Mob mob) Camps.face(mob, near.distanceTo(e) < 16 ? near.position() : middle);
		}
		if (near.position().distanceTo(middle) < 16 && now >= s.nextWord) {
			s.nextWord = now + 160 + random.nextInt(160);
			say(near, "tribe_hunter", Component.literal(words(random)).withStyle(ChatFormatting.ITALIC));
		}
		if (!s.campLeaving && near.position().distanceTo(middle) < 12 && near.getHealth() <= near.getMaxHealth() * LOW) {
			Entity giver = level.getEntity(s.hunters.getFirst());
			Vec3 drop = near.position();
			ItemEntity ration = new ItemEntity(level, drop.x, drop.y + 0.3, drop.z, new ItemStack(Items.BREAD, 2));
			level.addFreshEntity(ration);
			if (giver != null) say(near, "tribe_hunter", Component.literal(words(random)).withStyle(ChatFormatting.ITALIC));
			s.campLeaving = true;
		}
	}

	/** Words in the tribe's tongue: syllables nobody here knows. */
	static String words(RandomSource random) {
		String[] syllables = {"ka", "ru", "mo", "th", "ael", "vin", "sho", "ga", "nu", "ir", "ek", "lo", "tha", "um"};
		StringBuilder out = new StringBuilder();
		int count = 2 + random.nextInt(3);
		for (int w = 0; w < count; w++) {
			if (w > 0) out.append(' ');
			int n = 1 + random.nextInt(3);
			for (int k = 0; k < n; k++) out.append(syllables[random.nextInt(syllables.length)]);
		}
		String text = out.toString();
		return Character.toUpperCase(text.charAt(0)) + text.substring(1) + (random.nextBoolean() ? "." : "?");
	}

	private static void say(ServerPlayer player, String role, Component what) {
		player.sendSystemMessage(Component.translatable("resident.noclip_backrooms.l8_" + role).append(": ").append(what));
	}

	private static @Nullable ServerPlayer nearest(ServerLevel level, Vec3 at, double within) {
		ServerPlayer best = null;
		double bestD = within;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator()) continue;
			double d = p.position().distanceTo(at);
			if (d < bestD) {
				bestD = d;
				best = p;
			}
		}
		return best;
	}

	// --- tests ---

	static Vec3 caravanAt(ServerLevel level) {
		return state(level).caravan.at;
	}

	/** Puts the caravan a few blocks short of a settlement's stop, walking toward it, with luck on its side. */
	static Vec3 caravanBefore(ServerLevel level, String stop) {
		Walker w = state(level).caravan;
		int i = Arrays.asList(w.stopAt).indexOf(stop);
		int from = i == 0 ? 1 : i - 1;
		w.dir = from < i ? 1 : -1;
		w.next = i;
		Vec3 d = w.way.get(i).subtract(w.way.get(from)).normalize();
		w.at = w.way.get(i).subtract(d.scale(3));
		w.resting = 0;
		w.robbed = false;
		return w.at;
	}

	static long resting(ServerLevel level) {
		return Math.max(0, state(level).caravan.resting - level.getGameTime());
	}

	static int caravanPeople(ServerLevel level) {
		return (int) state(level).caravan.ids.stream().map(level::getEntity).filter(e -> e != null && e.isAlive()).count();
	}

	/** Sends the runner back to its start at Hammotz, resting there a minute. */
	static void runnerHome(ServerLevel level) {
		Walker w = state(level).runner;
		w.at = w.way.getFirst();
		w.next = 1;
		w.dir = 1;
		w.resting = level.getGameTime() + STOP_TICKS;
	}

	static Vec3 runnerAt(ServerLevel level) {
		return state(level).runner.at;
	}

	static int runnerPeople(ServerLevel level) {
		return (int) state(level).runner.ids.stream().map(level::getEntity).filter(e -> e != null && e.isAlive()).count();
	}

	static Vec3 campAt(ServerLevel level) {
		State s = state(level);
		if (s.camp < 0) s.camp = campStops().getFirst();
		// Fresh: a camp past its 15 minutes moves the first tick its chunk's entities are not in yet, as the caller walks up.
		s.campSince = level.getGameTime();
		return feet(s.camp);
	}

	static int hunters(ServerLevel level) {
		return (int) state(level).hunters.stream().map(level::getEntity).filter(e -> e != null && e.isAlive()).count();
	}

	static boolean campLeaving(ServerLevel level) {
		return state(level).campLeaving;
	}
}
