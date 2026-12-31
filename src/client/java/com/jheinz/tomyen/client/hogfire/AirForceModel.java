package com.jheinz.tomyen.client.hogfire;

import org.jspecify.annotations.Nullable;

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
import com.jheinz.tomyen.hogfire.Hogfire;

/**
 * Sculpted Minecraft models for the Hogfire Air Force fleet:
 * <ul>
 * <li><b>Cow Carpet Bomber</b> — blocky dairy cow with leather aviator goggles, wide riveted aluminum wings,
 * tail rocket booster, and hinged belly bomb bay doors with red-and-white TNT/milk-canister bombs.
 * <li><b>Chicken Interceptor</b> — blocky white chicken with brass pilot goggles, swept red-and-silver delta wings,
 * wingtip mini-thrusters, cyan-core tail jet, and twin brass wing-mounted dart cannons.
 * <li><b>Horse Minigun Gunship</b> — sturdy chestnut horse in olive-steel chest armor &amp; flight saddle, swept
 * olive-camo gunship wings, twin rear thrusters, and twin 6-barrel rotating shoulder miniguns.
 * <li><b>Wool Fighter</b> — woolly farm-animal fighter with pilot goggles, striped aluminum wings, and dorsal gun.
 * </ul>
 * Every box UV strictly matches {@code tools/sprites/build_airforce_tex.py} (128x128, 0 UV overlaps).
 */
public class AirForceModel extends EntityModel<AirForceRenderState> {
	public static final ModelLayerLocation COW_LAYER = new ModelLayerLocation(MyMod.id("air_force_cow"), "main");
	public static final ModelLayerLocation CHICKEN_LAYER = new ModelLayerLocation(MyMod.id("air_force_chicken"), "main");
	public static final ModelLayerLocation HORSE_LAYER = new ModelLayerLocation(MyMod.id("air_force_horse"), "main");
	public static final ModelLayerLocation WOOL_LAYER = new ModelLayerLocation(MyMod.id("air_force_wool"), "main");

	private final ModelPart head;
	private final @Nullable ModelPart frontRightLeg;
	private final @Nullable ModelPart frontLeftLeg;
	private final @Nullable ModelPart backRightLeg;
	private final @Nullable ModelPart backLeftLeg;
	private final ModelPart harness;
	private final ModelPart leftWing;
	private final ModelPart rightWing;
	private final ModelPart engine;
	private final @Nullable ModelPart flameCenter;
	private final @Nullable ModelPart flameLeft;
	private final @Nullable ModelPart flameRight;
	private final @Nullable ModelPart leftWingtipFlame;
	private final @Nullable ModelPart rightWingtipFlame;
	private final @Nullable ModelPart leftBayDoor;
	private final @Nullable ModelPart rightBayDoor;
	private final @Nullable ModelPart leftRotor;
	private final @Nullable ModelPart rightRotor;
	private final @Nullable ModelPart leftFlash;
	private final @Nullable ModelPart rightFlash;
	private final @Nullable ModelPart gunUpgrade;
	private final @Nullable ModelPart dorsalFlash;
	private final @Nullable ModelPart leftDartCannon;
	private final @Nullable ModelPart rightDartCannon;
	private final @Nullable ModelPart leftDartFlash;
	private final @Nullable ModelPart rightDartFlash;

	public AirForceModel(ModelPart root) {
		super(root);
		head = root.getChild("head");
		frontRightLeg = opt(root, "front_right_leg");
		frontLeftLeg = opt(root, "front_left_leg");
		backRightLeg = opt(root, "back_right_leg");
		backLeftLeg = opt(root, "back_left_leg");
		harness = root.getChild("harness");
		leftWing = root.getChild("left_wing");
		rightWing = root.getChild("right_wing");
		engine = root.getChild("engine");
		flameCenter = opt(root, "flame_center");
		flameLeft = opt(root, "flame_left");
		flameRight = opt(root, "flame_right");
		leftWingtipFlame = opt(leftWing, "wingtip_flame");
		rightWingtipFlame = opt(rightWing, "wingtip_flame");
		leftBayDoor = opt(engine, "left_bay_door");
		rightBayDoor = opt(engine, "right_bay_door");
		ModelPart leftGunMount = opt(engine, "left_gun_mount");
		ModelPart rightGunMount = opt(engine, "right_gun_mount");
		leftRotor = leftGunMount != null ? opt(leftGunMount, "rotor") : null;
		rightRotor = rightGunMount != null ? opt(rightGunMount, "rotor") : null;
		leftFlash = leftGunMount != null ? opt(leftGunMount, "flash") : null;
		rightFlash = rightGunMount != null ? opt(rightGunMount, "flash") : null;
		gunUpgrade = opt(root, "gun_upgrade");
		dorsalFlash = gunUpgrade != null ? opt(gunUpgrade, "dorsal_flash") : null;
		leftDartCannon = opt(leftWing, "dart_cannon");
		rightDartCannon = opt(rightWing, "dart_cannon");
		leftDartFlash = leftDartCannon != null ? opt(leftDartCannon, "dart_flash") : null;
		rightDartFlash = rightDartCannon != null ? opt(rightDartCannon, "dart_flash") : null;
	}

	private static @Nullable ModelPart opt(ModelPart parent, String name) {
		return parent.hasChild(name) ? parent.getChild(name) : null;
	}

	// =========================================================================================================
	// 1. COW CARPET BOMBER (128x128)
	// =========================================================================================================

	public static LayerDefinition createCowBomberLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		root.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-6.0f, -5.0f, -9.0f, 12.0f, 10.0f, 18.0f)
				.texOffs(62, 0).addBox(-2.0f, 5.0f, 2.0f, 4.0f, 1.0f, 6.0f),
				PartPose.offset(0.0f, 10.0f, 0.0f));

		root.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(62, 8).addBox(-4.0f, -4.0f, -6.0f, 8.0f, 8.0f, 6.0f)
				.texOffs(92, 8).addBox(-3.0f, 1.0f, -8.0f, 6.0f, 3.0f, 2.0f)
				.texOffs(92, 14).addBox(3.5f, -6.0f, -4.0f, 1.0f, 3.0f, 1.0f)
				.texOffs(92, 14).mirror().addBox(-4.5f, -6.0f, -4.0f, 1.0f, 3.0f, 1.0f).mirror(false)
				.texOffs(92, 19).addBox(-4.0f, -3.8f, -6.6f, 8.0f, 2.0f, 2.0f)
				.texOffs(84, 0).addBox(-4.5f, -3.3f, -6.2f, 9.0f, 1.0f, 7.0f),
				PartPose.offset(0.0f, 8.0f, -9.0f));

		root.addOrReplaceChild("front_right_leg", CubeListBuilder.create()
				.texOffs(0, 30).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f),
				PartPose.offset(-4.0f, 12.0f, -6.0f));
		root.addOrReplaceChild("front_left_leg", CubeListBuilder.create()
				.texOffs(0, 30).mirror().addBox(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f),
				PartPose.offset(4.0f, 12.0f, -6.0f));
		root.addOrReplaceChild("back_right_leg", CubeListBuilder.create()
				.texOffs(0, 30).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f),
				PartPose.offset(-4.0f, 12.0f, 6.0f));
		root.addOrReplaceChild("back_left_leg", CubeListBuilder.create()
				.texOffs(0, 30).mirror().addBox(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f),
				PartPose.offset(4.0f, 12.0f, 6.0f));

		root.addOrReplaceChild("harness", CubeListBuilder.create()
				.texOffs(18, 30).addBox(-6.5f, 4.5f, -5.0f, 13.0f, 11.0f, 2.0f)
				.texOffs(18, 30).addBox(-6.5f, 4.5f, 3.0f, 13.0f, 11.0f, 2.0f)
				.texOffs(50, 30).addBox(-4.0f, 3.2f, -4.0f, 8.0f, 2.0f, 8.0f),
				PartPose.ZERO);

		root.addOrReplaceChild("left_wing", CubeListBuilder.create()
				.texOffs(0, 48).addBox(0.0f, -1.0f, -4.0f, 14.0f, 2.0f, 9.0f)
				.texOffs(48, 48).addBox(14.0f, -0.5f, -2.5f, 10.0f, 1.0f, 7.0f)
				.texOffs(84, 48).addBox(3.5f, 1.0f, -3.0f, 3.0f, 3.0f, 6.0f),
				PartPose.offset(6.0f, 8.0f, -1.5f));
		root.addOrReplaceChild("right_wing", CubeListBuilder.create()
				.texOffs(0, 48).mirror().addBox(-14.0f, -1.0f, -4.0f, 14.0f, 2.0f, 9.0f)
				.texOffs(48, 48).mirror().addBox(-24.0f, -0.5f, -2.5f, 10.0f, 1.0f, 7.0f)
				.texOffs(84, 48).mirror().addBox(-6.5f, 1.0f, -3.0f, 3.0f, 3.0f, 6.0f),
				PartPose.offset(-6.0f, 8.0f, -1.5f));

		PartDefinition engine = root.addOrReplaceChild("engine", CubeListBuilder.create()
				.texOffs(0, 62).addBox(-1.0f, -1.5f, 6.5f, 2.0f, 7.0f, 7.0f)
				.texOffs(20, 62).addBox(-1.0f, -4.5f, 9.0f, 2.0f, 3.0f, 4.0f)
				.texOffs(34, 62).addBox(1.0f, 5.5f, 7.5f, 7.0f, 1.0f, 5.0f)
				.texOffs(34, 62).mirror().addBox(-8.0f, 5.5f, 7.5f, 7.0f, 1.0f, 5.0f).mirror(false)
				.texOffs(60, 62).addBox(-2.5f, 4.5f, 8.5f, 5.0f, 5.0f, 7.0f)
				.texOffs(86, 62).addBox(-3.0f, 4.0f, 15.5f, 6.0f, 6.0f, 3.0f)
				.texOffs(40, 80).addBox(-3.5f, 14.5f, -5.0f, 7.0f, 3.0f, 9.0f)
				.texOffs(0, 94).addBox(-2.5f, 15.8f, -4.0f, 5.0f, 4.0f, 7.0f),
				PartPose.ZERO);

		engine.addOrReplaceChild("left_bay_door", CubeListBuilder.create()
				.texOffs(74, 80).addBox(-3.0f, 0.0f, 0.0f, 3.0f, 1.0f, 8.0f),
				PartPose.offset(3.5f, 17.5f, -4.5f));
		engine.addOrReplaceChild("right_bay_door", CubeListBuilder.create()
				.texOffs(74, 80).mirror().addBox(0.0f, 0.0f, 0.0f, 3.0f, 1.0f, 8.0f),
				PartPose.offset(-3.5f, 17.5f, -4.5f));

		root.addOrReplaceChild("gun_upgrade", CubeListBuilder.create()
				.texOffs(28, 94).addBox(-4.0f, 13.8f, -3.5f, 8.0f, 2.0f, 6.0f),
				PartPose.ZERO);

		root.addOrReplaceChild("flame_center", CubeListBuilder.create()
				.texOffs(0, 80).addBox(-2.0f, -2.0f, 0.0f, 4.0f, 4.0f, 6.0f)
				.texOffs(22, 80).addBox(-1.0f, -1.0f, 6.0f, 2.0f, 2.0f, 5.0f),
				PartPose.offset(0.0f, 7.0f, 18.5f));

		return LayerDefinition.create(mesh, 128, 128);
	}

	// =========================================================================================================
	// 2. CHICKEN INTERCEPTOR (128x128)
	// =========================================================================================================

	public static LayerDefinition createChickenInterceptorLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		root.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.0f, -3.5f, -5.0f, 8.0f, 7.0f, 10.0f),
				PartPose.offset(0.0f, 15.0f, 0.0f));

		root.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(38, 0).addBox(-2.5f, -5.0f, -3.5f, 5.0f, 7.0f, 5.0f)
				.texOffs(60, 0).addBox(-2.0f, -2.5f, -6.5f, 4.0f, 2.0f, 3.0f)
				.texOffs(76, 0).addBox(-1.0f, -7.8f, -2.5f, 2.0f, 3.0f, 4.0f)
				.texOffs(90, 0).addBox(-1.0f, -0.5f, -5.0f, 2.0f, 2.0f, 2.0f)
				.texOffs(60, 6).addBox(-3.0f, -4.2f, -4.2f, 6.0f, 2.0f, 2.0f)
				.texOffs(78, 8).addBox(-3.0f, -3.7f, -3.8f, 6.0f, 1.0f, 6.0f),
				PartPose.offset(0.0f, 13.0f, -5.0f));

		root.addOrReplaceChild("front_right_leg", CubeListBuilder.create()
				.texOffs(100, 0).addBox(-1.0f, 0.0f, -1.0f, 2.0f, 5.0f, 2.0f)
				.texOffs(110, 0).addBox(-1.5f, 4.5f, -2.5f, 3.0f, 1.0f, 4.0f),
				PartPose.offset(-2.0f, 18.5f, 0.0f));
		root.addOrReplaceChild("front_left_leg", CubeListBuilder.create()
				.texOffs(100, 0).mirror().addBox(-1.0f, 0.0f, -1.0f, 2.0f, 5.0f, 2.0f)
				.texOffs(110, 0).mirror().addBox(-1.5f, 4.5f, -2.5f, 3.0f, 1.0f, 4.0f),
				PartPose.offset(2.0f, 18.5f, 0.0f));

		root.addOrReplaceChild("harness", CubeListBuilder.create()
				.texOffs(0, 20).addBox(-4.5f, 11.0f, -3.0f, 9.0f, 8.0f, 2.0f)
				.texOffs(0, 20).addBox(-4.5f, 11.0f, 2.0f, 9.0f, 8.0f, 2.0f)
				.texOffs(24, 20).addBox(-3.0f, 10.6f, -3.0f, 6.0f, 1.0f, 6.0f),
				PartPose.ZERO);

		// Swept red-and-silver delta wings + wingtip mini-thrusters + twin brass dart cannons
		PartDefinition leftWing = root.addOrReplaceChild("left_wing", CubeListBuilder.create()
				.texOffs(0, 34).addBox(0.0f, -1.0f, -3.0f, 9.0f, 2.0f, 8.0f)
				.texOffs(36, 34).addBox(8.5f, -0.5f, -0.5f, 8.0f, 1.0f, 6.0f)
				.texOffs(66, 34).addBox(16.0f, -1.0f, -1.5f, 2.0f, 2.0f, 7.0f),
				PartPose.offsetAndRotation(4.0f, 13.5f, -0.5f, 0.0f, -0.18f, 0.0f));
		leftWing.addOrReplaceChild("wingtip_flame", CubeListBuilder.create()
				.texOffs(86, 34).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 3.0f),
				PartPose.offset(17.0f, 0.0f, 5.5f));
		PartDefinition leftDart = leftWing.addOrReplaceChild("dart_cannon", CubeListBuilder.create()
				.texOffs(36, 64).addBox(-1.0f, -1.0f, -5.5f, 2.0f, 2.0f, 7.0f)
				.texOffs(56, 64).addBox(-1.5f, -1.5f, -7.5f, 3.0f, 3.0f, 2.0f),
				PartPose.offset(6.0f, 1.8f, -1.5f));
		leftDart.addOrReplaceChild("dart_flash", CubeListBuilder.create()
				.texOffs(68, 64).addBox(-1.5f, -1.5f, -3.0f, 3.0f, 3.0f, 3.0f),
				PartPose.offset(0.0f, 0.0f, -7.5f));

		PartDefinition rightWing = root.addOrReplaceChild("right_wing", CubeListBuilder.create()
				.texOffs(0, 34).mirror().addBox(-9.0f, -1.0f, -3.0f, 9.0f, 2.0f, 8.0f)
				.texOffs(36, 34).mirror().addBox(-16.5f, -0.5f, -0.5f, 8.0f, 1.0f, 6.0f)
				.texOffs(66, 34).mirror().addBox(-18.0f, -1.0f, -1.5f, 2.0f, 2.0f, 7.0f),
				PartPose.offsetAndRotation(-4.0f, 13.5f, -0.5f, 0.0f, 0.18f, 0.0f));
		rightWing.addOrReplaceChild("wingtip_flame", CubeListBuilder.create()
				.texOffs(86, 34).mirror().addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 3.0f),
				PartPose.offset(-17.0f, 0.0f, 5.5f));
		PartDefinition rightDart = rightWing.addOrReplaceChild("dart_cannon", CubeListBuilder.create()
				.texOffs(36, 64).mirror().addBox(-1.0f, -1.0f, -5.5f, 2.0f, 2.0f, 7.0f)
				.texOffs(56, 64).mirror().addBox(-1.5f, -1.5f, -7.5f, 3.0f, 3.0f, 2.0f),
				PartPose.offset(-6.0f, 1.8f, -1.5f));
		rightDart.addOrReplaceChild("dart_flash", CubeListBuilder.create()
				.texOffs(68, 64).mirror().addBox(-1.5f, -1.5f, -3.0f, 3.0f, 3.0f, 3.0f),
				PartPose.offset(0.0f, 0.0f, -7.5f));

		root.addOrReplaceChild("engine", CubeListBuilder.create()
				.texOffs(0, 48).addBox(-1.0f, 5.0f, 3.0f, 2.0f, 7.0f, 5.0f)
				.texOffs(16, 48).addBox(1.0f, 11.5f, 3.5f, 5.0f, 1.0f, 4.0f)
				.texOffs(16, 48).mirror().addBox(-6.0f, 11.5f, 3.5f, 5.0f, 1.0f, 4.0f).mirror(false)
				.texOffs(36, 48).addBox(-2.5f, 11.5f, 4.0f, 5.0f, 4.0f, 6.0f)
				.texOffs(60, 48).addBox(-2.0f, 11.5f, 10.0f, 4.0f, 4.0f, 3.0f),
				PartPose.ZERO);

		root.addOrReplaceChild("flame_center", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-1.5f, -1.5f, 0.0f, 3.0f, 3.0f, 6.0f)
				.texOffs(20, 64).addBox(-1.0f, -1.0f, 6.0f, 2.0f, 2.0f, 5.0f),
				PartPose.offset(0.0f, 13.5f, 13.0f));

		return LayerDefinition.create(mesh, 128, 128);
	}

	// =========================================================================================================
	// 3. HORSE MINIGUN GUNSHIP (128x128)
	// =========================================================================================================

	public static LayerDefinition createHorseGunshipLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		root.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5.5f, -4.0f, -11.0f, 11.0f, 10.0f, 22.0f)
				.texOffs(114, 0).addBox(-1.5f, -2.0f, 11.0f, 3.0f, 10.0f, 4.0f),
				PartPose.offset(0.0f, 8.0f, 0.0f));

		root.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(68, 0).addBox(-2.5f, -10.0f, -3.5f, 5.0f, 11.0f, 7.0f)
				.texOffs(94, 0).addBox(-1.0f, -10.5f, 2.0f, 2.0f, 12.0f, 3.0f)
				.texOffs(68, 20).addBox(-3.0f, -13.0f, -7.0f, 6.0f, 5.0f, 7.0f)
				.texOffs(96, 20).addBox(-2.0f, -12.0f, -12.0f, 4.0f, 5.0f, 5.0f)
				.texOffs(106, 0).addBox(1.5f, -15.5f, -1.5f, 2.0f, 3.0f, 1.0f)
				.texOffs(106, 0).mirror().addBox(-3.5f, -15.5f, -1.5f, 2.0f, 3.0f, 1.0f).mirror(false),
				PartPose.offsetAndRotation(0.0f, 6.0f, -9.0f, 0.35f, 0.0f, 0.0f));

		root.addOrReplaceChild("front_right_leg", CubeListBuilder.create()
				.texOffs(0, 34).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 14.0f, 4.0f),
				PartPose.offset(-3.5f, 10.0f, -8.0f));
		root.addOrReplaceChild("front_left_leg", CubeListBuilder.create()
				.texOffs(0, 34).mirror().addBox(-2.0f, 0.0f, -2.0f, 4.0f, 14.0f, 4.0f),
				PartPose.offset(3.5f, 10.0f, -8.0f));
		root.addOrReplaceChild("back_right_leg", CubeListBuilder.create()
				.texOffs(0, 34).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 14.0f, 4.0f),
				PartPose.offset(-3.5f, 10.0f, 8.0f));
		root.addOrReplaceChild("back_left_leg", CubeListBuilder.create()
				.texOffs(0, 34).mirror().addBox(-2.0f, 0.0f, -2.0f, 4.0f, 14.0f, 4.0f),
				PartPose.offset(3.5f, 10.0f, 8.0f));

		root.addOrReplaceChild("harness", CubeListBuilder.create()
				.texOffs(18, 34).addBox(-6.0f, 5.0f, -12.5f, 12.0f, 7.0f, 4.0f)
				.texOffs(52, 34).addBox(-6.0f, 2.5f, -4.0f, 12.0f, 2.0f, 10.0f)
				.texOffs(98, 34).addBox(-3.0f, 1.0f, -4.0f, 6.0f, 2.0f, 3.0f)
				.texOffs(0, 54).addBox(5.0f, 5.0f, -3.0f, 2.0f, 7.0f, 9.0f)
				.texOffs(0, 54).mirror().addBox(-7.0f, 5.0f, -3.0f, 2.0f, 7.0f, 9.0f).mirror(false),
				PartPose.ZERO);

		root.addOrReplaceChild("left_wing", CubeListBuilder.create()
				.texOffs(24, 54).addBox(0.0f, -1.0f, -4.0f, 13.0f, 2.0f, 9.0f)
				.texOffs(70, 54).addBox(12.5f, -0.5f, -2.0f, 10.0f, 1.0f, 7.0f)
				.texOffs(106, 54).addBox(22.0f, -1.0f, -2.5f, 2.0f, 2.0f, 6.0f),
				PartPose.offsetAndRotation(6.0f, 6.5f, -0.5f, 0.0f, -0.14f, 0.0f));
		root.addOrReplaceChild("right_wing", CubeListBuilder.create()
				.texOffs(24, 54).mirror().addBox(-13.0f, -1.0f, -4.0f, 13.0f, 2.0f, 9.0f)
				.texOffs(70, 54).mirror().addBox(-22.5f, -0.5f, -2.0f, 10.0f, 1.0f, 7.0f)
				.texOffs(106, 54).mirror().addBox(-24.0f, -1.0f, -2.5f, 2.0f, 2.0f, 6.0f),
				PartPose.offsetAndRotation(-6.0f, 6.5f, -0.5f, 0.0f, 0.14f, 0.0f));

		PartDefinition engine = root.addOrReplaceChild("engine", CubeListBuilder.create()
				.texOffs(18, 72).addBox(4.5f, 4.5f, 8.0f, 7.0f, 1.0f, 4.0f)
				.texOffs(18, 72).mirror().addBox(-11.5f, 4.5f, 8.0f, 7.0f, 1.0f, 4.0f).mirror(false)
				.texOffs(42, 72).addBox(2.5f, 2.5f, 9.0f, 4.0f, 4.0f, 7.0f)
				.texOffs(42, 72).mirror().addBox(-6.5f, 2.5f, 9.0f, 4.0f, 4.0f, 7.0f).mirror(false),
				PartPose.ZERO);

		// Twin canted olive-camo tail fins
		engine.addOrReplaceChild("left_tail_fin", CubeListBuilder.create()
				.texOffs(0, 72).addBox(-1.0f, -8.0f, 0.0f, 2.0f, 8.0f, 6.0f),
				PartPose.offsetAndRotation(4.5f, 3.0f, 7.5f, 0.0f, 0.0f, 0.22f));
		engine.addOrReplaceChild("right_tail_fin", CubeListBuilder.create()
				.texOffs(0, 72).mirror().addBox(-1.0f, -8.0f, 0.0f, 2.0f, 8.0f, 6.0f),
				PartPose.offsetAndRotation(-4.5f, 3.0f, 7.5f, 0.0f, 0.0f, -0.22f));

		// TWO heavy rotating 6-barrel shoulder miniguns!
		addMinigunPod(engine, "left_gun_mount", 8.5f, 8.5f, -7.0f, false);
		addMinigunPod(engine, "right_gun_mount", -8.5f, 8.5f, -7.0f, true);

		root.addOrReplaceChild("flame_left", CubeListBuilder.create()
				.texOffs(66, 72).addBox(-1.5f, -1.5f, 0.0f, 3.0f, 3.0f, 6.0f),
				PartPose.offset(4.5f, 4.5f, 16.0f));
		root.addOrReplaceChild("flame_right", CubeListBuilder.create()
				.texOffs(66, 72).mirror().addBox(-1.5f, -1.5f, 0.0f, 3.0f, 3.0f, 6.0f),
				PartPose.offset(-4.5f, 4.5f, 16.0f));

		return LayerDefinition.create(mesh, 128, 128);
	}

	private static void addMinigunPod(PartDefinition parent, String name, float ox, float oy, float oz, boolean mirror) {
		PartDefinition pod = parent.addOrReplaceChild(name, CubeListBuilder.create()
				.texOffs(86, 72).mirror(mirror).addBox(-2.0f, -2.0f, -3.0f, 4.0f, 4.0f, 7.0f)
				.texOffs(110, 72).mirror(mirror).addBox(-1.5f, 2.0f, -2.0f, 3.0f, 4.0f, 4.0f),
				PartPose.offset(ox, oy, oz));

		CubeListBuilder rotor = CubeListBuilder.create()
				.texOffs(0, 90).addBox(-2.0f, -2.0f, -9.0f, 4.0f, 4.0f, 2.0f)
				.texOffs(0, 90).addBox(-2.0f, -2.0f, -4.0f, 4.0f, 4.0f, 2.0f);
		for (int i = 0; i < 6; i++) {
			float angle = i * (Mth.TWO_PI / 6.0f);
			float bx = Mth.cos(angle) * 1.35f;
			float by = Mth.sin(angle) * 1.35f;
			rotor.texOffs(14, 90).addBox(bx - 0.5f, by - 0.5f, -10.5f, 1.0f, 1.0f, 10.0f);
		}
		pod.addOrReplaceChild("rotor", rotor, PartPose.offset(0.0f, 0.0f, -3.0f));
		pod.addOrReplaceChild("flash", CubeListBuilder.create()
				.texOffs(38, 90).addBox(-2.0f, -2.0f, -2.0f, 4.0f, 4.0f, 4.0f),
				PartPose.offset(0.0f, 0.0f, -15.5f));
	}

	// =========================================================================================================
	// 4. WOOL FIGHTER (128x128)
	// =========================================================================================================

	public static LayerDefinition createWoolFighterLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		root.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5.0f, -4.5f, -8.0f, 10.0f, 9.0f, 16.0f),
				PartPose.offset(0.0f, 11.0f, 0.0f));

		root.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(54, 0).addBox(-3.5f, -3.5f, -7.0f, 7.0f, 7.0f, 8.0f)
				.texOffs(86, 0).addBox(-3.5f, -3.2f, -7.5f, 7.0f, 2.0f, 2.0f),
				PartPose.offset(0.0f, 9.0f, -8.0f));

		root.addOrReplaceChild("front_right_leg", CubeListBuilder.create()
				.texOffs(86, 6).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 11.0f, 4.0f),
				PartPose.offset(-3.0f, 13.0f, -5.0f));
		root.addOrReplaceChild("front_left_leg", CubeListBuilder.create()
				.texOffs(86, 6).mirror().addBox(-2.0f, 0.0f, -2.0f, 4.0f, 11.0f, 4.0f),
				PartPose.offset(3.0f, 13.0f, -5.0f));
		root.addOrReplaceChild("back_right_leg", CubeListBuilder.create()
				.texOffs(86, 6).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 11.0f, 4.0f),
				PartPose.offset(-3.0f, 13.0f, 5.0f));
		root.addOrReplaceChild("back_left_leg", CubeListBuilder.create()
				.texOffs(86, 6).mirror().addBox(-2.0f, 0.0f, -2.0f, 4.0f, 11.0f, 4.0f),
				PartPose.offset(3.0f, 13.0f, 5.0f));

		root.addOrReplaceChild("harness", CubeListBuilder.create()
				.texOffs(0, 28).addBox(-5.5f, 6.0f, -4.0f, 11.0f, 10.0f, 2.0f)
				.texOffs(0, 28).addBox(-5.5f, 6.0f, 3.0f, 11.0f, 10.0f, 2.0f)
				.texOffs(28, 28).addBox(-3.5f, 5.5f, -3.5f, 7.0f, 1.0f, 7.0f),
				PartPose.ZERO);

		root.addOrReplaceChild("left_wing", CubeListBuilder.create()
				.texOffs(0, 42).addBox(0.0f, -1.0f, -3.5f, 12.0f, 2.0f, 7.0f)
				.texOffs(40, 42).addBox(12.0f, -0.5f, -2.0f, 8.0f, 1.0f, 5.0f),
				PartPose.offset(5.0f, 9.5f, -1.0f));
		root.addOrReplaceChild("right_wing", CubeListBuilder.create()
				.texOffs(0, 42).mirror().addBox(-12.0f, -1.0f, -3.5f, 12.0f, 2.0f, 7.0f)
				.texOffs(40, 42).mirror().addBox(-20.0f, -0.5f, -2.0f, 8.0f, 1.0f, 5.0f),
				PartPose.offset(-5.0f, 9.5f, -1.0f));

		root.addOrReplaceChild("engine", CubeListBuilder.create()
				.texOffs(68, 42).addBox(-1.0f, 1.0f, 5.0f, 2.0f, 6.0f, 5.0f)
				.texOffs(84, 42).addBox(1.0f, 6.5f, 6.0f, 6.0f, 1.0f, 4.0f)
				.texOffs(84, 42).mirror().addBox(-7.0f, 6.5f, 6.0f, 6.0f, 1.0f, 4.0f).mirror(false)
				.texOffs(0, 56).addBox(-2.0f, 6.5f, 7.0f, 4.0f, 4.0f, 7.0f),
				PartPose.ZERO);

		root.addOrReplaceChild("flame_center", CubeListBuilder.create()
				.texOffs(24, 56).addBox(-1.5f, -1.5f, 0.0f, 3.0f, 3.0f, 6.0f),
				PartPose.offset(0.0f, 8.5f, 14.0f));

		PartDefinition dorsal = root.addOrReplaceChild("gun_upgrade", CubeListBuilder.create()
				.texOffs(44, 56).addBox(-1.5f, 2.5f, -12.0f, 3.0f, 3.0f, 10.0f),
				PartPose.ZERO);
		dorsal.addOrReplaceChild("dorsal_flash", CubeListBuilder.create()
				.texOffs(72, 56).addBox(-1.5f, 2.5f, -15.0f, 3.0f, 3.0f, 3.0f),
				PartPose.ZERO);

		return LayerDefinition.create(mesh, 128, 128);
	}

	// =========================================================================================================
	// Animation
	// =========================================================================================================

	@Override
	public void setupAnim(AirForceRenderState state) {
		super.setupAnim(state);

		boolean hasWings = state.gear >= Hogfire.WINGS;
		boolean hasEngine = state.gear >= Hogfire.ENGINE;
		harness.visible = state.gear >= Hogfire.HARNESS;
		leftWing.visible = hasWings;
		rightWing.visible = hasWings;
		engine.visible = hasEngine;
		if (gunUpgrade != null) {
			gunUpgrade.visible = state.gunMount;
		}
		if (leftDartCannon != null && rightDartCannon != null) {
			leftDartCannon.visible = hasEngine;
			rightDartCannon.visible = hasEngine;
		}

		// Head look on ground; steady forward gaze in flight.
		if (!state.flying) {
			head.yRot += Mth.clamp(state.yRot, -45.0f, 45.0f) * Mth.DEG_TO_RAD;
			head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Mth.DEG_TO_RAD;
		}

		// Legs trot on ground, tuck aerodynamically back in flight!
		if (state.flying) {
			float tuck = 0.55f;
			if (frontRightLeg != null) frontRightLeg.xRot = tuck;
			if (frontLeftLeg != null) frontLeftLeg.xRot = tuck;
			if (backRightLeg != null) backRightLeg.xRot = tuck + 0.15f;
			if (backLeftLeg != null) backLeftLeg.xRot = tuck + 0.15f;
		} else {
			float swing = Mth.cos(state.walkAnimationPos * 0.6662f) * 1.1f * state.walkAnimationSpeed;
			if (frontRightLeg != null) frontRightLeg.xRot = swing;
			if (frontLeftLeg != null) frontLeftLeg.xRot = -swing;
			if (backRightLeg != null) backRightLeg.xRot = -swing;
			if (backLeftLeg != null) backLeftLeg.xRot = swing;
		}

		// Wings: crisp slight dihedral & banking flex in flight; folded slightly upward on ground.
		float fold = state.flying
				? 0.05f + Mth.sin(state.ageInTicks * 0.45f) * 0.03f
				: 0.42f + Mth.sin(state.walkAnimationPos * 0.8f) * 0.12f * state.walkAnimationSpeed;
		float bankFlex = state.flying ? Mth.clamp(state.bank * 0.002f, -0.1f, 0.1f) : 0.0f;
		leftWing.zRot = -fold - bankFlex;
		rightWing.zRot = fold - bankFlex;

		// Exhaust flames stretch & flicker with throttle + afterburner!
		float flicker = 0.82f + 0.18f * Mth.sin(state.ageInTicks * 2.9f);
		float flameLen = (0.45f + state.throttle * 0.95f + (state.afterburner ? 0.95f : 0.0f)) * flicker;
		float flameRad = state.afterburner ? 1.3f : 1.0f;
		animateFlame(flameCenter, state.engineRunning, flameLen, flameRad);
		animateFlame(flameLeft, state.engineRunning, flameLen, flameRad);
		animateFlame(flameRight, state.engineRunning, flameLen, flameRad);
		animateFlame(leftWingtipFlame, state.engineRunning && (state.afterburner || state.throttle > 0.6f), flameLen * 0.7f, 1.0f);
		animateFlame(rightWingtipFlame, state.engineRunning && (state.afterburner || state.throttle > 0.6f), flameLen * 0.7f, 1.0f);

		// Cow Carpet Bomber belly bomb bay doors swing open on drop!
		if (leftBayDoor != null && rightBayDoor != null) {
			float openRad = state.bombBayOpen * 1.15f;
			leftBayDoor.zRot = -openRad;
			rightBayDoor.zRot = openRad;
		}

		// Horse Gunship twin 6-barrel rotating shoulder miniguns!
		if (leftRotor != null && rightRotor != null) {
			leftRotor.zRot = state.barrelAngle;
			rightRotor.zRot = -state.barrelAngle;
		}
		boolean showFlash = state.firing && ((int) state.ageInTicks % 2 == 0);
		if (leftFlash != null) leftFlash.visible = showFlash;
		if (rightFlash != null) rightFlash.visible = showFlash;
		if (leftDartFlash != null) leftDartFlash.visible = showFlash;
		if (rightDartFlash != null) rightDartFlash.visible = showFlash;
		if (dorsalFlash != null) dorsalFlash.visible = state.gunMount && showFlash;
	}

	private static void animateFlame(@Nullable ModelPart flame, boolean lit, float zScale, float xyScale) {
		if (flame == null) {
			return;
		}
		flame.visible = lit;
		if (lit) {
			flame.zScale = zScale;
			flame.xScale = xyScale;
			flame.yScale = xyScale;
		}
	}
}
