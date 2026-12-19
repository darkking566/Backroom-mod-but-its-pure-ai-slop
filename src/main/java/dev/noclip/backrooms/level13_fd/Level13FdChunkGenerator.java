package dev.noclip.backrooms.level13_fd;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.LandmarkKind;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.LandmarkPlacement;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.SpaceKind;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Chunk generator for Level 13_fd ("The Illusion Greenhouse",
 * docs/5-樓層/019c-Level13_fd-幻境溫室.md).
 *
 * <p>B02 builds the floating, pillarless greenhouse skeleton at {@code y = 128} across all six
 * space kinds using vanilla stand-in blocks so unit tests run without a bootstrapped registry.
 * B04/B05 will replace these stand-ins with {@code l13f_*} labPBR blocks and indestructible glass.
 */
public final class Level13FdChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level13FdChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level13FdChunkGenerator::new, generator -> generator.biomeSource);

	static final BlockState AIR = Blocks.AIR.defaultBlockState();
	static final BlockState GLASS = Blocks.GLASS.defaultBlockState();
	static final BlockState FRAME_WHITE = Blocks.QUARTZ_PILLAR.defaultBlockState();
	static final BlockState SUB_WHITE = Blocks.CONCRETE.white().defaultBlockState();
	static final BlockState SUB_STONE = Blocks.STONE_BRICKS.defaultBlockState();
	static final BlockState FLOOR_COBBLESTONE = Blocks.COBBLESTONE.defaultBlockState();
	static final BlockState FLOOR_ANDESITE = Blocks.ANDESITE.defaultBlockState();
	static final BlockState FLOOR_MOSSY = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
	static final BlockState FLOOR_DIORITE = Blocks.POLISHED_DIORITE.defaultBlockState();
	static final BlockState FLOOR_SMOOTH = Blocks.SMOOTH_STONE.defaultBlockState();
	static final BlockState FLOOR_OAK = Blocks.OAK_PLANKS.defaultBlockState();
	static final BlockState SOIL_PODZOL = Blocks.PODZOL.defaultBlockState();
	static final BlockState SOIL_COARSE = Blocks.COARSE_DIRT.defaultBlockState();

	static final BlockState WALL_WOOD = Blocks.OAK_PLANKS.defaultBlockState();
	static final BlockState WALL_SPRUCE = Blocks.SPRUCE_PLANKS.defaultBlockState();
	static final BlockState LOG_BIRCH = Blocks.STRIPPED_BIRCH_LOG.defaultBlockState();
	static final BlockState WALL_OUTPOST = Blocks.CONCRETE.gray().defaultBlockState();
	static final BlockState SANDBAG = Blocks.SANDSTONE.defaultBlockState();
	static final BlockState BARS = Blocks.IRON_BARS.defaultBlockState();

	static final BlockState TABLE_CLOTH = Blocks.WOOL.white().defaultBlockState();
	static final BlockState PLATE_STANDIN = Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE.defaultBlockState();
	static final BlockState SHELF_SLAB = Blocks.BIRCH_SLAB.defaultBlockState();
	static final BlockState CHAIR_N = Blocks.BIRCH_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
	static final BlockState CHAIR_S = Blocks.BIRCH_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
	static final BlockState CHAIR_E = Blocks.BIRCH_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
	static final BlockState CHAIR_W = Blocks.BIRCH_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);

	static final BlockState PLANT_FERN = Blocks.FERN.defaultBlockState();
	static final BlockState PLANT_DAISY = Blocks.OXEYE_DAISY.defaultBlockState();
	static final BlockState PLANT_ALLIUM = Blocks.ALLIUM.defaultBlockState();
	static final BlockState PLANT_AZALEA = Blocks.AZALEA.defaultBlockState();
	static final BlockState PLANT_BLOSSOM = Blocks.FLOWERING_AZALEA.defaultBlockState();
	static final BlockState PLANT_ROSE = Blocks.POPPY.defaultBlockState();
	static final BlockState PLANT_HYDRANGEA = Blocks.CORNFLOWER.defaultBlockState();
	static final BlockState PLANT_TALL_FERN = Blocks.LARGE_FERN.defaultBlockState();
	static final BlockState HANGING_VINE_STANDIN = Blocks.VINE.defaultBlockState();
	static final BlockState HANGING_VINE_UPPER_STANDIN = Blocks.WEEPING_VINES_PLANT.defaultBlockState();
	static final BlockState HANGING_VINE_TIP_STANDIN = Blocks.WEEPING_VINES.defaultBlockState();
	static final BlockState HANGING_BASKET_STANDIN = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState();
	static final BlockState FLOWER_ARCH_STANDIN = Blocks.AZALEA_LEAVES.defaultBlockState();
	static final BlockState CURB_STANDIN = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
	static final BlockState PAINTING_STANDIN = Blocks.TERRACOTTA.defaultBlockState();
	static final BlockState COUNTER_STANDIN = Blocks.STRIPPED_OAK_WOOD.defaultBlockState();
	static final BlockState VASE_STANDIN = Blocks.CANDLE.defaultBlockState();
	static final BlockState WATERING_CAN_STANDIN = Blocks.CAULDRON.defaultBlockState();
	static final BlockState CENTERPIECE_STANDIN = Blocks.TORCHFLOWER.defaultBlockState();
	static final BlockState DRAPE_STANDIN = Blocks.COBWEB.defaultBlockState();
	static final BlockState CHAMPAGNE_STANDIN = Blocks.GOLD_BLOCK.defaultBlockState();
	static final BlockState BOILER_STANDIN = Blocks.NETHERITE_BLOCK.defaultBlockState();
	static final BlockState GAUGE_STANDIN = Blocks.TARGET.defaultBlockState();
	static final BlockState PUDDLE_STANDIN = Blocks.ICE.defaultBlockState();
	static final BlockState DRIED_BOUQUET_STANDIN = Blocks.HANGING_ROOTS.defaultBlockState();
	static final BlockState EMPTY_SHELF_STANDIN = Blocks.SCAFFOLDING.defaultBlockState();
	static final BlockState DEAD_RADIO_STANDIN = Blocks.JUKEBOX.defaultBlockState();
	static final BlockState FOLDED_CHAIR_STANDIN = Blocks.OAK_TRAPDOOR.defaultBlockState();
	static final BlockState SHEET_STACK_STANDIN = Blocks.BOOKSHELF.defaultBlockState();
	static final BlockState POT_EMPTY = Blocks.FLOWER_POT.defaultBlockState();
	static final BlockState POT_FERN = Blocks.POTTED_FERN.defaultBlockState();

	static final BlockState LAMP_SEA = Blocks.SEA_LANTERN.defaultBlockState();
	static final BlockState LAMP_LANTERN = Blocks.LANTERN.defaultBlockState();
	static final BlockState LAMP_LED = Blocks.END_ROD.defaultBlockState();
	static final BlockState LAMP_RED = Blocks.REDSTONE_LAMP.defaultBlockState();
	static final BlockState CHANDELIER_STANDIN = Blocks.GLOWSTONE.defaultBlockState();
	static final BlockState ANCIENT_BARK_STANDIN = Blocks.DARK_OAK_LOG.defaultBlockState();

	static BlockState grandStair(Direction facing, Half half) {
		return Blocks.QUARTZ_STAIRS.defaultBlockState()
				.setValue(StairBlock.FACING, facing)
				.setValue(StairBlock.HALF, half);
	}

	static final BlockState MACHINE_IRON = Blocks.IRON_BLOCK.defaultBlockState();
	static final BlockState MACHINE_FURNACE = Blocks.BLAST_FURNACE.defaultBlockState();
	static final BlockState MACHINE_COPPER = Blocks.RAW_COPPER_BLOCK.defaultBlockState();
	static final BlockState BARREL = Blocks.BARREL.defaultBlockState();
	static final BlockState LECTERN = Blocks.LECTERN.defaultBlockState();
	static final BlockState CHEST = Blocks.CHEST.defaultBlockState();

	Level13FdChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	public static long planSeed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(BackroomsMod.id("level_13_fd_plan")).at(0, 0, 0).nextLong();
	}

	/**
	 * Pure deterministic block query for any world coordinate.
	 * Everything below {@code DECK_Y - 2} (126) and above {@code DECK_Y + 9} (137) is pure air
	 * to preserve the floating, pillarless greenhouse silhouette.
	 */
	public static BlockState blockAt(long seed, int x, int y, int z) {
		int minY = Level13FdPlan.DECK_Y - 2;
		if (y < minY) return AIR;

		int cellX = Level13FdPlan.cellOf(x);
		int cellZ = Level13FdPlan.cellOf(z);
		int dy = y - Level13FdPlan.DECK_Y;
		LandmarkPlacement lm = Level13FdPlan.landmarkAt(seed, cellX, cellZ);
		if (lm != null) {
			if (dy > lm.kind().maxDy) return AIR;
			return Level13FdLandmarks.blockAt(seed, lm, x - lm.minBlockX(), dy, z - lm.minBlockZ());
		}

		int maxY = Level13FdPlan.DECK_Y + 9;
		if (y > maxY) return AIR;

		int lx = Level13FdPlan.localOf(x);
		int lz = Level13FdPlan.localOf(z);
		SpaceKind kind = Level13FdPlan.spaceAt(seed, cellX, cellZ);
		int variant = Level13FdPlan.spaceVariant(seed, cellX, cellZ);

		BlockState special = switch (kind) {
			case CORRIDOR -> AIR;
			case BANQUET -> banquetBlock(seed, cellX, cellZ, lx, lz, dy, variant);
			case MACHINE_WALL -> machineWallBlock(seed, cellX, cellZ, lx, lz, dy, variant);
			case SKY_BRIDGE -> skyBridgeBlock(seed, cellX, cellZ, lx, lz, dy, variant);
			case FLOWER_SHOP -> flowerShopBlock(seed, cellX, cellZ, lx, lz, dy, variant);
			case GHOST_OUTPOST -> ghostOutpostBlock(seed, cellX, cellZ, lx, lz, dy, variant);
		};
		if (special != AIR) return special;

		// Only fill connecting cross corridors outside the central footprint of special rooms
		if (kind != SpaceKind.CORRIDOR && isInsideSpecialFootprint(kind, lx, lz)) {
			return AIR;
		}
		return corridorBlock(seed, cellX, cellZ, lx, lz, dy, kind == SpaceKind.CORRIDOR ? variant : 0);
	}

	private static boolean isInsideSpecialFootprint(SpaceKind kind, int lx, int lz) {
		return switch (kind) {
			case BANQUET -> lx >= 10 && lx <= 22 && lz >= 7 && lz <= 25;
			case MACHINE_WALL -> lx >= 9 && lx <= 23 && lz >= 9 && lz <= 23;
			case FLOWER_SHOP, GHOST_OUTPOST -> lx >= 11 && lx <= 21 && lz >= 11 && lz <= 21;
			case SKY_BRIDGE -> (lx >= 13 && lx <= 19 && lz >= 4 && lz <= 27)
					|| (lz >= 13 && lz <= 19 && lx >= 4 && lx <= 27);
			case CORRIDOR -> false;
		};
	}

	/**
	 * 7-block-wide cross glasshouse corridor (13..19) with 3 variants:
	 * V0 = classic lush planter corridor, V1 = dense wedding floral archways & hanging vines,
	 * V2 = mid-corridor 2-block side viewing alcoves with window-facing seats.
	 */
	static BlockState corridorBlock(long seed, int cellX, int cellZ, int lx, int lz, int dy, int variant) {
		boolean inAlcoveNS = variant == 2 && (lx == 11 || lx == 12 || lx == 20 || lx == 21)
				&& ((lz >= 6 && lz <= 9) || (lz >= 23 && lz <= 26));
		boolean inAlcoveEW = variant == 2 && (lz == 11 || lz == 12 || lz == 20 || lz == 21)
				&& ((lx >= 6 && lx <= 9) || (lx >= 23 && lx <= 26));
		if (inAlcoveNS || inAlcoveEW) {
			return corridorAlcoveBlock(lx, lz, dy, inAlcoveNS);
		}
		boolean inEW = lz >= 13 && lz <= 19;
		boolean inNS = lx >= 13 && lx <= 19;
		if (!inEW && !inNS) return AIR;

		boolean edgeEW = inEW && !inNS && (lz == 13 || lz == 19);
		boolean edgeNS = inNS && !inEW && (lx == 13 || lx == 19);
		boolean outerCorner = (lx == 13 || lx == 19) && (lz == 13 || lz == 19);
		boolean centerAxis = (inEW && lz >= 15 && lz <= 17) || (inNS && lx >= 15 && lx <= 17);
		boolean inPlanter = !edgeEW && !edgeNS && !outerCorner && !centerAxis;
		boolean innerCorner = (lx == 14 || lx == 18) && (lz == 14 || lz == 18);
		boolean rib = (inEW && !inNS && Math.floorMod(lx, 4) == 0)
				|| (inNS && !inEW && Math.floorMod(lz, 4) == 0)
				|| outerCorner;
		boolean alcoveOpening = variant == 2 && (
				(edgeNS && ((lz >= 7 && lz <= 8) || (lz >= 24 && lz <= 25)))
				|| (edgeEW && ((lx >= 7 && lx <= 8) || (lx >= 24 && lx <= 25))));
		int wx = cellX * 32 + lx;
		int wz = cellZ * 32 + lz;

		// Pillarless 2-block structural underdeck
		if (dy == -2) return SUB_STONE;
		if (dy == -1) return SUB_WHITE;

		// Floor slab (dy == 0)
		if (dy == 0) {
			if (edgeEW || edgeNS || outerCorner) return alcoveOpening ? FLOOR_SMOOTH : FRAME_WHITE;
			if (centerAxis) return unevenStone(seed, cellX, cellZ, lx, lz);
			int pad = Level13FdPlan.hashBucket(seed, wx, 1, wz, 20);
			if (innerCorner || rib || pad == 5) return CURB_STANDIN;
			int h = Level13FdPlan.hashBucket(seed, wx, 0, wz, 10);
			return h < 7 ? SOIL_PODZOL : SOIL_COARSE;
		}

		// Outer glass & white steel side walls (dy 1..4); open doorway into V2 viewing alcoves
		if (edgeEW || edgeNS || outerCorner) {
			if (alcoveOpening && dy >= 1 && dy <= 4) return AIR;
			if (dy >= 1 && dy <= 5) return rib ? FRAME_WHITE : GLASS;
			return AIR;
		}

		// Stepped arch glass roof (dy 5..6)
		if (dy == 5) {
			if (inPlanter) return rib ? FRAME_WHITE : GLASS;
			if ((inEW && (lz == 15 || lz == 17)) || (inNS && (lx == 15 || lx == 17))) {
				return rib ? FRAME_WHITE : GLASS;
			}
			if (lx == 16 && lz == 16) return LAMP_SEA;
			if ((inEW && !inNS && lz == 16 && Math.floorMod(lx, 4) == 2)
					|| (inNS && !inEW && lx == 16 && Math.floorMod(lz, 4) == 2)) {
				return LAMP_LED;
			}
			if (variant == 1) {
				if ((inEW && !inNS && lz == 16 && Math.floorMod(lx, 4) == 0)
						|| (inNS && !inEW && lx == 16 && Math.floorMod(lz, 4) == 0)) {
					return (Math.floorMod(inEW ? lx : lz, 8) == 0) ? FLOWER_ARCH_STANDIN : HANGING_BASKET_STANDIN;
				}
			} else {
				if ((inEW && !inNS && lz == 16 && Math.floorMod(lx, 8) == 0)
						|| (inNS && !inEW && lx == 16 && Math.floorMod(lz, 8) == 0)) {
					return (Math.floorMod(inEW ? lx : lz, 16) == 0) ? FLOWER_ARCH_STANDIN : HANGING_BASKET_STANDIN;
				}
			}
			return AIR;
		}
		if (dy == 6) {
			if ((inEW && lz >= 15 && lz <= 17) || (inNS && lx >= 15 && lx <= 17)) {
				boolean archRib = rib && ((inEW && (lz == 15 || lz == 17)) || (inNS && (lx == 15 || lx == 17)));
				return archRib ? FRAME_WHITE : GLASS;
			}
			return AIR;
		}

		// Interior lush planter strips & inward-facing folding chairs
		if (dy == 1 && inPlanter) {
			if (alcoveOpening) return AIR;
			if (innerCorner) return PLANT_TALL_FERN;
			int pad = Level13FdPlan.hashBucket(seed, wx, 1, wz, 20);
			if (rib || pad == 5) {
				if (Level13FdPlan.hashBucket(seed, wx, 11, wz, 3) == 0) {
					return (inEW && !inNS) ? (lz == 14 ? CHAIR_S : CHAIR_N) : (lx == 14 ? CHAIR_E : CHAIR_W);
				}
				return AIR;
			}
			int f = Level13FdPlan.hashBucket(seed, wx, 13, wz, 11);
			// Leave ~27% open soil pockets so PLANTER_DEEP naturally exposes air above for Phyllodoce spawns
			return switch (f) {
				case 0, 1 -> PLANT_ROSE;
				case 2, 3 -> PLANT_HYDRANGEA;
				case 4 -> PLANT_TALL_FERN;
				case 5 -> PLANT_ALLIUM;
				case 6, 7 -> POT_FERN;
				default -> AIR;
			};
		}

		// Hanging emerald vines draped along planter eaves (varied 1- or 2-block length; denser in V1 wedding gallery)
		int vineMod = variant == 1 ? 2 : 4;
		if (inPlanter && !rib && !innerCorner && (dy == 4 || dy == 3)) {
			boolean hasVine = Level13FdPlan.hashBucket(seed, wx, 4, wz, vineMod) == 0;
			if (hasVine) {
				boolean longVine = Level13FdPlan.hashBucket(seed, wx, 41, wz, 10) < (variant == 1 ? 5 : 4);
				if (dy == 4) return longVine ? HANGING_VINE_UPPER_STANDIN : HANGING_VINE_STANDIN;
				if (longVine) return HANGING_VINE_TIP_STANDIN;
			}
		}
		return AIR;
	}

	/** 2-block-deep side glass viewing alcove for CORRIDOR V2 (invites lingering gaze toward Plan C mirages). */
	private static BlockState corridorAlcoveBlock(int lx, int lz, int dy, boolean nsSide) {
		if (dy == -2) return SUB_STONE;
		if (dy == -1) return SUB_WHITE;
		boolean outerGlass = nsSide
				? (lx == 11 || lx == 21 || lz == 6 || lz == 9 || lz == 23 || lz == 26)
				: (lz == 11 || lz == 21 || lx == 6 || lx == 9 || lx == 23 || lx == 26);
		boolean cornerPost = nsSide
				? ((lx == 11 || lx == 21) && (lz == 6 || lz == 9 || lz == 23 || lz == 26))
				: ((lz == 11 || lz == 21) && (lx == 6 || lx == 9 || lx == 23 || lx == 26));
		if (dy == 0) return outerGlass ? FRAME_WHITE : FLOOR_DIORITE;
		if (outerGlass) {
			if (dy >= 1 && dy <= 4) return cornerPost ? FRAME_WHITE : GLASS;
			return dy == 5 ? FRAME_WHITE : AIR;
		}
		if (dy == 5) return GLASS;
		if (dy == 1) {
			if (nsSide) {
				if (lz == 7 || lz == 24) return lx < 16 ? CHAIR_W : CHAIR_E;
				if (lz == 8 || lz == 25) return PLANT_TALL_FERN;
			} else {
				if (lx == 7 || lx == 24) return lz < 16 ? CHAIR_N : CHAIR_S;
				if (lx == 8 || lx == 25) return PLANT_TALL_FERN;
			}
		}
		return AIR;
	}

	/**
	 * Large event banquet hall (lx 10..22, lz 7..25) with 3 variants:
	 * V0 = wedding long table + floral candelabras + silk drapes,
	 * V1 = 4 cocktail round tables + champagne pyramid stands,
	 * V2 = messy post-party hall with tipped folded chairs & scattered blooms.
	 */
	private static BlockState banquetBlock(long seed, int cellX, int cellZ, int lx, int lz, int dy, int variant) {
		if (lx < 10 || lx > 22 || lz < 7 || lz > 25) return AIR;
		boolean onXWall = lx == 10 || lx == 22;
		boolean onZWall = lz == 7 || lz == 25;
		boolean doorX = onXWall && lz >= 15 && lz <= 17 && dy >= 1 && dy <= 4;
		boolean doorZ = onZWall && lx >= 15 && lx <= 17 && dy >= 1 && dy <= 4;
		boolean framePost = (lx == 10 || lx == 22) && (Math.floorMod(lz, 4) == 0 || lz == 7 || lz == 25)
				|| (lz == 7 || lz == 25) && (Math.floorMod(lx, 4) == 0 || lx == 10 || lx == 22);

		if (dy == -2) return SUB_STONE;
		if (dy == -1) return SUB_WHITE;
		if (dy == 0) {
			boolean cornerPlanter = (lx == 11 || lx == 21) && (lz == 8 || lz == 24);
			if (cornerPlanter) return SOIL_PODZOL;
			boolean cornerCurb = ((lx == 11 || lx == 21) && (lz == 9 || lz == 23))
					|| ((lx == 12 || lx == 20) && (lz == 8 || lz == 24));
			if (cornerCurb) return CURB_STANDIN;
			return (Math.floorMod(lx + lz, 2) == 0) ? FLOOR_DIORITE : FLOOR_SMOOTH;
		}
		if (doorX || doorZ) return AIR;

		if (onXWall || onZWall) {
			if (dy >= 1 && dy <= 5) return framePost ? FRAME_WHITE : GLASS;
			if (dy == 6) return FRAME_WHITE;
			return AIR;
		}

		// Vaulted skylight roof (dy 6..8) + V0 silk drape canopies at dy 5
		if (dy == 5 && variant == 0 && lx >= 13 && lx <= 19 && (lz == 12 || lz == 16 || lz == 20)) {
			return DRAPE_STANDIN;
		}
		// Perimeter eaves vines along side glass bays (varied 1- or 2-block drop, away from drapes & lamps)
		if ((dy == 5 || dy == 4) && (lx == 11 || lx == 21) && lz >= 10 && lz <= 22 && (lz < 15 || lz > 17)) {
			int wx = cellX * 32 + lx;
			int wz = cellZ * 32 + lz;
			if (Level13FdPlan.hashBucket(seed, wx, 5, wz, 4) == 0) {
				boolean longVine = Level13FdPlan.hashBucket(seed, wx, 45, wz, 20) < 9;
				if (dy == 5) return longVine ? HANGING_VINE_UPPER_STANDIN : HANGING_VINE_STANDIN;
				if (longVine) return HANGING_VINE_TIP_STANDIN;
			}
		}
		if (dy == 6) {
			if (lx == 11 || lx == 21 || lz == 8 || lz == 24) return framePost ? FRAME_WHITE : GLASS;
			if (lx == 16 && (lz == 12 || lz == 16 || lz == 20)) {
				return (variant == 2 && lz == 16) ? AIR : LAMP_SEA;
			}
			return AIR;
		}
		if (dy == 7) {
			if (lx >= 12 && lx <= 20 && lz >= 9 && lz <= 23) {
				boolean arch = lx == 12 || lx == 20 || lz == 9 || lz == 23;
				if (arch) return (Math.floorMod(lx, 4) == 0 || Math.floorMod(lz, 4) == 0) ? FRAME_WHITE : GLASS;
				if (lx == 16 && (lz == 11 || lz == 21)) return variant == 2 ? LAMP_RED : LAMP_LANTERN;
			}
			return AIR;
		}
		if (dy == 8) {
			if (lx >= 13 && lx <= 19 && lz >= 10 && lz <= 22) {
				return (lx == 16 || Math.floorMod(lz, 4) == 0) ? FRAME_WHITE : GLASS;
			}
			return AIR;
		}

		// Corner flora shared by all 3 banquet variants
		if (dy == 1) {
			if ((lx == 11 || lx == 21) && (lz == 8 || lz == 24)) return PLANT_TALL_FERN;
			if ((lx == 12 || lx == 20) && (lz == 10 || lz == 22)) return ((lx + lz) % 4 == 0) ? PLANT_ROSE : PLANT_HYDRANGEA;
		}

		if (variant == 1) {
			// V1: 4 cocktail round tables + central champagne pyramid + pedestal for LORE_PAGE(2) at (16,2,15)
			if (dy == 1) {
				boolean inCocktail = ((lx == 12 || lx == 13 || lx == 19 || lx == 20)
						&& (lz == 12 || lz == 13 || lz == 19 || lz == 20));
				if (inCocktail) return TABLE_CLOTH;
				if (lx == 16 && lz == 15) return TABLE_CLOTH; // supports LORE_PAGE(2)
				if (lx == 16 && (lz == 17 || lz == 19)) return CHAMPAGNE_STANDIN;
				if ((lx == 14 || lx == 18) && (lz == 12 || lz == 20)) return lx == 14 ? CHAIR_W : CHAIR_E;
			}
			if (dy == 2) {
				if ((lx == 12 || lx == 20) && (lz == 12 || lz == 20)) return CENTERPIECE_STANDIN;
				if ((lx == 13 || lx == 19) && (lz == 13 || lz == 19)) return PLATE_STANDIN;
			}
			return AIR;
		}

		// V0 (wedding long table) and V2 (post-party messy hall)
		if (dy == 1) {
			if (lx >= 15 && lx <= 17 && lz >= 12 && lz <= 20) return TABLE_CLOTH;
			if (variant == 2) {
				if ((lx == 14 && lz == 15) || (lx == 19 && lz == 17) || (lx == 14 && lz == 21)) {
					return FOLDED_CHAIR_STANDIN;
				}
				if (lx == 14 && (lz == 12 || lz == 18)) return CHAIR_E;
				if (lx == 18 && (lz == 14 || lz == 20)) return CHAIR_W;
				if ((lx == 13 && lz == 19) || (lx == 19 && lz == 13)) return PLANT_ROSE;
			} else {
				if (lx == 14 && lz >= 12 && lz <= 20 && Math.floorMod(lz, 2) == 0) return CHAIR_E;
				if (lx == 18 && lz >= 12 && lz <= 20 && Math.floorMod(lz, 2) == 0) return CHAIR_W;
			}
		}
		if (dy == 2 && lx >= 15 && lx <= 17 && lz >= 13 && lz <= 19) {
			if (variant == 0 && lx == 16 && (lz == 13 || lz == 17 || lz == 19)) return CENTERPIECE_STANDIN;
			if (variant == 2 && lx == 15 && lz == 15) return PLATE_STANDIN;
			if (variant == 2 && lx == 16 && lz == 18) return VASE_STANDIN;
			if (Level13FdPlan.hashBucket(seed, cellX * 32 + lx, 2, cellZ * 32 + lz, 4) == 0) {
				return PLATE_STANDIN;
			}
		}
		return AIR;
	}

	/**
	 * Blocked machine chamber (lx 13..19, lz 13..19) inside a 3-block wrap-around glass gallery:
	 * V0 = glass-walled structured twin boilers + copper pipes + gauge panel,
	 * V1 = full wood-board sealed chamber with upper steel-grate louver band,
	 * V2 = overheating cooling array with vents & condensation puddles on outer gallery.
	 */
	private static BlockState machineWallBlock(long seed, int cellX, int cellZ, int lx, int lz, int dy, int variant) {
		if (lx < 9 || lx > 23 || lz < 9 || lz > 23) return AIR;
		boolean outerX = lx == 9 || lx == 23;
		boolean outerZ = lz == 9 || lz == 23;
		boolean outerDoorX = outerX && lz >= 15 && lz <= 17 && dy >= 1 && dy <= 4;
		boolean outerDoorZ = outerZ && lx >= 15 && lx <= 17 && dy >= 1 && dy <= 4;
		boolean inCore = lx >= 13 && lx <= 19 && lz >= 13 && lz <= 19;
		boolean coreWall = inCore && (lx == 13 || lx == 19 || lz == 13 || lz == 19);

		if (dy == -2) return SUB_STONE;
		if (dy == -1) return SUB_WHITE;
		if (dy == 0) {
			if (inCore) return FLOOR_ANDESITE;
			return unevenStone(seed, cellX, cellZ, lx, lz);
		}
		if (outerDoorX || outerDoorZ) return AIR;

		if (outerX || outerZ) {
			boolean rib = Math.floorMod(lx, 4) == 0 || Math.floorMod(lz, 4) == 0 || (outerX && outerZ);
			if (dy >= 1 && dy <= 4) return rib ? FRAME_WHITE : GLASS;
			if (dy == 5) return FRAME_WHITE;
			return AIR;
		}
		if (dy == 5) {
			if (inCore) return WALL_WOOD;
			if ((lx == 11 || lx == 21) && (lz == 11 || lz == 21)) return LAMP_SEA;
			return (lx == 16 || lz == 16) ? FRAME_WHITE : GLASS;
		}
		// V2 condensation puddles in outer walkable gallery (never on safeVisitPosition 16,10 or LORE_PAGE 16,11)
		if (variant == 2 && !inCore && dy == 1 && !(lx == 16 && (lz == 10 || lz == 11))) {
			if (Level13FdPlan.hashBucket(seed, cellX * 32 + lx, 22, cellZ * 32 + lz, 9) == 0) {
				return PUDDLE_STANDIN;
			}
		}
		if (inCore && dy >= 1 && dy <= 4) {
			if (coreWall) {
				if ((lx == 13 || lx == 19) && (lz == 13 || lz == 19)) return FRAME_WHITE;
				if (variant == 1) {
					// V1: solid wood boards blocking dy=1..2, upper industrial steel grate louver band at dy=3
					return dy == 3 ? BARS : WALL_WOOD;
				}
				if (variant == 0) {
					// V0: structured glass observation windows + outward-facing gauge panels
					if (dy == 2 && ((lx == 16 && (lz == 13 || lz == 19)) || (lz == 16 && (lx == 13 || lx == 19)))) {
						return GAUGE_STANDIN;
					}
					boolean window = ((lx >= 15 && lx <= 17 && (lz == 13 || lz == 19))
							|| (lz >= 15 && lz <= 17 && (lx == 13 || lx == 19))) && dy >= 2 && dy <= 3;
					return window ? GLASS : WALL_WOOD;
				}
				// V2: cooling gallery with vent grates & glass panels
				if (dy == 2 && (lx == 16 || lz == 16)) return GAUGE_STANDIN;
				return (dy >= 2 && dy <= 3 && ((lx == 15 || lx == 17 || lz == 15 || lz == 17))) ? BARS : (dy == 3 ? GLASS : WALL_WOOD);
			}
			// Structured internal machinery (no random mosaic!)
			if (variant == 2) {
				if (dy >= 1 && dy <= 3 && (lx == 15 || lx == 17)) return MACHINE_FURNACE;
				if (dy == 4 && (lx == 16 || lz == 16)) return MACHINE_COPPER;
				return dy == 3 && lx == 16 && lz == 16 ? LAMP_RED : MACHINE_IRON;
			}
			// V0 & V1: twin boiler cores + parallel copper piping + central red beacon
			if (dy <= 2 && (lx == 15 || lx == 17) && (lz == 15 || lz == 17)) return BOILER_STANDIN;
			if (dy == 3 && (lx == 15 || lx == 17)) return MACHINE_COPPER;
			if (dy == 3 && lx == 16 && lz == 16) return LAMP_RED;
			if (dy == 4 && (lx == 16 || lz == 16)) return MACHINE_COPPER;
			return (lx == 16 && lz == 16 && dy == 2) ? MACHINE_FURNACE : MACHINE_IRON;
		}
		return AIR;
	}

	/**
	 * Suspended glass-floor sky bridge overlooking the empty fog void below {@code y = 128}:
	 * V0 = classic transparent bridge, V1 = cable-stayed steel truss + hanging vines,
	 * V2 = contemplative side seats & tall fern tucked along bridge edge.
	 */
	private static BlockState skyBridgeBlock(long seed, int cellX, int cellZ, int lx, int lz, int dy, int variant) {
		// Flush transition portal frame where 7-block corridor (13..19) meets 5-block bridge (14..18)
		boolean endCapEW = (lx == 4 || lx == 27) && (lz == 13 || lz == 19);
		boolean endCapNS = (lz == 4 || lz == 27) && (lx == 13 || lx == 19);
		if (endCapEW || endCapNS) {
			if (dy == -2) return SUB_STONE;
			if (dy == -1) return SUB_WHITE;
			if (dy >= 0 && dy <= 5) return FRAME_WHITE;
			return AIR;
		}
		boolean inEW = lz >= 14 && lz <= 18 && lx >= 4 && lx <= 27;
		boolean inNS = lx >= 14 && lx <= 18 && lz >= 4 && lz <= 27;
		if (!inEW && !inNS) return AIR;

		boolean glassCenter = (inEW && lz >= 15 && lz <= 17) || (inNS && lx >= 15 && lx <= 17);
		boolean edgeEW = inEW && !inNS && (lz == 14 || lz == 18);
		boolean edgeNS = inNS && !inEW && (lx == 14 || lx == 18);
		boolean outerCorner = (lx == 14 || lx == 18) && (lz == 14 || lz == 18);
		boolean rib = (inEW && !inNS && Math.floorMod(lx, 4) == 0)
				|| (inNS && !inEW && Math.floorMod(lz, 4) == 0)
				|| outerCorner;

		// Hollow out underdeck beneath the center 3 blocks so player looks straight into the fog void
		if (dy == -2 || dy == -1) {
			return glassCenter ? AIR : SUB_WHITE;
		}
		if (dy == 0) {
			return glassCenter ? GLASS : FRAME_WHITE;
		}
		if (edgeEW || edgeNS || outerCorner) {
			if (dy >= 1 && dy <= 4) return rib ? FRAME_WHITE : GLASS;
			if (dy == 5) return FRAME_WHITE;
			if (variant == 1 && dy == 6 && rib) return FRAME_WHITE;
			return AIR;
		}
		if (dy == 5) {
			if (lx == 16 && lz == 16) return LAMP_SEA;
			if (variant == 1 && ((inEW && !inNS && lz == 16 && Math.floorMod(lx, 6) == 2)
					|| (inNS && !inEW && lx == 16 && Math.floorMod(lz, 6) == 2))) {
				return LAMP_LED;
			}
			return ((inEW && lz == 16) || (inNS && lx == 16)) ? (rib ? FRAME_WHITE : GLASS) : GLASS;
		}
		if (variant == 1 && (dy == 4 || dy == 3) && glassCenter && ((inEW && (lz == 15 || lz == 17) && Math.floorMod(lx, 4) == 2)
				|| (inNS && (lx == 15 || lx == 17) && Math.floorMod(lz, 4) == 2))) {
			boolean longVine = Level13FdPlan.hashBucket(seed, cellX * 32 + lx, 43, cellZ * 32 + lz, 5) < 2;
			if (dy == 4) return longVine ? HANGING_VINE_UPPER_STANDIN : HANGING_VINE_STANDIN;
			if (longVine) return HANGING_VINE_TIP_STANDIN;
		}
		if (variant == 2 && dy == 1) {
			if (lx == 15 && lz == 10) return CHAIR_W;
			if (lx == 17 && lz == 22) return CHAIR_E;
			if (lx == 17 && lz == 10) return PLANT_TALL_FERN;
			if (lx == 15 && lz == 22) return PLANT_TALL_FERN;
		}
		return AIR;
	}

	/**
	 * Windowless enclosed blank florist shop (ZERO glass, narrowed 2-block doorways for refuge feel):
	 * V0 = lush floral retail, V1 = wrapping workshop with dried bouquets, V2 = pixelated gallery.
	 */
	private static BlockState flowerShopBlock(long seed, int cellX, int cellZ, int lx, int lz, int dy, int variant) {
		if (lx < 11 || lx > 21 || lz < 11 || lz > 21) return AIR;
		boolean onXWall = lx == 11 || lx == 21;
		boolean onZWall = lz == 11 || lz == 21;
		// Narrowed 2-block framed doorways (15..16) keeping 16 & safeVisitPosition (16.5,129,12.5) open
		boolean doorX = onXWall && lz >= 15 && lz <= 16 && dy >= 1 && dy <= 3;
		boolean doorZ = onZWall && lx >= 15 && lx <= 16 && dy >= 1 && dy <= 3;

		if (dy == -2) return SUB_STONE;
		if (dy == -1) return SUB_WHITE;
		if (dy == 0) return (Math.floorMod(lx + lz, 2) == 0) ? FLOOR_OAK : FLOOR_DIORITE;
		if (doorX || doorZ) return AIR;

		if (onXWall || onZWall) {
			if (dy >= 1 && dy <= 4) {
				if (onXWall && onZWall) return LOG_BIRCH;
				return WALL_SPRUCE;
			}
			if (dy == 5) return LOG_BIRCH;
			return AIR;
		}

		// Fully opaque wooden ceiling (no glass to sky!)
		if (dy == 5) {
			if (lx == 16 && lz == 16) return LAMP_SEA;
			if ((lx == 13 || lx == 19) && (lz == 13 || lz == 19)) return LAMP_LANTERN;
			return WALL_SPRUCE;
		}

		// Interior blank doorway signs mounted flush against solid wooden doorway lintels
		if (dy == 4 && (((lz == 12 || lz == 20) && (lx == 15 || lx == 16))
				|| ((lx == 12 || lx == 20) && (lz == 15 || lz == 16)))) {
			return SUB_WHITE;
		}

		if (variant == 1) {
			// V1: florist wrapping workshop with long work counter & overhead dried bouquets
			if (dy == 4 && ((lx == 14 || lx == 18) && (lz == 14 || lz == 18))) return DRIED_BOUQUET_STANDIN;
			if (dy == 1 && lx >= 14 && lx <= 18 && lz == 16) return COUNTER_STANDIN;
			if (dy == 1 && ((lx == 12 || lx == 20) && (lz == 13 || lz == 19))) return SHELF_SLAB;
			if (dy == 2) {
				if (lx == 14 && lz == 16) return SHEET_STACK_STANDIN;
				if (lx == 15 && lz == 16) return VASE_STANDIN;
				if (lx == 16 && lz == 16) return POT_FERN;
				if (lx == 17 && lz == 16) return WATERING_CAN_STANDIN;
				if (lx == 18 && lz == 16) return SHEET_STACK_STANDIN;
				if ((lx == 12 || lx == 20) && (lz == 13 || lz == 19)) return PLANT_ROSE;
			}
			if (dy == 3 && ((lx == 12 && lz == 19) || (lx == 20 && lz == 13))) return PAINTING_STANDIN;
			return AIR;
		}

		if (variant == 2) {
			// V2: eerie pixelated blank painting gallery with a solitary blooming pedestal
			if (dy == 1 && lx == 16 && lz == 16) return COUNTER_STANDIN;
			if (dy == 2 && lx == 16 && lz == 16) return PLANT_TALL_FERN;
			if (dy == 2 || dy == 3) {
				if ((lx == 12 && (lz == 13 || lz == 18 || lz == 19))
						|| (lx == 20 && (lz == 13 || lz == 14 || lz == 19))
						|| (lz == 12 && (lx == 13 || lx == 19))
						|| (lz == 20 && (lx == 13 || lx == 19))) {
					return PAINTING_STANDIN;
				}
			}
			return AIR;
		}

		// V0: lush floral retail shop
		if (dy == 1) {
			if ((lx == 12 || lx == 20) && lz >= 12 && lz <= 20 && Math.abs(lz - 16) >= 2) return SHELF_SLAB;
			if ((lz == 12 || lz == 20) && lx >= 12 && lx <= 20 && Math.abs(lx - 16) >= 2) return SHELF_SLAB;
			if (lx >= 15 && lx <= 17 && lz == 16) return COUNTER_STANDIN;
		}
		if (dy == 2) {
			if ((lx == 12 && lz == 14) || (lx == 20 && lz == 18)) return SUB_WHITE;
			if ((lx == 12 || lx == 20) && lz >= 12 && lz <= 20 && Math.abs(lz - 16) >= 2) {
				return randomPottedOrFlora(seed, cellX * 32 + lx, cellZ * 32 + lz);
			}
			if ((lz == 12 || lz == 20) && lx >= 12 && lx <= 20 && Math.abs(lx - 16) >= 2) {
				return randomPottedOrFlora(seed, cellX * 32 + lx, cellZ * 32 + lz);
			}
			if (lx == 15 && lz == 16) return VASE_STANDIN;
			if (lx == 16 && lz == 16) return POT_FERN;
			if (lx == 17 && lz == 16) return WATERING_CAN_STANDIN;
		}
		if (dy == 3) {
			if ((lx == 12 && lz == 19) || (lx == 20 && lz == 13)
					|| (lx == 13 && lz == 12) || (lx == 19 && lz == 20)
					|| (lx == 12 && lz == 13) || (lx == 20 && lz == 19)) {
				return PAINTING_STANDIN;
			}
		}
		return AIR;
	}

	/**
	 * Empty unlived-in ghost outpost shell (ZERO beds across all 3 variants):
	 * V0 = checkpoint with sandbags/empty rack/dead radio,
	 * V1 = blank survey observation room with folded chairs & sheet stacks,
	 * V2 = symmetrical cloned empty supply crate depot.
	 */
	private static BlockState ghostOutpostBlock(long seed, int cellX, int cellZ, int lx, int lz, int dy, int variant) {
		if (lx < 11 || lx > 21 || lz < 11 || lz > 21) return AIR;
		boolean onXWall = lx == 11 || lx == 21;
		boolean onZWall = lz == 11 || lz == 21;
		boolean doorX = onXWall && lz >= 15 && lz <= 17 && dy >= 1 && dy <= 3;
		boolean doorZ = onZWall && lx >= 15 && lx <= 17 && dy >= 1 && dy <= 3;

		if (dy == -2) return SUB_STONE;
		if (dy == -1) return SUB_WHITE;
		if (dy == 0) return (Math.floorMod(lx * 3 + lz, 5) == 0) ? FLOOR_MOSSY : FLOOR_ANDESITE;
		if (doorX || doorZ) return AIR;

		if (onXWall || onZWall) {
			if (dy >= 1 && dy <= 4) {
				if (onXWall && onZWall) return MACHINE_IRON;
				if (dy == 2 && (lx == 13 || lx == 19 || lz == 13 || lz == 19)) return BARS;
				return WALL_OUTPOST;
			}
			if (dy == 5) return WALL_OUTPOST;
			return AIR;
		}

		if (dy == 5) {
			if (lx == 16 && lz == 16) return LAMP_RED;
			return WALL_OUTPOST;
		}

		// Wall-mounted blank outpost bulletin boards flush against solid concrete walls beside doorways
		if (dy == 2 && ((lx == 14 && lz == 20) || (lx == 18 && lz == 12))) return SUB_WHITE;

		if (variant == 1) {
			if (dy == 1) {
				if (lx == 14 && lz == 18) return FOLDED_CHAIR_STANDIN;
				if (lx == 19 && lz == 17) return FOLDED_CHAIR_STANDIN;
				if (lx == 13 && lz == 18) return BARREL;
				if (lx == 19 && lz == 13) return CHEST;
			}
			if (dy == 2) {
				if (lx == 13 && lz == 18) return SHEET_STACK_STANDIN;
				if (lx == 19 && lz == 13) return DEAD_RADIO_STANDIN;
			}
			return AIR;
		}

		if (variant == 2) {
			// V2: unnervingly symmetrical cloned empty crate rows
			if (dy == 1) {
				if ((lx == 12 || lx == 20) && (lz == 13 || lz == 18 || lz == 19)) return BARREL;
				if ((lx == 13 || lx == 19) && lz == 13) return EMPTY_SHELF_STANDIN;
			}
			if (dy == 2) {
				if ((lx == 12 || lx == 20) && lz == 13) return CHEST;
			}
			return AIR;
		}

		// V0: abandoned checkpoint shell
		if (dy == 1) {
			if ((lx == 13 || lx == 19) && (lz == 13 || lz == 19)) return SANDBAG;
			if (lx == 12 && lz == 13) return BARREL;
			if (lx == 20 && lz == 13) return EMPTY_SHELF_STANDIN;
			if (lx == 20 && lz == 19) return CHEST;
		}
		if (dy == 2) {
			if (lx == 12 && lz == 13) return DEAD_RADIO_STANDIN;
		}
		return AIR;
	}

	private static BlockState unevenStone(long seed, int cellX, int cellZ, int lx, int lz) {
		int b = Level13FdPlan.hashBucket(seed, cellX * 32 + lx, 0, cellZ * 32 + lz, 10);
		if (b < 4) return FLOOR_COBBLESTONE;
		if (b < 7) return FLOOR_ANDESITE;
		if (b < 9) return SUB_STONE;
		return FLOOR_MOSSY;
	}

	private static BlockState randomFlora(long seed, int wx, int wz) {
		return switch (Level13FdPlan.hashBucket(seed, wx, 1, wz, 5)) {
			case 0 -> PLANT_FERN;
			case 1 -> PLANT_DAISY;
			case 2 -> PLANT_ALLIUM;
			case 3 -> PLANT_AZALEA;
			default -> PLANT_BLOSSOM;
		};
	}

	private static BlockState randomPottedOrFlora(long seed, int wx, int wz) {
		return switch (Level13FdPlan.hashBucket(seed, wx, 2, wz, 7)) {
			case 0 -> POT_FERN;
			case 1 -> PLANT_ROSE;
			case 2 -> PLANT_HYDRANGEA;
			case 3 -> PLANT_TALL_FERN;
			case 4 -> PLANT_ALLIUM;
			case 5 -> VASE_STANDIN;
			default -> WATERING_CAN_STANDIN;
		};
	}

	static String mappedBlockIdForLandmark(BlockState plan, LandmarkKind kind, int gx, int dy, int gz) {
		if (plan.isAir()) return "air";
		if (plan == GLASS) return (kind == LandmarkKind.SKY_RING && dy == 0) ? "l13f_bridge_glass" : "l13f_greenhouse_glass";
		if (plan == SUB_WHITE) {
			if (kind == LandmarkKind.FLORIST_GALLERIA && dy >= 2) return "l13f_blank_sign";
			return (dy == 0) ? "l13f_planter_curb" : "l13f_underdeck_stone";
		}
		if (plan == FLOOR_DIORITE || plan == FLOOR_SMOOTH || (kind == LandmarkKind.FLORIST_GALLERIA && plan == FLOOR_OAK)) {
			return "l13f_banquet_tile";
		}
		return mappedBlockId(plan, SpaceKind.CORRIDOR, gx & 31, dy, gz & 31);
	}

	/**
	 * Pure block-ID mirror of {@link #stateAt} so unit tests can confirm zero vanilla stand-ins
	 * (such as {@code iron_bars}) leak into Level 13_fd without bootstrapping Minecraft registries.
	 */
	static String mappedBlockId(BlockState plan, SpaceKind kind, int lx, int dy, int lz) {
		if (plan.isAir()) return "air";
		if (plan == GLASS) return (kind == SpaceKind.SKY_BRIDGE && dy == 0) ? "l13f_bridge_glass" : "l13f_greenhouse_glass";
		if (plan == FRAME_WHITE) return "l13f_steel_frame";
		if (plan == SUB_STONE) return (dy == 0) ? "l13f_stone_path" : "l13f_underdeck_stone";
		if (plan == SUB_WHITE) {
			if (kind == SpaceKind.FLOWER_SHOP && dy >= 2) return dy == 4 ? "l13f_blank_sign" : "l13f_pixel_price_tag";
			if (kind == SpaceKind.GHOST_OUTPOST && dy == 2) return "l13f_outpost_board";
			return (dy == 0) ? "l13f_planter_curb" : "l13f_underdeck_stone";
		}
		if (plan == CURB_STANDIN) return "l13f_planter_curb";
		if (plan == PAINTING_STANDIN) return "l13f_blank_painting";
		if (plan == COUNTER_STANDIN) return "l13f_shop_counter";
		if (plan == BARS) return "l13f_steel_grate";
		if (plan == VASE_STANDIN) return "l13f_empty_vase";
		if (plan == WATERING_CAN_STANDIN) return "l13f_watering_can";
		if (plan == CENTERPIECE_STANDIN) return "l13f_table_centerpiece";
		if (plan == DRAPE_STANDIN) return "l13f_drape_canopy";
		if (plan == CHAMPAGNE_STANDIN) return "l13f_champagne_stand";
		if (plan == BOILER_STANDIN) return "l13f_boiler_core";
		if (plan == GAUGE_STANDIN) return "l13f_gauge_panel";
		if (plan == PUDDLE_STANDIN) return "l13f_floor_puddle";
		if (plan == DRIED_BOUQUET_STANDIN) return "l13f_dried_bouquet";
		if (plan == EMPTY_SHELF_STANDIN) return "l13f_empty_shelf";
		if (plan == DEAD_RADIO_STANDIN) return "l13f_dead_radio";
		if (plan == FOLDED_CHAIR_STANDIN) return "l13f_folded_chair";
		if (plan == SHEET_STACK_STANDIN) return "l13f_blank_sheet_stack";
		if (plan == FLOOR_COBBLESTONE || plan == FLOOR_ANDESITE || plan == FLOOR_MOSSY) {
			return (kind == SpaceKind.GHOST_OUTPOST && dy == 0) ? "l13f_outpost_floor" : "l13f_stone_path";
		}
		if (plan == FLOOR_DIORITE || plan == FLOOR_SMOOTH || (kind == SpaceKind.FLOWER_SHOP && plan == FLOOR_OAK)) {
			return "l13f_banquet_tile";
		}
		if (plan == SOIL_PODZOL || plan == SOIL_COARSE) return "l13f_planter_soil";
		if (plan == WALL_WOOD) return "l13f_machine_board";
		if (plan == WALL_SPRUCE) return "l13f_shop_wood_wall";
		if (plan == LOG_BIRCH) return "l13f_shop_pillar";
		if (plan == WALL_OUTPOST) return "l13f_outpost_wall";
		if (plan == SANDBAG) return "l13f_sandbag";
		if (plan == TABLE_CLOTH) return "l13f_banquet_table";
		if (plan == PLATE_STANDIN) return "l13f_leftover_plate";
		if (plan == SHELF_SLAB) return "l13f_flower_shelf";
		if (plan == CHAIR_N || plan == CHAIR_S || plan == CHAIR_E || plan == CHAIR_W) return "l13f_event_chair";
		if (plan == PLANT_ALLIUM || plan == PLANT_BLOSSOM) return "l13f_toxic_flora";
		if (plan == PLANT_ROSE) return "l13f_rose_cluster";
		if (plan == PLANT_HYDRANGEA) return "l13f_hydrangea_bush";
		if (plan == PLANT_TALL_FERN) return "l13f_tall_fern";
		if (plan == HANGING_VINE_STANDIN || plan == HANGING_VINE_UPPER_STANDIN || plan == HANGING_VINE_TIP_STANDIN) {
			return "l13f_hanging_vine";
		}
		if (plan == HANGING_BASKET_STANDIN) return "l13f_hanging_basket";
		if (plan == FLOWER_ARCH_STANDIN) return "l13f_flower_arch";
		if (plan == PLANT_AZALEA || plan == PLANT_DAISY || plan == PLANT_FERN || plan == POT_FERN || plan == POT_EMPTY) {
			return "l13f_flower_pot_lush";
		}
		if (plan == MACHINE_IRON) return "l13f_machine_casing";
		if (plan == MACHINE_FURNACE) return "l13f_machine_vent";
		if (plan == MACHINE_COPPER) return "l13f_machine_pipe";
		if (plan == BARREL || plan == CHEST) return "l13f_outpost_crate";
		if (plan == LECTERN) return "l13f_outpost_board";
		if (plan == LAMP_LED) return "l13f_led_string";
		if (plan == LAMP_SEA || plan == LAMP_LANTERN || plan == LAMP_RED) return "l13f_greenhouse_lamp";
		if (plan == CHANDELIER_STANDIN) return "l13f_crystal_chandelier";
		if (plan == ANCIENT_BARK_STANDIN) return "l13f_ancient_bark";
		if (plan.is(Blocks.QUARTZ_STAIRS)) return "l13f_grand_stair";
		return "vanilla:" + plan.getBlock().getDescriptionId();
	}

	/**
	 * Live worldgen block state mapping all vanilla stand-ins from {@link #blockAt} to
	 * {@code l13f_*} labPBR blocks, four-state lamps, lore pages, and exit carriers.
	 */
	public static BlockState stateAt(long seed, int x, int y, int z) {
		BlockState plan = blockAt(seed, x, y, z);
		if (plan.isAir()) return plan;

		int cellX = Level13FdPlan.cellOf(x);
		int cellZ = Level13FdPlan.cellOf(z);
		int lx = Level13FdPlan.localOf(x);
		int lz = Level13FdPlan.localOf(z);
		int dy = y - Level13FdPlan.DECK_Y;
		LandmarkPlacement lm = Level13FdPlan.landmarkAt(seed, cellX, cellZ);
		SpaceKind kind = Level13FdPlan.spaceAt(seed, cellX, cellZ);

		if (lm != null) {
			int gx = x - lm.minBlockX();
			int gz = z - lm.minBlockZ();
			if (plan == GLASS) {
				return (lm.kind() == LandmarkKind.SKY_RING && dy == 0)
						? Level13FdBlocks.BRIDGE_GLASS.defaultBlockState()
						: Level13FdBlocks.GREENHOUSE_GLASS.defaultBlockState();
			}
			if (plan == SUB_WHITE) {
				if (lm.kind() == LandmarkKind.FLORIST_GALLERIA && dy >= 2) {
					Direction f = landmarkWallFacing(gx, gz);
					return Level13FdBlocks.BLANK_SIGN.defaultBlockState().setValue(Level13FdPropBlock.FACING, f);
				}
				return (dy == 0) ? Level13FdBlocks.PLANTER_CURB.defaultBlockState()
						: Level13FdBlocks.UNDERDECK_STONE.defaultBlockState();
			}
			if (plan == PAINTING_STANDIN) {
				return Level13FdBlocks.BLANK_PAINTING.defaultBlockState()
						.setValue(Level13FdPropBlock.FACING, landmarkWallFacing(gx, gz));
			}
			if (plan == SHELF_SLAB) {
				return Level13FdBlocks.FLOWER_SHELF.defaultBlockState()
						.setValue(Level13FdPropBlock.FACING, landmarkWallFacing(gx, gz));
			}
			if (plan == EMPTY_SHELF_STANDIN) {
				return Level13FdBlocks.EMPTY_SHELF.defaultBlockState()
						.setValue(Level13FdPropBlock.FACING, landmarkWallFacing(gx, gz));
			}
			if (plan == COUNTER_STANDIN) {
				Direction f = (gx < 32) ? Direction.EAST : Direction.WEST;
				return Level13FdBlocks.SHOP_COUNTER.defaultBlockState().setValue(Level13FdPropBlock.FACING, f);
			}
			if (plan == CHANDELIER_STANDIN) return Level13FdBlocks.CRYSTAL_CHANDELIER.defaultBlockState();
			if (plan == ANCIENT_BARK_STANDIN) return Level13FdBlocks.ANCIENT_BARK.defaultBlockState();
			if (plan.is(Blocks.QUARTZ_STAIRS)) {
				return Level13FdBlocks.GRAND_STAIR.defaultBlockState()
						.setValue(StairBlock.FACING, plan.getValue(StairBlock.FACING))
						.setValue(StairBlock.HALF, plan.getValue(StairBlock.HALF));
			}
			if (plan == FLOOR_DIORITE || plan == FLOOR_SMOOTH || (lm.kind() == LandmarkKind.FLORIST_GALLERIA && plan == FLOOR_OAK)) {
				return Level13FdBlocks.BANQUET_TILE.defaultBlockState();
			}
		} else {
			// Guaranteed Level 1 escape stone anomaly inside every 4x4 cell region (5-15 min explore ring)
			if (kind == SpaceKind.CORRIDOR && dy == 0 && lx == 16 && lz == 24) {
				boolean regionPick = Math.floorMod(cellX, 4) == 1 && Math.floorMod(cellZ, 4) == 1;
				if (regionPick) return Level13FdBlocks.STONE_PATH_ANOMALY.defaultBlockState();
			}
			// Rare roof breach (-13 exit carrier) on sky bridges/corridors outside origin
			if (kind == SpaceKind.CORRIDOR && Math.abs(cellX) + Math.abs(cellZ) >= 3 && dy == 6 && lx == 16 && lz == 20
					&& Level13FdPlan.hashBucket(seed, cellX, 6, cellZ, 18) == 0) {
				return Level13FdBlocks.ROOF_BREACH.defaultBlockState();
			}
			// Rare white luminous threshold (Level 14 exit carrier) in distant banquet halls
			if (kind == SpaceKind.BANQUET && dy == 0 && lx == 16 && lz == 24
					&& Level13FdPlan.hashBucket(seed, cellX, 14, cellZ, 8) == 0) {
				return Level13FdBlocks.WHITE_THRESHOLD.defaultBlockState();
			}
			// Place 3 rewritten lore pages deterministically in Banquet, Machine Wall bypass, and Ghost Outpost
			if (dy == 2 && kind == SpaceKind.BANQUET && lx == 16 && lz == 15) {
				return Level13FdBlocks.LORE_PAGE.defaultBlockState().setValue(Level13FdBlocks.LorePageBlock.VARIANT, 2);
			}
			if (dy == 1 && kind == SpaceKind.MACHINE_WALL && lx == 16 && lz == 11) {
				return Level13FdBlocks.LORE_PAGE.defaultBlockState().setValue(Level13FdBlocks.LorePageBlock.VARIANT, 0);
			}
			if (dy == 1 && kind == SpaceKind.GHOST_OUTPOST && lx == 15 && lz == 19) {
				return Level13FdBlocks.LORE_PAGE.defaultBlockState().setValue(Level13FdBlocks.LorePageBlock.VARIANT, 1);
			}
		}

		// Direct stand-in mappings
		if (plan == GLASS) {
			return (kind == SpaceKind.SKY_BRIDGE && dy == 0)
					? Level13FdBlocks.BRIDGE_GLASS.defaultBlockState()
					: Level13FdBlocks.GREENHOUSE_GLASS.defaultBlockState();
		}
		if (plan == FRAME_WHITE) return Level13FdBlocks.STEEL_FRAME.defaultBlockState();
		if (plan == SUB_STONE) {
			return (dy == 0) ? Level13FdBlocks.STONE_PATH.defaultBlockState()
					: Level13FdBlocks.UNDERDECK_STONE.defaultBlockState();
		}
		if (plan == SUB_WHITE) {
			if (kind == SpaceKind.FLOWER_SHOP && dy >= 2) {
				Direction f = (lz == 12) ? Direction.SOUTH : (lz == 20) ? Direction.NORTH
						: (lx == 12 ? Direction.EAST : Direction.WEST);
				return dy == 4
						? Level13FdBlocks.BLANK_SIGN.defaultBlockState().setValue(Level13FdPropBlock.FACING, f)
						: Level13FdBlocks.PIXEL_PRICE_TAG.defaultBlockState().setValue(Level13FdPropBlock.FACING, f);
			}
			if (kind == SpaceKind.GHOST_OUTPOST && dy == 2) {
				Direction f = (lz == 20) ? Direction.NORTH : (lz == 12) ? Direction.SOUTH
						: (lx == 12 ? Direction.EAST : Direction.WEST);
				return Level13FdBlocks.OUTPOST_BOARD.defaultBlockState().setValue(Level13FdPropBlock.FACING, f);
			}
			return (dy == 0) ? Level13FdBlocks.PLANTER_CURB.defaultBlockState()
					: Level13FdBlocks.UNDERDECK_STONE.defaultBlockState();
		}
		if (plan == FLOOR_COBBLESTONE || plan == FLOOR_ANDESITE || plan == FLOOR_MOSSY) {
			if (kind == SpaceKind.GHOST_OUTPOST && dy == 0) return Level13FdBlocks.OUTPOST_FLOOR.defaultBlockState();
			return Level13FdBlocks.STONE_PATH.defaultBlockState();
		}
		if (plan == FLOOR_DIORITE || plan == FLOOR_SMOOTH || (kind == SpaceKind.FLOWER_SHOP && plan == FLOOR_OAK)) {
			return Level13FdBlocks.BANQUET_TILE.defaultBlockState();
		}
		if (plan == SOIL_PODZOL || plan == SOIL_COARSE) {
			boolean deep = Level13FdPlan.hashBucket(seed, x, y, z, 5) == 0;
			return deep ? Level13FdBlocks.PLANTER_DEEP.defaultBlockState()
					: Level13FdBlocks.PLANTER_SOIL.defaultBlockState();
		}
		if (plan == WALL_WOOD) return Level13FdBlocks.MACHINE_BOARD.defaultBlockState();
		if (plan == WALL_SPRUCE) return Level13FdBlocks.SHOP_WOOD_WALL.defaultBlockState();
		if (plan == LOG_BIRCH) return Level13FdBlocks.SHOP_PILLAR.defaultBlockState();
		if (plan == WALL_OUTPOST) return Level13FdBlocks.OUTPOST_WALL.defaultBlockState();
		if (plan == SANDBAG) return Level13FdBlocks.SANDBAG.defaultBlockState().setValue(Level13FdPropBlock.FACING, Direction.NORTH);
		if (plan == TABLE_CLOTH) return Level13FdBlocks.BANQUET_TABLE.defaultBlockState();
		if (plan == PLATE_STANDIN) return Level13FdBlocks.LEFTOVER_PLATE.defaultBlockState().setValue(Level13FdPropBlock.FACING, Direction.SOUTH);
		if (plan == SHELF_SLAB) {
			Direction f = (lx == 12) ? Direction.EAST : (lx == 20) ? Direction.WEST : (lz == 12 ? Direction.SOUTH : Direction.NORTH);
			return Level13FdBlocks.FLOWER_SHELF.defaultBlockState().setValue(Level13FdPropBlock.FACING, f);
		}
		if (plan == CHAIR_N) return Level13FdBlocks.EVENT_CHAIR.defaultBlockState().setValue(Level13FdPropBlock.FACING, Direction.NORTH);
		if (plan == CHAIR_S) return Level13FdBlocks.EVENT_CHAIR.defaultBlockState().setValue(Level13FdPropBlock.FACING, Direction.SOUTH);
		if (plan == CHAIR_E) return Level13FdBlocks.EVENT_CHAIR.defaultBlockState().setValue(Level13FdPropBlock.FACING, Direction.EAST);
		if (plan == CHAIR_W) return Level13FdBlocks.EVENT_CHAIR.defaultBlockState().setValue(Level13FdPropBlock.FACING, Direction.WEST);
		if (plan == CURB_STANDIN) return Level13FdBlocks.PLANTER_CURB.defaultBlockState();
		if (plan == PAINTING_STANDIN) {
			Direction f = (lx == 12) ? Direction.EAST : (lx == 20) ? Direction.WEST
					: (lz <= 15 ? Direction.SOUTH : Direction.NORTH);
			return Level13FdBlocks.BLANK_PAINTING.defaultBlockState().setValue(Level13FdPropBlock.FACING, f);
		}
		if (plan == COUNTER_STANDIN) {
			return Level13FdBlocks.SHOP_COUNTER.defaultBlockState().setValue(Level13FdPropBlock.FACING, Direction.NORTH);
		}
		if (plan == BARS) return Level13FdBlocks.STEEL_GRATE.defaultBlockState();
		if (plan == VASE_STANDIN) return Level13FdBlocks.EMPTY_VASE.defaultBlockState().setValue(Level13FdPropBlock.FACING, Direction.SOUTH);
		if (plan == WATERING_CAN_STANDIN) {
			return Level13FdBlocks.WATERING_CAN.defaultBlockState().setValue(Level13FdPropBlock.FACING, Direction.SOUTH);
		}
		if (plan == CENTERPIECE_STANDIN) return Level13FdBlocks.TABLE_CENTERPIECE.defaultBlockState();
		if (plan == DRAPE_STANDIN) return Level13FdBlocks.DRAPE_CANOPY.defaultBlockState();
		if (plan == CHAMPAGNE_STANDIN) return Level13FdBlocks.CHAMPAGNE_STAND.defaultBlockState();
		if (plan == BOILER_STANDIN) return Level13FdBlocks.BOILER_CORE.defaultBlockState();
		if (plan == GAUGE_STANDIN) {
			Direction f = (lz == 13) ? Direction.NORTH : (lz == 19) ? Direction.SOUTH
					: (lx == 13 ? Direction.WEST : Direction.EAST);
			return Level13FdBlocks.GAUGE_PANEL.defaultBlockState().setValue(Level13FdPropBlock.FACING, f);
		}
		if (plan == PUDDLE_STANDIN) return Level13FdBlocks.FLOOR_PUDDLE.defaultBlockState();
		if (plan == DRIED_BOUQUET_STANDIN) return Level13FdBlocks.DRIED_BOUQUET.defaultBlockState();
		if (plan == EMPTY_SHELF_STANDIN) {
			Direction f = (lx <= 15) ? Direction.EAST : Direction.WEST;
			return Level13FdBlocks.EMPTY_SHELF.defaultBlockState().setValue(Level13FdPropBlock.FACING, f);
		}
		if (plan == DEAD_RADIO_STANDIN) return Level13FdBlocks.DEAD_RADIO.defaultBlockState();
		if (plan == FOLDED_CHAIR_STANDIN) return Level13FdBlocks.FOLDED_CHAIR.defaultBlockState();
		if (plan == SHEET_STACK_STANDIN) return Level13FdBlocks.BLANK_SHEET_STACK.defaultBlockState();
		if (plan == PLANT_ALLIUM || plan == PLANT_BLOSSOM) return Level13FdBlocks.TOXIC_FLORA.defaultBlockState();
		if (plan == PLANT_ROSE) return Level13FdBlocks.ROSE_CLUSTER.defaultBlockState();
		if (plan == PLANT_HYDRANGEA) return Level13FdBlocks.HYDRANGEA_BUSH.defaultBlockState();
		if (plan == PLANT_TALL_FERN) {
			Direction f = (lx <= 16) ? Direction.EAST : Direction.WEST;
			return Level13FdBlocks.TALL_FERN.defaultBlockState().setValue(Level13FdPropBlock.FACING, f);
		}
		if (plan == HANGING_VINE_STANDIN) {
			return Level13FdBlocks.HANGING_VINE.defaultBlockState().setValue(Level13FdBlocks.HangingVineBlock.PART, 0);
		}
		if (plan == HANGING_VINE_UPPER_STANDIN) {
			return Level13FdBlocks.HANGING_VINE.defaultBlockState().setValue(Level13FdBlocks.HangingVineBlock.PART, 1);
		}
		if (plan == HANGING_VINE_TIP_STANDIN) {
			return Level13FdBlocks.HANGING_VINE.defaultBlockState().setValue(Level13FdBlocks.HangingVineBlock.PART, 2);
		}
		if (plan == HANGING_BASKET_STANDIN) return Level13FdBlocks.HANGING_BASKET.defaultBlockState();
		if (plan == FLOWER_ARCH_STANDIN) {
			Direction f = (lz >= 13 && lz <= 19 && (lx < 13 || lx > 19)) ? Direction.EAST : Direction.NORTH;
			return Level13FdBlocks.FLOWER_ARCH.defaultBlockState().setValue(Level13FdPropBlock.FACING, f);
		}
		if (plan == PLANT_AZALEA || plan == PLANT_DAISY || plan == PLANT_FERN || plan == POT_FERN || plan == POT_EMPTY) {
			return Level13FdBlocks.FLOWER_POT_LUSH.defaultBlockState().setValue(Level13FdPropBlock.FACING, Direction.NORTH);
		}
		if (plan == MACHINE_IRON) return Level13FdBlocks.MACHINE_CASING.defaultBlockState();
		if (plan == MACHINE_FURNACE) return Level13FdBlocks.MACHINE_VENT.defaultBlockState();
		if (plan == MACHINE_COPPER) return Level13FdBlocks.MACHINE_PIPE.defaultBlockState();
		if (plan == BARREL || plan == CHEST) return Level13FdBlocks.OUTPOST_CRATE.defaultBlockState();
		if (plan == LECTERN) return Level13FdBlocks.OUTPOST_BOARD.defaultBlockState().setValue(Level13FdPropBlock.FACING, Direction.NORTH);
		if (plan == LAMP_LED) {
			Level13FdLampBlock.Mode mode = lampMode(seed, x, y, z);
			return Level13FdBlocks.LED_STRING.defaultBlockState()
					.setValue(Level13FdLampBlock.MODE, mode)
					.setValue(Level13FdLampBlock.ON, mode != Level13FdLampBlock.Mode.BROKEN);
		}
		if (plan == LAMP_SEA || plan == LAMP_LANTERN) {
			Level13FdLampBlock.Mode mode = lampMode(seed, x, y, z);
			return Level13FdBlocks.GREENHOUSE_LAMP.defaultBlockState()
					.setValue(Level13FdLampBlock.MODE, mode)
					.setValue(Level13FdLampBlock.ON, mode != Level13FdLampBlock.Mode.BROKEN);
		}
		if (plan == LAMP_RED) {
			return Level13FdBlocks.GREENHOUSE_LAMP.defaultBlockState()
					.setValue(Level13FdLampBlock.MODE, Level13FdLampBlock.Mode.DYING)
					.setValue(Level13FdLampBlock.ON, true);
		}
		if (plan == CHANDELIER_STANDIN) return Level13FdBlocks.CRYSTAL_CHANDELIER.defaultBlockState();
		if (plan == ANCIENT_BARK_STANDIN) return Level13FdBlocks.ANCIENT_BARK.defaultBlockState();
		if (plan.is(Blocks.QUARTZ_STAIRS)) {
			return Level13FdBlocks.GRAND_STAIR.defaultBlockState()
					.setValue(StairBlock.FACING, plan.getValue(StairBlock.FACING))
					.setValue(StairBlock.HALF, plan.getValue(StairBlock.HALF));
		}
		return plan;
	}

	private static Direction landmarkWallFacing(int gx, int gz) {
		if (gx == 9 || gx == 11) return Direction.EAST;
		if (gx == 54 || gx == 52) return Direction.WEST;
		if (gz == 9 || gz == 11) return Direction.SOUTH;
		if (gz == 54 || gz == 52) return Direction.NORTH;
		return Direction.SOUTH;
	}

	private static Level13FdLampBlock.Mode lampMode(long seed, int x, int y, int z) {
		int bucket = Level13FdPlan.hashBucket(seed, x, y, z, 100);
		if (bucket < 65) return Level13FdLampBlock.Mode.LIT;
		if (bucket < 80) return Level13FdLampBlock.Mode.BROKEN;
		if (bucket < 90) return Level13FdLampBlock.Mode.FLICKER;
		return Level13FdLampBlock.Mode.DYING;
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState,
			StructureManager structureManager, ChunkAccess chunk) {
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		long seed = planSeed(randomState);
		int minX = chunk.getPos().getMinBlockX();
		int minZ = chunk.getPos().getMinBlockZ();
		int minY = Level13FdPlan.DECK_Y - 2;
		int maxY = Level13FdPlan.maxYForCell(seed, Level13FdPlan.cellOf(minX), Level13FdPlan.cellOf(minZ));
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				for (int y = minY; y <= maxY; y++) {
					BlockState state = stateAt(seed, minX + x, y, minZ + z);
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
		BlockState[] states = new BlockState[Level13FdPlan.HEIGHT];
		for (int i = 0; i < Level13FdPlan.HEIGHT; i++) {
			states[i] = blockAt(seed, x, Level13FdPlan.MIN_Y + i, z);
		}
		return new NoiseColumn(Level13FdPlan.MIN_Y, states);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		return Level13FdPlan.DECK_Y + 1;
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
		long seed = planSeed(randomState);
		int cx = Level13FdPlan.cellOf(feetPos.getX());
		int cz = Level13FdPlan.cellOf(feetPos.getZ());
		LandmarkPlacement lm = Level13FdPlan.landmarkAt(seed, cx, cz);
		if (lm != null) {
			result.add("Level 13_fd: landmark:" + lm.kind().id + " (" + cx + ", " + cz + ")");
			return;
		}
		SpaceKind kind = Level13FdPlan.spaceAt(seed, cx, cz);
		result.add("Level 13_fd: " + kind.id + " (" + cx + ", " + cz + ")");
	}

	@Override
	public int getMinY() {
		return Level13FdPlan.MIN_Y;
	}

	@Override
	public int getGenDepth() {
		return Level13FdPlan.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return Level13FdPlan.MIN_Y;
	}
}
