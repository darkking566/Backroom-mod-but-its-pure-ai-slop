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

final class CannibalCuisineAssetsTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/noclip_backrooms");
	private static final Path DATA = Path.of("src/main/resources/data/noclip_backrooms");

	@Test
	void boxRigSpecAndAnimationsAreValid() throws IOException {
		Path specPath = ASSETS.resolve("monsters/cannibal_cuisine.json");
		assertTrue(Files.isRegularFile(specPath), "Missing cannibal_cuisine.json");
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
		assertTrue(pending.size() >= 20, "Expected articulated Entity 36 rig");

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
			assertTrue(pending.size() < before, "Cycle or missing parent in cannibal_cuisine.json parts");
		}

		JsonObject animations = spec.getAsJsonObject("animations");
		for (String clipName : List.of(
				"dormant_hum", "dispense_hand", "whisper_shudder",
				"awaken_unfold", "chase_stride", "arm_slash", "electric_stun")) {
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
				"textures/entity/cannibal_cuisine.png",
				"textures/entity/cannibal_cuisine_glow.png",
				"textures/entity/cannibal_cuisine_rage_glow.png",
				"textures/item/monsters/cannibal_cuisine_spawn_egg.png",
				"textures/item/monsters/cannibal_cuisine_snack.png",
				"textures/item/monsters/cannibal_cuisine_drink.png",
				"models/item/monsters/cannibal_cuisine_spawn_egg.json",
				"models/item/monsters/cannibal_cuisine_snack.json",
				"models/item/monsters/cannibal_cuisine_drink.json",
				"items/cannibal_cuisine_spawn_egg.json",
				"items/cannibal_cuisine_snack.json",
				"items/cannibal_cuisine_drink.json")) {
			Path p = ASSETS.resolve(rel);
			assertTrue(Files.isRegularFile(p) && Files.size(p) > 0, "Missing asset: " + rel);
		}
		Path loot = DATA.resolve("loot_table/entities/cannibal_cuisine.json");
		assertTrue(Files.isRegularFile(loot), "Missing Cannibal Cuisine loot table");
		JsonObject lootObj = JsonParser.parseString(Files.readString(loot, StandardCharsets.UTF_8)).getAsJsonObject();
		assertFalse(lootObj.getAsJsonArray("pools").isEmpty());

		JsonObject sounds = JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		List<String> soundKeys = List.of(
				"cannibal_cuisine.hum", "cannibal_cuisine.button", "cannibal_cuisine.dispense",
				"cannibal_cuisine.whisper", "cannibal_cuisine.scream", "cannibal_cuisine.hatch_open",
				"cannibal_cuisine.step", "cannibal_cuisine.slash", "cannibal_cuisine.shock",
				"cannibal_cuisine.hurt", "cannibal_cuisine.death");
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
					"entity.noclip_backrooms.cannibal_cuisine",
					"item.noclip_backrooms.cannibal_cuisine_spawn_egg",
					"item.noclip_backrooms.cannibal_cuisine_snack",
					"item.noclip_backrooms.cannibal_cuisine_snack.desc",
					"item.noclip_backrooms.cannibal_cuisine_drink",
					"item.noclip_backrooms.cannibal_cuisine_drink.desc",
					"subtitles.noclip_backrooms.cannibal_cuisine.hum",
					"subtitles.noclip_backrooms.cannibal_cuisine.button",
					"subtitles.noclip_backrooms.cannibal_cuisine.dispense",
					"subtitles.noclip_backrooms.cannibal_cuisine.whisper",
					"subtitles.noclip_backrooms.cannibal_cuisine.scream",
					"subtitles.noclip_backrooms.cannibal_cuisine.hatch_open",
					"subtitles.noclip_backrooms.cannibal_cuisine.step",
					"subtitles.noclip_backrooms.cannibal_cuisine.slash",
					"subtitles.noclip_backrooms.cannibal_cuisine.shock",
					"subtitles.noclip_backrooms.cannibal_cuisine.hurt",
					"subtitles.noclip_backrooms.cannibal_cuisine.death",
					"message.noclip_backrooms.cannibal_cuisine.back_plaque",
					"message.noclip_backrooms.cannibal_cuisine.dispensed",
					"message.noclip_backrooms.cannibal_cuisine.empty",
					"message.noclip_backrooms.cannibal_cuisine.consumed",
					"message.noclip_backrooms.cannibal_cuisine.reject_food",
					"message.noclip_backrooms.cannibal_cuisine.reject_almond",
					"message.noclip_backrooms.cannibal_cuisine.withdrawal",
					"message.noclip_backrooms.cannibal_cuisine.family_scream",
					"message.noclip_backrooms.cannibal_cuisine.cured",
					"message.noclip_backrooms.cannibal_cuisine.shocked",
					"message.noclip_backrooms.cannibal_cuisine.weapon_warning",
					"message.noclip_backrooms.cannibal_cuisine.chat_warning",
					"message.noclip_backrooms.cannibal_cuisine.protect_victim")) {
				assertTrue(lang.has(req), "Missing lang key " + req + " in " + langFile);
			}
		}
	}
}
