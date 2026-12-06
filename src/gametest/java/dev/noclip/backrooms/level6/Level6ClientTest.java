package dev.noclip.backrooms.level6;

import dev.noclip.backrooms.TestFilter;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.level5.Level5;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Real-client automated audit &amp; paired screenshot test for Level 6 ("Lights Out"):
 * captures both {@code *_lit_audit.png} (fullbright structural audit) and {@code *_dark_play.png} (actual 2A darkness)
 * for every implemented space, plus verifies bidirectional entry/return.
 */
public final class Level6ClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");
			server.runCommand("gamemode spectator @a");

			// Enter Level 6 via LevelExits("6")
			server.runOnServer(s -> LevelExits.use(player(s), "6"));
			server.waitFor(s -> Level6.is(player(s).level()), 100);
			game.getConnection().waitForChunksDownload();
			game.getConnection().waitForChunksRender();
			context.waitTicks(20);

			BlockPos arrival = server.computeOnServer(s -> player(s).blockPosition());
			int rx = Level6Layout.regionCoord(arrival.getX()) * Level6Layout.REGION_SIZE;
			int rz = Level6Layout.regionCoord(arrival.getZ()) * Level6Layout.REGION_SIZE;
			double eyeY = Level6Layout.MID_FLOOR_Y + 2.1;
			long seed = server.computeOnServer(s -> Level6ChunkGenerator.planSeed(Level6.active(s).getChunkSource().randomState()));

			if (TestFilter.section("rooms")) {
				// #01 BOILER_AIRLOCK paired shots (from southwest open corner looking northeast across room)
				shootPair(context, game, rx + 78.2, eyeY, rz + 83.0, 215, 10, "l6_r01_boiler_airlock");
				// #02 TAR_VALVE_CHAMBER paired shots
				shootPair(context, game, rx + 106.2, eyeY, rz + 81.2, 225, 10, "l6_r02_tar_valve_chamber");
				// #03 FALLEN_LAMP_CROSSING paired shots
				shootPair(context, game, rx + 46.5, eyeY, rz + 84.0, 220, 8, "l6_r03_fallen_lamp_crossing");
				// #04 EERIE_STAIRWELL_UP paired shots (mid landing looking up frost transition + tundra bunker exterior)
				shootPair(context, game, rx + 79.0, eyeY, rz + 54.5, 180, -18, "l6_r04_eerie_stairwell_mid");
				shootPair(context, game, rx + 79.0, Level6Layout.UPPER_BASE_Y + 3.0, rz + 40.5, 0, 8, "l6_r04_eerie_stairwell_top");
				// #05 BLOCKED_OFF_HALL paired shots (facing timber & barbed-wire barricade)
				shootPair(context, game, rx + 80.5, eyeY, rz + 102.0, 0, 10, "l6_r05_blocked_off_hall");
				// #06 ANECHOIC_OBSERVATION_ROOM paired shots (3D acoustic wedges + oscilloscope desk + reel rack)
				shootPair(context, game, rx + 91.2, eyeY, rz + 109.5, 215, 8, "l6_r06_anechoic_observation");
				// #07 LOST_SQUAD_CAMP paired shots (stained sleeping bag, camp stove, expedition pack)
				shootPair(context, game, rx + 70.5, eyeY, rz + 104.5, 50, 14, "l6_r07_lost_squad_camp");
				// #08 SHIFTING_DEAD_END paired shots (slide rails, missing mapper's stool & map notes)
				shootPair(context, game, rx + 50.0, eyeY, rz + 66.0, 180, 10, "l6_r08_shifting_dead_end");
				// #09 TRIPWIRE_CABLE_HALL paired shots (collapsed cable bridge, reel/snack clues, tangled floor wires)
				shootPair(context, game, rx + 109.5, eyeY, rz + 64.5, 180, 12, "l6_r09_tripwire_cable_hall");
				// #10 QUIETEST_ROOM paired shots (looking south at the sole light switch, bare ceiling bulb, occupant nest & shrine)
				shootPair(context, game, rx + 80.5, eyeY, rz + 122.0, 0, 8, "l6_r10_quietest_room");
				// #11 FROZEN_BLAST_DOOR_HALL paired shots (looking east at 3x4 frost-sealed vault door, icicles, wheel lock & crates)
				shootPair(context, game, rx + 122.0, eyeY + 0.4, rz + 80.5, -90, 2, "l6_r11_frozen_blast_door");
				// #12 TUNDRA_VALLEY_SINKHOLE paired shots (elevated overlook of undulating tundra ridges, boulders, crystals & fragile sinkhole)
				int surfY = Level6Layout.tundraSurfaceY(seed, rx + 64, rz + 72);
				shootPair(context, game, rx + 64.0, surfY + 7.5, rz + 71.0, 0, 24, "l6_r12_tundra_valley_sinkhole");
				// #13 FROZEN_ALMOND_LAKE paired shots (overlooking frozen lake, chisel rig, thin ice & shoreline boulders)
				shootPair(context, game, rx + 31.0, Level6UpperLandmarksBuilder.LAKE_Y + 5.5, rz + 19.5, 0, 22, "l6_r13_frozen_almond_lake");
				// #14 SNOW_PICNIC_OUTPOST paired shots (snow-covered picnic table, half-collapsed tarp tent, firepit & dead branches)
				shootPair(context, game, rx + 114.5, Level6UpperLandmarksBuilder.CAMP_Y + 3.5, rz + 36.5, 220, 18, "l6_r14_snow_picnic_outpost");
				// #15 MONOLITH_CLEARING paired shots (looking south-up at 14-block carved monolith, 4 crystal pillars & survey tripod)
				shootPair(context, game, rx + 80.0, Level6UpperLandmarksBuilder.MONOLITH_Y + 2.8, rz + 111.5, 0, -14, "l6_r15_monolith_clearing");
				// #16 RICKETY_MOLD_CATWALK paired shots (looking north down the abyssal rift catwalk, chains, brackets & giant mold)
				shootPair(context, game, rx + 84.5, Level6LowerCatwalkBuilder.CATWALK_Y + 2.5, rz + 78.5, 180, 6, "l6_r16_rickety_mold_catwalk");
				// #17 ABYSSAL_CAVE_RIFT_8 paired shots (looking north across steel gangplank into stalactite & mycelium cave rift -> L8)
				shootPair(context, game, rx + 84.0, Level6LowerExitsBuilder.CATWALK_Y + 2.4, rz + 43.0, 180, 6, "l6_r17_abyssal_cave_rift_8");
				// #18 BRIGHT_OCEAN_EXIT_7 paired shots (looking east straight down the blinding white corridor to the foaming ocean door -> L7!)
				shootPair(context, game, rx + 88.5, Level6LowerExitsBuilder.WHITE_FLOOR_Y + 1.0, rz + 132.0, -90, 2, "l6_r18_bright_ocean_exit_7");
			}

			if (TestFilter.section("abyss")) {
				// M05 Super Megastructure (The Anechoic Monolith Chasm) 5-tier paired audit + resonance gate verification
				int[] abyss = Level6MonolithAbyss.abyssRegionForSuperCell(seed, 0, 0);
				int ax = abyss[0] * Level6Layout.REGION_SIZE;
				int az = abyss[1] * Level6Layout.REGION_SIZE;

				// 1) Middle-tier North observation ring looking South at the 84-block suspended monolith & chasm drop
				shootPair(context, game, ax + 80.5, Level6MonolithAbyss.MID_RING_Y + 2.5, az + 33.0, 0, 6, "l6_abyss_01_mid_overview");
				// 2) Tier 1 Upper ice-crown rim: Organ A Wind Bell, cable anchor winch & M.E.G. survey camp
				shootPair(context, game, ax + 78.5, Level6MonolithAbyss.UPPER_RIM_Y + 3.2, az + 28.5, 15, 18, "l6_abyss_02_upper_organ_a");
				// 3) Tier 3 East acoustic pod: Organ B Giant Tuning Fork facing West across East bridge
				shootPair(context, game, ax + 122.0, Level6MonolithAbyss.MID_RING_Y + 2.4, az + 80.0, -90, 6, "l6_abyss_03_mid_organ_b");
				// 4) Tier 4 Lower tip suspended mesh platform: Organ C Sub-Hammer & floating monolith tip above tar pool
				shootPair(context, game, ax + 80.5, Level6MonolithAbyss.LOWER_NET_Y + 2.6, az + 62.5, 0, 4, "l6_abyss_04_lower_organ_c");

				// Trigger Sanctum gate opening & glowing glyph bands, verify gate blocks cleared to AIR
				server.runOnServer(s -> {
					var l6 = Level6.active(s);
					Level6AbyssEvents.progressFor(l6, abyss[0], abyss[1]).forceOpen();
					Level6AbyssEvents.openSanctumGate(l6, ax, az);
					BlockPos gateCheck = new BlockPos(ax + Level6MonolithAbyss.CENTER_X,
							Level6MonolithAbyss.MID_RING_Y + 3, az + Level6MonolithAbyss.CENTER_Z - 8);
					if (!l6.getBlockState(gateCheck).isAir()) {
						throw new IllegalStateException("Sanctum gate did not open at " + gateCheck);
					}
				});

				// 5) Opened Monolith Sanctum: hovering cyan-etched Resonance Core, glowing glyph frieze & M.E.G. black-box gear
				shootPair(context, game, ax + 80.0, Level6MonolithAbyss.MID_RING_Y + 2.4, az + 74.5, 0, 6, "l6_abyss_05_sanctum_open");
				// 6) Mid-chasm dramatic shot after resonance lighting showing glowing glyph bands on the 84-block monolith
				shootPair(context, game, ax + 68.0, Level6MonolithAbyss.MID_RING_Y + 8.0, az + 58.0, -35, -10, "l6_abyss_06_monolith_lit");
			}

			// B13: Verify Imitator spawns cleanly in Middle tier and Polaroid flash repels it into STATE_FLEE
			if (TestFilter.section("rooms")) {
				server.runOnServer(s -> {
					var l6 = Level6.active(s);
					ServerPlayer p = player(s);
					l6.getChunk((rx + 80) >> 4, (rz + 80) >> 4);
					p.teleportTo(l6, rx + 80.5, Level6Layout.MID_FLOOR_Y + 1.0, rz + 80.5, java.util.Set.of(), 0, 0, true);
					Imitator mob = Level6Entities.IMITATOR.create(l6, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
					if (mob == null) throw new IllegalStateException("Failed to create Imitator");
					mob.setPos(rx + 80.5, Level6Layout.MID_FLOOR_Y + 1.0, rz + 84.5);
					l6.addFreshEntity(mob);
					Level6Entities.onCameraFlash(l6, p);
					if (mob.aiState() != Imitator.STATE_FLEE) {
						throw new IllegalStateException("Expected Imitator to flee after Polaroid flash, got state=" + mob.aiState());
					}
					mob.discard();
				});
			}

			// Verify return to Level 5 via LevelExits("5")
			server.runOnServer(s -> LevelExits.use(player(s), "5"));
			server.waitFor(s -> Level5.is(player(s).level()), 120);
		} finally {
			context.runOnClient(c -> Level6Client.setLitAuditMode(false));
		}
	}

	private static void shootPair(ClientGameTestContext context, TestSingleplayerContext game,
			double x, double y, double z, float yaw, float pitch, String baseName) {
		var server = game.getServer();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			var l6 = Level6.active(s);
			if (l6 == null) throw new IllegalStateException("Level 6 is not active");
			p.teleportTo(l6, x, y, z, java.util.Set.of(), yaw, pitch, true);
		});
		game.getConnection().waitForChunksDownload();
		game.getConnection().waitForChunksRender();
		context.waitTicks(4);

		// 1) Lit structural audit shot (*_lit_audit.png)
		context.runOnClient(c -> Level6Client.setLitAuditMode(true));
		server.runCommand("effect give @a minecraft:night_vision 10 0 true");
		context.waitTicks(6);
		context.takeScreenshot(baseName + "_lit_audit");

		// 2) Actual 2A dark play shot (*_dark_play.png)
		context.runOnClient(c -> Level6Client.setLitAuditMode(false));
		server.runCommand("effect clear @a minecraft:night_vision");
		context.waitTicks(6);
		context.takeScreenshot(baseName + "_dark_play");
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
