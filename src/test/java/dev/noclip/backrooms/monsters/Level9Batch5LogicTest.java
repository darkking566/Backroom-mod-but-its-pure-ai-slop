package dev.noclip.backrooms.monsters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.noclip.backrooms.monsters.frankenspider.FrankenSpider;
import dev.noclip.backrooms.monsters.jackolantern.JackOLantern;
import dev.noclip.backrooms.monsters.jovial.Jovial;
import dev.noclip.backrooms.monsters.nightwood.NightwoodCritter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit tests for Batch 5 Level 9 entities (Nightwood Critter, Franken-Spider, Jack-O-Lantern, Jovial). */
class Level9Batch5LogicTest {

	@Test
	void blenderBoxRigsTexturesAndLootTablesExistAndMatchSpecs() throws Exception {
		List<String[]> specs = List.of(
				new String[] {"nightwood_critter", "BodyRoot", "idle_freeze,hop_flee,nose_twitch"},
				new String[] {"franken_spider", "BodyRoot", "idle_pulse,scuttle_run,venom_lunge,gland_cauterized"},
				new String[] {"jack_o_lantern", "BodyRoot", "lurk_sway,stalk_walk,ember_burst,slash_swipe"},
				new String[] {"jovial", "BodyRoot", "manic_idle,skip_chase,confetti_rush,giggle_stun"}
		);
		Path monstersDir = Path.of("src/main/resources/assets/noclip_backrooms/monsters");
		Path texDir = Path.of("src/main/resources/assets/noclip_backrooms/textures/entity");
		Path lootDir = Path.of("src/main/resources/data/noclip_backrooms/loot_table/entities");

		for (String[] entry : specs) {
			String id = entry[0];
			String rootJoint = entry[1];
			String[] clips = entry[2].split(",");

			Path jsonPath = monstersDir.resolve(id + ".json");
			assertTrue(Files.exists(jsonPath), "Missing BoxRig JSON: " + jsonPath);
			JsonObject doc = JsonParser.parseString(Files.readString(jsonPath, StandardCharsets.UTF_8)).getAsJsonObject();
			assertTrue(doc.getAsJsonArray("parts").size() >= 6, id + " should have multi-part sculpted skeleton");
			assertEquals(rootJoint, doc.getAsJsonArray("parts").get(0).getAsJsonObject().get("name").getAsString());

			JsonObject anims = doc.getAsJsonObject("animations");
			for (String clip : clips) {
				assertTrue(anims.has(clip), id + " missing clip " + clip);
				assertEquals(15, anims.getAsJsonObject(clip).getAsJsonArray("keyframes").size(),
						id + " clip " + clip + " should have 15 keyframes");
			}

			assertTrue(Files.exists(texDir.resolve(id + ".png")), "Missing base texture for " + id);
			assertTrue(Files.exists(texDir.resolve(id + "_eyes.png")), "Missing emissive eye texture for " + id);
			assertTrue(Files.exists(lootDir.resolve(id + ".json")), "Missing loot table for " + id);
		}
	}

	@Test
	void nightwoodCritterDistancePosturesAndFrankenFireCauterization() {
		assertEquals(NightwoodCritter.STATE_FLEE, NightwoodCritter.postureForDistance(4.0));
		assertEquals(NightwoodCritter.STATE_FREEZE, NightwoodCritter.postureForDistance(11.0));
		assertEquals(NightwoodCritter.STATE_IDLE, NightwoodCritter.postureForDistance(20.0));

		assertEquals(FrankenSpider.REGEN_AMOUNT, FrankenSpider.regenPerHalfSecond(false));
		assertEquals(0.0F, FrankenSpider.regenPerHalfSecond(true));
		assertEquals(1.5F, FrankenSpider.incomingDamageScale(false, true));
		assertEquals(1.35F, FrankenSpider.incomingDamageScale(true, false));
	}

	@Test
	void jackWaterWeaknessAndJovialDawnPerimeter() {
		assertEquals(1.6F, JackOLantern.waterDamageMultiplier(true));
		assertEquals(1.0F, JackOLantern.waterDamageMultiplier(false));

		assertFalse(Jovial.isDawnPerimeter(12.0));
		assertTrue(Jovial.isDawnPerimeter(36.0));
		assertFalse(Jovial.isDawnPerimeter(64.0));
		assertTrue(Jovial.maniaSpeedScale(true) > Jovial.maniaSpeedScale(false));
	}
}
