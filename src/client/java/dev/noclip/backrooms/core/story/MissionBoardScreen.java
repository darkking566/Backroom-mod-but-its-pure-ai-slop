package dev.noclip.backrooms.core.story;

import dev.noclip.backrooms.core.economy.Wallet;
import dev.noclip.backrooms.core.story.MissionSyncPayload.ObjLine;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;

/**
 * M.E.G.'s assignment board (the user, 2026-11-29): only the assignment M.E.G. has given the team, its name, where,
 * what to do and the pay; nothing to choose, reroll or drop. On the left the record: the assignments done by name,
 * the current one, and question marks for what is still to come.
 */
public final class MissionBoardScreen extends Screen {
	private static final int W = 326, H = 230;
	private static final int PANEL = 0xFFC6C6C6, DARK = 0xFF373737, LIGHT = 0xFFFFFFFF, SHADE = 0xFF8B8B8B;
	private static final int TEXT = 0xFF282828, MUTED = 0xFF555555;
	private static final int LIST_W = 104;

	private final MissionBoardPayload data;
	private int left, top;

	public MissionBoardScreen(MissionBoardPayload data) {
		super(Component.translatable("ui.noclip_backrooms.mission.board_title"));
		this.data = data;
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
		Player player = minecraft == null ? null : minecraft.player;
		long wallet = player == null ? 0 : Wallet.of(player);

		bevel(g, left, top, W, H, PANEL, LIGHT, SHADE);
		g.text(font, title, left + 10, top + 8, TEXT, false);
		String walletTxt = Component.translatable("ui.noclip_backrooms.mission.wallet", wallet).getString();
		g.text(font, walletTxt, left + W - 10 - font.width(walletTxt), top + 8, 0xFF6B4C00, false);

		records(g);
		current(g, mouseX, mouseY);
	}

	/** The record: done (by name), the current one, then question marks. */
	private void records(GuiGraphicsExtractor g) {
		int x = left + 10, y = top + 24, h = H - 34;
		g.fill(x, y, x + LIST_W, y + h, SHADE);
		g.fill(x + 1, y + 1, x + LIST_W - 1, y + h - 1, 0xFFB6B6B6);
		g.text(font, Component.translatable("ui.noclip_backrooms.mission.records"), x + 6, y + 5, TEXT, false);
		List<String> done = data.history();
		boolean hasCurrent = data.activeState().hasExploration();
		int row = y + 19;
		for (int i = 0; i < data.total() && row < y + h - 10; i++, row += 17) {
			String label;
			int color;
			if (i < done.size()) {
				label = "✔ " + Component.translatable(done.get(i)).getString();
				color = 0xFF1D6E25;
			} else if (i == done.size() && hasCurrent) {
				g.fill(x + 3, row - 3, x + LIST_W - 3, row + 11, 0xFFE6D58C);
				label = "▶ " + Component.translatable(data.activeState().expTitleKey()).getString();
				color = 0xFF3A2C00;
			} else {
				label = "？？？";
				color = 0xFF707070;
			}
			FormattedCharSequence line = font.split(Component.literal(label), LIST_W - 12).getFirst();
			g.text(font, line, x + 6, row, color, false);
		}
	}

	private void current(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		MissionSyncPayload sync = data.activeState();
		int x = left + 10 + LIST_W + 6, y = top + 24, w = W - 26 - LIST_W, h = H - 34;
		g.fill(x, y, x + w, y + h, 0xFF2B2F36);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF333B45);
		if (!sync.hasExploration()) {
			Component none = data.history().size() >= data.total()
					? Component.translatable("ui.noclip_backrooms.mission.all_done")
					: Component.translatable("ui.noclip_backrooms.mission.none_yet");
			int ty = y + h / 2 - 10;
			for (FormattedCharSequence line : font.split(none, w - 16)) {
				g.text(font, line, x + 8, ty, 0xFFB8C0CC, true);
				ty += 11;
			}
			return;
		}
		g.text(font, Component.translatable("ui.noclip_backrooms.mission.step_of", data.history().size() + 1, data.total()),
				x + 8, y + 7, 0xFF8FA3B8, false);
		// The name, larger.
		String name = Component.translatable(sync.expTitleKey()).getString();
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(x + 8, y + 19);
		pose.scale(1.5F, 1.5F);
		g.text(font, name, 0, 0, sync.expReady() ? 0xFF7BE88C : 0xFFFFE07A, true);
		pose.popMatrix();
		Component where = Component.translatable("ui.noclip_backrooms.mission.location", sync.expLevel(),
				Component.translatableWithFallback("level.noclip_backrooms." + sync.expLevel(), ""));
		g.text(font, where, x + 8, y + 37, 0xFFB8C0CC, false);

		int oy = y + 52;
		for (ObjLine o : sync.expObjectives()) {
			g.fill(x + 6, oy, x + w - 6, oy + 16, o.done() ? 0xFF2E4A33 : 0xFF3D4652);
			g.text(font, o.done() ? "☑" : "☐", x + 10, oy + 4, o.done() ? 0xFF7BE88C : 0xFFD0D6DE, false);
			FormattedCharSequence text = font.split(Component.translatable(o.labelKey()), w - 64).getFirst();
			g.text(font, text, x + 22, oy + 4, o.done() ? 0xFF7BE88C : 0xFFE8E8E8, false);
			String prog = o.progress() + "/" + o.goal();
			g.text(font, prog, x + w - 10 - font.width(prog), oy + 4, o.done() ? 0xFF7BE88C : 0xFFB8C0CC, false);
			oy += 19;
		}
		g.text(font, Component.translatable("ui.noclip_backrooms.mission.reward_xp", sync.expReward()), x + 8, y + h - 52, 0xFFFFDC73, true);
		if (sync.expReady()) {
			for (FormattedCharSequence line : font.split(Component.translatable("ui.noclip_backrooms.mission.ready_home"), w - 16)) {
				g.text(font, line, x + 8, y + h - 36, 0xFF7BE88C, true);
				break;
			}
		} else {
			button(g, x + 8, y + h - 28, 86, 20, 0xFF2E6A96, 0xFF3B85BC, mouseX, mouseY,
					Component.translatable("ui.noclip_backrooms.mission.deploy_btn").getString());
			button(g, x + 100, y + h - 28, 86, 20, 0xFF5D5280, 0xFF7567A3, mouseX, mouseY,
					Component.translatable("ui.noclip_backrooms.mission.camera_btn").getString());
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x(), my = event.y();
		MissionSyncPayload sync = data.activeState();
		int x = left + 10 + LIST_W + 6, y = top + 24, h = H - 34;
		if (sync.hasExploration() && !sync.expReady()) {
			if (inside(mx, my, x + 8, y + h - 28, 86, 20)) {
				// Setting out: a new stretch, or into one a teammate opened.
				if (minecraft != null) {
					minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
					minecraft.gui.setScreen(new DeployScreen(data, this));
				}
				return true;
			}
			if (inside(mx, my, x + 100, y + h - 28, 86, 20)) {
				send("claim_camera", "");
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void send(String action, String arg) {
		if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
		ClientPlayNetworking.send(new MissionActionPayload(action, arg));
	}

	private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, int base, int hover, int mx, int my, String label) {
		boolean hov = inside(mx, my, x, y, w, h);
		g.fill(x, y, x + w, y + h, 0xFF000000);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, hov ? hover : base);
		g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x44FFFFFF);
		g.centeredText(font, label, x + w / 2, y + (h - 7) / 2, 0xFFFFFFFF);
	}

	private static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private static void bevel(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int hi, int lo) {
		g.fill(x, y, x + w, y + h, DARK);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
		g.fill(x + 1, y + 1, x + w - 1, y + 2, hi);
		g.fill(x + 1, y + 1, x + 2, y + h - 1, hi);
		g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, lo);
		g.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, lo);
	}
}
