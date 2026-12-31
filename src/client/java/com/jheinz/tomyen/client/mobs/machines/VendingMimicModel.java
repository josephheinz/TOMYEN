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
 * Sculpted retro teal-and-cream Vending Mimic model: stationary disguised vending machine when dormant (folded pipe
 * legs, closed jaw), then hinges its upper jaw wide open exposing jagged metal teeth and glowing red interior eyes
 * while stubby pipe legs pop out to stomp after players!
 */
public class VendingMimicModel extends EntityModel<VendingMimicRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("vending_mimic"), "main");

	private final ModelPart body;
	private final ModelPart upperJaw;
	private final ModelPart mouthInterior;
	private final ModelPart lowerTeeth;
	private final ModelPart upperTeeth;
	private final ModelPart rightLeg;
	private final ModelPart leftLeg;

	public VendingMimicModel(ModelPart root) {
		super(root);
		body = root.getChild("body");
		ModelPart lower = body.getChild("lower_chassis");
		mouthInterior = lower.getChild("mouth_interior");
		lowerTeeth = lower.getChild("lower_teeth");
		upperJaw = body.getChild("upper_jaw");
		upperTeeth = upperJaw.getChild("upper_teeth");
		rightLeg = body.getChild("right_leg");
		leftLeg = body.getChild("left_leg");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(),
				PartPose.offset(0.0f, 24.0f, 0.0f));

		PartDefinition lower = body.addOrReplaceChild("lower_chassis", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-7.0f, -10.0f, -6.0f, 14.0f, 10.0f, 12.0f)
				.texOffs(0, 24).addBox(-5.0f, -5.5f, -6.5f, 10.0f, 4.0f, 1.0f),
				PartPose.ZERO);

		lower.addOrReplaceChild("lower_teeth", CubeListBuilder.create()
				.texOffs(0, 32).addBox(-6.0f, -12.0f, -5.5f, 12.0f, 2.0f, 10.0f),
				PartPose.ZERO);

		lower.addOrReplaceChild("mouth_interior", CubeListBuilder.create()
				.texOffs(46, 32).addBox(-5.0f, -15.0f, -4.0f, 10.0f, 6.0f, 8.0f),
				PartPose.ZERO);

		PartDefinition upperJaw = body.addOrReplaceChild("upper_jaw", CubeListBuilder.create()
				.texOffs(54, 0).addBox(-7.0f, -14.0f, -11.5f, 14.0f, 14.0f, 12.0f)
				.texOffs(84, 28).addBox(-6.0f, -13.0f, -12.2f, 12.0f, 12.0f, 1.0f),
				PartPose.offset(0.0f, -10.2f, 5.5f));

		upperJaw.addOrReplaceChild("upper_teeth", CubeListBuilder.create()
				.texOffs(0, 46).addBox(-6.0f, 0.0f, -11.0f, 12.0f, 2.0f, 10.0f),
				PartPose.ZERO);

		body.addOrReplaceChild("right_leg", CubeListBuilder.create()
				.texOffs(108, 0).addBox(-3.0f, -1.0f, -1.0f, 3.0f, 2.0f, 2.0f)
				.texOffs(108, 6).addBox(-3.5f, 0.0f, -1.0f, 2.0f, 6.0f, 2.0f)
				.texOffs(108, 16).addBox(-4.5f, 5.5f, -2.5f, 4.0f, 2.0f, 5.0f),
				PartPose.offset(-7.0f, -5.0f, 0.0f));

		body.addOrReplaceChild("left_leg", CubeListBuilder.create()
				.texOffs(108, 0).addBox(0.0f, -1.0f, -1.0f, 3.0f, 2.0f, 2.0f)
				.texOffs(108, 6).addBox(1.5f, 0.0f, -1.0f, 2.0f, 6.0f, 2.0f)
				.texOffs(108, 16).addBox(0.5f, 5.5f, -2.5f, 4.0f, 2.0f, 5.0f),
				PartPose.offset(7.0f, -5.0f, 0.0f));

		return LayerDefinition.create(mesh, 128, 128);
	}

	@Override
	public void setupAnim(VendingMimicRenderer.State state) {
		super.setupAnim(state);
		float open = state.openAmount;
		float age = state.ageInTicks;
		float amp = Math.min(1.0f, state.walkAnimationSpeed);
		float stride = state.walkAnimationPos * 0.85f;

		// Hide teeth & dark mouth interior completely when closed/dormant so disguise is spotless
		boolean exposed = open > 0.06f;
		mouthInterior.visible = exposed;
		lowerTeeth.visible = exposed;
		upperTeeth.visible = exposed;

		// Lift chassis onto its stubby pipe legs when awake
		float lift = open * 2.5f;
		float stompBob = Math.abs(Mth.sin(stride)) * 1.1f * amp * open;
		body.y = 24.0f - lift - stompBob;

		// Rumble shake when jammed!
		if (state.rumbling) {
			body.x = Mth.sin(age * 2.7f) * 0.7f;
			body.z = Mth.cos(age * 3.1f) * 0.5f;
			body.zRot = Mth.sin(age * 2.1f) * 0.06f;
		} else {
			body.x = 0.0f;
			body.z = 0.0f;
			body.zRot = Mth.sin(stride) * 0.09f * amp * open;
		}

		// Hinged upper jaw tilts wide open, snapping down when chomping!
		float biteSnap = state.biteTicks > 0 ? Mth.sin((state.biteTicks / 10.0f) * Mth.PI) * 0.48f : 0.0f;
		float chatter = state.hostile ? 0.07f * Mth.sin(age * 0.35f) : 0.0f;
		upperJaw.xRot = -(open * 0.62f + chatter) + biteSnap;

		// Stubby pipe legs fold away inside chassis when dormant and pop out when hostile!
		boolean legsOut = open > 0.12f;
		rightLeg.visible = legsOut;
		leftLeg.visible = legsOut;
		float legExtend = Mth.clamp((open - 0.12f) / 0.88f, 0.0f, 1.0f);
		rightLeg.x = -3.5f - 3.5f * legExtend;
		leftLeg.x = 3.5f + 3.5f * legExtend;
		rightLeg.xRot = Mth.cos(stride) * 0.65f * amp * legExtend;
		leftLeg.xRot = -Mth.cos(stride) * 0.65f * amp * legExtend;
	}
}
