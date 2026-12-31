package com.veilrealms.registry;

import com.veilrealms.Veilrealms;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Small pieces of magic. How each looks and moves is in client/Mote. */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, Veilrealms.MODID);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> EMBER = simple("ember"), MAGMA = simple("magma"), SOULFIRE = simple("soulfire"), HOLY = simple("holy"), GOLD = simple("gold"), SHADE = simple("shade"),
            DUSK = simple("dusk"), FROST = simple("frost"), VOLT = simple("volt"), MIST = simple("mist"), SMOKE = simple("smoke"), VENOM = simple("venom"), SPORE = simple("spore"), BLAST = simple("blast"), GREAT_BLAST = simple("great_blast"),
            SLASH = simple("slash"), RIPPLE = simple("ripple"), FLARE = simple("flare");

    private static DeferredHolder<ParticleType<?>, SimpleParticleType> simple(String name) {
        return PARTICLES.register(name, () -> new SimpleParticleType(false));
    }

    private ModParticles() {}
}