package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.Cold;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.core.org.Orgs;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.Camps.Camp;
import dev.noclip.backrooms.core.people.Newcomers;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.Stock.Good;
import dev.noclip.backrooms.core.people.Trips;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.core.trade.ShopRole;
import dev.noclip.backrooms.level9.Level9Places.Kind;
import dev.noclip.backrooms.level9.Level9Places.Place;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The people of Level 9's settlements (四.8, Level9Places) living their days through core/people/Camps; empty places
 * fill again through core/people/Newcomers, and each settlement's trips go through core/people/Trips.
 * <ul>
 *   <li>Site 9.3, M.E.G.'s outpost (B10): the chief at the left desk and the recruiter at the right (posted; the chief
 *       cannot die), the medic, the instructor (drills in the yard), two scavengers (out to the houses down the street;
 *       each one back brings food and water, one now and then comes back sick and is sent to the medical center; when one
 *       is lost a lodger takes the place) and two lodgers (now and then one is just gone, 原文「成員最終消失或選擇離開」).</li>
 *   <li>The Ninth Medical Center (B12): the director (cannot die) and the clinician at their desks (posted; the clinician
 *       diagnoses, treats and sells: core/sickness/Clinic), two pharmacologists, a biologist, a nurse and two of Kappa IV's
 *       bodies who go out on patrol and sometimes come back hurt. The sick sent from the outposts lie in its sickbeds a
 *       while, then go.</li>
 * </ul>
 * <p>shortcut: no "short-handed" notice, no joining at the recruiter (joining is at the headquarters), no labour for a
 * bed (outposts have no beds that settle you, 2026-12-01); a sick NPC is a patient by number, not by core/sickness; trips,
 * stock and patients are in memory.
 */
final class Level9Camp {
	private static final String TAG = "noclip_backrooms_l9_", ROLE = "noclip_backrooms_l9_role_", PATIENT = "noclip_backrooms_l9_patient";

	/**
	 * What each kind of settlement has: who (role, look) in the order filled, who keeps a post and where ({u, v, dy} in
	 * the order the posted come in the roster), who cannot die, who goes out (null: nobody).
	 */
	record Plan(List<String[]> roster, Set<String> posted, List<int[]> posts, Set<String> immortal, @Nullable String goes, Camp camp) {
	}

	private static final List<int[]> DESKS = List.of(new int[] {10, 14, 0}, new int[] {20, 14, 0});
	/** The shop's stall keepers and what each sells (core.trade.Shops). */
	static final Map<String, ShopRole> STALLS = Map.of("gear_vendor", ShopRole.L9_GEAR, "tool_vendor", ShopRole.L9_TOOLS,
			"supply_vendor", ShopRole.L9_SUPPLIES);
	static final List<String> STALL_ORDER = List.of("gear_vendor", "tool_vendor", "supply_vendor");

	static final Map<Kind, Plan> PLANS = new EnumMap<>(Map.of(
			Kind.S93, new Plan(List.of(new String[] {"chief", "meg_patrol"}, new String[] {"recruiter", "clerk"},
					new String[] {"medic", "medic"}, new String[] {"instructor", "meg_patrol"}, new String[] {"scavenger", "drifter"},
					new String[] {"scavenger", "mechanic"}, new String[] {"lodger", "wanderer"}, new String[] {"lodger", "colonist"}),
					Set.of("chief", "recruiter"), DESKS, Set.of("chief"), "scavenger", camp("scavenger")),
			Kind.CLINIC, new Plan(List.of(new String[] {"director", "elder"}, new String[] {"clinician", "medic"},
					new String[] {"pharmacologist", "technician"}, new String[] {"pharmacologist", "technician"},
					new String[] {"biologist", "archivist"}, new String[] {"nurse", "maiden"}, new String[] {"guard", "ironfist"},
					new String[] {"guard", "ironfist"}),
					Set.of("director", "clinician"), DESKS, Set.of("director"), "guard", camp("guard")),
			Kind.SHOP, new Plan(List.of(new String[] {"manager", "colonist"}, new String[] {"gear_vendor", "trader"},
					new String[] {"tool_vendor", "mechanic"}, new String[] {"supply_vendor", "granny"}, new String[] {"carrier", "drifter"},
					new String[] {"carrier", "commuter"}, new String[] {"bartender", "clerk"}, new String[] {"shop_guard", "meg_patrol"}),
					Set.of("manager", "gear_vendor", "tool_vendor", "supply_vendor"),
					List.of(new int[] {15, 18, 0}, new int[] {8, 14, 0}, new int[] {15, 14, 0}, new int[] {22, 14, 0}),
					Set.of("manager", "gear_vendor", "tool_vendor", "supply_vendor"), "carrier", camp("carrier")),
			Kind.TREEHOUSE, new Plan(List.of(new String[] {"any_e", "shadow_worker"}, new String[] {"regular", "lost"},
					new String[] {"regular", "wanderer"}, new String[] {"regular", "tourist"}),
					Set.of("any_e", "regular"), List.of(new int[] {12, 17, Level9Places.UP}, new int[] {11, 14, Level9Places.UP},
							new int[] {13, 14, Level9Places.UP}, new int[] {19, 11, Level9Places.UP}),
					Set.of("any_e"), null, camp("nobody")),
			Kind.AEG, new Plan(List.of(new String[] {"aeg_chief", "official"}, new String[] {"quartermaster", "mechanic"},
					new String[] {"patrol", "argos"}, new String[] {"patrol", "ironfist"}),
					Set.of("aeg_chief", "quartermaster"), DESKS, Set.of("aeg_chief", "quartermaster"), "patrol", camp("patrol")),
			Kind.S94, new Plan(List.of(), Set.of(), List.of(), Set.of(), null, camp("nobody")),
			Kind.MEGCN, new Plan(List.of(new String[] {"fort_guard", "uec"}, new String[] {"fort_guard", "uec"}, new String[] {"fort_guard", "official"}),
					Set.of("fort_guard"), List.of(new int[] {Level9Places.DOORWAY - 2, 1, 0}, new int[] {Level9Places.DOORWAY + 3, 1, 0},
							new int[] {Level9Places.DOORWAY + 6, 1, 0}), Set.of(), null, camp("nobody")),
			Kind.DAWN, new Plan(List.of(new String[] {"dawn_guard", "remodeler"}, new String[] {"dawn_guard", "jerry"},
					new String[] {"dawn_guard", "remodeler"}, new String[] {"dawn_guard", "jerry"}),
					Set.of("dawn_guard"), List.of(new int[] {4, 1, 0}, new int[] {Level9Places.DOORWAY - 2, 1, 0},
							new int[] {Level9Places.DOORWAY + 3, 1, 0}, new int[] {Level9Places.W - 5, 1, 0}), Set.of(), null, camp("nobody")),
			Kind.CANNIBAL, new Plan(List.of(new String[] {"host", "colonist"}, new String[] {"greeter", "granny"}, new String[] {"greeter", "student"},
					new String[] {"cook", "mechanic"}, new String[] {"guest", "drifter"}, new String[] {"guest", "clerk"}),
					Set.of("host", "greeter", "cook"), List.of(new int[] {15, 14, 0}, new int[] {Level9Places.DOORWAY - 3, 0, 0},
							new int[] {Level9Places.DOORWAY + 4, 0, 0}, new int[] {Level9Places.FREEZER_U - 2, Level9Places.FREEZER_V - 1, 0}),
					Set.of(), null, camp("nobody"))));
	static final int TRIP_TICKS = 4 * 60 * 20, REST_TICKS = 3 * 60 * 20;
	/** Scavengers: the chance one is lost, comes back sick; a lodger slips away. Guards: the chance one comes back hurt. */
	static final double LOST = 0.1, SICK = 0.08, LEAVES = 0.15, HURT = 0.3, GUARD_LOST = 0.03;
	/** A shop's stall whose goods did not come in sells dearer, by this much (percent of the usual price). */
	static final int SHORT_MARKUP = 150;
	/** The chance each second that one of the tree house's regulars has moved on (about once an hour). */
	static final double REGULAR_LEAVES = 1.0 / 3600;
	/** How long the sick lie in the medical center: ten minutes. */
	static final int PATIENT_TICKS = 10 * 60 * 20;
	/** Out of the building: Level 9 is colder than inside but kinder than Level 8's caves. */
	static final float CHILL = 100F / (8 * 60 * 20);
	private static final double NEAR = 64;

	private static Camp camp(String goes) {
		return new Camp(p -> p.entityTags().contains(ROLE + goes), s -> s.is(Blocks.BARREL), true);
	}

	private static final class State {
		final Trips.Trip trip;
		/** When someone last did not come back (0: nobody yet); when the next idle talk may be. */
		long lostAt, nextTalk;

		State(long now) {
			trip = new Trips.Trip(now, REST_TICKS, 2);
		}
	}

	private static final Map<ServerLevel, Map<String, State>> STATES = ServerState.track(new WeakHashMap<>());
	/** Per level: the looks of the sick on their way to the medical center (any of them). */
	private static final Map<ServerLevel, ArrayDeque<String>> SENT = ServerState.track(new WeakHashMap<>());
	/** Per level and shop: the stall whose goods the carriers did not bring in (absent: everything came). */
	private static final Map<ServerLevel, Map<String, String>> SHORT = ServerState.track(new WeakHashMap<>());
	/** Per player: the day the A.E.G. last gave them gear; when they were last told to keep quiet. */
	private static final Map<java.util.UUID, Long> ISSUED = ServerState.track(new HashMap<>());
	private static final Map<java.util.UUID, Long> REMINDED = ServerState.track(new HashMap<>());
	/** How often people talk among themselves, and how often one tells a noisy player off (ticks). */
	static final int TALK_TICKS = 45 * 20, REMIND_TICKS = 30 * 20;
	/** The cannibals (decision 7): how long a guest may stay inside before they close in; how near a tell gives them away. */
	static final int STAY_TICKS = 3 * 60 * 20, FED_TICKS = 10 * 60 * 20;
	static final double TELL = 2.5;
	/** Per level and place: whom the cannibals are closing in on; the places whose people were all killed. */
	private static final Map<ServerLevel, Map<String, java.util.UUID>> SIEGES = ServerState.track(new WeakHashMap<>());
	private static final Map<ServerLevel, Set<String>> DISPERSED = ServerState.track(new WeakHashMap<>());
	/** Per player: when they came into a cannibals' place; when the host last fed them. */
	private static final Map<java.util.UUID, Long> GUEST_SINCE = ServerState.track(new HashMap<>());
	private static final Map<java.util.UUID, Long> FED = ServerState.track(new HashMap<>());
	/** Phase 4.3: NPC interaction debounce, rare supply pre-orders, and Site 9.3 short-handed test toggle. */
	private record SupplyOrder(long readyTick) {}
	static final long ORDER_TICKS = 24_000L;
	static final int ORDER_COINS = 15;
	private static final String SHORT_NOTICE_TAG = "l9_s93_short_notice";
	private static final Map<UUID, Long> TALK_COOLDOWN = ServerState.track(new HashMap<>());
	private static final Map<UUID, SupplyOrder> ORDERS = ServerState.track(new HashMap<>());
	private static final Set<String> FORCE_SHORT = ServerState.track(new HashSet<>());
	/** What Demon's Dawn's guards do to someone on their lot, each second (they throw things; no fight to win). */
	static final float DAWN_HIT = 3;
	/** The A.E.G.'s day of gear (decision 6: lights only). */
	private static final List<String[]> GEAR = List.of(new String[] {"noclip_backrooms:flashlight", "1"},
			new String[] {"noclip_backrooms:glow_stick", "4"}, new String[] {"noclip_backrooms:phosphor_flare", "2"});

	/**
	 * Level 9's plan seed (Camps.Site's key/inside/roam get no level). Every Level 9 is made from the world's seed, so
	 * one value serves them all; it is set before anything here asks.
	 */
	private static volatile long seed;

	private static final Camps.Site SITE = new Camps.Site() {
		@Override
		public @Nullable Camp camp(ServerLevel level, BlockPos at) {
			Place o = Level9.is(level) ? place(level, at) : null;
			return o == null ? null : PLANS.get(o.kind()).camp();
		}

		@Override
		public long key(BlockPos at) {
			Place o = Level9Places.at(seed, at.getX(), at.getZ());
			return o == null ? 0 : o.name().hashCode();
		}

		@Override
		public boolean resident(Person person) {
			for (Kind kind : Kind.values()) {
				if (person.entityTags().contains(tag(kind))) return PLANS.get(kind).posted().stream().noneMatch(role -> is(person, role));
			}
			return false;
		}

		@Override
		public BlockPos middle(Person person) {
			Place o = place((ServerLevel) person.level(), person.blockPosition());
			return o == null ? person.blockPosition() : Level9Camp.middle((ServerLevel) person.level(), o);
		}

		@Override
		public boolean inside(BlockPos at) {
			Place o = Level9Places.at(seed, at.getX(), at.getZ());
			return o != null && o.inside(at.getX(), at.getZ());
		}

		@Override
		public boolean roam(BlockPos at) {
			return Level9Places.at(seed, at.getX(), at.getZ()) != null;
		}

		@Override
		public @Nullable BlockPos search(Person person, RandomSource random) {
			// The yard, where things get dropped off.
			Place o = place((ServerLevel) person.level(), person.blockPosition());
			if (o == null) return null;
			int[] w = o.world(2 + random.nextInt(Level9Places.W - 4), 2 + random.nextInt(Level9Places.BV0 - 3));
			return new BlockPos(w[0], person.getBlockY(), w[1]);
		}

		@Override
		public boolean work(BlockState block) {
			return block.is(Blocks.BREWING_STAND) || block.is(Blocks.CRAFTING_TABLE) || block.is(Blocks.NOTE_BLOCK)
					|| block.is(Blocks.TARGET) || block.is(Blocks.HAY_BLOCK) || block.is(Blocks.CAULDRON)
					|| block.is(Level9Blocks.SERVICE_COUNTER) || block.is(Level9Blocks.RADIO_CONSOLE)
					|| block.is(Level9Blocks.LAB_EQUIPMENT) || block.is(Level9Blocks.MARKET_SHELF)
					|| block.is(Level9Blocks.BAR_COUNTER);
		}

		@Override
		public float chill(ServerLevel level, Person person) {
			Place o = place(level, person.blockPosition());
			return o != null && o.inside(person.getBlockX(), person.getBlockZ()) ? 0 : CHILL;
		}

		@Override
		public @Nullable Good gift(ItemStack held) {
			String id = BuiltInRegistries.ITEM.getKey(held.getItem()).getPath();
			if (id.equals("almond_water")) return Good.WATER;
			if (id.contains("bandage")) return Good.MEDICINE;
			return held.has(DataComponents.FOOD) ? Good.FOOD : null;
		}

		@Override
		public void reward(ServerLevel level, ServerPlayer player, Person person) {
			// The medical center belongs to no organization the player can join.
			if (person.entityTags().contains(tag(Kind.S93))) Orgs.reward(player, "meg", 1);
		}

		@Override
		public String leaves(Person person) {
			return is(person, "medic") || is(person, "nurse") ? "noclip_backrooms:bandage" : "noclip_backrooms:almond_water";
		}
	};

	private Level9Camp() {
	}

	static void register() {
		Camps.site(Level9.KEY, SITE);
		PlayerTicks.register(Level9Camp::tick);
		Level9Watch.quietZone((level, at) -> {
			Place o = place(level, at);
			return o != null && safe(o.kind());
		});
		dev.noclip.backrooms.core.trade.Shops.action(ShopRole.L9_AEG, Level9Camp::issue);
		dev.noclip.backrooms.core.trade.Shops.action(ShopRole.L9_HOST, Level9Camp::feed);
		for (var stall : STALLS.entrySet()) dev.noclip.backrooms.core.trade.Shops.markup(stall.getValue(), player -> {
			Place o = player.level() instanceof ServerLevel level && Level9.is(level) ? place(level, player.blockPosition()) : null;
			return o != null && stall.getKey().equals(SHORT.getOrDefault(player.level(), Map.of()).get(o.name())) ? SHORT_MARKUP : 100;
		});
		// The tree house: no attack, no fight, no harm inside its fence (Fandom: Any E.'s one rule).
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity.level() instanceof ServerLevel level && Level9.is(level) && peaceful(level, entity.blockPosition())));
		// Phase 4.3: interactive non-shop roles (Site 9.3 chief/recruiter, Village Shop manager order, Any E. intel).
		UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) {
				return InteractionResult.PASS;
			}
			if (!(entity instanceof Person person) || !(world instanceof ServerLevel level) || !Level9.is(level)) {
				return InteractionResult.PASS;
			}
			return interact(sp, level, person, hand);
		});
	}

	static InteractionResult interact(ServerPlayer player, ServerLevel level, Person person, InteractionHand hand) {
		if (!is(person, "chief") && !is(person, "recruiter") && !is(person, "manager") && !is(person, "any_e")) {
			return InteractionResult.PASS;
		}
		long now = level.getGameTime();
		if (now - TALK_COOLDOWN.getOrDefault(player.getUUID(), -20L) < 10) return InteractionResult.SUCCESS;
		TALK_COOLDOWN.put(player.getUUID(), now);

		if (is(person, "chief")) {
			ItemStack held = player.getItemInHand(hand);
			if (isScavengeSupply(held)) {
				if (!player.isCreative()) held.shrink(1);
				player.getFoodData().eat(8, 0.8F);
				Cold.set(player, 0);
				player.heal(6.0F);
				PlayerRpg.set(player, PlayerRpg.get(player).addSanity(25.0F));
				Orgs.reward(player, "meg", 1);
				player.sendSystemMessage(line(person, "message.noclip_backrooms.l9.chief_thanks"));
			} else {
				Place o = place(level, person.blockPosition());
				String key = o != null && shortHanded(level, o)
						? "message.noclip_backrooms.l9.chief_need_short"
						: "message.noclip_backrooms.l9.chief_need";
				player.sendSystemMessage(line(person, key));
			}
			return InteractionResult.SUCCESS;
		}
		if (is(person, "recruiter")) {
			int idx = (int) Math.floorMod(now / 100L, 3L);
			player.sendSystemMessage(line(person, "message.noclip_backrooms.l9.recruiter_" + idx));
			return InteractionResult.SUCCESS;
		}
		if (is(person, "manager")) {
			SupplyOrder order = ORDERS.get(player.getUUID());
			if (order == null) {
				if (Economy.takeCoins(player.getInventory(), ORDER_COINS)) {
					ORDERS.put(player.getUUID(), new SupplyOrder(now + ORDER_TICKS));
					player.sendSystemMessage(line(person, "message.noclip_backrooms.l9.order_placed"));
				} else {
					player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l9.said", person.getDisplayName(),
							Component.translatable("message.noclip_backrooms.l9.order_need_funds", ORDER_COINS))
							.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
				}
			} else if (now < order.readyTick()) {
				long mins = Math.max(1, (order.readyTick() - now + 1199) / 1200);
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l9.said", person.getDisplayName(),
						Component.translatable("message.noclip_backrooms.l9.order_pending", mins))
						.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			} else {
				ORDERS.remove(player.getUUID());
				giveSupply(player, "noclip_backrooms:almond_water", 2);
				giveStack(player, new ItemStack(Items.GOLDEN_APPLE, 1));
				giveStack(player, new ItemStack(Items.ENDER_PEARL, 1));
				player.sendSystemMessage(line(person, "message.noclip_backrooms.l9.order_ready"));
			}
			return InteractionResult.SUCCESS;
		}
		// Any E. at Treehouse Bar: live forest threat & black-fog radar (never leads player out of Level 9)
		Vec3 fog = Level9Fog.activePos(level);
		if (fog != null) {
			double dx = fog.x - player.getX(), dz = fog.z - player.getZ();
			int dist = (int) Math.round(Math.hypot(dx, dz));
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l9.said", person.getDisplayName(),
					Component.translatable("message.noclip_backrooms.l9.anye_fog",
							Component.translatable(compassKey(dx, dz)), dist))
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			return InteractionResult.SUCCESS;
		}
		Monster threat = level.getEntitiesOfClass(Monster.class, person.getBoundingBox().inflate(96.0)).stream()
				.min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(person))).orElse(null);
		if (threat != null) {
			double dx = threat.getX() - player.getX(), dz = threat.getZ() - player.getZ();
			int dist = (int) Math.round(Math.hypot(dx, dz));
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l9.said", person.getDisplayName(),
					Component.translatable("message.noclip_backrooms.l9.anye_threat",
							threat.getDisplayName(), Component.translatable(compassKey(dx, dz)), dist))
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		} else {
			player.sendSystemMessage(line(person, "message.noclip_backrooms.l9.anye_quiet"));
		}
		return InteractionResult.SUCCESS;
	}

	private static boolean isScavengeSupply(ItemStack held) {
		if (held.isEmpty()) return false;
		if (held.is(Items.IRON_INGOT) || held.is(Items.COAL) || held.is(Items.COPPER_INGOT)
				|| held.is(Items.BREAD) || held.is(Items.TORCH) || held.is(ItemTags.PLANKS)) {
			return true;
		}
		return BuiltInRegistries.ITEM.getKey(held.getItem()).getPath().equals("almond_water");
	}

	private static void giveSupply(ServerPlayer player, String itemId, int count) {
		var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(itemId));
		giveStack(player, new ItemStack(item, count));
	}

	private static void giveStack(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) player.drop(stack, false);
	}

	private static String compassKey(double dx, double dz) {
		double deg = (Math.toDegrees(Math.atan2(dx, -dz)) + 360.0) % 360.0;
		String[] dirs = {"north", "ne", "east", "se", "south", "sw", "west", "nw"};
		return "message.noclip_backrooms.l9.dir." + dirs[(int) Math.round(deg / 45.0) % 8];
	}

	static boolean shortHanded(ServerLevel level, Place o) {
		return FORCE_SHORT.contains(o.name()) || people(level, o).size() < PLANS.get(o.kind()).roster().size() - 1;
	}

	/** A settlement that takes people in (its grounds are quiet, inside is a camp); not the ruin, the fortress or the party. */
	static boolean safe(Kind kind) {
		return kind != Kind.S94 && kind != Kind.MEGCN && kind != Kind.DAWN;
	}

	/** Inside the tree house's fence, where nobody can be hurt. */
	static boolean peaceful(ServerLevel level, BlockPos at) {
		Place o = place(level, at);
		return o != null && o.kind() == Kind.TREEHOUSE && o.local(at.getX(), at.getZ())[1] >= 1;
	}

	/** The stall of a shop short of its goods, or null. */
	static @Nullable String shortOf(ServerLevel level, Place o) {
		return SHORT.getOrDefault(level, Map.of()).get(o.name());
	}

	static String tag(Kind kind) {
		return TAG + kind.name().toLowerCase(java.util.Locale.ROOT);
	}

	static @Nullable Place place(ServerLevel level, BlockPos at) {
		seed = Level9Events.seed(level);
		return Level9Places.at(seed, at.getX(), at.getZ());
	}

	static boolean is(Person person, String role) {
		return person.entityTags().contains(ROLE + role);
	}

	static String look(Person person) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(person.getType()).getPath().substring("person_".length());
	}

	static int floor(ServerLevel level, Place o) {
		return Level9Places.floor(Level9Events.seed(level), o);
	}

	static BlockPos pos(ServerLevel level, Place o, int u, int v) {
		int[] w = o.world(u, v);
		return new BlockPos(w[0], floor(level, o) + 1, w[1]);
	}

	static BlockPos middle(ServerLevel level, Place o) {
		return pos(level, o, Level9Places.DOORWAY, 15);
	}

	static AABB area(ServerLevel level, Place o) {
		int[] a = o.world(-8, -Level9Places.D), b = o.world(Level9Places.W + 8, Level9Places.D + 8);
		int f = floor(level, o);
		return new AABB(Math.min(a[0], b[0]), f - 4, Math.min(a[1], b[1]), Math.max(a[0], b[0]) + 1, f + 8, Math.max(a[1], b[1]) + 1);
	}

	static List<Person> people(ServerLevel level, Place o) {
		return level.getEntitiesOfClass(Person.class, area(level, o), p -> p.entityTags().contains(tag(o.kind()))
				&& o.grounds(p.getBlockX(), p.getBlockZ()));
	}

	static List<Person> patients(ServerLevel level, Place o) {
		return level.getEntitiesOfClass(Person.class, area(level, o), p -> p.entityTags().contains(PATIENT) && o.grounds(p.getBlockX(), p.getBlockZ()));
	}

	private static State state(ServerLevel level, Place o) {
		return STATES.computeIfAbsent(level, k -> new HashMap<>()).computeIfAbsent(o.name(), k -> new State(level.getGameTime()));
	}

	static boolean away(Person person) {
		return STATES.values().stream().flatMap(m -> m.values().stream()).anyMatch(s -> s.trip.walking(person.getUUID()));
	}

	/** The settlements someone is near enough for their people to be loaded and living. */
	static List<Place> watched(ServerLevel level) {
		seed = Level9Events.seed(level);
		List<Place> out = new java.util.ArrayList<>();
		for (ServerPlayer p : level.players()) {
			for (Place o : Level9Places.around(seed, p.getBlockX(), p.getBlockZ())) {
				if (out.contains(o)) continue;
				BlockPos m = middle(level, o);
				if (p.position().distanceTo(Vec3.atCenterOf(m)) < NEAR && level.areEntitiesLoaded(ChunkPos.pack(m.getX() >> 4, m.getZ() >> 4))) out.add(o);
			}
		}
		return out;
	}

	private static void tick(ServerPlayer player) {
		ServerLevel level = player.level();
		if (!Level9.is(level) || level.players().getFirst() != player) return;
		int now = level.getServer().getTickCount();
		for (Place o : watched(level)) {
			Plan plan = PLANS.get(o.kind());
			if (now % 20 == 0) {
				if (!dispersed(level, o)) Newcomers.fill(level, place(o));
				if (o.kind() == Kind.CLINIC) patients(level, o, now);
				if (safe(o.kind())) {
					remind(level, o);
					talk(level, o);
				} else guard(level, o);
				if (o.kind() == Kind.S93) syncShortNotice(level, o);
				if (o.kind() == Kind.TREEHOUSE && level.getRandom().nextDouble() < REGULAR_LEAVES) {
					// the regulars change: one has moved on, and another will turn up in a while
					people(level, o).stream().filter(p -> is(p, "regular")).findAny().ifPresent(Person::discard);
				}
			}
			if (o.kind() == Kind.CANNIBAL && cannibals(level, o, now)) continue;
			for (Person person : people(level, o)) {
				if (plan.posted().stream().anyMatch(role -> is(person, role))) post(level, o, person);
				else if (!away(person) && Camps.lives(level, person)) Camps.tick(level, person, now);
			}
			if (plan.goes() != null) Trips.tick(level, kind(level, o), state(level, o).trip, people(level, o), level.getRandom()::nextDouble);
		}
	}

	/**
	 * The A.E.G. quartermaster registers a wanderer and hands out the day's lights (decision 6: once a day each); none
	 * while the patrol is short of people.
	 */
	static void issue(ServerPlayer player) {
		ServerLevel level = player.level();
		Place o = Level9.is(level) ? place(level, player.blockPosition()) : null;
		if (o == null || o.kind() != Kind.AEG) return;
		State s = state(level, o);
		long patrol = people(level, o).stream().filter(p -> is(p, "patrol")).count() + s.trip.away.size();
		String said;
		long day = level.getGameTime() / 24000;
		if (patrol < 2) said = "short";
		else if (ISSUED.getOrDefault(player.getUUID(), -1L) == day) said = "again";
		else {
			ISSUED.put(player.getUUID(), day);
			for (String[] g : GEAR) {
				ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(g[0])), Integer.parseInt(g[1]));
				if (!player.getInventory().add(stack)) player.drop(stack, false);
			}
			said = "issued";
		}
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l9.aeg." + said));
	}

	/**
	 * The guards outside Site 9.5 and Demon's Dawn: the fortress's turn you away (it is not open, 四.8); the party's warn
	 * you off the sign and strike whoever steps onto their lot (they hate people). Once a second.
	 */
	private static void guard(ServerLevel level, Place o) {
		if (o.kind() == Kind.S94) return;
		boolean dawn = o.kind() == Kind.DAWN;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || !o.grounds(p.getBlockX(), p.getBlockZ())) continue;
			Person by = people(level, o).stream().filter(x -> x.distanceTo(p) < 12).min(java.util.Comparator.comparingDouble(x -> x.distanceTo(p))).orElse(null);
			if (by == null) continue;
			boolean crossed = o.local(p.getBlockX(), p.getBlockZ())[1] >= 1;
			if (dawn && crossed && !p.isCreative()) {
				p.hurtServer(level, level.damageSources().mobAttack(by), DAWN_HIT);
				if (level.getGameTime() >= REMINDED.getOrDefault(p.getUUID(), 0L)) {
					REMINDED.put(p.getUUID(), level.getGameTime() + REMIND_TICKS);
					p.sendSystemMessage(line(by, "message.noclip_backrooms.l9.dawn.attack"));
				}
				continue;
			}
			if (level.getGameTime() < REMINDED.getOrDefault(p.getUUID(), 0L)) continue;
			REMINDED.put(p.getUUID(), level.getGameTime() + REMIND_TICKS);
			p.sendSystemMessage(line(by, "message.noclip_backrooms.l9." + (dawn ? "dawn.warn" : "fort.away")));
		}
	}

	/** The host's welcome: free food for a guest (once in ten minutes), and a bed for the night if they like. */
	static void feed(ServerPlayer player) {
		ServerLevel level = player.level();
		Place o = Level9.is(level) ? place(level, player.blockPosition()) : null;
		if (o == null || o.kind() != Kind.CANNIBAL) return;
		boolean fed = level.getGameTime() < FED.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2) + FED_TICKS;
		if (!fed) {
			FED.put(player.getUUID(), level.getGameTime());
			for (var stack : List.of(new ItemStack(net.minecraft.world.item.Items.COOKED_PORKCHOP, 2),
					new ItemStack(BuiltInRegistries.ITEM.getValue(dev.noclip.backrooms.BackroomsMod.id("almond_water"))))) {
				if (!player.getInventory().add(stack)) player.drop(stack, false);
			}
		}
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l9.cannibal." + (fed ? "again" : "fed")));
	}

	/**
	 * The cannibals' place, each tick: greeters call to whoever passes; a guest who goes near the freezer or the jars, or
	 * stays too long, has the doors shut behind them and everyone closing in; killing them all ends it for good there.
	 * Returns true while they are closing in (their usual life is off).
	 */
	private static boolean cannibals(ServerLevel level, Place o, int now) {
		Map<String, java.util.UUID> sieges = SIEGES.computeIfAbsent(level, k -> new HashMap<>());
		List<Person> them = people(level, o).stream().filter(Person::isAlive).toList();
		java.util.UUID target = sieges.get(o.name());
		if (target == null) {
			if (now % 20 != 0) return false;
			for (ServerPlayer p : level.players()) {
				if (p.isSpectator() || !o.grounds(p.getBlockX(), p.getBlockZ())) continue;
				if (!o.inside(p.getBlockX(), p.getBlockZ())) {
					GUEST_SINCE.remove(p.getUUID());
					Person greeter = them.stream().filter(x -> is(x, "greeter") && x.distanceTo(p) < 10).findAny().orElse(null);
					if (greeter != null && level.getGameTime() >= REMINDED.getOrDefault(p.getUUID(), 0L)) {
						REMINDED.put(p.getUUID(), level.getGameTime() + REMIND_TICKS);
						p.sendSystemMessage(line(greeter, "message.noclip_backrooms.l9.cannibal.welcome"));
					}
					continue;
				}
				long since = GUEST_SINCE.computeIfAbsent(p.getUUID(), k -> level.getGameTime());
				boolean tell = Vec3.atCenterOf(pos(level, o, Level9Places.FREEZER_U, Level9Places.FREEZER_V)).distanceTo(p.position()) < TELL + 0.5
						|| Vec3.atCenterOf(pos(level, o, Level9Places.JARS_U, Level9Places.FREEZER_V)).distanceTo(p.position()) < TELL + 0.5;
				if (!p.isCreative() && !them.isEmpty() && (tell || level.getGameTime() - since > STAY_TICKS)) {
					sieges.put(o.name(), p.getUUID());
					doors(level, o, false);
					p.sendSystemMessage(line(them.getFirst(), "message.noclip_backrooms.l9.cannibal." + (tell ? "seen" : "stayed")));
					return true;
				}
			}
			return false;
		}
		ServerPlayer prey = level.getPlayerByUUID(target) instanceof ServerPlayer sp ? sp : null;
		if (them.isEmpty() || prey == null || !prey.isAlive() || prey.isSpectator()
				|| prey.position().distanceTo(Vec3.atCenterOf(middle(level, o))) > 32) {
			if (them.isEmpty()) DISPERSED.computeIfAbsent(level, k -> new java.util.HashSet<>()).add(o.name());
			sieges.remove(o.name());
			GUEST_SINCE.remove(target);
			return false;
		}
		for (Person p : them) {
			Vec3 gap = new Vec3(prey.getX() - p.getX(), 0, prey.getZ() - p.getZ());
			Camps.face(p, prey.getEyePosition());
			if (gap.horizontalDistance() > 1.6) {
				Vec3 step = gap.normalize().scale(0.13);
				p.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(step.x, -0.1, step.z));
				if (p.horizontalCollision) p.setPos(p.getX(), p.getY() + 0.6, p.getZ());
			} else if ((now + p.getId()) % 20 == 0) {
				prey.hurtServer(level, level.damageSources().mobAttack(p), CANNIBAL_HIT);
			}
		}
		return true;
	}

	/** What one of them does to their guest each second, once beside them. */
	static final float CANNIBAL_HIT = 2;

	/** Shuts (or opens) the cannibals' front doors. */
	private static void doors(ServerLevel level, Place o, boolean open) {
		for (int u = Level9Places.DOORWAY; u <= Level9Places.DOORWAY + 1; u++) {
			for (int dy = 0; dy <= 1; dy++) {
				BlockPos at = pos(level, o, u, Level9Places.BV0).above(dy);
				BlockState state = level.getBlockState(at);
				if (state.hasProperty(net.minecraft.world.level.block.DoorBlock.OPEN)) {
					level.setBlock(at, state.setValue(net.minecraft.world.level.block.DoorBlock.OPEN, open), net.minecraft.world.level.block.Block.UPDATE_ALL);
				}
			}
		}
	}

	/** Whether a door is one the cannibals are holding shut. */
	static boolean sealed(ServerLevel level, BlockPos at) {
		Place o = place(level, at);
		return o != null && o.kind() == Kind.CANNIBAL && SIEGES.getOrDefault(level, Map.of()).containsKey(o.name());
	}

	static boolean dispersed(ServerLevel level, Place o) {
		return DISPERSED.getOrDefault(level, Set.of()).contains(o.name());
	}

	static java.util.@Nullable UUID siege(ServerLevel level, Place o) {
		return SIEGES.getOrDefault(level, Map.of()).get(o.name());
	}

	/** The watch's rule kept by everyone (四.8 rule 5): running or a lit light by a settlement gets you told off. */
	private static void remind(ServerLevel level, Place o) {
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || p.isCreative() || o.inside(p.getBlockX(), p.getBlockZ())) continue;
			if (p.position().distanceTo(Vec3.atCenterOf(middle(level, o))) > 24) continue;
			String what = Level9Watch.electronics(p) ? "light" : p.isSprinting() ? "run" : null;
			if (what == null || level.getGameTime() < REMINDED.getOrDefault(p.getUUID(), 0L)) continue;
			Person by = people(level, o).stream().filter(x -> !away(x) && x.distanceTo(p) < 16).findAny().orElse(null);
			if (by == null) continue;
			REMINDED.put(p.getUUID(), level.getGameTime() + REMIND_TICKS);
			p.sendSystemMessage(line(by, "message.noclip_backrooms.l9.remind." + what));
		}
	}

	/** Two of them idle together say a few words about how things are (四.8 rule 7), heard by whoever is near. */
	private static void talk(ServerLevel level, Place o) {
		State s = state(level, o);
		long now = level.getGameTime();
		if (now < s.nextTalk) return;
		Vec3 at = Vec3.atCenterOf(middle(level, o));
		List<ServerPlayer> near = level.players().stream().filter(p -> !p.isSpectator() && p.position().distanceTo(at) < 20).toList();
		List<Person> idle = people(level, o).stream().filter(p -> !away(p)).toList();
		if (near.isEmpty() || idle.size() < 2) return;
		s.nextTalk = now + TALK_TICKS;
		String topic = topic(level, o, s, now);
		Person a = idle.get(level.getRandom().nextInt(idle.size()));
		Person b = idle.stream().filter(p -> p != a).findAny().orElseThrow();
		for (ServerPlayer p : near) {
			p.sendSystemMessage(line(a, "message.noclip_backrooms.l9.talk." + topic + ".a"));
			p.sendSystemMessage(line(b, "message.noclip_backrooms.l9.talk." + topic + ".b"));
		}
	}

	/** What they talk about: the sick, what is short, who is out or did not come back, or nothing much. */
	static String topic(ServerLevel level, Place o, long now) {
		return topic(level, o, state(level, o), now);
	}

	private static String topic(ServerLevel level, Place o, State s, long now) {
		if (o.kind() == Kind.CLINIC && !patients(level, o).isEmpty()) return "cough";
		if (shortOf(level, o) != null) return "short";
		if (s.lostAt != 0 && now - s.lostAt < 10 * 60 * 20) return "lost";
		if (!s.trip.away.isEmpty()) return "out";
		return "idle" + (int) (now / TALK_TICKS % 3);
	}

	private static Component line(Person by, String key) {
		return Component.translatable("message.noclip_backrooms.l9.said", by.getDisplayName(), Component.translatable(key))
				.withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC);
	}

	/** Someone at a post keeps to it and turns to whoever comes near. */
	private static void post(ServerLevel level, Place o, Person person) {
		String role = PLANS.get(o.kind()).posted().stream().filter(r -> is(person, r)).findFirst().orElseThrow();
		// the same role at several posts (the tree house's regulars): each keeps one, in the order of their ids
		int index = (int) people(level, o).stream().filter(p -> is(p, role) && p.getUUID().compareTo(person.getUUID()) < 0).count();
		boolean forestWalk = o.kind() == Kind.TREEHOUSE && role.equals("any_e") && (level.getGameTime() / 400L) % 4L == 0L;
		BlockPos spot = forestWalk ? pos(level, o, 2, Level9Places.D - 2) : spot(level, o, role, index);
		if (person.position().distanceTo(Vec3.atBottomCenterOf(spot)) > 0.3) person.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, person.getYRot(), 0);
		ServerPlayer near = null;
		for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceTo(person) < 6) near = p;
		Camps.face(person, near != null ? near.position() : Vec3.atCenterOf(pos(level, o, Level9Places.DOORWAY, Level9Places.BV0)));
	}

	private static void syncShortNotice(ServerLevel level, Place o) {
		List<Display.TextDisplay> existing = level.getEntitiesOfClass(Display.TextDisplay.class, area(level, o),
				e -> e.entityTags().contains(SHORT_NOTICE_TAG));
		if (!shortHanded(level, o)) {
			existing.forEach(Display.TextDisplay::discard);
			return;
		}
		if (!existing.isEmpty()) return;
		BlockPos signAt = pos(level, o, Level9Places.DOORWAY - 2, 2).above(1);
		Display.TextDisplay notice = new Display.TextDisplay(net.minecraft.world.entity.EntityTypes.TEXT_DISPLAY, level);
		notice.setBillboardConstraints(Display.BillboardConstraints.VERTICAL);
		notice.setBackgroundColor(0xD8E8DEC4);
		notice.snapTo(signAt.getX() + 0.5, signAt.getY(), signAt.getZ() + 0.5, 0, 0);
		notice.setText(Component.translatable("graffiti.noclip_backrooms.l9.s93_short_notice").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
		level.addFreshEntity(notice);
		notice.addTag(SHORT_NOTICE_TAG);
	}

	/** Where each starts: the posted at their posts, the rest down the aisle toward the back. */
	static BlockPos spot(ServerLevel level, Place o, String role, int index) {
		Plan plan = PLANS.get(o.kind());
		int k = 0, seen = 0;
		for (String[] r : plan.roster()) {
			if (!plan.posted().contains(r[0])) continue;
			if (r[0].equals(role) && seen++ == index) {
				int[] post = plan.posts().get(k);
				return pos(level, o, post[0], post[1]).above(post[2]);
			}
			k++;
		}
		int i = 0;
		for (String[] r : PLANS.get(o.kind()).roster()) {
			if (r[0].equals(role) && index-- == 0) break;
			i++;
		}
		return pos(level, o, i % 2 == 0 ? 13 : 18, 12 + i);
	}

	/** The sick sent here lie in the free sickbeds; after a while they get up and go. */
	private static void patients(ServerLevel level, Place o, int now) {
		List<Person> lying = patients(level, o);
		for (Person p : lying) if (p.tickCount > PATIENT_TICKS) p.discard();
		ArrayDeque<String> sent = SENT.get(level);
		if (sent == null || sent.isEmpty()) return;
		for (int bv : Level9Places.SICKBEDS) {
			for (int u : new int[] {Level9Places.BU0 + 1, Level9Places.BU1 - 1}) {
				if (sent.isEmpty()) return;
				BlockPos head = pos(level, o, u, bv);
				BlockState bed = level.getBlockState(head);
				if (!(bed.getBlock() instanceof dev.noclip.backrooms.core.LongBedBlock long2)) continue;
				BlockPos foot = long2.partner(head, bed);
				Vec3 middle = Vec3.atCenterOf(head).add(Vec3.atCenterOf(foot)).scale(0.5);
				if (lying.stream().anyMatch(p -> p.position().distanceTo(middle) < 1.5)) continue;
				Person p = People.type(sent.poll()).create(level, EntitySpawnReason.EVENT);
				if (p == null) continue;
				// Lying on it, drawn from the feet toward the head (as core.people.Camps lays sleepers down).
				Direction up = Direction.getNearest(head.getX() - foot.getX(), 0, head.getZ() - foot.getZ(), Direction.NORTH);
				float yaw = 90 - up.toYRot();
				double top = bed.getCollisionShape(level, head).max(Direction.Axis.Y) + 0.01;
				p.snapTo(foot.getX() + 0.5 - up.getStepX() * 0.4, head.getY() + top, foot.getZ() + 0.5 - up.getStepZ() * 0.4, yaw, 0);
				p.setYBodyRot(yaw);
				p.setYHeadRot(yaw);
				p.setNoAi(true);
				p.setCustomName(Component.translatable("resident.noclip_backrooms.l9_patient"));
				p.setPersistenceRequired();
				level.addFreshEntity(p);
				p.addTag(PATIENT);
				p.setPose(net.minecraft.world.entity.Pose.SLEEPING);
				p.startActivity(dev.noclip.backrooms.core.people.Activity.SLEEP);
			}
		}
	}

	/** Someone sick is sent off to the medical center. */
	static void sendToClinic(ServerLevel level, Person person) {
		SENT.computeIfAbsent(level, k -> new ArrayDeque<>()).add(look(person));
		person.discard();
	}

	private static Newcomers.Place place(Place o) {
		Plan plan = PLANS.get(o.kind());
		return new Newcomers.Place() {
			@Override
			public String name() {
				return o.name();
			}

			@Override
			public List<String[]> roster() {
				return plan.roster();
			}

			@Override
			public boolean loaded(ServerLevel level) {
				int[] a = o.world(0, 0), b = o.world(Level9Places.W - 1, Level9Places.D - 1);
				for (int x = Math.min(a[0], b[0]) >> 4; x <= Math.max(a[0], b[0]) >> 4; x++) {
					for (int z = Math.min(a[1], b[1]) >> 4; z <= Math.max(a[1], b[1]) >> 4; z++) {
						if (!level.areEntitiesLoaded(ChunkPos.pack(x, z))) return false;
					}
				}
				return true;
			}

			@Override
			public List<Person> people(ServerLevel level) {
				return Level9Camp.people(level, o);
			}

			@Override
			public boolean is(Person person, String role) {
				return Level9Camp.is(person, role);
			}

			@Override
			public long away(ServerLevel level, String role) {
				State s = STATES.getOrDefault(level, Map.of()).get(o.name());
				return s == null || !role.equals(plan.goes()) ? 0 : s.trip.away.size();
			}

			@Override
			public BlockPos spot(ServerLevel level, String role, int index) {
				return Level9Camp.spot(level, o, role, index);
			}

			@Override
			public BlockPos entry(ServerLevel level) {
				// in off the street, at the gate
				return pos(level, o, Level9Places.DOORWAY, -2);
			}

			@Override
			public @Nullable Person spawn(ServerLevel level, String role, String look, BlockPos at) {
				return Level9Camp.spawn(level, o.kind(), role, look, at);
			}
		};
	}

	/** A settlement's trips: the outpost's scavengers to the houses down the street, the medical center's guards on patrol. */
	private static Trips.Kind kind(ServerLevel level, Place o) {
		boolean outpost = o.kind() == Kind.S93;
		return new Trips.Kind() {
			@Override
			public Trips.Home home() {
				return new Trips.Home() {
					@Override
					public boolean is(Person person, String role) {
						return Level9Camp.is(person, role);
					}

					@Override
					public String look(Person person) {
						return Level9Camp.look(person);
					}

					@Override
					public @Nullable Person spawn(ServerLevel l, String role, String look, BlockPos at) {
						return Level9Camp.spawn(l, o.kind(), role, look, at);
					}

					@Override
					public BlockPos middle() {
						return Level9Camp.middle(level, o);
					}

					@Override
					public Vec3 out(boolean east) {
						// Out of the gate and along the front of the lots to the corner; the street (a step lower) is
						// beyond Routes' flat ground, so they go out of sight there.
						return Vec3.atBottomCenterOf(pos(level, o, east ? Level9Places.W - 1 : 0, 0));
					}
				};
			}

			@Override
			public String role() {
				return PLANS.get(o.kind()).goes();
			}

			@Override
			public int tripTicks() {
				return TRIP_TICKS;
			}

			@Override
			public int restTicks() {
				return REST_TICKS;
			}

			@Override
			public double lost() {
				return o.kind() == Kind.CLINIC || o.kind() == Kind.AEG ? GUARD_LOST : LOST;
			}

			@Override
			public void start(ServerLevel l, Trips.Trip trip, List<Person> going, long now) {
				trip.east = l.getRandom().nextBoolean();
			}

			@Override
			public void home(ServerLevel l, Trips.Trip trip, List<Person> back, int lost, long now) {
				if (lost > 0) state(l, o).lostAt = now;
				if (o.kind() == Kind.SHOP) {
					// what a carrier who did not come back was bringing is short until the next trip brings it
					Map<String, String> shorts = SHORT.computeIfAbsent(l, k -> new HashMap<>());
					if (lost > 0) shorts.put(o.name(), STALL_ORDER.get(l.getRandom().nextInt(STALL_ORDER.size())));
					else shorts.remove(o.name());
					return;
				}
				if (!outpost) {
					for (Person p : back) if (l.getRandom().nextDouble() < HURT) p.setHealth(Math.max(1, p.getHealth() - 6));
					return;
				}
				BlockPos m = Level9Camp.middle(l, o);
				Camps.stock(Level9.KEY, m).add(Good.FOOD, back.size());
				Camps.stock(Level9.KEY, m).add(Good.WATER, back.size());
				for (Person p : back) if (l.getRandom().nextDouble() < SICK) sendToClinic(l, p);
				List<Person> lodgers = people(l, o).stream().filter(p -> Level9Camp.is(p, "lodger")).toList();
				if (lost > 0 && !lodgers.isEmpty()) {
					// one of the lodgers is taken on in the lost one's place
					Person p = lodgers.getFirst();
					p.removeTag(ROLE + "lodger");
					p.addTag(ROLE + "scavenger");
					p.setCustomName(Component.translatable("resident.noclip_backrooms.l9_scavenger"));
				} else if (lodgers.size() > 1 && l.getRandom().nextDouble() < LEAVES) {
					// and now and then one of them is simply gone
					lodgers.getLast().discard();
				}
			}
		};
	}

	/** Puts one of a settlement's people into the world (then the tags: tagging first gets them cleared on load). */
	static @Nullable Person spawn(ServerLevel level, Kind kind, String role, String look, BlockPos at) {
		Person person = People.type(look).create(level, EntitySpawnReason.EVENT);
		if (person == null) return null;
		person.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
		person.setNoAi(true);
		person.setInvulnerable(PLANS.get(kind).immortal().contains(role));
		person.setCustomName(Component.translatable("resident.noclip_backrooms.l9_" + role));
		person.setCustomNameVisible(true);
		person.setPersistenceRequired();
		level.addFreshEntity(person);
		person.addTag(tag(kind));
		person.addTag(ROLE + role);
		// The clinician serves at the desk (core.trade.Shops answers the click: core.sickness.Clinic and the shop).
		if (role.equals("clinician")) person.addTag(ShopRole.L9_CLINIC.tag());
		if (STALLS.containsKey(role)) person.addTag(STALLS.get(role).tag());
		if (role.equals("quartermaster")) person.addTag(ShopRole.L9_AEG.tag());
		if (role.equals("host")) person.addTag(ShopRole.L9_HOST.tag());
		return person;
	}

	// --- tests --------------------------------------------------------------------------------------------------

	static void startNow(ServerLevel level, Place o) {
		state(level, o).trip.rest = 0;
	}

	static void endTripNow(ServerLevel level, Place o, boolean allLost) {
		Trips.Trip t = state(level, o).trip;
		if (!t.away.isEmpty() && t.leaving.isEmpty()) Trips.home(level, kind(level, o), t, level.getGameTime(), () -> allLost ? 0 : 1);
	}

	static int leavingOrAway(ServerLevel level, Place o) {
		Trips.Trip t = state(level, o).trip;
		return t.leaving.size() + t.away.size();
	}

	static int awayNow(ServerLevel level, Place o) {
		return state(level, o).trip.away.size();
	}

	static void shortNow(ServerLevel level, Place o, @Nullable String stall) {
		if (stall == null) SHORT.computeIfAbsent(level, k -> new HashMap<>()).remove(o.name());
		else SHORT.computeIfAbsent(level, k -> new HashMap<>()).put(o.name(), stall);
	}

	/** Lets them talk again now; whether they did on the next second shows in {@link #talked}. */
	static void talkNow(ServerLevel level, Place o) {
		state(level, o).nextTalk = 0;
	}

	static boolean talked(ServerLevel level, Place o) {
		return state(level, o).nextTalk > level.getGameTime();
	}

	static boolean reminded(ServerPlayer player) {
		return REMINDED.getOrDefault(player.getUUID(), 0L) > player.level().getGameTime();
	}

	static void forgetReminded(ServerPlayer player) {
		REMINDED.remove(player.getUUID());
	}

	static void setShortHandedNow(ServerLevel level, Place o, boolean on) {
		if (on) FORCE_SHORT.add(o.name());
		else FORCE_SHORT.remove(o.name());
		syncShortNotice(level, o);
	}

	static void readyOrderNow(ServerPlayer player) {
		ORDERS.computeIfPresent(player.getUUID(), (u, o) -> new SupplyOrder(player.level().getGameTime() - 1));
	}

}
