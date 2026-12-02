package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.level1.Level1Items;
import dev.noclip.backrooms.monsters.Monsters;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Entry ambiance, interactive plaques, explorable elevator-cage stashes, guardian awakening,
 * and persistent treasure safes inside Level 5's ultra-rare 5-tier megastructure
 * "Grand Atrium 382" ({@link Level5Atrium382}).
 */
final class Level5Atrium382Events {
	private static final Set<String> VISITED_ATRIUMS = new HashSet<>();

	private Level5Atrium382Events() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> VISITED_ATRIUMS.clear());

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if ((server.getTickCount() % 20) != 0) return;
			for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
				ServerLevel sl = sp.level();
				if (!Level5.is(sl)) continue;
				long seed = Level5ChunkGenerator.planSeed(sl.getChunkSource().randomState());
				int px = sp.getBlockX(), pz = sp.getBlockZ();
				int rx = Math.floorDiv(px, Level5Plan.SIZE);
				int rz = Math.floorDiv(pz, Level5Plan.SIZE);
				if (!Level5Plan.of(seed, rx, rz).hasAtrium382) continue;
				int lx = Math.floorMod(px, Level5Plan.SIZE);
				int lz = Math.floorMod(pz, Level5Plan.SIZE);
				if (!Level5Atrium382.inAtriumFootprint(lx, lz)) continue;

				String visitKey = sp.getUUID() + ":" + rx + "," + rz;
				if (VISITED_ATRIUMS.add(visitKey)) {
					sl.playSound(null, sp.blockPosition(), Level5Sounds.ELEVATOR_BELL, SoundSource.AMBIENT, 0.85F, 0.8F);
					sl.playSound(null, sp.blockPosition(), Level5Sounds.JAZZ, SoundSource.AMBIENT, 0.55F, 0.88F);
					sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level5.atrium382.enter"));
					BlockPos discoveryKey = new BlockPos(rx * Level5Plan.SIZE + Level5Atrium382.CENTER, Level5Atrium382.DOME_Y,
							rz * Level5Plan.SIZE + Level5Atrium382.CENTER);
					if (Level5PoiEvents.claimOnce(sl, discoveryKey)) {
						PlayerRpg.grantXp(sp, 50);
					}
				}
			}
		});

		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) {
				return InteractionResult.PASS;
			}
			if (!(world instanceof ServerLevel sl) || !Level5.is(sl)) {
				return InteractionResult.PASS;
			}
			BlockPos pos = hit.getBlockPos();
			long seed = Level5ChunkGenerator.planSeed(sl.getChunkSource().randomState());
			int rx = Math.floorDiv(pos.getX(), Level5Plan.SIZE);
			int rz = Math.floorDiv(pos.getZ(), Level5Plan.SIZE);
			if (!Level5Plan.of(seed, rx, rz).hasAtrium382) {
				return InteractionResult.PASS;
			}
			int lx = Math.floorMod(pos.getX(), Level5Plan.SIZE);
			int lz = Math.floorMod(pos.getZ(), Level5Plan.SIZE);
			if (!Level5Atrium382.inAtriumFootprint(lx, lz)) {
				return InteractionResult.PASS;
			}
			BlockState state = sl.getBlockState(pos);
			Level5Atrium382.Part part = Level5Atrium382.partAt(lx, pos.getY(), lz);

			if (part == Level5Atrium382.Part.PLAQUE_1F && state.is(Level5Blocks.BEVERLY_SILVER_PLAQUE)) {
				sl.playSound(null, pos, Level5Sounds.JAZZ, SoundSource.AMBIENT, 0.65F, 0.92F);
				sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level5.atrium382.plaque_1f"));
				if (Level5PoiEvents.claimOnce(sl, pos)) {
					PlayerRpg.grantXp(sp, 30);
					PlayerRpg.restoreSanity(sp, 10.0F);
				}
				return InteractionResult.SUCCESS;
			}
			if (part == Level5Atrium382.Part.PLAQUE_4F && state.is(Level5Blocks.BEVERLY_SILVER_PLAQUE)) {
				sl.playSound(null, pos, Level5Sounds.ELEVATOR_BELL, SoundSource.AMBIENT, 0.75F, 0.85F);
				sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level5.atrium382.plaque_4f"));
				if (Level5PoiEvents.claimOnce(sl, pos)) {
					PlayerRpg.grantXp(sp, 60);
					PlayerRpg.restoreSanity(sp, 15.0F);
				}
				return InteractionResult.SUCCESS;
			}
			if (part == Level5Atrium382.Part.PLAQUE_CAGE && state.is(Level5Blocks.BEVERLY_SILVER_PLAQUE)) {
				sl.playSound(null, pos, Level5Sounds.WHISPER, SoundSource.AMBIENT, 0.8F, 0.78F);
				sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level5.atrium382.plaque_cage"));
				if (Level5PoiEvents.claimOnce(sl, pos)) {
					PlayerRpg.grantXp(sp, 40);
					PlayerRpg.restoreSanity(sp, 10.0F);
					// Awaken a soaring guardian Deathmoth inside the upper atrium void
					Mob guardian = Monsters.DEATHMOTH.create(sl, EntitySpawnReason.EVENT);
					if (guardian != null) {
						double gx = rx * Level5Plan.SIZE + Level5Atrium382.CENTER + 0.5;
						double gy = Level5Atrium382.F4_Y + 6.0;
						double gz = rz * Level5Plan.SIZE + Level5Atrium382.CENTER + 0.5;
						guardian.setPos(gx, gy, gz);
						sl.addFreshEntity(guardian);
					}
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.atrium382.guardian_stir"));
				}
				return InteractionResult.SUCCESS;
			}
			if (part == Level5Atrium382.Part.SUITCASE_CAGE && state.is(Level5Blocks.HOTEL_SUITCASE)) {
				if (!Level5PoiEvents.claimOnce(sl, pos)) {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.claimed"));
					return InteractionResult.SUCCESS;
				}
				sl.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.75F, 1.05F);
				Level5PoiEvents.giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_BRASS_TOKEN));
				Level5PoiEvents.giveOrDrop(sp, new ItemStack(sl.getRandom().nextBoolean() ? Level1Items.ALMOND_WATER : Level5Items.HOTEL_ROOM_KEY));
				Level5PoiEvents.giveOrDrop(sp, new ItemStack(Economy.LOST_COIN, 2));
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.atrium382.cage_loot"));
				return InteractionResult.SUCCESS;
			}
			if ((part == Level5Atrium382.Part.SAFE_B1 || part == Level5Atrium382.Part.SAFE_4F || part == Level5Atrium382.Part.SAFE_CAGE)
					&& state.is(Level5Blocks.HOTEL_ROOM_SAFE)) {
				if (!Level5PoiEvents.claimOnce(sl, pos)) {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.claimed"));
					return InteractionResult.SUCCESS;
				}
				if (part == Level5Atrium382.Part.SAFE_B1) {
					Level5PoiEvents.giveOrDrop(sp, new ItemStack(BackroomsItems.THERMAL_CORE));
					Level5PoiEvents.giveOrDrop(sp, new ItemStack(Level5Items.BOILER_HEAT_GLOVES));
					Level5PoiEvents.giveOrDrop(sp, new ItemStack(Economy.LOST_COIN, 4));
				} else if (part == Level5Atrium382.Part.SAFE_CAGE) {
					Level5PoiEvents.giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_BRASS_TOKEN, 2));
					Level5PoiEvents.giveOrDrop(sp, new ItemStack(BackroomsItems.PRISM_GLASS));
					Level5PoiEvents.giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_SMELLING_SALTS));
				} else {
					Level5PoiEvents.giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_MASTER_KEY));
					Level5PoiEvents.giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_BRASS_TOKEN, 3));
					Level5PoiEvents.giveOrDrop(sp, new ItemStack(BackroomsItems.PRISM_GLASS, 2));
					Level5PoiEvents.giveOrDrop(sp, new ItemStack(Level1Items.ALMOND_WATER, 2));
				}
				sl.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.9F, 1.2F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.atrium382.safe_opened"));
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
	}
}
