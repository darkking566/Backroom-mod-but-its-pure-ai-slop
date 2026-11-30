package dev.noclip.backrooms.headquarters;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.LevelExits;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Setting out from a headquarters (docs/1-遊戲玩法/組織與總部維度.md, "出去"): at a transport pad, a list of the
 * Backrooms' levels only, never the other headquarters: the stretches teammates have open (and who is in each), to join
 * them, or a new stretch of the level one came in from (Level 0 for someone who never came through an outpost).
 */
public final class Departure {
	/** How near the pad someone must stay for their choice to count. */
	private static final double NEAR_PAD = 6;

	/** An open stretch of a level: the level, the dimension's path, its number, and who is in it. */
	public record Stretch(String level, String path, long number, List<String> players) {
	}

	/** Server to client: where one can set out to from here. */
	public record Show(BlockPos pad, String home, List<Stretch> open) implements CustomPacketPayload {
		public static final Type<Show> TYPE = new Type<>(BackroomsMod.id("departure_show"));
		public static final StreamCodec<FriendlyByteBuf, Show> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeBlockPos(p.pad);
			buf.writeUtf(p.home);
			buf.writeVarInt(p.open.size());
			for (Stretch s : p.open) {
				buf.writeUtf(s.level());
				buf.writeUtf(s.path());
				buf.writeVarLong(s.number());
				buf.writeVarInt(s.players().size());
				for (String name : s.players()) buf.writeUtf(name);
			}
		}, buf -> {
			BlockPos pad = buf.readBlockPos();
			String home = buf.readUtf();
			int n = Math.clamp(buf.readVarInt(), 0, 64);
			List<Stretch> open = new ArrayList<>(n);
			for (int i = 0; i < n; i++) {
				String level = buf.readUtf(), path = buf.readUtf();
				long number = buf.readVarLong();
				int names = Math.clamp(buf.readVarInt(), 0, 64);
				List<String> players = new ArrayList<>(names);
				for (int j = 0; j < names; j++) players.add(buf.readUtf());
				open.add(new Stretch(level, path, number, players));
			}
			return new Show(pad, home, open);
		});

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client to server: set out to a level, into an open stretch (its path) or a new one (an empty path). */
	public record Go(String level, String path) implements CustomPacketPayload {
		public static final Type<Go> TYPE = new Type<>(BackroomsMod.id("departure_go"));
		public static final StreamCodec<FriendlyByteBuf, Go> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeUtf(p.level);
			buf.writeUtf(p.path);
		}, buf -> new Go(buf.readUtf(), buf.readUtf()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private Departure() {
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(Show.TYPE, Show.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Go.TYPE, Go.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Go.TYPE, (payload, context) -> go(context.player(), payload.level(), payload.path()));
	}

	/** The level setting out without a teammate goes to: the one the player last came in from, if it is open. */
	public static String home(ServerPlayer player) {
		String came = player.getAttached(Headquarters.CAME_FROM);
		return came != null && LevelExits.isOpen(came) ? came : "0";
	}

	/** The open stretches of every level, the levels in order. */
	public static List<Stretch> open(ServerPlayer player) {
		List<String> levels = new ArrayList<>(BackroomsDimensions.registeredKeys());
		Collections.sort(levels);
		List<Stretch> out = new ArrayList<>();
		for (String level : levels) {
			if (!LevelExits.isOpen(level)) continue;
			for (BackroomsDimensions.Instance i : BackroomsDimensions.instances(player.level().getServer(), level)) {
				out.add(new Stretch(level, i.path(), i.number(), i.players()));
			}
		}
		return out;
	}

	/** Someone at a transport pad: show them where they can go. */
	public static void show(ServerPlayer player, BlockPos pad) {
		if (!Headquarters.is(player.level())) return;
		ServerPlayNetworking.send(player, new Show(pad.immutable(), home(player), open(player)));
	}

	/** Sets out, if still in the headquarters and the choice is one the list offers. */
	public static boolean go(ServerPlayer player, String level, String path) {
		if (!Headquarters.is(player.level()) || !player.isAlive()) return false;
		boolean nearPad = BlockPos.betweenClosedStream(player.blockPosition().offset(-6, -2, -6), player.blockPosition().offset(6, 2, 6))
				.anyMatch(p -> p.distToCenterSqr(player.position()) <= NEAR_PAD * NEAR_PAD && padAt(player, p));
		if (!nearPad) return false;
		String pinned;
		if (path.isEmpty()) {
			if (!level.equals(home(player))) return false;
			pinned = BackroomsDimensions.FRESH;
		} else {
			if (open(player).stream().noneMatch(s -> s.level().equals(level) && s.path().equals(path))) {
				player.sendSystemMessage(Component.translatable("message.noclip_backrooms.departure.gone").withStyle(ChatFormatting.GRAY));
				return false;
			}
			pinned = path;
		}
		return LevelExits.fallInto(player, level, pinned);
	}

	/** Whether a block is a transport pad (asked of the zone's plan, so each headquarters can have its own). */
	private static boolean padAt(ServerPlayer player, BlockPos pos) {
		return PADS.test(player.level().getBlockState(pos));
	}

	private static java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> PADS = state -> false;

	/** What counts as a transport pad: set by each headquarters with pads (M.E.G.'s). */
	public static void addPads(java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> pads) {
		PADS = PADS.or(pads);
	}
}
