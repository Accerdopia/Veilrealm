package com.veilrealms.registry;

import com.veilrealms.Veilrealms;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Damage types of the realm lords. What they ignore is set by tags (tools/GenData.java). */
public final class ModDamage {
    /** Ignores armour; Protection still helps. */
    public static final ResourceKey<DamageType> SHADOW = key("shadow"), HELLFIRE = key("hellfire");
    /** Ignores armour, enchantments, resistance and shields. */
    public static final ResourceKey<DamageType> TRUE = key("true_damage");

    /** Everything that magic protection helps against. */
    public static final TagKey<DamageType> IS_MAGIC = TagKey.create(Registries.DAMAGE_TYPE, Veilrealms.id("is_magic"));

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Veilrealms.id(name));
    }

    public static DamageSource of(Level level, ResourceKey<DamageType> type, @Nullable Entity attacker) {
        return level.damageSources().source(type, attacker);
    }

    private ModDamage() {}
}