package dev.noclip.backrooms.level11;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Level 11's furniture and fittings (附件〈高樓內裝〉第四節): the catalogue {@code tools/make_level11_props.py} writes to
 * {@code data/noclip_backrooms/level11/props.json}, one entry per prop, read once. Each prop is one block (drawn facing
 * north, turned by facing): its boxes in pixels make both its model and its shape. Pure (no registry), so the plan and
 * its tests use the same list the blocks are registered from.
 */
public final class Level11Props {
	static final String PATH = "/data/noclip_backrooms/level11/props.json";
	private static @Nullable List<Prop> all;
	private static @Nullable Map<String, Prop> byName;

	private Level11Props() {
	}

	/**
	 * One prop. {@code boxes}: {x0,y0,z0,x1,y1,z1} in pixels, north-facing. {@code surface}: something can stand on it
	 * (a lamp on a desk); {@code top}: how high that is in pixels. {@code light}: block light it gives. {@code tint}:
	 * coloured by the tint bits. {@code keep}: players carry it off whole. {@code solid}: blocks movement.
	 */
	public record Prop(int index, String name, String cat, List<double[]> boxes, boolean tint, int light, boolean surface, int top,
			boolean keep, boolean solid, boolean tall) {
		public String id() {
			return "l11_" + name;
		}

		public int code(int facing, int tint) {
			return L11.prop(index, facing, tint);
		}

		public int code(int facing) {
			return L11.prop(index, facing, 0);
		}

		/** The piece above a tall prop. */
		public Prop topPiece() {
			return get(name + "_top");
		}
	}

	public static synchronized List<Prop> all() {
		if (all == null) load();
		return all;
	}

	public static Prop get(String name) {
		if (byName == null) load();
		Prop p = byName.get(name);
		if (p == null) throw new IllegalArgumentException("No Level 11 prop " + name);
		return p;
	}

	public static @Nullable Prop find(String name) {
		if (byName == null) load();
		return byName.get(name);
	}

	public static Prop of(int code) {
		return all().get(L11.kind(code) - L11.PROP_BASE);
	}

	public static Set<String> names() {
		if (byName == null) load();
		return byName.keySet();
	}

	private static synchronized void load() {
		if (all != null) return;
		try (InputStream in = Level11Props.class.getResourceAsStream(PATH)) {
			if (in == null) throw new IllegalStateException("Missing " + PATH + " (run tools/make_level11_props.py)");
			JsonArray array = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray();
			List<Prop> list = new ArrayList<>();
			Map<String, Prop> map = new HashMap<>();
			for (JsonElement e : array) {
				JsonObject o = e.getAsJsonObject();
				List<double[]> boxes = new ArrayList<>();
				for (JsonElement b : o.getAsJsonArray("boxes")) {
					JsonArray a = b.getAsJsonArray();
					double[] box = new double[6];
					for (int k = 0; k < 6; k++) box[k] = a.get(k).getAsDouble();
					boxes.add(box);
				}
				int top = 0;
				for (double[] b : boxes) top = Math.max(top, (int) Math.ceil(b[4]));
				Prop p = new Prop(list.size(), o.get("name").getAsString(), o.get("cat").getAsString(), List.copyOf(boxes),
						o.has("tint") && o.get("tint").getAsBoolean(), o.has("light") ? o.get("light").getAsInt() : 0,
						o.has("surface") && o.get("surface").getAsBoolean(), top, o.has("keep") && o.get("keep").getAsBoolean(),
						!o.has("solid") || o.get("solid").getAsBoolean(), o.has("tall") && o.get("tall").getAsBoolean());
				if (map.put(p.name(), p) != null) throw new IllegalStateException("Prop " + p.name() + " listed twice in " + PATH);
				list.add(p);
			}
			if (list.size() > 1023 - L11.PROP_BASE) throw new IllegalStateException(list.size() + " props do not fit the codes");
			byName = map;
			all = List.copyOf(list);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Writes a prop (and its top piece above, if it is tall) into a sink. */
	static void place(L11.Sink sink, int x, int y, int z, String name, int facing) {
		Prop p = get(name);
		sink.set(x, y, z, p.code(facing));
		if (p.tall()) sink.set(x, y + 1, z, get(name + "_top").code(facing));
	}
}
