package dev.noclip.backrooms.skybreak;

import dev.noclip.backrooms.core.look.Look;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * Client visuals for Skybreak: registers the 3D storm-canopy & rainbow god-ray renderer, applies misty cerulean
 * horizon fog that lets distant steel pylons fade naturally while keeping the upper cloud opening crisp, and drifts
 * subtle wind-swept grass motes & sunlit golden pollen across the meadow.
 */
public final class SkybreakClient {
	private static final DustParticleOptions SHADOW_WIND = new DustParticleOptions(0x28564D, 0.55F);
	private static final DustParticleOptions GOLDEN_MOTE = new DustParticleOptions(0xFFF38A, 0.75F);
	private static final DustParticleOptions RAINBOW_GLINT = new DustParticleOptions(0xC9E8FF, 0.65F);

	private SkybreakClient() {
	}

	public static void register() {
		EntityRendererRegistry.register(SkybreakPhenomenonEntity.TYPE, SkybreakPhenomenonRenderer::new);
		Look.registerAirFog("level_skybreak", SkybreakClient::applyHorizonFog);
		ClientTickEvents.END_CLIENT_TICK.register(SkybreakClient::tick);
	}

	private static void applyHorizonFog(Camera camera, FogData fog, float nightVision) {
		// Push fog past the monumental 320-block storm dome & 360-block cloud opening so the sky stays crisp and grand.
		fog.environmentalStart = 420.0F;
		fog.environmentalEnd = 850.0F;
		fog.renderDistanceStart = Math.max(fog.renderDistanceStart, 420.0F);
		fog.renderDistanceEnd = Math.max(fog.renderDistanceEnd, 850.0F);
		fog.skyEnd = Math.max(fog.skyEnd, 850.0F);
		fog.color.set(0.16F, 0.34F, 0.56F, 1.0F);
	}

	private static void tick(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer player = client.player;
		if (level == null || player == null || !Skybreak.is(level) || client.isPaused()) return;
		if (Look.isLitAuditMode()) return;

		RandomSource rng = level.getRandom();
		// Gentle horizontal meadow breeze motes sweeping right-to-left (matching windswept foreground grass)
		for (int i = 0; i < 3; i++) {
			double px = player.getX() + (rng.nextDouble() - 0.5) * 34.0;
			double pz = player.getZ() + (rng.nextDouble() - 0.5) * 34.0;
			double py = SkybreakLayout.GROUND_Y + 1.15 + rng.nextDouble() * 3.8;
			SkybreakLayout.TurfZone zone = SkybreakLayout.turfZone((int) Math.floor(px), (int) Math.floor(pz));
			DustParticleOptions opt = zone == SkybreakLayout.TurfZone.SUNLIT ? GOLDEN_MOTE : SHADOW_WIND;
			level.addParticle(opt, px, py, pz, -0.14 - rng.nextDouble() * 0.08, 0.008, (rng.nextDouble() - 0.5) * 0.03);
		}

		// Luminous sunlit pollen drifting diagonally down inside the golden sunlit meadow patch
		if ((player.tickCount & 1) == 0) {
			for (int i = 0; i < 2; i++) {
				double px = SkybreakLayout.SUN_CENTER_X + (rng.nextDouble() - 0.5) * 56.0;
				double pz = SkybreakLayout.SUN_CENTER_Z + (rng.nextDouble() - 0.5) * 18.0;
				double py = SkybreakLayout.GROUND_Y + 1.5 + rng.nextDouble() * 14.0;
				DustParticleOptions opt = rng.nextBoolean() ? GOLDEN_MOTE : RAINBOW_GLINT;
				level.addParticle(opt, px, py, pz, -0.05, -0.03, 0.0);
			}
		}
	}
}
