package com.veilrealms.registry;

import com.veilrealms.Veilrealms;
import com.veilrealms.entity.boss.RealmBoss;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.EffectCure;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What the realm lords do to their victims. */
@EventBusSubscriber(modid = Veilrealms.MODID)
public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Veilrealms.MODID);
    private static final float BLIND_ACCURACY = 0.25F;
    private static final int MAX_WEAKNESS = 3;

    /** Pandea: cannot be cured by anything, and hurts more the weaker the victim is. */
    public static final DeferredHolder<MobEffect, MobEffect> PANDEMIC = EFFECTS.register("pandemic", () -> new Harmful(0x5FBF45) {
        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 20 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity victim, int amplifier) {
            MobEffectInstance weakness = victim.getEffect(MobEffects.WEAKNESS);
            int weak = weakness == null ? 0 : Math.min(MAX_WEAKNESS, weakness.getAmplifier() + 1);
            victim.hurt(ModDamage.of(victim.level(), ModDamage.SHADOW, null), 0.25F * (amplifier + 1) * (1 + weak));
            return true;
        }

        @Override
        public void fillEffectCures(Set<EffectCure> cures, MobEffectInstance instance) {}
    });
    /** Pandea: a bomb she sets off herself. Milk removes it, which sets it off early. */
    public static final DeferredHolder<MobEffect, MobEffect> SHADOW_MARK = EFFECTS.register("shadow_mark", () -> new Harmful(0x7E4FE0));
    /** Pandea: inside her expanded realm. */
    public static final DeferredHolder<MobEffect, MobEffect> SHADOW_REALM = EFFECTS.register("shadow_realm", () -> new Harmful(0x2C2550)
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, Veilrealms.id("shadow_realm"), -0.7, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    /** Jenivia: fire over the eyes (see BlindnessOverlay), and three of four attacks miss. */
    public static final DeferredHolder<MobEffect, MobEffect> ENDLESS_BLINDNESS = EFFECTS.register("endless_blindness", () -> new Harmful(0xF0621C));
    /** Jenivia: cannot move, jump or strike while burning. */
    public static final DeferredHolder<MobEffect, MobEffect> HELLFIRE_STUN = EFFECTS.register("hellfire_stun", () -> new Harmful(0x9E2412) {
        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 10 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity victim, int amplifier) {
            victim.hurt(ModDamage.of(victim.level(), ModDamage.HELLFIRE, null), 1.0F);
            return true;
        }
    }.addAttributeModifier(Attributes.MOVEMENT_SPEED, Veilrealms.id("hellfire_stun"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.JUMP_STRENGTH, Veilrealms.id("hellfire_stun"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** Counts the ice crystals that hit within a few seconds: level I after one, level II after two. */
    public static final DeferredHolder<MobEffect, MobEffect> FROSTBITE = EFFECTS.register("frostbite", () -> new Harmful(0x8FE3FF));
    /** After the third crystal: cannot move, jump or strike. */
    public static final DeferredHolder<MobEffect, MobEffect> FROZEN = EFFECTS.register("frozen", () -> new Harmful(0x2B84C6)
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, Veilrealms.id("frozen"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.JUMP_STRENGTH, Veilrealms.id("frozen"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    /** Ice spikes. */
    public static final DeferredHolder<MobEffect, MobEffect> RIME_GRIP = EFFECTS.register("rime_grip", () -> new Harmful(0x5FCBF0)
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, Veilrealms.id("rime_grip"), -0.4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    /** The Yeti's roar: the movement keys work the wrong way round (see FrostBossClient). */
    public static final DeferredHolder<MobEffect, MobEffect> DIZZY = EFFECTS.register("dizzy", () -> new Harmful(0xC6D3DB));

    /** The Magician's stun card: cannot move, jump or strike. */
    public static final DeferredHolder<MobEffect, MobEffect> SPELLBOUND = EFFECTS.register("spellbound", () -> new Harmful(0xFFD84A)
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, Veilrealms.id("spellbound"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.JUMP_STRENGTH, Veilrealms.id("spellbound"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    /** The Shadow Shark hunts whoever has this before everybody else, and bites them harder. */
    public static final DeferredHolder<MobEffect, MobEffect> PREDATOR_MARK = EFFECTS.register("predator_mark", () -> new Harmful(0x0E2A30));

    private static final int FROSTBITE_TICKS = 100, FROZEN_TICKS = 60, THAW_TICKS = 100;
    private static final String THAWED = "veilrealms:thawed";

    /** One more ice crystal. After freezing, the victim is safe for a while, or a group of casters could hold it forever. Bosses are only slowed. */
    public static void frostbite(LivingEntity victim, @Nullable Entity attacker) {
        long now = victim.level().getGameTime();
        if (victim.hasEffect(FROZEN) || now < victim.getPersistentData().getLong(THAWED)) return;
        MobEffectInstance old = victim.getEffect(FROSTBITE);
        int hits = old == null ? 1 : old.getAmplifier() + 2;
        if (hits < 3) {
            victim.addEffect(new MobEffectInstance(FROSTBITE, FROSTBITE_TICKS, hits - 1), attacker);
            return;
        }
        victim.removeEffect(FROSTBITE);
        victim.getPersistentData().putLong(THAWED, now + FROZEN_TICKS + THAW_TICKS);
        if (victim instanceof RealmBoss) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FROZEN_TICKS, 1), attacker);
            return;
        }
        victim.addEffect(new MobEffectInstance(FROZEN, FROZEN_TICKS), attacker);
        if (victim.canFreeze()) victim.setTicksFrozen(victim.getTicksRequiredToFreeze() + 20);
        victim.playSound(SoundEvents.PLAYER_HURT_FREEZE, 1.5F, 0.6F);
        if (victim.level() instanceof ServerLevel level) level.sendParticles(ModParticles.FROST.get(), victim.getX(), victim.getY() + 1, victim.getZ(), 40, 0.4, 0.7, 0.4, 0.1);
    }

    /** Cannot strike, cast or use a weapon. */
    public static boolean isStunned(LivingEntity e) {
        return e.hasEffect(HELLFIRE_STUN) || e.hasEffect(FROZEN) || e.hasEffect(SPELLBOUND);
    }

    private static class Harmful extends MobEffect {
        Harmful(int color) {
            super(MobEffectCategory.HARMFUL, color);
        }
    }

    @SubscribeEvent
    static void miss(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == event.getEntity() || !attacker.hasEffect(ENDLESS_BLINDNESS)) return;
        if (attacker.getRandom().nextFloat() < BLIND_ACCURACY) return;
        event.setCanceled(true);
        if (attacker instanceof Player player) player.displayClientMessage(Component.translatable("message.veilrealms.miss"), true);
        if (event.getEntity().level() instanceof ServerLevel level) level.sendParticles(ModParticles.SMOKE.get(), event.getEntity().getX(), event.getEntity().getEyeY(), event.getEntity().getZ(), 8, 0.3, 0.3, 0.3, 0.02);
    }

    @SubscribeEvent
    static void stunned(AttackEntityEvent event) {
        if (isStunned(event.getEntity())) event.setCanceled(true);
    }

    /** The same for monsters: a blow is damage that comes from the attacker's own hands. */
    @SubscribeEvent
    static void frozenHands(LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof LivingEntity attacker && attacker != event.getEntity() && attacker.hasEffect(FROZEN)) event.setCanceled(true);
    }

    private ModEffects() {}
}