package dev.noclip.backrooms.core.people;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.core.people.Needs.Want;
import org.junit.jupiter.api.Test;

class NeedsTest {
	@Test
	void theWorstNeedPastUrgentComesFirst() {
		assertEquals(Want.NONE, new Needs(69, 10, 69).urgent());
		assertEquals(Want.DRINK, new Needs(90, 80, 75).urgent());
		assertEquals(Want.EAT, new Needs(20, 80, 75).urgent());
		assertEquals(Want.SLEEP, new Needs(71, 72, 99).urgent());
		Needs cold = new Needs(71, 72, 80);
		cold.cold = 95;
		assertEquals(Want.WARM, cold.urgent());
		cold.satisfy(Want.WARM);
		assertEquals(0, cold.cold);
		assertEquals(Want.SLEEP, cold.urgent());
	}

	@Test
	void goingWithoutForTwoMinutesStarves() {
		Needs needs = new Needs(100, 0, 0);
		for (int i = 0; i < 2400; i++) needs.tick();
		assertFalse(needs.starving());
		needs.tick();
		assertTrue(needs.starving());
		needs.satisfy(Want.DRINK);
		needs.tick();
		assertFalse(needs.starving());
	}

	@Test
	void needsGrowAndSleepUndoesTiredness() {
		Needs needs = new Needs(0, 0, 0);
		for (int i = 0; i < 9600; i++) needs.tick();
		assertEquals(100, needs.thirst, 0.5);
		needs.satisfy(Want.DRINK);
		assertEquals(0, needs.thirst);
		Needs worn = new Needs(0, 0, 100);
		int ticks = 0;
		while (!worn.sleepTick()) ticks++;
		assertTrue(ticks > 500 && ticks < 700, "slept " + ticks);
	}
}
