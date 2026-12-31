package com.jheinz.tomyen.client.mobs.machines;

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
 * Sculpted blocky octagonal Roomba vacuum bot model: low-profile charcoal disc with hazard-yellow bumper trim,
 * inset top LED lid, and 4 spinning bottom sweeper brushes.
 */
public class RoombaModel extends EntityModel<RoombaRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("roomba"), "main");

	private final ModelPart body;
	private final ModelPart brushFL;
	private final ModelPart brushFR;
	private final ModelPart brushBL;
	private final ModelPart brushBR;

	public RoombaModel(ModelPart root) {
		super(root);
		body = root.getChild("body");
		brushFL = body.getChild("brush_fl");
		brushFR = body.getChild("brush_fr");
		brushBL = body.getChild("brush_bl");
		brushBR = body.getChild("brush_br");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
				// Main octagonal disc body
				.texOffs(0, 0).addBox(-5.0f, -3.0f, -5.0f, 10.0f, 3.0f, 10.0f)
				// Front/back chamfered bumper strips
				.texOffs(0, 15).addBox(-4.0f, -2.5f, -6.0f, 8.0f, 2.0f, 12.0f)
				// Left/right chamfered bumper strips
				.texOffs(0, 31).addBox(-6.0f, -2.5f, -4.0f, 12.0f, 2.0f, 8.0f)
				// Inset top lid with LED status indicators
				.texOffs(0, 43).addBox(-4.0f, -3.5f, -4.0f, 8.0f, 1.0f, 8.0f),
				PartPose.offset(0.0f, 23.2f, 0.0f));

		CubeListBuilder brushCubes = CubeListBuilder.create()
				.texOffs(44, 0).addBox(-2.0f, -0.5f, -0.5f, 4.0f, 1.0f, 1.0f)
				.texOffs(44, 4).addBox(-0.5f, -0.5f, -2.0f, 1.0f, 1.0f, 4.0f);

		body.addOrReplaceChild("brush_fl", brushCubes, PartPose.offset(4.2f, 0.2f, -4.2f));
		body.addOrReplaceChild("brush_fr", brushCubes, PartPose.offset(-4.2f, 0.2f, -4.2f));
		body.addOrReplaceChild("brush_bl", brushCubes, PartPose.offset(4.2f, 0.2f, 4.2f));
		body.addOrReplaceChild("brush_br", brushCubes, PartPose.offset(-4.2f, 0.2f, 4.2f));

		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(RoombaRenderer.State state) {
		super.setupAnim(state);
		float age = state.ageInTicks;
		float amp = Math.min(1.0f, state.walkAnimationSpeed);

		// Subtle motor vibration and tilt when zipping toward items
		body.y = 23.2f + Mth.sin(age * 1.4f) * (state.vacuuming ? 0.14f : 0.05f);
		body.xRot = state.vacuuming ? 0.05f : amp * 0.03f;

		// Rapidly spinning corner sweeper brushes (counter-rotating pairs!)
		float spinSpeed = state.vacuuming ? 0.85f : (0.35f + 0.35f * amp);
		float spin = age * spinSpeed;
		brushFL.yRot = spin;
		brushFR.yRot = -spin;
		brushBL.yRot = -spin * 0.9f;
		brushBR.yRot = spin * 0.9f;
	}
}
