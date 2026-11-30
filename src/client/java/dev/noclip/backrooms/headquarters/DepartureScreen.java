package dev.noclip.backrooms.headquarters;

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
 * Setting out from a headquarters' transport pad (Departure): a new stretch of the level one came in from, or a stretch
 * a teammate already has open (with who is in it), landing near them. Only the Backrooms' levels are listed.
 */
public final class DepartureScreen extends Screen {
	private static final int W = 280, ROW = 24, MAX_ROWS = 6;
	private final Departure.Show data;

	public DepartureScreen(Departure.Show data) {
		super(Component.translatable("ui.noclip_backrooms.departure.title"));
		this.data = data;
	}

	/** Registers the screen's packet. */
	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Departure.Show.TYPE, (payload, context) ->
				context.client().gui.setScreen(new DepartureScreen(payload)));
	}

	private List<Departure.Stretch> open() {
		return data.open().subList(0, Math.min(MAX_ROWS, data.open().size()));
	}

	private int left, top, boxHeight;
	/** Extra room for the hint when it takes more than one line. */
	private int hintExtra;

	private List<FormattedCharSequence> hint() {
		return font.split(Component.translatable("ui.noclip_backrooms.departure.hint"), W - 20);
	}

	@Override
	protected void init() {
		hintExtra = 10 * (hint().size() - 1);
		boxHeight = 62 + hintExtra + ROW * (1 + Math.max(1, open().size()));
		left = (width - W) / 2;
		top = (height - boxHeight) / 2;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static Component levelName(String level) {
		return Component.translatable("ui.noclip_backrooms.departure.level", level,
				Component.translatableWithFallback("level.noclip_backrooms." + level, ""));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.fill(left, top, left + W, top + boxHeight, 0xFF373737);
		g.fill(left + 1, top + 1, left + W - 1, top + boxHeight - 1, 0xFF2B2F36);
		g.text(font, title, left + 10, top + 8, 0xFFFFE07A, true);
		int line = top + 22;
		for (FormattedCharSequence hint : hint()) {
			g.text(font, hint, left + 10, line, 0xFF9AA6B4, false);
			line += 10;
		}
		int y = top + 40 + hintExtra;
		button(g, left + 10, y, W - 20, 20, 0xFF2E6A96, 0xFF3B85BC, mouseX, mouseY,
				Component.translatable("ui.noclip_backrooms.departure.new", levelName(data.home())));
		y += ROW + 4;
		g.text(font, Component.translatable("ui.noclip_backrooms.departure.open"), left + 10, y, 0xFFB8C0CC, false);
		y += 12;
		if (open().isEmpty()) {
			g.text(font, Component.translatable("ui.noclip_backrooms.departure.none"), left + 14, y + 6, 0xFF707A86, false);
		}
		for (Departure.Stretch s : open()) {
			Component label = Component.translatable("ui.noclip_backrooms.departure.join", levelName(s.level()), s.number(), String.join("、", s.players()));
			button(g, left + 10, y, W - 20, 20, 0xFF3C6B3F, 0xFF4E8A52, mouseX, mouseY, label);
			y += ROW;
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x(), my = event.y();
		int y = top + 40 + hintExtra;
		if (inside(mx, my, left + 10, y, W - 20, 20)) {
			send(data.home(), "");
			return true;
		}
		y += ROW + 4 + 12;
		for (Departure.Stretch s : open()) {
			if (inside(mx, my, left + 10, y, W - 20, 20)) {
				send(s.level(), s.path());
				return true;
			}
			y += ROW;
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void send(String level, String path) {
		if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
		ClientPlayNetworking.send(new Departure.Go(level, path));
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
