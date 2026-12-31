package com.jheinz.tomyen.client.boss.drake;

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
import com.jheinz.tomyen.boss.drake.AncientCinderDrake;

/**
 * Articulated quadruped dragon model for the {@link AncientCinderDrake} (128x128 UV atlas built by
 * {@code tools/sprites/build_cinder_drake_tex.py}).
 *
 * <p>Features an armored torso with molten belly keel and pale bone dorsal ridge spikes, articulated neck and sculpted
 * horned head with opening lower jaw, two-joint sweeping wings with bone thumb-claws, a 3-segment swaying tail, and
 * four three-clawed reptilian legs.
 */
public class AncientCinderDrakeModel extends EntityModel<AncientCinderDrakeRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("ancient_cinder_drake"), "main");

	private final ModelPart body;
	private final ModelPart neck;
	private final ModelPart head;
	private final ModelPart jaw;
	private final ModelPart leftWing;
	private final ModelPart leftWingTip;
	private final ModelPart rightWing;
	private final ModelPart rightWingTip;
	private final ModelPart tail1;
	private final ModelPart tail2;
	private final ModelPart tail3;
	private final ModelPart frontLeftLeg;
	private final ModelPart frontRightLeg;
	private final ModelPart backLeftLeg;
	private final ModelPart backRightLeg;

	public AncientCinderDrakeModel(ModelPart root) {
		super(root);
		body = root.getChild("body");
		neck = body.getChild("neck");
		head = neck.getChild("head");
		jaw = head.getChild("jaw");
		leftWing = body.getChild("left_wing");
		leftWingTip = leftWing.getChild("left_wing_tip");
		rightWing = body.getChild("right_wing");
		rightWingTip = rightWing.getChild("right_wing_tip");
		tail1 = body.getChild("tail1");
		tail2 = tail1.getChild("tail2");
		tail3 = tail2.getChild("tail3");
		frontLeftLeg = root.getChild("front_left_leg");
		frontRightLeg = root.getChild("front_right_leg");
		backLeftLeg = root.getChild("back_left_leg");
		backRightLeg = root.getChild("back_right_leg");
	}

	/**
	 * Builds the 128x128 dragon mesh. Every {@code texOffs(u, v)} strictly matches the verified non-overlapping atlas
	 * in {@code tools/sprites/build_cinder_drake_tex.py}.
	 */
	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// --- Torso (chest, abdomen, molten belly keel, dorsal bone ridge spikes) ---
		PartDefinition pBody = root.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-7.0f, -6.0f, -12.0f, 14.0f, 12.0f, 12.0f)
				.texOffs(52, 0).addBox(-6.0f, -5.0f, 0.0f, 12.0f, 10.0f, 12.0f)
				.texOffs(0, 24).addBox(-5.0f, 4.0f, -10.0f, 10.0f, 3.0f, 18.0f)
				.texOffs(104, 42).addBox(-1.0f, -10.0f, -10.0f, 2.0f, 4.0f, 3.0f)
				.texOffs(104, 42).addBox(-1.0f, -9.0f, -5.0f, 2.0f, 4.0f, 3.0f)
				.texOffs(114, 42).addBox(-1.0f, -8.0f, 0.0f, 2.0f, 3.0f, 3.0f)
				.texOffs(114, 42).addBox(-1.0f, -8.0f, 5.0f, 2.0f, 3.0f, 3.0f),
				PartPose.offsetAndRotation(0.0f, 6.0f, 0.0f, -0.06f, 0.0f, 0.0f));

		// --- Articulated Neck ---
		PartDefinition pNeck = pBody.addOrReplaceChild("neck", CubeListBuilder.create()
				.texOffs(56, 22).addBox(-4.5f, -4.5f, -10.0f, 9.0f, 9.0f, 11.0f)
				.texOffs(104, 42).addBox(-1.0f, -8.0f, -4.0f, 2.0f, 4.0f, 3.0f)
				.texOffs(114, 42).addBox(-1.0f, -7.0f, -8.0f, 2.0f, 3.0f, 3.0f),
				PartPose.offsetAndRotation(0.0f, -2.0f, -10.5f, -0.32f, 0.0f, 0.0f));

		// --- Sculpted Head, Snout, Brow Ridges, Swept Bone Horns & Articulated Jaw ---
		PartDefinition pHead = pNeck.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(0, 45).addBox(-5.0f, -5.0f, -7.0f, 10.0f, 7.0f, 8.0f)
				.texOffs(36, 45).addBox(-4.0f, -3.0f, -15.0f, 8.0f, 5.0f, 8.0f)
				.texOffs(104, 54).addBox(-3.5f, -4.0f, -14.5f, 2.0f, 1.0f, 2.0f)
				.texOffs(104, 54).addBox(1.5f, -4.0f, -14.5f, 2.0f, 1.0f, 2.0f)
				.texOffs(98, 67).addBox(-5.2f, -5.2f, -6.5f, 2.0f, 2.0f, 4.0f)
				.texOffs(98, 67).addBox(3.2f, -5.2f, -6.5f, 2.0f, 2.0f, 4.0f),
				PartPose.offsetAndRotation(0.0f, -2.5f, -10.0f, 0.18f, 0.0f, 0.0f));

		pHead.addOrReplaceChild("jaw", CubeListBuilder.create()
				.texOffs(68, 42).addBox(-3.5f, 0.0f, -11.0f, 7.0f, 3.0f, 11.0f)
				.texOffs(112, 54).addBox(-3.0f, -1.5f, -10.5f, 1.0f, 2.0f, 1.0f)
				.texOffs(112, 54).addBox(2.0f, -1.5f, -10.5f, 1.0f, 2.0f, 1.0f),
				PartPose.offsetAndRotation(0.0f, 2.0f, -3.0f, 0.16f, 0.0f, 0.0f));

		pHead.addOrReplaceChild("left_horn", CubeListBuilder.create()
				.texOffs(100, 23).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 6.0f)
				.texOffs(100, 31).addBox(-1.0f, -2.0f, 5.0f, 2.0f, 2.0f, 5.0f),
				PartPose.offsetAndRotation(3.5f, -4.5f, -2.0f, 0.55f, 0.28f, 0.18f));
		pHead.addOrReplaceChild("right_horn", CubeListBuilder.create()
				.texOffs(100, 23).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 6.0f)
				.texOffs(100, 31).addBox(-1.0f, -2.0f, 5.0f, 2.0f, 2.0f, 5.0f),
				PartPose.offsetAndRotation(-3.5f, -4.5f, -2.0f, 0.55f, -0.28f, -0.18f));
		pHead.addOrReplaceChild("left_cheek_horn", CubeListBuilder.create()
				.texOffs(100, 31).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 5.0f),
				PartPose.offsetAndRotation(4.5f, -1.0f, -1.5f, 0.18f, 0.42f, 0.12f));
		pHead.addOrReplaceChild("right_cheek_horn", CubeListBuilder.create()
				.texOffs(100, 31).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 5.0f),
				PartPose.offsetAndRotation(-4.5f, -1.0f, -1.5f, 0.18f, -0.42f, -0.12f));

		// --- Wide Swept Draconic Wings (inner spar + bone claw + fiery veined membrane + outer wing tip) ---
		PartDefinition pLeftWing = pBody.addOrReplaceChild("left_wing", CubeListBuilder.create()
				.texOffs(56, 75).addBox(0.0f, -2.0f, -2.0f, 15.0f, 3.0f, 3.0f)
				.texOffs(104, 49).addBox(13.0f, -5.0f, -2.5f, 2.0f, 3.0f, 2.0f)
				.texOffs(0, 77).addBox(0.0f, -1.0f, 1.0f, 15.0f, 1.0f, 13.0f),
				PartPose.offsetAndRotation(6.0f, -5.0f, -7.0f, 0.25f, -0.35f, -0.68f));
		pLeftWing.addOrReplaceChild("left_wing_tip", CubeListBuilder.create()
				.texOffs(56, 81).addBox(0.0f, -1.0f, -1.0f, 16.0f, 2.0f, 2.0f)
				.texOffs(0, 91).addBox(0.0f, 0.0f, 1.0f, 16.0f, 1.0f, 12.0f),
				PartPose.offsetAndRotation(15.0f, -1.0f, -1.0f, 0.0f, -0.22f, 0.35f));

		PartDefinition pRightWing = pBody.addOrReplaceChild("right_wing", CubeListBuilder.create()
				.texOffs(56, 75).addBox(-15.0f, -2.0f, -2.0f, 15.0f, 3.0f, 3.0f)
				.texOffs(104, 49).addBox(-15.0f, -5.0f, -2.5f, 2.0f, 3.0f, 2.0f)
				.texOffs(0, 77).addBox(-15.0f, -1.0f, 1.0f, 15.0f, 1.0f, 13.0f),
				PartPose.offsetAndRotation(-6.0f, -5.0f, -7.0f, 0.25f, 0.35f, 0.68f));
		pRightWing.addOrReplaceChild("right_wing_tip", CubeListBuilder.create()
				.texOffs(56, 81).addBox(-16.0f, -1.0f, -1.0f, 16.0f, 2.0f, 2.0f)
				.texOffs(0, 91).addBox(-16.0f, 0.0f, 1.0f, 16.0f, 1.0f, 12.0f),
				PartPose.offsetAndRotation(-15.0f, -1.0f, -1.0f, 0.0f, 0.22f, -0.35f));

		// --- 3-Segment Articulated Armored Tail ---
		PartDefinition pTail1 = pBody.addOrReplaceChild("tail1", CubeListBuilder.create()
				.texOffs(0, 60).addBox(-4.5f, -3.5f, 0.0f, 9.0f, 7.0f, 10.0f)
				.texOffs(104, 42).addBox(-1.0f, -7.0f, 1.0f, 2.0f, 4.0f, 3.0f)
				.texOffs(114, 42).addBox(-1.0f, -6.0f, 6.0f, 2.0f, 3.0f, 3.0f),
				PartPose.offsetAndRotation(0.0f, -1.0f, 11.0f, -0.18f, 0.0f, 0.0f));
		PartDefinition pTail2 = pTail1.addOrReplaceChild("tail2", CubeListBuilder.create()
				.texOffs(38, 60).addBox(-3.5f, -2.5f, 0.0f, 7.0f, 5.0f, 10.0f)
				.texOffs(114, 42).addBox(-1.0f, -5.5f, 1.0f, 2.0f, 3.0f, 3.0f)
				.texOffs(104, 49).addBox(-1.0f, -5.0f, 6.0f, 2.0f, 3.0f, 2.0f),
				PartPose.offsetAndRotation(0.0f, 0.0f, 9.0f, 0.14f, 0.0f, 0.0f));
		pTail2.addOrReplaceChild("tail3", CubeListBuilder.create()
				.texOffs(72, 56).addBox(-2.0f, -1.5f, 0.0f, 4.0f, 3.0f, 9.0f)
				.texOffs(98, 57).addBox(-1.0f, -4.5f, 2.0f, 2.0f, 4.0f, 6.0f),
				PartPose.offsetAndRotation(0.0f, 0.0f, 9.0f, 0.22f, 0.0f, 0.0f));

		// --- Four Clawed Reptilian Legs ---
		addLeg(root, "front_left_leg", 7.5f, 8.0f, -8.0f, 56, 85, 6.0f, -0.05f);
		addLeg(root, "front_right_leg", -7.5f, 8.0f, -8.0f, 56, 85, 6.0f, 0.05f);
		addLeg(root, "back_left_leg", 6.8f, 8.0f, 7.0f, 78, 85, 7.0f, -0.04f);
		addLeg(root, "back_right_leg", -6.8f, 8.0f, 7.0f, 78, 85, 7.0f, 0.04f);

		return LayerDefinition.create(mesh, 128, 128);
	}

	private static void addLeg(PartDefinition root, String name, float px, float py, float pz,
			int upperU, int upperV, float upperDepth, float zSplay) {
		root.addOrReplaceChild(name, CubeListBuilder.create()
				.texOffs(upperU, upperV).addBox(-2.5f, -2.0f, -3.0f, 5.0f, 9.0f, upperDepth)
				.texOffs(100, 0).addBox(-2.0f, 6.0f, -2.5f, 4.0f, 8.0f, 5.0f)
				.texOffs(100, 13).addBox(-3.0f, 13.0f, -5.0f, 6.0f, 3.0f, 7.0f)
				.texOffs(112, 49).addBox(-2.8f, 14.0f, -7.5f, 1.0f, 2.0f, 3.0f)
				.texOffs(112, 49).addBox(-0.5f, 14.0f, -8.0f, 1.0f, 2.0f, 3.0f)
				.texOffs(112, 49).addBox(1.8f, 14.0f, -7.5f, 1.0f, 2.0f, 3.0f),
				PartPose.offsetAndRotation(px, py, pz, 0.0f, 0.0f, zSplay));
	}

	private static float smoothstep(float t) {
		t = Mth.clamp(t, 0.0f, 1.0f);
		return t * t * (3.0f - 2.0f * t);
	}

	@Override
	public void setupAnim(AncientCinderDrakeRenderState state) {
		super.setupAnim(state);

		float age = state.ageInTicks;
		float walkPos = state.walkAnimationPos * 0.55f;
		float walkSpeed = Math.min(1.0f, state.walkAnimationSpeed);
		float groundFactor = 1.0f - state.hoverBlend;
		float breathe = Mth.sin(age * 0.09f);
		float rageSpeed = state.enraged ? 1.35f : 1.0f;

		// --- Base Walk Cycle & Breathing ---
		float stride = Mth.cos(walkPos) * 0.58f * walkSpeed * groundFactor;
		frontLeftLeg.xRot += stride;
		backRightLeg.xRot += stride;
		frontRightLeg.xRot -= stride;
		backLeftLeg.xRot -= stride;

		// Legs tuck slightly back when airborne/hovering
		float airTuck = state.hoverBlend * 0.45f;
		frontLeftLeg.xRot += airTuck;
		frontRightLeg.xRot += airTuck;
		backLeftLeg.xRot += airTuck * 1.15f;
		backRightLeg.xRot += airTuck * 1.15f;

		// Subtle torso bob during stride & breathing
		body.y += Math.abs(Mth.sin(walkPos)) * 0.9f * walkSpeed * groundFactor + breathe * 0.35f;
		body.xRot += breathe * 0.025f;

		// Head tracking
		float headYaw = Mth.clamp(state.yRot * Mth.DEG_TO_RAD, -0.75f, 0.75f);
		float headPitch = Mth.clamp(state.xRot * Mth.DEG_TO_RAD, -0.55f, 0.55f);
		neck.yRot += headYaw * 0.45f;
		head.yRot += headYaw * 0.55f;
		neck.xRot += headPitch * 0.35f + breathe * 0.03f;
		head.xRot += headPitch * 0.55f;
		jaw.xRot += 0.06f * (breathe * 0.5f + 0.5f) + (state.enraged ? 0.08f : 0.0f);

		// Idle / walking wing poise & gentle menacing flare
		float idleFlap = Mth.sin(age * 0.11f * rageSpeed) * (0.10f + 0.08f * walkSpeed);
		leftWing.zRot += idleFlap;
		rightWing.zRot -= idleFlap;
		leftWingTip.zRot += Mth.sin(age * 0.11f * rageSpeed - 0.6f) * 0.14f;
		rightWingTip.zRot -= Mth.sin(age * 0.11f * rageSpeed - 0.6f) * 0.14f;

		// Sinusoidal articulated 3-segment tail sway
		float tailPhase = age * 0.12f * rageSpeed + walkPos * 0.5f;
		tail1.yRot += Mth.sin(tailPhase) * 0.18f;
		tail2.yRot += Mth.sin(tailPhase - 0.7f) * 0.24f;
		tail3.yRot += Mth.sin(tailPhase - 1.4f) * 0.30f;
		tail1.xRot += breathe * 0.04f;
		tail2.xRot += Mth.cos(tailPhase) * 0.05f;

		// --- Action-Specific Attack Animations ---
		float t = state.animTicks;
		switch (state.action) {
			case AncientCinderDrake.ACTION_JAW_SNAP -> animateJawSnap(t);
			case AncientCinderDrake.ACTION_TAIL_SWEEP -> animateTailSweep(t);
			case AncientCinderDrake.ACTION_BREATH_CHARGE -> animateBreathCharge(t, age);
			case AncientCinderDrake.ACTION_BREATH_FIRE -> animateBreathFire(t, age);
			case AncientCinderDrake.ACTION_DIVE_HOVER -> animateDiveHover(t, age);
			case AncientCinderDrake.ACTION_DIVE_SLAM -> animateDiveSlam(t);
			default -> {
				// Idle/approach uses base poses above.
			}
		}
	}

	private void animateJawSnap(float t) {
		float p = Mth.clamp(t / AncientCinderDrake.JAW_SNAP_TICKS, 0.0f, 1.0f);
		if (p < 0.48f) {
			// Telegraph: rear back slightly and open jaw wide!
			float k = smoothstep(p / 0.48f);
			neck.xRot -= 0.25f * k;
			head.xRot -= 0.12f * k;
			jaw.xRot += 0.68f * k;
			leftWing.zRot -= 0.28f * k;
			rightWing.zRot += 0.28f * k;
		} else if (p < 0.64f) {
			// Snap shut! Lunge neck forward violently
			float k = (p - 0.48f) / 0.16f;
			neck.xRot += -0.25f + 0.65f * k;
			head.xRot += -0.12f + 0.26f * k;
			jaw.xRot += 0.68f * (1.0f - k) - 0.14f * k;
			body.xRot += 0.14f * k;
		} else {
			// Recover
			float k = 1.0f - smoothstep((p - 0.64f) / 0.36f);
			neck.xRot += 0.40f * k;
			head.xRot += 0.14f * k;
			body.xRot += 0.14f * k;
		}
	}

	private void animateTailSweep(float t) {
		float p = Mth.clamp(t / AncientCinderDrake.TAIL_SWEEP_TICKS, 0.0f, 1.0f);
		if (p < 0.42f) {
			// Coil body and tail to the right
			float k = smoothstep(p / 0.42f);
			body.yRot += 0.45f * k;
			tail1.yRot += 0.65f * k;
			tail2.yRot += 0.72f * k;
			tail3.yRot += 0.78f * k;
			leftWing.zRot -= 0.32f * k;
			rightWing.zRot += 0.32f * k;
		} else if (p < 0.72f) {
			// Whip through a huge sweeping arc!
			float k = smoothstep((p - 0.42f) / 0.30f);
			float swing = Mth.lerp(k, 1.0f, -1.25f);
			body.yRot += 0.45f * swing;
			tail1.yRot += 0.85f * swing;
			tail2.yRot += 0.95f * swing;
			tail3.yRot += 1.05f * swing;
			tail1.xRot += 0.18f;
		} else {
			// Recover
			float k = 1.0f - smoothstep((p - 0.72f) / 0.28f);
			body.yRot -= 0.56f * k;
			tail1.yRot -= 1.05f * k;
			tail2.yRot -= 1.18f * k;
			tail3.yRot -= 1.30f * k;
		}
	}

	private void animateBreathCharge(float t, float age) {
		// 20-tick telegraph: rear neck high back, open jaw wide, flare wings dramatically!
		float k = smoothstep(Mth.clamp(t / AncientCinderDrake.BREATH_CHARGE_TICKS, 0.0f, 1.0f));
		body.xRot -= 0.16f * k;
		neck.xRot -= 0.52f * k;
		head.xRot -= 0.25f * k;
		head.zRot += Mth.sin(age * 1.4f) * 0.06f * k;
		jaw.xRot += 0.72f * k;
		leftWing.zRot -= 0.55f * k;
		rightWing.zRot += 0.55f * k;
		leftWing.yRot -= 0.25f * k;
		rightWing.yRot += 0.25f * k;
	}

	private void animateBreathFire(float t, float age) {
		// Sweep head & neck across a blazing arc while jaw stays open
		float p = Mth.clamp(t / AncientCinderDrake.BREATH_FIRE_TICKS, 0.0f, 1.0f);
		float env = smoothstep(Math.min(1.0f, p * 5.0f)) * (1.0f - smoothstep(Math.max(0.0f, (p - 0.8f) * 5.0f)));
		float sweep = (p - 0.5f) * 0.95f;
		body.xRot += 0.08f * env;
		neck.xRot += 0.14f * env;
		neck.yRot += sweep * 0.55f * env;
		head.yRot += sweep * 0.65f * env;
		jaw.xRot += (0.62f + 0.10f * Mth.sin(age * 1.6f)) * env;
		leftWing.zRot -= 0.45f * env;
		rightWing.zRot += 0.45f * env;
	}

	private void animateDiveHover(float t, float age) {
		// Violent dragon wingbeats while hovering ~4 blocks up!
		float beat = Mth.sin(age * 0.78f);
		float tipLag = Mth.sin(age * 0.78f - 0.9f);
		body.xRot -= 0.22f;
		body.y += beat * 1.8f;
		neck.xRot += 0.22f;
		head.xRot += 0.20f;
		jaw.xRot += 0.45f;

		leftWing.zRot = -0.35f + beat * 0.82f;
		rightWing.zRot = 0.35f - beat * 0.82f;
		leftWing.yRot = -0.25f;
		rightWing.yRot = 0.25f;
		leftWingTip.zRot = 0.35f + tipLag * 0.65f;
		rightWingTip.zRot = -0.35f - tipLag * 0.65f;

		tail1.xRot -= 0.28f;
		tail2.xRot -= 0.18f;
	}

	private void animateDiveSlam(float t) {
		float p = Mth.clamp(t / 18.0f, 0.0f, 1.0f);
		if (p < 0.65f) {
			// Nose-first fiery dive!
			float k = smoothstep(p / 0.45f);
			body.xRot += 0.52f * k;
			neck.xRot += 0.28f * k;
			jaw.xRot += 0.55f * k;
			// Sweep wings tight back like a diving falcon/dragon
			leftWing.yRot = -0.85f * k;
			rightWing.yRot = 0.85f * k;
			leftWing.zRot = -0.95f * k;
			rightWing.zRot = 0.95f * k;
		} else {
			// Crater impact slam & flare recovery!
			float k = 1.0f - smoothstep((p - 0.65f) / 0.35f);
			body.y += 3.0f * k;
			body.xRot += 0.22f * k;
			leftWing.zRot -= 0.65f * k;
			rightWing.zRot += 0.65f * k;
			jaw.xRot += 0.45f * k;
		}
	}
}
