package dev.noclip.backrooms.core;

import dev.noclip.backrooms.BackroomsMod;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Treasure in the Backrooms (the user, 2026-11-29): chests and crates cannot be knocked apart with a left click, on any
 * level; they are opened (right click), each the way it was made to open: Gemini's loot chests with their locks, the
 * Level 1 crates, vanilla chests and barrels with their screens. Crates that only ever gave their loot by being broken
 * ({@link #OPEN_ON_USE}) now give it when used. Blocks in the tag noclip_backrooms:treasure; the player's own chests at
 * home are not touched.
 */
public final class Treasure {
	public static final TagKey<Block> TAG = TagKey.create(Registries.BLOCK, BackroomsMod.id("treasure"));
	/** Treasure whose loot only came from breaking it: a right click opens it now (the loot spills, as the others do). */
	public static final TagKey<Block> OPEN_ON_USE = TagKey.create(Registries.BLOCK, BackroomsMod.id("treasure_open_on_use"));

	private Treasure() {
	}

	/** Whether this block may not be broken by this player here. */
	public static boolean guarded(Player player, Level level, BlockState state) {
		return !player.isCreative() && Home.inBackrooms(level.dimension()) && state.is(TAG);
	}

	public static void register() {
		// Both sides: no breaking started, so no cracks and no hit particles either.
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
				guarded(player, level, level.getBlockState(pos)) ? InteractionResult.FAIL : InteractionResult.PASS);
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !guarded(player, level, state));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
			BlockState state = level.getBlockState(hit.getBlockPos());
			if (!state.is(OPEN_ON_USE) || !Home.inBackrooms(level.dimension())) return InteractionResult.PASS;
			if (level instanceof ServerLevel server) {
				server.playSound(null, hit.getBlockPos(), SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.9F, 0.9F);
				server.destroyBlock(hit.getBlockPos(), true, player, 512);
			}
			return InteractionResult.SUCCESS;
		});
	}
}
