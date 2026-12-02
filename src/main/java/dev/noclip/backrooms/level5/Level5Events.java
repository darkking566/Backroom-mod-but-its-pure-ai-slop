package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.level5.Level5Plan.ZoneKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Environmental &amp; paranormal rules for Level 5 ("Terror Hotel"):
 * - Boiler Room high heat &amp; steam exhaustion (doubled in Furnace Room / deep Descent shaft)
 * - Beverly Room unfinished Mahjong table force-field repelling players within ~2.3 blocks
 * - Self-cleaning hotel structure: broken Main Hall / Beverly structural blocks quietly restore after 3 minutes
 * - Ambient hotel room doors occasionally unlocking or swinging shut behind wanderers
 * - Straight-corridor room-number loop anomaly &amp; sealed Level-6 hatch warning at Descent bottom
 */
final class Level5Events {
	private static final float BOILER_EXHAUSTION = 0.35F;
	private static final int WEAKENS_AFTER = 30;
	private static final int RESTORE_DELAY_TICKS = 20 * 180;
	private static final double MAHJONG_REPEL_RADIUS = 2.3;

	private static final Set<Block> NON_RESTORING_FURNITURE = Set.of(
			Level5Blocks.HOTEL_CHESTERFIELD, Level5Blocks.HOTEL_PEDESTAL_TABLE,
			Level5Blocks.HOTEL_BRASS_BED, Level5Blocks.HOTEL_WRITING_DESK,
			Level5Blocks.HOTEL_WARDROBE, Level5Blocks.HOTEL_PHONOGRAPH,
			Level5Blocks.HOTEL_DINING_TABLE, Level5Blocks.HOTEL_DINING_CHAIR,
			Level5Blocks.HOTEL_POTTED_PALM, Level5Blocks.HOTEL_SUITCASE,
			Level5Blocks.HOTEL_ROTARY_PHONE, Level5Blocks.HOTEL_BANKER_LAMP,
			Level5Blocks.BOILER_LOCKER,
			Level5Blocks.HOTEL_GRAND_PIANO, Level5Blocks.HOTEL_BILLIARD_TABLE,
			Level5Blocks.HOTEL_CLAWFOOT_TUB,
			Level5Blocks.HOTEL_HOUSEKEEPING_CART, Level5Blocks.HOTEL_LINEN_SHELF,
			Level5Blocks.HOTEL_KITCHEN_STOVE, Level5Blocks.HOTEL_PREP_ISLAND,
			Level5Blocks.HOTEL_VINTAGE_WASHER, Level5Blocks.HOTEL_VANITY_SINK,
			Level5Blocks.HOTEL_VINTAGE_TOILET, Level5Blocks.HOTEL_SWITCHBOARD);

	private record PendingRestore(ResourceKey<Level> dimension, BlockPos pos, BlockState state, int restoreAtTick) {
	}

	private static final class CorridorTrack {
		int lastGx = Integer.MIN_VALUE;
		int lastGz = Integer.MIN_VALUE;
		int dirX;
		int dirZ;
		int streak;
		boolean looped;
		int loopGx;
		int loopGz;
	}

	private static final Map<UUID, Integer> BOILER_HEAT_SECONDS = new HashMap<>();
	private static final Map<UUID, Integer> EARPLUGS_UNTIL = new HashMap<>();
	private static final Map<UUID, Integer> MAHJONG_MSG_TICK = new HashMap<>();
	private static final Map<UUID, CorridorTrack> LOOP_TRACKS = new HashMap<>();
	private static final Map<UUID, Long> LAST_DOOR_SHOWN = new HashMap<>();
	private static final Map<UUID, Integer> FREEZER_MSG_NEXT = new HashMap<>();
	private static final List<PendingRestore> RESTORES = new ArrayList<>();

	private Level5Events() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			BOILER_HEAT_SECONDS.clear();
			EARPLUGS_UNTIL.clear();
			MAHJONG_MSG_TICK.clear();
			LOOP_TRACKS.clear();
			LAST_DOOR_SHOWN.clear();
			FREEZER_MSG_NEXT.clear();
			RESTORES.clear();
		});
		PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
			if (!(world instanceof ServerLevel sl) || !Level5.is(sl)) return;
			if (Level5.inBoilerRoom(sl, pos.getX(), pos.getZ())) return;
			if (!Level5Blocks.ALL.contains(state.getBlock())) return;
			if (NON_RESTORING_FURNITURE.contains(state.getBlock()) || state.getBlock() instanceof DoorBlock) return;
			RESTORES.add(new PendingRestore(sl.dimension(), pos.immutable(), state,
					sl.getServer().getTickCount() + RESTORE_DELAY_TICKS));
		});
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (!(world instanceof ServerLevel sl) || !Level5.is(sl)) return InteractionResult.PASS;
			BlockPos pos = hit.getBlockPos();
			if (pos.getY() <= Level5Layout.DESCENT_FLOOR_Y + 1
					&& sl.getBlockState(pos).is(Level5Blocks.BOILER_FLOOR_GRATE)
					&& player instanceof ServerPlayer sp) {
				if (dev.noclip.backrooms.core.LevelExits.isOpen("6")) {
					dev.noclip.backrooms.core.LevelExits.use(sp, "6");
					sl.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7F, 0.65F);
				} else {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.descent_hatch_locked"));
					sl.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 0.65F);
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
		ServerTickEvents.END_SERVER_TICK.register(Level5Events::tick);
	}

	static void grantEarPlugsCalm(ServerPlayer player, int ticks) {
		EARPLUGS_UNTIL.put(player.getUUID(), player.level().getServer().getTickCount() + ticks);
	}

	static boolean hasEarPlugsCalm(ServerPlayer player) {
		Integer until = EARPLUGS_UNTIL.get(player.getUUID());
		return until != null && player.level().getServer().getTickCount() <= until;
	}

	static boolean isHeatProtected(ServerPlayer player) {
		if (player.hasEffect(MobEffects.FIRE_RESISTANCE)) return true;
		ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		ItemStack legs = player.getItemBySlot(EquipmentSlot.LEGS);
		ItemStack feet = player.getItemBySlot(EquipmentSlot.FEET);
		return head.is(BackroomsItems.BOILER_THERMAL_HELMET)
				&& chest.is(BackroomsItems.BOILER_THERMAL_CHESTPLATE)
				&& legs.is(BackroomsItems.BOILER_THERMAL_LEGGINGS)
				&& feet.is(BackroomsItems.BOILER_THERMAL_BOOTS);
	}

	static int pendingRestoreCount() {
		return RESTORES.size();
	}

	static void flushRestoresForTest(ServerLevel level) {
		processRestores(level.getServer(), Integer.MAX_VALUE);
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		if (now % 10 == 0) {
			for (ServerLevel level : Level5.activeLevels(server)) {
				for (ServerPlayer player : level.players()) {
					if (!player.isCreative() && !player.isSpectator()) {
						tickMahjongRepel(level, player, now);
						tickRoomLoop(level, player);
					}
					tickDoorRoomNumber(level, player);
				}
			}
		}
		if (now % 20 == 0) {
			processRestores(server, now);
			for (ServerLevel level : Level5.activeLevels(server)) {
				for (ServerPlayer player : level.players()) {
					tickBoilerHeat(level, player);
					tickFreezerChill(level, player, now);
				}
			}
		}
		if (now % 900 == 0 && now > 0) {
			for (ServerLevel level : Level5.activeLevels(server)) {
				for (ServerPlayer player : level.players()) {
					if (!Level5.inBoilerRoom(level, player.getBlockX(), player.getBlockZ())) {
						tickAmbientDoorQuirk(level, player);
					}
				}
			}
		}
	}

	private static void tickRoomLoop(ServerLevel level, ServerPlayer player) {
		long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
		ZoneKind zone = Level5Layout.tile(seed, player.getBlockX(), player.getBlockZ()).zone();
		CorridorTrack t = LOOP_TRACKS.computeIfAbsent(player.getUUID(), k -> new CorridorTrack());
		if (zone != ZoneKind.MAIN_CORRIDOR) {
			t.streak = 0;
			t.looped = false;
			t.lastGx = Integer.MIN_VALUE;
			return;
		}
		int gx = Math.floorDiv(player.getBlockX(), Level5Plan.CELL);
		int gz = Math.floorDiv(player.getBlockZ(), Level5Plan.CELL);
		if (t.lastGx == Integer.MIN_VALUE) {
			t.lastGx = gx;
			t.lastGz = gz;
			return;
		}
		int dx = gx - t.lastGx;
		int dz = gz - t.lastGz;
		if (dx == 0 && dz == 0) return;
		t.lastGx = gx;
		t.lastGz = gz;
		if (Math.abs(dx) + Math.abs(dz) != 1) {
			t.streak = 0;
			t.looped = false;
			return;
		}
		if (dx == t.dirX && dz == t.dirZ) {
			t.streak++;
			boolean again = t.looped && gx == t.loopGx && gz == t.loopGz;
			if (!t.looped && t.streak >= 4 && Level5Layout.loopSpot(seed, gx, gz, dx, dz)) {
				t.looped = true;
				t.loopGx = gx;
				t.loopGz = gz;
				again = true;
				player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.room_loop"));
			}
			if (again) {
				// One cell back, into an identical stretch: view and momentum are kept, to hide the jump as far as possible (wall lamps and portraits can still differ).
				player.teleportTo(level, player.getX() - dx * Level5Plan.CELL, player.getY(),
						player.getZ() - dz * Level5Plan.CELL,
						Set.of(Relative.DELTA_X, Relative.DELTA_Y, Relative.DELTA_Z, Relative.Y_ROT, Relative.X_ROT),
						0.0F, 0.0F, false);
				t.lastGx = gx - dx;
				t.lastGz = gz - dz;
			}
		} else if (t.looped && dx == -t.dirX && dz == -t.dirZ) {
			t.looped = false;
			t.streak = 1;
			t.dirX = dx;
			t.dirZ = dz;
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.room_loop_break"));
		} else {
			t.dirX = dx;
			t.dirZ = dz;
			t.streak = 1;
			t.looped = false;
		}
	}

	/** Shows a vintage golden room number plaque on ActionBar when looking at any hotel room door. */
	private static void tickDoorRoomNumber(ServerLevel level, ServerPlayer player) {
		HitResult hit = player.pick(4.5, 0.0F, false);
		if (!(hit instanceof BlockHitResult bhr) || hit.getType() != HitResult.Type.BLOCK) {
			LAST_DOOR_SHOWN.remove(player.getUUID());
			return;
		}
		BlockPos pos = bhr.getBlockPos();
		BlockState state = level.getBlockState(pos);
		if (!state.is(Level5Blocks.HOTEL_ROOM_DOOR)) {
			LAST_DOOR_SHOWN.remove(player.getUUID());
			return;
		}
		BlockPos base = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
		long key = base.asLong();
		if (Long.valueOf(key).equals(LAST_DOOR_SHOWN.get(player.getUUID()))) return;
		LAST_DOOR_SHOWN.put(player.getUUID(), key);

		long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
		CorridorTrack track = LOOP_TRACKS.get(player.getUUID());
		int roomNum;
		if (track != null && track.looped) {
			// During a room-number loop anomaly, doors repeat the exact same eerie 200-series numbers
			roomNum = 214 + Math.floorMod(base.getX() + base.getZ(), 2);
		} else {
			int floor = base.getY() >= Level5ChunkGenerator.UPPER_FLOOR_Y ? 2 : 1;
			int num = 1 + Math.floorMod(Level5Layout.hash(seed, base.getX(), base.getZ(), 587), 82);
			roomNum = floor * 100 + num;
		}
		boolean locked = state.getValue(Level5RoomDoorBlock.LOCKED);
		String langKey = locked
				? "message.noclip_backrooms.level5.door_number_locked"
				: "message.noclip_backrooms.level5.door_number_open";
		player.sendOverlayMessage(Component.translatable(langKey, roomNum));
	}

	/** Subtle biting chill & frost mist inside the Hotel Kitchen's Walk-In Freezer. */
	private static void tickFreezerChill(ServerLevel level, ServerPlayer player, int now) {
		BlockPos head = player.blockPosition().above();
		BlockPos ceilCheck = new BlockPos(head.getX(), Level5ChunkGenerator.FLOOR_Y + 4, head.getZ());
		if (!level.getBlockState(ceilCheck).is(Level5Blocks.HOTEL_FREEZER_WALL)) return;
		level.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 1.2, player.getZ(),
				6, 0.7, 0.5, 0.7, 0.01);
		if (!player.isCreative() && !player.isSpectator() && !isHeatProtected(player)) {
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0, true, false, false));
		}
		if (now >= FREEZER_MSG_NEXT.getOrDefault(player.getUUID(), 0)) {
			FREEZER_MSG_NEXT.put(player.getUUID(), now + 20 * 25);
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.freezer_chill"));
		}
	}

	private static void tickMahjongRepel(ServerLevel level, ServerPlayer player, int now) {
		int rx = Math.floorDiv(player.getBlockX(), Level5Plan.SIZE);
		int rz = Math.floorDiv(player.getBlockZ(), Level5Plan.SIZE);
		double tx = rx * Level5Plan.SIZE + 52.5;
		double ty = Level5ChunkGenerator.FLOOR_Y + 1.0;
		double tz = rz * Level5Plan.SIZE + 52.5;
		if (Math.abs(player.getY() - ty) > 2.2) return;
		double dx = player.getX() - tx;
		double dz = player.getZ() - tz;
		double dist = Math.hypot(dx, dz);
		if (dist < MAHJONG_REPEL_RADIUS) {
			double nx = dist > 0.05 ? dx / dist : 1.0;
			double nz = dist > 0.05 ? dz / dist : 0.0;
			player.setDeltaMovement(nx * 0.55, 0.22, nz * 0.55);
			player.hurtMarked = true;
			int lastMsg = MAHJONG_MSG_TICK.getOrDefault(player.getUUID(), -100);
			if (now - lastMsg >= 40) {
				MAHJONG_MSG_TICK.put(player.getUUID(), now);
				level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 0.75F);
				player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.mahjong_repel"));
			}
			// The shove knocks one tile off the table, once per Beverly Room (y -2 is a marker no block uses).
			if (Level5PoiEvents.claimOnce(level, new BlockPos(rx, -2, rz))) {
				level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.2, player.getZ(),
						new ItemStack(Level5Items.BEVERLY_MAHJONG_TILE)));
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.level5.mahjong_tile_drop"));
			}
		}
	}

	private static void tickBoilerHeat(ServerLevel level, ServerPlayer player) {
		int x = player.getBlockX(), z = player.getBlockZ();
		if (!Level5.inBoilerRoom(level, x, z)) {
			BOILER_HEAT_SECONDS.remove(player.getUUID());
			return;
		}
		long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
		ZoneKind zone = Level5Layout.tile(seed, x, z).zone();
		boolean extremeHeat = zone == ZoneKind.FURNACE_ROOM
				|| (zone == ZoneKind.DESCENT && player.getBlockY() < Level5Layout.PIT_FLOOR_Y);
		spawnBoilerSteam(level, player, extremeHeat);
		if (player.isCreative() || player.isSpectator() || isHeatProtected(player)) {
			BOILER_HEAT_SECONDS.remove(player.getUUID());
			return;
		}
		int seconds = BOILER_HEAT_SECONDS.merge(player.getUUID(), 1, Integer::sum);
		if (seconds == 1) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.boiler_heat"));
		}
		float exhaustion = BOILER_EXHAUSTION * (extremeHeat ? 2.0F : 1.0F);
		if (Level5Items.hasHeatGloves(player)) exhaustion *= 0.5F;
		player.causeFoodExhaustion(exhaustion);
		if (seconds >= WEAKENS_AFTER) {
			player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, true));
		}
	}

	private static void processRestores(MinecraftServer server, int now) {
		if (RESTORES.isEmpty()) return;
		Iterator<PendingRestore> it = RESTORES.iterator();
		while (it.hasNext()) {
			PendingRestore r = it.next();
			if (now < r.restoreAtTick()) continue;
			ServerLevel level = server.getLevel(r.dimension());
			if (level == null) {
				it.remove();
				continue;
			}
			if (!level.isLoaded(r.pos())) continue;
			// A big piece broke as a whole, so it comes back as a whole.
			Map<BlockPos, BlockState> cells = new HashMap<>();
			if (r.state().getBlock() instanceof Level5BigBlock big) {
				BlockPos origin = big.origin(r.pos(), r.state());
				Direction facing = r.state().getValue(Level5FacingBlock.FACING);
				for (int part = 0; part < big.parts(); part++) {
					cells.put(big.cell(origin, facing, part), r.state().setValue(Level5BigBlock.PART, part));
				}
			} else {
				cells.put(r.pos(), r.state());
			}
			if (cells.keySet().stream().allMatch(p -> level.getBlockState(p).isAir())) {
				if (cells.keySet().stream().anyMatch(p -> !level.getEntitiesOfClass(ServerPlayer.class, new AABB(p)).isEmpty())) continue;
				// No shape updates while it is only half there.
				int flags = cells.size() > 1 ? Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE : Block.UPDATE_ALL;
				cells.forEach((p, state) -> level.setBlock(p, state, flags));
			}
			it.remove();
		}
	}

	private static void tickAmbientDoorQuirk(ServerLevel level, ServerPlayer player) {
		RandomSource rng = level.getRandom();
		if (rng.nextBoolean()) {
			if (Level5RoomDoorBlock.unlockNearest(level, player.blockPosition(), 20)) {
				player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.door_self_unlock"));
			}
		} else {
			BlockPos center = player.blockPosition();
			for (BlockPos p : BlockPos.betweenClosed(center.offset(-16, -2, -16), center.offset(16, 2, 16))) {
				BlockState s = level.getBlockState(p);
				if (s.getBlock() instanceof Level5RoomDoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
						&& !s.getValue(Level5RoomDoorBlock.LOCKED) && s.getValue(DoorBlock.OPEN)) {
					Level5RoomDoorBlock.setLocked(level, p, s, false, false);
					level.playSound(null, p, Level5Sounds.DOOR_SLAM, SoundSource.BLOCKS, 0.65F, 0.95F);
					break;
				}
			}
		}
	}

	private static void spawnBoilerSteam(ServerLevel level, ServerPlayer player, boolean embers) {
		RandomSource rng = level.getRandom();
		for (int i = 0; i < 3; i++) {
			double sx = player.getX() + (rng.nextDouble() - 0.5) * 10.0;
			double sy = player.getY() + 0.3 + rng.nextDouble() * 1.4;
			double sz = player.getZ() + (rng.nextDouble() - 0.5) * 10.0;
			level.sendParticles(ParticleTypes.CLOUD, sx, sy, sz, 1, 0.15, 0.08, 0.15, 0.01);
			if (embers) {
				level.sendParticles(ParticleTypes.FLAME, sx, sy, sz, 1, 0.1, 0.08, 0.1, 0.01);
			}
		}
	}
}
