package dev.noclip.backrooms.monsters.warningkite;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;

/** Blender 5.3 BoxRig model for Warning Kite (警告風箏, Entity 22). */
public final class WarningKiteModel extends EntityModel<WarningKiteRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("warning_kite"), "main");
	public static final BoxRig RIG = BoxRig.load("warning_kite");

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip soarGlide = RIG.clip("soar_glide");
	private final BoxRig.Clip urgentFlutter = RIG.clip("urgent_flutter");

	public WarningKiteModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(WarningKiteRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		if (state.urgent) {
			urgentFlutter.apply(joints, timeSec, 1.0F);
		} else {
			soarGlide.apply(joints, timeSec, 1.0F);
		}
	}
}
