package dev.noclip.backrooms.level7;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * Level 7's per-player server tick. Everything lives on the player as attachments (no static state, so switching
 * worlds leaves nothing behind), and is cleared the moment a player is anywhere but Level 7.
 * <ul>
 *   <li>B05 skin deposit: the bone fog settles on bare skin out on the surface (Fandom), drains sanity when heavy.</li>
 *   <li>B06 hypothermia, the swim bonus of ultra-pure water, surface air stretching the breath (Wikidot), and
 *       pressure from the twilight band down; buoyancy itself is client-side (Level7Client), as players move there.</li>
 * </ul>
 */
public final class Level7Events {
	public static final AttachmentType<Integer> SKIN_DEPOSIT = AttachmentRegistry.create(Level7.id("l7_skin_deposit"),
			builder -> builder.initializer(() -> 0).persistent(Codec.INT)
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
	/** Hypothermia, 0..100 (synced for the client's breath fog and tests). */
	public static final AttachmentType<Double> COLD = AttachmentRegistry.create(Level7.id("l7_cold"),
			builder -> builder.initializer(() -> 0.0).persistent(Codec.DOUBLE)
					.syncWith(ByteBufCodecs.DOUBLE, AttachmentSyncPredicate.targetOnly()));
	/** Has breathed Level 7's surface air since arriving (Wikidot: it lets you hold your breath far longer). */
	public static final AttachmentType<Boolean> SURFACE_AIR = AttachmentRegistry.create(Level7.id("l7_surface_air"),
			builder -> builder.initializer(() -> false).persistent(Codec.BOOL));
	/** Remaining seconds of thermal-pack warmth buffer. */
	public static final AttachmentType<Integer> WARMTH_SECONDS = AttachmentRegistry.create(Level7.id("l7_warmth_seconds"),
			builder -> builder.initializer(() -> 0).persistent(Codec.INT)
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
	/** Was inside the gravity seam last second (entering it scrambles your sense of direction once). */
	public static final AttachmentType<Boolean> IN_SEAM = AttachmentRegistry.create(Level7.id("l7_in_seam"));
	private static final Identifier SWIM = Level7.id("l7_ultra_pure_water");

	private Level7Events() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Level7Events::tick);
	}

	private static final net.minecraft.core.BlockPos HOUSE_LAMP = new net.minecraft.core.BlockPos(
			Level7Layout.HOUSE_CENTER, Level7Layout.HOUSE_ROOF_Y - 1, Level7Layout.HOUSE_CENTER);

	private static void tick(MinecraftServer server) {
		boolean second = server.getTickCount() % 20 == 0;
		if (second) {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!Level7.is(player.level())) leave(player);
			}
		}
		for (ServerLevel level : Level7.activeLevels(server)) {
			long time = level.getGameTime();
			for (ServerPlayer player : level.players()) {
				if (player.isSpectator()) continue;
				everyTick(level, player, time);
				if (second) everySecond(level, player);
			}
		}
	}

	private static void everyTick(ServerLevel level, ServerPlayer player, long time) {
		// B07: the plunge from the door is 5 blocks into deep water; never let it count as a fall, whatever lies below.
		if (inPorchDrop(player.getX(), player.getY(), player.getZ())) player.resetFallDistance();
		Level7Micro.everyTick(level, player);
		boolean under = player.isUnderWater();
		if (!under) player.setAttached(SURFACE_AIR, true);
		else if (Level7Survival.refundAir(time, Boolean.TRUE.equals(player.getAttached(SURFACE_AIR)))
				&& player.getAirSupply() < player.getMaxAirSupply()) {
			player.setAirSupply(player.getAirSupply() + 1);
		}
		int frost = Level7Survival.frostTicks(cold(player), player.getTicksRequiredToFreeze());
		if (frost > 0) player.setTicksFrozen(Math.max(player.getTicksFrozen(), frost));
		if (player.isInWater()) {
			int pressure = Level7Survival.pressure(Level7Layout.bandAt(player.getBlockY()), Level7Items.isWearingDivingHelmet(player));
			if (Level7Survival.pressureHurts(pressure, time, player.getHealth()) && !player.isCreative()) {
				player.hurtServer(level, level.damageSources().drown(), 1.0F);
			}
		}
	}

	private static void everySecond(ServerLevel level, ServerPlayer player) {
		// The house tube flickers from when someone is near (the generator cannot schedule its first tick).
		if (player.blockPosition().closerThan(HOUSE_LAMP, 48)) Level7LampBlock.kick(level, HOUSE_LAMP);
		boolean inWater = player.isInWater();
		boolean outdoors = level.canSeeSky(player.blockPosition().above());
		int before = deposit(player);
		int after = Level7SkinDeposit.next(before, inWater, outdoors && player.getY() > Level7Layout.SEA_TOP);
		if (after != before) player.setAttached(SKIN_DEPOSIT, after);
		float drain = Level7SkinDeposit.sanityDrain(after);
		if (drain > 0.0F && !player.isCreative()) PlayerRpg.drainSanity(player, drain);

		Level7Layout.Band band = Level7Layout.bandAt(player.getBlockY());
		seam(level, player);
		boolean sheltered = !outdoors || nearWarmth(level, player.blockPosition());
		int warmth = warmthSeconds(player);
		boolean warm = warmth > 0;
		if (warm) player.setAttached(WARMTH_SECONDS, warmth - 1);
		double cold = Level7Survival.nextCold(cold(player), inWater, band, player.isPassenger(), sheltered, warm);
		if (player.isCreative()) cold = 0.0;
		player.setAttached(COLD, cold);
		if (cold >= Level7Survival.HURT_COLD && player.getHealth() > Level7Survival.PRESSURE_FLOOR) {
			player.hurtServer(level, level.damageSources().freeze(), 0.5F);
		}
		Level7Exits.everySecond(level, player, band, cold);
		Level7Thing.everySecond(level, player);
		Level7Tiny.everySecond(level, player);
		Level7Micro.everySecond(level, player, band);
		int pressure = inWater ? Level7Survival.pressure(band, Level7Items.isWearingDivingHelmet(player)) : 0;
		int slow = (cold >= Level7Survival.SLOW_COLD ? 1 : 0) + (pressure >= 1 ? 1 : 0) - 1;
		if (slow >= 0) player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, slow, true, false, true));

		AttributeInstance swim = player.getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY);
		if (swim != null) {
			swim.addOrUpdateTransientModifier(new AttributeModifier(SWIM, Level7Survival.SWIM_BONUS, AttributeModifier.Operation.ADD_VALUE));
		}
	}

	/** Out of Level 7 (left, died elsewhere, logged back in somewhere else): nothing of the sea stays on you. */
	/** B11: swimming into the seam between two gravities (Fandom: where people get lost and drown). */
	private static void seam(ServerLevel level, ServerPlayer player) {
		long seed = Level7ChunkGenerator.planSeed(level.getChunkSource().randomState());
		var at = player.blockPosition();
		boolean in = Level7Layout.inSeam(seed, at.getX(), at.getY(), at.getZ());
		boolean was = player.hasAttached(IN_SEAM);
		if (in && !was) {
			player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0, true, false, true));
			player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, true, false, true));
			player.setAttached(IN_SEAM, true);
		} else if (!in && was) {
			player.removeAttached(IN_SEAM);
		}
	}

	/** B10: an island's old campfire ash within two blocks warms like shelter. */
	static boolean nearWarmth(ServerLevel level, net.minecraft.core.BlockPos at) {
		for (var pos : net.minecraft.core.BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 1, 2))) {
			var state = level.getBlockState(pos);
			if (state.is(Level7Blocks.CAMPFIRE_ASH)) return true;
		}
		return false;
	}

	private static void leave(ServerPlayer player) {
		if (player.hasAttached(COLD)) player.removeAttached(COLD);
		if (player.hasAttached(WARMTH_SECONDS)) player.removeAttached(WARMTH_SECONDS);
		if (player.hasAttached(SKIN_DEPOSIT)) player.removeAttached(SKIN_DEPOSIT);
		if (player.hasAttached(SURFACE_AIR)) player.removeAttached(SURFACE_AIR);
		if (player.hasAttached(IN_SEAM)) player.removeAttached(IN_SEAM);
		AttributeInstance swim = player.getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY);
		if (swim != null && swim.getModifier(SWIM) != null) swim.removeModifier(SWIM);
	}

	/** In the open porch hole, between the threshold and the sea. */
	public static boolean inPorchDrop(double x, double y, double z) {
		int bx = net.minecraft.util.Mth.floor(x), bz = net.minecraft.util.Mth.floor(z);
		return Level7Layout.isStartRegion(bx, bz) && Level7Layout.inPorchHole(Level7Layout.localCoord(bx), Level7Layout.localCoord(bz))
				&& y > Level7Layout.SEA_TOP - 1 && y < Level7Layout.SLAB_Y + 2;
	}

	public static int deposit(Player player) {
		Integer d = player.getAttached(SKIN_DEPOSIT);
		return d == null ? 0 : d;
	}

	public static double cold(Player player) {
		Double c = player.getAttached(COLD);
		return c == null ? 0.0 : c;
	}

	public static int warmthSeconds(Player player) {
		Integer s = player.getAttached(WARMTH_SECONDS);
		return s == null ? 0 : s;
	}

	public static void applyThermalPack(ServerPlayer player) {
		player.setAttached(COLD, Math.max(0.0, cold(player) - Level7Survival.THERMAL_PACK_RELIEF));
		player.setAttached(WARMTH_SECONDS, Math.max(warmthSeconds(player), Level7Survival.THERMAL_PACK_DURATION_S));
	}

	public static boolean hasSwimBonus(Player player) {
		AttributeInstance swim = player.getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY);
		return swim != null && swim.getModifier(SWIM) != null;
	}
}
