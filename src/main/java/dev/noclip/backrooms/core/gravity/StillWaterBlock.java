package dev.noclip.backrooms.core.gravity;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.mixin.LivingEntityJumping;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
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
 * Water whose "down" points somewhere else (Level 7 B11 gravity anomaly; Level 8 caves whose floor is a wall): vanilla
 * water only flows down, so this never flows, has no collision, and inside it you move as in water while being drawn
 * gently along its {@link #PULL}. Jump swims toward your own up, sneak toward your own down.
 *
 * <p>shortcut: not a real fluid, so no swimming pose and no running out of breath; make it a fluid if that matters.
 */
public final class StillWaterBlock extends Block {
	public static final EnumProperty<Direction> PULL = EnumProperty.create("pull", Direction.class);
	public static final MapCodec<StillWaterBlock> CODEC = simpleCodec(StillWaterBlock::new);
	/** Per tick: water drag, the lift that cancels a player's vanilla gravity, the pull, and one stroke of swimming. */
	static final double DRAG = 0.8;
	static final double LIFT = 0.075;
	static final double PULL_SPEED = 0.025;
	static final double STROKE = 0.04;
	private static final double PLAYER_GRAVITY = 0.08;

	public StillWaterBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(PULL, Direction.UP));
	}

	/** New velocity this tick, in the frame the velocity is kept in: drag, lift against its own down, pull, stroke. */
	public static Vec3 nudge(Vec3 v, Vec3 up, double lift, Vec3 pull, double stroke) {
		return v.scale(DRAG).add(up.scale(lift + stroke)).add(pull.scale(PULL_SPEED));
	}

	/** World-frame upright swimmer at vanilla gravity (Level 7's numbers). */
	public static Vec3 nudge(Vec3 v, Direction pull) {
		return nudge(v, new Vec3(0, 1, 0), LIFT, new Vec3(pull.getStepX(), pull.getStepY(), pull.getStepZ()), 0.0);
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
		Vec3 pull = new Vec3(state.getValue(PULL).getStepX(), state.getValue(PULL).getStepY(), state.getValue(PULL).getStepZ());
		if (entity instanceof LivingEntity living) {
			// Living bodies keep velocity in their own frame (a turned player's is local): up is local +Y.
			double lift = LIFT * living.getGravity() / PLAYER_GRAVITY;
			double stroke = ((LivingEntityJumping) living).noclip$jumping() ? STROKE : living.isShiftKeyDown() ? -STROKE : 0.0;
			entity.setDeltaMovement(nudge(entity.getDeltaMovement(), new Vec3(0, 1, 0), lift, Gravity.toLocal(Gravity.of(entity), pull), stroke));
		} else {
			// Items and arrows keep world velocity and fall the zone's way.
			GravityZones.Pull zone = GravityZones.at(level, entity.position());
			Vec3 up = Gravity.up(zone.direction());
			double lift = LIFT * entity.getGravity() * zone.strength() / PLAYER_GRAVITY;
			entity.setDeltaMovement(nudge(entity.getDeltaMovement(), up, lift, pull, 0.0));
		}
		entity.resetFallDistance();
	}
}
