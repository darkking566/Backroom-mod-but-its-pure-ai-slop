package dev.noclip.backrooms.level6;

import dev.noclip.backrooms.core.look.Look;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side 2A darkness perception for Level 6 ("Lights Out"):
 * <ul>
 *   <li>Tactile wall-feeling outline: when underground in Level 6, subtle cool-gray dust particles trace solid walls,
 *       pipes, barricades, and railings within {@value #TACTILE_REACH} blocks of the player so navigating in near-total
 *       darkness feels physical rather than frustrating.</li>
 *   <li>Sneaking floor-edge perception: crouching also traces floor drop-offs (catwalk edges / pits) and low floor
 *       obstacles within {@value #SNEAK_FLOOR_REACH} blocks.</li>
 *   <li>Lit-audit toggle wrapper for automated 1080p {@code *_lit_audit.png} captures.</li>
 * </ul>
 */
public final class Level6Client {
	public static final double TACTILE_REACH = 1.6;
	public static final double SNEAK_FLOOR_REACH = 1.8;
	private static final DustParticleOptions WALL_FEEL_DUST = new DustParticleOptions(0x7A8490, 0.42F);
	private static final DustParticleOptions EDGE_FEEL_DUST = new DustParticleOptions(0x9AA6B4, 0.36F);
	private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

	private Level6Client() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(Level6Client::tick);
		net.minecraft.client.renderer.entity.EntityRenderers.register(Level6Entities.IMITATOR, ImitatorRenderer::new);
		net.minecraft.client.renderer.entity.EntityRenderers.register(Level6Entities.PARANOID_SURVIVOR, ParanoidSurvivorRenderer::new);
	}

	public static void setLitAuditMode(boolean on) {
		Look.setLitAuditMode(on);
	}

	public static boolean isLitAuditMode() {
		return Look.isLitAuditMode();
	}

	private static void tick(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer player = client.player;
		if (level == null || player == null || player.isSpectator() || !Level6.is(level)) return;
		if (Look.isLitAuditMode()) return;
		if ((player.tickCount % 3) != 0) return;

		// Upper Tundra: cold breath vapor + intermittent blizzard snow squalls (B10)
		if (Level6Layout.tierAt(player.getBlockY()) == Level6Layout.Tier.UPPER) {
			tickUpperTundraWeather(level, player);
			return;
		}

		Vec3 torso = player.position().add(0.0, player.getBbHeight() * 0.58, 0.0);
		BlockPos origin = player.blockPosition();
		double maxDistSq = TACTILE_REACH * TACTILE_REACH;

		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				for (int dy = 0; dy <= 1; dy++) {
					BlockPos pos = origin.offset(dx, dy, dz);
					BlockState state = level.getBlockState(pos);
					if (state.isAir() || state.getCollisionShape(level, pos).isEmpty()) continue;
					for (Direction dir : HORIZONTAL) {
						BlockPos adj = pos.relative(dir);
						if (!level.getBlockState(adj).getCollisionShape(level, adj).isEmpty()) continue;
						double fx = pos.getX() + 0.5 + dir.getStepX() * 0.53;
						double fy = pos.getY() + 0.25 + level.getRandom().nextDouble() * 0.55;
						double fz = pos.getZ() + 0.5 + dir.getStepZ() * 0.53;
						if (torso.distanceToSqr(fx, fy, fz) <= maxDistSq) {
							level.addParticle(WALL_FEEL_DUST, fx, fy, fz, 0.0, 0.0, 0.0);
						}
					}
				}
			}
		}

		if (player.isShiftKeyDown()) {
			emitSneakFloorFeel(level, player, origin);
		}
		if (Level6Layout.tierAt(player.getBlockY()) == Level6Layout.Tier.LOWER) {
			emitCavernMoldSpores(level, origin);
		}
	}

	private static void emitCavernMoldSpores(ClientLevel level, BlockPos origin) {
		var rng = level.getRandom();
		for (int i = 0; i < 6; i++) {
			BlockPos p = origin.offset(rng.nextInt(11) - 5, rng.nextInt(5) - 2, rng.nextInt(11) - 5);
			var state = level.getBlockState(p);
			if (state.is(Level6Blocks.L6_GIANT_MOLD_CLUSTER)) {
				level.addParticle(ParticleTypes.MYCELIUM,
						p.getX() + rng.nextDouble(), p.getY() + 0.8 + rng.nextDouble() * 0.5, p.getZ() + rng.nextDouble(),
						(rng.nextDouble() - 0.5) * 0.02, 0.015, (rng.nextDouble() - 0.5) * 0.02);
			} else if (state.is(Level6Blocks.L6_SEAWATER_EXIT_DOOR)) {
				level.addParticle(ParticleTypes.SPLASH,
						p.getX() + rng.nextDouble(), p.getY() + 0.15, p.getZ() + rng.nextDouble(),
						-0.06, 0.04, (rng.nextDouble() - 0.5) * 0.04);
			}
		}
	}

	private static void tickUpperTundraWeather(ClientLevel level, LocalPlayer player) {
		var rng = level.getRandom();
		// Subtle cold breath vapor every ~1.8s (36 ticks)
		if ((player.tickCount % 36) == 0) {
			Vec3 look = player.getLookAngle();
			Vec3 mouth = player.getEyePosition().add(look.scale(0.35)).add(0.0, -0.14, 0.0);
			level.addParticle(ParticleTypes.CLOUD, mouth.x, mouth.y, mouth.z,
					look.x * 0.035, 0.012, look.z * 0.035);
		}
		// Horizontal driving snow squall particles during active tundra blizzard
		if (Level6Events.isBlizzardActive(level.getGameTime())) {
			for (int i = 0; i < 6; i++) {
				double sx = player.getX() + (rng.nextDouble() - 0.5) * 14.0;
				double sy = player.getY() + 0.5 + rng.nextDouble() * 5.0;
				double sz = player.getZ() + (rng.nextDouble() - 0.5) * 14.0;
				level.addParticle(ParticleTypes.SNOWFLAKE, sx, sy, sz, -0.18, -0.06, 0.08);
			}
		}
	}

	private static void emitSneakFloorFeel(ClientLevel level, LocalPlayer player, BlockPos origin) {
		Vec3 feet = player.position();
		double maxDistSq = SNEAK_FLOOR_REACH * SNEAK_FLOOR_REACH;
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				BlockPos floor = origin.offset(dx, -1, dz);
				BlockState floorState = level.getBlockState(floor);
				if (floorState.getCollisionShape(level, floor).isEmpty()) continue;
				// Trace drop-off edge beside empty air (catwalk gaps / pits)
				for (Direction dir : HORIZONTAL) {
					BlockPos drop = floor.relative(dir);
					if (!level.getBlockState(drop).getCollisionShape(level, drop).isEmpty()) continue;
					double ex = floor.getX() + 0.5 + dir.getStepX() * 0.48;
					double ey = floor.getY() + 1.04;
					double ez = floor.getZ() + 0.5 + dir.getStepZ() * 0.48;
					if (feet.distanceToSqr(ex, ey, ez) <= maxDistSq) {
						level.addParticle(EDGE_FEEL_DUST, ex, ey, ez, 0.0, 0.0, 0.0);
					}
				}
			}
		}
	}
}
