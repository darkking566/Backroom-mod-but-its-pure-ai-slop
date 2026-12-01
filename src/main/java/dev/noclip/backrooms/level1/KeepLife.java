package dev.noclip.backrooms.level1;

import dev.noclip.backrooms.core.LongBedBlock;
import dev.noclip.backrooms.core.people.Activity;
import dev.noclip.backrooms.core.people.Needs;
import dev.noclip.backrooms.core.people.Needs.Want;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.Routes;
import dev.noclip.backrooms.core.people.WorkSpots;
import java.util.HashMap;
import java.util.List;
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
import net.minecraft.world.phys.Vec3;

/**
 * The days of the Trader's Keep's own people (trial): they get thirsty, hungry and tired, drink and eat from the lockers,
 * sleep on the bedrolls and otherwise work at the furniture.
 */
final class KeepLife {
	private static final double SPEED = 0.06;

	private static final class State {
		final Needs needs;
		Want want = Want.NONE;
		/** The thing being walked to or used, the way there, and when its use is over (0 until they arrive). */
		WorkSpots.Spot job;
		List<BlockPos> path;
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
		state.path = state.job == null ? null
				: Routes.find(person.blockPosition(), BlockPos.containing(state.job.stand()), at -> open(level, at));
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
					&& e.getValue().job != null && (BlockPos.containing(e.getValue().job.target()).equals(at)
					// One gap between two lockers serves both: only one person to a gap.
					|| BlockPos.containing(e.getValue().job.stand()).distManhattan(at) == 1));
		});
	}

	/** Floor someone can walk over: nothing in the way, or only something as low as a bedroll. */
	private static boolean open(ServerLevel level, BlockPos feet) {
		if (!level.isLoaded(feet)) return false;
		for (BlockPos at : new BlockPos[] {feet, feet.above()}) {
			var shape = level.getBlockState(at).getCollisionShape(level, at);
			if (!shape.isEmpty() && shape.max(Direction.Axis.Y) > 0.2) return false;
		}
		return true;
	}

	private static void walk(ServerLevel level, Person person, State state, int now) {
		if (now > state.giveUp) {
			drop(state);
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
