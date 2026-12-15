package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.core.PlanNoise;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.NavJam;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.gravity.GravityZones;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.level11.L11.Mat;
import dev.noclip.backrooms.level11.Level11Layout.Cell;
import dev.noclip.backrooms.level11.Level11Layout.Ring;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import static dev.noclip.backrooms.level11.Level11Layout.GROUND;
import static dev.noclip.backrooms.level11.Level11Layout.ROOF_LIMIT;

/**
 * Fandom's dead-city belt (B22, 主檔第四節 8): beyond 3,000 blocks from the capital, no people or entities live;
 * foreign plants wither in 2–4 minutes; long stays expose players to air pollution; beyond 3,800 blocks compasses,
 * maps and mapping beacons fail; occasional blocks carry local gravity anomalies; 1-block gaps between buildings
 * act as the narrow-gap exit to Level 12; traffic lights blink sporadically and phantom footsteps sound behind you.
 */
public final class Level11DeadCity {
	public static final int LOST_DEPTH = 800;
	static int witherTicks = 2400;
	static int pollutionSeconds = 600;

	private static final Map<GlobalPos, Long> PLANTS = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> PLANT_DROPS = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> DEAD_SECONDS = ServerState.track(new HashMap<>());

	private Level11DeadCity() {
	}

	static void register() {
		GravityZones.registerField(Level11.KEY, Level11DeadCity::gravityAt, Level11ExitWatch::seed);
		// maps stop drawing and mapping beacons refuse (compasses already spin: the world's spawn is not in Level 11)
		NavJam.register((level, pos) -> Level11.is(level) && isLost(pos.getX(), pos.getZ()));
		PlayerTicks.register(Level11DeadCity::tick);
	}

	// --- pure rules (unit-testable) ---------------------------------------------------------------------------------

	public static boolean isDead(int x, int z) {
		return Level11Layout.ring(x, z) == Ring.DEAD;
	}

	public static boolean isLost(int x, int z) {
		return Math.hypot(x, z) >= Level11Layout.DEAD_R + LOST_DEPTH;
	}

	/** Local gravity anomalies in ~8% of dead-city cells (never on the F06 highway or scene cells). */
	public static GravityZones.@Nullable Zone gravityAt(long seed, int x, int y, int z) {
		if (!isDead(x, z)) return null;
		Cell cell = Level11Layout.cellAt(seed, x, z);
		if ((cell.i() == 0 && cell.j() >= 48) || Level11Scenes.isSceneCell(cell.i(), cell.j())) return null;
		if (PlanNoise.unit(seed, cell.i(), cell.j(), 951) >= 0.08) return null;
		int pick = PlanNoise.below(seed, cell.i(), cell.j(), 952, 4);
		Direction dir = switch (pick) {
			case 2 -> Direction.EAST;
			case 3 -> Direction.WEST;
			default -> Direction.DOWN;
		};
		float strength = switch (pick) {
			case 0 -> 0.35F;
			case 1 -> 1.75F;
			default -> 0.55F;
		};
		int id = (cell.i() * 73856093) ^ (cell.j() * 19349663) ^ 0x11D3AD;
		AABB box = new AABB(cell.x0(), GROUND - 1, cell.z0(), cell.x1() + 1, ROOF_LIMIT, cell.z1() + 1);
		return new GravityZones.Zone(id, box, dir, strength, false);
	}

	/** A 1-block gap squeezed between two dead-city buildings at street level (Fandom Level 12 exit). */
	public static boolean isNarrowGap(long seed, int x, int y, int z) {
		if (!isDead(x, z) || y < GROUND + 1 || y > GROUND + 3) return false;
		if (Level11Layout.buildingAt(seed, x, z) != null) return false;
		boolean ew = Level11Layout.buildingAt(seed, x - 1, z) != null && Level11Layout.buildingAt(seed, x + 1, z) != null;
		boolean ns = Level11Layout.buildingAt(seed, x, z - 1) != null && Level11Layout.buildingAt(seed, x, z + 1) != null;
		return ew || ns;
	}

	// --- runtime ----------------------------------------------------------------------------------------------------

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level11.is(level)) return;
		int px = player.getBlockX(), pz = player.getBlockZ();
		long now = level.getGameTime();
		if (!isDead(px, pz)) {
			if (now % 20 == 0) DEAD_SECONDS.remove(player.getUUID());
			return;
		}
		if (now % 20 == 0) {
			witherPlants(level, player, now);
			pollution(level, player);
		}
		if (now % 100 == 0 && isLost(px, pz) && holdsNavItem(player)) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l11.dead.lost_bearing").withStyle(ChatFormatting.GRAY));
		}
		if (now % 120 == 0) {
			ambience(level, player);
		}
	}

	private static boolean holdsNavItem(ServerPlayer player) {
		ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
		return isNavItem(main) || isNavItem(off);
	}

	private static boolean isNavItem(ItemStack stack) {
		return stack.is(Items.COMPASS) || stack.is(Items.MAP) || stack.is(Items.FILLED_MAP);
	}

	static boolean isForeignPlant(BlockState state) {
		if (state.getBlock() instanceof Level11PlantBlock) return false;
		return state.getBlock() instanceof VegetationBlock
				|| state.is(BlockTags.SMALL_FLOWERS) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.CROPS)
				|| state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN);
	}

	static boolean isForeignPlantItem(ItemStack stack) {
		if (stack.isEmpty()) return false;
		if (stack.is(Items.WHEAT_SEEDS) || stack.is(Items.SHORT_GRASS) || stack.is(Items.FERN)) return true;
		return stack.getItem() instanceof BlockItem bi && isForeignPlant(bi.getBlock().defaultBlockState());
	}

	static void witherPlants(ServerLevel level, ServerPlayer player, long now) {
		BlockPos center = player.blockPosition();
		Block dry = Level11Blocks.block(Mat.DRY_SHRUB);
		for (int dx = -8; dx <= 8; dx++) {
			for (int dy = -3; dy <= 3; dy++) {
				for (int dz = -8; dz <= 8; dz++) {
					BlockPos pos = center.offset(dx, dy, dz);
					if (!level.isLoaded(pos)) continue;
					BlockState st = level.getBlockState(pos);
					if (!isForeignPlant(st)) continue;
					GlobalPos gp = GlobalPos.of(level.dimension(), pos.immutable());
					long due = PLANTS.computeIfAbsent(gp, k -> now + witherTicks);
					if (now >= due) {
						PLANTS.remove(gp);
						level.setBlock(pos, dry.defaultBlockState(), Block.UPDATE_ALL);
						level.sendParticles(ParticleTypes.ASH, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 8, 0.25, 0.25, 0.25, 0.02);
					}
				}
			}
		}
		for (Iterator<Map.Entry<GlobalPos, Long>> it = PLANTS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<GlobalPos, Long> e = it.next();
			if (now - e.getValue() > 6000) it.remove();
		}
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(12),
				e -> e.isAlive() && isForeignPlantItem(e.getItem()))) {
			long due = PLANT_DROPS.computeIfAbsent(item.getUUID(), k -> now + witherTicks);
			if (now >= due) {
				PLANT_DROPS.remove(item.getUUID());
				item.setItem(new ItemStack(Items.STICK, item.getItem().getCount()));
				level.sendParticles(ParticleTypes.ASH, item.getX(), item.getY() + 0.2, item.getZ(), 6, 0.15, 0.15, 0.15, 0.01);
			}
		}
	}

	static void pollution(ServerLevel level, ServerPlayer player) {
		if (player.isCreative() || player.isSpectator()) return;
		int s = DEAD_SECONDS.merge(player.getUUID(), 1, Integer::sum);
		if (s < pollutionSeconds) return;
		if ((s - pollutionSeconds) % 5 == 0) PlayerRpg.drainSanity(player, 0.4F);
		if (s == pollutionSeconds || (s - pollutionSeconds) % 30 == 0) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l11.dead.pollution")
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 0.5F, 0.7F);
		}
	}

	private static void ambience(ServerLevel level, ServerPlayer player) {
		Vec3 look = player.getLookAngle();
		BlockPos behind = BlockPos.containing(player.getX() - look.x * 4.5, player.getY(), player.getZ() - look.z * 4.5);
		if (level.getRandom().nextDouble() < 0.45) {
			level.playSound(null, behind, SoundEvents.STONE_STEP, SoundSource.AMBIENT, 0.35F, 0.75F);
		} else {
			level.playSound(null, player.blockPosition().offset(10, 4, -8), SoundEvents.IRON_DOOR_CLOSE, SoundSource.AMBIENT, 0.25F, 0.45F);
		}
		// Blinking dead-city traffic lights
		Block tl = Level11Blocks.block(Mat.TRAFFIC_LIGHT);
		BlockPos p0 = player.blockPosition();
		for (int dx = -18; dx <= 18; dx += 2) {
			for (int dz = -18; dz <= 18; dz += 2) {
				BlockPos at = new BlockPos(p0.getX() + dx, GROUND + 5, p0.getZ() + dz);
				if (level.isLoaded(at) && level.getBlockState(at).is(tl) && level.getRandom().nextBoolean()) {
					int col = level.getRandom().nextBoolean() ? 0xE03020 : 0xD8B020;
					level.sendParticles(new DustParticleOptions(col, 1.2F), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5,
							3, 0.2, 0.3, 0.2, 0.01);
				}
			}
		}
	}
}
