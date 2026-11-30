package dev.noclip.backrooms.level0;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level0.FilmNests.Kind;
import org.junit.jupiter.api.Test;

/** Where Level 0's film-store furniture goes: mostly nowhere, a few places full (docs/5-樓層/001-Level0-大廳.md 8.3). */
final class FilmNestsTest {
	private static final long[] SEEDS = {1L, 12345L, -987654321L, 42L, -7L, 2026L, 31337L, 99999L};

	@Test
	void everyStageKeepsOneShowroomSectorAwayFromItsHubAndStairs() {
		for (long seed : SEEDS) {
			for (int stx = -2; stx <= 2; stx++) {
				for (int stz = -2; stz <= 2; stz++) {
					long chosen = FilmNests.showroomSector(seed, stx, stz);
					assertNotEquals(Long.MIN_VALUE, chosen, "no showroom in stage " + stx + "," + stz);
					int sx = (int) (chosen >> 32), sz = (int) chosen;
					assertEquals(stx, Maze.stageCoord(sx));
					assertEquals(stz, Maze.stageCoord(sz));
					assertFalse(FilmNests.isSafeSector(sx, sz), "showroom on a safe hub");
					Maze.Zone zone = Maze.baseZoneForSector(seed, sx, sz);
					assertTrue(zone == Maze.Zone.CLASSIC || zone == Maze.Zone.ARCHES || zone == Maze.Zone.PILLARS
							|| zone == Maze.Zone.CUBICLES || zone == Maze.Zone.CORRIDORS, "showroom in a " + zone + " sector");
					assertEquals(null, StaircasePlan.complexInSector(seed, sx, sz), "showroom over a staircase complex");
				}
			}
		}
	}

	@Test
	void safeSectorsHoldNoFurniture() {
		for (long seed : SEEDS) {
			for (int stx = -1; stx <= 1; stx++) {
				for (int stz = -1; stz <= 1; stz++) {
					int sx = stx * Maze.STAGE_SECTORS + (stx == 0 && stz == 0 ? 0 : 2);
					int sz = stz * Maze.STAGE_SECTORS + (stx == 0 && stz == 0 ? 0 : 2);
					assertTrue(FilmNests.isSafeSector(sx, sz));
					for (int i = 0; i < Maze.SECTOR; i++) {
						for (int j = 0; j < Maze.SECTOR; j++) {
							Kind kind = FilmNests.kindAt(seed, sx * Maze.SECTOR + i, sz * Maze.SECTOR + j);
							assertTrue(kind == null || kind == Kind.SPILL,
									"furniture in a safe hub at sector " + sx + "," + sz + ": " + kind);
						}
					}
				}
			}
		}
	}

	@Test
	void mostOfAStageIsEmptyAndAFewPlacesAreFull() {
		for (long seed : SEEDS) {
			for (int stx = -1; stx <= 1; stx++) {
				for (int stz = -1; stz <= 1; stz++) {
					int showroom = 0, nests = 0, cells = 0;
					int c0x = stx * Maze.STAGE_CELLS, c0z = stz * Maze.STAGE_CELLS;
					for (int cx = c0x; cx < c0x + Maze.STAGE_CELLS; cx++) {
						for (int cz = c0z; cz < c0z + Maze.STAGE_CELLS; cz++) {
							cells++;
							Kind kind = FilmNests.kindAt(seed, cx, cz);
							if (kind == Kind.SHOWROOM) showroom++;
							else if (kind != null) nests++;
						}
					}
					String where = "seed " + seed + " stage " + stx + "," + stz;
					assertTrue(showroom >= 12, "showroom too small, " + where + ": " + showroom);
					assertTrue(nests >= 3 && nests <= 30, "nests (with spills) out of range, " + where + ": " + nests);
					assertTrue((showroom + nests) * 10 <= cells, "more than a tenth of the rooms furnished, " + where);
				}
			}
		}
	}

	@Test
	void theOriginRoomsStayEmpty() {
		for (long seed : SEEDS) {
			for (int cx = -4; cx <= 3; cx++) {
				for (int cz = -4; cz <= 3; cz++) {
					assertNull(FilmNests.kindAt(seed, cx, cz), "furniture by the origin at cell " + cx + "," + cz);
				}
			}
		}
	}
}
