package com.jheinz.tomyen.client.boss.slag;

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
import com.jheinz.tomyen.boss.slag.SlagColossus;

/**
 * Custom hunched oil-shale &amp; volcanic slag cave golem model for {@link SlagColossus} (~2.5 blocks tall).
 *
 * <p>Every {@code texOffs(u, v)} and box size matches {@code tools/sprites/build_slag_colossus_tex.py}
 * inside a 128&times;128 texture atlas with unique non-overlapping UVs per limb.
 */
public class SlagColossusModel extends EntityModel<SlagColossusRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("slag_colossus"), "main");

	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart rightArm;
	private final ModelPart rightForearm;
	private final ModelPart leftArm;
	private final ModelPart leftForearm;
	private final ModelPart rightLeg;
	private final ModelPart leftLeg;

	public SlagColossusModel(ModelPart root) {
		super(root);
		this.body = root.getChild("body");
		this.head = this.body.getChild("head");
		this.rightArm = this.body.getChild("right_arm");
		this.rightForearm = this.rightArm.getChild("right_forearm");
		this.leftArm = this.body.getChild("left_arm");
		this.leftForearm = this.leftArm.getChild("left_forearm");
		this.rightLeg = root.getChild("right_leg");
		this.leftLeg = root.getChild("left_leg");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// Massive hunched torso + waist + upper back ridge (~2.5 blocks tall total with legs)
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
						.texOffs(0, 0).addBox(-11.0f, -25.0f, -8.0f, 22.0f, 18.0f, 16.0f)
						.texOffs(0, 34).addBox(-9.0f, -27.0f, -5.0f, 18.0f, 2.0f, 12.0f)
						.texOffs(0, 48).addBox(-9.0f, -7.0f, -6.0f, 18.0f, 8.0f, 12.0f),
				PartPose.offsetAndRotation(0.0f, 10.0f, 1.0f, 0.09f, 0.0f, 0.0f));

		// Recessed boxy face jutting forward from the upper-front chest
		body.addOrReplaceChild("head", CubeListBuilder.create()
						.texOffs(76, 0).addBox(-5.0f, -5.0f, -4.0f, 10.0f, 10.0f, 6.0f),
				PartPose.offsetAndRotation(0.0f, -18.5f, -8.0f, -0.09f, 0.0f, 0.0f));

		// Massive right arm: glossy black crude-oil shoulder cap + shale upper arm + giant club forearm/fist
		PartDefinition rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
						.texOffs(76, 16).addBox(-5.0f, -6.5f, -5.5f, 10.0f, 5.0f, 11.0f)
						.texOffs(60, 48).addBox(-4.5f, -1.5f, -4.5f, 9.0f, 14.0f, 9.0f),
				PartPose.offsetAndRotation(-15.5f, -19.25f, -1.0f, -0.14f, 0.0f, 0.08f));
		rightArm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
						.texOffs(36, 71).addBox(-5.0f, 0.0f, -5.5f, 10.0f, 18.0f, 11.0f),
				PartPose.offsetAndRotation(0.0f, 12.0f, 0.0f, -0.24f, 0.0f, -0.04f));

		// Massive left arm: glossy black crude-oil shoulder cap + shale upper arm + giant club forearm/fist
		PartDefinition leftArm = body.addOrReplaceChild("left_arm", CubeListBuilder.create()
						.texOffs(76, 32).addBox(-5.0f, -6.5f, -5.5f, 10.0f, 5.0f, 11.0f)
						.texOffs(0, 68).addBox(-4.5f, -1.5f, -4.5f, 9.0f, 14.0f, 9.0f),
				PartPose.offsetAndRotation(15.5f, -19.25f, -1.0f, -0.14f, 0.0f, -0.08f));
		leftArm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
						.texOffs(78, 71).addBox(-5.0f, 0.0f, -5.5f, 10.0f, 18.0f, 11.0f),
				PartPose.offsetAndRotation(0.0f, 12.0f, 0.0f, -0.24f, 0.0f, 0.04f));

		// Wide sturdy shale legs (feet planted flush at Y=24)
		root.addOrReplaceChild("right_leg", CubeListBuilder.create()
						.texOffs(96, 48).addBox(-4.0f, 0.0f, -4.0f, 8.0f, 7.0f, 8.0f)
						.texOffs(0, 106).addBox(-4.5f, 7.0f, -4.5f, 9.0f, 7.0f, 9.0f),
				PartPose.offset(-6.5f, 10.0f, 1.0f));

		root.addOrReplaceChild("left_leg", CubeListBuilder.create()
						.texOffs(0, 91).addBox(-4.0f, 0.0f, -4.0f, 8.0f, 7.0f, 8.0f)
						.texOffs(36, 100).addBox(-4.5f, 7.0f, -4.5f, 9.0f, 7.0f, 9.0f),
				PartPose.offset(6.5f, 10.0f, 1.0f));

		return LayerDefinition.create(mesh, 128, 128);
	}

	private static float smooth(float t) {
		t = Mth.clamp(t, 0.0f, 1.0f);
		return t * t * (3.0f - 2.0f * t);
	}

	@Override
	public void setupAnim(SlagColossusRenderState state) {
		super.setupAnim(state);

		float age = state.ageInTicks;
		float walkSpeed = Math.min(1.0f, state.walkAnimationSpeed);
		float stride = state.walkAnimationPos * 0.55f;
		float s = Mth.sin(stride);
		float c = Mth.cos(stride);
		float breathe = Mth.sin(age * 0.07f);

		// Heavy cave-golem lumbering walk + idle rumble
		body.y += Math.abs(s) * 0.9f * walkSpeed;
		body.xRot += 0.02f * breathe + (state.surged ? 0.14f : 0.0f);
		body.yRot += 0.06f * s * walkSpeed;
		body.zRot += 0.055f * s * walkSpeed;

		rightLeg.xRot += c * 0.58f * walkSpeed;
		leftLeg.xRot -= c * 0.58f * walkSpeed;

		rightArm.xRot += -c * 0.48f * walkSpeed;
		leftArm.xRot += c * 0.48f * walkSpeed;
		rightArm.zRot += 0.03f * breathe;
		leftArm.zRot -= 0.03f * breathe;
		rightForearm.xRot += -Math.max(0.0f, -c) * 0.22f * walkSpeed;
		leftForearm.xRot += -Math.max(0.0f, c) * 0.22f * walkSpeed;

		// Subtle head tracking
		head.yRot += Mth.clamp(state.yRot, -35.0f, 35.0f) * Mth.DEG_TO_RAD * 0.7f;
		head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Mth.DEG_TO_RAD * 0.6f;

		// Readable synced attack telegraphs!
		float t = state.animTicks;
		switch (state.attackState) {
			case SlagColossus.STATE_MELEE -> animateMelee(t);
			case SlagColossus.STATE_SEISMIC_SLAM -> animateSeismicSlam(t, age);
			case SlagColossus.STATE_OIL_TOSS -> animateOilToss(t);
			case SlagColossus.STATE_OVERPRESSURE -> animateOverpressure(t, age);
			default -> {
				if (state.surged) {
					// Aggressive hunched forward stomp during Phase 2 speed surge
					rightArm.zRot += 0.12f;
					leftArm.zRot -= 0.12f;
				}
			}
		}
	}

	private void animateMelee(float t) {
		float p = Mth.clamp(t / SlagColossus.MELEE_TICKS, 0.0f, 1.0f);
		float swing;
		float twist;
		float lean;
		if (p < 0.45f) {
			float k = smooth(p / 0.45f);
			swing = -1.9f * k;
			twist = -0.32f * k;
			lean = -0.1f * k;
		} else if (p < 0.65f) {
			float k = (p - 0.45f) / 0.20f;
			swing = -1.9f + 2.5f * k * k;
			twist = -0.32f + 0.64f * k;
			lean = -0.1f + 0.34f * k;
		} else {
			float k = smooth((p - 0.65f) / 0.35f);
			swing = 0.6f * (1.0f - k);
			twist = 0.32f * (1.0f - k);
			lean = 0.24f * (1.0f - k);
		}
		rightArm.xRot += swing;
		rightForearm.xRot += swing * 0.22f;
		body.yRot += twist;
		body.xRot += lean;
	}

	private void animateSeismicSlam(float t, float age) {
		float lift;
		float lean;
		float elbow;
		float shake = 0.0f;
		if (t < SlagColossus.SLAM_WINDUP_TICKS) {
			// 20 ticks: raise BOTH giant club fists high overhead with trembling intensity
			float k = smooth(t / SlagColossus.SLAM_WINDUP_TICKS);
			lift = -2.65f * k;
			lean = -0.24f * k;
			elbow = -0.35f * k;
			shake = 0.045f * k * Mth.sin(age * 2.2f);
		} else if (t < SlagColossus.SLAM_WINDUP_TICKS + 4.0f) {
			// Violent downward ground slam!
			float k = (t - SlagColossus.SLAM_WINDUP_TICKS) / 4.0f;
			lift = -2.65f + 2.55f * k * k;
			lean = -0.24f + 0.68f * k;
			elbow = -0.35f + 0.50f * k;
		} else {
			// Heavy recovery back to stance
			float k = smooth((t - (SlagColossus.SLAM_WINDUP_TICKS + 4.0f)) / 8.0f);
			lift = -0.10f * (1.0f - k);
			lean = 0.44f * (1.0f - k);
			elbow = 0.15f * (1.0f - k);
		}

		body.xRot += lean;
		body.y += Math.max(0.0f, lean) * 4.5f;
		body.zRot += shake;

		rightArm.xRot += lift;
		leftArm.xRot += lift;
		rightArm.zRot += 0.22f * Math.abs(lift / 2.65f) + shake;
		leftArm.zRot -= 0.22f * Math.abs(lift / 2.65f) - shake;
		rightForearm.xRot += elbow;
		leftForearm.xRot += elbow;
	}

	private void animateOilToss(float t) {
		float arm;
		float twist;
		float lean;
		if (t < SlagColossus.TOSS_RELEASE_TICK) {
			float k = smooth(t / SlagColossus.TOSS_RELEASE_TICK);
			arm = -2.3f * k;
			twist = -0.4f * k;
			lean = -0.14f * k;
		} else if (t < SlagColossus.TOSS_RELEASE_TICK + 4.0f) {
			float k = (t - SlagColossus.TOSS_RELEASE_TICK) / 4.0f;
			arm = -2.3f + 2.1f * k;
			twist = -0.4f + 0.72f * k;
			lean = -0.14f + 0.32f * k;
		} else {
			float k = smooth((t - (SlagColossus.TOSS_RELEASE_TICK + 4.0f)) / 6.0f);
			arm = -0.2f * (1.0f - k);
			twist = 0.32f * (1.0f - k);
			lean = 0.18f * (1.0f - k);
		}
		rightArm.xRot += arm;
		rightArm.zRot += 0.18f * Math.abs(arm / 2.3f);
		body.yRot += twist;
		body.xRot += lean;
	}

	private void animateOverpressure(float t, float age) {
		if (t < SlagColossus.OVERPRESSURE_CHARGE_TICKS) {
			// 24 ticks: hunch deeply inward and vibrate violently as molten core goes white-hot!
			float k = smooth(t / SlagColossus.OVERPRESSURE_CHARGE_TICKS);
			float tremble = 0.08f * k * Mth.sin(age * 3.1f);
			body.xRot += 0.32f * k;
			body.y += 2.2f * k;
			body.zRot += tremble;
			head.xRot += 0.25f * k;
			rightArm.xRot += -0.65f * k;
			leftArm.xRot += -0.65f * k;
			rightArm.zRot += -0.28f * k + tremble;
			leftArm.zRot += 0.28f * k - tremble;
			rightForearm.xRot += -0.65f * k;
			leftForearm.xRot += -0.65f * k;
		} else {
			// Explosive radial ember vent — fling chest up and giant arms wide open!
			float p = (t - SlagColossus.OVERPRESSURE_CHARGE_TICKS)
					/ (SlagColossus.OVERPRESSURE_TOTAL_TICKS - SlagColossus.OVERPRESSURE_CHARGE_TICKS);
			float env = (p < 0.25f) ? (p / 0.25f) : (1.0f - smooth((p - 0.25f) / 0.75f));
			body.xRot -= 0.28f * env;
			head.xRot -= 0.35f * env;
			rightArm.xRot -= 0.9f * env;
			leftArm.xRot -= 0.9f * env;
			rightArm.zRot += 0.85f * env;
			leftArm.zRot -= 0.85f * env;
		}
	}
}
