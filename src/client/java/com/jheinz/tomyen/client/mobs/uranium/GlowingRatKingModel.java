package com.jheinz.tomyen.client.mobs.uranium;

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
 * Sculpted blocky model for the {@link com.jheinz.tomyen.mobs.uranium.GlowingRatKing}.
 *
 * <p>Holds 5 mutant rat hierarchies around a central braided tail knot and dynamically adapts its arrangement and
 * visible rat count by {@link GlowingRatKingRenderState#clusterSize}:
 * <ul>
 * <li>Size 3: full 5-rat radial ring bound to the central knot.</li>
 * <li>Size 2: 3-rat radial tangle bound to the knot.</li>
 * <li>Size 1: single forward-facing mutant rat with trailing tail.</li>
 * </ul>
 */
public class GlowingRatKingModel extends EntityModel<GlowingRatKingRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("glowing_rat_king"), "main");
	private static final int MAX_RATS = 5;

	private final ModelPart tailKnot;
	private final RatParts[] rats = new RatParts[MAX_RATS];

	private record RatParts(
			ModelPart root,
			ModelPart head,
			ModelPart tail,
			ModelPart legFL,
			ModelPart legFR,
			ModelPart legBL,
			ModelPart legBR) {
	}

	public GlowingRatKingModel(ModelPart root) {
		super(root);
		tailKnot = root.getChild("tail_knot");
		for (int i = 0; i < MAX_RATS; i++) {
			ModelPart ratRoot = root.getChild("rat_" + i);
			rats[i] = new RatParts(
					ratRoot,
					ratRoot.getChild("head"),
					ratRoot.getChild("tail"),
					ratRoot.getChild("leg_fl"),
					ratRoot.getChild("leg_fr"),
					ratRoot.getChild("leg_bl"),
					ratRoot.getChild("leg_br"));
		}
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// Central braided tail knot (visible for Size 2 & Size 3).
		PartDefinition knot = root.addOrReplaceChild("tail_knot",
				CubeListBuilder.create()
						.texOffs(0, 20).addBox(-2.0f, -1.0f, -2.0f, 4.0f, 2.0f, 4.0f),
				PartPose.offset(0.0f, 21.8f, 0.0f));
		knot.addOrReplaceChild("knot_strand_a",
				CubeListBuilder.create().texOffs(0, 28).addBox(-3.0f, -0.5f, -1.0f, 6.0f, 1.0f, 2.0f),
				PartPose.offsetAndRotation(0.0f, -0.4f, 0.0f, 0.0f, 0.0f, 0.08f));
		knot.addOrReplaceChild("knot_strand_b",
				CubeListBuilder.create().texOffs(0, 28).addBox(-3.0f, -0.5f, -1.0f, 6.0f, 1.0f, 2.0f),
				PartPose.offsetAndRotation(0.0f, 0.2f, 0.0f, 0.0f, Mth.PI / 3.0f, -0.08f));
		knot.addOrReplaceChild("knot_strand_c",
				CubeListBuilder.create().texOffs(0, 28).addBox(-3.0f, -0.5f, -1.0f, 6.0f, 1.0f, 2.0f),
				PartPose.offsetAndRotation(0.0f, -0.1f, 0.0f, 0.0f, 2.0f * Mth.PI / 3.0f, 0.05f));

		for (int i = 0; i < MAX_RATS; i++) {
			PartDefinition rat = root.addOrReplaceChild("rat_" + i,
					CubeListBuilder.create()
							.texOffs(0, 0).addBox(-2.5f, -5.0f, -3.0f, 5.0f, 4.0f, 7.0f)
							.texOffs(0, 12).addBox(-2.0f, -4.0f, 4.0f, 4.0f, 3.0f, 2.0f),
					PartPose.offset(0.0f, 24.0f, 0.0f));

			PartDefinition head = rat.addOrReplaceChild("head",
					CubeListBuilder.create()
							.texOffs(24, 0).addBox(-2.0f, -1.5f, -4.0f, 4.0f, 3.0f, 4.0f)
							.texOffs(24, 8).addBox(-1.0f, -0.5f, -6.0f, 2.0f, 2.0f, 2.0f)
							.texOffs(24, 13).addBox(-1.0f, 1.5f, -5.5f, 2.0f, 1.0f, 1.0f),
					PartPose.offset(0.0f, -3.5f, -3.0f));

			head.addOrReplaceChild("left_ear",
					CubeListBuilder.create().texOffs(34, 8).addBox(0.0f, -2.0f, -0.5f, 2.0f, 2.0f, 1.0f),
					PartPose.offsetAndRotation(1.5f, -1.5f, -1.5f, 0.0f, -0.2f, 0.28f));
			head.addOrReplaceChild("right_ear",
					CubeListBuilder.create().texOffs(34, 8).addBox(-2.0f, -2.0f, -0.5f, 2.0f, 2.0f, 1.0f),
					PartPose.offsetAndRotation(-1.5f, -1.5f, -1.5f, 0.0f, 0.2f, -0.28f));

			rat.addOrReplaceChild("tail",
					CubeListBuilder.create().texOffs(42, 0).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 5.0f),
					PartPose.offset(0.0f, -2.3f, 5.5f));

			rat.addOrReplaceChild("leg_fl",
					CubeListBuilder.create().texOffs(42, 8).addBox(-0.5f, 0.0f, -1.0f, 1.0f, 2.0f, 2.0f),
					PartPose.offset(2.2f, -2.0f, -2.0f));
			rat.addOrReplaceChild("leg_fr",
					CubeListBuilder.create().texOffs(42, 8).addBox(-0.5f, 0.0f, -1.0f, 1.0f, 2.0f, 2.0f),
					PartPose.offset(-2.2f, -2.0f, -2.0f));
			rat.addOrReplaceChild("leg_bl",
					CubeListBuilder.create().texOffs(42, 8).addBox(-0.5f, 0.0f, -1.0f, 1.0f, 2.0f, 2.0f),
					PartPose.offset(2.2f, -2.0f, 2.5f));
			rat.addOrReplaceChild("leg_br",
					CubeListBuilder.create().texOffs(42, 8).addBox(-0.5f, 0.0f, -1.0f, 1.0f, 2.0f, 2.0f),
					PartPose.offset(-2.2f, -2.0f, 2.5f));
		}

		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(GlowingRatKingRenderState state) {
		super.setupAnim(state);

		int size = state.clusterSize;
		int visibleRats = size >= 3 ? 5 : size == 2 ? 3 : 1;
		float age = state.ageInTicks;
		float walkPos = state.walkAnimationPos;
		float walkSpeed = Math.min(1.0f, state.walkAnimationSpeed);

		tailKnot.visible = visibleRats > 1;
		if (tailKnot.visible) {
			float knotScale = size >= 3 ? 1.0f : 0.85f;
			tailKnot.xScale = knotScale;
			tailKnot.yScale = knotScale;
			tailKnot.zScale = knotScale;
			tailKnot.yRot = Mth.sin(age * 0.08f) * 0.12f;
			tailKnot.y = 21.8f + Mth.sin(age * 0.22f) * 0.15f;
		}

		float ringRadius = visibleRats == 5 ? 7.2f : 6.0f;
		float clusterTwist = visibleRats > 1 ? Mth.sin(walkPos * 0.45f) * 0.14f * walkSpeed : 0.0f;

		for (int i = 0; i < MAX_RATS; i++) {
			RatParts r = rats[i];
			boolean active = i < visibleRats;
			r.root.visible = active;
			if (!active) {
				continue;
			}

			float phase = i * 1.25f;
			float scurry = Mth.sin(walkPos * 1.4f + phase) * 0.85f * walkSpeed;

			if (visibleRats == 1) {
				r.root.x = 0.0f;
				r.root.z = 0.0f;
				r.root.y = 24.0f - Math.abs(scurry) * 0.35f;
				r.root.yRot = 0.0f;
				r.head.yRot = state.yRot * Mth.DEG_TO_RAD * 0.85f;
				r.head.xRot = state.xRot * Mth.DEG_TO_RAD * 0.7f + Mth.sin(age * 0.35f) * 0.06f;
				r.tail.yRot = Mth.sin(age * 0.28f + walkPos * 0.9f) * 0.35f;
				r.tail.xRot = -0.08f;
			} else {
				float angle = i * (Mth.TWO_PI / visibleRats) + clusterTwist;
				r.root.x = -Mth.sin(angle) * ringRadius;
				r.root.z = -Mth.cos(angle) * ringRadius;
				r.root.y = 24.0f - Math.abs(Mth.sin(walkPos * 1.2f + phase)) * 0.35f * walkSpeed;
				r.root.yRot = angle;

				// Front rat tracks target slightly; all rats bob and sniff out of phase.
				float lookBlend = i == 0 ? 0.45f : 0.0f;
				r.head.yRot = state.yRot * Mth.DEG_TO_RAD * lookBlend + Mth.sin(age * 0.14f + phase) * 0.14f;
				r.head.xRot = state.xRot * Mth.DEG_TO_RAD * lookBlend + Mth.sin(age * 0.24f + phase) * 0.1f;
				// Tail reaches straight back into the central knot.
				r.tail.yRot = Mth.sin(age * 0.18f + phase) * 0.08f;
				r.tail.xRot = 0.04f;
			}

			r.legFL.xRot = scurry;
			r.legBR.xRot = scurry;
			r.legFR.xRot = -scurry;
			r.legBL.xRot = -scurry;
		}
	}
}
