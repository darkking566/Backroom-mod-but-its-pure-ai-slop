package dev.noclip.backrooms.level13_fd;

import dev.noclip.backrooms.core.ExitSigns;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.SpaceKind;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.ChunkPos;

/**
 * Environmental storytelling ("Show, don't tell") and full multi-page rewritten books
 * for Level 13_fd: Dr. Ingram's toxin notes (3 pages), Prof. S. D. Holmes's 1997 essay
 * (5 pages), James-H.'s 1981 "After Day Zero" diary (5 pages), plus 5 two-line poem
 * fragments scattered across the floating greenhouse. All prose is original rewrite.
 */
public final class Level13FdStory {
	public static final String[] BOOK_TITLES = {
		"l13f_story_ingram",
		"l13f_story_holmes",
		"l13f_story_day_zero"
	};
	private static final String[] BOOK_AUTHORS = {
		"Dr. Ingram",
		"S. D. Holmes",
		"James-H."
	};
	public static final int[] BOOK_PAGE_COUNTS = {3, 5, 5};

	private static final int COLOR_CONCRETE_INK = 0xC6D4CA;
	private static final int COLOR_STEEL_SLATE = 0xB8C8BE;
	private static final int COLOR_FLOOR_SEPIA = 0xD8C6A8;

	private static final Set<String> ECHO_SEEN = ServerState.track(new HashSet<>());

	private Level13FdStory() {
	}

	public static ItemStack buildBookStack(int variant) {
		int idx = Math.floorMod(variant, 3);
		List<Filterable<Component>> pages = new ArrayList<>();
		for (int p = 1; p <= BOOK_PAGE_COUNTS[idx]; p++) {
			pages.add(Filterable.passThrough(Component.translatable("book.noclip_backrooms.l13f." + idx + ".p" + p)));
		}
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
				Filterable.passThrough(BOOK_TITLES[idx]), BOOK_AUTHORS[idx], 0, pages, true));
		book.set(DataComponents.CUSTOM_NAME, Component.translatable("item.noclip_backrooms.l13f_book." + idx));
		return book;
	}

	public static void readLorePage(ServerPlayer player, int variant) {
		int idx = Math.floorMod(variant, 3);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.9F, 1.0F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.lore." + idx + ".title")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.lore." + idx + ".body")
				.withStyle(ChatFormatting.GRAY));

		String rawTitle = BOOK_TITLES[idx];
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			WrittenBookContent content = inv.getItem(i).get(DataComponents.WRITTEN_BOOK_CONTENT);
			if (content != null && rawTitle.equals(content.title().raw())) return;
		}
		ItemStack copy = buildBookStack(idx);
		if (!inv.add(copy)) player.drop(copy, false);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.book_kept")
				.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
	}

	static void tickStoryEcho(ServerPlayer player, ServerLevel level, SpaceKind kind, int variant, int cx, int cz) {
		if (player.isSpectator()) return;
		int bx = cx * Level13FdPlan.CELL;
		int bz = cz * Level13FdPlan.CELL;

		// After Day Zero (James-H., 1981) setpiece echo in BANQUET V2
		if (kind == SpaceKind.BANQUET && variant == 2) {
			double tx = bx + 15.5;
			double ty = Level13FdPlan.DECK_Y + 2.0;
			double tz = bz + 15.5;
			if (player.distanceToSqr(tx, ty, tz) <= 5.5 * 5.5) {
				String key = player.getUUID() + ":day_zero";
				if (ECHO_SEEN.add(key)) {
					level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, tx, ty + 0.45, tz, 6, 0.14, 0.08, 0.14, 0.01);
					level.playSound(null, tx, ty, tz, Level13FdEvents.partyMusicSound(), SoundSource.AMBIENT, 0.22F, 0.86F);
					player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.story.day_zero_echo")
							.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
				}
			}
		}

		// Personal Perspective (S. D. Holmes, 1997) setpiece echo in GHOST_OUTPOST V1
		if (kind == SpaceKind.GHOST_OUTPOST && variant == 1) {
			int lx = player.getBlockX() - bx;
			int lz = player.getBlockZ() - bz;
			if (lx >= 12 && lx <= 20 && lz >= 12 && lz <= 20) {
				String key = player.getUUID() + ":holmes";
				if (ECHO_SEEN.add(key)) {
					level.playSound(null, bx + 19.5, Level13FdPlan.DECK_Y + 2.3, bz + 13.5,
							Level13FdEvents.radioStaticSound(), SoundSource.AMBIENT, 0.26F, 0.78F);
					player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13f.story.holmes_echo")
							.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
				}
			}
		}
	}

	static List<ExitSigns.Hint> storyHints(long seed, ChunkPos chunk) {
		List<ExitSigns.Hint> out = new ArrayList<>();
		int minX = chunk.getMinBlockX();
		int maxX = chunk.getMaxBlockX();
		int minZ = chunk.getMinBlockZ();
		int maxZ = chunk.getMaxBlockZ();
		int cx = Level13FdPlan.cellOf(minX);
		int cz = Level13FdPlan.cellOf(minZ);
		int bx = cx * Level13FdPlan.CELL;
		int bz = cz * Level13FdPlan.CELL;
		SpaceKind kind = Level13FdPlan.spaceAt(seed, cx, cz);
		int variant = Level13FdPlan.spaceVariant(seed, cx, cz);
		int deck = Level13FdPlan.DECK_Y;
		var lm = Level13FdPlan.landmarkAt(seed, cx, cz);
		if (lm != null) {
			int lx = lm.minBlockX();
			int lz = lm.minBlockZ();
			switch (lm.kind()) {
				case ROTUNDA -> addIfInChunk(out, minX, maxX, minZ, maxZ,
						ExitSigns.onFloor("l13f.landmark_rotunda", new BlockPos(lx + 31, deck + 1, lz + 46), Direction.NORTH)
								.inColor(COLOR_FLOOR_SEPIA));
				case SKY_RING -> addIfInChunk(out, minX, maxX, minZ, maxZ,
						ExitSigns.onFloor("l13f.landmark_sky_ring", new BlockPos(lx + 31, deck + 1, lz + 35), Direction.NORTH)
								.inColor(COLOR_STEEL_SLATE));
				case FLORIST_GALLERIA -> addIfInChunk(out, minX, maxX, minZ, maxZ,
						ExitSigns.onFloor("l13f.landmark_galleria", new BlockPos(lx + 31, deck + 1, lz + 45), Direction.NORTH)
								.inColor(COLOR_FLOOR_SEPIA));
			}
			return out;
		}

		switch (kind) {
			case BANQUET -> {
				if (variant == 2) {
					addIfInChunk(out, minX, maxX, minZ, maxZ,
							ExitSigns.onFloor("l13f.story_day_zero", new BlockPos(bx + 14, deck + 1, bz + 14), Direction.EAST)
									.inColor(COLOR_FLOOR_SEPIA));
				} else {
					addIfInChunk(out, minX, maxX, minZ, maxZ,
							ExitSigns.onWall("l13f.poem_3", new BlockPos(bx + 10, deck + 2, bz + 12), Direction.EAST, 115)
									.inColor(COLOR_STEEL_SLATE));
				}
			}
			case GHOST_OUTPOST -> {
				if (variant == 1) {
					addIfInChunk(out, minX, maxX, minZ, maxZ,
							ExitSigns.onWall("l13f.story_holmes_1", new BlockPos(bx + 16, deck + 4, bz + 11), Direction.SOUTH, 110)
									.inColor(COLOR_CONCRETE_INK));
					addIfInChunk(out, minX, maxX, minZ, maxZ,
							ExitSigns.onWall("l13f.story_holmes_2", new BlockPos(bx + 16, deck + 4, bz + 21), Direction.NORTH, 110)
									.inColor(COLOR_CONCRETE_INK));
				} else {
					addIfInChunk(out, minX, maxX, minZ, maxZ,
							ExitSigns.onWall("l13f.poem_4", new BlockPos(bx + 16, deck + 4, bz + 11), Direction.SOUTH, 110)
									.inColor(COLOR_CONCRETE_INK));
				}
			}
			case MACHINE_WALL -> {
				if (variant == 2) {
					addIfInChunk(out, minX, maxX, minZ, maxZ,
							ExitSigns.onWall("l13f.story_ingram", new BlockPos(bx + 16, deck + 1, bz + 13), Direction.NORTH, 115)
									.inColor(COLOR_CONCRETE_INK));
				}
			}
			case CORRIDOR -> {
				if (Level13FdPlan.hashBucket(seed, cx, 77, cz, 2) == 0) {
					addIfInChunk(out, minX, maxX, minZ, maxZ,
							ExitSigns.onWall("l13f.poem_0", new BlockPos(bx + 13, deck + 2, bz + 8), Direction.EAST, 110)
									.inColor(COLOR_STEEL_SLATE));
				}
			}
			case SKY_BRIDGE -> addIfInChunk(out, minX, maxX, minZ, maxZ,
					ExitSigns.onWall("l13f.poem_1", new BlockPos(bx + 14, deck + 2, bz + 8), Direction.EAST, 110)
							.inColor(COLOR_STEEL_SLATE));
			case FLOWER_SHOP -> addIfInChunk(out, minX, maxX, minZ, maxZ,
					ExitSigns.onWall("l13f.poem_2", new BlockPos(bx + 14, deck + 3, bz + 11), Direction.SOUTH, 115)
							.inColor(COLOR_CONCRETE_INK));
		}
		return out;
	}

	private static void addIfInChunk(List<ExitSigns.Hint> out, int minX, int maxX, int minZ, int maxZ, ExitSigns.Hint hint) {
		int x = (int) Math.floor(hint.at().x);
		int z = (int) Math.floor(hint.at().z);
		if (x >= minX && x <= maxX && z >= minZ && z <= maxZ) {
			out.add(hint);
		}
	}

	static void leave(ServerPlayer player) {
		String prefix = player.getUUID() + ":";
		ECHO_SEEN.removeIf(k -> k.startsWith(prefix));
	}
}
