package dev.noclip.backrooms.core.field;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import dev.noclip.backrooms.BackroomsMod;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * The camcorder raised (use it; use again to lower it): attack starts and stops recording, the wheel zooms, and a key
 * (G) turns depth of field on, blurring what is not in the middle of the view; it starts off. Another (N) turns night
 * vision on: the dark comes up green, at the cost of the battery (core.field.Tapes); lowering the camcorder turns it
 * off. On screen: the 4:3 that goes on the tape (the sides shaded), corner marks, REC or
 * STBY, the tape counter, the date, the zoom and the battery (the camcorder's wear). None of the writing is on the tape;
 * the zoom and the blur are.
 */
public final class TapeViewfinder {
	public static final float MAX_ZOOM = 6;
	private static final float ZOOM_STEP = 1.25F, ZOOM_SPEED = 1.12F;
	/** A held use key asks again every 4 ticks: asks closer together than this are one press. */
	private static final int HELD_TICKS = 6;
	private static final Identifier FOCUS = BackroomsMod.id("camcorder_dof");
	private static final Identifier NIGHT = BackroomsMod.id("camcorder_night"), NIGHT_SHADERS = BackroomsMod.id("camcorder_night_shaders");
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM. d yyyy  h:mm a", Locale.ENGLISH);
	private static final int TEXT = 0xE6F2F0E6, RED = 0xFFE8302A, SHADE = 0x90000000;

	private static boolean open;
	/** The zoom asked for, and where the lens motor has got to. */
	private static float wanted = 1, zoom = 1;
	private static int ticks, lastUse = -HELD_TICKS;
	private static KeyMapping depthKey, nightKey;
	/** Whether night vision is on; only while raised. */
	private static boolean night;
	/** Whether depth of field is on; kept until the game is closed. */
	private static boolean depth;

	private TapeViewfinder() {
	}

	static void register() {
		Tapes.raise = TapeViewfinder::use;
		ClientTickEvents.END_CLIENT_TICK.register(TapeViewfinder::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			open = false;
			night = false;
		});
	}

	/** The depth of field key, listed with the mod's other keys (core.look.Look registers their category). */
	public static void bindDepthKey(KeyMapping.Category category) {
		depthKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.noclip_backrooms.camcorder_depth", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, category));
	}

	public static void bindNightKey(KeyMapping.Category category) {
		nightKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.noclip_backrooms.camcorder_night", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, category));
	}

	/** Whether the view is through the camcorder with night vision on. */
	public static boolean nightVision(Minecraft client) {
		return night && showing(client);
	}

	private static void setNight(boolean on) {
		if (night == on) return;
		night = on;
		if (ClientPlayNetworking.canSend(TapePayloads.Night.TYPE)) ClientPlayNetworking.send(new TapePayloads.Night(on));
	}

	/** Night vision lifts the lightmap as the potion does (shader packs light the world themselves; the filter does it there). */
	public static void nightLight(LightmapRenderState state) {
		if (nightVision(Minecraft.getInstance())) state.nightVisionEffectIntensity = 1;
	}

	public static boolean depthOfField() {
		return depth;
	}

	private static void use() {
		boolean held = ticks - lastUse < HELD_TICKS;
		lastUse = ticks;
		if (held) return;
		if (open) {
			lower();
		} else {
			open = true;
			wanted = zoom = 1;
		}
	}

	private static void lower() {
		open = false;
		setNight(false);
		if (Tape.recording()) send(false);
	}

	private static void tick(Minecraft client) {
		ticks++;
		// Presses with the camcorder down are used up too, so that none waits for the next time it is raised.
		while (depthKey.consumeClick()) {
			if (open) depth = !depth;
		}
		while (nightKey.consumeClick()) {
			if (open) setNight(!night);
		}
		if (!open) return;
		// Put away, died or gone: the server stops the recording by itself.
		if (client.player == null || !client.player.isAlive() || client.player.isSpectator() || camcorder(client).isEmpty()) {
			open = false;
			night = false; // the server drops it by itself once the camcorder is out of hand
			return;
		}
		zoom = wanted > zoom ? Math.min(wanted, zoom * ZOOM_SPEED) : Math.max(wanted, zoom / ZOOM_SPEED);
	}

	private static ItemStack camcorder(Minecraft client) {
		ItemStack main = client.player.getMainHandItem();
		if (main.is(FieldKit.CAMCORDER)) return main;
		ItemStack off = client.player.getOffhandItem();
		return off.is(FieldKit.CAMCORDER) ? off : ItemStack.EMPTY;
	}

	public static boolean raised() {
		return open;
	}

	/** Whether the view is through the camcorder. */
	public static boolean showing(Minecraft client) {
		return open && client.player != null && client.options.getCameraType().isFirstPerson();
	}

	public static float fovZoom(Minecraft client) {
		return showing(client) ? zoom : 1;
	}

	/** One notch of the wheel. */
	public static void scroll(double wheel) {
		wanted = Mth.clamp(wheel > 0 ? wanted * ZOOM_STEP : wanted / ZOOM_STEP, 1, MAX_ZOOM);
	}

	/** The attack key: record, or stop. */
	public static void shutter() {
		send(!Tape.recording());
	}

	private static void send(boolean on) {
		if (ClientPlayNetworking.canSend(TapePayloads.Toggle.TYPE)) ClientPlayNetworking.send(new TapePayloads.Toggle(on));
	}

	/** Blurs what is nearer or farther than the middle of the view; called with the world drawn and its depth still there. */
	public static void focus(RenderTarget target, GraphicsResourceAllocator resources) {
		Minecraft client = Minecraft.getInstance();
		if (!showing(client)) return;
		if (depth) process(client, FOCUS, target, resources);
		if (night) process(client, dev.noclip.backrooms.core.look.Look.shadersActive() ? NIGHT_SHADERS : NIGHT, target, resources);
	}

	private static void process(Minecraft client, Identifier id, RenderTarget target, GraphicsResourceAllocator resources) {
		PostChain chain = client.getShaderManager().getPostChain(id, LevelTargetBundle.MAIN_TARGETS);
		if (chain != null) chain.process(target, resources);
	}

	static void extract(GuiGraphicsExtractor g, float seconds) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.gui.hud.isHidden()) return;
		boolean recording = Tape.recording();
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

		String state = recording ? "REC" : "STBY";
		int at = right - 14 - font.width(state);
		if (recording && System.currentTimeMillis() / 700 % 2 == 0) g.text(font, "●", at - 10, 14, RED, true);
		g.text(font, state, at, 14, TEXT, true);

		String counter = String.format(Locale.ROOT, "SP  0:00:%02d / 0:00:%02d", recording ? (int) seconds : 0, TapeData.MAX_SECONDS);
		g.centeredText(font, counter, width / 2, 14, TEXT);
		g.centeredText(font, LocalDateTime.now().format(DATE).toUpperCase(Locale.ROOT), width / 2, 25, TEXT);

		String dof = "DOF " + (depth ? "ON" : "OFF") + "  [" + depthKey.getTranslatedKeyMessage().getString() + "]";
		g.text(font, dof, right - 12 - font.width(dof), 42, TEXT, true);
		String nv = "NIGHT " + (night ? "ON" : "OFF") + "  [" + nightKey.getTranslatedKeyMessage().getString() + "]";
		g.text(font, nv, right - 12 - font.width(nv), 53, night ? 0xFF8CFF7A : TEXT, true);

		// The zoom lever's scale, wide to tele, down the left.
		int zx = left + 14, top = height / 2 - 36, length = 72;
		g.text(font, "T", zx - 2, top - 11, TEXT, true);
		g.text(font, "W", zx - 2, top + length + 4, TEXT, true);
		g.fill(zx, top, zx + 1, top + length, TEXT);
		int knob = top + length - Math.round((float) (Math.log(zoom) / Math.log(MAX_ZOOM)) * length);
		g.fill(zx - 4, knob - 1, zx + 5, knob + 1, TEXT);
		g.text(font, String.format(Locale.ROOT, "×%.1f", zoom), zx + 8, knob - 4, TEXT, true);

		Component hint = Component.translatable("tape.noclip_backrooms.hint_" + (recording ? "stop" : "record"));
		g.centeredText(font, hint, width / 2, height - 76, TEXT);

		ItemStack camcorder = camcorder(client);
		if (camcorder.isEmpty() || camcorder.getMaxDamage() <= 0) return;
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
