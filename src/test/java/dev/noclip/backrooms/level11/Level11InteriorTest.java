package dev.noclip.backrooms.level11;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level11.Level11Floors.Plan;
import dev.noclip.backrooms.level11.Level11Floors.Room;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Interior variety (附件〈高樓內裝〉第二節): every floor has a signature (its template, its rooms in order, what is in
 * them); next-door floors differ, and within one block of the city floors repeat less than 1%.
 */
class Level11InteriorTest {
	/** Template, room kinds and sizes, and the whole furniture layer. */
	static long signature(Plan p) {
		long h = p.template().ordinal() * 31L + p.use().ordinal();
		for (Room r : p.rooms()) h = h * 1_000_003L + r.kind().ordinal() * 97L + r.w() * 13L + r.d();
		return h * 1_000_003L + Arrays.hashCode(p.l1()) * 31L + Arrays.hashCode(p.l2());
	}

	@Test
	void signaturesSeeTheDifference() {
		Building b = Level11RichnessGuardTest.sample(Level11LayoutTest.SEEDS[0], 1).getFirst();
		Plan p = Level11Floors.make(Level11LayoutTest.SEEDS[0], b, 1);
		long before = signature(p);
		p.put(1, 2, 2, Level11Props.get("trash_bin").code(L11.NORTH));
		assertTrue(signature(p) != before, "one more bin must change the signature");
	}

	@Test
	void nextDoorFloorsDifferAndBlocksRarelyRepeat() {
		int pairs = 0, same = 0, floors = 0, repeats = 0;
		for (long seed : Level11LayoutTest.SEEDS) {
			List<Building> all = Level11RichnessGuardTest.sample(seed, 340);
			Map<Long, Map<Long, Integer>> byCell = new HashMap<>();
			for (Building b : all) {
				long prev = 0;
				Map<Long, Integer> block = byCell.computeIfAbsent((long) Level11Layout.cellOf(b.x0()) << 32 ^ Level11Layout.cellOf(b.z0()), k -> new HashMap<>());
				for (int f = 1; f < b.floors(); f++) {
					long sig = signature(Level11Floors.plan(seed, b, f));
					if (f > 1) {
						pairs++;
						if (sig == prev) same++;
					}
					prev = sig;
					floors++;
					if (block.merge(sig, 1, Integer::sum) > 1) repeats++;
				}
			}
		}
		assertTrue(same * 100 < pairs, same + " of " + pairs + " next-door floors are the same");
		assertTrue(repeats * 100 < floors, repeats + " of " + floors + " floors repeat within their block");
	}

	/** B10: flats, hotel rooms and wards have beds, every head with its foot right behind it. */
	@Test
	void bedroomsHaveWholeBeds() {
		int rooms = 0, withBed = 0;
		for (long seed : Level11LayoutTest.SEEDS) {
			for (Building b : Level11RichnessGuardTest.sample(seed, 200)) {
				for (int f = 1; f < b.floors(); f += 2) {
					Plan p = Level11Floors.plan(seed, b, f);
					for (int z = 0; z < p.d(); z++) {
						for (int x = 0; x < p.w(); x++) {
							int c = p.at(1, x, z);
							if (c == L11.AIR || L11.isProp(c) || L11.mat(c).shape != L11.Shape.BED || L11.isTop(c)) continue;
							int foot = L11.opposite(L11.facing(c));
							int fx = x + L11.dx(foot), fz = z + L11.dz(foot);
							int other = fx < 0 || fz < 0 || fx >= p.w() || fz >= p.d() ? L11.AIR : p.at(1, fx, fz);
							assertTrue(other == L11.top(c), "bed head without its foot in " + b + " floor " + f + " at " + x + "," + z);
							// the head backs onto a real wall (not another bed, not open floor)
							int hx = x + L11.dx(L11.facing(c)), hz = z + L11.dz(L11.facing(c));
							int behind = hx < 0 || hz < 0 || hx >= p.w() || hz >= p.d() ? -1 : p.at(1, hx, hz);
							assertTrue(behind == -1 || behind != L11.AIR && !L11.isProp(behind) && L11.mat(behind).shape != L11.Shape.BED,
									"bed head not against a wall in " + b + " floor " + f + " at " + x + "," + z);
						}
					}
					for (Room r : p.rooms()) {
						if (r.kind() != Level11Floors.Kind.APARTMENT && r.kind() != Level11Floors.Kind.HOTEL_ROOM && r.kind() != Level11Floors.Kind.WARD) continue;
						rooms++;
						boolean found = false;
						for (int z = r.z0(); z <= r.z1() && !found; z++) {
							for (int x = r.x0(); x <= r.x1() && !found; x++) {
								int c = p.at(1, x, z);
								found = c != L11.AIR && !L11.isProp(c) && L11.mat(c).shape == L11.Shape.BED;
							}
						}
						if (found) withBed++;
					}
				}
			}
		}
		assertTrue(rooms > 50, "only " + rooms + " bedrooms sampled");
		assertTrue(withBed * 100 >= rooms * 97, withBed + " of " + rooms + " bedrooms have a bed");
	}
}
