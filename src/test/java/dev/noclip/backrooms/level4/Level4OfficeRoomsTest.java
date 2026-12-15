package dev.noclip.backrooms.level4;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level4.Level4Layout.Tile;
import dev.noclip.backrooms.level4.Level4OfficeRooms.Piece;
import dev.noclip.backrooms.level4.Level4OfficeRooms.Placement;
import dev.noclip.backrooms.level4.Level4Plan.Edge;
import dev.noclip.backrooms.level4.Level4Plan.RoomBox;
import dev.noclip.backrooms.level4.Level4Plan.ZoneKind;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class Level4OfficeRoomsTest {

	@Test
	void allNineOfficeRoomsAndAllThreeVariantsGenerateCleanly() {
		boolean[] meetingVars = new boolean[3];
		boolean[] cubicleVars = new boolean[3];
		boolean[] restroomVars = new boolean[3];
		boolean[] breakroomVars = new boolean[3];
		boolean[] receptionVars = new boolean[3];
		boolean[] archiveVars = new boolean[3];
		boolean[] managerVars = new boolean[3];
		boolean[] serverVars = new boolean[3];
		boolean[] janitorVars = new boolean[3];

		for (long seed = 1; seed <= 12; seed++) {
			for (int rx = -1; rx <= 1; rx++) {
				for (int rz = -1; rz <= 1; rz++) {
					Level4Plan plan = Level4Plan.of(seed, rx, rz);
					if (plan.hasAtriumZero) continue;
					for (RoomBox room : plan.rooms) {
						if (!Level4OfficeRooms.isOfficeZone(room.kind())) continue;
						int v = Level4OfficeRooms.variant(seed, rx, rz, room);
						int x0 = rx * Level4Plan.SIZE + room.i() * Level4Plan.CELL;
						int z0 = rz * Level4Plan.SIZE + room.j() * Level4Plan.CELL;
						int rw = room.w() * Level4Plan.CELL, rd = room.h() * Level4Plan.CELL;

						switch (room.kind()) {
							case MEETING_ROOM -> {
								meetingVars[v] = true;
								verifyMeetingRoom(seed, plan, room, x0, z0, rw, rd);
							}
							case CUBICLE_FARM -> {
								cubicleVars[v] = true;
								verifyCubicleFarm(seed, plan, room, x0, z0, rw, rd);
							}
							case RESTROOM -> {
								restroomVars[v] = true;
								verifyRestroom(seed, plan, room, x0, z0, rw, rd);
							}
							case BREAKROOM -> {
								breakroomVars[v] = true;
								verifyBreakroom(seed, plan, room, x0, z0, rw, rd);
							}
							case RECEPTION_LOBBY -> {
								receptionVars[v] = true;
								verifyReceptionLobby(seed, rx, rz, plan, room, x0, z0, rw, rd);
							}
							case ARCHIVE_ROOM -> {
								archiveVars[v] = true;
								verifyArchiveRoom(seed, plan, room, x0, z0, rw, rd);
							}
							case MANAGER_OFFICE -> {
								managerVars[v] = true;
								verifyManagerOffice(seed, plan, room, x0, z0, rw, rd);
							}
							case SERVER_ROOM -> {
								serverVars[v] = true;
								verifyServerRoom(seed, plan, room, x0, z0, rw, rd);
							}
							case JANITOR_CLOSET -> {
								janitorVars[v] = true;
								verifyJanitorCloset(seed, plan, room, x0, z0, rw, rd);
							}
							default -> {}
						}
					}
				}
			}
		}

		for (int v = 0; v < 3; v++) {
			assertTrue(meetingVars[v], "Missing MEETING_ROOM variant " + v);
			assertTrue(cubicleVars[v], "Missing CUBICLE_FARM variant " + v);
			assertTrue(restroomVars[v], "Missing RESTROOM variant " + v);
			assertTrue(breakroomVars[v], "Missing BREAKROOM variant " + v);
			assertTrue(receptionVars[v], "Missing RECEPTION_LOBBY variant " + v);
			assertTrue(archiveVars[v], "Missing ARCHIVE_ROOM variant " + v);
			assertTrue(managerVars[v], "Missing MANAGER_OFFICE variant " + v);
			assertTrue(serverVars[v], "Missing SERVER_ROOM variant " + v);
			assertTrue(janitorVars[v], "Missing JANITOR_CLOSET variant " + v);
		}
	}

	private static void verifyMeetingRoom(long seed, Level4Plan plan, RoomBox room, int x0, int z0, int rw, int rd) {
		boolean hasBoardOrScreen = false;
		boolean hasTable = false;
		for (int rlx = 1; rlx < rw; rlx++) {
			for (int rlz = 1; rlz < rd; rlz++) {
				int x = x0 + rlx, z = z0 + rlz;
				Tile tile = Level4Layout.tile(seed, x, z);
				if (Level4OfficeRooms.nearDoor(plan, room, rlx, rlz)) {
					assertNull(Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 1, z, tile),
							"Meeting doorway blocked at floor+1");
					assertNull(Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 2, z, tile),
							"Meeting doorway blocked at floor+2");
				}
				Placement b1 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 1, z, tile);
				Placement b2 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 2, z, tile);
				if (b1 != null && b1.piece() == Piece.CONFERENCE_TABLE) hasTable = true;
				if (b2 != null && (b2.piece() == Piece.WHITEBOARD || b2.piece() == Piece.PROJECTOR_SCREEN)) {
					hasBoardOrScreen = true;
				}
			}
		}
		assertTrue(hasBoardOrScreen, "Meeting room missing whiteboard/projector screen in " + room);
		assertTrue(hasTable, "Meeting room missing conference table in " + room);
	}

	private static void verifyCubicleFarm(long seed, Level4Plan plan, RoomBox room, int x0, int z0, int rw, int rd) {
		boolean hasPanel = false;
		boolean hasDesk = false;
		for (int rlx = 1; rlx < rw; rlx++) {
			for (int rlz = 1; rlz < rd; rlz++) {
				int x = x0 + rlx, z = z0 + rlz;
				Tile tile = Level4Layout.tile(seed, x, z);
				Placement b1 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 1, z, tile);
				if (b1 != null && b1.piece() == Piece.CUBICLE_PANEL) hasPanel = true;
				if (b1 != null && b1.piece() == Piece.WORKSTATION_DESK) hasDesk = true;
			}
		}
		assertTrue(hasPanel, "Cubicle farm missing thin cubicle panels in " + room);
		assertTrue(hasDesk, "Cubicle farm missing workstation desks in " + room);
	}

	private static void verifyRestroom(long seed, Level4Plan plan, RoomBox room, int x0, int z0, int rw, int rd) {
		// Restrooms must never touch OUTSIDE or have glass/windows on perimeter
		Set<Edge> edges = EnumSet.noneOf(Edge.class);
		for (int a = room.i(); a < room.i() + room.w(); a++) {
			for (int b = room.j(); b < room.j() + room.h(); b++) {
				int c = Level4Plan.cell(a, b);
				for (int d = 0; d < 4; d++) {
					Edge e = plan.edge(c, d);
					edges.add(e);
					int ni = a + Level4Plan.DX[d], nj = b + Level4Plan.DZ[d];
					if (Level4Plan.inside(ni, nj)) {
						assertFalse(plan.zones[Level4Plan.cell(ni, nj)] == ZoneKind.OUTSIDE,
								"Restroom must stay interior and never border OUTSIDE");
					}
				}
			}
		}
		assertFalse(edges.contains(Edge.GLASS_WALL), "Restroom must never have glass walls");
		assertTrue(edges.contains(Edge.DOOR), "Restroom must have at least one entrance door");

		boolean hasTileFloor = false, hasSink = false, hasToilet = false;
		for (int rlx = 1; rlx < rw; rlx++) {
			for (int rlz = 1; rlz < rd; rlz++) {
				int x = x0 + rlx, z = z0 + rlz;
				Tile tile = Level4Layout.tile(seed, x, z);
				if (Level4OfficeRooms.floorPiece(seed, x, z, tile) == Piece.TILE_FLOOR) hasTileFloor = true;
				if (Level4OfficeRooms.nearDoor(plan, room, rlx, rlz)) {
					assertNull(Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 1, z, tile),
							"Restroom doorway blocked at floor+1");
					assertNull(Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 2, z, tile),
							"Restroom doorway blocked at floor+2");
				}
				Placement b1 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 1, z, tile);
				if (b1 != null && b1.piece() == Piece.SINK_VANITY) hasSink = true;
				if (b1 != null && b1.piece() == Piece.TOILET) hasToilet = true;
			}
		}
		assertTrue(hasTileFloor, "Restroom missing porcelain tile floor");
		assertTrue(hasSink, "Restroom missing sink vanity");
		assertTrue(hasToilet, "Restroom missing toilet");
	}

	private static void verifyBreakroom(long seed, Level4Plan plan, RoomBox room, int x0, int z0, int rw, int rd) {
		boolean hasLino = false, hasCounter = false, hasSink = false, hasFridge = false, hasCoffee = false, hasSeating = false;
		for (int rlx = 1; rlx < rw; rlx++) {
			for (int rlz = 1; rlz < rd; rlz++) {
				int x = x0 + rlx, z = z0 + rlz;
				Tile tile = Level4Layout.tile(seed, x, z);
				if (Level4OfficeRooms.floorPiece(seed, x, z, tile) == Piece.LINOLEUM_FLOOR) hasLino = true;
				assertDoorwayClear(seed, plan, room, x, z, rlx, rlz, tile, "Breakroom");
				Placement b1 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 1, z, tile);
				Placement b2 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 2, z, tile);
				if (b1 != null) {
					if (b1.piece() == Piece.KITCHEN_COUNTER) hasCounter = true;
					if (b1.piece() == Piece.KITCHEN_SINK) hasSink = true;
					if (b1.piece() == Piece.FRIDGE) hasFridge = true;
					if (b1.piece() == Piece.BREAKROOM_TABLE || b1.piece() == Piece.LOBBY_SOFA) hasSeating = true;
				}
				if (b2 != null && b2.piece() == Piece.COFFEE_MAKER) hasCoffee = true;
			}
		}
		assertTrue(hasLino, "Breakroom missing linoleum tile floor");
		assertTrue(hasCounter, "Breakroom missing kitchen counter");
		assertTrue(hasSink, "Breakroom missing kitchen sink");
		assertTrue(hasFridge, "Breakroom missing refrigerator");
		assertTrue(hasCoffee, "Breakroom missing coffee maker");
		assertTrue(hasSeating, "Breakroom missing breakroom table or sofa");
	}

	private static void verifyReceptionLobby(long seed, int rx, int rz, Level4Plan plan, RoomBox room, int x0, int z0, int rw, int rd) {
		boolean hasTile = false, hasDesk = false, hasLogo = false, hasDir = false, hasSofa = false;
		for (int rlx = 1; rlx < rw; rlx++) {
			for (int rlz = 1; rlz < rd; rlz++) {
				int x = x0 + rlx, z = z0 + rlz;
				Tile tile = Level4Layout.tile(seed, x, z);
				if (Level4OfficeRooms.floorPiece(seed, x, z, tile) == Piece.LOBBY_TILE) hasTile = true;
				assertDoorwayClear(seed, plan, room, x, z, rlx, rlz, tile, "Reception");
				Placement b1 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 1, z, tile);
				Placement b2 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 2, z, tile);
				if (b1 != null) {
					if (b1.piece() == Piece.RECEPTION_DESK) hasDesk = true;
					if (b1.piece() == Piece.LOBBY_SOFA) hasSofa = true;
				}
				if (b2 != null) {
					if (b2.piece() == Piece.COMPANY_LOGO) hasLogo = true;
					if (b2.piece() == Piece.DIRECTORY_BOARD) hasDir = true;
				}
			}
		}
		assertTrue(hasTile, "Reception lobby missing terrazzo lobby tile");
		assertTrue(hasDesk, "Reception lobby missing reception desk");
		assertTrue(hasLogo, "Reception lobby missing company logo sign");
		assertTrue(hasDir, "Reception lobby missing floor directory board at seed=" + seed + " rx=" + rx + " rz=" + rz + " " + room);
		assertTrue(hasSofa, "Reception lobby missing waiting sofa");
	}

	private static void verifyArchiveRoom(long seed, Level4Plan plan, RoomBox room, int x0, int z0, int rw, int rd) {
		boolean hasShelf = false, hasCabinet = false, hasShredderOrCopier = false;
		for (int rlx = 1; rlx < rw; rlx++) {
			for (int rlz = 1; rlz < rd; rlz++) {
				int x = x0 + rlx, z = z0 + rlz;
				Tile tile = Level4Layout.tile(seed, x, z);
				assertDoorwayClear(seed, plan, room, x, z, rlx, rlz, tile, "Archive");
				Placement b1 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 1, z, tile);
				if (b1 != null) {
					if (b1.piece() == Piece.ARCHIVE_SHELF) hasShelf = true;
					if (b1.piece() == Piece.FILING_CABINET) hasCabinet = true;
					if (b1.piece() == Piece.PAPER_SHREDDER || b1.piece() == Piece.PHOTOCOPIER) {
						hasShredderOrCopier = true;
					}
				}
			}
		}
		assertTrue(hasShelf, "Archive room missing archive shelves");
		assertTrue(hasCabinet, "Archive room missing steel filing cabinets");
		assertTrue(hasShredderOrCopier, "Archive room missing shredder or photocopier");
	}

	private static void verifyManagerOffice(long seed, Level4Plan plan, RoomBox room, int x0, int z0, int rw, int rd) {
		boolean hasCarpet = false, hasDesk = false, hasChair = false, hasBooks = false, hasDiploma = false, hasLamp = false;
		for (int rlx = 1; rlx < rw; rlx++) {
			for (int rlz = 1; rlz < rd; rlz++) {
				int x = x0 + rlx, z = z0 + rlz;
				Tile tile = Level4Layout.tile(seed, x, z);
				if (Level4OfficeRooms.floorPiece(seed, x, z, tile) == Piece.EXECUTIVE_CARPET) hasCarpet = true;
				assertDoorwayClear(seed, plan, room, x, z, rlx, rlz, tile, "ManagerOffice");
				Placement b1 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 1, z, tile);
				Placement b2 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 2, z, tile);
				if (b1 != null) {
					if (b1.piece() == Piece.EXECUTIVE_DESK) hasDesk = true;
					if (b1.piece() == Piece.EXECUTIVE_CHAIR) hasChair = true;
					if (b1.piece() == Piece.BOOKSHELF) hasBooks = true;
				}
				if (b2 != null) {
					if (b2.piece() == Piece.DIPLOMA_FRAME) hasDiploma = true;
					if (b2.piece() == Piece.DESK_LAMP) hasLamp = true;
				}
			}
		}
		assertTrue(hasCarpet, "Manager office missing executive carpet");
		assertTrue(hasDesk, "Manager office missing executive desk");
		assertTrue(hasChair, "Manager office missing executive chair");
		assertTrue(hasBooks, "Manager office missing bookshelf");
		assertTrue(hasDiploma, "Manager office missing diploma frame");
		assertTrue(hasLamp, "Manager office missing desk lamp");
	}

	private static void verifyServerRoom(long seed, Level4Plan plan, RoomBox room, int x0, int z0, int rw, int rd) {
		boolean hasRaised = false, hasRack = false, hasUps = false, hasConsole = false, hasTray = false;
		for (int rlx = 1; rlx < rw; rlx++) {
			for (int rlz = 1; rlz < rd; rlz++) {
				int x = x0 + rlx, z = z0 + rlz;
				Tile tile = Level4Layout.tile(seed, x, z);
				if (Level4OfficeRooms.floorPiece(seed, x, z, tile) == Piece.RAISED_FLOOR) hasRaised = true;
				assertDoorwayClear(seed, plan, room, x, z, rlx, rlz, tile, "ServerRoom");
				Placement b1 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 1, z, tile);
				Placement b4 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 4, z, tile);
				if (b1 != null) {
					if (b1.piece() == Piece.SERVER_RACK) hasRack = true;
					if (b1.piece() == Piece.UPS_UNIT) hasUps = true;
					if (b1.piece() == Piece.PATCH_CONSOLE) hasConsole = true;
				}
				if (b4 != null && b4.piece() == Piece.CABLE_TRAY) hasTray = true;
			}
		}
		assertTrue(hasRaised, "Server room missing raised floor");
		assertTrue(hasRack, "Server room missing server racks");
		assertTrue(hasUps, "Server room missing UPS battery units");
		assertTrue(hasConsole, "Server room missing patch console");
		assertTrue(hasTray, "Server room missing overhead cable tray");
	}

	private static void verifyJanitorCloset(long seed, Level4Plan plan, RoomBox room, int x0, int z0, int rw, int rd) {
		boolean hasFloor = false, hasMopSink = false, hasCart = false, hasShelf = false;
		for (int rlx = 1; rlx < rw; rlx++) {
			for (int rlz = 1; rlz < rd; rlz++) {
				int x = x0 + rlx, z = z0 + rlz;
				Tile tile = Level4Layout.tile(seed, x, z);
				if (Level4OfficeRooms.floorPiece(seed, x, z, tile) == Piece.UTILITY_FLOOR) hasFloor = true;
				assertDoorwayClear(seed, plan, room, x, z, rlx, rlz, tile, "JanitorCloset");
				Placement b1 = Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 1, z, tile);
				if (b1 != null) {
					if (b1.piece() == Piece.MOP_SINK) hasMopSink = true;
					if (b1.piece() == Piece.JANITOR_CART) hasCart = true;
					if (b1.piece() == Piece.UTILITY_SHELF) hasShelf = true;
				}
			}
		}
		assertTrue(hasFloor, "Janitor closet missing utility concrete floor");
		assertTrue(hasMopSink, "Janitor closet missing mop sink");
		assertTrue(hasCart, "Janitor closet missing janitor cart");
		assertTrue(hasShelf, "Janitor closet missing utility shelf");
	}

	@Test
	void phase4InteractiveHelpersAreDeterministic() {
		boolean[] seenDiploma = new boolean[3];
		for (int x = -6; x <= 6; x++) {
			for (int z = -6; z <= 6; z++) {
				seenDiploma[Level4OfficeRooms.diplomaVariant(x, z)] = true;
			}
		}
		for (int i = 0; i < 3; i++) {
			assertTrue(seenDiploma[i], "Missing diploma variant " + i);
		}
		Level4Plan plan = Level4Plan.of(42L, 0, 0);
		assertTrue(Level4OfficeRooms.countOfficeRooms(plan) >= 6, "Expected at least 6 office rooms in default plan");
	}

	private static void assertDoorwayClear(long seed, Level4Plan plan, RoomBox room,
			int x, int z, int rlx, int rlz, Tile tile, String label) {
		if (Level4OfficeRooms.nearDoor(plan, room, rlx, rlz)) {
			assertNull(Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 1, z, tile),
					label + " doorway/opening blocked at floor+1");
			assertNull(Level4OfficeRooms.placementAt(seed, x, Level4ChunkGenerator.FLOOR_Y + 2, z, tile),
					label + " doorway/opening blocked at floor+2");
		}
	}
}
