package dev.noclip.backrooms.monsters.predatorydoor;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Renders Predatory Door using the genuine native {@code noclip_backrooms:l9_front_door} block geometry and
 * block lighting while disguised dormant, switching seamlessly to its 3D BoxRig ambush predator once triggered.
 */
public final class PredatoryDoorRenderer extends MobRenderer<PredatoryDoor, PredatoryDoorRenderer.State, PredatoryDoorModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/predatory_door.png");
	private static final Identifier FRONT_DOOR_ID = BackroomsMod.id("l9_front_door");

	public PredatoryDoorRenderer(EntityRendererProvider.Context context) {
		super(context, new PredatoryDoorModel(context.bakeLayer(PredatoryDoorModel.LAYER)), 0.0F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(PredatoryDoor mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.disguised = mob.isDisguised();
		state.entityState = mob.state();
		state.ambush.copyFrom(mob.ambushAnimation);
		state.bite.copyFrom(mob.biteAnimation);

		if (state.disguised) {
			Block doorBlock = BuiltInRegistries.BLOCK.getOptional(FRONT_DOOR_ID).orElse(Blocks.DARK_OAK_DOOR);
			Direction facing = Direction.fromYRot(mob.getYRot());
			BlockState lowerState = doorState(doorBlock, facing, DoubleBlockHalf.LOWER);
			BlockState upperState = doorState(doorBlock, facing, DoubleBlockHalf.UPPER);
			BlockPos basePos = mob.blockPosition();
			populateMovingBlock(state.lowerDoor, mob, basePos, lowerState);
			populateMovingBlock(state.upperDoor, mob, basePos.above(), upperState);
		}
	}

	private static BlockState doorState(Block doorBlock, Direction facing, DoubleBlockHalf half) {
		BlockState s = doorBlock.defaultBlockState();
		if (s.hasProperty(DoorBlock.FACING)) s = s.setValue(DoorBlock.FACING, facing);
		if (s.hasProperty(DoorBlock.HALF)) s = s.setValue(DoorBlock.HALF, half);
		if (s.hasProperty(DoorBlock.HINGE)) s = s.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
		if (s.hasProperty(DoorBlock.OPEN)) s = s.setValue(DoorBlock.OPEN, false);
		return s;
	}

	private static void populateMovingBlock(MovingBlockRenderState dst, PredatoryDoor mob, BlockPos pos, BlockState blockState) {
		dst.randomSeedPos = pos;
		dst.blockPos = pos;
		dst.blockState = blockState;
		if (mob.level() instanceof ClientLevel cl) {
			dst.biome = cl.getBiome(pos);
			dst.cardinalLighting = cl.cardinalLighting();
			dst.lightEngine = cl.getLightEngine();
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.disguised && state.lowerDoor.blockState != null && state.upperDoor.blockState != null) {
			poseStack.pushPose();
			poseStack.translate(-0.5, 0.0, -0.5);
			collector.submitMovingBlock(poseStack, state.lowerDoor, state.outlineColor);
			poseStack.translate(0.0, 1.0, 0.0);
			collector.submitMovingBlock(poseStack, state.upperDoor, state.outlineColor);
			poseStack.popPose();
			return;
		}
		super.submit(state, poseStack, collector, camera);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		boolean disguised;
		int entityState;
		final MovingBlockRenderState lowerDoor = new MovingBlockRenderState();
		final MovingBlockRenderState upperDoor = new MovingBlockRenderState();
		final AnimationState ambush = new AnimationState();
		final AnimationState bite = new AnimationState();
	}
}
