package dev.noclip.backrooms.core;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** A player placed a block (mixin BlockItemPlaced; Fabric has no place event). Level 8's trail markers decay (B10). */
public final class PlacedBlocks {
	@FunctionalInterface
	public interface Listener {
		void placed(ServerLevel level, BlockPos pos, ServerPlayer player);
	}

	private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

	private PlacedBlocks() {
	}

	public static void register(Listener listener) {
		LISTENERS.add(listener);
	}

	public static void placed(ServerLevel level, BlockPos pos, ServerPlayer player) {
		for (Listener listener : LISTENERS) listener.placed(level, pos, player);
	}
}
