package dev.noclip.backrooms.props;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

final class BigPropShapesTest {
	@Test
	void allLevel7BigPropPartsLoadedWithValidBounds() {
		assertTrue(BigPropShapes.allKeys().size() >= 70, "Expected all Level 7 BigPropBlock cell shapes, found " + BigPropShapes.allKeys().size());

		List<String> representatives = List.of(
				"l7_house_chair_p0",
				"l7_coffee_table_p0",
				"l7_coffee_table_p1",
				"l7_house_bookcase_p0",
				"l7_house_bookcase_p3",
				"l7_folding_chair_p0",
				"l7_helm_wheel_p0",
				"l7_helm_wheel_p1",
				"l7_lifeboat_davit_p5",
				"l7_crystal_chandelier_p0",
				"l7_jawed_skull_p0",
				"l7_hold_car_p11",
				"l7_engine_piston_p0",
				"l7_engine_piston_p1",
				"l7_ship_phonograph_p0",
				"l7_hull_porthole_p0",
				"l7_biolum_barnacle_p0"
		);
		for (String key : representatives) {
			assertTrue(BigPropShapes.hasShape(key), "Missing representative shape: " + key);
		}

		for (String key : BigPropShapes.allKeys()) {
			int count = BigPropShapes.boxCount(key);
			assertTrue(count >= 1 && count <= 48, key + " has invalid box count: " + count);

			for (Direction dir : Direction.Plane.HORIZONTAL) {
				VoxelShape outline = BigPropShapes.outline(key, dir);
				assertFalse(outline.isEmpty(), key + " outline empty for " + dir);

				VoxelShape collision = BigPropShapes.collision(key, dir);
				if (!collision.isEmpty()) {
					AABB cb = collision.bounds();
					assertTrue(cb.minX >= -1e-6 && cb.maxX <= 1.0 + 1e-6, key + " collision X out of [0,1]: " + cb);
					assertTrue(cb.minY >= -1e-6 && cb.maxY <= 1.0 + 1e-6, key + " collision Y out of [0,1]: " + cb);
					assertTrue(cb.minZ >= -1e-6 && cb.maxZ <= 1.0 + 1e-6, key + " collision Z out of [0,1]: " + cb);
				}
			}
		}
	}

	@Test
	void sculptedPropsAreTighterThanFullCubeAndRotateWithFacing() {
		List<String> nonCubes = List.of(
				"l7_house_chair_p0",
				"l7_coffee_table_p0",
				"l7_folding_chair_p0",
				"l7_helm_wheel_p0",
				"l7_lifeboat_davit_p0",
				"l7_crystal_chandelier_p0",
				"l7_jawed_skull_p0",
				"l7_engine_piston_p0",
				"l7_ship_phonograph_p0",
				"l7_biolum_barnacle_p0"
		);
		for (String key : nonCubes) {
			assertNotEquals(Shapes.block(), BigPropShapes.outline(key, Direction.NORTH), key + " should not be full block");
		}

		AABB north = BigPropShapes.outline("l7_house_bookcase_p0", Direction.NORTH).bounds();
		assertTrue(north.minZ > 0.1, "NORTH house bookcase leaves open space in front (-Z): " + north);

		AABB east = BigPropShapes.outline("l7_house_bookcase_p0", Direction.EAST).bounds();
		assertTrue(east.maxX < 0.9 || east.minX == 0.0, "EAST house bookcase turns back wall toward -X: " + east);
		assertEquals(north.minZ, 1.0 - east.maxX, 1e-4, "EAST rotates +Z back wall onto -X");
		assertEquals(north.maxZ, 1.0 - east.minX, 1e-4);
	}

	@Test
	void multiCellPropsHaveCombinedScaledItemModels() throws IOException {
		for (String id : List.of("l7_coffee_table", "l7_house_bookcase", "l7_broken_skiff", "l7_jawed_skull", "l7_engine_piston")) {
			Path itemDef = Path.of("src/main/resources/assets/noclip_backrooms/items", id + ".json");
			Path itemModel = Path.of("src/main/resources/assets/noclip_backrooms/models/item", id + ".json");
			assertTrue(Files.exists(itemDef), "Missing item definition: " + itemDef);
			assertTrue(Files.exists(itemModel), "Missing combined item model: " + itemModel);
			JsonObject def = JsonParser.parseString(Files.readString(itemDef, StandardCharsets.UTF_8)).getAsJsonObject();
			assertEquals("noclip_backrooms:item/" + id, def.getAsJsonObject("model").get("model").getAsString());
			JsonObject model = JsonParser.parseString(Files.readString(itemModel, StandardCharsets.UTF_8)).getAsJsonObject();
			assertEquals("minecraft:block/block", model.get("parent").getAsString());
			assertTrue(model.getAsJsonArray("elements").size() > 1, id + " item model should combine all cells");
		}
	}
}
