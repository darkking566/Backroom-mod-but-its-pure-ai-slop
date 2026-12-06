package dev.noclip.backrooms.level6;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The three sonar resonators and the Sanctum core of the Monolith Chasm: using one goes to {@link Level6AbyssEvents}. */
public class Level6AbyssOrganBlock extends Level6BigBlock {
	/** {@link #organ} of the Sanctum Resonance Core; the resonators use {@code Level6AbyssEvents.ORGAN_*_BIT}. */
	public static final int SANCTUM_CORE = 0;
	public final int organ;

	public Level6AbyssOrganBlock(Properties properties, int organ) {
		super(properties, 2, 2, 48);
		this.organ = organ;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer && Level6.is(level)) {
			return Level6AbyssEvents.use(server, serverPlayer, pos, organ);
		}
		return InteractionResult.SUCCESS;
	}
}
