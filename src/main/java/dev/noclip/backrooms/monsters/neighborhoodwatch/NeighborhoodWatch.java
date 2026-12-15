package dev.noclip.backrooms.monsters.neighborhoodwatch;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.monsters.duller.Duller;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

/**
 * Shared Neighborhood Watch rules (Entity 96 / Entity 196):
 * <ul>
 *   <li>Electronic signal attraction & interference (decoupled callback registered by Level9Watch);</li>
 *   <li>Predator-prey suppression against Dullers (Dullers flee in terror at the sight of Watch eyes).</li>
 * </ul>
 */
public final class NeighborhoodWatch {
	private static final Map<UUID, Long> LAST_INTERFERENCE = ServerState.track(new HashMap<>());
	private static @Nullable BiConsumer<ServerPlayer, Integer> interferenceHook;

	private NeighborhoodWatch() {
	}

	/** Registered once by Level 9 to pulse static snow & audio when Watch entities approach active electronics. */
	public static void onInterference(BiConsumer<ServerPlayer, Integer> hook) {
		interferenceHook = hook;
	}

	/** Pure check: whether the player carries an active electronic device (lit flashlight, camera, camcorder, walkie). */
	public static boolean hasActiveElectronics(Player player) {
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack stack = player.getItemInHand(hand);
			if (stack.isEmpty()) continue;
			String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
			if (path.contains("flashlight")) {
				CustomData data = stack.get(DataComponents.CUSTOM_DATA);
				if (data != null && data.copyTag().getBooleanOr("lit", false)) return true;
			}
			if (path.contains("camera") || path.contains("camcorder") || path.contains("walkie") || path.contains("radio")) {
				return true;
			}
		}
		return false;
	}

	/** Pulses static interference on nearby electronic users and scares away nearby Dullers. */
	public static void emitPresence(ServerLevel level, Mob watchMob, double interferenceRadius, double dullerScareRadius) {
		long now = level.getGameTime();
		if (interferenceHook != null) {
			for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, watchMob.getBoundingBox().inflate(interferenceRadius))) {
				if (sp.isCreative() || sp.isSpectator() || !hasActiveElectronics(sp)) continue;
				Long last = LAST_INTERFERENCE.get(sp.getUUID());
				if (last == null || now - last >= 55) {
					LAST_INTERFERENCE.put(sp.getUUID(), now);
					interferenceHook.accept(sp, 18);
				}
			}
		}
		for (Duller duller : level.getEntitiesOfClass(Duller.class, watchMob.getBoundingBox().inflate(dullerScareRadius))) {
			duller.fleeFrom(watchMob.position(), 120);
		}
	}
}
