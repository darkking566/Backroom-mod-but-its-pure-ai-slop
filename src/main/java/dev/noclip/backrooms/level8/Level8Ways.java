package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;

/**
 * The ways out of Level 8 that ask something of you (出入口表, B21); their alcoves are Level8SideCaves' exit places.
 * <ul>
 *   <li>{@code "75"}: walk to the end of the silver tunnel.</li>
 *   <li>{@code "93"}: crouch at the scratched wall for {@value #CROUCH_TICKS} ticks.</li>
 *   <li>{@code "205"}: jump three times on the ledge within {@value #JUMP_WINDOW} ticks (原文: out through the roof, meaning it).</li>
 *   <li>{@code "69"}: stand a second in the worn ring's middle, and the dry floor drops away.</li>
 *   <li>A random open level: a fall that takes more than half your health, now and then (Fandom).</li>
 * </ul>
 * The other ways out are in their places' own classes (the road and the cracks: Level8Ancient; the tar: Level8Danger; the
 * vent: Level8Temple). Where the destination is not built yet LevelExits refuses with its hint.
 */
final class Level8Ways {
	static final int CROUCH_TICKS = 60, JUMP_WINDOW = 100, RING_TICKS = 20;
	/** The chance a hard fall throws you out of the level. */
	static double fallChance = 0.1;

	/** Per player: ticks crouched at the wall, jumps on the ledge, the tick of the first, ticks in the ring, on the ground last tick. */
	private static final Map<UUID, int[]> COUNTS = ServerState.track(new HashMap<>());

	private Level8Ways() {
	}

	static void register() {
		PlayerTicks.register(Level8Ways::tick);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (!(entity instanceof ServerPlayer player) || !Level8.is(player.level()) || !entity.isAlive()) return;
			if (!source.is(DamageTypeTags.IS_FALL) || taken <= player.getMaxHealth() / 2) return;
			if (player.getRandom().nextDouble() >= fallChance) return;
			List<String> open = LevelExits.openLevels().stream().filter(l -> !l.equals(Level8.KEY)).sorted().toList();
			if (open.isEmpty()) return;
			player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l8_fall_out"));
			LevelExits.use(player, open.get(player.getRandom().nextInt(open.size())));
		});
	}

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level8.is(level) || player.isSpectator()) {
			COUNTS.remove(player.getUUID());
			return;
		}
		int x = player.getBlockX(), y = player.getBlockY(), z = player.getBlockZ();
		Level8SideCaves.Side side = Level8SideCaves.at(player.blockPosition());
		int[] c = COUNTS.computeIfAbsent(player.getUUID(), k -> new int[5]);
		boolean wasOnGround = c[4] == 1;
		c[4] = player.onGround() ? 1 : 0;
		if (side == null) {
			c[0] = c[1] = c[3] = 0;
			return;
		}
		int a = side.across(x, z), lz = side.outward(x, z) - 2;
		long now = level.getGameTime();
		if (side == Level8SideCaves.SILVER && lz >= Level8SideCaves.SILVER_END - 1) {
			LevelExits.use(player, "75");
		} else if (side == Level8SideCaves.WALL93) {
			c[0] = player.isShiftKeyDown() && lz >= Level8SideCaves.WALL93_AT - 2 ? c[0] + 1 : 0;
			if (c[0] >= CROUCH_TICKS) {
				c[0] = 0;
				LevelExits.use(player, "93");
			}
		} else if (side == Level8SideCaves.LEDGE205) {
			boolean onLedge = Math.abs(a) <= 1 && lz >= Level8SideCaves.LEDGE_FROM && lz <= Level8SideCaves.LEDGE_TO && y >= side.feet() + 1;
			if (onLedge && wasOnGround && !player.onGround() && player.getDeltaMovement().y > 0.2) {
				if (c[1] == 0 || now - c[2] > JUMP_WINDOW) {
					c[1] = 0;
					c[2] = (int) now;
				}
				if (++c[1] >= 3) {
					c[1] = 0;
					LevelExits.use(player, "205");
				}
			}
		} else if (side == Level8SideCaves.RING69) {
			boolean middle = Math.abs(a) <= 1 && Math.abs(lz - Level8SideCaves.RING_AT) <= 1 && player.onGround();
			c[3] = middle ? c[3] + 1 : 0;
			if (c[3] >= RING_TICKS) {
				c[3] = 0;
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.l8_ring_fall"));
				LevelExits.use(player, "69");
			}
		}
	}
}
