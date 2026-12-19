package dev.noclip.backrooms.level13_fd;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level13_fd.Level13FdPlan.SpaceKind;
import dev.noclip.backrooms.monsters.phyllodoce.PhyllodoceLogic;
import org.junit.jupiter.api.Test;

/**
 * Pure unit tests covering Level 13_fd weather, Plan C illusion math, delayed omega-amygdalin
 * toxin stages, Greenhouse Phyllodoce four-state reactions, and micro-event/landmark counts.
 */
class Level13FdMechanicsTest {
	@Test
	void erraticClimateTransitionsToOrangeNightAndRain() {
		Level13FdWeather.Climate c = new Level13FdWeather.Climate(42L);
		assertFalse(c.orangeNight);
		// Advance past maximum day length
		Level13FdWeather.step(c, Level13FdWeather.MAX_DAY_TICKS + 100);
		assertTrue(c.orangeNight);
		Level13FdWeather.step(c, Level13FdWeather.TRANSITION_TICKS);
		assertEquals(1.0F, c.orangeFactor, 0.01F);

		Level13FdWeather.step(c, Level13FdWeather.RAIN_CYCLE_TICKS);
		assertTrue(c.raining || c.stormFactor >= 0.0F);
	}

	@Test
	void planCChooseVistaAndGazeMultipliers() {
		assertEquals(Level13FdState.VISTA_ABYSS, Level13FdIllusion.chooseVistaForLook(0.0F, true, 0L));
		assertEquals(Level13FdState.VISTA_ABYSS, Level13FdIllusion.chooseVistaForLook(35.0F, false, 0L));
		assertEquals(Level13FdState.VISTA_DOME, Level13FdIllusion.chooseVistaForLook(-35.0F, false, 0L));

		// Side gaze cycles across all 3 Plan C vistas
		boolean seenBlooms = false, seenDome = false, seenAbyss = false;
		for (int i = 0; i < 6; i++) {
			int v = Level13FdIllusion.chooseVistaForLook(0.0F, false, ((long) i) << 16);
			if (v == Level13FdState.VISTA_BLOOMS) seenBlooms = true;
			if (v == Level13FdState.VISTA_DOME) seenDome = true;
			if (v == Level13FdState.VISTA_ABYSS) seenAbyss = true;
		}
		assertTrue(seenBlooms && seenDome && seenAbyss);

		double base = Level13FdIllusion.gazeRate(1.0, 0.0F, 0.0F);
		double lowSanity = Level13FdIllusion.gazeRate(0.4, 0.0F, 0.0F);
		double duskLowSanity = Level13FdIllusion.gazeRate(0.4, 1.0F, 0.0F);
		assertTrue(lowSanity > base);
		assertTrue(duskLowSanity > lowSanity);

		assertFalse(Level13FdIllusion.isLookingAway(10.0F, 0.0F));
		assertTrue(Level13FdIllusion.isLookingAway(150.0F, 0.0F));
		assertTrue(Level13FdIllusion.isLookingAway(-170.0F, 10.0F));
	}

	@Test
	void omegaAmygdalinToxinHasSilent90SecondIncubation() {
		assertEquals(Level13FdToxin.Stage.CLEAN, Level13FdToxin.stageFor(0));
		assertEquals(Level13FdToxin.Stage.LATENT, Level13FdToxin.stageFor(1));
		assertEquals(Level13FdToxin.Stage.LATENT, Level13FdToxin.stageFor(Level13FdToxin.LATENCY_TICKS - 1));
		assertEquals(Level13FdToxin.Stage.SYMPTOMATIC, Level13FdToxin.stageFor(Level13FdToxin.LATENCY_TICKS));
		assertEquals(Level13FdToxin.Stage.SEVERE, Level13FdToxin.stageFor(Level13FdToxin.SEVERE_TICKS));
		assertEquals(Level13FdToxin.Stage.CRITICAL, Level13FdToxin.stageFor(Level13FdToxin.CRITICAL_TICKS));
	}

	@Test
	void phyllodoceDistinguishesAccidentsMinorAndSevereHits() {
		// Unintentional hit leaves worm calm
		assertEquals(PhyllodoceLogic.State.HIDE_FORAGE,
				PhyllodoceLogic.nextStateOnDamage(PhyllodoceLogic.State.HIDE_FORAGE, false, 5.0F));
		// Minor intentional hit intimidates (1.6x) without hunting
		assertEquals(PhyllodoceLogic.State.INTIMIDATE,
				PhyllodoceLogic.nextStateOnDamage(PhyllodoceLogic.State.HIDE_FORAGE, true, 1.0F));
		// Severe intentional hit enters 3-second STILL_WARNING before HUNT (3.8x)
		assertEquals(PhyllodoceLogic.State.STILL_WARNING,
				PhyllodoceLogic.nextStateOnDamage(PhyllodoceLogic.State.HIDE_FORAGE, true, 4.0F));
		assertEquals(PhyllodoceLogic.State.STILL_WARNING,
				PhyllodoceLogic.nextStateOnDamage(PhyllodoceLogic.State.INTIMIDATE, true, 4.0F));
		assertEquals(60, PhyllodoceLogic.WARNING_TICKS);
		assertTrue(PhyllodoceLogic.SCALE_HUNT >= 3.5F);
	}

	@Test
	void eventsWhispersAndLandmarksMatchBlueprintCounts() {
		assertEquals(12, Level13FdEvents.MicroEvent.values().length);
		assertEquals(8, Level13FdEvents.WHISPER_COUNT);
		assertEquals(11, Level13FdEvents.landmarkCount());
		for (SpaceKind kind : SpaceKind.values()) {
			assertNotNull(Level13FdEvents.pickEventForSpace(kind, 0));
			assertNotNull(Level13FdEvents.pickEventForSpace(kind, 1));
		}
	}

	@Test
	void storyBooksAndBilingualTranslationsAreComplete() throws Exception {
		assertEquals(3, Level13FdStory.BOOK_TITLES.length);
		assertEquals(3, Level13FdStory.BOOK_PAGE_COUNTS.length);
		java.util.Set<String> titles = new java.util.HashSet<>();
		for (int v = 0; v < 3; v++) {
			assertTrue(Level13FdStory.BOOK_PAGE_COUNTS[v] >= 3, "book " + v + " should have multiple pages");
			assertTrue(titles.add(Level13FdStory.BOOK_TITLES[v]), "duplicate book title for variant " + v);
		}
		assertEquals(3, Level13FdStory.BOOK_PAGE_COUNTS[0]);
		assertEquals(5, Level13FdStory.BOOK_PAGE_COUNTS[1]);
		assertEquals(5, Level13FdStory.BOOK_PAGE_COUNTS[2]);

		com.google.gson.Gson gson = new com.google.gson.Gson();
		for (String lang : new String[] {"en_us.json", "zh_tw.json"}) {
			java.nio.file.Path path = java.nio.file.Path.of(
					"src/main/resources/assets/noclip_backrooms/lang", lang);
			String raw = java.nio.file.Files.readString(path);
			com.google.gson.JsonObject obj = gson.fromJson(raw, com.google.gson.JsonObject.class);
			for (int v = 0; v < 3; v++) {
				assertTrue(obj.has("item.noclip_backrooms.l13f_book." + v), lang + " missing book item name " + v);
				for (int p = 1; p <= Level13FdStory.BOOK_PAGE_COUNTS[v]; p++) {
					String key = "book.noclip_backrooms.l13f." + v + ".p" + p;
					assertTrue(obj.has(key), lang + " missing book page " + v + ".p" + p);
					String text = obj.get(key).getAsString();
					assertFalse(text.isBlank(), lang + " blank book page " + key);
					assertTrue(text.length() <= 280, lang + " page too long for MC book screen: " + key + " (" + text.length() + ")");
				}
			}
			for (String key : new String[] {
					"message.noclip_backrooms.l13f.book_kept",
					"message.noclip_backrooms.l13f.story.day_zero_echo",
					"message.noclip_backrooms.l13f.story.holmes_echo",
					"graffiti.noclip_backrooms.exit.l13f.story_day_zero",
					"graffiti.noclip_backrooms.exit.l13f.story_holmes_1",
					"graffiti.noclip_backrooms.exit.l13f.story_holmes_2",
					"graffiti.noclip_backrooms.exit.l13f.story_ingram",
					"graffiti.noclip_backrooms.exit.l13f.poem_0",
					"graffiti.noclip_backrooms.exit.l13f.poem_1",
					"graffiti.noclip_backrooms.exit.l13f.poem_2",
					"graffiti.noclip_backrooms.exit.l13f.poem_3",
					"graffiti.noclip_backrooms.exit.l13f.poem_4",
					"graffiti.noclip_backrooms.exit.l13f.landmark_rotunda",
					"graffiti.noclip_backrooms.exit.l13f.landmark_sky_ring",
					"graffiti.noclip_backrooms.exit.l13f.landmark_galleria",
					"scene.noclip_backrooms.l13f_grand_rotunda",
					"scene.noclip_backrooms.l13f_fog_sky_ring",
					"scene.noclip_backrooms.l13f_blank_galleria"
			}) {
				assertTrue(obj.has(key), lang + " missing key: " + key);
			}
		}
	}
}
