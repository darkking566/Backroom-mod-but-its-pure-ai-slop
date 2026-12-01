package dev.noclip.backrooms.level2;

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
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

final class Level2SoundsTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/noclip_backrooms");
	private static final Path LEVEL2_JAVA = Path.of("src/main/java/dev/noclip/backrooms/level2");
	private static final List<String> EVENTS = List.of(
			"level2.machine",
			"level2.steam",
			"level2.steam_blast",
			"level2.gas_leak",
			"level2.drip",
			"level2.pipe_knock",
			"level2.circuit_down",
			"level2.locked",
			"level2.window",
			"level2.window_grab",
			"level2.hum",
			"level2.valve_turn",
			"level2.boiler_ignite",
			"level2.boiler_step",
			"level2.boiler_roar",
			"level2.boiler_door",
			"level2.terminal",
			"level2.paper",
			"level2.crate_open",
			"level2.metal_latch",
			"level2.scrap_rummage",
			"level2.electric_shock",
			"level2.drum_fill",
			"level2.rope_pull",
			"level2.spatial_loop",
			"level2.konami_chime",
			"level2.restroom_exit");

	@Test
	void allLevel2SoundsPointToLocalOggFilesWithSubtitles() throws IOException {
		JsonObject sounds = JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"), StandardCharsets.UTF_8))
				.getAsJsonObject();
		JsonObject zhTw = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/zh_tw.json"), StandardCharsets.UTF_8))
				.getAsJsonObject();
		JsonObject enUs = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"), StandardCharsets.UTF_8))
				.getAsJsonObject();

		for (String key : EVENTS) {
			assertTrue(sounds.has(key), "Missing sounds.json entry: " + key);
			JsonObject entry = sounds.getAsJsonObject(key);
			String subtitle = "subtitles.noclip_backrooms." + key;
			assertEquals(subtitle, entry.get("subtitle").getAsString(), "Subtitle key mismatch for " + key);
			assertTrue(zhTw.has(subtitle), "Missing zh_tw subtitle: " + subtitle);
			assertTrue(enUs.has(subtitle), "Missing en_us subtitle: " + subtitle);

			JsonArray list = entry.getAsJsonArray("sounds");
			assertFalse(list.isEmpty(), "Empty sounds array for " + key);
			for (JsonElement element : list) {
				JsonObject sound = element.getAsJsonObject();
				assertFalse(sound.has("type"), "Placeholder type=event must not remain on " + key);
				String name = sound.get("name").getAsString();
				assertTrue(name.startsWith("noclip_backrooms:level2/"), "Unexpected sound target on " + key + ": " + name);
				String relPath = "sounds/" + name.substring("noclip_backrooms:".length()) + ".ogg";
				Path ogg = ASSETS.resolve(relPath);
				assertTrue(Files.isRegularFile(ogg) && Files.size(ogg) > 2000, "Missing or empty ogg: " + relPath);
			}
		}
	}

	@Test
	void noHardcodedVanillaSoundEventsRemainInLevel2() throws IOException {
		try (Stream<Path> files = Files.walk(LEVEL2_JAVA)) {
			List<Path> javaFiles = files.filter(p -> p.toString().endsWith(".java")).toList();
			assertFalse(javaFiles.isEmpty());
			for (Path file : javaFiles) {
				String text = Files.readString(file, StandardCharsets.UTF_8);
				assertFalse(text.contains("SoundEvents."), "Vanilla SoundEvents.* found in " + file.getFileName());
			}
		}
	}
}
