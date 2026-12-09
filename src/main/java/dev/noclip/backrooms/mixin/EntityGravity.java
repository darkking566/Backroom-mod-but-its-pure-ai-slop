package dev.noclip.backrooms.mixin;

import dev.noclip.backrooms.core.gravity.Gravity;
import dev.noclip.backrooms.core.gravity.GravityHolder;
import dev.noclip.backrooms.core.gravity.GravityZones;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Six-way gravity for an entity whose gravity is not down (core.gravity.Gravity): its own move in the local frame,
 * and its box, eyes and view turned into the world. With gravity down every hook returns on its first line.
 */
@Mixin(Entity.class)
public abstract class EntityGravity implements GravityHolder {
	@Unique
	private Direction noclip$gravity = Direction.DOWN;

	@Shadow
	public boolean noPhysics;
	@Shadow
	public boolean horizontalCollision;
	@Shadow
	public boolean verticalCollision;
	@Shadow
	public boolean verticalCollisionBelow;
	@Shadow
	public boolean minorHorizontalCollision;
	@Shadow
	public double fallDistance;
	@Shadow
	public double xo;
	@Shadow
	public double yo;
	@Shadow
	public double zo;
	@Shadow
	protected Vec3 stuckSpeedMultiplier;
	@Shadow
	private EntityDimensions dimensions;
	@Shadow
	private float eyeHeight;

	@Shadow
	public abstract Vec3 position();

	@Shadow
	public abstract void setPos(Vec3 pos);

	@Shadow
	public abstract Level level();

	@Shadow
	public abstract AABB getBoundingBox();

	@Shadow
	public abstract Vec3 getDeltaMovement();

	@Shadow
	public abstract void setDeltaMovement(Vec3 movement);

	@Shadow
	public abstract boolean onGround();

	@Shadow
	public abstract void setOnGroundWithMovement(boolean onGround, boolean horizontalCollision, Vec3 movement);

	@Shadow
	protected abstract void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos);

	@Shadow
	protected abstract boolean isHorizontalCollisionMinor(Vec3 movement);

	@Shadow
	public abstract boolean isLocalInstanceAuthoritative();

	@Shadow
	public abstract boolean isRemoved();

	@Shadow
	public abstract void resetFallDistance();

	@Shadow
	public abstract float maxUpStep();

	@Shadow
	public abstract double getX();

	@Shadow
	public abstract double getY();

	@Shadow
	public abstract double getZ();

	@Override
	public Direction noclip$gravity() {
		return noclip$gravity;
	}

	@Override
	public void noclip$setGravity(Direction gravity) {
		noclip$gravity = gravity;
		setPos(position()); // the box turns with the body
	}

	@Inject(method = "move", at = @At("HEAD"), cancellable = true)
	private void noclip$moveInLocalFrame(MoverType moverType, Vec3 delta, CallbackInfo ci) {
		Direction g = noclip$gravity;
		if (g == Direction.DOWN) return;
		ci.cancel();
		if (noPhysics) {
			setPos(position().add(Gravity.toWorld(g, delta)));
			horizontalCollision = verticalCollision = verticalCollisionBelow = minorHorizontalCollision = false;
			return;
		}
		// shortcut: pistons push in world axes; B04 ignores them for turned bodies. B05 if a level ever needs it.
		if (moverType == MoverType.PISTON) return;
		if (stuckSpeedMultiplier.lengthSqr() > 1.0E-7) {
			delta = delta.multiply(stuckSpeedMultiplier);
			stuckSpeedMultiplier = Vec3.ZERO;
			setDeltaMovement(Vec3.ZERO);
		}
		// Known B04 gaps (recorded in the plan): no sneak edge-stop, no block speed factor, no step sounds.
		Vec3 local = noclip$collide(g, delta);
		Vec3 world = Gravity.toWorld(g, local);
		if (world.lengthSqr() > 1.0E-7 || delta.lengthSqr() - local.lengthSqr() < 1.0E-7) {
			if (fallDistance != 0.0 && world.lengthSqr() >= 1.0) {
				Vec3 to = position().add(world.normalize().scale(Math.min(world.length(), 8.0)));
				HitResult hit = level().clip(new ClipContext(position(), to, ClipContext.Block.FALLDAMAGE_RESETTING,
						ClipContext.Fluid.WATER, (Entity) (Object) this));
				if (hit.getType() != HitResult.Type.MISS) resetFallDistance();
			}
			setPos(position().add(world));
		}
		boolean xCollision = !Mth.equal(delta.x, local.x);
		boolean zCollision = !Mth.equal(delta.z, local.z);
		horizontalCollision = xCollision || zCollision;
		boolean movedVertically = Math.abs(delta.y) > 0.0;
		if (movedVertically || isLocalInstanceAuthoritative()) {
			verticalCollision = delta.y != local.y;
			verticalCollisionBelow = verticalCollision && delta.y < 0.0;
			setOnGroundWithMovement(verticalCollisionBelow, horizontalCollision, local);
		}
		minorHorizontalCollision = horizontalCollision && isHorizontalCollisionMinor(local);
		if (isLocalInstanceAuthoritative()) {
			BlockPos under = BlockPos.containing(position().add(Gravity.toWorld(g, new Vec3(0, -0.2, 0))));
			checkFallDamage(local.y, onGround(), level().getBlockState(under), under);
		}
		if (isRemoved()) return;
		if (movedVertically && verticalCollision || horizontalCollision) {
			Vec3 v = getDeltaMovement();
			setDeltaMovement(new Vec3(xCollision ? 0 : v.x, verticalCollision ? 0 : v.y, zCollision ? 0 : v.z));
		}
	}

	/** Collision in the world with the turned box, answered in the local frame; steps up like vanilla's collide. */
	@Unique
	private Vec3 noclip$collide(Direction g, Vec3 delta) {
		Entity self = (Entity) (Object) this;
		AABB box = getBoundingBox();
		Vec3 world = Gravity.toWorld(g, delta);
		List<VoxelShape> entities = level().getEntityCollisions(self, box.expandTowards(world));
		Vec3 plain = Gravity.toLocal(g, Entity.collideBoundingBox(self, world, box, level(), entities));
		boolean landed = delta.y < 0 && plain.y != delta.y;
		boolean blocked = plain.x != delta.x || plain.z != delta.z;
		float step = maxUpStep();
		if (step <= 0 || !blocked || !(landed || onGround())) return plain;
		// Up by the step, across, then back down onto whatever is there.
		AABB grounded = landed ? box.move(Gravity.toWorld(g, new Vec3(0, plain.y, 0))) : box;
		Vec3 up = Gravity.toLocal(g, Entity.collideBoundingBox(self, Gravity.toWorld(g, new Vec3(0, step, 0)), grounded, level(), entities));
		AABB raised = grounded.move(Gravity.toWorld(g, up));
		Vec3 across = Gravity.toLocal(g, Entity.collideBoundingBox(self, Gravity.toWorld(g, new Vec3(delta.x, 0, delta.z)), raised, level(), entities));
		AABB moved = raised.move(Gravity.toWorld(g, across));
		Vec3 down = Gravity.toLocal(g, Entity.collideBoundingBox(self, Gravity.toWorld(g, new Vec3(0, -up.y, 0)), moved, level(), entities));
		if (across.horizontalDistanceSqr() <= plain.horizontalDistanceSqr()) return plain;
		double fromStart = landed ? plain.y : 0.0;
		return new Vec3(across.x, fromStart + up.y + down.y, across.z);
	}

	@Inject(method = "makeBoundingBox(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/AABB;", at = @At("HEAD"), cancellable = true)
	private void noclip$turnedBox(Vec3 position, CallbackInfoReturnable<AABB> cir) {
		Direction g = noclip$gravity;
		if (g == Direction.DOWN) return;
		cir.setReturnValue(Gravity.box(g, position, dimensions.width(), dimensions.height()));
	}

	@Inject(method = "getEyeY", at = @At("HEAD"), cancellable = true)
	private void noclip$eyeY(CallbackInfoReturnable<Double> cir) {
		Direction g = noclip$gravity;
		if (g == Direction.DOWN) return;
		cir.setReturnValue(getY() + Gravity.toWorld(g, new Vec3(0, eyeHeight, 0)).y);
	}

	@Inject(method = "getEyePosition()Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true)
	private void noclip$eyes(CallbackInfoReturnable<Vec3> cir) {
		Direction g = noclip$gravity;
		if (g == Direction.DOWN) return;
		cir.setReturnValue(position().add(Gravity.toWorld(g, new Vec3(0, eyeHeight, 0))));
	}

	@Inject(method = "getEyePosition(F)Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true)
	private void noclip$eyesLerped(float partialTick, CallbackInfoReturnable<Vec3> cir) {
		Direction g = noclip$gravity;
		if (g == Direction.DOWN) return;
		Vec3 feet = new Vec3(Mth.lerp(partialTick, xo, getX()), Mth.lerp(partialTick, yo, getY()), Mth.lerp(partialTick, zo, getZ()));
		cir.setReturnValue(feet.add(Gravity.toWorld(g, new Vec3(0, eyeHeight, 0))));
	}

	@Inject(method = "calculateViewVector", at = @At("RETURN"), cancellable = true)
	private void noclip$view(float xRot, float yRot, CallbackInfoReturnable<Vec3> cir) {
		Direction g = noclip$gravity;
		if (g == Direction.DOWN) return;
		cir.setReturnValue(Gravity.toWorld(g, cir.getReturnValue()));
	}

	/**
	 * Items, arrows, thrown things and falling blocks fall the zone's way, in world axes (their velocity stays world;
	 * only players turn). Mobs keep vanilla gravity: how they walk in a tilted cave belongs to the entity work.
	 */
	@Inject(method = "applyGravity", at = @At("HEAD"), cancellable = true)
	private void noclip$fallTheZonesWay(CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		if (self instanceof LivingEntity) return;
		GravityZones.Pull pull = GravityZones.at(self.level(), self.position());
		if (pull.normal()) return;
		double g = self.getGravity() * pull.strength();
		if (g != 0.0) {
			Direction d = pull.direction();
			self.setDeltaMovement(self.getDeltaMovement().add(d.getStepX() * g, d.getStepY() * g, d.getStepZ() * g));
		}
		ci.cancel();
	}
}
