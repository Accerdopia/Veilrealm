package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The ghost of a knight of the fallen kingdom, called by the last of them. Never saved. */
public class FallenKnight extends HellThrall {
    public FallenKnight(EntityType<? extends FallenKnight> type, Level level) {
        super(type, level);
    }

    /** The sword comes on top of the damage. */
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.ATTACK_DAMAGE, 2).add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, 48);
    }

    static void call(ServerLevel level, LivingEntity owner, Vec3 at) {
        FallenKnight knight = ModEntities.FALLEN_KNIGHT.get().create(level);
        if (knight == null) return;
        knight.setItemSlot(EquipmentSlot.MAINHAND, ModItems.MOONSILVER_SWORD.get().getDefaultInstance());
        knight.setDropChance(EquipmentSlot.MAINHAND, 0);
        knight.climb(level, owner, at);
    }

    @Override
    protected void burn(Entity target) {}

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SOUL_ESCAPE.value();
    }
}