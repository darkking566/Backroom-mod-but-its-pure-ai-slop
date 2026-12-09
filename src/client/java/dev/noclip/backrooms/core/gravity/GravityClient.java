package dev.noclip.backrooms.core.gravity;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Client side of six-way gravity (core.gravity.Gravity): copies every player's synced gravity into its entity, and
 * when your own turns, keeps what you were looking at in view and rolls the camera over half a second.
 */
public final class GravityClient {
	private static final long TURN_NANOS = 500_000_000L;

	/** Camera turn in progress: what to rotate by at its start, fading to nothing. */
	private static Quaternionf turnFrom = new Quaternionf();
	private static long turnStart = Long.MIN_VALUE;

	private GravityClient() {
	}

	public static void register() {
		ClientTickEvents.START_CLIENT_TICK.register(GravityClient::sync);
		ClientPlayNetworking.registerGlobalReceiver(GravityZonesPayload.TYPE, (payload, context) -> GravityZones.receive(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> GravityZones.clientLeft());
	}

	private static void sync(Minecraft client) {
		if (client.level == null) {
			turnStart = Long.MIN_VALUE;
			return;
		}
		for (Player player : client.level.players()) {
			Direction synced = player.getAttachedOrElse(Gravity.Synced.DIRECTION, Direction.DOWN);
			Direction current = Gravity.of(player);
			if (synced == current) continue;
			if (player == client.player) turn(player, current, synced);
			else ((GravityHolder) player).noclip$setGravity(synced);
		}
	}

	/** Your own gravity turned: same world velocity, same thing in the middle of the screen, camera rolls over. */
	private static void turn(Player player, Direction from, Direction to) {
		Quaternionf before = view(from, player.getYRot(), player.getXRot());
		Vec3 look = player.calculateViewVector(player.getXRot(), player.getYRot());
		Vec3 velocity = Gravity.toWorld(from, player.getDeltaMovement());
		((GravityHolder) player).noclip$setGravity(to);
		player.setDeltaMovement(Gravity.toLocal(to, velocity));
		Vec3 local = Gravity.toLocal(to, look);
		float pitch = (float) Math.toDegrees(Math.asin(Mth.clamp(-local.y, -1.0, 1.0)));
		// Looking straight along the new up or down leaves no yaw to speak of: keep the old one.
		float yaw = Math.abs(local.y) > 0.999 ? player.getYRot() : (float) Math.toDegrees(Math.atan2(-local.x, local.z));
		player.setYRot(yaw);
		player.setXRot(pitch);
		player.yRotO = yaw;
		player.xRotO = pitch;
		player.setYHeadRot(yaw);
		player.yHeadRotO = yaw;
		player.setYBodyRot(yaw);
		turnFrom = before.mul(view(to, yaw, pitch).invert());
		turnStart = System.nanoTime();
	}

	/** World rotation of a camera with this gravity, yaw and pitch (vanilla's camera rotation, then the frame). */
	private static Quaternionf view(Direction gravity, float yaw, float pitch) {
		Quaternionf local = new Quaternionf().rotationYXZ((float) Math.PI - yaw * Mth.DEG_TO_RAD, -pitch * Mth.DEG_TO_RAD, 0.0F);
		return Gravity.rotation(gravity).mul(local);
	}

	/** What to put in front of the camera's own rotation now: the leftover of a turn, then the gravity frame. */
	public static Quaternionf cameraFrame(Direction gravity) {
		Quaternionf frame = Gravity.rotation(gravity);
		if (turnStart == Long.MIN_VALUE) return frame;
		float t = (System.nanoTime() - turnStart) / (float) TURN_NANOS;
		if (t >= 1.0F) {
			turnStart = Long.MIN_VALUE;
			return frame;
		}
		float eased = t * t * (3.0F - 2.0F * t);
		return new Quaternionf(turnFrom).slerp(new Quaternionf(), eased).mul(frame);
	}

	public static boolean turning() {
		return turnStart != Long.MIN_VALUE;
	}
}
