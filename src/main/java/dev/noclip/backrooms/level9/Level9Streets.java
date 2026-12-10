package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.level9.Level9ChunkGenerator.Column;
import dev.noclip.backrooms.level9.Level9Layout.Street;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * What stands along the main streets (二.1, 二.3): B03 the sodium lamps on the sidewalk's outer row, one side every
 * {@value #LAMP_EVERY} blocks and the other side half way between, their heads reaching over the road. Plan stand-ins
 * (unit tests cannot register blocks): an iron-bar pole with an end-rod foot, a redstone wall torch for a steady (lit)
 * or dead (unlit) head and a soul wall torch for a flickering one; {@link Level9ChunkGenerator#placed} swaps in l9_ blocks.
 */
final class Level9Streets {
	static final int LAMP_EVERY = 24, LAMP_ROW = 6, POST = 5;
	static final BlockState POLE = Blocks.IRON_BARS.defaultBlockState();
	static final BlockState FOOT = Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP);

	enum LampMode { STEADY, FLICKER, DEAD }

	private Level9Streets() {
	}

	/** Whether a lamp stands at this column: on the outer sidewalk row, at its spacing, away from the crossings. */
	static boolean lampAt(Column c) {
		Street s = c.street();
		if (s == null || c.offset() != LAMP_ROW || !s.square()) return false;
		int along = c.along();
		if (along < 16 || along > Level9Layout.CELL - 16) return false;
		return Math.floorMod(along - (s.side() > 0 ? 0 : LAMP_EVERY / 2), LAMP_EVERY) == 0;
	}

	/** Half burn steady, a fifth flicker, the rest are dead (二.3). */
	static LampMode mode(long seed, int x, int z) {
		double u = Level9Layout.unit(seed, x, z, 51);
		return u < 0.5 ? LampMode.STEADY : u < 0.7 ? LampMode.FLICKER : LampMode.DEAD;
	}

	/** The way a lamp's head reaches: toward the road. */
	static Direction towardRoad(Street s) {
		if (s.vertical()) return s.side() > 0 ? Direction.WEST : Direction.EAST;
		return s.side() > 0 ? Direction.NORTH : Direction.SOUTH;
	}

	static @Nullable BlockState at(long seed, Column c, int y) {
		if (!lampAt(c)) return null;
		int g = c.ground();
		if (y == g + 1) return FOOT;
		if (y > g + 1 && y <= g + POST) return POLE;
		if (y == g + POST + 1) {
			Direction facing = towardRoad(c.street());
			return switch (mode(seed, c.x(), c.z())) {
				case STEADY -> Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, facing)
						.setValue(RedstoneWallTorchBlock.LIT, true);
				case DEAD -> Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, facing)
						.setValue(RedstoneWallTorchBlock.LIT, false);
				case FLICKER -> Blocks.SOUL_WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, facing);
			};
		}
		return null;
	}
}
