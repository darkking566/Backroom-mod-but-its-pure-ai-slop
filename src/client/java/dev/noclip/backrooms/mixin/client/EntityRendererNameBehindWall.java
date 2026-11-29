package dev.noclip.backrooms.mixin.client;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.people.Person;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * No name tags through walls for people (and, in the mod's levels, any named mob, so that a disguised one does not
 * stand out). Glass still shows them. Other players keep vanilla name tags.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererNameBehindWall {
	// The five-argument overload: living entities' renderers call it directly, with their own tag distance.
	@Inject(method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V",
			at = @At("TAIL"))
	private void noclip_backrooms$hideBehindWall(Entity entity, EntityRenderState state, float partialTick,
			double nameTagDistance, double belowNameDistance, CallbackInfo ci) {
		if (state.nameTag == null || !(entity instanceof Mob)) return;
		if (!(entity instanceof Person) && !entity.level().dimension().identifier().getNamespace().equals(BackroomsMod.MOD_ID)) return;
		Entity viewer = Minecraft.getInstance().getCameraEntity();
		if (viewer == null) return;
		ClipContext line = new ClipContext(viewer.getEyePosition(partialTick), entity.getEyePosition(partialTick),
				ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer);
		if (entity.level().clip(line).getType() != HitResult.Type.MISS) state.nameTag = null;
	}
}
