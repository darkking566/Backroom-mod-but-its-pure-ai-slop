package dev.noclip.backrooms.level7;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.props.BigPropBlock;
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
import dev.noclip.backrooms.core.LongBedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.jspecify.annotations.Nullable;

/**
 * Level 7 B02 skeleton: the 192-high sea, the start shelf with its near-vertical drop, the undulating deep floor,
 * and the entrance house on its concrete ceiling fragment, in the B04 l7_ materials (B08 furnishes the house).
 */
final class Level7ChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level7ChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level7ChunkGenerator::new, generator -> generator.biomeSource);

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();
	private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();

	Level7ChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	static long planSeed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(Level7.id("level_7_plan")).at(0, 0, 0).nextLong();
	}

	/**
	 * The l7_ materials the generator places. Unit tests cannot register blocks (the registries are frozen there), so
	 * they pass distinct vanilla stand-ins; the game uses {@link #live()}, loaded only on first use.
	 */
	record Palette(BlockState basalt, BlockState tideRock, BlockState tarRock, BlockState carpetScrap, BlockState slab,
			BlockState carpet, BlockState puddle, BlockState wall, BlockState roof, BlockState beam, BlockState shaft,
			BlockState ladder, Pieces pieces) {
		static Palette live() {
			return Live.PALETTE;
		}

		private static final class Live {
			static final Palette PALETTE = new Palette(Level7Blocks.ISLAND_BASALT.defaultBlockState(),
					Level7Blocks.WET_TIDE_ROCK.defaultBlockState(), Level7Blocks.ABYSS_TAR_ROCK.defaultBlockState(),
					Level7Blocks.SEAFLOOR_CARPET_SCRAP.defaultBlockState(), Level7Blocks.CONCRETE_CEILING_SLAB.defaultBlockState(),
					Level7Blocks.WET_CARPET.defaultBlockState(), Level7Blocks.WET_CARPET_PUDDLE.defaultBlockState(),
					Level7Blocks.DAMP_CONCRETE_WALL.defaultBlockState(), Level7Blocks.DAMP_CEILING.defaultBlockState(),
					Level7Blocks.CEILING_BEAM.defaultBlockState(), Level7Blocks.LIGHT_SHAFT.defaultBlockState(),
					Level7Blocks.ROPE_LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH),
					Palette::livePiece);
		}

		private static Block exitDoor(Level7Layout.Piece piece) {
			return switch (piece) {
				case L8_CREVICE -> Level7Blocks.L8_CREVICE;
				case NOT_AN_EXIT_DOOR -> Level7Blocks.NOT_AN_EXIT_DOOR;
				case RING_DOOR -> Level7Blocks.RING_DOOR;
				case HOSPITAL_DOOR -> Level7Blocks.HOSPITAL_DOOR;
				default -> Level7Blocks.MODERN_DOOR;
			};
		}

		private static BlockState livePiece(Level7Layout.Piece piece, Direction facing, int part, boolean water) {
			Block block = switch (piece) {
				case HOUSE_BOOKCASE -> Level7Blocks.HOUSE_BOOKCASE;
				case COFFEE_TABLE -> Level7Blocks.COFFEE_TABLE;
				case HOUSE_CHAIR -> Level7Blocks.HOUSE_CHAIR;
				case FOLDING_CHAIR -> Level7Blocks.FOLDING_CHAIR;
				case CABIN_BOOKSHELF -> Level7Blocks.CABIN_BOOKSHELF;
				case DRIFTWOOD_PILE -> Level7Blocks.DRIFTWOOD_PILE;
				case SCRAP_PILE -> Level7Blocks.SCRAP_PILE;
				case CAMPFIRE_ASH -> Level7Blocks.CAMPFIRE_ASH;
				case STACKED_WARDROBE -> Level7Blocks.STACKED_WARDROBE;
				case TAR_BEDFRAME -> Level7Blocks.TAR_BEDFRAME;
				case SIDEWAYS_BOAT -> Level7Blocks.SIDEWAYS_BOAT;
				case BROKEN_SKIFF -> Level7Blocks.BROKEN_SKIFF;
				case WRECK_CRATE -> Level7Blocks.WRECK_CRATE;
				case JAWED_SKULL -> Level7Blocks.JAWED_SKULL;
				case GIANT_RIBCAGE -> Level7Blocks.GIANT_RIBCAGE;
				case FINNED_LEG -> Level7Blocks.FINNED_LEG;
				case FISH_SKULL -> Level7Blocks.FISH_SKULL;
				case FISH_SPINE -> Level7Blocks.FISH_SPINE;
				case FISH_TAIL -> Level7Blocks.FISH_TAIL;
				case TWISTED_I_BEAM -> Level7Blocks.TWISTED_I_BEAM;
				case ELECTRICAL_BOX -> Level7Blocks.ELECTRICAL_BOX;
				case BURIED_TABLE -> Level7Blocks.BURIED_TABLE;
				case BURIED_CHAIR -> Level7Blocks.BURIED_CHAIR;
				case RUSTED_CAR -> Level7Blocks.RUSTED_CAR;
				case WARNING_BUOY -> Level7Blocks.WARNING_BUOY;
				case CAPTAIN_SAFE -> Level7Blocks.CAPTAIN_SAFE;
				case DRAIN_VALVE -> Level7Blocks.DRAIN_VALVE;
				case HOLD_CAR -> Level7Blocks.HOLD_CAR;
				case HELM_WHEEL -> Level7Blocks.HELM_WHEEL;
				case ENGINE_TELEGRAPH -> Level7Blocks.ENGINE_TELEGRAPH;
				case LIFEBOAT_DAVIT -> Level7Blocks.LIFEBOAT_DAVIT;
				case CRYSTAL_CHANDELIER -> Level7Blocks.CRYSTAL_CHANDELIER;
				case VELVET_CHAIR -> Level7Blocks.VELVET_CHAIR;
				case SHIP_PIPE -> Level7Blocks.SHIP_PIPE;
				case SHIPPING_CONTAINER -> Level7Blocks.SHIPPING_CONTAINER;
				case WRECKED_BUNK -> Level7Blocks.WRECKED_BUNK;
				case SHIP_CRATE -> Level7Blocks.SHIP_CRATE;
				case OFFICE_CABINET -> Level7Blocks.OFFICE_CABINET;
				case HOUSE_CHEST -> Level7Blocks.HOUSE_CHEST;
				case TOWER_LOCKER -> Level7Blocks.TOWER_LOCKER;
				case REEF_CACHE -> Level7Blocks.REEF_CACHE;
				case ENGINE_PISTON -> Level7Blocks.ENGINE_PISTON;
				case SHIP_PHONOGRAPH -> Level7Blocks.SHIP_PHONOGRAPH;
				case HULL_PORTHOLE -> Level7Blocks.HULL_PORTHOLE;
				case BIOLUM_BARNACLE -> Level7Blocks.BIOLUM_BARNACLE;
				case RUSTED_GIRDER -> Level7Blocks.RUSTED_GIRDER;
				default -> null;
			};
			BlockState state = block != null
					? block.defaultBlockState().setValue(BigPropBlock.FACING, facing).setValue(BigPropBlock.PART, part)
					: switch (piece) {
						case FLUORESCENT_LAMP -> Level7Blocks.FLUORESCENT_LAMP.defaultBlockState()
								.setValue(Level7LampBlock.MODE, Level7LampBlock.Mode.FLICKER);
						case BROKEN_LAMP -> Level7Blocks.FLUORESCENT_LAMP.defaultBlockState()
								.setValue(Level7LampBlock.MODE, Level7LampBlock.Mode.BROKEN).setValue(Level7LampBlock.ON, false);
						case HULL_PLATE -> Level7Blocks.RUSTED_HULL_PLATE.defaultBlockState();
						case RIVET_WALL -> Level7Blocks.RIVETED_IRON_WALL.defaultBlockState();
						case HULL_GRATE -> Level7Blocks.HULL_GRATE_FLOOR.defaultBlockState();
						case SHIP_GLASS -> Level7Blocks.SHIP_GLASS.defaultBlockState();
						case MODERN_GLASS -> Level7Blocks.MODERN_GLASS.defaultBlockState();
						case MODERN_STUCCO -> Level7Blocks.MODERN_STUCCO.defaultBlockState();
						case PINK_ARCH_STONE -> Level7Blocks.PINK_ARCH_STONE.defaultBlockState();
						case HOSPITAL_TILE -> Level7Blocks.HOSPITAL_TILE.defaultBlockState();
						case VERDIGRIS_BRONZE -> Level7Blocks.VERDIGRIS_BRONZE.defaultBlockState();
						case ENGINE_BLOCK -> Level7Blocks.ENGINE_BLOCK.defaultBlockState();
						case GRAVITY_WATER -> Level7Blocks.GRAVITY_WATER.defaultBlockState().setValue(Level7GravityWaterBlock.PULL, facing);
						case GLITCH_SHARD -> Level7Blocks.GLITCH_SHARD.defaultBlockState();
						case BONE_FRAGMENTS -> Level7Blocks.BONE_FRAGMENTS.defaultBlockState();
						case CARPET_FIBER -> Level7Blocks.CARPET_FIBER.defaultBlockState();
						case BUBBLE_VENT -> Level7Blocks.BUBBLE_VENT.defaultBlockState();
						case L8_CREVICE, NOT_AN_EXIT_DOOR, RING_DOOR, HOSPITAL_DOOR, MODERN_DOOR -> exitDoor(piece).defaultBlockState()
								.setValue(BlockStateProperties.HORIZONTAL_FACING, facing).setValue(Level7ExitDoorBlock.UPPER, part == 1);
						case FALSE_FLOOR -> Level7Blocks.FALSE_FLOOR.defaultBlockState();
						case ORANGE_HAZE -> Level7Blocks.ORANGE_HAZE.defaultBlockState();
						case FOG_CORE -> Level7Blocks.FOG_CORE.defaultBlockState();
						case ARCH_GATE -> Level7Blocks.ARCH_GATE.defaultBlockState();
						case EMERGENCY_LIGHT -> Level7Blocks.EMERGENCY_LIGHT.defaultBlockState().setValue(Level7EmergencyLightBlock.FACING, facing)
								.setValue(Level7EmergencyLightBlock.COLOR, Level7EmergencyLightBlock.Colour.values()[part & 1])
								.setValue(Level7LampBlock.MODE, Level7LampBlock.Mode.values()[part >> 1]);
						case SHIP_LOG -> Level7Blocks.SHIP_LOG.defaultBlockState().setValue(Level7ShipLogBlock.FACING, facing)
								.setValue(Level7ShipLogBlock.VARIANT, part);
						// Both halves: a lone head in the cold pool would find no dry cell for its foot and be dropped.
						case METAL_BUNK_BED -> Level7Blocks.METAL_BUNK_BED.defaultBlockState().setValue(LongBedBlock.FACING, facing)
								.setValue(LongBedBlock.PART, part == 0 ? net.minecraft.world.level.block.state.properties.BedPart.HEAD
										: net.minecraft.world.level.block.state.properties.BedPart.FOOT);
						case RICKETY_STAIRS -> Level7Blocks.RICKETY_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing);
						case SHIP_STAIR -> Level7Blocks.SHIP_STAIR.defaultBlockState().setValue(StairBlock.FACING, facing);
						case HOUSE_SHINGLES -> Level7Blocks.HOUSE_SHINGLES.defaultBlockState();
						case HOUSE_SHINGLE_STAIR -> Level7Blocks.HOUSE_SHINGLE_STAIR.defaultBlockState().setValue(StairBlock.FACING, facing);
						case HOUSE_TRIM -> Level7Blocks.HOUSE_TRIM.defaultBlockState();
						case HOUSE_WINDOW -> Level7Blocks.HOUSE_WINDOW.defaultBlockState();
						// left open, its leaf against the west jamb (away from the rope ladder east of the door)
						case HOUSE_DOOR -> Level7Blocks.HOUSE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing)
								.setValue(DoorBlock.OPEN, true).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
								.setValue(DoorBlock.HALF, part == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
						case PINK_ARCH_STAIR -> Level7Blocks.PINK_ARCH_STAIR.defaultBlockState()
								.setValue(StairBlock.FACING, facing)
								.setValue(StairBlock.HALF, part == 1 ? Half.TOP : Half.BOTTOM);
						case BRONZE_STAIR -> Level7Blocks.BRONZE_STAIR.defaultBlockState()
								.setValue(StairBlock.FACING, facing)
								.setValue(StairBlock.HALF, part == 1 ? Half.TOP : Half.BOTTOM);
						case HULL_HATCH -> Level7Blocks.HULL_HATCH.defaultBlockState().setValue(TrapDoorBlock.FACING, facing)
								.setValue(TrapDoorBlock.HALF, Half.TOP);
						default -> throw new IllegalArgumentException(piece.name());
					};
			return wet(state, water);
		}
	}

	/** The state of one cell of a laid-out piece. */
	interface Pieces {
		BlockState at(Level7Layout.Piece piece, Direction facing, int part, boolean water);

		default BlockState at(Level7Layout.Piece piece, Direction facing, int part) {
			return at(piece, facing, part, false);
		}
	}

	/** The cell of a piece from {@code placed} at (lx, y, lz), or null. */
	static @Nullable BlockState piece(Palette m, java.util.List<Level7Layout.Placed> placed, int lx, int y, int lz, boolean water) {
		for (Level7Layout.Placed p : placed) {
			var piece = p.piece();
			// no piece reaches more than 3 cells from its origin across, or below it
			if (Math.abs(p.x() - lx) > 3 || Math.abs(p.z() - lz) > 3 || y < p.y() || y >= p.y() + piece.height) continue;
			for (int part = 0; part < piece.cells(); part++) {
				BlockPos c = BigPropBlock.cell(piece.width, piece.depth, new BlockPos(p.x(), p.y(), p.z()), p.facing(), part);
				if (c.getX() == lx && c.getY() == y && c.getZ() == lz) return m.pieces().at(piece, p.facing(), part, water);
			}
		}
		return null;
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		return blockAt(Palette.live(), seed, x, y, z);
	}

	/** What a column's blocks all need, worked out once per column instead of once per block (the sea is 480 tall). */
	private record Column(long seed, int x, int z, int seabed, int ringTop, Level7Layout.@Nullable ExitSite site, boolean wreck,
			List<Level7Layout.Placed> bones, int islandTop, int ledge, boolean gravity, Level7Layout.@Nullable Island island,
			List<Level7Layout.Placed> islandPieces) {
	}

	/** An island's pieces, kept for the region the last column was in (each column would rebuild the same list). */
	private static final ThreadLocal<Object[]> LAST_ISLAND = ThreadLocal.withInitial(() -> new Object[2]);

	private static List<Level7Layout.Placed> islandPieces(long seed, Level7Layout.Island island) {
		Object[] last = LAST_ISLAND.get();
		if (island.equals(last[0])) {
			@SuppressWarnings("unchecked") var pieces = (List<Level7Layout.Placed>) last[1];
			return pieces;
		}
		var pieces = Level7Layout.islandPieces(seed, island);
		last[0] = island;
		last[1] = pieces;
		return pieces;
	}

	private static final ThreadLocal<Column[]> LAST_COLUMN = ThreadLocal.withInitial(() -> new Column[1]);

	private static Column column(long seed, int x, int z) {
		Column[] last = LAST_COLUMN.get();
		Column c = last[0];
		if (c != null && c.seed == seed && c.x == x && c.z == z) return c;
		int rx = Level7Layout.regionCoord(x), rz = Level7Layout.regionCoord(z);
		boolean start = rx == 0 && rz == 0;
		var island = Level7Layout.island(seed, rx, rz);
		c = new Column(seed, x, z, Level7Layout.seabedY(seed, x, z), start ? Integer.MIN_VALUE : Level7Layout.ringFloor(x, z),
				start ? null : Level7Layout.exitSite(seed, rx, rz), !start && Level7Shipwreck.isShipwreckRegion(seed, rx, rz),
				start ? List.of() : Level7Layout.abyssBones(seed, rx, rz), Level7Layout.islandTop(seed, x, z), Level7Layout.ledgeTop(seed, x, z),
				!start && Level7Layout.gravityZone(seed, rx, rz) != null, island, island == null ? List.of() : islandPieces(seed, island));
		last[0] = c;
		return c;
	}

	static BlockState blockAt(Palette m, long seed, int x, int y, int z) {
		if (y <= Level7Layout.MIN_Y) return BEDROCK;
		int lx = Level7Layout.localCoord(x);
		int lz = Level7Layout.localCoord(z);
		boolean start = Level7Layout.isStartRegion(x, z);
		Column col = column(seed, x, z);
		int seabed = col.seabed;

		if (start && lx == Level7Layout.LADDER_X && lz == Level7Layout.LADDER_Z && y > seabed && y <= Level7Layout.SLAB_Y) {
			// B07 rope ladder hanging from the threshold down to the shelf.
			return m.ladder().setValue(BlockStateProperties.WATERLOGGED, y <= Level7Layout.SEA_TOP);
		}
		if (start && lx == Level7Layout.CABIN_LADDER_X && lz == Level7Layout.CABIN_LADDER_Z
				&& y >= Level7Layout.CABIN_SKIRT_Y && y <= Level7Layout.CABIN_ROOF_Y) {
			// rope ladder up the cabin's west wall, so a swimmer can reach the roof hatch
			return m.ladder().setValue(LadderBlock.FACING, Direction.WEST).setValue(BlockStateProperties.WATERLOGGED, y <= Level7Layout.SEA_TOP);
		}
		if (start && Level7Layout.inCabin(lx, lz) && y >= Level7Layout.CABIN_SKIRT_Y && y <= Level7Layout.CABIN_ROOF_Y + 1) {
			return cabin(m, lx, y, lz);
		}
		if (start && lx == Level7Layout.CHAMBER_MIN_X && lz == Level7Layout.HOUSE_CENTER
				&& (y == Level7Layout.CAVE_WATERLINE + 1 || y == Level7Layout.CAVE_WATERLINE + 2)) {
			// B15 the crack in the dry chamber's far wall that goes on to Level 8
			return m.pieces().at(Level7Layout.Piece.L8_CREVICE, Direction.EAST, y - Level7Layout.CAVE_WATERLINE - 1);
		}
		if (start && Level7Layout.inLevel8Cave(lx, y, lz)) return cave(seed, x, y, z, lx, lz);
		if (!start) {
			int ringTop = col.ringTop;
			if (ringTop != Integer.MIN_VALUE) {
				BlockState r = ring(m, seed, x, y, z, lx, lz, ringTop, seabed);
				if (r != null) return r;
			}
			var site = col.site;
			if (site != null) {
				BlockState o = exitObject(m, seed, site, x, y, z, lx, lz, seabed);
				if (o != null) return o;
			}
			if (col.wreck) {
				BlockState s = ship(m, seed, x, y, z, lx, lz, seabed);
				if (s != null) return s;
			}
		}
		if (!start && y < Level7Layout.TWILIGHT_MIN_Y) {
			// B14 eroded bones half-sunk in the abyss floor
			BlockState bone = piece(m, col.bones, lx, y, lz, true);
			if (bone != null) return bone;
		}
		if (y > Level7Layout.SEA_TOP) {
			Direction pull = Level7Layout.gravityPull(seed, x, y, z);
			if (pull != null) return m.pieces().at(Level7Layout.Piece.GRAVITY_WATER, pull, 0);
			BlockState boat = gravityBoat(m, seed, x, y, z, lx, lz);
			if (boat != null) return boat;
		} else if (col.gravity && y > seabed && Level7Layout.inSeam(seed, x, y, z)) {
			// the seam: one sheet of overlapping glowing triangles hanging in the water
			return Level7Layout.onSeamSheet(seed, x, y, z) ? m.pieces().at(Level7Layout.Piece.GLITCH_SHARD, Direction.NORTH, 0, true) : WATER;
		}
		int islandTop = col.islandTop;
		if (col.island != null && y > seabed) {
			BlockState built = Level7Islands.block(m, col.island, x, y, z, lx, lz, islandTop, col.islandPieces);
			if (built != null) return built;
		}
		if (islandTop != Integer.MIN_VALUE && y > seabed && y <= islandTop) {
			// wet tide rock in the splash band, scorched basalt above and below
			return y >= Level7Layout.SEA_TOP - 1 && y <= Level7Layout.SEA_TOP + 2 ? m.tideRock() : m.basalt();
		}
		int ledge = col.ledge;
		if (ledge > seabed && y > seabed) {
			// B13 bone ledge: tar-skinned basalt spur, bones and scrap on its flat top, fragments lying and drifting
			if (y <= ledge) return y > ledge - 2 ? m.tarRock() : m.basalt();
			BlockState bones = onLedge(m, seed, x, y, z, lx, lz, ledge);
			if (bones != null) return bones;
		}
		if (y > seabed && y <= Level7Layout.SEA_TOP) {
			BlockState drift = drift(m, seed, x, y, z, lx, lz);
			if (drift != null) return drift;
			// loose boulders on the shelf, never in the ladder's column or under the house
			if (start && y == seabed + 1 && seabed > Level7Layout.DAYLIGHT_MIN_Y && Math.floorMod(columnHash(seed ^ 0xB01DL, x, z), 37) == 0
					&& !(lx == Level7Layout.LADDER_X && lz == Level7Layout.LADDER_Z)) {
				return m.basalt();
			}
		}
		if (y == seabed + 1 && seabed < Level7Layout.TWILIGHT_MIN_Y && carpetScrap(seed, x + 2, z - 1)
				&& Math.floorMod(columnHash(seed ^ 0xF1BEL, x, z), 3) == 0) {
			// B14 green carpet fibres drifted together round the scraps
			return m.pieces().at(Level7Layout.Piece.CARPET_FIBER, Direction.NORTH, 0, true);
		}
		if (y > seabed) {
			if (y <= Level7Layout.SEA_TOP) return lightShaft(seed, x, y, z, start, lx, lz) ? m.shaft() : WATER;
			return start ? aboveSea(m, seed, x, y, z, lx, lz) : AIR;
		}
		if (start) {
			BlockState rim = caveRim(m, seed, x, y, z, lx, lz);
			if (rim != null) return rim;
		}
		// The start seamount is scorched basalt with a wet tide-rock skin on the shelf; the deep floor is tar rock,
		// with rotten carpet scraps in patches below the twilight band (Wikidot: the seabed may be carpeted).
		if (start && seabed > Level7Layout.DAYLIGHT_MIN_Y) {
			if (y != seabed) return band(x, y, z) < 2 ? m.tarRock() : m.basalt();
			// B12 shelf litter: tar spots and carpet torn off somewhere above, washed down here
			long h = columnHash(seed ^ 0x5E1FL, x, z);
			if (Math.floorMod(h, 13) == 0) return m.tarRock();
			if (Math.floorMod(h, 19) == 0) return m.carpetScrap();
			return m.tideRock();
		}
		if (y == seabed && y < Level7Layout.MIDNIGHT_MIN_Y && !start && Math.floorMod(columnHash(seed ^ 0xB0BBL, x, z), 120) == 0) {
			return m.pieces().at(Level7Layout.Piece.BUBBLE_VENT, Direction.NORTH, 0); // B14 bubbling seam
		}
		if (y == seabed && y < Level7Layout.TWILIGHT_MIN_Y && carpetScrap(seed, x, z)) return m.carpetScrap();
		if (y > seabed - 4) return m.tarRock();
		// B14 layers: tar streaks through the seamount's basalt; rock bands through the abyss tar heaps
		if (start) return band(x, y, z) < 2 ? m.tarRock() : m.basalt();
		return band(x, y, z) == 0 ? m.basalt() : m.tarRock();
	}

	/**
	 * B05 light shafts where the sea is open to the sky: under the porch hole and in a broken ring around the house's footprint
	 * (the ship's dome adds its own in B22).
	 */
	static boolean lightShaft(long seed, int x, int y, int z, boolean start, int lx, int lz) {
		int depth = Level7Layout.SEA_TOP - y;
		if (depth < 1) return false; // the top water block stays, or the shaft shows as a cube in the surface
		if (start) {
			if (Level7Layout.islandTop(seed, x, z) != Integer.MIN_VALUE) return false;
			if (Level7Layout.inPorchHole(lx, lz)) return depth < 12;
			if (depth >= 8 || Level7Layout.underHouse(x, z)) return false;
			boolean rim = Level7Layout.underHouse(x + 1, z) || Level7Layout.underHouse(x - 1, z)
					|| Level7Layout.underHouse(x, z + 1) || Level7Layout.underHouse(x, z - 1);
			return rim && Math.floorMod(columnHash(seed, x, z), 3) == 0;
		}
		return false; // the lone open-sea columns read as stray lines from above (user, 2026-12-07)
	}

	static long columnHash(long seed, int x, int z) {
		long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		return h ^ (h >>> 29);
	}

	/** Small patches (a few blocks across), about one column in eight. */
	static boolean carpetScrap(long seed, int x, int z) {
		double p = ((seed >>> 32) & 0xFFFFL) / 65535.0 * Math.PI * 2.0;
		return Math.sin(x * 0.37 + p) + Math.cos(z * 0.41 - p) + Math.sin((x - z) * 0.23) > 1.75;
	}

	private static BlockState aboveSea(Palette m, long seed, int x, int y, int z, int lx, int lz) {
		int ax = Math.abs(lx - Level7Layout.HOUSE_CENTER), az = Math.abs(lz - Level7Layout.HOUSE_CENTER);
		boolean inHouse = ax <= 4 && az <= 4;
		boolean ring = inHouse && (ax == 4 || az == 4);
		if (y > Level7Layout.HOUSE_ROOF_Y || (y == Level7Layout.HOUSE_ROOF_Y && !inHouse)) return roof(m, lz, ax, az, y);
		if (!inHouse || y < Level7Layout.SLAB_Y) return AIR;
		// floor and ceiling: a board sill and wall top round the edge, so the shell reads as one house, not a box on a mat
		if (y == Level7Layout.SLAB_Y) return ring ? m.pieces().at(Level7Layout.Piece.HOUSE_TRIM, Direction.NORTH, 0)
				: puddle(lx, lz) ? m.puddle() : m.carpet();
		if (y == Level7Layout.HOUSE_ROOF_Y) return ring ? m.wall() : lz == Level7Layout.HOUSE_CENTER ? m.beam() : m.roof();
		BlockState furniture = piece(m, Level7Layout.HOUSE_PIECES, lx, y, lz, false);
		if (furniture != null) return furniture;
		if (!ring) return AIR;
		if (lx == Level7Layout.DOOR_X && lz == Level7Layout.DOOR_Z && y <= Level7Layout.SLAB_Y + 2) {
			return m.pieces().at(Level7Layout.Piece.HOUSE_DOOR, Direction.NORTH, y - Level7Layout.SLAB_Y - 1);
		}
		return Level7Layout.houseWindow(lx, y, lz) ? m.pieces().at(Level7Layout.Piece.HOUSE_WINDOW, Direction.NORTH, 0) : m.wall();
	}

	/** Gable roof, ridge along x: shingle stairs one block lower per block out from the ridge, eaves overhanging by one. */
	private static BlockState roof(Palette m, int lz, int ax, int az, int y) {
		if (ax > 5 || az > 5) return AIR;
		int roofY = Level7Layout.HOUSE_RIDGE_Y - az;
		if (y == roofY) {
			if (az == 0) return m.pieces().at(Level7Layout.Piece.HOUSE_SHINGLES, Direction.NORTH, 0);
			return m.pieces().at(Level7Layout.Piece.HOUSE_SHINGLE_STAIR, lz > Level7Layout.HOUSE_CENTER ? Direction.NORTH : Direction.SOUTH, 0);
		}
		// the gable ends under the slopes, boarded
		return y < roofY && ax == 4 ? m.pieces().at(Level7Layout.Piece.HOUSE_TRIM, Direction.NORTH, 0) : AIR;
	}

	private static @Nullable BlockState drift(Palette m, long seed, int x, int y, int z, int lx, int lz) {
		if (y < 110) return null;
		var wreck = Level7Layout.driftWreckage(seed, Level7Layout.regionCoord(x), Level7Layout.regionCoord(z));
		return wreck == null ? null : piece(m, wreck, lx, y, lz, true);
	}

	/** B15 the Level 9 ring: raised floor, pillars, pipes, platform and door, and 小小's nest litter. */
	private static @Nullable BlockState ring(Palette m, long seed, int x, int y, int z, int lx, int lz, int top, int seabed) {
		if (y <= seabed) return null;
		if (y <= top) return y > top - 2 ? m.tarRock() : m.basalt();
		if (top != Level7Layout.RING_FLOOR) return null;
		int dx = lx - Level7Layout.RING_X, dz = lz - Level7Layout.RING_Z;
		double d = Math.hypot(dx, dz);
		if (dx == 0 && dz == 0 && (y == top + 3 || y == top + 4)) {
			return m.pieces().at(Level7Layout.Piece.RING_DOOR, Direction.EAST, y - top - 3, true);
		}
		if (d <= 3.2 && y <= top + 2) return m.slab();
		double angle = Math.atan2(dz, dx);
		double sector = Math.abs(angle - Math.round(angle / (Math.PI / 4)) * (Math.PI / 4));
		boolean pillar = Math.abs(d - 11) < 0.8 && sector * d < 0.8;
		if (pillar && y <= top + 10) return y % 4 == 0 ? m.tideRock() : m.basalt();
		boolean pipeRing = Math.abs(d - 11) < 0.55 && (y == top + 8 || y == top + 3);
		boolean spoke = y == top + 1 && d > 3.2 && d < 11 && (dx == 0 || dz == 0);
		if (pipeRing || spoke) return m.pieces().at(Level7Layout.Piece.HULL_PLATE, Direction.NORTH, 0);
		if (y == top + 7 && Math.abs(d - 11) < 0.55 && Math.floorMod(columnHash(seed ^ 0x51C1L, x, z), 4) == 0) {
			return m.pieces().at(Level7Layout.Piece.CARPET_FIBER, Direction.NORTH, 0, true); // dried skins hung over the pipe
		}
		if (y == top + 1 && d < 11) {
			long h = columnHash(seed ^ 0x9E57L, x, z);
			if (Math.floorMod(h, 6) == 0) return m.pieces().at(Level7Layout.Piece.BONE_FRAGMENTS, Direction.NORTH, 0, true);
			if (Math.floorMod(h, 9) == 1) return m.tarRock();
		}
		return null;
	}

	/** B15 the far-sea exit objects (3 variants each); null where the object leaves the sea as it is. */
	private static @Nullable BlockState exitObject(Palette m, long seed, Level7Layout.ExitSite site, int x, int y, int z, int lx, int lz, int seabed) {
		int dx = lx - site.x(), dz = lz - site.z(), by = site.y();
		int v = site.variant();
		switch (site.kind()) {
			case NOT_AN_EXIT_DOOR -> {
				if (dx == 0 && dz == 0 && (y == by || y == by + 1)) return m.pieces().at(Level7Layout.Piece.NOT_AN_EXIT_DOOR, Direction.SOUTH, y - by, true);
				if (v == 1) {
					// Variant 1: broken concrete wall frame, wet carpet threshold, and a dying green lamp
					if (y == by - 1 && Math.abs(dx) <= 2 && Math.abs(dz) <= 1) return m.carpet();
					if (dz == 0 && Math.abs(dx) <= 2 && y >= by && y <= by + 3) {
						if (dx == 2 && y == by + 3) return null; // chipped top corner
						return m.wall();
					}
					if (dx == -1 && dz == 1 && y == by + 2) {
						return m.pieces().at(Level7Layout.Piece.EMERGENCY_LIGHT, Direction.SOUTH, Level7LampBlock.Mode.DYING.ordinal() << 1, true);
					}
				} else if (v == 2) {
					// Variant 2: suspended foyer beams with a bookcase and floating chair
					if (y == by - 1 && Math.abs(dx) <= 3 && Math.abs(dz) <= 2) return m.slab();
					if (y == by + 3 && Math.abs(dx) <= 3 && (dz == -1 || dz == 1)) return m.beam();
					if (dz == 0 && (dx == -1 || dx == 1) && y >= by && y <= by + 2) return m.beam();
					if (dz == 0 && dx == 0 && y == by + 2) return m.beam();
					if (Math.abs(dx) <= 3 && Math.abs(dz) <= 2 && y >= by && y <= by + 2) {
						var props = java.util.List.of(
								new Level7Layout.Placed(Level7Layout.Piece.HOUSE_BOOKCASE, site.x() - 3, by, site.z() - 1, Direction.EAST),
								new Level7Layout.Placed(Level7Layout.Piece.BURIED_CHAIR, site.x() + 2, by, site.z() + 1, Direction.WEST));
						BlockState p = piece(m, props, lx, y, lz, true);
						if (p != null) return p;
					}
				}
			}
			case RUSTED_CAR -> {
				if (Math.abs(dx) < 4 && Math.abs(dz) < 4 && y >= by && y <= by + 1) {
					BlockState car = piece(m, java.util.List.of(new Level7Layout.Placed(Level7Layout.Piece.RUSTED_CAR, site.x() - 1, by, site.z(),
							Direction.NORTH)), lx, y, lz, true);
					if (car != null) return car;
				}
				if (v == 1) {
					// Variant 1: snapped concrete overpass slab with a bent steel post and electrical box
					if (y == by - 1 && Math.abs(dx) <= 4 && Math.abs(dz) <= 2) return m.slab();
					if (dx == 4 && dz == -2 && y >= by && y <= by + 3) return m.pieces().at(Level7Layout.Piece.HULL_PLATE, Direction.NORTH, 0);
					if (dx == -3 && dz == 2 && y == by) return m.pieces().at(Level7Layout.Piece.ELECTRICAL_BOX, Direction.SOUTH, 0, true);
				} else if (v == 2) {
					// Variant 2: crash debris pile on a tar-rock bed with I-beam, scrap, and a sunken crate
					if (y == by - 1 && Math.abs(dx) <= 4 && Math.abs(dz) <= 3 && Math.abs(dx) + Math.abs(dz) <= 5) return m.tarRock();
					if (Math.abs(dx) <= 5 && Math.abs(dz) <= 4 && y == by) {
						var props = java.util.List.of(
								new Level7Layout.Placed(Level7Layout.Piece.TWISTED_I_BEAM, site.x() - 3, by, site.z() + 2, Direction.NORTH),
								new Level7Layout.Placed(Level7Layout.Piece.SCRAP_PILE, site.x() + 3, by, site.z() - 1, Direction.WEST),
								new Level7Layout.Placed(Level7Layout.Piece.SHIP_CRATE, site.x() + 2, by, site.z() + 2, Direction.SOUTH));
						BlockState p = piece(m, props, lx, y, lz, true);
						if (p != null) return p;
					}
				}
			}
			case HOSPITAL -> {
				return hospital(m, dx, y - by, dz, v);
			}
			case MODERN_HOUSE -> {
				return modernHouse(m, dx, y, dz, lx, lz, site);
			}
			case PINK_ARCH -> {
				BlockState archStone = m.pieces().at(Level7Layout.Piece.PINK_ARCH_STONE, Direction.NORTH, 0);
				if (v == 1) {
					// Variant 1: twin crossed pink arches forming a four-way pavilion over the sea
					if (Math.abs(dx) > 6 || Math.abs(dz) > 6) return null;
					boolean onX = Math.abs(dz) <= 1;
					boolean onZ = Math.abs(dx) <= 1;
					if (!onX && !onZ) return null;
					double r = Math.hypot(onX ? dx : dz, y - Level7Layout.SURFACE_Y);
					if (y == Level7Layout.SEA_TOP - 2 && r >= 4 && r <= 6.5) return m.slab();
					BlockState ring = archRing(m, onX ? dx : dz, y, 4, 6.2, !onX, archStone);
					if (ring != null) return ring;
					if (dx == 0 && dz == 0 && y >= Level7Layout.SURFACE_Y && r < 4) return m.pieces().at(Level7Layout.Piece.ARCH_GATE, Direction.NORTH, 0);
					if ((dz == 0 || dx == 0) && y >= Level7Layout.SURFACE_Y && Math.hypot(dx, dz) < 3.5 && y < Level7Layout.SURFACE_Y + 3) {
						return m.pieces().at(Level7Layout.Piece.ARCH_GATE, Direction.NORTH, 0);
					}
					return null;
				}
				if (v == 2) {
					// Variant 2: triple colonnade of pink arches spaced along z
					if (Math.abs(dx) > 6 || Math.abs(dz) > 5) return null;
					boolean main = Math.abs(dz) <= 1;
					boolean flank = Math.abs(dz) == 4 || Math.abs(dz) == 5;
					if (!main && !flank) return null;
					double r = Math.hypot(dx, y - Level7Layout.SURFACE_Y);
					double inner = main ? 4.0 : 3.2, outer = main ? 6.2 : 5.2;
					if (y == Level7Layout.SEA_TOP - 2 && r >= inner && r <= outer + 0.3) return m.slab();
					BlockState ring = archRing(m, dx, y, inner, outer, false, archStone);
					if (ring != null) return ring;
					if (dz == 0 && y >= Level7Layout.SURFACE_Y && r < 4) return m.pieces().at(Level7Layout.Piece.ARCH_GATE, Direction.NORTH, 0);
					return null;
				}
				if (Math.abs(dz) > 1 || Math.abs(dx) > 6) return null;
				double r = Math.hypot(dx, y - Level7Layout.SURFACE_Y);
				if (y == Level7Layout.SEA_TOP - 2 && r >= 4 && r <= 6.5) return m.slab();
				BlockState ring = archRing(m, dx, y, 4, 6.2, false, archStone);
				if (ring != null) return ring;
				if (dz == 0 && y >= Level7Layout.SURFACE_Y && r < 4) return m.pieces().at(Level7Layout.Piece.ARCH_GATE, Direction.NORTH, 0);
			}
			case ORANGE_FOG -> {
				double d = Math.hypot(dx, dz);
				// Keep the south buoy at (0, +26) in all variants so Level7Exits's sign stays anchored
				if (v == 2) {
					// Variant 2: square quarantine perimeter of 12 buoys + rusted hull pylons sticking out of the haze
					boolean perimeter = (Math.abs(dx) == 26 && (dz == -26 || dz == 0 || dz == 26))
							|| (Math.abs(dz) == 26 && (dx == -13 || dx == 0 || dx == 13));
					if (perimeter && (y == Level7Layout.SEA_TOP || y == Level7Layout.SURFACE_Y)) {
						return m.pieces().at(Level7Layout.Piece.WARNING_BUOY, Direction.NORTH, y - Level7Layout.SEA_TOP, y <= Level7Layout.SEA_TOP);
					}
					if ((Math.abs(dx) == 10 && Math.abs(dz) == 10) && y >= Level7Layout.SEA_TOP - 1 && y <= Level7Layout.SURFACE_Y + 3) {
						return m.pieces().at(Level7Layout.Piece.HULL_PLATE, Direction.NORTH, 0);
					}
				} else {
					for (int k = 0; k < 8; k++) {
						double a = k * Math.PI / 4;
						int bx = (int) Math.round(Math.cos(a) * 26), bz = (int) Math.round(Math.sin(a) * 26);
						if (dx == bx && dz == bz && (y == Level7Layout.SEA_TOP || y == Level7Layout.SURFACE_Y)) {
							return m.pieces().at(Level7Layout.Piece.WARNING_BUOY, Direction.NORTH, y - Level7Layout.SEA_TOP, y <= Level7Layout.SEA_TOP);
						}
					}
					if (v == 1) {
						// Variant 1: inner ring of 4 buoys + two adrift skiffs at the fog's rim
						if (((Math.abs(dx) == 12 && dz == 0) || (dx == 0 && Math.abs(dz) == 12))
								&& (y == Level7Layout.SEA_TOP || y == Level7Layout.SURFACE_Y)) {
							return m.pieces().at(Level7Layout.Piece.WARNING_BUOY, Direction.NORTH, y - Level7Layout.SEA_TOP, y <= Level7Layout.SEA_TOP);
						}
						if (y == Level7Layout.SEA_TOP && Math.abs(dx) <= 25 && Math.abs(dz) <= 25) {
							var skiffs = java.util.List.of(
									new Level7Layout.Placed(Level7Layout.Piece.BROKEN_SKIFF, site.x() + 18, Level7Layout.SEA_TOP, site.z() + 14, Direction.NORTH),
									new Level7Layout.Placed(Level7Layout.Piece.BROKEN_SKIFF, site.x() - 20, Level7Layout.SEA_TOP, site.z() - 12, Direction.EAST));
							BlockState skiff = piece(m, skiffs, lx, y, lz, true);
							if (skiff != null) return skiff;
						}
					}
				}
				int fogTop = v == 1 ? Level7Layout.SURFACE_Y + 5 : Level7Layout.SURFACE_Y + 3;
				if (y < Level7Layout.SURFACE_Y || y > fogTop || d > 24) return null;
				if (d <= 3) return m.pieces().at(Level7Layout.Piece.FOG_CORE, Direction.NORTH, 0);
				if (Math.floorMod(columnHash(seed ^ 0x0F06L ^ y * 31L, x, z), v == 1 ? 3 : 5) == 0) {
					return m.pieces().at(Level7Layout.Piece.ORANGE_HAZE, Direction.NORTH, 0);
				}
			}
			case FALSE_FLOOR -> {
				if (v == 1) {
					// Variant 1: circular false floor with 4-way carpet arrows and corner bubble vents
					if (y != seabed) return null;
					double r = Math.hypot(dx, dz);
					if (Math.abs(dx) == 6 && Math.abs(dz) == 6) return m.pieces().at(Level7Layout.Piece.BUBBLE_VENT, Direction.NORTH, 0);
					if (r <= 13.0) return m.pieces().at(Level7Layout.Piece.FALSE_FLOOR, Direction.NORTH, 0);
					boolean arrowW = (dz == 0 && dx >= -19 && dx <= -14) || (dx == -15 && Math.abs(dz) == 1) || (dx == -16 && Math.abs(dz) == 2);
					boolean arrowE = (dz == 0 && dx >= 14 && dx <= 19) || (dx == 15 && Math.abs(dz) == 1) || (dx == 16 && Math.abs(dz) == 2);
					boolean arrowN = (dx == 0 && dz >= -19 && dz <= -14) || (dz == -15 && Math.abs(dx) == 1) || (dz == -16 && Math.abs(dx) == 2);
					boolean arrowS = (dx == 0 && dz >= 14 && dz <= 19) || (dz == 15 && Math.abs(dx) == 1) || (dz == 16 && Math.abs(dx) == 2);
					if (arrowW || arrowE || arrowN || arrowS) return m.carpetScrap();
					return null;
				}
				if (v == 2) {
					// Variant 2: elongated rift false floor lined with vents and east/west carpet markers
					if (y == seabed + 1 && (Math.abs(dx) == 15 && Math.abs(dz) <= 6 && dz % 3 == 0)) {
						return m.pieces().at(Level7Layout.Piece.CARPET_FIBER, Direction.NORTH, 0);
					}
					if (y != seabed) return null;
					if (Math.abs(dx) <= 15 && Math.abs(dz) <= 8) {
						if (Math.abs(dx) == 14 && Math.abs(dz) == 7) return m.pieces().at(Level7Layout.Piece.BUBBLE_VENT, Direction.NORTH, 0);
						return m.pieces().at(Level7Layout.Piece.FALSE_FLOOR, Direction.NORTH, 0);
					}
					boolean arrowW = (dz == 0 && dx >= -22 && dx <= -17) || (dx == -18 && Math.abs(dz) == 1);
					boolean arrowE = (dz == 0 && dx >= 17 && dx <= 22) || (dx == 18 && Math.abs(dz) == 1);
					if (arrowW || arrowE) return m.carpetScrap();
					return null;
				}
				if (y != seabed) return null;
				if (Math.abs(dx) <= 12 && Math.abs(dz) <= 12) return m.pieces().at(Level7Layout.Piece.FALSE_FLOOR, Direction.NORTH, 0);
				// carpet scraps laid in an arrow pointing at it from the west
				boolean shaft = dz == 0 && dx >= -19 && dx <= -14;
				boolean head = dx == -15 && Math.abs(dz) == 1 || dx == -16 && Math.abs(dz) == 2;
				if (shaft || head) return m.carpetScrap();
			}
		}
		return null;
	}

	// B22 the Sunken Colossus (Level7Shipwreck)

	private static final BlockState CHAIN = Blocks.IRON_CHAIN.defaultBlockState();

	private static BlockState wet(BlockState state, boolean water) {
		return state.hasProperty(BlockStateProperties.WATERLOGGED) ? state.setValue(BlockStateProperties.WATERLOGGED, water) : state;
	}

	/** The wreck's cell at (lx, y, lz) of its region, or null where it has nothing. */
	private static @Nullable BlockState ship(Palette m, long seed, int x, int y, int z, int lx, int lz, int seabed) {
		int rx = Math.floorDiv(x - lx, Level7Layout.REGION_SIZE), rz = Math.floorDiv(z - lz, Level7Layout.REGION_SIZE);
		var room = Level7Shipwreck.room(lx, y, lz);
		if (room != null) {
			boolean water = y <= room.waterline() && y <= Level7Layout.SEA_TOP;
			BlockState p = piece(m, Level7Shipwreck.ROOM_PIECES, lx, y, lz, water);
			if (p == null && room.scene().equals("l7_ship_07")) p = piece(m, Level7Shipwreck.ENGINE_PIPES, lx, y, lz, water);
			if (p == null) p = roomMarks(m, seed, rx, rz, lx, y, lz, water);
			return p != null ? p : shipRoom(m, room, seed, x, y, z, lx, lz, water);
		}
		int slot = Level7Shipwreck.slotAt(lx, y, lz);
		if (slot >= 0) {
			var kind = Level7Shipwreck.cabinKind(seed, rx, rz, slot);
			if (kind != Level7Shipwreck.CabinKind.NONE) return cabin(m, seed, rx, rz, slot, kind, lx, y, lz);
		}
		if (Level7Shipwreck.ZONES.get(8).contains(lx, y, lz)) {
			BlockState p = piece(m, Level7Shipwreck.GASH_PIECES, lx, y, lz, y <= Level7Layout.SEA_TOP);
			if (p != null) return p;
		}
		Boolean deck = Level7Shipwreck.onDeck(lx, y, lz);
		if (deck != null) return deck ? hull(m) : y <= Level7Layout.SEA_TOP ? WATER : AIR;
		BlockState prop = propeller(m, seed, x, y, z, lx, lz);
		if (prop != null) return prop;
		BlockState anchor = anchor(m, y - seabed, lz - Level7Shipwreck.ANCHOR_Z, lx - Level7Shipwreck.ANCHOR_X); // arms run along x
		if (anchor != null) return anchor;
		if (lx == Level7Shipwreck.ANCHOR_X && lz == Level7Shipwreck.ANCHOR_Z && y > seabed + 11 && y <= Level7Shipwreck.ANCHOR_TOP) {
			return wet(CHAIN, y <= Level7Layout.SEA_TOP);
		}
		if (y < 30 && lx >= 96 && lx <= 118) {
			BlockState bone = piece(m, Level7Shipwreck.crypt(seed, x - lx, z - lz), lx, y, lz, true);
			if (bone != null) return bone;
		}
		return switch (Level7Shipwreck.part(lx, y, lz)) {
			case SHELL -> hull(m);
			case INSIDE -> {
				if (Level7Shipwreck.walkway(lx, y, lz)) yield m.pieces().at(Level7Layout.Piece.HULL_GRATE, Direction.NORTH, 0);
				BlockState debris = hullDebris(m, seed, x, y, z, lx, lz);
				yield debris != null ? debris : y <= Level7Layout.SEA_TOP ? WATER : AIR;
			}
			case OUTSIDE -> Level7Shipwreck.platform(lx, y, lz) ? m.pieces().at(Level7Layout.Piece.HULL_GRATE, Direction.NORTH, 0) : null;
		};
	}

	private static BlockState hull(Palette m) {
		return m.pieces().at(Level7Layout.Piece.HULL_PLATE, Direction.NORTH, 0);
	}

	/**
	 * One cell of a pink arch ring (radius {@code inner..outer} about the sea surface, {@code a} across the arch, along z
	 * when {@code alongZ}): stone, or where the ring's edge steps, a stair that rounds it off (upright on the outer curve
	 * rising toward the crown, upside down on the inner curve); null outside the ring.
	 */
	static @Nullable BlockState archRing(Palette m, int a, int y, double inner, double outer, boolean alongZ, BlockState stone) {
		if (y < Level7Layout.SEA_TOP - 1 || !inRing(a, y, inner, outer)) return null;
		if (a == 0) return stone;
		int in = -Integer.signum(a); // one step toward the crown
		Direction toCrown = alongZ ? (in > 0 ? Direction.SOUTH : Direction.NORTH) : (in > 0 ? Direction.EAST : Direction.WEST);
		if (!inRing(a, y + 1, inner, outer) && inRing(a + in, y, inner, outer) && !inRing(a - in, y + 1, inner, outer)) {
			return m.pieces().at(Level7Layout.Piece.PINK_ARCH_STAIR, toCrown, 0, false);
		}
		if (y > Level7Layout.SEA_TOP && !inRing(a, y - 1, inner, outer) && inRing(a - in, y, inner, outer) && Math.hypot(a, y - 1 - Level7Layout.SURFACE_Y) < inner) {
			return m.pieces().at(Level7Layout.Piece.PINK_ARCH_STAIR, toCrown.getOpposite(), 1, false);
		}
		return stone;
	}

	private static boolean inRing(int a, int y, double inner, double outer) {
		double r = Math.hypot(a, y - Level7Layout.SURFACE_Y);
		return y >= Level7Layout.SEA_TOP - 1 && r >= inner && r <= outer;
	}

	/** #10 the cast bronze propeller torn off the stern, standing on its edge: riveted hub nut and beveled 4-blade sweep. */
	private static @Nullable BlockState propeller(Palette m, long seed, int x, int y, int z, int lx, int lz) {
		int dz = lz - Level7Layout.HOUSE_CENTER;
		if (Math.abs(dz) > 2 || Math.abs(lx - Level7Shipwreck.PROP_X) > Level7Shipwreck.PROP_R) return null;
		int hubY = Math.max(Level7Shipwreck.PROP_Y, Level7Layout.seabedY(seed, x - lx + Level7Shipwreck.PROP_X, z) + Level7Shipwreck.PROP_R);
		double dx = lx - Level7Shipwreck.PROP_X, dy = y - hubY, r = Math.hypot(dx, dy);
		BlockState bronze = m.pieces().at(Level7Layout.Piece.VERDIGRIS_BRONZE, Direction.NORTH, 0);
		if (dx == 0 && dy == 0 && Math.abs(dz) == 2) {
			return m.pieces().at(Level7Layout.Piece.RIVET_WALL, Direction.NORTH, 0);
		}
		if (r <= 1.2 && Math.abs(dz) <= 2 || r <= 2.6 && Math.abs(dz) <= 1) return bronze;
		if (r > Level7Shipwreck.PROP_R + 0.5) return null;
		double a = Math.atan2(dy, dx);
		for (int k = 0; k < 4; k++) {
			double off = a - (0.4 + k * Math.PI / 2);
			double along = r * Math.cos(off), across = r * Math.sin(off);
			if (along <= 0) continue;
			// a broad rounded paddle: narrow at the root, widest two thirds out, closing to a round tip
			double t = Math.clamp((along - 1.5) / (Level7Shipwreck.PROP_R - 1.5), 0.0, 1.0);
			double halfW = 0.9 + 1.9 * Math.sin(Math.min(t * 1.35, 1.0) * Math.PI / 2) * Math.sqrt(Math.max(0.0, 1.0 - t * t));
			boolean thick = along <= 3.8 ? Math.abs(dz) <= 1 : dz == 0;
			if (!thick) continue;
			if (Math.abs(across) <= halfW && r <= Level7Shipwreck.PROP_R - 0.4) return bronze;
			// the rounded tip rim: stairs stepping down toward the blade's end
			if (dz == 0 && along > Level7Shipwreck.PROP_R - 2.5 && Math.abs(across) <= halfW + 0.7 && r <= Level7Shipwreck.PROP_R + 0.4) {
				Direction stairFacing = dx <= 0 ? Direction.EAST : Direction.WEST;
				return m.pieces().at(Level7Layout.Piece.BRONZE_STAIR, stairFacing, dy >= 0 ? 0 : 1, y <= Level7Layout.SEA_TOP);
			}
		}
		return null;
	}

	/**
	 * #01 the anchor standing on its crown under its chain, in dark riveted iron against the rust: a shank, arms that
	 * sweep up in one continuous curve to broad spade flukes, a stock across the top (at right angles to the arms) with
	 * knobbed ends, and the ring the chain runs through.
	 */
	static @Nullable BlockState anchor(Palette m, int up, int dx, int dz) {
		if (up < 1 || up > 11 || Math.abs(dx) > 4 || Math.abs(dz) > 6) return null;
		BlockState iron = m.pieces().at(Level7Layout.Piece.RIVET_WALL, Direction.NORTH, 0);
		double arc = Math.hypot(dz, up - 6.5);
		boolean shank = dx == 0 && dz == 0 && up <= 9;
		boolean arms = dx == 0 && up <= 5 && Math.abs(arc - 5.5) <= 0.75;
		boolean fluke = Math.abs(dz) >= 4 && Math.abs(dz) <= 6 && up >= 3 && up <= 6 && Math.abs(dx) <= (up == 4 || up == 5 ? 1 : 0)
				&& Math.abs(dz) + (6 - up) * 0.5 <= 6.5;
		boolean stock = up == 9 && dz == 0 && Math.abs(dx) <= 4;
		boolean knob = dz == 0 && Math.abs(dx) == 4 && (up == 8 || up == 10);
		boolean ring = dx == 0 && (up == 10 && Math.abs(dz) == 1 || up == 11 && dz == 0);
		return shank || arms || fluke || stock || knob || ring ? iron : null;
	}

	/** An emergency lamp: its colour and state ride in the piece's part (state << 1 | red). */
	private static BlockState lamp(Palette m, Direction facing, boolean red, int roll, boolean water) {
		var mode = roll < 7 ? Level7LampBlock.Mode.LIT : roll < 12 ? Level7LampBlock.Mode.FLICKER : roll < 16 ? Level7LampBlock.Mode.DYING
				: Level7LampBlock.Mode.BROKEN;
		return m.pieces().at(Level7Layout.Piece.EMERGENCY_LIGHT, facing, mode.ordinal() << 1 | (red ? 1 : 0), water);
	}

	/** The photo rooms' emergency lamps and pages, each wreck's own state and wording. */
	private static @Nullable BlockState roomMarks(Palette m, long seed, int rx, int rz, int lx, int y, int lz, boolean water) {
		for (int i = 0; i < Level7Shipwreck.ROOM_LAMPS.size(); i++) {
			var l = Level7Shipwreck.ROOM_LAMPS.get(i);
			if (l.x() == lx && l.y() == y && l.z() == lz) return lamp(m, l.facing(), l.red(), Level7Shipwreck.roll(seed, rx, rz, 100 + i, 20), water);
		}
		for (int i = 0; i < Level7Shipwreck.ROOM_PAGES.size(); i++) {
			var p = Level7Shipwreck.ROOM_PAGES.get(i);
			if (p.x() == lx && p.y() == y && p.z() == lz) {
				return m.pieces().at(Level7Layout.Piece.SHIP_LOG, Direction.from2DDataValue(Level7Shipwreck.roll(seed, rx, rz, 150 + i, 4)),
						p.first() + Level7Shipwreck.roll(seed, rx, rz, 200 + i, p.count()), water);
			}
		}
		return null;
	}

	/** A side cabin off the open hull (Level7Shipwreck.SLOTS): riveted walls, a door to the hull, its kind's things. */
	private static BlockState cabin(Palette m, long seed, int rx, int rz, int slot, Level7Shipwreck.CabinKind kind, int lx, int y, int lz) {
		var r = Level7Shipwreck.CABINS.get(slot);
		boolean water = y <= Level7Layout.SEA_TOP;
		BlockState fill = water ? WATER : AIR;
		BlockState p = piece(m, Level7Shipwreck.furnishing(slot, kind), lx, y, lz, water);
		if (p != null) return p;
		boolean high = Level7Shipwreck.doorHigh(slot);
		// back into the door-at-z=7 frame
		int fx = high ? lx - r.minX() : r.maxX() - lx, fy = y - r.minY(), fz = high ? lz - r.minZ() : r.maxZ() - lz;
		int[] lp = Level7Shipwreck.CABIN_LAMP, gp = Level7Shipwreck.CABIN_LOG;
		if (fx == lp[0] && fy == lp[1] && fz == lp[2]) {
			return lamp(m, high ? Direction.SOUTH : Direction.NORTH, Level7Shipwreck.roll(seed, rx, rz, 300 + slot, 5) < 2,
					Level7Shipwreck.roll(seed, rx, rz, 350 + slot, 20), water);
		}
		if (fx == gp[0] && fy == gp[1] && fz == gp[2] && (kind != Level7Shipwreck.CabinKind.COLLAPSED || Level7Shipwreck.roll(seed, rx, rz, 450 + slot, 2) == 0)) {
			return m.pieces().at(Level7Layout.Piece.SHIP_LOG, Direction.from2DDataValue(Level7Shipwreck.roll(seed, rx, rz, 500 + slot, 4)),
					12 + Level7Shipwreck.roll(seed, rx, rz, 400 + slot, 12), water);
		}
		boolean collapsed = kind == Level7Shipwreck.CabinKind.COLLAPSED;
		if (fy == Level7Shipwreck.CABIN_H - 1) {
			return collapsed && fx >= 3 && fx <= 6 && fz >= 2 && fz <= 4 ? fill : hull(m);  // the roof, stove in over a collapsed cabin
		}
		if (fz == 7 && fy >= 1 && fy <= 2 && (fx == 3 || fx == 4)) return fill;               // the door, to the open hull
		if (fx == 0 || fx == 7 || fz == 0 || fz == 7) return m.pieces().at(Level7Layout.Piece.RIVET_WALL, Direction.NORTH, 0);
		if (fy == 0) {
			if (kind == Level7Shipwreck.CabinKind.LOUNGE) return m.carpet();
			if (collapsed && (fx + fz) % 3 == 0) return m.tarRock();
			return m.pieces().at(Level7Layout.Piece.HULL_GRATE, Direction.NORTH, 0);
		}
		if (collapsed && fy == 1 && fx >= 4 && fz >= 2 && fz <= 3) return hull(m);              // what came down through the roof
		return fill;
	}

	/**
	 * The open hull between rooms and cabins, the same in no two wrecks: chains hanging from the deck side, and on the
	 * keel side whatever the flood dropped there. The bulkhead-door passage and the photo zones stay clear.
	 */
	private static @Nullable BlockState hullDebris(Palette m, long seed, int x, int y, int z, int lx, int lz) {
		double n = Level7Shipwreck.across(lx, y);
		if (Math.abs(lz - Level7Shipwreck.CZ) <= 2 && n >= -10 && n <= -4) return null;
		if (Level7Shipwreck.zone(lx, y, lz) != null) return null;
		boolean water = y <= Level7Layout.SEA_TOP;
		if (n > 7 && Math.floorMod(columnHash(seed ^ 0xC4A1L, x, z), 47) == 0) return wet(CHAIN, water);
		if (n < -6 && Level7Shipwreck.part(lx, y - 1, lz) == Level7Shipwreck.Part.SHELL) {
			int h = (int) Math.floorMod(columnHash(seed ^ 0xDEB7L, x, z) + y * 0x9E37L, 97L);
			var piece = switch (h) {
				case 0, 1 -> Level7Layout.Piece.CARPET_FIBER;
				case 2 -> Level7Layout.Piece.BURIED_CHAIR;
				case 3 -> Level7Layout.Piece.ELECTRICAL_BOX;
				case 4 -> Level7Layout.Piece.SHIP_CRATE;
				case 5 -> Level7Layout.Piece.SHIP_PIPE;
				default -> null;
			};
			if (piece != null) return m.pieces().at(piece, Direction.from2DDataValue(h), 0, water);
		}
		return null;
	}

	/** A room of the wreck: riveted walls, grated or carpeted floor, its own furnishing; water up to its waterline. */
	private static BlockState shipRoom(Palette m, Level7Shipwreck.Room r, long seed, int x, int y, int z, int lx, int lz, boolean water) {
		BlockState fill = water ? WATER : AIR;
		String id = r.scene();
		int cx = (r.minX() + r.maxX()) / 2, cz = (r.minZ() + r.maxZ()) / 2;
		BlockState grate = m.pieces().at(Level7Layout.Piece.HULL_GRATE, Direction.NORTH, 0);
		BlockState rivet = m.pieces().at(Level7Layout.Piece.RIVET_WALL, Direction.NORTH, 0);
		if (y == r.minY()) {
			if (r.hatch() && Math.abs(lx - (r.minX() + 3)) <= 1 && Math.abs(lz - cz) <= 1) return WATER; // the way in, from below
			if (r.wall(lx, y + 1, lz) && (lx == r.minX() || lx == r.maxX() || lz == r.minZ() || lz == r.maxZ())) return rivet;
			if (id.equals("l7_ship_11")) return Math.floorMod(columnHash(seed ^ 0xCA97L, x, z), 7) == 0 ? m.tarRock() : m.carpet();
			return id.equals("l7_ship_04") ? m.carpet() : grate;
		}
		if (y == r.maxY()) {
			int dome = id.equals("l7_ship_04") ? 3 : id.equals("l7_ship_06") ? 2 : -1;
			if (dome > 0 && Math.hypot(lx - cx, lz - cz) <= dome + 0.5) return m.pieces().at(Level7Layout.Piece.SHIP_GLASS, Direction.NORTH, 0);
			return hull(m);
		}
		boolean xWall = lx == r.minX() || lx == r.maxX(), zWall = lz == r.minZ() || lz == r.maxZ();
		if (xWall || zWall) {
			int up = y - r.minY();
			if (!r.hatch() && xWall && Math.abs(lz - cz) <= 1 && up <= 2) return fill;              // doors fore and aft
			if (id.equals("l7_ship_03")) {
				if (lz == r.maxZ() && Math.abs(lx - Level7Shipwreck.BOARD_DOOR_X) <= 1 && up <= 2) return fill;  // to the boarding door
				if (lx == r.minX() && up >= 2 && up <= 4 && Math.abs(lz - cz) <= 5) {
					return m.pieces().at(Level7Layout.Piece.SHIP_GLASS, Direction.NORTH, 0); // the bridge's front windows
				}
			}
			if (id.equals("l7_ship_05") && lz == r.minZ() && (up == 2 || up == 3) && lx % 2 == 0) {
				return m.pieces().at(Level7Layout.Piece.SHIP_GLASS, Direction.NORTH, 0); // promenade windows
			}
			if (id.equals("l7_ship_11") && zWall && lx == 124 && y == 18) {
				return m.pieces().at(Level7Layout.Piece.HULL_PORTHOLE, lz == r.minZ() ? Direction.NORTH : Direction.SOUTH, 0, false);
			}
			return rivet;
		}
		switch (id) {
			case "l7_ship_04" -> { // the crystal chandelier's chain
				if (lx == cx && lz == cz && y >= r.maxY() - 1) return wet(CHAIN, water);
			}
			case "l7_ship_06" -> { // the grand staircase: a spiral of two-wide treads round a bronze newel, a few steps gone
				if (lx == cx && lz == cz) return m.pieces().at(Level7Layout.Piece.VERDIGRIS_BRONZE, Direction.NORTH, 0, water);
				int k = y - r.minY() - 1;
				double a = k * Math.PI / 4;
				if (k % 7 != 4) {
					for (double reach : new double[] {1.2, 2.4}) {
						if (lx == cx + (int) Math.round(reach * Math.cos(a)) && lz == cz + (int) Math.round(reach * Math.sin(a))) {
							return m.pieces().at(Level7Layout.Piece.SHIP_STAIR, Direction.from2DDataValue(k & 3), 0, water);
						}
					}
				}
			}
			case "l7_ship_07" -> { // two grated decks, the top one with a way up, and marine diesel piston assemblies
				if (y == Level7Shipwreck.ENGINE_GRATE_Y) return grate;
				if (y == Level7Shipwreck.ENGINE_TOP_GRATE_Y) return lx >= r.maxX() - 2 && lz >= r.maxZ() - 2 ? fill : grate;
				if ((lx == 77 || lx == 80) && (lz == 76 || lz == 84) && y < Level7Shipwreck.ENGINE_TOP_GRATE_Y) {
					if (y == 71 || y == 72) return m.pieces().at(Level7Layout.Piece.ENGINE_PISTON, Direction.NORTH, y - 71, water);
					if (y == 77 || y == 78) return m.pieces().at(Level7Layout.Piece.ENGINE_PISTON, Direction.NORTH, y - 77, water);
					return m.pieces().at(Level7Layout.Piece.ENGINE_BLOCK, Direction.NORTH, 0, water);
				}
			}
			case "l7_ship_08" -> { // overhead gantry rails and chains suspending the hold car (3D containers in ROOM_PIECES)
				if (y == r.maxY() - 1 && (lz == 74 || lz == 86) && lx >= 87 && lx <= 95) return hull(m);        // gantry rails
				if (y == r.maxY() - 1 && lx >= 89 && lx <= 91 && lz > 74 && lz < 86) return hull(m);          // its girder
				if (y >= 63 && (lx == 89 && lz == 79 || lx == 91 && lz == 80)) return wet(CHAIN, water);
			}
			case "l7_ship_11" -> {
				if (lx == 128 && lz == 77 && y == r.minY() + 1) {
					return m.pieces().at(Level7Layout.Piece.SHIP_PHONOGRAPH, Direction.WEST, 0, false);
				}
			}
			default -> {
			}
		}
		// most of the wreck is dark; now and then bioluminescent barnacles glow dim cyan on a flooded floor
		if (water && y == r.minY() + 1 && Math.floorMod(columnHash(seed ^ 0x91C7L, x, z), 41) == 0) {
			return m.pieces().at(Level7Layout.Piece.BIOLUM_BARNACLE, Direction.from2DDataValue((int) Math.floorMod(columnHash(seed ^ 0x91C7L, x, z), 4)), 0, true);
		}
		return fill;
	}

	/** 24 x 16 x 12 two-storey hospital (x -12..11, z -8..7), its door in the middle of the south front (3 variants). */
	private static @Nullable BlockState hospital(Palette m, int dx, int dy, int dz, int v) {
		if (dx < -12 || dx > 11 || dz < -8 || dz > 7 || dy < 0 || dy > (v == 2 ? 12 : 11)) return null;
		if (dx == 0 && dz == 7 && (dy == 1 || dy == 2)) return m.pieces().at(Level7Layout.Piece.HOSPITAL_DOOR, Direction.SOUTH, dy - 1, true);
		boolean cornerCol = (dx == -12 || dx == 11) && (dz == -8 || dz == 7);
		if (v == 2 && dy == 12) {
			// Variant 2: corner parapet walls atop the roof
			boolean edge = dx == -12 || dx == 11 || dz == -8 || dz == 7;
			return edge && (Math.abs(dx) >= 8 || Math.abs(dz) >= 5) ? m.wall() : null;
		}
		if (dy == 0) {
			if (v == 2 && Math.floorMod(dx * 7 + dz * 11, 5) == 0) return m.tarRock();
			return dx > -12 && dx < 11 && dz > -8 && dz < 7 ? m.pieces().at(Level7Layout.Piece.HOSPITAL_TILE, Direction.NORTH, 0) : m.slab();
		}
		if (dy == 11) {
			if (v == 1 && dx >= -4 && dx <= 3 && dz >= -3 && dz <= 2) return null; // Variant 1: caved-in central roof
			return m.roof();
		}
		if (dy == 6) {
			if (dx >= 8 && dx <= 9 && dz >= -1 && dz <= 0) return null; // a stairwell hole between the floors
			if (v == 2 && dx >= 6 && dz <= -4) return null; // Variant 2: collapsed north-east upper floor
			return dx > -12 && dx < 11 && dz > -8 && dz < 7 ? m.pieces().at(Level7Layout.Piece.HOSPITAL_TILE, Direction.NORTH, 0) : m.slab();
		}
		boolean shell = dx == -12 || dx == 11 || dz == -8 || dz == 7;
		if (shell) {
			if (v == 2 && dy >= 7 && ((dx == 11 && dz <= -3) || (dz == -8 && dx >= 5))) return null; // Variant 2: sheared corner
			if (cornerCol) return m.beam();
			int fy = dy % 6;
			boolean window = (fy == 2 || fy == 3) && Math.floorMod(dx, 3) == 0 && dx > -12 && dx < 11 && (dz == -8 || dz == 7);
			if (window) {
				// Upper storey keeps every other pane intact in riveted glass; lower storey stays wide open to swim in.
				return dy >= 7 && Math.floorMod(dx, 6) == 0 ? m.pieces().at(Level7Layout.Piece.SHIP_GLASS, Direction.NORTH, 0) : null;
			}
			return fy == 1 ? m.pieces().at(Level7Layout.Piece.HOSPITAL_TILE, Direction.NORTH, 0) : m.wall();
		}
		int fy = dy % 6;
		if (v == 1) {
			// Variant 1: partitioned clinic wings flanking a central hall, plus flickering green lamps
			if ((dx == -4 || dx == 4) && dz >= -7 && dz <= 3 && !(Math.abs(dz + 2) <= 1 && (fy == 1 || fy == 2))) {
				return m.wall();
			}
			if (dx == -3 && dz == 6 && (dy == 3 || dy == 9)) {
				return m.pieces().at(Level7Layout.Piece.EMERGENCY_LIGHT, Direction.NORTH, Level7LampBlock.Mode.FLICKER.ordinal() << 1, true);
			}
			if (dy == 1 && dz == 3 && dx == -2) return m.pieces().at(Level7Layout.Piece.FOLDING_CHAIR, Direction.SOUTH, 0, true);
			if (dy == 1 && dz == 3 && dx == 2) return m.pieces().at(Level7Layout.Piece.FOLDING_CHAIR, Direction.SOUTH, 0, true);
		}
		if (v == 2) {
			// Variant 2: double bed rows downstairs + dying red lamps
			if (dx == 3 && dz == 6 && (dy == 3 || dy == 9)) {
				return m.pieces().at(Level7Layout.Piece.EMERGENCY_LIGHT, Direction.NORTH, Level7LampBlock.Mode.DYING.ordinal() << 1 | 1, true);
			}
			if (dy == 1 && dz >= 0 && dz <= 1 && Math.floorMod(dx, 4) == 0 && dx > -11 && dx < 6) {
				return m.pieces().at(Level7Layout.Piece.METAL_BUNK_BED, Direction.SOUTH, dz == 1 ? 0 : 1, true);
			}
		}
		// rows of beds along the north wall, a counter by the door downstairs
		if (fy == 1 && dz >= -7 && dz <= -6 && Math.floorMod(dx, 4) == 0 && dx > -12 && dx < 10) {
			if (v == 2 && dy >= 7 && dx >= 6) return null; // keep clear of collapsed corner
			return m.pieces().at(Level7Layout.Piece.METAL_BUNK_BED, Direction.NORTH, dz == -7 ? 0 : 1, true);
		}
		if (dy == 1 && dz == 4 && dx >= -4 && dx <= -3) return m.pieces().at(Level7Layout.Piece.COFFEE_TABLE, Direction.NORTH, dx + 4, true);
		return null;
	}

	/** The modernist house on its pontoon (x -6..5, z -4..4), canoes moored round it (3 variants). */
	private static @Nullable BlockState modernHouse(Palette m, int dx, int y, int dz, int lx, int lz, Level7Layout.ExitSite site) {
		int base = Level7Layout.SEA_TOP;
		int v = site.variant();
		if (y == base && Math.abs(dx) <= 9 && Math.abs(dz) <= 7) {
			var canoes = java.util.List.of(
					new Level7Layout.Placed(Level7Layout.Piece.BROKEN_SKIFF, site.x() - 7, base, site.z() - 6, Direction.NORTH),
					new Level7Layout.Placed(Level7Layout.Piece.BROKEN_SKIFF, site.x() + 2, base, site.z() - 6, Direction.NORTH),
					new Level7Layout.Placed(Level7Layout.Piece.BROKEN_SKIFF, site.x() + 7, base, site.z() - 3, Direction.EAST),
					new Level7Layout.Placed(Level7Layout.Piece.BROKEN_SKIFF, site.x() - 8, base, site.z() + 4, Direction.EAST),
					new Level7Layout.Placed(Level7Layout.Piece.BROKEN_SKIFF, site.x() + 4, base, site.z() + 6, Direction.NORTH));
			BlockState canoe = piece(m, canoes, lx, y, lz, true);
			if (canoe != null) return canoe;
		}
		BlockState stucco = m.pieces().at(Level7Layout.Piece.MODERN_STUCCO, Direction.NORTH, 0);
		BlockState modernGlass = m.pieces().at(Level7Layout.Piece.MODERN_GLASS, Direction.NORTH, 0);
		if (y >= base - 5 && y < base && (dx == -6 || dx == 5) && (dz == -4 || dz == 4)) {
			return m.pieces().at(Level7Layout.Piece.HULL_PLATE, Direction.NORTH, 0); // submerged pontoon pilings
		}
		if (v == 1) {
			// Variant 1: dock walkway extending south + upper glass penthouse loft on the west half
			if (y == base + 1 && Math.abs(dx) <= 1 && dz >= 5 && dz <= 8) {
				return m.pieces().at(Level7Layout.Piece.HULL_GRATE, Direction.NORTH, 0);
			}
			if (y >= base + 7 && y <= base + 10 && dx >= -6 && dx <= 0 && dz >= -4 && dz <= 3) {
				if (y == base + 10) return Math.abs(dx + 3) == 3 || dz == -4 || dz == 3 ? m.beam() : m.slab();
				boolean lShell = dx == -6 || dx == 0 || dz == -4 || dz == 3;
				if (!lShell) return AIR;
				boolean lCorner = (dx == -6 || dx == 0) && (dz == -4 || dz == 3);
				return lCorner || dz == -4 ? stucco : modernGlass;
			}
		}
		if (v == 2 && y == base + 7 && dx >= -7 && dx <= 1 && dz >= -5 && dz <= 2) {
			// Variant 2: stepped second overhang canopy over the west side
			return m.slab();
		}
		if (dx < -6 || dx > 5 || dz < -4 || dz > 4 || y < base || y > base + 6) {
			if (y == base + 6 && dx >= -7 && dx <= 6 && dz >= -5 && dz <= 5) {
				return Math.abs(dx) >= 7 || dx == -7 || dx == 6 || Math.abs(dz) == 5 ? m.beam() : m.slab(); // roof fascia & overhang
			}
			return null;
		}
		if (y == base) return m.pieces().at(Level7Layout.Piece.HULL_PLATE, Direction.NORTH, 0); // pontoon
		if (y == base + 1 || y == base + 6) return m.slab();
		if (dx == 0 && dz == 4 && (y == base + 2 || y == base + 3)) return m.pieces().at(Level7Layout.Piece.MODERN_DOOR, Direction.SOUTH, y - base - 2);
		boolean shell = dx == -6 || dx == 5 || dz == -4 || dz == 4;
		if (!shell) {
			if (v == 1) {
				var props = java.util.List.of(
						new Level7Layout.Placed(Level7Layout.Piece.HOUSE_BOOKCASE, site.x() - 5, base + 2, site.z() - 3, Direction.SOUTH),
						new Level7Layout.Placed(Level7Layout.Piece.COFFEE_TABLE, site.x() - 1, base + 2, site.z() - 1, Direction.NORTH),
						new Level7Layout.Placed(Level7Layout.Piece.HOUSE_CHAIR, site.x() + 2, base + 2, site.z() - 1, Direction.WEST),
						new Level7Layout.Placed(Level7Layout.Piece.HOUSE_CHAIR, site.x() - 3, base + 2, site.z() + 1, Direction.EAST));
				BlockState p = piece(m, props, lx, y, lz, false);
				return p != null ? p : AIR;
			}
			if (v == 2) {
				if (dx == -4 && dz == -3 && y == base + 4) {
					return m.pieces().at(Level7Layout.Piece.EMERGENCY_LIGHT, Direction.SOUTH, Level7LampBlock.Mode.LIT.ordinal() << 1);
				}
				var props = java.util.List.of(
						new Level7Layout.Placed(Level7Layout.Piece.HOUSE_BOOKCASE, site.x() - 5, base + 2, site.z() - 3, Direction.SOUTH),
						new Level7Layout.Placed(Level7Layout.Piece.COFFEE_TABLE, site.x() - 2, base + 2, site.z(), Direction.NORTH),
						new Level7Layout.Placed(Level7Layout.Piece.FOLDING_CHAIR, site.x() + 3, base + 2, site.z() + 2, Direction.WEST));
				BlockState p = piece(m, props, lx, y, lz, false);
				return p != null ? p : AIR;
			}
			return y == base + 2 && dx == -3 && dz == -2 ? m.pieces().at(Level7Layout.Piece.HOUSE_CHAIR, Direction.SOUTH, 0) : AIR;
		}
		boolean corner = (dx == -6 || dx == 5) && (dz == -4 || dz == 4);
		if (v == 2 && !corner && y < base + 5 && ((dx == 5 && dz >= 0) || (dz == 4 && dx >= 2))) {
			return AIR; // Variant 2: open-air veranda corner
		}
		return corner || y == base + 5 || dz == -4 ? stucco : modernGlass; // curtain-wall glass south, east and west
	}

	/** Wavy horizontal strata, 0..10. */
	private static int band(int x, int y, int z) {
		return Math.floorMod(y * 3 + (int) (4 * Math.sin(x * 0.11 + z * 0.13)), 11);
	}

	private static final BlockState DRIPSTONE = Blocks.DRIPSTONE_BLOCK.defaultBlockState();

	private static BlockState spike(Direction tip) {
		return Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(BlockStateProperties.VERTICAL_DIRECTION, tip); // default: a tip
	}

	/** B14 inside the Level 8 cave: water up to the waterline, dry air with dripstone above it. */
	private static BlockState cave(long seed, int x, int y, int z, int lx, int lz) {
		if (y <= Level7Layout.CAVE_WATERLINE) return WATER;
		long h = columnHash(seed ^ 0xD81BL ^ y * 0x9E3779B97F4A7C15L, x, z);
		if (!Level7Layout.inLevel8Cave(lx, y + 1, lz) && Math.floorMod(h, 3) == 0) return spike(Direction.DOWN);
		if (!Level7Layout.inLevel8Cave(lx, y - 1, lz) && Math.floorMod(h, 5) == 0) return spike(Direction.UP);
		return AIR;
	}

	/** The rock around the Level 8 cave: tar and carpet on the mouth's floor, dry dripstone round the air pocket. */
	private static @Nullable BlockState caveRim(Palette m, long seed, int x, int y, int z, int lx, int lz) {
		if (lx < Level7Layout.CHAMBER_MIN_X - 1 || lx > Level7Layout.TUNNEL_END_X + 1 || Math.abs(lz - Level7Layout.HOUSE_CENTER) > 8
				|| y < 21 || y > Level7Layout.CHAMBER_MAX_Y + 1) return null;
		if (Level7Layout.inLevel8Cave(lx, y + 1, lz)) {
			if (Level7Layout.inCaveMouth(lx)) return Math.floorMod(columnHash(seed ^ 0xCA7EL, x, z), 3) == 0 ? m.carpetScrap() : m.tarRock();
			return y >= Level7Layout.CAVE_WATERLINE ? DRIPSTONE : null;
		}
		if (y < Level7Layout.CAVE_WATERLINE) return null;
		boolean wall = Level7Layout.inLevel8Cave(lx - 1, y, lz) || Level7Layout.inLevel8Cave(lx + 1, y, lz)
				|| Level7Layout.inLevel8Cave(lx, y, lz - 1) || Level7Layout.inLevel8Cave(lx, y, lz + 1)
				|| Level7Layout.inLevel8Cave(lx, y - 1, lz);
		return wall ? DRIPSTONE : null;
	}

	private static @Nullable BlockState onLedge(Palette m, long seed, int x, int y, int z, int lx, int lz, int ledge) {
		var l = Level7Layout.boneLedge(seed, Level7Layout.regionCoord(x), Level7Layout.regionCoord(z));
		if (l == null || y > l.top() + 14) return null;
		if (y <= l.top() + 3) {
			BlockState prop = piece(m, Level7Layout.ledgeProps(l), lx, y, lz, true);
			if (prop != null) return prop;
		}
		long h = columnHash(seed ^ 0xF4A6L ^ y * 0x2545F4914F6CDD1DL, x, z);
		boolean midnight = l.kind() == Level7Layout.LedgeKind.MIDNIGHT;
		if (midnight && y == ledge + 1 && Math.floorMod(h, 4) == 1) return m.pieces().at(Level7Layout.Piece.CARPET_FIBER, Direction.NORTH, 0, true);
		boolean lying = y == ledge + 1 && Math.floorMod(h, midnight ? 11 : 7) == 0;
		boolean drifting = !midnight && y > l.top() + 3 && Math.floorMod(h, 160) == 0;
		return lying || drifting ? m.pieces().at(Level7Layout.Piece.BONE_FRAGMENTS, Direction.NORTH, 0, true) : null;
	}

	private static @Nullable BlockState gravityBoat(Palette m, long seed, int x, int y, int z, int lx, int lz) {
		var g = Level7Layout.gravityZone(seed, Level7Layout.regionCoord(x), Level7Layout.regionCoord(z));
		if (g == null) return null;
		return piece(m, Level7Layout.sidewaysBoats(g), lx, y, lz, false);
	}

	/** B09 sealed metal cabin: rusted skirt, grate floor, riveted walls with portholes, cold pool, roof with hatch & trim. */
	private static BlockState cabin(Palette m, int lx, int y, int lz) {
		boolean xEdge = lx == Level7Layout.CABIN_MIN_X || lx == Level7Layout.CABIN_MAX_X;
		boolean zEdge = lz == Level7Layout.CABIN_MIN_Z || lz == Level7Layout.CABIN_MAX_Z;
		boolean wall = xEdge || zEdge;
		boolean corner = xEdge && zEdge;
		if (y == Level7Layout.CABIN_ROOF_Y + 1) {
			if (lx == Level7Layout.CABIN_MIN_X + 1 && lz == Level7Layout.CABIN_MIN_Z + 1) {
				return m.pieces().at(Level7Layout.Piece.SHIP_PIPE, Direction.NORTH, 0); // roof vent exhaust pipe
			}
			return AIR;
		}
		if (y < Level7Layout.CABIN_FLOOR_Y) return wall ? m.pieces().at(Level7Layout.Piece.HULL_PLATE, Direction.NORTH, 0) : WATER;
		BlockState piece = piece(m, Level7Layout.CABIN_PIECES, lx, y, lz, y == Level7Layout.CABIN_FLOOR_Y + 1);
		if (piece != null) return piece;
		if (y == Level7Layout.CABIN_FLOOR_Y) {
			return m.pieces().at(wall ? Level7Layout.Piece.HULL_PLATE : Level7Layout.Piece.HULL_GRATE, Direction.NORTH, 0);
		}
		if (y == Level7Layout.CABIN_ROOF_Y) return m.pieces().at(Level7Layout.Piece.HULL_PLATE, Direction.NORTH, 0);
		if (wall) {
			if (corner) return m.pieces().at(Level7Layout.Piece.HULL_PLATE, Direction.NORTH, 0);
			if (y == Level7Layout.CABIN_FLOOR_Y + 2) {
				if (lx == Level7Layout.CABIN_MIN_X && lz == Level7Layout.HOUSE_CENTER) {
					return m.pieces().at(Level7Layout.Piece.HULL_PORTHOLE, Direction.WEST, 0);
				}
				if (lx == Level7Layout.CABIN_MIN_X + 3 && lz == Level7Layout.CABIN_MIN_Z) {
					return m.pieces().at(Level7Layout.Piece.HULL_PORTHOLE, Direction.NORTH, 0);
				}
				if (lx == Level7Layout.CABIN_MIN_X + 3 && lz == Level7Layout.CABIN_MAX_Z) {
					return m.pieces().at(Level7Layout.Piece.HULL_PORTHOLE, Direction.SOUTH, 0);
				}
			}
			return m.pieces().at(Level7Layout.Piece.RIVET_WALL, Direction.NORTH, 0);
		}
		return y == Level7Layout.CABIN_FLOOR_Y + 1 ? WATER : AIR;
	}

	/** Wikidot: the carpet holds shallow water; the deeper puddles sit by the door and in one back corner. */
	private static boolean puddle(int lx, int lz) {
		int dx = lx - Level7Layout.DOOR_X;
		int dz = lz - (Level7Layout.DOOR_Z - 1);
		return dx * dx + dz * dz <= 2 || (lx >= Level7Layout.HOUSE_MIN + 1 && lx <= Level7Layout.HOUSE_MIN + 2
				&& lz >= Level7Layout.HOUSE_MIN + 1 && lz <= Level7Layout.HOUSE_MIN + 2);
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState,
			StructureManager structureManager, ChunkAccess chunk) {
		long seed = planSeed(randomState);
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int minX = chunk.getPos().getMinBlockX();
		int minZ = chunk.getPos().getMinBlockZ();
		// Above the sea a column stops at the tallest thing it can hold.
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int top = Level7Layout.columnTop(seed, minX + x, minZ + z);
				for (int y = Level7Layout.MIN_Y; y <= top; y++) {
					BlockState state = blockAt(seed, minX + x, y, minZ + z);
					if (state.isAir()) continue;
					chunk.setBlockState(pos.set(x, y, z), state);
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
		BlockState[] states = new BlockState[Level7Layout.HEIGHT];
		for (int i = 0; i < Level7Layout.HEIGHT; i++) {
			states[i] = blockAt(seed, x, Level7Layout.MIN_Y + i, z);
		}
		return new NoiseColumn(Level7Layout.MIN_Y, states);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		long seed = planSeed(randomState);
		int island = Level7Layout.islandTop(seed, x, z) + 1;
		if (type == Heightmap.Types.OCEAN_FLOOR_WG || type == Heightmap.Types.OCEAN_FLOOR) {
			return Math.max(Math.max(Level7Layout.seabedY(seed, x, z), Level7Layout.ledgeTop(seed, x, z)) + 1, island);
		}
		return Math.max(Level7Layout.SURFACE_Y, island);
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
		return Level7Layout.MIN_Y;
	}

	@Override
	public int getGenDepth() {
		return Level7Layout.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return Level7Layout.SURFACE_Y;
	}
}
