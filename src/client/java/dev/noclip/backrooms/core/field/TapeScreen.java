package dev.noclip.backrooms.core.field;

import com.mojang.blaze3d.platform.NativeImage;
import dev.noclip.backrooms.BackroomsMod;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

/**
 * Watching a tape on an old television with its video recorder under it: a blue screen while the tape threads, the
 * recorder's writing over the picture, the cassette with its two spools, and the transport keys (also Space and the
 * arrows). Drawn here in flat rectangles; no pictures or fonts of anyone else's.
 */
public final class TapeScreen extends Screen {
	private static final Identifier FRAME = BackroomsMod.id("tape/frame");
	/** The blue screen before the picture, and how far a wind key jumps, in seconds. */
	private static final float THREADING = 0.8F, WIND = 5;
	private static final int OSD = 0xFFF2F4EA, VFD = 0xFF6CF0C8, SHELL = 0xFF2B2724, SHELL_LIGHT = 0xFF4A433C,
			SHELL_DARK = 0xFF14120F, DECK = 0xFF1B1B1E, PAPER = 0xFFE6DDBE, INK = 0xFF26324A;
	private static final int DECK_H = 54, BUTTON_W = 22, BUTTON_H = 14;

	private final TapeData tape;
	private final String label;
	private final List<TapeAudio.Replay> playing = new ArrayList<>();
	private TapeAudio.Hiss hiss;
	private DynamicTexture texture;
	private int[] before;
	private int shown = -1, nextCue;
	private float position, threading = THREADING, winding;
	private boolean paused;
	private long last = System.nanoTime();

	/** @param label what is written on the cassette */
	TapeScreen(TapeData tape, String label) {
		super(Component.translatable("tape.noclip_backrooms.title"));
		this.tape = tape;
		this.label = label;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private float length() {
		return Math.max(0.1F, tape.seconds());
	}

	/** Moves the tape on by the time since the last frame, playing the sounds now due. */
	private void advance() {
		long now = System.nanoTime();
		float passed = Math.min(0.25F, (now - last) / 1e9F);
		last = now;
		if (winding != 0) winding = Math.signum(winding) * Math.max(0, Math.abs(winding) - passed);
		if (threading > 0) {
			threading -= passed;
			return;
		}
		if (paused) return;
		position += passed;
		if (position >= length()) {
			position = 0;
			rewound(0);
		}
		while (nextCue < tape.cues().size() && tape.cues().get(nextCue).at() <= position) {
			TapeAudio.Replay replay = new TapeAudio.Replay(tape.cues().get(nextCue++));
			playing.add(replay);
			minecraft.getSoundManager().play(replay);
		}
	}

	/** After a jump: the sounds stop, and those from {@code to} on are still to come. */
	private void rewound(float to) {
		hush();
		nextCue = 0;
		while (nextCue < tape.cues().size() && tape.cues().get(nextCue).at() < to) nextCue++;
	}

	private void wind(float by) {
		position = Math.max(0, Math.min(length() - 0.05F, position + by));
		winding = Math.signum(by) * 0.5F;
		threading = 0;
		rewound(position);
	}

	private void pause() {
		paused = !paused;
		if (paused) hush();
	}

	private void hush() {
		for (TapeAudio.Replay replay : playing) minecraft.getSoundManager().stop(replay);
		playing.clear();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		switch (event.key()) {
			case GLFW.GLFW_KEY_SPACE -> pause();
			case GLFW.GLFW_KEY_LEFT -> wind(-WIND);
			case GLFW.GLFW_KEY_RIGHT -> wind(WIND);
			default -> {
				return super.keyPressed(event);
			}
		}
		return true;
	}

	/** The picture's height: as large as leaves room for the set around it and the recorder under it. */
	private int pictureHeight() {
		return Math.max(60, Math.min(height - DECK_H - 26, (width - 70) * 3 / 4));
	}

	private int deckY() {
		return pictureHeight() + 28;
	}

	/** Left edge of transport key {@code i} of four (rewind, play/pause, forward, eject). */
	private int buttonX(int i) {
		return width / 2 + 38 + i * (BUTTON_W + 3);
	}

	private int buttonY() {
		return deckY() + 26;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		for (int i = 0; i < 4; i++) {
			if (event.x() < buttonX(i) || event.x() >= buttonX(i) + BUTTON_W || event.y() < buttonY() || event.y() >= buttonY() + BUTTON_H) continue;
			if (i == 0) wind(-WIND);
			else if (i == 1) pause();
			else if (i == 2) wind(WIND);
			else onClose();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		advance();
		int frames = tape.frames().size();
		int index = Math.min(frames - 1, (int) (position / length() * frames));
		if (index != shown) load(index);
		int h = pictureHeight(), w = h * 4 / 3;
		int set = w + 16 + 38, left = (width - set) / 2, x = left + 8, y = 14;
		television(g, left, y - 8, set, h + 16, x + w + 8);
		screen(g, x, y, w, h);
		deck(g, deckY(), mouseX, mouseY);
	}

	private void television(GuiGraphicsExtractor g, int x, int y, int w, int h, int panel) {
		rounded(g, x, y, w, h, SHELL);
		g.fill(x + 3, y + 1, x + w - 3, y + 2, SHELL_LIGHT);
		g.fill(x + 3, y + h - 2, x + w - 3, y + h - 1, SHELL_DARK);
		// Two knobs, a speaker grille and the power lamp down the side.
		for (int knob = 0; knob < 2; knob++) {
			int cx = panel + 15, cy = y + 18 + knob * 28;
			disc(g, cx, cy, 10, SHELL_DARK);
			disc(g, cx, cy, 8, 0xFF8C8578);
			g.fill(cx - 1, cy - 8, cx + 1, cy - 1, SHELL_DARK);
		}
		for (int gy = y + 68; gy < y + h - 14; gy += 4) g.fill(panel + 5, gy, panel + 26, gy + 2, SHELL_DARK);
		g.fill(panel + 13, y + h - 9, panel + 18, y + h - 5, 0xFFE8302A);
	}

	private void screen(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x - 3, y - 3, x + w + 3, y + h + 3, SHELL_DARK);
		if (threading > 0 || shown < 0) {
			g.fill(x, y, x + w, y + h, 0xFF1428C8);
		} else {
			g.blit(RenderPipelines.GUI_TEXTURED, FRAME, x, y, 0, 0, w, h, w, h);
		}
		String mode = winding > 0 ? "FF ▶▶" : winding < 0 ? "REW ◀◀" : paused ? "PAUSE ||" : "PLAY ▶";
		// A paused picture's mode blinks, as they did.
		if (!paused || winding != 0 || System.currentTimeMillis() / 500 % 2 == 0) g.text(font, mode, x + 10, y + 9, OSD, true);
		g.text(font, "SP", x + w - 10 - font.width("SP"), y + 9, OSD, true);
		g.text(font, counter(position), x + 10, y + h - 17, OSD, true);
		// The tube's rounded corners.
		int[] cuts = {5, 3, 2, 1, 1};
		for (int i = 0; i < cuts.length; i++) {
			g.fill(x, y + i, x + cuts[i], y + i + 1, SHELL_DARK);
			g.fill(x + w - cuts[i], y + i, x + w, y + i + 1, SHELL_DARK);
			g.fill(x, y + h - 1 - i, x + cuts[i], y + h - i, SHELL_DARK);
			g.fill(x + w - cuts[i], y + h - 1 - i, x + w, y + h - i, SHELL_DARK);
		}
		// A glare on the glass, kept clear of the writing.
		for (int i = 0; i < 3; i++) g.fill(x + w - 46 + i * 8, y + 24 + i * 3, x + w - 10, y + 25 + i * 3, 0x14FFFFFF);
	}

	/** The recorder: the cassette with its label and spools, the counter and the keys. */
	private void deck(GuiGraphicsExtractor g, int y, int mouseX, int mouseY) {
		int x = width / 2 - 150, w = 300;
		rounded(g, x, y, w, DECK_H - 8, DECK);
		g.fill(x + 3, y + 1, x + w - 3, y + 2, 0xFF55555C);

		// Cassette: paper label with the blank tapes' stripes, and the window with the spools.
		int cx = x + 8, cy = y + 4, cw = 172;
		g.fill(cx, cy, cx + cw, cy + 38, 0xFF0C0C0E);
		g.fill(cx + 3, cy + 3, cx + cw - 3, cy + 15, PAPER);
		int[] stripes = {0xFFC8402E, 0xFFE08A2A, 0xFFE8C23A};
		for (int i = 0; i < stripes.length; i++) g.fill(cx + 3, cy + 15 + i, cx + cw - 3, cy + 16 + i, stripes[i]);
		g.text(font, font.plainSubstrByWidth(label, cw - 14), cx + 7, cy + 5, INK, false);
		g.fill(cx + 34, cy + 20, cx + cw - 34, cy + 36, 0xFF2E2A26);
		// The tape moves from the left spool to the right one.
		float played = position / length();
		double turn = position * 4 + (winding != 0 ? System.currentTimeMillis() / 60.0 * Math.signum(winding) : 0);
		spool(g, cx + 48, cy + 28, 8 - Math.round(played * 3), turn);
		spool(g, cx + cw - 48, cy + 28, 5 + Math.round(played * 3), turn);
		g.centeredText(font, "T-30", cx + cw / 2, cy + 24, 0xFF8C8578);

		// The fluorescent counter.
		int vx = x + 186, vw = w - 194;
		g.fill(vx, y + 4, vx + vw, y + 20, 0xFF03140F);
		g.centeredText(font, counter(position) + " / " + counter(length()), vx + vw / 2, y + 8, VFD);

		for (int i = 0; i < 4; i++) {
			int bx = buttonX(i), by = buttonY();
			boolean over = mouseX >= bx && mouseX < bx + BUTTON_W && mouseY >= by && mouseY < by + BUTTON_H;
			g.fill(bx, by, bx + BUTTON_W, by + BUTTON_H, over ? 0xFFD8D2C4 : 0xFFA8A296);
			g.fill(bx, by + BUTTON_H - 2, bx + BUTTON_W, by + BUTTON_H, 0xFF605A50);
			icon(g, i, bx + BUTTON_W / 2, by + 6);
		}
	}

	private void icon(GuiGraphicsExtractor g, int button, int x, int y) {
		int c = SHELL_DARK;
		switch (button) {
			case 0 -> {
				triangle(g, x - 6, y, false, c);
				triangle(g, x, y, false, c);
			}
			case 1 -> {
				if (paused) {
					triangle(g, x - 3, y, true, c);
				} else {
					g.fill(x - 4, y - 4, x - 1, y + 5, c);
					g.fill(x + 2, y - 4, x + 5, y + 5, c);
				}
			}
			case 2 -> {
				triangle(g, x - 6, y, true, c);
				triangle(g, x, y, true, c);
			}
			default -> {
				for (int i = 0; i < 5; i++) g.fill(x - i, y - 4 + i, x + i + 1, y - 3 + i, c);
				g.fill(x - 4, y + 3, x + 5, y + 5, c);
			}
		}
	}

	/** Six wide, nine tall, its left edge at {@code x}. */
	private static void triangle(GuiGraphicsExtractor g, int x, int y, boolean right, int colour) {
		for (int i = 0; i < 6; i++) {
			int half = right ? 4 - i * 4 / 5 : i * 4 / 5;
			g.fill(x + i, y - half, x + i + 1, y + half + 1, colour);
		}
	}

	private static void spool(GuiGraphicsExtractor g, int x, int y, int radius, double turn) {
		disc(g, x, y, radius, 0xFF120D0A);
		disc(g, x, y, 4, 0xFFE8E4D8);
		for (int spoke = 0; spoke < 3; spoke++) {
			double a = turn + spoke * Math.PI * 2 / 3;
			int sx = x + (int) Math.round(Math.cos(a) * 2.5), sy = y + (int) Math.round(Math.sin(a) * 2.5);
			g.fill(sx, sy, sx + 1, sy + 1, 0xFF120D0A);
		}
		g.fill(x, y, x + 1, y + 1, 0xFF120D0A);
	}

	private static void disc(GuiGraphicsExtractor g, int x, int y, int r, int colour) {
		for (int dy = -r; dy <= r; dy++) {
			int half = (int) Math.round(Math.sqrt(r * r - dy * dy));
			g.fill(x - half, y + dy, x + half + 1, y + dy + 1, colour);
		}
	}

	private static void rounded(GuiGraphicsExtractor g, int x, int y, int w, int h, int colour) {
		g.fill(x + 3, y, x + w - 3, y + h, colour);
		g.fill(x + 1, y + 1, x + 3, y + h - 1, colour);
		g.fill(x + w - 3, y + 1, x + w - 1, y + h - 1, colour);
		g.fill(x, y + 3, x + 1, y + h - 3, colour);
		g.fill(x + w - 1, y + 3, x + w, y + h - 3, colour);
	}

	private static String counter(float seconds) {
		return String.format(Locale.ROOT, "0:00:%02d", (int) seconds);
	}

	/** For tests: the hiss is playing, through the muffling filter. */
	public boolean audible() {
		return hiss != null && minecraft.getSoundManager().isActive(hiss) && TapeAudio.filtered();
	}

	/** For tests: where the tape stands, in seconds. */
	public float position() {
		return position;
	}

	@Override
	public void added() {
		super.added();
		TapeAudio.muffle(true);
		hiss = new TapeAudio.Hiss();
		Minecraft.getInstance().getSoundManager().play(hiss);
	}

	/** A frame of someone else's tape: its size is looked at before any of it is decoded. */
	private static BufferedImage picture(byte[] jpeg) throws IOException {
		try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(jpeg))) {
			var readers = ImageIO.getImageReaders(in);
			if (!readers.hasNext()) throw new IOException("not a picture");
			ImageReader reader = readers.next();
			try {
				reader.setInput(in);
				if (reader.getWidth(0) != TapeData.WIDTH || reader.getHeight(0) != TapeData.HEIGHT) throw new IOException("wrong size");
				return reader.read(0);
			} finally {
				reader.dispose();
			}
		}
	}

	private void load(int index) {
		try {
			BufferedImage image = picture(tape.frames().get(index));
			if (texture == null) {
				texture = new DynamicTexture(FRAME::toString, new NativeImage(TapeData.WIDTH, TapeData.HEIGHT, false));
				minecraft.getTextureManager().register(FRAME, texture);
			}
			NativeImage pixels = texture.getPixels();
			int[] raw = image.getRGB(0, 0, TapeData.WIDTH, TapeData.HEIGHT, null, 0, TapeData.WIDTH);
			before = TapeEffect.apply(raw, before, TapeData.WIDTH, TapeData.HEIGHT, index);
			for (int y = 0; y < TapeData.HEIGHT; y++) {
				for (int x = 0; x < TapeData.WIDTH; x++) pixels.setPixel(x, y, before[y * TapeData.WIDTH + x]);
			}
			texture.upload();
			shown = index;
		} catch (IOException | RuntimeException e) {
			LoggerFactory.getLogger(TapeScreen.class).warn("a tape frame could not be read", e);
		}
	}

	@Override
	public void removed() {
		hush();
		if (hiss != null) minecraft.getSoundManager().stop(hiss);
		hiss = null;
		TapeAudio.muffle(false);
		if (texture != null) minecraft.getTextureManager().release(FRAME);
		texture = null;
		shown = -1;
		super.removed();
	}
}
