package dev.noclip.backrooms.level13;

import dev.noclip.backrooms.core.ExitSigns;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.level13.Level13Plan.Band;
import dev.noclip.backrooms.level13.Level13Plan.PublicSpace;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * All canonical exits out of Level 13 (docs/5-樓層/019b-Level13-溫水煮青蛙.md 五.2) plus ExitSigns graffiti hints:
 * <ul>
 *   <li>283F B.N.T.G. Express Door -> Level 11 (open)</li>
 *   <li>Anomalous corridor doors -> Level 0 (open), 114, 327, 395, 410</li>
 *   <li>"235" Door -> 235; Red Door -> 275</li>
 *   <li>Deep yellow corridor walls (half real -> 289, half fake)</li>
 *   <li>World-generated Chessboard + two chairs -> 157 (player-placed boards stay inert)</li>
 *   <li>1F bottom stairwell descent -> 70 / 208; 290F endless upward stairs -> 280; rare apartment entry -> 387</li>
 * </ul>
 */
public final class Level13Exits {
	private static final String[] PLAIN_DOOR_KEYS = {"0", "114", "327", "395", "410"};
	private static final Map<UUID, Long> LAST_TRIGGER = ServerState.track(new HashMap<>());

	private Level13Exits() {
	}

	public static void register() {
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || !(world instanceof ServerLevel level)
					|| !Level13.is(level) || !(player instanceof ServerPlayer sp)) {
				return InteractionResult.PASS;
			}
			BlockPos pos = hit.getBlockPos();
			BlockState state = level.getBlockState(pos);
			long seed = Level13ChunkGenerator.planSeed(level.getChunkSource().randomState());

			if (state.is(Level13Blocks.DOOR_WHITE)) {
				String key = doorExitKey(seed, pos.getX(), pos.getY(), pos.getZ());
				if (key != null) {
					level.playSound(null, pos, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 0.75F, 1.0F);
					LevelExits.use(sp, key);
					return InteractionResult.SUCCESS;
				}
			}

			if (state.is(Level13Blocks.CHESS_BOARD)) {
				if (isNaturalChessboard(seed, pos)) {
					level.playSound(null, pos, SoundEvents.CHISELED_BOOKSHELF_PICKUP, SoundSource.BLOCKS, 0.65F, 0.9F);
					LevelExits.use(sp, "157");
				} else {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l13.chess_placed")
							.withStyle(ChatFormatting.GRAY));
				}
				return InteractionResult.SUCCESS;
			}

			if (state.is(Level13Blocks.WALL_YELLOW_DEEP)) {
				boolean real = isRealYellowWall(seed, pos.getX(), pos.getY(), pos.getZ());
				if (real) {
					level.playSound(null, pos, SoundEvents.PORTAL_TRIGGER, SoundSource.BLOCKS, 0.6F, 1.4F);
					LevelExits.use(sp, "289");
				} else {
					level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.6F, 0.8F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l13.fake_yellow_wall")
							.withStyle(ChatFormatting.YELLOW));
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});

		PlayerTicks.register(Level13Exits::tickPlayer);

		ExitSigns.level(Level13::is, 0xD8D4C8)
				.extra(Level13Exits::hintsInChunk)
				.register();
	}

	private static void tickPlayer(ServerPlayer player) {
		if (player.tickCount % 10 != 0 || !Level13.is(player.level()) || player.isSpectator()) return;
		ServerLevel level = (ServerLevel) player.level();
		BlockPos pos = player.blockPosition();
		Band band = Level13Plan.bandAt(pos.getX());
		int story = Level13Plan.storyFromY(pos.getY());
		int dy = pos.getY() - Level13Plan.floorY(story);
		int lx = Math.floorMod(pos.getX(), Level13Plan.CELL);
		int lz = Math.floorMod(pos.getZ(), Level13Plan.CELL);

		// 1F stairwell downward -> 70 / 208
		if (band == Band.GROUND && story == 0 && dy == 1 && lx == 4 && lz == 5 && cooldownOk(player, level)) {
			int cellX = Level13Plan.cellOf(pos.getX());
			LevelExits.use(player, (cellX & 1) == 0 ? "70" : "208");
			return;
		}

		// 290F north cell (0, -1) stairwell climbing above step height -> 280 endless stairs
		if (band == Band.HIGH && story == Level13Plan.STORIES - 1 && pos.getZ() >= -21 && pos.getZ() <= -18
				&& lx >= 4 && lx <= 6 && dy >= 3 && cooldownOk(player, level)) {
			LevelExits.use(player, "280");
			return;
		}

		// Extremely rare apartment threshold anomaly -> 387 (outside hub & scene blocks)
		if ((lx == 3 && lz == 11) || (lx == 16 && lz == 3)) {
			if (!Level13Outpost.inHub(pos) && !player.isCreative() && level.getRandom().nextDouble() < 0.002 && cooldownOk(player, level)) {
				LevelExits.use(player, "387");
			}
		}
	}

	private static boolean cooldownOk(ServerPlayer player, ServerLevel level) {
		long now = level.getGameTime();
		if (now - LAST_TRIGGER.getOrDefault(player.getUUID(), -999L) < 100L) return false;
		LAST_TRIGGER.put(player.getUUID(), now);
		return true;
	}

	/**
	 * Deterministic exit block overrides (lower priority than Level13Scenes and Level13Outpost).
	 */
	public static @Nullable BlockState overrideAt(long seed, int x, int y, int z) {
		if (y < Level13Plan.FLOOR_BASE || y >= Level13Plan.TOP_CEILING) return null;
		int story = Level13Plan.storyFromY(y);
		int dy = y - Level13Plan.floorY(story);
		if (dy < 1 || dy > 3) return null;

		Band band = Level13Plan.bandAt(x);
		int cellX = Level13Plan.cellOf(x);
		int lcx = Level13Plan.localCellX(band, x);
		int cellZ = Level13Plan.cellOf(z);
		int lx = Math.floorMod(x, Level13Plan.CELL);
		int lz = Math.floorMod(z, Level13Plan.CELL);

		// Guaranteed showcase exits in 277F Cell (-1, 0) (completely clear of S01..S03)
		if (band == Band.HIGH && story == Level13Plan.storyForFloor(Band.HIGH, 277) && lcx == -1 && cellZ == 0) {
			if (lx == 3 && lz == 11 && (dy == 1 || dy == 2)) {
				return whiteDoor(Direction.WEST, dy); // -> Level 0 (open)
			}
			if (lx == 16 && lz == 3 && (dy == 1 || dy == 2)) {
				return whiteDoor(Direction.NORTH, dy); // -> Level 235
			}
			if (dy == 3 && lx == 16 && lz == 2) {
				return Level13Blocks.EXIT_SIGN_RED.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
			}
			if ((lx == 12 || lx == 13) && lz == 3 && (dy == 1 || dy == 2)) {
				return Level13Blocks.WALL_YELLOW_DEEP.defaultBlockState(); // real (12) + fake (13) -> Level 289
			}
			if (dy == 1 && lz == 8) {
				if (lx == 14) return Level13Blocks.CHESS_BOARD.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
				if (lx == 13) return Level13Blocks.TEAL_CHAIR.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.EAST);
				if (lx == 15) return Level13Blocks.TEAL_CHAIR.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
			}
		}

		// Guaranteed 283F Red Door in Cell (-1, 0) -> Level 275
		if (band == Band.HIGH && story == Level13Plan.storyForFloor(Band.HIGH, 283) && lcx == -1 && cellZ == 0) {
			if (lx == 16 && lz == 3 && (dy == 1 || dy == 2)) {
				return whiteDoor(Direction.NORTH, dy);
			}
			if (dy == 3 && lx == 16 && lz == 2) {
				return Level13Blocks.EXIT_SIGN_RED.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
			}
		}

		// Procedural outer-cell exit anomalies
		if (Math.abs(lcx) >= 2 || Math.abs(cellZ) >= 2) {
			if (lx == 16 && lz == 3 && (dy == 1 || dy == 2) && Level13Plan.unit(seed, cellX, cellZ, story + 901) < 0.08) {
				return whiteDoor(Direction.NORTH, dy);
			}
			if (lx == 12 && lz == 3 && (dy == 1 || dy == 2) && Level13Plan.unit(seed, cellX, cellZ, story + 902) < 0.06) {
				return Level13Blocks.WALL_YELLOW_DEEP.defaultBlockState();
			}
			if (dy == 1 && lz == 8 && (lx == 13 || lx == 14 || lx == 15) && hasProceduralChessboard(seed, cellX, cellZ, story)) {
				if (lx == 14) return Level13Blocks.CHESS_BOARD.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
				if (lx == 13) return Level13Blocks.TEAL_CHAIR.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.EAST);
				return Level13Blocks.TEAL_CHAIR.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
			}
		}
		return null;
	}

	private static BlockState whiteDoor(Direction facing, int dy) {
		return Level13Blocks.DOOR_WHITE.defaultBlockState()
				.setValue(DoorBlock.FACING, facing)
				.setValue(DoorBlock.HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
	}

	public static boolean hasProceduralChessboard(long seed, int cellX, int cellZ, int story) {
		return Level13Plan.roomTheme(seed, cellX, cellZ, story, true) == Level13Plan.RoomTheme.VACANT
				&& Level13Plan.unit(seed, cellX, cellZ, story + 905) < 0.12;
	}

	public static boolean isNaturalChessboard(long seed, BlockPos pos) {
		int story = Level13Plan.storyFromY(pos.getY());
		int dy = pos.getY() - Level13Plan.floorY(story);
		if (dy != 1) return false;
		Band band = Level13Plan.bandAt(pos.getX());
		int cellX = Level13Plan.cellOf(pos.getX());
		int lcx = Level13Plan.localCellX(band, pos.getX());
		int cellZ = Level13Plan.cellOf(pos.getZ());
		int lx = Math.floorMod(pos.getX(), Level13Plan.CELL);
		int lz = Math.floorMod(pos.getZ(), Level13Plan.CELL);
		if (lx != 14 || lz != 8) return false;
		if (band == Band.HIGH && story == Level13Plan.storyForFloor(Band.HIGH, 277) && lcx == -1 && cellZ == 0) {
			return true;
		}
		return (Math.abs(lcx) >= 2 || Math.abs(cellZ) >= 2) && hasProceduralChessboard(seed, cellX, cellZ, story);
	}

	public static boolean isRealYellowWall(long seed, int x, int y, int z) {
		int lx = Math.floorMod(x, Level13Plan.CELL);
		Band band = Level13Plan.bandAt(x);
		int lcx = Level13Plan.localCellX(band, x);
		int cellZ = Level13Plan.cellOf(z);
		if (band == Band.HIGH && Level13Plan.storyFromY(y) == Level13Plan.storyForFloor(Band.HIGH, 277) && lcx == -1 && cellZ == 0) {
			return lx == 12;
		}
		return Level13Plan.unit(seed, Level13Plan.cellOf(x), cellZ, Level13Plan.storyFromY(y) + 903) < 0.5;
	}

	public static @Nullable String doorExitKey(long seed, int x, int y, int z) {
		Band band = Level13Plan.bandAt(x);
		int story = Level13Plan.storyFromY(y);
		int dy = y - Level13Plan.floorY(story);
		if (dy != 1 && dy != 2) return null;
		int cellX = Level13Plan.cellOf(x);
		int lcx = Level13Plan.localCellX(band, x);
		int cellZ = Level13Plan.cellOf(z);
		int lx = Math.floorMod(x, Level13Plan.CELL);
		int lz = Math.floorMod(z, Level13Plan.CELL);

		// 283F B.N.T.G. Express Door -> Level 11
		if (band == Band.HIGH && story == Level13Plan.storyForFloor(Band.HIGH, 283) && lcx == 1 && cellZ == 0 && lx == 15 && lz == 3) {
			return "11";
		}
		// 277F Cell (-1, 0) guaranteed doors
		if (band == Band.HIGH && story == Level13Plan.storyForFloor(Band.HIGH, 277) && lcx == -1 && cellZ == 0) {
			if (lx == 3 && lz == 11) return "0";
			if (lx == 16 && lz == 3) return "235";
		}
		// 283F Cell (-1, 0) red-marked door -> 275
		if (band == Band.HIGH && story == Level13Plan.storyForFloor(Band.HIGH, 283) && lcx == -1 && cellZ == 0 && lx == 16 && lz == 3) {
			return "275";
		}
		// Procedural outer-cell anomalous doors
		if ((Math.abs(lcx) >= 2 || Math.abs(cellZ) >= 2) && lx == 16 && lz == 3
				&& Level13Plan.unit(seed, cellX, cellZ, story + 901) < 0.08) {
			double r = Level13Plan.unit(seed, cellX, cellZ, story + 904);
			if (r < 0.16) return "235";
			if (r < 0.32) return "275";
			int idx = Math.floorMod((int) (r * 100), PLAIN_DOOR_KEYS.length);
			return PLAIN_DOOR_KEYS[idx];
		}
		return null;
	}

	private static List<ExitSigns.Hint> hintsInChunk(ServerLevel level, ChunkPos chunk) {
		List<ExitSigns.Hint> hints = new ArrayList<>();
		int x0 = chunk.getMinBlockX();
		int z0 = chunk.getMinBlockZ();
		int bandX = Level13Plan.bandAt(x0).anchorX();

		// 283F B.N.T.G. Express Door -> 11
		if (contains(x0, z0, 39, 3)) {
			int y283 = Level13Plan.floorY(Level13Plan.storyForFloor(Band.HIGH, 283));
			hints.add(new ExitSigns.Hint("l13.11", new Vec3(39.5, y283 + 2.35, 2.88), Direction.NORTH, false, 120));
		}
		// 277F Cell (-1, 0) guaranteed exit clues (handles 16-block chunk boundaries cleanly)
		int y277 = Level13Plan.floorY(Level13Plan.storyForFloor(Band.HIGH, 277));
		if (contains(x0, z0, -21, 11)) {
			hints.add(new ExitSigns.Hint("l13.0", new Vec3(-21.12, y277 + 2.35, 11.5), Direction.WEST, false, 120));
		}
		if (contains(x0, z0, -8, 3)) {
			hints.add(new ExitSigns.Hint("l13.235", new Vec3(-7.5, y277 + 2.35, 2.88), Direction.NORTH, false, 120));
			int y283 = Level13Plan.floorY(Level13Plan.storyForFloor(Band.HIGH, 283));
			hints.add(new ExitSigns.Hint("l13.275", new Vec3(-7.5, y283 + 2.35, 2.88), Direction.NORTH, false, 120));
		}
		if (contains(x0, z0, -12, 3)) {
			hints.add(new ExitSigns.Hint("l13.289", new Vec3(-11.5, y277 + 2.25, 2.88), Direction.NORTH, false, 130));
		}
		if (contains(x0, z0, -10, 8)) {
			hints.add(new ExitSigns.Hint("l13.157", new Vec3(-9.5, y277 + 1.05, 7.5), Direction.NORTH, true, 120));
		}
		// 277F Michael interview note at Cell (0, -1)
		if (contains(x0, z0, 3, -13)) {
			hints.add(new ExitSigns.Hint("l13.michael", new Vec3(2.88, y277 + 2.35, -12.5), Direction.WEST, false, 130));
		}
		// 1F downward stairs -> 70 / 208
		if (Level13Plan.bandAt(x0) == Band.GROUND && contains(x0, z0, bandX + 4, 5)) {
			hints.add(new ExitSigns.Hint("l13.70", new Vec3(bandX + 4.5, Level13Plan.FLOOR_BASE + 2.3, 4.5), Direction.SOUTH, false, 120));
		}
		// 290F upward stairs -> 280
		if (contains(x0, z0, 4, -20)) {
			int y290 = Level13Plan.floorY(Level13Plan.STORIES - 1);
			hints.add(new ExitSigns.Hint("l13.280", new Vec3(4.5, y290 + 2.3, -19.5), Direction.SOUTH, false, 120));
		}

		// Apartment & public-room plaques wherever Level13Blocks.APT_PLATE is actually present
		long seed = Level13ChunkGenerator.planSeed(level.getChunkSource().randomState());
		Band band = Level13Plan.bandAt(x0);
		for (int story = 0; story < Level13Plan.STORIES; story++) {
			int y = Level13Plan.floorY(story);
			int floor = band.floorNumber(story);
			for (int x = x0; x < x0 + 16; x++) {
				int cellX = Level13Plan.cellOf(x);
				int lx = Math.floorMod(x, Level13Plan.CELL);
				if (lx != 2 && lx != 14 && lx != 15) continue;
				int lcx = Level13Plan.localCellX(band, cellX * Level13Plan.CELL);
				for (int z = z0; z < z0 + 16; z++) {
					int cellZ = Level13Plan.cellOf(z);
					int lz = Math.floorMod(z, Level13Plan.CELL);
					boolean westPlaque = lx == 2 && (lz == 10 || lz == 14);
					boolean eastPlaque = lz == 2 && (lx == 14 || lx == 15);
					if (!westPlaque && !eastPlaque) continue;
					BlockState plaque = Level13ChunkGenerator.stateAt(seed, x, y + 2, z);
					if (!plaque.is(Level13Blocks.APT_PLATE)) continue;

					boolean east = eastPlaque;
					PublicSpace pub = Level13Plan.publicSpace(seed, cellX, cellZ, story, east);
					Vec3 pos = westPlaque
							? new Vec3(x + 0.86, y + 2.50, z + 0.50)
							: new Vec3(x + 0.50, y + 2.50, z + 0.86);
					Direction facing = westPlaque ? Direction.WEST : Direction.NORTH;
					if (pub == PublicSpace.NONE) {
						char letter = (lcx == 0 && cellZ == 0)
								? (east ? 'B' : 'A')
								: (char) ('A' + Math.floorMod(lcx * 5 + cellZ * 3 + (east ? 1 : 0), 26));
						hints.add(new ExitSigns.Hint("l13.apt_plate", pos, facing, false, 64, 0xEADBA8, List.of(floor + String.valueOf(letter), "")));
					} else {
						String key = switch (pub) {
							case LAUNDRY_ROOM -> "l13.pub_laundry";
							case ICE_VENDING_ALCOVE -> "l13.pub_ice";
							case JANITOR_CLOSET -> "l13.pub_janitor";
							case MAILBOX_LOBBY -> "l13.pub_mailbox";
							default -> "l13.apt_plate";
						};
						hints.add(new ExitSigns.Hint(key, pos, facing, false, 64, 0xD4D8DC, List.of(String.valueOf(floor))));
					}
				}
			}
		}
		return hints;
	}

	private static boolean contains(int chunkMinX, int chunkMinZ, int x, int z) {
		return x >= chunkMinX && x < chunkMinX + 16 && z >= chunkMinZ && z < chunkMinZ + 16;
	}
}
