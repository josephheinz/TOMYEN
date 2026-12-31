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
 * Sculpted mechanical scrap spider model for the Rust Crawler: copper/rust boxy head with glowing amber optic eye,
 * pinching mandibles, iron thorax, cage-like abdomen with 3 spinning brass gears, and 6 jointed arachnid legs.
 */
public class RustCrawlerModel extends EntityModel<RustCrawlerRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("rust_crawler"), "main");

	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart rightMandible;
	private final ModelPart leftMandible;
	private final ModelPart topGear;
	private final ModelPart rightGear;
	private final ModelPart leftGear;
	private final ModelPart[] rightLegs = new ModelPart[3];
	private final ModelPart[] leftLegs = new ModelPart[3];

	public RustCrawlerModel(ModelPart root) {
		super(root);
		body = root.getChild("body");
		head = body.getChild("head");
		rightMandible = head.getChild("right_mandible");
		leftMandible = head.getChild("left_mandible");
		ModelPart abdomen = body.getChild("abdomen");
		topGear = abdomen.getChild("top_gear");
		rightGear = abdomen.getChild("right_gear");
		leftGear = abdomen.getChild("left_gear");
		for (int i = 0; i < 3; i++) {
			rightLegs[i] = body.getChild("right_leg_" + i);
			leftLegs[i] = body.getChild("left_leg_" + i);
		}
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-3.0f, -2.0f, -3.0f, 6.0f, 4.0f, 5.0f),
				PartPose.offset(0.0f, 19.0f, 0.0f));

		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(24, 0).addBox(-3.0f, -3.0f, -6.0f, 6.0f, 5.0f, 6.0f)
				.texOffs(50, 0).addBox(-1.5f, -1.5f, -6.5f, 3.0f, 3.0f, 1.0f),
				PartPose.offset(0.0f, 0.0f, -3.0f));

		head.addOrReplaceChild("right_mandible", CubeListBuilder.create()
				.texOffs(50, 5).addBox(-1.0f, -1.0f, -3.0f, 2.0f, 2.0f, 3.0f),
				PartPose.offsetAndRotation(-2.0f, 1.2f, -5.5f, 0.15f, -0.25f, 0.0f));
		head.addOrReplaceChild("left_mandible", CubeListBuilder.create()
				.texOffs(50, 5).addBox(-1.0f, -1.0f, -3.0f, 2.0f, 2.0f, 3.0f),
				PartPose.offsetAndRotation(2.0f, 1.2f, -5.5f, 0.15f, 0.25f, 0.0f));

		PartDefinition abdomen = body.addOrReplaceChild("abdomen", CubeListBuilder.create()
				.texOffs(0, 12).addBox(-4.5f, -4.5f, 0.0f, 9.0f, 7.0f, 9.0f),
				PartPose.offset(0.0f, 0.0f, 2.0f));

		abdomen.addOrReplaceChild("top_gear", CubeListBuilder.create()
				.texOffs(38, 12).addBox(-3.0f, -1.0f, -1.0f, 6.0f, 1.0f, 2.0f)
				.texOffs(38, 16).addBox(-1.0f, -1.0f, -3.0f, 2.0f, 1.0f, 6.0f)
				.texOffs(55, 12).addBox(-1.0f, -1.5f, -1.0f, 2.0f, 1.0f, 2.0f),
				PartPose.offset(0.0f, -4.5f, 4.5f));

		abdomen.addOrReplaceChild("right_gear", CubeListBuilder.create()
				.texOffs(38, 24).addBox(-1.0f, -2.5f, -1.0f, 1.0f, 5.0f, 2.0f)
				.texOffs(46, 24).addBox(-1.0f, -1.0f, -2.5f, 1.0f, 2.0f, 5.0f),
				PartPose.offset(-4.5f, -1.0f, 4.5f));

		abdomen.addOrReplaceChild("left_gear", CubeListBuilder.create()
				.texOffs(38, 24).addBox(0.0f, -2.5f, -1.0f, 1.0f, 5.0f, 2.0f)
				.texOffs(46, 24).addBox(0.0f, -1.0f, -2.5f, 1.0f, 2.0f, 5.0f),
				PartPose.offset(4.5f, -1.0f, 4.5f));

		float[] legZ = {-2.2f, 0.5f, 3.2f};
		float[] legYaw = {0.42f, 0.0f, -0.45f};
		for (int i = 0; i < 3; i++) {
			PartDefinition rLeg = body.addOrReplaceChild("right_leg_" + i, CubeListBuilder.create()
					.texOffs(0, 30).addBox(-6.0f, -1.0f, -1.0f, 6.0f, 2.0f, 2.0f),
					PartPose.offsetAndRotation(-3.0f, 0.5f, legZ[i], 0.0f, -legYaw[i], 0.45f));
			rLeg.addOrReplaceChild("tibia", CubeListBuilder.create()
					.texOffs(18, 30).addBox(-1.0f, 0.0f, -1.0f, 2.0f, 7.0f, 2.0f),
					PartPose.offsetAndRotation(-5.5f, 0.0f, 0.0f, 0.0f, 0.0f, -0.78f));

			PartDefinition lLeg = body.addOrReplaceChild("left_leg_" + i, CubeListBuilder.create()
					.texOffs(0, 30).addBox(0.0f, -1.0f, -1.0f, 6.0f, 2.0f, 2.0f),
					PartPose.offsetAndRotation(3.0f, 0.5f, legZ[i], 0.0f, legYaw[i], -0.45f));
			lLeg.addOrReplaceChild("tibia", CubeListBuilder.create()
					.texOffs(18, 30).addBox(-1.0f, 0.0f, -1.0f, 2.0f, 7.0f, 2.0f),
					PartPose.offsetAndRotation(5.5f, 0.0f, 0.0f, 0.0f, 0.0f, 0.78f));
		}

		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(RustCrawlerRenderer.State state) {
		super.setupAnim(state);
		float age = state.ageInTicks;
		float amp = Math.min(1.0f, state.walkAnimationSpeed);
		float stride = state.walkAnimationPos * 1.15f;

		// Subtle mechanical chassis bob
		body.y = 19.0f + Mth.sin(stride * 2.0f) * 0.4f * amp;

		// Head tracking
		head.yRot = state.yRot * Mth.DEG_TO_RAD * 0.6f;
		head.xRot = state.xRot * Mth.DEG_TO_RAD * 0.5f;

		// Mandibles pinch inward when carrying loot, chatter slightly otherwise
		float pinch = state.carrying ? 0.32f : 0.06f * Mth.sin(age * 0.25f);
		rightMandible.yRot = -0.25f + pinch;
		leftMandible.yRot = 0.25f - pinch;

		// Continuously turning exposed brass gears (spin faster when scurrying)
		float gearSpin = age * (0.14f + 0.16f * amp);
		topGear.yRot = gearSpin;
		rightGear.xRot = -gearSpin * 1.25f;
		leftGear.xRot = gearSpin * 1.25f;

		// Alternating tripod arachnid gait for 6 legs
		float[] baseYaw = {0.42f, 0.0f, -0.45f};
		for (int i = 0; i < 3; i++) {
			float phaseR = stride + (i == 1 ? Mth.PI : 0.0f);
			float phaseL = stride + (i == 1 ? 0.0f : Mth.PI);
			rightLegs[i].yRot = -baseYaw[i] + Mth.cos(phaseR) * 0.38f * amp;
			rightLegs[i].zRot = 0.45f + Math.max(0.0f, Mth.sin(phaseR)) * 0.30f * amp;

			leftLegs[i].yRot = baseYaw[i] - Mth.cos(phaseL) * 0.38f * amp;
			leftLegs[i].zRot = -0.45f - Math.max(0.0f, Mth.sin(phaseL)) * 0.30f * amp;
		}
	}
}
