package dev.noclip.backrooms.mixin.client;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.people.Person;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No name tags through walls for people (and, in the mod's levels, any named mob, so that a disguised one does not
 * stand out). Glass still shows them. Other players keep vanilla name tags.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererNameBehindWall {
	// Hooks the decision, not the extraction: EntityCulling writes the tags of culled (hidden) entities itself and
	// only asks this.
	@Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("RETURN"), cancellable = true)
	private void noclip_backrooms$hideBehindWall(LivingEntity entity, double distanceToCameraSq,
			CallbackInfoReturnable<Boolean> info) {
		if (!info.getReturnValueZ() || !(entity instanceof Mob)) return;
		if (!(entity instanceof Person) && !entity.level().dimension().identifier().getNamespace().equals(BackroomsMod.MOD_ID)) return;
		Entity viewer = Minecraft.getInstance().getCameraEntity();
		if (viewer == null) return;
		ClipContext line = new ClipContext(viewer.getEyePosition(1.0F), entity.getEyePosition(),
				ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer);
		if (entity.level().clip(line).getType() != HitResult.Type.MISS) info.setReturnValue(false);
	}
}
