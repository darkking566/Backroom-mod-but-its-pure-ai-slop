package dev.noclip.backrooms.frontrooms;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;

/**
 * Runs something a number of server ticks from now. (server.schedule with a TickTask is not a delay: the server runs
 * such tasks as soon as it has time, so the commander said all his lines at once and the door's light never showed.)
 */
final class Later {
	private record Job(int at, Runnable run) {
	}

	private static final List<Job> JOBS = new ArrayList<>();

	private Later() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (JOBS.isEmpty()) return;
			int now = server.getTickCount();
			List<Job> due = new ArrayList<>();
			for (Iterator<Job> it = JOBS.iterator(); it.hasNext(); ) {
				Job job = it.next();
				if (now >= job.at()) {
					due.add(job);
					it.remove();
				}
			}
			due.forEach(job -> job.run().run());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> JOBS.clear());
	}

	static void in(MinecraftServer server, int ticks, Runnable run) {
		JOBS.add(new Job(server.getTickCount() + Math.max(1, ticks), run));
	}
}
