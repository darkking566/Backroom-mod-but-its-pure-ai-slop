package dev.noclip.backrooms.level2;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.level0.ModItems;
import dev.noclip.backrooms.level1.Level1Items;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Right-clicking the points of interest. Only the block a {@link Level2PoiPlan} put there answers, so a toolbox or
 * crate elsewhere holds nothing, and each answers once per world.
 */
final class Level2PoiEvents {
	/** Lines left on the scraps of paper (message.noclip_backrooms.level2.poi.note0..4). */
	private static final int NOTES = 5;
	/** Lessons chalked on the stragglers' blackboard (lesson0..3). */
	private static final int LESSONS = 4;
	private static final String[] NUMBERS = {"07", "12", "31"};
	private static final int MAP_COOLDOWN = 20 * 60;
	/** Game time each player last read a map; a time later than now is from another world and does not count. */
	private static final Map<UUID, Long> MAP_READ = new HashMap<>();

	private Level2PoiEvents() {
	}

	static void register() {
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || player.isSecondaryUseActive() || !Level2.is(world)) {
				return InteractionResult.PASS;
			}
			BlockPos pos = hit.getBlockPos();
			if (world.isClientSide()) {
				// Without this the client goes on to use what is in the hand. It cannot ask the plan, so only for the blocks
				// nothing but a POI sets out (the toolbox and the notes are also found elsewhere and keep that quirk).
				return ownBlock(world.getBlockState(pos).getBlock()) ? InteractionResult.SUCCESS : InteractionResult.PASS;
			}
			if (!(world instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			long seed = Level2ChunkGenerator.planSeed(level.getChunkSource().randomState());
			Level2PoiPlan.Spot spot = Level2PoiPlan.at(seed, pos.getX(), pos.getZ());
			int h = pos.getY() - Level2ChunkGenerator.FLOOR_Y;
			Level2PoiPlan.Thing thing = spot == null || h < 1 || h > 3 ? null : spot.at(h);
			if (thing == null || !level.getBlockState(pos).is(Level2ChunkGenerator.poi(spot, thing).getBlock())) {
				return InteractionResult.PASS;
			}
			// The three drums stand together and give one draw between them.
			String key = thing == Level2PoiPlan.Thing.DRUM
					? seed + ":drums:" + Math.floorDiv(pos.getX(), Level2Plan.CELL) + "," + Math.floorDiv(pos.getZ(), Level2Plan.CELL)
					: seed + ":" + pos.asLong();
			return use(level, sp, pos, seed, spot, thing, key) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
	}

	private static boolean ownBlock(Block block) {
		return block == Level2Blocks.PARTS_TROLLEY || block == Level2Blocks.FLASHLIGHT_CRATE || block == Level2Blocks.LABELLED_DRUM
				|| block == Level2Blocks.STRIPPED_WIRING || block == Level2Blocks.TUNNEL_MAP || block == Level2Blocks.TUNNEL_MAP_FEATHER
				|| block == Level2Blocks.SUPPLY_NOTICE || block == Level2Blocks.SHIPPING_LIST || block == Level2Blocks.NOOK_TERMINAL
				|| block == Level2Blocks.NOOK_TERMINAL_LIT || block == Level2Blocks.VOID_ROPE || block == Level2Blocks.CHALK_TALLY
				|| Level2Blocks.PACKING_CRATES.contains(block) || block == Level2Blocks.HOPPER_CAR || block == Level2Blocks.BURNT_BATTERY
				|| block == Level2Blocks.SHUTOFF_WHEEL || block == Level2Blocks.VALVE_CABINET || block == Level2Blocks.LESSON_BLACKBOARD
				|| block == Level2Blocks.CLAW_SCRATCHES || block == Level2Blocks.LOOSE_BOARDS || block == Level2Blocks.SURVIVOR_SATCHEL;
	}

	private static boolean use(ServerLevel level, ServerPlayer player, BlockPos pos, long seed, Level2PoiPlan.Spot spot,
			Level2PoiPlan.Thing thing, String key) {
		State state = level.getDataStorage().computeIfAbsent(State.TYPE);
		boolean taken = state.claimed.contains(key);
		RandomSource random = level.getRandom();
		// What can be read again and again.
		switch (thing) {
			case PAPERS -> {
				// The note can be read again; what lies under it is found, or not, only the first time.
				player.sendSystemMessage(message("note" + Math.floorMod(pos.getX() * 31 + pos.getZ(), NOTES)));
				sound(level, pos, SoundEvents.BOOK_PAGE_TURN);
				if (!taken && random.nextInt(100) < 15) give(player, Level1Items.ALMOND_WATER, 1);
				state.claim(key);
				return true;
			}
			case TERMINAL, TERMINAL_LIT -> {
				// Each machine has its own log; its board comes out the first time.
				player.sendSystemMessage(message("log" + spot.variant()));
				sound(level, pos, SoundEvents.LEVER_CLICK);
				if (!taken) give(player, random.nextBoolean() ? BackroomsItems.OLD_CIRCUIT_BOARD : BackroomsItems.CAPACITOR, 1);
				state.claim(key);
				return true;
			}
			case MAP, MAP_TOP, MAP_FEATHER -> {
				readMap(level, player, pos, seed);
				return true;
			}
			case NOTICE -> {
				player.sendSystemMessage(message("notice"));
				sound(level, pos, SoundEvents.BOOK_PAGE_TURN);
				return true;
			}
			case LIST -> {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.level2.poi.list", NUMBERS[spot.variant()]));
				sound(level, pos, SoundEvents.BOOK_PAGE_TURN);
				return true;
			}
			case CHALK -> {
				player.sendSystemMessage(message("chalk"));
				return true;
			}
			case BOARD -> {
				player.sendSystemMessage(message("lesson" + Math.floorMod(pos.getX() * 31 + pos.getZ(), LESSONS)));
				sound(level, pos, SoundEvents.BOOK_PAGE_TURN);
				return true;
			}
			case SCRATCHES -> {
				player.sendSystemMessage(message("scratches"));
				return true;
			}
			case SATCHEL -> {
				// The page can be read again; the dressings are there once.
				player.sendSystemMessage(message("diary"));
				sound(level, pos, SoundEvents.BOOK_PAGE_TURN);
				if (!taken) give(player, BackroomsItems.FIELD_BANDAGE, 2);
				state.claim(key);
				return true;
			}
			case VALVE -> {
				turnValve(level, player, pos, state, key);
				return true;
			}
			case VALVE_CABINET -> {
				if (!taken && !valveShut(level, pos, seed, state)) {
					player.sendOverlayMessage(message("cabinet_blocked"));
					return true;
				}
			}
			case TROLLEY, TOOLBOX, CRATE, DRUM, WIRING, NUMBERED_CRATE, ROPE, HOPPER, BIG_BATTERY, LOOSE_BOARDS -> {
			}
			default -> {
				// Furniture: whatever the block itself does.
				return false;
			}
		}
		if (taken) {
			player.sendOverlayMessage(message("empty"));
			return true;
		}
		switch (thing) {
			case TROLLEY -> {
				int roll = random.nextInt(3);
				if (roll == 0) give(player, BackroomsItems.STEEL_GEAR, 1);
				else if (roll == 1) give(player, BackroomsItems.IRON_PIPE, 1);
				else give(player, BackroomsItems.RUSTY_SCREWS, 1 + random.nextInt(3));
				sound(level, pos, SoundEvents.CHAIN_BREAK);
			}
			case WIRING -> {
				give(player, BackroomsItems.COPPER_WIRE, 1 + random.nextInt(2));
				sound(level, pos, SoundEvents.CHAIN_BREAK);
				if (random.nextInt(100) < 25) {
					player.hurtServer(level, level.damageSources().magic(), 2.0F);
					sound(level, pos, SoundEvents.LIGHTNING_BOLT_IMPACT);
					player.sendOverlayMessage(message("shock"));
				}
			}
			case TOOLBOX -> {
				if (random.nextInt(100) < 15) give(player, Level1Items.CROWBAR, 1);
				else if (random.nextBoolean()) give(player, BackroomsItems.RUSTY_SCREWS, 2 + random.nextInt(3));
				else give(player, BackroomsItems.THIN_WIRE, 1 + random.nextInt(3));
				sound(level, pos, SoundEvents.IRON_TRAPDOOR_OPEN);
			}
			case CRATE -> {
				give(player, random.nextInt(100) < 10 ? ModItems.FLASHLIGHT : BackroomsItems.FLASHLIGHT_BATTERY_PACK, 1);
				sound(level, pos, SoundEvents.BARREL_OPEN);
			}
			case DRUM -> {
				ItemStack held = player.getMainHandItem();
				if (!held.is(Items.GLASS_BOTTLE)) {
					player.sendOverlayMessage(message("need_bottle"));
					return true;
				}
				held.consume(1, player);
				int roll = random.nextInt(100);
				if (roll < 70) {
					give(player, BackroomsItems.MURKY_WATER_VIAL, 1);
				} else if (roll < 85) {
					give(player, Level1Items.ALMOND_WATER, 1);
				} else {
					give(player, BackroomsItems.ACID_VIAL, 1);
					player.hurtServer(level, level.damageSources().magic(), 2.0F);
					player.sendOverlayMessage(message("acid"));
				}
				sound(level, pos, SoundEvents.BOTTLE_FILL);
			}
			case NUMBERED_CRATE -> {
				int roll = random.nextInt(4);
				if (roll == 0) give(player, BackroomsItems.IRON_PIPE, 1 + random.nextInt(2));
				else if (roll == 1) give(player, BackroomsItems.STEEL_GEAR, 1);
				else if (roll == 2) give(player, BackroomsItems.CAPACITOR, 1);
				else give(player, BackroomsItems.RAGS, 1 + random.nextInt(3));
				// The one the shipping list names was packed with a part to spare.
				Level2PoiPlan.Site site = Level2PoiPlan.site(seed, pos.getX(), pos.getZ());
				if (site != null && site.pick() == spot.variant()) give(player, BackroomsItems.STEEL_GEAR, 1);
				sound(level, pos, SoundEvents.BARREL_OPEN);
			}
			case ROPE -> {
				// A pack comes back on the end of it.
				give(player, Level1Items.ALMOND_WATER, 1);
				give(player, Level1Items.BANDAGE, 1);
				give(player, random.nextBoolean() ? BackroomsItems.FLASHLIGHT_BATTERY_PACK : Items.BREAD, 1);
				PlayerRpg.drainSanity(player, 8.0F);
				sound(level, pos, SoundEvents.WOOL_BREAK);
				player.sendOverlayMessage(message("rope"));
			}
			case VALVE_CABINET -> {
				give(player, BackroomsItems.PIPE_VALVE, 1);
				give(player, BackroomsItems.STEEL_GEAR, 1);
				give(player, Level1Items.ALMOND_WATER, 1);
				sound(level, pos, SoundEvents.IRON_TRAPDOOR_OPEN);
			}
			case HOPPER -> {
				give(player, BackroomsItems.STEEL_WHEEL, 2);
				give(player, BackroomsItems.BATTERY_CELL, 1);
				give(player, BackroomsItems.SCRAP_METAL, 4 + random.nextInt(4));
				give(player, BackroomsItems.IRON_PIPE, 2);
				sound(level, pos, SoundEvents.CHAIN_BREAK);
			}
			case BIG_BATTERY -> {
				give(player, BackroomsItems.HIGH_VOLTAGE_COIL, 1);
				sound(level, pos, SoundEvents.CHAIN_BREAK);
				if (random.nextInt(100) < 40) discharge(level, player, pos);
			}
			case LOOSE_BOARDS -> {
				give(player, Level1Items.ALMOND_WATER, 2);
				give(player, BackroomsItems.FLASHLIGHT_BATTERY_PACK, 1);
				give(player, BackroomsItems.FIELD_BANDAGE, 1);
				sound(level, pos, SoundEvents.BARREL_OPEN);
				// Something heard the boards come up.
				if (random.nextInt(100) < 25 && !Level2Hounds.heldOff(level.getServer()) && Level2Hounds.spawnPack(player) > 0) {
					player.sendOverlayMessage(message("heard"));
				}
			}
			default -> {
				return false;
			}
		}
		state.claim(key);
		return true;
	}

	/** Three turns shut the main: the steam stops and the cabinet behind it can be opened. */
	private static void turnValve(ServerLevel level, ServerPlayer player, BlockPos pos, State state, String key) {
		int turn = 1;
		while (turn <= 3 && state.claimed.contains(key + ":turn" + turn)) turn++;
		if (turn > 3) {
			player.sendOverlayMessage(message("valve_closed"));
			return;
		}
		state.claim(key + ":turn" + turn);
		sound(level, pos, SoundEvents.IRON_TRAPDOOR_CLOSE);
		player.sendOverlayMessage(message("valve" + turn));
		if (turn < 3) return;
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos at = pos.relative(side);
			BlockState main = level.getBlockState(at);
			if (main.is(Level2Blocks.BURST_MAIN)) {
				level.setBlock(at, Level2Blocks.BURST_MAIN_CLOSED.withPropertiesOf(main), Block.UPDATE_ALL);
				sound(level, at, SoundEvents.FIRE_EXTINGUISH);
			}
		}
	}

	/** Whether the wheel beside this cabinet has had its three turns. */
	private static boolean valveShut(ServerLevel level, BlockPos pos, long seed, State state) {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos at = pos.relative(side);
			if (level.getBlockState(at).is(Level2Blocks.SHUTOFF_WHEEL) && state.claimed.contains(seed + ":" + at.asLong() + ":turn3")) return true;
		}
		return false;
	}

	/** What charge is left in the battery: a jolt, and the next circuit over goes dark. */
	private static void discharge(ServerLevel level, ServerPlayer player, BlockPos pos) {
		player.hurtServer(level, level.damageSources().magic(), 4.0F);
		sound(level, pos, SoundEvents.LIGHTNING_BOLT_IMPACT);
		player.sendOverlayMessage(message("discharge"));
		int span = Level2Plan.CELL * Level2Layout.CIRCUIT;
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (Level2LightBlock.cut(level, pos.relative(side, span)) > 0) return;
		}
	}

	/** Which way, and how far, the nearest way out of this level is; once a minute each. */
	private static void readMap(ServerLevel level, ServerPlayer player, BlockPos pos, long seed) {
		long now = level.getGameTime();
		Long last = MAP_READ.get(player.getUUID());
		if (last != null && now >= last && now - last < MAP_COOLDOWN) {
			player.sendOverlayMessage(message("map_wait"));
			return;
		}
		MAP_READ.put(player.getUUID(), now);
		sound(level, pos, SoundEvents.BOOK_PAGE_TURN);
		int[] exit = nearestExit(seed, pos.getX(), pos.getZ());
		if (exit == null) {
			player.sendSystemMessage(message("map_blank"));
			return;
		}
		int dx = exit[0] - pos.getX(), dz = exit[1] - pos.getZ();
		// Eighths of a turn clockwise from north (-z).
		int way = Math.floorMod((int) Math.round(Math.atan2(dx, -dz) / (Math.PI / 4)), 8);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.level2.poi.map",
				message("way" + way), (int) Math.round(Math.hypot(dx, dz))));
	}

	/** The column of the nearest exit door in this region and the eight round it, or null. */
	static int[] nearestExit(long seed, int x, int z) {
		int[] best = null;
		double bestAway = Double.MAX_VALUE;
		for (int rx = Math.floorDiv(x, Level2Plan.SIZE) - 1; rx <= Math.floorDiv(x, Level2Plan.SIZE) + 1; rx++) {
			for (int rz = Math.floorDiv(z, Level2Plan.SIZE) - 1; rz <= Math.floorDiv(z, Level2Plan.SIZE) + 1; rz++) {
				Level2Plan plan = Level2Plan.of(seed, rx, rz);
				for (int cell = 0; cell < Level2Plan.N * Level2Plan.N; cell++) {
					for (int d = 0; d < 4; d++) {
						if (plan.feature(cell, d) != Level2Plan.Feature.EXIT) continue;
						int ex = rx * Level2Plan.SIZE + cell % Level2Plan.N * Level2Plan.CELL + 2;
						int ez = rz * Level2Plan.SIZE + cell / Level2Plan.N * Level2Plan.CELL + 2;
						double away = Math.hypot(ex - x, ez - z);
						if (away < bestAway) {
							bestAway = away;
							best = new int[] {ex, ez};
						}
					}
				}
			}
		}
		return best;
	}

	private static Component message(String key) {
		return Component.translatable("message.noclip_backrooms.level2.poi." + key);
	}

	private static void sound(ServerLevel level, BlockPos pos, SoundEvent sound) {
		level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.7F, 1.0F);
	}

	private static void give(ServerPlayer player, Item item, int count) {
		ItemStack stack = new ItemStack(item, count);
		if (!player.getInventory().add(stack)) player.drop(stack, false);
	}

	/** Which spots have been searched, saved with this level; the seed is in the key because the level is remade. */
	private static final class State extends SavedData {
		static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.STRING.listOf().optionalFieldOf("claimed", List.of()).forGetter(state -> List.copyOf(state.claimed))
		).apply(instance, State::new));

		static final SavedDataType<State> TYPE = new SavedDataType<>(
				BackroomsMod.id("level2_poi_state"), () -> new State(List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

		final Set<String> claimed;

		private State(List<String> claimed) {
			this.claimed = new HashSet<>(claimed);
		}

		void claim(String key) {
			if (claimed.add(key)) setDirty();
		}
	}
}
