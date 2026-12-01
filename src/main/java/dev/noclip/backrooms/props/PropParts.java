package dev.noclip.backrooms.props;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;

/**
 * For multi-block props a chunk generator lays out: the generator sets the master block and PROP_PART blocks only
 * (block states, no data), so once a chunk has loaded each part block is told which master it belongs to, which is
 * what makes it draw, collide and break with the whole piece (PropPartBlock, MultiPartPropBlock).
 *
 * A block entity changed inside CHUNK_LOAD would wait on that same chunk, so the parts are only collected there and
 * linked on the next tick.
 */
public final class PropParts {
	/** Where the master of the part block at `part` is, or null if the plan has none there. */
	public interface Masters {
		BlockPos masterOf(ServerLevel level, BlockPos part);
	}

	private PropParts() {
	}

	public static void linkOnLoad(Predicate<ServerLevel> which, Masters masters) {
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			if (!which.test(level)) return;
			var sections = chunk.getSections();
			List<BlockPos> parts = null;
			for (int i = 0; i < sections.length; i++) {
				if (!sections[i].maybeHas(s -> s.is(BackroomsProps.PROP_PART))) continue;
				BlockPos corner = SectionPos.of(chunk.getPos(), level.getSectionYFromSectionIndex(i)).origin();
				for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(15, 15, 15))) {
					if (!chunk.getBlockState(pos).is(BackroomsProps.PROP_PART)) continue;
					if (parts == null) parts = new ArrayList<>();
					parts.add(pos.immutable());
				}
			}
			if (parts == null) return;
			List<BlockPos> found = parts;
			MinecraftServer server = level.getServer();
			server.schedule(new TickTask(server.getTickCount(), () -> {
				for (BlockPos pos : found) {
					if (!level.isLoaded(pos)) continue;
					if (!(level.getBlockEntity(pos) instanceof PropBlockEntity part) || !part.masterPos().equals(pos)) continue;
					BlockPos master = masters.masterOf(level, pos);
					if (master != null && !master.equals(pos)) part.setMasterPos(master);
				}
			}));
		});
	}
}
