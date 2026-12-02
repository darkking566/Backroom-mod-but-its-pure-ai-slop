package dev.noclip.backrooms.level6;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Unit tests for Level 6 Batch B13 (The Imitators 4-state psychological AI, flash repel, and region cap). */
class Level6ImitatorTest {
	@Test
	void fourStatePsychologicalAiTransitionsProperly() {
		// Distant lurker stays lurking
		assertEquals(Imitator.STATE_LURK, Imitator.Logic.nextState(Imitator.STATE_LURK, 30.0, false, 0, false));
		// Within 14..24 blocks out of sight -> LURE with mimicked voice
		assertEquals(Imitator.STATE_LURE, Imitator.Logic.nextState(Imitator.STATE_LURK, 18.0, false, 0, false));
		// Direct line of sight at 18 blocks does not lure; stays lurk/silent
		assertEquals(Imitator.STATE_LURK, Imitator.Logic.nextState(Imitator.STATE_LURK, 18.0, true, 0, false));
		// Lured player walks within 3.5 blocks -> AMBUSH!
		assertEquals(Imitator.STATE_AMBUSH, Imitator.Logic.nextState(Imitator.STATE_LURE, 3.2, true, 0, false));
		// Escaping beyond 14 blocks breaks ambush back to LURK
		assertEquals(Imitator.STATE_LURK, Imitator.Logic.nextState(Imitator.STATE_AMBUSH, 15.0, false, 0, false));
		// Quietest Room switch alert forces AMBUSH convergence
		assertEquals(Imitator.STATE_AMBUSH, Imitator.Logic.nextState(Imitator.STATE_LURK, 22.0, false, 0, true));
		// Polaroid camera flash forces FLEE regardless of ambush/alert
		assertEquals(Imitator.STATE_FLEE, Imitator.Logic.nextState(Imitator.STATE_AMBUSH, 2.5, true, 120, true));
	}

	@Test
	void polaroidFlashConeRepelsOnlyForwardTargetsInRange() {
		// Directly ahead at 10 blocks -> repelled
		assertTrue(Imitator.Logic.isInFlashCone(0, 0, 10, 0, 0, 1));
		// Behind the camera -> not repelled
		assertFalse(Imitator.Logic.isInFlashCone(0, 0, -6, 0, 0, 1));
		// Too far (> 16 blocks) -> not repelled
		assertFalse(Imitator.Logic.isInFlashCone(0, 0, 18, 0, 0, 1));
	}

	@Test
	void regionCapEnforcesAtMostFourImitators() {
		assertTrue(Imitator.Logic.canSpawnInRegion(0));
		assertTrue(Imitator.Logic.canSpawnInRegion(3));
		assertFalse(Imitator.Logic.canSpawnInRegion(4));
		assertFalse(Imitator.Logic.canSpawnInRegion(5));
	}

	@Test
	void multiplayerLureUsesRealTeammateName() {
		String line = Imitator.Logic.formatMultiplayerLure("Alex", 0);
		assertTrue(line.contains("Alex"));
	}

	@Test
	void paranoidSurvivorAggrosOnLightOrRushAndCalmsOnDarkCrouchGift() {
		assertTrue(ParanoidSurvivor.Logic.isHostileApproach(true, 2.0, true), "Shining flashlight up close provokes panic");
		assertTrue(ParanoidSurvivor.Logic.isHostileApproach(false, 2.0, false), "Rushing upright up close provokes panic");
		assertFalse(ParanoidSurvivor.Logic.isHostileApproach(false, 2.0, true), "Crouching in the dark stays calm");
		assertFalse(ParanoidSurvivor.Logic.isHostileApproach(true, 5.0, false), "Far away does not provoke");

		assertTrue(ParanoidSurvivor.Logic.canAcceptCalmGift(false, true, true));
		assertFalse(ParanoidSurvivor.Logic.canAcceptCalmGift(true, true, true));
		assertFalse(ParanoidSurvivor.Logic.canAcceptCalmGift(false, false, true));
		assertFalse(ParanoidSurvivor.Logic.canAcceptCalmGift(false, true, false));
	}

	@Test
	void microEventsMicrosleepAndInvisiblePersonThresholdsWork() {
		assertFalse(Level6MicroEvents.shouldTriggerMicrosleep(80.0F, 60));
		assertTrue(Level6MicroEvents.shouldTriggerMicrosleep(40.0F, 10));
		assertTrue(Level6MicroEvents.shouldTriggerMicrosleep(90.0F, 260));

		assertTrue(Level6MicroEvents.shouldTriggerInvisiblePerson(30.0F, Level6Layout.Tier.MIDDLE));
		assertTrue(Level6MicroEvents.shouldTriggerInvisiblePerson(20.0F, Level6Layout.Tier.LOWER));
		assertFalse(Level6MicroEvents.shouldTriggerInvisiblePerson(30.0F, Level6Layout.Tier.UPPER));
		assertFalse(Level6MicroEvents.shouldTriggerInvisiblePerson(50.0F, Level6Layout.Tier.MIDDLE));
	}
}
