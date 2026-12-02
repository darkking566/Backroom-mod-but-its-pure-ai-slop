package dev.noclip.backrooms.core.story;

import com.mojang.math.Transformation;
import dev.noclip.backrooms.BackroomsMod;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How writing on Level 0's walls looks and behaves (the user, 2026-12-01: "make it scarier").
 * <ul>
 * <li>Its letters are finger-painted, with paint running down and spatter (the font noclip_backrooms:scrawl,
 * tools/make_scrawl_font.py); a handprint or scratches beside some of it.</li>
 * <li>Some of it changes: once someone has read it and looked away, it says something else ({@link #CHANGES_TAG}).</li>
 * <li>Some only shows in a flashlight's beam ({@link #LIGHT_TAG}).</li>
 * <li>Now and then, behind a player who has walked past, new writing that is still wet.</li>
 * </ul>
 */
public final class Scrawl {
	public static final FontDescription FONT = new FontDescription.Resource(BackroomsMod.id("scrawl"));
	/** The marks in the font: a handprint and three sets of scratches. */
	public static final String HANDPRINT = "";
	private static final String[] SCRATCHES = {"", "", ""};
	/** Writing that says something else once it has been read and nobody is looking. */
	public static final String CHANGES_TAG = "noclip_scrawl_changes";
	private static final String SEEN_TAG = "noclip_scrawl_seen";
	/** Writing that only a flashlight's beam shows. */
	public static final String LIGHT_TAG = "noclip_scrawl_light";
	/** Writing that appeared behind someone; marks beside writing. */
	public static final String FRESH_TAG = "noclip_scrawl_fresh", MARK_TAG = "noclip_scrawl_mark";
	public static final int FRESH_RED = 0x8E120C;
	static final int CHANGED_LINES = 8, FRESH_LINES = 8, CROSSED_LINES = 6, REPEATED_LINES = 4, LIGHT_LINES = 6;
	/** How near (blocks) and how straight (cosine) someone must look at writing to have read it. */
	private static final double READ_RANGE = 14, READ_COS = Math.cos(Math.toRadians(32));
	/** A flashlight shows writing this near, this close to the middle of its beam. */
	private static final double BEAM_RANGE = 12, BEAM_COS = Math.cos(Math.toRadians(22));
	/** Unlooked-at for this long (ticks) after being read, changing writing changes. */
	private static final int CHANGE_AFTER = 40;
	/** New writing behind a player: not in the first minutes in Level 0, then every few minutes. */
	private static final int FRESH_FIRST = 20 * 150, FRESH_MIN = 20 * 240, FRESH_MAX = 20 * 480;
	private static final Map<UUID, Integer> LAST_LOOKED = new HashMap<>();
	private static final Map<UUID, Integer> NEXT_FRESH = new HashMap<>();

	private Scrawl() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Scrawl::tick);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			LAST_LOOKED.clear();
			NEXT_FRESH.clear();
		});
	}

	/** The text in the scrawl font (its own style, so a translatable stays one: tests read its key). */
	public static MutableComponent of(MutableComponent text) {
		return text.withStyle(style -> style.withFont(FONT));
	}

	/** A line struck through and the correction scrawled under it (scrawl.crossed.N.old / .new). */
	public static MutableComponent crossed(java.util.Random random) {
		int n = random.nextInt(CROSSED_LINES);
		return Component.empty()
				.append(Component.translatable("scrawl.noclip_backrooms.crossed." + n + ".old").withStyle(s -> s.withStrikethrough(true).withFont(FONT)))
				.append(Component.literal("\n"))
				.append(of(Component.translatable("scrawl.noclip_backrooms.crossed." + n + ".new")));
	}

	/** The same words over and over, filling the wall (scrawl.repeated.N). */
	public static MutableComponent repeated(java.util.Random random) {
		String key = "scrawl.noclip_backrooms.repeated." + random.nextInt(REPEATED_LINES);
		MutableComponent out = Component.empty();
		int times = 7 + random.nextInt(6);
		for (int i = 0; i < times; i++) {
			if (i > 0) out.append(Component.literal(" "));
			out.append(of(Component.translatable(key)));
		}
		return out;
	}

	/** Writing only a flashlight shows (scrawl.light.N). */
	public static MutableComponent lightLine(java.util.Random random) {
		return of(Component.translatable("scrawl.noclip_backrooms.light." + random.nextInt(LIGHT_LINES)));
	}

	/** Hides writing until a beam finds it. */
	public static void hideInDark(Display.TextDisplay text) {
		text.addTag(LIGHT_TAG);
		text.setViewRange(0.0F);
	}

	/**
	 * A handprint or scratches on the wall beside writing at (x, y, z) that faces {@code yRot}, in that colour.
	 */
	public static void mark(ServerLevel level, double x, double y, double z, float yRot, java.util.Random random, int colour) {
		String glyph = random.nextInt(3) == 0 ? HANDPRINT : SCRATCHES[random.nextInt(SCRATCHES.length)];
		Direction facing = Direction.fromYRot(yRot);
		Direction along = facing.getClockWise();
		double side = (random.nextBoolean() ? 1 : -1) * (0.9 + random.nextDouble() * 0.7);
		Display.TextDisplay text = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level);
		text.setText(Component.literal(glyph).withStyle(s -> s.withFont(FONT)).withColor(colour));
		text.setBackgroundColor(0);
		text.setBillboardConstraints(Display.BillboardConstraints.FIXED);
		float tilt = (float) Math.toRadians((random.nextDouble() * 2 - 1) * 22);
		float scale = (float) (0.8 + random.nextDouble() * 0.5);
		text.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateZ(tilt), new Vector3f(scale, scale, scale), new Quaternionf()));
		text.snapTo(x + along.getStepX() * side, y - 0.2 - random.nextDouble() * 0.5, z + along.getStepZ() * side, yRot, 0);
		level.addFreshEntity(text);
		text.addTag(MARK_TAG);
	}

	// ------------------------------------------------------------------ what the writing does

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		if (now % 10 != 0) return;
		for (ServerLevel level : dev.noclip.backrooms.core.BackroomsDimensions.activeLevels(server, "0")) {
			List<ServerPlayer> players = new ArrayList<>();
			for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.isAlive()) players.add(p);
			if (players.isEmpty()) continue;
			java.util.Set<Display.TextDisplay> near = new java.util.HashSet<>();
			for (ServerPlayer p : players) {
				near.addAll(level.getEntitiesOfClass(Display.TextDisplay.class, p.getBoundingBox().inflate(24),
						e -> e.entityTags().contains(CHANGES_TAG) || e.entityTags().contains(LIGHT_TAG)));
			}
			for (Display.TextDisplay text : near) {
				if (text.entityTags().contains(LIGHT_TAG)) lit(text, players);
				if (text.entityTags().contains(CHANGES_TAG)) change(level, text, players, now);
			}
			for (ServerPlayer p : players) fresh(level, p, now, false);
		}
	}

	/** Whether {@code who} is looking at {@code at} from within {@code range}, within that cone, with nothing between. */
	private static boolean looking(ServerPlayer who, Display.TextDisplay at, double range, double cos) {
		Vec3 eye = who.getEyePosition();
		Vec3 to = at.position().subtract(eye);
		double distance = to.length();
		if (distance > range || distance < 0.01) return false;
		if (who.getLookAngle().dot(to.scale(1 / distance)) < cos) return false;
		// Nothing solid between (writing sits just off its wall, so aim a hair short of it).
		Vec3 target = eye.add(to.scale((distance - 0.1) / distance));
		return who.level().clip(new net.minecraft.world.level.ClipContext(eye, target, net.minecraft.world.level.ClipContext.Block.COLLIDER,
				net.minecraft.world.level.ClipContext.Fluid.NONE, who)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
	}

	private static void lit(Display.TextDisplay text, List<ServerPlayer> players) {
		boolean beam = false;
		for (ServerPlayer p : players) {
			if (dev.noclip.backrooms.level0.FlashlightLight.hasActiveBeam(p) && looking(p, text, BEAM_RANGE, BEAM_COS)) {
				beam = true;
				break;
			}
		}
		float want = beam ? 1.0F : 0.0F;
		if (text.getViewRange() != want) text.setViewRange(want);
	}

	private static void change(ServerLevel level, Display.TextDisplay text, List<ServerPlayer> players, int now) {
		boolean looked = false, near = false;
		for (ServerPlayer p : players) {
			looked |= looking(p, text, READ_RANGE, READ_COS);
			near |= p.distanceTo(text) < 24;
		}
		if (looked) {
			text.addTag(SEEN_TAG);
			LAST_LOOKED.put(text.getUUID(), now);
			return;
		}
		if (!text.entityTags().contains(SEEN_TAG) || !near) return;
		Integer last = LAST_LOOKED.get(text.getUUID());
		if (last != null && now - last < CHANGE_AFTER) return;
		text.setText(of(Component.translatable("scrawl.noclip_backrooms.changed." + level.getRandom().nextInt(CHANGED_LINES))).withColor(FRESH_RED));
		text.removeTag(CHANGES_TAG);
		text.removeTag(SEEN_TAG);
		LAST_LOOKED.remove(text.getUUID());
	}

	/** Every few minutes, on a wall a few steps behind a player walking on: new writing, still wet. */
	private static void fresh(ServerLevel level, ServerPlayer player, int now, boolean force) {
		if (!force) {
			if (player.isCreative()) return;
			Integer next = NEXT_FRESH.get(player.getUUID());
			if (next == null || now > next + FRESH_MAX * 2) {
				NEXT_FRESH.put(player.getUUID(), now + FRESH_FIRST);
				return;
			}
			if (now < next || player.getDeltaMovement().horizontalDistanceSqr() < 0.002) return;
		}
		Vec3 behind = player.getLookAngle().multiply(-1, 0, -1);
		BlockPos feet = player.blockPosition();
		Direction best = null;
		BlockPos wall = null;
		double bestScore = 0.3;
		for (Direction way : Direction.Plane.HORIZONTAL) {
			double score = behind.x * way.getStepX() + behind.z * way.getStepZ();
			if (score <= bestScore) continue;
			for (int d = 3; d <= 9; d++) {
				BlockPos at = feet.relative(way, d).above();
				if (!level.isLoaded(at)) break;
				if (!level.getBlockState(at).isCollisionShapeFullBlock(level, at)) continue;
				if (!level.getBlockState(at.relative(way.getOpposite())).isAir()) break;
				best = way;
				wall = at;
				bestScore = score;
				break;
			}
		}
		NEXT_FRESH.put(player.getUUID(), now + FRESH_MIN + player.getRandom().nextInt(FRESH_MAX - FRESH_MIN));
		if (best == null) return;
		Direction out = best.getOpposite();
		double x = wall.getX() + 0.5 + out.getStepX() * 0.52, y = wall.getY() + 0.1, z = wall.getZ() + 0.5 + out.getStepZ() * 0.52;
		if (!level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(x - 1.6, y - 1.2, z - 1.6, x + 1.6, y + 1.2, z + 1.6)).isEmpty()) return;
		java.util.Random random = new java.util.Random(player.getRandom().nextLong());
		Display.TextDisplay text = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level);
		text.setText(of(Component.translatable("scrawl.noclip_backrooms.fresh." + random.nextInt(FRESH_LINES))).withColor(FRESH_RED));
		text.setBackgroundColor(0);
		text.setLineWidth(80);
		text.setBillboardConstraints(Display.BillboardConstraints.FIXED);
		float tilt = (float) Math.toRadians((random.nextDouble() * 2 - 1) * 12);
		text.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateZ(tilt), new Vector3f(1.1F, 1.1F, 1.1F), new Quaternionf()));
		text.snapTo(x, y, z, out.toYRot(), 0);
		level.addFreshEntity(text);
		text.addTag(FRESH_TAG);
		if (random.nextBoolean()) mark(level, x, y, z, out.toYRot(), random, FRESH_RED);
		// Something wet, behind you.
		level.playSound(null, x, y, z, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.AMBIENT, 0.35F, 0.6F);
	}

	/** For tests: writes fresh writing behind the player now if there is a wall for it. */
	public static void freshNow(ServerPlayer player) {
		fresh(player.level(), player, player.level().getServer().getTickCount(), true);
	}
}
