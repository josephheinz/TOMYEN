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

/**
 * Changeling model: cleanly flips via {@code state.revealed} between a slightly uncanny disguised Villager
 * and its true gangly mossy-bark &amp; twilight-violet fae trickster form with pointed leaf ears, spindly
 * claw hands, and a glowing stolen trinket when carrying loot.
 */
public class ChangelingModel extends EntityModel<ChangelingRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("changeling"), "main");

	private final ModelPart disguised;
	private final ModelPart vHead;
	private final ModelPart vArms;
	private final ModelPart vRightLeg;
	private final ModelPart vLeftLeg;

	private final ModelPart revealed;
	private final ModelPart fHead;
	private final ModelPart fRightEar;
	private final ModelPart fLeftEar;
	private final ModelPart fBody;
	private final ModelPart fRightArm;
	private final ModelPart fLeftArm;
	private final ModelPart fStolenTrinket;
	private final ModelPart fRightLeg;
	private final ModelPart fLeftLeg;

	public ChangelingModel(ModelPart root) {
		super(root);
		disguised = root.getChild("disguised");
		vHead = disguised.getChild("v_head");
		vArms = disguised.getChild("v_arms");
		vRightLeg = disguised.getChild("v_right_leg");
		vLeftLeg = disguised.getChild("v_left_leg");

		revealed = root.getChild("revealed");
		fHead = revealed.getChild("f_head");
		fRightEar = fHead.getChild("f_right_ear");
		fLeftEar = fHead.getChild("f_left_ear");
		fBody = revealed.getChild("f_body");
		fRightArm = revealed.getChild("f_right_arm");
		fLeftArm = revealed.getChild("f_left_arm");
		fStolenTrinket = fRightArm.getChild("f_stolen_trinket");
		fRightLeg = revealed.getChild("f_right_leg");
		fLeftLeg = revealed.getChild("f_left_leg");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// --- Disguised Form: Slightly Uncanny Villager (left half of 128x128 sheet) ---
		PartDefinition pDisguised = root.addOrReplaceChild("disguised", CubeListBuilder.create(), PartPose.ZERO);

		pDisguised.addOrReplaceChild("v_head",
				CubeListBuilder.create()
						.texOffs(0, 0).addBox(-4.0f, -10.0f, -4.0f, 8.0f, 10.0f, 8.0f)
						.texOffs(34, 0).addBox(-1.0f, -3.0f, -6.0f, 2.0f, 4.0f, 2.0f)
						// Tiny telltale mossy twig peeking behind the villager's ear.
						.texOffs(44, 0).addBox(-4.5f, -9.0f, 1.0f, 1.0f, 3.0f, 2.0f),
				PartPose.offset(0.0f, 0.0f, 0.0f));

		pDisguised.addOrReplaceChild("v_body",
				CubeListBuilder.create()
						.texOffs(0, 20).addBox(-4.0f, 0.0f, -3.0f, 8.0f, 18.0f, 6.0f),
				PartPose.offset(0.0f, 0.0f, 0.0f));

		pDisguised.addOrReplaceChild("v_arms",
				CubeListBuilder.create()
						.texOffs(30, 20).addBox(-8.0f, -2.0f, -2.0f, 4.0f, 8.0f, 4.0f)
						.texOffs(30, 20).mirror().addBox(4.0f, -2.0f, -2.0f, 4.0f, 8.0f, 4.0f)
						.texOffs(30, 34).addBox(-4.0f, 2.0f, -2.0f, 8.0f, 4.0f, 4.0f),
				PartPose.offsetAndRotation(0.0f, 3.0f, -1.0f, -0.75f, 0.0f, 0.0f));

		pDisguised.addOrReplaceChild("v_right_leg",
				CubeListBuilder.create()
						.texOffs(0, 46).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f),
				PartPose.offset(-2.0f, 12.0f, 0.0f));

		pDisguised.addOrReplaceChild("v_left_leg",
				CubeListBuilder.create()
						.texOffs(0, 46).mirror().addBox(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f),
				PartPose.offset(2.0f, 12.0f, 0.0f));

		// --- Revealed Form: Gangly Mossy-Bark & Twilight-Violet Fae Trickster (right half of 128x128 sheet) ---
		PartDefinition pRevealed = root.addOrReplaceChild("revealed", CubeListBuilder.create(), PartPose.ZERO);

		PartDefinition pFHead = pRevealed.addOrReplaceChild("f_head",
				CubeListBuilder.create()
						.texOffs(64, 0).addBox(-4.0f, -9.0f, -4.0f, 8.0f, 9.0f, 8.0f)
						// Mossy leafy twigs sprouting from the crown.
						.texOffs(112, 0).addBox(1.0f, -12.0f, -1.0f, 2.0f, 3.0f, 2.0f)
						.texOffs(112, 6).addBox(-3.0f, -11.0f, 1.0f, 2.0f, 2.0f, 1.0f),
				PartPose.offset(0.0f, -1.0f, 0.0f));

		pFHead.addOrReplaceChild("f_right_ear",
				CubeListBuilder.create()
						.texOffs(98, 0).addBox(-4.0f, -2.0f, -1.0f, 4.0f, 3.0f, 2.0f),
				PartPose.offsetAndRotation(-4.0f, -5.5f, 0.0f, 0.0f, 0.25f, 0.35f));

		pFHead.addOrReplaceChild("f_left_ear",
				CubeListBuilder.create()
						.texOffs(98, 0).mirror().addBox(0.0f, -2.0f, -1.0f, 4.0f, 3.0f, 2.0f),
				PartPose.offsetAndRotation(4.0f, -5.5f, 0.0f, 0.0f, -0.25f, -0.35f));

		pRevealed.addOrReplaceChild("f_body",
				CubeListBuilder.create()
						.texOffs(64, 20).addBox(-4.0f, 0.0f, -2.5f, 8.0f, 12.0f, 5.0f)
						.texOffs(64, 39).addBox(-4.0f, 11.0f, -2.5f, 8.0f, 5.0f, 5.0f)
						.texOffs(92, 20).addBox(-5.0f, 0.0f, 1.0f, 2.0f, 3.0f, 1.0f)
						.texOffs(92, 20).mirror().addBox(3.0f, 0.0f, 1.0f, 2.0f, 3.0f, 1.0f),
				PartPose.offset(0.0f, -1.0f, 0.0f));

		PartDefinition pFRightArm = pRevealed.addOrReplaceChild("f_right_arm",
				CubeListBuilder.create()
						.texOffs(96, 26).addBox(-1.5f, 0.0f, -1.5f, 3.0f, 12.0f, 3.0f)
						// 3 splayed spindly claw fingers.
						.texOffs(116, 26).addBox(-2.0f, 12.0f, -1.5f, 1.0f, 4.0f, 1.0f)
						.texOffs(110, 26).addBox(-0.5f, 12.0f, -2.0f, 1.0f, 5.0f, 1.0f)
						.texOffs(116, 26).addBox(1.0f, 12.0f, -1.0f, 1.0f, 4.0f, 1.0f),
				PartPose.offset(-5.0f, 0.0f, 0.0f));

		pFRightArm.addOrReplaceChild("f_stolen_trinket",
				CubeListBuilder.create()
						.texOffs(96, 44).addBox(-1.5f, 10.0f, -4.5f, 3.0f, 4.0f, 3.0f),
				PartPose.ZERO);

		pRevealed.addOrReplaceChild("f_left_arm",
				CubeListBuilder.create()
						.texOffs(96, 26).mirror().addBox(-1.5f, 0.0f, -1.5f, 3.0f, 12.0f, 3.0f)
						.texOffs(116, 26).addBox(1.0f, 12.0f, -1.5f, 1.0f, 4.0f, 1.0f)
						.texOffs(110, 26).addBox(-0.5f, 12.0f, -2.0f, 1.0f, 5.0f, 1.0f)
						.texOffs(116, 26).addBox(-2.0f, 12.0f, -1.0f, 1.0f, 4.0f, 1.0f),
				PartPose.offset(5.0f, 0.0f, 0.0f));

		pRevealed.addOrReplaceChild("f_right_leg",
				CubeListBuilder.create()
						.texOffs(64, 52).addBox(-1.5f, 0.0f, -1.5f, 3.0f, 13.0f, 3.0f)
						.texOffs(78, 52).addBox(-1.5f, 12.0f, -3.5f, 3.0f, 1.0f, 2.0f),
				PartPose.offset(-2.2f, 11.0f, 0.0f));

		pRevealed.addOrReplaceChild("f_left_leg",
				CubeListBuilder.create()
						.texOffs(64, 52).mirror().addBox(-1.5f, 0.0f, -1.5f, 3.0f, 13.0f, 3.0f)
						.texOffs(78, 52).mirror().addBox(-1.5f, 12.0f, -3.5f, 3.0f, 1.0f, 2.0f),
				PartPose.offset(2.2f, 11.0f, 0.0f));

		return LayerDefinition.create(mesh, 128, 128);
	}

	@Override
	public void setupAnim(ChangelingRenderState state) {
		super.setupAnim(state);
		disguised.visible = !state.revealed;
		revealed.visible = state.revealed;

		float yaw = state.yRot * Mth.DEG_TO_RAD;
		float pitch = state.xRot * Mth.DEG_TO_RAD;
		float walkPos = state.walkAnimationPos;
		float walkSpeed = state.walkAnimationSpeed;
		float age = state.ageInTicks;

		if (!state.revealed) {
			vHead.yRot = yaw;
			vHead.xRot = pitch;
			// Subtle uncanny head tilt now and then.
			vHead.zRot = Mth.sin(age * 0.07f) * 0.08f;
			vRightLeg.xRot = Mth.cos(walkPos * 0.6662f) * 1.1f * walkSpeed;
			vLeftLeg.xRot = Mth.cos(walkPos * 0.6662f + Mth.PI) * 1.1f * walkSpeed;
			vArms.xRot = -0.75f + Mth.sin(age * 0.1f) * 0.03f;
		} else {
			fHead.yRot = yaw;
			fHead.xRot = pitch + 0.12f;
			fHead.zRot = Mth.sin(age * 0.2f) * 0.09f;
			float earTwitch = Mth.sin(age * 0.25f) * 0.1f;
			fRightEar.zRot = 0.35f + earTwitch;
			fLeftEar.zRot = -0.35f - earTwitch;

			// Hunched gangly sprint posture.
			fBody.xRot = 0.16f + 0.08f * walkSpeed;
			fRightLeg.xRot = Mth.cos(walkPos * 0.72f) * 1.35f * walkSpeed;
			fLeftLeg.xRot = Mth.cos(walkPos * 0.72f + Mth.PI) * 1.35f * walkSpeed;

			fStolenTrinket.visible = state.hasLoot;
			if (state.hasLoot) {
				// Clutches stolen prize tightly to chest while pumping the other spindly arm!
				fRightArm.xRot = -0.95f + Mth.sin(age * 0.3f) * 0.08f;
				fRightArm.zRot = -0.22f;
				fLeftArm.xRot = Mth.cos(walkPos * 0.72f) * 1.2f * walkSpeed - 0.35f;
				fLeftArm.zRot = -0.18f - Mth.sin(age * 0.2f) * 0.06f;
			} else {
				fRightArm.xRot = Mth.cos(walkPos * 0.72f + Mth.PI) * 1.2f * walkSpeed - 0.25f;
				fLeftArm.xRot = Mth.cos(walkPos * 0.72f) * 1.2f * walkSpeed - 0.25f;
				fRightArm.zRot = 0.16f + Mth.sin(age * 0.18f) * 0.06f;
				fLeftArm.zRot = -0.16f - Mth.sin(age * 0.18f) * 0.06f;
			}
		}
	}
}
