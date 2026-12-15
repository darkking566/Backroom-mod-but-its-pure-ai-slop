package dev.noclip.backrooms.level11;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Cell;
import dev.noclip.backrooms.level11.Level11Scenes.Scene;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** B23–B25: all 27 reference scenes (W01–W20, F01–F07) have stable, non-overlapping cells bounded by streets and real interiors. */
class Level11ScenesTest {
	@Test
	void allTwentySevenScenesAreRegisteredAndNonOverlapping() {
		List<Scene> all = Level11Scenes.all();
		assertEquals(27, all.size(), "expected W01..W20 + F01..F07");
		Set<String> ids = new HashSet<>();
		Set<String> ownCells = new HashSet<>();
		for (int k = 1; k <= 20; k++) assertNotNull(Level11Scenes.standard(String.format("W%02d", k)), "missing W" + k);
		for (int k = 1; k <= 7; k++) assertNotNull(Level11Scenes.standard(String.format("F%02d", k)), "missing F" + k);
		for (Scene s : all) {
			assertTrue(ids.add(s.id()), "duplicate scene id " + s.id());
			if (s.ownCell()) {
				assertTrue(ownCells.add(s.i() + "," + s.j()), "overlapping ownCell for " + s.id());
				assertNull(Level11Bases.at(s.i(), s.j()), s.id() + " collides with base");
				assertFalse(Level11Exits.onExitStreet(s.i(), s.j()), s.id() + " collides with exit street");
			}
		}
	}

	@Test
	void everySceneBordersStreetsAndBuildsCleanly() {
		for (long seed : Level11LayoutTest.SEEDS) {
			for (Scene s : Level11Scenes.all()) {
				Cell c = Level11Layout.cell(seed, s.i(), s.j());
				// Four borders of the cell lie on streets
				int midX = (c.x0() + c.x1()) / 2, midZ = (c.z0() + c.z1()) / 2;
				assertTrue(Level11Streets.spot(c.x0() - 1, midZ).street(), s.id() + " west border not street");
				assertTrue(Level11Streets.spot(c.x1() + 1, midZ).street(), s.id() + " east border not street");
				assertTrue(Level11Streets.spot(midX, c.z0() - 1).street(), s.id() + " north border not street");
				assertTrue(Level11Streets.spot(midX, c.z1() + 1).street(), s.id() + " south border not street");

				for (int k = 0; k < c.buildings().size(); k++) {
					Building b = c.buildings().get(k);
					assertTrue(b.x0() >= c.x0() && b.x1() <= c.x1() && b.z0() >= c.z0() && b.z1() <= c.z1(),
							s.id() + " building out of cell: " + b);
					assertTrue(b.roofY() + 5 <= Level11Layout.MAX_Y, s.id() + " building too tall: " + b);
					assertFalse(b.shell(), s.id() + " scene building must have interiors: " + b);
					for (int m = k + 1; m < c.buildings().size(); m++) {
						Building o = c.buildings().get(m);
						boolean overlap = b.x0() <= o.x1() && o.x0() <= b.x1() && b.z0() <= o.z1() && o.z0() <= b.z1();
						assertFalse(overlap, s.id() + " overlapping buildings");
					}
				}
				// Verify plan fill succeeds on a small box around the camera
				double[] cam = s.camera(seed);
				int cx = (int) Math.floor(cam[0]), cz = (int) Math.floor(cam[2]);
				Level11LayoutTest.BoxSink box = new Level11LayoutTest.BoxSink(cx - 4, cz - 4, cx + 4, cz + 4);
				Level11Plan.fill(seed, box);
			}
		}
	}
}
