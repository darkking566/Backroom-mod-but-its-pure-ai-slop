package dev.noclip.backrooms.level12;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Level 12's furniture (docs/5-樓層/019-Level12-矩陣.md 二.3): old pieces in the white, and the room's desk and chair;
 * each its own shape, drawn facing north. Apart from {@link Level12Blocks} so the plan can be tested without a registry.
 */
public enum Level12Kind {
	DESK(Block.box(0, 0, 0, 16, 16, 16)),
	ROOM_CHAIR(Block.box(2, 0, 2, 14, 9, 14)),
	WOOD_CHAIR(Block.box(2, 0, 2, 14, 9, 14)),
	DINING_CHAIR(Block.box(2, 0, 2, 14, 10, 14)),
	SQUARE_TABLE(Block.box(0, 0, 0, 16, 15, 16)),
	SIDE_TABLE(Block.box(3, 0, 3, 13, 12, 13)),
	CHEST_OF_DRAWERS(Block.box(1, 0, 3, 15, 15, 16)),
	TALL_DRAWERS(Block.box(2, 0, 3, 14, 24, 15)),
	NIGHTSTAND(Block.box(3, 0, 4, 13, 10, 14)),
	FLOOR_LAMP(Block.box(4, 0, 4, 12, 24, 12)),
	TABLE_LAMP(Block.box(5, 0, 5, 11, 12, 11)),
	COAT_RACK(Block.box(6, 0, 6, 10, 24, 10)),
	OLD_TV(Block.box(1, 0, 3, 15, 12, 16)),
	MIRROR(Block.box(2, 0, 6, 14, 24, 10));

	/** What lies about in the white: every kind but the room's own desk and chair. */
	static final Level12Kind[] LOOSE = java.util.Arrays.stream(values()).filter(k -> k != DESK && k != ROOM_CHAIR).toArray(Level12Kind[]::new);

	final VoxelShape north;

	Level12Kind(VoxelShape north) {
		this.north = north;
	}

	public String id() {
		return "l12_" + name().toLowerCase(java.util.Locale.ROOT);
	}

	/** A chair: when sunk it turns to face the door out in the white (二.1). */
	public boolean chair() {
		return this == WOOD_CHAIR || this == DINING_CHAIR;
	}
}
