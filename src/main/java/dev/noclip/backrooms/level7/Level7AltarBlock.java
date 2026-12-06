package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.props.BigPropBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Fortress of Submission's tar altar (micro-event #3, Wikidot): furniture piled 2 x 2 x 2 and sealed in black tar.
 * A sharp eye reads the dedication cut into the tar and the warning that light calls it; any hand on it is marked
 * ({@link Level7Events#ALTAR_TOUCHED}) and the cultists (B20) turn on that person.
 */
public final class Level7AltarBlock extends BigPropBlock {
	/** Agility points that count as a sharp enough eye (the mod has no perception stat). */
	static final int SHARP_EYE = 3;

	public Level7AltarBlock(Properties properties) {
		super(properties, 2, 2, 28);
	}

	static boolean reads(int agility) {
		return agility >= SHARP_EYE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		sp.setAttached(Level7Events.ALTAR_TOUCHED, level.getGameTime());
		level.playSound(null, pos, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.8F, 0.5F);
		String key = reads(PlayerRpg.get(sp).agility()) ? "message.noclip_backrooms.l7_altar.read" : "message.noclip_backrooms.l7_altar.tar";
		sp.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		return InteractionResult.SUCCESS;
	}
}
