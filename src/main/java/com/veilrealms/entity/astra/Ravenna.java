package com.veilrealms.entity.astra;

import com.veilrealms.Veilrealms;
import com.veilrealms.entity.MagicCircle.Kind;
import java.util.Comparator;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The Crimson Witch, the harbinger of destruction: the closer to death, the more dangerous. */
public class Ravenna extends Witch {
    private static final ResourceLocation FURY = Veilrealms.id("fury");
    private static final int MOST_FRENZY = 10;
    private int frenzy, calm;

    public Ravenna(EntityType<? extends Ravenna> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return attributes(700, 9, 0.33, 8);
    }

    @Override
    public Order order() {
        return Order.RAVENNA;
    }

    /** Blood Frenzy: 6% more for every blow that hit lately, 60% at most. */
    public int frenzy() {
        return frenzy;
    }

    /** Endless Fury. 1 to 1.6. */
    public float fury() {
        return 1 + 0.6F * (1 - getHealth() / getMaxHealth());
    }

    @Override
    protected float might() {
        return super.might() * fury() * (1 + 0.03F * frenzy) * (has(Ward.MOON) ? 1.3F : 1) * (has(Ward.OVERDRIVE) ? 1.4F : 1) * (with(Order.VELGRIA) ? 1.2F : 1);
    }

    /** The moon makes every blow reach farther. */
    private double wide() {
        return has(Ward.MOON) ? 1.3 : 1;
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        super.upkeep(level, target);
        if (frenzy > 0 && --calm <= 0) {
            frenzy--;
            calm = 20;
        }
        ward(Ward.FRENZY, frenzy > 2 ? 5 : 0);
        if (tickCount % 5 == 0) {
            double rush = fury() - 1 + 0.03 * frenzy + (performs(Pursuit.class) ? 0.45 : 0) + (has(Ward.OVERDRIVE) ? 0.25 : 0);
            getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(new AttributeModifier(FURY, rush * 0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    @Override
    protected boolean mayMelee() {
        return !performs(Execution.class) && !performs(Breaker.class);
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (performs(Execution.class) || performs(Breaker.class)) return;
        // blows of her own between those of the goal: faster with every one that hits
        int pause = Math.max(5, Math.round((has(Ward.OVERDRIVE) ? 7 : 16) / (1 + 0.05F * frenzy)));
        if (tickCount % pause == 0 && isWithinMeleeAttackRange(target) && hasLineOfSight(target)) {
            swing(InteractionHand.MAIN_HAND);
            target.invulnerableTime = 0;
            doHurtTarget(target);
        }
        if (phase() >= 2 && ready(0, 700)) moon(level);
        else if (phase() == 3 && getHealth() > getMaxHealth() * 0.12F && ready(1, 520)) overdrive(level);
        else if (distance > 3.5 && distance < 16 && ready(2, 130)) execution(level, target);
        else if (distance < 6 && ready(3, 170)) breaker(level);
        else if (ready(4, 300)) pursuit(level);
    }

    @Override
    public boolean doHurtTarget(Entity victim) {
        victim.invulnerableTime = 0;
        float share = might() / super.might();
        boolean hit = victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * share * 0.7F);
        if (hit && victim instanceof LivingEntity e && level() instanceof ServerLevel level) struck(level, e);
        return hit;
    }

    private void struck(ServerLevel level, LivingEntity e) {
        frenzy = Math.min(MOST_FRENZY, frenzy + 1);
        calm = 80;
        if (with(Order.SERAPHINE)) heal(getMaxHealth() * 0.002F);
        if (with(Order.ELYSARA) && frenzy % 3 == 0) sign(level, Kind.BURST, land(level, e.position()), 2.2, 12, 4).tint(Order.ELYSARA.color); // the Arcane Witch lends her blade a spark
    }

    // ---------------------------------------------------------------- her skills; also called by tests
    public void execution(ServerLevel level, LivingEntity target) {
        perform(new Execution(target));
    }

    public void breaker(ServerLevel level) {
        perform(new Breaker());
    }

    public void pursuit(ServerLevel level) {
        perform(new Pursuit());
    }

    /** Ultimate: under a red moon everything is stronger and reaches farther. */
    public void moon(ServerLevel level) {
        tell(level, ChatFormatting.RED, "coven.moon");
        playSound(SoundEvents.WITHER_SPAWN, 2, 1.2F);
        ward(Ward.MOON, 280);
    }

    /** Ultimate: pays with her own blood for seven seconds of madness. */
    public void overdrive(ServerLevel level) {
        tell(level, ChatFormatting.RED, "coven.overdrive");
        playSound(SoundEvents.RAVAGER_ROAR, 3, 0.7F);
        setHealth(Math.max(1, getHealth() - getMaxHealth() * (with(Order.SERAPHINE) ? 0.05F : 0.1F)));
        ward(Ward.OVERDRIVE, 140);
    }

    /** Crimson Execution: a dash that ends in three strokes. */
    private final class Execution extends Act {
        private static final int AIMS = 14, RUNS = 5;
        private final LivingEntity target;
        private Vec3 way = Vec3.ZERO;

        Execution(LivingEntity target) {
            this.target = target;
        }

        @Override
        boolean tick(ServerLevel level) {
            getNavigation().stop();
            if (age == 0) {
                way = way(position(), target.position());
                sign(level, Kind.LINE, land(level, position()), 13, AIMS, 0).lasting(AIMS + 6).facing(way);
                playSound(SoundEvents.TRIDENT_RETURN, 2, 0.6F);
            }
            if (age < AIMS) {
                face(position().add(way));
                return true;
            }
            int t = age - AIMS;
            if (t < RUNS) {
                setDeltaMovement(way.scale(2).add(0, -0.1, 0));
                if (distanceTo(target) < 2.6) age = AIMS + RUNS - 1;
                return true;
            }
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if ((t - RUNS) % 6 == 0) {
                face(target.position());
                Vec3 cut = way(position(), target.position());
                mark(level, Kind.FAN, land(level, position()), 4.4 * wide(), 1, 7, Order.RAVENNA.color).facing(cut);
                swing(InteractionHand.MAIN_HAND);
                playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.7F + t * 0.03F);
                for (LivingEntity e : enemies(level)) if (inFan(e.position(), position(), cut, 4.4 * wide(), 80) && Math.abs(e.getY() - getY()) < 3) {
                    slash(e, 5.5F);
                    struck(level, e);
                }
            }
            return t < RUNS + 13;
        }
    }

    /** Rage Breaker: the ground bursts around her. */
    private final class Breaker extends Act {
        @Override
        boolean tick(ServerLevel level) {
            double r = 6 * wide();
            getNavigation().stop();
            if (age == 0) {
                sign(level, Kind.BOMB, land(level, position()), r, 24, 0);
                setDeltaMovement(0, 0.75, 0);
                playSound(SoundEvents.RAVAGER_ROAR, 2, 1.1F);
            }
            if (age < 24) return true;
            Vec3 foot = land(level, position());
            mark(level, Kind.CRACK, foot, r + 1.5, 0, 50, Order.RAVENNA.color);
            mark(level, Kind.WAVE, foot, r + 4, 0, 14, Order.RAVENNA.color);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.7F);
            for (LivingEntity e : enemies(level, foot, r)) if (Math.abs(e.getY() - foot.y) < 3) {
                slash(e, 10);
                shove(e, way(foot, e.position()).scale(0.8).add(0, 0.6, 0));
            }
            return false;
        }
    }

    /** Savage Pursuit: after whoever is nearest. */
    private final class Pursuit extends Act {
        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) playSound(SoundEvents.WOLF_GROWL, 3, 0.5F);
            if (age % 10 == 0) enemies(level).stream().min(Comparator.comparingDouble(Ravenna.this::distanceToSqr)).ifPresent(Ravenna.this::setTarget);
            return age < 100;
        }
    }
}