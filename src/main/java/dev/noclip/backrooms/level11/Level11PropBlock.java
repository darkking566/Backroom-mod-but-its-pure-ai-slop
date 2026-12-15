package dev.noclip.backrooms.level11;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One piece of Level 11's furniture (附件〈高樓內裝〉第四節, {@link Level11Props}): its boxes are its shape, drawn facing
 * north and turned; TINT colours its fabric or paint where the prop is tinted.
 */
public class Level11PropBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level11PropBlock> CODEC = simpleCodec(p -> new Level11PropBlock(p, Shapes.block(), true));
	private final Map<Direction, VoxelShape> shapes;
	private final boolean solid;

	public Level11PropBlock(Properties properties, VoxelShape north, boolean solid) {
		super(properties);
		this.shapes = Shapes.rotateHorizontal(north);
		this.solid = solid;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(Level11TintedBlock.TINT, 0));
	}

	static VoxelShape shape(Level11Props.Prop prop) {
		VoxelShape s = Shapes.empty();
		for (double[] b : prop.boxes()) {
			s = Shapes.or(s, Block.box(Math.max(0, b[0]), Math.max(0, b[1]), Math.max(0, b[2]), Math.min(16, b[3]), Math.min(16, b[4]),
					Math.min(16, b[5])));
		}
		return s.isEmpty() ? Block.box(2, 0, 2, 14, 8, 14) : s.optimize();
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, Level11TintedBlock.TINT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shapes.get(state.getValue(FACING));
	}

	/** The capital's notice board opens its odd jobs and the missing list (B26); every other prop does nothing. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp) || !Level11.is(sl)
				|| this != Level11Blocks.prop("notice_board") || Level11Bases.around(pos.getX(), pos.getZ()) != Level11Bases.Base.CAPITAL) {
			return InteractionResult.PASS;
		}
		Level11Camp.openNoticeBoard(sl, sp, pos);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return solid ? shapes.get(state.getValue(FACING)) : Shapes.empty();
	}
}
