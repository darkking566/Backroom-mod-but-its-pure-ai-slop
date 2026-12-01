package dev.noclip.backrooms.headquarters;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The codex's walls (the user, 2026-12-01): M.E.G. holds Levels 0 to 20, each next organisation the next twenty. */
class CodexTest {
	@Test
	void wallsCoverTheLevelsInTwenties() {
		assertArrayEquals(new int[] {0, 20}, Codex.rangeAt(0));
		assertArrayEquals(new int[] {21, 40}, Codex.rangeAt(1));
		assertArrayEquals(new int[] {41, 60}, Codex.rangeAt(2));
		// No gaps and no overlaps between one wall and the next.
		for (int k = 0; k < 14; k++) assertEquals(Codex.rangeAt(k)[1] + 1, Codex.rangeAt(k + 1)[0]);
	}

	@Test
	void levelsAreOrderedByTheirNumber() {
		assertEquals(0.1, Codex.number("0.1"));
		assertEquals(1.01, Codex.number("1.01"));
		assertTrue(Codex.number("2") < Codex.number("10"));
		assertEquals(Double.MAX_VALUE, Codex.number("√2"));
	}

	@Test
	void aWallSlotsRowByRow() {
		ZonePlan.CodexWall wall = new ZonePlan.CodexWall(-39, 66, 14, net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.EAST, 9, 3);
		assertEquals(27, wall.slots());
		assertEquals(new net.minecraft.core.BlockPos(-39, 66, 14), wall.slot(0));
		assertEquals(new net.minecraft.core.BlockPos(-31, 66, 14), wall.slot(8));
		assertEquals(new net.minecraft.core.BlockPos(-39, 67, 14), wall.slot(9));
	}
}
