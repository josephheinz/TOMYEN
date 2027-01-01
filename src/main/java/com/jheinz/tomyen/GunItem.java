package com.jheinz.tomyen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.attachment.AttachmentItem;
import com.jheinz.tomyen.attachment.Attachments;
import com.jheinz.tomyen.datacenter.ReforgeEffects;
import com.jheinz.tomyen.energy.EnergyWeapons;
import com.jheinz.tomyen.exoskeleton.ExoModule;
import com.jheinz.tomyen.exoskeleton.ExoskeletonItem;
import com.jheinz.tomyen.gunsmith.GunsmithAttachments;
import com.jheinz.tomyen.herbalism.HerbalCoating;
import com.jheinz.tomyen.neuralink.NeuralinkItem;
import com.jheinz.tomyen.neuralink.NeuralinkModule;
import com.jheinz.tomyen.silver.EvilBane;
import com.jheinz.tomyen.starforge.InfusionEffects;

/**
 * A magazine-fed hitscan firearm. Each use fires one round from the inserted magazine (a burst fires the rest
 * on the following ticks). In full-auto, holding use repeats it every {@link GunStats#autoTicks()} ticks (the
 * client shortens vanilla's right-click repeat to match); semi and burst need a fresh click. Punching with an
 * empty gun reloads it.
 */
public class GunItem extends Item {
	/** How long thumbing a single round into a cylinder blocks firing. */
	private static final int SINGLE_ROUND_TICKS = 4;
	/** How long racking a gun after an empty reload takes. */
	private static final int RACK_TICKS = 20;
	/** How long working a bolt blocks firing. */
	private static final int BOLT_TICKS = 18;
	private static final float SUPPRESSED_PITCH = 1.15f;
	/** A Neuralink Smart-Link steadies hip fire this much... */
	private static final float SMART_LINK_SPREAD = 0.65f;
	/** ...and keeps rapid fire a little tighter. */
	private static final float SMART_LINK_BLOOM = 0.85f;
	/** Reloads take this much of their usual time while a Neuralink Overclock runs. */
	private static final float OVERCLOCK_RELOAD_FACTOR = 0.5f;

	private final GunStats stats;
	private final List<MagazineItem> magazines;
	private final List<Ammo> ammo;

	/** @param magazines magazines the gun accepts; the first is its standard one */
	public GunItem(Properties properties, GunStats stats, List<MagazineItem> magazines, List<Ammo> ammo) {
		super(properties);
		this.stats = stats;
		this.magazines = magazines;
		this.ammo = ammo;
	}

	/** The gun's own stats, before attachments. */
	public GunStats stats() {
		return stats;
	}

	/** How this particular gun handles, with its attachments fitted. */
	public GunStats stats(ItemStack gun) {
		GunStats fitted = stats;
		for (AttachmentItem attachment : Attachments.all(gun)) {
			fitted = attachment.apply(fitted);
		}
		return fitted;
	}

	/**
	 * How it handles in this holder's hands. With something in the off hand it's fired one-handed: more kick
	 * and wider shots, much more so for a long gun than a handgun. A Neuralink Smart-Link tightens hip fire.
	 */
	public GunStats stats(ItemStack gun, LivingEntity holder) {
		GunStats fitted = stats(gun);
		if (isOneHanded(holder)) {
			boolean handgun = isHandgun();
			// A sling takes part of the strain.
			float strain = GunsmithAttachments.oneHandedStrain(gun);
			fitted = fitted.withRecoil(fitted.recoilDegrees() * (1.0f + ((handgun ? 1.2f : 1.6f) - 1.0f) * strain))
					.withSpread(fitted.spreadDegrees() * (1.0f + ((handgun ? 1.25f : 1.8f) - 1.0f) * strain),
							fitted.bloomPerShot() * (1.0f + ((handgun ? 1.1f : 1.4f) - 1.0f) * strain));
		}
		fitted = GunsmithAttachments.braced(gun, holder, fitted);
		if (NeuralinkItem.isActive(holder, NeuralinkModule.SMART_LINK)) {
			fitted = fitted.withSpread(fitted.spreadDegrees() * SMART_LINK_SPREAD, fitted.bloomPerShot() * SMART_LINK_BLOOM);
		}
		if (ExoskeletonItem.activeModules(holder).contains(ExoModule.GYRO_STABILIZER)) {
			fitted = fitted.withRecoil(fitted.recoilDegrees() * 0.60f)
					.withSpread(fitted.spreadDegrees() * 0.60f, fitted.bloomPerShot() * 0.60f);
		}
		fitted = ReforgeEffects.applyGunStats(gun, fitted);
		return fitted;
	}

	/** How long a reload takes for this holder relative to normal: half while overclocked, less with Featherweight or firearm reforges. */
	public static float reloadFactor(LivingEntity holder) {
		return (holder.hasEffect(ModEffects.OVERCLOCKED) ? OVERCLOCK_RELOAD_FACTOR : 1.0f)
				* InfusionEffects.reloadFactor(holder)
				* ReforgeEffects.reloadFactor(holder);
	}

	/** Holding a gun with something in the off hand, so the gun is held in one hand. */
	public static boolean isOneHanded(LivingEntity holder) {
		return holder.getMainHandItem().getItem() instanceof GunItem && !holder.getOffhandItem().isEmpty();
	}

	/** Small enough to shoot well one-handed. */
	public boolean isHandgun() {
		return this == ModItems.GLOCK || this == ModItems.M1911 || this == ModItems.REVOLVER_357 || this == ModItems.MAC10;
	}

	/** Whether this weapon can be aimed/braced with right-click (false for hip-only rotary/utility tools). */
	public boolean canAim(ItemStack gun) {
		return true;
	}

	/** Whether this gun has a usable built-in iron-sight line without fitting an optic attachment. */
	public boolean hasIronSights() {
		return this == ModItems.M249 || this == ModItems.REMINGTON_870 || this == ModItems.SPAS12
				|| this == EnergyWeapons.LASER_RIFLE || this == EnergyWeapons.RAILGUN;
	}

	public List<MagazineItem> magazines() {
		return magazines;
	}

	/** How many rounds the gun holds as loaded now: its inserted magazine's capacity (a shotgun's tube for shotguns). */
	public int capacity(ItemStack gun) {
		return loadedMagazine(gun).capacity();
	}

	/**
	 * Ticks until holding use fires the next round in full-auto. Called on the client once per round; a gun whose rate
	 * falls between whole ticks alternates.
	 */
	public int autoTicks(ItemStack gun, LivingEntity holder) {
		return stats(gun, holder).autoTicks();
	}

	/** The kind of magazine inserted in this gun (or that would be, for a gun with none). */
	public MagazineItem loadedMagazine(ItemStack gun) {
		Holder<Item> type = gun.get(ModComponents.LOADED_MAGAZINE_TYPE);
		if (type != null && type.value() instanceof MagazineItem magazine && magazines.contains(magazine)) {
			return magazine;
		}
		return magazines.getFirst();
	}

	public List<Ammo> ammo() {
		return ammo;
	}

	/** Firing, reloading and wear change the stack's data every shot; that shouldn't replay the equip animation. */
	@Override
	public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	public FireMode fireMode(ItemStack gun) {
		List<FireMode> modes = stats(gun).fireModes();
		FireMode mode = gun.get(ModComponents.FIRE_MODE);
		return mode != null && modes.contains(mode) ? mode : modes.getFirst();
	}

	/** Switches to the gun's next fire mode, if it has more than one. */
	public void cycleFireMode(ServerPlayer player, ItemStack gun) {
		List<FireMode> modes = stats(gun).fireModes();
		if (modes.size() < 2) {
			return;
		}
		FireMode next = modes.get((modes.indexOf(fireMode(gun)) + 1) % modes.size());
		gun.set(ModComponents.FIRE_MODE, next);
		player.sendOverlayMessage(Component.translatable("item.tomyen.gun.fire_mode", Component.translatable(next.translationKey())));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LEVER_CLICK,
				SoundSource.PLAYERS, 0.5f, 1.8f);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack gun = player.getItemInHand(hand);
		MagazineContents loaded = gun.get(ModComponents.LOADED_MAGAZINE);
		boolean free = player.hasInfiniteMaterials();
		int available = free ? Integer.MAX_VALUE : loaded == null ? 0 : loaded.rounds();

		if (available == 0) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.DISPENSER_FAIL,
					SoundSource.PLAYERS, 0.6f, 1.6f);
			return InteractionResult.FAIL;
		}
		if (gun.has(ModComponents.BOLT_OPEN)) {
			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.sendOverlayMessage(Component.translatable("item.tomyen.gun.work_bolt"));
			}
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.DISPENSER_FAIL,
					SoundSource.PLAYERS, 0.4f, 2.0f);
			return InteractionResult.FAIL;
		}

		GunStats fitted = stats(gun, player);
		FireMode mode = fireMode(gun);
		int shots = mode == FireMode.BURST ? Math.min(FireMode.BURST_SIZE, available) : 1;
		if (level.isClientSide()) {
			GunRecoil.queue(player, shots, fitted);
			return InteractionResult.CONSUME;
		}

		fireRound((ServerLevel) level, player, gun, hand);
		if (shots > 1) {
			BurstFire.schedule(player, hand, shots - 1);
		}
		// A burst blocks the next click until it's out; a bolt or revolver action blocks it for its cycle time.
		int cooldown = Math.max(mode == FireMode.BURST ? shots + 1 : 0, stats.cycleTicks());
		if (cooldown > 0) {
			player.getCooldowns().addCooldown(gun, cooldown);
		}
		return InteractionResult.CONSUME;
	}

	/** Fires one round from the magazine. Returns false (and does nothing) if there's no round to fire. */
	public boolean fireRound(ServerLevel level, Player player, ItemStack gun, InteractionHand hand) {
		MagazineContents loaded = gun.get(ModComponents.LOADED_MAGAZINE);
		boolean free = player.hasInfiniteMaterials();
		Ammo round = loaded == null || loaded.isEmpty() ? (free ? ammo.getFirst() : null) : Ammo.find(ammo, loaded.ammo());
		if (round == null) {
			return false;
		}

		float spread = player instanceof ServerPlayer serverPlayer ? GunSpread.serverShot(serverPlayer, stats(gun, player)) : 0.0f;
		boolean suppressed = Attachments.suppressed(gun);
		fire(level, player, gun, round, spread, Attachments.hidesMuzzleSmoke(gun), suppressed);
		// Suppressed: a muffled crack instead of the full report.
		level.playSound(null, player.getX(), player.getY(), player.getZ(), stats.sound(), SoundSource.PLAYERS,
				Attachments.loudness(gun), (suppressed ? SUPPRESSED_PITCH : 1.0f) * (0.95f + player.getRandom().nextFloat() * 0.1f));
		player.awardStat(Stats.ITEM_USED.get(this));

		if (fireMode(gun) == FireMode.BOLT) {
			gun.set(ModComponents.BOLT_OPEN, true);
		}
		if (!free) {
			gun.set(ModComponents.LOADED_MAGAZINE, loaded.withRounds(loaded.rounds() - 1));
			if (gun.nextDamageWillBreak()) {
				ejectMagazine(player, gun);
			}
			gun.hurtAndBreak(1, player, hand);
		}
		return true;
	}

	/**
	 * Swaps the inserted magazine for the fullest one in the player's inventory. Only an empty (or
	 * missing) magazine is swapped unless the player is sneaking, which does a tactical reload.
	 */
	public void reload(ServerPlayer player, ItemStack gun) {
		// Punching a bolt gun with the bolt open works the bolt, chambering the next round. With the magazine
		// dry (or when sneaking for a tactical reload) it reloads instead, and the reload chambers a round.
		MagazineContents current = gun.get(ModComponents.LOADED_MAGAZINE);
		boolean roundToChamber = current != null && !current.isEmpty() || player.hasInfiniteMaterials();
		if (gun.has(ModComponents.BOLT_OPEN) && roundToChamber && !player.isShiftKeyDown()) {
			gun.remove(ModComponents.BOLT_OPEN);
			player.getCooldowns().addCooldown(gun, BOLT_TICKS);
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_END,
					SoundSource.PLAYERS, 0.9f, 0.7f);
			return;
		}
		if (stats.singleRounds()) {
			reloadCylinder(player, gun);
			return;
		}
		MagazineContents loaded = gun.get(ModComponents.LOADED_MAGAZINE);
		int roundsLeft = loaded == null ? 0 : loaded.rounds();
		if (roundsLeft >= capacity(gun)) {
			return;
		}

		int bestSlot = fullestMagazineSlot(player, roundsLeft);
		if (bestSlot < 0) {
			failReload(player, roundsLeft > 0 ? "item.tomyen.gun.no_fuller_magazines" : "item.tomyen.gun.no_magazines");
			return;
		}

		ItemStack fresh = player.getInventory().getItem(bestSlot).split(1);
		MagazineItem freshType = (MagazineItem) fresh.getItem();
		ejectMagazine(player, gun);
		gun.set(ModComponents.LOADED_MAGAZINE, fresh.get(ModComponents.MAGAZINE_CONTENTS));
		gun.set(ModComponents.LOADED_MAGAZINE_TYPE, fresh.typeHolder());
		HerbalCoating.transferToGun(fresh, gun);
		gun.remove(ModComponents.BOLT_OPEN);
		// From empty, the gun also has to be racked (or its bolt worked) once the new magazine is in.
		int reloadTicks = stats.reloadTicks() + freshType.extraReloadTicks() + (roundsLeft == 0 ? RACK_TICKS : 0);
		player.getCooldowns().addCooldown(gun, Math.round(reloadTicks * reloadFactor(player)));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_END,
				SoundSource.PLAYERS, 1.0f, 0.8f);
	}

	/**
	 * Tops up a cylinder-fed gun. A loaded speedloader refills an empty cylinder all at once (sneak to swap
	 * out a partly loaded one); otherwise each punch thumbs in one loose round matching what's already
	 * chambered, falling back to a speedloader when there are no loose rounds.
	 */
	private void reloadCylinder(ServerPlayer player, ItemStack gun) {
		MagazineContents loaded = gun.get(ModComponents.LOADED_MAGAZINE);
		int rounds = loaded == null ? 0 : loaded.rounds();
		if (rounds >= loadedMagazine(gun).capacity()) {
			player.sendOverlayMessage(Component.translatable("item.tomyen.gun.cylinder_full"));
			return;
		}

		int speedloader = fullestMagazineSlot(player, rounds);
		if (speedloader >= 0 && (rounds == 0 || player.isShiftKeyDown())) {
			useSpeedloader(player, gun, speedloader);
			return;
		}

		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			boolean fits = rounds == 0 ? Ammo.find(ammo, stack.typeHolder()) != null : loaded.holds(stack);
			if (stack.isEmpty() || !fits) {
				continue;
			}
			MagazineContents next = rounds == 0 ? new MagazineContents(stack.typeHolder(), 1) : loaded.withRounds(rounds + 1);
			stack.shrink(1);
			gun.set(ModComponents.LOADED_MAGAZINE, next);
			player.getCooldowns().addCooldown(gun, SINGLE_ROUND_TICKS);
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_MIDDLE,
					SoundSource.PLAYERS, 0.6f, 1.2f + 0.1f * next.rounds());
			return;
		}

		if (speedloader >= 0) {
			useSpeedloader(player, gun, speedloader);
		} else {
			failReload(player, rounds == 0 ? "item.tomyen.magazine.no_ammo"
					: "item.tomyen.magazine.no_matching_ammo");
		}
	}

	/** Empties a speedloader into the cylinder; it stays in the inventory, and leftover live rounds come back loose. */
	private void useSpeedloader(ServerPlayer player, ItemStack gun, int slot) {
		ItemStack loader = player.getInventory().getItem(slot);
		MagazineContents fresh = loader.remove(ModComponents.MAGAZINE_CONTENTS);
		HerbalCoating.transferToGun(loader, gun);
		loader.remove(ModComponents.HERBAL_COATING);
		returnLooseRounds(player, gun);
		gun.set(ModComponents.LOADED_MAGAZINE, fresh);
		player.getCooldowns().addCooldown(gun, Math.round(stats.reloadTicks() * reloadFactor(player)));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_END,
				SoundSource.PLAYERS, 1.0f, 0.9f);
	}

	private void returnLooseRounds(Player player, ItemStack gun) {
		MagazineContents loaded = gun.remove(ModComponents.LOADED_MAGAZINE);
		if (loaded != null && !loaded.isEmpty()) {
			player.getInventory().placeItemBackInInventory(new ItemStack(loaded.ammo(), loaded.rounds()), Prediction.SERVER_ONLY);
		}
	}

	/** The inventory slot of the accepted magazine holding the most rounds, if it holds more than {@code moreThan}. */
	private int fullestMagazineSlot(Player player, int moreThan) {
		int bestSlot = -1;
		int bestRounds = moreThan;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			int rounds = stack.getItem() instanceof MagazineItem magazine && magazines.contains(magazine)
					? MagazineItem.rounds(stack) : 0;
			if (rounds > bestRounds) {
				bestSlot = i;
				bestRounds = rounds;
			}
		}
		return bestSlot;
	}

	private static void failReload(ServerPlayer player, String messageKey) {
		player.sendOverlayMessage(Component.translatable(messageKey).withStyle(ChatFormatting.RED));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.DISPENSER_FAIL,
				SoundSource.PLAYERS, 0.6f, 1.6f);
	}

	/** Returns the inserted magazine (or a cylinder's loose rounds), with whatever is left, to the player's inventory. */
	private void ejectMagazine(Player player, ItemStack gun) {
		if (stats.singleRounds()) {
			returnLooseRounds(player, gun);
			return;
		}
		MagazineContents loaded = gun.remove(ModComponents.LOADED_MAGAZINE);
		if (loaded == null) {
			return;
		}
		ItemStack spent = new ItemStack(loadedMagazine(gun));
		gun.remove(ModComponents.LOADED_MAGAZINE_TYPE);
		if (!loaded.isEmpty()) {
			spent.set(ModComponents.MAGAZINE_CONTENTS, loaded);
		}
		player.getInventory().placeItemBackInInventory(spent, Prediction.SERVER_ONLY);
	}

	/**
	 * @param spread     cone radius in degrees the shot strays within
	 * @param noSmoke    no smoke puff at the muzzle
	 * @param suppressed no tracer either
	 */
	private void fire(ServerLevel level, Player shooter, ItemStack gun, Ammo round, float spread, boolean noSmoke, boolean suppressed) {
		Vec3 eye = shooter.getEyePosition();
		Vec3 look = GunSpread.strayDirection(shooter.getViewVector(1.0f), spread, shooter.getRandom());
		Vec3 end = eye.add(look.scale(stats.range()));

		BlockHitResult blockHit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
		if (blockHit.getType() != HitResult.Type.MISS) {
			end = blockHit.getLocation();
		}

		AABB sweep = shooter.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0);
		EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(shooter, eye, end, sweep,
				entity -> !entity.isSpectator() && entity.isPickable(), eye.distanceToSqr(end));

		Vec3 muzzle = eye.add(look.scale(1.2)).add(0, -0.15, 0);
		if (!noSmoke) {
			level.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 3, 0.03, 0.03, 0.03, 0.01);
		}

		if (entityHit != null) {
			boolean coated = hit(level, shooter, gun, round, entityHit.getEntity());
			Vec3 hit = entityHit.getLocation();
			level.sendParticles(ParticleTypes.CRIT, hit.x, hit.y, hit.z, 6, 0.1, 0.1, 0.1, 0.2);
			// A penetrator carries on through into whatever is next along the line of fire, up to the wall.
			List<Entity> struck = new ArrayList<>(List.of(entityHit.getEntity()));
			for (int i = 0; i < round.pierce(); i++) {
				EntityHitResult next = ProjectileUtil.getEntityHitResult(shooter, eye, end, sweep,
						entity -> !entity.isSpectator() && entity.isPickable() && !struck.contains(entity), eye.distanceToSqr(end));
				if (next == null) {
					break;
				}
				struck.add(next.getEntity());
				coated |= hit(level, shooter, gun, round, next.getEntity());
				hit = next.getLocation();
				level.sendParticles(ParticleTypes.CRIT, hit.x, hit.y, hit.z, 6, 0.1, 0.1, 0.1, 0.2);
			}
			if (coated) {
				HerbalCoating.consumeUse(gun, shooter);
			}
			drawTracer(level, muzzle, hit, suppressed);
		} else if (blockHit.getType() == HitResult.Type.BLOCK) {
			Vec3 hit = blockHit.getLocation();
			BlockParticleOption debris = new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(blockHit.getBlockPos()));
			level.sendParticles(debris, hit.x, hit.y, hit.z, 8, 0.05, 0.05, 0.05, 0.1);
			level.sendParticles(ParticleTypes.SMOKE, hit.x, hit.y, hit.z, 2, 0.02, 0.02, 0.02, 0.01);
			drawTracer(level, muzzle, hit, suppressed);
		} else {
			drawTracer(level, muzzle, end, suppressed);
		}
	}

	/** One round striking a target: its damage (with any silver or herbal coating bite), and a DU round's fire. */
	public static void hit(ServerLevel level, Player shooter, Ammo round, Entity target) {
		ItemStack gun = shooter.getMainHandItem();
		if (hit(level, shooter, gun, round, target)) {
			HerbalCoating.consumeUse(gun, shooter);
		}
	}

	/** Like {@link #hit(ServerLevel, Player, Ammo, Entity)}, returning true if a herbal coating triggered. */
	public static boolean hit(ServerLevel level, Player shooter, ItemStack gun, Ammo round, Entity target) {
		DamageSource source = new DamageSource(
				level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(round.damageType()), shooter);
		float mult = EvilBane.multiplier(round.item(), target) * HerbalCoating.gunDamageMultiplier(level, gun, target);
		target.hurtServer(level, source, round.damage() * mult);
		EvilBane.afterHit(level, round.item(), target);
		boolean coated = HerbalCoating.afterGunHit(level, shooter, gun, target);
		if (round.burnSeconds() > 0.0f) {
			target.igniteForSeconds(round.burnSeconds());
		}
		return coated;
	}

	public static void drawTracer(ServerLevel level, Vec3 from, Vec3 to, boolean suppressed) {
		if (suppressed) {
			return;
		}
		Vec3 path = to.subtract(from);
		int steps = (int) (path.length() / 2.0);
		for (int i = 1; i < steps; i++) {
			Vec3 p = from.add(path.scale(i / (double) steps));
			level.sendParticles(ParticleTypes.WHITE_SMOKE, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		MagazineContents loaded = stack.get(ModComponents.LOADED_MAGAZINE);
		if (loaded == null) {
			tooltip.accept(Component.translatable(stats.singleRounds() ? "item.tomyen.gun.cylinder_empty"
					: "item.tomyen.gun.no_magazine").withStyle(ChatFormatting.GRAY));
		} else {
			tooltip.accept(Component.translatable("item.tomyen.magazine.rounds", loaded.rounds(), loadedMagazine(stack).capacity(),
					new ItemStack(loaded.ammo()).getHoverName()).withStyle(ChatFormatting.GRAY));
		}
		tooltip.accept(Component.translatable("item.tomyen.gun.fire_mode", Component.translatable(fireMode(stack).translationKey()))
				.withStyle(ChatFormatting.GRAY));
		for (AttachmentItem attachment : Attachments.all(stack)) {
			tooltip.accept(Component.translatable("item.tomyen.gun.attachment", Component.translatable(attachment.getDescriptionId())).withStyle(ChatFormatting.BLUE));
		}
		if (stats(stack).fireModes().size() > 1) {
			tooltip.accept(Component.translatable("item.tomyen.gun.switch_fire_mode", Component.keybind("key.tomyen.fire_mode"))
					.withStyle(ChatFormatting.DARK_GRAY));
		}
		if (stats.fireModes().contains(FireMode.BOLT)) {
			tooltip.accept(Component.translatable("item.tomyen.gun.bolt_hint").withStyle(ChatFormatting.DARK_GRAY));
		}
		if (stats.scoped()) {
			tooltip.accept(Component.translatable("item.tomyen.gun.scope_hint").withStyle(ChatFormatting.DARK_GRAY));
		}
		tooltip.accept(Component.translatable(stats.singleRounds() ? "item.tomyen.gun.cylinder_hint" : "item.tomyen.gun.hint")
				.withStyle(ChatFormatting.DARK_GRAY));
		if (!Attachments.all(stack).isEmpty()) {
			tooltip.accept(Component.translatable("item.tomyen.gun.remove_attachment_hint").withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	/**
	 * Like a bundle: right-click an attachment onto the gun to fit it (swapping out whatever was in that
	 * slot), or right-click the gun with an empty cursor to take its outermost attachment off.
	 */
	@Override
	public boolean overrideOtherStackedOnMe(ItemStack gun, ItemStack carried, Slot slot, ClickAction action, Player player,
			SlotAccess carriedAccess) {
		if (action != ClickAction.SECONDARY || !slot.allowModification(player)) {
			return false;
		}
		if (carried.isEmpty()) {
			ItemStack removed = Attachments.detachOne(gun);
			if (removed.isEmpty()) {
				return false;
			}
			carriedAccess.set(removed);
			player.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 0.8f, 1.4f);
			return true;
		}
		if (!(carried.getItem() instanceof AttachmentItem attachment)) {
			return false;
		}
		if (!attachment.fits(this)) {
			player.playSound(SoundEvents.DISPENSER_FAIL, 0.5f, 1.6f);
			return true;
		}
		ItemStack previous = Attachments.attach(gun, attachment);
		if (carried.getCount() == 1) {
			carriedAccess.set(previous);
		} else {
			carried.shrink(1);
			if (!previous.isEmpty()) {
				player.getInventory().placeItemBackInInventory(previous, Prediction.PREDICTED);
			}
		}
		player.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.8f, 1.3f);
		return true;
	}
}
