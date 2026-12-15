package dev.noclip.backrooms.monsters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.noclip.backrooms.monsters.predatorydoor.PredatoryDoor;
import dev.noclip.backrooms.monsters.transporter.Transporter;
import dev.noclip.backrooms.monsters.warningkite.WarningKite;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Unit tests for Batch 4 Level 9 entities (Transporter, Warning Kite, Predatory Door). */
class Level9Batch4LogicTest {

	@Test
	void blenderBoxRigsTexturesAndLootTablesExistAndMatchSpecs() throws Exception {
		List<String[]> specs = List.of(
				new String[] {"transporter", "BodyRoot", "float_idle,glide_chase,wall_grab,stagger_recoil", "true"},
				new String[] {"warning_kite", "KiteRoot", "soar_glide,urgent_flutter,burst_pop", "false"},
				new String[] {"predatory_door", "DoorFrame", "dormant_still,ajar_creak,maw_ambush,slam_bite", "false"}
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
	void transporterDetectionAccelerationAndLevelRouting() {
		// Quiet crouch from behind at 6 blocks is ignored
		assertFalse(Transporter.canDetectPlayer(6.0, true, false, false, false));
		// Flashlight beam or sprinting is spotted from far
		assertTrue(Transporter.canDetectPlayer(18.0, true, false, true, false));
		assertTrue(Transporter.canDetectPlayer(16.0, false, true, false, false));
		// Smooth pursuit speed ramp
		assertTrue(Transporter.chaseSpeedForTicks(60) > Transporter.chaseSpeedForTicks(0));
		assertEquals(0.34, Transporter.chaseSpeedForTicks(120), 1e-6);

		// Excludes current level when choosing teleport target
		assertEquals("11", Transporter.pickDestination(Set.of("9", "11"), "9", 0));
		assertNull(Transporter.pickDestination(Set.of("9"), "9", 0));
	}

	@Test
	void warningKiteDriftsAwayFromThreatsAndScalesCheerVolume() {
		Vec3 drift = WarningKite.safeDriftDirection(new Vec3(10.0, 64.0, 0.0), new Vec3(0.0, 64.0, 0.0));
		assertEquals(1.0, drift.x, 1e-6);
		assertEquals(0.0, drift.z, 1e-6);

		assertTrue(WarningKite.cheerVolumeForDistance(6.0) > WarningKite.cheerVolumeForDistance(30.0));
	}

	@Test
	void predatoryDoorCreakTellAndFrontAmbushZone() {
		assertTrue(PredatoryDoor.isCreakTellRange(5.0));
		assertFalse(PredatoryDoor.isCreakTellRange(12.0));
		assertFalse(PredatoryDoor.isCreakTellRange(2.0));

		Vec3 door = new Vec3(0.0, 64.0, 0.0);
		Vec3 facingSouth = new Vec3(0.0, 0.0, 1.0);
		assertTrue(PredatoryDoor.isInAmbushZone(door, facingSouth, new Vec3(0.0, 64.0, 2.0)));
		assertFalse(PredatoryDoor.isInAmbushZone(door, facingSouth, new Vec3(0.0, 64.0, -2.2)));
		assertEquals(0.0F, Math.abs(PredatoryDoor.snapCardinalYaw(18.0F)), 1e-6);
		assertEquals(90.0F, PredatoryDoor.snapCardinalYaw(72.0F), 1e-6);
		assertEquals(180.0F, Math.abs(PredatoryDoor.snapCardinalYaw(165.0F)), 1e-6);
	}
}
