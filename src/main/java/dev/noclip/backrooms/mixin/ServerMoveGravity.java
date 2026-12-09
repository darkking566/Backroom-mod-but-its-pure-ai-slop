package dev.noclip.backrooms.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.noclip.backrooms.core.gravity.Gravity;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The server replays each player move to check it: a turned player's move arrives in world axes, but the player's own
 * move, fall damage, jump and fall reset all think in its local frame (core.gravity.Gravity).
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerMoveGravity {
	@Shadow
	public ServerPlayer player;

	/** Whether this packet's move went up in the player's own frame (vanilla asks the same of world y). */
	@Unique
	private boolean noclip$movedUp;

	@WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
	private void noclip$replayLocal(ServerPlayer player, MoverType type, Vec3 world, Operation<Void> original) {
		Direction g = Gravity.of(player);
		Vec3 local = Gravity.toLocal(g, world);
		noclip$movedUp = local.y > 0.0;
		original.call(player, type, local);
	}

	@WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;doCheckFallDamage(DDDZ)V"))
	private void noclip$fallLocal(ServerPlayer player, double x, double y, double z, boolean onGround, Operation<Void> original) {
		Vec3 local = Gravity.toLocal(Gravity.of(player), new Vec3(x, y, z));
		original.call(player, local.x, local.y, local.z, onGround);
	}

	@WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;resetFallDistance()V"))
	private void noclip$resetIfUpLocally(ServerPlayer player, Operation<Void> original) {
		if (Gravity.of(player) == Direction.DOWN || noclip$movedUp) original.call(player);
	}

	@WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;jumpFromGround()V"))
	private void noclip$jumpOnlyUpright(ServerPlayer player, Operation<Void> original) {
		// shortcut: this runs before the replay, with world y; a turned player's server-side jump (exhaustion, stats) is skipped.
		if (Gravity.of(player) == Direction.DOWN) original.call(player);
	}
}
