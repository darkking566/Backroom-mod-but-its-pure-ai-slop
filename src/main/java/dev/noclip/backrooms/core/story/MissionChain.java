package dev.noclip.backrooms.core.story;

import dev.noclip.backrooms.core.story.Missions.ObjType;
import dev.noclip.backrooms.core.story.Missions.ObjectiveSpec;
import java.util.List;

/**
 * M.E.G.'s assignments, one after another (the user, 2026-11-29): the team is given them in order and cannot choose,
 * turn one down or skip one; they come because M.E.G. sends them. Each has a name, one level, fixed objectives and the
 * commander's words when the team brings it home (shown over his head and in the chat, no cutscene). One or two per
 * level for now (Level 0, 0.1, 1, 2, 3, 4); more come once the main levels are finished.
 */
public final class MissionChain {
	/**
	 * One assignment. {@code xp} is what each member of the team gets for it: the commander pays in experience only, money
	 * comes from selling what the team brings back (the user, 2026-11-29). {@code lines} is how many debrief lines the
	 * commander says on the team's return
	 * (language keys {@link #lineKey(int)}).
	 */
	public record Step(String id, String level, long xp, int lines, List<ObjectiveSpec> objectives) {
		public String nameKey() {
			return "mission.noclip_backrooms.chain." + id;
		}

		public String lineKey(int i) {
			return "mission.noclip_backrooms.chain." + id + ".debrief." + i;
		}
	}

	private static ObjectiveSpec photo(String kind, String target) {
		return new ObjectiveSpec(kind, target, ObjType.PHOTO, 1, 0, true, false);
	}

	private static ObjectiveSpec reach(String level) {
		return new ObjectiveSpec("reach_" + level.replace('.', 'p'), level, ObjType.REACH, 1, 0, false, false);
	}

	public static final List<Step> STEPS = List.of(
			new Step("seek_truth", "0", 40, 3, List.of(
					photo("photo_flicker", "flickering_light"),
					photo("photo_manila", "manila_room"),
					// The notes are Level 0's own blocks (they cannot be carried out); reading one counts.
					new ObjectiveSpec("read_note_l0", "note_l0", ObjType.INTERACT, 1, 0, false, false))),
			new Step("echoes", "0", 50, 3, List.of(
					new ObjectiveSpec("repair_fuse_l0", "fuse_box", ObjType.INTERACT, 1, 0, false, false),
					photo("photo_red_room", "red_room_altar"),
					// Level 0 has next to no monsters, so not "any creature": the chasm, which every Stage has.
					photo("photo_chasm", "chasm_rift"))),
			new Step("white_hatch", "0.1", 60, 3, List.of(
					reach("0.1"),
					new ObjectiveSpec("read_notes_l0p1", "notes_l0p1", ObjType.INTERACT, 1, 0, false, false))),
			new Step("someone_lived_here", "1", 70, 3, List.of(
					reach("1"),
					photo("photo_eyed_crate", "eyed_crate"),
					new ObjectiveSpec("collect_almond_l1", "almond_l1", ObjType.COLLECT, 2, 0, false, false))),
			new Step("dogs_smell_fear", "1", 80, 3, List.of(
					new ObjectiveSpec("kill_hounds", "hound", ObjType.KILL, 3, 0, false, false))),
			new Step("pipe_dreams", "2", 90, 3, List.of(
					reach("2"),
					new ObjectiveSpec("inspect_valves_l2", "valve_l2", ObjType.INTERACT, 3, 0, false, false),
					photo("photo_hot_zone", "hot_zone"))),
			new Step("not_him", "2", 100, 3, List.of(
					new ObjectiveSpec("kill_skin_stealers", "skin_stealer", ObjType.KILL, 2, 0, false, false))),
			new Step("power_station", "3", 110, 3, List.of(
					reach("3"),
					new ObjectiveSpec("restart_gen_l3", "generator_l3", ObjType.INTERACT, 2, 0, false, false),
					photo("photo_electrical_l3", "electrical_hazard"))),
			new Step("statue_shelter", "3", 120, 3, List.of(
					new ObjectiveSpec("rub_pedestal_l3", "pedestal_l3", ObjType.INTERACT, 1, 0, false, false),
					new ObjectiveSpec("flip_switchgear_l3", "switchgear_l3", ObjType.INTERACT, 3, 0, false, false))),
			new Step("someone_at_the_window", "4", 140, 4, List.of(
					reach("4"),
					new ObjectiveSpec("seal_windows_l4", "seal_window_l4", ObjType.INTERACT, 2, 0, false, true),
					photo("photo_trap_window", "trap_window"))));

	private MissionChain() {
	}

	/**
	 * What M.E.G. has put behind the glass of B1's containment cells once the team has finished this many assignments
	 * (frontrooms.Containment): a smiler after Level 1's first job, a hound after the hunt, a duller after Level 4.
	 */
	public static List<String> specimens(int done) {
		java.util.ArrayList<String> list = new java.util.ArrayList<>();
		if (done >= 4) list.add("smiler");
		if (done >= 5) list.add("hound");
		if (done >= 10) list.add("duller");
		return list;
	}

	public static Step step(int index) {
		return index >= 0 && index < STEPS.size() ? STEPS.get(index) : null;
	}
}
