package dev.noclip.backrooms.headquarters;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One organisation's headquarters in the headquarters dimension (docs/1-遊戲玩法/組織與總部維度.md, "一、總部維度"),
 * in coordinates local to its zone (the zone's middle is 0, 0). The generator asks it for every block inside
 * {@link #radius()}; past that come a ring of barrier blocks and then nothing. An organisation's own buildings are
 * {@link #fixed}: nobody breaks them or builds onto them; the rest of the ground is free to build on.
 */
public interface ZonePlan {
	/** How far from the middle the zone's ground reaches; the barrier ring stands just past it. */
	int radius();

	/** The block at a local position (only asked inside the radius). */
	BlockState block(long seed, int x, int y, int z);

	/** The highest block in a local column that may be anything but air. */
	int top(int x, int z);

	/** The height the generator reports for a local column (the first air above the ground or the building). */
	int baseHeight(long seed, int x, int z, boolean withWater);

	/** Where people sent to this headquarters arrive, in local coordinates, and the way they face (yaw). */
	Vec3 arrival();

	float arrivalYaw();

	/** Whether a local block belongs to the organisation's buildings: not to be broken or built on. */
	boolean fixed(int x, int y, int z);

	/** Whether a block of the organisation's still answers a click with a block in hand (a locker, a pad, a door). */
	default boolean answersClicks(Block block) {
		return false;
	}

	/** Whether the biome may put trees and flowers in this local area of a chunk. */
	default boolean decorate(int x0, int z0, int x1, int z1) {
		return false;
	}

	/** Whether animals may turn up when the chunk with this local column is made. */
	default boolean animals(int x, int z) {
		return false;
	}

	/**
	 * Where the organisation's part of the codex hangs (Codex): frames for the levels its stretch covers, in rows from
	 * the bottom left, each frame's face toward {@code facing}, the rows running along {@code along}. Local coordinates.
	 */
	record CodexWall(int x, int y, int z, Direction facing, Direction along, int columns, int rows) {
		public int slots() {
			return columns * rows;
		}

		/** The local position of the {@code i}-th frame. */
		public BlockPos slot(int i) {
			int column = i % columns, row = i / columns;
			return new BlockPos(x + along.getStepX() * column, y + row, z + along.getStepZ() * column);
		}
	}

	/** Where this headquarters' codex wall hangs, or null for none. */
	default @Nullable CodexWall codexWall() {
		return null;
	}

	/** Where the memorial stands (M.E.G.'s only, the user, 2026-12-01), local, or null for none. */
	default @Nullable BlockPos memorial() {
		return null;
	}
}
