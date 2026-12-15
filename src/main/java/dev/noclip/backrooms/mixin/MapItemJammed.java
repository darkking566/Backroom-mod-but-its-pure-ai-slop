package dev.noclip.backrooms.mixin;

import dev.noclip.backrooms.core.NavJam;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A held map draws nothing where finding your way fails (core.NavJam). */
@Mixin(MapItem.class)
public abstract class MapItemJammed {
	@Inject(method = "update", at = @At("HEAD"), cancellable = true)
	private void noclipBackrooms$jammed(Level level, Entity player, MapItemSavedData data, CallbackInfo ci) {
		if (level instanceof ServerLevel sl && NavJam.jammed(sl, player.blockPosition())) ci.cancel();
	}
}
