package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.items.BackroomsConsumableItem;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.thingoflevel7.ThingOfLevel7;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * B17: where the Thing of Level 7 is (doc §四.3). One at most in each 160-block region with a diver below the pact line
 * in it, three in the whole level; it comes in from out of sight, and goes again on its own a minute after nobody is
 * near (ThingOfLevel7 is never saved). A burning flare anywhere in Level 7 draws every Thing in reach to it.
 */
public final class Level7Thing {
	public static final String TAG = "l7_thing";
	static final int MOST = 3;
	/** Chance each second, for a diver in the deep with no Thing in their region, that one comes. */
	static final int ONE_IN = 6;
	/** Divers this far above the pact line still draw one up to the line beneath them. */
	static final int DRAW_ABOVE = 8;

	private Level7Thing() {
	}

	static void register() {
		BackroomsConsumableItem.FLARE_LISTENERS.add((level, at) -> {
			if (!Level7.is(level)) return;
			for (ThingOfLevel7 thing : level.getEntitiesOfClass(ThingOfLevel7.class, new AABB(at, at).inflate(64))) thing.lure(at);
		});
	}

	/** A loud noise (micro-event #2, the hatch wrenched open): every Thing within {@code range} comes to look. */
	public static int hear(ServerLevel level, Vec3 at, double range) {
		int heard = 0;
		for (ThingOfLevel7 thing : level.getEntitiesOfClass(ThingOfLevel7.class, new AABB(at, at).inflate(range))) {
			if (thing.hear(at)) heard++;
		}
		return heard;
	}

	public static boolean near(ServerLevel level, Vec3 at, double range) {
		return !level.getEntitiesOfClass(ThingOfLevel7.class, new AABB(at, at).inflate(range)).isEmpty();
	}

	static void everySecond(ServerLevel level, ServerPlayer player) {
		if (player.isCreative() || player.isSpectator() || !player.isInWater()) return;
		if (player.getY() >= ThingOfLevel7.PACT_Y + DRAW_ABOVE) return;
		int size = Level7Layout.REGION_SIZE;
		int x0 = Math.floorDiv(player.getBlockX(), size) * size, z0 = Math.floorDiv(player.getBlockZ(), size) * size;
		AABB region = new AABB(x0, level.getMinY(), z0, x0 + size, level.getMaxY(), z0 + size);
		if (!level.getEntitiesOfClass(ThingOfLevel7.class, region).isEmpty()) return;
		if (level.getEntities(Monsters.THING_OF_LEVEL7, e -> true).size() >= MOST) return;
		if (level.getRandom().nextInt(ONE_IN) != 0) return;
		spawnNear(level, player);
	}

	/** Out of sight in open water 36 to 48 blocks off, under the line; null if there is no room for it there. */
	public static ThingOfLevel7 spawnNear(ServerLevel level, ServerPlayer player) {
		var random = level.getRandom();
		for (int i = 0; i < 10; i++) {
			double a = random.nextDouble() * Math.PI * 2, d = 36 + random.nextDouble() * 12;
			double x = player.getX() + Math.cos(a) * d, z = player.getZ() + Math.sin(a) * d;
			double y = Mth.clamp(player.getY() - 6 + random.nextInt(9) - 4, Level7Layout.MIN_Y + 6, ThingOfLevel7.PACT_Y - 5);
			ThingOfLevel7 thing = Monsters.THING_OF_LEVEL7.create(level, EntitySpawnReason.EVENT);
			if (thing == null) return null;
			thing.snapTo(x, y, z, random.nextFloat() * 360, 0);
			if (!level.noCollision(thing, thing.getBoundingBox().inflate(0.5))
					|| !level.getFluidState(BlockPos.containing(x, y + 1.5, z)).is(FluidTags.WATER)) continue;
			level.addFreshEntity(thing);
			thing.addTag(TAG);
			return thing;
		}
		return null;
	}
}
