package dev.noclip.backrooms.monsters.lightguide;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lightweight dynamic world light (Blocks.LIGHT level 7–8) for Light Guides and held Xenon Marbles.
 * Tracks every placed light slot in {@link ServerState} so level switches and shutdowns never leave orphan lights.
 */
public final class LightGuideLights {
	public static final int GUIDE_LIGHT_LEVEL = 8;
	public static final int MARBLE_LIGHT_LEVEL = 7;

	private record LightSlot(ResourceKey<Level> dimension, BlockPos pos, int level) {
	}

	private static final Map<UUID, LightSlot> ACTIVE = ServerState.track(new HashMap<>());

	private LightGuideLights() {
	}

	public static void register() {
		PlayerTicks.register(LightGuideLights::tickPlayer);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> clear(server, handler.player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (UUID id : ACTIVE.keySet().toArray(UUID[]::new)) {
				clear(server, id);
			}
		});
	}

	static void updateGuide(ServerLevel level, LightGuide guide, boolean visible) {
		if (!visible || !guide.isAlive()) {
			clear(level.getServer(), guide.getUUID());
			return;
		}
		BlockPos target = findAirPos(level, guide.blockPosition());
		if (target == null) {
			clear(level.getServer(), guide.getUUID());
			return;
		}
		setSlot(level, guide.getUUID(), target, GUIDE_LIGHT_LEVEL);
	}

	static void clearEntity(MinecraftServer server, UUID id) {
		if (server != null) clear(server, id);
	}

	private static void tickPlayer(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) return;
		if (player.isSpectator() || !player.isAlive() || !holdingXenonMarble(player)) {
			clear(level.getServer(), player.getUUID());
			return;
		}
		BlockPos eyePos = BlockPos.containing(player.getEyePosition());
		BlockPos target = findAirPos(level, eyePos);
		if (target == null) {
			clear(level.getServer(), player.getUUID());
			return;
		}
		setSlot(level, player.getUUID(), target, MARBLE_LIGHT_LEVEL);
	}

	private static boolean holdingXenonMarble(ServerPlayer player) {
		return isMarble(player.getMainHandItem()) || isMarble(player.getOffhandItem());
	}

	private static boolean isMarble(ItemStack stack) {
		return !stack.isEmpty() && stack.getItem() instanceof XenonMarbleItem;
	}

	private static void setSlot(ServerLevel level, UUID ownerId, BlockPos target, int lightLevel) {
		LightSlot prev = ACTIVE.get(ownerId);
		if (prev != null && prev.dimension().equals(level.dimension()) && prev.pos().equals(target) && prev.level() == lightLevel) {
			// Re-assert in case another system temporarily cleared the air block.
			placeLightIfAir(level, target, lightLevel);
			return;
		}
		ACTIVE.put(ownerId, new LightSlot(level.dimension(), target, lightLevel));
		if (prev != null) {
			ServerLevel prevLevel = level.getServer().getLevel(prev.dimension());
			if (prevLevel != null) removeLightIfUnused(prevLevel, prev.pos(), prev.level(), ownerId);
		}
		placeLightIfAir(level, target, lightLevel);
	}

	private static void clear(MinecraftServer server, UUID ownerId) {
		LightSlot prev = ACTIVE.remove(ownerId);
		if (prev == null || server == null) return;
		ServerLevel level = server.getLevel(prev.dimension());
		if (level != null) removeLightIfUnused(level, prev.pos(), prev.level(), ownerId);
	}

	private static void placeLightIfAir(ServerLevel level, BlockPos pos, int lightLevel) {
		if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos)) return;
		BlockState state = level.getBlockState(pos);
		if (state.isAir() || (state.is(Blocks.LIGHT) && state.getValue(LightBlock.LEVEL) < lightLevel)) {
			BlockState target = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, lightLevel);
			if (!state.equals(target)) {
				level.setBlock(pos, target, LightBlock.UPDATE_CLIENTS);
			}
		}
	}

	private static void removeLightIfUnused(ServerLevel level, BlockPos pos, int placedLevel, UUID ignoringId) {
		for (var entry : ACTIVE.entrySet()) {
			if (entry.getKey().equals(ignoringId)) continue;
			LightSlot other = entry.getValue();
			if (other.dimension().equals(level.dimension()) && other.pos().equals(pos)) {
				return;
			}
		}
		if (!level.hasChunkAt(pos)) return;
		BlockState state = level.getBlockState(pos);
		// Only clear if it still holds the exact light level we placed (never clobber brighter flashlight beams).
		if (state.is(Blocks.LIGHT) && state.getValue(LightBlock.LEVEL) == placedLevel) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), LightBlock.UPDATE_CLIENTS);
		}
	}

	private static BlockPos findAirPos(ServerLevel level, BlockPos origin) {
		if (isReplaceableLightPos(level, origin)) return origin;
		BlockPos above = origin.above();
		if (isReplaceableLightPos(level, above)) return above;
		for (var dir : net.minecraft.core.Direction.values()) {
			BlockPos adj = origin.relative(dir);
			if (isReplaceableLightPos(level, adj)) return adj;
		}
		return null;
	}

	private static boolean isReplaceableLightPos(ServerLevel level, BlockPos pos) {
		if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos)) return false;
		BlockState state = level.getBlockState(pos);
		return state.isAir() || state.is(Blocks.LIGHT);
	}
}
