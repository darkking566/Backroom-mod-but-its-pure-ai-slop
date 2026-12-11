package dev.noclip.backrooms.core.people;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * People of a settlement going out on trips (Level 8: the Empty Nest's waymark crew, the Hammotz explorers, the
 * bonfire's fishers; Level 9's scavengers; docs/5-樓層/016-Level9-黑暗郊區.md 四.8, B10, moved here from level8): when
 * rested, the healthy ones of a role walk out of the hall along the walkway, are off the world once out of sight, and
 * after the trip's time come back down the walkway (each may be lost) and walk back in.
 * <p>shortcut: away is a timer (entities in unloaded chunks stand still); they are not met on the road.
 */
public final class Trips {
	/** How far down the walkway they walk before they are out of sight (a Home's {@link Home#out} may use it). */
	public static final int OUT = 15;

	/** The settlement they set out from: who holds which role, how someone back is put into the world, the way out. */
	public interface Home {
		boolean is(Person person, String role);

		/** The look (skin) someone has, so the one who comes back looks the same. */
		String look(Person person);

		@Nullable Person spawn(ServerLevel level, String role, String look, BlockPos at);

		/** Where they walk back to. */
		BlockPos middle();

		/** Out of sight down the way out, east or west. */
		Vec3 out(boolean east);
	}

	/** What one kind of trip does at its start and end. */
	public interface Kind {
		Home home();

		String role();

		int tripTicks();

		int restTicks();

		/** The chance each one does not come back. */
		double lost();

		/** Setting off (choose where to, {@link Trip#east}). */
		default void start(ServerLevel level, Trip trip, List<Person> going, long now) {
		}

		/** Back: {@code back} of them came home, {@code lost} did not; the ones home are walking in. */
		void home(ServerLevel level, Trip trip, List<Person> back, int lost, long now);
	}

	public record Away(UUID id, String look, float health) {
	}

	public static final class Trip {
		public final List<UUID> leaving = new ArrayList<>();
		public final List<Away> away = new ArrayList<>();
		public final List<UUID> returning = new ArrayList<>();
		public final Map<UUID, List<BlockPos>> paths = new HashMap<>();
		public boolean east;
		public long back, rest;
		/** Of the role at home when the hall was last loaded (unwatched trips go on as numbers with them). */
		public int home;

		public Trip(long now, int restTicks, int home) {
			rest = now + restTicks;
			this.home = home;
		}

		public boolean busy() {
			return !away.isEmpty() || !leaving.isEmpty();
		}

		public boolean walking(UUID id) {
			return leaving.contains(id) || returning.contains(id);
		}
	}

	private Trips() {
	}

	/** One tick while the settlement's people are loaded. */
	public static void tick(ServerLevel level, Kind kind, Trip t, List<Person> people, DoubleSupplier roll) {
		long now = level.getGameTime();
		t.home = (int) people.stream().filter(p -> kind.home().is(p, kind.role()) && !t.leaving.contains(p.getUUID())).count();
		walk(level, kind, t, t.leaving, true);
		walk(level, kind, t, t.returning, false);
		if (!t.busy() && now >= t.rest) {
			List<Person> going = people.stream().filter(p -> kind.home().is(p, kind.role()) && p.isAlive() && p.getHealth() >= 14
					&& !t.returning.contains(p.getUUID())).toList();
			if (going.isEmpty()) t.rest = now + kind.restTicks();
			else {
				kind.start(level, t, going, now);
				for (Person p : going) {
					t.leaving.add(p.getUUID());
					Camps.forget(p);
				}
			}
		}
		if (!t.away.isEmpty() && t.leaving.isEmpty() && now >= t.back) home(level, kind, t, now, roll);
	}

	public static Vec3 out(Kind kind, Trip t) {
		return kind.home().out(t.east);
	}

	/** One tick of them walking out of the hall (or back in); off the world once out of sight. */
	private static void walk(ServerLevel level, Kind kind, Trip t, List<UUID> who, boolean leaving) {
		for (var it = who.iterator(); it.hasNext(); ) {
			UUID id = it.next();
			if (!(level.getEntity(id) instanceof Person p) || !p.isAlive()) {
				t.paths.remove(id);
				it.remove();
				continue;
			}
			BlockPos target = leaving ? BlockPos.containing(out(kind, t)) : kind.home().middle();
			List<BlockPos> path = t.paths.computeIfAbsent(id, k -> {
				List<BlockPos> way = Routes.find(p.blockPosition(), target, at -> Camps.walkable(level, at));
				return way != null ? new ArrayList<>(way) : new ArrayList<>(List.of(target));
			});
			while (!path.isEmpty() && Vec3.atBottomCenterOf(path.getFirst()).subtract(p.position()).horizontalDistance() < 0.1) path.removeFirst();
			if (path.isEmpty()) {
				t.paths.remove(id);
				it.remove();
				if (leaving) {
					t.away.add(new Away(p.getUUID(), kind.home().look(p), p.getHealth()));
					p.discard();
				}
				continue;
			}
			Vec3 node = Vec3.atBottomCenterOf(path.getFirst());
			Vec3 gap = new Vec3(node.x - p.getX(), 0, node.z - p.getZ());
			Camps.face(p, node);
			Vec3 step = gap.length() > 0.08 ? gap.normalize().scale(0.08) : gap;
			p.move(MoverType.SELF, new Vec3(step.x, -0.1, step.z));
		}
		if (leaving && who.isEmpty() && !t.away.isEmpty() && t.back == 0) t.back = level.getGameTime() + kind.tripTicks();
	}

	/** The trip is over: each comes back unless its roll is under the kind's lost chance. */
	public static void home(ServerLevel level, Kind kind, Trip t, long now, DoubleSupplier roll) {
		List<Person> back = new ArrayList<>();
		int lost = 0;
		for (Away a : t.away) {
			if (roll.getAsDouble() < kind.lost()) {
				lost++;
				continue;
			}
			Person p = kind.home().spawn(level, kind.role(), a.look(), BlockPos.containing(out(kind, t)));
			if (p == null) continue;
			p.setHealth(Math.max(1, a.health()));
			t.returning.add(p.getUUID());
			back.add(p);
		}
		t.away.clear();
		t.back = 0;
		t.rest = now + kind.restTicks();
		kind.home(level, t, back, lost, now);
	}
}
