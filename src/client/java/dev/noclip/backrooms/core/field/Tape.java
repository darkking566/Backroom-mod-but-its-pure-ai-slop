package dev.noclip.backrooms.core.field;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.noclip.backrooms.BackroomsMod;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

/**
 * Video prototype: F8 records up to 30 seconds of the world (no HUD), F9 plays the last tape back. Kept in memory on
 * this client only; nothing is saved or sent. The playback screen shows what it cost, which is what this is for.
 */
public final class Tape {
	public static final int WIDTH = 320, HEIGHT = 240, FPS = 12, MAX_SECONDS = 30;
	private static final long FRAME_NANOS = 1_000_000_000L / FPS;

	/** One recording: JPEG frames and what recording them cost. */
	public static final class Recording {
		final List<byte[]> frames = new CopyOnWriteArrayList<>();
		final long started = System.nanoTime();
		int fpsBefore, rendered;
		float seconds;
		long captureNanos;
		int captures;

		public int size() {
			return frames.size();
		}

		public long bytes() {
			return frames.stream().mapToLong(f -> f.length).sum();
		}

		public float seconds() {
			return seconds;
		}

		float fpsWhile() {
			return seconds > 0 ? rendered / seconds : 0;
		}

		/** Render-thread time per captured frame (our part: sampling; not the game's own readback). */
		float captureMillis() {
			return captures > 0 ? captureNanos / 1e6F / captures : 0;
		}
	}

	private static final ExecutorService ENCODER = Executors.newSingleThreadExecutor(r -> {
		Thread thread = new Thread(r, "noclip tape encoder");
		thread.setDaemon(true);
		return thread;
	});
	private static KeyMapping record, play;
	private static Recording current, last;
	private static long next;

	private Tape() {
	}

	static void register() {
		KeyMapping.Category category = KeyMapping.Category.register(BackroomsMod.id("tape"));
		record = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.noclip_backrooms.tape_record", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F8, category));
		play = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.noclip_backrooms.tape_play", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F9, category));
		ClientTickEvents.END_CLIENT_TICK.register(Tape::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			current = null;
			last = null;
		});
		HudElementRegistry.addLast(BackroomsMod.id("tape"), (graphics, delta) -> {
			if (current == null) return;
			String text = "● REC " + (int) ((System.nanoTime() - current.started) / 1_000_000_000L) + " / " + MAX_SECONDS;
			graphics.centeredText(Minecraft.getInstance().font, text, graphics.guiWidth() / 2, 6, 0xFFE8302A);
		});
	}

	public static boolean recording() {
		return current != null;
	}

	public static Recording last() {
		return last;
	}

	private static void tick(Minecraft client) {
		while (record.consumeClick()) {
			if (current == null) start(client);
			else stop(client);
		}
		while (play.consumeClick()) {
			if (current != null) stop(client);
			if (last != null && last.size() > 0) client.gui.setScreen(new TapeScreen(last));
			else if (client.player != null) client.player.sendOverlayMessage(Component.translatable("tape.noclip_backrooms.none"));
		}
		if (current != null && System.nanoTime() - current.started >= MAX_SECONDS * 1_000_000_000L) stop(client);
	}

	private static void start(Minecraft client) {
		current = new Recording();
		current.fpsBefore = client.getFps();
		next = current.started;
	}

	private static void stop(Minecraft client) {
		current.seconds = (System.nanoTime() - current.started) / 1e9F;
		last = current;
		current = null;
		if (client.player != null) client.player.sendOverlayMessage(Component.translatable("tape.noclip_backrooms.stopped"));
	}

	/** Called every drawn frame, after the world and before the HUD (mixin GameRendererTape). */
	public static void frame() {
		Recording tape = current;
		if (tape == null) return;
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) return;
		tape.rendered++;
		long now = System.nanoTime();
		if (now < next) return;
		next = Math.max(next + FRAME_NANOS, now);
		// shortcut: reads the whole frame back and samples it on the CPU; scale on the GPU first if the fps cost is too high.
		Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), screen -> {
			long begin = System.nanoTime();
			int[] pixels;
			try (screen) {
				pixels = shrink(screen);
			}
			tape.captureNanos += System.nanoTime() - begin;
			tape.captures++;
			ENCODER.execute(() -> {
				try {
					tape.frames.add(jpeg(pixels));
				} catch (IOException e) {
					LoggerFactory.getLogger(Tape.class).warn("a tape frame could not be encoded", e);
				}
			});
		});
	}

	/** The middle 4:3 of the screen at tape size. */
	private static int[] shrink(NativeImage screen) {
		int w = Math.min(screen.getWidth(), screen.getHeight() * 4 / 3), h = Math.min(screen.getHeight(), screen.getWidth() * 3 / 4);
		int left = (screen.getWidth() - w) / 2, top = (screen.getHeight() - h) / 2;
		int[] out = new int[WIDTH * HEIGHT];
		for (int y = 0; y < HEIGHT; y++) {
			for (int x = 0; x < WIDTH; x++) out[y * WIDTH + x] = screen.getPixel(left + x * w / WIDTH, top + y * h / HEIGHT);
		}
		return out;
	}

	private static byte[] jpeg(int[] pixels) throws IOException {
		BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
		image.setRGB(0, 0, WIDTH, HEIGHT, pixels, 0, WIDTH);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		if (!ImageIO.write(image, "jpg", out)) throw new IOException("no JPEG writer");
		return out.toByteArray();
	}
}
