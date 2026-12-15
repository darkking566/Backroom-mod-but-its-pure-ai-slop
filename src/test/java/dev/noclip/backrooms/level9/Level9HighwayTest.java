package dev.noclip.backrooms.level9;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.core.RoadWalk.Walk;
import dev.noclip.backrooms.level9.Level9Layout.Highway;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The signpost highway's counter (四.6) and the ways out drawn along the streets (五.2). */
class Level9HighwayTest {
	private static final long SEED = 99;

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static Walk walk(Walk w, double p) {
		return Level9Highway.next(w, 7, p, 3, 1);
	}

	@Test
	void walkingForwardCounts() {
		Walk w = null;
		for (int p = 100; p <= 600; p += 5) w = walk(w, p);
		assertEquals(100, w.joined());
		assertEquals(600, w.best());
		// stepping back a little is fine
		w = walk(w, 560);
		assertEquals(600, w.best());
		assertEquals(100, w.joined());
	}

	@Test
	void goingBackOrStrayingStartsOver() {
		Walk w = null;
		for (int p = 0; p <= 500; p += 5) w = walk(w, p);
		Walk back = walk(w, 500 - Level9Highway.SLACK - 1);
		assertEquals(back.best(), back.joined(), "back more than 64 starts a new walk");
		assertNull(Level9Highway.next(w, 7, 505, Level9Highway.SLACK + 1, 1), "more than 64 off the line is off the road");
		Walk other = Level9Highway.next(w, 8, 505, 3, 1);
		assertEquals(505, other.joined(), "another road is another walk");
		Walk jump = walk(w, 500 + Level9Highway.FASTEST + 5);
		assertEquals(jump.best(), jump.joined(), "nobody walks that fast: a teleport starts over");
	}

	@Test
	void theEndNeedsHalfTheRoadWalked() {
		double length = 20_000;
		assertTrue(Level9Highway.arrived(new Walk(7, 9_000, 20_000, 0), length));
		assertFalse(Level9Highway.arrived(new Walk(7, 15_000, 20_000, 0), length));
		assertFalse(Level9Highway.arrived(new Walk(7, 0, 19_998, 0), length));
	}

	private static Highway someHighway() {
		for (int i = 0; i < 400; i++) {
			if (!Level9Layout.highwayLine(SEED, i)) continue;
			Highway h = Level9Layout.section(SEED, i, 0);
			if (h != null) return h;
		}
		throw new AssertionError("no highway");
	}

	@Test
	void signsEveryFiftyWithMilesLeft() {
		Highway h = someHighway();
		int x = h.line() * Level9Layout.CELL + Level9Highway.SIGN_OFFSET, signs = 0, honest = 0;
		for (int k = 0; k < 400; k++) {
			int z = h.start() + h.dir() * k;
			Highway on = Level9Highway.sign(SEED, Level9ChunkGenerator.column(SEED, x, z, false));
			if (on == null) continue;
			signs++;
			double p = on.progress(z);
			if (Level9Highway.milesLeft(SEED, on, p) == (int) Math.round((on.length() - p) / Level9Highway.MILE)) honest++;
		}
		assertTrue(signs >= 6 && signs <= 9, "signs in 400 blocks: " + signs);
		assertTrue(honest >= signs - 2, "most signs tell the truth: " + honest + "/" + signs);
	}

	@Test
	void theAirportIsMidwayAndHasATerminal() {
		Highway h = someHighway();
		int az = Level9Highway.airportZ(SEED, h);
		double share = h.progress(az) / h.length();
		assertTrue(share >= 0.4 && share <= 0.6, "airport at " + share);
		int x = h.line() * Level9Layout.CELL - 1 - 15;
		var c = Level9ChunkGenerator.column(SEED, x, az, false);
		assertNotNull(c.site());
		assertEquals(Level9Sites.Kind.AIRPORT, c.site().kind());
		assertTrue(Level9Highway.inside(new int[] {c.site().a(), c.site().b()}));
	}

	@Test
	void everyKindOfExitIsSomewhere() {
		Set<Level9Sites.Kind> seen = EnumSet.noneOf(Level9Sites.Kind.class);
		Set<Level9Sites.Kind> street = EnumSet.of(Level9Sites.Kind.CRACK, Level9Sites.Kind.TRAIL, Level9Sites.Kind.FIELD,
				Level9Sites.Kind.SNOW, Level9Sites.Kind.RUIN);
		for (int x = -2400; x < 2400 && !seen.containsAll(street); x += 2) {
			for (int z = -2400; z < 2400; z += 7) {
				var c = Level9ChunkGenerator.column(SEED, x, z, false);
				if (c.site() != null) seen.add(c.site().kind());
			}
		}
		Highway h = someHighway();
		Integer wz = null;
		for (int i = 0; i < 400 && wz == null; i++) {
			if (!Level9Layout.highwayLine(SEED, i)) continue;
			wz = Level9Highway.wireZ(SEED, Level9Layout.section(SEED, i, 0));
			if (wz != null) h = Level9Layout.section(SEED, i, 0);
		}
		assertNotNull(wz, "some highway has a power line");
		var c = Level9ChunkGenerator.column(SEED, h.line() * Level9Layout.CELL - 1 - 500, wz, false);
		assertEquals(Level9Sites.Kind.WIRE, c.site().kind(), "the wire runs 500 blocks out");
		seen.add(Level9Sites.Kind.WIRE);
		seen.add(Level9Sites.Kind.SIGN);
		seen.add(Level9Sites.Kind.AIRPORT);
		// Verify Phase 3 highway landmarks & abandoned post across a single highway run
		boolean bridge = false, aeg = false, camp = false;
		for (int z = h.start(); Math.abs(z - h.start()) < Math.min(8000, h.length()); z += h.dir() * 4) {
			if (!bridge && Level9ChunkGenerator.column(SEED, h.line() * Level9Layout.CELL + 7, z, false).site() instanceof Level9Sites.Site st
					&& st.kind() == Level9Sites.Kind.HIGHWAY_BRIDGE) bridge = true;
			if (!aeg && z == h.start() + h.dir() * 1000 && Level9ChunkGenerator.column(SEED, h.line() * Level9Layout.CELL - 1 - 5, z, false).site()
					instanceof Level9Sites.Site st && st.kind() == Level9Sites.Kind.HIGHWAY_AEG_SIGN) aeg = true;
			if (!camp && Math.abs(z - (h.start() + h.dir() * (Level9Highway.HUNTER_CAMP_EVERY / 2))) <= 4
					&& Level9ChunkGenerator.column(SEED, h.line() * Level9Layout.CELL - 1 - 10, z, false).site()
					instanceof Level9Sites.Site st && st.kind() == Level9Sites.Kind.HIGHWAY_CAMP) camp = true;
		}
		assertTrue(bridge && aeg && camp, "bridge=" + bridge + " aeg=" + aeg + " camp=" + camp);
		seen.add(Level9Sites.Kind.HIGHWAY_BRIDGE);
		seen.add(Level9Sites.Kind.HIGHWAY_AEG_SIGN);
		seen.add(Level9Sites.Kind.HIGHWAY_CAMP);
		assertEquals(EnumSet.allOf(Level9Sites.Kind.class), seen, "kinds found near the origin");
	}

	@Test
	void highway5000BlockScanIsFast() {
		Highway h = someHighway();
		long t0 = System.nanoTime();
		int x = h.line() * Level9Layout.CELL - 1 - 5;
		for (int k = 0; k < 5000; k += 2) {
			int z = h.start() + h.dir() * k;
			var col = Level9ChunkGenerator.column(SEED, x, z, false);
			Level9ChunkGenerator.blockAt(SEED, col, col.ground() + 1);
		}
		long ms = (System.nanoTime() - t0) / 1_000_000L;
		assertTrue(ms < 1500, "5,000-block highway scan took " + ms + " ms");
	}
}
