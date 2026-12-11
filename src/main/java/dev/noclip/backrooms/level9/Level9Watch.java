package dev.noclip.backrooms.level9;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The neighbourhood watch's attention (四.2, Fandom; decision 8): every player has their own, 0..100. Noise raises it
 * (running, jumping, breaking things, picking locks, lights and electronics), quiet lowers it (walking softly, crouching,
 * staying indoors). It warns before it acts: at 40 porch lights come on across the street one by one; at 60 the lamps
 * round you go out in turn and someone whispers that they are watching; at 80 a new notice is on the post beside you
 * ("last reminder"); at 100 the whole street goes dark for ten seconds, the screen fills with snow, your sanity takes 20,
 * and when it clears you are standing under the nearest lamp still burning, as if escorted there. Until the watch itself
 * exists (another job) that is all it does. Inside a settlement's grounds (B10 on) nothing counts.
 */
public final class Level9Watch {
	public static final double MAX = 100;
	static final double PORCH = 40, LAMPS = 60, NOTICE = 80;
	/** Per second (四.2's table, 暫定). */
	static final double RUN = 0.2, JUMP = 0.2, ELECTRONICS = 0.3, QUIET = -0.5;
	/** Per event. */
	static final double BREAK = 3, GLASS = 8, PICK = 3, LOUD = 10;
	/** The dark at 100: how long, and what is left after. */
	static final int DARK_TICKS = 200;
	static final double AFTER = 30;

	/** The synced and saved bits, apart so the pure rules load in unit tests without Fabric's registries. */
	public static final class Data {
		/** Until when (game time) the player's screen is snow; synced, Level9Client draws it. */
		public static final AttachmentType<Long> SNOW = AttachmentRegistry.create(Level9.id("l9_snow"),
				builder -> builder.initializer(() -> 0L).syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));
		/** The attention itself, kept with the player (leaving the level clears it). */
		public static final AttachmentType<Double> ATTENTION = AttachmentRegistry.create(Level9.id("l9_watch"),
				builder -> builder.initializer(() -> 0.0).persistent(Codec.DOUBLE));

		private Data() {
		}
	}

	/** Per player: {highest stage fired (0..4), tick the dark ends or 0, jumps this second, was on ground (1/0)}. */
	private static final Map<UUID, long[]> STATE = ServerState.track(new HashMap<>());
	/** Places where nothing counts (B10's settlements add their grounds at start-up, so not cleared with the server). */
	private static final List<BiPredicate<ServerLevel, BlockPos>> QUIET_ZONES = new java.util.concurrent.CopyOnWriteArrayList<>();

	private Level9Watch() {
	}

	static void register() {
		java.util.Objects.requireNonNull(Data.SNOW); // the attachments register when Data loads, which must be at start-up
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
			if (player instanceof ServerPlayer sp && Level9.is(level)) noise(sp, broken(state) ? GLASS : BREAK);
		});
	}

	/** A settlement's grounds: the watch does not hear inside (惡魔的黎明's soundproofing, Fandom). */
	public static void quietZone(BiPredicate<ServerLevel, BlockPos> zone) {
		QUIET_ZONES.add(zone);
	}

	static boolean broken(BlockState state) {
		return state.is(Level9Blocks.WINDOW) || state.getSoundType() == net.minecraft.world.level.block.SoundType.GLASS;
	}

	/** What a second of behaviour does to the attention (pure, for the tests). */
	static double perSecond(boolean running, int jumps, boolean electronics, boolean quiet) {
		double d = 0;
		if (running) d += RUN;
		d += JUMP * jumps;
		if (electronics) d += ELECTRONICS;
		if (quiet && d == 0) d += QUIET;
		return d;
	}

	static double clamp(double v) {
		return Math.max(0, Math.min(MAX, v));
	}

	/** The warning stage a level of attention has reached: 0 none, 1 porch lights, 2 lamps, 3 notice, 4 the dark. */
	static int stage(double v) {
		return v >= MAX ? 4 : v >= NOTICE ? 3 : v >= LAMPS ? 2 : v >= PORCH ? 1 : 0;
	}

	public static double get(ServerPlayer player) {
		return player.getAttachedOrElse(Data.ATTENTION, 0.0);
	}

	/** Something loud happened (picking a lock, a gunshot, a fire...). */
	public static void noise(ServerPlayer player, double amount) {
		if (!(player.level() instanceof ServerLevel level) || !Level9.is(level) || player.isCreative() || player.isSpectator()) return;
		for (var zone : QUIET_ZONES) if (zone.test(level, player.blockPosition())) return;
		double v = clamp(get(player) + amount);
		player.setAttached(Data.ATTENTION, v);
		advance(player, level, v);
	}

	/** A player's watch state; someone coming back (a relog) starts at the stage they already reached, so nothing refires. */
	private static long[] state(ServerPlayer player) {
		return STATE.computeIfAbsent(player.getUUID(), u -> new long[] {stage(get(player)), 0, 0, 0});
	}

	/** Every tick in Level 9: jumps, the dark's end. */
	static void tick(ServerPlayer player, ServerLevel level) {
		long[] s = state(player);
		boolean ground = player.onGround();
		if (s[3] == 1 && !ground && player.getDeltaMovement().y > 0.3) s[2]++;
		s[3] = ground ? 1 : 0;
		if (s[1] != 0 && level.getGameTime() >= s[1]) {
			s[1] = 0;
			escort(player, level);
		}
	}

	/** Once a second in Level 9. */
	static void second(ServerPlayer player, ServerLevel level, boolean indoors) {
		long[] s = state(player);
		int jumps = (int) s[2];
		s[2] = 0;
		if (player.isCreative() || player.isSpectator() || s[1] != 0) return;
		for (var zone : QUIET_ZONES) if (zone.test(level, player.blockPosition())) return;
		boolean quiet = player.isCrouching() || indoors || !player.isSprinting();
		double v = clamp(get(player) + perSecond(player.isSprinting(), jumps, electronics(player), quiet));
		player.setAttached(Data.ATTENTION, v);
		advance(player, level, v);
	}

	/** Fires each warning stage once on the way up; falling well below a stage lets it fire again. */
	private static void advance(ServerPlayer player, ServerLevel level, double v) {
		long[] s = state(player);
		if (s[1] != 0) return;
		int reached = stage(v);
		while (s[0] > 0 && v < threshold((int) s[0]) - 15) s[0]--;
		if (reached > s[0]) {
			for (int k = (int) s[0] + 1; k <= reached; k++) fire(player, level, k);
			s[0] = reached;
		}
	}

	static double threshold(int stage) {
		return switch (stage) {
			case 1 -> PORCH;
			case 2 -> LAMPS;
			case 3 -> NOTICE;
			default -> MAX;
		};
	}

	/** A lit flashlight in either hand (the watch is drawn to electronics, Fandom). */
	static boolean electronics(ServerPlayer player) {
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack stack = player.getItemInHand(hand);
			// shortcut: any item whose id says flashlight and whose custom data says lit (level0.FlashlightItem's tag);
			// a core API for "this item is a switched-on device" would let radios and camcorders count too.
			if (!BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().contains("flashlight")) continue;
			CustomData data = stack.get(DataComponents.CUSTOM_DATA);
			if (data != null && data.copyTag().getBooleanOr("lit", false)) return true;
		}
		return false;
	}

	private static void fire(ServerPlayer player, ServerLevel level, int stage) {
		BlockPos at = player.blockPosition();
		switch (stage) {
			case 1 -> {
				List<BlockPos> porches = find(level, at, 32, 6, st -> st.is(Level9Blocks.PORCH_LIGHT) && !st.getValue(Level9PorchLightBlock.LIT));
				for (int i = 0; i < Math.min(6, porches.size()); i++) Level9PorchLightBlock.wake(level, porches.get(i), 10 + i * 25);
			}
			case 2 -> {
				List<BlockPos> lamps = find(level, at, 40, 10, st -> st.is(Level9Blocks.SODIUM_LAMP) && st.getValue(Level9LampBlock.LIT));
				for (int i = 0; i < lamps.size(); i++) Level9LampBlock.watchOut(level, lamps.get(i), 5 + i * 8, 600);
				player.sendSystemMessage(Component.translatable("whisper.noclip_backrooms.level9.watching")
						.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			}
			case 3 -> notice(player, level);
			case 4 -> {
				List<BlockPos> lamps = find(level, at, 56, 12, st -> st.is(Level9Blocks.SODIUM_LAMP) && st.getValue(Level9LampBlock.LIT));
				for (BlockPos lamp : lamps) Level9LampBlock.watchOut(level, lamp, 1, DARK_TICKS + 40);
				player.setAttached(Data.SNOW, level.getGameTime() + DARK_TICKS);
				PlayerRpg.drainSanity(player, 20);
				level.playSound(null, at, SoundEvents.BEACON_DEACTIVATE, SoundSource.AMBIENT, 1.0F, 0.5F);
				STATE.get(player.getUUID())[1] = level.getGameTime() + DARK_TICKS;
			}
			default -> {
			}
		}
	}

	/** The new notice: words on the lamp post nearest you, facing you. */
	private static void notice(ServerPlayer player, ServerLevel level) {
		List<BlockPos> posts = find(level, player.blockPosition(), 24, 6, st -> st.is(Level9Blocks.LAMP_POST));
		if (posts.isEmpty()) return;
		BlockPos post = posts.getFirst();
		if (!level.getEntitiesOfClass(Display.TextDisplay.class, new net.minecraft.world.phys.AABB(post).inflate(1.5),
				e -> e.entityTags().contains("l9_watch_notice")).isEmpty()) return;
		Display.TextDisplay text = new Display.TextDisplay(net.minecraft.world.entity.EntityTypes.TEXT_DISPLAY, level);
		text.setBillboardConstraints(Display.BillboardConstraints.FIXED);
		text.setBackgroundColor(0xC0E8E0C8);
		double dx = player.getX() - (post.getX() + 0.5), dz = player.getZ() - (post.getZ() + 0.5);
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)) + 180;
		double len = Math.max(0.01, Math.hypot(dx, dz));
		text.snapTo(post.getX() + 0.5 + dx / len * 0.2, post.getY() + 0.2, post.getZ() + 0.5 + dz / len * 0.2, yaw, 0);
		text.setText(Component.translatable("notice.noclip_backrooms.level9.last_reminder").withStyle(ChatFormatting.DARK_RED));
		level.addFreshEntity(text);
		text.addTag("l9_watch_notice");
	}

	/** After the dark: under the nearest lamp still burning, on its sidewalk; the attention settles back. */
	private static void escort(ServerPlayer player, ServerLevel level) {
		List<BlockPos> lamps = find(level, player.blockPosition(), 64, 12,
				st -> st.is(Level9Blocks.SODIUM_LAMP) && st.getValue(Level9LampBlock.MODE) == Level9LampBlock.Mode.STEADY);
		player.setAttached(Data.ATTENTION, AFTER);
		long[] s = STATE.get(player.getUUID());
		if (s != null) s[0] = 0;
		if (lamps.isEmpty()) return;
		BlockPos lamp = lamps.getFirst();
		BlockPos foot = lamp.below(Level9Streets.POST + 1).relative(level.getBlockState(lamp).getValue(Level9LampBlock.FACING).getOpposite());
		player.teleportTo(level, foot.getX() + 0.5, foot.getY() + 1.0, foot.getZ() + 0.5, java.util.Set.of(), player.getYRot(), 0, true);
		player.resetFallDistance();
	}

	/** Blocks matching, within a radius (horizontal) and a height band, nearest first. */
	static List<BlockPos> find(ServerLevel level, BlockPos at, int radius, int height, java.util.function.Predicate<BlockState> match) {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(at.offset(-radius, -height, -radius), at.offset(radius, height, radius))) {
			if (!level.isLoaded(p)) continue;
			if (match.test(level.getBlockState(p))) out.add(p.immutable());
		}
		out.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(at)));
		return out;
	}

	/** Leaving the level: the watch forgets you. */
	static void leave(ServerPlayer player) {
		if (player.hasAttached(Data.ATTENTION)) player.removeAttached(Data.ATTENTION);
		if (player.hasAttached(Data.SNOW)) player.removeAttached(Data.SNOW);
		STATE.remove(player.getUUID());
	}
}
