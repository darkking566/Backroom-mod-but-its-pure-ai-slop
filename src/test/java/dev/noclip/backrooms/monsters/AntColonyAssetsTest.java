package dev.noclip.backrooms.monsters;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The Entity 89 colony has every clip, texture, sound and name the code asks for. */
final class AntColonyAssetsTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/noclip_backrooms");

	private static JsonObject read(String file) throws IOException {
		return JsonParser.parseString(Files.readString(ASSETS.resolve(file))).getAsJsonObject();
	}

	@Test
	void everythingAskedForByNameExists() throws IOException {
		JsonObject clips = read("monsters/ant_colony.json").getAsJsonObject("animations");
		for (String clip : List.of("idle", "walk", "cling")) assertTrue(clips.has(clip), clip);
		for (String file : List.of("textures/entity/ant_colony.png", "items/ant_colony_spawn_egg.json")) {
			assertTrue(Files.isRegularFile(ASSETS.resolve(file)), file);
		}
		JsonObject sounds = read("sounds.json"), zh = read("lang/zh_tw.json"), en = read("lang/en_us.json");
		for (String event : List.of("ambient", "swarm", "bite", "hurt", "death")) {
			String key = "ant_colony." + event;
			assertTrue(sounds.has(key), key);
			assertTrue(Files.isRegularFile(ASSETS.resolve("sounds/monsters/ant_colony/" + event + ".ogg")), key + ".ogg");
			assertTrue(zh.has("subtitles.noclip_backrooms." + key) && en.has("subtitles.noclip_backrooms." + key), key);
		}
		for (String key : List.of("entity.noclip_backrooms.ant_colony", "message.noclip_backrooms.ant_colony.clinging")) {
			assertTrue(zh.has(key) && en.has(key), key);
		}
	}
}
