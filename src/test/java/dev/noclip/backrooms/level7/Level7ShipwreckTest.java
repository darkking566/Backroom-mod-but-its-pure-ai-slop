package dev.noclip.backrooms.level7;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.noclip.backrooms.props.BigPropBlock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** B22 the Sunken Colossus: its layout holds together, and the generator draws it. */
class Level7ShipwreckTest {
	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void twelveSeparateSpots() {
		assertEquals(12, Level7Shipwreck.ZONES.size());
		var ids = new HashSet<String>();
		for (var z : Level7Shipwreck.ZONES) assertTrue(ids.add(z.id()), z.id());
		for (int i = 0; i < 12; i++) {
			for (int j = i + 1; j < 12; j++) {
				assertFalse(Level7Shipwreck.ZONES.get(i).overlaps(Level7Shipwreck.ZONES.get(j)), i + " overlaps " + j);
			}
		}
		for (var r : Level7Shipwreck.ROOMS) {
			assertNotNull(Level7Shipwreck.zone((r.minX() + r.maxX()) / 2.0, (r.minY() + r.maxY()) / 2.0, (r.minZ() + r.maxZ()) / 2.0));
		}
	}

	@Test
	void roomsInsideTheHullAndPiecesInsideTheRooms() {
		for (var r : Level7Shipwreck.ROOMS) {
			for (int x = r.minX(); x <= r.maxX(); x++) {
				for (int y = r.minY(); y <= r.maxY(); y++) {
					for (int z = r.minZ(); z <= r.maxZ(); z++) {
						assertNotEquals(Level7Shipwreck.Part.OUTSIDE, Level7Shipwreck.part(x, y, z), r.scene() + " at " + x + "," + y + "," + z);
					}
				}
			}
		}
		for (var p : Level7Shipwreck.ROOM_PIECES) {
			for (int part = 0; part < p.piece().cells(); part++) {
				BlockPos c = BigPropBlock.cell(p.piece().width, p.piece().depth, new BlockPos(p.x(), p.y(), p.z()), p.facing(), part);
				var room = Level7Shipwreck.room(c.getX(), c.getY(), c.getZ());
				assertNotNull(room, p.piece() + " cell " + c);
				assertFalse(room.wall(c.getX(), c.getY(), c.getZ()), p.piece() + " in the wall at " + c);
			}
		}
	}

	@Test
	void oneWreckInEveryFiveByFive() {
		for (long seed = 1; seed <= 20; seed++) {
			for (int sx = -3; sx <= 3; sx++) {
				for (int sz = -3; sz <= 3; sz++) {
					int n = 0;
					for (int rx = sx * 5; rx < sx * 5 + 5; rx++) {
						for (int rz = sz * 5; rz < sz * 5 + 5; rz++) {
							if (!Level7Shipwreck.isShipwreckRegion(seed, rx, rz)) continue;
							n++;
							assertFalse(rx == 0 && rz == 0 || Level7Layout.isRingRegion(rx, rz));
							assertNull(Level7Layout.island(seed, rx, rz));
							assertNull(Level7Layout.gravityZone(seed, rx, rz));
							assertNull(Level7Layout.boneLedge(seed, rx, rz));
							assertNull(Level7Layout.exitSite(seed, rx, rz));
						}
					}
					assertEquals(1, n, "seed " + seed + " block " + sx + "," + sz);
				}
			}
			assertNotNull(Level7Shipwreck.nearest(seed));
		}
	}

	/** No cabin, piece or debris ever closes the passage through the bulkhead doors, in any wreck. */
	@Test
	void theBulkheadPassageStaysOpen() {
		var m = Level7LayoutTest.standIn();
		for (long seed = 1; seed <= 4; seed++) {
			int[] r = Level7Shipwreck.nearest(seed);
			int x0 = r[0] * Level7Layout.REGION_SIZE, z0 = r[1] * Level7Layout.REGION_SIZE;
			for (int lx = 0; lx < Level7Layout.REGION_SIZE; lx++) {
				for (int y = 8; y < 150; y++) {
					double n = Level7Shipwreck.across(lx, y);
					if (n < -9 || n > -5) continue;
					for (int lz = Level7Shipwreck.CZ - 1; lz <= Level7Shipwreck.CZ + 1; lz++) {
						if (Level7Shipwreck.part(lx, y, lz) != Level7Shipwreck.Part.INSIDE || Level7Shipwreck.room(lx, y, lz) != null) continue;
						assertEquals(-1, Level7Shipwreck.slotAt(lx, y, lz), "a cabin in the passage at " + lx + "," + y + "," + lz);
						var s = Level7ChunkGenerator.blockAt(m, seed, x0 + lx, y, z0 + lz);
						assertTrue(s.is(Blocks.WATER) || s.isAir(), "passage blocked by " + s + " at " + lx + "," + y + "," + lz + " seed " + seed);
					}
				}
			}
		}
	}

	/** Two wrecks in one world are not furnished alike. */
	@Test
	void wrecksDiffer() {
		long seed = 3L;
		int[] a = Level7Shipwreck.nearest(seed);
		int bx = a[0] + 5, bz = a[1];
		while (!Level7Shipwreck.isShipwreckRegion(seed, bx, bz)) bz++;
		int same = 0;
		for (int i = 0; i < Level7Shipwreck.CABINS.size(); i++) {
			if (Level7Shipwreck.cabinKind(seed, a[0], a[1], i) == Level7Shipwreck.cabinKind(seed, bx, bz, i)) same++;
		}
		assertTrue(same < Level7Shipwreck.CABINS.size() * 2 / 3, "cabins alike in " + same + " of " + Level7Shipwreck.CABINS.size());
	}

	@Test
	void generatorDrawsTheWreck() {
		long seed = 7L;
		int[] r = Level7Shipwreck.nearest(seed);
		int x0 = r[0] * Level7Layout.REGION_SIZE, z0 = r[1] * Level7Layout.REGION_SIZE;
		var m = Level7LayoutTest.standIn();
		assertTrue(Level7ChunkGenerator.blockAt(m, seed, x0 + 33, 130, z0 + 80).isAir(), "inside the bridge");
		assertTrue(Level7ChunkGenerator.blockAt(m, seed, x0 + 30, 128, z0 + 97).is(Blocks.CHISELED_STONE_BRICKS), "boarding platform");
		assertTrue(Level7ChunkGenerator.blockAt(m, seed, x0 + 30, 129, z0 + 93).isAir(), "boarding door");
		assertTrue(Level7ChunkGenerator.blockAt(m, seed, x0 + 30, 129, z0 + 87).isAir(), "the bridge's side door");
		assertTrue(Level7ChunkGenerator.blockAt(m, seed, x0 + 44, 114, z0 + 78).is(Blocks.WATER), "banquet hall under its waterline");
		assertTrue(Level7ChunkGenerator.blockAt(m, seed, x0 + 44, 120, z0 + 78).isAir(), "banquet hall's air pocket");
		assertTrue(Level7ChunkGenerator.blockAt(m, seed, x0 + 124, 18, z0 + 78).isAir(), "captain's cabin is dry");
		assertTrue(Level7ChunkGenerator.blockAt(m, seed, x0 + 120, 15, z0 + 80).is(Blocks.WATER), "the hole up into the cabin");
		assertTrue(Level7ChunkGenerator.blockAt(m, seed, x0 + 128, 16, z0 + 80).is(Blocks.GOLD_BLOCK), "the captain's safe");
		assertTrue(Level7ChunkGenerator.blockAt(m, seed, x0 + Level7Shipwreck.VALVE_X, Level7Shipwreck.VALVE_Y, z0 + Level7Shipwreck.VALVE_Z)
				.is(Blocks.EMERALD_BLOCK), "the drain valve");
		assertTrue(Level7ChunkGenerator.blockAt(m, seed, x0 + 60, 100, z0 + 80).is(Blocks.WATER), "flooded hull between the rooms");
		int shell = 0;
		for (int z = 60; z <= 100; z++) if (Level7ChunkGenerator.blockAt(m, seed, x0 + 60, 100, z0 + z).is(Blocks.IRON_BLOCK)) shell++;
		assertTrue(shell >= 2, "hull plates either side");
		assertTrue(Level7Layout.columnTop(seed, x0 + 40, z0 + 80) >= 170, "room for the mast");
	}

	@Test
	void allCustomLevel7SoundsExistAndAreValidOgg() throws Exception {
		Path resRoot = Path.of("src/main/resources/assets/noclip_backrooms");
		var json = JsonParser.parseString(Files.readString(resRoot.resolve("sounds.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		String[] keys = {"air_horn", "hatch_shriek", "hull_knock", "abyss_call", "deep_ambient",
				"pressure_ring", "valve_turn", "safe_open", "thing_roar", "thing_snap", "phonograph",
				"ocean_swell", "thing_wake", "mirror_eerie", "mirror_shatter"};
		var referencedFiles = new HashSet<String>();
		for (String key : keys) {
			String fullKey = "l7_sfx_" + key;
			assertTrue(json.has(fullKey), "Missing sounds.json key " + fullKey);
			var sounds = json.getAsJsonObject(fullKey).getAsJsonArray("sounds");
			assertTrue(sounds.size() >= 5, "Expected >= 5 multi-variant clips for " + fullKey + ", got " + sounds.size());
			for (var el : sounds) {
				String name = el.getAsJsonObject().get("name").getAsString();
				String rel = name.replace("noclip_backrooms:", "");
				Path ogg = resRoot.resolve("sounds/" + rel + ".ogg");
				assertTrue(Files.isRegularFile(ogg) && Files.size(ogg) > 2048, "Missing or empty ogg: " + ogg);
				try (var in = Files.newInputStream(ogg)) {
					byte[] hdr = in.readNBytes(4);
					assertEquals(4, hdr.length, "Short header for " + ogg);
					assertTrue(hdr[0] == 'O' && hdr[1] == 'g' && hdr[2] == 'g' && hdr[3] == 'S', "Invalid OggS header in " + ogg);
				}
				assertTrue(rel.startsWith("level7/"), "Unexpected sound path for " + fullKey + ": " + rel);
				referencedFiles.add(rel.substring("level7/".length()) + ".ogg");
			}
		}
		try (var stream = Files.list(resRoot.resolve("sounds/level7"))) {
			stream.filter(Files::isRegularFile)
					.map(p -> p.getFileName().toString())
					.forEach(name -> assertTrue(referencedFiles.contains(name), "Orphaned sound file in sounds/level7/: " + name));
		}
	}

	@Test
	void mirrorReflectionFacesAndMathAreValid() throws Exception {
		Path texDir = Path.of("src/main/resources/assets/noclip_backrooms/textures/entity/level7");
		for (int i = 0; i < 4; i++) {
			Path face = texDir.resolve("l7_mirror_face_" + i + ".png");
			assertTrue(Files.isRegularFile(face) && Files.size(face) > 64, "Missing mirror face texture: " + face);
			try (var in = Files.newInputStream(face)) {
				var img = javax.imageio.ImageIO.read(in);
				assertNotNull(img, "Unreadable PNG: " + face);
				assertEquals(64, img.getWidth(), face.toString());
				assertEquals(64, img.getHeight(), face.toString());
			}
		}
		assertEquals(1.60F, Level7Visuals.mirrorLensScale(8.0), 1.0E-4F);
		assertEquals(2.40F, Level7Visuals.mirrorLensScale(60.0), 1.0E-4F);
		assertTrue(Level7Visuals.mirrorLensScale(25.0) > 1.60F && Level7Visuals.mirrorLensScale(25.0) < 2.40F);
		assertEquals(138.5, Level7Visuals.mirrorReachTargetY(176.0, 130.0), 1.0E-4);
		assertEquals(175.5, Level7Visuals.mirrorReachTargetY(176.0, 170.0), 1.0E-4);
		assertEquals(178.5, Level7Visuals.mirrorReachTargetY(176.0, 174.0), 1.0E-4);
	}

	@Test
	void photoSpotRequiresAimingAtSubject() {
		var bridge = Level7Shipwreck.ZONES.get(2);
		Vec3 eye = new Vec3(33.5, 130.5, 79.5);
		Vec3 toHelm = new Vec3(bridge.focusX() - eye.x, bridge.focusY() - eye.y, bridge.focusZ() - eye.z).normalize();
		assertTrue(bridge.aimedAt(eye, toHelm, 20.0), "Looking at bridge helm should match");
		assertFalse(bridge.aimedAt(eye, toHelm.scale(-1.0), 20.0), "Looking away should not match");
		assertFalse(bridge.aimedAt(eye, new Vec3(0, -1, 0), 20.0), "Staring at floor should not match");
	}
}
