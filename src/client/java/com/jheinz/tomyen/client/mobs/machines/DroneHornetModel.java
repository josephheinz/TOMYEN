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
 * Sculpted yellow-and-black hazard-striped quadcopter wasp model for the Drone Hornet: striped elongated body,
 * boxy head with glowing red camera lens &amp; antennae, underslung brass BB blaster, tucked mechanical legs, and
 * 4 diagonal outrigger booms with animated spinning propellers.
 */
public class DroneHornetModel extends EntityModel<DroneHornetRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("drone_hornet"), "main");

	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart abdomen;
	private final ModelPart blaster;
	private final ModelPart propFL;
	private final ModelPart propFR;
	private final ModelPart propBL;
	private final ModelPart propBR;

	public DroneHornetModel(ModelPart root) {
		super(root);
		body = root.getChild("body");
		head = body.getChild("head");
		abdomen = body.getChild("abdomen");
		blaster = body.getChild("blaster");
		propFL = body.getChild("arm_fl").getChild("prop_fl");
		propFR = body.getChild("arm_fr").getChild("prop_fr");
		propBL = body.getChild("arm_bl").getChild("prop_bl");
		propBR = body.getChild("arm_br").getChild("prop_br");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-3.0f, -2.5f, -4.0f, 6.0f, 5.0f, 9.0f)
				// 4 tiny tucked mechanical legs underneath
				.texOffs(50, 12).addBox(-2.5f, 2.5f, -1.5f, 1.0f, 3.0f, 1.0f)
				.texOffs(50, 12).addBox(1.5f, 2.5f, -1.5f, 1.0f, 3.0f, 1.0f)
				.texOffs(50, 12).addBox(-2.2f, 2.5f, 1.5f, 1.0f, 3.0f, 1.0f)
				.texOffs(50, 12).addBox(1.2f, 2.5f, 1.5f, 1.0f, 3.0f, 1.0f),
				PartPose.offset(0.0f, 18.0f, 0.0f));

		PartDefinition abdomen = body.addOrReplaceChild("abdomen", CubeListBuilder.create()
				.texOffs(0, 16).addBox(-2.0f, -2.0f, 0.0f, 4.0f, 4.0f, 6.0f)
				.texOffs(22, 16).addBox(-1.0f, -1.0f, 6.0f, 2.0f, 2.0f, 2.0f),
				PartPose.offsetAndRotation(0.0f, -0.3f, 5.0f, -0.22f, 0.0f, 0.0f));
		// Suppress unused warning; abdomen is accessed by name in constructor.
		abdomen.getClass();

		body.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(32, 0).addBox(-2.5f, -2.5f, -5.0f, 5.0f, 5.0f, 5.0f)
				.texOffs(54, 0).addBox(-1.5f, -1.5f, -5.5f, 3.0f, 3.0f, 1.0f)
				.texOffs(54, 6).addBox(-2.0f, -5.0f, -4.0f, 1.0f, 3.0f, 1.0f)
				.texOffs(54, 6).addBox(1.0f, -5.0f, -4.0f, 1.0f, 3.0f, 1.0f),
				PartPose.offset(0.0f, 0.0f, -4.0f));

		body.addOrReplaceChild("blaster", CubeListBuilder.create()
				.texOffs(32, 12).addBox(-1.0f, 0.0f, -6.0f, 2.0f, 2.0f, 6.0f),
				PartPose.offset(0.0f, 2.3f, -2.0f));

		addRotorArm(body, "arm_fl", "prop_fl", 2.5f, -1.5f, -2.5f, 0.65f);
		addRotorArm(body, "arm_fr", "prop_fr", -2.5f, -1.5f, -2.5f, Mth.PI - 0.65f);
		addRotorArm(body, "arm_bl", "prop_bl", 2.5f, -1.5f, 2.5f, -0.65f);
		addRotorArm(body, "arm_br", "prop_br", -2.5f, -1.5f, 2.5f, -(Mth.PI - 0.65f));

		return LayerDefinition.create(mesh, 64, 64);
	}

	private static void addRotorArm(PartDefinition body, String armName, String propName, float x, float y, float z, float yaw) {
		PartDefinition arm = body.addOrReplaceChild(armName, CubeListBuilder.create()
				.texOffs(0, 28).addBox(0.0f, -0.5f, -0.5f, 7.0f, 1.0f, 1.0f)
				.texOffs(18, 28).addBox(6.0f, -1.5f, -1.0f, 2.0f, 2.0f, 2.0f),
				PartPose.offsetAndRotation(x, y, z, 0.0f, yaw, 0.0f));

		arm.addOrReplaceChild(propName, CubeListBuilder.create()
				.texOffs(0, 34).addBox(-3.5f, -0.5f, -0.5f, 7.0f, 1.0f, 1.0f)
				.texOffs(0, 38).addBox(-0.5f, -0.5f, -3.5f, 1.0f, 1.0f, 7.0f),
				PartPose.offset(7.0f, -1.8f, 0.0f));
	}

	@Override
	public void setupAnim(DroneHornetRenderer.State state) {
		super.setupAnim(state);
		float age = state.ageInTicks;

		// Hover bob & banking tilt
		body.y = 18.0f + Mth.sin(age * 0.25f) * 1.1f;
		body.xRot = 0.08f + Mth.sin(age * 0.17f) * 0.05f;
		body.zRot = Mth.cos(age * 0.19f) * 0.06f;

		head.yRot = state.yRot * Mth.DEG_TO_RAD * 0.5f;
		head.xRot = state.xRot * Mth.DEG_TO_RAD * 0.5f;

		abdomen.xRot = -0.22f + Mth.sin(age * 0.25f - 0.6f) * 0.08f;

		// Blaster kickback when firing BBs
		blaster.z = -2.0f + (state.fireRecoil > 0 ? state.fireRecoil * 0.35f : 0.0f);

		// Fast counter-rotating quadcopter blades
		float spin = age * 1.55f;
		propFL.yRot = spin;
		propFR.yRot = -spin;
		propBL.yRot = -spin;
		propBR.yRot = spin;
	}
}
