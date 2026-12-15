package dev.noclip.backrooms.level3;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Interactive block implementations and shared blockstate properties for Level 3's realistic power-station halls.
 * All directional shapes follow Level3Shapes.facing(...) convention: facing=south mounts on north edge toward +Z.
 */
final class Level3StationBlocks {
	private static final Map<UUID, Integer> PHONE_COOLDOWN = ServerState.track(new HashMap<>());
	private static final Map<BlockPos, Integer> TIMECLOCK_TAPS = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> TIMECLOCK_SANITY_COOLDOWN = ServerState.track(new HashMap<>());

	private record Landmark(String labelKey, int dx, int dz, int dist) {
	}

	private static Landmark nearestLandmark(long seed, int x, int z) {
		Landmark best = null;
		int[] gate = GammaPlan.nearestGate(seed, x, z);
		if (gate != null) {
			int dx = gate[0] - x, dz = gate[1] - z;
			best = new Landmark("message.noclip_backrooms.level3.station.landmark_gamma",
					dx, dz, Math.max(1, (int) Math.round(Math.hypot(dx, dz))));
		}
		for (Level3Events.Placed placed : Level3Events.hallsNear(seed, x, z, 280)) {
			Level3Plan.HallKind kind = placed.hall().kind();
			String labelKey = switch (kind) {
				case BASE -> "message.noclip_backrooms.level3.station.landmark_base";
				case SANCTUM -> "message.noclip_backrooms.level3.station.landmark_sanctum";
				default -> null;
			};
			if (labelKey == null) continue;
			int cx = placed.x0() + Level3Halls.width(placed.hall()) / 2;
			int cz = placed.z0() + Level3Halls.depth(placed.hall()) / 2;
			int dx = cx - x, dz = cz - z;
			int dist = Math.max(1, (int) Math.round(Math.hypot(dx, dz)));
			if (best == null || dist < best.dist()) {
				best = new Landmark(labelKey, dx, dz, dist);
			}
		}
		return best;
	}

	private static Component compass(int dx, int dz) {
		String key;
		if (Math.abs(dx) > Math.abs(dz) * 2) key = dx > 0 ? "east" : "west";
		else if (Math.abs(dz) > Math.abs(dx) * 2) key = dz > 0 ? "south" : "north";
		else key = (dz < 0 ? "north_" : "south_") + (dx > 0 ? "east" : "west");
		return Component.translatable("direction.noclip_backrooms." + key);
	}

	enum StationPart implements StringRepresentable {
		SINGLE("single"),
		LEFT("left"),
		MID("mid"),
		RIGHT("right");

		private final String id;

		StationPart(String id) {
			this.id = id;
		}

		@Override
		public String getSerializedName() {
			return id;
		}
	}

	enum StationSignKind implements StringRepresentable {
		CONTROL("control"),
		HV("hv"),
		PUMP("pump"),
		GEN("gen"),
		BOILER("boiler"),
		ASSEMBLY("assembly"),
		WORKSHOP("workshop"),
		LOCKERS("lockers"),
		BATTERY("battery");

		private final String id;

		StationSignKind(String id) {
			this.id = id;
		}

		@Override
		public String getSerializedName() {
			return id;
		}
	}

	static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	static final EnumProperty<StationPart> SHAPE = EnumProperty.create("shape", StationPart.class);
	static final EnumProperty<StationPart> PART = EnumProperty.create("part", StationPart.class);
	static final IntegerProperty STYLE = IntegerProperty.create("style", 0, 2);
	static final BooleanProperty UPPER = BooleanProperty.create("upper");
	static final BooleanProperty DAMAGED = BooleanProperty.create("damaged");
	static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	static final BooleanProperty RUNNING = BooleanProperty.create("running");
	static final EnumProperty<StationSignKind> SIGN_KIND = EnumProperty.create("kind", StationSignKind.class);

	private Level3StationBlocks() {
	}

	private static abstract class FacingStationBlock extends Block {
		private final Map<Direction, VoxelShape> shapes;

		FacingStationBlock(Properties properties, Map<Direction, VoxelShape> shapes) {
			super(properties);
			this.shapes = shapes;
			registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return shapes.get(state.getValue(FACING));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			Direction clicked = context.getClickedFace();
			Direction facing = clicked.getAxis().isHorizontal() ? clicked : context.getHorizontalDirection().getOpposite();
			return defaultBlockState().setValue(FACING, facing);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(FACING);
		}
	}

	static final class ControlDeskBlock extends FacingStationBlock {
		ControlDeskBlock(Properties properties) {
			super(properties, Level3Shapes.facing(0, 0, 0, 16, 15, 14));
			registerDefaultState(defaultBlockState().setValue(SHAPE, StationPart.SINGLE).setValue(STYLE, 0));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return defaultBlockState()
					.setValue(FACING, context.getHorizontalDirection().getOpposite())
					.setValue(SHAPE, StationPart.SINGLE)
					.setValue(STYLE, 0);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(SHAPE, STYLE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				int style = state.getValue(STYLE);
				level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.55F, style == 2 ? 0.6F : 1.05F);
				if (style == 1) {
					level.playSound(null, pos, Level3Sounds.CRACKLE, SoundSource.BLOCKS, 0.35F, 1.15F);
				}
				String key = switch (style) {
					case 1 -> "message.noclip_backrooms.level3.station.desk_overload";
					case 2 -> "message.noclip_backrooms.level3.station.desk_dead";
					default -> "message.noclip_backrooms.level3.station.desk_normal";
				};
				sp.sendOverlayMessage(Component.translatable(key));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class GridBoardBlock extends FacingStationBlock {
		GridBoardBlock(Properties properties) {
			super(properties, Level3Shapes.facing(0, 0, 0, 16, 16, 2.5));
			registerDefaultState(defaultBlockState().setValue(PART, StationPart.SINGLE).setValue(STYLE, 0));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(PART, StationPart.SINGLE).setValue(STYLE, 0);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(PART, STYLE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				int style = state.getValue(STYLE);
				sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.55F, 0.95F);
				if (style == 1) {
					sl.playSound(null, pos, Level3Sounds.CRACKLE, SoundSource.BLOCKS, 0.4F, 0.9F);
				}
				int hallCount = 0;
				Landmark landmark = null;
				if (Level3.is(sl)) {
					long seed = Level3ChunkGenerator.planSeed(sl.getChunkSource().randomState());
					Level3Plan plan = Level3Layout.plan(seed, pos.getX(), pos.getZ());
					hallCount = plan.halls.size();
					landmark = nearestLandmark(seed, pos.getX(), pos.getZ());
				}
				if (landmark != null) {
					String key = switch (style) {
						case 1 -> "message.noclip_backrooms.level3.station.grid_overload_clue";
						case 2 -> "message.noclip_backrooms.level3.station.grid_dead_clue";
						default -> "message.noclip_backrooms.level3.station.grid_normal_clue";
					};
					sp.sendOverlayMessage(Component.translatable(key, hallCount,
							Component.translatable(landmark.labelKey()), compass(landmark.dx(), landmark.dz()), landmark.dist()));
				} else {
					String key = switch (style) {
						case 1 -> "message.noclip_backrooms.level3.station.grid_overload";
						case 2 -> "message.noclip_backrooms.level3.station.grid_dead";
						default -> "message.noclip_backrooms.level3.station.grid_normal";
					};
					sp.sendOverlayMessage(Component.translatable(key, hallCount));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class MonitorWallBlock extends FacingStationBlock {
		MonitorWallBlock(Properties properties) {
			super(properties, Level3Shapes.facing(1, 1, 0, 15, 15, 7));
			registerDefaultState(defaultBlockState().setValue(STYLE, 0));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(STYLE, 0);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(STYLE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				int style = state.getValue(STYLE);
				level.playSound(null, pos, Level3Sounds.CRACKLE, SoundSource.BLOCKS, 0.4F, style == 2 ? 0.55F : 1.0F);
				String key = switch (style) {
					case 1 -> "message.noclip_backrooms.level3.station.monitor_overload";
					case 2 -> "message.noclip_backrooms.level3.station.monitor_dead";
					default -> "message.noclip_backrooms.level3.station.monitor_normal";
				};
				sp.sendOverlayMessage(Component.translatable(key));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class EmergencyPhoneBlock extends FacingStationBlock {
		EmergencyPhoneBlock(Properties properties) {
			super(properties, Level3Shapes.facing(4, 3, 0, 12, 14, 4.5));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				int now = sl.getServer().getTickCount();
				int next = PHONE_COOLDOWN.getOrDefault(sp.getUUID(), 0);
				if (now >= next) {
					PHONE_COOLDOWN.put(sp.getUUID(), now + 15);
					sl.playSound(null, pos, Level3Sounds.CRACKLE, SoundSource.BLOCKS, 0.55F, 0.85F);
				}
				if (Level3.is(sl)) {
					long seed = Level3ChunkGenerator.planSeed(sl.getChunkSource().randomState());
					int[] gate = GammaPlan.nearestGate(seed, pos.getX(), pos.getZ());
					if (gate != null) {
						int dx = gate[0] - pos.getX();
						int dz = gate[1] - pos.getZ();
						int dist = Math.max(1, (int) Math.round(Math.hypot(dx, dz)));
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.phone_clue", compass(dx, dz), dist));
						return InteractionResult.SUCCESS;
					}
					Landmark fallback = nearestLandmark(seed, pos.getX(), pos.getZ());
					if (fallback != null) {
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.phone_clue_target",
								Component.translatable(fallback.labelKey()), compass(fallback.dx(), fallback.dz()), fallback.dist()));
						return InteractionResult.SUCCESS;
					}
				}
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.phone_static"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class TransformerCoreBlock extends FacingStationBlock {
		TransformerCoreBlock(Properties properties) {
			super(properties, Level3Shapes.facing(1, 0, 1, 15, 16, 15));
			registerDefaultState(defaultBlockState().setValue(UPPER, false));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(UPPER, false);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(UPPER);
		}

		@Override
		public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
			if (!state.getValue(UPPER) && random.nextInt(100) == 0) {
				level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
						Level3Sounds.HUM, SoundSource.BLOCKS, 0.45F, 0.55F, false);
			}
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				level.playSound(null, pos, Level3Sounds.HUM, SoundSource.BLOCKS, 0.45F, 0.6F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.transformer_status"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class HvBushingBlock extends Block {
		private static final VoxelShape SHAPE_BOX = Block.box(4, 0, 4, 12, 16, 12);

		HvBushingBlock(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(DAMAGED, false));
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return SHAPE_BOX;
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return defaultBlockState().setValue(DAMAGED, false);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(DAMAGED);
		}

		@Override
		public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
			if (state.getValue(DAMAGED) && random.nextInt(8) == 0) {
				level.addParticle(ParticleTypes.ELECTRIC_SPARK,
						pos.getX() + 0.3 + random.nextDouble() * 0.4,
						pos.getY() + 0.5 + random.nextDouble() * 0.4,
						pos.getZ() + 0.3 + random.nextDouble() * 0.4,
						0.0, 0.02, 0.0);
				if (random.nextInt(6) == 0) {
					level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
							Level3Sounds.SPARK, SoundSource.BLOCKS, 0.3F, 1.1F, false);
				}
			}
		}
	}

	static final class HvFenceBlock extends Block {
		static final BooleanProperty NORTH = BlockStateProperties.NORTH;
		static final BooleanProperty EAST = BlockStateProperties.EAST;
		static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
		static final BooleanProperty WEST = BlockStateProperties.WEST;
		private static final VoxelShape[] SHAPES = buildShapes();

		HvFenceBlock(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any()
					.setValue(NORTH, false)
					.setValue(EAST, false)
					.setValue(SOUTH, false)
					.setValue(WEST, false));
		}

		private static VoxelShape[] buildShapes() {
			VoxelShape[] arr = new VoxelShape[16];
			VoxelShape post = Block.box(6.5, 0, 6.5, 9.5, 16, 9.5);
			VoxelShape nArm = Block.box(7, 0, 0, 9, 16, 6.5);
			VoxelShape eArm = Block.box(9.5, 0, 7, 16, 16, 9);
			VoxelShape sArm = Block.box(7, 0, 9.5, 9, 16, 16);
			VoxelShape wArm = Block.box(0, 0, 7, 6.5, 16, 9);
			for (int mask = 0; mask < 16; mask++) {
				VoxelShape shape = post;
				if ((mask & 1) != 0) shape = Shapes.or(shape, nArm);
				if ((mask & 2) != 0) shape = Shapes.or(shape, eArm);
				if ((mask & 4) != 0) shape = Shapes.or(shape, sArm);
				if ((mask & 8) != 0) shape = Shapes.or(shape, wArm);
				arr[mask] = shape;
			}
			return arr;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			int mask = (state.getValue(NORTH) ? 1 : 0)
					| (state.getValue(EAST) ? 2 : 0)
					| (state.getValue(SOUTH) ? 4 : 0)
					| (state.getValue(WEST) ? 8 : 0);
			return SHAPES[mask];
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			Level level = context.getLevel();
			BlockPos pos = context.getClickedPos();
			return defaultBlockState()
					.setValue(NORTH, connects(level.getBlockState(pos.north())))
					.setValue(EAST, connects(level.getBlockState(pos.east())))
					.setValue(SOUTH, connects(level.getBlockState(pos.south())))
					.setValue(WEST, connects(level.getBlockState(pos.west())));
		}

		private boolean connects(BlockState neighbor) {
			return neighbor.is(this);
		}

		@Override
		protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
				Direction dir, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
			if (dir.getAxis().isVertical()) return state;
			boolean connected = connects(neighborState);
			return switch (dir) {
				case NORTH -> state.setValue(NORTH, connected);
				case EAST -> state.setValue(EAST, connected);
				case SOUTH -> state.setValue(SOUTH, connected);
				case WEST -> state.setValue(WEST, connected);
				default -> state;
			};
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(NORTH, EAST, SOUTH, WEST);
		}
	}

	static final class CentrifugalPumpBlock extends FacingStationBlock {
		CentrifugalPumpBlock(Properties properties) {
			super(properties, Level3Shapes.facing(1, 0, 2, 15, 13, 14));
			registerDefaultState(defaultBlockState().setValue(SHAPE, StationPart.SINGLE));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(SHAPE, StationPart.SINGLE);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(SHAPE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				level.playSound(null, pos, Level3Sounds.HUM, SoundSource.BLOCKS, 0.45F, 0.72F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.pump_status"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class PressureGaugeBlock extends FacingStationBlock {
		PressureGaugeBlock(Properties properties) {
			super(properties, Level3Shapes.facing(4.5, 4, 0, 11.5, 12.5, 4));
			registerDefaultState(defaultBlockState().setValue(STYLE, 0));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(STYLE, 0);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(STYLE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				int style = state.getValue(STYLE);
				level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4F, 1.25F);
				String key = switch (style) {
					case 1 -> "message.noclip_backrooms.level3.station.gauge_high";
					case 2 -> "message.noclip_backrooms.level3.station.gauge_zero";
					default -> "message.noclip_backrooms.level3.station.gauge_normal";
				};
				sp.sendOverlayMessage(Component.translatable(key));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class RedValveBlock extends FacingStationBlock {
		RedValveBlock(Properties properties) {
			super(properties, Level3Shapes.facing(3, 3, 0, 13, 13, 6));
			registerDefaultState(defaultBlockState().setValue(OPEN, false));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(OPEN, false);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(OPEN);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				boolean nowOpen = !state.getValue(OPEN);
				level.setBlock(pos, state.setValue(OPEN, nowOpen), 3);
				level.playSound(null, pos,
						nowOpen ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE,
						SoundSource.BLOCKS, 0.7F, nowOpen ? 0.9F : 0.75F);
				level.playSound(null, pos, Level3Sounds.SLUDGE, SoundSource.BLOCKS, 0.35F, nowOpen ? 1.1F : 0.75F);
				sp.sendOverlayMessage(Component.translatable(nowOpen
						? "message.noclip_backrooms.level3.station.valve_open"
						: "message.noclip_backrooms.level3.station.valve_closed"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class RoomSignBlock extends FacingStationBlock {
		RoomSignBlock(Properties properties) {
			super(properties, Level3Shapes.facing(1.5, 5, 0, 14.5, 11, 1.2));
			registerDefaultState(defaultBlockState().setValue(SIGN_KIND, StationSignKind.CONTROL));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(SIGN_KIND, StationSignKind.CONTROL);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(SIGN_KIND);
		}
	}

	static final class WorkbenchBlock extends FacingStationBlock {
		WorkbenchBlock(Properties properties) {
			super(properties, Level3Shapes.facing(0, 0, 1, 16, 15, 14));
			registerDefaultState(defaultBlockState().setValue(SHAPE, StationPart.SINGLE));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(SHAPE, StationPart.SINGLE);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(SHAPE);
		}
	}

	static final class PegboardWallBlock extends FacingStationBlock {
		PegboardWallBlock(Properties properties) {
			super(properties, Level3Shapes.facing(0, 1, 0, 16, 15, 2));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.45F, 1.15F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.pegboard_memo"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class PartsRackBlock extends FacingStationBlock {
		PartsRackBlock(Properties properties) {
			super(properties, Level3Shapes.facing(1, 0, 1, 15, 16, 14));
			registerDefaultState(defaultBlockState().setValue(UPPER, false).setValue(STYLE, 0));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
					.setValue(UPPER, false).setValue(STYLE, 0);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(UPPER, STYLE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				int style = state.getValue(STYLE);
				level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.4F, 1.2F);
				String key = switch (style) {
					case 1 -> "message.noclip_backrooms.level3.station.parts_rack_s1";
					case 2 -> "message.noclip_backrooms.level3.station.parts_rack_s2";
					default -> "message.noclip_backrooms.level3.station.parts_rack_s0";
				};
				sp.sendOverlayMessage(Component.translatable(key));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class CableSpoolBlock extends FacingStationBlock {
		CableSpoolBlock(Properties properties) {
			super(properties, Level3Shapes.facing(2, 0, 2, 14, 15, 14));
		}
	}

	static final class LockerBlock extends FacingStationBlock {
		LockerBlock(Properties properties) {
			super(properties, Level3Shapes.facing(1, 0, 0, 15, 16, 13));
			registerDefaultState(defaultBlockState().setValue(UPPER, false).setValue(OPEN, false));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(UPPER, false).setValue(OPEN, false);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(UPPER, OPEN);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				boolean nowOpen = !state.getValue(OPEN);
				boolean isUpper = state.getValue(UPPER);
				level.setBlock(pos, state.setValue(OPEN, nowOpen), 3);
				BlockPos matePos = isUpper ? pos.below() : pos.above();
				BlockState mate = level.getBlockState(matePos);
				if (mate.is(this) && mate.getValue(UPPER) == !isUpper) {
					level.setBlock(matePos, mate.setValue(OPEN, nowOpen), 3);
				}
				level.playSound(null, pos, nowOpen ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
						SoundSource.BLOCKS, 0.75F, nowOpen ? 1.05F : 0.9F);
				sp.sendOverlayMessage(Component.translatable(nowOpen
						? "message.noclip_backrooms.level3.station.locker_open"
						: "message.noclip_backrooms.level3.station.locker_closed"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class LockerBenchBlock extends FacingStationBlock {
		LockerBenchBlock(Properties properties) {
			super(properties, Level3Shapes.facing(0, 0, 3, 16, 8, 13));
			registerDefaultState(defaultBlockState().setValue(SHAPE, StationPart.SINGLE));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(SHAPE, StationPart.SINGLE);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(SHAPE);
		}
	}

	static final class HardhatRackBlock extends FacingStationBlock {
		HardhatRackBlock(Properties properties) {
			super(properties, Level3Shapes.facing(1, 3, 0, 15, 13, 5));
		}
	}

	static final class UtilitySinkBlock extends FacingStationBlock {
		UtilitySinkBlock(Properties properties) {
			super(properties, Level3Shapes.facing(1, 0, 0, 15, 14, 13));
			registerDefaultState(defaultBlockState().setValue(RUNNING, false));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(RUNNING, false);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(RUNNING);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				boolean nowRunning = !state.getValue(RUNNING);
				level.setBlock(pos, state.setValue(RUNNING, nowRunning), 3);
				level.playSound(null, pos, nowRunning ? SoundEvents.BUCKET_EMPTY : SoundEvents.UI_BUTTON_CLICK.value(),
						SoundSource.BLOCKS, 0.55F, nowRunning ? 0.9F : 1.1F);
				sp.sendOverlayMessage(Component.translatable(nowRunning
						? "message.noclip_backrooms.level3.station.sink_on"
						: "message.noclip_backrooms.level3.station.sink_off"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class TimeclockBlock extends FacingStationBlock {
		TimeclockBlock(Properties properties) {
			super(properties, Level3Shapes.facing(4, 3, 0, 12, 13, 4));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				int taps = TIMECLOCK_TAPS.merge(pos.immutable(), 1, Integer::sum);
				sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6F, taps >= 2 ? 0.65F : 1.15F);
				if (taps >= 2) {
					if (!sp.isCreative()) {
						int now = sl.getServer().getTickCount();
						if (now >= TIMECLOCK_SANITY_COOLDOWN.getOrDefault(sp.getUUID(), 0)) {
							PlayerRpg.drainSanity(sp, 2.0F);
							TIMECLOCK_SANITY_COOLDOWN.put(sp.getUUID(), now + 1200);
						}
					}
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.timeclock_anomaly"));
				} else {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.timeclock_punch"));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class SafetyBoardBlock extends FacingStationBlock {
		SafetyBoardBlock(Properties properties) {
			super(properties, Level3Shapes.facing(0, 1, 0, 16, 15, 2));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.45F, 1.0F);
				int hallCount = 0;
				int criticalCount = 0;
				if (Level3.is(sl)) {
					long seed = Level3ChunkGenerator.planSeed(sl.getChunkSource().randomState());
					Level3Plan plan = Level3Layout.plan(seed, pos.getX(), pos.getZ());
					hallCount = plan.halls.size();
					for (Level3Plan.Hall h : plan.halls) {
						Level3Plan.HallKind k = h.kind();
						if (k == Level3Plan.HallKind.GENERATOR || k == Level3Plan.HallKind.TRANSFORMER_BAY || k == Level3Plan.HallKind.CONTROL_ROOM) {
							criticalCount++;
						}
					}
				}
				int negDays = -(17 + Math.floorMod(pos.getX() * 7 + pos.getZ() * 13, 900));
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.safety_board", negDays, hallCount, criticalCount));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class BatteryRackBlock extends FacingStationBlock {
		BatteryRackBlock(Properties properties) {
			super(properties, Level3Shapes.facing(1, 0, 1, 15, 16, 14));
			registerDefaultState(defaultBlockState().setValue(UPPER, false).setValue(STYLE, 0));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
					.setValue(UPPER, false).setValue(STYLE, 0);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(UPPER, STYLE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				int style = state.getValue(STYLE);
				level.playSound(null, pos, style == 1 ? Level3Sounds.CRACKLE : Level3Sounds.HUM, SoundSource.BLOCKS, 0.4F, 0.85F);
				String key = switch (style) {
					case 1 -> "message.noclip_backrooms.level3.station.battery_s1";
					case 2 -> "message.noclip_backrooms.level3.station.battery_s2";
					default -> "message.noclip_backrooms.level3.station.battery_s0";
				};
				sp.sendOverlayMessage(Component.translatable(key));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class DcPanelBlock extends FacingStationBlock {
		DcPanelBlock(Properties properties) {
			super(properties, Level3Shapes.facing(1, 1, 0, 15, 15, 4));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, 0.9F);
				boolean negative = Math.floorMod(pos.getX() + pos.getZ(), 2) == 1;
				sp.sendOverlayMessage(Component.translatable(negative
						? "message.noclip_backrooms.level3.station.dc_panel_negative"
						: "message.noclip_backrooms.level3.station.dc_panel_endless"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class ExhaustFanBlock extends FacingStationBlock {
		ExhaustFanBlock(Properties properties) {
			super(properties, Level3Shapes.facing(1, 1, 0, 15, 15, 3));
		}

		@Override
		public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
			if (random.nextInt(90) == 0) {
				level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
						Level3Sounds.HUM, SoundSource.BLOCKS, 0.35F, 0.42F, false);
			}
		}
	}

	static final class EstopButtonBlock extends FacingStationBlock {
		EstopButtonBlock(Properties properties) {
			super(properties, Level3Shapes.facing(5, 5, 0, 11, 11, 3));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.7F, 0.85F);
				level.playSound(null, pos, Level3Sounds.CRACKLE, SoundSource.BLOCKS, 0.4F, 1.05F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.estop"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class ExtinguisherBlock extends FacingStationBlock {
		ExtinguisherBlock(Properties properties) {
			super(properties, Level3Shapes.facing(5, 1, 0, 11, 14, 5));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, 1.2F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level3.station.extinguisher"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class ConvexMirrorBlock extends FacingStationBlock {
		ConvexMirrorBlock(Properties properties) {
			super(properties, Level3Shapes.facing(2, 2, 0, 14, 14, 3));
		}
	}

	static final class BreakerCabinetBlock extends FacingStationBlock {
		BreakerCabinetBlock(Properties properties) {
			super(properties, Level3Shapes.facing(2, 1, 0, 14, 15, 4));
			registerDefaultState(defaultBlockState().setValue(OPEN, false));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(OPEN, false);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(OPEN);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				boolean nowOpen = !state.getValue(OPEN);
				level.setBlock(pos, state.setValue(OPEN, nowOpen), 3);
				level.playSound(null, pos,
						nowOpen ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE,
						SoundSource.BLOCKS, 0.65F, nowOpen ? 1.05F : 0.9F);
				sp.sendOverlayMessage(Component.translatable(nowOpen
						? "message.noclip_backrooms.level3.station.breaker_open"
						: "message.noclip_backrooms.level3.station.breaker_closed"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class WarningBeaconBlock extends FacingStationBlock {
		WarningBeaconBlock(Properties properties) {
			super(properties, Level3Shapes.facing(5, 5, 0, 11, 13, 5));
		}
	}
}
