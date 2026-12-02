package dev.noclip.backrooms.core.story;

import com.mojang.math.Transformation;
import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.radio.Radio;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Warnings before (or as) something happens (docs/1-遊戲玩法/README.md, "事件的提示：三個來源"; the user, 2026-11-30).
 * Each comes one of three ways, at random:
 * <ul>
 * <li>words on a wall close by, as if someone had been here before and seen it ("don't look up");</li>
 * <li>the level's overhead broadcast, heard by everyone on that level, calm and official and not quite right;</li>
 * <li>the walkie-talkie: broken voices, heard by whoever carries one (and only them: the rest hear it from them).</li>
 * </ul>
 * The walkie-talkie is only a choice when someone on the level carries one; with none, the other two share it.
 * Texts are omen.noclip_backrooms.<event>.wall / .broadcast / .radio.
 */
public final class Omens {
	public static final String WALL_TAG = "noclip_omen_writing";
	/** A player is not warned of the same thing more often than this. */
	private static final int AGAIN_TICKS = 20 * 90;
	private static final Map<String, Integer> LAST = ServerState.track(new HashMap<>());

	public enum Source { WALL, BROADCAST, RADIO }

	private Omens() {
	}

	/** Warns of {@code event} near {@code player} in one of the three ways; returns the way, or null if not now. */
	public static Source warn(ServerPlayer player, String event) {
		if (!(player.level() instanceof ServerLevel level) || !Home.inBackrooms(level.dimension())) return null;
		int now = level.getServer().getTickCount();
		String key = player.getUUID() + "/" + event;
		Integer last = LAST.get(key);
		if (last != null && now >= last && now - last < AGAIN_TICKS) return null;
		LAST.put(key, now);
		RandomSource random = player.getRandom();
		ServerPlayer carrier = carrier(level, player);
		Source source = switch (random.nextInt(carrier != null ? 3 : 2)) {
			case 0 -> Source.WALL;
			case 1 -> Source.BROADCAST;
			default -> Source.RADIO;
		};
		return warn(player, event, source) ? source : null;
	}

	/** Warns of {@code event} the given way; returns whether it could be given that way. */
	public static boolean warn(ServerPlayer player, String event, Source source) {
		ServerLevel level = (ServerLevel) player.level();
		Component line = Component.translatable("omen.noclip_backrooms." + event + "." + source.name().toLowerCase(java.util.Locale.ROOT));
		switch (source) {
			case WALL -> {
				return write(level, player, line) != null;
			}
			case BROADCAST -> {
				Component said = Component.translatable("omen.noclip_backrooms.broadcast_prefix").withStyle(ChatFormatting.GOLD)
						.append(" ").append(line.copy().withStyle(ChatFormatting.YELLOW));
				for (ServerPlayer p : level.players()) {
					p.sendSystemMessage(said);
					level.playSound(null, p.getX(), p.getY() + 2, p.getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.AMBIENT, 0.5F, 0.7F);
				}
				return true;
			}
			case RADIO -> {
				ServerPlayer carrier = carrier(level, player);
				if (carrier == null) return false;
				Component said = Component.translatable("radio.noclip_backrooms.prefix").withStyle(ChatFormatting.DARK_AQUA)
						.append(" ").append(line.copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
				carrier.sendSystemMessage(said);
				level.playSound(null, carrier.getX(), carrier.getY(), carrier.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.5F, 0.5F);
				return true;
			}
		}
		return false;
	}

	/** The player themself if they carry a walkie-talkie, else the nearest on their level who does; null if nobody. */
	static ServerPlayer carrier(ServerLevel level, ServerPlayer player) {
		if (Radio.carries(player)) return player;
		ServerPlayer best = null;
		for (ServerPlayer p : level.players()) {
			if (p == player || p.isSpectator() || !Radio.carries(p)) continue;
			if (best == null || p.distanceToSqr(player) < best.distanceToSqr(player)) best = p;
		}
		return best;
	}

	/**
	 * Writes {@code line} on a wall a few blocks from the player, toward where they look if it can: a wall with open
	 * floor in front, at eye height. Returns the writing, or null if no wall is near.
	 */
	public static Display.TextDisplay write(ServerLevel level, ServerPlayer player, Component line) {
		Vec3 look = player.getLookAngle().multiply(1, 0, 1);
		BlockPos feet = player.blockPosition();
		Direction best = null;
		double bestScore = -9, bestX = 0, bestY = 0, bestZ = 0;
		for (Direction way : Direction.Plane.HORIZONTAL) {
			for (int d = 2; d <= 7; d++) {
				BlockPos at = feet.relative(way, d).above();
				if (!level.isLoaded(at)) break;
				if (!level.getBlockState(at).isCollisionShapeFullBlock(level, at)) continue;
				if (!level.getBlockState(at.relative(way.getOpposite())).isAir()) break;
				Direction out = way.getOpposite();
				double x = at.getX() + 0.5 + out.getStepX() * 0.52, y = at.getY() + 0.15, z = at.getZ() + 0.5 + out.getStepZ() * 0.52;
				// Not over writing that is already there (the cable's, an exit's, another warning).
				boolean written = !level.getEntitiesOfClass(Display.TextDisplay.class,
						new net.minecraft.world.phys.AABB(x - 1.6, y - 1.2, z - 1.6, x + 1.6, y + 1.2, z + 1.6)).isEmpty();
				double score = look.x * way.getStepX() + look.z * way.getStepZ() - d * 0.05;
				if (!written && score > bestScore) {
					best = way;
					bestScore = score;
					bestX = x;
					bestY = y;
					bestZ = z;
				}
				break;
			}
		}
		if (best == null) return null;
		Direction out = best.getOpposite();
		double x = bestX, z = bestZ;
		Display.TextDisplay text = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level);
		text.setText(Scrawl.of(line.copy()).withColor(0x4A1410));
		text.setBackgroundColor(0);
		text.setLineWidth(90);
		text.setBillboardConstraints(Display.BillboardConstraints.FIXED);
		float tilt = (float) Math.toRadians((player.getRandom().nextDouble() * 2 - 1) * 8);
		text.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateZ(tilt), new Vector3f(1.15F, 1.15F, 1.15F), new Quaternionf()));
		text.snapTo(x, bestY, z, out.toYRot(), 0);
		level.addFreshEntity(text);
		text.addTag(WALL_TAG);
		return text;
	}
}
