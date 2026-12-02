package dev.noclip.backrooms.level6;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Unit tests for Level 6 Batch B02 (Decision 2A darkness, open-flame snuffing, and radio static). */
class Level6DarknessTest {
	@BeforeAll
	static void bootstrapRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void openFlameItemsAreDetectedForInstantSnuffing() {
		assertTrue(Level6Events.isOpenFlame(Items.TORCH));
		assertTrue(Level6Events.isOpenFlame(Items.SOUL_TORCH));
		assertTrue(Level6Events.isOpenFlame(Items.REDSTONE_TORCH));
		assertTrue(Level6Events.isOpenFlame(Items.LANTERN));
		assertTrue(Level6Events.isOpenFlame(Items.SOUL_LANTERN));
		assertTrue(Level6Events.isOpenFlame(Items.CAMPFIRE));
		assertTrue(Level6Events.isOpenFlame(Items.SOUL_CAMPFIRE));
		assertTrue(Level6Events.isOpenFlame(Items.FLINT_AND_STEEL));
		assertTrue(Level6Events.isOpenFlame(Items.FIRE_CHARGE));

		assertFalse(Level6Events.isOpenFlame(ItemStack.EMPTY));
		assertFalse(Level6Events.isOpenFlame(Items.STONE));
		assertFalse(Level6Events.isOpenFlame(Items.APPLE));
	}

	@Test
	void flashlightCompressionConstantsMatchDecision2A() {
		assertEquals(2.0, Level6Events.UNDERGROUND_FLASHLIGHT_RANGE, 1e-6);
		assertEquals(2.8, Level6Events.UNDERGROUND_INFINITE_RANGE, 1e-6);
		assertTrue(Level6Events.UPPER_TUNDRA_FLASHLIGHT_RANGE > Level6Events.UNDERGROUND_FLASHLIGHT_RANGE);
		assertTrue(Level6Events.UPPER_TUNDRA_INFINITE_RANGE > Level6Events.UNDERGROUND_INFINITE_RANGE);
	}

	@Test
	void radioStaticScramblesBroadcastText() {
		String original = "Squad 4, do you copy? Regroup at the stairwell.";
		String scrambled = Level6Events.scrambleRadioText(original);
		assertNotEquals(original, scrambled);
		assertTrue(scrambled.contains("[zzz]"));
		assertTrue(scrambled.contains("[kshhh]"));
		assertTrue(scrambled.contains("░") || scrambled.contains("—"));

		assertFalse(Level6Events.scrambleRadioText("").isBlank());
	}

	@Test
	void accidentalTripToLevel6p1RejectsSneakingAndIntentionalRetries() {
		// Sneaking carefully over wires never trips
		assertFalse(Level6Events.shouldAccidentalTrip(true, 0.08, false, 0));
		// Standing still / inching slowly never trips
		assertFalse(Level6Events.shouldAccidentalTrip(false, 0.002, false, 0));
		// Deliberately repeating on the same wire cluster fails (wiki: intentional tripping does not work)
		assertFalse(Level6Events.shouldAccidentalTrip(false, 0.09, true, 0));
		// Unwary walking/sprinting over fresh tangled wires trips within probability threshold
		assertTrue(Level6Events.shouldAccidentalTrip(false, 0.06, false, 10));
		assertFalse(Level6Events.shouldAccidentalTrip(false, 0.06, false, 80));
	}

	@Test
	void upperTundraBlizzardCycleAndShelterRulesWork() {
		assertFalse(Level6Events.isBlizzardActive(0L), "Fresh world entry should start calm");
		assertTrue(Level6Events.isBlizzardActive(1200L), "Blizzard should trigger during its 30s window");
		assertFalse(Level6Events.isBlizzardActive(2000L), "Blizzard should subside after its window");

		assertTrue(Level6Events.isShelteredFromBlizzard(true, false));
		assertTrue(Level6Events.isShelteredFromBlizzard(false, true), "Tarp tent must shelter from blizzard");
		assertFalse(Level6Events.isShelteredFromBlizzard(false, false));

		assertEquals(2, Level6Events.nextHypothermiaExposure(0, true, false));
		assertEquals(0, Level6Events.nextHypothermiaExposure(2, true, true));
		assertEquals(9, Level6Events.nextHypothermiaExposure(10, false, false));
	}

	@Test
	void looseCatwalkGrateHoldsWhenSneakingAndCollapsesWhenSprinting() {
		assertFalse(Level6Events.shouldLooseGrateCollapse(true, 0.08));
		assertFalse(Level6Events.shouldLooseGrateCollapse(false, 0.01));
		assertTrue(Level6Events.shouldLooseGrateCollapse(false, 0.04));
	}
}
