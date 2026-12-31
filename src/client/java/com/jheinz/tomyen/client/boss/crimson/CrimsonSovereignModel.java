package com.jheinz.tomyen.client.boss.crimson;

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
import com.jheinz.tomyen.boss.crimson.CrimsonSovereign;

/**
 * 3D voxel model for The Crimson Sovereign (~2.15 blocks tall):
 * pale vampire monarch with gilded spiked crown + ruby, flared high crimson-lined collar,
 * charcoal-and-crimson gold-trimmed royal mantle, ragged blood-sigil robes, pale clawed hands,
 * trailing royal cape, and wide articulated leathery bat wings (inner + outer segments).
 *
 * <p>UV offsets match {@code tools/sprites/build_crimson_sovereign_tex.py} (128x128 atlas) 1:1.
 */
public class CrimsonSovereignModel extends EntityModel<CrimsonSovereignRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MyMod.id("crimson_sovereign"), "main");

	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart cape;
	private final ModelPart rightArm;
	private final ModelPart leftArm;
	private final ModelPart rightWingInner;
	private final ModelPart rightWingOuter;
	private final ModelPart leftWingInner;
	private final ModelPart leftWingOuter;

	public CrimsonSovereignModel(ModelPart root) {
		super(root);
		this.body = root.getChild("body");
		this.head = body.getChild("head");
		this.cape = body.getChild("cape");
		this.rightArm = body.getChild("right_arm");
		this.leftArm = body.getChild("left_arm");
		this.rightWingInner = body.getChild("right_wing_inner");
		this.rightWingOuter = rightWingInner.getChild("right_wing_outer");
		this.leftWingInner = body.getChild("left_wing_inner");
		this.leftWingOuter = leftWingInner.getChild("left_wing_outer");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 18).addBox(-4.5f, -10.0f, -2.5f, 9.0f, 10.0f, 5.0f)
				.texOffs(30, 18).addBox(-6.0f, -10.5f, -3.2f, 12.0f, 3.0f, 6.0f)
				.texOffs(72, 6).addBox(-1.0f, -9.2f, -3.6f, 2.0f, 2.0f, 1.0f)
				.texOffs(0, 36).addBox(-4.0f, 0.0f, -2.0f, 8.0f, 11.0f, 4.0f)
				.texOffs(26, 36).addBox(-5.2f, -0.5f, -2.6f, 4.0f, 12.0f, 5.0f)
				.texOffs(46, 36).addBox(1.2f, -0.5f, -2.6f, 4.0f, 12.0f, 5.0f)
				.texOffs(92, 36).addBox(-3.2f, 10.5f, -1.5f, 3.0f, 3.0f, 3.0f)
				.texOffs(92, 36).addBox(0.2f, 10.5f, -1.5f, 3.0f, 3.0f, 3.0f),
				PartPose.offset(0.0f, 10.0f, 0.0f));

		// Flared high crimson-lined Dracula collar
		body.addOrReplaceChild("collar_back", CubeListBuilder.create()
				.texOffs(70, 18).addBox(-5.5f, -6.5f, 0.0f, 11.0f, 6.0f, 1.0f),
				PartPose.offsetAndRotation(0.0f, -10.0f, 2.5f, -0.28f, 0.0f, 0.0f));
		body.addOrReplaceChild("collar_r", CubeListBuilder.create()
				.texOffs(96, 18).addBox(-0.8f, -6.0f, -2.4f, 1.0f, 5.0f, 5.0f),
				PartPose.offsetAndRotation(-5.2f, -10.0f, 0.2f, -0.12f, -0.18f, -0.28f));
		body.addOrReplaceChild("collar_l", CubeListBuilder.create()
				.texOffs(110, 18).addBox(-0.2f, -6.0f, -2.4f, 1.0f, 5.0f, 5.0f),
				PartPose.offsetAndRotation(5.2f, -10.0f, 0.2f, -0.12f, 0.18f, 0.28f));

		// Trailing ragged crimson-lined royal back cape
		body.addOrReplaceChild("cape", CubeListBuilder.create()
				.texOffs(66, 36).addBox(-5.5f, 0.0f, 0.0f, 11.0f, 21.0f, 1.0f),
				PartPose.offsetAndRotation(0.0f, -9.0f, 2.5f, 0.14f, 0.0f, 0.0f));

		// Pale vampire head + gilded spiked crown with glowing crimson ruby centerpiece
		body.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.0f, -8.0f, -4.0f, 8.0f, 8.0f, 8.0f)
				.texOffs(34, 0).addBox(-4.5f, -9.5f, -4.5f, 9.0f, 2.0f, 9.0f)
				.texOffs(72, 0).addBox(-1.0f, -9.8f, -5.0f, 2.0f, 2.0f, 1.0f)
				.texOffs(80, 0).addBox(-1.0f, -11.8f, -4.5f, 2.0f, 3.0f, 1.0f)
				.texOffs(88, 0).addBox(-4.5f, -11.5f, -4.5f, 2.0f, 2.0f, 2.0f)
				.texOffs(88, 0).addBox(2.5f, -11.5f, -4.5f, 2.0f, 2.0f, 2.0f)
				.texOffs(98, 0).addBox(-4.5f, -11.0f, -1.0f, 1.0f, 2.0f, 2.0f)
				.texOffs(98, 0).addBox(3.5f, -11.0f, -1.0f, 1.0f, 2.0f, 2.0f)
				.texOffs(106, 0).addBox(-4.5f, -11.2f, 2.5f, 2.0f, 2.0f, 2.0f)
				.texOffs(106, 0).addBox(2.5f, -11.2f, 2.5f, 2.0f, 2.0f, 2.0f)
				.texOffs(116, 0).addBox(-1.0f, -11.2f, 3.5f, 2.0f, 2.0f, 1.0f),
				PartPose.offset(0.0f, -10.0f, 0.0f));

		// Arms: gold-trimmed pauldrons, crimson-cuffed sleeves, pale clawed hands
		body.addOrReplaceChild("right_arm", CubeListBuilder.create()
				.texOffs(0, 56).addBox(-2.5f, -2.5f, -3.0f, 5.0f, 4.0f, 6.0f)
				.texOffs(24, 56).addBox(-2.0f, 1.0f, -2.0f, 4.0f, 9.0f, 4.0f)
				.texOffs(42, 56).addBox(-1.5f, 10.0f, -1.5f, 3.0f, 3.0f, 3.0f),
				PartPose.offsetAndRotation(-6.5f, -8.5f, 0.0f, 0.0f, 0.0f, 0.18f));

		body.addOrReplaceChild("left_arm", CubeListBuilder.create()
				.texOffs(0, 56).addBox(-2.5f, -2.5f, -3.0f, 5.0f, 4.0f, 6.0f)
				.texOffs(24, 56).addBox(-2.0f, 1.0f, -2.0f, 4.0f, 9.0f, 4.0f)
				.texOffs(42, 56).addBox(-1.5f, 10.0f, -1.5f, 3.0f, 3.0f, 3.0f),
				PartPose.offsetAndRotation(6.5f, -8.5f, 0.0f, 0.0f, 0.0f, -0.18f));

		// Articulated wide flaring leathery bat wings (inner sweeps up to crown height, outer sweeps out & down)
		PartDefinition rightWingInner = body.addOrReplaceChild("right_wing_inner", CubeListBuilder.create()
				.texOffs(0, 74).addBox(-10.0f, -1.5f, -0.5f, 10.0f, 2.0f, 2.0f)
				.texOffs(26, 74).addBox(-10.5f, -3.5f, -0.5f, 2.0f, 2.0f, 1.0f)
				.texOffs(0, 82).addBox(-10.0f, 0.5f, 0.0f, 10.0f, 11.0f, 1.0f),
				PartPose.offsetAndRotation(-2.5f, -7.5f, 2.8f, 0.0f, 0.34f, 0.42f));
		rightWingInner.addOrReplaceChild("right_wing_outer", CubeListBuilder.create()
				.texOffs(34, 74).addBox(-10.0f, -0.5f, -0.5f, 10.0f, 2.0f, 1.0f)
				.texOffs(26, 82).addBox(-10.0f, 1.0f, 0.0f, 10.0f, 12.0f, 1.0f),
				PartPose.offsetAndRotation(-10.0f, -1.0f, 0.0f, 0.0f, 0.34f, -0.78f));

		PartDefinition leftWingInner = body.addOrReplaceChild("left_wing_inner", CubeListBuilder.create()
				.texOffs(0, 74).addBox(0.0f, -1.5f, -0.5f, 10.0f, 2.0f, 2.0f)
				.texOffs(26, 74).addBox(8.5f, -3.5f, -0.5f, 2.0f, 2.0f, 1.0f)
				.texOffs(0, 82).addBox(0.0f, 0.5f, 0.0f, 10.0f, 11.0f, 1.0f),
				PartPose.offsetAndRotation(2.5f, -7.5f, 2.8f, 0.0f, -0.34f, -0.42f));
		leftWingInner.addOrReplaceChild("left_wing_outer", CubeListBuilder.create()
				.texOffs(34, 74).addBox(0.0f, -0.5f, -0.5f, 10.0f, 2.0f, 1.0f)
				.texOffs(52, 82).addBox(0.0f, 1.0f, 0.0f, 10.0f, 12.0f, 1.0f),
				PartPose.offsetAndRotation(10.0f, -1.0f, 0.0f, 0.0f, -0.34f, 0.78f));

		return LayerDefinition.create(mesh, 128, 128);
	}

	@Override
	public void setupAnim(CrimsonSovereignRenderState state) {
		super.setupAnim(state);

		float age = state.ageInTicks;
		float flare = state.wingFlare;
		float flapRate = state.phase2 ? 0.22f : 0.14f;
		float flap = Mth.sin(age * flapRate);
		float hoverBob = Mth.sin(age * 0.09f) * 1.1f;

		// Subtle royal hovering bob & slight forward poise
		body.y += hoverBob;
		body.xRot += 0.05f + 0.025f * Mth.sin(age * 0.07f);

		// Head tracks viewer smoothly
		head.yRot += state.yRot * Mth.DEG_TO_RAD * 0.85f;
		head.xRot += state.xRot * Mth.DEG_TO_RAD * 0.7f;

		// Cape billows gently behind the levitating monarch
		cape.xRot += 0.08f * Mth.sin(age * 0.12f) + 0.22f * flare;

		// Gentle rhythmic bat-wing flap + dramatic flared thrust during attacks!
		float innerY = 0.22f * flap - 0.30f * flare;
		float innerZ = 0.12f * flap + 0.24f * flare;
		float outerY = 0.30f * Mth.sin(age * flapRate - 0.55f) - 0.32f * flare;
		float outerZ = -0.10f * flap + 0.26f * flare;

		rightWingInner.yRot += innerY;
		rightWingInner.zRot += innerZ;
		rightWingOuter.yRot += outerY;
		rightWingOuter.zRot += outerZ;

		leftWingInner.yRot -= innerY;
		leftWingInner.zRot -= innerZ;
		leftWingOuter.yRot -= outerY;
		leftWingOuter.zRot -= outerZ;

		// Idle arm poise
		float idleArm = 0.06f * Mth.sin(age * 0.09f + 0.5f);
		rightArm.xRot += -0.12f + idleArm;
		leftArm.xRot += -0.12f - idleArm;
		rightArm.zRot += 0.05f * flap;
		leftArm.zRot -= 0.05f * flap;

		// Action-specific telegraphed animations
		switch (state.action) {
			case CrimsonSovereign.ACTION_BARRAGE_CHARGE -> {
				float p = Mth.clamp(state.animTimer / (float) CrimsonSovereign.BARRAGE_CHARGE_TICKS, 0.0f, 1.0f);
				float s = smooth(p);
				rightArm.xRot = -2.15f * s;
				leftArm.xRot = -2.15f * s;
				rightArm.zRot = 0.18f + 0.45f * s;
				leftArm.zRot = -0.18f - 0.45f * s;
				body.xRot -= 0.14f * s;
			}
			case CrimsonSovereign.ACTION_BARRAGE_FIRE -> {
				float p = Mth.clamp(state.animTimer / (float) CrimsonSovereign.BARRAGE_FIRE_TICKS, 0.0f, 1.0f);
				float thrust = 1.0f - smooth(p);
				rightArm.xRot = -1.45f * thrust;
				leftArm.xRot = -1.45f * thrust;
				rightArm.zRot = 0.18f + 0.2f * thrust;
				leftArm.zRot = -0.18f - 0.2f * thrust;
				body.xRot += 0.20f * thrust;
			}
			case CrimsonSovereign.ACTION_BLINK_WINDUP -> {
				float p = Mth.clamp(state.animTimer / (float) CrimsonSovereign.BLINK_WINDUP_TICKS, 0.0f, 1.0f);
				// Wings wrap inward as he dissolves into bat-smoke
				rightWingInner.yRot -= 0.55f * p;
				leftWingInner.yRot += 0.55f * p;
				rightArm.zRot += 0.35f * p;
				leftArm.zRot -= 0.35f * p;
			}
			case CrimsonSovereign.ACTION_CLAW_SLASH -> {
				float p = Mth.clamp(state.animTimer / (float) CrimsonSovereign.CLAW_SLASH_TICKS, 0.0f, 1.0f);
				if (p < 0.35f) {
					float k = smooth(p / 0.35f);
					body.yRot -= 0.55f * k;
					rightArm.xRot = -1.9f * k;
					rightArm.zRot = 0.85f * k;
					leftArm.xRot = -1.1f * k;
				} else if (p < 0.65f) {
					float k = (p - 0.35f) / 0.30f;
					body.yRot += -0.55f + 1.25f * k;
					body.xRot += 0.26f * k;
					rightArm.xRot = -1.9f + 2.3f * k;
					rightArm.zRot = 0.85f - 1.25f * k;
					leftArm.xRot = -1.1f + 1.5f * k;
				} else {
					float k = 1.0f - smooth((p - 0.65f) / 0.35f);
					body.yRot += 0.70f * k;
					body.xRot += 0.26f * k;
					rightArm.xRot = 0.4f * k;
					rightArm.zRot = -0.4f * k;
					leftArm.xRot = 0.4f * k;
				}
			}
			case CrimsonSovereign.ACTION_NOVA_CHARGE -> {
				float p = Mth.clamp(state.animTimer / (float) CrimsonSovereign.NOVA_CHARGE_TICKS, 0.0f, 1.0f);
				float s = smooth(p);
				// Rises with head thrown back, arms spread wide, wings flared to max!
				body.y -= 3.0f * s;
				body.xRot -= 0.24f * s;
				head.xRot -= 0.32f * s;
				rightArm.xRot = -1.65f * s;
				leftArm.xRot = -1.65f * s;
				rightArm.zRot = 0.18f + 1.15f * s;
				leftArm.zRot = -0.18f - 1.15f * s;
			}
			case CrimsonSovereign.ACTION_NOVA_RELEASE -> {
				float p = Mth.clamp(state.animTimer / (float) CrimsonSovereign.NOVA_RELEASE_TICKS, 0.0f, 1.0f);
				float snap = 1.0f - smooth(p);
				body.xRot += 0.30f * snap;
				rightArm.xRot = -0.8f * snap;
				leftArm.xRot = -0.8f * snap;
				rightArm.zRot = 0.18f + 1.35f * snap;
				leftArm.zRot = -0.18f - 1.35f * snap;
			}
			default -> {
			}
		}
	}

	private static float smooth(float t) {
		t = Mth.clamp(t, 0.0f, 1.0f);
		return t * t * (3.0f - 2.0f * t);
	}
}
