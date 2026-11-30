package dev.noclip.backrooms.level2;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.level1.Level1Items;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lighting the Zero Boiler: three valves, then the windows light from the bed up, a minute of steam over the walks, and
 * the furnace door opens on the storeroom.
 */
final class Level2BoilerEvents {
	private static final Logger LOGGER = LoggerFactory.getLogger(BackroomsMod.MOD_ID);
	static final int TURNS = 3;
	/** Ticks from the last valve to the first steam, and how long the steam lasts. */
	static final int WARM_UP = 40, PRESSURE = 60 * 20;
	/** One vent group hisses, then blows, in turn with the other. */
	private static final int CYCLE = 80, BLOW_FROM = 30, BLOW_TO = 60;
	private static final float SCALD = 2.0F;
	/** Steam vents on the walks, {u, y, v}: none by a ladder or the break in the south bridge. */
	private static final int[][] VENTS = {{10, 33, 24}, {39, 33, 25}, {24, 33, 10}, {24, 33, 45},
			{28, 13, 15}, {15, 13, 28}, {26, 23, 15}, {34, 23, 28}, {28, 13, 34}, {28, 23, 34}};
	/** Who this blast has already caught. */
	private static final Set<UUID> SCALDED = new HashSet<>();

	private Level2BoilerEvents() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Level2BoilerEvents::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SCALDED.clear());
		// The shell holds the storeroom shut, and the fittings are what the boiler runs on.
		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, entity) -> player.isCreative()
				|| !(world instanceof ServerLevel level) || !Level2.is(level) || !sealed(seed(level), pos));
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || player.isSecondaryUseActive()
					|| !(world instanceof ServerLevel level) || !(player instanceof ServerPlayer sp) || !Level2.is(level)) {
				return InteractionResult.PASS;
			}
			return use(level, sp, hit.getBlockPos()) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
	}

	private static long seed(ServerLevel level) {
		return Level2ChunkGenerator.planSeed(level.getChunkSource().randomState());
	}

	private static boolean sealed(long seed, BlockPos pos) {
		int[] at = Level2Boiler.well(seed, pos.getX(), pos.getZ());
		if (at == null || pos.getY() <= Level2Boiler.BED || pos.getY() >= Level2Boiler.ROOF) return false;
		return Level2Boiler.body(at[0], at[1]) || fixtureAt(seed, pos) != null;
	}

	private static Level2Boiler.Fixture fixtureAt(long seed, BlockPos pos) {
		if (pos.getY() < 0 || pos.getY() >= Level2ChunkGenerator.HEIGHT) return null;
		if (Level2Boiler.well(seed, pos.getX(), pos.getZ()) == null) return null;
		Level2Layout.Part part = Level2Layout.parts(seed, pos.getX(), pos.getZ())[pos.getY()];
		return part == null || part.kind() != Level2Layout.PartKind.FIXTURE ? null : Level2Boiler.Fixture.values()[part.data()];
	}

	private static boolean use(ServerLevel level, ServerPlayer player, BlockPos pos) {
		long seed = seed(level);
		Level2Boiler.Fixture fixture = fixtureAt(seed, pos);
		if (fixture == null || !level.getBlockState(pos).is(Level2ChunkGenerator.fixture(fixture).getBlock())) return false;
		int[] at = Level2Boiler.well(seed, pos.getX(), pos.getZ());
		String key = seed + ":" + at[2] + ":" + at[3];
		State state = level.getDataStorage().computeIfAbsent(State.TYPE);
		switch (fixture) {
			case VALVE_A, VALVE_B, VALVE_C -> turn(level, player, pos, state, key, fixture);
			case TERMINAL -> {
				for (int page = 1; page <= 3; page++) player.sendSystemMessage(message("log." + page));
				sound(level, pos, SoundEvents.BOOK_PAGE_TURN, 0.7F);
			}
			case SUPPLY, MATERIAL, HOPPER, SAFE, DESK_CRATE -> {
				if (fixture != Level2Boiler.Fixture.DESK_CRATE && !state.has(key + ":open")) {
					player.sendOverlayMessage(message("sealed"));
					return true;
				}
				String claim = key + ":c" + pos.asLong();
				if (state.has(claim)) {
					player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.poi.empty"));
					return true;
				}
				fill(player, fixture, at[0], at[1]);
				state.put(claim, 1);
				sound(level, pos, SoundEvents.BARREL_OPEN, 0.9F);
			}
			// The hatch to 127 and the furnace door answer for themselves.
			default -> {
				return false;
			}
		}
		return true;
	}

	/** What the containers hold; the four crates of a kind stand two apart, at v 21, 23, 25 and 27. */
	private static void fill(ServerPlayer player, Level2Boiler.Fixture fixture, int u, int v) {
		int n = Math.clamp((v - 21) / 2, 0, 3);
		switch (fixture) {
			case SUPPLY -> {
				give(player, Level1Items.ALMOND_WATER, 3);
				give(player, Items.BREAD, 4);
				give(player, BackroomsItems.FIELD_BANDAGE, n < 2 ? 3 : 2);
				give(player, BackroomsItems.FLASHLIGHT_BATTERY_PACK, 1);
			}
			case MATERIAL -> {
				give(player, BackroomsItems.STEEL_GEAR, 3);
				give(player, BackroomsItems.HEAVY_STEEL_PLATE, 2);
				give(player, BackroomsItems.TUNGSTEN_ALLOY, n < 2 ? 2 : 1);
				give(player, BackroomsItems.COPPER_WIRE, 8);
				give(player, Level1Items.ALLOY, 3);
			}
			case HOPPER -> {
				give(player, BackroomsItems.BATTERY_CELL, 3);
				give(player, BackroomsItems.HIGH_VOLTAGE_COIL, 2);
				give(player, Items.IRON_INGOT, 16);
			}
			case SAFE -> {
				give(player, Economy.LOST_COIN, 15);
				give(player, Items.GOLDEN_APPLE, 2);
			}
			default -> {
				give(player, Level1Items.ALMOND_WATER, 2);
				give(player, BackroomsItems.FIELD_BANDAGE, 2);
				give(player, BackroomsItems.FLASHLIGHT_BATTERY_PACK, 1);
			}
		}
	}

	private static void turn(ServerLevel level, ServerPlayer player, BlockPos pos, State state, String key, Level2Boiler.Fixture valve) {
		String mine = key + ":" + valve.name();
		long turns = state.get(mine);
		if (turns >= TURNS) {
			player.sendOverlayMessage(message("valve_done"));
			return;
		}
		state.put(mine, ++turns);
		sound(level, pos, SoundEvents.IRON_TRAPDOOR_OPEN, 0.9F);
		int open = 0;
		for (Level2Boiler.Fixture each : new Level2Boiler.Fixture[] {Level2Boiler.Fixture.VALVE_A, Level2Boiler.Fixture.VALVE_B, Level2Boiler.Fixture.VALVE_C}) {
			if (state.get(key + ":" + each.name()) >= TURNS) open++;
		}
		if (turns < TURNS) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.boiler.turn", turns, TURNS));
			return;
		}
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level2.boiler.open", open, 3));
		if (open == 3) {
			state.put(key + ":lit", level.getGameTime());
			tell(level, key, "lit");
			sound(level, pos, SoundEvents.BLAZE_SHOOT, 3.0F);
		}
	}

	private static void tick(MinecraftServer server) {
		for (ServerLevel level : Level2.activeLevels(server)) {
			if (level.players().isEmpty()) continue;
			State state = level.getDataStorage().computeIfAbsent(State.TYPE);
			long seed = seed(level);
			if (level.getGameTime() % 60 == 0) drone(level, seed, state);
			for (String entry : state.values.keySet().toArray(String[]::new)) {
				if (!entry.startsWith(seed + ":") || !entry.endsWith(":lit")) continue;
				String key = entry.substring(0, entry.length() - 4);
				if (state.has(key + ":open")) continue;
				run(level, seed, state, key, level.getGameTime() - state.get(entry));
			}
		}
	}

	/** The north-west corner of the well keyed "seed:rx:rz", at y 0. */
	private static BlockPos corner(String key) {
		String[] parts = key.split(":");
		int edge = Level2Boiler.CELL0 * Level2Plan.CELL;
		return new BlockPos(Integer.parseInt(parts[1]) * Level2Plan.SIZE + edge, 0, Integer.parseInt(parts[2]) * Level2Plan.SIZE + edge);
	}

	private static void run(ServerLevel level, long seed, State state, String key, long since) {
		BlockPos corner = corner(key);
		// The windows and lamps, one height after another from the bed up.
		for (int i = 0; i < Level2Boiler.WINDOW_Y.length; i++) {
			if (since == i * 5L + 1) {
				long from = System.nanoTime();
				light(level, corner, i);
				LOGGER.info("Zero Boiler ignition step {} set in {} ms", i, (System.nanoTime() - from) / 1_000_000.0);
				sound(level, corner.offset(25, Level2Boiler.WINDOW_Y[i], 25), SoundEvents.FIRECHARGE_USE, 3.0F);
			}
		}
		long steaming = since - WARM_UP;
		if (steaming >= PRESSURE) {
			for (int i = 0; i < Level2Boiler.WINDOW_Y.length; i++) light(level, corner, i);
			openDoor(level, corner);
			state.put(key + ":open", 1);
			tell(level, key, "steady");
			sound(level, corner.offset(24, Level2Boiler.STOKER + 1, 17), SoundEvents.IRON_DOOR_OPEN, 3.0F);
		} else if (steaming >= 0) {
			vent(level, corner, (int) (steaming % CYCLE), (int) (steaming / CYCLE % 2));
		}
	}

	/** Lights step i; whatever is already lit, or has had something put in its place, is left alone. */
	private static void light(ServerLevel level, BlockPos corner, int i) {
		for (int[] spot : Level2Boiler.ignition(i)) {
			BlockPos pos = corner.offset(spot[0], spot[1], spot[2]);
			BlockState now = level.getBlockState(pos);
			if (spot[3] == 0 && now.is(Level2Blocks.FURNACE_WINDOW)) {
				level.setBlock(pos, now.setValue(BlockStateProperties.LIT, true), Block.UPDATE_ALL);
			} else if (spot[3] == 1 && now.is(Level2Blocks.BROKEN_CAGED_BULB)) {
				level.setBlock(pos, Level2Blocks.CAGED_BULB.defaultBlockState().setValue(Level2AxisBlock.AXIS, now.getValue(Level2AxisBlock.AXIS)), Block.UPDATE_ALL);
			} else if (spot[3] == 2 && now.isAir()) {
				level.setBlock(pos, Blocks.LIGHT.defaultBlockState(), Block.UPDATE_ALL);
			}
		}
	}

	/** Each boiler with someone in its well: a low hum while cold, a roar once it is lit. */
	private static void drone(ServerLevel level, long seed, State state) {
		Set<String> heard = new HashSet<>();
		for (ServerPlayer player : level.players()) {
			int[] at = Level2Boiler.well(seed, player.getBlockX(), player.getBlockZ());
			if (at == null) continue;
			String key = seed + ":" + at[2] + ":" + at[3];
			if (!heard.add(key)) continue;
			// From the middle of the boiler, loud enough for the whole well.
			BlockPos heart = corner(key).offset(25, Level2Boiler.GALLERY, 25);
			if (state.has(key + ":lit")) {
				sound(level, heart, Level2Sounds.MACHINE, 3.0F);
				sound(level, heart, SoundEvents.FURNACE_FIRE_CRACKLE, 3.0F);
			} else {
				sound(level, heart, Level2Sounds.HUM, 2.5F);
			}
		}
	}

	private static void openDoor(ServerLevel level, BlockPos corner) {
		for (int u = 24; u <= 25; u++) {
			for (int y = Level2Boiler.STOKER + 1; y <= Level2Boiler.STOKER + 2; y++) {
				BlockPos pos = corner.offset(u, y, 17);
				BlockState now = level.getBlockState(pos);
				// No shape updates: the halves are set one by one.
				if (now.is(Level2Blocks.LOCKED_STEEL_DOOR)) level.setBlock(pos, now.setValue(DoorBlock.OPEN, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
	}

	private static void vent(ServerLevel level, BlockPos corner, int cycle, int group) {
		if (cycle == 0) SCALDED.clear();
		for (int i = group; i < VENTS.length; i += 2) {
			BlockPos at = corner.offset(VENTS[i][0], VENTS[i][1], VENTS[i][2]);
			double x = at.getX() + 0.5, y = at.getY() + 0.2, z = at.getZ() + 0.5;
			if (cycle == 0) sound(level, at, Level2Sounds.STEAM, 0.7F);
			// The warning: little puffs off the floor, thickening.
			if (cycle < BLOW_FROM && cycle % 6 == 0) level.sendParticles(ParticleTypes.CLOUD, x, y, z, 1 + cycle / 8, 0.2, 0.05, 0.2, 0.01);
			if (cycle == BLOW_FROM) sound(level, at, Level2Sounds.STEAM, 2.0F);
			if (cycle < BLOW_FROM || cycle >= BLOW_TO) continue;
			if (cycle % 2 == 0) {
				// Count 0: the offsets are the particle's velocity, so this goes straight up.
				for (int jet = 0; jet < 4; jet++) {
					level.sendParticles(ParticleTypes.CLOUD, x + (level.getRandom().nextDouble() - 0.5) * 0.5, y, z + (level.getRandom().nextDouble() - 0.5) * 0.5, 0, 0.0, 1.0, 0.0, 0.25 + jet * 0.12);
				}
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y + 1.2, z, 0, 0.0, 1.0, 0.0, 0.08);
			}
			for (ServerPlayer player : level.players()) {
				if (player.isCreative() || player.isSpectator() || player.onClimbable() || SCALDED.contains(player.getUUID())) continue;
				double dx = player.getX() - x, dz = player.getZ() - z;
				if (dx * dx + dz * dz > 2.25 || Math.abs(player.getY() - at.getY()) > 1.5) continue;
				SCALDED.add(player.getUUID());
				player.hurtServer(level, level.damageSources().hotFloor(), SCALD);
				double away = 0.4 / Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
				player.push(dx * away, 0.1, dz * away);
				player.hurtMarked = true;
			}
		}
	}

	private static void tell(ServerLevel level, String key, String what) {
		BlockPos corner = corner(key);
		for (ServerPlayer player : level.players()) {
			if (player.blockPosition().closerThan(corner.offset(25, player.getBlockY(), 25), 48)) player.sendSystemMessage(message(what));
		}
	}

	private static Component message(String key) {
		return Component.translatable("message.noclip_backrooms.level2.boiler." + key);
	}

	private static void sound(ServerLevel level, BlockPos pos, SoundEvent sound, float volume) {
		level.playSound(null, pos, sound, SoundSource.BLOCKS, volume, 0.8F);
	}

	private static void give(ServerPlayer player, Item item, int count) {
		ItemStack stack = new ItemStack(item, count);
		if (!player.getInventory().add(stack)) player.drop(stack, false);
	}

	/** Valve turns, when each boiler was lit, whether it has opened and what has been taken; saved with this level. */
	private static final class State extends SavedData {
		static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("values", Map.of()).forGetter(state -> Map.copyOf(state.values))
		).apply(instance, State::new));

		static final SavedDataType<State> TYPE = new SavedDataType<>(
				BackroomsMod.id("level2_boiler_state"), () -> new State(Map.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

		final Map<String, Long> values;

		private State(Map<String, Long> values) {
			this.values = new HashMap<>(values);
		}

		boolean has(String key) {
			return values.containsKey(key);
		}

		long get(String key) {
			return values.getOrDefault(key, 0L);
		}

		void put(String key, long value) {
			values.put(key, value);
			setDirty();
		}
	}
}
