package com.jheinz.tomyen.client.boss.overlord;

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
import com.jheinz.tomyen.boss.overlord.SkullcraneOverlord;

/**
 * Custom voxel model for the <b>Skullcrane Overlord</b> (~2.6 blocks tall):
 * <ul>
 *   <li>Twin heavy caterpillar treads with drive rollers and oxidized copper suspension struts;</li>
 *   <li>Armored lower chassis and bronze swivel waist turret;</li>
 *   <li>Bulky riveted steel upper torso dominated by a sculpted metal skull faceplate with hollow left socket and
 *       glowing crimson cybernetic right optic eye;</li>
 *   <li>Rotating glowing amber warning beacon centered on the roof, flanked by twin smoking iron exhaust stacks;</li>
 *   <li>Symmetrical yellow-and-steel articulated industrial servo-claw arms ending in twin animated C-pincers.</li>
 * </ul>
 * Every {@code texOffs(u, v)} matches {@code tools/sprites/build_overlord_tex.py} 1-to-1 on the 128x128 atlas.
 */
public class SkullcraneOverlordModel extends EntityModel<SkullcraneOverlordRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("skullcrane_overlord"), "main");

	private final ModelPart leftTread;
	private final ModelPart rightTread;
	private final ModelPart chassisBase;
	private final ModelPart torso;
	private final ModelPart beaconRotor;
	private final ModelPart rightArm;
	private final ModelPart rightForearm;
	private final ModelPart rightOuterPincer;
	private final ModelPart rightInnerPincer;
	private final ModelPart leftArm;
	private final ModelPart leftForearm;
	private final ModelPart leftOuterPincer;
	private final ModelPart leftInnerPincer;

	public SkullcraneOverlordModel(ModelPart root) {
		super(root);
		leftTread = root.getChild("left_tread");
		rightTread = root.getChild("right_tread");
		chassisBase = root.getChild("chassis_base");
		torso = chassisBase.getChild("torso");
		beaconRotor = torso.getChild("beacon_rotor");

		rightArm = torso.getChild("right_arm");
		rightForearm = rightArm.getChild("right_forearm");
		rightOuterPincer = rightForearm.getChild("outer_pincer");
		rightInnerPincer = rightForearm.getChild("inner_pincer");

		leftArm = torso.getChild("left_arm");
		leftForearm = leftArm.getChild("left_forearm");
		leftOuterPincer = leftForearm.getChild("outer_pincer");
		leftInnerPincer = leftForearm.getChild("inner_pincer");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// Twin caterpillar treads resting on ground (y = 24)
		root.addOrReplaceChild("left_tread", CubeListBuilder.create()
				.texOffs(0, 32).addBox(-3.5f, -9.0f, -10.0f, 7.0f, 9.0f, 20.0f)
				.texOffs(54, 32).addBox(-3.0f, -7.5f, -12.0f, 6.0f, 6.0f, 3.0f)
				.texOffs(54, 32).addBox(-3.0f, -7.5f, 9.0f, 6.0f, 6.0f, 3.0f)
				.texOffs(54, 41).addBox(-4.5f, -7.5f, -7.0f, 2.0f, 6.0f, 14.0f),
				PartPose.offset(9.5f, 24.0f, 0.0f));

		root.addOrReplaceChild("right_tread", CubeListBuilder.create()
				.texOffs(0, 32).addBox(-3.5f, -9.0f, -10.0f, 7.0f, 9.0f, 20.0f)
				.texOffs(54, 32).addBox(-3.0f, -7.5f, -12.0f, 6.0f, 6.0f, 3.0f)
				.texOffs(54, 32).addBox(-3.0f, -7.5f, 9.0f, 6.0f, 6.0f, 3.0f)
				.texOffs(54, 41).addBox(2.5f, -7.5f, -7.0f, 2.0f, 6.0f, 14.0f),
				PartPose.offset(-9.5f, 24.0f, 0.0f));

		// Armored pelvis / axle bridge + copper waist swivel column
		PartDefinition base = root.addOrReplaceChild("chassis_base", CubeListBuilder.create()
				.texOffs(0, 61).addBox(-6.0f, -3.0f, -6.0f, 12.0f, 6.0f, 12.0f)
				.texOffs(48, 61).addBox(-5.0f, -8.0f, -5.0f, 10.0f, 5.0f, 10.0f),
				PartPose.offset(0.0f, 18.0f, 0.0f));

		// Upper industrial steel chassis + bolted sculpted metal skull faceplate + twin exhaust stacks + back core
		PartDefinition torso = base.addOrReplaceChild("torso", CubeListBuilder.create()
				// Main grey-steel industrial chassis
				.texOffs(0, 0).addBox(-10.0f, -18.0f, -7.0f, 20.0f, 18.0f, 14.0f)
				// Rear battery/cooling core pack
				.texOffs(0, 93).addBox(-7.0f, -15.0f, 7.0f, 14.0f, 12.0f, 4.0f)
				// Sculpted metal skull faceplate: cranium, brow ridge, cheeks, jaw teeth, protruding crimson right optic
				.texOffs(68, 0).addBox(-7.0f, -16.5f, -10.5f, 14.0f, 10.0f, 4.0f)
				.texOffs(68, 14).addBox(-8.0f, -16.0f, -11.5f, 16.0f, 2.0f, 2.0f)
				.texOffs(68, 18).addBox(-5.0f, -6.5f, -10.5f, 10.0f, 5.0f, 4.0f)
				.texOffs(96, 18).addBox(-8.5f, -10.5f, -9.5f, 3.0f, 4.0f, 3.0f)
				.texOffs(96, 18).addBox(5.5f, -10.5f, -9.5f, 3.0f, 4.0f, 3.0f)
				.texOffs(108, 18).addBox(2.0f, -13.5f, -11.5f, 3.0f, 3.0f, 2.0f)
				// Centered roof beacon pedestal
				.texOffs(104, 24).addBox(-3.0f, -20.0f, -3.0f, 6.0f, 2.0f, 6.0f)
				// Twin rear-top smoking iron exhaust stacks
				.texOffs(88, 32).addBox(-9.5f, -25.0f, 3.5f, 3.0f, 8.0f, 3.0f)
				.texOffs(100, 32).addBox(-10.0f, -27.0f, 3.0f, 4.0f, 2.0f, 4.0f)
				.texOffs(88, 32).addBox(6.5f, -25.0f, 3.5f, 3.0f, 8.0f, 3.0f)
				.texOffs(100, 32).addBox(6.0f, -27.0f, 3.0f, 4.0f, 2.0f, 4.0f),
				PartPose.offset(0.0f, -8.0f, 0.0f));

		// Rotating glowing amber warning beacon centered on roof
		torso.addOrReplaceChild("beacon_rotor", CubeListBuilder.create()
				.texOffs(104, 0).addBox(-2.5f, -6.0f, -2.5f, 5.0f, 6.0f, 5.0f)
				.texOffs(64, 79).addBox(-2.0f, -7.0f, -2.0f, 4.0f, 1.0f, 4.0f),
				PartPose.offset(0.0f, -20.0f, 0.0f));

		// Symmetrical heavy yellow-and-steel articulated industrial servo-claw arms
		buildServoArm(torso, "right_arm", "right_forearm", -10.5f, -1.0f);
		buildServoArm(torso, "left_arm", "left_forearm", 10.5f, 1.0f);

		return LayerDefinition.create(mesh, 128, 128);
	}

	private static void buildServoArm(PartDefinition torso, String armName, String forearmName, float pivotX, float sideSign) {
		float shoulderX = sideSign < 0 ? -7.0f : 0.0f;
		float flangeX = sideSign < 0 ? -8.0f : 6.0f;
		float upperArmX = sideSign < 0 ? -5.5f : 1.5f;
		float elbowX = sideSign < 0 ? -3.5f : 3.5f;

		PartDefinition arm = torso.addOrReplaceChild(armName, CubeListBuilder.create()
				.texOffs(88, 43).addBox(shoulderX, -4.0f, -4.5f, 7.0f, 8.0f, 9.0f)
				.texOffs(36, 93).addBox(flangeX, -1.0f, -3.5f, 2.0f, 5.0f, 7.0f)
				.texOffs(88, 60).addBox(upperArmX, 4.0f, -2.0f, 4.0f, 7.0f, 4.0f),
				PartPose.offsetAndRotation(pivotX, -13.0f, -0.5f, -0.18f, 0.0f, sideSign * -0.16f));

		PartDefinition forearm = arm.addOrReplaceChild(forearmName, CubeListBuilder.create()
				.texOffs(0, 79).addBox(-3.0f, 0.0f, -3.0f, 6.0f, 8.0f, 6.0f)
				.texOffs(24, 79).addBox(-2.5f, 7.5f, -2.5f, 5.0f, 3.0f, 5.0f),
				PartPose.offsetAndRotation(elbowX, 10.5f, 0.0f, -0.45f, 0.0f, 0.0f));

		// Twin C-shaped industrial pincers (outer & inner jaw)
		PartDefinition outerPincer = forearm.addOrReplaceChild("outer_pincer", CubeListBuilder.create()
				.texOffs(44, 79).addBox(-1.0f, 0.0f, -1.5f, 2.0f, 5.0f, 3.0f),
				PartPose.offsetAndRotation(sideSign * 2.0f, 9.8f, 0.0f, 0.0f, 0.0f, sideSign * -0.42f));
		outerPincer.addOrReplaceChild("tip", CubeListBuilder.create()
				.texOffs(54, 79).addBox(-1.0f, 0.0f, -1.5f, 2.0f, 5.0f, 3.0f),
				PartPose.offsetAndRotation(0.0f, 4.5f, 0.0f, 0.0f, 0.0f, sideSign * 0.78f));

		PartDefinition innerPincer = forearm.addOrReplaceChild("inner_pincer", CubeListBuilder.create()
				.texOffs(44, 79).addBox(-1.0f, 0.0f, -1.5f, 2.0f, 5.0f, 3.0f),
				PartPose.offsetAndRotation(sideSign * -2.0f, 9.8f, 0.0f, 0.0f, 0.0f, sideSign * 0.42f));
		innerPincer.addOrReplaceChild("tip", CubeListBuilder.create()
				.texOffs(54, 79).addBox(-1.0f, 0.0f, -1.5f, 2.0f, 5.0f, 3.0f),
				PartPose.offsetAndRotation(0.0f, 4.5f, 0.0f, 0.0f, 0.0f, sideSign * -0.78f));
	}

	private static float smooth(float t) {
		t = Mth.clamp(t, 0.0f, 1.0f);
		return t * t * (3.0f - 2.0f * t);
	}

	@Override
	public void setupAnim(SkullcraneOverlordRenderState state) {
		super.setupAnim(state);
		float age = state.ageInTicks;
		float moveAmp = Math.min(1.0f, state.walkAnimationSpeed);
		float treadPhase = state.treadScroll;

		// Continuous rotating amber industrial warning beacon (spins faster in Phase 2 & blazingly fast during Overdrive!)
		float spinSpeed = state.attackState == SkullcraneOverlord.STATE_OVERDRIVE_BARRAGE
				? 0.58f
				: (state.phaseTwo ? 0.24f : 0.11f);
		beaconRotor.yRot = age * spinSpeed;

		// Subtle heavy tracked chassis rocking & engine vibration
		float engineHum = Mth.sin(age * 0.45f) * (state.phaseTwo ? 0.16f : 0.08f);
		float treadRock = Mth.sin(treadPhase * 1.4f) * 0.045f * moveAmp;
		float treadBounce = Math.abs(Mth.sin(treadPhase * 1.4f)) * 0.35f * moveAmp;
		chassisBase.y += treadBounce + engineHum;
		chassisBase.zRot += treadRock;
		leftTread.y += Mth.sin(treadPhase * 2.8f) * 0.12f * moveAmp;
		rightTread.y -= Mth.sin(treadPhase * 2.8f) * 0.12f * moveAmp;

		// Upper torso tracks target yaw smoothly like a tank turret!
		float headYaw = Mth.clamp(state.yRot, -45.0f, 45.0f) * Mth.DEG_TO_RAD;
		float headPitch = Mth.clamp(state.xRot, -20.0f, 20.0f) * Mth.DEG_TO_RAD;
		torso.yRot += headYaw * 0.55f;
		torso.xRot += headPitch * 0.25f + Mth.sin(age * 0.09f) * 0.025f;

		// Default ready-stance servo arms & gently idling pincers
		float idleSway = Mth.sin(age * 0.11f) * 0.07f;
		float walkSwing = Mth.cos(treadPhase * 0.9f) * 0.18f * moveAmp;
		float pincerOpen = 0.08f * Mth.sin(age * 0.16f);

		rightArm.xRot += -walkSwing + idleSway;
		leftArm.xRot += walkSwing - idleSway;
		rightForearm.xRot += -0.15f + idleSway * 0.6f;
		leftForearm.xRot += -0.15f - idleSway * 0.6f;

		// --- State-driven readable attack animations ---
		float p = state.animProgress;
		switch (state.attackState) {
			case SkullcraneOverlord.STATE_CLAW_SLAM -> {
				// 0.0..0.52: sweep both pincer claws wide & back, pincers gaping open
				// 0.52..0.68: violent forward slam & inward clamp snap!
				// 0.68..1.0: hold clamp then reset
				float armPitch;
				float armSpread;
				float forearmBend;
				float torsoLean;
				if (p < 0.52f) {
					float k = smooth(p / 0.52f);
					armPitch = -1.15f * k;
					armSpread = 0.85f * k;
					forearmBend = 0.35f * k;
					torsoLean = -0.18f * k;
					pincerOpen = 0.45f * k;
				} else if (p < 0.68f) {
					float k = (p - 0.52f) / 0.16f;
					float snap = k * k;
					armPitch = -1.15f + 0.35f * snap;
					armSpread = 0.85f - 1.25f * snap;
					forearmBend = 0.35f - 0.95f * snap;
					torsoLean = -0.18f + 0.48f * snap;
					pincerOpen = 0.45f - 0.75f * snap;
				} else {
					float k = smooth((p - 0.68f) / 0.32f);
					armPitch = -0.80f * (1.0f - k);
					armSpread = -0.40f * (1.0f - k);
					forearmBend = -0.60f * (1.0f - k);
					torsoLean = 0.30f * (1.0f - k);
					pincerOpen = -0.30f * (1.0f - k);
				}
				torso.xRot += torsoLean;
				rightArm.xRot += armPitch;
				leftArm.xRot += armPitch;
				rightArm.zRot += armSpread;
				leftArm.zRot -= armSpread;
				rightForearm.xRot += forearmBend;
				leftForearm.xRot += forearmBend;
			}
			case SkullcraneOverlord.STATE_LASER_CHARGE -> {
				// Brace chassis forward, tuck arms outward to stabilize laser targeting
				float k = smooth(p);
				float jitter = Mth.sin(age * 2.4f) * 0.03f * k;
				torso.xRot += 0.12f * k;
				torso.zRot += jitter;
				rightArm.zRot += 0.42f * k;
				leftArm.zRot -= 0.42f * k;
				rightArm.xRot += 0.25f * k;
				leftArm.xRot += 0.25f * k;
				pincerOpen = 0.22f * k;
			}
			case SkullcraneOverlord.STATE_LASER_FIRE -> {
				// Recoil pulse on each of the 3 laser shots
				float recoil = Math.abs(Mth.sin(p * Mth.PI * 3.0f)) * 0.12f;
				torso.xRot -= recoil;
				rightArm.zRot += 0.36f;
				leftArm.zRot -= 0.36f;
				rightArm.xRot += 0.18f + recoil;
				leftArm.xRot += 0.18f + recoil;
				pincerOpen = 0.15f;
			}
			case SkullcraneOverlord.STATE_OVERDRIVE_BARRAGE -> {
				if (state.animTimer < SkullcraneOverlord.OVERDRIVE_CHARGE_START) {
					// Alarm windup: lean back, arms raised & trembling while siren blares & steam vents!
					float k = smooth(state.animTimer / (float) SkullcraneOverlord.OVERDRIVE_CHARGE_START);
					float shake = Mth.sin(age * 2.8f) * 0.06f;
					torso.xRot -= 0.22f * k;
					torso.zRot += shake;
					rightArm.xRot -= 1.35f * k;
					leftArm.xRot -= 1.35f * k;
					rightArm.zRot += 0.55f * k;
					leftArm.zRot -= 0.55f * k;
					pincerOpen = 0.38f * k;
				} else {
					// Bulldozer tread charge: lean low forward with both yellow pincer arms thrust ahead like rams!
					float ramShake = Mth.sin(age * 1.9f) * 0.05f;
					torso.xRot += 0.28f;
					torso.zRot += ramShake;
					rightArm.xRot -= 1.05f;
					leftArm.xRot -= 1.05f;
					rightArm.zRot -= 0.12f;
					leftArm.zRot += 0.12f;
					rightForearm.xRot -= 0.25f;
					leftForearm.xRot -= 0.25f;
					pincerOpen = 0.28f * Mth.sin(age * 1.4f);
				}
			}
			default -> {
			}
		}

		// Apply animated pincer claw spread/clamp
		rightOuterPincer.zRot += pincerOpen;
		rightInnerPincer.zRot -= pincerOpen;
		leftOuterPincer.zRot -= pincerOpen;
		leftInnerPincer.zRot += pincerOpen;
	}
}
