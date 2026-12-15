package dev.noclip.backrooms.monsters.lightguide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Unit tests for Entity 35 (Light Guide) cooperation geometry and Object 69 (Xenon Marble) hatching rules. */
class LightGuideLogicTest {
	@Test
	void marbleHatchesAfterAirExposureAndPausesInWaterOrWhenSealed() {
		int sec = 0;
		for (int i = 0; i < XenonMarbleHatching.WARN_SECONDS; i++) {
			sec = XenonMarbleHatching.advanceAirSeconds(sec, false, false);
		}
		assertEquals(XenonMarbleHatching.WARN_SECONDS, sec);
		assertTrue(XenonMarbleHatching.shouldWarn(sec - 1, sec));
		assertFalse(XenonMarbleHatching.shouldHatch(sec));

		// Underwater pauses countdown cleanly
		int paused = XenonMarbleHatching.advanceAirSeconds(sec, true, false);
		assertEquals(sec, paused);

		// Sealed vial never ticks
		int sealed = XenonMarbleHatching.advanceAirSeconds(sec, false, true);
		assertEquals(sec, sealed);

		while (sec < XenonMarbleHatching.HATCH_SECONDS) {
			sec = XenonMarbleHatching.advanceAirSeconds(sec, false, false);
		}
		assertTrue(XenonMarbleHatching.shouldHatch(sec));
	}

	@Test
	void multipleGuidesSeparateIntoCooperationFormation() {
		assertEquals(Vec3.ZERO, LightGuide.cooperationOffset(0, 1, 1.0F));
		assertEquals(Vec3.ZERO, LightGuide.cooperationOffset(0, 3, 1.0F));
		Vec3 wingA = LightGuide.cooperationOffset(1, 3, 1.0F);
		Vec3 wingB = LightGuide.cooperationOffset(2, 3, 1.0F);
		assertTrue(wingA.distanceTo(wingB) > 2.0, "helpers should spread on opposite sides instead of stacking");
	}
}
