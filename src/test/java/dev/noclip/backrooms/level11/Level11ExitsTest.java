package dev.noclip.backrooms.level11;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.noclip.backrooms.level11.Level11Exits.Carrier;
import dev.noclip.backrooms.level11.Level11Exits.Exit;
import dev.noclip.backrooms.level11.Level11Exits.Trail;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Cell;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static dev.noclip.backrooms.level11.Level11Layout.GROUND;
import static dev.noclip.backrooms.level11.Level11Layout.P;

/**
 * B19–B20: every way out of 主檔第五節 2 that has a place in the city is found somewhere near the middle, its words are
 * written in both languages, the trail back to Level 10 and the exit street are in the plan, and nothing passive ever
 * happens inside a base.
 */
class Level11ExitsTest {
	/** Cells searched each way from the middle. */
	private static final int R = 30;

	static Set<String> found(long seed) {
		Set<String> out = new HashSet<>();
		for (int i = -R; i <= R; i++) {
			for (int j = -R; j <= R; j++) {
				Cell c = Level11Layout.cell(seed, i, j);
				for (Building b : c.buildings()) {
					String k = Level11Exits.doorKey(seed, b);
					if (k != null) out.add(k);
				}
				if (Level11Exits.thicket(seed, c) != null) out.add("63");
			}
		}
		// the dead city's plazas and manholes lie further out
		for (int i = -70; i <= 70; i += 1) {
			for (int j : new int[] {-70, -60, -55, 55, 60, 70}) {
				Cell c = Level11Layout.cell(seed, i, j);
				if (Level11Exits.unrendered(seed, c)) out.add("75");
			}
		}
		for (int line = -70; line <= 70; line++) {
			for (int k = -90; k <= 90; k++) {
				int z = k * P + P / 2;
				String m = Level11Exits.manhole(seed, line * P, z);
				if (m != null) out.add(m);
				m = Level11Exits.manhole(seed, z, line * P);
				if (m != null) out.add(m);
			}
		}
		// things in the street: the furniture slots of the streets near the middle, as the plan writes them
		for (int line = -12; line <= 12; line++) {
			for (int along = -12 * P; along <= 12 * P; along++) {
				int k = Math.floorMod(along, Level11Streets.LAMP_EVERY);
				if (k != 4 && k != 12) continue;
				for (boolean xLine : new boolean[] {true, false}) {
					int half = Level11Layout.halfWidth(line, xLine, along), sw = Level11Layout.sidewalk(half);
					for (int across : new int[] {-half + sw - 2, half - sw + 1}) {
						int x = xLine ? line * P + across : along, z = xLine ? along : line * P + across;
						int code = Level11Plan.column(seed, x, z).at(GROUND + 1);
						if (code != L11.AIR && !L11.isProp(code) && L11.mat(code).shape == L11.Shape.EXIT) out.add(Level11Exits.clickKey(L11.mat(code)));
					}
				}
			}
		}
		for (int z = -12 * P; z <= 12 * P; z++) {
			if (!Level11Exits.canalValve(z)) continue;
			int code = Level11Plan.column(seed, Level11Layout.CANAL_AT * P - 9, z).at(GROUND + 1);
			if (code != L11.AIR && !L11.isProp(code) && L11.mat(code) == L11.Mat.EXIT_VALVE) out.add("119");
		}
		// Beta base's sign
		Level11LayoutTest.BoxSink beta = Level11BasesTest.plan(seed, Level11Bases.Base.BETA);
		for (int x = beta.x0; x <= beta.x1; x++) {
			for (int z = beta.z0; z <= beta.z1; z++) {
				int code = beta.at(x, GROUND + 1, z);
				if (code != L11.AIR && !L11.isProp(code) && L11.mat(code) == L11.Mat.EXIT_SIGN) out.add("115");
			}
		}
		for (Trail t : Level11Exits.trails(seed)) out.add(t.key());
		return out;
	}

	@Test
	void everyPlacedExitIsSomewhere() {
		for (long seed : Level11LayoutTest.SEEDS) {
			Set<String> got = found(seed);
			for (Exit e : Level11Exits.TABLE.values()) {
				if (e.carrier() == Carrier.PASSIVE || e.carrier() == Carrier.STAY) continue;
				assertTrue(got.contains(e.key()), "no " + e.carrier() + " to Level " + e.key() + " anywhere near the middle (seed " + seed + ")");
			}
		}
	}

	@Test
	void everyHintIsWrittenInBothLanguages() throws Exception {
		for (String lang : new String[] {"en_us", "zh_tw"}) {
			JsonObject json = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/noclip_backrooms/lang/" + lang + ".json"))).getAsJsonObject();
			for (Exit e : Level11Exits.TABLE.values()) {
				if (e.hint()) assertTrue(json.has("graffiti.noclip_backrooms.exit.l11." + e.key()), lang + " has no words by the way to " + e.key());
				if (e.carrier() == Carrier.PASSIVE) assertTrue(json.has("message.noclip_backrooms.l11.omen." + e.key()), lang + " has no warning for " + e.key());
			}
			for (String k : new String[] {"exit_street", "memorial"}) assertTrue(json.has("graffiti.noclip_backrooms.exit.l11." + k), lang + ": " + k);
		}
	}

	/** B20's pass line: a passive exit never takes anyone from inside a base. */
	@Test
	void nothingPassiveInsideABase() {
		for (long seed : Level11LayoutTest.SEEDS) {
			for (Level11Bases.Base base : Level11Bases.Base.values()) {
				Cell c = Level11Layout.cell(seed, base.i, base.j);
				for (int x = c.x0(); x <= c.x1(); x++) {
					for (int z = c.z0(); z <= c.z1(); z++) assertTrue(!Level11Exits.passiveAllowed(x, z), base + " at " + x + "," + z);
				}
			}
		}
		assertTrue(Level11Exits.passiveAllowed(-200, 900), "passive exits happen nowhere");
	}

	@Test
	void theTrailBackToTenTurnsToDirt() {
		for (long seed : Level11LayoutTest.SEEDS) {
			Trail t = Level11Exits.trailTo10(seed);
			int[] in = Level11Places.landing(seed, "10");
			assertNotNull(in);
			assertTrue(Math.abs(in[0] - t.line() * P) <= 12, "the trail starts off Level 10's road: " + t + " vs " + in[0]);
			assertEquals(400, t.length());
			assertEquals(L11.Mat.ASPHALT_CRACKED, L11.mat(Level11Plan.column(seed, t.line() * P, t.z0() + 10).at(GROUND)));
			assertEquals(L11.Mat.SOIL, L11.mat(Level11Plan.column(seed, t.line() * P, t.z0() + 300).at(GROUND)));
		}
	}

	@Test
	void theExitStreetIsBarricaded() {
		int[] b = Level11Exits.streetBox();
		for (long seed : Level11LayoutTest.SEEDS) {
			for (int z : new int[] {b[1], b[3]}) {
				for (int x = b[0]; x <= b[2]; x++) {
					int code = Level11Plan.column(seed, x, z).at(GROUND + 1);
					assertTrue(code != L11.AIR, "a gap in the barricade at " + x + "," + z + " (seed " + seed + ")");
				}
			}
			// both sides of it are exit buildings
			for (int j = Level11Exits.STREET_J0; j < Level11Exits.STREET_J1; j++) {
				for (int i : new int[] {Level11Exits.STREET_LINE - 1, Level11Exits.STREET_LINE}) {
					for (Building bd : Level11Layout.cell(seed, i, j).buildings()) {
						if (!bd.shell()) assertNotNull(Level11Exits.doorKey(seed, bd), "an ordinary building on the exit street: " + bd);
					}
				}
			}
		}
	}

	@Test
	void openManholesAreShafts() {
		for (long seed : Level11LayoutTest.SEEDS) {
			int n = 0;
			for (int line = -70; line <= 70 && n < 5; line++) {
				for (int k = 47; k <= 90 && n < 5; k++) {
					int x = line * P, z = k * P + P / 2;
					if (Level11Exits.manhole(seed, x, z) == null) continue;
					Level11Plan.ColumnSink c = Level11Plan.column(seed, x, z);
					assertEquals(L11.AIR, c.at(GROUND), "manhole capped at " + x + "," + z);
					assertEquals(L11.AIR, c.at(GROUND - Level11Exits.SHAFT), "shaft too shallow at " + x + "," + z);
					assertTrue(c.at(GROUND - Level11Exits.SHAFT - 1) != L11.AIR, "bottomless at " + x + "," + z);
					n++;
				}
			}
			assertTrue(n > 0, "no open manhole in the dead city (seed " + seed + ")");
		}
	}
}
