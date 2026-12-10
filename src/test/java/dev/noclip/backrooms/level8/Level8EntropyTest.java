package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class Level8EntropyTest {
	@Test
	void flashlightStillShowsTwoOrThreeBlocks() {
		assertTrue(Level8Entropy.BEAM_RANGE >= 3 && Level8Entropy.BEAM_RANGE <= 8, "beam " + Level8Entropy.BEAM_RANGE);
		assertTrue(Level8Entropy.DRAIN == 3);
	}

	@Test
	void marksCrumbleOnlyAfterTwoMinutesUnwatched() {
		assertFalse(Level8Entropy.crumbled(1000, 1000 + Level8Entropy.DECAY_TICKS));
		assertTrue(Level8Entropy.crumbled(1000, 1001 + Level8Entropy.DECAY_TICKS));
	}

	@Test
	void theAvenueKeepsWhatIsPutOnIt() {
		int[] s = Level8Avenue.stops().get(3);
		assertTrue(Level8Entropy.onAvenue(new BlockPos(s[0] * Level8Caves.CELL + 16, s[1] * Level8Caves.CELL + 10, s[2] * Level8Caves.CELL + 16)));
		assertFalse(Level8Entropy.onAvenue(new BlockPos(5000, 100, 5000)));
	}
}
