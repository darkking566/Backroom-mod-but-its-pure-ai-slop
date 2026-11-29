package dev.noclip.backrooms.core.field;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * What the camcorder shows while it records: the 4:3 that goes on the tape (the sides shaded), corner marks, REC, the
 * tape counter, the date and the battery (the camcorder's wear). None of it is on the tape.
 */
final class TapeViewfinder {
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM. d yyyy  h:mm a", Locale.ENGLISH);
	private static final int TEXT = 0xE6F2F0E6, RED = 0xFFE8302A, SHADE = 0x90000000;

	private TapeViewfinder() {
	}

	static void extract(GuiGraphicsExtractor g, float seconds) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.gui.hud.isHidden()) return;
		Font font = client.font;
		int width = g.guiWidth(), height = g.guiHeight();
		int w = Math.min(width, height * 4 / 3), left = (width - w) / 2, right = left + w;
		g.fill(0, 0, left, height, SHADE);
		g.fill(right, 0, width, height, SHADE);

		for (int corner = 0; corner < 4; corner++) {
			boolean east = corner % 2 == 1, south = corner >= 2;
			int x = east ? right - 6 : left + 6, y = south ? height - 6 : 6;
			g.fill(east ? x - 18 : x, south ? y - 1 : y, east ? x : x + 18, south ? y : y + 1, TEXT);
			g.fill(east ? x - 1 : x, south ? y - 18 : y, east ? x : x + 1, south ? y : y + 18, TEXT);
		}

		int rec = right - 14 - font.width("REC");
		if (System.currentTimeMillis() / 700 % 2 == 0) g.text(font, "●", rec - 10, 14, RED, true);
		g.text(font, "REC", rec, 14, TEXT, true);

		String counter = String.format(Locale.ROOT, "SP  0:00:%02d / 0:00:%02d", (int) seconds, TapeData.MAX_SECONDS);
		g.centeredText(font, counter, width / 2, 14, TEXT);
		g.centeredText(font, LocalDateTime.now().format(DATE).toUpperCase(Locale.ROOT), width / 2, 25, TEXT);

		ItemStack camcorder = client.player.getMainHandItem().is(FieldKit.CAMCORDER) ? client.player.getMainHandItem() : client.player.getOffhandItem();
		if (!camcorder.is(FieldKit.CAMCORDER) || camcorder.getMaxDamage() <= 0) return;
		int bars = (int) Math.ceil(4.0 * (camcorder.getMaxDamage() - camcorder.getDamageValue()) / camcorder.getMaxDamage());
		int bx = right - 36, by = 28, colour = bars <= 1 ? RED : TEXT;
		g.fill(bx, by, bx + 22, by + 1, colour);
		g.fill(bx, by + 8, bx + 22, by + 9, colour);
		g.fill(bx, by, bx + 1, by + 9, colour);
		g.fill(bx + 21, by, bx + 22, by + 9, colour);
		g.fill(bx + 22, by + 3, bx + 24, by + 6, colour);
		for (int i = 0; i < bars; i++) g.fill(bx + 2 + i * 5, by + 2, bx + 5 + i * 5, by + 7, colour);
	}
}
