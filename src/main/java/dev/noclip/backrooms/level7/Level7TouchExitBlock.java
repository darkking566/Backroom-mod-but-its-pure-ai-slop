package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.LevelExits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * B15 a way out you pass through rather than open: the false abyss floor (7.5), the core of the orange fog (38), the
 * water under the pink arch (128), the glare on the sea (7.7, gone again after a while). Nothing to bump into; a level
 * that is not there yet lets you swim on (core.LevelExits.fallInto). With no level it is only the fog's haze.
 */
public final class Level7TouchExitBlock extends Block {
	private final @Nullable String level;
	private final @Nullable DustParticleOptions haze;
	private final boolean invisible;
	private final int lifetime;

	public Level7TouchExitBlock(Properties properties, @Nullable String level, int hazeColor, boolean invisible, int lifetime) {
		super(properties);
		this.level = level;
		this.haze = hazeColor < 0 ? null : new DustParticleOptions(hazeColor, 1.1F);
		this.invisible = invisible;
		this.lifetime = lifetime;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return invisible ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return invisible ? Shapes.empty() : Shapes.block();
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
		return Shapes.block();
	}

	@Override
	protected void entityInside(BlockState state, Level world, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean intersects) {
		if (level != null && entity instanceof ServerPlayer player && !player.isSpectator()) LevelExits.fallInto(player, level);
	}

	@Override
	protected void onPlace(BlockState state, Level world, BlockPos pos, BlockState old, boolean moved) {
		if (lifetime > 0 && !world.isClientSide()) world.scheduleTick(pos, this, lifetime);
	}

	@Override
	protected void tick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
		if (lifetime > 0) world.removeBlock(pos, false);
	}

	@Override
	public void animateTick(BlockState state, Level world, BlockPos pos, RandomSource random) {
		if (haze == null || random.nextInt(6) != 0) return;
		world.addParticle(haze, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0.005, 0);
	}
}
