package dev.noclip.backrooms.core;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class BackroomsDimensionsTest {
	private static ResourceKey<Level> dim(String namespace, String path) {
		return ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(namespace, path));
	}

	@Test
	void parsesStaticAndDynamicDimensionKeys() {
		var dyn0 = dim(BackroomsMod.MOD_ID, "level_0__1");
		var dyn01 = dim(BackroomsMod.MOD_ID, "level_0.1__42");
		var legacy3 = dim(BackroomsMod.MOD_ID, "level_3");
		var frontrooms = Home.FRONTROOMS;
		var overworld = dim("minecraft", "overworld");

		assertEquals("level_0", BackroomsDimensions.basePath(dyn0));
		assertEquals("level_0.1", BackroomsDimensions.basePath(dyn01));
		assertEquals("level_3", BackroomsDimensions.basePath(legacy3));
		assertEquals("frontrooms", BackroomsDimensions.basePath(frontrooms));

		assertEquals("0", BackroomsDimensions.key(dyn0));
		assertEquals("0.1", BackroomsDimensions.key(dyn01));
		assertEquals("3", BackroomsDimensions.key(legacy3));
		assertNull(BackroomsDimensions.key(frontrooms));
		assertNull(BackroomsDimensions.key(overworld));

		assertTrue(BackroomsDimensions.is(dyn0, "0"));
		assertFalse(BackroomsDimensions.is(dyn0, "0.1"));
		assertTrue(BackroomsDimensions.is(dyn01, "0.1"));
		assertTrue(BackroomsDimensions.is(legacy3, "3"));
		assertFalse(BackroomsDimensions.is(frontrooms, "0"));

		assertTrue(BackroomsDimensions.isDynamic(dyn0));
		assertTrue(BackroomsDimensions.isDynamic(dyn01));
		assertFalse(BackroomsDimensions.isDynamic(legacy3));
		assertFalse(BackroomsDimensions.isDynamic(frontrooms));
		assertFalse(BackroomsDimensions.isDynamic(overworld));
	}

	@Test
	void homeClassificationRecognizesDynamicInstancesAsBackrooms() {
		assertTrue(Home.inBackrooms(dim(BackroomsMod.MOD_ID, "level_0__9")));
		assertTrue(Home.inBackrooms(dim(BackroomsMod.MOD_ID, "level_188__1")));
		assertFalse(Home.inBackrooms(Home.FRONTROOMS));
		assertFalse(Home.inBackrooms(dim("minecraft", "overworld")));
	}
}
