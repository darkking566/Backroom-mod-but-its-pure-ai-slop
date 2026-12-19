package dev.noclip.backrooms.level13;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.economy.Economy;
import dev.noclip.backrooms.core.org.Orgs;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.level13.Level13Plan.Band;
import dev.noclip.backrooms.level13.Level13Plan.Damage;
import dev.noclip.backrooms.level13.Level13Plan.PublicSpace;
import dev.noclip.backrooms.level13.Level13Plan.RoomTheme;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * NPCs for Level 13 (docs/5-樓層/019b-Level13-溫水煮青蛙.md 四.4, B09):
 * <ul>
 *   <li><b>283F B.N.T.G. Outpost Staff</b>: {@code bntg_rep} (B.N.T.G. desk), {@code bntg_rehab}
 *       (interest-bearing apathy recovery & immunity loan), {@code realliance_medic} (daily juice & heal),
 *       and {@code survivor_283}.</li>
 *   <li><b>General-floor long-term residents</b>: sparse {@code resident_lethargic} and {@code resident_paranoid}
 *       who shoo visitors out on repeated pestering with a glass-shatter scare.</li>
 * </ul>
 */
public final class Level13Residents {
	static final String ROLE = "noclip_backrooms_l13_role_";
	static final String OUTPOST_TAG = "noclip_backrooms_l13_283f";

	private static final int OUTPOST_CHECK_RANGE = 64;
	private static final Map<UUID, Integer> REHAB_LOAN = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> MEDIC_DAY = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> SURVIVOR_LINE = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> PARANOID_STRIKES = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> DIALOG_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> KNOCK_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> CHATTER_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> CHATTER_IDX = ServerState.track(new HashMap<>());

	private record StaffSpot(String role, String look, double x, int y, double z, float yaw, @Nullable String orgId) {
	}

	private static final List<StaffSpot> OUTPOST_STAFF = List.of(
			new StaffSpot("bntg_rep", "trader", 29.5, Level13Outpost.Y_283 + 1, 7.5, 0.0F, "bntg"),
			new StaffSpot("bntg_rehab", "clerk", 33.5, Level13Outpost.Y_283 + 1, 7.5, 0.0F, null),
			new StaffSpot("realliance_medic", "medic", 41.5, Level13Outpost.Y_283 + 1, 7.5, 0.0F, null),
			new StaffSpot("survivor_283", "commuter", 37.5, Level13Outpost.Y_283 + 1, 9.5, 180.0F, null)
	);

	private Level13Residents() {
	}

	public static void register() {
		PlayerTicks.register(Level13Residents::tick);
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || !(world instanceof ServerLevel level)
					|| !Level13.is(level) || !(player instanceof ServerPlayer sp)
					|| !(entity instanceof Person person)) {
				return InteractionResult.PASS;
			}
			return interact(level, sp, person);
		});
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
					|| !(world instanceof ServerLevel level) || !Level13.is(level)
					|| !(player instanceof ServerPlayer sp)) {
				return InteractionResult.PASS;
			}
			return tryKnockClosedDoor(level, sp, hit.getBlockPos()) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
	}

	/** Sneak-right-clicking a closed non-exit apartment door knocks without opening it and triggers muffled replies. */
	static boolean tryKnockClosedDoor(ServerLevel level, ServerPlayer player, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(Level13Blocks.DOOR_WHITE) || state.getValue(DoorBlock.OPEN)) return false;
		long seed = Level13ChunkGenerator.planSeed(level.getChunkSource().randomState());
		if (Level13Exits.doorExitKey(seed, pos.getX(), pos.getY(), pos.getZ()) != null) return false;

		long now = level.getGameTime();
		if (now - KNOCK_CD.getOrDefault(player.getUUID(), -999L) >= 40L) {
			KNOCK_CD.put(player.getUUID(), now);
			level.playSound(null, pos, Level13Events.knockMuffledSound(), SoundSource.BLOCKS, 0.85F, 0.96F);
			int line = Math.floorMod(pos.getX() * 7 + pos.getZ() * 13 + (Level13Apathy.get(player) >= 65.0 ? 2 : 0), 4);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.knock_reply." + line)
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
		return true;
	}

	public static boolean hasRole(Person person, String role) {
		return person.entityTags().contains(ROLE + role);
	}

	public static List<Person> outpostPeople(ServerLevel level) {
		AABB box = new AABB(Level13Outpost.OUTPOST_MIN_X - 2, Level13Outpost.Y_283 - 1, Level13Outpost.OUTPOST_MIN_Z - 2,
				Level13Outpost.OUTPOST_MAX_X + 2, Level13Outpost.Y_283 + 5, Level13Outpost.OUTPOST_MAX_Z + 2);
		return level.getEntitiesOfClass(Person.class, box, p -> p.isAlive() && p.entityTags().contains(OUTPOST_TAG));
	}

	public static void ensureOutpostPopulated(ServerLevel level) {
		BlockPos mid = new BlockPos(35, Level13Outpost.Y_283 + 1, 9);
		if (!level.isPositionEntityTicking(mid)
				|| !level.isPositionEntityTicking(new BlockPos(Level13Outpost.OUTPOST_MIN_X, Level13Outpost.Y_283 + 1, 3))
				|| !level.isPositionEntityTicking(new BlockPos(Level13Outpost.OUTPOST_MAX_X, Level13Outpost.Y_283 + 1, 15))) {
			return;
		}
		List<Person> existing = outpostPeople(level);
		for (StaffSpot spot : OUTPOST_STAFF) {
			boolean present = existing.stream().anyMatch(p -> hasRole(p, spot.role()));
			if (present) continue;
			spawnStaff(level, spot);
		}
	}

	private static void spawnStaff(ServerLevel level, StaffSpot spot) {
		Person person;
		if (spot.orgId() != null) {
			person = Orgs.spawnPerson(level, spot.x(), spot.y(), spot.z(), spot.yaw(), spot.orgId());
			if (person == null) return;
		} else {
			person = People.type(spot.look()).create(level, EntitySpawnReason.EVENT);
			if (person == null) return;
			person.snapTo(spot.x(), spot.y(), spot.z(), spot.yaw(), 0.0F);
			person.setNoAi(true);
			person.setInvulnerable(true);
			person.setPersistenceRequired();
			person.setCustomName(Component.translatable("resident.noclip_backrooms.l13_" + spot.role()));
			person.setCustomNameVisible(true);
			level.addFreshEntity(person);
		}
		person.setYHeadRot(spot.yaw());
		person.setYBodyRot(spot.yaw());
		person.addTag(OUTPOST_TAG);
		person.addTag(ROLE + spot.role());
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level13.is(level)) return;
		if (player.tickCount % 20 != 0 || level.players().getFirst() != player) return;

		BlockPos outpostMid = new BlockPos(35, Level13Outpost.Y_283 + 1, 9);
		boolean nearOutpost = level.players().stream().anyMatch(p -> p.blockPosition().closerThan(outpostMid, OUTPOST_CHECK_RANGE));
		if (nearOutpost) {
			ensureOutpostPopulated(level);
			updateOutpostLivingState(level, player);
		}
		updateResidentGaze(level, player);
		if (player.tickCount % 100 == 0) {
			maybePopulateNearbyResident(level, player);
		}
	}

	private static void updateResidentGaze(ServerLevel level, ServerPlayer player) {
		AABB box = player.getBoundingBox().inflate(6.0);
		for (Person p : level.getEntitiesOfClass(Person.class, box,
				e -> hasRole(e, "resident_lethargic") || hasRole(e, "resident_paranoid"))) {
			double dx = player.getX() - p.getX();
			double dz = player.getZ() - p.getZ();
			if (dx * dx + dz * dz < 0.04) continue;
			float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
			p.setYRot(yaw);
			p.setYHeadRot(yaw);
			p.setYBodyRot(yaw);
		}
	}

	private static void updateOutpostLivingState(ServerLevel level, ServerPlayer player) {
		long now = level.getGameTime();
		for (Person p : outpostPeople(level)) {
			float baseYaw = hasRole(p, "survivor_283") ? 180.0F : 0.0F;
			if (!p.closerThan(player, 4.5)) {
				float sway = (float) (Math.sin((now + p.getId() * 19L) * 0.04) * 20.0);
				p.setYHeadRot(baseYaw + sway);
				p.setYBodyRot(baseYaw + sway * 0.4F);
			}
		}
		if (player.isSpectator() || !Level13Outpost.inHub(player.blockPosition())) return;
		UUID id = player.getUUID();
		if (now - CHATTER_CD.getOrDefault(id, -9999L) >= 400L) {
			CHATTER_CD.put(id, now);
			int idx = CHATTER_IDX.getOrDefault(id, 0) % 4;
			CHATTER_IDX.put(id, (idx + 1) % 4);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.outpost_chatter." + idx)
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
	}

	private static void maybePopulateNearbyResident(ServerLevel level, ServerPlayer player) {
		BlockPos at = player.blockPosition();
		if (Level13Outpost.inHub(at)) return;
		Band band = Level13Plan.bandAt(at.getX());
		int story = Level13Plan.storyFromY(at.getY());
		if (band == Band.HIGH && story == Level13Plan.storyForFloor(Band.HIGH, 283)) return;

		int cellX = Level13Plan.cellOf(at.getX());
		int cellZ = Level13Plan.cellOf(at.getZ());
		long seed = Level13ChunkGenerator.planSeed(level.getChunkSource().randomState());
		if (Level13Plan.cellDamage(seed, cellX, cellZ, story) == Damage.DESTROYED) return;
		if (Level13Plan.publicSpace(seed, cellX, cellZ, story, false) != PublicSpace.NONE) return;
		if (Level13Plan.roomTheme(seed, cellX, cellZ, story, false) != RoomTheme.RESIDENT) return;
		// Keep showcase scene cells free of random residents
		int lcx = Level13Plan.localCellX(band, at.getX());
		if (Math.abs(lcx) <= 1 && Math.abs(cellZ) <= 1) return;

		int base = Level13Plan.floorY(story) + 1;
		BlockPos spawnPos = new BlockPos(cellX * Level13Plan.CELL + 5, base, cellZ * Level13Plan.CELL + 10);
		if (!level.getBlockState(spawnPos).isAir()) {
			spawnPos = new BlockPos(cellX * Level13Plan.CELL + 6, base, cellZ * Level13Plan.CELL + 12);
		}
		if (!level.isPositionEntityTicking(spawnPos) || !level.getBlockState(spawnPos).isAir()
				|| level.getBlockState(spawnPos.below()).isAir()) {
			return;
		}
		AABB nearBox = new AABB(spawnPos).inflate(28.0);
		if (!level.getEntitiesOfClass(Person.class, nearBox).isEmpty()) return;

		boolean paranoid = (Math.abs(cellX * 7 + cellZ * 13 + story) % 2) == 0;
		String look = People.CIVILIANS.get(Math.floorMod(cellX * 3 + cellZ * 5 + story, People.CIVILIANS.size()));
		Person resident = People.type(look).create(level, EntitySpawnReason.EVENT);
		if (resident == null) return;
		float startYaw = (float) (Math.floorMod(cellX * 5 + cellZ * 7 + story, 4) * 90 - 135);
		resident.snapTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, startYaw, 0.0F);
		resident.setYHeadRot(startYaw);
		resident.setYBodyRot(startYaw);
		resident.setNoAi(true);
		resident.setInvulnerable(true);
		resident.setPersistenceRequired();
		String role = paranoid ? "resident_paranoid" : "resident_lethargic";
		resident.setCustomName(Component.translatable("resident.noclip_backrooms.l13_" + role));
		resident.setCustomNameVisible(true);
		resident.addTag(ROLE + role);
		level.addFreshEntity(resident);
	}

	static InteractionResult interact(ServerLevel level, ServerPlayer player, Person person) {
		// Orgs handles bntg_rep automatically via Orgs.TAG
		if (hasRole(person, "bntg_rep")) return InteractionResult.PASS;

		Set<String> tags = person.entityTags();
		if (tags.stream().noneMatch(t -> t.startsWith(ROLE))) return InteractionResult.PASS;

		long now = level.getGameTime();
		if (now - DIALOG_CD.getOrDefault(player.getUUID(), -999L) < 10L) {
			return InteractionResult.SUCCESS;
		}
		DIALOG_CD.put(player.getUUID(), now);

		if (hasRole(person, "bntg_rehab")) {
			handleRehab(level, player);
			return InteractionResult.SUCCESS;
		}
		if (hasRole(person, "realliance_medic")) {
			handleMedic(level, player);
			return InteractionResult.SUCCESS;
		}
		if (hasRole(person, "survivor_283")) {
			int idx = SURVIVOR_LINE.getOrDefault(player.getUUID(), 0) % 3;
			SURVIVOR_LINE.put(player.getUUID(), (idx + 1) % 3);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.survivor." + idx)
					.withStyle(ChatFormatting.AQUA));
			return InteractionResult.SUCCESS;
		}
		if (hasRole(person, "resident_lethargic")) {
			double apathy = Level13Apathy.get(player);
			int idx = (int) (Math.abs(now) % 2);
			if (apathy < 30.0) {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.resident_low." + idx)
						.withStyle(ChatFormatting.GRAY));
			} else if (apathy >= 65.0) {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.resident_high." + idx)
						.withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
			} else {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.resident_lethargic." + idx)
						.withStyle(ChatFormatting.GRAY));
			}
			return InteractionResult.SUCCESS;
		}
		if (hasRole(person, "resident_paranoid")) {
			double apathy = Level13Apathy.get(player);
			int strikes = PARANOID_STRIKES.getOrDefault(player.getUUID(), 0) + 1;
			PARANOID_STRIKES.put(player.getUUID(), strikes);
			if (strikes >= 3) {
				PARANOID_STRIKES.put(player.getUUID(), 0);
				level.playSound(null, person.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 0.9F, 1.0F);
				if (!player.isCreative() && !player.isSpectator()) {
					PlayerRpg.drainSanity(player, 5.0F);
				}
				var away = player.position().subtract(person.position()).normalize();
				player.push(away.x * 0.6, 0.25, away.z * 0.6);
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.resident_paranoid.snap")
						.withStyle(ChatFormatting.RED));
			} else if (apathy >= 65.0) {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.resident_high." + (strikes & 1))
						.withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
			} else if (apathy < 30.0) {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.resident_low.1")
						.withStyle(ChatFormatting.YELLOW));
			} else {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.resident_paranoid.warn")
						.withStyle(ChatFormatting.YELLOW));
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	/** B.N.T.G. interest-bearing recovery service (can grant emergency loan or settle with Lost Coins). */
	public static void handleRehab(ServerLevel level, ServerPlayer player) {
		int owed = REHAB_LOAN.getOrDefault(player.getUUID(), 0);
		if (owed > 0) {
			if (Economy.takeCoins(player.getInventory(), owed)) {
				REHAB_LOAN.remove(player.getUUID());
				Level13Apathy.set(player, 0.0);
				Level13Apathy.grantImmunity(player, 6000);
				PlayerRpg.restoreSanity(player, 25.0F);
				level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.1F);
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.rehab.repaid", owed)
						.withStyle(ChatFormatting.GREEN));
			} else {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.rehab.owed",
						owed, Economy.coins(player.getInventory())).withStyle(ChatFormatting.GOLD));
			}
			return;
		}
		if (Economy.takeCoins(player.getInventory(), 2)) {
			Level13Apathy.set(player, 0.0);
			Level13Apathy.grantImmunity(player, 6000);
			PlayerRpg.restoreSanity(player, 25.0F);
			level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.2F);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.rehab.paid")
					.withStyle(ChatFormatting.GREEN));
		} else {
			REHAB_LOAN.put(player.getUUID(), 3);
			Level13Apathy.set(player, 15.0);
			Level13Apathy.grantImmunity(player, 3600);
			PlayerRpg.restoreSanity(player, 10.0F);
			level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_TRADE, SoundSource.NEUTRAL, 0.8F, 1.0F);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.rehab.loan")
					.withStyle(ChatFormatting.YELLOW));
		}
	}

	private static void handleMedic(ServerLevel level, ServerPlayer player) {
		long day = level.getGameTime() / 24000L;
		if (MEDIC_DAY.getOrDefault(player.getUUID(), -1L) == day) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.medic.again")
					.withStyle(ChatFormatting.GRAY));
			return;
		}
		MEDIC_DAY.put(player.getUUID(), day);
		player.heal(6.0F);
		ItemStack juice = new ItemStack(Level13Items.MINI_ORANGE_JUICE, 1);
		if (!player.getInventory().add(juice)) player.drop(juice, false);
		level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.6F, 1.3F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.medic.help")
				.withStyle(ChatFormatting.GREEN));
	}
}
