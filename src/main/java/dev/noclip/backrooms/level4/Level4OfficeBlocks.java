package dev.noclip.backrooms.level4;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 * Interactive block implementations and shared blockstate enums for Level 4's Phase 1 office rooms
 * (conference rooms, cubicle farms, and public restrooms).
 */
final class Level4OfficeBlocks {
	private static final int WHITEBOARD_DRAIN_COOLDOWN = 20 * 45;
	private static final int SINK_RESTORE_COOLDOWN = 20 * 60;
	private static final int TOILET_FLUSH_COOLDOWN = 20 * 15;
	private static final int COFFEE_BREW_COOLDOWN = 20 * 60;
	private static final int SHREDDER_COOLDOWN = 20 * 8;
	private static final int SERVER_LOG_COOLDOWN = 20 * 10;
	private static final int CLOCK_DRAIN_COOLDOWN = 20 * 60;

	private static final Map<UUID, Integer> WHITEBOARD_DRAIN_NEXT = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> SINK_RESTORE_NEXT = ServerState.track(new HashMap<>());
	private static final Map<BlockPos, Integer> TOILET_FLUSH_NEXT = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> COFFEE_BREW_NEXT = ServerState.track(new HashMap<>());
	private static final Map<BlockPos, Integer> SHREDDER_NEXT = ServerState.track(new HashMap<>());
	private static final Map<BlockPos, Integer> SERVER_LOG_NEXT = ServerState.track(new HashMap<>());
	private static final Map<BlockPos, Integer> CLOCK_TAPS = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> CLOCK_DRAIN_NEXT = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> MIRROR_TAPS = ServerState.track(new HashMap<>());
	private static final Map<BlockPos, Integer> CONSOLE_PINGS = ServerState.track(new HashMap<>());
	private static final Map<BlockPos, Integer> WHITEBOARD_READS = ServerState.track(new HashMap<>());

	enum OfficePart implements StringRepresentable {
		SINGLE("single"),
		LEFT("left"),
		MID("mid"),
		RIGHT("right");

		private final String id;

		OfficePart(String id) {
			this.id = id;
		}

		@Override
		public String getSerializedName() {
			return id;
		}
	}

	enum RoomSignKind implements StringRepresentable {
		MEETING("meeting"),
		RESTROOM("restroom"),
		BREAKROOM("breakroom"),
		ARCHIVE("archive"),
		OFFICE("office"),
		SERVER("server"),
		JANITOR("janitor");

		private final String id;

		RoomSignKind(String id) {
			this.id = id;
		}

		@Override
		public String getSerializedName() {
			return id;
		}
	}

	static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	static final EnumProperty<OfficePart> PART = EnumProperty.create("part", OfficePart.class);
	static final EnumProperty<OfficePart> SHAPE = EnumProperty.create("shape", OfficePart.class);
	static final IntegerProperty STYLE = IntegerProperty.create("style", 0, 3);
	static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	static final BooleanProperty UPPER = BooleanProperty.create("upper");
	static final BooleanProperty WET = BooleanProperty.create("wet");
	static final BooleanProperty RUNNING = BooleanProperty.create("running");
	static final BooleanProperty LOCKED = BooleanProperty.create("locked");
	static final EnumProperty<RoomSignKind> SIGN_KIND = EnumProperty.create("kind", RoomSignKind.class);
	static final BooleanProperty LIT = BlockStateProperties.LIT;

	private Level4OfficeBlocks() {
	}

	private static Map<Direction, VoxelShape> tableShapes() {
		Map<Direction, VoxelShape> map = new EnumMap<>(Direction.class);
		VoxelShape top = Block.box(0, 14.5, 0.5, 16, 16, 15.5);
		VoxelShape underNs = Block.box(1.5, 0, 2.5, 14.5, 14.5, 13.5);
		VoxelShape topEw = Block.box(0.5, 14.5, 0, 15.5, 16, 16);
		VoxelShape underEw = Block.box(2.5, 0, 1.5, 13.5, 14.5, 14.5);
		VoxelShape ns = Shapes.or(top, underNs);
		VoxelShape ew = Shapes.or(topEw, underEw);
		map.put(Direction.NORTH, ns);
		map.put(Direction.SOUTH, ns);
		map.put(Direction.EAST, ew);
		map.put(Direction.WEST, ew);
		return map;
	}

	static final class WhiteboardBlock extends Level4FacingBlock {
		WhiteboardBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(0, 1, 14.5, 16, 15, 16));
			registerDefaultState(defaultBlockState().setValue(PART, OfficePart.SINGLE).setValue(STYLE, 1));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(PART, OfficePart.SINGLE).setValue(STYLE, 0);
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
				if (style == 3) {
					int now = sl.getServer().getTickCount();
					if (now >= WHITEBOARD_DRAIN_NEXT.getOrDefault(sp.getUUID(), 0)) {
						WHITEBOARD_DRAIN_NEXT.put(sp.getUUID(), now + WHITEBOARD_DRAIN_COOLDOWN);
						PlayerRpg.drainSanity(sp, 2.0F);
					}
					sl.playSound(null, pos, Level4Sounds.WINDOW_KNOCK, SoundSource.BLOCKS, 0.45F, 0.75F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.whiteboard_warning"));
				} else if (style == 1 || style == 2) {
					sl.playSound(null, pos, SoundEvents.CALCITE_PLACE, SoundSource.BLOCKS, 0.5F, 1.2F);
					if (Level4.is(sl) && Math.floorMod(pos.getX() * 31 + pos.getZ(), 3) == 0) {
						long seed = Level4ChunkGenerator.planSeed(sl.getChunkSource().randomState());
						int[] omega = Level4Events.nearestOmega(seed, sp.getBlockX(), sp.getBlockZ());
						if (omega != null) {
							int dx = omega[0] - sp.getBlockX(), dz = omega[1] - sp.getBlockZ();
							int dist = (int) Math.round(Math.hypot(dx, dz));
							sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.whiteboard_omega",
									Level4Events.compass(dx, dz), dist));
							return InteractionResult.SUCCESS;
						}
					}
					String key = style == 1
							? "message.noclip_backrooms.level4.office.whiteboard_kpi"
							: "message.noclip_backrooms.level4.office.whiteboard_notes";
					sp.sendOverlayMessage(Component.translatable(key));
				} else {
					int reads = WHITEBOARD_READS.merge(pos.immutable(), 1, Integer::sum);
					sl.playSound(null, pos, SoundEvents.CALCITE_PLACE, SoundSource.BLOCKS, 0.4F, 1.35F);
					sp.sendOverlayMessage(Component.translatable(reads % 2 == 0
							? "message.noclip_backrooms.level4.office.whiteboard_ghost"
							: "message.noclip_backrooms.level4.office.whiteboard_blank"));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class DeskTableBlock extends Level4FacingBlock {
		DeskTableBlock(Properties properties) {
			super(properties, tableShapes());
			registerDefaultState(defaultBlockState().setValue(SHAPE, OfficePart.SINGLE));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(SHAPE, OfficePart.SINGLE);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(SHAPE);
		}
	}

	static final class ProjectorScreenBlock extends Level4FacingBlock {
		ProjectorScreenBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(0, 1, 14, 16, 16, 16));
			registerDefaultState(defaultBlockState().setValue(PART, OfficePart.SINGLE));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(PART, OfficePart.SINGLE);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(PART);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, 0.9F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.projector_blank"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class BlindsBlock extends Block {
		private static final Map<Direction, VoxelShape> CLOSED_SHAPES = Level4FacingBlock.northBox(0, 0, 14.5, 16, 16, 16);
		private static final Map<Direction, VoxelShape> OPEN_SHAPES = Level4FacingBlock.northBox(0, 10, 14.5, 16, 16, 16);

		BlindsBlock(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return (state.getValue(OPEN) ? OPEN_SHAPES : CLOSED_SHAPES).get(state.getValue(FACING));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(OPEN, false);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(FACING, OPEN);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				boolean nowOpen = !state.getValue(OPEN);
				level.setBlock(pos, state.setValue(OPEN, nowOpen), 3);
				level.playSound(null, pos,
						nowOpen ? SoundEvents.BAMBOO_WOOD_TRAPDOOR_OPEN : SoundEvents.BAMBOO_WOOD_TRAPDOOR_CLOSE,
						SoundSource.BLOCKS, 0.7F, 1.15F);
				sp.sendOverlayMessage(Component.translatable(nowOpen
						? "message.noclip_backrooms.level4.office.blinds_open"
						: "message.noclip_backrooms.level4.office.blinds_closed"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class RoomSignBlock extends Level4FacingBlock {
		RoomSignBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(2, 5, 15, 14, 11, 16));
			registerDefaultState(defaultBlockState().setValue(SIGN_KIND, RoomSignKind.MEETING));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(SIGN_KIND, RoomSignKind.MEETING);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(SIGN_KIND);
		}
	}

	static final class CubiclePanelBlock extends Block {
		static final BooleanProperty NORTH = BlockStateProperties.NORTH;
		static final BooleanProperty EAST = BlockStateProperties.EAST;
		static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
		static final BooleanProperty WEST = BlockStateProperties.WEST;
		private static final VoxelShape[] SHAPES = buildShapes();

		CubiclePanelBlock(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any()
					.setValue(NORTH, false)
					.setValue(EAST, false)
					.setValue(SOUTH, false)
					.setValue(WEST, false)
					.setValue(UPPER, false));
		}

		private static VoxelShape[] buildShapes() {
			VoxelShape[] arr = new VoxelShape[16];
			VoxelShape post = Block.box(6, 0, 6, 10, 16, 10);
			VoxelShape nArm = Block.box(6.5, 0, 0, 9.5, 16, 6);
			VoxelShape eArm = Block.box(10, 0, 6.5, 16, 16, 9.5);
			VoxelShape sArm = Block.box(6.5, 0, 10, 9.5, 16, 16);
			VoxelShape wArm = Block.box(0, 0, 6.5, 6, 16, 9.5);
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
			boolean upper = level.getBlockState(pos.below()).is(this);
			return defaultBlockState()
					.setValue(NORTH, level.getBlockState(pos.north()).is(this))
					.setValue(EAST, level.getBlockState(pos.east()).is(this))
					.setValue(SOUTH, level.getBlockState(pos.south()).is(this))
					.setValue(WEST, level.getBlockState(pos.west()).is(this))
					.setValue(UPPER, upper);
		}

		@Override
		protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
				Direction dir, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
			if (dir.getAxis().isVertical()) return state;
			boolean connected = neighborState.is(this);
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
			builder.add(NORTH, EAST, SOUTH, WEST, UPPER);
		}
	}

	static final class WallClockBlock extends Level4FacingBlock {
		WallClockBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(3, 3, 14.5, 13, 13, 16));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				int taps = CLOCK_TAPS.merge(pos.immutable(), 1, Integer::sum);
				boolean lowSanity = PlayerRpg.get(sp).sanity() < 75.0F;
				if (taps % 2 == 0 || lowSanity) {
					int now = sl.getServer().getTickCount();
					if (now >= CLOCK_DRAIN_NEXT.getOrDefault(sp.getUUID(), 0)) {
						CLOCK_DRAIN_NEXT.put(sp.getUUID(), now + CLOCK_DRAIN_COOLDOWN);
						PlayerRpg.drainSanity(sp, 1.0F);
					}
					sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.35F, 0.55F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.clock_1700_tick"));
				} else {
					sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.35F, 0.7F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.clock_1700"));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class TileFloorBlock extends Block {
		TileFloorBlock(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(WET, false));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(WET);
		}
	}

	static final class SinkVanityBlock extends Level4FacingBlock {
		SinkVanityBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(0, 0, 2, 16, 15, 16));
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
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				boolean nowRunning = !state.getValue(RUNNING);
				sl.setBlock(pos, state.setValue(RUNNING, nowRunning), 3);
				if (nowRunning) {
					sl.playSound(null, pos, Level4Sounds.WATER_FILL, SoundSource.BLOCKS, 0.75F, 1.05F);
					int now = sl.getServer().getTickCount();
					if (now >= SINK_RESTORE_NEXT.getOrDefault(sp.getUUID(), 0)) {
						SINK_RESTORE_NEXT.put(sp.getUUID(), now + SINK_RESTORE_COOLDOWN);
						PlayerRpg.restoreSanity(sp, 2.0F);
					}
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.sink_wash"));
				} else {
					sl.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.45F, 1.25F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.sink_off"));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class BathroomMirrorBlock extends Level4FacingBlock {
		BathroomMirrorBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(0, 1, 15, 16, 15, 16));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				int gazes = MIRROR_TAPS.merge(sp.getUUID(), 1, Integer::sum);
				if (gazes % 2 == 0) {
					level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.2F, 0.5F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.mirror_gaze_2"));
				} else {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.mirror_gaze"));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class ToiletBlock extends Level4FacingBlock {
		ToiletBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(3, 0, 2, 13, 14, 16));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				int now = sl.getServer().getTickCount();
				if (now < TOILET_FLUSH_NEXT.getOrDefault(pos, 0)) {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.toilet_refill"));
					return InteractionResult.SUCCESS;
				}
				TOILET_FLUSH_NEXT.put(pos.immutable(), now + TOILET_FLUSH_COOLDOWN);
				sl.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.65F, 0.85F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.toilet_flush"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class StallDividerBlock extends Block {
		private static final VoxelShape X_LOWER = Block.box(0, 3, 7, 16, 16, 9);
		private static final VoxelShape X_UPPER = Block.box(0, 0, 7, 16, 11, 9);
		private static final VoxelShape Z_LOWER = Block.box(7, 3, 0, 9, 16, 16);
		private static final VoxelShape Z_UPPER = Block.box(7, 0, 0, 9, 11, 16);
		static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

		StallDividerBlock(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(UPPER, false));
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			boolean x = state.getValue(AXIS) == Direction.Axis.X;
			boolean upper = state.getValue(UPPER);
			return x ? (upper ? X_UPPER : X_LOWER) : (upper ? Z_UPPER : Z_LOWER);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			boolean upper = context.getLevel().getBlockState(context.getClickedPos().below()).is(this);
			Direction.Axis axis = context.getHorizontalDirection().getAxis() == Direction.Axis.X
					? Direction.Axis.Z
					: Direction.Axis.X;
			return defaultBlockState().setValue(AXIS, axis).setValue(UPPER, upper);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(AXIS, UPPER);
		}
	}

	static final class StallDoorBlock extends Block {
		private static final Map<Direction, VoxelShape> CLOSED_LOWER = Level4FacingBlock.northBox(0, 3, 7, 16, 16, 9);
		private static final Map<Direction, VoxelShape> CLOSED_UPPER = Level4FacingBlock.northBox(0, 0, 7, 16, 11, 9);
		private static final Map<Direction, VoxelShape> OPEN_LOWER = Level4FacingBlock.northBox(1, 3, 8, 3, 16, 16);
		private static final Map<Direction, VoxelShape> OPEN_UPPER = Level4FacingBlock.northBox(1, 0, 8, 3, 11, 16);

		StallDoorBlock(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any()
					.setValue(FACING, Direction.NORTH)
					.setValue(OPEN, false)
					.setValue(LOCKED, false)
					.setValue(UPPER, false));
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			boolean open = state.getValue(OPEN);
			boolean upper = state.getValue(UPPER);
			Map<Direction, VoxelShape> map = open ? (upper ? OPEN_UPPER : OPEN_LOWER) : (upper ? CLOSED_UPPER : CLOSED_LOWER);
			return map.get(state.getValue(FACING));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			boolean upper = context.getLevel().getBlockState(context.getClickedPos().below()).is(this);
			return defaultBlockState()
					.setValue(FACING, context.getHorizontalDirection().getOpposite())
					.setValue(OPEN, false)
					.setValue(LOCKED, false)
					.setValue(UPPER, upper);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(FACING, OPEN, LOCKED, UPPER);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				if (state.getValue(LOCKED)) {
					level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 0.75F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.stall_locked"));
					return InteractionResult.SUCCESS;
				}
				boolean nowOpen = !state.getValue(OPEN);
				level.setBlock(pos, state.setValue(OPEN, nowOpen), 3);
				BlockPos partner = state.getValue(UPPER) ? pos.below() : pos.above();
				BlockState partnerState = level.getBlockState(partner);
				if (partnerState.is(this)) {
					level.setBlock(partner, partnerState.setValue(OPEN, nowOpen), 3);
				}
				level.playSound(null, pos,
						nowOpen ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
						SoundSource.BLOCKS, 0.65F, 1.1F);
			}
			return InteractionResult.SUCCESS;
		}
	}

	/** Shared base for horizontal facing blocks with a single/left/mid/right modular shape. */
	static class FacingShapeBlock extends Level4FacingBlock {
		FacingShapeBlock(Properties properties, Map<Direction, VoxelShape> shapes) {
			super(properties, shapes);
			registerDefaultState(defaultBlockState().setValue(SHAPE, OfficePart.SINGLE));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(SHAPE, OfficePart.SINGLE);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(SHAPE);
		}
	}

	static final class KitchenSinkBlock extends Level4FacingBlock {
		KitchenSinkBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(0, 0, 1, 16, 16, 16));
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
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				boolean nowRunning = !state.getValue(RUNNING);
				level.setBlock(pos, state.setValue(RUNNING, nowRunning), 3);
				if (nowRunning) {
					level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.45F, 1.25F);
					int now = sl.getServer().getTickCount();
					if (now >= SINK_RESTORE_NEXT.getOrDefault(sp.getUUID(), 0)) {
						SINK_RESTORE_NEXT.put(sp.getUUID(), now + SINK_RESTORE_COOLDOWN);
						PlayerRpg.restoreSanity(sp, 1.0F);
					}
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.kitchen_sink_on"));
				} else {
					level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4F, 1.15F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.kitchen_sink_off"));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class CoffeeMakerBlock extends Level4FacingBlock {
		CoffeeMakerBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(3, 0, 4, 13, 11, 13));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				int now = sl.getServer().getTickCount();
				if (now >= COFFEE_BREW_NEXT.getOrDefault(sp.getUUID(), 0)) {
					COFFEE_BREW_NEXT.put(sp.getUUID(), now + COFFEE_BREW_COOLDOWN);
					PlayerRpg.restoreSanity(sp, 1.0F);
					sl.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.55F, 1.15F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.coffee_brew"));
				} else {
					sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.45F, 0.85F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.coffee_empty"));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class FridgeBlock extends Level4FacingBlock {
		FridgeBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(1, 0, 1, 15, 16, 15));
			registerDefaultState(defaultBlockState().setValue(UPPER, false).setValue(OPEN, false));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			boolean upper = context.getLevel().getBlockState(context.getClickedPos().below()).is(this);
			return super.getStateForPlacement(context).setValue(UPPER, upper).setValue(OPEN, false);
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
				level.setBlock(pos, state.setValue(OPEN, nowOpen), 3);
				BlockPos partner = state.getValue(UPPER) ? pos.below() : pos.above();
				BlockState partnerState = level.getBlockState(partner);
				if (partnerState.is(this)) {
					level.setBlock(partner, partnerState.setValue(OPEN, nowOpen), 3);
				}
				level.playSound(null, pos,
						nowOpen ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
						SoundSource.BLOCKS, 0.65F, 0.95F);
				sp.sendOverlayMessage(Component.translatable(nowOpen
						? "message.noclip_backrooms.level4.office.fridge_open"
						: "message.noclip_backrooms.level4.office.fridge_closed"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class DirectoryBoardBlock extends Level4FacingBlock {
		DirectoryBoardBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(1, 2, 14, 15, 15, 16));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.45F, 1.05F);
				if (Level4.is(sl)) {
					long seed = Level4ChunkGenerator.planSeed(sl.getChunkSource().randomState());
					int rx = Math.floorDiv(pos.getX(), Level4Plan.SIZE);
					int rz = Math.floorDiv(pos.getZ(), Level4Plan.SIZE);
					int rooms = Level4OfficeRooms.countOfficeRooms(Level4Plan.of(seed, rx, rz));
					int[] omega = Level4Events.nearestOmega(seed, sp.getBlockX(), sp.getBlockZ());
					if (omega != null) {
						int dx = omega[0] - sp.getBlockX(), dz = omega[1] - sp.getBlockZ();
						int dist = (int) Math.round(Math.hypot(dx, dz));
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.directory_live",
								rooms, Level4Events.compass(dx, dz), dist));
						return InteractionResult.SUCCESS;
					}
				}
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.directory_read"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class CompanyLogoBlock extends Level4FacingBlock {
		CompanyLogoBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(0, 3, 14.5, 16, 13, 16));
			registerDefaultState(defaultBlockState().setValue(PART, OfficePart.SINGLE));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(PART, OfficePart.SINGLE);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(PART);
		}
	}

	static final class FilingCabinetBlock extends Level4FacingBlock {
		FilingCabinetBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(1, 0, 2, 15, 16, 15));
			registerDefaultState(defaultBlockState().setValue(UPPER, false).setValue(OPEN, false));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			boolean upper = context.getLevel().getBlockState(context.getClickedPos().below()).is(this);
			return super.getStateForPlacement(context).setValue(UPPER, upper).setValue(OPEN, false);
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
				level.setBlock(pos, state.setValue(OPEN, nowOpen), 3);
				level.playSound(null, pos,
						nowOpen ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE,
						SoundSource.BLOCKS, 0.65F, 1.0F);
				sp.sendOverlayMessage(Component.translatable(nowOpen
						? "message.noclip_backrooms.level4.office.cabinet_open"
						: "message.noclip_backrooms.level4.office.cabinet_closed"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class ArchiveShelfBlock extends Level4FacingBlock {
		ArchiveShelfBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(0, 0, 2, 16, 16, 16));
			registerDefaultState(defaultBlockState().setValue(UPPER, false).setValue(STYLE, 0));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			boolean upper = context.getLevel().getBlockState(context.getClickedPos().below()).is(this);
			return super.getStateForPlacement(context).setValue(UPPER, upper).setValue(STYLE, 0);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(UPPER, STYLE);
		}
	}

	static final class PaperShredderBlock extends Level4FacingBlock {
		PaperShredderBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(3, 0, 3, 13, 13, 13));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				int now = sl.getServer().getTickCount();
				if (now >= SHREDDER_NEXT.getOrDefault(pos, 0)) {
					SHREDDER_NEXT.put(pos.immutable(), now + SHREDDER_COOLDOWN);
					sl.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.4F, 1.45F);
				} else {
					sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.45F, 1.0F);
				}
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.shredder_use"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class DiplomaFrameBlock extends Level4FacingBlock {
		DiplomaFrameBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(2, 3, 14.5, 14, 14, 16));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4F, 1.1F);
				String key = switch (Level4OfficeRooms.diplomaVariant(pos.getX(), pos.getZ())) {
					case 1 -> "message.noclip_backrooms.level4.office.diploma_read_safety";
					case 2 -> "message.noclip_backrooms.level4.office.diploma_read_eom";
					default -> "message.noclip_backrooms.level4.office.diploma_read";
				};
				sp.sendOverlayMessage(Component.translatable(key));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class DeskLampBlock extends Level4FacingBlock {
		DeskLampBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(4, 0, 4, 12, 14, 12));
			registerDefaultState(defaultBlockState().setValue(LIT, false));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(LIT, false);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(LIT);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				boolean nowLit = !state.getValue(LIT);
				level.setBlock(pos, state.setValue(LIT, nowLit), 3);
				level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, nowLit ? 1.2F : 0.9F);
				sp.sendOverlayMessage(Component.translatable(nowLit
						? "message.noclip_backrooms.level4.office.lamp_on"
						: "message.noclip_backrooms.level4.office.lamp_off"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class ServerRackBlock extends Level4FacingBlock {
		ServerRackBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(1, 0, 1, 15, 16, 15));
			registerDefaultState(defaultBlockState().setValue(UPPER, false).setValue(STYLE, 0));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			boolean upper = context.getLevel().getBlockState(context.getClickedPos().below()).is(this);
			return super.getStateForPlacement(context).setValue(UPPER, upper).setValue(STYLE, 0);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(UPPER, STYLE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				int style = state.getValue(STYLE);
				int now = sl.getServer().getTickCount();
				if (style != 2 && now >= SERVER_LOG_NEXT.getOrDefault(pos, 0)) {
					SERVER_LOG_NEXT.put(pos.immutable(), now + SERVER_LOG_COOLDOWN);
					sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.55F, style == 0 ? 1.3F : 0.75F);
				} else {
					sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.45F, style == 2 ? 0.6F : 1.0F);
				}
				String key = style == 0
						? "message.noclip_backrooms.level4.office.server_ok"
						: (style == 1
								? "message.noclip_backrooms.level4.office.server_warn"
								: "message.noclip_backrooms.level4.office.server_dead");
				sp.sendOverlayMessage(Component.translatable(key));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class UpsUnitBlock extends Level4FacingBlock {
		UpsUnitBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(2, 0, 2, 14, 15, 14));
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
				level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.45F, 0.9F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.ups_status"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class PatchConsoleBlock extends Level4FacingBlock {
		PatchConsoleBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(1, 0, 1, 15, 16, 15));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				int pings = CONSOLE_PINGS.merge(pos.immutable(), 1, Integer::sum);
				sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, 1.35F);
				if (pings % 2 == 0 && Level4.is(sl)) {
					long seed = Level4ChunkGenerator.planSeed(sl.getChunkSource().randomState());
					int[] omega = Level4Events.nearestOmega(seed, sp.getBlockX(), sp.getBlockZ());
					if (omega != null) {
						int dx = omega[0] - sp.getBlockX(), dz = omega[1] - sp.getBlockZ();
						int dist = (int) Math.round(Math.hypot(dx, dz));
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.console_trace",
								Level4Events.compass(dx, dz), dist));
						return InteractionResult.SUCCESS;
					}
				}
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.console_ping"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class MopSinkBlock extends Level4FacingBlock {
		MopSinkBlock(Properties properties) {
			super(properties, Level4FacingBlock.northBox(1, 0, 1, 15, 16, 15));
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
				if (nowRunning) {
					level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.45F, 1.15F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.mop_sink_on"));
				} else {
					level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4F, 1.1F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.mop_sink_off"));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}
}
