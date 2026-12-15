package dev.noclip.backrooms.level4;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.level4.Level4Plan.ZoneKind;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Subtle cross-space micro-anomalies and quiet office atmosphere for Level 4 Phase 4:
 * phantom restroom faucet flow, out-of-sight whiteboard rewrites, executive lamp toggles,
 * phantom archive shredder noise, and muffled wall-clock ticks.
 */
final class Level4OfficeEvents {
	private static final Map<UUID, Integer> NEXT_OFFICE_ANOMALY = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> NEXT_CLOCK_CHIME = ServerState.track(new HashMap<>());

	private Level4OfficeEvents() {
	}

	static void tickPlayer(ServerLevel level, ServerPlayer sp, long seed, int now,
			boolean inAtriumZero, boolean frozenSilence) {
		if (inAtriumZero || frozenSilence || sp.isCreative() || sp.isSpectator()) return;
		if (now % 40 != 0) return;

		RandomSource rng = level.getRandom();
		if (now >= NEXT_CLOCK_CHIME.computeIfAbsent(sp.getUUID(), k -> now + 20 * 45)) {
			BlockPos clock = findAtHeight(level, sp.blockPosition(), Level4Blocks.OFFICE_WALL_CLOCK,
					Level4ChunkGenerator.FLOOR_Y + 3, 10);
			if (clock != null) {
				NEXT_CLOCK_CHIME.put(sp.getUUID(), now + 20 * (75 + rng.nextInt(45)));
				level.playSound(null, clock, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.AMBIENT, 0.22F, 0.62F);
			} else {
				NEXT_CLOCK_CHIME.put(sp.getUUID(), now + 20 * 20);
			}
		}

		if (now < NEXT_OFFICE_ANOMALY.computeIfAbsent(sp.getUUID(), k -> now + 20 * 60)) return;

		ZoneKind zone = Level4Layout.tile(seed, sp.getBlockX(), sp.getBlockZ()).zone();
		BlockPos fired = switch (zone) {
			case RESTROOM -> rng.nextInt(100) < 18 ? tryPhantomFaucet(level, sp, sp.blockPosition(), 10) : null;
			case MEETING_ROOM -> rng.nextInt(100) < 18 ? tryWhiteboardShift(level, sp, sp.blockPosition(), 10, true) : null;
			case MANAGER_OFFICE -> rng.nextInt(100) < 16 ? tryExecutiveLampFlicker(level, sp, sp.blockPosition(), 10) : null;
			case ARCHIVE_ROOM -> rng.nextInt(100) < 16 ? tryPhantomShredder(level, sp, sp.blockPosition(), 10) : null;
			default -> null;
		};
		NEXT_OFFICE_ANOMALY.put(sp.getUUID(), now + (fired != null ? 20 * (120 + rng.nextInt(60)) : 20 * 20));
	}

	static BlockPos tryPhantomFaucet(ServerLevel level, ServerPlayer sp, BlockPos around, int radius) {
		BlockPos found = findMatchingAtHeight(level, around, Level4Blocks.OFFICE_SINK_VANITY,
				Level4ChunkGenerator.FLOOR_Y + 1, radius,
				st -> !st.getValue(Level4OfficeBlocks.RUNNING));
		if (found == null) return null;
		BlockState st = level.getBlockState(found);
		level.setBlock(found, st.setValue(Level4OfficeBlocks.RUNNING, true), 3);
		level.playSound(null, found, Level4Sounds.WATER_FILL, SoundSource.BLOCKS, 0.50F, 1.05F);
		sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.anomaly_faucet"));
		return found;
	}

	static BlockPos tryWhiteboardShift(ServerLevel level, ServerPlayer sp, BlockPos around, int radius,
			boolean requireLookingAway) {
		Vec3 look = sp.getLookAngle();
		double lh = Math.hypot(look.x, look.z);
		BlockPos found = findMatchingAtHeight(level, around, Level4Blocks.OFFICE_WHITEBOARD,
				Level4ChunkGenerator.FLOOR_Y + 2, radius, st -> {
					int s = st.getValue(Level4OfficeBlocks.STYLE);
					return s == 0 || s == 1;
				});
		if (found == null) return null;
		if (requireLookingAway && lh > 1.0E-4) {
			double dx = found.getX() + 0.5 - sp.getX();
			double dz = found.getZ() + 0.5 - sp.getZ();
			double dh = Math.hypot(dx, dz);
			if (dh > 1.0E-4) {
				double dot = (look.x * dx + look.z * dz) / (lh * dh);
				if (dot >= -0.25) return null;
			}
		}
		BlockState center = level.getBlockState(found);
		Direction facing = center.getValue(Level4OfficeBlocks.FACING);
		int newStyle = center.getValue(Level4OfficeBlocks.STYLE) == 0 ? 2 : 3;
		Direction lateral = facing.getClockWise();
		for (int step = -2; step <= 2; step++) {
			BlockPos cur = found.relative(lateral, step);
			if (!level.isLoaded(cur)) continue;
			BlockState cs = level.getBlockState(cur);
			if (cs.is(Level4Blocks.OFFICE_WHITEBOARD) && cs.getValue(Level4OfficeBlocks.FACING) == facing) {
				level.setBlock(cur, cs.setValue(Level4OfficeBlocks.STYLE, newStyle), 3);
			}
		}
		level.playSound(null, found, SoundEvents.CALCITE_PLACE, SoundSource.BLOCKS, 0.30F, 1.15F);
		sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.anomaly_whiteboard"));
		return found;
	}

	static BlockPos tryExecutiveLampFlicker(ServerLevel level, ServerPlayer sp, BlockPos around, int radius) {
		BlockPos found = findAtHeight(level, around, Level4Blocks.OFFICE_DESK_LAMP,
				Level4ChunkGenerator.FLOOR_Y + 2, radius);
		if (found == null) return null;
		BlockState st = level.getBlockState(found);
		boolean nowLit = !st.getValue(Level4OfficeBlocks.LIT);
		level.setBlock(found, st.setValue(Level4OfficeBlocks.LIT, nowLit), 3);
		level.playSound(null, found, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.40F, 0.95F);
		sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.anomaly_lamp"));
		return found;
	}

	static BlockPos tryPhantomShredder(ServerLevel level, ServerPlayer sp, BlockPos around, int radius) {
		BlockPos found = findAtHeight(level, around, Level4Blocks.OFFICE_PAPER_SHREDDER,
				Level4ChunkGenerator.FLOOR_Y + 1, radius);
		if (found == null) return null;
		level.playSound(null, found, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.28F, 1.4F);
		sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level4.office.anomaly_shredder"));
		return found;
	}

	private static BlockPos findAtHeight(ServerLevel level, BlockPos around, Block target, int y, int r) {
		return findMatchingAtHeight(level, around, target, y, r, st -> true);
	}

	private static BlockPos findMatchingAtHeight(ServerLevel level, BlockPos around, Block target, int y, int r,
			java.util.function.Predicate<BlockState> pred) {
		BlockPos best = null;
		int bestDist = Integer.MAX_VALUE;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				pos.set(around.getX() + dx, y, around.getZ() + dz);
				if (!level.isLoaded(pos)) continue;
				BlockState st = level.getBlockState(pos);
				if (!st.is(target) || !pred.test(st)) continue;
				int d2 = dx * dx + dz * dz;
				if (d2 < bestDist) {
					bestDist = d2;
					best = pos.immutable();
				}
			}
		}
		return best;
	}
}
