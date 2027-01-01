package com.jheinz.tomyen.client.wyvern;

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
import com.jheinz.tomyen.wyvern.ElementalWyvern;
import com.jheinz.tomyen.wyvern.WyvernElement;

/**
 * Unified Blockbench-style knuckle-walking Wyvern model (128x128 UV atlas) shared by all 4 Elemental Wyverns.
 *
 * <p>Matches the approved turnaround silhouette: blocky snouted head with swept brow horns, thick dorsal-ridged neck,
 * broad armored torso with belly plates, 2 chunky clawed hind legs, 2 heavy articulated knuckle-walking wing-limbs
 * with elemental shoulder pauldrons and folded wing membranes (ZERO separate forelegs!), and a 3-segment tapered
 * tail terminating in a chunky elemental club.
 */
public class WyvernModel extends EntityModel<WyvernRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("elemental_wyvern"), "main");

	private final ModelPart body;
	private final ModelPart neck;
	private final ModelPart head;
	private final ModelPart jaw;
	private final ModelPart leftWingLimb;
	private final ModelPart leftWingSail;
	private final ModelPart rightWingLimb;
	private final ModelPart rightWingSail;
	private final ModelPart leftHindLeg;
	private final ModelPart rightHindLeg;
	private final ModelPart tail1;
	private final ModelPart tail2;
	private final ModelPart tail3;
	private final ModelPart tailClub;

	public WyvernModel(ModelPart root) {
		super(root);
		body = root.getChild("body");
		neck = body.getChild("neck");
		head = neck.getChild("head");
		jaw = head.getChild("jaw");
		leftWingLimb = root.getChild("left_wing_limb");
		leftWingSail = leftWingLimb.getChild("left_wing_sail");
		rightWingLimb = root.getChild("right_wing_limb");
		rightWingSail = rightWingLimb.getChild("right_wing_sail");
		leftHindLeg = root.getChild("left_hind_leg");
		rightHindLeg = root.getChild("right_hind_leg");
		tail1 = body.getChild("tail1");
		tail2 = tail1.getChild("tail2");
		tail3 = tail2.getChild("tail3");
		tailClub = tail3.getChild("tail_club");
	}

	/**
	 * Builds the 128x128 non-overlapping wyvern mesh. Every {@code texOffs(u, v)} matches
	 * {@code tools/sprites/build_wyvern_assets.py}.
	 */
	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// --- Broad Angled Torso + Belly Plates + Dorsal Ridges ---
		PartDefinition pBody = root.addOrReplaceChild("body", CubeListBuilder.create()
				// Upper chest & armored back (12x9x13 -> 50x22 at 0,0)
				.texOffs(0, 0).addBox(-6.0f, -5.0f, -8.0f, 12.0f, 9.0f, 13.0f)
				// Rear hip section (10x8x9 -> 38x17 at 52,0)
				.texOffs(52, 0).addBox(-5.0f, -3.5f, 4.0f, 10.0f, 8.0f, 9.0f)
				// Plated belly & chest underside (10x4x13 -> 46x17 at 0,24)
				.texOffs(0, 24).addBox(-5.0f, 3.0f, -7.5f, 10.0f, 4.0f, 13.0f)
				// Dorsal ridge spines along the back (2x3x3 -> 10x6 at 92,8)
				.texOffs(92, 8).addBox(-1.0f, -7.5f, -6.5f, 2.0f, 3.0f, 3.0f)
				.texOffs(92, 8).addBox(-1.0f, -7.5f, -2.0f, 2.0f, 3.0f, 3.0f)
				.texOffs(92, 8).addBox(-1.0f, -7.0f, 2.5f, 2.0f, 3.0f, 3.0f)
				.texOffs(92, 8).addBox(-1.0f, -6.0f, 7.0f, 2.0f, 3.0f, 3.0f),
				PartPose.offsetAndRotation(0.0f, 9.5f, 0.0f, -0.32f, 0.0f, 0.0f));

		// --- Thick Muscular Neck with Throat Plates & Dorsal Ridges ---
		PartDefinition pNeck = pBody.addOrReplaceChild("neck", CubeListBuilder.create()
				// Neck core (7x7x9 -> 32x16 at 48,24)
				.texOffs(48, 24).addBox(-3.5f, -3.5f, -8.5f, 7.0f, 7.0f, 9.0f)
				// Lighter throat belly plate (5x2x9 -> 28x11 at 82,24)
				.texOffs(82, 24).addBox(-2.5f, 2.5f, -8.0f, 5.0f, 2.0f, 9.0f)
				// Neck dorsal ridges
				.texOffs(92, 8).addBox(-1.0f, -6.0f, -3.5f, 2.0f, 3.0f, 3.0f)
				.texOffs(92, 8).addBox(-1.0f, -5.5f, -7.5f, 2.0f, 3.0f, 3.0f),
				PartPose.offsetAndRotation(0.0f, -2.2f, -7.5f, -0.18f, 0.0f, 0.0f));

		// --- Blocky Snouted Head, Brow Ridges, Twin Swept Horns & Articulated Jaw ---
		PartDefinition pHead = pNeck.addOrReplaceChild("head", CubeListBuilder.create()
				// Cranium (8x6x7 -> 30x13 at 0,44)
				.texOffs(0, 44).addBox(-4.0f, -4.5f, -6.5f, 8.0f, 6.0f, 7.0f)
				// Heavy blocky snout (6x4x6 -> 24x10 at 32,44)
				.texOffs(32, 44).addBox(-3.0f, -2.5f, -12.0f, 6.0f, 4.0f, 6.0f)
				// Snout nostril ridges (using ridge uv 92,8)
				.texOffs(92, 8).addBox(-2.8f, -3.3f, -11.8f, 2.0f, 1.5f, 2.0f)
				.texOffs(92, 8).addBox(0.8f, -3.3f, -11.8f, 2.0f, 1.5f, 2.0f),
				PartPose.offsetAndRotation(0.0f, -1.2f, -8.0f, 0.46f, 0.0f, 0.0f));

		// Articulated lighter lower jaw (6x2x7 -> 26x9 at 58,44)
		pHead.addOrReplaceChild("jaw", CubeListBuilder.create()
				.texOffs(58, 44).addBox(-3.0f, 0.0f, -9.5f, 6.0f, 2.0f, 7.0f),
				PartPose.offsetAndRotation(0.0f, 1.2f, -2.0f, 0.06f, 0.0f, 0.0f));

		// Swept-back twin brow horns (base 2x2x5 at 92,0; tip 2x2x4 at 108,0)
		pHead.addOrReplaceChild("left_horn", CubeListBuilder.create()
				.texOffs(92, 0).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 5.0f)
				.texOffs(108, 0).addBox(-1.0f, -2.0f, 4.2f, 2.0f, 2.0f, 4.0f),
				PartPose.offsetAndRotation(3.0f, -4.0f, -2.0f, 0.52f, 0.25f, 0.16f));
		pHead.addOrReplaceChild("right_horn", CubeListBuilder.create()
				.texOffs(92, 0).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 5.0f)
				.texOffs(108, 0).addBox(-1.0f, -2.0f, 4.2f, 2.0f, 2.0f, 4.0f),
				PartPose.offsetAndRotation(-3.0f, -4.0f, -2.0f, 0.52f, -0.25f, -0.16f));

		// --- Heavy Articulated Knuckle-Walking Wing-Limbs (NO separate forelegs!) ---
		addWingLimb(root, "left_wing_limb", "left_wing_sail", 1.0f);
		addWingLimb(root, "right_wing_limb", "right_wing_sail", -1.0f);

		// --- Two Chunky Hind Legs with Three Clawed Toes ---
		addHindLeg(root, "left_hind_leg", 6.2f, -0.04f);
		addHindLeg(root, "right_hind_leg", -6.2f, 0.04f);

		// --- 3-Segment Tapered Tail + Elemental Boulder/Magma/Ice/Storm Club ---
		PartDefinition pTail1 = pBody.addOrReplaceChild("tail1", CubeListBuilder.create()
				// Tail seg 1 (6x5x8 -> 28x13 at 54,78)
				.texOffs(54, 78).addBox(-3.0f, -2.5f, 0.0f, 6.0f, 5.0f, 8.0f)
				.texOffs(92, 8).addBox(-1.0f, -5.0f, 1.5f, 2.0f, 3.0f, 3.0f),
				PartPose.offsetAndRotation(0.0f, 1.2f, 12.0f, 0.10f, 0.0f, 0.0f));

		PartDefinition pTail2 = pTail1.addOrReplaceChild("tail2", CubeListBuilder.create()
				// Tail seg 2 (5x4x7 -> 24x11 at 84,78)
				.texOffs(84, 78).addBox(-2.5f, -2.0f, 0.0f, 5.0f, 4.0f, 7.0f)
				.texOffs(92, 8).addBox(-1.0f, -4.0f, 1.5f, 2.0f, 2.5f, 3.0f),
				PartPose.offsetAndRotation(0.0f, 0.2f, 7.2f, 0.16f, 0.0f, 0.0f));

		PartDefinition pTail3 = pTail2.addOrReplaceChild("tail3", CubeListBuilder.create()
				// Tail seg 3 (4x3x7 -> 22x10 at 54,94)
				.texOffs(54, 94).addBox(-2.0f, -1.5f, 0.0f, 4.0f, 3.0f, 7.0f),
				PartPose.offsetAndRotation(0.0f, 0.2f, 6.4f, 0.12f, 0.0f, 0.0f));

		// Chunky Elemental Tail Club (7x7x7 -> 28x14 at 80,94) + corner accent studs (2x2x2 at 110,94)
		pTail3.addOrReplaceChild("tail_club", CubeListBuilder.create()
				.texOffs(80, 94).addBox(-3.5f, -3.5f, -0.5f, 7.0f, 7.0f, 7.0f)
				.texOffs(110, 94).addBox(-4.3f, -1.0f, 2.0f, 2.0f, 2.0f, 2.0f)
				.texOffs(110, 94).addBox(2.3f, -1.0f, 2.0f, 2.0f, 2.0f, 2.0f)
				.texOffs(110, 94).addBox(-1.0f, -4.3f, 2.0f, 2.0f, 2.0f, 2.0f)
				.texOffs(110, 94).addBox(-1.0f, -1.0f, 5.5f, 2.0f, 2.0f, 2.0f),
				PartPose.offsetAndRotation(0.0f, 0.0f, 6.4f, 0.0f, 0.0f, 0.0f));

		return LayerDefinition.create(mesh, 128, 128);
	}

	private static void addWingLimb(PartDefinition root, String limbName, String sailName, float side) {
		// Attached cleanly at chest shoulder height (y=5.2) so the knuckle hand touches y=24.0 ground plane!
		PartDefinition limb = root.addOrReplaceChild(limbName, CubeListBuilder.create()
				// Elemental Shoulder Pauldron (5x5x6 -> 22x11 at 104,8)
				.texOffs(104, 8).addBox(side > 0 ? -1.5f : -3.5f, -2.5f, -3.0f, 5.0f, 5.0f, 6.0f)
				// Heavy Upper Arm Strut (4x9x4 -> 16x13 at 0,60)
				.texOffs(0, 60).addBox(side > 0 ? -1.0f : -3.0f, 1.5f, -2.2f, 4.0f, 9.0f, 4.0f)
				// Braced Forearm Strut angling down to ground (3x10x4 -> 14x14 at 18,60)
				.texOffs(18, 60).addBox(side > 0 ? -0.5f : -2.5f, 9.0f, -3.0f, 3.0f, 10.0f, 4.0f)
				// Planted Knuckle Hand (4x3x5 -> 18x8 at 34,60) -> y=15.8..18.8 -> root y=24.0!
				.texOffs(34, 60).addBox(side > 0 ? -1.0f : -3.0f, 15.8f, -4.5f, 4.0f, 3.0f, 5.0f)
				// Braced Knuckle Claws (1x2x3 -> 8x5 at 110,56)
				.texOffs(110, 56).addBox(side > 0 ? -0.6f : -2.6f, 16.8f, -6.5f, 1.0f, 2.0f, 3.0f)
				.texOffs(110, 56).addBox(side > 0 ? 1.6f : -0.4f, 16.8f, -6.5f, 1.0f, 2.0f, 3.0f),
				PartPose.offsetAndRotation(side * 7.2f, 5.2f, -5.2f, 0.0f, 0.0f, side * -0.06f));

		// Folded Wing Sail sweeping up and back from the elbow/forearm!
		// Uses finger spars (2x2x13 at 54,60) + inner membrane (1x11x12 at 0,76) + outer membrane (1x10x11 at 28,76)
		float mx = side > 0 ? 1.5f : -2.5f;
		limb.addOrReplaceChild(sailName, CubeListBuilder.create()
				// Leading upper wing spar sweeping up-back
				.texOffs(54, 60).addBox(side > 0 ? 0.8f : -2.8f, -11.5f, 0.0f, 2.0f, 2.0f, 13.0f)
				// Mid wing finger spar
				.texOffs(54, 60).addBox(side > 0 ? 0.8f : -2.8f, -5.5f, 1.5f, 2.0f, 2.0f, 13.0f)
				// Inner wing membrane sheet
				.texOffs(0, 76).addBox(mx, -10.0f, 0.5f, 1.0f, 11.0f, 12.0f)
				// Outer scalloped trailing wing membrane
				.texOffs(28, 76).addBox(mx + side * 0.6f, -9.0f, 9.5f, 1.0f, 10.0f, 11.0f),
				PartPose.offsetAndRotation(side * 1.4f, 11.5f, -0.5f, 0.55f, side * 0.24f, side * -0.18f));
	}

	private static void addHindLeg(PartDefinition root, String name, float px, float zSplay) {
		// Attached at y=11.5 -> foot bottom at 11.5 + 12.5 = 24.0!
		root.addOrReplaceChild(name, CubeListBuilder.create()
				// Muscular Thigh (5x8x6 -> 22x14 at 86,40)
				.texOffs(86, 40).addBox(-2.5f, -1.5f, -3.0f, 5.0f, 8.0f, 6.0f)
				// Sturdy Shin (4x7x5 -> 18x12 at 108,40)
				.texOffs(108, 40).addBox(-2.0f, 5.0f, -1.5f, 4.0f, 7.0f, 5.0f)
				// Broad Foot (5x2x6 -> 22x8 at 86,56)
				.texOffs(86, 56).addBox(-2.5f, 10.5f, -4.0f, 5.0f, 2.0f, 6.0f)
				// Three Forward Claws (1x2x3 -> 8x5 at 110,56)
				.texOffs(110, 56).addBox(-2.3f, 10.5f, -6.2f, 1.0f, 2.0f, 3.0f)
				.texOffs(110, 56).addBox(-0.5f, 10.5f, -6.7f, 1.0f, 2.0f, 3.0f)
				.texOffs(110, 56).addBox(1.3f, 10.5f, -6.2f, 1.0f, 2.0f, 3.0f),
				PartPose.offsetAndRotation(px, 11.5f, 6.2f, 0.0f, 0.0f, zSplay));
	}

	private static float smoothstep(float t) {
		t = Mth.clamp(t, 0.0f, 1.0f);
		return t * t * (3.0f - 2.0f * t);
	}

	@Override
	public void setupAnim(WyvernRenderState state) {
		super.setupAnim(state);

		float age = state.ageInTicks;
		float walkPos = state.walkAnimationPos * 0.62f;
		float walkSpeed = Math.min(1.0f, state.walkAnimationSpeed);
		float groundFactor = 1.0f - state.hopBlend;
		float breathe = Mth.sin(age * 0.10f);

		// --- Heavy Knuckle-Walking Locomotion (2 wing-limbs + 2 hind legs alternating diagonally) ---
		float stride = Mth.cos(walkPos) * 0.52f * walkSpeed * groundFactor;
		leftWingLimb.xRot += stride * 0.85f;
		rightHindLeg.xRot += stride;
		rightWingLimb.xRot -= stride * 0.85f;
		leftHindLeg.xRot -= stride;

		// Subtle muscular shoulder sway & breathing
		body.y += Math.abs(Mth.sin(walkPos)) * 0.75f * walkSpeed * groundFactor + breathe * 0.28f;
		body.xRot += breathe * 0.025f;

		// Head tracking
		float headYaw = Mth.clamp(state.yRot * Mth.DEG_TO_RAD, -0.75f, 0.75f);
		float headPitch = Mth.clamp(state.xRot * Mth.DEG_TO_RAD, -0.50f, 0.50f);
		neck.yRot += headYaw * 0.45f;
		head.yRot += headYaw * 0.55f;
		neck.xRot += headPitch * 0.35f + breathe * 0.025f;
		head.xRot += headPitch * 0.50f;
		jaw.xRot += 0.05f * (breathe * 0.5f + 0.5f);

		// Subtle idle wing-sail flare
		float sailIdle = Mth.sin(age * 0.09f) * 0.06f + walkSpeed * 0.08f;
		leftWingSail.yRot += sailIdle;
		rightWingSail.yRot -= sailIdle;

		// Segmented armored tail sway
		float tailPhase = age * 0.11f + walkPos * 0.45f;
		tail1.yRot += Mth.sin(tailPhase) * 0.16f;
		tail2.yRot += Mth.sin(tailPhase - 0.65f) * 0.22f;
		tail3.yRot += Mth.sin(tailPhase - 1.30f) * 0.26f;
		tail1.xRot += breathe * 0.03f;

		// --- Wing-Hop Airborne Pose ---
		if (state.hopBlend > 0.01f) {
			float hb = state.hopBlend;
			float beat = Mth.sin(age * 0.85f);
			body.xRot -= 0.15f * hb;
			leftWingLimb.zRot -= (0.75f - beat * 0.55f) * hb;
			rightWingLimb.zRot += (0.75f - beat * 0.55f) * hb;
			leftWingLimb.xRot -= 0.35f * hb;
			rightWingLimb.xRot -= 0.35f * hb;
			leftWingSail.yRot += (0.75f + beat * 0.35f) * hb;
			rightWingSail.yRot -= (0.75f + beat * 0.35f) * hb;
			leftHindLeg.xRot += 0.48f * hb;
			rightHindLeg.xRot += 0.48f * hb;
		}

		// --- Action-Specific Attack Animations ---
		float t = state.animTicks;
		switch (state.action) {
			case ElementalWyvern.ACTION_MELEE -> animateMelee(t);
			case ElementalWyvern.ACTION_SPECIAL_WINDUP -> animateSpecialWindup(state.element, t, age);
			case ElementalWyvern.ACTION_SPECIAL_EXEC -> animateSpecialExec(state.element, t, age);
			default -> {
			}
		}
	}

	private void animateMelee(float t) {
		float p = Mth.clamp(t / ElementalWyvern.MELEE_TICKS, 0.0f, 1.0f);
		if (p < 0.48f) {
			float k = smoothstep(p / 0.48f);
			neck.xRot -= 0.28f * k;
			jaw.xRot += 0.58f * k;
			leftWingLimb.xRot -= 0.55f * k;
			leftWingSail.yRot += 0.32f * k;
		} else if (p < 0.68f) {
			float k = (p - 0.48f) / 0.20f;
			neck.xRot += -0.28f + 0.62f * k;
			jaw.xRot += 0.58f * (1.0f - k);
			leftWingLimb.xRot += -0.55f + 0.85f * k;
			body.xRot += 0.12f * k;
		} else {
			float k = 1.0f - smoothstep((p - 0.68f) / 0.32f);
			neck.xRot += 0.34f * k;
			leftWingLimb.xRot += 0.30f * k;
			body.xRot += 0.12f * k;
		}
	}

	private void animateSpecialWindup(WyvernElement element, float t, float age) {
		switch (element) {
			case EARTH -> {
				// Raise boulder-tail high and rear shoulders to slam!
				float k = smoothstep(Mth.clamp(t / ElementalWyvern.EARTH_SLAM_WINDUP, 0.0f, 1.0f));
				body.xRot -= 0.20f * k;
				tail1.xRot += 0.55f * k;
				tail2.xRot += 0.48f * k;
				tail3.xRot += 0.42f * k;
				leftWingSail.yRot += 0.45f * k;
				rightWingSail.yRot -= 0.45f * k;
			}
			case FIRE, ICE -> {
				// Rear neck back and open jaw to charge elemental breath volley
				float k = smoothstep(Mth.clamp(t / ElementalWyvern.BREATH_WINDUP, 0.0f, 1.0f));
				neck.xRot -= 0.45f * k;
				head.xRot -= 0.18f * k;
				jaw.xRot += 0.65f * k;
				leftWingSail.yRot += 0.52f * k;
				rightWingSail.yRot -= 0.52f * k;
			}
			case LIGHTNING -> {
				// Flare crackling wings wide and hunch neck while charging ground arc-bolt
				float k = smoothstep(Mth.clamp(t / ElementalWyvern.LIGHTNING_WINDUP, 0.0f, 1.0f));
				float tremor = Mth.sin(age * 1.8f) * 0.06f * k;
				body.y -= 1.2f * k;
				neck.xRot -= 0.22f * k;
				head.zRot += tremor;
				jaw.xRot += 0.48f * k;
				leftWingLimb.zRot -= 0.35f * k;
				rightWingLimb.zRot += 0.35f * k;
				leftWingSail.yRot += (0.75f + tremor) * k;
				rightWingSail.yRot -= (0.75f + tremor) * k;
				tailClub.zRot += tremor * 2.5f;
			}
		}
	}

	private void animateSpecialExec(WyvernElement element, float t, float age) {
		switch (element) {
			case EARTH -> {
				// Slam boulder-tail down violently into the earth!
				float p = Mth.clamp(t / 16.0f, 0.0f, 1.0f);
				if (p < 0.32f) {
					float k = p / 0.32f;
					tail1.xRot += 0.55f - 1.05f * k;
					tail2.xRot += 0.48f - 0.85f * k;
					tail3.xRot += 0.42f - 0.72f * k;
					body.y += 1.6f * k;
				} else {
					float k = 1.0f - smoothstep((p - 0.32f) / 0.68f);
					tail1.xRot -= 0.50f * k;
					tail2.xRot -= 0.37f * k;
					tail3.xRot -= 0.30f * k;
					body.y += 1.6f * k;
				}
			}
			case FIRE, ICE -> {
				float p = Mth.clamp(t / 18.0f, 0.0f, 1.0f);
				float env = smoothstep(Math.min(1.0f, p * 4.0f)) * (1.0f - smoothstep(Math.max(0.0f, (p - 0.75f) * 4.0f)));
				float sweep = (p - 0.5f) * 0.75f;
				neck.xRot += 0.16f * env;
				neck.yRot += sweep * 0.55f * env;
				head.yRot += sweep * 0.60f * env;
				jaw.xRot += (0.58f + 0.08f * Mth.sin(age * 1.5f)) * env;
				leftWingSail.yRot += 0.45f * env;
				rightWingSail.yRot -= 0.45f * env;
			}
			case LIGHTNING -> {
				float k = 1.0f - smoothstep(Mth.clamp(t / 12.0f, 0.0f, 1.0f));
				neck.xRot += 0.25f * k;
				jaw.xRot += 0.55f * k;
				leftWingLimb.zRot -= 0.50f * k;
				rightWingLimb.zRot += 0.50f * k;
				leftWingSail.yRot += 0.90f * k;
				rightWingSail.yRot -= 0.90f * k;
			}
		}
	}
}
