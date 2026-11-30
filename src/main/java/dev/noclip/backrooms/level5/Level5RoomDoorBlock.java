package dev.noclip.backrooms.level5;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Hotel guestroom door: ~70% spawn locked and require a Room Key, Master Key, Service Bell,
 * or ambient hotel unlock event.
 */
class Level5RoomDoorBlock extends DoorBlock {
	static final BooleanProperty LOCKED = BooleanProperty.create("locked");

	Level5RoomDoorBlock(BlockSetType type, Properties properties) {
		super(type, properties);
		registerDefaultState(defaultBlockState().setValue(LOCKED, false));
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hit) {
		if (!state.getValue(LOCKED)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		boolean isRoomKey = stack.is(Level5Items.HOTEL_ROOM_KEY);
		boolean isMasterKey = stack.is(Level5Items.HOTEL_MASTER_KEY);
		if (!isRoomKey && !isMasterKey) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!level.isClientSide() && level instanceof ServerLevel sl) {
			setLocked(sl, pos, state, false, true);
			if (!player.isCreative()) {
				if (isRoomKey) {
					stack.shrink(1);
				} else {
					stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
				}
			}
			sl.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.85F, 1.35F);
			if (player instanceof ServerPlayer sp) {
				sp.sendOverlayMessage(Component.translatable(hasBrickedBacking(sl, pos)
						? "message.noclip_backrooms.level5.bricked_door"
						: "message.noclip_backrooms.level5.door_unlocked"));
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (state.getValue(LOCKED)) {
			if (player instanceof ServerPlayer sp) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.door_locked"));
				level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.75F, 0.7F);
			}
			return InteractionResult.SUCCESS;
		}
		InteractionResult res = super.useWithoutItem(state, level, pos, player, hit);
		if (!level.isClientSide() && level instanceof ServerLevel sl && player instanceof ServerPlayer sp
				&& hasBrickedBacking(sl, pos)) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.bricked_door"));
		}
		return res;
	}

	private static boolean hasBrickedBacking(ServerLevel level, BlockPos pos) {
		for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
			if (level.getBlockState(pos.relative(d)).is(Level5Blocks.BOILER_BRICK)) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LOCKED);
	}

	static void setLocked(ServerLevel level, BlockPos pos, BlockState state, boolean locked, boolean open) {
		BlockPos lowerPos = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
		BlockPos upperPos = lowerPos.above();
		BlockState lower = level.getBlockState(lowerPos);
		if (lower.getBlock() instanceof Level5RoomDoorBlock) {
			level.setBlock(lowerPos, lower.setValue(LOCKED, locked).setValue(OPEN, open), Block.UPDATE_CLIENTS);
		}
		BlockState upper = level.getBlockState(upperPos);
		if (upper.getBlock() instanceof Level5RoomDoorBlock) {
			level.setBlock(upperPos, upper.setValue(LOCKED, locked).setValue(OPEN, open), Block.UPDATE_CLIENTS);
		}
	}

	static boolean unlockNearest(ServerLevel level, BlockPos center, int radius) {
		BlockPos bestPos = null;
		BlockState bestState = null;
		double bestDist = Double.MAX_VALUE;
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-radius, -3, -radius), center.offset(radius, 3, radius))) {
			BlockState s = level.getBlockState(p);
			if (s.getBlock() instanceof Level5RoomDoorBlock && s.getValue(HALF) == DoubleBlockHalf.LOWER && s.getValue(LOCKED)) {
				double d = p.distSqr(center);
				if (d < bestDist) {
					bestDist = d;
					bestPos = p.immutable();
					bestState = s;
				}
			}
		}
		if (bestPos == null) return false;
		setLocked(level, bestPos, bestState, false, true);
		level.playSound(null, bestPos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.85F, 1.25F);
		return true;
	}
}
