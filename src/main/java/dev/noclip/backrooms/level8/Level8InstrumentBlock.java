package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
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
 * Natural stone instrument or bongo carving (Phase 2). Right-clicking resonates with a stone echo tone whose pitch
 * varies by block coordinates.
 */
public class Level8InstrumentBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level8InstrumentBlock> CODEC = simpleCodec(p -> new Level8InstrumentBlock(p,
			3, 0, 3, 13, 12, 13, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F));

	private final VoxelShape[] shapes;
	private final SoundEvent sound;
	private final float basePitch;

	public Level8InstrumentBlock(Properties properties, int x0, int y0, int z0, int x1, int y1, int z1, SoundEvent sound, float basePitch) {
		super(properties);
		this.shapes = new VoxelShape[] {
				Level8PropBlock.rotateShape(Direction.SOUTH, x0, y0, z0, x1, y1, z1),
				Level8PropBlock.rotateShape(Direction.WEST, x0, y0, z0, x1, y1, z1),
				Level8PropBlock.rotateShape(Direction.NORTH, x0, y0, z0, x1, y1, z1),
				Level8PropBlock.rotateShape(Direction.EAST, x0, y0, z0, x1, y1, z1)
		};
		this.sound = sound;
		this.basePitch = basePitch;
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
		if (level instanceof ServerLevel server) {
			int step = Math.floorMod(pos.getX() + pos.getY() * 3 + pos.getZ() * 5, 6);
			float pitch = basePitch * (0.85F + 0.06F * step);
			server.playSound(null, pos, sound, SoundSource.BLOCKS, 0.9F, pitch);
			server.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 1, step / 24.0, 0.0, 0.0, 1.0);
		}
		return InteractionResult.SUCCESS;
	}
}
