package dev.noclip.backrooms.level13;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.field.Evidence;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.core.story.Whispers;
import dev.noclip.backrooms.level13.Level13Plan.Band;
import dev.noclip.backrooms.level13.Level13Plan.Damage;
import dev.noclip.backrooms.level13.Level13Plan.RoomTheme;
import dev.noclip.backrooms.level13.Level13Plan.Zone;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ambient soundscapes, 10 canonical micro-events, 6 Evidence photography landmarks, and
 * 6 floor-specific Whispers for Level 13 (docs/5-樓層/019b-Level13-溫水煮青蛙.md 四.5, B10).
 */
public final class Level13Events {
	public record Landmark(String id, Vec3 pos, int value) {
	}

	public enum MicroEvent {
		KNOCK_BEHIND_WALL,
		VACANT_VANISHED_NOTE,
		FRIDGE_COMPRESSOR,
		TV_RERUN_REPEAT,
		OLD_ITEM_UNFAMILIAR,
		DIM_GREEN_FLICKER,
		ELEVATOR_EMPTY_CHIME,
		STAIRS_ABOVE_290F,
		YELLOW_WALL_STATIC,
		DISASTER_GROAN
	}

	public static final int WHISPER_COUNT = 6;
	public static final double LANDMARK_RANGE = 18.0;
	public static final double LANDMARK_DOT_MIN = 0.72;

	private static final int Y_277 = Level13Outpost.Y_277;
	private static final int Y_283 = Level13Outpost.Y_283;
	private static final int Y_144 = Level13Plan.floorY(4);

	public static final List<Landmark> LANDMARKS = List.of(
			new Landmark("l13_corridor_277f", new Vec3(1.5, Y_277 + 2.5, 16.0), 120),
			new Landmark("l13_dim_green_hall", new Vec3(Band.MID.anchorX() + 1.5, Y_144 + 2.5, 32.0), 135),
			new Landmark("l13_bntg_outpost", new Vec3(33.0, Y_283 + 2.0, 9.0), 150),
			new Landmark("l13_stocked_fridge", new Vec3(8.5, Y_283 + 2.0, 9.5), 125),
			new Landmark("l13_realliance_wall", new Vec3(5.5, Y_283 + 2.0, 10.0), 140),
			new Landmark("l13_michael_277f", new Vec3(7.0, Y_277 + 2.0, -12.0), 160)
	);

	private static final Map<UUID, Long> HUM_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> EVENT_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> HIGH_APATHY_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> LAST_RERUN_IDX = ServerState.track(new HashMap<>());
	private static final Map<UUID, Boolean> RERUN_REPEAT_NEXT = ServerState.track(new HashMap<>());

	private static final class Sounds {
		static final SoundEvent CORRIDOR_HUM = sound("l13_corridor_hum");
		static final SoundEvent APARTMENT_AMBIENCE = sound("l13_apartment_ambience");
		static final SoundEvent FRIDGE_HUM = sound("l13_fridge_hum");
		static final SoundEvent KNOCK_MUFFLED = sound("l13_knock_muffled");
		static final SoundEvent TV_STATIC = sound("l13_tv_static");
		static final SoundEvent ELEVATOR_BELL = sound("l13_elevator_bell");
		static final SoundEvent ELEVATOR_MOVE = sound("l13_elevator_move");
		static final SoundEvent YELLOW_BUZZ = sound("l13_yellow_buzz");
		static final SoundEvent GROAN = sound("l13_groan");
		static final SoundEvent FOOTSTEPS_ABOVE = sound("l13_footsteps_above");

		static void init() {
		}
	}

	static SoundEvent elevatorBellSound() {
		return Sounds.ELEVATOR_BELL;
	}

	static SoundEvent elevatorMoveSound() {
		return Sounds.ELEVATOR_MOVE;
	}

	static SoundEvent knockMuffledSound() {
		return Sounds.KNOCK_MUFFLED;
	}

	static SoundEvent tvStaticSound() {
		return Sounds.TV_STATIC;
	}

	private Level13Events() {
	}

	private static SoundEvent sound(String path) {
		Identifier id = BackroomsMod.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void register() {
		Sounds.init();
		Whispers.ownLines(Level13.KEY, WHISPER_COUNT);
		Evidence.registerSceneSpot(Level13Events::sceneSpot);
		PlayerTicks.register(Level13Events::tick);
	}

	public static @Nullable Landmark matchLandmark(Vec3 eye, Vec3 look) {
		double lenSq = look.lengthSqr();
		if (lenSq < 1e-6) return null;
		Vec3 dir = look.scale(1.0 / Math.sqrt(lenSq));
		Landmark best = null;
		double bestDist = Double.MAX_VALUE;
		for (Landmark lm : LANDMARKS) {
			Vec3 to = lm.pos().subtract(eye);
			double dist = to.length();
			if (dist > LANDMARK_RANGE || dist < 1e-4) continue;
			if (to.scale(1.0 / dist).dot(dir) >= LANDMARK_DOT_MIN && dist < bestDist) {
				best = lm;
				bestDist = dist;
			}
		}
		return best;
	}

	public static Evidence.@Nullable Spot sceneSpot(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 look) {
		if (!Level13.is(level)) return null;
		Landmark lm = matchLandmark(eye, look);
		return lm == null ? null : new Evidence.Spot(lm.id(), lm.value(), eye.distanceTo(lm.pos()));
	}

	public static MicroEvent pickMicroEvent(Band band, int story, Zone zone, RoomTheme theme, Damage damage,
			boolean dimGreen, boolean nearYellowWall, boolean nearTv, boolean carryingSnack, double apathy, long salt) {
		if (nearYellowWall) return MicroEvent.YELLOW_WALL_STATIC;
		if (nearTv && (salt & 1L) == 0L) return MicroEvent.TV_RERUN_REPEAT;
		if (band == Band.HIGH && story == Level13Plan.STORIES - 1 && zone == Zone.STAIRWELL) {
			return MicroEvent.STAIRS_ABOVE_290F;
		}
		if (zone == Zone.ELEVATOR) return MicroEvent.ELEVATOR_EMPTY_CHIME;
		if (dimGreen) return MicroEvent.DIM_GREEN_FLICKER;
		if (damage != Damage.INTACT || band == Band.MID) return MicroEvent.DISASTER_GROAN;
		if (carryingSnack && apathy >= 45.0 && Math.floorMod(salt, 3) == 0) {
			return MicroEvent.OLD_ITEM_UNFAMILIAR;
		}
		if (zone == Zone.WEST_APT || zone == Zone.EAST_APT) {
			int pick = Math.floorMod(salt, 3);
			if (pick == 0) return MicroEvent.FRIDGE_COMPRESSOR;
			if (pick == 1) return theme == RoomTheme.VACANT ? MicroEvent.VACANT_VANISHED_NOTE : MicroEvent.KNOCK_BEHIND_WALL;
			return MicroEvent.TV_RERUN_REPEAT;
		}
		return (salt & 1L) == 0L ? MicroEvent.KNOCK_BEHIND_WALL : MicroEvent.ELEVATOR_EMPTY_CHIME;
	}

	public static void triggerMicroEvent(ServerPlayer player, ServerLevel level, MicroEvent event) {
		BlockPos at = player.blockPosition();
		switch (event) {
			case KNOCK_BEHIND_WALL -> level.playSound(null, at.east(3), Sounds.KNOCK_MUFFLED, SoundSource.AMBIENT, 0.7F, 1.0F);
			case VACANT_VANISHED_NOTE -> level.playSound(null, at, Sounds.APARTMENT_AMBIENCE, SoundSource.AMBIENT, 0.35F, 0.9F);
			case FRIDGE_COMPRESSOR -> level.playSound(null, at, Sounds.FRIDGE_HUM, SoundSource.BLOCKS, 0.55F, 1.0F);
			case TV_RERUN_REPEAT -> level.playSound(null, at, Sounds.TV_STATIC, SoundSource.BLOCKS, 0.55F, 1.0F);
			case OLD_ITEM_UNFAMILIAR -> level.playSound(null, at, Sounds.CORRIDOR_HUM, SoundSource.AMBIENT, 0.3F, 0.75F);
			case DIM_GREEN_FLICKER -> level.playSound(null, at.above(2), Sounds.CORRIDOR_HUM, SoundSource.AMBIENT, 0.5F, 0.68F);
			case ELEVATOR_EMPTY_CHIME -> level.playSound(null, at.north(4), Sounds.ELEVATOR_BELL, SoundSource.BLOCKS, 0.65F, 0.95F);
			case STAIRS_ABOVE_290F -> level.playSound(null, at.above(4), Sounds.FOOTSTEPS_ABOVE, SoundSource.AMBIENT, 0.75F, 1.0F);
			case YELLOW_WALL_STATIC -> level.playSound(null, at, Sounds.YELLOW_BUZZ, SoundSource.BLOCKS, 0.65F, 1.0F);
			case DISASTER_GROAN -> {
				level.playSound(null, at.above(2), Sounds.GROAN, SoundSource.AMBIENT, 0.75F, 0.9F);
				level.sendParticles(ParticleTypes.ASH, player.getX(), player.getY() + 2.5, player.getZ(), 10, 1.5, 0.4, 1.5, 0.01);
			}
		}
		if (!player.isCreative() && !player.isSpectator() && (event == MicroEvent.DISASTER_GROAN || event == MicroEvent.STAIRS_ABOVE_290F)) {
			PlayerRpg.drainSanity(player, 1.5F);
		}
		player.sendSystemMessage(Component.translatable("event.noclip_backrooms.l13." + event.name().toLowerCase(Locale.ROOT))
				.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}

	private static void tick(ServerPlayer player) {
		if (player.tickCount % 40 != 0 || !(player.level() instanceof ServerLevel level) || !Level13.is(level)) return;
		long now = level.getGameTime();
		BlockPos pos = player.blockPosition();
		int lx = Math.floorMod(pos.getX(), Level13Plan.CELL);
		int lz = Math.floorMod(pos.getZ(), Level13Plan.CELL);
		Zone zone = Level13Plan.zoneAt(lx, lz);
		if (now - HUM_CD.getOrDefault(player.getUUID(), -9999L) >= 360L) {
			HUM_CD.put(player.getUUID(), now);
			boolean inApt = zone == Zone.WEST_APT || zone == Zone.EAST_APT;
			level.playSound(null, pos, inApt ? Sounds.APARTMENT_AMBIENCE : Sounds.CORRIDOR_HUM,
					SoundSource.AMBIENT, inApt ? 0.20F : 0.22F, inApt ? 0.98F : 0.95F);
		}
		if (player.isCreative() || player.isSpectator()) return;
		if (Level13Apathy.get(player) >= 65.0 && (zone == Zone.WEST_APT || zone == Zone.EAST_APT)) {
			triggerHighApathyAnomaly(level, player, false);
		}
		if (now - EVENT_CD.getOrDefault(player.getUUID(), -9999L) < 1000L) return;
		EVENT_CD.put(player.getUUID(), now);

		Band band = Level13Plan.bandAt(pos.getX());
		int story = Level13Plan.storyFromY(pos.getY());
		int cellX = Level13Plan.cellOf(pos.getX());
		int cellZ = Level13Plan.cellOf(pos.getZ());
		long seed = Level13ChunkGenerator.planSeed(level.getChunkSource().randomState());

		RoomTheme theme = Level13Plan.roomTheme(seed, cellX, cellZ, story, zone == Zone.EAST_APT);
		Damage dmg = Level13Plan.cellDamage(seed, cellX, cellZ, story);
		boolean dimGreen = Level13Plan.isDimGreenCorridor(seed, cellX, cellZ, story);
		boolean nearYellow = nearBlock(level, pos, Level13Blocks.WALL_YELLOW_DEEP);
		boolean nearTv = nearBlock(level, pos, Level13Blocks.TV);
		boolean carryingSnack = player.getInventory().contains(st -> st.is(Level13Items.MICROWAVE_MEAL)
				|| st.is(Level13Items.RETRO_COLA) || st.is(Level13Items.MINI_ORANGE_JUICE));

		MicroEvent chosen = pickMicroEvent(band, story, zone, theme, dmg, dimGreen, nearYellow, nearTv,
				carryingSnack, Level13Apathy.get(player), now ^ pos.asLong());
		triggerMicroEvent(player, level, chosen);
	}

	/**
	 * High-apathy footnotes 3 & 4 (Level 13 >= 65 apathy inside an apartment): quietly swaps a
	 * non-critical clutter prop behind the player's gaze and replays a verbatim TV rerun line.
	 */
	static boolean triggerHighApathyAnomaly(ServerLevel level, ServerPlayer player, boolean ignoreCooldown) {
		if (!Level13.is(level) || Level13Apathy.get(player) < 65.0) return false;
		BlockPos center = player.blockPosition();
		if (Level13Outpost.inHub(center)) return false;
		Zone pZone = Level13Plan.zoneAt(Math.floorMod(center.getX(), Level13Plan.CELL), Math.floorMod(center.getZ(), Level13Plan.CELL));
		if (pZone != Zone.WEST_APT && pZone != Zone.EAST_APT) return false;

		long now = level.getGameTime();
		UUID id = player.getUUID();
		if (!ignoreCooldown && now - HIGH_APATHY_CD.getOrDefault(id, -9999L) < 600L) {
			return false;
		}
		HIGH_APATHY_CD.put(id, now);

		Vec3 look = player.getLookAngle();
		double hLen = Math.hypot(look.x, look.z);
		double lxDir = hLen > 1e-4 ? look.x / hLen : 0.0;
		double lzDir = hLen > 1e-4 ? look.z / hLen : 1.0;

		boolean swapped = false;
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-6, -1, -6), center.offset(6, 1, 6))) {
			if (Level13Outpost.inHub(p)) continue;
			double dx = p.getX() + 0.5 - player.getX();
			double dz = p.getZ() + 0.5 - player.getZ();
			double dist = Math.hypot(dx, dz);
			if (dist < 2.0) continue;
			if ((dx * lxDir + dz * lzDir) / dist >= -0.15) continue; // must lie behind look vector

			Zone pz = Level13Plan.zoneAt(Math.floorMod(p.getX(), Level13Plan.CELL), Math.floorMod(p.getZ(), Level13Plan.CELL));
			if (pz != Zone.WEST_APT && pz != Zone.EAST_APT) continue;

			net.minecraft.world.level.block.state.BlockState cur = level.getBlockState(p);
			net.minecraft.world.level.block.state.BlockState next = swapClutterProp(cur);
			if (next != null) {
				level.setBlock(p, next, net.minecraft.world.level.block.Block.UPDATE_ALL);
				swapped = true;
				break;
			}
		}

		BlockPos bestTv = null;
		double bestTvDist = Double.MAX_VALUE;
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-7, -1, -7), center.offset(7, 1, 7))) {
			if (level.getBlockState(p).is(Level13Blocks.TV)) {
				double d = p.distSqr(center);
				if (d < bestTvDist) {
					bestTvDist = d;
					bestTv = p.immutable();
				}
			}
		}
		boolean tvFound = bestTv != null;
		if (bestTv != null) {
			net.minecraft.world.level.block.state.BlockState st = level.getBlockState(bestTv);
			if (!st.getValue(Level13TvBlock.ON)) {
				level.setBlock(bestTv, st.setValue(Level13TvBlock.ON, true), net.minecraft.world.level.block.Block.UPDATE_ALL);
			}
			level.playSound(null, bestTv, Sounds.TV_STATIC, SoundSource.BLOCKS, 0.65F, 1.0F);
		}
		if (!swapped && !tvFound) return false;

		if (tvFound) {
			boolean repeat = RERUN_REPEAT_NEXT.getOrDefault(id, false);
			int lineIdx = repeat ? LAST_RERUN_IDX.getOrDefault(id, 0) : (LAST_RERUN_IDX.getOrDefault(id, -1) + 1) % 3;
			LAST_RERUN_IDX.put(id, lineIdx);
			RERUN_REPEAT_NEXT.put(id, !repeat);
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.tv_verbatim." + lineIdx)
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
		if (swapped) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l13.apathy_prop_shifted")
					.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
		}
		return true;
	}

	private static net.minecraft.world.level.block.state.@Nullable BlockState swapClutterProp(
			net.minecraft.world.level.block.state.BlockState state) {
		net.minecraft.core.Direction facing = state.hasProperty(Level13PropBlock.FACING)
				? state.getValue(Level13PropBlock.FACING)
				: net.minecraft.core.Direction.NORTH;
		if (state.is(Level13Blocks.TIPPED_CUP)) {
			return Level13Blocks.MEAL_CLUTTER.defaultBlockState().setValue(Level13PropBlock.FACING, facing);
		}
		if (state.is(Level13Blocks.MEAL_CLUTTER)) {
			return Level13Blocks.OLD_BOOKS_STACK.defaultBlockState().setValue(Level13PropBlock.FACING, facing);
		}
		if (state.is(Level13Blocks.OLD_BOOKS_STACK)) {
			return Level13Blocks.MOVING_BOX_CLOSED.defaultBlockState().setValue(Level13PropBlock.FACING, facing);
		}
		if (state.is(Level13Blocks.MOVING_BOX_CLOSED) || state.is(Level13Blocks.MOVING_BOX_OPEN)
				|| state.is(Level13Blocks.FLOOR_SHOES)) {
			return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
		}
		return null;
	}

	private static boolean nearBlock(ServerLevel level, BlockPos center, net.minecraft.world.level.block.Block target) {
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-4, -1, -4), center.offset(4, 2, 4))) {
			if (level.getBlockState(p).is(target)) return true;
		}
		return false;
	}
}
