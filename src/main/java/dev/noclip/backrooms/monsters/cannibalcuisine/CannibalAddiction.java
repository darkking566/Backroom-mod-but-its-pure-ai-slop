package dev.noclip.backrooms.monsters.cannibalcuisine;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.level1.Level1Items;
import dev.noclip.backrooms.monsters.Monsters;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Tracks Entity 36 dopamine dependency on wanderers:
 * - Refusal/rejection of ordinary food (including regular Almond Water)
 * - Insatiable hunger & rapid metabolism
 * - Withdrawal weakness when straying far from the bound vending machine
 * - Familiar family screams/whispers heard only by victims near Entity 36
 * - Curable via Purified Almond Elixir or Wretch Cure
 */
public final class CannibalAddiction {
	private static final int BASE_DURATION = 20 * 180;
	private static final int MAX_DURATION = 20 * 300;
	private static final double BIND_RANGE = 26.0;
	private static final double WITHDRAWAL_DIST_SQR = 18.0 * 18.0;

	private static final Map<UUID, State> STATES = new HashMap<>();

	private CannibalAddiction() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> STATES.clear());
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (!alive) STATES.remove(newPlayer.getUUID());
		});
		ServerTickEvents.END_SERVER_TICK.register(CannibalAddiction::tick);
	}

	public static boolean isAddicted(Player player) {
		State st = STATES.get(player.getUUID());
		return st != null && st.ticksRemaining > 0;
	}

	public static void onConsume(ServerPlayer player) {
		State st = STATES.computeIfAbsent(player.getUUID(), id -> new State());
		st.ticksRemaining = Math.min(MAX_DURATION, Math.max(st.ticksRemaining, 0) + BASE_DURATION);
		st.hungerTickCounter = 0;
		st.voiceCooldown = 20 * 10;

		List<CannibalCuisine> nearby = player.level().getEntitiesOfClass(
				CannibalCuisine.class,
				player.getBoundingBox().inflate(BIND_RANGE),
				e -> e.isAlive());
		if (!nearby.isEmpty()) {
			CannibalCuisine closest = nearby.getFirst();
			double best = closest.distanceToSqr(player);
			for (int i = 1; i < nearby.size(); i++) {
				double d = nearby.get(i).distanceToSqr(player);
				if (d < best) {
					best = d;
					closest = nearby.get(i);
				}
			}
			st.boundPos = closest.blockPosition();
			st.boundDim = player.level().dimension();
		}
	}

	public static void cure(ServerPlayer player) {
		if (STATES.remove(player.getUUID()) != null) {
			player.removeEffect(MobEffects.HUNGER);
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.cannibal_cuisine.cured")
					.withStyle(ChatFormatting.AQUA));
		}
	}

	private static void tick(MinecraftServer server) {
		if (STATES.isEmpty()) return;
		Iterator<Map.Entry<UUID, State>> it = STATES.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, State> entry = it.next();
			State st = entry.getValue();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null) continue;
			if (!player.isAlive() || player.isCreative() || player.isSpectator()) {
				if (!player.isAlive()) it.remove();
				continue;
			}

			st.ticksRemaining--;
			if (st.ticksRemaining <= 0) {
				it.remove();
				continue;
			}

			// Detect finishing a consumable item on the player to model non-Entity-36 food rejection.
			ItemStack active = player.getUseItem();
			if (!active.isEmpty()) {
				st.lastUsedItem = active.copy();
				st.wasUsingFood = active.has(DataComponents.FOOD) || active.has(DataComponents.CONSUMABLE);
				st.lastUseRemaining = player.getUseItemRemainingTicks();
			} else if (st.wasUsingFood) {
				boolean completed = st.lastUseRemaining <= 2;
				ItemStack finished = st.lastUsedItem;
				st.wasUsingFood = false;
				st.lastUsedItem = ItemStack.EMPTY;
				if (completed && !finished.isEmpty()) {
					if (finished.is(BackroomsItems.ALMOND_ELIXIR) || finished.is(BackroomsItems.WRETCH_CURE)) {
						it.remove();
						player.removeEffect(MobEffects.HUNGER);
						player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.cannibal_cuisine.cured")
								.withStyle(ChatFormatting.AQUA));
						continue;
					}
					if (!(finished.getItem() instanceof CannibalFoodItem)) {
						// Ordinary food and normal Almond Water fail to satisfy and cause violent nausea.
						player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 6, 0));
						player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 20 * 8, 1));
						player.sendOverlayMessage(Component.translatable(
								finished.is(Level1Items.ALMOND_WATER)
										? "message.noclip_backrooms.cannibal_cuisine.reject_almond"
										: "message.noclip_backrooms.cannibal_cuisine.reject_food")
								.withStyle(ChatFormatting.RED));
					}
				}
			}

			st.hungerTickCounter++;
			if (st.hungerTickCounter >= 20 * 15) {
				st.hungerTickCounter = 0;
				player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 20 * 16, 0));
				PlayerRpg.drainSanity(player, 1.5F);
			}

			// Withdrawal if leaving the bound machine's territory
			if (st.boundPos != null && st.boundDim != null && player.tickCount % 60 == 0) {
				boolean away = !player.level().dimension().equals(st.boundDim)
						|| player.blockPosition().distSqr(st.boundPos) > WITHDRAWAL_DIST_SQR;
				if (away) {
					player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 0));
					player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
					if (player.getRandom().nextInt(4) == 0) {
						player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.cannibal_cuisine.withdrawal")
								.withStyle(ChatFormatting.DARK_RED));
					}
				}
			}

			// Victims near an Entity 36 hear familiar family screams/whispers from inside the cabinet.
			if (st.voiceCooldown > 0) {
				st.voiceCooldown--;
			} else if (player.level() instanceof ServerLevel sl) {
				List<CannibalCuisine> near = sl.getEntitiesOfClass(
						CannibalCuisine.class,
						new AABB(player.blockPosition()).inflate(22.0),
						CannibalCuisine::isAlive);
				if (!near.isEmpty()) {
					st.voiceCooldown = 20 * 24 + player.getRandom().nextInt(20 * 10);
					CannibalCuisine src = near.getFirst();
					player.level().playSound(null, src.getX(), src.getY() + 1.1, src.getZ(),
							Monsters.CANNIBAL_CUISINE_SCREAM, SoundSource.HOSTILE, 0.85F,
							0.92F + player.getRandom().nextFloat() * 0.16F);
					player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.cannibal_cuisine.family_scream")
							.withStyle(ChatFormatting.RED));
				} else {
					st.voiceCooldown = 20 * 8;
				}
			}
		}
	}

	private static final class State {
		int ticksRemaining;
		int hungerTickCounter;
		int voiceCooldown;
		BlockPos boundPos;
		ResourceKey<Level> boundDim;
		boolean wasUsingFood;
		int lastUseRemaining;
		ItemStack lastUsedItem = ItemStack.EMPTY;
	}
}
