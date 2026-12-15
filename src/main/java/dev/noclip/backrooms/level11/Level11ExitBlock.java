package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.core.LevelExits;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A thing on Level 11's street that is a way out when used (主檔第五節 2): a lift button set in a post, an arcade
 * machine, a recruitment poster, the Level 115 sign by Beta base, a timetable of question marks, a canal valve, a bus
 * stop. Which level: Level11Exits.clickKey; an unbuilt one is refused by core.LevelExits with a word.
 */
public final class Level11ExitBlock extends Level11FacingBlock {
	private final L11.Mat mat;

	public Level11ExitBlock(Properties properties, L11.Mat mat, VoxelShape north) {
		super(properties, north, false);
		this.mat = mat;
	}

	public String key() {
		return Level11Exits.clickKey(mat);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer sp) LevelExits.use(sp, key());
		return InteractionResult.SUCCESS;
	}
}
