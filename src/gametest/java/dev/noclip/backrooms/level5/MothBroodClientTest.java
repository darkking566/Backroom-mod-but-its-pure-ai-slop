package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.mothbrood.BroodMoth;
import dev.noclip.backrooms.monsters.mothbrood.MothLarva;
import dev.noclip.backrooms.monsters.mothbrood.MothQueen;
import dev.noclip.backrooms.monsters.mothbrood.PraetorMoth;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;

/**
 * The three Entity 4 moths in a real client, on a bare platform: how they look, the larva curling up, the praetor
 * warning before it attacks, and the queen calling larvae only while a nest block still stands.
 */
public final class MothBroodClientTest implements FabricClientGameTest {
	private static final BlockPos NEST = new BlockPos(6, 200, 6);

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("difficulty normal");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("time set noon");
			server.runCommand("fill -16 199 -16 16 199 16 minecraft:smooth_stone");

			// 1. Looks: the three side by side, frozen.
			server.runCommand("gamemode spectator @a");
			server.runCommand("summon noclip_backrooms:moth_larva -3 200 5 {NoAI:1b,Rotation:[200f,0f]}");
			server.runCommand("summon noclip_backrooms:praetor_moth -1 200 5 {NoAI:1b,Rotation:[190f,0f]}");
			server.runCommand("summon noclip_backrooms:moth_queen 2.5 200 6 {NoAI:1b,Rotation:[150f,0f]}");
			server.runCommand("tp @a 0 201.6 0.5 0 18");
			game.getConnection().waitForChunksRender();
			context.waitTicks(30);
			context.takeScreenshot("moth_brood_lineup");
			server.runCommand("kill @e[type=!minecraft:player]");
			context.waitTicks(25);

			// 2. A larva curls into its bristle ball when someone walks up to it.
			server.runCommand("gamemode survival @a");
			server.runCommand("effect give @a minecraft:resistance infinite 4 true");
			server.runCommand("tp @a 0 200 0 0 20");
			context.waitTicks(5);
			MothLarva larva = server.computeOnServer(s -> spawn(s, Monsters.MOTH_LARVA, 0.5, 1.8));
			context.waitTicks(10);
			server.runOnServer(s -> check(larva.isCurled(), "larva did not curl up beside a standing player"));
			context.takeScreenshot("moth_larva_curled");
			server.runOnServer(s -> larva.discard());

			// 3. The praetor warns first, then comes.
			server.runCommand("item replace entity @a weapon.mainhand with minecraft:torch");
			server.runCommand("tp @a 0 200 -4 0 5");
			context.waitTicks(5);
			BroodMoth praetor = server.computeOnServer(s -> spawn(s, Monsters.PRAETOR_MOTH, 0, 8));
			server.waitFor(s -> praetor.pose() == 1, 100);
			context.takeScreenshot("praetor_moth_warn");
			server.waitFor(s -> praetor.pose() == 0 && praetor.distanceTo(s.getPlayerList().getPlayers().getFirst()) < 6, 200);
			context.takeScreenshot("praetor_moth_attack");
			server.runOnServer(s -> praetor.discard());

			// 4. The queen: larvae while the nest stands, none once it is gone.
			server.runCommand("setblock " + NEST.getX() + " 200 " + NEST.getZ() + " noclip_backrooms:boiler_moth_nest");
			server.runCommand("tp @a 0 200 -6 0 5");
			context.waitTicks(5);
			MothQueen queen = server.computeOnServer(s -> (MothQueen) spawn(s, Monsters.MOTH_QUEEN, 4, 6));
			server.runOnServer(s -> check(queen.nestStanding(s.overworld()), "queen cannot see the nest block beside her"));
			server.waitFor(s -> !s.overworld().getEntitiesOfClass(MothLarva.class, new AABB(NEST).inflate(24)).isEmpty(), 300);
			context.takeScreenshot("moth_queen_fight");
			server.runCommand("setblock " + NEST.getX() + " 200 " + NEST.getZ() + " minecraft:air");
			server.runOnServer(s -> {
				check(!queen.nestStanding(s.overworld()), "queen still counts a broken nest");
				queen.setHealth(queen.getMaxHealth() * 0.3F);
				check(queen.isScorching(), "queen below half health should be scorching");
			});
			context.waitTicks(100);
			context.takeScreenshot("moth_queen_scorching");
			server.runCommand("kill @e[type=!minecraft:player]");
			context.waitTicks(25);

			queenWakesAtHerNest(context, game);
		}
	}

	/** 5. In Level 5 itself: using the cracked boiler wakes the queen and two praetors, and she drops her core. */
	private static void queenWakesAtHerNest(ClientGameTestContext context, TestSingleplayerContext game) {
		var server = game.getServer();
		server.runCommand("gamemode spectator @a");
		BlockPos boiler = server.computeOnServer(s -> {
			ServerLevel level = Level5.open(s);
			long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
			for (int rx = -6; rx <= 6; rx++) {
				for (int rz = -6; rz <= 6; rz++) {
					for (var poi : Level5PoiPlan.of(seed, rx, rz).pois) {
						if (poi.kind() != Level5PoiPlan.PoiKind.MOTH_QUEEN_BOILER) continue;
						BlockPos pos = new BlockPos(rx * Level5Plan.SIZE + poi.cellI() * Level5Plan.CELL + 1,
								Level5ChunkGenerator.FLOOR_Y + 1, rz * Level5Plan.SIZE + poi.cellJ() * Level5Plan.CELL + 1);
						s.getPlayerList().getPlayers().getFirst().teleportTo(level, pos.getX() + 2.5, pos.getY(), pos.getZ() + 2.5,
								java.util.Set.of(), 135, 10, true);
						return pos;
					}
				}
			}
			throw new AssertionError("no moth queen boiler within 6 regions");
		});
		game.getConnection().waitForChunksDownload();
		context.waitTicks(20);
		server.runOnServer(s -> {
			ServerLevel level = Level5.open(s);
			var player = s.getPlayerList().getPlayers().getFirst();
			check(level.getBlockState(boiler).is(Level5Blocks.BOILER_HORIZONTAL), "no cracked boiler at " + boiler);
			Level5PoiEvents.usePoiContainerForTest(level, player, boiler);
		});
		context.waitTicks(5);
		context.takeScreenshot("moth_queen_boiler_room");
		server.runOnServer(s -> {
			ServerLevel level = Level5.open(s);
			AABB near = new AABB(boiler).inflate(12);
			var queens = level.getEntitiesOfClass(MothQueen.class, near);
			check(queens.size() == 1, "expected one queen, got " + queens.size());
			check(queens.getFirst().entityTags().contains(Level5PoiEvents.MOTH_QUEEN_TAG), "queen is not tagged");
			check(level.getEntitiesOfClass(PraetorMoth.class, near).size() == 2, "expected two praetor escorts");
			queens.getFirst().kill(level);
		});
		context.waitTicks(5);
		server.runOnServer(s -> check(!Level5.open(s).getEntitiesOfClass(ItemEntity.class, new AABB(boiler).inflate(16),
				e -> e.getItem().is(BackroomsItems.CORE_ACID_QUEEN)).isEmpty(), "queen did not drop her core"));
	}

	private static <T extends BroodMoth> T spawn(MinecraftServer server, EntityType<T> type, double x, double z) {
		T moth = type.create(server.overworld(), EntitySpawnReason.COMMAND);
		moth.snapTo(x, 200, z, 180, 0);
		moth.setPersistenceRequired();
		server.overworld().addFreshEntity(moth);
		return moth;
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
