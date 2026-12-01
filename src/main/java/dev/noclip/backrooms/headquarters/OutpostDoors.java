package dev.noclip.backrooms.headquarters;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.Home;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/** The outposts' doors (OutpostDoorBlock): the block, going through one, and finding the one near a call for a pickup. */
public final class OutpostDoors {
	/** No item: the doors stand in the outposts and nowhere else. */
	public static final Block DOOR = Blocks.register(ResourceKey.create(Registries.BLOCK, BackroomsMod.id("outpost_door")),
			OutpostDoorBlock::new, Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F).noLootTable()
					.noOcclusion().sound(SoundType.METAL).lightLevel(state -> 6));

	private OutpostDoors() {
	}

	static void register() {
		// Loading the class registers the block.
	}

	/** Someone opens an outpost's door: remember the level they came in from, and take them to the headquarters. */
	static void goThrough(ServerPlayer player, BlockState state, BlockPos pos) {
		String org = OutpostDoorBlock.org(state);
		if (Headquarters.plan(org) == null) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.headquarters.not_built").withStyle(ChatFormatting.GRAY));
			player.level().playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 0.7F);
			return;
		}
		String level = BackroomsDimensions.key(player.level());
		if (level != null && Home.inBackrooms(player.level().dimension())) player.setAttached(Headquarters.CAME_FROM, level);
		player.level().playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.8F, 0.9F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.headquarters.through",
				Component.translatable("headquarters.noclip_backrooms.org." + org)).withStyle(ChatFormatting.GRAY));
		Headquarters.send(player, org);
	}

	/** The organisation whose outpost door is within {@code range} blocks of {@code at} on the same floor-ish, or null. */
	static @Nullable String orgNear(Level level, BlockPos at, int range) {
		String best = null;
		double bestDistance = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-range, -4, -range), at.offset(range, 4, range))) {
			if (!level.isLoaded(pos)) continue;
			BlockState state = level.getBlockState(pos);
			if (!state.is(DOOR)) continue;
			double distance = pos.distSqr(at);
			if (distance < bestDistance) {
				bestDistance = distance;
				best = OutpostDoorBlock.org(state);
			}
		}
		return best;
	}
}
