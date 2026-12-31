package com.veilrealms.entity.astra;

import java.util.Locale;

/** Everything Astra can do. Of the great ones she does only one at a time. */
public enum Skill {
    ASTRAL_ANNIHILATION, GRAVITY_COLLAPSE, STARFALL, COSMIC_CHAINS, DIMENSIONAL_RIFT, NOVA_BURST, CELESTIAL_ECHO, REALITY_SHIFT,
    TEMPORAL_REVERSAL, ABSOLUTE_AUTHORITY,
    FALSE_REALITY(true), CELESTIAL_JUDGMENT(true), ETERNAL_ECLIPSE(true), GENESIS(true), ASTRAL_OVERFLOW(true),
    STAR_ALIGNMENT(true), FRACTURED_DIMENSION(true), FINAL_EQUATION(true), STILLNESS(true),
    OMNIVERSAL_COLLAPSE(true), ABSOLUTE_ZERO(true);

    public final boolean great;

    Skill() {
        this(false);
    }

    Skill(boolean great) {
        this.great = great;
    }

    public String key() {
        return "skill.veilrealms." + name().toLowerCase(Locale.ROOT);
    }
}