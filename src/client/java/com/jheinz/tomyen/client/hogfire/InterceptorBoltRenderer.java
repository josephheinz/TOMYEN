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
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.hogfire.InterceptorBoltEntity;

/** Renders the Chicken Interceptor's feathered brass piercing dart bolts. */
public class InterceptorBoltRenderer extends EntityRenderer<InterceptorBoltEntity, InterceptorBoltRenderer.BoltState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("interceptor_bolt"), "main");
	private static final Identifier TEXTURE = MyMod.id("textures/entity/hogfire/interceptor_bolt.png");
	private static final RenderType TYPE = RenderTypes.entityCutout(TEXTURE);

	private final BoltModel model;

	public InterceptorBoltRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.model = new BoltModel(context.bakeLayer(LAYER));
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("bolt", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-1.0f, -1.0f, -5.0f, 2.0f, 2.0f, 10.0f)
				.texOffs(0, 14).addBox(-3.0f, -0.5f, 1.5f, 6.0f, 1.0f, 4.0f)
				.texOffs(0, 21).addBox(-0.5f, -3.0f, 1.5f, 1.0f, 6.0f, 4.0f),
				PartPose.ZERO);
		return LayerDefinition.create(mesh, 32, 32);
	}

	@Override
	protected int getBlockLightLevel(InterceptorBoltEntity entity, BlockPos pos) {
		return 15;
	}

	@Override
	public BoltState createRenderState() {
		return new BoltState();
	}

	@Override
	public void extractRenderState(InterceptorBoltEntity entity, BoltState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.yRot = Mth.lerp(partialTicks, entity.yRotO, entity.getYRot());
		state.xRot = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
	}

	@Override
	public void submit(BoltState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.12f, 0.0f);
		poseStack.rotate(Axis.YP.rotationDegrees(state.yRot - 180.0f));
		poseStack.rotate(Axis.XP.rotationDegrees(-state.xRot));
		poseStack.scale(0.65f, 0.65f, 0.65f);
		collector.submitModel(model, state, poseStack, TYPE, 0xF000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}

	public static class BoltState extends EntityRenderState {
		public float yRot;
		public float xRot;
	}

	private static class BoltModel extends Model<BoltState> {
		BoltModel(ModelPart root) {
			super(root, RenderTypes::entityCutout);
		}
	}
}
