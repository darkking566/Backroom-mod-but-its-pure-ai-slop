package dev.noclip.backrooms.core.story;

import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

/**
 * Setting out (the user, 2026-11-29): a new stretch of the level of one's own (fresh ground, the others can follow),
 * or into a stretch a teammate already opened, landing near them. Opened from the assignment board.
 */
public final class DeployScreen extends Screen {
	private static final int W = 260, ROW = 24, MAX_ROWS = 5;
	private final MissionBoardPayload data;
	private final Screen back;
	private int left, top, height;

	public DeployScreen(MissionBoardPayload data, Screen back) {
		super(Component.translatable("ui.noclip_backrooms.mission.deploy_title", data.deployLevel(),
				Component.translatableWithFallback("level.noclip_backrooms." + data.deployLevel(), "")));
		this.data = data;
		this.back = back;
	}

	private List<MissionBoardPayload.OpenStretch> open() {
		return data.open().subList(0, Math.min(MAX_ROWS, data.open().size()));
	}

	@Override
	protected void init() {
		height = 62 + ROW * (1 + Math.max(1, open().size()));
		left = (width - W) / 2;
		top = (super.height - height) / 2;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.fill(left, top, left + W, top + height, 0xFF373737);
		g.fill(left + 1, top + 1, left + W - 1, top + height - 1, 0xFF2B2F36);
		g.text(font, title, left + 10, top + 8, 0xFFFFE07A, true);
		FormattedCharSequence hint = font.split(Component.translatable("ui.noclip_backrooms.mission.deploy_hint"), W - 20).getFirst();
		g.text(font, hint, left + 10, top + 22, 0xFF9AA6B4, false);
		int y = top + 40;
		button(g, left + 10, y, W - 20, 20, 0xFF2E6A96, 0xFF3B85BC, mouseX, mouseY, Component.translatable("ui.noclip_backrooms.mission.deploy_new"));
		y += ROW + 4;
		g.text(font, Component.translatable("ui.noclip_backrooms.mission.deploy_open"), left + 10, y, 0xFFB8C0CC, false);
		y += 12;
		if (open().isEmpty()) {
			g.text(font, Component.translatable("ui.noclip_backrooms.mission.deploy_none"), left + 14, y + 6, 0xFF707A86, false);
		}
		for (MissionBoardPayload.OpenStretch o : open()) {
			Component label = Component.translatable("ui.noclip_backrooms.mission.deploy_join", o.number(), String.join("、", o.players()));
			button(g, left + 10, y, W - 20, 20, 0xFF3C6B3F, 0xFF4E8A52, mouseX, mouseY, label);
			y += ROW;
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x(), my = event.y();
		int y = top + 40;
		if (inside(mx, my, left + 10, y, W - 20, 20)) {
			send("deploy_new", "");
			return true;
		}
		y += ROW + 4 + 12;
		for (MissionBoardPayload.OpenStretch o : open()) {
			if (inside(mx, my, left + 10, y, W - 20, 20)) {
				send("deploy_join", o.path());
				return true;
			}
			y += ROW;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void onClose() {
		if (minecraft != null) minecraft.gui.setScreen(back);
	}

	private void send(String action, String arg) {
		if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
		ClientPlayNetworking.send(new MissionActionPayload(action, arg));
		if (minecraft != null) minecraft.gui.setScreen(null);
	}

	private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, int base, int hover, int mx, int my, Component label) {
		boolean hov = inside(mx, my, x, y, w, h);
		g.fill(x, y, x + w, y + h, 0xFF000000);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, hov ? hover : base);
		g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x44FFFFFF);
		FormattedCharSequence text = font.split(label, w - 8).getFirst();
		g.text(font, text, x + (w - font.width(text)) / 2, y + (h - 7) / 2, 0xFFFFFFFF, false);
	}

	private static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}
}
