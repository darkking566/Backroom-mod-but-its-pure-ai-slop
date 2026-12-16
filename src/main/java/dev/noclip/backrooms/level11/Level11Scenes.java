package dev.noclip.backrooms.level11;

import static dev.noclip.backrooms.level11.L11.of;
import static dev.noclip.backrooms.level11.Level11Layout.FLOOR_H;
import static dev.noclip.backrooms.level11.Level11Layout.GROUND;
import static dev.noclip.backrooms.level11.Level11Layout.P;

import dev.noclip.backrooms.core.PlanNoise;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.level11.L11.Mat;
import dev.noclip.backrooms.level11.Level11Layout.Arch;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Cell;
import dev.noclip.backrooms.level11.Level11Layout.Ring;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The 27 reference scenes (附件〈場景對照〉, B23–B25): W01–W20 from Wikidot and F01–F07 from Fandom. Each scene either
 * pins a fixed cell design ({@link #ownCell}) with real {@link Level11Floors} interiors or frames one of the level's
 * existing landmarks (the capital, the bases, the exit street, the canal, the dead highway), and gives an exact camera
 * position, angle, time of day, and FOV for QC comparison sheets ({@code tools/make_level11_qc_sheet.py}).
 */
public final class Level11Scenes {
	/**
	 * {@code spanI}, {@code spanJ}: how many more cells east and south the scene takes (the streets between them go);
	 * {@code view}: the client's view distance in chunks for its QC shot (far skylines need more than the default).
	 */
	public record Scene(String id, int i, int j, double dx, double dy, double dz, float yaw, float pitch, int time, float fov,
			boolean ownCell, int group, int spanI, int spanJ, int view) {
		/** World camera coordinates {x, y, z}. */
		public double[] camera(long seed) {
			if (id.equals("W13")) {
				// on the path, just left of the planted bed, the deck running ahead and bending right
				int[] g = w13(box(this));
				return new double[] {g[0] + 1.5, g[4] + 1 + 1.6, g[1] + 0.5};
			}
			if (id.equals("W08")) {
				int[] b = Level11Exits.streetBox();
				return new double[] {Level11Exits.STREET_LINE * P + 0.5, GROUND + 8.0, b[1] - 16.5};
			}
			if (id.equals("W09")) {
				int[] b = Level11Exits.streetBox();
				return new double[] {Level11Exits.STREET_LINE * P - 1.5, GROUND + 2.5, b[1] - 1.5};
			}
			if (id.equals("W10")) {
				// up close to the one painting, so it fills the frame like the reference
				Cell c = Level11Layout.cell(seed, i, j);
				Building b = c.buildings().getFirst();
				int midX = (b.x0() + b.x1()) / 2;
				int gz1 = b.z1() - 2;
				return new double[] {midX + 0.5, GROUND + 0.9, gz1 - 0.4};
			}
			if (id.equals("W14")) {
				// in the crowd right under the sign wall, so the signs fill the top of the frame like the photo
				Level11Bases.Frame f = Level11Bases.frame(seed, Level11Bases.Base.BNTG);
				Building b = Level11Bases.building(seed, Level11Bases.Base.BNTG, f);
				return new double[] {(b.x0() + b.x1()) / 2 + 0.5, GROUND + 1.6, b.z0() - 9.5};
			}
			if (id.equals("W15")) {
				// in the street by Thebes's gate, looking up along the barricade so it runs across and away, trees standing in it
				// (U.E.C.'s gate faces east: +u is north, in is west, hence the scene's yaw 135)
				Level11Bases.Frame f = Level11Bases.frame(seed, Level11Bases.Base.UEC);
				// across the street from the heap's middle, so it runs the width of the frame as in the photo
				int u = (f.w() / 2 + Level11Bases.GATE_HALF + 3 + f.w() - 2) / 2;
				return new double[] {f.x(u, -10) + 0.5, GROUND + 1.8, f.z(u, -10) + 0.5};
			}
			if (id.equals("W11")) {
				Cell c = Level11Layout.cell(seed, i, j);
				return new double[] {c.x0() + 2.5, GROUND + 2.2, c.z0() + 28.5};
			}
			if (id.equals("F04")) {
				Cell c = Level11Layout.cell(seed, i, j);
				Building b = c.buildings().getFirst();
				// just south of the stair core, so its wall and doorways run down the left as in the photo
				int[] core = Level11Floors.coreBox(b);
				return new double[] {b.x0() + 3.5, GROUND + 2 * FLOOR_H + 1.8, b.z0() + core[3] + 4.5};
			}
			if (id.equals("F07")) {
				// from a low roof at the south edge, across the packed towers
				int[] b = box(this);
				return new double[] {(b[0] + b[2]) / 2 + 0.5, GROUND + dy, b[3] - 3.5};
			}
			if (id.equals("F01") || id.equals("F05")) {
				int[] b = box(this);
				return new double[] {(b[0] + b[2]) / 2 + 0.5, GROUND + dy, b[3] - 10.5};
			}
			if (id.equals("F06")) {
				int[] c = f06Camera(box(this));
				return new double[] {c[0] + 0.5, GROUND + dy, c[1] + 0.5};
			}
			if (id.equals("F03")) {
				// turned 25 deg right, so stand near the left edge
				int[] b = box(this);
				return new double[] {b[0] + 60.5, GROUND + dy, b[3] - 4.5};
			}
			if (id.equals("W03")) {
				int[] b = box(this);
				return new double[] {b[0] + 12.5, GROUND + dy, b[3] - W03_D + 28.5};
			}
			if (id.equals("W12")) {
				int[] b = box(this);
				return new double[] {b[0] + 60.5, GROUND + dy, b[3] - 6.5};
			}
			if (id.equals("W02")) {
				int[] b = box(this);
				return new double[] {b[0] + 3.5, GROUND + dy, (b[1] + b[3] - P) / 2 + 0.5};
			}
			if (id.equals("W04")) {
				int[] b = box(this);
				return new double[] {(i + 1) * P + 11.5, GROUND + dy, b[3] - 3.5};
			}
			if (id.equals("W06")) {
				int[] b = box(this);
				return new double[] {(b[0] + b[2]) / 2 + 0.5, GROUND + dy, b[3] - 3.5};
			}
			if (id.equals("W07")) {
				// the far corner of the crossroads at the kerb, diagonally across from the block, the street in front as in the photos
				return new double[] {(i + 2) * P + 9.5, GROUND + dy, (j + 2) * P + 9.5};
			}
			if (id.equals("W05")) {
				Building b = Level11Layout.cell(seed, i, j).buildings().getFirst();
				return new double[] {b.x1() - 5.5, GROUND + dy, b.z0() + 4.5};
			}
			if (id.equals("W18")) {
				Cell c = Level11Layout.cell(seed, i, j);
				// near enough that the block fills the frame edge to edge as in the photo
				return new double[] {c.x0() + 11.5, GROUND + dy, c.z1() - 1.5};
			}
			if (id.equals("W20")) {
				Cell c = Level11Layout.cell(seed, i, j);
				// in the lane, back on the street north of it, looking down it: the signed gable on the left, the lane and the
				// west row going away on the right
				return new double[] {c.x0() + 24.5, GROUND + dy, c.z0() + 1.5};
			}
			if (id.equals("W19")) {
				Cell c = Level11Layout.cell(seed, i, j);
				return new double[] {c.x0() + 25.5, GROUND + dy, c.z0() + 46.5};
			}
			if (id.equals("W16")) {
				int[] b = box(this);
				return new double[] {(b[0] + b[2]) / 2 + 0.5, GROUND + dy, b[3] - 2.5};
			}
			if (id.equals("W17")) {
				int[] b = box(this);
				return new double[] {b[0] + 2.5, GROUND + dy, b[1] + 2.5};
			}
			if (id.equals("F02")) {
				int[] c = f02Camera(box(this));
				return new double[] {c[0] + 0.5, GROUND + dy, c[1] + 0.5};
			}
			if (id.equals("W19")) {
				Cell c = Level11Layout.cell(seed, i, j);
				int rx0 = c.x0() + 8, rx1 = c.x1() - 8, rz0 = c.z0() + 10;
				return new double[] {(rx0 + rx1) / 2.0 - 1.5, GROUND - 12 + 2.2, rz0 + 4.5};
			}
			if (id.equals("W20")) {
				Cell c = Level11Layout.cell(seed, i, j);
				return new double[] {c.x0() + 25.5, GROUND + 2.2, c.z0() + 2.5};
			}
			return new double[] {i * P + dx, GROUND + dy, j * P + dz};
		}
	}

	private static final Map<String, Scene> SCENES = new LinkedHashMap<>();
	private static final Map<Long, String> CELL_TO_SCENE = new LinkedHashMap<>();
	/** W07's current era per level dimension hash (0 = 1921, 1 = 1966, 2 = 2011). */
	private static final Map<String, Integer> W07_ERA = ServerState.track(Collections.synchronizedMap(new LinkedHashMap<>()));

	private static void add(String id, int i, int j, double dx, double dy, double dz, float yaw, float pitch, int time, float fov,
			boolean ownCell, int group) {
		add(id, i, j, dx, dy, dz, yaw, pitch, time, fov, ownCell, group, 0, 0, 12);
	}

	private static void add(String id, int i, int j, double dx, double dy, double dz, float yaw, float pitch, int time, float fov,
			boolean ownCell, int group, int spanI, int spanJ, int view) {
		Scene s = new Scene(id, i, j, dx, dy, dz, yaw, pitch, time, fov, ownCell, group, spanI, spanJ, view);
		SCENES.put(id, s);
		if (!ownCell) return;
		for (int a = i; a <= i + spanI; a++) {
			for (int b = j; b <= j + spanJ; b++) {
				if (CELL_TO_SCENE.put(cellKey(a, b), id) != null) throw new IllegalStateException("Duplicate scene cell " + a + "," + b);
			}
		}
		if (spanI > 0 || spanJ > 0) SPANS.add(new int[] {i, j, i + spanI, j + spanJ});
	}

	/** Scenes over more than one cell: {i0, j0, i1, j1}. */
	private static final List<int[]> SPANS = new ArrayList<>();

	/**
	 * Whether the street on {@code line} (an x line if {@code xLine}) at cell row/column {@code alongCell} runs inside a
	 * scene that spans the cells both sides of it (then it is not a street: {@link Level11Layout#halfWidth} is 0).
	 */
	static boolean inSpan(int line, boolean xLine, int alongCell) {
		// a canal stays a canal through a span (W04's runs down its middle)
		if (xLine && Level11Layout.canalLine(line) && Level11Layout.ring(line * P, alongCell * P + P / 2) != Ring.DEAD) return false;
		for (int[] sp : SPANS) {
			if (xLine ? line > sp[0] && line <= sp[2] && alongCell >= sp[1] && alongCell <= sp[3]
					: line > sp[1] && line <= sp[3] && alongCell >= sp[0] && alongCell <= sp[2]) return true;
		}
		return false;
	}

	/** F07's dirt: about one block in seven of a band stained dark, patched raw or left bare grey. */
	private static int grime(long seed, int x, int y, int z, int skin) {
		return switch (PlanNoise.below(seed, x * 31 + z, y, 1242, 14)) {
			case 0 -> of(Mat.CONCRETE_DARK);
			case 1 -> of(Mat.PLASTER_OLD);
			default -> skin;
		};
	}

	/** The ground a scene builds on, {x0, z0, x1, z1}: its cells' interiors and the streets between them. */
	public static int[] box(Scene s) {
		int i1 = s.i() + s.spanI(), j1 = s.j() + s.spanJ();
		int cz = s.j() * P + P / 2, cx = s.i() * P + P / 2;
		return new int[] {s.i() * P + Level11Layout.halfWidth(s.i(), true, cz), s.j() * P + Level11Layout.halfWidth(s.j(), false, cx),
				(i1 + 1) * P - Level11Layout.halfWidth(i1 + 1, true, cz) - 1, (j1 + 1) * P - Level11Layout.halfWidth(j1 + 1, false, cx) - 1};
	}

	static {
		// Group 1 (B23): W01..W06, W08, W09, F01..F07
		// looking up the street: its far end sits low in the frame (0.77 down) as in the photo
		add("W01", 0, 1, 3.5, 2.2, 40.0, 180, -14, 6000, 50, true, 1);
		// from a rail platform far across a car park: one free-standing classical block, low brick, an avenue off right
		// the row of cells south too (the camera's right), left low, so no towers stand along the avenue (the centre line
		// stays on the first two rows: hence the - P)
		add("W02", 2, -5, 0, 6.0, 0, -90, -8, 6000, 50, true, 1, 2, 2, 12);
		// 12 in front of a strip of one-storey shops, a stone-clad block at left, a mast behind
		// spans the cells north and east too, left open, so only sky and the mast stand behind the shops as in the photo
		add("W03", 10, 2, 0, 2.2, 0, 205, -3, 6000, 55, true, 1, 1, 2, 12);
		// on a bridge over the canal, widened east to ~30 of water, glass towers along it
		// the canal runs down the span's first inner line (x line 7, kept: see inSpan); the west bank's towers stand in
		// cell 6 (further north than the first spot: cell (6, -3) is B.N.T.G.)
		add("W04", 6, -11, 0, 6.0, 0, 175, 4, 6000, 60, true, 1, 2, 2, 16);
		// along the north windows of a raw floor, looking west: window wall right, a column left, the ladder ahead
		add("W05", -3, -4, 0, 4 * FLOOR_H + 1.8, 0, 95, 6, 6000, 60, true, 1);
		// 86 back across a street from one long 6-storey dark brick block, empty ground behind it
		add("W06", -6, 1, 0, 2.5, 0, 180, -4, 6000, 40, true, 1, 1, 2, 12);
		add("W08", 4, 1, 0.5, 2.5, 10.0, 0, 12, 6000, 45, false, 1);
		add("W09", 4, 1, -1.5, 2.0, 14.0, -15, 30, 6000, 50, false, 1);
		// telephoto strips: a wall of towers ~260 out, the camera hovering at their middle, cut to 8:1 on the QC sheet
		add("F01", 58, 18, 0, 50.0, 0, 180, -2, 4500, 78, true, 1, 11, 5, 30);
		// an estate of slim towers seen across a wide crossing: ten cells by seven, the streets between them gone
		add("F02", 58, 10, 0, 1.0, 0, 180, -13, 3000, 50, true, 1, 9, 6, 28);
		// from a 25-storey roof over a panel-block estate: rows of long slabs, bare trees between, towers behind
		add("F03", 58, 39, 0, 100.0, 0, 205, 30, 5000, 45, true, 1, 6, 5, 24);
		add("F04", 50, 8, 16.0, 2 * FLOOR_H + 1.8, 16.0, -90, 2, 5000, 60, true, 1, 0, 0, 13);
		add("F05", 58, 25, 0, 58.0, 0, 180, 0, 7000, 78, true, 1, 11, 5, 30);
		// a new road below a raw sand bank, white towers along its top running off to the left
		add("F06", 58, 32, 0, 1.0, 0, 180, -9, 6000, 45, true, 1, 6, 5, 28);
		add("F07", 58, 46, 0, 30.0, 0, 180, 14, 5500, 62, true, 1, 2, 2, 16);

		// Group 2 (B24): W07, W11..W15
		// from across a crossroads, the 4-storey corner block square on; its era changes between shots
		// three cells by three round the crossing (its centre line i+2, j+2), so no tower stands behind the block
		add("W07", -5, -7, 0, 2.2, 0, 135, -4, 6000, 50, true, 2, 2, 2, 8);
		add("W11", -1, 0, 0, 2.2, 0, -90, -13, 6000, 50, true, 2);
		// a court two cells deep and wide: the blocks round it stand 55..95 off, as far as the photo's roof angles put them
		add("W12", -7, -3, 0, 2.2, 0, 172, -2, 6000, 50, true, 2, 1, 1, 12);
		// on a raised park walkway bending right, a crowd ahead, four tall blocks rising behind it (their feet hidden by the deck)
		add("W13", -14, 4, 0, 0, 0, 180, -7, 6000, 50, true, 2, 2, 3, 14);
		add("W14", 6, -3, 32.0, 2.2, 8.0, 0, -7, 6000, 62, false, 2);
		add("W15", 12, 9, 58.0, 2.2, 32.0, 100, 2, 6000, 60, false, 2);

		// Group 3 (B25): W10, W16..W20
		add("W10", 1, 0, 32.0, 2.0, 40.0, 0, 3, 6000, 30, true, 3);
		// across the street from a stepped Art Deco tower, dark low blocks between
		add("W16", 3, -7, 0, 2.0, 0, 180, -32, 6000, 64, true, 3, 0, 1, 12);
		// at the corner of a glass pyramid, looking up its edge
		add("W17", -2, -8, 0, 2.0, 0, -45, -45, 6000, 60, true, 3, 0, 0, 12);
		// from a car park, the corner of a narrow 4-storey brick block: long blank side wall left, front right
		add("W18", 8, -6, 0, 2.2, 0, -115, -8, 6000, 50, true, 3, 1, 0, 12);
		// standing at the end of a narrow tall archive room, looking down it: desks left, piers right, a gallery at the far end
		add("W19", -7, -7, 0, -13.0, 0, 172, 18, 6000, 65, true, 3);
		// at the end of a cobbled lane of pitched-roof houses, tram wires overhead, low sun
		add("W20", -11, -8, 0, 2.2, 0, -20, -8, 10500, 60, true, 3);
	}

	private Level11Scenes() {
	}

	private static long cellKey(int i, int j) {
		return (long) i << 32 ^ (j & 0xFFFFFFFFL);
	}

	public static List<Scene> all() {
		return List.copyOf(SCENES.values());
	}

	public static @Nullable Scene standard(String id) {
		return SCENES.get(id.toUpperCase(java.util.Locale.ROOT));
	}

	public static boolean isSceneCell(int i, int j) {
		return CELL_TO_SCENE.containsKey(cellKey(i, j));
	}

	/** Returns the site for {@code (i, j)} if it holds a pinned scene cell, or null. */
	public static Level11Sites.@Nullable Site siteAt(int i, int j) {
		String id = CELL_TO_SCENE.get(cellKey(i, j));
		if (id == null) return null;
		Scene scene = SCENES.get(id);
		return new Level11Sites.Site() {
			@Override
			public String id() {
				return "scene_" + id.toLowerCase(java.util.Locale.ROOT);
			}

			@Override
			public List<Building> buildings(long seed, int ci, int cj, int x0, int z0, int x1, int z1) {
				if (scene.spanI() == 0 && scene.spanJ() == 0) return Level11Scenes.buildingsFor(scene, seed, x0, z0, x1, z1);
				// a span: every cell lists the scene's buildings that reach into it (Level11Buildings draws each once)
				int[] b = box(scene);
				List<Building> mine = new ArrayList<>();
				for (Building o : Level11Scenes.buildingsFor(scene, seed, b[0], b[1], b[2], b[3])) {
					if (o.x1() >= ci * P && o.x0() < (ci + 1) * P && o.z1() >= cj * P && o.z0() < (cj + 1) * P) mine.add(o);
				}
				return List.copyOf(mine);
			}

			@Override
			public void paint(long seed, Cell cell, L11.Sink sink) {
				// a span paints once per sink, from the first of its cells the sink reaches
				int pi = Math.clamp(Level11Layout.cellOf(sink.minX()), scene.i(), scene.i() + scene.spanI());
				int pj = Math.clamp(Level11Layout.cellOf(sink.minZ()), scene.j(), scene.j() + scene.spanJ());
				if (cell.i() != pi || cell.j() != pj) return;
				Level11Scenes.paintFor(scene, seed, cell, sink);
			}
		};
	}

	// --- scene buildings & site painting ----------------------------------------------------------------------------

	private static Building bld(long seed, int i, int j, int k, Arch arch, Ring ring, int x0, int z0, int x1, int z1, int floors,
			int front, int style, int tint) {
		long id = Level11Layout.id(seed, i, j, k);
		return new Building(id, arch, ring, x0, z0, x1, z1, floors, front, false, style, tint);
	}

	private static List<Building> buildingsFor(Scene s, long seed, int x0, int z0, int x1, int z1) {
		int i = s.i(), j = s.j(), w = x1 - x0 + 1, d = z1 - z0 + 1;
		Ring ring = i >= 48 || j >= 48 ? Ring.DEAD : Ring.HUB;
		return switch (s.id()) {
			case "W01" -> List.of(
					bld(seed, i, j, 0, Arch.OFFICE, ring, x0 + 2, z0 + 2, x0 + w / 2 - 2, z1 - 2, 22, L11.WEST, 0, 2),
					bld(seed, i, j, 1, Arch.OFFICE, ring, x0 + w / 2 + 2, z0 + 2, x1 - 2, z1 - 2, 26, L11.EAST, 6, 1));
			case "W02" -> {
				// camera frame: forward +x from the platform, right +z; the avenue runs off at right 12..26
				int cx = x0 + 3, cz = (z0 + z1 - P) / 2;
				// the block 88 off, whole in the frame with its top just under the edge as in the photo; the brick shop 30 off
				yield List.of(bld(seed, i, j, 0, Arch.DECO, ring, cx + 88, cz - 56, cx + 118, cz - 16, 16, L11.WEST, 6, 0),
						bld(seed, i, j, 1, Arch.APARTMENT, ring, cx + 30, cz - 4, cx + 42, cz + 8, 1, L11.WEST, 1, 4),
						bld(seed, i, j, 2, Arch.APARTMENT, ring, cx + 120, cz - 12, cx + 140, cz + 8, 6, L11.WEST, 1, 12),
						bld(seed, i, j, 3, Arch.APARTMENT, ring, cx + 90, cz + 30, cx + 110, cz + 46, 4, L11.WEST, 1, 4),
						bld(seed, i, j, 4, Arch.APARTMENT, ring, cx + 125, cz + 30, cx + 150, cz + 50, 3, L11.WEST, 1, 8),
						bld(seed, i, j, 5, Arch.APARTMENT, ring, cx + 150, cz - 40, cx + 170, cz - 16, 7, L11.WEST, 1, 0));
			}
			case "W03" -> {
				int oz = z1 - W03_D;
				// the shops, a lower one set back at their left end, the blank side of a block at the far left
				yield List.of(bld(seed, i, j, 0, Arch.STRIP_MALL, ring, x0 + 16, oz + 3, x0 + 51, oz + 16, 1, L11.SOUTH, 4, 2),
						bld(seed, i, j, 1, Arch.APARTMENT, ring, x0 + 1, oz + 4, x0 + 10, oz + 16, 2, L11.EAST, 4, 0),
						bld(seed, i, j, 2, Arch.SHOPS, ring, x0 + 11, oz + 3, x0 + 15, oz + 12, 1, L11.SOUTH, 6, 0));
			}
			case "W04" -> {
				// along the widened canal's east promenade: a white block with blue bays near, glass towers beyond
				int c = (i + 1) * P, bx = c + 34;
				// the west bank, placed by the photo's angles from the camera (c + 11.5, z1 - 3.5; FOV 60): a green glass tower
				// running out of the top of the frame at the left edge, a blue one beside it a little lower and further back
				int cx = c + 11, cz = z1 - 4;
				yield List.of(bld(seed, i, j, 0, Arch.OFFICE, ring, bx, z1 - 70, bx + 22, z1 - 12, 18, L11.WEST, 6, 15),
						bld(seed, i, j, 1, Arch.OFFICE, ring, bx + 2, z1 - 120, bx + 26, z1 - 76, 26, L11.WEST, 0, 2),
						bld(seed, i, j, 2, Arch.OFFICE, ring, bx, z0 + 2, bx + 24, z1 - 126, 22, L11.WEST, 1, 10),
						bld(seed, i, j, 3, Arch.OFFICE, ring, cx - 54, cz - 80, cx - 32, cz - 60, 18, L11.EAST, 1, 0),
						bld(seed, i, j, 4, Arch.OFFICE, ring, cx - 48, cz - 110, cx - 33, cz - 90, 11, L11.EAST, 0, 0));
			}
			case "W05" -> List.of(
					bld(seed, i, j, 0, Arch.UNFINISHED, ring, x0 + 3, z0 + 3, x1 - 3, z1 - 3, 12, L11.SOUTH, 2, 1));
			case "W06" -> {
				int mx = (x0 + x1) / 2, front = z1 - 3 - 64;
				yield List.of(bld(seed, i, j, 0, Arch.APARTMENT, ring, mx - 42, front - 16, mx + 41, front, 6, L11.SOUTH, 3, 6));
			}
			// a 4-storey corner block seen from across the crossing, like the three photos
			case "W07" -> {
				// the crossroads where the span's inner streets were: (cx, cz); the block on its north-west corner
				int cx = (i + 2) * P, cz = (j + 2) * P;
				yield List.of(bld(seed, i, j, 0, Arch.DECO, ring, cx - 40, cz - 34, cx - 10, cz - 10, 4, L11.SOUTH, 2, 0),
						bld(seed, i, j, 1, Arch.APARTMENT, ring, cx + 10, cz - 40, cx + 30, cz - 12, 3, L11.SOUTH, 1, 12),
						bld(seed, i, j, 2, Arch.APARTMENT, ring, cx - 36, cz + 10, cx - 12, cz + 30, 2, L11.EAST, 1, 4));
			}
			// W11: a long narrow street between two rows of old blocks, the market down its middle
			case "W11" -> {
				int[] floors = {12, 10, 14, 11, 13, 10};
				int bw = (w - 6) / 3;
				List<Building> list = new ArrayList<>();
				for (int k = 0; k < 6; k++) {
					int bx = x0 + 2 + (k % 3) * (bw + 1);
					boolean north = k < 3;
					list.add(bld(seed, i, j, k, Arch.DECO, ring, bx, north ? z0 + 2 : z0 + 35, bx + bw - 1, north ? z0 + 21 : z1 - 2, floors[k] - 3,
							north ? L11.SOUTH : L11.NORTH, 2 + k % 2, 0));
				}
				yield list;
			}
			case "W10" -> List.of(
					bld(seed, i, j, 0, Arch.OFFICE_LOW, ring, x0 + 4, z0 + 6, x1 - 4, z1 - 6, 3, L11.SOUTH, 6, 0));
			case "W12" -> {
				// from the camera ({left, right, back, front} forward of it, read off the photo's angles): the brick block at
				// left, the grey one behind it, the long brick one right of centre, and a nearer brick one at the right edge
				int cx = x0 + 60, cz = z1 - 7;
				int[][] t = {{-52, -29, 69, 55}, {-37, -5, 84, 70}, {-6, 28, 97, 85}, {20, 34, 74, 60}};
				int[] style = {1, 7, 1, 4};
				List<Building> list = new ArrayList<>();
				for (int k = 0; k < t.length; k++) {
					list.add(bld(seed, i, j, k, Arch.APARTMENT, ring, cx + t[k][0], cz - t[k][2], cx + t[k][1], cz - t[k][3], 7, L11.SOUTH, style[k], 4));
				}
				yield list;
			}
			case "W16" -> {
				// the tower's 20-floor shaft at the back, a row of 4-floor dark blocks 30 in front of it
				int mx = (x0 + x1) / 2;
				yield List.of(bld(seed, i, j, 0, Arch.DECO, ring, mx - 22, z0 + 10, mx + 21, z0 + 43, 20, L11.SOUTH, 2, 0),
						bld(seed, i, j, 1, Arch.APARTMENT, ring, x0 + 1, z0 + 64, mx - 9, z0 + 84, 3, L11.SOUTH, 1, 6),
						bld(seed, i, j, 2, Arch.APARTMENT, ring, mx - 7, z0 + 60, mx + 14, z0 + 84, 3, L11.SOUTH, 1, 6),
						bld(seed, i, j, 3, Arch.APARTMENT, ring, mx + 16, z0 + 66, x1 - 1, z0 + 84, 2, L11.SOUTH, 1, 11));
			}
			case "W13" -> {
				int[] g = w13(new int[] {x0, z0, x1, z1});
				int cx = g[0] + 1, cz = g[1];
				Arch[] arch = {Arch.OFFICE, Arch.OFFICE, Arch.OFFICE, Arch.APARTMENT, Arch.SHOPS};
				int[][] look = {{2, 0}, {4, 0}, {3, 0}, {1, 4}, {6, 0}};
				List<Building> list = new ArrayList<>();
				for (int k = 0; k < W13_BLD.length; k++) {
					int[] t = W13_BLD[k];
					list.add(bld(seed, i, j, k, arch[k], ring, cx + t[0], cz - t[2], cx + t[1], cz - t[3], t[4], L11.SOUTH, look[k][0], look[k][1]));
				}
				yield list;
			}
			case "W17" -> List.of(
					// eight glass floors under the pyramid, set back from the corner the camera stands at
					bld(seed, i, j, 0, Arch.OFFICE, ring, x0 + 12, z0 + 12, x1 - 2, z1 - 2, 8, L11.NORTH, 0, 2));
			case "W18" -> List.of(
					bld(seed, i, j, 0, Arch.APARTMENT, ring, x0 + 30, z0 + 2, x0 + 42, z0 + 36, 4, L11.SOUTH, 1, 4));
			case "W19" -> List.of(
					bld(seed, i, j, 0, Arch.SHOPS, ring, x0 + 4, z0 + 4, x0 + 16, z0 + 14, 1, L11.SOUTH, 6, 0));
			// a lane down the middle: the signboard gable on the left as you look down it, old houses both sides
			case "W20" -> List.of(
					bld(seed, i, j, 0, Arch.HOUSE, ring, x0 + 32, z0 + 12, x1 - 3, z0 + 28, 2, L11.WEST, 7, 1),
					bld(seed, i, j, 1, Arch.HOUSE, ring, x0 + 32, z0 + 31, x1 - 3, z1 - 3, 2, L11.WEST, 5, 4),
					bld(seed, i, j, 2, Arch.HOUSE, ring, x0 + 3, z0 + 6, x0 + 18, z0 + 24, 2, L11.EAST, 6, 0),
					bld(seed, i, j, 3, Arch.CHURCH_OLD, ring, x0 + 3, z0 + 27, x0 + 18, z1 - 3, 2, L11.EAST, 4, 0));
			// the skyline: one row of identical towers along the far side, open ground in front to see them from
			case "F01" -> wall(seed, i, j, x0, z0, x1, z1, 12 | 4 << 8, false);
			case "F05" -> wall(seed, i, j, x0, z0, x1, z1, 11 | 3 << 8, true);
			case "F02" -> {
				// {forward, right, width, floors} from the camera, read off the photo (附件〈場景對照〉第六節)
				int[][] towers = {{415, -260, 35, 12}, {400, -207, 37, 17}, {330, -134, 24, 25}, {270, -99, 33, 25}, {190, -19, 47, 30},
						{250, 48, 46, 25}, {330, 120, 40, 22}, {405, 209, 50, 14}, {415, 268, 35, 10}, {380, -60, 30, 22}, {400, 60, 34, 20},
						{360, -170, 28, 18}, {300, -185, 30, 20}, {350, -240, 30, 18}, {255, -150, 26, 23}, {420, -120, 32, 21},
						{290, 175, 30, 16}};
				int[] cam = f02Camera(new int[] {x0, z0, x1, z1});
				List<Building> list = new ArrayList<>();
				for (int k = 0; k < towers.length; k++) {
					int[] t = towers[k];
					// the whole layout at 4/5: Minecraft's view is round, 28 chunks must reach the farthest corner
					int f = t[0] * 4 / 5, l = t[1] * 4 / 5, tw = t[2] * 4 / 5, fl = t[3];
					int bx = cam[0] + l - tw / 2, bz = cam[1] - f - 8;
					list.add(bld(seed, i, j, k, Arch.RESI_SLIM, Ring.DEAD, bx, bz, bx + tw - 1, bz + 15, fl, L11.SOUTH, 0, 11));
				}
				yield list;
			}
			case "F03" -> {
				// rows of 9-storey slabs 64 long and 12 deep, 34 between rows, staggered; a few taller blocks; f forward, l right
				int cx = x0 + 60, cz = z1 - 5;
				List<Building> list = new ArrayList<>();
				int k = 0;
				for (int r = 0; r < 8; r++) {
					int f = 40 + r * 34, off = r % 2 == 0 ? 0 : 38;
					for (int l = -50 + off; l + 64 <= x1 - cx - 2; l += 78, k++) {
						boolean tall = PlanNoise.unit(seed, r, l, 1225) < 0.12;
						int len = tall ? 20 : 64, dep = tall ? 20 : 12, fl = tall ? 14 + PlanNoise.below(seed, r, l, 1226, 4) : 9;
						int bx = cx + l, bz = cz - f - dep;
						if (bz < z0 + 1) continue;
						list.add(bld(seed, i, j, k, Arch.PANEL, Ring.EDGE, bx, bz, bx + len - 1, bz + dep - 1, fl, L11.SOUTH, 0, 1));
					}
				}
				yield list;
			}
			// shallow, so daylight reaches the middle from both long sides
			case "F04" -> List.of(
					bld(seed, i, j, 0, Arch.UNFINISHED, Ring.DEAD, x0 + 3, z0 + 6, x1 - 3, z1 - 6, 8, L11.SOUTH, 0, 0));
			case "F06" -> {
				// white towers on the bank along a road running off 30 deg to the left: u along it, v right of the camera
				int[] cam = f06Camera(new int[] {x0, z0, x1, z1});
				List<Building> list = new ArrayList<>();
				for (int k = 0; k < 11; k++) {
					int u = 60 + k * 36, v = f06Towers(u);
					int l = (int) (u * -0.5 + v * 0.866), f = (int) (u * 0.866 + v * 0.5), fl = Math.max(8, 14 - k / 2);
					int bx = cam[0] + l - 9, bz = cam[1] - f - 8;
					if (bx < x0 + 1 || bx + 17 > x1 - 1 || bz < z0 + 1) continue;
					list.add(bld(seed, i, j, k, Arch.RESI_SLIM, Ring.DEAD, bx, bz, bx + 17, bz + 15, fl, L11.NORTH, 0, 15));
				}
				yield list;
			}
			// a 3x3 block of unfinished brick, one gap between, all heights; the first (tallest) is where F07 is shot from
			case "F07" -> {
				// plots 11 wide, a 1-block gap: low blocks (4-6 floors) for the first 30, then towers of 11-17 floors
				int cx = (x0 + x1) / 2, cz = z1 - 3;
				int[] tints = {4, 1, 8, 4, 1, 4};
				List<Building> list = new ArrayList<>();
				int k = 0;
				for (int f = 14; f + 12 <= cz - z0 - 1; f += 14) {
					for (int l = -84 + (f / 14 % 2) * 6; l + 11 <= x1 - cx - 1; l += 12, k++) {
						if (cx + l < x0 + 1) continue;
						boolean low = f < 40;
						// ragged: heights 9-19, each set back 0-3 and a block narrower now and then, so gaps show between
						int fl = low ? 4 + PlanNoise.below(seed, f, l, 1231, 3) : 9 + PlanNoise.below(seed, f, l, 1232, 11);
						int back = PlanNoise.below(seed, f, l, 1234, 4), narrow = PlanNoise.below(seed, f, l, 1235, 2);
						int bx = cx + l + narrow, bz = cz - f - 12;
						if (bz < z0 + 1) continue;
						list.add(bld(seed, i, j, k, Arch.UNFINISHED, Ring.DEAD, bx, bz, bx + 10 - narrow, bz + 11 - back, fl, L11.SOUTH, 3,
								tints[PlanNoise.below(seed, f, l, 1233, tints.length)]));
					}
				}
				yield list;
			}
			default -> List.of();
		};
	}

	/** Where F02 is shot from, {x, z}: on the crossing near the span's south edge, looking north into the estate. */
	static int[] f02Camera(int[] box) {
		return new int[] {(box[0] + box[2]) / 2, box[3] - 12};
	}

	/** Where F06 is shot from, {x, z}: on the road, near the span's south edge, right of its middle. */
	static int[] f06Camera(int[] box) {
		return new int[] {box[0] + 220, box[3] - 10};
	}

	/** How far right of the road F06's tower line stands, {@code u} along it: nearer the road far off. */
	static int f06Towers(int u) {
		return 110 - u / 6;
	}

	/** F06's sand bank, {@code v} right of the camera at {@code u} along the road: rising from the kerb, gone behind the towers. */
	static int f06Bank(int u, int v) {
		return v < 22 || v > f06Towers(u) + 2 ? 0 : (int) Math.min(20, (v - 22) * 0.4);
	}

	/** A round crowned street tree, {@code h} to the crown's middle, radius {@code r}. */
	/**
	 * W13's blocks from the camera, set by the photo's angles (FOV 50, horizon at 0.625 of the frame): {left, right, back,
	 * front (both forward of the camera), floors}. The white glass block at left, the dark tower far behind straight ahead,
	 * the white grid block right of it, the brick block nearer at right, and low blocks hiding the big ones' feet.
	 */
	private static final int[][] W13_BLD = {{-46, -7, 134, 110, 15}, {-14, 14, 196, 172, 25}, {6, 46, 140, 116, 12}, {20, 48, 100, 78, 7},
			{-38, -10, 76, 62, 3}};

	/** W03: the old cell's depth, the shops placed from the span's south edge back. */
	private static final int W03_D = 54;

	/** W13's walkway: {path centre x, camera z, z where the bend starts, bend radius, deck y}. */
	static int[] w13(int[] box) {
		return new int[] {box[0] + 84, box[3] - 14, box[3] - 30, 26, GROUND + 9};
	}

	/** Signed offset from W13's walkway centre line (+ is right, the bend's inside), or NaN off its run. */
	private static double w13Offset(int[] g, double x, double z) {
		int xc = g[0], zt = g[2], r = g[3];
		if (z >= zt) return x - xc;
		if (x < xc + r) return r - Math.hypot(x - (xc + r), z - zt);
		return z - (zt - r);
	}

	/**
	 * W13: the raised park walkway, its deck 9 up over a street: grey plank strips, a planted bed of tall grass and flowers
	 * down the right under a dark rail, a tall wire fence and young trees down the left; it bends right and steps down at
	 * the east end.
	 */
	private static void paintW13(int[] box, L11.Sink sink) {
		int[] g = w13(box);
		int deck = g[4];
		// the white glass block: white floor bands, every other 8-wide bay standing a block proud (its waves); the grid block:
		// white frames round its windows
		int cx = g[0] + 1, cz = g[1];
		for (int k : new int[] {0, 2}) {
			int[] t = W13_BLD[k];
			int fz = cz - t[3], top = GROUND + t[4] * FLOOR_H;
			for (int x = Math.max(cx + t[0], sink.minX()); x <= Math.min(cx + t[1], sink.maxX()); x++) {
				for (int y = GROUND + FLOOR_H; y < top; y++) {
					boolean band = Math.floorMod(y - GROUND, FLOOR_H) == 0;
					if (k == 0) {
						boolean proud = Math.floorMod(x - cx - t[0], 16) >= 8;
						int z = proud ? fz + 1 : fz;
						if (z >= sink.minZ() && z <= sink.maxZ()) sink.set(x, y, z, of(band || Math.floorMod(x, 8) == 0 ? Mat.TILE_WHITE : Mat.CURTAIN_GREY));
					} else if (fz >= sink.minZ() && fz <= sink.maxZ() && (band || Math.floorMod(x - cx - t[0], 3) == 0)) {
						sink.set(x, y, fz, of(Mat.TILE_WHITE));
					}
				}
			}
		}
		for (int z = Math.max(box[1], sink.minZ()); z <= Math.min(box[3], sink.maxZ()); z++) {
			for (int x = Math.max(box[0], sink.minX()); x <= Math.min(box[2], sink.maxX()); x++) {
				double o = w13Offset(g, x + 0.5, z + 0.5);
				sink.set(x, GROUND, z, of(Math.abs(o - 0.5) < 10 ? Mat.ASPHALT : Mat.SIDEWALK));
				if (o < -4.5 || o >= 5.5) continue;
				// the east end steps down to the street
				int top = deck - Math.max(0, x - (box[2] - 10));
				if (top <= GROUND) continue;
				boolean stair = top < deck;
				boolean bed = !stair && o >= 2.5 && o < 4.5, rail = o >= 4.5, fence = o < -3.5;
				// plank strips across the run (along x on the straight, along z past the bend)
				int across = z >= g[2] ? z : x;
				int floor = of(Math.floorMod(across, 3) == 0 ? Mat.CONCRETE : Mat.SLAB_CONCRETE);
				sink.set(x, top - 1, z, of(Mat.CONCRETE_DARK));
				if (rail || fence) sink.set(x, top - 2, z, of(Mat.METAL_PANEL));
				sink.set(x, top, z, stair ? of(Mat.STAIRS_CONCRETE, L11.WEST) : bed ? of(Math.floorMod(x * 7 + z, 5) == 0 ? Mat.DEAD_GRASS : Mat.GRASS) : floor);
				if (Math.abs(o) < 1 && Math.floorMod(x + z, 9) == 0) for (int y = GROUND + 1; y < top - 1; y++) sink.set(x, y, z, of(Mat.COLUMN));
				if (rail) sink.set(x, top + 1, z, of(Mat.RAILING, z >= g[2] ? L11.WEST : L11.NORTH));
				if (fence && !stair) {
					for (int y = top + 1; y <= top + 2; y++) sink.set(x, y, z, of(Mat.FENCE_METAL, z >= g[2] ? L11.EAST : L11.SOUTH));
				}
				if (bed && Math.floorMod(x * 3 + z * 5, 4) != 0) {
					Level11Props.place(sink, x, top + 1, z, Math.floorMod(x + z * 3, 5) < 2 ? "plant_small" : "plant_tall", L11.WEST);
				}
				// young trees inside the fence
				if (!stair && z < g[1] - 10 && o >= -3.5 && o < -2.5 && Math.floorMod(z * 3 + x, 11) == 0) {
					for (int y = top + 1; y <= top + 4; y++) sink.set(x, y, z, of(Mat.TREE_LOG));
					for (int ax = -1; ax <= 1; ax++) for (int az = -1; az <= 1; az++) for (int dy = 4; dy <= 6; dy++) {
						if (ax == 0 && az == 0 && dy == 4) continue;
						if (Math.abs(ax) + Math.abs(az) + Math.abs(dy - 5) <= 2) sink.set(x + ax, top + dy, z + az, of(Mat.LEAVES));
					}
				}
			}
		}
	}

	private static void bigTree(L11.Sink sink, int x, int z, int h, int r) {
		bigTree(sink, x, z, h, r, Mat.LEAVES);
	}

	private static void bigTree(L11.Sink sink, int x, int z, int h, int r, Mat leaves) {
		for (int y = 1; y <= h; y++) sink.set(x, GROUND + y, z, of(Mat.TREE_LOG));
		for (int dy = -r; dy <= r; dy++) {
			for (int ax = -r; ax <= r; ax++) {
				for (int az = -r; az <= r; az++) {
					if (ax * ax + az * az + dy * dy * 2 > r * r + 1) continue;
					if (ax == 0 && az == 0 && dy <= 0) continue;
					sink.set(x + ax, GROUND + h + dy, z + az, of(leaves));
				}
			}
		}
	}

	/**
	 * F01, F05: the wall of estate towers, a front row 257 out from the camera and a taller row behind showing over it,
	 * the towers 30 wide with 6 between (F05's a little more ragged: a building site), houses in front of them.
	 * {@code tint}: two palette indices, low byte and next byte, the towers take one or the other.
	 */
	private static List<Building> wall(long seed, int i, int j, int x0, int z0, int x1, int z1, int tint, boolean site) {
		int cx = (x0 + x1) / 2, cz = z1 - 11;
		List<Building> list = new ArrayList<>();
		int k = 0;
		for (int row = 0; row < 2; row++) {
			int f = row == 0 ? 257 : 300, step = 36, off = row == 0 ? 0 : step / 2;
			for (int l = -380 + off; l + 30 <= 380; l += step, k++) {
				// tall enough to run out of the top of the frame as in both photos (their feet hidden by the low houses)
				int fl = row == 0 ? 23 + PlanNoise.below(seed, i * 31 + k, j, 1211, 9) : 28 + PlanNoise.below(seed, i * 31 + k, j, 1212, 5);
				if (site && PlanNoise.unit(seed, i * 31 + k, j, 1213) < 0.25) fl -= 6;
				int bx = cx + l, bz = cz - f - 8;
				if (bx < x0 + 1 || bx + 29 > x1 - 1) continue;
				int t = PlanNoise.unit(seed, i * 31 + k, j, 1218) < 0.5 ? tint : tint >> 8;
				list.add(bld(seed, i, j, k, Arch.RESI_SLIM, Ring.DEAD, bx, bz, bx + 29, bz + 15, fl, L11.SOUTH, 0, t & 0xFF));
			}
		}
		// low houses in front, among trees
		for (int l = -380; l + 12 <= 380; l += 20, k++) {
			int bx = cx + l, bz = cz - 230;
			if (bx < x0 + 1 || bx + 11 > x1 - 1) continue;
			list.add(bld(seed, i, j, k, Arch.HOUSE, Ring.DEAD, bx, bz, bx + 11, bz + 9, 3, L11.SOUTH, 6, 12));
		}
		return list;
	}

	private static void paintFor(Scene s, long seed, Cell cell, L11.Sink sink) {
		int[] box = box(s);
		int x0 = box[0], z0 = box[1], x1 = box[2], z1 = box[3];
		switch (s.id()) {
			case "W02" -> {
				// a car park to the far side, the avenue off at right, and the platform the camera stands on
				int cx = x0 + 3, cz = (z0 + z1 - P) / 2;
				int ax0 = Math.max(x0, sink.minX() - 1), ax1 = Math.min(x1, sink.maxX() + 1);
				int az0 = Math.max(z0, sink.minZ() - 1), az1 = Math.min(z1, sink.maxZ() + 1);
				for (int z = az0; z <= az1; z++) {
					for (int x = ax0; x <= ax1; x++) {
						int f = x - cx, r = z - cz;
						boolean avenue = r >= 12 && r <= 26 && f >= 30;
						Mat m = avenue ? Mat.ASPHALT : r > 26 || f > 100 && r > -50 ? Mat.SIDEWALK : Mat.ASPHALT;
						int code = of(m);
						if (avenue && r == 19 && Math.floorMod(f, 8) < 4) code = of(Mat.LANE_WHITE);
						if (!avenue && m == Mat.ASPHALT) code = of(Mat.GRAVEL);
						sink.set(x, GROUND, z, code);
						if (f >= -3 && f <= 3 && Math.abs(r) <= 12) {
							// the platform: deck at 5, a dark rail along its front edge, legs every 6
							sink.set(x, GROUND + 5, z, of(Mat.SLAB_CONCRETE, L11.NORTH));
														if (f == -1 && Math.floorMod(r, 6) == 0) for (int y = GROUND + 1; y <= GROUND + 4; y++) sink.set(x, y, z, of(Mat.COLUMN));
						}
					}
				}
			}

			case "W07" -> {
				// two streets crossing where the span's inner lines were, kerbs, and a wooden pole on each corner
				int cx = (s.i() + 2) * P, cz = (s.j() + 2) * P;
				for (int z = Math.max(z0, sink.minZ()); z <= Math.min(z1, sink.maxZ()); z++) {
					for (int x = Math.max(x0, sink.minX()); x <= Math.min(x1, sink.maxX()); x++) {
						int ax = Math.abs(x - cx), az = Math.abs(z - cz);
						boolean road = ax <= 6 || az <= 6;
						if (road) sink.set(x, GROUND, z, of((ax == 0 || az == 0) && ax + az > 8 && Math.floorMod(ax + az, 4) < 2 ? Mat.LANE_WHITE : Mat.ASPHALT));
						else if (ax <= 9 || az <= 9) sink.set(x, GROUND, z, of(ax == 7 || az == 7 ? Mat.CURB : Mat.SIDEWALK));
					}
				}
				for (int[] c : new int[][] {{8, -8}, {-8, 8}}) {
					int px = cx + c[0], pz = cz + c[1];
					for (int y = 1; y <= 9; y++) sink.set(px, GROUND + y, pz, of(Mat.TREE_LOG));
					for (int d = -2; d <= 2; d++) sink.set(px + d, GROUND + 8, pz, of(Mat.TREE_LOG));
				}
			}
			case "W04" -> {
				// the canal widened east: water from its old west edge to 22, a low stone bank, a tree-lined promenade
				int c = (s.i() + 1) * P;
				for (int z = Math.max(z0, sink.minZ()); z <= Math.min(z1, sink.maxZ()); z++) {
					for (int x = Math.max(c - 7, sink.minX()); x <= Math.min(c + 32, sink.maxX()); x++) {
						int a = x - c;
						if (a <= 22) {
							// the old canal's east promenade lamps and railing would stand in the water
							for (int y = GROUND + 1; y <= GROUND + Level11Streets.LAMP_H + 1; y++) sink.clear(x, y, z);
							sink.clear(x, GROUND, z);
							sink.clear(x, GROUND - 1, z);
							sink.set(x, Level11Streets.CANAL_BED, z, of(Mat.CANAL_STONE));
							for (int y = Level11Streets.CANAL_BED + 1; y <= Level11Streets.CANAL_WATER; y++) sink.set(x, y, z, of(Mat.WATER));
						} else if (a <= 24) {
							for (int y = Level11Streets.CANAL_BED + 1; y <= GROUND; y++) sink.set(x, y, z, of(Mat.CANAL_STONE));
							if (a == 24) sink.set(x, GROUND + 1, z, of(Mat.RAILING, L11.WEST));
						} else {
							sink.set(x, GROUND, z, of(Mat.PAVERS));
							if (a == 28 && Math.floorMod(z, 8) == 0) bigTree(sink, x, z, 4, 2);
						}
					}
				}
				// the bridge the camera stands on, and a low one far up the canal
				for (int x = Math.max(c - 12, sink.minX()); x <= Math.min(c + 26, sink.maxX()); x++) {
					for (int z = Math.max(z1 - 8, sink.minZ()); z <= Math.min(z1 - 1, sink.maxZ()); z++) {
						// no railing on its north edge: the photo is taken over it, nothing of it in the frame
						sink.set(x, GROUND + 4, z, of(Mat.SLAB_CONCRETE, L11.NORTH));
					}
					for (int z = Math.max(z0 + 10, sink.minZ()); z <= Math.min(z0 + 14, sink.maxZ()); z++) sink.set(x, GROUND, z, of(Mat.CONCRETE));
				}
			}
			case "W03" -> {
				// a cobbled forecourt, a railed ramp along the left, the radio mast standing up behind the shops
				int oz = z1 - W03_D;
				for (int x = x0; x <= x1; x++) {
					for (int z = oz + 17; z <= z1; z++) sink.set(x, GROUND, z, of(z < oz + 20 ? Mat.PAVERS : Mat.COBBLE));
				}
				for (int x = x0 + 14; x <= x0 + 22; x++) sink.set(x, GROUND + 1, oz + 21, of(Mat.RAILING, L11.SOUTH));
				int mx = x0 + 42, mz = oz + 6;
				for (int y = GROUND + 6; y <= GROUND + 60; y++) sink.set(mx, y, mz, of(y % 3 == 0 ? Mat.COLUMN : Mat.SCAFFOLD));
			}
			case "W05" -> {
				// Bare columns and A-frame ladder on floor 4 (W05 unfinished office)
				int y = GROUND + 4 * FLOOR_H + 1;
				Building b = cell.buildings().getFirst();
				// a tall A-frame ladder in the right foreground (two ladder faces back to back), the north edge glazed
				// rungs facing the camera (it looks west; a ladder seen edge-on draws nothing), 1.5 right of it and 2-4 ahead so
				// it stands nearly floor to ceiling in the frame, midway between the columns (a 6 grid from the building's corner)
				int lx = b.x1() - b.x0() - 9;
				lx = b.x0() + lx + Math.floorMod(3 - lx, 6);
				for (int dy = 0; dy < 4; dy++) {
					sink.set(lx, y + dy, b.z0() + 3, of(Mat.LADDER, L11.EAST));
					sink.set(lx - 1, y + dy, b.z0() + 3, of(Mat.LADDER, L11.WEST));
				}
				for (int x = b.x0() + 1; x < b.x1(); x++) {
					if (Math.floorMod(x - b.x0(), 6) == 0) continue;
					for (int dy = 0; dy < 3; dy++) sink.set(x, y + dy, b.z0(), of(dy == 0 ? Mat.CONCRETE_RAW : Mat.WINDOW));
				}
				Level11Props.place(sink, b.x1() - 12, y, b.z0() + 3, "ladder_step", L11.EAST);
				Level11Props.place(sink, b.x1() - 16, y, b.z0() + 6, "cement_bags", L11.EAST);
				Level11Props.place(sink, b.x1() - 9, y, b.z0() + 6, "paint_buckets", L11.NORTH);
				for (int gx = x0 + 6; gx <= x1 - 6; gx += 6) {
					for (int gz = z0 + 6; gz <= z1 - 6; gz += 6) {
						sink.set(gx, y + 2, gz, of(Mat.LIGHT_PANEL));
					}
				}
			}
			case "W06" -> {
				// Colored window accents on 6-storey grey apartment + parked cars + roadworks
				Building b = buildingsFor(s, seed, x0, z0, x1, z1).getFirst();
				// the street right in front of it, a pavement each side
				for (int z = Math.max(b.z1() + 1, sink.minZ()); z <= Math.min(z1, sink.maxZ()); z++) {
					for (int x = Math.max(x0, sink.minX()); x <= Math.min(x1, sink.maxX()); x++) {
						// distance in front of the camera: a wide road from the near kerb right up to the block's pavement, as in the photo
						int r = z1 - 3 - z, far = z1 - 3 - b.z1() - 6;
						sink.set(x, GROUND, z, of(r < 6 ? Mat.SIDEWALK : r == 6 || r == far ? Mat.CURB : r < far ? Mat.ASPHALT : Mat.SIDEWALK));
					}
				}
				// the photo's wall is dark grey brick round the windows: the slab edge, the sill row and the piers between bays
				for (int fl = 1; fl <= b.floors(); fl++) {
					int fy = b.floorY(fl);
					for (int x = b.x0() + 1; x < b.x1(); x++) {
						sink.set(x, fy, b.z1(), of(Mat.CONCRETE_DARK));
						if (fl == b.floors()) continue;
						sink.set(x, fy + 1, b.z1(), of(Mat.CONCRETE_DARK));
						if ((x - b.x0()) % 3 == 0) {
							sink.set(x, fy + 2, b.z1(), of(Mat.CONCRETE_DARK));
							sink.set(x, fy + 3, b.z1(), of(Mat.CONCRETE_DARK));
						}
					}
				}
				for (int fl = 1; fl < b.floors(); fl++) {
					int fy = b.floorY(fl);
					for (int x = b.x0() + 2; x <= b.x1() - 2; x += 6) {
						sink.set(x, fy + 2, b.z1(), L11.tinted(Mat.PANEL_COLOUR, (fl + x) % 5 + 2));
					}
				}
				int kz = b.z1() + 8;
				Level11Streets.placeCar(sink, b.x0() + 10, GROUND + 1, kz, Mat.CAR_SEDAN, L11.EAST);
				Level11Streets.placeCar(sink, b.x0() + 22, GROUND + 1, kz, Mat.CAR_TAXI, L11.EAST);
				Level11Streets.placeCar(sink, b.x0() + 30, GROUND + 1, kz, Mat.CAR_SEDAN, L11.EAST);
				for (int x = b.x1() - 14; x <= b.x1() - 4; x += 2) {
					Level11Props.place(sink, x, GROUND + 1, b.z1() + 2, "construction_barrier", L11.SOUTH);
				}
			}
			case "W10" -> {
				// Capital Museum gallery: ground-floor open hall with W10 desert painting on far wall
				Building b = cell.buildings().getFirst();
				int gx0 = b.x0() + 2, gx1 = b.x1() - 2, gz0 = b.z0() + 2, gz1 = b.z1() - 2;
				for (int z = gz0; z <= gz1; z++) {
					for (int x = gx0; x <= gx1; x++) {
						sink.set(x, GROUND, z, of(Mat.FLOOR_TERRAZZO));
						for (int dy = 1; dy <= 3; dy++) sink.clear(x, GROUND + dy, z);
						if ((x - gx0) % 4 == 0 && (z - gz0) % 4 == 0) sink.set(x, GROUND + 3, z, of(Mat.LIGHT_PANEL));
					}
				}
				for (int x = gx0; x <= gx1; x++) {
					for (int dy = 1; dy <= 3; dy++) sink.set(x, GROUND + dy, gz1 + 1, of(Mat.STONE_BEIGE));
				}
				// one painting (each block is the whole picture in its frame), at eye height
				int midX = (gx0 + gx1) / 2;
				sink.set(midX, GROUND + 2, gz1, of(Mat.PAINTING_1790, L11.NORTH));
				sink.set(midX, GROUND + 1, gz1, of(Mat.STONE_BEIGE));
				Level11Props.place(sink, midX - 4, GROUND + 1, gz1 - 4, "lobby_armchair", L11.SOUTH);
				Level11Props.place(sink, midX + 4, GROUND + 1, gz1 - 4, "lobby_armchair", L11.SOUTH);
				Level11Props.place(sink, midX, GROUND + 1, gz1 - 5, "coffee_table_glass", L11.NORTH);
			}
			case "W12" -> {
				// the photo's blocks are brick right through, no pale floor bands: the slab edges take the wall's brick (the
				// grey one stays; the long one right of centre is the darker brown)
				Mat[] brick = {Mat.BRICK_RED, null, Mat.BRICK_BROWN, Mat.BRICK_RED};
				List<Building> blocks = buildingsFor(s, seed, x0, z0, x1, z1);
				for (int k = 0; k < blocks.size(); k++) {
					Building b = blocks.get(k);
					if (brick[k] == null) continue;
					for (int fl = 1; fl <= b.floors(); fl++) {
						int y = b.floorY(fl);
						for (int x = b.x0(); x <= b.x1(); x++) {
							sink.set(x, y, b.z0(), of(brick[k]));
							sink.set(x, y, b.z1(), of(brick[k]));
						}
						for (int z = b.z0(); z <= b.z1(); z++) {
							sink.set(b.x0(), y, z, of(brick[k]));
							sink.set(b.x1(), y, z, of(brick[k]));
						}
					}
				}
				// a flea market (W12) on a grey asphalt lot: tables of goods, white tents behind
				int cx = x0 + 60, cz = z1 - 7;
				for (int x = cx - 40; x <= cx + 40; x++) {
					for (int z = cz - 50; z <= z1; z++) sink.set(x, GROUND, z, of(PlanNoise.below(seed, x, z, 1240, 5) == 0 ? Mat.ASPHALT_CRACKED : Mat.ASPHALT));
				}
				String[] wares = {"clothes_rack", "mannequin", "magazine_rack", "basket_stack", "toy_box", "picture_frame", "floor_lamp",
						"moving_boxes", "crate", "crate_small", "bedside_lamp", "upright_piano", "shoe_rack", "fan_standing", "radiator"};
				int n = 0;
				for (int x = cx - 34; x <= cx + 34; x += 7) {
					for (int z = cz - 46; z <= cz - 6; z += 7, n++) {
						// the far rows under white tents, the near ones open tables
						if (z < cz - 28) {
							for (int dx = -2; dx <= 2; dx++) {
								for (int dz = -2; dz <= 1; dz++) sink.set(x + dx, GROUND + 3, z + dz, L11.tinted(Mat.AWNING, 15));
							}
						}
						for (int dx = -1; dx <= 1; dx++) {
							Level11Props.place(sink, x + dx, GROUND + 1, z, "dining_table", L11.SOUTH);
							Level11Props.place(sink, x + dx, GROUND + 1, z - 1, wares[Math.floorMod(n * 3 + dx * 5 + x, wares.length)], L11.SOUTH);
						}
						if (n % 3 == 0) Level11Props.place(sink, x, GROUND + 1, z + 2, "rug", L11.SOUTH);
						else if (n % 3 == 1) Level11Props.place(sink, x + 3, GROUND + 1, z, "shopping_cart", L11.WEST);
					}
				}
			}
			case "W11" -> {
				// the market street (z0+22..z0+34): pavers, a row of stalls under awnings down each side, the middle left free
				for (int x = x0; x <= x1; x++) {
					for (int z = z0 + 22; z <= z0 + 34; z++) sink.set(x, GROUND, z, of(Mat.PAVERS));
				}
				String[] counters = {"checkout_counter", "bakery_case", "dining_table", "cafe_table", "checkout_register"};
				String[] wares = {"clothes_rack", "crate", "basket_stack", "store_shelf_stocked", "magazine_rack", "fridge_display", "mannequin"};
				int n = 0;
				for (int x = x0 + 6; x <= x1 - 4; x += 5, n++) {
					for (int side = 0; side < 2; side++) {
						int zc = side == 0 ? z0 + 24 : z0 + 32, out = side == 0 ? L11.SOUTH : L11.NORTH, back = side == 0 ? -1 : 1;
						// white market tents, now and then a coloured one
						int tint = n % 4 == 3 ? Math.floorMod(n * 5 + side * 7, 16) : 15;
						for (int dx = -1; dx <= 2; dx++) {
							for (int dz = -1; dz <= 1; dz++) sink.set(x + dx, GROUND + 3, zc + dz, L11.tinted(Mat.AWNING, tint));
						}
						for (int dx = 0; dx <= 1; dx++) {
							Level11Props.place(sink, x + dx, GROUND + 1, zc, counters[Math.floorMod(n + dx + side, counters.length)], out);
							Level11Props.place(sink, x + dx, GROUND + 1, zc + back, wares[Math.floorMod(n * 3 + dx + side * 2, wares.length)], out);
						}
					}
					if (n % 3 == 1) {
						for (int y = 1; y <= 5; y++) sink.set(x + 3, GROUND + y, z0 + 22, of(Mat.TRAFFIC_POLE));
						sink.set(x + 3, GROUND + 5, z0 + 22, of(Mat.TRAFFIC_LIGHT, L11.WEST));
					}
				}
			}
			case "W16" -> {
				// setbacks: 5-floor tiers stepping in 4 each, the top two split in twin towers; stone piers between window strips
				Building b = buildingsFor(s, seed, x0, z0, x1, z1).getFirst();
				int y = b.roofY() + 1;
				for (int tier = 1; tier <= 4; tier++) {
					int in = tier * 4, h = 5 * FLOOR_H;
					int tx0 = b.x0() + in, tx1 = b.x1() - in, tz0 = b.z0() + in, tz1 = b.z1() - in;
					int gap0 = (tx0 + tx1) / 2 - 1, gap1 = gap0 + 2;
					for (int dy = 0; dy < h; dy++) {
						for (int z = tz0; z <= tz1; z++) {
							for (int x = tx0; x <= tx1; x++) {
								boolean split = tier >= 3 && x >= gap0 && x <= gap1;
								boolean edge = x == tx0 || x == tx1 || z == tz0 || z == tz1 || tier >= 3 && (x == gap0 - 1 || x == gap1 + 1);
								if (split || !edge) {
									if (!split && dy == h - 1) sink.set(x, y + dy, z, of(Mat.ROOF_TAR));
									continue;
								}
								boolean corner = (x == tx0 || x == tx1) && (z == tz0 || z == tz1);
								int run = z == tz0 || z == tz1 ? x : z;
								boolean pier = corner || Math.floorMod(run, 2) == 0 || dy % FLOOR_H == 0 || dy == h - 1;
								sink.set(x, y + dy, z, of(pier ? Mat.STONE_BEIGE : Mat.WINDOW));
							}
						}
					}
					y += h;
				}
				// a mast on each twin top
				int mz = (b.z0() + b.z1()) / 2, q = (b.x1() - b.x0()) / 4;
				for (int k = 0; k < 14; k++) {
					sink.set(b.x0() + q, y + k, mz, of(Mat.COLUMN));
					sink.set(b.x1() - q, y + k, mz, of(Mat.COLUMN));
				}
			}
			case "W17" -> {
				// a true pyramid of glass from the roof to a point: each side steps in one block every 8 up
				Building b = buildingsFor(s, seed, x0, z0, x1, z1).getFirst();
				for (int y = b.roofY() + 1, in = 0; y <= Level11Layout.MAX_Y - 1; y++) {
					if ((y - b.roofY()) % 8 == 0) in++;
					int px0 = b.x0() + in, px1 = b.x1() - in, pz0 = b.z0() + in, pz1 = b.z1() - in;
					if (px0 > px1 || pz0 > pz1) break;
					for (int z = pz0; z <= pz1; z++) {
						for (int x = px0; x <= px1; x++) {
							if (x != px0 && x != px1 && z != pz0 && z != pz1) continue;
							int run = z == pz0 || z == pz1 ? x : z;
							boolean mullion = Math.floorMod(run, 4) == 0 || (y - b.roofY()) % 4 == 0;
							sink.set(x, y, z, of(mullion ? Mat.CURTAIN_GREY : Mat.CURTAIN_BLUE));
						}
					}
				}
			}
			case "W18" -> {
				// the long west side a blank brick wall, a faded whitewashed sign band low on it; a toothed parapet; a car park
				// (a span: the cell east is left open, a lot beyond the block, so no tower stands right of it)
				Building b = buildingsFor(s, seed, x0, z0, x1, z1).getFirst();
				for (int z = z0; z <= z1; z++) {
					for (int x = b.x1() + 2; x <= x1; x++) sink.set(x, GROUND, z, of(Math.floorMod(x, 7) == 0 && z > b.z0() ? Mat.LANE_WHITE : Mat.ASPHALT));
				}
				int top = b.roofY();
				for (int z = b.z0(); z <= b.z1(); z++) {
					for (int y = GROUND + 1; y <= top; y++) {
						boolean faded = y >= GROUND + 3 && y <= GROUND + 9 && z > b.z0() + 3 && z < b.z1() - 3
								&& PlanNoise.unit(seed, z, y, 1241) < 0.75 - (y - GROUND - 3) * 0.08;
						sink.set(b.x0(), y, z, of(faded ? Mat.STUCCO : Mat.BRICK_RED));
					}
				}
				for (int x = b.x0(); x <= b.x1(); x++) {
					for (int z = b.z0(); z <= b.z1(); z++) {
						boolean edge = x == b.x0() || x == b.x1() || z == b.z0() || z == b.z1();
						if (!edge) continue;
						sink.set(x, top + 1, z, of(Mat.BRICK_RED));
						if (Math.floorMod(x + z, 2) == 0) sink.set(x, top + 2, z, of(Mat.STONE_BEIGE));
					}
				}
				for (int z = z0 + 2; z <= z1; z++) {
					for (int x = x0; x < b.x0() - 1; x++) sink.set(x, GROUND, z, of(Math.floorMod(z, 6) == 0 && x > x0 + 16 ? Mat.LANE_WHITE : Mat.ASPHALT));
				}
				Level11Streets.placeCar(sink, b.x0() - 6, GROUND + 1, b.z0() + 8, Mat.CAR_VAN, L11.NORTH);
				Level11Streets.placeCar(sink, b.x0() - 6, GROUND + 1, b.z0() + 14, Mat.CAR_VAN, L11.NORTH);
				Level11Streets.placeCar(sink, b.x0() - 6, GROUND + 1, b.z0() + 20, Mat.CAR_SEDAN, L11.NORTH);
				Level11Streets.placeCar(sink, b.x0() - 6, GROUND + 1, b.z0() + 28, Mat.CAR_VAN, L11.NORTH);
			}
			case "W13" -> paintW13(box, sink);
			case "W19" -> {
				// Eternal Repository: an underground room 12 wide, 40 long, 10 high (y = GROUND - 14 .. -4)
				int hy0 = GROUND - 14, hy1 = GROUND - 4;
				int rx0 = x0 + 20, rx1 = rx0 + 12, rz0 = z0 + 8, rz1 = z0 + 48;
				for (int y = hy0; y <= hy1; y++) {
					for (int z = rz0; z <= rz1; z++) {
						for (int x = rx0; x <= rx1; x++) {
							boolean wall = x == rx0 || x == rx1 || z == rz0 || z == rz1;
							if (y == hy0) sink.set(x, y, z, L11.tinted(Mat.CARPET, 10));
							else if (y == hy1) sink.set(x, y, z, of(Math.floorMod(x - rx0, 3) == 2 && Math.floorMod(z - rz0, 3) == 0 ? Mat.LIGHT_PANEL : Mat.CEILING_TILE));
							else if (wall) sink.set(x, y, z, of(x == rx1 && Math.floorMod(z - rz0, 4) == 0 ? Mat.COLUMN : Mat.DRYWALL));
							else sink.clear(x, y, z);
						}
					}
				}
				// piers standing proud of the right wall
				for (int z = rz0 + 2; z < rz1; z += 4) for (int y = hy0 + 1; y < hy1; y++) sink.set(rx1 - 1, y, z, of(Mat.COLUMN));
				// the gallery across the far end, and its stair down the right side
				for (int z = rz0 + 1; z <= rz0 + 6; z++) {
					for (int x = rx0 + 1; x < rx1; x++) {
						sink.set(x, hy0 + 5, z, of(Mat.SLAB_CONCRETE));
						if (z == rz0 + 6) sink.set(x, hy0 + 6, z, of(Mat.RAILING, L11.SOUTH));
					}
				}
				for (int k = 0; k < 5; k++) {
					sink.set(rx1 - 2, hy0 + 5 - k, rz0 + 7 + k, of(Mat.SLAB_CONCRETE));
					sink.set(rx1 - 3, hy0 + 5 - k, rz0 + 7 + k, of(Mat.SLAB_CONCRETE));
				}
				// one long run of desks down the left wall, monitors on them, chairs facing them; lamps hung down the middle
				for (int z = rz0 + 8; z <= rz1 - 3; z++) {
					Level11Props.place(sink, rx0 + 2, hy0 + 1, z, z % 2 == 0 ? "desk_dark_pc" : "desk_dark", L11.EAST);
					if (z % 2 == 0) Level11Props.place(sink, rx0 + 3, hy0 + 1, z, "office_chair", L11.WEST);
				}
				// the room is 9 high: lamps hung 5 up left the floor at block light 7-8 (near black), so they hang 4 up, two lines
				for (int z = rz0 + 9; z <= rz1 - 3; z += 3) {
					for (int lx : new int[] {rx0 + 4, rx0 + 9}) {
						for (int y = hy0 + 6; y < hy1; y++) sink.set(lx, y, z, of(Mat.RAILING, L11.NORTH));
						sink.set(lx, hy0 + 5, z, of(Mat.LIGHT_PANEL));
					}
				}
			}
			case "W20" -> {
				// New New Amsterdam: a cobbled lane between the two rows, tram wires on poles over it, a big sign on the near gable
				for (int z = z0; z <= z1; z++) {
					// the open square in front of the gables is cobbled wall to wall, then the lane
					for (int x = z < z0 + 12 ? x0 : x0 + 19; x <= (z < z0 + 12 ? x1 : x0 + 31); x++) sink.set(x, GROUND, z, of(Mat.COBBLE));
					// the tram poles (block wires came out as thick fences, so there are none)
					if (Math.floorMod(z - z0, 12) == 6) {
						for (int y = GROUND + 1; y <= GROUND + 8; y++) sink.set(x0 + 20, y, z, of(Mat.STREET_LAMP_POLE));
						sink.set(x0 + 20, GROUND + 9, z, of(Mat.STREET_LAMP_HEAD));
					}
				}
				// pitched roofs, ridges along the lane, gable ends north and south, a chimney stack on each
				for (Building h : cell.buildings()) {
					int wall = of(Level11Floors.wallMat(h, Level11Floors.skin(h)));
					for (int k = 0; h.x0() + k <= h.x1() - k; k++) {
						int y = h.roofY() + 1 + k;
						for (int z = h.z0(); z <= h.z1(); z++) {
							sink.set(h.x0() + k, y, z, of(Mat.ROOF_TAR));
							sink.set(h.x1() - k, y, z, of(Mat.ROOF_TAR));
						}
						for (int x = h.x0() + k + 1; x < h.x1() - k; x++) {
							sink.set(x, y, h.z0(), wall);
							sink.set(x, y, h.z1(), wall);
						}
					}
					int ridge = h.roofY() + (h.x1() - h.x0()) / 2 + 3;
					for (int cz : new int[] {h.z0() + 2, h.z1() - 3}) {
						for (int y = h.roofY() + 1; y <= ridge; y++) {
							sink.set(h.x0() + 3, y, cz, of(Mat.BRICK_RED));
							sink.set(h.x0() + 3, y, cz + 1, of(Mat.BRICK_RED));
						}
					}
				}
				// the big painted sign on the near left gable (the east row's north end)
				Building g = cell.buildings().get(0);
				for (int x = g.x0() + 3; x <= g.x1() - 3; x++) {
					for (int y = GROUND + 3; y <= g.roofY() + 3; y++) sink.set(x, y, g.z0() - 1, of(Mat.BILLBOARD_ALT, L11.NORTH));
				}
			}
			case "F02" -> {
				// a wide crossing in front, a paved forecourt, a low wall and a thick belt of trees, the estate's lawns behind
				int[] cam = f02Camera(box);
				int cx = cam[0], cz = cam[1];
				int ax0 = Math.max(x0, sink.minX() - 6), ax1 = Math.min(x1, sink.maxX() + 6);
				int az0 = Math.max(z0, sink.minZ() - 6), az1 = Math.min(z1, sink.maxZ() + 6);
				for (int z = az0; z <= az1; z++) {
					int f = cz - z;
					for (int x = ax0; x <= ax1; x++) {
						int l = x - cx;
						boolean road = f <= 32 || (l >= -48 && l <= -11 && f <= 69);
						// a new estate's pale concrete road, not old black asphalt
						Mat m = road ? Mat.CONCRETE : f <= 68 ? Mat.SIDEWALK : Mat.GRASS;
						int code = of(m);
						if (road && f == 15 && Math.floorMod(x, 8) < 4) code = of(Mat.LANE_WHITE, L11.EAST);
						if (f >= 3 && f <= 9 && l >= 2 && l <= 30 && Math.floorMod(l, 3) < 2) code = of(Mat.CROSSWALK, L11.NORTH);
						sink.set(x, GROUND, z, code);
						if (f >= 69 && f <= 70 && !(l >= -48 && l <= -11)) sink.set(x, GROUND + 1, z, of(Mat.STONE_GREY));
					}
				}
				// the tree belt (dense, tall) and the estate's trees (rows)
				for (int z = az0; z <= az1; z++) {
					for (int x = ax0; x <= ax1; x++) {
						int f = cz - z, l = x - cx;
						if (f < 72 || (l >= -48 && l <= -11 && f <= 69)) continue;
						double r = PlanNoise.unit(seed, x, z, 1201);
						boolean belt = f <= 84 && Math.floorMod(x, 4) == 0 && Math.floorMod(z, 4) == 0;
						boolean rows = f > 104 && Math.floorMod(x, 9) == 0 && Math.floorMod(z, 11) == 0;
						if ((belt || rows) && r < 0.85 && Level11Layout.cellAt(seed, x, z).buildingAt(x, z) == null) {
							if (belt) bigTree(sink, x, z, 3 + (int) (r * 2), 2);
							else bigTree(sink, x, z, 5 + (int) (r * 4), 3);
						}
					}
				}
			}
			case "F01", "F05" -> {
				// lawns and trees round the houses; F05: green glass stair strips, red hoist cages and cranes on the towers
				int cz = z1 - 11;
				int ax0 = Math.max(x0, sink.minX() - 6), ax1 = Math.min(x1, sink.maxX() + 6);
				int az0 = Math.max(z0, sink.minZ() - 6), az1 = Math.min(z1, sink.maxZ() + 6);
				for (int z = az0; z <= az1; z++) {
					for (int x = ax0; x <= ax1; x++) {
						sink.set(x, GROUND, z, of(Mat.GRASS));
						int f = cz - z;
						if (f >= 205 && f <= 245 && Math.floorMod(x, 6) == 0 && Math.floorMod(z, 7) == 0
								&& Level11Layout.cellAt(seed, x, z).buildingAt(x, z) == null && PlanNoise.unit(seed, x, z, 1214) < 0.8) {
							bigTree(sink, x, z, 5 + PlanNoise.below(seed, x, z, 1215, 4), 3);
						}
					}
				}
				if (s.id().equals("F05")) {
					for (Building b : buildingsFor(s, seed, x0, z0, x1, z1)) {
						if (b.arch() != Arch.RESI_SLIM || !sink.touches(b.x0() - 8, b.z0() - 8, b.x1() + 26, b.z1() + 3)) continue;
						int glassX = b.x0() + 6, hoistX = b.x0() + 20;
						boolean hoist = PlanNoise.unit(seed, (int) b.id(), 1, 1216) < 0.4;
						for (int y = GROUND + 8; y < b.roofY(); y++) {
							if (Math.floorMod((int) b.id(), 2) == 0) sink.set(glassX, y, b.z1(), of(Mat.CURTAIN_GREEN));
							if (hoist) {
								sink.set(hoistX, y, b.z1() + 1, of(Mat.SCAFFOLD));
								sink.set(hoistX + 1, y, b.z1() + 1, of(Mat.SCAFFOLD));
								if (Math.floorMod(y, 9) < 3) sink.set(hoistX, y, b.z1() + 2, L11.tinted(Mat.PANEL_COLOUR, 4));
							}
						}
						if (PlanNoise.unit(seed, (int) b.id(), 2, 1217) < 0.3) {
							// a tower crane: a mast from the roof and a jib along the row
							int mx = b.x0() + 4, mz = b.z0() + 4, top = b.roofY() + 18;
							for (int y = b.roofY() + 1; y <= top && y <= Level11Layout.MAX_Y; y++) sink.set(mx, y, mz, of(Mat.SCAFFOLD));
							if (top <= Level11Layout.MAX_Y) for (int d = -6; d <= 24; d++) sink.set(mx + d, top, mz, of(Mat.SCAFFOLD));
						}
					}
				}
			}
			case "F03" -> {
				// worn lawns, a drive along each block's front, bare and turning trees in between
				int cz = z1 - 5;
				int ax0 = Math.max(x0, sink.minX() - 4), ax1 = Math.min(x1, sink.maxX() + 4);
				int az0 = Math.max(z0, sink.minZ() - 4), az1 = Math.min(z1, sink.maxZ() + 4);
				List<Building> blocks = buildingsFor(s, seed, x0, z0, x1, z1);
				for (int z = az0; z <= az1; z++) {
					for (int x = ax0; x <= ax1; x++) {
						boolean drive = false;
						for (Building b : blocks) drive |= x >= b.x0() - 2 && x <= b.x1() + 2 && z > b.z1() && z <= b.z1() + 3;
						sink.set(x, GROUND, z, of(drive ? Mat.ASPHALT_CRACKED : PlanNoise.unit(seed, x, z, 1221) < 0.5 ? Mat.DEAD_GRASS : Mat.GRASS));
						if (!drive && Math.floorMod(x, 7) == 3 && Math.floorMod(z, 6) == 2 && cz - z > 12 && PlanNoise.unit(seed, x, z, 1222) < 0.7
								&& Level11Layout.cellAt(seed, x, z).buildingAt(x, z) == null) {
							boolean clear = true;
							for (Building b : blocks) clear &= x < b.x0() - 3 || x > b.x1() + 3 || z < b.z0() - 3 || z > b.z1() + 4;
							if (clear) bigTree(sink, x, z, 5 + PlanNoise.below(seed, x, z, 1223, 3), 2,
									PlanNoise.unit(seed, x, z, 1224) < 0.6 ? Mat.DEAD_LEAVES : Mat.LEAVES);
						}
					}
				}
			}
			case "F04" -> {
				// Raw concrete grid floor with paper debris at floor 2 (F04)
				int y = GROUND + 2 * FLOOR_H + 1;
				Building b = cell.buildings().getFirst();
				// the far end and the south side open to the sky between piers: the daylight the photo looks towards
				for (int dy = 0; dy < 3; dy++) {
					for (int z = b.z0() + 1; z < b.z1(); z++) if (Math.floorMod(z - b.z0(), 6) != 0) sink.clear(b.x1(), y + dy, z);
					for (int x = b.x0() + 1; x < b.x1(); x++) if (Math.floorMod(x - b.x0(), 6) != 0) sink.clear(x, y + dy, b.z1());
				}
				// south of the stair core the floor is one open plate: only the 6-grid columns, nothing hung or stacked
				int[] core = Level11Floors.coreBox(b);
				for (int z = b.z0() + core[3] + 1; z < b.z1(); z++) {
					for (int x = b.x0() + 1; x < b.x1(); x++) {
						boolean column = Math.floorMod(x - b.x0(), 6) == 0 && Math.floorMod(z - b.z0(), 6) == 0;
						for (int dy = 0; dy < 3; dy++) {
							if (column) sink.set(x, y + dy, z, of(Mat.COLUMN));
							else sink.clear(x, y + dy, z);
						}
						// the bare slab overhead, not the next floor's boards
						sink.set(x, y + 3, z, of(Mat.CONCRETE_RAW));
						// bare tubes over the whole plate: the photo reads as daylit throughout
						if (!column && Math.floorMod(x - b.x0(), 6) == 3 && Math.floorMod(z - b.z0(), 6) == 3) {
							sink.set(x, y + 2, z, of(Mat.LIGHT_PANEL));
						}
					}
				}
				for (int z = b.z0() + 3; z <= b.z1() - 3; z += 4) {
					for (int x = b.x0() + 5; x <= b.x1() - 5; x += 5) {
						if ((x + z) % 2 == 0) Level11Props.place(sink, x, y, z, "debris_paper", L11.NORTH);
					}
				}
			}
			case "F07" -> {
				// bare brick infill bands above and below each row of openings: red brick, raw brick, render, by block
				// the photo: grey block most of all, then red brick, a few painted ochre or cream
				int[] skins = {of(Mat.CONCRETE_RAW), of(Mat.CONCRETE_RAW), of(Mat.CONCRETE_RAW), of(Mat.BRICK_RED), of(Mat.BRICK_RAW),
						L11.tinted(Mat.PANEL_COLOUR, 8), of(Mat.STUCCO)};
				int kb = 0;
				List<Building> towers = buildingsFor(s, seed, x0, z0, x1, z1);
				for (Building b : towers) {
					if (!sink.touches(b.x0(), b.z0(), b.x1(), b.z1())) {
						kb++;
						continue;
					}
					int base = PlanNoise.below(seed, (int) b.id(), kb++, 1236, skins.length);
					for (int fl = 1; fl < b.floors(); fl++) {
						// ragged like the photo: the infill changes every few floors (built in stages), now and then a band is
						// left out, and dirt and patches break each band up
						int skin = PlanNoise.below(seed, (int) b.id(), fl / 3, 1237, 3) == 0 ? skins[PlanNoise.below(seed, (int) b.id(), fl / 3, 1238, skins.length)]
								: skins[base];
						for (int dy : new int[] {1, 3}) {
							if (PlanNoise.below(seed, (int) b.id() + fl, dy, 1239, 6) == 0) continue;
							int y = b.floorY(fl) + dy;
							for (int x = b.x0(); x <= b.x1(); x++) {
								sink.set(x, y, b.z0(), grime(seed, x, y, b.z0(), skin));
								sink.set(x, y, b.z1(), grime(seed, x, y, b.z1(), skin));
							}
							for (int z = b.z0(); z <= b.z1(); z++) {
								sink.set(b.x0(), y, z, grime(seed, b.x0(), y, z, skin));
								sink.set(b.x1(), y, z, grime(seed, b.x1(), y, z, skin));
							}
						}
					}
				}
				// what sits on the roofs: a water tank, an AC box or two, sacks and planks left from building
				String[] junk = {"cement_bags", "plank_stack", "barrel", "rebar_bundle", "pallet", "crate"};
				int k = 0;
				for (Building b : towers) {
					if (!sink.touches(b.x0(), b.z0(), b.x1(), b.z1())) continue;
					int y = b.roofY() + 1;
					for (int dx = 0; dx <= 1; dx++) {
						for (int dz = 0; dz <= 1; dz++) for (int dy = 0; dy <= 1; dy++) sink.set(b.x0() + 3 + dx, y + dy, b.z0() + 3 + dz, of(Mat.WATER_TANK));
					}
					sink.set(b.x1() - 3, y, b.z0() + 4, of(Mat.AC_UNIT, L11.SOUTH));
					Level11Props.place(sink, b.x0() + 7, y, b.z1() - 4, junk[k % junk.length], L11.NORTH);
					Level11Props.place(sink, b.x1() - 5, y, b.z1() - 3, junk[(k + 3) % junk.length], L11.WEST);
					k++;
				}
			}
			case "F06" -> {
				// the road, a kerb, a concrete retaining wall near by, raw sand up to the towers
				int[] cam = f06Camera(box);
				int ax0 = Math.max(x0, sink.minX() - 1), ax1 = Math.min(x1, sink.maxX() + 1);
				int az0 = Math.max(z0, sink.minZ() - 1), az1 = Math.min(z1, sink.maxZ() + 1);
				for (int z = az0; z <= az1; z++) {
					for (int x = ax0; x <= ax1; x++) {
						int f = cam[1] - z, l = x - cam[0];
						int u = (int) (l * -0.5 + f * 0.866), v = (int) (l * 0.866 + f * 0.5);
						if (v < 7) {
							sink.set(x, GROUND, z, of(v > -14 ? Mat.ASPHALT : Mat.SOIL));
							continue;
						}
						if (v < 9) {
							sink.set(x, GROUND, z, of(Mat.CURB));
							continue;
						}
						if (Level11Layout.cellAt(seed, x, z).buildingAt(x, z) != null) continue;
						int h = f06Bank(u, v);
						boolean wall = v >= 22 && v < 24 && u > 10 && u < 70;
						for (int y = 0; y <= Math.max(h, wall ? 3 : 0); y++) {
							sink.set(x, GROUND + y, z, of(wall ? Mat.CONCRETE : h == 0 ? Mat.SOIL : y > h - 3 ? Mat.SAND : Mat.SOIL));
						}
					}
				}
			}
			default -> {
			}
		}
	}

	// --- W07 era swapping (B24) -------------------------------------------------------------------------------------

	/** Applies era 0 (1921 stone), 1 (1966 pink/terracotta stucco), or 2 (2011 grey concrete + glass) to W07 in-world. */
	public static void applyEra(ServerLevel level, long seed, int era) {
		Scene s = standard("W07");
		if (s == null) return;
		int[] box = box(s);
		Building b = buildingsFor(s, seed, box[0], box[1], box[2], box[3]).getFirst();
		int e = Math.floorMod(era, 3);
		W07_ERA.put(level.dimension().identifier().toString(), e);
		BlockState wall = switch (e) {
			case 0 -> Level11Blocks.block(Mat.STONE_GREY).defaultBlockState();
			case 1 -> Level11Blocks.block(Mat.DRYWALL).defaultBlockState().setValue(Level11TintedBlock.TINT, 4);
			default -> Level11Blocks.block(Mat.CONCRETE).defaultBlockState();
		};
		BlockState win = switch (e) {
			case 0 -> Level11Blocks.block(Mat.WINDOW_OLD).defaultBlockState();
			case 1 -> Level11Blocks.block(Mat.WINDOW).defaultBlockState();
			default -> Level11Blocks.block(Mat.CURTAIN_GREY).defaultBlockState();
		};
		java.util.Set<Block> eraBlocks = new java.util.HashSet<>();
		for (Mat m : new Mat[] {Mat.STONE_GREY, Mat.DRYWALL, Mat.CONCRETE, Mat.WINDOW_OLD, Mat.WINDOW, Mat.CURTAIN_GREY}) eraBlocks.add(Level11Blocks.block(m));
		for (int fl = 1; fl < b.floors(); fl++) {
			int fy = b.floorY(fl);
			for (int z = b.z0(); z <= b.z1(); z++) {
				for (int x = b.x0(); x <= b.x1(); x++) {
					if (x != b.x0() && x != b.x1() && z != b.z0() && z != b.z1()) continue;
					boolean isWin = Math.floorMod(x + z, 3) != 0;
					for (int dy = 1; dy <= 3; dy++) {
						BlockPos at = new BlockPos(x, fy + dy, z);
						if (!level.isLoaded(at)) continue;
						// only the facade's own wall and window blocks: a hole someone broke or a block someone placed stays
						Block now = level.getBlockState(at).getBlock();
						if (!eraBlocks.contains(now) && !planned(seed, at, now)) continue;
						level.setBlock(at, (dy >= 2 && isWin) ? win : wall, Block.UPDATE_CLIENTS);
					}
				}
			}
		}
	}

	/** Whether {@code now} is what the plan put at {@code at} (a facade block never touched since). */
	private static boolean planned(long seed, BlockPos at, Block now) {
		int code = Level11Plan.column(seed, at.getX(), at.getZ()).at(at.getY());
		return code != L11.AIR && Level11Blocks.state(code).getBlock() == now;
	}

	public static int currentEra(ServerLevel level) {
		return W07_ERA.getOrDefault(level.dimension().identifier().toString(), 0);
	}
}
