package dev.noclip.backrooms.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A bed, cot or sleeping bag two cells long (models: tools/make_long_beds.py). Generators and old saves only put down the
 * head; the foot is added once the chunk is loaded, turning the bed if its own way is taken. A head is therefore never
 * removed for lacking a foot. Only the head drops anything (loot tables: part=head).
 */
public class LongBedBlock extends Block {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final EnumProperty<BedPart> PART = BlockStateProperties.BED_PART;

	/** Heads still waiting for their foot (a neighbouring chunk may not be there yet). */
	private static final Map<ServerLevel, List<BlockPos>> PENDING = new LinkedHashMap<>();

	private final boolean alongX;
	private final VoxelShape shapeX, shapeZ;

	/** height: in model pixels; alongX: whether the model facing north runs east-west. */
	public LongBedBlock(Properties properties, double height, boolean alongX) {
		super(properties);
		this.alongX = alongX;
		this.shapeX = Block.box(0, 0, 1, 16, height, 15);
		this.shapeZ = Block.box(1, 0, 0, 15, height, 16);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, BedPart.HEAD));
	}

	/** From the head to the foot, for a bed facing this way. */
	private Direction footDirection(Direction facing) {
		Direction way = alongX ? Direction.EAST : Direction.SOUTH;
		for (Direction d = Direction.NORTH; d != facing; d = d.getClockWise()) way = way.getClockWise();
		return way;
	}

	/** Where the other half belongs. */
	public BlockPos partner(BlockPos pos, BlockState state) {
		Direction way = footDirection(state.getValue(FACING));
		return pos.relative(state.getValue(PART) == BedPart.HEAD ? way : way.getOpposite());
	}

	/** Whether other is the other half of state. */
	public boolean matches(BlockState state, BlockState other) {
		return other.is(this) && other.getValue(FACING) == state.getValue(FACING) && other.getValue(PART) != state.getValue(PART);
	}

	/** Where the bed is: its head, from either half. Per-bed data belongs here. */
	public static BlockPos head(BlockPos pos, BlockState state) {
		return state.getBlock() instanceof LongBedBlock bed && state.getValue(PART) == BedPart.FOOT ? bed.partner(pos, state) : pos;
	}

	/** Gives a lone head its foot. False only while a neighbouring chunk is missing. */
	private boolean complete(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(this) || state.getValue(PART) != BedPart.HEAD || matches(state, level.getBlockState(partner(pos, state)))) return true;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (!level.isLoaded(pos.relative(d))) return false;
		}
		Direction facing = state.getValue(FACING);
		for (Direction tried : new Direction[] {facing, facing.getOpposite(), facing.getClockWise(), facing.getCounterClockWise()}) {
			BlockPos foot = pos.relative(footDirection(tried));
			BlockState there = level.getBlockState(foot);
			if (!there.canBeReplaced() || !there.getFluidState().isEmpty()
					|| level.getBlockState(foot.below()).getCollisionShape(level, foot.below()).isEmpty()) continue;
			BlockState head = state.setValue(FACING, tried);
			level.setBlock(pos, head, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			level.setBlock(foot, head.setValue(PART, BedPart.FOOT), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			return true;
		}
		// Boxed in. A level is generated anew each visit, so leave the bed out rather than show half of one;
		// anywhere that is kept (home, the institute) it may be someone's, so it stays.
		if (level.dimension().identifier().getPath().startsWith("level_")) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			org.slf4j.LoggerFactory.getLogger(LongBedBlock.class).info("No room for the foot of {} at {} in {}", this, pos, level.dimension().identifier());
		}
		return true;
	}

	/** A head put down after its chunk was loaded (commands, tests). */
	public static void queue(ServerLevel level, BlockPos pos) {
		PENDING.computeIfAbsent(level, l -> new ArrayList<>()).add(pos.immutable());
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> PENDING.clear());
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			var sections = chunk.getSections();
			for (int i = 0; i < sections.length; i++) {
				if (!sections[i].maybeHas(s -> s.getBlock() instanceof LongBedBlock)) continue;
				BlockPos corner = SectionPos.of(chunk.getPos(), level.getSectionYFromSectionIndex(i)).origin();
				for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(15, 15, 15))) {
					if (chunk.getBlockState(pos).getBlock() instanceof LongBedBlock) {
						queue(level, pos);
					}
				}
			}
		});
		// Not during the load itself: setting blocks from there can deadlock.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (PENDING.isEmpty()) return;
			// Taken out first: completing a bed can load a chunk, which queues more.
			var due = new LinkedHashMap<>(PENDING);
			PENDING.clear();
			due.forEach((level, beds) -> {
				for (BlockPos pos : beds) {
					if (level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof LongBedBlock bed && !bed.complete(level, pos)) {
						queue(level, pos);
					}
				}
			});
		});
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return footDirection(state.getValue(FACING)).getAxis() == Direction.Axis.X ? shapeX : shapeZ;
	}

	/** As with vanilla beds, the clicked cell takes the foot and the pillow end is the far one. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction look = context.getHorizontalDirection();
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			if (footDirection(facing) != look.getOpposite()) continue;
			BlockPos head = context.getClickedPos().relative(look);
			Level level = context.getLevel();
			return level.isInWorldBounds(head) && level.getBlockState(head).canBeReplaced(context)
					? defaultBlockState().setValue(FACING, facing).setValue(PART, BedPart.FOOT) : null;
		}
		return null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		if (!level.isClientSide()) level.setBlock(partner(pos, state), state.setValue(PART, BedPart.HEAD), Block.UPDATE_ALL);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction dir, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		// A foot goes with its head; a head stays (see the class comment).
		return state.getValue(PART) == BedPart.FOOT && neighborPos.equals(partner(pos, state)) && !matches(state, neighborState)
				? Blocks.AIR.defaultBlockState() : state;
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		BlockPos other = partner(pos, state);
		if (!level.isClientSide() && matches(state, level.getBlockState(other))) {
			// Breaking the foot is breaking the bed: its head drops, unless in creative.
			if (state.getValue(PART) == BedPart.FOOT && !player.isCreative()) {
				level.destroyBlock(other, true, player);
			} else {
				level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART);
	}
}
