package com.jheinz.tomyen.client.boss.matriarch;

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
import com.jheinz.tomyen.boss.matriarch.DreadCatfishMatriarch;

/**
 * Hulking ~3.8-block armored mossy slate-green &amp; olive river leviathan catfish model.
 *
 * <p>Every {@code texOffs(u, v)} and box dimension strictly matches {@code tools/sprites/build_matriarch_tex.py}
 * (128x128 UV atlas, 0 overlaps). Features multi-segment swimming tail sway, swaying barbels,
 * bobbing arched cyan angler-lantern lure, flaring gills, and wide snapping fanged jaws.
 */
public class DreadCatfishMatriarchModel extends EntityModel<DreadCatfishMatriarchRenderState> {
	public static final ModelLayerLocation LAYER =
			new ModelLayerLocation(MyMod.id("dread_catfish_matriarch"), "main");

	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart jaw;
	private final ModelPart stalkBase;
	private final ModelPart stalkMid;
	private final ModelPart stalkTip;
	private final ModelPart lantern;
	private final ModelPart dorsal;
	private final ModelPart dorsal2;
	private final ModelPart mid;
	private final ModelPart tail1;
	private final ModelPart tail2;
	private final ModelPart caudalFin;
	private final ModelPart gillR;
	private final ModelPart gillL;
	private final ModelPart pecR;
	private final ModelPart pecL;
	private final ModelPart pelvicR;
	private final ModelPart pelvicL;
	private final ModelPart barbelR1;
	private final ModelPart barbelR2;
	private final ModelPart barbelL1;
	private final ModelPart barbelL2;
	private final ModelPart chinR1;
	private final ModelPart chinL1;
	private final ModelPart chinR0;
	private final ModelPart chinL0;

	public DreadCatfishMatriarchModel(ModelPart root) {
		super(root);
		body = root.getChild("body");
		head = body.getChild("head");
		jaw = head.getChild("jaw");
		stalkBase = head.getChild("stalk_base");
		stalkMid = stalkBase.getChild("stalk_mid");
		stalkTip = stalkMid.getChild("stalk_tip");
		lantern = stalkTip.getChild("lantern");
		dorsal = body.getChild("dorsal");
		pecR = body.getChild("pec_r");
		pecL = body.getChild("pec_l");
		gillR = head.getChild("gill_r");
		gillL = head.getChild("gill_l");
		barbelR1 = head.getChild("barbel_r1");
		barbelR2 = barbelR1.getChild("barbel_r2");
		barbelL1 = head.getChild("barbel_l1");
		barbelL2 = barbelL1.getChild("barbel_l2");
		chinR1 = jaw.getChild("chin_r1");
		chinL1 = jaw.getChild("chin_l1");
		chinR0 = jaw.getChild("chin_r0");
		chinL0 = jaw.getChild("chin_l0");
		mid = body.getChild("mid");
		dorsal2 = mid.getChild("dorsal2");
		pelvicR = mid.getChild("pelvic_r");
		pelvicL = mid.getChild("pelvic_l");
		tail1 = mid.getChild("tail1");
		tail2 = tail1.getChild("tail2");
		caudalFin = tail2.getChild("caudal_fin");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// Front armored torso + dorsal armor ridge
		PartDefinition pBody = root.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-9.0f, -6.0f, -7.0f, 18.0f, 12.0f, 14.0f)
				.texOffs(0, 78).addBox(-6.0f, -7.5f, -6.0f, 12.0f, 2.0f, 12.0f),
				PartPose.offset(0.0f, 15.5f, -4.0f));

		// Broad armored head + upper serrated fangs + armored brows + glowing cyan eyes
		PartDefinition pHead = pBody.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(64, 0).addBox(-10.0f, -5.0f, -12.0f, 20.0f, 7.0f, 12.0f)
				.texOffs(48, 78).addBox(-9.5f, 2.0f, -12.0f, 19.0f, 2.0f, 10.0f)
				.texOffs(64, 19).addBox(-10.5f, -5.5f, -9.0f, 3.0f, 2.0f, 5.0f)
				.texOffs(80, 19).addBox(7.5f, -5.5f, -9.0f, 3.0f, 2.0f, 5.0f)
				.texOffs(96, 19).addBox(-10.3f, -3.5f, -8.5f, 1.0f, 2.0f, 3.0f)
				.texOffs(104, 19).addBox(9.3f, -3.5f, -8.5f, 1.0f, 2.0f, 3.0f),
				PartPose.offset(0.0f, -0.5f, -7.0f));

		// Breathing gill plates
		pHead.addOrReplaceChild("gill_r", CubeListBuilder.create()
				.texOffs(92, 104).addBox(-1.0f, -3.5f, 0.0f, 1.0f, 7.0f, 5.0f),
				PartPose.offsetAndRotation(-10.0f, -0.5f, -4.0f, 0.0f, -0.14f, 0.0f));
		pHead.addOrReplaceChild("gill_l", CubeListBuilder.create()
				.texOffs(104, 104).addBox(0.0f, -3.5f, 0.0f, 1.0f, 7.0f, 5.0f),
				PartPose.offsetAndRotation(10.0f, -0.5f, -4.0f, 0.0f, 0.14f, 0.0f));

		// Wide hinged lower jaw with serrated upward fangs & fleshy maw floor
		PartDefinition pJaw = pHead.addOrReplaceChild("jaw", CubeListBuilder.create()
				.texOffs(52, 26).addBox(-9.5f, 0.0f, -11.0f, 19.0f, 3.0f, 11.0f)
				.texOffs(0, 92).addBox(-9.0f, -2.0f, -10.5f, 18.0f, 2.0f, 9.0f),
				PartPose.offset(0.0f, 2.5f, -1.5f));

		// Lower chin barbels (outer long pair + inner short pair)
		pJaw.addOrReplaceChild("chin_r1", CubeListBuilder.create()
				.texOffs(112, 19).addBox(-0.5f, 0.0f, -0.5f, 1.0f, 6.0f, 1.0f),
				PartPose.offsetAndRotation(-6.0f, 3.0f, -8.5f, -0.45f, 0.0f, 0.35f));
		pJaw.addOrReplaceChild("chin_l1", CubeListBuilder.create()
				.texOffs(116, 19).addBox(-0.5f, 0.0f, -0.5f, 1.0f, 6.0f, 1.0f),
				PartPose.offsetAndRotation(6.0f, 3.0f, -8.5f, -0.45f, 0.0f, -0.35f));
		pJaw.addOrReplaceChild("chin_r0", CubeListBuilder.create()
				.texOffs(120, 19).addBox(-0.5f, 0.0f, -0.5f, 1.0f, 4.0f, 1.0f),
				PartPose.offsetAndRotation(-2.5f, 3.0f, -9.5f, -0.35f, 0.0f, 0.16f));
		pJaw.addOrReplaceChild("chin_l0", CubeListBuilder.create()
				.texOffs(124, 19).addBox(-0.5f, 0.0f, -0.5f, 1.0f, 4.0f, 1.0f),
				PartPose.offsetAndRotation(2.5f, 3.0f, -9.5f, -0.35f, 0.0f, -0.16f));

		// Two huge sweeping 2-segment upper whiskers/barbels
		PartDefinition pBarbelR1 = pHead.addOrReplaceChild("barbel_r1", CubeListBuilder.create()
				.texOffs(0, 104).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 10.0f),
				PartPose.offsetAndRotation(-9.5f, 1.5f, -10.5f, -0.22f, -1.05f, 0.0f));
		pBarbelR1.addOrReplaceChild("barbel_r2", CubeListBuilder.create()
				.texOffs(48, 104).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 10.0f),
				PartPose.offsetAndRotation(0.0f, 0.0f, 9.5f, -0.12f, -0.35f, 0.0f));

		PartDefinition pBarbelL1 = pHead.addOrReplaceChild("barbel_l1", CubeListBuilder.create()
				.texOffs(24, 104).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 10.0f),
				PartPose.offsetAndRotation(9.5f, 1.5f, -10.5f, -0.22f, 1.05f, 0.0f));
		pBarbelL1.addOrReplaceChild("barbel_l2", CubeListBuilder.create()
				.texOffs(70, 104).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 10.0f),
				PartPose.offsetAndRotation(0.0f, 0.0f, 9.5f, -0.12f, 0.35f, 0.0f));

		// Arched dorsal angler-stalk extending forward over the brow -> dangling glowing cyan lantern
		PartDefinition pStalkBase = pHead.addOrReplaceChild("stalk_base", CubeListBuilder.create()
				.texOffs(112, 34).addBox(-1.0f, -9.0f, -1.0f, 2.0f, 9.0f, 2.0f),
				PartPose.offsetAndRotation(0.0f, -4.8f, -4.0f, 0.42f, 0.0f, 0.0f));
		PartDefinition pStalkMid = pStalkBase.addOrReplaceChild("stalk_mid", CubeListBuilder.create()
				.texOffs(120, 34).addBox(-1.0f, -8.0f, -1.0f, 2.0f, 8.0f, 2.0f),
				PartPose.offsetAndRotation(0.0f, -8.5f, 0.0f, 0.95f, 0.0f, 0.0f));
		PartDefinition pStalkTip = pStalkMid.addOrReplaceChild("stalk_tip", CubeListBuilder.create()
				.texOffs(122, 48).addBox(-0.5f, -4.0f, -0.5f, 1.0f, 4.0f, 1.0f),
				PartPose.offsetAndRotation(0.0f, -7.5f, 0.0f, 1.15f, 0.0f, 0.0f));
		pStalkTip.addOrReplaceChild("lantern", CubeListBuilder.create()
				.texOffs(52, 40).addBox(-2.5f, 0.0f, -2.5f, 5.0f, 2.0f, 5.0f)
				.texOffs(112, 26).addBox(-2.0f, 2.0f, -2.0f, 4.0f, 4.0f, 4.0f)
				.texOffs(72, 40).addBox(-2.5f, 6.0f, -2.5f, 5.0f, 1.0f, 5.0f),
				PartPose.offsetAndRotation(0.0f, -3.8f, 0.0f, -2.52f, 0.0f, 0.0f));

		// Spiky dorsal crest fin
		pBody.addOrReplaceChild("dorsal", CubeListBuilder.create()
				.texOffs(26, 48).addBox(-0.5f, -9.0f, -4.0f, 1.0f, 9.0f, 13.0f),
				PartPose.offsetAndRotation(0.0f, -7.0f, -1.0f, -0.14f, 0.0f, 0.0f));

		// Broad armored pectoral fins
		pBody.addOrReplaceChild("pec_r", CubeListBuilder.create()
				.texOffs(72, 66).addBox(-10.0f, -1.0f, -2.0f, 10.0f, 2.0f, 8.0f),
				PartPose.offsetAndRotation(-9.0f, 3.0f, -3.5f, 0.0f, 0.35f, 0.32f));
		pBody.addOrReplaceChild("pec_l", CubeListBuilder.create()
				.texOffs(54, 92).addBox(0.0f, -1.0f, -2.0f, 10.0f, 2.0f, 8.0f),
				PartPose.offsetAndRotation(9.0f, 3.0f, -3.5f, 0.0f, -0.35f, -0.32f));

		// Tapering mid-body armored segment
		PartDefinition pMid = pBody.addOrReplaceChild("mid", CubeListBuilder.create()
				.texOffs(0, 26).addBox(-7.5f, -5.5f, 0.0f, 15.0f, 11.0f, 11.0f),
				PartPose.offset(0.0f, 0.5f, 7.0f));
		pMid.addOrReplaceChild("dorsal2", CubeListBuilder.create()
				.texOffs(54, 66).addBox(-0.5f, -8.5f, 1.0f, 1.0f, 4.0f, 8.0f),
				PartPose.offset(0.0f, 0.0f, 0.0f));
		pMid.addOrReplaceChild("pelvic_r", CubeListBuilder.create()
				.texOffs(92, 40).addBox(-5.0f, -0.5f, 0.0f, 5.0f, 1.0f, 5.0f),
				PartPose.offsetAndRotation(-6.5f, 4.5f, 5.5f, 0.0f, 0.45f, 0.42f));
		pMid.addOrReplaceChild("pelvic_l", CubeListBuilder.create()
				.texOffs(92, 40).mirror().addBox(0.0f, -0.5f, 0.0f, 5.0f, 1.0f, 5.0f),
				PartPose.offsetAndRotation(6.5f, 4.5f, 5.5f, 0.0f, -0.45f, -0.42f));

		// Segmented armored tail peduncle + sweeping forked caudal fin
		PartDefinition pTail1 = pMid.addOrReplaceChild("tail1", CubeListBuilder.create()
				.texOffs(54, 48).addBox(-5.5f, -4.5f, 0.0f, 11.0f, 9.0f, 9.0f),
				PartPose.offset(0.0f, 0.0f, 11.0f));
		PartDefinition pTail2 = pTail1.addOrReplaceChild("tail2", CubeListBuilder.create()
				.texOffs(94, 48).addBox(-3.5f, -3.5f, 0.0f, 7.0f, 7.0f, 7.0f),
				PartPose.offset(0.0f, 0.0f, 9.0f));
		pTail2.addOrReplaceChild("caudal_fin", CubeListBuilder.create()
				.texOffs(0, 48).addBox(-0.5f, -9.0f, 0.0f, 1.0f, 18.0f, 12.0f),
				PartPose.offset(0.0f, 0.0f, 6.5f));

		return LayerDefinition.create(mesh, 128, 128);
	}

	@Override
	public void setupAnim(DreadCatfishMatriarchRenderState state) {
		super.setupAnim(state);
		float age = state.ageInTicks;
		float swim = Mth.clamp(state.swim, 0.0f, 1.0f);
		float phase = state.tailPhase;
		float amp = (state.inWater ? 0.4f : 0.55f) + 0.6f * swim;
		boolean maelstrom = state.attackState == DreadCatfishMatriarch.STATE_MAELSTROM;
		boolean lurePulse = state.attackState == DreadCatfishMatriarch.STATE_LURE_PULSE;
		boolean windup = state.attackState == DreadCatfishMatriarch.STATE_JAW_WINDUP;

		// Smooth multi-segment swimming wave growing from torso through tail & caudal fork
		body.yRot += amp * 0.06f * Mth.sin(phase);
		mid.yRot += amp * 0.14f * Mth.sin(phase - 0.85f);
		tail1.yRot += amp * 0.22f * Mth.sin(phase - 1.7f);
		tail2.yRot += amp * 0.30f * Mth.sin(phase - 2.55f);
		caudalFin.yRot += amp * 0.36f * Mth.sin(phase - 3.35f);

		if (maelstrom) {
			float thrash = Mth.sin(age * 1.15f);
			body.zRot += 0.25f * thrash;
			mid.yRot += 0.35f * thrash;
			tail1.yRot += 0.45f * thrash;
			tail2.yRot += 0.55f * thrash;
		}

		// Head counters trunk sway and tracks target smoothly
		head.yRot += -amp * 0.05f * Mth.sin(phase) + 0.3f * Mth.clamp(state.yRot, -35.0f, 35.0f) * Mth.DEG_TO_RAD;
		head.xRot -= 0.14f * state.mouthOpen + (lurePulse ? 0.18f : 0.0f) + (windup ? 0.12f : 0.0f);

		// Wide snapping jaw hinge
		jaw.xRot += 0.82f * state.mouthOpen;

		// Arched angler stalk & bobbing cyan lantern pendulum
		float stalkBob = 0.06f * Mth.sin(age * 0.14f) + (lurePulse ? 0.12f * Mth.sin(age * 0.85f) : 0.0f);
		stalkBase.xRot += stalkBob;
		stalkMid.xRot += stalkBob * 0.7f;
		lantern.xRot += -stalkBob * 1.6f + 0.15f * Mth.sin(age * 0.18f - 0.6f);
		lantern.zRot += 0.14f * Mth.sin(age * 0.13f) + amp * 0.08f * Mth.sin(phase);

		// Gills breathe and flare wide during roars/bites
		float breathe = 0.5f + 0.5f * Mth.sin(age * 0.15f);
		gillR.yRot -= 0.14f * breathe + 0.32f * state.mouthOpen;
		gillL.yRot += 0.14f * breathe + 0.32f * state.mouthOpen;

		// Broad pectoral & pelvic fins scull smoothly
		float finWave = Mth.sin(age * 0.22f);
		pecR.zRot += -0.22f * finWave * (1.0f - 0.4f * swim);
		pecL.zRot += 0.22f * finWave * (1.0f - 0.4f * swim);
		pecR.yRot += -0.32f * swim;
		pecL.yRot += 0.32f * swim;
		pelvicR.zRot -= 0.14f * Mth.sin(age * 0.22f + 1.0f);
		pelvicL.zRot += 0.14f * Mth.sin(age * 0.22f + 1.0f);

		// Dorsal fins bristle during attacks
		float bristle = (windup || lurePulse || maelstrom) ? 0.22f : 0.0f;
		dorsal.xRot += bristle + 0.04f * Mth.sin(age * 0.18f);
		dorsal2.yRot += amp * 0.12f * Mth.sin(phase - 1.1f);

		// 4+ sweeping whiskers lag gracefully with swimming wave
		barbelR1.yRot += 0.35f * swim + 0.12f * Mth.sin(age * 0.09f) - amp * 0.1f * Mth.sin(phase - 0.4f);
		barbelR1.xRot += 0.10f * Mth.sin(age * 0.07f);
		barbelR2.yRot += 0.20f * Mth.sin(age * 0.09f - 0.9f) - amp * 0.14f * Mth.sin(phase - 1.1f);

		barbelL1.yRot += -0.35f * swim + 0.12f * Mth.sin(age * 0.09f + 1.9f) - amp * 0.1f * Mth.sin(phase - 0.4f);
		barbelL1.xRot += 0.10f * Mth.sin(age * 0.07f + 1.9f);
		barbelL2.yRot += 0.20f * Mth.sin(age * 0.09f + 1.0f) - amp * 0.14f * Mth.sin(phase - 1.1f);

		float chinWave = 0.16f * Mth.sin(age * 0.12f) + 0.28f * swim;
		chinR1.xRot += chinWave;
		chinL1.xRot += -chinWave * 0.5f + 0.28f * swim;
		chinR0.xRot += 0.14f * Mth.sin(age * 0.13f + 0.8f) + 0.22f * swim;
		chinL0.xRot += 0.14f * Mth.sin(age * 0.13f + 2.2f) + 0.22f * swim;
	}
}
