package dev.noclip.backrooms.monsters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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

final class SamanthaAssetsTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/noclip_backrooms");
	private static final Path DATA = Path.of("src/main/resources/data/noclip_backrooms");

	@Test
	void boxRigSpecAndAnimationsAreValid() throws IOException {
		Path specPath = ASSETS.resolve("monsters/samantha.json");
		assertTrue(Files.isRegularFile(specPath), "Missing samantha.json");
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
		assertTrue(pending.size() >= 20, "Expected articulated Samantha rig");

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
			assertTrue(pending.size() < before, "Cycle or missing parent in samantha.json parts");
		}

		JsonObject animations = spec.getAsJsonObject("animations");
		for (String clipName : List.of("lie_groom", "sit_stare", "tail_thump", "bristle_hiss", "talk_read", "scratch_lunge")) {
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
				"textures/entity/samantha.png",
				"textures/entity/samantha_glow.png",
				"textures/item/monsters/samantha_spawn_egg.png",
				"models/item/monsters/samantha_spawn_egg.json",
				"items/samantha_spawn_egg.json")) {
			Path p = ASSETS.resolve(rel);
			assertTrue(Files.isRegularFile(p) && Files.size(p) > 0, "Missing asset: " + rel);
		}
		Path loot = DATA.resolve("loot_table/entities/samantha.json");
		assertTrue(Files.isRegularFile(loot), "Missing Samantha loot table");
		JsonObject lootObj = JsonParser.parseString(Files.readString(loot, StandardCharsets.UTF_8)).getAsJsonObject();
		assertNotNull(lootObj.getAsJsonArray("pools"));

		JsonObject sounds = JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		List<String> soundKeys = List.of(
				"samantha.purr", "samantha.groom", "samantha.meow", "samantha.tail_warn",
				"samantha.hiss", "samantha.scratch", "samantha.read_spirit", "samantha.teleport");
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
					"entity.noclip_backrooms.samantha",
					"item.noclip_backrooms.samantha_spawn_egg",
					"subtitles.noclip_backrooms.samantha.purr",
					"subtitles.noclip_backrooms.samantha.groom",
					"subtitles.noclip_backrooms.samantha.meow",
					"subtitles.noclip_backrooms.samantha.tail_warn",
					"subtitles.noclip_backrooms.samantha.hiss",
					"subtitles.noclip_backrooms.samantha.scratch",
					"subtitles.noclip_backrooms.samantha.read_spirit",
					"subtitles.noclip_backrooms.samantha.teleport",
					"message.noclip_backrooms.samantha.greet",
					"message.noclip_backrooms.samantha.mind_low_sanity",
					"message.noclip_backrooms.samantha.mind_no_food",
					"message.noclip_backrooms.samantha.mind_separated",
					"message.noclip_backrooms.samantha.tail_warn",
					"message.noclip_backrooms.samantha.anger_timeout",
					"message.noclip_backrooms.samantha.anger_hit",
					"message.noclip_backrooms.samantha.clear_exit",
					"message.noclip_backrooms.samantha.clear_generic",
					"message.noclip_backrooms.samantha.clear_limit",
					"message.noclip_backrooms.samantha.vague_1",
					"message.noclip_backrooms.samantha.vague_2",
					"message.noclip_backrooms.samantha.vague_3",
					"message.noclip_backrooms.samantha.rotten_1",
					"message.noclip_backrooms.samantha.rotten_2",
					"message.noclip_backrooms.samantha.want_meat")) {
				assertTrue(lang.has(req), langFile + " missing key: " + req);
			}
		}
	}
}
