package dev.noclip.backrooms.core.people;

import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.LongBedBlock;
import dev.noclip.backrooms.core.people.Needs.Want;
import dev.noclip.backrooms.core.people.Stock.Good;
import dev.noclip.backrooms.core.trade.ShopRole;
import dev.noclip.backrooms.monsters.deathrat.DeathRat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The days of the people of a settlement with a life of its own: they get thirsty, hungry, tired (and, on the cold levels,
 * cold), drink and eat out of the camp's stock, sleep in the beds, warm up at the fire and otherwise work at the
 * furniture. When the stock runs low one of the camp's hands goes out to look for more. A player may add to the stock.
 * Each level says where its camps are and what they are like through a {@link Site} (Level 1's camps first; Level 8's
 * settlements, docs/5-樓層/015-Level8-洞穴系統.md 四.7, B11).
 *
 * <p>They can be hurt and killed. In order: get away from whatever threatens them, get patched up (by the medic, or by
 * themselves, which is slower and mends less), see to a pressing need, work.
 */
public final class Camps {
	private static final double SPEED = 0.06, RUN = 0.13;
	/** Below this health they want patching up. */
	private static final float HURT_BELOW = 14;
	/** Ticks of dressing a wound, with the medic and alone, and what a dressing of one's own mends. */
	private static final int MEDIC_TICKS = 100, SELF_TICKS = 200, SELF_HEAL = 8;
	/** How close a monster or an enemy must be, in sight, to send them running. */
	private static final double SCARE = 10;
	/** How long the camp shuns a player who struck one of them. */
	private static final int HOSTILE_TICKS = 6000;
	private static final String BANDAGE = "noclip_backrooms:bandage";

	/** What a camp's people have: who goes out for supplies, where they drink and eat, whether there are beds. */
	public record Camp(Predicate<Person> hand, Predicate<BlockState> supplies, boolean beds) {
	}

	/** Where a level's camps are and what is particular to them. */
	public interface Site {
		/** The camp whose ground holds this spot, or null. */
		@Nullable Camp camp(ServerLevel level, BlockPos at);

		/** Which camp (of this level) a spot belongs to. */
		long key(BlockPos at);

		/** One of this level's camp people (the ones these days are for). */
		boolean resident(Person person);

		/** Where to look for furniture from: the camp's middle. */
		BlockPos middle(Person person);

		/** Inside the camp proper (lockers, beds and work are looked for only here). */
		boolean inside(BlockPos at);

		/** Somewhere to run to without leaving the camp's ground. */
		boolean roam(BlockPos at);

		/** One try at a spot to rummage for supplies (outside the camp proper), or null to try again. */
		@Nullable BlockPos search(Person person, RandomSource random);

		/** Furniture to work at. */
		default boolean work(BlockState block) {
			return block.is(WorkSpots.BLOCKS);
		}

		/** Somewhere to warm up (a fire, a hot bath). */
		default boolean warm(BlockState block) {
			return false;
		}

		/** Cold gained per tick out here (0 on a level that is not cold). */
		default float chill(ServerLevel level, Person person) {
			return 0;
		}

		/** What the camp takes a held item as, or null. */
		@Nullable Good gift(ItemStack held);

		/** After a gift: what they tell the player. */
		default void thanked(ServerLevel level, ServerPlayer player, Person person) {
		}

		/** After a gift, at most a few times a day: the reward. */
		default void reward(ServerLevel level, ServerPlayer player, Person person) {
		}

		/** The item id someone leaves behind who carried nothing home. */
		String leaves(Person person);
	}

	private static final Map<String, Site> SITES = new ConcurrentHashMap<>();
	private static boolean registered;

	/** A level's camps; the first call also hooks up the events every camp shares. */
	public static void site(String levelKey, Site site) {
		SITES.put(levelKey, site);
		if (!registered) {
			registered = true;
			register();
		}
	}

	private static @Nullable Site site(ServerLevel level) {
		String key = BackroomsDimensions.key(level);
		return key == null ? null : SITES.get(key);
	}

	private static String siteKey(ServerLevel level) {
		return BackroomsDimensions.key(level);
	}

	public static boolean looks(Person person, String... looks) {
		return List.of(looks).contains(BuiltInRegistries.ENTITY_TYPE.getKey(person.getType()).getPath().substring("person_".length()));
	}

	/** The camp whose ground holds this spot, or null if none of the camps with days of their own does. */
	private static @Nullable Camp camp(ServerLevel level, BlockPos at) {
		Site site = site(level);
		return site == null ? null : site.camp(level, at);
	}

	private static boolean resident(Person person) {
		return person.level() instanceof ServerLevel level && site(level) != null && site(level).resident(person);
	}

	/** A resident whose days these are (shop counters keep to the old stroll). */
	public static boolean lives(ServerLevel level, Person person) {
		return resident(person) && ShopRole.of(person) == null && camp(level, person.blockPosition()) != null;
	}

	public static boolean inCamp(ServerLevel level, BlockPos at) {
		return camp(level, at) != null;
	}

	/** Whether the bed at this spot is one of the camp's people's (one is lying on it or on the way to it). */
	public static boolean reserved(ServerLevel level, BlockPos at, BlockState bed) {
		BlockPos head = LongBedBlock.head(at, bed);
		return STATES.values().stream().anyMatch(state -> state.want == Want.SLEEP && state.job != null
				&& BlockPos.containing(state.job.target()).equals(head));
	}
	/** Portions one search brings back. */
	private static final int FOUND = 3;
	/** The B.N.T.G. pays at most this much favor to one player per stretch of this many ticks. */
	private static final int FAVOR_CAP = 3, FAVOR_TICKS = 24000;

	private static final class State {
		final Needs needs;
		/** The level's camps and the camp they belong to. */
		final String site;
		final long camp;
		Want want = Want.NONE;
		/** What they are out looking for, and whether they have it yet. */
		Good fetching;
		boolean got;
		/** The thing being walked to or used, the way there, and when its use is over (0 until they arrive). */
		WorkSpots.Spot job;
		List<BlockPos> path;
		int node, jobEnds, giveUp, waitUntil, nextLine;
		/** Where they stood before lying down. */
		Vec3 bedside;
		boolean hurt, fleeing;
		/** The medic seeing to this one; for the medic, the one being seen to. */
		UUID healer, patient;
		/** What they run from, until when, and when they next pick a way. */
		Vec3 threat;
		int fleeUntil, repath;

		State(Needs needs, String site, long camp) {
			this.needs = needs;
			this.site = site;
			this.camp = camp;
		}
	}

	// shortcut: needs, stock and favor limits live only in memory (a level goes when it empties); save them if a camp
	// must outlast a restart.
	private static final Map<UUID, State> STATES = ServerState.track(new HashMap<>());
	private static final Map<Long, Stock> STOCKS = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> CLICKED = ServerState.track(new HashMap<>());
	/** Per player: when the current stretch began and how much favor it has paid. */
	private static final Map<UUID, long[]> PAID = ServerState.track(new HashMap<>());
	// shortcut: a camp's grudge is forgotten on restart; save it with the stock if that ever matters.
	/** Per camp, the players it is angry with and until what game time. */
	private static final Map<Long, Map<UUID, Long>> HOSTILE = ServerState.track(new HashMap<>());

	private Camps() {
	}

	public static void clear() {
		STATES.clear();
		STOCKS.clear();
		CLICKED.clear();
		PAID.clear();
		HOSTILE.clear();
	}

	private static void register() {
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			// The client cannot see tags: offering a person one of these is never also drinking or using it.
			if (level.isClientSide()) {
				return hand == InteractionHand.MAIN_HAND && entity instanceof Person
						&& SITES.values().stream().anyMatch(site -> site.gift(player.getMainHandItem()) != null)
						? InteractionResult.SUCCESS : InteractionResult.PASS;
			}
			if (hand != InteractionHand.MAIN_HAND || !(entity instanceof Person person)
					|| !(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel server)
					|| !lives(server, person)) return InteractionResult.PASS;
			// One click reaches the server twice (with and without the spot clicked on): answer once.
			long now = server.getGameTime();
			Long last = CLICKED.put(serverPlayer.getUUID(), now);
			if (last != null && now - last < 5 && now >= last) return InteractionResult.SUCCESS;
			talk(server, serverPlayer, person);
			return InteractionResult.SUCCESS;
		});
		// Raising a hand to one of them is enough, even to one who cannot be harmed; arrows count once they land.
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (player instanceof ServerPlayer attacker && !attacker.isSpectator()) struck(attacker, entity);
			return InteractionResult.PASS;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, dealt, taken, blocked) -> {
			if (source.getEntity() instanceof ServerPlayer attacker) struck(attacker, entity);
		});
		// Squeezing in among the furniture never costs them anything.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof Person person
				&& resident(person)
				&& (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING))));
	}

	private static void struck(ServerPlayer player, Entity entity) {
		if (!(entity instanceof Person person) || !resident(person)
				|| !(person.level() instanceof ServerLevel level) || !inCamp(level, person.blockPosition())) return;
		Long before = HOSTILE.computeIfAbsent(key(level, person.blockPosition()), k -> new HashMap<>())
				.put(player.getUUID(), level.getGameTime() + HOSTILE_TICKS);
		if (before == null || before <= level.getGameTime()) reply(player, person, "attacked");
	}

	private static boolean angry(long camp, ServerPlayer player) {
		Long until = HOSTILE.getOrDefault(camp, Map.of()).get(player.getUUID());
		return until != null && until > player.level().getGameTime();
	}

	/** What this one leaves behind: what they were carrying home, or else one thing of their own. */
	public static ItemStack died(Person person) {
		State state = STATES.remove(person.getUUID());
		Site site = person.level() instanceof ServerLevel level ? site(level) : null;
		String id = state != null && state.got ? item(state.fetching) : site != null ? site.leaves(person) : "minecraft:air";
		return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
	}

	/** For tests: how this person feels now. */
	public static void setNeeds(Person person, float thirst, float hunger, float tired) {
		Needs needs = state(person).needs;
		needs.thirst = thirst;
		needs.hunger = hunger;
		needs.tired = tired;
	}

	public static Needs needs(Person person) {
		return state(person).needs;
	}

	/** The stock of the camp (of the level with this key) whose ground holds this position. */
	public static Stock stock(String levelKey, BlockPos at) {
		return STOCKS.computeIfAbsent(key(levelKey, at), k -> new Stock(Stock.LOW, Stock.LOW, Stock.LOW));
	}

	private static Stock stock(Person person) {
		return stock(siteKey((ServerLevel) person.level()), person.blockPosition());
	}

	/** A camp's key among every level's camps (the level's own key, mixed with which level). */
	private static long key(String levelKey, BlockPos at) {
		return SITES.get(levelKey).key(at) * 0x9E3779B97F4A7C15L + levelKey.hashCode();
	}

	private static long key(ServerLevel level, BlockPos at) {
		return key(siteKey(level), at);
	}

	private static State state(Person person) {
		return STATES.computeIfAbsent(person.getUUID(), id -> {
			var random = person.getRandom();
			// Everyone starts somewhere else in their day, so they do not all queue at once.
			ServerLevel level = (ServerLevel) person.level();
			return new State(new Needs(random.nextInt(75), random.nextInt(75), random.nextInt(60)), siteKey(level), key(level, person.blockPosition()));
		});
	}

	private static void talk(ServerLevel level, ServerPlayer player, Person person) {
		Stock stock = stock(person);
		State state = state(person);
		if (angry(state.camp, player)) {
			reply(player, person, "angry");
			return;
		}
		ItemStack held = player.getMainHandItem();
		Good good = site(level).gift(held);
		if (good == null) {
			Good lacking = stock.lacking(someoneHurt(state.camp));
			reply(player, person, lacking == null ? "stocked" : "lacking." + lacking.name().toLowerCase(Locale.ROOT));
			return;
		}
		boolean parched = good == Good.WATER && state.needs.urgent() == Want.DRINK;
		if (!parched && stock.count(good) >= Stock.FULL) {
			reply(player, person, "enough");
			return;
		}
		if (!player.getAbilities().instabuild) held.shrink(1);
		if (parched) state.needs.satisfy(Want.DRINK);
		else stock.add(good, 1);
		reply(player, person, "thanks");
		site(level).thanked(level, player, person);
		long[] paid = PAID.computeIfAbsent(player.getUUID(), id -> new long[] {level.getGameTime(), 0});
		if (level.getGameTime() - paid[0] >= FAVOR_TICKS) {
			paid[0] = level.getGameTime();
			paid[1] = 0;
		}
		if (paid[1] < FAVOR_CAP) {
			paid[1]++;
			site(level).reward(level, player, person);
		}
	}

	private static void reply(ServerPlayer player, Person person, String key) {
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.camp." + key, person.getDisplayName()));
	}

	public static void tick(ServerLevel level, Person person, int now) {
		// Whoever is gone (their level emptied, for one) gives up their locker, bed and errand; only this level's are checked.
		String here = siteKey(level);
		if (now % 200 == 0) STATES.entrySet().removeIf(e -> e.getValue().site.equals(here)
				&& !(level.getEntity(e.getKey()) instanceof Person other && other.isAlive()));
		// The dead are still about while they fall.
		if (!person.isAlive()) return;
		State state = state(person);
		if (person.isInvulnerable()) person.setInvulnerable(false);
		state.hurt = person.getHealth() < HURT_BELOW;
		if (flee(level, person, state, now)) return;
		boolean careable = state.hurt && stock(person).count(Good.MEDICINE) > 0;
		if (person.activity() == Activity.SLEEP) {
			if (state.needs.sleepTick() || careable) wake(person, state);
			return;
		}
		state.needs.tick();
		state.needs.cold = Math.min(100, state.needs.cold + site(level).chill(level, person));
		// Nowhere to sleep, so no one is ever tired: that would hide the thirst and hunger behind it.
		if (!camp(level, person.blockPosition()).beds()) state.needs.tired = 0;
		if (state.needs.starving() && now % 200 == 0) person.hurtServer(level, level.damageSources().starve(), 1);
		// shortcut: frozen through only hurts; falling ill and lying down is the Level 8 camps' (B12).
		if (state.needs.cold >= 100 && now % 200 == 0) person.hurtServer(level, level.damageSources().freeze(), 1);
		if (state.patient != null) {
			// The medic stands to while someone is on the way or under their hands.
			State other = STATES.get(state.patient);
			Entity patient = level.getEntity(state.patient);
			if (other != null && person.getUUID().equals(other.healer) && patient != null && patient.isAlive()) {
				if (other.jobEnds == 0) face(person, patient.position());
				return;
			}
			state.patient = null;
			person.hold(null);
		}
		ServerPlayer near = null;
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && player.distanceTo(person) < 4) near = player;
		}
		if (near != null) {
			say(near, person, state, now);
			// A wound, a pressing need or an errand is seen to whoever is watching; work is put down to look at them.
			if (state.want == Want.NONE && state.fetching == null && state.needs.urgent() == Want.NONE && !careable) {
				person.stopActivity();
				if (state.jobEnds != 0) drop(person, state);
				face(person, near.position());
				return;
			}
		}
		// Hurt while at something else: put it down.
		if (careable && state.job != null && state.want != Want.HEAL && !state.got) abandon(person, state);
		if (state.job == null) {
			if (now >= state.waitUntil) choose(level, person, state, now);
		} else if (state.jobEnds == 0) {
			walk(level, person, state, now);
		} else {
			use(level, person, state, now);
		}
	}

	/** Runs from the nearest monster or enemy in sight; false when there is nothing to run from. */
	private static boolean flee(ServerLevel level, Person person, State state, int now) {
		if (now % 5 == 0) {
			Entity worst = null;
			for (Mob mob : level.getEntitiesOfClass(Mob.class, person.getBoundingBox().inflate(SCARE, 3, SCARE),
					mob -> mob.isAlive() && (mob instanceof Enemy || mob instanceof DeathRat) && person.hasLineOfSight(mob))) {
				// Monsters only look for players by themselves; one with nothing else in mind goes for these too.
				if (mob.getTarget() == null) mob.setTarget(person);
				if (worst == null || mob.distanceToSqr(person) < worst.distanceToSqr(person)) worst = mob;
			}
			for (ServerPlayer player : level.players()) {
				if (!player.isSpectator() && player.distanceTo(person) < SCARE && angry(state.camp, player)
						&& person.hasLineOfSight(player)) worst = player;
			}
			if (worst != null) {
				state.threat = worst.position();
				state.fleeUntil = now + 100;
			}
		}
		if (now >= state.fleeUntil) {
			if (state.fleeing) {
				state.fleeing = false;
				state.path = null;
				state.waitUntil = now + 40;
			}
			return false;
		}
		if (!state.fleeing) {
			if (person.activity() == Activity.SLEEP) wake(person, state);
			abandon(person, state);
			state.fleeing = true;
			state.repath = now;
		}
		if (now >= state.repath) {
			state.repath = now + 20;
			state.path = away(level, person, state.threat);
			state.node = 0;
		}
		if (state.path != null) step(person, state, RUN);
		return true;
	}

	/** A way to the furthest from the threat of a handful of places nearby; null if none is further than here. */
	private static List<BlockPos> away(ServerLevel level, Person person, Vec3 threat) {
		var random = person.getRandom();
		java.util.Set<BlockPos> spots = new java.util.HashSet<>();
		// At least four blocks further off than here, so a step or two is not taken for getting away.
		double further = Math.pow(person.position().distanceTo(threat) + 4, 2);
		for (int attempt = 0; attempt < 30; attempt++) {
			BlockPos at = person.blockPosition().offset(random.nextInt(21) - 10, 0, random.nextInt(21) - 10);
			// Never off the camp's ground: out there they would no longer be this camp's people.
			if (key(level, at) != key(level, person.blockPosition()) || !site(level).roam(at)) continue;
			if (open(level, at) && at.distToCenterSqr(threat) > further) spots.add(at);
		}
		if (spots.isEmpty()) return null;
		// The nearest by path may lie off to the side, where the first steps gain nothing (2026-12-02, a trader by a hound):
		// those straight away from the threat come first.
		Vec3 from = person.position();
		var ahead = spots.stream().filter(at -> (at.getX() + 0.5 - from.x) * (from.x - threat.x) + (at.getZ() + 0.5 - from.z) * (from.z - threat.z) > 0)
				.collect(java.util.stream.Collectors.toSet());
		if (!ahead.isEmpty()) {
			List<BlockPos> way = Routes.find(person.blockPosition(), ahead::contains, p -> open(level, p));
			if (way != null) return way;
		}
		// One search for whichever can be reached: the furthest are often behind a wall (2026-12-02, a struck trader stood still).
		return Routes.find(person.blockPosition(), spots::contains, p -> open(level, p));
	}

	private static boolean someoneHurt(long camp) {
		return STATES.values().stream().anyMatch(state -> state.camp == camp && state.hurt);
	}

	private static void say(ServerPlayer player, Person person, State state, int now) {
		Want urgent = state.hurt ? Want.HEAL : state.needs.urgent();
		if (urgent == Want.NONE || now < state.nextLine || angry(state.camp, player)) return;
		state.nextLine = now + 600;
		Stock stock = stock(person);
		boolean out = urgent == Want.DRINK && stock.count(Good.WATER) == 0 || urgent == Want.EAT && stock.count(Good.FOOD) == 0
				|| urgent == Want.HEAL && stock.count(Good.MEDICINE) == 0;
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.need." + (out ? "no_" : "")
				+ (urgent == Want.HEAL ? "hurt" : urgent.name().toLowerCase(Locale.ROOT)), person.getDisplayName()));
	}

	/** Goes to the medic to be seen to, or dresses the wound here if there is no medic to go to. */
	private static void care(ServerLevel level, Person person, State state, int now) {
		Person medic = level.getEntitiesOfClass(Person.class, person.getBoundingBox().inflate(40, 3, 40),
				other -> other != person && other.isAlive() && other.getType() == People.type("medic")
						&& resident(other) && key(level, other.blockPosition()) == state.camp)
				.stream().findFirst().orElse(null);
		State theirs = medic == null ? null : state(medic);
		if (theirs != null && (theirs.fleeing || theirs.want == Want.HEAL)) medic = null;
		List<BlockPos> path = List.of();
		Vec3 stand = person.position();
		Vec3 facing = stand.add(person.getLookAngle());
		if (medic != null) {
			// One at a time.
			if (theirs.patient != null && !theirs.patient.equals(person.getUUID())) {
				state.waitUntil = now + 40;
				return;
			}
			if (medic.activity() == Activity.SLEEP) wake(medic, theirs);
			abandon(medic, theirs);
			if (person.distanceTo(medic) >= 1.8) {
				path = null;
				for (Direction side : Direction.Plane.HORIZONTAL) {
					BlockPos at = medic.blockPosition().relative(side);
					if (!open(level, at)) continue;
					List<BlockPos> way = Routes.find(person.blockPosition(), at, p -> open(level, p));
					if (way != null && (path == null || way.size() < path.size())) {
						path = way;
						stand = Vec3.atBottomCenterOf(at);
					}
				}
				if (path == null) {
					state.waitUntil = now + 40;
					return;
				}
			}
			facing = medic.position();
			theirs.patient = person.getUUID();
			state.healer = medic.getUUID();
		}
		person.stopActivity();
		state.job = new WorkSpots.Spot(stand, facing);
		state.path = path;
		state.want = Want.HEAL;
		state.node = 0;
		state.jobEnds = 0;
		state.giveUp = now + 1200;
	}

	/** A wound being dressed, by the medic's hands or one's own. */
	private static void dress(ServerLevel level, Person person, State state, int now) {
		Person medic = state.healer != null && level.getEntity(state.healer) instanceof Person other && other.isAlive() ? other : null;
		if (state.healer != null && (medic == null || medic.distanceTo(person) > 2.5)) {
			drop(person, state);
			return;
		}
		Person hands = medic != null ? medic : person;
		if (medic != null) {
			face(person, medic.position());
			face(medic, person.position());
		}
		hands.hold(BANDAGE);
		if (now % 12 == 0) {
			hands.swing(InteractionHand.MAIN_HAND);
			level.playSound(null, hands.blockPosition(), SoundEvents.WOOL_PLACE, hands.getSoundSource(), 0.5F, 1.2F);
		}
		if (now < state.jobEnds) return;
		if (stock(person).take(Good.MEDICINE)) person.heal(medic != null ? person.getMaxHealth() : SELF_HEAL);
		hands.hold(null);
		drop(person, state);
		state.waitUntil = now + 40;
	}

	private static void choose(ServerLevel level, Person person, State state, int now) {
		Stock stock = stock(person);
		if (!state.got && state.hurt && stock.count(Good.MEDICINE) > 0) {
			state.fetching = null;
			care(level, person, state, now);
			return;
		}
		if (state.fetching != null) {
			// Carrying something home: find a locker that is free.
			if (state.got) head(level, person, state, pick(level, person, Want.DRINK), now);
			else state.fetching = null;
			return;
		}
		Want want = state.needs.urgent();
		if (want == Want.DRINK && stock.count(Good.WATER) == 0 || want == Want.EAT && stock.count(Good.FOOD) == 0) want = Want.NONE;
		// One hand out at a time, so the camp is never left empty.
		Good lacking = stock.lacking(someoneHurt(state.camp));
		Camp camp = camp(level, person.blockPosition());
		if (want == Want.NONE && lacking != null && camp.hand().test(person)
				&& STATES.values().stream().noneMatch(other -> other.camp == state.camp && other.fetching != null)) {
			state.want = Want.NONE;
			if (head(level, person, state, searchSpot(level, person), now)) state.fetching = lacking;
			return;
		}
		state.want = want;
		WorkSpots.Spot job = pick(level, person, want);
		// Every locker or bedroll taken: carry on working and look again later.
		if (job == null && want != Want.NONE) {
			state.want = Want.NONE;
			job = pick(level, person, Want.NONE);
		}
		head(level, person, state, job, now);
	}

	/** Sets off for a spot; false (and a short wait) if there is none or no way to it. */
	private static boolean head(ServerLevel level, Person person, State state, WorkSpots.Spot job, int now) {
		state.path = job == null ? null
				: Routes.find(person.blockPosition(), BlockPos.containing(job.stand()), at -> open(level, at));
		if (state.path == null) {
			state.job = null;
			state.waitUntil = now + 40;
			return false;
		}
		person.stopActivity();
		person.hold(state.got ? item(state.fetching) : null);
		state.job = job;
		state.node = 0;
		state.jobEnds = 0;
		state.giveUp = now + 1200;
		return true;
	}

	private static String item(Good good) {
		return switch (good) {
			case WATER -> "noclip_backrooms:almond_water";
			case FOOD -> "minecraft:bread";
			case MEDICINE -> BANDAGE;
		};
	}

	private static WorkSpots.Spot pick(ServerLevel level, Person person, Want want) {
		// Around the camp's middle, not the person: someone out searching may be much further off than the search reaches.
		Site site = site(level);
		return WorkSpots.pick(level, person, site.middle(person), at -> {
			if (!site.inside(at)) return false;
			BlockState block = level.getBlockState(at);
			boolean fits = switch (want) {
				case DRINK, EAT -> camp(level, person.blockPosition()).supplies().test(block);
				case SLEEP -> block.getBlock() instanceof LongBedBlock && block.getValue(LongBedBlock.PART) == BedPart.HEAD;
				case NONE -> site.work(block);
				case WARM -> site.warm(block);
				// Wounds are dressed where they stand or beside the medic, never at a piece of furniture.
				case HEAL -> false;
			};
			return fits && STATES.entrySet().stream().noneMatch(e -> !e.getKey().equals(person.getUUID())
					&& e.getValue().job != null && (BlockPos.containing(e.getValue().job.target()).equals(at)
					// One gap between two lockers serves both: only one person to a gap.
					|| BlockPos.containing(e.getValue().job.stand()).distManhattan(at) == 1));
		});
	}

	/** Somewhere outside the camp proper but on its ground to rummage: beside something, if anything stands there. */
	private static WorkSpots.Spot searchSpot(ServerLevel level, Person person) {
		Site site = site(level);
		var random = person.getRandom();
		int noWay = 0;
		for (int attempt = 0; attempt < 120 && noWay < 4; attempt++) {
			BlockPos at = site.search(person, random);
			if (at == null || !open(level, at)) continue;
			Vec3 stand = Vec3.atBottomCenterOf(at);
			Vec3 facing = null;
			for (Direction side : Direction.Plane.HORIZONTAL) {
				BlockPos beside = at.relative(side);
				if (level.isLoaded(beside) && !open(level, beside)) facing = Vec3.atBottomCenterOf(beside);
			}
			// Bare floor will do only if nothing better turns up.
			if (facing == null && attempt < 80) continue;
			if (Routes.find(person.blockPosition(), at, p -> open(level, p)) == null) {
				noWay++;
				continue;
			}
			return new WorkSpots.Spot(stand, facing != null ? facing : stand.add(0, 0, 1));
		}
		return null;
	}

	/** For a level's own errands: floor someone can walk over (as the camps' people walk). */
	public static boolean walkable(ServerLevel level, BlockPos feet) {
		return open(level, feet);
	}

	/** A level takes this one off their days for a while (out on an errand of its own): whatever they were at is put down. */
	public static void forget(Person person) {
		State state = STATES.remove(person.getUUID());
		if (state == null) return;
		if (person.activity() == Activity.SLEEP) wake(person, state);
		else abandon(person, state);
		person.hold(null);
	}

	/** Floor someone can walk over: something underfoot, and nothing in the way or only something as low as a bedroll. */
	private static boolean open(ServerLevel level, BlockPos feet) {
		if (!level.isLoaded(feet) || level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty()) return false;
		for (BlockPos at : new BlockPos[] {feet, feet.above()}) {
			var shape = level.getBlockState(at).getCollisionShape(level, at);
			if (!shape.isEmpty() && shape.max(Direction.Axis.Y) > 0.2) return false;
		}
		return true;
	}

	private static void walk(ServerLevel level, Person person, State state, int now) {
		if (now > state.giveUp) {
			// What is being carried is not thrown away: choose() finds another way home.
			if (state.got) state.job = null;
			else drop(person, state);
			return;
		}
		if (state.node < state.path.size()) {
			step(person, state, SPEED);
			return;
		}
		if (state.want == Want.HEAL) {
			state.jobEnds = now + (state.healer != null ? MEDIC_TICKS : SELF_TICKS);
			return;
		}
		if (state.want == Want.SLEEP) {
			if (!lieDown(level, person, state)) drop(person, state);
			return;
		}
		Stock stock = stock(person);
		// Someone else may have had the last of it on the way here.
		if (state.want == Want.DRINK && !stock.take(Good.WATER) || state.want == Want.EAT && !stock.take(Good.FOOD)) {
			drop(person, state);
			return;
		}
		Activity activity = state.fetching != null ? (state.got ? Activity.STOW : Activity.SEARCH) : switch (state.want) {
			case DRINK -> Activity.LOCKER;
			case EAT -> Activity.EAT;
			default -> Activity.at(level, BlockPos.containing(state.job.target()));
		};
		person.startActivity(activity);
		if (activity == Activity.STOW) person.hold(item(state.fetching));
		state.jobEnds = now + (activity.length > 0 ? activity.length : 100 + level.getRandom().nextInt(160));
	}

	private static void step(Person person, State state, double speed) {
		if (state.node >= state.path.size()) return;
		Vec3 node = Vec3.atBottomCenterOf(state.path.get(state.node));
		Vec3 gap = new Vec3(node.x - person.getX(), 0, node.z - person.getZ());
		// Right to the middle of each cell, so no corner of the furniture is clipped.
		if (gap.length() <= speed) state.node++;
		else face(person, node);
		Vec3 move = gap.length() <= speed ? gap : gap.normalize().scale(speed);
		person.move(MoverType.SELF, new Vec3(move.x, -0.1, move.z));
	}

	private static void use(ServerLevel level, Person person, State state, int now) {
		if (state.want == Want.HEAL) {
			dress(level, person, state, now);
			return;
		}
		// Settle right up to the thing, so the hands reach it (rummaging needs no such care).
		Vec3 close = state.job.stand().lerp(state.job.target(), 0.22);
		Vec3 gap = new Vec3(close.x - person.getX(), 0, close.z - person.getZ());
		if ((state.fetching == null || state.got) && gap.lengthSqr() > 0.0025) person.move(MoverType.SELF, gap.normalize().scale(0.04));
		face(person, state.job.target());
		if (now < state.jobEnds) return;
		person.stopActivity();
		if (state.fetching != null && !state.got) {
			// Found some: now home with it.
			state.got = true;
			state.job = null;
			state.waitUntil = now;
			person.hold(item(state.fetching));
			return;
		}
		if (state.fetching != null) stock(person).add(state.fetching, FOUND);
		// Only a finished meal or drink counts.
		state.needs.satisfy(state.want);
		drop(person, state);
		state.waitUntil = now + 40 + level.getRandom().nextInt(80);
	}

	private static boolean lieDown(ServerLevel level, Person person, State state) {
		BlockPos head = BlockPos.containing(state.job.target());
		BlockState bed = level.getBlockState(head);
		if (!(bed.getBlock() instanceof LongBedBlock long2)) return false;
		// Lying on top of it, whatever its height.
		double top = bed.getCollisionShape(level, head).max(Direction.Axis.Y) + 0.01;
		BlockPos foot = long2.partner(head, bed);
		if (!long2.matches(bed, level.getBlockState(foot))) return false;
		Direction up = Direction.getNearest(head.getX() - foot.getX(), 0, head.getZ() - foot.getZ(), Direction.NORTH);
		state.bedside = person.position();
		// The sleeping figure is drawn lying from its feet toward its head, turned as vanilla turns a sleeper in a bed.
		float yaw = 90 - up.toYRot();
		person.snapTo(foot.getX() + 0.5 - up.getStepX() * 0.4, head.getY() + top, foot.getZ() + 0.5 - up.getStepZ() * 0.4, yaw, 0);
		person.setYBodyRot(yaw);
		person.setYHeadRot(yaw);
		person.setPose(Pose.SLEEPING);
		person.startActivity(Activity.SLEEP);
		return true;
	}

	private static void wake(Person person, State state) {
		person.stopActivity();
		person.setPose(Pose.STANDING);
		if (state.bedside != null) person.snapTo(state.bedside.x, state.bedside.y, state.bedside.z, person.getYRot(), 0);
		state.bedside = null;
		drop(person, state);
	}

	/** Puts down whatever they were at, but not what they are carrying home. */
	private static void abandon(Person person, State state) {
		person.stopActivity();
		person.hold(state.got ? item(state.fetching) : null);
		state.job = null;
		state.path = null;
		state.jobEnds = 0;
		state.want = Want.NONE;
		state.healer = null;
		if (!state.got) state.fetching = null;
	}

	private static void drop(Person person, State state) {
		if (state.got || state.want == Want.HEAL) person.hold(null);
		state.healer = null;
		state.job = null;
		state.path = null;
		state.jobEnds = 0;
		state.want = Want.NONE;
		state.fetching = null;
		state.got = false;
	}

	/** Turns a walker to look at a spot. */
	public static void face(Mob mob, Vec3 target) {
		float yaw = (float) Math.toDegrees(Math.atan2(-(target.x - mob.getX()), target.z - mob.getZ()));
		mob.setYRot(yaw);
		mob.setYHeadRot(yaw);
		mob.yBodyRot = yaw;
	}
}
