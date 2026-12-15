package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.Cold;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.people.Camps;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.people.Trips;
import dev.noclip.backrooms.core.people.Stock;
import dev.noclip.backrooms.core.people.Stock.Good;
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
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The bonfire community at work (附件 #15, B14).
 * <ul>
 *   <li>The two fishers go out to the underground lake and bring fish back (food); the carrier fetches almond water
 *       (water). Out of food, the two lesser fires go out ({@link Level8Outpost#FIRES}): the camp looks it.</li>
 *   <li>Work for a bath and a bed (原文): bring the keeper a bucket of water from the caves, and you wash in hot water
 *       (the cold leaves you), get a bowl of soup, and one of the bunks is yours for a night; without the work the bunks
 *       are the camp's.</li>
 *   <li>Kara's story (原創補強 of the two Wikidot passages): Kara wishes for something to make music with; give her the
 *       kazoo and she plays it. Pass by again much later and she and her mother are gone; down the avenue past the
 *       turn sits a weak girl who has forgotten her name. Give her food and she finds her way back to the fire (her
 *       mother does not come back).</li>
 * </ul>
 * <p>The lost girl waits on the walkway before the U.E.C. cordon (B18); the kazoo lies in the stone instrument cave
 * (B16). shortcut: the fishers' lake is a trip timer like every trip (core.people.Trips). All of it is in memory.
 */
final class Level8Bonfire {
	static final int TRIP_TICKS = 4 * 60 * 20, REST_TICKS = 3 * 60 * 20;
	/** Fish each fisher brings home, water the carrier does; what a bucket of the player's water is worth. */
	static final int CATCH = 2, CARRY = 2, BUCKET = 3;
	/** Kara and her mother leave this long after the kazoo, once nobody is about. */
	static final int GONE_TICKS = 20 * 60 * 20;
	/** Nobody about: no player this near the camp's middle. */
	static final double ABOUT = 56;
	static final String LOST_TAG = "noclip_backrooms_l8_lost_girl";

	enum Kara {
		HOME, GIFTED, GONE, BACK
	}

	private static final class State {
		final Trips.Trip fishing, water;
		Kara kara = Kara.HOME;
		long gifted;
		/** Players who have done the work and not yet slept. */
		final Set<UUID> lodged = new HashSet<>();
		/** Players who have earned access to the hot wooden bath tub. */
		final Set<UUID> bathPass = new HashSet<>();
		final Map<UUID, Long> clicked = new HashMap<>();

		State(long now) {
			fishing = new Trips.Trip(now, REST_TICKS, 2);
			water = new Trips.Trip(now + REST_TICKS / 2, REST_TICKS, 1);
		}
	}

	private static final Map<ServerLevel, State> STATES = ServerState.track(new WeakHashMap<>());

	private static Trips.Kind trip(String role, Good good, int each, double lost) {
		return new Trips.Kind() {
			@Override
			public Trips.Home home() {
				return Level8Camp.home(Level8Camp.BONFIRE);
			}

			@Override
			public String role() {
				return role;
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
				return lost;
			}

			@Override
			public void home(ServerLevel level, Trips.Trip trip, List<Person> back, int lostCount, long now) {
				stock().add(good, back.size() * each);
			}
		};
	}

	static final Trips.Kind FISHING = trip("fisher", Good.FOOD, CATCH, 0.05), WATER = trip("carrier", Good.WATER, CARRY, 0.05);

	private Level8Bonfire() {
	}

	static void register() {
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || !(entity instanceof Person p) || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			boolean lost = p.entityTags().contains(LOST_TAG);
			boolean ours = p.entityTags().contains(Level8Camp.BONFIRE.tag()) && (Level8Camp.is(p, "keeper") || Level8Camp.is(p, "kara"));
			if (!lost && !ours) return InteractionResult.PASS;
			if (hand != InteractionHand.MAIN_HAND) return InteractionResult.SUCCESS;
			ServerLevel level = (ServerLevel) world;
			State s = state(level);
			// One click reaches the server twice (with and without the spot clicked on): answer once.
			long now = level.getGameTime();
			Long last = s.clicked.put(sp.getUUID(), now);
			if (last != null && now - last < 5 && now >= last) return InteractionResult.SUCCESS;
			if (lost) lostGirl(level, s, sp, p);
			else if (Level8Camp.is(p, "keeper")) keeper(level, s, sp, p);
			else kara(level, s, sp, p);
			return InteractionResult.SUCCESS;
		});
		PlayerTicks.register(Level8Bonfire::everywhere);
	}

	private static State state(ServerLevel level) {
		return STATES.computeIfAbsent(level, l -> new State(l.getGameTime()));
	}

	static Stock stock() {
		return Camps.stock(Level8.KEY, Level8Outpost.BONFIRE.middle());
	}

	/** Called by Level8Camp each tick while someone is near the camp. */
	static void tick(ServerLevel level, long ignored) {
		State s = state(level);
		List<Person> people = Level8Camp.people(level, Level8Camp.BONFIRE);
		Trips.tick(level, FISHING, s.fishing, people, level.getRandom()::nextDouble);
		Trips.tick(level, WATER, s.water, people, level.getRandom()::nextDouble);
		if (level.getGameTime() % 20 != 0) return;
		fires(level);
		for (Person p : people) {
			// Gone (the story): the two leave the fire; back: Kara alone comes home.
			if (s.kara.compareTo(Kara.GONE) >= 0 && Level8Camp.is(p, "mother") || s.kara == Kara.GONE && Level8Camp.is(p, "kara")) p.discard();
		}
		if (s.kara == Kara.BACK && people.stream().noneMatch(p -> Level8Camp.is(p, "kara"))) {
			Level8Camp.spawn(level, Level8Camp.BONFIRE, "kara", "girl", Level8Camp.spot(Level8Camp.BONFIRE, "kara", 0));
		}
	}

	/** The two lesser fires burn only while there is food (Stock.LOW or more). */
	static void fires(ServerLevel level) {
		boolean fed = stock().count(Good.FOOD) >= Stock.LOW;
		Level8Outpost.Hall hall = Level8Outpost.BONFIRE;
		for (int i = 1; i < Level8Outpost.FIRES.length; i++) {
			BlockPos at = new BlockPos(hall.cx() + Level8Outpost.FIRES[i][0], hall.floor(), hall.minZ() + Level8Outpost.FIRES[i][1]);
			BlockState fire = level.getBlockState(at);
			if (fire.hasProperty(CampfireBlock.LIT) && fire.getValue(CampfireBlock.LIT) != fed) level.setBlock(at, fire.setValue(CampfireBlock.LIT, fed), 3);
		}
	}

	static boolean away(Person person) {
		return STATES.values().stream().anyMatch(s -> s.fishing.walking(person.getUUID()) || s.water.walking(person.getUUID()));
	}

	static long awayCount(ServerLevel level, String role) {
		State s = STATES.get(level);
		if (s == null) return 0;
		return switch (role) {
			case "fisher" -> s.fishing.away.size();
			case "carrier" -> s.water.away.size();
			// Their places stay theirs: the mother's for good, Kara's until she is back.
			case "mother" -> s.kara.compareTo(Kara.GONE) >= 0 ? 1 : 0;
			case "kara" -> s.kara == Kara.GONE ? 1 : 0;
			default -> 0;
		};
	}

	/** The keeper: a bucket of water buys a hot bath, a bowl of soup and a bunk for the night. */
	private static void keeper(ServerLevel level, State s, ServerPlayer player, Person keeper) {
		ItemStack held = player.getMainHandItem();
		if (held.is(Items.WATER_BUCKET)) {
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
			stock().add(Good.WATER, BUCKET);
			s.lodged.add(player.getUUID());
			s.bathPass.add(player.getUUID());
			Cold.set(player, 0.0);
			player.getInventory().add(new ItemStack(Level8Items.HOT_SOUP));
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.5F, 1.2F);
			player.sendSystemMessage(line(keeper, "message.noclip_backrooms.l8_keeper.paid"));
		} else {
			player.sendSystemMessage(line(keeper, s.lodged.contains(player.getUUID()) ? "message.noclip_backrooms.l8_keeper.lodged"
					: "message.noclip_backrooms.l8_keeper.work"));
		}
	}

	/** Has done the work and may take a bunk (used up by sleeping). */
	static boolean lodged(ServerLevel level, ServerPlayer player) {
		return state(level).lodged.contains(player.getUUID());
	}

	/** May use the hot wooden bath tub (earned alongside lodging). */
	static boolean canBathe(ServerLevel level, ServerPlayer player) {
		State s = state(level);
		return s.lodged.contains(player.getUUID()) || s.bathPass.contains(player.getUUID());
	}

	static void slept(ServerLevel level, ServerPlayer player) {
		state(level).lodged.remove(player.getUUID());
	}

	private static void kara(ServerLevel level, State s, ServerPlayer player, Person kara) {
		ItemStack held = player.getMainHandItem();
		if (s.kara == Kara.HOME && held.is(Level8Items.KAZOO)) {
			held.shrink(1);
			s.kara = Kara.GIFTED;
			s.gifted = level.getGameTime();
			level.playSound(null, kara.blockPosition(), SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.NEUTRAL, 0.8F, 1.6F);
			player.sendSystemMessage(line(kara, "message.noclip_backrooms.l8_kara.thanks"));
			return;
		}
		player.sendSystemMessage(line(kara, switch (s.kara) {
			case HOME -> "message.noclip_backrooms.l8_kara.hello";
			case BACK -> "message.noclip_backrooms.l8_kara.back";
			default -> "message.noclip_backrooms.l8_kara.playing";
		}));
	}

	/** The girl past the turn: food brings her name back, and her way home. */
	private static void lostGirl(ServerLevel level, State s, ServerPlayer player, Person girl) {
		ItemStack held = player.getMainHandItem();
		if (s.kara != Kara.GONE) {
			girl.discard();
			return;
		}
		if (!held.has(DataComponents.FOOD)) {
			player.sendSystemMessage(line(girl, "message.noclip_backrooms.l8_lost_girl.weak"));
			return;
		}
		held.shrink(1);
		s.kara = Kara.BACK;
		player.sendSystemMessage(line(girl, "message.noclip_backrooms.l8_lost_girl.remembers"));
		girl.discard();
	}

	/** On the walkway in front of the U.E.C. cordon (B18), where nobody lets her through. */
	static Vec3 lostSpot() {
		Vec3 door = Level8SideCaves.CORDON.door();
		return new Vec3(door.x + 3, door.y, door.z - 2);
	}

	/** Each second (the level's first player): Kara's leaving, and the lost girl waiting where she is. */
	private static void everywhere(ServerPlayer first) {
		ServerLevel level = first.level();
		if (!Level8.is(level) || level.players().getFirst() != first || level.getGameTime() % 20 != 0) return;
		State s = STATES.get(level);
		if (s == null) return;
		long now = level.getGameTime();
		Vec3 middle = Vec3.atCenterOf(Level8Outpost.BONFIRE.middle());
		if (s.kara == Kara.GIFTED && now - s.gifted >= GONE_TICKS && level.players().stream().noneMatch(p -> p.position().distanceTo(middle) < ABOUT)) {
			s.kara = Kara.GONE;
		}
		if (s.kara != Kara.GONE) return;
		Vec3 spot = lostSpot();
		BlockPos at = BlockPos.containing(spot);
		if (!level.isLoaded(at) || level.players().stream().noneMatch(p -> p.position().distanceTo(spot) < 48)) return;
		if (!level.getEntitiesOfClass(Person.class, new net.minecraft.world.phys.AABB(at).inflate(8), p -> p.entityTags().contains(LOST_TAG)).isEmpty()) return;
		Person girl = People.type("girl").create(level, EntitySpawnReason.EVENT);
		if (girl == null) return;
		girl.snapTo(spot.x, spot.y, spot.z, 90, 20);
		girl.setNoAi(true);
		girl.setInvulnerable(true);
		girl.setCustomName(Component.translatable("resident.noclip_backrooms.l8_lost_girl"));
		girl.setCustomNameVisible(true);
		girl.setPersistenceRequired();
		level.addFreshEntity(girl);
		girl.addTag(LOST_TAG);
	}

	private static Component line(Person who, String key) {
		return Component.empty().append(who.getDisplayName().copy().withStyle(ChatFormatting.YELLOW)).append(": ").append(Component.translatable(key));
	}

	/** Tests. */
	static Kara kara(ServerLevel level) {
		return state(level).kara;
	}

	static void karaLeavesNow(ServerLevel level) {
		state(level).gifted = level.getGameTime() - GONE_TICKS;
	}

	static void fishNow(ServerLevel level) {
		state(level).fishing.rest = 0;
	}

	static void endFishingNow(ServerLevel level) {
		Trips.Trip t = state(level).fishing;
		if (!t.away.isEmpty() && t.leaving.isEmpty()) Trips.home(level, FISHING, t, level.getGameTime(), () -> 1);
	}

	static int fishersAway(ServerLevel level) {
		return state(level).fishing.away.size();
	}
}
