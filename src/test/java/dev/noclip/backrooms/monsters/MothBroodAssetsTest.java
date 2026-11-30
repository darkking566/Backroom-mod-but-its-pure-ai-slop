package dev.noclip.backrooms.monsters;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The three Entity 4 moths have every clip, texture and sound the code asks for by name. */
final class MothBroodAssetsTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/noclip_backrooms");
	private static final Map<String, List<String>> CLIPS = Map.of(
			"moth_larva", List.of("idle", "walk", "sleep", "curl", "bite"),
			"praetor_moth", List.of("idle", "walk", "warn", "strike", "spray", "pheromone"),
			"moth_queen", List.of("idle", "walk", "bite", "spray", "charge", "summon", "heatwave"));
	private static final Map<String, List<String>> SOUNDS = Map.of(
			"moth_larva", List.of("ambient", "curl", "bite", "hurt", "death"),
			"praetor_moth", List.of("ambient", "warn", "strike", "spray", "pheromone", "hurt", "death"),
			"moth_queen", List.of("ambient", "wings", "spray", "charge", "summon", "heatwave", "hurt", "death"));

	private static JsonObject read(Path path) throws IOException {
		return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
	}

	@Test
	void everythingAskedForByNameExists() throws IOException {
		JsonObject sounds = read(ASSETS.resolve("sounds.json"));
		JsonObject zh = read(ASSETS.resolve("lang/zh_tw.json")), en = read(ASSETS.resolve("lang/en_us.json"));
		for (String moth : CLIPS.keySet()) {
			JsonObject spec = read(ASSETS.resolve("monsters/" + moth + ".json"));
			for (String clip : CLIPS.get(moth)) {
				assertTrue(spec.getAsJsonObject("animations").has(clip), moth + " clip " + clip);
			}
			assertTrue(spec.getAsJsonArray("parts").asList().stream()
					.anyMatch(p -> p.getAsJsonObject().get("name").getAsString().equals("Head")), moth + " needs a Head joint");
			for (String file : List.of("textures/entity/" + moth + ".png", "textures/entity/" + moth + "_eyes.png",
					"items/" + moth + "_spawn_egg.json")) {
				assertTrue(Files.isRegularFile(ASSETS.resolve(file)), file);
			}
			assertTrue(Files.isRegularFile(Path.of("src/main/resources/data/noclip_backrooms/loot_table/entities/" + moth + ".json")), moth);
			for (String event : SOUNDS.get(moth)) {
				String key = moth + "." + event;
				assertTrue(sounds.has(key), "sounds.json " + key);
				assertTrue(Files.isRegularFile(ASSETS.resolve("sounds/monsters/" + moth + "/" + event + ".ogg")), key + ".ogg");
				assertTrue(zh.has("subtitles.noclip_backrooms." + key) && en.has("subtitles.noclip_backrooms." + key), key);
			}
			assertTrue(zh.has("entity.noclip_backrooms." + moth) && en.has("entity.noclip_backrooms." + moth), moth);
		}
	}
}
