package dev.noclip.backrooms.mixin;

import dev.noclip.backrooms.core.gravity.Gravity;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Arrows, snowballs and the like leave a body on a wall the way it looks in the world (core.gravity.Gravity). */
@Mixin(Projectile.class)
public abstract class ProjectileGravity {
	@Shadow
	public abstract void shoot(double xd, double yd, double zd, float pow, float uncertainty);

	@Inject(method = "shootFromRotation", at = @At("HEAD"), cancellable = true)
	private void noclip$shootTheWayItLooks(Entity source, float xRot, float yRot, float yOffset, float pow, float uncertainty, CallbackInfo ci) {
		Direction g = Gravity.of(source);
		if (g == Direction.DOWN) return;
		float rad = Mth.DEG_TO_RAD;
		Vec3 local = new Vec3(-Mth.sin(yRot * rad) * Mth.cos(xRot * rad), -Mth.sin((xRot + yOffset) * rad), Mth.cos(yRot * rad) * Mth.cos(xRot * rad));
		Vec3 world = Gravity.toWorld(g, local);
		// shortcut: the shooter's own speed is not added (vanilla adds it in world axes); add it if throwing while running feels off.
		shoot(world.x, world.y, world.z, pow, uncertainty);
		ci.cancel();
	}
}
