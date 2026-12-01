package dev.noclip.backrooms.core;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

/**
 * Central lifecycle registry for mutable static runtime state (per-player cooldowns, tick timers, sessions, progress).
 * <p>
 * Wrap server-side runtime maps/collections in {@link #track(Map)} or {@link #track(Collection)} at field declaration
 * time so they are automatically cleared on both {@code SERVER_STARTING} and {@code SERVER_STOPPED}, preventing
 * cross-save tick leakage and offline-player memory growth without scattering lifecycle listeners across every class.
 * Only call {@code track(...)} from static initializers — never inside per-tick or per-event methods.
 */
public final class ServerState {
	private static final List<Runnable> RESETS = new CopyOnWriteArrayList<>();

	private ServerState() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> resetAll());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> resetAll());
	}

	/** Tracks a mutable static map so it is cleared whenever a server starts or stops. */
	public static <M extends Map<?, ?>> M track(M map) {
		RESETS.add(map::clear);
		return map;
	}

	/** Tracks a mutable static collection (set/list/deque) so it is cleared whenever a server starts or stops. */
	public static <C extends Collection<?>> C track(C collection) {
		RESETS.add(collection::clear);
		return collection;
	}

	/** Registers a custom reset action to run whenever a server starts or stops. */
	public static void onReset(Runnable action) {
		RESETS.add(action);
	}

	/** Clears every tracked runtime state container (also usable by unit tests for isolation). */
	public static void resetAll() {
		for (Runnable reset : RESETS) {
			reset.run();
		}
	}
}
