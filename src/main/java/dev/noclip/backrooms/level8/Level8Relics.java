package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.lightguide.LightGuide;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.Rotations;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What lives in the B16 landmarks (Level8Landmarks):
 * <ul>
 *   <li>The neat corpses (附件 #11): a seated body in the orange caving suit, a dented skull; once, his backpack (a
 *       flashlight and spare batteries) and his suit are yours to take, for 5 sanity.</li>
 *   <li>The kazoo under the notched stalactite in the stone instrument cave (附件 #16), once per opening of the level.</li>
 *   <li>The stone wind chime (微小事件 5): brush against it and the cave rings for a long while; anything hostile near
 *       comes to see.</li>
 *   <li>The glimmer guide in the Multidimensional Path (附件 #12): a blue-green glow hovering in the next passage toward
 *       the way out.</li>
 * </ul>
 * <p>shortcut: the guide is particles, not a creature; the corpse's backpack holds no heater (there is no heater item
 * yet), only a flashlight and batteries; the state is in memory, so a rebuilt level (empty for a while) has its
 * corpses dressed and its kazoo back.
 */
final class Level8Relics {
	static final String CORPSE_TAG = "noclip_backrooms.l8_corpse";
	static final String PATH_GUIDE_TAG = "noclip_backrooms.l8_path_guide";
	static final float STRIP_SANITY = 5;
	static final int CHIME_TICKS = 8 * 20, CHIME_REACH = 48;
	/** How near a player must be for the corpses and the kazoo to be laid out. */
	private static final double NEAR = 64;

	private static final class State {
		final Set<Integer> laid = new HashSet<>(), stripped = new HashSet<>();
		boolean kazoo;
		long chimeUntil;
		@Nullable UUID pathGuideId;
		final Map<UUID, Long> clicked = new HashMap<>();
	}

	private static final Map<ServerLevel, State> STATES = ServerState.track(new WeakHashMap<>());

	private Level8Relics() {
	}

	static void register() {
		PlayerTicks.register(Level8Relics::tick);
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || !(entity instanceof ArmorStand stand) || !stand.entityTags().contains(CORPSE_TAG)) return InteractionResult.PASS;
			if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
			ServerLevel level = (ServerLevel) world;
			State s = state(level);
			long now = level.getGameTime();
			Long last = s.clicked.put(sp.getUUID(), now);
			if (last != null && now - last < 5 && now >= last) return InteractionResult.SUCCESS;
			strip(level, s, sp, stand);
			return InteractionResult.SUCCESS;
		});
	}

	private static State state(ServerLevel level) {
		return STATES.computeIfAbsent(level, l -> new State());
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level) || player.isSpectator()) return;
		State s = state(level);
		Vec3 me = player.position();
		if (player.tickCount % 20 == 0) {
			var corpses = Level8Landmarks.corpses();
			for (int i = 0; i < corpses.size(); i++) {
				if (!s.laid.contains(i) && corpses.get(i).at().distanceToSqr(me) < NEAR * NEAR && level.isLoaded(net.minecraft.core.BlockPos.containing(corpses.get(i).at()))) {
					lay(level, i, corpses.get(i));
					s.laid.add(i);
				}
			}
			Vec3 kazoo = Level8Landmarks.kazooSpot();
			if (!s.kazoo && kazoo.distanceToSqr(me) < NEAR * NEAR && level.isLoaded(net.minecraft.core.BlockPos.containing(kazoo))) {
				ItemEntity item = new ItemEntity(level, kazoo.x, kazoo.y + 0.1, kazoo.z, new ItemStack(Level8Items.KAZOO), 0, 0, 0);
				item.setUnlimitedLifetime();
				level.addFreshEntity(item);
				s.kazoo = true;
			}
		}
		// The wind chime: walking into it (its chain hangs at the instrument cave's middle).
		Vec3 chime = chime();
		long now = level.getGameTime();
		if (now >= s.chimeUntil && Math.abs(me.x - chime.x) < 0.8 && Math.abs(me.z - chime.z) < 0.8 && Math.abs(me.y - chime.y) < 2.5) ring(level, s, now);
		if (now < s.chimeUntil && (s.chimeUntil - now) % 15 == 0 && level.players().getFirst() == player) {
			float fade = (s.chimeUntil - now) / (float) CHIME_TICKS;
			level.playSound(null, chime.x, chime.y, chime.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 2.5F * fade + 0.3F, 0.5F + level.getRandom().nextFloat() * 0.4F);
		}
		// The glimmer guide (Entity 35): a real Light Guide hovers ahead and beckons toward the way out.
		if (player.tickCount % 8 == 0) {
			int cell = Level8Landmarks.mazeCell(player.getBlockX(), player.getBlockZ());
			if (cell >= 0 && Level8Landmarks.PATH.contains(player.getBlockX(), player.getBlockY(), player.getBlockZ())) {
				int next = Level8Landmarks.TOWARD_EXIT[cell];
				Vec3 at = next >= 0 ? Level8Landmarks.mazeMiddle(next) : doorway();
				updatePathGuide(level, s, player, at);
			}
		}
	}

	private static void updatePathGuide(ServerLevel level, State s, ServerPlayer player, Vec3 waypoint) {
		LightGuide guide = s.pathGuideId == null ? null
				: (level.getEntity(s.pathGuideId) instanceof LightGuide g && g.isAlive() ? g : null);
		if (guide == null) {
			var a = Level8Landmarks.PATH;
			AABB box = new AABB(a.minX(), a.minY(), a.minZ(), a.maxX() + 1.0, a.maxY() + 1.0, a.maxZ() + 1.0).inflate(4.0);
			var existing = level.getEntitiesOfClass(LightGuide.class, box,
					g -> g.isAlive() && g.entityTags().contains(PATH_GUIDE_TAG));
			if (!existing.isEmpty()) {
				guide = existing.getFirst();
				s.pathGuideId = guide.getUUID();
			}
		}
		if (guide == null) {
			Vec3 spawnPos = new Vec3(waypoint.x + 0.5, waypoint.y + 1.15, waypoint.z + 0.5);
			if (!level.isLoaded(net.minecraft.core.BlockPos.containing(spawnPos))) return;
			guide = Monsters.LIGHT_GUIDE.create(level, EntitySpawnReason.NATURAL);
			if (guide == null) return;
			guide.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
			guide.setPathAnchored(true);
			level.addFreshEntity(guide);
			guide.addTag(PATH_GUIDE_TAG);
			s.pathGuideId = guide.getUUID();
		}
		guide.setGuidedWaypoint(new Vec3(waypoint.x + 0.5, waypoint.y, waypoint.z + 0.5), player.getUUID());
	}

	/** Where the guide waits once you are in the last passage: the way out onto the walkway. */
	private static Vec3 doorway() {
		var a = Level8Landmarks.PATH;
		return new Vec3(Level8Landmarks.exitX(), a.floor(), a.minZ() - 1);
	}

	static Vec3 chime() {
		var a = Level8Landmarks.INSTRUMENTS;
		int z = a.minZ() + 4;
		return new Vec3(a.cx() + 0.5, a.floor() + Level8Landmarks.ground(a, a.cx(), z), z + 0.5);
	}

	private static void ring(ServerLevel level, State s, long now) {
		s.chimeUntil = now + CHIME_TICKS;
		Vec3 c = chime();
		level.playSound(null, c.x, c.y, c.z, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 3.0F, 0.6F);
		for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(c, c).inflate(CHIME_REACH), m -> m instanceof Enemy)) {
			mob.getNavigation().moveTo(c.x, c.y, c.z, 1.0);
		}
	}

	private static void lay(ServerLevel level, int index, Level8Landmarks.Corpse corpse) {
		// Sitting: the stand sunk so its hips are on the floor, legs out in front, head fallen forward.
		ArmorStand stand = new ArmorStand(level, corpse.at().x, corpse.at().y - 0.62, corpse.at().z);
		stand.setYRot(corpse.yaw());
		stand.setYBodyRot(corpse.yaw());
		stand.setNoBasePlate(true);
		stand.setShowArms(true);
		stand.setInvulnerable(true);
		stand.setLeftLegPose(new Rotations(-90, -8, 0));
		stand.setRightLegPose(new Rotations(-90, 8, 0));
		stand.setLeftArmPose(new Rotations(-20, 0, -8));
		stand.setRightArmPose(new Rotations(-20, 0, 8));
		stand.setHeadPose(new Rotations(28, 12, 0));
		stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.SKELETON_SKULL));
		stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Level8Items.CAVING_SUIT));
		stand.setItemSlot(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS));
		stand.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
		level.addFreshEntity(stand);
		stand.addTag(CORPSE_TAG);
		stand.addTag(CORPSE_TAG + "." + index);
	}

	private static ItemStack dyed(net.minecraft.world.item.Item item) {
		ItemStack stack = new ItemStack(item);
		stack.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(0xE0701E));
		return stack;
	}

	private static void strip(ServerLevel level, State s, ServerPlayer player, ArmorStand stand) {
		int index = -1;
		for (String tag : stand.entityTags()) if (tag.startsWith(CORPSE_TAG + ".")) index = Integer.parseInt(tag.substring(CORPSE_TAG.length() + 1));
		if (!s.stripped.add(index)) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_corpse.empty"));
			return;
		}
		stand.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		give(player, new ItemStack(Level8Items.CAVING_SUIT));
		give(player, new ItemStack(BuiltInRegistries.ITEM.getValue(BackroomsMod.id("flashlight"))));
		give(player, new ItemStack(BuiltInRegistries.ITEM.getValue(BackroomsMod.id("flashlight_battery_pack"))));
		PlayerRpg.drainSanity(player, STRIP_SANITY);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_corpse.strip"));
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) player.drop(stack, false);
	}

	/** Tests: strip the nearest corpse within 6 blocks, as a click would; false if none. */
	static boolean stripNow(ServerLevel level, ServerPlayer player) {
		var stands = level.getEntitiesOfClass(ArmorStand.class, player.getBoundingBox().inflate(6), e -> e.entityTags().contains(CORPSE_TAG));
		if (stands.isEmpty()) return false;
		strip(level, state(level), player, stands.getFirst());
		return true;
	}

	/** Tests: has this corpse been stripped; is the chime ringing. */
	static boolean stripped(ServerLevel level, int index) {
		return state(level).stripped.contains(index);
	}

	static boolean ringing(ServerLevel level) {
		return level.getGameTime() < state(level).chimeUntil;
	}

	static int pathGuides(ServerLevel level) {
		var a = Level8Landmarks.PATH;
		AABB box = new AABB(a.minX(), a.minY(), a.minZ(), a.maxX() + 1.0, a.maxY() + 1.0, a.maxZ() + 1.0).inflate(6.0);
		return level.getEntitiesOfClass(LightGuide.class, box, g -> g.isAlive() && g.entityTags().contains(PATH_GUIDE_TAG)).size();
	}
}
