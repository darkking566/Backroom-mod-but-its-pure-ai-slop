package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.Cold;
import dev.noclip.backrooms.core.PlayerTicks;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.CampfireBlock;

/** Level 8's per-player tick (B08): cold, bad air and hot caves (Level8Survival); the state lives on the player. */
final class Level8Events {
	/** Seconds in a row in hydrogen sulphide; not saved, gone once you leave. */
	static final AttachmentType<Integer> H2S_SECONDS = AttachmentRegistry.create(Level8.id("l8_h2s_seconds"));
	/** In a carbon dioxide cave last tick (the warning is said once, on the way in). */
	static final AttachmentType<Boolean> IN_CO2 = AttachmentRegistry.create(Level8.id("l8_in_co2"));

	private Level8Events() {
	}

	static void register() {
		Cold.registerLevel(Level8::is);
		PlayerTicks.register(Level8Events::tick);
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level)) {
			if (player.hasAttached(H2S_SECONDS)) player.removeAttached(H2S_SECONDS);
			if (player.hasAttached(IN_CO2)) player.removeAttached(IN_CO2);
			return;
		}
		if (player.isSpectator()) return;
		Cold.frost(player);
		Level8Caves.Air air = air(level, player.blockPosition());
		boolean co2 = air == Level8Caves.Air.CO2 && !player.isCreative();
		// Head under the caves' still water (drowned tubes, floods, sideways pools): no breath, as in real water (B15).
		if (!player.isCreative() && level.getBlockState(BlockPos.containing(player.getEyePosition())).is(Level8Blocks.STILL_WATER)) {
			player.setAirSupply(Level8Survival.co2Air(player.getAirSupply()));
			if (player.getAirSupply() == 0 && player.tickCount % 20 == 0) player.hurtServer(level, level.damageSources().drown(), 2.0F);
		}
		if (co2) {
			// Runs after vanilla's tick gave the breath back, so this is the net loss.
			player.setAirSupply(Level8Survival.co2Air(player.getAirSupply()));
			if (!player.hasAttached(IN_CO2)) {
				player.setAttached(IN_CO2, true);
				player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_co2"));
			}
		} else if (player.hasAttached(IN_CO2)) {
			player.removeAttached(IN_CO2);
		}
		if (player.tickCount % 20 == 0) {
			everySecond(level, player, air);
			almondWater(player);
		}
	}

	/** Everything that holds water here holds almond water (四.4): a bottle filled at any pool turns to it. */
	static void almondWater(ServerPlayer player) {
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
			if (!stack.is(Items.POTION) || potion == null || !potion.is(Potions.WATER)) continue;
			inventory.setItem(i, new ItemStack(BuiltInRegistries.ITEM.getValue(BackroomsMod.id("almond_water")), stack.getCount()));
		}
	}

	static Level8Caves.Air air(ServerLevel level, BlockPos at) {
		long seed = Level8ChunkGenerator.planSeed(level.getChunkSource().randomState());
		return Level8Caves.air(seed, Math.floorDiv(at.getX(), Level8Caves.CELL), Math.floorDiv(at.getY(), Level8Caves.CELL),
				Math.floorDiv(at.getZ(), Level8Caves.CELL));
	}

	private static void everySecond(ServerLevel level, ServerPlayer player, Level8Caves.Air air) {
		BlockPos at = player.blockPosition();
		if (player.isCreative()) {
			Cold.set(player, 0.0);
			return;
		}
		double cold = Level8Survival.nextCold(Cold.get(player), inWater(level, player), at.getY() < Level8Layout.ANCIENT_MIN_Y,
				nearFire(level, at), air, Level8Items.wearingSuit(player));
		Cold.set(player, cold);
		Cold.hurt(level, player);
		if (cold >= Cold.SLOW) player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0, true, false, true));

		switch (air) {
			case CO2 -> {
				// shortcut: torches already standing in a CO2 cave stay lit; put them out when torches matter (B10's darkness).
				if (player.getAirSupply() <= 0) player.hurtServer(level, level.damageSources().drown(), 1.0F);
				player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, true, false, true));
			}
			case HOT -> player.causeFoodExhaustion(Level8Survival.HOT_EXHAUSTION);
			default -> {
			}
		}
		Integer was = player.getAttached(H2S_SECONDS);
		int h2s = Level8Survival.nextH2s(was == null ? 0 : was, air == Level8Caves.Air.H2S);
		if (h2s == 0) {
			if (was != null) player.removeAttached(H2S_SECONDS);
		} else {
			player.setAttached(H2S_SECONDS, h2s);
			// shortcut: the rotten-egg smell is a line of text; B21 brings the sound and the yellowed view.
			if (h2s == 1) player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_h2s"));
			if (Level8Survival.h2sHurts(h2s)) player.hurtServer(level, level.damageSources().magic(), 1.0F);
		}
	}

	/**
	 * The caves' still water is not a real fluid, so isInWater misses it. The body's middle, not blockPosition: in a
	 * sideways cave your feet stand against the wall, so blockPosition is the wall's rock.
	 */
	static boolean inWater(ServerLevel level, ServerPlayer player) {
		return player.isInWater() || level.getBlockState(BlockPos.containing(player.getBoundingBox().getCenter())).is(Level8Blocks.STILL_WATER)
				|| level.getBlockState(BlockPos.containing(player.getEyePosition())).is(Level8Blocks.STILL_WATER);
	}

	/** A lit campfire within three blocks. shortcut: camps' heaters and the cave workwear join in B12–B13. */
	static boolean nearFire(ServerLevel level, BlockPos at) {
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-3, -2, -3), at.offset(3, 2, 3))) {
			if (CampfireBlock.isLitCampfire(level.getBlockState(pos))) return true;
		}
		return false;
	}
}
