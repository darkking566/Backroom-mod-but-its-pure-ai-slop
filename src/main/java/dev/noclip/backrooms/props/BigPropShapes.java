package dev.noclip.backrooms.props;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Loads per-part model-derived VoxelShape bounding boxes for {@link BigPropBlock} from
 * {@code data/noclip_backrooms/l7_prop_shapes.json}, rotates each cell to match its blockstate {@code y} rotation,
 * and caches both outlines and unit-cell-clipped collision shapes.
 */
public final class BigPropShapes {
	private static final String RESOURCE_PATH = "/data/noclip_backrooms/l7_prop_shapes.json";
	private static final Map<String, double[][]> RAW_BOXES = loadShapes();
	private static final Map<Key, VoxelShape> OUTLINE_CACHE = new ConcurrentHashMap<>();
	private static final Map<Key, VoxelShape> COLLISION_CACHE = new ConcurrentHashMap<>();

	private record Key(String key, Direction facing) {
	}

	private BigPropShapes() {
	}

	private static Map<String, double[][]> loadShapes() {
		try (InputStream stream = BigPropShapes.class.getResourceAsStream(RESOURCE_PATH)) {
			if (stream == null) {
				throw new IllegalStateException("Missing big prop shapes resource: " + RESOURCE_PATH);
			}
			try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
				Map<String, double[][]> map = new LinkedHashMap<>(root.size());
				for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
					JsonArray arr = entry.getValue().getAsJsonArray();
					double[][] boxes = new double[arr.size()][6];
					for (int i = 0; i < arr.size(); i++) {
						JsonArray b = arr.get(i).getAsJsonArray();
						for (int j = 0; j < 6; j++) {
							boxes[i][j] = b.get(j).getAsDouble();
						}
					}
					map.put(entry.getKey(), boxes);
				}
				return Collections.unmodifiableMap(map);
			}
		} catch (IOException e) {
			throw new IllegalStateException("Failed to load " + RESOURCE_PATH, e);
		}
	}

	public static String key(Block block, int part) {
		return BuiltInRegistries.BLOCK.getKey(block).getPath() + "_p" + part;
	}

	public static boolean hasShape(String key) {
		return key != null && RAW_BOXES.containsKey(key);
	}

	public static boolean hasShape(Block block, int part) {
		return block != null && hasShape(key(block, part));
	}

	public static Set<String> allKeys() {
		return RAW_BOXES.keySet();
	}

	public static int boxCount(String key) {
		double[][] boxes = RAW_BOXES.get(key);
		return boxes == null ? 0 : boxes.length;
	}

	public static VoxelShape outline(String key, Direction facing) {
		if (!hasShape(key)) {
			return Shapes.block();
		}
		return OUTLINE_CACHE.computeIfAbsent(new Key(key, normalizeFacing(facing)), BigPropShapes::buildOutline);
	}

	public static VoxelShape outline(Block block, int part, Direction facing) {
		return outline(key(block, part), facing);
	}

	public static VoxelShape collision(String key, Direction facing) {
		if (!hasShape(key)) {
			return Shapes.block();
		}
		return COLLISION_CACHE.computeIfAbsent(new Key(key, normalizeFacing(facing)), BigPropShapes::buildCollision);
	}

	public static VoxelShape collision(Block block, int part, Direction facing) {
		return collision(key(block, part), facing);
	}

	private static Direction normalizeFacing(Direction facing) {
		return facing != null && facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
	}

	private static VoxelShape buildOutline(Key key) {
		double[][] boxes = RAW_BOXES.get(key.key());
		if (boxes == null || boxes.length == 0) {
			return Shapes.block();
		}
		VoxelShape combined = Shapes.empty();
		for (double[] b : boxes) {
			combined = Shapes.or(combined, rotateBox(b, key.facing()));
		}
		combined = combined.optimize();
		return combined.isEmpty() ? Shapes.block() : combined;
	}

	private static VoxelShape buildCollision(Key key) {
		VoxelShape outline = outline(key.key(), key.facing());
		return Shapes.joinUnoptimized(outline, Shapes.block(), BooleanOp.AND).optimize();
	}

	private static VoxelShape rotateBox(double[] b, Direction facing) {
		double x0 = b[0], y0 = b[1], z0 = b[2], x1 = b[3], y1 = b[4], z1 = b[5];
		return switch (facing) {
			case EAST -> Shapes.box(1.0 - z1, y0, x0, 1.0 - z0, y1, x1);
			case SOUTH -> Shapes.box(1.0 - x1, y0, 1.0 - z1, 1.0 - x0, y1, 1.0 - z0);
			case WEST -> Shapes.box(z0, y0, 1.0 - x1, z1, y1, 1.0 - x0);
			default -> Shapes.box(x0, y0, z0, x1, y1, z1);
		};
	}
}
