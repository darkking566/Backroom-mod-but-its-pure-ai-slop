package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.core.people.Activity;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.core.trade.ShopRole;
import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.level1.Level1Items;
import dev.noclip.backrooms.level5.Level5Layout.Kind;
import dev.noclip.backrooms.level5.Level5PoiPlan.PlacedPoi;
import dev.noclip.backrooms.level5.Level5PoiPlan.PoiKind;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.samantha.Samantha;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/**
 * Populates and handles interactions for Level 5's communities and special NPCs:
 * - M.E.G. "Housekeeping" Outpost (scout, medic, quartermaster supplier)
 * - Hotel Home Receptionist (registration, paid rest/food/keys without overriding respawn)
 * - Lost Hallways Society Archivist (trades paper/records for exit bearings)
 * - "The Originals" in the Beverly Room: historical guests who stroll, trade only now and then and leave if struck
 * - Samantha the talking cat (spawns at #18 fireplace nook; AI & readings handled by Samantha entity)
 */
public final class Level5Factions {
	static final String MEG_SCOUT_TAG = "noclip_backrooms_level5_meg_scout";
	static final String MEG_MEDIC_TAG = "noclip_backrooms_level5_meg_medic";
	static final String HOTEL_HOME_TAG = "noclip_backrooms_level5_hotel_home";
	static final String ARCHIVIST_TAG = "noclip_backrooms_level5_archivist";
	static final String ORIGINALS_TAG = "noclip_backrooms_level5_originals";
	static final String SAMANTHA_TAG = "noclip_backrooms_level5_samantha";

	private static final int POPULATE_INTERVAL = 20 * 8;
	private static final int MEDIC_COOLDOWN = 20 * 60;
	private static final int WORK_INTERVAL = 10;
	private static final int ORIGINALS_TRADE_COOLDOWN = 20 * 300;
	private static final double ORIGINALS_GLANCE_RANGE = 4.2;
	private static final String[][] ORIGINALS = {
			{"earhart", "Amelia Earhart"}, {"astor", "John Jacob Astor IV"}, {"smith", "Captain Edward Smith"},
			{"guggenheim", "Benjamin Guggenheim"}, {"christie", "Agatha Christie"}, {"bierce", "Ambrose Bierce"},
			{"fawcett", "Percy Fawcett"}, {"arnold", "Dorothy Arnold"},
	};
	/** Chair offsets (dx, dz) from cell (5, 5)'s (lx=3, lz=3) 2x2 table origin, plus facing yaw in degrees. */
	private static final int[][] ORIGINALS_SEATS = {
			{0, -1, 0}, {1, -1, 0}, {2, 1, 90}, {-1, 1, -90},
			{1, 2, 180}, {0, 2, 180}, {2, 0, 90}, {-1, 0, -90},
	};
	private static final Map<UUID, Integer> ORIGINALS_NEXT = new HashMap<>();
	private static final Map<UUID, Integer> MEDIC_NEXT = new HashMap<>();

	private Level5Factions() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			MEDIC_NEXT.clear();
			ORIGINALS_NEXT.clear();
		});
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world instanceof ServerLevel sl && Level5.is(sl) && player instanceof ServerPlayer sp
					&& !sp.isSpectator() && entity.entityTags().contains(ORIGINALS_TAG)) {
				disturbOriginals(sl, sp, entity);
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
		ServerTickEvents.END_SERVER_TICK.register(Level5Factions::tick);

		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) {
				return InteractionResult.PASS;
			}
			if (!(world instanceof ServerLevel sl) || !Level5.is(sl)) return InteractionResult.PASS;
			int now = sl.getServer().getTickCount();
			long seed = Level5ChunkGenerator.planSeed(sl.getChunkSource().randomState());

			if (!(entity instanceof Person person)) return InteractionResult.PASS;

			if (person.entityTags().contains(MEG_SCOUT_TAG)) {
				int[] exit = Level5PoiEvents.nearestExit(seed, sp.getBlockX(), sp.getBlockZ());
				int dx = exit[0] - sp.getBlockX(), dz = exit[1] - sp.getBlockZ();
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.meg_guide",
						Level5PoiEvents.compass(dx, dz), (int) Math.round(Math.hypot(dx, dz))));
				return InteractionResult.SUCCESS;
			}
			if (person.entityTags().contains(MEG_MEDIC_TAG)) {
				if (now < MEDIC_NEXT.getOrDefault(sp.getUUID(), 0)) {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.meg_wait"));
					return InteractionResult.SUCCESS;
				}
				MEDIC_NEXT.put(sp.getUUID(), now + MEDIC_COOLDOWN);
				sp.setHealth(sp.getMaxHealth());
				sp.getFoodData().eat(8, 0.8F);
				sp.removeAllEffects();
				PlayerRpg.restoreSanity(sp, 25.0F);
				sl.playSound(null, sp.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.1F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.meg_heal"));
				return InteractionResult.SUCCESS;
			}
			if (person.entityTags().contains(HOTEL_HOME_TAG)) {
				if (!Level5PoiEvents.isHotelHomeMember(sl, sp.getUUID())) {
					Level5PoiEvents.registerHotelHomeMember(sl, sp.getUUID());
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.hotel_home_signed"));
					return InteractionResult.SUCCESS;
				}
				ItemStack held = sp.getMainHandItem();
				if (held.is(Economy.LOST_COIN)) {
					if (!sp.isCreative()) held.shrink(1);
					ItemStack supply = sl.getRandom().nextBoolean()
							? new ItemStack(Level5Items.HOTEL_ROOM_KEY)
							: new ItemStack(Items.COOKED_BEEF, 2);
					Level5PoiEvents.giveOrDrop(sp, supply);
					sl.playSound(null, person.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.8F, 1.2F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.hotel_home_bought"));
				} else if (Level5PoiEvents.takeRest(sp)) {
					sp.setHealth(Math.min(sp.getMaxHealth(), sp.getHealth() + 6.0F));
					PlayerRpg.restoreSanity(sp, 10.0F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.hotel_home_rest"));
				}
				return InteractionResult.SUCCESS;
			}
			if (person.entityTags().contains(ARCHIVIST_TAG)) {
				ItemStack held = sp.getMainHandItem();
				if (held.is(BackroomsItems.DAMP_PAPER_SCRAP) || held.is(Items.PAPER) || held.is(Level5Items.HOTEL_BRASS_TOKEN)) {
					if (!sp.isCreative()) held.shrink(1);
					int[] exit = Level5PoiEvents.nearestExit(seed, sp.getBlockX(), sp.getBlockZ());
					int dx = exit[0] - sp.getBlockX(), dz = exit[1] - sp.getBlockZ();
					PlayerRpg.grantXp(sp, 20);
					sl.playSound(null, person.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 0.8F, 1.0F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.archivist_traded",
							Level5PoiEvents.compass(dx, dz), (int) Math.round(Math.hypot(dx, dz))));
				} else {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.archivist_hint"));
				}
				return InteractionResult.SUCCESS;
			}
			if (person.entityTags().contains(ORIGINALS_TAG)) {
				return interactOriginals(sl, sp, person);
			}
			return InteractionResult.PASS;
		});
	}

	static InteractionResult interactOriginalsForTest(ServerLevel sl, ServerPlayer sp, Person person) {
		return interactOriginals(sl, sp, person);
	}

	private static InteractionResult interactOriginals(ServerLevel sl, ServerPlayer sp, Person person) {
		ItemStack held = sp.getMainHandItem();
		int now = sl.getServer().getTickCount();
		if (now < ORIGINALS_NEXT.getOrDefault(sp.getUUID(), 0)) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.originals_aloof"));
			return InteractionResult.SUCCESS;
		}
		if (held.is(Level5Items.HOTEL_SILVERWARE)
				|| held.is(Level5Items.BEVERLY_MAHJONG_TILE)
				|| held.is(Level5Items.HOTEL_BRASS_TOKEN)
				|| held.is(Level5Blocks.HOTEL_PORTRAIT.asItem())) {
			if (!sp.isCreative()) held.shrink(1);
			ORIGINALS_NEXT.put(sp.getUUID(), now + ORIGINALS_TRADE_COOLDOWN);
			ItemStack reward = switch (sl.getRandom().nextInt(3)) {
				case 0 -> new ItemStack(Level5Items.HOTEL_MASTER_KEY);
				case 1 -> new ItemStack(Economy.LOST_COIN, 3);
				default -> new ItemStack(Level1Items.ALMOND_WATER, 2);
			};
			Level5PoiEvents.giveOrDrop(sp, reward);
			sl.playSound(null, person.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.85F, 1.1F);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.originals_traded"));
		} else {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.faction.originals_aloof"));
		}
		return InteractionResult.SUCCESS;
	}

	/** Struck at, the whole table gets up and leaves, and does not come back on this trip. */
	static void disturbOriginals(ServerLevel level, ServerPlayer player, Entity struck) {
		Level5PoiEvents.claimOnce(level, originalsMarker(struck.getBlockX(), struck.getBlockZ()));
		for (Person person : level.getEntitiesOfClass(Person.class, struck.getBoundingBox().inflate(24),
				p -> p.entityTags().contains(ORIGINALS_TAG))) {
			level.sendParticles(ParticleTypes.SMOKE, person.getX(), person.getY() + 1.0, person.getZ(), 10, 0.2, 0.5, 0.2, 0.01);
			person.discard();
		}
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.level5.faction.originals_leave"));
	}

	/** y -3 is a saved-state marker no block uses. */
	private static BlockPos originalsMarker(int x, int z) {
		return new BlockPos(Math.floorDiv(x, Level5Plan.SIZE), -3, Math.floorDiv(z, Level5Plan.SIZE));
	}

	private static int originalSeatIndex(Person person) {
		String look = BuiltInRegistries.ENTITY_TYPE.getKey(person.getType()).getPath();
		for (int i = 0; i < ORIGINALS.length; i++) {
			if (ORIGINALS[i][0].equals(look)) return i;
		}
		return -1;
	}

	/** Each Original stays seated on their chair playing cards, only glancing sideways when a player walks up. */
	private static void tickOriginals(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) continue;
			for (Person person : level.getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(28),
					p -> p.entityTags().contains(ORIGINALS_TAG))) {
				int idx = originalSeatIndex(person);
				if (idx < 0) continue;
				int base = 5 * Level5Plan.CELL + 3;
				int cx = Math.floorDiv(person.getBlockX(), Level5Plan.SIZE) * Level5Plan.SIZE + base;
				int cz = Math.floorDiv(person.getBlockZ(), Level5Plan.SIZE) * Level5Plan.SIZE + base;
				double sx = cx + ORIGINALS_SEATS[idx][0] + 0.5;
				double sy = Level5ChunkGenerator.FLOOR_Y + 1.0;
				double sz = cz + ORIGINALS_SEATS[idx][1] + 0.5;
				float seatYaw = ORIGINALS_SEATS[idx][2];
				if (person.distanceToSqr(sx, sy, sz) > 0.01) {
					person.snapTo(sx, sy, sz, seatYaw, 0);
				}
				if (person.activity() != Activity.CARDS) {
					person.startActivity(Activity.CARDS);
				}
				ServerPlayer visitor = null;
				double bestDistSqr = ORIGINALS_GLANCE_RANGE * ORIGINALS_GLANCE_RANGE;
				for (ServerPlayer other : level.players()) {
					if (other.isSpectator()) continue;
					double d2 = other.distanceToSqr(person);
					if (d2 <= bestDistSqr) {
						bestDistSqr = d2;
						visitor = other;
					}
				}
				float targetHeadYaw = seatYaw;
				float targetPitch = 0.0F;
				if (visitor != null) {
					float toVisitorYaw = (float) Math.toDegrees(Math.atan2(person.getX() - visitor.getX(), visitor.getZ() - person.getZ()));
					float deltaYaw = Mth.wrapDegrees(toVisitorYaw - seatYaw);
					if (Math.abs(deltaYaw) <= 105.0F) {
						targetHeadYaw = seatYaw + Mth.clamp(deltaYaw * 0.65F, -55.0F, 55.0F);
						double dy = visitor.getEyeY() - (person.getY() + 1.35);
						double flat = Math.hypot(visitor.getX() - person.getX(), visitor.getZ() - person.getZ());
						targetPitch = Mth.clamp((float) -Math.toDegrees(Math.atan2(dy, Math.max(0.5, flat))) * 0.6F, -28.0F, 18.0F);
					}
				}
				float nextHeadYaw = Mth.rotLerp(0.22F, person.lookYaw(), targetHeadYaw);
				person.setSeatedOrientation(seatYaw, nextHeadYaw);
				person.setXRot(Mth.lerp(0.22F, person.getXRot(), targetPitch));
			}
		}
	}

	public static String[] samanthaClearHint(ServerLevel sl, BlockPos pos) {
		long seed = Level5ChunkGenerator.planSeed(sl.getChunkSource().randomState());
		int[] exit = Level5PoiEvents.nearestExit(seed, pos.getX(), pos.getZ());
		int dx = exit[0] - pos.getX(), dz = exit[1] - pos.getZ();
		return new String[] {
				Level5PoiEvents.compass(dx, dz),
				Integer.toString((int) Math.round(Math.hypot(dx, dz)))
		};
	}

	private static void tick(MinecraftServer server) {
		for (ServerLevel level : Level5.activeLevels(server)) tickOriginals(level);
		if (server.getTickCount() % WORK_INTERVAL == 0) {
			for (ServerLevel level : Level5.activeLevels(server)) tickWork(level);
		}
		if (server.getTickCount() % POPULATE_INTERVAL != 0) return;
		for (ServerLevel level : Level5.activeLevels(server)) {
			long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
			for (ServerPlayer sp : level.players()) {
				if (!sp.isSpectator()) populateNear(level, seed, sp);
			}
		}
	}

	/**
	 * The outpost staff work at their post and break off when someone walks up. Re-applied on a loop because
	 * an activity is not saved with the entity.
	 */
	private static void tickWork(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) continue;
			for (Person person : level.getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(28))) {
				Activity job = jobOf(person);
				if (job == Activity.NONE) continue;
				boolean visited = level.players().stream()
						.anyMatch(p -> !p.isSpectator() && p.distanceToSqr(person) <= 5.5 * 5.5);
				if (visited) person.stopActivity();
				else if (person.activity() != job) person.startActivity(job);
			}
		}
	}

	private static Activity jobOf(Person person) {
		if (person.entityTags().contains(MEG_SCOUT_TAG) || person.entityTags().contains(MEG_MEDIC_TAG)) return Activity.READ;
		// The only supplier on Level 5 is the Housekeeping quartermaster.
		return ShopRole.of(person) == ShopRole.SUPPLIER ? Activity.COUNT : Activity.NONE;
	}

	static int populateNear(ServerLevel level, long seed, ServerPlayer player) {
		int rx0 = Math.floorDiv(player.getBlockX(), Level5Plan.SIZE);
		int rz0 = Math.floorDiv(player.getBlockZ(), Level5Plan.SIZE);
		int spawned = 0;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				int rx = rx0 + dx, rz = rz0 + dz;
				Level5PoiPlan poiPlan = Level5PoiPlan.of(seed, rx, rz);
				for (PlacedPoi poi : poiPlan.pois) {
					if (!hasNpcGroup(poi.kind())) continue;
					int cx = rx * Level5Plan.SIZE + poi.cellI() * Level5Plan.CELL + 3;
					int cz = rz * Level5Plan.SIZE + poi.cellJ() * Level5Plan.CELL + 3;
					if (player.distanceToSqr(cx + 0.5, Level5ChunkGenerator.FLOOR_Y + 1, cz + 0.5) > 48 * 48) continue;
					BlockPos center = new BlockPos(cx, Level5ChunkGenerator.FLOOR_Y + 1, cz);
					// Saved people load after their blocks: spawning before that doubles the group.
					if (!level.isLoaded(center) || !level.areEntitiesLoaded(ChunkPos.pack(center))) continue;
					AABB box = new AABB(cx - 8.5, Level5ChunkGenerator.FLOOR_Y, cz - 8.5,
							cx + 9.5, Level5ChunkGenerator.FLOOR_Y + 6, cz + 9.5);
					if (alreadyPopulated(level, poi.kind(), box)) continue;
					if (poi.kind() == PoiKind.ORIGINALS_TABLE && Level5PoiEvents.isClaimed(level, originalsMarker(cx, cz))) continue;

					spawned += spawnForPoi(level, seed, poi.kind(), cx, cz);
				}
			}
		}
		return spawned;
	}

	private static boolean hasNpcGroup(PoiKind kind) {
		return switch (kind) {
			case MEG_HOUSEKEEPING, HOTEL_HOME, LOST_HALLWAYS_STUDY, ORIGINALS_TABLE, SAMANTHA_NOOK -> true;
			default -> false;
		};
	}

	private static boolean alreadyPopulated(ServerLevel level, PoiKind kind, AABB box) {
		if (kind == PoiKind.SAMANTHA_NOOK) {
			return !level.getEntitiesOfClass(Samantha.class, box, c -> c.entityTags().contains(SAMANTHA_TAG)).isEmpty();
		}
		String requiredTag = switch (kind) {
			case MEG_HOUSEKEEPING -> MEG_SCOUT_TAG;
			case HOTEL_HOME -> HOTEL_HOME_TAG;
			case LOST_HALLWAYS_STUDY -> ARCHIVIST_TAG;
			case ORIGINALS_TABLE -> ORIGINALS_TAG;
			default -> "";
		};
		return !level.getEntitiesOfClass(Person.class, box, p -> p.entityTags().contains(requiredTag)).isEmpty();
	}

	private static int spawnForPoi(ServerLevel level, long seed, PoiKind kind, int cx, int cz) {
		return switch (kind) {
			case MEG_HOUSEKEEPING -> {
				int count = 0;
				count += spawnPerson(level, seed, cx + 1, cz - 1, "meg_patrol", "M.E.G. Housekeeping Officer", MEG_SCOUT_TAG, cx, cz);
				count += spawnPerson(level, seed, cx - 1, cz + 1, "medic", "M.E.G. Field Medic", MEG_MEDIC_TAG, cx, cz);
				count += spawnPerson(level, seed, cx - 1, cz - 1, "meg_patrol", "M.E.G. Quartermaster", ShopRole.SUPPLIER.tag(), cx, cz);
				yield count;
			}
			case HOTEL_HOME -> spawnPerson(level, seed, cx, cz, "bellhop", "Hotel Home Receptionist", HOTEL_HOME_TAG);
			case LOST_HALLWAYS_STUDY -> spawnPerson(level, seed, cx, cz, "archivist", "Lost Hallways Archivist", ARCHIVIST_TAG);
			case ORIGINALS_TABLE -> {
				int count = 0;
				for (int i = 0; i < ORIGINALS.length; i++) {
					BlockPos seat = new BlockPos(cx + ORIGINALS_SEATS[i][0], Level5ChunkGenerator.FLOOR_Y + 1, cz + ORIGINALS_SEATS[i][1]);
					count += spawnSeatedOriginal(level, seat, ORIGINALS_SEATS[i][2], ORIGINALS[i][0], ORIGINALS[i][1]);
				}
				yield count;
			}
			case SAMANTHA_NOOK -> {
				long nookKey = BlockPos.asLong(cx, Level5ChunkGenerator.FLOOR_Y, cz);
				if (Samantha.hasVanishedAt(level, nookKey)) yield 0;
				BlockPos spot = freeSpotNear(level, seed, cx, cz);
				if (spot == null) yield 0;
				Samantha samantha = Monsters.SAMANTHA.create(level, EntitySpawnReason.NATURAL);
				if (samantha == null) yield 0;
				samantha.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0, 0);
				samantha.setPersistenceRequired();
				samantha.setCustomName(Component.literal("Samantha"));
				samantha.setCustomNameVisible(true);
				samantha.setNookKey(nookKey);
				level.addFreshEntity(samantha);
				samantha.addTag(SAMANTHA_TAG);
				yield 1;
			}
			default -> 0;
		};
	}

	/** As below, turned toward (faceX, faceZ). */
	private static int spawnPerson(ServerLevel level, long seed, int prefX, int prefZ, String look, String name, String tag,
			int faceX, int faceZ) {
		BlockPos spot = freeSpotNear(level, seed, prefX, prefZ);
		if (spot == null) return 0;
		float yaw = (float) Math.toDegrees(Math.atan2(spot.getX() - faceX, faceZ - spot.getZ()));
		return spawnAt(level, spot, yaw, look, name, tag);
	}

	private static int spawnPerson(ServerLevel level, long seed, int prefX, int prefZ, String look, String name, String tag) {
		BlockPos spot = freeSpotNear(level, seed, prefX, prefZ);
		if (spot == null) return 0;
		return spawnAt(level, spot, level.getRandom().nextFloat() * 360, look, name, tag);
	}

	private static int spawnSeatedOriginal(ServerLevel level, BlockPos seat, float yaw, String look, String name) {
		Person person = People.type(look).create(level, EntitySpawnReason.NATURAL);
		if (person == null) return 0;
		person.snapTo(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5, yaw, 0);
		person.setSeatedOrientation(yaw, yaw);
		person.setPersistenceRequired();
		person.setNoAi(true);
		person.setInvulnerable(true);
		person.setCustomName(Component.literal(name));
		person.setCustomNameVisible(true);
		person.startActivity(Activity.CARDS);
		level.addFreshEntity(person);
		person.addTag(ORIGINALS_TAG);
		return 1;
	}

	private static int spawnAt(ServerLevel level, BlockPos spot, float yaw, String look, String name, String tag) {
		Person person = People.type(look).create(level, EntitySpawnReason.NATURAL);
		if (person == null) return 0;
		person.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0);
		person.setYHeadRot(yaw);
		person.setYBodyRot(yaw);
		person.setPersistenceRequired();
		person.setNoAi(true);
		person.setInvulnerable(true);
		person.setCustomName(Component.literal(name));
		person.setCustomNameVisible(true);
		level.addFreshEntity(person);
		person.addTag(tag);
		return 1;
	}

	private static BlockPos freeSpotNear(ServerLevel level, long seed, int prefX, int prefZ) {
		for (int r = 0; r <= 2; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					int x = prefX + dx, z = prefZ + dz;
					if (Level5Layout.tile(seed, x, z).kind() != Kind.AIR) continue;
					BlockPos pos = new BlockPos(x, Level5ChunkGenerator.FLOOR_Y + 1, z);
					if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
							&& level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
						return pos;
					}
				}
			}
		}
		return null;
	}
}
