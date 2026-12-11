package dev.noclip.backrooms.core.people;

import dev.noclip.backrooms.core.ServerState;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/**
 * A settlement's empty places filled (moved here from level8 for Level 9, docs/5-樓層/016-Level9-黑暗郊區.md 四.8, B10):
 * everyone at once the first time, then, some while after someone is gone (dead, lost on a trip), a newcomer walking in.
 */
public final class Newcomers {
	/** A missing person's place is filled this long after it was found empty: ten minutes. */
	public static final int REPLACE_TICKS = 10 * 60 * 20;
	/** Per level (the level itself: a rebuilt level starts over): when each missing place (settlement:role#index) was first found empty. */
	private static final Map<ServerLevel, Map<String, Long>> MISSING = ServerState.track(new WeakHashMap<>());

	/** One settlement as the filling sees it. */
	public interface Place {
		/** Unique on its level. */
		String name();

		/** Role and look, in the order filled. */
		List<String[]> roster();

		/** Its ground is loaded, people and all (a half-loaded place would look empty). */
		boolean loaded(ServerLevel level);

		List<Person> people(ServerLevel level);

		boolean is(Person person, String role);

		/** Of a role, how many are out (on a trip, guiding someone): they still hold their place. */
		long away(ServerLevel level, String role);

		/** Where someone starts the first time. */
		BlockPos spot(ServerLevel level, String role, int index);

		/** Where a newcomer walks in from. */
		BlockPos entry(ServerLevel level);

		@Nullable Person spawn(ServerLevel level, String role, String look, BlockPos at);
	}

	private Newcomers() {
	}

	public static void fill(ServerLevel level, Place s) {
		if (!s.loaded(level)) return;
		List<Person> here = s.people(level);
		Map<String, Long> missing = MISSING.computeIfAbsent(level, k -> new HashMap<>());
		boolean first = here.isEmpty() && missing.keySet().stream().noneMatch(k -> k.startsWith(s.name() + ":"))
				&& s.roster().stream().allMatch(r -> s.away(level, r[0]) == 0);
		Map<String, Integer> seen = new HashMap<>();
		for (String[] r : s.roster()) {
			String role = r[0];
			int index = seen.merge(role, 1, Integer::sum) - 1;
			String place = s.name() + ":" + role + "#" + index;
			long count = here.stream().filter(p -> s.is(p, role)).count() + s.away(level, role);
			if (count > index) {
				missing.remove(place);
				continue;
			}
			long since = missing.computeIfAbsent(place, k -> level.getGameTime());
			if (first) s.spawn(level, role, r[1], s.spot(level, role, index));
			else if (level.getGameTime() - since >= REPLACE_TICKS) {
				s.spawn(level, role, r[1], s.entry(level));
				missing.remove(place);
			}
		}
	}

	/** Tests: as if every empty place had been empty long enough. */
	public static void hurry(ServerLevel level) {
		MISSING.getOrDefault(level, Map.of()).replaceAll((place, since) -> since - REPLACE_TICKS);
	}
}
