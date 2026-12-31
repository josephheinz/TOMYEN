package com.jheinz.tomyen.client.boss.scrap;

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
import com.jheinz.tomyen.boss.scrap.ScrapKing;

/**
 * Custom 3D voxel model for <b>The Scrap King</b> (~2.6 blocks tall): hulking iron-golem-like automaton with
 * asymmetric oxidized-copper &amp; rusted-iron pauldrons, glowing furnace grate belly, back exhaust stack,
 * caged iron visor head topped by a rusted-brass gear &amp; wrench crown, and a giant riveted scrap mallet in its
 * right hand. UV layout strictly matches {@code tools/sprites/build_scrap_king_tex.py} (128&times;128).
 */
public class ScrapKingModel extends EntityModel<ScrapKingRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("scrap_king"), "main");

	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart rightArm;
	private final ModelPart mallet;
	private final ModelPart leftArm;
	private final ModelPart rightLeg;
	private final ModelPart leftLeg;

	public ScrapKingModel(ModelPart root) {
		super(root);
		this.body = root.getChild("body");
		this.head = body.getChild("head");
		this.rightArm = body.getChild("right_arm");
		this.mallet = rightArm.getChild("mallet");
		this.leftArm = body.getChild("left_arm");
		this.rightLeg = root.getChild("right_leg");
		this.leftLeg = root.getChild("left_leg");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition pBody = root.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(58, 0).addBox(-6.0f, -4.0f, -4.0f, 12.0f, 4.0f, 8.0f)
				.texOffs(0, 0).addBox(-9.0f, -17.0f, -5.5f, 18.0f, 13.0f, 11.0f)
				.texOffs(98, 0).addBox(-5.0f, -12.5f, -7.25f, 10.0f, 7.0f, 2.0f)
				.texOffs(58, 12).addBox(-5.5f, -13.5f, -7.75f, 11.0f, 1.0f, 3.0f)
				.texOffs(58, 12).addBox(-5.5f, -5.5f, -7.75f, 11.0f, 1.0f, 3.0f)
				.texOffs(122, 0).addBox(-3.75f, -12.5f, -8.25f, 1.0f, 7.0f, 1.0f)
				.texOffs(122, 0).addBox(-1.5f, -12.5f, -8.25f, 1.0f, 7.0f, 1.0f)
				.texOffs(122, 0).addBox(0.5f, -12.5f, -8.25f, 1.0f, 7.0f, 1.0f)
				.texOffs(122, 0).addBox(2.75f, -12.5f, -8.25f, 1.0f, 7.0f, 1.0f)
				.texOffs(112, 12).addBox(-7.75f, -16.25f, -6.25f, 3.0f, 3.0f, 1.0f)
				.texOffs(112, 12).addBox(4.75f, -16.25f, -6.25f, 3.0f, 3.0f, 1.0f)
				.texOffs(84, 24).addBox(2.5f, -15.5f, 5.0f, 4.0f, 6.0f, 3.0f)
				.texOffs(98, 24).addBox(3.5f, -22.5f, 5.5f, 2.0f, 7.0f, 2.0f)
				.texOffs(106, 24).addBox(3.0f, -24.0f, 6.0f, 3.0f, 2.0f, 3.0f),
				PartPose.offset(0.0f, 12.0f, 0.0f));

		PartDefinition pHead = pBody.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(0, 24).addBox(-5.0f, -9.0f, -5.0f, 10.0f, 9.0f, 10.0f)
				.texOffs(58, 16).addBox(-5.5f, -8.75f, -5.75f, 11.0f, 2.0f, 1.0f)
				.texOffs(86, 12).addBox(-3.0f, -3.75f, -5.75f, 6.0f, 4.0f, 1.0f)
				.texOffs(40, 24).addBox(-5.5f, -12.0f, -5.5f, 11.0f, 3.0f, 11.0f)
				.texOffs(100, 12).addBox(-2.5f, -14.5f, -6.25f, 5.0f, 5.0f, 1.0f)
				.texOffs(118, 24).addBox(-5.25f, -14.25f, -5.25f, 2.0f, 3.0f, 1.0f)
				.texOffs(118, 24).addBox(3.25f, -14.25f, -5.25f, 2.0f, 3.0f, 1.0f)
				.texOffs(118, 24).addBox(-4.5f, -14.25f, 4.25f, 2.0f, 3.0f, 1.0f)
				.texOffs(118, 24).addBox(2.5f, -14.25f, 4.25f, 2.0f, 3.0f, 1.0f),
				PartPose.offset(0.0f, -17.0f, -0.5f));

		pHead.addOrReplaceChild("crown_wrench", CubeListBuilder.create()
				.texOffs(120, 12).addBox(-0.5f, -3.0f, -0.5f, 1.0f, 3.0f, 1.0f)
				.texOffs(82, 18).addBox(-1.5f, -5.0f, -0.75f, 3.0f, 2.0f, 1.0f)
				.texOffs(90, 18).addBox(-1.5f, -6.0f, -0.5f, 1.0f, 1.0f, 1.0f)
				.texOffs(90, 18).addBox(0.5f, -6.0f, -0.5f, 1.0f, 1.0f, 1.0f),
				PartPose.offsetAndRotation(4.5f, -10.5f, -2.0f, 0.0f, 0.0f, 0.52f));

		PartDefinition pRightArm = pBody.addOrReplaceChild("right_arm", CubeListBuilder.create()
				.texOffs(0, 44).addBox(-3.75f, -3.75f, -4.0f, 7.0f, 7.0f, 8.0f)
				.texOffs(70, 44).addBox(-2.5f, 3.0f, -2.5f, 5.0f, 7.0f, 5.0f)
				.texOffs(90, 44).addBox(-3.0f, 9.5f, -3.0f, 6.0f, 8.0f, 6.0f)
				.texOffs(0, 60).addBox(-2.5f, 17.0f, -2.5f, 5.0f, 5.0f, 5.0f),
				PartPose.offsetAndRotation(-12.5f, -14.0f, 0.0f, 0.0f, 0.0f, 0.08f));

		pRightArm.addOrReplaceChild("mallet", CubeListBuilder.create()
				.texOffs(0, 74).addBox(-1.0f, -1.0f, -13.5f, 2.0f, 2.0f, 16.0f)
				.texOffs(36, 74).addBox(-1.5f, -1.5f, 2.0f, 3.0f, 3.0f, 2.0f)
				.texOffs(46, 74).addBox(-3.5f, -4.5f, -17.5f, 7.0f, 9.0f, 7.0f)
				.texOffs(74, 74).addBox(-4.0f, -6.0f, -18.0f, 8.0f, 2.0f, 8.0f)
				.texOffs(74, 74).addBox(-4.0f, 4.0f, -18.0f, 8.0f, 2.0f, 8.0f),
				PartPose.offsetAndRotation(0.0f, 19.5f, 0.0f, -0.36f, 0.0f, 0.0f));

		pBody.addOrReplaceChild("left_arm", CubeListBuilder.create()
				.texOffs(30, 44).addBox(-3.25f, -3.5f, -3.5f, 7.0f, 7.0f, 7.0f)
				.texOffs(58, 44).addBox(3.5f, -2.0f, -2.0f, 2.0f, 4.0f, 4.0f)
				.texOffs(70, 44).addBox(-2.5f, 3.0f, -2.5f, 5.0f, 7.0f, 5.0f)
				.texOffs(90, 44).addBox(-3.0f, 9.5f, -3.0f, 6.0f, 8.0f, 6.0f)
				.texOffs(0, 60).addBox(-2.5f, 17.0f, -2.5f, 5.0f, 5.0f, 5.0f),
				PartPose.offsetAndRotation(12.5f, -14.0f, 0.0f, 0.0f, 0.0f, -0.08f));

		root.addOrReplaceChild("right_leg", CubeListBuilder.create()
				.texOffs(20, 60).addBox(-3.0f, 0.0f, -3.0f, 6.0f, 6.0f, 6.0f)
				.texOffs(70, 60).addBox(-2.0f, 4.0f, -3.75f, 4.0f, 3.0f, 1.0f)
				.texOffs(44, 60).addBox(-3.0f, 6.0f, -4.0f, 6.0f, 6.0f, 7.0f),
				PartPose.offset(-5.0f, 12.0f, 0.0f));

		root.addOrReplaceChild("left_leg", CubeListBuilder.create()
				.texOffs(20, 60).addBox(-3.0f, 0.0f, -3.0f, 6.0f, 6.0f, 6.0f)
				.texOffs(70, 60).addBox(-2.0f, 4.0f, -3.75f, 4.0f, 3.0f, 1.0f)
				.texOffs(44, 60).addBox(-3.0f, 6.0f, -4.0f, 6.0f, 6.0f, 7.0f),
				PartPose.offset(5.0f, 12.0f, 0.0f));

		return LayerDefinition.create(mesh, 128, 128);
	}

	private static float smooth(float t) {
		t = Mth.clamp(t, 0.0f, 1.0f);
		return t * t * (3.0f - 2.0f * t);
	}

	@Override
	public void setupAnim(ScrapKingRenderState state) {
		super.setupAnim(state);

		float walkAmp = Math.min(1.0f, state.walkAnimationSpeed);
		float stride = state.walkAnimationPos * 0.52f;
		float s = Mth.sin(stride);
		float c = Mth.cos(stride);
		float age = state.ageInTicks;
		float breathe = Mth.sin(age * 0.08f);

		// Heavy metallic gait & idle furnace hum
		body.y += Math.abs(s) * 0.7f * walkAmp;
		body.xRot += 0.02f * breathe;
		body.zRot += 0.055f * s * walkAmp;
		rightLeg.xRot += c * 0.52f * walkAmp;
		leftLeg.xRot -= c * 0.52f * walkAmp;
		rightArm.xRot += -c * 0.34f * walkAmp;
		leftArm.xRot += c * 0.42f * walkAmp;
		rightArm.zRot += 0.02f * breathe;
		leftArm.zRot -= 0.02f * breathe;

		// Head look
		head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * Mth.DEG_TO_RAD * 0.75f;
		head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Mth.DEG_TO_RAD * 0.65f;

		float t = state.animTicks;
		switch (state.attackState) {
			case ScrapKing.STATE_MALLET_SMASH -> animateMalletSmash(t);
			case ScrapKing.STATE_CINDER_LOB -> animateCinderLob(t);
			case ScrapKing.STATE_SCRAP_SPIN_WINDUP -> animateSpinWindup(t);
			case ScrapKing.STATE_SCRAP_SPIN -> animateSpinActive(t);
			case ScrapKing.STATE_DIZZY -> animateDizzy(t);
			default -> {
			}
		}
	}

	private void animateMalletSmash(float t) {
		if (t < ScrapKing.SMASH_WINDUP_TICKS) {
			// Slow readable 16-tick overhead lift
			float k = smooth(t / ScrapKing.SMASH_WINDUP_TICKS);
			body.xRot -= 0.24f * k;
			body.yRot += 0.25f * k;
			rightArm.xRot -= 2.45f * k;
			rightArm.zRot += 0.16f * k;
			mallet.xRot -= 0.35f * k;
			leftArm.xRot += 0.35f * k;
			leftArm.zRot -= 0.25f * k;
		} else if (t < ScrapKing.SMASH_WINDUP_TICKS + 4.0f) {
			// Rapid heavy slam down
			float k = Mth.clamp((t - ScrapKing.SMASH_WINDUP_TICKS) / 4.0f, 0.0f, 1.0f);
			float k2 = k * k;
			body.xRot += -0.24f + 0.56f * k2;
			body.yRot += 0.25f - 0.52f * k2;
			rightArm.xRot += -2.45f + 2.95f * k2;
			rightArm.zRot += 0.16f * (1.0f - k);
			mallet.xRot += -0.35f + 0.85f * k2;
			leftArm.xRot += 0.35f - 0.55f * k2;
		} else {
			// Heavy recovery back to neutral
			float k = smooth((t - (ScrapKing.SMASH_WINDUP_TICKS + 4.0f)) / 8.0f);
			float inv = 1.0f - k;
			body.xRot += 0.32f * inv;
			body.yRot -= 0.27f * inv;
			rightArm.xRot += 0.50f * inv;
			mallet.xRot += 0.50f * inv;
			leftArm.xRot -= 0.20f * inv;
		}
	}

	private void animateCinderLob(float t) {
		if (t < ScrapKing.CINDER_WINDUP_TICKS) {
			// Lean back & spread arms to expose the blazing furnace belly
			float k = smooth(t / ScrapKing.CINDER_WINDUP_TICKS);
			float shudder = Mth.sin(t * 1.4f) * 0.03f * k;
			body.xRot -= 0.26f * k;
			body.zRot += shudder;
			head.xRot -= 0.22f * k;
			rightArm.xRot += 0.28f * k;
			rightArm.zRot += 0.55f * k;
			leftArm.xRot += 0.28f * k;
			leftArm.zRot -= 0.55f * k;
		} else {
			// Forward furnace spit recoil & settle
			float k = smooth((t - ScrapKing.CINDER_WINDUP_TICKS) / (ScrapKing.CINDER_TOTAL_TICKS - ScrapKing.CINDER_WINDUP_TICKS));
			float recoil = (1.0f - k) * Mth.sin(k * Mth.PI);
			body.xRot += -0.26f * (1.0f - k) + 0.32f * recoil;
			rightArm.zRot += 0.55f * (1.0f - k);
			leftArm.zRot -= 0.55f * (1.0f - k);
		}
	}

	private void animateSpinWindup(float t) {
		float k = smooth(t / ScrapKing.SPIN_WINDUP_TICKS);
		float vib = Mth.sin(t * 2.1f) * 0.05f * k;
		body.y += 1.2f * k;
		body.xRot += 0.14f * k;
		body.yRot -= 0.75f * k + vib;
		rightArm.xRot -= 1.35f * k;
		rightArm.zRot += 0.95f * k;
		mallet.xRot += 0.45f * k;
		leftArm.xRot -= 0.45f * k;
		leftArm.zRot -= 0.85f * k;
	}

	private void animateSpinActive(float t) {
		float p = Mth.clamp(t / ScrapKing.SPIN_ACTIVE_TICKS, 0.0f, 1.0f);
		// Two full 360-degree torso spins swinging the outstretched mallet!
		body.y += 1.0f;
		body.xRot += 0.12f;
		body.yRot = -0.75f + p * Mth.TWO_PI * 2.0f;
		rightArm.xRot = -1.45f;
		rightArm.zRot = 1.22f;
		mallet.xRot = 0.25f;
		leftArm.xRot = -0.45f;
		leftArm.zRot = -1.05f;
	}

	private void animateDizzy(float t) {
		float p = Mth.clamp(t / ScrapKing.DIZZY_TICKS, 0.0f, 1.0f);
		float env = smooth(Math.min(p * 5.0f, (1.0f - p) * 4.0f));
		body.y += 1.4f * env;
		body.xRot += 0.26f * env;
		body.zRot += Mth.sin(t * 0.45f) * 0.16f * env;
		head.xRot += 0.28f * env;
		head.yRot += Mth.cos(t * 0.52f) * 0.45f * env;
		head.zRot += Mth.sin(t * 0.52f) * 0.28f * env;
		rightArm.xRot += 0.35f * env;
		rightArm.zRot += 0.18f * env;
		leftArm.xRot += 0.35f * env;
		leftArm.zRot -= 0.18f * env;
	}
}
