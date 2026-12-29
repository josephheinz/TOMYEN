package com.jheinz.tomyen.client.datacenter;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

import com.jheinz.tomyen.MyMod;

/** Towering 3.2-block-tall Server-Rack Mech Boss: rack chassis torso, blade bays, copper radiator, exhaust stacks, HAL-9000 CRT head, caution pauldrons & wrist laser cannons. */
public class RogueMainframeModel extends EntityModel<LivingEntityRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("rogue_mainframe"), "main");

	private final ModelPart head;
	private final ModelPart leftArm;
	private final ModelPart rightArm;
	private final ModelPart leftLeg;
	private final ModelPart rightLeg;

	public RogueMainframeModel(ModelPart root) {
		super(root);
		this.head = root.getChild("head");
		this.leftArm = root.getChild("left_arm");
		this.rightArm = root.getChild("right_arm");
		this.leftLeg = root.getChild("left_leg");
		this.rightLeg = root.getChild("right_leg");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// Massive armored server-rack torso with protruding GPU bays, copper radiator backpack & twin exhaust stacks
		root.addOrReplaceChild("torso", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-11.0f, -20.0f, -8.0f, 22.0f, 28.0f, 16.0f)
				// 4 physical protruding server blade drawers on chest
				.texOffs(0, 72).addBox(-8.5f, -17.0f, -9.5f, 17.0f, 4.0f, 2.0f)
				.texOffs(0, 72).addBox(-8.5f, -11.0f, -9.5f, 17.0f, 4.0f, 2.0f)
				.texOffs(0, 72).addBox(-8.5f, -5.0f, -9.5f, 17.0f, 4.0f, 2.0f)
				.texOffs(0, 72).addBox(-8.5f, 1.0f, -9.5f, 17.0f, 4.0f, 2.0f)
				// Copper cooling radiator backpack
				.texOffs(76, 36).addBox(-8.0f, -18.0f, 8.0f, 16.0f, 22.0f, 5.0f)
				// Twin exhaust chimneys towering above shoulders
				.texOffs(76, 64).addBox(-9.5f, -27.0f, 7.5f, 4.0f, 11.0f, 4.0f)
				.texOffs(76, 64).addBox(5.5f, -27.0f, 7.5f, 4.0f, 11.0f, 4.0f)
				// Caution-striped hydraulic waist core
				.texOffs(0, 82).addBox(-7.0f, 8.0f, -5.0f, 14.0f, 4.0f, 10.0f),
				PartPose.offset(0.0f, 4.0f, 0.0f));

		// Glowing HAL-9000 CRT monitor head with brow hood, protruding lens & twin antennas
		root.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(0, 44).addBox(-7.0f, -10.0f, -7.0f, 14.0f, 10.0f, 14.0f)
				.texOffs(0, 98).addBox(-7.5f, -11.0f, -8.5f, 15.0f, 2.0f, 3.0f)
				.texOffs(40, 98).addBox(-3.0f, -7.5f, -8.2f, 6.0f, 5.0f, 1.5f)
				.texOffs(60, 98).addBox(-6.0f, -18.0f, 0.0f, 1.5f, 8.0f, 1.5f)
				.texOffs(60, 98).addBox(4.5f, -18.0f, 0.0f, 1.5f, 8.0f, 1.5f),
				PartPose.offset(0.0f, -16.0f, 0.0f));

		// Heavy hydraulic mech arms with caution shoulder pauldrons & crimson wrist laser cannons
		root.addOrReplaceChild("left_arm", CubeListBuilder.create()
				.texOffs(76, 82).addBox(0.0f, -4.0f, -5.5f, 9.0f, 7.0f, 11.0f)
				.texOffs(76, 0).addBox(0.5f, 3.0f, -4.0f, 7.0f, 19.0f, 8.0f)
				.texOffs(40, 108).addBox(1.5f, 20.0f, -6.5f, 5.0f, 4.0f, 5.0f),
				PartPose.offset(11.0f, -12.0f, 0.0f));
		root.addOrReplaceChild("right_arm", CubeListBuilder.create()
				.texOffs(76, 82).addBox(-9.0f, -4.0f, -5.5f, 9.0f, 7.0f, 11.0f)
				.texOffs(76, 0).addBox(-7.5f, 3.0f, -4.0f, 7.0f, 19.0f, 8.0f)
				.texOffs(40, 108).addBox(-6.5f, 20.0f, -6.5f, 5.0f, 4.0f, 5.0f),
				PartPose.offset(-11.0f, -12.0f, 0.0f));

		// Heavy armored legs with caution knee guards & wide stomp feet
		root.addOrReplaceChild("left_leg", CubeListBuilder.create()
				.texOffs(56, 44).addBox(-4.0f, 0.0f, -4.0f, 8.0f, 10.0f, 8.0f)
				.texOffs(0, 108).addBox(-4.5f, 2.0f, -5.2f, 9.0f, 4.0f, 2.0f)
				.texOffs(0, 116).addBox(-4.5f, 9.0f, -6.0f, 9.0f, 3.0f, 10.0f),
				PartPose.offset(6.0f, 12.0f, 0.0f));
		root.addOrReplaceChild("right_leg", CubeListBuilder.create()
				.texOffs(56, 44).addBox(-4.0f, 0.0f, -4.0f, 8.0f, 10.0f, 8.0f)
				.texOffs(0, 108).addBox(-4.5f, 2.0f, -5.2f, 9.0f, 4.0f, 2.0f)
				.texOffs(0, 116).addBox(-4.5f, 9.0f, -6.0f, 9.0f, 3.0f, 10.0f),
				PartPose.offset(-6.0f, 12.0f, 0.0f));
		return LayerDefinition.create(mesh, 128, 128);
	}

	@Override
	public void setupAnim(LivingEntityRenderState state) {
		super.setupAnim(state);
		head.yRot = state.yRot * Mth.DEG_TO_RAD;
		head.xRot = state.xRot * Mth.DEG_TO_RAD;
		float swing = Mth.cos(state.walkAnimationPos * 0.6662f) * state.walkAnimationSpeed;
		leftLeg.xRot = swing * 0.8f;
		rightLeg.xRot = -swing * 0.8f;
		leftArm.xRot = -swing * 0.6f;
		rightArm.xRot = swing * 0.6f;
	}
}
