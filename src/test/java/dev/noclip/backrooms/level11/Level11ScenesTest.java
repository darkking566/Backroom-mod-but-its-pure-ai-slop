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
				for (int i = s.i(); i <= s.i() + s.spanI(); i++) {
					for (int j = s.j(); j <= s.j() + s.spanJ(); j++) {
						assertTrue(ownCells.add(i + "," + j), "overlapping ownCell for " + s.id());
						assertNull(Level11Bases.at(i, j), s.id() + " collides with base");
						assertFalse(Level11Exits.onExitStreet(i, j), s.id() + " collides with exit street");
						// a span may straddle a canal (W04) but the canal stays, full width
						if (Level11Layout.canalLine(i) && i > s.i() && Level11Layout.ring(i * Level11Layout.P, j * Level11Layout.P + Level11Layout.P / 2) != Level11Layout.Ring.DEAD) {
							assertEquals(11, Level11Layout.halfWidth(i, true, j * Level11Layout.P + Level11Layout.P / 2), s.id() + " swallows a canal");
						}
					}
				}
			}
		}
	}

	@Test
	void everySceneBordersStreetsAndBuildsCleanly() {
		for (long seed : Level11LayoutTest.SEEDS) {
			for (Scene s : Level11Scenes.all()) {
				Cell c = Level11Layout.cell(seed, s.i(), s.j());
				int[] box = s.ownCell() ? Level11Scenes.box(s) : new int[] {c.x0(), c.z0(), c.x1(), c.z1()};
				// Four borders of the scene's ground lie on streets (a scene over several cells: its outer borders)
				int midX = (box[0] + box[2]) / 2, midZ = (box[1] + box[3]) / 2;
				assertTrue(Level11Streets.spot(box[0] - 1, midZ).street(), s.id() + " west border not street");
				assertTrue(Level11Streets.spot(box[2] + 1, midZ).street(), s.id() + " east border not street");
				assertTrue(Level11Streets.spot(midX, box[1] - 1).street(), s.id() + " north border not street");
				assertTrue(Level11Streets.spot(midX, box[3] + 1).street(), s.id() + " south border not street");
				assertFalse(Level11Streets.spot(midX, midZ).street() && (s.spanI() > 0 || s.spanJ() > 0), s.id() + " street left inside a span");

				for (int k = 0; k < c.buildings().size(); k++) {
					Building b = c.buildings().get(k);
					assertTrue(b.x0() >= box[0] && b.x1() <= box[2] && b.z0() >= box[1] && b.z1() <= box[3],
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
				Level11LayoutTest.BoxSink around = new Level11LayoutTest.BoxSink(cx - 4, cz - 4, cx + 4, cz + 4);
				Level11Plan.fill(seed, around);
			}
		}
	}
}
