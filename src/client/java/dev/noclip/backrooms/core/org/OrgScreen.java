package dev.noclip.backrooms.core.org;

import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.core.floors.Floors;
import dev.noclip.backrooms.core.trade.ShopOffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * An organization's screen, in four tabs: its people (who they are, where you stand, join or leave, its license), its
 * shop (Backrooms common currency; lines your favor has not opened yet are greyed with the favor they need), its board
 * (optional jobs) and its intel. Every button asks the server, which checks again and sends the screen back.
 */
public final class OrgScreen extends Screen {
	static final String[] TABS = {"people", "shop", "board", "intel"};
	private static final int W = 268, H = 226, ROW = 24, ROWS = 6, LIST_X = 8, LIST_Y = 50, LIST_W = 244;
	private static final int BUTTON_X = 200, BUTTON_W = 40, BUTTON_H = 18, TAB_W = 60, TAB_H = 14;
	private static final int PANEL = 0xFFC6C6C6, DARK = 0xFF373737, LIGHT = 0xFFFFFFFF, SHADE = 0xFF8B8B8B, TEXT = 0xFF404040,
			MUTED = 0xFF5A5A5A, GOLD = 0xFF7A5C00, GREEN = 0xFF1E6B1E, RED = 0xFF8B1E1E;
	private OrgViewPayload view;
	private String tab;
	private int left, top, scroll;
	/** The leave button asks twice. */
	private boolean confirmLeave;

	public OrgScreen(OrgViewPayload view) {
		super(Component.translatable("org.noclip_backrooms." + view.org()));
		this.view = view;
		this.tab = List.of(TABS).contains(view.tab()) ? view.tab() : "people";
	}

	public String org() {
		return view.org();
	}

	public String tab() {
		return tab;
	}

	public OrgViewPayload view() {
		return view;
	}

	/** The server sent the screen again (after an action): keep the tab, keep the scroll where it can be. */
	public void update(OrgViewPayload next) {
		view = next;
		confirmLeave = false;
		scroll = Mth.clamp(scroll, 0, Math.max(0, rows() - ROWS));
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

	private Player player() {
		return minecraft == null ? null : minecraft.player;
	}

	private int coins() {
		Player p = player();
		return p == null ? 0 : Economy.coins(p.getInventory());
	}

	private String key(String suffix) {
		return "org.noclip_backrooms." + view.org() + suffix;
	}

	private int rows() {
		return switch (tab) {
			case "shop" -> view.offers().size();
			case "board" -> view.jobs().size();
			default -> 0;
		};
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		bevel(g, left, top, W, H, PANEL, LIGHT, SHADE);
		g.text(font, title, left + 8, top + 7, TEXT, false);
		Component account = Component.translatable("shop.noclip_backrooms.wallet_coins", coins());
		g.text(font, account, left + W - 8 - font.width(account), top + 7, GOLD, false);
		Component standing = view.banned() ? Component.translatable("ui.noclip_backrooms.org.banned")
				: Component.translatable(view.member() ? "ui.noclip_backrooms.org.member" : "ui.noclip_backrooms.org.outsider")
						.append("  ").append(Component.translatable("ui.noclip_backrooms.org.favor", dev.noclip.backrooms.core.org.Orgs.hearts(view.favor())));
		g.text(font, standing, left + 8, top + 18, view.banned() ? RED : MUTED, false);
		for (int i = 0; i < TABS.length; i++) {
			int tx = left + 8 + i * (TAB_W + 2), ty = top + 30;
			boolean on = TABS[i].equals(tab);
			bevel(g, tx, ty, TAB_W, TAB_H, on ? 0xFFE0E0E0 : (inside(mouseX, mouseY, tx, ty, TAB_W, TAB_H) ? 0xFFD0D0D0 : 0xFFB0B0B0), LIGHT, SHADE);
			Component label = Component.translatable("ui.noclip_backrooms.org.tab." + TABS[i]);
			g.text(font, label, tx + (TAB_W - font.width(label)) / 2, ty + 3, on ? TEXT : MUTED, false);
		}
		switch (tab) {
			case "shop" -> shop(g, mouseX, mouseY);
			case "board" -> board(g, mouseX, mouseY);
			case "intel" -> intel(g);
			default -> people(g, mouseX, mouseY);
		}
	}

	// ---- People ----

	private int textBlock(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
		for (FormattedCharSequence line : font.split(text, width)) {
			g.text(font, line, x, y, color, false);
			y += 10;
		}
		return y;
	}

	private void people(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int x = left + 10, y = top + LIST_Y, w = W - 20;
		y = textBlock(g, Component.translatableWithFallback(key(".about"), ""), x, y, w, TEXT) + 2;
		y = textBlock(g, Component.translatable("ui.noclip_backrooms.org.specialty", Component.translatableWithFallback(key(".specialty"), "-")), x, y, w, MUTED);
		Component enemies = view.enemies().isEmpty() ? Component.translatable("ui.noclip_backrooms.org.no_enemies") : names(view.enemies());
		y = textBlock(g, Component.translatable("ui.noclip_backrooms.org.enemies", enemies), x, y, w, MUTED);
		if (!view.license().isEmpty()) {
			Component license = Component.translatable("license.noclip_backrooms." + view.license());
			y = textBlock(g, Component.translatable("ui.noclip_backrooms.org.license", license, dev.noclip.backrooms.core.org.Orgs.heartsNeeded(view.licenseFavor())), x, y, w, GOLD);
			y = textBlock(g, Component.translatable("license.noclip_backrooms." + view.license() + ".perk"), x + 6, y, w - 6, MUTED);
		}
		y += 4;
		Component note = null;
		if (view.banned()) note = Component.translatable("ui.noclip_backrooms.org.banned_note");
		else if (!view.joinable()) note = Component.translatable("ui.noclip_backrooms.org.not_joinable");
		else if (!view.member() && !view.enemyMember().isEmpty()) {
			note = Component.translatable("ui.noclip_backrooms.org.enemy_note", Component.translatable("org.noclip_backrooms." + view.enemyMember()));
		} else if (view.member()) note = Component.translatable("ui.noclip_backrooms.org.leave_note");
		else note = Component.translatable("ui.noclip_backrooms.org.join_note");
		textBlock(g, note, x, y, w, view.banned() || !view.enemyMember().isEmpty() && !view.member() ? RED : MUTED);
		Button b = peopleButton();
		if (b != null) button(g, b.x, b.y, 80, b.label, b.enabled, mouseX, mouseY);
	}

	private record Button(int x, int y, Component label, boolean enabled, String action) {
	}

	private Button peopleButton() {
		int bx = left + W - 90, by = top + H - 26;
		if (view.banned() || !view.joinable()) return null;
		if (view.member()) {
			return new Button(bx, by, Component.translatable(confirmLeave ? "ui.noclip_backrooms.org.leave_confirm" : "ui.noclip_backrooms.org.leave"), true, "leave");
		}
		return new Button(bx, by, Component.translatable("ui.noclip_backrooms.org.join"), view.enemyMember().isEmpty(), "join");
	}

	private static Component names(List<String> orgs) {
		var out = Component.empty();
		for (int i = 0; i < orgs.size(); i++) {
			if (i > 0) out.append("、");
			out.append(Component.translatable("org.noclip_backrooms." + orgs.get(i)));
		}
		return out;
	}

	// ---- Shop ----

	private boolean affordable(OrgViewPayload.OfferView v) {
		Player player = player();
		if (player == null || !v.open() || view.banned()) return false;
		ShopOffer offer = v.offer();
		if (offer.fromPlayer()) return count(player, offer.goods()) >= offer.goods().getCount();
		if (coins() < offer.price()) return false;
		return offer.extra().isEmpty() || count(player, offer.extra()) >= offer.extra().getCount();
	}

	private static int count(Player player, ItemStack like) {
		int n = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack s = player.getInventory().getItem(i);
			if (s.is(like.getItem())) n += s.getCount();
		}
		return n;
	}

	private void list(GuiGraphicsExtractor g) {
		int lx = left + LIST_X, ly = top + LIST_Y;
		g.fill(lx - 1, ly - 1, lx + LIST_W + 9, ly + ROW * ROWS + 1, SHADE);
		g.fill(lx, ly, lx + LIST_W + 8, ly + ROW * ROWS, 0xFFB0B0B0);
		int max = Math.max(0, rows() - ROWS);
		int sx = lx + LIST_W + 1;
		g.fill(sx, ly + 1, sx + 6, ly + ROW * ROWS - 1, 0xFF5A5A5A);
		int thumb = Math.max(12, ROW * ROWS * ROWS / Math.max(ROWS, rows()));
		int ty = ly + 1 + (max == 0 ? 0 : (ROW * ROWS - 2 - thumb) * scroll / max);
		g.fill(sx + 1, ty, sx + 5, ty + thumb, max == 0 ? 0xFF8B8B8B : 0xFFE0E0E0);
	}

	private void shop(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		list(g);
		int lx = left + LIST_X, ly = top + LIST_Y;
		if (view.banned()) {
			g.text(font, Component.translatable("ui.noclip_backrooms.org.banned_shop"), lx + 6, ly + 8, RED, false);
			return;
		}
		if (view.offers().isEmpty()) g.text(font, Component.translatable("shop.noclip_backrooms.empty"), lx + 6, ly + 8, TEXT, false);
		ItemStack hovered = ItemStack.EMPTY;
		Player player = player();
		for (int row = 0; row < ROWS && scroll + row < view.offers().size(); row++) {
			OrgViewPayload.OfferView v = view.offers().get(scroll + row);
			ShopOffer offer = v.offer();
			int ry = ly + row * ROW;
			boolean ok = affordable(v);
			g.fill(lx + 1, ry + 1, lx + LIST_W - 1, ry + ROW - 1, !v.open() ? 0xFF9C9C9C : row % 2 == 0 ? 0xFFC0C0C0 : 0xFFB8B8B8);
			g.item(offer.goods(), lx + 4, ry + 4);
			g.itemDecorations(font, offer.goods(), lx + 4, ry + 4);
			if (inside(mouseX, mouseY, lx + 4, ry + 4, 16, 16)) hovered = offer.goods();
			g.text(font, font.split(offer.goods().getHoverName(), 108).getFirst(), lx + 24, ry + 3, v.open() ? TEXT : MUTED, false);
			Component detail = !v.open() ? Component.translatable("ui.noclip_backrooms.org.needs_favor", dev.noclip.backrooms.core.org.Orgs.heartsNeeded(v.minFavor()))
					: offer.fromPlayer() ? Component.translatable("shop.noclip_backrooms.have", player == null ? 0 : count(player, offer.goods()))
					: offer.extra().isEmpty() ? Component.empty() : Component.translatable("shop.noclip_backrooms.extra");
			g.text(font, detail, lx + 24, ry + 13, !v.open() ? RED : 0xFF606060, false);
			int priceRight = lx + BUTTON_X - 6;
			Component price = Component.translatable((offer.fromPlayer() ? "shop.noclip_backrooms.earn" : "shop.noclip_backrooms.price") + "_coins", offer.price());
			g.text(font, price, priceRight - font.width(price), ry + 8, offer.fromPlayer() ? GREEN : GOLD, false);
			if (!offer.extra().isEmpty()) {
				int ex = priceRight - font.width(price) - 22;
				g.item(offer.extra(), ex, ry + 4);
				g.itemDecorations(font, offer.extra(), ex, ry + 4);
				if (inside(mouseX, mouseY, ex, ry + 4, 16, 16)) hovered = offer.extra();
			}
			button(g, lx + BUTTON_X, ry + 3, BUTTON_W, Component.translatable(offer.fromPlayer() ? "shop.noclip_backrooms.sell" : "shop.noclip_backrooms.buy"), ok, mouseX, mouseY);
		}
		g.text(font, Component.translatable("ui.noclip_backrooms.org.shop_hint"), left + 8, top + H - 16, MUTED, false);
		if (!hovered.isEmpty()) g.setTooltipForNextFrame(font, hovered, mouseX, mouseY);
	}

	// ---- Board ----

	private Component jobText(OrgViewPayload.JobView j) {
		String own = key(".job." + j.id());
		if (Language.getInstance().has(own)) return Component.translatable(own);
		return switch (j.type()) {
			case "deliver" -> {
				var item = BuiltInRegistries.ITEM.getOptional(Identifier.tryParse(j.target())).orElse(null);
				yield Component.translatable("ui.noclip_backrooms.org.job.deliver", j.count(),
						item == null ? Component.literal(j.target()) : new ItemStack(item).getHoverName());
			}
			case "photo" -> {
				String scene = "scene.noclip_backrooms." + j.target();
				yield Component.translatable("ui.noclip_backrooms.org.job.photo",
						Language.getInstance().has(scene) ? Component.translatable(scene) : Component.translatable("entity.noclip_backrooms." + j.target()));
			}
			default -> Component.translatable("ui.noclip_backrooms.org.job.explore", j.target(), Floors.name(j.target()));
		};
	}

	/** The board button for a job: its label and action, or null for none. */
	private Button jobButton(OrgViewPayload.JobView j, int x, int y) {
		return switch (j.state()) {
			case "OPEN" -> "explore".equals(j.type())
					? new Button(x, y, Component.translatable("ui.noclip_backrooms.org.job.take"), true, "take")
					: new Button(x, y, Component.translatable("ui.noclip_backrooms.org.job.hand_in"), j.have() >= j.count(), "turn_in");
			case "TAKEN" -> new Button(x, y, Component.translatable("ui.noclip_backrooms.org.job.drop"), true, "drop");
			case "READY" -> new Button(x, y, Component.translatable("ui.noclip_backrooms.org.job.report"), true, "turn_in");
			default -> null;
		};
	}

	private void board(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		list(g);
		int lx = left + LIST_X, ly = top + LIST_Y;
		if (view.joinable() && !view.member()) {
			g.text(font, Component.translatable("ui.noclip_backrooms.org.board_members"), lx + 6, ly + 8, MUTED, false);
			return;
		}
		if (view.jobs().isEmpty()) g.text(font, Component.translatable("ui.noclip_backrooms.org.board_empty"), lx + 6, ly + 8, TEXT, false);
		for (int row = 0; row < ROWS && scroll + row < view.jobs().size(); row++) {
			OrgViewPayload.JobView j = view.jobs().get(scroll + row);
			int ry = ly + row * ROW;
			boolean locked = "LOCKED".equals(j.state());
			g.fill(lx + 1, ry + 1, lx + LIST_W - 1, ry + ROW - 1, locked ? 0xFF9C9C9C : row % 2 == 0 ? 0xFFC0C0C0 : 0xFFB8B8B8);
			g.text(font, font.split(jobText(j), BUTTON_X - 10).getFirst(), lx + 4, ry + 3, locked ? MUTED : TEXT, false);
			Component detail = switch (j.state()) {
				case "LOCKED" -> Component.translatable("ui.noclip_backrooms.org.needs_favor", dev.noclip.backrooms.core.org.Orgs.heartsNeeded(j.minFavor()));
				case "COOLDOWN" -> Component.translatable("ui.noclip_backrooms.org.job.cooldown", j.cooldownTicks() / 1200 + 1);
				case "TAKEN" -> Component.translatable("ui.noclip_backrooms.org.job.on_the_way");
				case "READY" -> Component.translatable("ui.noclip_backrooms.org.job.ready");
				default -> j.favor() > 0
						? Component.translatable("ui.noclip_backrooms.org.job.reward", dev.noclip.backrooms.core.org.Orgs.heartsNeeded(j.favor()), j.pay())
						: Component.translatable("shop.noclip_backrooms.earn_coins", j.pay());
			};
			g.text(font, detail, lx + 4, ry + 13, locked || "COOLDOWN".equals(j.state()) ? RED : GREEN, false);
			Button b = jobButton(j, lx + BUTTON_X, ry + 3);
			if (b != null) button(g, b.x, b.y, BUTTON_W, b.label, b.enabled, mouseX, mouseY);
		}
		g.text(font, Component.translatable("ui.noclip_backrooms.org.board_hint"), left + 8, top + H - 16, MUTED, false);
	}

	// ---- Intel ----

	private void intel(GuiGraphicsExtractor g) {
		int x = left + 10, y = top + LIST_Y, w = W - 20;
		if (!view.member()) {
			textBlock(g, Component.translatable("ui.noclip_backrooms.org.intel_members"), x, y, w, MUTED);
			return;
		}
		List<FormattedCharSequence> lines = new ArrayList<>();
		for (String key : view.intel()) {
			lines.addAll(font.split(Component.literal("• ").append(Component.translatable(key)), w));
		}
		if (view.intelLocked() > 0) lines.addAll(font.split(Component.translatable("ui.noclip_backrooms.org.intel_locked", view.intelLocked()), w));
		if (lines.isEmpty()) lines.addAll(font.split(Component.translatable("ui.noclip_backrooms.org.intel_none"), w));
		int max = Math.max(0, lines.size() - 15);
		scroll = Mth.clamp(scroll, 0, max);
		for (int i = scroll; i < lines.size() && y < top + H - 12; i++, y += 10) g.text(font, lines.get(i), x, y, TEXT, false);
	}

	// ---- Input ----

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		int max = "intel".equals(tab) ? 99 : Math.max(0, rows() - ROWS);
		scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, max);
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x(), my = event.y();
		for (int i = 0; i < TABS.length; i++) {
			if (inside(mx, my, left + 8 + i * (TAB_W + 2), top + 30, TAB_W, TAB_H)) {
				tab = TABS[i];
				scroll = 0;
				confirmLeave = false;
				click();
				return true;
			}
		}
		int lx = left + LIST_X, ly = top + LIST_Y;
		switch (tab) {
			case "people" -> {
				Button b = peopleButton();
				if (b != null && b.enabled && inside(mx, my, b.x, b.y, 80, BUTTON_H)) {
					if ("leave".equals(b.action) && !confirmLeave) {
						confirmLeave = true;
					} else {
						send(b.action, "", 1);
					}
					click();
					return true;
				}
			}
			case "shop" -> {
				for (int row = 0; row < ROWS && scroll + row < view.offers().size(); row++) {
					int index = scroll + row;
					if (!inside(mx, my, lx + BUTTON_X, ly + row * ROW + 3, BUTTON_W, BUTTON_H)) continue;
					if (affordable(view.offers().get(index))) {
						send("trade", Integer.toString(index), event.hasShiftDown() ? 8 : 1);
						click();
					}
					return true;
				}
			}
			case "board" -> {
				if (view.joinable() && !view.member()) break;
				for (int row = 0; row < ROWS && scroll + row < view.jobs().size(); row++) {
					OrgViewPayload.JobView j = view.jobs().get(scroll + row);
					Button b = jobButton(j, lx + BUTTON_X, ly + row * ROW + 3);
					if (b == null || !inside(mx, my, b.x, b.y, BUTTON_W, BUTTON_H)) continue;
					if (b.enabled) {
						send(b.action, j.id(), 1);
						click();
					}
					return true;
				}
			}
			default -> {
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	/** Sends an action as a click would; for tests too. */
	public void send(String action, String arg, int times) {
		ClientPlayNetworking.send(new OrgActionPayload(view.org(), action, arg, times));
	}

	private void click() {
		if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
	}

	private void button(GuiGraphicsExtractor g, int x, int y, int w, Component label, boolean ok, int mouseX, int mouseY) {
		boolean over = ok && inside(mouseX, mouseY, x, y, w, BUTTON_H);
		bevel(g, x, y, w, BUTTON_H, ok ? (over ? 0xFFDADADA : 0xFFC6C6C6) : 0xFF9A9A9A, ok ? LIGHT : 0xFFB0B0B0, ok ? SHADE : 0xFF7A7A7A);
		g.text(font, label, x + (w - font.width(label)) / 2, y + 5, ok ? TEXT : 0xFF6A6A6A, false);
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

	static String lower(String s) {
		return s.toLowerCase(Locale.ROOT);
	}
}
