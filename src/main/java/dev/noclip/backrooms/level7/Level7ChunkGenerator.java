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
				case TAR_ALTAR -> Level7Blocks.TAR_ALTAR;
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
				case TAR_WALL -> Level7Blocks.TAR_FURNITURE_WALL.defaultBlockState();
				case TAR_TORCH -> Level7Blocks.TAR_TORCH.defaultBlockState();
				case GRAVITY_WATER -> Level7Blocks.GRAVITY_WATER.defaultBlockState().setValue(Level7GravityWaterBlock.PULL, facing);
				case GLITCH_SHARD -> Level7Blocks.GLITCH_SHARD.defaultBlockState();
				case BONE_FRAGMENTS -> Level7Blocks.BONE_FRAGMENTS.defaultBlockState();
				case CARPET_FIBER -> Level7Blocks.CARPET_FIBER.defaultBlockState();
				case BUBBLE_VENT -> Level7Blocks.BUBBLE_VENT.defaultBlockState();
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

	static BlockState blockAt(Palette m, long seed, int x, int y, int z) {
		if (y <= Level7Layout.MIN_Y) return BEDROCK;
		int lx = Level7Layout.localCoord(x);
		int lz = Level7Layout.localCoord(z);
		boolean start = Level7Layout.isStartRegion(x, z);
		int seabed = Level7Layout.seabedY(seed, x, z);

		if (start && lx == Level7Layout.LADDER_X && lz == Level7Layout.LADDER_Z && y > seabed && y <= Level7Layout.SLAB_Y) {
			// B07 rope ladder hanging from the threshold down to the shelf.
			return m.ladder().setValue(BlockStateProperties.WATERLOGGED, y <= Level7Layout.SEA_TOP);
		}
		if (start && Level7Layout.inCabin(lx, lz) && y >= Level7Layout.CABIN_SKIRT_Y && y <= Level7Layout.CABIN_ROOF_Y) {
			return cabin(m, lx, y, lz);
		}
		if (start && Level7Layout.inLevel8Cave(lx, y, lz)) return cave(seed, x, y, z, lx, lz);
		if (!start && y < 40) {
			// B14 eroded bones half-sunk in the abyss floor
			BlockState bone = piece(m, Level7Layout.abyssBones(seed, Level7Layout.regionCoord(x), Level7Layout.regionCoord(z)), lx, y, lz);
			if (bone != null) return bone;
		}
		if (y > Level7Layout.SEA_TOP) {
			Direction pull = Level7Layout.gravityPull(seed, x, y, z);
			if (pull != null) return m.pieces().at(Level7Layout.Piece.GRAVITY_WATER, pull, 0);
			BlockState boat = gravityBoat(m, seed, x, y, z, lx, lz);
			if (boat != null) return boat;
		} else if (y > seabed && Level7Layout.inSeam(seed, x, y, z)) {
			// the seam: little pockets of nothing and overlapping glowing triangles in the water
			long h = columnHash(seed ^ y * 0x2545F4914F6CDD1DL, x, z);
			if (Math.floorMod(h, 23) == 0) return AIR;
			if (Math.floorMod(h, 37) == 0) return m.pieces().at(Level7Layout.Piece.GLITCH_SHARD, Direction.NORTH, 0);
			return WATER;
		}
		int islandTop = Level7Layout.islandTop(seed, x, z);
		if (islandTop != Integer.MIN_VALUE && y > seabed) {
			if (y <= islandTop) {
				// wet tide rock in the splash band, scorched basalt above and below
				return y >= Level7Layout.SEA_TOP - 1 && y <= Level7Layout.SEA_TOP + 2 ? m.tideRock() : m.basalt();
			}
			if (islandTop >= Level7Layout.SURFACE_Y) {
				BlockState on = onIsland(m, seed, x, y, z, lx, lz, islandTop);
				if (on != null) return on;
			}
		}
		int ledge = Level7Layout.ledgeTop(seed, x, z);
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
	 * B05 light shafts where the sea is open to the sky: under the porch hole, in a broken ring around the slab's rim
	 * and, rarely, as a lone column in the open sea (the ship's dome adds its own in B22).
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
		return depth < 20 && Math.floorMod(columnHash(seed, x, z), 700) == 0 && Level7Layout.islandTop(seed, x, z) == Integer.MIN_VALUE;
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

	/** B10: the litter on an island, and on the start region's island the Fortress of Submission. */
	private static @Nullable BlockState onIsland(Palette m, long seed, int x, int y, int z, int lx, int lz, int islandTop) {
		var is = Level7Layout.island(seed, Level7Layout.regionCoord(x), Level7Layout.regionCoord(z));
		if (is == null) return null;
		if (is.fortress() && lx >= Level7Layout.FORT_MIN_X && lx <= Level7Layout.FORT_MAX_X
				&& lz >= Level7Layout.FORT_MIN_Z && lz <= Level7Layout.FORT_MAX_Z) {
			if (Level7Layout.fortWall(lx, y, lz)) return m.pieces().at(Level7Layout.Piece.TAR_WALL, Direction.NORTH, 0);
			return piece(m, Level7Layout.FORT_PIECES, lx, y, lz);
		}
		if (y != islandTop + 1) return null;
		for (var p : Level7Layout.islandLitter(seed, is)) {
			if (p.x() == lx && p.z() == lz) return m.pieces().at(p.piece(), p.facing(), 0);
		}
		return null;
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
