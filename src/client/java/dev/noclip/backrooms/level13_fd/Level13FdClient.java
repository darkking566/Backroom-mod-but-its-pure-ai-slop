package dev.noclip.backrooms.level13_fd;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.look.Look;
import dev.noclip.backrooms.monsters.phyllodoce.Phyllodoce;
import dev.noclip.backrooms.monsters.phyllodoce.PhyllodoceModel;
import dev.noclip.backrooms.monsters.phyllodoce.PhyllodoceRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/**
 * Client-side hooks for Level 13_fd ("The Illusion Greenhouse"):
 * erratic orange-dusk air fog, sudden fog-clear during Plan C mirage vistas,
 * mirage &amp; Phyllodoce entity renderers, and claustrophobic green-black/orange HUD veils.
 */
public final class Level13FdClient {
	private Level13FdClient() {
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(PhyllodoceModel.LAYER, PhyllodoceModel::createBodyLayer);
		EntityRendererRegistry.register(Phyllodoce.type(), PhyllodoceRenderer::new);
		EntityRendererRegistry.register(Level13FdMirageEntity.TYPE, Level13FdMirageRenderer::new);

		Look.registerAirFog("level_13_fd", (camera, fog, nightVision) -> {
			Minecraft client = Minecraft.getInstance();
			if (client.player == null) return;
			float orange = Level13FdState.orange(client.player);
			float storm = Level13FdState.storm(client.player);
			float mirage = Level13FdState.illusionIntensity(client.player);

			// Base soft pale-green fog -> erratic deep orange night -> sudden pull-back in mirage
			float r = Mth.lerp(orange, 0.70F, 0.85F) * (1.0F - 0.25F * storm);
			float g = Mth.lerp(orange, 0.76F, 0.42F) * (1.0F - 0.25F * storm);
			float b = Mth.lerp(orange, 0.72F, 0.15F) * (1.0F - 0.25F * storm);
			if (mirage > 0.05F) {
				int vista = Level13FdState.illusionVista(client.player);
				if (vista == Level13FdState.VISTA_ABYSS) {
					r = Mth.lerp(mirage, r, 0.22F);
					g = Mth.lerp(mirage, g, 0.28F);
					b = Mth.lerp(mirage, b, 0.30F);
				} else {
					r = Mth.lerp(mirage, r, 0.16F);
					g = Mth.lerp(mirage, g, 0.28F);
					b = Mth.lerp(mirage, b, 0.20F);
				}
			}
			float start = Mth.lerp(mirage, 12.0F - 4.0F * storm, 150.0F);
			float end = Mth.lerp(mirage, 46.0F - 14.0F * storm, 340.0F);
			fog.environmentalStart = Math.max(4.0F, start);
			fog.environmentalEnd = Math.max(20.0F, end);
			fog.color.set(r, g, b, 1.0F);
		});

		HudElementRegistry.addLast(BackroomsMod.id("l13f_overlay"), (graphics, delta) -> renderOverlay(graphics));
	}

	private static void renderOverlay(GuiGraphicsExtractor g) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null || !Level13Fd.is(client.level)) return;
		if (Look.isLitAuditMode()) return;

		int w = g.guiWidth();
		int h = g.guiHeight();
		float orange = Level13FdState.orange(client.player);
		float mirage = Level13FdState.illusionIntensity(client.player);
		float storm = Level13FdState.storm(client.player);

		// Erratic orange dusk warm veil (visible both with and without shader packs)
		if (orange > 0.05F) {
			int a = Mth.clamp(Math.round(orange * 46.0F), 0, 56);
			g.fill(0, 0, w, h, (a << 24) | 0xD96B27);
		}
		// Cool damp storm haze
		if (storm > 0.1F && mirage < 0.2F) {
			int a = Mth.clamp(Math.round(storm * 24.0F), 0, 32);
			g.fill(0, 0, w, h, (a << 24) | 0x48625E);
		}
		// Plan C megalophobia claustrophobic neon-green & black breathing vignette
		if (mirage > 0.04F) {
			float pulse = 0.86F + 0.14F * Mth.sin(client.player.tickCount * 0.08F);
			float k = mirage * pulse;
			int band = Math.max(24, Math.min(w, h) / 3);
			int steps = 10;
			int colBlack = (int) (k * 0.62F * 255 / steps) << 24 | 0x050C08;
			int colGreen = (int) (k * 0.22F * 255 / steps) << 24 | 0x90FF60;
			for (int i = 0; i < steps; i++) {
				int d = band * (steps - i) / steps;
				int c = (i % 3 == 0) ? colGreen : colBlack;
				g.fill(0, 0, w, d, c);
				g.fill(0, h - d, w, h, c);
				g.fill(0, d, d, h - d, c);
				g.fill(w - d, d, w, h - d, c);
			}
		}
	}
}
