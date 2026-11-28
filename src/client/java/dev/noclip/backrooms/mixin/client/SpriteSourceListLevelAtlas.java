package dev.noclip.backrooms.mixin.client;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.core.look.LevelAtlas;
import java.util.List;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceList;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ends the block atlas's source list with a filter that drops the textures of levels you are not on (core.look.LevelAtlas). */
@Mixin(SpriteSourceList.class)
public abstract class SpriteSourceListLevelAtlas {
	@Shadow
	@Final
	private List<SpriteSource> sources;

	@Inject(method = "load", at = @At("RETURN"))
	private static void noclip_backrooms$levelFilter(ResourceManager resources, Identifier atlas, CallbackInfoReturnable<SpriteSourceList> cir) {
		if (AtlasIds.BLOCKS.equals(atlas)) {
			((SpriteSourceListLevelAtlas) (Object) cir.getReturnValue()).sources.add(new LevelFilter());
		}
	}

	private static final class LevelFilter implements SpriteSource {
		@Override
		public void run(ResourceManager resources, Output output) {
			output.removeAll(id -> !LevelAtlas.keep(id));
		}

		@Override
		public MapCodec<? extends SpriteSource> codec() {
			return MapCodec.unit(this);
		}
	}
}
