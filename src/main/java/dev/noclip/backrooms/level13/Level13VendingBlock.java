package dev.noclip.backrooms.level13;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.core.ServerState;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Vintage beverage vending machine for Level 13 alcove recesses.
 * Dispenses {@code l13_retro_cola} or {@code l13_mini_orange_juice} up to {@link #DAILY_CAP} times per day.
 */
public class Level13VendingBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level13VendingBlock> CODEC = simpleCodec(Level13VendingBlock::new);
	static final int DAILY_CAP = 3;
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

	private static final Map<UUID, Long> LAST_DAY = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> DAILY_COUNT = ServerState.track(new HashMap<>());

	public Level13VendingBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp) {
			interact(serverLevel, pos, sp);
		}
		return InteractionResult.SUCCESS;
	}

	static boolean interact(ServerLevel level, BlockPos pos, ServerPlayer player) {
		UUID id = player.getUUID();
		long day = level.getGameTime() / 24000L;
		if (LAST_DAY.getOrDefault(id, -1L) != day) {
			LAST_DAY.put(id, day);
			DAILY_COUNT.put(id, 0);
		}
		int count = DAILY_COUNT.getOrDefault(id, 0);
		if (count >= DAILY_CAP) {
			level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 0.7F, 0.9F);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.vending.empty").withStyle(ChatFormatting.GRAY));
			return false;
		}
		DAILY_COUNT.put(id, count + 1);
		ItemStack drink = level.getRandom().nextBoolean()
				? new ItemStack(Level13Items.RETRO_COLA)
				: new ItemStack(Level13Items.MINI_ORANGE_JUICE);
		Component drinkName = drink.getHoverName();
		if (!player.getInventory().add(drink)) {
			player.drop(drink, false);
		}
		level.playSound(null, pos, SoundEvents.DISPENSER_DISPENSE, SoundSource.BLOCKS, 0.8F, 1.05F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.vending.dispense", drinkName)
				.withStyle(ChatFormatting.AQUA));
		return true;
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
