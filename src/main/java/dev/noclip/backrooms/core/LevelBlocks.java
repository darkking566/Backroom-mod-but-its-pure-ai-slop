package dev.noclip.backrooms.core;

import dev.noclip.backrooms.BackroomsMod;
import java.util.List;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The level blocks (tag noclip_backrooms:level_blocks, written by tools/make_level_block_drops.py): walls, floors,
 * lights and the rest of each level's own blocks break into materials instead of dropping themselves, so no player
 * carries one, and the block atlas only needs the level they are on (docs/5-樓層/README.md, "1-2"). Here they are kept
 * out of the creative tabs, and any already picked up (older saves) turn into the materials breaking them gives now.
 * (JEI lists what the creative tabs show, so they are gone from JEI too.) Beds, chests, workbenches and furniture are
 * not in the tag.
 */
public final class LevelBlocks {
	public static final TagKey<Item> TAG = TagKey.create(Registries.ITEM, BackroomsMod.id("level_blocks"));
	private static final Logger LOGGER = LoggerFactory.getLogger("noclip_backrooms/LevelBlocks");

	private LevelBlocks() {
	}

	public static void register() {
		CreativeModeTabEvents.MODIFY_OUTPUT_ALL.register((tab, output) -> {
			output.getDisplayStacks().removeIf(stack -> stack.is(TAG));
			output.getSearchTabStacks().removeIf(stack -> stack.is(TAG));
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> swap(handler.player));
	}

	/** A level block breaks into materials (never itself); any other block of a level (beds, furniture) drops just itself. */
	public static boolean dropsRight(Block block, List<ItemStack> drops) {
		Item item = block.asItem();
		return new ItemStack(item).is(TAG) ? drops.stream().noneMatch(drop -> drop.is(item)) : drops.size() == 1 && drops.getFirst().is(item);
	}

	/** Turns the level blocks in the player's inventory and ender chest into their materials; returns how many blocks. */
	public static int swap(ServerPlayer player) {
		int swapped = 0;
		for (Container container : List.<Container>of(player.getInventory(), player.getEnderChestInventory())) {
			for (int slot = 0; slot < container.getContainerSize(); slot++) {
				ItemStack stack = container.getItem(slot);
				if (stack.is(TAG) && stack.getItem() instanceof BlockItem item) {
					container.setItem(slot, ItemStack.EMPTY);
					swapped += stack.getCount();
					for (int i = 0; i < stack.getCount(); i++) {
						for (ItemStack drop : Block.getDrops(item.getBlock().defaultBlockState(), player.level(), player.blockPosition(), null)) {
							player.getInventory().placeItemBackInInventory(drop);
						}
					}
				}
			}
		}
		if (swapped > 0) {
			LOGGER.info("Turned {} level blocks carried by {} into materials", swapped, player.getName().getString());
		}
		return swapped;
	}
}
