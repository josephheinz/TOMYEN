package com.jheinz.tomyen.client.isle.shade;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.client.isle.IsleGhostShader;
import com.jheinz.tomyen.isle.shade.Shade;

/**
 * Draws an Isle Shade as the mob it was, passed through the volumetric Isle Ghost Shader ({@link GhostSubmitCollector}):
 * smoky dark-teal translucent spectral core + {@code 1.045x} glowing cyan-aqua Fresnel rim + rising vertical spectral shimmer!
 */
public class ShadeRenderer extends EntityRenderer<Shade, ShadeRenderState> {
	/** Smoky dark-teal spectral core tints per kind/depth. */
	private static final float[][] ECHO_TINT = {
			{0.28f, 0.62f, 0.72f},
			{0.22f, 0.54f, 0.68f},
			{0.20f, 0.40f, 0.68f}
	};
	private static final float[] TIDE_TINT = {0.24f, 0.66f, 0.68f};
	private static final float[] BOSS_TINT = {0.42f, 0.34f, 0.72f};
	private static final float[] PET_TINT  = {0.68f, 0.72f, 0.56f};

	/** Bright glowing Fresnel-rim edge tints per kind. */
	private static final float[] ECHO_RIM  = {0.40f, 0.96f, 1.00f};
	private static final float[] TIDE_RIM  = {0.38f, 1.00f, 0.92f};
	private static final float[] BOSS_RIM  = {0.72f, 0.58f, 1.00f};
	private static final float[] PET_RIM   = {1.00f, 0.92f, 0.64f};

	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST,
			EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private static final Set<EntityType<?>> BROKEN = new HashSet<>();

	private static final class Puppet {
		final Entity entity;
		int lastTick = -1;

		Puppet(Entity entity) {
			this.entity = entity;
		}
	}

	private final Map<Shade, Puppet> puppets = new WeakHashMap<>();

	public ShadeRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 0.0f;
	}

	@Override
	public ShadeRenderState createRenderState() {
		return new ShadeRenderState();
	}

	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public void extractRenderState(Shade shade, ShadeRenderState state, float partialTicks) {
		super.extractRenderState(shade, state, partialTicks);
		state.entityId = shade.getId();
		state.forming = shade.forming(partialTicks);
		state.scale = shade.mimicScale();
		state.bob = 0.12f + 0.06f * Mth.sin((shade.tickCount + partialTicks) * 0.08f + shade.getId());
		state.wispSize = Math.max(0.5f, Math.min(shade.getBbWidth(), shade.getBbHeight()));
		extractSpectralColors(shade, state, partialTicks);
		state.inner = null;
		state.innerRenderer = null;
		EntityType<?> type = shade.mimicType();
		if (type == null || BROKEN.contains(type)) {
			return;
		}
		try {
			Puppet puppet = puppets.get(shade);
			if (puppet == null || puppet.entity.getType() != type) {
				Entity entity = type.create(shade.level(), EntitySpawnReason.LOAD);
				if (entity == null) {
					BROKEN.add(type);
					return;
				}
				entity.setId(shade.getId());
				puppet = new Puppet(entity);
				puppets.put(shade, puppet);
			}
			pose(shade, puppet);
			EntityRenderer renderer = entityRenderDispatcher.getRenderer(puppet.entity);
			if (renderer == null || renderer instanceof ShadeRenderer) {
				BROKEN.add(type);
				return;
			}
			state.inner = renderer.createRenderState(puppet.entity, partialTicks);
			state.innerRenderer = renderer;
		} catch (Throwable t) {
			BROKEN.add(type);
			MyMod.LOGGER.warn("Isle of the Damned: can't draw a shade of {} as itself, so it'll be a wisp: {}", type, t.toString());
		}
	}

	private static void pose(Shade shade, Puppet puppet) {
		Entity entity = puppet.entity;
		entity.setPos(shade.getX(), shade.getY(), shade.getZ());
		entity.xo = shade.xo;
		entity.yo = shade.yo;
		entity.zo = shade.zo;
		entity.xOld = shade.xOld;
		entity.yOld = shade.yOld;
		entity.zOld = shade.zOld;
		entity.setYRot(shade.getYRot());
		entity.yRotO = shade.yRotO;
		entity.setXRot(shade.getXRot());
		entity.xRotO = shade.xRotO;
		entity.tickCount = shade.tickCount;
		entity.setOnGround(shade.onGround());
		if (entity instanceof LivingEntity living) {
			living.yBodyRot = shade.yBodyRot;
			living.yBodyRotO = shade.yBodyRotO;
			living.yHeadRot = shade.yHeadRot;
			living.yHeadRotO = shade.yHeadRotO;
			living.hurtTime = shade.hurtTime;
			living.deathTime = shade.deathTime;
			if (puppet.lastTick < 0 || shade.tickCount - puppet.lastTick > 20) {
				puppet.lastTick = shade.tickCount - 1;
			}
			while (puppet.lastTick < shade.tickCount) {
				living.walkAnimation.update(shade.walkAnimation.speed(), 1.0f, 1.0f);
				puppet.lastTick++;
			}
			for (EquipmentSlot slot : SLOTS) {
				if (living.getItemBySlot(slot) != shade.getItemBySlot(slot)) {
					living.setItemSlot(slot, shade.getItemBySlot(slot));
				}
			}
		}
		if (entity instanceof Mob mob) {
			mob.setAggressive(shade.isAggressive());
		}
	}

	private static void extractSpectralColors(Shade shade, ShadeRenderState state, float partialTicks) {
		float[] rgb;
		float[] rimRgb;
		float alpha;
		float rimBase;
		switch (shade.kind()) {
			case TIDE -> {
				rgb = TIDE_TINT;
				rimRgb = TIDE_RIM;
				alpha = 0.48f;
				rimBase = 0.68f;
			}
			case BOSS -> {
				rgb = BOSS_TINT;
				rimRgb = BOSS_RIM;
				alpha = 0.72f;
				rimBase = 0.85f;
			}
			case PET -> {
				rgb = PET_TINT;
				rimRgb = PET_RIM;
				alpha = 0.56f;
				rimBase = 0.72f;
			}
			default -> {
				rgb = ECHO_TINT[Mth.clamp(shade.depth().index, 0, 2)];
				rimRgb = ECHO_RIM;
				alpha = 0.40f + 0.28f * shade.vividness();
				rimBase = 0.74f;
			}
		}
		float solid = 1.0f - shade.forming(partialTicks) * 0.9f;
		float shimmer = IsleGhostShader.spectralShimmer(state.ageInTicks, shade.getId());
		float pulse = IsleGhostShader.rimPulse(state.ageInTicks, shade.getId());

		state.tint = ARGB.colorFromFloat(Mth.clamp(alpha * shimmer * solid, 0.0f, 0.90f), rgb[0], rgb[1], rgb[2]);
		state.rimTint = IsleGhostShader.packRimTint(rimRgb[0], rimRgb[1], rimRgb[2], rimBase * pulse * solid);
		state.shimmerTint = IsleGhostShader.packShimmerTint(rimRgb[0], rimRgb[1], rimRgb[2], 0.34f * shimmer * solid);
	}

	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public void submit(ShadeRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		float height = state.boundingBoxHeight;
		poseStack.translate(0.0f, state.bob - height * 1.1f * state.forming * state.forming, 0.0f);
		EntityRenderState inner = state.inner;
		EntityRenderer renderer = state.innerRenderer;
		boolean drawn = false;
		if (inner != null && renderer != null) {
			try {
				poseStack.pushPose();
				poseStack.scale(state.scale, state.scale, state.scale);
				Vec3 offset = renderer.getRenderOffset(inner);
				poseStack.translate(offset.x, offset.y, offset.z);
				renderer.submit(inner, poseStack,
						new GhostSubmitCollector(collector, state.tint, state.rimTint, state.shimmerTint, state.ageInTicks, state.entityId),
						camera);
				poseStack.popPose();
				drawn = true;
			} catch (Throwable t) {
				BROKEN.add(inner.entityType);
				MyMod.LOGGER.warn("Isle of the Damned: can't draw a shade of {} as itself, so it'll be a wisp: {}", inner.entityType, t.toString());
			}
		}
		if (!drawn) {
			poseStack.pushPose();
			poseStack.translate(0.0f, height * 0.5f, 0.0f);
			SoulWispRenderer.submitWisp(poseStack, collector, camera, state.ageInTicks, state.wispSize * 1.6f, state.tint);
			poseStack.popPose();
		}
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}
}
