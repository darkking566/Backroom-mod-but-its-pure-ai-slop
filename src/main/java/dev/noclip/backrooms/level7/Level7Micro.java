package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.monsters.tiny.Tiny;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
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

	public static final String FAR_BOAT_TAG = "l7_far_boat", DINGHY_TAG = "l7_dinghy";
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
			case MIRROR -> player.getXRot() < -45 && Level7Layout.gravityZone(seed, Level7Layout.regionCoord(player.getBlockX()),
					Level7Layout.regionCoord(player.getBlockZ())) != null ? 60 : 0;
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
				level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.AMBIENT, 1.4F, 0.4F);
			}
			case LOW_CALL -> {
				double a = random.nextDouble() * Math.PI * 2;
				level.playSound(null, player.getX() + Math.cos(a) * 40, player.getY() - 30, player.getZ() + Math.sin(a) * 40,
						SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundSource.AMBIENT, 6.0F, 0.3F);
				player.setAttached(Level7Events.SKIN_DEPOSIT, Math.min(Level7SkinDeposit.MAX, Level7Events.deposit(player) + 15));
			}
			case KNOCK -> {
				BlockPos hull = new BlockPos(Level7Layout.CABIN_MIN_X - 1, Level7Layout.SEA_TOP - 1, player.getBlockZ());
				var server = level.getServer();
				for (int i = 0; i < 3; i++) {
					server.schedule(new TickTask(server.getTickCount() + 1 + i * 14, () ->
							level.playSound(null, hull, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.AMBIENT, 0.9F, 0.55F)));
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
				ItemStack photo = new ItemStack(Items.PAPER);
				photo.set(DataComponents.CUSTOM_NAME, Component.translatable("item.noclip_backrooms.l7_wet_photo"));
				for (ItemStack stack : new ItemStack[] {new ItemStack(BackroomsItems.PHOSPHOR_FLARE), photo}) {
					ItemEntity item = new ItemEntity(level, raft.getX(), raft.getY() + 0.6, raft.getZ(), stack, 0, 0, 0);
					item.setNoGravity(true);
					level.addFreshEntity(item);
				}
			}
			case TAUNT -> whisper(player, "message.noclip_backrooms.l7_tiny.taunt." + random.nextInt(TAUNTS));
			case MIRROR -> {
				whisper(player, "message.noclip_backrooms.l7_mirror");
				PlayerRpg.drainSanity(player, 2.0F);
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

	/** The deep's sound: ordinary underwater ambience, rarer and lower down the bands. */
	static void soundscape(ServerLevel level, ServerPlayer player, Level7Layout.Band band) {
		if (!player.isInWater() || level.getRandom().nextInt(12) != 0) return;
		SoundEvent sound;
		float pitch;
		switch (band) {
			case DAYLIGHT -> { sound = SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS; pitch = 1.0F; }
			case TWILIGHT -> { sound = SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_RARE; pitch = 0.8F; }
			case MIDNIGHT -> { sound = SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_ULTRA_RARE; pitch = 0.6F; }
			case ABYSS -> { sound = SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_ULTRA_RARE; pitch = 0.45F; }
			default -> { return; }
		}
		level.playSound(null, player.blockPosition(), sound, SoundSource.AMBIENT, 0.7F, pitch);
	}
}
