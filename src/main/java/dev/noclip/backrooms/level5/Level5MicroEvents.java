package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.core.rpg.PlayerStats;
import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.level1.Level1Items;
import dev.noclip.backrooms.level5.Level5Plan.ZoneKind;
import dev.noclip.backrooms.monsters.Monsters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ambient 3D positional soundscape + the documented Level 5 micro-events
 * (complementing {@link Level5Events}'s corridor room-loop and {@link Level5Blocks}'s service bell):
 * - Interactive: wall-knock party chatter + perception hollow stash, wardrobe coat-pocket search,
 *   phonograph jammed needle salvage, portrait own-face reflection, and antique mirror evening-gown figure.
 * - Periodic: solo-only shoulder tap &amp; whisper (blocked by earplugs), jazz skip + 10s silence,
 *   sequential hallway door slams, chandelier tremor dropping Prism Glass, Boiler steam bursts,
 *   and shifting room numbers behind wanderers.
 */
final class Level5MicroEvents {
	private static final int AMBIENT_INTERVAL = 180;
	private static final int MICRO_INTERVAL = 200;
	private static final double TEAMMATE_GUARD_SQ = 8.0 * 8.0;

	private record QueuedDoorSlam(ResourceKey<Level> dimension, BlockPos pos, int atTick) {
	}

	private static final Map<UUID, Integer> SILENCE_UNTIL = new HashMap<>();
	private static final Map<UUID, Integer> WALL_KNOCK_NEXT = new HashMap<>();
	private static final Map<UUID, Integer> PHONO_NEXT = new HashMap<>();
	private static final Map<UUID, Integer> MIRROR_NEXT = new HashMap<>();
	private static final Map<UUID, Integer> BED_REST_NEXT = new HashMap<>();
	private static final Map<UUID, Integer> PERIODIC_NEXT = new HashMap<>();
	private static final Map<UUID, Integer> CHANDELIER_NEXT = new HashMap<>();
	private static final List<QueuedDoorSlam> QUEUED_SLAMS = new ArrayList<>();

	private Level5MicroEvents() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			SILENCE_UNTIL.clear();
			WALL_KNOCK_NEXT.clear();
			PHONO_NEXT.clear();
			MIRROR_NEXT.clear();
			BED_REST_NEXT.clear();
			PERIODIC_NEXT.clear();
			CHANDELIER_NEXT.clear();
			QUEUED_SLAMS.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(Level5MicroEvents::tick);

		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) {
				return InteractionResult.PASS;
			}
			if (!(world instanceof ServerLevel sl) || !Level5.is(sl)) {
				return InteractionResult.PASS;
			}
			BlockPos pos = hit.getBlockPos();
			long seed = Level5ChunkGenerator.planSeed(sl.getChunkSource().randomState());
			// Never shadow Atrium 382 safes/suitcases handled by Level5Atrium382Events.
			int rx = Math.floorDiv(pos.getX(), Level5Plan.SIZE);
			int rz = Math.floorDiv(pos.getZ(), Level5Plan.SIZE);
			if (Level5Plan.of(seed, rx, rz).hasAtrium382
					&& Level5Atrium382.inAtriumFootprint(Math.floorMod(pos.getX(), Level5Plan.SIZE), Math.floorMod(pos.getZ(), Level5Plan.SIZE))) {
				Block b = sl.getBlockState(pos).getBlock();
				if (b == Level5Blocks.HOTEL_ROOM_SAFE || b == Level5Blocks.HOTEL_SUITCASE) {
					return InteractionResult.PASS;
				}
			}
			// Never shadow documented 1F POIs handled by Level5PoiEvents (2F mezzanine is independent).
			if (pos.getY() < Level5ChunkGenerator.UPPER_FLOOR_Y
					&& Level5PoiPlan.atCell(seed, pos.getX(), pos.getZ()) != null) {
				return InteractionResult.PASS;
			}
			return handleMicroInteract(sl, sp, seed, pos, sl.getBlockState(pos));
		});
	}

	private static InteractionResult handleMicroInteract(
			ServerLevel sl, ServerPlayer sp, long seed, BlockPos pos, BlockState state) {
		int now = sl.getServer().getTickCount();
		Block block = state.getBlock();
		// Loot only from where the hotel put it: wardrobes and phonographs drop themselves and can be set down again.
		boolean generated = Level5ChunkGenerator.blockAt(seed, pos.getX(), pos.getY(), pos.getZ()).is(block);

		if (block == Level5Blocks.HOTEL_WARDROBE) {
			if (!generated || !Level5PoiEvents.claimOnce(sl, Level5BigBlock.anchor(pos, state))) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.wardrobe_empty"));
				return InteractionResult.SUCCESS;
			}
			sl.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.55F, 1.15F);
			int roll = sl.getRandom().nextInt(100);
			if (roll < 45) {
				giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_ROOM_KEY));
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.wardrobe_key"));
			} else if (roll < 70) {
				ItemStack item = new ItemStack(switch (sl.getRandom().nextInt(3)) {
					case 0 -> Level5Items.HOTEL_EAR_PLUGS;
					case 1 -> Level5Items.HOTEL_SMELLING_SALTS;
					default -> Level5Items.HOTEL_SILVERWARE;
				});
				giveOrDrop(sp, item);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.wardrobe_item"));
			} else {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.wardrobe_empty"));
			}
			return InteractionResult.SUCCESS;
		}

		if (block == Level5Blocks.HOTEL_PHONOGRAPH) {
			if (now < PHONO_NEXT.getOrDefault(sp.getUUID(), 0)) return InteractionResult.SUCCESS;
			PHONO_NEXT.put(sp.getUUID(), now + 20 * 45);
			if (generated && Level5Layout.tile(seed, pos.getX(), pos.getZ()).zone() != ZoneKind.MAIN_CORRIDOR
					&& Level5PoiEvents.claimOnce(sl, Level5BigBlock.anchor(pos, state))) {
				sl.playSound(null, pos, Level5Sounds.JAZZ_SKIP, SoundSource.BLOCKS, 0.75F, 1.0F);
				giveOrDrop(sp, new ItemStack(BackroomsItems.COPPER_WIRE));
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.needle_found"));
			} else {
				sl.playSound(null, pos, Level5Sounds.JAZZ, SoundSource.BLOCKS, 0.75F, 1.0F);
				PlayerRpg.restoreSanity(sp, 2.0F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.phonograph_toggle"));
			}
			return InteractionResult.SUCCESS;
		}

		if (block == Level5Blocks.HOTEL_PORTRAIT || block == Level5Blocks.BEVERLY_MIRROR_PANEL) {
			if (now < MIRROR_NEXT.getOrDefault(sp.getUUID(), 0)) return InteractionResult.SUCCESS;
			MIRROR_NEXT.put(sp.getUUID(), now + 20 * 45);
			sl.playSound(null, pos, Level5Sounds.WHISPER, SoundSource.AMBIENT, 0.45F, 0.95F);
			if (!sp.isCreative() && !sp.isSpectator()) {
				PlayerRpg.drainSanity(sp, 2.0F);
			}
			String key = block == Level5Blocks.HOTEL_PORTRAIT
					? "message.noclip_backrooms.level5.micro.portrait_mirror"
					: "message.noclip_backrooms.level5.micro.gown_mirror";
			sp.sendOverlayMessage(Component.translatable(key));
			return InteractionResult.SUCCESS;
		}

		if (block == Level5Blocks.HOTEL_ROOM_SAFE) {
			if (!generated || !Level5PoiEvents.claimOnce(sl, Level5BigBlock.anchor(pos, state))) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.claimed"));
				return InteractionResult.SUCCESS;
			}
			sl.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.7F, 1.15F);
			boolean upper = pos.getY() >= Level5ChunkGenerator.UPPER_FLOOR_Y;
			int roll = sl.getRandom().nextInt(100);
			if (roll < 35) {
				giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_BRASS_TOKEN));
				giveOrDrop(sp, new ItemStack(Economy.LOST_COIN, upper ? 3 : 2));
			} else if (roll < 65) {
				giveOrDrop(sp, new ItemStack(Level1Items.ALMOND_WATER));
				giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_ROOM_KEY));
			} else if (roll < 85) {
				giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_EAR_PLUGS));
				giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_SMELLING_SALTS));
			} else {
				giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_HAND_BELL));
			}
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.safe_found"));
			return InteractionResult.SUCCESS;
		}

		// Non-POI suitcases and boiler lockers are protected by the treasure tag and cannot be broken,
		// so they must always respond when searched instead of acting as inert dead blocks.
		if (block == Level5Blocks.HOTEL_SUITCASE) {
			if (!generated || !Level5PoiEvents.claimOnce(sl, Level5BigBlock.anchor(pos, state))) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.claimed"));
				return InteractionResult.SUCCESS;
			}
			sl.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.65F, 1.1F);
			int roll = sl.getRandom().nextInt(100);
			if (roll < 40) {
				giveOrDrop(sp, new ItemStack(Economy.LOST_COIN, 1 + sl.getRandom().nextInt(2)));
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.luggage_found"));
			} else if (roll < 70) {
				giveOrDrop(sp, new ItemStack(sl.getRandom().nextBoolean() ? Level5Items.HOTEL_ROOM_KEY : Level1Items.BANDAGE));
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.luggage_found"));
			} else {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.suitcase_empty"));
			}
			return InteractionResult.SUCCESS;
		}

		if (block == Level5Blocks.BOILER_LOCKER) {
			if (!generated || !Level5PoiEvents.claimOnce(sl, Level5BigBlock.anchor(pos, state))) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.claimed"));
				return InteractionResult.SUCCESS;
			}
			sl.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.6F, 1.2F);
			int roll = sl.getRandom().nextInt(100);
			if (roll < 45) {
				giveOrDrop(sp, new ItemStack(BackroomsItems.SCRAP_METAL, 1 + sl.getRandom().nextInt(2)));
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.luggage_found"));
			} else if (roll < 75) {
				ItemStack item = new ItemStack(switch (sl.getRandom().nextInt(3)) {
					case 0 -> Level5Items.BOILER_HEAT_GLOVES;
					case 1 -> Level5Items.HOTEL_EAR_PLUGS;
					default -> Level1Items.BANDAGE;
				});
				giveOrDrop(sp, item);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.luggage_found"));
			} else {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.locker_empty"));
			}
			return InteractionResult.SUCCESS;
		}

		// Any guestroom or suite brass bed lets the wanderer catch a brief rest on a 90s cooldown.
		if (block == Level5Blocks.HOTEL_BRASS_BED) {
			if (now < BED_REST_NEXT.getOrDefault(sp.getUUID(), 0)) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.bed_wait"));
				return InteractionResult.SUCCESS;
			}
			BED_REST_NEXT.put(sp.getUUID(), now + 20 * 90);
			sp.setHealth(Math.min(sp.getMaxHealth(), sp.getHealth() + 4.0F));
			PlayerRpg.restoreSanity(sp, 8.0F);
			sl.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.7F, 0.95F);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.bed_rest"));
			return InteractionResult.SUCCESS;
		}

		if (block == Level5Blocks.HOTEL_GRAND_PIANO) {
			if (now < PHONO_NEXT.getOrDefault(sp.getUUID(), 0)) return InteractionResult.SUCCESS;
			PHONO_NEXT.put(sp.getUUID(), now + 20 * 45);
			sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.BLOCKS, 0.9F, 0.85F);
			sl.playSound(null, pos, Level5Sounds.JAZZ, SoundSource.AMBIENT, 0.55F, 0.95F);
			PlayerRpg.restoreSanity(sp, 3.0F);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.piano_play"));
			return InteractionResult.SUCCESS;
		}

		if (block == Level5Blocks.HOTEL_DAMASK_FACE) {
			if (now < MIRROR_NEXT.getOrDefault(sp.getUUID(), 0)) return InteractionResult.SUCCESS;
			MIRROR_NEXT.put(sp.getUUID(), now + 20 * 35);
			sl.playSound(null, pos, Level5Sounds.WHISPER, SoundSource.AMBIENT, 0.5F, 0.88F);
			if (!sp.isCreative() && !sp.isSpectator()) {
				PlayerRpg.drainSanity(sp, 1.5F);
			}
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.face_wallpaper"));
			return InteractionResult.SUCCESS;
		}

		if (block == Level5Blocks.HOTEL_CLAWFOOT_TUB) {
			ItemStack held = sp.getMainHandItem();
			if (held.is(net.minecraft.world.item.Items.GLASS_BOTTLE) && generated
					&& Level5PoiEvents.claimOnce(sl, Level5BigBlock.anchor(pos, state))) {
				if (!sp.isCreative()) held.shrink(1);
				giveOrDrop(sp, new ItemStack(Level1Items.ALMOND_WATER));
				sl.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8F, 1.0F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.tub_fill"));
			} else {
				sl.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5F, 1.15F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.tub_stale"));
			}
			return InteractionResult.SUCCESS;
		}

		// The reception desk keeps one hand bell in its drawer.
		if (block == Level5Blocks.HOTEL_FRONT_DESK && generated && Level5PoiEvents.claimOnce(sl, Level5BigBlock.anchor(pos, state))) {
			giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_HAND_BELL));
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.desk_bell"));
			return InteractionResult.SUCCESS;
		}

		if (sp.getMainHandItem().isEmpty() && isHotelWallpaperWall(block)) {
			if (now < WALL_KNOCK_NEXT.getOrDefault(sp.getUUID(), 0)) return InteractionResult.PASS;
			WALL_KNOCK_NEXT.put(sp.getUUID(), now + 20 * 20);
			triggerWallKnock(sl, sp, pos);
			return InteractionResult.SUCCESS;
		}

		return InteractionResult.PASS;
	}

	private static boolean isHotelWallpaperWall(Block block) {
		return block == Level5Blocks.HOTEL_DAMASK_RED
				|| block == Level5Blocks.HOTEL_DAMASK_GREEN
				|| block == Level5Blocks.HOTEL_DAMASK_CREAM
				|| block == Level5Blocks.HOTEL_WAINSCOT
				|| block == Level5Blocks.HOTEL_WOOD_PANEL
				|| block == Level5Blocks.BEVERLY_WALL;
	}

	private static void triggerWallKnock(ServerLevel sl, ServerPlayer sp, BlockPos pos) {
		sl.playSound(null, pos, SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 0.35F, 1.35F);
		sl.playSound(null, pos, Level5Sounds.PARTY, SoundSource.AMBIENT, 0.65F, 1.0F);
		PlayerStats stats = PlayerRpg.get(sp);
		int perceptionScore = stats.sanityStat() + stats.psi() + stats.luck();
		long seed = Level5ChunkGenerator.planSeed(sl.getChunkSource().randomState());
		int cellX = Math.floorDiv(pos.getX(), Level5Plan.CELL), cellZ = Math.floorDiv(pos.getZ(), Level5Plan.CELL);
		boolean sensed = perceptionScore >= 4 || sl.getRandom().nextInt(100) < 20;
		// Only a few cells have a thin wall, and each pays out once (y -1 is a marker no block uses).
		if (sensed && Level5Layout.thinWallCell(seed, cellX, cellZ)
				&& Level5PoiEvents.claimOnce(sl, new BlockPos(cellX, -1, cellZ))) {
			ItemStack loot = sl.getRandom().nextBoolean()
					? new ItemStack(Level5Items.HOTEL_BRASS_TOKEN)
					: new ItemStack(Level1Items.ALMOND_WATER);
			giveOrDrop(sp, loot);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.wall_stash"));
		} else {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.wall_party"));
		}
	}

	static void silence(ServerPlayer player, int ticks) {
		SILENCE_UNTIL.put(player.getUUID(), player.level().getServer().getTickCount() + ticks);
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		processQueuedDoorSlams(server, now);

		if (now % AMBIENT_INTERVAL == 0 && now > 0) {
			for (ServerLevel level : Level5.activeLevels(server)) {
				for (ServerPlayer sp : level.players()) {
					tickAmbientSound(level, sp, now);
				}
			}
		}

		if (now % MICRO_INTERVAL == 0 && now > 0) {
			for (ServerLevel level : Level5.activeLevels(server)) {
				long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
				for (ServerPlayer sp : level.players()) {
					if (sp.isCreative() || sp.isSpectator()) continue;
					if (now < PERIODIC_NEXT.getOrDefault(sp.getUUID(), 0)) continue;
					tickPeriodicMicroEvent(level, seed, sp, now);
				}
			}
		}
	}

	private static void tickAmbientSound(ServerLevel level, ServerPlayer sp, int now) {
		RandomSource rng = level.getRandom();
		int ox = rng.nextIntBetweenInclusive(-9, 9);
		int oz = rng.nextIntBetweenInclusive(-9, 9);
		BlockPos src = sp.blockPosition().offset(ox, rng.nextIntBetweenInclusive(-1, 2), oz);

		if (Level5.inBoilerRoom(level, sp.getBlockX(), sp.getBlockZ())) {
			long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
			ZoneKind zone = Level5Layout.tile(seed, sp.getBlockX(), sp.getBlockZ()).zone();
			boolean nearMoth = zone == ZoneKind.HIVE
					|| !level.getEntities(Monsters.DEATHMOTH, sp.getBoundingBox().inflate(18), e -> e.isAlive()).isEmpty();
			int roll = rng.nextInt(100);
			if (nearMoth && roll < 26) {
				level.playSound(null, src, Level5Sounds.MOTH_WINGS, SoundSource.AMBIENT, 0.55F, 0.95F + rng.nextFloat() * 0.12F);
			} else if (zone == ZoneKind.FURNACE_ROOM && roll < 45) {
				level.playSound(null, src, Level5Sounds.FURNACE_WHISPER, SoundSource.AMBIENT, 0.55F, 0.96F + rng.nextFloat() * 0.08F);
			} else if (roll < 62) {
				level.playSound(null, src, Level5Sounds.BOILER_RUMBLE, SoundSource.AMBIENT, 0.50F, 0.92F + rng.nextFloat() * 0.12F);
			} else if (roll < 82) {
				level.playSound(null, src, Level5Sounds.STEAM_HISS, SoundSource.AMBIENT, 0.42F, 0.95F + rng.nextFloat() * 0.14F);
			} else {
				level.playSound(null, src, Level5Sounds.PIPE_DRIP, SoundSource.AMBIENT, 0.48F, 0.95F + rng.nextFloat() * 0.15F);
			}
			return;
		}

		if (now < SILENCE_UNTIL.getOrDefault(sp.getUUID(), 0)) {
			return;
		}
		int roll = rng.nextInt(100);
		if (roll < 42) {
			BlockPos phonograph = nearestPhonograph(level, sp.blockPosition());
			if (phonograph != null) src = phonograph;
			level.playSound(null, src, Level5Sounds.JAZZ, SoundSource.AMBIENT, 0.42F, 0.97F + rng.nextFloat() * 0.06F);
		} else if (roll < 74) {
			level.playSound(null, src, Level5Sounds.SCONCE_HUM, SoundSource.AMBIENT, 0.35F, 0.95F + rng.nextFloat() * 0.10F);
		} else {
			level.playSound(null, src, Level5Sounds.PARTY, SoundSource.AMBIENT, 0.38F, 0.95F + rng.nextFloat() * 0.10F);
		}
	}

	private static BlockPos nearestPhonograph(ServerLevel level, BlockPos center) {
		BlockPos best = null;
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-14, 0, -14), center.offset(14, 1, 14))) {
			if (level.getBlockState(p).is(Level5Blocks.HOTEL_PHONOGRAPH)
					&& (best == null || p.distSqr(center) < best.distSqr(center))) {
				best = p.immutable();
			}
		}
		return best;
	}

	private static void tickPeriodicMicroEvent(ServerLevel level, long seed, ServerPlayer sp, int now) {
		RandomSource rng = level.getRandom();
		if (rng.nextInt(100) >= 34) return;

		boolean inBoiler = Level5.inBoilerRoom(level, sp.getBlockX(), sp.getBlockZ());
		if (inBoiler) {
			if (trySteamPipeBurst(level, sp)) {
				PERIODIC_NEXT.put(sp.getUUID(), now + 20 * 45);
			}
			return;
		}

		ZoneKind zone = Level5Layout.tile(seed, sp.getBlockX(), sp.getBlockZ()).zone();
		int roll = rng.nextInt(100);
		boolean fired = false;
		if (roll < 24) {
			fired = triggerSoloWhisper(level, sp);
		} else if (roll < 46) {
			fired = triggerJazzSilence(level, sp, now);
		} else if (roll < 66 && zone == ZoneKind.MAIN_CORRIDOR) {
			fired = triggerSequentialDoorSlam(level, sp, now);
		} else if (roll < 84) {
			fired = triggerDoorNumberShift(level, sp);
		} else if (now >= CHANDELIER_NEXT.getOrDefault(sp.getUUID(), 0)) {
			fired = triggerChandelierPrismDrop(level, sp, now);
		}
		if (fired) {
			PERIODIC_NEXT.put(sp.getUUID(), now + 20 * 50);
		}
	}

	private static boolean triggerSoloWhisper(ServerLevel level, ServerPlayer sp) {
		for (ServerPlayer other : level.players()) {
			if (other == sp || other.isSpectator()) continue;
			if (other.distanceToSqr(sp) <= TEAMMATE_GUARD_SQ) {
				return false;
			}
		}
		Vec3 look = sp.getLookAngle();
		Vec3 behind = sp.position().subtract(look.x * 1.5, 0.0, look.z * 1.5);
		if (Level5Events.hasEarPlugsCalm(sp)) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.earplugs_block"));
			return false;
		}
		level.playSound(null, behind.x, behind.y + 1.4, behind.z, Level5Sounds.WHISPER, SoundSource.AMBIENT, 0.80F, 1.0F);
		PlayerRpg.drainSanity(sp, 3.0F);
		sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.shoulder_tap"));
		return true;
	}

	private static boolean triggerJazzSilence(ServerLevel level, ServerPlayer sp, int now) {
		SILENCE_UNTIL.put(sp.getUUID(), now + 20 * 10);
		level.playSound(null, sp.blockPosition(), Level5Sounds.JAZZ_SKIP, SoundSource.AMBIENT, 0.75F, 1.0F);
		sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.jazz_silence"));
		return true;
	}

	private static boolean triggerSequentialDoorSlam(ServerLevel level, ServerPlayer sp, int now) {
		BlockPos center = sp.blockPosition();
		List<BlockPos> openDoors = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-20, -1, -20), center.offset(20, 1, 20))) {
			BlockState s = level.getBlockState(p);
			if (s.getBlock() instanceof Level5RoomDoorBlock
					&& s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
					&& s.getValue(DoorBlock.OPEN)) {
				openDoors.add(p.immutable());
			}
		}
		if (openDoors.size() < 2) return false;
		openDoors.sort(Comparator.comparingDouble(center::distSqr));
		int count = Math.min(4, openDoors.size());
		for (int i = 0; i < count; i++) {
			QUEUED_SLAMS.add(new QueuedDoorSlam(level.dimension(), openDoors.get(i), now + i * 6));
		}
		sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.door_slam_seq"));
		return true;
	}

	private static void processQueuedDoorSlams(MinecraftServer server, int now) {
		if (QUEUED_SLAMS.isEmpty()) return;
		Iterator<QueuedDoorSlam> it = QUEUED_SLAMS.iterator();
		while (it.hasNext()) {
			QueuedDoorSlam slam = it.next();
			if (now < slam.atTick()) continue;
			ServerLevel sl = server.getLevel(slam.dimension());
			if (sl != null && sl.isLoaded(slam.pos())) {
				BlockState s = sl.getBlockState(slam.pos());
				if (s.getBlock() instanceof Level5RoomDoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
					boolean locked = s.getValue(Level5RoomDoorBlock.LOCKED);
					Level5RoomDoorBlock.setLocked(sl, slam.pos(), s, locked, false);
					sl.playSound(null, slam.pos(), Level5Sounds.DOOR_SLAM, SoundSource.BLOCKS, 0.85F, 0.95F);
				}
			}
			it.remove();
		}
	}

	private static boolean triggerChandelierPrismDrop(ServerLevel level, ServerPlayer sp, int now) {
		BlockPos center = sp.blockPosition();
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-6, 1, -6), center.offset(6, 10, 6))) {
			Block b = level.getBlockState(p).getBlock();
			if (b == Level5Blocks.HOTEL_CHANDELIER_IRON_LIT
					|| b == Level5Blocks.HOTEL_CHANDELIER_IRON_DIM
					|| b == Level5Blocks.HOTEL_CHANDELIER_IRON_FLICKER) {
				CHANDELIER_NEXT.put(sp.getUUID(), now + 20 * 300);
				level.sendParticles(ParticleTypes.END_ROD, p.getX() + 0.5, p.getY() - 0.2, p.getZ() + 0.5,
						8, 0.35, 0.4, 0.35, 0.02);
				level.playSound(null, p, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, 1.35F);
				level.addFreshEntity(new ItemEntity(level, p.getX() + 0.5, sp.getY() + 0.4, p.getZ() + 0.5,
						new ItemStack(BackroomsItems.PRISM_GLASS)));
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.chandelier_drop"));
				return true;
			}
		}
		return false;
	}

	private static boolean trySteamPipeBurst(ServerLevel level, ServerPlayer sp) {
		BlockPos center = sp.blockPosition();
		BlockPos pipe = null;
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-5, -1, -5), center.offset(5, 3, 5))) {
			Block b = level.getBlockState(p).getBlock();
			if (b == Level5Blocks.BOILER_PIPE_LAGGED || b == Level5Blocks.BOILER_PIPE_RUST
					|| b == Level5Blocks.BOILER_PIPE_GAS || b == Level5Blocks.BOILER_PIPE_LEAK
					|| b == Level5Blocks.BOILER_HANDWHEEL) {
				pipe = p.immutable();
				break;
			}
		}
		if (pipe == null) return false;
		level.playSound(null, pipe, Level5Sounds.STEAM_HISS, SoundSource.BLOCKS, 0.95F, 1.0F);
		level.sendParticles(ParticleTypes.CLOUD, pipe.getX() + 0.5, pipe.getY() + 0.3, pipe.getZ() + 0.5,
				18, 0.45, 0.35, 0.45, 0.04);
		Vec3 push = sp.position().subtract(pipe.getX() + 0.5, pipe.getY(), pipe.getZ() + 0.5);
		double len = Math.max(0.1, Math.hypot(push.x, push.z));
		sp.setDeltaMovement(push.x / len * 0.45, 0.18, push.z / len * 0.45);
		sp.hurtMarked = true;
		if (!Level5Events.isHeatProtected(sp)) {
			sp.hurtServer(level, level.damageSources().onFire(), 1.5F);
		}
		sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.steam_burst"));
		return true;
	}

	private static boolean triggerDoorNumberShift(ServerLevel level, ServerPlayer sp) {
		BlockPos center = sp.blockPosition();
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-10, -1, -10), center.offset(10, 1, 10))) {
			if (level.getBlockState(p).getBlock() instanceof Level5RoomDoorBlock) {
				int roomNum = 100 + Math.floorMod(p.getX() * 31 ^ p.getZ() * 17 ^ level.getRandom().nextInt(400), 800);
				level.playSound(null, p, Level5Sounds.WHISPER, SoundSource.AMBIENT, 0.50F, 0.9F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.micro.door_shift", roomNum));
				return true;
			}
		}
		return false;
	}

	private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			player.drop(stack, false);
		}
	}

	static boolean triggerSoloWhisperForTest(ServerLevel level, ServerPlayer player) {
		return triggerSoloWhisper(level, player);
	}

	static void triggerWallKnockForTest(ServerLevel level, ServerPlayer player, BlockPos pos) {
		triggerWallKnock(level, player, pos);
	}
}
