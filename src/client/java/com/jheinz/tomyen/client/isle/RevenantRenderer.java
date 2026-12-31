package com.jheinz.tomyen.client.isle;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;

import org.jspecify.annotations.Nullable;

import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.client.isle.shade.GhostSubmitCollector;
import com.jheinz.tomyen.isle.Revenant;

/**
 * Draws a Revenant using the Isle Ghost Shader:
 * <ol>
 *   <li>Translucent smoky dark-teal spectral body with animated vertical sine-wave shimmer alpha;</li>
 *   <li>Worn armor &amp; headgear converted into matching smoky translucent ghost geometry with glowing cyan-aqua rims;</li>
 *   <li>Tight {@code 1.045x} glowing cyan-aqua Fresnel-rim shell ({@link IsleGhostShader#rimRenderType});</li>
 *   <li>Outer rising vertical spectral shimmer veil ({@link IsleGhostShader#shimmerRenderType});</li>
 *   <li>Crisp full-bright glowing cyan-white eyes.</li>
 * </ol>
 */
public class RevenantRenderer extends LivingEntityRenderer<Revenant, AvatarRenderState, PlayerModel> {
	public static final ModelLayerLocation RIM = new ModelLayerLocation(MyMod.id("revenant"), "rim");
	public static final ModelLayerLocation RIM_SLIM = new ModelLayerLocation(MyMod.id("revenant"), "rim_slim");
	public static final ModelLayerLocation AURA = new ModelLayerLocation(MyMod.id("revenant"), "aura");
	public static final ModelLayerLocation AURA_SLIM = new ModelLayerLocation(MyMod.id("revenant"), "aura_slim");

	/** Tight Fresnel-rim shell (~1.045x body) hugging the silhouette cleanly. */
	private static final CubeDeformation RIM_INFLATE = new CubeDeformation(0.36f);
	/** Outer rising spectral shimmer veil sitting cleanly outside the tight rim. */
	private static final CubeDeformation AURA_INFLATE = new CubeDeformation(0.72f);

	private static final Identifier EYES_TEXTURE = MyMod.id("textures/entity/revenant/revenant_eyes.png");
	private static final RenderType EYES = RenderTypes.entityTranslucentEmissive(EYES_TEXTURE);

	/** Smoky dark-teal spectral body tint per depth (Shore, Hollows, Abyss) matching the Isle Ghost Shader palette. */
	private static final float[][] BODY_TINT = {
			{0.26f, 0.58f, 0.68f},
			{0.20f, 0.52f, 0.66f},
			{0.18f, 0.38f, 0.64f}
	};
	/** Bright cyan-aqua Fresnel rim glow tint per depth. */
	private static final float[][] RIM_TINT = {
			{0.42f, 0.96f, 1.00f},
			{0.34f, 0.92f, 1.00f},
			{0.44f, 0.78f, 1.00f}
	};
	private static final float[] ALPHA = {0.66f, 0.60f, 0.54f};

	private final PlayerModel wide;
	private final PlayerModel slim;
	private final PlayerModel wideRim;
	private final PlayerModel slimRim;
	private final PlayerModel wideAura;
	private final PlayerModel slimAura;
	private final PlayerSkinRenderCache skins;

	public RevenantRenderer(EntityRendererProvider.Context context) {
		super(context, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
		wide = model;
		slim = new PlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
		wideRim = new ShellModel(context.bakeLayer(RIM), false);
		slimRim = new ShellModel(context.bakeLayer(RIM_SLIM), true);
		wideAura = new ShellModel(context.bakeLayer(AURA), false);
		slimAura = new ShellModel(context.bakeLayer(AURA_SLIM), true);
		skins = context.getPlayerSkinRenderCache();

		// Wrap armor & custom head layers in the Ghost Shader so worn gear glows with the same smoky teal + cyan rim!
		addLayer(new SpectralLayerWrapper(this,
				new HumanoidArmorLayer<>(this, ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), part -> new PlayerModel(part, false)),
						context.getEquipmentRenderer())));
		addLayer(new PlayerItemInHandLayer<>(this));
		addLayer(new SpectralLayerWrapper(this,
				new CustomHeadLayer<>(this, context.getModelSet(), context.getPlayerSkinRenderCache())));
		addLayer(new EyesLayer(this));
		addLayer(new FresnelRimLayer(this));
		addLayer(new ShimmerVeilLayer(this));
	}

	public static LayerDefinition createRim(boolean slimArms) {
		return LayerDefinition.create(PlayerModel.createMesh(RIM_INFLATE, slimArms), 64, 64);
	}

	public static LayerDefinition createAura(boolean slimArms) {
		return LayerDefinition.create(PlayerModel.createMesh(AURA_INFLATE, slimArms), 64, 64);
	}

	@Override
	public AvatarRenderState createRenderState() {
		return new RevenantRenderState();
	}

	@Override
	public void extractRenderState(Revenant revenant, AvatarRenderState avatar, float partialTicks) {
		super.extractRenderState(revenant, avatar, partialTicks);
		RevenantRenderState state = (RevenantRenderState) avatar;
		HumanoidMobRenderer.extractHumanoidRenderState(revenant, state, partialTicks, itemModelResolver);
		state.skin = skins.getOrDefault(revenant.profile()).playerSkin();
		state.slim = state.skin.model() == PlayerModelType.SLIM;
		state.leftArmPose = armPose(revenant, HumanoidArm.LEFT);
		state.rightArmPose = armPose(revenant, HumanoidArm.RIGHT);
		state.id = revenant.getId();
		state.depth = revenant.depth().index;
		state.forming = revenant.forming(partialTicks);
		float shimmer = IsleGhostShader.spectralShimmer(state.ageInTicks, revenant.getId());
		state.alpha = Mth.clamp(ALPHA[Mth.clamp(state.depth, 0, 2)] * shimmer * (1.0f - state.forming * 0.85f), 0.05f, 0.92f);
	}

	private static HumanoidModel.ArmPose armPose(Revenant revenant, HumanoidArm arm) {
		boolean main = revenant.getMainArm() == arm;
		ItemStack stack = main ? revenant.getMainHandItem() : revenant.getOffhandItem();
		ItemStack mainItem = revenant.getMainHandItem();
		if (!main && (mainItem.getItem() instanceof GunItem || mainItem.getItem() instanceof CrossbowItem)) {
			return stack.isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
		}
		if (stack.isEmpty()) {
			return HumanoidModel.ArmPose.EMPTY;
		}
		if (stack.getItem() instanceof GunItem) {
			return HumanoidModel.ArmPose.CROSSBOW_HOLD;
		}
		if (main && revenant.isUsingItem()) {
			ItemUseAnimation use = stack.getUseAnimation();
			if (use == ItemUseAnimation.BOW) {
				return HumanoidModel.ArmPose.BOW_AND_ARROW;
			}
			if (use == ItemUseAnimation.CROSSBOW) {
				return HumanoidModel.ArmPose.CROSSBOW_CHARGE;
			}
		}
		if (stack.getItem() instanceof CrossbowItem) {
			return HumanoidModel.ArmPose.CROSSBOW_HOLD;
		}
		return HumanoidModel.ArmPose.ITEM;
	}

	@Override
	public void submit(AvatarRenderState avatar, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		RevenantRenderState state = (RevenantRenderState) avatar;
		model = state.slim ? slim : wide;
		poseStack.pushPose();
		poseStack.translate(0.0f, -1.6f * state.forming * state.forming, 0.0f);
		super.submit(avatar, poseStack, collector, camera);
		poseStack.popPose();
	}

	@Override
	public Identifier getTextureLocation(AvatarRenderState state) {
		return state.skin.body().texturePath();
	}

	@Override
	protected @Nullable RenderType getRenderType(AvatarRenderState state, boolean bodyVisible, boolean forceTransparent, boolean glowing) {
		Identifier texture = getTextureLocation(state);
		if (!bodyVisible && !forceTransparent) {
			return glowing ? RenderTypes.outline(texture) : null;
		}
		return RenderTypes.entityTranslucent(texture);
	}

	@Override
	protected int getModelTint(AvatarRenderState avatar) {
		RevenantRenderState state = (RevenantRenderState) avatar;
		float[] tint = BODY_TINT[Mth.clamp(state.depth, 0, 2)];
		return ARGB.colorFromFloat(state.alpha, tint[0], tint[1], tint[2]);
	}

	@Override
	protected float getShadowRadius(AvatarRenderState state) {
		return super.getShadowRadius(state) * 0.45f * (1.0f - ((RevenantRenderState) state).forming);
	}

	@Override
	protected void scale(AvatarRenderState state, PoseStack poseStack) {
		poseStack.scale(0.9375f, 0.9375f, 0.9375f);
	}

	@Override
	protected boolean shouldShowName(Revenant revenant, double distanceToCameraSq) {
		return false;
	}

	/** Routes armor &amp; headgear through {@link GhostSubmitCollector} so worn Revenant gear looks spectral with cyan-aqua rims! */
	private static final class SpectralLayerWrapper extends RenderLayer<AvatarRenderState, PlayerModel> {
		private final RenderLayer<AvatarRenderState, PlayerModel> inner;

		SpectralLayerWrapper(RevenantRenderer renderer, RenderLayer<AvatarRenderState, PlayerModel> inner) {
			super(renderer);
			this.inner = inner;
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState avatar, float yRot, float xRot) {
			RevenantRenderState state = (RevenantRenderState) avatar;
			if (state.isInvisible) {
				return;
			}
			int depth = Mth.clamp(state.depth, 0, 2);
			float[] bTint = BODY_TINT[depth];
			float[] rTint = RIM_TINT[depth];
			float solid = 1.0f - state.forming;
			int bodyColor = ARGB.colorFromFloat(Mth.clamp(state.alpha * 1.08f, 0.08f, 0.88f), bTint[0], bTint[1], bTint[2]);
			int rimColor = IsleGhostShader.packRimTint(rTint[0], rTint[1], rTint[2],
					(0.68f + 0.12f * depth) * IsleGhostShader.rimPulse(state.ageInTicks, state.id) * solid);
			int shimmerColor = IsleGhostShader.packShimmerTint(rTint[0], rTint[1], rTint[2], 0.34f * solid);
			SubmitNodeCollector ghost = new GhostSubmitCollector(collector, bodyColor, rimColor, shimmerColor, state.ageInTicks, state.id);
			inner.submit(poseStack, ghost, light, avatar, yRot, xRot);
		}
	}

	/** Full-bright glowing cyan-white eyes in the sockets. */
	private static class EyesLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
		EyesLayer(RevenantRenderer renderer) {
			super(renderer);
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState avatar, float yRot, float xRot) {
			RevenantRenderState state = (RevenantRenderState) avatar;
			if (state.isInvisible) {
				return;
			}
			float pulse = 0.88f + 0.12f * Mth.sin(state.ageInTicks * 0.18f + state.id);
			float glow = Mth.clamp((0.92f + 0.08f * state.depth) * pulse * (1.0f - state.forming), 0.0f, 1.0f);
			collector.order(1).submitModel(getParentModel(), state, poseStack, EYES, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
					ARGB.colorFromFloat(glow, 0.82f, 0.99f, 1.0f), null, state.outlineColor);
		}
	}

	/** Tight {@code 1.045x} luminous cyan-aqua Fresnel-rim shell outlining the Revenant silhouette. */
	private class FresnelRimLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
		FresnelRimLayer(RevenantRenderer renderer) {
			super(renderer);
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState avatar, float yRot, float xRot) {
			RevenantRenderState state = (RevenantRenderState) avatar;
			if (state.isInvisible) {
				return;
			}
			PlayerModel rim = state.slim ? slimRim : wideRim;
			int depth = Mth.clamp(state.depth, 0, 2);
			float[] rgb = RIM_TINT[depth];
			float strength = (0.72f + 0.10f * depth) * IsleGhostShader.rimPulse(state.ageInTicks, state.id) * (1.0f - state.forming);
			collector.order(2).submitModel(rim, state, poseStack, IsleGhostShader.rimRenderType(state.ageInTicks, state.id),
					LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
					IsleGhostShader.packRimTint(rgb[0], rgb[1], rgb[2], strength), null, state.outlineColor);
		}
	}

	/** Outer gentle rising vertical spectral shimmer veil. */
	private class ShimmerVeilLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
		ShimmerVeilLayer(RevenantRenderer renderer) {
			super(renderer);
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState avatar, float yRot, float xRot) {
			RevenantRenderState state = (RevenantRenderState) avatar;
			if (state.isInvisible) {
				return;
			}
			PlayerModel aura = state.slim ? slimAura : wideAura;
			int depth = Mth.clamp(state.depth, 0, 2);
			float[] rgb = RIM_TINT[depth];
			float alpha = (0.36f + 0.06f * depth) * IsleGhostShader.spectralShimmer(state.ageInTicks, state.id) * (1.0f - state.forming);
			collector.order(3).submitModel(aura, state, poseStack, IsleGhostShader.shimmerRenderType(state.ageInTicks, state.id),
					LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
					IsleGhostShader.packShimmerTint(rgb[0], rgb[1], rgb[2], alpha), null, state.outlineColor);
		}
	}

	/** Inflated shell of the base body cubes (hiding outer skin overlays to prevent coplanar fighting). */
	private static final class ShellModel extends PlayerModel {
		ShellModel(net.minecraft.client.model.geom.ModelPart root, boolean slim) {
			super(root, slim);
		}

		@Override
		public void setupAnim(AvatarRenderState state) {
			super.setupAnim(state);
			hat.visible = false;
			jacket.visible = false;
			leftSleeve.visible = false;
			rightSleeve.visible = false;
			leftPants.visible = false;
			rightPants.visible = false;
		}
	}
}
