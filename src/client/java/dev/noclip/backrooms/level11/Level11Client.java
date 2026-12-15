package dev.noclip.backrooms.level11;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Level 11's client side: the sixteen paints and fabrics of the city's tinted blocks and furniture (附件〈高樓內裝〉
 * 第二節 6). The sky and fog are Look's LEVEL_11 mood (vanilla's day and night).
 */
public final class Level11Client {
	/** Muted interior colours: beige, grey, office blue, sage, terracotta, cream, charcoal, teal, mustard, wine, ... */
	static final int[] PALETTE = {0xC9B79C, 0x9EA3A6, 0x5E7896, 0x8E9F7E, 0xB0705A, 0xE3DCC8, 0x4A4D52, 0x4F8A86, 0xC49A3A, 0x7A3E48,
			0xA7B8C8, 0x6B5A4A, 0xD8C3A5, 0x556B4E, 0x8C6F8E, 0xE0E0DA};

	private Level11Client() {
	}

	public static void register() {
		List<Block> tinted = new ArrayList<>();
		for (L11.Mat m : L11.Mat.values()) {
			if (m.shape == L11.Shape.TINTED) tinted.add(Level11Blocks.block(m));
		}
		for (Level11Props.Prop p : Level11Props.all()) {
			if (p.tint()) tinted.add(Level11Blocks.prop(p.name()));
		}
		BlockColorRegistry.register(List.of(new BlockTintSource() {
			@Override
			public int color(BlockState state) {
				return 0xFF000000 | PALETTE[state.getValue(Level11TintedBlock.TINT)];
			}
		}), tinted.toArray(Block[]::new));
	}
}
