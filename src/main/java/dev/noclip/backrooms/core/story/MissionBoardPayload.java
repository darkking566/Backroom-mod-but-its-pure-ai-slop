package dev.noclip.backrooms.core.story;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.story.MissionSyncPayload.ObjLine;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: opens or refreshes the Commander's Exploration & Bounty Mission Board screen. */
public record MissionBoardPayload(
		boolean firstBriefing,
		int completedCount,
		List<String> unlockedLevels,
		MissionSyncPayload activeState,
		List<BoardEntry> explorationOffers,
		List<BountyEntry> bountyOffers,
		/** The names (language keys) of the assignments already done, in order, and how many there are in all. */
		List<String> history,
		int total,
		/** Where setting out goes now, and the stretches of it already open (someone is in each). */
		String deployLevel,
		List<OpenStretch> open) implements CustomPacketPayload {

	/** An open stretch (dynamic dimension) of a level: its path, its number and who is in it. */
	public record OpenStretch(String path, long number, List<String> players) {
	}

	public static final Type<MissionBoardPayload> TYPE = new Type<>(BackroomsMod.id("mission_board"));

	public record BoardEntry(String level, long reward, List<ObjLine> objectives) {
		static void write(FriendlyByteBuf buf, BoardEntry e) {
			buf.writeUtf(e.level);
			buf.writeVarLong(e.reward);
			buf.writeVarInt(e.objectives.size());
			for (ObjLine o : e.objectives) ObjLine.write(buf, o);
		}

		static BoardEntry read(FriendlyByteBuf buf) {
			String lvl = buf.readUtf();
			long rew = buf.readVarLong();
			int n = Math.clamp(buf.readVarInt(), 0, 12);
			List<ObjLine> list = new ArrayList<>(n);
			for (int i = 0; i < n; i++) list.add(ObjLine.read(buf));
			return new BoardEntry(lvl, rew, list);
		}
	}

	public record BountyEntry(
			String id,
			String level,
			String titleKey,
			String descKey,
			long reward,
			int goal,
			boolean unlocked,
			boolean boss,
			int reqCompleted) {
		static void write(FriendlyByteBuf buf, BountyEntry b) {
			buf.writeUtf(b.id);
			buf.writeUtf(b.level);
			buf.writeUtf(b.titleKey);
			buf.writeUtf(b.descKey);
			buf.writeVarLong(b.reward);
			buf.writeVarInt(b.goal);
			buf.writeBoolean(b.unlocked);
			buf.writeBoolean(b.boss);
			buf.writeVarInt(b.reqCompleted);
		}

		static BountyEntry read(FriendlyByteBuf buf) {
			return new BountyEntry(buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(),
					buf.readVarLong(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt());
		}
	}

	public static final StreamCodec<FriendlyByteBuf, MissionBoardPayload> STREAM_CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeBoolean(p.firstBriefing);
				buf.writeVarInt(p.completedCount);
				buf.writeVarInt(p.unlockedLevels.size());
				for (String lvl : p.unlockedLevels) buf.writeUtf(lvl);
				MissionSyncPayload.write(buf, p.activeState);
				buf.writeVarInt(p.explorationOffers.size());
				for (BoardEntry e : p.explorationOffers) BoardEntry.write(buf, e);
				buf.writeVarInt(p.bountyOffers.size());
				for (BountyEntry b : p.bountyOffers) BountyEntry.write(buf, b);
				buf.writeVarInt(p.history.size());
				for (String h : p.history) buf.writeUtf(h);
				buf.writeVarInt(p.total);
				buf.writeUtf(p.deployLevel);
				buf.writeVarInt(p.open.size());
				for (OpenStretch o : p.open) {
					buf.writeUtf(o.path());
					buf.writeVarLong(o.number());
					buf.writeVarInt(o.players().size());
					for (String name : o.players()) buf.writeUtf(name);
				}
			},
			buf -> {
				boolean first = buf.readBoolean();
				int completed = buf.readVarInt();
				int nLvl = Math.clamp(buf.readVarInt(), 0, 16);
				List<String> levels = new ArrayList<>(nLvl);
				for (int i = 0; i < nLvl; i++) levels.add(buf.readUtf());
				MissionSyncPayload sync = MissionSyncPayload.read(buf);
				int nExp = Math.clamp(buf.readVarInt(), 0, 16);
				List<BoardEntry> exps = new ArrayList<>(nExp);
				for (int i = 0; i < nExp; i++) exps.add(BoardEntry.read(buf));
				int nBnt = Math.clamp(buf.readVarInt(), 0, 32);
				List<BountyEntry> bnts = new ArrayList<>(nBnt);
				for (int i = 0; i < nBnt; i++) bnts.add(BountyEntry.read(buf));
				int nHist = Math.clamp(buf.readVarInt(), 0, 64);
				List<String> history = new ArrayList<>(nHist);
				for (int i = 0; i < nHist; i++) history.add(buf.readUtf());
				int total = buf.readVarInt();
				String deployLevel = buf.readUtf();
				int nOpen = Math.clamp(buf.readVarInt(), 0, 32);
				List<OpenStretch> open = new ArrayList<>(nOpen);
				for (int i = 0; i < nOpen; i++) {
					String path = buf.readUtf();
					long number = buf.readVarLong();
					int nNames = Math.clamp(buf.readVarInt(), 0, 64);
					List<String> names = new ArrayList<>(nNames);
					for (int j = 0; j < nNames; j++) names.add(buf.readUtf());
					open.add(new OpenStretch(path, number, names));
				}
				return new MissionBoardPayload(first, completed, levels, sync, exps, bnts, history, total, deployLevel, open);
			});

	@Override
	public Type<MissionBoardPayload> type() {
		return TYPE;
	}
}
