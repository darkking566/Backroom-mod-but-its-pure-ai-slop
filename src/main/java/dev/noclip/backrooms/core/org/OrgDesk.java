package dev.noclip.backrooms.core.org;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.core.field.Evidence;
import dev.noclip.backrooms.core.field.FieldKit;
import dev.noclip.backrooms.core.trade.ShopOffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * An organization's counter: the screen the player sees (OrgViewPayload) and everything done from it. Joining and
 * leaving, its shop (Backrooms common currency only; favor opens the better lines; trading never adds favor), its board
 * (optional jobs: deliver, photograph, explore), and its intel. Every action is checked again here: the player must
 * still be near where the screen was opened.
 */
public final class OrgDesk {
	/** How far from the person or board the screen was opened at the player may be. */
	private static final double REACH = 8;
	private static final Map<UUID, Session> SESSIONS = ServerState.track(new ConcurrentHashMap<>());

	private record Session(String org, ResourceKey<Level> dimension, BlockPos at) {
	}

	private OrgDesk() {
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(OrgViewPayload.TYPE, OrgViewPayload.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(OrgActionPayload.TYPE, OrgActionPayload.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(OrgActionPayload.TYPE, (payload, context) -> act(context.player(), payload));
	}

	static void open(ServerPlayer player, String org, String tab, BlockPos at) {
		SESSIONS.put(player.getUUID(), new Session(org, player.level().dimension(), at.immutable()));
		send(player, org, tab);
	}

	private static boolean near(ServerPlayer player, String org) {
		Session s = SESSIONS.get(player.getUUID());
		return s != null && s.org().equals(org) && s.dimension().equals(player.level().dimension())
				&& player.blockPosition().closerThan(s.at(), REACH);
	}

	private static void act(ServerPlayer player, OrgActionPayload payload) {
		String org = payload.org();
		if (Orgs.get(org) == null || !near(player, org)) return;
		String tab = switch (payload.action()) {
			case "join", "leave" -> "people";
			case "trade" -> "shop";
			case "take", "drop", "turn_in" -> "board";
			case "tab" -> payload.arg();
			default -> null;
		};
		if (tab == null) return;
		switch (payload.action()) {
			case "join" -> join(player, org);
			case "leave" -> leave(player, org);
			case "trade" -> {
				try {
					trade(player, org, Integer.parseInt(payload.arg()), Math.clamp(payload.times(), 1, 64));
				} catch (NumberFormatException ignored) {
					return;
				}
			}
			case "take" -> take(player, org, payload.arg());
			case "drop" -> Orgs.update(player, s -> s.drop(org, payload.arg()));
			case "turn_in" -> turnIn(player, org, payload.arg());
			default -> {
			}
		}
		send(player, org, tab);
	}

	// ---- The screen ----

	static void send(ServerPlayer player, String orgId, String tab) {
		Organization org = Orgs.get(orgId);
		OrgBook book = Orgs.book();
		OrgStanding s = Orgs.standing(player);
		long now = player.level().getGameTime();
		int favor = s.favor(orgId);
		List<OrgViewPayload.OfferView> offers = new ArrayList<>();
		for (Line line : lines(org)) {
			int price = line.fromPlayer() ? Licenses.sellPrice(player, line.offer().price()) : Licenses.buyPrice(player, line.offer().price());
			offers.add(new OrgViewPayload.OfferView(new ShopOffer(line.goods(), price, line.extra(), line.fromPlayer()),
					line.offer().minFavor(), favor >= line.offer().minFavor()));
		}
		List<OrgViewPayload.JobView> jobs = new ArrayList<>();
		for (Organization.Job job : org.jobs()) {
			OrgStanding.JobState state = s.jobState(org, job, now);
			if (state == OrgStanding.JobState.DONE) continue;
			jobs.add(new OrgViewPayload.JobView(job.id(), job.type().id(), job.target(), job.count(), job.favor(), job.pay(),
					job.minFavor(), state.name(), (int) Math.min(Integer.MAX_VALUE, s.cooldownLeft(org, job, now)), have(player, job)));
		}
		List<String> intel = new ArrayList<>();
		int locked = 0;
		for (Organization.Intel i : org.intel()) {
			if (s.member(orgId) && favor >= i.minFavor()) intel.add("org.noclip_backrooms." + orgId + ".intel." + i.id());
			else locked++;
		}
		String enemy = s.enemyMembership(book, orgId);
		ServerPlayNetworking.send(player, new OrgViewPayload(orgId, tab, org.joinable(), s.member(orgId), s.banned(orgId), favor,
				enemy == null ? "" : enemy, List.copyOf(book.enemiesOf(orgId)), org.license(), org.licenseFavor(), offers, jobs, intel, locked));
	}

	// ---- Joining and leaving ----

	public static boolean join(ServerPlayer player, String org) {
		OrgStanding s = Orgs.standing(player);
		OrgStanding.Join result = s.canJoin(Orgs.book(), org);
		Component name = Component.translatable("org.noclip_backrooms." + org);
		if (result != OrgStanding.Join.OK) {
			Component reason = result == OrgStanding.Join.ENEMY
					? Component.translatable("message.noclip_backrooms.org.join.enemy", name,
							Component.translatable("org.noclip_backrooms." + s.enemyMembership(Orgs.book(), org)))
					: Component.translatable("message.noclip_backrooms.org.join." + result.name().toLowerCase(java.util.Locale.ROOT), name);
			player.sendSystemMessage(reason.copy().withStyle(ChatFormatting.RED));
			return false;
		}
		Orgs.update(player, st -> st.join(Orgs.book(), org));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.4F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.org.joined", name).withStyle(ChatFormatting.GREEN));
		return true;
	}

	public static boolean leave(ServerPlayer player, String org) {
		if (!Orgs.member(player, org)) return false;
		Orgs.update(player, st -> st.leave(Orgs.book(), org));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PUT, SoundSource.PLAYERS, 0.8F, 0.7F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.org.left", Component.translatable("org.noclip_backrooms." + org))
				.withStyle(ChatFormatting.YELLOW));
		return true;
	}

	// ---- The shop ----

	/** A shop line with its items found: everything it sells, then everything it buys (the index the screen sends). */
	private record Line(Organization.Offer offer, ItemStack goods, ItemStack extra, boolean fromPlayer) {
	}

	private static List<Line> lines(Organization org) {
		List<Line> out = new ArrayList<>();
		for (Organization.Offer o : org.sells()) line(o, false, out);
		for (Organization.Offer o : org.buys()) line(o, true, out);
		return out;
	}

	private static void line(Organization.Offer o, boolean fromPlayer, List<Line> out) {
		ItemStack goods = stack(o.item(), o.count());
		if (goods.isEmpty()) return;
		ItemStack extra = o.extraItem().isEmpty() ? ItemStack.EMPTY : stack(o.extraItem(), o.extraCount());
		if (!o.extraItem().isEmpty() && extra.isEmpty()) return;
		out.add(new Line(o, goods, extra, fromPlayer));
	}

	static ItemStack stack(String id, int count) {
		Identifier key = Identifier.tryParse(id);
		Item item = key == null ? null : BuiltInRegistries.ITEM.getOptional(key).orElse(null);
		return item == null ? ItemStack.EMPTY : new ItemStack(item, count);
	}

	public enum Outcome {
		DONE, BANNED, LOCKED, NO_COINS, NO_GOODS, NO_SUCH_OFFER
	}

	static Outcome trade(ServerPlayer player, String orgId, int index, int times) {
		Outcome outcome = tryTrade(player, orgId, index, times);
		if (outcome == Outcome.DONE) {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.5F, 1.2F);
		} else if (outcome != Outcome.NO_SUCH_OFFER) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.org.trade." + outcome.name().toLowerCase(java.util.Locale.ROOT)));
		}
		return outcome;
	}

	private static Outcome tryTrade(ServerPlayer player, String orgId, int index, int times) {
		Organization org = Orgs.get(orgId);
		List<Line> lines = lines(org);
		if (index < 0 || index >= lines.size()) return Outcome.NO_SUCH_OFFER;
		OrgStanding s = Orgs.standing(player);
		if (!s.trades(orgId)) return Outcome.BANNED;
		Line line = lines.get(index);
		if (s.favor(orgId) < line.offer().minFavor()) return Outcome.LOCKED;
		Inventory inventory = player.getInventory();
		if (line.fromPlayer()) {
			int needed = line.goods().getCount() * times;
			if (count(inventory, line.goods().getItem()) < needed) return Outcome.NO_GOODS;
			remove(inventory, line.goods().getItem(), needed);
			Economy.giveCoins(player, Licenses.sellPrice(player, line.offer().price()) * times);
			return Outcome.DONE;
		}
		int extra = line.extra().getCount() * times;
		if (!line.extra().isEmpty() && count(inventory, line.extra().getItem()) < extra) return Outcome.NO_GOODS;
		if (!Economy.takeCoins(inventory, Licenses.buyPrice(player, line.offer().price()) * times)) return Outcome.NO_COINS;
		if (!line.extra().isEmpty()) remove(inventory, line.extra().getItem(), extra);
		for (int i = 0; i < times; i++) {
			ItemStack goods = line.goods().copy();
			if (!inventory.add(goods)) player.drop(goods, false);
		}
		inventory.setChanged();
		return Outcome.DONE;
	}

	private static int count(Inventory inventory, Item item) {
		int total = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) if (inventory.getItem(i).is(item)) total += inventory.getItem(i).getCount();
		return total;
	}

	private static void remove(Inventory inventory, Item item, int amount) {
		for (int i = 0; i < inventory.getContainerSize() && amount > 0; i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.is(item)) continue;
			int take = Math.min(amount, stack.getCount());
			stack.shrink(take);
			amount -= take;
		}
		inventory.setChanged();
	}

	// ---- The board ----

	/** How many of what the job asks for the player carries (photos of its subject, or the item). */
	private static int have(ServerPlayer player, Organization.Job job) {
		return switch (job.type()) {
			case DELIVER -> {
				ItemStack like = stack(job.target(), 1);
				yield like.isEmpty() ? 0 : count(player.getInventory(), like.getItem());
			}
			case PHOTO -> photoSlot(player, job.target()) >= 0 ? 1 : 0;
			case EXPLORE -> 0;
		};
	}

	/** The inventory slot of a photo of {@code subject}, or -1. */
	private static int photoSlot(ServerPlayer player, String subject) {
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.is(FieldKit.PHOTO)) continue;
			CustomData data = stack.get(DataComponents.CUSTOM_DATA);
			if (data != null && subject.equals(data.copyTag().getStringOr("subject", ""))) return i;
		}
		return -1;
	}

	private static void take(ServerPlayer player, String orgId, String jobId) {
		Organization org = Orgs.get(orgId);
		Organization.Job job = org.job(jobId);
		if (job == null) return;
		OrgStanding before = Orgs.standing(player);
		OrgStanding after = before.take(org, job, player.level().getGameTime());
		if (after == before) {
			if (before.taken().size() >= OrgStanding.MAX_TAKEN) {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.org.job.too_many", OrgStanding.MAX_TAKEN).withStyle(ChatFormatting.RED));
			}
			return;
		}
		Orgs.set(player, after);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.org.job.taken", dev.noclip.backrooms.core.floors.Floors.name(job.target()), job.target())
				.withStyle(ChatFormatting.AQUA));
	}

	private static void turnIn(ServerPlayer player, String orgId, String jobId) {
		Organization org = Orgs.get(orgId);
		Organization.Job job = org.job(jobId);
		if (job == null) return;
		long now = player.level().getGameTime();
		OrgStanding s = Orgs.standing(player);
		OrgStanding.JobState state = s.jobState(org, job, now);
		boolean ok = switch (job.type()) {
			case DELIVER -> {
				ItemStack like = stack(job.target(), 1);
				if (state != OrgStanding.JobState.OPEN || like.isEmpty() || count(player.getInventory(), like.getItem()) < job.count()) yield false;
				remove(player.getInventory(), like.getItem(), job.count());
				yield true;
			}
			case PHOTO -> {
				int slot = state == OrgStanding.JobState.OPEN ? photoSlot(player, job.target()) : -1;
				if (slot < 0) yield false;
				ItemStack photo = player.getInventory().getItem(slot).copy();
				player.getInventory().removeItem(slot, 1);
				Evidence.sold(player.level().getServer(), player, photo);
				yield true;
			}
			case EXPLORE -> state == OrgStanding.JobState.READY;
		};
		if (!ok) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.org.job.not_ready"));
			return;
		}
		Orgs.set(player, s.complete(Orgs.book(), org, job, now));
		if (job.pay() > 0) Economy.giveCoins(player, job.pay());
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.PLAYERS, 0.6F, 1.1F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.org.job.done", Component.translatable("org.noclip_backrooms." + orgId),
				job.favor(), job.pay()).withStyle(ChatFormatting.GREEN));
	}
}
