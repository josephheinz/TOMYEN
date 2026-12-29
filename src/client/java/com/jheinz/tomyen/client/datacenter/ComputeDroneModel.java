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

/** Floating quadcopter Compute Drone: armored chassis, glowing camera lens, caution belly pack, frame, skids & 4 crossed rotors. */
public class ComputeDroneModel extends EntityModel<ComputeDroneModel.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("compute_drone"), "main");

	public static class State extends LivingEntityRenderState {
		public boolean rogue;
	}

	private final ModelPart body;
	private final ModelPart rotorFL;
	private final ModelPart rotorFR;
	private final ModelPart rotorBL;
	private final ModelPart rotorBR;

	public ComputeDroneModel(ModelPart root) {
		super(root);
		this.body = root.getChild("body");
		this.rotorFL = body.getChild("rotor_fl");
		this.rotorFR = body.getChild("rotor_fr");
		this.rotorBL = body.getChild("rotor_bl");
		this.rotorBR = body.getChild("rotor_br");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
				// Central armored chassis
				.texOffs(0, 0).addBox(-4.0f, -3.0f, -4.0f, 8.0f, 5.0f, 8.0f)
				// Top sensor dome
				.texOffs(32, 0).addBox(-2.5f, -4.5f, -2.5f, 5.0f, 1.5f, 5.0f)
				// Front glowing camera lens
				.texOffs(32, 8).addBox(-2.0f, -2.0f, -5.0f, 4.0f, 3.0f, 1.0f)
				// Caution-striped battery belly pack
				.texOffs(0, 14).addBox(-3.0f, 2.0f, -3.0f, 6.0f, 1.5f, 6.0f)
				// Perimeter quadcopter frame arms + central cross spar
				.texOffs(24, 14).addBox(-6.5f, -1.5f, -6.5f, 13.0f, 1.5f, 1.5f)
				.texOffs(24, 14).addBox(-6.5f, -1.5f, 5.0f, 13.0f, 1.5f, 1.5f)
				.texOffs(24, 18).addBox(-6.5f, -1.5f, -5.0f, 1.5f, 1.5f, 10.0f)
				.texOffs(24, 18).addBox(5.0f, -1.5f, -5.0f, 1.5f, 1.5f, 10.0f)
				.texOffs(0, 24).addBox(-5.5f, -1.0f, -1.0f, 11.0f, 1.5f, 2.0f)
				// 4 corner motor housings
				.texOffs(44, 8).addBox(-7.0f, -2.5f, -7.0f, 2.0f, 2.5f, 2.0f)
				.texOffs(44, 8).addBox(5.0f, -2.5f, -7.0f, 2.0f, 2.5f, 2.0f)
				.texOffs(44, 8).addBox(-7.0f, -2.5f, 5.0f, 2.0f, 2.5f, 2.0f)
				.texOffs(44, 8).addBox(5.0f, -2.5f, 5.0f, 2.0f, 2.5f, 2.0f)
				// Dual landing skids & struts
				.texOffs(0, 24).addBox(-3.5f, 3.8f, -4.0f, 1.0f, 1.0f, 8.0f)
				.texOffs(0, 24).addBox(2.5f, 3.8f, -4.0f, 1.0f, 1.0f, 8.0f)
				.texOffs(44, 8).addBox(-3.5f, 2.0f, -0.5f, 1.0f, 1.8f, 1.0f)
				.texOffs(44, 8).addBox(2.5f, 2.0f, -0.5f, 1.0f, 1.8f, 1.0f),
				PartPose.offset(0.0f, 19.0f, 0.0f));
		CubeListBuilder rotor = CubeListBuilder.create()
				.texOffs(48, 0).addBox(-3.5f, -0.5f, -0.5f, 7.0f, 1.0f, 1.0f)
				.texOffs(48, 4).addBox(-0.5f, -0.5f, -3.5f, 1.0f, 1.0f, 7.0f);
		body.addOrReplaceChild("rotor_fl", rotor, PartPose.offset(-6.0f, -3.0f, -6.0f));
		body.addOrReplaceChild("rotor_fr", rotor, PartPose.offset(6.0f, -3.0f, -6.0f));
		body.addOrReplaceChild("rotor_bl", rotor, PartPose.offset(-6.0f, -3.0f, 6.0f));
		body.addOrReplaceChild("rotor_br", rotor, PartPose.offset(6.0f, -3.0f, 6.0f));
		return LayerDefinition.create(mesh, 64, 32);
	}

	@Override
	public void setupAnim(State state) {
		super.setupAnim(state);
		body.y = 18.0f + Mth.sin(state.ageInTicks * 0.25f) * 1.4f;
		float spin = state.ageInTicks * (state.rogue ? 1.9f : 0.95f);
		rotorFL.yRot = spin;
		rotorFR.yRot = -spin;
		rotorBL.yRot = -spin;
		rotorBR.yRot = spin;
	}
}
