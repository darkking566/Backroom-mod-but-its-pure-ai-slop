package dev.noclip.backrooms.level11;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A lift's call panel (附件〈高樓內裝〉第二節 2): press it to ride one storey up, sneak and press to ride one down; you
 * step out on the same spot of that floor. Wikidot's towers are tall, and the stairs are always there too.
 */
public class Level11ElevatorBlock extends Level11FacingBlock {
	public Level11ElevatorBlock(Properties properties) {
		super(properties, Block.box(4, 3, 15, 12, 13, 16), true);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		int dir = player.isShiftKeyDown() ? -1 : 1;
		for (int n = 1; n <= 3; n++) {
			BlockPos to = pos.offset(0, dir * n * Level11Layout.FLOOR_H, 0);
			if (!level.getBlockState(to).is(this)) continue;
			double y = player.getY() + dir * n * Level11Layout.FLOOR_H;
			sp.teleportTo(sp.level(), player.getX(), y, player.getZ(), java.util.Set.of(), player.getYRot(), player.getXRot(), true);
			level.playSound(null, to, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.6F, 1.4F);
			return InteractionResult.SUCCESS;
		}
		sp.sendOverlayMessage(Component.translatable(dir > 0 ? "message.noclip_backrooms.level11.lift_top" : "message.noclip_backrooms.level11.lift_bottom"));
		return InteractionResult.SUCCESS;
	}
}
