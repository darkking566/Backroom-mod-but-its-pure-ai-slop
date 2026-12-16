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
				int[] w = Level11Bases.walkway(seed);
				return new double[] {w[0] + 0.5, w[3] + 1.6, w[2] - 3.5};
			}
			if (id.equals("W08")) {
				int[] b = Level11Exits.streetBox();
				return new double[] {Level11Exits.STREET_LINE * P + 0.5, GROUND + 2.5, b[1] - 10.5};
			}
			if (id.equals("W09")) {
				int[] b = Level11Exits.streetBox();
				return new double[] {Level11Exits.STREET_LINE * P - 1.5, GROUND + 2.0, b[1] - 4.5};
			}
			if (id.equals("W10")) {
				// up close to the one painting, so it fills the frame like the reference
				Cell c = Level11Layout.cell(seed, i, j);
				Building b = c.buildings().getFirst();
				int midX = (b.x0() + b.x1()) / 2;
				int gz1 = b.z1() - 2;
				return new double[] {midX + 0.5, GROUND + 1.0, gz1 - 1.6};
			}
			if (id.equals("W15")) {
				// across the street from Thebes's wall, facing the barricade
				Level11Bases.Frame f = Level11Bases.frame(seed, Level11Bases.Base.UEC);
				int u = f.w() / 2 + 12;
				return new double[] {f.x(u, -10) + 0.5, GROUND + 2.2, f.z(u, -10) + 0.5};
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
		for (int[] sp : SPANS) {
			if (xLine ? line > sp[0] && line <= sp[2] && alongCell >= sp[1] && alongCell <= sp[3]
					: line > sp[1] && line <= sp[3] && alongCell >= sp[0] && alongCell <= sp[2]) return true;
		}
		return false;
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
		add("W01", 0, 1, 0.5, 2.2, 40.0, 180, -10, 6000, 70, true, 1);
		add("W02", 2, -5, 11.5, 6.8, 32.0, -70, -8, 6000, 70, true, 1);
		add("W03", 10, 4, 32.0, 2.2, 50.0, 180, -2, 6000, 70, true, 1);
		add("W04", 7, -2, 0.5, 3.0, 8.0, 0, 2, 6000, 70, true, 1);
		add("W05", -3, -4, 15.5, 4 * FLOOR_H + 1.8, 15.5, 135, 4, 6000, 75, true, 1);
		add("W06", -5, 2, 32.0, 2.5, 52.0, 180, -8, 6000, 70, true, 1);
		add("W08", 4, 1, 0.5, 2.5, 10.0, 0, 10, 6000, 70, false, 1);
		add("W09", 4, 1, -1.5, 2.0, 14.0, -15, 14, 6000, 68, false, 1);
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
		add("W07", -4, -6, 14.0, 2.2, 14.0, -45, -12, 6000, 70, true, 2);
		add("W11", -1, 0, 0, 2.2, 0, -90, -4, 6000, 72, true, 2);
		add("W12", -6, -2, 36.0, 4.2, 57.0, 170, 14, 6000, 70, true, 2);
		add("W13", -9, 3, 8.0, 6.6, 4.0, 180, 6, 6000, 70, false, 2);
		add("W14", 6, -3, 32.0, 2.2, 8.0, 0, -12, 6000, 75, false, 2);
		add("W15", 12, 9, 58.0, 2.2, 32.0, 90, -4, 6000, 70, false, 2);

		// Group 3 (B25): W10, W16..W20
		add("W10", 1, 0, 32.0, 2.0, 40.0, 0, 4, 6000, 40, true, 3);
		add("W16", 3, -7, 6.0, 2.0, 6.0, -45, -42, 6000, 75, true, 3);
		add("W17", -2, -8, 6.0, 2.0, 6.0, -45, -45, 6000, 75, true, 3);
		add("W18", 8, -6, 6.0, 2.2, 48.0, -135, -10, 6000, 70, true, 3);
		add("W19", -7, -7, 22.0, -9.8, 18.0, -12, 4, 6000, 72, true, 3);
		add("W20", -11, -8, 2.5, 2.2, 10.0, 6, -4, 10500, 70, true, 3);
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
			case "W02" -> List.of(
					bld(seed, i, j, 0, Arch.DECO, ring, x0 + 16, z0 + 4, x1 - 3, z0 + 28, 24, L11.WEST, 2, 0),
					bld(seed, i, j, 1, Arch.SHOPS, ring, x0 + 16, z0 + 31, x1 - 3, z1 - 3, 2, L11.WEST, 1, 4));
			case "W03" -> List.of(
					bld(seed, i, j, 0, Arch.STRIP_MALL, ring, x0 + 2, z0 + 3, x1 - 2, z0 + 16, 1, L11.SOUTH, 4, 2));
			case "W04" -> List.of(
					bld(seed, i, j, 0, Arch.OFFICE, ring, x0 + 2, z0 + 2, x1 - 4, z0 + d / 2 - 2, 24, L11.WEST, 0, 2),
					bld(seed, i, j, 1, Arch.OFFICE, ring, x0 + 2, z0 + d / 2 + 2, x1 - 4, z1 - 2, 28, L11.WEST, 1, 3));
			case "W05" -> List.of(
					bld(seed, i, j, 0, Arch.UNFINISHED, ring, x0 + 3, z0 + 3, x1 - 3, z1 - 3, 12, L11.SOUTH, 2, 1));
			case "W06" -> List.of(
					bld(seed, i, j, 0, Arch.APARTMENT, ring, x0 + 4, z0 + 8, x1 - 4, z0 + 24, 6, L11.SOUTH, 6, 4));
			// a 4-storey corner block seen from across the crossing, like the three photos
			case "W07" -> List.of(
					bld(seed, i, j, 0, Arch.DECO, ring, x0 + 20, z0 + 20, x1 - 4, z1 - 4, 4, L11.WEST, 2, 0));
			// W11: a long narrow street between two rows of old blocks, the market down its middle
			case "W11" -> {
				int[] floors = {12, 10, 14, 11, 13, 10};
				int bw = (w - 6) / 3;
				List<Building> list = new ArrayList<>();
				for (int k = 0; k < 6; k++) {
					int bx = x0 + 2 + (k % 3) * (bw + 1);
					boolean north = k < 3;
					list.add(bld(seed, i, j, k, Arch.MIXED, ring, bx, north ? z0 + 2 : z0 + 35, bx + bw - 1, north ? z0 + 21 : z1 - 2, floors[k],
							north ? L11.SOUTH : L11.NORTH, k * 2 % 7, (k * 3) % 5));
				}
				yield list;
			}
			case "W10" -> List.of(
					bld(seed, i, j, 0, Arch.OFFICE_LOW, ring, x0 + 4, z0 + 6, x1 - 4, z1 - 6, 3, L11.SOUTH, 6, 0));
			case "W12" -> List.of(
					bld(seed, i, j, 0, Arch.APARTMENT, ring, x0 + 2, z0 + 2, x1 - 2, z0 + 14, 5, L11.SOUTH, 1, 4),
					bld(seed, i, j, 1, Arch.APARTMENT, ring, x0 + 2, z0 + 16, x0 + 14, z1 - 4, 5, L11.EAST, 1, 4));
			case "W16" -> List.of(
					bld(seed, i, j, 0, Arch.DECO, ring, x0 + 4, z0 + 4, x1 - 4, z1 - 4, 34, L11.NORTH, 2, 0));
			case "W17" -> List.of(
					bld(seed, i, j, 0, Arch.SPIRE, ring, x0 + 5, z0 + 5, x1 - 5, z1 - 5, 44, L11.NORTH, 0, 2));
			case "W18" -> List.of(
					bld(seed, i, j, 0, Arch.OFFICE_LOW, ring, x0 + 6, z0 + 6, x1 - 6, z1 - 12, 4, L11.SOUTH, 1, 4));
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
				// tops with their crowns ~110 up: the whole band fits the strip
				int fl = row == 0 ? 17 + PlanNoise.below(seed, i * 31 + k, j, 1211, 9) : 22 + PlanNoise.below(seed, i * 31 + k, j, 1212, 5);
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
				// Elevated rail track platform along west edge of cell + surface parking behind
				for (int x = x0; x <= x0 + 14; x++) {
					for (int z = z0; z <= z1; z++) {
						sink.set(x, GROUND, z, of(Mat.ASPHALT));
						if (x >= x0 + 1 && x <= x0 + 5) {
							sink.set(x, GROUND + 5, z, of(x == x0 + 3 ? Mat.RAIL_TRACK : Mat.SLAB_CONCRETE, L11.NORTH));
							if (x == x0 + 5) sink.set(x, GROUND + 6, z, of(Mat.RAILING, L11.EAST));
							if (z % 10 == 0 && x == x0 + 3) {
								for (int y = GROUND + 1; y <= GROUND + 4; y++) sink.set(x, y, z, of(Mat.COLUMN));
							}
						}
					}
				}
			}
			case "W03" -> {
				for (int x = x0; x <= x1; x++) {
					for (int z = z0 + 17; z <= z1; z++) {
						boolean line = Math.floorMod(x - x0, 4) == 0 && z > z0 + 22 && z < z0 + 30;
						sink.set(x, GROUND, z, of(line ? Mat.LANE_WHITE : Mat.ASPHALT));
					}
				}
				for (int z = z0 + 18; z <= z1 - 2; z += 14) {
					for (int y = 1; y <= 5; y++) sink.set(x0 + 4, GROUND + y, z, of(Mat.TRAFFIC_POLE));
				}
			}
			case "W05" -> {
				// Bare columns and A-frame ladder on floor 4 (W05 unfinished office)
				int y = GROUND + 4 * FLOOR_H + 1;
				Level11Props.place(sink, x0 + 11, y, z0 + 11, "ladder_step", L11.NORTH);
				Level11Props.place(sink, x0 + 10, y, z0 + 14, "cement_bags", L11.EAST);
				Level11Props.place(sink, x0 + 13, y, z0 + 10, "paint_buckets", L11.NORTH);
				for (int gx = x0 + 6; gx <= x1 - 6; gx += 6) {
					for (int gz = z0 + 6; gz <= z1 - 6; gz += 6) {
						sink.set(gx, y + 2, gz, of(Mat.LIGHT_PANEL));
					}
				}
			}
			case "W06" -> {
				// Colored window accents on 6-storey grey apartment + parked cars + roadworks
				Building b = cell.buildings().getFirst();
				for (int fl = 1; fl < b.floors(); fl++) {
					int fy = b.floorY(fl);
					for (int x = b.x0() + 2; x <= b.x1() - 2; x += 6) {
						sink.set(x, fy + 2, b.z1(), L11.tinted(Mat.PANEL_COLOUR, (fl + x) % 5 + 2));
					}
				}
				Level11Streets.placeCar(sink, x0 + 12, GROUND + 1, z0 + 28, Mat.CAR_SEDAN, L11.EAST);
				Level11Streets.placeCar(sink, x0 + 24, GROUND + 1, z0 + 28, Mat.CAR_TAXI, L11.EAST);
				for (int x = x0 + 30; x <= x0 + 38; x += 2) {
					Level11Props.place(sink, x, GROUND + 1, z0 + 30, "construction_barrier", L11.SOUTH);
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
				// a flea market (W12): rows of stalls, each on two posts under a striped awning, tables in front and goods behind
				String[] wares = {"clothes_rack", "mannequin", "magazine_rack", "basket_stack", "toy_box", "picture_frame", "floor_lamp",
						"moving_boxes", "crate", "crate_small", "bedside_lamp", "upright_piano", "shoe_rack", "fan_standing", "radiator"};
				int n = 0;
				for (int x = x0 + 19; x <= x1 - 5; x += 7) {
					for (int z = z0 + 19; z <= z1 - 8; z += 7, n++) {
						int tint = Math.floorMod(x * 7 + z * 3, 16);
						for (int dx = -2; dx <= 2; dx++) {
							for (int dz = -2; dz <= 1; dz++) sink.set(x + dx, GROUND + 3, z + dz, L11.tinted(Mat.AWNING, tint));
						}
						for (int dx : new int[] {-2, 2}) {
							for (int y = GROUND + 1; y <= GROUND + 2; y++) sink.set(x + dx, y, z + 1, of(Mat.SCAFFOLD));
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
						int tint = Math.floorMod(n * 5 + side * 7, 16);
						for (int dx = -1; dx <= 2; dx++) {
							for (int dz = -1; dz <= 1; dz++) sink.set(x + dx, GROUND + 4, zc + dz, L11.tinted(Mat.AWNING, tint));
						}
						for (int dx : new int[] {-1, 2}) {
							for (int y = GROUND + 1; y <= GROUND + 3; y++) sink.set(x + dx, y, zc - back, of(Mat.SCAFFOLD));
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
				// Stepped setback crown on Art Deco tower
				Building b = cell.buildings().getFirst();
				int top = b.roofY();
				int sx0 = b.x0() + 6, sx1 = b.x1() - 6, sz0 = b.z0() + 6, sz1 = b.z1() - 6;
				for (int fl = 0; fl < 8; fl++) {
					for (int z = sz0; z <= sz1; z++) {
						for (int x = sx0; x <= sx1; x++) {
							boolean edge = x == sx0 || x == sx1 || z == sz0 || z == sz1;
							if (edge) for (int dy = 0; dy < FLOOR_H; dy++) sink.set(x, top + fl * FLOOR_H + dy, z, of(dy == 2 ? Mat.WINDOW : Mat.STONE_BEIGE));
						}
					}
				}
			}
			case "W17" -> {
				// Tapering glass spire crown
				Building b = cell.buildings().getFirst();
				int top = b.roofY();
				for (int step = 0; step < 14; step++) {
					int inset = step / 2 + 2;
					int rx0 = b.x0() + inset, rx1 = b.x1() - inset, rz0 = b.z0() + inset, rz1 = b.z1() - inset;
					if (rx0 >= rx1 || rz0 >= rz1) break;
					for (int z = rz0; z <= rz1; z++) {
						for (int x = rx0; x <= rx1; x++) {
							if (x == rx0 || x == rx1 || z == rz0 || z == rz1) {
								sink.set(x, top + step * 2, z, of(Mat.CURTAIN_BLUE));
								sink.set(x, top + step * 2 + 1, z, of(Mat.CURTAIN_GREY));
							}
						}
					}
				}
			}
			case "W18" -> {
				// I.M.B.H. red brick facade + faded side ad + parked car in front
				Building b = cell.buildings().getFirst();
				for (int z = b.z0() + 2; z <= b.z1() - 2; z++) {
					sink.set(b.x0(), GROUND + 6, z, of(Mat.BILLBOARD_ALT, L11.WEST));
				}
				Level11Streets.placeCar(sink, x0 + 12, GROUND + 1, z1 - 7, Mat.CAR_SEDAN, L11.EAST);
			}
			case "W19" -> {
				// Eternal Repository underground long archive room (y = GROUND - 12 .. -6)
				int hy0 = GROUND - 12, hy1 = GROUND - 6;
				int rx0 = x0 + 8, rx1 = x1 - 8, rz0 = z0 + 10, rz1 = z1 - 8;
				for (int y = hy0; y <= hy1; y++) {
					for (int z = rz0; z <= rz1; z++) {
						for (int x = rx0; x <= rx1; x++) {
							boolean wall = x == rx0 || x == rx1 || z == rz0 || z == rz1;
							if (y == hy0) sink.set(x, y, z, of(Mat.FLOOR_DARK_WOOD));
							else if (y == hy1) sink.set(x, y, z, of((x - rx0) % 3 == 0 && (z - rz0) % 3 == 0 ? Mat.LIGHT_PANEL : Mat.CEILING_TILE));
							else if (wall) sink.set(x, y, z, of(Mat.WALL_WOOD));
							else sink.clear(x, y, z);
						}
					}
				}
				// Mezzanine catwalk around upper edges + railing
				for (int z = rz0 + 1; z <= rz1 - 1; z++) {
					for (int x = rx0 + 1; x <= rx1 - 1; x++) {
						boolean cat = x <= rx0 + 3 || x >= rx1 - 3;
						if (cat) {
							sink.set(x, hy0 + 4, z, of(Mat.SLAB_CONCRETE));
							if (x == rx0 + 3 || x == rx1 - 3) sink.set(x, hy0 + 5, z, of(Mat.RAILING, x == rx0 + 3 ? L11.EAST : L11.WEST));
						}
					}
				}
				// Two long rows of desks with monitors & chairs
				int midX = (rx0 + rx1) / 2;
				for (int z = rz0 + 3; z <= rz1 - 3; z += 2) {
					Level11Props.place(sink, midX - 4, hy0 + 1, z, "desk_dark_pc", L11.EAST);
					Level11Props.place(sink, midX - 5, hy0 + 1, z, "office_chair", L11.EAST);
					Level11Props.place(sink, midX + 4, hy0 + 1, z, "desk_dark_pc", L11.WEST);
					Level11Props.place(sink, midX + 5, hy0 + 1, z, "office_chair", L11.WEST);
				}
			}
			case "W20" -> {
				// New New Amsterdam: a cobbled lane between the two rows, tram wires on poles over it, a big sign on the near gable
				for (int z = z0; z <= z1; z++) {
					for (int x = x0 + 19; x <= x0 + 31; x++) sink.set(x, GROUND, z, of(Mat.COBBLE));
					sink.set(x0 + 23, GROUND + 7, z, of(Mat.RAILING, L11.EAST));
					sink.set(x0 + 27, GROUND + 7, z, of(Mat.RAILING, L11.EAST));
					if (Math.floorMod(z - z0, 12) == 6) {
						for (int y = GROUND + 1; y <= GROUND + 8; y++) sink.set(x0 + 20, y, z, of(Mat.STREET_LAMP_POLE));
						for (int x = x0 + 21; x <= x0 + 28; x++) sink.set(x, GROUND + 8, z, of(Mat.RAILING, L11.NORTH));
						sink.set(x0 + 20, GROUND + 9, z, of(Mat.STREET_LAMP_HEAD));
					}
				}
				Building b = cell.buildings().getFirst();
				for (int x = b.x0() + 3; x <= b.x0() + 9; x++) {
					for (int y = GROUND + 3; y <= GROUND + 7; y++) sink.set(x, y, b.z0(), of(Mat.BILLBOARD_ALT, L11.NORTH));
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
						// the far half lit: bare tubes, as at the end of the photo's floor
						if (!column && x > (b.x0() + b.x1()) / 2 && Math.floorMod(x - b.x0(), 6) == 3 && Math.floorMod(z - b.z0(), 6) == 3) {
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
				Mat[] skins = {Mat.BRICK_RED, Mat.BRICK_RAW, Mat.STUCCO};
				int kb = 0;
				List<Building> towers = buildingsFor(s, seed, x0, z0, x1, z1);
				for (Building b : towers) {
					if (!sink.touches(b.x0(), b.z0(), b.x1(), b.z1())) {
						kb++;
						continue;
					}
					int skin = of(skins[PlanNoise.below(seed, (int) b.id(), kb++, 1236, skins.length)]);
					for (int fl = 1; fl < b.floors(); fl++) {
						for (int dy : new int[] {1, 3}) {
							int y = b.floorY(fl) + dy;
							for (int x = b.x0(); x <= b.x1(); x++) {
								sink.set(x, y, b.z0(), skin);
								sink.set(x, y, b.z1(), skin);
							}
							for (int z = b.z0(); z <= b.z1(); z++) {
								sink.set(b.x0(), y, z, skin);
								sink.set(b.x1(), y, z, skin);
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
		Cell cell = Level11Layout.cell(seed, s.i(), s.j());
		if (cell.buildings().isEmpty()) return;
		Building b = cell.buildings().getFirst();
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
