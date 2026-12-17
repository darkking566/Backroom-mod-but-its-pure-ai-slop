package dev.noclip.backrooms.level12;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A piece of Level 12's old furniture (docs/5-樓層/019-Level12-矩陣.md 二.1, 二.3): facing its way, whole or worn, and
 * standing, fallen over or sunk half into the floor (the further from the room, the worse).
 */
public class Level12FurnitureBlock extends HorizontalDirectionalBlock {
	public enum Pose implements StringRepresentable {
		UPRIGHT, FALLEN, SUNK;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public static final EnumProperty<Pose> POSE = EnumProperty.create("pose", Pose.class);
	public static final BooleanProperty WORN = BooleanProperty.create("worn");
	public static final MapCodec<Level12FurnitureBlock> CODEC = simpleCodec(p -> new Level12FurnitureBlock(p, Block.box(0, 0, 0, 16, 16, 16)));
	private static final VoxelShape FALLEN = Block.box(0, 0, 0, 16, 9, 16);
	private final Map<Direction, VoxelShape> upright, sunk;
	/** The room's chair, the one you sit in to get out (四.2). */
	private final boolean seat;

	public Level12FurnitureBlock(Properties properties, VoxelShape north) {
		this(properties, north, false);
	}

	public Level12FurnitureBlock(Properties properties, VoxelShape north, boolean seat) {
		super(properties);
		this.seat = seat;
		upright = Shapes.rotateHorizontal(north);
		// the model goes 7 px down into the floor; what stays above it is what you bump into
		double top = Math.max(1, north.max(Direction.Axis.Y) * 16 - 7);
		sunk = Shapes.rotateHorizontal(Block.box(north.min(Direction.Axis.X) * 16, 0, north.min(Direction.Axis.Z) * 16,
				north.max(Direction.Axis.X) * 16, top, north.max(Direction.Axis.Z) * 16));
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POSE, Pose.UPRIGHT).setValue(WORN, false));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POSE, WORN);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, net.minecraft.world.level.Level level, BlockPos pos,
			net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
		if (this == Level12Blocks.FURNITURE.get(Level12Kind.DESK)) {
			// 四.5: the typescript lying on it
			if (player instanceof net.minecraft.server.level.ServerPlayer sp && Level12.is(level)) Level12Clues.takeTypescript(sp);
			return net.minecraft.world.InteractionResult.SUCCESS;
		}
		if (!seat || state.getValue(POSE) != Pose.UPRIGHT) return super.useWithoutItem(state, level, pos, player, hit);
		if (player instanceof net.minecraft.server.level.ServerPlayer sp && Level12.is(level)) Level12Escape.sit(sp, pos);
		return net.minecraft.world.InteractionResult.SUCCESS;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(POSE)) {
			case UPRIGHT -> upright.get(state.getValue(FACING));
			case FALLEN -> FALLEN;
			case SUNK -> sunk.get(state.getValue(FACING));
		};
	}
}
