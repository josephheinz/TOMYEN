package com.jheinz.tomyen.client.boss.crimson;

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

/** Flapping glowing-eyed vampire bat model summoned during Sanguine Nova (64x64 atlas). */
public class CrimsonBatModel extends EntityModel<LivingEntityRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("crimson_bat"), "main");

	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart rightWing;
	private final ModelPart leftWing;

	public CrimsonBatModel(ModelPart root) {
		super(root);
		this.body = root.getChild("body");
		this.head = body.getChild("head");
		this.rightWing = body.getChild("right_wing");
		this.leftWing = body.getChild("left_wing");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-2.0f, -2.5f, -2.0f, 4.0f, 5.0f, 4.0f),
				PartPose.offsetAndRotation(0.0f, 19.0f, 0.0f, 0.45f, 0.0f, 0.0f));

		body.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(18, 0).addBox(-2.0f, -4.0f, -2.0f, 4.0f, 4.0f, 4.0f)
				.texOffs(36, 0).addBox(-2.0f, -6.0f, -0.5f, 1.0f, 2.0f, 1.0f)
				.texOffs(36, 0).addBox(1.0f, -6.0f, -0.5f, 1.0f, 2.0f, 1.0f),
				PartPose.offset(0.0f, -2.0f, 0.0f));

		body.addOrReplaceChild("right_wing", CubeListBuilder.create()
				.texOffs(0, 12).addBox(-8.0f, -2.0f, 0.0f, 8.0f, 5.0f, 1.0f),
				PartPose.offset(-2.0f, -1.0f, 1.0f));

		body.addOrReplaceChild("left_wing", CubeListBuilder.create()
				.texOffs(0, 12).addBox(0.0f, -2.0f, 0.0f, 8.0f, 5.0f, 1.0f),
				PartPose.offset(2.0f, -1.0f, 1.0f));

		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(LivingEntityRenderState state) {
		super.setupAnim(state);
		float flap = Mth.cos(state.ageInTicks * 0.9f) * 0.85f;
		rightWing.yRot = flap;
		leftWing.yRot = -flap;
		head.yRot = state.yRot * Mth.DEG_TO_RAD * 0.5f;
		head.xRot = state.xRot * Mth.DEG_TO_RAD * 0.5f - 0.35f;
		body.y += Mth.sin(state.ageInTicks * 0.45f) * 0.8f;
	}
}
