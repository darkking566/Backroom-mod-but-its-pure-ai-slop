package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Abandoned wanderer's pack tucked into narrow squeeze cracks and lost-cave camp ruins (Phase 3). */
public class Level8AbandonedPackBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level8AbandonedPackBlock> CODEC = simpleCodec(Level8AbandonedPackBlock::new);
	public static final BooleanProperty LOOTED = BooleanProperty.create("looted");
	private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 12, 13);

	public Level8AbandonedPackBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LOOTED, false));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LOOTED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && player instanceof ServerPlayer sp) {
			if (state.getValue(LOOTED)) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_pack_empty"));
				return InteractionResult.SUCCESS;
			}
			level.setBlock(pos, state.setValue(LOOTED, true), Block.UPDATE_ALL);
			level.playSound(null, pos, SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.BLOCKS, 0.7F, 0.9F);
			Item first = itemOr("almond_water", Items.BREAD);
			giveOrDrop(sp, level, pos, new ItemStack(first, 1));
			Item second = level.getRandom().nextBoolean() ? itemOr("battery", Items.TORCH) : Items.TORCH;
			giveOrDrop(sp, level, pos, new ItemStack(second, second == Items.TORCH ? 2 : 1));
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_pack_looted"));
		}
		return InteractionResult.SUCCESS;
	}

	private static Item itemOr(String name, Item fallback) {
		Identifier id = BackroomsMod.id(name);
		return BuiltInRegistries.ITEM.containsKey(id) ? BuiltInRegistries.ITEM.getValue(id) : fallback;
	}

	private static void giveOrDrop(ServerPlayer player, Level level, BlockPos pos, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, stack));
		}
	}
}
