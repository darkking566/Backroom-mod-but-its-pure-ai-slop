package dev.noclip.backrooms.level11;

/**
 * The whole of Level 11 in one place, without Minecraft: the ground and streets ({@link Level11Streets}), every
 * building over them ({@link Level11Buildings}), then the fixed sites, written into any {@link L11.Sink}. The chunk
 * generator, the spawn search and the tests all go through {@link #fill}.
 */
public final class Level11Plan {
	/** Columns this far outside the box are walked too, for what overhangs (tree crowns, 2x3 parked cars). */
	static final int MARGIN = 3;

	private Level11Plan() {
	}

	/** Everything in the box, in order. */
	public static void fill(long seed, L11.Sink sink) {
		for (int x = sink.minX() - MARGIN; x <= sink.maxX() + MARGIN; x++) {
			for (int z = sink.minZ() - MARGIN; z <= sink.maxZ() + MARGIN; z++) Level11Streets.column(seed, x, z, sink);
		}
		Level11Buildings.draw(seed, sink);
		int i0 = Level11Layout.cellOf(sink.minX()), i1 = Level11Layout.cellOf(sink.maxX());
		int j0 = Level11Layout.cellOf(sink.minZ()), j1 = Level11Layout.cellOf(sink.maxZ());
		for (int i = i0; i <= i1; i++) {
			for (int j = j0; j <= j1; j++) {
				Level11Layout.Cell cell = Level11Layout.cell(seed, i, j);
				if (cell.site() != null) cell.site().paint(seed, cell, sink);
			}
		}
		Level11Exits.paintStreet(seed, sink);
	}

	/** One column of codes (spawn search, base heights, tests). */
	public static final class ColumnSink implements L11.Sink {
		final int x, z;
		final int[] codes = new int[Level11Layout.HEIGHT];

		ColumnSink(int x, int z) {
			this.x = x;
			this.z = z;
		}

		@Override
		public void set(int x, int y, int z, int code) {
			if (code == L11.AIR || x != this.x || z != this.z || y < Level11Layout.MIN_Y || y > Level11Layout.MAX_Y) return;
			codes[y - Level11Layout.MIN_Y] = code;
		}

		@Override
		public void clear(int x, int y, int z) {
			if (x != this.x || z != this.z || y < Level11Layout.MIN_Y || y > Level11Layout.MAX_Y) return;
			codes[y - Level11Layout.MIN_Y] = L11.AIR;
		}

		@Override
		public int minX() {
			return x;
		}

		@Override
		public int minZ() {
			return z;
		}

		@Override
		public int maxX() {
			return x;
		}

		@Override
		public int maxZ() {
			return z;
		}

		public int at(int y) {
			return y < Level11Layout.MIN_Y || y > Level11Layout.MAX_Y ? L11.AIR : codes[y - Level11Layout.MIN_Y];
		}
	}

	public static ColumnSink column(long seed, int x, int z) {
		ColumnSink c = new ColumnSink(x, z);
		fill(seed, c);
		return c;
	}
}
