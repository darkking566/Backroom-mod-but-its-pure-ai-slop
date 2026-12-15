package dev.noclip.backrooms.level2;

import dev.noclip.backrooms.core.ServerState;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Interactive block implementations and shared blockstate properties for Level 2 Phase 1 utility rooms.
 * All directional shapes follow Level 2's north-base convention: facing=north backs onto z=16 facing -Z.
 */
final class Level2UtilityBlocks {
	private static final Map<UUID, Long> CONSOLE_COOLDOWN = ServerState.track(new HashMap<>());
	private static final Map<BlockPos, Long> VALVE_COOLDOWN = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> PUNCH_COOLDOWN = ServerState.track(new HashMap<>());
	static final Map<UUID, BlockPos> LAST_CLOSED_LOCKER = ServerState.track(new HashMap<>());

	enum UtilityPart implements StringRepresentable {
		SINGLE("single"),
		LEFT("left"),
		MID("mid"),
		RIGHT("right");

		private final String id;

		UtilityPart(String id) {
			this.id = id;
		}

		@Override
		public String getSerializedName() {
			return id;
		}
	}

	enum UtilitySignKind implements StringRepresentable {
		PUMP("pump"),
		VALVE("valve"),
		WTP("wtp"),
		SHOP("shop"),
		CREW("crew"),
		STEAM("steam"),
		STOR("stor"),
		ELEC("elec"),
		CORN("corn");

		private final String id;

		UtilitySignKind(String id) {
			this.id = id;
		}

		@Override
		public String getSerializedName() {
			return id;
		}
	}

	static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	static final IntegerProperty STYLE = IntegerProperty.create("style", 0, 2);
	static final EnumProperty<UtilityPart> PART = EnumProperty.create("part", UtilityPart.class);
	static final EnumProperty<UtilitySignKind> SIGN_KIND = EnumProperty.create("kind", UtilitySignKind.class);
	static final IntegerProperty CODE = IntegerProperty.create("code", 0, 2);
	static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	static final BooleanProperty EXPOSED = BooleanProperty.create("exposed");
	static final BooleanProperty RUNNING = BooleanProperty.create("running");

	private Level2UtilityBlocks() {
	}

	/** Converts a north-base box (facing NORTH, backed against z=16) into all four horizontal directions. */
	private static Map<Direction, VoxelShape> northBaseShapes(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
		Map<Direction, VoxelShape> map = new EnumMap<>(Direction.class);
		map.put(Direction.NORTH, Block.box(minX, minY, minZ, maxX, maxY, maxZ));
		map.put(Direction.SOUTH, Block.box(16 - maxX, minY, 16 - maxZ, 16 - minX, maxY, 16 - minZ));
		map.put(Direction.EAST, Block.box(16 - maxZ, minY, minX, 16 - minZ, maxY, maxX));
		map.put(Direction.WEST, Block.box(minZ, minY, 16 - maxX, maxZ, maxY, 16 - minX));
		return map;
	}

	private static abstract class FacingUtilityBlock extends Block {
		private final Map<Direction, VoxelShape> shapes;
		private final boolean wallMounted;

		FacingUtilityBlock(Properties properties, Map<Direction, VoxelShape> shapes, boolean wallMounted) {
			super(properties);
			this.shapes = shapes;
			this.wallMounted = wallMounted;
			registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return shapes.get(state.getValue(FACING));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			Direction clicked = context.getClickedFace();
			Direction facing = wallMounted && clicked.getAxis().isHorizontal()
					? clicked
					: context.getHorizontalDirection().getOpposite();
			return defaultBlockState().setValue(FACING, facing);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(FACING);
		}
	}

	private static void sendTelemetry(ServerLevel level, BlockPos pos, ServerPlayer player, int style) {
		long tick = level.getGameTime();
		Long last = CONSOLE_COOLDOWN.get(player.getUUID());
		if (last != null && tick - last < 12) return;
		CONSOLE_COOLDOWN.put(player.getUUID(), tick);

		if (style == 2) {
			level.playSound(null, pos, Level2Sounds.TERMINAL, SoundSource.BLOCKS, 0.55F, 0.72F);
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.telemetry_dead"));
			return;
		}
		if (!Level2.is(level)) {
			level.playSound(null, pos, Level2Sounds.TERMINAL, SoundSource.BLOCKS, 0.55F, 1.0F);
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.telemetry_offline"));
			return;
		}
		Level2UtilityEvents.tryGaugeNeedleJump(level, pos, player, style);
	}

	static final class UtilityRoomSignBlock extends FacingUtilityBlock {
		UtilityRoomSignBlock(Properties properties) {
			super(properties, northBaseShapes(1.5, 5, 14.8, 14.5, 11.5, 16), true);
			registerDefaultState(defaultBlockState().setValue(SIGN_KIND, UtilitySignKind.PUMP).setValue(CODE, 0));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(SIGN_KIND, UtilitySignKind.PUMP).setValue(CODE, 0);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(SIGN_KIND, CODE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				level.playSound(null, pos, Level2Sounds.METAL_LATCH, SoundSource.BLOCKS, 0.32F, 1.25F);
				String code = switch (state.getValue(SIGN_KIND)) {
					case PUMP -> "PUMP-0" + (state.getValue(CODE) + 1);
					case VALVE -> "VALVE-" + (char) ('A' + state.getValue(CODE));
					case WTP -> "WTP-0" + (state.getValue(CODE) + 1);
					case SHOP -> "SHOP-0" + (state.getValue(CODE) + 1);
					case CREW -> "CREW-0" + (state.getValue(CODE) + 1);
					case STEAM -> "STEAM-0" + (state.getValue(CODE) + 1);
					case STOR -> "STOR-0" + (state.getValue(CODE) + 1);
					case ELEC -> "ELEC-0" + (state.getValue(CODE) + 1);
					case CORN -> "CORN-0" + (state.getValue(CODE) + 1);
				};
				String key = switch (state.getValue(SIGN_KIND)) {
					case PUMP -> "message.noclip_backrooms.level2.utility.sign_pump";
					case VALVE -> "message.noclip_backrooms.level2.utility.sign_valve";
					case WTP -> "message.noclip_backrooms.level2.utility.sign_wtp";
					case SHOP -> "message.noclip_backrooms.level2.utility.sign_shop";
					case CREW -> "message.noclip_backrooms.level2.utility.sign_crew";
					case STEAM -> "message.noclip_backrooms.level2.utility.sign_steam";
					case STOR -> "message.noclip_backrooms.level2.utility.sign_stor";
					case ELEC -> "message.noclip_backrooms.level2.utility.sign_elec";
					case CORN -> "message.noclip_backrooms.level2.utility.sign_corn";
				};
				sp.sendOverlayMessage(Component.translatable(key, code));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class BoosterPumpBodyBlock extends FacingUtilityBlock {
		BoosterPumpBodyBlock(Properties properties) {
			super(properties, northBaseShapes(1.5, 0, 1, 14.5, 14, 15), false);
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
				level.playSound(null, pos, style == 2 ? Level2Sounds.METAL_LATCH : Level2Sounds.MACHINE,
						SoundSource.BLOCKS, 0.45F, style == 2 ? 0.85F : 0.95F);
				String key = switch (style) {
					case 1 -> "message.noclip_backrooms.level2.utility.pump_overhaul";
					case 2 -> "message.noclip_backrooms.level2.utility.pump_drained";
					default -> "message.noclip_backrooms.level2.utility.pump_running";
				};
				sp.sendOverlayMessage(Component.translatable(key));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class PumpMotorHousingBlock extends FacingUtilityBlock {
		PumpMotorHousingBlock(Properties properties) {
			super(properties, northBaseShapes(2, 0, 1, 14, 13, 15), false);
			registerDefaultState(defaultBlockState().setValue(EXPOSED, false));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(EXPOSED, false);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(EXPOSED);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				boolean exposed = state.getValue(EXPOSED);
				level.playSound(null, pos, exposed ? Level2Sounds.SCRAP_RUMMAGE : Level2Sounds.HUM,
						SoundSource.BLOCKS, 0.4F, exposed ? 1.0F : 0.88F);
				sp.sendOverlayMessage(Component.translatable(exposed
						? "message.noclip_backrooms.level2.utility.motor_exposed"
						: "message.noclip_backrooms.level2.utility.motor_sealed"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class PumpStarterCabinetBlock extends FacingUtilityBlock {
		PumpStarterCabinetBlock(Properties properties) {
			super(properties, northBaseShapes(1, 0, 4, 15, 16, 16), false);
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
				level.playSound(null, pos, style == 2 ? Level2Sounds.CIRCUIT_DOWN : Level2Sounds.TERMINAL,
						SoundSource.BLOCKS, 0.45F, 1.0F);
				String key = switch (style) {
					case 1 -> "message.noclip_backrooms.level2.utility.starter_standby";
					case 2 -> "message.noclip_backrooms.level2.utility.starter_tripped";
					default -> "message.noclip_backrooms.level2.utility.starter_nominal";
				};
				sp.sendOverlayMessage(Component.translatable(key));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class PipeSchematicBoardBlock extends FacingUtilityBlock {
		PipeSchematicBoardBlock(Properties properties) {
			super(properties, northBaseShapes(0, 0, 13.5, 16, 16, 16), true);
			registerDefaultState(defaultBlockState().setValue(PART, UtilityPart.SINGLE).setValue(STYLE, 0));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(PART, UtilityPart.SINGLE).setValue(STYLE, 0);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(PART, STYLE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
				sendTelemetry(sl, pos, sp, state.getValue(STYLE));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class ValveControlConsoleBlock extends FacingUtilityBlock {
		ValveControlConsoleBlock(Properties properties) {
			super(properties, northBaseShapes(0, 0, 2, 16, 14.5, 16), false);
			registerDefaultState(defaultBlockState().setValue(PART, UtilityPart.SINGLE).setValue(STYLE, 0));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(PART, UtilityPart.SINGLE).setValue(STYLE, 0);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(PART, STYLE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
				sendTelemetry(sl, pos, sp, state.getValue(STYLE));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class HandwheelManifoldBlock extends FacingUtilityBlock {
		HandwheelManifoldBlock(Properties properties) {
			super(properties, northBaseShapes(1, 0, 5, 15, 16, 16), false);
			registerDefaultState(defaultBlockState().setValue(OPEN, false).setValue(STYLE, 0));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(OPEN, false).setValue(STYLE, 0);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(OPEN, STYLE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
				long tick = sl.getGameTime();
				Long last = VALVE_COOLDOWN.get(pos);
				if (last != null && tick - last < 8) return InteractionResult.SUCCESS;
				VALVE_COOLDOWN.put(pos.immutable(), tick);
				Level2UtilityEvents.recordValveTurn(sp, pos, tick);

				boolean nowOpen = !state.getValue(OPEN);
				sl.setBlock(pos, state.setValue(OPEN, nowOpen), 3);
				sl.playSound(null, pos, Level2Sounds.VALVE_TURN, SoundSource.BLOCKS, 0.7F, nowOpen ? 1.05F : 0.82F);
				sl.playSound(null, pos, Level2Sounds.STEAM, SoundSource.BLOCKS, 0.3F, nowOpen ? 1.15F : 0.8F);
				Direction facing = state.getValue(FACING);
				sl.sendParticles(ParticleTypes.CLOUD,
						pos.getX() + 0.5 + facing.getStepX() * 0.32,
						pos.getY() + 0.75,
						pos.getZ() + 0.5 + facing.getStepZ() * 0.32,
						6, 0.14, 0.14, 0.14, 0.02);
				sp.sendOverlayMessage(Component.translatable(nowOpen
						? "message.noclip_backrooms.level2.utility.valve_open"
						: "message.noclip_backrooms.level2.utility.valve_closed"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class LockoutValveTagBlock extends FacingUtilityBlock {
		LockoutValveTagBlock(Properties properties) {
			super(properties, northBaseShapes(2, 1, 7, 14, 15, 16), true);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				level.playSound(null, pos, Level2Sounds.LOCKED, SoundSource.BLOCKS, 0.5F, 0.95F);
				level.playSound(null, pos, Level2Sounds.METAL_LATCH, SoundSource.BLOCKS, 0.45F, 1.05F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.loto_locked"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class FiltrationTankLowerBlock extends FacingUtilityBlock {
		FiltrationTankLowerBlock(Properties properties) {
			super(properties, northBaseShapes(2, 0, 2, 14, 16, 14), false);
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
				level.playSound(null, pos, Level2Sounds.DRIP, SoundSource.BLOCKS, 0.4F, 0.95F);
				sp.sendOverlayMessage(Component.translatable(style == 2
						? "message.noclip_backrooms.level2.utility.tank_scaled"
						: "message.noclip_backrooms.level2.utility.tank_resin"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class FiltrationTankUpperBlock extends FacingUtilityBlock {
		FiltrationTankUpperBlock(Properties properties) {
			super(properties, northBaseShapes(2, 0, 2, 14, 14, 14), false);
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
				level.playSound(null, pos, Level2Sounds.DRIP, SoundSource.BLOCKS, 0.4F, 1.05F);
				sp.sendOverlayMessage(Component.translatable(style == 2
						? "message.noclip_backrooms.level2.utility.tank_scaled"
						: "message.noclip_backrooms.level2.utility.tank_head"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class ChemicalDosingDrumBlock extends FacingUtilityBlock {
		ChemicalDosingDrumBlock(Properties properties) {
			super(properties, northBaseShapes(2.5, 0, 2.5, 13.5, 15, 13.5), false);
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
				level.playSound(null, pos, Level2Sounds.DRUM_FILL, SoundSource.BLOCKS, 0.35F, 1.0F);
				sp.sendOverlayMessage(Component.translatable(style == 2
						? "message.noclip_backrooms.level2.utility.drum_empty"
						: "message.noclip_backrooms.level2.utility.drum_reagent"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class SamplingSinkBlock extends FacingUtilityBlock {
		SamplingSinkBlock(Properties properties) {
			super(properties, northBaseShapes(1, 0, 3, 15, 15, 16), false);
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
			if (!level.isClientSide() && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
				boolean nowRunning = !state.getValue(RUNNING);
				sl.setBlock(pos, state.setValue(RUNNING, nowRunning), 3);
				sl.playSound(null, pos, Level2Sounds.VALVE_TURN, SoundSource.BLOCKS, 0.5F, nowRunning ? 1.15F : 0.85F);
				sl.playSound(null, pos, Level2Sounds.DRIP, SoundSource.BLOCKS, 0.45F, 1.0F);
				if (nowRunning) {
					sl.sendParticles(ParticleTypes.FALLING_WATER, pos.getX() + 0.5, pos.getY() + 0.72, pos.getZ() + 0.5,
							8, 0.1, 0.05, 0.1, 0.02);
				}
				sp.sendOverlayMessage(Component.translatable(nowRunning
						? "message.noclip_backrooms.level2.utility.sink_on"
						: "message.noclip_backrooms.level2.utility.sink_off"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class HeavyWorkbenchBlock extends FacingUtilityBlock {
		HeavyWorkbenchBlock(Properties properties) {
			super(properties, northBaseShapes(0.5, 0, 2, 15.5, 15, 16), false);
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
				int note = Math.floorMod(pos.getX() * 17 + pos.getZ() * 31, 4);
				level.playSound(null, pos, (note & 1) == 0 ? Level2Sounds.SCRAP_RUMMAGE : Level2Sounds.PAPER,
						SoundSource.BLOCKS, 0.45F, 0.95F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.workbench_note_" + note));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class PegboardToolRackBlock extends FacingUtilityBlock {
		PegboardToolRackBlock(Properties properties) {
			super(properties, northBaseShapes(0.5, 1, 14, 15.5, 15, 16), true);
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
				level.playSound(null, pos, Level2Sounds.METAL_LATCH, SoundSource.BLOCKS, 0.4F, 1.1F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.pegboard_inspect"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class PartsDrawerCabinetBlock extends FacingUtilityBlock {
		PartsDrawerCabinetBlock(Properties properties) {
			super(properties, northBaseShapes(1, 0, 3, 15, 15, 16), false);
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
				level.playSound(null, pos, Level2Sounds.SCRAP_RUMMAGE, SoundSource.BLOCKS, 0.42F, 0.9F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.parts_drawer_s" + style));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class GasCylinderRackBlock extends FacingUtilityBlock {
		GasCylinderRackBlock(Properties properties) {
			super(properties, northBaseShapes(2, 0, 4, 14, 16, 15), false);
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
				level.playSound(null, pos, style == 1 ? Level2Sounds.STEAM : Level2Sounds.METAL_LATCH,
						SoundSource.BLOCKS, style == 1 ? 0.22F : 0.45F, 1.0F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.gas_cylinder_s" + style));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class CrewLockerBlock extends FacingUtilityBlock {
		private final boolean upper;

		CrewLockerBlock(Properties properties, boolean upper) {
			super(properties, northBaseShapes(1, 0, 2, 15, 16, 16), false);
			this.upper = upper;
			registerDefaultState(defaultBlockState().setValue(OPEN, false).setValue(STYLE, 0));
		}

		boolean isUpper() {
			return upper;
		}

		private Block partnerBlock() {
			return upper ? Level2Blocks.CREW_LOCKER_LOWER : Level2Blocks.CREW_LOCKER_UPPER;
		}

		private BlockPos partnerPos(BlockPos pos) {
			return upper ? pos.below() : pos.above();
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(OPEN, false).setValue(STYLE, 0);
		}

		@Override
		public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
			if (!upper && !level.isClientSide()) {
				BlockPos above = pos.above();
				if (level.getBlockState(above).canBeReplaced()) {
					level.setBlock(above, Level2Blocks.CREW_LOCKER_UPPER.defaultBlockState()
							.setValue(FACING, state.getValue(FACING))
							.setValue(OPEN, state.getValue(OPEN))
							.setValue(STYLE, state.getValue(STYLE)), Block.UPDATE_ALL);
				}
			}
		}

		@Override
		protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
				Direction dir, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
			Direction expected = upper ? Direction.DOWN : Direction.UP;
			if (dir == expected && !neighborState.is(partnerBlock())) {
				return Blocks.AIR.defaultBlockState();
			}
			return super.updateShape(state, level, ticks, pos, dir, neighborPos, neighborState, random);
		}

		@Override
		public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
			if (!level.isClientSide()) {
				BlockPos other = partnerPos(pos);
				if (level.getBlockState(other).is(partnerBlock())) {
					level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
				}
			}
			return super.playerWillDestroy(level, pos, state, player);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(OPEN, STYLE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				boolean nowOpen = !state.getValue(OPEN);
				level.setBlock(pos, state.setValue(OPEN, nowOpen), Block.UPDATE_ALL);
				BlockPos otherPos = partnerPos(pos);
				BlockState other = level.getBlockState(otherPos);
				if (other.is(partnerBlock())) {
					level.setBlock(otherPos, other.setValue(OPEN, nowOpen), Block.UPDATE_ALL);
				}
				level.playSound(null, pos, Level2Sounds.METAL_LATCH, SoundSource.BLOCKS, 0.6F, nowOpen ? 1.08F : 0.88F);
				if (!nowOpen) {
					BlockPos basePos = (upper ? pos.below() : pos).immutable();
					LAST_CLOSED_LOCKER.put(sp.getUUID(), basePos);
					Level2UtilityEvents.recordLockerClosed(sp, basePos, level.getGameTime());
				}
				sp.sendOverlayMessage(Component.translatable(nowOpen
						? "message.noclip_backrooms.level2.utility.locker_open"
						: "message.noclip_backrooms.level2.utility.locker_closed"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class PunchClockWallBlock extends FacingUtilityBlock {
		PunchClockWallBlock(Properties properties) {
			super(properties, northBaseShapes(2, 2, 12, 14, 14, 16), true);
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
				long tick = level.getGameTime();
				Long last = PUNCH_COOLDOWN.get(sp.getUUID());
				if (last != null && tick - last < 15) return InteractionResult.SUCCESS;
				PUNCH_COOLDOWN.put(sp.getUUID(), tick);

				int style = state.getValue(STYLE);
				level.playSound(null, pos, Level2Sounds.METAL_LATCH, SoundSource.BLOCKS, 0.55F, style == 2 ? 0.72F : 1.18F);
				if (style != 2) {
					level.playSound(null, pos, Level2Sounds.PAPER, SoundSource.BLOCKS, 0.35F, 1.05F);
				}
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.punch_clock_s" + style));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class InspectionLogDeskBlock extends FacingUtilityBlock {
		InspectionLogDeskBlock(Properties properties) {
			super(properties, northBaseShapes(0.5, 0, 2, 15.5, 13.5, 16), false);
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
				int entry = Math.floorMod(pos.getX() * 29 + pos.getZ() * 13 + state.getValue(STYLE), 4);
				level.playSound(null, pos, Level2Sounds.PAPER, SoundSource.BLOCKS, 0.5F, 1.0F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.inspection_log_" + entry));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class CrewCoffeeTableBlock extends FacingUtilityBlock {
		CrewCoffeeTableBlock(Properties properties) {
			super(properties, northBaseShapes(2, 0, 2, 14, 12.5, 14), false);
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
				level.playSound(null, pos, Level2Sounds.METAL_LATCH, SoundSource.BLOCKS, 0.35F, 0.92F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.coffee_table_s" + style));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class SteamHeaderTankBlock extends FacingUtilityBlock {
		SteamHeaderTankBlock(Properties properties) {
			super(properties, northBaseShapes(0, 1, 2, 16, 15, 15), false);
			registerDefaultState(defaultBlockState().setValue(PART, UtilityPart.SINGLE).setValue(STYLE, 0));
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(PART, UtilityPart.SINGLE).setValue(STYLE, 0);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(PART, STYLE);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				int style = state.getValue(STYLE);
				level.playSound(null, pos, style == 2 ? Level2Sounds.DRIP : Level2Sounds.STEAM,
						SoundSource.BLOCKS, style == 2 ? 0.38F : 0.25F, 0.9F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.steam_header_s" + style));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class SteamTrapUnitBlock extends FacingUtilityBlock {
		SteamTrapUnitBlock(Properties properties) {
			super(properties, northBaseShapes(2.5, 0, 4, 13.5, 14, 15), false);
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
			if (!level.isClientSide() && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
				int style = state.getValue(STYLE);
				sl.playSound(null, pos, Level2Sounds.STEAM, SoundSource.BLOCKS, style == 2 ? 0.22F : 0.45F, 1.1F);
				sl.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5,
						5, 0.12, 0.12, 0.12, 0.02);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.steam_trap_s" + style));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class CondensateTankBlock extends FacingUtilityBlock {
		CondensateTankBlock(Properties properties) {
			super(properties, northBaseShapes(2, 0, 2, 14, 15.5, 14), false);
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
				level.playSound(null, pos, Level2Sounds.DRUM_FILL, SoundSource.BLOCKS, 0.4F, 0.95F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.condensate_tank_s" + style));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class HotSurfaceSignBlock extends FacingUtilityBlock {
		HotSurfaceSignBlock(Properties properties) {
			super(properties, northBaseShapes(2, 2, 14.8, 14, 14, 16), true);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				level.playSound(null, pos, Level2Sounds.METAL_LATCH, SoundSource.BLOCKS, 0.35F, 1.2F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.utility.hot_surface_sign"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class InsulatedPipeElbowBlock extends FacingUtilityBlock {
		InsulatedPipeElbowBlock(Properties properties) {
			super(properties, northBaseShapes(2, 0, 2, 14, 16, 16), false);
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
	}
}
