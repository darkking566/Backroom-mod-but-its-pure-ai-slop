package dev.noclip.backrooms.core.org;

import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.floors.Floors;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The organizations of the Backrooms (docs/1-遊戲玩法/組織與總部維度.md): what they are (data files), where each player
 * stands with them, and their people. This is the part other code uses:
 * <ul>
 * <li>{@link #book()} / {@link #get}: the organizations, from {@code data/noclip_backrooms/organizations/*.json};</li>
 * <li>{@link #standing}, {@link #member}, {@link #favor}: where a player stands (sent to that player too);</li>
 * <li>{@link #reward}: favor for doing something for an organization outside its board (the only other way favor grows);</li>
 * <li>{@link #spawnPerson}: one of its people, who opens its screen when spoken to; {@link #open}: opens the screen from
 * anything else (a notice board block, say), anchored at a spot the player has to stay near;</li>
 * <li>{@link OrgBook#withOutpostIn}: which organizations keep an outpost in a level.</li>
 * </ul>
 * Screens, trades and jobs are in {@link OrgDesk}; licenses in {@link Licenses}.
 */
public final class Orgs {
	static final Logger LOGGER = LoggerFactory.getLogger("noclip_backrooms/orgs");
	/** Entity tag prefix marking one of an organization's people: {@code noclip_backrooms_org_<id>}. */
	public static final String TAG = "noclip_backrooms_org_";
	private static volatile OrgBook book = OrgBook.EMPTY;
	private static final Map<UUID, Long> LAST_OPEN = new ConcurrentHashMap<>();

	private static final class Holders {
		static final AttachmentType<OrgStanding> STANDING = AttachmentRegistry.create(BackroomsMod.id("org_standing"),
				builder -> builder
						.initializer(() -> OrgStanding.NONE)
						.persistent(OrgStanding.CODEC)
						.copyOnDeath()
						.syncWith(ByteBufCodecs.fromCodec(OrgStanding.CODEC), AttachmentSyncPredicate.targetOnly()));
	}

	private Orgs() {
	}

	public static void register() {
		java.util.Objects.requireNonNull(Holders.STANDING);
		ServerLifecycleEvents.SERVER_STARTING.register(server -> load(server.getResourceManager()));
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
			if (success) load(server.getResourceManager());
		});
		Floors.onArrive((player, level, run, newLevel) -> update(player, s -> s.reached(book, level)));
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() || hand != InteractionHand.MAIN_HAND || !(entity instanceof Person)) return InteractionResult.PASS;
			String org = orgOf(entity);
			if (org == null || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			// One click reaches the server twice (with and without the spot clicked on): answer once.
			long now = sp.level().getGameTime();
			Long last = LAST_OPEN.put(sp.getUUID(), now);
			if (last != null && now - last < 5 && now >= last) return InteractionResult.SUCCESS;
			if (get(org) == null) return InteractionResult.PASS;
			open(sp, org, "people", entity.blockPosition());
			return InteractionResult.SUCCESS;
		});
		OrgDesk.register();
		Licenses.register();
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> {
			SuggestionProvider<CommandSourceStack> ids = (ctx, b) -> SharedSuggestionProvider.suggest(book.all().stream().map(Organization::id), b);
			dispatcher.register(Commands.literal("meg").then(Commands.literal("orgs").executes(ctx -> {
				summary(ctx.getSource().getPlayerOrException());
				return 1;
			})));
			dispatcher.register(Commands.literal("backrooms")
					.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
					.then(Commands.literal("org")
							.then(Commands.literal("list").executes(ctx -> {
								for (Organization o : book.all()) {
									ctx.getSource().sendSuccess(() -> Component.literal(o.id() + " ").append(Component.translatable(o.nameKey()))
											.append(Component.literal(" enemies=" + book.enemiesOf(o.id()) + " license=" + o.license()
													+ " outposts=" + o.outposts())), false);
								}
								return book.all().size();
							}))
							.then(Commands.literal("open").then(Commands.argument("org", StringArgumentType.word()).suggests(ids).executes(ctx -> {
								ServerPlayer p = ctx.getSource().getPlayerOrException();
								return open(p, orgArg(ctx), "people", p.blockPosition()) ? 1 : 0;
							})))
							.then(Commands.literal("spawn").then(Commands.argument("org", StringArgumentType.word()).suggests(ids).executes(ctx -> {
								ServerPlayer p = ctx.getSource().getPlayerOrException();
								return spawnPerson(p.level(), p.getX(), p.getY(), p.getZ(), p.getYRot() + 180, orgArg(ctx)) != null ? 1 : 0;
							})))
							.then(Commands.literal("join").then(Commands.argument("org", StringArgumentType.word()).suggests(ids).executes(ctx ->
									OrgDesk.join(ctx.getSource().getPlayerOrException(), orgArg(ctx)) ? 1 : 0)))
							.then(Commands.literal("leave").then(Commands.argument("org", StringArgumentType.word()).suggests(ids).executes(ctx ->
									OrgDesk.leave(ctx.getSource().getPlayerOrException(), orgArg(ctx)) ? 1 : 0)))
							.then(Commands.literal("favor").then(Commands.argument("org", StringArgumentType.word()).suggests(ids)
									.then(Commands.argument("favor", IntegerArgumentType.integer(0, Organization.MAX_FAVOR)).executes(ctx -> {
										ServerPlayer p = ctx.getSource().getPlayerOrException();
										update(p, s -> s.setFavor(book, orgArg(ctx), IntegerArgumentType.getInteger(ctx, "favor")));
										summary(p);
										return 1;
									}))))
							.then(Commands.literal("reset").then(Commands.argument("org", StringArgumentType.word()).suggests(ids).executes(ctx -> {
								ServerPlayer p = ctx.getSource().getPlayerOrException();
								update(p, s -> s.reset(book, orgArg(ctx)));
								summary(p);
								return 1;
							})))));
		});
	}

	private static String orgArg(CommandContext<CommandSourceStack> ctx) {
		return StringArgumentType.getString(ctx, "org");
	}

	/** Reads every organization file; logs and skips a bad one. */
	static void load(ResourceManager resources) {
		List<Organization> list = new ArrayList<>();
		var found = resources.listResources("organizations", id -> id.getNamespace().equals(BackroomsMod.MOD_ID) && id.getPath().endsWith(".json"));
		for (var entry : new java.util.TreeMap<>(found).entrySet()) {
			Identifier file = entry.getKey();
			String id = file.getPath().substring("organizations/".length(), file.getPath().length() - ".json".length());
			try (Reader reader = entry.getValue().openAsReader()) {
				list.add(Organization.parse(id, JsonParser.parseReader(reader).getAsJsonObject()));
			} catch (Exception e) {
				LOGGER.error("Could not read organization {}", file, e);
			}
		}
		book = new OrgBook(list);
		LOGGER.info("Loaded {} organizations", list.size());
	}

	public static OrgBook book() {
		return book;
	}

	public static Organization get(String id) {
		return book.get(id);
	}

	public static OrgStanding standing(Player player) {
		return player == null ? OrgStanding.NONE : player.getAttachedOrElse(Holders.STANDING, OrgStanding.NONE);
	}

	public static boolean member(Player player, String org) {
		return standing(player).member(org);
	}

	public static int favor(Player player, String org) {
		return standing(player).favor(org);
	}

	/** Replaces a player's standing, telling them about licenses gained or taken back. */
	public static void set(ServerPlayer player, OrgStanding next) {
		OrgStanding before = standing(player);
		if (next.equals(before)) return;
		player.setAttached(Holders.STANDING, next);
		for (String l : next.licenses()) {
			if (before.licenses().contains(l)) continue;
			Licenses.License license = Licenses.License.byId(l);
			if (license != null) player.sendSystemMessage(Component.translatable("message.noclip_backrooms.license.granted", license.title()).withStyle(ChatFormatting.GOLD));
		}
		for (String l : before.licenses()) {
			if (next.licenses().contains(l)) continue;
			Licenses.License license = Licenses.License.byId(l);
			if (license != null) player.sendSystemMessage(Component.translatable("message.noclip_backrooms.license.revoked", license.title()).withStyle(ChatFormatting.RED));
		}
	}

	public static void update(ServerPlayer player, UnaryOperator<OrgStanding> change) {
		set(player, change.apply(standing(player)));
	}

	/**
	 * Favor for work done for an organization outside its board (headquarters events and the like). Members only; this and
	 * the board are the only ways favor grows (never by trading).
	 */
	public static void reward(ServerPlayer player, String org, int favor) {
		if (!member(player, org) || favor <= 0) return;
		update(player, s -> s.addFavor(book, org, favor));
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.org.favor_gained", Component.translatable("org.noclip_backrooms." + org),
						hearts(favor(player, org)))
				.withStyle(ChatFormatting.GREEN));
	}

	/** The organization one of whose people this is, or null. */
	public static String orgOf(Entity entity) {
		for (String tag : entity.entityTags()) if (tag.startsWith(TAG)) return tag.substring(TAG.length());
		return null;
	}

	/** One of the organization's people, standing still at its post: speaking to them opens the organization's screen. */
	public static Person spawnPerson(ServerLevel level, double x, double y, double z, float yaw, String org) {
		Organization o = get(org);
		if (o == null) return null;
		Person person = People.type(People.LOOKS.contains(o.look()) ? o.look() : "colonist").create(level, EntitySpawnReason.EVENT);
		if (person == null) return null;
		person.snapTo(x, y, z, yaw, 0.0F);
		person.setNoAi(true);
		person.setInvulnerable(true);
		person.setPersistenceRequired();
		// Put into the world first, then tagged (CLAUDE.md: tags on an entity not yet in the world are cleared on load).
		level.addFreshEntity(person);
		person.addTag(TAG + org);
		person.setCustomName(Component.translatable(o.nameKey()));
		person.setCustomNameVisible(true);
		return person;
	}

	/** Opens the organization's screen on {@code tab}; its actions only count while the player stays near {@code at}. */
	public static boolean open(ServerPlayer player, String org, String tab, net.minecraft.core.BlockPos at) {
		if (get(org) == null) return false;
		OrgDesk.open(player, org, tab, at);
		return true;
	}

	private static void summary(ServerPlayer player) {
		OrgStanding s = standing(player);
		boolean any = false;
		for (Organization o : book.all()) {
			OrgStanding.Relation r = s.relation(o.id());
			if (!r.member() && !r.banned() && r.favor() == 0) continue;
			any = true;
			MutableComponent line = Component.translatable(o.nameKey()).copy().withStyle(ChatFormatting.GOLD).append(" ");
			line.append(Component.translatable(r.banned() ? "ui.noclip_backrooms.org.banned" : r.member() ? "ui.noclip_backrooms.org.member" : "ui.noclip_backrooms.org.outsider"));
			line.append(Component.literal("  ")).append(Component.translatable("ui.noclip_backrooms.org.favor", hearts(r.favor())));
			player.sendSystemMessage(line);
		}
		if (!any) player.sendSystemMessage(Component.translatable("message.noclip_backrooms.org.none_yet").withStyle(ChatFormatting.GRAY));
	}

	/** Points of favor to one heart (100 favor: ten hearts; five: half a heart). */
	public static final int FAVOR_PER_HEART = 10;

	/**
	 * Favor shown as hearts, the way loyalty is shown everywhere (the user, 2026-12-01): ten of them, red for every ten
	 * points, pink for five more, grey for the rest.
	 */
	public static MutableComponent hearts(int favor) {
		int full = Math.max(0, Math.min(10, favor / FAVOR_PER_HEART));
		boolean half = full < 10 && favor % FAVOR_PER_HEART >= FAVOR_PER_HEART / 2;
		MutableComponent out = Component.empty();
		out.append(Component.literal("❤".repeat(full)).withStyle(ChatFormatting.RED));
		if (half) out.append(Component.literal("❤").withStyle(ChatFormatting.LIGHT_PURPLE));
		out.append(Component.literal("♡".repeat(10 - full - (half ? 1 : 0))).withStyle(ChatFormatting.DARK_GRAY));
		return out;
	}

	/** Just the hearts that much favor takes (for "opens at"), red, a pink one for a half. */
	public static MutableComponent heartsNeeded(int favor) {
		int full = favor / FAVOR_PER_HEART;
		boolean half = favor % FAVOR_PER_HEART > 0;
		MutableComponent out = Component.literal("❤".repeat(Math.max(0, full))).withStyle(ChatFormatting.RED);
		if (half) out.append(Component.literal("❤").withStyle(ChatFormatting.LIGHT_PURPLE));
		return out;
	}
}
