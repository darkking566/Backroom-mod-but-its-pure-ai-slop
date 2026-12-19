package dev.noclip.backrooms.level13;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.level13.Level13Plan.AptLayout;
import dev.noclip.backrooms.level13.Level13Plan.Band;
import dev.noclip.backrooms.level13.Level13Plan.Damage;
import dev.noclip.backrooms.level13.Level13Plan.ElevatorState;
import dev.noclip.backrooms.level13.Level13Plan.LifeStage;
import dev.noclip.backrooms.level13.Level13Plan.PublicSpace;
import dev.noclip.backrooms.level13.Level13Plan.RoomTheme;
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
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Chunk generator for Level 13 ("The Boiling Frogs", docs/5-樓層/019b-Level13-溫水煮青蛙.md).
 *
 * <p>B02 builds the full 16-story walkable apartment stack across three bands (1F–16F, 140F–155F,
 * 275F–290F) using vanilla stand-in blocks so unit tests run without a bootstrapped registry.
 * B04/B05 will map these stand-ins to {@code l13_*} blocks.
 */
public final class Level13ChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level13ChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level13ChunkGenerator::new, generator -> generator.biomeSource);

	static final BlockState AIR = Blocks.AIR.defaultBlockState();
	static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
	static final BlockState FOUNDATION = Blocks.STONE.defaultBlockState();

	// Structural stand-ins (B04 replaces with l13_* textures)
	static final BlockState WALL_CMU = Blocks.CONCRETE.lightGray().defaultBlockState();
	static final BlockState WALL_DRYWALL = Blocks.CONCRETE.white().defaultBlockState();
	static final BlockState WALL_WARM = Blocks.CONCRETE.yellow().defaultBlockState();
	static final BlockState WALL_MOTEL = Blocks.CONCRETE.green().defaultBlockState();
	static final BlockState WALL_OLIVE_DIM = Blocks.TERRACOTTA.defaultBlockState();
	static final BlockState WALL_RUINED = Blocks.COBBLESTONE.defaultBlockState();

	static final BlockState CEILING = Blocks.CALCITE.defaultBlockState();
	static final BlockState FLOOR_TERRAZZO_CTR = Blocks.SMOOTH_STONE.defaultBlockState();
	static final BlockState FLOOR_TERRAZZO_EDGE = Blocks.CONCRETE.gray().defaultBlockState();
	static final BlockState FLOOR_CARPET_BROWN = Blocks.WOOL.brown().defaultBlockState();
	static final BlockState FLOOR_CARPET_MOTEL = Blocks.WOOL.yellow().defaultBlockState();
	static final BlockState FLOOR_WOOD = Blocks.OAK_PLANKS.defaultBlockState();
	static final BlockState FLOOR_TILE = Blocks.DIORITE.defaultBlockState();
	static final BlockState FLOOR_LINOLEUM = Blocks.POLISHED_DIORITE.defaultBlockState();
	static final BlockState FLOOR_SLAB = Blocks.STONE_BRICKS.defaultBlockState();

	static final BlockState LIGHT_CORRIDOR = Blocks.SEA_LANTERN.defaultBlockState();
	static final BlockState LIGHT_WARM = Blocks.GLOWSTONE.defaultBlockState();
	static final BlockState LIGHT_DIM = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
	static final BlockState LIGHT_OFF = Blocks.IRON_BLOCK.defaultBlockState();

	static final BlockState ELEVATOR_FRAME = Blocks.POLISHED_ANDESITE.defaultBlockState();
	static final BlockState ELEVATOR_DOOR = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
	static final BlockState ELEVATOR_CLOSED = Blocks.IRON_BARS.defaultBlockState();
	static final BlockState DOOR_APT = Blocks.OAK_DOOR.defaultBlockState();

	// Ceiling & wall trim / public details (Phase 1 liberation)
	static final BlockState CROWN_TRIM = Blocks.QUARTZ_STAIRS.defaultBlockState();
	static final BlockState SMOKE_DET = Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE.defaultBlockState();
	static final BlockState EXIT_SIGN = Blocks.OAK_STAIRS.defaultBlockState();
	static final BlockState POSTER_STANDIN = Blocks.SPRUCE_STAIRS.defaultBlockState();
	static final BlockState WALL_CABINET = Blocks.BIRCH_STAIRS.defaultBlockState();
	static final BlockState TV_STANDIN = Blocks.FURNACE.defaultBlockState();
	static final BlockState OUTLET_STANDIN = Blocks.STONE_BUTTON.defaultBlockState();
	static final BlockState CURTAIN_STANDIN = Blocks.ACACIA_STAIRS.defaultBlockState();
	static final BlockState LAMP_SWING = Blocks.LANTERN.defaultBlockState();
	static final BlockState LAMP_WICKER = Blocks.SOUL_LANTERN.defaultBlockState();
	static final BlockState LAUNDRY_STANDIN = Blocks.COMPOSTER.defaultBlockState();
	static final BlockState SATCHEL_STANDIN = Blocks.FLOWER_POT.defaultBlockState();
	static final BlockState SHOES_STANDIN = Blocks.CARPET.black().defaultBlockState();

	// Furniture stand-ins (B05 + Phase 1 bathroom & apartment staples)
	static final BlockState COUNTER = Blocks.QUARTZ_BLOCK.defaultBlockState();
	static final BlockState FRIDGE = Blocks.IRON_BLOCK.defaultBlockState();
	static final BlockState BOX_CARDBOARD = Blocks.STRIPPED_OAK_LOG.defaultBlockState();
	static final BlockState SOFA = Blocks.WOOL.lightGray().defaultBlockState();
	static final BlockState TABLE = Blocks.OAK_SLAB.defaultBlockState();
	static final BlockState CHAIR = Blocks.CONCRETE.cyan().defaultBlockState();
	static final BlockState BED_RESIDENT = Blocks.WOOL.gray().defaultBlockState();
	static final BlockState BED_BNTG = Blocks.WOOL.orange().defaultBlockState();
	static final BlockState STORAGE_BIN = Blocks.CONCRETE.blue().defaultBlockState();
	static final BlockState BATH_TUB = Blocks.SMOOTH_QUARTZ.defaultBlockState();
	static final BlockState TOILET_STANDIN = Blocks.CAULDRON.defaultBlockState();
	static final BlockState VANITY_STANDIN = Blocks.POLISHED_GRANITE.defaultBlockState();
	static final BlockState TOWEL_STANDIN = Blocks.JUNGLE_STAIRS.defaultBlockState();
	static final BlockState WARDROBE_LOW = Blocks.BARREL.defaultBlockState();
	static final BlockState WARDROBE_HIGH = Blocks.SPRUCE_PLANKS.defaultBlockState();
	static final BlockState BOOKSHELF_STANDIN = Blocks.BOOKSHELF.defaultBlockState();
	static final BlockState MICROWAVE_STANDIN = Blocks.SMOKER.defaultBlockState();
	static final BlockState RADIATOR_STANDIN = Blocks.BLAST_FURNACE.defaultBlockState();
	static final BlockState DINETTE_STANDIN = Blocks.BIRCH_SLAB.defaultBlockState();
	static final BlockState MEAL_STANDIN = Blocks.IRON_TRAPDOOR.defaultBlockState();
	static final BlockState CUP_STANDIN = Blocks.CARPET.orange().defaultBlockState();
	static final BlockState BOOKS_STACK_STANDIN = Blocks.CHISELED_BOOKSHELF.defaultBlockState();
	static final BlockState CALENDAR_STANDIN = Blocks.DARK_OAK_STAIRS.defaultBlockState();
	static final BlockState RUBBLE = Blocks.GRAVEL.defaultBlockState();

	// Phase 3 stand-ins (corridor plaques/panels, 4 public spaces, clustered disaster rebar/marks)
	static final BlockState APT_PLATE_STANDIN = Blocks.COBBLESTONE_STAIRS.defaultBlockState();
	static final BlockState INDICATOR_STANDIN = Blocks.BRICK_STAIRS.defaultBlockState();
	static final BlockState FIRE_HOSE_STANDIN = Blocks.NETHER_BRICK_STAIRS.defaultBlockState();
	static final BlockState TRASH_CHUTE_STANDIN = Blocks.SANDSTONE_STAIRS.defaultBlockState();
	static final BlockState BREAKER_STANDIN = Blocks.RED_SANDSTONE_STAIRS.defaultBlockState();
	static final BlockState WASHER_STANDIN = Blocks.PURPUR_STAIRS.defaultBlockState();
	static final BlockState ICE_MACHINE_STANDIN = Blocks.DIORITE_STAIRS.defaultBlockState();
	static final BlockState VENDING_STANDIN = Blocks.GRANITE_STAIRS.defaultBlockState();
	static final BlockState MOP_BUCKET_STANDIN = Blocks.ANDESITE_STAIRS.defaultBlockState();
	static final BlockState LEDGER_STANDIN = Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState();
	static final BlockState MAILBOX_STANDIN = Blocks.POLISHED_DIORITE_STAIRS.defaultBlockState();
	static final BlockState REBAR_STANDIN = Blocks.TUFF.defaultBlockState();
	static final BlockState RESCUE_MARK_STANDIN = Blocks.POLISHED_GRANITE_STAIRS.defaultBlockState();
	static final BlockState CAUTION_TAPE_STANDIN = Blocks.MOSSY_STONE_BRICK_STAIRS.defaultBlockState();

	static final BlockState STAIR_UP_N = Blocks.STONE_BRICK_STAIRS.defaultBlockState()
			.setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, Half.BOTTOM);
	static final BlockState STAIR_UP_E = Blocks.STONE_BRICK_STAIRS.defaultBlockState()
			.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM);
	static final BlockState STAIR_UP_S = Blocks.STONE_BRICK_STAIRS.defaultBlockState()
			.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM);
	static final BlockState STAIR_UP_W = Blocks.STONE_BRICK_STAIRS.defaultBlockState()
			.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM);

	Level13ChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	public static long planSeed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(BackroomsMod.id("level_13_plan")).at(0, 0, 0).nextLong();
	}

	/** Pure deterministic stand-in block query for any world coordinate (used by unit tests without registry). */
	public static BlockState blockAt(long seed, int x, int y, int z) {
		if (y <= Level13Plan.MIN_Y || y >= Level13Plan.TOP_CEILING + 2) return BEDROCK;
		if (y < Level13Plan.FLOOR_BASE) return FOUNDATION;
		if (y == Level13Plan.TOP_CEILING + 1) return FLOOR_SLAB;
		if (y > Level13Plan.TOP_CEILING) return AIR;

		int cellX = Level13Plan.cellOf(x);
		int cellZ = Level13Plan.cellOf(z);
		int lx = Math.floorMod(x, Level13Plan.CELL);
		int lz = Math.floorMod(z, Level13Plan.CELL);

		// Top cap slab at TOP_CEILING (y == 80)
		if (y == Level13Plan.TOP_CEILING) return CEILING;

		int story = Level13Plan.storyFromY(y);
		int dy = y - Level13Plan.floorY(story); // 0 = floor slab, 1..3 = headroom, 4 = ceiling slab

		// Stairwell spans vertically across floor/ceiling slabs so check it before generic slab placement
		if (Level13Plan.zoneAt(lx, lz) == Level13Plan.Zone.STAIRWELL) {
			return stairwellBlock(seed, cellX, cellZ, story, lx, lz, dy);
		}

		// Floor slab (dy == 0)
		if (dy == 0) {
			return floorSlabBlock(seed, cellX, cellZ, story, lx, lz);
		}

		// Dedicated ceiling slab (dy == 4) with flush-embedded ceiling lights
		if (dy == 4) {
			return ceilingSlabBlock(seed, cellX, cellZ, story, lx, lz);
		}

		// Interior headroom dy in 1..3
		return switch (Level13Plan.zoneAt(lx, lz)) {
			case CORRIDOR -> corridorBlock(seed, cellX, cellZ, story, lx, lz, dy);
			case ELEVATOR -> elevatorBlock(seed, cellX, cellZ, story, lx, lz, dy);
			case WEST_APT -> westApartmentBlock(seed, cellX, cellZ, story, lx, lz, dy);
			case EAST_APT -> eastApartmentBlock(seed, cellX, cellZ, story, lx, lz, dy);
			case STAIRWELL -> AIR;
		};
	}

	private static BlockState ceilingSlabBlock(long seed, int cellX, int cellZ, int story, int lx, int lz) {
		Level13Plan.Zone zone = Level13Plan.zoneAt(lx, lz);
		Damage dmg = Level13Plan.cellDamage(seed, cellX, cellZ, story);
		if (zone == Level13Plan.Zone.CORRIDOR) {
			if (dmg == Damage.DESTROYED && story > 0 && lx != 1 && lz != 1 && Level13Plan.isClusterBreach(seed, cellX, cellZ, story, lx, lz, 4)) {
				return AIR;
			}
			boolean centerLight = (lx == 1 && (lz == 1 || lz == 7 || lz == 13 || lz == 19))
					|| (lz == 1 && (lx == 7 || lx == 13 || lx == 19));
			if (centerLight) {
				if (dmg == Damage.DESTROYED) return LIGHT_OFF;
				if (Level13Plan.isDimGreenCorridor(seed, cellX, cellZ, story)) return LIGHT_DIM;
				return dmg == Damage.DAMAGED && (lx + lz + story) % 2 == 0 ? LIGHT_OFF : LIGHT_CORRIDOR;
			}
			return CEILING;
		}
		if (zone == Level13Plan.Zone.ELEVATOR && lx == 9 && lz == 4) {
			return Level13Plan.elevatorState(seed, cellX, cellZ) == ElevatorState.WORKING ? LIGHT_CORRIDOR : LIGHT_OFF;
		}
		if (zone == Level13Plan.Zone.WEST_APT) {
			PublicSpace pub = Level13Plan.publicSpace(seed, cellX, cellZ, story, false);
			if (pub != PublicSpace.NONE) {
				int var = Level13Plan.publicVariant(seed, cellX, cellZ, story, false);
				boolean light = switch (pub) {
					case ICE_VENDING_ALCOVE -> lx == 6 && lz == 11;
					case JANITOR_CLOSET -> lx == 7 && (lz == 12 || lz == 19);
					case MAILBOX_LOBBY -> lx == 7 && (lz == 12 || lz == 18);
					default -> (lx == 7 && (lz == 13 || lz == 19));
				};
				if (light) {
					if (dmg == Damage.DESTROYED) return LIGHT_OFF;
					if (pub == PublicSpace.LAUNDRY_ROOM && var == 1) return LIGHT_DIM;
					return pub == PublicSpace.JANITOR_CLOSET ? LIGHT_WARM : LIGHT_CORRIDOR;
				}
				if (dmg == Damage.DESTROYED && story > 0 && Level13Plan.isClusterBreach(seed, cellX, cellZ, story, lx, lz, 4)) {
					return AIR;
				}
				return CEILING;
			}
			AptLayout layout = Level13Plan.apartmentLayout(seed, cellX, cellZ, story, false);
			boolean mirrored = Level13Plan.apartmentMirrored(seed, cellX, cellZ, story, false);
			RoomTheme theme = Level13Plan.roomTheme(seed, cellX, cellZ, story, false);
			boolean isBath = switch (layout) {
				case STANDARD -> mirrored ? (lx == 4 || lx == 5) && lz >= 17 : (lx == 9 || lx == 10) && lz >= 17;
				case CRAMPED_STUDIO -> lx >= 9 && lz >= 17;
				default -> lx >= 9 && lz >= 17;
			};
			boolean isBed = switch (layout) {
				case STANDARD -> mirrored ? (lx == 8 && lz == 19) : (lx == 6 && lz == 19);
				case CRAMPED_STUDIO -> lx == 5 && lz == 19;
				default -> lx == 6 && lz == 19;
			};
			boolean isLiving = switch (layout) {
				case FOYER_CLOSET -> lx == 7 && lz == 12;
				default -> lx == 6 && lz == 12;
			};
			if ((isBath && lx == (mirrored ? 4 : 10) && lz == 19) || isBed || isLiving) {
				if (dmg == Damage.DESTROYED) return LIGHT_OFF;
				return theme == RoomTheme.RESIDENT || theme == RoomTheme.BNTG_283 ? LIGHT_WARM : LIGHT_CORRIDOR;
			}
			if (dmg == Damage.DESTROYED && story > 0 && Level13Plan.isClusterBreach(seed, cellX, cellZ, story, lx, lz, 4)) {
				return AIR;
			}
			return CEILING;
		}
		if (zone == Level13Plan.Zone.EAST_APT) {
			PublicSpace pub = Level13Plan.publicSpace(seed, cellX, cellZ, story, true);
			if (pub != PublicSpace.NONE) {
				int var = Level13Plan.publicVariant(seed, cellX, cellZ, story, true);
				boolean light = switch (pub) {
					case ICE_VENDING_ALCOVE -> lx == 16 && lz == 6;
					case JANITOR_CLOSET -> lx == 17 && (lz == 8 || lz == 16);
					case MAILBOX_LOBBY -> lx == 17 && (lz == 8 || lz == 16);
					default -> lx == 17 && (lz == 9 || lz == 17);
				};
				if (light) {
					if (dmg == Damage.DESTROYED) return LIGHT_OFF;
					if (pub == PublicSpace.LAUNDRY_ROOM && var == 1) return LIGHT_DIM;
					return pub == PublicSpace.JANITOR_CLOSET ? LIGHT_WARM : LIGHT_CORRIDOR;
				}
				if (dmg == Damage.DESTROYED && story > 0 && Level13Plan.isClusterBreach(seed, cellX, cellZ, story, lx, lz, 4)) {
					return AIR;
				}
				return CEILING;
			}
			AptLayout layout = Level13Plan.apartmentLayout(seed, cellX, cellZ, story, true);
			boolean mirrored = Level13Plan.apartmentMirrored(seed, cellX, cellZ, story, true);
			RoomTheme theme = Level13Plan.roomTheme(seed, cellX, cellZ, story, true);
			boolean bathLight = mirrored ? (lx == 15 && lz == 19) : (lx == 20 && lz == 19);
			boolean bedLight = switch (layout) {
				case STANDARD -> mirrored ? (lx == 20 && lz == 19) : (lx == 15 && lz == 18);
				case WIDE_SUITE -> (lx == 15 && lz == 16) || (lx == 15 && lz == 21);
				default -> lx == 15 && lz == 18;
			};
			boolean livingLight = switch (layout) {
				case FOYER_CLOSET -> lx == 18 && lz == 9;
				default -> lx == 17 && lz == 8;
			};
			if (bathLight || bedLight || livingLight) {
				if (dmg == Damage.DESTROYED) return LIGHT_OFF;
				return theme == RoomTheme.RESIDENT || theme == RoomTheme.BNTG_283 ? LIGHT_WARM : LIGHT_CORRIDOR;
			}
			if (dmg == Damage.DESTROYED && story > 0 && Level13Plan.isClusterBreach(seed, cellX, cellZ, story, lx, lz, 4)) {
				return AIR;
			}
			return CEILING;
		}
		return CEILING;
	}

	private static BlockState floorSlabBlock(long seed, int cellX, int cellZ, int story, int lx, int lz) {
		Level13Plan.Zone zone = Level13Plan.zoneAt(lx, lz);
		Damage dmg = Level13Plan.cellDamage(seed, cellX, cellZ, story);
		if (zone == Level13Plan.Zone.CORRIDOR) {
			if (dmg == Damage.DESTROYED && story > 0 && lx != 1 && lz != 1 && Level13Plan.isClusterDebris(seed, cellX, cellZ, story, lx, lz)) {
				return RUBBLE;
			}
			boolean centerStrip = (lx == 1 && lz != 0 && lz != 2) || (lz == 1 && lx != 0 && lx != 2) || (lx == 1 && lz == 1);
			return centerStrip ? FLOOR_TERRAZZO_CTR : FLOOR_TERRAZZO_EDGE;
		}
		if (zone == Level13Plan.Zone.ELEVATOR) return FLOOR_TERRAZZO_EDGE;
		if (zone == Level13Plan.Zone.WEST_APT) {
			PublicSpace pub = Level13Plan.publicSpace(seed, cellX, cellZ, story, false);
			if (pub != PublicSpace.NONE) {
				int var = Level13Plan.publicVariant(seed, cellX, cellZ, story, false);
				return switch (pub) {
					case LAUNDRY_ROOM -> FLOOR_LINOLEUM;
					case ICE_VENDING_ALCOVE -> var == 0 ? FLOOR_TILE : FLOOR_LINOLEUM;
					case JANITOR_CLOSET -> FLOOR_TILE;
					case MAILBOX_LOBBY -> var == 0 ? FLOOR_TERRAZZO_CTR : FLOOR_TILE;
					default -> FLOOR_TILE;
				};
			}
			if (isWestFloorCollapse(seed, cellX, cellZ, story, dmg, lx, lz)) return AIR;
			AptLayout layout = Level13Plan.apartmentLayout(seed, cellX, cellZ, story, false);
			boolean mirrored = Level13Plan.apartmentMirrored(seed, cellX, cellZ, story, false);
			RoomTheme theme = Level13Plan.roomTheme(seed, cellX, cellZ, story, false);
			boolean useLinoleumBath = ((cellX + cellZ + story) & 1) == 0;
			boolean useLinoleumKitchen = theme == RoomTheme.BNTG_283 || theme == RoomTheme.RESIDENT;
			boolean inBath = mirrored ? (lz >= 17 && lx <= 5) : (lz >= 17 && lx >= 9);
			boolean inBathDoorArea = layout == AptLayout.CRAMPED_STUDIO ? (lz >= 17 && lx >= 9) : inBath;
			if (inBathDoorArea) return useLinoleumBath ? FLOOR_LINOLEUM : FLOOR_TILE;
			boolean inKitchen = switch (layout) {
				case STANDARD -> mirrored ? (lx <= 7 && lz <= 10) : (lx >= 8 && lz <= 10);
				case FOYER_CLOSET -> lx >= 7 && lz <= 10;
				case CRAMPED_STUDIO -> lx >= 8 && lz <= 10;
				case WIDE_SUITE -> lx >= 8 && lz <= 10;
			};
			if (inKitchen) return useLinoleumKitchen ? FLOOR_LINOLEUM : FLOOR_TILE;
			if (layout == AptLayout.FOYER_CLOSET && lx <= 5 && lz <= 12) return FLOOR_TILE;
			boolean inBedroom = switch (layout) {
				case STANDARD -> mirrored ? (lz >= 17 && lx >= 7) : (lz >= 17 && lx <= 7);
				case CRAMPED_STUDIO -> lz >= 18 && lx <= 7;
				default -> lz >= 17 && lx <= 7;
			};
			if (inBedroom) return theme == RoomTheme.RESIDENT ? FLOOR_WOOD : FLOOR_CARPET_BROWN;
			return theme == RoomTheme.BNTG_283 ? FLOOR_CARPET_MOTEL : FLOOR_CARPET_BROWN;
		}
		// EAST_APT
		PublicSpace pub = Level13Plan.publicSpace(seed, cellX, cellZ, story, true);
		if (pub != PublicSpace.NONE) {
			int var = Level13Plan.publicVariant(seed, cellX, cellZ, story, true);
			return switch (pub) {
				case LAUNDRY_ROOM -> FLOOR_LINOLEUM;
				case ICE_VENDING_ALCOVE -> var == 0 ? FLOOR_TILE : FLOOR_LINOLEUM;
				case JANITOR_CLOSET -> FLOOR_TILE;
				case MAILBOX_LOBBY -> var == 0 ? FLOOR_TERRAZZO_CTR : FLOOR_TILE;
				default -> FLOOR_TILE;
			};
		}
		if (isEastFloorCollapse(seed, cellX, cellZ, story, dmg, lx, lz)) return AIR;
		AptLayout layout = Level13Plan.apartmentLayout(seed, cellX, cellZ, story, true);
		boolean mirrored = Level13Plan.apartmentMirrored(seed, cellX, cellZ, story, true);
		RoomTheme theme = Level13Plan.roomTheme(seed, cellX, cellZ, story, true);
		boolean useLinoleumBath = ((cellX + cellZ + story) & 1) == 0;
		boolean useLinoleumKitchen = theme == RoomTheme.BNTG_283 || theme == RoomTheme.RESIDENT;
		boolean inBath = switch (layout) {
			case STANDARD -> mirrored ? (lz >= 15 && lx <= 16) : (lz >= 15 && lx >= 19);
			case CRAMPED_STUDIO -> lz >= 16 && lx >= 19;
			default -> lz >= 15 && lx >= 19;
		};
		if (inBath) return useLinoleumBath ? FLOOR_LINOLEUM : FLOOR_TILE;
		boolean inKitchen = switch (layout) {
			case STANDARD -> mirrored ? (lx <= 15 && lz <= 6) : (lx >= 20 && lz <= 6);
			default -> lx >= 20 && lz <= 6;
		};
		if (inKitchen) return useLinoleumKitchen ? FLOOR_LINOLEUM : FLOOR_TILE;
		if (layout == AptLayout.FOYER_CLOSET && lx >= 14 && lx <= 17 && lz <= 5) return FLOOR_TILE;
		if (layout == AptLayout.WIDE_SUITE && lx <= 17 && lz >= 15 && lz <= 17) return FLOOR_WOOD;
		boolean inBedroom = switch (layout) {
			case STANDARD -> mirrored ? (lz >= 15 && lx >= 18) : (lz >= 15 && lx <= 17);
			case CRAMPED_STUDIO -> lz >= 17 && lx <= 17;
			case WIDE_SUITE -> lz >= 19 && lx <= 17;
			default -> lz >= 15 && lx <= 17;
		};
		if (inBedroom) return theme == RoomTheme.RESIDENT ? FLOOR_WOOD : FLOOR_CARPET_BROWN;
		return theme == RoomTheme.BNTG_283 ? FLOOR_CARPET_MOTEL : FLOOR_CARPET_BROWN;
	}

	private static BlockState stairwellBlock(long seed, int cellX, int cellZ, int story, int lx, int lz, int dy) {
		if (dy == 4 && story < Level13Plan.STORIES - 1) {
			return stairwellBlock(seed, cellX, cellZ, story + 1, lx, lz, 0);
		}
		boolean activeStair = Level13Plan.hasStairwell(seed, cellX, cellZ);
		boolean wallRing = lx == 3 || lx == 7 || lz == 3 || lz == 7;
		if (wallRing) {
			// Doorway to west corridor (lx == 2) at lz == 5
			if (lx == 3 && lz == 5 && (dy == 1 || dy == 2)) return AIR;
			if (dy == 0) return FLOOR_SLAB;
			if (dy == 4) return CEILING;
			if (activeStair && lx == 7 && lz == 5 && dy == 3) return LIGHT_CORRIDOR;
			return WALL_CMU;
		}
		if (!activeStair) {
			if (dy == 0) return FLOOR_SLAB;
			return dy == 4 ? CEILING : WALL_CMU;
		}
		// Central 1x1 core pillar at (5, 5)
		if (lx == 5 && lz == 5) return WALL_CMU;

		// 5-step spiral per 5-block story:
		// story < 15: (4,4)@dy=1 N, (5,4)@dy=2 E, (6,4)@dy=3 E, (6,5)@dy=4 S
		// story > 0:  (6,6)@dy=0 W, landings (5,6), (4,6), (4,5)@dy=0
		if (story < Level13Plan.STORIES - 1) {
			if (lx == 4 && lz == 4 && dy == 1) return STAIR_UP_N;
			if (lx == 5 && lz == 4 && dy == 2) return STAIR_UP_E;
			if (lx == 6 && lz == 4 && dy == 3) return STAIR_UP_E;
			if (lx == 6 && lz == 5 && dy == 4) return STAIR_UP_S;
		}
		if (dy == 0) {
			if (story > 0 && lx == 6 && lz == 6) return STAIR_UP_W;
			if (story > 0 && lx == 6 && lz == 5) return STAIR_UP_S;
			if ((lx == 4 && lz == 5) || lz == 6 || story == 0) return FLOOR_SLAB;
			return AIR;
		}
		return AIR;
	}

	private static boolean isWestFloorCollapse(long seed, int cellX, int cellZ, int story, Damage dmg, int lx, int lz) {
		return dmg == Damage.DESTROYED && story > 0
				&& lx >= 5 && lx <= 9 && lz >= 11 && lz <= 14
				&& Level13Plan.isClusterBreach(seed, cellX, cellZ, story, lx, lz, 0);
	}

	private static boolean isEastFloorCollapse(long seed, int cellX, int cellZ, int story, Damage dmg, int lx, int lz) {
		return dmg == Damage.DESTROYED && story > 0
				&& lx >= 15 && lx <= 20 && lz >= 8 && lz <= 13
				&& Level13Plan.isClusterBreach(seed, cellX, cellZ, story, lx, lz, 0);
	}

	private static BlockState corridorBlock(long seed, int cellX, int cellZ, int story, int lx, int lz, int dy) {
		Damage dmg = Level13Plan.cellDamage(seed, cellX, cellZ, story);
		boolean blockNS = lx <= 2 && lz == 12 && Level13Plan.isCorridorBlocked(seed, cellX, cellZ, story, false);
		boolean blockEW = lz <= 2 && lx == 12 && Level13Plan.isCorridorBlocked(seed, cellX, cellZ, story, true);

		// Optional far-out dead-end corridor partitions
		if (blockNS || blockEW) {
			if (dmg == Damage.DESTROYED && dy == 1 && Level13Plan.isClusterDebris(seed, cellX, cellZ, story, lx, lz)) {
				return REBAR_STANDIN;
			}
			return dmg == Damage.DESTROYED ? WALL_RUINED : WALL_CMU;
		}
		if (dmg != Damage.INTACT && dy == 1 && (lx == 0 || lz == 0)
				&& Level13Plan.isClusterDebris(seed, cellX, cellZ, story, lx, lz)) {
			return dmg == Damage.DESTROYED ? REBAR_STANDIN : RUBBLE;
		}
		Band band = Level13Plan.bandAt(cellX * Level13Plan.CELL);
		int lcx = Level13Plan.localCellX(band, cellX * Level13Plan.CELL);
		PublicSpace westPub = Level13Plan.publicSpace(seed, cellX, cellZ, story, false);
		PublicSpace eastPub = Level13Plan.publicSpace(seed, cellX, cellZ, story, true);

		if (dmg != Damage.DESTROYED) {
			if (dy == 2) {
				if (lx == 2 && lz == 9 && (band == Band.MID || (band == Band.HIGH && story == 8))
						&& Level13Plan.unit(seed, cellX, cellZ, story + 711) < 0.35) {
					return POSTER_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
				}
				// Apartment / public-room door plates (avoid colliding with Level13Exits doorway hints)
				int plateWestZ = westPub == PublicSpace.ICE_VENDING_ALCOVE ? 14 : 10;
				boolean skipWestPlate = band == Band.HIGH && story == Level13Plan.storyForFloor(Band.HIGH, 277) && lcx == -1 && cellZ == 0;
				if (!skipWestPlate && lx == 2 && lz == plateWestZ) {
					return APT_PLATE_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
				}
				int plateEastX = eastPub == PublicSpace.ICE_VENDING_ALCOVE ? 14 : 15;
				boolean skipEastPlate = (band == Band.HIGH && story == Level13Plan.storyForFloor(Band.HIGH, 283) && lcx == 1 && cellZ == 0)
						|| (band == Band.HIGH && (story == Level13Plan.storyForFloor(Band.HIGH, 277) || story == Level13Plan.storyForFloor(Band.HIGH, 283)) && lcx == -1 && cellZ == 0);
				if (!skipEastPlate && lz == 2 && lx == plateEastX) {
					return APT_PLATE_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
				}
				// Flush wall utility boxes (never shrinking the 3-block corridor walkway)
				if (lx == 2 && lz == 17) return FIRE_HOSE_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
				if (lx == 2 && lz == 21) return TRASH_CHUTE_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
				if (lx == 19 && lz == 2) return BREAKER_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
			}
			if (dy == 3) {
				if ((lx == 1 && lz == 15) || (lz == 1 && lx == 15)) return SMOKE_DET;
				if (lx == 2 && lz == 5 && Level13Plan.hasStairwell(seed, cellX, cellZ)) {
					return EXIT_SIGN.setValue(StairBlock.FACING, Direction.WEST);
				}
				if (lx == 9 && lz == 2) {
					return EXIT_SIGN.setValue(StairBlock.FACING, Direction.SOUTH);
				}
				if (lx == 10 && lz == 2) {
					return INDICATOR_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
				}
				if (lx == 0 && lz >= 3) return CROWN_TRIM.setValue(StairBlock.FACING, Direction.WEST);
				if (lx == 2 && lz >= 3 && lz != 5 && lz != 11) return CROWN_TRIM.setValue(StairBlock.FACING, Direction.EAST);
				if (lz == 0 && lx >= 3) return CROWN_TRIM.setValue(StairBlock.FACING, Direction.NORTH);
				if (lz == 2 && lx >= 3 && lx != 9 && lx != 10 && lx != 16) return CROWN_TRIM.setValue(StairBlock.FACING, Direction.SOUTH);
			}
		}
		// Re-Alliance rescue stencil & caution tape along damaged / collapsed wings (non-colliding)
		if (dmg != Damage.INTACT && dy == 2) {
			if (lx == 2 && lz == 13 && westPub != PublicSpace.ICE_VENDING_ALCOVE
					&& Level13Plan.unit(seed, cellX, cellZ, story + 920) < 0.65) {
				return RESCUE_MARK_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			}
			if (lx == 13 && lz == 2 && Level13Plan.unit(seed, cellX, cellZ, story + 921) < 0.65) {
				return RESCUE_MARK_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
			}
			if (dmg == Damage.DESTROYED) {
				if (lx == 2 && lz == 11 && westPub == PublicSpace.NONE) {
					return CAUTION_TAPE_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
				}
				if (lx == 16 && lz == 2 && eastPub == PublicSpace.NONE) {
					return CAUTION_TAPE_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
				}
			}
		}
		return AIR;
	}

	private static BlockState elevatorBlock(long seed, int cellX, int cellZ, int story, int lx, int lz, int dy) {
		ElevatorState state = Level13Plan.elevatorState(seed, cellX, cellZ);
		boolean wall = lx == 8 || lx == 11 || lz == 3 || lz >= 6;
		if (wall) {
			if (lz == 3 && (lx == 9 || lx == 10) && (dy == 1 || dy == 2)) {
				if (state == ElevatorState.OUT_OF_ORDER) return ELEVATOR_CLOSED;
				if (lx == 9) return ELEVATOR_DOOR.setValue(DoorBlock.HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
				return AIR;
			}
			return ELEVATOR_FRAME;
		}
		return AIR;
	}

	private static BlockState apartmentDoor(long seed, int cellX, int cellZ, int story, int doorSalt,
			Direction facing, int dy, Damage dmg, boolean biasOpen) {
		double roll = Level13Plan.unit(seed, cellX, cellZ, story * 17 + doorSalt);
		if (dmg == Damage.DESTROYED && roll < 0.40) return AIR;
		boolean open = dmg == Damage.DESTROYED || roll < (biasOpen ? 0.78 : 0.25);
		return DOOR_APT
				.setValue(DoorBlock.FACING, facing)
				.setValue(DoorBlock.HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
				.setValue(DoorBlock.OPEN, open);
	}

	private static BlockState tvState(RoomTheme theme, Damage dmg, LifeStage stage, Direction facing) {
		boolean lit = dmg != Damage.DESTROYED
				&& (stage != LifeStage.NEWLY_MOVED_IN || theme == RoomTheme.BNTG_283)
				&& (theme != RoomTheme.VACANT || stage == LifeStage.DECADE_VANISHED);
		return TV_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
				.setValue(BlockStateProperties.LIT, lit);
	}

	private static BlockState westApartmentBlock(long seed, int cellX, int cellZ, int story, int lx, int lz, int dy) {
		Damage dmg = Level13Plan.cellDamage(seed, cellX, cellZ, story);
		PublicSpace pub = Level13Plan.publicSpace(seed, cellX, cellZ, story, false);
		if (pub != PublicSpace.NONE) {
			return westPublicSpace(seed, cellX, cellZ, story, pub, Level13Plan.publicVariant(seed, cellX, cellZ, story, false), dmg, lx, lz, dy);
		}
		if (isWestFloorCollapse(seed, cellX, cellZ, story, dmg, lx, lz)) return AIR;

		RoomTheme theme = Level13Plan.roomTheme(seed, cellX, cellZ, story, false);
		AptLayout layout = Level13Plan.apartmentLayout(seed, cellX, cellZ, story, false);
		boolean mirrored = Level13Plan.apartmentMirrored(seed, cellX, cellZ, story, false);
		LifeStage stage = Level13Plan.lifeStage(seed, cellX, cellZ, story, false);
		BlockState wall = wallFor(theme, dmg);

		// Perimeter walls: lx in 3..11, lz in 8..23 (south border lx=3..11, lz=23; east border lx=11)
		boolean perimeter = lx == 3 || lx == 11 || lz == 8 || lz == 23;
		if (perimeter) {
			if (lx == 3 && lz == 11 && (dy == 1 || dy == 2)) {
				return apartmentDoor(seed, cellX, cellZ, story, 501, Direction.WEST, dy, dmg,
						stage == LifeStage.DECADE_VANISHED);
			}
			if (dmg == Damage.DESTROYED && Level13Plan.isClusterBreach(seed, cellX, cellZ, story, lx, lz, dy)) {
				return dy == 1 && Level13Plan.isClusterDebris(seed, cellX, cellZ, story, lx, lz) ? REBAR_STANDIN : AIR;
			}
			boolean corridorFace = lx == 3 || lz == 23;
			return corridorFace ? corridorWallFor(seed, cellX, cellZ, story, dmg) : wall;
		}

		// Layout-specific internal walls & doorways
		if (layout == AptLayout.CRAMPED_STUDIO) {
			// Compact enclosed bathroom at lx 8..10, lz 16..22 (door at (9, 16)), open studio everywhere else!
			if (lz == 16 && lx >= 8) {
				if (lx == 9 && (dy == 1 || dy == 2)) {
					return apartmentDoor(seed, cellX, cellZ, story, 503, Direction.NORTH, dy, dmg, false);
				}
				return wall;
			}
			if (lx == 8 && lz >= 17) return wall;
		} else {
			if (layout == AptLayout.FOYER_CLOSET && lx == 6 && lz >= 9 && lz <= 10) {
				return wall; // foyer divider stub leaving lz 11..13 open arch
			}
			if (lz == 16) {
				if (lx == 5 && (dy == 1 || dy == 2)) {
					return apartmentDoor(seed, cellX, cellZ, story, 502, Direction.NORTH, dy, dmg, false);
				}
				if (lx == 9 && (dy == 1 || dy == 2)) {
					return apartmentDoor(seed, cellX, cellZ, story, 503, Direction.NORTH, dy, dmg, false);
				}
				return wall;
			}
			if (lx == (mirrored ? 6 : 8) && lz >= 17) return wall;
		}

		if (dmg != Damage.INTACT && dy == 1
				&& Level13Plan.isClusterDebris(seed, cellX, cellZ, story, lx, lz)
				&& !(lx == 4 && lz == 20) && !(lx == 10 && lz == 20) && !(lx == 5 && lz == 20)
				&& !(lx == 4 && lz == 19) && !(lx == 10 && lz == 19) && !(lx == 5 && lz == 19)) {
			return dmg == Damage.DESTROYED ? REBAR_STANDIN : RUBBLE;
		}

		return switch (layout) {
			case FOYER_CLOSET -> westFoyerCloset(theme, dmg, stage, lx, lz, dy);
			case CRAMPED_STUDIO -> westCrampedStudio(theme, dmg, stage, lx, lz, dy);
			default -> mirrored ? westStandardMirrored(theme, dmg, stage, lx, lz, dy)
					: westStandard(theme, dmg, stage, lx, lz, dy);
		};
	}

	private static BlockState westPublicSpace(long seed, int cellX, int cellZ, int story,
			PublicSpace pub, int var, Damage dmg, int lx, int lz, int dy) {
		BlockState wall = corridorWallFor(seed, cellX, cellZ, story, dmg);
		if (pub == PublicSpace.ICE_VENDING_ALCOVE) {
			boolean arch = lx == 3 && lz >= 10 && lz <= 13 && dy >= 1 && dy <= 3;
			if (arch) return AIR;
			if (lx == 3 || lx >= 9 || lz == 8 || lz >= 15) return wall;
			if (dy == 1) {
				if (var == 0) {
					if (lx == 8 && lz == 10) return VENDING_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
					if (lx == 8 && lz == 11) return ICE_MACHINE_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
					if (lx == 8 && lz == 13) return STORAGE_BIN;
					if (lx == 5 && lz == 14) return CHAIR;
					if (lx == 6 && lz == 14) return CUP_STANDIN;
				} else {
					if (lx == 8 && lz == 10) return ICE_MACHINE_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
					if (lx == 8 && lz == 11) return VENDING_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
					if (lx == 7 && lz == 14) return TABLE;
					if (lx == 6 && lz == 14) return CUP_STANDIN;
					if (lx == 4 && lz == 9) return CHAIR;
				}
			}
			if (dy == 2 && lx == 8 && lz == 14) return BREAKER_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			return AIR;
		}
		boolean perimeter = lx == 3 || lx == 11 || lz == 8 || lz == 23;
		if (perimeter) {
			if (lx == 3 && lz == 11 && (dy == 1 || dy == 2)) {
				return apartmentDoor(seed, cellX, cellZ, story, 511, Direction.WEST, dy, dmg, true);
			}
			return wall;
		}
		if (dmg != Damage.INTACT && dy == 1 && Level13Plan.isClusterDebris(seed, cellX, cellZ, story, lx, lz)
				&& !(lx == 7 && lz == 10) && !(lx == 8 && lz == 12)) {
			return dmg == Damage.DESTROYED ? REBAR_STANDIN : RUBBLE;
		}
		switch (pub) {
			case LAUNDRY_ROOM -> {
				if (dy == 1) {
					if (var == 0) {
						if (lx == 4 && lz >= 14 && lz <= 17) return WASHER_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
						if (lx == 10 && lz >= 14 && lz <= 16) return LAUNDRY_STANDIN;
						if (lx == 7 && (lz == 15 || lz == 16)) return DINETTE_STANDIN;
						if (lx == 7 && lz == 12) return TABLE;
						if (lx == 9 && lz == 21) return MOP_BUCKET_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
						if (lx == 10 && lz == 10) return STORAGE_BIN;
					} else {
						if (lx == 10 && lz >= 12 && lz <= 15) return WASHER_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
						if (lx == 4 && lz >= 15 && lz <= 17) return LAUNDRY_STANDIN;
						if (lx == 7 && lz == 18) return DINETTE_STANDIN;
						if (lx == 7 && lz == 12) return CHAIR;
						if (lx == 5 && lz == 21) return MOP_BUCKET_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
						if (lx == 4 && lz == 21) return BOX_CARDBOARD;
					}
				} else if (dy == 2) {
					if (var == 0 && lx == 7 && lz == 9) return WALL_CABINET.setValue(StairBlock.FACING, Direction.SOUTH);
					if (var == 1 && lx == 10 && lz == 18) return WALL_CABINET.setValue(StairBlock.FACING, Direction.WEST);
				}
			}
			case JANITOR_CLOSET -> {
				if (dy == 1) {
					if (var == 0) {
						if (lx == 5 && lz == 10) return MOP_BUCKET_STANDIN.setValue(StairBlock.FACING, Direction.SOUTH);
						if (lx == 7 && lz == 10) return COUNTER;
						if (lx == 10 && (lz == 12 || lz == 13)) return BOOKSHELF_STANDIN;
						if (lx == 10 && (lz == 15 || lz == 16)) return STORAGE_BIN;
						if (lx == 4 && (lz == 16 || lz == 18)) return BOX_CARDBOARD;
						if (lx == 4 && lz == 20) return LAUNDRY_STANDIN;
					} else {
						if (lx == 5 && lz == 14) return MOP_BUCKET_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
						if (lx == 8 && lz == 12) return BOOKSHELF_STANDIN;
						if (lx == 4 && (lz == 18 || lz == 19)) return STORAGE_BIN;
						if (lx == 10 && (lz == 18 || lz == 20)) return BOX_CARDBOARD;
						if (lx == 5 && lz == 20) return TABLE;
					}
				} else if (dy == 2) {
					if (var == 0 && lx == 7 && lz == 10) return LEDGER_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
					if (var == 0 && lx == 10 && lz == 18) return BREAKER_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
					if (var == 1 && lx == 8 && lz == 12) return LEDGER_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
					if (var == 1 && lx == 4 && lz == 15) return BREAKER_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
				}
			}
			case MAILBOX_LOBBY -> {
				if (dy == 1 || dy == 2) {
					if (lx == 10 && lz >= 11 && lz <= 16) return MAILBOX_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
					if (var == 1 && lx == 4 && lz >= 14 && lz <= 17) return MAILBOX_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
				}
				if (dy == 1) {
					if (var == 0) {
						if (lx == 6 && lz == 14) return DINETTE_STANDIN;
						if (lx == 6 && lz == 15) return CHAIR;
						if (lx == 4 && lz == 14) return BOOKS_STACK_STANDIN;
						if (lx == 4 && lz == 16) return STORAGE_BIN;
					} else {
						if (lx == 7 && lz == 15) return DINETTE_STANDIN;
						if (lx == 7 && lz == 13) return BOOKS_STACK_STANDIN;
						if (lx == 10 && lz == 18) return BOX_CARDBOARD;
					}
				} else if (dy == 2 && var == 0 && lx == 4 && lz == 10) {
					return CALENDAR_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
				}
			}
			default -> {}
		}
		return AIR;
	}

	private static BlockState westStandard(RoomTheme theme, Damage dmg, LifeStage stage, int lx, int lz, int dy) {
		if (dy == 1) {
			if (lx == 10 && lz == 9) return FRIDGE;
			if ((lx == 8 || lx == 9) && lz == 9) return COUNTER;
			if (lx == 7 && lz == 9) return MICROWAVE_STANDIN;
			if (lx == 4 && lz == 9) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			if (lx == 4 && lz == 10) return SHOES_STANDIN;
			if (lx == 4 && lz == 12) return SATCHEL_STANDIN;
			if ((lx == 5 || lx == 6) && lz == 13) return SOFA;
			if (lx == 5 && lz == 10) return tvState(theme, dmg, stage, Direction.SOUTH);
			if (lx == 7 && lz == 11) {
				return switch (theme) {
					case RESIDENT -> DINETTE_STANDIN;
					case BNTG_283 -> TABLE;
					default -> BOX_CARDBOARD;
				};
			}
			if (lx == 7 && lz == 12 && (theme == RoomTheme.BNTG_283 || theme == RoomTheme.RESIDENT)) return CHAIR;
			if (lx == 10 && lz == 12) return BOOKSHELF_STANDIN;
			if (lx == 10 && lz == 14) return RADIATOR_STANDIN;
			// Life-stage living details (never touch door paths)
			if (stage == LifeStage.NEWLY_MOVED_IN && lx == 8 && lz == 13) return BOX_CARDBOARD;
			if (stage == LifeStage.LANGUISHING && lx == 6 && lz == 11) return MEAL_STANDIN;
			if (stage == LifeStage.LANGUISHING && lx == 8 && lz == 12) return BOOKS_STACK_STANDIN;
			if (stage == LifeStage.DECADE_VANISHED && lx == 6 && lz == 11) return CUP_STANDIN;
			if (stage == LifeStage.DECADE_VANISHED && lx == 8 && lz == 11) return MEAL_STANDIN;
			// Bedroom (head (4,19), foot (4,20) strictly AIR)
			if (lx == 4 && lz == 17) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			if (lx == 4 && lz == 18) return theme == RoomTheme.BNTG_283 ? LAMP_WICKER : LAMP_SWING;
			if (lx == 4 && lz == 19) return theme == RoomTheme.BNTG_283 ? BED_BNTG : BED_RESIDENT;
			if (lx == 7 && lz == 18) return WARDROBE_LOW;
			if (lx == 7 && lz == 21) return LAUNDRY_STANDIN;
			if (lx == 6 && lz == 22) return STORAGE_BIN;
			// Bathroom
			if (lx == 10 && lz == 18) return VANITY_STANDIN;
			if (lx == 10 && lz == 20) return TOILET_STANDIN;
			if (lx == 10 && lz == 22) return BATH_TUB;
		}
		if (dy == 2) {
			if (lx == 10 && lz == 9) return FRIDGE;
			if ((lx == 8 || lx == 9) && lz == 9) return WALL_CABINET.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 7 && lz == 18) return WARDROBE_HIGH;
			if ((lx == 5 || lx == 6) && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 10 && lz == 19) return TOWEL_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			if (lx == 10 && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
			if ((stage == LifeStage.LANGUISHING || stage == LifeStage.DECADE_VANISHED) && lx == 10 && lz == 13) {
				return CALENDAR_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			}
		}
		return AIR;
	}

	private static BlockState westStandardMirrored(RoomTheme theme, Damage dmg, LifeStage stage, int lx, int lz, int dy) {
		if (dy == 1) {
			// Kitchen swapped to west (lx 4..7, lz 9), leaving entrance (3,11) & corridor free
			if (lx == 4 && lz == 9) return FRIDGE;
			if ((lx == 5 || lx == 6) && lz == 9) return COUNTER;
			if (lx == 7 && lz == 9) return MICROWAVE_STANDIN;
			if (lx == 10 && lz == 9) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			if (lx == 4 && lz == 10) return SHOES_STANDIN;
			if (lx == 4 && lz == 12) return SATCHEL_STANDIN;
			if ((lx == 8 || lx == 9) && lz == 13) return SOFA;
			if (lx == 9 && lz == 10) return tvState(theme, dmg, stage, Direction.SOUTH);
			if (lx == 7 && lz == 12) return theme == RoomTheme.BNTG_283 ? TABLE : DINETTE_STANDIN;
			if (lx == 7 && lz == 13) return CHAIR;
			if (lx == 10 && lz == 12) return BOOKSHELF_STANDIN;
			if (lx == 10 && lz == 14) return RADIATOR_STANDIN;
			if (stage == LifeStage.NEWLY_MOVED_IN && lx == 6 && lz == 12) return BOX_CARDBOARD;
			if (stage == LifeStage.LANGUISHING && lx == 8 && lz == 11) return MEAL_STANDIN;
			if (stage == LifeStage.LANGUISHING && lx == 6 && lz == 13) return BOOKS_STACK_STANDIN;
			if (stage == LifeStage.DECADE_VANISHED && lx == 8 && lz == 11) return CUP_STANDIN;
			// Mirrored Bathroom (lx 4..5, lz 17..22; door at (5,16))
			if (lx == 4 && lz == 18) return VANITY_STANDIN;
			if (lx == 4 && lz == 20) return TOILET_STANDIN;
			if (lx == 4 && lz == 22) return BATH_TUB;
			// Mirrored Bedroom (lx 7..10, lz 17..22; door at (9,16); bed head (10,19), foot (10,20) AIR)
			if (lx == 10 && lz == 17) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			if (lx == 10 && lz == 18) return theme == RoomTheme.BNTG_283 ? LAMP_WICKER : LAMP_SWING;
			if (lx == 10 && lz == 19) return theme == RoomTheme.BNTG_283 ? BED_BNTG : BED_RESIDENT;
			if (lx == 7 && lz == 18) return WARDROBE_LOW;
			if (lx == 7 && lz == 21) return LAUNDRY_STANDIN;
			if (lx == 8 && lz == 22) return STORAGE_BIN;
		}
		if (dy == 2) {
			if (lx == 4 && lz == 9) return FRIDGE;
			if ((lx == 5 || lx == 6) && lz == 9) return WALL_CABINET.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 4 && lz == 19) return TOWEL_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
			if (lx == 4 && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			if (lx == 7 && lz == 18) return WARDROBE_HIGH;
			if ((lx == 8 || lx == 9) && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.SOUTH);
			if ((stage == LifeStage.LANGUISHING || stage == LifeStage.DECADE_VANISHED) && lx == 10 && lz == 13) {
				return CALENDAR_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			}
		}
		return AIR;
	}

	private static BlockState westFoyerCloset(RoomTheme theme, Damage dmg, LifeStage stage, int lx, int lz, int dy) {
		if (dy == 1) {
			// Foyer coat wardrobe + shoes/satchel tucked inside lx 4..5, lz 9..13
			if (lx == 4 && lz == 9) return WARDROBE_LOW;
			if (lx == 5 && lz == 9) return SHOES_STANDIN;
			if (lx == 5 && lz == 10) return SATCHEL_STANDIN;
			if (lx == 4 && lz == 13) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST);
			// Kitchen lx 7..10, lz 9
			if (lx == 10 && lz == 9) return FRIDGE;
			if ((lx == 8 || lx == 9) && lz == 9) return COUNTER;
			if (lx == 7 && lz == 9) return MICROWAVE_STANDIN;
			// Main room + dining corner
			if ((lx == 7 || lx == 8) && lz == 13) return SOFA;
			if (lx == 7 && lz == 11) return tvState(theme, dmg, stage, Direction.SOUTH);
			if (lx == 4 && lz == 14) return theme == RoomTheme.BNTG_283 ? TABLE : DINETTE_STANDIN;
			if (lx == 4 && lz == 15) return CHAIR;
			if (lx == 10 && lz == 12) return BOOKSHELF_STANDIN;
			if (lx == 10 && lz == 14) return RADIATOR_STANDIN;
			if (stage == LifeStage.NEWLY_MOVED_IN && lx == 8 && lz == 14) return BOX_CARDBOARD;
			if (stage == LifeStage.LANGUISHING && lx == 7 && lz == 12) return MEAL_STANDIN;
			if (stage == LifeStage.LANGUISHING && lx == 9 && lz == 12) return BOOKS_STACK_STANDIN;
			if (stage == LifeStage.DECADE_VANISHED && lx == 8 && lz == 12) return CUP_STANDIN;
			// Bedroom with walk-in closet nook (lx 7, lz 17..21)
			if (lx == 4 && lz == 17) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			if (lx == 4 && lz == 18) return theme == RoomTheme.BNTG_283 ? LAMP_WICKER : LAMP_SWING;
			if (lx == 4 && lz == 19) return theme == RoomTheme.BNTG_283 ? BED_BNTG : BED_RESIDENT;
			if (lx == 7 && lz == 18) return WARDROBE_LOW;
			if (lx == 7 && lz == 19) return STORAGE_BIN;
			if (lx == 7 && lz == 21) return LAUNDRY_STANDIN;
			// Bathroom
			if (lx == 10 && lz == 18) return VANITY_STANDIN;
			if (lx == 10 && lz == 20) return TOILET_STANDIN;
			if (lx == 10 && lz == 22) return BATH_TUB;
		}
		if (dy == 2) {
			if (lx == 4 && lz == 9) return WARDROBE_HIGH;
			if (lx == 10 && lz == 9) return FRIDGE;
			if ((lx == 8 || lx == 9) && lz == 9) return WALL_CABINET.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 7 && lz == 18) return WARDROBE_HIGH;
			if ((lx == 5 || lx == 6) && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 10 && lz == 19) return TOWEL_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			if (lx == 10 && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
			if ((stage == LifeStage.LANGUISHING || stage == LifeStage.DECADE_VANISHED) && lx == 10 && lz == 13) {
				return CALENDAR_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			}
		}
		return AIR;
	}

	private static BlockState westCrampedStudio(RoomTheme theme, Damage dmg, LifeStage stage, int lx, int lz, int dy) {
		if (dy == 1) {
			if (lx == 10 && lz == 9) return FRIDGE;
			if (lx == 9 && lz == 9) return COUNTER;
			if (lx == 8 && lz == 9) return MICROWAVE_STANDIN;
			if (lx == 4 && lz == 9) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			if (lx == 4 && lz == 10) return SHOES_STANDIN;
			if (lx == 4 && lz == 12) return SATCHEL_STANDIN;
			// Studio layout: sofa at lz=16 facing TV at lz=13, bed right behind sofa at (5,19) -> claustrophobic 2-block gap!
			if (lx == 6 && lz == 13) return tvState(theme, dmg, stage, Direction.SOUTH);
			if ((lx == 5 || lx == 6) && lz == 16) return SOFA;
			if (lx == 7 && lz == 12) return theme == RoomTheme.BNTG_283 ? TABLE : DINETTE_STANDIN;
			if (lx == 7 && lz == 13) return CHAIR;
			if (lx == 4 && lz == 14) return RADIATOR_STANDIN;
			if (lx == 4 && lz == 16) return BOOKSHELF_STANDIN;
			if (lx == 4 && lz == 17) return WARDROBE_LOW;
			if (lx == 4 && lz == 19) return theme == RoomTheme.BNTG_283 ? LAMP_WICKER : LAMP_SWING;
			if (lx == 5 && lz == 19) return theme == RoomTheme.BNTG_283 ? BED_BNTG : BED_RESIDENT;
			if (lx == 4 && lz == 21) return LAUNDRY_STANDIN;
			if (lx == 6 && lz == 22) return STORAGE_BIN;
			if (stage == LifeStage.NEWLY_MOVED_IN && lx == 7 && lz == 15) return BOX_CARDBOARD;
			if (stage == LifeStage.LANGUISHING && lx == 6 && lz == 14) return MEAL_STANDIN;
			if (stage == LifeStage.LANGUISHING && lx == 7 && lz == 18) return BOOKS_STACK_STANDIN;
			if (stage == LifeStage.DECADE_VANISHED && lx == 6 && lz == 14) return CUP_STANDIN;
			// Compact Bathroom lx 9..10, lz 17..22
			if (lx == 10 && lz == 18) return VANITY_STANDIN;
			if (lx == 10 && lz == 20) return TOILET_STANDIN;
			if (lx == 10 && lz == 22) return BATH_TUB;
		}
		if (dy == 2) {
			if (lx == 10 && lz == 9) return FRIDGE;
			if (lx == 9 && lz == 9) return WALL_CABINET.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 4 && lz == 17) return WARDROBE_HIGH;
			if (lx == 10 && lz == 19) return TOWEL_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			if (lx == 10 && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
			if ((stage == LifeStage.LANGUISHING || stage == LifeStage.DECADE_VANISHED) && lx == 10 && lz == 13) {
				return CALENDAR_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			}
		}
		return AIR;
	}

	private static BlockState eastApartmentBlock(long seed, int cellX, int cellZ, int story, int lx, int lz, int dy) {
		Damage dmg = Level13Plan.cellDamage(seed, cellX, cellZ, story);
		PublicSpace pub = Level13Plan.publicSpace(seed, cellX, cellZ, story, true);
		if (pub != PublicSpace.NONE) {
			return eastPublicSpace(seed, cellX, cellZ, story, pub, Level13Plan.publicVariant(seed, cellX, cellZ, story, true), dmg, lx, lz, dy);
		}
		if (isEastFloorCollapse(seed, cellX, cellZ, story, dmg, lx, lz)) return AIR;

		RoomTheme theme = Level13Plan.roomTheme(seed, cellX, cellZ, story, true);
		AptLayout layout = Level13Plan.apartmentLayout(seed, cellX, cellZ, story, true);
		boolean mirrored = Level13Plan.apartmentMirrored(seed, cellX, cellZ, story, true);
		LifeStage stage = Level13Plan.lifeStage(seed, cellX, cellZ, story, true);
		BlockState wall = wallFor(theme, dmg);

		// Perimeter walls: lx in 12..23, lz in 3..23 (north corridor lz=2, east cell boundary lx=23, south lz=23)
		boolean perimeter = lx == 12 || lx == 23 || lz == 3 || lz == 23;
		if (perimeter) {
			if (lz == 3 && lx == 16 && (dy == 1 || dy == 2)) {
				return apartmentDoor(seed, cellX, cellZ, story, 601, Direction.NORTH, dy, dmg,
						stage == LifeStage.DECADE_VANISHED);
			}
			if (dmg == Damage.DESTROYED && Level13Plan.isClusterBreach(seed, cellX, cellZ, story, lx, lz, dy)) {
				return dy == 1 && Level13Plan.isClusterDebris(seed, cellX, cellZ, story, lx, lz) ? REBAR_STANDIN : AIR;
			}
			boolean corridorFace = lz == 3 || lx == 23 || lz == 23;
			return corridorFace ? corridorWallFor(seed, cellX, cellZ, story, dmg) : wall;
		}

		if (layout == AptLayout.CRAMPED_STUDIO) {
			if (lz == 15 && lx >= 18) {
				if (lx == 20 && (dy == 1 || dy == 2)) {
					return apartmentDoor(seed, cellX, cellZ, story, 603, Direction.NORTH, dy, dmg, false);
				}
				return wall;
			}
			if (lx == 18 && lz >= 16) return wall;
		} else {
			if (layout == AptLayout.FOYER_CLOSET && lz == 6 && lx >= 16 && lx <= 18) {
				return wall; // foyer shield stub wall separating entrance & TV back
			}
			if (lz == 14) {
				if (lx == 15 && (dy == 1 || dy == 2)) {
					return apartmentDoor(seed, cellX, cellZ, story, 602, Direction.NORTH, dy, dmg, false);
				}
				if (lx == 20 && (dy == 1 || dy == 2)) {
					return apartmentDoor(seed, cellX, cellZ, story, 603, Direction.NORTH, dy, dmg, false);
				}
				return wall;
			}
			if (layout == AptLayout.WIDE_SUITE && lz == 18 && lx <= 17) {
				if (lx == 15 && (dy == 1 || dy == 2)) {
					return apartmentDoor(seed, cellX, cellZ, story, 604, Direction.NORTH, dy, dmg, false);
				}
				return wall;
			}
			if (lx == (mirrored ? 17 : 18) && lz >= 15) return wall;
		}

		if (dmg != Damage.INTACT && dy == 1
				&& Level13Plan.isClusterDebris(seed, cellX, cellZ, story, lx, lz)
				&& !(lx == 13 && lz == 20) && !(lx == 13 && lz == 21) && !(lx == 15 && lz == 19) && !(lx == 22 && lz == 20)
				&& !(lx == 13 && lz == 19) && !(lx == 22 && lz == 19) && !(lx == 15 && lz == 18)) {
			return dmg == Damage.DESTROYED ? REBAR_STANDIN : RUBBLE;
		}

		return switch (layout) {
			case FOYER_CLOSET -> eastFoyerCloset(theme, dmg, stage, lx, lz, dy);
			case CRAMPED_STUDIO -> eastCrampedStudio(theme, dmg, stage, lx, lz, dy);
			case WIDE_SUITE -> eastWideSuite(theme, dmg, stage, lx, lz, dy);
			default -> mirrored ? eastStandardMirrored(theme, dmg, stage, lx, lz, dy)
					: eastStandard(theme, dmg, stage, lx, lz, dy);
		};
	}

	private static BlockState eastPublicSpace(long seed, int cellX, int cellZ, int story,
			PublicSpace pub, int var, Damage dmg, int lx, int lz, int dy) {
		BlockState wall = corridorWallFor(seed, cellX, cellZ, story, dmg);
		if (pub == PublicSpace.ICE_VENDING_ALCOVE) {
			boolean arch = lz == 3 && lx >= 15 && lx <= 18 && dy >= 1 && dy <= 3;
			if (arch) return AIR;
			if (lz == 3 || lz >= 9 || lx <= 13 || lx >= 20) return wall;
			if (dy == 1) {
				if (var == 0) {
					if (lx == 15 && lz == 8) return ICE_MACHINE_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
					if (lx == 16 && lz == 8) return VENDING_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
					if (lx == 18 && lz == 8) return STORAGE_BIN;
					if (lx == 19 && lz == 5) return CHAIR;
				} else {
					if (lx == 16 && lz == 8) return VENDING_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
					if (lx == 17 && lz == 8) return ICE_MACHINE_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
					if (lx == 14 && lz == 6) return TABLE;
					if (lx == 14 && lz == 7) return CUP_STANDIN;
					if (lx == 14 && lz == 8) return MOP_BUCKET_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
				}
			}
			if (dy == 2 && var == 0 && lx == 19 && lz == 7) {
				return BREAKER_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			}
			return AIR;
		}
		boolean perimeter = lx == 12 || lx == 23 || lz == 3 || lz == 23;
		if (perimeter) {
			if (lz == 3 && lx == 16 && (dy == 1 || dy == 2)) {
				return apartmentDoor(seed, cellX, cellZ, story, 611, Direction.NORTH, dy, dmg, true);
			}
			return wall;
		}
		if (dmg != Damage.INTACT && dy == 1 && Level13Plan.isClusterDebris(seed, cellX, cellZ, story, lx, lz)
				&& !(lx == 18 && lz == 8) && !(lx == 14 && lz == 9)) {
			return dmg == Damage.DESTROYED ? REBAR_STANDIN : RUBBLE;
		}
		switch (pub) {
			case LAUNDRY_ROOM -> {
				if (dy == 1) {
					if (var == 0) {
						if (lx == 22 && lz >= 7 && lz <= 10) return WASHER_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
						if (lx == 13 && lz >= 8 && lz <= 10) return LAUNDRY_STANDIN;
						if (lx == 17 && (lz == 9 || lz == 10)) return DINETTE_STANDIN;
						if (lx == 21 && lz == 16) return MOP_BUCKET_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
						if (lx == 22 && lz == 18) return STORAGE_BIN;
					} else {
						if (lz == 22 && lx >= 15 && lx <= 18) return WASHER_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
						if (lx == 22 && lz >= 14 && lz <= 16) return LAUNDRY_STANDIN;
						if (lx == 17 && lz == 16) return DINETTE_STANDIN;
						if (lx == 14 && lz == 20) return MOP_BUCKET_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
						if (lx == 18 && lz == 12) return CHAIR;
					}
				} else if (dy == 2 && var == 0 && lx == 18 && lz == 4) {
					return WALL_CABINET.setValue(StairBlock.FACING, Direction.SOUTH);
				}
			}
			case JANITOR_CLOSET -> {
				if (dy == 1) {
					if (var == 0) {
						if (lx == 19 && lz == 6) return MOP_BUCKET_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
						if (lx == 18 && lz == 8) return COUNTER;
						if (lx == 22 && (lz == 7 || lz == 8)) return BOOKSHELF_STANDIN;
						if (lx == 22 && lz == 10) return STORAGE_BIN;
						if (lx == 13 && (lz == 12 || lz == 14)) return BOX_CARDBOARD;
					} else {
						if (lx == 14 && lz == 9) return BOOKSHELF_STANDIN;
						if (lx == 17 && lz == 11) return MOP_BUCKET_STANDIN.setValue(StairBlock.FACING, Direction.NORTH);
						if (lx == 21 && lz == 15) return LAUNDRY_STANDIN;
						if (lx == 22 && lz == 17) return BOX_CARDBOARD;
						if (lx == 14 && lz == 18) return STORAGE_BIN;
					}
				} else if (dy == 2) {
					if (var == 0 && lx == 18 && lz == 8) return LEDGER_STANDIN.setValue(StairBlock.FACING, Direction.SOUTH);
					if (var == 0 && lx == 22 && lz == 12) return BREAKER_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
					if (var == 1 && lx == 14 && lz == 9) return LEDGER_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
					if (var == 1 && lx == 13 && lz == 13) return BREAKER_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
				}
			}
			case MAILBOX_LOBBY -> {
				if (dy == 1 || dy == 2) {
					if (lx == 22 && lz >= 6 && lz <= 11) return MAILBOX_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
					if (var == 1 && lx == 13 && lz >= 7 && lz <= 11) return MAILBOX_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
				}
				if (dy == 1) {
					if (var == 0) {
						if (lx == 17 && lz == 8) return DINETTE_STANDIN;
						if (lx == 17 && lz == 9) return CHAIR;
						if (lx == 14 && lz == 8) return BOOKS_STACK_STANDIN;
						if (lx == 13 && lz == 10) return BOX_CARDBOARD;
					} else {
						if (lx == 17 && lz == 9) return DINETTE_STANDIN;
						if (lx == 17 && lz == 10) return BOOKS_STACK_STANDIN;
						if (lx == 20 && lz == 15) return STORAGE_BIN;
					}
				} else if (dy == 2 && var == 0 && lx == 13 && lz == 12) {
					return CALENDAR_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
				}
			}
			default -> {}
		}
		return AIR;
	}

	private static BlockState eastStandard(RoomTheme theme, Damage dmg, LifeStage stage, int lx, int lz, int dy) {
		if (dy == 1) {
			if (lx == 22 && lz == 4) return FRIDGE;
			if ((lx == 20 || lx == 21) && lz == 4) return COUNTER;
			if (lx == 19 && lz == 4) return MICROWAVE_STANDIN;
			if (lx == 13 && lz == 4) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			if (lx == 15 && lz == 4) return SHOES_STANDIN;
			if (lx == 17 && lz == 4) return SATCHEL_STANDIN;
			if ((lx == 15 || lx == 16) && lz == 9) return SOFA;
			if (lx == 15 && lz == 6) return tvState(theme, dmg, stage, Direction.SOUTH);
			if (lx == 19 && lz == 8) {
				return switch (theme) {
					case RESIDENT -> DINETTE_STANDIN;
					case BNTG_283 -> TABLE;
					default -> BOX_CARDBOARD;
				};
			}
			if ((lx == 19 && lz == 9 || lx == 20 && lz == 8) && (theme == RoomTheme.BNTG_283 || theme == RoomTheme.RESIDENT)) {
				return CHAIR;
			}
			if (lx == 22 && lz == 9) return BOOKSHELF_STANDIN;
			if (lx == 22 && lz == 11) return RADIATOR_STANDIN;
			if (lx == 14 && lz == 12 && theme == RoomTheme.VACANT) return BOX_CARDBOARD;
			if (stage == LifeStage.NEWLY_MOVED_IN && lx == 17 && lz == 12) return BOX_CARDBOARD;
			if (stage == LifeStage.LANGUISHING && lx == 16 && lz == 7) return MEAL_STANDIN;
			if (stage == LifeStage.LANGUISHING && lx == 18 && lz == 11) return BOOKS_STACK_STANDIN;
			if (stage == LifeStage.DECADE_VANISHED && lx == 16 && lz == 7) return CUP_STANDIN;
			if (stage == LifeStage.DECADE_VANISHED && lx == 18 && lz == 10) return MEAL_STANDIN;
			// Bedroom (head (13,19), foot (13,20) AIR)
			if (lx == 13 && lz == 15) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			if (lx == 14 && lz == 19) return theme == RoomTheme.BNTG_283 ? LAMP_WICKER : LAMP_SWING;
			if (lx == 13 && lz == 19) return theme == RoomTheme.BNTG_283 ? BED_BNTG : BED_RESIDENT;
			if (lx == 17 && lz == 17) return WARDROBE_LOW;
			if (lx == 17 && lz == 21) return LAUNDRY_STANDIN;
			if (lx == 16 && lz == 21) return STORAGE_BIN;
			// Bathroom
			if (lx == 22 && lz == 17) return VANITY_STANDIN;
			if (lx == 22 && lz == 19) return TOILET_STANDIN;
			if (lx == 22 && lz == 22) return BATH_TUB;
		}
		if (dy == 2) {
			if (lx == 22 && lz == 4) return FRIDGE;
			if ((lx == 20 || lx == 21) && lz == 4) return WALL_CABINET.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 17 && lz == 17) return WARDROBE_HIGH;
			if ((lx == 15 || lx == 16) && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 22 && lz == 18) return TOWEL_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			if (lx == 22 && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
			if ((stage == LifeStage.LANGUISHING || stage == LifeStage.DECADE_VANISHED) && lx == 22 && lz == 10) {
				return CALENDAR_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			}
		}
		return AIR;
	}

	private static BlockState eastStandardMirrored(RoomTheme theme, Damage dmg, LifeStage stage, int lx, int lz, int dy) {
		if (dy == 1) {
			// Kitchen on west north wall (lx 13..15, lz 4) leaving (16,4) doorway clear
			if (lx == 13 && lz == 4) return FRIDGE;
			if (lx == 14 && lz == 4) return COUNTER;
			if (lx == 15 && lz == 4) return MICROWAVE_STANDIN;
			if (lx == 17 && lz == 4) return SHOES_STANDIN;
			if (lx == 18 && lz == 4) return SATCHEL_STANDIN;
			if (lx == 22 && lz == 4) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			if ((lx == 19 || lx == 20) && lz == 9) return SOFA;
			if (lx == 19 && lz == 6) return tvState(theme, dmg, stage, Direction.SOUTH);
			if (lx == 18 && lz == 11) return theme == RoomTheme.BNTG_283 ? TABLE : DINETTE_STANDIN;
			if (lx == 17 && lz == 11) return CHAIR;
			if (lx == 22 && lz == 9) return BOOKSHELF_STANDIN;
			if (lx == 22 && lz == 12) return RADIATOR_STANDIN;
			if (stage == LifeStage.NEWLY_MOVED_IN && lx == 21 && lz == 6) return BOX_CARDBOARD;
			if (stage == LifeStage.LANGUISHING && lx == 20 && lz == 7) return MEAL_STANDIN;
			if (stage == LifeStage.LANGUISHING && lx == 17 && lz == 9) return BOOKS_STACK_STANDIN;
			if (stage == LifeStage.DECADE_VANISHED && lx == 20 && lz == 7) return CUP_STANDIN;
			// Mirrored Bathroom (lx 13..16, lz 15..22, door (15,14))
			if (lx == 13 && lz == 17) return VANITY_STANDIN;
			if (lx == 13 && lz == 19) return TOILET_STANDIN;
			if (lx == 13 && lz == 22) return BATH_TUB;
			// Mirrored Bedroom (lx 18..22, lz 15..22, door (20,14); bed head (22,19), foot (22,20) AIR)
			if (lx == 22 && lz == 15) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			if (lx == 21 && lz == 19) return theme == RoomTheme.BNTG_283 ? LAMP_WICKER : LAMP_SWING;
			if (lx == 22 && lz == 19) return theme == RoomTheme.BNTG_283 ? BED_BNTG : BED_RESIDENT;
			if (lx == 18 && lz == 17) return WARDROBE_LOW;
			if (lx == 18 && lz == 21) return LAUNDRY_STANDIN;
			if (lx == 19 && lz == 21) return STORAGE_BIN;
		}
		if (dy == 2) {
			if (lx == 13 && lz == 4) return FRIDGE;
			if (lx == 14 && lz == 4) return WALL_CABINET.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 13 && lz == 18) return TOWEL_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
			if (lx == 13 && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			if (lx == 18 && lz == 17) return WARDROBE_HIGH;
			if ((lx == 20 || lx == 21) && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.SOUTH);
			if ((stage == LifeStage.LANGUISHING || stage == LifeStage.DECADE_VANISHED) && lx == 22 && lz == 10) {
				return CALENDAR_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			}
		}
		return AIR;
	}

	private static BlockState eastFoyerCloset(RoomTheme theme, Damage dmg, LifeStage stage, int lx, int lz, int dy) {
		if (dy == 1) {
			if (lx == 13 && lz == 5) return WARDROBE_LOW;
			if (lx == 14 && lz == 4) return SHOES_STANDIN;
			if (lx == 17 && lz == 4) return SATCHEL_STANDIN;
			if (lx == 13 && lz == 6) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST);
			if (lx == 22 && lz == 4) return FRIDGE;
			if ((lx == 20 || lx == 21) && lz == 4) return COUNTER;
			if (lx == 19 && lz == 4) return MICROWAVE_STANDIN;
			if (lx == 17 && lz == 7) return tvState(theme, dmg, stage, Direction.SOUTH);
			if ((lx == 16 || lx == 17) && lz == 10) return SOFA;
			if (lx == 20 && lz == 8) return theme == RoomTheme.BNTG_283 ? TABLE : DINETTE_STANDIN;
			if (lx == 20 && lz == 9) return CHAIR;
			if (lx == 22 && lz == 9) return BOOKSHELF_STANDIN;
			if (lx == 22 && lz == 11) return RADIATOR_STANDIN;
			if (stage == LifeStage.NEWLY_MOVED_IN && lx == 14 && lz == 11) return BOX_CARDBOARD;
			if (stage == LifeStage.LANGUISHING && lx == 17 && lz == 8) return MEAL_STANDIN;
			if (stage == LifeStage.LANGUISHING && lx == 18 && lz == 11) return BOOKS_STACK_STANDIN;
			if (stage == LifeStage.DECADE_VANISHED && lx == 17 && lz == 8) return CUP_STANDIN;
			if (lx == 13 && lz == 15) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			if (lx == 14 && lz == 19) return theme == RoomTheme.BNTG_283 ? LAMP_WICKER : LAMP_SWING;
			if (lx == 13 && lz == 19) return theme == RoomTheme.BNTG_283 ? BED_BNTG : BED_RESIDENT;
			if (lx == 17 && lz == 17) return WARDROBE_LOW;
			if (lx == 17 && lz == 19) return STORAGE_BIN;
			if (lx == 17 && lz == 21) return LAUNDRY_STANDIN;
			if (lx == 22 && lz == 17) return VANITY_STANDIN;
			if (lx == 22 && lz == 19) return TOILET_STANDIN;
			if (lx == 22 && lz == 22) return BATH_TUB;
		}
		if (dy == 2) {
			if (lx == 13 && lz == 5) return WARDROBE_HIGH;
			if (lx == 22 && lz == 4) return FRIDGE;
			if ((lx == 20 || lx == 21) && lz == 4) return WALL_CABINET.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 17 && lz == 17) return WARDROBE_HIGH;
			if ((lx == 15 || lx == 16) && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 22 && lz == 18) return TOWEL_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			if (lx == 22 && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
			if ((stage == LifeStage.LANGUISHING || stage == LifeStage.DECADE_VANISHED) && lx == 22 && lz == 10) {
				return CALENDAR_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			}
		}
		return AIR;
	}

	private static BlockState eastCrampedStudio(RoomTheme theme, Damage dmg, LifeStage stage, int lx, int lz, int dy) {
		if (dy == 1) {
			if (lx == 22 && lz == 4) return FRIDGE;
			if ((lx == 20 || lx == 21) && lz == 4) return COUNTER;
			if (lx == 19 && lz == 4) return MICROWAVE_STANDIN;
			if (lx == 13 && lz == 4) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			if (lx == 15 && lz == 4) return SHOES_STANDIN;
			if (lx == 17 && lz == 4) return SATCHEL_STANDIN;
			// Studio open bedroom/living: TV at (16,10), sofa at (15..16, 13), bed head at (15,18) -> foot (15,19) AIR
			if (lx == 16 && lz == 10) return tvState(theme, dmg, stage, Direction.SOUTH);
			if ((lx == 15 || lx == 16) && lz == 13) return SOFA;
			if (lx == 19 && lz == 8) return theme == RoomTheme.BNTG_283 ? TABLE : DINETTE_STANDIN;
			if (lx == 19 && lz == 9) return CHAIR;
			if (lx == 22 && lz == 9) return RADIATOR_STANDIN;
			if (lx == 13 && lz == 15) return BOOKSHELF_STANDIN;
			if (lx == 13 && lz == 17) return WARDROBE_LOW;
			if (lx == 14 && lz == 18) return theme == RoomTheme.BNTG_283 ? LAMP_WICKER : LAMP_SWING;
			if (lx == 15 && lz == 18) return theme == RoomTheme.BNTG_283 ? BED_BNTG : BED_RESIDENT;
			if (lx == 17 && lz == 21) return LAUNDRY_STANDIN;
			if (lx == 16 && lz == 22) return STORAGE_BIN;
			if (stage == LifeStage.NEWLY_MOVED_IN && lx == 14 && lz == 12) return BOX_CARDBOARD;
			if (stage == LifeStage.LANGUISHING && lx == 16 && lz == 11) return MEAL_STANDIN;
			if (stage == LifeStage.LANGUISHING && lx == 17 && lz == 16) return BOOKS_STACK_STANDIN;
			if (stage == LifeStage.DECADE_VANISHED && lx == 16 && lz == 11) return CUP_STANDIN;
			// Compact Bathroom lx 19..22, lz 16..22
			if (lx == 22 && lz == 17) return VANITY_STANDIN;
			if (lx == 22 && lz == 19) return TOILET_STANDIN;
			if (lx == 22 && lz == 22) return BATH_TUB;
		}
		if (dy == 2) {
			if (lx == 22 && lz == 4) return FRIDGE;
			if ((lx == 20 || lx == 21) && lz == 4) return WALL_CABINET.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 13 && lz == 17) return WARDROBE_HIGH;
			if (lx == 22 && lz == 18) return TOWEL_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			if (lx == 22 && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
			if ((stage == LifeStage.LANGUISHING || stage == LifeStage.DECADE_VANISHED) && lx == 22 && lz == 10) {
				return CALENDAR_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			}
		}
		return AIR;
	}

	private static BlockState eastWideSuite(RoomTheme theme, Damage dmg, LifeStage stage, int lx, int lz, int dy) {
		if (dy == 1) {
			if (lx == 22 && lz == 4) return FRIDGE;
			if ((lx == 20 || lx == 21) && lz == 4) return COUNTER;
			if (lx == 19 && lz == 4) return MICROWAVE_STANDIN;
			if (lx == 13 && lz == 4) return OUTLET_STANDIN.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			if (lx == 15 && lz == 4) return SHOES_STANDIN;
			if (lx == 17 && lz == 4) return SATCHEL_STANDIN;
			// Living + full dining corner
			if (lx == 16 && lz == 6) return tvState(theme, dmg, stage, Direction.SOUTH);
			if ((lx == 15 || lx == 16) && lz == 10) return SOFA;
			if (lx == 21 && lz == 8) return DINETTE_STANDIN;
			if ((lx == 20 || lx == 22) && lz == 8) return CHAIR;
			if (lx == 13 && lz == 10) return BOOKSHELF_STANDIN;
			if (lx == 22 && lz == 11) return RADIATOR_STANDIN;
			// Independent Study Room (lx 13..17, lz 15..17)
			if (lx == 13 && lz == 16) return TABLE;
			if (lx == 14 && lz == 16) return CHAIR;
			if (lx == 13 && lz == 15) return LAMP_WICKER;
			if (lx == 17 && lz == 16) return BOOKSHELF_STANDIN;
			if (lx == 13 && lz == 17) return BOOKS_STACK_STANDIN;
			if (stage == LifeStage.NEWLY_MOVED_IN && lx == 18 && lz == 11) return BOX_CARDBOARD;
			if (stage == LifeStage.LANGUISHING && lx == 16 && lz == 8) return MEAL_STANDIN;
			if (stage == LifeStage.DECADE_VANISHED && lx == 21 && lz == 9) return CUP_STANDIN;
			if (stage == LifeStage.DECADE_VANISHED && lx == 16 && lz == 8) return MEAL_STANDIN;
			// South Master Bedroom (lx 13..17, lz 19..22; bed head (13,20), foot (13,21) AIR)
			if (lx == 14 && lz == 20) return theme == RoomTheme.BNTG_283 ? LAMP_WICKER : LAMP_SWING;
			if (lx == 13 && lz == 20) return theme == RoomTheme.BNTG_283 ? BED_BNTG : BED_RESIDENT;
			if (lx == 17 && lz == 20) return WARDROBE_LOW;
			if (lx == 17 && lz == 22) return LAUNDRY_STANDIN;
			if (lx == 16 && lz == 22) return STORAGE_BIN;
			// Bathroom
			if (lx == 22 && lz == 17) return VANITY_STANDIN;
			if (lx == 22 && lz == 19) return TOILET_STANDIN;
			if (lx == 22 && lz == 22) return BATH_TUB;
		}
		if (dy == 2) {
			if (lx == 22 && lz == 4) return FRIDGE;
			if ((lx == 20 || lx == 21) && lz == 4) return WALL_CABINET.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 17 && lz == 20) return WARDROBE_HIGH;
			if ((lx == 14 || lx == 15) && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.SOUTH);
			if (lx == 22 && lz == 18) return TOWEL_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			if (lx == 22 && lz == 22) return CURTAIN_STANDIN.setValue(StairBlock.FACING, Direction.EAST);
			if ((stage == LifeStage.LANGUISHING || stage == LifeStage.DECADE_VANISHED) && lx == 22 && lz == 10) {
				return CALENDAR_STANDIN.setValue(StairBlock.FACING, Direction.WEST);
			}
		}
		return AIR;
	}

	private static BlockState corridorWallFor(long seed, int cellX, int cellZ, int story, Damage dmg) {
		if (dmg == Damage.DESTROYED) return WALL_RUINED;
		return Level13Plan.isDimGreenCorridor(seed, cellX, cellZ, story) ? WALL_OLIVE_DIM : WALL_CMU;
	}

	private static BlockState wallFor(RoomTheme theme, Damage dmg) {
		if (dmg == Damage.DESTROYED) return WALL_RUINED;
		return switch (theme) {
			case VACANT -> WALL_DRYWALL;
			case RESIDENT -> WALL_WARM;
			case BNTG_283 -> WALL_MOTEL;
			case DIM_GREEN -> WALL_OLIVE_DIM;
		};
	}

	/** Full runtime block state including scene overrides, 283F outpost, exits, 4-state lamps, and l13_* blocks. */
	public static BlockState stateAt(long seed, int x, int y, int z) {
		if (y >= Level13Plan.FLOOR_BASE && y < Level13Plan.TOP_CEILING) {
			BlockState scene = Level13Scenes.overrideAt(x, y, z);
			if (scene != null) return scene;
			BlockState outpost = Level13Outpost.overrideAt(x, y, z);
			if (outpost != null) return outpost;
			BlockState exit = Level13Exits.overrideAt(seed, x, y, z);
			if (exit != null) return exit;
		}
		return placed(blockAt(seed, x, y, z), seed, x, y, z);
	}

	private static BlockState placed(BlockState plan, long seed, int x, int y, int z) {
		if (plan == AIR) return AIR;
		if (plan == BEDROCK) return BEDROCK;
		if (plan == FOUNDATION || plan == FLOOR_SLAB) return Level13Blocks.STAIR_SLAB.defaultBlockState();
		if (plan == WALL_CMU) return Level13Blocks.WALL_CMU.defaultBlockState();
		if (plan == WALL_DRYWALL) return Level13Blocks.WALL_DRYWALL.defaultBlockState();
		if (plan == WALL_WARM) return Level13Blocks.WALL_WARM.defaultBlockState();
		if (plan == WALL_MOTEL) return Level13Blocks.WALL_MOTEL_SAGE.defaultBlockState();
		if (plan == WALL_OLIVE_DIM) return Level13Blocks.WALL_OLIVE_DIM.defaultBlockState();
		if (plan == WALL_RUINED) return Level13Blocks.WALL_RUINED.defaultBlockState();
		if (plan == CEILING) return Level13Blocks.CEILING_POPCORN.defaultBlockState();
		if (plan == FLOOR_TERRAZZO_CTR) return Level13Blocks.FLOOR_TERRAZZO_CENTER.defaultBlockState();
		if (plan == FLOOR_TERRAZZO_EDGE) return Level13Blocks.FLOOR_TERRAZZO_BORDER.defaultBlockState();
		if (plan == FLOOR_CARPET_BROWN) return Level13Blocks.CARPET_BROWN.defaultBlockState();
		if (plan == FLOOR_CARPET_MOTEL) return Level13Blocks.CARPET_MOTEL.defaultBlockState();
		if (plan == FLOOR_WOOD) return Level13Blocks.FLOOR_HARDWOOD.defaultBlockState();
		if (plan == FLOOR_TILE) return Level13Blocks.FLOOR_TILE_ENTRY.defaultBlockState();
		if (plan == FLOOR_LINOLEUM) return Level13Blocks.FLOOR_LINOLEUM_WHITE.defaultBlockState();
		if (plan == ELEVATOR_FRAME) return Level13Blocks.ELEVATOR_FRAME.defaultBlockState();
		if (plan == RUBBLE) return Level13Blocks.RUBBLE.defaultBlockState();
		if (plan == SMOKE_DET) return Level13Blocks.SMOKE_DETECTOR.defaultBlockState();
		if (plan == LAUNDRY_STANDIN) return Level13Blocks.LAUNDRY_BASKET.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		if (plan == SATCHEL_STANDIN) return Level13Blocks.BLACK_SATCHEL.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		if (plan == SHOES_STANDIN) return Level13Blocks.FLOOR_SHOES.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);

		if (plan.getBlock() == Blocks.STONE_BRICK_STAIRS) {
			return Level13Blocks.STAIR_STEPS.defaultBlockState()
					.setValue(StairBlock.FACING, plan.getValue(StairBlock.FACING))
					.setValue(StairBlock.HALF, plan.getValue(StairBlock.HALF));
		}
		if (plan.getBlock() == Blocks.IRON_DOOR) {
			return Level13Blocks.DOOR_ELEVATOR.defaultBlockState()
					.setValue(DoorBlock.FACING, plan.getValue(DoorBlock.FACING))
					.setValue(DoorBlock.HALF, plan.getValue(DoorBlock.HALF));
		}
		if (plan.getBlock() == Blocks.OAK_DOOR) {
			return Level13Blocks.DOOR_WHITE.defaultBlockState()
					.setValue(DoorBlock.FACING, plan.getValue(DoorBlock.FACING))
					.setValue(DoorBlock.HALF, plan.getValue(DoorBlock.HALF))
					.setValue(DoorBlock.OPEN, plan.getValue(DoorBlock.OPEN));
		}
		if (plan.getBlock() == Blocks.QUARTZ_STAIRS) {
			return Level13Blocks.CROWN_MOLDING.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.BIRCH_STAIRS) {
			return Level13Blocks.WALL_CABINET_WHITE.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.OAK_STAIRS) {
			return Level13Blocks.EXIT_SIGN_RED.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.SPRUCE_STAIRS) {
			return Level13Blocks.REALLIANCE_POSTER.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.ACACIA_STAIRS) {
			return Level13Blocks.TAB_CURTAIN.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.JUNGLE_STAIRS) {
			return Level13Blocks.TOWEL_RACK.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.DARK_OAK_STAIRS) {
			return Level13Blocks.WALL_CALENDAR.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.COBBLESTONE_STAIRS) {
			return Level13Blocks.APT_PLATE.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.BRICK_STAIRS) {
			ElevatorState eState = Level13Plan.elevatorState(seed, Level13Plan.cellOf(x), Level13Plan.cellOf(z));
			Level13IndicatorBlock.Mode mode = switch (eState) {
				case WORKING -> Level13IndicatorBlock.Mode.NORMAL;
				case GLITCHY -> Level13IndicatorBlock.Mode.GLITCHY;
				case OUT_OF_ORDER, JAMMED -> Level13IndicatorBlock.Mode.OFF;
			};
			return Level13Blocks.ELEVATOR_INDICATOR.defaultBlockState()
					.setValue(Level13IndicatorBlock.FACING, plan.getValue(StairBlock.FACING))
					.setValue(Level13IndicatorBlock.MODE, mode);
		}
		if (plan.getBlock() == Blocks.NETHER_BRICK_STAIRS) {
			return Level13Blocks.FIRE_HOSE_BOX.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.SANDSTONE_STAIRS) {
			return Level13Blocks.TRASH_CHUTE.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.RED_SANDSTONE_STAIRS) {
			return Level13Blocks.BREAKER_PANEL.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.PURPUR_STAIRS) {
			return Level13Blocks.WASHER_DRYER.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.DIORITE_STAIRS) {
			return Level13Blocks.ICE_MACHINE.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.GRANITE_STAIRS) {
			return Level13Blocks.VENDING_MACHINE.defaultBlockState()
					.setValue(Level13VendingBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.ANDESITE_STAIRS) {
			return Level13Blocks.MOP_BUCKET.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.POLISHED_ANDESITE_STAIRS) {
			return Level13Blocks.REGISTRY_LEDGER.defaultBlockState()
					.setValue(Level13LedgerBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.POLISHED_DIORITE_STAIRS) {
			return Level13Blocks.MAILBOX_BANK.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.POLISHED_GRANITE_STAIRS) {
			return Level13Blocks.RESCUE_MARK.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan.getBlock() == Blocks.MOSSY_STONE_BRICK_STAIRS) {
			return Level13Blocks.CAUTION_TAPE.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(StairBlock.FACING));
		}
		if (plan == REBAR_STANDIN) return Level13Blocks.REBAR_RUBBLE.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		if (plan.getBlock() == Blocks.STONE_BUTTON) {
			return Level13Blocks.OUTLET.defaultBlockState()
					.setValue(Level13PropBlock.FACING, plan.getValue(BlockStateProperties.HORIZONTAL_FACING));
		}
		if (plan.getBlock() == Blocks.FURNACE) {
			return Level13Blocks.TV.defaultBlockState()
					.setValue(Level13TvBlock.FACING, plan.getValue(BlockStateProperties.HORIZONTAL_FACING))
					.setValue(Level13TvBlock.ON, plan.getValue(BlockStateProperties.LIT));
		}

		int story = Math.max(0, Math.min(Level13Plan.STORIES - 1, Level13Plan.storyFromY(y)));
		int dy = y - Level13Plan.floorY(story);
		int lx = Math.floorMod(x, Level13Plan.CELL);
		int lz = Math.floorMod(z, Level13Plan.CELL);

		if (plan == ELEVATOR_CLOSED) {
			return Level13Blocks.DOOR_ELEVATOR.defaultBlockState()
					.setValue(DoorBlock.FACING, Direction.NORTH)
					.setValue(DoorBlock.HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
		}
		if (plan == LIGHT_CORRIDOR) {
			Level13LampBlock.Mode mode = lampMode(seed, x, y, z, false);
			return Level13Blocks.BATTEN_LIGHT.defaultBlockState()
					.setValue(Level13LampBlock.Axial.AXIS, lx <= 2 ? Direction.Axis.Z : Direction.Axis.X)
					.setValue(Level13LampBlock.MODE, mode)
					.setValue(Level13LampBlock.ON, mode != Level13LampBlock.Mode.BROKEN);
		}
		if (plan == LIGHT_WARM) {
			Level13LampBlock.Mode mode = lampMode(seed, x, y, z, false);
			return Level13Blocks.ROOM_LIGHT.defaultBlockState()
					.setValue(Level13LampBlock.MODE, mode)
					.setValue(Level13LampBlock.ON, mode != Level13LampBlock.Mode.BROKEN);
		}
		if (plan == LIGHT_DIM) {
			Level13LampBlock.Mode mode = lampMode(seed, x, y, z, true);
			return Level13Blocks.DOME_LIGHT.defaultBlockState()
					.setValue(Level13LampBlock.MODE, mode)
					.setValue(Level13LampBlock.ON, mode != Level13LampBlock.Mode.BROKEN);
		}
		if (plan == LIGHT_OFF) {
			boolean corridor = lx <= 2 || lz <= 2;
			return (corridor
					? Level13Blocks.BATTEN_LIGHT.defaultBlockState()
							.setValue(Level13LampBlock.Axial.AXIS, lx <= 2 ? Direction.Axis.Z : Direction.Axis.X)
					: Level13Blocks.ROOM_LIGHT.defaultBlockState())
					.setValue(Level13LampBlock.MODE, Level13LampBlock.Mode.BROKEN)
					.setValue(Level13LampBlock.ON, false);
		}
		if (plan == FRIDGE) {
			boolean east = Level13Plan.zoneAt(lx, lz) == Level13Plan.Zone.EAST_APT;
			RoomTheme theme = Level13Plan.roomTheme(seed, Level13Plan.cellOf(x), Level13Plan.cellOf(z), story, east);
			boolean stocked = theme == RoomTheme.BNTG_283 || theme == RoomTheme.RESIDENT;
			return Level13Blocks.FRIDGE.defaultBlockState()
					.setValue(Level13FridgeBlock.FACING, Direction.SOUTH)
					.setValue(Level13FridgeBlock.HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
					.setValue(Level13FridgeBlock.OPEN, false)
					.setValue(Level13FridgeBlock.STOCKED, stocked);
		}
		if (plan == BED_RESIDENT || plan == BED_BNTG) {
			BlockState bed = (plan == BED_BNTG ? Level13Blocks.BNTG_BED : Level13Blocks.RESIDENT_BED).defaultBlockState();
			return bed.setValue(dev.noclip.backrooms.core.LongBedBlock.FACING, Direction.NORTH)
					.setValue(dev.noclip.backrooms.core.LongBedBlock.PART, BedPart.HEAD);
		}
		if (plan == COUNTER) return Level13Blocks.KITCHENETTE.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
		if (plan == BOX_CARDBOARD) {
			return (((x + z) & 1) == 0 ? Level13Blocks.MOVING_BOX_OPEN : Level13Blocks.MOVING_BOX_CLOSED)
					.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		}
		if (plan == SOFA) return Level13Blocks.DRAPED_SOFA.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		if (plan == TABLE) return Level13Blocks.MOTEL_TABLE.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
		if (plan == CHAIR) return Level13Blocks.TEAL_CHAIR.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		if (plan == STORAGE_BIN) return Level13Blocks.PLASTIC_BIN.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		boolean eastSide = lx == 10 || lx == 22 || lx == 7 || lx == 17;
		boolean westWallSide = lx == 4 || lx == 13 || (lx == 18 && lz == 17);
		Direction wallFacing = westWallSide && !eastSide ? Direction.EAST : Direction.WEST;
		if (plan == BATH_TUB) return Level13Blocks.BATHTUB.defaultBlockState().setValue(Level13PropBlock.FACING, wallFacing);
		if (plan == TOILET_STANDIN) return Level13Blocks.TOILET.defaultBlockState().setValue(Level13PropBlock.FACING, wallFacing);
		if (plan == VANITY_STANDIN) return Level13Blocks.BATH_VANITY.defaultBlockState().setValue(Level13PropBlock.FACING, wallFacing);
		if (plan == WARDROBE_LOW || plan == WARDROBE_HIGH) {
			Direction wf = (lz == 9 && lx == 4) ? Direction.SOUTH : (lx == 7 && lz == 18 && Level13Plan.apartmentMirrored(seed, Level13Plan.cellOf(x), Level13Plan.cellOf(z), story, false)) ? Direction.EAST : wallFacing;
			return (plan == WARDROBE_LOW ? Level13Blocks.WARDROBE_LOWER : Level13Blocks.WARDROBE_UPPER)
					.defaultBlockState().setValue(Level13PropBlock.FACING, wf);
		}
		if (plan == BOOKSHELF_STANDIN) return Level13Blocks.BOOKSHELF.defaultBlockState().setValue(Level13PropBlock.FACING, wallFacing);
		if (plan == MICROWAVE_STANDIN) return Level13Blocks.MICROWAVE.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
		if (plan == RADIATOR_STANDIN) return Level13Blocks.RADIATOR.defaultBlockState().setValue(Level13PropBlock.FACING, wallFacing);
		if (plan == DINETTE_STANDIN) return Level13Blocks.DINETTE_TABLE.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		if (plan == MEAL_STANDIN) return Level13Blocks.MEAL_CLUTTER.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		if (plan == CUP_STANDIN) return Level13Blocks.TIPPED_CUP.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		if (plan == BOOKS_STACK_STANDIN) return Level13Blocks.OLD_BOOKS_STACK.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
		if (plan == LAMP_SWING) {
			Direction facing = Level13Plan.zoneAt(lx, lz) == Level13Plan.Zone.WEST_APT ? Direction.EAST : Direction.WEST;
			return Level13Blocks.SWING_LAMP.defaultBlockState().setValue(Level13PropBlock.FACING, facing);
		}
		if (plan == LAMP_WICKER) {
			return Level13Blocks.WICKER_LAMP.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
		}
		return plan;
	}

	private static Level13LampBlock.Mode lampMode(long seed, int x, int y, int z, boolean dim) {
		long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xBF58476D1CE4E5B9L) ^ (z * 0x94D049BB133111EBL);
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		int bucket = Math.floorMod((int) (h >>> 32), 100);
		if (dim) {
			if (bucket < 72) return Level13LampBlock.Mode.LIT;
			if (bucket < 86) return Level13LampBlock.Mode.DYING;
			return Level13LampBlock.Mode.FLICKER;
		}
		if (bucket < 82) return Level13LampBlock.Mode.LIT;
		if (bucket < 90) return Level13LampBlock.Mode.DYING;
		if (bucket < 96) return Level13LampBlock.Mode.FLICKER;
		return Level13LampBlock.Mode.BROKEN;
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState,
			StructureManager structureManager, ChunkAccess chunk) {
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		long seed = planSeed(randomState);
		int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
		int maxY = Level13Plan.TOP_CEILING + 2;
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				for (int y = Level13Plan.MIN_Y; y <= maxY; y++) {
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
		BlockState[] states = new BlockState[Level13Plan.HEIGHT];
		for (int i = 0; i < Level13Plan.HEIGHT; i++) states[i] = blockAt(seed, x, Level13Plan.MIN_Y + i, z);
		return new NoiseColumn(Level13Plan.MIN_Y, states);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		return Level13Plan.TOP_CEILING + 3;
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
		result.add("Level 13 Floor: " + Level13Plan.floorNumber(feetPos.getX(), feetPos.getY()) + "F");
	}

	@Override
	public int getMinY() {
		return Level13Plan.MIN_Y;
	}

	@Override
	public int getGenDepth() {
		return Level13Plan.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return Level13Plan.MIN_Y;
	}
}
