package dev.noclip.backrooms.level13;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level13.Level13Scenes.Scene;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * B06: verifies all 7 fixed Level 13 reference scenes (S00..S06) have unique IDs, non-overlapping
 * bounding boxes, and unobstructed camera positions inside their assigned bands and stories.
 * Showcase l13_* BlockState checks run inside the live Fabric registry in Level13ClientTest.
 */
class Level13ScenesTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void allSevenScenesExistAndDoNotOverlap() {
		List<Scene> all = Level13Scenes.all();
		assertEquals(7, all.size(), "expected S00..S06");
		Set<String> ids = new HashSet<>();
		for (int i = 0; i < 7; i++) {
			String id = String.format("S%02d", i);
			assertNotNull(Level13Scenes.byId(id), "missing scene " + id);
		}
		for (int i = 0; i < all.size(); i++) {
			Scene a = all.get(i);
			assertTrue(ids.add(a.id()), "duplicate scene id " + a.id());
			assertTrue(a.minX() <= a.maxX() && a.minZ() <= a.maxZ(), "invalid bbox for " + a.id());
			for (int j = i + 1; j < all.size(); j++) {
				Scene b = all.get(j);
				if (a.band() != b.band() || a.story() != b.story()) continue;
				boolean overlap = a.minX() <= b.maxX() && b.minX() <= a.maxX()
						&& a.minZ() <= b.maxZ() && b.minZ() <= a.maxZ();
				assertFalse(overlap, "scenes overlap: " + a.id() + " vs " + b.id());
			}
		}
	}

	@Test
	void camerasStayInsideBoundsAndHeadroom() {
		for (Scene s : Level13Scenes.all()) {
			int floorY = Level13Plan.floorY(s.story());
			assertEquals(s.band(), Level13Plan.bandAt((int) Math.floor(s.camX())),
					s.id() + " camera X outside declared band " + s.band());
			assertTrue(s.camX() >= s.minX() && s.camX() <= s.maxX() + 1.0,
					s.id() + " camera X outside bbox [" + s.minX() + "," + (s.maxX() + 1) + "]");
			assertTrue(s.camZ() >= s.minZ() && s.camZ() <= s.maxZ() + 1.0,
					s.id() + " camera Z outside bbox [" + s.minZ() + "," + (s.maxZ() + 1) + "]");
			assertTrue(s.camY() > floorY + 1.0 && s.camY() < floorY + 4.0,
					s.id() + " camera Y " + s.camY() + " outside story headroom (" + (floorY + 1) + ".." + (floorY + 4) + ")");
			assertTrue(s.fov() >= 35.0F && s.fov() <= 75.0F, s.id() + " unusual FOV " + s.fov());
		}
	}
}
