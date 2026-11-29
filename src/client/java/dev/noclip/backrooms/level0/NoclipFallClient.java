package dev.noclip.backrooms.level0;

import dev.noclip.backrooms.BackroomsMod;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;

/**
 * Client-side controller for the noclip fall-into-Backrooms animation:
 * <ol>
 *   <li>0.0–0.28: slammed onto the damp carpet pressed right against the yellow wallpaper wall (tilted ~78° sideways, low eye height, brief black impact fade + thud).</li>
 *   <li>0.28–0.46: groggy head stir off the carpet/wall.</li>
 *   <li>0.46–1.00: slowly pushing up to standing height, straightening roll, turning into the corridor, then unlocking movement.</li>
 * </ol>
 */
public final class NoclipFallClient {
	private static boolean active;
	private static int elapsedTicks;
	private static int durationTicks;
	private static float startYaw;
	private static float endYaw;
	private static float rollSign = 1.0F;
	private static float wallOffsetX;
	private static float wallOffsetZ;

	public record CameraPose(double offsetX, double offsetY, double offsetZ, float yawDeg, float pitchDeg, float rollDeg) {
	}

	/** The thud plays when the animation really starts (after the level has loaded), not when the payload arrives. */
	private static boolean thudPlayed;

	private NoclipFallClient() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(NoclipFallPayload.TYPE, (payload, context) ->
				context.client().execute(() -> onPayload(context.client(), payload)));
		ClientTickEvents.END_CLIENT_TICK.register(NoclipFallClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
		HudElementRegistry.addLast(BackroomsMod.id("noclip_fall_overlay"), NoclipFallClient::extractOverlay);
	}

	public static boolean isLocked() {
		return active;
	}

	private static void onPayload(Minecraft client, NoclipFallPayload payload) {
		if (payload.durationTicks() <= 0) {
			reset();
			return;
		}
		active = true;
		elapsedTicks = 0;
		durationTicks = payload.durationTicks();
		startYaw = payload.startYaw();
		endYaw = payload.endYaw();
		rollSign = payload.rollSign() >= 0.0F ? 1.0F : -1.0F;
		wallOffsetX = payload.wallOffsetX();
		wallOffsetZ = payload.wallOffsetZ();
		thudPlayed = false;
		// Face where the animation ends, so the rotation the client sends the server matches (it still had the
		// overworld's look, which made the server cancel the fall).
		if (client.player != null) {
			client.player.setYRot(endYaw);
			client.player.setXRot(0.0F);
			client.player.yRotO = endYaw;
			client.player.xRotO = 0.0F;
		}
	}

	private static void reset() {
		active = false;
		elapsedTicks = 0;
		durationTicks = 0;
	}

	private static void tick(Minecraft client) {
		if (!active) return;
		LocalPlayer player = client.player;
		if (player == null || client.level == null || !player.isAlive() || player.level().dimension() != Level0.LEVEL_0) {
			reset();
			return;
		}
		if (client.isPaused()) return;
		// Hold the animation while the level is still loading (the block atlas black screen for the new level, the
		// loading-terrain screen): it used to play out behind them and be over before anything could be seen.
		if (dev.noclip.backrooms.core.look.LevelAtlasClient.busy() || client.gui.overlay() != null || client.gui.screen() != null) return;
		if (!thudPlayed) {
			thudPlayed = true;
			client.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.NOCLIP_FALL_THUD, 1.0F, 0.95F));
		}
		elapsedTicks++;
		if (elapsedTicks >= durationTicks) {
			player.setYRot(endYaw);
			player.setXRot(0.0F);
			player.yRotO = endYaw;
			player.xRotO = 0.0F;
			reset();
		}
	}

	/** Computes the interpolated camera pose for the current frame while the fall animation is playing. */
	public static CameraPose sample(float partialTick) {
		float t = Mth.clamp((elapsedTicks + partialTick) / Math.max(1.0F, durationTicks), 0.0F, 1.0F);

		float eyeDrop;
		float roll;
		float wallPress;
		float pitch;

		if (t < 0.28F) {
			// Phase 1: stunned on the carpet, cheek pressed closely against the wall.
			float breathe = Mth.sin(t * 28.0F) * 0.015F;
			float shake = t < 0.09F ? Mth.sin(t * 220.0F) * (1.0F - t / 0.09F) * 4.5F : 0.0F;
			eyeDrop = 1.36F + breathe;
			roll = (78.0F + shake) * rollSign;
			wallPress = 1.0F;
			pitch = 14.0F + shake * 0.5F;
		} else if (t < 0.46F) {
			// Phase 2: groggy head stir, beginning to peel off the carpet/wall.
			float u = smoothstep(0.28F, 0.46F, t);
			eyeDrop = Mth.lerp(u, 1.36F, 1.14F);
			roll = Mth.lerp(u, 78.0F, 56.0F) * rollSign;
			wallPress = Mth.lerp(u, 1.0F, 0.84F);
			pitch = Mth.lerp(u, 14.0F, 10.0F);
		} else {
			// Phase 3: pushing up slowly to standing height with subtle natural weight shift.
			float u = smoothstep(0.46F, 1.0F, t);
			float pushDip = Mth.sin(u * Mth.PI * 2.0F) * (1.0F - u) * 0.06F;
			float pushWobble = Mth.sin(u * Mth.PI * 2.0F) * (1.0F - u) * 4.0F * rollSign;
			eyeDrop = Math.max(0.0F, Mth.lerp(u, 1.14F, 0.0F) + pushDip);
			roll = Mth.lerp(u, 56.0F, 0.0F) * rollSign + pushWobble;
			wallPress = Mth.lerp(u, 0.84F, 0.0F);
			pitch = Mth.lerp(u, 10.0F, 0.0F);
		}

		float yawBlend = smoothstep(0.42F, 0.96F, t);
		float yaw = lerpAngle(startYaw, endYaw, yawBlend);
		return new CameraPose(
				wallOffsetX * wallPress,
				-eyeDrop,
				wallOffsetZ * wallPress,
				yaw,
				pitch,
				roll
		);
	}

	private static void extractOverlay(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (!active) return;
		float partialTick = delta.getGameTimeDeltaPartialTick(true);
		float t = Mth.clamp((elapsedTicks + partialTick) / Math.max(1.0F, durationTicks), 0.0F, 1.0F);

		float darkness = 0.0F;
		if (t < 0.14F) {
			// Brief impact blackout fading open as eyes adjust.
			darkness = 1.0F - smoothstep(0.0F, 0.14F, t);
		} else if (t >= 0.18F && t < 0.30F) {
			// Heavy groggy blink before beginning to stand.
			float b = (t - 0.18F) / 0.12F;
			darkness = Mth.sin(b * Mth.PI) * 0.48F;
		}
		int alpha = Mth.clamp((int) (darkness * 255.0F), 0, 255);
		if (alpha > 2) {
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), alpha << 24);
		}
	}

	private static float smoothstep(float edge0, float edge1, float x) {
		float u = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0F, 1.0F);
		return u * u * (3.0F - 2.0F * u);
	}

	private static float lerpAngle(float fromDeg, float toDeg, float t) {
		float diff = Mth.wrapDegrees(toDeg - fromDeg);
		return fromDeg + diff * t;
	}
}
