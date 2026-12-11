package dev.noclip.backrooms.core.sickness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.noclip.backrooms.core.sickness.Sickness.Case;
import org.junit.jupiter.api.Test;

/** A disease's course: stage to stage on time, past the last is its end, an untreated last stage never ends. */
class SicknessTest {
	private static final long D = Sickness.DAY;

	@Test
	void stagesFollowOnTime() {
		long[] mandela = {D, D, 12_000};
		Case c = new Case(0, 0);
		c = Sickness.advance(c, mandela, D - 20);
		assertEquals(new Case(0, D - 20), c);
		c = Sickness.advance(c, mandela, 40);
		assertEquals(new Case(1, 20), c, "the itch turns to tiredness after a day");
		c = Sickness.advance(c, mandela, D);
		assertEquals(2, c.stage(), "then the false recovery");
		assertNull(Sickness.advance(c, mandela, 12_000), "ten minutes later it ends");
	}

	@Test
	void aBigStepCanCrossStages() {
		assertEquals(new Case(2, 5), Sickness.advance(new Case(0, 0), new long[] {10, 10, 100}, 25));
	}

	@Test
	void untreatedLastStageLasts() {
		long[] hydrolysis = {D, D, D, Long.MAX_VALUE};
		Case c = Sickness.advance(new Case(0, 0), hydrolysis, 3 * D + 5);
		assertEquals(new Case(3, 5), c);
		assertEquals(3, Sickness.advance(c, hydrolysis, 100 * D).stage());
	}
}
