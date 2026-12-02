package dev.noclip.backrooms.level5;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.HashMap;
import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.level3.Level3Blocks;
import dev.noclip.backrooms.level4.Level4Blocks;
import dev.noclip.backrooms.level5.Level5Layout.Kind;
import dev.noclip.backrooms.level5.Level5Layout.Tile;
import dev.noclip.backrooms.level5.Level5Plan.CorridorVariant;
import dev.noclip.backrooms.level5.Level5Plan.Edge;
import dev.noclip.backrooms.level5.Level5Plan.ZoneKind;
import dev.noclip.backrooms.level5.Level5PoiPlan.PlacedPoi;
import dev.noclip.backrooms.props.BackroomsProps;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Generates Level 5 ("Terror Hotel") including all Phase 1–3 structural variations:
 * Main Hall corridors (Jogged, Curved, Alcove, Bricked-Up Doors), Suites &amp; Adjoining rooms,
 * Column Lobbies, 3-bay Lift Lobbies, Beverly Room (plus Hundred-Doors variant), Dining Hall,
 * 2-tier Library, Bar Lounge, Grand Staircase Atrium, Palm Court, empty Banquet Hall, Mirror Hall,
 * and Boiler Room walkways, Crawlspaces, Machinery, 8-deep Pits, 2-tier Catwalks, Furnace Rooms,
 * Moth Hives, and the deep Level-6 Descent shaft.
 */
final class Level5ChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level5ChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level5ChunkGenerator::new, generator -> generator.biomeSource);

	static final int FLOOR_Y = Level5Layout.FLOOR_Y;
	static final int MIN_Y = 0;
	static final int HEIGHT = 64;
	static final int MAX_Y = MIN_Y + HEIGHT - 1;
	static final int ZONE_MARKER_Y = MAX_Y - 1;

	Level5ChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	static long planSeed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(Level5.id("level_5_plan")).at(0, 0, 0).nextLong();
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		Level5Plan plan = Level5Layout.plan(seed, x, z);
		Tile tile = Level5Layout.tile(seed, x, z);
		PlacedPoi poi = Level5PoiPlan.atCell(seed, x, z);
		return furnished(seed, x, y, z, plan, tile, poi);
	}

	/** Where the big pieces of one 7x7 cell ended up: local position -> state (air where a piece found no room). */
	private static final Map<CellKey, Map<BlockPos, BlockState>> FURNITURE = new ConcurrentHashMap<>();

	private record CellKey(long seed, int x, int z) {
	}

	/** The column as generated, with every multi-cell piece spread over its footprint. */
	private static BlockState furnished(long seed, int x, int y, int z, Level5Plan plan, Tile tile, PlacedPoi poi) {
		if (y > FLOOR_Y && y <= FLOOR_Y + 3) {
			CellKey key = new CellKey(seed, Math.floorDiv(x, Level5Plan.CELL), Math.floorDiv(z, Level5Plan.CELL));
			if (FURNITURE.size() > 4096) FURNITURE.clear();
			Map<BlockPos, BlockState> pieces = FURNITURE.get(key);
			if (pieces == null) {
				pieces = arrange(seed, key.x() * Level5Plan.CELL, key.z() * Level5Plan.CELL);
				FURNITURE.put(key, pieces);
			}
			BlockState piece = pieces.get(new BlockPos(tile.lx(), y, tile.lz()));
			if (piece != null) return piece;
		}
		BlockState state = blockAtColumn(seed, x, y, z, plan, tile, poi);
		// A lamp, bell or phone whose table moved away (or never fitted over the bed) is left out rather than floating.
		if (y == FLOOR_Y + 2 && (state.is(Level5Blocks.HOTEL_BANKER_LAMP) || state.is(Level5Blocks.HOTEL_SERVICE_BELL)
				|| state.is(Level5Blocks.HOTEL_ROTARY_PHONE))) {
			BlockState under = furnished(seed, x, y - 1, z, plan, tile, poi);
			if (under.isAir() || under.is(Level5Blocks.HOTEL_BRASS_BED)) return Blocks.AIR.defaultBlockState();
		}
		// A valve wheel needs something behind it; large rooms drop the wall the generator expected.
		if (state.is(Level5Blocks.BOILER_HANDWHEEL)) {
			Direction back = state.getValue(Level5FacingBlock.FACING).getOpposite();
			if (blockAt(seed, x + back.getStepX(), y, z + back.getStepZ()).isAir()) return Blocks.AIR.defaultBlockState();
		}
		return state;
	}

	static BlockState raw(long seed, int x, int y, int z) {
		return blockAtColumn(seed, x, y, z, Level5Layout.plan(seed, x, z), Level5Layout.tile(seed, x, z), Level5PoiPlan.atCell(seed, x, z));
	}

	/**
	 * Every place the generator puts a big piece is an anchor: the piece is slid so that it still covers that tile, stays
	 * inside the room, keeps doorways clear and stands on free floor. Chairs give way only when nothing else fits.
	 */
	private static Map<BlockPos, BlockState> arrange(long seed, int cx, int cz) {
		Map<BlockPos, BlockState> out = new HashMap<>();
		int base = FLOOR_Y + 1;
		for (int lx = 0; lx < Level5Plan.CELL; lx++) {
			for (int lz = 0; lz < Level5Plan.CELL; lz++) {
				BlockState anchor = raw(seed, cx + lx, base, cz + lz);
				if (!(anchor.getBlock() instanceof Level5BigBlock big) || anchor.is(Level5Blocks.HOTEL_BRASS_BED)) continue;
				BlockPos here = new BlockPos(lx, base, lz);
				Direction facing = anchor.getValue(Level5FacingBlock.FACING);
				BlockPos origin = null;
				// As the generator asked first; then give up on open sides, then on chairs; each time turning if need be.
				for (int pass = 0; pass < 3 && origin == null; pass++) {
					for (int turn = 0; turn < 4 && origin == null; turn++) {
						Direction tried = Direction.from2DDataValue((anchor.getValue(Level5FacingBlock.FACING).get2DDataValue() + turn) % 4);
						for (int part = 0; part < big.width * big.depth && origin == null; part++) {
							BlockPos candidate = here.subtract(big.cell(BlockPos.ZERO, tried, part));
							if (fits(seed, cx, cz, big, candidate, tried, here, out, pass)) {
								origin = candidate;
								facing = tried;
							}
						}
					}
				}
				// Still nothing over that tile (a catwalk, a crowded corner): the nearest free spot in the room instead.
				if (origin == null) {
					int best = Integer.MAX_VALUE;
					for (int turn = 0; turn < 4; turn++) {
						Direction tried = Direction.from2DDataValue((anchor.getValue(Level5FacingBlock.FACING).get2DDataValue() + turn) % 4);
						for (int ox = 1; ox <= 5; ox++) {
							for (int oz = 1; oz <= 5; oz++) {
								BlockPos candidate = new BlockPos(ox, base, oz);
								int distance = (Math.abs(ox - lx) + Math.abs(oz - lz)) * 4 + turn;
								if (distance < best && fits(seed, cx, cz, big, candidate, tried, here, out, 1)) {
									best = distance;
									origin = candidate;
									facing = tried;
								}
							}
						}
					}
				}
				if (origin == null) {
					out.putIfAbsent(here, Blocks.AIR.defaultBlockState());
					continue;
				}
				for (int part = 0; part < big.parts(); part++) {
					out.put(big.cell(origin, facing, part), anchor.setValue(Level5FacingBlock.FACING, facing).setValue(Level5BigBlock.PART, part));
				}
				// A piece moved to another spot leaves nothing behind on the tile it was asked for.
				out.putIfAbsent(here, Blocks.AIR.defaultBlockState());
			}
		}
		return out;
	}

	private static boolean keepClear(long seed, int x, int z, int pass) {
		Kind kind = Level5Layout.tile(seed, x, z).kind();
		return kind == Kind.DOOR || kind == Kind.IRON_DOOR || kind == Kind.EXIT || pass == 0 && kind != Kind.WALL;
	}

	private static boolean fits(long seed, int cx, int cz, Level5BigBlock big, BlockPos origin, Direction facing, BlockPos anchor,
			Map<BlockPos, BlockState> taken, int pass) {
		for (int part = 0; part < big.parts(); part++) {
			BlockPos p = big.cell(origin, facing, part);
			int lx = p.getX(), lz = p.getZ();
			// Pieces with a one-cell footprint may stay in the corners and edges the generator picked.
			int margin = big.width * big.depth > 1 ? 1 : 0;
			if (lx < margin || lx > 6 - margin || lz < margin || lz > 6 - margin || taken.containsKey(p)) return false;
			if (p.equals(anchor)) continue;
			// the tile just inside a doorway (or, on the first pass, an open side)
			if (lz == 3 && (lx == 1 && keepClear(seed, cx, cz + 3, pass) || lx == 5 && keepClear(seed, cx + 6, cz + 3, pass))) return false;
			if (lx == 3 && (lz == 1 && keepClear(seed, cx + 3, cz, pass) || lz == 5 && keepClear(seed, cx + 3, cz + 6, pass))) return false;
			// (the asked-for tile may be a pillar corner of a hall, where the generator stands palms)
			boolean asked = lx == anchor.getX() && lz == anchor.getZ();
			if (!asked && Level5Layout.tile(seed, cx + lx, cz + lz).kind() != Kind.AIR) return false;
			BlockState there = raw(seed, cx + lx, p.getY(), cz + lz);
			if (!there.isAir() && !(pass == 2 && there.is(Level5Blocks.HOTEL_DINING_CHAIR))) return false;
			if (p.getY() == FLOOR_Y + 1 && raw(seed, cx + lx, FLOOR_Y, cz + lz).isAir()) return false;
		}
		return true;
	}

	private static BlockState blockAtColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile, PlacedPoi poi) {
		if (y <= MIN_Y || y >= MAX_Y) return Blocks.BEDROCK.defaultBlockState();
		ZoneKind zone = tile.zone();
		if (y == ZONE_MARKER_Y) {
			return (zone.isBoiler() ? Level5Blocks.BOILER_CEILING_SLAB : Level5Blocks.HOTEL_WOOD_PANEL).defaultBlockState();
		}
		// Doors only fill the lower two blocks; everything above them is that zone's wall.
		if ((tile.kind() == Kind.DOOR || tile.kind() == Kind.IRON_DOOR) && y > FLOOR_Y + 2) {
			tile = new Tile(Kind.WALL, zone, tile.variant(), tile.cell(), tile.lx(), tile.lz(), -1, null);
		}

		BlockState base = switch (zone) {
			case BOILER_PIT -> boilerPitColumn(seed, x, y, z, plan, tile);
			case CATWALK -> catwalkColumn(seed, x, y, z, plan, tile);
			case DESCENT -> descentColumn(x, y, z, plan, tile);
			case FURNACE_ROOM, HIVE, BOILER_WALKWAY, BOILER_MACHINERY, BOILER_ROW -> boilerColumn(seed, x, y, z, plan, tile);
			case BEVERLY -> beverlyColumn(seed, x, y, z, plan, tile);
			case COLUMN_LOBBY -> columnLobbyColumn(seed, x, y, z, plan, tile);
			case LIFT_LOBBY -> liftLobbyColumn(seed, x, y, z, plan, tile);
			case DINING -> diningColumn(seed, x, y, z, plan, tile);
			case LIBRARY -> libraryColumn(seed, x, y, z, plan, tile);
			case LOUNGE -> loungeColumn(seed, x, y, z, plan, tile);
			case GRAND_STAIR -> grandStairColumn(seed, x, y, z, plan, tile);
			case PALM_COURT -> palmCourtColumn(x, y, z, plan, tile);
			case BANQUET -> banquetColumn(seed, x, y, z, plan, tile);
			case MIRROR_HALL -> mirrorHallColumn(seed, x, y, z, plan, tile);
			default -> hotelStandardColumn(seed, x, y, z, plan, tile);
		};
		if (poi != null && poi.kind() == Level5PoiPlan.PoiKind.MEG_HOUSEKEEPING) {
			// The outpost's mark on the side walls, and a work light so it reads as a base from the corridor.
			if (tile.kind() == Kind.WALL && y == FLOOR_Y + 2 && (tile.lx() == 0 || tile.lx() == 6) && (tile.lz() == 1 || tile.lz() == 5)) {
				return Level5Blocks.HOTEL_MEG_SIGN.defaultBlockState();
			}
			if (tile.kind() == Kind.AIR && tile.lx() == 3 && tile.lz() == 3 && y == FLOOR_Y + Level5Layout.CORRIDOR_HEIGHT + 1) {
				return Level3Blocks.FLOODLIGHT.defaultBlockState();
			}
		}
		int poiTop = poi != null && poi.kind() == Level5PoiPlan.PoiKind.LEAKING_PIPE_SPOT
				? Level5Layout.ceilingHeight(zone) : 3;
		if (poi != null && tile.kind() == Kind.AIR && y >= FLOOR_Y && y <= FLOOR_Y + poiTop) {
			BlockState override = poiBlock(poi, tile, y, seed, x, z);
			// The bed spans six tiles: nothing may punch a hole in it.
			if (override != null && !base.is(Level5Blocks.HOTEL_BRASS_BED)) return override;
		}
		return base;
	}

	private static BlockState poiBlock(PlacedPoi poi, Tile tile, int y, long seed, int x, int z) {
		int lx = tile.lx(), lz = tile.lz();
		return switch (poi.kind()) {
			case UNCOLLECTED_CART -> (y == FLOOR_Y + 1 && lx == 1 && lz == 1)
					? Level5Blocks.HOTEL_BREAKFAST_CART.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH) : null;
			case HALF_PACKED_LUGGAGE -> (y == FLOOR_Y + 1 && lx == 1 && lz == 2)
					? Level5Blocks.HOTEL_SUITCASE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST) : null;
			case SPINNING_PHONOGRAPH -> {
				if (y == FLOOR_Y + 1 && lx == 1 && lz == 1) yield Level5Blocks.HOTEL_PHONOGRAPH.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				if (y == FLOOR_Y + 1 && lx == 5 && lz == 1) yield Level5Blocks.HOTEL_PEDESTAL_TABLE.defaultBlockState();
				yield null;
			}
			case RINGING_PHONE -> {
				if (lx == 1 && lz == 1 && y == FLOOR_Y + 1) yield Level5Blocks.HOTEL_PEDESTAL_TABLE.defaultBlockState();
				if (lx == 1 && lz == 1 && y == FLOOR_Y + 2) yield Level5Blocks.HOTEL_ROTARY_PHONE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				yield null;
			}
			case LUGGAGE_BARRICADE -> {
				if (y == FLOOR_Y + 1 && lx == 1 && lz == 1) yield Level5Blocks.HOTEL_LUGGAGE_CART.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				if (y == FLOOR_Y + 1 && lx == 5 && lz == 1) yield Level5Blocks.HOTEL_SUITCASE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
				yield null;
			}
			case VANISHING_STAIN -> {
				if (y == FLOOR_Y && lx == 3 && lz == 3) yield Level5Blocks.HOTEL_CARPET_BORDER.defaultBlockState();
				if (y == FLOOR_Y + 1 && lx == 1 && lz == 1) yield Level5Blocks.HOTEL_SERVICE_BELL.defaultBlockState();
				yield null;
			}
			case LEAKING_PIPE_SPOT -> leakingRiser(tile, y);
			case MECHANIC_CORNER -> {
				if (y == FLOOR_Y + 1 && lx == 1 && lz == 1) yield Level5Blocks.BOILER_TOOLBENCH.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				if (y == FLOOR_Y + 1 && lx == 5 && lz == 1) yield Level5Blocks.BOILER_LOCKER.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
				yield null;
			}
			case HOTEL_HOME -> {
				if (lx == 1 && lz == 1 && y == FLOOR_Y + 1) yield Level5Blocks.HOTEL_FRONT_DESK.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				if (lx == 1 && lz == 1 && y == FLOOR_Y + 2) yield Level5Blocks.HOTEL_BANKER_LAMP.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				yield y == FLOOR_Y + 1 ? bedAt(seed, x, z, tile) : null;
			}
			case MEG_HOUSEKEEPING -> {
				if (lx == 1 && lz == 1 && y == FLOOR_Y + 1) yield BackroomsProps.RELAY_DROPOFF_BOX.defaultBlockState().trySetValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
				if (lx == 5 && lz == 1 && y == FLOOR_Y + 1) yield Level5Blocks.HOTEL_MAP_TABLE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				if (lx == 5 && lz == 1 && y == FLOOR_Y + 2) yield Level5Blocks.HOTEL_BANKER_LAMP.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				if (lx == 1 && lz == 5 && y == FLOOR_Y + 1) yield Level5Blocks.BOILER_LOCKER.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
				if (lx == 1 && lz == 2 && y == FLOOR_Y + 1) yield Level4Blocks.MEG_SUPPLY_CRATE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
				if (lx == 5 && (lz == 4 || lz == 5) && y == FLOOR_Y + 1) yield Level4Blocks.OMEGA_COT.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST);
				if ((lx == 2 && lz == 1 || lx == 2 && lz == 5) && y == FLOOR_Y + 1) {
					yield Level4Blocks.OMEGA_BARRICADE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, lz == 1 ? Direction.NORTH : Direction.SOUTH);
				}
				yield null;
			}
			case LOST_HALLWAYS_STUDY -> {
				if (lx == 1 && lz == 1 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3) yield Level5Blocks.HOTEL_BOOKCASE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
				if (lx == 5 && lz == 1 && y == FLOOR_Y + 1) yield Level5Blocks.HOTEL_MAP_TABLE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
				if (lx == 5 && lz == 1 && y == FLOOR_Y + 2) yield Level5Blocks.HOTEL_BANKER_LAMP.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
				yield null;
			}
			case ETERNAL_BANQUET -> {
				if (y == FLOOR_Y + 1 && lx == 1 && lz == 5) yield Level5Blocks.HOTEL_DINING_TABLE.defaultBlockState();
				if (y == FLOOR_Y + 1 && lx == 1 && lz == 4) yield Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				if (y == FLOOR_Y + 1 && lx == 2 && lz == 5) yield Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
				yield null;
			}
			case STARING_GALLERY -> {
				if (y == FLOOR_Y + 2 && lx == 1 && lz == 3) yield Level5Blocks.HOTEL_PORTRAIT.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
				if (y == FLOOR_Y + 1 && lx == 1 && lz == 1) yield Level5Blocks.HOTEL_ROOM_SAFE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				yield null;
			}
			case LOCKED_LUXURY_SUITE -> {
				if (y == FLOOR_Y + 1 && lx == 1 && lz == 2) yield Level5Blocks.HOTEL_ROOM_SAFE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
				if (y == FLOOR_Y + 2 && lx == 5 && lz == 1) yield Level5Blocks.HOTEL_BANKER_LAMP.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
				yield null;
			}
			case ENGINEER_LOG -> {
				if (y == FLOOR_Y + 1 && lx == 1 && lz == 5) yield Level5Blocks.BOILER_TOOLBENCH.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.NORTH);
				if (y == FLOOR_Y + 2 && lx == 1 && lz == 1) yield Level5Blocks.BOILER_HANDWHEEL.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				if (y == FLOOR_Y + 2 && lx == 5 && lz == 1) yield Level5Blocks.BOILER_HANDWHEEL.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
				if (y == FLOOR_Y + 2 && lx == 5 && lz == 5) yield Level5Blocks.BOILER_HANDWHEEL.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.NORTH);
				yield null;
			}
			case MOTH_NEST_OUTSKIRTS -> {
				if (lx == 1 && lz == 1 && (y == FLOOR_Y + 1 || y == FLOOR_Y + 2)) yield Level5Blocks.BOILER_MOTH_NEST.defaultBlockState();
				if (lx == 5 && lz == 1 && y == FLOOR_Y + 1) yield Level5Blocks.BOILER_LOCKER.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
				yield null;
			}
			case ORIGINALS_TABLE -> {
				if (y == FLOOR_Y + 1 && lx == 3 && lz == 3) yield Level5Blocks.HOTEL_DINING_TABLE.defaultBlockState();
				if (y == FLOOR_Y + 2 && lx == 3 && lz == 3) yield Level5Blocks.HOTEL_BANKER_LAMP.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				if (y == FLOOR_Y + 1 && (lx == 3 || lx == 4) && lz == 2) yield Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				if (y == FLOOR_Y + 1 && (lx == 3 || lx == 4) && lz == 5) yield Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.NORTH);
				if (y == FLOOR_Y + 1 && lx == 2 && (lz == 3 || lz == 4)) yield Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
				if (y == FLOOR_Y + 1 && lx == 5 && (lz == 3 || lz == 4)) yield Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
				yield null;
			}
			case SAMANTHA_NOOK -> {
				if (y == FLOOR_Y + 1 && lx == 1 && lz == 1) yield Level5Blocks.HOTEL_CHESTERFIELD.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				if (y == FLOOR_Y + 1 && lx == 1 && lz == 2) yield Level5Blocks.HOTEL_PEDESTAL_TABLE.defaultBlockState();
				yield null;
			}
			case STUCK_ELEVATOR -> {
				if (y == FLOOR_Y + 1 && lx == 5 && lz == 5) yield Level5Blocks.HOTEL_ROOM_SAFE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.NORTH);
				if (y == FLOOR_Y + 1 && lx == 1 && lz == 5) yield Level5Blocks.HOTEL_BANKER_LAMP.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
				yield null;
			}
			case PARTY_WALL -> {
				if (y == FLOOR_Y + 1 && lx == 5 && lz == 5) yield Level5Blocks.HOTEL_BREAKFAST_CART.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.NORTH);
				if (y == FLOOR_Y + 1 && lx == 1 && lz == 5) yield Level5Blocks.HOTEL_PHONOGRAPH.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
				yield null;
			}
			case FURNACE_WHISPERS -> (y == FLOOR_Y + 1 && lx == 1 && lz == 1)
					? Level5Blocks.BOILER_FURNACE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST) : null;
			case BEAST_OFFICE -> {
				if (lx == 5 && lz == 1 && y == FLOOR_Y + 1) yield Level5Blocks.HOTEL_WRITING_DESK.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
				if (lx == 5 && lz == 1 && y == FLOOR_Y + 2) yield Level5Blocks.HOTEL_BANKER_LAMP.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
				if (lx == 1 && lz == 1 && y == FLOOR_Y + 1) yield Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
				if (lx == 1 && lz == 5 && y == FLOOR_Y + 1) yield Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.NORTH);
				yield null;
			}
			case VESTIBULE -> {
				if (lx == 1 && lz == 1 && y == FLOOR_Y + 1) yield Level5Blocks.HOTEL_PHONOGRAPH.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
				if (lx == 5 && lz == 5 && y == FLOOR_Y + 1) yield Level5Blocks.HOTEL_ROOM_SAFE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.NORTH);
				if (lx == 5 && lz == 1 && y == FLOOR_Y + 1) yield Level5Blocks.HOTEL_BANKER_LAMP.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
				yield null;
			}
			case MOTH_QUEEN_BOILER -> {
				if (lx == 1 && lz == 1 && y == FLOOR_Y + 1) yield Level5Blocks.BOILER_HORIZONTAL.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
				if ((lx == 1 && lz == 1 && y == FLOOR_Y + 2) || (lx == 5 && lz == 1 && y <= FLOOR_Y + 2)) yield Level5Blocks.BOILER_MOTH_NEST.defaultBlockState();
				yield null;
			}
		};
	}

	private static BlockState hotelStandardColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		int ceilY = FLOOR_Y + Level5Layout.CORRIDOR_HEIGHT + 1;
		if (y < FLOOR_Y || y > ceilY) {
			return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
		}
		if (tile.kind() == Kind.EXIT && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			return exitBlock(tile, y);
		}
		if ((tile.kind() == Kind.DOOR || tile.kind() == Kind.IRON_DOOR) && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			return doorBlock(seed, plan, tile, y);
		}
		if (y == FLOOR_Y) {
			return hotelFloor(plan, tile);
		}
		if (y == ceilY) {
			return hotelCeiling(tile);
		}
		PlacedPoi here = Level5PoiPlan.atCell(seed, x, z);
		if (here != null && here.kind() == Level5PoiPlan.PoiKind.VESTIBULE && isSealedEntrance(plan, tile)) {
			// The one way in is walled up; the dark wood panel in the middle of it is the hidden door.
			if (y <= FLOOR_Y + 2 && (tile.lx() == 3 || tile.lz() == 3)) return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
			return hotelWall(tile, y, ceilY);
		}

		// Bricked-up Door anomaly: replace the backing solid wall with BOILER_BRICK behind an inset door
		int brickDir = plan.brickedDoorDir[tile.cell()];
		if (brickDir >= 0 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			if (tile.kind() == Kind.WALL && isDoorSlotForDir(tile.lx(), tile.lz(), brickDir)) {
				return Level5Blocks.BOILER_BRICK.defaultBlockState();
			}
			if (tile.kind() == Kind.AIR && isInsetDoorForDir(tile.lx(), tile.lz(), brickDir)) {
				// A door's panel sits opposite its facing: face away from the brick so it lies flush against it.
				Direction f = dirToFacing(brickDir);
				return Level5Blocks.HOTEL_ROOM_DOOR.defaultBlockState()
						.setValue(DoorBlock.FACING, f)
						.setValue(DoorBlock.HALF, y == FLOOR_Y + 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
						.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
						.setValue(DoorBlock.OPEN, false)
						.setValue(Level5RoomDoorBlock.LOCKED, true);
			}
		}

		if (tile.kind() == Kind.WALL || tile.kind() == Kind.EXIT) {
			return hotelWall(tile, y, ceilY);
		}

		// Corridor geometric variants (Main Corridor only)
		if (tile.zone() == ZoneKind.MAIN_CORRIDOR) {
			if (tile.variant() == CorridorVariant.JOGGED && isJoggedOffset(plan, tile)) {
				return hotelWall(tile, y, ceilY);
			}
			if (tile.variant() == CorridorVariant.CURVED_CORNER && isCurvedChamfer(plan, tile)) {
				if (y == FLOOR_Y + 1 && isInnerChamferSeat(tile)) {
					return Level5Blocks.HOTEL_PEDESTAL_TABLE.defaultBlockState();
				}
				return y >= ceilY - 1 ? Level5Blocks.HOTEL_GILDED_MOLDING.defaultBlockState()
						: Level5Blocks.HOTEL_MARBLE_RED.defaultBlockState();
			}
			if (tile.variant() == CorridorVariant.ALCOVE && y == FLOOR_Y + 1) {
				BlockState alcoveProp = alcoveFurniture(plan, tile);
				if (alcoveProp != null) return alcoveProp;
			}
		}

		if (tile.zone() == ZoneKind.MAIN_CORRIDOR && here == null && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			BlockState furn = corridorFurniture(seed, x, y, z, plan, tile);
			if (furn != null) return furn;
		}
		if (plan.guestHall[tile.cell()] && y == FLOOR_Y + 3 && (tile.lx() == 1 || tile.lx() == 5) && (tile.lz() == 1 || tile.lz() == 5)) {
			return Level5Blocks.HOTEL_SCONCE_LIT.defaultBlockState()
					.setValue(Level5FacingBlock.FACING, tile.lz() == 1 ? Direction.SOUTH : Direction.NORTH);
		}
		if (tile.zone() == ZoneKind.GUEST_ROOM && y == FLOOR_Y + 1) {
			BlockState furn = guestRoomFurniture(seed, x, z, tile);
			if (furn != null) return furn;
		}
		if (tile.zone() == ZoneKind.SUITE_ROOM && y == FLOOR_Y + 1) {
			BlockState furn = suiteRoomFurniture(seed, x, z, plan, tile);
			if (furn != null) return furn;
		}
		if (tile.zone() == ZoneKind.MAIN_CORRIDOR && y == FLOOR_Y + 2) {
			BlockState portrait = maybePortrait(seed, x, z, plan, tile);
			if (portrait != null) return portrait;
		}
		if (y == FLOOR_Y + 3) {
			BlockState sconce = maybeHotelSconce(seed, x, z, plan, tile);
			if (sconce != null) return sconce;
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static boolean isSealedEntrance(Level5Plan plan, Tile tile) {
		int c = tile.cell(), lx = tile.lx(), lz = tile.lz();
		return lz == 0 && lx >= 2 && lx <= 4 && plan.edge(c, Level5Plan.NORTH) == Edge.OPEN
				|| lz == 6 && lx >= 2 && lx <= 4 && plan.edge(c, Level5Plan.SOUTH) == Edge.OPEN
				|| lx == 0 && lz >= 2 && lz <= 4 && plan.edge(c, Level5Plan.WEST) == Edge.OPEN
				|| lx == 6 && lz >= 2 && lz <= 4 && plan.edge(c, Level5Plan.EAST) == Edge.OPEN;
	}

	/**
	 * Bookcases, sofas and cabinets against a corridor's first solid wall, off the walking lane. Stretches the
	 * room-number loop can use all get the same set, so being moved back a cell does not show.
	 */
	private static BlockState corridorFurniture(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		int c = tile.cell();
		if (tile.variant() != CorridorVariant.NONE || plan.brickedDoorDir[c] >= 0) return null;
		for (Level5Plan.PlacedExit pe : plan.exits) {
			if (pe.cell() == c) return null;
		}
		Direction face = firstWallDir(plan, c);
		if (plan.edge(c, face.getOpposite() == Direction.NORTH ? Level5Plan.NORTH
				: face.getOpposite() == Direction.SOUTH ? Level5Plan.SOUTH
				: face.getOpposite() == Direction.WEST ? Level5Plan.WEST : Level5Plan.EAST) != Edge.WALL) {
			return null;
		}
		boolean northSouth = face.getAxis() == Direction.Axis.Z;
		int depth = northSouth ? tile.lz() : tile.lx();
		int along = northSouth ? tile.lx() : tile.lz();
		if (depth != (face == Direction.SOUTH || face == Direction.EAST ? 1 : 5) || along == 3 || along < 1 || along > 5) return null;

		int cellX = Math.floorDiv(x, Level5Plan.CELL), cellZ = Math.floorDiv(z, Level5Plan.CELL);
		int style = Level5Layout.plainStraight(seed, cellX, cellZ, northSouth) ? 0
				: 1 + Math.floorMod(Level5Layout.hash(seed, cellX, cellZ, 601), 5);
		Block block = switch (style) {
			case 0 -> along == 2 ? Level5Blocks.HOTEL_PEDESTAL_TABLE : along == 4 ? Level5Blocks.HOTEL_POTTED_PALM : null;
			case 1 -> along <= 2 ? Level5Blocks.HOTEL_BOOKCASE : null;
			case 2 -> along == 1 ? Level5Blocks.HOTEL_CHESTERFIELD : along == 4 ? Level5Blocks.HOTEL_PEDESTAL_TABLE : null;
			case 3 -> along == 1 ? Level5Blocks.HOTEL_GRANDFATHER_CLOCK : along == 5 ? Level5Blocks.HOTEL_POTTED_PALM : null;
			case 4 -> along == 4 ? Level5Blocks.HOTEL_PHONOGRAPH : along == 5 ? Level5Blocks.HOTEL_CHESTERFIELD : null;
			default -> null;
		};
		// Only the bookcases stand two high.
		if (block == null || y == FLOOR_Y + 2 && block != Level5Blocks.HOTEL_BOOKCASE) return null;
		BlockState state = block.defaultBlockState();
		return state.getBlock() instanceof Level5FacingBlock ? state.setValue(Level5FacingBlock.FACING, face) : state;
	}

	private static BlockState columnLobbyColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		int ceilY = FLOOR_Y + Level5Layout.COLUMN_HEIGHT + 1;
		if (y < FLOOR_Y || y > ceilY) return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
		if ((tile.kind() == Kind.DOOR || tile.kind() == Kind.IRON_DOOR) && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			return doorBlock(seed, plan, tile, y);
		}
		if (y == FLOOR_Y) {
			boolean border = tile.lx() == 0 || tile.lx() == 6 || tile.lz() == 0 || tile.lz() == 6;
			return (border ? Level5Blocks.HOTEL_MARBLE_WHITE : Level5Blocks.HOTEL_CARPET_SAGE).defaultBlockState();
		}
		if (y == ceilY) {
			boolean beam = tile.lx() == 0 || tile.lx() == 6 || tile.lz() == 0 || tile.lz() == 6;
			if (beam) {
				Direction.Axis axis = (tile.lz() == 0 || tile.lz() == 6) ? Direction.Axis.X : Direction.Axis.Z;
				return Level5Blocks.HOTEL_BEAM_PAINTED.defaultBlockState().setValue(Level5AxisBlock.AXIS, axis);
			}
			return Level5Blocks.HOTEL_CEILING_OCHRE.defaultBlockState();
		}
		if (tile.kind() == Kind.WALL) {
			boolean pillar = (tile.lx() == 0 || tile.lx() == 6) && (tile.lz() == 0 || tile.lz() == 6);
			if (pillar) {
				return (y == ceilY - 1 ? Level5Blocks.HOTEL_GILDED_MOLDING : Level5Blocks.HOTEL_MARBLE_RED).defaultBlockState();
			}
			if (y == FLOOR_Y + 1) return Level5Blocks.HOTEL_WAINSCOT.defaultBlockState();
			if (y >= FLOOR_Y + 2 && y <= FLOOR_Y + 5 && (tile.lx() == 3 || tile.lz() == 3)) {
				return Level5Blocks.HOTEL_ARCHED_GLASS.defaultBlockState();
			}
			if (y == ceilY - 1) return Level5Blocks.HOTEL_GILDED_MOLDING.defaultBlockState();
			return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
		}
		BlockState lobbyProp = columnLobbyFurniture(plan, tile, y);
		if (lobbyProp != null) return lobbyProp;
		if (y == ceilY - 1 && tile.lx() == 3 && tile.lz() == 3) {
			return pickChandelier(seed, x, z);
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState liftLobbyColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		int ceilY = FLOOR_Y + Level5Layout.CORRIDOR_HEIGHT + 1;
		if (y < FLOOR_Y || y > ceilY) return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
		if (tile.kind() == Kind.EXIT && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			return exitBlock(tile, y);
		}
		if ((tile.kind() == Kind.DOOR || tile.kind() == Kind.IRON_DOOR) && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			return doorBlock(seed, plan, tile, y);
		}
		if (y == FLOOR_Y) return Level5Blocks.HOTEL_MARBLE_CHECKER.defaultBlockState();
		if (y == ceilY) return Level5Blocks.HOTEL_CEILING_OCHRE.defaultBlockState();
		if (tile.kind() == Kind.WALL || tile.kind() == Kind.EXIT) {
			if (y == ceilY - 1) return Level5Blocks.HOTEL_GILDED_MOLDING.defaultBlockState();
			// Flanking fake brass elevator bays inside the 2x1 Lift Lobby (read as a 3-elevator bank)
			if (y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2 && tile.kind() == Kind.WALL
					&& (isWallCenterOnClosedEdge(plan, tile) || isBesideLift(plan, tile))) {
				return Level5Blocks.HOTEL_BRASS_GATE.defaultBlockState();
			}
			return Level5Blocks.HOTEL_MARBLE_WHITE_WALL.defaultBlockState();
		}
		if (y == ceilY - 1 && tile.lx() == 3 && tile.lz() == 3) {
			return Level5Blocks.HOTEL_CHANDELIER_IRON_LIT.defaultBlockState();
		}
		if (y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			for (Level5Plan.PlacedExit pe : plan.exits) {
				if (pe.cell() == tile.cell() && pe.exit() == Level5Exit.ELEVATOR_3
						&& isAdjacentToExit(tile.lx(), tile.lz(), pe.dir())) {
					return Level5Blocks.HOTEL_BRASS_GATE.defaultBlockState();
				}
			}
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState beverlyColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		int ceilY = FLOOR_Y + Level5Layout.BEVERLY_HEIGHT + 1;
		if (y < FLOOR_Y || y > ceilY) return Level5Blocks.BEVERLY_WALL.defaultBlockState();
		int ci = tile.cell() % Level5Plan.N;
		int cj = tile.cell() / Level5Plan.N;
		int bx = (ci - 5) * Level5Plan.CELL + tile.lx();
		int bz = (cj - 5) * Level5Plan.CELL + tile.lz();
		int dx = bx - 17, dz = bz - 17;

		// The Hundred-Doors anomaly puts doors in the floor and ceiling too.
		boolean hatch = plan.hundredDoorsBeverly && bx >= 6 && bx <= 28 && bz >= 6 && bz <= 28
				&& bx % 4 == 2 && bz % 4 == 2 && dx * dx + dz * dz > 64;
		if (hatch && (y == FLOOR_Y || y == ceilY)) {
			return Blocks.DARK_OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, y == FLOOR_Y ? Half.TOP : Half.BOTTOM);
		}
		if (y == FLOOR_Y) {
			return (dx * dx + dz * dz <= 64 ? Level5Blocks.BEVERLY_DANCEFLOOR : Level5Blocks.HOTEL_WALNUT_FLOOR)
					.defaultBlockState();
		}
		if (y == ceilY) {
			if (dx == 0 || dz == 0 || Math.abs(dx) == 7 || Math.abs(dz) == 7) {
				return Level5Blocks.HOTEL_GILDED_MOLDING.defaultBlockState();
			}
			return Level5Blocks.BEVERLY_CEILING_GOLD.defaultBlockState();
		}
		if (tile.kind() == Kind.WALL) {
			// Hundred-Doors Beverly spatial anomaly: upper gallery & wall niches filled with eerie closed doors
			if (plan.hundredDoorsBeverly && (bx + bz) % 4 == 0 && (y == FLOOR_Y + 8 || y == FLOOR_Y + 9)
					&& (bx == 0 || bx == 34 || bz == 0 || bz == 34)) {
				Direction f = bx == 0 ? Direction.EAST : bx == 34 ? Direction.WEST : bz == 0 ? Direction.SOUTH : Direction.NORTH;
				return Level5Blocks.HOTEL_ROOM_DOOR.defaultBlockState()
						.setValue(DoorBlock.FACING, f)
						.setValue(DoorBlock.HALF, y == FLOOR_Y + 8 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
						.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
						.setValue(DoorBlock.OPEN, false)
						.setValue(Level5RoomDoorBlock.LOCKED, true);
			}
			// Doors all the way round the ballroom, leading nowhere unless unlocked.
			boolean sideX = bx == 0 || bx == 34, sideZ = bz == 0 || bz == 34;
			if ((y == FLOOR_Y + 1 || y == FLOOR_Y + 2) && sideX != sideZ && Math.floorMod(bx + bz, 4) == 2) {
				Direction f = bx == 0 ? Direction.EAST : bx == 34 ? Direction.WEST : bz == 0 ? Direction.SOUTH : Direction.NORTH;
				return Level5Blocks.HOTEL_ROOM_DOOR.defaultBlockState()
						.setValue(DoorBlock.FACING, f)
						.setValue(DoorBlock.HALF, y == FLOOR_Y + 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
						.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
						.setValue(DoorBlock.OPEN, false)
						.setValue(Level5RoomDoorBlock.LOCKED, true);
			}
			if (y == FLOOR_Y + 1 || y == FLOOR_Y + 6) return Level5Blocks.HOTEL_WAINSCOT.defaultBlockState();
			if (y == ceilY - 1 || y == FLOOR_Y + 7) return Level5Blocks.HOTEL_GILDED_MOLDING.defaultBlockState();
			if ((bx + bz) % 4 == 0 && y >= FLOOR_Y + 2 && y <= FLOOR_Y + 5) {
				return Level5Blocks.BEVERLY_MIRROR_PANEL.defaultBlockState();
			}
			return Level5Blocks.BEVERLY_WALL.defaultBlockState();
		}

		boolean rimWalk = bx == 1 || bx == 33 || bz == 1 || bz == 33;
		boolean rimRail = (bx == 2 || bx == 32) && bz >= 2 && bz <= 32
				|| (bz == 2 || bz == 32) && bx >= 2 && bx <= 32;
		if ((rimWalk || rimRail) && y == FLOOR_Y + 6) return Level5Blocks.HOTEL_WALNUT_FLOOR.defaultBlockState();
		// The only way up to the gallery: six steps along the west rail, rising south, with a gap at the top.
		if (bx == 3 && bz >= 8 && bz <= 13) {
			int stepY = FLOOR_Y + 1 + (bz - 8);
			if (y == stepY) return Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
			if (y < stepY) return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
		}
		if (rimRail && y == FLOOR_Y + 7 && !(bx == 2 && bz == 13)) return Level5Blocks.HOTEL_BRASS_GATE.defaultBlockState();

		if (dx == 0 && dz == 0 && y >= ceilY - 4 && y <= ceilY - 1) {
			return (y == ceilY - 4 ? Level5Blocks.HOTEL_CHANDELIER_IRON_LIT : Level5Blocks.HOTEL_BRASS_GATE).defaultBlockState();
		}
		if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && !(dx == 0 && dz == 0) && y == ceilY - 3) {
			return Level5Blocks.HOTEL_CHANDELIER_IRON_LIT.defaultBlockState();
		}
		// Outer tier of the chandelier: eight lamps on short brass drops.
		if ((Math.abs(dx) == 3 || dx == 0) && (Math.abs(dz) == 3 || dz == 0) && !(dx == 0 && dz == 0)) {
			if (y == ceilY - 2) return Level5Blocks.HOTEL_CHANDELIER_IRON_LIT.defaultBlockState();
			if (y == ceilY - 1) return Level5Blocks.HOTEL_BRASS_GATE.defaultBlockState();
		}
		if (dx == 0 && dz == 0 && y == FLOOR_Y + 1) {
			return Level5Blocks.BEVERLY_MAHJONG_TABLE.defaultBlockState();
		}
		if (y == FLOOR_Y + 3) {
			if (bx == 15 && bz == 1) return Level5Blocks.BEVERLY_SILVER_PLAQUE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			if (bx == 15 && bz == 33) return Level5Blocks.BEVERLY_SILVER_PLAQUE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.NORTH);
			if (bx == 1 && bz == 15) return Level5Blocks.BEVERLY_SILVER_PLAQUE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
			if (bx == 33 && bz == 15) return Level5Blocks.BEVERLY_SILVER_PLAQUE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
		}
		if (y == FLOOR_Y + 3 && ((bx == 1 || bx == 33) && Math.abs(dz) == 10 || (bz == 1 || bz == 33) && Math.abs(dx) == 10)) {
			Direction face = bx == 1 ? Direction.EAST : bx == 33 ? Direction.WEST : bz == 1 ? Direction.SOUTH : Direction.NORTH;
			return Level5Blocks.HOTEL_SCONCE_LIT.defaultBlockState().setValue(Level5FacingBlock.FACING, face);
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState diningColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		int ceilY = FLOOR_Y + Level5Layout.COLUMN_HEIGHT + 1;
		if (y < FLOOR_Y || y > ceilY) return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
		if ((tile.kind() == Kind.DOOR || tile.kind() == Kind.IRON_DOOR) && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			return doorBlock(seed, plan, tile, y);
		}
		if (y == FLOOR_Y) return Level5Blocks.HOTEL_PARQUET.defaultBlockState();
		if (y == ceilY) return Level5Blocks.HOTEL_COFFER.defaultBlockState();
		if (tile.kind() == Kind.WALL) {
			if ((tile.lx() == 0 || tile.lx() == 6) && (tile.lz() == 0 || tile.lz() == 6)) {
				return (y == ceilY - 1 ? Level5Blocks.HOTEL_GILDED_MOLDING : Level5Blocks.HOTEL_MARBLE_RED).defaultBlockState();
			}
			return hotelWall(tile, y, ceilY);
		}
		if (y == FLOOR_Y + 1) {
			if ((tile.lx() == 2 && tile.lz() == 2) || (tile.lx() == 4 && tile.lz() == 4)) {
				return Level5Blocks.HOTEL_DINING_TABLE.defaultBlockState();
			}
			if (tile.lx() == 1 && tile.lz() == 2) {
				return Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
			}
			if (tile.lx() == 5 && tile.lz() == 4) {
				return Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
			}
		}
		if (y == ceilY - 1 && tile.lx() == 3 && tile.lz() == 3) {
			return pickChandelier(seed, x, z);
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState libraryColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		int ceilY = FLOOR_Y + Level5Layout.COLUMN_HEIGHT + 1;
		if (y < FLOOR_Y || y > ceilY) return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
		if ((tile.kind() == Kind.DOOR || tile.kind() == Kind.IRON_DOOR) && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			return doorBlock(seed, plan, tile, y);
		}
		if (y == FLOOR_Y) return Level5Blocks.HOTEL_PARQUET.defaultBlockState();
		if (y == ceilY) return Level5Blocks.HOTEL_COFFER.defaultBlockState();
		if (tile.kind() == Kind.WALL) {
			if (y == FLOOR_Y + 1) return Level5Blocks.HOTEL_WAINSCOT.defaultBlockState();
			if (y == ceilY - 1) return Level5Blocks.HOTEL_GILDED_MOLDING.defaultBlockState();
			return Level5Blocks.HOTEL_DAMASK_GREEN.defaultBlockState();
		}

		int[] orig = roomOrigin(plan, tile.cell());
		int rx = (tile.cell() % Level5Plan.N - orig[0]) * Level5Plan.CELL + tile.lx();
		int rz = (tile.cell() / Level5Plan.N - orig[1]) * Level5Plan.CELL + tile.lz();

		// Straight mahogany stairs rising south -> north onto the 2nd-floor mezzanine at y=36 (rz <= 3)
		if (rx == 10 && rz >= 4 && rz <= 7) {
			int stepY = FLOOR_Y + (8 - rz);
			if (y == stepY) {
				return Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
			}
			if (y < stepY) {
				return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
			}
		}

		// 2nd-floor perimeter mezzanine walkway at y = FLOOR_Y + 4 (36): three wide, so the bookcases leave room to pass
		boolean inMezz = rx <= 3 || rx >= 17 || rz <= 3 || rz >= 17;
		if (inMezz && y == FLOOR_Y + 4) {
			return Level5Blocks.HOTEL_PARQUET.defaultBlockState();
		}
		if (y == FLOOR_Y + 5 && Level5Layout.libraryRail(rx, rz)) {
			// World generation never updates neighbours, so the bars get their connections here.
			return Level5Blocks.HOTEL_BRASS_GATE.defaultBlockState()
					.setValue(IronBarsBlock.NORTH, Level5Layout.libraryRail(rx, rz - 1))
					.setValue(IronBarsBlock.SOUTH, Level5Layout.libraryRail(rx, rz + 1))
					.setValue(IronBarsBlock.WEST, Level5Layout.libraryRail(rx - 1, rz))
					.setValue(IronBarsBlock.EAST, Level5Layout.libraryRail(rx + 1, rz));
		}

		// Bookcases at corner alcoves on both ground floor and mezzanine (never blocking doorway centers)
		if ((tile.lx() == 1 || tile.lx() == 5) && (tile.lz() == 1 || tile.lz() == 5)
				&& (rx == 1 || rx == 19 || rz == 1 || rz == 19)) {
			if ((y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3) || (y >= FLOOR_Y + 5 && y <= FLOOR_Y + 7)) {
				Direction f = rx == 1 ? Direction.EAST : rx == 19 ? Direction.WEST : rz == 1 ? Direction.SOUTH : Direction.NORTH;
				return Level5Blocks.HOTEL_BOOKCASE.defaultBlockState().setValue(Level5FacingBlock.FACING, f);
			}
		}
		if (y == ceilY - 1 && tile.lx() == 3 && tile.lz() == 3) {
			return pickChandelier(seed, x, z);
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState loungeColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		int ceilY = FLOOR_Y + Level5Layout.CORRIDOR_HEIGHT + 1;
		if (y < FLOOR_Y || y > ceilY) return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
		if ((tile.kind() == Kind.DOOR || tile.kind() == Kind.IRON_DOOR) && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			return doorBlock(seed, plan, tile, y);
		}
		if (y == FLOOR_Y) return Level5Blocks.HOTEL_WALNUT_FLOOR.defaultBlockState();
		if (y == ceilY) return Level5Blocks.HOTEL_COFFER.defaultBlockState();
		if (tile.kind() == Kind.WALL) {
			if (y == FLOOR_Y + 1) return Level5Blocks.HOTEL_WAINSCOT.defaultBlockState();
			if (y == ceilY - 1) return Level5Blocks.HOTEL_GILDED_MOLDING.defaultBlockState();
			return Level5Blocks.HOTEL_DAMASK_GREEN.defaultBlockState();
		}
		int[] orig = roomOrigin(plan, tile.cell());
		int rx = (tile.cell() % Level5Plan.N - orig[0]) * Level5Plan.CELL + tile.lx();
		int rz = (tile.cell() / Level5Plan.N - orig[1]) * Level5Plan.CELL + tile.lz();
		if (y == FLOOR_Y + 1) {
			if (rx == 2 && rz >= 8 && rz <= 12) {
				return Level5Blocks.HOTEL_BAR_COUNTER.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
			}
			if (tile.lx() == 5 && tile.lz() == 1) {
				return Level5Blocks.HOTEL_CHESTERFIELD.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
			}
			if (tile.lx() == 5 && tile.lz() == 5) {
				return Level5Blocks.HOTEL_PEDESTAL_TABLE.defaultBlockState();
			}
		}
		if (y == ceilY - 1 && tile.lx() == 3 && tile.lz() == 3) {
			return Level5Blocks.HOTEL_CHANDELIER_IRON_DIM.defaultBlockState();
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState grandStairColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		int ceilY = FLOOR_Y + Level5Layout.COLUMN_HEIGHT + 1;
		if (y < FLOOR_Y || y > ceilY) return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
		if ((tile.kind() == Kind.DOOR || tile.kind() == Kind.IRON_DOOR) && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			return doorBlock(seed, plan, tile, y);
		}
		if (y == FLOOR_Y) {
			return ((tile.lx() >= 2 && tile.lx() <= 4) ? Level5Blocks.HOTEL_CARPET_SCARLET : Level5Blocks.HOTEL_MARBLE_WHITE)
					.defaultBlockState();
		}
		if (y == ceilY) return Level5Blocks.HOTEL_COFFER.defaultBlockState();
		if (tile.kind() == Kind.WALL) {
			if ((tile.lx() == 0 || tile.lx() == 6) && (tile.lz() == 0 || tile.lz() == 6)) {
				return Level5Blocks.HOTEL_MARBLE_RED.defaultBlockState();
			}
			return hotelWall(tile, y, ceilY);
		}

		int[] orig = roomOrigin(plan, tile.cell());
		int rx = (tile.cell() % Level5Plan.N - orig[0]) * Level5Plan.CELL + tile.lx();
		int rz = (tile.cell() / Level5Plan.N - orig[1]) * Level5Plan.CELL + tile.lz();

		// Wide grand central staircase rising from center atrium (rz=7) up to 2nd-floor balcony at y=37 (rz <= 2)
		if (rx >= 9 && rx <= 11 && rz >= 3 && rz <= 7) {
			int stepY = FLOOR_Y + (8 - rz);
			if (y == stepY) {
				return Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
			}
			if (y < stepY && y > FLOOR_Y) {
				return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
			}
		}

		boolean onBalcony = rx <= 2 || rx >= 18 || rz <= 2 || rz >= 18;
		if (onBalcony && y == FLOOR_Y + 5) {
			return Level5Blocks.HOTEL_CARPET_SCARLET.defaultBlockState();
		}
		boolean balconyRail = ((rx == 2 || rx == 18) && rz >= 2 && rz <= 18
				|| (rz == 2 || rz == 18) && rx >= 2 && rx <= 18) && !(rx >= 9 && rx <= 11 && rz == 2);
		if (balconyRail && y == FLOOR_Y + 6) {
			return Level5Blocks.HOTEL_BRASS_GATE.defaultBlockState();
		}
		if (rx == 10 && rz == 10 && y == ceilY - 1) {
			return Level5Blocks.HOTEL_CHANDELIER_IRON_LIT.defaultBlockState();
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState palmCourtColumn(int x, int y, int z, Level5Plan plan, Tile tile) {
		int ceilY = FLOOR_Y + Level5Layout.COLUMN_HEIGHT + 1;
		if (y < FLOOR_Y || y > ceilY) return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
		if ((tile.kind() == Kind.DOOR || tile.kind() == Kind.IRON_DOOR) && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			return doorBlock(0L, plan, tile, y);
		}
		int[] orig = roomOrigin(plan, tile.cell());
		int rx = (tile.cell() % Level5Plan.N - orig[0]) * Level5Plan.CELL + tile.lx();
		int rz = (tile.cell() / Level5Plan.N - orig[1]) * Level5Plan.CELL + tile.lz();

		if (y == FLOOR_Y) {
			boolean marble = rx >= 8 && rx <= 12 && rz >= 8 && rz <= 12;
			return (marble ? Level5Blocks.HOTEL_MARBLE_WHITE : Level5Blocks.HOTEL_CARPET_SAGE).defaultBlockState();
		}
		if (y == ceilY) {
			if (rx >= 6 && rx <= 14 && rz >= 6 && rz <= 14) {
				return Level5Blocks.BEVERLY_SKYLIGHT.defaultBlockState();
			}
			return Level5Blocks.HOTEL_COFFER.defaultBlockState();
		}
		if (tile.kind() == Kind.WALL) {
			if (y >= FLOOR_Y + 2 && y <= FLOOR_Y + 5 && (tile.lx() == 3 || tile.lz() == 3)) {
				return Level5Blocks.HOTEL_ARCHED_GLASS.defaultBlockState();
			}
			return hotelWall(tile, y, ceilY);
		}
		if (y == FLOOR_Y + 1) {
			if (rx == 10 && rz == 10) return Blocks.WATER.defaultBlockState();
			if (rx >= 9 && rx <= 11 && rz >= 9 && rz <= 11) {
				return Level5Blocks.HOTEL_MARBLE_WHITE.defaultBlockState();
			}
			if ((rx == 7 || rx == 13) && (rz == 7 || rz == 13)) {
				return Level5Blocks.HOTEL_POTTED_PALM.defaultBlockState();
			}
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState banquetColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		int ceilY = FLOOR_Y + Level5Layout.COLUMN_HEIGHT + 1;
		if (y < FLOOR_Y || y > ceilY) return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
		if ((tile.kind() == Kind.DOOR || tile.kind() == Kind.IRON_DOOR) && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			return doorBlock(seed, plan, tile, y);
		}
		if (y == FLOOR_Y) return Level5Blocks.HOTEL_WALNUT_FLOOR.defaultBlockState();
		if (y == ceilY) return Level5Blocks.HOTEL_COFFER.defaultBlockState();
		if (tile.kind() == Kind.WALL) {
			if ((tile.lx() == 0 || tile.lx() == 6) && (tile.lz() == 0 || tile.lz() == 6)) {
				return Level5Blocks.HOTEL_MARBLE_RED.defaultBlockState();
			}
			return hotelWall(tile, y, ceilY);
		}
		int[] orig = roomOrigin(plan, tile.cell());
		int rx = (tile.cell() % Level5Plan.N - orig[0]) * Level5Plan.CELL + tile.lx();
		int rz = (tile.cell() / Level5Plan.N - orig[1]) * Level5Plan.CELL + tile.lz();
		if (y == FLOOR_Y + 1) {
			if ((tile.lx() == 1 && tile.lz() == 1 && (rx < 6 || rx > 20))
					|| (tile.lx() == 5 && tile.lz() == 5 && (rz < 6 || rz > 20))) {
				return Level5Blocks.HOTEL_DINING_TABLE.defaultBlockState();
			}
			if (tile.lx() == 2 && tile.lz() == 1 && rx < 6) {
				return Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
			}
		}
		// One single flickering chandelier in the center of the empty 4x4 banquet hall
		if (rx == 14 && rz == 14 && y == ceilY - 1) {
			return Level5Blocks.HOTEL_CHANDELIER_IRON_FLICKER.defaultBlockState();
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState mirrorHallColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		int ceilY = FLOOR_Y + Level5Layout.CORRIDOR_HEIGHT + 1;
		if (y < FLOOR_Y || y > ceilY) return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
		if (y == FLOOR_Y) return Level5Blocks.HOTEL_MARBLE_CHECKER.defaultBlockState();
		if (y == ceilY) return Level5Blocks.HOTEL_CEILING_OCHRE.defaultBlockState();
		if (tile.kind() == Kind.WALL) {
			if (y == FLOOR_Y + 1) return Level5Blocks.HOTEL_WAINSCOT.defaultBlockState();
			if (y == ceilY - 1) return Level5Blocks.HOTEL_GILDED_MOLDING.defaultBlockState();
			return Level5Blocks.BEVERLY_MIRROR_PANEL.defaultBlockState();
		}
		if (y == ceilY - 1 && tile.lx() == 3 && tile.lz() == 3) {
			return Level5Blocks.HOTEL_CHANDELIER_IRON_DIM.defaultBlockState();
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState catwalkColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		int ceilY = FLOOR_Y + Level5Layout.CATWALK_HEIGHT + 1;
		if (y < FLOOR_Y - 2 || y > ceilY) {
			return y < FLOOR_Y ? Level5Blocks.BOILER_CONCRETE.defaultBlockState() : Level5Blocks.BOILER_CEILING_SLAB.defaultBlockState();
		}
		if ((tile.kind() == Kind.IRON_DOOR || tile.kind() == Kind.DOOR) && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			return doorBlock(seed, plan, tile, y);
		}
		if (y < FLOOR_Y) return Level5Blocks.BOILER_CONCRETE.defaultBlockState();
		if (y == FLOOR_Y) return Level5Blocks.BOILER_CONCRETE.defaultBlockState();
		if (y == ceilY) return Level5Blocks.BOILER_CEILING_SLAB.defaultBlockState();
		if (tile.kind() == Kind.WALL) {
			boolean corner = (tile.lx() == 0 || tile.lx() == 6) && (tile.lz() == 0 || tile.lz() == 6);
			return (corner ? Level5Blocks.BOILER_RIVETED_PLATE : Level5Blocks.BOILER_BRICK).defaultBlockState();
		}

		int ci = tile.cell() % Level5Plan.N;
		int cj = tile.cell() / Level5Plan.N;
		int rx = (ci - plan.catwalkI) * Level5Plan.CELL + tile.lx();
		int rz = (cj - plan.catwalkJ) * Level5Plan.CELL + tile.lz();

		// Ladders reach two past the deck (as in Level 2): you climb above it and step back onto it
		if (y >= FLOOR_Y + 1 && y <= FLOOR_Y + 7) {
			if (rx == 9 && rz == 1) return Level5Blocks.BOILER_RIVETED_PLATE.defaultBlockState();
			if (rx == 9 && rz == 2) return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
			if (rx == 11 && rz == 19) return Level5Blocks.BOILER_RIVETED_PLATE.defaultBlockState();
			if (rx == 11 && rz == 18) return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
		}

		// Upper criss-cross catwalk bridge at y = FLOOR_Y + 5 (37) with black iron railings at y = 38
		boolean onCrossBridge = (rx >= 9 && rx <= 11 && rz >= 3 && rz <= 17)
				|| (rz >= 9 && rz <= 11 && rx >= 2 && rx <= 18);
		if (onCrossBridge && y == FLOOR_Y + 5) {
			return Level5Blocks.BOILER_GREEN_WALKWAY.defaultBlockState();
		}
		if (onCrossBridge && y == FLOOR_Y + 6) {
			boolean edgeRail = ((rx == 9 || rx == 11) && (rz < 9 || rz > 11))
					|| ((rz == 9 || rz == 11) && (rx < 9 || rx > 11));
			boolean ladderStep = (rx == 9 && rz == 3) || (rx == 11 && rz == 17);
			if (edgeRail && !ladderStep) {
				return Level5Blocks.BOILER_RAILING.defaultBlockState();
			}
		}

		// Lower machinery in outer corners of the 3x3 bay
		if (y == FLOOR_Y + 1 && (rx == 1 || rx == 19) && (rz == 1 || rz == 19)) {
			return Level5Blocks.BOILER_HORIZONTAL.defaultBlockState()
					.setValue(Level5FacingBlock.FACING, rx == 1 ? Direction.EAST : Direction.WEST);
		}
		if (y == ceilY - 1 && tile.lx() == 3 && tile.lz() == 3) {
			return (rx == 10 && rz == 10) ? Level5Blocks.BOILER_CAGE_LAMP_LIT.defaultBlockState() : pickBoilerLamp(seed, x, z);
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState descentColumn(int x, int y, int z, Level5Plan plan, Tile tile) {
		int floorY = Level5Layout.DESCENT_FLOOR_Y;
		int ceilY = FLOOR_Y + Level5Layout.BOILER_WALK_HEIGHT + 1;
		if (y < floorY || y > ceilY) {
			return (y < floorY ? Level5Blocks.BOILER_RIVETED_PLATE : Level5Blocks.BOILER_CEILING_SLAB).defaultBlockState();
		}
		if (y == ceilY) return Level5Blocks.BOILER_CEILING_SLAB.defaultBlockState();

		boolean outerWall = tile.lx() == 0 || tile.lx() == 6 || tile.lz() == 0 || tile.lz() == 6;
		int openDir = plan.descentOpenDir;
		int ladderLx = openDir == Level5Plan.WEST ? 5 : 1;
		Direction ladderFace = openDir == Level5Plan.WEST ? Direction.WEST : Direction.EAST;

		// At y >= FLOOR_Y+1, obey plan doorway opening on descentOpenDir; below FLOOR_Y, wrap shaft in riveted steel
		if (y >= FLOOR_Y + 1 && tile.kind() == Kind.WALL) {
			return Level5Blocks.BOILER_RIVETED_PLATE.defaultBlockState();
		}
		if (y <= FLOOR_Y && outerWall) {
			return Level5Blocks.BOILER_RIVETED_PLATE.defaultBlockState();
		}

		if (y == floorY) {
			boolean centerHatch = tile.lx() >= 2 && tile.lx() <= 4 && tile.lz() >= 2 && tile.lz() <= 4;
			return (centerHatch ? Level5Blocks.BOILER_FLOOR_GRATE : Level5Blocks.BOILER_RIVETED_PLATE).defaultBlockState();
		}
		if (y >= floorY + 1 && y <= FLOOR_Y && tile.lx() == ladderLx && tile.lz() == 3) {
			return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, ladderFace);
		}
		if (y == FLOOR_Y) {
			return Level5Blocks.BOILER_FLOOR_GRATE.defaultBlockState();
		}
		if ((y == 22 && tile.lx() == 3 && tile.lz() == 1) || (y == ceilY - 1 && tile.lx() == 3 && tile.lz() == 3)) {
			return Level5Blocks.BOILER_CAGE_LAMP_DIM.defaultBlockState();
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState boilerColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		ZoneKind zone = tile.zone();
		int ceilY = FLOOR_Y + Level5Layout.ceilingHeight(zone) + 1;
		if (y < FLOOR_Y - 2) return Level5Blocks.BOILER_CONCRETE.defaultBlockState();
		if (y > ceilY) return Level5Blocks.BOILER_CEILING_SLAB.defaultBlockState();
		if (tile.kind() == Kind.IRON_DOOR && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 2) {
			return doorBlock(seed, plan, tile, y);
		}
		if (zone == ZoneKind.BOILER_WALKWAY && (y == FLOOR_Y - 2 || y == FLOOR_Y - 1)) {
			if (y == FLOOR_Y - 2) return Level5Blocks.BOILER_CONCRETE.defaultBlockState();
			boolean inCenterStrip = (tile.lx() >= 2 && tile.lx() <= 4) || (tile.lz() >= 2 && tile.lz() <= 4);
			if (!inCenterStrip) {
				return Level5Blocks.BOILER_PIPE_GAS.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
			}
			return Level5Blocks.BOILER_CONCRETE.defaultBlockState();
		}
		if (y < FLOOR_Y) return Level5Blocks.BOILER_CONCRETE.defaultBlockState();
		if (y == FLOOR_Y) {
			if (zone == ZoneKind.BOILER_WALKWAY) {
				return (isWalkwayTile(plan, tile) ? Level5Blocks.BOILER_GREEN_WALKWAY : Level5Blocks.BOILER_FLOOR_GRATE)
						.defaultBlockState();
			}
			return Level5Blocks.BOILER_CONCRETE.defaultBlockState();
		}
		if (y == ceilY) return Level5Blocks.BOILER_CEILING_SLAB.defaultBlockState();
		if (tile.kind() == Kind.EXIT && y <= FLOOR_Y + 2) return exitBlock(tile, y);
		if (tile.kind() == Kind.WALL || tile.kind() == Kind.EXIT) {
			if ((zone == ZoneKind.BOILER_MACHINERY || zone == ZoneKind.FURNACE_ROOM)
					&& (tile.lx() == 0 || tile.lx() == 6) && (tile.lz() == 0 || tile.lz() == 6)) {
				return Level5Blocks.BOILER_RIVETED_PLATE.defaultBlockState();
			}
			return Level5Blocks.BOILER_BRICK.defaultBlockState();
		}

		// Crawlspace narrow pipe gap: drop ceiling to 2 blocks at center + flank with rust/lagged pipes
		if (zone == ZoneKind.BOILER_WALKWAY && tile.variant() == CorridorVariant.CRAWLSPACE) {
			if (y == FLOOR_Y + 3 && tile.lx() >= 1 && tile.lx() <= 5 && tile.lz() >= 1 && tile.lz() <= 5) {
				return Level5Blocks.BOILER_PIPE_LAGGED.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
			}
			if ((y == FLOOR_Y + 1 || y == FLOOR_Y + 2) && !isCrawlCenterPath(plan, tile)) {
				return Level5Blocks.BOILER_PIPE_RUST.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
			}
			return Blocks.AIR.defaultBlockState();
		}

		if (zone == ZoneKind.BOILER_WALKWAY && y == FLOOR_Y + 1 && isWalkwayRailing(plan, tile)) {
			return Level5Blocks.BOILER_RAILING.defaultBlockState();
		}
		if (zone == ZoneKind.BOILER_WALKWAY && y == ceilY - 1) {
			if (tile.lx() == 1) return Level5Blocks.BOILER_PIPE_LAGGED.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
			if (tile.lz() == 5) return Level5Blocks.BOILER_PIPE_RUST.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
			if (tile.lx() == 3 && tile.lz() == 3) return pickBoilerLamp(seed, x, z);
		}

		if (zone == ZoneKind.FURNACE_ROOM) {
			if (y == FLOOR_Y + 1 && ((tile.lx() == 1 || tile.lx() == 5) && (tile.lz() == 1 || tile.lz() == 5))) {
				Direction f = tile.lx() == 1 ? Direction.EAST : Direction.WEST;
				return Level5Blocks.BOILER_FURNACE.defaultBlockState().setValue(Level5FacingBlock.FACING, f);
			}
			if (y == ceilY - 2 && tile.lx() == 2) {
				return Level5Blocks.BOILER_PIPE_RUST.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
			}
			// Dead-end Furnace Room has NO cage lamps: furnace embers are the sole light source
			return Blocks.AIR.defaultBlockState();
		}

		if (zone == ZoneKind.HIVE) {
			if ((tile.lx() == 1 || tile.lx() == 5) && (tile.lz() == 1 || tile.lz() == 5) && y <= FLOOR_Y + 3) {
				return Level5Blocks.BOILER_MOTH_NEST.defaultBlockState();
			}
			if (y == FLOOR_Y + 1 && (tile.lx() == 2 && tile.lz() == 5)) {
				return Level5Blocks.BOILER_MOTH_NEST.defaultBlockState();
			}
			if (y == ceilY - 1 && tile.lx() == 3 && tile.lz() == 3) {
				return Level5Blocks.BOILER_CAGE_LAMP_DIM.defaultBlockState();
			}
			return Blocks.AIR.defaultBlockState();
		}

		if (zone == ZoneKind.BOILER_ROW) {
			// Boilers in the corners only, so every doorway lane stays clear.
			boolean corner = (tile.lx() == 1 || tile.lx() == 5) && (tile.lz() == 1 || tile.lz() == 5);
			if (corner && y == FLOOR_Y + 1) {
				return Level5Blocks.BOILER_HORIZONTAL.defaultBlockState()
						.setValue(Level5FacingBlock.FACING, tile.lz() == 1 ? Direction.SOUTH : Direction.NORTH);
			}
			if (corner && tile.lz() == 1 && y == FLOOR_Y + 2) {
				return Level5Blocks.BOILER_HANDWHEEL.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			}
			if (y == ceilY - 2 && (tile.lz() == 1 || tile.lz() == 5)) {
				return Level5Blocks.BOILER_PIPE_LAGGED.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
			}
			// Hung low and always lit, or the row of boilers is lost in the dark.
			if (y == FLOOR_Y + 4 && tile.lx() == 3 && tile.lz() == 3) {
				return Level5Blocks.BOILER_CAGE_LAMP_LIT.defaultBlockState();
			}
		}

		if (zone == ZoneKind.BOILER_MACHINERY) {
			if (tile.lx() == 1 && tile.lz() == 1 && y == FLOOR_Y + 1) {
				return Level5Blocks.BOILER_HORIZONTAL.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
			}
			if (tile.lx() == 5 && tile.lz() == 1 && y == FLOOR_Y + 1) {
				return Level5Blocks.BOILER_HORIZONTAL.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
			}
			if (tile.lx() == 1 && tile.lz() == 5 && y == FLOOR_Y + 1) {
				return Level5Blocks.BOILER_FURNACE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
			}
			BlockState riser = leakingRiser(tile, y);
			if (riser != null) return riser;
			if (y == ceilY - 2 && tile.lx() == 2) {
				return Level5Blocks.BOILER_PIPE_LAGGED.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
			}
			if (y == ceilY - 3 && tile.lz() == 4) {
				return Level5Blocks.BOILER_PIPE_RUST.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
			}
			if (y == ceilY - 1 && tile.lx() == 3 && tile.lz() == 3) {
				return pickBoilerLamp(seed, x, z);
			}
		}
		return Blocks.AIR.defaultBlockState();
	}

	/** A floor-to-ceiling leaking pipe in the south-east corner with its valve wheel beside it, or null elsewhere. */
	private static BlockState leakingRiser(Tile tile, int y) {
		if (tile.lz() != 5 || y <= FLOOR_Y) return null;
		if (tile.lx() == 4 && y == FLOOR_Y + 2) {
			return Level5Blocks.BOILER_HANDWHEEL.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
		}
		if (tile.lx() != 5) return null;
		return (y == FLOOR_Y + 3 ? Level5Blocks.BOILER_PIPE_LEAK : Level5Blocks.BOILER_PIPE_RUST).defaultBlockState()
				.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
	}

	private static BlockState boilerPitColumn(long seed, int x, int y, int z, Level5Plan plan, Tile tile) {
		int pitFloor = Level5Layout.PIT_FLOOR_Y;
		int ceilY = FLOOR_Y + Level5Layout.BOILER_MACH_HEIGHT + 1;
		if (y < pitFloor || y > ceilY) {
			return (y < pitFloor ? Level5Blocks.BOILER_CONCRETE : Level5Blocks.BOILER_CEILING_SLAB).defaultBlockState();
		}
		int ci = tile.cell() % Level5Plan.N;
		int cj = tile.cell() / Level5Plan.N;

		if (y >= pitFloor + 1 && y <= FLOOR_Y) {
			if (ci == plan.pitI && cj == plan.pitJ && tile.lz() == 0 && tile.lx() == 3) {
				return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
			}
			if (ci == plan.pitI + 1 && cj == plan.pitJ + 1 && tile.lz() == 6 && tile.lx() == 3) {
				return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
			}
		}
		if (y == pitFloor) {
			if (tile.kind() == Kind.WALL) return Level5Blocks.BOILER_BRICK.defaultBlockState();
			boolean drainage = tile.lx() >= 2 && tile.lx() <= 4 && tile.lz() >= 2 && tile.lz() <= 4;
			return (drainage ? Blocks.WATER : Level5Blocks.BOILER_CONCRETE).defaultBlockState();
		}
		if (y == ceilY) return Level5Blocks.BOILER_CEILING_SLAB.defaultBlockState();
		if (tile.kind() == Kind.WALL) return Level5Blocks.BOILER_BRICK.defaultBlockState();
		if (y == pitFloor + 1 && ci == plan.pitI && cj == plan.pitJ + 1 && tile.lx() == 1 && tile.lz() == 5) {
			return Level5Blocks.BOILER_HORIZONTAL.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
		}
		if (y == ceilY - 2 && tile.lx() == 1) {
			return Level5Blocks.BOILER_PIPE_LAGGED.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
		}
		if (y == ceilY - 1 && tile.lx() == 3 && tile.lz() == 3) {
			return pickBoilerLamp(seed, x, z);
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState hotelFloor(Level5Plan plan, Tile tile) {
		if (tile.zone() == ZoneKind.SUITE_ROOM) {
			boolean firstCell = isFirstSuiteCell(plan, tile.cell());
			if (firstCell && tile.lx() == 1 && tile.lz() <= 2) {
				return Level5Blocks.HOTEL_MARBLE_CHECKER.defaultBlockState();
			}
			return Level5Blocks.HOTEL_PARQUET.defaultBlockState();
		}
		if (tile.zone() == ZoneKind.GUEST_ROOM) {
			return Level5Blocks.HOTEL_WALNUT_FLOOR.defaultBlockState();
		}
		boolean centerRunner = tile.lx() >= 2 && tile.lx() <= 4 && tile.lz() >= 2 && tile.lz() <= 4;
		if (!centerRunner) {
			if (tile.lx() >= 2 && tile.lx() <= 4 && (tile.lz() <= 1 || tile.lz() >= 5)) {
				return Level5Blocks.HOTEL_CARPET_SCARLET.defaultBlockState();
			}
			if (tile.lz() >= 2 && tile.lz() <= 4 && (tile.lx() <= 1 || tile.lx() >= 5)) {
				return Level5Blocks.HOTEL_CARPET_SCARLET.defaultBlockState();
			}
			return Level5Blocks.HOTEL_CARPET_BORDER.defaultBlockState();
		}
		return Level5Blocks.HOTEL_CARPET_SCARLET.defaultBlockState();
	}

	private static BlockState hotelCeiling(Tile tile) {
		if (tile.zone() == ZoneKind.MAIN_CORRIDOR && (tile.lx() == 0 || tile.lx() == 6 || tile.lz() == 0 || tile.lz() == 6)) {
			Direction.Axis axis = (tile.lz() == 0 || tile.lz() == 6) ? Direction.Axis.X : Direction.Axis.Z;
			return Level5Blocks.HOTEL_BEAM_PAINTED.defaultBlockState().setValue(Level5AxisBlock.AXIS, axis);
		}
		return Level5Blocks.HOTEL_CEILING_OCHRE.defaultBlockState();
	}

	private static BlockState hotelWall(Tile tile, int y, int ceilY) {
		if (tile.kind() == Kind.EXIT) return Level5Blocks.HOTEL_WOOD_PANEL.defaultBlockState();
		if (y == FLOOR_Y + 1) return Level5Blocks.HOTEL_WAINSCOT.defaultBlockState();
		if (y == ceilY - 1) return Level5Blocks.HOTEL_GILDED_MOLDING.defaultBlockState();
		return (tile.zone().isRoomLike() ? Level5Blocks.HOTEL_DAMASK_CREAM : Level5Blocks.HOTEL_DAMASK_RED).defaultBlockState();
	}

	private static BlockState doorBlock(long seed, Level5Plan plan, Tile tile, int y) {
		Direction facing = dirToFacing(tile.doorDir());
		if (tile.kind() == Kind.IRON_DOOR) {
			return Level5Blocks.BOILER_IRON_DOOR.defaultBlockState()
					.setValue(DoorBlock.FACING, facing)
					.setValue(DoorBlock.HALF, y == FLOOR_Y + 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
					.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
					.setValue(DoorBlock.OPEN, false);
		}
		boolean adjoining = isAdjoiningDoor(plan, tile.cell(), tile.doorDir());
		boolean locked = !adjoining && Math.floorMod(Level5Layout.hash(seed, tile.cell(), tile.doorDir(), 541), 100) < 70;
		return Level5Blocks.HOTEL_ROOM_DOOR.defaultBlockState()
				.setValue(DoorBlock.FACING, facing)
				.setValue(DoorBlock.HALF, y == FLOOR_Y + 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
				.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
				.setValue(DoorBlock.OPEN, false)
				.setValue(Level5RoomDoorBlock.LOCKED, locked);
	}

	private static boolean isAdjoiningDoor(Level5Plan plan, int cell, int dir) {
		if (dir < 0 || !plan.zones[cell].isRoomLike()) return false;
		int ci = cell % Level5Plan.N, cj = cell / Level5Plan.N;
		int ni = ci + Level5Plan.DX[dir], nj = cj + Level5Plan.DZ[dir];
		if (ni < 0 || ni >= Level5Plan.N || nj < 0 || nj >= Level5Plan.N) return false;
		return plan.zones[Level5Plan.cell(ni, nj)].isRoomLike();
	}

	private static Direction dirToFacing(int dir) {
		return switch (dir) {
			case Level5Plan.NORTH -> Direction.SOUTH;
			case Level5Plan.SOUTH -> Direction.NORTH;
			case Level5Plan.WEST -> Direction.EAST;
			default -> Direction.WEST;
		};
	}

	/**
	 * Where the 2x3 bed may stand in a 7x7 cell: part 0's lx/lz, the facing, and the one wall-middle tile
	 * whose doorway it would block. The first one with a solid wall there wins.
	 */
	private static final int[][] BED_SPOTS = {
			{4, 3, Direction.NORTH.get2DDataValue(), 6, 3}, // south-east corner, head south
			{1, 3, Direction.NORTH.get2DDataValue(), 0, 3}, // south-west corner, head south
			{3, 5, Direction.WEST.get2DDataValue(), 3, 6},  // south-east corner, head east
			{3, 2, Direction.WEST.get2DDataValue(), 3, 0},  // north-east corner, head east
	};

	/** This column's part of its cell's bed, or null. Falls back to the first spot when every side is open. */
	private static BlockState bedAt(long seed, int x, int z, Tile tile) {
		int cx = x - tile.lx(), cz = z - tile.lz();
		int[] spot = BED_SPOTS[0];
		for (int[] s : BED_SPOTS) {
			if (Level5Layout.tile(seed, cx + s[3], cz + s[4]).kind() == Kind.WALL) {
				spot = s;
				break;
			}
		}
		Direction facing = Direction.from2DDataValue(spot[2]);
		BlockPos here = new BlockPos(tile.lx(), 0, tile.lz());
		for (int part = 0; part < 6; part++) {
			if (((Level5BigBlock) Level5Blocks.HOTEL_BRASS_BED).cell(new BlockPos(spot[0], 0, spot[1]), facing, part).equals(here)) {
				return Level5Blocks.HOTEL_BRASS_BED.defaultBlockState()
						.setValue(Level5FacingBlock.FACING, facing).setValue(Level5BigBlock.PART, part);
			}
		}
		return null;
	}

	static final int ROOM_FURNISHED = 0, ROOM_EMPTY = 1, ROOM_MESSY = 2;

	static int roomStyle(long seed, int cellX, int cellZ) {
		int roll = Math.floorMod(Level5Layout.hash(seed, cellX, cellZ, 599), 10);
		return roll < 6 ? ROOM_FURNISHED : roll < 8 ? ROOM_EMPTY : ROOM_MESSY;
	}

	private static BlockState guestRoomFurniture(long seed, int x, int z, Tile tile) {
		int lx = tile.lx(), lz = tile.lz();
		int style = roomStyle(seed, Math.floorDiv(x, Level5Plan.CELL), Math.floorDiv(z, Level5Plan.CELL));
		if (style == ROOM_EMPTY) {
			return lx == 1 && lz == 5 ? Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState()
					.setValue(Level5FacingBlock.FACING, Direction.EAST) : null;
		}
		BlockState bed = bedAt(seed, x, z, tile);
		if (bed != null) return bed;
		if (style == ROOM_MESSY) {
			if (lx == 1 && lz == 1) return Level5Blocks.HOTEL_SUITCASE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
			if (lx == 5 && lz == 1) return Level5Blocks.HOTEL_BREAKFAST_CART.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
			if (lx == 1 && lz == 5) return Level5Blocks.HOTEL_DINING_CHAIR.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.NORTH);
			return null;
		}
		if (lx == 1 && lz == 1) return Level5Blocks.HOTEL_WARDROBE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
		if (lx == 5 && lz == 1) return Level5Blocks.HOTEL_WRITING_DESK.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
		if (lx == 1 && lz == 5 && Math.floorMod(Level5Layout.hash(seed, tile.cell(), 0, 547), 10) < 4) {
			return Level5Blocks.HOTEL_PHONOGRAPH.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
		}
		return null;
	}

	private static BlockState suiteRoomFurniture(long seed, int x, int z, Level5Plan plan, Tile tile) {
		boolean livingCell = isFirstSuiteCell(plan, tile.cell());
		int lx = tile.lx(), lz = tile.lz();
		if (livingCell) {
			if (lx == 5 && lz == 1) return Level5Blocks.HOTEL_CHESTERFIELD.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			if (lx == 5 && lz == 3) return Level5Blocks.HOTEL_PEDESTAL_TABLE.defaultBlockState();
			if (lx == 1 && lz == 5) return Level5Blocks.HOTEL_PHONOGRAPH.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
		} else {
			BlockState bed = bedAt(seed, x, z, tile);
			if (bed != null) return bed;
			if (lx == 1 && lz == 1) return Level5Blocks.HOTEL_WARDROBE.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			if (lx == 5 && lz == 1) return Level5Blocks.HOTEL_WRITING_DESK.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
		}
		return null;
	}

	private static boolean isFirstSuiteCell(Level5Plan plan, int cell) {
		int rid = plan.roomId[cell];
		for (int c = 0; c < cell; c++) {
			if (plan.roomId[c] == rid) return false;
		}
		return true;
	}

	private static BlockState alcoveFurniture(Level5Plan plan, Tile tile) {
		int c = tile.cell(), lx = tile.lx(), lz = tile.lz();
		if (plan.edge(c, Level5Plan.NORTH) == Edge.WALL) {
			if (lx == 3 && lz == 1) return Level5Blocks.HOTEL_CHESTERFIELD.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
			if (lx == 5 && lz == 1) return Level5Blocks.HOTEL_PEDESTAL_TABLE.defaultBlockState();
		} else if (plan.edge(c, Level5Plan.SOUTH) == Edge.WALL) {
			if (lx == 3 && lz == 5) return Level5Blocks.HOTEL_CHESTERFIELD.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.NORTH);
			if (lx == 1 && lz == 5) return Level5Blocks.HOTEL_PEDESTAL_TABLE.defaultBlockState();
		} else if (plan.edge(c, Level5Plan.WEST) == Edge.WALL) {
			if (lx == 1 && lz == 3) return Level5Blocks.HOTEL_CHESTERFIELD.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
			if (lx == 1 && lz == 5) return Level5Blocks.HOTEL_PEDESTAL_TABLE.defaultBlockState();
		} else if (plan.edge(c, Level5Plan.EAST) == Edge.WALL) {
			if (lx == 5 && lz == 3) return Level5Blocks.HOTEL_CHESTERFIELD.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
			if (lx == 5 && lz == 1) return Level5Blocks.HOTEL_PEDESTAL_TABLE.defaultBlockState();
		}
		return null;
	}

	private static boolean isJoggedOffset(Level5Plan plan, Tile tile) {
		int c = tile.cell(), lx = tile.lx(), lz = tile.lz();
		boolean ns = plan.edge(c, Level5Plan.NORTH) == Edge.OPEN && plan.edge(c, Level5Plan.SOUTH) == Edge.OPEN;
		if (ns) {
			return (lx == 1 && lz >= 1 && lz <= 2) || (lx == 5 && lz >= 4 && lz <= 5);
		}
		return (lz == 1 && lx >= 1 && lx <= 2) || (lz == 5 && lx >= 4 && lx <= 5);
	}

	private static boolean isCurvedChamfer(Level5Plan plan, Tile tile) {
		int c = tile.cell(), lx = tile.lx(), lz = tile.lz();
		boolean wN = plan.edge(c, Level5Plan.NORTH) == Edge.WALL;
		boolean wS = plan.edge(c, Level5Plan.SOUTH) == Edge.WALL;
		boolean wW = plan.edge(c, Level5Plan.WEST) == Edge.WALL;
		boolean wE = plan.edge(c, Level5Plan.EAST) == Edge.WALL;
		return (wN && wW && lx <= 2 && lz <= 2 && lx + lz <= 3)
				|| (wN && wE && lx >= 4 && lz <= 2 && (6 - lx) + lz <= 3)
				|| (wS && wW && lx <= 2 && lz >= 4 && lx + (6 - lz) <= 3)
				|| (wS && wE && lx >= 4 && lz >= 4 && (6 - lx) + (6 - lz) <= 3);
	}

	private static boolean isInnerChamferSeat(Tile tile) {
		return (tile.lx() == 2 && tile.lz() == 1) || (tile.lx() == 4 && tile.lz() == 1)
				|| (tile.lx() == 2 && tile.lz() == 5) || (tile.lx() == 4 && tile.lz() == 5);
	}

	private static boolean isDoorSlotForDir(int lx, int lz, int dir) {
		return switch (dir) {
			case Level5Plan.NORTH -> lz == 0 && lx == 3;
			case Level5Plan.SOUTH -> lz == Level5Plan.CELL - 1 && lx == 3;
			case Level5Plan.WEST -> lx == 0 && lz == 3;
			default -> lx == Level5Plan.CELL - 1 && lz == 3;
		};
	}

	private static boolean isInsetDoorForDir(int lx, int lz, int dir) {
		return switch (dir) {
			case Level5Plan.NORTH -> lz == 1 && lx == 3;
			case Level5Plan.SOUTH -> lz == Level5Plan.CELL - 2 && lx == 3;
			case Level5Plan.WEST -> lx == 1 && lz == 3;
			default -> lx == Level5Plan.CELL - 2 && lz == 3;
		};
	}

	private static boolean isCrawlCenterPath(Level5Plan plan, Tile tile) {
		boolean ns = plan.edge(tile.cell(), Level5Plan.NORTH) == Edge.OPEN && plan.edge(tile.cell(), Level5Plan.SOUTH) == Edge.OPEN;
		return ns ? (tile.lx() == 3) : (tile.lz() == 3);
	}

	private static int[] roomOrigin(Level5Plan plan, int cell) {
		int rid = plan.roomId[cell];
		int ci = cell % Level5Plan.N, cj = cell / Level5Plan.N;
		while (ci > 0 && plan.roomId[Level5Plan.cell(ci - 1, cj)] == rid) ci--;
		while (cj > 0 && plan.roomId[Level5Plan.cell(ci, cj - 1)] == rid) cj--;
		return new int[] {ci, cj};
	}

	private static BlockState columnLobbyFurniture(Level5Plan plan, Tile tile, int y) {
		int ci = tile.cell() % Level5Plan.N, cj = tile.cell() / Level5Plan.N;
		boolean northOuter = cj > 0 && plan.zones[Level5Plan.cell(ci, cj - 1)] != ZoneKind.COLUMN_LOBBY;
		boolean southOuter = cj + 1 < Level5Plan.N && plan.zones[Level5Plan.cell(ci, cj + 1)] != ZoneKind.COLUMN_LOBBY;
		boolean westOuter = ci > 0 && plan.zones[Level5Plan.cell(ci - 1, cj)] != ZoneKind.COLUMN_LOBBY;
		boolean eastOuter = ci + 1 < Level5Plan.N && plan.zones[Level5Plan.cell(ci + 1, cj)] != ZoneKind.COLUMN_LOBBY;

		if (northOuter && westOuter && tile.lx() == 1 && tile.lz() == 1 && y == FLOOR_Y + 1) {
			return Level5Blocks.HOTEL_GRANDFATHER_CLOCK.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.SOUTH);
		}
		if (northOuter && eastOuter && tile.lx() == 5 && tile.lz() == 1 && y == FLOOR_Y + 1) {
			return Level5Blocks.HOTEL_LUGGAGE_CART.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.WEST);
		}
		if (southOuter && westOuter && tile.lx() == 1 && tile.lz() == 5) {
			if (y == FLOOR_Y + 1) return Level5Blocks.HOTEL_FRONT_DESK.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.NORTH);
			if (y == FLOOR_Y + 2) return Level5Blocks.HOTEL_SERVICE_BELL.defaultBlockState();
		}
		if (!northOuter && !southOuter && !westOuter && !eastOuter && y == FLOOR_Y + 1) {
			if (tile.lx() == 2 && tile.lz() == 3) return Level5Blocks.HOTEL_CHESTERFIELD.defaultBlockState().setValue(Level5FacingBlock.FACING, Direction.EAST);
			if (tile.lx() == 4 && tile.lz() == 3) return Level5Blocks.HOTEL_PEDESTAL_TABLE.defaultBlockState();
		}
		return null;
	}

	private static BlockState maybePortrait(long seed, int x, int z, Level5Plan plan, Tile tile) {
		int lx = tile.lx(), lz = tile.lz();
		Direction face = null;
		if (lz == 1 && lx == 3 && plan.edge(tile.cell(), Level5Plan.NORTH) == Edge.WALL) face = Direction.SOUTH;
		else if (lz == 5 && lx == 3 && plan.edge(tile.cell(), Level5Plan.SOUTH) == Edge.WALL) face = Direction.NORTH;
		else if (lx == 1 && lz == 3 && plan.edge(tile.cell(), Level5Plan.WEST) == Edge.WALL) face = Direction.EAST;
		else if (lx == 5 && lz == 3 && plan.edge(tile.cell(), Level5Plan.EAST) == Edge.WALL) face = Direction.WEST;
		if (face == null || face == firstWallDir(plan, tile.cell())) return null;
		if (Math.floorMod(Level5Layout.hash(seed, x, z, 557), 3) != 0) return null;
		return Level5Blocks.HOTEL_PORTRAIT.defaultBlockState().setValue(Level5FacingBlock.FACING, face);
	}

	private static BlockState exitBlock(Tile tile, int y) {
		Level5Plan.PlacedExit pe = tile.exit();
		Direction facing = dirToFacing(pe.dir());
		Block block = pe.exit() == Level5Exit.ELEVATOR_3
				? Level5Blocks.HOTEL_ELEVATOR_3
				: Level5Blocks.HOTEL_STAIRWELL_4;
		return block.defaultBlockState()
				.setValue(Level5ExitBlock.FACING, facing)
				.setValue(Level5ExitBlock.PART, y == FLOOR_Y + 1 ? 0 : 1);
	}

	private static BlockState maybeHotelSconce(long seed, int x, int z, Level5Plan plan, Tile tile) {
		int lx = tile.lx(), lz = tile.lz();
		Direction face = null;
		if (lz == 1 && lx == 3 && plan.edge(tile.cell(), Level5Plan.NORTH) == Edge.WALL) face = Direction.SOUTH;
		else if (lz == 5 && lx == 3 && plan.edge(tile.cell(), Level5Plan.SOUTH) == Edge.WALL) face = Direction.NORTH;
		else if (lx == 1 && lz == 3 && plan.edge(tile.cell(), Level5Plan.WEST) == Edge.WALL) face = Direction.EAST;
		else if (lx == 5 && lz == 3 && plan.edge(tile.cell(), Level5Plan.EAST) == Edge.WALL) face = Direction.WEST;
		if (face == null) return null;
		if ((tile.zone() == ZoneKind.MAIN_CORRIDOR || tile.zone().isRoomLike()) && face != firstWallDir(plan, tile.cell())) {
			return null;
		}
		return pickLamp(seed, x, z,
				Level5Blocks.HOTEL_SCONCE_LIT, Level5Blocks.HOTEL_SCONCE_DIM,
				Level5Blocks.HOTEL_SCONCE_FLICKER, Level5Blocks.HOTEL_SCONCE_BROKEN)
				.setValue(Level5FacingBlock.FACING, face);
	}

	private static Direction firstWallDir(Level5Plan plan, int cell) {
		if (plan.edge(cell, Level5Plan.NORTH) == Edge.WALL) return Direction.SOUTH;
		if (plan.edge(cell, Level5Plan.SOUTH) == Edge.WALL) return Direction.NORTH;
		if (plan.edge(cell, Level5Plan.WEST) == Edge.WALL) return Direction.EAST;
		return Direction.WEST;
	}

	private static boolean isAdjacentToExit(int lx, int lz, int dir) {
		return switch (dir) {
			case Level5Plan.NORTH -> lz == 1 && (lx == 2 || lx == 4);
			case Level5Plan.SOUTH -> lz == 5 && (lx == 2 || lx == 4);
			case Level5Plan.WEST -> lx == 1 && (lz == 2 || lz == 4);
			case Level5Plan.EAST -> lx == 5 && (lz == 2 || lz == 4);
			default -> false;
		};
	}

	/** The wall tiles either side of the working lift, so there are always three in a row. */
	private static boolean isBesideLift(Level5Plan plan, Tile tile) {
		for (Level5Plan.PlacedExit pe : plan.exits) {
			if (pe.cell() != tile.cell() || pe.exit() != Level5Exit.ELEVATOR_3) continue;
			boolean northSouth = pe.dir() == Level5Plan.NORTH || pe.dir() == Level5Plan.SOUTH;
			int along = northSouth ? tile.lx() : tile.lz();
			int depth = northSouth ? tile.lz() : tile.lx();
			return depth == (pe.dir() == Level5Plan.NORTH || pe.dir() == Level5Plan.WEST ? 0 : Level5Plan.CELL - 1)
					&& (along == 1 || along == 5);
		}
		return false;
	}

	private static boolean isWallCenterOnClosedEdge(Level5Plan plan, Tile tile) {
		int c = tile.cell(), lx = tile.lx(), lz = tile.lz();
		return (lz == 0 && lx == 3 && plan.edge(c, Level5Plan.NORTH) == Edge.WALL)
				|| (lz == 6 && lx == 3 && plan.edge(c, Level5Plan.SOUTH) == Edge.WALL)
				|| (lx == 0 && lz == 3 && plan.edge(c, Level5Plan.WEST) == Edge.WALL)
				|| (lx == 6 && lz == 3 && plan.edge(c, Level5Plan.EAST) == Edge.WALL);
	}

	private static boolean isWalkwayTile(Level5Plan plan, Tile tile) {
		int lx = tile.lx(), lz = tile.lz();
		if (lx >= 2 && lx <= 4 && lz >= 2 && lz <= 4) return true;
		if (lx >= 2 && lx <= 4 && lz <= 1 && plan.edge(tile.cell(), Level5Plan.NORTH) != Edge.WALL) return true;
		if (lx >= 2 && lx <= 4 && lz >= 5 && plan.edge(tile.cell(), Level5Plan.SOUTH) != Edge.WALL) return true;
		if (lz >= 2 && lz <= 4 && lx <= 1 && plan.edge(tile.cell(), Level5Plan.WEST) != Edge.WALL) return true;
		return lz >= 2 && lz <= 4 && lx >= 5 && plan.edge(tile.cell(), Level5Plan.EAST) != Edge.WALL;
	}

	private static boolean isWalkwayRailing(Level5Plan plan, Tile tile) {
		if (isWalkwayTile(plan, tile)) return false;
		int lx = tile.lx(), lz = tile.lz();
		return (lx == 1 || lx == 5) && lz >= 1 && lz <= 5
				|| (lz == 1 || lz == 5) && lx >= 1 && lx <= 5;
	}

	private static BlockState pickChandelier(long seed, int x, int z) {
		return pickLamp(seed, x, z,
				Level5Blocks.HOTEL_CHANDELIER_IRON_LIT, Level5Blocks.HOTEL_CHANDELIER_IRON_DIM,
				Level5Blocks.HOTEL_CHANDELIER_IRON_FLICKER, Level5Blocks.HOTEL_CHANDELIER_IRON_BROKEN);
	}

	private static BlockState pickLamp(long seed, int x, int z, Block lit, Block dim, Block flicker, Block broken) {
		int roll = Math.floorMod(Level5Layout.hash(seed, x, z, 521), 100);
		if (roll < 70) return lit.defaultBlockState();
		if (roll < 90) return dim.defaultBlockState();
		if (roll < 98) return flicker.defaultBlockState();
		return broken.defaultBlockState();
	}

	private static BlockState pickBoilerLamp(long seed, int x, int z) {
		int roll = Math.floorMod(Level5Layout.hash(seed, x, z, 523), 100);
		if (roll < 30) return Level5Blocks.BOILER_CAGE_LAMP_LIT.defaultBlockState();
		if (roll < 42) return Level5Blocks.BOILER_CAGE_LAMP_DIM.defaultBlockState();
		if (roll < 50) return Level5Blocks.BOILER_CAGE_LAMP_FLICKER.defaultBlockState();
		return Level5Blocks.BOILER_CAGE_LAMP_BROKEN.defaultBlockState();
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState,
			StructureManager structureManager, ChunkAccess chunk) {
		long seed = planSeed(randomState);
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
		for (int x = 0; x < 16; x++) {
			int wx = minX + x;
			for (int z = 0; z < 16; z++) {
				int wz = minZ + z;
				Level5Plan plan = Level5Layout.plan(seed, wx, wz);
				Tile tile = Level5Layout.tile(seed, wx, wz);
				PlacedPoi poi = Level5PoiPlan.atCell(seed, wx, wz);
				for (int y = MIN_Y; y <= MAX_Y; y++) {
					BlockState state = furnished(seed, wx, y, wz, plan, tile, poi);
					chunk.setBlockState(pos.set(x, y, z), state);
					// Worldgen places bars unconnected; this makes them join their neighbours on load.
					if (state.getBlock() instanceof Level5BarsBlock) chunk.markPosForPostProcessing(pos);
					oceanFloor.update(x, y, z, state);
					surface.update(x, y, z, state);
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		long seed = planSeed(randomState);
		BlockState[] states = new BlockState[HEIGHT];
		Level5Plan plan = Level5Layout.plan(seed, x, z);
		Tile tile = Level5Layout.tile(seed, x, z);
		PlacedPoi poi = Level5PoiPlan.atCell(seed, x, z);
		for (int i = 0; i < HEIGHT; i++) {
			states[i] = furnished(seed, x, MIN_Y + i, z, plan, tile, poi);
		}
		return new NoiseColumn(MIN_Y, states);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		return FLOOR_Y + Level5Layout.CORRIDOR_HEIGHT + 2;
	}

	@Override
	public void applyCarvers(WorldGenRegion region, long seed, RandomState randomState, BiomeManager biomeManager,
			StructureManager structureManager, ChunkAccess chunk) {
	}

	@Override
	public void buildSurface(WorldGenRegion region, StructureManager structureManager, RandomState randomState, ChunkAccess chunk) {
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public void addDebugScreenInfo(List<String> result, RandomState randomState, BlockPos feetPos) {
	}

	@Override
	public int getMinY() {
		return MIN_Y;
	}

	@Override
	public int getGenDepth() {
		return HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return 0;
	}
}
