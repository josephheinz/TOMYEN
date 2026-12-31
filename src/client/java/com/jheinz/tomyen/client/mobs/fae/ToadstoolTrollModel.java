package com.jheinz.tomyen.client.mobs.fae;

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
import com.jheinz.tomyen.mobs.fae.ToadstoolTroll;

/**
 * Toadstool Troll model: massive hunched Feywild brute made of mossy stone and gnarled fae-wood limbs,
 * crowned with a flat red-and-magenta glowing spotted Fae Mushroom cap on its head, 5 stemmed mushrooms
 * across its shoulders and back, mossy beard, tusks, and heavy hanging knuckle-dragging fists.
 */
public class ToadstoolTrollModel extends EntityModel<ToadstoolTrollRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("toadstool_troll"), "main");

	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart rightArm;
	private final ModelPart leftArm;
	private final ModelPart rightLeg;
	private final ModelPart leftLeg;

	public ToadstoolTrollModel(ModelPart root) {
		super(root);
		body = root.getChild("body");
		head = body.getChild("head");
		rightArm = body.getChild("right_arm");
		leftArm = body.getChild("left_arm");
		rightLeg = root.getChild("right_leg");
		leftLeg = root.getChild("left_leg");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		root.addOrReplaceChild("right_leg",
				CubeListBuilder.create()
						.texOffs(0, 0).addBox(-3.0f, 0.0f, -3.0f, 6.0f, 10.0f, 6.0f)
						.texOffs(26, 0).addBox(-3.5f, 10.0f, -4.5f, 7.0f, 3.0f, 8.0f),
				PartPose.offset(-5.5f, 11.0f, 1.0f));

		root.addOrReplaceChild("left_leg",
				CubeListBuilder.create()
						.texOffs(0, 0).mirror().addBox(-3.0f, 0.0f, -3.0f, 6.0f, 10.0f, 6.0f)
						.texOffs(26, 0).mirror().addBox(-3.5f, 10.0f, -4.5f, 7.0f, 3.0f, 8.0f),
				PartPose.offset(5.5f, 11.0f, 1.0f));

		PartDefinition pBody = root.addOrReplaceChild("body",
				CubeListBuilder.create()
						.texOffs(0, 18).addBox(-9.0f, -22.0f, -6.0f, 18.0f, 15.0f, 12.0f)
						.texOffs(0, 47).addBox(-7.0f, -7.0f, -5.0f, 14.0f, 8.0f, 10.0f)
						.texOffs(50, 47).addBox(-6.0f, -1.0f, -5.5f, 12.0f, 4.0f, 1.0f),
				PartPose.offsetAndRotation(0.0f, 11.0f, 1.0f, 0.14f, 0.0f, 0.0f));

		// Stemmed Fae Mushrooms growing across shoulders & upper back.
		pBody.addOrReplaceChild("shroom_center",
				CubeListBuilder.create()
						.texOffs(58, 0).addBox(-1.5f, -5.0f, -1.5f, 3.0f, 5.0f, 3.0f)
						.texOffs(72, 0).addBox(-4.0f, -8.0f, -4.0f, 8.0f, 3.0f, 8.0f),
				PartPose.offsetAndRotation(0.0f, -22.0f, 1.0f, -0.15f, 0.0f, 0.0f));

		pBody.addOrReplaceChild("shroom_left",
				CubeListBuilder.create()
						.texOffs(58, 9).addBox(-1.5f, -4.0f, -1.5f, 3.0f, 4.0f, 3.0f)
						.texOffs(72, 12).addBox(-3.5f, -7.0f, -3.5f, 7.0f, 3.0f, 7.0f),
				PartPose.offsetAndRotation(6.5f, -22.0f, 0.0f, -0.1f, 0.0f, 0.25f));

		pBody.addOrReplaceChild("shroom_right",
				CubeListBuilder.create()
						.texOffs(106, 0).addBox(-1.0f, -4.0f, -1.0f, 2.0f, 4.0f, 2.0f)
						.texOffs(102, 12).addBox(-3.0f, -6.5f, -3.0f, 6.0f, 3.0f, 6.0f),
				PartPose.offsetAndRotation(-6.5f, -22.0f, -0.5f, -0.1f, 0.0f, -0.25f));

		pBody.addOrReplaceChild("shroom_back_l",
				CubeListBuilder.create()
						.texOffs(116, 0).addBox(-1.0f, -3.0f, -1.0f, 2.0f, 3.0f, 2.0f)
						.texOffs(106, 23).addBox(-2.5f, -5.0f, -2.5f, 5.0f, 2.0f, 5.0f),
				PartPose.offsetAndRotation(9.5f, -19.0f, 2.0f, -0.15f, 0.0f, 0.45f));

		pBody.addOrReplaceChild("shroom_back_r",
				CubeListBuilder.create()
						.texOffs(116, 0).addBox(-1.0f, -3.0f, -1.0f, 2.0f, 3.0f, 2.0f)
						.texOffs(106, 23).addBox(-2.5f, -5.0f, -2.5f, 5.0f, 2.0f, 5.0f),
				PartPose.offsetAndRotation(-9.5f, -19.0f, 2.0f, -0.15f, 0.0f, -0.45f));

		// Head sunk low in front of broad shoulders, crowned with a flat spotted Fae Mushroom cap and mossy beard.
		pBody.addOrReplaceChild("head",
				CubeListBuilder.create()
						.texOffs(62, 24).addBox(-5.0f, -8.0f, -8.0f, 10.0f, 9.0f, 9.0f)
						.texOffs(78, 45).addBox(-5.0f, -6.0f, -9.0f, 10.0f, 2.0f, 1.0f)
						.texOffs(102, 32).addBox(-1.5f, -4.0f, -10.0f, 3.0f, 3.0f, 2.0f)
						.texOffs(114, 32).addBox(-3.0f, -2.0f, -9.0f, 1.0f, 2.0f, 1.0f)
						.texOffs(114, 32).addBox(2.0f, -2.0f, -9.0f, 1.0f, 2.0f, 1.0f)
						.texOffs(102, 38).addBox(-6.5f, -5.0f, -4.0f, 2.0f, 3.0f, 2.0f)
						.texOffs(102, 38).mirror().addBox(4.5f, -5.0f, -4.0f, 2.0f, 3.0f, 2.0f)
						.texOffs(62, 54).addBox(-4.5f, 0.0f, -9.0f, 9.0f, 4.0f, 2.0f)
						.texOffs(86, 54).addBox(-3.0f, 4.0f, -8.5f, 6.0f, 3.0f, 1.0f)
						// Flat red-magenta spotted mushroom cap directly on head.
						.texOffs(0, 68).addBox(-6.0f, -11.0f, -9.0f, 12.0f, 3.0f, 11.0f)
						.texOffs(48, 68).addBox(-5.0f, -12.0f, -8.0f, 10.0f, 1.0f, 9.0f),
				PartPose.offsetAndRotation(0.0f, -17.0f, -6.0f, -0.14f, 0.0f, 0.0f));

		pBody.addOrReplaceChild("right_arm",
				CubeListBuilder.create()
						.texOffs(0, 84).addBox(-3.5f, -3.0f, -3.5f, 7.0f, 13.0f, 7.0f)
						.texOffs(30, 84).addBox(-3.5f, 10.0f, -4.0f, 7.0f, 14.0f, 8.0f)
						.texOffs(62, 84).addBox(-5.0f, -1.0f, -2.0f, 3.0f, 3.0f, 4.0f)
						.texOffs(78, 84).addBox(-4.5f, 12.0f, -1.0f, 2.0f, 2.0f, 2.0f),
				PartPose.offsetAndRotation(-11.5f, -19.0f, -1.0f, -0.14f, 0.0f, 0.08f));

		pBody.addOrReplaceChild("left_arm",
				CubeListBuilder.create()
						.texOffs(0, 84).mirror().addBox(-3.5f, -3.0f, -3.5f, 7.0f, 13.0f, 7.0f)
						.texOffs(30, 84).mirror().addBox(-3.5f, 10.0f, -4.0f, 7.0f, 14.0f, 8.0f)
						.texOffs(62, 84).mirror().addBox(2.0f, -1.0f, -2.0f, 3.0f, 3.0f, 4.0f)
						.texOffs(78, 84).mirror().addBox(2.5f, 12.0f, -1.0f, 2.0f, 2.0f, 2.0f),
				PartPose.offsetAndRotation(11.5f, -19.0f, -1.0f, -0.14f, 0.0f, -0.08f));

		return LayerDefinition.create(mesh, 128, 128);
	}

	private static float smooth(float t) {
		t = Mth.clamp(t, 0.0f, 1.0f);
		return t * t * (3.0f - 2.0f * t);
	}

	@Override
	public void setupAnim(ToadstoolTrollRenderState state) {
		super.setupAnim(state);
		float amp = Math.min(1.0f, state.walkAnimationSpeed);
		float stride = state.walkAnimationPos * 0.55f;
		float s = Mth.sin(stride);
		float c = Mth.cos(stride);
		float age = state.ageInTicks;
		float breathe = Mth.sin(age * 0.06f);

		// Heavy lumbering gait.
		body.y += Math.abs(s) * 0.85f * amp;
		body.xRot += 0.02f * breathe;
		body.zRot += 0.06f * s * amp;
		body.yRot += 0.05f * s * amp;

		rightLeg.xRot += c * 0.6f * amp;
		leftLeg.xRot -= c * 0.6f * amp;

		rightArm.xRot += -c * 0.45f * amp;
		leftArm.xRot += c * 0.45f * amp;
		rightArm.zRot += 0.03f * breathe;
		leftArm.zRot -= 0.03f * breathe;

		float yaw = state.yRot * Mth.DEG_TO_RAD;
		float pitch = state.xRot * Mth.DEG_TO_RAD;
		head.yRot += yaw * 0.75f;
		head.xRot += pitch * 0.6f;

		float p = state.actionProgress;
		if (state.action == ToadstoolTroll.ACTION_MELEE_SLAM && p > 0.0f && p < 1.0f) {
			float armRot;
			float lean;
			if (p < 0.45f) {
				float k = smooth(p / 0.45f);
				armRot = -2.4f * k;
				lean = -0.18f * k;
			} else if (p < 0.65f) {
				float k = (p - 0.45f) / 0.2f;
				armRot = -2.4f + 3.0f * k * k;
				lean = -0.18f + 0.5f * k;
			} else {
				float k = smooth((p - 0.65f) / 0.35f);
				armRot = 0.6f * (1.0f - k);
				lean = 0.32f * (1.0f - k);
			}
			rightArm.xRot += armRot;
			leftArm.xRot += armRot * 0.35f;
			body.xRot += lean;
			body.yRot += lean * 0.5f;
		} else if (state.action == ToadstoolTroll.ACTION_SPORE_STOMP && p > 0.0f && p < 1.0f) {
			float armLift;
			float lean;
			float spread;
			if (p < 0.52f) {
				float k = smooth(p / 0.52f);
				armLift = -2.75f * k;
				lean = -0.25f * k;
				spread = 0.45f * k;
			} else if (p < 0.64f) {
				float k = (p - 0.52f) / 0.12f;
				armLift = -2.75f + 2.65f * k * k;
				lean = -0.25f + 0.7f * k;
				spread = 0.45f * (1.0f - k * 0.5f);
			} else {
				float k = smooth((p - 0.64f) / 0.36f);
				armLift = -0.1f * (1.0f - k);
				lean = 0.45f * (1.0f - k);
				spread = 0.22f * (1.0f - k);
			}
			rightArm.xRot += armLift;
			leftArm.xRot += armLift;
			rightArm.zRot += spread;
			leftArm.zRot -= spread;
			body.xRot += lean;
			head.xRot -= lean * 0.5f;
		}
	}
}
