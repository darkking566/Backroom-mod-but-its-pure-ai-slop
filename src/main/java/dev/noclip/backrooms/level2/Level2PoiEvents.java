package dev.noclip.backrooms.level2;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.level0.ModItems;
import dev.noclip.backrooms.level1.Level1Items;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Right-clicking the points of interest. Only the block a {@link Level2PoiPlan} put there answers, so a toolbox or
 * crate elsewhere holds nothing, and each answers once per world.
 */
final class Level2PoiEvents {
	/** Lines left on the scraps of paper (message.noclip_backrooms.level2.poi.note0..4). */
	private static final int NOTES = 5;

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
				Block block = world.getBlockState(pos).getBlock();
				return block == Level2Blocks.PARTS_TROLLEY || block == Level2Blocks.FLASHLIGHT_CRATE
						|| block == Level2Blocks.LABELLED_DRUM || block == Level2Blocks.STRIPPED_WIRING
						? InteractionResult.SUCCESS : InteractionResult.PASS;
			}
			if (!(world instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			long seed = Level2ChunkGenerator.planSeed(level.getChunkSource().randomState());
			Level2PoiPlan.Spot spot = Level2PoiPlan.at(seed, pos.getX(), pos.getZ());
			if (spot == null || spot.thing() == Level2PoiPlan.Thing.SPACE || spot.thing() == Level2PoiPlan.Thing.CHAIR) {
				return InteractionResult.PASS;
			}
			int y = Level2ChunkGenerator.FLOOR_Y + (spot.thing() == Level2PoiPlan.Thing.WIRING ? 2 : 1);
			if (pos.getY() != y || !level.getBlockState(pos).is(Level2ChunkGenerator.poi(spot).getBlock())) {
				return InteractionResult.PASS;
			}
			// The three drums stand together and give one draw between them.
			String key = spot.thing() == Level2PoiPlan.Thing.DRUM
					? seed + ":drums:" + Math.floorDiv(pos.getX(), Level2Plan.CELL) + "," + Math.floorDiv(pos.getZ(), Level2Plan.CELL)
					: seed + ":" + pos.asLong();
			return use(level, sp, pos, spot.thing(), key) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
	}

	private static boolean use(ServerLevel level, ServerPlayer player, BlockPos pos, Level2PoiPlan.Thing thing, String key) {
		State state = level.getDataStorage().computeIfAbsent(State.TYPE);
		boolean taken = state.claimed.contains(key);
		RandomSource random = level.getRandom();
		switch (thing) {
			case PAPERS -> {
				// The note can be read again; what lies under it is found, or not, only the first time.
				player.sendSystemMessage(message("note" + Math.floorMod(pos.getX() * 31 + pos.getZ(), NOTES)));
				sound(level, pos, SoundEvents.BOOK_PAGE_TURN);
				if (!taken && random.nextInt(100) < 15) give(player, Level1Items.ALMOND_WATER, 1);
				state.claim(key);
				return true;
			}
			case LADDER -> {
				return false;
			}
			default -> {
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
			default -> {
				return false;
			}
		}
		state.claim(key);
		return true;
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
