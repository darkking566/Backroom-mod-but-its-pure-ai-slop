package dev.noclip.backrooms.core.trade;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.economy.Wallet;
import dev.noclip.backrooms.core.floors.Floors;
import dev.noclip.backrooms.core.locker.RelayService;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The merchants' shops. Right-click a merchant (a person tagged with a ShopRole) and the server sends their offers;
 * the shop screen asks to trade, and the server checks the player is still at that merchant, has the credits or the
 * goods, and makes the trade. Offers are data: {@code data/noclip_backrooms/shops/<role>.json} with a "sells" list (the
 * merchant sells: item, count, price, an optional "extra" item cost, and an optional "min_floor" tier) and a "buys" list.
 */
public final class Shops {
	private static final Logger LOGGER = LoggerFactory.getLogger("noclip_backrooms/shops");
	/** How near the merchant a player has to stand to trade. */
	private static final double REACH = 8;
	private static final Map<UUID, Long> LAST_OPEN = ServerState.track(new ConcurrentHashMap<>());
	private static Map<ShopRole, List<OfferEntry>> entries;
	/** Per role, what its prices are now for this player, in percent of the usual (a level's shortages; set at start-up). */
	private static final Map<ShopRole, java.util.function.ToIntFunction<ServerPlayer>> MARKUPS = new java.util.concurrent.ConcurrentHashMap<>();
	/** Per role, what a level does instead of opening a shop (e.g. Level 9's A.E.G. quartermaster hands out gear; set at start-up). */
	private static final Map<ShopRole, java.util.function.Consumer<ServerPlayer>> ACTIONS = new java.util.concurrent.ConcurrentHashMap<>();

	private record OfferEntry(ShopOffer offer, int minFloor) {
	}

	public enum Outcome {
		DONE, NO_CREDITS, NO_COINS, NO_GOODS, TOO_FAR, NO_SUCH_OFFER, LOCKED, WING_LOCKED
	}

	private Shops() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(ShopOpenPayload.TYPE, ShopOpenPayload.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ShopTradePayload.TYPE, ShopTradePayload.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ShopTradePayload.TYPE, (payload, context) -> {
			ShopRole role = ShopRole.byId(payload.role());
			if (role != null) trade(context.player(), role, payload.index(), Math.clamp(payload.times(), 1, 64));
		});
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() || hand != InteractionHand.MAIN_HAND || !(entity instanceof Person)) return InteractionResult.PASS;
			ShopRole role = ShopRole.of(entity);
			if (role == null || !(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
			// One click reaches the server twice (with and without the spot clicked on): answer once.
			long now = serverPlayer.level().getGameTime();
			Long last = LAST_OPEN.put(serverPlayer.getUUID(), now);
			if (last != null && now - last < 5 && now >= last) return InteractionResult.SUCCESS;
			if (ACTIONS.containsKey(role)) {
				ACTIONS.get(role).accept(serverPlayer);
			} else if (role == ShopRole.MASTER) {
				// No assignments any more (the user, 2026-11-30): M.E.G.'s people only trade.
				serverPlayer.sendSystemMessage(Component.translatable("message.noclip_backrooms.commander.trade_only"));
			} else if (role == ShopRole.WANDERER && dev.noclip.backrooms.core.story.Wanderer.talk(serverPlayer, (Person) entity)) {
				return InteractionResult.SUCCESS;
			} else if (role == ShopRole.MARTIAL_MASTER) {
				dev.noclip.backrooms.core.org.Licenses.martialMasterTalk(serverPlayer);
			} else {
				if (role == ShopRole.MEDIC) Treatment.offer(serverPlayer);
				if (role == ShopRole.L9_CLINIC) dev.noclip.backrooms.core.sickness.Clinic.offer(serverPlayer);
				if ((role == ShopRole.BUYER || role == ShopRole.BLACK_MARKET) && Appraisal.hasAppraisable(serverPlayer)) {
					Appraisal.offer(serverPlayer);
				}
				if (role == ShopRole.BLACK_MARKET) {
					RelayService.offerBlackMarketExtras(serverPlayer);
				}
				ServerPlayNetworking.send(serverPlayer, new ShopOpenPayload(role.id(), offersFor(serverPlayer, role), coinMerchant(serverPlayer, role)));
			}
			return InteractionResult.SUCCESS;
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(
				Commands.literal("backrooms")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("shop")
								.then(Commands.literal("spawn_black_market").executes(ctx -> {
									ServerPlayer p = ctx.getSource().getPlayerOrException();
									spawnBlackMarket(p.level(), p.getX(), p.getY(), p.getZ());
									return 1;
								})))));
	}

	/** Spawns an underground Backrooms Black Market merchant NPC (floor-tiered hardware & field services). */
	public static Person spawnBlackMarket(ServerLevel level, double x, double y, double z) {
		Person person = People.type(ShopRole.BLACK_MARKET.look()).create(level, EntitySpawnReason.EVENT);
		if (person == null) return null;
		person.snapTo(x, y, z, 0.0F, 0.0F);
		person.setNoAi(true);
		person.setInvulnerable(true);
		person.setPersistenceRequired();
		person.addTag(ShopRole.BLACK_MARKET.tag());
		person.setCustomName(ShopRole.BLACK_MARKET.title());
		person.setCustomNameVisible(true);
		level.addFreshEntity(person);
		return person;
	}

	/**
	 * Who takes what money (the user, 2026-11-29): M.E.G.'s people (at the institute and outside, in Gamma, in Omega) deal
	 * in credits; everyone else in the Backrooms (the black market, B.N.T.G., wanderers) only in Backrooms common currency,
	 * which only M.E.G.'s exchanger turns into credits.
	 */
	public static boolean meg(Person person) {
		if (person.entityTags().contains(ShopRole.BLACK_MARKET.tag())) return false;
		if (dev.noclip.backrooms.core.Home.isHome(person.level().dimension())) return true;
		String name = person.getCustomName() == null ? "" : person.getCustomName().getString();
		if (name.contains("B.N.T.G.") || name.contains("Black Market")) return false;
		return name.contains("M.E.G.") || name.contains("Gamma") || name.contains("Omega");
	}

	/** The merchant with that role the player is trading with (the nearest in reach), or null. */
	public static Person merchant(ServerPlayer player, ShopRole role) {
		Person best = null;
		for (Person p : player.level().getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(REACH), p -> p.entityTags().contains(role.tag()))) {
			if (best == null || p.distanceToSqr(player) < best.distanceToSqr(player)) best = p;
		}
		return best;
	}

	/** Whether this trade is in Backrooms common currency: every merchant's now, M.E.G.'s too (no credits, 2026-12-01). */
	public static boolean coinMerchant(ServerPlayer player, ShopRole role) {
		return merchant(player, role) != null;
	}

	/** Whether this merchant is M.E.G.'s (its buyer still takes photos and tapes). */
	private static boolean megMerchant(ServerPlayer player, ShopRole role) {
		Person merchant = merchant(player, role);
		return merchant != null && meg(merchant);
	}

	/** A credit price as coins at a Backrooms merchant: a little dearer than M.E.G.'s exchange (1 coin = 10 credits). */
	static int coinsToPay(int credits) {
		return Math.max(1, (int) Math.ceil(credits * 0.12));
	}

	/** What a Backrooms merchant pays in coins for goods M.E.G. would pay that many credits for (0: they don't buy it). */
	static int coinsPaid(int credits) {
		return credits / dev.noclip.backrooms.core.economy.Economy.CREDITS_PER_COIN;
	}

	/** Returns true if {@code player} is standing within interaction reach of any NPC carrying {@code role}. */
	public static boolean near(ServerPlayer player, ShopRole role) {
		if (player == null || role == null) return false;
		return !player.level().getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(REACH),
				p -> p.entityTags().contains(role.tag())).isEmpty();
	}

	private static synchronized List<OfferEntry> entriesFor(ShopRole role) {
		if (entries == null) {
			entries = new EnumMap<>(ShopRole.class);
			for (ShopRole each : ShopRole.values()) entries.put(each, load(each));
		}
		return entries.get(role);
	}

	/** Base merchant offers unlocked from Floor 1 (identical to full offer list for non-tiered roles). */
	public static List<ShopOffer> offers(ShopRole role) {
		return offersForFloor(role, 1);
	}

	/** Offers unlocked at {@code floor} depth (filters entries with {@code min_floor <= floor}). */
	public static List<ShopOffer> offersForFloor(ShopRole role, int floor) {
		int effective = Math.max(1, floor);
		List<ShopOffer> filtered = new ArrayList<>();
		for (OfferEntry entry : entriesFor(role)) {
			if (entry.minFloor() <= effective) filtered.add(entry.offer());
		}
		return List.copyOf(filtered);
	}

	/** A level's own rule for a role's prices (e.g. Level 9's shop dearer while its carriers' goods are short), in percent. */
	public static void markup(ShopRole role, java.util.function.ToIntFunction<ServerPlayer> percent) {
		MARKUPS.put(role, percent);
	}

	/** A level's own answer to a click on a role, in place of its shop. */
	public static void action(ShopRole role, java.util.function.Consumer<ServerPlayer> action) {
		ACTIONS.put(role, action);
	}

	/** Active offers visible to {@code player} (Black Market scales by current trip floor depth). */
	public static List<ShopOffer> offersFor(ServerPlayer player, ShopRole role) {
		List<ShopOffer> base = offersForCredits(player, role);
		if (!coinMerchant(player, role)) return base;
		int markup = MARKUPS.containsKey(role) ? MARKUPS.get(role).applyAsInt(player) : 100;
		List<ShopOffer> out = new java.util.ArrayList<>();
		for (ShopOffer o : base) {
			if (o.fromPlayer()) {
				// Photos and tapes are M.E.G.'s business; the currency itself is not bought for currency.
				if (o.goods().is(dev.noclip.backrooms.core.economy.Economy.LOST_COIN)) continue;
				if (dev.noclip.backrooms.core.field.Evidence.valued(o.goods().getItem())) {
					if (megMerchant(player, role)) out.add(new ShopOffer(o.goods(), Math.max(1, coinsPaid(o.price())), o.extra(), true));
					continue;
				}
				int paid = coinsPaid(o.price());
				if (paid > 0) out.add(new ShopOffer(o.goods(), paid, o.extra(), true));
			} else {
				out.add(new ShopOffer(o.goods(), (int) Math.ceil(coinsToPay(o.price()) * markup / 100.0), o.extra(), false));
			}
		}
		return out;
	}

	private static List<ShopOffer> offersForCredits(ServerPlayer player, ShopRole role) {
		int floor = (role == ShopRole.BLACK_MARKET && player != null) ? Math.max(1, Floors.of(player).floor()) : 1;
		return offersForFloor(role, floor);
	}

	private static List<OfferEntry> load(ShopRole role) {
		String path = "data/" + BackroomsMod.MOD_ID + "/shops/" + role.id() + ".json";
		List<OfferEntry> list = new ArrayList<>();
		try (InputStream stream = Shops.class.getClassLoader().getResourceAsStream(path)) {
			if (stream == null) return List.of();
			JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
			read(root.getAsJsonArray("sells"), false, list, path);
			read(root.getAsJsonArray("buys"), true, list, path);
		} catch (Exception e) {
			LOGGER.error("Could not read {}", path, e);
		}
		return List.copyOf(list);
	}

	private static void read(JsonArray array, boolean fromPlayer, List<OfferEntry> into, String path) {
		if (array == null) return;
		for (JsonElement element : array) {
			JsonObject o = element.getAsJsonObject();
			ItemStack goods = stack(o.get("item").getAsString(), o.has("count") ? o.get("count").getAsInt() : 1, path);
			if (goods.isEmpty()) continue;
			ItemStack extra = ItemStack.EMPTY;
			if (o.has("extra")) {
				JsonObject e = o.getAsJsonObject("extra");
				extra = stack(e.get("item").getAsString(), e.has("count") ? e.get("count").getAsInt() : 1, path);
				if (extra.isEmpty()) continue;
			}
			int minFloor = o.has("min_floor") ? Math.max(1, o.get("min_floor").getAsInt()) : 1;
			into.add(new OfferEntry(new ShopOffer(goods, o.get("price").getAsInt(), extra, fromPlayer), minFloor));
		}
	}

	private static ItemStack stack(String id, int count, String path) {
		Item item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);
		if (item == null) {
			LOGGER.warn("{}: no item {}, offer left out", path, id);
			return ItemStack.EMPTY;
		}
		return new ItemStack(item, count);
	}

	/** Makes a trade, if the player stands at that merchant and can pay; tells them how it went. */
	public static Outcome trade(ServerPlayer player, ShopRole role, int index, int times) {
		Outcome outcome = tryTrade(player, role, index, times);
		if (outcome == Outcome.DONE) {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.5F, 1.2F);
		} else if (outcome != Outcome.NO_SUCH_OFFER) {
			player.sendOverlayMessage(Component.translatable("shop.noclip_backrooms." + outcome.name().toLowerCase()));
		}
		return outcome;
	}

	private static Outcome tryTrade(ServerPlayer player, ShopRole role, int index, int times) {
		List<ShopOffer> list = offersFor(player, role);
		if (index < 0 || index >= list.size()) return Outcome.NO_SUCH_OFFER;
		if (!near(player, role)) return Outcome.TOO_FAR;
		// At the institute, the medic and the quartermaster only serve a team that has met enough quotas.
		if (role.clearance() > 0 && player.level().dimension() == dev.noclip.backrooms.core.Home.FRONTROOMS
				&& dev.noclip.backrooms.core.quota.Quota.clearance(player.level().getServer()) < role.clearance()) return Outcome.WING_LOCKED;
		// A team in debt to M.E.G. finds the outpost closed (buyer still takes goods; Backrooms black market is independent).
		boolean coins = coinMerchant(player, role);
		if (role != ShopRole.BUYER && !coins
				&& dev.noclip.backrooms.core.quota.Quota.locked(player.level().getServer())) return Outcome.LOCKED;
		ShopOffer offer = list.get(index);
		Inventory inventory = player.getInventory();
		long price = (long) offer.price() * times;
		if (coins) {
			// Goods for coins, coins for goods; no credits, no quota.
			if (offer.fromPlayer() && dev.noclip.backrooms.core.field.Evidence.valued(offer.goods().getItem())) {
				// Photos and tapes: each is worth what is in it (core.field.Evidence), ten credits to the coin.
				long total = 0;
				int sold = 0;
				for (int n = 0; n < times; n++) {
					int slot = -1;
					for (int i = 0; i < inventory.getContainerSize() && slot < 0; i++) if (inventory.getItem(i).is(offer.goods().getItem())) slot = i;
					if (slot < 0) break;
					ItemStack stack = inventory.getItem(slot).copy();
					inventory.removeItem(slot, 1);
					total += dev.noclip.backrooms.core.field.Evidence.value(player.level().getServer(), stack);
					dev.noclip.backrooms.core.field.Evidence.sold(player.level().getServer(), player, stack);
					sold++;
				}
				if (sold == 0) return Outcome.NO_GOODS;
				dev.noclip.backrooms.core.economy.Economy.giveCoins(player, (int) Math.max(sold, coinsPaid((int) Math.min(Integer.MAX_VALUE, total))));
				if (role == ShopRole.BUYER) dev.noclip.backrooms.core.rpg.SurvivalXp.onBuyerSale(player, total);
				return Outcome.DONE;
			}
			if (offer.fromPlayer()) {
				int needed = offer.goods().getCount() * times;
				if (count(inventory, offer.goods()) < needed) return Outcome.NO_GOODS;
				remove(inventory, offer.goods(), needed);
				dev.noclip.backrooms.core.economy.Economy.giveCoins(player, (int) price);
				return Outcome.DONE;
			}
			int extraCoins = offer.extra().getCount() * times;
			if (!offer.extra().isEmpty() && count(inventory, offer.extra()) < extraCoins) return Outcome.NO_GOODS;
			if (!dev.noclip.backrooms.core.economy.Economy.takeCoins(inventory, (int) price)) return Outcome.NO_COINS;
			if (!offer.extra().isEmpty()) remove(inventory, offer.extra(), extraCoins);
			for (int i = 0; i < times; i++) {
				ItemStack goods = offer.goods().copy();
				if (!inventory.add(goods)) player.drop(goods, false);
			}
			return Outcome.DONE;
		}
		if (offer.fromPlayer() && dev.noclip.backrooms.core.field.Evidence.valued(offer.goods().getItem())) {
			// Photos and tapes: each is worth what is in it (core.field.Evidence).
			long total = 0;
			int sold = 0;
			for (int n = 0; n < times; n++) {
				int slot = -1;
				for (int i = 0; i < inventory.getContainerSize() && slot < 0; i++) if (inventory.getItem(i).is(offer.goods().getItem())) slot = i;
				if (slot < 0) break;
				ItemStack stack = inventory.getItem(slot).copy();
				inventory.removeItem(slot, 1);
				total += dev.noclip.backrooms.core.field.Evidence.value(player.level().getServer(), stack);
				dev.noclip.backrooms.core.field.Evidence.sold(player.level().getServer(), player, stack);
				sold++;
			}
			if (sold == 0) return Outcome.NO_GOODS;
			long credits = dev.noclip.backrooms.core.quota.Quota.onSold(player, offer.goods().getItem(), sold, total);
			if (credits > 0) Wallet.add(player, credits);
			if (role == ShopRole.BUYER) dev.noclip.backrooms.core.rpg.SurvivalXp.onBuyerSale(player, total);
			return Outcome.DONE;
		}
		if (offer.fromPlayer()) {
			int needed = offer.goods().getCount() * times;
			if (count(inventory, offer.goods()) < needed) return Outcome.NO_GOODS;
			remove(inventory, offer.goods(), needed);
			// Selling to the buyer is handing things in to M.E.G.: debt first, then the quota; only the rest is paid out.
			long credits = dev.noclip.backrooms.core.quota.Quota.onSold(player, offer.goods().getItem(), needed, price);
			if (credits > 0) Wallet.add(player, credits);
			if (role == ShopRole.BUYER) dev.noclip.backrooms.core.rpg.SurvivalXp.onBuyerSale(player, price);
			return Outcome.DONE;
		}
		if (Wallet.of(player) < price) return Outcome.NO_CREDITS;
		int extra = offer.extra().getCount() * times;
		if (!offer.extra().isEmpty() && count(inventory, offer.extra()) < extra) return Outcome.NO_GOODS;
		Wallet.take(player, price);
		if (!offer.extra().isEmpty()) remove(inventory, offer.extra(), extra);
		for (int i = 0; i < times; i++) {
			ItemStack goods = offer.goods().copy();
			if (!inventory.add(goods)) player.drop(goods, false);
		}
		return Outcome.DONE;
	}

	/** How many of an item the inventory holds. */
	public static int count(Inventory inventory, ItemStack like) {
		int total = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.is(like.getItem())) total += stack.getCount();
		}
		return total;
	}

	private static void remove(Inventory inventory, ItemStack like, int amount) {
		for (int i = 0; i < inventory.getContainerSize() && amount > 0; i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.is(like.getItem())) continue;
			int take = Math.min(amount, stack.getCount());
			stack.shrink(take);
			amount -= take;
		}
		inventory.setChanged();
	}
}
