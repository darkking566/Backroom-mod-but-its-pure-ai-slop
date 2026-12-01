package dev.noclip.backrooms.level1;

import dev.noclip.backrooms.core.LongBedBlock;
import dev.noclip.backrooms.core.org.Orgs;
import dev.noclip.backrooms.core.people.Activity;
import dev.noclip.backrooms.core.people.Needs;
import dev.noclip.backrooms.core.people.Needs.Want;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.Routes;
import dev.noclip.backrooms.core.people.Stock;
import dev.noclip.backrooms.core.people.Stock.Good;
import dev.noclip.backrooms.core.people.WorkSpots;
import dev.noclip.backrooms.core.trade.ShopRole;
import dev.noclip.backrooms.items.BackroomsItems;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;

/**
 * The days of the Trader's Keep's own people (trial): they get thirsty, hungry and tired, drink and eat out of the camp's
 * stock at the lockers, sleep on the bedrolls and otherwise work at the furniture. When the stock runs low one of the two
 * hands goes out past the barriers to look for more. A player may add water or a bandage.
 */
final class KeepLife {
	private static final double SPEED = 0.06;
	/** Portions one search brings back. */
	private static final int FOUND = 3;
	/** The B.N.T.G. pays at most this much favor to one player per stretch of this many ticks. */
	private static final int FAVOR_CAP = 3, FAVOR_TICKS = 24000;

	private static final class State {
		final Needs needs;
		/** The camp they belong to (its district). */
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

		State(Needs needs, long camp) {
			this.needs = needs;
			this.camp = camp;
		}
	}

	// shortcut: needs, stock and favor limits live only in memory (Level 1 goes when it empties); save them if a camp
	// must outlast a restart.
	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<Long, Stock> STOCKS = new HashMap<>();
	private static final Map<UUID, Long> CLICKED = new HashMap<>();
	/** Per player: when the current stretch began and how much favor it has paid. */
	private static final Map<UUID, long[]> PAID = new HashMap<>();

	private KeepLife() {
	}

	static void clear() {
		STATES.clear();
		STOCKS.clear();
		CLICKED.clear();
		PAID.clear();
	}

	static void register() {
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			// The client cannot see tags: offering a person one of these is never also drinking or using it.
			if (level.isClientSide()) {
				return hand == InteractionHand.MAIN_HAND && entity instanceof Person && gift(player.getMainHandItem()) != null
						? InteractionResult.SUCCESS : InteractionResult.PASS;
			}
			if (hand != InteractionHand.MAIN_HAND || !(entity instanceof Person person)
					|| !(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel server)
					|| !person.entityTags().contains(Residents.TAG) || ShopRole.of(person) != null
					|| !Residents.inKeep(server, person.blockPosition())) return InteractionResult.PASS;
			// One click reaches the server twice (with and without the spot clicked on): answer once.
			long now = server.getGameTime();
			Long last = CLICKED.put(serverPlayer.getUUID(), now);
			if (last != null && now - last < 5 && now >= last) return InteractionResult.SUCCESS;
			talk(server, serverPlayer, person);
			return InteractionResult.SUCCESS;
		});
	}

	/** For tests: how this person feels now. */
	static void setNeeds(Person person, float thirst, float hunger, float tired) {
		Needs needs = state(person).needs;
		needs.thirst = thirst;
		needs.hunger = hunger;
		needs.tired = tired;
	}

	static Needs needs(Person person) {
		return state(person).needs;
	}

	/** The stock of the camp whose district holds this position. */
	static Stock stock(BlockPos at) {
		return STOCKS.computeIfAbsent(camp(at), k -> new Stock(Stock.LOW, Stock.LOW, 0));
	}

	private static long camp(BlockPos at) {
		return ((long) Math.floorDiv(at.getX(), Level1Layout.DISTRICT) << 32)
				^ (Math.floorDiv(at.getZ(), Level1Layout.DISTRICT) & 0xffffffffL);
	}

	private static State state(Person person) {
		return STATES.computeIfAbsent(person.getUUID(), id -> {
			var random = person.getRandom();
			// Everyone starts somewhere else in their day, so they do not all queue at once.
			return new State(new Needs(random.nextInt(75), random.nextInt(75), random.nextInt(60)), camp(person.blockPosition()));
		});
	}

	/** The two hands go out for supplies; the traders mind their counters. */
	private static boolean hand(Person person) {
		return person.getType() == People.type("mechanic") || person.getType() == People.type("clerk");
	}

	private static void talk(ServerLevel level, ServerPlayer player, Person person) {
		Stock stock = stock(person.blockPosition());
		State state = state(person);
		ItemStack held = player.getMainHandItem();
		Good good = gift(held);
		if (good == null) {
			Good lacking = stock.lacking();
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
		intel(level, player, person);
		long[] paid = PAID.computeIfAbsent(player.getUUID(), id -> new long[] {level.getGameTime(), 0});
		if (level.getGameTime() - paid[0] >= FAVOR_TICKS) {
			paid[0] = level.getGameTime();
			paid[1] = 0;
		}
		// Only members earn favor (Orgs.reward sees to that).
		if (paid[1] < FAVOR_CAP) {
			paid[1]++;
			Orgs.reward(player, "bntg", 1);
		}
	}

	/** What the camp would take this as, or null. */
	private static Good gift(ItemStack held) {
		if (held.is(Level1Items.ALMOND_WATER)) return Good.WATER;
		return held.is(Level1Items.BANDAGE) || held.is(BackroomsItems.FIELD_BANDAGE) || held.is(BackroomsItems.ROUGH_BANDAGE)
				|| held.is(BackroomsItems.STERILE_BANDAGE) ? Good.MEDICINE : null;
	}

	private static void reply(ServerPlayer player, Person person, String key) {
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.camp." + key, person.getDisplayName()));
	}

	/** Where the nearest other kind of settlement lies. */
	private static void intel(ServerLevel level, ServerPlayer player, Person person) {
		long seed = Level1ChunkGenerator.planSeed(level.getChunkSource().randomState());
		int x0 = Math.floorDiv(person.getBlockX(), Level1Layout.DISTRICT), z0 = Math.floorDiv(person.getBlockZ(), Level1Layout.DISTRICT);
		for (int ring = 1; ring < 24; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					var base = Level1Layout.base(seed, x0 + dx, z0 + dz);
					if (base == Level1Layout.Base.NONE || base == Level1Layout.Base.TRADERS_KEEP) continue;
					String side = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "east" : "west") : (dz > 0 ? "south" : "north");
					int metres = (int) Math.round(Math.hypot(dx, dz) * Level1Layout.DISTRICT);
					player.sendSystemMessage(Component.translatable("message.noclip_backrooms.camp.intel", person.getDisplayName(),
							Component.translatable("direction.noclip_backrooms." + side), metres,
							Component.translatable("base.noclip_backrooms." + base.name().toLowerCase(Locale.ROOT))));
					return;
				}
			}
		}
	}

	static void tick(ServerLevel level, Person person, int now) {
		// Whoever is gone (Level 1 emptied, for one) gives up their locker, bed and errand.
		if (now % 200 == 0) STATES.keySet().removeIf(id -> level.getEntity(id) == null);
		State state = state(person);
		if (person.activity() == Activity.SLEEP) {
			if (state.needs.sleepTick()) wake(person, state);
			return;
		}
		state.needs.tick();
		ServerPlayer near = null;
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && player.distanceTo(person) < 4) near = player;
		}
		if (near != null) {
			say(near, person, state, now);
			// A pressing need or an errand is seen to whoever is watching; work is put down to look at them.
			if (state.want == Want.NONE && state.fetching == null && state.needs.urgent() == Want.NONE) {
				person.stopActivity();
				if (state.jobEnds != 0) drop(person, state);
				Walkers.face(person, near.position());
				return;
			}
		}
		if (state.job == null) {
			if (now >= state.waitUntil) choose(level, person, state, now);
		} else if (state.jobEnds == 0) {
			walk(level, person, state, now);
		} else {
			use(level, person, state, now);
		}
	}

	private static void say(ServerPlayer player, Person person, State state, int now) {
		Want urgent = state.needs.urgent();
		if (urgent == Want.NONE || now < state.nextLine) return;
		state.nextLine = now + 600;
		Stock stock = stock(person.blockPosition());
		boolean out = urgent == Want.DRINK && stock.count(Good.WATER) == 0 || urgent == Want.EAT && stock.count(Good.FOOD) == 0;
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.need." + (out ? "no_" : "")
				+ urgent.name().toLowerCase(Locale.ROOT), person.getDisplayName()));
	}

	private static void choose(ServerLevel level, Person person, State state, int now) {
		Stock stock = stock(person.blockPosition());
		if (state.fetching != null) {
			// Carrying something home: find a locker that is free.
			if (state.got) head(level, person, state, pick(level, person, Want.DRINK), now);
			else state.fetching = null;
			return;
		}
		Want want = state.needs.urgent();
		if (want == Want.DRINK && stock.count(Good.WATER) == 0 || want == Want.EAT && stock.count(Good.FOOD) == 0) want = Want.NONE;
		// One hand out at a time, so the camp is never left empty.
		Good lacking = stock.lacking();
		if (want == Want.NONE && lacking != null && hand(person)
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
		return good == Good.WATER ? "noclip_backrooms:almond_water" : "minecraft:bread";
	}

	private static WorkSpots.Spot pick(ServerLevel level, Person person, Want want) {
		// Around the camp's middle, not the person: someone out searching may be much further off than the search reaches.
		BlockPos middle = new BlockPos(Math.floorDiv(person.getBlockX(), Level1Layout.DISTRICT) * Level1Layout.DISTRICT + 32,
				person.getBlockY(), Math.floorDiv(person.getBlockZ(), Level1Layout.DISTRICT) * Level1Layout.DISTRICT + 34);
		return WorkSpots.pick(level, person, middle, at -> {
			if (!BasePlan.inside(Math.floorMod(at.getX(), Level1Layout.DISTRICT), Math.floorMod(at.getZ(), Level1Layout.DISTRICT))) return false;
			BlockState block = level.getBlockState(at);
			boolean fits = switch (want) {
				case DRINK, EAT -> block.is(Level1Blocks.SUPPLY_LOCKER);
				case SLEEP -> block.is(Level1Blocks.BEDROLL) && block.getValue(LongBedBlock.PART) == BedPart.HEAD;
				case NONE -> block.is(WorkSpots.BLOCKS) && !block.is(Level1Blocks.SUPPLY_LOCKER);
			};
			return fits && STATES.entrySet().stream().noneMatch(e -> !e.getKey().equals(person.getUUID())
					&& e.getValue().job != null && (BlockPos.containing(e.getValue().job.target()).equals(at)
					// One gap between two lockers serves both: only one person to a gap.
					|| BlockPos.containing(e.getValue().job.stand()).distManhattan(at) == 1));
		});
	}

	/** Somewhere outside the barriers but inside this district to rummage: beside something, if anything stands there. */
	private static WorkSpots.Spot searchSpot(ServerLevel level, Person person) {
		int x0 = Math.floorDiv(person.getBlockX(), Level1Layout.DISTRICT) * Level1Layout.DISTRICT;
		int z0 = Math.floorDiv(person.getBlockZ(), Level1Layout.DISTRICT) * Level1Layout.DISTRICT;
		var random = person.getRandom();
		int noWay = 0;
		for (int attempt = 0; attempt < 120 && noWay < 4; attempt++) {
			int lx = 6 + random.nextInt(52), lz = 8 + random.nextInt(48);
			if (lx >= BasePlan.MIN_X - 1 && lx <= BasePlan.MAX_X + 1 && lz >= BasePlan.MIN_Z - 1 && lz <= BasePlan.MAX_Z + 1) continue;
			BlockPos at = new BlockPos(x0 + lx, person.getBlockY(), z0 + lz);
			if (!open(level, at)) continue;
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
			Vec3 node = Vec3.atBottomCenterOf(state.path.get(state.node));
			Vec3 gap = new Vec3(node.x - person.getX(), 0, node.z - person.getZ());
			// Right to the middle of each cell, so no corner of the furniture is clipped.
			if (gap.length() <= SPEED) state.node++;
			else Walkers.face(person, node);
			Vec3 step = gap.length() <= SPEED ? gap : gap.normalize().scale(SPEED);
			person.move(MoverType.SELF, new Vec3(step.x, -0.1, step.z));
			return;
		}
		if (state.want == Want.SLEEP) {
			if (!lieDown(level, person, state)) drop(person, state);
			return;
		}
		Stock stock = stock(person.blockPosition());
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

	private static void use(ServerLevel level, Person person, State state, int now) {
		// Settle right up to the thing, so the hands reach it (rummaging needs no such care).
		Vec3 close = state.job.stand().lerp(state.job.target(), 0.22);
		Vec3 gap = new Vec3(close.x - person.getX(), 0, close.z - person.getZ());
		if ((state.fetching == null || state.got) && gap.lengthSqr() > 0.0025) person.move(MoverType.SELF, gap.normalize().scale(0.04));
		Walkers.face(person, state.job.target());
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
		if (state.fetching != null) stock(person.blockPosition()).add(state.fetching, FOUND);
		// Only a finished meal or drink counts.
		state.needs.satisfy(state.want);
		drop(person, state);
		state.waitUntil = now + 40 + level.getRandom().nextInt(80);
	}

	private static boolean lieDown(ServerLevel level, Person person, State state) {
		BlockPos head = BlockPos.containing(state.job.target());
		BlockState bed = level.getBlockState(head);
		if (!(bed.getBlock() instanceof LongBedBlock long2)) return false;
		BlockPos foot = long2.partner(head, bed);
		if (!long2.matches(bed, level.getBlockState(foot))) return false;
		Direction up = Direction.getNearest(head.getX() - foot.getX(), 0, head.getZ() - foot.getZ(), Direction.NORTH);
		state.bedside = person.position();
		// The sleeping figure is drawn lying from its feet toward its head, turned as vanilla turns a sleeper in a bed.
		float yaw = 90 - up.toYRot();
		person.snapTo(foot.getX() + 0.5 - up.getStepX() * 0.4, head.getY() + 0.2, foot.getZ() + 0.5 - up.getStepZ() * 0.4, yaw, 0);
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

	private static void drop(Person person, State state) {
		if (state.got) person.hold(null);
		state.job = null;
		state.path = null;
		state.jobEnds = 0;
		state.want = Want.NONE;
		state.fetching = null;
		state.got = false;
	}
}
