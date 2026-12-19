package dev.noclip.backrooms.level13;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Two-block tall retro refrigerator for Level 13 (S05_13fridge.jpg).
 * Right-clicking swings both halves open 90 degrees to reveal the 4-tier acrylic door racks.
 */
public class Level13FridgeBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level13FridgeBlock> CODEC = simpleCodec(Level13FridgeBlock::new);
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	public static final BooleanProperty STOCKED = BooleanProperty.create("stocked");

	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

	public Level13FridgeBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(HALF, DoubleBlockHalf.LOWER)
				.setValue(OPEN, false)
				.setValue(STOCKED, true));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, HALF, OPEN, STOCKED);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		Level level = context.getLevel();
		if (pos.getY() >= level.getMaxY() - 1 || !level.getBlockState(pos.above()).canBeReplaced(context)) {
			return null;
		}
		return defaultBlockState()
				.setValue(FACING, context.getHorizontalDirection().getOpposite())
				.setValue(HALF, DoubleBlockHalf.LOWER)
				.setValue(OPEN, false)
				.setValue(STOCKED, true);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		if (!level.isClientSide()) {
			level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
		}
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide()) {
			BlockPos other = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
			if (level.getBlockState(other).is(this)) {
				level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
			BlockPos lowerPos = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
			if (!player.isShiftKeyDown() && state.getValue(OPEN) && state.getValue(STOCKED)) {
				ItemStack snack = Level13Items.randomFridgeSnack(serverLevel.getRandom());
				if (!player.getInventory().add(snack)) {
					player.drop(snack, false);
				}
				setBoth(serverLevel, lowerPos, Level13FridgeBlock.OPEN, true);
				setBoth(serverLevel, lowerPos, Level13FridgeBlock.STOCKED, false);
				Level13Apathy.scheduleFridgeRestock(serverLevel, lowerPos,
						serverLevel.getGameTime() + Level13Apathy.RESTOCK_TICKS);
				serverLevel.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.7F, 1.1F);
				if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
					sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.noclip_backrooms.l13.fridge_taken"));
				}
				return InteractionResult.SUCCESS;
			}
			boolean nextOpen = !state.getValue(OPEN);
			setBoth(serverLevel, lowerPos, Level13FridgeBlock.OPEN, nextOpen);
			serverLevel.playSound(null, pos, nextOpen ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
					SoundSource.BLOCKS, 0.7F, 1.15F);
		}
		return InteractionResult.SUCCESS;
	}

	private void setBoth(Level level, BlockPos lowerPos, BooleanProperty property, boolean value) {
		BlockState lower = level.getBlockState(lowerPos);
		if (lower.is(this)) {
			level.setBlock(lowerPos, lower.setValue(HALF, DoubleBlockHalf.LOWER).setValue(property, value), Block.UPDATE_ALL);
		}
		BlockState upper = level.getBlockState(lowerPos.above());
		if (upper.is(this)) {
			level.setBlock(lowerPos.above(), upper.setValue(HALF, DoubleBlockHalf.UPPER).setValue(property, value), Block.UPDATE_ALL);
		}
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}
}
