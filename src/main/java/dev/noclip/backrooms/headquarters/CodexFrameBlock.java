package dev.noclip.backrooms.headquarters;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.core.field.FieldKit;
import dev.noclip.backrooms.core.floors.Floors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A frame of the codex (Codex), against a wall, for one level. Right-click it with a photo taken in that level to hang
 * the photo (a photo already there comes back to you); empty-handed, it says which level it is for and whose photo
 * hangs in it; sneaking empty-handed takes the photo down. The frame itself cannot be broken.
 */
public final class CodexFrameBlock extends BaseEntityBlock {
	public static final MapCodec<CodexFrameBlock> CODEC = simpleCodec(CodexFrameBlock::new);
	/** The way the frame's face looks; its back is against the wall on the other side. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	private static final VoxelShape SOUTH = Block.box(1, 2, 0, 15, 14, 1);

	CodexFrameBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new CodexFrameBlockEntity(pos, state);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(FACING)) {
			case NORTH -> Block.box(1, 2, 15, 15, 14, 16);
			case EAST -> Block.box(0, 2, 1, 1, 14, 15);
			case WEST -> Block.box(15, 2, 1, 16, 14, 15);
			default -> SOUTH;
		};
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	/** The level a photo was taken in, or null (a photo from before photos remembered it). */
	static String levelOf(ItemStack photo) {
		CustomData data = photo.get(DataComponents.CUSTOM_DATA);
		String level = data == null ? "" : data.copyTag().getStringOr("level", "");
		return level.isEmpty() ? null : level;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(FieldKit.PHOTO)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!(player instanceof ServerPlayer reader) || !(level.getBlockEntity(pos) instanceof CodexFrameBlockEntity frame)) {
			return InteractionResult.SUCCESS;
		}
		String taken = levelOf(stack);
		if (!frame.level().equals(taken)) {
			reader.sendOverlayMessage(Component.translatable("message.noclip_backrooms.codex.wrong_level",
					levelName(frame.level()), taken == null ? "?" : levelName(taken)).withStyle(ChatFormatting.GRAY));
			return InteractionResult.SUCCESS;
		}
		ItemStack old = frame.photo();
		frame.setPhoto(stack.copyWithCount(1));
		stack.shrink(1);
		if (!old.isEmpty() && !player.getInventory().add(old)) player.drop(old, false);
		level.playSound(null, pos, SoundEvents.PAINTING_PLACE, SoundSource.BLOCKS, 0.9F, 1.0F);
		reader.sendSystemMessage(Component.translatable("message.noclip_backrooms.codex.hung", levelName(frame.level())).withStyle(ChatFormatting.GOLD));
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer reader) || !(level.getBlockEntity(pos) instanceof CodexFrameBlockEntity frame)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack photo = frame.photo();
		if (player.isShiftKeyDown() && !photo.isEmpty()) {
			frame.setPhoto(ItemStack.EMPTY);
			if (!player.getInventory().add(photo)) player.drop(photo, false);
			level.playSound(null, pos, SoundEvents.PAINTING_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
			return InteractionResult.SUCCESS;
		}
		reader.sendSystemMessage(photo.isEmpty()
				? Component.translatable("message.noclip_backrooms.codex.empty", levelName(frame.level())).withStyle(ChatFormatting.GRAY)
				: Component.translatable("message.noclip_backrooms.codex.photo", levelName(frame.level()), photo.getHoverName()).withStyle(ChatFormatting.GRAY));
		return InteractionResult.SUCCESS;
	}

	/** "Level 0 The Lobby". */
	public static Component levelName(String level) {
		return Component.translatable("ui.noclip_backrooms.departure.level", level, Floors.name(level));
	}
}
