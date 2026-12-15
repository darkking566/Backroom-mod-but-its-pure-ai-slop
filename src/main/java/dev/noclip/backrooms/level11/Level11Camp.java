package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.core.LongBedBlock;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.org.OrgStanding;
import dev.noclip.backrooms.core.org.Organization;
import dev.noclip.backrooms.core.org.Orgs;
import dev.noclip.backrooms.core.people.Newcomers;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.core.trade.ShopRole;
import dev.noclip.backrooms.core.trade.Shops;
import dev.noclip.backrooms.level11.Level11Bases.Base;
import dev.noclip.backrooms.level11.Level11Bases.Frame;
import dev.noclip.backrooms.level11.Level11Bases.Spot;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The bases' people (B14–B17): everyone in Level11Bases.spots brought in the first time a player comes near, a
 * newcomer for anyone gone (core.people.Newcomers); they live through core.people.NpcLife (pacing, facing, greeting) and
 * their counters through core.org (organizations) and core.trade (stalls). Also the capital's free rations (once a day:
 * basic food, and clothes for whoever has none, 原文) and U.E.C.'s gate, which turns M.E.G.'s people away.
 */
public final class Level11Camp {
	static final String BASE = "noclip_backrooms_l11_base_", ROLE = "noclip_backrooms_l11_role_";
	/** How near a player must be for a base to be filled. */
	static final int NEAR = 96;
	private static final int BED_REST_COOLDOWN = 6000;
	private static final int BNTG_COIN_COOLDOWN = 12000;
	private static final Map<UUID, Long> RATIONED = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> TURNED = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> BED_REST_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> COIN_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> AMBER_TIP = ServerState.track(new HashMap<>());

	private Level11Camp() {
	}

	static void register() {
		PlayerTicks.register(Level11Camp::tick);
		Shops.action(ShopRole.L11_RATION, Level11Camp::ration);
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND
					|| !(world instanceof ServerLevel level) || !Level11.is(level)
					|| !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			BlockPos pos = hit.getBlockPos();
			BlockState state = level.getBlockState(pos);
			if (Level11Bases.around(pos.getX(), pos.getZ()) == Base.CAPITAL) {
				if (state.is(Level11Blocks.prop("notice_board"))) {
					openNoticeBoard(level, sp, pos);
					return InteractionResult.SUCCESS;
				}
				if (state.getBlock() instanceof LongBedBlock) {
					restCapitalBed(level, sp);
					return InteractionResult.SUCCESS;
				}
			}
			return InteractionResult.PASS;
		});
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND
					|| !(world instanceof ServerLevel level) || !Level11.is(level)
					|| !(player instanceof ServerPlayer sp) || !(entity instanceof Person p)) return InteractionResult.PASS;
			return interactPerson(level, sp, p);
		});
	}

	static void openNoticeBoard(ServerLevel level, ServerPlayer player, BlockPos pos) {
		Orgs.open(player, "l11_capital", "board", pos);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.capital.missing_header").withStyle(ChatFormatting.YELLOW));
		for (String name : Level11Micro.missingList(level)) {
			player.sendSystemMessage(Component.literal("  • " + name).withStyle(ChatFormatting.GRAY));
		}
	}

	static boolean restCapitalBed(ServerLevel level, ServerPlayer player) {
		long now = level.getGameTime();
		if (now < BED_REST_CD.getOrDefault(player.getUUID(), 0L)) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.capital.rest_cd").withStyle(ChatFormatting.GRAY));
			return false;
		}
		BED_REST_CD.put(player.getUUID(), now + BED_REST_COOLDOWN);
		PlayerRpg.restoreSanity(player, 15.0F);
		level.playSound(null, player.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.7F, 1.0F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.capital.rested").withStyle(ChatFormatting.GREEN));
		return true;
	}

	static InteractionResult interactPerson(ServerLevel level, ServerPlayer player, Person p) {
		if (is(p, "l11_amber_teacher")) {
			int idx = AMBER_TIP.getOrDefault(player.getUUID(), 0) % 4;
			AMBER_TIP.put(player.getUUID(), (idx + 1) % 4);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.amber.tip." + idx).withStyle(ChatFormatting.AQUA));
			return InteractionResult.SUCCESS;
		}
		long now = level.getGameTime();
		boolean outpostNpc = p.entityTags().contains(BASE + Base.BETA.name())
				|| p.entityTags().contains(BASE + Base.BNTG.name())
				|| p.entityTags().contains(BASE + Base.UEC.name());
		if (outpostNpc && !player.getInventory().contains(s -> s.is(Level11Blocks.OUTPOST_RECEIPT))) {
			Organization cap = Orgs.get("l11_capital");
			Organization.Job deliver = cap == null ? null : cap.job("deliver_outpost");
			if (deliver != null && Orgs.standing(player).jobState(cap, deliver, now) == OrgStanding.JobState.OPEN) {
				give(player, new ItemStack(Level11Blocks.OUTPOST_RECEIPT));
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.capital.receipt_got").withStyle(ChatFormatting.GREEN));
			}
		}
		if (p.entityTags().contains(BASE + Base.BNTG.name()) && now >= COIN_CD.getOrDefault(player.getUUID(), 0L)
				&& !player.getInventory().contains(s -> s.is(Level11Blocks.STAMPED_COIN))) {
			COIN_CD.put(player.getUUID(), now + BNTG_COIN_COOLDOWN);
			give(player, new ItemStack(Level11Blocks.STAMPED_COIN));
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.bntg.stamped_coin").withStyle(ChatFormatting.GOLD));
		}
		return InteractionResult.PASS;
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level11.is(level)) return;
		long now = level.getGameTime();
		if (now % 10 == 0) gate(level, player, now);
		// the first player in the level fills the bases near anyone, once a second
		if (now % 20 != 0 || level.players().getFirst() != player) return;
		long seed = Level11ChunkGenerator.planSeed(level.getChunkSource().randomState());
		for (Base base : Base.values()) {
			BlockPos middle = middle(seed, base);
			boolean near = level.players().stream().anyMatch(p -> p.blockPosition().distManhattan(middle) < NEAR * 2
					&& p.blockPosition().closerThan(middle, NEAR));
			if (near) Newcomers.fill(level, place(level, seed, base));
		}
	}

	static BlockPos middle(long seed, Base base) {
		Frame f = Level11Bases.frame(seed, base);
		return new BlockPos(f.x(f.w() / 2, f.d() / 2), Level11Layout.GROUND + 1, f.z(f.w() / 2, f.d() / 2));
	}

	static AABB box(long seed, Base base) {
		Level11Layout.Cell c = Level11Layout.cell(seed, base.i, base.j);
		return new AABB(c.x0(), Level11Layout.GROUND - 2, c.z0(), c.x1() + 1, Level11Layout.GROUND + 12, c.z1() + 1);
	}

	public static List<Person> people(ServerLevel level, long seed, Base base) {
		return level.getEntitiesOfClass(Person.class, box(seed, base), p -> p.isAlive() && p.entityTags().contains(BASE + base.name()));
	}

	public static boolean is(Person person, String role) {
		return person.entityTags().contains(ROLE + role);
	}

	static Newcomers.Place place(ServerLevel level, long seed, Base base) {
		List<Spot> spots = Level11Bases.spots(seed, base);
		return new Newcomers.Place() {
			@Override
			public String name() {
				return "l11_" + base.name();
			}

			@Override
			public List<String[]> roster() {
				return spots.stream().map(s -> new String[] {s.role(), s.look()}).toList();
			}

			@Override
			public boolean loaded(ServerLevel l) {
				Level11Layout.Cell c = Level11Layout.cell(seed, base.i, base.j);
				int y = Level11Layout.GROUND + 1;
				return l.isPositionEntityTicking(new BlockPos(c.x0(), y, c.z0()))
						&& l.isPositionEntityTicking(new BlockPos(c.x1(), y, c.z0()))
						&& l.isPositionEntityTicking(new BlockPos(c.x0(), y, c.z1()))
						&& l.isPositionEntityTicking(new BlockPos(c.x1(), y, c.z1()))
						&& spots.stream().allMatch(s -> l.isPositionEntityTicking(new BlockPos(s.x(), s.y(), s.z())));
			}

			@Override
			public List<Person> people(ServerLevel l) {
				return Level11Camp.people(l, seed, base);
			}

			@Override
			public boolean is(Person person, String role) {
				return Level11Camp.is(person, role);
			}

			@Override
			public long away(ServerLevel l, String role) {
				return 0;
			}

			@Override
			public BlockPos spot(ServerLevel l, String role, int index) {
				for (Spot s : spots) if (s.role().equals(role) && index-- == 0) return new BlockPos(s.x(), s.y(), s.z());
				return middle(seed, base);
			}

			@Override
			public BlockPos entry(ServerLevel l) {
				Frame f = Level11Bases.frame(seed, base);
				return new BlockPos(f.x(f.w() / 2, 2), Level11Layout.GROUND + 1, f.z(f.w() / 2, 2));
			}

			@Override
			public @Nullable Person spawn(ServerLevel l, String role, String look, BlockPos at) {
				Spot spot = spots.stream().filter(s -> s.role().equals(role)).findFirst().orElse(null);
				return spot == null ? null : Level11Camp.spawn(l, base, spot, at);
			}
		};
	}

	/** Puts one of a base's people into the world (then the tags: tagging first gets them cleared on load). */
	static @Nullable Person spawn(ServerLevel level, Base base, Spot spot, BlockPos at) {
		float yaw = Level11Places.yaw(spot.facing());
		Person person;
		if (spot.kind().startsWith("org:")) {
			person = Orgs.spawnPerson(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, spot.kind().substring(4));
			if (person == null) return null;
		} else {
			person = People.type(spot.look()).create(level, EntitySpawnReason.EVENT);
			if (person == null) return null;
			person.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
			person.setNoAi(true);
			person.setInvulnerable(!spot.kind().equals("live"));
			person.setPersistenceRequired();
			person.setCustomName(Component.translatable("resident.noclip_backrooms." + spot.role()));
			person.setCustomNameVisible(true);
			level.addFreshEntity(person);
		}
		person.setYHeadRot(yaw);
		person.setYBodyRot(yaw);
		person.addTag(BASE + base.name());
		person.addTag(ROLE + spot.role());
		if (spot.kind().startsWith("shop:")) {
			ShopRole role = ShopRole.byId(spot.kind().substring(5));
			if (role != null) person.addTag(role.tag());
		}
		return person;
	}

	// --- the capital's rations --------------------------------------------------------------------------------------

	/** Once a day: bread and apples; a shirt for whoever has nothing on (原文「基本食材與衣物免費」). */
	static void ration(ServerPlayer player) {
		long day = player.level().getGameTime() / 24000;
		String said;
		if (RATIONED.getOrDefault(player.getUUID(), -1L) == day) said = "again";
		else {
			RATIONED.put(player.getUUID(), day);
			give(player, new ItemStack(Items.BREAD, 4));
			give(player, new ItemStack(Items.APPLE, 2));
			if (player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) give(player, new ItemStack(Items.LEATHER_CHESTPLATE));
			if (!player.getInventory().contains(s -> s.is(Items.WRITTEN_BOOK) && HANDBOOK.equals(s.get(net.minecraft.core.component.DataComponents.ITEM_NAME)))) {
				give(player, handbook());
			}
			said = "given";
		}
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.ration." + said));
	}

	private static final Component HANDBOOK = Component.translatable("book.noclip_backrooms.l11_handbook.title");

	/** The capital's newcomer's handbook (主檔第四節 6; written fresh, after the Wikidot page's advice). */
	static ItemStack handbook() {
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		String key = "book.noclip_backrooms.l11_handbook.";
		List<net.minecraft.server.network.Filterable<Component>> pages = new java.util.ArrayList<>();
		for (int i = 1; i <= 3; i++) pages.add(net.minecraft.server.network.Filterable.passThrough(Component.translatable(key + "page" + i)));
		book.set(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT, new net.minecraft.world.item.component.WrittenBookContent(
				net.minecraft.server.network.Filterable.passThrough(HANDBOOK.getString()), "?", 0, pages, true));
		book.set(net.minecraft.core.component.DataComponents.ITEM_NAME, HANDBOOK);
		return book;
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) player.drop(stack, false);
	}

	// --- U.E.C.'s gate -------------------------------------------------------------------------------------------------

	/** Whoever M.E.G. counts as its own is walked back out of Thebes while its guards stand (B17). */
	static void gate(ServerLevel level, ServerPlayer player, long now) {
		if (player.isCreative() || player.isSpectator()) return;
		long seed = Level11ChunkGenerator.planSeed(level.getChunkSource().randomState());
		if (Level11Bases.around(player.getBlockX(), player.getBlockZ()) != Base.UEC) return;
		if (Level11Bases.uecLetsIn(Orgs.member(player, "meg"), Orgs.favor(player, "meg"))) return;
		Frame f = Level11Bases.frame(seed, Base.UEC);
		int[] local = f.local(player.getBlockX(), player.getBlockZ());
		if (local[1] < 1 || local[0] < 0 || local[0] >= f.w()) return;
		if (people(level, seed, Base.UEC).stream().noneMatch(p -> is(p, "l11_uec_guard"))) return;
		int u = f.w() / 2, v = -3;
		player.teleportTo(level, f.x(u, v) + 0.5, Level11Layout.GROUND + 1, f.z(u, v) + 0.5, java.util.Set.of(),
				Level11Places.yaw(f.out()), player.getXRot(), true);
		if (now >= TURNED.getOrDefault(player.getUUID(), 0L)) {
			TURNED.put(player.getUUID(), now + 200);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.uec.turned_away").withStyle(ChatFormatting.RED));
		}
	}
}
