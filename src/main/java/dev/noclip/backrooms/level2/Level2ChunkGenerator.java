package dev.noclip.backrooms.level2;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.org.meg.InstituteProps;
import dev.noclip.backrooms.level0p1.ZenithBlocks;
import dev.noclip.backrooms.level1.Level1Blocks;
import dev.noclip.backrooms.level2.Level2Layout.Kind;
import dev.noclip.backrooms.level2.Level2Layout.Tile;
import dev.noclip.backrooms.level2.Level2Plan.Room;
import dev.noclip.backrooms.level2.Level2Plan.RoomKind;
import dev.noclip.backrooms.level3.Level3Blocks;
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
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Turns the Level 2 floor plan into blocks: tunnels four blocks high under a cable-strung ceiling, banks of pipes
 * floor to ceiling along one wall (fat pipe at the bottom, steel pipes, a cable tray, thin pipes at the top),
 * a light in the middle of each cell, and doors, exits and windows set into the walls.
 */
final class Level2ChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level2ChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level2ChunkGenerator::new, generator -> generator.biomeSource);

	static final int FLOOR_Y = 32;
	static final int CEILING_Y = 37;
	static final int TOP = CEILING_Y - 1;
	// Must match dimension_type/level_2.json
	static final int HEIGHT = 48;

	Level2ChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	// RandomState is derived from the world seed, which fillFromNoise is not given directly.
	static long planSeed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(Level2.id("level_2_plan")).at(0, 0, 0).nextLong();
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		return block(seed, Level2Layout.tile(seed, x, z), Level2Layout.parts(seed, x, z), x, y, z);
	}

	private static BlockState block(long seed, Tile tile, Level2Layout.Part[] parts, int x, int y, int z) {
		if (parts != null && parts[y] != null) return part(seed, parts[y], x, z);
		// Bedrock under the floor and over the roof, so nothing gets out underneath or lands on top.
		if (y == 0 || y > CEILING_Y) return Blocks.BEDROCK.defaultBlockState();
		boolean dark = tile.kind() == Kind.VOID || tile.kind() == Kind.VOID_WALL;
		if ((y == FLOOR_Y || y == FLOOR_Y - 1) && tile.kind() == Kind.FLOOR && Level2Layout.trench(seed, x, z)) {
			return y == FLOOR_Y ? air() : state(Level2Blocks.DRAIN_GRATE);
		}
		if (y < FLOOR_Y) return Blocks.CONCRETE.gray().defaultBlockState();
		if (y == CEILING_Y) return state(dark ? Level2Blocks.VOID_CONCRETE : Level2Blocks.UTILITY_CEILING);
		if (y == FLOOR_Y) {
			if (dark) return state(Level2Blocks.VOID_CONCRETE);
			if (Level2Layout.railAxis(seed, x, z) >= 0 && Math.floorMod(x + z, 8) == 0) {
				return Blocks.REDSTONE_BLOCK.defaultBlockState();
			}
			return floor(seed, tile, x, z);
		}
		int h = y - FLOOR_Y; // 1..4
		if (h <= 3) {
			Level2PoiPlan.Spot spot = Level2PoiPlan.at(seed, x, z);
			Level2PoiPlan.Thing thing = spot == null ? null : spot.at(h);
			if (thing != null) return poi(spot, thing);
		}
		return switch (tile.kind()) {
			case WALL -> (h == 1 || h == 2) && Level2Layout.isNoclipWall(seed, x, z)
					? state(Level2Blocks.NOCLIP_WALL)
					: wall(seed, x, z);
			case VOID_WALL -> state(Level2Blocks.VOID_CONCRETE);
			case FLOOR -> floorBlock(seed, x, z, h);
			case ROOM -> roomBlock(seed, x, z, h);
			case VOID -> air();
			case ALCOVE -> alcove(seed, tile, x, z, h);
			case PILLAR -> Level2Blocks.PIPE_RISER.defaultBlockState();
			case BOILER -> machine(seed, tile, x, y, z, h);
			case LOW_PIPE -> h == 1 ? bank(seed, x, y, z, tile.dir()) : roomBlock(seed, x, z, h);
			case RAILING -> h == 1 ? bank(seed, x, y, z, tile.dir()) : bars(seed, tile, x, z);
			case BANK -> bank(seed, x, y, z, tile.dir());
			case MACHINE -> machine(seed, tile, x, y, z, h);
			case CABINET -> h == 1 ? facing(Level2Blocks.MACHINE_CABINET, tile.dir()) : h == 2 ? facing(Level2Blocks.MACHINE_PANEL, tile.dir())
					: h == 4 ? light(seed, x, z) : air();
			case CRATE -> h == 1 || h == 2 && Level2Layout.bankRoll(seed, x, y, z) < 45 ? state(Level2Blocks.WOODEN_CRATE) : roomAir(seed, x, z, h);
			case DRUM -> h == 1 ? state(Level2Blocks.OIL_DRUM) : roomAir(seed, x, z, h);
			case SCRAP -> h == 1 ? state(Level2Blocks.SCRAP_HEAP) : roomAir(seed, x, z, h);
			case TOOLBOX -> h == 1 ? state(Level2Blocks.TOOLBOX) : roomAir(seed, x, z, h);
			case CABLE_REEL -> h == 1 ? state(Level2Blocks.CABLE_REEL) : roomAir(seed, x, z, h);
			case LUMBER_STACK -> h == 1 ? state(Level2Blocks.LUMBER_STACK) : roomAir(seed, x, z, h);
			case DOOR, LOCKED_DOOR -> h <= 2 ? door(tile, h) : wall(seed, x, z);
			case EXIT -> h <= tile.exit().height
					? Level2Blocks.EXITS.get(tile.exit()).defaultBlockState().setValue(Level2ExitBlock.PART, h - 1) : wall(seed, x, z);
			case WINDOW -> h == 2 ? state(Level2Blocks.TUNNEL_WINDOW) : wall(seed, x, z);
			case PIT, RIM, LADDER, HATCH, SHAFT, WELL -> roomAir(seed, x, z, h);
			case UTILITY_PROP -> utilityRoomBlock(seed, x, z, h);
			// Above what stands there: only the lamps, a room's or the tunnel's.
			case POI -> h < 4 ? air() : Level2Layout.roomKindAt(seed, x, z) != null ? roomBlock(seed, x, z, h) : floorBlock(seed, x, z, h);
		};
	}

	/** The block a point of interest puts there for one of its things. */
	static BlockState poi(Level2PoiPlan.Spot spot, Level2PoiPlan.Thing thing) {
		int dir = spot.facing();
		return switch (thing) {
			case TROLLEY -> facing(Level2Blocks.PARTS_TROLLEY, dir);
			case LADDER -> facing(Level2Blocks.FOLDING_LADDER, dir);
			case TOOLBOX -> state(Level2Blocks.TOOLBOX);
			// The M.E.G. stacking chair doubles as the folding chair; its mesh is drawn by a block entity added on chunk load.
			case CHAIR -> InstituteProps.all().get("inst_stacking_chair").defaultBlockState()
					.trySetValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(horizontal(dir)));
			case PAPERS -> state(ZenithBlocks.RESEARCH_NOTES);
			case CRATE -> facing(Level2Blocks.FLASHLIGHT_CRATE, dir);
			case DRUM -> facing(Level2Blocks.LABELLED_DRUM, dir);
			case WIRING -> facing(Level2Blocks.STRIPPED_WIRING, dir);
			case MAP, MAP_TOP -> facing(Level2Blocks.TUNNEL_MAP, dir);
			case MAP_FEATHER -> facing(Level2Blocks.TUNNEL_MAP_FEATHER, dir);
			case COT -> facing(Level2Blocks.COT_FRAME, dir);
			case SHELF -> state(Level1Blocks.METAL_SHELF);
			// The generator fills any chest on this level from the level's supplies.
			case CHEST -> Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.from2DDataValue(horizontal(dir)));
			case NOTICE -> facing(Level2Blocks.SUPPLY_NOTICE, dir);
			case PILE -> facing(Level2Blocks.PIPE_PILE, dir);
			// Track runs along the tunnel, which the cut stretch faces across.
			case RAIL -> Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,
					dir == Level2Plan.NORTH || dir == Level2Plan.SOUTH ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH);
			case SLEEPERS -> facing(Level2Blocks.RAIL_SLEEPERS, dir);
			case STACK -> state(Level2Blocks.WOODEN_CRATE);
			case NUMBERED_CRATE -> facing(Level2Blocks.PACKING_CRATES.get(spot.variant()), dir);
			case TABLE -> facing(Level3Blocks.TABLE, dir);
			case LIST -> facing(Level2Blocks.SHIPPING_LIST, dir);
			case DESK -> facing(Level1Blocks.OFFICE_DESK, dir);
			case TERMINAL -> facing(Level2Blocks.NOOK_TERMINAL, dir);
			case TERMINAL_LIT -> facing(Level2Blocks.NOOK_TERMINAL_LIT, dir);
			case REEL -> state(Level2Blocks.CABLE_REEL);
			case OLD_PC -> facing(dev.noclip.backrooms.props.BackroomsProps.PROP_DESKTOP_COMPUTER_DAMAGED, dir);
			case ROPE -> facing(Level2Blocks.VOID_ROPE, dir);
			case CHALK -> facing(Level2Blocks.CHALK_TALLY, dir);
			case SCRAP -> state(Level2Blocks.SCRAP_HEAP);
			case TRAM_CAB -> facing(Level2Blocks.TRAM_CAB, dir);
			case TRAM_NOSE -> facing(Level2Blocks.TRAM_NOSE, dir);
			case TRAM_HOPPER -> facing(Level2Blocks.TRAM_HOPPER, dir);
			case CABLE_CART -> facing(Level2Blocks.CABLE_CART, dir);
			case TIMETABLE -> facing(Level2Blocks.STATION_TIMETABLE, dir);
			case ARMOR_RACK -> facing(Level2Blocks.ARMOR_RACK, dir);
			case WORK_NOTES -> facing(Level2Blocks.WORK_NOTES_SHEET, dir);
			case PALLET -> facing(Level2Blocks.PALLET_MARK, dir);
			case BIG_CRATE -> facing(Level2Blocks.HOLLOW_CRATE, dir);
			case LOCO_CAB -> facing(Level2Blocks.LOCO_CAB, dir);
			case LOCO_NOSE -> facing(Level2Blocks.LOCO_NOSE, dir);
			case HOPPER -> facing(Level2Blocks.HOPPER_CAR, dir);
			case BIG_BATTERY -> facing(Level2Blocks.BURNT_BATTERY, dir);
			case MELTED -> facing(Level2Blocks.MELTED_CABLES, dir);
			case BURST -> facing(Level2Blocks.BURST_MAIN, dir);
			case VALVE -> facing(Level2Blocks.SHUTOFF_WHEEL, dir);
			case VALVE_CABINET -> facing(Level2Blocks.VALVE_CABINET, dir);
			case MAT -> facing(Level2Blocks.SLEEPING_MAT, dir);
			case BOARD -> facing(Level2Blocks.LESSON_BLACKBOARD, dir);
			case TIPPED_TABLE -> facing(Level2Blocks.TIPPED_TABLE, dir);
			case SCRATCHES -> facing(Level2Blocks.CLAW_SCRATCHES, dir);
			case LOOSE_BOARDS -> facing(Level2Blocks.LOOSE_BOARDS, dir);
			case BARRICADE -> facing(Level2Blocks.PLANK_BARRICADE, dir);
			case SATCHEL -> facing(Level2Blocks.SURVIVOR_SATCHEL, dir);
			case LANTERN_OUT -> facing(Level2Blocks.DEAD_LANTERN, dir);
			case WIRE -> facing(Level2Blocks.BARBED_COIL, dir);
			case ACID -> facing(Level2Blocks.ACID_STAIN, dir);
			case SPACE -> air();
		};
	}

	private static BlockState part(long seed, Level2Layout.Part part, int x, int z) {
		int data = part.data();
		return switch (part.kind()) {
			case AIR -> air();
			case FLOOR -> state(Level2Blocks.UTILITY_FLOOR);
			case WALL -> wall(seed, x, z);
			case CEILING -> state(Level2Blocks.UTILITY_CEILING);
			case STAIR -> Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, toward(data));
			case LADDER, WET_LADDER -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, toward(data))
					.setValue(LadderBlock.WATERLOGGED, part.kind() == Level2Layout.PartKind.WET_LADDER);
			case WATER -> Blocks.WATER.defaultBlockState();
			case SLAB_WATER -> Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true);
			case BARS -> Blocks.IRON_BARS.defaultBlockState()
					.setValue(IronBarsBlock.NORTH, (data & 1 << Level2Plan.NORTH) != 0).setValue(IronBarsBlock.EAST, (data & 1 << Level2Plan.EAST) != 0)
					.setValue(IronBarsBlock.SOUTH, (data & 1 << Level2Plan.SOUTH) != 0).setValue(IronBarsBlock.WEST, (data & 1 << Level2Plan.WEST) != 0);
			case DECK -> state(Level2Blocks.DRAIN_GRATE);
			case RISER -> state(Level2Blocks.PIPE_RISER);
			case CABINET -> facing(Level2Blocks.MACHINE_CABINET, data);
			case PANEL -> facing(Level2Blocks.MACHINE_PANEL, data);
			case LAMP -> light(seed, x, z);
			case DARK -> state(Level2Blocks.BLACK_BRICK_WALL);
			case PIPE -> Level2Blocks.OVERHEAD_PIPE_BRIDGE.defaultBlockState().setValue(Level2AxisBlock.AXIS, Direction.Axis.X);
			case BULB -> state(Level2Blocks.CAGED_BULB);
			case FIXTURE -> fixture(Level2Boiler.Fixture.values()[data]);
		};
	}

	/** The block for one of the boiler's fittings, as it is before anyone lights it. */
	static BlockState fixture(Level2Boiler.Fixture fixture) {
		return switch (fixture) {
			case WINDOW -> state(Level2Blocks.FURNACE_WINDOW);
			case VALVE_A -> facing(Level2Blocks.SHUTOFF_WHEEL, Level2Plan.SOUTH);
			case VALVE_B, VALVE_C -> facing(Level2Blocks.SHUTOFF_WHEEL, Level2Plan.NORTH);
			case TERMINAL -> facing(Level2Blocks.NOOK_TERMINAL, Level2Plan.SOUTH);
			case DESK_CRATE -> facing(Level2Blocks.PACKING_CRATES.get(2), Level2Plan.SOUTH);
			case DOOR_LEFT_LOW, DOOR_LEFT_HIGH, DOOR_RIGHT_LOW, DOOR_RIGHT_HIGH -> Level2Blocks.LOCKED_STEEL_DOOR.defaultBlockState()
					.setValue(DoorBlock.FACING, Direction.SOUTH)
					.setValue(DoorBlock.HALF, fixture == Level2Boiler.Fixture.DOOR_LEFT_LOW || fixture == Level2Boiler.Fixture.DOOR_RIGHT_LOW
							? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
					// Seen from outside looking south, the lower u is on the right hand.
					.setValue(DoorBlock.HINGE, fixture == Level2Boiler.Fixture.DOOR_LEFT_LOW || fixture == Level2Boiler.Fixture.DOOR_LEFT_HIGH
							? DoorHingeSide.RIGHT : DoorHingeSide.LEFT);
			case SUPPLY -> facing(Level2Blocks.PACKING_CRATES.get(0), Level2Plan.EAST);
			case MATERIAL -> facing(Level2Blocks.PACKING_CRATES.get(1), Level2Plan.WEST);
			case HOPPER -> facing(Level2Blocks.HOPPER_CAR, Level2Plan.NORTH);
			case SAFE -> facing(Level2Blocks.VALVE_CABINET, Level2Plan.NORTH);
			case HATCH_LOW, HATCH_HIGH -> Level2Blocks.EXITS.get(Level2Exit.BOILER_HATCH).defaultBlockState()
					.setValue(Level2ExitBlock.PART, fixture == Level2Boiler.Fixture.HATCH_LOW ? 0 : 1);
			case STOCK -> state(Level2Blocks.WOODEN_CRATE);
			case LAMP -> state(Level2Blocks.BROKEN_CAGED_BULB);
		};
	}

	private static Direction toward(int dir) {
		return Direction.from2DDataValue(horizontal(dir));
	}

	/** An earlier wanderer's spray-painted mark on the wall beside this column, if there is one here. */
	private static BlockState mark(long seed, int x, int z) {
		Level2Layout.Mark mark = Level2Layout.mark(seed, x, z);
		if (mark == null) return air();
		return Level2Blocks.WANDERER_MARK.defaultBlockState()
				.setValue(Level2MarkBlock.FACING, Direction.from2DDataValue(horizontal(mark.facing())))
				.setValue(Level2MarkBlock.LEVEL, Level2MarkBlock.level(mark.exit())).setValue(Level2MarkBlock.RIGHT, mark.right());
	}

	/** Iron bars joined up along the run of a hall's divider (its tiles face across it). */
	private static BlockState bars(long seed, Tile tile, int x, int z) {
		boolean alongZ = tile.dir() == Level2Plan.WEST || tile.dir() == Level2Plan.EAST;
		BlockState state = Blocks.IRON_BARS.defaultBlockState();
		if (alongZ) {
			return state.setValue(IronBarsBlock.NORTH, railing(seed, x, z - 1)).setValue(IronBarsBlock.SOUTH, railing(seed, x, z + 1));
		}
		return state.setValue(IronBarsBlock.WEST, railing(seed, x - 1, z)).setValue(IronBarsBlock.EAST, railing(seed, x + 1, z));
	}

	private static boolean railing(long seed, int x, int z) {
		return Level2Layout.tile(seed, x, z).kind() == Kind.RAILING;
	}

	/** A niche two blocks high with a breaker box or a gauge on its back wall. */
	private static BlockState alcove(long seed, Tile tile, int x, int z, int h) {
		if (h > 2) return wall(seed, x, z);
		if (h == 1) return air();
		Block fitting = (Level2Layout.hash(seed, x, z, 0x41DA) & 1) == 0 ? Level2Blocks.BREAKER_BOX : Level2Blocks.PRESSURE_GAUGE;
		return fitting.defaultBlockState().setValue(Level2WallDetailBlock.FACING, Direction.from2DDataValue(horizontal(tile.dir())));
	}

	/** Low pipes: lamps drop a block and pipes hang beside them, leaving a little over two blocks of headroom. */
	private static BlockState lowPipes(long seed, int x, int z, int h) {
		if (h == 4) return wall(seed, x, z);
		BlockState fixture = light(seed, x, z);
		if (!fixture.isAir()) return fixture;
		Block pipe = Math.floorMod(Level2Layout.hash(seed, x, z, 0x41DB), 100) < 8
				? Level2Blocks.LEAKING_OVERHEAD_PIPE : Level2Blocks.OVERHEAD_PIPE_BRIDGE;
		// Across the tunnel; lightAxis is the way the tunnel runs.
		return pipe.defaultBlockState().setValue(Level2AxisBlock.AXIS,
				Level2Layout.lightAxis(seed, x, z) == 0 ? Direction.Axis.Z : Direction.Axis.X);
	}

	private static BlockState floorBlock(long seed, int x, int z, int h) {
		if (h >= 3) {
			Level2Layout.Profile profile = Level2Layout.profile(seed, x, z);
			if (profile == Level2Layout.Profile.LOW_PIPES) return lowPipes(seed, x, z, h);
			if (profile == Level2Layout.Profile.CHAMFER && h == 4 && Level2Layout.besideWall(seed, x, z)) return wall(seed, x, z);
			if (h == 3) {
				BlockState sign = utilityRoomSign(seed, x, z, 3);
				if (!sign.isAir()) return sign;
			}
		}
		if (h == 4) {
			BlockState fixture = light(seed, x, z);
			if (!fixture.isAir()) return fixture;
			int overhead = Level2Layout.overheadPipe(seed, x, z);
			if (overhead > 0) {
				Block pipe = overhead >= 3 ? Level2Blocks.LEAKING_OVERHEAD_PIPE : Level2Blocks.OVERHEAD_PIPE_BRIDGE;
				Direction.Axis axis = (overhead == 1 || overhead == 3) ? Direction.Axis.X : Direction.Axis.Z;
				return pipe.defaultBlockState().setValue(Level2AxisBlock.AXIS, axis);
			}
			Level2Layout.CeilingProp prop = Level2Layout.ceilingDetail(seed, x, z);
			if (prop == Level2Layout.CeilingProp.VENT) return state(Level2Blocks.CEILING_VENT);
			if (prop == Level2Layout.CeilingProp.SNAPPED_CABLES) return state(Level2Blocks.SNAPPED_CABLES);
			return air();
		}
		if (h == 2) {
			BlockState m = mark(seed, x, z);
			if (!m.isAir()) return m;
			BlockState sign = utilityRoomSign(seed, x, z, 2);
			if (!sign.isAir()) return sign;
			Level2Layout.WallDetail detail = Level2Layout.wallDetail(seed, x, z);
			if (detail != null) {
				Block block = switch (detail.prop()) {
					case BREAKER_BOX -> Level2Blocks.BREAKER_BOX;
					case PRESSURE_GAUGE -> Level2Blocks.PRESSURE_GAUGE;
					case HAZARD_SIGN -> Level2Blocks.HAZARD_SIGN;
				};
				return block.defaultBlockState().setValue(Level2WallDetailBlock.FACING, Direction.from2DDataValue(horizontal(detail.dir())));
			}
			return air();
		}
		if (h == 1) {
			int rail = Level2Layout.railAxis(seed, x, z);
			if (rail >= 0) {
				RailShape shape = rail == 0 ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
				if (Math.floorMod(x + z, 8) == 0) {
					return Blocks.POWERED_RAIL.defaultBlockState().setValue(PoweredRailBlock.SHAPE, shape).setValue(PoweredRailBlock.POWERED, true);
				}
				return Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape);
			}
		}
		return air();
	}

	private static BlockState roomBlock(long seed, int x, int z, int h) {
		int lx = Math.floorMod(x, Level2Plan.SIZE), lz = Math.floorMod(z, Level2Plan.SIZE);
		Level2Plan plan = Level2Layout.plan(seed, x, z);
		int r = plan.roomOf[Level2Plan.cell(lx / Level2Plan.CELL, lz / Level2Plan.CELL)];
		if (r < 0) return h == 4 ? light(seed, x, z) : air();
		Room room = plan.rooms.get(r);
		if (room.kind().utility() || room.kind().renovated() && Level2PoiPlan.site(seed, x, z) == null) {
			return utilityRoomBlock(seed, x, z, h);
		}
		int cx = (room.x0() + room.x1()) / 2, cz = (room.z0() + room.z1()) / 2;
		Direction face = Direction.from2DDataValue(Level2Layout.roomTurn(seed, x, z, room));
		if (room.kind() == RoomKind.EL3A) {
			// Lanterns near the corners too, so the walls are not left in the dark around one lamp.
			boolean corner = (lx == room.x0() + 2 || lx == room.x1() - 2) && (lz == room.z0() + 2 || lz == room.z1() - 2);
			if (h == 4) return corner ? Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true) : light(seed, x, z);
			if (lx == cx && lz == cz) return h == 1 ? Blocks.CRAFTING_TABLE.defaultBlockState() : h == 2 ? Blocks.LANTERN.defaultBlockState() : air();
			if (lx == cx - 1 && lz == cz && h == 1) {
				return BackroomsProps.RELAY_DROPOFF_BOX.defaultBlockState().trySetValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, face);
			}
			if (lx == cx + 1 && lz == cz && h == 1) {
				return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.from2DDataValue(Level2Layout.chestTurn(seed, x, z, room)));
			}
			// The door to B.N.T.G.'s headquarters (headquarters.OutpostDoorBlock), two steps south of the workbench.
			if (lx == cx && lz == cz + 2 && (h == 1 || h == 2)) {
				return dev.noclip.backrooms.headquarters.OutpostDoorBlock.of("bntg", h == 2, Direction.Axis.X);
			}
		} else if (room.kind() == RoomKind.MACCHINA) {
			if (h == 4) return light(seed, x, z);
			if (lx == cx && lz == cz) return h == 1 ? Level2Blocks.MACHINE_CABINET.defaultBlockState().setValue(Level2FacingBlock.FACING, face)
					: h == 2 ? Blocks.SOUL_LANTERN.defaultBlockState() : air();
			if (lx == cx + 1 && lz == cz && h == 1) return Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, face);
		}
		if (h == 4 && room.kind() == RoomKind.TRUNK) {
			// Pipes cross overhead where one cell meets the next.
			boolean alongX = room.w() > 1;
			if (Math.floorMod(alongX ? x : z, Level2Plan.CELL) == 0) {
				return Level2Blocks.OVERHEAD_PIPE_BRIDGE.defaultBlockState()
						.setValue(Level2AxisBlock.AXIS, alongX ? Direction.Axis.Z : Direction.Axis.X);
			}
		}
		return h == 4 ? light(seed, x, z) : air();
	}

	private static BlockState roomAir(long seed, int x, int z, int h) {
		return h == 4 ? light(seed, x, z) : air();
	}

	private static BlockState utilityRoomSign(long seed, int x, int z, int h) {
		Level2UtilityRooms.SignSpot spot = Level2UtilityRooms.signAt(seed, x, z, h);
		if (spot == null) return air();
		Level2UtilityBlocks.UtilitySignKind kind = switch (spot.signKind()) {
			case Level2UtilityRooms.SIGN_VALVE -> Level2UtilityBlocks.UtilitySignKind.VALVE;
			case Level2UtilityRooms.SIGN_WTP -> Level2UtilityBlocks.UtilitySignKind.WTP;
			case Level2UtilityRooms.SIGN_SHOP -> Level2UtilityBlocks.UtilitySignKind.SHOP;
			case Level2UtilityRooms.SIGN_CREW -> Level2UtilityBlocks.UtilitySignKind.CREW;
			case Level2UtilityRooms.SIGN_STEAM -> Level2UtilityBlocks.UtilitySignKind.STEAM;
			case Level2UtilityRooms.SIGN_STOR -> Level2UtilityBlocks.UtilitySignKind.STOR;
			case Level2UtilityRooms.SIGN_ELEC -> Level2UtilityBlocks.UtilitySignKind.ELEC;
			case Level2UtilityRooms.SIGN_CORN -> Level2UtilityBlocks.UtilitySignKind.CORN;
			default -> Level2UtilityBlocks.UtilitySignKind.PUMP;
		};
		return Level2Blocks.UTILITY_ROOM_SIGN.defaultBlockState()
				.setValue(Level2UtilityBlocks.FACING, toward(spot.facing()))
				.setValue(Level2UtilityBlocks.SIGN_KIND, kind)
				.setValue(Level2UtilityBlocks.CODE, spot.code());
	}

	private static BlockState utilityRoomBlock(long seed, int x, int z, int h) {
		if (h == 4) {
			BlockState lamp = light(seed, x, z);
			if (!lamp.isAir()) return lamp;
		}
		int rx = Math.floorDiv(x, Level2Plan.SIZE), rz = Math.floorDiv(z, Level2Plan.SIZE);
		int lx = Math.floorMod(x, Level2Plan.SIZE), lz = Math.floorMod(z, Level2Plan.SIZE);
		Level2Plan plan = Level2Plan.of(seed, rx, rz);
		int r = plan.roomOf[Level2Plan.cell(lx / Level2Plan.CELL, lz / Level2Plan.CELL)];
		if (r < 0) return air();
		Room room = plan.rooms.get(r);
		Level2UtilityRooms.Piece piece = Level2UtilityRooms.pieceAt(seed, rx, rz, plan, room, lx, lz, h);
		if (piece == null) return air();
		Direction dir = toward(piece.dir());
		Level2UtilityBlocks.UtilityPart part = switch (piece.part()) {
			case Level2UtilityRooms.PART_LEFT -> Level2UtilityBlocks.UtilityPart.LEFT;
			case Level2UtilityRooms.PART_MID -> Level2UtilityBlocks.UtilityPart.MID;
			case Level2UtilityRooms.PART_RIGHT -> Level2UtilityBlocks.UtilityPart.RIGHT;
			default -> Level2UtilityBlocks.UtilityPart.SINGLE;
		};
		return switch (piece.prop()) {
			case BOOSTER_PUMP_BODY -> Level2Blocks.BOOSTER_PUMP_BODY.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case PUMP_MOTOR_HOUSING -> Level2Blocks.PUMP_MOTOR_HOUSING.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.EXPOSED, piece.flag());
			case PUMP_STARTER_CABINET -> Level2Blocks.PUMP_STARTER_CABINET.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case PIPE_SCHEMATIC_BOARD -> Level2Blocks.PIPE_SCHEMATIC_BOARD.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir)
					.setValue(Level2UtilityBlocks.PART, part)
					.setValue(Level2UtilityBlocks.STYLE, piece.style());
			case VALVE_CONTROL_CONSOLE -> Level2Blocks.VALVE_CONTROL_CONSOLE.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir)
					.setValue(Level2UtilityBlocks.PART, part)
					.setValue(Level2UtilityBlocks.STYLE, piece.style());
			case HANDWHEEL_MANIFOLD -> Level2Blocks.HANDWHEEL_MANIFOLD.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir)
					.setValue(Level2UtilityBlocks.OPEN, piece.flag())
					.setValue(Level2UtilityBlocks.STYLE, piece.style());
			case LOCKOUT_VALVE_TAG -> Level2Blocks.LOCKOUT_VALVE_TAG.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir);
			case FILTRATION_TANK_LOWER -> Level2Blocks.FILTRATION_TANK_LOWER.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case FILTRATION_TANK_UPPER -> Level2Blocks.FILTRATION_TANK_UPPER.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case CHEMICAL_DOSING_DRUM -> Level2Blocks.CHEMICAL_DOSING_DRUM.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case SAMPLING_SINK -> Level2Blocks.SAMPLING_SINK.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.RUNNING, piece.flag());
			case PRESSURE_GAUGE -> Level2Blocks.PRESSURE_GAUGE.defaultBlockState()
					.setValue(Level2WallDetailBlock.FACING, dir);
			case HAZARD_SIGN -> Level2Blocks.HAZARD_SIGN.defaultBlockState()
					.setValue(Level2WallDetailBlock.FACING, dir);
			case OIL_DRUM -> state(Level2Blocks.OIL_DRUM);
			case TOOLBOX -> state(Level2Blocks.TOOLBOX);
			case SCRAP_HEAP -> state(Level2Blocks.SCRAP_HEAP);
			case CABLE_REEL -> state(Level2Blocks.CABLE_REEL);
			case WOODEN_CRATE -> state(Level2Blocks.WOODEN_CRATE);
			case LUMBER_STACK -> state(Level2Blocks.LUMBER_STACK);
			case MACHINE_CABINET -> facing(Level2Blocks.MACHINE_CABINET, piece.dir());
			case MACHINE_PANEL -> facing(Level2Blocks.MACHINE_PANEL, piece.dir());
			case OVERHEAD_PIPE -> Level2Blocks.OVERHEAD_PIPE_BRIDGE.defaultBlockState()
					.setValue(Level2AxisBlock.AXIS, dir.getAxis());
			case LEAKING_OVERHEAD_PIPE -> Level2Blocks.LEAKING_OVERHEAD_PIPE.defaultBlockState()
					.setValue(Level2AxisBlock.AXIS, dir.getAxis());
			case HEAVY_WORKBENCH -> Level2Blocks.HEAVY_WORKBENCH.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case PEGBOARD_TOOL_RACK -> Level2Blocks.PEGBOARD_TOOL_RACK.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case PARTS_DRAWER_CABINET -> Level2Blocks.PARTS_DRAWER_CABINET.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case GAS_CYLINDER_RACK -> Level2Blocks.GAS_CYLINDER_RACK.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case CREW_LOCKER_LOWER -> Level2Blocks.CREW_LOCKER_LOWER.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir)
					.setValue(Level2UtilityBlocks.OPEN, piece.flag())
					.setValue(Level2UtilityBlocks.STYLE, piece.style());
			case CREW_LOCKER_UPPER -> Level2Blocks.CREW_LOCKER_UPPER.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir)
					.setValue(Level2UtilityBlocks.OPEN, piece.flag())
					.setValue(Level2UtilityBlocks.STYLE, piece.style());
			case PUNCH_CLOCK_WALL -> Level2Blocks.PUNCH_CLOCK_WALL.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case INSPECTION_LOG_DESK -> Level2Blocks.INSPECTION_LOG_DESK.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case CREW_COFFEE_TABLE -> Level2Blocks.CREW_COFFEE_TABLE.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case STEAM_HEADER_TANK -> Level2Blocks.STEAM_HEADER_TANK.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir)
					.setValue(Level2UtilityBlocks.PART, part)
					.setValue(Level2UtilityBlocks.STYLE, piece.style());
			case STEAM_TRAP_UNIT -> Level2Blocks.STEAM_TRAP_UNIT.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case CONDENSATE_TANK -> Level2Blocks.CONDENSATE_TANK.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case HOT_SURFACE_SIGN -> Level2Blocks.HOT_SURFACE_SIGN.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir);
			case INSULATED_PIPE_ELBOW -> Level2Blocks.INSULATED_PIPE_ELBOW.defaultBlockState()
					.setValue(Level2UtilityBlocks.FACING, dir).setValue(Level2UtilityBlocks.STYLE, piece.style());
			case NONE -> air();
		};
	}

	private static BlockState floor(long seed, Tile tile, int x, int z) {
		if (tile.kind() != Kind.FLOOR && tile.kind() != Kind.ROOM && tile.kind() != Kind.UTILITY_PROP) return state(Level2Blocks.UTILITY_FLOOR);
		RoomKind kind = Level2Layout.roomKindAt(seed, x, z);
		if (kind != null && (kind.utility() || kind.renovated() && Level2PoiPlan.site(seed, x, z) == null)) {
			int rx = Math.floorDiv(x, Level2Plan.SIZE), rz = Math.floorDiv(z, Level2Plan.SIZE);
			int lx = Math.floorMod(x, Level2Plan.SIZE), lz = Math.floorMod(z, Level2Plan.SIZE);
			Level2Plan plan = Level2Plan.of(seed, rx, rz);
			int r = plan.roomOf[Level2Plan.cell(lx / Level2Plan.CELL, lz / Level2Plan.CELL)];
			return switch (Level2UtilityRooms.floorKind(seed, rx, rz, plan, plan.rooms.get(r), lx, lz)) {
				case Level2UtilityRooms.FLOOR_PLINTH -> state(Level2Blocks.CONCRETE_PLINTH);
				case Level2UtilityRooms.FLOOR_DRAIN -> state(Level2Blocks.FLOOR_DRAIN_GRATE);
				case Level2UtilityRooms.FLOOR_DAMP -> state(Level2Blocks.DAMP_UTILITY_FLOOR);
				case Level2UtilityRooms.FLOOR_PUDDLED -> state(Level2Blocks.PUDDLED_UTILITY_FLOOR);
				case Level2UtilityRooms.FLOOR_DEBRIS -> state(Level2Blocks.DEBRIS_UTILITY_FLOOR);
				default -> state(Level2Blocks.UTILITY_FLOOR);
			};
		}
		if (kind == RoomKind.EL3A) return state(Level2Blocks.UTILITY_FLOOR);
		if (kind == RoomKind.MACCHINA) return state(Level2Blocks.BLACK_BRICK_WALL);
		int flooded = Level2Layout.floodedStage(seed, x, z);
		// A half-sunk slab under water: wet feet, not a ditch to climb out of with a hound behind you.
		if (flooded == 2) return Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true);
		if (Level2Layout.isDrainGrate(seed, x, z)) return state(Level2Blocks.DRAIN_GRATE);
		if (flooded == 1) return state(Level2Blocks.PUDDLED_UTILITY_FLOOR);
		int ductAxis = Level2Layout.floorCableDuctAxis(seed, x, z);
		if (ductAxis >= 0) {
			return Level2Blocks.FLOOR_CABLE_DUCT.defaultBlockState()
					.setValue(Level2AxisBlock.AXIS, ductAxis == 0 ? Direction.Axis.X : Direction.Axis.Z);
		}
		if (Level2Layout.cold(seed, x, z) && !Level2Layout.isOfficePatch(seed, x, z)) {
			return state(Level2Blocks.FROSTED_UTILITY_FLOOR);
		}
		return switch (Level2Layout.ground(seed, x, z)) {
			case DEBRIS -> state(Level2Blocks.DEBRIS_UTILITY_FLOOR);
			case DAMP -> state(Level2Blocks.DAMP_UTILITY_FLOOR);
			case PLAIN -> state(Level2Blocks.UTILITY_FLOOR);
		};
	}

	private static BlockState wall(long seed, int x, int z) {
		if (Level2Layout.cold(seed, x, z) && !Level2Layout.isOfficePatch(seed, x, z)) {
			return state(Level2Blocks.FROSTED_UTILITY_WALL);
		}
		return switch (Level2Layout.finish(seed, x, z)) {
			case CONCRETE -> state(Level2Blocks.UTILITY_WALL);
			case STAINED -> state(Level2Blocks.STAINED_UTILITY_WALL);
			case MUDDY_BRICK -> state(Level2Blocks.MUDDY_BRICK_WALL);
			case BLACK_BRICK -> state(Level2Blocks.BLACK_BRICK_WALL);
			case PAINTED -> state(Level2Blocks.PAINTED_BRICK_WALL);
		};
	}

	/** One bank of pipes: the fat pipe at the bottom, steel pipes at chest height, a cable tray, thin pipes on top. */
	private static BlockState bank(long seed, int x, int y, int z, int dir) {
		int axis = dir == Level2Plan.NORTH || dir == Level2Plan.SOUTH ? 0 : 1;
		Block block = switch (y - FLOOR_Y) {
			case 1 -> Level2Layout.palette(seed, x, z, axis) == Level2Layout.Palette.GREEN ? Level2Blocks.GREEN_PIPE : Level2Blocks.INSULATED_PIPE;
			case 2 -> middlePipes(seed, x, y, z);
			case 3 -> Level2Blocks.CONDUIT_TRAY;
			default -> Level2Blocks.SMALL_PIPES;
		};
		return block.defaultBlockState().setValue(Level2BankBlock.FACING, Direction.from2DDataValue(horizontal(dir)));
	}

	private static Block middlePipes(long seed, int x, int y, int z) {
		if (Level2Layout.bladeTrail(seed, x, z)) return Level2Blocks.BLUE_LIGHT_PIPES;
		int roll = Level2Layout.bankRoll(seed, x, y, z);
		if (Level2Layout.hot(seed, x, z) && roll < 30) return Level2Blocks.STEAM_PIPES;
		if (Level2Layout.gas(seed, x, z) && roll < 38) return Level2Blocks.BURST_GAS_PIPES;
		if (Level2Layout.cold(seed, x, z) && roll < 45) return Level2Blocks.FROSTED_PIPES;
		if (roll < 4) return Level2Blocks.LEAKING_PIPES;
		if (roll < 12) return Level2Blocks.VALVE_PIPES;
		return Level2Blocks.STEEL_PIPES;
	}

	/** Where a bank of pipes ends, a machine cabinet stands in its place, the pipes going on above it. */
	private static BlockState machine(long seed, Tile tile, int x, int y, int z, int h) {
		if (h == 1) return facing(Level2Blocks.MACHINE_CABINET, tile.dir());
		if (h == 2) return facing(Level2Blocks.MACHINE_PANEL, tile.dir());
		return bank(seed, x, y, z, tile.dir());
	}

	private static BlockState light(long seed, int x, int z) {
		Block block = switch (Level2Layout.light(seed, x, z)) {
			case NONE -> null;
			case WHITE -> Level2Blocks.UTILITY_LIGHT;
			case WARM -> Level2Blocks.WARM_UTILITY_LIGHT;
			case DEAD -> Level2Blocks.BROKEN_UTILITY_LIGHT;
			case VIOLET -> Level2Blocks.EMERGENCY_LIGHT;
			case BULB -> Level2Blocks.CAGED_BULB;
			case DEAD_BULB -> Level2Blocks.BROKEN_CAGED_BULB;
		};
		if (block == null) return air();
		return block.defaultBlockState().setValue(Level2AxisBlock.AXIS, Level2Layout.lightAxis(seed, x, z) == 0 ? Direction.Axis.X : Direction.Axis.Z);
	}

	/**
	 * A steel door, closed, its panel flush with the tunnel side of the wall. The plan's dir points into the tunnel;
	 * a vanilla door faces the way you look when you place it, which is into the room.
	 */
	private static BlockState door(Tile tile, int h) {
		Block block = tile.kind() == Kind.DOOR ? Level2Blocks.STEEL_DOOR : Level2Blocks.LOCKED_STEEL_DOOR;
		Direction into = Direction.from2DDataValue(horizontal(tile.dir())).getOpposite();
		return block.defaultBlockState().setValue(DoorBlock.FACING, into)
				.setValue(DoorBlock.HALF, h == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
				.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT).setValue(DoorBlock.OPEN, false).setValue(DoorBlock.POWERED, false);
	}

	private static BlockState facing(Block block, int dir) {
		return block.defaultBlockState().setValue(Level2FacingBlock.FACING, Direction.from2DDataValue(horizontal(dir)));
	}

	/** Plan directions (north, east, south, west) to Minecraft's 2D data values (south, west, north, east). */
	static int horizontal(int dir) {
		return switch (dir) {
			case Level2Plan.NORTH -> 2;
			case Level2Plan.EAST -> 3;
			case Level2Plan.SOUTH -> 0;
			default -> 1;
		};
	}

	private static BlockState state(Block block) {
		return block.defaultBlockState();
	}

	private static BlockState air() {
		return Blocks.AIR.defaultBlockState();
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
			for (int z = 0; z < 16; z++) {
				int wx = minX + x, wz = minZ + z;
				Tile tile = Level2Layout.tile(seed, wx, wz);
				Level2Layout.Part[] parts = Level2Layout.parts(seed, wx, wz);
				for (int y = 0; y < HEIGHT; y++) {
					BlockState state = block(seed, tile, parts, wx, y, wz);
					chunk.setBlockState(pos.set(x, y, z), state);
					if (state.is(Blocks.CHEST)) {
						ChestBlockEntity chest = new ChestBlockEntity(new BlockPos(wx, y, wz), state);
						chest.setLootTable(Level2Bases.SUPPLIES, Level2Layout.hash(seed, wx, wz, 0x10C7));
						chunk.setBlockEntity(chest);
					}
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
		BlockState[] column = new BlockState[HEIGHT];
		for (int y = 0; y < HEIGHT; y++) column[y] = blockAt(seed, x, y, z);
		return new NoiseColumn(0, column);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		return HEIGHT;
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
		return 0;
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
