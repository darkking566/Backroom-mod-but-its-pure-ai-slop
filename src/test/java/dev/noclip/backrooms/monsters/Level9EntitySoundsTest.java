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
import java.util.List;
import org.junit.jupiter.api.Test;

/** Verifies open-source CC0 multi-variant .ogg audio assets and subtitles for all 12 audible Level 9 entities. */
final class Level9EntitySoundsTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/noclip_backrooms");
	private static final List<String> EVENTS = List.of(
			"watch_watcher.ambient",
			"watch_watcher.charge",
			"watch_watcher.beam",
			"watch_strider.ambient",
			"watch_strider.grab",
			"watch_strider.stun",
			"watch_strider.hurt",
			"watch_strider.death",
			"watch_swimmer.ambient",
			"watch_swimmer.drag",
			"watch_swimmer.hurt",
			"watch_swimmer.death",
			"entity.the_mangled.ambient",
			"entity.the_mangled.groan",
			"entity.the_mangled.snatch",
			"entity.the_mangled.stomp",
			"entity.lumen_of_darkness.ambient",
			"entity.lumen_of_darkness.lure",
			"entity.lumen_of_darkness.pounce",
			"entity.lumen_of_darkness.reveal",
			"entity.the_bystander.whisper",
			"entity.the_bystander.vanish",
			"entity.transporter.ambient",
			"entity.transporter.lock",
			"entity.transporter.clip",
			"entity.transporter.hurt",
			"entity.warning_kite.cheer",
			"entity.warning_kite.flutter",
			"entity.warning_kite.pop",
			"entity.predatory_door.creak",
			"entity.predatory_door.snap",
			"entity.predatory_door.hurt",
			"entity.franken_spider.ambient",
			"entity.franken_spider.bite",
			"entity.franken_spider.sizzle",
			"entity.franken_spider.hurt",
			"entity.jack_o_lantern.ambient",
			"entity.jack_o_lantern.charge",
			"entity.jack_o_lantern.burst",
			"entity.jack_o_lantern.hurt",
			"entity.jovial.giggle",
			"entity.jovial.skip",
			"entity.jovial.strike",
			"entity.jovial.hurt");

	@Test
	void allLevel9EntitySoundsPointToMultipleLocalOggVariantsWithSubtitles() throws IOException {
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
			assertTrue(list.size() >= 2, "Expected >= 2 rich audio variants for " + key + ", got " + list.size());
			for (JsonElement element : list) {
				JsonObject sound = element.getAsJsonObject();
				assertFalse(sound.has("type"), "Placeholder type=event must not remain on " + key);
				String name = sound.get("name").getAsString();
				assertTrue(name.startsWith("noclip_backrooms:monsters/"), "Unexpected sound target on " + key + ": " + name);
				String relPath = "sounds/" + name.substring("noclip_backrooms:".length()) + ".ogg";
				Path ogg = ASSETS.resolve(relPath);
				assertTrue(Files.isRegularFile(ogg) && Files.size(ogg) > 2000, "Missing or empty ogg: " + relPath);
			}
		}
	}
}
