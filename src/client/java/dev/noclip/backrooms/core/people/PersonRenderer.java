package dev.noclip.backrooms.core.people;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Pose;

/** Draws a person in the clothes of its look. */
public final class PersonRenderer extends MobRenderer<Person, PersonRenderer.State, PersonModel> {
	/** The look's clothes, and the same with the eyes shut. */
	private final Identifier texture, asleep;

	public PersonRenderer(EntityRendererProvider.Context context, String look) {
		this(context, look, look);
	}

	/** The figure of {@code look} in the clothes of {@code clothes} (a texture under people/ of the same layout). */
	public PersonRenderer(EntityRendererProvider.Context context, String look, String clothes) {
		super(context, new PersonModel(context.bakeLayer(PersonModel.LAYER), look), 0.45F);
		addLayer(new ItemInHandLayer<>(this));
		texture = BackroomsMod.id("textures/entity/people/" + clothes + ".png");
		asleep = People.SLEEPERS.contains(clothes) ? BackroomsMod.id("textures/entity/people/" + clothes + "_asleep.png") : texture;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Person person, State state, float partialTick) {
		super.extractRenderState(person, state, partialTick);
		ArmedEntityRenderState.extractArmedEntityRenderState(person, state, itemModelResolver, partialTick);
		if (!Float.isNaN(person.seatYaw())) {
			float bodyYaw = person.seatYaw();
			state.bodyRot = bodyYaw;
			state.yRot = net.minecraft.util.Mth.wrapDegrees(person.lookYaw() - bodyYaw);
		}
		state.activity = person.activity();
		state.eyesShut = person.getPose() == Pose.SLEEPING;
		state.activitySeconds = person.activitySeconds(partialTick);
		state.activityPhase = ((person.getUUID().hashCode() & 0x7FFF) % 800) / 100.0F;
		state.swing = person.getAttackAnim(partialTick);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return state.eyesShut ? asleep : texture;
	}

	public static final class State extends ArmedEntityRenderState {
		/** How far through an arm swing, 0 when not swinging. */
		float swing;
		Activity activity = Activity.NONE;
		float activitySeconds;
		float activityPhase;
		boolean eyesShut;
	}
}
