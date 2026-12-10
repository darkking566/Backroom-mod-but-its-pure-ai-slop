package dev.noclip.backrooms.mixin;

import dev.noclip.backrooms.core.PlacedBlocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tells core.PlacedBlocks when a player has placed a block. */
@Mixin(BlockItem.class)
public abstract class BlockItemPlaced {
	@Inject(method = "placeBlock", at = @At("RETURN"))
	private void noclip$placed(BlockPlaceContext context, BlockState state, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ() && context.getLevel() instanceof ServerLevel level && context.getPlayer() instanceof ServerPlayer player) {
			PlacedBlocks.placed(level, context.getClickedPos().immutable(), player);
		}
	}
}
