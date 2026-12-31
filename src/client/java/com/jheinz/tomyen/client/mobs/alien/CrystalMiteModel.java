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
 * Hunched dark purple-black meteorite basalt crab/mite bursting with angled glowing violet-magenta Star Crystal
 * spikes along its back and flanks, 2 antennae, glowing lavender eyes, and 8 fast-scuttling jointed legs.
 */
public class CrystalMiteModel extends EntityModel<CrystalMiteRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("crystal_mite"), "main");

	private final ModelPart head;
	private final ModelPart antennaL;
	private final ModelPart antennaR;
	private final ModelPart thorax;
	private final ModelPart abdomen;
	private final ModelPart[] rightLegs = new ModelPart[4];
	private final ModelPart[] leftLegs = new ModelPart[4];

	public CrystalMiteModel(ModelPart root) {
		super(root);
		head = root.getChild("head");
		antennaL = head.getChild("antenna_l");
		antennaR = head.getChild("antenna_r");
		thorax = root.getChild("thorax");
		abdomen = root.getChild("abdomen");
		for (int i = 0; i < 4; i++) {
			rightLegs[i] = root.getChild("leg_r" + i);
			leftLegs[i] = root.getChild("leg_l" + i);
		}
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
						.texOffs(0, 0).addBox(-3.0f, -2.5f, -4.0f, 6.0f, 5.0f, 4.0f),
				PartPose.offset(0.0f, 19.5f, -5.5f));
		head.addOrReplaceChild("antenna_l", CubeListBuilder.create()
						.texOffs(22, 0).addBox(-0.5f, -3.0f, -0.5f, 1.0f, 3.0f, 1.0f),
				PartPose.offsetAndRotation(1.5f, -2.0f, -3.2f, 0.45f, 0.0f, 0.28f));
		head.addOrReplaceChild("antenna_r", CubeListBuilder.create()
						.texOffs(22, 0).addBox(-0.5f, -3.0f, -0.5f, 1.0f, 3.0f, 1.0f),
				PartPose.offsetAndRotation(-1.5f, -2.0f, -3.2f, 0.45f, 0.0f, -0.28f));

		PartDefinition thorax = root.addOrReplaceChild("thorax", CubeListBuilder.create()
						.texOffs(0, 10).addBox(-4.5f, -3.0f, -5.5f, 9.0f, 6.0f, 9.0f),
				PartPose.offset(0.0f, 18.0f, 0.0f));

		// Bursting angled Star Crystal spikes along the back & flanks
		thorax.addOrReplaceChild("crystal_main_l", CubeListBuilder.create()
						.texOffs(38, 0).addBox(-1.5f, -6.0f, -1.5f, 3.0f, 6.0f, 3.0f),
				PartPose.offsetAndRotation(1.6f, -2.5f, -1.2f, 0.14f, 0.2f, 0.26f));
		thorax.addOrReplaceChild("crystal_main_r", CubeListBuilder.create()
						.texOffs(38, 0).addBox(-1.5f, -6.0f, -1.5f, 3.0f, 6.0f, 3.0f),
				PartPose.offsetAndRotation(-1.6f, -2.5f, 0.8f, -0.18f, -0.25f, -0.24f));
		thorax.addOrReplaceChild("crystal_mid_front", CubeListBuilder.create()
						.texOffs(50, 0).addBox(-1.0f, -5.0f, -1.0f, 2.0f, 5.0f, 2.0f),
				PartPose.offsetAndRotation(-0.3f, -2.6f, -3.6f, 0.36f, 0.15f, -0.12f));
		thorax.addOrReplaceChild("crystal_flank_l", CubeListBuilder.create()
						.texOffs(50, 0).addBox(-1.0f, -5.0f, -1.0f, 2.0f, 5.0f, 2.0f),
				PartPose.offsetAndRotation(3.9f, -1.2f, -1.0f, 0.12f, 0.0f, 0.78f));
		thorax.addOrReplaceChild("crystal_flank_r", CubeListBuilder.create()
						.texOffs(50, 0).addBox(-1.0f, -5.0f, -1.0f, 2.0f, 5.0f, 2.0f),
				PartPose.offsetAndRotation(-3.9f, -1.2f, -1.0f, -0.12f, 0.0f, -0.78f));
		thorax.addOrReplaceChild("crystal_small_l", CubeListBuilder.create()
						.texOffs(50, 8).addBox(-1.0f, -3.0f, -1.0f, 2.0f, 3.0f, 2.0f),
				PartPose.offsetAndRotation(3.2f, -2.0f, 2.0f, -0.25f, 0.1f, 0.56f));
		thorax.addOrReplaceChild("crystal_small_r", CubeListBuilder.create()
						.texOffs(50, 8).addBox(-1.0f, -3.0f, -1.0f, 2.0f, 3.0f, 2.0f),
				PartPose.offsetAndRotation(-3.2f, -2.0f, 2.0f, -0.25f, -0.1f, -0.56f));

		PartDefinition abdomen = root.addOrReplaceChild("abdomen", CubeListBuilder.create()
						.texOffs(0, 26).addBox(-3.5f, -2.0f, 0.0f, 7.0f, 4.0f, 5.0f)
						.texOffs(26, 26).addBox(-2.0f, -1.0f, 5.0f, 4.0f, 3.0f, 3.0f),
				PartPose.offset(0.0f, 19.5f, 3.5f));
		abdomen.addOrReplaceChild("crystal_rear", CubeListBuilder.create()
						.texOffs(50, 8).addBox(-1.0f, -3.0f, -1.0f, 2.0f, 3.0f, 2.0f),
				PartPose.offsetAndRotation(0.0f, -1.6f, 2.4f, -0.45f, 0.0f, 0.05f));

		// 8 jointed basalt crab legs (4 per side)
		float[] zOffsets = {-4.0f, -1.2f, 1.6f, 4.4f};
		float[] yAngles = {0.48f, 0.16f, -0.18f, -0.52f};
		for (int i = 0; i < 4; i++) {
			PartDefinition rLeg = root.addOrReplaceChild("leg_r" + i, CubeListBuilder.create()
							.texOffs(0, 36).addBox(-5.0f, -1.0f, -1.0f, 5.0f, 2.0f, 2.0f),
					PartPose.offsetAndRotation(-4.0f, 19.5f, zOffsets[i], 0.0f, -yAngles[i], -0.22f));
			rLeg.addOrReplaceChild("foot", CubeListBuilder.create()
							.texOffs(0, 42).addBox(-1.0f, 0.0f, -1.0f, 2.0f, 5.0f, 2.0f),
					PartPose.offsetAndRotation(-4.5f, 0.2f, 0.0f, 0.0f, 0.0f, 0.28f));

			PartDefinition lLeg = root.addOrReplaceChild("leg_l" + i, CubeListBuilder.create()
							.texOffs(0, 36).mirror().addBox(0.0f, -1.0f, -1.0f, 5.0f, 2.0f, 2.0f),
					PartPose.offsetAndRotation(4.0f, 19.5f, zOffsets[i], 0.0f, yAngles[i], 0.22f));
			lLeg.addOrReplaceChild("foot", CubeListBuilder.create()
							.texOffs(0, 42).mirror().addBox(-1.0f, 0.0f, -1.0f, 2.0f, 5.0f, 2.0f),
					PartPose.offsetAndRotation(4.5f, 0.2f, 0.0f, 0.0f, 0.0f, -0.28f));
		}

		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(CrystalMiteRenderState state) {
		super.setupAnim(state);
		float walk = state.walkAnimationPos * 1.8f;
		float stride = Math.min(state.walkAnimationSpeed, 1.0f);
		float age = state.ageInTicks;

		head.yRot = state.yRot * Mth.DEG_TO_RAD * 0.45f;
		head.xRot = state.xRot * Mth.DEG_TO_RAD * 0.35f;
		antennaL.xRot = 0.45f + Mth.sin(age * 0.35f) * 0.14f;
		antennaR.xRot = 0.45f + Mth.cos(age * 0.35f) * 0.14f;

		float[] yAngles = {0.48f, 0.16f, -0.18f, -0.52f};
		for (int i = 0; i < 4; i++) {
			float phase = (i % 2 == 0) ? 0.0f : Mth.PI;
			float swing = Mth.cos(walk + phase) * 0.45f * stride;
			float lift = Math.abs(Mth.sin(walk + phase)) * 0.25f * stride;
			rightLegs[i].yRot = -yAngles[i] + swing;
			rightLegs[i].zRot = -0.22f - lift;
			leftLegs[i].yRot = yAngles[i] + swing;
			leftLegs[i].zRot = 0.22f + lift;
		}

		float lungePitch = state.lunging ? -0.28f : 0.0f;
		thorax.xRot = lungePitch + Mth.sin(walk * 2.0f) * 0.04f * stride;
		abdomen.xRot = -0.06f + Mth.cos(walk * 2.0f) * 0.05f * stride;
	}
}
