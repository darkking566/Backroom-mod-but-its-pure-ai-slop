package dev.noclip.backrooms.level5;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.core.rpg.PlayerStats;
import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.level1.Level1Items;
import dev.noclip.backrooms.level5.Level5Plan.PlacedExit;
import dev.noclip.backrooms.level5.Level5PoiPlan.PlacedPoi;
import dev.noclip.backrooms.level5.Level5PoiPlan.PoiKind;
import dev.noclip.backrooms.monsters.Monsters;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Interactive events, persistent one-time loot tracking, boss encounters, and amnesia rules
 * for all 24 documented POIs in Level 5 ("Terror Hotel").
 * Containers strictly grant consumables, keys, currency, and crafting materials—never mod weapons/armor.
 */
final class Level5PoiEvents {
	static final String BEAST_BOSS_TAG = "noclip_backrooms_level5_beast_boss";
	static final String MOTH_QUEEN_TAG = "noclip_backrooms_level5_moth_queen";

	private static final int COOLDOWN_SHORT = 20 * 45;
	private static final int BANQUET_COOLDOWN = 20 * 60;
	private static final int REST_COOLDOWN = 20 * 60;
	private static final Map<UUID, Integer> PHONO_NEXT = new HashMap<>();
	private static final Map<UUID, Integer> PHONE_NEXT = new HashMap<>();
	private static final Map<UUID, Integer> BANQUET_NEXT = new HashMap<>();
	private static final Map<UUID, Integer> REST_NEXT = new HashMap<>();
	private static final Map<UUID, Integer> WHISPER_NEXT = new HashMap<>();
	private static final Map<BlockPos, Integer> BEAST_ARMED_UNTIL = new HashMap<>();
	private static final Map<Long, Set<BlockPos>> TURNED_VALVES = new HashMap<>();
	private static final Map<Long, Set<BlockPos>> GALLERY_SEEN = new HashMap<>();
	private static final Set<UUID> IN_VESTIBULE = new HashSet<>();

	private Level5PoiEvents() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			PHONO_NEXT.clear();
			PHONE_NEXT.clear();
			BANQUET_NEXT.clear();
			REST_NEXT.clear();
			WHISPER_NEXT.clear();
			BEAST_ARMED_UNTIL.clear();
			TURNED_VALVES.clear();
			GALLERY_SEEN.clear();
			IN_VESTIBULE.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(Level5PoiEvents::tick);

		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity.level() instanceof ServerLevel sl) || !Level5.is(sl)) return;
			if (entity.entityTags().contains(BEAST_BOSS_TAG)) {
				dropItem(sl, entity.blockPosition(), new ItemStack(BackroomsItems.CORE_MELANCHOLY_BELL));
			} else if (entity.entityTags().contains(MOTH_QUEEN_TAG)) {
				dropItem(sl, entity.blockPosition(), new ItemStack(BackroomsItems.CORE_ACID_QUEEN));
				dropItem(sl, entity.blockPosition(), new ItemStack(BackroomsItems.THERMAL_CORE));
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
			BlockState state = sl.getBlockState(pos);
			long seed = Level5ChunkGenerator.planSeed(sl.getChunkSource().randomState());
			PlacedPoi poi = Level5PoiPlan.atCell(seed, pos.getX(), pos.getZ());
			if (poi != null) {
				InteractionResult poiRes = handlePoiInteract(sl, sp, seed, pos, state, poi);
				if (poiRes != InteractionResult.PASS) return poiRes;
			}
			return handleHotelPropInteract(sl, sp, seed, pos, state);
		});
	}

	static InteractionResult usePoiContainerForTest(ServerLevel level, ServerPlayer player, BlockPos pos) {
		long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
		PlacedPoi poi = Level5PoiPlan.atCell(seed, pos.getX(), pos.getZ());
		if (poi == null) return InteractionResult.PASS;
		return handlePoiInteract(level, player, seed, pos, level.getBlockState(pos), poi);
	}

	static boolean isClaimed(ServerLevel level, BlockPos pos) {
		return state(level).isClaimed(pos);
	}

	static boolean isHotelHomeMember(ServerLevel level, UUID uuid) {
		return state(level).isHotelHomeMember(uuid);
	}

	static void registerHotelHomeMember(ServerLevel level, UUID uuid) {
		state(level).addHotelHomeMember(uuid);
	}

	/** First use of a spot in this instance of the level: saved with the level, so it resets only when the level does. */
	static boolean claimOnce(ServerLevel level, BlockPos pos) {
		return state(level).markClaimed(pos);
	}

	/** One free Hotel Home rest a minute, shared by the bed, the desk and the receptionist. */
	static boolean takeRest(ServerPlayer player) {
		int now = player.level().getServer().getTickCount();
		if (now < REST_NEXT.getOrDefault(player.getUUID(), 0)) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.hotel_home_wait"));
			return false;
		}
		REST_NEXT.put(player.getUUID(), now + REST_COOLDOWN);
		return true;
	}

	/** Saved-state key of the 7x7 cell holding {@code pos}; unique across regions. */
	static long cellKey(BlockPos pos) {
		return BlockPos.asLong(Math.floorDiv(pos.getX(), Level5Plan.CELL), 0, Math.floorDiv(pos.getZ(), Level5Plan.CELL));
	}

	private static int countHandwheelsInCell(ServerLevel sl, BlockPos pos) {
		int baseX = Math.floorDiv(pos.getX(), Level5Plan.CELL) * Level5Plan.CELL;
		int baseZ = Math.floorDiv(pos.getZ(), Level5Plan.CELL) * Level5Plan.CELL;
		int y = Level5ChunkGenerator.FLOOR_Y + 2;
		int count = 0;
		for (int lx = 1; lx <= 5; lx++) {
			for (int lz = 1; lz <= 5; lz++) {
				if (sl.getBlockState(new BlockPos(baseX + lx, y, baseZ + lz)).is(Level5Blocks.BOILER_HANDWHEEL)) {
					count++;
				}
			}
		}
		return Math.clamp(count, 1, 3);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 15 != 0) return;
		for (ServerLevel level : Level5.activeLevels(server)) {
			long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
			for (ServerPlayer sp : level.players()) {
				if (sp.isSpectator()) continue;
				inviteToOffice(level, seed, sp);
				PlacedPoi poi = Level5PoiPlan.atCell(seed, sp.getBlockX(), sp.getBlockZ());
				boolean nowInVestibule = poi != null && poi.kind() == PoiKind.VESTIBULE;
				if (nowInVestibule) {
					IN_VESTIBULE.add(sp.getUUID());
				} else if (IN_VESTIBULE.remove(sp.getUUID())) {
					sp.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, true, false, true));
					PlayerRpg.drainSanity(sp, 5.0F);
					sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level5.poi.vestibule_amnesia"));
				}
			}
		}
	}

	/** The first time someone comes near this region's office, a note slides out: "come and sit in my office". */
	static boolean inviteToOffice(ServerLevel level, long seed, ServerPlayer player) {
		int rx = Math.floorDiv(player.getBlockX(), Level5Plan.SIZE);
		int rz = Math.floorDiv(player.getBlockZ(), Level5Plan.SIZE);
		for (PlacedPoi poi : Level5PoiPlan.of(seed, rx, rz).pois) {
			if (poi.kind() != PoiKind.BEAST_OFFICE) continue;
			int dx = rx * Level5Plan.SIZE + poi.cellI() * Level5Plan.CELL + 3 - player.getBlockX();
			int dz = rz * Level5Plan.SIZE + poi.cellJ() * Level5Plan.CELL + 3 - player.getBlockZ();
			if (Math.hypot(dx, dz) > 32) return false;
			// One note per player per office: y -4 marker keyed by region, offset by the player.
			BlockPos marker = new BlockPos(rx * 4096 + (player.getUUID().hashCode() & 4095), -4, rz);
			if (!claimOnce(level, marker)) return false;
			level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8F, 0.7F);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.level5.poi.beast_note",
					compass(dx, dz), (int) Math.round(Math.hypot(dx, dz))));
			return true;
		}
		return false;
	}

	private static InteractionResult handlePoiInteract(ServerLevel sl, ServerPlayer sp, long seed,
			BlockPos pos, BlockState state, PlacedPoi poi) {
		int now = sl.getServer().getTickCount();
		PoiState data = state(sl);
		RandomSource rng = sl.getRandom();

		switch (poi.kind()) {
			case UNCOLLECTED_CART, PARTY_WALL -> {
				if (poi.kind() == PoiKind.PARTY_WALL && state.is(Level5Blocks.HOTEL_DAMASK_RED)
						&& pos.getY() > Level5ChunkGenerator.FLOOR_Y && pos.getY() <= Level5ChunkGenerator.FLOOR_Y + 2) {
					int y = Level5ChunkGenerator.FLOOR_Y;
					sl.setBlock(pos.atY(y + 1), Blocks.AIR.defaultBlockState(), 3);
					sl.setBlock(pos.atY(y + 2), Blocks.AIR.defaultBlockState(), 3);
					sl.playSound(null, pos, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 0.75F, 1.05F);
					sl.playSound(null, pos, Level5Sounds.PARTY, SoundSource.AMBIENT, 0.85F, 1.0F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.party_wall_open"));
					return InteractionResult.SUCCESS;
				}
				if (state.is(Level5Blocks.HOTEL_BREAKFAST_CART)) {
					if (data.isClaimed(pos)) {
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.claimed"));
						return InteractionResult.SUCCESS;
					}
					data.markClaimed(pos);
					if (poi.kind() == PoiKind.PARTY_WALL && rng.nextInt(100) < 65) {
						var guest = Monsters.FACELING.create(sl, EntitySpawnReason.EVENT);
						if (guest != null) {
							guest.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rng.nextFloat() * 360, 0);
							sl.addFreshEntity(guest);
						}
						sl.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.8F, 0.85F);
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.party_guest"));
					} else if (rng.nextInt(100) < 25) {
						var moth = Monsters.DEATHMOTH.create(sl, EntitySpawnReason.EVENT);
						if (moth != null) {
							moth.snapTo(pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 0, 0);
							sl.addFreshEntity(moth);
						}
						sl.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.9F, 1.3F);
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.cart_moth"));
					} else {
						giveOrDrop(sp, new ItemStack(rng.nextBoolean() ? Items.COOKED_BEEF : Items.BREAD, 2));
						if (rng.nextBoolean()) giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_SILVERWARE));
						sl.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.7F, 1.2F);
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.cart_food"));
					}
					return InteractionResult.SUCCESS;
				}
			}
			case HALF_PACKED_LUGGAGE -> {
				if (state.is(Level5Blocks.HOTEL_SUITCASE)) {
					return lootOnce(sl, sp, Level5BigBlock.anchor(pos, state), data, "message.noclip_backrooms.level5.poi.luggage_found",
							rng.nextBoolean()
									? new ItemStack(Economy.LOST_COIN, 2)
									: new ItemStack(Level5Items.HOTEL_ROOM_KEY),
							new ItemStack(Items.PAPER, 2));
				}
			}
			case LUGGAGE_BARRICADE -> {
				if (state.is(Level5Blocks.HOTEL_SUITCASE)) {
					return lootOnce(sl, sp, Level5BigBlock.anchor(pos, state), data, "message.noclip_backrooms.level5.poi.luggage_found",
							new ItemStack(Economy.LOST_COIN, 2), new ItemStack(Level1Items.BANDAGE));
				}
				if (state.is(Level5Blocks.HOTEL_LUGGAGE_CART)) {
					BlockPos anchor = Level5BigBlock.anchor(pos, state);
					sl.setBlock(anchor, Blocks.AIR.defaultBlockState(), 3);
					sl.playSound(null, pos, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 0.65F, 1.15F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.barricade_cleared"));
					return InteractionResult.SUCCESS;
				}
			}
			case SPINNING_PHONOGRAPH -> {
				if (state.is(Level5Blocks.HOTEL_PHONOGRAPH)) {
					if (now < PHONO_NEXT.getOrDefault(sp.getUUID(), 0)) {
						return InteractionResult.PASS;
					}
					PHONO_NEXT.put(sp.getUUID(), now + COOLDOWN_SHORT);
					PlayerRpg.restoreSanity(sp, 6.0F);
					sl.playSound(null, pos, Level5Sounds.JAZZ_SKIP, SoundSource.BLOCKS, 0.75F, 1.0F);
					Level5MicroEvents.silence(sp, 20 * 60);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.phonograph_calm"));
					return InteractionResult.SUCCESS;
				}
			}
			case RINGING_PHONE -> {
				if (state.is(Level5Blocks.HOTEL_ROTARY_PHONE)) {
					if (now < PHONE_NEXT.getOrDefault(sp.getUUID(), 0)) return InteractionResult.SUCCESS;
					PHONE_NEXT.put(sp.getUUID(), now + COOLDOWN_SHORT);
					if (Level5RoomDoorBlock.unlockNearest(sl, pos, 28)) {
						sl.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.8F, 1.4F);
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.phone_unlock"));
					} else {
						sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.BLOCKS, 0.6F, 0.7F);
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.phone_party"));
					}
					return InteractionResult.SUCCESS;
				}
			}
			case VANISHING_STAIN -> {
				if (state.is(Level5Blocks.HOTEL_SERVICE_BELL) || state.is(Level5Blocks.HOTEL_CARPET_BORDER)) {
					int cx = Math.floorDiv(pos.getX(), Level5Plan.CELL) * Level5Plan.CELL + 3;
					int cz = Math.floorDiv(pos.getZ(), Level5Plan.CELL) * Level5Plan.CELL + 3;
					BlockPos stainPos = new BlockPos(cx, Level5ChunkGenerator.FLOOR_Y, cz);
					if (!data.markClaimed(stainPos)) {
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.stain_faded"));
						return InteractionResult.SUCCESS;
					}
					if (sl.getBlockState(stainPos).is(Level5Blocks.HOTEL_CARPET_BORDER)) {
						sl.setBlock(stainPos, Level5Blocks.HOTEL_CARPET_SCARLET.defaultBlockState(), 3);
					}
					Mob nearest = null;
					double bestSq = 48.0 * 48.0;
					for (Mob m : sl.getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(48),
							e -> e.isAlive() && e instanceof net.minecraft.world.entity.monster.Enemy)) {
						double dSq = m.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
						if (dSq < bestSq) {
							bestSq = dSq;
							nearest = m;
						}
					}
					if (nearest != null) {
						int dx = nearest.getBlockX() - pos.getX(), dz = nearest.getBlockZ() - pos.getZ();
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.stain_monster",
								compass(dx, dz), (int) Math.round(Math.hypot(dx, dz))));
					} else {
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.stain_cold"));
					}
					return InteractionResult.SUCCESS;
				}
			}
			case MECHANIC_CORNER -> {
				if (state.is(Level5Blocks.BOILER_TOOLBENCH) || state.is(Level5Blocks.BOILER_LOCKER)) {
					return lootOnce(sl, sp, Level5BigBlock.anchor(pos, state), data, "message.noclip_backrooms.level5.poi.luggage_found",
							new ItemStack(rng.nextBoolean() ? Level5Items.BOILER_HEAT_GLOVES : Level1Items.BANDAGE),
							new ItemStack(BackroomsItems.SCRAP_METAL, 2));
				}
			}
			case HOTEL_HOME -> {
				if (state.is(Level5Blocks.HOTEL_BRASS_BED) || state.is(Level5Blocks.HOTEL_FRONT_DESK)) {
					if (!data.isHotelHomeMember(sp.getUUID())) {
						data.addHotelHomeMember(sp.getUUID());
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.hotel_home_signed"));
					} else if (takeRest(sp)) {
						sp.setHealth(Math.min(sp.getMaxHealth(), sp.getHealth() + 6.0F));
						sp.getFoodData().eat(6, 0.5F);
						PlayerRpg.restoreSanity(sp, 12.0F);
						sl.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.7F, 1.0F);
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.hotel_home_rest"));
					}
					return InteractionResult.SUCCESS;
				}
			}
			case MEG_HOUSEKEEPING, LOST_HALLWAYS_STUDY -> {
				if (state.is(Level5Blocks.HOTEL_MAP_TABLE)) {
					int[] exit = nearestExit(seed, pos.getX(), pos.getZ());
					int dx = exit[0] - pos.getX(), dz = exit[1] - pos.getZ();
					sl.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8F, 1.0F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.compass",
							compass(dx, dz), (int) Math.round(Math.hypot(dx, dz))));
					return InteractionResult.SUCCESS;
				}
				if (state.is(Level5Blocks.BOILER_LOCKER)) {
					return lootOnce(sl, sp, Level5BigBlock.anchor(pos, state), data, "message.noclip_backrooms.level5.poi.luggage_found",
							new ItemStack(Level1Items.ALMOND_WATER), new ItemStack(Level5Items.BOILER_HEAT_GLOVES));
				}
			}
			case ETERNAL_BANQUET -> {
				if (state.is(Level5Blocks.HOTEL_DINING_TABLE)) {
					if (now < BANQUET_NEXT.getOrDefault(sp.getUUID(), 0)) return InteractionResult.SUCCESS;
					BANQUET_NEXT.put(sp.getUUID(), now + BANQUET_COOLDOWN);
					sp.getFoodData().eat(6, 0.6F);
					PlayerRpg.drainSanity(sp, 4.0F);
					sl.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.8F, 1.0F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.banquet_eat"));
					return InteractionResult.SUCCESS;
				}
				if (state.is(Level5Blocks.HOTEL_DINING_CHAIR)) {
					if (now < BANQUET_NEXT.getOrDefault(sp.getUUID(), 0)) return InteractionResult.SUCCESS;
					BANQUET_NEXT.put(sp.getUUID(), now + COOLDOWN_SHORT);
					PlayerRpg.drainSanity(sp, 2.0F);
					sl.playSound(null, pos, Level5Sounds.PARTY, SoundSource.AMBIENT, 0.75F, 0.92F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.banquet_voices"));
					return InteractionResult.SUCCESS;
				}
			}
			case STARING_GALLERY -> {
				if (state.is(Level5Blocks.HOTEL_PORTRAIT)) {
					PlayerRpg.drainSanity(sp, 2.0F);
					long key = cellKey(pos);
					int baseX = Math.floorDiv(pos.getX(), Level5Plan.CELL) * Level5Plan.CELL;
					int baseZ = Math.floorDiv(pos.getZ(), Level5Plan.CELL) * Level5Plan.CELL;
					BlockPos safePos = new BlockPos(baseX + 1, Level5ChunkGenerator.FLOOR_Y + 1, baseZ + 3);
					if (!sl.getBlockState(safePos).is(Level5Blocks.HOTEL_ROOM_SAFE) && !data.isClaimed(safePos)) {
						Set<BlockPos> seen = GALLERY_SEEN.computeIfAbsent(key, k -> new HashSet<>());
						seen.add(pos.immutable());
						PlayerStats stats = PlayerRpg.get(sp);
						boolean highPerception = stats.sanityStat() + stats.psi() + stats.luck() >= 4;
						if (highPerception || seen.size() >= 2) {
							sl.setBlock(safePos, Level5Blocks.HOTEL_ROOM_SAFE.defaultBlockState()
									.setValue(Level5FacingBlock.FACING, net.minecraft.core.Direction.EAST), 3);
							sl.playSound(null, safePos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 0.9F);
							sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.gallery_reveal"));
							return InteractionResult.SUCCESS;
						}
					}
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.portrait_clue"));
					return InteractionResult.SUCCESS;
				}
				if (state.is(Level5Blocks.HOTEL_ROOM_SAFE)) {
					return openSafe(sl, sp, pos, data, false,
							new ItemStack(Economy.LOST_COIN, 3), new ItemStack(BackroomsItems.PRISM_GLASS));
				}
			}
			case LOCKED_LUXURY_SUITE -> {
				if (state.is(Level5Blocks.HOTEL_ROOM_SAFE)) {
					return openSafe(sl, sp, pos, data, true,
							new ItemStack(Level1Items.ALMOND_WATER, 2), new ItemStack(Level5Items.HOTEL_BRASS_TOKEN, 2));
				}
			}
			case STUCK_ELEVATOR -> {
				if (state.is(Level5Blocks.HOTEL_BANKER_LAMP) || state.is(Level5Blocks.HOTEL_PEDESTAL_TABLE)) {
					sl.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.75F, 1.0F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.stuck_elevator_note"));
					return InteractionResult.SUCCESS;
				}
				if (state.is(Level5Blocks.HOTEL_ROOM_SAFE)) {
					if (data.isClaimed(pos)) {
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.claimed"));
						return InteractionResult.SUCCESS;
					}
					ItemStack held = sp.getMainHandItem();
					boolean unlockedByToken = held.is(Level5Items.HOTEL_BRASS_TOKEN);
					boolean unlockedByFloor = Level5Elevator.hasVisitedFloor7(sp);
					if (!unlockedByToken && !unlockedByFloor) {
						sl.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.75F, 0.7F);
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.stuck_elevator_locked"));
						return InteractionResult.SUCCESS;
					}
					if (unlockedByToken && !sp.isCreative()) held.shrink(1);
					return openSafe(sl, sp, pos, data, false,
							new ItemStack(Level5Items.HOTEL_MASTER_KEY), new ItemStack(Level5Items.HOTEL_BRASS_TOKEN, 2));
				}
			}
			case VESTIBULE -> {
				if (state.is(Level5Blocks.HOTEL_WOOD_PANEL) && pos.getY() <= Level5ChunkGenerator.FLOOR_Y + 2
						&& pos.getY() > Level5ChunkGenerator.FLOOR_Y) {
					int y = Level5ChunkGenerator.FLOOR_Y;
					sl.setBlock(pos.atY(y + 1), Blocks.AIR.defaultBlockState(), 3);
					sl.setBlock(pos.atY(y + 2), Blocks.AIR.defaultBlockState(), 3);
					sl.playSound(null, pos, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 0.8F, 0.7F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.vestibule_door"));
					return InteractionResult.SUCCESS;
				}
				if (state.is(Level5Blocks.HOTEL_ROOM_SAFE)) {
					return openSafe(sl, sp, pos, data, false,
							new ItemStack(Economy.LOST_COIN, 4), new ItemStack(BackroomsItems.THERMAL_CORE));
				}
			}
			case ENGINEER_LOG -> {
				if (state.is(Level5Blocks.BOILER_HANDWHEEL)) {
					long key = cellKey(pos);
					if (data.isSolved(key)) {
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.valves_solved"));
						return InteractionResult.SUCCESS;
					}
					boolean safe = Level5Items.hasHeatGloves(sp) || Level5Events.isHeatProtected(sp);
					if (!safe) {
						sl.playSound(null, pos, Level5Sounds.STEAM_HISS, SoundSource.BLOCKS, 0.85F, 1.15F);
						sp.hurtServer(sl, sl.damageSources().onFire(), 2.0F);
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.valve_hot"));
						return InteractionResult.SUCCESS;
					}
					Set<BlockPos> turned = TURNED_VALVES.computeIfAbsent(key, k -> new HashSet<>());
					if (!turned.add(pos.immutable())) {
						sl.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.6F);
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.valve_already"));
						return InteractionResult.SUCCESS;
					}
					if (!sp.isCreative()) {
						ItemStack main = sp.getMainHandItem();
						ItemStack off = sp.getOffhandItem();
						if (main.is(Level5Items.BOILER_HEAT_GLOVES)) main.hurtAndBreak(1, sp, EquipmentSlot.MAINHAND);
						else if (off.is(Level5Items.BOILER_HEAT_GLOVES)) off.hurtAndBreak(1, sp, EquipmentSlot.OFFHAND);
					}
					int required = countHandwheelsInCell(sl, pos);
					int turns = turned.size();
					if (turns >= required) {
						data.markSolved(key);
						TURNED_VALVES.remove(key);
						PlayerRpg.grantXp(sp, 35);
						giveOrDrop(sp, new ItemStack(BackroomsItems.THERMAL_CORE));
						sl.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 16, 0.5, 0.4, 0.5, 0.03);
						sl.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.9F, 1.1F);
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.valves_solved"));
					} else {
						sl.playSound(null, pos, Level5Sounds.STEAM_HISS, SoundSource.BLOCKS, 0.7F, 1.15F);
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.valves_progress", turns, required));
					}
					return InteractionResult.SUCCESS;
				}
				if (state.is(Level5Blocks.BOILER_TOOLBENCH)) {
					sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level5.poi.engineer_note"));
					return lootOnce(sl, sp, Level5BigBlock.anchor(pos, state), data, "message.noclip_backrooms.level5.poi.luggage_found",
							new ItemStack(Level5Items.BOILER_HEAT_GLOVES), new ItemStack(BackroomsItems.PIPE_VALVE));
				}
			}
			case MOTH_NEST_OUTSKIRTS -> {
				if (state.is(Level5Blocks.BOILER_MOTH_NEST)) {
					ItemStack held = sp.getMainHandItem();
					if (held.is(Level1Items.ALMOND_WATER)) {
						if (!sp.isCreative()) held.shrink(1);
						PlayerRpg.restoreSanity(sp, 10.0F);
						sl.playSound(null, pos, SoundEvents.HONEY_BLOCK_STEP, SoundSource.BLOCKS, 0.8F, 1.2F);
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.nest_calm"));
						return InteractionResult.SUCCESS;
					}
					return lootOnce(sl, sp, Level5BigBlock.anchor(pos, state), data, "message.noclip_backrooms.level5.poi.nest_loot",
							new ItemStack(BackroomsItems.MOTH_CHITIN, 2), ItemStack.EMPTY);
				}
				if (state.is(Level5Blocks.BOILER_LOCKER)) {
					return lootOnce(sl, sp, Level5BigBlock.anchor(pos, state), data, "message.noclip_backrooms.level5.poi.luggage_found",
							new ItemStack(Level5Items.HOTEL_EAR_PLUGS), new ItemStack(Level1Items.BANDAGE));
				}
			}
			case FURNACE_WHISPERS -> {
				if (state.is(Level5Blocks.BOILER_FURNACE)) {
					if (!sp.isCrouching()) {
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.furnace_need_crouch"));
						return InteractionResult.SUCCESS;
					}
					if (now < WHISPER_NEXT.getOrDefault(sp.getUUID(), 0)) return InteractionResult.SUCCESS;
					WHISPER_NEXT.put(sp.getUUID(), now + COOLDOWN_SHORT);
					PlayerRpg.drainSanity(sp, 3.0F);
					sl.playSound(null, pos, Level5Sounds.FURNACE_WHISPER, SoundSource.BLOCKS, 0.8F, 1.0F);
					int[] exit = nearestExit(seed, pos.getX(), pos.getZ());
					int dx = exit[0] - pos.getX(), dz = exit[1] - pos.getZ();
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.furnace_whisper",
							compass(dx, dz), (int) Math.round(Math.hypot(dx, dz))));
					return InteractionResult.SUCCESS;
				}
			}
			case BEAST_OFFICE -> {
				if (state.is(Level5Blocks.HOTEL_WRITING_DESK) || state.is(Level5Blocks.HOTEL_BANKER_LAMP)) {
					long key = cellKey(pos);
					if (data.isBossDone(key)) return InteractionResult.PASS;
					int armed = BEAST_ARMED_UNTIL.getOrDefault(pos, 0);
					if (now > armed) {
						BEAST_ARMED_UNTIL.put(pos.immutable(), now + 20 * 25);
						sl.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8F, 0.8F);
						sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level5.poi.beast_file",
								sp.getName().getString()));
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.beast_invite_1"));
						return InteractionResult.SUCCESS;
					}
					BEAST_ARMED_UNTIL.remove(pos);
					data.markBossDone(key);
					PlayerStats stats = PlayerRpg.get(sp);
					ItemStack held = sp.getMainHandItem();
					boolean politeTruce = sp.isCrouching() && stats.sanityStat() >= 5
							&& (held.is(Level5Items.HOTEL_BRASS_TOKEN) || held.is(Level5Items.HOTEL_SILVERWARE));
					if (politeTruce) {
						if (!sp.isCreative()) held.shrink(1);
						giveOrDrop(sp, new ItemStack(Economy.LOST_COIN, 4));
						PlayerRpg.grantXp(sp, 25);
						sl.playSound(null, pos, Level5Sounds.SERVICE_BELL, SoundSource.BLOCKS, 0.85F, 0.85F);
						sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level5.poi.beast_truce"));
						return InteractionResult.SUCCESS;
					}
					if (stats.sanityStat() < 4) PlayerRpg.drainSanity(sp, 6.0F);
					var beast = Monsters.BEAST_LEVEL5.create(sl, EntitySpawnReason.EVENT);
					if (beast != null) {
						beast.snapTo(pos.getX() - 2.0, pos.getY(), pos.getZ() + 1.5, 0, 0);
						beast.addTag(BEAST_BOSS_TAG);
						beast.setPersistenceRequired();
						sl.addFreshEntity(beast);
					}
					sl.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 1.0F, 0.55F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.beast_invite_2"));
					return InteractionResult.SUCCESS;
				}
			}
			case MOTH_QUEEN_BOILER -> {
				if (state.is(Level5Blocks.BOILER_HORIZONTAL) || state.is(Level5Blocks.BOILER_MOTH_NEST)) {
					long key = cellKey(pos);
					if (data.isBossDone(key)) return InteractionResult.PASS;
					data.markBossDone(key);
					Mob queen = Monsters.MOTH_QUEEN.create(sl, EntitySpawnReason.EVENT);
					if (queen != null) {
						queen.snapTo(pos.getX() + 1.5, pos.getY() + 0.5, pos.getZ() + 1.5, 0, 0);
						queen.setPersistenceRequired();
						sl.addFreshEntity(queen);
						queen.addTag(MOTH_QUEEN_TAG);
					}
					for (int i = 0; i < 2; i++) {
						Mob escort = Monsters.PRAETOR_MOTH.create(sl, EntitySpawnReason.EVENT);
						if (escort != null) {
							escort.snapTo(pos.getX() + 2.0 + i, pos.getY() + 1.0, pos.getZ() + 2.0, 0, 0);
							sl.addFreshEntity(escort);
						}
					}
					sl.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 18, 0.6, 0.4, 0.6, 0.04);
					sl.playSound(null, pos, Level5Sounds.MOTH_WINGS, SoundSource.HOSTILE, 0.95F, 0.85F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.moth_queen_awaken"));
					return InteractionResult.SUCCESS;
				}
			}
			case LUGGAGE_ROOM -> {
				if (state.is(Level5Blocks.HOTEL_ROOM_SAFE)) {
					return openSafe(sl, sp, pos, data, false,
							new ItemStack(Level1Items.ALMOND_WATER, 2), new ItemStack(Level5Items.HOTEL_ROOM_KEY));
				}
				if (state.is(Level5Blocks.HOTEL_LUGGAGE_CART) || state.is(Level5Blocks.HOTEL_SUITCASE)) {
					BlockPos anchor = Level5BigBlock.anchor(pos, state);
					if (data.isClaimed(anchor)) {
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.claimed"));
						return InteractionResult.SUCCESS;
					}
					data.markClaimed(anchor);
					giveOrDrop(sp, new ItemStack(Economy.LOST_COIN, 3 + sl.getRandom().nextInt(4)));
					giveOrDrop(sp, new ItemStack(BackroomsItems.RAGS, 2));
					sl.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.75F, 1.05F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.luggage_room_found"));
					return InteractionResult.SUCCESS;
				}
				if (state.is(Level5Blocks.HOTEL_WRITING_DESK)) {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.luggage_ledger"));
					return InteractionResult.SUCCESS;
				}
			}
			case LOST_AND_FOUND -> {
				if (state.is(Level5Blocks.HOTEL_ROOM_SAFE)) {
					return openSafe(sl, sp, pos, data, false,
							new ItemStack(Level5Items.HOTEL_ROOM_KEY), new ItemStack(Level1Items.BANDAGE, 2));
				}
				if (state.is(Level5Blocks.HOTEL_SUITCASE)) {
					return lootOnce(sl, sp, Level5BigBlock.anchor(pos, state), data,
							"message.noclip_backrooms.level5.poi.lost_found_loot",
							new ItemStack(Level1Items.ALMOND_WATER), new ItemStack(Level5Items.HOTEL_EAR_PLUGS));
				}
			}
			default -> {
			}
		}
		return InteractionResult.PASS;
	}

	/** Interactive back-of-house, kitchen, restroom, laundry & switchboard props (work anywhere in Level 5). */
	private static InteractionResult handleHotelPropInteract(ServerLevel sl, ServerPlayer sp, long seed, BlockPos pos, BlockState state) {
		PoiState data = state(sl);
		BlockPos anchor = Level5BigBlock.anchor(pos, state);
		RandomSource rng = sl.getRandom();
		int now = sl.getServer().getTickCount();

		// 1. Marble Vanity Sink: fill Almond Water with glass bottle, or toggle brass faucet
		if (state.is(Level5Blocks.HOTEL_VANITY_SINK)) {
			ItemStack held = sp.getMainHandItem();
			if (held.is(Items.GLASS_BOTTLE)) {
				if (!data.isClaimed(anchor)) {
					data.markClaimed(anchor);
					if (!sp.isCreative()) held.shrink(1);
					giveOrDrop(sp, new ItemStack(Level1Items.ALMOND_WATER));
					sl.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.85F, 1.05F);
					sl.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5, 6, 0.15, 0.1, 0.15, 0.02);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.sink_fill"));
				} else {
					sl.playSound(null, pos, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 0.5F, 1.3F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.sink_dry"));
				}
				return InteractionResult.SUCCESS;
			}
			sl.playSound(null, pos, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 0.65F, 1.15F);
			sl.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5, 8, 0.15, 0.1, 0.15, 0.02);
			sp.sendOverlayMessage(Component.translatable(
					rng.nextInt(4) == 0 ? "message.noclip_backrooms.level5.prop.sink_mirror" : "message.noclip_backrooms.level5.prop.sink_run"));
			return InteractionResult.SUCCESS;
		}

		// 2. Hotel Dumbwaiter: pull up a hot meal tray or Almond Water once
		if (state.is(Level5Blocks.HOTEL_DUMBWAITER)) {
			sl.playSound(null, pos, Level5Sounds.SERVICE_BELL, SoundSource.BLOCKS, 0.8F, 1.15F);
			if (data.isClaimed(anchor)) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.dumbwaiter_empty"));
				return InteractionResult.SUCCESS;
			}
			data.markClaimed(anchor);
			ItemStack meal = switch (rng.nextInt(4)) {
				case 0 -> new ItemStack(Items.COOKED_BEEF, 2);
				case 1 -> new ItemStack(Level1Items.ALMOND_WATER, 2);
				case 2 -> new ItemStack(Items.BREAD, 3);
				default -> new ItemStack(Items.BAKED_POTATO, 2);
			};
			giveOrDrop(sp, meal);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.dumbwaiter_tray"));
			return InteractionResult.SUCCESS;
		}

		// 3. Linen Shelf & Housekeeping Cart: scavenge linens, bandages, Almond Water or spare room key
		if (state.is(Level5Blocks.HOTEL_LINEN_SHELF) || state.is(Level5Blocks.HOTEL_HOUSEKEEPING_CART)) {
			if (data.isClaimed(anchor)) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.claimed"));
				return InteractionResult.SUCCESS;
			}
			data.markClaimed(anchor);
			giveOrDrop(sp, new ItemStack(BackroomsItems.RAGS, 1 + rng.nextInt(2)));
			if (rng.nextInt(100) < 45) giveOrDrop(sp, new ItemStack(Level1Items.BANDAGE));
			else if (rng.nextInt(100) < 40) giveOrDrop(sp, new ItemStack(Level1Items.ALMOND_WATER));
			else if (rng.nextInt(100) < 25) giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_ROOM_KEY));
			sl.playSound(null, pos, SoundEvents.WOOL_STEP, SoundSource.BLOCKS, 0.85F, 1.0F);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.linen_scavenge"));
			return InteractionResult.SUCCESS;
		}

		// 4. Hotel Room Key Rack: grab a spare key or unlock nearest locked room door
		if (state.is(Level5Blocks.HOTEL_KEY_RACK)) {
			if (data.isClaimed(anchor)) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.claimed"));
				return InteractionResult.SUCCESS;
			}
			data.markClaimed(anchor);
			sl.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.55F, 1.5F);
			if (rng.nextBoolean()) {
				giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_ROOM_KEY));
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.key_rack_key"));
			} else if (Level5RoomDoorBlock.unlockNearest(sl, pos, 28)) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.key_rack_unlock"));
			} else {
				giveOrDrop(sp, new ItemStack(Level5Items.HOTEL_ROOM_KEY));
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.key_rack_key"));
			}
			return InteractionResult.SUCCESS;
		}

		// 5. 1930s Telephone Switchboard: patch into a random hotel line
		if (state.is(Level5Blocks.HOTEL_SWITCHBOARD)) {
			if (now < PHONE_NEXT.getOrDefault(sp.getUUID(), 0)) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.switchboard_busy"));
				return InteractionResult.SUCCESS;
			}
			PHONE_NEXT.put(sp.getUUID(), now + COOLDOWN_SHORT);
			sl.playSound(null, pos, Level5Sounds.SERVICE_BELL, SoundSource.BLOCKS, 0.75F, 0.85F);
			int roll = rng.nextInt(100);
			if (roll < 45 && Level5RoomDoorBlock.unlockNearest(sl, pos, 36)) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.switchboard_unlock"));
			} else if (roll < 75) {
				int[] exit = nearestExit(seed, pos.getX(), pos.getZ());
				int dx = exit[0] - pos.getX(), dz = exit[1] - pos.getZ();
				String dir = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? "E" : "W") : (dz > 0 ? "S" : "N");
				int dist = (int) Math.hypot(dx, dz);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.switchboard_exit", dir, dist));
			} else {
				PlayerRpg.drainSanity(sp, 2.0F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.switchboard_party"));
			}
			return InteractionResult.SUCCESS;
		}

		// 6. Vintage Rotary Washer: pull damp rags & stray coins left in pockets
		if (state.is(Level5Blocks.HOTEL_VINTAGE_WASHER)) {
			if (data.isClaimed(anchor)) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.claimed"));
				return InteractionResult.SUCCESS;
			}
			data.markClaimed(anchor);
			giveOrDrop(sp, new ItemStack(BackroomsItems.RAGS, 2));
			if (rng.nextInt(100) < 55) giveOrDrop(sp, new ItemStack(Economy.LOST_COIN, 1 + rng.nextInt(3)));
			sl.playSound(null, pos, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 0.65F, 0.9F);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.washer_loot"));
			return InteractionResult.SUCCESS;
		}

		// 7. Commercial Cast-Iron Hotel Stove: sear raw meat right on the hot range (great for Samantha!)
		if (state.is(Level5Blocks.HOTEL_KITCHEN_STOVE)) {
			ItemStack held = sp.getMainHandItem();
			ItemStack cooked = held.is(Items.BEEF) ? new ItemStack(Items.COOKED_BEEF)
					: held.is(Items.PORKCHOP) ? new ItemStack(Items.COOKED_PORKCHOP)
					: held.is(Items.CHICKEN) ? new ItemStack(Items.COOKED_CHICKEN)
					: held.is(Items.MUTTON) ? new ItemStack(Items.COOKED_MUTTON)
					: ItemStack.EMPTY;
			if (!cooked.isEmpty()) {
				if (!sp.isCreative()) held.shrink(1);
				giveOrDrop(sp, cooked);
				sl.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.65F, 1.3F);
				sl.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 8, 0.25, 0.15, 0.25, 0.02);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.stove_cook"));
			} else {
				sl.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0.01);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.prop.stove_hot"));
			}
			return InteractionResult.SUCCESS;
		}

		return InteractionResult.PASS;
	}

	private static InteractionResult lootOnce(ServerLevel sl, ServerPlayer sp, BlockPos pos, PoiState data,
			String msgKey, ItemStack primary, ItemStack bonus) {
		if (data.isClaimed(pos)) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.claimed"));
			return InteractionResult.SUCCESS;
		}
		data.markClaimed(pos);
		if (!primary.isEmpty()) giveOrDrop(sp, primary);
		if (!bonus.isEmpty()) giveOrDrop(sp, bonus);
		sl.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.75F, 1.1F);
		sp.sendOverlayMessage(Component.translatable(msgKey));
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult openSafe(ServerLevel sl, ServerPlayer sp, BlockPos pos, PoiState data,
			boolean requireKey, ItemStack primary, ItemStack bonus) {
		if (data.isClaimed(pos)) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.claimed"));
			return InteractionResult.SUCCESS;
		}
		if (requireKey) {
			ItemStack held = sp.getMainHandItem();
			if (held.is(Level5Items.HOTEL_ROOM_KEY)) {
				if (!sp.isCreative()) held.shrink(1);
			} else if (held.is(Level5Items.HOTEL_MASTER_KEY)) {
				if (!sp.isCreative()) held.hurtAndBreak(1, sp, EquipmentSlot.MAINHAND);
			} else {
				sl.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.75F, 0.7F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.safe_locked"));
				return InteractionResult.SUCCESS;
			}
		}
		data.markClaimed(pos);
		giveOrDrop(sp, primary);
		if (!bonus.isEmpty()) giveOrDrop(sp, bonus);
		sl.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.85F, 1.3F);
		sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.poi.safe_opened"));
		return InteractionResult.SUCCESS;
	}

	static int[] nearestExit(long seed, int x, int z) {
		int rx0 = Math.floorDiv(x, Level5Plan.SIZE), rz0 = Math.floorDiv(z, Level5Plan.SIZE);
		int[] best = {rx0 * Level5Plan.SIZE + 52, rz0 * Level5Plan.SIZE + 52};
		double bestDist = Double.MAX_VALUE;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				int rx = rx0 + dx, rz = rz0 + dz;
				Level5Plan plan = Level5Plan.of(seed, rx, rz);
				for (PlacedExit pe : plan.exits) {
					int ex = rx * Level5Plan.SIZE + (pe.cell() % Level5Plan.N) * Level5Plan.CELL + 3;
					int ez = rz * Level5Plan.SIZE + (pe.cell() / Level5Plan.N) * Level5Plan.CELL + 3;
					double d = Math.hypot(ex - x, ez - z);
					if (d < bestDist) {
						bestDist = d;
						best = new int[] {ex, ez};
					}
				}
			}
		}
		return best;
	}

	static String compass(int dx, int dz) {
		if (Math.abs(dx) >= Math.abs(dz) * 2) return dx >= 0 ? "E" : "W";
		if (Math.abs(dz) >= Math.abs(dx) * 2) return dz >= 0 ? "S" : "N";
		return (dz < 0 ? "N" : "S") + (dx >= 0 ? "E" : "W");
	}

	/** Level 1's almond water, held here so other Level 5 files need not import level1 (ArchitectureGuardTest). */
	static net.minecraft.world.item.Item almondWater() {
		return Level1Items.ALMOND_WATER;
	}

	static void giveOrDrop(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) player.drop(stack, false);
	}

	private static void dropItem(ServerLevel sl, BlockPos pos, ItemStack stack) {
		sl.addFreshEntity(new ItemEntity(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack));
	}

	private static PoiState state(ServerLevel sl) {
		return sl.getDataStorage().computeIfAbsent(PoiState.TYPE);
	}

	static final class PoiState extends SavedData {
		static final Codec<PoiState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.STRING.listOf().optionalFieldOf("claimed", List.of()).forGetter(PoiState::claimedList),
				Codec.STRING.listOf().optionalFieldOf("hotel_home_members", List.of()).forGetter(PoiState::memberList),
				Codec.STRING.listOf().optionalFieldOf("valves_solved", List.of()).forGetter(PoiState::solvedList),
				Codec.STRING.listOf().optionalFieldOf("boss_done", List.of()).forGetter(PoiState::bossList)
		).apply(instance, PoiState::fromSerialized));

		static final SavedDataType<PoiState> TYPE = new SavedDataType<>(
				BackroomsMod.id("level5_poi_state"),
				PoiState::new,
				CODEC,
				DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

		private final LongOpenHashSet claimed = new LongOpenHashSet();
		private final Set<UUID> hotelHomeMembers = new HashSet<>();
		private final LongOpenHashSet valvesSolved = new LongOpenHashSet();
		private final LongOpenHashSet bossDone = new LongOpenHashSet();

		boolean isClaimed(BlockPos pos) {
			return claimed.contains(pos.asLong());
		}

		boolean markClaimed(BlockPos pos) {
			if (!claimed.add(pos.asLong())) return false;
			setDirty();
			return true;
		}

		boolean isHotelHomeMember(UUID uuid) {
			return hotelHomeMembers.contains(uuid);
		}

		void addHotelHomeMember(UUID uuid) {
			if (hotelHomeMembers.add(uuid)) setDirty();
		}

		boolean isSolved(long key) {
			return valvesSolved.contains(key);
		}

		void markSolved(long key) {
			if (valvesSolved.add(key)) setDirty();
		}

		boolean isBossDone(long key) {
			return bossDone.contains(key);
		}

		void markBossDone(long key) {
			if (bossDone.add(key)) setDirty();
		}

		private List<String> claimedList() {
			return toLongStrings(claimed);
		}

		private List<String> memberList() {
			List<String> out = new ArrayList<>(hotelHomeMembers.size());
			for (UUID id : hotelHomeMembers) out.add(id.toString());
			return out;
		}

		private List<String> solvedList() {
			return toLongStrings(valvesSolved);
		}

		private List<String> bossList() {
			return toLongStrings(bossDone);
		}

		private static List<String> toLongStrings(LongOpenHashSet set) {
			List<String> out = new ArrayList<>(set.size());
			LongIterator it = set.iterator();
			while (it.hasNext()) out.add(Long.toString(it.nextLong()));
			return out;
		}

		private static PoiState fromSerialized(List<String> rawClaimed, List<String> rawMembers,
				List<String> rawSolved, List<String> rawBoss) {
			PoiState s = new PoiState();
			parseLongs(rawClaimed, s.claimed);
			parseLongs(rawSolved, s.valvesSolved);
			parseLongs(rawBoss, s.bossDone);
			for (String m : rawMembers) {
				try {
					s.hotelHomeMembers.add(UUID.fromString(m));
				} catch (IllegalArgumentException ignored) {
				}
			}
			return s;
		}

		private static void parseLongs(List<String> src, LongOpenHashSet dst) {
			for (String entry : src) {
				try {
					dst.add(Long.parseLong(entry));
				} catch (NumberFormatException ignored) {
				}
			}
		}
	}
}
