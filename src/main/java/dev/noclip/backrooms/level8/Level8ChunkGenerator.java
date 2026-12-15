package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import dev.noclip.backrooms.core.LongBedBlock;
import dev.noclip.backrooms.core.gravity.StillWaterBlock;
import dev.noclip.backrooms.headquarters.OutpostDoorBlock;
import dev.noclip.backrooms.props.BigPropBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.TrappedChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Level 8 B02 skeleton: 384 blocks of rock between two bedrock layers, hollowed only round the entrance pool, with
 * the welcome sign on the north shore. The plan is in vanilla stand-ins, swapped for l8_ blocks on the way into the world (placed).
 */
final class Level8ChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level8ChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level8ChunkGenerator::new, generator -> generator.biomeSource);

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();
	/** Plan stand-in for a drowned diving tube's still water (drawn down); unit tests cannot register blocks. */
	private static final BlockState DROWNED = Blocks.BUBBLE_COLUMN.defaultBlockState();
	private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
	private static final BlockState ROCK = Blocks.STONE.defaultBlockState();
	private static final BlockState RUBBLE = Blocks.GRAVEL.defaultBlockState();
	private static final BlockState SILT = Blocks.CLAY.defaultBlockState();
	private static final BlockState BOARD = Blocks.DARK_OAK_PLANKS.defaultBlockState();
	private static final BlockState POST = Blocks.DARK_OAK_FENCE.defaultBlockState();
	private static final BlockState WEB = Blocks.COBWEB.defaultBlockState();
	/** The sign's faintly glowing paint (Wikidot): an invisible dim light in front of the board until B16's real sign. */
	private static final BlockState PAINT_GLOW = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 5);

	Level8ChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	static long planSeed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(Level8.id("level_8_plan")).at(0, 0, 0).nextLong();
	}

	/**
	 * The flesh boundary (附件 #32, 原創 as the world's edge): about 1,600 blocks out the rock turns to flesh over the last
	 * {@value #FLESH_BAND}, then there is only flesh; dig as you like, it never ends.
	 * <p>shortcut: the flesh does not pulse and breaks like any block; caves run into it rather than closing before it.
	 */
	static final int FLESH_RADIUS = 1600, FLESH_BAND = 48;

	static boolean flesh(int x, int y, int z, Level8Caves.Fill plan) {
		double r = Math.hypot(x, z);
		if (r >= FLESH_RADIUS) return true;
		return r > FLESH_RADIUS - FLESH_BAND && plan == Level8Caves.Fill.ROCK && Level8Caves.unit(0, x, y, z, 130) < (r - FLESH_RADIUS + FLESH_BAND) / FLESH_BAND;
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		if (y <= Level8Layout.MIN_Y || y >= Level8Layout.MAX_Y) return BEDROCK;
		if (y < Level8Caves.ENTRANCE_MIN_Y || !Level8Layout.inCavern(seed, x, z)) {
			BlockState outpost = Level8Outpost.at(x, y, z);
			if (outpost != null) return outpost;
			BlockState landmark = Level8Landmarks.at(x, y, z);
			if (landmark == null) landmark = Level8Jungle.at(x, y, z);
			if (landmark == null) landmark = Level8SideCaves.at(x, y, z);
			if (landmark != null) return landmark;
			if (Level8Caves.inLink(x, y, z)) return AIR;
			BlockState mark = Level8Waymarks.at(seed, x, y, z);
			if (mark != null) return mark;
			// Chunks are always built at version 0; Level8Shuffle rewrites reshuffled caves as they load.
			int cx = Math.floorDiv(x, Level8Caves.CELL), cy = Math.floorDiv(y, Level8Caves.CELL), cz = Math.floorDiv(z, Level8Caves.CELL);
			if (!Level8Caves.exists(seed, cx, cy, cz)) {
				Level8Caves.Fill plan = Level8Caves.fill(seed, Level8Caves.Versions.NONE, x, y, z);
				if (flesh(x, y, z, plan)) return Blocks.NETHER_WART_BLOCK.defaultBlockState();
				return state(seed, plan, x, y, z);
			}
			return caveBlock(seed, Level8Caves.cell(seed, cx, cy, cz, 0), x, y, z);
		}
		int floor = Level8Layout.floorY(seed, x, z);
		BlockState sign = sign(x, y, z, floor);
		if (sign != null) return sign;
		if (y > floor && y < Level8Layout.ceilingY(seed, x, z)) return y <= Level8Layout.POOL_TOP ? WATER : AIR;
		if (y == floor) {
			if (floor < Level8Layout.POOL_TOP) return SILT;
			return Math.floorMod(x * 31 + z * 17 + (int) seed, 3) == 0 ? RUBBLE : ROCK;
		}
		return ROCK;
	}

	/** Plan stand-in for a spike: the end rod faces any way, like l8_spike. */
	private static final BlockState SPIKE = Blocks.END_ROD.defaultBlockState();

	static BlockState caveBlock(long seed, Level8Caves.Cell cell, int x, int y, int z) {
		Level8Caves.Fill plan = Level8Caves.fill(seed, cell, x, y, z);
		if (flesh(x, y, z, plan)) return Blocks.NETHER_WART_BLOCK.defaultBlockState();
		BlockState scattered = Level8Scattered.at(seed, cell, x, y, z);
		if (scattered != null) return scattered;
		return state(seed, cell, plan, x, y, z);
	}

	/** The block for one fill of the cave network, as a plan (see {@link #placed}); still water pulls toward its cave's floor. */
	static BlockState state(long seed, Level8Caves.Fill fill, int x, int y, int z) {
		int cx = Math.floorDiv(x, Level8Caves.CELL), cy = Math.floorDiv(y, Level8Caves.CELL), cz = Math.floorDiv(z, Level8Caves.CELL);
		return state(seed, Level8Caves.cell(seed, cx, cy, cz, 0), fill, x, y, z);
	}

	static BlockState state(long seed, Level8Caves.Cell cell, Level8Caves.Fill fill, int x, int y, int z) {
		return switch (fill) {
			case AIR -> Level8Caves.flooded(seed, Math.floorDiv(x, Level8Caves.CELL), Math.floorDiv(y, Level8Caves.CELL), Math.floorDiv(z, Level8Caves.CELL))
					? DROWNED : AIR;
			case ROCK -> ROCK;
			case RUBBLE -> RUBBLE;
			case SPIKE_FLOOR -> SPIKE.setValue(EndRodBlock.FACING, gravity(seed, x, y, z).getOpposite());
			case SPIKE_CEILING -> SPIKE.setValue(EndRodBlock.FACING, gravity(seed, x, y, z));
			case CLIMB_HOLD -> Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Level8Caves.climbHoldFacing(seed, cell, x, y, z));
			// Down caves get real water: you swim up and jump out over the rim (still water has no jump-out, and a pool
			// two deep with a block on its rim was a pit you could not leave). Other caves need still water's pull.
			// shortcut: real water can spill where a pool touches a tunnel or a hollow's open edge; check pools stay put if it shows.
			case PUDDLE -> gravity(seed, x, y, z) == Direction.DOWN ? WATER
					: Level8Blocks.STILL_WATER.defaultBlockState().setValue(StillWaterBlock.PULL, gravity(seed, x, y, z));
		};
	}

	private static Direction gravity(long seed, int x, int y, int z) {
		return Level8Caves.gravity(seed, Math.floorDiv(x, Level8Caves.CELL), Math.floorDiv(y, Level8Caves.CELL), Math.floorDiv(z, Level8Caves.CELL));
	}

	/**
	 * The plan's vanilla stand-ins (unit tests cannot register blocks, so {@link #blockAt} and {@link #state} speak
	 * vanilla) swapped for Level 8's own as they go into the world: rock by height band, rubble, spikes, welcome sign,
	 * settlement furnishings and side-camp tents.
	 */
	static BlockState placed(BlockState plan, int x, int y, int z) {
		if (plan == ROCK) {
			int facePart = Level8Landmarks.facePart(x, y, z);
			if (facePart >= 0) return Level8Blocks.FACE_RELIEF.defaultBlockState().setValue(Level8FaceReliefBlock.PART, facePart);
			if (y < Level8Layout.MIN_Y + 24 || y < Level8Layout.ANCIENT_MIN_Y && Level8SideCaves.sideAt(x, y, z) != Level8SideCaves.POOL
					&& Level8Caves.unit(0, x, y, z, 131) < 0.35) {
				return Level8Blocks.CAVE_BASALT.defaultBlockState();
			}
			return y >= Level8Layout.SETTLEMENT_MIN_Y ? Level8Blocks.LIMESTONE.defaultBlockState()
					: y >= Level8Layout.ANCIENT_MIN_Y ? Level8Blocks.MUDSTONE.defaultBlockState() : Level8Blocks.FROST_ROCK.defaultBlockState();
		}
		if (plan == RUBBLE) return Level8Blocks.RUBBLE.defaultBlockState();
		if (plan == SILT) return Level8Blocks.DARK_MUD.defaultBlockState();
		if (plan.is(Blocks.NETHER_WART_BLOCK)) {
			return (Math.floorMod(x * 11 + y * 17 + z * 13, 5) == 0 ? Level8Blocks.FLESH_TENDON : Level8Blocks.FLESH_WALL).defaultBlockState();
		}
		BlockState inst = Level8Landmarks.placedInstrument(plan, x, y, z);
		if (inst != null) return inst;
		if (plan.is(Blocks.REDSTONE_WALL_TORCH)) {
			int cx = Math.floorDiv(x, Level8Caves.CELL), cy = Math.floorDiv(y, Level8Caves.CELL), cz = Math.floorDiv(z, Level8Caves.CELL);
			int fade = Level8Avenue.kind(cx, cy, cz) == null ? 3 : 0;
			return Level8Blocks.WAYMARK.defaultBlockState()
					.setValue(Level8WaymarkBlock.FACING, plan.getValue(RedstoneWallTorchBlock.FACING))
					.setValue(Level8WaymarkBlock.LEFT, plan.getValue(RedstoneWallTorchBlock.LIT))
					.setValue(Level8WaymarkBlock.FADE, fade);
		}
		if (plan.is(Blocks.DISPENSER)) return Level8Blocks.CLIMB_HOLD.defaultBlockState()
				.setValue(Level8ClimbHoldBlock.FACING, plan.getValue(DispenserBlock.FACING));
		if (plan.is(Blocks.AMETHYST_CLUSTER)) return Level8Blocks.SPIDER_GLYPH.defaultBlockState()
				.setValue(Level8SpiderGlyphBlock.FACING, plan.getValue(AmethystClusterBlock.FACING));
		if (plan.is(Blocks.TRAPPED_CHEST)) {
			Direction f = plan.getValue(TrappedChestBlock.FACING);
			return Level8Blocks.ABANDONED_PACK.defaultBlockState()
					.setValue(Level8AbandonedPackBlock.FACING, f.getAxis().isHorizontal() ? f : Direction.NORTH)
					.setValue(Level8AbandonedPackBlock.LOOTED, false);
		}
		if (plan.is(Blocks.BIRCH_SLAB)) return Level8Blocks.OLD_PLANK_BRIDGE.defaultBlockState()
				.setValue(Level8OldPlankBridgeBlock.FACING, Direction.NORTH).setValue(Level8OldPlankBridgeBlock.CRACKED, false);
		if (plan.is(Blocks.OAK_PRESSURE_PLATE)) return Level8Blocks.FIELD_NOTE.defaultBlockState().setValue(Level8FieldNoteBlock.VARIANT, 0);
		if (plan.is(Blocks.BIRCH_PRESSURE_PLATE)) return Level8Blocks.FIELD_NOTE.defaultBlockState().setValue(Level8FieldNoteBlock.VARIANT, 1);
		if (plan.is(Blocks.SPRUCE_PRESSURE_PLATE)) return Level8Blocks.FIELD_NOTE.defaultBlockState().setValue(Level8FieldNoteBlock.VARIANT, 2);
		if (plan.is(Blocks.IRON_DOOR)) return OutpostDoorBlock.of("meg", plan.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER, Direction.Axis.X);
		if (plan.is(Blocks.BED.red())) return Level8Blocks.COT.defaultBlockState().setValue(LongBedBlock.FACING, plan.getValue(BedBlock.FACING))
				.setValue(LongBedBlock.PART, plan.getValue(BedBlock.PART));
		if (plan == DROWNED) return Level8Blocks.STILL_WATER.defaultBlockState().setValue(StillWaterBlock.PULL, Direction.DOWN);
		if (plan.is(Blocks.SEA_PICKLE)) return Level8Blocks.XENON_MARBLE.defaultBlockState()
				.setValue(Level8XenonMarbleBlock.WATERLOGGED, plan.getValue(SeaPickleBlock.WATERLOGGED));
		if (plan.is(Blocks.END_ROD)) return Level8Blocks.SPIKE.defaultBlockState().setValue(Level8SpikeBlock.FACING, plan.getValue(EndRodBlock.FACING));
		if (y >= Level8Caves.ENTRANCE_MIN_Y && z == Level8Layout.SIGN_Z && Math.abs(x - Level8Layout.POOL_X) <= 1) {
			if (plan == BOARD) {
				int col = x - (Level8Layout.POOL_X - 1);
				int row = Math.clamp(y - Level8Layout.SIGN_Y, 0, 1);
				return Level8Blocks.WELCOME_SIGN.defaultBlockState().setValue(Level8WelcomeSignBlock.PART, row * 3 + col);
			}
			if (plan == POST) return Level8Blocks.TENT_FRAME.defaultBlockState();
		}
		if (Level8Outpost.inside(x, y, z)) {
			BlockState out = placedOutpost(plan);
			if (out != null) return out;
		}
		if (isSideConvertible(plan)) {
			Level8SideCaves.Side side = Level8SideCaves.sideAt(x, y, z);
			if (side != null) {
				BlockState swapped = placedSideCave(side, plan, x, y, z);
				if (swapped != null) return swapped;
			} else if (!Level8Outpost.inside(x, y, z) && !Level8Landmarks.inside(x, y, z) && !Level8Jungle.inside(x, y, z)) {
				BlockState scattered = placedScattered(plan);
				if (scattered != null) return scattered;
			}
		}
		return plan;
	}

	private static BlockState placedScattered(BlockState plan) {
		if (plan.is(Blocks.DARK_OAK_FENCE)) return Level8Blocks.TENT_FRAME.defaultBlockState();
		if (plan.is(Blocks.WOOL.brown())) return Level8Blocks.TENT_CANVAS_DIRTY.defaultBlockState();
		if (plan.is(Blocks.WOOL.white())) return Level8Blocks.MOTH_COCOON.defaultBlockState().setValue(Level8VariantBlock.VARIANT, 0);
		if (plan.is(Blocks.CARPET.brown())) return Level8Blocks.TATTERED_SHEET.defaultBlockState();
		if (plan.is(Blocks.BARREL)) return Level8Blocks.CRATE_STACK.defaultBlockState();
		if (plan.is(Blocks.LANTERN)) return Level8Blocks.WORK_LAMP.defaultBlockState()
				.setValue(Level8WorkLampBlock.LIT, true).setValue(Level8WorkLampBlock.HANGING, false);
		if (plan.is(Blocks.CONCRETE.black())) return Level8Blocks.TAR_SURFACE.defaultBlockState();
		if (plan.is(Blocks.BLUE_ICE)) return Level8Blocks.FROST_ROCK.defaultBlockState();
		return null;
	}

	private static boolean isSideConvertible(BlockState plan) {
		return plan.is(Blocks.OAK_FENCE) || plan.is(Blocks.SPRUCE_FENCE) || plan.is(Blocks.DARK_OAK_FENCE)
				|| plan.is(Blocks.WOOL.white()) || plan.is(Blocks.WOOL.lightGray()) || plan.is(Blocks.WOOL.brown())
				|| plan.is(Blocks.WOOL.orange()) || plan.is(Blocks.WOOL.green())
				|| plan.is(Blocks.CARPET.brown()) || plan.is(Blocks.CARPET.gray()) || plan.is(Blocks.CARPET.white())
				|| plan.is(Blocks.BARREL) || plan.is(Blocks.LANTERN)
				|| plan.is(Blocks.MUD) || plan.is(Blocks.PACKED_MUD)
				|| plan.is(Blocks.COBWEB) || plan.is(Blocks.SEA_LANTERN) || plan.is(Blocks.SMOOTH_STONE) || plan.is(Blocks.IRON_BLOCK)
				|| plan.is(Blocks.CONCRETE.black()) || plan.is(Blocks.CONCRETE.yellow()) || plan.is(Blocks.BLUE_ICE)
				|| plan.is(Blocks.DYED_TERRACOTTA.yellow()) || plan.is(Blocks.DYED_TERRACOTTA.white())
				|| plan.is(Blocks.CALCITE) || plan.is(Blocks.CRIMSON_NYLIUM) || plan.is(Blocks.CRIMSON_ROOTS) || plan.is(Blocks.SHROOMLIGHT)
				|| plan.is(Blocks.STRIPPED_SPRUCE_LOG) || plan.is(Blocks.OAK_SLAB) || plan.is(Blocks.OAK_PLANKS) || plan.is(Blocks.CHISELED_STONE_BRICKS);
	}

	private static BlockState placedSideCave(Level8SideCaves.Side side, BlockState plan, int x, int y, int z) {
		return switch (side.name()) {
			case "barrens" -> {
				if (plan.is(Blocks.OAK_FENCE)) yield Level8Blocks.TENT_FRAME.defaultBlockState();
				if (plan.is(Blocks.WOOL.white()) || plan.is(Blocks.WOOL.brown())) yield Level8Blocks.TENT_CANVAS_DIRTY.defaultBlockState();
				if (plan.is(Blocks.CARPET.brown())) yield Level8Blocks.TATTERED_SHEET.defaultBlockState();
				if (plan.is(Blocks.MUD)) yield Level8Blocks.DARK_MUD.defaultBlockState();
				yield null;
			}
			case "camp4" -> {
				if (plan.is(Blocks.SPRUCE_FENCE)) yield Level8Blocks.TENT_FRAME.defaultBlockState();
				if (plan.is(Blocks.WOOL.orange())) yield Level8Blocks.TENT_CANVAS.defaultBlockState().setValue(Level8TentCanvasBlock.GREEN, false);
				if (plan.is(Blocks.WOOL.green())) yield Level8Blocks.TENT_CANVAS.defaultBlockState().setValue(Level8TentCanvasBlock.GREEN, true);
				if (plan.is(Blocks.CARPET.gray())) yield Level8Blocks.TATTERED_SHEET.defaultBlockState();
				yield null;
			}
			case "old_camp" -> {
				if (plan.is(Blocks.DARK_OAK_FENCE)) yield Level8Blocks.TENT_FRAME.defaultBlockState();
				if (plan.is(Blocks.WOOL.brown())) yield Level8Blocks.TENT_CANVAS_DIRTY.defaultBlockState();
				if (plan.is(Blocks.BARREL)) yield Level8Blocks.CRATE_STACK.defaultBlockState();
				if (plan.is(Blocks.LANTERN)) yield Level8Blocks.WORK_LAMP.defaultBlockState()
						.setValue(Level8WorkLampBlock.LIT, false).setValue(Level8WorkLampBlock.HANGING, false);
				if (plan.is(Blocks.OAK_PLANKS)) yield Level8Blocks.OLD_PLANK_BRIDGE.defaultBlockState()
						.setValue(Level8OldPlankBridgeBlock.FACING, side.out()).setValue(Level8OldPlankBridgeBlock.CRACKED, false);
				yield null;
			}
			case "cordon" -> {
				if (plan.is(Blocks.COBWEB)) yield Level8Blocks.RAZOR_WIRE.defaultBlockState();
				if (plan.is(Blocks.SEA_LANTERN)) yield Level8Blocks.SEARCHLIGHT.defaultBlockState()
						.setValue(Level8PropBlock.FACING, side.out().getOpposite());
				if (plan.is(Blocks.SMOOTH_STONE)) yield Level8Blocks.OUTPOST_FLOOR.defaultBlockState();
				if (plan.is(Blocks.IRON_BLOCK)) yield Level8Blocks.STEEL_STRUT.defaultBlockState();
				yield null;
			}
			case "spiders" -> plan.is(Blocks.WOOL.white()) ? Level8Blocks.MOTH_COCOON.defaultBlockState().setValue(Level8VariantBlock.VARIANT, 0) : null;
			case "tar" -> plan.is(Blocks.CONCRETE.black()) ? Level8Blocks.TAR_SURFACE.defaultBlockState() : null;
			case "movile" -> {
				if (plan.is(Blocks.DYED_TERRACOTTA.yellow())) yield Level8Blocks.SULFUR_MAT.defaultBlockState().setValue(Level8VariantBlock.VARIANT, 0);
				if (plan.is(Blocks.DYED_TERRACOTTA.white())) yield Level8Blocks.SULFUR_MAT.defaultBlockState().setValue(Level8VariantBlock.VARIANT, 1);
				yield null;
			}
			case "woodland" -> {
				if (plan.is(Blocks.CALCITE)) {
					BlockState above = Level8SideCaves.at(x, y + 1, z);
					yield (above != null && above.is(Blocks.CALCITE) ? Level8Blocks.ARM_PILLAR : Level8Blocks.ARM_HAND).defaultBlockState();
				}
				if (plan.is(Blocks.CRIMSON_NYLIUM)) yield Level8Blocks.BLOOD_MOSS.defaultBlockState().setValue(Level8BloodMossBlock.FLAT, false);
				if (plan.is(Blocks.CRIMSON_ROOTS)) yield Level8Blocks.BLOOD_MOSS.defaultBlockState().setValue(Level8BloodMossBlock.FLAT, true);
				if (plan.is(Blocks.SHROOMLIGHT)) yield AIR;
				yield null;
			}
			case "town" -> {
				if (plan.is(Blocks.BARREL)) yield Level8Blocks.CRATE_STACK.defaultBlockState();
				if (plan.is(Blocks.LANTERN)) yield Level8Blocks.MINER_LAMP_POST.defaultBlockState();
				if (plan.is(Blocks.STRIPPED_SPRUCE_LOG)) yield Level8Blocks.FIELD_DESK.defaultBlockState()
						.setValue(Level8FieldDeskBlock.FACING, side.out().getOpposite()).setValue(Level8FieldDeskBlock.VARIANT, 0);
				if (plan.is(Blocks.OAK_SLAB)) yield Level8Blocks.TATTERED_SHEET.defaultBlockState();
				yield null;
			}
			case "church" -> plan.is(Blocks.CHISELED_STONE_BRICKS)
					? (side.across(x, z) == 0 ? Level8Blocks.CURSED_PEDESTAL : Level8Blocks.MASKED_STELE).defaultBlockState()
							.setValue(Level8PropBlock.FACING, side.out().getOpposite())
					: null;
			case "hive" -> {
				if (plan.is(Blocks.WOOL.white())) yield Level8Blocks.MOTH_COCOON.defaultBlockState().setValue(Level8VariantBlock.VARIANT, 0);
				if (plan.is(Blocks.WOOL.lightGray())) yield Level8Blocks.MOTH_COCOON.defaultBlockState().setValue(Level8VariantBlock.VARIANT, 1);
				if (plan.is(Blocks.CARPET.white())) yield Level8Blocks.MOTH_EGG_FILM.defaultBlockState();
				yield null;
			}
			case "road" -> {
				if (plan.is(Blocks.CONCRETE.black())) yield Level8Blocks.ASPHALT.defaultBlockState();
				if (plan.is(Blocks.CONCRETE.yellow())) yield Level8Blocks.ASPHALT_LINE.defaultBlockState()
						.setValue(RotatedPillarBlock.AXIS, side.out().getAxis());
				yield null;
			}
			case "ring69" -> plan.is(Blocks.PACKED_MUD) ? Level8Blocks.DARK_MUD.defaultBlockState() : null;
			default -> null;
		};
	}

	private static BlockState placedOutpost(BlockState plan) {
		if (plan.is(Blocks.SMOOTH_STONE)) return Level8Blocks.OUTPOST_FLOOR.defaultBlockState();
		if (plan.is(Blocks.IRON_BLOCK)) return Level8Blocks.STEEL_STRUT.defaultBlockState();
		if (plan.is(Blocks.BARREL)) return Level8Blocks.CRATE_STACK.defaultBlockState();
		if (plan.is(Blocks.LANTERN)) return Level8Blocks.WORK_LAMP.defaultBlockState()
				.setValue(Level8WorkLampBlock.LIT, true).setValue(Level8WorkLampBlock.HANGING, true);
		if (plan.is(Blocks.NOTE_BLOCK)) return Level8Blocks.RADIO_DESK.defaultBlockState().setValue(Level8PropBlock.FACING, Direction.NORTH);
		if (plan.is(Blocks.CARTOGRAPHY_TABLE)) return Level8Blocks.MAP_TABLE.defaultBlockState()
				.setValue(BigPropBlock.FACING, Direction.NORTH).setValue(BigPropBlock.PART, 0);
		if (plan.is(Blocks.FLETCHING_TABLE)) return Level8Blocks.MAP_TABLE.defaultBlockState()
				.setValue(BigPropBlock.FACING, Direction.NORTH).setValue(BigPropBlock.PART, 1);
		if (plan.is(Blocks.BREWING_STAND)) return Level8Blocks.LAB_BENCH.defaultBlockState()
				.setValue(BigPropBlock.FACING, Direction.NORTH).setValue(BigPropBlock.PART, 0);
		if (plan.is(Blocks.SMITHING_TABLE)) return Level8Blocks.LAB_BENCH.defaultBlockState()
				.setValue(BigPropBlock.FACING, Direction.NORTH).setValue(BigPropBlock.PART, 1);
		if (plan.is(Blocks.CAULDRON)) return Level8Blocks.SOUP_CAULDRON.defaultBlockState().setValue(Level8PropBlock.FACING, Direction.NORTH);
		if (plan.is(Blocks.ANVIL)) return Level8Blocks.GEAR_RACK.defaultBlockState().setValue(Level8PropBlock.FACING, Direction.SOUTH);
		if (plan.is(Blocks.LECTERN)) return Level8Blocks.FOUNDER_FRAME.defaultBlockState().setValue(Level8FounderFrameBlock.FACING, Direction.SOUTH);
		if (plan.is(Blocks.STRIPPED_SPRUCE_LOG)) return Level8Blocks.FIELD_DESK.defaultBlockState()
				.setValue(Level8FieldDeskBlock.FACING, Direction.NORTH).setValue(Level8FieldDeskBlock.VARIANT, 0);
		if (plan.is(Blocks.LOOM)) return Level8Blocks.FIELD_DESK.defaultBlockState()
				.setValue(Level8FieldDeskBlock.FACING, Direction.NORTH).setValue(Level8FieldDeskBlock.VARIANT, 1);
		if (plan.is(Blocks.BOOKSHELF)) return Level8Blocks.FIELD_DESK.defaultBlockState()
				.setValue(Level8FieldDeskBlock.FACING, Direction.EAST).setValue(Level8FieldDeskBlock.VARIANT, 2);
		if (plan.is(Blocks.GLAZED_TERRACOTTA.white())) return Level8Blocks.HOT_BATH_TUB.defaultBlockState()
				.setValue(BigPropBlock.FACING, Direction.SOUTH).setValue(BigPropBlock.PART, 0);
		if (plan.is(Blocks.GLAZED_TERRACOTTA.lightGray())) return Level8Blocks.HOT_BATH_TUB.defaultBlockState()
				.setValue(BigPropBlock.FACING, Direction.SOUTH).setValue(BigPropBlock.PART, 1);
		if (plan.is(Blocks.OAK_FENCE)) return Level8Blocks.TENT_FRAME.defaultBlockState();
		if (plan.is(Blocks.WOOL.orange())) return Level8Blocks.TENT_CANVAS.defaultBlockState().setValue(Level8TentCanvasBlock.GREEN, false);
		if (plan.is(Blocks.WOOL.green())) return Level8Blocks.TENT_CANVAS.defaultBlockState().setValue(Level8TentCanvasBlock.GREEN, true);
		if (plan.is(Blocks.WOOL.brown())) return Level8Blocks.TENT_CANVAS_DIRTY.defaultBlockState();
		return null;
	}

	private static BlockState sign(int x, int y, int z, int floor) {
		int dx = x - Level8Layout.POOL_X;
		if (dx < -1 || dx > 1) return null;
		int sy = Level8Layout.SIGN_Y;
		if (z == Level8Layout.SIGN_Z) {
			if (y == sy || y == sy + 1) return BOARD;
			if (dx != 0 && y > floor && y < sy) return POST;
		} else if (z == Level8Layout.SIGN_Z + 1) {
			if (dx != 0 && y == sy + 1) return WEB;
			if (dx == 0 && y == sy) return PAINT_GLOW;
		}
		return null;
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
		// shortcut: every block re-derives its cave (hashes, six tunnel checks); cache per cell if chunk generation shows up slow.
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				for (int y = Level8Layout.MIN_Y; y <= Level8Layout.MAX_Y; y++) {
					BlockState state = placed(blockAt(seed, minX + x, y, minZ + z), minX + x, y, minZ + z);
					if (!state.isAir()) chunk.setBlockState(pos.set(x, y, z), state);
				}
				// The bedrock lid is the top of every column; nothing below it can raise the heightmaps.
				oceanFloor.update(x, Level8Layout.MAX_Y, z, BEDROCK);
				surface.update(x, Level8Layout.MAX_Y, z, BEDROCK);
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		long seed = planSeed(randomState);
		BlockState[] states = new BlockState[Level8Layout.HEIGHT];
		for (int i = 0; i < Level8Layout.HEIGHT; i++) {
			states[i] = placed(blockAt(seed, x, Level8Layout.MIN_Y + i, z), x, Level8Layout.MIN_Y + i, z);
		}
		return new NoiseColumn(Level8Layout.MIN_Y, states);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		return Level8Layout.MAX_Y + 1;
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
		return Level8Layout.MIN_Y;
	}

	@Override
	public int getGenDepth() {
		return Level8Layout.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return Level8Layout.POOL_TOP;
	}
}
