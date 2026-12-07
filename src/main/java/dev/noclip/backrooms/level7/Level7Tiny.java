package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.tiny.Tiny;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * B19: where Tiny is (doc §四.4). There is only one in the whole level: when someone is in the water (or on a raft)
 * above the pact line and it is nowhere, it comes in from out of sight; a minute after nobody is near it is gone (it is
 * never saved). Also the air horn (l7_air_horn, from wreck crates): something that makes a long loud noise, which is
 * the one thing that drives it off (trimmed:entity-720).
 */
public final class Level7Tiny {
	public static final String TAG = "l7_tiny";
	/** Chance each second, for someone in its water while it is nowhere, that it comes. */
	static final int ONE_IN = 10;
	static final double HORN_REACH = 64;
	public static final Item AIR_HORN = horn();

	private Level7Tiny() {
	}

	static void register() {
	}

	private static Item horn() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Level7.id("l7_air_horn"));
		return Registry.register(BuiltInRegistries.ITEM, key, new Horn(new Item.Properties().setId(key).durability(6)));
	}

	static void everySecond(ServerLevel level, ServerPlayer player) {
		if (player.isCreative() || player.isSpectator() || player.getY() < Tiny.PACT_Y) return;
		if (!player.isInWater() && !(player.getVehicle() instanceof AbstractBoat)) return;
		if (!level.getEntities(Monsters.TINY, e -> true).isEmpty()) return;
		if (level.getRandom().nextInt(ONE_IN) != 0) return;
		spawnNear(level, player);
	}

	/** In open water 48 to 64 blocks off, between the line and the surface; null if there is no room there. */
	public static Tiny spawnNear(ServerLevel level, ServerPlayer player) {
		var random = level.getRandom();
		for (int i = 0; i < 10; i++) {
			double a = random.nextDouble() * Math.PI * 2, d = 48 + random.nextDouble() * 16;
			double x = player.getX() + Math.cos(a) * d, z = player.getZ() + Math.sin(a) * d;
			double y = Mth.clamp(Tiny.SEA_TOP - 6 - random.nextInt(30), Tiny.PACT_Y + 2, Tiny.SEA_TOP - 3);
			Tiny tiny = Monsters.TINY.create(level, EntitySpawnReason.EVENT);
			if (tiny == null) return null;
			tiny.snapTo(x, y, z, random.nextFloat() * 360, 0);
			if (!level.noCollision(tiny, tiny.getBoundingBox().inflate(0.3))
					|| !level.getFluidState(BlockPos.containing(x, y + 1, z)).is(FluidTags.WATER)) continue;
			level.addFreshEntity(tiny);
			tiny.addTag(TAG);
			return tiny;
		}
		return null;
	}

	/** Sounds the horn at the player: Tiny, if it is in earshot, backs off. */
	static int sound(ServerLevel level, Player player) {
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 8.0F, 1.1F);
		var heard = level.getEntitiesOfClass(Tiny.class, player.getBoundingBox().inflate(HORN_REACH));
		for (Tiny tiny : heard) tiny.scare(player.position());
		return heard.size();
	}

	static final class Horn extends Item {
		Horn(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (level instanceof ServerLevel server) {
				sound(server, player);
				player.getItemInHand(hand).hurtAndBreak(1, player, hand);
				player.getCooldowns().addCooldown(player.getItemInHand(hand), 100);
			}
			return InteractionResult.SUCCESS;
		}
	}
}
