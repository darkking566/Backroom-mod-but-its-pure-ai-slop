package dev.noclip.backrooms.monsters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.noclip.backrooms.monsters.neighborhoodwatch.WatchStrider;
import dev.noclip.backrooms.monsters.neighborhoodwatch.WatchSwimmer;
import dev.noclip.backrooms.monsters.neighborhoodwatch.WatchWatcher;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit tests for Batch 2 Neighborhood Watch (Watcher, Strider, Swimmer) BoxRigs, textures, and rules. */
class NeighborhoodWatchLogicTest {

	@Test
	void blenderBoxRigsAndTexturesExistAndMatchSpecs() throws Exception {
		List<String[]> specs = List.of(
				new String[] {"watch_watcher", "EyeRoot", "hover_idle,glide_patrol,beam_charge,beam_fire"},
				new String[] {"watch_strider", "BaseBody", "idle,stalk_run,reach_grab,slam_attack,stunned"},
				new String[] {"watch_swimmer", "EyeBody", "swim_idle,crawl_chase,drag_drown"}
		);
		Path monstersDir = Path.of("src/main/resources/assets/noclip_backrooms/monsters");
		Path texDir = Path.of("src/main/resources/assets/noclip_backrooms/textures/entity");

		for (String[] entry : specs) {
			String id = entry[0];
			String rootJoint = entry[1];
			String[] clips = entry[2].split(",");

			Path jsonPath = monstersDir.resolve(id + ".json");
			assertTrue(Files.exists(jsonPath), "Missing BoxRig JSON: " + jsonPath);
			JsonObject doc = JsonParser.parseString(Files.readString(jsonPath, StandardCharsets.UTF_8)).getAsJsonObject();
			assertTrue(doc.getAsJsonArray("parts").size() >= 5, id + " should have multi-part sculpted skeleton");
			assertEquals(rootJoint, doc.getAsJsonArray("parts").get(0).getAsJsonObject().get("name").getAsString());

			JsonObject anims = doc.getAsJsonObject("animations");
			for (String clip : clips) {
				assertTrue(anims.has(clip), id + " missing clip " + clip);
				assertTrue(anims.getAsJsonObject(clip).getAsJsonArray("keyframes").size() >= 13,
						id + " clip " + clip + " should have smooth >=13 keyframes");
			}

			assertTrue(Files.exists(texDir.resolve(id + ".png")), "Missing base texture for " + id);
			assertTrue(Files.exists(texDir.resolve(id + "_eyes.png")), "Missing emissive eye texture for " + id);
		}
	}

	@Test
	void swimmerMoistureArmorIsToughInWaterAndBrittleOnDryLand() {
		float wet = WatchSwimmer.moistureDamageScale(true);
		float dry = WatchSwimmer.moistureDamageScale(false);
		assertTrue(wet < 0.6F && dry > 1.0F && wet < dry);
	}

	@Test
	void watcherBeamHasTelegraphAndSurvivableDamage() {
		assertTrue(WatchWatcher.CHARGE_TICKS >= 20, "Watcher beam must telegraph before firing (Decision 2A)");
		assertTrue(WatchWatcher.BEAM_DAMAGE > 0.0F && WatchWatcher.BEAM_DAMAGE < 10.0F);
	}

	@Test
	void striderBurstDamageStunThresholdWorks() {
		assertFalse(WatchStrider.shouldTriggerStun(8.0F));
		assertTrue(WatchStrider.shouldTriggerStun(WatchStrider.STUN_DAMAGE_THRESHOLD));
	}
}
