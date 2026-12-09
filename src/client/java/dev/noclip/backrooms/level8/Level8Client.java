package dev.noclip.backrooms.level8;

import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.world.level.block.state.BlockState;

public final class Level8Client {
	private Level8Client() {
	}

	public static void register() {
		// B05 still water: dark cold cave water
		BlockColorRegistry.register(List.of(new BlockTintSource() {
			@Override
			public int color(BlockState state) {
				return 0xFF2C4248;
			}
		}), Level8Blocks.STILL_WATER);
	}
}
