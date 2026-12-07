package dev.noclip.backrooms.level7;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * B11 gravity-anomaly water (structures doc #05, trial A): sea water whose "down" points somewhere else, so it stands
 * up as a wall or hangs as a sea in the sky (Fandom). It never flows, has no collision, and inside it you move as in
 * water while being drawn gently along its {@link #PULL}: into a wall's middle (you swim on the wall) or up into the
 * mirrored sea.
 */
public final class Level7GravityWaterBlock extends Block {
	public static final EnumProperty<Direction> PULL = EnumProperty.create("pull", Direction.class);
	public static final MapCodec<Level7GravityWaterBlock> CODEC = simpleCodec(Level7GravityWaterBlock::new);
	/** Per tick: water drag, how much of vanilla gravity is cancelled, and the pull along the anomaly's down. */
	static final double DRAG = 0.8;
	static final double LIFT = 0.075;
	static final double PULL_SPEED = 0.025;

	public Level7GravityWaterBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(PULL, Direction.UP));
	}

	/** New velocity of something inside the anomaly this tick. */
	static Vec3 nudge(Vec3 v, Direction pull) {
		return v.scale(DRAG).add(0, LIFT, 0).add(pull.getStepX() * PULL_SPEED, pull.getStepY() * PULL_SPEED, pull.getStepZ() * PULL_SPEED);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PULL);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	/** The whole cell counts as inside (the outline is empty so nothing can be targeted in it). */
	@Override
	protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
		return Shapes.block();
	}

	@Override
	protected boolean skipRendering(BlockState state, BlockState adjacent, Direction direction) {
		return adjacent.is(this) || super.skipRendering(state, adjacent, direction);
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean intersects) {
		// once per tick: the body overlaps up to six cells, and stacked lift floated swimmers off short walls
		if (!pos.equals(BlockPos.containing(entity.getBoundingBox().getCenter()))) return;
		entity.setDeltaMovement(nudge(entity.getDeltaMovement(), state.getValue(PULL)));
		entity.resetFallDistance();
	}
}
