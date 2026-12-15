package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.level8.Level8SideCaves.Side;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What happens in the ancient and bottom bands' places (Level8SideCaves; B19).
 * <ul>
 *   <li>Arm woodland: its own weather - rain from the roof, now and then thunder, a faint aurora up in the clouds.</li>
 *   <li>Church ruins: cursed relics lie about; carry one and your mind frays (the wall says not to).</li>
 *   <li>Hammotz camp 4: two scouts; go near the door in the back wall and they tell you not to; behind it, Level 203.</li>
 *   <li>The cold pool: an undertow draws swimmers to the middle; the cracked ground by it gives way (to Level 9).</li>
 *   <li>The old camps: the plank bridge over the chasm snaps under you now and then.</li>
 *   <li>The road at the avenue's end: walk up to the light and Level 8 is behind you (Level 9).</li>
 * </ul>
 * <p>shortcut: no creatures (the first version has none: no death moths, no hive queen, no strengthened spiders, no
 * running giants); the weather is particles and sounds only; state is in memory.
 */
final class Level8Ancient {
	static final String TAG = "noclip_backrooms_l8_ancient", ROLE = "noclip_backrooms_l8_ancient_role.", CURSED = "noclip_backrooms_l8_cursed";
	static final float RELIC_SANITY = 0.5F;
	static final int RELICS = 3, CRACK_TICKS = 20, BRIDGE_TICKS = 30, WARN_TICKS = 5 * 60 * 20;
	static final double UNDERTOW = 0.03, NEAR = 48;

	private static final class State {
		boolean relics;
		final Map<String, UUID> scouts = new HashMap<>();
		final Map<UUID, Long> warned = new HashMap<>();
		final Map<UUID, Integer> onCrack = new HashMap<>(), onBridge = new HashMap<>();
		final Set<UUID> cursedTold = new HashSet<>();
	}

	private static final Map<ServerLevel, State> STATES = ServerState.track(new WeakHashMap<>());

	private Level8Ancient() {
	}

	static void register() {
		PlayerTicks.register(Level8Ancient::tick);
	}

	private static State state(ServerLevel level) {
		return STATES.computeIfAbsent(level, l -> new State());
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level) || player.isSpectator()) return;
		State s = state(level);
		long now = level.getGameTime();
		BlockPos at = player.blockPosition();
		Side side = Level8SideCaves.at(at);
		if (side == Level8SideCaves.WOODLAND && now % 4 == 0) weather(level, player, now);
		if (side == Level8SideCaves.POOL) pool(level, s, player);
		else s.onCrack.remove(player.getUUID());
		if (side == Level8SideCaves.OLD_CAMP) bridge(level, s, player);
		else s.onBridge.remove(player.getUUID());
		if (side == Level8SideCaves.CAMP4) camp4(level, s, player, now);
		if (side == Level8SideCaves.ROAD && Level8SideCaves.ROAD.outward(at.getX(), at.getZ()) - Level8Caves.CELL / 2 >= Level8SideCaves.ROAD_END - 1) {
			LevelExits.use(player, "9");
		}
		if (now % 20 != 0) return;
		if (cursed(player)) {
			PlayerRpg.drainSanity(player, RELIC_SANITY);
			if (s.cursedTold.add(player.getUUID())) player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l8_relic.carry"));
		}
		if (level.players().getFirst() == player) gather(level, s);
	}

	/** Each second (first player): the relics laid once, the scouts at camp 4 whenever someone is near. */
	private static void gather(ServerLevel level, State s) {
		Side church = Level8SideCaves.CHURCH;
		if (!s.relics && near(level, church.middle())) {
			s.relics = true;
			for (int i = 0; i < RELICS; i++) {
				// On the altar, and in the pens either side.
				int[] w = church.world(i == 0 ? 0 : i == 1 ? -10 : 10, Level8Caves.CELL / 2 + (i == 0 ? 18 : 14));
				ItemEntity item = new ItemEntity(level, w[0] + 0.5, church.ground(w[0], w[1]) + (i == 0 ? 2.1 : 1.1), w[1] + 0.5, relic(), 0, 0, 0);
				item.setUnlimitedLifetime();
				level.addFreshEntity(item);
			}
		}
		Side camp = Level8SideCaves.CAMP4;
		for (int i = 0; i < 2; i++) {
			int[] w = camp.world(i == 0 ? -2 : 2, Level8Caves.CELL / 2 + 20);
			Vec3 spot = new Vec3(w[0] + 0.5, camp.ground(w[0], w[1]) + 1, w[1] + 0.5);
			if (!near(level, spot)) continue;
			String key = "scout" + i;
			if (s.scouts.get(key) != null && level.getEntity(s.scouts.get(key)) instanceof Person) continue;
			Person p = People.type(i == 0 ? "colonist" : "wanderer").create(level, EntitySpawnReason.EVENT);
			if (p == null) continue;
			p.snapTo(spot.x, spot.y, spot.z, 0, 0);
			p.setNoAi(true);
			p.setCustomName(Component.translatable("resident.noclip_backrooms.l8_camp4_scout"));
			p.setCustomNameVisible(true);
			level.addFreshEntity(p);
			p.addTag(TAG);
			p.addTag(ROLE + "scout");
			Camps.face(p, camp.door());
			s.scouts.put(key, p.getUUID());
		}
	}

	private static boolean near(ServerLevel level, Vec3 at) {
		return level.isLoaded(BlockPos.containing(at)) && level.players().stream().anyMatch(p -> p.position().distanceTo(at) < NEAR);
	}

	/** A cursed relic: an echo shard that says what it is. */
	static ItemStack relic() {
		ItemStack stack = new ItemStack(Items.ECHO_SHARD);
		stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.noclip_backrooms.l8_cursed_relic"));
		CompoundTag tag = new CompoundTag();
		tag.putBoolean(CURSED, true);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		return stack;
	}

	static boolean cursed(ServerPlayer player) {
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			CustomData data = inv.getItem(i).get(DataComponents.CUSTOM_DATA);
			if (data != null && data.copyTag().getBooleanOr(CURSED, false)) return true;
		}
		return false;
	}

	/** The woodland's weather: rain from the roof about you, a faint aurora up there, thunder now and then. */
	private static void weather(ServerLevel level, ServerPlayer player, long now) {
		var r = level.getRandom();
		Side w = Level8SideCaves.WOODLAND;
		double top = player.getY() + 10;
		level.sendParticles(player, ParticleTypes.FALLING_WATER, false, false, player.getX(), top, player.getZ(), 24, 8, 1, 8, 0);
		level.sendParticles(player, ParticleTypes.END_ROD, false, false, player.getX(), w.feet() + 14, player.getZ(), 2, 10, 0.5, 10, 0.002);
		if (now % 80 == 0) level.playSound(null, player.blockPosition(), SoundEvents.WEATHER_RAIN, SoundSource.WEATHER, 0.4F, 0.8F);
		if (now % 400 == 0 && r.nextDouble() < 0.3) level.playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 0.5F, 0.7F);
	}

	/** The cold pool: an undertow toward the middle for anyone in its water; the cracked ground gives way. */
	private static void pool(ServerLevel level, State s, ServerPlayer player) {
		Side pool = Level8SideCaves.POOL;
		BlockPos at = player.blockPosition();
		if (player.isInWater() && Level8SideCaves.poolAt(pool, at.getX(), at.getZ())) {
			Vec3 pull = new Vec3(pool.middle().x - player.getX(), 0, pool.middle().z - player.getZ());
			if (pull.length() > 0.5) {
				player.push(pull.normalize().scale(UNDERTOW));
				player.hurtMarked = true;
			}
		}
		if (!Level8SideCaves.crack(pool, at.getX(), at.getZ()) || !level.getBlockState(at.below()).is(Blocks.SUSPICIOUS_GRAVEL)) {
			s.onCrack.remove(player.getUUID());
			return;
		}
		int held = s.onCrack.merge(player.getUUID(), 1, Integer::sum);
		if (held == CRACK_TICKS) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l8_crack"));
			LevelExits.use(player, "9");
		}
	}

	/** The old camps' bridge: stand on its planks a while and the one under you may snap. */
	private static void bridge(ServerLevel level, State s, ServerPlayer player) {
		BlockPos under = player.blockPosition().below();
		Side camp = Level8SideCaves.OLD_CAMP;
		if (!level.getBlockState(under).is(Blocks.OAK_PLANKS) || !Level8SideCaves.pit(camp.outward(under.getX(), under.getZ()) - Level8Caves.CELL / 2)) {
			s.onBridge.remove(player.getUUID());
			return;
		}
		int held = s.onBridge.merge(player.getUUID(), 1, Integer::sum);
		if (held >= BRIDGE_TICKS) {
			s.onBridge.remove(player.getUUID());
			if (level.getRandom().nextBoolean()) snap(level, player, under);
		}
	}

	static void snap(ServerLevel level, ServerPlayer player, BlockPos plank) {
		level.playSound(null, plank, Level8Sounds.PLANK_SNAP, SoundSource.BLOCKS, 0.95F, 0.95F + level.getRandom().nextFloat() * 0.1F);
		level.destroyBlock(plank, false);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_bridge.snap"));
	}

	/** Camp 4: near the back wall the scouts warn you off (once in a while); behind the door is Level 203. */
	private static void camp4(ServerLevel level, State s, ServerPlayer player, long now) {
		Side camp = Level8SideCaves.CAMP4;
		BlockPos at = player.blockPosition();
		if (Level8SideCaves.door203(at.getX(), at.getY(), at.getZ())) {
			LevelExits.use(player, "203");
			return;
		}
		if (camp.outward(at.getX(), at.getZ()) - Level8Caves.CELL / 2 < Level8SideCaves.DOOR_O - 4) return;
		Long warned = s.warned.get(player.getUUID());
		if (warned != null && now - warned < WARN_TICKS) return;
		if (level.getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(16), p -> p.entityTags().contains(ROLE + "scout")).isEmpty()) return;
		s.warned.put(player.getUUID(), now);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l8_camp4.warn"));
	}

	/** Tests. */
	static int scouts(ServerLevel level) {
		Vec3 m = Level8SideCaves.CAMP4.middle();
		return level.getEntitiesOfClass(Person.class, new AABB(m, m).inflate(32), p -> p.entityTags().contains(ROLE + "scout")).size();
	}

	static int relicsLying(ServerLevel level) {
		Vec3 m = Level8SideCaves.CHURCH.middle();
		return level.getEntitiesOfClass(ItemEntity.class, new AABB(m, m).inflate(32), e -> e.getItem().has(DataComponents.CUSTOM_DATA)
				&& e.getItem().get(DataComponents.CUSTOM_DATA).copyTag().getBooleanOr(CURSED, false)).size();
	}
}
