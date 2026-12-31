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
 * Floating retro-scifi chrome-and-obsidian stepped octagonal scanner orb with 3 rotating antenna fins
 * on top, side stabilizer thruster pods, front glowing emerald-cyan lens eye, and bottom beam emitter.
 */
public class ProbeDroneModel extends EntityModel<ProbeDroneRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("probe_drone"), "main");

	private final ModelPart core;
	private final ModelPart antennaHub;

	public ProbeDroneModel(ModelPart root) {
		super(root);
		core = root.getChild("core");
		antennaHub = core.getChild("antenna_hub");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition core = root.addOrReplaceChild("core", CubeListBuilder.create()
						// Main chrome mid-hull
						.texOffs(0, 0).addBox(-5.0f, -3.5f, -5.0f, 10.0f, 7.0f, 10.0f)
						// Stepped upper chrome cap
						.texOffs(0, 18).addBox(-4.0f, -5.5f, -4.0f, 8.0f, 2.0f, 8.0f)
						// Stepped dark obsidian under-hull
						.texOffs(0, 29).addBox(-4.0f, 3.5f, -4.0f, 8.0f, 2.0f, 8.0f)
						// Bottom emerald emitter collar
						.texOffs(34, 18).addBox(-2.5f, 5.5f, -2.5f, 5.0f, 2.0f, 5.0f)
						// Front protruding camera housing with glowing emerald-cyan lens eye
						.texOffs(34, 26).addBox(-3.0f, -3.0f, -6.5f, 6.0f, 6.0f, 2.0f)
						// Left & right side stabilizer pods
						.texOffs(0, 40).addBox(5.0f, -2.0f, -3.0f, 2.0f, 4.0f, 6.0f)
						.texOffs(0, 40).mirror().addBox(-7.0f, -2.0f, -3.0f, 2.0f, 4.0f, 6.0f)
						// Rear stabilizer vent
						.texOffs(18, 40).addBox(-3.0f, -2.0f, 5.0f, 6.0f, 4.0f, 2.0f),
				PartPose.offset(0.0f, 14.0f, 0.0f));

		// Rotating top antenna hub with 3 angled metallic antenna fins spaced 120 degrees apart
		PartDefinition hub = core.addOrReplaceChild("antenna_hub", CubeListBuilder.create()
						.texOffs(36, 40).addBox(-2.5f, -1.0f, -2.5f, 5.0f, 1.0f, 5.0f),
				PartPose.offset(0.0f, -5.5f, 0.0f));

		for (int i = 0; i < 3; i++) {
			float yaw = i * (Mth.TWO_PI / 3.0f);
			PartDefinition arm = hub.addOrReplaceChild("antenna_" + i, CubeListBuilder.create(),
					PartPose.offsetAndRotation(0.0f, -0.5f, 0.0f, 0.0f, yaw, 0.0f));
			arm.addOrReplaceChild("rod", CubeListBuilder.create()
							.texOffs(0, 52).addBox(-0.5f, -6.0f, -0.5f, 1.0f, 6.0f, 1.0f)
							.texOffs(6, 52).addBox(-1.0f, -7.2f, -0.5f, 2.0f, 2.0f, 1.0f),
					PartPose.offsetAndRotation(1.6f, 0.0f, 0.0f, 0.0f, 0.0f, 0.42f));
		}

		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(ProbeDroneRenderState state) {
		super.setupAnim(state);
		float age = state.ageInTicks;
		// Gentle floating bob + slight inquisitive pitch toward scanned target
		core.y = 14.0f + Mth.sin(age * 0.12f) * 1.1f;
		core.xRot = state.scanning ? 0.18f : Mth.sin(age * 0.07f) * 0.06f;
		core.zRot = Mth.cos(age * 0.09f) * 0.06f;
		// 3 rotating antenna fins spin steadily, accelerating as scan lock builds!
		float spinRate = state.scanning ? 0.18f + state.scanFraction * 0.25f : 0.07f;
		antennaHub.yRot = age * spinRate;
	}
}
