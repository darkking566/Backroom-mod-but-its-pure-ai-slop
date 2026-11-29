package dev.noclip.backrooms.core.look;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.noclip.backrooms.BackroomsMod;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * An item drawn as a Blender mesh (OBJ laid out in the item's own block) wherever items are drawn: hand, slot, ground,
 * frame. An item definition asks for it with a "minecraft:special" model of type "noclip_backrooms:mesh"; the base
 * model beside it says how it is held.
 */
public final class MeshItemRenderer implements NoDataSpecialModelRenderer {
	private final MeshModel mesh;
	private final Identifier texture;

	private MeshItemRenderer(MeshModel mesh, Identifier texture) {
		this.mesh = mesh;
		this.texture = texture;
	}

	public static void register() {
		SpecialModelRenderers.ID_MAPPER.put(BackroomsMod.id("mesh"), Unbaked.CODEC);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
		collector.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (at, vertices) -> mesh.emit(at, vertices, light, overlay));
	}

	@Override
	public void getExtents(Consumer<Vector3fc> corners) {
		for (int i = 0; i < 8; i++) {
			corners.accept(new Vector3f((i & 1) == 0 ? mesh.min[0] : mesh.max[0], (i & 2) == 0 ? mesh.min[1] : mesh.max[1],
					(i & 4) == 0 ? mesh.min[2] : mesh.max[2]));
		}
	}

	/** Re-made with the item models on every resource reload, so the mesh is read afresh then. */
	private record Unbaked(Identifier mesh, Identifier texture) implements NoDataSpecialModelRenderer.Unbaked {
		static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
				Identifier.CODEC.fieldOf("mesh").forGetter(Unbaked::mesh),
				Identifier.CODEC.fieldOf("texture").forGetter(Unbaked::texture)).apply(i, Unbaked::new));

		@Override
		public SpecialModelRenderer<Void> bake(SpecialModelRenderer.BakingContext context) {
			return new MeshItemRenderer(MeshModel.load(mesh), texture);
		}

		@Override
		public MapCodec<Unbaked> type() {
			return CODEC;
		}
	}
}
