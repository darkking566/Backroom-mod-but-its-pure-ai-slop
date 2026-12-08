package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.ExitSigns;
import dev.noclip.backrooms.core.LevelExits;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * B15 the ways out of Level 7 that are not a block (docs/5-樓層/014-Level7-深海恐懼症.md, section 五 2): passing out in
 * the abyss (83) or anywhere else (351), rowing on west of the house (880), something touching your feet in the deep
 * (7.1), the glare that sometimes stands on the sea (7.7); and the words beside every way out (core.ExitSigns).
 */
public final class Level7Exits {
	/** Seconds spent at the edge of passing out (cold or pressure holding you at the health floor). */
	static final AttachmentType<Integer> FAINT = AttachmentRegistry.create(Level7.id("l7_faint"));
	static final int FAINT_SECONDS = 15;
	/** How far west of the house the row to 880 goes on. */
	static final int WEST_ROW = 600;
	/** Scratched into rock and wood: pale on the dark. */
	private static final int CARVED = 0xD8D2C0;
	/** The Thing's own words: wet oily tar, pale enough to read against dark underwater rock. */
	static final int TAR = 0x8C928E;

	private Level7Exits() {
	}

	static ExitSigns.Hint notAnExitHint(BlockPos pos, Direction facing) {
		Vec3 at = Vec3.atBottomCenterOf(pos.above()).add(facing.getStepX() * 0.145, 0.35, facing.getStepZ() * 0.145);
		return new ExitSigns.Hint("l7.not_an_exit", at, facing, false, 70);
	}

	static ExitSigns.Hint tauHint(BlockPos pos) {
		return new ExitSigns.Hint("l7.tau", new Vec3(pos.getX() + 1.5, pos.getY() + 1.15, pos.getZ() + 0.165), Direction.NORTH, false, 70);
	}

	static void register() {
		ExitSigns.level(Level7::is, CARVED)
				.wall("l7.level8", Level7Blocks.L8_CREVICE)
				.custom("l7.not_an_exit", (level, pos, state, exit) -> notAnExitHint(pos,
						state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)),
						Level7Blocks.NOT_AN_EXIT_DOOR)
				.wall("l7.ring_door", Level7Blocks.RING_DOOR)
				.wall("l7.hospital", Level7Blocks.HOSPITAL_DOOR)
				.wall("l7.modern_house", Level7Blocks.MODERN_DOOR)
				.custom("l7.tau", (level, pos, state, exit) -> state.getValue(dev.noclip.backrooms.props.BigPropBlock.PART) == 0
						? tauHint(pos) : null, Level7Blocks.RUSTED_CAR)
				.extra(Level7Exits::planned)
				.register();
	}

	/** Words not tied to an exit block: on the house's west wall, the mountain at the abyss, the arch, the fog's buoy. */
	private static List<ExitSigns.Hint> planned(ServerLevel level, ChunkPos chunk) {
		long seed = Level7ChunkGenerator.planSeed(level.getChunkSource().randomState());
		List<ExitSigns.Hint> out = new ArrayList<>();
		int c = Level7Layout.HOUSE_CENTER;
		add(out, chunk, ExitSigns.onWall("l7.west", new BlockPos(Level7Layout.HOUSE_MIN, Level7Layout.SLAB_Y + 2, c - 2), Direction.WEST, 80));
		for (int r = 30; r < 90; r++) {
			if (Level7Layout.seabedY(seed, c, c - r) < Level7Layout.MIDNIGHT_MIN_Y - 1) {
				add(out, chunk, ExitSigns.onWall("l7.abyss_sleep", new BlockPos(c, Level7Layout.MIDNIGHT_MIN_Y - 1, c - r + 1), Direction.NORTH, 90));
				break;
			}
		}
		ExitSigns.Hint tar = tarWords(seed);
		if (tar != null) add(out, chunk, tar);
		int rx = Math.floorDiv(chunk.getMinBlockX(), Level7Layout.REGION_SIZE), rz = Math.floorDiv(chunk.getMinBlockZ(), Level7Layout.REGION_SIZE);
		var g = Level7Layout.gravityZone(seed, rx, rz);
		if (g != null) {
			// 2026-12-07: say what the anomaly is, on the wall's face and on one rising stream
			int ox = rx * Level7Layout.REGION_SIZE, oz = rz * Level7Layout.REGION_SIZE;
			add(out, chunk, g.alongX()
					? ExitSigns.onWall("l7.gravity_wall", new BlockPos(ox + g.wallX(), Level7Layout.SURFACE_Y + 2, oz + g.wallZ() + 1), Direction.SOUTH, 80)
					: ExitSigns.onWall("l7.gravity_wall", new BlockPos(ox + g.wallX() + 1, Level7Layout.SURFACE_Y + 2, oz + g.wallZ()), Direction.EAST, 80));
			var streams = Level7Layout.risingStreams(g);
			if (!streams.isEmpty()) {
				int[] s = streams.get(0);
				add(out, chunk, ExitSigns.onWall("l7.gravity_rise", new BlockPos(ox + s[0], Level7Layout.SURFACE_Y + 2, oz + s[1] + 1), Direction.SOUTH, 60));
			}
		}
		var site = Level7Layout.exitSite(seed, rx, rz);
		if (site != null) {
			int x = rx * Level7Layout.REGION_SIZE + site.x(), z = rz * Level7Layout.REGION_SIZE + site.z();
			if (site.kind() == Level7Layout.ExitKind.PINK_ARCH) {
				add(out, chunk, ExitSigns.onFloor("l7.arch", new BlockPos(x, Level7Layout.SURFACE_Y, z), Direction.SOUTH));
			} else if (site.kind() == Level7Layout.ExitKind.ORANGE_FOG) {
				add(out, chunk, ExitSigns.onWall("l7.fog", new BlockPos(x, Level7Layout.SURFACE_Y, z + 26), Direction.SOUTH, 70));
			}
		}
		if (Level7Shipwreck.isShipwreckRegion(seed, rx, rz)) shipWalls(out, chunk, seed, rx, rz);
		return out;
	}

	/** The crew's writing in the wreck: on the back wall of about a third of its cabins, and in the engine room. */
	private static void shipWalls(List<ExitSigns.Hint> out, ChunkPos chunk, long seed, int rx, int rz) {
		int x0 = rx * Level7Layout.REGION_SIZE, z0 = rz * Level7Layout.REGION_SIZE;
		for (int i = 0; i < Level7Shipwreck.CABINS.size(); i++) {
			if (Level7Shipwreck.cabinKind(seed, rx, rz, i) == Level7Shipwreck.CabinKind.NONE || Level7Shipwreck.roll(seed, rx, rz, 600 + i, 3) != 0) continue;
			int[] wall = Level7Shipwreck.cabinPoint(i, 2, 2, 0);
			add(out, chunk, ExitSigns.onWall("l7.ship_wall." + Level7Shipwreck.roll(seed, rx, rz, 650 + i, SHIP_WALL_LINES),
					new BlockPos(x0 + wall[0], wall[1], z0 + wall[2]), Level7Shipwreck.doorHigh(i) ? Direction.SOUTH : Direction.NORTH, 60).inColor(SHIP_INK));
		}
		add(out, chunk, ExitSigns.onWall("l7.ship_wall." + Level7Shipwreck.roll(seed, rx, rz, 700, SHIP_WALL_LINES),
				new BlockPos(x0 + 71, 75, z0 + 80), Direction.EAST, 70).inColor(SHIP_INK));
	}

	/** Scratched through the paint to bare metal: dark ink vanished into the rusted plate. */
	static final int SHIP_WALL_LINES = 10, SHIP_INK = 0xCFC6B0;

	/**
	 * B17: the Thing cannot speak but writes (old:entity-20): in tar on the Level 8 tunnel's north wall, as far out
	 * towards the sea as the wall is still rock (where the seabed drops the tunnel runs through open water).
	 */
	public static ExitSigns.Hint tarWords(long seed) {
		int c = Level7Layout.HOUSE_CENTER;
		ExitSigns.Hint best = null;
		for (int x = Level7Layout.CHAMBER_MAX_X + 7; x < Level7Layout.TUNNEL_END_X; x++) {
			double t = (x - Level7Layout.CHAMBER_MAX_X) / (double) (Level7Layout.TUNNEL_END_X - Level7Layout.CHAMBER_MAX_X);
			int y = (int) Math.round(39 - 13 * t);
			int z = c;
			if (!Level7Layout.inLevel8Cave(x, y, z)) continue;
			while (z > c - 12 && Level7Layout.inLevel8Cave(x, y, z - 1)) z--;
			if (Level7Layout.seabedY(seed, x, z - 1) <= y + 1) break;
			best = ExitSigns.onWall("l7.tar_out", new BlockPos(x, y, z - 1), Direction.SOUTH, 90).inColor(TAR);
		}
		return best;
	}

	private static void add(List<ExitSigns.Hint> out, ChunkPos chunk, ExitSigns.Hint hint) {
		int x = (int) Math.floor(hint.at().x), z = (int) Math.floor(hint.at().z);
		if (x >> 4 == chunk.x() && z >> 4 == chunk.z()) out.add(hint);
	}

	/** Once a second for each player in Level 7. */
	static void everySecond(ServerLevel level, ServerPlayer player, Level7Layout.Band band, double cold) {
		if (player.isCreative()) return;
		boolean inWater = player.isInWater();
		boolean held = player.getHealth() <= Level7Survival.PRESSURE_FLOOR + 0.5F
				&& (cold >= Level7Survival.HURT_COLD || inWater && band == Level7Layout.Band.ABYSS);
		int faint = held ? player.getAttachedOrElse(FAINT, 0) + 1 : 0;
		if (faint >= FAINT_SECONDS - 5 && faint < FAINT_SECONDS) {
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, true, false, false));
		}
		if (faint >= FAINT_SECONDS) {
			faint = 0;
			LevelExits.fallInto(player, band == Level7Layout.Band.ABYSS ? "83" : "351");
		}
		player.setAttached(FAINT, faint);

		// 880 (Wikidot, unconfirmed): keep rowing west of the house and the sea lets you go
		if (player.getVehicle() instanceof AbstractBoat && player.getX() < Level7Layout.HOUSE_CENTER - WEST_ROW) {
			LevelExits.use(player, "880");
		}
		var random = level.getRandom();
		// 7.1 (Fandom): in the deep, something brushes the soles of your feet; never while the Thing is close (that is not 7.1)
		if (inWater && (band == Level7Layout.Band.MIDNIGHT || band == Level7Layout.Band.ABYSS) && random.nextInt(900) == 0
				&& !Level7Thing.near(level, player.position(), 64)) {
			level.playSound(null, player.blockPosition(), Level7Sounds.ABYSS_CALL, SoundSource.AMBIENT, 0.8F, 0.75F);
			player.push(0, 0.25, 0);
			player.hurtMarked = true;
			LevelExits.fallInto(player, "7.1");
		}
		// 7.7 (Fandom): now and then a glare stands on the sea some way off, and the whole level hears about it
		if (!inWater && player.getY() >= Level7Layout.SEA_TOP && random.nextInt(1200) == 0) glare(level, player);
	}

	static void glare(ServerLevel level, ServerPlayer player) {
		var random = level.getRandom();
		double a = random.nextDouble() * Math.PI * 2;
		BlockPos at = BlockPos.containing(player.getX() + Math.cos(a) * 20, Level7Layout.SURFACE_Y, player.getZ() + Math.sin(a) * 20);
		if (!level.getBlockState(at).isAir() || !level.getBlockState(at.below()).is(Blocks.WATER)) return;
		level.setBlockAndUpdate(at, Level7Blocks.GLARE.defaultBlockState());
		Component whisper = Component.translatable("message.noclip_backrooms.l7_glare").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
		for (ServerPlayer p : level.players()) p.sendSystemMessage(whisper);
	}
}
