package dev.noclip.backrooms.core.story;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.field.FieldKit;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.radio.Radio;
import dev.noclip.backrooms.core.trade.ShopRole;
import dev.noclip.backrooms.level0.Level0;
import dev.noclip.backrooms.level0.Level0MissionHelper;
import dev.noclip.backrooms.level0.Level0Space;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

/**
 * The wanderer of Level 0 (docs/1-遊戲玩法/README.md, "遊戲進程：一切都在地圖裡"; the user, 2026-11-30): someone who
 * fell in and never got out, met somewhere out in the Lobby. He knows a way into Level 1, but nothing here is free:
 * first, photographs of places he wants to know are still there (the photo errands that were M.E.G.'s before). He
 * lends a camera, says roughly where each place is, takes the photos, then walks the team to a wall and makes it
 * flicker: the way through. Until then neither Level 1's flickering walls nor the oil vent let anyone through from
 * Level 0. Afterwards he is a merchant (core.trade.ShopRole.WANDERER: flashlights, walkie-talkies, batteries) and
 * points anyone who missed it at the wall.
 *
 * <p>One wanderer for each stretch of Level 0, placed when the first newcomer lands there. What he asked for and
 * what he has is kept in his entity tags, so it survives the world being saved.
 */
public final class Wanderer {
	/** Whether the wanderer (or anyone) has shown this player the way from Level 0 to Level 1. */
	public static final AttachmentType<Boolean> LED = AttachmentRegistry.create(BackroomsMod.id("wanderer_led"),
			builder -> builder.persistent(Codec.BOOL).copyOnDeath());
	public static final String TAG = "noclip_wanderer";
	static final String WANT = TAG + "_want_", GOT = TAG + "_got_", LEADING = TAG + "_leading", DONE = TAG + "_done";
	/** What he may ask to have photographed in Level 0 (scene ids of core.field.Evidence); he asks for two. */
	static final List<String> ERRANDS = List.of("manila_room", "pitfalls", "chasm_rift");
	static final int ASKS = 2;
	/** How far from the landing he waits, in blocks. */
	private static final int NEAR = 45, FAR = 80;
	/** How far from him the wall he takes the team to may be, and how long he tries to walk there. */
	private static final int WALL_NEAREST = 12, WALL_FARTHEST = 32, LEAD_TICKS = 20 * 120;
	/** How close someone must keep for him to walk on. */
	private static final double KEEP_UP = 12;
	private static final Map<String, UUID> BY_STRETCH = new HashMap<>();
	private static final Map<String, BlockPos> PLACED = new HashMap<>();
	private static final Map<UUID, Lead> LEADS = new HashMap<>();
	private static final Map<UUID, Integer> LAST_SAID = new HashMap<>();
	/** Where each wanderer who has shown the way keeps shop: in the Manila Room (the user, 2026-12-01). */
	private static final Map<UUID, BlockPos> SHOP = new HashMap<>();
	/** Close enough to his spot to count as there; and how near someone must be for him to walk rather than be moved. */
	private static final double AT_SHOP = 6, WATCHED = 24;

	/** Taking the team to a wall: where it is, where to stand in front of it, and since when. */
	private record Lead(String stretch, BlockPos wall, BlockPos front, int since) {
	}

	private Wanderer() {
	}

	static void register() {
		FirstTrip.onNewcomer(player -> {
			if (player.level() instanceof ServerLevel level && Level0.is(level)) ensure(level, player.blockPosition());
		});
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			BY_STRETCH.clear();
			PLACED.clear();
			LEADS.clear();
			LAST_SAID.clear();
			SHOP.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(Wanderer::tick);
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(
				Commands.literal("backrooms").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("wanderer")
								.then(Commands.literal("spawn").executes(ctx -> {
									ServerPlayer p = ctx.getSource().getPlayerOrException();
									return spawn(p.level(), p.blockPosition().relative(p.getDirection(), 3)) != null ? 1 : 0;
								}))
								.then(Commands.literal("led").executes(ctx -> {
									ctx.getSource().getPlayerOrException().setAttached(LED, true);
									return 1;
								})))));
	}

	/**
	 * Whether this player may take a way from Level 0 into Level 1: someone has shown them (or, from before the
	 * wanderer came in, they had been home with a radio from M.E.G., so they knew their way about already).
	 */
	public static boolean led(ServerPlayer player) {
		return Boolean.TRUE.equals(player.getAttached(LED)) || Boolean.TRUE.equals(player.getAttached(Radio.ISSUED));
	}

	// ------------------------------------------------------------------ where he is

	/** Puts a wanderer in this stretch of Level 0 if it has none yet, out of sight of the landing. */
	static Person ensure(ServerLevel level, BlockPos landing) {
		String stretch = level.dimension().identifier().getPath();
		UUID known = BY_STRETCH.get(stretch);
		if (known != null) return level.getEntity(known) instanceof Person p ? p : null;
		RandomSource random = level.getRandom();
		for (int attempt = 0; attempt < 12; attempt++) {
			double angle = random.nextDouble() * Math.PI * 2;
			double distance = NEAR + random.nextDouble() * (FAR - NEAR);
			int x = Level0Space.template((int) Math.round(landing.getX() + Math.cos(angle) * distance));
			int z = Level0Space.template((int) Math.round(landing.getZ() + Math.sin(angle) * distance));
			BlockPos spot = floorNear(level, new BlockPos(x, landing.getY(), z), 8);
			if (spot == null) continue;
			Person person = spawn(level, spot);
			if (person != null) return person;
		}
		return null;
	}

	/** Open floor with headroom at or near {@code around}, on the same storey; null if there is none. */
	static BlockPos floorNear(ServerLevel level, BlockPos around, int reach) {
		level.getChunk(around);
		for (int r = 0; r <= reach; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					for (int dy = -1; dy <= 1; dy++) {
						BlockPos at = around.offset(dx, dy, dz);
						if (!level.isLoaded(at)) continue;
						if (!level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir()) continue;
						if (!level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) continue;
						return at;
					}
				}
			}
		}
		return null;
	}

	static Person spawn(ServerLevel level, BlockPos at) {
		Person person = People.type(ShopRole.WANDERER.look()).create(level, EntitySpawnReason.EVENT);
		if (person == null) return null;
		person.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
		person.setInvulnerable(true);
		person.setPersistenceRequired();
		person.setCustomName(Component.translatable("wanderer.noclip_backrooms.name"));
		person.setCustomNameVisible(true);
		person.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.LANTERN));
		var range = person.getAttribute(Attributes.FOLLOW_RANGE);
		if (range != null) range.setBaseValue(48);
		level.addFreshEntity(person);
		// Tags after it is in the world: a tagged entity loading in is otherwise taken for one left over and removed.
		person.addTag(TAG);
		person.addTag(ShopRole.WANDERER.tag());
		BY_STRETCH.put(level.dimension().identifier().getPath(), person.getUUID());
		PLACED.put(level.dimension().identifier().getPath(), at.immutable());
		return person;
	}

	/** Where this stretch's wanderer was put (null: none yet), and him, if he is loaded. */
	public static BlockPos placed(ServerLevel level) {
		return PLACED.get(level.dimension().identifier().getPath());
	}

	public static Person find(ServerLevel level) {
		UUID id = BY_STRETCH.get(level.dimension().identifier().getPath());
		return id != null && level.getEntity(id) instanceof Person p ? p : null;
	}

	// ------------------------------------------------------------------ talking to him

	/**
	 * Someone right-clicked the wanderer (core.trade.Shops). Returns true when he had something to say instead of
	 * trading: everything until the way to Level 1 has been shown.
	 */
	public static boolean talk(ServerPlayer player, Person wanderer) {
		var tags = wanderer.entityTags();
		if (tags.contains(DONE)) {
			if (!led(player)) {
				player.setAttached(LED, true);
				say(player, Component.translatable("wanderer.noclip_backrooms.after"));
			}
			return false;
		}
		if (tags.contains(LEADING)) {
			if (!LEADS.containsKey(wanderer.getUUID())) startLeading(wanderer);
			say(player, Component.translatable("wanderer.noclip_backrooms.follow"));
			return true;
		}
		List<String> wanted = wanted(wanderer);
		if (wanted.isEmpty()) {
			List<String> pool = new ArrayList<>(ERRANDS);
			java.util.Collections.shuffle(pool, new java.util.Random(wanderer.getUUID().getLeastSignificantBits()));
			for (String errand : pool.subList(0, ASKS)) wanderer.addTag(WANT + errand);
			wanted = wanted(wanderer);
			say(player, Component.translatable("wanderer.noclip_backrooms.greet.0"));
			say(player, Component.translatable("wanderer.noclip_backrooms.greet.1"));
			say(player, Component.translatable("wanderer.noclip_backrooms.ask", names(wanted)));
		}
		handIn(player, wanderer, wanted);
		List<String> missing = missing(wanderer);
		if (missing.isEmpty()) {
			say(player, Component.translatable("wanderer.noclip_backrooms.thanks"));
			wanderer.addTag(LEADING);
			startLeading(wanderer);
			return true;
		}
		if (!hasCamera(player)) {
			ItemStack camera = new ItemStack(FieldKit.CAMERA);
			if (!player.getInventory().add(camera)) player.drop(camera, false);
			say(player, Component.translatable("wanderer.noclip_backrooms.camera"));
		}
		say(player, Component.translatable("wanderer.noclip_backrooms.missing", names(missing)));
		for (String errand : missing) {
			Component where = where(player.level(), wanderer, errand);
			if (where != null) say(player, where);
		}
		return true;
	}

	/** What he asked to have photographed. */
	public static List<String> wanted(Person wanderer) {
		List<String> out = new ArrayList<>();
		for (String errand : ERRANDS) if (wanderer.entityTags().contains(WANT + errand)) out.add(errand);
		return out;
	}

	/** What he asked for and has not had yet. */
	static List<String> missing(Person wanderer) {
		List<String> out = new ArrayList<>();
		for (String errand : wanted(wanderer)) if (!wanderer.entityTags().contains(GOT + errand)) out.add(errand);
		return out;
	}

	/** Takes from the player's inventory every photo he still wants, one of each. */
	static void handIn(ServerPlayer player, Person wanderer, List<String> wanted) {
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.is(FieldKit.PHOTO)) continue;
			String subject = subject(stack);
			if (!wanted.contains(subject) || wanderer.entityTags().contains(GOT + subject)) continue;
			wanderer.addTag(GOT + subject);
			inventory.removeItem(i, 1);
			say(player, Component.translatable("wanderer.noclip_backrooms.took", Component.translatable("scene.noclip_backrooms." + subject)));
		}
	}

	static String subject(ItemStack photo) {
		CustomData data = photo.get(DataComponents.CUSTOM_DATA);
		return data == null ? "" : data.copyTag().getStringOr("subject", "");
	}

	private static boolean hasCamera(ServerPlayer player) {
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) if (inventory.getItem(i).is(FieldKit.CAMERA)) return true;
		return false;
	}

	private static MutableComponent names(List<String> errands) {
		MutableComponent out = Component.empty();
		for (int i = 0; i < errands.size(); i++) {
			if (i > 0) out.append(Component.translatable("wanderer.noclip_backrooms.and"));
			out.append(Component.translatable("scene.noclip_backrooms." + errands.get(i)));
		}
		return out;
	}

	/** "The manila room: north-east, about 120 steps", from where he stands; null if he knows of none. */
	static Component where(ServerLevel level, Person wanderer, String errand) {
		int[] at = Level0MissionHelper.findNearestFeature(level, wanderer.getBlockX(), wanderer.getBlockZ(), errand);
		if (at == null) return null;
		double dx = Level0Space.nearest(at[0] - wanderer.getX()), dz = Level0Space.nearest(at[1] - wanderer.getZ());
		int steps = (int) Math.round(Math.hypot(dx, dz) / 10.0) * 10;
		return Component.translatable("wanderer.noclip_backrooms.where", Component.translatable("scene.noclip_backrooms." + errand),
				Component.translatable("wanderer.noclip_backrooms.dir." + compass(dx, dz)), Math.max(10, steps));
	}

	/** Which of eight ways (0 north, clockwise) a step of (dx, dz) goes. */
	static int compass(double dx, double dz) {
		double degrees = Math.toDegrees(Math.atan2(dx, -dz));
		return Math.floorMod((int) Math.round(degrees / 45.0), 8);
	}

	private static void say(ServerPlayer player, Component line) {
		player.sendSystemMessage(Component.translatable("wanderer.noclip_backrooms.says").withStyle(ChatFormatting.GOLD)
				.append(" ").append(line.copy().withStyle(ChatFormatting.WHITE)));
	}

	// ------------------------------------------------------------------ the walk to the wall

	private static void startLeading(Person wanderer) {
		if (!(wanderer.level() instanceof ServerLevel level)) return;
		BlockPos wall = dev.noclip.backrooms.level1.FlickeringWalls.wallNear(level, wanderer.blockPosition(), WALL_NEAREST, WALL_FARTHEST, level.getRandom());
		if (wall == null) wall = dev.noclip.backrooms.level1.FlickeringWalls.wallNear(level, wanderer.blockPosition(), 2, WALL_FARTHEST + 16, level.getRandom());
		if (wall == null) return;
		Direction side = dev.noclip.backrooms.level1.FlickeringWalls.openSide(level, wall);
		BlockPos front = side == null ? wall : wall.relative(side);
		LEADS.put(wanderer.getUUID(), new Lead(level.dimension().identifier().getPath(), wall, front, level.getServer().getTickCount()));
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		if (now % 10 != 0) return;
		for (var it = LEADS.entrySet().iterator(); it.hasNext(); ) {
			var entry = it.next();
			Lead lead = entry.getValue();
			ServerLevel level = null;
			for (ServerLevel l : server.getAllLevels()) {
				if (l.dimension().identifier().getPath().equals(lead.stretch())) level = l;
			}
			Entity entity = level == null ? null : level.getEntity(entry.getKey());
			if (!(entity instanceof Person wanderer) || !wanderer.isAlive()) {
				it.remove();
				continue;
			}
			ServerPlayer nearest = null;
			for (ServerPlayer p : level.players()) {
				if (p.isSpectator()) continue;
				if (nearest == null || p.distanceToSqr(wanderer) < nearest.distanceToSqr(wanderer)) nearest = p;
			}
			boolean arrived = wanderer.position().distanceTo(Vec3.atBottomCenterOf(lead.front())) <= 2.0;
			boolean late = now - lead.since() > LEAD_TICKS;
			if (arrived || late) {
				BlockPos wall = lead.wall();
				if (late && !arrived) {
					BlockPos near = dev.noclip.backrooms.level1.FlickeringWalls.wallNear(level, wanderer.blockPosition(), 1, 12, level.getRandom());
					if (near != null) wall = near;
				}
				wanderer.getNavigation().stop();
				dev.noclip.backrooms.level1.FlickeringWalls.openLasting(level, wall);
				wanderer.removeTag(LEADING);
				wanderer.addTag(DONE);
				for (ServerPlayer p : level.players()) {
					p.setAttached(LED, true);
					if (p.distanceTo(wanderer) < 48) {
						say(p, Component.translatable("wanderer.noclip_backrooms.here"));
						say(p, Component.translatable("wanderer.noclip_backrooms.home"));
					}
				}
				wanderer.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(wall.above()));
				it.remove();
				continue;
			}
			if (nearest != null && nearest.distanceTo(wanderer) <= KEEP_UP) {
				if (now % 20 == 0) wanderer.getNavigation().moveTo(lead.front().getX() + 0.5, lead.front().getY(), lead.front().getZ() + 0.5, 0.8);
			} else {
				wanderer.getNavigation().stop();
				if (nearest != null) {
					wanderer.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, nearest.getEyePosition());
					Integer last = LAST_SAID.get(wanderer.getUUID());
					if (nearest.distanceTo(wanderer) < 40 && (last == null || now - last > 200)) {
						LAST_SAID.put(wanderer.getUUID(), now);
						say(nearest, Component.translatable("wanderer.noclip_backrooms.wait"));
					}
				}
			}
		}
		if (now % 40 == 0) goToShop(server);
		// While he waits to be found: a music box, now and then, carrying down the corridors.
		if (now % 160 == 0) {
			for (ServerLevel level : dev.noclip.backrooms.core.BackroomsDimensions.activeLevels(server, "0")) {
				UUID id = BY_STRETCH.get(level.dimension().identifier().getPath());
				if (id == null || !(level.getEntity(id) instanceof Person wanderer) || wanderer.entityTags().contains(DONE)) continue;
				float pitch = 0.5F + level.getRandom().nextInt(4) * 0.125F;
				level.playSound(null, wanderer.getX(), wanderer.getY() + 1, wanderer.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 1.6F, pitch);
			}
		}
	}

	// ------------------------------------------------------------------ back to the Manila Room

	/**
	 * Once he has shown the way he goes back to the Manila Room and trades there (the user, 2026-12-01). With someone
	 * near he walks; out of everyone's sight he is simply there. The spot is worked out once for each of them.
	 */
	private static void goToShop(MinecraftServer server) {
		for (ServerLevel level : dev.noclip.backrooms.core.BackroomsDimensions.activeLevels(server, "0")) {
			List<Person> done = new ArrayList<>();
			for (Entity entity : level.getAllEntities()) {
				if (entity instanceof Person p && p.isAlive() && p.entityTags().contains(TAG) && p.entityTags().contains(DONE)) done.add(p);
			}
			for (Person wanderer : done) {
				if (LEADS.containsKey(wanderer.getUUID())) continue;
				BlockPos shop = SHOP.get(wanderer.getUUID());
				if (shop == null) {
					BlockPos column = dev.noclip.backrooms.level0.Level0MissionHelper.manilaShop(level, wanderer.getBlockX(), wanderer.getBlockZ());
					shop = column == null ? null : floorNear(level, column, 4);
					if (shop == null) continue;
					SHOP.put(wanderer.getUUID(), shop);
				}
				Vec3 spot = Vec3.atBottomCenterOf(shop);
				if (wanderer.position().distanceTo(spot) <= AT_SHOP) {
					wanderer.getNavigation().stop();
					continue;
				}
				boolean watched = false;
				for (ServerPlayer p : level.players()) watched |= !p.isSpectator() && p.distanceTo(wanderer) < WATCHED;
				if (watched) {
					wanderer.getNavigation().moveTo(spot.x, spot.y, spot.z, 0.7);
				} else {
					wanderer.getNavigation().stop();
					wanderer.teleportTo(spot.x, spot.y, spot.z);
				}
			}
		}
	}

	/** Where this wanderer keeps shop, once he has gone there (null: not yet). For tests. */
	public static BlockPos shop(Person wanderer) {
		return shop(wanderer.getUUID());
	}

	public static BlockPos shop(UUID wanderer) {
		return SHOP.get(wanderer);
	}
}
