package dev.noclip.backrooms.monsters.lightguide;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.monsters.Monsters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Air-exposure hatching lifecycle for unsealed Xenon Marbles (Wiki Object 69, option 1A):
 * <ul>
 *   <li>Ticked once per second while carried outside water.</li>
 *   <li>Submerged in water (or crafted into {@code xenon_marble_sealed} with Almond Water) pauses hatching forever.</li>
 *   <li>At {@value #WARN_SECONDS} s warns the carrier; at {@value #HATCH_SECONDS} s cracks open and spawns 1–2 Light Guides.</li>
 * </ul>
 */
public final class XenonMarbleHatching {
	public static final String TAG_HATCH_SEC = "noclip_backrooms_hatch_sec";
	public static final int WARN_SECONDS = 90;
	public static final int HATCH_SECONDS = 120;

	private XenonMarbleHatching() {
	}

	public static void register() {
		PlayerTicks.register(XenonMarbleHatching::tick);
	}

	/** Pure step function for unit tests: advances exposure seconds by 1 unless underwater or sealed. */
	public static int advanceAirSeconds(int currentSeconds, boolean inWater, boolean sealed) {
		if (sealed || inWater) return Math.max(0, currentSeconds);
		return Math.max(0, currentSeconds) + 1;
	}

	public static boolean shouldWarn(int prevSeconds, int nextSeconds) {
		return prevSeconds < WARN_SECONDS && nextSeconds >= WARN_SECONDS;
	}

	public static boolean shouldHatch(int nextSeconds) {
		return nextSeconds >= HATCH_SECONDS;
	}

	private static void tick(ServerPlayer player) {
		if (player.tickCount % 20 != 0) return;
		if (player.isCreative() || player.isSpectator() || !player.isAlive()) return;
		if (!(player.level() instanceof ServerLevel level)) return;

		boolean inWater = isSubmergedOrInStillWater(level, player);
		if (inWater) return;

		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.isEmpty() || !stack.is(Monsters.XENON_MARBLE)) continue;

			CustomData data = stack.get(DataComponents.CUSTOM_DATA);
			int prev = data == null ? 0 : data.copyTag().getIntOr(TAG_HATCH_SEC, 0);
			int next = advanceAirSeconds(prev, false, false);

			if (shouldHatch(next)) {
				hatchOne(level, player, inv, i, stack);
			} else {
				CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(TAG_HATCH_SEC, next));
				if (shouldWarn(prev, next)) {
					level.playSound(null, player.getX(), player.getY(), player.getZ(),
							SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7F, 1.55F);
					player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.xenon_marble.cracking"));
				}
			}
		}
	}

	private static boolean isSubmergedOrInStillWater(ServerLevel level, ServerPlayer player) {
		if (player.isInWater() || player.isUnderWater()) return true;
		BlockPos center = BlockPos.containing(player.getBoundingBox().getCenter());
		String path = BuiltInRegistries.BLOCK.getKey(level.getBlockState(center).getBlock()).getPath();
		return path.contains("still_water");
	}

	private static void hatchOne(ServerLevel level, ServerPlayer player, net.minecraft.world.entity.player.Inventory inv, int slot, ItemStack stack) {
		if (stack.getCount() > 1) {
			stack.shrink(1);
			CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(TAG_HATCH_SEC, 0));
		} else {
			inv.setItem(slot, ItemStack.EMPTY);
		}

		double sx = player.getX() + player.getLookAngle().x * 1.1;
		double sy = player.getEyeY();
		double sz = player.getZ() + player.getLookAngle().z * 1.1;
		level.playSound(null, sx, sy, sz, Monsters.XENON_MARBLE_SHATTER, SoundSource.PLAYERS, 0.9F, 1.2F);
		level.sendParticles(new DustParticleOptions(0x3FE0C8, 1.1F), sx, sy, sz, 18, 0.3, 0.3, 0.3, 0.03);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.xenon_marble.hatched"));

		int count = 1 + level.getRandom().nextInt(2);
		for (int g = 0; g < count; g++) {
			LightGuide guide = Monsters.LIGHT_GUIDE.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (guide == null) continue;
			guide.setPos(sx + (g == 0 ? 0.0 : 0.4), sy, sz);
			guide.setLifetimeTicks(LightGuide.DEFAULT_MARBLE_LIFETIME_TICKS);
			guide.setOwnerUuid(player.getUUID());
			level.addFreshEntity(guide);
		}
	}
}
