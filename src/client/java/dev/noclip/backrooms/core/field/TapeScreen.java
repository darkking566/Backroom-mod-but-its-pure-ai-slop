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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.LoggerFactory;

/** Plays a tape in a loop, picture and sound worn as VHS, with what it cost to record underneath. */
public final class TapeScreen extends Screen {
	private static final Identifier FRAME = BackroomsMod.id("tape/frame");
	private final Tape.Recording tape;
	private final long opened = System.nanoTime();
	private final List<TapeAudio.Replay> playing = new ArrayList<>();
	private TapeAudio.Hiss hiss;
	private DynamicTexture texture;
	private int[] before;
	private int shown = -1, nextCue;
	private float at;

	TapeScreen(Tape.Recording tape) {
		super(Component.translatable("tape.noclip_backrooms.title"));
		this.tape = tape;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		int frames = tape.size();
		if (frames == 0) return;
		float seconds = Math.max(0.1F, tape.seconds());
		float now = (System.nanoTime() - opened) / 1e9F % seconds;
		int index = (int) (now / seconds * frames) % frames;
		if (index != shown) load(index);
		sound(now);
		int h = Math.max(1, Math.min(height - 40, (width - 20) * 3 / 4)), w = h * 4 / 3;
		int x = (width - w) / 2, y = 6;
		g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFF000000);
		if (shown >= 0) g.blit(RenderPipelines.GUI_TEXTURED, FRAME, x, y, 0, 0, w, h, w, h);
		g.text(font, "PLAY \u25B6", x + 10, y + 10, 0xE6F2F0E6, true);
		g.text(font, String.format(Locale.ROOT, "SP  0:%02d", (int) now), x + 10, y + h - 18, 0xE6F2F0E6, true);
		g.centeredText(font, String.format(Locale.ROOT, "%.1f s   %d frames (%.1f fps)   %d KB", tape.seconds(), frames, frames / seconds, tape.bytes() / 1024),
				width / 2, y + h + 6, 0xFFEDE8DA);
		g.centeredText(font, String.format(Locale.ROOT, "game fps %d -> %.0f   capture %.1f ms", tape.fpsBefore, tape.fpsWhile(), tape.captureMillis()),
				width / 2, y + h + 18, 0xFFEDE8DA);
	}

	/** Plays the sounds due by now; a loop back to the start begins them again. */
	private void sound(float now) {
		if (now < at) {
			hush();
			nextCue = 0;
		}
		at = now;
		while (nextCue < tape.cues.size() && tape.cues.get(nextCue).at() <= now) {
			TapeAudio.Replay replay = new TapeAudio.Replay(tape.cues.get(nextCue++));
			playing.add(replay);
			minecraft.getSoundManager().play(replay);
		}
	}

	private void hush() {
		for (TapeAudio.Replay replay : playing) minecraft.getSoundManager().stop(replay);
		playing.clear();
	}

	/** For tests: the hiss is playing, through the muffling filter. */
	public boolean audible() {
		return hiss != null && minecraft.getSoundManager().isActive(hiss) && TapeAudio.filtered();
	}

	@Override
	public void added() {
		super.added();
		TapeAudio.muffle(true);
		hiss = new TapeAudio.Hiss();
		Minecraft.getInstance().getSoundManager().play(hiss);
	}

	private void load(int index) {
		try {
			BufferedImage image = ImageIO.read(new ByteArrayInputStream(tape.frames.get(index)));
			if (texture == null) {
				texture = new DynamicTexture(FRAME::toString, new NativeImage(Tape.WIDTH, Tape.HEIGHT, false));
				minecraft.getTextureManager().register(FRAME, texture);
			}
			NativeImage pixels = texture.getPixels();
			int[] raw = image.getRGB(0, 0, Tape.WIDTH, Tape.HEIGHT, null, 0, Tape.WIDTH);
			before = TapeEffect.apply(raw, before, Tape.WIDTH, Tape.HEIGHT, index);
			for (int y = 0; y < Tape.HEIGHT; y++) {
				for (int x = 0; x < Tape.WIDTH; x++) pixels.setPixel(x, y, before[y * Tape.WIDTH + x]);
			}
			texture.upload();
			shown = index;
		} catch (IOException e) {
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
