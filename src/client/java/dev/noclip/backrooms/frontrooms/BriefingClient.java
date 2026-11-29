package dev.noclip.backrooms.frontrooms;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.look.LevelAtlasClient;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The first arrival at M.E.G. on screen (frontrooms.Briefing): the glowing door's light fills the screen; once the
 * institute has loaded, it fades away on the commander at his desk. Black bars close in, the player cannot move, the
 * camera stays on him, and his lines come one by one, typed out (jump or click to hurry a line, then to go on). After
 * the last line the bars open and the server is told, which gives the first assignment.
 */
public final class BriefingClient {
	/** Ticks a line stays after it has been typed out, unless the player goes on. */
	private static final int HOLD_TICKS = 70;
	/** Characters typed per tick. */
	private static final float TYPE_SPEED = 1.2F;
	private static final int FADE_IN_TICKS = 40, BARS_TICKS = 16;

	private enum Phase { NONE, DOOR, WAITING, TALK, CLOSING }

	private static Phase phase = Phase.NONE;
	/** 0..1: how white the screen is (the door's light). */
	private static float white, whitePrev;
	private static int ticks;
	private static List<String> lines = List.of();
	private static int line;
	private static float typed;
	private static int held;
	private static Vec3 look = Vec3.ZERO;
	/** The person to keep the camera on (-1: the point {@link #look}), and the name shown over the lines. */
	private static int lookAt = -1;
	private static String speaker = "briefing.noclip_backrooms.speaker";
	/** The fade is to black (woken after dying) rather than to the door's white light. */
	private static boolean dark;
	/** 0..1: how far the black bars are in. */
	private static float bars, barsPrev;

	private BriefingClient() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(BriefingPayload.TYPE, (payload, context) ->
				context.client().execute(() -> onPayload(payload)));
		ClientTickEvents.END_CLIENT_TICK.register(BriefingClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
		HudElementRegistry.addLast(BackroomsMod.id("briefing"), BriefingClient::draw);
	}

	/** Whether the player's movement is held (the door's light, the briefing). */
	public static boolean isLocked() {
		return phase != Phase.NONE && phase != Phase.CLOSING;
	}

	/** Whether the commander is talking (the institute has loaded and the lines are running). */
	public static boolean talking() {
		return phase == Phase.TALK || phase == Phase.WAITING;
	}

	private static void reset() {
		phase = Phase.NONE;
		white = whitePrev = bars = barsPrev = 0;
		lookAt = -1;
		dark = false;
		speaker = "briefing.noclip_backrooms.speaker";
	}

	private static void onPayload(BriefingPayload payload) {
		Minecraft client = Minecraft.getInstance();
		switch (payload.phase()) {
			case "door" -> {
				phase = Phase.DOOR;
				ticks = 0;
				client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BEACON_ACTIVATE, 0.8F, 0.6F));
			}
			case "talk", "talk_dark", "scene" -> {
				lines = payload.lines();
				look = new Vec3(payload.x(), payload.y(), payload.z());
				lookAt = payload.entity();
				speaker = payload.speaker();
				line = 0;
				typed = 0;
				held = 0;
				ticks = 0;
				dark = "talk_dark".equals(payload.phase());
				if ("scene".equals(payload.phase())) {
					// Someone walks up: no fade, the bars close in while they come.
					white = whitePrev = 0;
				} else if (phase != Phase.DOOR) {
					white = whitePrev = 1;
				}
				phase = Phase.WAITING;
			}
			default -> reset();
		}
	}

	private static boolean loading(Minecraft client) {
		return LevelAtlasClient.busy() || client.gui.overlay() != null || client.gui.screen() != null || client.player == null;
	}

	private static void tick(Minecraft client) {
		whitePrev = white;
		barsPrev = bars;
		if (phase == Phase.NONE || client.isPaused()) return;
		LocalPlayer player = client.player;
		switch (phase) {
			case DOOR -> {
				ticks++;
				white = Math.min(1, ticks / (float) Briefing.DOOR_TICKS);
				// The server takes the player through; if nothing comes, give the screen back.
				if (ticks > Briefing.DOOR_TICKS + 20 * 20) reset();
			}
			case WAITING -> {
				white = 1;
				if (!loading(client)) {
					phase = Phase.TALK;
					ticks = 0;
				}
			}
			case TALK -> {
				// Any screen (chat, a menu) holds the briefing where it is.
				if (client.gui.screen() != null) break;
				ticks++;
				white = Math.max(0, 1 - ticks / (float) FADE_IN_TICKS);
				bars = Math.min(1, bars + 1F / BARS_TICKS);
				face(player);
				if (ticks < FADE_IN_TICKS / 2) break;
				String text = text(line);
				boolean go = client.options.keyJump.consumeClick() | client.options.keyAttack.consumeClick()
						| client.options.keyUse.consumeClick();
				if (typed < text.length()) {
					typed = go ? text.length() : typed + TYPE_SPEED;
					if (((int) typed) % 3 == 0) client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.6F, 0.04F));
				} else if (go || ++held >= HOLD_TICKS) {
					line++;
					typed = 0;
					held = 0;
					if (line >= lines.size()) {
						phase = Phase.CLOSING;
						ClientPlayNetworking.send(new BriefingPayload.Done());
					}
				}
			}
			case CLOSING -> {
				white = 0;
				bars = Math.max(0, bars - 1F / BARS_TICKS);
				if (bars <= 0) reset();
			}
			default -> {
			}
		}
	}

	/** Turns the camera toward the commander, smoothly. */
	private static void face(LocalPlayer player) {
		if (player == null) return;
		if (lookAt >= 0 && Minecraft.getInstance().level != null) {
			net.minecraft.world.entity.Entity who = Minecraft.getInstance().level.getEntity(lookAt);
			if (who != null) look = who.getEyePosition();
		}
		Vec3 eye = player.getEyePosition();
		Vec3 d = look.subtract(eye);
		float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
		float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
		float y = player.getYRot() + Mth.wrapDegrees(yaw - player.getYRot()) * 0.25F;
		float p = player.getXRot() + (pitch - player.getXRot()) * 0.25F;
		player.yRotO = player.getYRot();
		player.xRotO = player.getXRot();
		player.setYRot(y);
		player.setXRot(p);
	}

	private static String text(int i) {
		return i < lines.size() ? Component.translatable(lines.get(i)).getString() : "";
	}

	private static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (phase == Phase.NONE) return;
		float pt = delta.getGameTimeDeltaPartialTick(true);
		int w = g.guiWidth(), h = g.guiHeight();
		float b = Mth.lerp(pt, barsPrev, bars);
		if (b > 0) {
			int bar = Math.round(h * 0.16F * b);
			g.fill(0, 0, w, bar, 0xFF000000);
			g.fill(0, h - bar, w, h, 0xFF000000);
			if (phase == Phase.TALK && line < lines.size()) {
				Font font = Minecraft.getInstance().font;
				String text = text(line);
				String shown = text.substring(0, Math.min(text.length(), (int) typed));
				int x = Math.max(12, w / 2 - 160);
				int y = h - bar + 6;
				g.text(font, Component.translatable(speaker).withStyle(ChatFormatting.YELLOW), x, y, 0xFFFFFFFF, false);
				int ly = y + 12;
				for (FormattedCharSequence part : font.split(Component.literal(shown), Math.min(320, w - 24))) {
					g.text(font, part, x, ly, 0xFFE8E8E8, false);
					ly += 10;
				}
				if (typed >= text.length()) {
					g.text(font, Component.translatable("briefing.noclip_backrooms.next").withStyle(ChatFormatting.DARK_GRAY),
							w - font.width(Component.translatable("briefing.noclip_backrooms.next")) - 12, h - 12, 0xFFFFFFFF, false);
				}
			}
		}
		float wh = Mth.lerp(pt, whitePrev, white);
		if (wh > 0) {
			// Warm white of the door's light; when waking without the door it reads as a slow return of the light.
			int a = Mth.clamp(Math.round(wh * 255), 0, 255);
			g.fill(0, 0, w, h, (a << 24) | (dark ? 0x000000 : 0xFFF6E8));
		}
	}
}
