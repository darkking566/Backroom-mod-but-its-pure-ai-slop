package dev.noclip.backrooms.level10;

import dev.noclip.backrooms.core.look.Look;
import dev.noclip.backrooms.monsters.fieldworm.FieldWorm;
import dev.noclip.backrooms.monsters.fieldworm.FieldWormModel;
import dev.noclip.backrooms.monsters.fieldworm.FieldWormRenderer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Level 10's client side (docs/5-樓層/017-Level10-豐裕麥田.md 二.2): the worms' look, and the weather the server tells
 * the player of (Level10Micro.WEATHER): a light rain falling round them, a fog closing in off the lakes. Both ease in
 * and out over a few seconds. The grey overcast itself is Look's LEVEL_10 mood.
 */
public final class Level10Client {
	/** The fog's distances when it lies thickest. */
	private static final float FOG_START = 3, FOG_END = 30;
	private static float fog, rain;

	private Level10Client() {
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(FieldWormModel.LAYER, FieldWormModel::layer);
		EntityRendererRegistry.register(FieldWorm.TYPE, FieldWormRenderer::new);
		Look.registerAirFog("level_10", (camera, f, nightVision) -> {
			if (fog <= 0.001F) return;
			float k = fog * (1 - nightVision * 0.6F);
			f.environmentalStart = Mth.lerp(k, f.environmentalStart, Math.min(f.environmentalStart, FOG_START));
			f.environmentalEnd = Mth.lerp(k, f.environmentalEnd, Math.min(f.environmentalEnd, FOG_END));
			f.color.set(Mth.lerp(k, f.color.x(), 0.66F), Mth.lerp(k, f.color.y(), 0.68F), Mth.lerp(k, f.color.z(), 0.68F), 1.0F);
		});
		ClientTickEvents.END_CLIENT_TICK.register(Level10Client::tick);
	}

	private static void tick(Minecraft client) {
		if (client.level == null || client.player == null || !Level10.is(client.level) || client.isPaused()) {
			fog = rain = 0;
			return;
		}
		int bits = client.player.getAttachedOrElse(Level10Micro.WEATHER, 0);
		fog = Mth.approach(fog, (bits & Level10Micro.FOG) != 0 ? 1 : 0, 0.008F);
		rain = Mth.approach(rain, (bits & Level10Micro.RAIN) != 0 ? 1 : 0, 0.02F);
		if (rain <= 0.01F) return;
		// light rain: a few drops a tick falling round the player, a splash where each lands
		RandomSource random = client.level.getRandom();
		int drops = Math.round(rain * 14);
		for (int i = 0; i < drops; i++) {
			double x = client.player.getX() + (random.nextDouble() - 0.5) * 24, z = client.player.getZ() + (random.nextDouble() - 0.5) * 24;
			int top = client.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
			if (top > client.player.getY() + 10) continue;
			client.level.addParticle(ParticleTypes.FALLING_WATER, x, Math.max(top + 1, client.player.getY() + 4 + random.nextDouble() * 6), z, 0, 0, 0);
			if (random.nextInt(3) == 0) client.level.addParticle(ParticleTypes.RAIN, x, top + 0.05, z, 0, 0, 0);
		}
	}

	/** Whether there is any of the weather now (for tests). */
	public static boolean weatherShowing() {
		return fog > 0.001F || rain > 0.01F;
	}
}
