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
 * Water-damaged tenant registry ledger placed in janitor closets and the 283F outpost.
 * Right-clicking flips through anonymous residency entries documenting silent vanishings.
 */
public class Level13LedgerBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level13LedgerBlock> CODEC = simpleCodec(Level13LedgerBlock::new);
	static final int ENTRY_COUNT = 4;
	private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 5, 14);

	private static final Map<UUID, Integer> CURSOR = ServerState.track(new HashMap<>());

	public Level13LedgerBlock(Properties properties) {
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
			readNext(serverLevel, pos, sp);
		}
		return InteractionResult.SUCCESS;
	}

	static int readNext(ServerLevel level, BlockPos pos, ServerPlayer player) {
		UUID id = player.getUUID();
		int idx = CURSOR.getOrDefault(id, 0) % ENTRY_COUNT;
		CURSOR.put(id, (idx + 1) % ENTRY_COUNT);
		level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.7F, 0.95F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.ledger." + idx)
				.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		return idx;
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
