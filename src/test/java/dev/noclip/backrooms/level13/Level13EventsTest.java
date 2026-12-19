package dev.noclip.backrooms.level13;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level13.Level13Events.Landmark;
import dev.noclip.backrooms.level13.Level13Events.MicroEvent;
import dev.noclip.backrooms.level13.Level13Plan.Band;
import dev.noclip.backrooms.level13.Level13Plan.Damage;
import dev.noclip.backrooms.level13.Level13Plan.RoomTheme;
import dev.noclip.backrooms.level13.Level13Plan.Zone;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * Pure JUnit checks for Level 13 B10 photography landmarks and micro-event selection rules.
 */
final class Level13EventsTest {
	@Test
	void sixUniqueLandmarksMatchCleanlyWhenAimedAndIgnoreOutOfRange() {
		assertEquals(6, Level13Events.LANDMARKS.size());
		Set<String> ids = new HashSet<>();
		for (Landmark lm : Level13Events.LANDMARKS) {
			assertTrue(ids.add(lm.id()), "duplicate landmark " + lm.id());
			assertTrue(lm.value() >= 100, "landmark value too low: " + lm.id());

			Vec3 eye = lm.pos().add(-3.0, 0.0, -3.0);
			Vec3 look = lm.pos().subtract(eye).normalize();
			Landmark hit = Level13Events.matchLandmark(eye, look);
			assertNotNull(hit, "expected hit for " + lm.id());
			assertEquals(lm.id(), hit.id());

			assertNull(Level13Events.matchLandmark(eye, look.scale(-1.0)), "looking away must not match");
			assertNull(Level13Events.matchLandmark(lm.pos().add(0.0, 0.0, -25.0), new Vec3(0.0, 0.0, 1.0)),
					"beyond 18 blocks must not match");
		}
	}

	@Test
	void tenMicroEventsAllExistAndContextualPickerResponds() {
		assertEquals(10, MicroEvent.values().length);
		assertEquals(MicroEvent.YELLOW_WALL_STATIC, Level13Events.pickMicroEvent(
				Band.HIGH, 2, Zone.CORRIDOR, RoomTheme.VACANT, Damage.INTACT, false, true, false, false, 0.0, 0L));
		assertEquals(MicroEvent.TV_RERUN_REPEAT, Level13Events.pickMicroEvent(
				Band.HIGH, 2, Zone.WEST_APT, RoomTheme.RESIDENT, Damage.INTACT, false, false, true, false, 20.0, 0L));
		assertEquals(MicroEvent.STAIRS_ABOVE_290F, Level13Events.pickMicroEvent(
				Band.HIGH, Level13Plan.STORIES - 1, Zone.STAIRWELL, RoomTheme.VACANT, Damage.INTACT, false, false, false, false, 0.0, 1L));
		assertEquals(MicroEvent.ELEVATOR_EMPTY_CHIME, Level13Events.pickMicroEvent(
				Band.HIGH, 2, Zone.ELEVATOR, RoomTheme.VACANT, Damage.INTACT, false, false, false, false, 0.0, 1L));
		assertEquals(MicroEvent.DIM_GREEN_FLICKER, Level13Events.pickMicroEvent(
				Band.MID, 4, Zone.CORRIDOR, RoomTheme.DIM_GREEN, Damage.INTACT, true, false, false, false, 0.0, 1L));
		assertEquals(MicroEvent.DISASTER_GROAN, Level13Events.pickMicroEvent(
				Band.MID, 4, Zone.CORRIDOR, RoomTheme.VACANT, Damage.DAMAGED, false, false, false, false, 0.0, 1L));
		assertEquals(MicroEvent.OLD_ITEM_UNFAMILIAR, Level13Events.pickMicroEvent(
				Band.HIGH, 2, Zone.WEST_APT, RoomTheme.RESIDENT, Damage.INTACT, false, false, false, true, 60.0, 3L));
		assertEquals(MicroEvent.FRIDGE_COMPRESSOR, Level13Events.pickMicroEvent(
				Band.HIGH, 2, Zone.WEST_APT, RoomTheme.RESIDENT, Damage.INTACT, false, false, false, false, 10.0, 0L));
		assertEquals(MicroEvent.VACANT_VANISHED_NOTE, Level13Events.pickMicroEvent(
				Band.HIGH, 2, Zone.WEST_APT, RoomTheme.VACANT, Damage.INTACT, false, false, false, false, 10.0, 1L));
		assertEquals(MicroEvent.KNOCK_BEHIND_WALL, Level13Events.pickMicroEvent(
				Band.HIGH, 2, Zone.CORRIDOR, RoomTheme.VACANT, Damage.INTACT, false, false, false, false, 10.0, 0L));
	}
}
