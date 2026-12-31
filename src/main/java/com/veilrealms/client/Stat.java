package com.veilrealms.client;

import com.veilrealms.Veilrealms;
import com.veilrealms.registry.ModAttributes;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Every number a player has, with its little picture and in units people understand. Used by the tooltips of armour and by the stats screen. */
enum Stat {
    ARMOR(Attributes.ARMOR, 0, 1, false),
    TOUGHNESS(Attributes.ARMOR_TOUGHNESS, 1, 1, false),
    KNOCKBACK(Attributes.KNOCKBACK_RESISTANCE, 2, 100, true),
    PROTECTION(ModAttributes.MAGIC_PROTECTION, 3, 100, true),
    MANA(ModAttributes.MAX_MANA, 4, 1, false),
    REGEN(ModAttributes.MANA_REGEN, 5, 1, false),
    POWER(ModAttributes.SPELL_POWER, 6, 100, true),
    HEALTH(Attributes.MAX_HEALTH, 7, 1, false),
    /** Everybody jumps with 0.42 and walks with 0.1. */
    JUMP(Attributes.JUMP_STRENGTH, 8, 100 / 0.42, true),
    FALL(Attributes.SAFE_FALL_DISTANCE, 9, 1, false),
    SPEED(Attributes.MOVEMENT_SPEED, 10, 1000, true),
    DAMAGE(Attributes.ATTACK_DAMAGE, 11, 1, false),
    ATTACK_SPEED(Attributes.ATTACK_SPEED, 12, 1, false),
    REACH(Attributes.ENTITY_INTERACTION_RANGE, 13, 1, false),
    /** Damage in a second; not an attribute. */
    DPS(null, 14, 1, false),
    COST(null, 15, 100, true);

    static final int HELMET = 16, STAR = 20, SKULL = 21;
    private static final ResourceLocation FONT = Veilrealms.id("icons");

    @Nullable
    final Holder<Attribute> attribute;
    private final int icon;
    private final double unit;
    private final boolean percent;

    Stat(@Nullable Holder<Attribute> attribute, int icon, double unit, boolean percent) {
        this.attribute = attribute;
        this.icon = icon;
        this.unit = unit;
        this.percent = percent;
    }

    /** A picture of the font veilrealms:icons. White ones take the colour. */
    static MutableComponent icon(int index, int color) {
        return Component.literal(String.valueOf((char) (0xE000 + index))).withStyle(Style.EMPTY.withFont(FONT).withColor(color & 0xFFFFFF).withItalic(false));
    }

    MutableComponent icon() {
        return icon(icon, 0xFFFFFF);
    }

    MutableComponent label() {
        return Component.translatable("stat.veilrealms." + name().toLowerCase(java.util.Locale.ROOT));
    }

    MutableComponent about() {
        return Component.translatable("stat.veilrealms." + name().toLowerCase(java.util.Locale.ROOT) + ".about");
    }

    /** 0.07 magic protection becomes 7%, 2.5 stays 2.5 and 3.0 becomes 3. */
    String show(double value) {
        double v = value * unit;
        if (percent) return Math.round(v) + "%";
        double tenth = Math.round(v * 10) / 10.0;
        return tenth == Math.rint(tenth) ? String.valueOf((long) tenth) : String.valueOf(tenth);
    }

    @Nullable
    static Stat of(Holder<Attribute> attribute) {
        for (Stat s : values()) if (s.attribute != null && s.attribute.value() == attribute.value()) return s;
        return null;
    }
}
