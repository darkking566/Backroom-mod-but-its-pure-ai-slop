package dev.noclip.backrooms.level12;

import dev.noclip.backrooms.BackroomsMod;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Display;

/**
 * Level 12's client side (docs/5-樓層/019-Level12-矩陣.md 四.2): when the sitting is done, the edge of sight goes white
 * for a moment. Counted here from the riding itself (the seat is an item display), so nothing needs to be sent.
 */
public final class Level12Client {
	/** How long the white takes to fade, in ticks. */
	static final int FLASH = 40;
	static int sat;
	private static int flash;

	private Level12Client() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(Level12Client::tick);
		HudElementRegistry.addLast(BackroomsMod.id("level12_edge"), (graphics, delta) -> edge(graphics));
	}

	private static void tick(Minecraft client) {
		if (flash > 0) flash--;
		if (client.player == null || client.level == null || !Level12.is(client.level) || !(client.player.getVehicle() instanceof Display.ItemDisplay)) {
			sat = 0;
			return;
		}
		if (++sat == Level12Escape.SIT) flash = FLASH;
	}

	/** For tests: as if sat for {@code ticks} already. */
	public static void satFor(int ticks) {
		sat = ticks;
	}

	public static float flash() {
		return flash / (float) FLASH;
	}

	private static void edge(GuiGraphicsExtractor g) {
		if (flash <= 0) return;
		float k = flash();
		int w = g.guiWidth(), h = g.guiHeight(), band = Math.max(16, Math.min(w, h) / 5), steps = 12;
		// nested frames of a little white each, thinner and thinner: they pile up toward the edge, with no seams
		int colour = (int) (k * 0.6F * 255 / steps) << 24 | 0xF4F4F1;
		for (int i = 0; i < steps; i++) {
			int d = band * (steps - i) / steps;
			g.fill(0, 0, w, d, colour);
			g.fill(0, h - d, w, h, colour);
			g.fill(0, d, d, h - d, colour);
			g.fill(w - d, d, w, h - d, colour);
		}
	}
}
