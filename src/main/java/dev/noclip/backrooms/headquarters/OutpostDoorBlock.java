package dev.noclip.backrooms.headquarters;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The door in an outpost in the Backrooms that leads to its organisation's headquarters (docs/1-遊戲玩法/組織與總部維度.md,
 * "二、怎麼進出"): a steel door in a frame, two blocks high, with the organisation's plate over it. Right-click either
 * half to go through. It cannot be broken or carried off. {@link #ORG} is the organisation's place in Headquarters.ORGS.
 */
public final class OutpostDoorBlock extends Block {
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	public static final IntegerProperty ORG = IntegerProperty.create("org", 0, Headquarters.ORGS.size() - 1);
	private static final VoxelShape ALONG_X = Block.box(0, 0, 6, 16, 16, 10), ALONG_Z = Block.box(6, 0, 0, 10, 16, 16);

	OutpostDoorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER).setValue(AXIS, Direction.Axis.X).setValue(ORG, 0));
	}

	/** The door of an organisation, one half of it, its face along X or Z. */
	public static BlockState of(String org, boolean upper, Direction.Axis axis) {
		return OutpostDoors.DOOR.defaultBlockState().setValue(ORG, Headquarters.ORGS.indexOf(org))
				.setValue(HALF, upper ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER).setValue(AXIS, axis);
	}

	public static String org(BlockState state) {
		return Headquarters.ORGS.get(state.getValue(ORG));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(HALF, AXIS, ORG);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer) OutpostDoors.goThrough(serverPlayer, state, pos);
		return InteractionResult.SUCCESS;
	}
}
