package dev.noclip.backrooms.level8;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Coiled U.E.C. perimeter razor wire that snags movement (Phase 2). */
public class Level8RazorWireBlock extends Block {
	public static final MapCodec<Level8RazorWireBlock> CODEC = simpleCodec(Level8RazorWireBlock::new);
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

	public Level8RazorWireBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean intersects) {
		entity.makeStuckInBlock(state, new Vec3(0.25, 0.05, 0.25));
	}
}
