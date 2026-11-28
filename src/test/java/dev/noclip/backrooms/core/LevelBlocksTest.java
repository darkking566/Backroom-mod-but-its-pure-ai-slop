package dev.noclip.backrooms.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The level blocks (tag level_blocks, see core.LevelBlocks) never reach a player: none drops itself, and no shop,
 * chest, mob, recipe or workstation recipe gives one out or asks for one.
 */
class LevelBlocksTest {
	private static final Path DATA = Path.of("src/main/resources/data/noclip_backrooms");
	private static final Pattern ID = Pattern.compile("\"noclip_backrooms:([a-z0-9_]+)\"");

	@Test
	void levelBlocksDropMaterialsNotThemselves() throws IOException {
		Set<String> tag = tag();
		assertTrue(tag.size() > 300, "the level_blocks tag looks empty: " + tag.size());
		List<String> selfDrops = new ArrayList<>();
		for (String block : tag) {
			Path table = DATA.resolve("loot_table/blocks/" + block + ".json");
			if (Files.exists(table) && Pattern.compile("\"name\"\\s*:\\s*\"noclip_backrooms:" + block + "\"").matcher(read(table)).find()) {
				selfDrops.add(block);
			}
		}
		assertTrue(selfDrops.isEmpty(), "level blocks still dropping themselves (run tools/make_level_block_drops.py): " + selfDrops);
	}

	@Test
	void nothingGivesOrAsksForALevelBlock() throws IOException {
		Set<String> tag = tag();
		List<String> uses = new ArrayList<>();
		for (String dir : List.of("shops", "loot_table/chests", "loot_table/entities", "recipe", "backrooms_recipes")) {
			Path root = DATA.resolve(dir);
			if (!Files.isDirectory(root)) {
				continue;
			}
			try (Stream<Path> files = Files.walk(root)) {
				files.filter(p -> p.toString().endsWith(".json")).forEach(p -> {
					Matcher m = ID.matcher(read(p));
					while (m.find()) {
						if (tag.contains(m.group(1))) {
							uses.add(root.relativize(p) + ": " + m.group(1));
						}
					}
				});
			}
		}
		// Other blocks' drops (a crate breaking into a level block would hand one out too).
		try (Stream<Path> files = Files.list(DATA.resolve("loot_table/blocks"))) {
			files.forEach(p -> {
				Matcher m = Pattern.compile("\"name\"\\s*:\\s*\"noclip_backrooms:([a-z0-9_]+)\"").matcher(read(p));
				while (m.find()) {
					if (tag.contains(m.group(1))) {
						uses.add("loot_table/blocks/" + p.getFileName() + ": " + m.group(1));
					}
				}
			});
		}
		assertTrue(uses.isEmpty(), "level blocks given out or asked for: " + uses);
	}

	@Test
	void everyLevelBlockIsSorted() throws IOException {
		Path tool = Path.of("tools/make_level_block_drops.py");
		String script = read(tool);
		Matcher holders = Pattern.compile("HOLDERS = \\[([^\\]]*)\\]").matcher(script);
		Matcher keepBlock = Pattern.compile("KEEP = \\{([^}]*)\\}").matcher(script);
		assertTrue(holders.find() && keepBlock.find(), "HOLDERS or KEEP not found in " + tool);
		Set<String> keep = new HashSet<>();
		Matcher k = Pattern.compile("\"([a-z0-9_]+)\"").matcher(keepBlock.group(1));
		while (k.find()) {
			keep.add(k.group(1));
		}
		Set<String> tag = tag();
		List<String> unsorted = new ArrayList<>();
		Matcher h = Pattern.compile("\"([^\"]+\\.java)\"").matcher(holders.group(1));
		while (h.find()) {
			Matcher reg = Pattern.compile("register\\w*\\(\\s*\"([a-z0-9_]+)\"").matcher(read(Path.of("src/main/java/dev/noclip/backrooms", h.group(1))));
			while (reg.find()) {
				String id = reg.group(1);
				boolean block = Files.exists(Path.of("src/main/resources/assets/noclip_backrooms/blockstates", id + ".json"))
						&& Files.exists(Path.of("src/main/resources/assets/noclip_backrooms/items", id + ".json"));
				if (block && !tag.contains(id) && !keep.contains(id)) {
					unsorted.add(id);
				}
			}
		}
		assertTrue(unsorted.isEmpty(), "new level blocks, run py -I tools/make_level_block_drops.py (or add furniture to KEEP): " + unsorted);
	}

	private static Set<String> tag() {
		Set<String> out = new HashSet<>();
		JsonParser.parseString(read(DATA.resolve("tags/item/level_blocks.json"))).getAsJsonObject().getAsJsonArray("values")
				.forEach(e -> out.add(e.getAsString().substring("noclip_backrooms:".length())));
		return out;
	}

	private static String read(Path file) {
		try {
			return Files.readString(file, StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
