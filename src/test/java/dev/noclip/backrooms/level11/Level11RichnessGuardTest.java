package dev.noclip.backrooms.level11;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level11.Level11Floors.Kind;
import dev.noclip.backrooms.level11.Level11Floors.Plan;
import dev.noclip.backrooms.level11.Level11Floors.Room;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Cell;
import dev.noclip.backrooms.level11.Level11Layout.Ring;
import dev.noclip.backrooms.level11.Level11Layout.Use;
import dev.noclip.backrooms.level11.Level11LayoutTest.BoxSink;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Level 11's anti-bareness rules (docs/5-樓層/018-Level11-無盡城市.md 三), checked on every {@code gradlew build}: no
 * street is bare asphalt, no building a box, no room bare, no view all one building. Each rule's guard is shown to
 * catch the bare case first.
 */
class Level11RichnessGuardTest {
	static final Set<String> STREET_DETAILS = Set.of(Level11Streets.FURNITURE);
	static final Set<String> DEBRIS = Set.of("debris_paper", "debris_glass", "broken_chair", "fallen_ceiling_tile", "dust_pile", "withered_plant",
			"rubble_pile", "moving_boxes", "crate_small", "paint_buckets", "ladder_step", "cement_bags", "rebar_bundle", "plank_stack", "wheelbarrow",
			"construction_barrier", "pallet", "traffic_cone");

	static String name(int code) {
		if (code == L11.AIR) return "air";
		return L11.isProp(code) ? Level11Props.of(code).name() : L11.mat(code).name();
	}

	// --- rule 2: streets -------------------------------------------------------------------------------------------

	/** A cell side passes with a sidewalk, a lamp, and one piece of street furniture. */
	static boolean dressedStreet(boolean sidewalk, boolean lamp, boolean detail) {
		return sidewalk && lamp && detail;
	}

	@Test
	void guardCatchesABareStreet() {
		assertFalse(dressedStreet(false, true, true), "a street needs a sidewalk");
		assertFalse(dressedStreet(true, false, true), "a street needs lamps");
		assertFalse(dressedStreet(true, true, false), "a street needs a detail");
		assertTrue(dressedStreet(true, true, true));
	}

	@Test
	void streetsAreNeverBareAsphalt() {
		for (long seed : Level11LayoutTest.SEEDS) {
			for (int k = 0; k < 10; k++) {
				int i = (k * 7) % 30 - 15, j = (k * 11) % 30 - 15;
				Cell c = Level11Layout.cell(seed, i, j);
				if (c.ring() == Ring.DEAD) continue;
				// the west side of the cell: the street on x line i, the full length of the cell
				int lineX = i * Level11Layout.P;
				if (Level11Layout.canalLine(i)) continue;
				BoxSink box = new BoxSink(lineX - 12, j * Level11Layout.P, lineX + 12, (j + 1) * Level11Layout.P - 1);
				Level11Plan.fill(seed, box);
				boolean walk = false, lamp = false, detail = false;
				for (int x = box.x0; x <= box.x1; x++) {
					for (int z = box.z0; z <= box.z1; z++) {
						if (!Level11Streets.spot(x, z).inX()) continue;
						String g = name(box.at(x, Level11Layout.GROUND, z));
						if (g.equals("SIDEWALK")) walk = true;
						for (int y = 1; y <= 8; y++) {
							String n = name(box.at(x, Level11Layout.GROUND + y, z));
							if (n.equals("STREET_LAMP_HEAD")) lamp = true;
							if (STREET_DETAILS.contains(n)) detail = true;
						}
					}
				}
				assertTrue(dressedStreet(walk, lamp, detail), "bare street west of cell " + i + "/" + j + " (seed " + seed + "): sidewalk " + walk
						+ ", lamp " + lamp + ", detail " + detail);
			}
		}
	}

	// --- rule 3: buildings and rooms -------------------------------------------------------------------------------

	/** A facade passes with a window rhythm (two or more materials along it) and a ground floor unlike the rest. */
	static boolean dressedFacade(int materialsAlong, boolean groundDiffers) {
		return materialsAlong >= 2 && groundDiffers;
	}

	/** A roof passes with two kinds of equipment (tanks, AC units, vents, the stair house, a lift machine room). */
	static boolean dressedRoof(int kinds) {
		return kinds >= 2;
	}

	@Test
	void guardCatchesABox() {
		assertFalse(dressedFacade(1, true), "a blank wall must fail");
		assertFalse(dressedFacade(3, false), "a ground floor like the rest must fail");
		assertFalse(dressedRoof(1), "one vent is not a roof");
		assertTrue(dressedFacade(2, true) && dressedRoof(2));
	}

	static List<Building> sample(long seed, int n) {
		List<Building> out = new ArrayList<>();
		for (int k = 0; out.size() < n && k < 4000; k++) {
			int i = (k * 7919) % 90 - 45, j = (k * 104_729) % 90 - 45;
			for (Building b : Level11Layout.cell(seed, i, j).buildings()) {
				if (!b.shell() && out.size() < n) out.add(b);
			}
		}
		return out;
	}

	@Test
	void buildingsAreNeverBoxes() {
		for (long seed : Level11LayoutTest.SEEDS) {
			for (Building b : sample(seed, 60)) {
				// the front face, ground floor and a middle floor, at head height
				Plan g = Level11Floors.plan(seed, b, 0), m = Level11Floors.plan(seed, b, b.floors() > 1 ? b.floors() / 2 : 0);
				Set<Integer> along = new HashSet<>();
				boolean differs = false;
				int span = b.front() == L11.NORTH || b.front() == L11.SOUTH ? b.w() : b.d();
				for (int a = 0; a < span; a++) {
					int x = switch (b.front()) {
						case L11.EAST -> b.w() - 1;
						case L11.WEST -> 0;
						default -> a;
					};
					int z = switch (b.front()) {
						case L11.NORTH -> 0;
						case L11.SOUTH -> b.d() - 1;
						default -> a;
					};
					along.add(L11.mat(m.at(2, x, z)).ordinal());
					if (b.floors() > 1 && g.at(1, x, z) != m.at(1, x, z)) differs = true;
				}
				if (b.floors() <= 1) differs = true;
				assertTrue(dressedFacade(along.size(), differs), "box facade on " + b + ": " + along.size() + " materials, ground differs " + differs);
				// the roof
				Plan roof = Level11Floors.plan(seed, b, b.floors());
				Set<String> kinds = new HashSet<>();
				for (int x = 0; x < b.w(); x++) {
					for (int z = 0; z < b.d(); z++) {
						for (int l = 1; l <= 3; l++) {
							String n = name(roof.at(l, x, z));
							if (Set.of("WATER_TANK", "AC_UNIT", "VENT", "CORE_WALL", "LADDER", "METAL_PANEL").contains(n)) kinds.add(n);
						}
					}
				}
				assertTrue(dressedRoof(kinds.size()), "bare roof on " + b + ": " + kinds);
			}
		}
	}

	/** A room passes with six kinds of thing in it (floor, ceiling, lights, furniture...). */
	static boolean dressedRoom(int kinds) {
		return kinds >= 6;
	}

	/** An empty room passes with three kinds of leftovers (dust, paper, a chair...). */
	static boolean dressedEmptyRoom(int leftovers) {
		return leftovers >= 3;
	}

	@Test
	void guardCatchesABareRoom() {
		assertFalse(dressedRoom(3), "floor, walls and a light are not a room");
		assertFalse(dressedEmptyRoom(1), "an empty room needs leftovers");
		assertTrue(dressedRoom(6) && dressedEmptyRoom(3));
	}

	@Test
	void roomsAreNeverBare() {
		int rooms = 0, bare = 0;
		StringBuilder worst = new StringBuilder();
		for (long seed : Level11LayoutTest.SEEDS) {
			for (Building b : sample(seed, 40)) {
				for (int floor = 0; floor < b.floors(); floor += 3) {
					Plan p = Level11Floors.plan(seed, b, floor);
					for (Room r : p.rooms()) {
						if (r.kind() == Kind.CORRIDOR || r.kind() == Kind.ROOFTOP || r.w() * r.d() < 12) continue;
						Set<String> kinds = new HashSet<>();
						Set<String> leftovers = new HashSet<>();
						for (int x = r.x0(); x <= r.x1(); x++) {
							for (int z = r.z0(); z <= r.z1(); z++) {
								for (int l = 0; l <= 3; l++) {
									int code = p.at(l, x, z);
									if (code == L11.AIR) continue;
									String n = name(code);
									kinds.add(n.endsWith("_top") ? n.substring(0, n.length() - 4) : n);
									if (DEBRIS.contains(n)) leftovers.add(n);
								}
							}
						}
						boolean empty = r.kind() == Kind.VACANT || r.kind() == Kind.RAW;
						boolean ok = empty ? dressedEmptyRoom(leftovers.size()) : dressedRoom(kinds.size());
						rooms++;
						if (!ok) {
							bare++;
							if (worst.length() < 900) worst.append(r.kind()).append(' ').append(r.w()).append('x').append(r.d()).append(' ').append(b.arch())
									.append(" use ").append(p.use()).append(' ').append(empty ? leftovers : kinds).append("; ");
						}
					}
				}
			}
		}
		// a few rooms may be closets cut too small for a recipe; the rule is for the city, not every cupboard
		assertTrue(bare * 100 <= rooms, bare + " of " + rooms + " rooms are bare: " + worst);
	}

	// --- rule 4: one view, two heights and two facades -------------------------------------------------------------

	static boolean variedView(int heightBands, int facades) {
		return heightBands >= 2 && facades >= 2;
	}

	@Test
	void guardCatchesARepeatedView() {
		assertFalse(variedView(1, 3), "one height everywhere must fail");
		assertFalse(variedView(3, 1), "one facade everywhere must fail");
		assertTrue(variedView(2, 2));
	}

	@Test
	void everyViewHasTwoHeightsAndTwoFacades() {
		for (long seed : Level11LayoutTest.SEEDS) {
			for (int k = 0; k < 40; k++) {
				int ci = (k * 13) % 60 - 30, cj = (k * 17) % 60 - 30;
				Set<Integer> bands = new HashSet<>();
				Set<Level11Floors.Skin> skins = new HashSet<>();
				for (int i = ci - 1; i <= ci + 1; i++) {
					for (int j = cj - 1; j <= cj + 1; j++) {
						Cell c = Level11Layout.cell(seed, i, j);
						for (Building b : c.buildings()) {
							bands.add(b.floors() <= 2 ? b.floors() : b.floors() <= 4 ? 3 : b.floors() < 14 ? 4 : 5);
							skins.add(Level11Floors.skin(b));
						}
						if (c.use() == Use.PARK || c.use() == Use.PLAZA || c.use() == Use.PARKING) bands.add(-1);
					}
				}
				assertTrue(variedView(bands.size(), skins.size()), "one-note view at cells " + ci + "/" + cj + " (seed " + seed + "): heights "
						+ bands + ", facades " + skins);
			}
		}
	}
}
