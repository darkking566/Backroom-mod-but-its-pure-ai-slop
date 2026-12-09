package dev.noclip.backrooms.mixin.client;

import dev.noclip.backrooms.core.gravity.Gravity;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * "Head inside a block" overlay: vanilla samples around feet x/z at eye height, which on a wall is inside the wall the
 * feet stand on; sample around the real eyes in the body's own frame instead (core.gravity.Gravity).
 */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectGravity {
	@Inject(method = "getViewBlockingState", at = @At("HEAD"), cancellable = true)
	private static void noclip$turnedHead(Player player, CallbackInfoReturnable<BlockState> info) {
		Direction g = Gravity.of(player);
		if (g == Direction.DOWN) return;
		Vec3 eye = player.getEyePosition();
		double half = player.getBbWidth() * 0.8;
		BlockState found = null;
		for (int i = 0; i < 8 && found == null; i++) {
			Vec3 local = new Vec3(((i & 1) - 0.5) * half, (((i >> 1) & 1) - 0.5) * 0.1, (((i >> 2) & 1) - 0.5) * half);
			BlockPos pos = BlockPos.containing(eye.add(Gravity.toWorld(g, local)));
			BlockState state = player.level().getBlockState(pos);
			if (state.getRenderShape() != RenderShape.INVISIBLE && state.isViewBlocking(player.level(), pos)) found = state;
		}
		info.setReturnValue(found);
	}
}
