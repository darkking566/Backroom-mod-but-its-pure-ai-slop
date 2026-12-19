package dev.noclip.backrooms.level13;

import dev.noclip.backrooms.BackroomsMod;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Client-side hooks for Level 13 (docs/5-樓層/019b-Level13-溫水煮青蛙.md 四.1):
 * renders a warm, creeping sepia-amber vignette as domestic apathy climbs above 30.
 */
public final class Level13Client {
	private Level13Client() {
	}

	public static void register() {
		HudElementRegistry.addLast(BackroomsMod.id("level13_apathy_vignette"), (graphics, delta) -> renderVignette(graphics));
	}

	private static void renderVignette(GuiGraphicsExtractor g) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null || !Level13.is(client.level)) return;
		double apathy = Level13Apathy.get(client.player);
		if (apathy < Level13Apathy.THRESHOLD_LETHARGIC) return;

		float k = (float) Math.min(1.0, (apathy - Level13Apathy.THRESHOLD_LETHARGIC) / (Level13Apathy.MAX - Level13Apathy.THRESHOLD_LETHARGIC));
		int w = g.guiWidth(), h = g.guiHeight();
		int band = Math.max(20, Math.min(w, h) / 4);
		int steps = 10;
		int rgb = apathy >= Level13Apathy.THRESHOLD_VANISH ? 0x6A4618 : 0xD8A24A;
		int colour = (int) (k * 0.45F * 255 / steps) << 24 | rgb;
		for (int i = 0; i < steps; i++) {
			int d = band * (steps - i) / steps;
			g.fill(0, 0, w, d, colour);
			g.fill(0, h - d, w, h, colour);
			g.fill(0, d, d, h - d, colour);
			g.fill(w - d, d, w, h - d, colour);
		}
	}
}
