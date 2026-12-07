package dev.noclip.backrooms.level7;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.props.BigPropBlock;
import dev.noclip.backrooms.props.SunkenBigPropBlock;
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
import net.minecraft.world.level.block.LadderBlock;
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

		private static BlockState livePiece(Level7Layout.Piece piece, Direction facing, int part) {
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
				default -> null;
			};
			if (block instanceof SunkenBigPropBlock) {
				return block.defaultBlockState().setValue(BigPropBlock.FACING, facing).setValue(BigPropBlock.PART, part)
						.setValue(BlockStateProperties.WATERLOGGED, true);
			}
			if (block != null) return block.defaultBlockState().setValue(BigPropBlock.FACING, facing).setValue(BigPropBlock.PART, part);
			return switch (piece) {
				case FLUORESCENT_LAMP -> Level7Blocks.FLUORESCENT_LAMP.defaultBlockState()
						.setValue(Level7LampBlock.MODE, Level7LampBlock.Mode.FLICKER);
				case BROKEN_LAMP -> Level7Blocks.FLUORESCENT_LAMP.defaultBlockState()
						.setValue(Level7LampBlock.MODE, Level7LampBlock.Mode.BROKEN).setValue(Level7LampBlock.ON, false);
				case HULL_PLATE -> Level7Blocks.RUSTED_HULL_PLATE.defaultBlockState();
				case RIVET_WALL -> Level7Blocks.RIVETED_IRON_WALL.defaultBlockState();
				case HULL_GRATE -> Level7Blocks.HULL_GRATE_FLOOR.defaultBlockState();
				case GRAVITY_WATER -> Level7Blocks.GRAVITY_WATER.defaultBlockState().setValue(Level7GravityWaterBlock.PULL, facing);
				case GLITCH_SHARD -> Level7Blocks.GLITCH_SHARD.defaultBlockState();
				case BONE_FRAGMENTS -> Level7Blocks.BONE_FRAGMENTS.defaultBlockState();
				case CARPET_FIBER -> Level7Blocks.CARPET_FIBER.defaultBlockState();
				case BUBBLE_VENT -> Level7Blocks.BUBBLE_VENT.defaultBlockState();
				case L8_CREVICE, NOT_AN_EXIT_DOOR, RING_DOOR, HOSPITAL_DOOR, MODERN_DOOR -> exitDoor(piece).defaultBlockState()
						.setValue(BlockStateProperties.HORIZONTAL_FACING, facing).setValue(Level7ExitDoorBlock.UPPER, part == 1)
						.setValue(BlockStateProperties.WATERLOGGED, piece != Level7Layout.Piece.L8_CREVICE && piece != Level7Layout.Piece.MODERN_DOOR);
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
				case HULL_HATCH -> Level7Blocks.HULL_HATCH.defaultBlockState().setValue(TrapDoorBlock.FACING, facing)
						.setValue(TrapDoorBlock.HALF, Half.TOP);
				default -> throw new IllegalArgumentException(piece.name());
			};
		}
	}

	/** The state of one cell of a laid-out piece. */
	interface Pieces {
		BlockState at(Level7Layout.Piece piece, Direction facing, int part);
	}

	/** The cell of a piece from {@code placed} at (lx, y, lz), or null. */
	static @Nullable BlockState piece(Palette m, java.util.List<Level7Layout.Placed> placed, int lx, int y, int lz) {
		for (Level7Layout.Placed p : placed) {
			var piece = p.piece();
			// no piece reaches more than 3 cells from its origin across, or below it
			if (Math.abs(p.x() - lx) > 3 || Math.abs(p.z() - lz) > 3 || y < p.y() || y >= p.y() + piece.height) continue;
			for (int part = 0; part < piece.cells(); part++) {
				BlockPos c = BigPropBlock.cell(piece.width, piece.depth, new BlockPos(p.x(), p.y(), p.z()), p.facing(), part);
				if (c.getX() == lx && c.getY() == y && c.getZ() == lz) return m.pieces().at(piece, p.facing(), part);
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
		if (start && Level7Layout.inCabin(lx, lz) && y >= Level7Layout.CABIN_SKIRT_Y && y <= Level7Layout.CABIN_ROOF_Y) {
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
			BlockState bone = piece(m, col.bones, lx, y, lz);
			if (bone != null) return bone;
		}
		if (y > Level7Layout.SEA_TOP) {
			Direction pull = Level7Layout.gravityPull(seed, x, y, z);
			if (pull != null) return m.pieces().at(Level7Layout.Piece.GRAVITY_WATER, pull, 0);
			BlockState boat = gravityBoat(m, seed, x, y, z, lx, lz);
			if (boat != null) return boat;
		} else if (col.gravity && y > seabed && Level7Layout.inSeam(seed, x, y, z)) {
			// the seam: little pockets of nothing and overlapping glowing triangles in the water
			long h = columnHash(seed ^ y * 0x2545F4914F6CDD1DL, x, z);
			if (Math.floorMod(h, 23) == 0) return AIR;
			if (Math.floorMod(h, 37) == 0) return m.pieces().at(Level7Layout.Piece.GLITCH_SHARD, Direction.NORTH, 0);
			return WATER;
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
			return m.pieces().at(Level7Layout.Piece.CARPET_FIBER, Direction.NORTH, 0);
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
	 * B05 light shafts where the sea is open to the sky: under the porch hole and in a broken ring around the slab's rim
	 * (the ship's dome adds its own in B22).
	 */
	static boolean lightShaft(long seed, int x, int y, int z, boolean start, int lx, int lz) {
		int depth = Level7Layout.SEA_TOP - y;
		if (depth < 1) return false; // the top water block stays, or the shaft shows as a cube in the surface
		if (start) {
			if (Level7Layout.islandTop(seed, x, z) != Integer.MIN_VALUE) return false;
			if (Level7Layout.inPorchHole(lx, lz)) return depth < 12;
			if (depth >= 8 || Level7Layout.inCeilingSlab(seed, x, z)) return false;
			boolean rim = Level7Layout.inCeilingSlab(seed, x + 1, z) || Level7Layout.inCeilingSlab(seed, x - 1, z)
					|| Level7Layout.inCeilingSlab(seed, x, z + 1) || Level7Layout.inCeilingSlab(seed, x, z - 1);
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
		boolean inHouse = lx >= Level7Layout.HOUSE_MIN && lx <= Level7Layout.HOUSE_MAX
				&& lz >= Level7Layout.HOUSE_MIN && lz <= Level7Layout.HOUSE_MAX;
		if (y == Level7Layout.SLAB_Y) {
			if (Level7Layout.inPorchHole(lx, lz)) return AIR;
			if (inHouse) return puddle(lx, lz) ? m.puddle() : m.carpet();
			return Level7Layout.inCeilingSlab(seed, x, z) ? m.slab() : AIR;
		}
		if (!inHouse || y < Level7Layout.SLAB_Y || y > Level7Layout.HOUSE_ROOF_Y) return AIR;
		if (y == Level7Layout.HOUSE_ROOF_Y) return lz == Level7Layout.HOUSE_CENTER ? m.beam() : m.roof();
		BlockState furniture = piece(m, Level7Layout.HOUSE_PIECES, lx, y, lz);
		if (furniture != null) return furniture;
		boolean wall = lx == Level7Layout.HOUSE_MIN || lx == Level7Layout.HOUSE_MAX
				|| lz == Level7Layout.HOUSE_MIN || lz == Level7Layout.HOUSE_MAX;
		if (!wall) return AIR;
		boolean doorway = lx == Level7Layout.DOOR_X && lz == Level7Layout.DOOR_Z && y <= Level7Layout.SLAB_Y + 2;
		return doorway ? AIR : m.wall();
	}

	private static @Nullable BlockState drift(Palette m, long seed, int x, int y, int z, int lx, int lz) {
		if (y < 110) return null;
		var wreck = Level7Layout.driftWreckage(seed, Level7Layout.regionCoord(x), Level7Layout.regionCoord(z));
		return wreck == null ? null : piece(m, wreck, lx, y, lz);
	}

	/** B15 the Level 9 ring: raised floor, pillars, pipes, platform and door, and 小小's nest litter. */
	private static @Nullable BlockState ring(Palette m, long seed, int x, int y, int z, int lx, int lz, int top, int seabed) {
		if (y <= seabed) return null;
		if (y <= top) return y > top - 2 ? m.tarRock() : m.basalt();
		if (top != Level7Layout.RING_FLOOR) return null;
		int dx = lx - Level7Layout.RING_X, dz = lz - Level7Layout.RING_Z;
		double d = Math.hypot(dx, dz);
		if (dx == 0 && dz == 0 && (y == top + 3 || y == top + 4)) {
			return m.pieces().at(Level7Layout.Piece.RING_DOOR, Direction.EAST, y - top - 3);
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
			return m.pieces().at(Level7Layout.Piece.CARPET_FIBER, Direction.NORTH, 0); // dried skins hung over the pipe
		}
		if (y == top + 1 && d < 11) {
			long h = columnHash(seed ^ 0x9E57L, x, z);
			if (Math.floorMod(h, 6) == 0) return m.pieces().at(Level7Layout.Piece.BONE_FRAGMENTS, Direction.NORTH, 0);
			if (Math.floorMod(h, 9) == 1) return m.tarRock();
		}
		return null;
	}

	/** B15 the far-sea exit objects; null where the object leaves the sea as it is. */
	private static @Nullable BlockState exitObject(Palette m, long seed, Level7Layout.ExitSite site, int x, int y, int z, int lx, int lz, int seabed) {
		int dx = lx - site.x(), dz = lz - site.z(), by = site.y();
		switch (site.kind()) {
			case NOT_AN_EXIT_DOOR -> {
				if (dx == 0 && dz == 0 && (y == by || y == by + 1)) return m.pieces().at(Level7Layout.Piece.NOT_AN_EXIT_DOOR, Direction.SOUTH, y - by);
			}
			case RUSTED_CAR -> {
				if (Math.abs(dx) < 4 && Math.abs(dz) < 4 && y >= by && y <= by + 1) {
					return piece(m, java.util.List.of(new Level7Layout.Placed(Level7Layout.Piece.RUSTED_CAR, site.x() - 1, by, site.z(),
							Direction.NORTH)), lx, y, lz);
				}
			}
			case HOSPITAL -> {
				return hospital(m, dx, y - by, dz);
			}
			case MODERN_HOUSE -> {
				return modernHouse(m, dx, y, dz, lx, lz, site);
			}
			case PINK_ARCH -> {
				if (Math.abs(dz) > 1 || Math.abs(dx) > 6) return null;
				double r = Math.hypot(dx, y - Level7Layout.SURFACE_Y);
				if (y >= Level7Layout.SEA_TOP - 2 && r >= 4 && r <= 6.2) return PINK;
				if (dz == 0 && y >= Level7Layout.SURFACE_Y && r < 4) return m.pieces().at(Level7Layout.Piece.ARCH_GATE, Direction.NORTH, 0);
			}
			case ORANGE_FOG -> {
				double d = Math.hypot(dx, dz);
				for (int k = 0; k < 8; k++) {
					double a = k * Math.PI / 4;
					int bx = (int) Math.round(Math.cos(a) * 26), bz = (int) Math.round(Math.sin(a) * 26);
					if (dx == bx && dz == bz && (y == Level7Layout.SEA_TOP || y == Level7Layout.SURFACE_Y)) {
						return m.pieces().at(Level7Layout.Piece.WARNING_BUOY, Direction.NORTH, y - Level7Layout.SEA_TOP);
					}
				}
				if (y < Level7Layout.SURFACE_Y || y > Level7Layout.SURFACE_Y + 3 || d > 24) return null;
				if (d <= 3) return m.pieces().at(Level7Layout.Piece.FOG_CORE, Direction.NORTH, 0);
				if (Math.floorMod(columnHash(seed ^ 0x0F06L ^ y * 31L, x, z), 5) == 0) return m.pieces().at(Level7Layout.Piece.ORANGE_HAZE, Direction.NORTH, 0);
			}
			case FALSE_FLOOR -> {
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
	private static final BlockState COPPER = Blocks.COPPER_BLOCK.waxed().pick(net.minecraft.world.level.block.WeatheringCopper.WeatherState.OXIDIZED)
			.defaultBlockState();

	private static BlockState wet(BlockState state, boolean water) {
		return state.hasProperty(BlockStateProperties.WATERLOGGED) ? state.setValue(BlockStateProperties.WATERLOGGED, water) : state;
	}

	/** The wreck's cell at (lx, y, lz) of its region, or null where it has nothing. */
	private static @Nullable BlockState ship(Palette m, long seed, int x, int y, int z, int lx, int lz, int seabed) {
		int rx = Math.floorDiv(x - lx, Level7Layout.REGION_SIZE), rz = Math.floorDiv(z - lz, Level7Layout.REGION_SIZE);
		var room = Level7Shipwreck.room(lx, y, lz);
		if (room != null) {
			boolean water = y <= room.waterline() && y <= Level7Layout.SEA_TOP;
			BlockState p = piece(m, Level7Shipwreck.ROOM_PIECES, lx, y, lz);
			if (p == null && room.scene().equals("l7_ship_07")) p = piece(m, Level7Shipwreck.ENGINE_PIPES, lx, y, lz);
			if (p == null) p = roomMarks(m, seed, rx, rz, lx, y, lz);
			return p != null ? wet(p, water) : shipRoom(m, room, seed, x, y, z, lx, lz, water);
		}
		int slot = Level7Shipwreck.slotAt(lx, y, lz);
		if (slot >= 0) {
			var kind = Level7Shipwreck.cabinKind(seed, rx, rz, slot);
			if (kind != Level7Shipwreck.CabinKind.NONE) return cabin(m, seed, rx, rz, slot, kind, lx, y, lz);
		}
		if (Level7Shipwreck.ZONES.get(8).contains(lx, y, lz)) {
			BlockState p = piece(m, Level7Shipwreck.GASH_PIECES, lx, y, lz);
			if (p != null) return p;
		}
		Boolean deck = Level7Shipwreck.onDeck(lx, y, lz);
		if (deck != null) return deck ? hull(m) : y <= Level7Layout.SEA_TOP ? WATER : AIR;
		BlockState prop = propeller(seed, x, y, z, lx, lz);
		if (prop != null) return prop;
		if (lx == Level7Shipwreck.ANCHOR_X && lz == Level7Shipwreck.ANCHOR_Z && y > seabed + 7 && y <= Level7Shipwreck.ANCHOR_TOP) {
			return wet(CHAIN, y <= Level7Layout.SEA_TOP);
		}
		BlockState anchor = anchor(m, y - seabed, lx - Level7Shipwreck.ANCHOR_X, lz - Level7Shipwreck.ANCHOR_Z);
		if (anchor != null) return anchor;
		if (y < 30 && lx >= 96 && lx <= 118) {
			BlockState bone = piece(m, Level7Shipwreck.crypt(seed, x - lx, z - lz), lx, y, lz);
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

	/** #10 the copper propeller torn off the stern, standing on its edge on the floor: four blades round a hub. */
	private static @Nullable BlockState propeller(long seed, int x, int y, int z, int lx, int lz) {
		int dz = Math.abs(lz - Level7Layout.HOUSE_CENTER);
		if (dz > 1 || Math.abs(lx - Level7Shipwreck.PROP_X) > Level7Shipwreck.PROP_R) return null;
		int hubY = Math.max(Level7Shipwreck.PROP_Y, Level7Layout.seabedY(seed, x - lx + Level7Shipwreck.PROP_X, z) + Level7Shipwreck.PROP_R);
		double dx = lx - Level7Shipwreck.PROP_X, dy = y - hubY, r = Math.hypot(dx, dy);
		if (r <= 1.6) return COPPER;
		if (r > Level7Shipwreck.PROP_R || dz > 0) return null;
		double a = Math.atan2(dy, dx);
		for (int k = 0; k < 4; k++) {
			double off = a - (0.4 + k * Math.PI / 2);
			if (Math.cos(off) > 0 && Math.abs(r * Math.sin(off)) <= 1.6 - 0.1 * r) return COPPER;
		}
		return null;
	}

	/** #01 the anchor on the floor under its chain: shank, stock across the top, arms curling up into flukes. */
	private static @Nullable BlockState anchor(Palette m, int up, int dx, int dz) {
		if (up < 1 || up > 7 || Math.abs(dx) > 3 || Math.abs(dz) > 4) return null;
		boolean shank = dx == 0 && dz == 0 && up <= 6;
		boolean stock = up == 6 && dz == 0 && Math.abs(dx) <= 3;
		boolean crown = up == 1 && dx == 0 && Math.abs(dz) <= 3;
		boolean arm = dx == 0 && (up == 2 && Math.abs(dz) == 3 || up == 3 && Math.abs(dz) == 4);
		boolean fluke = up == 3 && Math.abs(dz) == 3 && Math.abs(dx) <= 1;
		if (shank || stock || crown || arm || fluke) return hull(m);
		return up == 7 && dx == 0 && dz == 0 ? m.pieces().at(Level7Layout.Piece.RIVET_WALL, Direction.NORTH, 0) : null;
	}

	/** An emergency lamp: its colour and state ride in the piece's part (state << 1 | red). */
	private static BlockState lamp(Palette m, Direction facing, boolean red, int roll) {
		var mode = roll < 7 ? Level7LampBlock.Mode.LIT : roll < 12 ? Level7LampBlock.Mode.FLICKER : roll < 16 ? Level7LampBlock.Mode.DYING
				: Level7LampBlock.Mode.BROKEN;
		return m.pieces().at(Level7Layout.Piece.EMERGENCY_LIGHT, facing, mode.ordinal() << 1 | (red ? 1 : 0));
	}

	/** The photo rooms' emergency lamps and pages, each wreck's own state and wording. */
	private static @Nullable BlockState roomMarks(Palette m, long seed, int rx, int rz, int lx, int y, int lz) {
		for (int i = 0; i < Level7Shipwreck.ROOM_LAMPS.size(); i++) {
			var l = Level7Shipwreck.ROOM_LAMPS.get(i);
			if (l.x() == lx && l.y() == y && l.z() == lz) return lamp(m, l.facing(), l.red(), Level7Shipwreck.roll(seed, rx, rz, 100 + i, 20));
		}
		for (int i = 0; i < Level7Shipwreck.ROOM_PAGES.size(); i++) {
			var p = Level7Shipwreck.ROOM_PAGES.get(i);
			if (p.x() == lx && p.y() == y && p.z() == lz) {
				return m.pieces().at(Level7Layout.Piece.SHIP_LOG, Direction.from2DDataValue(Level7Shipwreck.roll(seed, rx, rz, 150 + i, 4)),
						p.first() + Level7Shipwreck.roll(seed, rx, rz, 200 + i, p.count()));
			}
		}
		return null;
	}

	/** A side cabin off the open hull (Level7Shipwreck.SLOTS): riveted walls, a door to the hull, its kind's things. */
	private static BlockState cabin(Palette m, long seed, int rx, int rz, int slot, Level7Shipwreck.CabinKind kind, int lx, int y, int lz) {
		var r = Level7Shipwreck.CABINS.get(slot);
		boolean water = y <= Level7Layout.SEA_TOP;
		BlockState fill = water ? WATER : AIR;
		BlockState p = piece(m, Level7Shipwreck.furnishing(slot, kind), lx, y, lz);
		if (p != null) return wet(p, water);
		boolean high = Level7Shipwreck.doorHigh(slot);
		// back into the door-at-z=7 frame
		int fx = high ? lx - r.minX() : r.maxX() - lx, fy = y - r.minY(), fz = high ? lz - r.minZ() : r.maxZ() - lz;
		int[] lp = Level7Shipwreck.CABIN_LAMP, gp = Level7Shipwreck.CABIN_LOG;
		if (fx == lp[0] && fy == lp[1] && fz == lp[2]) {
			return wet(lamp(m, high ? Direction.SOUTH : Direction.NORTH, Level7Shipwreck.roll(seed, rx, rz, 300 + slot, 5) < 2,
					Level7Shipwreck.roll(seed, rx, rz, 350 + slot, 20)), water);
		}
		if (fx == gp[0] && fy == gp[1] && fz == gp[2] && (kind != Level7Shipwreck.CabinKind.COLLAPSED || Level7Shipwreck.roll(seed, rx, rz, 450 + slot, 2) == 0)) {
			return wet(m.pieces().at(Level7Layout.Piece.SHIP_LOG, Direction.from2DDataValue(Level7Shipwreck.roll(seed, rx, rz, 500 + slot, 4)),
					12 + Level7Shipwreck.roll(seed, rx, rz, 400 + slot, 12)), water);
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
			if (piece != null) return wet(m.pieces().at(piece, Direction.from2DDataValue(h), 0), water);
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
			if (dome > 0 && Math.hypot(lx - cx, lz - cz) <= dome + 0.5) return GLASS;
			return hull(m);
		}
		boolean xWall = lx == r.minX() || lx == r.maxX(), zWall = lz == r.minZ() || lz == r.maxZ();
		if (xWall || zWall) {
			int up = y - r.minY();
			if (!r.hatch() && xWall && Math.abs(lz - cz) <= 1 && up <= 2) return fill;              // doors fore and aft
			if (id.equals("l7_ship_03")) {
				if (lz == r.maxZ() && Math.abs(lx - Level7Shipwreck.BOARD_DOOR_X) <= 1 && up <= 2) return fill;  // to the boarding door
				if (lx == r.minX() && up >= 2 && up <= 4 && Math.abs(lz - cz) <= 5) return GLASS;   // the bridge's front windows
			}
			if (id.equals("l7_ship_05") && lz == r.minZ() && (up == 2 || up == 3) && lx % 2 == 0) return GLASS;  // promenade windows
			return rivet;
		}
		switch (id) {
			case "l7_ship_04" -> { // the crystal chandelier's chain
				if (lx == cx && lz == cz && y >= r.maxY() - 1) return wet(CHAIN, water);
			}
			case "l7_ship_06" -> { // the grand staircase, a spiral round a post with steps missing
				if (lx == cx && lz == cz) return hull(m);  // not the beam: its bands would ring the post every block
				int k = y - r.minY() - 1;
				double a = k * Math.PI / 4;
				if (k % 5 != 3 && lx == cx + (int) Math.round(2.4 * Math.cos(a)) && lz == cz + (int) Math.round(2.4 * Math.sin(a))) {
					return Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.from2DDataValue(k & 3))
							.setValue(BlockStateProperties.WATERLOGGED, water);
				}
			}
			case "l7_ship_07" -> { // two grated decks, the top one with a way up, and the engine's pistons
				if (y == Level7Shipwreck.ENGINE_GRATE_Y) return grate;
				if (y == Level7Shipwreck.ENGINE_TOP_GRATE_Y) return lx >= r.maxX() - 2 && lz >= r.maxZ() - 2 ? fill : grate;
				if ((lx == 77 || lx == 80) && (lz == 76 || lz == 84) && y < Level7Shipwreck.ENGINE_TOP_GRATE_Y) {
					return y == Level7Shipwreck.ENGINE_GRATE_Y - 1 || y == Level7Shipwreck.ENGINE_TOP_GRATE_Y - 1
							? Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN) : hull(m);
				}
			}
			case "l7_ship_08" -> { // containers, and the chains the car hangs from
				if (y <= r.minY() + 2 && lx >= 91 && lx <= 95 && (lz >= 75 && lz <= 77 || lz >= 83 && lz <= 87)) {
					return (lz < cz ? Blocks.DYED_TERRACOTTA.blue() : Blocks.DYED_TERRACOTTA.red()).defaultBlockState();
				}
				if (y == r.maxY() - 1 && (lz == 74 || lz == 86) && lx >= 87 && lx <= 95) return hull(m);        // gantry rails
				if (y == r.maxY() - 1 && lx >= 89 && lx <= 91 && lz > 74 && lz < 86) return hull(m);          // its girder
				if (y >= 63 && (lx == 89 && lz == 79 || lx == 91 && lz == 80)) return wet(CHAIN, water);
			}
			case "l7_ship_11" -> {
				if (lx == r.minX() + 1 && lz == r.minZ() + 1 && y == r.minY() + 1) return Blocks.JUKEBOX.defaultBlockState();
			}
			default -> {
			}
		}
		// most of the wreck is dark; now and then a sea pickle glows dim green on a flooded floor
		if (water && y == r.minY() + 1 && Math.floorMod(columnHash(seed ^ 0x91C7L, x, z), 41) == 0) return Blocks.SEA_PICKLE.defaultBlockState();
		return fill;
	}

	private static final BlockState PINK = Blocks.DYED_TERRACOTTA.pink().defaultBlockState();
	private static final BlockState QUARTZ = Blocks.SMOOTH_QUARTZ.defaultBlockState();
	private static final BlockState GLASS = Blocks.GLASS.defaultBlockState();

	/** 24 x 16 x 12 two-storey hospital (x -12..11, z -8..7), its door in the middle of the south front. */
	private static @Nullable BlockState hospital(Palette m, int dx, int dy, int dz) {
		if (dx < -12 || dx > 11 || dz < -8 || dz > 7 || dy < 0 || dy > 11) return null;
		if (dx == 0 && dz == 7 && (dy == 1 || dy == 2)) return m.pieces().at(Level7Layout.Piece.HOSPITAL_DOOR, Direction.SOUTH, dy - 1);
		if (dy == 0 || dy == 11) return dy == 0 ? m.slab() : m.roof();
		if (dy == 6) return dx >= 8 && dx <= 9 && dz >= -1 && dz <= 0 ? null : m.slab(); // a stairwell hole between the floors
		boolean shell = dx == -12 || dx == 11 || dz == -8 || dz == 7;
		if (shell) {
			int fy = dy % 6;
			boolean window = (fy == 2 || fy == 3) && Math.floorMod(dx, 3) == 0 && dx > -12 && dx < 11 && (dz == -8 || dz == 7);
			return window ? null : m.wall();
		}
		// rows of beds along the north wall, a counter by the door downstairs
		int fy = dy % 6;
		if (fy == 1 && dz >= -7 && dz <= -6 && Math.floorMod(dx, 4) == 0 && dx > -12 && dx < 10) {
			return m.pieces().at(Level7Layout.Piece.METAL_BUNK_BED, Direction.NORTH, dz == -7 ? 0 : 1);
		}
		if (dy == 1 && dz == 4 && dx >= -4 && dx <= -3) return m.pieces().at(Level7Layout.Piece.COFFEE_TABLE, Direction.NORTH, dx + 4);
		return null;
	}

	/** The modernist house on its pontoon (x -6..5, z -4..4), canoes moored round it. */
	private static @Nullable BlockState modernHouse(Palette m, int dx, int y, int dz, int lx, int lz, Level7Layout.ExitSite site) {
		int base = Level7Layout.SEA_TOP;
		if (y == base && Math.abs(dx) <= 9 && Math.abs(dz) <= 7) {
			var canoes = java.util.List.of(
					new Level7Layout.Placed(Level7Layout.Piece.BROKEN_SKIFF, site.x() - 7, base, site.z() - 6, Direction.NORTH),
					new Level7Layout.Placed(Level7Layout.Piece.BROKEN_SKIFF, site.x() + 2, base, site.z() - 6, Direction.NORTH),
					new Level7Layout.Placed(Level7Layout.Piece.BROKEN_SKIFF, site.x() + 7, base, site.z() - 3, Direction.EAST),
					new Level7Layout.Placed(Level7Layout.Piece.BROKEN_SKIFF, site.x() - 8, base, site.z() + 4, Direction.EAST),
					new Level7Layout.Placed(Level7Layout.Piece.BROKEN_SKIFF, site.x() + 4, base, site.z() + 6, Direction.NORTH));
			BlockState canoe = piece(m, canoes, lx, y, lz);
			if (canoe != null) return canoe;
		}
		if (dx < -6 || dx > 5 || dz < -4 || dz > 4 || y < base || y > base + 6) {
			return y == base + 6 && dx >= -7 && dx <= 6 && dz >= -5 && dz <= 5 ? m.slab() : null; // the roof's overhang
		}
		if (y == base) return m.pieces().at(Level7Layout.Piece.HULL_PLATE, Direction.NORTH, 0); // pontoon
		if (y == base + 1 || y == base + 6) return m.slab();
		if (dx == 0 && dz == 4 && (y == base + 2 || y == base + 3)) return m.pieces().at(Level7Layout.Piece.MODERN_DOOR, Direction.SOUTH, y - base - 2);
		boolean shell = dx == -6 || dx == 5 || dz == -4 || dz == 4;
		if (!shell) return y == base + 2 && dx == -3 && dz == -2 ? m.pieces().at(Level7Layout.Piece.HOUSE_CHAIR, Direction.SOUTH, 0) : AIR;
		boolean corner = (dx == -6 || dx == 5) && (dz == -4 || dz == 4);
		return corner || y == base + 5 || dz == -4 ? QUARTZ : GLASS; // glass walls south, east and west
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
			BlockState prop = piece(m, Level7Layout.ledgeProps(l), lx, y, lz);
			if (prop != null) return prop;
		}
		long h = columnHash(seed ^ 0xF4A6L ^ y * 0x2545F4914F6CDD1DL, x, z);
		boolean midnight = l.kind() == Level7Layout.LedgeKind.MIDNIGHT;
		if (midnight && y == ledge + 1 && Math.floorMod(h, 4) == 1) return m.pieces().at(Level7Layout.Piece.CARPET_FIBER, Direction.NORTH, 0);
		boolean lying = y == ledge + 1 && Math.floorMod(h, midnight ? 11 : 7) == 0;
		boolean drifting = !midnight && y > l.top() + 3 && Math.floorMod(h, 160) == 0;
		return lying || drifting ? m.pieces().at(Level7Layout.Piece.BONE_FRAGMENTS, Direction.NORTH, 0) : null;
	}

	private static @Nullable BlockState gravityBoat(Palette m, long seed, int x, int y, int z, int lx, int lz) {
		var g = Level7Layout.gravityZone(seed, Level7Layout.regionCoord(x), Level7Layout.regionCoord(z));
		if (g == null) return null;
		return piece(m, Level7Layout.sidewaysBoats(g), lx, y, lz);
	}

	/** B09 sealed metal cabin: rusted skirt, grate floor, riveted walls, a knee-deep cold pool, roof with the hatch. */
	private static BlockState cabin(Palette m, int lx, int y, int lz) {
		boolean wall = lx == Level7Layout.CABIN_MIN_X || lx == Level7Layout.CABIN_MAX_X
				|| lz == Level7Layout.CABIN_MIN_Z || lz == Level7Layout.CABIN_MAX_Z;
		if (y < Level7Layout.CABIN_FLOOR_Y) return wall ? m.pieces().at(Level7Layout.Piece.HULL_PLATE, Direction.NORTH, 0) : WATER;
		BlockState piece = piece(m, Level7Layout.CABIN_PIECES, lx, y, lz);
		if (piece != null) return piece;
		if (y == Level7Layout.CABIN_FLOOR_Y) {
			return m.pieces().at(wall ? Level7Layout.Piece.HULL_PLATE : Level7Layout.Piece.HULL_GRATE, Direction.NORTH, 0);
		}
		if (y == Level7Layout.CABIN_ROOF_Y) return m.pieces().at(Level7Layout.Piece.HULL_PLATE, Direction.NORTH, 0);
		if (wall) return m.pieces().at(Level7Layout.Piece.RIVET_WALL, Direction.NORTH, 0);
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
