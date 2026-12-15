package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.RoadWalk;
import dev.noclip.backrooms.core.RoadWalk.Walk;
import dev.noclip.backrooms.level9.Level9Layout.Highway;
import org.jspecify.annotations.Nullable;

/**
 * The signpost highways' rules (四.6), pure so the tests can walk them: where the arrow signs stand and what they say,
 * the walk counter ("only following the signs works", Wikidot), where the airport is, and the power line that leaves
 * a highway into the forest.
 *
 * <p>The counter: walking along a highway raises your best progress on it; falling back more than {@link #SLACK}
 * below your best, straying more than {@link #SLACK} sideways from its line, or jumping ahead faster than anyone can
 * walk (a teleport, a pearl, the watch's escort) starts it again from where you are. You reach the city (Level 11)
 * when your best passes the road's length <em>and</em> you followed the signs for at least half of it on this walk
 * (2026-12-11, implementation: so a player who lands halfway along still has a way, but cannot skip the road).
 */
final class Level9Highway {
	/** Signs every 50 blocks (四.6), on the sidewalk's inner row on the +x side, pointing the way. */
	static final int SIGN_EVERY = 50, SIGN_OFFSET = 5, SIGN_HEIGHT = 4;
	/** Blocks per mile at the plan's scale (1 km = 100 blocks). */
	static final double MILE = 161;
	/** Back or sideways this far and the count starts over (四.6). */
	static final double SLACK = 64;
	/** No one walks faster than this many blocks a second. */
	static final double FASTEST = RoadWalk.FASTEST;
	/** How much of the road has to be walked in one go for the end to count. */
	static final double HALF = 0.5;

	/** Where the airport sits along its highway (Wikidot: you always pass it), as a share of the length. */
	static final double AIRPORT_FROM = 0.4, AIRPORT_TO = 0.6;
	/** The terminal: across offsets {@code [8, 31)} on the -x side, {@code ±20} along; its door faces the street. */
	static final int TERMINAL_NEAR = 8, TERMINAL_FAR = 31, TERMINAL_HALF = 20, TERMINAL_H = 7;
	/** The runway behind it, in the back band. */
	static final int RUNWAY_NEAR = 42, RUNWAY_FAR = 66, RUNWAY_HALF = 70;

	/** Power lines: on some highways a line of poles leaves the road on the -x side and runs straight into the forest. */
	static final int POLE_EVERY = 40, WIRE_UP = 12;
	/** Walking this far along the wire gives a chance at Level 113 (四.6, 暫定). */
	static final double WIRE_WALK = 5000;
	/** How far the line runs before it simply ends. */
	static final int WIRE_LENGTH = 8000;
	/** Mid-journey highway landmarks (Phase 3): bridge dips, A.E.G. Site 9.3 markers & hunter camps. */
	static final int BRIDGE_MARGIN = 13, AEG_SIGN_EVERY = 2000, HUNTER_CAMP_EVERY = 3200;
	static final double BRIDGE_DIP = Level9Layout.GROUND - 2.3;

	private Level9Highway() {
	}

	/** The highway line nearest an x, and the section covering z there, or null. */
	static @Nullable Highway at(long seed, double x, double z) {
		int i = (int) Math.round(x / Level9Layout.CELL);
		return Level9Layout.highway(seed, i, z);
	}

	/** Sideways distance from a highway's line. */
	static double sideways(Highway h, double x) {
		return Math.abs(x - h.line() * Level9Layout.CELL);
	}

	// --- the walk counter ----------------------------------------------------------------------------------------

	/** A highway's key for its walk (core.RoadWalk.Walk). */
	static long key(Highway h) {
		return (long) h.line() << 32 ^ (h.start() & 0xFFFFFFFFL);
	}

	/** The walk after a second at {@code progress} along road {@code key}, {@code side} off its line (core.RoadWalk). */
	static @Nullable Walk next(@Nullable Walk walk, long key, double progress, double side, double seconds) {
		return RoadWalk.next(walk, key, progress, side, seconds, SLACK);
	}

	/** Whether a walk has reached the city end of a road of {@code length}. */
	static boolean arrived(Walk walk, double length) {
		return RoadWalk.arrived(walk, length, HALF);
	}

	// --- signs ---------------------------------------------------------------------------------------------------

	/** The highway a sign stands on at this column, or null: every 50 along, on the +x sidewalk's inner row. */
	static @Nullable Highway sign(long seed, Level9ChunkGenerator.Column c) {
		var s = c.street();
		if (s == null || !s.vertical() || s.side() < 0 || c.offset() != SIGN_OFFSET || c.crossing()) return null;
		Highway h = Level9Layout.highway(seed, s.line(), c.z());
		if (h == null) return null;
		double p = h.progress(c.z());
		if (p < 0 || p > h.length() || Math.floorMod((long) Math.round(p), SIGN_EVERY) != 0) return null;
		return h;
	}

	/** Miles left to the city on a sign at progress {@code p}: now and then the number is simply wrong (原創). */
	static int milesLeft(long seed, Highway h, double p) {
		int honest = (int) Math.max(0, Math.round((h.length() - p) / MILE));
		double u = Level9Layout.unit(seed, h.line(), (int) Math.round(p), 91);
		if (u < 0.06) return 1 + (int) (Level9Layout.unit(seed, h.line(), (int) Math.round(p), 92) * 250);
		return honest;
	}

	// --- the airport -------------------------------------------------------------------------------------------

	/** The airport's z along a highway: somewhere between 40% and 60% of the way. */
	static int airportZ(long seed, Highway h) {
		double f = AIRPORT_FROM + (AIRPORT_TO - AIRPORT_FROM) * Level9Layout.unit(seed, h.line(), h.start(), 71);
		return (int) Math.round(h.start() + h.dir() * f * h.length());
	}

	/**
	 * Where a column is in an airport: {offset from the line on the -x side, along from the terminal's middle}, or
	 * null when it is not in one. The street's own columns are never part of it.
	 */
	static int @Nullable [] airport(long seed, int x, int z) {
		int i = (int) Math.floor((double) x / Level9Layout.CELL) + 1;
		Highway h = Level9Layout.highway(seed, i, z);
		if (h == null) return null;
		int offset = i * Level9Layout.CELL - 1 - x;
		if (offset < TERMINAL_NEAR - 1 || offset >= RUNWAY_FAR) return null;
		int along = z - airportZ(seed, h);
		if (Math.abs(along) > RUNWAY_HALF) return null;
		return new int[] {offset, along};
	}

	static boolean terminal(int[] a) {
		return a[0] >= TERMINAL_NEAR && a[0] < TERMINAL_FAR && Math.abs(a[1]) <= TERMINAL_HALF;
	}

	static boolean runway(int[] a) {
		return a[0] >= RUNWAY_NEAR && a[0] < RUNWAY_FAR;
	}

	/** Deep enough inside the terminal to count as having walked in (the door is at offset {@code TERMINAL_NEAR}). */
	static boolean inside(int[] a) {
		return a[0] >= TERMINAL_NEAR + 4 && a[0] < TERMINAL_FAR - 1 && Math.abs(a[1]) < TERMINAL_HALF;
	}

	// --- the power line ----------------------------------------------------------------------------------------

	/** The power line leaving this highway, as its z (it runs toward -x from the line), or null if it has none. */
	static @Nullable Integer wireZ(long seed, Highway h) {
		if (Level9Layout.unit(seed, h.line(), h.start(), 72) >= 0.5) return null;
		double f = 0.1 + 0.2 * Level9Layout.unit(seed, h.line(), h.start(), 73);
		return (int) Math.round(h.start() + h.dir() * f * h.length());
	}

	/**
	 * The power line near a spot: {its z, how far along it the spot is (from the highway, toward -x)}, or null. Looks at
	 * the highway lines to the east within the wire's length.
	 */
	static int @Nullable [] wire(long seed, int x, int z, int reach) {
		int i0 = (int) Math.floor((double) x / Level9Layout.CELL) + 1;
		for (int i = i0; i <= i0 + WIRE_LENGTH / Level9Layout.CELL + 1; i++) {
			if (!Level9Layout.highwayLine(seed, i)) continue;
			Highway h = Level9Layout.highway(seed, i, z);
			if (h == null) continue;
			Integer wz = wireZ(seed, h);
			if (wz == null || Math.abs(z - wz) > reach) continue;
			int along = i * Level9Layout.CELL - 1 - x;
			if (along >= Level9Layout.LOT_NEAR && along <= WIRE_LENGTH) return new int[] {wz, along, i};
		}
		return null;
	}

	// --- highway concrete bridges, A.E.G. signs & roadside hunter camps -------------------------------------------

	/** Whether a highway column crosses a sunken wet basin that needs concrete guardrails & flanking water. */
	static boolean bridge(long seed, Level9ChunkGenerator.Column c) {
		var s = c.street();
		if (s == null || !s.vertical() || c.offset() < 7 || c.offset() > BRIDGE_MARGIN || c.crossing()) return false;
		return bridgeAtZ(seed, s.line(), c.z());
	}

	static boolean bridgeLot(long seed, Level9Layout.Street s, int lot) {
		if (!s.vertical()) return false;
		int alongMid = Level9Layout.LOT_FROM + lot * Level9Layout.LOT_W + Level9Layout.LOT_W / 2;
		for (int da = -7; da <= 7; da += 7) {
			int[] w = s.world(7, alongMid + da);
			if (bridgeAtZ(seed, s.line(), w[1])) return true;
		}
		return false;
	}

	private static boolean bridgeAtZ(long seed, int line, int z) {
		Highway h = Level9Layout.highway(seed, line, z);
		if (h == null) return false;
		double p = h.progress(z);
		if (p < 40 || p > h.length() - 40) return false;
		return Level9Layout.baseGround(seed, line * Level9Layout.CELL, z) < BRIDGE_DIP;
	}

	/** An A.E.G. "To Site 9.3" signpost standing on the -x sidewalk every ~2,000 blocks along a highway. */
	static @Nullable Highway aegSign(long seed, Level9ChunkGenerator.Column c) {
		var s = c.street();
		if (s == null || !s.vertical() || s.side() >= 0 || c.offset() != SIGN_OFFSET || c.crossing() || Level9Streets.lampAt(c)) return null;
		Highway h = Level9Layout.highway(seed, s.line(), c.z());
		if (h == null) return null;
		double p = h.progress(c.z());
		if (p < 500 || p > h.length() - 200 || Math.floorMod((long) Math.round(p), AEG_SIGN_EVERY) != 1000) return null;
		return h;
	}

	/** Roadside hunter temporary camp: {offset from line, z-along from camp center, camp floor z}, or null. */
	static int @Nullable [] camp(long seed, int x, int z) {
		int i = (int) Math.floor((double) x / Level9Layout.CELL) + 1;
		Highway h = Level9Layout.highway(seed, i, z);
		if (h == null) return null;
		int offset = i * Level9Layout.CELL - 1 - x;
		if (offset < 8 || offset > 15) return null;
		double p = h.progress(z);
		if (p < 600 || p > h.length() - 300) return null;
		long bucket = Math.floorDiv((long) Math.round(p), HUNTER_CAMP_EVERY);
		int campP = (int) (bucket * HUNTER_CAMP_EVERY + HUNTER_CAMP_EVERY / 2);
		int campZ = h.start() + h.dir() * campP;
		int dz = z - campZ;
		if (Math.abs(dz) > 3) return null;
		if (airport(seed, x, z) != null || wire(seed, x, z, 12) != null) return null;
		return new int[] {offset - 8, dz + 3, campZ};
	}

	static boolean campLot(long seed, Level9Layout.Street s, int lot) {
		if (!s.vertical() || s.side() >= 0) return false;
		int x = s.line() * Level9Layout.CELL - 1 - 10;
		int a0 = Level9Layout.LOT_FROM + lot * Level9Layout.LOT_W;
		for (int da = 0; da < Level9Layout.LOT_W; da += 3) {
			int[] w = s.world(10, a0 + da);
			if (camp(seed, x, w[1]) != null) return true;
		}
		int[] wEnd = s.world(10, a0 + Level9Layout.LOT_W - 1);
		return camp(seed, x, wEnd[1]) != null;
	}
}
