package dev.noclip.backrooms.level13_fd;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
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
import org.jspecify.annotations.Nullable;

/**
 * Directional furniture and prop block for Level 13_fd with rotated bounding boxes
 * and optional right-click interaction hook (keeps block logic inside the block class).
 */
public class Level13FdPropBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level13FdPropBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			propertiesCodec(),
			Codec.INT.fieldOf("x0").forGetter(b -> b.x0),
			Codec.INT.fieldOf("y0").forGetter(b -> b.y0),
			Codec.INT.fieldOf("z0").forGetter(b -> b.z0),
			Codec.INT.fieldOf("x1").forGetter(b -> b.x1),
			Codec.INT.fieldOf("y1").forGetter(b -> b.y1),
			Codec.INT.fieldOf("z1").forGetter(b -> b.z1))
			.apply(i, Level13FdPropBlock::new));

	private final int x0, y0, z0, x1, y1, z1;
	private final VoxelShape[] shapes;
	private @Nullable BiConsumer<ServerPlayer, BlockPos> onInteract;

	public Level13FdPropBlock(Properties properties, int x0, int y0, int z0, int x1, int y1, int z1) {
		super(properties);
		this.x0 = x0;
		this.y0 = y0;
		this.z0 = z0;
		this.x1 = x1;
		this.y1 = y1;
		this.z1 = z1;
		this.shapes = new VoxelShape[] {
				rotateShape(Direction.SOUTH, x0, y0, z0, x1, y1, z1),
				rotateShape(Direction.WEST, x0, y0, z0, x1, y1, z1),
				rotateShape(Direction.NORTH, x0, y0, z0, x1, y1, z1),
				rotateShape(Direction.EAST, x0, y0, z0, x1, y1, z1)
		};
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	public Level13FdPropBlock withInteract(BiConsumer<ServerPlayer, BlockPos> handler) {
		this.onInteract = handler;
		return this;
	}

	private static VoxelShape rotateShape(Direction facing, int x0, int y0, int z0, int x1, int y1, int z1) {
		return switch (facing) {
			case EAST -> Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
			case SOUTH -> Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
			case WEST -> Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
			default -> Block.box(x0, y0, z0, x1, y1, z1);
		};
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
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shapes[state.getValue(FACING).get2DDataValue()];
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (onInteract == null) return super.useWithoutItem(state, level, pos, player, hit);
		if (!level.isClientSide() && player instanceof ServerPlayer sp) {
			onInteract.accept(sp, pos);
		}
		return InteractionResult.SUCCESS;
	}
}
