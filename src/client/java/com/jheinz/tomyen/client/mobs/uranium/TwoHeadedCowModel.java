package com.jheinz.tomyen.client.mobs.uranium;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import com.jheinz.tomyen.MyMod;

/**
 * Chunky Minecraft cow body with mottled radioactive spots, glowing green udder, swishing tail, and TWO full
 * independently animated cow heads side-by-side on separate necks!
 */
public class TwoHeadedCowModel extends EntityModel<TwoHeadedCowRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("two_headed_cow"), "main");

	private final ModelPart body;
	private final ModelPart tail;
	private final ModelPart rightNeck;
	private final ModelPart rightHead;
	private final ModelPart leftNeck;
	private final ModelPart leftHead;
	private final ModelPart rightFrontLeg;
	private final ModelPart leftFrontLeg;
	private final ModelPart rightHindLeg;
	private final ModelPart leftHindLeg;

	public TwoHeadedCowModel(ModelPart root) {
		super(root);
		body = root.getChild("body");
		tail = body.getChild("tail");
		rightNeck = root.getChild("right_neck");
		rightHead = rightNeck.getChild("right_head");
		leftNeck = root.getChild("left_neck");
		leftHead = leftNeck.getChild("left_head");
		rightFrontLeg = root.getChild("right_front_leg");
		leftFrontLeg = root.getChild("left_front_leg");
		rightHindLeg = root.getChild("right_hind_leg");
		leftHindLeg = root.getChild("left_hind_leg");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// Classic chunky cow torso (12x10x18) sitting cleanly atop 12px legs (y = 2..12).
		PartDefinition body = root.addOrReplaceChild("body",
				CubeListBuilder.create()
						.texOffs(0, 0).addBox(-6.0f, -5.0f, -9.0f, 12.0f, 10.0f, 18.0f)
						.texOffs(28, 28).addBox(-2.0f, 5.0f, 2.0f, 4.0f, 2.0f, 6.0f),
				PartPose.offset(0.0f, 7.0f, 0.0f));

		body.addOrReplaceChild("tail",
				CubeListBuilder.create().texOffs(36, 40).addBox(-0.5f, 0.0f, -0.5f, 1.0f, 6.0f, 1.0f),
				PartPose.offsetAndRotation(0.0f, -3.5f, 9.0f, 0.22f, 0.0f, 0.0f));

		// Right neck & head (x = -4.0 center -> spans -7.0 .. -1.0, clear 2px gap from left head).
		PartDefinition rightNeck = root.addOrReplaceChild("right_neck",
				CubeListBuilder.create().texOffs(0, 28).addBox(-2.0f, -2.5f, -2.5f, 4.0f, 5.0f, 3.0f),
				PartPose.offset(-3.6f, 5.5f, -8.5f));
		rightNeck.addOrReplaceChild("right_head",
				CubeListBuilder.create()
						.texOffs(0, 36).addBox(-3.0f, -3.0f, -6.0f, 6.0f, 6.0f, 6.0f)
						.texOffs(24, 36).addBox(-2.0f, 0.0f, -7.0f, 4.0f, 3.0f, 1.0f)
						.texOffs(36, 36).addBox(-3.0f, -5.0f, -3.0f, 1.0f, 2.0f, 1.0f)
						.texOffs(36, 36).addBox(2.0f, -5.0f, -3.0f, 1.0f, 2.0f, 1.0f),
				PartPose.offset(-0.4f, -0.5f, -2.0f));

		// Left neck & head (x = +4.0 center -> spans +1.0 .. +7.0).
		PartDefinition leftNeck = root.addOrReplaceChild("left_neck",
				CubeListBuilder.create().texOffs(14, 28).addBox(-2.0f, -2.5f, -2.5f, 4.0f, 5.0f, 3.0f),
				PartPose.offset(3.6f, 5.5f, -8.5f));
		leftNeck.addOrReplaceChild("left_head",
				CubeListBuilder.create()
						.texOffs(0, 48).addBox(-3.0f, -3.0f, -6.0f, 6.0f, 6.0f, 6.0f)
						.texOffs(24, 48).addBox(-2.0f, 0.0f, -7.0f, 4.0f, 3.0f, 1.0f)
						.texOffs(36, 36).addBox(-3.0f, -5.0f, -3.0f, 1.0f, 2.0f, 1.0f)
						.texOffs(36, 36).addBox(2.0f, -5.0f, -3.0f, 1.0f, 2.0f, 1.0f),
				PartPose.offset(0.4f, -0.5f, -2.0f));

		// Sturdy cow legs (4x12x4) resting squarely on y = 24.0.
		root.addOrReplaceChild("right_front_leg",
				CubeListBuilder.create().texOffs(48, 28).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f),
				PartPose.offset(-4.0f, 12.0f, -6.0f));
		root.addOrReplaceChild("left_front_leg",
				CubeListBuilder.create().texOffs(48, 28).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f),
				PartPose.offset(4.0f, 12.0f, -6.0f));
		root.addOrReplaceChild("right_hind_leg",
				CubeListBuilder.create().texOffs(48, 44).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f),
				PartPose.offset(-4.0f, 12.0f, 6.0f));
		root.addOrReplaceChild("left_hind_leg",
				CubeListBuilder.create().texOffs(48, 44).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f),
				PartPose.offset(4.0f, 12.0f, 6.0f));

		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(TwoHeadedCowRenderState state) {
		super.setupAnim(state);

		float age = state.ageInTicks;
		float walkPos = state.walkAnimationPos;
		float walkSpeed = Math.min(1.0f, state.walkAnimationSpeed);
		float yaw = Mth.clamp(state.yRot, -45.0f, 45.0f) * Mth.DEG_TO_RAD;
		float pitch = Mth.clamp(state.xRot, -30.0f, 35.0f) * Mth.DEG_TO_RAD;

		// Two independent heads looking and nodding slightly out of phase for mutant charm!
		rightNeck.yRot = yaw * 0.25f - 0.08f + Mth.sin(age * 0.06f) * 0.05f;
		rightHead.yRot = yaw * 0.65f + Mth.sin(age * 0.07f) * 0.16f;
		rightHead.xRot = pitch * 0.85f + Mth.sin(age * 0.09f) * 0.10f + Mth.sin(walkPos * 0.6662f) * 0.06f * walkSpeed;
		rightHead.zRot = Mth.cos(age * 0.055f) * 0.06f;

		leftNeck.yRot = yaw * 0.25f + 0.08f + Mth.sin(age * 0.075f + 2.2f) * 0.05f;
		leftHead.yRot = yaw * 0.65f + Mth.sin(age * 0.085f + 2.1f) * 0.18f;
		leftHead.xRot = pitch * 0.85f + Mth.sin(age * 0.075f + 1.4f) * 0.11f - Mth.sin(walkPos * 0.6662f) * 0.06f * walkSpeed;
		leftHead.zRot = Mth.cos(age * 0.065f + 1.8f) * 0.07f;

		// Classic quadruped cow gait.
		float swing = Mth.cos(walkPos * 0.6662f) * 1.4f * walkSpeed;
		rightHindLeg.xRot = swing;
		leftHindLeg.xRot = -swing;
		rightFrontLeg.xRot = -swing;
		leftFrontLeg.xRot = swing;

		// Gentle swishing tail.
		tail.zRot = Mth.sin(age * 0.12f) * 0.18f;

		if (state.isBaby) {
			rightHead.xScale = rightHead.yScale = rightHead.zScale = 1.25f;
			leftHead.xScale = leftHead.yScale = leftHead.zScale = 1.25f;
		}
	}
}
