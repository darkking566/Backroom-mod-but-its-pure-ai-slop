package dev.noclip.backrooms.core;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.BackroomsMod;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Hypothermia shared by the cold levels (Level 7's sea, Level 8's caves): one 0..100 value on the player, the
 * thresholds, the frost overlay and the hurting. Each level decides how fast it builds and wears off; the value is
 * cleared once the player is in no level that registered itself here.
 */
public final class Cold {
	public static final int MAX = 100;
	/** Above these you move slowly, frost creeps over the view, and the body starts to hurt. */
	public static final int SLOW = 50, FROST = 75, HURT = 90;
	/** Cold alone never takes you below this health. */
	public static final float HURT_FLOOR = 4.0F;
	private static final List<Predicate<Level>> LEVELS = new CopyOnWriteArrayList<>();

	private Cold() {
	}

	/** Hypothermia, 0..100 (synced for the client and tests); in a holder so unit tests of the rules need no registry. */
	public static AttachmentType<Double> type() {
		return Holder.COLD;
	}

	private static final class Holder {
		static final AttachmentType<Double> COLD = AttachmentRegistry.create(BackroomsMod.id("cold"),
				builder -> builder.initializer(() -> 0.0).persistent(Codec.DOUBLE)
						.syncWith(ByteBufCodecs.DOUBLE, AttachmentSyncPredicate.targetOnly()));
	}

	public static void register() {
		type(); // registered before any player loads
		PlayerTicks.register(player -> {
			if (player.tickCount % 20 == 0 && player.hasAttached(type()) && LEVELS.stream().noneMatch(l -> l.test(player.level()))) {
				player.removeAttached(type());
			}
		});
	}

	/** A level where cold is kept; register once at start-up. */
	public static void registerLevel(Predicate<Level> level) {
		LEVELS.add(level);
	}

	public static double get(Player player) {
		Double c = player.getAttached(type());
		return c == null ? 0.0 : c;
	}

	public static void set(Player player, double cold) {
		player.setAttached(type(), Math.max(0.0, Math.min(MAX, cold)));
	}

	/** Ticks of frost to show (vanilla's powder-snow overlay), kept short of the vanilla freeze so it never kills. */
	public static int frostTicks(double cold, int ticksToFreeze) {
		if (cold < FROST) return 0;
		double t = (cold - FROST) / (MAX - FROST);
		return (int) Math.min(ticksToFreeze - 1, ticksToFreeze * (0.35 + 0.65 * t));
	}

	/** Every tick: the frost overlay. */
	public static void frost(Player player) {
		int frost = frostTicks(get(player), player.getTicksRequiredToFreeze());
		if (frost > 0) player.setTicksFrozen(Math.max(player.getTicksFrozen(), frost));
	}

	/** Every second: half a heart while freezing, never below {@link #HURT_FLOOR}. */
	public static void hurt(ServerLevel level, ServerPlayer player) {
		if (get(player) >= HURT && player.getHealth() > HURT_FLOOR) player.hurtServer(level, level.damageSources().freeze(), 0.5F);
	}
}
