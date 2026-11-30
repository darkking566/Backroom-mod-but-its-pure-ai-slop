package dev.noclip.backrooms.frontrooms;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.Home;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * The Frontrooms (docs/1-遊戲玩法/README.md, "獨立維度：前室"): M.E.G.'s quarantine institute and a patch of
 * ordinary country around it, walled in. To be taken apart: its objects move to M.E.G.'s headquarters
 * (docs/1-遊戲玩法/組織與總部維度.md). Everything for it lives in this package; the rest of the mod only calls
 * {@link #register()} and refers to {@link Home#FRONTROOMS}.
 */
public final class Frontrooms {
	public static final ResourceKey<Level> FRONTROOMS = Home.FRONTROOMS;
	/** The tags of the town's people, the picnic, the nights of 398's figures and the specimens. */
	private static final Set<String> GONE_TAGS = Set.of("noclip_backrooms_town", "noclip_backrooms_town_picnic",
			"noclip_backrooms_398", "noclip_specimen");

	private Frontrooms() {
	}

	public static Identifier id(String path) {
		return BackroomsMod.id(path);
	}

	public static void register() {
		FrontroomsBlocks.register();
		InstituteProps.register();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("frontrooms"), FrontroomsChunkGenerator.CODEC);
		Institute.register();
		// The staff town, the nights of 398 and B1's specimens went on 2026-11-30 (docs/1-遊戲玩法/組織與總部維度.md):
		// whoever of them an older world still holds goes as soon as they load.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (level.dimension() != FRONTROOMS) return;
			for (String tag : entity.entityTags()) {
				if (GONE_TAGS.contains(tag)) {
					entity.discard();
					return;
				}
			}
		});
	}
}
