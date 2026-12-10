package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Temple of God's Love of Proliferation and the Rotness Jungle's ways (主企劃 七、附件 #17; B17).
 * <ul>
 *   <li>A keeper at the temple steps and four pilgrims praying on the platform. Every few minutes two of them walk the
 *       path down to the avenue and away, and come back a while later.</li>
 *   <li>Break a mushroom in the jungle and the keeper warns you; do it again and the pilgrims see you out, back onto
 *       the walkway. Leave the mushrooms be and the keeper shares a bowl of stew now and then.</li>
 *   <li>The vent ladder on the west wall goes up to Level 2; past the roof the corpse-rats in the vents bite. Bats roost
 *       under the roof (the corpse-rats' place, as seen from below).</li>
 * </ul>
 * <p>shortcut: the people walk straight lines (the path is kept clear) and are not Camps residents, so no needs; the
 * corpse-rats are bites, not creatures; state is in memory.
 */
final class Level8Temple {
	static final String TAG = "noclip_backrooms_l8_temple", ROLE = "noclip_backrooms_l8_temple_role.";
	static final String[] PILGRIMS = {"wanderer", "drifter", "colonist", "maiden"};
	static final int PILGRIMAGE_TICKS = 6 * 60 * 20, AWAY_TICKS = 3 * 60 * 20, MEAL_TICKS = 10 * 60 * 20, STRIKE_TICKS = 10 * 60 * 20;
	private static final double NEAR = 48, SPEED = 0.12;
	private static final int BATS = 6;

	private static final class State {
		final Map<Integer, UUID> pilgrims = new HashMap<>();
		UUID keeper;
		/** Pilgrims out: index -> when they are back (walking: negative while going, 0 while coming). */
		final Map<Integer, Long> away = new HashMap<>();
		final List<Integer> going = new ArrayList<>(), coming = new ArrayList<>();
		long nextTrip, ate;
		final Map<UUID, long[]> strikes = new HashMap<>();
		final Map<UUID, Long> meals = new HashMap<>(), clicked = new HashMap<>();
		boolean bats;
	}

	private static final Map<ServerLevel, State> STATES = ServerState.track(new WeakHashMap<>());

	private Level8Temple() {
	}

	static void register() {
		PlayerTicks.register(Level8Temple::tick);
		PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, entity) -> {
			if (world instanceof ServerLevel level && player instanceof ServerPlayer sp && Level8.is(level) && mushroom(state)
					&& Level8Jungle.inside(pos.getX(), pos.getY(), pos.getZ())) {
				broke(level, state(level), sp);
			}
		});
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || !(entity instanceof Person p) || !p.entityTags().contains(ROLE + "temple_keeper")) return InteractionResult.PASS;
			if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
			ServerLevel level = (ServerLevel) world;
			State s = state(level);
			long now = level.getGameTime();
			Long last = s.clicked.put(sp.getUUID(), now);
			if (last != null && now - last < 5 && now >= last) return InteractionResult.SUCCESS;
			talk(level, s, sp, now);
			return InteractionResult.SUCCESS;
		});
	}

	private static State state(ServerLevel level) {
		return STATES.computeIfAbsent(level, l -> new State());
	}

	static boolean mushroom(BlockState state) {
		return state.is(Blocks.RED_MUSHROOM_BLOCK) || state.is(Blocks.BROWN_MUSHROOM_BLOCK) || state.is(Blocks.MUSHROOM_STEM)
				|| state.is(Blocks.SHROOMLIGHT) || state.is(Blocks.RED_MUSHROOM) || state.is(Blocks.BROWN_MUSHROOM);
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level) || player.isSpectator()) return;
		State s = state(level);
		long now = level.getGameTime();
		vent(level, player, now);
		if (level.players().getFirst() != player) return;
		Vec3 temple = Level8Jungle.platform(0, 0);
		boolean near = level.players().stream().anyMatch(p -> p.position().distanceTo(temple) < NEAR);
		if (!near || !level.isLoaded(BlockPos.containing(temple)) || !level.isLoaded(BlockPos.containing(Level8Jungle.door()))) return;
		if (now % 20 == 0) gather(level, s, now);
		walk(level, s, now);
	}

	/** Each second: everyone at home who is missing is there again; bats under the roof once; a pilgrimage now and then. */
	private static void gather(ServerLevel level, State s, long now) {
		if (!(s.keeper != null && level.getEntity(s.keeper) instanceof Person)) {
			Person k = spawn(level, "temple_keeper", "elder", keeperSpot());
			if (k != null) s.keeper = k.getUUID();
		}
		for (int i = 0; i < PILGRIMS.length; i++) {
			if (s.away.containsKey(i) || s.going.contains(i) || s.coming.contains(i)) continue;
			if (s.pilgrims.get(i) != null && level.getEntity(s.pilgrims.get(i)) instanceof Person) continue;
			Person p = spawn(level, "pilgrim", PILGRIMS[i], spot(i));
			if (p != null) s.pilgrims.put(i, p.getUUID());
		}
		if (!s.bats) {
			s.bats = true;
			for (int i = 0; i < BATS; i++) {
				Bat bat = net.minecraft.world.entity.EntityTypes.BAT.create(level, EntitySpawnReason.EVENT);
				if (bat == null) continue;
				int x = Level8Jungle.CX - 8 + i * 3;
				bat.snapTo(x + 0.5, Level8Jungle.ROOF - 1, Level8Jungle.TEMPLE_Z - 5 + i % 3 * 4 + 0.5, 0, 0);
				bat.setResting(true);
				level.addFreshEntity(bat);
			}
		}
		if (s.nextTrip == 0) s.nextTrip = now + PILGRIMAGE_TICKS;
		if (now >= s.nextTrip && s.away.isEmpty() && s.going.isEmpty() && s.coming.isEmpty()) {
			s.nextTrip = now + PILGRIMAGE_TICKS;
			int first = (int) (now / PILGRIMAGE_TICKS % PILGRIMS.length);
			s.going.add(first);
			s.going.add((first + 1) % PILGRIMS.length);
		}
		for (var it = s.away.entrySet().iterator(); it.hasNext(); ) {
			var e = it.next();
			if (now < e.getValue()) continue;
			Vec3 door = Level8Jungle.door();
			Person p = spawn(level, "pilgrim", PILGRIMS[e.getKey()], door);
			if (p == null) continue;
			s.pilgrims.put(e.getKey(), p.getUUID());
			s.coming.add(e.getKey());
			it.remove();
		}
	}

	/** Each tick: the pilgrims on the path take a step; one at the end of it is gone (down the avenue) or home. */
	private static void walk(ServerLevel level, State s, long now) {
		for (var it = s.going.iterator(); it.hasNext(); ) {
			int i = it.next();
			if (!(level.getEntity(s.pilgrims.getOrDefault(i, new UUID(0, 0))) instanceof Person p)) {
				it.remove();
				continue;
			}
			if (step(p, Level8Jungle.door())) {
				p.discard();
				s.pilgrims.remove(i);
				s.away.put(i, now + AWAY_TICKS);
				it.remove();
			}
		}
		for (var it = s.coming.iterator(); it.hasNext(); ) {
			int i = it.next();
			if (!(level.getEntity(s.pilgrims.getOrDefault(i, new UUID(0, 0))) instanceof Person p) || step(p, spot(i))) {
				it.remove();
				if (level.getEntity(s.pilgrims.getOrDefault(i, new UUID(0, 0))) instanceof Person p) Camps.face(p, Level8Jungle.platform(0, 1));
			}
		}
	}

	/** A step straight toward a spot, up a block when something is in the way; true once there. */
	private static boolean step(Person p, Vec3 to) {
		Vec3 gap = new Vec3(to.x - p.getX(), 0, to.z - p.getZ());
		if (gap.length() < 0.3) return true;
		Camps.face(p, to);
		if (p.horizontalCollision) p.setPos(p.getX(), p.getY() + 1.05, p.getZ());
		Vec3 move = gap.normalize().scale(Math.min(SPEED, gap.length()));
		p.move(MoverType.SELF, new Vec3(move.x, -0.15, move.z));
		return false;
	}

	/** On the platform: two either side of the altar, facing it. */
	static Vec3 spot(int i) {
		return Level8Jungle.platform(i % 2 == 0 ? -2 : 2, i < 2 ? -1 : 1);
	}

	/** The keeper stands at the top of the path, just off the platform. */
	static Vec3 keeperSpot() {
		int x = Level8Jungle.CX + 1, z = Level8Jungle.TEMPLE_Z - 4;
		return new Vec3(x + 0.5, Level8Jungle.ground(x, z) + 1, z + 0.5);
	}

	private static Person spawn(ServerLevel level, String role, String look, Vec3 at) {
		Person person = People.type(look).create(level, EntitySpawnReason.EVENT);
		if (person == null) return null;
		person.snapTo(at.x, at.y, at.z, 0, 0);
		person.setNoAi(true);
		person.setInvulnerable(role.equals("temple_keeper"));
		person.setCustomName(Component.translatable("resident.noclip_backrooms.l8_" + role));
		person.setCustomNameVisible(true);
		level.addFreshEntity(person);
		person.addTag(TAG);
		person.addTag(ROLE + role);
		Camps.face(person, role.equals("temple_keeper") ? Level8Jungle.door() : Level8Jungle.platform(0, 1));
		return person;
	}

	/** A mushroom broken in the jungle: the first time a warning, the second the pilgrims see you out. */
	private static void broke(ServerLevel level, State s, ServerPlayer player) {
		long now = level.getGameTime();
		long[] k = s.strikes.computeIfAbsent(player.getUUID(), u -> new long[2]);
		if (now - k[1] > STRIKE_TICKS) k[0] = 0;
		k[0]++;
		k[1] = now;
		if (k[0] < 2) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l8_temple.warn"));
			return;
		}
		k[0] = 0;
		Vec3 out = Level8Jungle.door().add(0, 0, -2);
		player.teleportTo(level, out.x, out.y, out.z, java.util.Set.of(), 0, 0, true);
		player.resetFallDistance();
		s.meals.put(player.getUUID(), now + STRIKE_TICKS);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l8_temple.driven"));
	}

	/** The keeper: a bowl of stew now and then for someone who has left the mushrooms be. */
	private static void talk(ServerLevel level, State s, ServerPlayer player, long now) {
		long[] k = s.strikes.get(player.getUUID());
		if (k != null && k[0] > 0 && now - k[1] <= STRIKE_TICKS || s.meals.getOrDefault(player.getUUID(), 0L) > now) {
			player.sendSystemMessage(Component.translatable(k != null && k[0] > 0 ? "message.noclip_backrooms.l8_temple.cold" : "message.noclip_backrooms.l8_temple.later"));
			return;
		}
		s.meals.put(player.getUUID(), now + MEAL_TICKS);
		ItemStack stew = new ItemStack(Items.MUSHROOM_STEW);
		if (!player.getInventory().add(stew)) player.drop(stew, false);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l8_temple.meal"));
	}

	/** The vent ladder: bites past the roof, Level 2 at the top. */
	private static void vent(ServerLevel level, ServerPlayer player, long now) {
		BlockPos at = player.blockPosition();
		if (at.getX() != Level8Jungle.LADDER_X || at.getZ() != Level8Jungle.LADDER_Z) return;
		if (at.getY() >= Level8Jungle.ROOF + 2) {
			LevelExits.use(player, "2");
			return;
		}
		if (at.getY() >= Level8Jungle.ROOF - 4 && now % 40 == 0 && level.getRandom().nextBoolean()) {
			player.hurtServer(level, level.damageSources().generic(), 1.0F);
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_vent.bite"));
		}
	}

	/** Tests. */
	static int people(ServerLevel level) {
		return level.getEntitiesOfClass(Person.class, new AABB(Level8Jungle.platform(0, 0), Level8Jungle.platform(0, 0)).inflate(40),
				p -> p.entityTags().contains(TAG)).size();
	}

	static void pilgrimageNow(ServerLevel level) {
		state(level).nextTrip = level.getGameTime();
	}

	static int out(ServerLevel level) {
		State s = state(level);
		return s.away.size() + s.going.size();
	}

	static void backNow(ServerLevel level) {
		state(level).away.replaceAll((k, v) -> level.getGameTime());
	}

	static void talkNow(ServerLevel level, ServerPlayer player) {
		talk(level, state(level), player, level.getGameTime());
	}

	static void brokeNow(ServerLevel level, ServerPlayer player) {
		broke(level, state(level), player);
	}
}
