package dev.noclip.backrooms.monsters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class PhotoshopAssetsTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/noclip_backrooms");
	private static final Path DATA = Path.of("src/main/resources/data/noclip_backrooms");

	@Test
	void boxRigSpecAndAnimationsAreValid() throws IOException {
		Path specPath = ASSETS.resolve("monsters/photoshop.json");
		assertTrue(Files.isRegularFile(specPath), "Missing photoshop.json");
		JsonObject spec = JsonParser.parseString(Files.readString(specPath, StandardCharsets.UTF_8)).getAsJsonObject();

		JsonObject atlas = spec.getAsJsonObject("texture_atlas");
		int atlasW = atlas.get("width").getAsInt();
		int atlasH = atlas.get("height").getAsInt();
		assertEquals(512, atlasW);
		assertEquals(512, atlasH);

		Set<String> defined = new HashSet<>();
		defined.add("root");
		List<JsonObject> pending = new java.util.ArrayList<>();
		spec.getAsJsonArray("parts").forEach(e -> pending.add(e.getAsJsonObject()));
		assertTrue(pending.size() >= 20, "Expected articulated Entity 104 rig");

		while (!pending.isEmpty()) {
			int before = pending.size();
			pending.removeIf(part -> {
				String parent = part.get("parent").getAsString();
				if (!defined.contains(parent)) return false;
				String name = part.get("name").getAsString();
				for (JsonElement ce : part.getAsJsonArray("cubes")) {
					JsonObject cube = ce.getAsJsonObject();
					JsonArray uv = cube.getAsJsonArray("uv_region");
					JsonArray size = cube.getAsJsonArray("size_mc");
					int u = uv.get(0).getAsInt();
					int v = uv.get(1).getAsInt();
					int w = (int) Math.ceil(size.get(0).getAsDouble());
					int h = (int) Math.ceil(size.get(1).getAsDouble());
					int d = (int) Math.ceil(size.get(2).getAsDouble());
					assertTrue(u >= 0 && u + 2 * (d + w) <= atlasW, "Cube UV X out of bounds on " + name);
					assertTrue(v >= 0 && v + d + h <= atlasH, "Cube UV Y out of bounds on " + name);
				}
				defined.add(name);
				return true;
			});
			assertTrue(pending.size() < before, "Cycle or missing parent in photoshop.json parts");
		}

		JsonObject animations = spec.getAsJsonObject("animations");
		for (String clipName : List.of(
				"statue_idle", "pose_flattered", "crop_deploy", "crop_betrayal",
				"arm_grab", "legs_extrude", "prowl_walk")) {
			assertTrue(animations.has(clipName), "Missing animation clip: " + clipName);
			JsonArray kfs = animations.getAsJsonObject(clipName).getAsJsonArray("keyframes");
			assertTrue(kfs.size() >= 3, "Clip too short: " + clipName);
			Set<String> expectedJoints = kfs.get(0).getAsJsonObject().getAsJsonObject("joints").keySet();
			for (JsonElement kf : kfs) {
				JsonObject joints = kf.getAsJsonObject().getAsJsonObject("joints");
				assertEquals(expectedJoints, joints.keySet(), "Inconsistent joints in " + clipName);
				assertTrue(joints.getAsJsonObject("Chassis").has("pos_mc"), "Chassis missing pos_mc in " + clipName);
			}
		}
	}

	@Test
	void texturesItemsLootSoundsAndLangExist() throws IOException {
		for (String rel : List.of(
				"textures/entity/photoshop.png",
				"textures/entity/photoshop_glow.png",
				"textures/entity/photoshop_rage_glow.png",
				"textures/item/monsters/photoshop_spawn_egg.png",
				"models/item/monsters/photoshop_spawn_egg.json",
				"items/photoshop_spawn_egg.json")) {
			Path p = ASSETS.resolve(rel);
			assertTrue(Files.isRegularFile(p) && Files.size(p) > 0, "Missing asset: " + rel);
		}
		Path loot = DATA.resolve("loot_table/entities/photoshop.json");
		assertTrue(Files.isRegularFile(loot), "Missing Photoshop loot table");
		JsonObject lootObj = JsonParser.parseString(Files.readString(loot, StandardCharsets.UTF_8)).getAsJsonObject();
		assertFalse(lootObj.getAsJsonArray("pools").isEmpty());

		JsonObject sounds = JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		List<String> soundKeys = List.of(
				"photoshop.hum", "photoshop.em_glitch", "photoshop.crop_deploy",
				"photoshop.crop_shrink", "photoshop.crop_sever", "photoshop.camera_flatter",
				"photoshop.arm_grab", "photoshop.legs_extrude", "photoshop.step",
				"photoshop.hurt", "photoshop.death");
		for (String key : soundKeys) {
			assertTrue(sounds.has(key), "Missing sounds.json entry: " + key);
			for (JsonElement se : sounds.getAsJsonObject(key).getAsJsonArray("sounds")) {
				String name = se.getAsJsonObject().get("name").getAsString();
				String relPath = "sounds/" + name.substring("noclip_backrooms:".length()) + ".ogg";
				Path ogg = ASSETS.resolve(relPath);
				assertTrue(Files.isRegularFile(ogg) && Files.size(ogg) > 1000, "Missing or empty ogg: " + relPath);
			}
		}

		for (String langFile : List.of("lang/zh_tw.json", "lang/en_us.json")) {
			JsonObject lang = JsonParser.parseString(Files.readString(ASSETS.resolve(langFile), StandardCharsets.UTF_8)).getAsJsonObject();
			for (String req : List.of(
					"entity.noclip_backrooms.photoshop",
					"item.noclip_backrooms.photoshop_spawn_egg",
					"subtitles.noclip_backrooms.photoshop.hum",
					"subtitles.noclip_backrooms.photoshop.em_glitch",
					"subtitles.noclip_backrooms.photoshop.crop_deploy",
					"subtitles.noclip_backrooms.photoshop.crop_shrink",
					"subtitles.noclip_backrooms.photoshop.crop_sever",
					"subtitles.noclip_backrooms.photoshop.camera_flatter",
					"subtitles.noclip_backrooms.photoshop.arm_grab",
					"subtitles.noclip_backrooms.photoshop.legs_extrude",
					"subtitles.noclip_backrooms.photoshop.step",
					"subtitles.noclip_backrooms.photoshop.hurt",
					"subtitles.noclip_backrooms.photoshop.death",
					"message.noclip_backrooms.photoshop.photographed",
					"message.noclip_backrooms.photoshop.filmed",
					"message.noclip_backrooms.photoshop.betrayal",
					"message.noclip_backrooms.photoshop.fed",
					"message.noclip_backrooms.photoshop.legs_extruded",
					"message.noclip_backrooms.photoshop.crop_warning",
					"message.noclip_backrooms.photoshop.em_interference",
					"message.noclip_backrooms.photoshop.dont_stand_still")) {
				assertTrue(lang.has(req), "Missing lang key " + req + " in " + langFile);
			}
		}
	}
}
