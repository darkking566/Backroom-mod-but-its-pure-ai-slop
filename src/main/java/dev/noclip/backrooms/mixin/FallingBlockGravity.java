package dev.noclip.backrooms.mixin;

import dev.noclip.backrooms.core.gravity.GravityZones;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sand and gravel let go when the cell on the zone's floor side is free, not the one below (core.gravity.GravityZones). */
@Mixin(FallingBlock.class)
public abstract class FallingBlockGravity {
	@Shadow
	protected abstract void falling(FallingBlockEntity entity);

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void noclip$fallTheZonesWay(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		GravityZones.Pull pull = GravityZones.at(level, net.minecraft.world.phys.Vec3.atCenterOf(pos));
		if (pull.direction() == Direction.DOWN) return;
		ci.cancel();
		if (FallingBlock.isFree(level.getBlockState(pos.relative(pull.direction())))) falling(FallingBlockEntity.fall(level, pos, state));
	}
}
