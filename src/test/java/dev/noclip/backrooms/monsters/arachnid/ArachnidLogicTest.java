package dev.noclip.backrooms.monsters.arachnid;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Unit tests for Level 8 General Arachnids (Swarm detach rules & Glyph Scorpion regeneration/water rules). */
class ArachnidLogicTest {
	@Test
	void swarmDetachesOnRunWaterOrCrouchBrush() {
		assertFalse(CaveArachnidSwarm.shouldDetach(1.2, false, 5));
		assertTrue(CaveArachnidSwarm.shouldDetach(CaveArachnidSwarm.RUN_OFF_DIST + 0.1, false, 0));
		assertTrue(CaveArachnidSwarm.shouldDetach(0.0, true, 0));
		assertTrue(CaveArachnidSwarm.shouldDetach(0.0, false, CaveArachnidSwarm.BRUSH_TICKS));
	}

	@Test
	void scorpionRegeneratesOnlyWhenHurtDryAndUnpaused() {
		assertTrue(GlyphScorpion.canRegenerate(true, 40.0F, 115.0F, false, 0));
		assertFalse(GlyphScorpion.canRegenerate(false, 40.0F, 115.0F, false, 0));
		assertFalse(GlyphScorpion.canRegenerate(true, 115.0F, 115.0F, false, 0));
		assertFalse(GlyphScorpion.canRegenerate(true, 40.0F, 115.0F, true, 0));
		assertFalse(GlyphScorpion.canRegenerate(true, 40.0F, 115.0F, false, 15));
	}

	@Test
	void scorpionAbortsChaseWhenPreyEntersWater() {
		assertTrue(GlyphScorpion.shouldAbortForWater(true));
		assertFalse(GlyphScorpion.shouldAbortForWater(false));
	}
}
