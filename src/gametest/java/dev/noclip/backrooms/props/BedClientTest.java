package dev.noclip.backrooms.props;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.LongBedBlock;
import dev.noclip.backrooms.core.look.Look;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;

/** Every bed is two cells long and goes as a whole. Part of: gradlew runClientGameTest -Plevels=props */
public final class BedClientTest implements FabricClientGameTest {
	private static final List<String> BEDS = List.of("crew_bed", "bunk_bed", "clinic_bed", "hospital_bed", "cot", "bedroll",
			"cot_frame", "sleeping_mat", "meg_cot", "omega_cot", "camp_sleeping_bag");
	private static final int Y = 100;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamemode spectator @a");
			server.runCommand("tp @a 8 " + (Y + 6) + " 14 180 40");
			game.getConnection().waitForChunksDownload();
			context.runOnClient(client -> Look.setEnabled(false));
			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				for (int x = -6; x <= 24; x++) {
					for (int z = -2; z <= 12; z++) {
						level.setBlock(new BlockPos(x, Y - 1, z), Blocks.SMOOTH_QUARTZ.defaultBlockState(), Block.UPDATE_ALL);
					}
				}
				for (int i = 0; i < BEDS.size(); i++) {
					level.setBlock(head(i), bed(i).defaultBlockState(), Block.UPDATE_ALL);
					LongBedBlock.queue(level, head(i));
				}
			});
			context.waitTicks(20);
			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				for (int i = 0; i < BEDS.size(); i++) {
					BlockState state = level.getBlockState(head(i));
					LongBedBlock block = (LongBedBlock) state.getBlock();
					BlockPos foot = block.partner(head(i), state);
					check(state.getValue(LongBedBlock.PART) == BedPart.HEAD && block.matches(state, level.getBlockState(foot)),
							BEDS.get(i) + " did not get its foot");
					check(LongBedBlock.head(foot, level.getBlockState(foot)).equals(head(i)), BEDS.get(i) + " foot lost its head");
				}
			});
			context.waitTicks(10);
			context.takeScreenshot("beds_two_long");
			server.runCommand("gamemode survival @a");
			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				var player = s.getPlayerList().getPlayers().getFirst();
				player.teleportTo(8.5, Y, 8.5);
				for (int i = 0; i < BEDS.size(); i++) {
					BlockState state = level.getBlockState(head(i));
					BlockPos foot = ((LongBedBlock) state.getBlock()).partner(head(i), state);
					AABB around = new AABB(head(i)).inflate(1.4);
					level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
					// half of them by the head, half by the foot
					player.gameMode.destroyBlock(i % 2 == 0 ? head(i) : foot);
					check(level.getBlockState(head(i)).isAir() && level.getBlockState(foot).isAir(), BEDS.get(i) + " left a half behind");
					long own = level.getEntitiesOfClass(ItemEntity.class, around).stream()
							.filter(e -> BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).getPath().startsWith(BEDS.get(0))).count();
					check(i != 0 || own == 1, "a bed that drops itself must drop once, got " + own);
				}
				// omega_cot drops itself: by the foot, exactly one comes out
				int omega = BEDS.indexOf("omega_cot");
				level.setBlock(head(omega), bed(omega).defaultBlockState(), Block.UPDATE_ALL);
				LongBedBlock.queue(level, head(omega));
			});
			context.waitTicks(10);
			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				var player = s.getPlayerList().getPlayers().getFirst();
				int omega = BEDS.indexOf("omega_cot");
				BlockState state = level.getBlockState(head(omega));
				AABB around = new AABB(head(omega)).inflate(2);
				level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
				player.gameMode.destroyBlock(((LongBedBlock) state.getBlock()).partner(head(omega), state));
				int dropped = level.getEntitiesOfClass(ItemEntity.class, around).stream()
						.filter(e -> e.getItem().is(bed(omega).asItem())).mapToInt(e -> e.getItem().getCount()).sum();
				check(dropped == 1, "omega_cot broken by the foot dropped " + dropped);
				// boxed in on all sides: stays a head, and stays
				BlockPos boxed = new BlockPos(0, Y, 10);
				for (Direction d : Direction.Plane.HORIZONTAL) {
					level.setBlock(boxed.relative(d), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
				}
				level.setBlock(boxed, bed(omega).defaultBlockState(), Block.UPDATE_ALL);
				LongBedBlock.queue(level, boxed);
			});
			context.waitTicks(10);
			server.runOnServer(s -> check(s.overworld().getBlockState(new BlockPos(0, Y, 10)).is(bed(BEDS.indexOf("omega_cot"))),
					"a boxed-in head must not vanish"));
			context.runOnClient(client -> Look.setEnabled(false));
		}
	}

	private static BlockPos head(int i) {
		return new BlockPos(i % 6 * 4, Y, i / 6 * 5);
	}

	private static Block bed(int i) {
		return BuiltInRegistries.BLOCK.getValue(BackroomsMod.id(BEDS.get(i)));
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
