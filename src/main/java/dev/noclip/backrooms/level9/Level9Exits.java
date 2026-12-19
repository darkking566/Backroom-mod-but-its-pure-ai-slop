package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.ExitSigns;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.RoadWalk.Walk;
import dev.noclip.backrooms.level9.Level9Sites.Kind;
import dev.noclip.backrooms.level9.Level9Sites.Site;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * Level 9's ways out (五.2) and the words by them (core.ExitSigns, rewritten, not copied): the watch's rules on the lamp
 * posts (四.2), the miles left on the highway's arrow signs, and a line by each exit Level9Sites draws. Once a second
 * each player's walks along the highway and the power line are counted (Level9Highway) and the exits under their feet
 * are tried; each exit is tried at most every ten seconds, so a refusal is not repeated every step.
 */
final class Level9Exits {
	/** Notice paper, faded under the sodium light. */
	/** The medical center's red cross. */
	private static final int CLINIC_RED = 0xD02020;
	private static final int PAPER = 0xD8D2BC;
	/** The rules a post may carry (graffiti.noclip_backrooms.exit.l9.rule_N); the last few are the twisted ones. */
	static final int RULES = 8;
	/** About a third of the lamp posts carry a notice. */
	static final double NOTICE_CHANCE = 0.35;

	/** The arrow signs' white paint. */
	private static final int SIGN_PAINT = 0xF2F2EA;
	/** Ticks between tries of one exit. */
	static final int RETRY = 200;
	/** Each try at the end of the power line has this chance (四.6, 有機率). */
	static final double WIRE_CHANCE = 0.3;
	/** Crouching on the crack this many seconds (五.2: 3 秒). */
	static final int CRACK_SECONDS = 3;

	/** Per player: their walk along a highway, and along a power line. */
	private static final Map<UUID, Walk> HIGHWAY = ServerState.track(new HashMap<>()), WIRE = ServerState.track(new HashMap<>());
	/** Per player: when each exit was last tried (game time), and seconds crouched on the crack. */
	private static final Map<UUID, Map<String, Long>> TRIED = ServerState.track(new HashMap<>());
	private static final Map<UUID, Integer> CROUCHED = ServerState.track(new HashMap<>());

	private Level9Exits() {
	}

	static void register() {
		ExitSigns.level(Level9::is, PAPER).extra(Level9Exits::planned).register();
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player) leave(player);
		});
	}

	/** Leaving the level or dying: the walks start over (四.6). */
	static void leave(ServerPlayer player) {
		HIGHWAY.remove(player.getUUID());
		WIRE.remove(player.getUUID());
		CROUCHED.remove(player.getUUID());
	}

	static Walk highwayWalk(ServerPlayer player) {
		return HIGHWAY.get(player.getUUID());
	}

	/** Sets a player's highway walk (the acceptance test starts one near the end instead of walking 16,000 blocks). */
	static void setHighwayWalk(ServerPlayer player, Walk walk) {
		HIGHWAY.put(player.getUUID(), walk);
	}

	/** Once a second in Level 9. */
	static void second(ServerPlayer player, ServerLevel level) {
		if (player.isSpectator()) return;
		long seed = Level9Events.seed(level), now = level.getGameTime();
		UUID id = player.getUUID();
		double x = player.getX(), z = player.getZ();
		Level9Layout.Highway h = Level9Highway.at(seed, x, z);
		Walk walk = h == null ? null : Level9Highway.next(HIGHWAY.get(id), Level9Highway.key(h), h.progress(z), Level9Highway.sideways(h, x), 1);
		if (walk == null) HIGHWAY.remove(id);
		else HIGHWAY.put(id, walk);
		if (walk != null && Level9Highway.arrived(walk, h.length())) tryExit(player, "11", now);

		int[] wire = Level9Highway.wire(seed, (int) Math.floor(x), (int) Math.floor(z), (int) Level9Highway.SLACK);
		Walk along = wire == null ? null : Level9Highway.next(WIRE.get(id), (long) wire[2] << 32 ^ (wire[0] & 0xFFFFFFFFL), wire[1],
				Math.abs(z - wire[0]), 1);
		if (along == null) WIRE.remove(id);
		else WIRE.put(id, along);
		if (along != null && along.best() >= Level9Highway.WIRE_WALK && along.walked() >= Level9Highway.WIRE_WALK
				&& tryExit(player, "113:roll", now) && level.getRandom().nextDouble() < WIRE_CHANCE) {
			LevelExits.use(player, "113");
		}

		BlockPos feet = player.blockPosition();
		Site site = Level9ChunkGenerator.column(seed, feet.getX(), feet.getZ(), false).site();
		int crouched = 0;
		if (site != null) {
			switch (site.kind()) {
				case AIRPORT -> {
					if (Level9Highway.inside(new int[] {site.a(), site.b()})) tryExit(player, "36", now);
				}
				case FIELD -> {
					if (site.a() >= Level9Sites.FIELD_FROM + 6 && Math.abs(site.b()) <= 4) tryExit(player, "10", now);
				}
				case SNOW -> {
					if (site.a() == 0 && site.b() == 0 && feet.getY() <= site.floor() + 2) tryExit(player, "9.1", now);
				}
				case PLAYGROUND -> {
					if (Level9Back.inTube(site, feet.getY() - site.floor())) tryExit(player, "283", now);
				}
				case GREENHOUSE -> {
					if (Level9Back.inGreenhouse(site)) tryExit(player, "13_fd", now);
				}
				case CRACK -> {
					if (player.isCrouching() && level.getBlockState(feet.below()).is(Level9Blocks.CRACKED_ASPHALT)) {
						crouched = CROUCHED.getOrDefault(id, 0) + 1;
						if (crouched >= CRACK_SECONDS) {
							crouched = 0;
							tryExit(player, "60", now);
						}
					}
				}
				default -> {
				}
			}
		}
		if (crouched == 0) CROUCHED.remove(id);
		else CROUCHED.put(id, crouched);
	}

	/** Tries an exit unless it was tried in the last ten seconds; a key with ':' only takes the turn (the 113 roll). */
	private static boolean tryExit(ServerPlayer player, String key, long now) {
		Map<String, Long> tried = TRIED.computeIfAbsent(player.getUUID(), u -> new HashMap<>());
		Long last = tried.get(key);
		if (last != null && now - last < (key.endsWith(":roll") ? RETRY * 6 : RETRY) && now >= last) return false;
		tried.put(key, now);
		if (!key.contains(":")) LevelExits.use(player, key);
		return true;
	}

	private static List<ExitSigns.Hint> planned(ServerLevel level, ChunkPos chunk) {
		long seed = Level9Events.seed(level);
		List<ExitSigns.Hint> out = new ArrayList<>();
		for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
			for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
				Level9ChunkGenerator.Column c = Level9ChunkGenerator.column(seed, x, z, false);
				ExitSigns.Hint hint = notice(seed, c);
				if (hint != null) out.add(hint);
				if (c.site() != null) words(seed, c, out);
				else homes(seed, c, out);
				Level9Layout.Mouth m = c.mouth();
				// #11: the expedition's wet note in the trees by the trail up from Level 8
				if (m != null && c.offset() == Level9Layout.MOUTH_DEPTH - 12 && c.along() == m.trailAlong() + 2) {
					out.add(ExitSigns.onFloor("l9.expedition_note", new BlockPos(x, c.ground() + 1, z), facingAcross(c)));
				}
			}
		}
		return out;
	}

	/** Chance an empty house has the lost one's notebook on its living room floor (#12). */
	static final double NOTEBOOK = 0.04;

	/**
	 * A house's words: its number by the front door (#4: numbers start again each block; a repeated stretch's houses all
	 * carry the same one), and now and then the notebook in an empty one (#12).
	 */
	static void homes(long seed, Level9ChunkGenerator.Column c, List<ExitSigns.Hint> out) {
		var s = c.street();
		if (c.band() != Level9Layout.Band.LOTS || s == null) return;
		int[] lot = Level9Houses.lotOf(c);
		Level9Houses.House h = lot == null ? null : Level9Houses.house(seed, s, lot[0]);
		if (h == null) return;
		if (lot[1] == Level9Layout.DOOR_U + 1 && lot[2] == Level9Houses.V0) {
			out.add(withArgs(ExitSigns.onWall("l9.house_number", new BlockPos(c.x(), h.floor() + 3, c.z()), facingAcross(c), 20),
					List.of(houseNumber(s, lot[0], h.run()))));
		}
		if (h.kind() == Level9Houses.Kind.SHELL
				&& Level9Layout.unit(seed, s.line() * 2 + (s.vertical() ? 1 : 0), s.seg() * 16 + lot[0] * 2 + (s.side() > 0 ? 1 : 0), 89) < NOTEBOOK) {
			Level9Houses.Room r = h.rooms().getFirst();
			if (lot[1] == (r.u0() + r.u1()) / 2 && lot[2] == (r.v0() + r.v1()) / 2) {
				out.add(ExitSigns.onFloor("l9.lost_notebook", new BlockPos(c.x(), h.floor() + 2, c.z()), facingAcross(c)));
			}
		}
	}

	static int houseNumber(Level9Layout.Street s, int lot, boolean run) {
		return (Math.floorMod(s.seg(), 9) + 1) * 100 + (run ? 0 : lot * 2) + (s.side() > 0 ? 1 : 2);
	}

	private static ExitSigns.Hint withArgs(ExitSigns.Hint h, List<Object> args) {
		return new ExitSigns.Hint(h.key(), h.at(), h.facing(), h.floor(), h.width(), h.color(), args);
	}

	/** The words a place's column carries, if any. */
	static void words(long seed, Level9ChunkGenerator.Column c, List<ExitSigns.Hint> out) {
		Site site = c.site();
		int x = c.x(), z = c.z(), g = c.ground();
		switch (site.kind()) {
			case SIGN -> {
				var h = site.highway();
				double p = h.progress(z);
				Vec3 at = new Vec3(x + 0.5 - 0.08, g + Level9Highway.SIGN_HEIGHT + 0.62, z + 0.5);
				out.add(new ExitSigns.Hint("l9.highway_miles", at, Direction.WEST, false, 60, SIGN_PAINT,
						List.of(Level9Highway.milesLeft(seed, h, p))));
				if (Math.round(p) == 0) out.add(ExitSigns.onFloor("l9.follow_arrows", new BlockPos(x - 1, g + 1, z), Direction.WEST));
			}
			case AIRPORT -> {
				if (site.a() == Level9Highway.TERMINAL_NEAR && site.b() == 0) {
					out.add(ExitSigns.onWall("l9.flights_cancelled", new BlockPos(x, site.floor() + 4, z), Direction.EAST, 90));
				}
			}
			case CRACK -> {
				if (site.a() == 0 && site.b() == 0) out.add(ExitSigns.onFloor("l9.road_below", new BlockPos(x, g + 1, z), facingAcross(c)));
			}
			case TRAIL -> {
				if (site.a() == Level9Sites.TRAIL_FROM && site.b() == 0) out.add(ExitSigns.onFloor("l9.field_way", new BlockPos(x, g + 1, z), facingAcross(c)));
			}
			case WIRE -> {
				if (site.a() == Level9Highway.POLE_EVERY) out.add(ExitSigns.onWall("l9.wire_plate", new BlockPos(x, g + 3, z), Direction.EAST, 60));
			}
			case SNOW -> {
				if (site.a() == 0 && site.b() == -1) out.add(ExitSigns.onWall("l9.snow_squeeze", new BlockPos(x, g + 3, z), Direction.NORTH, 60));
			}
			case CLUMP -> {
				if (site.a() == Level9Back.DOOR_U - 3 && site.b() == 1) out.add(ExitSigns.onWall("l9.clump_warning", new BlockPos(x, site.floor() + 2, z), facingAcross(c), 70));
			}
			case PLAYGROUND -> {
				if (site.a() == Level9Back.TUBE_U0 - 2 && site.b() == Level9Back.TUBE_V) out.add(ExitSigns.onFloor("l9.tube_white", new BlockPos(x, site.floor() + 1, z), facingAcross(c)));
			}
			case GREENHOUSE -> {
				if (site.a() == Level9Back.DOOR_U - 3 && site.b() == 2) out.add(ExitSigns.onWall("l9.greenhouse_warm", new BlockPos(x, site.floor() + 2, z), facingAcross(c), 60));
			}
			case PLACE -> {
				// Each settlement's words: Site 9.3's notice board, the medical center's and the shop's names on the front wall
				// left of the doorway, read from the yard; the tree house's rule on the path in from the gate.
				Level9Places.Kind kind = Level9Places.of(seed, c.street()).kind();
				if (kind == Level9Places.Kind.MEGCN || kind == Level9Places.Kind.DAWN) {
					if (site.a() == Level9Places.DOORWAY - 3 && site.b() == 2) {
						String key = kind == Level9Places.Kind.DAWN ? "l9.dawn_sign" : "l9.megcn_sign";
						out.add(ExitSigns.onWall(key, new BlockPos(x, site.floor() + 3, z), facingAcross(c), 90));
					}
				} else if (kind == Level9Places.Kind.S94 && site.b() == Level9Places.BV1 && (site.a() == 20 || site.a() == 14)) {
					// the notes left on the back wall: the office's above, the lab's below
					boolean lab = site.a() == 14;
					out.add(ExitSigns.onWall(lab ? "l9.s94_lab_note" : "l9.s94_office_note",
							new BlockPos(x, site.floor() + (lab ? -Level9Places.LAB_DEPTH + 3 : 2), z), facingAcross(c), 80));
				} else if (kind == Level9Places.Kind.TREEHOUSE) {
					if (site.a() == Level9Places.DOORWAY && site.b() == 3) out.add(ExitSigns.onFloor("l9.treehouse_rule", new BlockPos(x, g + 1, z), facingAcross(c)));
				} else if (site.a() == Level9Places.DOORWAY - 3 && site.b() == Level9Places.BV0) {
					BlockPos wall = new BlockPos(x, site.floor() + (kind == Level9Places.Kind.S93 ? 2 : 3), z);
					out.add(switch (kind) {
						case CLINIC -> new ExitSigns.Hint("l9.clinic_sign", ExitSigns.onWall("l9.clinic_sign", wall, facingAcross(c), 90).at(),
								facingAcross(c), false, 90, CLINIC_RED, List.of());
						case SHOP -> ExitSigns.onWall("l9.shop_sign", wall, facingAcross(c), 90);
						case AEG -> ExitSigns.onWall("l9.aeg_sign", wall, facingAcross(c), 90);
						case S94 -> ExitSigns.onWall("l9.s94_sign", wall, facingAcross(c), 90);
						// a stolen sign: M.E.G.'s or a shelter's, whichever this place took (decision 7)
						case CANNIBAL -> ExitSigns.onWall((Level9Places.of(seed, c.street()).name().hashCode() & 1) == 0
								? "l9.cannibal_sign_meg" : "l9.cannibal_sign_shelter", wall, facingAcross(c), 90);
						default -> ExitSigns.onWall("l9.outpost_board", wall, facingAcross(c), 70);
					});
				}
			}
			case RUIN -> {
				if (site.a() == Level9Sites.CELLAR_U + 1 && site.b() == Level9Sites.CELLAR_V) {
					out.add(ExitSigns.onFloor("l9.not_a_cellar", new BlockPos(x, g + 1, z), facingAcross(c)));
				}
			}
			case ABANDONED_POST -> {
				if (site.a() == Level9Layout.DOOR_U && site.b() == 9) {
					out.add(ExitSigns.onFloor("l9.abandoned_post_note", new BlockPos(x, site.floor() + 1, z), facingAcross(c)));
				}
			}
			case HIGHWAY_AEG_SIGN -> {
				Level9Places.Place s93 = Level9Places.nearest(seed, x, z, Level9Places.Kind.S93);
				if (s93 != null) {
					int[] m = s93.world(Level9Places.W / 2, Level9Places.D / 2);
					int dx = m[0] - x, dz = m[1] - z;
					String dir = Math.abs(dx) >= Math.abs(dz) ? (dx >= 0 ? "East" : "West") : (dz >= 0 ? "South" : "North");
					int dist = (int) Math.round(Math.hypot(dx, dz) / 50.0) * 50;
					out.add(withArgs(ExitSigns.onWall("l9.highway_aeg_s93", new BlockPos(x, g + 3, z), Direction.EAST, 65),
							List.of(dir, dist)));
				}
			}
			default -> {
			}
		}
	}

	/** Toward the street, across it: the side someone walking in from the street reads words from. */
	private static Direction facingAcross(Level9ChunkGenerator.Column c) {
		return Level9Streets.towardRoad(c.street());
	}

	/** The notice on a lamp post, if this post has one: on the side facing the sidewalk, at eye height. */
	static ExitSigns.Hint notice(long seed, Level9ChunkGenerator.Column c) {
		if (!Level9Streets.lampAt(c) || Level9Layout.unit(seed, c.x(), c.z(), 61) >= NOTICE_CHANCE) return null;
		Direction facing = Level9Streets.towardRoad(c.street()).getOpposite();
		int rule = (int) (Level9Layout.unit(seed, c.x(), c.z(), 62) * RULES);
		Vec3 at = new Vec3(c.x() + 0.5 + facing.getStepX() * 0.16, c.ground() + 2.3, c.z() + 0.5 + facing.getStepZ() * 0.16);
		return new ExitSigns.Hint("l9.rule_" + rule, at, facing, false, 60);
	}
}
