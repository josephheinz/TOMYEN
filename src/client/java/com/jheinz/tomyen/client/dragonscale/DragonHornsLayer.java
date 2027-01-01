package com.jheinz.tomyen.client.dragonscale;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.dragonscale.Dragonscales;
import com.jheinz.tomyen.exoskeleton.ExoSockets;
import com.jheinz.tomyen.wyvern.WyvernElement;
import com.jheinz.tomyen.wyvern.Wyverns;

/**
 * The dragonscale helmet's horns, which the flat armor texture can't give it: two ridged horns rising from the top
 * corners of the helmet and sweeping back and out, four cubes in all. They follow the wearer's head, worn or with the helmet socketed in an exoskeleton. Not on babies,
 * whose armor is a different shape.
 */
public class DragonHornsLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("dragonscale_horns"), "main");
	private static final RenderType BASE_RENDER_TYPE = RenderTypes.armorCutoutNoCull(
			MyMod.id("textures/entity/equipment/dragonscale_horns.png"));
	private static final RenderType QUAKE_RENDER_TYPE = RenderTypes.armorCutoutNoCull(
			MyMod.id("textures/entity/equipment/quakescale_horns.png"));
	private static final RenderType EMBER_RENDER_TYPE = RenderTypes.armorCutoutNoCull(
			MyMod.id("textures/entity/equipment/emberscale_horns.png"));
	private static final RenderType GLACIER_RENDER_TYPE = RenderTypes.armorCutoutNoCull(
			MyMod.id("textures/entity/equipment/glacierscale_horns.png"));
	private static final RenderType STORM_RENDER_TYPE = RenderTypes.armorCutoutNoCull(
			MyMod.id("textures/entity/equipment/stormscale_horns.png"));

	private final ModelPart horns;

	public DragonHornsLayer(RenderLayerParent<S, M> renderer, EntityModelSet models) {
		super(renderer);
		this.horns = models.bakeLayer(LAYER);
	}

	/**
	 * In head space: the head is x -4..4, y -8..0 (up is -y), z -4..4 (the face at -z), and the helmet stands a pixel
	 * out from it. Each horn is a thick base and a thinner tip, each bent further back.
	 */
	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		for (int sign = -1; sign <= 1; sign += 2) {
			PartDefinition base = root.addOrReplaceChild(sign < 0 ? "right_horn" : "left_horn",
					CubeListBuilder.create().texOffs(0, 0).addBox(-1.0f, -4.0f, -1.0f, 2.0f, 4.0f, 2.0f),
					PartPose.offsetAndRotation(sign * 3.6f, -8.2f, 0.5f, -0.75f, 0.0f, sign * 0.35f));
			base.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 6).addBox(-0.5f, -3.0f, -0.5f, 1.0f, 3.0f, 1.0f),
					PartPose.offsetAndRotation(0.0f, -3.7f, 0.0f, -0.65f, 0.0f, sign * 0.15f));
		}
		return LayerDefinition.create(mesh, 16, 16);
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
		if (state.isBaby || !getParentModel().head.visible) {
			return;
		}
		RenderType type = hornRenderType(state);
		if (type == null) {
			return;
		}
		poseStack.pushPose();
		getParentModel().head.translateAndRotate(poseStack);
		collector.submitModelPart(horns, poseStack, type, light, OverlayTexture.NO_OVERLAY, null, -1, state.outlineColor);
		poseStack.popPose();
	}

	private static RenderType hornRenderType(HumanoidRenderState state) {
		var head = state.headEquipment.isEmpty()
				? ExoSockets.armor(state.chestEquipment, EquipmentSlot.HEAD)
				: state.headEquipment;
		if (head.is(Dragonscales.HELMET)) {
			return BASE_RENDER_TYPE;
		}
		WyvernElement element = Wyverns.helmetElement(head);
		if (element == null) {
			head = ExoSockets.armor(state.chestEquipment, EquipmentSlot.HEAD);
			if (head.is(Dragonscales.HELMET)) {
				return BASE_RENDER_TYPE;
			}
			element = Wyverns.helmetElement(head);
		}
		if (element == null) {
			return null;
		}
		return switch (element) {
			case EARTH -> QUAKE_RENDER_TYPE;
			case FIRE -> EMBER_RENDER_TYPE;
			case ICE -> GLACIER_RENDER_TYPE;
			case LIGHTNING -> STORM_RENDER_TYPE;
		};
	}
}
