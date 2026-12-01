package dev.noclip.backrooms.level5;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

/** Vintage brass-and-mahogany 1-382 elevator floor selector screen for Level 5. */
public final class Level5ElevatorScreen extends Screen {
	private static final int W = 280;
	private static final int H = 224;
	private final BlockPos elevatorPos;
	private final boolean warned13;
	private int selectedDangerFloor = 13;
	private int left, top;

	public Level5ElevatorScreen(BlockPos elevatorPos, boolean warned13) {
		super(Component.translatable("ui.noclip_backrooms.level5.elevator_title"));
		this.elevatorPos = elevatorPos;
		this.warned13 = warned13;
	}

	@Override
	protected void init() {
		left = (width - W) / 2;
		top = (height - H) / 2;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.fill(left, top, left + W, top + H, 0xFF9E7B34);
		g.fill(left + 2, top + 2, left + W - 2, top + H - 2, 0xFF281512);
		g.text(font, title, left + 12, top + 10, 0xFFF2D27A, true);

		// Exit to Level 3
		button(g, left + 12, top + 26, W - 24, 22, 0xFF2E5C45, 0xFF3E7A5C, mouseX, mouseY,
				Component.translatable("ui.noclip_backrooms.level5.elevator_exit_3"));

		// Safe Hotel Floors 1..12 (4x3 brass grid)
		g.text(font, Component.translatable("ui.noclip_backrooms.level5.elevator_safe_label"), left + 12, top + 54, 0xFFD9C79E, false);
		int bw = 60, bh = 20, gap = 5;
		for (int f = 1; f <= 12; f++) {
			int col = (f - 1) % 4;
			int row = (f - 1) / 4;
			int bx = left + 12 + col * (bw + gap);
			int by = top + 66 + row * (bh + 4);
			button(g, bx, by, bw, bh, 0xFF6B4C23, 0xFF946B33, mouseX, mouseY, Component.literal(f + "F"));
		}

		// Forbidden Floors 13..382
		int dy = top + 142;
		g.fill(left + 10, dy - 2, left + W - 10, top + H - 10, 0x44801818);
		g.text(font, Component.translatable("ui.noclip_backrooms.level5.elevator_danger_label"), left + 14, dy + 2, 0xFFFF7A7A, false);

		int sy = dy + 15;
		button(g, left + 14, sy, 32, 18, 0xFF4D2424, 0xFF703434, mouseX, mouseY, Component.literal("-10"));
		button(g, left + 49, sy, 26, 18, 0xFF4D2424, 0xFF703434, mouseX, mouseY, Component.literal("-1"));
		g.fill(left + 79, sy, left + W - 79, sy + 18, 0xFF140909);
		String floorText = selectedDangerFloor + "F";
		g.text(font, floorText, left + (W - font.width(floorText)) / 2, sy + 5, 0xFFFFB0B0, true);
		button(g, left + W - 75, sy, 26, 18, 0xFF4D2424, 0xFF703434, mouseX, mouseY, Component.literal("+1"));
		button(g, left + W - 46, sy, 32, 18, 0xFF4D2424, 0xFF703434, mouseX, mouseY, Component.literal("+10"));

		int py = sy + 22;
		int[] presets = {13, 66, 188, 382};
		for (int i = 0; i < presets.length; i++) {
			int px = left + 14 + i * 36;
			button(g, px, py, 33, 16, 0xFF3E1D1D, 0xFF5C2B2B, mouseX, mouseY, Component.literal(presets[i] + "F"));
		}
		Component goLabel = Component.translatable(warned13
				? "ui.noclip_backrooms.level5.elevator_confirm_warned"
				: "ui.noclip_backrooms.level5.elevator_confirm", selectedDangerFloor);
		button(g, left + 162, py - 1, W - 176, 18, 0xFF8C2020, 0xFFB82B2B, mouseX, mouseY, goLabel);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x(), my = event.y();
		if (inside(mx, my, left + 12, top + 26, W - 24, 22)) {
			sendFloor(0);
			return true;
		}
		int bw = 60, bh = 20, gap = 5;
		for (int f = 1; f <= 12; f++) {
			int col = (f - 1) % 4;
			int row = (f - 1) / 4;
			int bx = left + 12 + col * (bw + gap);
			int by = top + 66 + row * (bh + 4);
			if (inside(mx, my, bx, by, bw, bh)) {
				sendFloor(f);
				return true;
			}
		}
		int sy = top + 142 + 15;
		if (inside(mx, my, left + 14, sy, 32, 18)) return stepDanger(-10);
		if (inside(mx, my, left + 49, sy, 26, 18)) return stepDanger(-1);
		if (inside(mx, my, left + W - 75, sy, 26, 18)) return stepDanger(1);
		if (inside(mx, my, left + W - 46, sy, 32, 18)) return stepDanger(10);

		int py = sy + 22;
		int[] presets = {13, 66, 188, 382};
		for (int i = 0; i < presets.length; i++) {
			if (inside(mx, my, left + 14 + i * 36, py, 33, 16)) {
				playClick();
				selectedDangerFloor = presets[i];
				return true;
			}
		}
		if (inside(mx, my, left + 162, py - 1, W - 176, 18)) {
			sendFloor(selectedDangerFloor);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	private boolean stepDanger(int delta) {
		playClick();
		selectedDangerFloor = Math.clamp(selectedDangerFloor + delta, 13, 382);
		return true;
	}

	private void sendFloor(int floor) {
		playClick();
		ClientPlayNetworking.send(new Level5ElevatorPayload.Select(elevatorPos, floor));
		if (minecraft != null) minecraft.gui.setScreen(null);
	}

	private void playClick() {
		if (minecraft != null) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
		}
	}

	private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, int base, int hover, int mx, int my, Component label) {
		boolean hov = inside(mx, my, x, y, w, h);
		g.fill(x, y, x + w, y + h, 0xFF000000);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, hov ? hover : base);
		g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x44FFFFFF);
		FormattedCharSequence text = font.split(label, w - 6).getFirst();
		g.text(font, text, x + (w - font.width(text)) / 2, y + (h - 7) / 2, 0xFFFFFFFF, false);
	}

	private static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}
}
