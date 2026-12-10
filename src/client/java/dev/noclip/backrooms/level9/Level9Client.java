package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.look.Look;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Level 9's look (docs/5-樓層/016-Level9-黑暗郊區.md 二.2): the fog closes in from the street to the forest and the
 * colour fades with it (Fandom: the fog drains colour from everything, to the eye and in photos). The zone comes from
 * the server (Level9Events.ZONE); both ease over a couple of seconds so walking off the street is not a jump.
 */
public final class Level9Client {
	/** Fog start and end per zone: street, house lots, back band, forest. */
	private static final float[] START = {4, 3, 2, 1}, END = {40, 32, 24, 16};
	private static final Identifier[] FADE = {Level9.id("l9_fade_street"), Level9.id("l9_fade_lots"),
			Level9.id("l9_fade_back"), Level9.id("l9_fade_forest")};
	private static float zone = 0;

	private Level9Client() {
	}

	static float zone(Minecraft client) {
		int target = client.player == null ? 0 : client.player.getAttachedOrElse(Level9Events.ZONE, 0);
		zone += Mth.clamp(target - zone, -0.02F, 0.02F);
		return zone;
	}

	public static void register() {
		Look.registerAirFog("level_9", (camera, fog, nightVision) -> {
			if (nightVision > 0.0F) return;
			float z = zone(Minecraft.getInstance());
			int lo = Mth.floor(z), hi = Math.min(3, lo + 1);
			float t = z - lo;
			fog.environmentalStart = Math.min(fog.environmentalStart, Mth.lerp(t, START[lo], START[hi]));
			fog.environmentalEnd = Math.min(fog.environmentalEnd, Mth.lerp(t, END[lo], END[hi]));
			fog.color.set(0.085F, 0.092F, 0.092F, 1.0F);
		});
		Look.registerScreenPass("level_9", client -> FADE[Mth.clamp(Math.round(zone), 0, 3)]);
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(Level9.id("watch_snow"), Level9Client::snow);
	}

	/** The watch's dark (Level9Watch, stage 100): the screen is snow until it ends — coarse grey static over black. */
	private static void snow(net.minecraft.client.gui.GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null) return;
		long until = client.player.getAttachedOrElse(Level9Watch.Data.SNOW, 0L);
		if (client.level.getGameTime() >= until) return;
		int w = graphics.guiWidth(), h = graphics.guiHeight(), cell = 4;
		graphics.fill(0, 0, w, h, 0xF0000000);
		java.util.Random noise = new java.util.Random(System.nanoTime() / 40_000_000L);
		for (int y = 0; y < h; y += cell) {
			for (int x = 0; x < w; x += cell) {
				int g = noise.nextInt(160);
				graphics.fill(x, y, x + cell, y + cell, 0xB0000000 | g << 16 | g << 8 | g);
			}
		}
	}
}
