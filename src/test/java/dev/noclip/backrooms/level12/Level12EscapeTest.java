package dev.noclip.backrooms.level12;

import static dev.noclip.backrooms.level12.Level12Escape.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level12.Level12Escape.Phase;
import dev.noclip.backrooms.level12.Level12Escape.Step;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The way out of Level 12 (docs/5-樓層/019-Level12-矩陣.md 四.3), the pure part. */
final class Level12EscapeTest {
	@Test
	void theStepsInOrderGetYouBackToTheRoom() {
		Phase p = next(Phase.START, Step.SAT_ENOUGH);
		assertEquals(Phase.SAT, p);
		p = next(p, Step.ROOM_DOOR);
		assertEquals(Phase.TRIED, p);
		assertEquals(Phase.TRIED, next(p, Step.ROOM_DOOR), "trying the locked door again loses nothing");
		assertEquals(Phase.TRIED, next(p, Step.SAT_ENOUGH), "nor does sitting again");
		assertEquals(Phase.RETURNED, next(p, Step.OUTER_DOOR));
	}

	@Test
	void outOfOrderStartsOver() {
		assertEquals(Phase.START, next(Phase.START, Step.ROOM_DOOR), "the door before the chair");
		assertEquals(Phase.START, next(Phase.START, Step.OUTER_DOOR));
		assertEquals(Phase.START, next(Phase.SAT, Step.OUTER_DOOR), "the other door before trying this one");
		assertEquals(Phase.START, next(Phase.RETURNED, Step.OUTER_DOOR), "going round twice");
	}

	@Test
	void theWaitThenThreeTimesInFour() {
		assertFalse(opens(WAIT - 1, 0.0), "not before the wait is over");
		assertTrue(opens(WAIT, 0.0));
		assertTrue(opens(WAIT, OPENS - 1e-9));
		assertFalse(opens(WAIT, OPENS), "a quarter of the time it stays shut");
		assertEquals(Phase.RETURNED, afterLocked(Phase.RETURNED, WAIT - 1), "trying early keeps the wait");
		assertEquals(Phase.START, afterLocked(Phase.RETURNED, WAIT), "shut after the wait: all over again");
		assertEquals(Phase.TRIED, afterLocked(Phase.SAT, 0));
	}

	@Test
	void onlyOpenLevelsAreDrawnAndEachCanBe() {
		Set<String> open = Set.of("0", "1", "4", "10", "11", "13");
		Set<String> seen = new HashSet<>();
		for (int i = 0; i < 100; i++) seen.add(destination(open, i / 100.0));
		assertEquals(Set.of("1", "4", "10", "13"), seen);
		assertNull(destination(Set.of("0", "11"), 0.5), "none of 原文's destinations open: the door stays shut");
		assertEquals(90 * 20, SIT);
		assertEquals(5 * 60 * 20, WAIT);
	}
}
