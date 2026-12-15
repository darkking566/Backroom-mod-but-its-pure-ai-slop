package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.props.BigPropBlock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A parked Level 11 vehicle (主檔第四節 3, 2×3×2 multi-block {@link BigPropBlock}): out of fuel forever (no fuel works);
 * sneaking and right-clicking releases the handbrake and pushes the car one block in the player's facing direction if
 * the road ahead is clear and supported.
 */
public class Level11CarBlock extends BigPropBlock {
	public static final int CAR_W = 2, CAR_D = 3, CAR_TOP_PX = 28;
	private static final VoxelShape ROOF_SHAPE = Block.box(0, 0, 0, 16, 12, 16);
	private static final VoxelShape HOOD_SHAPE = Block.box(0, 0, 0, 16, 4, 16);
	private final boolean van;

	public Level11CarBlock(Properties properties, boolean van) {
		super(properties, CAR_W, CAR_D, CAR_TOP_PX);
		this.van = van;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		int p = state.getValue(PART);
		if (p < CAR_W * CAR_D) return super.getShape(state, level, pos, context);
		int z = (p / CAR_W) % CAR_D;
		return van || z == 1 ? ROOF_SHAPE : HOOD_SHAPE;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return getShape(state, level, pos, context);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
		if (!player.isShiftKeyDown()) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.car.empty_tank").withStyle(ChatFormatting.GRAY));
			return InteractionResult.SUCCESS;
		}
		Direction carFacing = state.getValue(FACING);
		BlockPos origin = origin(pos, state);
		Direction pushDir = player.getDirection();
		if (tryPush(sl, this, origin, carFacing, pushDir)) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l11.car.pushed").withStyle(ChatFormatting.GRAY));
		} else {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l11.car.blocked").withStyle(ChatFormatting.RED));
		}
		return InteractionResult.SUCCESS;
	}

	/** Attempts to slide a car at {@code origin} one block toward {@code pushDir}. Returns true on success. */
	public static boolean tryPush(ServerLevel level, Level11CarBlock block, BlockPos origin, Direction carFacing, Direction pushDir) {
		return tryShiftBy(level, block, origin, carFacing, pushDir.getStepX(), pushDir.getStepZ());
	}

	/** Slides a car by an arbitrary horizontal offset (used by push and by streetscape shifting). */
	public static boolean tryShiftBy(ServerLevel level, Level11CarBlock block, BlockPos origin, Direction carFacing, int dx, int dz) {
		int total = block.parts();
		Set<BlockPos> oldCells = new HashSet<>(total);
		List<BlockPos> destCells = new ArrayList<>(total);
		for (int p = 0; p < total; p++) {
			BlockPos oldAt = block.cell(origin, carFacing, p);
			BlockState s = level.getBlockState(oldAt);
			if (!s.is(block) || s.getValue(PART) != p) return false;
			oldCells.add(oldAt);
			destCells.add(oldAt.offset(dx, 0, dz));
		}
		boolean ok = Level11StreetShift.canMoveCarTo(oldCells, destCells,
				p -> level.isInWorldBounds(p) && level.getBlockState(p).canBeReplaced(),
				p -> level.getBlockState(p).blocksMotion());
		if (!ok) return false;
		// Suppress neighbor shape updates while moving so BigPropBlock.updateShape does not break adjacent parts mid-move
		int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
		for (BlockPos oldAt : oldCells) {
			level.setBlock(oldAt, Blocks.AIR.defaultBlockState(), flags);
		}
		for (int p = 0; p < total; p++) {
			level.setBlock(destCells.get(p), block.defaultBlockState().setValue(FACING, carFacing).setValue(PART, p), flags);
		}
		level.playSound(null, origin.offset(dx, 0, dz), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 0.55F);
		return true;
	}
}
