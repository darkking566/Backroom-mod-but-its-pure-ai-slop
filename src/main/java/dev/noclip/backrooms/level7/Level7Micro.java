package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.monsters.tiny.Tiny;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * B21: Level 7's small events (doc §六) that are not a block of their own. #1 the bookcase, #3 the altar and the
 * bone fragments' slow fall under #12 are their blocks; #2's loud hatch calls the Thing over (Level7Thing.hear); #8 is
 * the shipwreck's valve (B22). Here, each with its odds a second where it can happen:
 * <ol>
 *   <li>#4 swell: rowing over deep water, the flat sea heaves the boat up and lets it down (more often with the Thing near)</li>
 *   <li>#5 a long low call from far off; the bone haze on your skin thickens</li>
 *   <li>#6 three knocks on the metal cabin's hull below the waterline</li>
 *   <li>#7 Bebop: a boat far off that no rowing brings closer, and that leads you out to the open sea</li>
 *   <li>#9 an empty little raft drifts out of the fog with a lamp's glow, a flare and a wet photograph in it</li>
 *   <li>#10 low on sanity in Tiny's water: its voice in your head, mocking, or saying the deep is safe</li>
 *   <li>#11 under a mirrored sea, your reflection up there is not making your face</li>
 *   <li>#12 bone rain: in the twilight a white shower of bone falls past you without a sound</li>
 * </ol>
 * Also the band soundscape: vanilla underwater ambience, rarer and lower the deeper you go (the Freesound CC0
 * soundscape of the plan needs a download, which waits on the user's go-ahead).
 */
public final class Level7Micro {
	public enum Event { SWELL, LOW_CALL, KNOCK, FAR_BOAT, DINGHY, TAUNT, MIRROR, BONE_RAIN }

	public static final String FAR_BOAT_TAG = "l7_far_boat", DINGHY_TAG = "l7_dinghy", DINGHY_LOOT_TAG = "l7_dinghy_loot";
	private static final String DINGHY_OWNER_PREFIX = "l7_dinghy_owner_";
	private static final String DINGHY_SLOT_PREFIX = "l7_dinghy_slot_";
	private static final Map<UUID, Long> MIRROR_COOLDOWN = ServerState.track(new HashMap<>());
	private static final long MIRROR_COOLDOWN_TICKS = 1800L;
	/** How far the far boat always is, and how long it keeps on before it is gone. */
	static final double FAR = 70;
	static final int FAR_TICKS = 2400;
	static final int TAUNTS = 4;

	private Level7Micro() {
	}

	/** Once a second for each player in Level 7: one event at most, then the far boat and the dinghy keep on. */
	static void everySecond(ServerLevel level, ServerPlayer player, Level7Layout.Band band) {
		tend(level, player);
		if (player.isCreative() || player.isSpectator()) return;
		var random = level.getRandom();
		for (Event event : Event.values()) {
			int odds = odds(level, player, band, event);
			if (odds > 0 && random.nextInt(odds) == 0) {
				fire(level, player, event);
				break;
			}
		}
		soundscape(level, player, band);
	}

	/** One in how many seconds the event comes for this player now; 0 where it cannot happen. */
	static int odds(ServerLevel level, ServerPlayer player, Level7Layout.Band band, Event event) {
		boolean water = player.isInWater(), boat = player.getVehicle() instanceof AbstractBoat;
		boolean surface = player.getY() >= Level7Layout.SEA_TOP - 1;
		long seed = Level7ChunkGenerator.planSeed(level.getChunkSource().randomState());
		return switch (event) {
			case SWELL -> boat && Level7Layout.seabedY(seed, player.getBlockX(), player.getBlockZ()) < Level7Layout.TWILIGHT_MIN_Y
					? (Level7Thing.near(level, player.position(), 64) ? 60 : 600) : 0;
			case LOW_CALL -> surface && !water && level.canSeeSky(player.blockPosition().above()) ? 1200 : 0;
			case KNOCK -> inCabin(player.blockPosition()) ? 240 : 0;
			case FAR_BOAT -> boat && (Level7Events.deposit(player) >= 60 || PlayerRpg.get(player).sanityRatio() < 0.45F)
					&& around(level, player, FAR_BOAT_TAG, 200) == null ? 900 : 0;
			case DINGHY -> (boat || water && surface) && around(level, player, DINGHY_TAG, 128) == null ? 2400 : 0;
			case TAUNT -> water && player.getY() >= Tiny.PACT_Y && !surface && PlayerRpg.get(player).sanity() < 45 ? 300 : 0;
			case MIRROR -> mirrorOdds(level, player, seed);
			case BONE_RAIN -> water && band == Level7Layout.Band.TWILIGHT ? 900 : 0;
		};
	}

	static boolean inCabin(BlockPos p) {
		return Level7Layout.isStartRegion(p.getX(), p.getZ())
				&& p.getX() >= Level7Layout.CABIN_MIN_X && p.getX() <= Level7Layout.CABIN_MAX_X
				&& p.getZ() >= Level7Layout.CABIN_MIN_Z && p.getZ() <= Level7Layout.CABIN_MAX_Z
				&& p.getY() >= Level7Layout.CABIN_FLOOR_Y && p.getY() < Level7Layout.CABIN_ROOF_Y;
	}

	/** Makes the event happen for this player now, wherever they are (the gametest forces each one). */
	public static boolean fire(ServerLevel level, ServerPlayer player, Event event) {
		var random = level.getRandom();
		switch (event) {
			case SWELL -> {
				Entity lifted = player.getVehicle() != null ? player.getVehicle() : player;
				lifted.push(0, 0.75, 0);
				lifted.hurtMarked = true;
				level.sendParticles(ParticleTypes.SPLASH, player.getX(), Level7Layout.SURFACE_Y, player.getZ(), 120, 6, 0.2, 6, 0.3);
				level.playSound(null, player.blockPosition(), Level7Sounds.OCEAN_SWELL, SoundSource.AMBIENT, 1.4F, 0.95F);
			}
			case LOW_CALL -> {
				double a = random.nextDouble() * Math.PI * 2;
				level.playSound(null, player.getX() + Math.cos(a) * 40, player.getY() - 30, player.getZ() + Math.sin(a) * 40,
						Level7Sounds.ABYSS_CALL, SoundSource.AMBIENT, 4.5F, 0.95F);
				player.setAttached(Level7Events.SKIN_DEPOSIT, Math.min(Level7SkinDeposit.MAX, Level7Events.deposit(player) + 15));
			}
			case KNOCK -> {
				BlockPos hull = new BlockPos(Level7Layout.CABIN_MIN_X - 1, Level7Layout.SEA_TOP - 1, player.getBlockZ());
				var server = level.getServer();
				for (int i = 0; i < 3; i++) {
					float pitch = 0.9F + random.nextFloat() * 0.15F;
					server.schedule(new TickTask(server.getTickCount() + 1 + i * 14, () ->
							level.playSound(null, hull, Level7Sounds.HULL_KNOCK, SoundSource.AMBIENT, 1.0F, pitch)));
				}
			}
			case FAR_BOAT -> {
				Vec3 look = player.getLookAngle();
				Vec3 dir = new Vec3(look.x, 0, look.z).lengthSqr() < 1.0E-3 ? new Vec3(-1, 0, 0) : new Vec3(look.x, 0, look.z).normalize();
				return spawnOnSea(level, Level7Rafts.INFLATABLE, player.position().add(dir.scale(FAR)), FAR_BOAT_TAG) != null;
			}
			case DINGHY -> {
				Entity raft = null;
				for (int i = 0; i < 8 && raft == null; i++) { // open sea somewhere round you
					double a = random.nextDouble() * Math.PI * 2;
					raft = spawnOnSea(level, Level7Rafts.WOODEN, player.position().add(Math.cos(a) * 28, 0, Math.sin(a) * 28), DINGHY_TAG);
				}
				if (raft == null) return false;
				ItemStack photo = new ItemStack(Level7Items.WET_PHOTO);
				ItemStack[] loot = {new ItemStack(BackroomsItems.PHOSPHOR_FLARE), photo};
				for (int idx = 0; idx < loot.length; idx++) {
					double ox = idx == 0 ? -0.28 : 0.28;
					ItemEntity item = new ItemEntity(level, raft.getX() + ox, raft.getY() + 0.42, raft.getZ(), loot[idx], 0, 0, 0);
					item.setNoGravity(true);
					item.addTag(DINGHY_LOOT_TAG);
					item.addTag(DINGHY_OWNER_PREFIX + raft.getStringUUID());
					item.addTag(DINGHY_SLOT_PREFIX + idx);
					level.addFreshEntity(item);
				}
			}
			case TAUNT -> whisper(player, "message.noclip_backrooms.l7_tiny.taunt." + random.nextInt(TAUNTS));
			case MIRROR -> {
				for (var old : level.getEntitiesOfClass(Level7MirrorReflection.class, player.getBoundingBox().inflate(128),
						r -> player.getUUID().equals(r.ownerUuid()))) {
					old.discard();
				}
				Level7MirrorReflection.spawnFor(level, player);
				MIRROR_COOLDOWN.put(player.getUUID(), (long) level.getServer().getTickCount());
				whisper(player, "message.noclip_backrooms.l7_mirror");
			}
			case BONE_RAIN -> {
				level.sendParticles(player, ParticleTypes.WHITE_ASH, true, false, player.getX(), player.getY() + 6, player.getZ(), 400, 4, 3, 4, 0.02);
				level.sendParticles(player, ParticleTypes.SNOWFLAKE, true, false, player.getX(), player.getY() + 4, player.getZ(), 120, 3, 3, 3, 0.01);
				PlayerRpg.drainSanity(player, 3.0F);
			}
		}
		return true;
	}

	private static void whisper(ServerPlayer player, String key) {
		player.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}

	private static int mirrorOdds(ServerLevel level, ServerPlayer player, long seed) {
		if (player.getY() < Level7Layout.SURFACE_Y - 2 || player.getXRot() > -28.0F) return 0;
		Long last = MIRROR_COOLDOWN.get(player.getUUID());
		// the server's clock, not the level's: each new Level 7 starts its own game time at 0
		long now = level.getServer().getTickCount();
		if (last != null && now >= last && now - last < MIRROR_COOLDOWN_TICKS) return 0;
		boolean alreadyActive = !level.getEntitiesOfClass(Level7MirrorReflection.class,
				player.getBoundingBox().inflate(100), r -> player.getUUID().equals(r.ownerUuid())).isEmpty();
		if (alreadyActive) return 0;
		int rx = Level7Layout.regionCoord(player.getBlockX());
		int rz = Level7Layout.regionCoord(player.getBlockZ());
		var g = Level7Layout.gravityZone(seed, rx, rz);
		if (g == null) return 0;
		double cx = rx * Level7Layout.REGION_SIZE + g.wallX() + 0.5;
		double cz = rz * Level7Layout.REGION_SIZE + g.wallZ() + 0.5;
		double d = Math.hypot(player.getX() - cx, player.getZ() - cz);
		return d <= g.mirrorSpan() / 2.0 + 6.0 ? 6 : 15;
	}

	private static Entity spawnOnSea(ServerLevel level, EntityType<? extends Entity> type, Vec3 at, String tag) {
		BlockPos column = BlockPos.containing(at.x, Level7Layout.SEA_TOP, at.z);
		if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(column)) || !level.getFluidState(column).isSource() || !level.getBlockState(column.above()).isAir()) return null;
		Entity boat = type.create(level, EntitySpawnReason.EVENT);
		if (boat == null) return null;
		boat.snapTo(at.x, Level7Layout.SURFACE_Y - 0.45, at.z, level.getRandom().nextFloat() * 360, 0);
		level.addFreshEntity(boat);
		boat.addTag(tag);
		return boat;
	}

	static Entity around(ServerLevel level, ServerPlayer player, String tag, double range) {
		var found = level.getEntities((Entity) null, player.getBoundingBox().inflate(range), e -> e.entityTags().contains(tag));
		return found.isEmpty() ? null : found.getFirst();
	}

	/** The far boat stays as far off as ever (and goes once you give up); the dinghy drifts in, its lamp glowing. */
	static void tend(ServerLevel level, ServerPlayer player) {
		Entity far = around(level, player, FAR_BOAT_TAG, 200);
		if (far != null) {
			if (!(player.getVehicle() instanceof AbstractBoat) || far.tickCount > FAR_TICKS) {
				far.discard();
			} else {
				Vec3 dir = far.position().subtract(player.position()).multiply(1, 0, 1);
				if (dir.length() < FAR) {
					Vec3 to = player.position().add(dir.normalize().scale(FAR));
					far.snapTo(to.x - 0.4, far.getY(), to.z, far.getYRot(), 0); // and always a little further west
				}
			}
		}
		Entity dinghy = around(level, player, DINGHY_TAG, 128);
		if (dinghy != null && dinghy.getPassengers().isEmpty()) {
			Vec3 toward = player.position().subtract(dinghy.position()).multiply(1, 0, 1);
			if (toward.length() > 6) dinghy.setDeltaMovement(toward.normalize().scale(0.04));
			level.sendParticles(ParticleTypes.SMALL_FLAME, dinghy.getX(), dinghy.getY() + 0.8, dinghy.getZ(), 2, 0.05, 0.05, 0.05, 0.0);
		}
	}

	/** Keeps Event #9 dinghy drops seated on the drifting raft deck instead of hovering behind over empty water. */
	static void everyTick(ServerLevel level, ServerPlayer player) {
		if (player.getY() < Level7Layout.SEA_TOP - 3) return;
		var items = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(64),
				e -> e.entityTags().contains(DINGHY_LOOT_TAG));
		if (items.isEmpty()) return;
		for (ItemEntity item : items) {
			Entity raft = findDinghyOwner(level, item);
			if (raft != null && raft.isAlive() && raft.getPassengers().isEmpty()) {
				int slot = dinghySlot(item);
				double ox = slot == 0 ? -0.28 : 0.28;
				item.setNoGravity(true);
				item.setPos(raft.getX() + ox, raft.getY() + 0.42, raft.getZ());
				item.setDeltaMovement(raft.getDeltaMovement());
				item.hurtMarked = true;
			} else {
				item.setNoGravity(false);
				item.removeTag(DINGHY_LOOT_TAG);
			}
		}
	}

	private static Entity findDinghyOwner(ServerLevel level, ItemEntity item) {
		for (String tag : item.entityTags()) {
			if (!tag.startsWith(DINGHY_OWNER_PREFIX)) continue;
			try {
				return level.getEntity(java.util.UUID.fromString(tag.substring(DINGHY_OWNER_PREFIX.length())));
			} catch (IllegalArgumentException ignored) {
				return null;
			}
		}
		return null;
	}

	private static int dinghySlot(ItemEntity item) {
		for (String tag : item.entityTags()) {
			if (tag.startsWith(DINGHY_SLOT_PREFIX)) {
				try {
					return Integer.parseInt(tag.substring(DINGHY_SLOT_PREFIX.length()));
				} catch (NumberFormatException ignored) {
					return 0;
				}
			}
		}
		return 0;
	}

	/** The deep's sound: procedural hydrophone ambience, sparser and pitch-dropped in deeper bands. */
	static void soundscape(ServerLevel level, ServerPlayer player, Level7Layout.Band band) {
		if (!player.isInWater() || level.getRandom().nextInt(12) != 0) return;
		float pitch = switch (band) {
			case DAYLIGHT -> 1.05F;
			case TWILIGHT -> 0.85F;
			case MIDNIGHT -> 0.68F;
			case ABYSS -> 0.55F;
			default -> -1.0F;
		};
		if (pitch < 0.0F) return;
		level.playSound(null, player.blockPosition(), Level7Sounds.DEEP_AMBIENT, SoundSource.AMBIENT, 0.65F, pitch);
	}
}
