package dev.noclip.backrooms.level7;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.props.BigPropBlock;
import java.util.HashSet;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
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
}
