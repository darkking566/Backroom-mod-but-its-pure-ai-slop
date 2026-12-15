package dev.noclip.backrooms.level11;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit tests for Level 11 micro-events, missing-persons board, whispers and exit spot helpers (B26). */
class Level11MicroTest {
	private static final Path LANG = Path.of("src/main/resources/assets/noclip_backrooms/lang");

	@Test
	void eightMicroEventsParseCleanly() {
		assertEquals(8, Level11Micro.Kind.values().length);
		for (Level11Micro.Kind k : Level11Micro.Kind.values()) {
			assertEquals(k, Level11Micro.parseKind(k.name().toLowerCase(java.util.Locale.ROOT)));
		}
		assertNull(Level11Micro.parseKind("not_an_event"));
		assertNull(Level11Micro.parseKind(null));
	}

	@Test
	void missingListPrependsDeduplicatesAndCaps() {
		List<String> list = new ArrayList<>(List.of("Alice", "Bob"));
		list = Level11Micro.appendMissing(list, "Cara");
		assertEquals(List.of("Cara", "Alice", "Bob"), list);
		list = Level11Micro.appendMissing(list, "   ");
		assertEquals(List.of("Cara", "Alice", "Bob"), list);
		list = Level11Micro.appendMissing(list, "Bob");
		assertEquals("Bob", list.getFirst());
		assertEquals(3, list.size());

		for (int i = 0; i < 40; i++) {
			list = Level11Micro.appendMissing(list, Level11Micro.generatedMissingEntry(i));
		}
		assertEquals(Level11Micro.MAX_MISSING, list.size());
		assertFalse(list.getFirst().isBlank());
	}

	@Test
	void exitStreetAimBoundsMatchStreetBox() {
		int[] sb = Level11Exits.streetBox();
		assertTrue(Level11Micro.isInExitStreetAim(sb[0], sb[1], sb));
		assertTrue(Level11Micro.isInExitStreetAim(sb[2], sb[3], sb));
		assertFalse(Level11Micro.isInExitStreetAim(sb[2] + 1, sb[1], sb));
		assertFalse(Level11Micro.isInExitStreetAim(sb[0], sb[1] - 1, sb));
	}

	@Test
	void langHasAllB26WhispersItemsCapitalAndTips() throws IOException {
		JsonObject en = JsonParser.parseString(Files.readString(LANG.resolve("en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		JsonObject zh = JsonParser.parseString(Files.readString(LANG.resolve("zh_tw.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		List<String> keys = new ArrayList<>(List.of(
				"scene.noclip_backrooms.l11_exit",
				"item.noclip_backrooms.l11_outpost_receipt",
				"item.noclip_backrooms.l11_stamped_coin",
				"org.noclip_backrooms.l11_capital",
				"org.noclip_backrooms.l11_capital.about",
				"org.noclip_backrooms.l11_capital.specialty",
				"org.noclip_backrooms.l11_capital.job.deliver_outpost",
				"org.noclip_backrooms.l11_capital.job.photo_exit",
				"message.noclip_backrooms.l11.capital.rested",
				"message.noclip_backrooms.l11.capital.rest_cd",
				"message.noclip_backrooms.l11.capital.receipt_got",
				"message.noclip_backrooms.l11.capital.missing_header",
				"message.noclip_backrooms.l11.bntg.stamped_coin",
				"book.noclip_backrooms.l11_maltose_note.title",
				"book.noclip_backrooms.l11_maltose_note.page1",
				"message.noclip_backrooms.l11.micro.subway",
				"message.noclip_backrooms.l11.micro.disappear",
				"message.noclip_backrooms.l11.micro.airdrop"));
		for (int i = 0; i < Level11Micro.WHISPER_COUNT; i++) keys.add("whisper.noclip_backrooms.level11." + i);
		for (int i = 0; i < 4; i++) keys.add("message.noclip_backrooms.l11.amber.tip." + i);
		for (String k : keys) {
			assertTrue(en.has(k) && !en.get(k).getAsString().isBlank(), "en_us missing " + k);
			assertTrue(zh.has(k) && !zh.get(k).getAsString().isBlank(), "zh_tw missing " + k);
		}
		assertNotNull(Level11Micro.Kind.STREET_BLACKOUT);
	}
}
