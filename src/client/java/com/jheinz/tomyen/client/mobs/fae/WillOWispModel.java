package com.jheinz.tomyen.client.mobs.fae;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

import com.jheinz.tomyen.MyMod;

/**
 * Will-o'-Wisp model: a glowing pale-cyan/teal spirit cube with crossed ethereal flame plumes above,
 * trailing wisps below, and 4 tiny orbiting mint/violet pixel wisps.
 */
public class WillOWispModel extends EntityModel<WillOWispRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("will_o_wisp"), "main");

	private final ModelPart core;
	private final ModelPart topFlameA;
	private final ModelPart topFlameB;
	private final ModelPart bottomTailA;
	private final ModelPart bottomTailB;
	private final ModelPart wisp1;
	private final ModelPart wisp2;
	private final ModelPart wisp3;
	private final ModelPart wisp4;

	public WillOWispModel(ModelPart root) {
		super(root, RenderTypes::entityTranslucent);
		core = root.getChild("core");
		topFlameA = core.getChild("top_flame_a");
		topFlameB = core.getChild("top_flame_b");
		bottomTailA = core.getChild("bottom_tail_a");
		bottomTailB = core.getChild("bottom_tail_b");
		wisp1 = root.getChild("wisp_1");
		wisp2 = root.getChild("wisp_2");
		wisp3 = root.getChild("wisp_3");
		wisp4 = root.getChild("wisp_4");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition core = root.addOrReplaceChild("core",
				CubeListBuilder.create()
						.texOffs(0, 0).addBox(-4.0f, -4.0f, -4.0f, 8.0f, 8.0f, 8.0f),
				PartPose.offset(0.0f, 16.0f, 0.0f));

		core.addOrReplaceChild("top_flame_a",
				CubeListBuilder.create()
						.texOffs(0, 18).addBox(-3.0f, -7.0f, -0.5f, 6.0f, 7.0f, 1.0f),
				PartPose.offsetAndRotation(0.0f, -4.0f, 0.0f, 0.0f, Mth.PI / 4.0f, 0.0f));
		core.addOrReplaceChild("top_flame_b",
				CubeListBuilder.create()
						.texOffs(0, 18).addBox(-3.0f, -7.0f, -0.5f, 6.0f, 7.0f, 1.0f),
				PartPose.offsetAndRotation(0.0f, -4.0f, 0.0f, 0.0f, -Mth.PI / 4.0f, 0.0f));

		core.addOrReplaceChild("bottom_tail_a",
				CubeListBuilder.create()
						.texOffs(16, 18).addBox(-2.5f, 0.0f, -0.5f, 5.0f, 6.0f, 1.0f),
				PartPose.offsetAndRotation(0.0f, 4.0f, 0.0f, 0.0f, Mth.PI / 4.0f, 0.0f));
		core.addOrReplaceChild("bottom_tail_b",
				CubeListBuilder.create()
						.texOffs(16, 18).addBox(-2.5f, 0.0f, -0.5f, 5.0f, 6.0f, 1.0f),
				PartPose.offsetAndRotation(0.0f, 4.0f, 0.0f, 0.0f, -Mth.PI / 4.0f, 0.0f));

		// 4 tiny orbiting mint/violet pixel cubes.
		root.addOrReplaceChild("wisp_1",
				CubeListBuilder.create().texOffs(34, 0).addBox(-1.5f, -1.5f, -1.5f, 3.0f, 3.0f, 3.0f),
				PartPose.offset(-8.0f, 15.0f, 0.0f));
		root.addOrReplaceChild("wisp_2",
				CubeListBuilder.create().texOffs(34, 8).addBox(-1.5f, -1.5f, -1.5f, 3.0f, 3.0f, 3.0f),
				PartPose.offset(8.0f, 18.0f, 0.0f));
		root.addOrReplaceChild("wisp_3",
				CubeListBuilder.create().texOffs(48, 0).addBox(-1.0f, -1.0f, -1.0f, 2.0f, 2.0f, 2.0f),
				PartPose.offset(6.0f, 10.5f, -4.0f));
		root.addOrReplaceChild("wisp_4",
				CubeListBuilder.create().texOffs(48, 6).addBox(-1.0f, -1.0f, -1.0f, 2.0f, 2.0f, 2.0f),
				PartPose.offset(-6.0f, 20.0f, 4.0f));

		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(WillOWispRenderState state) {
		super.setupAnim(state);
		float age = state.ageInTicks;
		float speedMul = state.luring ? 1.85f : 1.0f;
		float bob = Mth.sin(age * 0.14f) * 1.4f;

		core.y = 16.0f + bob;
		core.yRot = state.yRot * Mth.DEG_TO_RAD * 0.6f;
		core.xRot = state.xRot * Mth.DEG_TO_RAD * 0.4f + Mth.sin(age * 0.1f) * 0.08f;
		core.zRot = Mth.cos(age * 0.09f) * 0.08f;

		float flicker = Mth.sin(age * 0.35f) * 0.12f;
		topFlameA.xRot = flicker;
		topFlameB.zRot = -flicker;
		bottomTailA.xRot = -flicker * 1.2f;
		bottomTailB.zRot = flicker * 1.2f;

		// Smooth 3D orbits for the 4 tiny pixel wisps around the floating core.
		float t = age * 0.085f * speedMul;
		orbit(wisp1, t, 8.2f, 15.2f + bob, 1.8f, 0.0f);
		orbit(wisp2, t + Mth.PI, 8.5f, 17.8f + bob, 2.0f, 1.1f);
		orbit(wisp3, -t * 1.35f + 0.9f, 6.8f, 11.2f + bob, 1.6f, 2.2f);
		orbit(wisp4, -t * 1.2f + 4.1f, 6.4f, 19.6f + bob, 1.5f, 3.4f);
	}

	private static void orbit(ModelPart part, float angle, float radius, float baseY, float vertAmp, float phase) {
		part.x = Mth.cos(angle) * radius;
		part.z = Mth.sin(angle) * radius;
		part.y = baseY + Mth.sin(angle * 1.5f + phase) * vertAmp;
		part.yRot = -angle;
		part.xRot = angle * 0.7f;
	}
}
