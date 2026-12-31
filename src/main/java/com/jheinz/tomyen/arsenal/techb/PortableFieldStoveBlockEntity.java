package com.jheinz.tomyen.arsenal.techb;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.herbalism.KettleBlock;

/** Self-heated mobile brewing state &amp; cozy warmth/healing aura for {@link PortableFieldStoveBlock}. */
public class PortableFieldStoveBlockEntity extends BlockEntity {
	/** Fast field brewing: 5 seconds (100 ticks) yields 2 cups of herbal tea! */
	public static final int STEEP_TICKS = 100;
	public static final int CUPS_PER_BREW = 2;
	private static final double WARMTH_RADIUS = 6.0;
	private static final DustParticleOptions HERBAL_STEAM = new DustParticleOptions(0x5ED97F, 0.9f);

	private @Nullable Item herb;
	private int progress;
	private int cups;
	private int auraTick;

	public PortableFieldStoveBlockEntity(BlockPos pos, BlockState state) {
		super(TechWeaponsB.PORTABLE_FIELD_STOVE_ENTITY, pos, state);
	}

	public boolean isBusy() {
		return herb != null;
	}

	public boolean isReady() {
		return herb != null && cups > 0 && progress >= STEEP_TICKS;
	}

	public int cupsLeft() {
		return cups;
	}

	public void startSteep(Item herbItem) {
		this.herb = herbItem;
		this.progress = 0;
		this.cups = 0;
		setChanged();
	}

	public @Nullable Item pourCup() {
		if (!isReady() || herb == null) {
			return null;
		}
		Item brewed = KettleBlock.brews().get(herb);
		cups--;
		if (cups <= 0) {
			herb = null;
			progress = 0;
			cups = 0;
		}
		setChanged();
		return brewed;
	}

	public Component statusMessage() {
		if (herb == null) {
			return Component.translatable("message.tomyen.field_stove.ready").withStyle(ChatFormatting.GOLD);
		}
		if (isReady()) {
			Item brewed = KettleBlock.brews().get(herb);
			Component teaName = brewed != null ? new ItemStack(brewed).getHoverName() : new ItemStack(herb).getHoverName();
			return Component.translatable("message.tomyen.field_stove.brewed", teaName, cups).withStyle(ChatFormatting.GREEN);
		}
		int pct = Math.min(100, Math.round(progress * 100.0f / STEEP_TICKS));
		return Component.translatable("message.tomyen.field_stove.steeping", pct).withStyle(ChatFormatting.GOLD);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, PortableFieldStoveBlockEntity stove) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (stove.herb != null && stove.progress < STEEP_TICKS) {
			stove.progress++;
			if (stove.progress >= STEEP_TICKS) {
				stove.cups = CUPS_PER_BREW;
				serverLevel.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.75f, 1.35f);
				serverLevel.sendParticles(HERBAL_STEAM, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
						12, 0.25, 0.25, 0.25, 0.04);
			}
			stove.setChanged();
		}

		// Cozy warmth & gentle healing aura every 3 seconds (60 ticks)
		if (++stove.auraTick >= 60) {
			stove.auraTick = 0;
			for (Player player : serverLevel.getEntitiesOfClass(Player.class, new AABB(pos).inflate(WARMTH_RADIUS))) {
				if (player.isAlive() && !player.isSpectator()) {
					player.setTicksFrozen(0);
					if (player.getHealth() < player.getMaxHealth()) {
						player.heal(1.0f);
					}
					player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0, true, false, true));
				}
			}
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level instanceof ServerLevel && herb != null && progress < STEEP_TICKS) {
			Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(herb));
			herb = null;
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		herb = input.read("herb", BuiltInRegistries.ITEM.byNameCodec()).orElse(null);
		progress = input.getIntOr("progress", 0);
		cups = input.getIntOr("cups", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.storeNullable("herb", BuiltInRegistries.ITEM.byNameCodec(), herb);
		output.putInt("progress", progress);
		output.putInt("cups", cups);
	}
}
