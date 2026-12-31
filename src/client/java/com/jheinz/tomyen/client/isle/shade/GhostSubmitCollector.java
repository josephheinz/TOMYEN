package com.jheinz.tomyen.client.isle.shade;

import java.lang.reflect.RecordComponent;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.blaze3d.vertex.PoseStack;

import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.jheinz.tomyen.client.isle.IsleGhostShader;
import com.jheinz.tomyen.client.isle.mixin.RenderSetupAccessor;
import com.jheinz.tomyen.client.isle.mixin.RenderTypeAccessor;

/**
 * Volumetric MC 26.3 Isle Ghost Shader collector that transforms ANY mob's (or armor layer's) submitted geometry into:
 * <ol>
 *   <li><b>Smoky dark-teal spectral core</b> ({@code entityTranslucent} / {@code entityTranslucentCull}) with animated vertical shimmer alpha;</li>
 *   <li><b>Inflated ({@code 1.045x}) glowing cyan-aqua Fresnel-rim aura</b> ({@link RenderTypes#energySwirl} with {@code ghost_rim.png});</li>
 *   <li><b>Rising vertical spectral shimmer veil</b> ({@link RenderTypes#breezeWind} with {@code ghost_shimmer.png});</li>
 *   <li><b>Full-bright emissive glowing cyan eyes</b> for any existing blending/eye layers on the mob!</li>
 * </ol>
 */
public final class GhostSubmitCollector implements SubmitNodeCollector {
	private static final int MIN_BLOCK_LIGHT = 11;
	private static final int EYE_GLOW_TINT = 0xFFCCF9FF;
	private static final Map<RenderType, Optional<RenderType>> GHOSTS = new IdentityHashMap<>();

	private final SubmitNodeCollector delegate;
	private final Ordered ordered;

	public GhostSubmitCollector(SubmitNodeCollector delegate, int bodyTint, int rimTint, int shimmerTint,
			float ageInTicks, int entitySeed) {
		this.delegate = delegate;
		this.ordered = new Ordered(delegate, delegate, bodyTint, rimTint, shimmerTint, ageInTicks, entitySeed);
	}

	/** The see-through version of a render type, or empty if it can't be drawn as a ghost. */
	static Optional<RenderType> ghost(RenderType type) {
		if (type.isOutline() || type.hasBlending()) {
			return Optional.of(type);
		}
		Optional<RenderType> cached = GHOSTS.get(type);
		if (cached != null) {
			return cached;
		}
		if (GHOSTS.size() > 1024) {
			GHOSTS.clear();
		}
		Optional<RenderType> ghost = texture(type).map(texture -> type.pipeline().isCull() ? RenderTypes.entityTranslucentCull(texture)
				: RenderTypes.entityTranslucent(texture));
		GHOSTS.put(type, ghost);
		return ghost;
	}

	private static Optional<Identifier> texture(RenderType type) {
		try {
			Map<String, ?> textures = ((RenderSetupAccessor) (Object) ((RenderTypeAccessor) type).tomyen$state()).tomyen$textures();
			Object binding = textures.get("Sampler0");
			if (binding == null || !binding.getClass().isRecord()) {
				return Optional.empty();
			}
			RecordComponent[] components = binding.getClass().getRecordComponents();
			var accessor = components[0].getAccessor();
			accessor.setAccessible(true);
			return accessor.invoke(binding) instanceof Identifier id ? Optional.of(id) : Optional.empty();
		} catch (ReflectiveOperationException | RuntimeException e) {
			return Optional.empty();
		}
	}

	@Override
	public OrderedSubmitNodeCollector order(int order) {
		return new Ordered(delegate, delegate.order(order), ordered.bodyTint, ordered.rimTint,
				ordered.shimmerTint, ordered.ageInTicks, ordered.entitySeed);
	}

	@Override
	public void submitShadow(PoseStack poseStack, float radius, List<EntityRenderState.ShadowPiece> pieces) {
	}

	@Override
	public void submitNameTag(PoseStack poseStack, @Nullable Vec3 nameTagAttachment, int offset, Component name, boolean seeThrough, int lightCoords,
			CameraRenderState camera) {
	}

	@Override
	public void submitText(PoseStack poseStack, float x, float y, FormattedCharSequence string, boolean dropShadow, Font.DisplayMode displayMode,
			int lightCoords, int color, int backgroundColor, int outlineColor) {
	}

	@Override
	public void submitTextBackground(PoseStack poseStack, float x0, float y0, float x1, float y1, int color, Font.DisplayMode displayMode,
			int lightCoords) {
	}

	@Override
	public void submitFlame(PoseStack poseStack, EntityRenderState renderState, Quaternionf rotation) {
	}

	@Override
	public void submitLeash(PoseStack poseStack, EntityRenderState.LeashState leashState) {
	}

	@Override
	public <S> void submitModel(Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords, int overlayCoords,
			int tintedColor, @Nullable UvMapping uvMapping, int outlineColor) {
		ordered.submitModel(model, state, poseStack, renderType, lightCoords, overlayCoords, tintedColor, uvMapping, outlineColor);
	}

	@Override
	public <S> void submitCrumblingOverlay(Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords,
			int overlayCoords, int tintedColor, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
	}

	@Override
	public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState movingBlockRenderState, int outlineColor) {
	}

	@Override
	public void submitBlockModel(PoseStack poseStack, RenderType renderType, List<BlockStateModelPart> parts, int[] tintLayers, int lightCoords,
			int overlayCoords, int outlineColor) {
	}

	@Override
	public void submitBreakingBlockModel(PoseStack poseStack, List<BlockStateModelPart> parts, int progress, boolean isBlockTranslucent) {
	}

	@Override
	public void submitShapeOutline(PoseStack poseStack, VoxelShape shape, RenderType renderType, int color, float width, boolean afterTerrain) {
	}

	@Override
	public void submitItem(PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords, int outlineColor,
			int[] tintLayers, ItemQuads quads, ItemStackRenderState.FoilType foilType) {
		ordered.submitItem(poseStack, displayContext, lightCoords, overlayCoords, outlineColor, tintLayers, quads, foilType);
	}

	@Override
	public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, CustomGeometryRenderer customGeometryRenderer) {
		ordered.submitCustomGeometry(poseStack, renderType, customGeometryRenderer);
	}

	@Override
	public void submitQuadParticleGroup(QuadParticleRenderState particles) {
		delegate.submitQuadParticleGroup(particles);
	}

	@Override
	public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean onTop) {
	}

	private static final class Ordered implements OrderedSubmitNodeCollector {
		private final SubmitNodeCollector root;
		private final OrderedSubmitNodeCollector delegate;
		private final int bodyTint;
		private final int rimTint;
		private final int shimmerTint;
		private final float ageInTicks;
		private final int entitySeed;

		Ordered(SubmitNodeCollector root, OrderedSubmitNodeCollector delegate, int bodyTint, int rimTint,
				int shimmerTint, float ageInTicks, int entitySeed) {
			this.root = root;
			this.delegate = delegate;
			this.bodyTint = bodyTint;
			this.rimTint = rimTint;
			this.shimmerTint = shimmerTint;
			this.ageInTicks = ageInTicks;
			this.entitySeed = entitySeed;
		}

		private static int glow(int lightCoords) {
			return LightCoordsUtil.pack(Math.max(MIN_BLOCK_LIGHT, LightCoordsUtil.block(lightCoords)), LightCoordsUtil.sky(lightCoords));
		}

		@Override
		public <S> void submitModel(Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords, int overlayCoords,
				int tintedColor, @Nullable UvMapping uvMapping, int outlineColor) {
			if (renderType.isOutline()) {
				delegate.submitModel(model, state, poseStack, renderType, lightCoords, overlayCoords, tintedColor, uvMapping, outlineColor);
				return;
			}
			// Existing eye / emissive / blending layers: boost to crisp full-bright ghostly cyan!
			if (renderType.hasBlending()) {
				int eyeColor = ARGB.multiply(tintedColor, EYE_GLOW_TINT);
				delegate.submitModel(model, state, poseStack, renderType, LightCoordsUtil.FULL_BRIGHT, overlayCoords,
						eyeColor, uvMapping, outlineColor);
				return;
			}

			Optional<RenderType> ghost = ghost(renderType);
			if (ghost.isEmpty()) {
				return;
			}

			// Pass 1: Smoky dark-teal translucent spectral core
			int coreColor = ARGB.multiply(tintedColor, bodyTint);
			delegate.submitModel(model, state, poseStack, ghost.get(), glow(lightCoords), overlayCoords,
					coreColor, uvMapping, outlineColor);

			// Pass 2: Inflated (1.045x) glowing cyan-aqua Fresnel-rim aura shell (additive energySwirl)
			if (ARGB.alpha(rimTint) > 0 && ((rimTint & 0x00FFFFFF) != 0)) {
				poseStack.pushPose();
				// Scale around approximate model torso height (y = 0.75 in inverted entity model space) so feet stay anchored!
				poseStack.translate(0.0f, 0.75f, 0.0f);
				poseStack.scale(IsleGhostShader.RIM_INFLATE_SCALE, IsleGhostShader.RIM_INFLATE_SCALE, IsleGhostShader.RIM_INFLATE_SCALE);
				poseStack.translate(0.0f, -0.75f, 0.0f);
				root.order(1).submitModel(model, state, poseStack, IsleGhostShader.rimRenderType(ageInTicks, entitySeed),
						LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, rimTint, uvMapping, outlineColor);
				poseStack.popPose();
			}

			// Pass 3: Gentle rising vertical spectral shimmer veil
			if (ARGB.alpha(shimmerTint) > 4) {
				poseStack.pushPose();
				poseStack.translate(0.0f, 0.75f, 0.0f);
				poseStack.scale(IsleGhostShader.SHIMMER_INFLATE_SCALE, IsleGhostShader.SHIMMER_INFLATE_SCALE, IsleGhostShader.SHIMMER_INFLATE_SCALE);
				poseStack.translate(0.0f, -0.75f, 0.0f);
				root.order(2).submitModel(model, state, poseStack, IsleGhostShader.shimmerRenderType(ageInTicks, entitySeed),
						LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, shimmerTint, uvMapping, outlineColor);
				poseStack.popPose();
			}
		}

		@Override
		public void submitItem(PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords, int outlineColor,
				int[] tintLayers, ItemQuads quads, ItemStackRenderState.FoilType foilType) {
			delegate.submitItem(poseStack, displayContext, LightCoordsUtil.FULL_BRIGHT, overlayCoords, outlineColor, tintLayers, quads, foilType);
		}

		@Override
		public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, CustomGeometryRenderer customGeometryRenderer) {
			if (renderType.hasBlending()) {
				delegate.submitCustomGeometry(poseStack, renderType, customGeometryRenderer);
			}
		}

		@Override
		public void submitShadow(PoseStack poseStack, float radius, List<EntityRenderState.ShadowPiece> pieces) {
		}

		@Override
		public void submitNameTag(PoseStack poseStack, @Nullable Vec3 nameTagAttachment, int offset, Component name, boolean seeThrough,
				int lightCoords, CameraRenderState camera) {
		}

		@Override
		public void submitText(PoseStack poseStack, float x, float y, FormattedCharSequence string, boolean dropShadow, Font.DisplayMode displayMode,
				int lightCoords, int color, int backgroundColor, int outlineColor) {
		}

		@Override
		public void submitTextBackground(PoseStack poseStack, float x0, float y0, float x1, float y1, int color, Font.DisplayMode displayMode,
				int lightCoords) {
		}

		@Override
		public void submitFlame(PoseStack poseStack, EntityRenderState renderState, Quaternionf rotation) {
		}

		@Override
		public void submitLeash(PoseStack poseStack, EntityRenderState.LeashState leashState) {
		}

		@Override
		public <S> void submitCrumblingOverlay(Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords,
				int overlayCoords, int tintedColor, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
		}

		@Override
		public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState movingBlockRenderState, int outlineColor) {
		}

		@Override
		public void submitBlockModel(PoseStack poseStack, RenderType renderType, List<BlockStateModelPart> parts, int[] tintLayers, int lightCoords,
				int overlayCoords, int outlineColor) {
		}

		@Override
		public void submitBreakingBlockModel(PoseStack poseStack, List<BlockStateModelPart> parts, int progress, boolean isBlockTranslucent) {
		}

		@Override
		public void submitShapeOutline(PoseStack poseStack, VoxelShape shape, RenderType renderType, int color, float width, boolean afterTerrain) {
		}

		@Override
		public void submitQuadParticleGroup(QuadParticleRenderState particles) {
			delegate.submitQuadParticleGroup(particles);
		}

		@Override
		public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean onTop) {
		}
	}
}
