package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.monsters.thingoflevel7.ThingOfLevel7;
import dev.noclip.backrooms.monsters.tiny.Tiny;
import dev.noclip.backrooms.core.look.Look;
import dev.noclip.backrooms.level6.Level6;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Level 7 B02: arrive through the exit key "7", stand inside the entrance house, step out of the door into the sea
 * without fall damage, climb back up the ladder, leave for Level 6 and see the empty Level 7 deleted.
 * B05: depth band shots, light shafts, surface haze, and the skin deposit building outdoors and washing off at sea.
 * B06: cold, warming indoors, stretched breath, buoyancy, swim bonus, frost, abyss pressure, cleared on leaving.
 * B07: walking out of the door plays the plunge and lands harmlessly; the rope ladder climbs back into the doorway.
 * B08: the furnished house (bookcase, coffee table, chair, flickering tube) in lit and play shots.
 */
public final class Level7ClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			var server = game.getServer();
			game.getConnection().waitForChunksRender();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule noclip_backrooms:edge_shift false");

			// Arrive the way Level 6's ocean door sends people: LevelExits "7".
			server.runOnServer(s -> LevelExits.use(player(s), "7"));
			server.waitFor(s -> Level7.is(player(s).level()), 100);
			game.getConnection().waitForChunksDownload();
			game.getConnection().waitForChunksRender();
			context.waitTicks(20);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				int c = Level7Layout.HOUSE_CENTER;
				if (p.getBlockX() != c || p.getBlockZ() != c || p.getBlockY() != Level7Layout.SLAB_Y + 1) {
					throw new IllegalStateException("Expected to arrive inside the entrance house, got " + p.blockPosition());
				}
				if (!p.onGround()) throw new IllegalStateException("Arrived standing on nothing at " + p.blockPosition());
			});

			// B08: the furniture is real pieces, every cell in place; the tube's beat runs; a book can be pulled out.
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				for (var placed : Level7Layout.HOUSE_PIECES) {
					for (int part = 0; part < placed.piece().cells(); part++) {
						var pos = dev.noclip.backrooms.props.BigPropBlock.cell(placed.piece().width, placed.piece().depth,
								new net.minecraft.core.BlockPos(placed.x(), placed.y(), placed.z()), placed.facing(), part);
						var state = l7.getBlockState(pos);
						boolean ok = placed.piece() == Level7Layout.Piece.FLUORESCENT_LAMP ? state.is(Level7Blocks.FLUORESCENT_LAMP)
								: state.getBlock() instanceof dev.noclip.backrooms.props.BigPropBlock
										&& state.getValue(dev.noclip.backrooms.props.BigPropBlock.PART) == part;
						if (!ok) throw new IllegalStateException(placed.piece() + " cell " + part + " missing at " + pos + ": " + state);
						if (!state.getFluidState().isEmpty()) {
							throw new IllegalStateException("Dry house piece got waterlogged at " + pos + ": " + state);
						}
					}
				}
				var books = new net.minecraft.core.BlockPos(Level7Layout.HOUSE_MIN + 1, Level7Layout.SLAB_Y + 1, Level7Layout.HOUSE_CENTER - 1);
				l7.getBlockState(books).useWithoutItem(l7, player(s), new net.minecraft.world.phys.BlockHitResult(
						net.minecraft.world.phys.Vec3.atCenterOf(books), net.minecraft.core.Direction.EAST, books, false));
			});
			var lamp = new net.minecraft.core.BlockPos(Level7Layout.HOUSE_CENTER, Level7Layout.HOUSE_ROOF_Y - 1, Level7Layout.HOUSE_CENTER);
			boolean[] seen = new boolean[2];
			for (int i = 0; i < 200 && !(seen[0] && seen[1]); i++) {
				context.waitTicks(1);
				server.runOnServer(s -> seen[Level7.active(s).getBlockState(lamp).getValue(Level7LampBlock.ON) ? 1 : 0] = true);
			}
			if (!seen[0] || !seen[1]) throw new IllegalStateException("The house tube never flickered in 10 s");
			shoot(context, game, Level7Layout.HOUSE_MAX - 0.7, Level7Layout.SLAB_Y + 1, Level7Layout.HOUSE_MAX - 0.7, 135, 12, "l7_b08_house_room");
			shoot(context, game, Level7Layout.HOUSE_CENTER + 1.5, Level7Layout.SLAB_Y + 1, Level7Layout.HOUSE_CENTER - 0.5, 90, 8, "l7_b08_house_bookcase");

			// B09: the metal cabin east of the house: bunk bed with its foot, chair, bookshelf, stairs, and the hatch opens.
			shoot(context, game, Level7Layout.CABIN_MIN_X + 1.2, Level7Layout.CABIN_FLOOR_Y + 2.2, Level7Layout.HOUSE_CENTER + 0.5, 270, 15,
					"l7_b09_cabin_inside");
			shoot(context, game, Level7Layout.CABIN_MIN_X - 7.5, Level7Layout.SURFACE_Y + 3, Level7Layout.HOUSE_CENTER - 6.5, 300, 12,
					"l7_b09_cabin_outside");
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				var outsideAnomalies = new java.util.ArrayList<String>();
				for (int x = Level7Layout.CABIN_MIN_X - 2; x <= Level7Layout.CABIN_MAX_X + 2; x++) {
					for (int z = Level7Layout.CABIN_MIN_Z - 2; z <= Level7Layout.CABIN_MAX_Z + 2; z++) {
						if (x >= Level7Layout.CABIN_MIN_X && x <= Level7Layout.CABIN_MAX_X
								&& z >= Level7Layout.CABIN_MIN_Z && z <= Level7Layout.CABIN_MAX_Z) continue;
						if (x == Level7Layout.CABIN_LADDER_X && z == Level7Layout.CABIN_LADDER_Z) continue; // the way up from the sea
						for (int y = 126; y <= 132; y++) {
							var st = l7.getBlockState(new BlockPos(x, y, z));
							boolean expected = y <= Level7Layout.SEA_TOP ? st.is(Blocks.WATER) : st.isAir();
							if (!expected) outsideAnomalies.add("block@(" + x + "," + y + "," + z + ")=" + st);
						}
					}
				}
				var cabinBox = new net.minecraft.world.phys.AABB(Level7Layout.CABIN_MIN_X - 2, 126, Level7Layout.CABIN_MIN_Z - 2,
						Level7Layout.CABIN_MAX_X + 3, 133, Level7Layout.CABIN_MAX_Z + 3);
				for (var ent : l7.getEntities((net.minecraft.world.entity.Entity) null, cabinBox,
						e -> !(e instanceof net.minecraft.world.entity.player.Player))) {
					outsideAnomalies.add("entity@(" + ent.getX() + "," + ent.getY() + "," + ent.getZ() + ")=" + ent.getType());
				}
				if (!outsideAnomalies.isEmpty()) {
					throw new IllegalStateException("Unexpected blocks/entities around Metal Cabin: " + outsideAnomalies);
				}
				var head = new net.minecraft.core.BlockPos(Level7Layout.CABIN_MIN_X + 1, Level7Layout.CABIN_FLOOR_Y + 1, Level7Layout.CABIN_MIN_Z + 1);
				if (!l7.getBlockState(head).is(Level7Blocks.METAL_BUNK_BED) || !l7.getBlockState(head.south()).is(Level7Blocks.METAL_BUNK_BED)) {
					throw new IllegalStateException("Bunk bed or its foot missing: " + l7.getBlockState(head) + " / " + l7.getBlockState(head.south()));
				}
				if (!l7.getFluidState(head).isSource() || !l7.getFluidState(head.south()).isSource()) {
					throw new IllegalStateException("Metal cabin bunk bed in pool is not waterlogged");
				}
				var cabinChair = new BlockPos(Level7Layout.CABIN_MIN_X + 2, Level7Layout.CABIN_FLOOR_Y + 1, Level7Layout.CABIN_MAX_Z - 1);
				if (!l7.getFluidState(cabinChair).isSource()) {
					throw new IllegalStateException("Metal cabin folding chair in pool is not waterlogged");
				}
				var cabinShelfLow = new BlockPos(Level7Layout.CABIN_MAX_X - 1, Level7Layout.CABIN_FLOOR_Y + 1, Level7Layout.CABIN_MIN_Z + 2);
				var cabinShelfHigh = cabinShelfLow.above();
				if (!l7.getFluidState(cabinShelfLow).isSource() || !l7.getFluidState(cabinShelfHigh).isEmpty()) {
					throw new IllegalStateException("Cabin bookshelf pool boundary wrong: low=" + l7.getFluidState(cabinShelfLow)
							+ " high=" + l7.getFluidState(cabinShelfHigh));
				}
				for (var placed : Level7Layout.CABIN_PIECES) {
					if (l7.getBlockState(new net.minecraft.core.BlockPos(placed.x(), placed.y(), placed.z())).isAir()) {
						throw new IllegalStateException(placed.piece() + " missing in the cabin");
					}
				}
				var hatch = new net.minecraft.core.BlockPos(Level7Layout.HATCH_X, Level7Layout.CABIN_ROOF_Y, Level7Layout.HATCH_Z);
				var p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				double[] a = Level7Layout.cabinArrival();
				p.teleportTo(l7, a[0], a[1], a[2], Set.of(), 0, -60, true);
				l7.getBlockState(hatch).useWithoutItem(l7, p, new net.minecraft.world.phys.BlockHitResult(
						net.minecraft.world.phys.Vec3.atCenterOf(hatch), net.minecraft.core.Direction.DOWN, hatch, false));
				if (!l7.getBlockState(hatch).getValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN)) {
					throw new IllegalStateException("The cabin hatch did not open");
				}
			});
			context.waitTicks(10);
			server.runOnServer(s -> {
				if (player(s).isInWall()) throw new IllegalStateException("Cabin arrival spot is inside a block");
			});
			// 2026-12-08: a swimmer climbs the west ladder onto the roof and walks east into the (now open) hatch
			server.runOnServer(s -> player(s).teleportTo(Level7.active(s), Level7Layout.CABIN_LADDER_X + 0.5, Level7Layout.SEA_TOP - 0.5,
					Level7Layout.CABIN_LADDER_Z + 0.5, Set.of(), 270, 0, true));
			context.waitTicks(5);
			context.getInput().holdKey(o -> o.keyUp);
			server.waitFor(s -> player(s).getY() >= Level7Layout.CABIN_ROOF_Y + 1 && player(s).getX() >= Level7Layout.CABIN_MIN_X, 200);
			server.waitFor(s -> player(s).getY() < Level7Layout.CABIN_ROOF_Y && player(s).getX() > Level7Layout.CABIN_MIN_X, 200);
			context.getInput().releaseKey(o -> o.keyUp);

			// B10 / 2026-12-07: the nearest reef, warming by the old fire in its grotto.
			int[] islandAt = new int[6];
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				long seed = Level7ChunkGenerator.planSeed(l7.getChunkSource().randomState());
				int best = Integer.MAX_VALUE;
				for (int rx = -6; rx <= 6; rx++) {
					for (int rz = -6; rz <= 6; rz++) {
						var is = Level7Layout.island(seed, rx, rz);
						if (is == null || Math.abs(rx) + Math.abs(rz) >= best) continue;
						var ash = Level7Layout.islandPieces(seed, is).stream().filter(f -> f.piece() == Level7Layout.Piece.CAMPFIRE_ASH).findFirst();
						if (ash.isEmpty()) continue;
						best = Math.abs(rx) + Math.abs(rz);
						islandAt[0] = rx * Level7Layout.REGION_SIZE + is.cx();
						islandAt[1] = rz * Level7Layout.REGION_SIZE + is.cz();
						islandAt[2] = 1;
						islandAt[3] = rx * Level7Layout.REGION_SIZE + ash.get().x();
						islandAt[4] = rz * Level7Layout.REGION_SIZE + ash.get().z();
						islandAt[5] = ash.get().y();
					}
				}
				if (islandAt[2] != 1) throw new IllegalStateException("No island with an old fire within six regions");
			});
			// 2026-12-07: the nearest island of each kind, from off its south shore, and a look at where it keeps its cache.
			for (var kind : Level7Layout.IslandKind.values()) {
				double[] at = new double[9];
				server.runOnServer(s -> {
					var l7 = Level7.active(s);
					long seed = Level7ChunkGenerator.planSeed(l7.getChunkSource().randomState());
					int best = Integer.MAX_VALUE;
					for (int rx = -9; rx <= 9; rx++) {
						for (int rz = -9; rz <= 9; rz++) {
							var is = Level7Layout.island(seed, rx, rz);
							if (is == null || is.kind() != kind || Math.abs(rx) + Math.abs(rz) >= best) continue;
							best = Math.abs(rx) + Math.abs(rz);
							int x0 = rx * Level7Layout.REGION_SIZE, z0 = rz * Level7Layout.REGION_SIZE;
							var cache = Level7Layout.islandPieces(seed, is).stream()
									.filter(p -> p.piece().name().endsWith("CACHE") || p.piece().name().endsWith("CABINET")
											|| p.piece().name().endsWith("CHEST") || p.piece().name().endsWith("LOCKER")).findFirst().orElseThrow();
							double tx = x0 + cache.x() + 0.5, ty = cache.y() + 0.5, tz = z0 + cache.z() + 0.5;
							double ux = x0 + is.cx() + 0.5 - tx, uz = z0 + is.cz() + 0.5 - tz, ul = Math.max(1e-6, Math.hypot(ux, uz));
							double cx = tx + ux / ul * 2.2, cy = ty + 1.1, cz = tz + uz / ul * 2.2;
							if (kind == Level7Layout.IslandKind.RUST_TOWER) {
								cx = tx + 1.6;
								cy = ty + 1.8;
								cz = tz + 2.2;
							}
							at[0] = x0 + is.cx() + 0.5;
							at[1] = z0 + is.cz() + 0.5;
							at[2] = 1;
							at[3] = cx;
							at[4] = cy;
							at[5] = cz;
							at[6] = Math.toDegrees(Math.atan2(-(tx - cx), tz - cz));
							at[7] = Math.toDegrees(Math.atan2(cy - ty, Math.hypot(tx - cx, tz - cz)));
							at[8] = kind == Level7Layout.IslandKind.RUST_TOWER ? 34 : 26;
						}
					}
				});
				if (at[2] != 1) throw new IllegalStateException("No " + kind + " island within nine regions");
				String name = "l7_island_" + kind.name().toLowerCase(java.util.Locale.ROOT);
				double ox = at[0], oy = Level7Layout.SURFACE_Y + at[8], oz = at[1] + 44; // far teleport: let the chunks arrive before the first shot
				server.runOnServer(s -> { player(s).setGameMode(GameType.SPECTATOR); player(s).teleportTo(Level7.active(s), ox, oy, oz, Set.of(), 180, 0, true); });
				context.waitTicks(80);
				shoot(context, game, at[0], Level7Layout.SURFACE_Y + at[8], at[1] + 44, 180, at[8] > 30 ? 18 : 28, name);
				shoot(context, game, at[3], at[4], at[5], (float) at[6], (float) at[7], name + "_cache");
			}
			// /backrooms l7 <place>: lands beside the nearest one, in Level 7
			for (String place : new String[] {"rust_tower", "gravity", "ring", "exit_false_floor"}) {
				server.runCommand("execute as @p run backrooms l7 " + place);
				context.waitTicks(5);
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					long seed = Level7ChunkGenerator.planSeed(Level7.active(s).getChunkSource().randomState());
					int[] r = Level7Places.find(seed, place);
					if (!Level7.is(p.level()) || r == null) throw new IllegalStateException("/backrooms l7 " + place + " went nowhere");
					double ex = r[0] * Level7Layout.REGION_SIZE + Level7Places.view(seed, place, r[0], r[1]).x();
					if (Math.abs(p.getX() - ex) > 1) throw new IllegalStateException("/backrooms l7 " + place + " landed at " + p.blockPosition());
				});
			}
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				ServerPlayer p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				long seed = Level7ChunkGenerator.planSeed(l7.getChunkSource().randomState());
				int ay = islandAt[5];
				var ash = new net.minecraft.core.BlockPos(islandAt[3], ay, islandAt[4]);
				l7.getChunk(ash);
				if (!l7.getBlockState(ash).is(Level7Blocks.CAMPFIRE_ASH)) throw new IllegalStateException("No campfire ash at " + ash + ": " + l7.getBlockState(ash));
				p.teleportTo(l7, ash.getX() - 0.5, ay + 1, ash.getZ() + 0.5, Set.of(), 90, 0, true);
				p.setAttached(Level7Events.COLD, 50.0);
			});
			context.waitTicks(45);
			server.runOnServer(s -> {
				double cold = Level7Events.cold(player(s));
				if (cold > 41.0) throw new IllegalStateException("The old fire did not warm faster than the open air: " + cold);
			});

			// B11 trial A: the nearest gravity anomaly; a swimmer stays on the standing wall instead of falling to the sea.
			int[] zone = new int[4];
			server.runOnServer(s -> {
				long seed = Level7ChunkGenerator.planSeed(Level7.active(s).getChunkSource().randomState());
				int best = Integer.MAX_VALUE;
				for (int rx = -5; rx <= 5; rx++) {
					for (int rz = -5; rz <= 5; rz++) {
						var g = Level7Layout.gravityZone(seed, rx, rz);
						if (g == null || Math.abs(rx) + Math.abs(rz) >= best) continue;
						best = Math.abs(rx) + Math.abs(rz);
						zone[0] = rx * Level7Layout.REGION_SIZE + g.wallX();
						zone[1] = rz * Level7Layout.REGION_SIZE + g.wallZ();
						zone[2] = g.alongX() ? 1 : 0;
						zone[3] = g.height();
					}
				}
				if (best == Integer.MAX_VALUE) throw new IllegalStateException("No gravity anomaly within five regions");
				var l7 = Level7.active(s);
				var foot = new net.minecraft.core.BlockPos(zone[0], Level7Layout.SURFACE_Y + 4, zone[1]);
				l7.getChunk(foot);
				l7.getChunk(foot.offset(14, 0, 14));
				if (!l7.getBlockState(foot).is(Level7Blocks.GRAVITY_WATER)) throw new IllegalStateException("No water wall at " + foot + ": " + l7.getBlockState(foot));
				var mirror = new net.minecraft.core.BlockPos(zone[0], Level7Layout.MIRROR_Y, zone[1]);
				if (!l7.getBlockState(mirror).is(Level7Blocks.GRAVITY_WATER)) throw new IllegalStateException("No mirror sea at " + mirror);
			});
			boolean alongX = zone[2] == 1;
			// side-on to the wall, then looking up at the hanging sea, then inspect the Mirror Sea reflection, then seam
			shoot(context, game, zone[0] + 0.5 + (alongX ? 0 : 8), Level7Layout.SURFACE_Y + 20, zone[1] + 0.5 + (alongX ? 8 : 0), 0, -70,
					"l7_b11_mirror_sea");
			double mirrorPx = zone[0] + 0.5 + (alongX ? 0 : 6);
			double mirrorPz = zone[1] + 0.5 + (alongX ? 6 : 0);
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				ServerPlayer p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				p.setNoGravity(true);
				p.teleportTo(l7, mirrorPx, Level7Layout.SURFACE_Y + 4.0, mirrorPz, Set.of(), 0, -55, true);
				if (!Level7Micro.fire(l7, p, Level7Micro.Event.MIRROR)) {
					throw new IllegalStateException("Mirror reflection failed to fire under mirror sea");
				}
				var mirrors = l7.getEntitiesOfClass(Level7MirrorReflection.class, p.getBoundingBox().inflate(100),
						r -> p.getUUID().equals(r.ownerUuid()));
				if (mirrors.isEmpty()) throw new IllegalStateException("No Level7MirrorReflection spawned");
				mirrors.getFirst().advanceToStageForTest(Level7MirrorReflection.STAGE_REACH, 0);
			});
			context.waitTicks(12);
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				ServerPlayer p = player(s);
				var mirrors = l7.getEntitiesOfClass(Level7MirrorReflection.class, p.getBoundingBox().inflate(100),
						r -> p.getUUID().equals(r.ownerUuid()));
				if (!mirrors.isEmpty()) {
					var r = mirrors.getFirst();
					double dx = r.getX() - p.getX();
					double dy = (r.getY() - 1.2) - p.getEyeY();
					double dz = r.getZ() - p.getZ();
					double horiz = Math.max(0.1, Math.hypot(dx, dz));
					float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
					float pitch = (float) -Math.toDegrees(Math.atan2(dy, horiz));
					p.teleportTo(l7, p.getX(), p.getY(), p.getZ(), Set.of(), yaw, pitch, true);
				}
				p.setNoGravity(false);
			});
			context.runOnClient(c -> Look.setLitAuditMode(true));
			server.runCommand("effect give @a minecraft:night_vision 5 0 true");
			context.waitTicks(6);
			context.takeScreenshot("l7_b11_mirror_reflection");
			server.runOnServer(s -> { // side-on at eye level, held still: the reflection's model up close
				var l7 = Level7.active(s);
				ServerPlayer p = player(s);
				var mirrors = l7.getEntitiesOfClass(Level7MirrorReflection.class, p.getBoundingBox().inflate(100),
						r -> p.getUUID().equals(r.ownerUuid()));
				if (mirrors.isEmpty()) return;
				var r = mirrors.getFirst();
				r.advanceToStageForTest(Level7MirrorReflection.STAGE_REACH, 0);
				p.teleportTo(l7, r.getX() + 3.5, r.getY() - 1.2 - p.getEyeHeight(), r.getZ(), Set.of(), 90.0F, 0.0F, true);
			});
			context.waitTicks(8);
			context.takeScreenshot("l7_b11_mirror_close");
			context.runOnClient(c -> Look.setLitAuditMode(false));
			server.runCommand("effect clear @a minecraft:night_vision");
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				ServerPlayer p = player(s);
				for (var r : l7.getEntitiesOfClass(Level7MirrorReflection.class, p.getBoundingBox().inflate(100))) {
					r.discard();
				}
			});
			shoot(context, game, zone[0] + (alongX ? 0.5 : 9.5), Level7Layout.SEA_TOP - 8, zone[1] + (alongX ? 9.5 : 0.5), alongX ? 0 : 270, 10,
					"l7_b11_gravity_seam");
			double[] wallStart = new double[1];
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				p.setAttached(Level7Events.COLD, 0.0);
				wallStart[0] = Level7Layout.SURFACE_Y + 12;
				p.teleportTo(Level7.active(s), zone[0] + 0.5, wallStart[0], zone[1] + 0.5, Set.of(), 0, 0, true);
			});
			context.waitTicks(60);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				if (p.getY() < wallStart[0] - 3) throw new IllegalStateException("Fell off the water wall: y " + p.getY() + " from " + wallStart[0]);
				var in = p.level().getBlockState(p.blockPosition());
				if (!in.is(Level7Blocks.GRAVITY_WATER)) throw new IllegalStateException("Drifted out of the wall into " + in + " at " + p.blockPosition());
				p.setGameMode(GameType.SPECTATOR);
			});
			// after the swim the wall's chunks are drawn for sure
			shoot(context, game, zone[0] + (alongX ? 0.5 : 24.5), Level7Layout.SURFACE_Y + 6, zone[1] + (alongX ? 24.5 : 0.5), alongX ? 180 : 90, -12,
					"l7_b11_water_wall");

			// B12 (3A): the lifeboat waits under the ladder; board it, paddle off, no cold builds on board.
			server.runOnServer(s -> player(s).teleportTo(Level7.active(s), Level7Layout.LADDER_X + 0.5, Level7Layout.SURFACE_Y + 3,
					Level7Layout.LADDER_Z + 0.5, Set.of(), 0, 0, true));
			context.waitTicks(40); // the ladder's chunk and its entities load back in
			double[] boatStart = new double[2];
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				var boats = l7.getEntities(Level7Rafts.INFLATABLE, new net.minecraft.world.phys.AABB(
						Level7Layout.LADDER_X - 12, 115, Level7Layout.LADDER_Z - 12, Level7Layout.LADDER_X + 12, 135, Level7Layout.LADDER_Z + 12), e -> true);
				if (boats.isEmpty()) throw new IllegalStateException("No lifeboat under the rope ladder");
				var boat = boats.getFirst();
				ServerPlayer p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				p.setAttached(Level7Events.COLD, 0.0);
				p.teleportTo(l7, boat.getX(), boat.getY() + 0.5, boat.getZ(), Set.of(), 180, 10, true);
				if (!p.startRiding(boat, true, true)) throw new IllegalStateException("Could not board the lifeboat");
				boatStart[0] = boat.getX();
				boatStart[1] = boat.getZ();
			});
			context.waitTicks(10);
			context.getInput().holdKey(o -> o.keyUp);
			context.waitTicks(60);
			context.getInput().releaseKey(o -> o.keyUp);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				var boat = p.getVehicle();
				if (boat == null) throw new IllegalStateException("Fell out of the lifeboat");
				if (Math.hypot(boat.getX() - boatStart[0], boat.getZ() - boatStart[1]) < 3) throw new IllegalStateException("The lifeboat did not move");
				if (Level7Events.cold(p) > 0.0) throw new IllegalStateException("Cold built up on board: " + Level7Events.cold(p));
				boatStart[0] = boat.getX();
				boatStart[1] = boat.getZ();
				p.stopRiding();
				p.setGameMode(GameType.SPECTATOR);
			});
			shoot(context, game, boatStart[0] + 0.5, Level7Layout.SURFACE_Y + 3, boatStart[1] + 3.5, 180, 45, "l7_b12_lifeboat");
			int[] wreck = new int[3];
			server.runOnServer(s -> {
				long seed = Level7ChunkGenerator.planSeed(Level7.active(s).getChunkSource().randomState());
				for (int rx = -4; rx <= 4 && wreck[2] == 0; rx++) {
					for (int rz = -4; rz <= 4 && wreck[2] == 0; rz++) {
						var w = Level7Layout.driftWreckage(seed, rx, rz);
						if (w == null) continue;
						wreck[0] = rx * Level7Layout.REGION_SIZE + w.getFirst().x();
						wreck[1] = rz * Level7Layout.REGION_SIZE + w.getFirst().z();
						wreck[2] = 1;
						var at = new net.minecraft.core.BlockPos(wreck[0], Level7Layout.SEA_TOP, wreck[1]);
						Level7.active(s).getChunk(at);
						if (!Level7.active(s).getBlockState(at).is(Level7Blocks.BROKEN_SKIFF)) throw new IllegalStateException("No skiff at " + at + ": " + Level7.active(s).getBlockState(at));
					}
				}
			});
			if (wreck[2] == 1) {
				shoot(context, game, wreck[0] + 0.5, Level7Layout.SURFACE_Y + 4, wreck[1] + 3.5, 180, 55, "l7_b12_drift_wreckage");
			}

			// B13: the skeleton ledge south of the house, then the nearest bitten-fish ledge
			int[] ledge = new int[5];
			BlockPos[] fishSkull = new BlockPos[1];
			server.runOnServer(s -> {
				long seed = Level7ChunkGenerator.planSeed(Level7.active(s).getChunkSource().randomState());
				var l = Level7Layout.boneLedge(seed, 0, 0);
				ledge[0] = l.x();
				ledge[1] = l.z();
				ledge[2] = l.top();
				var firstJaw = Level7Layout.ledgeProps(l).stream().filter(p -> p.piece() == Level7Layout.Piece.JAWED_SKULL).findFirst().orElseThrow();
				var skull = new net.minecraft.core.BlockPos(firstJaw.x(), firstJaw.y(), firstJaw.z());
				Level7.active(s).getChunk(skull);
				var at = Level7.active(s).getBlockState(skull);
				if (!at.is(Level7Blocks.JAWED_SKULL) || !at.getFluidState().isSource()) throw new IllegalStateException("No sunken skull at " + skull + ": " + at);
				for (int r = 1; r <= 4 && ledge[4] == 0; r++) {
					for (int rx = -r; rx <= r && ledge[4] == 0; rx++) {
						for (int rz = -r; rz <= r && ledge[4] == 0; rz++) {
							var f = Level7Layout.boneLedge(seed, rx, rz);
							if (f == null || f.kind() != Level7Layout.LedgeKind.FISH) continue;
							ledge[3] = rx * Level7Layout.REGION_SIZE + f.x();
							ledge[4] = rz * Level7Layout.REGION_SIZE + f.z() + 1;
							ledge[2] = ledge[2] << 8 | f.top();
							var firstFish = Level7Layout.ledgeProps(f).stream().filter(p -> p.piece() == Level7Layout.Piece.FISH_SKULL).findFirst().orElseThrow();
							fishSkull[0] = new net.minecraft.core.BlockPos(
									rx * Level7Layout.REGION_SIZE + firstFish.x(), firstFish.y(), rz * Level7Layout.REGION_SIZE + firstFish.z());
						}
					}
				}
			});
			int skelTop = ledge[2] >> 8, fishTop = ledge[2] & 0xFF;
			shoot(context, game, ledge[0] + 0.5, skelTop + 6, ledge[1] + 9.5, 180, 25, "l7_b13_skeleton_ledge");
			shoot(context, game, ledge[0] - 9.5, skelTop + 3, ledge[1] - 0.5, 225, 20, "l7_b13_skeleton_close");
			if (ledge[4] != 0) {
				server.runOnServer(s -> player(s).teleportTo(Level7.active(s), ledge[3] + 0.5, fishTop + 5, ledge[4] + 9.5, Set.of(), 180, 25, true));
				context.waitTicks(60);
				server.runOnServer(s -> {
					var state = Level7.active(s).getBlockState(fishSkull[0]);
					if (!state.is(Level7Blocks.FISH_SKULL) || !state.getFluidState().isSource()) {
						throw new IllegalStateException("No sunken fish skull at " + fishSkull[0] + ": " + state);
					}
				});
				shoot(context, game, ledge[3] + 0.5, fishTop + 5, ledge[4] + 9.5, 180, 25, "l7_b13_fish_ledge");
			}

			// B14: the seamount's face and apron, the Level 8 cave (mouth, then its dry pocket), an abyss heap, a midnight field
			int c7 = Level7Layout.HOUSE_CENTER;
			shoot(context, game, c7 + 0.5, 42, c7 - 44.5, 0, -25, "l7_b14_seamount_face");
			shoot(context, game, c7 + 40.5, 33, c7 + 0.5, 90, 8, "l7_b14_cave_mouth");
			shoot(context, game, c7 + 19.5, 47, c7 + 0.5, 90, 12, "l7_b14_cave_dry_pocket");
			server.runOnServer(s -> {
				var dry = new net.minecraft.core.BlockPos(c7 + 14, 47, c7);
				var st = Level7.active(s).getBlockState(dry);
				if (st.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) throw new IllegalStateException("The cave's air pocket flooded: " + st);
			});
			int[] deep = new int[6];
			server.runOnServer(s -> {
				long seed = Level7ChunkGenerator.planSeed(Level7.active(s).getChunkSource().randomState());
				for (int x = 170; x < 600 && deep[2] == 0; x += 4) {
					for (int z = -300; z < 300 && deep[2] == 0; z += 4) {
						if (Level7Layout.abyssHeap(seed, x, z) > 9) {
							deep[0] = x;
							deep[1] = z;
							deep[2] = Level7Layout.seabedY(seed, x, z);
						}
					}
				}
				for (int r = 1; r <= 4 && deep[5] == 0; r++) {
					for (int rx = -r; rx <= r && deep[5] == 0; rx++) {
						for (int rz = -r; rz <= r && deep[5] == 0; rz++) {
							var l = Level7Layout.boneLedge(seed, rx, rz);
							if (l == null || l.kind() != Level7Layout.LedgeKind.MIDNIGHT) continue;
							deep[3] = rx * Level7Layout.REGION_SIZE + l.x();
							deep[4] = rz * Level7Layout.REGION_SIZE + l.z();
							deep[5] = l.top();
						}
					}
				}
			});
			if (deep[2] != 0) {
				server.runOnServer(s -> player(s).teleportTo(Level7.active(s), deep[0] + 0.5, deep[2] + 6, deep[1] + 16.5, Set.of(), 180, 20, true));
				context.waitTicks(60);
				shoot(context, game, deep[0] + 0.5, deep[2] + 6, deep[1] + 16.5, 180, 20, "l7_b14_abyss_heap");
			}
			if (deep[5] != 0) {
				server.runOnServer(s -> player(s).teleportTo(Level7.active(s), deep[3] + 0.5, deep[5] + 7, deep[4] + 18.5, Set.of(), 180, 25, true));
				context.waitTicks(60);
				shoot(context, game, deep[3] + 0.5, deep[5] + 7, deep[4] + 18.5, 180, 25, "l7_b14_midnight_field");
			}

			// B15: the crevice on to Level 8 and its carved words; the Level 9 ring; far-sea exit objects
			shoot(context, game, c7 + 15.5, 46, c7 + 0.5, 90, 10, "l7_b15_level8_crevice");
			context.waitTicks(60);
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				var crevice = new net.minecraft.core.BlockPos(c7 + 12, 45, c7);
				if (!l7.getBlockState(crevice).is(Level7Blocks.L8_CREVICE)) throw new IllegalStateException("No crevice at " + crevice);
				var words = l7.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, new net.minecraft.world.phys.AABB(crevice).inflate(4),
						e -> e.entityTags().contains(dev.noclip.backrooms.core.ExitSigns.TAG));
				if (words.isEmpty()) throw new IllegalStateException("No words beside the crevice");
				ServerPlayer p = player(s);
				var ringDoor = new net.minecraft.core.BlockPos(-Level7Layout.REGION_SIZE + Level7Layout.RING_X, Level7Layout.RING_FLOOR + 3, Level7Layout.RING_Z);
				l7.getChunk(ringDoor);
				if (!l7.getBlockState(ringDoor).is(Level7Blocks.RING_DOOR)) throw new IllegalStateException("No door on the ring's platform");
				// one refusal only: the core shows (and counts) a refusal at most once every few seconds per player
				for (String key : new String[] {"8"}) {
					if (dev.noclip.backrooms.core.LevelExits.isOpen(key)) continue;
					int before = dev.noclip.backrooms.core.LevelExits.refusals();
					var pos = key.equals("8") ? crevice : new net.minecraft.core.BlockPos(-Level7Layout.REGION_SIZE + Level7Layout.RING_X,
							Level7Layout.RING_FLOOR + 3, Level7Layout.RING_Z);
					l7.getChunk(pos);
					var state = l7.getBlockState(pos);
					p.setGameMode(GameType.SURVIVAL);
					state.useWithoutItem(l7, p, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.EAST, pos, false));
					p.setGameMode(GameType.SPECTATOR);
					if (dev.noclip.backrooms.core.LevelExits.refusals() <= before) throw new IllegalStateException("Exit to " + key + " did nothing: " + state);
				}
			});
			int ringX = -Level7Layout.REGION_SIZE + Level7Layout.RING_X;
			server.runOnServer(s -> player(s).teleportTo(Level7.active(s), ringX + 0.5, Level7Layout.RING_FLOOR + 6, Level7Layout.RING_Z + 16.5, Set.of(), 180, 15, true));
			context.waitTicks(60);
			shoot(context, game, ringX + 0.5, Level7Layout.RING_FLOOR + 6, Level7Layout.RING_Z + 16.5, 180, 15, "l7_b15_level9_ring");
			for (var kind : new Level7Layout.ExitKind[] {Level7Layout.ExitKind.HOSPITAL, Level7Layout.ExitKind.MODERN_HOUSE, Level7Layout.ExitKind.PINK_ARCH}) {
				int[] at = new int[3];
				server.runOnServer(s -> {
					long seed = Level7ChunkGenerator.planSeed(Level7.active(s).getChunkSource().randomState());
					for (int r = 1; r <= 8 && at[2] == 0; r++) {
						for (int rx = -r; rx <= r && at[2] == 0; rx++) {
							for (int rz = -r; rz <= r && at[2] == 0; rz++) {
								var site = Level7Layout.exitSite(seed, rx, rz);
								if (site == null || site.kind() != kind) continue;
								at[0] = rx * Level7Layout.REGION_SIZE + site.x();
								at[1] = rz * Level7Layout.REGION_SIZE + site.z();
								at[2] = site.y();
							}
						}
					}
				});
				if (at[2] == 0) continue;
				double cy = kind == Level7Layout.ExitKind.HOSPITAL ? at[2] + 5 : Level7Layout.SURFACE_Y + 3;
				server.runOnServer(s -> player(s).teleportTo(Level7.active(s), at[0] + 0.5, cy, at[1] + 20.5, Set.of(), 180, 10, true));
				context.waitTicks(60);
				shoot(context, game, at[0] + 0.5, cy, at[1] + 20.5, 180, 10, "l7_b15_" + kind.name().toLowerCase());
			}
			// B15 / Batch C: Orange Fog (Level 38 exit) builds real client air haze & HUD orange veil
			int[] orange = new int[3];
			server.runOnServer(s -> {
				long seed = Level7ChunkGenerator.planSeed(Level7.active(s).getChunkSource().randomState());
				for (int r = 1; r <= 12 && orange[2] == 0; r++) {
					for (int rx = -r; rx <= r && orange[2] == 0; rx++) {
						for (int rz = -r; rz <= r && orange[2] == 0; rz++) {
							var site = Level7Layout.exitSite(seed, rx, rz);
							if (site == null || site.kind() != Level7Layout.ExitKind.ORANGE_FOG) continue;
							orange[0] = rx * Level7Layout.REGION_SIZE + site.x();
							orange[1] = rz * Level7Layout.REGION_SIZE + site.z();
							orange[2] = site.y();
						}
					}
				}
				if (orange[2] == 0) throw new IllegalStateException("No ORANGE_FOG exit site within 12 regions");
				var l7 = Level7.active(s);
				var corePos = new BlockPos(orange[0], Level7Layout.SURFACE_Y + 1, orange[1]);
				l7.getChunk(corePos);
				if (!l7.getBlockState(corePos).is(Level7Blocks.FOG_CORE)) {
					throw new IllegalStateException("Expected FOG_CORE at " + corePos + ", got " + l7.getBlockState(corePos));
				}
				var p = player(s);
				p.setGameMode(GameType.SPECTATOR);
				p.teleportTo(l7, orange[0] + 0.5, Level7Layout.SURFACE_Y + 0.5, orange[1] + 0.5, Set.of(), 0, 5, true);
			});
			context.waitTicks(10);
			game.getConnection().waitForChunksDownload();
			game.getConnection().waitForChunksRender();
			context.waitFor(c -> Level7Client.orangeFogStrength() > 0.3F, 200);
			float fogNow = context.computeOnClient(c -> Level7Client.orangeFogStrength());
			if (fogNow <= 0.3F) throw new IllegalStateException("Orange fog strength did not build inside FOG_CORE: " + fogNow);
			shoot(context, game, orange[0] + 0.5, Level7Layout.SURFACE_Y + 0.5, orange[1] + 0.5, 0, 5, "l7_b15_orange_fog");

			// B16-B17: the Thing of Level 7. Comes with its tag; sees what moves, not what keeps still; lets go past the pact
			// line; turns to a flare; cannot be hurt; is never saved; too wide for the crevice; its tar words by the cave.
			if (ThingOfLevel7.seeRange(true, true, false) != 48 || ThingOfLevel7.seeRange(true, false, false) != 16
					|| ThingOfLevel7.seeRange(false, true, false) != 4 || ThingOfLevel7.seeRange(true, true, true) != 24) {
				throw new IllegalStateException("Thing sight ranges are off");
			}
			// open midnight water off the shelf: room for the diver and, 12 blocks south, for the Thing
			int[] open = new int[1];
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				for (int z = c7 + 40; z < c7 + 300 && open[0] == 0; z += 4) {
					l7.getChunk((c7) >> 4, z >> 4);
					l7.getChunk((c7) >> 4, (z + 20) >> 4);
					if (l7.noCollision(new net.minecraft.world.phys.AABB(c7 - 2, -145, z - 2, c7 + 10, -135, z + 16))
							&& l7.getFluidState(new net.minecraft.core.BlockPos(c7, -140, z)).is(net.minecraft.tags.FluidTags.WATER)) open[0] = z;
				}
				if (open[0] == 0) throw new IllegalStateException("No open midnight water south of the house");
			});
			double tx = c7 + 0.5, ty = -142, tz = open[0] + 12.5, px = c7 + 0.5, pz = open[0] + 0.5;
			ThingOfLevel7[] thing = new ThingOfLevel7[1];
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.teleportTo(Level7.active(s), px, -140, pz, Set.of(), 180, 0, true);
				p.setGameMode(GameType.SURVIVAL);
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 1200, 4));
				for (int i = 0; i < 20 && thing[0] == null; i++) thing[0] = Level7Thing.spawnNear(Level7.active(s), p);
				if (thing[0] == null) throw new IllegalStateException("No room for the Thing anywhere off the shelf");
				if (!thing[0].entityTags().contains(Level7Thing.TAG)) throw new IllegalStateException("Thing spawned without its tag");
				thing[0].snapTo(tx, ty, tz, 0, 0);
				if (thing[0].shouldBeSaved()) throw new IllegalStateException("The Thing would be saved with the level");
			});
			for (int i = 0; i < 8; i++) { // keeping still 12 blocks off: not seen
				server.runOnServer(s -> {
					thing[0].snapTo(tx, ty, tz, 0, 0);
					player(s).teleportTo(Level7.active(s), px, -140, pz, Set.of(), 180, 0, true);
				});
				context.waitTicks(5);
			}
			server.runOnServer(s -> {
				if (thing[0].target() != null) throw new IllegalStateException("The Thing saw a diver who kept still");
			});
			for (int i = 0; i < 10; i++) { // swimming across in the dark 12 blocks off: seen
				double x = px + i * 0.8;
				server.runOnServer(s -> {
					thing[0].snapTo(tx, ty, tz, 0, 0);
					player(s).teleportTo(Level7.active(s), x, -140, pz, Set.of(), 180, 0, true);
				});
				context.waitTicks(5);
			}
			server.runOnServer(s -> {
				if (!player(s).getUUID().equals(thing[0].target())) throw new IllegalStateException("The Thing did not see a moving diver: " + thing[0].mode());
				player(s).teleportTo(Level7.active(s), px, ThingOfLevel7.PACT_Y + 4, pz, Set.of(), 180, 0, true);
			});
			context.waitTicks(25);
			server.runOnServer(s -> {
				if (thing[0].target() != null) throw new IllegalStateException("The Thing followed past the pact line");
				if (thing[0].getY() + thing[0].getBbHeight() > ThingOfLevel7.PACT_Y) throw new IllegalStateException("The Thing is above the line");
				var at = thing[0].position().add(6, 2, 0);
				for (var listener : dev.noclip.backrooms.items.BackroomsConsumableItem.FLARE_LISTENERS) listener.accept(Level7.active(s), at);
				if (thing[0].mode() != ThingOfLevel7.Mode.LURED) throw new IllegalStateException("A flare did not draw the Thing");
				float health = thing[0].getHealth();
				thing[0].hurtServer(Level7.active(s), s.overworld().damageSources().playerAttack(player(s)), 50);
				if (thing[0].getHealth() < health) throw new IllegalStateException("The Thing was hurt");
				var crevice = new net.minecraft.core.BlockPos(c7 + 12, 45, c7);
				Level7.active(s).getChunk(crevice); // an unloaded chunk would count as open water and pass anything
				if (Level7.active(s).noCollision(dev.noclip.backrooms.monsters.Monsters.THING_OF_LEVEL7.getSpawnAABB(crevice.getX() + 0.5, crevice.getY(), crevice.getZ() + 0.5))) {
					throw new IllegalStateException("The Thing would fit through the crevice");
				}
				player(s).setGameMode(GameType.SPECTATOR);
				thing[0].setNoAi(true);
				thing[0].snapTo(tx, ty, tz, 90, 0);
			});
			shoot(context, game, tx - 6, ty + 3, tz + 18, 200, 10, "l7_b16_thing_side");
			shoot(context, game, tx - 30, ty + 6, tz - 4, 280, 8, "l7_b16_thing_length");
			dev.noclip.backrooms.core.ExitSigns.Hint[] tars = new dev.noclip.backrooms.core.ExitSigns.Hint[1];
			server.runOnServer(s -> {
				tars[0] = Level7Exits.tarWords(Level7ChunkGenerator.planSeed(Level7.active(s).getChunkSource().randomState()));
				BlockPos signSample = new BlockPos(10, 80, 20);
				var doorHint = Level7Exits.notAnExitHint(signSample, net.minecraft.core.Direction.SOUTH);
				if (Math.abs(doorHint.at().z - (signSample.getZ() + 0.5)) >= 0.2 || Math.abs(doorHint.at().y - (signSample.getY() + 1.35)) > 1e-6) {
					throw new IllegalStateException("Not-an-exit sign does not sit flush on door panel: " + doorHint.at());
				}
				var carHint = Level7Exits.tauHint(signSample);
				if (Math.abs(carHint.at().x - (signSample.getX() + 1.5)) > 1e-6 || Math.abs(carHint.at().z - (signSample.getZ() + 0.165)) > 1e-6) {
					throw new IllegalStateException("Car exit sign off windshield center: " + carHint.at());
				}
				int r = (Level7Exits.TAR >> 16) & 0xFF, g = (Level7Exits.TAR >> 8) & 0xFF, b = Level7Exits.TAR & 0xFF;
				if ((r + g + b) / 3 <= 0x60) throw new IllegalStateException("Tar exit hint color too dark: " + Integer.toHexString(Level7Exits.TAR));
			});
			var tar = tars[0];
			if (tar == null) throw new IllegalStateException("No rock wall in the Level 8 tunnel to write on");
			shoot(context, game, tar.at().x, tar.at().y, tar.at().z + 2.5, 180, 0, "l7_b17_tar_words");
			context.waitTicks(40);
			server.runOnServer(s -> {
				var words = Level7.active(s).getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class,
						new net.minecraft.world.phys.AABB(tar.at(), tar.at()).inflate(2), e -> e.entityTags().contains(dev.noclip.backrooms.core.ExitSigns.TAG));
				if (words.isEmpty()) throw new IllegalStateException("No tar words in the Level 8 tunnel at " + tar.at());
				var wall = net.minecraft.core.BlockPos.containing(tar.at()).relative(net.minecraft.core.Direction.NORTH);
				if (Level7.active(s).getBlockState(wall).getCollisionShape(Level7.active(s), wall).isEmpty()) {
					throw new IllegalStateException("Tar words hang in the open water at " + tar.at());
				}
				thing[0].discard();
			});

			// B18-B19: Tiny. Hears what moves (the surface loudest), not what keeps still; lets go of anyone on land or down
			// past the pact line; hitting it only opens its mouth; the horn drives it off; from land it talks.
			if (Tiny.hearRange(true, true, 0) != 96 || Tiny.hearRange(true, false, 0) != 24 || Tiny.hearRange(false, false, 0) != 8
					|| Tiny.hearRange(true, false, 1) != 36) {
				throw new IllegalStateException("Tiny's hearing ranges are off");
			}
			int[] day = new int[1];
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				for (int z = c7 + 50; z < c7 + 300 && day[0] == 0; z += 4) {
					l7.getChunk(c7 >> 4, z >> 4);
					l7.getChunk(c7 >> 4, (z + 16) >> 4);
					if (l7.noCollision(new net.minecraft.world.phys.AABB(c7 - 2, 104, z - 2, c7 + 10, 116, z + 14))
							&& l7.getFluidState(new net.minecraft.core.BlockPos(c7, 110, z)).is(net.minecraft.tags.FluidTags.WATER)) day[0] = z;
				}
				if (day[0] == 0) throw new IllegalStateException("No open daylight water south of the house");
			});
			double kx = c7 + 0.5, ky = 108, kz = day[0] + 10.5, wx = c7 + 0.5, wz = day[0] + 0.5;
			Tiny[] tiny = new Tiny[1];
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.teleportTo(Level7.active(s), wx, 110, wz, Set.of(), 180, 0, true);
				p.setGameMode(GameType.SURVIVAL);
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 1200, 4));
				Level7.active(s).getEntities(dev.noclip.backrooms.monsters.Monsters.TINY, e -> true).forEach(net.minecraft.world.entity.Entity::discard);
				for (int i = 0; i < 20 && tiny[0] == null; i++) tiny[0] = Level7Tiny.spawnNear(Level7.active(s), p);
				if (tiny[0] == null) throw new IllegalStateException("No room for Tiny anywhere");
				if (!tiny[0].entityTags().contains(Level7Tiny.TAG)) throw new IllegalStateException("Tiny spawned without its tag");
				if (tiny[0].shouldBeSaved()) throw new IllegalStateException("Tiny would be saved with the level");
			});
			java.util.function.BiConsumer<Double, Double> hold = (x, y) -> server.runOnServer(s -> {
				tiny[0].snapTo(kx, ky, kz, 0, 0);
				player(s).teleportTo(Level7.active(s), x, y, wz, Set.of(), 180, 0, true);
			});
			for (int i = 0; i < 8; i++) {
				hold.accept(wx, 110.0);
				context.waitTicks(5);
			}
			server.runOnServer(s -> {
				if (tiny[0].target() != null) throw new IllegalStateException("Tiny heard a swimmer who kept still");
			});
			for (int i = 0; i < 10; i++) {
				hold.accept(wx + i * 0.8, 110.0);
				context.waitTicks(5);
			}
			server.runOnServer(s -> {
				if (!player(s).getUUID().equals(tiny[0].target())) throw new IllegalStateException("Tiny did not hear a moving swimmer: " + tiny[0].mode());
			});
			for (int i = 0; i < 4; i++) { // on land (the house floor): let go
				server.runOnServer(s -> {
					tiny[0].snapTo(kx, ky, kz, 0, 0);
					player(s).teleportTo(Level7.active(s), c7 + 0.5, Level7Layout.SLAB_Y + 1, c7 + 0.5, Set.of(), 180, 0, true);
				});
				context.waitTicks(5);
			}
			server.runOnServer(s -> {
				if (tiny[0].target() != null) throw new IllegalStateException("Tiny kept after someone on land");
			});
			for (int i = 0; i < 10; i++) {
				hold.accept(wx + i * 0.8, 110.0);
				context.waitTicks(5);
			}
			for (int i = 0; i < 6; i++) { // down past the pact line: let go, and it stays above
				hold.accept(wx + i * 0.8, (double) Tiny.PACT_Y - 10);
				context.waitTicks(5);
			}
			server.runOnServer(s -> {
				if (tiny[0].target() != null) throw new IllegalStateException("Tiny followed below the pact line");
				player(s).teleportTo(Level7.active(s), wx, 110, wz, Set.of(), 180, 0, true);
				tiny[0].hurtServer(Level7.active(s), s.overworld().damageSources().playerAttack(player(s)), 50);
				if (tiny[0].getHealth() < tiny[0].getMaxHealth()) throw new IllegalStateException("Tiny was hurt");
				if (tiny[0].mode() != Tiny.Mode.MAW) throw new IllegalStateException("Hitting Tiny did not open its mouth: " + tiny[0].mode());
				if (Level7Tiny.sound(Level7.active(s), player(s)) < 1 || tiny[0].mode() != Tiny.Mode.FLEE) {
					throw new IllegalStateException("The horn did not drive Tiny off");
				}
			});
			context.waitTicks(40);
			server.runOnServer(s -> {
				if (tiny[0].distanceTo(player(s)) < 12) throw new IllegalStateException("Tiny did not back off from the horn");
				if (tiny[0].getY() < Tiny.PACT_Y) throw new IllegalStateException("Tiny went below the pact line");
				player(s).teleportTo(Level7.active(s), c7 + 0.5, Level7Layout.SLAB_Y + 1, c7 + 0.5, Set.of(), 180, 0, true);
			});
			context.waitTicks(5); // out of the water only once a tick has seen it
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				var said = tiny[0].interact(p, net.minecraft.world.InteractionHand.MAIN_HAND, tiny[0].position());
				if (!said.consumesAction()) throw new IllegalStateException("Tiny did not talk to someone on land: " + said);
				p.setGameMode(GameType.SPECTATOR);
				tiny[0].setNoAi(true);
				tiny[0].snapTo(kx, ky, kz, 180, 0);
			});
			shoot(context, game, kx, ky + 1.5, kz - 5, 0, 5, "l7_b18_tiny_daylight");
			server.runOnServer(s -> tiny[0].snapTo(kx, Tiny.PACT_Y + 3, kz, 180, 0));
			shoot(context, game, kx, Tiny.PACT_Y + 4.5, kz - 5, 0, 5, "l7_b18_tiny_twilight");
			server.runOnServer(s -> tiny[0].discard());

			// B21: every small event can be made to happen, and leaves its mark; the hatch's shriek calls the Thing over.
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				ServerPlayer p = player(s);
				p.teleportTo(l7, c7 + 0.5, Level7Layout.SURFACE_Y + 0.1, c7 + 60.5, Set.of(), 0, 0, true);
			});
			context.waitTicks(80); // the sea round about has its entities loaded
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				ServerPlayer p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				int before = Level7Events.deposit(p);
				for (var event : Level7Micro.Event.values()) {
					Level7Micro.odds(l7, p, Level7Layout.bandAt(p.getBlockY()), event);
					if (!Level7Micro.fire(l7, p, event)) throw new IllegalStateException("Small event " + event + " could not happen");
				}
				if (Level7Events.deposit(p) <= before) throw new IllegalStateException("The low call did not thicken the bone haze");
				for (String tag : new String[] {Level7Micro.FAR_BOAT_TAG, Level7Micro.DINGHY_TAG}) {
					if (l7.getEntities((net.minecraft.world.entity.Entity) null, p.getBoundingBox().inflate(100), e -> e.entityTags().contains(tag)).isEmpty()) {
						throw new IllegalStateException("No " + tag + " on the sea");
					}
				}
				var listener = Level7Thing.spawnNear(l7, p);
				if (listener != null && Level7Thing.hear(l7, listener.position().add(10, 0, 0), 48) < 1) throw new IllegalStateException("The Thing did not hear the hatch");
				if (listener != null) listener.discard();
			});
			context.waitTicks(25);
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				ServerPlayer p = player(s);
				var dinghies = l7.getEntities((net.minecraft.world.entity.Entity) null, p.getBoundingBox().inflate(128),
						e -> e.entityTags().contains(Level7Micro.DINGHY_TAG));
				if (dinghies.isEmpty()) throw new IllegalStateException("Dinghy disappeared after drift");
				var dinghy = dinghies.getFirst();
				var lootItems = l7.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
						p.getBoundingBox().inflate(128), e -> e.entityTags().contains(Level7Micro.DINGHY_LOOT_TAG));
				if (lootItems.size() < 2) throw new IllegalStateException("Dinghy loot items missing: " + lootItems.size());
				for (var item : lootItems) {
					double dist = Math.hypot(item.getX() - dinghy.getX(), item.getZ() - dinghy.getZ());
					if (dist > 1.2) {
						throw new IllegalStateException("Dinghy item drifted off raft deck: dist=" + dist);
					}
				}
				p.setGameMode(GameType.SPECTATOR);
			});
			shoot(context, game, c7 + 0.5, Level7Layout.SURFACE_Y + 3, c7 + 60.5, 0, 10, "l7_b21_far_boat");

			// B22: the Sunken Colossus. Platform, bridge, the banquet hall's air pocket and the captain's dry cabin are there;
			// every photo spot names itself; the drain valve empties the engine room's lower deck, then fills it again.
			int[] colossus = new int[2];
			server.runOnServer(s -> {
				int[] r = Level7Shipwreck.nearest(Level7Ship.seed(Level7.active(s)));
				colossus[0] = r[0] * Level7Layout.REGION_SIZE;
				colossus[1] = r[1] * Level7Layout.REGION_SIZE;
			});
			int sx = colossus[0], sz = colossus[1];
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				ServerPlayer p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				if (!l7.getBlockState(new BlockPos(sx + 30, Level7Layout.SURFACE_Y, sz + 97)).is(Level7Blocks.HULL_GRATE_FLOOR)) throw new IllegalStateException("No boarding platform");
				if (!l7.getBlockState(new BlockPos(sx + 124, 18, sz + 78)).isAir()) throw new IllegalStateException("The captain's cabin is not dry");
				if (!l7.getBlockState(new BlockPos(sx + 44, 120, sz + 78)).isAir()) throw new IllegalStateException("No air under the banquet hall's dome");
				if (!l7.getBlockState(new BlockPos(sx + 44, 114, sz + 78)).is(Blocks.WATER)) throw new IllegalStateException("The banquet hall is not flooded");
				BlockPos safePos = new BlockPos(sx + 128, 16, sz + 80);
				if (!l7.getBlockState(safePos).is(Level7Blocks.CAPTAIN_SAFE)) throw new IllegalStateException("No captain's safe");

				// Batch D: CAPTAIN_SAFE stays intact, gives per-player loot once (including diving helmet), ignores repeat clicks
				p.getInventory().clearContent();
				p.removeAttached(Level7CaptainSafeBlock.OPENED);
				p.teleportTo(l7, sx + 126.5, 16, sz + 80.5, Set.of(), 270, 0, true);
				var safeHit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(safePos), net.minecraft.core.Direction.WEST, safePos, false);
				l7.getBlockState(safePos).useWithoutItem(l7, p, safeHit);
				if (!l7.getBlockState(safePos).is(Level7Blocks.CAPTAIN_SAFE)) {
					throw new IllegalStateException("CAPTAIN_SAFE was destroyed when opened");
				}
				if (!p.getAttachedOrElse(Level7CaptainSafeBlock.OPENED, java.util.List.of()).contains(Level7CacheBlock.claimKey(l7, safePos))) {
					throw new IllegalStateException("CAPTAIN_SAFE did not record per-player claim");
				}
				int helmetsAfterFirst = p.getInventory().countItem(Level7Items.DIVING_HELMET);
				if (helmetsAfterFirst < 1) throw new IllegalStateException("CAPTAIN_SAFE did not grant guaranteed diving helmet");
				l7.getBlockState(safePos).useWithoutItem(l7, p, safeHit);
				if (p.getInventory().countItem(Level7Items.DIVING_HELMET) != helmetsAfterFirst) {
					throw new IllegalStateException("CAPTAIN_SAFE allowed duplicate looting by same player");
				}
				p.getInventory().clearContent();
				p.removeAttached(Level7CaptainSafeBlock.OPENED);

				// Bridge crate (Level7CacheBlock): stays intact, grants once per player, blocks repeat claims
				BlockPos bridgeCrate = new BlockPos(sx + 34, 129, sz + 75);
				if (!l7.getBlockState(bridgeCrate).is(Level7Blocks.SHIP_CRATE)) {
					throw new IllegalStateException("Expected SHIP_CRATE on bridge at " + bridgeCrate);
				}
				p.removeAttached(Level7CacheBlock.OPENED);
				p.teleportTo(l7, sx + 32.5, 129, sz + 75.5, Set.of(), 270, 0, true);
				var crateHit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(bridgeCrate), net.minecraft.core.Direction.WEST, bridgeCrate, false);
				l7.getBlockState(bridgeCrate).useWithoutItem(l7, p, crateHit);
				if (!l7.getBlockState(bridgeCrate).is(Level7Blocks.SHIP_CRATE)) {
					throw new IllegalStateException("SHIP_CRATE was destroyed when opened");
				}
				if (!p.getAttachedOrElse(Level7CacheBlock.OPENED, java.util.List.of()).contains(Level7CacheBlock.claimKey(l7, bridgeCrate))) {
					throw new IllegalStateException("SHIP_CRATE did not record per-player claim");
				}
				if (p.getInventory().isEmpty()) throw new IllegalStateException("SHIP_CRATE granted no loot");
				java.util.List<net.minecraft.world.item.ItemStack> snapshot = new java.util.ArrayList<>();
				for (int slot = 0; slot < p.getInventory().getContainerSize(); slot++) {
					snapshot.add(p.getInventory().getItem(slot).copy());
				}
				l7.getBlockState(bridgeCrate).useWithoutItem(l7, p, crateHit);
				for (int slot = 0; slot < p.getInventory().getContainerSize(); slot++) {
					if (!net.minecraft.world.item.ItemStack.matches(snapshot.get(slot), p.getInventory().getItem(slot))) {
						throw new IllegalStateException("SHIP_CRATE allowed duplicate looting on second click at slot " + slot);
					}
				}
				p.getInventory().clearContent();
				p.removeAttached(Level7CacheBlock.OPENED);

				// Captain's phonograph: right-clicking plays without breaking the block
				BlockPos phonoPos = new BlockPos(sx + 128, 16, sz + 77);
				if (!l7.getBlockState(phonoPos).is(Level7Blocks.SHIP_PHONOGRAPH)) {
					throw new IllegalStateException("Expected SHIP_PHONOGRAPH in captain's cabin at " + phonoPos);
				}
				var phonoHit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(phonoPos), net.minecraft.core.Direction.WEST, phonoPos, false);
				if (!l7.getBlockState(phonoPos).useWithoutItem(l7, p, phonoHit).consumesAction()
						|| !l7.getBlockState(phonoPos).is(Level7Blocks.SHIP_PHONOGRAPH)) {
					throw new IllegalStateException("SHIP_PHONOGRAPH interaction failed or broke block");
				}

				for (String recipeName : new String[] {"l7_wooden_raft", "l7_inflatable_raft", "l7_air_horn",
						"l7_thermal_pack", "l7_ballast_weight", "l7_diving_helmet"}) {
					var rk = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, Level7.id(recipeName));
					if (s.getRecipeManager().byKey(rk).isEmpty()) {
						throw new IllegalStateException("Missing Level 7 recipe in server RecipeManager: " + recipeName);
					}
				}

				p.setAttached(Level7Ship.PHOTOGRAPHED, 0);
				for (var spotZone : Level7Shipwreck.ZONES) {
					var eye = new Vec3(sx + spotZone.focusX(), spotZone.focusY(), sz + spotZone.focusZ() - 1.5);
					var spot = Level7Ship.spot(l7, p, eye, new Vec3(0, 0, 1));
					if (spot == null || !spot.id().equals(spotZone.id())) throw new IllegalStateException("Spot " + spotZone.id() + " read as " + spot);
				}
				if (p.getAttachedOrElse(Level7Ship.PHOTOGRAPHED, 0) != 0xFFF) throw new IllegalStateException("Not all 12 spots counted");
				// Staring away/down at floor in Captain's Cabin must NOT register as photo spot
				var captainMiss = Level7Ship.spot(l7, p, new Vec3(sx + 119.5, 18.0, sz + 80.5), new Vec3(0, -1, 0));
				if (captainMiss != null) throw new IllegalStateException("Staring at cabin floor falsely matched spot: " + captainMiss);
				BlockPos valve = new BlockPos(sx + Level7Shipwreck.VALVE_X, Level7Shipwreck.VALVE_Y, sz + Level7Shipwreck.VALVE_Z);
				BlockPos deck = valve.offset(-6, 2, 0);
				if (!l7.getBlockState(valve).is(Level7Blocks.DRAIN_VALVE)) throw new IllegalStateException("No drain valve at " + valve);
				if (!l7.getBlockState(deck).is(Blocks.WATER)) throw new IllegalStateException("Engine room's lower deck not flooded: " + l7.getBlockState(deck));
				Level7Ship.drain(l7, valve, true);
				if (!l7.getBlockState(deck).isAir()) throw new IllegalStateException("The valve did not drain the lower deck");
				Level7Ship.drain(l7, valve, false);
				if (!l7.getBlockState(deck).is(Blocks.WATER)) throw new IllegalStateException("The lower deck did not fill again");
				p.setGameMode(GameType.SPECTATOR);
			});
			shoot(context, game, sx - 9.5, 140, sz + 110.5, 221, -8, "l7_b22_bow");
			shoot(context, game, sx + 30.5, Level7Layout.SURFACE_Y + 1, sz + 98.5, 180, 0, "l7_b22_boarding");
			shoot(context, game, sx + 34.5, 129, sz + 80.5, 90, 0, "l7_b22_bridge");
			shoot(context, game, sx + 47.5, 119, sz + 80.5, 90, 25, "l7_b22_banquet");
			shoot(context, game, sx + 57.5, 94, sz + 82.5, 150, -55, "l7_b22_staircase");
			shoot(context, game, sx + 81.5, 75, sz + 80.5, 90, 10, "l7_b22_engine");
			shoot(context, game, sx + 95.5, 59, sz + 80.5, 90, -10, "l7_b22_hold");
			shoot(context, game, sx + 90.5, 64, sz + 50.5, 0, 0, "l7_b22_gash");
			shoot(context, game, sx + 146.5, 26, sz + 96.5, 180, 0, "l7_b22_propeller");
			shoot(context, game, sx + 119.5, 17, sz + 80.5, 270, 10, "l7_b22_captain");

			// The refit: pages, lamps and props in the rooms, a furnished cabin off the open hull, the anchor on the floor.
			int[] refit = new int[5];
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				long seed = Level7Ship.seed(l7);
				int rx = Math.floorDiv(sx, Level7Layout.REGION_SIZE), rz = Math.floorDiv(sz, Level7Layout.REGION_SIZE);
				refit[4] = Level7Layout.seabedY(seed, sx + 13, sz + 84);
				var page = Level7Shipwreck.ROOM_PAGES.getFirst();
				if (!l7.getBlockState(new BlockPos(sx + page.x(), page.y(), sz + page.z())).is(Level7Blocks.SHIP_LOG)) throw new IllegalStateException("No log on the bridge");
				var roomLamp = Level7Shipwreck.ROOM_LAMPS.getFirst();
				if (!l7.getBlockState(new BlockPos(sx + roomLamp.x(), roomLamp.y(), sz + roomLamp.z())).is(Level7Blocks.EMERGENCY_LIGHT)) throw new IllegalStateException("No lamp on the bridge");
				if (!l7.getBlockState(new BlockPos(sx + 26, 129, sz + 80)).is(Level7Blocks.HELM_WHEEL)) throw new IllegalStateException("No helm");
				for (int i = 0; i < Level7Shipwreck.CABINS.size(); i++) {
					var kind = Level7Shipwreck.cabinKind(seed, rx, rz, i);
					if (kind == Level7Shipwreck.CabinKind.NONE || kind == Level7Shipwreck.CabinKind.COLLAPSED) continue;
					if (Level7Shipwreck.roll(seed, rx, rz, 350 + i, 20) >= 7) continue; // a cabin whose lamp is lit: does it read in the dark?
					int[] eye = Level7Shipwreck.cabinPoint(i, 4, 2, 6);
					refit[0] = sx + eye[0];
					refit[1] = eye[1];
					refit[2] = sz + eye[2];
					refit[3] = Level7Shipwreck.doorHigh(i) ? 180 : 0;
					var furnish = Level7Shipwreck.furnishing(i, kind).getFirst();
					BlockPos at = new BlockPos(sx + furnish.x(), furnish.y(), sz + furnish.z());
					if (l7.getBlockState(at).isAir() || l7.getBlockState(at).is(Blocks.WATER)) throw new IllegalStateException("Cabin " + i + " " + kind + " empty at " + at);
					break;
				}
			});
			shoot(context, game, sx + 59.5, 107, sz + 70.5, 90, 5, "l7_b22r_promenade");
			shoot(context, game, refit[0] + 0.5, refit[1], refit[2] + 0.5, refit[3], 15, "l7_b22r_cabin");
			shoot(context, game, sx + 70.5, 86, sz + 80.5, 90, 20, "l7_b22r_hull");
			shoot(context, game, sx + 13.5, refit[4] + 6, sz + 96.5, 180, 8, "l7_b22r_anchor");

			// Inside the house looking at the door, then out over the porch hole looking down at the sea.
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, Level7Layout.SLAB_Y + 1, Level7Layout.HOUSE_MIN + 1.5, 0, 10, "l7_b02_house_door");
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, Level7Layout.SLAB_Y + 1.5, Level7Layout.DOOR_Z - 0.5, 0, 70, "l7_b02_porch_down");
			shoot(context, game, Level7Layout.HOUSE_CENTER + 45.5, Level7Layout.SURFACE_Y + 14, Level7Layout.HOUSE_CENTER + 45.5, 135, 18, "l7_b02_sea_overview");
			// 2026-12-08 the house shell: door side and east gable from off the south-east corner, and its underside from the sea
			shoot(context, game, Level7Layout.HOUSE_CENTER + 11.5, Level7Layout.SLAB_Y + 3, Level7Layout.HOUSE_CENTER + 13.5, 140, 8, "l7_house_shell");
			shoot(context, game, Level7Layout.HOUSE_CENTER - 2.5, Level7Layout.SURFACE_Y + 1, Level7Layout.HOUSE_CENTER + 10.5, 180, -38, "l7_house_underside");
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, Level7Layout.SURFACE_Y + 12, Level7Layout.HOUSE_CENTER + 44.5, 180, 40, "l7_b02_shelf_edge");
			// B03: underwater lit audit sees through the water; the play shot stays murky.
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, 104, Level7Layout.HOUSE_CENTER + 52.5, 180, 15, "l7_b03_underwater_cliff");

			// B05: the four bands seen from the open water off the shelf, looking back at the cliff; each darker and closer.
			// The cliff foot is at most 36 blocks out; 8 more puts it at daylight-fog distance (the deep bands hide it).
			double off = Level7Layout.HOUSE_CENTER + 44.5;
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, 112, off, 180, 5, "l7_b05_band_daylight");
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, (Level7Layout.TWILIGHT_MIN_Y + Level7Layout.DAYLIGHT_MIN_Y) / 2, off, 180, 5, "l7_b05_band_twilight");
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, (Level7Layout.MIDNIGHT_MIN_Y + Level7Layout.TWILIGHT_MIN_Y) / 2, off, 180, 5, "l7_b05_band_midnight");
			int[] floor = new int[1];
			server.runOnServer(s -> Level7.active(s).getChunk(Level7Layout.HOUSE_CENTER >> 4, (int) off >> 4));
			server.runOnServer(s -> floor[0] = Level7.active(s).getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,
					Level7Layout.HOUSE_CENTER, (int) off));
			shoot(context, game, Level7Layout.HOUSE_CENTER + 0.5, Math.min(Level7Layout.MIDNIGHT_MIN_Y - 1.5, floor[0] + 2.5), off, 180, 20,
					"l7_b05_band_abyss");
			// light shafts falling through the porch hole, and the bone haze and foam around the post on the surface
			shoot(context, game, Level7Layout.DOOR_X + 0.5, 125.2, Level7Layout.LADDER_Z + 4.5, 180, -12, "l7_b05_light_shafts");
			shoot(context, game, Level7Layout.DOOR_X + 4.5, Level7Layout.SURFACE_Y + 3, Level7Layout.LADDER_Z + 7.5, 145, 28, "l7_b05_surface_haze");

			shoot(context, game, Level7Layout.LADDER_X - 1.0, Level7Layout.SURFACE_Y + 1.5, Level7Layout.LADDER_Z + 3.5, 205, 5, "l7_b07_rope_ladder");

			// B05: standing outdoors on the roof ridge, bone dust settles on the skin; the sea washes it off; the grit shows.
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				p.setAttached(Level7Events.SKIN_DEPOSIT, 0);
				p.teleportTo(Level7.active(s), Level7Layout.HOUSE_CENTER + 0.5, Level7Layout.HOUSE_RIDGE_Y + 1, Level7Layout.HOUSE_CENTER + 0.5,
						Set.of(), 90, 0, true);
			});
			context.waitTicks(70);
			server.runOnServer(s -> {
				int d = Level7Events.deposit(player(s));
				if (d < 2) throw new IllegalStateException("No bone dust settled after 3 s outdoors: " + d);
				player(s).setAttached(Level7Events.SKIN_DEPOSIT, 85);
			});
			context.waitTicks(10);
			context.takeScreenshot("l7_b05_skin_grit");
			server.runOnServer(s -> player(s).teleportTo(Level7.active(s), Level7Layout.HOUSE_CENTER + 0.5, 110, Level7Layout.HOUSE_CENTER + 52.5,
					Set.of(), 180, 0, true));
			context.waitTicks(50);
			server.runOnServer(s -> {
				int d = Level7Events.deposit(player(s));
				if (d > 80) throw new IllegalStateException("The sea did not wash the bone dust off: " + d);
			});

			// B06: in the open sea the cold builds, the breath barely drops, the water lifts you and you swim faster.
			double[] start = new double[1];
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.setAttached(Level7Events.COLD, 0.0);
				p.setAirSupply(p.getMaxAirSupply());
				p.teleportTo(Level7.active(s), Level7Layout.HOUSE_CENTER + 0.5, 110, Level7Layout.HOUSE_CENTER + 52.5, Set.of(), 0, 0, true);
				start[0] = 110;
			});
			context.waitTicks(100);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				if (Level7Events.cold(p) <= 0.0) throw new IllegalStateException("No cold after 5 s in the sea");
				if (p.getAirSupply() < p.getMaxAirSupply() - 20) throw new IllegalStateException("Breath not stretched: " + p.getAirSupply());
				if (p.getY() < start[0] + 1.0) throw new IllegalStateException("The water did not lift an idle swimmer: y=" + p.getY());
				if (!Level7Events.hasSwimBonus(p)) throw new IllegalStateException("No ultra-pure water swim bonus");
				// Indoors the cold goes away.
				p.setAttached(Level7Events.COLD, 40.0);
				p.teleportTo(Level7.active(s), Level7Layout.HOUSE_CENTER + 0.5, Level7Layout.SLAB_Y + 1, Level7Layout.HOUSE_CENTER + 0.5,
						Set.of(), 0, 0, true);
			});
			context.waitTicks(50);
			server.runOnServer(s -> {
				if (Level7Events.cold(player(s)) > 34.0) throw new IllegalStateException("No warming indoors: " + Level7Events.cold(player(s)));
			});
			// Deep cold shows frost (never a vanilla freeze); abyss pressure takes half hearts but stops before killing.
			int[] abyss = new int[1];
			server.runOnServer(s -> Level7.active(s).getChunk((Level7Layout.HOUSE_CENTER + 300) >> 4, (Level7Layout.HOUSE_CENTER + 300) >> 4));
			server.runOnServer(s -> abyss[0] = Level7.active(s).getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,
					Level7Layout.HOUSE_CENTER + 300, Level7Layout.HOUSE_CENTER + 300) + 2);
			float[] health = new float[1];
			for (int i = 0; i < 12; i++) {
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					if (health[0] == 0) {
						p.setHealth(p.getMaxHealth());
						p.getFoodData().setFoodLevel(10); // below natural regeneration, which would heal the hurt back
						p.getFoodData().setSaturation(0);
						health[0] = p.getHealth();
					}
					// The deep's monsters (B16-B19) would otherwise come for the test player here and kill them.
					Level7.active(s).getEntities(dev.noclip.backrooms.monsters.Monsters.TINY, e -> true).forEach(net.minecraft.world.entity.Entity::discard);
					Level7.active(s).getEntities(dev.noclip.backrooms.monsters.Monsters.THING_OF_LEVEL7, e -> true).forEach(net.minecraft.world.entity.Entity::discard);
					p.setAttached(Level7Events.COLD, 96.0);
					p.teleportTo(Level7.active(s), Level7Layout.HOUSE_CENTER + 300.5, abyss[0], Level7Layout.HOUSE_CENTER + 300.5,
							Set.of(), 0, 0, true);
				});
				context.waitTicks(20);
			}
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				if (p.getTicksFrozen() <= 0) throw new IllegalStateException("No frost at deep cold");
				if (p.getHealth() >= health[0]) throw new IllegalStateException("Abyss pressure and deep cold never hurt: " + p.getHealth() + " from " + health[0]
						+ " in " + p.level().dimension().identifier() + " y=" + p.getY() + " water=" + p.isInWater() + " riding=" + p.isPassenger()
						+ " cold=" + Level7Events.cold(p) + " invulnerable=" + p.invulnerableTime + " mode=" + p.gameMode());
				if (p.isDeadOrDying()) throw new IllegalStateException("Pressure or cold killed the player");
				p.setAttached(Level7Events.COLD, 0.0);
				p.setHealth(p.getMaxHealth());
				p.setTicksFrozen(0);

				// Batch C: survival gear (ballast sink, thermal pack warmth, diving helmet) and l7_wet_photo / loot tables
				if (!net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(Level7.id("l7_wet_photo"))) {
					throw new IllegalStateException("l7_wet_photo item missing from registry");
				}
				for (String tbl : new String[] {"blocks/l7_office_cabinet", "blocks/l7_captain_safe", "blocks/l7_house_chest",
						"blocks/l7_tower_locker", "blocks/l7_reef_cache", "blocks/l7_ship_crate", "blocks/l7_wreck_crate"}) {
					var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, Level7.id(tbl));
					if (s.reloadableRegistries().getLootTable(key) == net.minecraft.world.level.storage.loot.LootTable.EMPTY) {
						throw new IllegalStateException("Empty/broken loot table: " + tbl);
					}
				}
				p.setAttached(Level7Events.COLD, 70.0);
				p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Level7Items.THERMAL_PACK));
				p.getMainHandItem().use(Level7.active(s), p, net.minecraft.world.InteractionHand.MAIN_HAND);
				if (Level7Events.cold(p) > 30.0 || Level7Events.warmthSeconds(p) <= 0) {
					throw new IllegalStateException("Thermal pack failed: cold=" + Level7Events.cold(p)
							+ " warmth=" + Level7Events.warmthSeconds(p));
				}
				p.setAttached(Level7Events.WARMTH_SECONDS, 0);
				p.setAttached(Level7Events.COLD, 0.0);
				p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(Level7Items.DIVING_HELMET));
				if (!Level7Items.isWearingDivingHelmet(p) || Level7Survival.pressure(Level7Layout.Band.ABYSS, true) != 2) {
					throw new IllegalStateException("Diving helmet check failed");
				}
				p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.ItemStack.EMPTY);

				// Holding ballast weight counters buoyancy and makes the swimmer sink in open water
				p.setGameMode(GameType.SURVIVAL);
				p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Level7Items.BALLAST_WEIGHT));
				p.teleportTo(Level7.active(s), Level7Layout.HOUSE_CENTER + 0.5, 110, Level7Layout.HOUSE_CENTER + 52.5, Set.of(), 0, 0, true);
			});
			context.waitTicks(30);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				Level7.active(s).getEntities(dev.noclip.backrooms.monsters.Monsters.TINY, e -> true).forEach(net.minecraft.world.entity.Entity::discard);
				Level7.active(s).getEntities(dev.noclip.backrooms.monsters.Monsters.THING_OF_LEVEL7, e -> true).forEach(net.minecraft.world.entity.Entity::discard);
				if (p.getY() >= 109.6) throw new IllegalStateException("Ballast weight did not sink swimmer: y=" + p.getY());
				p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
			});

			// B07 (2A): walk out of the door in survival; the view tips over, the sea takes you, no damage, no snag.
			int plungesBefore = context.computeOnClient(c -> Level7Client.plunges());
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				p.setHealth(p.getMaxHealth());
				p.teleportTo(Level7.active(s), Level7Layout.DOOR_X + 0.5, Level7Layout.SLAB_Y + 1, Level7Layout.DOOR_Z - 1.5,
						Set.of(), 0, 0, true);
			});
			context.waitTicks(10);
			context.getInput().holdKey(o -> o.keyUp);
			context.waitTicks(16);
			context.takeScreenshot("l7_b07_plunge_midair");
			server.waitFor(s -> player(s).isInWater(), 80);
			context.getInput().releaseKey(o -> o.keyUp);
			context.waitTicks(20);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				if (p.getHealth() < p.getMaxHealth()) throw new IllegalStateException("Falling into the sea hurt: " + p.getHealth());
			});
			if (context.computeOnClient(c -> Level7Client.plunges()) <= plungesBefore) {
				throw new IllegalStateException("Stepping over the threshold did not play the plunge");
			}

			// The rope ladder hangs from the threshold to the shelf; climb it facing north and step west into the doorway.
			server.runOnServer(s -> {
				var l7 = Level7.active(s);
				for (int y = Level7Layout.SEA_TOP; y <= Level7Layout.SLAB_Y; y++) {
					var pos = new net.minecraft.core.BlockPos(Level7Layout.LADDER_X, y, Level7Layout.LADDER_Z);
					if (!l7.getBlockState(pos).is(Level7Blocks.ROPE_LADDER)) throw new IllegalStateException("No rope ladder at " + pos);
				}
				player(s).teleportTo(l7, Level7Layout.LADDER_X + 0.5, Level7Layout.SEA_TOP - 0.5, Level7Layout.LADDER_Z + 0.5, Set.of(), 180, 0, true);
			});
			context.waitTicks(5);
			context.getInput().holdKey(o -> o.keyUp);
			server.waitFor(s -> player(s).getY() >= Level7Layout.SLAB_Y + 0.5, 200);
			context.getInput().holdKey(o -> o.keyLeft);
			server.waitFor(s -> player(s).getZ() < Level7Layout.DOOR_Z + 0.2 && player(s).getY() >= Level7Layout.SLAB_Y + 1, 80);
			context.getInput().releaseKey(o -> o.keyUp);
			context.getInput().releaseKey(o -> o.keyLeft);

			// Leave for Level 6; the empty Level 7 is deleted after its idle time.
			server.runOnServer(s -> player(s).setGameMode(GameType.SPECTATOR));
			server.runOnServer(s -> LevelExits.use(player(s), "6"));
			server.waitFor(s -> Level6.is(player(s).level()), 120);
			context.waitTicks(25);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				if (p.hasAttached(Level7Events.COLD) || p.hasAttached(Level7Events.SKIN_DEPOSIT) || Level7Events.hasSwimBonus(p)) {
					throw new IllegalStateException("Level 7 state stayed on the player after leaving");
				}
			});
			server.waitFor(s -> Level7.active(s) == null, 400);
		} finally {
			context.runOnClient(c -> Look.setLitAuditMode(false));
		}
	}

	private static void shoot(ClientGameTestContext context, TestSingleplayerContext game,
			double x, double y, double z, float yaw, float pitch, String name) {
		var server = game.getServer();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SPECTATOR);
			p.teleportTo(Level7.active(s), x, y, z, Set.of(), yaw, pitch, true);
		});
		game.getConnection().waitForChunksDownload();
		game.getConnection().waitForChunksRender();
		context.waitTicks(6);
		context.runOnClient(c -> Look.setLitAuditMode(true));
		server.runCommand("effect give @a minecraft:night_vision 10 0 true");
		context.waitTicks(6);
		context.takeScreenshot(name + "_lit_audit");
		context.runOnClient(c -> Look.setLitAuditMode(false));
		server.runCommand("effect clear @a minecraft:night_vision");
		context.waitTicks(6);
		context.takeScreenshot(name + "_play");
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
