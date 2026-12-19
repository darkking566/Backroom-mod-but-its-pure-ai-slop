package dev.noclip.backrooms.level13_fd;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Shared voxel outlines for Level 13_fd non-cubic props.
 */
public final class Level13FdShapes {
	public static final VoxelShape TOXIC_FLORA = Block.box(3, 0, 3, 13, 14, 13);
	public static final VoxelShape FLORA_BUSH = Block.box(2, 0, 2, 14, 14, 14);
	public static final VoxelShape HANGING_VINE = Block.box(2, 2, 2, 14, 16, 14);
	public static final VoxelShape HANGING_BASKET = Block.box(3, 4, 3, 13, 16, 13);
	public static final VoxelShape FLOOR_PUDDLE = Block.box(1, 0, 1, 15, 0.5, 15);
	public static final VoxelShape LORE_PAGE = Block.box(3, 0, 2, 13, 1.5, 14);
	public static final VoxelShape CHANDELIER = Block.box(1, 0, 1, 15, 16, 15);

	private Level13FdShapes() {
	}
}
