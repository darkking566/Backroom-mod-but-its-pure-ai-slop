package dev.noclip.backrooms.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ServerStateTest {
	@Test
	void resetAllClearsTrackedMapsCollectionsAndCallbacks() {
		Map<String, Integer> map = ServerState.track(new HashMap<>());
		Set<String> set = ServerState.track(new HashSet<>());
		List<String> list = ServerState.track(new ArrayList<>());
		AtomicInteger resets = new AtomicInteger();
		ServerState.onReset(resets::incrementAndGet);

		map.put("a", 1);
		set.add("b");
		list.add("c");

		ServerState.resetAll();

		assertTrue(map.isEmpty());
		assertTrue(set.isEmpty());
		assertTrue(list.isEmpty());
		assertEquals(1, resets.get());
	}
}
