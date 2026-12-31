package com.veilrealms.entity.wild;

import com.mojang.serialization.Codec;
import com.veilrealms.Veilrealms;
import com.veilrealms.quest.TrialWorld;
import com.veilrealms.registry.ModEntities;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** The seven dragons, one for each world, in the order of {@link TrialWorld}. */
public enum DragonBreed implements StringRepresentable {
    /** Its breath heals friends and lets plants grow. */
    VERDANT("moss_pear", 160, 9, 0.46, 4, 1.25),
    /** Fire. The rider does not burn. */
    EMBER("cinder_plum", 170, 12, 0.48, 7, 1.25),
    /** Its breath takes the weight from everything. The rider never falls hard. */
    ASTRAL("starfruit", 140, 10, 0.60, 6, 1.35),
    /** Moonlight that weakens. The rider sees in the dark. */
    LUNAR("moon_grapes", 140, 9, 0.56, 6, 1.3),
    /** Ice that holds. The strongest and the slowest. */
    RIME("frost_berries", 220, 13, 0.42, 6, 1.2),
    /** Lightning that jumps on. The fastest. */
    STORM("thunder_lemon", 130, 10, 0.72, 8, 1.05),
    /** A cloud of poison. */
    SPORE("spore_fig", 180, 10, 0.44, 5, 1.1);

    public static final Codec<DragonBreed> CODEC = StringRepresentable.fromEnum(DragonBreed::values);

    /** The one fruit it cannot resist. It grows on a bush in its own world. */
    public final String fruit;
    public final double health, bite, speed;
    public final float breath;
    /** Height of its back, for one that is grown up. */
    public final double back;
    /** Blocks near which an egg of this kind feels well. */
    public final TagKey<Block> comfort;

    DragonBreed(String fruit, double health, double bite, double speed, float breath, double back) {
        this.fruit = fruit;
        this.health = health;
        this.bite = bite;
        this.speed = speed;
        this.breath = breath;
        this.back = back;
        this.comfort = TagKey.create(Registries.BLOCK, Veilrealms.id("comforts/" + name().toLowerCase(Locale.ROOT)));
    }

    public TrialWorld world() {
        return TrialWorld.values()[ordinal()];
    }

    public Item food() {
        return BuiltInRegistries.ITEM.get(Veilrealms.id(fruit));
    }

    public Block bush() {
        return BuiltInRegistries.BLOCK.get(Veilrealms.id(fruit + "_bush"));
    }

    public EntityType<Drake> type() {
        return ModEntities.DRAGONS.get(this).get();
    }

    public Item egg() {
        return BuiltInRegistries.ITEM.get(Veilrealms.id(getSerializedName() + "_egg"));
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
