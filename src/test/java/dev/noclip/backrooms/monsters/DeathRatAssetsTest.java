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

final class DeathRatAssetsTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/noclip_backrooms");
	private static final Path DATA = Path.of("src/main/resources/data/noclip_backrooms");

	@Test
	void boxRigSpecAndAnimationsAreValid() throws IOException {
		Path specPath = ASSETS.resolve("monsters/death_rat.json");
		assertTrue(Files.isRegularFile(specPath), "Missing death_rat.json");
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
		assertTrue(pending.size() >= 20, "Expected articulated Death Rat rig");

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
			assertTrue(pending.size() < before, "Cycle or missing parent in death_rat.json parts");
		}

		JsonObject animations = spec.getAsJsonObject("animations");
		for (String clipName : List.of("idle_sniff", "scurry_run", "screech_event", "lunge_bite", "trap_dig", "eat_gnaw")) {
			assertTrue(animations.has(clipName), "Missing animation clip: " + clipName);
			JsonArray kfs = animations.getAsJsonObject(clipName).getAsJsonArray("keyframes");
			assertTrue(kfs.size() >= 3, "Clip too short: " + clipName);
			Set<String> expectedJoints = kfs.get(0).getAsJsonObject().getAsJsonObject("joints").keySet();
			for (JsonElement kf : kfs) {
				JsonObject joints = kf.getAsJsonObject().getAsJsonObject("joints");
				assertEquals(expectedJoints, joints.keySet(), "Inconsistent joints in " + clipName);
				assertTrue(joints.getAsJsonObject("Pelvis").has("pos_mc"), "Pelvis missing pos_mc in " + clipName);
			}
		}
	}

	@Test
	void texturesSpawnEggLootSoundsAndLangExist() throws IOException {
		for (String rel : List.of(
				"textures/entity/death_rat.png",
				"textures/entity/death_rat_hairless.png",
				"textures/entity/death_rat_trapper.png",
				"textures/entity/death_rat_glow.png",
				"textures/item/monsters/death_rat_spawn_egg.png",
				"models/item/monsters/death_rat_spawn_egg.json",
				"items/death_rat_spawn_egg.json")) {
			Path p = ASSETS.resolve(rel);
			assertTrue(Files.isRegularFile(p) && Files.size(p) > 0, "Missing asset: " + rel);
		}
		Path loot = DATA.resolve("loot_table/entities/death_rat.json");
		assertTrue(Files.isRegularFile(loot), "Missing Death Rat loot table");
		JsonObject lootObj = JsonParser.parseString(Files.readString(loot, StandardCharsets.UTF_8)).getAsJsonObject();
		assertFalse(lootObj.getAsJsonArray("pools").isEmpty());

		JsonObject sounds = JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		List<String> soundKeys = List.of(
				"death_rat.ambient", "death_rat.scurry", "death_rat.hiss", "death_rat.screech",
				"death_rat.trap_set", "death_rat.trap_snap", "death_rat.hurt", "death_rat.death");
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
					"entity.noclip_backrooms.death_rat",
					"item.noclip_backrooms.death_rat_spawn_egg",
					"subtitles.noclip_backrooms.death_rat.ambient",
					"subtitles.noclip_backrooms.death_rat.scurry",
					"subtitles.noclip_backrooms.death_rat.hiss",
					"subtitles.noclip_backrooms.death_rat.screech",
					"subtitles.noclip_backrooms.death_rat.trap_set",
					"subtitles.noclip_backrooms.death_rat.trap_snap",
					"subtitles.noclip_backrooms.death_rat.hurt",
					"subtitles.noclip_backrooms.death_rat.death",
					"message.noclip_backrooms.death_rat.screech_event",
					"message.noclip_backrooms.death_rat.trap_sprung",
					"message.noclip_backrooms.death_rat.fed",
					"message.noclip_backrooms.death_rat.provoked")) {
				assertTrue(lang.has(req), langFile + " missing key: " + req);
			}
		}
	}
}
