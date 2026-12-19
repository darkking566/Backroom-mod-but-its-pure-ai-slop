package dev.noclip.backrooms.core.pack;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class LevelPacksTest {
	@Test
	void catalogJsonIsValidAndCovers200Levels() throws Exception {
		try (var in = LevelPacks.class.getResourceAsStream(LevelPacks.CATALOG_RESOURCE)) {
			assertNotNull(in, "level_packs.json missing from classpath");
			JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			assertEquals(1, root.get("schema").getAsInt());
			var packs = root.getAsJsonArray("packs");
			assertTrue(packs.size() >= 4, "expected at least 4 pack tiers covering 0..199");

			// Pack 1 lists all 17 currently implemented levels and their texture folders.
			JsonObject pack1 = packs.get(0).getAsJsonObject();
			assertEquals("pack_001", pack1.get("id").getAsString());
			assertEquals("0-49", pack1.get("range").getAsString());
			var levels = pack1.getAsJsonArray("levels");
			assertEquals(17, levels.size());
			var folders = pack1.getAsJsonObject("textureFolders");
			for (String dim : List.of("level_0", "level_0.1", "level_1", "level_2", "level_3", "level_4", "level_5", "level_6", "level_7", "level_8", "level_9", "level_10", "level_11", "level_12", "level_13", "level_13_fd", "level_skybreak")) {
				assertTrue(folders.has(dim), "missing textureFolder for " + dim);
			}
		}
	}

	@Test
	void parsesLevelNumbersAndRanges() {
		assertEquals(0, LevelPacks.parseMainLevelNumber("0"));
		assertEquals(0, LevelPacks.parseMainLevelNumber("0.1"));
		assertEquals(54, LevelPacks.parseMainLevelNumber("54"));
		assertEquals(188, LevelPacks.parseMainLevelNumber("188"));
		assertNull(LevelPacks.parseMainLevelNumber("hub"));

		assertTrue(LevelPacks.inRange(0, "0-49"));
		assertTrue(LevelPacks.inRange(49, "0-49"));
		assertFalse(LevelPacks.inRange(50, "0-49"));
		assertTrue(LevelPacks.inRange(54, "50-99"));
		assertTrue(LevelPacks.inRange(188, "150-199"));
		assertFalse(LevelPacks.inRange(200, "150-199"));
	}
}
