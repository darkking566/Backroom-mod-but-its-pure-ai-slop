package dev.noclip.backrooms.core.field;

import com.mojang.blaze3d.platform.NativeImage;
import dev.noclip.backrooms.BackroomsMod;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.LoggerFactory;

/**
 * The camcorder's client side: while the server says to (core.field.Tapes), records the world (no HUD) and the sounds
 * heard, then sends the tape up; and shows a tape sent down to watch.
 */
public final class Tape {
	private static final long FRAME_NANOS = 1_000_000_000L / TapeData.FPS;
	/** Ticks after the stop for the last frames to be read back before the tape is put together. */
	private static final int SETTLE_TICKS = 10;

	private static final class Recording {
		final UUID id;
		final List<byte[]> frames = new CopyOnWriteArrayList<>();
		final List<TapeData.Cue> cues = new ArrayList<>();
		final long started = System.nanoTime();
		float seconds;

		Recording(UUID id) {
			this.id = id;
		}
	}

	private static final ExecutorService ENCODER = Executors.newSingleThreadExecutor(r -> {
		Thread thread = new Thread(r, "noclip tape encoder");
		thread.setDaemon(true);
		return thread;
	});
	private static Recording current, finishing;
	private static int settle;
	private static long next;
	private static boolean listening;
	private static UUID watching;
	private static TapeData.Assembly download;

	private Tape() {
	}

	static void register() {
		TapeViewfinder.register();
		ClientPlayNetworking.registerGlobalReceiver(TapePayloads.Record.TYPE, (payload, context) -> {
			if (payload.on()) start(context.client(), payload.tape());
			else stop(payload.tape());
		});
		ClientPlayNetworking.registerGlobalReceiver(TapePayloads.Chunk.TYPE, (payload, context) -> receive(context.client(), payload));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (finishing != null && --settle <= 0) send(client);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			current = null;
			finishing = null;
			download = null;
		});
		HudElementRegistry.addLast(BackroomsMod.id("tape"), (graphics, delta) -> {
			if (TapeViewfinder.raised()) TapeViewfinder.extract(graphics, current == null ? 0 : (System.nanoTime() - current.started) / 1e9F);
		});
	}

	public static boolean recording() {
		return current != null;
	}

	private static void heard(SoundInstance sound, WeighedSoundEvents events, float range) {
		Recording tape = current;
		SoundSource source = sound.getSource();
		if (tape == null || tape.cues.size() >= TapeData.MAX_CUES || source == SoundSource.MUSIC || source == SoundSource.UI) return;
		Vector3f at = new Vector3f((float) sound.getX(), (float) sound.getY(), (float) sound.getZ());
		if (!sound.isRelative()) {
			var camera = Minecraft.getInstance().gameRenderer.mainCamera();
			at.set((float) (sound.getX() - camera.position().x), (float) (sound.getY() - camera.position().y), (float) (sound.getZ() - camera.position().z));
			new Quaternionf(camera.rotation()).conjugate().transform(at);
		}
		// shortcut: a loop already running when recording starts is not on the tape, and one on it plays once through.
		tape.cues.add(new TapeData.Cue((System.nanoTime() - tape.started) / 1e9F, sound.getIdentifier(), source, sound.getVolume(), sound.getPitch(),
				at.x, at.y, at.z, sound.getAttenuation() == SoundInstance.Attenuation.LINEAR));
	}

	private static void start(Minecraft client, UUID id) {
		if (finishing != null) send(client);
		if (!listening) {
			client.getSoundManager().addListener(Tape::heard);
			listening = true;
		}
		current = new Recording(id);
		next = current.started;
	}

	private static void stop(UUID id) {
		if (current == null || !current.id.equals(id)) return;
		current.seconds = Math.min(TapeData.MAX_SECONDS, (System.nanoTime() - current.started) / 1e9F);
		finishing = current;
		current = null;
		settle = SETTLE_TICKS;
	}

	/** Puts the stopped tape together off the render thread and sends it up in pieces. */
	private static void send(Minecraft client) {
		Recording tape = finishing;
		finishing = null;
		ENCODER.execute(() -> {
			if (tape.frames.isEmpty()) return;
			try {
				byte[] bytes = new TapeData(tape.seconds, tape.frames, tape.cues).encode();
				client.execute(() -> {
					if (client.getConnection() == null || !ClientPlayNetworking.canSend(TapePayloads.Chunk.TYPE)) return;
					int total = TapeData.chunks(bytes);
					for (int i = 0; i < total; i++) ClientPlayNetworking.send(new TapePayloads.Chunk(tape.id, i, total, TapeData.chunk(bytes, i)));
				});
			} catch (IOException e) {
				LoggerFactory.getLogger(Tape.class).warn("a tape could not be put together", e);
			}
		});
	}

	private static void receive(Minecraft client, TapePayloads.Chunk chunk) {
		if (chunk.index() == 0) {
			watching = chunk.tape();
			download = new TapeData.Assembly();
		}
		if (download == null || !chunk.tape().equals(watching)) return;
		try {
			byte[] bytes = download.add(chunk.index(), chunk.total(), chunk.data());
			if (bytes == null) return;
			download = null;
			TapeData tape = TapeData.decode(bytes);
			var tag = tag(client, chunk.tape());
			String level = tag == null ? "" : tag.getStringOr("level", "");
			if (PhotoImage.testCard(level, dev.noclip.backrooms.core.BackroomsDimensions.key(client.level))) tape = testCard(tape);
			client.gui.setScreen(new TapeScreen(tape, label(tag)));
		} catch (IOException e) {
			download = null;
			LoggerFactory.getLogger(Tape.class).warn("a tape sent down could not be read", e);
		}
	}

	/** The data of the cassette in hand with this tape on it, or null. */
	private static net.minecraft.nbt.@org.jspecify.annotations.Nullable CompoundTag tag(Minecraft client, UUID id) {
		if (client.player == null) return null;
		for (ItemStack stack : new ItemStack[] {client.player.getMainHandItem(), client.player.getOffhandItem()}) {
			CustomData data = stack.get(DataComponents.CUSTOM_DATA);
			if (data == null) continue;
			var tag = data.copyTag();
			if (tag.getStringOr("tape", "").equals(id.toString())) return tag;
		}
		return null;
	}

	/** What is written on the cassette: where and when. */
	private static String label(net.minecraft.nbt.@org.jspecify.annotations.Nullable CompoundTag tag) {
		if (tag == null) return "M.E.G.";
		String level = tag.getStringOr("level", "");
		if (PhotoImage.testCard(level, null)) return "[NULL]";
		return "M.E.G.  LEVEL " + (level.isEmpty() ? "?" : level) + "  DAY " + tag.getIntOr("day", 0);
	}

	/** A tape from a blank level, played anywhere else: the test card the whole way, and its tone. */
	private static TapeData testCard(TapeData tape) throws IOException {
		byte[] pixels = PhotoImage.bars();
		int[] rgb = new int[TapeData.WIDTH * TapeData.HEIGHT];
		for (int y = 0; y < TapeData.HEIGHT; y++) {
			for (int x = 0; x < TapeData.WIDTH; x++) {
				int i = ((y * PhotoImage.HEIGHT / TapeData.HEIGHT) * PhotoImage.WIDTH + x * PhotoImage.WIDTH / TapeData.WIDTH) * 3;
				int l = pixels[i] & 255;
				rgb[y * TapeData.WIDTH + x] = l << 16 | l << 8 | l;
			}
		}
		byte[] card = jpeg(rgb);
		List<byte[]> frames = new ArrayList<>();
		for (int i = 0; i < tape.frames().size(); i++) frames.add(card);
		List<TapeData.Cue> cues = new ArrayList<>();
		for (float at = 0; at < tape.seconds(); at += TONE_SECONDS) {
			cues.add(new TapeData.Cue(at, BackroomsMod.id("field.test_tone"), SoundSource.AMBIENT, 0.6F, 1.0F, 0, 0, 0, false));
		}
		return new TapeData(tape.seconds(), frames, cues);
	}

	/** How long the test tone sound runs (tools/make_level12_audio.py). */
	private static final float TONE_SECONDS = 8;

	/** White and grain, a fresh speckle each frame: what a blank level gives the camcorder. */
	private static int[] snow(long seed) {
		java.util.Random random = new java.util.Random(seed);
		int[] out = new int[TapeData.WIDTH * TapeData.HEIGHT];
		for (int i = 0; i < out.length; i++) {
			int l = 225 + random.nextInt(31) - (random.nextInt(25) == 0 ? 60 : 0);
			out[i] = l << 16 | l << 8 | l;
		}
		return out;
	}

	/** Called every drawn frame, after the world and before the HUD (mixin GameRendererTape). */
	public static void frame() {
		Recording tape = current;
		if (tape == null) return;
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) return;
		long now = System.nanoTime();
		if (now < next || tape.frames.size() >= TapeData.MAX_SECONDS * TapeData.FPS) return;
		next = Math.max(next + FRAME_NANOS, now);
		if (PhotoImage.blank(client.level)) {
			int[] pixels = snow(now);
			ENCODER.execute(() -> {
				try {
					byte[] frame = jpeg(pixels);
					if (frame.length <= TapeData.MAX_FRAME) tape.frames.add(frame);
				} catch (IOException e) {
					LoggerFactory.getLogger(Tape.class).warn("a tape frame could not be encoded", e);
				}
			});
			return;
		}
		// shortcut: reads the whole frame back and samples it on the CPU; scale on the GPU first if the fps cost is too high.
		Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), screen -> {
			int[] pixels;
			try (screen) {
				pixels = shrink(screen);
			}
			ENCODER.execute(() -> {
				try {
					byte[] frame = jpeg(pixels);
					if (frame.length <= TapeData.MAX_FRAME) tape.frames.add(frame);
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
		int[] out = new int[TapeData.WIDTH * TapeData.HEIGHT];
		for (int y = 0; y < TapeData.HEIGHT; y++) {
			for (int x = 0; x < TapeData.WIDTH; x++) {
				out[y * TapeData.WIDTH + x] = screen.getPixel(left + x * w / TapeData.WIDTH, top + y * h / TapeData.HEIGHT);
			}
		}
		return out;
	}

	private static byte[] jpeg(int[] pixels) throws IOException {
		BufferedImage image = new BufferedImage(TapeData.WIDTH, TapeData.HEIGHT, BufferedImage.TYPE_INT_RGB);
		image.setRGB(0, 0, TapeData.WIDTH, TapeData.HEIGHT, pixels, 0, TapeData.WIDTH);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		if (!ImageIO.write(image, "jpg", out)) throw new IOException("no JPEG writer");
		return out.toByteArray();
	}
}
