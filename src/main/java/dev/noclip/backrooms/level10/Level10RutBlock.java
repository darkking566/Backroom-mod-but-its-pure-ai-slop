package dev.noclip.backrooms.level10;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The cart track's packed earth (Wikidot: nothing planted on the dirt roads ever grows): seeds and saplings are turned
 * away with a word, and a hoe cannot till it.
 */
public class Level10RutBlock extends Block {
	public Level10RutBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		boolean plant = stack.getItem() instanceof BlockItem b && b.getBlock() instanceof VegetationBlock
				|| stack.is(Items.WHEAT_SEEDS) || stack.is(Items.BEETROOT_SEEDS) || stack.is(Items.MELON_SEEDS) || stack.is(Items.PUMPKIN_SEEDS)
				|| stack.is(Items.TORCHFLOWER_SEEDS) || stack.is(Items.PITCHER_POD) || stack.is(Items.POTATO) || stack.is(Items.CARROT)
				|| stack.is(net.minecraft.tags.ItemTags.HOES);
		if (!plant) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (player instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level10.rut_barren"));
		return InteractionResult.FAIL;
	}
}
