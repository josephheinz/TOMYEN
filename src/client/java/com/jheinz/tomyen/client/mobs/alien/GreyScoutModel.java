package com.jheinz.tomyen.client.mobs.alien;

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
 * Tall, lanky Grey Scout (~2.25 blocks tall): oversized bulbous blocky head tapering to a narrow chin,
 * slender dark-violet/chrome scout suit with shoulder collar, long arms and legs, and a glowing cyan-tipped
 * Alien Stun Wand held in its right hand.
 */
public class GreyScoutModel extends EntityModel<GreyScoutRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("grey_scout"), "main");

	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart rightArm;
	private final ModelPart leftArm;
	private final ModelPart rightLeg;
	private final ModelPart leftLeg;
	private final ModelPart stunWand;

	public GreyScoutModel(ModelPart root) {
		super(root);
		head = root.getChild("head");
		body = root.getChild("body");
		rightArm = root.getChild("right_arm");
		leftArm = root.getChild("left_arm");
		rightLeg = root.getChild("right_leg");
		leftLeg = root.getChild("left_leg");
		stunWand = rightArm.getChild("stun_wand");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		root.addOrReplaceChild("head", CubeListBuilder.create()
						.texOffs(0, 0).addBox(-4.5f, -9.0f, -4.5f, 9.0f, 7.0f, 9.0f)
						.texOffs(36, 0).addBox(-3.0f, -2.0f, -3.5f, 6.0f, 2.0f, 7.0f)
						.texOffs(36, 10).addBox(-1.5f, 0.0f, -1.5f, 3.0f, 2.0f, 3.0f),
				PartPose.offset(0.0f, -2.0f, 0.0f));

		root.addOrReplaceChild("body", CubeListBuilder.create()
						.texOffs(0, 17).addBox(-3.0f, 0.0f, -2.0f, 6.0f, 11.0f, 4.0f)
						.texOffs(20, 17).addBox(-4.0f, -0.5f, -2.5f, 8.0f, 3.0f, 5.0f),
				PartPose.offset(0.0f, 0.0f, 0.0f));

		PartDefinition rightArm = root.addOrReplaceChild("right_arm", CubeListBuilder.create()
						.texOffs(0, 33).addBox(-1.5f, -0.5f, -1.5f, 3.0f, 13.0f, 3.0f),
				PartPose.offset(-4.5f, 0.5f, 0.0f));

		rightArm.addOrReplaceChild("stun_wand", CubeListBuilder.create()
						.texOffs(28, 33).addBox(-0.5f, -0.5f, -7.0f, 1.0f, 1.0f, 8.0f)
						.texOffs(28, 43).addBox(-1.0f, -1.0f, -7.5f, 2.0f, 2.0f, 2.0f)
						.texOffs(38, 43).addBox(-1.5f, -1.5f, -10.5f, 3.0f, 3.0f, 3.0f),
				PartPose.offsetAndRotation(0.0f, 11.5f, -0.5f, 0.25f, 0.0f, 0.0f));

		root.addOrReplaceChild("left_arm", CubeListBuilder.create()
						.texOffs(0, 33).mirror().addBox(-1.5f, -0.5f, -1.5f, 3.0f, 13.0f, 3.0f),
				PartPose.offset(4.5f, 0.5f, 0.0f));

		root.addOrReplaceChild("right_leg", CubeListBuilder.create()
						.texOffs(14, 33).addBox(-1.5f, 0.0f, -1.5f, 3.0f, 13.0f, 3.0f),
				PartPose.offset(-1.6f, 11.0f, 0.0f));

		root.addOrReplaceChild("left_leg", CubeListBuilder.create()
						.texOffs(14, 33).mirror().addBox(-1.5f, 0.0f, -1.5f, 3.0f, 13.0f, 3.0f),
				PartPose.offset(1.6f, 11.0f, 0.0f));

		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(GreyScoutRenderState state) {
		super.setupAnim(state);
		float walk = state.walkAnimationPos * 0.75f;
		float stride = Math.min(state.walkAnimationSpeed, 1.0f);
		float age = state.ageInTicks;

		head.yRot = state.yRot * Mth.DEG_TO_RAD;
		head.xRot = state.xRot * Mth.DEG_TO_RAD;
		head.zRot = 0.08f * Mth.sin(age * 0.045f + state.seed);

		rightLeg.xRot = Mth.cos(walk) * 0.85f * stride;
		leftLeg.xRot = Mth.cos(walk + Mth.PI) * 0.85f * stride;

		float baseRightArmX = Mth.cos(walk + Mth.PI) * 0.55f * stride - 0.18f;
		leftArm.xRot = Mth.cos(walk) * 0.65f * stride;
		rightArm.zRot = 0.09f + 0.03f * Mth.sin(age * 0.08f);
		leftArm.zRot = -0.09f - 0.03f * Mth.sin(age * 0.08f);

		// Raise the cyan Stun Wand smoothly when charging & firing a zap
		float raise = state.zapRaise;
		rightArm.xRot = Mth.lerp(raise, baseRightArmX, -1.35f + head.xRot * 0.75f);
		rightArm.yRot = head.yRot * 0.65f * raise;
		stunWand.xRot = Mth.lerp(raise, 0.25f, 0.0f);
		body.y += Mth.sin(age * 0.09f) * 0.12f;
	}
}
