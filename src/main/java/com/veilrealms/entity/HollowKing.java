package com.veilrealms.entity;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.boss.RealmBoss;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Final boss of the Moonlit Realm: bolt volleys at range, a telegraphed slam up close, and a blink
 * behind targets that keep their distance. Moonfall marks the ground below and around everybody before it bursts, and
 * covers more of it in every phase. Every phase calls servants and speeds him up.
 */
public class HollowKing extends RealmBoss {
    private static final double SLAM_RADIUS = 6.5, MOONFALL_RADIUS = 2.8;
    public static final float MIGHT = 1.65F;
    private static final int MOONFALL_DELAY = 30, MOONLIGHT = 0x9FC4FF;

    public HollowKing(EntityType<? extends HollowKing> type, Level level) {
        super(type, level, 200);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.HOLLOW_BLADE.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0.0F); // the blade comes from the loot table
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, FINAL_HEALTH).add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.ARMOR, FINAL_ARMOR).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected float might() {
        return MIGHT;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (distance < 4.5 && ready(0, 115 - phase() * 15)) {
            startWindup(22);
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 1.5F, 1.3F);
        } else if (distance > 5 && hasLineOfSight(target) && ready(1, 80 - phase() * 15)) {
            volley(level, target, 1 + phase() * 2, 9, 6.0F, 1.1F);
            swing(InteractionHand.MAIN_HAND);
        } else if (ready(3, 130 - phase() * 20)) {
            moonfall(level);
        } else if (distance > 12 && ready(2, 160 - phase() * 30)) {
            blinkTo(level, target.position().subtract(target.getLookAngle().multiply(1, 0, 1).normalize().scale(2.5)));
        }
    }

    /** One circle below everybody, and more of them around, so that a single step is not always enough. */
    private void moonfall(ServerLevel level) {
        for (LivingEntity foe : foes(level, 40)) {
            double turn = random.nextDouble() * 2 * Math.PI;
            int around = 2 + phase();
            for (int i = 0; i <= around; i++) {
                double a = turn + i * 2 * Math.PI / around, far = i == around ? 0 : 5;
                Vec3 at = ground(level, foe.getX() + Math.cos(a) * far, foe.getY(), foe.getZ() + Math.sin(a) * far);
                MagicCircle.place(level, this, MagicCircle.Kind.BURST, at.add(0, 0.06, 0), MOONFALL_RADIUS, MOONFALL_DELAY, skill(6)).tint(MOONLIGHT);
            }
        }
        swing(InteractionHand.MAIN_HAND);
        playSound(SoundEvents.BEACON_POWER_SELECT, 2.0F, 0.6F);
    }

    @Override
    protected void telegraph(ServerLevel level) {
        ring(level, ModParticles.SOULFIRE.get(), SLAM_RADIUS);
    }

    @Override
    protected void release(ServerLevel level) {
        shockwave(level, SLAM_RADIUS, 12.0F);
    }

    @Override
    protected void enterPhase(ServerLevel level, int phase) {
        summon(level, ModEntities.SHADE.get(), 3);
        if (phase == 3) summon(level, ModEntities.GRAVEBOUND_KNIGHT.get(), 1);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITHER_SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITHER_SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }
}