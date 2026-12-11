package dev.noclip.backrooms.level9;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.core.ExitSigns;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** B17's words in the houses: a number by every front door (a repeated stretch shares one), now and then the lost one's notebook. */
class Level9HomesTest {
	private static final long SEED = 99;

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void housesHaveNumbersAndSomeANotebook() {
		List<ExitSigns.Hint> out = new ArrayList<>();
		for (int x = -480; x < 480; x++) {
			for (int z = -480; z < 480; z++) {
				var c = Level9ChunkGenerator.column(SEED, x, z, false);
				if (c.site() == null) Level9Exits.homes(SEED, c, out);
			}
		}
		long numbers = out.stream().filter(h -> h.key().equals("l9.house_number")).count();
		long notebooks = out.stream().filter(h -> h.key().equals("l9.lost_notebook")).count();
		assertTrue(numbers > 200, numbers + " house numbers");
		assertTrue(notebooks >= 1 && notebooks < numbers / 5, notebooks + " notebooks for " + numbers + " houses");
	}

	@Test
	void aRepeatedStretchSharesItsNumber() {
		var s = Level9ChunkGenerator.column(SEED, 3, 20, false).street();
		assertEquals(Level9Exits.houseNumber(s, 0, true), Level9Exits.houseNumber(s, 5, true));
		assertTrue(Level9Exits.houseNumber(s, 0, false) != Level9Exits.houseNumber(s, 5, false));
	}
}
