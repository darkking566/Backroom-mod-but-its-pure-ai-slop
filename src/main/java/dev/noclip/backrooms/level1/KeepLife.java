package dev.noclip.backrooms.level1;

import dev.noclip.backrooms.core.LongBedBlock;
import dev.noclip.backrooms.core.people.Activity;
import dev.noclip.backrooms.core.people.Needs;
import dev.noclip.backrooms.core.people.Needs.Want;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.WorkSpots;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * The days of the Trader's Keep's own people (trial): they get thirsty, hungry and tired, drink and eat from the lockers,
 * sleep on the bedrolls and otherwise work at the furniture. Routes come from vanilla's pathfinder; the walking stays ours.
 */
final class KeepLife {
	private static final double SPEED = 0.06;

	private static final class State {
		final Needs needs;
		Want want = Want.NONE;
		/** The thing being walked to or used, the way there, and when its use is over (0 until they arrive). */
		WorkSpots.Spot job;
		Path path;
		int node, jobEnds, giveUp, waitUntil, nextLine;
		/** Where they stood before lying down. */
		Vec3 bedside;

		State(Needs needs) {
			this.needs = needs;
		}
	}

	// shortcut: needs live only in memory (Level 1 goes when it empties); save them if a settlement must outlast a restart.
	private static final Map<UUID, State> STATES = new HashMap<>();

	private KeepLife() {
	}

	static void clear() {
		STATES.clear();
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

	private static State state(Person person) {
		return STATES.computeIfAbsent(person.getUUID(), id -> {
			var random = person.getRandom();
			// Everyone starts somewhere else in their day, so they do not all queue at once.
			return new State(new Needs(random.nextInt(75), random.nextInt(75), random.nextInt(60)));
		});
	}

	static void tick(ServerLevel level, Person person, int now) {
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
			// A pressing need is seen to whoever is watching; work is put down to look at them.
			if (state.want == Want.NONE && state.needs.urgent() == Want.NONE) {
				person.stopActivity();
				if (state.jobEnds != 0) drop(state);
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
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.need." + urgent.name().toLowerCase(java.util.Locale.ROOT),
				person.getDisplayName()));
	}

	private static void choose(ServerLevel level, Person person, State state, int now) {
		state.want = state.needs.urgent();
		state.job = pick(level, person, state.want);
		// Every locker or bedroll taken: carry on working and look again later.
		if (state.job == null && state.want != Want.NONE) {
			state.want = Want.NONE;
			state.job = pick(level, person, Want.NONE);
		}
		state.path = state.job == null ? null : route(person, state.job.stand());
		if (state.path == null) {
			drop(state);
			state.waitUntil = now + 40;
			return;
		}
		person.stopActivity();
		state.node = 0;
		state.giveUp = now + 1200;
	}

	private static WorkSpots.Spot pick(ServerLevel level, Person person, Want want) {
		return WorkSpots.pick(level, person, at -> {
			if (!BasePlan.inside(Math.floorMod(at.getX(), Level1Layout.DISTRICT), Math.floorMod(at.getZ(), Level1Layout.DISTRICT))) return false;
			BlockState block = level.getBlockState(at);
			boolean fits = switch (want) {
				case DRINK, EAT -> block.is(Level1Blocks.SUPPLY_LOCKER);
				case SLEEP -> block.is(Level1Blocks.BEDROLL) && block.getValue(LongBedBlock.PART) == BedPart.HEAD;
				case NONE -> block.is(WorkSpots.BLOCKS) && !block.is(Level1Blocks.SUPPLY_LOCKER);
			};
			return fits && STATES.entrySet().stream().noneMatch(e -> !e.getKey().equals(person.getUUID())
					&& e.getValue().job != null && BlockPos.containing(e.getValue().job.target()).equals(at));
		});
	}

	/** A way round the furniture to stand, or null if there is none. */
	private static Path route(Person person, Vec3 stand) {
		// These people have no AI to settle them: the pathfinder only plans for someone it knows is on the ground.
		person.move(MoverType.SELF, new Vec3(0, -0.1, 0));
		Path path = person.getNavigation().createPath(BlockPos.containing(stand), 0);
		return path != null && path.canReach() ? path : null;
	}

	private static void walk(ServerLevel level, Person person, State state, int now) {
		if (now > state.giveUp) {
			drop(state);
			Walkers.forget(person);
			return;
		}
		if (state.node < state.path.getNodeCount()) {
			BlockPos node = state.path.getNodePos(state.node);
			if (Walkers.step(person, Vec3.atBottomCenterOf(node), SPEED) < 0.4) state.node++;
			return;
		}
		if (state.want == Want.SLEEP) {
			if (!lieDown(level, person, state)) drop(state);
			return;
		}
		Activity activity = switch (state.want) {
			case DRINK -> Activity.LOCKER;
			case EAT -> Activity.EAT;
			default -> Activity.at(level, BlockPos.containing(state.job.target()));
		};
		person.startActivity(activity);
		state.jobEnds = now + (activity.length > 0 ? activity.length : 100 + level.getRandom().nextInt(160));
	}

	private static void use(ServerLevel level, Person person, State state, int now) {
		// Settle right up to the thing, so the hands reach it.
		Vec3 close = state.job.stand().lerp(state.job.target(), 0.22);
		Vec3 gap = new Vec3(close.x - person.getX(), 0, close.z - person.getZ());
		if (gap.lengthSqr() > 0.0025) person.move(MoverType.SELF, gap.normalize().scale(0.04));
		Walkers.face(person, state.job.target());
		if (now < state.jobEnds) return;
		person.stopActivity();
		// Only a finished meal or drink counts.
		state.needs.satisfy(state.want);
		drop(state);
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
		drop(state);
	}

	private static void drop(State state) {
		state.job = null;
		state.path = null;
		state.jobEnds = 0;
		state.want = Want.NONE;
	}
}
