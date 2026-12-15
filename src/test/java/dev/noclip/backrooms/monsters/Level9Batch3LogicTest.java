package dev.noclip.backrooms.monsters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.noclip.backrooms.monsters.bystander.TheBystander;
import dev.noclip.backrooms.monsters.lumen.LumenOfDarkness;
import dev.noclip.backrooms.monsters.mangled.TheMangled;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Unit tests for Batch 3 Level 9 entities (The Mangled, Lumen of Darkness, The Bystander). */
class Level9Batch3LogicTest {

	@Test
	void blenderBoxRigsTexturesAndLootTablesExistAndMatchSpecs() throws Exception {
		List<String[]> specs = List.of(
				new String[] {"the_mangled", "TrunkBase", "idle_sway,stalk_stride,tendril_telegraph,tendril_snatch,stomp_slam", "true"},
				new String[] {"lumen_of_darkness", "BodyRoot", "lurk_shimmer,lure_beckon,pounce_rush,revealed_recoil", "true"},
				new String[] {"the_bystander", "Root", "watch_still,lean_peek,vanish_dissolve", "false"}
		);
		Path monstersDir = Path.of("src/main/resources/assets/noclip_backrooms/monsters");
		Path texDir = Path.of("src/main/resources/assets/noclip_backrooms/textures/entity");
		Path lootDir = Path.of("src/main/resources/data/noclip_backrooms/loot_table/entities");

		for (String[] entry : specs) {
			String id = entry[0];
			String rootJoint = entry[1];
			String[] clips = entry[2].split(",");
			boolean hasEyes = Boolean.parseBoolean(entry[3]);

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
			if (hasEyes) {
				assertTrue(Files.exists(texDir.resolve(id + "_eyes.png")), "Missing emissive eye texture for " + id);
			}
			assertTrue(Files.exists(lootDir.resolve(id + ".json")), "Missing loot table for " + id);
		}
	}

	@Test
	void mangledTendrilSnatchUsesTelegraphRadius() {
		Vec3 lockedSpot = new Vec3(20.0, 64.0, -10.0);
		assertTrue(TheMangled.isCaughtInSnatch(lockedSpot, new Vec3(22.5, 64.0, -8.0)));
		assertFalse(TheMangled.isCaughtInSnatch(lockedSpot, new Vec3(26.0, 64.0, -10.0)));
		assertTrue(TheMangled.SNATCH_TELEGRAPH_TICKS >= 30);
	}

	@Test
	void lumenEyeScalingLureBandAndScannerAmplification() {
		assertEquals(3, LumenOfDarkness.eyeCountForStare(0));
		assertEquals(6, LumenOfDarkness.eyeCountForStare(60));
		assertEquals(20, LumenOfDarkness.eyeCountForStare(500));

		assertFalse(LumenOfDarkness.isLureBand(5.0));
		assertTrue(LumenOfDarkness.isLureBand(14.0));
		assertFalse(LumenOfDarkness.isLureBand(30.0));

		assertTrue(LumenOfDarkness.damageMultiplier(true) > LumenOfDarkness.damageMultiplier(false));
		assertEquals(1.5F, LumenOfDarkness.damageMultiplier(true));
		assertEquals(0.6F, LumenOfDarkness.damageMultiplier(false));
	}

	@Test
	void bystanderVanishesOnDirectGazeOpticsOrProximityButStaysInPeriphery() {
		Vec3 viewerEye = new Vec3(0.0, 1.6, 0.0);
		Vec3 lookForward = new Vec3(0.0, 0.0, 1.0);

		// Directly staring within 36 blocks -> vanish
		assertTrue(TheBystander.shouldVanish(viewerEye, lookForward, new Vec3(0.0, 1.6, 22.0), false));
		// Peripheral angle without optics -> stays watching
		assertFalse(TheBystander.shouldVanish(viewerEye, lookForward, new Vec3(14.0, 1.6, 12.0), false));
		// Narrower optics check from afar -> vanish
		assertTrue(TheBystander.shouldVanish(viewerEye, lookForward, new Vec3(14.0, 1.6, 36.0), true));
		// Very close even from behind -> vanish
		assertTrue(TheBystander.shouldVanish(viewerEye, lookForward, new Vec3(0.0, 1.6, -6.0), false));
	}
}
