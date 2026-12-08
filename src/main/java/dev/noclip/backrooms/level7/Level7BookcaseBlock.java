package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.core.rpg.PlayerStats;
import dev.noclip.backrooms.props.SunkenBigPropBlock;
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
 * The entrance house's bookcase (micro-event #1, Wikidot + Fandom): every "book" pulled out is a solid block of paper
 * in a cover. A sharp mind finds a predecessor's notes inside a cover (the depth bands, "it fears the light"); a
 * failing one reads the same word over and over on every spine.
 */
public final class Level7BookcaseBlock extends SunkenBigPropBlock {
	/** Mind points (the sanity stat) that count as a sharp enough reader. */
	static final int SHARP_MIND = 3;

	public Level7BookcaseBlock(Properties properties) {
		super(properties, 2, 1, 32);
	}

	/** Which line a reader gets: 0 plain paper, 1 the notes, 2 the repeating word. */
	static int reading(int mindPoints, float sanityRatio, int pick) {
		if (sanityRatio < PlayerStats.HALLUCINATION_THRESHOLD) return 2;
		if (mindPoints >= SHARP_MIND) return 1;
		return pick % 4 == 0 ? 1 : 0;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		PlayerStats stats = PlayerRpg.get(sp);
		int line = reading(stats.sanityStat(), stats.sanityRatio(), level.getRandom().nextInt(4));
		level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.7F, 0.7F);
		String key = switch (line) {
			case 1 -> "message.noclip_backrooms.l7_bookcase.notes";
			case 2 -> "message.noclip_backrooms.l7_bookcase.down";
			default -> "message.noclip_backrooms.l7_bookcase.paper";
		};
		sp.sendSystemMessage(Component.translatable(key).withStyle(line == 2 ? ChatFormatting.DARK_RED : ChatFormatting.GRAY,
				ChatFormatting.ITALIC));
		return InteractionResult.SUCCESS;
	}
}
