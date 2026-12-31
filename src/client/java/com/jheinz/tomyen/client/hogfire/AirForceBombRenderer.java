package com.jheinz.tomyen.client.hogfire;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.hogfire.AirForceBombEntity;

/** Renders the Cow Carpet Bomber's falling red-and-white TNT/milk-canister aerial bomb with stabilizing tail fins. */
public class AirForceBombRenderer extends EntityRenderer<AirForceBombEntity, AirForceBombRenderer.BombState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("air_force_bomb"), "main");
	private static final Identifier TEXTURE = MyMod.id("textures/entity/hogfire/air_force_bomb.png");
	private static final RenderType TYPE = RenderTypes.entityCutout(TEXTURE);

	private final BombModel model;

	public AirForceBombRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.model = new BombModel(context.bakeLayer(LAYER));
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("bomb", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-3.0f, -4.0f, -3.0f, 6.0f, 8.0f, 6.0f)
				.texOffs(26, 0).addBox(-2.0f, 4.0f, -2.0f, 4.0f, 2.0f, 4.0f)
				.texOffs(26, 8).addBox(-2.0f, -6.0f, -2.0f, 4.0f, 2.0f, 4.0f)
				.texOffs(0, 16).addBox(-4.0f, -7.0f, -0.5f, 8.0f, 3.0f, 1.0f)
				.texOffs(20, 16).addBox(-0.5f, -7.0f, -4.0f, 1.0f, 3.0f, 8.0f),
				PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public BombState createRenderState() {
		return new BombState();
	}

	@Override
	public void extractRenderState(AirForceBombEntity entity, BombState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.yRot = Mth.lerp(partialTicks, entity.yRotO, entity.getYRot());
		state.xRot = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
		state.spin = (entity.tickCount + partialTicks) * 14.0f;
	}

	@Override
	public void submit(BombState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.28f, 0.0f);
		poseStack.rotate(Axis.YP.rotationDegrees(state.yRot));
		poseStack.rotate(Axis.XP.rotationDegrees(90.0f - state.xRot));
		poseStack.rotate(Axis.YP.rotationDegrees(state.spin));
		poseStack.scale(0.85f, 0.85f, 0.85f);
		collector.submitModel(model, state, poseStack, TYPE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}

	public static class BombState extends EntityRenderState {
		public float yRot;
		public float xRot;
		public float spin;
	}

	private static class BombModel extends Model<BombState> {
		BombModel(ModelPart root) {
			super(root, RenderTypes::entityCutout);
		}
	}
}
