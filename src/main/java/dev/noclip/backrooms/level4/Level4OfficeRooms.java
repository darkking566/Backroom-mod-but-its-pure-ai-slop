package dev.noclip.backrooms.level4;

import static dev.noclip.backrooms.level4.Level4Plan.CELL;
import static dev.noclip.backrooms.level4.Level4Plan.EAST;
import static dev.noclip.backrooms.level4.Level4Plan.N;
import static dev.noclip.backrooms.level4.Level4Plan.NORTH;
import static dev.noclip.backrooms.level4.Level4Plan.SIZE;
import static dev.noclip.backrooms.level4.Level4Plan.SOUTH;
import static dev.noclip.backrooms.level4.Level4Plan.WEST;

import dev.noclip.backrooms.level4.Level4Layout.Kind;
import dev.noclip.backrooms.level4.Level4Layout.Tile;
import dev.noclip.backrooms.level4.Level4OfficeBlocks.OfficePart;
import dev.noclip.backrooms.level4.Level4OfficeBlocks.RoomSignKind;
import dev.noclip.backrooms.level4.Level4Plan.Edge;
import dev.noclip.backrooms.level4.Level4Plan.RoomBox;
import dev.noclip.backrooms.level4.Level4Plan.ZoneKind;
import dev.noclip.backrooms.props.BackroomsProps;
import dev.noclip.backrooms.props.BlenderSinglePropBlock;
import dev.noclip.backrooms.props.MultiPartPropBlock;
import dev.noclip.backrooms.props.PropBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Deterministic Phase 1 + Phase 2 + Phase 3 office-room designer for Level 4:
 * renders 3 variants each of {@link ZoneKind#MEETING_ROOM}, {@link ZoneKind#CUBICLE_FARM},
 * {@link ZoneKind#RESTROOM}, {@link ZoneKind#BREAKROOM}, {@link ZoneKind#RECEPTION_LOBBY},
 * {@link ZoneKind#ARCHIVE_ROOM}, {@link ZoneKind#MANAGER_OFFICE}, {@link ZoneKind#SERVER_ROOM},
 * and {@link ZoneKind#JANITOR_CLOSET}, upgrades open-office cubicles to thin connected panels,
 * and populates matching 3D props on chunk load without ever blocking doorways or archways.
 */
final class Level4OfficeRooms {
	private static final int FLOOR_Y = Level4ChunkGenerator.FLOOR_Y;

	enum Piece {
		NONE,
		TILE_FLOOR,
		LOBBY_TILE,
		LINOLEUM_FLOOR,
		CARPET_DENT,
		WHITEBOARD,
		PROJECTOR_SCREEN,
		CONFERENCE_TABLE,
		BLINDS,
		WALL_CLOCK,
		WATER_COOLER,
		ALMOND_CLUSTER,
		CUBICLE_PANEL,
		WORKSTATION_DESK,
		DESK_PHONE,
		PHOTOCOPIER,
		SINK_VANITY,
		BATHROOM_MIRROR,
		TOILET,
		URINAL,
		STALL_DIVIDER,
		STALL_DOOR,
		WET_FLOOR_SIGN,
		DRIP_BUCKET,
		KITCHEN_COUNTER,
		KITCHEN_SINK,
		UPPER_CABINET,
		COFFEE_MAKER,
		BREAKROOM_TABLE,
		FRIDGE,
		VENDING,
		RECEPTION_DESK,
		LOBBY_SOFA,
		COFFEE_TABLE,
		COMPANY_LOGO,
		DIRECTORY_BOARD,
		FILING_CABINET,
		ARCHIVE_SHELF,
		PAPER_SHREDDER,
		MAIL_CART,
		RAISED_FLOOR,
		UTILITY_FLOOR,
		EXECUTIVE_CARPET,
		EXECUTIVE_DESK,
		BOOKSHELF,
		EXECUTIVE_CHAIR,
		DIPLOMA_FRAME,
		DESK_LAMP,
		SERVER_RACK,
		CABLE_TRAY,
		UPS_UNIT,
		PATCH_CONSOLE,
		MOP_SINK,
		JANITOR_CART,
		UTILITY_SHELF,
		STEEL_SAFE
	}

	record Placement(Piece piece, Direction facing, OfficePart part, int style,
			boolean flagA, boolean flagB, int nsewMask) {
		static Placement of(Piece piece) {
			return new Placement(piece, Direction.NORTH, OfficePart.SINGLE, 0, false, false, 0);
		}

		static Placement facing(Piece piece, Direction dir) {
			return new Placement(piece, dir, OfficePart.SINGLE, 0, false, false, 0);
		}

		static Placement part(Piece piece, Direction dir, OfficePart part, int style) {
			return new Placement(piece, dir, part, style, false, false, 0);
		}
	}

	private Level4OfficeRooms() {
	}

	static int diplomaVariant(int x, int z) {
		return Math.floorMod(x * 17 + z * 31, 3);
	}

	static int countOfficeRooms(Level4Plan plan) {
		int count = 0;
		for (RoomBox room : plan.rooms) {
			if (isOfficeZone(room.kind())) count++;
		}
		return count;
	}

	static int variant(long seed, int rx, int rz, RoomBox room) {
		return Math.floorMod((int) Level4Layout.hash(seed, rx * 31 + room.i(), rz * 31 + room.j(), 477), 3);
	}

	static boolean isOfficeZone(ZoneKind zone) {
		return zone == ZoneKind.MEETING_ROOM || zone == ZoneKind.CUBICLE_FARM || zone == ZoneKind.RESTROOM
				|| zone == ZoneKind.BREAKROOM || zone == ZoneKind.RECEPTION_LOBBY || zone == ZoneKind.ARCHIVE_ROOM
				|| zone == ZoneKind.MANAGER_OFFICE || zone == ZoneKind.SERVER_ROOM || zone == ZoneKind.JANITOR_CLOSET;
	}

	/** Whether a solid drywall block sits directly behind a RECEPTION_LOBBY accent/logo wall. */
	static boolean isLobbyAccentWall(long seed, int x, int z) {
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		Level4Plan plan = Level4Plan.of(seed, rx, rz);
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		int cx = lx % CELL, cz = lz % CELL;
		int ci = lx / CELL, cj = lz / CELL;
		if (cz == 0 && cx >= 1 && cx <= 5) {
			if (isAccentCellSide(plan, ci, cj, NORTH)) return true;
			if (cj > 0 && isAccentCellSide(plan, ci, cj - 1, SOUTH)) return true;
		}
		if (cx == 0 && cz >= 1 && cz <= 5) {
			if (isAccentCellSide(plan, ci, cj, WEST)) return true;
			if (ci > 0 && isAccentCellSide(plan, ci - 1, cj, EAST)) return true;
		}
		return false;
	}

	private static boolean isAccentCellSide(Level4Plan plan, int ci, int cj, int dir) {
		if (!Level4Plan.inside(ci, cj)) return false;
		int c = Level4Plan.cell(ci, cj);
		if ((plan.zones[c] != ZoneKind.RECEPTION_LOBBY && plan.zones[c] != ZoneKind.MANAGER_OFFICE)
				|| plan.roomId[c] < 0) return false;
		RoomBox room = plan.rooms.get(plan.roomId[c]);
		int[] pw = presentationWall(plan, room);
		return pw[0] == ci - room.i() && pw[1] == cj - room.j() && pw[2] == dir;
	}

	/** Whether a solid wall/pillar column at (x, z) is part of a RESTROOM perimeter and should use ceramic wall tile. */
	static boolean isRestroomWall(long seed, int x, int z) {
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		Level4Plan plan = Level4Plan.of(seed, rx, rz);
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		int i = lx / CELL, j = lz / CELL;
		int cx = lx % CELL, cz = lz % CELL;
		if (plan.zones[Level4Plan.cell(i, j)] == ZoneKind.RESTROOM) return true;
		if (cz == 0 && j > 0 && plan.zones[Level4Plan.cell(i, j - 1)] == ZoneKind.RESTROOM) return true;
		if (cx == 0 && i > 0 && plan.zones[Level4Plan.cell(i - 1, j)] == ZoneKind.RESTROOM) return true;
		if (cx == 0 && cz == 0 && i > 0 && j > 0 && plan.zones[Level4Plan.cell(i - 1, j - 1)] == ZoneKind.RESTROOM) return true;
		return false;
	}

	/** Returns an office room plaque just outside a specialty office fire door at y = FLOOR_Y + 3. */
	static BlockState roomSignAt(long seed, int x, int z, Tile here) {
		if (here.zone() == ZoneKind.RESTROOM || here.zone() == ZoneKind.MEETING_ROOM
				|| here.zone() == ZoneKind.BREAKROOM || here.zone() == ZoneKind.ARCHIVE_ROOM
				|| here.zone() == ZoneKind.MANAGER_OFFICE || here.zone() == ZoneKind.SERVER_ROOM
				|| here.zone() == ZoneKind.JANITOR_CLOSET) return null;
		int cx = Math.floorMod(x, CELL), cz = Math.floorMod(z, CELL);
		if (cz == 3 && cx == 1) {
			return signForDoorBetween(seed, x - 1, z, x - 2, z, x, z, Direction.EAST);
		}
		if (cz == 3 && cx == CELL - 1) {
			return signForDoorBetween(seed, x + 1, z, x + 2, z, x, z, Direction.WEST);
		}
		if (cx == 3 && cz == 1) {
			return signForDoorBetween(seed, x, z - 1, x, z - 2, x, z, Direction.SOUTH);
		}
		if (cx == 3 && cz == CELL - 1) {
			return signForDoorBetween(seed, x, z + 1, x, z + 2, x, z, Direction.NORTH);
		}
		return null;
	}

	private static BlockState signForDoorBetween(long seed, int doorX, int doorZ, int beyondX, int beyondZ,
			int hereX, int hereZ, Direction signFacing) {
		Tile doorTile = Level4Layout.tile(seed, doorX, doorZ);
		if (doorTile.kind() != Kind.FIRE_DOOR) return null;
		ZoneKind zBeyond = Level4Layout.tile(seed, beyondX, beyondZ).zone();
		ZoneKind zHere = Level4Layout.tile(seed, hereX, hereZ).zone();
		RoomSignKind kind = null;
		if (zBeyond == ZoneKind.RESTROOM && zHere != ZoneKind.RESTROOM) {
			kind = RoomSignKind.RESTROOM;
		} else if (zBeyond == ZoneKind.MEETING_ROOM && zHere != ZoneKind.MEETING_ROOM) {
			kind = RoomSignKind.MEETING;
		} else if (zBeyond == ZoneKind.BREAKROOM && zHere != ZoneKind.BREAKROOM) {
			kind = RoomSignKind.BREAKROOM;
		} else if (zBeyond == ZoneKind.ARCHIVE_ROOM && zHere != ZoneKind.ARCHIVE_ROOM) {
			kind = RoomSignKind.ARCHIVE;
		} else if (zBeyond == ZoneKind.MANAGER_OFFICE && zHere != ZoneKind.MANAGER_OFFICE) {
			kind = RoomSignKind.OFFICE;
		} else if (zBeyond == ZoneKind.SERVER_ROOM && zHere != ZoneKind.SERVER_ROOM) {
			kind = RoomSignKind.SERVER;
		} else if (zBeyond == ZoneKind.JANITOR_CLOSET && zHere != ZoneKind.JANITOR_CLOSET) {
			kind = RoomSignKind.JANITOR;
		}
		if (kind == null) return null;
		return Level4Blocks.OFFICE_ROOM_SIGN.defaultBlockState()
				.setValue(Level4OfficeBlocks.FACING, signFacing)
				.setValue(Level4OfficeBlocks.SIGN_KIND, kind);
	}

	static Piece floorPiece(long seed, int x, int z, Tile tile) {
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		Level4Plan plan = Level4Plan.of(seed, rx, rz);
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		int c = Level4Plan.cell(lx / CELL, lz / CELL);
		if (plan.roomId[c] < 0) return Piece.NONE;
		RoomBox room = plan.rooms.get(plan.roomId[c]);
		int v = variant(seed, rx, rz, room);
		if (tile.zone() == ZoneKind.RESTROOM) {
			return Piece.TILE_FLOOR;
		}
		if (tile.zone() == ZoneKind.RECEPTION_LOBBY) {
			return Piece.LOBBY_TILE;
		}
		if (tile.zone() == ZoneKind.BREAKROOM) {
			return Piece.LINOLEUM_FLOOR;
		}
		if (tile.zone() == ZoneKind.MANAGER_OFFICE) {
			return Piece.EXECUTIVE_CARPET;
		}
		if (tile.zone() == ZoneKind.SERVER_ROOM) {
			return Piece.RAISED_FLOOR;
		}
		if (tile.zone() == ZoneKind.JANITOR_CLOSET) {
			return Piece.UTILITY_FLOOR;
		}
		if ((tile.zone() == ZoneKind.CUBICLE_FARM || tile.zone() == ZoneKind.ARCHIVE_ROOM) && tile.kind() == Kind.AIR) {
			int rlx = lx - room.i() * CELL, rlz = lz - room.j() * CELL;
			boolean busy = tile.zone() == ZoneKind.CUBICLE_FARM && (cubicleHasDesk(rlx, rlz, v) || hasCubiclePanel(seed, x, z));
			if (!busy && Math.floorMod(Level4Layout.hash(seed, x, z, 479), 100) < 26) {
				return Piece.CARPET_DENT;
			}
		}
		return Piece.NONE;
	}

	static BlockState floorBlock(long seed, int x, int z, Tile tile) {
		Piece fp = floorPiece(seed, x, z, tile);
		if (fp == Piece.TILE_FLOOR) {
			int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
			Level4Plan plan = Level4Plan.of(seed, rx, rz);
			int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
			RoomBox room = plan.rooms.get(plan.roomId[Level4Plan.cell(lx / CELL, lz / CELL)]);
			int v = variant(seed, rx, rz, room);
			boolean wet = v == 2
					? Math.floorMod(Level4Layout.hash(seed, x, z, 478), 100) < 42
					: Math.floorMod(Level4Layout.hash(seed, x, z, 478), 100) < 12;
			return Level4Blocks.OFFICE_TILE_FLOOR.defaultBlockState().setValue(Level4OfficeBlocks.WET, wet);
		}
		if (fp == Piece.LOBBY_TILE) {
			return Level4Blocks.OFFICE_LOBBY_TILE.defaultBlockState();
		}
		if (fp == Piece.LINOLEUM_FLOOR) {
			return Level4Blocks.OFFICE_LINOLEUM_FLOOR.defaultBlockState();
		}
		if (fp == Piece.CARPET_DENT) {
			return Level4Blocks.OFFICE_CARPET_DENT.defaultBlockState();
		}
		if (fp == Piece.EXECUTIVE_CARPET) {
			return Level4Blocks.OFFICE_EXECUTIVE_CARPET.defaultBlockState();
		}
		if (fp == Piece.RAISED_FLOOR) {
			return Level4Blocks.OFFICE_RAISED_FLOOR.defaultBlockState();
		}
		if (fp == Piece.UTILITY_FLOOR) {
			return Level4Blocks.OFFICE_UTILITY_FLOOR.defaultBlockState();
		}
		return null;
	}

	static BlockState ceilingBlock(long seed, int x, int z, Tile tile) {
		if (!isOfficeZone(tile.zone()) || !tile.walkable()) return null;
		int cx = Math.floorMod(x, CELL), cz = Math.floorMod(z, CELL);
		if (cx != 3 || cz < 2 || cz > 4) return null;
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		Level4Plan plan = Level4Plan.of(seed, rx, rz);
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		int c = Level4Plan.cell(lx / CELL, lz / CELL);
		if (plan.roomId[c] < 0) return null;
		RoomBox room = plan.rooms.get(plan.roomId[c]);
		int v = variant(seed, rx, rz, room);
		if (v != 2) {
			if (tile.zone() == ZoneKind.MANAGER_OFFICE || tile.zone() == ZoneKind.SERVER_ROOM
					|| tile.zone() == ZoneKind.JANITOR_CLOSET) {
				return Level4Blocks.OFFICE_TROFFER_LIT.defaultBlockState().setValue(Level4AxisBlock.AXIS, Direction.Axis.Z);
			}
			return null;
		}
		if (tile.zone() == ZoneKind.JANITOR_CLOSET) {
			return Level4Blocks.OFFICE_TROFFER_DIM.defaultBlockState().setValue(Level4AxisBlock.AXIS, Direction.Axis.Z);
		}
		int cxCell = Math.floorDiv(x, CELL), czCell = Math.floorDiv(z, CELL);
		int r = Math.floorMod(Level4Layout.hash(seed, cxCell, czCell, 482), 100);
		boolean steadyCell = (room.w() == 1 && room.h() == 1) || Math.floorMod(cxCell + czCell, 2) == 0;
		Block light = (!steadyCell && r < 45) ? Level4Blocks.OFFICE_TROFFER_FLICKER
				: (r < 75 ? Level4Blocks.OFFICE_TROFFER_DIM : Level4Blocks.OFFICE_TROFFER_LIT);
		return light.defaultBlockState().setValue(Level4AxisBlock.AXIS, Direction.Axis.Z);
	}

	static Placement placementAt(long seed, int x, int y, int z, Tile tile) {
		int h = y - FLOOR_Y;
		if (h < 1 || h > 4) return null;

		// Upgrade open-office cubicles (outside Omega Base) to thin 4-way connected panels
		if (tile.zone() != ZoneKind.OMEGA_BASE
				&& (tile.kind() == Kind.CUBICLE_WALL || tile.kind() == Kind.CUBICLE_GLASS)) {
			if (h <= 2) return cubiclePanelPlacement(seed, x, z, h == 2);
			return new Placement(Piece.NONE, Direction.NORTH, OfficePart.SINGLE, 0, false, false, 0);
		}

		if (!isOfficeZone(tile.zone())) return null;

		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		Level4Plan plan = Level4Plan.of(seed, rx, rz);
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		int ci = lx / CELL, cj = lz / CELL;
		int c = Level4Plan.cell(ci, cj);
		if (plan.roomId[c] < 0) return null;
		RoomBox room = plan.rooms.get(plan.roomId[c]);
		int rlx = lx - room.i() * CELL;
		int rlz = lz - room.j() * CELL;
		int rw = room.w() * CELL;
		int rd = room.h() * CELL;
		int v = variant(seed, rx, rz, room);

		if ((tile.zone() == ZoneKind.MEETING_ROOM || tile.zone() == ZoneKind.RECEPTION_LOBBY
				|| tile.zone() == ZoneKind.MANAGER_OFFICE) && h >= 2 && h <= 3
				&& tile.kind() == Kind.AIR && rlx >= 1 && rlx <= rw - 1 && rlz >= 1 && rlz <= rd - 1) {
			Placement blind = meetingBlindsPlacement(seed, plan, room, rlx, rlz, rw, rd, v, x, z);
			if (blind != null) return blind;
		}

		if (tile.kind() != Kind.AIR) return null;

		return switch (tile.zone()) {
			case MEETING_ROOM -> meetingRoomPlacement(plan, room, rlx, rlz, rw, rd, h, v);
			case CUBICLE_FARM -> cubicleFarmPlacement(seed, plan, room, x, z, rlx, rlz, h, v);
			case RESTROOM -> restroomPlacement(plan, room, rlx, rlz, rw, rd, h, v);
			case BREAKROOM -> breakroomPlacement(plan, room, rlx, rlz, rw, rd, h, v);
			case RECEPTION_LOBBY -> receptionLobbyPlacement(plan, room, rlx, rlz, rw, rd, h, v);
			case ARCHIVE_ROOM -> archiveRoomPlacement(plan, room, rlx, rlz, rw, rd, h, v);
			case MANAGER_OFFICE -> managerOfficePlacement(plan, room, rlx, rlz, rw, rd, h, v);
			case SERVER_ROOM -> serverRoomPlacement(plan, room, rlx, rlz, rw, rd, h, v);
			case JANITOR_CLOSET -> janitorClosetPlacement(plan, room, rlx, rlz, rw, rd, h, v);
			default -> null;
		};
	}

	static BlockState blockAt(long seed, int x, int y, int z, Tile tile) {
		Placement p = placementAt(seed, x, y, z, tile);
		if (p == null) return null;
		return switch (p.piece()) {
			case NONE -> Blocks.AIR.defaultBlockState();
			case WHITEBOARD -> Level4Blocks.OFFICE_WHITEBOARD.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.PART, p.part())
					.setValue(Level4OfficeBlocks.STYLE, p.style());
			case PROJECTOR_SCREEN -> Level4Blocks.OFFICE_PROJECTOR_SCREEN.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.PART, p.part());
			case CONFERENCE_TABLE -> Level4Blocks.OFFICE_CONFERENCE_TABLE.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.SHAPE, p.part());
			case BLINDS -> Level4Blocks.OFFICE_BLINDS.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.OPEN, p.flagA());
			case WALL_CLOCK -> Level4Blocks.OFFICE_WALL_CLOCK.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing());
			case WATER_COOLER -> Level4Blocks.OFFICE_WATER_COOLER.defaultBlockState()
					.setValue(Level4WaterSourceBlock.FACING, p.facing())
					.setValue(Level4WaterSourceBlock.BOTTLES, 2);
			case ALMOND_CLUSTER -> Level4Blocks.ALMOND_BOTTLE_CLUSTER.defaultBlockState();
			case CUBICLE_PANEL -> Level4Blocks.OFFICE_CUBICLE_PANEL.defaultBlockState()
					.setValue(Level4OfficeBlocks.CubiclePanelBlock.NORTH, (p.nsewMask() & 1) != 0)
					.setValue(Level4OfficeBlocks.CubiclePanelBlock.EAST, (p.nsewMask() & 2) != 0)
					.setValue(Level4OfficeBlocks.CubiclePanelBlock.SOUTH, (p.nsewMask() & 4) != 0)
					.setValue(Level4OfficeBlocks.CubiclePanelBlock.WEST, (p.nsewMask() & 8) != 0)
					.setValue(Level4OfficeBlocks.UPPER, p.flagA());
			case WORKSTATION_DESK -> Level4Blocks.OFFICE_WORKSTATION_DESK.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.SHAPE, p.part());
			case DESK_PHONE -> Level4Blocks.OFFICE_DESK_PHONE.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			case PHOTOCOPIER -> Level4Blocks.OFFICE_PHOTOCOPIER.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			case SINK_VANITY -> Level4Blocks.OFFICE_SINK_VANITY.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.RUNNING, p.flagA());
			case BATHROOM_MIRROR -> Level4Blocks.OFFICE_BATHROOM_MIRROR.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing());
			case TOILET -> Level4Blocks.OFFICE_TOILET.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing());
			case URINAL -> Level4Blocks.OFFICE_URINAL.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			case STALL_DIVIDER -> Level4Blocks.OFFICE_STALL_DIVIDER.defaultBlockState()
					.setValue(Level4OfficeBlocks.StallDividerBlock.AXIS, p.facing().getAxis())
					.setValue(Level4OfficeBlocks.UPPER, p.flagA());
			case STALL_DOOR -> Level4Blocks.OFFICE_STALL_DOOR.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.OPEN, p.flagA())
					.setValue(Level4OfficeBlocks.LOCKED, p.flagB())
					.setValue(Level4OfficeBlocks.UPPER, p.style() != 0);
			case WET_FLOOR_SIGN -> Level4Blocks.OFFICE_WET_FLOOR_SIGN.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			case DRIP_BUCKET -> Level4Blocks.DRIP_BUCKET.defaultBlockState()
					.setValue(Level4Blocks.DripBucketBlock.WATER_LEVEL, 2);
			case KITCHEN_COUNTER -> Level4Blocks.OFFICE_KITCHEN_COUNTER.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.SHAPE, p.part());
			case KITCHEN_SINK -> Level4Blocks.OFFICE_KITCHEN_SINK.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.RUNNING, p.flagA());
			case UPPER_CABINET -> Level4Blocks.OFFICE_UPPER_CABINET.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.SHAPE, p.part());
			case COFFEE_MAKER -> Level4Blocks.OFFICE_COFFEE_MAKER.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			case BREAKROOM_TABLE -> Level4Blocks.OFFICE_BREAKROOM_TABLE.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.SHAPE, p.part());
			case FRIDGE -> Level4Blocks.OFFICE_FRIDGE.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.UPPER, p.flagA())
					.setValue(Level4OfficeBlocks.OPEN, p.flagB());
			case VENDING -> Level4Blocks.OFFICE_VENDING.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			case RECEPTION_DESK -> Level4Blocks.OFFICE_RECEPTION_DESK.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.SHAPE, p.part());
			case LOBBY_SOFA -> Level4Blocks.OFFICE_LOBBY_SOFA.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.SHAPE, p.part());
			case COFFEE_TABLE -> Level4Blocks.OFFICE_COFFEE_TABLE.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.SHAPE, p.part());
			case COMPANY_LOGO -> Level4Blocks.OFFICE_COMPANY_LOGO.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.PART, p.part());
			case DIRECTORY_BOARD -> Level4Blocks.OFFICE_DIRECTORY_BOARD.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			case FILING_CABINET -> Level4Blocks.OFFICE_FILING_CABINET.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.UPPER, p.flagA())
					.setValue(Level4OfficeBlocks.OPEN, p.flagB());
			case ARCHIVE_SHELF -> Level4Blocks.OFFICE_ARCHIVE_SHELF.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.UPPER, p.flagA())
					.setValue(Level4OfficeBlocks.STYLE, Math.clamp(p.style(), 0, 2));
			case PAPER_SHREDDER -> Level4Blocks.OFFICE_PAPER_SHREDDER.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			case MAIL_CART -> Level4Blocks.OFFICE_MAIL_CART.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			case EXECUTIVE_DESK -> Level4Blocks.OFFICE_EXECUTIVE_DESK.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.SHAPE, p.part());
			case BOOKSHELF -> Level4Blocks.OFFICE_BOOKSHELF.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.UPPER, p.flagA())
					.setValue(Level4OfficeBlocks.STYLE, Math.clamp(p.style(), 0, 2));
			case EXECUTIVE_CHAIR -> Level4Blocks.OFFICE_EXECUTIVE_CHAIR.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			case DIPLOMA_FRAME -> Level4Blocks.OFFICE_DIPLOMA_FRAME.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			case DESK_LAMP -> Level4Blocks.OFFICE_DESK_LAMP.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.LIT, p.flagA());
			case SERVER_RACK -> Level4Blocks.OFFICE_SERVER_RACK.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.UPPER, p.flagA())
					.setValue(Level4OfficeBlocks.STYLE, Math.clamp(p.style(), 0, 2));
			case CABLE_TRAY -> Level4Blocks.OFFICE_CABLE_TRAY.defaultBlockState()
					.setValue(Level4AxisBlock.AXIS, p.facing().getAxis());
			case UPS_UNIT -> Level4Blocks.OFFICE_UPS_UNIT.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.STYLE, Math.clamp(p.style(), 0, 1));
			case PATCH_CONSOLE -> Level4Blocks.OFFICE_PATCH_CONSOLE.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			case MOP_SINK -> Level4Blocks.OFFICE_MOP_SINK.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.RUNNING, p.flagA());
			case JANITOR_CART -> Level4Blocks.OFFICE_JANITOR_CART.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			case UTILITY_SHELF -> Level4Blocks.OFFICE_UTILITY_SHELF.defaultBlockState()
					.setValue(Level4OfficeBlocks.FACING, p.facing())
					.setValue(Level4OfficeBlocks.UPPER, p.flagA())
					.setValue(Level4OfficeBlocks.STYLE, Math.clamp(p.style(), 0, 2));
			case STEEL_SAFE -> Level4Blocks.OFFICE_STEEL_SAFE.defaultBlockState()
					.setValue(Level4FacingBlock.FACING, p.facing());
			default -> null;
		};
	}

	private static boolean isThinCubicleAt(long seed, int x, int z) {
		Tile tile = Level4Layout.tile(seed, x, z);
		if (tile.zone() != ZoneKind.OMEGA_BASE && (tile.kind() == Kind.CUBICLE_WALL || tile.kind() == Kind.CUBICLE_GLASS)) {
			return true;
		}
		if (tile.zone() == ZoneKind.CUBICLE_FARM && tile.kind() == Kind.AIR) {
			return hasCubiclePanel(seed, x, z);
		}
		return false;
	}

	private static Placement cubiclePanelPlacement(long seed, int x, int z, boolean upper) {
		int mask = (isThinCubicleAt(seed, x, z - 1) ? 1 : 0)
				| (isThinCubicleAt(seed, x + 1, z) ? 2 : 0)
				| (isThinCubicleAt(seed, x, z + 1) ? 4 : 0)
				| (isThinCubicleAt(seed, x - 1, z) ? 8 : 0);
		return new Placement(Piece.CUBICLE_PANEL, Direction.NORTH, OfficePart.SINGLE, 0, upper, false, mask);
	}

	private static boolean hasCubiclePanel(long seed, int x, int z) {
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		Level4Plan plan = Level4Plan.of(seed, rx, rz);
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		int ci = lx / CELL, cj = lz / CELL;
		int c = Level4Plan.cell(ci, cj);
		if (plan.zones[c] != ZoneKind.CUBICLE_FARM || plan.roomId[c] < 0) return false;
		Tile tile = Level4Layout.tile(seed, x, z);
		if (tile.kind() != Kind.AIR) return false;
		RoomBox room = plan.rooms.get(plan.roomId[c]);
		int rlx = lx - room.i() * CELL, rlz = lz - room.j() * CELL;
		if (nearDoor(plan, room, rlx, rlz)) return false;
		int cx = lx % CELL, cz = lz % CELL;
		if (cx == 0 || cz == 0 || cx == 6 || cz == 6) return false;
		int v = variant(seed, rx, rz, room);
		return switch (v) {
			case 0 -> (cz == 3 && cx >= 1 && cx <= 5) || ((cx == 1 || cx == 3 || cx == 5) && cz >= 2 && cz <= 4);
			case 1 -> {
				if (ci == room.i() + room.w() - 1 && cj == room.j() + room.h() - 1) yield false;
				boolean podA = (cx == 1 && cz >= 1 && cz <= 3) || (cz == 1 && cx >= 1 && cx <= 3);
				boolean podB = (cx == 5 && cz >= 3 && cz <= 5) || (cz == 5 && cx >= 3 && cx <= 5);
				yield podA || podB;
			}
			default -> (cz == 2 || cz == 5) && cx >= 1 && cx <= 5;
		};
	}

	private static boolean cubicleHasDesk(int rlx, int rlz, int v) {
		int cx = Math.floorMod(rlx, CELL), cz = Math.floorMod(rlz, CELL);
		return switch (v) {
			case 0 -> (cx == 2 || cx == 4) && (cz == 2 || cz == 4);
			case 1 -> (cx == 2 && (cz == 2 || cz == 3)) || (cx == 4 && (cz == 3 || cz == 4));
			default -> (cx >= 2 && cx <= 4) && (cz == 1 || cz == 4);
		};
	}

	private static Placement cubicleFarmPlacement(long seed, Level4Plan plan, RoomBox room, int x, int z,
			int rlx, int rlz, int h, int v) {
		if (nearDoor(plan, room, rlx, rlz)) return null;

		if (hasCubiclePanel(seed, x, z)) {
			return h <= 2 ? cubiclePanelPlacement(seed, x, z, h == 2) : null;
		}

		// Hang 17:00 wall clocks on interior structural pillars (7,7) or (14,7)
		if (h == 3) {
			if ((rlx == 7 && rlz == 8) || (rlx == 14 && rlz == 8)) {
				return Placement.facing(Piece.WALL_CLOCK, Direction.SOUTH);
			}
			return null;
		}

		if (h != 1 && h != 2) return null;

		int cx = Math.floorMod(rlx, CELL), cz = Math.floorMod(rlz, CELL);
		int ci = rlx / CELL, cj = rlz / CELL;

		// Variant 1 copy & hydration corner in SE cell
		if (v == 1 && ci == room.w() - 1 && cj == room.h() - 1) {
			if (h == 1 && cx == 2 && cz == 5) {
				return Placement.facing(Piece.PHOTOCOPIER, Direction.NORTH);
			}
			if (h == 1 && cx == 4 && cz == 5) {
				return Placement.facing(Piece.WATER_COOLER, Direction.NORTH);
			}
			return null;
		}

		long bayHash = Level4Layout.hash(seed, x / 2, z / 2, 483);
		boolean activeBay = v == 2 ? Math.floorMod(bayHash, 100) < 72 : Math.floorMod(bayHash, 100) < 46;

		if (v == 0) {
			if (h == 1 && (cx == 2 || cx == 4) && (cz == 2 || cz == 4) && activeBay) {
				Direction face = cz == 2 ? Direction.NORTH : Direction.SOUTH;
				return Placement.part(Piece.WORKSTATION_DESK, face, OfficePart.SINGLE, 0);
			}
			if (h == 2 && cx == 4 && cz == 2 && activeBay && Math.floorMod(bayHash >>> 4, 3) == 0) {
				return Placement.facing(Piece.DESK_PHONE, Direction.NORTH);
			}
		} else if (v == 1) {
			if (h == 1 && activeBay) {
				if (cx == 2 && (cz == 2 || cz == 3)) {
					OfficePart shape = cz == 2 ? OfficePart.LEFT : OfficePart.RIGHT;
					return Placement.part(Piece.WORKSTATION_DESK, Direction.EAST, shape, 0);
				}
				if (cx == 4 && (cz == 3 || cz == 4)) {
					OfficePart shape = cz == 3 ? OfficePart.RIGHT : OfficePart.LEFT;
					return Placement.part(Piece.WORKSTATION_DESK, Direction.WEST, shape, 0);
				}
			}
		} else {
			if (h == 1 && (cz == 1 || cz == 4) && cx >= 2 && cx <= 4 && activeBay) {
				Direction face = cz == 1 ? Direction.NORTH : Direction.SOUTH;
				OfficePart shape = switch (cx) {
					case 2 -> face == Direction.NORTH ? OfficePart.LEFT : OfficePart.RIGHT;
					case 4 -> face == Direction.NORTH ? OfficePart.RIGHT : OfficePart.LEFT;
					default -> OfficePart.MID;
				};
				return Placement.part(Piece.WORKSTATION_DESK, face, shape, 0);
			}
			if (h == 2 && cz == 4 && cx == 4 && activeBay) {
				return Placement.facing(Piece.DESK_PHONE, Direction.SOUTH);
			}
		}
		return null;
	}

	private static boolean isReceptionDirSpot(Level4Plan plan, RoomBox room, int rlx, int rlz, int rw, int rd) {
		int[] pw = presentationWall(plan, room);
		int pCi = pw[0], pCj = pw[1], pDir = pw[2];
		return switch (pDir) {
			case NORTH -> rlz == 1 && rlx / CELL == pCi && rlx % CELL == 1;
			case SOUTH -> rlz == rd - 1 && rlx / CELL == pCi && rlx % CELL == 5;
			case WEST -> rlx == 1 && rlz / CELL == pCj && rlz % CELL == 5;
			default -> rlx == rw - 1 && rlz / CELL == pCj && rlz % CELL == 1;
		};
	}

	private static Placement meetingBlindsPlacement(long seed, Level4Plan plan, RoomBox room,
			int rlx, int rlz, int rw, int rd, int v, int x, int z) {
		if (nearDoor(plan, room, rlx, rlz)) return null;
		if (room.kind() == ZoneKind.RECEPTION_LOBBY && isReceptionDirSpot(plan, room, rlx, rlz, rw, rd)) return null;
		int[] wallCell = presentationWall(plan, room);
		Direction mountDir = null;
		if (rlz == 1 && isGlassOrWindow(seed, x, z - 1) && !(wallCell[2] == NORTH && rlx / CELL == wallCell[0])) {
			mountDir = Direction.SOUTH;
		} else if (rlz == rd - 1 && isGlassOrWindow(seed, x, z + 1) && !(wallCell[2] == SOUTH && rlx / CELL == wallCell[0])) {
			mountDir = Direction.NORTH;
		} else if (rlx == 1 && isGlassOrWindow(seed, x - 1, z) && !(wallCell[2] == WEST && rlz / CELL == wallCell[1])) {
			mountDir = Direction.EAST;
		} else if (rlx == rw - 1 && isGlassOrWindow(seed, x + 1, z) && !(wallCell[2] == EAST && rlz / CELL == wallCell[1])) {
			mountDir = Direction.WEST;
		}
		if (mountDir == null) return null;
		boolean open = v == 0 ? ((rlx + rlz) % 2 == 0) : (v == 1 && Math.floorMod(rlx + rlz, 3) == 0);
		return new Placement(Piece.BLINDS, mountDir, OfficePart.SINGLE, 0, open, false, 0);
	}

	private static boolean isGlassOrWindow(long seed, int x, int z) {
		Kind k = Level4Layout.tile(seed, x, z).kind();
		return k == Kind.GLASS_WALL || k == Kind.WINDOW_RAIN || k == Kind.WINDOW_BLACKED || k == Kind.WINDOW_TRAP;
	}

	/** Picks an indoor solid Edge.WALL cell inside a meeting room or reception lobby for the main wall display. */
	private static int[] presentationWall(Level4Plan plan, RoomBox room) {
		int[] fallback = null;
		int[] glassFallback = null;
		for (int a = room.i(); a < room.i() + room.w(); a++) {
			for (int b = room.j(); b < room.j() + room.h(); b++) {
				int c = Level4Plan.cell(a, b);
				for (int d : new int[] {NORTH, SOUTH, WEST, EAST}) {
					int ni = a + Level4Plan.DX[d], nj = b + Level4Plan.DZ[d];
					if (!Level4Plan.inside(ni, nj)) continue;
					int nc = Level4Plan.cell(ni, nj);
					if (plan.zones[nc] == ZoneKind.OUTSIDE || plan.roomId[nc] == plan.roomId[c]) continue;
					Edge e = plan.edge(c, d);
					int[] cand = new int[] {a - room.i(), b - room.j(), d};
					if (e == Edge.WALL) {
						boolean longAxis = (room.w() >= 2 && (d == NORTH || d == SOUTH))
								|| (room.h() >= 2 && (d == WEST || d == EAST));
						if (longAxis) return cand;
						if (fallback == null) fallback = cand;
					} else if (e == Edge.GLASS_WALL && glassFallback == null) {
						glassFallback = cand;
					}
				}
			}
		}
		if (fallback != null) return fallback;
		return glassFallback != null ? glassFallback : new int[] {0, 0, NORTH};
	}

	private static Placement meetingRoomPlacement(Level4Plan plan, RoomBox room,
			int rlx, int rlz, int rw, int rd, int h, int v) {
		int[] pw = presentationWall(plan, room);
		int pCi = pw[0], pCj = pw[1], pDir = pw[2];

		// Presentation wall board (y = FLOOR_Y + 2, 3 blocks centered in cell pCi/pCj)
		if (h == 2) {
			boolean onBoardCell = switch (pDir) {
				case NORTH -> rlz == 1 && rlx / CELL == pCi && rlx % CELL >= 2 && rlx % CELL <= 4;
				case SOUTH -> rlz == rd - 1 && rlx / CELL == pCi && rlx % CELL >= 2 && rlx % CELL <= 4;
				case WEST -> rlx == 1 && rlz / CELL == pCj && rlz % CELL >= 2 && rlz % CELL <= 4;
				default -> rlx == rw - 1 && rlz / CELL == pCj && rlz % CELL >= 2 && rlz % CELL <= 4;
			};
			if (onBoardCell) {
				Direction facing = switch (pDir) {
					case NORTH -> Direction.SOUTH;
					case SOUTH -> Direction.NORTH;
					case WEST -> Direction.EAST;
					default -> Direction.WEST;
				};
				int along = (pDir == NORTH || pDir == SOUTH) ? (rlx % CELL) : (rlz % CELL);
				OfficePart part = switch (along) {
					case 2 -> (facing == Direction.NORTH || facing == Direction.EAST) ? OfficePart.LEFT : OfficePart.RIGHT;
					case 4 -> (facing == Direction.NORTH || facing == Direction.EAST) ? OfficePart.RIGHT : OfficePart.LEFT;
					default -> OfficePart.MID;
				};
				if (v == 1) {
					return Placement.part(Piece.PROJECTOR_SCREEN, facing, part, 0);
				}
				return Placement.part(Piece.WHITEBOARD, facing, part, v == 0 ? 1 : 3);
			}
		}

		// Secondary wall clock (y = FLOOR_Y + 3) or secondary notes board in v1 (y = FLOOR_Y + 2)
		if (h == 3 && !nearDoor(plan, room, rlx, rlz)) {
			if (pDir != SOUTH && rlz == rd - 1 && rlx == rw / 2 && plan.edge(Level4Plan.cell(room.i() + (rlx / CELL), room.j() + room.h() - 1), SOUTH) == Edge.WALL) {
				return Placement.facing(Piece.WALL_CLOCK, Direction.NORTH);
			}
			if (pDir == SOUTH && rlz == 1 && rlx == rw / 2 && plan.edge(Level4Plan.cell(room.i() + (rlx / CELL), room.j()), NORTH) == Edge.WALL) {
				return Placement.facing(Piece.WALL_CLOCK, Direction.SOUTH);
			}
		}

		// Centered conference table (y = FLOOR_Y + 1) + table phone (y = FLOOR_Y + 2)
		boolean nsTable = (room.h() > room.w()) || (room.w() == room.h() && (pDir == EAST || pDir == WEST));
		int tLen = (Math.max(room.w(), room.h()) >= 2) ? (room.w() == 2 && room.h() == 2 ? 5 : 3) : 2;
		int cxMid = rw / 2, czMid = rd / 2;
		if (!nsTable) {
			int startX = cxMid - tLen / 2;
			if (rlz == czMid && rlx >= startX && rlx < startX + tLen && !nearDoor(plan, room, rlx, rlz)) {
				if (h == 1) {
					OfficePart shape = tableShape(rlx - startX, tLen);
					return Placement.part(Piece.CONFERENCE_TABLE, Direction.NORTH, shape, 0);
				}
				if (h == 2 && v == 0 && rlx == cxMid) {
					return Placement.facing(Piece.DESK_PHONE, Direction.NORTH);
				}
			}
		} else {
			int startZ = czMid - tLen / 2;
			if (rlx == cxMid && rlz >= startZ && rlz < startZ + tLen && !nearDoor(plan, room, rlx, rlz)) {
				if (h == 1) {
					OfficePart shape = tableShape(rlz - startZ, tLen);
					return Placement.part(Piece.CONFERENCE_TABLE, Direction.EAST, shape, 0);
				}
				if (h == 2 && v == 0 && rlz == czMid) {
					return Placement.facing(Piece.DESK_PHONE, Direction.EAST);
				}
			}
		}

		// Corner utility props (away from doors & presentation wall)
		if (h == 1 && !nearDoor(plan, room, rlx, rlz)) {
			if (v == 1 && rlx == 1 && rlz == rd - 1 && pDir != SOUTH && pDir != WEST) {
				return Placement.facing(Piece.WATER_COOLER, Direction.EAST);
			}
			if (v == 2 && rlx == rw - 1 && rlz == 1 && pDir != NORTH && pDir != EAST) {
				return Placement.of(Piece.ALMOND_CLUSTER);
			}
		}
		if (h == 2 && v == 1 && !nearDoor(plan, room, rlx, rlz)) {
			if (pDir != EAST && rlx == rw - 1 && rlz == rd / 2
					&& plan.edge(Level4Plan.cell(room.i() + room.w() - 1, room.j() + (rlz / CELL)), EAST) == Edge.WALL) {
				return Placement.part(Piece.WHITEBOARD, Direction.WEST, OfficePart.SINGLE, 2);
			}
		}
		return null;
	}

	private static OfficePart tableShape(int offset, int len) {
		if (len <= 1) return OfficePart.SINGLE;
		if (offset == 0) return OfficePart.LEFT;
		if (offset == len - 1) return OfficePart.RIGHT;
		return OfficePart.MID;
	}

	/** Canonical 2x1 / 1x2 orientation frame shared by restrooms, breakrooms, and archive rooms. */
	private record RoomFrame(boolean horizontal, int u, int cw, int uLen, boolean flipW,
			Direction fromLowWall, Direction fromHighWall, Direction dividerDir) {
	}

	private static RoomFrame canonicalFrame(Level4Plan plan, RoomBox room, int rlx, int rlz, int rw, int rd) {
		boolean horizontal = room.w() >= room.h();
		int u = horizontal ? rlx : rlz;
		int w = horizontal ? rlz : rlx;
		int uLen = horizontal ? rw : rd;
		boolean flipW = false;
		for (int a = room.i(); a < room.i() + room.w(); a++) {
			for (int b = room.j(); b < room.j() + room.h(); b++) {
				int c = Level4Plan.cell(a, b);
				if (horizontal && b == room.j() + room.h() - 1 && plan.edge(c, SOUTH) == Edge.DOOR) flipW = true;
				if (!horizontal && a == room.i() + room.w() - 1 && plan.edge(c, EAST) == Edge.DOOR) flipW = true;
			}
		}
		int cw = flipW ? (7 - w) : w;
		Direction fromLowWall = horizontal ? (flipW ? Direction.NORTH : Direction.SOUTH) : (flipW ? Direction.WEST : Direction.EAST);
		Direction fromHighWall = fromLowWall.getOpposite();
		Direction dividerDir = horizontal ? Direction.NORTH : Direction.EAST;
		return new RoomFrame(horizontal, u, cw, uLen, flipW, fromLowWall, fromHighWall, dividerDir);
	}

	/**
	 * Restroom layout mapped into canonical (u in 1..13, w in 1..6) coordinates regardless of whether
	 * the room is 2x1 or 1x2, and mirrored across w if a door opens onto the default stall side.
	 */
	private static Placement restroomPlacement(Level4Plan plan, RoomBox room,
			int rlx, int rlz, int rw, int rd, int h, int v) {
		if (nearDoor(plan, room, rlx, rlz)) return null;
		RoomFrame f = canonicalFrame(plan, room, rlx, rlz, rw, rd);
		int u = f.u(), cw = f.cw(), uLen = f.uLen();
		Direction sinkFacing = f.fromLowWall();
		Direction stallFacing = f.fromHighWall();
		Direction dividerDir = f.dividerDir();

		// Pick sink bank u-range (prefer 2..4/5 unless blocked by a north/west door there, else 9..11/12)
		int sinkStart = 2;
		int sinkCount = (v == 1) ? 4 : 3;
		if (rangeHitsDoor(plan, room, f.horizontal(), f.flipW() ? 6 : 1, sinkStart, sinkCount)) {
			sinkStart = 9;
		}
		if (cw == 1 && u >= sinkStart && u < sinkStart + sinkCount) {
			if (h == 1) {
				boolean running = (v == 2 && u == sinkStart + 1);
				return new Placement(Piece.SINK_VANITY, sinkFacing, OfficePart.SINGLE, 0, running, false, 0);
			}
			if (h == 2) {
				return Placement.facing(Piece.BATHROOM_MIRROR, sinkFacing);
			}
			return null;
		}

		// Wet floor sign & leaking drip bucket in the central aisle
		if (h == 1) {
			int signU = sinkStart == 2 ? 6 : 7;
			if (u == signU && cw == 3) {
				return Placement.facing(Piece.WET_FLOOR_SIGN, stallFacing);
			}
			if (v == 2 && u == sinkStart + 1 && cw == 2) {
				return Placement.of(Piece.DRIP_BUCKET);
			}
		}

		// Stall bank at cw == 5 (doors) and cw == 6 (toilets), dividers at cw == 5..6
		if (u <= uLen - 1) {
			boolean allStalls = (v == 1);
			boolean isDivider = (cw == 5 || cw == 6) && (u == 7 || u == 9 || u == 11 || (allStalls && u == 13));
			if (isDivider && (h == 1 || h == 2)) {
				return new Placement(Piece.STALL_DIVIDER, dividerDir, OfficePart.SINGLE, 0, h == 2, false, 0);
			}
			boolean isStallLane = (u == 8 || u == 10 || (allStalls && u == 12));
			if (isStallLane) {
				if (cw == 6 && h == 1) {
					return Placement.facing(Piece.TOILET, stallFacing);
				}
				if (cw == 5 && (h == 1 || h == 2)) {
					boolean open = (v == 1 && u == 10);
					boolean locked = (v == 2 && u == 8);
					return new Placement(Piece.STALL_DOOR, stallFacing, OfficePart.SINGLE, h == 2 ? 1 : 0, open, locked, 0);
				}
			}
			// Men's urinals on cw == 6 opposite sinks (u == 3, 5 in v0; u == 3 in v2)
			if (!allStalls && cw == 6 && h == 1 && (u == 3 || (v == 0 && u == 5))) {
				return Placement.facing(Piece.URINAL, stallFacing);
			}
		}
		return null;
	}

	/**
	 * Breakroom layout (3 variants): classic kitchenette + vending, cozy cafe lounge, or leaky abandoned breakroom.
	 */
	private static Placement breakroomPlacement(Level4Plan plan, RoomBox room,
			int rlx, int rlz, int rw, int rd, int h, int v) {
		if (nearDoor(plan, room, rlx, rlz)) return null;
		RoomFrame f = canonicalFrame(plan, room, rlx, rlz, rw, rd);
		int u = f.u(), cw = f.cw();
		Direction fromLow = f.fromLowWall();
		Direction fromHigh = f.fromHighWall();

		int lowW = f.flipW() ? 6 : 1;
		int highW = f.flipW() ? 1 : 6;
		boolean flipKitchen = rangeHitsDoor(plan, room, f.horizontal(), lowW, 2, 4)
				&& rangeHitsDoor(plan, room, f.horizontal(), lowW, 8, 4);
		int kitchenWCoord = flipKitchen ? highW : lowW;
		int kitchenStart = rangeHitsDoor(plan, room, f.horizontal(), kitchenWCoord, 2, 4) ? 8 : 2;
		int loungeStart = kitchenStart == 2 ? 8 : 2;
		int kCw = flipKitchen ? 6 : 1;
		int dripCw = flipKitchen ? 5 : 2;
		int wetCw = flipKitchen ? 4 : 3;
		int seatCw = flipKitchen ? 2 : 5;
		int coffeeCw = flipKitchen ? 4 : 3;
		Direction kFace = flipKitchen ? fromHigh : fromLow;
		Direction sFace = flipKitchen ? fromLow : fromHigh;
		int alongSign = (kFace == Direction.SOUTH || kFace == Direction.WEST) ? 1 : -1;

		// Wall clock at center of kitchen wall
		if (h == 3 && cw == kCw && u == 7) {
			return Placement.facing(Piece.WALL_CLOCK, kFace);
		}

		// Kitchenette bank along kCw: Fridge, Counter+Coffee, Sink, Counter (+ Upper Cabinets at h == 3)
		if (cw == kCw && u >= kitchenStart && u < kitchenStart + 4) {
			int idx = u - kitchenStart;
			if (idx == 0) {
				if (h == 1 || h == 2) {
					return new Placement(Piece.FRIDGE, kFace, OfficePart.SINGLE, 0, h == 2, v == 2, 0);
				}
				return null;
			}
			if (h == 3) {
				OfficePart cabShape = idx == 1 ? (alongSign > 0 ? OfficePart.LEFT : OfficePart.RIGHT)
						: (idx == 3 ? (alongSign > 0 ? OfficePart.RIGHT : OfficePart.LEFT) : OfficePart.MID);
				return Placement.part(Piece.UPPER_CABINET, kFace, cabShape, 0);
			}
			if (idx == 1) {
				if (h == 1) {
					OfficePart shape = alongSign > 0 ? OfficePart.LEFT : OfficePart.RIGHT;
					return Placement.part(Piece.KITCHEN_COUNTER, kFace, shape, 0);
				}
				if (h == 2) {
					return Placement.facing(Piece.COFFEE_MAKER, kFace);
				}
			} else if (idx == 2) {
				if (h == 1) {
					return new Placement(Piece.KITCHEN_SINK, kFace, OfficePart.SINGLE, 0, v == 2, false, 0);
				}
			} else {
				if (h == 1) {
					OfficePart shape = alongSign > 0 ? OfficePart.RIGHT : OfficePart.LEFT;
					return Placement.part(Piece.KITCHEN_COUNTER, kFace, shape, 0);
				}
			}
			return null;
		}

		// Hydration & Vending / Abandoned drip on kCw or dripCw opposite end
		if (cw == kCw && u == loungeStart && h == 1) {
			return Placement.facing(Piece.WATER_COOLER, kFace);
		}
		if (cw == kCw && u == loungeStart + 1 && h == 1 && v == 0) {
			return Placement.facing(Piece.VENDING, kFace);
		}
		if (v == 2 && cw == dripCw && u == kitchenStart + 2 && h == 1) {
			return Placement.of(Piece.DRIP_BUCKET);
		}
		if (v == 2 && cw == wetCw && u == kitchenStart + 2 && h == 1) {
			return Placement.facing(Piece.WET_FLOOR_SIGN, sFace);
		}

		// Seating bank across the aisle on seatCw (cafe sofa in v1, 2-block dining table in v0/v2)
		if (h == 1 && cw == seatCw && u >= loungeStart && u <= loungeStart + 1) {
			boolean first = (u == loungeStart);
			OfficePart part = first ? (sFace == Direction.NORTH || sFace == Direction.EAST ? OfficePart.LEFT : OfficePart.RIGHT)
					: (sFace == Direction.NORTH || sFace == Direction.EAST ? OfficePart.RIGHT : OfficePart.LEFT);
			return Placement.part(v == 1 ? Piece.LOBBY_SOFA : Piece.BREAKROOM_TABLE, sFace, part, 0);
		}
		if (h == 1 && v == 1 && cw == coffeeCw && u >= loungeStart && u <= loungeStart + 1) {
			boolean first = (u == loungeStart);
			OfficePart part = first ? (sFace == Direction.NORTH || sFace == Direction.EAST ? OfficePart.LEFT : OfficePart.RIGHT)
					: (sFace == Direction.NORTH || sFace == Direction.EAST ? OfficePart.RIGHT : OfficePart.LEFT);
			return Placement.part(Piece.COFFEE_TABLE, sFace, part, 0);
		}
		return null;
	}

	/**
	 * Corporate reception lobby layout (3 variants): HQ reception with company logo & walnut-slat accent wall,
	 * executive waiting lounge, or vacated moving-boxes lobby.
	 */
	private static Placement receptionLobbyPlacement(Level4Plan plan, RoomBox room,
			int rlx, int rlz, int rw, int rd, int h, int v) {
		if (nearDoor(plan, room, rlx, rlz)) return null;
		int[] pw = presentationWall(plan, room);
		int pCi = pw[0], pCj = pw[1], pDir = pw[2];

		Direction wallOutFacing = switch (pDir) {
			case NORTH -> Direction.SOUTH;
			case SOUTH -> Direction.NORTH;
			case WEST -> Direction.EAST;
			default -> Direction.WEST;
		};

		// 3-block brushed-metal company logo plaque mounted on the walnut-slat accent wall at h == 2
		if (h == 2) {
			boolean onLogoSpan = switch (pDir) {
				case NORTH -> rlz == 1 && rlx / CELL == pCi && rlx % CELL >= 2 && rlx % CELL <= 4;
				case SOUTH -> rlz == rd - 1 && rlx / CELL == pCi && rlx % CELL >= 2 && rlx % CELL <= 4;
				case WEST -> rlx == 1 && rlz / CELL == pCj && rlz % CELL >= 2 && rlz % CELL <= 4;
				default -> rlx == rw - 1 && rlz / CELL == pCj && rlz % CELL >= 2 && rlz % CELL <= 4;
			};
			if (onLogoSpan) {
				int along = (pDir == NORTH || pDir == SOUTH) ? (rlx % CELL) : (rlz % CELL);
				OfficePart part = switch (along) {
					case 2 -> (wallOutFacing == Direction.NORTH || wallOutFacing == Direction.EAST) ? OfficePart.LEFT : OfficePart.RIGHT;
					case 4 -> (wallOutFacing == Direction.NORTH || wallOutFacing == Direction.EAST) ? OfficePart.RIGHT : OfficePart.LEFT;
					default -> OfficePart.MID;
				};
				return Placement.part(Piece.COMPANY_LOGO, wallOutFacing, part, 0);
			}
			// Floor directory board alongside the accent wall (cell slot 1 or 5)
			if (isReceptionDirSpot(plan, room, rlx, rlz, rw, rd)) {
				return Placement.facing(Piece.DIRECTORY_BOARD, wallOutFacing);
			}
		}

		// Reception counter centered 2 blocks in front of the logo wall
		if (h == 1) {
			int boardCenterX = pCi * CELL + 3;
			int boardCenterZ = pCj * CELL + 3;
			int deskCenterX = switch (pDir) {
				case WEST -> 3;
				case EAST -> rw - 3;
				default -> boardCenterX;
			};
			int deskCenterZ = switch (pDir) {
				case NORTH -> 3;
				case SOUTH -> rd - 3;
				default -> boardCenterZ;
			};
			boolean horizontalCounter = (pDir == NORTH || pDir == SOUTH);
			if (horizontalCounter && rlz == deskCenterZ && Math.abs(rlx - deskCenterX) <= 1) {
				int off = rlx - deskCenterX;
				OfficePart part = off == 0 ? OfficePart.MID
						: (off < 0 ? (wallOutFacing == Direction.NORTH ? OfficePart.LEFT : OfficePart.RIGHT)
						: (wallOutFacing == Direction.NORTH ? OfficePart.RIGHT : OfficePart.LEFT));
				return Placement.part(Piece.RECEPTION_DESK, wallOutFacing, part, 0);
			}
			if (!horizontalCounter && rlx == deskCenterX && Math.abs(rlz - deskCenterZ) <= 1) {
				int off = rlz - deskCenterZ;
				OfficePart part = off == 0 ? OfficePart.MID
						: (off < 0 ? (wallOutFacing == Direction.EAST ? OfficePart.LEFT : OfficePart.RIGHT)
						: (wallOutFacing == Direction.EAST ? OfficePart.RIGHT : OfficePart.LEFT));
				return Placement.part(Piece.RECEPTION_DESK, wallOutFacing, part, 0);
			}

		// Waiting lounge sofa + low glass coffee table (pick first candidate anchor clear of archways & desk)
		Direction sofaFace = wallOutFacing.getOpposite();
		int sofaLen = (v == 2) ? 2 : 3;
		int[] anchor = pickLoungeAnchor(plan, room, pCi, pCj, pDir, rw, rd, horizontalCounter, deskCenterX, deskCenterZ);
		if (anchor != null) {
			int loungeX = anchor[0], loungeZ = anchor[1], len = Math.min(sofaLen, anchor[2]);
			int halfSpan = len / 2;
			if (horizontalCounter) {
				if (rlz == loungeZ && rlx >= loungeX - halfSpan && rlx < loungeX - halfSpan + len) {
					int idx = rlx - (loungeX - halfSpan);
					OfficePart sp = tableShape(idx, len);
					if (sofaFace == Direction.SOUTH || sofaFace == Direction.WEST) {
						if (sp == OfficePart.LEFT) sp = OfficePart.RIGHT;
						else if (sp == OfficePart.RIGHT) sp = OfficePart.LEFT;
					}
					return Placement.part(Piece.LOBBY_SOFA, sofaFace, sp, 0);
				}
				int coffeeZ = loungeZ + (pDir == NORTH ? -2 : 2);
				if (Math.abs(coffeeZ - deskCenterZ) >= 3
						&& rlz == coffeeZ && rlx >= loungeX - 1 && rlx <= loungeX) {
					return Placement.part(Piece.COFFEE_TABLE, sofaFace,
							rlx == loungeX - 1 ? OfficePart.LEFT : OfficePart.RIGHT, 0);
				}
			} else {
				if (rlx == loungeX && rlz >= loungeZ - halfSpan && rlz < loungeZ - halfSpan + len) {
					int idx = rlz - (loungeZ - halfSpan);
					OfficePart sp = tableShape(idx, len);
					if (sofaFace == Direction.SOUTH || sofaFace == Direction.WEST) {
						if (sp == OfficePart.LEFT) sp = OfficePart.RIGHT;
						else if (sp == OfficePart.RIGHT) sp = OfficePart.LEFT;
					}
					return Placement.part(Piece.LOBBY_SOFA, sofaFace, sp, 0);
				}
				int coffeeX = loungeX + (pDir == WEST ? -2 : 2);
				if (Math.abs(coffeeX - deskCenterX) >= 3
						&& rlx == coffeeX && rlz >= loungeZ - 1 && rlz <= loungeZ) {
					return Placement.part(Piece.COFFEE_TABLE, sofaFace,
							rlz == loungeZ - 1 ? OfficePart.LEFT : OfficePart.RIGHT, 0);
				}
			}
		}

			// Mail cart in vacated lobby variant (v == 2)
			if (v == 2 && rlx == rw - 2 && rlz == 2) {
				return Placement.facing(Piece.MAIL_CART, Direction.SOUTH);
			}
		}
		return null;
	}

	private static int[] pickLoungeAnchor(Level4Plan plan, RoomBox room, int pCi, int pCj, int pDir,
			int rw, int rd, boolean horizontalCounter, int deskCenterX, int deskCenterZ) {
		java.util.List<int[]> candidates = new java.util.ArrayList<>();
		if (horizontalCounter) {
			if (rd >= 14) {
				int z = (pDir == NORTH) ? rd - 2 : 2;
				candidates.add(new int[] {rw / 2, z});
				if (rw >= 14) {
					candidates.add(new int[] {(1 - pCi) * CELL + 3, z});
					candidates.add(new int[] {pCi * CELL + 3, z});
				}
				candidates.add(new int[] {rw / 2, (pDir == NORTH) ? rd - 4 : 4});
			} else {
				int x = (1 - pCi) * CELL + 3;
				int z1 = (pDir == NORTH) ? rd - 2 : 2;
				candidates.add(new int[] {x, z1});
				candidates.add(new int[] {x, 3});
			}
		} else {
			if (rw >= 14) {
				int x = (pDir == WEST) ? rw - 2 : 2;
				candidates.add(new int[] {x, rd / 2});
				if (rd >= 14) {
					candidates.add(new int[] {x, (1 - pCj) * CELL + 3});
					candidates.add(new int[] {x, pCj * CELL + 3});
				}
				candidates.add(new int[] {(pDir == WEST) ? rw - 4 : 4, rd / 2});
			} else {
				int z = (1 - pCj) * CELL + 3;
				int x1 = (pDir == WEST) ? rw - 2 : 2;
				candidates.add(new int[] {x1, z});
				candidates.add(new int[] {3, z});
			}
		}
		for (int x = 2; x < rw - 1; x++) {
			for (int z = 2; z < rd - 1; z++) {
				candidates.add(new int[] {x, z});
			}
		}
		for (int len : new int[] {3, 2}) {
			int half = len / 2;
			for (int[] c : candidates) {
				boolean ok = true;
				for (int k = -half; k < -half + len; k++) {
					int tx = horizontalCounter ? (c[0] + k) : c[0];
					int tz = horizontalCounter ? c[1] : (c[1] + k);
					if (tx < 1 || tx >= rw || tz < 1 || tz >= rd
							|| nearDoor(plan, room, tx, tz)
							|| (horizontalCounter && tz == deskCenterZ && Math.abs(tx - deskCenterX) <= 1)
							|| (!horizontalCounter && tx == deskCenterX && Math.abs(tz - deskCenterZ) <= 1)) {
						ok = false;
						break;
					}
				}
				if (ok) return new int[] {c[0], c[1], len};
			}
		}
		return null;
	}

	/**
	 * Copy & archive room layout (3 variants): print/binders room, dense records vault with archivist desk,
	 * or ransacked open-drawer archive room.
	 */
	private static Placement archiveRoomPlacement(Level4Plan plan, RoomBox room,
			int rlx, int rlz, int rw, int rd, int h, int v) {
		if (nearDoor(plan, room, rlx, rlz)) return null;
		RoomFrame f = canonicalFrame(plan, room, rlx, rlz, rw, rd);
		int u = f.u(), cw = f.cw();
		Direction lowFace = f.fromLowWall();
		Direction highFace = f.fromHighWall();

		if (h == 3 && cw == 1 && u == 5) {
			return Placement.facing(Piece.WALL_CLOCK, lowFace);
		}
		if (h != 1 && h != 2) return null;

		boolean flipU = rangeHitsDoor(plan, room, f.horizontal(), f.flipW() ? 6 : 1, 2, 3);
		int cu = flipU ? (f.uLen() - u) : u;

		// Row A (cw == 1): 3 steel filing cabinets (cu = 2..4) + 6 high-density archive shelves (cu = 6..11)
		if (cw == 1) {
			if (cu >= 2 && cu <= 4) {
				boolean drawerOpen = (v == 2 && ((cu == 2 && h == 2) || (cu == 3 && h == 1)));
				return new Placement(Piece.FILING_CABINET, lowFace, OfficePart.SINGLE, 0, h == 2, drawerOpen, 0);
			}
			if (cu >= 6 && cu <= 11) {
				int shelfStyle = v == 0 ? 0 : (v == 1 ? (cu % 2) : 2);
				return new Placement(Piece.ARCHIVE_SHELF, lowFace, OfficePart.SINGLE, shelfStyle, h == 2, false, 0);
			}
			return null;
		}

		// Row B (cw == 6): Archive shelving + Paper Shredder + Photocopier / Inspection Desk + Mail Cart
		if (cw == 6) {
			if (cu >= 2 && cu <= 5) {
				int shelfStyle = v == 0 ? 1 : (v == 1 ? ((cu + 1) % 2) : 2);
				return new Placement(Piece.ARCHIVE_SHELF, highFace, OfficePart.SINGLE, shelfStyle, h == 2, false, 0);
			}
			if (h == 1 && cu == 7) {
				return Placement.facing(Piece.PAPER_SHREDDER, highFace);
			}
			if (v == 1 && h == 1 && cu >= 9 && cu <= 10) {
				boolean leftEnd = (cu == 9) ^ flipU;
				OfficePart p = leftEnd ? OfficePart.LEFT : OfficePart.RIGHT;
				return Placement.part(Piece.WORKSTATION_DESK, highFace, p, 0);
			}
			if (v != 1 && h == 1 && cu == 9) {
				return Placement.facing(Piece.PHOTOCOPIER, highFace);
			}
			if (h == 1 && cu == 11) {
				return Placement.facing(Piece.MAIL_CART, highFace);
			}
		}
		return null;
	}

	/**
	 * Manager / Executive Office layout (3 variants): classic mahogany suite with lounge sofa,
	 * vault & archive suite with executive steel safe, or vacated relocation suite with open drawers.
	 */
	private static Placement managerOfficePlacement(Level4Plan plan, RoomBox room,
			int rlx, int rlz, int rw, int rd, int h, int v) {
		if (nearDoor(plan, room, rlx, rlz)) return null;
		int[] pw = presentationWall(plan, room);
		int pCi = pw[0], pCj = pw[1], pDir = pw[2];
		Direction wallOut = switch (pDir) {
			case NORTH -> Direction.SOUTH;
			case SOUTH -> Direction.NORTH;
			case WEST -> Direction.EAST;
			default -> Direction.WEST;
		};
		Direction deskFace = wallOut.getOpposite();
		boolean wallHorizontal = (pDir == NORTH || pDir == SOUTH);
		int cCoord = managerDeskAxisCoord(plan, room, pCi, pCj, wallHorizontal);

		int ci = room.i() + pCi;
		int cj = room.j() + pCj;
		int wallCoord = switch (pDir) {
			case NORTH -> pCj * CELL + 1;
			case SOUTH -> pCj * CELL + CELL - 1;
			case WEST -> pCi * CELL + 1;
			default -> pCi * CELL + CELL - 1;
		};
		int dirSign = (pDir == NORTH || pDir == WEST) ? 1 : -1;
		int depth = (wallHorizontal ? rlz : rlx) - wallCoord;
		depth *= dirSign;
		int along = wallHorizontal ? rlx : rlz;

		// Depth 0: wall-hugging bookshelves & diploma frame
		if (depth == 0) {
			if (h == 2 && along == cCoord) {
				return Placement.facing(Piece.DIPLOMA_FRAME, wallOut);
			}
			if ((h == 1 || h == 2) && Math.abs(along - cCoord) == 1) {
				int bookStyle = (v + (along < cCoord ? 0 : 1)) % 3;
				return new Placement(Piece.BOOKSHELF, wallOut, OfficePart.SINGLE, bookStyle, h == 2, false, 0);
			}
		}
		// Depth 1: leather executive chair
		if (depth == 1 && h == 1 && along == cCoord) {
			return Placement.facing(Piece.EXECUTIVE_CHAIR, wallOut);
		}
		// Depth 2: 3-wide mahogany executive desk + banker's lamp on left end
		if (depth == 2 && Math.abs(along - cCoord) <= 1) {
			if (h == 1) {
				int off = along - cCoord;
				OfficePart part = off == 0 ? OfficePart.MID
						: (off < 0 ? (deskFace == Direction.NORTH || deskFace == Direction.EAST ? OfficePart.LEFT : OfficePart.RIGHT)
						: (deskFace == Direction.NORTH || deskFace == Direction.EAST ? OfficePart.RIGHT : OfficePart.LEFT));
				return Placement.part(Piece.EXECUTIVE_DESK, deskFace, part, 0);
			}
			int lampAlong = (cCoord % CELL == 2) ? cCoord + 1 : cCoord - 1;
			if (h == 2 && along == lampAlong) {
				return new Placement(Piece.DESK_LAMP, wallOut, OfficePart.SINGLE, 0, v != 2, false, 0);
			}
		}

		// Secondary bay away from the desk cell (rw == 14 uses other Ci; rd == 14 uses other Cj)
		boolean twoCols = room.w() > 1;
		int otherX = twoCols ? (1 - pCi) * CELL + 3 : 3;
		int otherZ = twoCols ? 3 : (1 - pCj) * CELL + 3;
		if (twoCols) {
			int endX = (pCi == 0) ? rw - 1 : 1;
			Direction endFace = (pCi == 0) ? Direction.WEST : Direction.EAST;
			if (h == 3 && rlx == endX && rlz == 3) {
				return Placement.facing(Piece.WALL_CLOCK, endFace);
			}
			if (v == 0) {
				if (h == 1 && rlz == 1 && Math.abs(rlx - otherX) <= 1 && rlx <= otherX) {
					OfficePart p = (rlx < otherX) ? OfficePart.RIGHT : OfficePart.LEFT;
					return Placement.part(Piece.LOBBY_SOFA, Direction.SOUTH, p, 0);
				}
				if (h == 1 && rlz == 3 && rlx == otherX) {
					return Placement.part(Piece.COFFEE_TABLE, Direction.SOUTH, OfficePart.SINGLE, 0);
				}
			} else if (v == 1) {
				if (h == 1 && rlx == endX && rlz == 1) {
					return Placement.facing(Piece.STEEL_SAFE, endFace);
				}
				if ((h == 1 || h == 2) && rlx == endX && rlz == 5) {
					return new Placement(Piece.FILING_CABINET, endFace, OfficePart.SINGLE, 0, h == 2, false, 0);
				}
			} else {
				if ((h == 1 || h == 2) && rlx == endX && rlz == 1) {
					return new Placement(Piece.FILING_CABINET, endFace, OfficePart.SINGLE, 0, h == 2, h == 2, 0);
				}
				if (h == 1 && rlx == endX && rlz == 5) {
					return Placement.facing(Piece.PAPER_SHREDDER, endFace);
				}
			}
		} else {
			int endZ = (pCj == 0) ? rd - 1 : 1;
			Direction endFace = (pCj == 0) ? Direction.NORTH : Direction.SOUTH;
			if (h == 3 && rlz == endZ && rlx == 3) {
				return Placement.facing(Piece.WALL_CLOCK, endFace);
			}
			if (v == 0) {
				if (h == 1 && rlx == 1 && Math.abs(rlz - otherZ) <= 1 && rlz <= otherZ) {
					OfficePart p = (rlz < otherZ) ? OfficePart.LEFT : OfficePart.RIGHT;
					return Placement.part(Piece.LOBBY_SOFA, Direction.EAST, p, 0);
				}
				if (h == 1 && rlx == 3 && rlz == otherZ) {
					return Placement.part(Piece.COFFEE_TABLE, Direction.EAST, OfficePart.SINGLE, 0);
				}
			} else if (v == 1) {
				if (h == 1 && rlz == endZ && rlx == 1) {
					return Placement.facing(Piece.STEEL_SAFE, endFace);
				}
				if ((h == 1 || h == 2) && rlz == endZ && rlx == 5) {
					return new Placement(Piece.FILING_CABINET, endFace, OfficePart.SINGLE, 0, h == 2, false, 0);
				}
			} else {
				if ((h == 1 || h == 2) && rlz == endZ && rlx == 1) {
					return new Placement(Piece.FILING_CABINET, endFace, OfficePart.SINGLE, 0, h == 2, h == 2, 0);
				}
				if (h == 1 && rlz == endZ && rlx == 5) {
					return Placement.facing(Piece.PAPER_SHREDDER, endFace);
				}
			}
		}
		return null;
	}

	private static int managerDeskAxisCoord(Level4Plan plan, RoomBox room, int pCi, int pCj, boolean wallHorizontal) {
		int base = (wallHorizontal ? pCi : pCj) * CELL;
		int c = Level4Plan.cell(room.i() + pCi, room.j() + pCj);
		if (wallHorizontal) {
			if (pCi == 0 && plan.edge(c, WEST) == Edge.DOOR) return base + 4;
			if (pCi == room.w() - 1 && plan.edge(c, EAST) == Edge.DOOR) return base + 2;
		} else {
			if (pCj == 0 && plan.edge(c, NORTH) == Edge.DOOR) return base + 4;
			if (pCj == room.h() - 1 && plan.edge(c, SOUTH) == Edge.DOOR) return base + 2;
		}
		return base + 3;
	}

	/**
	 * Server / Wiring Room layout (3 variants): operational dual-rack aisle, amber fan-fault diagnostics bay,
	 * or half-decommissioned cold aisle with overhead cable trays and condensate leak.
	 */
	private static Placement serverRoomPlacement(Level4Plan plan, RoomBox room,
			int rlx, int rlz, int rw, int rd, int h, int v) {
		RoomFrame f = canonicalFrame(plan, room, rlx, rlz, rw, rd);
		int u = f.u(), cw = f.cw();
		if (h == 4) {
			if (cw == 3 && u >= 1 && u <= f.uLen() - 1) {
				return Placement.facing(Piece.CABLE_TRAY, f.horizontal() ? Direction.EAST : Direction.SOUTH);
			}
			return null;
		}
		if (nearDoor(plan, room, rlx, rlz)) return null;

		Direction lowFace = f.fromLowWall();
		Direction highFace = f.fromHighWall();
		boolean flipU = rangeHitsDoor(plan, room, f.horizontal(), f.flipW() ? 6 : 1, 2, 3);
		int cu = flipU ? (f.uLen() - u) : u;

		if (h == 3 && cw == 6 && cu == 6) {
			return Placement.facing(Piece.WALL_CLOCK, highFace);
		}
		if (h == 1 && v == 2) {
			if (cw == 4 && cu == 7) return Placement.facing(Piece.WET_FLOOR_SIGN, highFace);
			if (cw == 2 && cu == 8) return Placement.of(Piece.DRIP_BUCKET);
		}
		if (h != 1 && h != 2) return null;

		if (cw == 1) {
			if ((cu >= 2 && cu <= 5) || (cu >= 9 && cu <= 12)) {
				int style = v == 0 ? 0
						: (v == 1 ? (cu % 2 == 0 ? 0 : 1)
						: (cu >= 9 ? 2 : (cu % 2 == 0 ? 1 : 2)));
				return new Placement(Piece.SERVER_RACK, lowFace, OfficePart.SINGLE, style, h == 2, false, 0);
			}
			if (h == 1 && cu == 7) {
				return Placement.part(Piece.UPS_UNIT, lowFace, OfficePart.SINGLE, v == 0 ? 0 : 1);
			}
			return null;
		}

		if (cw == 6) {
			if (cu >= 2 && cu <= 4) {
				int style = v == 2 ? 2 : (cu == 3 ? v : 0);
				return new Placement(Piece.SERVER_RACK, highFace, OfficePart.SINGLE, style, h == 2, false, 0);
			}
			if (h == 1 && cu == 6) {
				return Placement.facing(Piece.PATCH_CONSOLE, highFace);
			}
			if (h == 1 && cu == 8) {
				return Placement.part(Piece.UPS_UNIT, highFace, OfficePart.SINGLE, v == 2 ? 1 : 0);
			}
			if (cu >= 10 && cu <= 12) {
				int style = v == 0 ? 0 : (v == 1 ? 1 : 2);
				return new Placement(Piece.SERVER_RACK, highFace, OfficePart.SINGLE, style, h == 2, false, 0);
			}
		}
		return null;
	}

	/**
	 * 1x1 Janitor / Utility Closet layout (3 variants): mop sink, galvanized supply shelving,
	 * yellow rolling mop cart, and Variant 2 running tap with wet floor sign and bucket.
	 */
	private static Placement janitorClosetPlacement(Level4Plan plan, RoomBox room,
			int rlx, int rlz, int rw, int rd, int h, int v) {
		if (nearDoor(plan, room, rlx, rlz)) return null;
		if (h != 1 && h != 2) return null;

		int c = Level4Plan.cell(room.i(), room.j());
		int doorDir = SOUTH;
		for (int d : new int[] {SOUTH, NORTH, EAST, WEST}) {
			if (plan.edge(c, d) == Edge.DOOR) {
				doorDir = d;
				break;
			}
		}

		int tx, tz;
		Direction backFace, leftFace, rightFace;
		if (doorDir == SOUTH) {
			tx = rlx; tz = rlz;
			backFace = Direction.SOUTH; leftFace = Direction.EAST; rightFace = Direction.WEST;
		} else if (doorDir == NORTH) {
			tx = rlx; tz = 6 - rlz;
			backFace = Direction.NORTH; leftFace = Direction.EAST; rightFace = Direction.WEST;
		} else if (doorDir == EAST) {
			tx = rlz; tz = rlx;
			backFace = Direction.EAST; leftFace = Direction.SOUTH; rightFace = Direction.NORTH;
		} else {
			tx = rlz; tz = 6 - rlx;
			backFace = Direction.WEST; leftFace = Direction.SOUTH; rightFace = Direction.NORTH;
		}

		if (tz == 1) {
			if (h == 1 && tx == 3) {
				return new Placement(Piece.MOP_SINK, backFace, OfficePart.SINGLE, 0, v == 2, false, 0);
			}
			if (tx == 1 || tx == 5) {
				int shelfStyle = (v + (tx == 1 ? 0 : 1)) % 3;
				return new Placement(Piece.UTILITY_SHELF, backFace, OfficePart.SINGLE, shelfStyle, h == 2, false, 0);
			}
		}
		if (tz == 3 && tx == 1 && h == 1) {
			return Placement.facing(Piece.JANITOR_CART, leftFace);
		}
		if (tz == 3 && tx == 5) {
			if (v == 0 && (h == 1 || h == 2)) {
				return new Placement(Piece.UTILITY_SHELF, rightFace, OfficePart.SINGLE, 0, h == 2, false, 0);
			}
			if (v == 1 && h == 1) {
				return Placement.of(Piece.ALMOND_CLUSTER);
			}
			if (v == 2 && h == 1) {
				return Placement.facing(Piece.WET_FLOOR_SIGN, rightFace);
			}
		}
		return null;
	}

	private static boolean rangeHitsDoor(Level4Plan plan, RoomBox room, boolean horizontal, int wCoord, int uStart, int count) {
		for (int u = uStart; u < uStart + count; u++) {
			int lx = horizontal ? u : wCoord;
			int lz = horizontal ? wCoord : u;
			if (nearDoor(plan, room, lx, lz)) return true;
		}
		return false;
	}

	/** Keeps a 3x2 vestibule clear inside every doorway or wide lobby archway so furniture never blocks entry. */
	static boolean nearDoor(Level4Plan plan, RoomBox room, int rlx, int rlz) {
		int rw = room.w() * CELL, rd = room.h() * CELL;
		for (int a = room.i(); a < room.i() + room.w(); a++) {
			int dlx = (a - room.i()) * CELL + 3;
			Edge nEdge = plan.edge(Level4Plan.cell(a, room.j()), NORTH);
			if ((nEdge == Edge.DOOR || (room.kind() == ZoneKind.RECEPTION_LOBBY && nEdge == Edge.OPEN))
					&& Math.abs(rlx - dlx) <= 1 && rlz <= 2) {
				return true;
			}
			Edge sEdge = plan.edge(Level4Plan.cell(a, room.j() + room.h() - 1), SOUTH);
			if ((sEdge == Edge.DOOR || (room.kind() == ZoneKind.RECEPTION_LOBBY && sEdge == Edge.OPEN))
					&& Math.abs(rlx - dlx) <= 1 && rlz >= rd - 2) {
				return true;
			}
		}
		for (int b = room.j(); b < room.j() + room.h(); b++) {
			int dlz = (b - room.j()) * CELL + 3;
			Edge wEdge = plan.edge(Level4Plan.cell(room.i(), b), WEST);
			if ((wEdge == Edge.DOOR || (room.kind() == ZoneKind.RECEPTION_LOBBY && wEdge == Edge.OPEN))
					&& rlx <= 2 && Math.abs(rlz - dlz) <= 1) {
				return true;
			}
			Edge eEdge = plan.edge(Level4Plan.cell(room.i() + room.w() - 1, b), EAST);
			if ((eEdge == Edge.DOOR || (room.kind() == ZoneKind.RECEPTION_LOBBY && eEdge == Edge.OPEN))
					&& rlx >= rw - 2 && Math.abs(rlz - dlz) <= 1) {
				return true;
			}
		}
		return false;
	}

	/** Places 3D Blender props inside office rooms on first chunk generation (strictly single-chunk safe). */
	static boolean populateProps(LevelChunk chunk, int minX, int minZ, long seed) {
		boolean any = false;
		for (int x = minX; x <= minX + 15; x++) {
			for (int z = minZ; z <= minZ + 15; z++) {
				Tile tile = Level4Layout.tile(seed, x, z);
				if (!isOfficeZone(tile.zone()) || tile.kind() != Kind.AIR) continue;
				int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
				Level4Plan plan = Level4Plan.of(seed, rx, rz);
				int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
				int c = Level4Plan.cell(lx / CELL, lz / CELL);
				if (plan.roomId[c] < 0) continue;
				RoomBox room = plan.rooms.get(plan.roomId[c]);
				int rlx = lx - room.i() * CELL, rlz = lz - room.j() * CELL;
				if (nearDoor(plan, room, rlx, rlz)) continue;
				int v = variant(seed, rx, rz, room);
				BlockPos pos = new BlockPos(x, FLOOR_Y + 1, z);

				if (tile.zone() == ZoneKind.MEETING_ROOM) {
					any |= populateMeetingProp(chunk, minX, minZ, plan, room, pos, rlx, rlz, v);
				} else if (tile.zone() == ZoneKind.CUBICLE_FARM) {
					any |= populateCubicleProp(chunk, minX, minZ, pos, rlx, rlz, x, z, v);
				} else if (tile.zone() == ZoneKind.RESTROOM && v == 1) {
					// Wall first-aid kit on a clear wall corner in women's restroom
					if (rlx == 1 && rlz == 1 && chunk.getBlockState(pos).isAir() && chunk.getBlockState(pos.above()).isAir()) {
						placeProp(chunk, pos.above(), BackroomsProps.PROP_WALL_FIRST_AID_KIT, Direction.EAST);
						any = true;
					}
				} else if (tile.zone() == ZoneKind.BREAKROOM) {
					any |= populateBreakroomProp(chunk, minX, minZ, pos, rlx, rlz, v);
				} else if (tile.zone() == ZoneKind.RECEPTION_LOBBY) {
					any |= populateReceptionProp(chunk, minX, minZ, plan, room, pos, rlx, rlz, v);
				} else if (tile.zone() == ZoneKind.ARCHIVE_ROOM) {
					any |= populateArchiveProp(chunk, minX, minZ, pos, rlx, rlz, v);
				} else if (tile.zone() == ZoneKind.MANAGER_OFFICE) {
					any |= populateManagerProp(chunk, minX, minZ, plan, room, pos, rlx, rlz, v);
				}
			}
		}
		return any;
	}

	private static boolean populateBreakroomProp(LevelChunk chunk, int minX, int minZ, BlockPos pos,
			int rlx, int rlz, int v) {
		BlockState here = chunk.getBlockState(pos);
		if (here.is(Level4Blocks.OFFICE_KITCHEN_COUNTER) && chunk.getBlockState(pos.above()).isAir()) {
			Direction face = here.getValue(Level4OfficeBlocks.FACING);
			return tryPlaceOnSurface(chunk, minX, minZ, pos.above(), BackroomsProps.PROP_MICROWAVE, face);
		}
		if (!here.isAir() || !chunk.getBlockState(pos.above()).isAir()) return false;
		if (v != 1) {
			for (Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
				BlockPos adj = pos.relative(d);
				if (adj.getX() < minX || adj.getX() > minX + 15 || adj.getZ() < minZ || adj.getZ() > minZ + 15) continue;
				BlockState adjState = chunk.getBlockState(adj);
				if (adjState.is(Level4Blocks.OFFICE_BREAKROOM_TABLE)) {
					Direction tf = adjState.getValue(Level4OfficeBlocks.FACING);
					if (d.getAxis() == tf.getAxis()) {
						placeProp(chunk, pos, BackroomsProps.PROP_WOOD_CHAIR, d);
						return true;
					}
				}
			}
		}
		if (v == 1 && rlx == 1 && rlz == 1) {
			placeProp(chunk, pos, BackroomsProps.PROP_POTTED_PLANT_PLASTIC, Direction.SOUTH);
			return true;
		}
		return false;
	}

	private static boolean populateReceptionProp(LevelChunk chunk, int minX, int minZ, Level4Plan plan, RoomBox room,
			BlockPos pos, int rlx, int rlz, int v) {
		BlockState here = chunk.getBlockState(pos);
		if (here.is(Level4Blocks.OFFICE_RECEPTION_DESK)
				&& here.getValue(Level4OfficeBlocks.SHAPE) == OfficePart.MID) {
			Direction face = here.getValue(Level4OfficeBlocks.FACING);
			Block pc = v == 2 ? BackroomsProps.PROP_DESKTOP_COMPUTER_DAMAGED : BackroomsProps.PROP_DESKTOP_COMPUTER;
			boolean placed = tryPlaceOnSurface(chunk, minX, minZ, pos.above(), pc, face);
			BlockPos chairPos = pos.relative(face.getOpposite());
			if (chairPos.getX() >= minX && chairPos.getX() <= minX + 15
					&& chairPos.getZ() >= minZ && chairPos.getZ() <= minZ + 15
					&& chunk.getBlockState(chairPos).isAir()
					&& chunk.getBlockState(chairPos.above()).isAir()) {
				placeProp(chunk, chairPos, BackroomsProps.PROP_OFFICE_CHAIR, face);
				placed = true;
			}
			return placed;
		}
		int[] pw = presentationWall(plan, room);
		if (here.isAir() && chunk.getBlockState(pos.above()).isAir()
				&& rlx == 1 && rlz == 1 && pw[2] != NORTH && pw[2] != WEST) {
			if (v == 2 && pos.getX() >= minX + 1 && pos.getX() <= minX + 14 && pos.getZ() >= minZ + 1 && pos.getZ() <= minZ + 14
					&& canFitMulti(chunk, minX, minZ, pos, BackroomsProps.PROP_CARDBOARD_PILE, Direction.EAST)) {
				placeProp(chunk, pos, BackroomsProps.PROP_CARDBOARD_PILE, Direction.EAST);
				return true;
			}
			placeProp(chunk, pos, BackroomsProps.PROP_POTTED_PLANT_PLASTIC, Direction.SOUTH);
			return true;
		}
		return false;
	}

	private static boolean populateArchiveProp(LevelChunk chunk, int minX, int minZ, BlockPos pos,
			int rlx, int rlz, int v) {
		BlockState here = chunk.getBlockState(pos);
		if (v == 1 && here.is(Level4Blocks.OFFICE_WORKSTATION_DESK)) {
			Direction face = here.getValue(Level4OfficeBlocks.FACING);
			boolean placed = false;
			if (here.getValue(Level4OfficeBlocks.SHAPE) == OfficePart.LEFT) {
				placed |= tryPlaceOnSurface(chunk, minX, minZ, pos.above(), BackroomsProps.PROP_DESKTOP_COMPUTER, face);
			}
			BlockPos chairPos = pos.relative(face);
			if (chairPos.getX() >= minX && chairPos.getX() <= minX + 15
					&& chairPos.getZ() >= minZ && chairPos.getZ() <= minZ + 15
					&& chunk.getBlockState(chairPos).isAir()
					&& chunk.getBlockState(chairPos.above()).isAir()) {
				placeProp(chunk, chairPos, BackroomsProps.PROP_OFFICE_CHAIR, face.getOpposite());
				placed = true;
			}
			return placed;
		}
		if (v == 2 && rlx == 2 && rlz == 2 && here.isAir() && chunk.getBlockState(pos.above()).isAir()
				&& pos.getX() >= minX + 1 && pos.getX() <= minX + 14 && pos.getZ() >= minZ + 1 && pos.getZ() <= minZ + 14
				&& canFitMulti(chunk, minX, minZ, pos, BackroomsProps.PROP_CARDBOARD_PILE, Direction.EAST)) {
			placeProp(chunk, pos, BackroomsProps.PROP_CARDBOARD_PILE, Direction.EAST);
			return true;
		}
		return false;
	}

	private static boolean populateMeetingProp(LevelChunk chunk, int minX, int minZ, Level4Plan plan, RoomBox room,
			BlockPos pos, int rlx, int rlz, int v) {
		BlockState here = chunk.getBlockState(pos);
		if (here.is(Level4Blocks.OFFICE_CONFERENCE_TABLE)) {
			if (v >= 1 && (rlx + rlz) % 2 == 0) {
				Block pc = v == 2 ? BackroomsProps.PROP_DESKTOP_COMPUTER_DAMAGED : BackroomsProps.PROP_DESKTOP_COMPUTER;
				Direction face = here.getValue(Level4OfficeBlocks.FACING);
				return tryPlaceOnSurface(chunk, minX, minZ, pos.above(), pc, face);
			}
			return false;
		}
		if (!here.isAir() || !chunk.getBlockState(pos.above()).isAir()) return false;

		// Check adjacent table for placing chairs around it
		for (Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
			BlockPos adj = pos.relative(d);
			if (adj.getX() < minX || adj.getX() > minX + 15 || adj.getZ() < minZ || adj.getZ() > minZ + 15) continue;
			BlockState adjState = chunk.getBlockState(adj);
			if (adjState.is(Level4Blocks.OFFICE_CONFERENCE_TABLE)) {
				Direction tableFace = adjState.getValue(Level4OfficeBlocks.FACING);
				// Only place chairs along the long sides of the table (perpendicular to table length)
				if (d.getAxis() == tableFace.getAxis()) {
					Direction chairFace = (v == 2 && (rlx + rlz) % 2 == 0) ? d.getClockWise() : d;
					placeProp(chunk, pos, BackroomsProps.PROP_OFFICE_CHAIR, chairFace);
					return true;
				}
			}
		}

		// Corner potted plant or file cabinet away from presentation wall
		int rw = room.w() * CELL, rd = room.h() * CELL;
		int[] pw = presentationWall(plan, room);
		if (rlx == 1 && rlz == 1 && pw[2] != NORTH && pw[2] != WEST) {
			placeProp(chunk, pos, BackroomsProps.PROP_POTTED_PLANT_PLASTIC, Direction.SOUTH);
			return true;
		} else if (v == 1 && rlx == rw - 1 && rlz == rd - 1 && pw[2] != SOUTH && pw[2] != EAST) {
			placeProp(chunk, pos, BackroomsProps.PROP_FILE_CABINET, Direction.NORTH);
			return true;
		}
		return false;
	}

	private static boolean populateCubicleProp(LevelChunk chunk, int minX, int minZ, BlockPos pos,
			int rlx, int rlz, int x, int z, int v) {
		boolean any = false;
		BlockState here = chunk.getBlockState(pos);
		if (here.is(Level4Blocks.OFFICE_WORKSTATION_DESK)) {
			Direction face = here.getValue(Level4OfficeBlocks.FACING);
			if (Math.floorMod(x + z, 2) == 0 || v == 1) {
				Block pc = (v == 2 && Math.floorMod(x, 3) == 0)
						? BackroomsProps.PROP_DESKTOP_COMPUTER_DAMAGED
						: BackroomsProps.PROP_DESKTOP_COMPUTER;
				any |= tryPlaceOnSurface(chunk, minX, minZ, pos.above(), pc, face);
			}
			// Place office chair directly in front of the desk (within same chunk)
			BlockPos chairPos = pos.relative(face);
			if (chairPos.getX() >= minX && chairPos.getX() <= minX + 15
					&& chairPos.getZ() >= minZ && chairPos.getZ() <= minZ + 15
					&& chunk.getBlockState(chairPos).isAir()
					&& chunk.getBlockState(chairPos.above()).isAir()) {
				placeProp(chunk, chairPos, BackroomsProps.PROP_OFFICE_CHAIR, face.getOpposite());
				any = true;
			}
			return any;
		}
		if (v == 2 && rlx % CELL == 0 && rlz % CELL == 3 && here.isAir()
				&& x >= minX + 1 && x <= minX + 14 && z >= minZ + 1 && z <= minZ + 14) {
			if (canFitMulti(chunk, minX, minZ, pos, BackroomsProps.PROP_CARDBOARD_PILE, Direction.EAST)) {
				placeProp(chunk, pos, BackroomsProps.PROP_CARDBOARD_PILE, Direction.EAST);
				return true;
			}
		}
		return false;
	}

	private static boolean populateManagerProp(LevelChunk chunk, int minX, int minZ, Level4Plan plan, RoomBox room,
			BlockPos pos, int rlx, int rlz, int v) {
		BlockState here = chunk.getBlockState(pos);
		if (here.is(Level4Blocks.OFFICE_EXECUTIVE_DESK)) {
			Direction deskFace = here.getValue(Level4OfficeBlocks.FACING);
			if (here.getValue(Level4OfficeBlocks.SHAPE) == OfficePart.MID && chunk.getBlockState(pos.above()).isAir()) {
				return tryPlaceOnSurface(chunk, minX, minZ, pos.above(), BackroomsProps.PROP_DESKTOP_COMPUTER, deskFace);
			}
			return false;
		}
		if (!here.isAir() || !chunk.getBlockState(pos.above()).isAir()) return false;
		for (Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
			BlockPos adj = pos.relative(d);
			if (adj.getX() < minX || adj.getX() > minX + 15 || adj.getZ() < minZ || adj.getZ() > minZ + 15) continue;
			BlockState adjState = chunk.getBlockState(adj);
			if (adjState.is(Level4Blocks.OFFICE_EXECUTIVE_DESK) && d == adjState.getValue(Level4OfficeBlocks.FACING)
					&& adjState.getValue(Level4OfficeBlocks.SHAPE) != OfficePart.MID) {
				placeProp(chunk, pos, BackroomsProps.PROP_OFFICE_CHAIR, d);
				return true;
			}
		}
		int[] pw = presentationWall(plan, room);
		if (v == 0 && rlx == 1 && rlz == 5 && pw[2] != SOUTH && pw[2] != WEST) {
			placeProp(chunk, pos, BackroomsProps.PROP_POTTED_PLANT_PLASTIC, Direction.NORTH);
			return true;
		}
		if (v == 2 && rlx % CELL == 3 && rlz % CELL == 4
				&& canFitMulti(chunk, minX, minZ, pos, BackroomsProps.PROP_CARDBOARD_PILE, Direction.NORTH)) {
			placeProp(chunk, pos, BackroomsProps.PROP_CARDBOARD_PILE, Direction.NORTH);
			return true;
		}
		return false;
	}

	private static boolean canFitMulti(LevelChunk chunk, int minX, int minZ, BlockPos masterPos, Block block, Direction facing) {
		if (!(block instanceof MultiPartPropBlock multi)) return false;
		for (BlockPos p : multi.occupiedPositions(masterPos, facing)) {
			if (p.getX() < minX || p.getX() > minX + 15 || p.getZ() < minZ || p.getZ() > minZ + 15) return false;
			if (!chunk.getBlockState(p).isAir()) return false;
		}
		return true;
	}

	private static boolean tryPlaceOnSurface(LevelChunk chunk, int minX, int minZ, BlockPos pos, Block block, Direction facing) {
		if (pos.getX() < minX || pos.getX() > minX + 15 || pos.getZ() < minZ || pos.getZ() > minZ + 15) return false;
		if (!chunk.getBlockState(pos).isAir()) return false;
		placeProp(chunk, pos, block, facing);
		return true;
	}

	private static void placeProp(LevelChunk chunk, BlockPos masterPos, Block block, Direction facing) {
		BlockState state = block.defaultBlockState();
		if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
			state = state.setValue(HorizontalDirectionalBlock.FACING, facing);
		}
		chunk.setBlockState(masterPos, state, 0);
		if (block instanceof MultiPartPropBlock multi) {
			chunk.setBlockEntity(new PropBlockEntity(masterPos, state));
			BlockState partState = BackroomsProps.PROP_PART.defaultBlockState();
			for (BlockPos cell : multi.occupiedPositions(masterPos, facing)) {
				if (cell.equals(masterPos)) continue;
				chunk.setBlockState(cell, partState, 0);
				PropBlockEntity be = new PropBlockEntity(cell, partState);
				be.setMasterPos(masterPos);
				chunk.setBlockEntity(be);
			}
		} else if (block instanceof BlenderSinglePropBlock) {
			chunk.setBlockEntity(new PropBlockEntity(masterPos, state));
		}
	}
}
