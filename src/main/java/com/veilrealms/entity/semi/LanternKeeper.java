package com.veilrealms.entity.semi;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Moonlit Realm: keeps the last lights of the court. When it blows its lantern out, only the sparks tell where it is. */
public class LanternKeeper extends SemiBoss {
    private static final int LIGHT = 0, SOULS = 1, NIGHT = 2, DARK = 1;
    private static final int HIDDEN = 56, BLOW = 74;
    private static final double REACH = 5.5;

    public LanternKeeper(EntityType<? extends LanternKeeper> type, Level level) {
        super(type, level);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.LANTERN));
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder attributes() {
        return stats(320, 9, 0.27, 6);
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (phase() >= 2 && ready(NIGHT, 340)) night(level);
        else if (distance < 26 && ready(LIGHT, 130 - phase() * 15)) {
            for (LivingEntity foe : foes(level, 28)) MagicCircle.place(level, this, MagicCircle.Kind.JUDGEMENT, ground(level, foe.getX(), foe.getY(), foe.getZ()), 2.4, 28, skill(2.5F)).lasting(78).tint(0xFFC45A);
            playSound(SoundEvents.LANTERN_PLACE, 3, 0.5F);
        } else if (ready(SOULS, 340)) {
            summon(level, ModEntities.SHADE.get(), phase() == 1 ? 1 : 2);
            playSound(SoundEvents.SOUL_ESCAPE.value(), 4, 0.6F);
        }
    }

    @Override
    protected void enterPhase(ServerLevel level, int phase) {
        setCooldown(NIGHT, 340);
        night(level);
    }

    private void night(ServerLevel level) {
        begin(DARK);
        setInvisible(true);
        for (LivingEntity foe : foes(level, 32)) foe.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 110), this);
        playSound(SoundEvents.CANDLE_EXTINGUISH, 4, 0.5F);
    }

    @Override
    protected void move(ServerLevel level, @Nullable LivingEntity target) {
        if (moveTicks < HIDDEN) {
            // the sparks of its lantern go round its victim
            if (target != null && moveTicks % 2 == 0) {
                double a = moveTicks * 0.16;
                Vec3 at = target.position().add(Math.cos(a) * 5, 1.2, Math.sin(a) * 5);
                level.sendParticles(ModParticles.EMBER.get(), at.x, at.y, at.z, 4, 0.1, 0.1, 0.1, 0.01);
                if (moveTicks % 14 == 0) level.playSound(null, at.x, at.y, at.z, SoundEvents.LANTERN_STEP, getSoundSource(), 2, 0.6F);
                if (moveTicks == HIDDEN - 2) blinkTo(level, ground(level, target.getX() + Math.cos(a) * 3.4, target.getY(), target.getZ() + Math.sin(a) * 3.4));
            }
        } else if (moveTicks == HIDDEN) {
            setInvisible(false);
            if (target != null) face(way = towards(target));
            MagicCircle.place(level, this, MagicCircle.Kind.FAN, position(), REACH, BLOW - HIDDEN, 0).lasting(BLOW - HIDDEN + 3).tint(0xFFC45A).facing(way);
        } else if (moveTicks == BLOW) {
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            for (LivingEntity foe : foes(level, REACH + 1)) if (inFront(foe, REACH)) strike(foe, 11);
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.5F);
            daze(50);
        }
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        super.upkeep(level, target);
        if (move == 0 && isInvisible()) setInvisible(false); // the world was saved in its night
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.STRAY_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.STRAY_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.STRAY_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.55F;
    }
}
