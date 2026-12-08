package dev.noclip.backrooms.level7;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import dev.noclip.backrooms.core.field.Evidence;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * B22 the Sunken Colossus at run time: its 12 photo spots (core.field.Evidence asks here), the whispers when a player
 * has photographed half and then all of them, the drain valve (micro-event #08) and {@code /backrooms l7ship}.
 */
public final class Level7Ship {
	/** What a photo of one of the wreck's spots is worth (before the close-up bonus). */
	public static final int SPOT_VALUE = 140;
	/** Which of the 12 spots this player has photographed (bit i = ZONES[i]). */
	public static final AttachmentType<Integer> PHOTOGRAPHED = AttachmentRegistry.create(Level7.id("l7_ship_photographed"),
			builder -> builder.persistent(Codec.INT).copyOnDeath());

	private Level7Ship() {
	}

	static void register() {
		Evidence.registerSceneSpot(Level7Ship::spot);
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(Commands.literal("backrooms")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("l7ship").executes(Level7Ship::go))));
	}

	static long seed(ServerLevel level) {
		return Level7ChunkGenerator.planSeed(level.getChunkSource().randomState());
	}

	/** The wreck spot in frame: requires looking toward the zone's focal subject before the line hits an obstacle. */
	public static Evidence.@Nullable Spot spot(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 look) {
		if (!Level7.is(level) || look.lengthSqr() < 1.0E-6) return null;
		long seed = seed(level);
		Vec3 dir = look.normalize();
		Vec3 end = eye.add(dir.scale(28));
		double reach = level.clip(new ClipContext(eye, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getLocation().distanceTo(eye) + 1;
		for (double d = 0; d <= reach; d += 1) {
			Vec3 p = eye.add(dir.scale(d));
			int rx = Level7Layout.regionCoord(BlockPos.containing(p).getX()), rz = Level7Layout.regionCoord(BlockPos.containing(p).getZ());
			if (!Level7Shipwreck.isShipwreckRegion(seed, rx, rz)) continue;
			Vec3 localEye = new Vec3(eye.x - rx * Level7Layout.REGION_SIZE, eye.y, eye.z - rz * Level7Layout.REGION_SIZE);
			var zone = Level7Shipwreck.zone(p.x - rx * Level7Layout.REGION_SIZE, p.y, p.z - rz * Level7Layout.REGION_SIZE);
			if (zone == null || !zone.aimedAt(localEye, dir, reach)) continue;
			mark(player, Level7Shipwreck.ZONES.indexOf(zone));
			return new Evidence.Spot(zone.id(), SPOT_VALUE, d);
		}
		return null;
	}

	/** Counts a spot as photographed; at 6 and at all 12 the deep says something. */
	static void mark(ServerPlayer player, int index) {
		int before = player.getAttachedOrElse(PHOTOGRAPHED, 0), after = before | 1 << index;
		if (after == before) return;
		player.setAttached(PHOTOGRAPHED, after);
		int count = Integer.bitCount(after);
		if (count == 6 || count == Level7Shipwreck.ZONES.size()) {
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l7_ship." + (count == 6 ? "half" : "all"))
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
	}

	/** #08: the engine room's lower deck (under the first grating) runs dry, or fills again. False when not in a wreck room. */
	public static boolean drain(ServerLevel level, BlockPos valve, boolean dry) {
		int lx = Level7Layout.localCoord(valve.getX()), lz = Level7Layout.localCoord(valve.getZ());
		var room = Level7Shipwreck.room(lx, valve.getY(), lz);
		if (room == null) return false;
		int x0 = valve.getX() - lx, z0 = valve.getZ() - lz;
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int x = room.minX() + 1; x < room.maxX(); x++) {
			for (int y = room.minY() + 1; y < Level7Shipwreck.ENGINE_GRATE_Y; y++) {
				for (int z = room.minZ() + 1; z < room.maxZ(); z++) {
					at.set(x0 + x, y, z0 + z);
					BlockState s = level.getBlockState(at);
					// clients only: no neighbour updates, so the water round the sealed deck never starts to flow in
					if (dry ? s.is(Blocks.WATER) : s.isAir()) {
						level.setBlock(at, (dry ? Blocks.AIR : Blocks.WATER).defaultBlockState(), Block.UPDATE_CLIENTS);
					} else if (s.hasProperty(BlockStateProperties.WATERLOGGED) && s.getValue(BlockStateProperties.WATERLOGGED) == dry) {
						level.setBlock(at, s.setValue(BlockStateProperties.WATERLOGGED, !dry), Block.UPDATE_CLIENTS);
					}
				}
			}
		}
		return true;
	}

	private static int go(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ServerLevel level = Level7.open(ctx.getSource().getServer());
		if (level == null) return 0;
		int[] r = Level7Shipwreck.nearest(seed(level));
		if (r == null) return 0;
		double x = r[0] * Level7Layout.REGION_SIZE + Level7Shipwreck.BOARD_DOOR_X + 0.5;
		double z = r[1] * Level7Layout.REGION_SIZE + (Level7Shipwreck.BOARD_MIN_Z + Level7Shipwreck.BOARD_MAX_Z) / 2 + 0.5;
		player.teleportTo(level, x, Level7Layout.SURFACE_Y + 1, z, Set.of(), 180, 0, true);
		ctx.getSource().sendSuccess(() -> Component.literal("Level 7 wreck, region " + r[0] + ", " + r[1]), false);
		return 1;
	}
}
